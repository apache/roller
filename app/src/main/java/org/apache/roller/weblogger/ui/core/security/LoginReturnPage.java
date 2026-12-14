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
import java.util.Objects;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.config.WebloggerRuntimeConfig;
import org.apache.roller.weblogger.ui.struts2.util.ValidateSaltInterceptor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.savedrequest.DefaultSavedRequest;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;

/**
 * Remembers the page a signed-out user submitted a form from, so signing in
 * returns them to that page.
 *
 * <p>Spring Security returns a user to the request that needed a login only
 * when it was a GET. A form post is not repeated after login, since its
 * one-time salt is spent and the user may no longer want it, so without this
 * the user would land on the front page. The page comes from the post's
 * {@code Referer}, and only a page of this Roller is accepted.
 *
 * <p>The Referer must name this site as the browser sees it: the request's
 * Host header, its server name and port, or the host of site.absoluteurl.
 * Behind a proxy that passes none of these on (Apache httpd without
 * ProxyPreserveHost and no site.absoluteurl, for example), nothing matches
 * and signing in goes to the front page, as it did before.
 */
final class LoginReturnPage {

    static final String SESSION_ATTRIBUTE = LoginReturnPage.class.getName();

    private static final RequestCache REQUEST_CACHE = new HttpSessionRequestCache();

    private LoginReturnPage() {
    }

    /** Sends the browser to the login page, remembering where a form post came from. */
    static AuthenticationEntryPoint remembering(AuthenticationEntryPoint loginPage) {
        return new AuthenticationEntryPoint() {
            @Override
            public void commence(HttpServletRequest request, HttpServletResponse response,
                    AuthenticationException e) throws IOException, ServletException {
                remember(request, response);
                loginPage.commence(request, response, e);
            }
        };
    }

    static void remember(HttpServletRequest request, HttpServletResponse response) {
        if ("GET".equalsIgnoreCase(request.getMethod())) {
            // Spring Security has saved the GET, unless it was a background
            // request such as an XHR, and a saved GET is the newer request
            if (savedByRequestCache(request, response)) {
                forget(request);
            }
            return;
        }
        String page = pageOfThisSite(request, request.getHeader("Referer"));
        if (page == null) {
            // a newer post from no known page replaces an older one's page
            forget(request);
        } else {
            request.getSession(true).setAttribute(SESSION_ATTRIBUTE, page);
        }
    }

    private static void forget(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(SESSION_ATTRIBUTE);
        }
    }

    /** Whether the request Spring Security saved for after login is this one. */
    private static boolean savedByRequestCache(HttpServletRequest request, HttpServletResponse response) {
        SavedRequest saved = REQUEST_CACHE.getRequest(request, response);
        if (!(saved instanceof DefaultSavedRequest)) {
            return saved != null;
        }
        DefaultSavedRequest savedRequest = (DefaultSavedRequest) saved;
        return "GET".equalsIgnoreCase(savedRequest.getMethod())
                && savedRequest.getRequestURI().equals(request.getRequestURI())
                && Objects.equals(savedRequest.getQueryString(), request.getQueryString());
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
        if (uri.getRawAuthority() == null || !isThisSite(request, uri.getRawAuthority())) {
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
        // a page that showed a form's result has the form's action in its
        // URL, such as cacheInfo!clear.rol, and a GET to it is refused, so
        // return to the action's own page, cacheInfo.rol, instead
        int slash = path.lastIndexOf('/');
        int bang = path.indexOf('!', slash);
        if (bang >= 0) {
            int dot = path.indexOf('.', bang);
            String method = path.substring(bang + 1, dot < 0 ? path.length() : dot);
            if (!ValidateSaltInterceptor.isDisplayMethod(method)) {
                path = path.substring(0, bang) + (dot < 0 ? "" : path.substring(dot));
            }
        }
        return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
    }

    /**
     * Whether {@code authority} is this site's: the request's Host header,
     * the server name and port (which a proxy-aware valve sets from the
     * forwarded host), or the host of site.absoluteurl.
     */
    private static boolean isThisSite(HttpServletRequest request, String authority) {
        String host = request.getHeader("Host");
        if (authority.equalsIgnoreCase(host)) {
            return true;
        }
        int port = request.getServerPort();
        boolean defaultPort = port == 80 && "http".equalsIgnoreCase(request.getScheme())
                || port == 443 && "https".equalsIgnoreCase(request.getScheme());
        String server = defaultPort ? request.getServerName() : request.getServerName() + ":" + port;
        if (authority.equalsIgnoreCase(server)) {
            return true;
        }
        if (WebloggerFactory.isBootstrapped() && WebloggerRuntimeConfig.isAbsoluteContextURLSet()) {
            try {
                String site = new URI(WebloggerRuntimeConfig.getAbsoluteContextURL()).getRawAuthority();
                return authority.equalsIgnoreCase(site);
            } catch (URISyntaxException e) {
                return false;
            }
        }
        return false;
    }
}
