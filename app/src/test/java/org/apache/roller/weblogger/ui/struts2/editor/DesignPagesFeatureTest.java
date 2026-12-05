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

package org.apache.roller.weblogger.ui.struts2.editor;

import java.util.List;
import java.util.function.Supplier;

import org.apache.roller.weblogger.business.WeblogManager;
import org.apache.roller.weblogger.business.Weblogger;
import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.business.themes.SharedTheme;
import org.apache.roller.weblogger.business.themes.ThemeManager;
import org.apache.roller.weblogger.config.WebloggerRuntimeConfig;
import org.apache.roller.weblogger.pojos.ThemeTemplate;
import org.apache.roller.weblogger.pojos.ThemeTemplate.ComponentType;
import org.apache.roller.weblogger.pojos.Weblog;
import org.apache.roller.weblogger.pojos.WeblogTemplate;
import org.apache.roller.weblogger.pojos.WeblogTheme;
import org.apache.roller.weblogger.ui.struts2.util.UIAction;
import org.apache.roller.weblogger.ui.struts2.util.UISecurityEnforced;
import org.apache.roller.weblogger.util.cache.CacheManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Custom-theme editing pages (templates and stylesheets) appear only while the
 * site allows custom themes, while {@link ThemeEdit} remains available for
 * switching between shared themes and refuses custom-theme saves server-side.
 */
public class DesignPagesFeatureTest {

    private static final List<Supplier<UISecurityEnforced>> CUSTOM_THEME_PAGES = List.of(
            Templates::new, TemplateEdit::new, StylesheetEdit::new);

    private static void assertCustomThemePagesEnabled(boolean customThemesAllowed) {
        try (MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class)) {
            config.when(() -> WebloggerRuntimeConfig.getBooleanProperty("themes.customtheme.allowed"))
                    .thenReturn(customThemesAllowed);
            for (Supplier<UISecurityEnforced> page : CUSTOM_THEME_PAGES) {
                UISecurityEnforced action = page.get();
                String name = action.getClass().getSimpleName();
                if (customThemesAllowed) {
                    assertTrue(action.isFeatureEnabled(), name);
                } else {
                    assertFalse(action.isFeatureEnabled(), name);
                }
            }
        }
    }

    @Test
    public void customThemePagesAreAvailableWhileCustomThemesAreAllowed() {
        assertCustomThemePagesEnabled(true);
    }

    @Test
    public void customThemePagesAreUnavailableWhileCustomThemesAreNotAllowed() {
        assertCustomThemePagesEnabled(false);
    }

    @Test
    public void themeEditRemainsEnabledWhenCustomThemesAreNotAllowed() {
        try (MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class)) {
            config.when(() -> WebloggerRuntimeConfig.getBooleanProperty("themes.customtheme.allowed"))
                    .thenReturn(false);
            ThemeEdit action = new ThemeEdit();
            assertTrue(action.isFeatureEnabled());
            assertFalse(action.isCustomThemeAllowed());
        }
    }

    @Test
    public void themeEditRefusesCustomThemeSaveWhenCustomThemesAreNotAllowed() {
        Weblog weblog = mock(Weblog.class);
        when(weblog.getHandle()).thenReturn("myblog");
        ThemeEdit action = new ThemeEdit();
        action.setActionWeblog(weblog);
        action.setThemeType(WeblogTheme.CUSTOM);
        action.setImportTheme(true);
        action.setSelectedThemeId("basic");

        try (MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class);
             MockedStatic<WebloggerFactory> factory = mockStatic(WebloggerFactory.class)) {
            config.when(() -> WebloggerRuntimeConfig.getBooleanProperty("themes.customtheme.allowed"))
                    .thenReturn(false);

            assertEquals(UIAction.DENIED, action.save());
            verify(weblog).getHandle();
            verifyNoMoreInteractions(weblog);
            factory.verifyNoInteractions();
        }
    }

    @Test
    public void themeEditAllowsSharedThemeSwitchWhenCustomThemesAreNotAllowed() throws Exception {
        Weblog weblog = mock(Weblog.class);
        WeblogTheme currentTheme = mock(WeblogTheme.class);
        WeblogTheme updatedTheme = mock(WeblogTheme.class);
        ThemeTemplate themeStylesheet = mock(ThemeTemplate.class);
        WeblogTemplate customStylesheet = mock(WeblogTemplate.class);
        SharedTheme newTheme = mock(SharedTheme.class);
        Weblogger weblogger = mock(Weblogger.class);
        ThemeManager themeMgr = mock(ThemeManager.class);
        WeblogManager weblogMgr = mock(WeblogManager.class);

        when(weblog.getEditorTheme()).thenReturn("basic", "gaurav");
        when(weblog.getTheme()).thenReturn(currentTheme, updatedTheme);
        when(currentTheme.getId()).thenReturn("basic");
        when(currentTheme.getStylesheet()).thenReturn(themeStylesheet);
        when(updatedTheme.getId()).thenReturn("gaurav");
        when(newTheme.getName()).thenReturn("Gaurav");
        when(weblogger.getThemeManager()).thenReturn(themeMgr);
        when(weblogger.getWeblogManager()).thenReturn(weblogMgr);
        when(themeMgr.getTheme("gaurav")).thenReturn(newTheme);
        when(weblogMgr.getTemplateByAction(weblog, ComponentType.STYLESHEET)).thenReturn(customStylesheet);

        ThemeEdit action = new ThemeEdit() {
            @Override
            public void addMessage(String msgKey, String param) {
                // skip Struts i18n lookup in unit test
            }
        };
        action.setActionWeblog(weblog);
        action.setThemeType("shared");
        action.setSelectedThemeId("gaurav");

        try (MockedStatic<WebloggerRuntimeConfig> config = mockStatic(WebloggerRuntimeConfig.class);
             MockedStatic<WebloggerFactory> factory = mockStatic(WebloggerFactory.class);
             MockedStatic<CacheManager> cache = mockStatic(CacheManager.class)) {
            config.when(() -> WebloggerRuntimeConfig.getBooleanProperty("themes.customtheme.allowed"))
                    .thenReturn(false);
            factory.when(WebloggerFactory::getWeblogger).thenReturn(weblogger);

            assertEquals(ThemeEdit.INPUT, action.save());
            verify(weblogMgr).getTemplateByAction(weblog, ComponentType.STYLESHEET);
            verify(weblogMgr).removeTemplate(customStylesheet);
            verify(weblog).setEditorTheme("gaurav");
            verify(weblogMgr).saveWeblog(weblog);
            verify(weblogger).flush();
            cache.verify(() -> CacheManager.invalidate(weblog));
        }
    }
}
