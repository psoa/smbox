#!/usr/bin/env bash
# The single verification command for Smbox (see docs/process/README.md).
# Runs the i18n parity check and ./gradlew check (JUnit tests + editor JS tests).
# Exits non-zero on any failure. A healthy run ends with "BUILD SUCCESSFUL" and "verify: OK".
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"

echo "== i18n key parity"
scripts/check-i18n.sh

echo "== ./gradlew check"
./gradlew check "$@"

echo "verify: OK"
