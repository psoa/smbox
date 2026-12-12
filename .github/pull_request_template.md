## What and why
Feature folder: `docs/features/<name>/` (intent / spec / plan), or for a small fix the bug and a
few-line plan here.

## Plan conformance
- [ ] The diff matches `plan.md`, or deviations are recorded in its "Deviations" section in this PR.

## Evidence
Acceptance criterion → test or manual check → result:

| # | Criterion | Test / manual check | Result |
|---|---|---|---|

`scripts/verify.sh` output (last lines):
```
```

## Checklist
- [ ] UI text uses message keys present in both `messages.properties` and `messages_pt.properties`.
- [ ] No database files, no hand-edited generated files, no network calls at runtime.
- [ ] Baseline in `docs/requirements/` and status in `docs/features/README.md` updated.
- [ ] Reviewed by a session/person other than the author (`REVIEW.md`).
