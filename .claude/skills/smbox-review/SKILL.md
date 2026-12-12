---
name: smbox-review
description: Review a Smbox branch or pull request against REVIEW.md, spec.md, plan.md and docs/policies/ before merge (Deploy stage). Use when the user asks to review a branch/PR or when a change is ready for a PR.
argument-hint: "[PR number or branch]"
---

Deploy-stage review of `docs/process/README.md`. Target: $ARGUMENTS (default: current branch vs develop).

1. Delegate to the `smbox-reviewer` subagent (a different session from the one that wrote the
   code), giving it the target and the feature folder.
2. Relay its verdict and findings to the user. Important findings go back to `smbox-developer`;
   nits are optional.
3. If the review found a mistake that keeps coming back, propose the rule for AGENTS.md/CLAUDE.md.
4. Merge only if the user asks (no approval is required in this solo project).
