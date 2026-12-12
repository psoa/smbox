---
name: smbox-database
description: Smbox database and user-data policy. Use before running any command or SQL against ~/smbox/data/smbox.db, changing entities/columns/schema, writing tests that start Spring or touch ~/smbox paths, or anything that could lose the user's notes.
---

Read and apply `docs/policies/database.md`. In short: never delete or overwrite `smbox.db` or its
backups; back up with `cp ~/smbox/data/smbox.db ~/smbox/data/smbox.db.bak-$(date +%Y%m%d-%H%M%S)`
before any write outside normal app use, validate, restore on failure; read with `sqlite3 -readonly`;
`ddl-auto=update` only adds, renames/drops need manual SQL called out in the spec; new columns must
keep old rows working; tests use `@TempDir` for `user.home` and a temp SQLite file; paths via
`SmboxPaths`.

The hook `.claude/hooks/protect-db.sh` enforces the destructive part.
