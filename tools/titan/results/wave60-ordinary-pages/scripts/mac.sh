#!/bin/bash
# mac.sh <tree> <out dir> <stems file|ALL> [dir with a web probe's per-test-ir documents]
# Draws the documents with <tree>'s SwiftUI runtime on the Mac -> <out>/cap/<stem>.png, prints pixels unlike the
# reference before -> after and makes <out>/sheet.png. ALL: writes <out>/changed.txt (pictures unlike W59/macbase).
[ $# -ge 3 ] || { sed -n 2,4p "$0" >&2; exit 2; }
W59=<scratch>; R=<repo>
[ -n "$HEAVY_IN" ] || exec bash $W59/heavy.sh xcode bash "$0" "$@"
export MAC_REPLAY_QUEUE="bash $W59/heavy.sh"
bash $R/tools/titan/mac-replay.sh "$1" "$2" "$3" --run $R/tools/titan/runs/wave59-final --build $W59/macbuild --wpt-dir "${WPTD:-$1/tools/wpt}" ${4:+--ir "$4"} 2>&1 | grep -v 'pre-raster CACHED'
code=${PIPESTATUS[0]}; [ "$code" -le 1 ] || exit "$code"
if [ "$3" = ALL ]; then [ -d $W59/macbase ] && python3 $W59/macdiff.py "$2/cap" $W59/macbase "$2/changed.txt"
else python3 $W59/lab.py "$2/sheet.png" "$2/cap" ios $(cat "$2/stage/stems.txt"); fi
exit "$code"
