# lanekit closing check (verify5), 2026-12-21

| item | verdict | command that shows it |
|---|---|---|
| verify4 S1: `--json` into this tree's own `tools/titan/runs` unpinned (U11, U19) | closed | mirror under mktemp -d (tar of the repro's file list), sed on `lanekit.mjs` line 245, `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/lanekit.test.mjs`: base 62 tests / 18 pass / 0 fail; U11 `not ok 9` (17 pass, 1 fail); U19 `not ok 9` (17 pass, 1 fail) |

lanekit.mjs sha256 fc33d4d3... and lanekit.test.mjs faf3d072... match the note (test-only fix).

## Test lines (tools/titan/lanekit.test.mjs)
1  local inputs:  # tests 62  pass 62  fail 0  skipped 0
2  CI-like:       # tests 62  pass 18  fail 0  skipped 44
2b CI-python:     # tests 62  pass 59  fail 0  skipped 3
3  campaign-like: # tests 62  pass 61  fail 0  skipped 1
"# tests" equal (62).

## Goldens
Local golden tests 60-62 (cbb, positioned-parent-slot stdout+json, counter-suffix-rows) ok in env 1 (IDENTICAL). No tool byte changed since the recorded proofs.txt.
Not checked: proofs.sh.txt itself was not executed (its row 9 links into $TITAN_RUNS_ROOT, note m-e).

## Minor (not blocking)
m-a, m-b, m-c, m-d surviving low-realism mutants from verify4 remain as the note records; m-e is the proofs.sh.txt link caveat.

## Tree checks
status minus `?? tools/titan`: empty; no symlinks under tools/titan/fixtures; W/tools/titan/runs absent; CAMP only read. Scratch mirror left under mktemp (removal was blocked by a safety check).
