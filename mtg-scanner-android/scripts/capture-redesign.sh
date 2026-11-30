#!/usr/bin/env bash
# Capture the overhauled UI on a running device or emulator:
# idle scan, accepted toast, undo toast, collection empty, collection list,
# collection expanded row, and export sheet. Polls uiautomator instead of blind sleeps.
set -uo pipefail
E="${1:-emulator-5554}"
cd "$(dirname "$0")/.."
mkdir -p .100x/shots

ADB="adb -s $E"
$ADB install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
$ADB shell pm clear com.mtgscanner >/dev/null 2>&1 || true
$ADB shell pm grant com.mtgscanner android.permission.CAMERA 2>/dev/null || true
$ADB shell am start -n com.mtgscanner/.MainActivity >/dev/null

dump_text(){ $ADB shell uiautomator dump >/dev/null 2>&1; $ADB shell cat /sdcard/window_dump.xml; }

# wait until engine is ready (Sessão counter label is drawn only on the scan screen)
for i in $(seq 1 40); do
  t=$(dump_text); grep -qE 'text="Sessão"|content-desc="Sessão"' <<<"$t" && break; sleep 1
done
$ADB exec-out screencap -p > .100x/shots/overhaul-scan-idle.png

# Open empty collection first and capture empty state
COL=$(dump_text | python3 -c "import sys,re; xml=sys.stdin.read(); m=re.search(r'text=\"Coleção\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $COL; sleep 1.0
$ADB exec-out screencap -p > .100x/shots/overhaul-collection-empty.png

# Tap "Voltar ao scanner"
BACK=$(dump_text | python3 -c "import sys,re; xml=sys.stdin.read(); m=re.search(r'text=\"Voltar ao scanner\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $BACK; sleep 0.8

# Pause scanner so live empty camera frames don't call noteMiss() between sim taps
PAUSE=$(dump_text | python3 -c "import sys,re; xml=sys.stdin.read(); m=re.search(r'text=\"Pausar\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $PAUSE; sleep 0.5

# Trigger simulation via the Sessão block (debug BuildConfig.SIMULATION only)
SIM=$(dump_text | python3 -c "import sys,re; xml=sys.stdin.read(); m=re.search(r'content-desc=\"Sessão\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $SIM; sleep 0.35
$ADB shell input tap $SIM; sleep 0.6

# Toggle Foil and add a second card so collection shows both normal and Foil cards
FOIL=$(dump_text | python3 -c "import sys,re; xml=sys.stdin.read(); m=re.search(r'text=\"Foil\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $FOIL; sleep 0.3
$ADB shell input tap $SIM; sleep 0.35
$ADB shell input tap $SIM; sleep 0.6

$ADB exec-out screencap -p > .100x/shots/overhaul-scan-accepted.png

# Tap Undo and capture undo feedback toast
UNDO=$(dump_text | python3 -c "import sys,re; xml=sys.stdin.read(); m=re.search(r'content-desc=\"Desfazer última carta\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $UNDO; sleep 0.6
$ADB exec-out screencap -p > .100x/shots/overhaul-scan-undo.png

# Re-add Foil card so collection has both normal + Foil
$ADB shell input tap $SIM; sleep 0.35
$ADB shell input tap $SIM; sleep 0.6

# Open Collection
COL=$(dump_text | python3 -c "import sys,re; xml=sys.stdin.read(); m=re.search(r'text=\"Coleção\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $COL; sleep 1.0
$ADB exec-out screencap -p > .100x/shots/overhaul-collection.png

# Tap first row to expand inline removal details
ROW=$(dump_text | python3 -c "import sys,re; xml=sys.stdin.read(); m=re.search(r'text=\"(Tarmogoyf|Counterspell|Lightning Bolt)\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml,re.I); print((int(m.group(2))+int(m.group(4)))//2,(int(m.group(3))+int(m.group(5)))//2)" 2>/dev/null)
if [[ -n "${ROW:-}" ]]; then
  $ADB shell input tap $ROW; sleep 0.7
  $ADB exec-out screencap -p > .100x/shots/overhaul-collection-expanded.png
fi

# Open Export Sheet
EXP=$(dump_text | python3 -c "import sys,re; xml=sys.stdin.read(); m=re.search(r'text=\"Exportar coleção[^\"]*\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $EXP; sleep 1.2
$ADB exec-out screencap -p > .100x/shots/overhaul-export-sheet.png

echo "captured: $(ls .100x/shots/overhaul-*.png)"
