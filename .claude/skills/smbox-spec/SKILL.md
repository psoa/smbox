---
name: smbox-spec
description: Write the spec for a Smbox feature (Design stage) from its accepted intent.md. Use when the user asks for the spec/requirements/design of a feature in docs/features/<name>/.
argument-hint: "<feature-folder-name>"
---

Design stage of `docs/process/README.md`. Feature: $ARGUMENTS

1. Check `docs/features/<name>/intent.md` has `Status: accepted`. If not, stop and tell the user.
2. Delegate to the `smbox-architect` subagent: "Read docs/features/<name>/intent.md and write
   spec.md from docs/process/templates/spec.md: numbered acceptance criteria, design with options
   and trade-offs, the policy check against every file in docs/policies/, and every concern
   flagged, especially contradictions with a policy or with docs/requirements/."
3. Show the user the concerns that need their decision. They resolve them and set
   `Status: accepted`. Next step: `/smbox-plan <name>`.

Do not write the plan or code in this step.
