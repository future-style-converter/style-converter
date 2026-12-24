# Lane readout — closing verification (2026-12-18)

Independent re-run of the skeptic round (`skeptic.md`, S1–S14) against the
files whose digests `_note.md` FILES lists (checked: readout.mjs 10868676…,
readout-lib.mjs f870e580…, readout.test.mjs 2e38236a… — equal on disk before
and after my work). I edited no lane file. I wrote this file and scratch
only. Mutants were applied to a mirror copy (the "Mutation runner" block of
skeptic.md) and the mirror was compared equal to the worktree afterwards. The
frozen `final55-analysis.sh` was run once, from a `git archive` scratch
mirror (S10). Host: macOS, node v22.21.0.

"SETUP" below = the setup block of skeptic.md (defines W, CAMP, RO, T, WD, A
and builds the synthetic world).

## Verdicts

| id | verdict | what I ran and saw |
|---|---|---|
| S1 | fixed | The repro: run 1 exit 0 HOLDS; run 2 (truncated manifest) prints `rc=1` once, then `FINAL READ-OUT UNFINISHED — scoreOfRecord exit 1: no reader runs on a record this read-out did not produce`, exit 2; no `adjudicate exit` line; `g97/score-final.json` sha cf9d112b… before and after. Geometry that cannot start (`TITAN_PYTHON=/nonexistent`, no `--geo`): `R6 exit 2`, UNFINISHED, exit 2. Mutants: stop removed after either score step, geometry stop disabled, stop returning 1 — each fails `skeptic S1` in the CI shape. Left over: score-gate's own stack still reaches stderr (13 lines, 7 stack lines); score-gate is not this lane's file. |
| S2 | fixed | The wave-55 repro without `TITAN_TREE_ROOT`: exit 2, `REFUSED — tree root …/shared-gate-toolkit has no tools/wpt/refs`, nothing written (3 copied inputs only). `--tree-root $WD/no-such-tree`: exit 2, nothing written. A tree whose `refs` is a file: exit 2. A tree with an empty `refs/`, or with one ref deleted: the record is one line `REFUSED — could not finish: Error: 6 of 6 (3 of 6) scored cells have no readable ref …`, never a count. The new check does not misfire on real data: `censusRun` on wave54-final, wave55-open, wave55-final with the campaign tree gives 4096 cells, 0 without a ref. |
| S3 | fixed | The five mutants, CI shape, each `# tests 32 / fail 1`: always-exit-0 (`skeptic S3`), watchlist exit not pushed (`skeptic S3`), signal counts 0 (`skeptic (unit)`), OK filter dropped — final (`skeptic S4`) and open (`skeptic S3`), control summary loop deleted (`skeptic S3`). |
| S4 | fixed | The six mutants, CI shape: probeToFinal swapped + 0.9 (fail 2: argv pin + `skeptic S4`), geometry swapped + `--json` dropped (fail 1: argv pin), sheets swapped (fail 2), cells swapped (fail 2), controlOpen `{pre} {pre}` (fail 2), census on `preDir` (fail 1: `skeptic S4`). No CI test executes gate.py; the note says so under FOLLOW-UPS. |
| S5 | fixed | Wave-55 repro with band `0.005x`: exit 2, `REFUSED — data.json: final.band "0.005x" must be a non-negative decimal`, nothing written. Refused too: `-1`, `1e3`, `.`, `0.0.5`, leading / trailing space, `0,005`, `+0.005`, `0x10`, `Infinity`, `NaN`, Arabic-Indic digits, a JSON number. Accepted and passed through correctly: `.5`, `5.`, `0`, `00.0050`. `abThreshold` `0.002x` and `-0.002`: exit 2. |
| S6 | fixed | The repro: exit 0, nothing but my own `o.txt` under the cwd; all 16 records (the four score records included) under `--out`. Same for `open --out`. With the wave-55 fixture in a mirror cwd and `--out` elsewhere, nothing is written under the mirror's gate dir and the score records under `--out` are byte-equal to the committed ones (`score-final.txt` but for its `json →` path). Side effect: new finding N3. |
| S7 | fixed | (a) hard link: exit 2, `output: g97/final/probe-readout.txt is the input in/score.json`, sha cf9d112b… unchanged. (b) letter case: exit 2, the geometry record still starts `{ "run": "synth-final"`. (c) watchlist as an output: exit 2, the watchlist still holds its line. (d) `--out` inside a run's section dir: exit 2, nothing added there. Also refused: `--out` inside the probe run and the base run, a `gateDir` inside a run, `open --out` inside the previous run, the data file as an output, the plan hard-linked to an output, `--geo` reached through a symlink at an output path. One spelling still gets through: new finding N2. |
| S8 | fixed | `--print` marks 1 for all of: the plain path, `./tools/…`, `tools/titan/../titan/results/…`, `tools//titan/results/…`, `tools/titan/Results/…`, `tools/titan/geometry/../results/…`, `tools/titan/./red-square-census.mjs`, `tools/titan/RED-SQUARE-CENSUS.MJS`, `../../…/bin/echo`, `/bin/echo`. A real run from the mirror refuses each with exit 2 and writes no adjudicate record. Related leftover: new finding N5. |
| S9 | fixed | `lanes` = 5, true, `""`, null, `"abc"`, `[]`, `[1]`, key deleted, and six malformed lane / prediction shapes: exit 2, two stderr lines (usage + REFUSED), no stack, 0 files written. `{}` and a lane with `predictions: []` read as "no prediction rows" (correct). |
| S10 | fixed | The block: frozen exit 1 (`adjudicate exit 2`, ORDER lines, FAILS); shared exit 2 before anything runs: `REFUSED — final.pre wave54-final is not the plan's base wave55-open`, nothing written. The note lists it (deviation 7). A refusing adjudicate now shows its reason: `adjudicate exit 2` is followed by `REFUSED — --base synth-prev contradicts the plan's base synth-open`. |
| S11 | fixed | Watchlist is a directory: exit 2, 2 stderr lines, 0 stack lines, 0 files. `g97/score-final.json` is a directory: exit 2, 0 stack lines, 0 files. chmod-000 watchlist, a fifo, a dangling link: exit 2, nothing written. Also refused before any write: `score-final.movers0005.json`, `final/control-final-union.json`, `geometry-final.json`, a stdout record as a directory; the out dir as a file; a read-only gate dir; a read-only sheets dir; the open `--json` and watchlist records. A sheets path that exists as a FILE is not refused (the sheets step prints review-sheets' own REFUSED line, HOLDS) — the non-gating rule of FOLLOW-UPS. |
| S12 | fixed | The repro: `prediction cells rc=2 (no rows counted: the lookup did not finish)`, no `rows:` line. A normal run prints `rows: 3`. HOLDS / exit 0 staying for a non-gating refusal is the frozen rule: `final55-analysis.sh` line 61 computes the verdict from R6, ADJ and CTL only; the note states it under CLI and FOLLOW-UPS. |
| S13 | fixed | Open with both runs as paths and no `--runs-root`: exit 0, record `g97/watchlist-check.synth-open.txt`, no directory tree (a trailing slash too). Final with `final.pre` = the base's path: exit 0 HOLDS, adjudicate record `synth-open → synth-final`. A different NAME for the base run does not work in scoring mode: new finding N4. |
| S14 | fixed | With `TITAN_RUNS_ROOT` pointing at a symlink to the campaign runs, the three local goldens pass (the census record and stdout line compared after the run-dir prefix); at the recorded path the record is byte-identical (GOLDENS below). GOLDENS G3 in the note says so. |

## Tests

- local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/readout.test.mjs`):
  `# tests 32` / `# pass 32` / `# fail 0` / `# skipped 0`
- CI shape (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/readout.test.mjs`):
  `# tests 32` / `# pass 29` / `# fail 0` / `# skipped 3` (the three local goldens)
- `# tests` equal: yes (32 = 32). My runs left no `readout-test-*` directory in the temp dir.

## GOLDENS re-run (cwd = a mirror, `cmp` per file)

- G1, G2: the two CI tests pass in both shapes.
- G3: all 10 records IDENTICAL (sections.status 1842 bytes, adjudicate-final 19177, probe-readout 10381, control-final-union.txt 14067, .json 32657, gained-index 243, lost-index 53, movers-index 1537, red-square-census 338, prediction-cells 22870). The three copied inputs unchanged. 4 PNGs, as committed.
- G4: stdout 45 lines, differs from the record in line 34 only.
- G5: all 4 IDENTICAL (score-final.json 887501 bytes, movers0.txt 514789, movers0005.json 17092, score-final.txt 122906).
- G6: all 6 IDENTICAL. G7: control-open.txt and .json differ, and are equal after the v1-keys projection (the JSON re-projected in Python, key order included).
- No false IDENTICAL row.

## Write discipline

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'` → empty.
- `GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'` → empty; no `wave56-*` path, no `tools/titan/runs` or `tools/wpt` in the worktree.
- No file under the three campaign runs I read is newer than my start.
- Forward-use grep: 4 hits, comment lines of readout-lib.mjs. No code line of the test spells `runs/wave<digits>-`.

## New findings

Setup for each: SETUP of skeptic.md.

**N1 — MAJOR — the OPENING read-out exits 1 when score-gate could not score (S1's class, closed for `final` only).** Not introduced by a fix: the stop added for S1 is in `runFinal`; `runOpen` still passes the score steps' exit through `worstExit`. score-gate has no exit-1 verdict, so its exit 1 is a crash.

```bash
X=$(mktemp -d); cd $X; cp -R $WD/runs runs
printf '{"wpt": {"results": {' > runs/synth-prev/sections/css-sx/manifest.json
$RO open --data $WD/readout97.json --exp $WD/plan97/expectations.json --runs-root $X/runs --tree-root $WD/tree; echo "exit $?"
```

Observed: `score (movers 0.005) exit 1`, `score (movers 0) exit 1`, control exit 0, watchlist-check exit 0, `OPENING READ-OUT worst step exit 1`, process exit 1; the `--- score` summary is score-gate's SyntaxError text; an older `g97/score-open.json` keeps its sha. Expected: exit 2 (a score step that exits non-zero judged nothing).

**N2 — MINOR — an out dir that is a symlink into a run dir is not refused.** `insideDir` stats the path (following the link) but walks up with `path.dirname`, so it climbs the link's parents, not the target's.

```bash
X=$(mktemp -d); cd $X; cp -R $WD/runs runs; mkdir -p runs/synth-final/rec; ln -s runs/synth-final/rec outlink
$RO final --data $WD/readout97.json --exp $WD/plan97/expectations.json --runs-root $X/runs --tree-root $WD/tree --geo $WD/geo97.json --out outlink > /dev/null 2>&1; echo "exit $?"; ls runs/synth-final/rec | wc -l
```

Observed: exit 0, 15 entries inside the run. Expected: exit 2 (real-path the nearest existing ancestor first).

**N3 — MINOR — side effect of the S6 fix: a re-read with `--score` and `--out` drops the review sheets.** `{score5}` now moves under `--out` even when scoring is skipped, so the band record beside the given score is no longer found (the frozen script kept SCORE5 in the gate folder whatever OUT was).

```bash
X=$(mktemp -d); cd $X; $RO final $A --geo $WD/geo97.json > /dev/null 2>&1
$RO final $A --geo $WD/geo97.json --score g97/score-final.json --out reread | grep -A1 '^## review sheets'
```

Observed: `no reread/score-final.movers0005.json (a calibration run)`, no sheets, exit 0. Without `--out` the same re-read draws the three sheets.

**N4 — MINOR — `final.pre` as another name of the base run is not "passed on as the base's id" in scoring mode** (the note's CLI section says id, path or alias). score-gate still gets the alias directory and writes its basename into the record.

```bash
X=$(mktemp -d); cd $X; ln -s $WD/runs/synth-open alias-run; jq '.final.pre="alias-run"' $WD/readout97.json > d.json
$RO final --data d.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/tree --geo $WD/geo97.json | grep -E '^adjudicate exit|ORDER|^FINAL'; echo "exit ${PIPESTATUS[0]}"
```

Observed: `adjudicate exit 2`, `ORDER: this record is score-gate.mjs alias-run → synth-final`, UNFINISHED, exit 2, after 16 files were written. A path whose basename is the base id works.

**N5 — MINOR — a tools-table entry under `tools/titan/` that node cannot load is read as a verdict.** `tools/titan/results` (no trailing slash, so the frozen-copy test does not match), `tools/titan/fixtures`, `tools/titan/README.md`, `tools/titan/build-hash.sh` as the adjudicate tool:

```bash
X=$(mktemp -d); cd $X
jq '.tools={final:{adjudicate:{run:"node",tool:"tools/titan/results",args:["{score}"],stdout:"{out}/adjudicate-final.txt",merge:true}}}' $WD/readout97.json > d.json
$RO final --data d.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/tree --geo $WD/geo97.json | grep -E '^adjudicate exit|^FINAL'; echo "exit ${PIPESTATUS[0]}"
```

Observed: `adjudicate exit 1`, `FINAL READ-OUT FAILS`, exit 1. Needs a hand-written tools override; the default table cannot reach it.

**N6 — MINOR — branches of the new checks that no test pins** (mutants on the mirror; `# tests 32 / fail 0` in the CI shape and with local inputs):

- readout.mjs `const runDirs = [preDir, curDir, vals.probeDir]` → without `vals.probeDir`; → without `preDir`
- readout.mjs `const inputs = [dataFile, flags['--score'], …` → without `dataFile`; the plan entry → `null`
- readout.mjs the `fs.accessSync(vals.watch, fs.constants.R_OK)` line deleted (an unreadable watchlist)
- readout-lib.mjs `control: { re: /…|CONTROL|REFUSED/` → without `REFUSED`

The behaviour is right today (each case refuses when run by hand, see S7 and S11).

**N7 — MINOR — the census REFUSED line says `(exit 2; TITAN_DEBUG=1 prints the stack)`** in the record and on stdout while the read-out exits 0 HOLDS (it reuses `unfinishedLine`). Command: the "one ref deleted" case of S2.

## Mutants I ran beyond the first reviewer's (mirror, CI shape)

Killed: both score stops, the geometry stop, stop returning 1, `--geo` and the watchlist dropped from the inputs, the output-is-input loop cut to `--score` only, isDecimal (two dots; no digit), abThreshold and the open band unchecked, the out dir kind, the writable check, the blind-ref refusal, rows counted on a failed lookup, the pre ≠ base refusal, runRefusal (census CLI, results/, not called at run time), a `lanes` array accepted, `--out` not moving the score records, the open section count, `curName = cur`, the same-run check. Survivors: N6, plus two with no observable effect (`worstExit` of a non-number; `spawnExit` without the `r.error` line — status is null there anyway) and "refs exists but is a file".
