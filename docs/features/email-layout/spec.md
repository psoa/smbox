# Spec: E-mail-like layout

- **Intent:** [intent.md](intent.md) (accepted 2026-12-21)
- **Author:** written by Claude Code (smbox-architect) on 2026-12-21
- **Status:** accepted <!-- draft | in review | accepted | superseded. Only the user sets "accepted". -->

> The user decided the five concerns (C1-C5), choosing the recommended option of each: see "Concerns".
> Criteria that depend on one are marked, e.g. *(C1)*.

## Requirements

Terms used below:
- **Filter:** the active `search`, the active `category`, or both, as `ListFilter` defines them.
- **Folder pane / list pane / reading pane:** left, middle and right panes.
- **Wide window:** page width of 1024 px or more. **Narrow window:** less than 1024 px.
- **Form:** the new-post and edit-post forms, unless category forms are named.

### User stories
- As a user, I want my list to stay visible while I read or edit a post, so that I can go through several
  posts without returning to the list each time.
- As a user, I want compact rows and the whole window width used, so that I see more posts at once.
- As a user, I want to see a post right after saving it, so that I can check what I wrote.
- As a user, I want a warning before an accidental click discards what I am writing.
- As a user with a small window, I want one readable pane at a time.

### Acceptance criteria

**Panes (wide window)**

1. Given `/posts`, a post page, the new-post form or the edit form, then the folder, list and reading panes
   are shown side by side and together fill the window's width and height.
2. Given content taller than the window, then the folder pane, the list rows and the reading pane each
   scroll on their own, and the page itself never scrolls. The search box and the reading pane's action
   bar stay visible.
3. Given the list is scrolled, when the user opens, edits, saves or cancels a post or switches language
   with the filter unchanged, then the list is at the same scroll position as before.
4. Given the filter changes, then the list starts at the top.
5. Given an opened post whose row would be outside the visible part of the list, then the list is scrolled
   just enough to show the row.
6. Given `/posts`, then the reading pane shows "Select a post to read it here."
7. Given a page has loaded with a post open, when the user presses Page Down or the arrow keys without
   clicking first, then the post scrolls. On `/posts` the list scrolls.

**Folder pane**

8. Given any page, then the folder pane shows, in order: the Smbox name, a "Write" button, "All posts", the
   categories (or "No categories yet."), "Add a new category", and the EN/PT switch with the tagline.
9. Given a page of criterion 1, then exactly one folder is highlighted: the filter's category, or "All
   posts" when no category is active. With an unknown category id, or on a category page, none is.
10. Given a search or category filter, when the user clicks "All posts" or the Smbox name, then the full
    list is shown with both removed. Clicking a category drops the search, as today.
11. Given a page of criterion 1 with a filter, then "Write" opens the new-post form with that filter.
    "Write" on a category page carries no filter.

**List pane**

12. Given posts, then each one is a compact row, newest date first, with: title (one line, cut with an
    ellipsis), localised long date, preview (at most two lines of today's 200-character preview) and its
    categories. The whole row is one link to `/{id}` with the filter. Rows have no "Read more" or "Edit".
13. Given a post is open or being edited and is in the list, then its row, and no other, is highlighted.
14. Given a category filter, then the list heading is the category's name. With no category it is "All
    Posts", and with an unknown id "Unknown category". The count beside it reflects the filtered list.
15. Given a search, then the box keeps the term, and the "Found N result(s)" or "No results found" line and
    a clear (x) button are shown. Clear removes the search and keeps the category.
16. Given no posts, then "No posts yet" or, with a filter, "No matches found" with "view all posts" is
    shown in the list pane, under the same rules as today.

**Reading a post**

17. Given the user clicks a row, then the post is shown in the reading pane exactly as today's post page
    shows it (title, date, categories, content), under an action bar with Edit and Delete.
18. Given Delete is confirmed, then the post is removed, the list keeps the filter and the reading pane
    shows the "select a post" message.
19. Given a post id that does not exist, when `/{id}` or `/edit/{id}` is requested, then the response is
    HTTP 404 and all three panes are shown, with "Post not found" in the reading pane and the filter kept.
20. Given the open post does not match the filter (after Publish or Update, or by URL), then the reading
    pane still shows it, no row is highlighted, and a line above the post says it is not in the list
    because of the filter, with a "Show in all posts" link to `/{id}` without the filter. *(C4)*

**Writing and editing**

21. Given "Write" or "Edit", then the form opens in the reading pane with the list still visible and
    filtered. The action bar holds Publish or Update, and Cancel.
22. Given valid input, when the user clicks Publish or Update, then the post is saved as today and shown in
    the reading pane (`/{id}`) with the filter kept.
23. Given an edit form, when the user clicks Cancel, then nothing is saved and the post is shown with the
    filter. Given a new-post form, Cancel shows the filtered list with an empty reading pane.
24. Given a blank title or content, when the form is submitted, then it is shown again in the reading pane
    with the error, the typed input, the ticked categories, the list and the filter. A later Cancel or
    successful save still keeps the filter.
25. Given the edit form, then it has no "Preview" button. *(C1)*
26. Given the new-post form, then no category is ticked, also with a category filter active. *(C4)*

**Unsaved changes**

27. Given a form with unsaved changes, when the user clicks a row, a folder, "All posts", the Smbox name,
    "Write", "Add a new category", clear (x) or "view all posts", or submits a search, then an in-page
    dialog asks first. "Keep editing", Escape or a click outside changes nothing: the title, the editor
    content and the typed search text stay. "Discard changes" goes where the user asked.
28. Given no unsaved changes, or changes that were undone by hand, then no question is asked.
29. Changing the title, content, date or ticked categories counts as an unsaved change. A form shown again
    after a rejected save also counts. An untouched old plain-text post does not. *(C2)*
30. Given unsaved changes, when the user switches language, then the existing "Switch language?" dialog
    asks, under the same rule as criterion 29. *(C2)*
31. Cancel, Publish, Update, and links that open in the system browser never ask.
32. The category forms ask in the same cases when the name or description changed. *(C2)*
33. Closing the window does not ask, as today. *(C3)*

**Narrow window**

34. Given a narrow window, then exactly one pane is shown: the list on `/posts`, and the reading pane on
    post pages and forms. A top bar holds the Smbox name, "Write" and a "Menu" that opens the folder pane's
    content.
35. Given a post in a narrow window, then the action bar also has "Back to posts", which shows the filtered
    list at its previous scroll position. In a wide window "Back to posts" is not shown.
36. Given a window from 640 x 480 up, then no page scrolls sideways, and every button, including the whole
    editor toolbar, is reachable. The toolbar wraps to more lines when needed.

**Look, language and accessibility**

37. Given any screen, then no indigo is left in the app's pages and every accent uses the blue tokens under
    "Colours". Save and publish stay green, and delete keeps its red outline.
38. Given a category page (list, view, new, edit), then it is shown beside the folder pane, using the rest
    of the width, with no post list. It does what it does today.
39. Given EN or PT, then every text is in that language, including the search and clear tooltips, which are
    English only today.
40. Given keyboard use, then rows, folders and actions are reachable with Tab and show a visible focus, and
    the first Tab stop is "Skip to content", which moves to the reading pane (on `/posts`, to the list).
41. Given assistive technology, then the panes are labelled landmarks, the highlighted folder and row carry
    `aria-current`, and each page has one `h1`.

**Robustness**

42. Given a post created through the REST API without a title, content or valid date, then the list and
    every page that shows it still open. Today such a post can break the list page, which every post page
    would now include.
43. Given 600 posts, then opening a post takes at most 0.5 s on the development machine.

### Out of scope
- Everything the intent excludes: read/unread, flags, trash, drafts, resizable panes, dark mode, new
  shortcuts, sorting, multi-select, post counts per folder.
- Asking before the window closes (C3).
- A link to the category list page. That is an existing gap in categories.md.
- The app and window icon. It stays as it is, so it keeps its indigo tone (intent: "keeps its own icon").

## Design

### Summary of choices
| Area | Choice |
|---|---|
| Producing the panes | The server renders the full page, with every pane, on every request |
| URLs | Unchanged. `/add` now accepts the filter, and Publish and Update redirect to `/{id}` + filter |
| List scroll | A small script stores it in `sessionStorage`, keyed by the filter |
| Unsaved changes | `lang-guard.js` extended to other links and the search form, reusing `dialog.js` and `window.smboxDirty()` |
| Narrow window | One CSS breakpoint at 1024 px (`lg`). The server marks which pane is the main one |
| Category pages | Folder pane plus one wide pane |
| Colours | Tailwind's stock `blue` scale instead of `indigo` |
| Schema | No change |

### Options considered

**1. How the panes are produced**

- **(a) Full pages rendered by the server (chosen).** Every post page includes the list. Every state stays a
  URL, so `ListFilter`, `LanguageLinks`, the language switch, validation errors and the editor start-up
  work as they do now, and MockMvc can test every flow. The cost is that each click renders and loads the
  whole list again.
- **(b) Load only the reading pane with JavaScript.** Clicks cost the same whatever the list size, and the
  scroll position is kept for free. But page scripts, the editor, dialogs, title, language links, row
  highlight, history and error handling would all need a second, script-driven path, and most flows would
  no longer be covered by MockMvc.
- **(c) Reading pane in an `iframe`.** This keeps the list in place, but folders, language switch, dialogs
  and redirects would have to work across two documents.

I measured (a) in the JavaFX 25 WebView on Linux with a throwaway static prototype (local HTTP server, no
Spring or database time):

| Rows in the list | Load and layout per click |
|---|---|
| 20 | about 0.1 s |
| 200 | about 0.2 s |
| 500 | about 0.3 s |
| 2,000 | about 1.0 s |

This is fine for hundreds of posts and noticeable for thousands. `content-visibility: auto` did not help.
If the list grows past about 1,000 posts, the next step is (b) for row clicks only, or paging. Both can be
added later without changing URLs.

**2. Keeping the list's scroll position**

- **`sessionStorage` (chosen).** Tested in the WebView: the position survived a page load exactly. The key
  is `ListFilter.listUrl()`, so a new filter starts at the top. A blocking script placed right after the
  rows restores it before the first paint. If storage fails, criterion 5 still applies.
- **Only scrolling the open row into view.** Simpler, but the list jumps on every click.
- **Position in the URL.** It would leak into every link and into `LanguageLinks`.

The script saves only on `scroll` events of a visible list, so a hidden list in a narrow window never
overwrites the position with 0. It restores again when the window becomes wide.

**3. Unsaved-changes guard**

- **Extend `lang-guard.js` (chosen).** It already has the dirty check and is loaded on every page.
- **`beforeunload`.** It needs a native dialog, which the WebView does not show.

**4. Narrow window**

- **One breakpoint at 1024 px (chosen).** Below that, a reading pane beside a 320 px list and 224 px of
  folders would be under 480 px wide.
- **An extra two-pane step from 768 to 1023 px.** Rejected: D5 asks for one pane at a time. The consequence
  is that a window filling half of a 1920 px screen (960 px) shows one pane.

**5. Category pages**

- **Folder pane and one wide pane (chosen).** Categories are few, and the pages keep today's structure.
- **Category list in the middle, category on the right.** This needs the list on four pages for little gain.

### Pages and flows

| Request | List pane | Reading pane | Main pane when narrow |
|---|---|---|---|
| `GET /posts` + filter | Filtered | "Select a post" message | List |
| `GET /{id}` + filter | Filtered, row highlighted | Post | Reading |
| `GET /add` + filter | Filtered, no highlight | Empty form | Reading |
| `GET /edit/{id}` + filter | Filtered, row highlighted | Form | Reading |
| `POST /add`, `POST /edit` rejected | As the matching GET | Form with errors | Reading |
| `GET /{id}`, `/edit/{id}`, missing post | Filtered, no highlight | "Post not found" (404) | Reading |

| Action | Today | After |
|---|---|---|
| Publish | `/posts` | `/{new id}` + filter |
| Update | `/posts` + filter | `/{id}` + filter |
| Cancel, new post | `/posts` | `/posts` + filter |
| Cancel, edit | `/posts` + filter | `/{id}` + filter |
| Delete | `/posts` + filter | Unchanged |
| Write | `/add` | `/add` + filter |
| Clear (x) | Inline script | Plain link, `/posts` + category |

### Server
- `PostController` fills the list model (`posts`, `search`, `selectedCategory`, open post id, whether the
  open post is listed) through one private method. Every handler that renders a page calls it. It is not a
  `@ModelAttribute` method, because that would also run before saves, deletes and redirects.
- `POST /add` reads `search` and `category` as `POST /edit` does. `add.html` gets the same hidden inputs.
  Redirects use the id returned by `save`. After a rejected Publish, `langLinks` becomes
  `LanguageLinks.of("/add", filter)`.
- `ListFilter` gains the new-post URL and the URL without the search. All filtered links still come from
  this class.
- A missing post renders the "not found" pane with status 404 instead of throwing. Today's error page has no
  links, and the window has no back button, so a stale row would otherwise leave the user stuck.
- For criterion 42, `PostTextService.matches` treats a missing title, content or date as empty, and
  `LocalizedDateFormatter` returns an invalid date as it is stored.
- The list reads each post's categories with one query per post, today only on the list page. Setting
  `spring.jpa.properties.hibernate.default_batch_fetch_size` groups those queries.

### Templates
- `layout.html` keeps its `layout(content, pageTitle)` signature and becomes the folder pane, the narrow
  top bar and the content area. The menu is a native `<details>`, so it needs no script. The page footer
  goes away, and its tagline moves to the bottom of the folder pane.
- New `fragments/post-list.html` holds the list pane. `list.html`, `show.html`, `add.html` and `edit.html`
  include it next to their own reading pane.
- The classes of the post content blocks stay as they are, so posts look the same and the
  `legacy-show-*` snapshots do not change.
- New markup gets stable `data-*` hooks (row, action, folder). Today's tests find links by colour and
  spacing classes, which is why this restyle breaks them.

**Pane widths**

| Page width | Folders | List | Reading pane |
|---|---|---|---|
| 1024 | 224 | 320 | 480 |
| 1200 (default window) | 224 | 320 | 656 |
| 1280 and more | 256 | 384 | The rest (640 at 1280, 1280 at 1920) |

Text and forms in the reading pane are limited to 896 px, aligned left *(C5)*. A 1200 px window can have a
slightly narrower page because of its borders.

**Editor toolbar**, measured in the same prototype with the real toolbar and 24 px side padding:

| Page width | Reading pane | Toolbar lines | With table buttons |
|---|---|---|---|
| 1200 | 656 | 1 | 2 |
| 1184 | 640 | 1 | 2 |
| 1100 | 556 | 2 | 2 |
| 1024 | 480 | 2 | 2 |
| 640 (one pane) | 640 | 1 | 2 |

Nothing overflowed at any width, so the toolbar's existing wrapping is enough and its buttons do not change.

### Page scripts
- **`lang-guard.js`** also handles, when the page is dirty, clicks on same-origin links and the submit of
  the search form, and opens a new `leave-dialog`. It skips language links (own dialog), `data-confirm-dialog`
  links, Cancel (marked in the template), links inside the editor, external links and same-page anchors.
- **What is dirty:** `window.smboxDirty()` in `editor-page.js` stays as it is for title and content, with its
  baseline taken after the editor loads. The guard adds a comparison of the form's other fields with their
  values at load. This also covers the category forms. *(C2)*
- **New `panes.js`** restores the scroll position and gives the main pane the initial focus. Focus is needed
  for criterion 7: in the prototype, Page Down did nothing until a pane had focus.
- `dialog.js` and `smbox-shell.js` do not change.

### Colours

| Use | Today | New | Contrast |
|---|---|---|---|
| Primary buttons, links, logo glyph, task boxes | `indigo-600` | `blue-600` `#2563eb` | 5.2:1 on white |
| Hover on those | `indigo-500` | `blue-700` `#1d4ed8` | 6.7:1 on white |
| Focus rings and field borders | `indigo-500` | `blue-500` `#3b82f6` | 3.7:1 on white |
| Selected folder | White on `indigo-600` | `blue-800` `#1e40af` on `blue-100` `#dbeafe` | 7.2:1 |
| Open row | None | `blue-50` `#eff6ff` with a `blue-600` left bar | 16.3:1 title, 6.9:1 `gray-600` date |
| Active language | `indigo-600` on `indigo-50` | `blue-700` on `blue-50` | 6.2:1 |
| Active toolbar button | `indigo-600` on `indigo-100` | `blue-700` on `blue-100` | 5.5:1 |
| Quote bar, table resize handle | `indigo-200`, `indigo-300` | `blue-200` `#bfdbfe`, `blue-300` `#93c5fd` | Decorative |
| Selected table cells | `indigo-500` at 15% | `blue-500` at 15% | Decorative |

- Text needs 4.5:1 and focus rings 3:1, and all pass. Hover goes darker because white on `blue-500` is only
  3.7:1. On `blue-50`, secondary text uses `gray-600`, since `gray-500` gives 4.4:1.
- These are the stock values of the CSS framework Smbox already uses, not values taken from another
  product. I know of no e-mail program with this exact brand colour, but I did not research it.
- **Where indigo is used today:** 27 lines in seven templates (`layout`, `list`, `add`, `edit`, and
  `categories/add`, `edit`, `list`) and 19 lines of `src/main/tailwind/input.css` (rendered posts, editor,
  dialog focus). `app.css` is regenerated. The editor's JavaScript has none.

**Policy change.** In `docs/policies/desktop-webview.md`, rule 6 becomes: accent `blue-600` (hover
`blue-700`, focus `blue-500`, selection `blue-50`/`blue-100`), with green and red unchanged. The same line
changes in `CLAUDE.md`, `AGENTS.md` and `.claude/skills/smbox-desktop-webview/SKILL.md`.

### Data and schema
No change. No new table or column, no manual SQL, and `ddl-auto=update` stays. Nothing is written under
`~/smbox`. The scroll position lives in the WebView's memory and is gone after a restart.

### UI and i18n
Screens touched: all of them. New keys, in both files:

| Key | English | Portuguese |
|---|---|---|
| `nav.menu` | Menu | Menu |
| `nav.all.posts` | All posts | Todos os posts |
| `nav.skip.content` | Skip to content | Ir para o conteúdo |
| `post.list.unknown.category` | Unknown category | Categoria desconhecida |
| `post.search.submit` | Search | Buscar |
| `post.search.clear` | Clear search | Limpar busca |
| `post.select.message` | Select a post to read it here. | Selecione um post para lê-lo aqui. |
| `post.missing.title` | Post not found | Post não encontrado |
| `post.missing.message` | This post may have been deleted. | Este post pode ter sido excluído. |
| `post.hidden.by.filter` *(C4)* | This post is not in the list because it does not match the current filter. | Este post não está na lista porque não corresponde ao filtro atual. |
| `post.hidden.show.all` *(C4)* | Show in all posts | Mostrar em todos os posts |
| `leave.title` | Discard unsaved changes? | Descartar alterações não salvas? |
| `leave.body` | You have unsaved changes in this form. If you leave now, they will be lost. | Você tem alterações não salvas neste formulário. Se sair agora, elas serão perdidas. |
| `leave.stay` | Keep editing | Continuar editando |
| `leave.discard` | Discard changes | Descartar alterações |

- **Changed** *(C2)*: `lang.switch.body` stops naming only the title and content: "You have unsaved changes.
  Switching the language reloads the page and those changes will be lost." / "Você tem alterações não
  salvas. Trocar o idioma recarrega a página e essas alterações serão perdidas."
- **Removed**, no longer used: `nav.add.new`, `nav.add.post`, `action.read.more`, `action.view.details`,
  `post.filter.by.category`. `action.preview` stays, because the category edit form uses it.

### Existing tests that change

| Test | Why |
|---|---|
| `ListFilterFlowIT` | Update goes to `/{id}`, edit Cancel to the post, `/add` keeps the filter, the category is highlighted on post pages, Preview and card links are gone, class-based selectors |
| `ListFilterOverHttpIT` | Update redirect, card and Back selectors |
| `LanguageSwitchLinksIT` | Highlight class, "Filtering by" line, card and Cancel selectors, filter kept after a rejected Publish |
| `PostWriteSideIT` | Publish and Update redirects |
| `PostReadSideIT`, `LegacySnapshots`, `legacy-list-*.html` | Row markup. The visible preview text must stay identical. |
| `LangSwitchGuardIT` | The new dialog is on every page |
| `lang-guard.test.js` | New cases for links, search and other fields. Existing cases stay. |
| `HtmlLinks`, `ListFilterTest` | New hooks and URLs |

`legacy-show-*.html`, `EditorPagesIT`, `LanguageLinksTest`, `PostRoutesIT` and the content tests should pass
unchanged.

### How it is proved
- **MockMvc:** panes, links, redirects, highlight, 404, notice, texts and `aria-*` for each page and filter.
- **Frontend tests:** the guard and the scroll script.
- **Manual, in the desktop window:** 2, 3, 5, 7, 27, 34-36, 40 and 43, at 1200x800, 1024 px, 960 px and
  640x480, on Linux and on Windows when available.

### Known debt
- Search and filtering run in memory over every post (`PostController.getAllPosts`), now on every post page.
- Spring Data REST shares `/categories` with `CategoryController`. No route is added there.
- Delete is still a GET link.
- White on `emerald-600` is 3.8:1, below the 4.5:1 for text. D4 keeps green, so it does not change here.
- Leaving through the WebView's own context menu (reload, back) is not guarded, as today.

## Policy check

| Policy | Applies? | How it is met |
|---|---|---|
| [i18n](../../policies/i18n.md) | Yes | All new text, tooltips and `aria-label`s are keys in both files (rules 1-3). The dialogs are rendered by the template, not the script (rule 4). Dates use `localizedDateFormatter` (rule 5). The language switch does not change (rule 6). It also fixes two English-only tooltips. |
| [database](../../policies/database.md) | Tests only | No schema or data change. New tests use a temporary `user.home` and database (rule 6). |
| [desktop-webview](../../policies/desktop-webview.md) | Yes, **and rule 6 changes** | Nothing is loaded from the network (1). Dialogs are in-page (2). External links still open in the browser (3). New classes are in templates, and `app.css` is rebuilt, never edited (4, 5). Rule 6 is updated with this feature, as D4 requires. Start-up and window code do not change (7, 8). No test opens the window (9). |

## Concerns

### Decided by the user

The user chose the recommended option for all five on 2026-12-21.

- **C1. "Preview" on the post edit form duplicates Cancel.** With D2, both discard the edits and show the
  saved post. The intent does not mention Preview, and posts.md requires it.
  - **Decided:** remove Preview from the post edit form.
  - Rejected: keep it, and ask before it discards changes.
- **C2. What counts as an unsaved change.** D7 says "unsaved changes". rich-text-editing.md records the
  user's earlier choice that only title and content count, and leaves other ways of leaving out of scope.
  - **Decided:** any field counts (title, content, date, categories), for leaving and for the language
    switch, and the category forms are covered too.
  - Rejected: only title and content, and only on post forms.
- **C3. Closing the window with unsaved changes.** D7 lists clicks on a post, folder or search. Closing also
  loses the text.
  - **Decided:** leave it out, as today, and treat it as a separate feature. It needs desktop code that
    can only be checked by hand on each system.
  - Rejected: include it, which adds that desktop code and manual checks to this feature.
- **C4. Publishing a new post that does not match the active filter.** With D2 and D6 the post opens on the
  right but is missing from the list, for example after writing with a category selected and not ticking it.
  The intent covers this for edited posts only.
  - **Decided:** show a short notice with "Show in all posts", and tick no category automatically.
  - Rejected: also tick the selected category in the new-post form. This changes posts.md ("no category
    is ticked").
  - Rejected: no notice.
- **C5. Line length in a wide window.** The panes fill the window, but the intent also lists empty space as
  a problem. On a 1920 px window, full-width text would run to about 1,230 px per line.
  - **Decided:** limit text and forms to 896 px (today 704 px), leaving some space on the right in very
    wide windows.
  - Rejected: use the full pane width.

### Contradictions that follow from D1-D7 (recorded, no decision needed)

- **Policy rule 6** requires indigo. D4 replaces it.
- **keep-list-filter** decided that Write, Publish and new-post Cancel ignore the filter (criterion 25), that
  Update and Cancel return to the list (7, 8), and that post pages do not highlight the category (C3). D6,
  D2 and D1 replace these.
- **posts.md** has "Read more" and "Edit" on each card. The intent's rows do not, so editing from the list
  takes one more click.
- **search-and-filtering.md** has a "Filtering by category" line. The heading and the highlighted folder now
  show this.
- **The intent keeps "spell checking" working, but the app has none.** Steps 11 and 12 of the rich text
  design are not in the code, although the features index calls that feature shipped (steps 1-10). There is
  nothing to preserve, and this layout does not get in the way of adding it.

## Baseline updates
- `docs/requirements/posts.md`: rows, where Publish, Update and Cancel land, Preview, missing post, unsaved
  changes. Its open question about returning to the post is answered with yes.
- `docs/requirements/search-and-filtering.md`: "All posts", heading, clear link, the filter on the new-post
  form, highlight on post pages. The known gap and open question about clearing the category are closed.
- `docs/requirements/categories.md`: folder pane, compact category rows, unsaved changes.
- `docs/requirements/desktop-shell.md`: three panes, and one pane under 1024 px.
- `docs/requirements/internationalization.md`: place of the switch and tagline, translated tooltips, what
  the language warning covers.
- `docs/requirements/rich-text-editing.md`: the unsaved-changes rule, and its out-of-scope line about other
  ways of leaving the form.
- `docs/requirements/rest-api.md` and `data-and-persistence.md`: posts with missing or invalid fields no
  longer break the list, search or date display.
- Also `docs/policies/desktop-webview.md`, `CLAUDE.md`, `AGENTS.md` and the desktop-webview skill (accent,
  layout description).
