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

import org.apache.roller.weblogger.TestUtils;
import org.apache.roller.weblogger.business.UserManager;
import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.pojos.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A login keeps the roles it started with, so the admin pages also ask
 * Roller's database whether the login's user is still an administrator.
 */
class AdministratorRoleTest {

    private User user;

    @BeforeEach
    void setUp() throws Exception {
        TestUtils.setupWeblogger();
        user = TestUtils.setupUser("adminRoleTest");
    }

    @AfterEach
    void tearDown() throws Exception {
        TestUtils.teardownUser(user.getUserName());
        TestUtils.endSession(true);
    }

    private static Authentication login(String userName) {
        return UsernamePasswordAuthenticationToken.authenticated(userName, null,
                AuthorityUtils.createAuthorityList("admin", "editor"));
    }

    @Test
    void anAdministratorWhoseRoleIsTakenAwayIsNoLongerOne() throws Exception {
        UserManager umgr = WebloggerFactory.getWeblogger().getUserManager();
        umgr.grantRole("admin", user);
        TestUtils.endSession(true);
        SecurityConfig config = new SecurityConfig();
        Authentication login = login(user.getUserName());
        assertTrue(config.isAdministrator(login));

        umgr.revokeRole("admin", umgr.getUserByUserName(user.getUserName()));
        TestUtils.endSession(true);
        assertFalse(config.isAdministrator(login), "the login still carries admin, but the user no longer has it");
    }

    @Test
    void aLoginWhoseUserIsGoneOrDisabledIsNotAnAdministrator() throws Exception {
        UserManager umgr = WebloggerFactory.getWeblogger().getUserManager();
        umgr.grantRole("admin", user);
        User stored = umgr.getUserByUserName(user.getUserName());
        stored.setEnabled(Boolean.FALSE);
        umgr.saveUser(stored);
        TestUtils.endSession(true);
        SecurityConfig config = new SecurityConfig();
        assertFalse(config.isAdministrator(login(user.getUserName())));
        assertFalse(config.isAdministrator(login("junit_nobody")));
    }
}
