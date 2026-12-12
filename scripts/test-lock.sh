#!/usr/bin/env bash
# Locks the tests during a bug fix (failing-test-first, see docs/process/README.md "Bug fixes").
#   scripts/test-lock.sh on    -> create .smbox-test-lock: agents must not edit src/test/
#   scripts/test-lock.sh off   -> remove it
#   scripts/test-lock.sh       -> show the state
# Claude Code's hook .claude/hooks/test-lock.sh enforces the lock. Other tools: read the lock file
# before editing tests. The lock file is git-ignored.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
lock="$root/.smbox-test-lock"

case "${1:-status}" in
  on)
    {
      echo "Tests are locked for a bug fix since $(date -Iseconds)."
      echo "Make the failing test pass by changing production code only."
    } > "$lock"
    echo "test lock: ON" ;;
  off)
    rm -f "$lock"
    echo "test lock: OFF" ;;
  status)
    if [[ -f "$lock" ]]; then echo "test lock: ON"; cat "$lock"; else echo "test lock: OFF"; fi ;;
  *)
    echo "usage: $0 [on|off|status]" >&2; exit 2 ;;
esac
