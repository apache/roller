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

package org.apache.roller.weblogger.ui.core.filters;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilterOrderTest {

    @Test
    void persistenceSessionFilterWrapsEveryOtherFilter() throws Exception {
        String webXml = new String(Files.readAllBytes(Paths.get("src/main/webapp/WEB-INF/web.xml")),
                StandardCharsets.UTF_8);
        Matcher mapping = Pattern.compile("<filter-mapping>\\s*<filter-name>([^<]+)</filter-name>")
                .matcher(webXml);
        List<String> order = new ArrayList<>();
        while (mapping.find()) {
            order.add(mapping.group(1).trim());
        }
        // Spring Security reads users for logins and answers those requests
        // itself, so the filter that releases the persistence session has to
        // run around it
        assertEquals("PersistenceSessionFilter", order.get(0), order.toString());
    }

    @Test
    void multipartSizeFilterCoversEveryStrutsMappingFirst() throws Exception {
        String webXml = new String(Files.readAllBytes(Paths.get("src/main/webapp/WEB-INF/web.xml")),
                StandardCharsets.UTF_8);
        String uncommented = webXml.replaceAll("(?s)<!--.*?-->", "");
        List<String> order = new ArrayList<>();
        Matcher mapping = Pattern.compile("<filter-mapping>\\s*<filter-name>([^<]+)</filter-name>")
                .matcher(uncommented);
        while (mapping.find()) {
            order.add(mapping.group(1).trim());
        }
        // struts2 parses multipart bodies, so the filter that limits them has
        // to run first, on every URL pattern and dispatcher struts2 handles
        assertTrue(order.indexOf("MultipartSizeFilter") >= 0, order.toString());
        assertTrue(order.lastIndexOf("MultipartSizeFilter") < order.indexOf("struts2"), order.toString());
        List<String> multipart = mappings(uncommented, "MultipartSizeFilter");
        for (String struts : mappings(uncommented, "struts2")) {
            assertTrue(multipart.contains(struts), struts + " not in " + multipart);
        }
    }

    // "pattern dispatcher" for every pattern and dispatcher the named filter
    // is mapped to; a mapping without a dispatcher is REQUEST only
    private static List<String> mappings(String webXml, String filterName) {
        Matcher mapping = Pattern.compile("(?s)<filter-mapping>\\s*<filter-name>\\s*"
                + Pattern.quote(filterName) + "\\s*</filter-name>(.*?)</filter-mapping>")
                .matcher(webXml);
        List<String> result = new ArrayList<>();
        while (mapping.find()) {
            List<String> dispatchers = new ArrayList<>();
            Matcher dispatcher = Pattern.compile("<dispatcher>([^<]+)</dispatcher>").matcher(mapping.group(1));
            while (dispatcher.find()) {
                dispatchers.add(dispatcher.group(1).trim());
            }
            if (dispatchers.isEmpty()) {
                dispatchers.add("REQUEST");
            }
            Matcher pattern = Pattern.compile("<url-pattern>([^<]+)</url-pattern>").matcher(mapping.group(1));
            while (pattern.find()) {
                for (String d : dispatchers) {
                    result.add(pattern.group(1).trim() + " " + d);
                }
            }
        }
        return result;
    }
}
