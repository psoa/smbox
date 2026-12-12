# How changes are made in Smbox

Smbox follows the AI-native SDLC from
[The AI-native SDLC playbook](https://claude.com/resources/articles/the-ai-native-sdlc-playbook),
scaled down for a one-person project. Every stage ends by committing an artifact, and the next stage
starts by reading it. The git history of those files is the audit trail: who asked for what, what the
agent produced, and who accepted it.

This document is tool-neutral. It applies to any coding agent (Claude Code, Grok, others) and to humans.
`AGENTS.md` points here. Claude-specific helpers (subagents, skills, hooks) live under `.claude/` and only
wrap what is written here.

## The loop

```
idea ──► intent.md ──► spec.md ──► plan.md ──► code + tests ──► PR review ──► merge ──► release
          (Plan)       (Design)    (Build)      (Build/Test)      (Deploy)                  │
            ▲                                                                               │
            └──────────── bugs, findings, "things the agent got wrong" ◄───────────────────┘
```

Each feature gets one folder: `docs/features/<short-kebab-name>/` with `intent.md`, `spec.md` and
`plan.md`. Copy the templates from `docs/process/templates/`. List the feature in
`docs/features/README.md`.

`docs/requirements/` stays as the **baseline**: what the app does today, area by area. When a feature
ships, update the affected baseline files in the same PR.

## Stages, artifacts and gates

| Stage | Artifact | Who writes it | Gate (human) | Next step starts when |
|---|---|---|---|---|
| Plan | `intent.md` | Agent, from a conversation with the user | User sets `Status: accepted` | intent accepted |
| Design | `spec.md` | Agent, from the accepted intent and `docs/policies/` | User sets `Status: accepted` (resolves every flagged concern first) | spec accepted |
| Build | `plan.md` | Agent, in plan mode / read-only | User sets `Status: accepted` | plan accepted |
| Build | Code + tests | Agent | `scripts/verify.sh` passes | verify green |
| Test | Test evidence in the PR | Agent (not the one that wrote the code, when possible) | Every acceptance criterion maps to a test or a manual check | evidence complete |
| Deploy | Pull request (or direct merge) | Agent opens it; review against `REVIEW.md` is optional | User merges, no approval needed (solo project). Agents merge only when asked. | merged |

Rules:

1. **Nothing is implemented without an accepted `plan.md`.** Small fixes (one file, no new behaviour,
   no schema or UI-string change) may skip intent and spec, but still need a few-line `plan.md` or a
   plan written in the PR description.
2. **Status lines are the gates.** Only the user changes `Status:` to `accepted`. An agent may set
   `draft`, `in review` or `superseded`.
3. **The plan stays true.** If the implementation departs from `plan.md`, update `plan.md` in the same
   commit. A reviewer rejects a PR whose diff no longer matches its plan.
4. **Bug fixes go failing-test-first.** Commit a test that reproduces the bug, then make it pass
   without editing that test (see "Bug fixes" below).
5. **"Done" means verified.** Run `scripts/verify.sh` and show its output. A change is not done
   because the code compiles.
6. **Review is optional (solo project).** The user can merge or push to `main` without approval.
   When a review is wanted (`/smbox-review`), it is done by another agent session following
   `REVIEW.md`, never by the session that wrote the code.
7. **Recurring mistakes become rules.** When an agent makes the same mistake twice, add it to the
   "Things agents get wrong" list in `AGENTS.md` (and `CLAUDE.md`), or to a policy in `docs/policies/`.

## Roles

| Role | Human or agent | Responsibility |
|---|---|---|
| Product owner / user | Human | Brainstorms the intent, accepts intent, spec and plan, merges PRs, releases. |
| Business analyst | Agent | Interviews the user, writes `intent.md`. |
| Architect | Agent | Writes `spec.md` (requirements + design, concerns flagged) and `plan.md`. Advises on design. |
| Developer | Agent | Implements an accepted plan, keeps `plan.md` true, runs verification. |
| Tester | Agent | Maps acceptance criteria to tests, writes failing tests for bugs, reports evidence. Never edits production code. |
| Reviewer | Agent | Reviews the PR diff against `REVIEW.md`, `spec.md` and `plan.md`. Never edits code. |

In Claude Code these roles are the subagents in `.claude/agents/` (`smbox-business-analyst`,
`smbox-architect`, `smbox-developer`, `smbox-tester`, `smbox-reviewer`). Other tools can follow the same
role descriptions: they are plain Markdown.

## Bug fixes

1. Describe the bug (steps, expected, actual) in the PR description or a short `intent.md` if it needs
   a decision.
2. Write a test that fails because of the bug. Commit it alone: `test: reproduce <bug>`.
3. Lock the test so the fix cannot weaken it: `scripts/test-lock.sh on` (Claude Code's hook then blocks
   edits under `src/test/`). Unlock with `scripts/test-lock.sh off` when the fix is done.
4. Fix the production code until the test passes. Run `scripts/verify.sh`.

## Branches and pull requests

- This is a one-person project: the user may commit, merge or push to `main` and `develop` directly,
  with no approval step.
- Agents work on `feature/<name>` or `fix/<name>`, created from `develop`, and push to or merge into
  `main`/`develop` only when the user asks.
- Usual flow: a PR into `develop` (or a direct merge), then `develop` into `main` for a release.
- The PR description links the feature folder and includes the verification output and the
  acceptance-criteria → test mapping (see `.github/pull_request_template.md`).
- CI (`.github/workflows/ci.yml`) runs `scripts/verify.sh` on every PR.

## Verification

One command, which exits non-zero on any failure:

```bash
scripts/verify.sh          # i18n key parity + ./gradlew check (JUnit + editor JS tests)
```

A healthy run ends with `BUILD SUCCESSFUL` followed by `verify: OK`.

## Local guardrails (any tool)

Run once per clone so the git hooks apply whatever tool makes the commit:

```bash
git config core.hooksPath .githooks
```

- `pre-commit`: i18n key parity, and refuses to commit SQLite databases or backups.
- `pre-push`: runs `scripts/verify.sh` (any branch, including `main`; skip with `--no-verify`).

Claude Code also loads the hooks in `.claude/settings.json` (database protection, the test lock,
generated-file protection and the i18n check after edits).

## Measuring

Once in a while, check the following:
- How many PRs merged on the first review pass.
- How often `plan.md` had to change after implementation started.
- How often `spec.md` changed after `plan.md` was accepted. Each change is rework.
- Bugs found after merge. Each one should leave behind a test and, if it was an agent mistake, a rule.
