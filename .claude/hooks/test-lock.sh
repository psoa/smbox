#!/usr/bin/env bash
# PreToolUse hook (Edit, Write): while .smbox-test-lock exists (scripts/test-lock.sh on), edits under
# src/test/ are blocked so a bug fix cannot weaken the failing test (docs/process/README.md "Bug fixes").
set -uo pipefail

input="$(cat)"
root="$(jq -r '.cwd // empty' <<<"$input")"
root="$(git -C "${root:-.}" rev-parse --show-toplevel 2>/dev/null || echo "${CLAUDE_PROJECT_DIR:-.}")"
[[ -f "$root/.smbox-test-lock" ]] || exit 0

path="$(jq -r '.tool_input.file_path // .tool_input.notebook_path // empty' <<<"$input")"
case "$path" in
  */src/test/*|src/test/*)
    echo "BLOCKED by test-lock: tests are locked for a bug fix. Make the failing test pass by changing production code only. If the test itself is wrong, stop and ask the user (they can run scripts/test-lock.sh off)." >&2
    exit 2 ;;
esac
exit 0
