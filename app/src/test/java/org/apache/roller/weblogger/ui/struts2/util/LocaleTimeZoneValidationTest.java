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
package org.apache.roller.weblogger.ui.struts2.util;

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Properties;

import org.apache.roller.weblogger.pojos.User;
import org.apache.roller.weblogger.pojos.Weblog;
import org.apache.roller.weblogger.pojos.WeblogEntry;
import org.apache.roller.weblogger.pojos.wrapper.UserWrapper;
import org.apache.roller.weblogger.pojos.wrapper.WeblogEntryWrapper;
import org.apache.roller.weblogger.pojos.wrapper.WeblogWrapper;
import org.apache.roller.weblogger.ui.struts2.admin.UserEdit;
import org.apache.roller.weblogger.ui.struts2.core.CreateWeblog;
import org.apache.roller.weblogger.ui.struts2.core.Profile;
import org.apache.roller.weblogger.ui.struts2.core.Register;
import org.apache.roller.weblogger.ui.struts2.editor.WeblogConfig;
import org.apache.velocity.VelocityContext;
import org.apache.velocity.app.VelocityEngine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies locale and time zone validation in UI utilities and Struts actions,
 * and HTML encoding of locale and time zone values in template wrappers.
 */
public class LocaleTimeZoneValidationTest {

    private static final String INVALID_TIMEZONE_KEY = "error.add.user.invalid.timezone";
    private static final String INVALID_LOCALE_KEY = "error.add.user.invalid.locale";

    @Test
    void uiUtilsValidatesTimeZonesAndLocales() {
        assertTrue(UIUtils.isValidTimeZone("UTC"));
        assertTrue(UIUtils.isValidTimeZone("America/New_York"));
        assertFalse(UIUtils.isValidTimeZone(null));
        assertFalse(UIUtils.isValidTimeZone(""));
        assertFalse(UIUtils.isValidTimeZone("Not/A_Zone"));
        assertFalse(UIUtils.isValidTimeZone("<b>value</b>"));

        assertTrue(UIUtils.isValidLocale("en_US"));
        assertFalse(UIUtils.isValidLocale(null));
        assertFalse(UIUtils.isValidLocale(""));
        assertFalse(UIUtils.isValidLocale("Not/A_Zone"));
        assertFalse(UIUtils.isValidLocale("<b>value</b>"));
    }

    @Test
    void weblogConfigValidatesLocaleAndTimeZone() {
        List<String> errors = new ArrayList<>();
        var action = new WeblogConfig() {
            @Override
            public void addError(String errorKey) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, String param) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, List<?> args) {
                errors.add(errorKey);
            }

            @Override
            public void addMessage(String msgKey) {
            }

            @Override
            public void addMessage(String msgKey, String param) {
            }

            @Override
            public void addMessage(String msgKey, List<?> args) {
            }

            @Override
            public void myValidate() {
                super.myValidate();
            }
        };

        action.getBean().setEntryDisplayCount(-1);
        action.getBean().setTimeZone("<b>tz</b>");
        action.getBean().setLocale("<b>loc</b>");
        action.myValidate();
        assertTrue(errors.contains(INVALID_TIMEZONE_KEY));
        assertTrue(errors.contains(INVALID_LOCALE_KEY));

        errors.clear();
        action.getBean().setTimeZone("America/New_York");
        action.getBean().setLocale("en_US");
        action.myValidate();
        assertFalse(errors.contains(INVALID_TIMEZONE_KEY));
        assertFalse(errors.contains(INVALID_LOCALE_KEY));

        errors.clear();
        action.getBean().setTimeZone("");
        action.getBean().setLocale(null);
        action.myValidate();
        assertFalse(errors.contains(INVALID_TIMEZONE_KEY));
        assertFalse(errors.contains(INVALID_LOCALE_KEY));
    }

    @Test
    void createWeblogValidatesLocaleAndTimeZone() {
        List<String> errors = new ArrayList<>();
        CreateWeblog action = new CreateWeblog() {
            @Override
            public void addError(String errorKey) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, String param) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, List<?> args) {
                errors.add(errorKey);
            }

            @Override
            public void addMessage(String msgKey) {
            }

            @Override
            public void addMessage(String msgKey, String param) {
            }

            @Override
            public void addMessage(String msgKey, List<?> args) {
            }
        };

        action.getBean().setHandle("");
        action.getBean().setTimeZone("Not/A_Zone");
        action.getBean().setLocale("<b>loc</b>");
        action.myValidate();
        assertTrue(errors.contains(INVALID_TIMEZONE_KEY));
        assertTrue(errors.contains(INVALID_LOCALE_KEY));

        errors.clear();
        action.getBean().setTimeZone("America/New_York");
        action.getBean().setLocale("en_US");
        action.myValidate();
        assertFalse(errors.contains(INVALID_TIMEZONE_KEY));
        assertFalse(errors.contains(INVALID_LOCALE_KEY));
    }

    @Test
    void profileValidatesLocaleAndTimeZone() {
        List<String> errors = new ArrayList<>();
        Profile action = new Profile() {
            @Override
            public void addError(String errorKey) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, String param) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, List<?> args) {
                errors.add(errorKey);
            }

            @Override
            public void addMessage(String msgKey) {
            }

            @Override
            public void addMessage(String msgKey, String param) {
            }

            @Override
            public void addMessage(String msgKey, List<?> args) {
            }
        };

        action.getBean().setTimeZone("<b>tz</b>");
        action.getBean().setLocale("Not/A_Locale");
        action.myValidate();
        assertTrue(errors.contains(INVALID_TIMEZONE_KEY));
        assertTrue(errors.contains(INVALID_LOCALE_KEY));

        errors.clear();
        action.getBean().setTimeZone("America/New_York");
        action.getBean().setLocale("en_US");
        action.myValidate();
        assertFalse(errors.contains(INVALID_TIMEZONE_KEY));
        assertFalse(errors.contains(INVALID_LOCALE_KEY));
    }

    @Test
    void registerValidatesLocaleAndTimeZone() {
        List<String> errors = new ArrayList<>();
        Register action = new Register() {
            @Override
            protected void checkUsername() {
            }

            @Override
            protected void checkOpenID() {
            }

            @Override
            public void addError(String errorKey) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, String param) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, List<?> args) {
                errors.add(errorKey);
            }

            @Override
            public void addMessage(String msgKey) {
            }

            @Override
            public void addMessage(String msgKey, String param) {
            }

            @Override
            public void addMessage(String msgKey, List<?> args) {
            }
        };

        action.getBean().setUserName("alice");
        action.getBean().setPasswordText("secret");
        action.getBean().setPasswordConfirm("secret");
        action.getBean().setTimeZone("<b>tz</b>");
        action.getBean().setLocale("<b>loc</b>");
        action.myValidate();
        assertTrue(errors.contains(INVALID_TIMEZONE_KEY));
        assertTrue(errors.contains(INVALID_LOCALE_KEY));

        errors.clear();
        action.getBean().setTimeZone("America/New_York");
        action.getBean().setLocale("en_US");
        action.myValidate();
        assertFalse(errors.contains(INVALID_TIMEZONE_KEY));
        assertFalse(errors.contains(INVALID_LOCALE_KEY));
    }

    @Test
    void userEditValidatesLocaleAndTimeZone() {
        List<String> errors = new ArrayList<>();
        var action = new UserEdit() {
            @Override
            public void addError(String errorKey) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, String param) {
                errors.add(errorKey);
            }

            @Override
            public void addError(String errorKey, List<?> args) {
                errors.add(errorKey);
            }

            @Override
            public void addMessage(String msgKey) {
            }

            @Override
            public void addMessage(String msgKey, String param) {
            }

            @Override
            public void addMessage(String msgKey, List<?> args) {
            }

            @Override
            public void myValidate() {
                super.myValidate();
            }
        };

        action.setActionName("createUser");
        action.getBean().setUserName("alice");
        action.getBean().setPassword("secret");
        action.getBean().setTimeZone("<b>tz</b>");
        action.getBean().setLocale("<b>loc</b>");
        action.myValidate();
        assertTrue(errors.contains(INVALID_TIMEZONE_KEY));
        assertTrue(errors.contains(INVALID_LOCALE_KEY));

        errors.clear();
        action.getBean().setTimeZone("America/New_York");
        action.getBean().setLocale("en_US");
        action.myValidate();
        assertFalse(errors.contains(INVALID_TIMEZONE_KEY));
        assertFalse(errors.contains(INVALID_LOCALE_KEY));
    }

    @Test
    void wrappersEscapeLocaleAndTimeZoneMarkup() {
        Weblog weblog = new Weblog();
        weblog.setTimeZone("<b>tz</b>");
        weblog.setLocale("<b>loc</b>");
        WeblogWrapper weblogWrapper = WeblogWrapper.wrap(weblog, null);
        assertEquals("&lt;b&gt;tz&lt;/b&gt;", weblogWrapper.getTimeZone());
        assertEquals("&lt;b&gt;loc&lt;/b&gt;", weblogWrapper.getLocale());

        weblog.setTimeZone("America/New_York");
        weblog.setLocale("en_US");
        assertEquals("America/New_York", weblogWrapper.getTimeZone());
        assertEquals("en_US", weblogWrapper.getLocale());

        weblog.setTimeZone(null);
        weblog.setLocale(null);
        assertNull(weblogWrapper.getTimeZone());
        assertNull(weblogWrapper.getLocale());

        User user = new User();
        user.setTimeZone("<b>tz</b>");
        user.setLocale("<b>loc</b>");
        UserWrapper userWrapper = UserWrapper.wrap(user);
        assertEquals("&lt;b&gt;tz&lt;/b&gt;", userWrapper.getTimeZone());
        assertEquals("&lt;b&gt;loc&lt;/b&gt;", userWrapper.getLocale());

        user.setTimeZone("America/New_York");
        user.setLocale("en_US");
        assertEquals("America/New_York", userWrapper.getTimeZone());
        assertEquals("en_US", userWrapper.getLocale());

        user.setTimeZone(null);
        user.setLocale(null);
        assertNull(userWrapper.getTimeZone());
        assertNull(userWrapper.getLocale());

        WeblogEntry entry = new WeblogEntry();
        entry.setLocale("<b>loc</b>");
        assertEquals("&lt;b&gt;loc&lt;/b&gt;", WeblogEntryWrapper.wrap(entry, null).getLocale());
        entry.setLocale("en_US");
        assertEquals("en_US", WeblogEntryWrapper.wrap(entry, null).getLocale());
        entry.setLocale(null);
        assertNull(WeblogEntryWrapper.wrap(entry, null).getLocale());
    }

    public static class StubUrl {
        public String getSite() {
            return "http://example.test";
        }
    }

    public static class StubEntriesPager {
        public List<Object> getItems() {
            return Collections.emptyList();
        }
    }

    public static class StubSite {
        public List<Object> getWeblogsUsers(String handle) {
            return Collections.emptyList();
        }

        public StubEntriesPager getWeblogEntriesPager(Object weblog, int sinceDays, int max) {
            return new StubEntriesPager();
        }
    }

    @Test
    void frontpageBlogProfileEscapesLocaleAndTimeZone() throws Exception {
        Properties props = new Properties();
        props.setProperty("resource.loaders", "file");
        props.setProperty("resource.loader.file.class",
                "org.apache.velocity.runtime.resource.loader.FileResourceLoader");
        props.setProperty("resource.loader.file.path", "src/main/webapp/themes/frontpage");
        VelocityEngine engine = new VelocityEngine();
        engine.init(props);

        User creator = new User();
        creator.setUserName("alice");
        creator.setScreenName("Alice");

        Weblog weblog = new Weblog() {
            @Override
            public User getCreator() {
                return creator;
            }
        };
        weblog.setHandle("alice");
        weblog.setName("Alice Blog");
        weblog.setAbout("Notes");
        weblog.setLastModified(new Date(0));
        weblog.setTimeZone("<b>tz</b>");
        weblog.setLocale("<b>loc</b>");

        VelocityContext ctx = new VelocityContext();
        ctx.put("profileWeblog", WeblogWrapper.wrap(weblog, null));
        ctx.put("url", new StubUrl());
        ctx.put("site", new StubSite());

        StringWriter out = new StringWriter();
        engine.mergeTemplate("_blogprofile.vm", "UTF-8", ctx, out);
        String html = out.toString();

        assertTrue(html.contains("<td>&lt;b&gt;tz&lt;/b&gt;</td>"),
                "Expected HTML-encoded time zone in rendered profile:\n" + html);
        assertTrue(html.contains("<td>&lt;b&gt;loc&lt;/b&gt;</td>"),
                "Expected HTML-encoded locale in rendered profile:\n" + html);
        assertFalse(html.contains("<td><b>tz</b></td>"),
                "Raw time zone markup must not appear in rendered profile:\n" + html);
        assertFalse(html.contains("<td><b>loc</b></td>"),
                "Raw locale markup must not appear in rendered profile:\n" + html);
    }
}
