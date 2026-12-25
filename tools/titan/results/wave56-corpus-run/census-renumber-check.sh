#!/usr/bin/env bash
# tools/titan/results/wave56-corpus-run/census-renumber-check.sh <compose-now> <swift-now>
#
# Runs census-renumber-check.py for both natives against the wave-54 base /
# after files and writes census-renumber-check.out.txt next to itself.
#   <compose-now>  runtimes/compose/build/oof-census.now.txt        (written by OutOfFlowContainingBlockTest.kt)
#   <swift-now>    $TMPDIR/oof-census-swift.now.txt                 (written by OutOfFlowContainingBlockTests.swift)
# Exit: the worse of the two checks.
set -uo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../../../.." && pwd)"
BASE="$ROOT/tools/titan/results/wave54-oof-layout"
COMPOSE_NOW="${1:?usage: census-renumber-check.sh <compose-now> <swift-now>}"
SWIFT_NOW="${2:?usage: census-renumber-check.sh <compose-now> <swift-now>}"
rc=0
{
  echo "# census-renumber-check.py over the censuses the two out-of-flow corpus pins wrote — $(date -u +%Y-%m-%dT%H:%MZ),"
  echo "# corpus run of record $(grep -v '^#' "$ROOT/tools/titan/corpus-run-of-record.txt" | grep -m1 .), tree $(git -C "$ROOT" rev-parse --short HEAD)."
  echo "# base / after = tools/titan/results/wave54-oof-layout/census-{compose,swift}.{base,after}.txt"
  for p in compose swift; do
    now="$COMPOSE_NOW"; [[ $p == swift ]] && now="$SWIFT_NOW"
    echo; echo "== $p"
    python3 "$HERE/census-renumber-check.py" "$BASE/census-$p.base.txt" "$BASE/census-$p.after.txt" "$now" | sed "s#$BASE/##g; s#$(dirname "$now")/##g"
    r=${PIPESTATUS[0]}; echo "exit $r"; (( r > rc )) && rc=$r
  done
} > "$HERE/census-renumber-check.out.txt" 2>&1
cat "$HERE/census-renumber-check.out.txt"
exit $rc
