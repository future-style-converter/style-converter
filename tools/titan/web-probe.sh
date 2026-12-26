#!/bin/bash
# tools/titan/web-probe.sh <tree> <run-id> <tests-file> — extract, convert, render (hidden browser) and score
# only the listed tests, for web. The list holds one corpus path per line ("css/<section>/...html").
# Results: <tree>/tools/titan/runs/<run-id>/sections/<section>/ (manifest.json, screenshots, per-test IR),
# one log per section beside them. One probe at a time on this host (build-queue.sh).
#
# It narrows the tree's wpt-buckets.json while it runs and puts it back after,
# so it only runs in a tree lane-tree.sh made, never in a shared checkout.
#
# Exit: 0 every section ran; 1 a section failed; 2 usage, or a listed test is not bucket A.
set -uo pipefail
usage() { echo "usage: web-probe.sh <lane tree> <run-id> <tests-file>" >&2; exit 2; }
[ $# -eq 3 ] || usage
HERE="$(cd "$(dirname "$0")" && pwd -P)"
W="$(cd "$1" 2>/dev/null && pwd -P)" || usage
RUN="$2"; LIST="$3"
case "$RUN" in *[!A-Za-z0-9._-]*|.*|'') usage ;; esac
[ -s "$LIST" ] || { echo "web-probe.sh: empty or missing test list: $LIST" >&2; exit 2; }
LIST="$(cd "$(dirname "$LIST")" && pwd -P)/$(basename "$LIST")"
G="$(cd "$W" && cd "$(git rev-parse --git-dir 2>/dev/null)" 2>/dev/null && pwd -P)"
[ -f "$G/titan-lane" ] || { echo "web-probe.sh: not a lane tree (make one with tools/titan/lane-tree.sh): $W" >&2; exit 2; }
# Queue first; the second entry does the work.
if [ "${TITAN_PROBE_QUEUED:-}" != 1 ]; then exec env TITAN_PROBE_QUEUED=1 bash "$HERE/build-queue.sh" web bash "$HERE/web-probe.sh" "$W" "$RUN" "$LIST"; fi

B="$W/tools/titan/wpt-buckets.json"
[ -f "$B" ] || { echo "web-probe.sh: no $B (tools/titan/bucket-wpt.mjs writes it)" >&2; exit 2; }
# A probe killed hard (SIGKILL) ran no trap: the list is still narrowed and the
# full one lies beside it. Put it back first, or the copy below would replace
# the only full list with the narrowed one.
if [ -f "$B.full" ]; then
  echo "web-probe.sh: an earlier probe was killed; restoring the full list from $B.full" >&2
  mv -f "$B.full" "$B" || exit 2
fi
# Copied under another name first, so that a .full is always a whole list.
cp "$B" "$B.full.tmp" && mv -f "$B.full.tmp" "$B.full" || exit 2
trap 'mv -f "$B.full" "$B"' EXIT; trap 'exit 130' INT TERM HUP
# Narrow bucket A to the listed tests; a test that is not there is refused.
node -e '
const fs = require("fs");
const [buckets, list] = process.argv.slice(1);
const m = JSON.parse(fs.readFileSync(buckets));
const want = new Set(fs.readFileSync(list, "utf8").split("\n").map((s) => s.trim()).filter(Boolean));
const a = m.buckets.A.filter((t) => want.has(t));
const miss = [...want].filter((t) => !a.includes(t));
if (miss.length) { console.error("web-probe.sh: not bucket-A tests: " + miss.join(", ")); process.exit(2); }
m.buckets.A = a;
fs.writeFileSync(buckets, JSON.stringify(m));
' "$B" "$LIST" || exit 2

OUT="$W/tools/titan/runs/$RUN"; mkdir -p "$OUT"
rc=0
for sec in $(awk -F/ 'NF>2{print $2}' "$LIST" | sort -u); do
  (cd "$W" && bash tools/titan/section-runner.sh "$sec" --web-only --run-id "$RUN") > "$OUT/web-probe-$sec.log" 2>&1
  code=$?
  echo "$sec rc=$code"
  [ "$code" -eq 0 ] || rc=1
done
# One line per scored test: test, comparison, PASS or FAIL, ssim.
for f in "$OUT"/sections/*/manifest.json; do
  [ -f "$f" ] || continue
  node -e '
const m = JSON.parse(require("fs").readFileSync(process.argv[1]));
for (const [t, r] of Object.entries(m.wpt?.results || {}))
  for (const [k, x] of Object.entries(r.browserRef?.diffs || {})) console.log(t, k, x.wptPass ? "PASS" : "FAIL", x.ssim);
' "$f"
done
exit $rc
