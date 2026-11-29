#!/usr/bin/env bash
# Clean UI reproduction of the review F2 closure: accepted -> COLLECAO -> cold restart -> COLLECAO.
# Uses the deterministic SIM hook (two taps = one confirmed count) on a fresh install.
# Usage: scripts/repro-persistence.sh <serial>
set -euo pipefail
S="${1:?serial required}"
A() { adb -s "$S" shell "$@"; }
cd "$(dirname "$0")/.."

APK=app/build/outputs/apk/debug/app-debug.apk
TAP=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
[[ -f "$APK" ]] || { echo "build first: ./gradlew assembleDebug assembleDebugAndroidTest"; exit 1; }

A "pm clear com.mtgscanner" >/dev/null 2>&1 || true
A "pm grant com.mtgscanner android.permission.CAMERA" >/dev/null 2>&1 || true
adb -s "$S" install -r "$APK" >/dev/null
adb -s "$S" install -r -t "$TAP" >/dev/null
A am start -n com.mtgscanner/.MainActivity >/dev/null
sleep 14

# find SIMULAR bounds (layout is now stable, but resolve once to be safe)
dump(){ A "uiautomator dump >/dev/null 2>&1; cat /sdcard/window_dump.xml"; }
SIM=$(dump | grep -oE 'text="SIMULAR"[^>]*bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | \
  python3 -c "import sys;n=[int(x) for x in sys.stdin.read().split()];print((n[0]+n[2])//2,(n[1]+n[3])//2)")
echo "SIMULAR @ $SIM"
A logcat -c

# wait for the catalog+OCR engine to be ready (cold boot is slow), max 60s
for i in $(seq 1 30); do
  if [[ "$(A "logcat -d -s BOOT | grep -c 'catalog installed'")" == "1" ]]; then break; fi
  sleep 2
done
echo "pronto apos espera de boot: $(A "logcat -d -s BOOT | tail -1")"

tap(){ A input tap $SIM; sleep 0.5; }
for i in 1 2 3 4 5 6; do tap; done   # 6 taps -> 3 confirmed cards (2 taps each)
sleep 1.5
ACC=$(A "logcat -d -s SCAN | grep -c accepted" || true)
echo "aceites: $ACC"
A "logcat -d -s SCAN | grep accepted" || true

# open COLLECAO
COL=$(dump | grep -oE 'text="COLECAO[^"]*"[^>]*bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | \
  python3 -c "import sys;n=[int(x) for x in sys.stdin.read().split()];print((n[0]+n[2])//2,(n[1]+n[3])//2)")
A input tap $COL; sleep 1.5
echo "mesma sessao: $(dump | grep -oE 'UNICOS [0-9]+ . TOTAL [0-9]+' | head -1)"
adb -s "$S" exec-out screencap -p > ".100x/shots/repro-collection-session.png"

# cold restart, back to COLLECAO
A am force-stop com.mtgscanner
A am start -n com.mtgscanner/.MainActivity >/dev/null; sleep 8
A input tap $COL; sleep 1.5
echo "apos cold restart: $(dump | grep -oE 'UNICOS [0-9]+ . TOTAL [0-9]+' | head -1)"
adb -s "$S" exec-out screencap -p > ".100x/shots/repro-collection-after-restart.png"

# real file DB, read out-of-process (main + wal together)
A "run-as com.mtgscanner cat databases/collection.db" > /tmp/opencode/rc.db 2>/dev/null
A "run-as com.mtgscanner cat databases/collection.db-wal" > /tmp/opencode/rc.db-wal 2>/dev/null || true
echo "db main $(stat -c%s /tmp/opencode/rc.db) B, wal $(stat -c%s /tmp/opencode/rc.db-wal 2>/dev/null||echo 0) B"
echo "linhas no arquivo real: $(python3 -c "import sqlite3;c=sqlite3.connect('/tmp/opencode/rc.db');print(c.execute('SELECT COUNT(*) FROM collection_items').fetchone()[0])" 2>&1)"
