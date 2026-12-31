/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  The ASF licenses this file to You
 * under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
 * implied.  See the License for the specific language governing
 * permissions and limitations under the License.  For additional
 * information regarding copyright in this work, please see the NOTICE
 * file in the top level directory of this distribution.
 */
package org.apache.roller.weblogger.business;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies upload content type rule matching in {@link FileContentManagerImpl}.
 */
public class FileContentManagerTypeCheckTest {

    private final FileContentManagerImpl manager = new FileContentManagerImpl();

    @Test
    public void rejectsCompoundTypeUnderDefaultRules() {
        String[] allow = new String[0];
        String[] forbid = new String[]{"exe"};

        assertFalse(manager.checkFileType(allow, forbid, "clip.bin", "video/x, text/html"));
        assertFalse(manager.checkFileType(allow, forbid, "clip.bin", "audio/x, text/html"));
        assertTrue(manager.checkFileType(allow, forbid, "clip.mp4", "video/mp4"));
    }

    @Test
    public void rejectsCompoundTypeUnderWildcardRules() {
        String[] allow = new String[]{"video/*"};
        String[] forbid = new String[]{"exe"};

        assertFalse(manager.checkFileType(allow, forbid, "clip.bin", "video/x, text/html"));
        assertTrue(manager.checkFileType(allow, forbid, "clip.mp4", "video/mp4"));
        assertTrue(manager.checkFileType(allow, forbid, "clip.mp4", "video/mp4; codecs=avc1"));
    }

    @Test
    public void contentTypeRulesIgnoreCase() {
        FileContentManagerImpl manager = new FileContentManagerImpl();

        // a forbid rule typed with capitals still blocks the type
        assertFalse(manager.checkFileType(new String[0], new String[]{"Text/HTML"},
                "page.bin", "text/html"));
        assertFalse(manager.checkFileType(new String[0], new String[]{"TEXT/*"},
                "page.bin", "text/html"));

        // an allow rule typed with capitals still allows the type
        assertTrue(manager.checkFileType(new String[]{"Image/PNG"}, new String[0],
                "photo.png", "image/png"));
        assertTrue(manager.checkFileType(new String[]{"IMAGE/*"}, new String[0],
                "photo.png", "IMAGE/PNG"));
    }

    @Test
    public void aContentTypeRuleWithoutASubtypeMatchesNothing() {
        FileContentManagerImpl manager = new FileContentManagerImpl();

        for (String rule : new String[]{"TEXT/", "text/", "/"}) {
            assertTrue(manager.checkFileType(new String[0], new String[]{rule},
                    "notes.txt", "text/plain"), rule);
            assertFalse(manager.checkFileType(new String[]{rule}, new String[0],
                    "notes.txt", "text/plain"), rule);
        }
    }
}
