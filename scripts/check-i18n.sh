#!/usr/bin/env bash
# Checks that messages.properties and messages_pt.properties have the same keys and no blank values.
# Fast stand-in for MessagesParityTest, used by the git pre-commit hook and Claude Code hooks.
# Exit 0 = OK, 1 = mismatch (details on stderr).
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
en="$root/src/main/resources/messages.properties"
pt="$root/src/main/resources/messages_pt.properties"

python3 -I - "$en" "$pt" <<'PY'
import sys

def load(path):
    # Minimal java.util.Properties reader: comments, key=value / key:value, line continuations.
    props, key_buf = {}, ""
    with open(path, encoding="utf-8") as f:
        lines = f.read().splitlines()
    i = 0
    while i < len(lines):
        line = lines[i].lstrip()
        i += 1
        if not line or line[0] in "#!":
            continue
        while line.endswith("\\") and not line.endswith("\\\\") and i < len(lines):
            line = line[:-1] + lines[i].lstrip()
            i += 1
        sep = min([p for p in (line.find("="), line.find(":")) if p >= 0], default=-1)
        if sep < 0:
            parts = line.split(None, 1)
            k, v = parts[0], (parts[1] if len(parts) > 1 else "")
        else:
            k, v = line[:sep].strip(), line[sep + 1:].strip()
        props[k] = v
    return props

en_path, pt_path = sys.argv[1], sys.argv[2]
en, pt = load(en_path), load(pt_path)
problems = []
for k in sorted(set(en) - set(pt)):
    problems.append(f"missing in messages_pt.properties: {k}")
for k in sorted(set(pt) - set(en)):
    problems.append(f"missing in messages.properties: {k}")
for name, props in (("messages.properties", en), ("messages_pt.properties", pt)):
    for k, v in sorted(props.items()):
        if not v.strip():
            problems.append(f"blank value in {name}: {k}")
if problems:
    print("i18n check failed (see docs/policies/i18n.md):", file=sys.stderr)
    for p in problems:
        print("  - " + p, file=sys.stderr)
    sys.exit(1)
print(f"i18n: OK ({len(en)} keys in each file)")
PY
