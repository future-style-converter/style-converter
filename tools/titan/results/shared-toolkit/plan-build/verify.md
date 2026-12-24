# Lane plan-build — verification of the skeptic round (2026-12-18)

Reviewed at: `plan_engine.py` afbd3aca…, `plan-build.py` 2c8f0ded…, `plan.test.mjs` 8a5d8fa7… (the digests in
`_note.md`; all 22 owned-file digests in the note match the files). Nothing in W was edited; every mutation ran on a
mirror under `mktemp -d`; the three digests and the 19 fixture digests are unchanged after the review.
Interpreters: `/opt/homebrew/bin/python3.12` (3.12.12), `/usr/bin/python3` (3.9.6); node v22.21.0.

BOOT = the bootstrap line of `skeptic.md` (defines `syn`, `pb`, `R`, `A`, `T`); every repro below ran under bash.

## 1. Verdicts on S1–S10 (each repro re-run)

| id | verdict | what the repro shows now |
|---|---|---|
| S1 | fixed | `PYTHONOPTIMIZE=1`, `PYTHONOPTIMIZE=2`, `python3.12 -OO` and `/usr/bin/python3 -O`: exit 2, usage + `REFUSED — the plan checks are asserts…`, no `out/`. Without `-O` the same plan is exit 1 (`brief says "f 0.50"`). Mutant "guard removed" fails test 2. |
| S2 | fixed | The three `reverted.json` bodies, and the same three for `contingency.json` / `looks.json`: exit 2, two stderr lines (usage + REFUSED naming file and rule), nothing written. NaN threshold: exit 2. `.DS_Store` in `sections/`: exit 0, watchlist `cmp`-equal to the plain plan. `SystemExit("stop here")`: exit 2, one line. |
| S3 | fixed | s3a (list-shaped restate) exit 2; s3b (cell names no row) exit 1 `RESTATE names a cell with no prediction row`; s3c exit 0, report `restate 1`, `grep -c restated` = 1. `"gating": "yes"`, `"direction": "sideways"`, `"run": 3`: exit 2. Same unit twice: exit 1. |
| S4 | fixed | `pb … \| true` five times: exit 2, the one line `REFUSED — could not finish: BrokenPipeError…`, no interpreter lines, never 120 (both files are on disk; the finding allows this). `\| grep -q`, `\| head -1`: exit 0. `SystemExit(0)` and `KeyboardInterrupt()` in a data module: exit 2, one line, nothing written. The fix added a new hole: N1 below. |
| S5 | fixed | Both `{gateDir}` filled, exit 0. `{plan` at the end or before a blank: exit 2 `unclosed placeholder`. Left over in the same family: N4. |
| S6 | fixed | o1, o2 (`WATCHLIST.TXT`), o4, `--data <out>/expectations.json`, and `--out` given through a symlinked dir: exit 2, the input keeps its sha256. In-place regeneration (`--out` = the plan dir) still exit 0. |
| S7 | fixed | The repro mutant now gives `# pass 9 / # fail 1` (test 9). I re-applied 18 of the skeptic's mutants plus the old-shape one on mirrors with my own runner: all 19 killed (8 output-changing + old shape by test 9; append-only ×2 and `matches()` by test 4; default data name, `--wave` root, order file, probe order by test 3; restate filter, gating flips by test 5; temp cleanup by test 2). Unmutated baseline: 10 / 10. |
| S8 | fixed | Mirror with `plan-build.py` at mode 644: `# pass 9 / fail 0 / skipped 1` (the local-run test; no runs env in that repro). Same with a PATH holding node, bash and env but no python3. No spawn by bare name or exec bit is left in the test file. The same class came back through the S9 fix: N3. |
| S9 | fixed | Without `geometryGate.residualSpecs` plan-build now refuses (exit 1, names the keys). Test 3 executes 7 rendered commands; a renamed flag in the default `controls` or `floors` template fails test 3 (two mutants). The verbatim geometry command still exits 2, now `residual specs …/wave97-plan/residual_specs.py cannot be read (FileNotFoundError)`: the synthetic plan declares a file that does not exist. The note says where forward use stops (GOLDENS row 7, FOLLOW-UPS), which the finding accepts. Consequence, measured: a typo in the default `geometry` or `adjudicate` template (`--bse`, `--geometri`) leaves all 10 tests green. |
| S10 | fixed | (a) exit 2 `lane ids are '<short>-<name>'`; (b) exit 2 `runOfRecord must be a run id … not a path`; (c) `-3`, `0`, `1.5`, NaN exit 2, `1` and `0.9` exit 0; (d) unsafe / absolute `planDir`, unsafe `gateDir`, `planDir` of another wave: exit 2. `on_revert` returns `{platform: stems}`; row 6b reaches it (`mayMoveWithdrawn.android` 241 stems) byte-equal to the frozen copy. Left over: N6. |

## 2. Tests

| mode | `# tests` | pass | fail | skipped |
|---|---|---|---|---|
| local inputs set (`TITAN_RUNS_ROOT`, `TITAN_TREE_ROOT`), python 3.12 | 10 | 10 | 0 | 0 |
| local inputs set, `TITAN_PYTHON=/usr/bin/python3` (3.9.6) | 10 | 10 | 0 | 0 |
| `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent` | 10 | 1 | 0 | 9 |
| no local inputs, real python | 10 | 9 | 0 | 1 |

`# tests` is equal (10 and 10). 10 top-level `test()`, no subtests, no `describe`, no `node --test` spawn. The
wave-56 guard (`literalRunReferences` from `campaign/wave56-corpus-run`, read with `git show`) gives 0 hits on
`plan.test.mjs`.

## 3. GOLDENS, re-run by hand with a comparison script of my own

| row | result |
|---|---|
| 1 | watchlist `cmp`-identical to the record, 44148 bytes (local run `wave54-final`) |
| 2 | record and new file both round-trip `json.dumps(indent=1, ensure_ascii=False)`; equal after the generatedWith projection; key order equal; 20 recorded inputs with equal sha256; 5 dropped on the shared side, 0 on the record |
| 3 | frozen copy (scratch mirror, `--out`) reproduces both records; frozen vs shared watchlist identical; stdout differs in line 1 only (20 vs 25 input files) |
| 4, 5 | same as 1, 2 on the vendored listing (1435 stems; 4305 PNG names, 0 on either side only vs the real run) |
| 6 | same as 3 on the vendored listing |
| 6b | one mirror, both copies, the S7 decision set: both exit 0; watchlist identical; expectations equal outside generatedWith (argv equal); stdout differs in line 1 only; reached a narrowed arm (`drop-L4-U2` → `U2-android`), a withdrawn arm, the may-move withdrawal, 3 demotions, both contingencies; the plan differs from the recorded one (not vacuous). Run on the listing and on the local run. |
| 7 | test 3 (green in all python modes) |

## 4. Tree hygiene

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: no line.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. No `wave56-*` folder in W. No symlink, `__pycache__`
  or `.pyc` under the owned paths. `fixtures/plan` is 312 KB on disk, `wave55/` 184 KB.
- `grep -nE 'wave[0-9]{2}'` on the engine and the CLI: comment lines only.
- The new decision-file shape check accepts every real decision file (wave 55's five, in W and in CAMP).

## 5. New findings

### N1 MAJOR — with stdout closed, every run ends in exit 1 and a bare traceback

The block the S4 fix added at the end of the CLI (`plan-build.py:380-383`) calls `sys.stdout.flush()` and catches
only `OSError`. When file descriptor 1 is closed, Python sets `sys.stdout` to `None`.

```
BOOT; syn n1
pb --nope >&-; echo "rc=$?"                 # usage + REFUSED, then Traceback … AttributeError: 'NoneType' object has no attribute 'flush'; rc=1 (rc=2 with stdout open)
pb --help >&-; echo "rc=$?"                 # Traceback; rc=1
pb "${A[@]}" >&-; echo "rc=$?"; ls $R/out   # "REFUSED — could not finish: AttributeError … 'write'", then the Traceback; rc=1; both files written
```

Same on 3.9.6 and 3.12.12. A refusal (exit 2) and a successful build (files on disk) both come out as exit 1, the
code reserved for "a plan check failed", with a stack. The trigger is narrow (`>&-`, some cron / daemon launchers).
No test covers it: the mutant `except (OSError, AttributeError)` passes all 10 tests.

### N2 MINOR — seven conditions of the skeptic-round code are pinned by no test

Each mutant below, applied alone on a mirror, gives `# pass 10 / # fail 0` (local inputs set, 3.12). The note says
every mutant of this round's code was killed; these are other sub-conditions of the same lines.

| mutant | file |
|---|---|
| `unclosed()` without the end-of-string case (`m == len(tpl) or` dropped) | CLI |
| `passThreshold` accepts 0 (`0 <=` for `0 <`) | CLI |
| a decision row key may be an empty string (`and row[k]` dropped) | CLI |
| a lane id may be `-alpha` or `L1-` (`and all(n.split('-', 1))` dropped) | engine |
| the residual check ignores the `--residual-specs` exemption | engine |
| the data modules are left out of the input-vs-output check | CLI |
| `planDir` compared without `rstrip('/')` | CLI |

Repro for one: `mut.py`-style runner — copy `tools/titan` (without `results`, plus the three `wave55-*` dirs) to a
mirror, replace `not 0 < data['passThreshold'] <= 1` with `not 0 <= data['passThreshold'] <= 1` in the mirror's
`plan/plan-build.py`, run `node --test <mirror>/tools/titan/plan.test.mjs`.

### N3 MINOR — test 3 now needs `node` on PATH (the S8 class, through the S9 fix)

The rendered reader commands start with the bare word `node`, so they run under whatever node is first on PATH, not
`process.execPath`.

```
B=$(mktemp -d); ln -s /bin/bash $B/bash
PATH=$B:/bin:/usr/bin TITAN_PYTHON=/opt/homebrew/bin/python3.12 "$(command -v node)" --test --test-name-pattern='forward use' tools/titan/plan.test.mjs
# not ok … openingGate: exit 127 … bash: node: command not found
```

CI has node on PATH, so it is green there.

### N4 MINOR — tools-table templates: an unfilled placeholder at exit 0, and two refusals the documentation rules out

```
BOOT; syn n4; python3 -c "import json; f='$R/data/plan.json'; d=json.load(open(f)); d['tools']={'adjudicate':'node tools/titan/adjudicate.mjs {d}/score.json {plan} --run {run}'}; json.dump(d,open(f,'w'))"
pb "${A[@]}" >/dev/null; echo "rc=$?"; python3 -c "import json; print(json.load(open('$R/out/expectations.json'))['adjudicate'])"
# rc=0   node tools/titan/adjudicate.mjs {d}/score.json --exp tools/titan/results/wave97-plan/expectations.json --run {run}
```

The placeholder set is one global list; a placeholder that is valid for another command (`{d}`, `{run}`,
`{sections}` in `adjudicate` or `cellsDump`) passes validation and stays literal. Also: the note and the `scan()`
docstring say `${var}` stays literal, but `'node x ${HOME} {plan}'` is exit 2 `unknown placeholder {HOME}` and
`'awk "{print \$1}" {gateDir}/f {plan}'` is exit 2 `unclosed placeholder '{print'`. Only `${n:-0}`-style text stays
literal. The refusals are safe; the documented rule is wrong.

### N5 MINOR — an input at a staging name is consumed at exit 0

```
BOOT; syn n5; mkdir $R/o; cp $W/tools/titan/code-paths.txt $R/o/.watchlist.txt.plan-build-tmp
pb "${A[@]:0:6}" --out $R/o --code-paths $R/o/.watchlist.txt.plan-build-tmp >/dev/null; echo "rc=$?"; ls -a $R/o   # rc=0; the input file is gone
```

The S6 check compares inputs with the two output names only, not with the two temporary names. Contrived.

### N6 MINOR — run ids and dirs that pass the new character checks and render badly

`base: "--no-plan"` is exit 0 and renders `node tools/titan/control-check.mjs --no-plan synth-pre --exp …`;
`base: ".."` is exit 0; `planDir: "tools/titan/results/wave97-plan/"` is exit 0 and renders
`--exp tools/titan/results/wave97-plan//expectations.json`. (`BOOT; syn n6`, set the key in `$R/data/plan.json`,
`pb "${A[@]}"`.) `interpreter` is by design a free command prefix and is not checked.

## Not findings

- A scratch copy of the plan dir under another name is refused (`planDir … does not name the plan directory`): the
  documented cost of S10 (d).
- A closed pipe after a successful write prints `REFUSED — could not finish` although both files are on disk: the
  outcome S4 allows.
