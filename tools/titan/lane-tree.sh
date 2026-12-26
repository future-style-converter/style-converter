#!/bin/bash
# tools/titan/lane-tree.sh <lane> <base-commit> [--dir D] [--prefix P] — a lane's own work tree.
#
# Creates <D>/<lane> on branch <P>/<lane> from <base-commit> and prints its path;
# an existing one is only printed. The source is the tree this script sits in.
# What git does not track but a build or a web probe needs is COPIED (APFS
# clones where the disk can), never linked: a link would let one lane write
# into another tree.
#
#   --dir D      folder that holds the lane trees   (or TITAN_LANE_DIR)
#   --prefix P   branch prefix, without the slash   (or TITAN_LANE_PREFIX)
#
# Exit: 0 printed; 2 usage; otherwise the failing step's code.
set -euo pipefail
usage() { echo "usage: lane-tree.sh <lane> <base-commit> [--dir D] [--prefix P]  (or TITAN_LANE_DIR, TITAN_LANE_PREFIX)" >&2; exit 2; }
DIR="${TITAN_LANE_DIR:-}"; PREFIX="${TITAN_LANE_PREFIX:-}"; ARGS=()
while [ $# -gt 0 ]; do
  case "$1" in
    --dir) [ $# -ge 2 ] || usage; DIR="$2"; shift 2 ;;
    --prefix) [ $# -ge 2 ] || usage; PREFIX="$2"; shift 2 ;;
    --*) usage ;;
    *) ARGS+=("$1"); shift ;;
  esac
done
[ "${#ARGS[@]}" -eq 2 ] && [ -n "$DIR" ] && [ -n "$PREFIX" ] || usage
LANE="${ARGS[0]}"; BASE="${ARGS[1]}"
# The lane name becomes a folder and a branch: no path, no leading dot or dash.
case "$LANE" in */*|.*|-*|'') usage ;; esac
T="$(cd "$(dirname "$0")/../.." && pwd -P)"
mkdir -p "$DIR"; DIR="$(cd "$DIR" && pwd -P)"; W="$DIR/$LANE"
if [ -d "$W" ]; then echo "$W"; exit 0; fi
git -C "$T" worktree add -q -b "$PREFIX/$LANE" "$W" "$BASE"

# clone <from> <to>: copy-on-write where supported, a plain copy elsewhere.
clone() {
  if cp -cR "$1" "$2" 2>/dev/null; then return 0; fi
  rm -rf "$2"; cp -R "$1" "$2"
}
# copy <path relative to the tree>: only what the source has and the new tree lacks.
copy() {
  if [ -e "$T/$1" ] && [ ! -e "$W/$1" ]; then mkdir -p "$(dirname "$W/$1")"; clone "$T/$1" "$W/$1"; fi
}
copy local.properties                        # Android SDK path (gitignored)
copy apps/android-harness/local.properties
copy node_modules                            # workspace links inside are relative, so they resolve to $W
copy apps/web-harness/node_modules
copy runtimes/web/node_modules
copy tools/node_modules
rm -rf "$W"/apps/web-harness/node_modules/.vite* "$W"/node_modules/.vite*   # vite's cache names the old tree
copy tools/wpt                               # test sources and frozen references
copy runtimes/compose/build                  # warm build outputs
copy converter/build
copy tools/titan/wpt-buckets.json            # the extractor and the web probe need it
# Mark the tree as a lane tree (in git's own folder, so `git status` stays clean).
: > "$(cd "$W" && cd "$(git rev-parse --git-dir)" && pwd -P)/titan-lane"
echo "$W"
