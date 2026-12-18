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

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.roller.weblogger.config.WebloggerConfig;
import org.apache.roller.weblogger.config.WebloggerRuntimeConfig;
import org.apache.struts2.dispatcher.Dispatcher;
import org.apache.struts2.dispatcher.multipart.MultiPartRequest;
import org.apache.struts2.dispatcher.multipart.MultiPartRequestWrapper;
import org.apache.struts2.locale.LocaleProvider;
import org.apache.struts2.locale.LocaleProviderFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * MultipartSizeFilter also runs on FORWARD, so a forwarded multipart request
 * passes through it a second time; struts2 must still see its own wrapper then,
 * or it parses the body again.
 */
class MultipartSizeFilterForwardTest {

    /** A struts2 Dispatcher that wraps multipart requests with a mock parser. */
    static class TestDispatcher extends Dispatcher {
        final MultiPartRequest parser = mock(MultiPartRequest.class);

        TestDispatcher() throws Exception {
            super(null, new HashMap<>());
            LocaleProvider localeProvider = mock(LocaleProvider.class);
            when(localeProvider.getLocale()).thenReturn(Locale.ENGLISH);
            LocaleProviderFactory factory = mock(LocaleProviderFactory.class);
            when(factory.createLocaleProvider()).thenReturn(localeProvider);
            Field field = Dispatcher.class.getDeclaredField("localeProviderFactory");
            field.setAccessible(true);
            field.set(this, factory);
        }

        @Override
        protected boolean isMultipartSupportEnabled(HttpServletRequest request) {
            return true;
        }

        @Override
        protected MultiPartRequest getMultiPartRequest() {
            return parser;
        }

        @Override
        protected String getSaveDir() {
            return System.getProperty("java.io.tmpdir");
        }
    }

    @BeforeEach
    void logIn() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "someuser", "pw", AuthorityUtils.createAuthorityList("ROLE_USER")));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aForwardDoesNotMakeStrutsParseTheBodyAgain() throws Exception {
        MockHttpServletRequest original = new MockHttpServletRequest("POST", "/roller-ui/a.rol");
        original.setContentType("multipart/form-data; boundary=x");
        original.setContent(new byte[16]);
        TestDispatcher dispatcher = new TestDispatcher();

        // REQUEST: the size filter, then struts2 wraps and parses once
        HttpServletRequest first = dispatcher.wrapRequest(sizeFilter(original));
        assertInstanceOf(MultiPartRequestWrapper.class, first);
        verify(dispatcher.parser, times(1)).parse(any(), anyString());

        // FORWARD: the size filter again, then struts2 reuses its wrapper
        HttpServletRequest second = dispatcher.wrapRequest(sizeFilter(first));
        assertSame(first, second);
        verify(dispatcher.parser, times(1)).parse(any(), anyString());
    }

    private static HttpServletRequest sizeFilter(HttpServletRequest request) throws Exception {
        AtomicReference<HttpServletRequest> passed = new AtomicReference<>();
        FilterChain chain = (req, res) -> passed.set((HttpServletRequest) req);
        try (MockedStatic<WebloggerRuntimeConfig> runtime = mockStatic(WebloggerRuntimeConfig.class);
             MockedStatic<WebloggerConfig> config = mockStatic(WebloggerConfig.class)) {
            runtime.when(() -> WebloggerRuntimeConfig.getProperty("uploads.file.maxsize")).thenReturn("2");
            config.when(() -> WebloggerConfig.getIntProperty("uploads.maxFilesPerRequest", 20)).thenReturn(20);
            new MultipartSizeFilter().doFilter(request, mock(HttpServletResponse.class), chain);
        }
        return passed.get();
    }
}
