/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.apache.roller.weblogger.ui.core.security;

import java.lang.reflect.Field;

import org.apache.roller.weblogger.ui.core.filters.BootstrapSecurityFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** OIDC sign-in during initial setup, through the setup gate and Spring Security. */
class OidcSetupGateTest {

    private static final String TOKEN_PAGE = "/roller-ui/bootstrap-token.rol";

    /** Roller during setup, with one OIDC provider, "keycloak". */
    @Configuration
    static class SetupWithProvider extends SecurityConfigTest.DuringSetup {
        @Override
        public RollerClientRegistrationRepository clientRegistrationRepository() {
            ClientRegistration keycloak = ClientRegistration.withRegistrationId("keycloak")
                    .clientId("roller").clientSecret("secret")
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                    .scope("openid")
                    .authorizationUri("https://idp.example.com/authorize")
                    .tokenUri("https://idp.example.com/token")
                    .jwkSetUri("https://idp.example.com/jwks")
                    .userNameAttributeName("sub")
                    .build();
            return new RollerClientRegistrationRepository() {
                @Override
                public ClientRegistration findByRegistrationId(String id) {
                    return "keycloak".equals(id) ? keycloak : null;
                }
            };
        }
    }

    private final MockServletContext servletContext = new MockServletContext();
    private AnnotationConfigWebApplicationContext context;
    private FilterChainProxy chain;

    @BeforeEach
    void setUp() throws Exception {
        setCompleted(false);
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(servletContext);
        context.register(SetupWithProvider.class);
        context.refresh();
        chain = context.getBean("springSecurityFilterChain", FilterChainProxy.class);
    }

    @AfterEach
    void tearDown() throws Exception {
        context.close();
        setCompleted(false);
    }

    @Test
    void signInDuringSetupNeedsTheSetupToken() throws Exception {
        assertEquals(TOKEN_PAGE, redirect("/oauth2/authorization/keycloak"));
    }

    @Test
    void anEncodedLetterInTheSignInPathStillNeedsTheSetupToken() throws Exception {
        String target = redirect("/oauth2/authoriz%61tion/keycloak");
        assertEquals(TOKEN_PAGE, target);
    }

    @Test
    void anEncodedLetterInTheCallbackPathStillNeedsTheSetupToken() throws Exception {
        assertEquals(TOKEN_PAGE, redirect("/login/oauth2/code/keycloak?code=c&state=s"));
        assertEquals(TOKEN_PAGE, redirect("/login/oauth2/c%6Fde/keycloak?code=c&state=s"));
    }

    /** Where a request without the setup token is sent, through the gate and Spring Security. */
    private String redirect(String pathAndQuery) throws Exception {
        String raw = pathAndQuery.contains("?") ? pathAndQuery.substring(0, pathAndQuery.indexOf('?')) : pathAndQuery;
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext, "GET", raw);
        // the container decodes the servlet path, but not the request URI
        request.setServletPath(java.net.URLDecoder.decode(raw, java.nio.charset.StandardCharsets.UTF_8));
        if (pathAndQuery.contains("?")) {
            String query = pathAndQuery.substring(pathAndQuery.indexOf('?') + 1);
            request.setQueryString(query);
            for (String pair : query.split("&")) {
                String[] kv = pair.split("=", 2);
                request.addParameter(kv[0], kv.length > 1 ? kv[1] : "");
            }
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain end = new MockFilterChain();
        new BootstrapSecurityFilter().doFilter(request, response,
                (req, res) -> chain.doFilter(req, res, end));
        String target = response.getRedirectedUrl();
        assertTrue(target != null, pathAndQuery + " was not redirected (status " + response.getStatus() + ")");
        return target.startsWith(TOKEN_PAGE) ? TOKEN_PAGE : target;
    }

    private static void setCompleted(boolean completed) throws Exception {
        Field field = BootstrapSecurity.class.getDeclaredField("completed");
        field.setAccessible(true);
        field.set(null, completed);
    }
}
