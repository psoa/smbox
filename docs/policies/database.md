# Policy: database and user data

The user's notes live in one SQLite file: `~/smbox/data/smbox.db`. Losing it means losing the notes.

## Rules

1. **Never delete the database file or its data.** That covers `rm`, `mv` over it, truncating it,
   `DELETE`/`DROP` without a backup, and pointing a test or a dev run at it.
2. **Back up before any change made outside normal app use** (manual SQL, schema edits, data fixes):
   ```bash
   cp ~/smbox/data/smbox.db ~/smbox/data/smbox.db.bak-$(date +%Y%m%d-%H%M%S)
   ```
   Then apply the change and validate it (open the app, or run a read-only query). If validation fails,
   copy the backup back over the database. If it passes, keep the change and leave the backup in place.
3. **Read-only access is fine without a backup:** `sqlite3 -readonly ~/smbox/data/smbox.db "SELECT ..."`.
4. **Schema** is managed by `spring.jpa.hibernate.ddl-auto=update`, which must stay set (Spring Boot
   treats SQLite as non-embedded and would default to `none`). `update` only adds tables and columns.
   A rename or drop needs manual SQL under rule 2, and the spec must call it out.
5. **Existing data must keep working.** New columns are nullable, or have a default that old rows get.
   Old rows must render as before (see `LegacyDatabaseUpgradeIT` and the legacy snapshots).
6. **Tests never touch the real `~/smbox`.** Override `user.home` with a JUnit `@TempDir` (see
   `SmboxPathsTest`) and point `spring.datasource.url` at a temp SQLite file in any test that starts
   Spring.
7. **Every `~/smbox/...` path goes through `SmboxPaths`.**
8. **Never commit a database** (`*.db`, `*.db.bak-*`, `*.sqlite`).

## How it is checked

- Claude Code hook `.claude/hooks/protect-db.sh` blocks deleting or moving the database, and blocks
  commands that write to it unless a backup from the last 30 minutes exists.
- Git pre-commit hook refuses database files.
- Review: tests use `@TempDir`, and schema changes are called out in the spec.
