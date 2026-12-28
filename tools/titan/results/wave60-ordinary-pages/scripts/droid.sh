#!/bin/bash
# droid.sh <tree> <out dir> <list of stems, one per line> [per-test-ir dir of a web probe] — REAL Android pictures of a lane's code.
# Builds the lane's app (gradle queue), then installs and draws the documents on the one private headless emulator (droid queue).
S=<scratch>; R=<repo>
W=$1; O=$2; L=$3; IR=${4:-}; [ -s "$L" ] || { echo "usage: droid.sh <tree> <out> <stems file> [ir dir]"; exit 2; }
[ -n "$HEAVY_IN" ] || exec bash $S/heavy.sh droid bash "$0" "$@"
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
[ -n "$DROID_NOBUILD" ] || (cd "$W/apps/android-harness" && ./gradlew :app:assembleDebug --quiet) || exit 1
[ "$($HOME/Library/Android/sdk/platform-tools/adb -s emulator-5580 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] || bash $S/emu.sh
export ANDROID_SERIAL=emulator-5580; A=$HOME/Library/Android/sdk/platform-tools/adb
[ "$($A shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] || { echo "the lab emulator is not up"; exit 4; }
bash $S/calm.sh || exit 4
$A shell ls /sdcard/Android/data >/dev/null 2>&1 || { echo "droid.sh: the emulator lost its shared storage, restarting it"; bash $S/reboot-lab.sh; bash $S/calm.sh || exit 4; }
mkdir -p "$O/in" "$O/cap"; rm -f "$O"/in/*.json; ST=()
while read -r s; do [ -n "$s" ] || continue; sec=$(echo "$s" | awk -F__ '{print $2}'); f=""
  [ -n "$IR" ] && f=$(find "$IR" -name "$s.json" -path '*per-test-ir*' | head -1); [ -n "$f" ] || f=$R/tools/titan/runs/wave59-final/sections/$sec/per-test-ir/$s.json
  cp "$f" "$O/in/" && ST+=("$s"); done < "$L"
$A install -r "$W/apps/android-harness/app/build/outputs/apk/debug/app-debug.apk" > "$O/install.txt" 2>&1 || { tail -3 "$O/install.txt"; exit 1; }
(cd "$W" && node tools/titan/feed-android.mjs --fixtures "$O/in" --out "$O/cap" --udid emulator-5580 --composed --skip-install --wpt-dir "${WPTD:-$W/tools/wpt}" > "$O/feed.txt" 2>&1); rc=$?; echo "feed rc=$rc"
[ $rc = 0 ] || tail -4 "$O/feed.txt" | cut -c1-200
python3 $S/lab.py "$O/sheet.png" "$O/cap" android "${ST[@]}"
