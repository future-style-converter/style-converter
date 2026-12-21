# Verify 2 — lane adjudicate (last review round, 2026-12-18)

Independent re-run of `verify.md` (N1–N5) after the builder's VERIFY ROUND,
plus a fresh read of what that round changed. Nothing in the lane was edited.
Mutants ran on a mirror copy under `mktemp -d` (the lane files,
`gate-common.mjs`, `fixtures/adjudicate/` and the nine tracked golden inputs),
never in place. Host: macOS, node v22.21.0. No node 24 and no container
runtime are available here, so the CI figures below are the
`env -u … TITAN_PYTHON=/nonexistent` run on this machine; ubuntu / node 24
behaviour was reasoned from the code, not run.

Files checked (sha256, equal to the note's FILES block):

```
7b7ee21b…8928624b  tools/titan/adjudicate.mjs        (94 lines)
7cd598f7…f1f37b48  tools/titan/adjudicate-lib.mjs    (230 lines)
cf8ee521…092e986   tools/titan/adjudicate.test.mjs   (406 lines)
c615e494…733b6067  tools/titan/fixtures/adjudicate/README.md
34d72df1…3263418e  tools/titan/fixtures/adjudicate/goldens.json
```

## 1. Verdicts on verify.md

| id | verdict | what I ran and saw |
|---|---|---|
| N1 | fixed | Both repro commands as written: exit 2, 0 bytes of stdout, exactly one stderr line (`REFUSED — could not finish: TypeError: (d.withdrawnPredictions \|\| []).map is not a function (exit 2; TITAN_DEBUG=1 prints the stack)` and `… reading 'join' …`). The class is closed by the one catch-all, not per shape: a score / plan / geometry file holding `null`, `[]`, `5`, `"x"`, `0`, `false`, `{}`, an empty file, a directory, an unreadable file or a missing file all exit 2 with empty stdout (33 combinations run; none exits 1). Mutants: catch-all bypassed fails tests 12, 13, 14, 16; catch-all returning 1 fails 3, 12, 13, 14, 16; read-out printed before the throw fails 14 (and 4–9, 18). |
| N2 | fixed | The repro: frozen exit 0, shared exit 0, stdout and stderr byte-equal (`ADJUDICATION: R1–R5 hold`). No `*ShapeError` function is left in either file. Re-adding a plan shape refusal fails tests 3 and 14; re-adding a geometry one fails test 3. Wider check that the shared tool refuses nothing the frozen copy reads: see section 5 (816 real-input pairs and 800 random records, all byte-equal). The note's DEVIATIONS and the lib comment (lines 59–65) now say what is true. |
| N3 | fixed | The five mutants with verify.md's exact strings, on the mirror: prev side of the --movers 0 guard dropped → fails test 10; R5 `gained` / `unmeasuredNow` / `newlyMeasured` membership dropped → each fails test 8; a gating row with no floor enforced → fails tests 3 and 7. An identity edit passes 18/18. TESTS item 10 now matches the test. Two more gaps of the same kind remain — M1, M2 below. |
| N4 | fixed | `grep -nE 'wave[0-9]{2}'` on the two tool files: 8 hits at adjudicate.mjs:12,18,21,22,23,24 and adjudicate-lib.mjs:29,42, all comment lines, as the note now says; test 17 is the one that enforces it. |
| N5 | fixed | `… score-final.json --wave 55 --base ""` → exit 2, `REFUSED — --base given an empty value`, 0 bytes of stdout. Same for `--geometry ""` and `--wave ""`. Removing the line fails test 12. Listed under DEVIATIONS with the frozen copy's behaviour. |

First-round items, re-run because this round replaced the S4 fix:

| id | verdict | evidence |
|---|---|---|
| S1 | fixed | the five argv → exit 2, 0 B stdout, `--base` / `--geometry` / `--exp` / `--wave given more than once`; removing the line fails test 12. |
| S2 | fixed | `score-stage1.json --wave 55 \| head -1` → 0 B stderr (exit 1 is that record's verdict); G1 piped to `head -c 1` → exit 0, 0 B stderr; a failing verdict piped stays 1, a refusal piped stays 2; stdout closed (`>&-`) keeps 0 / 1. `console.log` → `process.stdout.write` fails test 15. |
| S3 | fixed | differential case `oddCells`: frozen 0, shared 0, equal bytes; dropping `String()` fails test 3. |
| S4 | fixed | the repro (`--exp …/geometry-final.json`) → exit 2, one line, empty stdout — now through the catch-all (see M5 for the wording). |
| S5 | fixed | the eight mutants: R4 verdict half → 7; R5 `lost` membership → 8; R2 allow-lists → 3, 5 (each); cur side → 10; GEOMETRY base → 10; R6 PASS → 9; R6 suffix → 9. |
| S6 | fixed | lib line 40 is the gate-common import; inlining PLATFORMS fails test 18. |
| S7 | fixed | FOLLOW-UPS lines 245–254 list both hints; the GEOMETRY PAIR refusal is still printed verbatim, exit 2. |

## 2. Tests

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/adjudicate.test.mjs
  # tests 18   # pass 18   # fail 0   # skipped 0
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/adjudicate.test.mjs
  # tests 18   # pass 18   # fail 0   # skipped 0
```

`# tests` is equal (18 = 18). Also 18 registered in every other environment
tried: five sequential repeats and six concurrent runs (18/18 each); cwd `/`;
`env -i` with no git identity (18/18); `env -i` with only node on PATH
(17 pass, 1 skipped — test 15, no bash — still `# tests 18`). The test file
calls no git, names no run dir, and has no `runs/wave<NN>-` literal on a code
line.

## 3. Goldens

| row | result |
|---|---|
| G1 | `node tools/titan/adjudicate.mjs tools/titan/results/wave55-gate/score-final.json --geometry tools/titan/results/wave55-gate/geometry-final.json --wave 55` → exit 0, stderr 0 B, `cmp` IDENTICAL to `wave55-gate/final/adjudicate-final.txt` (sha256 44c6a944…dbfa, 19177 B). Also identical from a `mktemp` cwd with absolute paths. |
| G2 | `… wave54-gate/score-final.json --geometry wave54-gate/geometry-final.json --exp wave54-plan/expectations.json --base wave54-open` → exit 0, stderr 0 B, `cmp` IDENTICAL to `wave54-gate/adjudicate-final.txt` (sha256 f1ffbdfd…454c, 24583 B). |
| G3 | Test 3 green in both environments; frozen blob 54e02a38… and sha256 262d22c3… re-checked. I printed what each of the 14 cases reaches in both copies: `allHold` 0 / five ok; `r1r2r3` 1 / FAIL R1 R2 R3; `r4r5` 1 / FAIL R4 R5; `r6retired` RETIRED; five R6 cases DEGENERATE; `order`, `thresholded`, `geometryPair` exit 2 with their own refusal; `oddCells`, `frozenAccepts` 0. So the row is not vacuous: no case passes by both sides refusing alike. |

All nine golden inputs and records are tracked.

## 4. Ignored files and per-wave folders

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: no `!!`
line (0). The lane's four paths show as `??` only. `git status --short` has
no line other than `??` (no tracked file modified), nothing under
`tools/titan/results/wave5*`, no `wave56-*` folder in W. Re-checked after all
my runs; the five lane digests are unchanged.

## 5. Fresh read of this round — what I ran

- **Real inputs, frozen vs shared.** Every score JSON (37 distinct), plan (8)
  and geometry JSON (12) under `results/wave5*-{gate,plan}` in W and CAMP
  (read only), each score × plan × {no geometry, a matching geometry, one
  mismatched geometry}: 816 pairs. 812 byte-equal on stdout + stderr + exit
  (668 refusals, 131 exit 1, 17 exit 0). The other 4 are the frozen copy
  truncating its own piped output (M8); written to files they are byte-equal
  too (563204 B and 272413 B).
- **Random valid-shaped records, frozen vs shared**, outputs to files: 400
  with seed 7 (360 exit 1, 40 refusals) and 400 tuned to hold with seed 11
  (112 exit 0, 243 exit 1, 45 refusals): 800 of 800 byte-equal. The generator
  covers downward moves, P→f predictions, floors of 0 and null, demoted rows,
  withdrawn and held cells, degenerate entries with and without `css/`,
  reverted units, the honesty list, wrong-pair geometry, plan base vs flag.
- **37 mutants of the two tool files**, each on the mirror. 33 fail at least
  one test. Survivors: `chooseBase` flag-before-plan (equivalent: a
  disagreement is refused earlier), R4 `typeof` dropped (equivalent for any
  floor above 0), and M1, M2 below.
- Nothing serious found: no wrong verdict or number, no exit 1 that is not a
  verdict, no silent pass on an input a wave produces, no write outside
  stdout / stderr, the test count is static.

## 6. New minor items (10; none blocks)

**M1 — R5's downward direction is not pinned.** Dropping `Math.abs` (a
must-not-move cell that FALLS by more than the tolerance then holds) passes
18/18. The code is right (`0.99 → 0.96` as a mover is MOVED, exit 1 — run on
the real library; and the fuzz differential covers it against the frozen
copy), but no test would catch the regression, and a fall is the case R5
exists for. Every R5 test case moves upward or goes through list membership.

```
mut "R5 no abs" 'Math.abs((cell.cur ?? 0) - (cell.prev ?? 0)) > MNM_TOLERANCE' '((cell.cur ?? 0) - (cell.prev ?? 0)) > MNM_TOLERANCE'   # pass 18, fail 0
# one line in test 8 closes it:
#   assert.equal(run(makeScore({ movers: [cell('b', 'ios', 0.973, 0.97)] }), exp).exit, 1);
```

**M2 — R4 with a gating `to: f` prediction is not pinned.**
`const wantPass = /^P/.test(p.to);` → `const wantPass = true;` passes 18/18
(neither record nor any test has a gating, floored prediction that expects a
fail verdict). Tied to the R4 floor follow-up the CONTRACT already names.

**M3 — test 14 goes red when `TITAN_DEBUG` is exported.**
`TITAN_DEBUG=1 node --test tools/titan/adjudicate.test.mjs` → `not ok 14`,
pass 17, fail 1: the child inherits the variable, prints the stack, and the
one-line regex fails. CI and this machine do not set it, but the refusal line
itself tells the operator to set it. `runNode` should pass an env without
`TITAN_DEBUG` (the same may hold for other lanes' catch-all tests).

**M4 — a `--geometry` file whose JSON is `null`, `0` or `false` reads as "no
--geometry".** Exit 0 and R6 prints "no --geometry JSON" although one was
named. The frozen copy does the same, R6 never changes the exit code, and
`geometry/gate.py` writes an object, so no wave produces it.

**M5 — the catch-all line does not name the offending file.** The S4 repro
now prints `REFUSED — could not finish: TypeError: Cannot read properties of
undefined (reading 'lost')`; the removed shape check said which file was not
a plan. The price of one catch-all; wording only.

**M6 — a must-not-move key that is not in the scorer's form can never move.**
`mustNotMove: ["css/css-x/b.html web"]` (a `css/` prefix, or any typo) is
counted in "must-not-move cells N" and skipped as "scored on neither side",
while the same cell without the prefix is MOVED. Frozen behaviour, same
bytes; it is not in FOLLOW-UPS and belongs with the plan-build schema check.

**M7 — note drift.** MUTATIONS still lists S4a–S4c (mutants of the shape
checks this round deleted) and SKEPTIC ROUND S4 still reads "New lib shape
checks", with the correction only further down under N2. The "every restore
matched e8f09e45… / f4eaff84…" digests are the build round's, not the files'
current ones.

**M8 — one difference from the frozen copy is not in DEVIATIONS.** The frozen
copy calls `process.exit()` right after `console.log`, so on a pipe it drops
everything past the pipe buffer (4 of my 816 real-input pairs: 112–480 KB
arrived out of 563 KB). The shared CLI sets `process.exitCode` and delivers
all of it. Better behaviour, and the note's "as in the frozen copy" is true
only for output under ~64 KB or written to a file. Consequence for whoever
extends test 3: keep differential cases small or compare through files.

**M9 — the test leaves its temp dirs behind** (`adjudicate-*`,
`adjudicate-mirror-*`, `adjudicate-link-*` under `os.tmpdir()`, a few KB plus
one ~300 KB plan per run).

**M10 — the library's `chooseBase(exp, '')` still reads an empty flag as
absent.** The CLI refuses it first, so only a caller that imports the library
(readout) can reach it.

Not this lane's file, for the orchestrator: `loadPlan` / `planPath` print the
plan path resolved (`cannot read plan /private/var/…/empty.json`), where §2
asks for paths as typed.

## Summary

N1–N5: all five fixed, and no fix hid its finding; S1–S7 still fixed after
the S4 mechanism changed. Tests 18/18 in both environments with an equal
count; G1 and G2 byte-identical; G3 green and shown to reach every branch it
names. Ignored-files check clean, no per-wave or tracked file changed.
Nothing serious. Ten minor items; M1 (the downward half of R5 has no test)
is the one worth a line of test before this lane is relied on for years.
