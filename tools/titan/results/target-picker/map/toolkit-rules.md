# Checklist: a new tool in the shared toolkit (the target picker)

Sources are cited as path:line, relative to `tools/titan/` unless they start with `.github/`, `tools/`, `README.md`,
`CLAUDE.md` or `docs/`. "CONTRACT" = `results/shared-toolkit/CONTRACT.md` (the toolkit build contract). Rules marked
**(picker)** are my recommendation for the picker, not something a toolkit doc says. "Wave" = one round of the applier
campaign; "gate" = the device run that decides whether a wave ships; "lane" = one parallel work stream of a wave.

## 0. Files and layout

- [ ] Tool sits FLAT in `tools/titan/`: `target-picker.mjs` (thin CLI) + `target-picker-lib.mjs` (pure: no fs, no
      process) + `target-picker.test.mjs` (CONTRACT:120-122, 153). The name is a suggestion.
- [ ] Fixtures in `tools/titan/fixtures/target-picker/` with a `README.md` saying per file verbatim or synthetic, aim
      under 200 KB (CONTRACT:130-134). If it has a `goldens.json`, it MUST have both keys `"runs"` and `"commits"`
      (arrays of non-empty strings, `[]` for none), or `listGoldens` throws (gate-testkit.mjs:100-118; CONTRACT:313-315, 329).
- [ ] No path segment `out`, `build`, `out_probe`, `.build`, `node_modules`, `__pycache__`; no `*.log` / `*.class`
      file (gitignored at any depth; CONTRACT:135-142). Check: `git status --short --ignored -- tools/titan` shows no
      `!!` line of yours. No symlinks under `fixtures/`. Records are `.txt`.
- [ ] Header comment: what it is for, why it exists, provenance; comment the why of non-obvious blocks; target
      at most 300 lines per file (CONTRACT:182-187). CLAUDE.md asks for short, commented files too.
- [ ] No wave literal on a code line: `grep -nE 'wave[0-9]{2}' <tool files>` hits comment lines only; one unit test
      drives the tool end to end on a made-up wave (CONTRACT:54-57). Model: cells.test.mjs:247-253.
- [ ] No implicit default run and no implicit default plan (CONTRACT:212-216). If the picker reads no plan, `--exp` /
      `--wave` are usage errors (cells.mjs:145).
- [ ] Write only to paths the caller names (`--json` / `--out`); never inside a run dir, never beside the script
      (CONTRACT:168-169). Also refuse an output that is inside a run or over an input (not policed by several existing
      tools: FOLLOW-UPS W11).
- [ ] Paths in output are printed as the caller typed them; runs are passed as ids, and records echo the id
      (CONTRACT:170-176).
- [ ] CodeQL rules: no `RegExp` built from an argument, no backtracking-prone pattern on external text, no shell string
      built from an argument (argv arrays only) (CONTRACT:195-198). Match user terms as plain substrings
      (cell-rows.mjs:64-79).

## 1. Exit codes and the one-line refusal

- [ ] **0** computed / holds. **1** the tool's OWN verdict (a rule failed, drift, mismatch). **2** anything that stopped
      it judging: usage error, missing or wrong-shaped input, unreadable file, failed child command, unwritable
      stdout, unplanned error (GATE-TOOLKIT.md section (e); CONTRACT:166-167).
- [ ] **(picker)** A ranking tool has no pass/fail verdict: use 0 and 2 only, unless you define a verdict for 1.
- [ ] Exit 2 prints ONE line on stderr (after the usage line, for a usage error), never a bare stack.
      `TITAN_DEBUG=1` prints the stack.
- [ ] Implemented by `runMain(main, argv, usage)` (gate-common.mjs:153-165): `UsageError` ->
      `usage` newline `  REFUSED — <msg>`, returns 2; any other error -> `unfinishedLine(e)`
      (gate-common.mjs:169-173: `REFUSED — could not finish: <Name>: <first line> (exit 2; ...)`), returns 2.
      Refuse on purpose by `throw new UsageError(msg)` (class at gate-common.mjs:41-47, `exitCode = 2`).
      Libraries never call `process.exit`.
- [ ] Last line of the CLI, exactly this shape (cells.mjs:153-154):
      `if (isMain(import.meta.url)) process.exitCode = runMain(main, process.argv.slice(2), USAGE);`
- [ ] Do not copy score-gate.mjs's own ending: it uses `process.argv[1] === ...` and `process.exit`
      (score-gate.mjs, last three lines), both forbidden for new tools.
- [ ] One test launches the CLI through a symlink made in `os.tmpdir()` with no arguments and asserts exit 2 plus the
      usage line (CONTRACT:153-159; cells.test.mjs:111-117). Why: /tmp is a symlink on macOS; a naive main guard
      exits 0 having done nothing.

## 2. Helpers to reuse (do not re-implement)

### gate-common.mjs (tools)

| signature | use |
|---|---|
| `TITAN_DIR`, `REPO_ROOT` | absolute paths of `tools/titan` and the repo root (:36-37) |
| `class UsageError(message)` | a refusal; exit code 2 (:41) |
| `runsRoots({ runsRoot, env = process.env, ownRoot } = {})` | lookup roots in order: `--runs-root`, this tree's `runs/`, `$TITAN_RUNS_ROOT` (:58) |
| `resolveRun(idOrPath, opts)` | absolute run dir or `null`; tries the value as a path first (:65) |
| `requireRun(idOrPath, opts)` | the dir, or `UsageError` naming every root searched (:76) |
| `takeFlag(argv, name)` | the flag's value or `undefined`; throws if the value is missing or starts with `--` (:85) |
| `hasFlag(argv, name)` | bare flag present? (:94) |
| `positionals(argv, valueFlags = [])` | non-flag args; silently SKIPS every `--` word (:101) |
| `runsRootFromArgs(argv)` | value of `--runs-root` (:113) |
| `treeRootFromArgs(argv)` | value of `--tree-root` (:220) |
| `planPath({ exp, wave, repoRoot } = {})` | absolute expectations.json; exactly one of exp/wave; must exist (:126) |
| `planPathFromArgs(argv, opts)` | same, from `--exp` / `--wave` (:141) |
| `runMain(main, argv, usage)` | errors -> one line, returns 2 (:153) |
| `unfinishedLine(e)` | the unplanned-error line (:169) |
| `isMain(metaUrl, argv1 = process.argv[1])` | main guard, real paths on both sides (:180) |
| `PLATFORMS` | `['web','ios','android']` (:194) |
| `CAPTURE_DIRS` | platform -> composed capture dir name (:195) |
| `isComposedCapture(fileName)` | composed capture PNG, not a `__<n>.png` component one (:199) |
| `resolveTreeRoot({ treeRoot, env, ownRoot } = {})` | tree holding `tools/wpt/refs`: explicit, this tree, `$TITAN_TREE_ROOT`, this tree (:212) |
| `loadPlan(file)` | parsed JSON or `UsageError` (:226) |
| `revertedDecisions(exp)` | `exp.probeDecisions.reverted` or `[]` (:236) |
| `sha256File(file)` | hex digest (:241) |
| `requireSharp()` | workspace `sharp` with concurrency 1 (:249) |
| `pythonPath({ env } = {})` | `$TITAN_PYTHON`, else Homebrew 3.12, else `python3`; run with `-B` (:259) |
| `readCodePaths(file = tools/titan/code-paths.txt)` | pathspecs of "code a device run builds from" (:269) |

### gate-testkit.mjs (tests only; tools never import it)

| signature | use |
|---|---|
| `pythonOrSkip(t, { modules = [], env = process.env } = {})` | interpreter path, or `t.skip` + `null` (:24) |
| `localGateRuns(root)` | names under `root` that hold `sections/`, sorted (:41) |
| `localRunVerdict(id, opts = {})` | `{state:'present',dir}` / `{state:'no-runs'}` / `{state:'pruned',have}` (:55) |
| `localRunOrSkip(t, id, { source, ...opts } = {})` | dir; skip + `null` if no runs at all; THROWS if pruned (:68) |
| `localTreeOrSkip(t, opts = {})` | tree root with `tools/wpt/refs`, or skip + `null` (:80) |
| `gitCommitOrSkip(t, sha, { repoRoot } = {})` | `true`, or skip + `false` (:91) |
| `listGoldens(fixturesDir)` | `[{file, runs, commits}]` over every `fixtures/*/goldens.json` (:103) |

### Other reuse

- [ ] Scorer of record: `import { loadRun, diffRuns, isScored, isPass, PLATFORM_KEYS } from './score-gate.mjs'`; never
      copy, never edit it (CONTRACT:160-163). Also exported: `resolveRunDir`, `watchCells`. Use `requireRun` first,
      then `loadRun(dir)`.
- [ ] `cell-rows.mjs`: `splitKey(key)` (split at the LAST `|`), `watchKey(test, platform)` (`<sec>/<path>.html <platform>`,
      the spelling plans and reviews use), `parseTerms`, `matchesTerms`, `recordCellSpellings`, `matchReviewKeys`.
- [ ] `cells.mjs` exports `rejectUnknownFlags(argv, allowed)` (:67-75): unknown or repeated flag -> refusal. It is not
      in gate-common yet; its message mentions lookup terms, so copy or import knowingly.
- [ ] Python twin if needed: `gate_common.py` — `UsageError`, `runs_roots`, `resolve_run`, `require_run`,
      `resolve_tree_root`, `plan_path`, `read_code_paths` (Python 3.9 to 3.12, stdlib).

## 3. How CI finds tests

- [ ] `.github/workflows/ci.yml:89-101`, job `test tooling (node)`: ubuntu-latest, node 24, `npm ci`, then
      `node --test tools/visual/*.test.mjs tools/titan/*.test.mjs`.
- [ ] The glob does not recurse: a test in a subfolder silently never runs. Name it `tools/titan/<name>.test.mjs`.
      A Python package or shell self-test needs a top-level `.test.mjs` driver that spawns `bash <path>` /
      `<python> -B <path>` (CONTRACT:123-129, 351). A driver never spawns `node --test` (the child runs nothing, exit 0).
- [ ] The test set is STATIC: top-level `test()` calls registered from literals or a tracked data file; a test that
      cannot run calls `t.skip(reason)`. No `describe({skip})`, no subtests. `# tests` is equal in all environments
      (CONTRACT:333-345).
- [ ] No code line of a top-level `.test.mjs` spells `runs/wave<digits>-...` or `'runs', 'wave<digits>-...'`
      (CONTRACT:346-350; the guard is on branch `campaign/wave56-corpus-run`, and there is no
      `tools/titan/corpus-run*` file in this tree). Name synthetic runs `prev`, `cur`, `synth-open`.
- [ ] Committed fixtures are generated from fixture inputs only, never from a live file of the tree
      (CONTRACT, Addendum: a fixture embedding code-paths.txt went red when that file gained a line).
- [ ] Run-dir goldens go through `localRunOrSkip`; a missing tracked file FAILS, it does not skip
      (CONTRACT:307-319). A run-dir proof lasts about one wave, so at least one proof row must run on CI
      (CONTRACT:47-50).

## 4. The four test environments (GATE-TOOLKIT.md section (f); CONTRACT Addendum)

Run from the tree root, in bash. `CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf`
(read only). `F=tools/titan/target-picker.test.mjs`.

- [ ] **1 local inputs** — `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test $F`
      Catches: wrong results on real gate runs; the local-run goldens actually execute.
- [ ] **2 CI-like** — `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test $F`
      Catches: a hidden dependency on runs, refs or Python; a `# tests` count that moves.
- [ ] **2b CI-python** — once: `python3.12 -m venv --without-pip "$SCRATCH/ci-py"`; then
      `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON="$SCRATCH/ci-py/bin/python3" node --test $F`
      Catches: what env 2 skips but CI runs (Python-backed tests with no PIL / numpy). Without `TITAN_PYTHON`, this Mac
      picks Homebrew 3.12, which has PIL (FOLLOW-UPS W9).
- [ ] **3 campaign-like** — `bash tools/titan/results/shared-toolkit/camp-sim.sh $CAMP "$(mktemp -u)" $F`
      Catches: a test green here and on CI but red where waves run, because a tree's own `runs/` and `tools/wpt/refs`
      win over the variables (camp-sim.sh:6-9). It clones (`cp -cR`) refs and runs, never writes CAMP; the destination
      must not exist. Always pass the test files (with none, about twenty older tests fail in the copy).
      A run dir in the current directory also shadows `--runs-root` (W10).
- [ ] Put all `# tests` lines in the build note.

### Lessons from the first Linux run (results/shared-toolkit/cross/linux-first-ci.md)

The four environments model CI's inputs, not its shell (:22-23). GATE-TOOLKIT.md section (g) and FOLLOW-UPS W6 still say
"never run on Linux"; linux-first-ci.md is the later record (2026-12-21: 2875 tests, 4 failed, then fixed).

- [ ] No assumption that a locale exists: probe `locale -a`, else report the check as `NOT RUN` by name (:10).
- [ ] No assumption about bash behaviour: bash 3.2 (Mac) and 5 (CI) differ, e.g. a script started with stdout closed
      (`>&-`) exited 0 on Linux (:9). Decide "is fd 1 open" once, at the first line.
- [ ] No assumption about Python patch behaviour: deeply nested JSON raised `RecursionError` on 3.12.12 but parsed on
      3.12.3 (:11). Accept each exact whole-stderr shape; a `Traceback` still fails.
- [ ] Paths handed to a shell travel as environment values (`"$T_NODE" "$T_TOOL"`), not positional args or string
      pieces (:14-17; CodeQL; model cells.test.mjs:361-363).
- [ ] Also portable: no `stat -f`/`stat -c` (use node), stub macOS or device binaries or skip that one test, CI has no
      git identity, a depth-1 clone, no runs, no `tools/wpt` (CONTRACT:189-194).

## 5. Stamped test counts

- [ ] Adding tests changes the tooling count, stamped in THREE docs, each in the row
      `| tooling (node --test) | ... | 2875 |`: `README.md:216`, `CLAUDE.md:296`, `docs/STATUS.md:3159`.
- [ ] Check: `bash tools/visual/doc-staleness-check.sh` (0 all match, 1 stale). It recounts with the CI glob
      (tools/visual/doc-staleness-check.sh:85) and needs `npm ci` done. CI job `doc staleness (node)`, ci.yml:103-126.
- [ ] It only counts: it does not tell you the tests passed. If it cannot extract the count it warns and passes
      (:86-92), so read for `live: N unit tests`. Run the CI glob yourself for pass/fail.
- [ ] 2875 is what the docs say today; I did not re-run the suite or the check to confirm it.
- [ ] Those three docs, `tools/titan/README.md`, `fixtures/README.md`, `.github/*` were orchestrator-owned in the
      toolkit build (CONTRACT:101-108): a lane requests the edit. An edit to CLAUDE.md needs the user's authority, not an
      agent's.
- [ ] Also register: a row in `GATE-TOOLKIT.md` section (b); an exclude line in `code-paths.txt` for each reader file
      (`:(exclude)tools/titan/target-picker.mjs`, `...-lib.mjs`), else the picker counts as device-build code and can
      cause dirty-tree refusals (code-paths.txt:17-25). `gate-common.test.mjs:272-295` fails if an exclude names a
      missing file.

## 6. Mutation proof (CONTRACT:51-53, 546)

- [ ] Every new test is shown able to FAIL.
- [ ] Mutate a COPY where the test can be pointed at one. Otherwise: `cp` aside -> sha256 -> edit -> run -> `cp` back
      -> verify sha256, with both digests in the note.
- [ ] Note one line per test: the mutation, and that it failed. After an interrupted run, compare file digests with the
      note before anything else (an unrestored mutation may be left).

## 7. Pitfalls the new tool must avoid

### Reading nothing and reporting zero (the main one for a picker)

Ran here (2026-12-22, synthetic runs in a mktemp dir, `cells.mjs dump <run> --json`): (a) a section with `tests.list`
and no `manifest.json`, (b) a manifest `{}` with no `wpt` block, (c) a `sections/` folder with no sections. All three
printed `0 scored cells — web 0/0 · ios 0/0 · android 0/0` and exited **0**. `loadRun` does not refuse any of them
(score-gate.mjs `loadRun`: `hasManifest` false gives an empty section; a missing `wpt.results` becomes `{}`).

- [ ] **(picker)** Refuse (exit 2) on 0 sections or 0 scored cells.
- [ ] **(picker)** Name every section with `hasManifest === false`, with no `wpt.results`, or with `testsListed > 0` and
      no cells; refuse, or label the ranking as partial. Report `columns` shorter than `testsListed` (diffRuns calls
      these `missingSections` and `columnShorts`).
- [ ] **(picker)** "Nothing to pick" only when scored > 0 and failing = 0 (or the filter matched cells and none fail).
      A filter or term matching no cell is a different message. Empty terms are refused (cells.mjs:101-103).
- [ ] **(picker)** Per-test detail (veto flags, `lossyReasons`, divergence class, pair scores) is not returned by
      `loadRun`; the picker re-reads the manifests. An absent field is "unknown", counted and printed, never 0 or false.
- [ ] **(picker)** Label every estimate as an estimate, with what it was computed from and how many cells were unreadable.

### stdout and exit

- [ ] Never `process.exit()`: queued stdout is dropped, and a table piped to a slow reader was cut at 64 KB with exit 0
      (cells.mjs:38-40). Set `process.exitCode`. Test with `| (sleep 1; cat > file)` on a >64 KB output
      (cells.test.mjs:349-366).
- [ ] Closed or full stdout: many tools still exit 0 and lose the line (FOLLOW-UPS W2; reproduced here:
      `cells.mjs dump ... >&-` wrote the file and exited 0). No shared helper exists yet. **(picker)** write and check
      the write; a failure is exit 2.

### Flags and arguments

- [ ] Unknown, misspelled (`--x=y`), unused-by-subcommand or repeated flags are refused: `positionals` skips every `--`
      word and `takeFlag` reads only the first occurrence (cells.mjs:60-75; FOLLOW-UPS W5).
- [ ] A value flag without a value is exit 2 (`takeFlag` does it).
- [ ] Check EVERY output is writable before writing any (cells.mjs:77-90, 117); compute and refuse before the first
      write.
- [ ] Do not let a tab or newline in a test name corrupt a TSV: refuse (cell-rows.mjs:39-50).
- [ ] A bare run id is tried as a path under the cwd first (FOLLOW-UPS W10): **(picker)** print the resolved-from
      information you can without breaking the as-typed rule, or at least echo the id and section and cell counts.

### Tests and data

- [ ] No `node --test` spawned from a test. No assertion about the enclosing repo's state.
- [ ] Never run a frozen per-wave script from where it is tracked; use a scratch mirror (CONTRACT:79-89, 264-278).
- [ ] Never link into another session's tree; copy with `cp -cR` (CONTRACT:68; FOLLOW-UPS W18).
- [ ] Clean up test scratch dirs (FOLLOW-UPS W3).

## 8. What was run and what was only read

Ran: the three zero-cell runs and the closed-stdout case above; `cells.test.mjs` in environment 2 (20 tests: 17 pass,
0 fail, 3 skipped; node v22.21.0). Not run: environments 1, 2b, 3; the full tooling suite; doc-staleness-check.sh; CI.
Everything else comes from reading the files cited.

STATUS: COMPLETE
