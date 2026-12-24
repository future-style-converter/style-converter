# Lane note — wave-workflow

Built 2026-12-18 on `tooling/shared-gate-toolkit` (HEAD 919db670). Source:
`tools/titan/results/wave55-plan/build-workflow.js` (git blob
93dc00e585ed8fcdb733c790e7d8a04510ac0d54, sha256 06adae91…4e5e). Its rule
text and role prompts moved into pure template functions (`prompts.mjs`,
profile `own-worktree-v1`). Its per-wave literals moved into a lanes file
(`fixtures/wave-workflow/wave55.lanes.json` for wave 55). The generator
(`render.mjs`) writes one self-contained Workflow script per wave. The
orchestration core (ids filter, per-lane chain, return mapping) is copied
verbatim. v1 covers the build stage only, as the scope note set it.

## FILES

sha256 of each file this lane owns (all untracked, nothing staged):

```
4742cdb81854fd9a1b8aab498aefb0922b197b835898f1bddf37c731cb99073f  tools/titan/wave-workflow/prompts.mjs        (180 lines, pure templates + schemas + meta)
bbba0e4f2c3c13b728fc337696205f57063d836dbdc701a9eb330f7e95d83c9c  tools/titan/wave-workflow/render.mjs         (308 lines, generator + validator + CLI)
55b148ca619b8d5f7bf56701ea9659c20960e43a040001608e3239ca882f3d26  tools/titan/wave-workflow/lanes.schema.json  (173 lines)
707802b267821988c3951fec8c7be6801223d8f49f8507ba04b3b3b92018328b  tools/titan/wave-workflow/README.md
c137e7f8697186c8c982ef5f8a2ab48f45978490371bb061c254594b8587ed70  tools/titan/wave-workflow.test.mjs           (537 lines, 19 tests)
1127f470c94aa222f1ab0e313db93c2abfe8fd21f9e8f55549866193bf27c2af  tools/titan/fixtures/wave-workflow/README.md
b9cab13b7f3d9512b3a7ab1c469235cf360c1c7bb1e78521aa5311b76549e452  tools/titan/fixtures/wave-workflow/goldens.json
128ab05274dc742507767594db37d819e37541a31042f8f5e968b5f02252fcee  tools/titan/fixtures/wave-workflow/stub-harness.mjs
cf6c59a2060f708ffed2725b5921887e8b1a118af6931b4fd4d1788ef70e6865  tools/titan/fixtures/wave-workflow/wave55.build-workflow.gen.js.txt  (19221 B)
d905768c426579a4df714adecbea72440a54b9bc863e4f27612acf5265f3bb85  tools/titan/fixtures/wave-workflow/wave55.lanes.json
```

Beside this note:
- `differential-proof.txt`: the three differential transcripts, with the sha256 of each side, and the `--check` run against the render pin; a second block re-runs both after the skeptic round, a third after the verify round (transcripts unchanged both times, pin regenerated both times).
- `mutations.txt`: the transcript of the 16 build-round mutations, plus the runner source; then the skeptic-round mutations (mirror copies) and a replay of M1–M16 on the changed tests, with the mirror runner; then the verify-round mutations V1–V18 (same mirror runner).
- `verify.md`: the second reviewer's findings (N1–N4), dispositions in VERIFY ROUND below.

Ignored-files check, `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`:
no `!!` lines at all (re-run after the skeptic round and after the verify round: still none). No per-wave file was touched, and
`git status --short -- tools/titan/results/wave5*` is empty.

Forward-use grep, `grep -nE 'wave[0-9]{2}' tools/titan/wave-workflow/*.mjs`:
2 hits, both on comment lines (the provenance lines: prompts.mjs:14 and
render.mjs:14; re-run after the skeptic and verify rounds, same 2 hits). Test 15 enforces this. The literal-run guard pattern
(`runs/wave<N>-`, `'runs', 'wave<N>-'`) has 0 hits in the test file and the
stub harness.

## CLI

```
node tools/titan/wave-workflow/render.mjs --lanes <lanes.json> [--exp <expectations.json> | --wave <NN>] [--out <file> | --check <file>]
```

- With neither `--out` nor `--check`, the script goes to stdout. `--out` writes it to the file. `--check` re-renders and byte-compares with the file: exit 0 on a match, 1 on drift.
- `--exp` / `--wave` (optional, at most one, resolved by `planPath`) cross-check the plan. The render is refused (exit 2) unless the plan's `lanes` keys are exactly `<id>-<name>` of the lanes file, in order, and the plan's `wave` (when present) matches.
- Exit codes: 0 rendered, or `--check` matches; 1 `--check` drift; 2 usage error (no `--lanes`, a flag with no value, an EMPTY value, a repeated flag, an unknown flag, a stray positional, `--out` together with `--check`, `--exp` together with `--wave`), an unreadable or invalid lanes file, a lanes file name that is not printable ASCII, a plan mismatch, a missing or unreadable `--check` file (one message, `cannot read --check file <f>: <errno>`), an unwritable `--out` path, or any other error main() throws (gate-common `runMain`: one line, never a stack).
- Run the generated script with `Workflow({ scriptPath, args: { tree, head, sp, done?, only?, model? } })`. These are the runtime args of wave 55, unchanged.
- Library (render.mjs): `renderScript(lanes, {sourceName})`, `validateLanes`, `configFromLanes`, `crossCheckPlan`, `main(argv)`, `USAGE`, `REQUIRED`, `PATH_KEYS`, `OPTIONAL_PATH_KEYS`, `RUN_KEYS`, `WAVE_MIN`, `WAVE_MAX`, `FROZEN_PREFIX`, `PROFILES`.
- Library (prompts.mjs): `rules`, `buildPrompt`, `skepticPrompt`, `fixPrompt`, `reverifyPrompt`, `section`, `laneDir`, `worktree`, `EMITTED`, `LANE`, `SKEPTIC`, `metaFor`, `countWord`.
- The lanes file holds `wave`, `profile` (`own-worktree-v1`), `branch`, `devBase`, `evidenceRun`, `baseRun`, `openRun`, `python`, `deliveryDecision`, `buildTagline`, `windows[]`, `seamFiles[]`, `paths{plan, expectations, manifest, briefDir, cellsTool, refsDir, geometryGate, residualSpecs?}` and `lanes[{id, name}]`. `paths.residualSpecs` is optional (verify round N2): with a shared gate it renders `--residual-specs <tree>/<path>`; next to a frozen gate it is refused. The lane dir prefix (`tools/titan/results/wave<N>-`), the worktree prefix (`wave<N>`), the lane-count word and noun (`one lane` / `seven lanes`) are derived.
- Validation (validator and schema agree, test 7): unknown keys refused at every level; `wave` 10..9999; `evidenceRun` / `baseRun` / `openRun` are run ids `[A-Za-z0-9_][A-Za-z0-9._-]*`; every string non-blank and one line (no control character, DEL, U+2028 / U+2029); paths relative and in one normal spelling (no empty, `.` or `..` segment: no `./`, `//`, trailing `/`, `..`); `windows` / `seamFiles` non-empty; lane names `^[a-z0-9]+(-[a-z0-9]+)*$`.
- Reader command shapes are derived from the paths, each reader from its own: `paths.geometryGate` / `paths.cellsTool` under `tools/titan/results/` = a frozen per-wave copy, wave-55 shape (`<python> -B <gate> <run> --base <run> --lanes <id> --self-test`, `node <cells> '<terms>' <run>`); anywhere else = the shared tool, shared shape (`… <run> --exp <tree>/<paths.expectations> [--residual-specs <tree>/<paths.residualSpecs>] --base …`, `node <cells> lookup '<terms>' <run>`). A copy of a shared tool placed under `results/` counts as frozen (documented in the README and schema).

## GOLDENS

| # | command | expected record | result | CI | last green |
|---|---|---|---|---|---|
| G1 | the tracked `wave55-plan/build-workflow.js` and `renderScript(wave55.lanes.json)` are both evaluated in memory under the same stub (`fixtures/wave-workflow/stub-harness.mjs`: agent / parallel / pipeline / phase / log). Arg set A: `{tree:/TREE, head:HEADSHA, sp:/SP}`, every skeptic must-fix | meta, the 30 calls (28 agent: prompt, label, phase, model, schema) and the return value of the frozen script; transcript sha256 380fec56…2d4a | DIFFERENTIAL(93dc00e585ed8fcdb733c790e7d8a04510ac0d54, arg set A) — byte-equal (re-run after the skeptic and verify rounds: same sha) | yes | 2026-12-18 |
| G2 | the same, arg set B: `done [L1,L2]`, `only [L1,L3,L5]`, `model sonnet` | 10 calls (8 agent); sha256 52dd0302…6250 | DIFFERENTIAL(93dc00e5…, arg set B) — byte-equal | yes | 2026-12-18 |
| G3 | the same, arg set C: `done [L7]`; L1 builder dies, L2 skeptic dies, L3 skeptic clean, L4 fixer dies | 19 calls (17 agent); sha256 28f2abaf…4dfd | DIFFERENTIAL(93dc00e5…, arg set C) — byte-equal | yes | 2026-12-18 |
| G4 | `render.mjs --lanes fixtures/wave-workflow/wave55.lanes.json --wave 55 --check fixtures/wave-workflow/wave55.build-workflow.gen.js.txt` | the committed render pin (sha256 cf6c59a2…6865, 19221 B; regenerated in the verify round — only rule (4)'s template source line changed, the optional `--residual-specs` clause; was 9cf719ed…8fdb / 19140 B after the skeptic round, 03aea5f9…dbe8 / 19013 B before it); the lane keys of the tracked `wave55-plan/expectations.json` | exit 0. A self-pin of the generator's own output, NOT a historical record; it turns template drift into a reviewable diff | yes | 2026-12-18 |

The argument sets, their expected agent-call counts, the oracle's sha256
and the render pin live in `fixtures/wave-workflow/goldens.json`
(`runs: []`, `commits: []`). Every input is tracked, so no row goes stale
when the runs are pruned. If the frozen oracle changes, its sha256 no longer
matches the pin and the differential tests fail.

The frozen script is read as text and evaluated in memory under the stub.
That is exactly what the contract's wave-workflow decision prescribes. A
Workflow script has no fs, process or import access, so the evaluation has
no side effects and needs no Scratch mirror.

NOT REPRODUCIBLE, and not attempted (scope): byte regeneration of
`build-workflow.js` itself; the wave-52 / 53 / 54 build scripts and the
wave-53 / 54 S1 scripts (these are other profiles or stages); and
`wave52-plan/build-v2-result.json` and the lane notes, which are LLM output.

## TESTS

19 tests, a static top-level `test()` list. All run on CI: every input is tracked, and no run dir or device is needed. Test 18 needs a python3 (stdlib only, `pythonOrSkip(t, { modules: [] })`); it runs on CI (python3 3.12) and skips only where no interpreter runs. The temp dir is removed by an `after` hook (verify round N4).

1. differential G1 (arg set A; asserts all four roles rendered)
2. differential G2 (arg set B; exact label list, model override)
3. differential G3 (arg set C; dead or clean branches in the return value)
4. committed record: the wave-55 lanes file passes the `--wave 55` plan cross-check through the CLI, the render pin holds (`--check`, sha256, size), and every tracked path and brief named in the lanes file exists
5. CLI: `--out` bytes equal stdout, rendering is deterministic, `--check` passes on a fresh render and catches a hand edit (exit 1, DRIFT)
6. unit: `validateLanes` refusals (40 cases: the 12 of the build round, the 17 values of skeptic S4/S5, the 11 of the verify round — U+2029, DEL, a line break in a path, blank strings, `./`, `results/..`, `//`, a trailing `/`, residualSpecs next to a frozen gate), `L7a` is accepted, residualSpecs is accepted with the shared gate and refused with `..`, and a one-lane file reads "one lane"
7. unit: `lanes.schema.json` and the validator agree on required keys, types, path keys and the profile enum, AND give the same verdict on 44 sample lanes files (a small evaluator of the schema subset the file uses); the schema's path keys are PATH_KEYS + OPTIONAL_PATH_KEYS
8. unit: emitted-script shape (the meta is a JSON literal, the phase titles match their use, no clock, random, import or process, each prompt function emitted once)
9. unit: exact lane-id routing with L1 / L10 / L11 (a regression test for the wave-52 v1 `startsWith` bug)
10. unit: the rules contract per role: rules (0)–(8) in order, RESUME first, `TREES:` first line in the role's own worktree, the `patch: <name> sha256` lines, the STATUS last line, the plan lane key
11. CLI: usage refusals, 24 argv cases (+ empty values for every flag, an absent and an unreadable `--check`, an unwritable `--out`, each of the five value flags repeated, a reversed plan order, a line break in the file name), exit 2 with the usage line first
12. CLI: a launch through a symlink in os.tmpdir() with no arguments gives exit 2 and the usage line
13. forward use: a synthetic wave-97 lanes file and a synthetic plan via `--exp`, rendered by the CLI to a file and run under the stub, end to end; the geometry and cells commands carry the SHARED shape; two mixed lanes files (frozen cells + shared gate with residualSpecs; frozen gate + shared cells) give each reader the shape of its own path
14. no stale wave literal: a made-up wave-61 render (script, prompts and meta) names no wave except 61 and its declared runs (60), has no "seven" and no wave-55 sha, contains NONE of wave 55's lanes-file values (branch, dev sha, runs, interpreter, D18, tagline, each window, each seam file, each path, each lane name) and ALL of its own
15. no wave literal on a code line of render.mjs or prompts.mjs
16. purity: prompts.mjs has no import, process or console, and the emitted functions run when re-created from their source alone
17. forward use: the rendered skeptic cells command (shared `tools/titan/cells.mjs`) is spawned verbatim with args.tree = a throwaway tree in os.tmpdir() that links this tree's shared readers; it refuses only the missing run, never the command shape
18. forward use: the rendered geometry self-test command (shared `tools/titan/geometry/gate.py`, `--exp` at a synthetic plan the gate ACCEPTS — lanes, no probes, a pinned `interpreter` — and `--residual-specs`) is spawned verbatim; stderr is empty (no usage or plan refusal) and stdout starts with `REFUSED — --base <baseRun> has no sections/ directory`, exit 2
19. documented difference (S7): with args.tree = `/You are builder lane/x`, build prompts are equal and each skeptic / fix / reverify prompt differs from the frozen one by exactly the frozen `.replace()` substitution

Both `# tests` lines:
- with local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`): `# tests 19`, pass 19, fail 0, skipped 0 (re-run 2026-12-18 14:4x after the verify round; the earlier "pass 19" went stale when gate.py gained its plan check — verify N1)
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/wave-workflow.test.mjs`: `# tests 19`, pass 18, fail 0, skipped 1 (test 18: "python interpreter not runnable: /nonexistent (ENOENT)")
- same bare line with `TITAN_PYTHON=/usr/bin/python3` (3.9.6, no PIL / numpy), with `TITAN_PYTHON=/opt/homebrew/bin/python3.12`, and with TITAN_PYTHON unset (pythonPath → /opt/homebrew/bin/python3.12; the python3 on PATH here is /usr/bin/python3): `# tests 19`, pass 19, fail 0, skipped 0 each

Python: no Python code is owned. Test 18 spawns the geometry lane's `gate.py` with `/opt/homebrew/bin/python3.12` (pythonPath; it RAN on this host: 1 of 1). It needs no PIL / numpy (gate.py's imports and the checks before the base lookup are stdlib); also RAN with /usr/bin/python3 3.9.6 (green).

## MUTATIONS

Protocol: copy the file to mktemp, take its sha256, make an exact one-anchor
edit in place, run `node --test tools/titan/wave-workflow.test.mjs`, copy the
backup back, and check the sha256 again. All 16 restores matched:
prompts.mjs dd55d4dd…8875, render.mjs 103ce308…2771, lanes.schema.json
d61e9ed9…20a4, render pin 03aea5f9…dbe8. Full transcript: `mutations.txt`.

- M1 prompts: `(= dev ${X.devBase} + the committed` loses a space. Failed 1, 2, 3, 4.
- M2 render CORE: the `done` filter is dropped. Failed 2, 3, 4.
- M3 render CORE: a clean skeptic still triggers fix. Failed 3, 4.
- M4 render pin fixture: one trailing space added. Failed 4.
- M5 render CLI: `--out` appends a newline. Failed 5.
- M6 render: the duplicate-id check is removed. Failed 6.
- M7 schema: `openRun` is dropped from required. Failed 7.
- M8 render: the emitted script gains `Date.now()`. Failed 4, 8.
- M9 render CORE: `only` matches by `startsWith`. Failed 4, 9.
- M10 prompts: `(0)  RESUME FIRST` (double space). Failed 1, 2, 3, 4, 10.
- M11 render CLI: unknown flags are accepted. Failed 11.
- M12 render: the bare `argv[1] ===` main guard. Failed 12.
- M13 prompts: `countWord` gives digits from 3 up. Failed 1, 2, 3, 4, 13, 14.
- M14 prompts: the builder prompt hard-codes `of wave 55`. Failed 4, 13, 14, 16. The wave-55 differential stays green, which is the point of tests 13 and 14.
- M15 render: the worktree prefix hard-codes the `wave55` literal for wave 55. Failed 15.
- M16 prompts: reads `process.env`. Failed 16.

Skeptic round (all in MIRROR copies built by `git archive HEAD` + copies of the owned files, never in W, so W needs no restore; transcript and runner in `mutations.txt`). Every one failed at least one test:
- X1 branch hard-coded back (pin regenerated in the mirror). Failed 14 (survived 16/16 before the round).
- X2 the wave-55 windows list hard-coded (re-pinned). Failed 14 (survived before).
- X3 the wave-55 seam-file list hard-coded (re-pinned). Failed 14 (survived before).
- X4 `per PLAN §0 D18)` hard-coded. Failed 14 (survived before).
- X7 the plan cross-check made order-insensitive. Failed 11 (survived before).
- X18 schema lane-id pattern `^L[0-9]+$`. Failed 7 (survived before).
- X19 validator accepts a trailing `-`. Failed 6, 7 (survived before); X19b doubled `-` accepted: failed 6, 7.
- N1 gate plan flag never set (re-pinned). Failed 13, 18.
- N2 cells `lookup` never set (re-pinned). Failed 13, 17.
- N3 empty value accepted. Failed 11.  N4 unreadable `--check` rethrown raw. Failed 11.  N5 repeated flag accepted. Failed 11.  N6 file name unchecked. Failed 11.
- N7 unknown top-level key accepted. Failed 6, 7.  N8 wave range dropped. Failed 6, 7.  N11 run-id check dropped. Failed 6, 7.  N12 absolute path accepted. Failed 6, 7.
- N9 always plural (re-pinned). Failed 6.
- N10 the frozen `.replace('You are builder lane', …)` restored in the skeptic prompt (re-pinned). Failed 19.
- N13 schema top-level `additionalProperties: false` dropped. Failed 7.
- Verify round (mirror copies, same runner; transcript in `mutations.txt`). Every one failed at least one test:
  V1 `--residual-specs` never rendered (re-pinned): 13, 18. V2 flag misspelled `--residual-spec` (re-pinned): 13, 18 (the gate itself rejects it — test 18 proves the flag reaches gate.py's parser). V3 gate plan flag never set: 13, 18. V4 plan flag derived from `paths.cellsTool` (the reviewer's N3 swap): 13. V5 residualSpecs allowed next to a frozen gate: 6. V6 path spelling check dropped: 6, 7. V7 path check reduced to "no leading /": 6, 7. V8 `..` allowed: 6, 7. V9 schema path pattern restored to the old one: 7. V10 repeat refusal for `--lanes` only: 11. V11 validator allows U+2029: 6. V12 validator allows DEL: 6, 7. V13 `checkText` dropped for paths: 6, 7. V14 blank accepted: 6, 7. V15 schema text pattern without the non-blank lookahead (python): 7. V16 test-file mutant, the N1 state (plan without `interpreter`): 18. V17 `residualSpecs` missing from the schema: 7. V18 an unreadable `--check` rethrown raw (no existsSync guard behind it any more): 11.
- Replay of M1–M16 on the changed tests: every one still fails (M1 1-4,19; M2 2-4; M3 3,4; M4 4; M5 5; M6 6; M7 7 — anchor re-cut for the one-key-per-line schema; M8 4,8; M9 4,9; M10 1-4,10,19; M11 11; M12 12; M13 1-4,13,14,19; M14 4,13,14,16; M15 15; M16 16).

## DEVIATIONS FROM CONTRACT

- **§0.5 "synthetic plan passed by `--exp`"**: this tool's per-wave input is a lanes file (`--lanes`), not an expectations.json, so `--exp` / `--wave` is an OPTIONAL cross-check of the lane keys. The forward-use test passes both a synthetic wave-97 lanes file and a synthetic wave-97 plan via `--exp`. There is no implicit plan default. Without `--exp` / `--wave` the cross-check is simply skipped.
- **§2 Shape, "pure library separate from a thin CLI"**: the owned file list fixes `prompts.mjs` + `render.mjs`. `prompts.mjs` is the pure library (test 16). `render.mjs` holds the pure generator functions (`renderScript`, `validateLanes`, `configFromLanes`, `crossCheckPlan`; none of them touches fs or process) and, behind `isMain`, the CLI `main`.
- **§2 "paths printed as typed"**: the header comment of the generated script names the lanes file by BASENAME. The full path as typed would make `--check` depend on cwd, so basename it is, as the land-units decision does for its manifest and plan. The `--check` and `--out` status lines do print paths as typed.
- **Test-only code under fixtures/**: `fixtures/wave-workflow/stub-harness.mjs` is a harness the lane wrote, not vendored code, so it is `.mjs` and not `.txt`. The scope note asks for a harness committed under `fixtures/wave-workflow/`. It evaluates script text with the AsyncFunction constructor. The text is a tracked file or a render, never external input.
- **The `.replace('You are builder lane', …)`** of the wave-55 skeptic, fix and reverify prompts is dropped. The rules' own text never contains the phrase, so for every real tree path the call is a no-op (G1–G3 byte-equal). It is NOT a strict no-op: when args.tree / head / sp themselves contain "You are builder lane", the frozen copy rewrote that path inside the rules (e.g. `shared tree /You are the skeptic of/x`) and the render keeps the path as given. Deliberate (the frozen behaviour is the defect); pinned exactly by test 19 (skeptic S7). The build-round wording "never matched … unchanged" overstated this.
- **Reader command shape derived from the path** (skeptic S1): rather than a new required key (which wave 55 lacks), `configFromLanes` sets `geometryPlanFlag` / `cellsVerb` from whether `paths.geometryGate` / `paths.cellsTool` sit under `tools/titan/results/`. Wave 55 (frozen copies) renders byte-identically to the frozen script; a lanes file naming the shared tools gets commands those tools accept (tests 17, 18).
- **File length**: `render.mjs` is 308 lines (target ≤300; the verify-round validator rules added 17). `wave-workflow.test.mjs` is 537 lines (target ≤300). It is one static test list; splitting it would put tests in a second top-level file outside this lane's owned list.

## ORCHESTRATOR REQUESTS

1. `tools/titan/code-paths.txt`: add the line `:(exclude)tools/titan/wave-workflow`. The generator renders orchestrator prompts and is never built into a device run. Before this branch it lived under `results/`, which was excluded.
2. `tools/titan/README.md`, tool table row:
   `| wave-workflow/render.mjs | Generate a wave's BUILD Workflow script (builder → skeptic → fix → re-verify per lane, profile own-worktree-v1) from its lanes.json; --check detects drift of a committed render. Replaces the per-wave wave<NN>-plan/build-workflow.js copies. | node tools/titan/wave-workflow/render.mjs --lanes <lanes.json> [--exp <expectations.json> \| --wave <NN>] [--out <file> \| --check <file>] |`
3. `tools/titan/fixtures/README.md` row:
   `| wave-workflow/ | wave55.lanes.json (wave 55's lanes data, back-filled from wave55-plan/build-workflow.js), the committed wave-55 render (.txt), the Workflow stub harness, goldens.json (runs [], commits []) |`
4. Tooling test count: this file adds 19 tests (static; was 16 before the skeptic round).
5. `.claude/skills/wave/SKILL.md` Phase 2, and the user memory `lane-fanout-model-and-resume.md`, still point at `wave52-plan/build-workflow-v2.js` as the template. Repoint them to `tools/titan/wave-workflow/render.mjs` with a per-wave lanes.json. These are orchestrator-owned and outside the repo respectively; not edited here.

## FOLLOW-UPS

- Wave-55 prompt defect kept for byte identity: rule (1) says "Never commit, checkout, stash or reset anywhere", while rule (5) tells the lane to run `git -C <wt> checkout -- .`. Fix it in a reviewed prompt change, then re-pin the render fixture (G4 goes red by design).
- Rule text that still carries wave-55 plan structure (PLAN §0 / §2 / §3 / §4 / §8 step 3 / step 9½, rule 2b, `fix-r1`, `seam-registry.md`, "the opening-gate records") stays as profile text. A wave whose PLAN numbering changes needs a new profile (for example `own-worktree-v2`), not an edit of v1.
- Out of v1 (scope note): the plan stage (wave-52 plan-workflow) and the S1 stage (wave-53/54 s1-workflow); the shared-tree / mkdir-lock profile of waves 53/54; the wave-52 v2 `dependsOn` and "DONE skips build but still audits" options; a `lanes[]` generator from expectations.json (plan-build lane).
- Kept as wave-55 behaviour, not changed: reverify runs even when the fix agent returned null. The fix agent also gets should-fix defects (every non-nit).
- `--check` compares the header line too, which names the lanes file by basename, so `--lanes renamed.json --check <pin>` reads as drift (verify N4, documented in the README). Not changed: dropping the name from the header, or skipping the header in the compare, would change the committed render pin's meaning; a reviewed change can do it with a re-pin.
- The render cannot tell whether a forward plan carries `geometryGate.residualSpecs`; the README says a wave needs it or `paths.residualSpecs`. A cross-check (plan has gating geometry keys, neither is set → refuse) would duplicate the geometry gate's own rule and is left out.
- 136 `wave-workflow-*` dirs from earlier runs remain in this host's `$TMPDIR` (not removed by this lane: other sessions' runs may be among them). New runs remove their own dir.

## SKEPTIC ROUND

Findings in `skeptic.md` (2026-12-18). Each was reproduced first with the reviewer's command; tests, goldens, the ignored-files check and the mutation proof were re-run after the fixes (above).

- S1 (major) FIXED — reproduced: `gate.py wave55-final --base wave55-open --lanes L1 --self-test` → "REFUSED — no plan named", exit 2; `cells.mjs 'hyphens' wave55-final` → "unknown subcommand", exit 2. Fix: command shape derived from the tool path (DEVIATIONS); the shared shape adds `--exp <tree>/<expectations>` / `lookup`. Test 13 now pins the shared commands; new tests 17 / 18 spawn them verbatim against the shared tools (they refuse only the missing run). Wave-55 differential unchanged (same transcript shas); mutations N1, N2.
- S2 (major) FIXED — reproduced: `--check ""`, `--wave ""`, `--exp ""` exit 0, `--out ""` printed 19013 B. Fix: presence by `!== undefined`, an empty value is "REFUSED — <flag> given an empty value" exit 2. Re-run: all four exit 2. Test 11 cases; mutation N3.
- S3 (minor) FIXED — reproduced: EISDIR / ENOENT stack traces exit 1; repeated `--lanes` silently ignored. Fix: both wrapped as UsageError ("cannot read --check file", "cannot write --out file", exit 2); a repeated value flag is refused. Test 11 cases; mutations N4, N5.
- S4 (minor) FIXED — reproduced on a mirror: the D18 mutation survived 16/16. Fix: synthetic lanes values no longer overlap wave 55's; test 14 asserts every wave-55 lanes-file value absent and every synthetic value present; test 11 adds a reversed-order plan; test 7 compares schema and validator verdicts on 27 samples; the validator now refuses `a--b` like the schema. X1–X4, X7, X18, X19 all fail a test now (X1–X3 with the pin regenerated).
- S5 (minor) FIXED — reproduced: the odd lanes file rendered "wave-1-build", "one lanes", `runs//abs/…`, "self-test (` -B …", "()" with exit 0; `dependsOn` dropped. Fix: unknown keys refused at every level, wave 10..9999, run ids, non-empty one-line strings, relative paths, non-empty windows / seamFiles (schema mirrors all of it); a one-lane file renders "one lane". Re-run: the repro is refused ("unknown key \"dependsOn\""); waves 0, 5, 1e21 exit 2. Test 6 (17 new cases); mutations N7, N8, N9, N11, N12, N13.
- S6 (minor) FIXED — reproduced: `render exit 0 ["INJECTED-FROM-FILENAME", …]`. Fix: `renderScript` refuses a `sourceName` that is not printable ASCII (exit 2 through the CLI). Re-run: "render exit 2 stdout bytes 0 … must be printable ASCII". Test 11 case + a U+2028 unit assertion; mutation N6.
- S7 (minor) FIXED (claim corrected, behaviour kept by design) — reproduced: build:L1 EQUAL, skeptic / fix / reverify DIFFER with `tree: '/You are builder lane/x'`. The render's text is the intended one; the note and the prompts.mjs comment now state the exact condition, and test 19 pins that the ONLY difference is the frozen substitution; mutation N10 (restoring the frozen replace) fails it.

No finding was deferred; nothing is added to FOLLOW-UPS by this round.

## VERIFY ROUND

Findings in `verify.md` (second reviewer, 2026-12-18 13:36–13:45). Resumed at 14:40: the ten owned files matched the FILES digests of the skeptic round, so no unrestored mutation was present. Each item was reproduced first.

- S1–S7 — confirmed closed by the reviewer; still closed (G1–G3 same transcripts, all of tests 1–19 green).
- N1 (blocking) FIXED — reproduced: `not ok 18`, `REFUSED — the plan … is not a geometry plan this gate can read: no "interpreter" string`. Fix: test 18's synthetic plan is one gate.py accepts (lanes, no probes, `interpreter`); it lives in a throwaway tree in os.tmpdir() at the lanes file's relative path (the N3 rule forbids reaching it by `..`). The assertion is stricter, not weaker: stderr empty, stdout starts with `REFUSED — --base <baseRun> has no sections/ directory`. Green with python3.12, /usr/bin/python3 3.9.6 and the default interpreter; skips only for TITAN_PYTHON=/nonexistent. Mutation V16 (plan without interpreter) turns 18 red; V2 shows the gate's parser is reached.
- N2 (minor) FIXED — reproduced: the shared-shape command on wave55-final with the tracked plan → `gating / tally keys without a residual declaration`, exit 2. Fix: optional lanes key `paths.residualSpecs` (schema + validator; refused next to a frozen gate), rendered as `--residual-specs <tree>/<path>`; README says a forward wave needs it or the plan's `geometryGate.residualSpecs`. Evidence: the command rendered with `paths.residualSpecs = tools/titan/fixtures/geometry/wave55_residual_specs.py` exits 0 on wave55-final / wave55-open (`self-test: HOLDS — 0 violation(s), 0 self-check failure(s)`). Wave 55 lacks the key, so G1–G3 are unchanged; the self-pin G4 was regenerated (one template line). Tests 6, 7, 13, 18; mutations V1, V2, V5, V17.
- N3 (minor) FIXED (class) — reproduced: `./` → `"lookup "` (frozen reader handed a subcommand), `results/..` and a per-wave copy → `""`; a doubled slash the same. Fix: ONE rule instead of more prefix cases — a path must be in its normal spelling (no empty, `.` or `..` segment), validator and schema; a shared-tool copy under `results/` is classified frozen by definition (README, schema description). The "also": test 13 now renders two mixed lanes files (one frozen and one shared reader each way). Mutations V4 (the reviewer's swap) → 13; V6–V9 → 6 / 7.
- N4 nits — FIXED: the four surviving mutants are killed (V10 repeat refusal → 11 with every flag repeated; V11 U+2029 → 6; V12 DEL → 6, 7; V13 checkText for paths → 6, 7); whitespace-only strings refused in validator and schema (V14, V15); the test removes its temp dir (`after` hook; checked: the count of `wave-workflow-*` dirs is unchanged by a run); the TESTS "pass 19" line is corrected. The redundant `--check` existsSync guard was deleted (the read's own catch covers ENOENT; V18). FOLLOW-UP (documented, not changed): `--check` drift on a renamed lanes file (README now says so).

Re-run after the fixes: both `# tests` lines 19 / 19 (pass 19; pass 18 + 1 skip); G1–G3 byte-identical with the same shas, G4 exit 0 on the new pin; ignored-files check 0 `!!`; `git status --short -- 'tools/titan/results/wave5*'` empty; no `wave56-*` path in W; forward-use grep 2 hits, both comments; literal-run guard 0 hits. No per-wave file touched; no orchestrator-owned file edited. ORCHESTRATOR REQUESTS unchanged (test count still 19).

## CLOSING STEP — no-geometry wave

Cross-lane closing step (2026-12-21): a wave whose plan declares no geometry key can now finish (`cross/forward-use-chain-2.md` N1 / N2). Full record — the design, files changed with sha256, 58 mutants (all killed), the four environment lines — in `cross/no-geometry-wave.md` (runner `cross/no-geometry-wave.mutate.py.txt`, transcripts `cross/no-geometry-wave.mutants.txt`). This lane's part:
- `render.mjs` (`noProbeLanes`, `C.noGeometryProbe` only when non-empty) and `prompts.mjs` rule (4): with `--exp` / `--wave`, a lane whose plan entry has no geometry probe gets "this lane declares no geometry probe (…), so it owes no geometry self-test." instead of the self-test clause; lanes with probes keep the wave-55 text (differentials A–C green). Render pin `fixtures/wave-workflow/wave55.build-workflow.gen.js.txt` re-rendered from `wave55.lanes.json` (embedded template changed), `goldens.json` sha256 `b3d6ddfd…` / 19392 B.
- `wave-workflow.test.mjs`: 21 tests (was 19). FOLLOW-UP: `wave-workflow/README.md` still describes rule 4 as a self-test for every lane (outside that step's files).

STATUS: COMPLETE
