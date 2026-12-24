# Skeptic findings — lane `adjudicate`

Reviewed 2026-12-18 on `tooling/shared-gate-toolkit` (HEAD 919db670), node v22.21.0.
Owned-file digests at review time match the lane note (adjudicate.mjs e8f09e45…,
adjudicate-lib.mjs f4eaff84…, adjudicate.test.mjs aa94b206…, goldens.json 34d72df1…,
fixtures README c615e494…) and were unchanged when the review ended. Every mutation
below was applied to a COPY under a temp dir; no file of the lane was edited.

Verdict: the rule bodies are a faithful port. On every real input I could build
(89 runs of frozen vs shared: all tracked wave-53/54/55 score and geometry files,
three new run pairs, three section subsets, three waves' plans) stdout, stderr and
exit are byte-equal. The findings are in the CLI layer and in test coverage:
1 major, 6 minor, 0 blocking.

In the commands below:

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
```

## Findings

### S1 (major) — a repeated value flag is silently accepted, including one with no value

Contract §2 Parameters: "A flag given without its value is a usage error (exit 2),
never silently eaten." The frozen wave-55 and wave-54 copies exit 2 on all of
these; the shared CLI exits 0 and adjudicates against the FIRST value.

```
cd "$W"
G54=tools/titan/results/wave54-gate; G55=tools/titan/results/wave55-gate
P54=tools/titan/results/wave54-plan/expectations.json; P55=tools/titan/results/wave55-plan/expectations.json
node tools/titan/adjudicate.mjs $G54/score-final.json --exp $P54 --base wave54-open --base > /dev/null; echo "exit $?"
node tools/titan/adjudicate.mjs $G55/score-final.json --wave 55 --geometry $G55/geometry-final.json --geometry > /dev/null; echo "exit $?"
node tools/titan/adjudicate.mjs $G54/score-final.json --exp $P54 --exp $P55 --base wave54-open | tail -1          # two plans
node tools/titan/adjudicate.mjs $G55/score-final.json --wave 55 --wave 54 | tail -1
node tools/titan/adjudicate.mjs $G54/score-final.json --exp $P54 --base wave54-open --base wave53-final | tail -1
```

Each exits 0 (the last three print `ADJUDICATION: R1–R5 hold`). Expected: exit 2 with the
usage line. The third is the one that matters: two plans typed, the verdict is
read against the first, nothing says the second was dropped (swap the two and it
refuses, because the wave-55 plan's `base` contradicts `--base`).

Cause: `takeFlag` reads the first occurrence only (`argv.indexOf`), `positionals`
skips every occurrence, and the unknown-flag filter lets a known name through any
number of times. The loop at adjudicate.mjs:52 ("every value flag is checked
first") therefore checks one occurrence per flag. A lane-local fix is a count per
`VALUE_FLAGS` entry in `run()`; the note's CLI section ("exit 2 = … a flag with no
value") is not true as written. Test 12 has no repeated-flag case.

### S2 (minor) — a closed pipe turns a holding verdict into exit 1 plus a stack trace

The frozen copy prints with `console.log` (write errors on stdout are ignored);
the shared CLI does one `process.stdout.write`, so EPIPE is an unhandled `error`
event. Only when the output is larger than the pipe buffer (64 KB on macOS).

```
D=$(mktemp -d) && cd "$D" && node -e 'const fs=require("fs");const z={passing:0,measured:0};fs.writeFileSync("score.json",JSON.stringify({prev:"o",cur:"f",totals:{prev:{web:z,ios:z,android:z},cur:{web:z,ios:z,android:z}},gained:[],lost:[],movers:[],newlyMeasured:[],unmeasuredNow:[],missingSections:[],columnShorts:[]}));fs.writeFileSync("exp.json",JSON.stringify({base:"o",expected:{lost:[],unmeasuredNow:[],newlyMeasured:[]},lanes:{L:{predictions:Array.from({length:3000},(_,i)=>({cell:`css-x/p${i}.html web`,from:"f",to:"P",confidence:"LOW"}))}}}))'
node "$W/tools/titan/adjudicate.mjs" score.json --exp exp.json > full.txt; echo "to a file: exit $?"
bash -c "node '$W/tools/titan/adjudicate.mjs' score.json --exp exp.json 2>err.txt | head -1; echo \"piped: exit \${PIPESTATUS[0]}\"; grep -m1 EPIPE err.txt"
```

To a file: exit 0, `ADJUDICATION: R1–R5 hold`. Piped to `head -1`: exit 1,
`Error: write EPIPE`. The frozen copy on the same input and pipe exits 0. With tracked inputs the trace shows on
`node tools/titan/adjudicate.mjs tools/titan/results/wave55-gate/score-stage1.json --wave 55 | head -1`
(exit 1 either way there, 497 bytes of trace on stderr against 0 for the frozen copy).
It fails closed, so minor; under `set -o pipefail` a read-out that pipes into
`head` or `grep -m1` would read a holding record as broken.

### S3 (minor) — a prediction row whose `cell` is not a string crashes; the frozen copy reads it out

The one rule-body rewrite is `isCorpusCell` (adjudicate-lib.mjs:52, a suffix test
in place of the frozen `/ (web|ios|android)$/.test(p.cell)`). The regex coerces a
missing or non-string `cell`; `name.endsWith` throws. The note says every rule
body is the frozen file's "byte for byte" and does not list this.

```
D=$(mktemp -d) && cd "$D" && node -e 'const fs=require("fs");const z={passing:0,measured:0};fs.writeFileSync("score.json",JSON.stringify({prev:"o",cur:"f",totals:{prev:{web:z,ios:z,android:z},cur:{web:z,ios:z,android:z}},gained:[],lost:[],movers:[],newlyMeasured:[],unmeasuredNow:[],missingSections:[],columnShorts:[]}));fs.writeFileSync("exp.json",JSON.stringify({expected:{lost:[],unmeasuredNow:[],newlyMeasured:[]},lanes:{L:{predictions:[{from:"f",to:"P",note:"a prediction row with no cell key"}]}}}))'
M=$(mktemp -d) && (cd "$W" && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan/results/wave55-gate/adjudicate.mjs | tar -x -C "$M")
node "$M/tools/titan/results/wave55-gate/adjudicate.mjs" score.json --exp exp.json --base o | grep -E 'not a corpus|ADJUD'; node "$W/tools/titan/adjudicate.mjs" score.json --exp exp.json --base o; echo "shared exit $?"
```

Frozen: `  L  undefined: f → P (not a corpus cell — read elsewhere)`, `R1–R5 hold`,
exit 0. Shared: `TypeError: Cannot read properties of undefined (reading 'endsWith')`,
exit 1. No wave-53/54/55 plan has such a row (the real-input differential is
clean), so this is an input-unlike-wave-55 difference only.

### S4 (minor) — valid JSON of the wrong shape still ends in a stack trace with exit 1

adjudicate.mjs:37-38 says an unreadable input "is a refusal (exit 2), not a stack
trace (which exits 1 and reads as 'a rule broke')". That holds for a missing file
and for non-JSON, not for the wrong file:

```
cd "$W" && node tools/titan/adjudicate.mjs tools/titan/results/wave55-gate/score-final.json --exp tools/titan/results/wave55-gate/geometry-final.json --base wave55-open; echo "exit $?"
```

`TypeError: Cannot read properties of undefined (reading 'lost')` at
adjudicate-lib.mjs:107, exit 1. Same class, each reproduced with a synthetic file:
a plan with no `lanes` or no `expected`, a plan or score that is JSON `null`, a
score with no lists or no `totals`, a geometry JSON with no `rows`, a geometry row
with no `line`, a `degenerateRetirementCheck` with no `units` (or no entry for the
gain's platform when its row PASSes: `RC.units[c.platform].join`). The frozen copy
crashes on the same inputs with the same exit 1, so nothing regressed in the exit
code; what changed is that it had already printed the record header and the rules
up to the crash, and the shared CLI prints nothing on stdout.

### S5 (minor) — the 16 tests leave both fail-open halves of R4 and R5 unpinned

Every test can fail (I re-ran M1, M2, M6, M9, M11, M12, M13, M16 on a copy: each
fails the tests the note names). But these mutants of adjudicate-lib.mjs pass all
16, the two goldens and the differential included:

```
mut() { D=$(mktemp -d); (cd "$W" && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan/results/wave55-gate/adjudicate.mjs tools/titan/results/wave55-gate/score-final.json tools/titan/results/wave55-gate/geometry-final.json tools/titan/results/wave55-gate/final/adjudicate-final.txt tools/titan/results/wave55-plan/expectations.json tools/titan/results/wave54-gate/score-final.json tools/titan/results/wave54-gate/geometry-final.json tools/titan/results/wave54-gate/adjudicate-final.txt tools/titan/results/wave54-plan/expectations.json | tar -x -C "$D")
  mkdir -p "$D/tools/titan/fixtures"; cp "$W"/tools/titan/{adjudicate.mjs,adjudicate-lib.mjs,adjudicate.test.mjs,gate-common.mjs} "$D/tools/titan/"; cp -R "$W/tools/titan/fixtures/adjudicate" "$D/tools/titan/fixtures/"
  OLD="$2" NEW="$3" node -e 'const fs=require("fs"),f=process.argv[1],s=fs.readFileSync(f,"utf8"),o=process.env.OLD;if(s.split(o).length!==2)throw new Error("mutation did not apply");fs.writeFileSync(f,s.replace(o,()=>process.env.NEW))' "$D/tools/titan/adjudicate-lib.mjs" || return
  echo "$1: $(node --test "$D/tools/titan/adjudicate.test.mjs" 2>&1 | grep -E '^# (pass|fail)' | tr '\n' ' ')"; }
mut "control (R1 allow-list ignored; must fail)" 'score.lost.filter((c) => !lostAllowed.has(cellKey(c)))' 'score.lost.filter((c) => true)'
mut "R4 verdict half dropped" 'ok = (cell.curPass === wantPass) && ' 'ok = '
mut "R5 list membership dropped" "const moved = cell.list === 'lost' || cell.list === 'gained' || cell.list === 'unmeasuredNow' || cell.list === 'newlyMeasured' || " 'const moved = '
mut "R2 unmeasured-now allow-list ignored" 'score.unmeasuredNow.filter((c) => !outAllowed.has(cellKey(c)))' 'score.unmeasuredNow.filter((c) => true)'
mut "R2 newly-measured allow-list ignored" 'score.newlyMeasured.filter((c) => !inAllowed.has(cellKey(c)))' 'score.newlyMeasured.filter((c) => true)'
mut "movers-0 guard: cur side dropped" ' || listedCur !== measuredOn(score.totals.cur)) {' ') {'
mut "GEOMETRY PAIR: base not compared" ' || geometry.base !== score.prev)) {' ')) {'
mut "R6: PASS verdict not required" "if (row.verdict !== 'PASS' || !row.line.endsWith(RC.lineEndsWith)) return" 'if (!row.line.endsWith(RC.lineEndsWith)) return'
mut "R6: line suffix not required" "if (row.verdict !== 'PASS' || !row.line.endsWith(RC.lineEndsWith)) return" "if (row.verdict !== 'PASS') return"
```

Result: the control gives `# pass 14 # fail 2`; the other eight give
`# pass 16 # fail 0`. Also surviving in my run: the movers-0 guard with the prev
side dropped, R4 with `wantPass` forced to true, R6's reverted-unit check without
the lane, R6's row lookup without the script.

The first two are fail-open and neither is an equivalent mutant: the unmutated
library answers `FAIL R4  gating predictions 1, missed 1` for a gating f→P cell at
0.96 that still fails (`curPass: false`), and `FAIL R5  must-not-move cells 1,
moved 1` for a must-not-move cell that is lost with Δ 0.001. No test holds either
case, so "R4: verdict and score" and "R5: unchanged in verdict" could be broken
with CI green. Missing cases: a gating cell above its floor with the wrong
verdict; a must-not-move cell that flips inside the tolerance; a pre-registered
one-sided cell that R2 must let through; a record short on one side only; a
geometry JSON with the right run and the wrong base; a PASS row with a bad line
and a non-PASS row with a good line. The test header's claim that the differential
"reach[es] every branch the two goldens do not" is too strong.

### S6 (minor) — the library re-implements two gate-common helpers; test 16 makes that mandatory

Contract §2 Shape: shared helpers come from `./gate-common.mjs`, "do not
re-implement them". adjudicate-lib.mjs:42 declares its own `PLATFORMS` and :124
inlines `revertedDecisions`.

```
cd "$W" && grep -n "^import" tools/titan/adjudicate-lib.mjs tools/titan/control-check-lib.mjs tools/titan/probe-readout-lib.mjs
grep -n "PLATFORMS = \|probeDecisions.reverted" tools/titan/adjudicate-lib.mjs
```

No import line in adjudicate-lib.mjs; the two sibling libraries import `PLATFORMS`
/ `revertedDecisions` from gate-common. Test 16 asserts the library "imports
nothing", so the copy cannot be removed without changing the test. Values are
equal today. Not listed under DEVIATIONS.

### S7 (minor) — operator hints name the per-wave geometry script, and the note does not list them

```
cd "$W" && node tools/titan/adjudicate.mjs tools/titan/results/wave55-gate/score-final.json --wave 55 --geometry tools/titan/results/wave55-gate/geometry-stage1.json
node tools/titan/adjudicate.mjs tools/titan/results/wave54-gate/score-final.json --exp tools/titan/results/wave54-plan/expectations.json --base wave54-open | grep -m1 geometry-gate.py
```

`GEOMETRY PAIR: … is geometry-gate.py wave55-pre --base wave55-open …` and
`… no --geometry JSON (geometry-gate.py <run> --base <base> --json …)`. The shared
geometry gate is `tools/titan/geometry/gate.py`; `geometry-gate.py` exists only in
the per-wave folders. Keeping the text is right (the wave-55 calibration record
pins both guard lines), but §2 sends kept wave-55 label text to FOLLOW-UPS and the
note lists only "this wave". Same for the NOT A --movers 0 RECORD line's
"--movers 0.005 JSON … (scoreReadout / corpusSnapshotSource)".

## Checked, no finding

- **Check 1** — `# tests 16`, pass 16, fail 0, skipped 0, both with
  `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP` and with
  `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`. Also
  16/16 with cwd `/` and a `TMPDIR` containing a space, and 16/16 from a tree with
  no `.git` (the mirror).
- **Check 2** — G1 and G2 re-run from `W`, compared with `cmp`: IDENTICAL
  (19177 B sha256 44c6a944…, 24583 B sha256 f1ffbdfd…), exit 0, stderr empty.
  All eight input and record files are tracked (`git ls-files --error-unmatch`).
  The frozen blob is 54e02a38…, sha256 262d22c3…, as pinned. G3: 12 cases, as the
  note says.
- **Check 3** — Scratch mirror by `git archive HEAD … | tar -x`, `runs` linked to
  `$CAMP/tools/titan/runs` inside the mirror only. Frozen vs shared, stdout +
  stderr + exit, all SAME:
  - 40 runs: every tracked wave-55 score JSON (8) × no geometry and each of the 4
    geometry JSONs — exits 0, 1 and 2, including ORDER, NOT A --movers 0 RECORD and
    GEOMETRY PAIR refusals;
  - 14 runs: the frozen wave-54 copy on the 7 tracked wave-54 score JSONs, with and
    without geometry;
  - 13 runs: the frozen wave-55 copy with the wave-54 plan and the wave-53 plan;
  - 22 runs on score records I generated with `score-gate.mjs --movers 0` from the
    mirror: `wave54-final → wave55-final`, `wave54-final → wave55-open`,
    `wave55-final → wave55-open` (reversed, 2 lost), a 4-section subset pair, a
    pair whose closing side lacks 2 sections (R3 and R2 fail on real data), a pair
    with different section sets on each side (141 one-sided cells each way);
    against the wave-55 plan (with `base` removed so both tools take `--base`),
    the wave-54 plan and the wave-53 plan; plus the frozen wave-54 copy on four.
  `score-gate.mjs wave55-open wave55-final --movers 0` reproduces the tracked
  `score-final.json` byte for byte. The only difference found is the documented
  one: `--wave 55 --base wave54-final` is refused where the frozen copy runs.
- **Wave-55 calibration record** (`wave55-gate/readers-calibration.txt` J1–J7; the
  note has no row for it): I rebuilt its synthetic records (identity relabel,
  all-met, complement +0.003, the R6 synthetic from the tracked
  `cells-wave54-final.json`) and the shared tool prints every quoted line with the
  recorded exit: `FAIL R4  gating predictions 27, missed 2` (1), `R1–R5 hold` (0),
  `must-not-move MOVED (complement): CSS2/abspos/between-float-and-text.html android  0.9527 → 0.9557 [movers]`
  (1), the ORDER line (2), `NOT A --movers 0 RECORD: 81 cells listed against 4096 …`
  (2), `DEGENERATE-BY-CONSTRUCTION gains (not fixes): 2 …`, `REFUSED — --exp given
  without a value` (2). J1–J3 need the local run `wave54-final`; J4, J4b, J6, J7
  come from tracked files alone and could be a CI projection row.
- **Check 4** — 8 `wave[0-9]{2}` hits, all comment lines. No path from the
  script's location, no lane, unit or run id in code. `MNM_TOLERANCE = 0.002` is
  the one baked value (the same in waves 53–55).
- **Check 5** — through a symlink in `$TMPDIR` (`/var/folders/…`) and in the
  scratchpad, no arguments: exit 2 with the usage line. Exit 2 with a message for:
  `--exp`, `--wave`, `--base`, `--geometry` each without a value; `--geometry
  --base x`; `--wave 55 --exp <file>`; `--wave 99` (names the full path searched);
  `--exp /nonexistent`; `--wave 5x`; no plan; unreadable score; unreadable
  geometry; `--runs-root`, `--no-plan`, `--help`, `--`. The exception is S1.
- **Check 6** — the tool run from a copy in the mirror (cwd an empty temp dir):
  sha256 of all 2254 mirror files identical before and after, nothing created in
  cwd; the copy reproduces the wave-55 record. `git status --short --
  'tools/titan/results/wave5*'` is empty.
- **Check 7** — no `!!` line under `tools/titan`; `git check-ignore --no-index`
  matches none of the five owned files; no symlink under `fixtures/adjudicate`; no
  `runs/wave<digits>-` on any line of the test. The wave-56 guard's own
  `literalRunReferences` (from `campaign/wave56-corpus-run`, read with `git show`)
  returns `[]` for the test and both tool files.
- **Check 8** — see S5. 10 further mutants of mine are caught (probe-revert cells
  dropped from R5, floor `>=` to `>`, non-gating rows enforced, geometry path
  resolved, a broken rule exiting 0, refusal text dropped, R1 allow-list, the
  `css/` prefix kept, withdrawn rows enforced, degenerate gains never detected).
  "Plan base loses to the flag" survives but is equivalent (a contradiction is
  refused earlier).
- **Check 9** — a plan with no `probeDecisions`, with `probeDecisions: {}`, with
  empty `reverted` / complement / degenerate lists, with `lanes: {}` or a lane with
  no keys, with a numeric `base`: all equal to the frozen copy. One-sided cells
  (pre-registered, gating, must-not-move): equal, and the answers are right. Test
  and lane names with regex metacharacters, non-ASCII, emoji, spaces, tabs and
  quotes: equal, matched literally. A geometry file holding JSON `null` and
  `--geometry ""` are both read as "no geometry", as in the frozen copy.
  `--base` given as a path is refused cleanly (ORDER, exit 2, or a contradiction
  with the plan): adjudicate compares it with the record's `prev`, which is a
  basename. Sections, manifests and carriers do not apply (no run dir is read).
- **Check 10** — no shell in this lane; no `new RegExp`, no shell string, no git
  call, no child `node --test`; the only spawn is `process.execPath` with an argv
  array. Not run on node 24 (only v22.21.0 is installed here); nothing in the
  three files is version-specific by reading.

## Small inaccuracies in the note (no consequence)

- DEVIATIONS says the wave-55 copy "rejected nothing for unknown flags". It did
  reject them, through the positional count: `--movers 0` left three arguments and
  printed the bare usage line, exit 2.
- `goldens.json` pins `bytes` for each record; no test reads it (only `sha256`).
