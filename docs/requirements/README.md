# Smbox requirements

This folder holds Smbox's requirements, one file per feature area. The "current behaviour" documents
are **retroactive**: they describe what the app does today (as read from the code in November 2026),
including its quirks. Planned features have their own files and are summarised in a "Planned change"
section of each affected area. New feature requirements should be added here as `<short-kebab-name>.md`
using the same structure (Problem / goal, User stories, Acceptance criteria, Out of scope, Open questions)
and linked from this index.

## Current behaviour (retroactive)

| Area | File | Summary |
|---|---|---|
| Posts | [posts.md](posts.md) | Create, list, view, edit and delete notes. Today's date and a "Brainstorm dd/MM/yyyy" title are pre-filled. |
| Categories | [categories.md](categories.md) | Category CRUD, many-to-many assignment to posts, sidebar on every page. |
| Search and filtering | [search-and-filtering.md](search-and-filtering.md) | Case-insensitive text/date search plus a category filter, applied in memory, newest first. |
| Internationalization | [internationalization.md](internationalization.md) | English/Portuguese (pt-BR) UI, `?lang=` switch, `smbox-locale` cookie, localised long dates. |
| Desktop shell | [desktop-shell.md](desktop-shell.md) | JavaFX window, single instance, window preferences, local-only server, data folder, installers. |
| REST API | [rest-api.md](rest-api.md) | Automatic JSON API at `/api` and `/categories`, and the path overlap with the HTML pages. |
| Data and persistence | [data-and-persistence.md](data-and-persistence.md) | SQLite file, automatic schema update, no migrations, backup-before-change rule. |

## Planned features

| Feature | File | Status | Affects |
|---|---|---|---|
| Rich text editing with language-aware spell checking | [rich-text-editing.md](rich-text-editing.md) | **Confirmed by the user, ready for smbox-architect** | Posts, search, i18n, desktop shell, data, REST API |

Summary: rich content editor (headings, emphasis, strikethrough, highlight, lists, checklists, tables,
links, code, quotes). Spell checking of title and content in the app's language only (English or pt-BR),
with underlines, suggestions, ignore and per-language personal dictionaries. Lazy conversion of old
plain-text posts. Visible-text preview and search. Sanitised rendering. Links open in the system browser.
In-page warning before a language switch discards unsaved changes. Fully offline on Linux and Windows.

## Cross-cutting issues worth checking first

These are the most user-visible findings from the review. Details are in the linked files.

1. **Delete may not work in the desktop window** ([posts.md](posts.md), [categories.md](categories.md)). Delete uses a JavaScript `confirm()`, and the JavaFX WebView has no confirm handler registered. Needs a manual check in the running app. The rich text feature avoids native JS dialogs for the same reason.
2. **Language choice probably resets on restart** ([internationalization.md](internationalization.md)). Session cookie plus in-memory WebView cookies. **This blocks the rich text feature's rule that spell checking follows the last chosen language.**
3. **Maximised window loses its normal size** ([desktop-shell.md](desktop-shell.md)).
4. **Deleting a category used by posts** is not handled explicitly ([categories.md](categories.md)).
5. **REST paths collide with HTML pages** ([rest-api.md](rest-api.md)). `/categories` is shared, and `/{id}` probably shadows `/api`.

## Test coverage today

Only two automated tests exist: `SmboxPathsTest` (data folder creation and the JDBC URL) and
`SingleInstanceTest` (a second lock attempt fails). None of the web behaviour in these documents is
covered by automated tests yet. `AGENTS.md` still says "No existing tests present", which is out of date.
