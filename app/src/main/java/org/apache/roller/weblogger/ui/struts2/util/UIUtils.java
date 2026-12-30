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

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.stream.Collectors;


/**
 * A utilities class used by the Weblogger UI.
 */
public final class UIUtils {
    
    private static final List<Locale> LOCALES;
    private static final List<String> TIME_ZONES;
    private static final Set<String> VALID_LOCALES;
    private static final Set<String> VALID_TIME_ZONES;
    
    
    // load up the locales and time zones lists
    static {
        // build locales list
        LOCALES = Arrays.asList(Locale.getAvailableLocales());
        LOCALES.sort(new LocaleComparator());
        VALID_LOCALES = LOCALES.stream()
                .filter(locale -> !"".equals(locale.getDisplayName()))
                .map(Locale::toString)
                .collect(Collectors.toUnmodifiableSet());
        
        // build time zones list
        TIME_ZONES = Arrays.asList(TimeZone.getAvailableIDs());
        Collections.sort(TIME_ZONES);
        VALID_TIME_ZONES = Set.copyOf(TIME_ZONES);
    }
    
    
    public static String getLocale(String localeName) {
        Locale locale = new Locale(localeName, localeName); // TODO: is this a bug?
        return locale.toString();        
    }
    
    public static List<Locale> getLocales() {
        return LOCALES;
    }

    /**
     * Checks whether the given locale identifier matches an available locale
     * with a non-empty display name.
     */
    public static boolean isValidLocale(String locale) {
        return locale != null && VALID_LOCALES.contains(locale);
    }
    
    public static String getTimeZone(String timeZoneName) {
        return TimeZone.getTimeZone(timeZoneName).getID();                
    }
    
    public static List<String> getTimeZones() {
        return TIME_ZONES;
    }

    /**
     * Checks whether the given time zone identifier matches an available time
     * zone ID.
     */
    public static boolean isValidTimeZone(String timeZone) {
        return timeZone != null && VALID_TIME_ZONES.contains(timeZone);
    }
    
    
    // special comparator for sorting LOCALES
    private static final class LocaleComparator implements Comparator<Locale> {
        @Override
        public int compare(Locale locale1, Locale locale2) {
            int compName = locale1.getDisplayName().compareTo(locale2.getDisplayName());
            if (compName == 0) {
                return locale1.toString().compareTo(locale2.toString());
            }
            return compName;
        }
    }
    
}
