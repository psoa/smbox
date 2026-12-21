# Design: rich text editor (content stored as Markdown)

- **Status:** approved plan, not yet implemented. Written by smbox-architect on 2026-11-24.
- **Requirement:** [`docs/requirements/rich-text-editing.md`](../requirements/rich-text-editing.md). Every acceptance criterion there must be covered.
- **User decisions (2026-11-24):**
  - Content is stored as **Markdown**, not HTML.
  - **Every table has a header row.** There is no header-less table and no "toggle header row" control.
  - After an old post is edited, **runs of spaces may collapse**. That is acceptable.
  - **Raw HTML in content** is stored as written and **displayed as literal text**, never as markup.

## 1. Summary of choices

| Area | Choice |
|---|---|
| Language persistence (prerequisite) | Server-side `FileLocaleResolver` backed by `~/smbox/settings.properties` (through `SmboxPaths`). The WebView cookie store is in memory only, so a cookie can't do this. |
| Markdown flavour | CommonMark + GFM tables, `~~strikethrough~~` and `- [ ]`/`- [x]` task items, plus `==highlight==`. Raw HTML is escaped. Images are never rendered (alt text only). |
| Format marker | New nullable column `post_content_format`. NULL or `PLAIN` = legacy plain text; `MARKDOWN` = formatted. Added by `ddl-auto=update`, so no manual SQL. |
| Server rendering | **commonmark-java** (BSD-2) with gfm-tables, gfm-strikethrough (`requireTwoTildes`) and task-list-items, plus a custom `==` delimiter processor. `escapeHtml(true)` and `sanitizeUrls(true)`, then the **OWASP Java HTML Sanitizer** 20240325.1 (Apache-2.0) on every render. |
| Visible text | An AST visitor (`VisibleTextExtractor`) feeds the preview and search. It never works from the HTML. |
| Editor | **TipTap v3** + `@tiptap/markdown` (MIT), bundled with esbuild into a self-hosted `static/js/editor.bundle.js` (estimated 350–450 KB min). The toolbar is Thymeleaf with `#{...}` keys. |
| Spell check | Server side, pure Java: **Lucene Hunspell** (`lucene-analysis-common`, Apache-2.0) with bundled en_US (SCOWL) and pt_BR (VERO, LGPLv3/MPL). The client draws underlines as ProseMirror decorations. |
| Personal dictionaries | `~/smbox/dictionaries/personal-<lang>.txt`, append-only, never rewritten. |
| Links | Page JS → `POST /desktop/open-link` → `HostServices.showDocument`. A WebView navigation guard and a pop-up blocker are the safety net. |
| Dialogs | In-page `role="dialog"` fragment. Never `alert`/`confirm`/`prompt`. |

### Rejected options (short)
- **Locale:** a persistent cookie store would need a custom `CookieHandler` (fragile). `java.util.prefs` would store data outside `~/smbox` (in the registry on Windows).
- **Markdown library:** flexmark is heavier, and it has no `==` support either.
- **Editor:**
  - Milkdown: the strong second choice and the fallback if the spike fails, but heavier, and highlight is harder.
  - Toast UI: effectively unmaintained.
  - EasyMDE: not WYSIWYG, fails the table and checklist criteria, and loads dictionaries from a CDN.
- **Spell check:**
  - nspell in the page: pt_BR load time and memory are problems.
  - Hunspell compiled to WebAssembly: unclear support in the WebView.
  - LanguageTool: far too large for spelling only.
  - JNA native Hunspell: complicates packaging.
- **Links:** a `JSObject` bridge would be weak-referenced (it can be garbage-collected) and harder to test. A navigation guard alone is unreliable for `mailto:` and `_blank`.

## 2. Design details

### 2.1 Schema and data
- Add an enum `ContentFormat { PLAIN, MARKDOWN }`, mapped as `@Column(name = "post_content_format", length = 16) @Convert(converter = ContentFormatConverter.class)`.
  - **Not** `@Enumerated(STRING)`: Hibernate may emit a CHECK constraint, and SQLite cannot alter one later.
  - Nullable, with no Java default.
- `ContentFormatConverter`: null ↔ null. An unknown string maps to `PLAIN`, with a WARN log.
- `Post.isMarkdown()` is `@JsonIgnore`.
- Old rows get NULL, which means PLAIN. They are never parsed, and there is no bulk conversion.
- **Lazy conversion:**
  - `GET /edit/{id}` on a PLAIN post sends `PlainTextToMarkdown.convert(content)` to the editor.
  - `POST /add` and `POST /edit` always set `MARKDOWN` on the server.
  - Cancel and Preview never write.
- **`PlainTextToMarkdown`:**
  1. Normalise CRLF to LF and strip trailing whitespace on each line.
  2. Backslash-escape all ASCII punctuation that Markdown could interpret.
  3. Turn leading spaces and tabs into the literal **U+00A0** character (a tab = 4). **Never** use the `&nbsp;` entity: the spike showed that `marked` doesn't decode it, so it displays literally and corrupts further on every save.
  4. Join consecutive lines with hard breaks (`\` + LF), and separate paragraphs with a blank line.
  5. Emit each extra blank line as an empty paragraph, using TipTap's encoding (see §2.7). Spacing that is lost is acceptable to the user.
- **DB upgrade procedure (per the CLAUDE.md rule):**
  1. Before the first launch of this version, copy `~/smbox/data/smbox.db` to `smbox.db.bak-YYYYMMDD-HHMMSS`.
  2. After launch, validate read-only: `SELECT COUNT(*) FROM post` (same as before), `PRAGMA table_info(post)` (the column is present), and `SELECT COUNT(*) FROM post WHERE post_content_format IS NOT NULL` (0).
  3. If validation fails, restore the backup. Keep the backup either way.

### 2.2 Rendering pipeline (`br.com.psoa.smbox.content`)
- **Parser:** Tables, Strikethrough (two tildes), TaskListItems and `HighlightExtension` (`==`, exactly length 2 → `Highlight` node). No bare-URL autolinks.
- **Renderer:** `escapeHtml(true)` and `sanitizeUrls(true)`, plus:
  - Highlight → `<mark>`.
  - Image → escaped alt text only.
  - Task marker → `<span class="task-box" role="checkbox" aria-checked aria-disabled="true">`, with no `<input>`.
  - An `AttributeProvider` adds the `task-item`/`task-done`/`task-list` classes and `rel="noopener noreferrer"` on links.
  - Tables always render the first row as `<thead>`, since every table has a header row.
- **OWASP policy:**
  - Elements: `p br hr h2–h6 strong em del s mark code pre blockquote ul ol li table thead tbody tr th td a span`. Map `h1 → h2`.
  - `a[href]` only matching `^(?i)(https?:|mailto:)`. **Relative URLs are refused** (for example, `[x](/delete/5)`).
  - Constrained attributes: `th/td[align]` (left, center, right), numeric `ol[start]`, `class` from an allowlist, `span[role|aria-*]`, and `code[class=language-*]`.
  - Everything else is dropped.
- **`show.html`:** a MARKDOWN post uses `th:utext="${renderedHtml}"` in `.md-content`. A PLAIN post keeps the current `th:text` block exactly.
- **`VisibleTextExtractor`:**
  - Keeps text, inline code, code-block text, escaped raw-HTML literals, link text (not the URL) and image alt text.
  - Highlight adds no separator, so partly highlighted words still match.
  - Block ends add `\n`, table cells add a space, a soft break adds a space, and a hard break adds `\n`. Task markers add nothing.
  - Normalises to NFC.
- **Preview:**
  - PLAIN: exactly today's logic.
  - MARKDOWN: collapse whitespace, cut at 200 code points (surrogate-safe), add `...`, and render with `th:text`.
- **Search:**
  - PLAIN: unchanged.
  - MARKDOWN: case-insensitive `contains` on the visible text.
- **Performance:** no cache at first. A benchmark test uses 2,000 posts × 2,000 words. If listing or search takes over about 150 ms, add an LRU in `PostTextService` keyed by `(id, content.hashCode(), length)`.

### 2.3 REST API (`/api`)
- It accepts and returns raw `content` plus `contentFormat` (`PLAIN`, `MARKDOWN` or null). An invalid value returns 400.
- An omitted format means PLAIN. Note in the docs that a `PUT` without it turns a post back to PLAIN, so use `PATCH`.
- The API never returns rendered HTML. Rendering always escapes and sanitises, so API content is never trusted.
- Prerequisite fixes:
  - `@GetMapping("/{id:\\d+}")`, so `/{id}` no longer shadows `/api`.
  - `PostRepository extends JpaRepository<Post, Long>`.

### 2.4 Editor (TipTap)
- **Extensions:**
  - StarterKit with headings 2 and 3, bold, italic, strike, code, codeBlock, blockquote, lists, hardBreak and undo/redo. No image.
  - Highlight, with the `==` tokenizer and serializer.
  - Link: `openOnClick:false` (TipTap itself does not open links; see the decision in §2.6); only http(s) and mailto are allowed.
  - TaskList/TaskItem, nested.
  - TableKit, with paragraph-only cells. **The header row is always on**, and there is no header toggle.
  - Placeholder.
  - Markdown, with `gfm:true`.
- **Paste:** schema-filtered, with `transformPastedHTML` stripping `img`, `script` and `style`.
- **Toolbar:** fragment `templates/fragments/editor.html`, with `data-cmd` buttons, `th:title="#{editor.toolbar.*}"` and FontAwesome icons. Table controls appear when the cursor is in a table: add or remove row, add or remove column, delete table.
- **CSS:** `.ProseMirror`, TipTap classes and `.md-content` live as plain CSS in `src/main/tailwind/input.css`, shared by the editor and the read view.
  - Tables: borders, and `display:block; overflow-x:auto` for sideways scrolling.
  - Header row: bold and shaded.
  - `mark`: yellow-200.
  - `.task-done`: line-through, gray-500.
- **Link popover:** in-page, with Apply, Remove and Open. It shows a localised error for other URL schemes. Ctrl+click or Open triggers the open-link endpoint; a plain click goes through the navigation guard (§2.6).
- **Form integration:**
  - Hidden `content` textarea and `subject` input, filled on submit.
  - The client treats `doc.textContent.trim()===''` as empty. The server does the same check with `VisibleTextExtractor.isBlank`.
  - The error path re-adds `allCategories` (fixes an existing bug).
  - `@InitBinder` disallows `contentFormat`.
- **JS strings:** come from `data-*` attributes or `<template>` elements rendered with `#{...}`. Nothing is hard-coded.
- **`layout.html`:** `th:lang="${#locale.language}"`.

### 2.5 Spell checking
- **Server (`br.com.psoa.smbox.spell`):**
  - `SpellLanguage`: `EN` (en → en_US) and `PT_BR` (pt → pt_BR). Any other language is rejected, and the OS language is never used as a fallback.
  - `HunspellDictionaries`: loads dictionaries lazily from classpath `/dictionaries/<code>/` with `ByteBuffersDirectory`, so no temp files are written. Warms up the current locale on `ApplicationReadyEvent`.
  - Suggestions: `TimeoutPolicy.RETURN_PARTIAL_RESULT`, a budget of about 300 ms, and at most 5. Synchronise per language unless thread safety is confirmed.
  - `PersonalDictionary`:
    - UTF-8, one word per line, `#` comments allowed.
    - Append-only writes; never truncated.
    - An unreadable file is marked broken and is never written to; additions then last for the session only and return `saved:false`.
    - A lower-case entry also accepts the capitalised form.
  - `SpellCheckService.isCorrect`: personal dictionary first, then Hunspell on the NFC form. Hyphenated words are checked whole, then by part.
  - **Endpoints** (JSON, all require the `X-Smbox: 1` header):
    - `POST /spellcheck/check` with `{lang, words[≤5000, each ≤100 chars]}` returns `{ready, misspelled[]}`.
    - `GET /spellcheck/suggest?lang=&word=` returns `{suggestions[≤5]}`.
    - `POST /spellcheck/words` with `{lang, word}` returns `{saved}`.
- **Client (`spellcheck.js`):**
  - A ProseMirror plugin skips `codeBlock` nodes and the `code` mark.
  - Tokeniser: `/[\p{L}\p{M}]+(?:['’-][\p{L}\p{M}]+)*/gu`. Tokens with digits, URLs and emails are skipped.
  - A word cache and a session ignore-set are shared by both editors.
  - Only changed ranges are re-scanned, after a debounce of about 250 ms.
  - Errors get `Decoration.inline(..., {class:'spell-error'})`, a red wavy underline.
- **Title:** a second, single-paragraph, text-only TipTap instance bound to the hidden `subject` input. Enter is blocked and paste is plain text only.
- **Menu:**
  - `contextmenu` on a `.spell-error` opens an in-page menu: up to 5 suggestions or "No suggestions", Ignore, and Add to my dictionary. The Menu key and Shift+F10 open it at the caret.
  - Elsewhere, the native menu stays.
  - Replacing a word uses `tr.insertText`, which keeps its marks.

### 2.6 WebView integration
- **`ExternalLinkOpener`:**
  - Interface, with `HostServicesLinkOpener` as the implementation, published from `start()`.
  - Allowed: http(s) with a host, and mailto. Never `file:`, `javascript:` or relative URLs.
- **`DesktopController`:** `POST /desktop/open-link` with `{url}`; the `X-Smbox` header is required. Always returns 204, and failures are only logged.
- **`static/js/smbox-shell.js`** (from `layout.html`): delegated clicks on external links are cancelled and posted to the endpoint. Inside `.ProseMirror` it handles only Ctrl/Meta-click.
- **Guards in `start()`:**
  - On `SCHEDULED`, if the location is not `http://127.0.0.1:<port>/`, cancel the load and open the URL externally if it is allowed.
  - `setCreatePopupHandler(f -> null)`.
- **Decision (user, 2026-12-21): a plain click on a link in the editor opens the system browser.** The design first said that it only places the cursor, but the app opened it, and the user wants to keep that.
  - How it works: `smbox-shell.js` returns early without `preventDefault()`, so the WebView starts to follow the link. The guard cancels the load and opens the URL.
  - Side effect: the WebView may send one request to the site before the load is cancelled, so the site can be asked twice. Ctrl+click, "Open" and links in the post view do not do this.
- **Context menu:** keep the native one. If the spike shows `preventDefault()` doesn't suppress it, use `setContextMenuEnabled(false)` and add Cut and Copy to the in-page menu. Paste then works by keyboard only, which must be documented.
- **Language-switch guard (`lang-guard.js`):**
  - Switcher links carry `data-lang-switch`. The add and edit pages register `window.smboxDirty`.
  - Clicking the language already active does nothing.
  - Dirty: show the in-page dialog (Stay / Switch anyway).
  - Not dirty: navigate as today.
  - Dirty is computed on click only: title or Markdown differs from the baselines taken after the editors initialise.
- **Optional follow-up:** use the same dialog for Delete. That fixes the `confirm()` that does nothing in the WebView.

### 2.7 Spike findings (2026-11-24): required alignment work
The spike (branch `spike/tiptap-webview`) gave TipTap 3.35.0 a **GO** in the JavaFX 25.0.4 WebView (WebKit 623.1, Linux). The user accepted the Linux validation; Windows IME and paste checks are deferred. Measured bundle: 500 KB min / about 158 KB gzipped.

Items it found, all mandatory:
1. **Text escaping in the editor serializer (blocker, step 9).** `@tiptap/markdown` escapes only `` \ ` * _ [ ] ~ ``. Override the text escaping (extend `escapeMarkdownSyntax`/`encodeTextForMarkdown`, or give text nodes a custom `renderMarkdown`) so it also escapes:
   - `==` runs;
   - `#`, `>`, `-`, `+`, `*`, and `N.` / `N)` at the start of a paragraph or after a hard break;
   - `|` where needed.

   Fixture tests: literal text survives save → load → save unchanged.
2. **PlainTextToMarkdown uses U+00A0,** never `&nbsp;` (step 4). See §2.1.
3. **Blank lines (steps 4 and 5).** TipTap writes N empty paragraphs as extra blank lines for the first and an `&nbsp;` paragraph for each further one. `MarkdownService` and `VisibleTextExtractor` must render this as the same number of empty paragraphs, so the read view and the editor agree. Test it with fixtures captured from the editor.
4. **Raw HTML in Markdown (step 9).** The editor must not parse raw HTML from Markdown into marks; it currently turns `<b>x</b>` into `**x**`. Configure marked or the markdown extension so HTML tokens load as literal text, matching the server.
5. **Unsafe link schemes (step 9).** On load, drop the link mark when the href is not http(s) or mailto. Today `getMarkdown` writes `javascript:` back out.
6. **No hard break in table cells (step 9).** Block Shift+Enter inside cells; otherwise it is saved as `<br>`, which the server shows literally.
7. **Deleting the header row (step 9).** Add a custom command: when the header row is deleted, the next row becomes the header; deleting the last row deletes the table.
8. **CSS (steps 5 and 9).**
   - Task items: target `ul[data-type=taskList] > li`. The NodeView `<li>` has no `data-type`.
   - Editor CSS lives in `input.css` or a static file. Never put a `<style>` block or bare utility words in template text, or Tailwind picks them up as classes.
9. **Controller tests (step 2).** `SmboxApplication.onReady` casts to `WebServerApplicationContext`, so a MockMvc slice or mock-environment context fails. Either guard the cast (an `instanceof` check, skipping when not a real server) or keep `@SpringBootTest(webEnvironment = RANDOM_PORT)`. Guarding it is preferred.

## 3. Implementation steps (one per developer task)

0. **Spike (throwaway branch, no merge).**
   - Build a minimal TipTap bundle in the real WebView.
   - Check: dead keys and IME for ç, ã and ê on Linux and Windows; the shortcuts; pasting from LibreOffice, Word and a browser; table editing; whether `contextmenu` `preventDefault` suppresses the native menu, and whether the Menu key and Shift+F10 work; `fetch` to localhost; the `&nbsp;` and hard-break round trip; bundle size.
   - **Go/no-go for TipTap.** Fall back to Milkdown if IME or paste is broken.
1. **Persist the language choice.**
   - `SmboxPaths.settingsFile()`.
   - `AppSettings`: atomic write, never throws.
   - `FileLocaleResolver`: en and pt only, defaults to English.
   - `WebMvcConfig`: swap the resolver and call `setIgnoreInvalidLocale(true)`.
   - `layout.html`: `th:lang`.
   - Tests: `AppSettingsTest`, `FileLocaleResolverTest`, `LocalePersistenceIT`.
2. **Route and debt hygiene.**
   - `@GetMapping("/{id:\\d+}")`.
   - `JpaRepository<Post, Long>`; remove the redundant overloads.
   - MockMvc tests: `/api` returns HAL; `/5` shows a post.
3. **Content-format column.**
   - `ContentFormat`, the converter, `Post.contentFormat` and `isMarkdown()`.
   - Tests: `ContentFormatConverterTest`, and `LegacyDatabaseUpgradeIT` (an old-schema DB in a `@TempDir` gets the column added with its rows untouched; check the generated DDL has no CHECK constraint).
4. **Markdown core (pure Java).**
   - Dependencies: commonmark and its 3 extensions, plus the OWASP sanitizer.
   - Classes: `HighlightExtension`, `MarkdownService`, `SafeHtmlPolicy`, `VisibleTextExtractor`, `PlainTextToMarkdown`, `PostTextService`.
   - Table-driven tests: rendering, the `==` edge cases, the XSS corpus (including relative `/delete/1` and images), `h1 → h2`, the preview cut, search matches and non-matches, and the converter round trip.
   - Benchmark test (tagged).
5. **Read side.**
   - List and show use `PostTextService` and `renderedHtml`.
   - `.md-content` CSS, then rebuild `app.css`.
   - MockMvc: legacy-post output is byte-identical to a snapshot taken before the change; Markdown-post output is sanitised.
6. **Write side (textarea still).**
   - Set MARKDOWN on save, `@InitBinder`, the blank check, the `allCategories` fix, `editorMarkdown`.
   - i18n validation keys.
   - Tests: conversion, the format flip, GET without POST leaves PLAIN, a posted `contentFormat` is ignored, REST defaults and escaping.
7. **Desktop link handling.**
   - The opener, `DesktopController`, `smbox-shell.js`, the guards in `start()`.
   - Tests: allow-list unit tests; MockMvc with a mock opener (403 without the header).
   - Manual: Linux and Windows, including with no browser configured.
8. **Frontend build.**
   - `src/main/frontend/` with pinned npm deps and esbuild.
   - The node-gradle plugin, with a pinned downloaded Node.
   - `buildEditorJs` runs before `processResources` and writes the committed `static/js/editor.bundle.js`.
   - Add `THIRD-PARTY-NOTICES.txt`.
9. **Rich editor UI.**
   - The editor fragment, the add and edit templates, and the CSS.
   - i18n keys `editor.toolbar.*`, `editor.table.{addRow,removeRow,addCol,removeCol,delete}`, `editor.link.*` and `editor.content.placeholder`, in **both** files.
   - `MessagesParityTest`, plus a manual checklist.
10. **Language-switch guard.**
    - The dialog fragment, `lang-guard.js`, `data-lang-switch`, and the `lang.switch.*` keys.
    - Manual matrix.
    - Optional: the Delete dialog.
11. **Spell-check backend.**
    - Dictionaries under `src/main/resources/dictionaries/` with their licences, and the `lucene-analysis-common` 10.x dependency.
    - `SmboxPaths.personalDictionaryFile`/`dictionariesDir`, and the `spell` package.
    - Tests:
      - Hunspell en and pt_BR, including that each language flags the other's words.
      - Suggestions: at most 5, within the time budget.
      - `PersonalDictionaryTest`: persistence, no duplicates, per-language isolation, a broken file is never modified, append-only.
      - Endpoint validation.
12. **Spell-check frontend.**
    - `spellcheck.js`, the title mini-editor, the context-menu fragment, the `spell.*` keys and the `.spell-error` CSS.
    - Manual checks:
      - Typing in a 10,000-word post has no noticeable lag.
      - Code is never underlined.
      - "Add to my dictionary" survives a restart.
      - Switching language changes the dictionary.
13. **Packaging and docs.**
    - Build `jpackageLinux` and `jpackageWindows`, and test both offline. The installer grows by about 10 MB.
    - Update `CLAUDE.md`, `AGENTS.md`, `docs/requirements/desktop-shell.md` (data locations) and `rest-api.md` (`contentFormat`).

## 4. Risks
- **IME, dead keys and paste in the JavaFX contenteditable** are the largest unknowns (pt-BR, Windows). The spike covers them.
- **Divergence between `marked` (editor) and commonmark-java (server):** keep the server extension set minimal and add fixture tests built from Markdown the editor actually produced.
- **`@tiptap/markdown` is relatively new:** pin its version. The community `tiptap-markdown` package is the fallback.
- **Lucene Hunspell's API is experimental:** check pt_BR load time, heap use and thread safety.
- **The open-link endpoint is unauthenticated on localhost,** like the rest of the app. The custom header and the strict allow-list limit what it can do. Note it in rest-api.md.
- **Back up the real DB** before the first run of this version.
- **Invariants:**
  - `SmboxLauncher` is unchanged.
  - All new files go through `SmboxPaths`, and tests override `user.home`.
  - JavaFX stays on the classpath.
  - No CDN, and images are never rendered.
- **Debt left alone:** in-memory search (now also parses Markdown) and the `/categories` REST overlap.
