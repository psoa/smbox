# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

**Smbox** is a personal brainstorming notes **desktop** app: Spring Boot 3.5.16 + Thymeleaf + SQLite, shown in a JavaFX WebView. Single-module Gradle project (Java 25 toolchain, OpenJFX 25). Runs on Linux and Windows. `AGENTS.md` is the tool-neutral guide (shared with other agents such as Grok) and has a longer per-class reference.

## Workflow (AI-native SDLC)

Every change follows `docs/process/README.md`: **intent.md → spec.md → plan.md → code + tests → PR review → merge**, one folder per feature in `docs/features/<name>/` (templates in `docs/process/templates/`). The rules that matter most:

- **Nothing is implemented without a `plan.md` whose `Status:` is `accepted`.** Only the user sets `accepted`. Small one-file fixes may use a few-line plan in the PR description.
- If the implementation departs from `plan.md`, update it **in the same commit**.
- Bug fixes go failing-test-first: commit the test, `scripts/test-lock.sh on`, fix production code only.
- Work on `feature/<name>` / `fix/<name>` branches from `develop`; push to or merge into `main`/`develop` only when the user asks. Solo project: the user needs no approval to go to `main`; review (`REVIEW.md`, `/smbox-review`) is optional and never done by the authoring session.
- Policies every change must follow: `docs/policies/` (i18n, database, desktop-webview). `docs/requirements/` is the baseline of current behaviour; update it when a feature ships.

Slash commands: `/smbox-intent`, `/smbox-spec`, `/smbox-plan`, `/smbox-bugfix`, `/smbox-review`. Subagents in `.claude/agents/`: business-analyst (intent), architect (spec + plan), developer, tester, reviewer. Hooks in `.claude/settings.json` protect the DB, generated files and locked tests, and check i18n after message-file edits.

## Verification (required before saying "done")

```bash
scripts/verify.sh      # i18n key parity + ./gradlew check (JUnit + editor JS tests); exits non-zero on failure
```

A healthy run ends with `BUILD SUCCESSFUL` and `verify: OK`. Show the output. Use `./gradlew test --tests ...` while iterating, `scripts/verify.sh` at the end.

## Commands

```bash
./gradlew bootRun                                   # opens the JavaFX window (devtools hot reload)
./gradlew test                                      # JUnit 5
./gradlew check                                     # test + testEditorJs (frontend node --test)
./gradlew buildEditorJs                             # rebuild static/js/editor.bundle.js (also runs on processResources)
./gradlew test --tests br.com.psoa.smbox.SmboxPathsTest   # single test class (append .methodName for one method)
./gradlew buildTailwindCss                          # rebuild static/css/app.css (also runs on processResources)
./gradlew exportJar [-PexportDir=<path>]            # bootJar copied to ~/app/smbox/smbox.jar by default
./gradlew jpackageLinux                             # .deb → build/jpackage/ (Linux only)
./gradlew jpackageWindows                           # .msi → build/jpackage/ (Windows only; no cross-compiling)
```

The first build downloads the Tailwind CLI (v3.4.19) from GitHub into `build/tailwindcli/`, so it needs network access.

## Desktop shell (how startup works)

1. `SmboxLauncher.main` is the JVM entry point (`springBoot.mainClass`). It **must not** extend `javafx.application.Application`, or `bootRun` fails with "JavaFX runtime components are missing". It creates `~/smbox/data/`, then takes an exclusive file lock (`SingleInstance`, `~/smbox/smbox.lock`). If the lock is already held, it launches `AlreadyRunningApp` (a dialog) and exits.
2. `SmboxApplication` is both the `@SpringBootApplication` and the JavaFX `Application`. `init()` starts Spring on `127.0.0.1` with `server.port=0` (ephemeral) and overrides `spring.datasource.url` with `SmboxPaths.jdbcUrl()`, which uses forward slashes so Windows paths work. An `ApplicationReadyEvent` listener completes a future with the real port, and `start()` loads `http://127.0.0.1:<port>/` into a `WebView`.
3. `WindowPrefs` saves and restores the window size and position in `~/smbox/window.properties`. `stop()` closes the Spring context.

`SmboxPaths` is the single source of truth for `~/smbox/...` locations: the DB at `data/smbox.db`, plus the lock file, log file and window prefs. The tests override `user.home` with a `@TempDir`, so follow that pattern for anything touching these paths.

JavaFX is bundled as ordinary classpath jars (classifier chosen from the **build host's** OS and arch), not via the module path or jlink, so Spring Boot's `JarLauncher` works unchanged. jpackage uses the toolchain JDK as `--runtime-image` because Temurin 25 ships without `jmods/`.

## Web app (MVC)

- `PostController`: `/` redirects to `/posts`. Also handles `/add`, `/{id}`, `/edit/{id}`, `/delete/{id}`. The edit form POSTs to `/edit` (the id travels in the model attribute). Publish and Update redirect to the post, and a missing post renders `not-found.html` with status 404. Every handler that renders a page calls `fillList`, because the list is shown beside every post page. Search (`?search=`) and category filtering (`?category=`) run there **in memory** with Java Streams over every post, sorted by date descending, not in SQL. `ListFilter` validates `search`/`category` and builds every filtered link and redirect; `LanguageLinks` (from `GlobalModelAttributes`) builds the EN/PT links for the current page.
- `CategoryController` follows the same pattern under `/categories/...`. Posts and categories are many-to-many through the `post_category` join table. The owning side is `Post.categories`; `Category.posts` is `mappedBy` + `@JsonIgnore`. Forms send the checked categories as `categoryIds`, and the controller resolves them with `categoryRepository.findAllById`.
- `GlobalModelAttributes` (`@ControllerAdvice`) adds `sidebarCategories` and `langLinks` to every model, because `layout.html` renders the folder pane and the language switcher on every page.
- Spring Data REST: `PostRepository` is exposed at `/api`, and `CategoryRepository` at `/categories`, which is the same path as the MVC controller.
- Save and update both call `repository.save(...)`. JPA decides between insert and update based on whether `id` is set.

### Persistence

- `Post.date` is a `String` in `yyyy-MM-dd` (search matches against this string). A new post defaults to today's date and the subject `"Brainstorm dd/MM/yyyy"`.
- **Rule: never delete the database file (`~/smbox/data/smbox.db`) or delete its data.** Before any change to it (manual SQL, schema edits, anything that writes to it outside normal app use), copy it to a timestamped backup next to it, e.g. `smbox.db.bak-YYYYMMDD-HHMMSS`. Then apply the change and validate it. If validation fails, restore the backup over the DB. If it passes, keep the change and leave the backup in place as a safety copy.
- There are no migrations. The schema is managed by `spring.jpa.hibernate.ddl-auto=update`, which must stay set: Spring Boot treats SQLite as a non-embedded DB and defaults to `none`, so a fresh DB would get no tables. `update` only adds tables and columns. Renames and drops need manual SQL against `~/smbox/data/smbox.db`.

### i18n

- All UI strings are message keys (`#{...}`) in `messages.properties` (English) and `messages_pt.properties`. Add new keys to **both** files.
- The locale is switched with `?lang=xx` (`LocaleChangeInterceptor`) and saved by `FileLocaleResolver` in `~/smbox/settings.properties` (via `AppSettings`), because the WebView's cookies only live in memory. The default is English; never fall back to the OS language.
- Templates format dates with the `localizedDateFormatter` bean (`LocalizedDateFormatter.formatIsoDate(isoDate, locale)`).

## UI conventions

- Templates in `src/main/resources/templates/` wrap their content in `layout.html` via `th:fragment="layout (content, pageTitle)"`. The layout is full height and the page never scrolls, only the panes do: folder pane (`fragments/folders.html`), post list (`fragments/post-list.html`, on post pages only) and the reading pane. Below `lg` (1024 px) one pane is shown, with a top bar and a "Menu" that repeats the folders, so nothing in `folders.html` may have an `id`.
- Tests and scripts find elements by `data-*` hooks (`data-pane`, `data-action`, `data-post-row`, `data-folder`, `data-guard-form`...), never by style classes. `panes.js` keeps the list position, and `lang-guard.js` asks before unsaved changes are lost.
- Tailwind source is `src/main/tailwind/input.css`. It scans `templates/**/*.html`, so a class that appears only in Java code won't be generated. The generated `static/css/app.css` is committed. `font-sans` = Inter (UI), `font-serif` = Merriweather (titles/content). FontAwesome 6.0.0 and the fonts are self-hosted under `static/`, so the app makes no CDN calls.
- Accent color is `blue-600` (hover `blue-700`, focus `blue-500`, selection `blue-50`/`blue-100`), success actions (save/publish) use `emerald-600`, and destructive actions use a `red-600` outline.

## Things Claude gets wrong

Add a line here when the same mistake happens twice (keep `AGENTS.md` in sync).

- Using `alert`/`confirm`/`prompt` in page JS: they don't work in the JavaFX WebView. Use the `dialog.js` fragment.
- Adding a Tailwind class only in Java or JS: it isn't generated. Put it in a template and run `buildTailwindCss`.
- Adding a message key to one properties file only. Both, same commit, real pt-BR text.
- Hand-editing `app.css`, `editor.bundle.js` or `THIRD-PARTY-NOTICES.txt` instead of rebuilding them.
- Tests that start Spring without `@TempDir` for `user.home`: they would touch the real `~/smbox`.
- Checking only `event.key` in page JS: it is always empty in the JavaFX WebView. Check `event.keyCode` too, and test with an empty `key`.
- Trusting `AGENTS.md`/docs over the code when they disagree: check the code, then fix the doc.
