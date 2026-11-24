# Data and persistence rules

> Retroactive requirement: describes behaviour as implemented today (verified against the code, not run). A confirmed planned change to how post content is stored, and new personal dictionary data, are summarised at the end; see [rich-text-editing.md](rich-text-editing.md).

## Problem / goal

The user's notes are the only thing of value in Smbox. They must be stored locally in a single file
that survives upgrades, and must never be lost through development or maintenance work.

## User stories

- As a user, I want all my notes stored in one local file in my home folder, so that they stay private and I can back them up by copying it.
- As a user, I want upgrading Smbox to keep my existing notes, so that I never lose data on an update.
- As a user, I want the app to create its storage automatically on first launch, so that there is nothing to set up.
- As the maintainer, I want a firm rule that the database is backed up before any manual change, so that a mistake can always be undone.

## Acceptance criteria

### Storage

- Given a first launch, then `~/smbox/data/smbox.db` (SQLite) is created automatically with the tables for posts, categories and the post-category links.
- Given an existing database, when a newer version of the app starts, then existing tables and data are kept. New tables and columns needed by the new version are added automatically.
- The database is used by one app process at a time, enforced by the single-instance lock (see [desktop-shell.md](desktop-shell.md)).
- Data stored per post: id, date (text `YYYY-MM-DD`), subject, content (unlimited text, currently plain text) and its categories. Per category: id, name and description.
- Post dates are stored as text in `YYYY-MM-DD` form. Sorting and date search rely on that text form.

### Schema evolution (as built)

- The schema is kept up to date by Hibernate's automatic "update" mode. This setting must stay on: without it a fresh database would get no tables.
- Automatic update only adds. Renaming or removing a table or column, or changing a column's type, requires a manual change to `~/smbox/data/smbox.db`. There are no migration scripts.

### Maintenance rule: protect the database

- Never delete `~/smbox/data/smbox.db` or delete its data.
- Given any change to the database outside normal app use (manual SQL, schema edits), then first copy it to a timestamped backup next to it, e.g. `smbox.db.bak-YYYYMMDD-HHMMSS`.
- When the change has been applied, then validate it. If validation fails, restore the backup over the database. If it passes, keep the change and leave the backup in place.
- Tests and tools must never touch the real `~/smbox`: they redirect the home folder to a temporary folder (as `SmboxPathsTest` and `SingleInstanceTest` do).

## Out of scope

- Sync, cloud storage or multi-device use.
- In-app backup, export or import.
- Encryption of the database.

## Known issues / gaps

- **No migrations:** there is no versioned migration mechanism. Destructive or renaming changes are manual and risky, hence the backup rule.
- **No in-app backup or export:** the user must copy `smbox.db` by hand while the app is closed.
- Dates are stored as text rather than a real date type, so nothing guarantees they are valid. A bad value (possible via the REST API) breaks date display.
- SQLite foreign keys are typically not enforced by the JDBC driver, so deleting a category used by posts can leave orphan link rows (see [categories.md](categories.md)).
- The post repository uses `Integer` as its ID type while IDs are `Long` (see [rest-api.md](rest-api.md)).
- All posts are loaded into memory for listing, search and filtering (see [search-and-filtering.md](search-and-filtering.md)).
- The database location is fixed and cannot be changed by the user.
- Content is stored as-is with no sanitising. Today this is harmless because it is always displayed as plain text, but it matters once content is rendered as rich text.

## Planned change: rich content storage and personal dictionaries (confirmed)

See [rich-text-editing.md](rich-text-editing.md). Data requirements it adds:

### Post content: lazy conversion

- Post content will hold formatted text (headings, emphasis, lists, checklists with their checked state, tables, highlight, links, code, quotes). The storage format (e.g. sanitised HTML or Markdown) is a design decision for smbox-architect.
- **No bulk conversion.** Upgrading does not change any existing post's content.
- The stored data must make clear, per post, whether content is **old plain text** or **new formatted content**. Every post saved before the upgrade counts as plain text.
- An old post becomes formatted only when the user edits it and clicks "Update". Its visible text and line breaks are kept. Cancelling leaves it plain and unchanged.
- Because schema updates are add-only, a new column (e.g. a format marker) can be added automatically, but renaming or replacing the content column cannot. That would need manual SQL under the backup rule above.
- Any manual database change for this feature follows the maintenance rule: timestamped backup first, validate (same number of posts, no post's visible text lost), restore if validation fails, never delete data.
- Opening an older database with the new version must work without manual steps by the user.

### Personal dictionaries (new user data)

- "Add to my dictionary" stores words in a **personal word list per language** (one for English, one for pt-BR).
- The lists live under `~/smbox/`, resolved through the app's single source of file locations (like the database, lock, log and window preferences). They are not stored in the install folder.
- They **survive restarts and upgrades**. The app never deletes, resets or overwrites them. A missing or unreadable list must not crash the app or be overwritten.
- They follow the same "never delete user data" spirit as the database. Tests must use a temporary home folder.

## Open questions

- Should the app offer a one-click backup/export (e.g. copy `smbox.db` and the personal word lists with a timestamp)?
- Should the app take an automatic backup before starting a new version that may change the schema? *More relevant now that a format marker will probably be added.*
