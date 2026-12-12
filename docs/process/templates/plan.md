# Plan: <feature name>

- **Spec:** [spec.md](spec.md) (accepted YYYY-MM-DD)
- **Author:** written by <agent/tool> on YYYY-MM-DD
- **Status:** draft <!-- draft | in review | accepted | done | superseded. Only the user sets "accepted". -->
- **Branch:** feature/<name>

Write the plan so that someone who has not seen the conversation could implement it from this file
alone. If the implementation departs from it, update this file in the same commit.

## Files that change
| File | Change |
|---|---|

## Order of work
1. ...

Each step leaves `scripts/verify.sh` green.

## Risks
What could break, the riskiest step, and how it will be checked.

## Proof
How we will know it works:
- Acceptance criterion → test (class and method) or manual check.
- Commands to run: `scripts/verify.sh`, plus any manual check in the running app (`./gradlew bootRun`).

## Deviations
Filled in during implementation: what changed from the accepted plan and why.
