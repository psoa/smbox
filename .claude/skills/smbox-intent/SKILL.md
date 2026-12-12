---
name: smbox-intent
description: Start a new Smbox feature or change (Plan stage). Use when the user has a new idea, request or problem to explore and there is no accepted intent.md yet. Produces docs/features/<name>/intent.md.
argument-hint: "<short description of the idea>"
---

Plan stage of `docs/process/README.md`.

1. Delegate to the `smbox-business-analyst` subagent with the user's idea: $ARGUMENTS
   If the analyst needs answers, relay its questions to the user and send the answers back.
2. Result: `docs/features/<name>/intent.md` (template `docs/process/templates/intent.md`),
   `Status: in review`, plus a row in `docs/features/README.md`.
3. Tell the user to review the file, correct it, and set `Status: accepted` themselves.
   Next step: `/smbox-spec <name>`.

Do not write a spec, a plan or code in this step.
