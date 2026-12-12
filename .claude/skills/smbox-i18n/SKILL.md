---
name: smbox-i18n
description: Smbox i18n policy. Use whenever adding or changing any user-visible text (templates, buttons, tooltips, aria-labels, validation messages, dialog text, strings used by page JavaScript), touching messages.properties / messages_pt.properties, formatting dates, or anything locale- or language-dependent.
---

Read and apply `docs/policies/i18n.md` (the policy is kept there so every tool, not only Claude, uses
the same rules). In short: no literal UI text; every key in BOTH message files in the same change, with
real pt-BR text; JS gets its strings from the rendered page; dates through `localizedDateFormatter`;
language follows the app, never the OS.

Check with `scripts/check-i18n.sh` (fast) and `MessagesParityTest`.
