---
name: smbox-bugfix
description: Fix a bug in Smbox failing-test-first. Use when the user reports a bug or asks to fix incorrect behaviour.
argument-hint: "<bug description>"
---

Bug-fix flow of `docs/process/README.md`. Bug: $ARGUMENTS

1. Make sure the bug is clear: steps, expected, actual. Ask the user if not. If fixing it needs a
   product decision, run `/smbox-intent` instead.
2. Create `fix/<name>` from `develop`.
3. `smbox-tester`: write the smallest test that fails because of the bug, show the failure, commit
   it alone (`test: reproduce ...`), then run `scripts/test-lock.sh on`.
4. `smbox-developer`: fix production code only (the hook blocks edits under src/test/) until the
   test passes and `scripts/verify.sh` is green. A few-line plan in the commit/PR description is
   enough for a small fix.
5. `scripts/test-lock.sh off`. Then `/smbox-review`.
6. If an agent mistake caused the bug and it could recur, propose a line for "Things agents get
   wrong" in AGENTS.md and CLAUDE.md.
