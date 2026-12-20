/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.roller.weblogger.ui.core.filters;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.roller.weblogger.config.WebloggerConfig;
import org.apache.roller.weblogger.config.WebloggerRuntimeConfig;
import org.apache.roller.weblogger.util.I18nMessages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MultipartSizeFilterTest {

    private static final long MIB = 1024L * 1024L;

    private static final Authentication LOGGED_IN = new UsernamePasswordAuthenticationToken(
            "someuser", "pw", AuthorityUtils.createAuthorityList("ROLE_USER"));
    private static final Authentication ANONYMOUS = new AnonymousAuthenticationToken(
            "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

    @BeforeEach
    void logIn() {
        // the size tests exercise an accepted (authenticated) request
        SecurityContextHolder.getContext().setAuthentication(LOGGED_IN);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void limitFollowsTheUploadSetting() {
        assertEquals(20 * 2 * MIB + MIB, limit("2.00"));
        assertEquals(20 * 50 * MIB + MIB, limit("50"));
        // unset or invalid settings fall back to the 2 MiB default
        assertEquals(20 * 2 * MIB + MIB, limit(null));
        assertEquals(20 * 2 * MIB + MIB, limit("lots"));
        assertEquals(20 * 2 * MIB + MIB, limit("-1"));
        assertEquals(20 * 2 * MIB + MIB, limit("NaN"));
        assertEquals(20 * 2 * MIB + MIB, limit("-Infinity"));
    }

    @Test
    void limitFollowsTheFilesPerUploadSetting() {
        assertEquals(5 * 2 * MIB + MIB, limit("2.00", 5));
        // fewer than one file is treated as one
        assertEquals(2 * MIB + MIB, limit("2.00", 0));
    }

    @Test
    void veryLargeOrInfiniteUploadSettingClampsToMaxLong() {
        assertEquals(Long.MAX_VALUE, limit("Infinity"));
        assertEquals(Long.MAX_VALUE, limit("100000000000000"));
        assertEquals(Long.MAX_VALUE, limit("2000000000000"));
    }

    @Test
    void refusesADeclaredLengthOverTheLimit() throws Exception {
        HttpServletRequest request = multipart(41 * MIB + 1);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter(request, response, chain, "2.00");

        String expectedMessage = I18nMessages.getMessages(Locale.ENGLISH)
                .getString("error.postTooLarge");
        verify(response).sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE, expectedMessage);
        verify(request, never()).getInputStream();
        verifyNoInteractions(chain);
    }

    @Test
    void allowsAFullUploadOfMaximumSizeFiles() throws Exception {
        // 20 files of 2 MiB each, plus a little form data
        HttpServletRequest request = multipart(40 * MIB + 64 * 1024);
        when(request.getInputStream()).thenReturn(stream(new byte[16]));
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter(request, response, chain, "2.00");

        verify(chain).doFilter(any(), eq(response));
        verify(response, never()).sendError(anyInt(), anyString());
    }

    @Test
    void aRaisedUploadSettingAllowsALargerRequest() throws Exception {
        HttpServletRequest request = multipart(100 * MIB);
        when(request.getInputStream()).thenReturn(stream(new byte[16]));
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter(request, response, chain, "10");

        verify(chain).doFilter(any(), eq(response));
        verify(response, never()).sendError(anyInt());
        verify(response, never()).sendError(anyInt(), anyString());
    }

    @Test
    void stopsReadingABodyOfUnknownLengthPastTheLimit() throws Exception {
        HttpServletRequest request = multipart(-1);
        when(request.getInputStream()).thenReturn(stream(new byte[(int) (41 * MIB + 1)]));
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        doAnswer(call -> {
            HttpServletRequest delegated = call.getArgument(0);
            assertThrows(IOException.class, () -> delegated.getInputStream().readAllBytes());
            return null;
        }).when(chain).doFilter(any(), eq(response));

        filter(request, response, chain, "2.00");

        verify(chain).doFilter(any(), eq(response));
    }

    @Test
    void otherRequestsPassUntouched() throws Exception {
        // a non-multipart request is never gated, even from an anonymous caller
        SecurityContextHolder.clearContext();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getContentType()).thenReturn("application/x-www-form-urlencoded");
        when(request.getContentLengthLong()).thenReturn(100 * MIB);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter(request, response, chain, "2.00");

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(HttpServletResponse.SC_FORBIDDEN);
    }

    @Test
    void refusesAnAnonymousMultipartRequest() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(ANONYMOUS);
        HttpServletRequest request = multipart(100);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter(request, response, chain, "2.00");

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(request, never()).getInputStream();
        verifyNoInteractions(chain);
    }

    @Test
    void refusesAMultipartRequestWithNoAuthentication() throws Exception {
        SecurityContextHolder.clearContext();
        HttpServletRequest request = multipart(100);
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter(request, response, chain, "2.00");

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(request, never()).getInputStream();
        verifyNoInteractions(chain);
    }

    private static long limit(String megabytes) {
        return limit(megabytes, 20);
    }

    private static long limit(String megabytes, int filesPerUpload) {
        try (MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class);
             MockedStatic<WebloggerConfig> files = filesPerUpload(filesPerUpload)) {
            config.when(() -> WebloggerRuntimeConfig.getProperty("uploads.file.maxsize"))
                    .thenReturn(megabytes);
            return MultipartSizeFilter.maxRequestBytes();
        }
    }

    private static MockedStatic<WebloggerConfig> filesPerUpload(int count) {
        MockedStatic<WebloggerConfig> config = mockStatic(WebloggerConfig.class);
        config.when(() -> WebloggerConfig.getIntProperty("uploads.maxFilesPerRequest", 20))
                .thenReturn(count);
        return config;
    }

    private static void filter(HttpServletRequest request, HttpServletResponse response,
                               FilterChain chain, String megabytes) throws Exception {
        try (MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class);
             MockedStatic<WebloggerConfig> files = filesPerUpload(20)) {
            config.when(() -> WebloggerRuntimeConfig.getProperty("uploads.file.maxsize"))
                    .thenReturn(megabytes);
            new MultipartSizeFilter().doFilter(request, response, chain);
        }
    }

    private static HttpServletRequest multipart(long length) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getContentType()).thenReturn("multipart/form-data; boundary=x");
        when(request.getContentLengthLong()).thenReturn(length);
        when(request.getLocale()).thenReturn(Locale.ENGLISH);
        return request;
    }

    private static ServletInputStream stream(byte[] body) {
        ByteArrayInputStream input = new ByteArrayInputStream(body);
        return new ServletInputStream() {
            @Override
            public int read() {
                return input.read();
            }

            @Override
            public int read(byte[] buffer, int offset, int length) {
                return input.read(buffer, offset, length);
            }

            @Override
            public boolean isFinished() {
                return input.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener listener) {
                // not used
            }
        };
    }
}
