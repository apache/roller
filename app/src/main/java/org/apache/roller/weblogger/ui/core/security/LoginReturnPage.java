/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.roller.weblogger.ui.core.security;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/**
 * Remembers the page a signed-out user submitted a form from, so signing in
 * returns them to that page.
 *
 * <p>Spring Security returns a user to the request that needed a login only
 * when it was a GET. A form post is not repeated after login, since its
 * one-time salt is spent and the user may no longer want it, so without this
 * the user would land on the front page. The page comes from the post's
 * {@code Referer}, and only a page of this Roller is accepted.
 */
final class LoginReturnPage {

    static final String SESSION_ATTRIBUTE = LoginReturnPage.class.getName();

    private LoginReturnPage() {
    }

    /** Sends the browser to the login page, remembering where a form post came from. */
    static AuthenticationEntryPoint remembering(AuthenticationEntryPoint loginPage) {
        return new AuthenticationEntryPoint() {
            @Override
            public void commence(HttpServletRequest request, HttpServletResponse response,
                    AuthenticationException e) throws IOException, ServletException {
                remember(request);
                loginPage.commence(request, response, e);
            }
        };
    }

    static void remember(HttpServletRequest request) {
        if ("GET".equalsIgnoreCase(request.getMethod())) {
            // Spring Security saves a GET itself, and it is the newer request
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.removeAttribute(SESSION_ATTRIBUTE);
            }
            return;
        }
        String page = pageOfThisSite(request, request.getHeader("Referer"));
        if (page != null) {
            request.getSession(true).setAttribute(SESSION_ATTRIBUTE, page);
        }
    }

    /** The remembered page, which is forgotten once taken, or null. */
    static String take(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object page = session.getAttribute(SESSION_ATTRIBUTE);
        session.removeAttribute(SESSION_ATTRIBUTE);
        return page instanceof String ? (String) page : null;
    }

    /**
     * The path and query of {@code url} when it is a page of the Roller that
     * received {@code request}, other than the login and logout pages;
     * otherwise null.
     */
    static String pageOfThisSite(HttpServletRequest request, String url) {
        if (url == null) {
            return null;
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            return null;
        }
        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return null;
        }
        if (uri.getRawAuthority() == null || !uri.getRawAuthority().equalsIgnoreCase(host(request))) {
            return null;
        }
        String path = uri.getRawPath();
        String context = request.getContextPath();
        // "//" and "\" would make the redirect leave the site
        if (path == null || !path.startsWith(context + "/") || path.startsWith("//") || path.contains("\\")) {
            return null;
        }
        String page = path.substring(context.length());
        if (page.startsWith("/roller-ui/login") || page.startsWith("/roller-ui/logout")
                || page.startsWith("/roller_j_security_check")) {
            return null;
        }
        return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
    }

    private static String host(HttpServletRequest request) {
        String host = request.getHeader("Host");
        if (host != null) {
            return host;
        }
        int port = request.getServerPort();
        boolean defaultPort = port == 80 && "http".equalsIgnoreCase(request.getScheme())
                || port == 443 && "https".equalsIgnoreCase(request.getScheme());
        return defaultPort ? request.getServerName() : request.getServerName() + ":" + port;
    }
}
