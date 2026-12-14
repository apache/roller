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

package org.apache.roller.weblogger.pojos.wrapper;

import org.apache.roller.weblogger.business.URLStrategy;
import org.apache.roller.weblogger.pojos.WeblogCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

class WeblogCategoryWrapperTest {

    @Test
    void descriptionIsGivenToTemplatesAsEscapedText() {
        WeblogCategory category = new WeblogCategory();
        category.setDescription("Tom & Jerry <x_ autofocus onfocus=alert(1)");
        assertEquals("Tom &amp; Jerry",
                WeblogCategoryWrapper.wrap(category, mock(URLStrategy.class)).getDescription());
        category.setDescription("a < b \"quoted\"");
        assertEquals("a &lt; b &quot;quoted&quot;",
                WeblogCategoryWrapper.wrap(category, mock(URLStrategy.class)).getDescription());
    }

    @Test
    void imageIsGivenToTemplatesOnlyAsAnHttpUrl() {
        assertEquals("https://example.com/a.png", image("https://example.com/a.png"));
        assertEquals("http://example.com/a.png", image("http://example.com/a.png"));
        assertNull(image("javascript:alert(1)"));
        assertNull(image("https://example.com/a\" b"));
        assertNull(image("/images/a.png"));
        assertNull(image(null));
    }

    private static String image(String stored) {
        WeblogCategory category = new WeblogCategory();
        category.setImage(stored);
        return WeblogCategoryWrapper.wrap(category, mock(URLStrategy.class)).getImage();
    }
}
