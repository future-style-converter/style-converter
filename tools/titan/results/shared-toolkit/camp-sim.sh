#!/usr/bin/env bash
# camp-sim.sh — run tooling tests in a copy of this tree that LOOKS LIKE the
# campaign tree: it holds its own tools/wpt/refs and its own tools/titan/runs,
# and no TITAN_* variable is set.
#
# Why: a test that is green here (no refs, no runs) and green on CI can still
# be red in the tree where waves are run, because the shared tools prefer the
# tree's own refs and runs over $TITAN_TREE_ROOT / $TITAN_RUNS_ROOT. Two
# "forward use" tests failed exactly that way on 2026-12-18.
#
# usage: camp-sim.sh <campaign-tree> <scratch-dir> [test files, repo-relative]
#   <campaign-tree>  a checkout that has tools/wpt/refs and tools/titan/runs
#                    (read only: files are cloned, never written)
#   <scratch-dir>    must not exist yet; the mirror is built there
#   no test files  = every tools/titan/*.test.mjs
# Pass the test files you care about. The mirror holds only the tooling
# folders and no .git, so with no file list about twenty OLDER tests fail
# (they read apps/, runtimes/ or the git history) and tests that replay old
# commits skip; neither says anything about the shared toolkit.
set -euo pipefail
[ $# -ge 2 ] || { sed -n '2,17p' "$0" >&2; exit 2; }
CAMP=$1; DEST=$2; shift 2
HERE=$(cd "$(dirname "$0")/../../../.." && pwd -P)               # this tree's root
[ -d "$CAMP/tools/wpt/refs" ] && [ -d "$CAMP/tools/titan/runs" ] || { echo "camp-sim: $CAMP has no tools/wpt/refs or no tools/titan/runs" >&2; exit 2; }
[ ! -e "$DEST" ] || { echo "camp-sim: $DEST already exists" >&2; exit 2; }
mkdir -p "$DEST/tools/titan/runs" "$DEST/tools/wpt"
# The tooling folders only; runs/ is taken from the campaign tree below.
rsync -a --exclude runs "$HERE/tools/titan/" "$DEST/tools/titan/"
rsync -a "$HERE/tools/visual/" "$DEST/tools/visual/"
# tools/wpt is not tracked here; copy it only where the tree has one.
if [ -d "$HERE/tools/wpt" ]; then rsync -a --exclude refs "$HERE/tools/wpt/" "$DEST/tools/wpt/"; fi
cp "$HERE/package.json" "$DEST/"
ln -s "$HERE/node_modules" "$DEST/node_modules"
# cp -c clones on APFS (no extra disk); plain -R elsewhere.
clone() { cp -cR "$1" "$2" 2>/dev/null || cp -R "$1" "$2"; }
clone "$CAMP/tools/wpt/refs" "$DEST/tools/wpt/refs"
for r in "$CAMP"/tools/titan/runs/*/; do
  [ -d "${r}sections" ] && clone "${r%/}" "$DEST/tools/titan/runs/$(basename "$r")"
done
cd "$DEST"
if [ $# -eq 0 ]; then set -- tools/titan/*.test.mjs; fi
exec env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT -u TITAN_PYTHON node --test "$@"
