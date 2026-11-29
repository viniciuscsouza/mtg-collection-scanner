#!/usr/bin/env bash
# Push core-stage test data to a connected device/emulator.
# Usage: scripts/push-core-test-data.sh [device-serial]
set -euo pipefail

CATALOG="${CATALOG:-/tmp/opencode/mtg-catalog/catalog-enpt.db}"
PHOTOS="${PHOTOS:-/tmp/opencode/card-photos}"
SERIAL_ARGS=()
if [[ $# -ge 1 ]]; then SERIAL_ARGS=(-s "$1"); fi

adb "${SERIAL_ARGS[@]}" shell mkdir -p /data/local/tmp/mtgtest/photos
adb "${SERIAL_ARGS[@]}" push "$CATALOG" /data/local/tmp/mtgtest/catalog.db
adb "${SERIAL_ARGS[@]}" push "$PHOTOS"/. /data/local/tmp/mtgtest/photos/
echo "pushed $(ls "$PHOTOS" | wc -l) files to ${SERIAL_ARGS[*]:-default device}"
