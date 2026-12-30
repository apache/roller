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
package org.apache.roller.weblogger.util;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * What an uploaded file is stored as, and how it comes back.
 *
 * <p>The type a client puts on an upload states what the sender meant to send,
 * not what the bytes are, and the browser acts on whatever Roller repeats back.
 * These cases fix both ends of that: which type is kept, and which types are
 * allowed to render as a document rather than download.
 */
public class MediaTypePolicyTest {

    // ----------------------------------------------------------------- //
    // Stored type
    // ----------------------------------------------------------------- //

    /** The file name decides, so a declaration cannot contradict it. */
    @Test
    public void theFileNameDecidesTheStoredType() {
        assertEquals("image/jpeg",
                MediaTypePolicy.storedTypeFor("holiday.jpg", "text/html",
                        MediaTypePolicyTest::mimeTypeFor),
                "a declared type overrode the file name");
        assertEquals("image/png",
                MediaTypePolicy.storedTypeFor("diagram.png", "image/svg+xml",
                        MediaTypePolicyTest::mimeTypeFor));
        assertEquals("image/gif",
                MediaTypePolicy.storedTypeFor("loop.GIF", "application/xhtml+xml",
                        MediaTypePolicyTest::mimeTypeFor),
                "the extension must be matched regardless of case");
    }

    /** Where the name says nothing, an executable declaration is still refused. */
    @Test
    public void anExecutableDeclarationIsNeverAdopted() {
        for (String active : new String[]{
                "text/html", "text/html; charset=utf-8", "application/xhtml+xml",
                "image/svg+xml", "application/xml", "text/javascript",
                "application/javascript", "text/xsl", "something/custom+xml"}) {
            assertEquals(MediaTypePolicy.DEFAULT_TYPE,
                    MediaTypePolicy.storedTypeFor("payload.unknownext", active,
                            MediaTypePolicyTest::mimeTypeFor),
                    "adopted an executable declared type: " + active);
        }
    }

    /** A harmless declaration is still useful where the name is opaque. */
    @Test
    public void aHarmlessDeclarationIsUsedWhenTheNameIsOpaque() {
        assertEquals("application/zip",
                MediaTypePolicy.storedTypeFor("bundle.unknownext", "application/zip",
                        MediaTypePolicyTest::mimeTypeFor));
        assertEquals(MediaTypePolicy.DEFAULT_TYPE,
                MediaTypePolicy.storedTypeFor("bundle.unknownext", null,
                        MediaTypePolicyTest::mimeTypeFor));
        assertEquals(MediaTypePolicy.DEFAULT_TYPE,
                MediaTypePolicy.storedTypeFor(null, null,
                        MediaTypePolicyTest::mimeTypeFor));
    }

    // ----------------------------------------------------------------- //
    // Inline policy
    // ----------------------------------------------------------------- //

    @Test
    public void passiveFormatsRenderInline() {
        for (String inline : new String[]{
                "image/jpeg", "image/jpg", "image/png", "image/x-png",
                "image/apng", "image/avif", "image/gif", "image/webp",
                "application/pdf", "text/plain", "audio/mpeg", "video/mp4",
                "image/png; charset=binary"}) {
            assertTrue(MediaTypePolicy.isInlineSafe(inline),
                    "expected to render inline: " + inline);
        }
    }

    @Test
    public void formatsThatCanCarryScriptDoNot() {
        for (String blocked : new String[]{
                "image/svg+xml", "text/html", "application/xhtml+xml",
                "text/xml", "application/javascript",
                "application/zip", null, ""}) {
            assertFalse(MediaTypePolicy.isInlineSafe(blocked),
                    "expected not to render inline: " + blocked);
        }
    }

    // ----------------------------------------------------------------- //
    // Response headers
    // ----------------------------------------------------------------- //

    @Test
    public void everyResponseDeclaresNosniff() {
        for (String type : new String[]{"image/png", "text/html", null}) {
            HttpServletResponse response = mock(HttpServletResponse.class);
            MediaTypePolicy.applyResponseHeaders(response, type, "f.bin");
            verify(response).setHeader("X-Content-Type-Options", "nosniff");
        }
    }

    @Test
    public void anInlineTypeKeepsItsTypeAndIsNotAnAttachment() {
        HttpServletResponse response = mock(HttpServletResponse.class);
        MediaTypePolicy.applyResponseHeaders(response, "image/png", "diagram.png");
        verify(response).setContentType("image/png");
        verify(response, never()).setHeader(eq("Content-Disposition"), anyString());
    }

    @Test
    public void anythingElseIsSentAsAnAttachment() {
        HttpServletResponse response = mock(HttpServletResponse.class);
        MediaTypePolicy.applyResponseHeaders(response, "text/html", "page.html");
        verify(response).setContentType(MediaTypePolicy.DEFAULT_TYPE);
        verify(response).setHeader("Content-Disposition",
                "attachment; filename=\"page.html\"");
    }

    /**
     * A custom theme keeps its stylesheets and scripts in the media library,
     * and its pages load them by type, so those two keep their type.
     */
    @Test
    public void themeMediaStylesheetsAndScriptsKeepTheirType() {
        for (String type : new String[]{"text/css", "text/javascript",
                "application/javascript"}) {
            HttpServletResponse response = mock(HttpServletResponse.class);
            MediaTypePolicy.applyThemeMediaHeaders(response, type, "/theme/file");
            verify(response).setContentType(type);
            verify(response).setHeader("X-Content-Type-Options", "nosniff");
            verify(response, never()).setHeader(eq("Content-Disposition"), anyString());
        }
    }

    /**
     * Anything else a custom theme finds in the media library is an upload
     * like any other, and a document type must not render on Roller's origin.
     */
    @Test
    public void themeMediaDocumentsAreServedAsDownloads() {
        for (String type : new String[]{"text/html", "image/svg+xml",
                "application/xhtml+xml", "text/xml"}) {
            HttpServletResponse response = mock(HttpServletResponse.class);
            MediaTypePolicy.applyThemeMediaHeaders(response, type, "/page.html");
            verify(response).setContentType(MediaTypePolicy.DEFAULT_TYPE);
            verify(response).setHeader("Content-Disposition",
                    "attachment; filename=\"/page.html\"");
            verify(response).setHeader("X-Content-Type-Options", "nosniff");
        }

        HttpServletResponse image = mock(HttpServletResponse.class);
        MediaTypePolicy.applyThemeMediaHeaders(image, "image/png", "/logo.png");
        verify(image).setContentType("image/png");
        verify(image, never()).setHeader(eq("Content-Disposition"), anyString());
    }

    /** The name is placed inside a header, so it cannot be allowed to leave it. */
    @Test
    public void theAttachmentNameCannotBreakOutOfTheHeader() {
        HttpServletResponse response = mock(HttpServletResponse.class);
        MediaTypePolicy.applyResponseHeaders(response, "text/html",
                "evil\r\nSet-Cookie: a=b\".html");
        verify(response).setHeader("Content-Disposition",
                "attachment; filename=\"evilSet-Cookie: a=b.html\"");
    }

    @Test
    public void servletMappingsAreUsedCaseInsensitively() {
        assertEquals("application/pdf", MediaTypePolicy.typeFromName(
                "report.PDF", MediaTypePolicyTest::mimeTypeFor));
        assertEquals("video/mp4", MediaTypePolicy.typeFromName(
                "clip.MP4", MediaTypePolicyTest::mimeTypeFor));
        assertEquals(null, MediaTypePolicy.typeFromName(
                "payload.unmapped", MediaTypePolicyTest::mimeTypeFor));
    }

    @Test
    public void normalizeTypeRequiresASingleValidMediaType() {
        assertEquals("video/mp4",
                MediaTypePolicy.normalizeType("video/mp4; codecs=avc1"));
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                MediaTypePolicy.normalizeType(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
        assertEquals("image/png",
                MediaTypePolicy.normalizeType("  IMAGE/PNG ; charset=binary "));

        for (String invalid : new String[]{
                null,
                "",
                "   ",
                "video/x, text/html",
                "audio/x, text/html",
                "image/png, text/html",
                "video / mp4",
                "video/mp4 extra",
                "video/mp4\r\ntext/html",
                "video/mp4\r\n",
                "video/\nmp4",
                "video/mp4/extra",
                "\"video/mp4\"",
                "video/mp4\u0000",
                "/mp4",
                "video/",
                "/"}) {
            assertNull(MediaTypePolicy.normalizeType(invalid),
                    "expected null for non-single media type: " + invalid);
        }
    }

    @Test
    public void malformedDeclaredTypesFallBackToDefaultStoredType() {
        for (String declared : new String[]{
                "video/x, text/html",
                "audio/x, text/html"}) {
            assertEquals(MediaTypePolicy.DEFAULT_TYPE,
                    MediaTypePolicy.storedTypeFor("clip.unknownext", declared,
                            MediaTypePolicyTest::mimeTypeFor),
                    "expected default type for: " + declared);
        }
    }

    @Test
    public void compoundAndXmlSubtypesUnderAudioOrVideoAreNotInlineSafe() {
        for (String blocked : new String[]{
                "video/x, text/html",
                "audio/x, text/html",
                "video/custom+xml",
                "audio/custom+xml"}) {
            assertFalse(MediaTypePolicy.isInlineSafe(blocked),
                    "expected not to render inline: " + blocked);
        }
    }

    @Test
    public void compoundMediaTypeIsServedAsOctetStreamAttachment() {
        Map<String, String> headers = new HashMap<>();
        String[] contentTypeHolder = new String[1];
        HttpServletResponse response = (HttpServletResponse) Proxy.newProxyInstance(
                HttpServletResponse.class.getClassLoader(),
                new Class<?>[]{HttpServletResponse.class},
                (proxy, method, args) -> {
                    if ("setHeader".equals(method.getName()) && args != null && args.length == 2) {
                        headers.put((String) args[0], (String) args[1]);
                    } else if ("setContentType".equals(method.getName()) && args != null && args.length == 1) {
                        contentTypeHolder[0] = (String) args[0];
                    }
                    return null;
                });

        MediaTypePolicy.applyResponseHeaders(response, "video/x, text/html", "clip.bin");

        assertEquals(MediaTypePolicy.DEFAULT_TYPE, contentTypeHolder[0]);
        assertEquals("attachment; filename=\"clip.bin\"", headers.get("Content-Disposition"));
        assertEquals("nosniff", headers.get("X-Content-Type-Options"));
    }

    @Test
    public void unknownAndActiveTypesUseTheDownloadType() {
        assertEquals(MediaTypePolicy.DEFAULT_TYPE,
                MediaTypePolicy.responseTypeFor(null));
        assertEquals(MediaTypePolicy.DEFAULT_TYPE,
                MediaTypePolicy.responseTypeFor("image/svg+xml"));
        assertEquals("text/plain",
                MediaTypePolicy.responseTypeFor("text/plain; charset=utf-8"));
    }

    private static String mimeTypeFor(String fileName) {
        if (fileName.endsWith(".jpg")) return "image/jpeg";
        if (fileName.endsWith(".png")) return "image/png";
        if (fileName.endsWith(".gif")) return "image/gif";
        if (fileName.endsWith(".pdf")) return "application/pdf";
        if (fileName.endsWith(".mp4")) return "video/mp4";
        return null;
    }

    // ----------------------------------------------------------------- //
    // The callers actually use it
    // ----------------------------------------------------------------- //

    private String source(String relativePath) throws Exception {
        Path path = Paths.get("src", "main", "java");
        for (String segment : relativePath.split("/")) {
            path = path.resolve(segment);
        }
        assertTrue(Files.isReadable(path),
                "cannot read " + path.toAbsolutePath() + " (run from the app module)");
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    /**
     * The serving path must not set a type of its own, or the headers above
     * are decided somewhere this test cannot see.
     */
    @Test
    public void theServingPathGoesThroughThePolicy() throws Exception {
        String servlet = source("org/apache/roller/weblogger/ui/rendering/"
                + "servlets/MediaResourceServlet.java");
        assertTrue(servlet.contains("MediaTypePolicy.applyResponseHeaders"),
                "MediaResourceServlet must apply the policy to its response");
        assertFalse(servlet.contains("response.setContentType("),
                "MediaResourceServlet must not set a content type directly");
    }

    /**
     * Uploaded media is also reachable through the two resource servlets, which
     * serve theme resources from the same method. Uploaded media takes the
     * media policy whether the fallback or a custom theme found it; a resource
     * that ships with a theme keeps its type. Every branch refuses sniffing.
     */
    @Test
    public void theResourceServletsCoverTheirUploadedMediaBranch() throws Exception {
        for (String name : new String[]{"ResourceServlet", "PreviewResourceServlet"}) {
            String servlet = source("org/apache/roller/weblogger/ui/rendering/"
                    + "servlets/" + name + ".java");
            assertTrue(servlet.contains("MediaTypePolicy.applyResponseHeaders"),
                    name + " must apply the media policy to uploaded media");
            assertTrue(servlet.contains("fromUploadedMedia"),
                    name + " must distinguish uploaded media from theme resources");
            assertTrue(servlet.contains("MediaTypePolicy.applyThemeMediaHeaders"),
                    name + " must apply the media policy to media a custom theme finds");
            assertTrue(servlet.contains("WeblogCustomTheme.isMediaFile(resource)"),
                    name + " must check every theme lookup for media files");
            assertTrue(servlet.contains("X-Content-Type-Options"),
                    name + " must refuse sniffing on the theme branch too");
        }
    }

    /** Each upload path must derive the stored type rather than take it. */
    @Test
    public void everyUploadPathGoesThroughThePolicy() throws Exception {
        String[][] callers = {
                {"org/apache/roller/weblogger/ui/struts2/editor/MediaFileAdd.java",
                        "upload.getContentType()"},
                {"org/apache/roller/weblogger/webservices/atomprotocol/"
                        + "MediaCollection.java", "setContentType(contentType)"},
                {"org/apache/roller/weblogger/webservices/xmlrpc/"
                        + "MetaWeblogAPIHandler.java", "setContentType(type)"},
                // Replacing an existing file's body is an upload too.
                {"org/apache/roller/weblogger/ui/struts2/editor/MediaFileEdit.java",
                        "uploadedFile.getContentType()"},
        };
        for (String[] caller : callers) {
            String src = source(caller[0]);
            assertTrue(src.contains("MediaTypePolicy.storedTypeFor"),
                    caller[0] + " must derive the stored type through the policy");
            assertTrue(src.contains("getFileContentManager().canSave"),
                    caller[0] + " must validate the declared type before deriving it");
            assertFalse(src.contains("setContentType(" + caller[1] + ")"),
                    caller[0] + " still stores the client's declared type directly");
        }
    }

    @Test
    public void replacementRoutesUseTheReplacementName() throws Exception {
        String editor = source("org/apache/roller/weblogger/ui/struts2/editor/"
                + "MediaFileEdit.java");
        assertTrue(editor.contains("storedTypeFor(\n                            uploadedFile.getOriginalName()"));

        String atom = source("org/apache/roller/weblogger/webservices/atomprotocol/"
                + "MediaCollection.java");
        assertTrue(atom.contains("storedTypeFor(\n                            replacementName"));
        assertTrue(atom.contains("createMediaResource(mf, response)"),
                "Atom media reads must apply the response policy");
    }
}
