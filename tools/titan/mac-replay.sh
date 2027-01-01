#!/bin/bash
# tools/titan/mac-replay.sh <tree> <out> <stems file|ALL> --run <run dir> [options]
# Draws test documents with <tree>'s SwiftUI runtime and capture canvas on the
# Mac (Catalyst), without a simulator, into <out>/cap/<stem>.png.
#
#   --run DIR       recorded run whose sections/*/per-test-ir hold the documents
#   --ir DIR        newer documents (a web probe's); they win over the run's
#   --build DIR     folder for the package and its build (default <tree>/.dd/mac-replay).
#                   Trees may share one: only files that differ are compiled again.
#   --wpt-dir DIR   test sources with fonts and images (default <tree>/tools/wpt)
#   --view SPEC     the page view of an app instead of the test canvas, e.g.
#                   page,width=390,height=844,offset=400 (mac-replay/PageViewReplayTests.swift)
#                   With offset=name each document is scrolled as far as its name says (…__at-400).
#
# <tree> is not written to except for the default --build folder. The runtime
# and the canvas are copied into a package of their own, so broken or slow unit
# tests in the tree do not matter. Only the build waits in build-queue.sh;
# several trees can draw at the same time. The runtime's own log is <out>/draw.log.
# Exit: 0 all drawn; 1 some missing (named); 2 usage; 3 build failed or refused.
set -uo pipefail
usage() { echo "usage: mac-replay.sh <tree> <out> <stems file|ALL> --run <run dir> [--ir DIR] [--build DIR] [--wpt-dir DIR] [--view SPEC]" >&2; exit 2; }
HERE="$(cd "$(dirname "$0")" && pwd -P)"
RUN=""; IR=""; BUILD=""; WPT=""; VIEW=""; ARGS=()
while [ $# -gt 0 ]; do
  case "$1" in
    --run|--ir|--build|--wpt-dir|--view)
      [ $# -ge 2 ] || usage
      case "$1" in --run) RUN="$2" ;; --ir) IR="$2" ;; --build) BUILD="$2" ;; --wpt-dir) WPT="$2" ;; --view) VIEW="$2" ;; esac
      shift 2 ;;
    # Internal: the half of this script that runs inside the build queue.
    --locked) shift; LOCKED=1 ;;
    --*) usage ;;
    *) ARGS+=("$1"); shift ;;
  esac
done
[ "${#ARGS[@]}" -eq 3 ] && [ -n "$RUN" ] || usage
SCREEN=apps/ios-harness/StyleConverterTest/Screenshot
TREE="$(cd "${ARGS[0]}" 2>/dev/null && pwd -P)" && [ -f "$TREE/$SCREEN/CaptureCanvas.swift" ] || { echo "mac-replay: ${ARGS[0]} is not a work tree" >&2; exit 2; }
[ -d "$RUN/sections" ] || { echo "mac-replay: $RUN has no sections/" >&2; exit 2; }
[ -z "$IR" ] || [ -d "$IR" ] || { echo "mac-replay: --ir $IR is not a folder" >&2; exit 2; }
STEMS="${ARGS[2]}"
[ "$STEMS" = ALL ] || [ -f "$STEMS" ] || { echo "mac-replay: no stems file $STEMS" >&2; exit 2; }
mkdir -p "${ARGS[1]}" || exit 2
OUT="$(cd "${ARGS[1]}" && pwd -P)"; STAGE="$OUT/stage"
BUILD="${BUILD:-$TREE/.dd/mac-replay}"; mkdir -p "$BUILD" || exit 2; BUILD="$(cd "$BUILD" && pwd -P)"
LOG="$OUT/xcodebuild.log"

PRODUCTS="$STAGE/products"
# The test files that go into the package beside the canvas.
DRAWERS=("$HERE/mac-replay/MacReplayTests.swift"); CLASS=MacReplayTests
if [ -n "$VIEW" ]; then
  DRAWERS+=("$HERE/mac-replay/PageViewReplayTests.swift" "$HERE/mac-replay/CompositorPhoto.swift" "$TREE/runtimes/swiftui/Tests/StyleConverterRuntimeTests/StylePageScreen.swift")
  CLASS=PageViewReplayTests
fi
# mark <package or tree root> <folder with the canvas sources>: one hash over every source that goes into a build.
mark() {
  { cat "$1/Package.swift" "${DRAWERS[@]}" "$2"/*.swift
    cd "$1/runtimes/swiftui/Sources" && find . -type f ! -name .DS_Store -print0 | sort -z | xargs -0 shasum; } | shasum | cut -c1-16
}

# ── The queued half: copy the sources, build, hand the products over ─────────────────────────────────────────────
if [ -n "${LOCKED:-}" ]; then
  PKG="$BUILD/pkg"; TESTS="$PKG/runtimes/swiftui/Tests/StyleConverterRuntimeTests"
  mkdir -p "$PKG/runtimes/swiftui/Sources" "$TESTS/Screenshot"
  # -c without -t: a file whose bytes did not change keeps its old time, so the compiler leaves it alone.
  mirror() { rsync -rlc --delete "$@"; }
  mirror "$TREE/Package.swift" "$PKG/" &&
    mirror "$TREE/runtimes/swiftui/Sources/" "$PKG/runtimes/swiftui/Sources/" &&
    mirror --include='*.swift' --exclude='*' "$TREE/$SCREEN/" "$TESTS/Screenshot/" &&
    rm -f "$TESTS/PageViewReplayTests.swift" "$TESTS/CompositorPhoto.swift" "$TESTS/StylePageScreen.swift" &&
    rsync -c "${DRAWERS[@]}" "$TESTS/" ||
    { echo "mac-replay: copying the sources failed" >&2; exit 3; }
  cd "$PKG" && xcodebuild build-for-testing -scheme StyleConverterRuntime \
    -destination 'platform=macOS,variant=Mac Catalyst,arch=arm64' -derivedDataPath "$BUILD/dd" -enableCodeCoverage NO \
    COMPILER_INDEX_STORE_ENABLE=NO > "$LOG" 2>&1 ||
    { grep -E 'error:' "$LOG" | sort -u | head -20 >&2; echo "mac-replay: BUILD FAILED, see $LOG" >&2; exit 3; }
  # Keep a copy under the hash of what was compiled: the next tree may build while this one draws, and a second
  # replay of the same code needs no build. The oldest copies go; a reader has its own clone by then.
  # A .part an interrupted copy left would take the next copy INTO it.
  KEEP="$BUILD/kept/$(mark "$PKG" "$TESTS/Screenshot")"
  mkdir -p "$BUILD/kept"; rm -rf "$KEEP" "$KEEP.part" "$PRODUCTS"
  cp -cR "$BUILD/dd/Build/Products/Debug-maccatalyst" "$KEEP.part" && mv "$KEEP.part" "$KEEP" && touch "$KEEP" && cp -cR "$KEEP" "$PRODUCTS" || exit 3
  ls -td "$BUILD"/kept/* | tail -n +13 | while read -r old; do rm -rf "$old"; done
  exit 0
fi

rm -rf "$OUT/cap"; mkdir -p "$OUT/cap"
node "$HERE/mac-replay-stage.mjs" --tree "$TREE" --stage "$STAGE" --stems "$STEMS" --run "$RUN" \
  ${IR:+--ir "$IR"} ${WPT:+--wpt-dir "$WPT"}
staged=$?
[ "$staged" -le 1 ] && [ -s "$STAGE/stems.txt" ] || { echo "mac-replay: nothing staged" >&2; exit 2; }
# Copying the sources and building happen under one lock, because the build folder may be shared.
if cp -cR "$BUILD/kept/$(mark "$TREE" "$TREE/$SCREEN")" "$PRODUCTS" 2>/dev/null; then echo "mac-replay: this code is already built"
else
  rm -rf "$PRODUCTS"
  ${MAC_REPLAY_QUEUE:-bash "$HERE/build-queue.sh"} xcode bash "$HERE/mac-replay.sh" --locked "$TREE" "$OUT" "$STEMS" --run "$RUN" --build "$BUILD" ${VIEW:+--view "$VIEW"} || exit 3
fi

# ── Drawing: Xcode's own test runner, started as xcodebuild starts it (the values are in the .xctestrun file) ─────
# Inter lies in the runtime since wave 60; a tree from before has it in the test app.
INTER="$TREE/runtimes/swiftui/Sources/StyleConverterRuntime/Resources/Fonts"
[ -f "$INTER/Inter-Regular.otf" ] || INTER="$TREE/apps/ios-harness/StyleConverterTest/Resources"
DEV="$(xcode-select -p)/Platforms/MacOSX.platform/Developer"
draw() {
  # Platform 6 is Mac Catalyst: without it the runner loads as a plain Mac process and refuses the bundle.
  DYLD_FORCE_PLATFORM=6 DYLD_FRAMEWORK_PATH="$PRODUCTS:$DEV/Library/Frameworks" DYLD_LIBRARY_PATH="$PRODUCTS:$DEV/usr/lib" \
    LLVM_PROFILE_FILE=/dev/null MAC_REPLAY_STAGE="$STAGE" MAC_REPLAY_OUT="$OUT/cap" MAC_REPLAY_INTER="$INTER" MAC_REPLAY_VIEW="$VIEW" \
    "$DEV/Library/Xcode/Agents/xctest" -XCTest StyleConverterRuntimeTests.$CLASS \
    "$PRODUCTS/StyleConverterRuntimeTests.xctest" >> "$OUT/draw.log" 2>&1
}
: > "$OUT/draw.log"
# A document that kills the process is set aside and a new process draws the rest.
for _ in 1 2 3 4 5 6 7 8; do
  rm -f "$STAGE/current.txt"
  draw
  [ -f "$STAGE/current.txt" ] || break
  dead="$(cat "$STAGE/current.txt")"
  echo "mac-replay: $dead: THE PROCESS DIED while drawing it" >&2
  rm -f "$STAGE/docs/$dead.json"
done
rm -rf "$PRODUCTS"
grep -h '^\[mac-replay\]' "$OUT/draw.log" | sort -u >&2
left="$(while read -r s; do [ -f "$OUT/cap/$s.png" ] || echo "$s"; done < "$STAGE/stems.txt")"
echo "mac-replay: $(ls "$OUT/cap" | wc -l | tr -d ' ') of $(wc -l < "$STAGE/stems.txt" | tr -d ' ') drawn into $OUT/cap"
[ -z "$left" ] || { sed 's/^/mac-replay: NOT DRAWN: /' <<< "$left" >&2; exit 1; }
exit "$staged"
