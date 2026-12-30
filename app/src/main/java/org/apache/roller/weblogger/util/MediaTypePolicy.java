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

package org.apache.roller.weblogger.util;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import javax.servlet.http.HttpServletResponse;

/**
 * Decides what type an uploaded file is stored as, and how it is served back.
 *
 * <p>A client uploading a file states a type, but the stored type is derived
 * from the file name. The declared value is a hint only, consulted where the
 * name yields nothing, and it cannot introduce a type the browser would
 * execute.
 *
 * <p>Serving applies the second half. Only a short list of formats that
 * browsers render passively are sent inline; everything else is sent as an
 * attachment, and {@code nosniff} accompanies every response so browsers do
 * not substitute their own type guess.
 */
public final class MediaTypePolicy {

    private MediaTypePolicy() {
    }

    public static final String DEFAULT_TYPE = "application/octet-stream";

    /** Matches a single RFC-style media type token pair ({@code type/subtype}). */
    private static final Pattern MEDIA_TYPE_PATTERN = Pattern.compile(
            "^[a-z0-9][a-z0-9.+_-]*/[a-z0-9][a-z0-9.+_-]*$");

    /**
     * Formats browsers render without executing anything the file carries.
     * SVG is deliberately absent: it is an XML document that can carry script.
     */
    private static final Set<String> INLINE_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "image/jpeg", "image/jpg", "image/pjpeg", "image/png",
                    "image/x-png", "image/apng", "image/avif", "image/gif",
                    "image/bmp", "image/x-ms-bmp", "image/webp", "image/tiff",
                    "image/x-icon", "image/vnd.microsoft.icon",
                    "application/pdf", "text/plain")));

    /** Non-active media type families served inline. */
    private static final String[] INLINE_PREFIXES = {"audio/", "video/"};

    /**
     * Stylesheets and scripts. A custom theme keeps its copies of these in the
     * media library, and its pages load them by type. A browser does not render
     * either as a document.
     */
    private static final Set<String> THEME_ASSET_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "text/css", "text/javascript", "application/javascript",
                    "application/x-javascript")));

    /**
     * Types a browser may execute, or that can carry something it will. These
     * are never adopted from a client's declaration.
     */
    private static final Set<String> ACTIVE_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "text/html", "application/xhtml+xml", "application/xhtml",
                    "image/svg+xml", "text/xml", "application/xml",
                    "text/javascript", "application/javascript",
                    "application/ecmascript", "text/ecmascript",
                    "text/vbscript", "application/x-shockwave-flash",
                    "text/xsl", "application/xslt+xml")));

    /**
     * @param fileName      the uploaded file's name
     * @param declaredType  the type the client said it was, may be null
     * @return the type to store: derived from the name where that is
     *         conclusive, otherwise the declared type if it is not one a
     *         browser would act on, otherwise the generic binary type
     */
    public static String storedTypeFor(String fileName, String declaredType,
            MimeTypeResolver resolver) {
        String derived = typeFromName(fileName, resolver);
        if (isConclusive(derived)) {
            return derived;
        }

        String declared = normalizeType(declaredType);
        if (isConclusive(declared) && !isActive(declared)) {
            return declared;
        }

        return DEFAULT_TYPE;
    }

    /** Resolves a file name through the servlet container's MIME mappings. */
    public static String typeFromName(String fileName, MimeTypeResolver resolver) {
        return normalizeType(deriveFromName(fileName, resolver));
    }

    /** @return true when browsers render this type without executing it */
    public static boolean isInlineSafe(String contentType) {
        String type = normalizeType(contentType);
        if (type == null || isActive(type)) {
            return false;
        }
        if (INLINE_TYPES.contains(type)) {
            return true;
        }
        for (String prefix : INLINE_PREFIXES) {
            if (type.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** @return true when a browser may execute this type, or script inside it */
    public static boolean isActive(String contentType) {
        String type = normalizeType(contentType);
        if (type == null) {
            return false;
        }
        return ACTIVE_TYPES.contains(type) || type.endsWith("+xml");
    }

    /**
     * Sets the type and the headers that govern how the response is treated.
     * Anything outside the inline list is marked as an attachment.
     */
    public static void applyResponseHeaders(HttpServletResponse response,
                                            String contentType, String fileName) {
        response.setHeader("X-Content-Type-Options", "nosniff");

        String type = responseTypeFor(contentType);

        if (isInlineSafe(type)) {
            response.setContentType(type);
            return;
        }

        // Served as bytes to be saved rather than a document to be rendered.
        response.setContentType(DEFAULT_TYPE);
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + headerSafe(fileName) + "\"");
    }

    /**
     * Sets the headers for a custom-theme resource held in the media library.
     * Stylesheets and scripts keep their type so that the theme's pages can
     * load them; anything else is governed like any other media response.
     */
    public static void applyThemeMediaHeaders(HttpServletResponse response,
                                              String contentType, String fileName) {
        String type = normalizeType(contentType);
        if (type != null && THEME_ASSET_TYPES.contains(type)) {
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setContentType(type);
            return;
        }
        applyResponseHeaders(response, contentType, fileName);
    }

    /** @return the response type after applying the inline policy. */
    public static String responseTypeFor(String contentType) {
        String type = normalizeType(contentType);
        return type != null && isInlineSafe(type) ? type : DEFAULT_TYPE;
    }

    private static String deriveFromName(String fileName, MimeTypeResolver resolver) {
        if (fileName == null || fileName.trim().isEmpty() || resolver == null) {
            return null;
        }
        String name = fileName.trim();
        int dot = name.lastIndexOf('.');
        if (dot > -1) {
            name = name.substring(0, dot) + name.substring(dot).toLowerCase(Locale.ENGLISH);
        }
        return resolver.resolve(name);
    }

    /**
     * @return the bare media type in lower case without parameters, or
     *         {@code null} if the value is not a single valid {@code type/subtype}
     */
    public static String normalizeType(String contentType) {
        if (contentType == null
                || contentType.indexOf('\r') >= 0
                || contentType.indexOf('\n') >= 0) {
            return null;
        }
        String type = contentType.trim();
        int semicolon = type.indexOf(';');
        if (semicolon > -1) {
            type = type.substring(0, semicolon).trim();
        }
        if (type.isEmpty()) {
            return null;
        }
        String normalized = type.toLowerCase(Locale.ENGLISH);
        return MEDIA_TYPE_PATTERN.matcher(normalized).matches() ? normalized : null;
    }

    private static boolean isConclusive(String type) {
        return type != null && !DEFAULT_TYPE.equals(type);
    }

    /** Resolves a name with the MIME mappings supplied by the active servlet container. */
    @FunctionalInterface
    public interface MimeTypeResolver {
        String resolve(String fileName);
    }

    /**
     * @return the name with the characters that would end the quoted string or
     *         start another header removed, since it is placed in one
     */
    private static String headerSafe(String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            return "download";
        }
        String safe = fileName.replaceAll("[\\r\\n\"\\\\]", "");
        return safe.trim().isEmpty() ? "download" : safe;
    }
}
