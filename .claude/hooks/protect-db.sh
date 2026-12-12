#!/usr/bin/env bash
# PreToolUse hook (Bash, Edit, Write): protects ~/smbox/data/smbox.db (docs/policies/database.md).
# - Edit/Write on any *.db file: blocked.
# - Bash that deletes, moves over or truncates smbox.db: always blocked.
# - Bash that may write to smbox.db (sqlite3 without -readonly, redirections): blocked unless a
#   backup smbox.db.bak-* younger than 30 minutes exists.
# Exit 2 blocks the call and shows stderr to Claude.
set -uo pipefail

input="$(cat)"
tool="$(jq -r '.tool_name // empty' <<<"$input")"
db_dir="$HOME/smbox/data"

block() { echo "BLOCKED by protect-db: $1 See docs/policies/database.md." >&2; exit 2; }

case "$tool" in
  Edit|Write|MultiEdit|NotebookEdit)
    path="$(jq -r '.tool_input.file_path // .tool_input.notebook_path // empty' <<<"$input")"
    [[ "$path" =~ \.(db|sqlite|sqlite3)$ ]] && block "agents must not edit database files directly ($path)."
    exit 0 ;;
  Bash) ;;
  *) exit 0 ;;
esac

cmd="$(jq -r '.tool_input.command // empty' <<<"$input")"
grep -q 'smbox\.db' <<<"$cmd" || exit 0

# Making a backup is always allowed.
if grep -Eq '^\s*cp\s+(-[a-zA-Z]+\s+)*\S*smbox\.db\s+\S*smbox\.db\.bak-[0-9]{8}-[0-9]{6}\s*$' <<<"$cmd"; then
  exit 0
fi

# Destructive commands are never allowed on the database or its backups (backups are kept).
if grep -Eq '(^|[;&|[:space:]])(rm|shred|truncate|unlink|mv)\s[^;&|]*smbox\.db' <<<"$cmd" \
   || grep -Eq '>\s*\S*smbox\.db([^.]|$)' <<<"$cmd"; then
  block "deleting, moving or overwriting smbox.db or its backups is never allowed."
fi

# Restoring a backup over the database (cp smbox.db.bak-* smbox.db) is the documented recovery path.
if grep -Eq '^\s*cp\s+(-[a-zA-Z]+\s+)*\S*smbox\.db\.bak-[0-9]{8}-[0-9]{6}\s+\S*smbox\.db\s*$' <<<"$cmd"; then
  exit 0
fi

# Read-only sqlite access is fine.
if grep -Eq 'sqlite3\s' <<<"$cmd" && ! grep -Eq 'sqlite3\s+(-[a-zA-Z]+\s+)*-readonly' <<<"$cmd"; then
  recent="$(find "$db_dir" -maxdepth 1 -name 'smbox.db.bak-*' -mmin -30 2>/dev/null | head -n1)"
  if [[ -z "$recent" ]]; then
    block "sqlite3 on smbox.db without -readonly needs a backup made in the last 30 minutes. Run: cp ~/smbox/data/smbox.db ~/smbox/data/smbox.db.bak-\$(date +%Y%m%d-%H%M%S) (or use sqlite3 -readonly for queries)."
  fi
fi
exit 0
