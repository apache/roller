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

package org.apache.roller.weblogger.webservices.atomprotocol;

import org.apache.roller.weblogger.business.URLStrategy;
import org.apache.roller.weblogger.business.UserManager;
import org.apache.roller.weblogger.business.Weblogger;
import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.config.AuthMethod;
import org.apache.roller.weblogger.config.WebloggerConfig;
import org.apache.roller.weblogger.config.WebloggerRuntimeConfig;
import org.apache.roller.weblogger.pojos.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.apache.roller.weblogger.ui.core.RollerContext;

class RollerAtomHandlerTest {

    private static final String USER_NAME = "alice";
    private static final String PASSWORD = "test-password";

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private Weblogger weblogger;

    @Mock
    private UserManager userManager;

    @Mock
    private URLStrategy urlStrategy;

    @BeforeEach
    void setUp() throws Exception {
        MockitoAnnotations.openMocks(this);

        User user = new User();
        user.setUserName(USER_NAME);
        user.setPassword(PASSWORD);
        user.setEnabled(true);

        when(weblogger.getUserManager()).thenReturn(userManager);
        when(weblogger.getUrlStrategy()).thenReturn(urlStrategy);
        when(urlStrategy.getAtomProtocolURL(true)).thenReturn("https://example.test/app");
        when(userManager.getUserByUserName(USER_NAME)).thenReturn(user);
    }

    @Test
    void wsseAuthenticationModeIsRejected() throws Exception {
        String created = Instant.now().toString();
        byte[] nonce = "test-nonce".getBytes(StandardCharsets.UTF_8);
        MessageDigest digester = MessageDigest.getInstance("SHA-1");
        digester.update(nonce);
        digester.update(created.getBytes(StandardCharsets.UTF_8));
        digester.update(PASSWORD.getBytes(StandardCharsets.UTF_8));
        String digest = Base64.getEncoder().encodeToString(digester.digest());
        when(request.getHeader("X-WSSE")).thenReturn(
                "UsernameToken Username=\"" + USER_NAME
                + "\", PasswordDigest=\"" + digest
                + "\", Nonce=\"" + Base64.getEncoder().encodeToString(nonce)
                + "\", Created=\"" + created + "\"");

        try (MockedStatic<WebloggerFactory> factory = mockStatic(WebloggerFactory.class);
             MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class)) {
            factory.when(WebloggerFactory::getWeblogger).thenReturn(weblogger);
            config.when(() -> WebloggerRuntimeConfig.getProperty("webservices.atomPubAuth"))
                    .thenReturn("wsse");

            RollerAtomHandler handler = new RollerAtomHandler(request, response);

            assertNull(handler.getAuthenticatedUsername());
            verify(request, never()).getHeader("Authorization");
        }
    }

    @Test
    void basicAuthenticationAcceptsNormalizedMethodAndUsesResolvedUser() {
        String credentials = Base64.getEncoder().encodeToString(
                (USER_NAME + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));
        when(request.getHeader("Authorization")).thenReturn("Basic " + credentials);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.matches(PASSWORD, PASSWORD)).thenReturn(true);

        try (MockedStatic<WebloggerFactory> factory = mockStatic(WebloggerFactory.class);
             MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class);
             MockedStatic<RollerContext> context = mockStatic(RollerContext.class)) {
            factory.when(WebloggerFactory::getWeblogger).thenReturn(weblogger);
            config.when(() -> WebloggerRuntimeConfig.getProperty("webservices.atomPubAuth"))
                    .thenReturn("  BaSiC  ");
            context.when(RollerContext::getPasswordEncoder).thenReturn(encoder);

            RollerAtomHandler handler = new RollerAtomHandler(request, response);

            assertNotNull(handler.getAuthenticatedUsername());
        }
    }

    /** With only OpenID Connect login, accounts have no password to check. */
    @Test
    void basicAuthIsRefusedWhenOnlyOidcLoginIsAllowed() {
        String credentials = Base64.getEncoder().encodeToString(
                (USER_NAME + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));
        when(request.getHeader("Authorization")).thenReturn("Basic " + credentials);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.matches(PASSWORD, PASSWORD)).thenReturn(true);

        try (MockedStatic<WebloggerFactory> factory = mockStatic(WebloggerFactory.class);
             MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class);
             MockedStatic<RollerContext> context = mockStatic(RollerContext.class);
             MockedStatic<WebloggerConfig> startup = mockStatic(WebloggerConfig.class)) {
            startup.when(WebloggerConfig::getAuthMethod).thenReturn(AuthMethod.OIDC);
            factory.when(WebloggerFactory::getWeblogger).thenReturn(weblogger);
            config.when(() -> WebloggerRuntimeConfig.getProperty("webservices.atomPubAuth"))
                    .thenReturn("  BaSiC  ");
            context.when(RollerContext::getPasswordEncoder).thenReturn(encoder);

            RollerAtomHandler handler = new RollerAtomHandler(request, response);

            assertNull(handler.getAuthenticatedUsername());
        }
    }

    @Test
    void nullAuthenticationMethodIsRejected() {
        try (MockedStatic<WebloggerFactory> factory = mockStatic(WebloggerFactory.class);
             MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class)) {
            factory.when(WebloggerFactory::getWeblogger).thenReturn(weblogger);
            config.when(() -> WebloggerRuntimeConfig.getProperty("webservices.atomPubAuth"))
                    .thenReturn(null);

            RollerAtomHandler handler = new RollerAtomHandler(request, response);

            assertNull(handler.getAuthenticatedUsername());
            verify(request, never()).getHeader("Authorization");
        }
    }

    @Test
    void managementUrisAreClassified() {
        try (MockedStatic<WebloggerFactory> factory = mockStatic(WebloggerFactory.class);
             MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class)) {
            factory.when(WebloggerFactory::getWeblogger).thenReturn(weblogger);
            RollerAtomHandler handler = new RollerAtomHandler(request, response);

            for (String collection : new String[] {"templates", "categories"}) {
                assertTrue(handler.isCollectionURI(atomRequest("/blog/" + collection)), collection);
            }
            for (String member : new String[] {"template", "category"}) {
                assertTrue(RollerAtomHandler.isEntryPath("/blog/" + member + "/abc"), member);
                assertFalse(RollerAtomHandler.isEntryPath("/blog/" + member), member);
            }
            // comments are not managed over AtomPub
            assertFalse(handler.isCollectionURI(atomRequest("/blog/comments")));
            assertFalse(RollerAtomHandler.isEntryPath("/blog/comment/abc"));
            assertTrue(handler.isCategoriesDocURI(atomRequest("/blog/categories.atomcat")));
            assertFalse(handler.isCategoriesDocURI(atomRequest("/blog/categories")));
            assertFalse(handler.isCollectionURI(atomRequest("/blog/categories.atomcat")));
        }
    }

    @Test
    void entryOnlyCollectionsRefuseMedia() {
        try (MockedStatic<WebloggerFactory> factory = mockStatic(WebloggerFactory.class);
             MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class)) {
            factory.when(WebloggerFactory::getWeblogger).thenReturn(weblogger);
            RollerAtomHandler handler = new RollerAtomHandler(request, response);

            for (String collection : new String[] {"templates", "categories"}) {
                AtomException refused = assertThrows(AtomException.class, () ->
                        handler.postMedia(atomRequest("/blog/" + collection), new AtomEntry()));
                assertEquals(HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE, refused.getStatus());
            }
        }
    }

    private static AtomRequest atomRequest(String pathInfo) {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getPathInfo()).thenReturn(pathInfo);
        return new AtomRequest(req, null);
    }
}
