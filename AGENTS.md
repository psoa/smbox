# Smbox - AI Agent Guide

This is the tool-neutral guide for every coding agent working on Smbox (Claude Code, Grok, Codex, others)
and for humans. Claude Code also reads `CLAUDE.md`, which summarises the same rules; when the two
disagree, fix both.

## Project Overview
**Smbox** is a personal brainstorming notes desktop application (Spring Boot 3.5.16 + Thymeleaf + SQLite inside a JavaFX WebView, Java 25). It provides CRUD operations for managing dated posts with rich text (Markdown) content, categories and full-text search, in English and Brazilian Portuguese, and runs offline on Linux and Windows.

## How to work in this repository (read first)

Smbox follows the AI-native SDLC playbook (https://claude.com/resources/articles/the-ai-native-sdlc-playbook).
The full process is in `docs/process/README.md`. Summary:

```
idea → intent.md (Plan) → spec.md (Design) → plan.md (Build) → code + tests → PR review (Deploy) → merge
```

1. **Artifacts.** Each feature has `docs/features/<short-kebab-name>/` with `intent.md`, `spec.md`
   and `plan.md`, copied from `docs/process/templates/`. `docs/features/README.md` is the index.
   `docs/requirements/` is the baseline of what the app does today. Update it when a feature ships.
2. **Gates.** Each artifact has a `Status:` line. Only the user sets `accepted`. Do not start a stage
   until the previous artifact is accepted. **Never implement without an accepted `plan.md`.**
   Small one-file fixes with no new behaviour may use a few-line plan in the PR description.
3. **Keep the plan true.** If the code departs from `plan.md`, update it (including "Deviations")
   in the same commit.
4. **Bug fixes are failing-test-first.** Commit a test that reproduces the bug, run
   `scripts/test-lock.sh on`, and fix production code only. Do not edit `src/test/` while
   `.smbox-test-lock` exists. Run `scripts/test-lock.sh off` at the end.
5. **Branches.** Agents use `feature/<name>` or `fix/<name>` from `develop` and push to or merge into
   `main`/`develop` only when the user asks. This is a one-person project, so the user needs no
   approval to merge or push to `main`. Review is optional. When it is done, it follows `REVIEW.md` and
   comes from a different session than the author.
6. **Policies** in `docs/policies/` apply to every change: `i18n.md`, `database.md`,
   `desktop-webview.md`. Read the ones your change touches before you start.
7. **Done means verified.** Run `scripts/verify.sh` and show the result. A healthy run ends with
   `BUILD SUCCESSFUL` and `verify: OK`.
8. **Never delete or overwrite `~/smbox/data/smbox.db` or its backups.** Back up before any write
   outside normal app use (`docs/policies/database.md`).

### Roles
Pick the role that matches your task and follow its card. The cards are plain Markdown in
`.claude/agents/`. Claude Code runs them as subagents, and other tools can read them as instructions.

| Role | Card | Produces |
|---|---|---|
| Business analyst | `.claude/agents/smbox-business-analyst.md` | `intent.md` |
| Architect | `.claude/agents/smbox-architect.md` | `spec.md`, `plan.md` |
| Developer | `.claude/agents/smbox-developer.md` | Code following the accepted plan |
| Tester | `.claude/agents/smbox-tester.md` | Tests, acceptance-criteria evidence, failing tests for bugs |
| Reviewer | `.claude/agents/smbox-reviewer.md` | Review against `REVIEW.md` |

### Guardrails
- Git hooks for any tool: `git config core.hooksPath .githooks` (once per clone). `pre-commit` checks
  i18n parity and refuses database files. `pre-push` runs `scripts/verify.sh`.
- CI: `.github/workflows/ci.yml` runs `scripts/verify.sh` on every PR and checks that generated
  files are up to date.
- Claude Code only: hooks in `.claude/settings.json` (DB protection, generated-file protection, test
  lock, i18n check). Other tools must follow the same rules by hand.

### Things agents get wrong
Add a line here when the same mistake happens twice, and keep `CLAUDE.md` in sync.
- Using `alert`/`confirm`/`prompt` in page JS. They do nothing in the JavaFX WebView. Use `dialog.js`.
- Adding a Tailwind class only in Java or JS, where it is not generated. Put it in a template and run
  `./gradlew buildTailwindCss`.
- Adding a message key to only one properties file. Add it to both in the same commit, with real pt-BR text.
- Hand-editing `app.css`, `editor.bundle.js` or `THIRD-PARTY-NOTICES.txt`. Rebuild them instead.
- Starting Spring in a test without `@TempDir` for `user.home`, which touches the real `~/smbox`.
- Checking only `event.key` in page JS. It is always empty in the JavaFX WebView. Check `event.keyCode` too,
  and test with an empty `key`: the frontend tests do not catch it otherwise.
- Trusting this file over the code when they disagree. Check the code, then fix the doc.

## Architecture & Key Components

### MVC Structure
- **Controller**: `PostController` (package `br.com.psoa.smbox`) - handles all HTTP requests/responses
  - CRUD endpoints: `/` (redirects to `/posts`), `/posts` (list), `/add` (form), `/{id}` (show), `/edit/{id}` (edit form), `/edit` (POST update), `/delete/{id}`
  - Filtering via `?search=` (text) and `?category=` (category ID) query parameters (server-side Java Streams)
  - `fillList` fills the list model for every handler that renders a page, because the list is shown beside every post page; a missing post renders `not-found.html` with status 404
  - `ListFilter` validates `search`/`category` (an invalid category is ignored) and builds every filtered link and redirect, so the filter travels list → post → edit → post
- **Controller**: `CategoryController` (package `br.com.psoa.smbox`) - full CRUD for categories
  - Endpoints: `/categories` (list), `/categories/{id}` (show), `/categories/add`, `/categories/edit/{id}`, `/categories/edit` (POST), `/categories/delete/{id}`
- **ControllerAdvice**: `GlobalModelAttributes` - injects `sidebarCategories` (all categories) and `langLinks` (`LanguageLinks`: EN/PT links for the current page with the list filter) into every view's model
- **Model**: `Post` (package `br.com.psoa.smbox.model`) - JPA entity with `@Entity` and `@Table(name="post")`
  - Fields: `id` (Long, `post_id`), `date` (String, `post_date`, YYYY-MM-DD), `subject` (`post_subject`), `content` (TEXT, `post_content`), `contentFormat` (`ContentFormat`, nullable `post_content_format`: NULL/`PLAIN` = legacy plain text, `MARKDOWN` = rich text), `categories` (Set<Category>, many-to-many via `post_category` join table)
- **Content** (package `br.com.psoa.smbox.content`): `MarkdownService` (commonmark-java + `HighlightExtension`, then `SafeHtmlPolicy` sanitising), `VisibleTextExtractor`/`PostTextService` (preview and search text), `PlainTextToMarkdown` (lazy conversion of legacy posts). Design: `docs/design/rich-text-editor.md`
- **Desktop** (package `br.com.psoa.smbox.desktop`): `DesktopController` (`POST /desktop/open-link`), `ExternalLinkOpener`/`HostServicesLinkOpener` (system browser), `NavigationPolicy` (keeps the WebView on 127.0.0.1)
- **Settings/locale**: `AppSettings` (`~/smbox/settings.properties`), `FileLocaleResolver` (persists `?lang=` across restarts), `WebMvcConfig`
- **Model**: `Category` (package `br.com.psoa.smbox.model`) - JPA entity with `@Entity` and `@Table(name="category")`
  - Fields: `id` (Long, `category_id`), `name` (`category_name`), `description` (`category_description`), `posts` (Set<Post>, mapped-by side, `@JsonIgnore`)
- **Repository**: `PostRepository` - Spring Data JPA interface with `@RepositoryRestResource`
  - Exposes REST API at `/api/` endpoint automatically
  - IDs are `Long` (`JpaRepository<Post, Long>`); uses the inherited `findById`/`deleteById`
- **Repository**: `CategoryRepository` - exposes REST API at `/categories/` endpoint
  - `@RepositoryRestResource(collectionResourceRel = "categories", path = "categories")`

### Database Layer
- **Database**: SQLite at `${user.home}/smbox/data/smbox.db` (created on first launch)
- **ORM**: Hibernate 6.6 with SQLite dialect
- **Configuration**: `application.properties` sets datasource URL, `ddl-auto=update`, localhost bind, and file logging
- **Desktop**: `SmboxLauncher` starts JavaFX; `SmboxApplication` embeds Tomcat on `127.0.0.1` with an ephemeral port and loads the UI in a `WebView`. Single-instance lock: `${user.home}/smbox/smbox.lock`.

### UI & Templates
- **Template Engine**: Thymeleaf with layout fragment pattern (`th:fragment="layout (content, pageTitle)"`)
- **Base Layout**: `layout.html` - full-height panes: folder pane (`fragments/folders.html`), post list (`fragments/post-list.html`, on post pages only) and reading pane. Below `lg` (1024 px) one pane, with a top bar and a "Menu" that repeats the folders (so no `id` in `folders.html`)
- **Page scripts**: `panes.js` (list position, scroll keys), `lang-guard.js` (asks before unsaved changes are lost), `dialog.js` (in-page dialogs)
- **Hooks**: tests and scripts find elements by `data-*` attributes (`data-pane`, `data-action`, `data-post-row`, `data-folder`, `data-guard-form`), never by style classes
- **CSS System**: Local Tailwind CLI build (`static/css/app.css`) + self-hosted FontAwesome 6.0.0 and Inter/Merriweather
  - `tailwind.config.js` maps `font-sans` → Inter, `font-serif` → Merriweather
  - Accent color: `blue-600` (hover `blue-700`, focus `blue-500`, selection `blue-50`/`blue-100`); success actions: `emerald-600`; destructive: `red-600` outline
- **Key Templates**:
  - `list.html` - the list and an empty reading pane; search box and rows are in `fragments/post-list.html`; client-side no-JS filtering is absent — all filtering is Java Streams in controller
  - `show.html` - the list and a single post with edit/delete links
  - `add.html` / `edit.html` - the list and a form with category checkbox list (`allCategories` model attribute, `categoryIds` request param)
  - `categories/` directory mirrors the same pattern for Category CRUD

## Critical Development Workflows

### Build & Run
```bash
# Development (opens the JavaFX window)
./gradlew bootRun

# Full verification (i18n parity + JUnit + editor JS tests) - run before saying "done"
scripts/verify.sh

# Run tests
./gradlew test                                   # JUnit 5
./gradlew test --tests br.com.psoa.smbox.SmboxPathsTest
./gradlew check                                  # test + testEditorJs (frontend node --test)

# Rebuild generated assets (also run on processResources; first run needs network)
./gradlew buildTailwindCss buildEditorJs

# Native installers (must be built on the target OS)
./gradlew jpackageLinux
./gradlew jpackageWindows
```

### Database Setup
Not required. First launch creates `${user.home}/smbox/data/smbox.db` and applies Hibernate `ddl-auto=update`. Logs: `${user.home}/smbox/smbox.log`.

### Testing
- Test framework: JUnit 5 (Spring Boot Test starter), tests under `src/test/java/br/com/psoa/smbox/`
  (unit tests, `*IT` MockMvc integration tests, legacy snapshots in `src/test/resources/snapshots/`).
- Frontend tests: `src/main/frontend/test/` (`node --test` + happy-dom), run by `./gradlew testEditorJs`.
- Tests that start Spring override `user.home` with `@TempDir` and use a temp SQLite file. They never touch the real `~/smbox`.
- `@Tag("benchmark")` tests are excluded from `test`. Run them with `./gradlew benchmark`.
- `MessagesParityTest` enforces identical keys in both message files.

## Project-Specific Patterns & Conventions

### Date Handling
- **Database storage**: String format `yyyy-MM-dd`
- **Display format**: Also `yyyy-MM-dd` for search functionality
- **Post creation**: Auto-populated with current date in controller (`SimpleDateFormat("yyyy-MM-dd")`)
- **Subject default**: Auto-generated as `"Brainstorm dd/MM/yyyy"` when creating new post

### Form Processing Pattern
- GET endpoint returns form view with model attribute (e.g., `@GetMapping("/add")`)
- POST endpoint receives `@ModelAttribute("post")` with `BindingResult` for validation
- Uses `postRepository.save(post)` for both INSERT and UPDATE (JPA handles UPSERT via `id`)
- Edit POST submits to `/edit` (not `/edit/{id}`) — `id` is carried in the model attribute
- Category assignment resolved in controller: `categoryRepository.findAllById(categoryIds)` → `post.setCategories(...)`
- After a successful save, redirects to the post (`/{id}` with the list filter) or to `/categories`; Delete redirects to `/posts` with the filter

### Search & Filtering Implementation
- Executed server-side via Java Streams on full result set (not database query, not browser JS)
- Text search (`?search=`): `.toLowerCase().contains()` on subject and content; `.contains()` on date string
- Category filter (`?category=`): matches any category in `post.getCategories()` by ID
- Fetches all posts with `Sort.by("date").descending()` then applies both filters in sequence
- `selectedCategory` and `search` added to model for template state preservation
- **Performance consideration**: May become slow with large post counts

### REST API
- `PostRepository` enabled via `@RepositoryRestResource(collectionResourceRel = "api", path = "api")` → `/api/`
- `CategoryRepository` enabled via `@RepositoryRestResource(collectionResourceRel = "categories", path = "categories")` → `/categories/`
- Uses auto-generated HAL links

## Important Implementation Notes

### UI Design System
- Three panes that scroll on their own; the page never scrolls. One pane below the `lg` breakpoint
- Folder pane `w-56`/`xl:w-64`, list pane 320 px (384 px from `xl`), reading pane the rest, with text up to 896 px wide
- Serif font (`Merriweather`) for titles/content, sans-serif (`Inter`) for UI elements
- Tailwind utility classes, plus a few custom classes in `src/main/tailwind/input.css`: `.prose-content` (legacy plain text, `white-space: pre-wrap`) and `.md-content` (rendered Markdown)

### External Dependencies
- OpenJFX 25 (classpath, OS classifier: linux / linux-aarch64 / win / win-aarch64)
- Tailwind CLI (downloaded at build time) + vendored FontAwesome / Inter / Merriweather

## When Modifying This Codebase

1. **Add new Post fields**: Update `Post.java` model (add column mapping), the post templates (`add.html`, `edit.html`, `show.html`, `fragments/post-list.html`), and `PostTextService.matches` if it should be searchable
2. **Add new endpoints**: Follow `@GetMapping`/`@PostMapping` pattern in the relevant controller, create corresponding Thymeleaf template under `src/main/resources/templates/`
3. **Modify search**: Edit the stream filter in `PostController.fillList` or `PostTextService.matches` — consider database query optimization for large datasets
4. **Change styling**: Use Tailwind utility classes directly in templates; adjust panes in `layout.html` and `fragments/`
5. **Add validation**: Implement in `BindingResult` check or use `@Valid` + annotations on model (`Post.java` / `Category.java`)
6. **Database migrations**: new columns/tables are applied via `spring.jpa.hibernate.ddl-auto=update`; destructive changes still need manual SQL against `${user.home}/smbox/data/smbox.db`
7. **Add categories to a new entity**: Follow the `Post`↔`Category` many-to-many pattern — owning side on `Post`, `@JsonIgnore` on the inverse side
