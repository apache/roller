/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.roller.weblogger.ui.struts2.editor;

import java.util.List;

import org.apache.roller.weblogger.business.WeblogEntryManager;
import org.apache.roller.weblogger.business.Weblogger;
import org.apache.roller.weblogger.business.WebloggerFactory;
import org.apache.roller.weblogger.pojos.Weblog;
import org.apache.roller.weblogger.pojos.WeblogCategory;
import org.apache.roller.weblogger.util.cache.CacheManager;
import org.apache.struts2.action.Action;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Deleting a category that is already gone, for example one deleted from another
 * browser window, returns to the category list with a message instead of an
 * empty confirmation page.
 */
class CategoryRemoveTest {

    private MockedStatic<WebloggerFactory> factory;
    private MockedStatic<CacheManager> cache;
    private WeblogEntryManager entries;
    private Weblog weblog;
    private CategoryRemove action;

    @BeforeEach
    void setUp() throws Exception {
        entries = mock(WeblogEntryManager.class);
        Weblogger weblogger = mock(Weblogger.class);
        when(weblogger.getWeblogEntryManager()).thenReturn(entries);
        factory = mockStatic(WebloggerFactory.class);
        factory.when(WebloggerFactory::getWeblogger).thenReturn(weblogger);
        cache = mockStatic(CacheManager.class);

        weblog = mock(Weblog.class);
        WeblogCategory general = new WeblogCategory();
        general.setId("c-general");
        general.setName("General");
        when(entries.getWeblogCategories(weblog)).thenReturn(List.of(general));

        action = spy(new CategoryRemove());
        doAnswer(call -> call.getArgument(0)).when(action).getText(anyString());
        doAnswer(call -> call.getArgument(0)).when(action).getText(anyString(), anyList());
        action.setActionWeblog(weblog);
        // the category was deleted elsewhere, so the lookup finds nothing
        action.setRemoveId("c-gone");
        action.myPrepare();
    }

    @AfterEach
    void tearDown() {
        cache.close();
        factory.close();
    }

    @Test
    void confirmingAMissingCategoryReturnsToTheList() {
        assertEquals(Action.ERROR, action.execute());
        assertTrue(action.getActionErrors().contains("categoryForm.notFound"));
    }

    @Test
    void removingAMissingCategoryReturnsToTheListWithoutRemovingAnything() throws Exception {
        assertEquals(Action.ERROR, action.remove());
        assertTrue(action.getActionErrors().contains("categoryForm.notFound"));
        verify(entries, never()).removeWeblogCategory(any());
    }
}
