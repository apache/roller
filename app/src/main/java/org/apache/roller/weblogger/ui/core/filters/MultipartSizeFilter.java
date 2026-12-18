/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  The ASF licenses this file to You
 * under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.  For additional information regarding
 * copyright in this work, please see the NOTICE file in the top level
 * directory of this distribution.
 */
package org.apache.roller.weblogger.ui.core.filters;

import java.io.IOException;
import java.util.Locale;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.roller.weblogger.config.WebloggerRuntimeConfig;
import org.apache.roller.weblogger.ui.struts2.editor.MediaFileAdd;
import org.apache.roller.weblogger.util.I18nMessages;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Limits multipart requests to the Roller UI, ahead of the Struts filter that
 * parses them.
 *
 * <p>Every Roller form that uploads a file requires a logged-in user, so a
 * multipart request is accepted only from an authenticated (non-anonymous)
 * user. This filter runs after Spring Security in the chain, so the user is
 * already resolved here; anything else is refused before the body is parsed.
 *
 * <p>For an accepted request the size follows the site's
 * <code>uploads.file.maxsize</code> setting, so raising it in Site Settings
 * also raises this limit: room for as many files of that size as one media
 * upload may contain (<code>uploads.maxFilesPerRequest</code>) plus 1 MiB for
 * the other form fields.
 */
public class MultipartSizeFilter implements Filter {

    private static final Log LOG = LogFactory.getLog(MultipartSizeFilter.class);
    private static final long MIB = 1024L * 1024L;
    private static final long FORM_BYTES = MIB;
    private static final double DEFAULT_FILE_MEGABYTES = 2.0;
    private static final String LIMITED = MultipartSizeFilter.class.getName() + ".LIMITED";

    private static final AuthenticationTrustResolver TRUST_RESOLVER =
            new AuthenticationTrustResolverImpl();

    @Override
    public void init(FilterConfig filterConfig) {
        // nothing to configure
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response,
                         FilterChain chain) throws IOException, ServletException {

        // on a FORWARD the body was already limited, and struts2 has to see
        // its own wrapper again or it parses the spent body a second time
        if (request.getAttribute(LIMITED) != null) {
            chain.doFilter(request, response);
            return;
        }
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        String contentType = httpRequest.getContentType();
        if (contentType == null
                || !contentType.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
            chain.doFilter(request, response);
            return;
        }

        // No Roller upload form is reachable without logging in, so a multipart
        // request from an anonymous caller is never legitimate. Refuse it before
        // the body is parsed.
        if (!isAuthenticated()) {
            LOG.warn("Refusing a multipart request from an unauthenticated caller to "
                    + httpRequest.getRequestURI());
            ((HttpServletResponse) response).sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        long limit = maxRequestBytes();
        if (httpRequest.getContentLengthLong() > limit) {
            LOG.warn("Refusing a multipart request of " + httpRequest.getContentLengthLong()
                    + " bytes; the limit is " + limit
                    + " bytes (uploads.file.maxsize, uploads.maxFilesPerRequest)");
            HttpServletResponse httpResponse = (HttpServletResponse) response;
            httpResponse.sendError(
                    HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
                    I18nMessages.getMessages(httpRequest.getLocale())
                            .getString("error.postTooLarge"));
            return;
        }

        request.setAttribute(LIMITED, Boolean.TRUE);
        // the declared length may be absent, so count what is actually read
        ServletInputStream input = new LimitedInputStream(httpRequest.getInputStream(), limit);
        chain.doFilter(new HttpServletRequestWrapper(httpRequest) {
            @Override
            public ServletInputStream getInputStream() {
                return input;
            }
        }, response);
    }

    /** @return true when the request carries an authenticated, non-anonymous user */
    private static boolean isAuthenticated() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && !TRUST_RESOLVER.isAnonymous(auth);
    }

    /** @return the largest multipart request the current upload setting allows */
    static long maxRequestBytes() {
        double megabytes = DEFAULT_FILE_MEGABYTES;
        String value = WebloggerRuntimeConfig.getProperty("uploads.file.maxsize");
        if (value != null) {
            try {
                double configured = Double.parseDouble(value.trim());
                if (configured > 0) {
                    megabytes = configured;
                }
            } catch (NumberFormatException e) {
                LOG.debug("uploads.file.maxsize is not a number, using the default");
            }
        }
        if (Double.isInfinite(megabytes)) {
            return Long.MAX_VALUE;
        }
        double perFile = Math.ceil(megabytes * MIB);
        if (perFile >= Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }
        try {
            return Math.addExact(Math.multiplyExact((long) perFile, (long) MediaFileAdd.maxFilesPerRequest()), FORM_BYTES);
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }

    @Override
    public void destroy() {
        // nothing to release
    }

    /** Fails a read once more than the limit has been read. */
    private static final class LimitedInputStream extends ServletInputStream {

        private final ServletInputStream input;
        private final long limit;
        private long count = 0;

        LimitedInputStream(ServletInputStream input, long limit) {
            this.input = input;
            this.limit = limit;
        }

        private void counted(long n) throws IOException {
            if (n > 0) {
                count += n;
                if (count > limit) {
                    throw new IOException("Multipart request is larger than " + limit + " bytes");
                }
            }
        }

        @Override
        public int read() throws IOException {
            int b = input.read();
            if (b >= 0) {
                counted(1);
            }
            return b;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int n = input.read(buffer, offset, length);
            counted(n);
            return n;
        }

        @Override
        public boolean isFinished() {
            return input.isFinished();
        }

        @Override
        public boolean isReady() {
            return input.isReady();
        }

        @Override
        public void setReadListener(ReadListener listener) {
            input.setReadListener(listener);
        }
    }
}
