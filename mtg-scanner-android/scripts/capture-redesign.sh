#!/usr/bin/env bash
# Capture the redesign evidence on a running emulator: idle scan, accepted chip,
# collection, export sheet. Polls uiautomator instead of blind sleeps.
set -uo pipefail
E="${1:-emulator-5554}"
S="${2:-824 2050}"
cd "$(dirname "$0")/.."
mkdir -p .100x/shots

ADB="adb -s $E"
$ADB install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
$ADB shell am force-stop com.mtgscanner
$ADB shell pm grant com.mtgscanner android.permission.CAMERA 2>/dev/null
$ADB shell am start -n com.mtgscanner/.MainActivity >/dev/null

dump_text(){ $ADB shell uiautomator dump >/dev/null 2>&1; $ADB shell cat /sdcard/window_dump.xml; }

# wait until engine is ready (the HUD counter label is drawn only on the scan screen)
for i in $(seq 1 40); do
  t=$(dump_text); grep -q "SESS" <<<"$t" && break; sleep 1
done
$ADB exec-out screencap -p > .100x/shots/redesign-scan-idle.png

# find the spark pill: tap each bottom clickable twice until the SESSÃO counter moves
XY=$(dump_text | python3 -c "
import sys,re
xml=sys.stdin.read()
cs=[((int(a)+int(c))//2,(int(b)+int(d))//2) for a,b,c,d in re.findall(r'clickable=\"true\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',xml) if int(b)>1500]
for x,y in cs: print(x,y)")
# pause first (the rightmost bottom pill): live camera frames carry no text and each
# empty frame runs session.noteMiss(), which cancels the sim's first sighting before
# the second tap can confirm it. Paused, the two sim taps are deterministic.
read -r PX PY <<<"$(sort -k1,1n <<<"$XY" | tail -1)"
$ADB shell input tap "$PX" "$PY"; sleep 0.5
$ADB logcat -c
PICK=""
# fd 3 for the coordinate list: plain `while read <<< $XY` breaks because adb shell
# swallows the loop's stdin after the first iteration.
while read -r X Y <&3; do
  [[ -z "${X:-}" ]] && continue
  $ADB shell input tap "$X" "$Y"; sleep 0.35
  $ADB shell input tap "$X" "$Y"; sleep 0.6
  if dump_text | grep -qE 'text="00[1-9]"'; then PICK="$X $Y"; break; fi
done 3<<< "$XY"
echo "sim pill = ${PICK:-NONE}"
# wait for the chip to actually be on screen, then capture
for i in $(seq 1 15); do
  dump_text | grep -qE "MM2|FRA|DMR|PURL|STH" && break; sleep 0.4
done
$ADB exec-out screencap -p > .100x/shots/redesign-scan-chip.png

# open collection
COL=$(dump_text | python3 -c "import sys,re; m=re.search(r'text=\"COLEÇÃO\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',sys.stdin.read()); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $COL; sleep 1.2
$ADB exec-out screencap -p > .100x/shots/redesign-collection.png
EXP=$(dump_text | python3 -c "import sys,re; m=re.search(r'text=\"EXPORTAR CSV\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',sys.stdin.read()); print((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)")
$ADB shell input tap $EXP; sleep 1.5
$ADB exec-out screencap -p > .100x/shots/redesign-export-sheet.png
# judge F8 evidence: dismiss the sheet, then the row editor: back to collection, tap first row
$ADB shell input keyevent KEYCODE_BACK; sleep 1
[[ "$(dump_text)" == *"NADA CONTADO"* ]] && { echo "collection empty: no editor shot"; exit 0; }
ROW=$(dump_text | python3 -c "import sys,re; m=re.search(r'text=\"(TARMOGOYF|COUNTERSPELL|LIGHTNING BOLT)\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',sys.stdin.read(),re.I); print((int(m.group(2))+int(m.group(4)))//2,(int(m.group(3))+int(m.group(5)))//2)" 2>/dev/null)
[[ -n "$ROW" ]] && $ADB shell input tap $ROW; sleep 1
$ADB exec-out screencap -p > .100x/shots/redesign-collection-editor.png
echo "captured: $(ls .100x/shots/redesign-*.png)"
