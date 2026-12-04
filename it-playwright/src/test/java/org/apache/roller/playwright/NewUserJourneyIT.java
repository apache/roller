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
package org.apache.roller.playwright;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The path a brand new Roller install puts its first visitor through: register
 * an account, sign in, create a weblog and use the Gaurav theme's Categories
 * menu from the keyboard, then publish and read back an entry,
 * comment on it as the author and as a visitor,
 * upload a media file (the first user is the admin, so the journey also turns
 * file uploads on, which Roller ships disabled), and finally use the authoring
 * dialogs: add a category, cancel an entry delete, and insert the media file
 * into a new entry. An entry with HTML the rich editor would change opens in
 * the HTML textarea, which warns before leaving once it is edited.
 *
 * <p>This is the journey the old Selenium suite covered. Roller only accepts
 * registrations on an install with no users yet, so the test skips when the
 * instance already has one (restart {@code mvn -pl app jetty:run} for a fresh
 * in-memory database) or when it delegates login to an identity provider.
 */
@DisplayName("New user journey")
class NewUserJourneyIT extends BaseIT {

    private static final String USERNAME = "bsmith";
    private static final String FULL_NAME = "Bob Smith";
    private static final String PASSWORD = "roller123";
    private static final String EMAIL = "bsmith@example.com";
    private static final String BLOG_HANDLE = "bobsblog";
    private static final String BLOG_NAME = "Bob's Blog";
    private static final String ENTRY_TITLE = "My First Blog Entry";
    private static final String ENTRY_TEXT = "Welcome to my blog!";
    private static final String CATEGORY_NAME = "Travel";

    // pages
    private static final String LOGIN_PAGE = "roller-ui/login.rol";
    private static final String REGISTER_PAGE = "roller-ui/register.rol";
    private static final String MENU_PAGE = "roller-ui/menu.rol";
    private static final String CREATE_WEBLOG_PAGE = "roller-ui/createWeblog.rol";

    // login form
    private static final String LOGIN_USERNAME = "input[name='j_username']";
    private static final String LOGIN_PASSWORD = "input[name='j_password']";
    private static final String LOGIN_SUBMIT = "#loginForm input[type='submit'], #loginForm button[type='submit']";

    // registration form
    private static final String REGISTER_USERNAME = "#register_bean_userName";
    private static final String REGISTER_SCREEN_NAME = "#register_bean_screenName";
    private static final String REGISTER_FULL_NAME = "#register_bean_fullName";
    private static final String REGISTER_EMAIL = "#register_bean_emailAddress";
    private static final String REGISTER_PASSWORD = "#register_bean_passwordText";
    private static final String REGISTER_PASSWORD_CONFIRM = "#register_bean_passwordConfirm";
    private static final String REGISTER_SUBMIT = "#submit";

    // create-weblog form
    private static final String WEBLOG_NAME = "#createWeblog_bean_name";
    private static final String WEBLOG_HANDLE = "#createWeblog_bean_handle";
    private static final String WEBLOG_EMAIL = "#createWeblog_bean_emailAddress";
    private static final String WEBLOG_SUBMIT = "#createWeblog_0";

    // server admin configuration form
    private static final String GLOBAL_CONFIG_PAGE = "roller-ui/admin/globalConfig.rol";
    private static final String UPLOADS_ENABLED = "input[name='uploads.enabled']";
    private static final String GLOBAL_CONFIG_SAVE = "#saveButton";
    private static final String HTML_SUBSET_PLUGIN = "input[name='commentPlugins'][value='HTMLSubset']";

    // media file upload form
    private static final String MEDIA_UPLOAD_PAGE = "roller-ui/authoring/mediaFileAdd.rol?weblog=" + BLOG_HANDLE;
    private static final String MEDIA_FILE_INPUT = "#fileInput";
    private static final String MEDIA_UPLOAD_SUBMIT = "#uploadButton";
    private static final String MEDIA_THUMBNAIL = "img.mediaFileImage";

    // OPML bookmark import form
    private static final String BOOKMARKS_IMPORT_PAGE = "roller-ui/authoring/bookmarksImport.rol?weblog=" + BLOG_HANDLE;
    private static final String OPML_FILE_INPUT = "input[name='opmlFile']";
    private static final String OPML_IMPORT_SUBMIT = "input.btn-primary[type='submit']";

    // the comment form under a rendered entry
    private static final String COMMENTS_LINK = "a.commentsLink";
    private static final String COMMENTS = "#comments";
    private static final String COMMENT_NAME = "form[name='commentForm'] input[name='name']";
    private static final String COMMENT_EMAIL = "form[name='commentForm'] input[name='email']";
    private static final String COMMENT_CONTENT = "form[name='commentForm'] textarea[name='content']";
    private static final String COMMENT_AUTHENTICATOR = "#commentAuthenticator";
    private static final String COMMENT_ANSWER = COMMENT_AUTHENTICATOR + " input[name='answer']";
    private static final String COMMENT_SUBMIT = "form[name='commentForm'] input[type='submit']";
    private static final String COMMENT_STATUS = ".comments-form .status";

    @Override
    protected boolean usesSetupSession() {
        return true;
    }

    @Test
    @DisplayName("registers an account, creates a weblog, publishes an entry, uploads a media file, imports bookmarks, and uses the authoring dialogs")
    void firstUserCanRegisterAndPublish() {
        goTo(LOGIN_PAGE);
        assumeTrue(page.locator(LOGIN_USERNAME).count() > 0,
                "Roller is not using its own user database");

        register();
        signIn();
        createWeblog();
        useGauravCategoriesMenuFromKeyboard();
        assertRetiredPingPagesAreUnavailable();
        publishEntry(BLOG_HANDLE, ENTRY_TITLE, ENTRY_TEXT);
        assertEntryOnBlog(BLOG_HANDLE, ENTRY_TITLE, ENTRY_TEXT);
        commentOnEntry();
        enableUploads();
        uploadMediaFile();
        importBookmarks();
        addCategoryThroughDialog(BLOG_HANDLE, CATEGORY_NAME);
        cancelEntryDeleteDialog(BLOG_HANDLE, ENTRY_TITLE);
        editEntryInTheHtmlTextarea(BLOG_HANDLE);
        insertMediaFileThroughDialog(BLOG_HANDLE);
        assertPublishingTimeOnOneLine();
    }

    /**
     * The comment form carries no salt, and a comment must be accepted without
     * one from the signed-in author as well as from a visitor. Both have a
     * session by the time they post: the visitor gets one from the comment
     * authenticator, though not from reading the weblog.
     */
    private void commentOnEntry() {
        postComment(page, "A comment from the author");

        try (BrowserContext visitor = newVisitorContext()) {
            Page visitorPage = visitor.newPage();
            visitorPage.navigate(BLOG_HANDLE + "/");
            assertThat(visitorPage.locator(COMMENTS_LINK).first()).isVisible();
            Assertions.assertTrue(visitor.cookies().stream().noneMatch(c -> "JSESSIONID".equals(c.name)),
                    "reading a weblog should not start a session");
            postComment(visitorPage, "A comment from a visitor");
        }
    }

    private void postComment(Page onPage, String text) {
        onPage.navigate(BLOG_HANDLE + "/");
        onPage.locator(COMMENTS_LINK).first().click();

        onPage.locator(COMMENT_NAME).fill(FULL_NAME);
        onPage.locator(COMMENT_EMAIL).fill(EMAIL);
        onPage.locator(COMMENT_CONTENT).fill(text);
        // the authenticator is fetched by script and asks for a sum, "3 + 42 ="
        assertThat(onPage.locator(COMMENT_ANSWER)).isVisible();
        var sum = Pattern.compile("(\\d+) \\+ (\\d+) =")
                .matcher(onPage.locator(COMMENT_AUTHENTICATOR).textContent());
        Assertions.assertTrue(sum.find(), "the comment authenticator should ask for a sum");
        onPage.locator(COMMENT_ANSWER).fill(String.valueOf(
                Integer.parseInt(sum.group(1)) + Integer.parseInt(sum.group(2))));
        onPage.locator(COMMENT_SUBMIT).click();

        assertThat(onPage.locator(COMMENT_STATUS)).containsText("Your comment has been accepted");
        assertThat(onPage.locator(COMMENTS)).containsText(text);
    }

    private void assertRetiredPingPagesAreUnavailable() {
        goTo(GLOBAL_CONFIG_PAGE);
        assertThat(page.locator("a[href*='commonPingTarget']")).hasCount(0);
        goTo("roller-ui/authoring/entries.rol?weblog=" + BLOG_HANDLE);
        assertThat(page.locator("a[href*='pings.rol']")).hasCount(0);
        for (String url : new String[] {
                "roller-ui/admin/commonPingTargets.rol",
                "roller-ui/admin/commonPingTargetAdd.rol",
                "roller-ui/admin/commonPingTargetEdit.rol",
                "roller-ui/authoring/pings.rol?weblog=" + BLOG_HANDLE}) {
            APIResponse response = page.request().get(baseUrl + url);
            Assertions.assertEquals(404, response.status(), "Retired page should be absent: " + url);
        }
    }

    private void register() {
        goTo(REGISTER_PAGE);
        assertThat(page).hasTitle(Pattern.compile("New User Registration"));

        // on a fresh install registration must be open; against a developer's
        // long-running instance (no expected auth declared) skip instead
        boolean registrationOpen = page.locator(REGISTER_USERNAME).count() > 0;
        if (expectedAuth().isEmpty()) {
            assumeTrue(registrationOpen,
                    "registration is closed: this journey needs a fresh install with no users yet");
        } else {
            Assertions.assertTrue(registrationOpen,
                    "registration is closed, but a fresh install was expected to accept its first user");
        }

        page.locator(REGISTER_USERNAME).fill(USERNAME);
        page.locator(REGISTER_SCREEN_NAME).fill(USERNAME);
        page.locator(REGISTER_FULL_NAME).fill(FULL_NAME);
        page.locator(REGISTER_EMAIL).fill(EMAIL);
        page.locator(REGISTER_PASSWORD).fill(PASSWORD);
        page.locator(REGISTER_PASSWORD_CONFIRM).fill(PASSWORD);

        // the form enables its submit button from an onkeyup handler, which
        // fill() does not fire, so send a real key press to trigger validation
        page.locator(REGISTER_PASSWORD_CONFIRM).press("End");
        assertThat(page.locator(REGISTER_SUBMIT)).isEnabled();
        page.locator(REGISTER_SUBMIT).click();
    }

    private void signIn() {
        goTo(LOGIN_PAGE);
        page.locator(LOGIN_USERNAME).fill(USERNAME);
        page.locator(LOGIN_PASSWORD).fill(PASSWORD);
        page.locator(LOGIN_SUBMIT).first().click();

        goTo(MENU_PAGE);
        assertThat(page).hasTitle(Pattern.compile("Your Weblogs"));
    }

    private void createWeblog() {
        goTo(CREATE_WEBLOG_PAGE);
        assertThat(page).hasTitle(Pattern.compile("Create Weblog"));

        page.locator(WEBLOG_NAME).fill(BLOG_NAME);
        page.locator(WEBLOG_HANDLE).fill(BLOG_HANDLE);
        page.locator(WEBLOG_EMAIL).fill(EMAIL);
        page.locator(WEBLOG_SUBMIT).click();

        // the new weblog is now listed on the main menu
        goTo(MENU_PAGE);
        assertThat(page.getByText(BLOG_NAME).first()).isVisible();
    }

    /**
     * The Gaurav theme's Categories menu, now plain JavaScript, keeps the
     * keyboard behaviour of Bootstrap's dropdown: Arrow Down or Space opens it,
     * Arrow Down moves through its links, Arrow Up moves back, and Escape
     * closes it and returns focus to the toggle. Opening it with a click
     * focuses the toggle, so the arrow keys work then too. A new weblog has
     * several categories, so the menu is there.
     */
    private void useGauravCategoriesMenuFromKeyboard() {
        goTo("roller-ui/authoring/preview/" + BLOG_HANDLE + "/?theme=gaurav");
        Locator dropdown = page.locator("li.dropdown");
        Locator toggle = dropdown.locator("[data-toggle='dropdown']");
        Locator items = dropdown.locator(".dropdown-menu a");
        Pattern open = Pattern.compile("\\bopen\\b");

        toggle.focus();
        page.keyboard().press("ArrowDown");
        assertThat(dropdown).hasClass(open);
        assertThat(toggle).hasAttribute("aria-expanded", "true");
        page.keyboard().press("ArrowDown");
        assertThat(items.nth(0)).isFocused();
        page.keyboard().press("ArrowDown");
        assertThat(items.nth(1)).isFocused();
        page.keyboard().press("ArrowUp");
        assertThat(items.nth(0)).isFocused();

        page.keyboard().press("Escape");
        assertThat(dropdown).not().hasClass(open);
        assertThat(toggle).hasAttribute("aria-expanded", "false");
        assertThat(toggle).isFocused();

        page.keyboard().press(" ");
        assertThat(dropdown).hasClass(open);
        page.keyboard().press("Escape");
        assertThat(dropdown).not().hasClass(open);

        // A click focuses the toggle too, which Safari doesn't do for links
        // by itself, so the arrow keys work after a click.
        toggle.blur();
        toggle.click();
        assertThat(dropdown).hasClass(open);
        assertThat(toggle).isFocused();
        page.keyboard().press("ArrowDown");
        assertThat(items.nth(0)).isFocused();
        toggle.click();
        assertThat(dropdown).not().hasClass(open);
    }

    private void enableUploads() {
        goTo(GLOBAL_CONFIG_PAGE);
        // HTMLSubset is the default comment plugin, and saving the page must
        // keep it enabled
        assertThat(page.locator(HTML_SUBSET_PLUGIN)).isChecked();
        page.locator(UPLOADS_ENABLED).check();
        page.locator(GLOBAL_CONFIG_SAVE).click();
        assertThat(page.locator(UPLOADS_ENABLED)).isChecked();
        assertThat(page.locator(HTML_SUBSET_PLUGIN)).isChecked();
    }

    private void uploadMediaFile() {
        goTo(MEDIA_UPLOAD_PAGE);
        page.locator(MEDIA_FILE_INPUT).setInputFiles(pngFile());
        page.locator(MEDIA_UPLOAD_SUBMIT).click();
        assertThat(page).hasTitle(Pattern.compile("Media File Upload Complete"));

        // the uploaded image the success page shows is really served back
        String thumbnail = page.locator(MEDIA_THUMBNAIL).first().getAttribute("src");
        String mediaUrl = URI.create(page.url()).resolve(thumbnail.replace("?t=true", "")).toString();
        APIResponse media = page.request().get(mediaUrl);
        Assertions.assertEquals(200, media.status());
        Assertions.assertEquals("image/png", media.headers().get("content-type"));
    }

    private Path pngFile() {
        try {
            Path png = Files.createTempFile("roller-upload", ".png");
            ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "png", png.toFile());
            return png;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void importBookmarks() {
        goTo(BOOKMARKS_IMPORT_PAGE);
        page.locator(OPML_FILE_INPUT).setInputFiles(opmlFile());
        page.locator(OPML_IMPORT_SUBMIT).click();

        // a successful import lands on the blogroll page with a new
        // imported-<timestamp> blogroll to switch to; poll rather than
        // sampling the content once, the redirect can still be rendering
        assertThat(page).hasTitle(Pattern.compile("Blogroll"));
        page.waitForFunction("() => /imported-\\d+/.test(document.body.innerHTML)");
    }

    private Path opmlFile() {
        try {
            Path opml = Files.createTempFile("roller-bookmarks", ".opml");
            Files.writeString(opml, """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <opml version="1.1">
                        <head><title>Journey Blogroll</title></head>
                        <body>
                            <outline text="Apache Roller" type="link" url="https://roller.apache.org/"/>
                            <outline text="Apache Software Foundation" type="link" url="https://www.apache.org/"/>
                        </body>
                    </opml>
                    """);
            return opml;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
