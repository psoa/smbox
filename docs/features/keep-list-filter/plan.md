# Plan: Keep the post list filter when coming back from a post

- **Spec:** [spec.md](spec.md) (accepted 2026-12-12)
- **Author:** written by Claude Code (smbox-architect) on 2026-12-12
- **Status:** accepted (2026-12-12) <!-- draft | in review | accepted | done | superseded. Only the user sets "accepted". -->
- **Branch:** feature/keep-list-filter

Write the plan so that someone who has not seen the conversation could implement it from this file
alone. If the implementation departs from it, update this file in the same commit.

## Decisions settled by this plan

These close the questions the spec left to the plan. The code in the steps below follows them.

### D1. Building URLs: one Java helper, never `@{/x(param=${...})}` with possibly-null values

Checked in the Thymeleaf 3.1.5 sources (`org.thymeleaf.linkbuilder.StandardLinkBuilder`,
`processAllRemainingParametersAsQueryParams`): a parameter whose value is `null` is rendered as the bare
name, so `@{/posts(search=${null})}` gives `/posts?search`. The spec forbids that (no `?search=`, no bare
`?search`). So templates never pass filter values to `@{...}` as parameters. Every filtered URL is built in
Java by `ListFilter` (D2) and `LanguageLinks` (D4), and templates only print the finished URL through a
link expression with no parameters: `th:href="@{${listFilter.postUrl(post.id)}}"`. With no parameters,
no `#` and no `{` in the base (all three are percent-encoded by the helper), `StandardLinkBuilder` takes its
shortcut and returns the string unchanged (plus `response.encodeURL`, a no-op here). Thymeleaf then
HTML-escapes `&` to `&amp;` in the attribute, which the browser decodes. Tests must `HtmlUtils.htmlUnescape`
an `href` before using it.

Encoding rule (load-bearing, criterion 19): values go in as **URI template variables** and are encoded
strictly (everything outside RFC 3986 "unreserved" is percent-encoded, so space → `%20`, `+` → `%2B`):

```java
UriComponentsBuilder b = UriComponentsBuilder.fromPath(path);
Map<String, Object> vars = new LinkedHashMap<>();
if (search != null)   { b.queryParam("search", "{search}");     vars.put("search", search); }
if (category != null) { b.queryParam("category", "{category}"); vars.put("category", category); }
if (lang != null)     { b.queryParam("lang", "{lang}");         vars.put("lang", lang); }
return b.encode().buildAndExpand(vars).toUriString();
```

Do **not** use `queryParam("search", search).build().encode()` or `UriUtils.encodeQueryParam`: their
query-param rules leave `+` unencoded, and Tomcat decodes `+` in a query string as a space, so
`ação + reação` would come back as `ação   reação`. MockMvc decodes `+` as `+`, so a MockMvc test alone
would not catch it; `ListFilterTest` checks the decoding with `URLDecoder` (Tomcat's rule) for that reason.

Expected encodings (used verbatim in tests):

| Term | Encoded |
|---|---|
| `R&D 100% #1` | `R%26D%20100%25%20%231` |
| `ação + reação` | `a%C3%A7%C3%A3o%20%2B%20rea%C3%A7%C3%A3o` |
| `"quoted" it's a=b?c/d` | `%22quoted%22%20it%27s%20a%3Db%3Fc%2Fd` |
| ` padded term ` | `%20padded%20term%20` |
| `   ` (three spaces) | `%20%20%20` |

Parameter order is always `search`, `category`, `lang`.

### D2. `ListFilter`

New file `src/main/java/br/com/psoa/smbox/ListFilter.java`, a public record (public so SpEL can call it
from templates; SpEL in Spring 6.2 reads record accessors such as `listFilter.search`):

```java
public record ListFilter(String search, Long category) {
    public static final ListFilter NONE = new ListFilter(null, null);
    private static final Pattern CATEGORY = Pattern.compile("\\d{1,18}"); // ASCII digits only

    public ListFilter {               // normalises direct construction too
        if (search != null && search.isEmpty()) search = null;
        if (category != null && category <= 0) category = null;
    }
    public static ListFilter of(String search, String category) { ... } // raw request values
    static Long parseCategory(String raw) { ... }
    public boolean isEmpty()          // search == null && category == null
    public String listUrl()           // url("/posts", null)
    public String postUrl(Long id)    // url("/" + id, null); id == null → listUrl()
    public String editUrl(Long id)    // url("/edit/" + id, null); id == null → listUrl()
    public String deleteUrl(Long id)  // url("/delete/" + id, null); id == null → listUrl()
    String url(String path, String lang) // package-private; the D1 builder. `path` is always a
                                         // fixed app path chosen in Java, never request input.
}
```

Validation rules:
- **search:** `null` or `""` → no search. Anything else is kept **exactly as typed**: no trim, so
  leading/trailing spaces and a spaces-only term travel unchanged (criteria 19, 20, 21). This matches
  `PostController.getAllPosts` and `list.html` today, which never trim (`PostTextService.matches` treats a
  blank term as "no filtering" on its own).
- **category:** kept only if the raw string matches `\d{1,18}` (ASCII digits, no sign, no spaces, no
  decimal point, no comma) and the parsed `long` is `> 0`. 18 digits always fit in a `long`, so there is no
  overflow path; a 19-digit value is dropped even if it would fit (the spec's rule). Leading zeros are
  accepted (`007` → `7`). `null`, `""`, `abc`, `-1`, `0`, `1.5`, `+5`, ` 5`, `1,2` (what Spring makes of
  `?category=1&category=2` for a `String` param), and 19-20 digit values → no category (criterion 23).
  No exception is ever thrown.
- The `id` argument of the URL methods is `Long` (from `post.id`); `null` only happens on a forged POST
  `/edit` without an id, and then the list URL is used instead of `/null`.

### D3. How controllers receive and pass the filter

`PostController` (all in `src/main/java/br/com/psoa/smbox/PostController.java`):

```java
// Runs before every PostController handler; puts the sanitised filter in the model for templates.
@ModelAttribute("listFilter")
public ListFilter listFilter(@RequestParam(required = false) String search,
                             @RequestParam(required = false) String category)

@GetMapping("/posts")
public String getAllPosts(Model model, @RequestParam(required = false) String search,
                          @RequestParam(required = false) String category)   // was Long category
    // ListFilter filter = ListFilter.of(search, category); filter by filter.category()
    // model: "posts"; "search" = search != null ? search : "" (unchanged);
    //        "selectedCategory" = filter.category() (a Long or null, as before)
    // The text filter keeps calling postTextService.matches(post, search) with the raw value.

@GetMapping("/{id:\\d+}")  showPost(...)      // signature unchanged; listFilter comes from the model
@GetMapping("/edit/{id}")  showEditForm(...)  // signature unchanged

@GetMapping("/delete/{id}") @Transactional
public String delete(@PathVariable("id") Long id,
                     @RequestParam(required = false) String search,
                     @RequestParam(required = false) String category)
    // deleteById(id); return "redirect:" + ListFilter.of(search, category).listUrl();

@PostMapping("/edit")
public String editPost(@ModelAttribute("post") Post post, BindingResult result,
                       @RequestParam(required = false) List<Long> categoryIds,
                       @RequestParam(required = false) String search,
                       @RequestParam(required = false) String category, Model model)
    // ListFilter filter = ListFilter.of(search, category);
    // on errors: as today, plus (step 5)
    //   model.addAttribute("langLinks", LanguageLinks.of(
    //       post.getId() != null ? "/edit/" + post.getId() : "/posts", filter));
    //   (listFilter is already in the model from the POSTed hidden fields)
    // on success: return "redirect:" + filter.listUrl();

@PostMapping("/add") addPost(...)  // signature unchanged; redirect stays "redirect:/posts" (criterion 25)
    // on errors (step 5): model.addAttribute("langLinks", LanguageLinks.of("/add", ListFilter.NONE));
```

- Redirects use `"redirect:" + filter.listUrl()` (an already-encoded URL), **not**
  `RedirectAttributes.addAttribute`: `RedirectView` encodes those with `URLEncoder` (space → `+`), a second
  encoding scheme that MockMvc decodes differently from Tomcat (MockMvc would read `+` as `+`), so tests
  following the redirect would be misleading. `RedirectView` only expands `{...}` templates, which the
  encoded URL cannot contain. Spring 6 ignores the default model on redirect, so `listFilter`,
  `sidebarCategories` and `langLinks` never leak into the `Location`.
- The handlers that redirect read `search`/`category` with `@RequestParam` and call `ListFilter.of`
  themselves. Do **not** take the filter as a `@ModelAttribute ListFilter` handler argument: if it is ever
  missing from the model, Spring would constructor-bind the record from the request and fail with HTTP 400
  on `category=abc`.
- The POSTed hidden fields are named `search` and `category`. `Post` has no such properties (its
  collection is `categories`), and `WebDataBinder` ignores unknown fields, so nothing leaks into the entity.
- Preview is a link (`listFilter.postUrl(post.id)`), so no controller change.

Templates (exact replacements; nothing else in them changes, no new Tailwind class):

| Template | Element | Before | After |
|---|---|---|---|
| `list.html` | card title link (line 83) | `@{/{id}(id=${post.id})}` | `@{${listFilter.postUrl(post.id)}}` |
| `list.html` | "Read more" (line 96) | `@{/{id}(id=${post.id})}` | `@{${listFilter.postUrl(post.id)}}` |
| `list.html` | card "Edit" (line 99) | `@{/edit/{id}(id=${post.id})}` | `@{${listFilter.editUrl(post.id)}}` |
| `show.html` | "Back to posts" (line 27) | `@{/posts}` | `@{${listFilter.listUrl()}}` |
| `show.html` | "Edit" (line 31) | `@{/edit/{id}(id=${post.id})}` | `@{${listFilter.editUrl(post.id)}}` |
| `show.html` | "Delete" (line 34, keep `data-confirm-dialog` right after `th:href`) | `@{/delete/{id}(id=${post.id})}` | `@{${listFilter.deleteUrl(post.id)}}` |
| `edit.html` | after `<input type="hidden" th:field="*{id}" />` | — | `<input type="hidden" name="search" th:if="${listFilter.search != null}" th:value="${listFilter.search}">` and `<input type="hidden" name="category" th:if="${listFilter.category != null}" th:value="${listFilter.category}">` |
| `edit.html` | "Cancel" (line 47) | `@{/posts}` | `@{${listFilter.listUrl()}}` |
| `edit.html` | "Preview" (line 51) | `@{/{id}(id=${post.id})}` | `@{${listFilter.postUrl(post.id)}}` |
| `layout.html` | EN link (line 54) | `@{/posts(lang=en)}` | `@{${langLinks?.en ?: '/posts?lang=en'}}` |
| `layout.html` | PT link (line 58) | `@{/posts(lang=pt)}` | `@{${langLinks?.pt ?: '/posts?lang=pt'}}` |

Unchanged on purpose: `list.html` search form hidden `category` input, the clear (x) `clearSearch()` script,
"view all posts", "Write" and "Create Your First Post"; `layout.html` logo, sidebar category links and
"Add a new post"; `add.html` (Cancel `@{/posts}`). They already behave as criteria 23a, 25 and 26 require,
because `selectedCategory` is now the validated `Long`. The hidden inputs use `th:value`, never `th:field`
or `th:utext`. With no filter every URL renders exactly as before (`/12`, `/edit/12`, `/delete/12`,
`/posts`), which keeps the legacy list snapshots in `PostReadSideIT` byte-identical.

### D4. Language-switch links: `LanguageLinks`

New file `src/main/java/br/com/psoa/smbox/LanguageLinks.java`:

```java
public record LanguageLinks(String en, String pt) {
    // The GET pages that may be reloaded in another language (criteria 12-14). Anything else → /posts.
    static final Pattern SWITCHABLE = Pattern.compile(
        "/(posts|add|\\d{1,18}|edit/\\d{1,18}|categories|categories/add|categories/\\d{1,18}|categories/edit/\\d{1,18})");

    public static LanguageLinks of(String path, ListFilter filter)
        // p = path != null && SWITCHABLE.matcher(path).matches() ? path : "/posts";
        // return new LanguageLinks(filter.url(p, "en"), filter.url(p, "pt"));
    public static LanguageLinks forRequest(HttpServletRequest request, ListFilter filter)
        // GET or HEAD (and DispatcherType.REQUEST): path = request.getRequestURI()
        //     .substring(request.getContextPath().length()); otherwise "/posts"; then of(path, filter)
    static boolean isSwitchable(String path)
}
```

- **Current path and query:** the path is the raw request URI minus the context path. The query is
  **not** copied: only `search` and `category`, re-validated through `ListFilter`, plus the new `lang`. An
  old `lang`, or any other parameter, is dropped by construction (criterion 17).
- **Whitelist (criterion 28):** a full-string match of `SWITCHABLE`. It rejects `/`, `//host/...`,
  `/delete/{id}`, `/categories/delete/{id}` (GETs that change data), `/edit` (POST-only), `/error`, `/api`,
  `/desktop/...`, path parameters such as `;jsessionid=`, encoded or dot segments, and anything not listed.
  The output always starts with one of these fixed paths, so no host or scheme can be injected.
- **POST-rendered forms:** a POST (or any non-GET/HEAD, or an error dispatch) falls back to `/posts`
  (today's behaviour). `PostController.editPost` overrides the attribute with `/edit/{id}` + the POSTed
  filter, `addPost` with `/add` and no filter (D3). `CategoryController`'s POST error branches keep the
  `/posts` default (out of the spec's scope; those branches only trigger on binding errors).
- **Wiring:** a new method in `GlobalModelAttributes` (runs before every `@Controller` handler, before
  the controller's own `@ModelAttribute` methods; handler code can then replace it):

  ```java
  @ModelAttribute("langLinks")
  public LanguageLinks langLinks(HttpServletRequest request,
                                 @RequestParam(required = false) String search,
                                 @RequestParam(required = false) String category) {
      return LanguageLinks.forRequest(request, ListFilter.of(search, category));
  }
  ```

  Reading the params with `@RequestParam String` (not `request.getParameter`) gives the same value as the
  controllers for repeated parameters. In `layout.html` the two links print `langLinks.en`/`langLinks.pt`
  (D3 table); the `?.`/`?:` fallback keeps any page rendered without the advice working as today.
- `LocaleChangeInterceptor`, `FileLocaleResolver`, `lang-guard.js`, `dialog.js` and `editor-page.js` are
  unchanged: the guard reads `link.href` and navigates to it unchanged.

## Files that change
| File | Change |
|---|---|
| `src/main/java/br/com/psoa/smbox/ListFilter.java` | New record (D2). |
| `src/main/java/br/com/psoa/smbox/LanguageLinks.java` | New record (D4). |
| `src/main/java/br/com/psoa/smbox/PostController.java` | `@ModelAttribute("listFilter")`; `getAllPosts` binds `String category` and filters by `ListFilter`; `delete` and `editPost` take `search`/`category` and redirect to `filter.listUrl()`; `editPost` and `addPost` error branches set `langLinks` (D3). |
| `src/main/java/br/com/psoa/smbox/GlobalModelAttributes.java` | New `@ModelAttribute("langLinks")` method (D4). |
| `src/main/resources/templates/list.html` | Card title, "Read more", "Edit" links (D3 table). |
| `src/main/resources/templates/show.html` | "Back to posts", "Edit", "Delete" links. |
| `src/main/resources/templates/edit.html` | Two hidden inputs; "Cancel" and "Preview" links. |
| `src/main/resources/templates/layout.html` | EN/PT links from `langLinks`. |
| `src/test/java/br/com/psoa/smbox/ListFilterTest.java` | New unit test (no Spring). |
| `src/test/java/br/com/psoa/smbox/LanguageLinksTest.java` | New unit test with `MockHttpServletRequest`. |
| `src/test/java/br/com/psoa/smbox/HtmlLinks.java` | New package-private test helper: `href(html, regex)`, `langHref(html, lang)` (`href="([^"]*)" data-lang-switch="xx"`), `deleteHref(html)` (`href="([^"]*)" data-confirm-dialog="delete-dialog"`), `searchBoxValue(html)` (`name="search"[^>]*?value="([^"]*)"`, DOTALL), `hiddenValue(html, name)` (`type="hidden" name="xx" value="([^"]*)"`), `hasHref(html, url)`. All return HTML-unescaped values. |
| `src/test/java/br/com/psoa/smbox/ListFilterFlowIT.java` | New MockMvc IT (list/post/edit/delete flows), same boilerplate as `PostRoutesIT`/`LangSwitchGuardIT` (static temp `user.home`, `SmboxPaths.ensureDirectories()`, `@DynamicPropertySource` → `SmboxPaths::jdbcUrl`, `@DirtiesContext`, `@AfterAll` restore). |
| `src/test/java/br/com/psoa/smbox/LanguageSwitchLinksIT.java` | New MockMvc IT (language links), same boilerplate, plus `@AfterEach` that requests `/posts?lang=en` so the file-persisted locale does not leak between tests. |
| `src/main/frontend/test/lang-guard.test.js` | `page()` helper gains `enHref`/`ptHref`/`deleteHref` options (defaults = today's values); new tests listed under Proof. |
| `docs/requirements/search-and-filtering.md` | As spec "Baseline updates" (filter kept across flows incl. special chars and unknown ids; invalid `category` ignored instead of "No matches"/error; remove the language known gap). |
| `docs/requirements/posts.md` | As spec "Baseline updates" (View/Edit/Delete return to the filtered list; new-post unchanged; Delete uses the in-page dialog; remove the `confirm()` gap and answer its open question; server-side blank title/content validation, gap narrowed to the REST API). |
| `docs/requirements/internationalization.md` | As spec "Baseline updates" (switch keeps the current GET page and filter; open question answered "yes"; choice stored in `~/smbox/settings.properties` by `FileLocaleResolver`; remove the restart gap and the "requires the choice to persist" caveat; also the line 52 mention of `smbox-locale`; unsupported `?lang=` ignored). |
| `docs/requirements/rest-api.md` | Remove the "ID type mismatch" item (line 46). |
| `docs/requirements/data-and-persistence.md` | Remove line 51 (`Integer` ID). |
| `CLAUDE.md` | Line 62: remove the `Integer` wart. In the `PostController` bullet (line 56) add one sentence: "`ListFilter` validates `search`/`category` and builds every filtered link and redirect; `LanguageLinks` (from `GlobalModelAttributes`) builds the EN/PT links for the current page." Line 58: `GlobalModelAttributes` also adds `langLinks`. |
| `AGENTS.md` | Remove "Type Inconsistency" (lines 176-179); line 89 "Custom methods" → "IDs are `Long` (`JpaRepository<Post, Long>`); uses the inherited `findById`/`deleteById`"; line 76 add `ListFilter`; line 79 add `langLinks`; line 159 "Redirects to `/posts` (with the list filter for post Update/Delete) or `/categories`". Optionally add to "Things agents get wrong": "Adding a link in the list → post → edit chain without `listFilter`" (C8). |
| `docs/features/keep-list-filter/plan.md` | Status and Deviations kept true during the build. |
| `docs/features/README.md` | Row status `in progress`, then `in review`/`shipped` with the PR. |

Not changed: schema, `application.properties`, message files (no new keys), `static/js/*`,
`static/css/app.css`, `CategoryController`, `WebMvcConfig`, `FileLocaleResolver`.

## Order of work
Each step is one commit on `feature/keep-list-filter` and leaves `scripts/verify.sh` green. Tests go with the
step they prove.

1. **`ListFilter` + unit test.** Add `ListFilter.java` (D1, D2) and `ListFilterTest`. Nothing uses it
   yet. Commit: `Add ListFilter: validated list filter and encoded links`.
2. **List page.** `PostController`: add `@ModelAttribute("listFilter")`, change `getAllPosts` to
   `String category` + `ListFilter` (D3). `list.html`: the three card links. Create `HtmlLinks` and
   `ListFilterFlowIT` with the list tests (criteria 1, 2, 18 for cards, 22, 23 on `/posts`, 23a, 25, 26).
   Run the whole suite: `PostReadSideIT` (snapshots, `categoryFilterCombinesWithSearch`) must pass unchanged.
   Commit: `Carry the list filter on card links; ignore an invalid category`.
3. **Post page + Delete.** `show.html` Back/Edit/Delete; `PostController.delete` with the filter
   redirect. Tests in `ListFilterFlowIT` for 3, 4, 5, 18, 19 (post page + delete), 20, 21, 23 (post page,
   delete), 24 (back, delete), 28 (links and Delete `Location`). `lang-guard.test.js`: filtered delete link
   (5, 6). `LangSwitchGuardIT.deleteUsesTheDialogInsteadOfConfirm` must pass unchanged.
   Commit: `Keep the list filter on the post page and after Delete`.
4. **Edit form + Update.** `edit.html` hidden inputs, Cancel, Preview; `PostController.editPost` filter
   redirect. Tests for 7, 8, 9, 10, 11, 19 (Update), 23 (edit form, Update), 24 (Cancel, Update).
   `PostWriteSideIT` (`redirectedUrl("/posts")` with no filter) must pass unchanged.
   Commit: `Keep the list filter through Edit, Preview and Update`.
5. **Language links.** `LanguageLinks.java` + `LanguageLinksTest`; `GlobalModelAttributes.langLinks`;
   `layout.html`; the `langLinks` overrides in `editPost`/`addPost` error branches; `LanguageSwitchLinksIT`
   (12-15, 17, 18, 19, 28); `lang-guard.test.js` filtered-href tests (16). `LangSwitchGuardIT`,
   `LocalePersistenceIT`, `EditorPagesIT` must pass unchanged.
   Commit: `Language switch keeps the current page and the list filter`.
6. **Docs.** Baseline files, `CLAUDE.md`, `AGENTS.md` (Files table). Run `scripts/verify.sh`.
   Commit: `Update baseline and agent docs for keep-list-filter`.
7. **Manual check and PR.** `./gradlew bootRun`, run the checklist under Proof on Linux (Windows when
   available), paste it with the `scripts/verify.sh` tail and the criterion → test table into the PR
   description. Set this plan's status to `done` and the README row to `in review` in the PR.

## Risks
- **Riskiest step: 5 (language links).** The new `@ModelAttribute` runs before every `@Controller`
  handler (including `DesktopController` and the error controller) and `layout.html` renders on every page,
  so an exception there breaks every page; and the whitelist is the open-redirect guard (criterion 28).
  Mitigation: `LanguageLinks` is pure string work that cannot throw (null path → `/posts`), the layout has
  the `?.`/`?:` fallback, `LanguageLinksTest` covers allowed and rejected paths, and the existing
  `LangSwitchGuardIT`, `LocalePersistenceIT`, `EditorPagesIT` and `DesktopControllerIT` run in the same step.
- **`+` and double encoding.** Encoding with query-param rules (D1) would turn `+` into a space under
  Tomcat but not under MockMvc. Covered by `ListFilterTest.encodedTermsDecodeBackUnderFormRules`
  (`URLDecoder`) and by asserting the exact `%2B`/`%20` strings in the ITs. In MockMvc, follow an
  already-encoded href with `get(URI.create(href))`; `get(String)` re-encodes `%` and would double-encode.
- **Behaviour change on `/posts?category=abc`** (400 → 200, Decision C4). Intended; no existing test
  expects the 400.
- **Snapshots.** `PostReadSideIT` compares legacy list cards byte for byte. With no filter the card links
  must render exactly `/{id}` and `/edit/{id}` (D3). Any extra attribute or query breaks them: good, that is
  criterion 2.
- **Forgotten links (C8).** A future link in the chain without `listFilter` brings the bug back. Reduced by
  having only `ListFilter` build these URLs and by one test per link.
- **View-resolver cache.** Each distinct `redirect:` URL is cached by `ThymeleafViewResolver`
  (LRU, 1024 entries by default). Bounded and tiny; accepted.
- **Long search terms** make long URLs; Tomcat's 8 KB header limit would only be hit by a term of several
  KB. Accepted (personal notes app).
- **Locale leaking between tests.** The language choice persists to the temp `settings.properties`;
  `LanguageSwitchLinksIT` resets it after each test and every assertion names the expected language.

Options rejected (the spec has the long version): a `returnTo` URL (open redirect, double encoding);
`HttpSession` or `AppSettings` storage (hidden state, timeout, survives restarts); client-side
history/`sessionStorage` (breaks on server redirects, untestable with MockMvc); each template passing its
path to the layout (changes every template); `#request` in templates (not available in Thymeleaf 3.1);
`@{/x(search=${...})}` with null values (renders a bare `?search`, D1); `UriComponents.encode()` after
`build()` (leaves `+`); `RedirectAttributes.addAttribute` (form encoding, misleading under MockMvc, D3);
binding `ListFilter` as a handler `@ModelAttribute` argument (400 on a bad category, D3).

## Proof
Commands: `scripts/verify.sh` (ends with `BUILD SUCCESSFUL` and `verify: OK`); single classes with
`./gradlew test --tests br.com.psoa.smbox.ListFilterFlowIT`; frontend with `./gradlew testEditorJs`.

In the ITs, "Variant" is a test enum `SEARCH`, `CATEGORY`, `BOTH`; each parameterized test creates its own
category and posts with a UUID word, so tests do not depend on each other. Hrefs are read with `HtmlLinks`
and followed with `get(URI.create(href))`.

| # | Criterion | Proof |
|---|---|---|
| 1 | Card title, Read more, Edit carry the filter | `ListFilterFlowIT.cardLinksCarryTheFilter(Variant)` |
| 2 | No filter: card links unchanged | `ListFilterFlowIT.cardLinksWithoutFilterAreUnchanged` (exact `href="/{id}"`, `href="/edit/{id}"`, no `?`); `PostReadSideIT` legacy snapshots (existing) |
| 3 | Back to posts → filtered list (term, result line, clear button, highlight, category line) | `ListFilterFlowIT.backToPostsReturnsToTheFilteredList(Variant)`; manual M1 |
| 4 | Post page Edit carries the filter | `ListFilterFlowIT.postPageEditLinkCarriesTheFilter(Variant)` |
| 5 | Delete confirmed → filtered list; nothing left → "No matches found" | `ListFilterFlowIT.deleteRedirectsToTheFilteredList(Variant)`, `ListFilterFlowIT.deleteOfTheLastMatchShowsNoMatches`; `lang-guard.test.js` "a filtered delete link: Delete follows the exact href"; manual M5 |
| 6 | Delete dialog cancelled → stays, nothing deleted | `lang-guard.test.js` "a filtered delete link: Cancel stays" (and existing "Cancel stays, Delete follows the link"); manual M5 |
| 7 | Edit Cancel → filtered list | `ListFilterFlowIT.cancelReturnsToTheFilteredList(Variant)` |
| 8 | Update → saved, filtered list | `ListFilterFlowIT.updateRedirectsToTheFilteredList(Variant)` (exact `redirectedUrl`, post saved) |
| 9 | Update makes post not match → filter kept, post absent | `ListFilterFlowIT.updateKeepsTheFilterWhenThePostNoLongerMatches` (category unticked; search word removed) |
| 10 | Rejected Update keeps the filter in Cancel, Preview, later Update | `ListFilterFlowIT.rejectedUpdateKeepsTheFilter` (blank title: 200, hidden inputs, Cancel/Preview hrefs; then a valid POST redirects filtered) |
| 11 | Preview → post page with the filter; its Back/Edit/Delete as 3-5 | `ListFilterFlowIT.previewKeepsTheFilter(Variant)` |
| 12 | Filtered list switches language in place | `LanguageSwitchLinksIT.filteredListSwitchesInPlace(Variant)` (follows the PT link: `<html lang="pt"`, search box, count, highlight) |
| 13 | Post/edit page switch in place, filter kept | `LanguageSwitchLinksIT.postAndEditPagesSwitchInPlace(Variant)` (follows the link, then checks Back/Cancel hrefs) |
| 14 | Other GET pages switch in place | `LanguageSwitchLinksIT.otherGetPagesSwitchInPlace(String)` for `/add`, `/categories`, `/categories/{id}`, `/categories/add`, `/categories/edit/{id}`; `LanguageLinksTest.getPageKeepsItsPath(String)`; `LanguageSwitchLinksIT.rejectedPublishSwitchesToTheNewPostForm` |
| 15 | Rejected Update → switch loads `/edit/{id}` with filter | `LanguageSwitchLinksIT.rejectedUpdateSwitchesToTheEditForm` (link is `/edit/{id}?search=..&category=..&lang=pt`; following it gives the edit form in PT with the hidden inputs) |
| 16 | Unsaved changes: dialog, Stay / Switch anyway to the same filtered page; clean = immediate; active language = nothing | `lang-guard.test.js` "Switch anyway follows a filtered href exactly" (`ptHref: '/edit/7?search=R%26D%20100%25%20%231&category=3&lang=pt'` → navigations equal `http://127.0.0.1` + that href), "a clean page follows a filtered href without the dialog"; existing "the language already active does nothing", "Stay closes the dialog and stays", "a page re-rendered after a validation error starts dirty"; manual M7 |
| 17 | Lang links: no old `lang`, nothing but `search`, `category`, `lang` | `LanguageSwitchLinksIT.languageLinksCarryOnlyFilterAndLang` (`/posts?lang=pt&foo=bar&search=x&category=N`); `LanguageLinksTest.linksCarryOnlyTheFilterAndTheNewLang` |
| 18 | 1-17 for search only, category only, both | The `(Variant)` parameterized tests above in both ITs |
| 19 | Special characters survive every flow | `ListFilterTest.encodesEveryReservedCharacter` (table in D1), `ListFilterTest.encodedTermsDecodeBackUnderFormRules`; `ListFilterFlowIT.specialCharactersSurviveEveryFlow(String)` (card → post → Back, Delete redirect, Update redirect: search box value equals the term exactly and the count equals the original search); `LanguageSwitchLinksIT.languageSwitchKeepsSpecialCharacters(String)` |
| 20 | Spaces-only search travels as typed | `ListFilterTest.searchIsKeptExactlyAsTyped`; `ListFilterFlowIT.spacesOnlySearchTravelsAsTyped` |
| 21 | Empty search not carried | `ListFilterTest.emptyOrNullSearchIsNoSearch`; `ListFilterFlowIT.emptySearchIsNotCarried` (`/{id}?search=` → Back is exactly `/posts`) |
| 22 | Unknown numeric category travels, list shows "No matches found" | `ListFilterTest.validCategoryIsKept`; `ListFilterFlowIT.unknownCategoryIdTravelsAndShowsNoMatches` |
| 23 | Invalid category ignored on every request, no 400 | `ListFilterTest.invalidCategoryIsDropped(String)`; `ListFilterFlowIT.invalidCategoryIsIgnoredEverywhere(String)` (`abc`, `-1`, `0`, `1.5`, empty, `99999999999999999999` on `/posts`, `/{id}`, `/edit/{id}`, POST `/edit`, `/delete/{id}`: 200/302, no category in any link or `Location`, no highlight, no "Filtering by category" line) |
| 23a | `/posts?category=abc&search=x` = search only; clear (x) → `/posts` | `ListFilterFlowIT.invalidCategoryWithSearchFiltersBySearchOnly` (same post list as `/posts?search=x`, search box `x`, `const category = null;` in the clear script, no hidden category input) |
| 24 | No filter: every flow goes to `/posts` | `ListFilterFlowIT.noFilterFlowsGoToThePlainList`; existing `PostWriteSideIT` `redirectedUrl("/posts")` |
| 25 | New-post form ignores the filter | `ListFilterFlowIT.newPostFormIgnoresTheFilter` (filtered list "Write" is `/add`; `/add?search=x` Cancel is `/posts`; POST `/add` redirects to `/posts`) |
| 26 | Logo, sidebar category, view all, clear (x) unchanged | `ListFilterFlowIT.deliberateViewChangesAreUnchanged` (logo `/posts`, sidebar `/posts?category=N` with no search, "view all posts" `/posts`, clear script keeps only the category) |
| 27 | Restart opens the full list | Manual M8 (nothing in this feature writes the filter anywhere but URLs) |
| 28 | No open redirect | `LanguageLinksTest.otherPathsFallBackToThePostList(String)` (`/`, `//evil.example/x`, `/delete/1`, `/categories/delete/1`, `/edit`, `/error`, `/api`, `/desktop/open-link`, `/1;jsessionid=x`, `/posts/../delete/1`), `LanguageLinksTest.nonGetRequestsFallBackToThePostList`; `ListFilterTest.urlsNeverLeaveTheirFixedPath`; `ListFilterFlowIT.generatedLinksStayInTheApp` and `LanguageSwitchLinksIT.languageLinksStayInTheApp` (`search=//evil.example`, `search=http://evil.example`: every generated href and `Location` starts with `/` and not `//`) |

`ListFilterTest` (plain JUnit 5) also has `noFilterGivesPlainUrls` (24) and
`parametersComeInAFixedOrder`. `LanguageLinksTest` also has `ofKeepsAWhitelistedPath` (`/edit/5`, `/add`).

### Manual check in the desktop window (paste into the PR, tick each line)
Run `./gradlew bootRun` with a few posts in two categories, including one titled with `R&D 100% #1` and one
with `ação + reação`.

- [ ] **M1 Back:** search `R&D 100% #1` → open a post (title) → Back to posts: same term, same "Found N"
      line, clear (x) shown. Repeat with a sidebar category only, then category + search, then "Read more".
- [ ] **M2 Card Edit → Cancel:** from a filtered list, card "Edit" → Cancel → same filtered list.
- [ ] **M3 Update:** filtered list → post → Edit → change the title → Update → filtered list with the new
      title. Then untick the filtered category → Update → filtered list without that post.
- [ ] **M4 Preview:** filtered list → Edit → Preview → Back to posts → filtered list.
- [ ] **M5 Delete:** filtered post → Delete → Cancel in the dialog: still on the post. Delete → confirm:
      filtered list; deleting the last match shows "No matches found" with "view all posts".
- [ ] **M6 Rejected Update:** on a filtered edit form set the title to spaces only → Update → error shown;
      then Cancel → filtered list. Again with the error shown, Preview → Back → filtered list.
- [ ] **M7 Language:** on a filtered list click PT → same list in Portuguese; on a filtered post page and
      edit form click EN/PT → same page, Back/Cancel still filtered; on `/add`, the category list, a category
      page and the category forms → same page. On an edit form with a changed title click the other
      language → "Switch language?" dialog: Stay keeps the text; Switch anyway reloads the same filtered
      edit form in the new language. After a rejected Update (M6) switch language → edit form of that post.
      Clicking the active language does nothing.
- [ ] **M8 Restart:** with a filter active, close the window and start again → full, unfiltered list.
- [ ] **M9 Platforms:** M1-M8 on Linux; on Windows when available.

## Deviations

Steps 1-6 were done in order, one commit each. No change to the behaviour the spec requires.

- **Step 2, `HtmlLinks`:** one extra helper, `allHrefs(html)` (every `href`, unescaped), used by the
  "stays in the app" checks (criterion 28) and to compare card lists. The listed helpers are as planned.
- **Step 5, `LanguageLinks.of`:** a `null` filter is treated as `ListFilter.NONE`, so the advice cannot
  throw even if called without a filter (Risks, step 5).
- **Tests:** a few cases beyond the Proof table, same classes: `ListFilterTest.directConstructionIsNormalisedToo`
  and `aMissingIdFallsBackToTheList`; `LanguageLinksTest.headRequestsKeepTheirPathToo` and
  `theContextPathIsLeftToTheTemplate`. `invalidCategoryIsIgnoredEverywhere` and
  `specialCharactersSurviveEveryFlow` grew with each step (list in 2, post page and Delete in 3, edit form
  and Update in 4), as the order of work assigns their criteria.
- **Step 6, `docs/requirements/README.md`** (not in "Files that change"): its Internationalization row
  and known issue 2 still described the `smbox-locale` cookie and the restart reset, contradicting the
  updated internationalization.md (Decision C6). Both lines were corrected. Its known issue 1 (Delete and
  `confirm()`) was left as is, because it also covers categories.md, which this feature does not touch.
- **AGENTS.md:** the optional "Things agents get wrong" line (C8) was not added: the process adds such
  rules only after a mistake happens twice.
