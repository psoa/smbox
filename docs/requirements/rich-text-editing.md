# Rich text editing with language-aware spell checking

> Status: **confirmed by the user. Ready for smbox-architect.** No open user questions remain. Items still to decide belong to the architect (see Constraints and risks).

## Problem / goal

Post content is plain text today: only line breaks are kept, with no headings, emphasis, lists or links.
The user wants a richer writing environment for brainstorming. When the app checks spelling, it must use
the language the user chose in Smbox (English or Brazilian Portuguese), not the operating system's
language. A user who writes Portuguese on an English Windows (or the other way round) should not see every
word flagged.

User's words: "I as a user want a rich text edit environment. The environment should respect the language
that I chose to validate the text not the S.O. language."

## User stories

- As a user, I want to format my post content (headings, bold, italic, lists, links, code, quotes, tables, checklists, highlight), so that longer brainstorms are structured and easy to scan.
- As a user, I want to-do checklists in a post, so that I can track ideas I still need to act on.
- As a user, I want misspelled words in my title and content underlined while I write, with suggested corrections, so that I can fix typos quickly.
- As a user, I want to ignore a flagged word or add it to my personal dictionary, so that names and jargon stop being flagged.
- As a user, I want spell checking to follow the language I picked in Smbox (EN, or PT = Brazilian Portuguese), not my operating system's language, so that my text is checked in the language I actually write in.
- As a user, I want spell checking to change language when I switch the app's language, so that I don't configure it twice.
- As a user, I want to be warned before switching language discards unsaved changes to my title or content, so that I don't lose what I was writing.
- As a user, I want links in my posts to open in my normal web browser, so that the Smbox window always stays on my notes.
- As a user, I want my existing plain-text posts to keep looking exactly the same until I edit them, so that nothing changes behind my back.
- As a user, I want the post list preview and search to work on the words I wrote, not on formatting, so that previews read cleanly and searches find what I expect.
- As a user, I want everything to work offline on both Linux and Windows, so that the app stays private and portable.

## Acceptance criteria

### Editor and basic formatting

- Given the new-post or edit-post form, then the content field is a rich text editor with a toolbar offering: headings (2 levels), bold, italic, strikethrough, highlight, bulleted list, numbered list, checklist, table, link, inline code, code block, block quote and clear formatting.
- Given the editor, then common keyboard shortcuts work on both Linux and Windows: Ctrl+B (bold), Ctrl+I (italic), Ctrl+Z / Ctrl+Y or Ctrl+Shift+Z (undo/redo).
- Given toolbar buttons, tooltips, menus and warnings, then their labels come from message keys present in both `messages.properties` and `messages_pt.properties`.
- Given the user pastes text from another application, then only the formatting listed above is kept. Anything else (fonts, colours, images, scripts) is dropped and its text kept.
- Given the content is empty, when the user clicks "Publish"/"Update", then saving is blocked as today (content stays required). An editor containing only formatting, an empty table or empty checklist items counts as empty.
- The title (subject) stays plain text with no formatting, but it is spell checked (see below). Category descriptions stay plain text and are not spell checked.

### Tables

- Given the editor, when the user inserts a table, then a table is created (default 3 columns x 2 rows) whose first row is always the header row. Every table has exactly one header row; it cannot be turned off or removed (confirmed by the user, 2026-11-24: matches Markdown/GFM tables, which always have a header row). When the user deletes the header row, the next row becomes the header; deleting the last row deletes the table.
- Given a post with a table, when it is viewed, then the first row is shown visually distinct as the header (e.g. bold, shaded).
- Given a table, then the user can add and remove rows and columns, type text with inline formatting (bold, italic, highlight, inline code, links) into cells, and delete the whole table.
- Given a post with a table, when it is viewed, then the table is shown with visible cell borders. If it is wider than the content area, it scrolls horizontally instead of breaking the page layout.
- **List preview:** cell texts appear in reading order (row by row, left to right), separated by spaces, with no borders, pipes or other table symbols. They count towards the 200 visible characters like any other text.
- **Search:** text in any cell is found. Table structure (e.g. "table", "td", "|") never causes a match. A search term spanning two cells is not required to match.

### Checklists (to-do checkboxes)

- Given the editor, when the user inserts a checklist, then each item has a checkbox and text. Pressing Enter at the end of an item adds a new unchecked item. Pressing Enter on an empty item ends the checklist.
- Given the editor, when the user clicks an item's checkbox, then it toggles between checked and unchecked, and the state is saved with the post on "Publish"/"Update".
- Given a post with a checklist, when it is viewed, then each item shows its checkbox in the saved state. Checked items are visually distinct (e.g. struck through or dimmed). On the post page the checkboxes are read-only. They are changed by editing the post.
- **List preview:** only the item texts appear, separated by spaces. No checkbox symbols or "[x]" markers are shown, whether items are checked or not.
- **Search:** item text is found whether the item is checked or not. Words such as "checked", "true", "[x]" match only if they are in the visible text.

### Highlight

- Given selected text in the editor, when the user applies highlight, then the text gets a single highlight colour (one colour only, no colour picker). Applying it again removes it.
- Given a post with highlighted text, when it is viewed, then the highlight is shown in that colour with readable text contrast.
- **List preview:** highlighted text appears as normal text, with no colour or markers.
- **Search:** highlighted words are found like any other text, including words only partly highlighted.

### Links

- Given selected text in the editor, when the user adds a link, then they enter an http(s) or mailto address in an in-page field (not a browser `prompt()` dialog). Other schemes (e.g. `javascript:`, `file:`) are refused with a localised message.
- Given a link in the post view, when the user clicks it, then it opens in the **system's default web browser** (or default mail program for `mailto:`). The Smbox window stays on the same page.
- Given a link in the editor, when the user clicks it, Ctrl+clicks it or uses the link's own "open" action, then it opens in the system's default browser (or default mail program for `mailto:`). The Smbox window stays on the form and unsaved changes are kept. (User decision, 2026-12-21: a plain click opens the link. Before, this file said it only places the cursor.)
- Given any link anywhere in a post, then it never navigates the Smbox window itself, on Linux or Windows.
- Given the system has no default browser, or opening fails, then the Smbox window stays where it is and nothing else happens (no crash).

### Displaying a post

- Given a post saved with formatting, when the user opens it, then the formatting is shown in the existing reading style (serif content font).
- Given a post written before this feature and not edited since, then it looks **exactly** as it does today: same text, line breaks and spacing, and nothing is interpreted as formatting. Text that looks like markup (e.g. `<b>` or `**`) is shown literally.

### List preview (all content)

- Given a formatted post in the post list, then the preview shows the first 200 characters of its **visible text** (no tags, no markup symbols), followed by "..." if longer, as for plain text today.
- Given the cut falls inside formatted content (table, checklist, highlight, list, code), then the preview is still valid, readable text with no half tags and no broken layout.
- Paragraph, list item, checklist item and table cell boundaries become spaces or line breaks, so words are not run together.
- Given an old plain-text post, then its preview is exactly as today.

### Search (all content)

- Given a post containing **bold** "idea", when the user searches "idea", then the post is found.
- Given a search for a word that only appears in markup (e.g. "strong", "href", "li", "mark", "table"), then posts do not match because of their formatting.
- Given text with special characters (e.g. "R&D", "<", accented letters), when the user searches for them as typed, then posts containing that visible text are found.
- Search on title and date, and the category filter, are unchanged (see [search-and-filtering.md](search-and-filtering.md)). Old plain-text posts are searched exactly as today.

### Existing posts: lazy conversion

- There is no bulk conversion. Starting the new version does not change the content of any existing post.
- Given an existing plain-text post that has not been edited since the upgrade, then it displays, previews and searches exactly as today.
- The stored data must make clear whether each post's content is old plain text or new formatted content. Every post saved before the upgrade counts as plain text, and plain text is never interpreted as formatting.
- Given an old plain-text post, when the user opens it for editing, then the editor shows the same text with the same line breaks (each line or paragraph as it was) and no formatting.
- Given the user then clicks "Update", then the post is stored in the new formatted format, its visible text and line breaks are kept, and from then on it is treated as a formatted post. Exact spacing is not guaranteed: runs of spaces inside a line may collapse into one (confirmed acceptable by the user, 2026-11-24). Indentation and runs of blank lines are kept where the editor can represent them.
- Given the user opens an old post for editing and clicks "Cancel" or "Preview", or leaves the page, then the post stays plain text, unchanged.
- Any manual change to the database for this feature follows the backup rule: timestamped copy of `~/smbox/data/smbox.db` first, validate, restore if validation fails, and never delete data (see [data-and-persistence.md](data-and-persistence.md)).
- Given a newer app version opens a database from an older version, then it works without manual steps by the user.

### Safe rendering

- Given content is saved (from the form or the REST API), then only the allowed formatting above is stored or rendered: scripts, event handlers (`onclick`...), non-http(s)/mailto links, iframes, embedded objects, images, inline styles (other than what the allowed formatting needs) and forms are removed. Checklist checkboxes are display-only and cannot submit anything.
- Given content containing raw HTML (typed by the user or sent through the REST API), then it is stored exactly as written and displayed as literal text, never interpreted as markup or formatting. This counts as meeting "only the allowed formatting is stored": nothing disallowed is ever rendered (confirmed by the user, 2026-11-24).
- Given content already in the database contains disallowed markup (e.g. inserted through the REST API), when it is displayed, then it is sanitised on output as well and no script runs.
- Given a post title or category name containing markup, then it is still shown as plain text, as today.

### Spell checking: what and which language

- Spell checking covers the **post title** and all text in the **content editor**, including table cells, checklist items and highlighted text. Text in inline code and code blocks is not checked.
- Given the app language is English, when the user types in the title or content, then misspelled words are **underlined** using an **English** dictionary, whatever the operating system's language.
- Given the app language is Portuguese, then title and content are checked with a **Brazilian Portuguese (pt-BR)** dictionary, whatever the operating system's language. European Portuguese (pt-PT) is not supported, and words that differ only in pt-PT may be flagged.
- The operating system's language is never used to choose the dictionary, not even as a fallback.
- Given the user has switched language (see "Switching language while editing"), when the editor is shown, then title and content are checked with the newly chosen language's dictionary. No word is checked against the previous language.
- Given the user closes and reopens Smbox, then spell checking uses the last language they chose. This depends on the language choice surviving restarts, which today it probably does not (see [internationalization.md](internationalization.md)).
- Given a word is correctly spelled in the chosen language, including accented pt-BR words (e.g. "ação", "você", "pensamento"), then it is not underlined.
- Given the computer is offline, then spell checking works fully. Dictionaries ship with the app.
- Given Linux or Windows, then the same words are flagged for the same text and language.
- Given a long post (e.g. 10,000 words), then typing stays responsive (no noticeable lag per keystroke).

### Spell checking: corrections, ignore, personal dictionary

These apply equally to the title and the content.

- Given an underlined word, when the user opens its menu (right-click, or the keyboard menu key), then up to 5 suggested corrections from the current language's dictionary are listed, plus "Ignore" and "Add to my dictionary" (labels localised).
- Given the user picks a suggestion, then the word is replaced in place (keeping its formatting in the content) and is no longer underlined.
- Given the dictionary has no suggestion, then the menu shows "No suggestions" (localised) together with "Ignore" and "Add to my dictionary".
- Given the user picks "Ignore", then that word is no longer underlined anywhere in the title or content during the current editing session. Nothing is stored: after reopening the editor, the word is flagged again.
- Given the user picks "Add to my dictionary", then the word is added to the user's **personal word list for the current app language**. It is no longer underlined in any title or content while that language is active, now and in future sessions.
- The personal word list is **kept per language**: a word added while in English is not accepted when checking in Portuguese, and the other way round.
- The personal word lists are new user data, stored under `~/smbox/` (through the app's single source of file locations, alongside the database and window preferences). They survive app restarts and app upgrades, are never deleted or reset by the app, and are not stored in the program's install folder.
- Given a personal word-list file is missing or unreadable, then spell checking still works with the bundled dictionary, and the app does not crash or overwrite an unreadable file.
- Adding a word that is already in the list does not create a duplicate. Words are matched by exact spelling, and capitalised forms of a lower-case entry are accepted (e.g. "smbox" accepts "Smbox").

### Switching language while editing

- Given the new-post or edit-post form has **unsaved changes**, when the user picks a different language (EN/PT switcher), then an in-page warning (localised, in the current language) explains that unsaved changes will be lost and offers "Stay" and "Switch anyway".
- Given the warning, when the user picks "Stay", then nothing changes: same page, same language, edits intact.
- Given the warning, when the user picks "Switch anyway", then the language switches as it does today and the unsaved changes are discarded.
- Given there are no unsaved changes (form just opened, or changes undone), when the user picks a different language, then it switches straight away with no warning.
- Given the user clicks the language that is already active while editing, then the page stays as it is: no navigation, no warning, nothing lost.
- The warning is an in-page dialog. It must not use the browser's native `confirm()`/`alert()` dialogs.
- Changes to the title, content, date or categories trigger the warning. *(Until feature [email-layout](../features/email-layout/spec.md) only the title and content did.)*
- Other links in the app and the search ask with their own dialog, "Discard unsaved changes?" (see [posts.md](posts.md)).

### Platform and packaging

- The editor, sanitiser and dictionaries (English and pt-BR) are bundled in the app (no CDN, no download at runtime) and included in both the `.deb` and `.msi` installers.
- Everything above works the same on Linux and Windows.
- Any bundled dictionary or editor library must have a licence compatible with distributing Smbox.

## Out of scope

- **Grammar and style checking.** Spelling only. The user did not choose grammar checking.
- **European Portuguese (pt-PT)** dictionary or wording.
- Formatting in the title. Spell checking in category names or descriptions.
- Images, attachments, colours other than the single highlight colour, fonts and font sizes.
- Merged table cells, cell colours, table sorting or formulas.
- Ticking checklist items directly from the post page (without editing).
- Keeping an unsaved draft across a language switch (the user is warned instead).
- Warning when the window is closed with unsaved changes. Cancel never asks either.
- Per-post or per-paragraph language. A post written in both languages is checked in the app language only.
- Languages other than English and Portuguese.
- Bulk conversion of existing posts.
- A screen to view or remove words from the personal word lists.
- Collaborative editing, version history, autosave or drafts.
- Exporting posts (HTML/Markdown/PDF).

## Constraints and risks (for smbox-architect)

Recorded for the architect. The analyst makes no design decision here.

- **No usable built-in spell checker.** The UI runs in a JavaFX WebView, which as far as we know has no built-in spell checker that follows the app locale instead of the OS. The HTML `spellcheck` attribute cannot be relied on. Checking needs **bundled English and pt-BR dictionaries**, for example Hunspell dictionaries used from JavaScript (nspell-like) or checking on the server side (Hunspell bindings or a spelling-only LanguageTool setup in the JVM). The options trade off bundle size, startup time, typing responsiveness and licences. The same mechanism must serve both a plain input (title) and the rich editor (content).
- **Native JS dialogs are not usable.** `confirm()`/`alert()`/`prompt()` appear not to be wired up in the WebView: there is no handler registered in `SmboxApplication`, and the existing Delete confirmation is suspected broken for that reason. The language-switch warning and the link-entry field must be in-page UI. This also hints at a fix for the existing Delete issue.
- **External links must leave the WebView.** Clicking a link must open the system's default browser (or mail program) on Linux and Windows, and the WebView must never navigate to an external page. This needs some way to intercept navigation or link clicks in the WebView and hand the URL to the operating system. Only http(s) and mailto are allowed.
- **Suggestions menu in the WebView.** The WebView has its own default context menu. Right-click suggestions need a custom in-page menu or replacing the default one.
- **Unsaved-changes detection** for the title and the rich content must work so the language switcher can warn before navigating away. Today the switcher is a plain link to `/posts?lang=xx`.
- **Offline only.** The editor library, its CSS/icons and the dictionaries must be self-hosted. The Tailwind build only generates classes found in templates, which matters for editor, table, checklist and highlight styling.
- **Storage format and legacy marker.** Content is one text column today. The format (e.g. sanitised HTML or Markdown) is the architect's call, but a per-post "plain vs formatted" distinction is a firm requirement. Schema changes are add-only by automatic update, and there are no migrations.
- **Personal word lists** are new files under `~/smbox`, one per language. They must go through `SmboxPaths`, and tests must use a temporary home folder.
- **Search and preview read raw content in memory today.** Both must work on extracted visible text, which makes the existing in-memory search slower.
- **Locale persistence.** The language cookie probably resets on restart. This feature depends on fixing that.
- **Dictionary size and licences.** en_US and pt-BR Hunspell dictionaries (pt-BR e.g. VERO, LGPL/MPL) are a few MB each.
- **REST API.** Decide what `/api` returns and accepts for formatted content, and how API-created posts are marked plain or formatted.
- Targets to set: typing responsiveness on long posts, and an acceptable increase in installer size.

## Open questions

No open questions for the user. Possible future follow-ups, deliberately out of scope for now:

- Ticking checklist items straight from the post page.
- Viewing or removing words from the personal word lists.
- ~~Warning about unsaved changes on other ways of leaving the form, or about date/category-only changes.~~ Done in feature [email-layout](../features/email-layout/spec.md), except for closing the window.
