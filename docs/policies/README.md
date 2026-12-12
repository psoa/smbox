# Policies

Rules that every change must follow, whatever tool or person writes it. The spec's "Policy check"
section goes through each one, and the reviewer checks them on every PR (`REVIEW.md`).

| Policy | Covers | Enforced by |
|---|---|---|
| [i18n](i18n.md) | UI strings, message keys, locale, dates | `MessagesParityTest`, `scripts/check-i18n.sh` (git pre-commit, Claude hook), review |
| [database](database.md) | `~/smbox/data/smbox.db`, schema changes, backups, tests | Claude hook `protect-db.sh`, git pre-commit, review |
| [desktop-webview](desktop-webview.md) | JavaFX WebView limits, offline assets, Tailwind, generated files | Claude hook `protect-generated.sh`, review |

A policy is advisory unless something enforces it. When a rule must always hold, add a test, a script
in `scripts/` or a hook, and list it in the table above.
