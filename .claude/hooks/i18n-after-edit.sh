#!/usr/bin/env bash
# PostToolUse hook (Edit, Write): after a message file changes, check that both locales have the same
# keys. Exit 2 feeds the problem back to Claude so it adds the missing key in the other file.
set -uo pipefail

input="$(cat)"
path="$(jq -r '.tool_input.file_path // empty' <<<"$input")"
case "$path" in
  */src/main/resources/messages.properties|*/src/main/resources/messages_pt.properties) ;;
  *) exit 0 ;;
esac

root="${CLAUDE_PROJECT_DIR:-$(git rev-parse --show-toplevel)}"
if ! out="$("$root/scripts/check-i18n.sh" 2>&1)"; then
  echo "$out" >&2
  echo "Add the key to both messages.properties and messages_pt.properties before moving on (it is fine if you are about to edit the other file next)." >&2
  exit 2
fi
exit 0
