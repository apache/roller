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

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.Cookie;
import org.apache.roller.weblogger.business.PropertiesManager;
import org.apache.roller.weblogger.business.Weblogger;
import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.config.WebloggerConfig;
import org.apache.roller.weblogger.pojos.RuntimeConfigProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.ldap.authentication.LdapAuthenticationProvider;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.authentication.AbstractAuthenticationProcessingFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.rememberme.RememberMeAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * Sends requests through the filter chain SecurityConfig builds.
 *
 * <p>The request table was recorded from the security.xml this configuration
 * replaced, so it also checks that the move kept Roller's behaviour. The
 * deliberate changes since: the login form needs Spring's CSRF token, and a
 * POST that needed a login isn't repeated after it.
 */
class SecurityConfigTest {

    private static final String PASS = "PASS";
    private static final String LOGIN = "302 /roller-ui/login.rol";

    /**
     * Roller's configuration, taking each login's admin role as it is. The
     * logins here have no Roller users; AdministratorRoleTest covers the
     * lookup.
     */
    @Configuration
    static class AsConfigured extends SecurityConfig {
        @Override
        boolean isAdministrator(Authentication login) {
            return true;
        }
    }

    /** A Roller where the users of logins that carry the admin role are no longer administrators. */
    @Configuration
    static class AdminRoleTakenAway extends SecurityConfig {
        static final AtomicInteger checks = new AtomicInteger();

        @Override
        boolean isAdministrator(Authentication login) {
            checks.incrementAndGet();
            return false;
        }
    }

    /** A configuration whose database login knows one editor, bob/secret, on a Roller that is set up. */
    @Configuration
    static class WithUser extends AsConfigured {
        @Override
        boolean setupInProgress() {
            return false;
        }

        @Override
        UserDetailsService userDetailsService() {
            return new InMemoryUserDetailsManager(User.withUsername("bob")
                    .password(RollerPasswordEncoders.create().encode("secret"))
                    .authorities("editor").build());
        }
    }

    /** A Roller still being installed. */
    @Configuration
    static class DuringSetup extends AsConfigured {
        @Override
        boolean setupInProgress() {
            return true;
        }
    }

    /** One editor, carol/secret, whose password is an unsalted SHA-1 hash from an old Roller. */
    @Configuration
    static class WithLegacyUser extends AsConfigured {
        static final InMemoryUserDetailsManager USERS = new InMemoryUserDetailsManager();

        @Override
        UserDetailsService userDetailsService() {
            return USERS;
        }
    }

    private final MockServletContext servletContext = new MockServletContext();
    private final Map<String, String> savedProperties = new HashMap<>();
    private AnnotationConfigWebApplicationContext context;

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        if (context != null) {
            context.close();
        }
        Properties config = config();
        savedProperties.forEach((k, v) -> {
            if (v == null) {
                config.remove(k);
            } else {
                config.setProperty(k, v);
            }
        });
    }

    @TestFactory
    Stream<DynamicTest> requestsAreHandledAsBefore() {
        String[][] table = {
            // method, path, role, dispatcher, outcome
            {"GET", "/roller-ui/login.rol", "", "REQUEST", PASS},
            {"GET", "/roller-ui/register.rol", "", "REQUEST", PASS},
            {"GET", "/roller-ui/menu.rol", "", "REQUEST", LOGIN},
            {"GET", "/roller-ui/menu.rol", "editor", "REQUEST", PASS},
            {"GET", "/roller-ui/login-redirect.rol", "", "REQUEST", LOGIN},
            {"GET", "/roller-ui/login-redirect.rol", "editor", "REQUEST", PASS},
            {"GET", "/roller-ui/profile.rol", "", "REQUEST", LOGIN},
            {"POST", "/roller-ui/profile!save.rol", "editor", "REQUEST", PASS},
            {"GET", "/roller-ui/createWeblog.rol", "", "REQUEST", LOGIN},
            {"GET", "/roller-ui/authoring/entries.rol", "", "REQUEST", LOGIN},
            {"GET", "/roller-ui/authoring/entries.rol", "editor", "REQUEST", PASS},
            {"POST", "/roller-ui/authoring/entryEdit!save.rol", "editor", "REQUEST", PASS},
            {"GET", "/roller-ui/admin/userAdmin.rol", "", "REQUEST", LOGIN},
            {"GET", "/roller-ui/admin/userAdmin.rol", "editor", "REQUEST", "403 null"},
            {"GET", "/roller-ui/admin/userAdmin.rol", "admin", "REQUEST", PASS},
            {"GET", "/rewrite-status", "", "REQUEST", LOGIN},
            {"GET", "/rewrite-status", "editor", "REQUEST", "403 null"},
            {"GET", "/rewrite-status", "admin", "REQUEST", PASS},
            {"GET", "/myblog/entry/hello", "", "REQUEST", PASS},
            {"GET", "/myblog/feed/entries/atom", "", "REQUEST", PASS},
            {"GET", "/styles/roller.css", "", "REQUEST", PASS},
            {"GET", "/images/x.png", "", "REQUEST", PASS},
            {"GET", "/scripts/x.js", "", "REQUEST", PASS},
            {"GET", "/logout", "", "REQUEST", PASS},
            {"GET", "/login", "", "REQUEST", PASS},
            {"GET", "/login/oauth2/code/keycloak", "", "REQUEST", "302 /roller-ui/login.rol?error=oidc"},
            {"GET", "/roller-ui/rendering/page/myblog", "", "FORWARD", PASS},
            {"GET", "/roller-ui/rendering/page/myblog", "", "ERROR", PASS},
            {"GET", "/roller-ui/menu.rol", "", "FORWARD", LOGIN},
            {"GET", "/roller-ui/admin/userAdmin.rol", "editor", "FORWARD", "403 null"},
            {"GET", "/rd/entry/fran%C3%A7ais", "", "REQUEST", PASS},
            {"GET", "/rd/category/Java+Stuff", "", "REQUEST", PASS},
            {"GET", "/rd/category/Java%20Stuff", "", "REQUEST", PASS},
            {"GET", "/rd/entry/hello;jsessionid=ABC123", "", "REQUEST", "400 null"},
            {"GET", "/rd/a%2Fb", "", "REQUEST", "400 null"},
        };
        return Stream.of(table).map(row -> DynamicTest.dynamicTest(String.join(" ", row[0], row[1], row[2], row[3]),
                () -> {
                    FilterChainProxy chain = chain(AsConfigured.class);
                    MockHttpServletRequest request = request(row[0], row[1], row[2]);
                    request.setDispatcherType(DispatcherType.valueOf(row[3]));
                    assertEquals(row[4], outcome(chain, request, new MockHttpServletResponse()));
                }));
    }

    @Test
    void pagesGetSecurityHeadersButStaticFilesAndAnonymousPagesNoSession() throws Exception {
        FilterChainProxy chain = chain(AsConfigured.class);

        MockHttpServletRequest page = request("GET", "/myblog/entry/hello", "");
        MockHttpServletResponse pageResponse = new MockHttpServletResponse();
        assertEquals(PASS, outcome(chain, page, pageResponse));
        assertEquals("SAMEORIGIN", pageResponse.getHeader("X-Frame-Options"));
        assertEquals("nosniff", pageResponse.getHeader("X-Content-Type-Options"));
        assertNull(page.getSession(false), "an anonymous page must not create a session");

        MockHttpServletResponse styleResponse = new MockHttpServletResponse();
        assertEquals(PASS, outcome(chain, request("GET", "/images/roller-logo.png", ""), styleResponse));
        assertTrue(styleResponse.getHeaderNames().isEmpty(), "static files bypass Spring Security");
    }

    @Test
    void rollersStaticFilesSkipTheChain() throws Exception {
        FilterChainProxy chain = chain(AsConfigured.class);
        for (String path : new String[] {"/roller-ui/styles/roller.css", "/roller-ui/scripts/date-fields.js",
                "/roller-ui/images/feather.svg", "/roller-ui/theme/tan/menutab-sel.gif", "/theme/scripts/roller.js",
                "/webjars/jquery/4.0.0/jquery.min.js", "/images/roller-logo.png"}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            assertEquals(PASS, outcome(chain, request("GET", path, ""), response), path);
            assertTrue(response.getHeaderNames().isEmpty(), path + " can be cached: " + response.getHeaderNames());
        }
    }

    @Test
    void loginReturnsToTheSavedRequest() throws Exception {
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpSession session = new MockHttpSession(servletContext);

        MockHttpServletRequest page = request("GET", "/roller-ui/authoring/entries.rol", "");
        page.setQueryString("weblog=myblog");
        page.setSession(session);
        assertEquals(LOGIN, outcome(chain, page, new MockHttpServletResponse()));

        MockHttpServletResponse wrong = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "wrong", session), wrong);
        assertEquals("/roller-ui/login.rol?error=true", wrong.getRedirectedUrl());
        assertTrue(wrong.getHeaders("Set-Cookie").isEmpty(), "no remember-me cookie when it is off");

        MockHttpServletResponse right = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), right);
        assertEquals("http://localhost/roller-ui/authoring/entries.rol?weblog=myblog&continue",
                right.getRedirectedUrl());
    }

    @Test
    void aPostThatNeedsALoginIsNotReplayed() throws Exception {
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpSession session = new MockHttpSession(servletContext);

        // an author whose session timed out submits a form; its one-time salt
        // can't be used again, so the login doesn't send the browser back to it
        MockHttpServletRequest post = request("POST", "/roller-ui/authoring/entryEdit!save.rol", "");
        post.setQueryString("weblog=myblog");
        post.setSession(session);
        assertEquals(LOGIN, outcome(chain, post, new MockHttpServletResponse()));

        MockHttpServletResponse right = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), right);
        assertEquals("/", right.getRedirectedUrl());
    }

    @Test
    void aPostThatNeedsALoginReturnsToThePageItCameFrom() throws Exception {
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpSession session = new MockHttpSession(servletContext);

        // signed out in another tab, then clicked Clear on the cache page
        MockHttpServletRequest post = request("POST", "/roller-ui/admin/cacheInfo!clear.rol", "");
        post.addHeader("Referer", "http://localhost/roller-ui/admin/cacheInfo.rol?tab=1");
        post.setSession(session);
        assertEquals(LOGIN, outcome(chain, post, new MockHttpServletResponse()));

        // back to the page, without clearing the cache
        MockHttpServletResponse right = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), right);
        assertEquals("/roller-ui/admin/cacheInfo.rol?tab=1", right.getRedirectedUrl());

        // only once
        MockHttpServletResponse again = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), again);
        assertEquals("/", again.getRedirectedUrl());
    }

    @Test
    void aPostOnlyReturnsToAPageOfThisSite() throws Exception {
        for (String referer : List.of("https://evil.example/roller-ui/menu.rol",
                "http://localhost.evil.example/roller-ui/menu.rol",
                "http://localhost//evil.example/roller-ui/menu.rol",
                "http://localhost/\\evil.example/roller-ui/menu.rol",
                "javascript:alert(1)",
                "http://localhost/roller-ui/login.rol?error=true",
                "not a url")) {
            FilterChainProxy chain = chain(WithUser.class);
            MockHttpSession session = new MockHttpSession(servletContext);
            MockHttpServletRequest post = request("POST", "/roller-ui/authoring/entryEdit!save.rol", "");
            post.addHeader("Referer", referer);
            post.setSession(session);
            assertEquals(LOGIN, outcome(chain, post, new MockHttpServletResponse()), referer);

            MockHttpServletResponse right = new MockHttpServletResponse();
            outcome(chain, login(chain, "bob", "secret", session), right);
            assertEquals("/", right.getRedirectedUrl(), referer);
        }
    }

    @Test
    void aLaterPageThatNeedsALoginWinsOverAnEarlierPost() throws Exception {
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpSession session = new MockHttpSession(servletContext);

        MockHttpServletRequest post = request("POST", "/roller-ui/admin/cacheInfo!clear.rol", "");
        post.addHeader("Referer", "http://localhost/roller-ui/admin/cacheInfo.rol");
        post.setSession(session);
        assertEquals(LOGIN, outcome(chain, post, new MockHttpServletResponse()));

        MockHttpServletRequest page = request("GET", "/roller-ui/authoring/entries.rol", "");
        page.setQueryString("weblog=myblog");
        page.setSession(session);
        assertEquals(LOGIN, outcome(chain, page, new MockHttpServletResponse()));

        MockHttpServletResponse right = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), right);
        assertEquals("http://localhost/roller-ui/authoring/entries.rol?weblog=myblog&continue",
                right.getRedirectedUrl());
    }

    @Test
    void aPostFromAFormsResultPageReturnsToTheActionsPage() throws Exception {
        // the result of Clear is shown at cacheInfo!clear.rol, which a GET may not call
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpSession session = new MockHttpSession(servletContext);
        MockHttpServletRequest post = request("POST", "/roller-ui/admin/cacheInfo!clear.rol", "");
        post.addHeader("Referer", "http://localhost/roller-ui/admin/cacheInfo!clear.rol");
        post.setSession(session);
        assertEquals(LOGIN, outcome(chain, post, new MockHttpServletResponse()));

        MockHttpServletResponse right = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), right);
        assertEquals("/roller-ui/admin/cacheInfo.rol", right.getRedirectedUrl());

        // a page shown by a display method is still returned to
        MockHttpSession another = new MockHttpSession(servletContext);
        MockHttpServletRequest edit = request("POST", "/roller-ui/authoring/entryEdit!save.rol", "");
        edit.addHeader("Referer", "http://localhost/roller-ui/authoring/entryEdit!edit.rol?weblog=myblog");
        edit.setSession(another);
        assertEquals(LOGIN, outcome(chain, edit, new MockHttpServletResponse()));
        MockHttpServletResponse back = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", another), back);
        assertEquals("/roller-ui/authoring/entryEdit!edit.rol?weblog=myblog", back.getRedirectedUrl());
    }

    @Test
    void aPostReturnsToAPageUnderTheContextPath() throws Exception {
        Map<String, String> cases = new LinkedHashMap<>();
        cases.put("http://localhost/roller/roller-ui/admin/cacheInfo.rol", "/roller/roller-ui/admin/cacheInfo.rol");
        cases.put("http://localhost/roller/roller-ui/admin/cacheInfo!clear.rol", "/roller/roller-ui/admin/cacheInfo.rol");
        cases.put("http://localhost/rollerevil/roller-ui/menu.rol", "/roller/");
        cases.put("http://localhost/roller/roller-ui/login.rol", "/roller/");
        cases.put("http://localhost/roller/roller-ui/logout.rol", "/roller/");
        for (Map.Entry<String, String> c : cases.entrySet()) {
            FilterChainProxy chain = chain(WithUser.class);
            MockHttpSession session = new MockHttpSession(servletContext);
            MockHttpServletRequest post = request("POST", "/roller/roller-ui/admin/cacheInfo!clear.rol", "");
            post.setContextPath("/roller");
            post.setServletPath("/roller-ui/admin/cacheInfo!clear.rol");
            post.addHeader("Referer", c.getKey());
            post.setSession(session);
            assertEquals("302 /roller/roller-ui/login.rol",
                    outcome(chain, post, new MockHttpServletResponse()), c.getKey());

            MockHttpServletRequest login = login(chain, "bob", "secret", session);
            login.setContextPath("/roller");
            login.setRequestURI("/roller/roller_j_security_check");
            login.setServletPath("/roller_j_security_check");
            MockHttpServletResponse right = new MockHttpServletResponse();
            outcome(chain, login, right);
            assertEquals(c.getValue(), right.getRedirectedUrl(), c.getKey());
        }
    }

    @Test
    void aBackgroundRequestDoesNotForgetThePage() throws Exception {
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpSession session = new MockHttpSession(servletContext);
        MockHttpServletRequest post = request("POST", "/roller-ui/admin/cacheInfo!clear.rol", "");
        post.addHeader("Referer", "http://localhost/roller-ui/admin/cacheInfo.rol");
        post.setSession(session);
        assertEquals(LOGIN, outcome(chain, post, new MockHttpServletResponse()));

        // Spring Security doesn't save an XHR, so it isn't returned to either
        MockHttpServletRequest xhr = request("GET", "/roller-ui/authoring/commentdata", "");
        xhr.addHeader("X-Requested-With", "XMLHttpRequest");
        xhr.setSession(session);
        outcome(chain, xhr, new MockHttpServletResponse());

        MockHttpServletResponse right = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), right);
        assertEquals("/roller-ui/admin/cacheInfo.rol", right.getRedirectedUrl());
    }

    @Test
    void aPostReturnsToItsPageBehindAProxy() throws Exception {
        // the proxy passes its upstream address as Host, and the server name
        // comes from the forwarded host
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpSession session = new MockHttpSession(servletContext);
        MockHttpServletRequest post = new MockHttpServletRequest(servletContext, "POST",
                "/roller-ui/admin/cacheInfo!clear.rol") {
            @Override
            public String getServerName() {
                return "blog.example.com";
            }

            @Override
            public int getServerPort() {
                return 443;
            }
        };
        post.setScheme("https");
        post.addHeader("Host", "localhost:8080");
        post.addHeader("Referer", "https://blog.example.com/roller-ui/admin/cacheInfo.rol");
        post.setSession(session);
        assertEquals(LOGIN, outcome(chain, post, new MockHttpServletResponse()));

        MockHttpServletResponse right = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), right);
        assertEquals("/roller-ui/admin/cacheInfo.rol", right.getRedirectedUrl());
    }

    @Test
    void aPostReturnsToItsPageBehindAProxyThatPassesNoHost() throws Exception {
        // without a proxy-aware valve, the request only knows the upstream
        // address, so the site's absolute URL tells it the Referer is this site
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpSession session = new MockHttpSession(servletContext);
        MockHttpServletRequest post = request("POST", "/roller-ui/admin/cacheInfo!clear.rol", "");
        post.addHeader("Host", "localhost:8080");
        post.addHeader("Referer", "https://blog.example.com/roller-ui/admin/cacheInfo.rol");
        post.setSession(session);

        PropertiesManager properties = mock(PropertiesManager.class);
        when(properties.getProperty("site.absoluteurl")).thenReturn(
                new RuntimeConfigProperty("site.absoluteurl", "https://blog.example.com"));
        Weblogger weblogger = mock(Weblogger.class);
        when(weblogger.getPropertiesManager()).thenReturn(properties);
        try (MockedStatic<WebloggerFactory> factory = mockStatic(WebloggerFactory.class)) {
            factory.when(WebloggerFactory::isBootstrapped).thenReturn(true);
            factory.when(WebloggerFactory::getWeblogger).thenReturn(weblogger);
            assertEquals(LOGIN, outcome(chain, post, new MockHttpServletResponse()));
        }

        MockHttpServletResponse right = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), right);
        assertEquals("/roller-ui/admin/cacheInfo.rol", right.getRedirectedUrl());
    }

    @Test
    void aLaterPostFromNoKnownPageWinsOverAnEarlierPost() throws Exception {
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpSession session = new MockHttpSession(servletContext);
        MockHttpServletRequest post = request("POST", "/roller-ui/admin/cacheInfo!clear.rol", "");
        post.addHeader("Referer", "http://localhost/roller-ui/admin/cacheInfo.rol");
        post.setSession(session);
        assertEquals(LOGIN, outcome(chain, post, new MockHttpServletResponse()));

        MockHttpServletRequest later = request("POST", "/roller-ui/authoring/entryEdit!save.rol", "");
        later.setSession(session);
        assertEquals(LOGIN, outcome(chain, later, new MockHttpServletResponse()));

        MockHttpServletResponse right = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", session), right);
        assertEquals("/", right.getRedirectedUrl());
    }

    @Test
    void loginNeedsTheLoginPageToken() throws Exception {
        FilterChainProxy chain = chain(WithUser.class);
        MockHttpServletRequest login = request("POST", "/roller_j_security_check", "");
        login.setParameter("j_username", "bob");
        login.setParameter("j_password", "secret");

        MockHttpServletResponse response = new MockHttpServletResponse();
        outcome(chain, login, response);
        assertEquals("/roller-ui/login.rol?error=expired", response.getRedirectedUrl());
    }

    @Test
    void loginFromAnExpiredLoginPageGoesBackToTheLoginPage() throws Exception {
        FilterChainProxy chain = chain(WithUser.class);
        // the token came with a session that has since timed out
        MockHttpServletRequest login = login(chain, "bob", "secret", new MockHttpSession(servletContext));
        login.setSession(new MockHttpSession(servletContext));

        MockHttpServletResponse response = new MockHttpServletResponse();
        outcome(chain, login, response);
        assertEquals("/roller-ui/login.rol?error=expired", response.getRedirectedUrl());

        // the login page then gives a fresh token, and logging in works
        MockHttpServletResponse retry = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", (MockHttpSession) login.getSession()), retry);
        assertEquals("/", retry.getRedirectedUrl());
    }

    @Test
    void otherRefusedPostsStillGetTheAccessDeniedPage() throws Exception {
        FilterChainProxy chain = chain(WithUser.class);
        assertEquals("403 null", outcome(chain,
                request("POST", "/roller-ui/admin/userAdmin.rol", "editor"), new MockHttpServletResponse()));
    }

    @Test
    void loginUpgradesAnOldPasswordEncoding() throws Exception {
        setProperty("passwds.encryption.enabled", "true");
        setProperty("passwds.encryption.algorithm", "bcrypt");
        setProperty("passwds.encryption.lazyUpgradeFrom", "SHA");
        String sha1 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1")
                .digest("secret".getBytes(StandardCharsets.UTF_8)));
        WithLegacyUser.USERS.createUser(User.withUsername("carol").password(sha1).authorities("editor").build());
        try {
            FilterChainProxy chain = chain(WithLegacyUser.class);
            MockHttpServletResponse response = new MockHttpServletResponse();
            outcome(chain, login(chain, "carol", "secret", new MockHttpSession(servletContext)), response);

            assertEquals("/", response.getRedirectedUrl());
            assertTrue(WithLegacyUser.USERS.loadUserByUsername("carol").getPassword().startsWith("{bcrypt}"));
        } finally {
            WithLegacyUser.USERS.deleteUser("carol");
        }
    }

    @Test
    void loginUsesTheSharedPasswordEncoder() throws Exception {
        context = context(WithUser.class);
        PasswordEncoder encoder = context.getBean(PasswordEncoder.class);
        // test configuration stores new passwords without encryption
        assertTrue(encoder.encode("x").startsWith("{noop}"));
        assertTrue(encoder.matches("x", RollerPasswordEncoders.create().encode("x")));
    }

    @Test
    void aLoginWhoseAdminRoleWasTakenAwayIsRefusedAdminPages() throws Exception {
        setProperty("security.access./fam/**", "family, admin");
        FilterChainProxy chain = chain(AdminRoleTakenAway.class);

        assertEquals("403 null", outcome(chain, request("GET", "/roller-ui/admin/userAdmin.rol", "admin"),
                new MockHttpServletResponse()));
        assertEquals("403 null", outcome(chain, request("GET", "/rewrite-status", "admin"),
                new MockHttpServletResponse()));
        assertEquals("403 null", outcome(chain, request("GET", "/fam/entry/x", "admin"),
                new MockHttpServletResponse()));
        // roles other than admin are taken as the login carries them
        assertEquals(PASS, outcome(chain, request("GET", "/roller-ui/menu.rol", "editor"),
                new MockHttpServletResponse()));
        assertEquals(PASS, outcome(chain, request("GET", "/fam/entry/x", "family"),
                new MockHttpServletResponse()));
    }

    @Test
    void anotherRoleIsEnoughWithoutCheckingTheAdminRole() throws Exception {
        setProperty("security.access./fam/**", "admin, family");
        AdminRoleTakenAway.checks.set(0);
        FilterChainProxy chain = chain(AdminRoleTakenAway.class);

        assertEquals(PASS, outcome(chain, request("GET", "/roller-ui/menu.rol", "admin", "editor"),
                new MockHttpServletResponse()));
        assertEquals(PASS, outcome(chain, request("GET", "/fam/entry/x", "admin", "family"),
                new MockHttpServletResponse()));
        assertEquals(0, AdminRoleTakenAway.checks.get(), "the admin role was looked up");

        assertEquals("403 null", outcome(chain, request("GET", "/roller-ui/menu.rol", "admin"),
                new MockHttpServletResponse()));
        assertEquals(1, AdminRoleTakenAway.checks.get());
    }

    @Test
    void siteAccessRulesIgnoreCase() throws Exception {
        setProperty("security.access./fam", "family");
        setProperty("security.access./fam/**", "family, admin");
        FilterChainProxy chain = chain(AsConfigured.class);

        assertEquals(LOGIN, outcome(chain, request("GET", "/fam", ""), new MockHttpServletResponse()));
        assertEquals(LOGIN, outcome(chain, request("GET", "/fam/entry/x", ""), new MockHttpServletResponse()));
        assertEquals(LOGIN, outcome(chain, request("GET", "/FAM/", ""), new MockHttpServletResponse()));
        assertEquals("403 null", outcome(chain, request("GET", "/fam/", "editor"), new MockHttpServletResponse()));
        assertEquals(PASS, outcome(chain, request("GET", "/fam/", "family"), new MockHttpServletResponse()));
        assertEquals(PASS, outcome(chain, request("GET", "/Fam/entry/x", "admin"), new MockHttpServletResponse()));
        assertEquals(PASS, outcome(chain, request("GET", "/family-recipes/", ""), new MockHttpServletResponse()));
    }

    @Test
    void siteAccessRulesCoverTheWeblogsRenderingPaths() throws Exception {
        setProperty("security.access./fam", "family");
        setProperty("security.access./fam/**", "family");
        FilterChainProxy chain = chain(WithUser.class);

        for (String path : new String[] {"/roller-ui/rendering/page/fam", "/roller-ui/rendering/page/fam/entry/x",
                "/roller-ui/rendering/feed/fam/entries/atom", "/roller-ui/rendering/resources/fam/style.css",
                "/roller-ui/rendering/media-resources/fam/8f9c2a4e-1d3b-4c5e-9f6a-7b8c9d0e1f2a",
                "/roller-ui/rendering/search/fam", "/roller-ui/rendering/rsd/fam",
                "/roller-ui/rendering/comment/fam/entry/x", "/roller-ui/rendering/page/FAM/"}) {
            assertEquals(LOGIN, outcome(chain, request("GET", path, ""), new MockHttpServletResponse()), path);
            assertEquals("403 null", outcome(chain, request("GET", path, "editor"), new MockHttpServletResponse()),
                    path);
            assertEquals(PASS, outcome(chain, request("GET", path, "family"), new MockHttpServletResponse()), path);
        }
        // other weblogs, and Roller's own forwards from the public paths, which were checked there
        assertEquals(PASS, outcome(chain, request("GET", "/roller-ui/rendering/page/myblog/", ""),
                new MockHttpServletResponse()));
        assertEquals(PASS, outcome(chain, request("GET", "/roller-ui/rendering/page/family/", ""),
                new MockHttpServletResponse()));
        MockHttpServletRequest forward = request("GET", "/roller-ui/rendering/page/fam", "");
        forward.setDispatcherType(DispatcherType.FORWARD);
        assertEquals(PASS, outcome(chain, forward, new MockHttpServletResponse()));
    }

    @Test
    void aRuleForTheWeblogsPathsAloneCoversItsRenderingPaths() throws Exception {
        setProperty("security.access./fam/**", "family");
        FilterChainProxy chain = chain(WithUser.class);

        assertEquals(LOGIN, outcome(chain, request("GET", "/roller-ui/rendering/page/fam", ""),
                new MockHttpServletResponse()));
        // an encoded handle is decoded before the rules are checked
        assertEquals(LOGIN, outcome(chain, request("GET", "/roller-ui/rendering/page/%66am/", ""),
                new MockHttpServletResponse()));
    }

    @Test
    void theMostSpecificRuleForTheWeblogsPathAppliesToItsRenderingPaths() throws Exception {
        setProperty("security.access./**", "member");
        setProperty("security.access./fam/**", "family");
        FilterChainProxy chain = chain(WithUser.class);

        for (String path : new String[] {"/fam/entry/x", "/roller-ui/rendering/page/fam/entry/x",
                "/roller-ui/rendering/feed/fam/entries/atom"}) {
            assertEquals(PASS, outcome(chain, request("GET", path, "family"), new MockHttpServletResponse()), path);
            assertEquals("403 null", outcome(chain, request("GET", path, "member"), new MockHttpServletResponse()),
                    path);
            assertEquals(LOGIN, outcome(chain, request("GET", path, ""), new MockHttpServletResponse()), path);
        }
        for (String path : new String[] {"/myblog/entry/x", "/roller-ui/rendering/page/myblog/entry/x"}) {
            assertEquals(PASS, outcome(chain, request("GET", path, "member"), new MockHttpServletResponse()), path);
            assertEquals("403 null", outcome(chain, request("GET", path, "family"), new MockHttpServletResponse()),
                    path);
        }
    }

    @Test
    void weblogPathsOfRenderingRequests() {
        String[][] paths = {
            // rendering path, the public path WeblogRequestMapper forwards to it from
            {"/roller-ui/rendering/page/fam", "/fam"},
            {"/roller-ui/rendering/page/fam/", "/fam/"},
            {"/roller-ui/rendering/page/fam/entry/x", "/fam/entry/x"},
            {"/roller-ui/rendering/page/fam/en/entry/x", "/fam/en/entry/x"},
            {"/roller-ui/rendering/comment/fam/entry/x", "/fam/entry/x"},
            {"/roller-ui/rendering/feed/fam", "/fam/feed"},
            {"/roller-ui/rendering/feed/fam/entries/atom", "/fam/feed/entries/atom"},
            {"/roller-ui/rendering/feed/fam/en/entries/atom", "/fam/en/feed/entries/atom"},
            {"/roller-ui/rendering/feed/fam/en_US/entries/atom", "/fam/en_US/feed/entries/atom"},
            {"/roller-ui/rendering/resources/fam/css/style.css", "/fam/resource/css/style.css"},
            {"/roller-ui/rendering/resources/fam/js/app.js", "/fam/resource/js/app.js"},
            {"/roller-ui/rendering/media-resources/fam/abc", "/fam/mediaresource/abc"},
            {"/roller-ui/rendering/search/fam", "/fam/search"},
            {"/roller-ui/rendering/search/fam/en", "/fam/en/search"},
            {"/roller-ui/rendering/rsd/fam", "/fam/rsd"},
            {"/roller-ui/rendering/page/fam/entry/x\u0085y", "/fam/entry/x\u0085y"},
            {"/roller-ui/rendering/feed/fam/entries/a\nb", "/fam/feed/entries/a\nb"},
        };
        for (String[] path : paths) {
            assertEquals(path[1], SecurityConfig.weblogPath(path[0]), path[0]);
        }
        assertNull(SecurityConfig.weblogPath("/roller-ui/menu.rol"));
        assertNull(SecurityConfig.weblogPath("/fam/entry/x"));
    }

    @Test
    void aRuleForOneKindOfWeblogPathCoversItsRenderingPath() throws Exception {
        setProperty("security.access./fam/mediaresource/**", "family");
        setProperty("security.access./fam/feed/**", "family");
        setProperty("security.access./fam/resource/**", "family");
        setProperty("security.access./fam/search", "family");
        setProperty("security.access./fam/rsd", "family");
        FilterChainProxy chain = chain(WithUser.class);

        for (String path : new String[] {"/fam/mediaresource/abc", "/roller-ui/rendering/media-resources/fam/abc",
                "/fam/feed/entries/atom", "/roller-ui/rendering/feed/fam/entries/atom",
                "/fam/resource/style.css", "/roller-ui/rendering/resources/fam/style.css",
                "/fam/search", "/roller-ui/rendering/search/fam",
                "/fam/rsd", "/roller-ui/rendering/rsd/fam"}) {
            assertEquals(LOGIN, outcome(chain, request("GET", path, ""), new MockHttpServletResponse()), path);
            assertEquals(PASS, outcome(chain, request("GET", path, "family"), new MockHttpServletResponse()), path);
        }
        // the weblog's pages have no rule here
        for (String path : new String[] {"/fam/entry/x", "/roller-ui/rendering/page/fam/entry/x"}) {
            assertEquals(PASS, outcome(chain, request("GET", path, ""), new MockHttpServletResponse()), path);
        }
    }

    @Test
    void aLineBreakInARenderingPathDoesNotSkipTheWeblogsRule() throws Exception {
        setProperty("security.access./fam/**", "family");
        FilterChainProxy chain = chain(WithUser.class);

        // U+0085 (next line), which the request firewall lets through
        MockHttpServletRequest request = request("GET", "/roller-ui/rendering/page/fam/entry/x%C2%85", "");
        request.setCharacterEncoding("UTF-8");
        request.setServletPath("/roller-ui/rendering/page");
        request.setPathInfo("/fam/entry/x\u0085");
        assertEquals(LOGIN, outcome(chain, request, new MockHttpServletResponse()));
    }

    @Test
    void aPropertySetTwiceIsRemovedAgainAfterTheTest() throws Exception {
        String key = "security.test.unset";
        assertNull(config().getProperty(key));
        setProperty(key, "first");
        setProperty(key, "second");
        tearDown();
        assertNull(config().getProperty(key));
    }

    @Test
    void siteAccessRuleWithoutRoleIsRefused() throws Exception {
        setProperty("security.access./fam/**", " ");
        IllegalStateException e = assertThrows(IllegalStateException.class, SecurityConfig::siteAccessRules);
        assertEquals("security.access./fam/** needs a path starting with / and at least one role, "
                + "for example security.access./private/**=admin", e.getMessage());
    }

    @Test
    void siteAccessRulesCannotOpenRollerPages() throws Exception {
        setProperty("security.access./**", "member, editor");
        FilterChainProxy chain = chain(AsConfigured.class);

        assertEquals(PASS, outcome(chain, request("GET", "/myblog/", "member"), new MockHttpServletResponse()));
        assertEquals(LOGIN, outcome(chain, request("GET", "/myblog/", ""), new MockHttpServletResponse()));
        assertEquals("403 null", outcome(chain,
                request("GET", "/roller-ui/admin/userAdmin.rol", "member"), new MockHttpServletResponse()));
        assertEquals("403 null", outcome(chain,
                request("GET", "/roller-ui/authoring/entries.rol", "member"), new MockHttpServletResponse()));
        assertEquals("403 null", outcome(chain,
                request("GET", "/roller-ui/admin/userAdmin.rol", "editor"), new MockHttpServletResponse()));
        assertEquals(PASS, outcome(chain,
                request("GET", "/roller-ui/authoring/entries.rol", "editor"), new MockHttpServletResponse()));
    }

    @Test
    void siteAccessRulesCanNarrowRollerPages() throws Exception {
        setProperty("security.access./roller-ui/authoring/**", "admin");
        FilterChainProxy chain = chain(AsConfigured.class);

        assertEquals("403 null", outcome(chain,
                request("GET", "/roller-ui/authoring/entries.rol", "editor"), new MockHttpServletResponse()));
        assertEquals(PASS, outcome(chain,
                request("GET", "/roller-ui/authoring/entries.rol", "admin"), new MockHttpServletResponse()));
    }

    @Test
    void aRuleForEverythingLeavesLoginWorking() throws Exception {
        setProperty("security.access./**", "family");
        FilterChainProxy chain = chain(WithUser.class);

        for (String path : new String[] {"/roller-ui/login.rol", "/webjars/bootstrap/5.3.8/css/bootstrap.min.css",
                "/roller-ui/scripts/date-fields.js", "/roller-ui/styles/roller.css",
                "/roller-ui/images/feather.svg", "/roller-ui/theme/tan/menutab-sel.gif",
                "/theme/scripts/roller.js", "/favicon.svg",
                "/oauth2/authorization/keycloak", "/roller-ui/logout.rol"}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            String result = outcome(chain, request("GET", path, ""), response);
            assertFalse(result.startsWith("302 /roller-ui/login.rol") || result.startsWith("403"),
                    path + ": " + result);
        }
        // the login action renders its page with a forward to a JSP
        MockHttpServletRequest forward = request("GET", "/roller-ui/login.rol", "");
        forward.setDispatcherType(DispatcherType.FORWARD);
        forward.setRequestURI("/WEB-INF/jsps/tiles/tiles-simplepage.jsp");
        forward.setServletPath("/WEB-INF/jsps/tiles/tiles-simplepage.jsp");
        assertEquals(PASS, outcome(chain, forward, new MockHttpServletResponse()), "forward to the login JSP");
        // while the path a visitor asks for is still covered
        MockHttpServletRequest page = request("GET", "/myblog/", "");
        assertEquals(LOGIN, outcome(chain, page, new MockHttpServletResponse()));
        // bob is an editor without the family role: he can log in, but not read the site
        MockHttpServletResponse login = new MockHttpServletResponse();
        outcome(chain, login(chain, "bob", "secret", new MockHttpSession(servletContext)), login);
        assertEquals("/", login.getRedirectedUrl());
        assertEquals("403 null", outcome(chain, request("GET", "/myblog/", "editor"), new MockHttpServletResponse()));
    }

    @Test
    void aRuleForEverythingLeavesSetupWorking() throws Exception {
        setProperty("security.access./**", "family");

        FilterChainProxy installing = chain(DuringSetup.class);
        for (String path : new String[] {"/roller-ui/install/install.rol", "/roller-ui/install/upgrade.rol",
                "/roller-ui/bootstrap-token.rol", "/roller-ui/register.rol", "/roller-ui/setup.rol"}) {
            assertEquals(PASS, outcome(installing, request("GET", path, ""), new MockHttpServletResponse()), path);
        }
        assertEquals(LOGIN, outcome(installing, request("GET", "/myblog/", ""), new MockHttpServletResponse()));
        context.close();

        // once Roller is set up, the rule covers registration again
        FilterChainProxy setUp = chain(WithUser.class);
        assertEquals(LOGIN, outcome(setUp, request("GET", "/roller-ui/register.rol", ""),
                new MockHttpServletResponse()));
    }

    @Test
    void aWeblogNamedLikeAnOldStaticPathKeepsItsRule() throws Exception {
        setProperty("security.access./scripts/**", "family");
        FilterChainProxy chain = chain(WithUser.class);
        assertEquals(LOGIN, outcome(chain, request("GET", "/scripts/entry/x", ""), new MockHttpServletResponse()));
    }

    @Test
    void theMostSpecificSiteAccessRuleApplies() throws Exception {
        setProperty("security.access./{handle}/drafts/**", "admin");
        setProperty("security.access./public/drafts/**", "editor");
        FilterChainProxy chain = chain(AsConfigured.class);

        assertEquals(PASS, outcome(chain,
                request("GET", "/public/drafts/x", "editor"), new MockHttpServletResponse()));
        assertEquals("403 null", outcome(chain,
                request("GET", "/other/drafts/x", "editor"), new MockHttpServletResponse()));
    }

    @Test
    void siteAccessRuleWithAnUnreadablePathIsRefused() throws Exception {
        setProperty("security.access./fam/**/drafts", "family");
        IllegalStateException e = assertThrows(IllegalStateException.class, SecurityConfig::siteAccessRules);
        assertTrue(e.getMessage().startsWith("security.access./fam/**/drafts has a path Roller can't read: "),
                e.getMessage());
    }

    @Test
    void anOldSecurityXmlStopsTheStart() {
        MockServletContext withOldFile = new MockServletContext() {
            @Override
            public java.net.URL getResource(String path) throws java.net.MalformedURLException {
                return "/WEB-INF/security.xml".equals(path)
                        ? new java.net.URL("file:/WEB-INF/security.xml") : super.getResource(path);
            }
        };
        AnnotationConfigWebApplicationContext ctx = new AnnotationConfigWebApplicationContext();
        ctx.setServletContext(withOldFile);
        ctx.register(SecurityConfig.class);
        Exception e = assertThrows(Exception.class, ctx::refresh);
        Throwable cause = e;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        assertEquals("Roller no longer reads WEB-INF/security.xml. Move its changes to "
                + "roller-custom.properties (see \"Alternative Authentication Options\" in the installation "
                + "guide), then delete the file.", cause.getMessage());
    }

    @Test
    void rememberMeWhenEnabled() throws Exception {
        setProperty("rememberme.enabled", "true");
        setProperty("rememberme.key", "test-remember-me-key");
        FilterChainProxy chain = chain(WithUser.class);

        MockHttpServletRequest login = login(chain, "bob", "secret", new MockHttpSession(servletContext));
        // the checkbox the login page renders
        login.setParameter(rememberMeCheckboxName(), "on");
        MockHttpServletResponse response = new MockHttpServletResponse();
        outcome(chain, login, response);
        Cookie cookie = response.getCookie("remember-me");
        assertNotNull(cookie, "login with the checkbox ticked sets the remember-me cookie");

        MockHttpServletRequest later = request("GET", "/roller-ui/menu.rol", "");
        later.setCookies(cookie);
        assertEquals(PASS, outcome(chain, later, new MockHttpServletResponse()));
    }

    @Test
    void rememberMeIsNotOfferedWithLdap() throws Exception {
        setProperty("rememberme.enabled", "true");
        setProperty("rememberme.key", "test-remember-me-key");
        setProperty("authentication.method", "ldap");
        setProperty("users.ldap.url", "ldap://127.0.0.1:1/dc=example,dc=com");

        assertFalse(SecurityConfig.rememberMeEnabled());
        FilterChainProxy chain = chain(WithUser.class);
        assertTrue(chain.getFilters(SecurityConfig.LOGIN_PROCESSING_URL).stream()
                .noneMatch(RememberMeAuthenticationFilter.class::isInstance));
    }

    // Every way of logging in records the login in its session, which is what
    // lets a later password change end that session.

    @Test
    void formLoginRecordsTheLogin() throws Exception {
        List<Object> forms = filters(chain(WithUser.class)).stream()
                .filter(UsernamePasswordAuthenticationFilter.class::isInstance).toList();
        assertEquals(1, forms.size(), "one form login");
        assertTrue(successHandler(forms.get(0)) instanceof RollerLoginSuccessHandler);
    }

    @Test
    void everyLoginFilterRecordsTheLogin() throws Exception {
        List<Object> logins = filters(chain(WithUser.class)).stream()
                .filter(AbstractAuthenticationProcessingFilter.class::isInstance).toList();
        // the login form and single sign-on
        assertTrue(logins.size() >= 2, "expected the form and single sign-on filters, found " + logins);
        for (Object login : logins) {
            assertTrue(successHandler(login) instanceof RollerLoginSuccessHandler,
                    login.getClass().getSimpleName() + " should record the login");
        }
    }

    @Test
    void rememberMeRecordsTheLogin() throws Exception {
        setProperty("rememberme.enabled", "true");
        setProperty("rememberme.key", "test-remember-me-key");
        List<Object> rememberMe = filters(chain(WithUser.class)).stream()
                .filter(RememberMeAuthenticationFilter.class::isInstance).toList();
        assertEquals(1, rememberMe.size(), "one remember-me filter");
        assertTrue(((RememberMeAuthenticationFilter) rememberMe.get(0)).getRememberMeServices()
                instanceof RollerRememberMeServices);
    }

    private static List<Object> filters(FilterChainProxy chain) {
        List<Object> filters = new ArrayList<>();
        chain.getFilterChains().forEach(c -> filters.addAll(c.getFilters()));
        return filters;
    }

    private static Object successHandler(Object filter) throws ReflectiveOperationException {
        Field field = AbstractAuthenticationProcessingFilter.class.getDeclaredField("successHandler");
        field.setAccessible(true);
        return field.get(filter);
    }

    @Test
    void ldapConnectionsTimeOut() {
        setPropertyUnchecked("users.ldap.readTimeout", "2000");
        setPropertyUnchecked("users.ldap.env.java.naming.referral", "follow");
        Map<String, Object> env = SecurityConfig.ldapEnvironment();
        assertEquals("5000", env.get("com.sun.jndi.ldap.connect.timeout"));
        assertEquals("2000", env.get("com.sun.jndi.ldap.read.timeout"));
        assertEquals("follow", env.get("java.naming.referral"));
    }

    @Test
    void secureLoginRedirectsToHttps() throws Exception {
        setProperty("securelogin.enabled", "true");
        MockHttpServletResponse response = new MockHttpServletResponse();
        outcome(chain(AsConfigured.class), request("GET", "/roller-ui/menu.rol", ""), response);
        assertEquals("https://localhost/roller-ui/login.rol", response.getRedirectedUrl());
    }

    @Test
    void ldapReplacesTheDatabaseLogin() throws Exception {
        setProperty("authentication.method", "ldap");
        setProperty("users.ldap.url", "ldap://127.0.0.1:1/dc=example,dc=com");
        FilterChainProxy chain = chain(WithUser.class);

        UsernamePasswordAuthenticationFilter form = chain.getFilters(SecurityConfig.LOGIN_PROCESSING_URL).stream()
                .filter(UsernamePasswordAuthenticationFilter.class::isInstance)
                .map(UsernamePasswordAuthenticationFilter.class::cast).findFirst().orElseThrow();
        Field managerField = AbstractAuthenticationProcessingFilter.class.getDeclaredField("authenticationManager");
        managerField.setAccessible(true);
        ProviderManager manager = (ProviderManager) managerField.get(form);
        Field parentField = ProviderManager.class.getDeclaredField("parent");
        parentField.setAccessible(true);

        // the only provider that checks passwords is the directory, here and in any parent
        List<AuthenticationProvider> passwordProviders = new ArrayList<>();
        for (Object m = manager; m != null; m = parentField.get(m)) {
            ((ProviderManager) m).getProviders().stream()
                    .filter(p -> p.supports(UsernamePasswordAuthenticationToken.class))
                    .forEach(passwordProviders::add);
        }
        assertEquals(1, passwordProviders.size(), passwordProviders.toString());
        assertTrue(passwordProviders.get(0) instanceof LdapAuthenticationProvider);
    }

    @Test
    void ldapDefaultRoleCanBeLeftBlank() {
        setPropertyUnchecked("authentication.method", "ldap");
        setPropertyUnchecked("users.ldap.url", "ldap://127.0.0.1:1/dc=example,dc=com");
        setPropertyUnchecked("users.ldap.defaultRole", "");
        assertNotNull(SecurityConfig.ldapProvider());
    }

    @Test
    void ldapWithoutUrlIsRefused() throws Exception {
        setProperty("authentication.method", "ldap");
        setProperty("users.ldap.url", "");
        IllegalStateException e = assertThrows(IllegalStateException.class, SecurityConfig::ldapProvider);
        assertEquals("authentication.method=ldap needs users.ldap.url in roller-custom.properties",
                e.getMessage());
    }

    private static String rememberMeCheckboxName() throws IOException {
        String page = new String(Files.readAllBytes(
                Paths.get("src/main/webapp/WEB-INF/jsps/core/Login.jsp")), StandardCharsets.UTF_8);
        Matcher checkbox = Pattern.compile("<input type=\"checkbox\" name=\"([^\"]+)\"").matcher(page);
        assertTrue(checkbox.find(), "Login.jsp has no checkbox");
        return checkbox.group(1);
    }

    private FilterChainProxy chain(Class<?> config) {
        context = context(config);
        return context.getBean("springSecurityFilterChain", FilterChainProxy.class);
    }

    private AnnotationConfigWebApplicationContext context(Class<?> config) {
        AnnotationConfigWebApplicationContext ctx = new AnnotationConfigWebApplicationContext();
        ctx.setServletContext(servletContext);
        ctx.register(config);
        ctx.refresh();
        return ctx;
    }

    private MockHttpServletRequest request(String method, String path, String role, String... moreRoles) {
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext, method, path);
        if (!role.isEmpty()) {
            List<String> roles = new ArrayList<>(List.of(role));
            roles.addAll(List.of(moreRoles));
            MockHttpSession session = new MockHttpSession(servletContext);
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                    new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(
                            role, null, AuthorityUtils.createAuthorityList(roles))));
            request.setSession(session);
        }
        return request;
    }

    /** A login form post, with the token the login page gives that session. */
    private MockHttpServletRequest login(FilterChainProxy chain, String user, String password,
            MockHttpSession session) throws Exception {
        MockHttpServletRequest page = request("GET", "/roller-ui/login.rol", "");
        page.setSession(session);
        outcome(chain, page, new MockHttpServletResponse());
        CsrfToken token = (CsrfToken) page.getAttribute(CsrfToken.class.getName());

        MockHttpServletRequest login = request("POST", "/roller_j_security_check", "");
        login.setParameter("j_username", user);
        login.setParameter("j_password", password);
        login.setParameter(token.getParameterName(), token.getToken());
        login.setSession(session);
        return login;
    }

    private static String outcome(FilterChainProxy chain, MockHttpServletRequest request,
            MockHttpServletResponse response) throws Exception {
        MockFilterChain end = new MockFilterChain();
        chain.doFilter(request, response, end);
        return end.getRequest() != null ? PASS : response.getStatus() + " " + response.getRedirectedUrl();
    }

    private void setPropertyUnchecked(String key, String value) {
        try {
            setProperty(key, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void setProperty(String key, String value) throws ReflectiveOperationException {
        Properties config = config();
        // a key that had no value is saved as null, so tearDown removes it
        if (!savedProperties.containsKey(key)) {
            savedProperties.put(key, config.getProperty(key));
        }
        config.setProperty(key, value);
    }

    private static Properties config() throws ReflectiveOperationException {
        Field field = WebloggerConfig.class.getDeclaredField("config");
        field.setAccessible(true);
        return (Properties) field.get(null);
    }
}
