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

package org.apache.roller.weblogger.ui.core.filters;

import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.ui.core.security.BootstrapSecurity;

/** Prevents anonymous access to installer and first-user actions. */
public class BootstrapSecurityFilter implements Filter {
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest r = (HttpServletRequest) req;
        HttpServletResponse p = (HttpServletResponse) res;
        // check the decoded path too: Struts and Spring Security match it, so
        // an encoded letter such as /oauth2/authoriz%61tion/ reaches them
        String uri = r.getRequestURI();
        String path = (r.getServletPath() == null ? "" : r.getServletPath())
                + (r.getPathInfo() == null ? "" : r.getPathInfo());
        if (path.isEmpty()) {
            path = uri;
        }
        boolean tokenPage = isTokenPage(uri) && isTokenPage(path);
        boolean installer = isInstaller(uri) || isInstaller(path);
        if (installer && !BootstrapSecurity.isCompleted()) {
            if (tokenPage) { chain.doFilter(req, res); return; }
            if (!BootstrapSecurity.isValid(r)) { p.sendRedirect(r.getContextPath() + "/roller-ui/bootstrap-token.rol"); return; }
        }
        // lets OIDC sign-in check the setup token where it creates the account
        HttpServletRequest outer = BootstrapSecurity.enterRequest(r);
        try {
            chain.doFilter(req, res);
        } finally {
            BootstrapSecurity.exitRequest(outer);
        }
    }

    private static boolean isTokenPage(String uri) {
        return uri != null && (uri.endsWith("/bootstrap-token.rol")
                || uri.endsWith("/bootstrap-token!redeem.rol"));
    }

    private static boolean isInstaller(String uri) {
        return uri != null && (isTokenPage(uri) || uri.contains("/roller-ui/install/")
                || uri.endsWith("/roller-ui/register.rol")
                || uri.endsWith("/roller-ui/register!save.rol")
                || uri.endsWith("/roller-ui/setup.rol")
                // OIDC sign-in can provision the first account
                || uri.contains("/oauth2/authorization/")
                || uri.contains("/login/oauth2/code/"));
    }

    public void init(FilterConfig c) { }
    public void destroy() { }
}
