# Lane plan-build — skeptic findings (2026-12-18)

Reviewed: `tools/titan/plan/plan_engine.py` (7da2610e…), `tools/titan/plan/plan-build.py` (70de28ca…),
`tools/titan/plan.test.mjs` (3a8425a5…), `tools/titan/fixtures/plan/`. Nothing in W was edited; every mutation ran
on a mirror under the session scratchpad; the three digests are unchanged after the review, and
`GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'` prints nothing.

Interpreters: `/opt/homebrew/bin/python3.12` (3.12.12) and `/usr/bin/python3` (3.9.6); node v22.21.0.

## What held (re-run, not read)

- Tests, four modes: local inputs + 3.12 `# tests 10 / pass 10`; local inputs + `TITAN_PYTHON=/usr/bin/python3`
  `10 / pass 10`; `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent` `10 / pass 1 / skipped 9`;
  no local inputs, real python `10 / pass 9 / skipped 1`. Static list: 10 top-level `test()`, no subtests.
- GOLDENS rows 1–6, each re-run by hand and compared with `cmp` / a projection script of my own:
  watchlist IDENTICAL (44148 bytes) on the local run and on the vendored listing; expectations.json equal after
  the generatedWith projection (20 recorded input rows present with equal sha256, 5 new rows, key order equal,
  both files round-trip `json.dumps(indent=1, ensure_ascii=False)`); the frozen copy (scratch mirror, `--out`)
  reproduces both records; frozen vs shared stdout differ in line 1's input count only. The listing is faithful:
  4305 PNG names, identical to the campaign run's (0 on either side only); the vendored IR document is `cmp`-equal.
- A differential the builder did not run — frozen copy (mirror) vs shared tool (run from a mirror COPY) on 14 other
  inputs: planning state (no installed plan, no reverts, no looks); one revert; `holds.json` held; `--go-small` vs
  `--holds`; a landed contingency; two contingencies + two extra reverts (py 3.12 and 3.9); four reverts with a
  NARROWED arm, partial reverts and the L6 may-move withdrawal; `--restate`; a list-shaped restate; run of record
  switched to `wave55-open` (both write, identical) and to `wave55-final` (both refuse on the same row); and three
  refusals (GO-SMALL + U2-android, a dropped looks row, a bad looks picture). In every case: same exit code,
  watchlist `cmp`-identical, expectations.json identical outside `generatedWith`, same first refusal line, stdout
  equal but for line 1. The only differences are the ones the note explains (`--go-small` → `--holds`, +5 inputs).
- Forward-use grep: `wave[0-9]{2}` hits comment lines only; the wave-56 `literalRunReferences` scan gives 0 hits
  on `plan.test.mjs`; no `node --test` spawn; no `!!` line; no symlink under the fixtures; note digests all match.
- CLI: a `$TMPDIR` symlink with no arguments → exit 2 + usage (3.12, 3.9 and by exec bit); 17 more argument
  refusals, all exit 2 with usage + one REFUSED line; unknown run / missing plan messages name what was searched.
- Exit-code fuzz: 315 wrong-shaped inputs (5 decision files, the snapshot, the installed plan, every plan.json
  key, the three modules, the run dir, the code-paths file; null / list / map / number / string / empty / a
  directory / unreadable / not UTF-8). No bare stack and no partial output in any of them; the exceptions are
  findings S2–S4 below.
- Write discipline: run from a copy, the tool created only `--out/expectations.json` and `--out/watchlist.txt`
  (tree listing before / after); a refusal leaves pre-existing outputs byte-identical and creates no `--out`
  dir; a hard-linked or symlinked output target leaves the linked input untouched.
- The note's mutants, 10 re-run on a mirror: all killed by the tests the note names.
- `--wave 97` with the default `plan.json` beside the plan works in a mirror tree (in-place regeneration).

## Setup used by the repros

```bash setup
# source me (bash or zsh). Defines W, PY, CLI, T, syn <tag> (-> R, A), pb.
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
PY=${PY:-/opt/homebrew/bin/python3.12}; CLI=$W/tools/titan/plan/plan-build.py
T=${T:-$(mktemp -d)}; export PYTHONDONTWRITEBYTECODE=1 PYTHONUTF8=1
cat > $T/synth.mjs <<'EOF'
// the synthetic run + plan dir of plan.test.mjs synthSetup(): node synth.mjs <root> <titan dir>
import fs from 'node:fs'; import path from 'node:path'; import { spawnSync } from 'node:child_process';
const root = process.argv[2], TITAN = process.argv[3], SYN = path.join(TITAN, 'fixtures', 'plan', 'synthetic');
const spec = JSON.parse(fs.readFileSync(path.join(SYN, 'run.json'), 'utf8'));
const DIRS = ['screenshots', 'ios-screenshots', 'android-screenshots'];
for (const [sec, tests] of Object.entries(spec.sections)) {
  const sd = path.join(root, 'runs', 'synth-final', 'sections', sec), results = {};
  for (const d of DIRS) fs.mkdirSync(path.join(sd, d), { recursive: true });
  for (const [t, plats] of Object.entries(tests)) {
    const diffs = {};
    for (const [p, v] of Object.entries(plats)) if (v) diffs[`${p}-ref`] = { ssim: v[0], wptPass: v[1] };
    results[`css/${sec}/${t}.html`] = { browserRef: { diffs } };
    for (const d of DIRS) fs.writeFileSync(path.join(sd, d, `wpt__${sec}__${t}.png`), '');
  }
  fs.writeFileSync(path.join(sd, 'manifest.json'), JSON.stringify({ wpt: { results } }));
  fs.writeFileSync(path.join(sd, 'tests.list'), Object.keys(tests).map(t => `css/${sec}/${t}.html`).join('\n') + '\n');
}
const plan = path.join(root, 'wave97-plan'); fs.mkdirSync(plan);
fs.cpSync(path.join(SYN, 'probe-decisions'), path.join(plan, 'probe-decisions'), { recursive: true });
const r = spawnSync(process.execPath, [path.join(TITAN, 'cells.mjs'), 'dump', 'synth-final', '--json', path.join(plan, 'cells-synth-final.json'), '--runs-root', path.join(root, 'runs')], { encoding: 'utf8' });
if (r.status !== 0) { console.error(r.stderr); process.exit(9); }
fs.cpSync(SYN, path.join(root, 'data'), { recursive: true });
EOF
syn() { R=$T/$1; mkdir -p $R; node $T/synth.mjs $R $W/tools/titan; A=(--exp $R/wave97-plan/expectations.json --data $R/data/plan.json --runs-root $R/runs --out $R/out); }
pb() { $PY -B $CLI "$@"; }
```

Bootstrap line used by every repro (call it BOOT):

```
SK=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit/tools/titan/results/shared-toolkit/plan-build/skeptic.md; T=$(mktemp -d); awk '/^```bash setup$/{f=1;next} /^```$/{f=0} f' $SK > $T/setup.sh; source $T/setup.sh
```

## Findings

### S1 (major) — `python -O` / `PYTHONOPTIMIZE=1` switches every plan check off: a refused plan is written at exit 0

Every plan check is a Python `assert` (70 in the engine, more in the data modules) and the CLI maps
`AssertionError` to exit 1. Under `-O` or `PYTHONOPTIMIZE` asserts are compiled out, and nothing in the CLI or the
engine refuses to run that way.

```
BOOT; syn s1
sed -i '' "s/'f 0.93', 'P ≈0.96'/'f 0.50', 'P ≈0.96'/" $R/data/lanes.txt   # the brief's "from" now contradicts the run
pb "${A[@]}"; echo "rc=$?"                                        # rc=1  PLAN REFUSED … brief says "f 0.50", synth-final says "f 0.93"
PYTHONOPTIMIZE=1 pb "${A[@]}" >/dev/null; echo "rc=$?"; ls $R/out; grep -o '"from": "f 0.50"' $R/out/expectations.json
```

Expected: exit 1 (or a refusal, exit 2) and nothing written. Actual: `rc=0`, both files written, the plan holds
`"from": "f 0.50"`. Same with `/usr/bin/python3 -O -B $CLI "${A[@]}"`. On wave 55 a `--reverted` row naming an
unknown unit goes from exit 1 "not a revert unit" to exit 2 `KeyError: 'NOPE'` under `-O`. The frozen copy has the
same hole (it is assert-based too); a one-line `if not __debug__: raise UsageError(...)` in the CLI closes it.

### S2 (major) — exit 1 ("a plan check failed") for inputs the tool could not judge

The exit-code rule keeps exit 1 for the tool's verdict. These wrong-shaped or stray inputs come out as exit 1 with
the verdict wording:

```
BOOT
for body in '{"rows": []}' '["L1-alpha"]' '[[]]'; do syn s2-$RANDOM; echo "$body" > $R/wave97-plan/probe-decisions/reverted.json; pb "${A[@]}"; echo "rc=$?"; done
#  rc=1  PLAN REFUSED — a plan check failed: probe-decisions/reverted.json row needs lane / unit / run / rule: rows   (a map where a list is expected)
#  rc=1  … row needs lane / unit / run / rule: L1-alpha        rc=1  … : []      (same for contingency.json and looks.json)
syn s2-nan; sed -i '' 's/"base"/"passThreshold": NaN, "base"/' $R/data/plan.json; pb "${A[@]}"; echo "rc=$?"
#  rc=1  … a gating floor is the pass threshold nan
syn s2-ds; touch $R/runs/synth-final/sections/.DS_Store; pb "${A[@]}"; echo "rc=$?"
#  rc=1  … gate section list drifted      (a Finder file in sections/, not a drift)
syn s2-se; printf '\nraise SystemExit("stop here")\n' >> $R/data/decisions.txt; pb "${A[@]}"; echo "rc=$?"
#  rc=1  stderr is the bare line "stop here"
```

Expected: exit 2 with one REFUSED line for each. Actual: exit 1.

### S3 (major) — a RESTATE the engine cannot place is dropped at exit 0, and the report still counts it

`restate.json` is the one decision file that is a map (cell → row). Written as a list of rows (the shape of the
other four files), or with a cell key that names no prediction row, it is ignored: exit 0, the plan is the plan
without the restate, and stdout says `restate 1`.

```
BOOT; syn s3a; echo '[{"cell": "sec-b/b1.html android", "to": "f ≈0.99", "confidence": "LOW", "why": "x"}]' > $R/wave97-plan/probe-decisions/restate.json
pb "${A[@]}" | head -1 | cut -c100-; echo "rc=$?"; grep -c restated $R/out/expectations.json     # "… restate 1 …"  rc=0  0
syn s3b; echo '{"sec-b/B1.html android": {"to": "f ≈0.99", "why": "x"}}' > $R/wave97-plan/probe-decisions/restate.json
pb "${A[@]}" | head -1 | cut -c100-; grep -c restated $R/out/expectations.json                    # "… restate 1 …"  0
syn s3c; echo '{"sec-b/b1.html android": {"to": "f ≈0.99", "why": "x"}}' > $R/wave97-plan/probe-decisions/restate.json
pb "${A[@]}" >/dev/null; grep -c restated $R/out/expectations.json                                # 1 (the right shape applies)
```

Expected: a refusal (exit 2 for the shape, exit 1 for a row that names no prediction). Actual: exit 0, decision not
applied, counted as applied. Inherited from the frozen copy (run on wave 55 with a list-shaped `--restate`: frozen
and shared both exit 0 and both write the unchanged plan), so fixing it does not touch byte identity; it is not
under FOLLOW-UPS. Same family, also exit 0: a RESTATE `"gating": "yes"` or `"direction": "sideways"` is written
into the plan as is; a `reverted.json` row with `"run": 3` or twice the same row is accepted.

### S4 (minor) — three ways out of the "one catch-all": exit 120, exit 0 with nothing written, an 18-line stack

```
BOOT; syn s4
pb "${A[@]}" | true; echo "rc=${PIPESTATUS[0]}"     # bash. rc=120, stderr: "Exception ignored in: <_io.TextIOWrapper name='<stdout>' …" + "BrokenPipeError: [Errno 32] Broken pipe"
syn s4b; printf '\nraise SystemExit(0)\n' >> $R/data/decisions.txt; pb "${A[@]}"; echo "rc=$?"; ls $R/out 2>/dev/null   # rc=0, no output, no files
syn s4c; printf '\nraise KeyboardInterrupt()\n' >> $R/data/lanes.txt; pb "${A[@]}" 2>&1 | tail -1                        # a full traceback; killed by SIGINT
```

A reader that closes the pipe (`| true`, `| grep -q …`) gives exit 120 after both files were written: the report is
smaller than the pipe buffer, so the error happens at interpreter shutdown, outside the `try`. Both interpreters.
`| head -1` exits 0. `SystemExit` and `KeyboardInterrupt` are not `Exception`, so the catch-all does not see them.
Expected: 0 (or one line, exit 2). The data-module cases need a hostile or careless data file; the pipe case does not.

### S5 (minor) — the tools-table validator and the renderer scan braces differently: a placeholder stays unfilled at exit 0

`placeholders()` (CLI) restarts one character after each `{`; `TOOL()` (engine) restarts after the matching `}`.
A template with a bash group in front of a placeholder passes validation and renders the placeholder literally:

```
BOOT; syn s5
python3 - "$R" <<'PY'
import json, sys; f = sys.argv[1] + '/data/plan.json'; d = json.load(open(f))
d['tools'] = {'adjudicate': '{ node tools/titan/adjudicate.mjs {gateDir}/score-final.json {plan}; } 2>&1 | tee {gateDir}/adjudicate.txt'}
json.dump(d, open(f, 'w'))
PY
pb "${A[@]}" >/dev/null; echo "rc=$?"; python3 -c "import json; print(json.load(open('$R/out/expectations.json'))['adjudicate'])"
# rc=0
# { node tools/titan/adjudicate.mjs {gateDir}/score-final.json --exp tools/titan/results/wave97-plan/expectations.json; } 2>&1 | tee tools/titan/results/wave97-gate/adjudicate.txt
```

Expected: both `{gateDir}` filled (or the template refused). Actual: the first one is left as `{gateDir}`.
Also accepted without a word: an unbalanced `{plan` (a typo renders literally).

### S6 (minor) — an output path that is also an input is not refused; the input is overwritten at exit 0

```
BOOT; syn s6; mkdir -p $R/o1 $R/o2 $R/o4
cp $W/tools/titan/code-paths.txt $R/o1/watchlist.txt
pb "${A[@]:0:6}" --out $R/o1 --code-paths $R/o1/watchlist.txt >/dev/null; echo "rc=$?"; head -1 $R/o1/watchlist.txt     # rc=0; the code-paths file is now the watchlist
cp $W/tools/titan/code-paths.txt $R/o2/WATCHLIST.TXT
pb "${A[@]:0:6}" --out $R/o2 --code-paths $R/o2/WATCHLIST.TXT >/dev/null; echo "rc=$?"; head -1 $R/o2/WATCHLIST.TXT     # rc=0; same through another letter case (APFS)
echo '[]' > $R/o4/expectations.json
pb "${A[@]:0:6}" --out $R/o4 --reverted $R/o4/expectations.json >/dev/null; echo "rc=$?"; wc -c < $R/o4/expectations.json   # rc=0; about 15 KB: the 3-byte decision file is now the plan
```

Also with `--data <out>/expectations.json`. A hard link or a symlink at the output name is safe (`os.replace`
swaps the name, the linked input keeps its bytes — checked). `--out` = the plan dir is the documented in-place
regeneration and is not part of this finding. The file names are unlikely; the check asked for is missing.

### S7 (minor) — the probe-decision logic is not pinned: 8 mutants that change a wave-55 plan pass all 10 tests

40 mutants of my own on the engine and the CLI: 21 killed, 19 survive the whole file (local inputs set, 3.12).
Eight of the survivors change the output of the shared tool on a realistic wave-55 decision set
(`--contingency` NB-ios-b + U1-ios-LRM, `--reverted` L4 U2-ios, L6 U2, L1 NB-ios-b, L5 U2o-ios, no installed plan;
on that input frozen and shared are identical):

| mutant (plan_engine.py) | survives tests | changes that plan |
|---|---|---|
| contingency prepended to EVERY unit's revertOrder (drop `_base_u in _u['revertOrder']`) | yes | expectations |
| demotion reads `p['units']` instead of `requires` | yes | expectations + report |
| re-gate check reads `p['units']` instead of `requires` | yes | exit 1 instead of 0 |
| `drops()` without the landed contingency child | yes | expectations + report |
| a narrowed arm keeps its reverted unit (`_arms.append(_a)`) | yes | expectations + report |
| `carriersWithdrawn.captures` ignores the kept units | yes | expectations + report |
| `key_units` ignores `requires` | yes | expectations + report |
| `mayMoveWithdrawn` no longer emitted | yes | expectations |

Other survivors (same output on that input): the append-only checks ignoring the run (reverted, looks), the
default `--data` path renamed (`plan.json` beside the plan is never used by a passing test), `--wave` resolving
under a wrong root (no test builds a plan through `--wave`), the temp-file cleanup, the gate-driver.sh order file
no longer tracked in `generatedWith.inputs`, PROBE order sorted instead of gate order, the RESTATE key filter,
`matches()` exact instead of substring, `N_GATING_FLIPS` counting every gating row.

Repro for one row (the others follow the same pattern; old/new strings are in the table above):

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; M=$(mktemp -d)
mkdir -p $M/tools/titan/results; rsync -a --exclude results --exclude node_modules $W/tools/titan/ $M/tools/titan/
for d in wave55-plan wave55-hyphen-ios-linebox wave55-android-paint-order; do rsync -a $W/tools/titan/results/$d $M/tools/titan/results/; done
python3 - $M/tools/titan/plan/plan_engine.py <<'PY'
import sys; f = sys.argv[1]; t = open(f, encoding='utf-8').read()
old = "        _arms.append(dict(_a, units=_left, drops=drops(_a['lane'], *_left), narrowedBy=_why))"
assert t.count(old) == 1; open(f, 'w', encoding='utf-8').write(t.replace(old, "        _arms.append(_a)"))
PY
TITAN_RUNS_ROOT=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf/tools/titan/runs TITAN_TREE_ROOT=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf node --test $M/tools/titan/plan.test.mjs | grep -E '^# (pass|fail)'
```

Expected: at least one failing test. Actual: `# pass 10 / # fail 0`. Both the frozen copy and the shared CLI take
`--reverted` / `--contingency`, so one more differential on the vendored listing with such a decision set (it runs
on CI) would pin all eight.

### S8 (minor) — test 1 launches the CLI by exec bit and shebang, against "never by exec bit"

`plan.test.mjs:219` spawns `plan-build` by bare name through PATH. That step needs mode 755 on `plan-build.py`
and a `python3` on PATH, and it runs under THAT `python3` (3.9.6 on this host), not the interpreter
`pythonOrSkip` returned. CONTRACT §2 Layout: "Drivers spawn scripts as `bash <path>` and `<python> -B <path>`,
never by exec bit". Not listed under DEVIATIONS.

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; M=$(mktemp -d)
mkdir -p $M/tools/titan/results; rsync -a --exclude results --exclude node_modules $W/tools/titan/ $M/tools/titan/
for d in wave55-plan wave55-hyphen-ios-linebox wave55-android-paint-order; do rsync -a $W/tools/titan/results/$d $M/tools/titan/results/; done
chmod 644 $M/tools/titan/plan/plan-build.py
TITAN_PYTHON=/opt/homebrew/bin/python3.12 node --test $M/tools/titan/plan.test.mjs | grep -E '^not ok|^# fail'
```

Expected: green (the mode of a file is not part of what the test proves). Actual: `not ok 1 … null !== 0`,
`# fail 1`. The same failure with mode 755 and a PATH that holds node, bash and env but no `python3`.

### S9 (minor) — forward use stops at the watchlist: the geometry command the default table renders is refused by the shared gate, and no test runs a rendered command

Test 3 checks that each rendered command names an existing file and carries `--exp`; it executes none but
`watchlist-check`. I ran all of them verbatim in a mirror tree (cwd = the mirror, the synthetic plan installed at
`tools/titan/results/wave97-plan/`, runs `synth-open` / `synth-pre` / `synth-final` as copies of the synthetic
run). watchlist-check, cells dump, ab-diff, score-gate, probe-readout and control-check accept their command
lines. The geometry command does not:

```
$ /opt/homebrew/bin/python3.12 -B tools/titan/geometry/gate.py synth-pre --exp tools/titan/results/wave97-plan/expectations.json --base synth-open --sections sec-a,sec-b --json …/geometry.json
REFUSED — gating / tally keys without a residual declaration (no --residual-specs SPECS):
  L1-alpha alpha.geometry.py [A] a1 ios (sec-a/a1.html ios)          (exit 2)
```

`gate.py` takes the declarations from `--residual-specs` or the plan's `geometryGate.residualSpecs`; the default
`geometry` template has neither a flag nor a placeholder for it, the engine does not check that a plan with gating
keys names one, and the synthetic forward-use plan has none. Consequence: a wave that follows the forward-use
fixture gets a stage-1 geometry read that exits 2, and then `adjudicate … --geometry` exits 2 for the missing file.
A stage-1 tool that renames a flag would likewise leave `plan.test.mjs` green (a missing tool does fail it).
Expected: the forward-use plan is readable end to end by the default commands (or the note says where it stops).

### S10 (minor) — per-wave values that are accepted or rejected by accident

All on the synthetic plan (`BOOT; syn s10`, then the edit, then `pb "${A[@]}"`):

- A lane id without a dash (`lanes = {'alpha': L1, …}`, arms renamed to match): every check passes, then
  `REFUSED — could not finish: IndexError: list index out of range` (exit 2) from the watchlist block's
  `name.split('-', 1)[1]`. The `L<n>-<name>` shape is required and written nowhere.
- `runOfRecord` given as a path (CONTRACT §2: "a run id OR a path"): the run resolves, then
  `no cells snapshot … <plan dir>/cells-/private/…/runs/synth-final.json` (exit 2): the path is pasted into a
  file name and into the suggested command.
- `passThreshold: -3`: exit 0 and the plan gates at `"floor": -3.0`; any number is accepted.
- `planDir` / `gateDir` are neither compared with the directory `--exp` names nor character-checked, while
  `sharedRoot` and `laneTreePrefix` are ("embedded in a shell string"): `planDir: "a b; rm \"x\""` is exit 0 and
  goes into every rendered command; a `plan.json` copied from the previous wave renders that wave's paths.
- `plan_engine.py:401` files what `on_revert` returns under `{'android': …}`: a wave-55 shape left in the
  engine, not under FOLLOW-UPS.

## Not a finding

- `df -g` in `BEFORE_EVERY_DEVICE_RUN` is BSD-only, verbatim from the record, and only parsed (`bash -n`) by
  the tests; device runs are macOS.
- `lanes = {}` writes an empty plan at exit 0 (0 watch lines); an empty section dir and a lane with nothing are
  accepted; test names with `( ) + [ ] . * ^ $ é '` go through, and `watchlist-check` reports unmatched 0.
- Read, not reproduced (so not counted): test 2's "--out not writable" case relies on `os.access` refusing a
  0555 directory, which it does not for uid 0; the GitHub-hosted runner is not root.
