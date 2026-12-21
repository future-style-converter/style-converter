# Lane geometry — skeptic findings (2026-12-18)

Independent review by execution. Nothing in the lane's files was edited; scratch lived under `mktemp -d`.
All 20 digests in `_note.md` FILES match the files on disk (`shasum -a 256 -c`), before and after this review.

Setup used by every command below:

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
RR=$CAMP/tools/titan/runs; PY=/opt/homebrew/bin/python3.12; export PYTHONDONTWRITEBYTECODE=1
SPECS=$W/tools/titan/fixtures/geometry/wave55_residual_specs.py
S=$(mktemp -d); M=$S/mirror; mkdir -p $M/tools/wpt
(cd $W && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan/results/wave53-plan tools/titan/results/wave54-plan \
   tools/titan/results/wave55-plan | tar -x -C $M)
ln -s $RR $M/tools/titan/runs; ln -s $CAMP/tools/wpt/refs $M/tools/wpt/refs
FROZEN=$M/tools/titan/results/wave55-plan/geometry-gate.py; GATE=$W/tools/titan/geometry/gate.py
STD="--wave 55 --tree-root $M --runs-root $RR --residual-specs $SPECS"
```

## What held (re-run, not trusted)

- Tests: `# tests 58` in all five modes, 0 failures: local inputs (58 pass); `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT
  TITAN_PYTHON=/nonexistent` (2 pass, 56 skipped); python 3.9.6 without PIL/numpy (42 / 16); python present, no runs
  (54 / 4); python 3.9.6 WITH user-site PIL 11.3.0 / numpy 2.0.2 and local inputs (58 pass).
- G1, G2, G4: frozen vs shared re-run from my own mirror, `cmp` equal — stdout 59647 / 53231 bytes, JSON 141998 / 138487
  bytes, residual 35 lines; exits 0 / 1 / 1. The three `*.shared.out.txt` records beside the note are byte-equal to mine.
- G3: with my own diff (not the test's projection): 230 rows both sides, same key order, exactly the 5 named rows differ
  (fields `line`/`verdict` or `residual`/`verdict`), top-level `gatingFail` only, 24 stdout diff lines, all on those rows
  or the 4 summary lines.
- Stronger than G3 (new): with a runs root where `wave55-pre` is a symlink to wave55-final (a stand-in for the pruned
  decided pictures), frozen == shared AND shared stdout + JSON are byte-IDENTICAL to the committed
  `wave55-gate/geometry-final.{out.txt,json}`, exit 0. So the 5 rows are input loss, as the note says.
- Differential on inputs the builder did not run (stdout, stderr, JSON, exit all equal): `wave55-open --base wave54-final`
  (1), `wave55-final --base wave55-open --sections css-text,selectors` (1), `… --lanes L1,L4` (0),
  `wave54-final --base wave55-open` (1), `wave56-open --base wave55-open` (1), `nosuchrun --base wave55-open` (1),
  `wave55-open --base wave55-open --self-test --lanes L6` (0). Residual CLI vs frozen on the five WINDOWS_ALSO cells with a
  synthetic secondary run present (all OK, exit 0) and absent (safe-001/-002 FAIL 32 / 30 px, exit 1): equal.
- Forward-use grep: no code-line hit. Wave-56 guard `literalRunReferences` (read with `git show
  campaign/wave56-corpus-run:tools/titan/corpus-run.mjs`) over `geometry.test.mjs`: 0 hits.
- Symlink launch with no arguments: exit 2 + usage for both CLIs (3.12 and 3.9). Flag without value, both `--exp` and
  `--wave`, missing plan, `--wave 99`, `--wave 5x`, unknown flag, second positional, missing base: exit 2 with a message.
- Write discipline: run from a copy with cwd = a temp dir; the only new file anywhere (copy, cwd, mirror, `W/tools/titan`,
  the three CAMP runs) was the `--json` target. `git status --short -- 'tools/titan/results/wave5*'`: empty. No `!!` line,
  no `__pycache__`, no symlink under the lane's paths.
- Mutations on a COPY tree (baseline 58/58 there): 13 killed — control mark, exit 3→0, second positional, `n > 1`→`n > 99`,
  residual FAIL→PASS, realpath→abspath, MISSING any→last, specs data, withdrawn class, plan specs path, `--runs-root`
  ignored, `cwd=TREE` dropped, plan base beating the flag. Regex-special and non-ASCII keys (`A(1)+ [x*] é web`, `A.1 web`
  vs a line `AX1 web`) are matched literally and judged correctly, also under `LC_ALL=C`.

## Findings

### S1 (blocking) — a run that does not exist is never refused; in a scope without gating keys the gate exits 0

```
cd $S && nice -n 19 $PY -B $GATE nosuchrun --base wave55-open --lanes L1,L4 $STD --json $S/u.json; echo "exit $?"
```
Actual: exit 0. Summary `geometry-gate nosuchrun (base wave55-open): 83 keys — PASS 0 · FAIL 20 (gating 0) · UNMEASURED 63
(gating 0) · probe self-check failures 0`; JSON `gatingFail 0, selfCheckFail 0, gatingUnmeasured 0`. Without `--lanes` the
same run exits 1 after 26 probes, with `CONTROL FAILS (20) — a must-not-move picture moved` and one `SELF-CHECK FAILED
(the rule, not the lane)` — a diagnosis about pictures that do not exist. The note's FOLLOW-UP says "its probes print
MISSING, exit 3"; neither case exits 3. Expected (CONTRACT §2 exit codes; the tool's own "an empty scope would read as a
vacuous pass"): exit 2 naming the roots searched, as it already does for `--base`. The frozen gate does the same, byte for
byte, and no committed record pins this output, so a refusal breaks no golden. `residual_cli.py nosuchrun …` likewise
prints 35 MISSING lines and exits 1 without saying where it looked.

### S2 (blocking) — a run given as a PATH is resolved by the gate but not by the probes: exit 0 with nothing measured

```
cd $S && nice -n 19 $PY -B $GATE wave55-final      --base wave55-open --lanes L1,L4 $STD | grep '^geometry-gate'; echo "exit ${PIPESTATUS[0]}"
cd $S && nice -n 19 $PY -B $GATE $RR/wave55-final  --base wave55-open --lanes L1,L4 $STD | grep '^geometry-gate'; echo "exit ${PIPESTATUS[0]}"
cd $S && nice -n 19 $PY -B $GATE $RR/wave55-final  --base wave55-open $STD | grep -E '^(geometry-gate|  residual)'
cd $S && nice -n 19 $PY -B $GATE wave55-final --base $RR/wave55-open --lanes L1,L4 $STD | grep -E '^(geometry-gate|  by class)'
```
Actual: by id `PASS 49 · FAIL 34 · UNMEASURED 0`, exit 0; by path `PASS 0 · FAIL 20 · UNMEASURED 63`, exit 0 as well.
Whole plan by path: every probe key UNMEASURED (210) while the gate's own read says `residual … OK 29 · FAIL 2 · MISSING
0` — two halves of one read-out reading different things. Base by path: controls drop from 49 PASS to 43 PASS + 24
UNMEASURED, exit 0. Expected: CONTRACT §2 "a positional or flag value is a run id OR a path" — either the probes get an id
they can find, or a path is refused (exit 2) while probes cannot take one. The note's FOLLOW-UPS name a differing
`--runs-root`, not paths. Fixing S1 does not fix this: the path resolves.

### S3 (major) — missing or malformed inputs end in a Python traceback with exit 1, the gate's "gating FAIL" code

```
$PY -B $GATE wave55-final --wave 55 --residual-specs /nonexistent/specs.py --runs-root $RR --tree-root $M; echo "exit $?"
$PY -B $GATE wave55-final --wave 54 --base wave54-final --runs-root $RR --tree-root $M --residual-specs $SPECS; echo "exit $?"
$PY -B $GATE wave55-final --wave 53 --base wave54-final --runs-root $RR --tree-root $M --residual-specs $SPECS; echo "exit $?"
$PY -B $W/tools/titan/geometry/residual_cli.py wave55-final --base wave55-open --residual-specs /nonexistent.py; echo "exit $?"
```
Actual: `FileNotFoundError` / `KeyError: 'keys'` / `KeyError: 'lane'` / `FileNotFoundError`, exit 1 each, no `--json`.
Also reproduced on a synthetic tree (script `odd.py` below): plan without `interpreter`, plan without `lanes`, plan that
is not JSON, plan that is a directory, a tally entry without `keys`, a key cell without a platform token (crash AFTER
probes ran and rows were printed), `--tree-root` that does not exist, `--json` into a missing directory (after the whole
read-out), a specs module naming an undeclared class, lacking `ink`, redefining a class, or with a syntax error. Expected:
exit 2 with a one-line message (CONTRACT §2: "2 usage error, missing input or refusal"). The specs file and the tree root
are the two per-wave inputs this shared tool ADDED; the wave-54 and wave-53 plans are the "plan from another wave" case.

### S4 (minor) — new forward-use code that no test can fail (five mutations survive all 58 tests, local inputs set)

On a copy tree (`$T` = git archive of the three plan folders + the lane's files + gate-common/testkit), full suite each:
- `geomlib/residual.py`: `classes.extend(self.extra.get('PRED'), self.extra.get('PALETTE'))` → `pass`: 58 pass.
- `geomlib/classes.py`: `if clash:` → `if False:`: 58 pass.
- `geomlib/residual.py`: `also = [eng.rgb(p) …] if spec.get('windows') else []` → `also = []`: 58 pass.
- `gate.py`: `for part in ('full', 'part', 'paintOrderOnly')` → `('full',)`: 58 pass.
- `gate.py`: `set(probe.get('requires', {}).get(key) or spec.split('|'))` → `set([spec])`: 58 pass.
The first three are new in this lane (the note's CLI section advertises `PRED` / `PALETTE` "new class names only;
redefining a class raises"). By hand the code is right: a specs module adding `cyan` reads `OK 0 / 0 / 0`, a clash
raises, and the decided-picture wiring equals the frozen read (see "What held"). The gap is the tests, not the behaviour.

### S5 (minor) — `--base ""` silently reads the plan's base

`$PY -B $GATE synth-final --base '' --exp plan.json …` on the synthetic tree: summary `(base synth-open)`, no refusal
(`base = base_opt or EXP.get('base')`). An unset shell variable in `--base "$BASE"` picks another base without a word.
Expected: exit 2, as for a flag without a value.

### S6 (minor) — the identity refusal compares strings; another spelling of the same run passes it

`$PY -B $GATE wave55-open --base wave55-open/ $STD` → not refused, 230 keys read against itself (exit 1, gating 28 FAIL;
the 160 controls PASS vacuously). `--base wave55-open` → `REFUSED — … is the run itself`, exit 2. The frozen gate has the
same hole, but the shared tool now resolves paths, so the check should compare resolved run dirs.

### S7 (minor) — a refusal prints the plan in resolved form under `--wave`

`$PY -B $GATE wave55-final --wave 54` → `REFUSED — no --base given and the plan /Users/…/tools/titan/results/wave54-plan/
expectations.json has no "base" key`. CONTRACT §2: with `--wave` a path in output is printed as
`tools/titan/results/wave<NN>-plan/expectations.json`.

### S8 (minor) — housekeeping

- `geometry.test.mjs` never removes its temp dirs (no `rmSync` / `after`): `ls -d $TMPDIR/geometry-* | wc -l` → 565 after
  the builder's and my runs; each local-golden run leaves three 2.1 MB mirrors. `gate-common.test.mjs` cleans up on exit.
- `proofs.sh.txt` takes its mirror from `/private/tmp/claude-501/s/101664060237/scratchpad/mirror.path` — a scratchpad
  pointer (CONTRACT preamble: never a pointer in a note). The file still exists today; the script stops working when the
  scratchpad is purged. The setup block at the top of this file rebuilds the same mirror from `git archive`.

## Scripts used (kept in the scratch dir of this review, reproduced here in outline)

- `odd.py`: builds `runs/{synth-open,synth-final}/sections/{css-a,css-b}`, a tree with one stdlib probe that prints fixed
  lines, a 2-key plan (`A1 web` control, `G1 android` gating U1) and a one-cell specs module; then runs `gate.py` once per
  odd input listed under S3 / S5 and prints exit code, last stdout lines and whether stderr holds `Traceback`.
- `mutate.py`: for each (file, old, new, pattern) asserts the anchor occurs once in the COPY, applies it, runs
  `node --test [--test-name-pattern …] tools/titan/geometry.test.mjs` with the local inputs set, restores the file and
  compares its sha256.
- `pre.sh`: runs root with `wave55-pre -> wave55-final`, a second mirror, frozen and shared gate on
  `wave55-final --base wave55-open`, `cmp` against each other and against the committed record.
