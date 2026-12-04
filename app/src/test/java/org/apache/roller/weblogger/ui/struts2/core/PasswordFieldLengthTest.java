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
package org.apache.roller.weblogger.ui.struts2.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Password fields take the whole password. A maxlength on the field cuts off a
 * longer passphrase or a password manager's password without saying so; the
 * server checks the length instead and explains when a password is too long.
 */
class PasswordFieldLengthTest {

    private static final Path JSP_ROOT = Paths.get("src/main/webapp/WEB-INF/jsps");
    private static final Pattern PASSWORD_TAG = Pattern.compile(
            "<(?:s:password|input\\b[^>]*type=\"password\")\\b[^>]*>",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    @Test
    void passwordFieldsHaveNoMaxlength() throws IOException {
        List<String> capped = new ArrayList<>();
        int fields = 0;
        try (Stream<Path> paths = Files.walk(JSP_ROOT)) {
            for (Path jsp : (Iterable<Path>) paths.filter(p -> p.toString().endsWith(".jsp"))::iterator) {
                Matcher m = PASSWORD_TAG.matcher(Files.readString(jsp, StandardCharsets.UTF_8));
                while (m.find()) {
                    fields++;
                    if (m.group().toLowerCase().contains("maxlength")) {
                        capped.add(JSP_ROOT.relativize(jsp) + ": " + m.group().replaceAll("\\s+", " "));
                    }
                }
            }
        }
        assertFalse(fields == 0, "no password fields found under " + JSP_ROOT);
        assertEquals(List.of(), capped);
    }
}
