# Plan: E-mail-like layout

- **Spec:** [spec.md](spec.md) (accepted 2026-12-21)
- **Author:** written by Claude Code (smbox-architect) on 2026-12-21
- **Status:** done <!-- draft | in review | accepted | done | superseded. Only the user sets "accepted". -->
- **Branch:** feature/email-layout

Write the plan so that someone who has not seen the conversation could implement it from this file
alone. If the implementation departs from it, update this file in the same commit.

Read the spec's "Requirements" and "Design" next to this file. Colours, pane widths and message texts
are tables there and are not repeated. Criterion numbers (1-43) are the spec's.

## Where this plan corrects the spec

I checked these in a JavaFX 25.0.4 WebView on Linux, or by reading the code. The acceptance criteria do
not change, only how they are met. Accepting this plan accepts these points.

- **P1. No initial focus on the main pane (criteria 7 and 40).** The spec's design focuses the main pane
  at load. Then the first Tab goes to the first link *inside* the pane, so "Skip to content" is not the
  first Tab stop. Instead, focus stays on the page, and the first scroll key moves it to the main pane.
  Tested: Tab reached the skip link, and Page Down and Down scrolled the pane.
- **P2. `dialog.js` must change (criteria 27, 30).** The spec says it does not. In the WebView
  `event.key` and `event.code` are always empty, and only `event.keyCode` is set. So **Escape does not
  close today's dialogs** (tested on Delete), and Tab is not kept inside them. The frontend tests miss it
  because they set `key`. All new key handling must use `keyCode`.
- **P3. One stored scroll position, not one per filter (criterion 4).** With one entry per filter, going
  from A to B and back to A would reopen A scrolled down. A single `{key, top}` entry always starts at the
  top after a filter change.
- **P4. "Preview" on the category edit form asks when there are unsaved changes.** The spec does not list
  it either way. It is an ordinary link that would discard typing, so the general rule applies.

## Decisions settled by this plan

### D1. `data-*` hooks

Tests and scripts find elements by these, never by CSS class. Step 3 adds the ones that fit today's pages.

| Hook | On |
|---|---|
| `data-pane="topbar"`, `"folders"`, `"list"`, `"reading"`, `"main"` | Panes, in this DOM order. `main` is the single wide pane of category pages. |
| `id="main-pane" data-main-pane="true" tabindex="-1"` | The scrolling element of the page's main pane: the rows on `/posts`, otherwise the reading or wide pane. One per page. |
| `data-folder="all"` or `"{categoryId}"` | Folder links |
| `data-post-row="{id}"` | The row's `<a>` |
| `data-row-title`, `data-row-preview` | Inside the row |
| `data-list-heading`, `data-list-count` | List heading and count |
| `data-list-scroll`, `data-scroll-key="{listFilter.listUrl()}"` | Scrolling element that holds the rows |
| `data-search-form` | Search form |
| `data-guard-form` | New and edit forms of posts and categories |
| `data-action="..."` | `write`, `new-category`, `clear-search`, `view-all`, `back`, `edit`, `delete`, `cancel`, `submit`, `preview`, `show-all`. The guard also skips `cancel`. |
| `data-empty="none"`, `"no-matches"`, `"select"`, `"missing"` | Empty states and messages |
| `data-notice="hidden-by-filter"` | Criterion 20's line |
| `data-skip-link` | "Skip to content" |

The selected folder and the open row carry `aria-current="true"`, written as
`th:attr="aria-current=${cond} ? 'true' : null"` (Thymeleaf drops the attribute when it is null). Keep
`href` directly before `data-confirm-dialog` and `data-lang-switch`: existing tests rely on it.

### D2. Server

`ListFilter` gains two methods:

```java
public String addUrl()          // url("/add", null)
public String clearSearchUrl()  // new ListFilter(null, category).listUrl()
```

`PostController`:

```java
// Every handler that renders a page calls this. Not a @ModelAttribute: that would also run before
// saves, deletes and redirects.
private void fillList(Model model, Long openPostId)
```

It reads the filter with `(ListFilter) model.getAttribute("listFilter")`, which the existing
`@ModelAttribute("listFilter")` method always puts there, for GET and POST. It runs today's stream from
`getAllPosts` and sets:

| Attribute | Value |
|---|---|
| `posts` | `List<PostListItem>`, as today |
| `search` | `filter.search()` or `""` |
| `selectedCategory` | `filter.category()` or null |
| `listCategory` | The `Category` with that id, or null when unknown |
| `openPostId` | The argument, or null |
| `openPostListed` | Whether `posts` contains that id |

| Handler | Change |
|---|---|
| `getAllPosts` | `fillList(model, null)` |
| `showPost`, `showEditForm` | Missing post: `return notFound(model, response)`. Otherwise `fillList(model, id)`. Both take `HttpServletResponse`. |
| `showAddForm` | `fillList(model, null)` |
| `addPost` | Takes `search` and `category` like `editPost`. Success: `"redirect:" + filter.postUrl(saved.getId())`, with the id from `save`'s return value. Rejected: `langLinks = LanguageLinks.of("/add", filter)` and `fillList(model, null)`. |
| `editPost` | Success: `"redirect:" + filter.postUrl(saved.getId())`. Rejected: as today, plus `fillList(model, post.getId())`. |
| `delete` | Unchanged |

`notFound` calls `response.setStatus(404)` (not `sendError`, which would show the generic error page), then
`fillList(model, null)`, and returns `"not-found"`. Do not take `ListFilter` as a handler argument: Spring
would bind it from the request and answer 400 to `category=abc`.

`application.properties` gains `spring.jpa.properties.hibernate.default_batch_fetch_size=100`.

### D3. Templates

`layout.html` keeps `layout(content, pageTitle)`. Structure (visual classes left out):

```html
<body class="flex h-screen flex-col overflow-hidden bg-white ... lg:flex-row">
  <a href="#main-pane" data-skip-link class="sr-only focus:not-sr-only focus:absolute focus:z-40 ...">
  <header data-pane="topbar" class="flex flex-none ... lg:hidden">
     Smbox name, Write, <details class="relative"><summary>Menu</summary> folders fragment </details>
  </header>
  <aside data-pane="folders" class="hidden flex-none flex-col ... lg:flex lg:w-56 xl:w-64">
     Smbox name, Write, folders fragment
  </aside>
  <main class="flex min-h-0 min-w-0 flex-1"><th:block th:replace="${content}"></th:block></main>
  lang-switch-dialog, leave-dialog (step 10)
</body>
```

- New `fragments/folders.html :: folders`: "All posts", the categories (or "No categories yet."), "Add a
  new category", EN/PT, tagline, inside `<nav th:aria-label="#{nav.categories}">`. It is rendered twice
  because CSS cannot force a closed `<details>` open. The hidden copy is `display:none`, so it is out of
  the Tab order. Put **no `id`** in this fragment. The open menu is an absolute panel with its own
  scrolling.
- "All posts" is current when `listFilter != null and listFilter.category == null`, and a category when
  `listFilter?.category == category.id`. Category pages have no `listFilter`, so nothing is highlighted.
- "Write" is `@{${listFilter?.addUrl() ?: '/add'}}`.
- Each template's `<div th:fragment="content">` gets `class="contents"`, so its panes are direct flex
  children of `<main>`. Dialogs stay inside it, after the panes.
- New `fragments/post-list.html :: posts(main)`. `main` is `${true}` only on `/posts`. The section has
  `w-full flex-none flex-col border-r lg:w-80 xl:w-96` plus `${main} ? 'flex' : 'hidden lg:flex'`. The heading, search box and result line are `flex-none`. The
  rows are in a `min-h-0 flex-1 overflow-y-auto` element, followed by the restore call (D4).
- The heading is `h1` when `main`, otherwise `h2`. Its text is `listCategory.name`, else
  `post.list.unknown.category` when `selectedCategory` is set, else `post.list.heading`.
- A row is `<li><a>` with `block` spans: title `truncate`, date in `gray-600`, preview `line-clamp-2`,
  category chips. Give the link a `min-h-[4.5rem]`, so a post with every field missing can still be clicked.
  Name the loop variable `row`, because `post` is the open post.
- The reading pane is `flex min-w-0 flex-1 flex-col` (on `/posts`: `hidden lg:flex`). It has a `flex-none`
  action bar that wraps, then a `min-h-0 flex-1 overflow-y-auto px-6 py-6` scroller holding a `max-w-4xl`
  (896 px) block. Label it with `aria-labelledby` pointing at its `h1`, or at the "select a post" text.
- On the forms, `<form>` itself is the flex column around the action bar and the scroller, so Publish and
  Update stay real submit buttons.
- `show.html` and `not-found.html` have "Back to posts" with `lg:hidden`. The `md-content` and
  `prose-content` blocks keep their exact classes.
- "Show in all posts" is `@{/{id}(id=${post.id})}`.

### D4. Page scripts

**`panes.js`** (new) is loaded in `<head>` **without** `defer`, in the same module style as `lang-guard.js`
(`module.exports` for tests, `window.SmboxPanes` in the page). `post-list.html` calls
`<script>SmboxPanes.restoreList();</script>` right after the rows, so the position is set before the first
paint.

- `createListScroll(doc, { getStorage })` → `{ restore }`
  - One `sessionStorage` entry, `smbox.list` = `{"key", "top"}`. The stored top counts only if `key` equals
    `data-scroll-key`, otherwise it is 0. The entry is rewritten at once, so an old filter is forgotten (P3).
  - `restore()` does nothing while the list is hidden (`clientHeight === 0`). Otherwise it sets `scrollTop`,
    then, if the row with `aria-current` is outside, scrolls just enough to show it. Compute this with
    `getBoundingClientRect`, not `scrollIntoView`, which can also move the page.
  - On `scroll` it saves only when the list is visible. On window `resize`, when the list goes from hidden
    to visible, it calls `restore()` again.
  - Every storage access is in `try/catch`, including reading `window.sessionStorage`.
- `attachMainPaneKeys(doc)`
  - On `keydown` with nothing focused (`activeElement` is `body`), no Ctrl/Alt/Meta and `keyCode` in 32-36,
    38 or 40, it calls `mainPane.focus({ preventScroll: true })`. The browser then scrolls it.
  - The first `mousedown` turns this off, so a click in the list lets the keys scroll the list.
  - A click on `[data-skip-link]` is prevented and focuses the main pane.

**`lang-guard.js`** keeps `attachLangGuard` and adds:

- `createFieldTracker(doc)`: at load, records every named control of `form[data-guard-form]`, except hidden
  ones, `subject` and `content`. It uses `checked` for checkboxes and `value` for the rest. `changed()`
  compares, and returns false after a submit that was not prevented. Record the live `.value`, not
  `defaultValue`: a date input with an invalid stored date reads as empty, and would look changed.
- `isDirty(win, tracker)`: `window.smboxDirty()` or `tracker.changed()`. Exceptions still count as clean.
  Both guards use it.
- `attachLeaveGuard(doc, { win, dialogs, navigate, tracker, dialogId = 'leave-dialog' })`
  - **Click on `a[href]`:** ignored when already prevented, not the left button, `data-lang-switch`,
    `data-confirm-dialog`, `data-action="cancel"`, inside `.ProseMirror`, another origin, or an anchor on
    the same page. If dirty: prevent, ask, and on confirm call `navigate(link.href)`.
  - **Submit of `form[data-search-form]`:** if dirty, prevent, ask, and on confirm call `form.submit()`,
    which does not fire `submit` again.

`smbox-shell.js` runs first and already prevents external links. `editor-page.js` changes only its header
comment, which says date and categories are ignored on purpose: the guard now checks them.

### D5. Commits and the "green" rule

Each step is one commit and leaves `scripts/verify.sh` green. Steps 1 and 2 fix existing bugs, so they follow
the process rule for bugs and take **two commits**: the failing test alone, then the fix. The first commit
of each pair is red on purpose. Paste its failure into the second commit's message, and never push between
the two.

## Files that change
| File | Change | Step |
|---|---|---|
| `src/main/java/br/com/psoa/smbox/content/PostTextService.java` | `matches`: null title, content or date is empty | 1 |
| `src/main/java/br/com/psoa/smbox/LocalizedDateFormatter.java` | Returns an invalid date as stored | 1 |
| `src/main/resources/static/js/dialog.js` | Escape and Tab by `key` or `keyCode` | 2 |
| `src/main/java/br/com/psoa/smbox/ListFilter.java` | `addUrl`, `clearSearchUrl` | 5 |
| `src/main/java/br/com/psoa/smbox/PostController.java` | D2 | 5, 6, 8 |
| `src/main/resources/application.properties` | Batch fetch size | 8 |
| `src/main/resources/templates/layout.html` | D3 | 3, 4, 5, 7, 9, 10 |
| `src/main/resources/templates/fragments/post-list.html`, `fragments/folders.html`, `not-found.html` | New | 6, 7, 8 |
| `src/main/resources/templates/{list,show,add,edit}.html` | D3 | 3-8, 10 |
| `src/main/resources/templates/categories/*.html` | Colours, wide pane, compact rows, hooks | 3, 4, 7, 10 |
| `src/main/resources/static/js/panes.js` | New | 9 |
| `src/main/resources/static/js/lang-guard.js`, `editor-page.js` (comment) | D4 | 10 |
| `src/main/tailwind/input.css` | Colours | 4 |
| `src/main/resources/static/css/app.css` | **Regenerated** by `./gradlew buildTailwindCss`, never edited | 4, 6, 7, 8, 10 |
| `src/main/resources/messages.properties`, `messages_pt.properties` | Spec's key tables | 5-8, 10 |
| `build.gradle` | Add `panes.js` to `testEditorJs`'s `inputs.files`, or Gradle skips the tests when only it changes | 9 |
| Tests under `src/test/` and `src/main/frontend/test/` | See each step | all |
| `docs/policies/desktop-webview.md` rule 6, `.claude/skills/smbox-desktop-webview/SKILL.md`, `CLAUDE.md`, `AGENTS.md` | Accent in step 4, layout description in step 11 | 4, 11 |
| `docs/requirements/*.md` | Baseline | 11 |
| `docs/features/README.md`, this file | Status, deviations | all |

`editor.bundle.js` and `THIRD-PARTY-NOTICES.txt` do **not** change. If `git status` shows them modified, stop
and find out why. No schema change, and `SmboxLauncher`, `SmboxApplication`, `SmboxPaths` and `WindowPrefs`
are untouched.

## Order of work

Before each commit run `scripts/verify.sh` and `git status`. The build regenerates `app.css`, and CI fails if
the committed one differs, so commit it with the templates that changed it.

1. **Posts with missing or invalid fields** (criterion 42, two commits). Today `/posts` and that post's
   page return 500 for a date such as `soon`, and any search returns 500 when a post has no title, content or
   date (all confirmed).
   - *1a, red:* new `IncompletePostsIT` creates posts with `POST /api`: no title, no content, no date,
     `"date":"soon"`, and only `"contentFormat":"MARKDOWN"`. It expects 200 for `/posts`, `/posts?search=x`,
     each `/{id}` and each `/edit/{id}`, and the text `soon` on the list. Add
     `PostTextServiceTest.missingFieldsNeverMatchAndNeverFail` and
     `LocalizedDateFormatterTest.anInvalidDateIsReturnedAsStored`. Record the failures. Commit
     `test: reproduce pages broken by posts with missing fields`, then `scripts/test-lock.sh on`.
   - *1b, green:* in `matches`, replace null with `""` for the three fields, in both branches. In the
     formatter, catch `DateTimeParseException` and return the input. `scripts/test-lock.sh off`.

   Doing this first matters: after step 8 one bad post would break every post page.
2. **Dialog keys in the WebView** (P2, two commits).
   - *2a, red:* in `lang-guard.test.js`, "Escape closes the dialog when only keyCode is set" and "Tab stays
     inside when only keyCode is set", with `new win.KeyboardEvent('keydown', { key: '', keyCode: 27 })`
     (9 for Tab). Lock the tests by hand: the lock hook covers `src/test/` only.
   - *2b, green:* in `dialog.js`, accept `event.key === 'Escape' || event.keyCode === 27`, and the same for
     Tab (9).
3. **Hooks, no visible change.** Add the D1 hooks that fit today's templates, including
   `aria-current="true"` on the highlighted category. In `HtmlLinks` add `action(html, name)` (the `href` of the
   tag with that `data-action`), `rows(html)` (the `href`s of `data-post-row`), `currentRow(html)`,
   `currentFolders(html)` and `pane(html, name)` (from that `data-pane` to the next). Switch `ListFilterFlowIT`,
   `ListFilterOverHttpIT` and `LanguageSwitchLinksIT` from classes to these. Replace
   `LegacySnapshots.listItem` with `LegacySnapshots.preview(html, id)`, the inner HTML of
   `data-row-preview`, and cut `legacy-list-*.html` down to exactly that text. The snapshot diff must show
   **only deletions**, which proves the text did not change before the markup does.
4. **Blue.** Replace indigo in the templates and `input.css` as in the spec's colour table. The same old
   value has different new values: `#6366f1` becomes `#1d4ed8` on hover and `#3b82f6` for focus, cell
   selection (`rgba(59, 130, 246, 0.15)`) and selected nodes. `#4f46e5` becomes `#1d4ed8` on the active toolbar
   button and `#2563eb` elsewhere. Rebuild `app.css`. New `AccentColourTest` (plain JUnit) reads the
   templates, `input.css` and `app.css` and fails on `indigo`, the five old hex values or their `rgb` forms.
   Change policy rule 6, the skill and the accent lines of `CLAUDE.md` and `AGENTS.md` in this commit, so the
   policy is never contradicted.
5. **Where actions land** (still the old layout). D2's `ListFilter` methods, `addPost` and `editPost`
   redirects, `/add` with the filter and hidden inputs, new-post Cancel to the filtered list, edit Cancel to
   the post, Preview removed from the post edit form, clear (x) as a link (delete `clearSearch()`).
   - Keys: `post.search.submit`, `post.search.clear`.
   - Tests: `ListFilterTest` (new URLs); `ListFilterFlowIT`: `updateRedirectsToTheFilteredList` becomes
     `updateRedirectsToThePost`, `cancelReturnsToTheFilteredList` becomes `cancelReturnsToThePost`,
     `previewKeepsTheFilter` becomes `theEditFormHasNoPreview`, `newPostFormIgnoresTheFilter` is split into
     `writeKeepsTheFilter`, `newPostCancelReturnsToTheFilteredList`, `publishRedirectsToTheNewPost` and
     `rejectedPublishKeepsTheFilter`, and `deliberateViewChangesAreUnchanged` reads the clear link;
     `ListFilterOverHttpIT` (its `location` helper must accept `/{id}?search=`); `LanguageSwitchLinksIT`
     (rejected Publish keeps the filter); `PostWriteSideIT` (two `redirectedUrl("/posts")`).
   - The app stays coherent: after saving, the post page opens with "Back to posts".
6. **Compact list.** Move the list into `fragments/post-list.html`, used only by `list.html` for now, with
   compact rows, the new heading, and no "Read more", "Edit" or "Filtering by" line. Move the list code of
   `getAllPosts` into `fillList`. Rebuild `app.css`.
   - Keys: add `post.list.unknown.category`; remove `action.read.more`, `post.filter.by.category`.
   - Tests: `ListFilterFlowIT` and `LanguageSwitchLinksIT` check the heading instead of the "Filtering by" line,
     and start editing from the post page. `PostReadSideIT` must pass with **unchanged** snapshots.
7. **Full-height shell.** `layout.html`, `fragments/folders.html`, top bar, skip link. Every page is one wide,
   scrolling `data-pane="main"`. The four category pages take their final look (compact rows, no "View
   details"). The post pages work in one pane until step 8. Rebuild `app.css`.
   - Keys: add `nav.menu`, `nav.all.posts`, `nav.skip.content`; remove `nav.add.new`, `nav.add.post`,
     `action.view.details`.
   - Tests: new `PanesIT` (folder, landmark and category cases below). `ListFilterFlowIT.
     postPageAndEditFormDoNotHighlightTheCarriedCategory` becomes `...HighlightTheCarriedCategory`.
   - Open the window (see "Running the app safely") at 1200x800 and 640x480 before going on.
8. **List beside every post page (riskiest).** `fillList` in every rendering handler, `not-found.html`, the
   notice, the "select a post" message, list and reading panes in `list`, `show`, `add` and `edit`, and the
   batch fetch size. Rebuild `app.css`.
   - Keys: `post.select.message`, `post.missing.*`, `post.hidden.*`.
   - Tests: the rest of `PanesIT`. `IncompletePostsIT` now also covers the list beside every page.
   - **Then run M12 (600 posts) before steps 9 and 10.** Over 0.5 s: see Risks.
9. **`panes.js`** with `panes.test.js`, the `<script>` tag, the restore call and the `build.gradle` input.
   happy-dom does no layout, so stub `clientHeight` and `getBoundingClientRect` in the tests.
10. **Unsaved changes.** `lang-guard.js`, `leave-dialog` in `layout.html`, `data-guard-form` and
    `data-search-form`.
    - Keys: add `leave.*`; change `lang.switch.body`.
    - Tests: new cases in `lang-guard.test.js`, with all existing cases kept, including "only date or
      categories changed: not dirty", which is about `smboxDirty` alone. `LangSwitchGuardIT` checks the new
      dialog on every page.
11. **Docs.** The spec's "Baseline updates" list, plus: `docs/requirements/README.md` known issue 1 and the
    `confirm()` notes in `categories.md` and `desktop-shell.md` are out of date (Delete uses the
    in-page dialog); `CLAUDE.md` "UI conventions", `PostController`, `GlobalModelAttributes` and `AGENTS.md`
    "UI & Templates", "UI Design System", "Form Processing" and the `PostController.getAllPosts()` mentions
    (now `fillList`). Add to "Things agents get wrong" only if the user agrees: "`event.key` is empty in the
    WebView, use `keyCode`".
12. **Manual checks** M1-M12 on Linux, results recorded here. Set this plan to `done` and the feature row to
    `in review`.

## Running the app safely

Manual runs must use a throwaway home. All app paths (database, lock, log, settings, window size) come
from the `user.home` **system property**, so the override also lets the test copy run next to the real app.

**These do not work and would open the real notes:**
- `HOME=/tmp/x ./gradlew bootRun`: Java on Linux ignores `HOME`.
- `./gradlew bootRun -Duser.home=...`: Gradle does not pass it on to the app.

**Use the jar** (tested on Linux):

```bash
export T=/tmp/smbox-manual            # any empty directory outside ~/smbox
mkdir -p "$T/smbox"
./gradlew bootJar
java -Duser.home="$T" -jar build/libs/smbox-0.0.1-SNAPSHOT.jar --server.port=8099
```

On Windows: `java "-Duser.home=C:\temp\smbox-manual" -jar build\libs\smbox-0.0.1-SNAPSHOT.jar --server.port=8099`.

**With `bootRun`** (tested), save this outside the repository as `safe-home.init.gradle`:

```groovy
def home = System.getenv('SMBOX_TEST_HOME')
if (!home) throw new GradleException('Set SMBOX_TEST_HOME to a throwaway directory')
allprojects { tasks.matching { it.name == 'bootRun' }.configureEach {
    systemProperty 'user.home', new File(home).absolutePath } }
```

```bash
SMBOX_TEST_HOME="$T" ./gradlew -I /path/to/safe-home.init.gradle bootRun --args=--server.port=8099
```

**Check every time, before typing anything:** `$T/smbox/data/smbox.db` exists and the list is empty (or
shows only the seeded posts). If your own notes appear, close the window at once.

**Window size:** with the app closed, write `$T/smbox/window.properties` with `maximized=false`,
`width=1200` and `height=800`. The page is slightly narrower than the window because of its borders.

**600 posts** (tested, about 8 s). With the app running on port 8099:

```bash
B=http://127.0.0.1:8099
for n in Ideas Work Home; do curl -s -o /dev/null --data-urlencode "name=$n" -d description= $B/categories/add; done
for i in $(seq 600); do
  curl -s -o /dev/null --data-urlencode "date=$(date -d "2024-01-01 +$i day" +%F)" \
    --data-urlencode "subject=Seed post $i" -d categoryIds=$((i % 3 + 1)) \
    --data-urlencode "content=Paragraph **$i** with enough words to fill the preview line and wrap over to a second one in the list pane." $B/add
done
sqlite3 -readonly "$T/smbox/data/smbox.db" 'select count(*) from post'   # 600
```

A post with a bad date, for M11:
`curl -H 'Content-Type: application/json' -d '{"date":"soon"}' $B/api`

**Timing a page in the WebView** (M12). The window has no developer tools, so use this throwaway program,
kept outside the repository. It prints the time from starting the load to the page being laid out:

```java
import javafx.application.*; import javafx.concurrent.Worker; import javafx.scene.*; import javafx.scene.web.*;
import javafx.stage.*; import java.util.*;
public class Time extends Application {
  long t; int i; List<String> urls;
  public static void main(String[] a) { launch(Time.class, a); }
  public void start(Stage s) {
    urls = getParameters().getRaw(); var v = new WebView(); var e = v.getEngine();
    s.setScene(new Scene(v, 1200, 800)); s.show();
    e.getLoadWorker().stateProperty().addListener((o, p, n) -> { if (n == Worker.State.SUCCEEDED) {
      e.executeScript("document.body.offsetHeight");
      System.out.println((System.nanoTime() - t) / 1_000_000 + " ms " + urls.get(i++));
      Platform.runLater(() -> next(e)); } });
    next(e);
  }
  void next(WebEngine e) { if (i == urls.size()) { Platform.exit(); return; }
    t = System.nanoTime(); e.load(urls.get(i)); }
}
```

```bash
CP=$(find ~/.gradle/caches/modules-2 -name 'javafx-*-25.0.4-linux.jar' | tr '\n' ':')
java -Duser.home="$T" -cp "$CP" Time.java $(for i in $(seq 300 319); do echo $B/$i; done)
```

Ignore the first 10 loads (Java is still warming up) and take the median of the last 10.

## Risks
- **Riskiest step: 8.** Every post page now depends on the list, so one bad post or slow query affects all
  of them. Reduced early by step 1 (bad posts), step 3 (tests no longer tied to markup), step 6 (list and
  `fillList` working alone first), step 7 (shell working alone first), and by measuring right after step 8.
- **Criterion 43 is tight.** With 600 seeded posts, *today's* list page takes about 420 ms with the timing
  program above (median of the last 10 loads), of which the server is about 0.1 s. New rows are
  lighter, but the post is added. If the median is over 0.5 s, first cut elements per row and check the
  server share with `curl -w '%{time_total}'`. If it still fails, stop and ask the user: the next step is
  loading the reading pane by script, which changes the design.
- **Losing typed text.** A wrong guard either loses writing or blocks the user. Each skip rule has its own
  test, and a failing check counts as clean, as today.
- **Keyboard behaviour differs between happy-dom and the WebView** (P2). Key tests use `keyCode` with an empty
  `key`, and M4 and M7 repeat them in the window.
- **Two copies of the folder links in the page.** Tests must read one pane (`HtmlLinks.pane`), and ids there
  would be duplicated.
- **Edit form ids and names.** The list's search form also has a hidden `category`. Tests for the form's
  hidden fields must read the reading pane.
- **CSS missing at run time.** Tailwind only generates classes found in templates, so scripts here toggle
  none.
- **Real notes.** Covered by "Running the app safely". Tests use the existing temporary `user.home` pattern.

**Options rejected** (more in the spec):
- One big layout commit: nothing would work until the end, and a failure would be hard to place.
- A feature switch for the old layout: two sets of templates for a one-person app.
- Rendering the folder pane once: a closed `<details>` cannot be shown by CSS, and a script-driven menu is
  one more thing that can fail.
- A committed Gradle option for the test home: useful, but not part of this feature.

**Rolling back.** Nothing is stored and the schema does not change, so any version opens the same database.
After merging, `git revert -m 1 <merge commit>` restores the old layout. Before merging, steps can be
reverted from the last one backwards. Steps 1 and 2 are worth keeping in any case. After a revert, run
`./gradlew buildTailwindCss` and commit `app.css` if it differs.

## Proof

`scripts/verify.sh` must end with `BUILD SUCCESSFUL` and `verify: OK`. `PanesIT` uses the same temporary
`user.home` setup as `ListFilterFlowIT` and resets the language after each test. "JS" means a frontend test.

| # | Test or manual check |
|---|---|
| 1 | `PanesIT.postPagesHaveFoldersListAndReadingPanes`; M1 |
| 2 | M1 |
| 3 | JS `panes.test.js` "the same filter restores the position", "a hidden list never saves"; M2 |
| 4 | JS "another filter starts at the top", "going back to an earlier filter starts at the top"; M2 |
| 5 | JS "a current row below or above is scrolled just into view", "a visible row does not move the list"; M2 |
| 6 | `PanesIT.theListPageAsksToSelectAPost` |
| 7 | JS "the first scroll key focuses the main pane", "after a click the keys are left alone"; M4 |
| 8 | `PanesIT.folderPaneShowsItsEntriesInOrder` (with and without categories, on every page) |
| 9 | `PanesIT.exactlyOneFolderIsCurrent`, `noFolderIsCurrentForAnUnknownCategoryOrOnCategoryPages` |
| 10 | `ListFilterFlowIT.deliberateViewChangesAreUnchanged` (logo, "All posts", category link) |
| 11 | `ListFilterFlowIT.writeKeepsTheFilter`; `PanesIT.writeOnACategoryPageHasNoFilter` |
| 12 | `PanesIT.rowsShowTitleDatePreviewAndCategories`; `ListFilterFlowIT.cardLinksCarryTheFilter`; `PostReadSideIT` (preview snapshots); M1 (ellipsis, two lines) |
| 13 | `PanesIT.onlyTheOpenRowIsCurrent` (post, edit form, rejected Update) |
| 14 | `PanesIT.theListHeadingNamesTheCategory` (none, known, unknown; count) |
| 15 | `ListFilterFlowIT.backToPostsReturnsToTheFilteredList`, `deliberateViewChangesAreUnchanged` (clear link) |
| 16 | `PanesIT.emptyStatesAreInTheListPane`; `LocalePersistenceIT` (existing) |
| 17 | `PostReadSideIT.legacyPostsRenderByteIdenticalToTheSnapshots`; `PanesIT.theActionBarHasEditAndDelete`; M3 |
| 18 | `ListFilterFlowIT.deleteRedirectsToTheFilteredList` (plus the "select a post" message); M3 |
| 19 | `PanesIT.aMissingPostIsA404WithAllPanes` (`/{id}`, `/edit/{id}`, filter kept); M3 |
| 20 | `PanesIT.aPostOutsideTheFilterShowsTheNotice`, `aListedPostHasNoNotice`; `ListFilterFlowIT.updateKeepsTheFilterWhenThePostNoLongerMatches` |
| 21 | `PanesIT.formsOpenBesideTheFilteredList` |
| 22 | `ListFilterFlowIT.updateRedirectsToThePost`, `publishRedirectsToTheNewPost`; `PostWriteSideIT`; `ListFilterOverHttpIT`; M3 |
| 23 | `ListFilterFlowIT.cancelReturnsToThePost`, `newPostCancelReturnsToTheFilteredList` |
| 24 | `ListFilterFlowIT.rejectedUpdateKeepsTheFilter`, `rejectedPublishKeepsTheFilter`; `PostWriteSideIT.blankContentIsRejectedOnAddAndEdit`, `blankTitleIsRejectedAndTypedContentIsKept` |
| 25 | `ListFilterFlowIT.theEditFormHasNoPreview` |
| 26 | `PanesIT.theNewPostFormTicksNoCategory` (with a category filter) |
| 27 | JS "a dirty page asks before following" (one case per link type), "a dirty page asks before a search", "Keep editing, Escape and a click outside change nothing", "Discard goes to the exact link", "Discard submits the search"; M5 |
| 28 | JS "a clean page never asks", "a change undone by hand is clean" |
| 29 | JS "date and ticked categories count", "a page re-rendered after a validation error starts dirty" (existing), "an untouched converted legacy post is not dirty" (existing), "an invalid stored date is not a change" |
| 30 | JS "a changed date opens the language dialog", existing language cases, step 2's key cases; `LanguageSwitchLinksIT`; M5 |
| 31 | JS "Cancel, external links and links in the editor never ask", "Publish and Update never ask"; M5 |
| 32 | JS "category name and description count"; `PanesIT.formsAreGuarded` (hooks on all four forms); M5 |
| 33 | M5 |
| 34 | `PanesIT.theNarrowWindowShowsTheMainPane` (`hidden lg:flex` on the other pane, top bar with name, Write and Menu); M6 |
| 35 | `PanesIT.backToPostsIsForNarrowWindowsOnly` (`lg:hidden`, filtered link); M6 |
| 36 | M6 |
| 37 | `AccentColourTest`; M1 |
| 38 | `PanesIT.categoryPagesHaveOneWidePane` (no list); `LangSwitchGuardIT` (Delete); M8 |
| 39 | `PanesIT.everyPageIsTranslated` (every page in EN and PT: no `??`, new texts and tooltips); `MessagesParityTest`; M9 |
| 40 | `PanesIT.theSkipLinkComesFirst`; JS "the skip link focuses the main pane"; M7 |
| 41 | `PanesIT.panesAreLabelledLandmarks`, `eachPageHasOneH1` |
| 42 | `IncompletePostsIT`, `PostTextServiceTest`, `LocalizedDateFormatterTest`; M11 |
| 43 | M12 |

### Manual checks in the desktop window

Follow "Running the app safely", with the 600 posts plus one long post, one old plain-text post and one with a
table. Record the results here.

**Results, 2026-12-21, Linux.** A throwaway program ran the real app window with a throwaway home and sent
mouse, wheel and key events to that window only. Nobody has used the feature by hand yet. M2, M3, M5 and M6 ran
before the last fix (scroll bars over dialogs, CSS only); the dialogs and M12 were checked again after it.

- [x] **M1 Panes:** at 1200x800 and maximised, three panes fill the window. Folders, rows and post scroll
      separately, the page never does. Search box and action bar stay. Rows are cut at one title line and two
      preview lines. Everything is blue except save (green) and delete (red outline).
      *Done.* 1200x800 and maximised (1920x1131). Colours checked on screenshots.
- [x] **M2 List position:** scroll down, then open a post, edit, Cancel, Update and switch language: the list
      does not move and does not flash at the top. Change the filter and go back: it starts at the top each
      time. Publish a post dated 2024: the list scrolls to its row.
      *Done.* With and without a category filter, a program reading the list position on every frame saw only the
      right one (about 600 readings).
- [x] **M3 Flow:** Write, Publish, Edit, Update, Delete, each with and without a filter. Open `/{id}` of a post
      in the list after deleting it with `curl -X DELETE $B/api/{id}`: "Post not found", and the list works.
      *Done.* Without a filter, and with a search plus a category.
- [x] **M4 Keys:** open a post and press Page Down without clicking: the post scrolls. On the start page the
      list scrolls. Click an empty part of the list on a post page: the keys scroll the list.
      *Done, with a substitute for the last part, accepted by the user on 2026-12-21.* Post and start page: done. The last part cannot be done as
      written: a list long enough to
      scroll has no empty part, because its rows are links that touch each other. Checked instead: after pressing the
      mouse on a row and releasing it elsewhere, Page Down scrolls the list and not the post.
- [x] **M5 Unsaved changes:** change the title, then the content, date and categories in turn. Try every link of
      criterion 27, the search and the language switch. In each dialog use Keep editing, **Escape**, a click
      outside and Discard. Cancel, Publish, Update and closing the window never ask. Repeat on both
      category forms.
      *Done.* Each of the four changes on the edit form with every link, the search and the language switch; the
      new-post form with a row and the search; both category forms with every link they have.
- [x] **M6 Narrow:** at 1024 px of page width, 960 and 640x480: one pane under 1024, Menu opens and scrolls,
      "Back to posts" returns to the same position. The whole toolbar is reachable, also with the cursor in a
      table. Nothing scrolls sideways. Widen the window with a post open: the list appears in place.
      *Done.* At 1024, 1023, 960 and 640x480, on nine pages each.
- [x] **M7 Tab order:** the first Tab shows "Skip to content", and Enter moves to the main pane. Rows, folders
      and buttons show the focus. Tab stays inside an open dialog.
      *Done.*
- [x] **M8 Categories:** list, page, new, edit and delete.
      *Done.*
- [x] **M9 Portuguese:** repeat M1 and one dialog in PT, and check the search and clear tooltips.
      *Done.*
- [x] **M10 Links:** a web link in a post opens in the system browser, and also with a dirty form in the
      editor (Ctrl+click), without a question.
      *Done.* The post link opened in the real browser. Ctrl+click was checked with a recording program set as
      the default browser. Seen on the way: a **plain** click on a link in the editor opens it too, against
      `rich-text-editing.md`. The code involved is the same on `develop`, so it is not part of this feature.
- [x] **M11 Bad post:** with the `"soon"` post, the list, a search, that post and its edit form open.
      *Done.*
- [x] **M12 Speed:** 600 posts, `Time.java`, median at most 500 ms. After step 8 (2026-12-21, Linux, 603
      posts, before `panes.js`): **408, 403 and 412 ms** in three runs. The server's share is about 24 ms
      (`curl`, median). Final code, 604 posts: **445, 444 and 441 ms**, server
      share 26 ms.

**On Windows, still to do when available:** all of the above, with most attention to M2 and M6 (other fonts
and window borders), M4 and M7 (keys), and M10 (system browser). M12 is for the development machine only.

## Deviations
Filled in during implementation: what changed from the accepted plan and why.

**Steps 1-8:** the order of work and the acceptance criteria did not change. Details the plan left open or
that differ slightly:

- **Step 1:** `LocalizedDateFormatterTest` did not exist, so it is a new class.
- **Step 3:** `HtmlLinks` also got `hasAction`, `rowHref`, `rowTitle`, `listHeading`, `folderHref` and
  `formValue` (some of them in later steps), which the tests need.
- **Step 8, criterion 20:** the "not in the list" line is on the post page only. The edit form of such a post
  opens as usual, with no highlighted row and no line.
- **Step 8:** list rows have more padding on the right (`pr-6`). The WebView draws its scroll bar over the content
  without taking its width into account, so text ran under it.
- **Step 9:** restoring the position right after the rows is not "before the first paint" for a long list. The
  WebView paints while it parses: with 600 posts, 39 of 48 clicks showed the top of the list for about 0.15 s.
  `panes.js` therefore also has `hold()` (`SmboxPanes.holdList()`, called before the first row), which gives the
  list the height it needs and scrolls it, and `restore()` removes that height again. After this, 0 of 48
  clicks did. Holding back the whole page instead was tried and rejected: the window went blank on 2 of 3 clicks.
- **Step 9, tests:** `PanesIT` checks that the position is set while the page is parsed
  (`theListPositionIsSetWhileThePageIsParsed`), and `panes.test.js` has two more cases for `hold()`.
- **Step 12, fix:** the WebView paints the panes' scroll bars on top of an open dialog, over its text. A rule in
  `input.css` hides the overflow of the panes while a dialog is open. Scroll positions are kept.
- **Step 11:** `rest-api.md` also had two "unverified" notes that turned out wrong (`GET` and `POST /api` do reach
  the REST API), so they were corrected. Two known issues were added to the baseline: fonts and icons
  that may not load in the WebView (cause not proven), and the undefined order of category chips.
  The `event.key` line was added to "Things agents get wrong" afterwards, once the user agreed.
