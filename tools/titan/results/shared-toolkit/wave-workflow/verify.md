# Verify — lane `wave-workflow` (close-out of the skeptic round)

Run 2026-12-18 13:36–13:45 CET on `tooling/shared-gate-toolkit` (HEAD 919db670), node v22.21.0,
python3.12 at /opt/homebrew/bin (also /usr/bin/python3 3.9.6). Everything below was executed.
No lane file was edited: the ten owned files carry the digests of the note's FILES section before
and after my runs. Mutations ran in a mirror under `mktemp -d` (the note's mirror layout).

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
R=$W/tools/titan/wave-workflow/render.mjs
L55=$W/tools/titan/fixtures/wave-workflow/wave55.lanes.json
```

## Result in one paragraph

All seven findings are fixed: each repro now gives the expected result and the tests that were
added fail under the matching mutation. Goldens G1–G4 reproduce byte for byte, nothing is
gitignored, no per-wave file changed. **But the lane's test file is red right now wherever a
python3 exists: test 18 fails** (`# tests 19, pass 18, fail 1`). The S1 fix made test 18 spawn the
geometry lane's `gate.py` and assert WHICH refusal it prints; the geometry lane changed `gate.py`
after this lane's note (note 13:30, `gate.py` 13:37 and again 13:44) to check the plan's shape
before the runs. The bare run hides it because test 18 skips there. See N1.

## 1. Findings

| id | verdict | what I ran | what it shows now |
|---|---|---|---|
| S1 | fixed | The original repro (frozen shape against the shared tools) still exits 2, as it must: the tools did not change. The fix is in the render, so I rendered the wave-55 lanes file with `paths.geometryGate = tools/titan/geometry/gate.py`, `paths.cellsTool = tools/titan/cells.mjs`, `evidenceRun = wave55-final`, `baseRun = wave55-open`, `args.tree = $W`, cut both commands out of the prompts and ran them verbatim with `TITAN_RUNS_ROOT` / `TITAN_TREE_ROOT` set | cells: `node $W/tools/titan/cells.mjs lookup 'hyphens' wave55-final` → exit 0, 87 lines. gate: `python3.12 -B $W/tools/titan/geometry/gate.py wave55-final --exp <plan> --base wave55-open --lanes L1 --self-test` → exit 0, `self-test: HOLDS — 0 violation(s)` when the plan carries `geometryGate.residualSpecs`; exit 2 with the tracked wave-55 plan, which lacks that key (N2). All four roles carry the command. Wave 55 itself still renders the frozen shape (`"geometryPlanFlag":false,"cellsVerb":""`; G1–G3 equal). Test 13 now pins the shared strings (line 349, 351). Mutations: plan flag never set → 13 red; `lookup` never set → 13, 17 red; `--exp` pointed at PLAN.md → 13 red |
| S2 | fixed | the reviewer's six commands | `--check ""` exit 2 `--check given an empty value`; `--wave ""` exit 2; `--exp ""` exit 2; `--out ""` exit 2, 0 bytes on stdout, no file; `--check /nonexistent/pin.js` exit 2; `--wave 54` exit 2. Dropping the empty check (all flags, or `--exp` alone) turns test 11 red |
| S3 | fixed | the reviewer's three commands, plus `--out .`, a `chmod 000` pin, every flag repeated | `--check <dir>` → usage line + `REFUSED — cannot read --check file …: EISDIR`, exit 2; `--out <dir>/nodir/x.js` → `REFUSED — cannot write --out file …: ENOENT`, exit 2, nothing created; repeated `--lanes` → `--lanes given more than once`, exit 2 (same for `--out`, `--check`, `--wave`, `--exp`); EACCES pin exit 2. No stack trace, no exit 1 |
| S4 | fixed | the reviewer's mirror + D18 mutation; X1, X2, X3 alone and together with the pin regenerated; X7; X18; X19; X19b | D18 → test 14 red. X1 / X2 / X3 / all three, re-pinned → 14 red. X7 → 11 red. X18 → 7 red. X19 → 6, 7 red. X19b → 6, 7 red. `a--b` is now refused by both validator and schema. My own schema-vs-validator differential on 582 samples disagrees only on a duplicate lane id (2 samples; JSON Schema cannot say it) |
| S5 | fixed | the reviewer's `odd.mjs`, then each odd value alone (26 cases), then waves through the CLI | `odd.mjs` → `UsageError: lanes file has unknown key "dependsOn"`. Alone: wave -1 / 0 / 5 / 1e21 / 55.5, a run given as a path (`/abs/…`, `a/b`, `..`, `a b`), empty `python` / `branch`, empty `seamFiles` / `windows`, `dependsOn`, a null lane — all refused, each naming the value. One lane renders `— one lane,`. CLI: wave 0, 5, 1e21, -1 exit 2. Left over: whitespace-only strings (N4) |
| S6 | fixed | the reviewer's `inj.mjs` with ten names (LF, CR, U+2028, U+2029, NEL, DEL, TAB, `é`, a plain name with spaces) | every name outside printable ASCII → `render exit 2`, 0 bytes, `must be printable ASCII`; `ok name (1).json` renders and runs. `renderScript(…, {sourceName})` refuses the same strings as a library call. Dropping the upper bound of the check turns test 11 red |
| S7 | fixed | the reviewer's `rep.mjs`, plus the phrase in `head` and in `sp` | The difference is still there, by design: build EQUAL; skeptic / fix / reverify DIFFER (frozen rewrites the path, render keeps it). What was wrong was the claim, and that is corrected: note DEVIATIONS and the `prompts.mjs` comment (lines 93–98) now state the exact condition (`args.tree / head / sp` holding the phrase). Test 19 pins that the substitution is the only difference; restoring the frozen `.replace()` in the skeptic prompt (re-pinned) turns 19 red |

## 2. Tests

| run | `# tests` | pass | fail | skipped |
|---|---|---|---|---|
| `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/wave-workflow.test.mjs` | 19 | 18 | **1 (test 18)** | 0 |
| `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/wave-workflow.test.mjs` | 19 | 18 | 0 | 1 (test 18: interpreter not runnable) |
| the bare line with `TITAN_PYTHON=/usr/bin/python3` (3.9.6) | 19 | 18 | **1 (test 18)** | 0 |

`# tests` is equal (19 / 19), 19 top-level `test(` literals, no `describe`, subtest or `node --test`
child. The note's "pass 19" for the local line does not hold now (re-run at 13:38 and 13:44, same
result both times).

## 3. Goldens

| # | how compared | result |
|---|---|---|
| G1 | both scripts under the lane's stub, `JSON.stringify({meta,calls,result})` of each side written to two files, `cmp` | identical, 299258 B, sha256 380fec56…2d4a, 30 calls / 28 agent |
| G2 | same | identical, 86144 B, sha256 52dd0302…6250, 10 calls / 8 agent |
| G3 | same | identical, 184482 B, sha256 28f2abaf…4dfd, 19 calls / 17 agent |
| G4 | `node $R --lanes … --wave 55 --check <pin>` from `$W`; and `node $R --lanes $L55 > g4.out; cmp g4.out <pin>` | exit 0; `cmp` identical, 19140 B, sha256 9cf719ed…8fdb; CLI output equals `renderScript()`; the pin parses as a strict async function body |

Oracle: `git rev-parse HEAD:tools/titan/results/wave55-plan/build-workflow.js` = 93dc00e5…0d54,
sha256 06adae91…4e5e, as pinned.

## 4. Ignored files and per-wave folders

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep -c '^!!'` → 0.
- `git check-ignore -v --no-index` on each lane file → nothing; no symlink under the lane's folders.
- `GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'` → empty; no tracked file is modified anywhere; no `wave56-*` folder, no `tools/titan/runs` or `tools/wpt` in `W`.
- Forward-use grep: 2 hits, both comment lines (prompts.mjs:14, render.mjs:14).
- The wave-56 `literalRunReferences` guard (`git show c3d20ff9:tools/titan/corpus-run.mjs`) over the test, the stub and both tool files: 0 hits (its self-check line hits).

## 5. New findings

### N1 — blocking for a green sweep — test 18 is red wherever a python3 runs

```
cd $W && TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/wave-workflow.test.mjs | grep -E '^# (tests|pass|fail)|^not ok'
```

- actual: `not ok 18 - forward use: the rendered geometry self-test command is accepted by the shared gate.py`, `# tests 19 # pass 18 # fail 1`. The assertion at line 444 wants `/has no sections\/ directory|no run dir/`; `gate.py` answers `REFUSED — the plan …/w98.expectations.json is not a geometry plan this gate can read: no "interpreter" string (the pinned probe interpreter)`.
- cause: test 18 feeds `gate.py` a plan that is only `{ wave, lanes }` and asserts the ORDER of another lane's refusals. `tools/titan/geometry/gate.py` (geometry lane, mtime 13:37:35, again 13:44:12; this lane's note is 13:30:42) now calls `plan_problems()` before it resolves the runs. Same failure in a clean mirror and with python 3.9.
- why it matters: CI has python3 3.12, so this test fails there; the bare line of §2 skips it and reads green.
- fix direction (lane-owned test): give test 18 a minimal plan the gate accepts, or assert only exit 2 and "not `no plan named`".

### N2 — minor — the shared-shape geometry command works only when the plan carries `geometryGate.residualSpecs`

```
cd "$(mktemp -d)"; export TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP
/opt/homebrew/bin/python3.12 -B $W/tools/titan/geometry/gate.py wave55-final --exp $W/tools/titan/results/wave55-plan/expectations.json --base wave55-open --lanes L1 --self-test; echo "exit=$?"
```

- actual: `REFUSED — gating / tally keys without a residual declaration (no --residual-specs SPECS): …`, exit 2. This is exactly the command rule (4) renders for a shared `geometryGate` (it says "exit 0"). Adding `--residual-specs $W/tools/titan/fixtures/geometry/wave55_residual_specs.py`, or the key `geometryGate.residualSpecs` in the plan, gives exit 0 (`self-test: HOLDS`). The lanes file has no place for a specs path, and neither README nor note says a forward plan must carry the key. Tests 13 / 18 cannot see it (18 stops at the missing run).

### N3 — minor — the command shape hangs on a string prefix of the path

```
cd "$(mktemp -d)" && cat > p.mjs <<'EOF'
import fs from 'node:fs'; import path from 'node:path';
const W = process.argv[2];
const { configFromLanes } = await import(path.join(W, 'tools/titan/wave-workflow/render.mjs'));
const base = () => JSON.parse(fs.readFileSync(path.join(W, 'tools/titan/fixtures/wave-workflow/wave55.lanes.json'), 'utf8'));
for (const [n, e] of [['./ prefix', (l) => { l.paths.cellsTool = './' + l.paths.cellsTool; }], ['results/..', (l) => { l.paths.cellsTool = 'tools/titan/results/../cells.mjs'; }], ['per-wave copy of the shared tool', (l) => { l.paths.cellsTool = 'tools/titan/results/wave57-plan/cells.mjs'; }]]) { const l = base(); e(l); console.log(n, JSON.stringify(configFromLanes(l).cellsVerb)); }
EOF
node p.mjs $W
```

- actual: `./ prefix "lookup "` (the frozen wave-52 reader then gets `node /T/./tools/titan/results/wave52-gate/cells.mjs lookup '<terms>' wave54-final`; its line 18 takes `lookup` as the terms and `<terms>` as a run); `results/.. ""` (the shared reader without its subcommand, exit 2); `per-wave copy of the shared tool ""` (same, exit 2). All three lanes files pass `validateLanes`. A doubled slash does the same for the gate.
- also: deriving `geometryPlanFlag` from `paths.cellsTool` instead of `paths.geometryGate` (the two swapped, pin regenerated) passes 18 / 18 + 1 skip — no test renders a lanes file with one frozen and one shared reader.

### N4 — nits

- Mutations that survive (python hidden, baseline 18 pass + 1 skip): the repeated-flag refusal kept for `--lanes` only; U+2029 allowed by the validator; DEL allowed by the validator; `checkText` dropped for `paths.*` (a line break in a path). The schema still refuses the last three, so only the validator half is unpinned.
- Whitespace-only strings pass: `python: "   "` renders `` ` -B /T/…` `` (S5's shape with spaces instead of an empty string); same for `buildTagline`, a window, a path.
- The test never removes its `os.tmpdir()/wave-workflow-*` dir (130 of them on this host after today's runs), and one holds a file with a line break in its name.
- `--check` compares the header too, so a lanes file under another basename drifts (`--lanes l.json --check <pin>` → exit 1). Documented under DEVIATIONS (basename), predates the round; noted only because a renamed lanes file reads as "drift".
- Note TESTS section: the local line "pass 19" is stale (N1).

## Not checked

- The generated script under the real Workflow runner (stubs only).
- Linux: read, not run.
- An argv fuzz of `render.mjs main()` was not run: my first draft could have passed tracked files to `--out`, and the session's permission layer stopped it before anything executed. The explicit CLI cases in §1 (S2, S3) used copies and `--out` paths under `mktemp -d` only.
