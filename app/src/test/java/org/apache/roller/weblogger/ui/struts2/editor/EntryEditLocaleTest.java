/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.roller.weblogger.ui.struts2.editor;

import org.apache.roller.weblogger.pojos.Weblog;
import org.apache.roller.weblogger.pojos.WeblogEntry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.spy;

class EntryEditLocaleTest {

    @Test
    void anUnknownLocaleIsRefusedBeforeTheEntryIsSaved() {
        EntryEdit action = action();
        action.setActionName("entryAdd");
        action.setEntry(new WeblogEntry());
        action.getBean().setStatus(WeblogEntry.PubStatus.PUBLISHED.name());
        action.getBean().setLocale("<b>x</b>");

        assertEquals(EntryEdit.INPUT, action.save());
        assertTrue(action.getActionErrors().contains("error.add.user.invalid.locale"),
                action.getActionErrors().toString());
        assertNull(action.getBean().getStatus());
    }

    @Test
    void anAvailableOrEmptyLocaleIsAccepted() {
        for (String locale : new String[] {"en_US", "de", "", null}) {
            EntryEdit action = action();
            action.getBean().setLocale(locale);
            assertTrue(action.validateLocale(), String.valueOf(locale));
            assertFalse(action.hasActionErrors(), String.valueOf(locale));
        }
    }

    /**
     * A weblog without multiple languages submits the stored locale in a
     * hidden field, and the Java version decides which are available: iw_IL
     * was listed in Java 11, but not in Java 17. No version lists xx_XX.
     */
    @Test
    void theStoredLocaleIsAcceptedWhenItIsNoLongerAvailable() {
        EntryEdit edit = action();
        edit.setActionName("entryEdit");
        WeblogEntry entry = new WeblogEntry();
        entry.setLocale("xx_XX");
        edit.setEntry(entry);
        edit.getBean().setLocale("xx_XX");
        assertTrue(edit.validateLocale());
        assertFalse(edit.hasActionErrors());

        EntryEdit add = action();
        add.setActionName("entryAdd");
        Weblog weblog = new Weblog();
        weblog.setLocale("xx_XX");
        add.setActionWeblog(weblog);
        add.setEntry(new WeblogEntry());
        add.getBean().setLocale("xx_XX");
        assertTrue(add.validateLocale());
        assertFalse(add.hasActionErrors());
    }

    @Test
    void anUnavailableLocaleThatIsNotTheStoredOneIsRefused() {
        EntryEdit edit = action();
        edit.setActionName("entryEdit");
        WeblogEntry entry = new WeblogEntry();
        entry.setLocale("en_US");
        edit.setEntry(entry);
        edit.getBean().setLocale("yy_YY");
        assertFalse(edit.validateLocale());

        EntryEdit add = action();
        add.setActionName("entryAdd");
        Weblog weblog = new Weblog();
        weblog.setLocale("en_US");
        add.setActionWeblog(weblog);
        add.setEntry(new WeblogEntry());
        add.getBean().setLocale("yy_YY");
        assertFalse(add.validateLocale());
    }

    private EntryEdit action() {
        EntryEdit action = spy(new EntryEdit());
        doAnswer(invocation -> invocation.getArgument(0))
                .when(action).getText(anyString());
        return action;
    }
}
