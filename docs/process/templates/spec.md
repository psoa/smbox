# Spec: <feature name>

- **Intent:** [intent.md](intent.md) (accepted YYYY-MM-DD)
- **Author:** written by <agent/tool> on YYYY-MM-DD
- **Status:** draft <!-- draft | in review | accepted | superseded. Only the user sets "accepted". -->

## Requirements

### User stories
- As a user, I want ..., so that ...

### Acceptance criteria
Number them. The tester maps each one to a test or a manual check.
1. Given ..., when ..., then ...

### Out of scope

## Design

### Summary of choices
| Area | Choice |
|---|---|

### Options considered
For each real decision: the options, their trade-offs, and why one was chosen.

### Data and schema
New columns or tables. Say whether `ddl-auto=update` covers it or whether manual SQL is needed (it is
needed for renames and drops; follow the backup rule in `docs/policies/database.md`).

### UI and i18n
Screens touched, new message keys (both `messages.properties` and `messages_pt.properties`).

## Policy check
Go through each file in `docs/policies/` and say if it applies and how the design follows it.

| Policy | Applies? | How it is met |
|---|---|---|
| [i18n](../../policies/i18n.md) | | |
| [database](../../policies/database.md) | | |
| [desktop-webview](../../policies/desktop-webview.md) | | |

## Concerns
Anything that contradicts a policy, the baseline in `docs/requirements/`, or the intent. Each one
needs a decision from the user before this spec is accepted.

## Baseline updates
Which `docs/requirements/<area>.md` files must change when this ships.
