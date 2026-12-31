# Apache Roller — Changes

## 7.0.0

### Improvements

- **Shared theme switching stays available when custom themes are off.**
  Weblog administrators can still open Design → Theme to switch between
  bundled shared themes while `themes.customtheme.allowed=false`; custom theme
  selection, stylesheets and templates remain disabled both in the menu and
  server-side.
- **Redesigned media library.** Browsing, search and upload were rebuilt
  around one page per folder (PR #233).
  - One search box with type filters, a search scope (this folder or all
    folders), sorting by date, name or type, and paging that keeps its place.
  - Upload several files at once by choosing or dragging them. Each file
    gets its own result, and only the files that failed are retried.
  - A details page for each file, with a preview, its facts, a copy-URL
    button and the edit form. The description is used as the image's alt text.

- **Redesigned categories page.** Categories are one list you can reorder.
  - Drag a category by its handle, or use the arrow keys on the handle, to
    change the order themes show categories in.
  - Each category shows how many entries it has, linked to those entries.
  - Add and edit in one dialog with field-level checks and an image preview.
    When media uploads are on, the dialog can choose the category image
    from the media library. Deleting a category that has entries asks
    where to move them.
  - The page works on phones, and a short message confirms each change.

- **AtomPub can manage templates and categories.** New collections
  in each weblog's workspace, documented in the user guide:
  - Templates (standard and mobile versions) for weblog administrators,
    when the weblog uses a custom theme.
  - Categories, including an RFC 5023 category document at
    `/{handle}/categories.atomcat`. The entries collection lists its
    categories inline, as before, and also references that document.

- **New AtomPub Guide** (`docs/roller-atompub-guide.adoc`). It documents
  every AtomPub URI, permission, element and status code, with examples
  that the test suite checks against the code.

- **Redesigned blogroll page.** A weblog's blogrolls are listed beside
  their links, and each blogroll has its own address.
  - Drag a link by its handle, or use the arrow keys on the handle, to
    change the order themes show links in.
  - Select links to move them to another blogroll or delete them.
  - Add and edit links in one dialog that starts with the URL, fills in the
    name from it, and checks each field. OPML import is back on the page.
  - The default blogroll can't be renamed, since themes find it by its
    name, and the page works on phones.

- **Form labels sit above their fields.** In the admin forms a label used to
  sit in a column beside its field, so short labels were a long way from
  their inputs and long ones wrapped onto two lines. Labels are now above
  their fields at every width, as they already were on phones. On the entry
  editor, the Permalink and Status rows line up with the rest and the status
  is shown as a badge.

### Bug fixes

- **Category descriptions are shown as text.** The Hyde, Terminal and
  PaperMod themes printed a category's description into its page as markup.
  Descriptions are now escaped before templates get them, and removing HTML
  from a description, tagline or title also removes unclosed tags whose names
  have characters such as `_` or `:`.
- **Signing in with OIDC during initial setup needs the setup token.**
  The setup token page could be skipped by writing the sign-in address
  differently, and an OIDC sign-in during setup created the first account
  without checking the token. The setup gate now checks the decoded address,
  and the first account is created only for the browser that entered the
  setup token.
- **Signing in after a form asks you to returns you to that page.** A form
  submitted after the session ended, such as Clear on the Cache Info page,
  went to the login page and then to the front page. Signing in now returns
  to the page the form was on. The form itself is still not resubmitted.
- **Draft, pending and scheduled entries are highlighted again.** The entries
  list showed every row in the same colors, so the Draft, Pending and
  Scheduled key above it matched nothing. Pending invitations on the Members
  page get their highlight back too.
- **Allowed and forbidden upload extensions can be separated by spaces.**
  "jpg png" used to be read as one extension, "jpgpng", so every upload was
  rejected. Commas, spaces or both now work, the settings say so, and the
  upload error points administrators to Server Admin, Configuration.
- **Renaming a media file follows the upload rules.** A file could be given a
  forbidden extension by renaming it after upload. The new name is now checked
  against the allowed and forbidden extensions, as an upload is.
- **New users can register after the first.** Registrations after the first
  administrator's failed with a database error; they now work again.
- **Limited members no longer see an access denied page after deleting a
  draft.** Deleting from the entry editor removed the draft, then opened the
  entries list, which needs the Author role. They now return to the editor.
- **Multipart upload limits follow Site Settings.** Multipart requests to the
  Roller UI allow as many files of the "Maximum file size" set in Site
  Settings as one media upload may contain (`uploads.maxFilesPerRequest`, 20
  by default), plus 1 MiB of form data: 41 MiB with the default 2 MB.
- **Weblog content is served only at the weblog's own addresses.** Direct
  requests to `/roller-ui/rendering/page/`, `feed/`, `search/` and
  `resources/` now answer 404; Roller reaches those servlets by forwarding the
  weblog's public URLs. Comment posts, RSD and
  `/roller-ui/rendering/media-resources/` links in entries work as before.
- **The 403 page shows a plain message with a link home**, like the 404
  page, instead of the container's error table. Defunct bookmarking links
  (del.icio.us, Digg, Slashdot, Technorati) are removed from the Fauxcoly and
  Gaurav themes.
- **The Permission Denied page links back into Roller.** It now ends with
  links to the Main Menu and the site's home page.
- **Mail subjects stay on one line.** Line breaks in an entry title or
  weblog name are sent as spaces in notification and invitation subjects.
- **Password fields take long passwords.** The registration, profile and
  user admin forms cut passwords off at 20 or 30 characters without saying
  so. They now take the whole password, and a password over 72 bytes is
  refused with a message.
- **The comment filter works after editing a comment.** Saving a comment
  on the Comments page left the filter form with a used-up form token, so
  filtering then failed with an error.
- **New passwords can't be the external-login placeholder.** Registration,
  the profile page and user administration refuse
  `users.passwords.externalAuthValue` (by default `<externalAuth>`) as a
  password, and it never works as one. When you change that setting, list its
  earlier values in the new `users.passwords.externalAuthValue.previous`
  (comma-separated) so they're treated the same. A login refused for this
  reason is logged, and an administrator can set a new password for an
  account that used one (#304, #364).
- **Roller UI stylesheets, scripts and images don't start a session** (#310).
- **The LDAP comment authenticator escapes the commenter's user name** when
  it builds the bind name (#322).
- **Changing a password ends the account's other sessions.** Saving a new
  password in the profile, an administrator's reset, or disabling an account
  now logs out that user's other browsers at their next Roller UI page; the
  session that made the change stays logged in (#321).
- **Removing a user's admin role takes effect at once.** A user who was
  logged in when an administrator took away their admin role can no longer
  open the Server Admin pages, the Planet pages or pages limited to `admin` by
  a `security.access` rule, from their next request. Before, they kept that
  access until they logged out or their session ended.
- **Profiles of OpenID Connect users can be saved again.** Their random
  placeholder password was longer than BCrypt accepts, so saving the profile
  failed (#323).
- **Later pages of a feed are cached separately.** A feed's `?page=N` now has
  its own cache entry, and page numbers are kept between 0 and 10,000 (#313).
- **"nofollow" is added to links that need it.** `addNofollow` only touched
  links that already had `rel="nofollow"`. It now parses the HTML with jsoup
  and adds nofollow to each link's own `rel` value, so its output is jsoup's
  normalized HTML: open tags are closed and attribute values are
  double-quoted (#318).
- **HTML comments are cleaned with jsoup.** The HTMLSubset comment plugin
  and HTML comment e-mails keep the same tags and link schemes, but a tag
  outside them is now removed, keeping its text, instead of being shown as
  markup, and a link keeps its address when it has other attributes (#353).
- **Tags of a scheduled entry are counted once, when it goes live.** Entries
  posted through AtomPub with a future date showed their tags in tag counts
  early and counted them twice (#316).
- **A weblog's only administrator can't resign from it**, and the main menu
  says why. After resigning, the main menu now shows whether it worked.
  Declining an invitation only removes a pending invitation, and declining
  one you already accepted says you're already a member (#322).
- **Passwords stored with an older encoding are upgraded at login.** With
  `passwds.encryption.lazyUpgradeFrom` set (`SHA` by default), passwords from
  older Roller versions could be used to log in, but they stayed stored in the
  old encoding. A successful login now stores the password again with
  `passwds.encryption.algorithm`, bcrypt by default. Nothing is rewritten when
  that would store plain text, that is while `passwds.encryption.enabled` is
  off or the algorithm is `noop`.
- **A form submitted after the session expired no longer ends in an error
  after logging in.** Roller used to send the browser back to the form's
  address with the old submission, which its form check then refused with an
  "Unexpected Exception" page. The login now goes to the usual start page;
  only pages opened with a plain link are returned to.
- **"Remember me" on the login page works again.** The checkbox still used
  Spring Security 3's parameter name, so ticking it set no remember-me cookie
  on sites with `rememberme.enabled=true`. It isn't offered with LDAP login,
  since a remembered login couldn't be checked against the directory.
- **Weblogs no longer advertise XML-RPC while it is switched off.** With
  `webservices.enableXmlRpc` off, each weblog page still linked to an RSD
  document listing the Blogger and MetaWeblog endpoints, which then answered
  404. The link now appears, and the RSD document answers, only while both
  that setting and the weblog's client support are on. Refused XML-RPC
  requests are logged at debug level instead of as a warning each.
- **A search index rebuild that is interrupted is redone at the next start.**
  When Roller replaced the index at startup it also deleted the marker that
  records an unclean shutdown, so if it was stopped during the rebuild, the
  next start kept the incomplete index.
- **The entry editor's "Pinned to main" checkbox shows its tooltip.** The
  attribute was misspelled, so the help text never appeared.
- **A bad date pattern in a theme no longer blanks the page.**
  `$utils.formatDate` logs a warning and uses the locale's standard date and
  time format. Older themes often pass a message key that no longer exists,
  such as `macro.weblog.date.timestampFormat`, which `$text.get` returns as is.
- **Requested tags are checked and encoded on every weblog page.** A custom
  page given `tags=` together with an entry now answers 404 for tags the
  weblog doesn't have, as it already did without an entry. The tag names are
  HTML-encoded in the feed link titles and in the tag pages of the Gaurav,
  Fauxcoly, Hyde, Terminal and PaperMod themes. The page cache, including the
  front page weblog's, keys such pages by page name and tags, so they are no
  longer served in place of each other.
- **Entry titles show as text in the next/previous links and the big
  calendar.** The links on a permalink page and the titles in
  `#showWeblogEntryCalendarBig` now drop markup, decode entities and encode the
  result, the same way the rest of the page shows titles. A title saved with
  `&amp;` no longer turns into `&amp;amp;`, and the calendar cuts long titles
  at 20 visible characters.
- **Deleting the front page weblog brings back the welcome page.** The site
  kept pointing at the deleted weblog's handle, so the front page broke until
  an admin chose another weblog. The setting is now cleared when that weblog is
  deleted.
- **Meta descriptions are always encoded.** A weblog's "about" text or an
  entry's search description containing a quote no longer cuts the
  `<meta name="description">` tag short, whether or not weblog admins are
  trusted.
- **Saving the "Create weblog" form follows the site setting.** When "Allow
  users to create weblogs" is off, saving the form now refuses, as opening it
  already did.
- **Only the site's first account becomes an administrator.** With
  `users.firstUserAdmin` on, a new account was made an administrator whenever
  no enabled account existed. Disabled accounts now count too.
- **A database password made only of hex digits no longer stops Roller from
  starting.** EclipseLink mistook such a password for an encrypted one and
  failed with "Database password was encrypted by deprecated algorithm".
- **Page menus list a weblog's custom pages again.** `#showPageMenu` and the
  menus in the Gaurav and PaperMod themes loop over `$weblog.pages`, which
  had stopped existing, so pages marked "include in page menu" never appeared.
- **Reading a weblog no longer starts a session.** Every page, feed and
  resource request from a visitor or crawler was given an HTTP session and a
  form token it had no use for.
- **Search shows how many entries matched and pages through all of them.**
  The count was the number of results on the current page, so it never went
  above ten and there was no link to a second page. Results past the first
  500 matches can now be reached too: paging goes as far as the newest 5,000
  matches, a limit the new `search.results.max` property sets. The count is
  the number of matches in the search index, so it can be higher than the
  number of entries the pages reach.
- **AtomPub fixes found while running a 7.0.0 snapshot.**
  - Uploaded media files get the usual extension for their type:
    `image/svg+xml` gives `.svg`, parameters such as `charset` are ignored,
    and a `Slug` that already has a matching extension keeps it.
  - The `next` and `previous` links of a named media directory include the
    slash before the offset, so paging through it works.
  - Characters that XML 1.0 does not allow are left out of AtomPub
    responses, so one stored control character no longer makes a whole page
    unreadable.
  - A file uploaded over AtomPub can be read back through its `edit-media`
    URI; it answered 404.
- **The rich text editor's menus show their labels again.** Summernote is
  upgraded to 0.9.1, and the panel chevron no longer appears on the
  editor's menu items.
- **Fixes found while upgrading a 6.1 site to a 7.0.0 snapshot.**
  - The database create and upgrade result pages show a clear status, one
    Start Roller button, and the script output in a panel you can expand.
  - The media library opens, and theme import works, for weblogs that have
    no default media folder; Roller creates the folder instead of failing.
  - A custom template with no content logs one warning line instead of a
    stack trace.
  - The 404 page shows a plain message and a link to the home page, not
    the server's internal error text.
  - The Theme and Create Weblog pages work with a shared theme whose
    `theme.xml` names a preview image that isn't there; they show no preview
    instead of failing to load the theme's description.
  - The Emoticons plugin no longer changes text inside HTML tags or
    comments, so the `:x` in an attribute such as `xmlns:xlink` stays as it
    is; in an embedded SVG it used to become an emoji.
- **HTML comments keep more of what their authors wrote.** The HTML subset
  that comments may use is now built with jsoup's Cleaner:
  - A link such as `<a href="https://example.com/" title="x">` keeps its
    `href` and loses only the other attributes; it used to lose the `href` as
    well. A relative link, such as `<a href="/downloads">`, keeps its address.
  - `<code>`, `<em>` and `<strong>` are now in the subset. A tag of the subset
    with attributes, such as `<pre class="brush: java">`, keeps the tag and
    loses the attributes, instead of being shown as text.
  - Common inline tags outside the subset, such as `<abbr>`, `<span>` and
    `<img>`, are removed and their text kept. Other markup, and text such as
    `a<b` or `AT&T`, is shown as typed, as before.
  - A numeric character reference without its `;`, such as `&#60`, is read
    as browsers read it.
  - A tag a comment leaves open is closed at the end of the comment, so it no
    longer changes the rest of the page.
- **Deleting a category that is already gone returns to the list.** Deleting
  a category removed from another browser window showed an empty Delete
  Category page; it now says the category was not found.

### Behaviour changes worth reading before upgrading

- **Only weblog Admins can change a custom theme's scripts and stylesheets.**
  Replacing, renaming, moving or deleting a media file that a custom theme
  serves as a script or stylesheet now needs weblog Admin, as does changing
  any file's original path. Authors still manage their own media files,
  including uploads migrated from older versions.

- **Templates see only published entries and approved comments.**
  `$weblog.getWeblogEntry(anchor)` in a custom template, and the same call on
  a weblog reached through `$site`, now returns null for draft, pending and
  scheduled entries. A category's `retrieveWeblogEntries(...)` returns only
  published entries, and an entry's `getComments(...)` only approved comments,
  whatever arguments the template passes.

- **The Admins of an aggregated front-page weblog are trusted, and only global
  admins manage them.** With `site.frontpage.weblog.aggregated=true` and
  custom themes on, that weblog's templates can read the whole site through
  `$site` and `$planet`, so the security model trusts its Admins for what
  those templates read. While aggregation is on, only a global admin can
  grant, invite, change or remove Admin there. Review that weblog's Admins
  and pending invitations whenever you turn aggregation on or change the
  front-page weblog (`docs/security-model.md`).

- **The front-page weblog's other Admins can't resign, and an invitation
  offers one role.** While aggregation is on, only a global admin can remove
  an Admin of the front-page weblog, including the Admin's own role.
  Inviting a member accepts only Admin, Author or Limited.

- **Weblog templates have render limits.** A page stops rendering, with a
  logged error, once it writes more than `rendering.maxOutputChars` (10 MB),
  inserts a longer string, or runs longer than `rendering.maxRenderSeconds`
  (30 seconds), and the page isn't cached. A `#foreach` of more than 100,000
  passes fails the same way. `#parse` and `#include` load only the weblog's
  own templates. Error pages no longer show template ids (#367).
- **Macros defined in a template belong to that template.** A macro defined
  inline in a template works in that page and in the templates it
  `#parse`s, and one weblog's macro no longer replaces another's of the same
  name. A custom theme that calls a macro defined in a different template,
  which it doesn't `#parse`, now prints the call as text. Define the macro in
  the page that calls it, or `#parse` the template that defines it. Library
  macros (`roller.vm`, `weblog.vm` and a site's own `roller-custom.vm`) stay
  global (#367).
- **Configuration log messages show property names without values**, so
  DEBUG logging no longer writes passwords and secrets from
  `roller-custom.properties` to the log, and neither does the INFO message
  for JPA properties set there. Weblog lookup errors print handles on one
  line, as in 6.1.8.
- **Entries with scripts or embeds open as HTML.** If an entry contains
  scripts, frames, embedded objects, event-handler attributes or
  `javascript:` links, the rich-text editor opens it in the HTML textarea
  with a notice, and the stored HTML is kept as is. Entries with forms, some
  Bootstrap data attributes (such as `data-toggle`), a link or URL-like word
  containing `<`, as in some code samples, or an iframe or other tag that the
  editor's code view removes, even inside an HTML comment, also open in the
  textarea (#319).
- **Names are shown as text.** Screen and full names are HTML-escaped where
  templates print them and written as plain text in feeds; commenter names
  and addresses are escaped in HTML notification emails; HTML comments are
  escaped unless the HTMLSubset plugin applies to them (#318).
- **Templates no longer get users' email addresses.** `$user.emailAddress`
  and the other user objects in templates, including the logged-in visitor,
  no longer provide one, as in 6.1.8. Bundled themes don't use it. A custom
  theme that does shows the reference itself, such as `$user.emailAddress`,
  unless it's written `$!user.emailAddress` or inside an `#if`.
- **Limits on uploads and fetched feeds.** Images with more pixels than
  `uploads.thumbnail.maxPixels` (50 million) are stored without a thumbnail,
  and so are TIFF images (#315). Planet stops reading a feed past
  `planet.aggregator.fetch.maxBytes` (5 MB) or
  `planet.aggregator.fetch.maxSeconds` (30 seconds), and fetches only http
  and https URLs (#314).
- **Blogger and MetaWeblog return at most 200 recent entries**, including
  when the requested count is zero or negative, as in 6.1.8.
- **AtomPub checks.** Publishing an entry through an AtomPub update needs the
  permission to publish, media uploads over `uploads.file.maxsize` are
  refused with 413 before they're stored, and entries show the creator's
  email address only to the creator (also in MetaWeblog responses) (#316).
- **XML-RPC and AtomPub refuse password logins when `authentication.method`
  is `oidc`**, as the login form already does, so neither API can be used on
  a site with only OpenID Connect login. With `db-oidc`, accounts that have a
  Roller password can still use them.
- **Search queries are limited to 256 characters**, after spaces around them
  are dropped, and a query the search engine can't run finds nothing (#322).
- **The OpenID Connect identity can't be changed from the profile or
  registration forms**; only Roller's OpenID Connect login sets it (#322).
- **Weblog pages ignore a `skipCache` query parameter** (#313).
- **An OpenID Connect login doesn't move an account that is already
  linked.** When an account is linked to one OpenID Connect identity, a login
  from another provider with the same username and verified email is refused
  instead of relinking it. An administrator can change the identity under
  Server Admin > User Admin. An OpenID 2.0 URL left from before the upgrade
  is still replaced at the first OpenID Connect login.
- **Check "Absolute URL to site" (`site.absoluteurl`) after upgrading.**
  Roller no longer takes the site's URL from the first request after a start.
  New installs save it during setup, and on an upgraded site where it's empty,
  the first administrator to open the Roller UI saves it from that request,
  unless it's a local or private address. Check it under Server Admin >
  Configuration, and correct it if the site is reached through a proxy or more
  than one host name. While it's empty, each request's own URL is used for its
  links, cached pages are kept per host name, comment notifications are sent
  without links, account activation and invitation emails aren't sent, and
  background tasks such as the planet sync wait for it. Links keep the
  request's https scheme and port.
  `WebloggerRuntimeConfig.setAbsoluteContextURL` and
  `InitFilter.getAbsoluteUrl` are removed (#320).
- **The Design pages follow "Allow custom themes".** While
  `themes.customtheme.allowed` is off (the default), the theme, stylesheet and
  template pages answer as unavailable, as the hidden Design menu already
  implied, and the XML-RPC `blogger.setTemplate` call is refused. Weblogs that
  already use custom templates keep showing them. Turn the setting on in
  Server Settings to edit templates again.

- **Blogger and MetaWeblog requests have a size limit.** Roller now answers
  XML-RPC itself instead of through Apache XML-RPC. Clients see the same
  methods, faults and fault codes, but a request larger than 1 MiB is
  refused with HTTP 413. While uploads are on, the limit is raised to fit
  the largest allowed upload as base64, up to 32 MiB, so a file larger
  than about 23 MB has to be uploaded in the media library instead of
  through a blog client. The limit also applies to the
  decompressed size of a gzip-encoded request. Only the standard XML-RPC
  value types are accepted.
  Two other differences: characters outside the Basic Multilingual Plane,
  such as emoji, are now sent as valid XML (the old library wrote each
  surrogate half as its own reference, which clients rejected), and stored
  carriage returns are now sent as `&#13;`, so clients receive line breaks
  as stored rather than normalised to `\n`.

- **Themes from Roller 5.0 or earlier may need updating.** Roller 5.1 removed
  the pre-3.0 macros in `WEB-INF/velocity/deprecated/`, such as
  `#showWeblogEntries` and `#showBookmarks`, and referrer macros such as
  `#showReferrersList`. A template that still calls one prints the call as
  plain text. Compare your custom
  templates with the macros in `WEB-INF/velocity/weblog.vm`, or switch to a
  shared theme and customize from there.

- **The obsolete weblog update ping feature is removed.** Public ping services
  have largely shut down following years of ping spam. The 7.0 database upgrade
  drops the three ping tables and removes their settings and task lock. Remove
  `PingQueueTask` from `tasks.enabled`, and remove any `tasks.PingQueueTask.*`
  and `pings.*` settings from `roller-custom.properties` before upgrading.
  If the removed task class is still configured, Roller logs a task-loading
  error and continues startup.

- **Roller now runs on Jakarta EE**
  ([ROL-2183](https://issues.apache.org/jira/browse/ROL-2183)). It needs Java 21
  or later and a Servlet 6.1 container such as Tomcat 11. Tomcat 9 and other
  `javax.servlet` containers can no longer run Roller.
- **The search index is rebuilt when upgrading from Roller 6.1.6 or
  earlier.** Roller 7 uses Lucene 10, which reads the index Roller 6.1.7
  writes. An older index either holds fields Roller no longer indexes or,
  like the Lucene 8 index of Roller 6.0, can't be read at all. Roller
  replaces it at first startup and rebuilds it in the background, so no
  action is needed. Search results are complete again once the log shows
  "Completed rebuilding index".
- **A search word with a hyphen or other punctuation must match all its
  parts.** Search has always required every word, but a word the index splits
  into parts, such as `spring-boot`, `wi-fi` or `AT&T`, used to match entries
  with any one part. With Lucene 10 it needs all of them, so `spring-boot`
  finds the same entries as `spring boot`, and such searches can return far
  fewer results than before.
- **OAuth 1.0a is removed** ([ROL-2183](https://issues.apache.org/jira/browse/ROL-2183)).
  AtomPub accepts only BASIC authentication, and the OAuth credentials page and
  consumer keys are gone. If `webservices.atomPubAuth` is still set to `oauth`,
  AtomPub refuses every request until you set it to `basic`.
- **OpenID 2.0 login is removed** ([ROL-2183](https://issues.apache.org/jira/browse/ROL-2183)).
  Sites with `authentication.method` set to `openid` or `db-openid` must switch
  to another method before upgrading.
- **AtomPub no longer uses ROME Propono.** Roller now has its own AtomPub
  server. The `propono.properties` file and the `RollerAtomHandlerFactory`
  extension point are removed, so a deployment that configured its own
  `AtomHandlerFactory` (for example, for custom authentication) no longer has
  that handler. AtomPub clients see no change.
- **Icons and images without a compatible license are gone.** The Gaurav theme
  no longer ships Font Awesome 3, and the Gaurav and Fauxcoly themes, the
  admin pages and the Emoticons plugin no longer use Silk icons or images of
  unknown origin. Bootstrap Icons replace them, drawn inline so they look the
  same in a customized copy of a theme. The Emoticons plugin now turns `:-)`
  into a Unicode emoji instead of an image from `/images/smileys/`, which is
  removed along with `/images/editor/` and most Silk icons in `/images/`.
  The standard feed icon, the RSS, Atom and OPML badges, the OpenID logo and
  the permalink and launch-link icons in `/images/` are gone too, with feed
  links now drawn as a Bootstrap Icons feed icon. The unused admin colour
  themes under `/roller-ui/theme/` and three unused images in
  `/roller-ui/images/` are removed.
  Custom templates that link to those files, or to `font-awesome.min.css` or
  the theme icons other than `asf-logo.png`, show broken images until they
  are updated. Weblogs already using a customized copy keep their own copies
  of the old files. Search term highlighting in both themes now uses a new
  `js/search-highlight.js`; customized search pages that load `searchhi.js`
  keep working only while their copy of that file remains.

- **The Gaurav theme no longer ships jQuery or Bootstrap's JavaScript.** A
  small script, `js/navbar.js`, now opens its navbar menu and Categories
  dropdown, with the same mouse and keyboard behaviour. A weblog that uses the
  shared theme but has its own templates loading the theme's `js/jquery.js` or
  `js/bootstrap.js` gets errors for those files until the templates load their
  own copy. Weblogs already using a customized copy of the theme keep their
  own copies of the old files.

- **Comments are limited to 10,000 characters.** Longer comments are refused,
  with a message saying so, before they are previewed or checked by the
  comment validators. The commenter's name, e-mail address and URL are limited
  to 255 characters each, the size of the columns that store them. Set `comment.maxLength` in `roller-custom.properties` to
  change the limit. The bundled `bannedwordslist.txt` rules match the same
  domains as before but look at most 63 characters between their parts; a
  copy of the old file in the uploads directory is still used if present.
- **Spring Security is configured in Java; `WEB-INF/security.xml` is gone.**
  Sites that edited that file move their changes to `roller-custom.properties`:
  - LDAP login is set with `authentication.method=ldap` and the new
    `users.ldap.url`, `users.ldap.managerDn`, `users.ldap.managerPassword`,
    `users.ldap.userSearchBase`, `users.ldap.userSearchFilter` and
    `users.ldap.defaultRole` properties, instead of uncommenting beans. A
    blank `users.ldap.defaultRole` gives directory users only the roles Roller
    has for them. With `ldap`, every login goes to the directory, so database
    passwords, including administrators', are no longer checked. Directory
    connections time out (`users.ldap.connectTimeout`, `users.ldap.readTimeout`),
    and other JNDI settings are `users.ldap.env.<name>` properties.
  - Extra URL rules, such as a private weblog for one role, are
    `security.access.<path>=<roles>` properties, for example
    `security.access./family/**=family`. These rules match paths without
    regard to case, the most specific one applies, and they add to Roller's
    own rules rather than replacing them. They also apply to the addresses
    Roller renders the weblog at internally. They don't cover the login page or
    the files it loads, nor the install, upgrade and first-registration pages
    while Roller is being set up, so a rule for `/**` leaves login and setup
    working.
  - `webjars` and `oauth2` are now reserved like `theme` and `images`, and
    can't be used as weblog handles. A weblog that already has one of those
    handles is no longer shown at its address.
  - Roller refuses to start while a `WEB-INF/security.xml` is still in
    place, so a customized copy can't be ignored without notice.
- **The login form needs Spring Security's CSRF token.** Roller's login page
  includes it. A theme or script that posts straight to
  `/roller_j_security_check` has to read the `_csrf` field from the login
  page first and send it back. A login posted without a valid token, for
  example from a login page left open past the session timeout, goes back to
  the login page with a message to try again. Other forms keep using Roller's
  own salt check.

- **A weblog's banned words are plain words, not regular expressions.** With
  `weblogAdminsUntrusted=true` (the default), each line of a weblog's banned
  words on Weblog Settings matches as literal text, in any case, as a whole
  word, including lines that begin with `(`. A word in Chinese, Japanese,
  Thai or another script written without spaces matches anywhere in the
  text. A line that is only letters, digits and spaces in parentheses, such
  as `(casino)`, matches that text anywhere, in any case, so such rules from
  earlier versions keep working. Other rules written as regular expressions,
  such as `(casino|poker)` or `viagra|cialis`, no longer match what they used
  to; Weblog Settings lists them so the weblog admin can rewrite them as
  words. The built-in list, the site-wide list in Server Admin, and weblog
  rules on sites with `weblogAdminsUntrusted=false` are still regular
  expressions. A regular expression rule that takes over a second on one
  value, or runs out of stack, is logged; a comment is then treated as spam,
  and a referrer is let through.

- **HTML from weblog users is cleaned with jsoup.** While
  `weblogAdminsUntrusted` is on (the default), entry text, titles,
  summaries, taglines, user names and blogroll names are now cleaned with
  jsoup's Cleaner instead of the old sanitizer. The same tags, links, images
  and image data are kept, but an attribute that isn't on the list is now
  removed, where it used to be kept as encoded text. `width` and `height`
  must be a number of pixels or a percentage, and a `style` keeps only the
  declarations that can't load anything or run script, such as `color`, or
  a `url()` to an http or https address. A `<` with no `>` after it, as in
  `x<y`, is kept as text.

### Build and packaging

- The Docker image starts Tomcat with `-XX:-UseBASE64Intrinsics`, which
  avoids a Base64 decoding flaw in JDKs older than the November 2026 updates
  on x86-64 processors with AVX-512 (CVE-2026-114938). Sites that run Roller
  on their own server should update their JDK, or set the same option until
  they can; the install guide says how. A `CATALINA_OPTS` passed to the
  container is added to this option.
- Apache XML-RPC (`xmlrpc-common`, `xmlrpc-server`) and `ws-commons-util`
  are no longer shipped. Apache XML-RPC is end of life, and 3.1.3 has an
  unfixed denial-of-service issue (CVE-2016-5004).
- Third-party libraries are updated to their latest patch and minor releases,
  among them Struts 7.5.1, Spring 7.1.0 and Spring Security 7.2.1. OGNL is
  pinned to 3.4.18, which includes the fix for CVE-2026-113730, and
  jackson-databind is 2.23.1, which fixes CVE-2026-142546. ROME, which
  Planet uses to parse other sites' feeds, is 2.1.2, which fixes two
  denial-of-service issues with malformed feeds.
- **The WAR no longer includes jcl-over-slf4j.** Roller logs through
  commons-logging 1.4, which sends everything straight to Log4j. A deployment
  that added its own commons-logging bridge should remove it.
- The source distribution now extracts to `apache-roller-<version>-source/`,
  matching its file name, instead of `roller-weblogger-<version>-source/`.
- ROME, the feed library Planet uses, is upgraded from 1.19.0 to 2.1.0.
- The admin UI now uses jQuery 4.1.0 and jQuery Validation 1.22.1.

## 6.1.7

### Improvements

- **Pasted entry images are kept when you publish**
  ([ROL-2184](https://issues.apache.org/jira/browse/ROL-2184)). PNG, JPEG and
  GIF images pasted or dragged into the rich text editor are saved as media
  files when the author can upload. Otherwise they are kept inline.
  - `weblog.inlineImages.preferInline=true` keeps images inline even when
    uploads are available.
  - `weblog.inlineImages.maxFieldBytes` (default 60000) limits a content or
    summary field that has inline images. On MySQL, change the entry columns to
    `MEDIUMTEXT` before you raise it.
  - Bundled themes allow `data:` images. Custom themes with their own Content
    Security Policy need `data:` in `img-src`.
  - Pasted images travel in the form POST as base64. Tomcat's `maxPostSize`
    defaults to 2 MB, so larger pastes are refused with a "form is too large"
    message; raise `maxPostSize` to accept them.

- **The one-time setup token is also printed to the console.** It still goes
  to Roller's log, and now also appears on standard output (for example
  `catalina.out`), so it is easy to find at first start.
    
### Behaviour changes worth reading before upgrading

- **Weblog update pings no longer use the XML-RPC client library.** Roller
  builds the `weblogUpdates.ping` request and reads the response itself, with a
  connection timeout, a read timeout and a 1 MB cap on the response, and reads
  only the `flerror` and `message` fields the protocol defines. Ping behaviour
  is otherwise unchanged.

- **AtomPub honours `webservices.enableAtomPub` on every request.** While the
  setting is off, every AtomPub URL answers 404, not only the service document.
- **AtomPub entry bodies default to a 1 MiB limit.** A larger entry is refused
  with 413. Set `webservices.atomPubMaxEntrySize` in Server Settings to change
  the limit in bytes (default 1048576). Media uploads use the existing file
  upload limits.
- **Templates can no longer reach the objects behind the template wrappers.**
  `$weblog.pojo`, `$entry.pojo` and `getPojo()` no longer resolve in weblog
  templates. A custom theme that uses them will print the reference text
  as-is, without an error. Use the wrapper's own properties instead, for
  example `$weblog.handle` or `$entry.title`.
- **Tag names can no longer contain `"`, `&`, `'`, `<`, `>` or `` ` ``.**
  These characters are removed when a tag is saved, and from existing tag
  names when they are shown.
- **Custom-theme files in the media library follow the media rules.** A weblog
  with a custom theme still serves its stylesheets and scripts from the media
  library as before. Other files there, such as HTML or SVG, are served like
  any other media file: as a download unless they are an image, audio, video,
  PDF or plain text. The media file editor sets a file's original path only
  when `mediafile.originalPathEdit.enabled=true`, as its form already shows.
  AtomPub media uploads no longer set one.
- **The entry editor applies the Limited role to each entry.** A Limited member
  can open, change and remove draft and pending entries only, as in AtomPub and
  XML-RPC. Other entries answer with the access denied page.
- **Planet is off by default.** `planet.aggregator.enabled` now defaults to
  `false`. While it is off, the Planet admin pages, `/planetrss` and the
  Planet background tasks (`RefreshRollerPlanetTask`, `SyncWebsitesTask`) do
  nothing. A site that uses Planet must set `planet.aggregator.enabled=true`
  in `roller-custom.properties` before upgrading.
- **Planet admin changes require POST.** Saving or deleting Planet groups and
  subscriptions is refused unless the request is a POST from the admin form.
- **XML parsing uses Apache Commons Secure XML.** Roller now bundles
  `commons-secure-xml` 1.0.0 and builds all of its XML parsers through it.
- **Startup fails if the XML-RPC parser cannot be configured.** Roller used to
  log an error and continue. It now stops at startup, so check the log if a
  custom XML parser is on the classpath.
- **Text with an unclosed tag loses the tag.** Where Roller strips HTML from
  plain-text fields (for example a weblog's description), a tag with attributes
  and no closing `>`, such as `text <img src=x`, is now dropped. Other text with
  a `<`, as in `a < b`, `x<y` or `C<C++ fans`, is kept, and no longer gets a
  space added before the `<`. The Your Weblogs page shows a weblog's
  description as text.
- **OPML import keeps only web links.** An imported bookmark is kept only when
  its link is an absolute `http` or `https` URL; others are skipped and named
  in the log. A feed URL that is not one is dropped. Blogroll links shown on
  weblog pages must be relative or use `http`, `https`, `ftp` or `mailto`;
  other links, and links with `&` before the path, are shown without a
  target. The blogroll shows bookmark names and descriptions as plain text,
  without HTML formatting.
- **The user picker matches user names only, except for global admins.** When
  a user who is not a global admin searches for users (for example to invite a
  member), only user names are matched. Global admins can still search by
  email address. For other users the picker lists enabled users only, at
  most 50 at a time. `%` and `_` in the search text match only themselves.
- **Previews need a role in the weblog.** Previewing a weblog's pages or
  theme resources now requires an enabled user with a role in that weblog
  (Limited, Author or Admin), or a global admin.
- **Disabled accounts cannot sign in with an OpenID URL.** An account that an
  administrator has disabled is now refused whenever its OpenID URL is used to
  sign in, on every sign-in form, as user name and password sign-in already
  does.
- **Search queries can name only the search fields.** A weblog search may
  name entry content, title or comment text (for example `title:roller`). A
  query that names another field is treated like a query that cannot be
  parsed. Author user names and comment author names and email addresses are
  no longer added to the search index. An index built by an earlier version
  is rebuilt in the background at the first startup after the upgrade.
- **Search shows only published entries.** Weblog search returns entries that
  are published at the time of the search, even if the search index still
  holds an entry that has since gone back to draft. Updating an entry through
  AtomPub so that it is no longer published also removes it from the index,
  and so does deleting an entry through AtomPub.
- **Actions that change data need a POST.** A request other than a POST
  that calls an action method which changes data, for example
  `pings!enable.rol`, is refused with `405 Method Not Allowed`. Roller's own
  ping, invitation and installer links are now small forms that POST with
  the page's form token, and return to the page afterwards. Saving a common
  ping target needs a POST. A bookmark or script that calls such a URL with
  a GET is refused.

### Bug fixes

- **Blogroll, category and ping target dialogs work again after a save.**
  Adding or renaming a blogroll, saving a bookmark, or saving a ping target
  then refreshing the page failed with an error page. So did retrying after a
  "name already in use" message. The page now picks up a new form token after
  each save.
- **"Switch to blogroll" lets you pick a blogroll.** The page no longer reloads
  as soon as you open the list.
- **Renaming a blogroll no longer reports a system error.** The rename was
  saved, but the page showed "System error - check logs".
- **The blogroll, bookmark, category and ping target dialogs show why a save
  was refused.** Before, only a duplicate name was reported. Any other error,
  and on the blogroll dialogs even a duplicate name, closed the dialog as if the
  save had worked, or ended on an error page.
- **AtomPub media collections work.** Listing a media collection by the URL in
  the service document (`/resources/default`) failed with a server error. So
  did uploading media with no `Slug` header and no title, uploading to
  `/resources` itself, or uploading with a very short `Slug`. Unknown media
  directories now answer 404.
- **The Planet feed has a title before Planet Config is first saved.** On a new
  site, `/planetrss` printed `$utils.escapeXML($siteName)` as its title and
  description, and logged a warning for each. Unsaved Planet settings now use
  their defaults.
- **Decimal settings can be saved on the configuration page.** The maximum
  upload file and directory sizes accepted only whole numbers in the browser,
  although they are measured in megabytes with decimals (default `2.00`).

## 6.1.6

Initial installation now requires a one-time, cryptographically secure setup token printed to the server log. 
Bootstrap access closes as soon as setup finishes — when the first administrator is created on a new site, 
or when the database upgrade completes on an existing one.

A maintenance release. Users of 6.1.5 and earlier are encouraged to upgrade.

### Behaviour changes worth reading before upgrading

Three features are retired in this release. Each was optional or long obsolete,
but if you rely on one, plan for it:

- **Incoming Trackback support is removed.** The Trackback endpoint no longer
  exists and is unmapped from `web.xml`. Sites that accepted Trackback pings
  will stop accepting them. `TrackbackLinkbackCommentValidator` is retained as
  an inert validator so an existing configuration that names it still starts.
- **Outbound Trackback is removed.** The entry editor no longer sends
  Trackbacks, and the associated action and screen are gone.
- **WSSE AtomPub authentication is retired.** `authentication.method` now
  accepts `basic` and `oauth`. An installation configured for `wsse` will fail
  closed on startup rather than silently falling back — change the setting
  before upgrading.

Two more changes are visible in normal use:

- **Media file content types are derived from file content** rather than the
  upload request, so a file whose declared type disagrees with its contents is
  now stored and served by what it actually is.
- **Enclosure metadata is stored as submitted.** Adding an enclosure no longer
  fetches the remote URL to discover its type and length; both are taken from
  the media file or the submitted values.

### Improvements

- Authoring resource lookups are scoped to the weblog the action is operating
  on.
- XML-RPC Blogger and MetaWeblog handlers check the caller's weblog permission
  per method, and answer a disabled endpoint before doing any authentication
  work.
- Vendor extension types are disabled on the XML-RPC servlet.
- OAuth authorization is bound to the current Roller session, and approval is
  one-shot.
- The CSRF filters keep the submitted salt and the salt issued for the response
  separate.
- Weblog template resources resolve within the active theme.
- Front-page selection moved into the administrator setup workflow, and
  front-page directory parameters are normalized before the bundled theme
  renders them.
- Authoring UI event handlers moved from inline JavaScript onto data
  attributes.
- Bookmark and configuration parsing share a single JDOM builder that treats a
  document strictly as data.
- Table detection during installation is scoped to the database the connection
  points at. Installing into an empty schema on a server that also hosts
  another Roller database previously found that database's tables, skipped
  table creation, and then failed at startup looking for tables it had never
  created. MySQL installations are the ones affected, because Connector/J 8
  changed `nullCatalogMeansCurrent` to default to false.

### Build and packaging

- `assembly-release/sign-release.sh` takes the version and optional release
  candidate suffix as arguments, requires the signing key to be named through
  `ROLLER_SIGNING_KEY`, refuses a key that is not RSA-4096 or stronger, and
  writes SHA-512 and SHA-256 in `shasum(1)` format.
- Four third-party jars are no longer shipped in the source distribution under
  `docs/examples/scripting/`. The examples' README files say where to obtain
  them.

## Earlier releases

Release notes for 6.1.5 and earlier are in the announcements archived at
<https://lists.apache.org/list.html?user@roller.apache.org>.
