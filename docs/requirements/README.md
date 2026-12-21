# Smbox requirements

This folder holds Smbox's requirements, one file per feature area. The "current behaviour" documents
are **retroactive**: they describe what the app does today (as read from the code in November 2026),
including its quirks. Planned features have their own files and are summarised in a "Planned change"
section of each affected area.

**New features no longer start here.** They follow [the process](../process/README.md): one folder per
feature in [`docs/features/`](../features/README.md) with `intent.md` → `spec.md` → `plan.md`. This folder
is the **baseline**: when a feature ships, its PR updates the affected area files below so they keep
describing what the app does today.

## Current behaviour (retroactive)

| Area | File | Summary |
|---|---|---|
| Posts | [posts.md](posts.md) | Create, list, view, edit and delete notes. Today's date and a "Brainstorm dd/MM/yyyy" title are pre-filled. |
| Categories | [categories.md](categories.md) | Category CRUD, many-to-many assignment to posts, folder pane on every page. |
| Search and filtering | [search-and-filtering.md](search-and-filtering.md) | Case-insensitive text/date search plus a category filter, applied in memory, newest first. |
| Internationalization | [internationalization.md](internationalization.md) | English/Portuguese (pt-BR) UI, `?lang=` switch kept on the current page, choice stored in `~/smbox/settings.properties`, localised long dates. |
| Desktop shell | [desktop-shell.md](desktop-shell.md) | JavaFX window, folder/list/reading panes, single instance, window preferences, local-only server, data folder, installers. |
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

1. ~~**Delete may not work in the desktop window**~~ Resolved: Delete uses an in-page dialog instead of `confirm()` ([posts.md](posts.md), [categories.md](categories.md)).
2. ~~**Language choice probably resets on restart**~~ Resolved: the choice is stored in `~/smbox/settings.properties` by `FileLocaleResolver` and survives restarts ([internationalization.md](internationalization.md)).
3. **Maximised window loses its normal size** ([desktop-shell.md](desktop-shell.md)).
4. **Deleting a category used by posts** is not handled explicitly ([categories.md](categories.md)).
5. **REST paths collide with HTML pages** ([rest-api.md](rest-api.md)). `/categories` is shared. `/api` is not affected.
6. ~~**Icons and app fonts may not load in the desktop window**~~ Resolved: the WebView cannot load WOFF2, so the fonts ship as TTF and static WOFF ([desktop-shell.md](desktop-shell.md)).
7. ~~**The order of category chips on a post is not defined**~~ Resolved: chips follow the order of the folder pane, by category id ([posts.md](posts.md)).
8. ~~**A plain click on a link in the editor asked the site twice**~~ Resolved: the click script opens it and the WebView no longer starts loading it ([desktop-shell.md](desktop-shell.md)).

## Test coverage today

Written in November 2026, before the rich text work. At that point only `SmboxPathsTest` and
`SingleInstanceTest` existed. The rich text feature has since added MockMvc integration tests (`*IT`),
content unit tests, i18n parity and frontend tests. See `src/test/` and `src/main/frontend/test/`.
