#!/bin/bash
# webpages.sh <lane tree> <run id> [tests file] — extract, convert and draw the ordinary pages for web (hidden browser), then split the documents for the natives.
S=$(cd "$(dirname "$0")" && pwd -P); T=$1; RUN=$2; L=${3:-$S/pages-tests.txt}
bash $S/webprobe.sh $T $RUN $L; rc=$?
I=$T/tools/titan/runs/$RUN/sections/ordinary-pages; node <repo>/tools/titan/split-combined-ir.mjs --in $I/out/tmpOutput.json --out $I/per-test-ir | tail -1
ls $I | tr '\n' ' '; echo; ls $I/per-test-ir 2>/dev/null | wc -l; exit $rc
