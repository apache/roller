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
 * Verifies locale and time zone validation in UIUtils and form actions, and
 * HTML encoding of locale and time zone values in template wrappers.
 */
public class LocaleTimeZoneValidationTest {

    private static final String INVALID_TIME_ZONE_KEY = "error.add.user.invalid.timezone";
    private static final String INVALID_LOCALE_KEY = "error.add.user.invalid.locale";

    @Test
    public void uiUtilsValidatesTimeZonesAndLocales() {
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
    public void weblogConfigValidatesTimeZoneAndLocale() {
        List<String> invalidErrors = new ArrayList<>();
        TestWeblogConfig invalidAction = new TestWeblogConfig(invalidErrors);
        invalidAction.getBean().setTimeZone("<b>tz</b>");
        invalidAction.getBean().setLocale("<b>loc</b>");
        invalidAction.runValidate();
        assertTrue(invalidErrors.contains(INVALID_TIME_ZONE_KEY), invalidErrors.toString());
        assertTrue(invalidErrors.contains(INVALID_LOCALE_KEY), invalidErrors.toString());

        List<String> validErrors = new ArrayList<>();
        TestWeblogConfig validAction = new TestWeblogConfig(validErrors);
        validAction.getBean().setTimeZone("America/New_York");
        validAction.getBean().setLocale("en_US");
        validAction.runValidate();
        assertFalse(validErrors.contains(INVALID_TIME_ZONE_KEY), validErrors.toString());
        assertFalse(validErrors.contains(INVALID_LOCALE_KEY), validErrors.toString());
        assertTrue(validErrors.isEmpty(), validErrors.toString());
    }

    @Test
    public void createWeblogValidatesTimeZoneAndLocale() {
        List<String> invalidErrors = new ArrayList<>();
        CreateWeblog invalidAction = newCreateWeblog(invalidErrors);
        invalidAction.getBean().setTimeZone("Not/A_Zone");
        invalidAction.getBean().setLocale("<b>loc</b>");
        invalidAction.myValidate();
        assertTrue(invalidErrors.contains(INVALID_TIME_ZONE_KEY), invalidErrors.toString());
        assertTrue(invalidErrors.contains(INVALID_LOCALE_KEY), invalidErrors.toString());

        List<String> validErrors = new ArrayList<>();
        CreateWeblog validAction = newCreateWeblog(validErrors);
        validAction.getBean().setTimeZone("America/New_York");
        validAction.getBean().setLocale("en_US");
        validAction.myValidate();
        assertFalse(validErrors.contains(INVALID_TIME_ZONE_KEY), validErrors.toString());
        assertFalse(validErrors.contains(INVALID_LOCALE_KEY), validErrors.toString());
        assertTrue(validErrors.isEmpty(), validErrors.toString());
    }

    @Test
    public void profileValidatesTimeZoneAndLocale() {
        List<String> invalidErrors = new ArrayList<>();
        Profile invalidAction = newProfile(invalidErrors);
        invalidAction.getBean().setTimeZone("Not/A_Zone");
        invalidAction.getBean().setLocale("<b>loc</b>");
        invalidAction.myValidate();
        assertTrue(invalidErrors.contains(INVALID_TIME_ZONE_KEY), invalidErrors.toString());
        assertTrue(invalidErrors.contains(INVALID_LOCALE_KEY), invalidErrors.toString());

        List<String> validErrors = new ArrayList<>();
        Profile validAction = newProfile(validErrors);
        validAction.getBean().setTimeZone("America/New_York");
        validAction.getBean().setLocale("en_US");
        validAction.myValidate();
        assertFalse(validErrors.contains(INVALID_TIME_ZONE_KEY), validErrors.toString());
        assertFalse(validErrors.contains(INVALID_LOCALE_KEY), validErrors.toString());
        assertTrue(validErrors.isEmpty(), validErrors.toString());
    }

    @Test
    public void registerValidatesTimeZoneAndLocale() {
        List<String> invalidErrors = new ArrayList<>();
        Register invalidAction = newRegister(invalidErrors);
        invalidAction.getBean().setTimeZone("Not/A_Zone");
        invalidAction.getBean().setLocale("<b>loc</b>");
        invalidAction.myValidate();
        assertTrue(invalidErrors.contains(INVALID_TIME_ZONE_KEY), invalidErrors.toString());
        assertTrue(invalidErrors.contains(INVALID_LOCALE_KEY), invalidErrors.toString());

        List<String> validErrors = new ArrayList<>();
        Register validAction = newRegister(validErrors);
        validAction.getBean().setTimeZone("America/New_York");
        validAction.getBean().setLocale("en_US");
        validAction.myValidate();
        assertFalse(validErrors.contains(INVALID_TIME_ZONE_KEY), validErrors.toString());
        assertFalse(validErrors.contains(INVALID_LOCALE_KEY), validErrors.toString());
        assertTrue(validErrors.isEmpty(), validErrors.toString());
    }

    @Test
    public void userEditValidatesTimeZoneAndLocale() {
        List<String> invalidErrors = new ArrayList<>();
        TestUserEdit invalidAction = new TestUserEdit(invalidErrors);
        invalidAction.getBean().setTimeZone("Not/A_Zone");
        invalidAction.getBean().setLocale("<b>loc</b>");
        invalidAction.runValidate();
        assertTrue(invalidErrors.contains(INVALID_TIME_ZONE_KEY), invalidErrors.toString());
        assertTrue(invalidErrors.contains(INVALID_LOCALE_KEY), invalidErrors.toString());

        List<String> validErrors = new ArrayList<>();
        TestUserEdit validAction = new TestUserEdit(validErrors);
        validAction.getBean().setTimeZone("America/New_York");
        validAction.getBean().setLocale("en_US");
        validAction.runValidate();
        assertFalse(validErrors.contains(INVALID_TIME_ZONE_KEY), validErrors.toString());
        assertFalse(validErrors.contains(INVALID_LOCALE_KEY), validErrors.toString());
        assertTrue(validErrors.isEmpty(), validErrors.toString());
    }

    @Test
    public void wrappersEscapeMarkupAndPreserveValidValues() {
        Weblog markupWeblog = new Weblog();
        markupWeblog.setTimeZone("<b>tz</b>");
        markupWeblog.setLocale("<b>loc</b>");
        WeblogWrapper markupWeblogWrapper = WeblogWrapper.wrap(markupWeblog, null);
        assertEquals("&lt;b&gt;tz&lt;/b&gt;", markupWeblogWrapper.getTimeZone());
        assertEquals("&lt;b&gt;loc&lt;/b&gt;", markupWeblogWrapper.getLocale());

        Weblog validWeblog = new Weblog();
        validWeblog.setTimeZone("America/New_York");
        validWeblog.setLocale("en_US");
        WeblogWrapper validWeblogWrapper = WeblogWrapper.wrap(validWeblog, null);
        assertEquals("America/New_York", validWeblogWrapper.getTimeZone());
        assertEquals("en_US", validWeblogWrapper.getLocale());

        Weblog emptyWeblog = new Weblog();
        WeblogWrapper emptyWeblogWrapper = WeblogWrapper.wrap(emptyWeblog, null);
        assertNull(emptyWeblogWrapper.getTimeZone());
        assertNull(emptyWeblogWrapper.getLocale());

        User markupUser = new User();
        markupUser.setTimeZone("<b>tz</b>");
        markupUser.setLocale("<b>loc</b>");
        UserWrapper markupUserWrapper = UserWrapper.wrap(markupUser);
        assertEquals("&lt;b&gt;tz&lt;/b&gt;", markupUserWrapper.getTimeZone());
        assertEquals("&lt;b&gt;loc&lt;/b&gt;", markupUserWrapper.getLocale());

        User validUser = new User();
        validUser.setTimeZone("America/New_York");
        validUser.setLocale("en_US");
        UserWrapper validUserWrapper = UserWrapper.wrap(validUser);
        assertEquals("America/New_York", validUserWrapper.getTimeZone());
        assertEquals("en_US", validUserWrapper.getLocale());

        WeblogEntry markupEntry = new WeblogEntry();
        markupEntry.setLocale("<b>loc</b>");
        assertEquals("&lt;b&gt;loc&lt;/b&gt;", WeblogEntryWrapper.wrap(markupEntry, null).getLocale());

        WeblogEntry validEntry = new WeblogEntry();
        validEntry.setLocale("en_US");
        assertEquals("en_US", WeblogEntryWrapper.wrap(validEntry, null).getLocale());
        assertNull(WeblogEntryWrapper.wrap(new WeblogEntry(), null).getLocale());
    }

    @Test
    public void blogProfileTemplateEscapesWrappedTimeZoneAndLocale() throws Exception {
        Properties props = new Properties();
        props.setProperty("resource.loaders", "file");
        props.setProperty("resource.loader.file.class",
                "org.apache.velocity.runtime.resource.loader.FileResourceLoader");
        props.setProperty("resource.loader.file.path", "src/main/webapp/themes/frontpage");
        VelocityEngine engine = new VelocityEngine();
        engine.init(props);

        User creator = new User();
        creator.setScreenName("Alice");

        Weblog weblog = new Weblog() {
            @Override
            public User getCreator() {
                return creator;
            }
        };
        weblog.setHandle("sample");
        weblog.setName("Sample Weblog");
        weblog.setAbout("Sample description");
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

        assertTrue(html.contains("<td>&lt;b&gt;tz&lt;/b&gt;</td>"), html);
        assertTrue(html.contains("<td>&lt;b&gt;loc&lt;/b&gt;</td>"), html);
        assertFalse(html.contains("<td><b>tz</b></td>"), html);
        assertFalse(html.contains("<td><b>loc</b></td>"), html);
    }

    public static class StubUrl {
        public String getSite() {
            return "http://example.test";
        }
    }

    public static class StubPager {
        public List<Object> getItems() {
            return Collections.emptyList();
        }
    }

    public static class StubSite {
        public List<UserWrapper> getWeblogsUsers(String handle) {
            return Collections.emptyList();
        }

        public StubPager getWeblogEntriesPager(WeblogWrapper weblog, int sinceDays, int max) {
            return new StubPager();
        }
    }

    private static final class TestWeblogConfig extends WeblogConfig {
        private final List<String> errors;

        private TestWeblogConfig(List<String> errors) {
            this.errors = errors;
            getBean().setEntryDisplayCount(-1);
        }

        private void runValidate() {
            myValidate();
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
    }

    private static CreateWeblog newCreateWeblog(List<String> errors) {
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
        return action;
    }

    private static Profile newProfile(List<String> errors) {
        return new Profile() {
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
    }

    private static Register newRegister(List<String> errors) {
        Register action = new Register() {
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
        action.getBean().setUserName("");
        action.getBean().setPasswordText("secret123");
        action.getBean().setPasswordConfirm("secret123");
        return action;
    }

    private static final class TestUserEdit extends UserEdit {
        private final List<String> errors;

        private TestUserEdit(List<String> errors) {
            this.errors = errors;
            setActionName("createUser");
            getBean().setUserName("alice");
            getBean().setPassword("secret123");
        }

        private void runValidate() {
            myValidate();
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
    }
}
