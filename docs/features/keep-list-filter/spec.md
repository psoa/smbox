# Spec: Keep the post list filter when coming back from a post

- **Intent:** [intent.md](intent.md) (accepted 2026-12-12)
- **Author:** written by Claude Code (smbox-architect) on 2026-12-12
- **Status:** accepted (2026-12-12) <!-- draft | in review | accepted | superseded. Only the user sets "accepted". -->

## Requirements

"Filter" means the active search term (`search`), the active category (`category`), or both, exactly
as the post list understands them today (`PostController.java:45-59`). "Filtered list" means
`/posts` with that same filter. "No filter" means neither is set.

### User stories
- As a user, I want "Back to posts" on a post to return me to the list I opened it from (same search,
  same category), so that I don't have to rebuild my filter after reading a note.
- As a user, I want Edit, Cancel, Update, Preview and Delete to keep that filter too, so that working
  through the matches of a search does not throw me back to the full list after every change.
- As a user, I want switching between EN and PT to keep the page I am on and my filter, so that the
  language switch does not lose my place.

### Acceptance criteria

**Carrying the filter from the list**

1. Given a filtered list, then each card's title link, "Read more" link and "Edit" button lead to the
   post page / edit form with the same filter attached (`search` and/or `category` in the URL).
2. Given the list with no filter, then those three links are exactly as today (`/{id}`, `/edit/{id}`,
   no query string).

**Post page**

3. Given a post page opened from a filtered list, when the user clicks "Back to posts", then the
   filtered list is shown: the search box holds the same term, the "Found N result(s) for "term"" /
   "No results found for "term"" line and the clear (x) button are shown when a search is active, the
   same category is highlighted in the sidebar and the "Filtering by category <name>" line is shown when
   a category is active.
4. Given a post page opened from a filtered list, then its "Edit" button leads to the edit form with the
   same filter.
5. Given a post page opened from a filtered list, when the user clicks "Delete" and confirms in the
   in-page dialog, then the post is deleted and the filtered list is shown. When nothing matches any
   more, the "No matches found" state with "view all posts" is shown.
6. Given a post page opened from a filtered list, when the user cancels the Delete dialog, then nothing
   is deleted and the user stays on the post page (as today).

**Edit form**

7. Given an edit form opened with a filter (from a card or from the post page), when the user clicks
   "Cancel", then nothing is saved and the filtered list is shown.
8. Given an edit form opened with a filter, when the user clicks "Update" with valid input, then the
   post is saved exactly as today and the filtered list is shown.
9. Given criterion 8, when the edit means the post no longer matches the filter (category unticked,
   search word removed), then the filter is kept anyway and the post is simply not listed.
10. Given an edit form opened with a filter, when "Update" is rejected by validation (blank title or
    content), then the form is shown again with the error, and its Cancel, Preview and a later
    successful Update still keep the filter.
11. Given an edit form opened with a filter, when the user clicks "Preview", then the post page is shown
    with the same filter, and its "Back to posts", "Edit" and "Delete" behave as in criteria 3-5.

**Language switch**

12. Given a filtered list, when the user clicks the other language (EN or PT), then the same filtered
    list is shown in the new language (same term in the search box, same category highlighted, same
    result count).
13. Given a post page or an edit form opened with a filter, when the user switches language, then the
    same page (same post) is shown in the new language and still carries the filter, so criteria 3-11
    still hold after the switch.
14. Given any other page shown by a GET request (new-post form, category list, category page, category
    forms), when the user switches language, then the same page is shown in the new language
    (Decision C2).
15. Given the edit form shown again after a rejected Update (criterion 10, URL `/edit` reached by POST),
    when the user switches language and confirms, then the edit form of that post (`/edit/{id}`, with
    the filter) is shown in the new language. The typed-but-rejected input is lost, as the warning says.
16. Given a post or new-post form with unsaved title or content changes, when the user clicks the other
    language, then the in-page "Switch language?" dialog appears as today: "Stay" keeps the page and its
    input; "Switch anyway" loads the same page (with its filter) in the new language. With no unsaved
    changes the switch is immediate. Clicking the language already active does nothing (as today).
17. The language links never carry an old `lang` value or any parameter other than `search`,
    `category` and the new `lang`.

**Filter variants and values**

18. Criteria 1-17 hold for search only, category only, and search + category combined.
19. Given a search term containing spaces, accents, `&`, `%`, `#`, `+`, `=`, `?`, `/` or quotes (e.g.
    `R&D 100% #1`, `ação + reação`), when it travels through any flow above (links, the Update form,
    the Delete and Update redirects, the language switch), then it comes back on the list exactly as
    typed (same characters, same leading/trailing spaces) and the list shows the same results as the
    original search.
20. Given a search made only of spaces, then it travels as typed (the list shows it as today; see the
    known gap in search-and-filtering.md).
21. Given an empty search (`search=`), then it is treated as no search and is not added to any link.
22. Given a category id that is a number but does not exist (e.g. a category deleted meanwhile), then it
    travels like any other id and the list shows the "No matches found" state, as today for `/posts`.
23. Given a `category` value that is not a positive whole number (e.g. `abc`, `-1`, `0`, `1.5`, an
    empty value or a number too large for a `Long`) on **any** request that reads the filter (the list
    `/posts`, a post page, an edit form, Update or Delete), then the page works normally and the value is
    treated as "no category": the list is not filtered by category (only by the search, if any), no
    category is highlighted, no "Filtering by category" line is shown, and the value is not carried into
    any link or redirect. No error page (HTTP 400) is shown. This changes today's `/posts?category=abc`,
    which fails with an error page (Decision C4).
23a. Given `/posts?category=abc&search=x`, then the list shows the posts matching `x` (as `/posts?search=x`),
    the search box holds `x`, and the clear (x) button leads to `/posts` (no category).

**Unchanged behaviour (decided defaults and deliberate view changes)**

24. Given no filter, then every flow above (Back to posts, Cancel, Update, Preview, Delete) behaves
    exactly as today: it goes to `/posts`.
25. Given a filtered list, when the user opens the new-post form ("Write", "Add a new post",
    "Create Your First Post") and clicks "Cancel" or "Publish", then the full list is shown, as today.
26. Given any page, then clicking a sidebar category, the "Smbox" logo, "view all posts" or the clear (x)
    button changes the filter exactly as today.
27. Given the app is closed and opened again, then it starts on the full, unfiltered list.
28. Only the user's own app is ever navigated to: no request parameter can make a link or redirect point
    to another host, scheme or path outside the pages listed above (no open redirect).

### Out of scope
As in the intent: restoring the filter after a restart, carrying the filter into the new-post form,
scroll position, a back button or shortcut, a "clear category filter" control, changing where
Publish/Update land, and fixing the outdated `confirm()` note in posts.md. Also out of scope: changing
search or category matching, and the in-memory filtering itself.

## Design

### Summary of choices
| Area | Choice |
|---|---|
| Where the filter lives | In the URL: the same two whitelisted parameters as the list, `search` and `category`, on every post page, edit form, Delete link, and as hidden fields in the Update form. No `returnTo` URL. |
| Validation of filter values | A small immutable value `ListFilter(search, category)` built from raw strings: empty search → none; category kept only if it is a positive whole number (`\d{1,18}`, > 0), otherwise none. The **same rule on every request that reads the filter, including `/posts`** (Decision C4). |
| Building links | Always through a URL builder that percent-encodes (`@{...}` in templates or a Spring `UriComponentsBuilder`-based helper); absent values are omitted, never `?search=` or a bare `?search`. Never string concatenation. |
| Redirects after Update / Delete | `redirect:/posts` plus the filter as encoded query parameters (Spring `RedirectAttributes.addAttribute` or an encoded `UriComponents`), built from `ListFilter`. |
| Language switch | The EN/PT links point at the **current page's GET path** + the sanitized filter + `lang`. A `@ControllerAdvice` model attribute computes them from the request; a controller that renders a form after a POST overrides the path (`/edit` → `/edit/{id}`). `lang-guard.js` and `dialog.js` are unchanged. |
| Sidebar highlight on post/edit pages | Unchanged: only the list highlights the category (Decision C3). |
| Schema | No change. |
| New message keys | None. |

### Options considered

**1. Where to keep the filter between the list and the post pages**

- **(a) Carry it as query parameters (chosen).** Every link, form and redirect in the
  list → post → edit → preview chain carries `search` and `category`.
  - Pros: stateless and explicit; every state is a URL, so MockMvc can test each flow by asserting
    `href`s and `Location` headers; works in the WebView with no JavaScript and no cookies; matches
    the existing list URLs, so "Back to posts" is just `/posts` + the same two parameters; restart
    naturally does not restore (decided default); nothing to reset when the user picks another view
    on purpose (those links simply have no filter).
  - Cons: touches several templates and five controller methods (including the list); every new link in this chain must
    remember to carry the filter (a regression risk for future changes); long search terms make long
    URLs (harmless here).
  - Sub-options:
    - *a1. A raw `returnTo` URL* (e.g. `?returnTo=/posts%3Fsearch%3D...`). Rejected: following a
      user-supplied URL in a redirect is an open redirect (criterion 28). Validating it means parsing a
      URL inside a URL, and double encoding is easy to get wrong with `&`, `%` and `#` (criterion 19).
      The WebView's `NavigationPolicy` would block a foreign host, but `/delete/...` or any other
      in-app GET would still be reachable through it.
    - *a2. Whitelisted `search` and `category` parameters (chosen).* Only two known parameters, each
      validated, are ever read and written. Nothing from the request becomes a path or host.
- **(b) Remember the last filter on the server.**
  - *HttpSession:* the list stores its filter in the session; "Back to posts", Cancel, Update and
    Delete go to the remembered filter. Pros: few template changes, no parameters on the edit POST.
    Cons: hidden state, so "which list am I going back to" is not visible in the URL; the default
    30-minute session timeout would silently drop the filter while the user is writing a long post;
    the session cookie lives in the WebView's in-memory cookie store (works, but is one more moving
    part); every entry to `/posts` must decide whether it sets or clears the remembered filter (logo,
    "view all posts", the clear button, the language link), which is where bugs would hide; harder to
    test flows independently.
  - *AppSettings (`~/smbox/settings.properties`):* survives restarts, which contradicts the decided
    default (criterion 27). Rejected.
- **(c) Client side (history / `sessionStorage`).** `history.back()` breaks after Update and Delete,
  which are server redirects (the server would still send `/posts`); `sessionStorage` needs page JS to
  rewrite links and to intercept server redirects, has no fallback when JS fails, and can only be tested
  with the frontend tests, not end to end with MockMvc. The WebView's storage support is also a
  platform detail we would have to verify on both OSes. Rejected.

**2. How the language links keep the current page**

- **(a) Server computes the links (chosen).** A `@ControllerAdvice` `@ModelAttribute` (new class, or an
  addition to `GlobalModelAttributes.java:17-20`) builds two URLs, one per language, from the request:
  path = the request's servlet path for GET requests, query = `ListFilter` from the request parameters
  (`search`, `category` only) + `lang=en|pt`. For non-GET requests the default path is `/posts`
  (today's behaviour); `PostController.editPost` overrides it with `/edit/{id}` when it re-renders the
  form after a validation error, and `addPost` with `/add`. The path must start with a single `/` and
  must not start with `//`, otherwise `/posts` is used. Thymeleaf 3.1 (Spring Boot 3.5) no longer
  exposes `#request` in templates, so the request has to be read in Java, not in `layout.html`.
  - Interaction with `LocaleChangeInterceptor` (`WebMvcConfig.java:18-29`): it already runs on every
    handler, so `?lang=` on `/{id}`, `/edit/{id}`, `/add` or `/categories/...` switches and persists the
    locale through `FileLocaleResolver.setLocale` (`FileLocaleResolver.java:39-46`). No change needed.
    The old `lang` value is never copied into new links (criterion 17), so `lang` does not stick in
    the "Back to posts" or other links.
  - Interaction with `lang-guard.js`: the guard reads `link.href` and calls `navigate(link.href)` on
    "Switch anyway" (`lang-guard.js:21-45`). It does not care what the `href` is, so it keeps working
    unchanged. The dirty check (`editor-page.js:20-26`) already treats a form re-rendered after a
    validation error as unsaved, so criterion 15 shows the warning.
- **(b) Client-side link rewriting** (JS appends `location.pathname + location.search` to the switcher).
  Rejected: on a page rendered after POST `/edit` the location is `/edit`, which has no GET handler; it
  would copy any parameter, including stale `lang`; the switcher would depend on JS.
- **(c) Each template passes its own path to the layout fragment** (e.g.
  `layout(content, pageTitle, langPath)`). Rejected: changes the signature used by every template
  (including the category ones) for something the request already knows.

**3. Parameter names and validation**

- Reusing `search` and `category` (chosen) means the list, the post pages and the redirects share one
  vocabulary; `@{/posts(search=..., category=...)}` is all "Back to posts" needs. The edit POST binds
  `@ModelAttribute("post") Post`, which has no `search` or `category` property (`Post.categories` is a
  different name), so the hidden fields cannot leak into the entity.
- On `/posts`, `/{id}`, `/edit/{id}`, POST `/edit` and `/delete/{id}` the parameters are read as
  `String`, then validated by `ListFilter`, so a bad `category` never breaks a page (criteria 23, 23a).
  **This changes `PostController.getAllPosts`**: today it binds `@RequestParam(required = false) Long
  category` (`PostController.java:46-47`), so `/posts?category=abc` fails during binding with HTTP 400
  before the method runs. After the change it binds `String category`, builds a `ListFilter`, filters by
  `filter.category()` and puts the validated `Long` (or `null`) into the model as `selectedCategory`,
  so `list.html` (lines 21, 41-45, 108-109) and the sidebar highlight (`layout.html:27-29`) keep
  receiving a `Long` and need no change for this. The model attribute `search` keeps today's value
  (`""` when absent). Valid numeric ids, including unknown ones, behave exactly as today (criterion 22).

### Flows and touch points (current code)

| Flow | Today | After |
|---|---|---|
| Card title / Read more | `list.html:83`, `list.html:96` → `/{id}` | `/{id}` + filter |
| Card Edit | `list.html:99` → `/edit/{id}` | `/edit/{id}` + filter |
| Back to posts | `show.html:27-29` → `/posts` | `/posts` + filter |
| Post page Edit | `show.html:31` → `/edit/{id}` | `/edit/{id}` + filter |
| Delete (with in-page dialog) | `show.html:34` → `/delete/{id}`; `dialog.js:90-107` follows `link.href`; `PostController.java:101-106` → `redirect:/posts` | `/delete/{id}` + filter → redirect `/posts` + filter |
| Edit form Cancel | `edit.html:47` → `/posts` | `/posts` + filter |
| Edit form Preview | `edit.html:51` → `/{id}` | `/{id}` + filter |
| Update | form `edit.html:7-8` POSTs to `/edit` (id in the model attribute); `PostController.java:130-144` → `redirect:/posts` (line 143) | hidden `search`/`category` inputs (only when set) → redirect `/posts` + filter; on validation error the form is re-rendered with the filter (lines 136-140) |
| Language switch | `layout.html:54-60` → `/posts?lang=xx` | current GET path + filter + `lang=xx` |
| New post Cancel / Publish | `add.html:46`, `PostController.java:127` → `/posts` | unchanged |
| Logo, sidebar category, view all, clear (x) | `layout.html:20`, `layout.html:27-29`, `list.html:76`, `list.html:106-111` | unchanged |

### Data and schema
No change. No new column or table, no manual SQL, `ddl-auto=update` untouched. Existing posts and
categories are not modified. Nothing is written to `~/smbox/settings.properties` for this feature.

### UI and i18n
- Templates touched: `list.html`, `show.html`, `edit.html`, `layout.html` (link targets and two hidden
  inputs only; no visible change, no new Tailwind classes, so `app.css` does not need rebuilding).
- No new visible text, so **no new message keys** in `messages.properties` / `messages_pt.properties`.
  The existing `lang.switch.*` dialog text ("Switching the language reloads the page...") is still
  accurate.
- Search terms are rendered with `th:text` / `th:value` as today (escaped); no `th:utext`.

### Known debt (relevant, not changed here)
- In-memory search/filtering (`PostController.java:48-54`): returning to a filtered list re-runs the
  filter over every post, exactly as opening it did. No extra cost beyond today's list view.
- Spring Data REST serves `CategoryRepository` at `/categories`, the same path as `CategoryController`.
  The language links on category pages reuse the current path; the MVC handler wins for those GET
  paths today, and this feature adds no new `/categories` route.
- `PostRepository` is already `JpaRepository<Post, Long>` (`PostRepository.java:9`); `CLAUDE.md`,
  `docs/requirements/rest-api.md:46` and `data-and-persistence.md:51` still describe the old `Integer`
  wart; they are corrected in this feature's PR (Decision C6).

### Testability
Automated (MockMvc, temp `user.home`, as in `LangSwitchGuardIT` / `PostReadSideIT`): every `href` in
criteria 1-4, 7, 11-14, 17; the `Location` header of Update and Delete (5, 8, 9); the re-rendered form
(10, 15); following an encoded href back to `/posts` and asserting the search box value and result count
(19-22); bad `category` values on every request, including `/posts?category=abc` returning 200 (23, 23a); unchanged links with no filter (2, 24-26); no foreign host/path in
any generated link or redirect (28). A unit test for `ListFilter`. A frontend test in
`lang-guard.test.js` that the guard navigates to the exact `href` it was given, including a query
string with encoded characters (16).

Manual check in the desktop window (WebView only): the whole click-through on Linux (and Windows when
available): list → post → Back; card Edit → Cancel; Update; Preview → Back; Delete dialog → confirm;
EN/PT on list, post and edit pages, including "Stay" / "Switch anyway" with unsaved changes (16), and a
restart starting on the full list (27).

## Policy check

| Policy | Applies? | How it is met |
|---|---|---|
| [i18n](../../policies/i18n.md) | Yes (language switch, no new text) | No new UI strings, so no new keys; both files untouched and `MessagesParityTest` stays green. Locale switching still goes through `?lang=` → `LocaleChangeInterceptor` → `FileLocaleResolver` (rule 6); the links only change their path and keep the filter. The `lang` attribute and dialog texts come from the existing keys. |
| [database](../../policies/database.md) | Yes, only for tests | No schema or data change; nothing writes to `smbox.db` outside normal app use. New `*IT` tests override `user.home` with a temp directory and point `spring.datasource.url` at `SmboxPaths.jdbcUrl()`, as the existing ITs do (rule 6). |
| [desktop-webview](../../policies/desktop-webview.md) | Yes | No native dialogs: Delete keeps `data-confirm-dialog` + `dialog.js`, the language switch keeps `lang-guard.js` (rule 2). No network, no new assets (rule 1). All navigation stays on `127.0.0.1`; only whitelisted parameters are carried, no URL from a parameter is followed (rule 3, criterion 28). No new Tailwind classes (rule 4); no generated files touched (rule 5). Web layer tested with MockMvc, scripts with the frontend tests (rule 9). Startup invariants untouched (rule 7). |

## Concerns
All concerns were decided by the user on 2026-12-12. None is open.

- **C1. The baseline contradicts the new behaviour (expected).** internationalization.md says the user
  is taken to `/posts` on a language switch and lists losing the page and filter as a known gap;
  search-and-filtering.md lists "Switching language returns to the unfiltered post list"; posts.md says
  Cancel, Update and Delete return to "the post list".
  **Decision:** confirmed. search-and-filtering.md, posts.md and internationalization.md are rewritten
  when this ships (see "Baseline updates").
- **C2. Language switch on pages outside the intent's examples** (the intent's examples are the list,
  post and edit pages).
  **Decision:** every page shown by GET keeps the current page on a language switch, including the
  new-post form (`/add`) and the category list, page and forms (criterion 14). This answers the open
  question in internationalization.md ("Should switching language keep the user on the current page in
  general?") with "yes".
- **C3. Sidebar highlight on post and edit pages.**
  **Decision:** no highlight on the post page or edit form while a filter is carried, as today. Only the
  list highlights the category (default kept; the user did not object).
- **C4. Non-numeric or invalid `category`.** Today `/posts?category=abc` fails with an error page
  (HTTP 400) because `category` is bound as `Long` (`PostController.java:47`).
  **Decision:** change it. An invalid `category` is treated as no category filter everywhere, the list
  included: the list is shown unfiltered by category (still filtered by the search, if any), with no
  400 page. The same `ListFilter` rule applies to every request (criteria 23, 23a; design option 3).
  This changes `PostController.getAllPosts`' `Long category` binding to `String` and is a behaviour
  change recorded in search-and-filtering.md.
- **C5. Typed input lost on a language switch after a rejected Update or Publish** (criterion 15). The
  page was rendered by POST `/edit` (or `/add`), so the switch reloads `/edit/{id}` (or `/add`) without
  the rejected input.
  **Decision:** accepted. The existing unsaved-changes warning is enough; preserving rejected input
  across a language switch is out of scope.
- **C6. Stale documentation found while designing.** posts.md (`confirm()`, no server-side validation),
  internationalization.md (session cookie instead of `settings.properties`), rest-api.md and
  data-and-persistence.md (the `Integer`/`Long` wart, already fixed in `PostRepository.java:9`), and the
  same wart in `CLAUDE.md` and `AGENTS.md`.
  **Decision:** fix them in this feature's PR. They are listed under "Baseline updates"; `CLAUDE.md` and
  `AGENTS.md` are edited by the developer.
- **C7. WebView-only behaviour cannot be tested automatically** (the real click-through, "Stay" /
  "Switch anyway" end to end, restart opening the full list: criteria 16, 27 and an end-to-end pass of
  3-13).
  **Decision:** covered by a manual check in the desktop window, recorded in the PR; everything else is
  proved by MockMvc and the frontend tests (see "Testability").
- **C8. Future links must keep the filter.** A new link in the chain that forgets the filter brings the
  bug back for that path.
  **Decision:** accepted as a maintenance risk of option (a), reduced in the plan by building these
  links in one place (one helper or fragment) and testing each link.

## Baseline updates
When this ships, the developer updates (all in this feature's PR):
- `docs/requirements/search-and-filtering.md`:
  - add the "filter is kept across post / edit / preview / delete / language switch" criteria,
    including special characters (criterion 19) and unknown numeric ids (22);
  - replace "Given a category id that does not exist (e.g. edited URL)..." with two cases: a numeric id
    that does not exist shows "No matches found" (as today); a value that is not a positive whole number
    is ignored and the list is not filtered by category (criteria 23, 23a, Decision C4);
  - remove the known gap "Switching language returns to the unfiltered post list".
- `docs/requirements/posts.md`:
  - View, Edit and Delete criteria return to the list "with the filter the post was opened from";
    new-post Cancel/Publish unchanged (full list);
  - stale lines (Decision C6): Delete uses the in-page confirmation dialog (`dialog.js`), not
    `confirm()`; remove the "Delete may not work inside the desktop window" known gap and answer the
    "Should Delete be fixed..." open question; replace "There is no server-side validation" with the
    server-side check for a blank title or content (`PostController.validate`), and narrow the
    "No server-side validation" known gap to the REST API.
- `docs/requirements/internationalization.md`:
  - the language switch keeps the current page (every GET page) and the filter (replaces "taken to
    `/posts`"); remove the matching known gap; answer the open question "keep the user on the current
    page in general?" with yes (Decision C2);
  - stale lines (Decision C6): the choice is stored in `~/smbox/settings.properties` by
    `FileLocaleResolver` (through `AppSettings`) and survives restarts, not in the `smbox-locale`
    session cookie; remove the "probably does not survive an app restart" known gap and the matching
    "requires the language choice to persist" caveat; `?lang=` with an unsupported value is ignored.
- `docs/requirements/rest-api.md` (line 46, "ID type mismatch") and
  `docs/requirements/data-and-persistence.md` (line 51): remove the `Integer` ID wart;
  `PostRepository` is `JpaRepository<Post, Long>` (Decision C6).
- `CLAUDE.md` line 62 ("Known wart: `PostRepository extends JpaRepository<Post, Integer>`...") and
  `AGENTS.md` lines 176-179 ("Type Inconsistency") plus the `PostRepository` "Custom methods" line in
  the repository section: remove or correct the stale wart (Decision C6; edited by the developer, not
  the architect).
