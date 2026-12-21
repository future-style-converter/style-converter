# Verify — lane adjudicate (close-out review, 2026-12-18)

Independent re-run of the skeptic round (S1–S7) against the files as they
stand. Nothing in the lane was edited; scratch was under `mktemp -d`.

Files checked (sha256, equal to the note's FILES block):

```
cf3b2e2c…cdebe3d1  tools/titan/adjudicate.mjs        (99 lines)
4678a674…5198937f  tools/titan/adjudicate-lib.mjs    (278 lines)
5029ce4d…1e11c6f2  tools/titan/adjudicate.test.mjs   (388 lines)
c615e494…733b6067  tools/titan/fixtures/adjudicate/README.md
34d72df1…3263418e  tools/titan/fixtures/adjudicate/goldens.json
```

## 1. Verdicts

| id | verdict | what I ran and saw |
|---|---|---|
| S1 | fixed | The five repro argv all exit 2 with 0 bytes of stdout: `REFUSED — --base given more than once` (x2), `--geometry …`, `--exp …`, `--wave …`. Also exit 2: `--exp P --wave 55` (not both), `--wave 55 --wave`, `--wave=55` (unknown flag). Removing the repeated-flag line in a scratch copy fails test 12. |
| S2 | fixed | 320401-byte read-out: to a file exit 0; `\| head -1` exit 0 with 0 bytes of stderr; `set -o pipefail … \| grep -m1` returns 0. The tracked case (`score-stage1.json --wave 55 \| head -1`) now has 0 bytes of stderr (its exit 1 is the record's own verdict). A failing verdict piped to `head -1` still exits 1. A slow reader (`\| (sleep 1; cat)`) receives all 320401 bytes. Full output is byte-equal to the frozen copy's. Mutant `console.log` → `process.stdout.write` fails test 15. |
| S3 | fixed | Frozen copy (from `git archive`, scratch mirror) and shared CLI on the repro: stdout, stderr and exit byte-equal; `  L  undefined: f → P (not a corpus cell — read elsewhere)`, `ADJUDICATION: R1–R5 hold`, exit 0. Dropping `String()` fails test 3. |
| S4 | fixed | The repro exits 2: `REFUSED — tools/titan/results/wave55-gate/geometry-final.json is not an expectations.json plan: expected is missing`. Each shape the finding lists (plan with no lanes / no expected, plan or score `null`, score with no lists / no totals, geometry with no rows, a row with no line, a retirement check with no units) exits 2 naming the file. Skipping any of the three CLI shape calls fails test 12. Shapes the finding did not list still crash — see N1; and the checks refuse some inputs the frozen copy adjudicated — see N2. |
| S5 | fixed | The control and the eight mutants, applied with the finding's own `mut()` to a scratch copy: control fails 4 and 16; R4 verdict half → 7; R5 list membership → 8; R2 unmeasured-now → 5; R2 newly-measured → 5; movers-0 cur side → 10; GEOMETRY PAIR base → 10; R6 PASS not required → 9; R6 line suffix not required → 9. A no-op mutation passes 18/18. Other mutants of mine still survive — see N3. |
| S6 | fixed | `adjudicate-lib.mjs:40` is `import { PLATFORMS, revertedDecisions } from './gate-common.mjs';`; no local `PLATFORMS =`, no inlined `exp.probeDecisions.reverted` in a rule (line 94–95 is the shape check). Test 18 pins that exact import line. G1/G2/G3 unchanged. |
| S7 | fixed | The note's FOLLOW-UPS (lines 210–221) now lists the `geometry-gate.py` hints and the `--movers 0.005 … (scoreReadout / corpusSnapshotSource)` wording; the output text is unchanged (GEOMETRY PAIR refusal still printed verbatim, exit 2). |

## 2. Tests

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/adjudicate.test.mjs
  # tests 18   # pass 18   # fail 0   # skipped 0
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/adjudicate.test.mjs
  # tests 18   # pass 18   # fail 0   # skipped 0
```

`# tests` is equal (18 = 18). Six sequential repeats and four concurrent
runs: 18/18 every time.

## 3. Goldens

| row | result |
|---|---|
| G1 | `node tools/titan/adjudicate.mjs tools/titan/results/wave55-gate/score-final.json --geometry tools/titan/results/wave55-gate/geometry-final.json --wave 55` → exit 0, stderr 0 B, `cmp` IDENTICAL to `wave55-gate/final/adjudicate-final.txt` (sha256 44c6a944…dbfa, 19177 B). |
| G2 | `… wave54-gate/score-final.json --geometry wave54-gate/geometry-final.json --exp wave54-plan/expectations.json --base wave54-open` → exit 0, stderr 0 B, `cmp` IDENTICAL to `wave54-gate/adjudicate-final.txt` (sha256 f1ffbdfd…454c, 24583 B). |
| G3 | Test 3 (14 synthetic cases, frozen blob 54e02a38…, sha256 262d22c3… — both digests re-checked) passes in both environments. Separately I ran frozen vs shared by hand on S3's input, the 3000-prediction record, and a record with `%s %d %%` in lane and cell names: byte-equal each time. |

All eight golden inputs and records are tracked (`git ls-files --error-unmatch`).

## 4. Ignored files and per-wave folders

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: no `!!`
line at all. The lane's paths show only as `??`. `git status --short` has no
line other than `??` (no tracked file modified anywhere), and nothing is
listed under `tools/titan/results/wave5*`. No `wave56-*` folder exists in W.
Re-checked after all my runs.

## 5. New findings (none blocks; all minor or nit)

**N1 (minor) — wrong-shape inputs the checks do not cover still crash with
exit 1 and nothing on stdout.** Four shapes: `probeDecisions.reverted[].withdrawnPredictions`
or `.mustNotMoveAfter` that is not a list; `degenerateRetirementCheck.units`
with no entry (or a non-list) for the platform of a degenerate gain whose
geometry row PASSes. The frozen copy crashes on the same lines with the same
exit 1, so this is not a regression; it contradicts the note's CLI line
("exit 2 = … valid JSON of the wrong shape") and the lib comment at lines
59–61. The wave-55 plan writes `units.web: []` explicitly, so the real plan
is unaffected.

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
D=$(mktemp -d) && cd "$D" && node -e 'const fs=require("fs");const z={passing:0,measured:0},o={passing:0,measured:1};const base={prev:"o",cur:"f",gained:[],lost:[],movers:[],newlyMeasured:[],unmeasuredNow:[],missingSections:[],columnShorts:[]};fs.writeFileSync("score.json",JSON.stringify({...base,totals:{prev:{web:z,ios:z,android:z},cur:{web:z,ios:z,android:z}}}));fs.writeFileSync("gain.json",JSON.stringify({...base,totals:{prev:{web:z,ios:o,android:z},cur:{web:z,ios:o,android:z}},gained:[{test:"css/css-x/d.html",platform:"ios",prev:0.9,cur:0.99,prevPass:false,curPass:true}]}));const exp={expected:{lost:[],unmeasuredNow:[],newlyMeasured:[]},lanes:{L:{predictions:[]}}};fs.writeFileSync("a.json",JSON.stringify({...exp,probeDecisions:{reverted:[{run:"p",unit:"U",lane:"L",withdrawnPredictions:"css-x/a.html web"}]}}));fs.writeFileSync("b.json",JSON.stringify({...exp,degenerateByConstruction:["css/css-x/d.html"],degenerateRetirementCheck:{lane:"L",script:"p.py",lineEndsWith:"OK",units:{android:["U1"]},keys:{"css-x/d.html":"d"}}}));fs.writeFileSync("geo.json",JSON.stringify({run:"f",base:"o",rows:[{script:"p.py",key:"d ios",verdict:"PASS",line:"d ios OK"}]}))'
node "$W/tools/titan/adjudicate.mjs" score.json --exp a.json --base o; echo "exit $?"                       # TypeError … .map is not a function, exit 1
node "$W/tools/titan/adjudicate.mjs" gain.json --exp b.json --base o --geometry geo.json; echo "exit $?"   # TypeError … reading 'join', exit 1
```

**N2 (minor) — the S4 checks refuse inputs the frozen copy adjudicated with
exit 0; the note and the lib comment say otherwise.** The lib says (lines
62–63) the checks cover "only what the rules below dereference, so every
record the frozen copy read still passes", and DEVIATIONS says "the frozen
copy crashed with exit 1". Not so for: a plan with no `expected.unmeasuredNow`
/ `expected.newlyMeasured` (frozen: `new Set(undefined)`, holds, exit 0); a
`degenerateRetirementCheck: {}` when no degenerate gain shows up; a lane that
is an array; a geometry JSON with no `rows` when R6 never reads it; a row
with a non-string `line` that R6 never matches (frozen retires the gain,
exit 0). All fail closed (exit 2), and every real input passes the checks: I
ran them over all 8 plans, 43 score JSONs and 9 geometry JSONs under
`results/wave5*-{gate,plan}` in W and in CAMP — zero refusals; and
`geometry/gate.py:186-197` always writes a string `line`. So it is a wording
and DEVIATIONS gap, not a broken record.

```
# in the N1 scratch dir
node -e 'require("fs").writeFileSync("c.json",JSON.stringify({expected:{lost:[]},lanes:{L:{predictions:[]}}}))'
M=$(mktemp -d) && (cd "$W" && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan/results/wave55-gate/adjudicate.mjs | tar -x -C "$M")
node "$M/tools/titan/results/wave55-gate/adjudicate.mjs" score.json --exp c.json --base o; echo "frozen exit $?"   # R1–R5 hold, exit 0
node "$W/tools/titan/adjudicate.mjs" score.json --exp c.json --base o; echo "shared exit $?"                        # REFUSED … expected.unmeasuredNow is not a list, exit 2
```

**N3 (minor) — test gaps left after S5.** With the finding's `mut()` these
mutants give `# pass 18 # fail 0`:

```
mut "movers-0 guard: prev side dropped" 'if (listedPrev !== measuredOn(score.totals.prev) || ' 'if ('
mut "R5: gained alone is a move"        "cell.list === 'gained' || " ''
mut "R5: unmeasuredNow alone"           "cell.list === 'unmeasuredNow' || " ''
mut "R5: newlyMeasured alone"           "cell.list === 'newlyMeasured' || " ''
mut "R4: gating with no floor enforced" 'if (p.gating && p.floor != null) {' 'if (p.gating) {'
```

The first is not equivalent (the unmutated library refuses a record short on
the prev side only: exit 2, "0 cells listed against 2 scored on o"), and the
note's TESTS item 10 says "each side of the --movers 0 count alone" although
only the cur side is tested alone (`makeScore`'s `totalsDelta` moves both
sides). The `gained` one is the same class as the `lost` case S5 named (a
flip inside the score tolerance). The other mutants I tried all fail a test
(GEOMETRY PAIR run, R4 floor half, lane mustNotMove, R3 sections, R6 honesty
list, R6 reverted unit, non-gating enforced, exit always 0, each CLI shape
call, the repeated-flag line, `String()`).

**N4 (nit) — stale lines in the note's FILES block.** "Forward-use grep … 8
hits (adjudicate.mjs:10,16,19-22; adjudicate-lib.mjs:28,37). Test 15 enforces
this." The hits are now at adjudicate.mjs:11,17,20-23 and
adjudicate-lib.mjs:28,42 (still 8, still all comment lines), and the test is
number 17. `grep -nE 'wave[0-9]{2}' tools/titan/adjudicate.mjs tools/titan/adjudicate-lib.mjs`.

**N5 (nit) — an empty `--base ""` is dropped without a word when the plan has
a base.** `node tools/titan/adjudicate.mjs tools/titan/results/wave55-gate/score-final.json --wave 55 --base ""`
→ exit 0, "R1–R5 hold" (`chooseBase` treats `''` as absent). Not from a fix;
a typed empty value is not a contradiction anyone would rely on.

## Summary

S1–S7: all seven fixed as claimed; no fix hid a finding. Tests 18/18 in both
environments with an equal count; G1 and G2 byte-identical; G3 green. The
ignored-files check is clean and no per-wave file changed. Five new items,
none blocking: N1 and N2 are the two sides of the S4 fix (it does not cover
every shape, and it refuses a few the frozen copy accepted), N3 is remaining
test coverage, N4 and N5 are nits.
