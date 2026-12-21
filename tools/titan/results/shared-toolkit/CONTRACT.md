# Shared gate toolkit — build contract (v2)

Branch `tooling/shared-gate-toolkit` (off dev `919db670`). Every lane builds
against this file. Three more inputs per lane:

- `map/<family>.json` — one reader's findings per tool family, with line cites;
- `scope/<lane>.md` — what four critics said about your lane (v1 scope, what
  is out of scope, and the hazards they verified);
- `critique/*.json` — the critics' full findings.

**Where a map or a scope note disagrees with this file — paths, shims, which
lane builds what, flag names — this file wins.** Map files cite paths under
`/private/tmp/claude-501/...` (a session scratchpad). Those files may be gone
and are never a golden, an oracle, or a pointer in a note: regenerate what you
need and commit the harness under your `fixtures/<tool>/`.

v2 folds in the critique of v1 (35 blocking findings). What changed most: a
fourth proof kind (differential), a static test list, how frozen per-wave
code may be run, required `--root` for the git tools, one code-paths file,
and a stage split that lets `readout` find its dependencies built.

## 0. Goal

Each wave re-forked its gate helper scripts into
`tools/titan/results/wave<NN>-gate/` and `wave<NN>-plan/`. This branch adds
ONE shared, tested copy of each under `tools/titan/`, parameterized by run
ids, paths and the wave's data files, and PROVEN to behave like the copies it
replaces.

Done for a tool means all five:

1. **Shared tool** at its path in §3, with the per-wave ids and paths lifted
   into flags or a per-wave data file.
2. **Unit tests** on synthetic inputs pass. JS and shell tests and
   stdlib-only Python tests run on CI. Python tests that need PIL or numpy
   run on the campaign machine and skip on CI (no pip step is added here).
3. **Proof**, one row per record in the note, in this order of preference:
   - `IDENTICAL` — fed a past wave's inputs, the output equals the committed
     record byte for byte;
   - `PROJECTION(name)` — equal after a projection the note names and
     justifies (the dropped lines or keys are listed);
   - `DIFFERENTIAL(frozen blob sha, inputs)` — the frozen per-wave copy and
     the shared tool are run on the SAME inputs and their outputs are
     byte-equal; the frozen copy is the oracle and is run only as "Scratch
     mirror" (§2) allows;
   - `NOT REPRODUCIBLE(why)`.
   A tool is done with at least one of the first three, AND at least one
   proof row must run on CI (a committed-record golden, or a differential on
   a synthetic or vendored input). A proof that needs a run dir has a shelf
   life of one wave; the CI row is what still guards the tool after that.
4. **Mutation proof**: every new test was shown able to fail. Mutate a COPY
   where the test can be pointed at one; otherwise `cp` → sha256 → edit → run
   → `cp` back → sha256 verify, with both digests in the note.
5. **Forward use**: the tool's code holds no wave literal
   (`grep -nE 'wave[0-9]{2}'` hits comment lines only), and one unit test
   drives it end to end with a synthetic plan for a wave that does not exist,
   passed by `--exp`.

## 1. Trees and hard rules

- `W` = this worktree, the ONLY place you write:
  `/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit`.
- `CAMP` = the campaign tree, READ ONLY, another session's:
  `/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf`.
  It holds the gitignored run dirs (`tools/titan/runs/`), the frozen refs
  (`tools/wpt/refs/`) and the untracked `wave56-gate/`, `wave56-plan/`. Never
  write there, never run git there, never run a tool with a write side effect
  there. Never create a `tools/titan/runs` or `tools/wpt` symlink in `W`.
- **Git in `W` is read-only.** Allowed: `show`, `diff`, `log`, `grep`,
  `cat-file`, `ls-files`, `ls-tree`, `rev-parse`, `for-each-ref`,
  `merge-base`, `status`, `hash-object` (without `-w`), `archive`,
  and `git clone --shared --no-checkout "$W" <mktemp dir>`. Run every git
  command with `GIT_OPTIONAL_LOCKS=0` (or `git --no-optional-locks`) so none
  refreshes the index. Forbidden: add, commit, checkout, switch, restore,
  reset, stash, clean, apply, merge, rebase, revert, cherry-pick, am, rm, mv,
  worktree add/remove/prune, branch, tag, update-ref, fetch, pull, push, gc,
  prune, config. Many lanes share this tree; one checkout destroys the
  others' work.
- **Never run a frozen per-wave script from its tracked location**, in either
  tree. Many write beside themselves or run git on the repo that holds them:
  `plan-build.py` (without `--out`), `plan-prose.py --fill`,
  `snapshot-cells.mjs`, `wave56-plan/cells.mjs`, `installed-build-hash.sh`,
  `ab-arms5x.selftest.sh`, `ab-arms55.revert-check-proof.sh`,
  `land-units.sh --emit-manifest`, `land-units.selftest.sh` (`git worktree
  add`), `final5x-analysis.sh`, `wave52-gate/tripwires.mjs`, `*.replay.py`,
  `*.geometry.py --fakes`, `readers-calibration.sh`, `toolkit-proofs.sh`,
  `fix-r6.zones.py --write`. Run a COPY from a Scratch mirror (§2). If a
  tracked file under `wave5*-*/` changed anyway, put it back with
  `git show HEAD:<path> > <path>` and say so in the note.
- **A tool that does git work by nature** (land-units, ab-arms) is exercised
  ONLY in a throwaway repo under `mktemp -d`: `git init -q -b main <dir>`, or
  `git clone --shared --no-checkout` of this repo's object store — never a
  worktree of it, never `W` or `CAMP`, not even in `--check` / dry-run mode.
  Set `user.name`, `user.email` and `commit.gpgsign=false` in THAT repo's
  config (CI has no global git identity).
- **No devices**: no gate-driver.sh, section-runner.sh, test-all.sh,
  emulator, simulator, adb, gradle, xcodebuild. `build-hash.sh` runs only
  with `ADB` and `XCRUN` pointing at stubs. Every run of `ab-arms.sh` or
  `build-hash.sh` sets `TITAN_DEVICE_POOL_DIR` to a `mktemp` dir; nothing
  reads or writes `/tmp/titan-device-pool` (it belongs to a real gate).
- **Edit ONLY the files your lane owns (§3).** Orchestrator-owned:
  `score-gate.mjs`, `red-square-census.mjs`, `gate-common.mjs`,
  `gate-testkit.mjs`, `gate_common.py`, `code-paths.txt` and their tests,
  `tools/titan/README.md`, `tools/titan/fixtures/README.md`, `README.md`,
  `CLAUDE.md`, `docs/*`, `.github/*`, `tools/package.json`,
  `.claude/skills/*`. If you need a change there, write the exact request in
  your note under `ORCHESTRATOR REQUESTS` and use a local helper meanwhile.
- **Per-wave folders `tools/titan/results/wave5*-*/` are history**: do not
  edit, move, re-header or replace any file in them with a shim. Never create
  any path under `tools/titan/results/wave56-*/` in `W`: those folders exist
  untracked in `CAMP` and its resync would overwrite them.
- Run only your own test files. The orchestrator runs the full sweep.
- Scratch goes to `$TMPDIR` (`mktemp -d`), never the repo. Heavy steps
  (Python image goldens, self-tests, `git clone`) run under `nice -n 19`.

## 2. Conventions for every shared tool

### Layout

- JS and shell tools sit FLAT at the top of `tools/titan/`, with a sibling
  `tools/titan/<name>.test.mjs`. CI, the wave sweep and the doc count all run
  the unquoted glob `tools/titan/*.test.mjs`, which does not recurse: a test
  in a subfolder silently never runs. Exception: `wave-workflow/` (a
  generator and its templates); its test is the top-level
  `wave-workflow.test.mjs`.
- A Python package lives in its own folder (`geometry/`, `plan/`,
  `lanekit/`) and its tests are driven by a top-level `<pkg>.test.mjs`.
  Shell self-tests likewise. Drivers spawn scripts as `bash <path>` and
  `<python> -B <path>`, never by exec bit.
- Fixtures go in `tools/titan/fixtures/<tool>/` (aim for under 200 KB per
  tool), with a short `README.md` saying per file whether it is verbatim
  (from which record or run) or synthetic. Larger golden inputs are read in
  place from the tracked per-wave folders. An expected output too large to
  vendor is pinned as sha256 + byte length in `goldens.json`.
- **Nothing you write may sit under a path segment named `out`, `build`,
  `out_probe`, `.build`, `node_modules` or `__pycache__`, or end in `.log` or
  `.class`**: `.gitignore` ignores them at any depth, so the file exists here
  and silently never reaches CI. Synthetic run trees that need such names
  (`sections/<sec>/out/`) are built at test time under `os.tmpdir()`. No
  symlinks under `fixtures/` or the package folders. Before writing
  `STATUS`, run `git status --short --ignored -- tools/titan` and
  list every `!!` line of yours in the note; there must be none.
- Per-wave data a golden needs that is not a tracked file (a back-filled
  `plan.json`, `landing.tables`, `lanes.json`, snapshot args) is written
  under your `fixtures/<tool>/`, never into the per-wave folder.
- A lane that starts from an UNTRACKED campaign file (the wave-56 copies)
  copies it verbatim, on first use, to `fixtures/<tool>/wave56/<name>.txt`,
  records its sha256 and the copy date in `goldens.json`, and cites THAT copy
  as provenance and as golden input (the 200 KB aim does not apply to it).

### Shape (model: `tools/titan/score-gate.mjs`)

- Split a pure library (no fs, no process) from a thin CLI. The CLI's main
  runs only behind `isMain(import.meta.url)` from `gate-common.mjs`. The bare
  `process.argv[1] === fileURLToPath(import.meta.url)` test is forbidden:
  under `/tmp` and `$TMPDIR` (symlinks on macOS) it is false, the tool exits
  0 having done nothing, and exit 0 reads as "holds". Each tool's test
  launches the CLI once through a symlink made in `os.tmpdir()` with no
  arguments and asserts exit 2 plus the usage line.
- Import the scorer idiom (`isScored`, `isPass`, `loadRun`, `PLATFORM_KEYS`)
  from `./score-gate.mjs`; never copy it. `score-gate.mjs` and
  `red-square-census.mjs` are NOT edited: call
  `censusRun(runDir, { repoRoot })` as a library, never its CLI.
- Shared helpers come from `./gate-common.mjs` (tools) and
  `./gate-testkit.mjs` (tests only) — §4. Do not re-implement them.
- Exit codes: 0 computed / holds; 1 a rule failed or a leak; 2 usage error,
  missing input or refusal. A tool that already has more codes keeps them.
- Write only to the paths given by `--json` / `--out`; never inside a run
  dir, never beside the script.
- **A path that appears in output is printed as the caller typed it** (with
  `--wave`, as `tools/titan/results/wave<NN>-plan/expectations.json`), never
  in resolved form; resolve only for reading. A golden whose record embeds a
  relative OUTPUT path (`json → tools/titan/results/wave55-gate/...`) is
  produced with cwd = a `mktemp` dir that mirrors that relative path, never
  with cwd = `W`, because the as-typed path would overwrite the tracked
  record. Runs are passed as IDs (records echo the id).
- **Where a committed record pins a refusal line, keep that line byte for
  byte**: call `resolveRun()` and print the record's own message.
  `requireRun()` / `runMain()` wording is for refusals no record pins. A
  recorded refusal that exists only because of an implicit per-wave default
  is NOT REPRODUCIBLE by design; say so in the note.
- Header comment: what the tool is for, WHY it exists, and its provenance —
  which per-wave copy it started from, with that copy's git blob sha
  (`git rev-parse HEAD:<path>`), or for an untracked source
  `git hash-object <file>` plus "untracked in the campaign tree on <date>".
  Comment the why of each non-obvious block. Target ≤300 lines per file;
  split a library when it grows past that.
- Records are `.txt`, never `.log`.
- Portable: tools and tests run on macOS (bash 3.2, BSD userland) AND on
  ubuntu-latest (bash 5, GNU coreutils, node 24, python3 3.12 without PIL, a
  depth-1 clone with no git identity, no `tools/titan/runs`, no `tools/wpt`).
  Get mtimes and hashes from node or python, not from `stat -f … || stat -c …`.
  A test that needs a macOS-only or device binary (xcrun, adb, lsof, pgrep)
  stubs it on PATH or skips that one test with the reason.
- CodeQL (it analyses JS, Python and workflow files): no `RegExp` built from
  an argument, no backtracking-prone patterns on external text, no shell
  string built from an argument (argv arrays; in Python no `shell=True`, no
  `os.system`). Vendored code-like fixtures are stored as `.txt`.

### Parameters (same names in every tool)

- **Runs**: a positional or flag value is a run id OR a path. Resolve with
  `resolveRun()`: the path itself, then `--runs-root <dir>`, then this tree's
  `tools/titan/runs/`, then env `TITAN_RUNS_ROOT` (a fallback for a tree that
  lacks the run, never an override — the scorer of record ignores it).
- **Tree root**: a tool that reads `tools/wpt/refs`, resolves a manifest
  `browserRef.path`, or spawns a command a plan embeds takes
  `--tree-root <dir>` / env `TITAN_TREE_ROOT`, resolved by
  `resolveTreeRoot()` (explicit; else this tree when it has the refs; else
  the env var). Refs and manifest paths resolve against it; plan commands run
  with cwd = tree root.
- **Plan**: `--exp <expectations.json>` or the shorthand `--wave <NN>`
  (= `tools/titan/results/wave<NN>-plan/expectations.json`). There is NO
  implicit default: that default is what forced a fork per wave. This applies
  to tools that read a plan. A tool that reads none (ab-diff,
  watchlist-check, cells, build-hash, corpus-snapshot) accepts neither flag
  and treats them as a usage error. `control-check` alone also has
  `--no-plan` (bare: no carriers, every change is a leak); exactly one of the
  three is required.
- **Wave-specific values** a per-wave copy hard-codes (a lane or unit id, a
  run id, a band) are read, in order, from an OPTIONAL expectations key when
  present, then from a CLI flag. With neither, the tool refuses (exit 2) or
  omits the class — it never falls back to the wave-55 literal. The wave-55
  golden passes the flag, and the value is recorded in your `goldens.json`.
  `--base` has no literal default: it is `exp.base` when the plan has it
  (wave 55 does), else required. Fixed label text that carries a wave-55 name
  ("L6 band") stays verbatim in the default format and goes under FOLLOW-UPS.
- **Code paths**: what counts as "code a device run builds from" is ONE file,
  `tools/titan/code-paths.txt` (one pathspec per line; read it with
  `readCodePaths()` / `read_code_paths()`, or in shell by dropping `#` and
  blank lines). `build-hash.sh`, `ab-arms.sh` and the plan engine's pre-run
  check take `--code-paths <file>`; no tool embeds the list. Wave-55 goldens
  pass `fixtures/<tool>/wave55.code-paths.txt` (wave 55's seven lines).
- `--sections a,b`, `--lane <id>`, `--json <file>` keep the meaning they have
  in the per-wave copies. A flag given without its value is a usage error
  (exit 2), never silently eaten. `takeFlag` / `hasFlag` do not mutate argv;
  use `positionals(argv, valueFlags)` for the rest.
- **The git tools have NO default tree.** `ab-arms.sh` and `land-units.sh`
  require `--root <dir>` (exit 2 without it; `AB_ROOT` is accepted as an
  alias for ab-arms). They refuse (exit 2) when `--root` has the same
  `git rev-parse --git-common-dir` as the repo holding the script unless
  `--live` is given; tests never pass `--live`. Self-tests verify, before the
  first mutating git call, that `git -C "$R" rev-parse --show-toplevel` is
  the scratch repo and is outside `W`.

### Compatibility

- The default output is the newest format. **Wave-55 records are reproduced
  byte for byte.** Wave-56 records are untracked and another session's: a
  small one is copied to `fixtures/<tool>/wave56/` (sha256 and copy date in
  `goldens.json`) and compared by a projection of the quoted output lines; a
  large one is compared by sha256 and byte length. The run `wave56-open` is a
  stalled partial: never name it in a `goldens.json`.
- An older wave's format gets a `--format` / `--compat` switch only when a
  golden for it exists locally AND the switch is a few lines. Otherwise that
  record is compared by a named projection, or left as "the frozen per-wave
  copy is the record" — say which in the note.
- Do not fix behaviour here if the fix breaks byte identity with a record.
  List it under `FOLLOW-UPS`. (Fixed interfaces in §3 are the exception.)
- The expectations.json schema is unchanged. New optional keys may be READ
  when present; nothing may REQUIRE a key wave 55 lacks. No shim at an old
  per-wave path.

### Scratch mirror (the only way to run frozen per-wave code)

Frozen per-wave scripts find runs, refs and plans from their own location.
To run one as an oracle, build a mirror under `mktemp -d` with the same
relative layout:

- `<m>/tools/titan/results/<waveNN-x>/…` — COPY the script and what it reads
  beside itself. Node resolves symlinks, so JS files and everything they
  import (e.g. `score-gate.mjs`, `safe-name.mjs`) must be copied, not linked.
  `git archive HEAD tools/titan | tar -x -C "$m"` is the quick way.
- `<m>/tools/titan/runs` → a symlink to `$TITAN_RUNS_ROOT` (a link inside the
  mirror is fine; the rule against symlinks is about `W`).
- `<m>/tools/wpt/refs` → a symlink to `$TITAN_TREE_ROOT/tools/wpt/refs`.
- Python always runs with `-B` and `PYTHONDONTWRITEBYTECODE=1`.

Read the script first: run it only if it writes to stdout or to a path you
pass, or its writes land inside the mirror.

### Python

- The interpreter is `pythonPath()`: `$TITAN_PYTHON`, else
  `/opt/homebrew/bin/python3.12` when it exists, else `python3`; always with
  `-B`, never `-I` or `-s`. Code must run on 3.9 through 3.12. Tests are
  stdlib `unittest` (pytest is not installed); no scipy.
- Run and tree resolution come from `tools/titan/gate_common.py` (the twin
  of `gate-common.mjs`; parity is pinned by a test). Import it by putting
  `tools/titan` on `sys.path`. Shared pixel helpers live in
  `tools/titan/geometry/geomlib/` (geometry lane); stage-2 Python lanes
  import them the same way.
- A stdlib-only suite (plan, plan-prose) passes `modules: []` to
  `pythonOrSkip` so it runs wherever python3 exists. Only suites that import
  PIL or numpy may skip for them. On THIS host a skipped Python test is a
  failure: the note states the interpreter, the PIL and numpy versions and
  how many Python tests RAN.
- Commands embedded in a wave-55 plan keep their literal
  `/opt/homebrew/bin/python3.12 -B` prefix (byte identity).

### Tests

All tests are in the top-level `.test.mjs`. Kinds:

- **Unit** — synthetic inputs built in `os.tmpdir()` or small fixtures. CI.
- **Committed-record golden** — inputs and expected output are tracked
  files. CI. A missing file under `tools/titan/fixtures/`, or in a per-wave
  folder that exists, FAILS the test. Skip only when the whole per-wave
  folder is absent, with the reason.
- **Differential** — the frozen per-wave copy and the shared tool on the
  same synthetic or vendored input; stdout plus `--json` identical. CI when
  the frozen copy is tracked and safe to run from a mirror.
- **Local-run golden** — needs a run dir. Run ids live in your
  `tools/titan/fixtures/<tool>/goldens.json` under the fixed top-level key
  `"runs": ["<id>", …]`. `localRunOrSkip(t, id, { source })` is three-state:
  no gate run on the machine → skip with the reason; the run is there → the
  test runs; other gate runs are there but this id is not → the test FAILS.
  Name the fewest runs you can; prefer the run of record (`wave55-final`).
  Tests that also need the frozen refs use `localTreeOrSkip(t)`.
- **Local-history golden** — needs a commit that is not on dev (per-wave
  commits are reachable only through PR refs, and CI clones at depth 1). If
  the blobs needed total under 200 KB, VENDOR them under `fixtures/<tool>/`
  with the commit sha in the file name and make it a committed-record
  golden. Otherwise list the shas under `"commits": […]` in `goldens.json`,
  guard with `gitCommitOrSkip(t, sha)`, read objects with
  `git show <sha>:<path>` or `git archive <sha> <paths> | tar -x -C <tmp>`,
  or work in a `git clone --shared --no-checkout` throwaway.

`goldens.json` always has both keys, `"runs"` and `"commits"` (use `[]`).

Rules for every test file:

- **The set of tests is STATIC.** Every test is a top-level `test()`
  registered at import time from literals or a tracked data file — never
  from interpreter output, a directory listing, an env var, or which goldens
  are on disk. A test that cannot run calls `t.skip(reason)` (or
  `{ skip: reason }`). No `describe({ skip })`, no subtests. A Python
  package's driver lists its case names as a literal array, plus one test
  that checks the array against the interpreter's own discovery when the
  interpreter is present. `# tests` for your file must be the same number
  with and without runs, Python and PIL: run it twice —
  `node --test <file>` and
  `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test <file>`
  — and put both `# tests` lines in the note. (CI compares this count with
  the number stamped in three docs.)
- **No code line of a top-level `.test.mjs` may spell `runs/wave<digits>-…`
  or `'runs', 'wave<digits>-…'`** (comment lines are exempt). A guard on
  `campaign/wave56-corpus-run` fails the whole suite on it. Name synthetic
  runs without the wave shape (`prev`, `cur`, `synth-open`); expected text
  that contains such a path lives in a fixture file, never inline.
- A driver or self-test never spawns `node --test`: under the runner the
  child inherits `NODE_TEST_CONTEXT`, runs nothing and exits 0. Import the
  code or spawn the CLI itself.
- PNG outputs are never byte goldens (encoders differ, and the refs were
  rewritten after the wave-55 records). Compare the text index beside them,
  plus dimensions and count.
- A ported self-test (a) builds every repository inside its own `mktemp -d`;
  (b) asserts nothing about the enclosing repo (status, refs, worktree list,
  stash list) or about `/tmp/titan-device-pool`; (c) writes nothing beside
  itself — the transcript goes to stdout and the `.test.mjs` driver holds
  it; (d) takes its root from an explicit argument; the driver asserts that
  root is outside `W`.
- Local goldens are run by the lane with
  `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`.

## 3. Lanes and file ownership

All paths are under `tools/titan/`.

**Stage 1** (parallel; no lane needs another's files):

| lane | owns | starts from |
|---|---|---|
| control-check | `control-check.mjs`, `control-check-lib.mjs`, `control-check.test.mjs`, `fixtures/control-check/` | `wave56-gate/control-check.mjs` (CAMP, untracked — vendor it first); `wave55-gate/control-check.mjs` |
| adjudicate | `adjudicate.mjs`, `adjudicate-lib.mjs`, `adjudicate.test.mjs`, `fixtures/adjudicate/` | `wave55-gate/adjudicate.mjs` |
| probe-readout | `probe-readout.mjs`, `probe-readout-lib.mjs`, `probe-readout.test.mjs`, `fixtures/probe-readout/` | `wave55-plan/probe-readout.mjs` |
| ab | `ab-diff.mjs`, `ab-diff.test.mjs`, `ab-arms.sh`, `ab-arms.selftest.sh`, `ab-arms.test.mjs`, `fixtures/ab/` | `wave52-gate/ab-diff.mjs`, `wave55-gate/ab-arms55.sh` |
| cells-snapshot | `cells.mjs`, `cell-rows.mjs`, `cells.test.mjs`, `corpus-snapshot.mjs`, `corpus-snapshot.test.mjs`, `fixtures/cells/`, `fixtures/corpus-snapshot/` | `wave56-plan/cells.mjs` (CAMP, untracked), `wave52-gate/cells.mjs`, `wave55-plan/snapshot-cells.mjs`, `wave55-gate/make-snapshot55.mjs` |
| build-hash | `build-hash.sh`, `build-hash.test.mjs`, `watchlist-check.mjs`, `watchlist-check.test.mjs`, `fixtures/build-hash/`, `fixtures/watchlist-check/` | `wave55-gate/installed-build-hash.sh`, `wave52-plan/watchlist-check.mjs` |
| land-units | `land-units.sh`, `land-units.selftest.sh`, `land-units.test.mjs`, `fixtures/land-units/` (incl. `wave55.landing.tables`) | `wave55-plan/land-units.sh` |
| geometry | `geometry/` (`geomlib/`, `gate.py`, residual engine + CLI, `tests/`), `geometry.test.mjs`, `fixtures/geometry/` | `wave55-plan/geometry-gate.py`, `wave55-plan/residual-read.py`, `wave53-plan/geometry_common.py` |
| wave-workflow | `wave-workflow/` (`prompts.mjs`, `render.mjs`, `lanes.schema.json`, `README.md`), `wave-workflow.test.mjs`, `fixtures/wave-workflow/` | `wave55-plan/build-workflow.js` |
| plan-prose | `plan/plan-prose.py`, `plan/json-intended-diff.py`, `plan-prose.test.mjs`, `fixtures/plan-prose/` | `wave55-plan/plan-prose.py`, `wave55-plan/regen.expectations-diff.py` |
| review-sheets | `review-sheets.mjs`, `review-sheets-lib.mjs`, `review-sheets.test.mjs`, `fixtures/review-sheets/` | `wave52-gate/review-sheets.mjs` |

**Stage 2** (after stage 1; they call stage-1 tools):

| lane | owns | depends on |
|---|---|---|
| readout | `readout.mjs`, `readout-lib.mjs`, `readout-verdict.mjs`, `readout-prepare.mjs`, `readout-run.mjs`, `readout-paths.mjs` (round 4 split), `readout.test.mjs`, `fixtures/readout/` (incl. `probe97/`) | control-check, adjudicate, probe-readout, watchlist-check, cells, ab-diff, geometry gate, review-sheets; `red-square-census.mjs` as a library with `repoRoot`; score-gate. Reads the pinned watchlist from `fixtures/watchlist-check/`, does not copy it |
| plan-build | `plan/plan_engine.py`, `plan/plan-build.py`, `plan.test.mjs`, `fixtures/plan/` | `cells.mjs dump`, `gate_common.py`, `code-paths.txt` |
| lanekit | `lanekit/` (Python), `lanekit.mjs`, `lanekit.test.mjs`, `fixtures/lanekit/` | `geometry/geomlib`, `gate_common.py` |
| census | `cell-census.mjs`, `cell-census.test.mjs`, `doc-audit.mjs`, `doc-audit.test.mjs`, `fixtures/census/` | `cell-rows.mjs`; the red-square predicate imported from `red-square-census.mjs` |

Not built in this branch (no reproducible record; the frozen copies are the
record): `tripwires.mjs`, doc-audit `pointers` / `anchors`, mutation-check,
the wave 52–54 plan generators, the wave 53/54 shared-tree land scripts,
`integrate-seams`, patch-mode arms (`device-ab.sh`). The residual engine is
the geometry lane's; no other lane builds a second copy.

Lane-specific decisions (they override the maps):

- **control-check** — wave-55/56 format with `--exp` / `--wave` /
  `--no-plan`. `control-final-union.{json,txt}` IDENTICAL (local runs); the
  wave-56 calibration lines by projection from a vendored copy.
- **adjudicate** — `--base` from `exp.base` or required. Wave-55 final and
  wave-54 final IDENTICAL from tracked files (both CI). The R4 floor and R5
  duplicate-count fixes are FOLLOW-UPS, as is the BACKLOG.md:755-760 header
  wording.
- **probe-readout** — wave-55 wording by default; the may-move owner from an
  optional plan key or `--may-move-owner`.
- **ab** — `ab-diff.mjs` keeps the recorded refusal `no run dir for <id>`
  (exit 2). `ab-arms.sh` takes `--root` (required), `--wave <NN>`,
  `--gate-dir <dir>`, `--hashes <file>`, `--code-paths <file>`,
  `--pool-dir <dir>` (or `TITAN_DEVICE_POOL_DIR`; `--run` requires one
  explicitly), `--hasher <script>` and `--ab-diff <script>`. The two readers
  default to the copies BESIDE `ab-arms.sh` (an arm checks out other commits
  in `--root`, where they may differ or be absent); `gate-driver.sh` and
  `own-processes.sh` are the tree's instrument and come from
  `$ROOT/tools/titan/`. The self-test stubs all four and fails if a real one
  is reached. Nothing is derived from a wave number baked in the script.
- **build-hash** — fixed CLI
  `build-hash.sh <label> [--out <file>] [--root <dir>] [--code-paths <file>]`:
  prints its block on stdout ALWAYS and appends the same block to `--out`
  only when given (no default beside itself). Block text is wave 55's,
  unchanged. Env: `TITAN_DEVICE_POOL_DIR`, `ADB`, `XCRUN`. `ab-arms.sh`
  calls `bash "$HASHER" "<label>" --out "$HASHES" --root "$ROOT" --code-paths "$CODE_PATHS_FILE"`
  (round 4: the runner hands its own list to the hasher, so the two can
  never read different lists).
- **land-units** — `--tables <file> --manifest <file> --exp <file> --root
  <dir>` all explicit; nothing resolves next to the script; output prints the
  manifest and plan by basename. The tables header carries `subjectPrefix`,
  `laneIds`, `landedBy`, `planRef`, `commitTrailer`, `freshSecs`. The busy
  pattern becomes
  `gate-driver\.sh|section-runner\.sh|test-all\.sh|provision-devices\.sh|ab-arms([0-9]+)?\.sh`
  (a required change: the shared runner is `ab-arms.sh`). The self-test runs
  the engine with a `pgrep` shim first on PATH that lists only the pids it
  planted, because the guard counts an unreadable cwd as busy and the ab
  self-test starts short-lived `gate-driver.sh` stubs at the same time.
  History goldens are Local-history tier in a `git clone --shared` throwaway.
- **geometry** — `gate.py` with wave-55 semantics (`--exp`, `--base`,
  `--tree-root`, `--runs-root`, `--residual-specs`); wave-55 SPECS / WINDOWS
  move to a Python data module under `fixtures/geometry/`; `geomlib` is
  seeded from `geometry_common.py` plus the residual helpers. Frozen probes
  are run as they are, from a Scratch mirror — porting a probe is out of
  scope.
- **wave-workflow** — golden = DIFFERENTIAL(render): the tracked
  `wave55-plan/build-workflow.js` and the script `render.mjs` generates from
  `fixtures/wave-workflow/wave55.lanes.json` are both evaluated under one
  stub (`agent` / `parallel` / `pipeline` / `phase` / `log`) inside the test,
  for three argument sets; plus a "no stale wave literal" test with a made-up
  lanes file. Byte-regenerating `build-workflow.js` is out of scope.
- **plan-prose** — every gen block of the tracked `wave55-plan/PLAN.md`
  re-renders byte-identically (inputs all tracked, CI). The M1–M17
  self-check record is stale at HEAD and is not a golden.
- **review-sheets** — the three wave-55 `*-index.txt` files IDENTICAL (local
  runs); PNGs by count and dimensions only.
- **readout** — `readout-lib` `steps(kind, cfg)` is a pure, unit-tested step
  list with `--print`. Every command it emits or runs is rendered from a
  `tools` table in the per-wave data; `fixtures/readout/wave55.*` holds the
  wave-55 per-wave paths (golden: byte-identical), and a second test renders
  a synthetic wave with the DEFAULT table and asserts each command names an
  existing file under `tools/titan/` outside `results/` and carries `--wave`
  or `--exp` wherever the tool reads a plan. `final` for wave 55 runs into a
  `mktemp` dir with a mirrored cwd and compares the text records only.
- **plan-build** — v1 is a mechanical split of `wave55-plan/plan-build.py`:
  the engine, plus the wave-55 lane data, arms, prose and census glue moved
  verbatim to `fixtures/plan/wave55/` as a Python data module executed in the
  engine namespace (budget 250 KB); run of record, base, shared root,
  interpreter and plan/gate dirs become `plan.json` scalars; reader commands
  come from a `tools` table as for readout. Golden: `watchlist.txt`
  IDENTICAL; `expectations.json` by PROJECTION(`generatedWith.script` and the
  `generatedWith.inputs` rows for the new data files dropped). Plus one
  synthetic 2-lane, 2-section plan that exercises each validator. The engine
  may emit an optional `readers` map (tool path → sha256) when the per-wave
  data asks for it; absent for wave 55.
- **lanekit** — `lanekit.mjs` (run / IR iterator, wire readers, cells
  through score-gate `loadRun`) and a small Python package; golden = three
  census scripts ported as copies under `fixtures/lanekit/ported/` (stored
  `.txt`) reproducing tracked records on `wave54-final`.
- **census** — `cell-census.mjs` (wave-54 and wave-55 `red-square-census.txt`
  IDENTICAL; a frame-ink predicate with unit tests) and `doc-audit.mjs`
  `cells` mode (PROJECTION: the `wave54-final` rows of
  `briefs-audit.cells.out.txt`).

## 4. Shared helpers (orchestrator-owned, exist now, mutation-proven)

`tools/titan/gate-common.mjs` — for tools:

```
TITAN_DIR, REPO_ROOT                       absolute paths
UsageError                                 class; exit code 2
runsRoots({ runsRoot, env, ownRoot })      the lookup order, as a list
resolveRun(idOrPath, opts)                 absolute run dir, or null
requireRun(idOrPath, opts)                 the dir, or throws UsageError naming every root
takeFlag(argv, name)                       value | undefined; throws when the value is missing or starts with --
hasFlag(argv, name)                        boolean (bare flags)
positionals(argv, valueFlags)              the non-flag arguments
runsRootFromArgs(argv), treeRootFromArgs(argv)
planPath({ exp, wave, repoRoot })          absolute plan path, or throws UsageError (no default plan)
planPathFromArgs(argv)                     reads --exp / --wave
runMain(main, argv, usage)                 UsageError -> "usage\n  REFUSED — msg" on stderr, returns 2
isMain(import.meta.url)                    the main guard (realpath on both sides)
PLATFORMS, CAPTURE_DIRS, isComposedCapture(fileName)
resolveTreeRoot({ treeRoot, env, ownRoot })
loadPlan(file)                             parsed plan, or throws UsageError
revertedDecisions(exp)                     exp.probeDecisions.reverted or []
sha256File(file)                           hex
requireSharp()                             the workspace sharp, concurrency(1)
pythonPath({ env })                        the interpreter to spawn
readCodePaths(file?)                       pathspecs from code-paths.txt
```

`tools/titan/gate-testkit.mjs` — for tests only:

```
localGateRuns(root)                        gate runs under one root
localRunVerdict(id, opts)                  { state: 'present'|'no-runs'|'pruned', … }
localRunOrSkip(t, id, { source })          dir | skip+null | throws when pruned
localTreeOrSkip(t)                         tree root with tools/wpt/refs | skip+null
pythonOrSkip(t, { modules })               interpreter | skip+null
gitCommitOrSkip(t, sha)                    true | skip+false
listGoldens()                              every fixtures/<tool>/goldens.json as { file, runs, commits }
```

`tools/titan/gate_common.py` — `runs_roots`, `resolve_run`, `require_run`,
`resolve_tree_root`, `plan_path`, `read_code_paths`, `UsageError`.

A guard in `gate-testkit.test.mjs` reads every `goldens.json` and fails when
a run it names has been pruned from a machine that still carries gate runs.

## 5. Lane note (durable — the next stage reads it, not your return value)

`tools/titan/results/shared-toolkit/<lane>/_note.md`, sections in this order:

- `FILES` — written, with sha256 of each owned file; the (empty) output of
  the ignored-files check.
- `CLI` — final usage of each tool.
- `GOLDENS` — one row per record: command, expected record, result
  (`IDENTICAL` / `PROJECTION(name)` / `DIFFERENTIAL(…)` / `NOT
  REPRODUCIBLE(why)`), whether the row runs on CI, and for local rows the
  run ids or shas used and the date it last ran green.
- `TESTS` — count; which kind each is; both `# tests` lines (with and
  without local inputs); for Python, the interpreter, PIL / numpy versions
  and how many Python tests RAN.
- `MUTATIONS` — one line per test: the mutation and that it failed.
- `DEVIATIONS FROM CONTRACT` — each with the reason.
- `ORCHESTRATOR REQUESTS` — exact text for shared files (README rows,
  `code-paths.txt` exclude lines for your reader files, fixture README rows).
- `FOLLOW-UPS` — behaviour you did not fix, and why.
- last line: `STATUS: COMPLETE` or `STATUS: PARTIAL — <what is missing>`.

Golden command output worth keeping goes beside the note as `.txt`.

A resumed lane first reads its own note, runs its own tests, and compares its
owned files with the digests in the note: a red test or a digest mismatch
with no matching note entry may be an unrestored mutation from a killed run —
find and repair it before anything else. Then keep what is right and finish
what is missing.

## Addendum (closing round) — a fourth test environment, "CI-python"

Environment 2 (`TITAN_PYTHON=/nonexistent`) SKIPS every Python-backed test, but
the online checker has python3 3.12 (without PIL / numpy), so those tests RUN
there. Environment 2b models that, and every test must be green in it too,
with the same `# tests` count:

```
python3.12 -m venv --without-pip "$SCRATCH/ci-py"        # once; a bare 3.12, no PIL, no numpy
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON="$SCRATCH/ci-py/bin/python3" node --test <files>
```

Lesson that led to it: a fixture generated from a LIVE file of the tree
(`fixtures/readout/probe97/expectations.json` embedded the content of
`tools/titan/code-paths.txt`) went red in environment 1 the moment that file
gained a line, and would have gone red on CI, while environment 2 stayed
green. A committed fixture must be generated from fixture inputs only.
