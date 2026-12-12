---
name: smbox-plan
description: Write the implementation plan for a Smbox feature (Build stage) from its accepted spec.md. Use when the user asks to plan the implementation of a feature in docs/features/<name>/.
argument-hint: "<feature-folder-name>"
---

Build-planning step of `docs/process/README.md`. Feature: $ARGUMENTS

1. Check `docs/features/<name>/spec.md` has `Status: accepted`. If not, stop and tell the user.
2. Delegate to the `smbox-architect` subagent: "Read intent.md and spec.md in docs/features/<name>/
   and the code, and write plan.md from docs/process/templates/plan.md: files that change, order of
   work (each step keeps scripts/verify.sh green), risks, and proof mapping every acceptance
   criterion to a test or manual check."
3. Interrogate the plan before handing it over: what could break, the riskiest step, which options
   were rejected. Ask the architect to fix gaps until someone new could implement from plan.md
   alone.
4. The user sets `Status: accepted`. Then implementation goes to `smbox-developer` on a
   `feature/<name>` branch, verification to `smbox-tester`, review to `/smbox-review`.
