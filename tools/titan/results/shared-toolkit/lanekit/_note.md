STATUS: COMPLETE (closing step 2026-12-20: verify4.md S1 closed)
# Lane lanekit — note

Built 2026-12-18 in one run (no prior note); skeptic round the same day (findings S1-S7 of `skeptic.md`, all
fixed — section SKEPTIC ROUND); round 3 the same day (verify.md N1-N7, all fixed — section ROUND 3; digests,
counts and mutation list below are post-round-3; round 4 on 2026-12-20 — verify3.md S1, fixed — section ROUND 4,
which refreshed the `lanekit.test.mjs` digest). The lane kit: `tools/titan/lanekit.mjs` (run / IR iterator, wire
readers, the slot.parent tree, stem <-> scorer-key names, cells through score-gate `loadRun`, a thin `docs` /
`cells` CLI) and the stdlib-only Python package `tools/titan/lanekit/` (`runs`: run lookup through gate_common,
IR walk, names, the scorer idiom as a parity-pinned port; `wire`: declaration readers; `probe`: the geometry-probe
line protocol; `main`: the argument check + the one catch-all, which is `geomlib.cli.run`). Golden = the three
wave-55 census scripts re-written on the kit under `fixtures/lanekit/ported/` (stored `.txt`), reproducing the four
committed records on `wave54-final` byte for byte. Sources: `wave55-plan/cbb-android.census.mjs` (blob
430c8f9021754a90043f0c9af3d0ec393cdebcb3), `wave55-plan/positioned-parent-slot.census.mjs` (blob
6a68dd90667f5426b298a89f4a24fabbb2569f25), `wave55-plan/counter-suffix-rows.census.py` (blob
45d5f3ff2ff6b3b973df9e360ff84ef37b50a464); probe protocol from `counter-suffix-rows.geometry.py` (blob ef37fa11…)
and `positioned-parent-slot.geometry.py` (blob 5c9d9142…).

## FILES

Owned files (sha256, generated at the end of the run; under `tools/titan/`; `lanekit.test.mjs` refreshed in the CLOSING STEP):

```
fc33d4d33775035b83d332799d39ba47f8eabf9a1462b83f66391455712fb5fc  lanekit.mjs
faf3d072dc5b0a3b8bb6be2a6fab8d03286ffa716b8f6275098762e133a9f9a8  lanekit.test.mjs
b011fa0fa3fc4020779229c9156ff81e7f98a3c96cf6006b5ba855796abdcd93  lanekit/__init__.py
a830080d1e71f71ed6f25c41ff955853670010b36e769d9555f41c007da888c0  lanekit/main.py
c56a9f8230ae5bd43b4b160196af7b9f440c2b3d80841a4025fa6f1498c041d5  lanekit/probe.py
57bf8016d3b6e031a39f120a7f081bffec354f442d70d9d8f9a0b26ecd877d6a  lanekit/runs.py
357007d015f90fa3e38f1e0fb358b60787d9e35f8d9fd9df952d801eed1d8a6e  lanekit/wire.py
41e0e1122099c3e1d26eab1ef5429b5c77e500639473428faf547f0ad4ddbf76  lanekit/tests/__init__.py
951969bacfd306b1e946f18c51b2998e04bc5cfbbc9f543078a45da8351d7eda  lanekit/tests/list_cases.py
ba64215a7934852cdbc02b71f4d9f46637dfcb3a5e06aea954fb9986f2c8e34c  lanekit/tests/test_main.py
51e24bfdbad66306fd39b5a9698c01ea6e29ef1bbcd2213b7364163c6ad9ec66  lanekit/tests/test_probe.py
2b25cabb57d323016bee867864a87a5b318a3254b42ae0117544c380baf11824  lanekit/tests/test_runs.py
8844abb7b082659bc949ee05d57a3bc919d7fe18f017a5e2cb6d2b0d5eb40dd4  lanekit/tests/test_wire.py
f644891e96214a58cfa25d98b6a0b72be78224858aec9ee79b10bba4a5179bc5  fixtures/lanekit/README.md
778396a7689a4b0b6dc1b61d302262596f95f8bc5148d76522f4606ea5f5c6eb  fixtures/lanekit/goldens.json
534b89941d0b760f2a006f3315fb3144c3e771e9a44450fa6f083be10e0f5b28  fixtures/lanekit/ported/cbb-android.census.mjs.txt
c43970464fde872bcd9a48809bf7bbce838e93247ad146b0453045d2d952b3ba  fixtures/lanekit/ported/counter-suffix-rows.census.py.txt
f6ce37a5712e64ae362f42919c3da17e0f2ea0c45ba2e0706d79a3ed75446998  fixtures/lanekit/ported/positioned-parent-slot.census.mjs.txt
```
Fixtures: 56 KB. Beside this note (records, not code): `proofs.txt` (golden transcript, re-run in round 3)
+ `proofs.sh.txt` (the bash that wrote it), `tests.txt` (the `# tests` runs), `mutations.txt` (harness output, final
run) + `mutate.mjs.txt` (the harness: copy it to a temp dir as `.mjs`; it mutates a `mktemp -d` mirror, never W;
an optional id list runs only those mutations), `skeptic.md` (the reviewer's findings, not edited here).

Ignored-files check `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty output.
Forward-use grep `grep -nE 'wave[0-9]{2}' lanekit.mjs lanekit/*.py lanekit/tests/*.py | grep -vE ':[0-9]+:\s*(#|//)'`:
empty output (same for `fixtures/lanekit/ported/*`). `git status --short -- 'tools/titan/results/wave5*'`: clean (no
frozen file touched; the frozen censuses were only ever run as copies in a mirror). No `__pycache__` under
`tools/titan`. Test-file literal-run guard `grep -nE "runs/wave[0-9]+-|'runs', *'wave[0-9]" lanekit.test.mjs`: empty.

One slip, repaired at once: an early probe of node's `.txt` handling wrote `tools/titan/fixtures/zz-probe.txt` (not an
owned path) for a few seconds; it was deleted in the next command and never existed at any other time.

## CLI

```
node tools/titan/lanekit.mjs docs  <run> [--runs-root <dir>] [--json <file>]
node tools/titan/lanekit.mjs cells <run> [--runs-root <dir>] [--json <file>]
```
- `<run>`: id or path (gate-common `requireRun`: the path, `--runs-root`, this tree's `tools/titan/runs`,
  `$TITAN_RUNS_ROOT`); echoed as typed in the header line.
- `docs`: `lanekit docs over <run>: N per-test IR documents`, then `<sec> <stem> <key> components=<n>` per document.
- `cells`: `lanekit cells over <run>: N scored cells in M documents`, then `<stem> <platform> <P|f> <ssim>` (stems
  sorted, platforms web / ios / android) — the scorer's own cells (`loadRun`).
- `--json <file>`: checked BEFORE the run is read (directory exists and is writable; the target is not a directory,
  not a symbolic link — existing or dangling, since the write would follow it — and not a file with other hard
  links; an lstat error other than "no such file" is not swallowed; its directory is not inside ANY run: the run
  read, by device + inode up the physical parents, so a symlinked directory spelling, another letter case or a link
  to a directory BELOW the run is refused; any other run dir — a directory holding `sections/`, the run test of
  gate-common / score-gate — on that physical parent chain; or a runs root: `--runs-root`, this tree's
  `tools/titan/runs`, `$TITAN_RUNS_ROOT`), written after everything was read, echoed as typed (`json → <file>`).
  The check is exported as `checkJsonTarget(json, runDir, { runsRoot })`.
- A per-test IR document that is not JSON, not a JSON object, whose `components` is neither an array nor an object keyed by id,
  or that holds an entry that is not a component object, is refused: exit 2, one line naming the file.
- Refused (exit 2): an unknown flag, a flag given twice, an empty or missing flag value, `--exp` / `--wave` (lanekit
  reads no plan), a missing run, a wrong sub-command / positional count. Anything unplanned: exit 2 with one line
  (`runMain`). A closed stdout pipe (`| head`) ends quietly (`guardStdout`); any other stdout error: one line, exit 2.
- Library exports (JS): `propsOf first last has prop kw dp pxOf pctOf docComponents tree ancestors testOfStem
  keyOfStem stemOfKey cellText iterDocs loadCells isInsideDir checkJsonTarget guardStdout`, plus re-exports of `UsageError requireRun
  runMain isMain takeFlag positionals PLATFORMS REPO_ROOT TITAN_DIR` so a lane script imports one module.
- Python (`sys.path.insert(0, tools/titan)` then `from lanekit import runs, wire, probe`): `runs.run_dir sections
  iter_docs count_docs stem_of_key test_of_stem js_truthy is_scored cells(rdir, keep='first'|'last') cell_text`;
  `wire.props_of first_data last_data has kw parent_of ancestors inherited`;
  `probe.Probe(selfcheck_labels=('ref',)).emit / missing / exit_code`; `main.parse(argv, value_flags, n_positional,
  usage)` and `main.run(main, *args)`: the one catch-all — `geomlib.cli.run` for unplanned errors (one line, exit 2),
  plus ONE rule for a failing stdout: a pipe closed after the read-out, or no stdout at all (fd 1 closed:
  `sys.stdout` is None, as node gives /dev/null) → main's own code, quietly; a pipe closed mid read-out → one line,
  exit 2; any other stdout failure (EBADF, a full disk, a closed file object) → one line, exit 2; an error met
  while stdout was failing → one line naming main's error, exit 2. A broken stderr too: still exit 2, no traceback.
  `runs.iter_docs` names a document that is not JSON.

Ported censuses (lane logic verbatim; how a later wave writes a census on the kit):
```
TITAN_LANEKIT=<abs>/tools/titan/lanekit.mjs node <copy>/cbb-android.census.mjs <run> --exp <expectations.json> --unit <id> [--runs-root <dir>] [--tree-root <dir>]
TITAN_LANEKIT=<abs>/tools/titan/lanekit.mjs node <copy>/positioned-parent-slot.census.mjs <run> [--json out.json] [--runs-root <dir>]
<python> -B tools/titan/fixtures/lanekit/ported/counter-suffix-rows.census.py.txt <run> [--runs-root <dir>]
```
Each port loads the kit in ONE guarded step (a missing / wrong `TITAN_LANEKIT`, a module that loads but lacks a
function the port calls — `guardStdout` included — or for the Python port a kit without `geometry/geomlib` beside
it: one line, exit 2); the JS ports call the kit's `guardStdout()` (a reader that leaves early ends them quietly
with their code); the pps port checks `--json` with the kit's `checkJsonTarget`, passing its `--runs-root` (never
into any run); the csr port reads cells with `keep='last'` (the frozen `cells_of` assigned per key).
The two `.mjs.txt` ports must be copied to a `.mjs` name first: `fixtures/` sits under `tools/package.json`'s
`"type": "module"`, where node refuses a `.txt` entry point (ERR_UNKNOWN_FILE_EXTENSION, verified).

## GOLDENS

| # | command | expected record | result | CI | inputs / last green |
|---|---|---|---|---|---|
| 1 | `TITAN_LANEKIT=… node cbb.mjs wave54-final --exp tools/titan/results/wave54-plan/expectations.json --unit CBB-android` (cwd W) | `wave55-plan/cbb-android.census.out.txt` | IDENTICAL (cmp; 3561 B) | no (local run) | run `wave54-final`; 2026-12-18 (re-run after round 3, `proofs.txt`; also IDENTICAL with `--tree-root` = CAMP) |
| 2 | `TITAN_LANEKIT=… node pps.mjs wave54-final --json <tmp>/pps.json` | `wave55-plan/positioned-parent-slot.census.out.txt` | IDENTICAL (cmp; 40412 B) | no | `wave54-final`; 2026-12-18 |
| 3 | same run, the `--json` file | `wave55-plan/positioned-parent-slot.census.json` | IDENTICAL (cmp; 125498 B) | no | `wave54-final`; 2026-12-18 |
| 4 | `python3.12 -B ported/counter-suffix-rows.census.py.txt wave54-final` (also `/usr/bin/python3` 3.9.6) | `wave55-plan/counter-suffix-rows.census.txt` | IDENTICAL under both interpreters (cmp; 15703 B) | no | `wave54-final`; 2026-12-18 |
| 5 | frozen `cbb-android.census.mjs` (scratch mirror) vs port, synthetic run `synth-open` + synthetic fixtures tree + synthetic plan | — | DIFFERENTIAL(430c8f9021754a90043f0c9af3d0ec393cdebcb3, synthetic run built by lanekit.test.mjs) — stdout byte-equal | yes | every run of the suite |
| 6 | frozen `positioned-parent-slot.census.mjs` (mirror) vs port, same synthetic run | — | DIFFERENTIAL(6a68dd90667f5426b298a89f4a24fabbb2569f25, synthetic run) — stdout and `--json` byte-equal | yes | every run |
| 7 | frozen `counter-suffix-rows.census.py` (mirror) vs port, same synthetic run (now with a doubled `FontVariantNumeric`, so first-vs-last declaration is pinned) | — | DIFFERENTIAL(45d5f3ff2ff6b3b973df9e360ff84ef37b50a464, synthetic run) — stdout byte-equal | yes (CI has python3, stdlib only) | every run |
| 8 | frozen csr census (mirror) vs port, synthetic run `dup-open` with `css/s/dup.html` and `css/s/dup.htm` in one manifest | — | DIFFERENTIAL(45d5f3ff…, synthetic dup-stem run) — stdout byte-equal (`cells: web P 0.9`, the last key) | yes | every run (skeptic round) |
| 9 | frozen csr census (mirror) vs port on each local run (`proofs.sh.txt`, not a suite test) | — | DIFFERENTIAL(45d5f3ff…, `wave54-final`, `wave55-open`, `wave55-final`) — stdout byte-equal, 3 of 3 | no | 2026-12-18 (skeptic round) |

Rows 1-4 are the tests `local golden: …` (three-state `localRunOrSkip`, run id from `fixtures/lanekit/goldens.json`,
which also records each argv). The run of record (`wave55-final`) is not used: the records were made on
`wave54-final`, and they say so in their first line. Rows 5-7 assert the frozen file's git blob id first (so the
oracle is the cited copy) and that the synthetic run reaches every section / class the census prints (non-vacuous).
Not attempted (out of scope per scope note): replay / fakes / teeth / selfcheck layers, geometry probe ports,
replay-score goldens. `lanekit.mjs cells wave54-final` = 4096 scored cells, equal to the sum of
`loadRun(...).sections[*].cells.size` (checked by hand, `proofs.txt`). Skeptic round, also in `proofs.txt`: `docs` over
each of the three local runs reads all 1435 documents (no real document is refused by the new shape check), and each
JS port piped into `| true` on `wave54-final` exits 0 with an empty stderr. Round 3: the csr port's `| true` row now
records the RULE (rc 0 + empty stderr, or rc 2 + one line — which of the two depends on the host's pipe and buffer
size, so the old "rc=0" line was host-dependent), plus `>&-` (rc 0, quiet) and `1</dev/null` (rc 2, one line) for all
three ports, and `--json` into another run refused with that run's manifest unchanged (`lanekit docs`, pps port).

## TESTS

`tools/titan/lanekit.test.mjs`: 62 static top-level tests (33 of them generated from the literal `PY_CASES` array).
- unit, JS library (6): wire readers (+ untyped `{value}` is not a percentage); kw / dp (+ REM); tree + ancestors (+
  duplicated id: last wins; wrong-shaped documents throw); names (+ only the last dot starts the extension); iterDocs
  + loadCells; first key of a stem wins.
- unit, CLI (7): symlink launch with no args (exit 2 + usage); docs / cells output, run as path, `--json` echoed as
  typed; 25 refusals incl. symlinked-dir / letter-case / hard-link / symlinked-FILE / dangling-link / link-to-a-
  dir-below-the-run / unwritable-dir and an lstat EACCES (both skipped as root) / `docs --json` inside the run /
  inside ANOTHER run (its manifest, a new file, the run given as a path) / inside the runs root, with both runs'
  manifests byte-checked and nothing created; EPIPE; a wrong-shaped or non-JSON document (exit 2, one line naming
  the file); guardStdout on a non-EPIPE error (exit 2, one line) and on EPIPE with exit code 1 / 2 (ends with THAT
  code); the temp root removed on exit (a `--test-only` child imports the file under its own TMPDIR).
- python (stdlib) (33 + 1 + 2): every unittest case of `lanekit/tests/` as its own test, the list-vs-discovery check,
  `lanekit.main.run` under a real closed pipe (exit 2, one line), and real failing stdouts: `>&-` (rc 0, quiet),
  fd 1 read-only (EBADF: rc 2, one line), `/dev/full` where the host has it (Linux: rc 2, one line), on the csr port
  and a long read-out; plus a healthy pipe keeps what main printed above the one line of an unplanned error.
- parity (1): Python `cells()` vs `lanekit.mjs cells --json` (score-gate `loadRun`) on the synthetic run + edge cells
  (boolean / int ssim, non-dict diff, `scoreExcluded` `[]` / `{}` / `0` / `''`, a `.tentative.html` key).
- DIFFERENTIAL (4): rows 5-8. ports (3): JS-port refusals (incl. a wrong `TITAN_LANEKIT`, a module that is not the
  kit — `gate-common.mjs`, `score-gate.mjs` — `--json` into the run, into another run, into the runs root);
  Python-port refusals (incl. no `geomlib` beside the kit; exactly one stderr line); all three ports with a closed
  stdout (exit 0, empty stderr).
- forward use (2): no wave literal on a code line of the kit or the ports; a synthetic plan
  `…/wave97-plan/expectations.json` passed by `--exp` drives the ported cbb census end to end (`A vs wave-97
  probeDecisions SYN-unit …: IDENTICAL`), and a non-per-wave plan path is labelled as typed.
- local golden (3): rows 1-4 (runs root and, for cbb, `--tree-root` = this repository passed explicitly; the cbb row
  skips with the reason where this repository has no top-level `fixtures/`, i.e. in the camp-sim mirror).

`# tests` lines (`tests.txt`, round 3, 2026-12-18 16:35Z):
- 1 local inputs (`TITAN_RUNS_ROOT`, `TITAN_TREE_ROOT` = CAMP): `# tests 62` / pass 62 / fail 0 / skipped 0
- 1b same with `TITAN_PYTHON=/usr/bin/python3` (3.9.6): `# tests 62` / pass 62 / fail 0 / skipped 0
- 2 `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: `# tests 62` / pass 18 / fail 0 / skipped 44
- 2b CI-like with python3 present (no runs): `# tests 62` / pass 59 / skipped 3 (the local goldens only)
- 3 campaign-like (`camp-sim.sh CAMP "$(mktemp -u)" tools/titan/lanekit.test.mjs`): `# tests 62` / pass 61 / fail 0 /
  skipped 1 (the cbb local golden: the mirror copies `tools/` only, no top-level `fixtures/` — ORCHESTRATOR REQUEST 7)

Python: interpreter `/opt/homebrew/bin/python3.12` (3.12.12; PIL 12.2.0 / numpy 2.4.4 present but NOT imported — the
package is stdlib only, `modules: []`); 40 Python-driven tests RAN (33 cases, discovery, the closed-pipe run, the
failing-stdout run, parity, the two csr differentials, the Python-port refusals; the ports closed-stdout test drives
the csr port too) plus the csr local golden. Also green with `TITAN_PYTHON=/usr/bin/python3` (3.9.6): 62/62.

## MUTATIONS

Harness `mutate.mjs.txt`, output `mutations.txt` (round 3, 2026-12-18 16:24Z-16:35Z): a `mktemp -d` mirror of
the files the suite reads; baseline 62/62 green with 0 skipped (local inputs set); each mutation applied to the
mirror copy, suite run, file restored and its sha256 re-checked (no RESTORE-MISMATCH). 97 mutations, 97 KILLED in
their final form: the first pass ran 95 — 92 KILLED, M15 SURVIVED (the new outer except made geomlib's catch-all
look redundant; the difference is that geomlib FLUSHES what main printed before its line — a real-process assertion
was added and kills it), S07 / N07 NOT APPLIED (the code they target moved; re-anchored) — then M15, S07, N07
re-run: KILLED; R19 / R20 added to kill the three tests the first pass left UNPROVEN: KILLED. Union of the per-test
killer tables: `# 62 tests, 0 unproven`. M15's killer assertion was added between the first pass and the re-run;
every other byte the first pass mutated is the final one.

- M01-M41: the build-round set (see `mutations.txt` for each line); M14 / M15 / M26 / M12 / M29 re-anchored to the new
  code (run() 1→0 now on main.py's `return rc`; "no catch-all" = `return body()`; keep-last = `if True:`).
- S01-S53 (the skeptic's 12 survivors, verbatim anchors), now all KILLED: S03 → names + parity; S30 → test_stem_of_key
  + parity; S02 → wire; S01 → kw/dp; S07, S06, S16 → the CLI refusal test; S08 → the guardStdout test; S10 → tree;
  S33 → test_cells; S38 → test_empty_why_is_ok; S53 → csr differential.
- N01-N23 (every branch added this round): N01 symlink accepted, N02 lstat→stat → CLI refusals; N04 string
  components, N05 non-object document, N06 entries unchecked, N08 isObj accepts arrays → tree (+ shape CLI test);
  N07 file not named → shape CLI test; N09 pps `--json` unchecked, N12 / N13 kit load error rethrown → JS-port
  refusals; N10 / N11 port without guardStdout → ports closed-stdout test; N14 csr load step without catch-all →
  Python-port refusals; N15 csr `keep='first'` → dup-stem differential; N16 mid-read-out exit 0 → test_closed_mid +
  real-pipe test; N17 outer BrokenPipe uncaught → test_closed_then_unplanned; N18 `_flush_quietly` not absorbing →
  test_closed_after / test_planned_exit / ports closed-stdout; N19 `_discard_stdout` no-op → real-pipe test + ports
  closed-stdout; N20 planned exit not flushed → test_planned_exit; N21 NaN truthy, N22 Python list truthiness →
  test_is_scored (+ parity); N23 `keep` unvalidated → test_cells_keep_last. M11, M14, N09, N16, N17, N18, N20 are
  re-anchored to the round-3 code (same intent).
- X03, X06 (the reviewer's two survivors) and R01-R20 (every branch added or changed in round 3): X03 guardStdout
  EPIPE → exit(0) → guardStdout test (exit code 1 / 2 cases); X06 lstat error swallowed → CLI refusals (EACCES);
  R01 `_flush` absorbs no other stdout error, R03 a lost read-out keeps main's code, R04 a planned exit with a lost
  read-out re-raises, R18 absorbed error does not discard fd 1 → StdoutFails cases + the real failing-stdout test;
  R02 stdout None not special-cased → test_no_stdout_keeps_the_code_quietly + real test; R05 outer line names the
  flush's echo → test_no_stdout_then_unplanned_error_names_that_error; R06 `_say` unguarded →
  test_stderr_gone_too_is_still_exit_2; R19 unplanned error swallowed as 0, R20 outer path exit 1 → test_main cases;
  R07 / R08 non-JSON document not named (JS / Python) → CLI shape test / test_iter_docs_names_a_document_that_is_not_json;
  R09 another run accepted, R10 runs root accepted, R11 no walk up, R12 `--runs-root` not passed → CLI refusals;
  R13 pps `--runs-root` not passed, R14 / R15 non-kit module accepted (cbb / pps), R16 kit check omits guardStdout →
  JS-port refusals; R17 test temp root not removed → the temp-root test.
- Also proven in environment 3 (not in the harness, which runs environment 1): removing the cbb golden's
  "no fixtures/" skip turns the camp-sim run red (`not ok 60`, 61 pass / 1 fail) — run on a `mktemp -d` copy of the
  tree with camp-sim.sh copied beside it.

## DEVIATIONS FROM CONTRACT

- **Library and CLI in one file.** §2 asks for a pure library split from a thin CLI. The lane owns ONE JS file
  (`lanekit.mjs`), and its purpose is reading runs, so `iterDocs` / `loadCells` / `isInsideDir` touch fs (every path is
  an argument; nothing reads `process` outside `main` / `guardStdout`). The pure readers (wire, tree, names) are a
  separate block with no fs. A `lanekit-lib.mjs` split needs a new owned path (ORCHESTRATOR REQUESTS).
- **Test file length.** `lanekit.test.mjs` is 826 lines (target ≤300); most of it is the synthetic run that reaches
  every section of three censuses. Splitting it would mean a second top-level test file, which is not an owned path.
- **Forward use without a plan reader.** lanekit.mjs reads no plan, so per §2 it refuses `--exp` / `--wave` (tested).
  The §0.5 end-to-end test drives the ported cbb census (the one consumer that reads a plan) with a synthetic
  `wave97-plan/expectations.json` passed by `--exp`.
- **Ported censuses are fixtures that hold code.** §3 puts the ports under `fixtures/lanekit/ported/` as `.txt`; the
  JS ones are run from a temp `.mjs` copy with `TITAN_LANEKIT` naming the kit (node refuses a `.txt` entry under
  `"type": "module"`). The Python one runs in place.
- **Python catch-all reused, not re-implemented.** `lanekit.main.run` runs main through `geomlib.cli.run` (geometry
  lane) for unplanned errors, and adds only the closed-stdout handling geomlib lacks (ORCHESTRATOR REQUEST 6). It
  reports a refusal as `REFUSED — could not finish: UsageError: <reason> (<usage>)` — one line, exit 2, but the
  "could not finish" wording is geomlib's, not a dedicated refusal line.
- **A closed stdout differs by language, on purpose.** JS (`guardStdout`): the EPIPE arrives after main returned, so
  the tool ends quietly with its real code. Python: a BrokenPipeError raised while main is still printing means the
  verdict was never reached — one line, exit 2; only a pipe that closes after main returned ends quietly with main's
  code. Both obey the exit-code rule (never exit 1, never a stack).

## ORCHESTRATOR REQUESTS

1. `tools/titan/code-paths.txt` — the kit reads finished runs and is not built into a device run; add:
   ```
   :(exclude)tools/titan/lanekit.mjs
   :(exclude)tools/titan/lanekit
   ```
2. `tools/titan/README.md`, toolkit table — row:
   `| lanekit | node tools/titan/lanekit.mjs docs\|cells <run> [--runs-root d] [--json f]; Python: tools/titan/lanekit/ (runs, wire, probe, main) | the readers a lane census / probe is written on: run + IR walk, wire readers, cells via score-gate loadRun; ported wave-55 censuses in fixtures/lanekit/ported/ |`
3. `tools/titan/fixtures/README.md` — row:
   `| lanekit/ | goldens.json (run wave54-final), ported/*.txt: the three wave-55 censuses re-written on the kit (code stored as .txt) | lanekit.test.mjs |`
4. Doc test count: this file adds 62 tests (41 at build, 52 after the skeptic round) to the tooling `# tests` count (README.md / CLAUDE.md / docs/STATUS.md row).
5. Optional: an owned `tools/titan/lanekit-lib.mjs` path if the reviewers want the pure readers split from the CLI.
6. Geometry lane, `tools/titan/geometry/geomlib/cli.py` `run()` (line 30): the `sys.stdout.flush()` inside the
   `except Exception` handler re-raises a BrokenPipeError when the reader has closed stdout, so a geometry CLI piped
   into `| head` ends in two tracebacks and exit 120. Repro (W, any python3):
   `printf 'import sys\nsys.path.insert(0, sys.argv[1])\nfrom geomlib.cli import run\ndef main():\n    for i in range(20000): print("line %%d of a long read-out" %% i)\n    return 0\nsys.exit(run(main))\n' > $T/g.py; ( set -o pipefail; python3 -B $T/g.py tools/titan/geometry 2>$T/e | head -1 >/dev/null ); echo "rc=$? stderr=$(wc -l < $T/e)"`
   → `rc=120 stderr=17` (3.9.6; the skeptic measured 20 lines under 3.12). lanekit no longer depends on it
   (`lanekit.main.run` handles the closed pipe before geomlib sees it, plus a guard around geomlib's own flush), but
   `gate.py` / `residual_cli.py` still do. Suggested fix there: the same pattern as `lanekit/main.py` (`_discard_stdout`
   via `os.dup2` onto `/dev/null`, guarded flush).

7. `tools/titan/results/shared-toolkit/camp-sim.sh` (orchestrator's): the mirror holds `tools/` only, so the cbb
   local golden (which walks the tree's top-level `fixtures/`, 2.4 MB) skips there with the reason. Suggested line
   after the `tools/visual` rsync: `rsync -a "$HERE/fixtures/" "$DEST/fixtures/"`. With it the row runs in
   environment 3 too (verified by hand: the port is IDENTICAL with `--tree-root` = W and = CAMP).

## FOLLOW-UPS

- Out of scope (scope note): the replay / fakes / teeth / selfcheck layers, porting geometry probes onto
  `lanekit.probe` + geomlib, replay-score goldens (one value already drifted), a `geometry_common.py` shim.
- Unified behaviour that differs from a frozen copy only on inputs the corpus does not contain (byte identity on
  wave54-final and on the synthetic run holds): cells are looked up by stem, so a cell keyed `.htm` / `.xht` is found
  where the frozen cbb census (exact `css/<sec>/<test>.html` key) printed `—` (the csr port, by contrast, now matches
  its frozen copy on a duplicated stem: `keep='last'`, DIFFERENTIAL row 8); the frozen csr `cells_of` cut ANY last-dot
  suffix (`x.v2` → `x`) where the kit keeps a suffix that holds a digit (0 such keys in the three local runs — counted
  2026-12-18 — and the frozen/port csr outputs are byte-equal on all three, row 9); the Python IR walk includes dot-files
  (`os.listdir`, as the JS censuses do) where the frozen csr census used `glob` (skips them); `tree()` keeps every
  component of a duplicated id as a node of the walk (the frozen cbb `tree()` deduplicated by id); `ancestors()` stops
  on a slot.parent cycle where the frozen walks would hang.
- Python `cells()` keeps ssim as parsed and `cell_text` prints Python's `str()` (e.g. `1e-05`, `1.0`) while the JS side
  prints JS number text (`0.00001`, `1`): the parity test compares VALUES, so a census that must print identically in
  both languages should take its text from one side. No such value occurs in wave54-final.
- The ported cbb census keeps the record's fixed label words ("U1", "U2", the CBB channel prose) verbatim; only the
  plan label and unit are parameters.
- `lanekit.probe.Probe` is unit-tested but has no ported consumer yet (geometry probes are out of scope for v1).
- Round 3, documented differences from the frozen copies (no differential test depends on the old behaviour: rows 5-9
  feed valid documents, a healthy stdout and `--json` outside every run, and stay byte-equal):
  - pps port `--json <another run>/sections/s/manifest.json` (or any path under a run dir / a runs root): refused,
    exit 2, the manifest unchanged; the frozen pps census overwrote it.
  - csr port with fd 1 read-only (`1</dev/null`) or a full disk: one line, exit 2; the frozen csr census ended in a
    traceback (exit 1 / 120). With fd 1 closed (`>&-`): exit 0, quiet, as the frozen copy.
  - a per-test IR file that is not JSON: one line naming the file (all three ports); the frozen copies ended in a
    stack (JS) / traceback (Python).
  - a `TITAN_LANEKIT` naming a module that is not the kit: one line, exit 2 (no frozen equivalent).
- `checkJsonTarget` counts any directory holding `sections/` as a run (the scorer's own test), so a `--json` below an
  unrelated folder that happens to hold a `sections/` subfolder is refused too (conservative; exit 2, the line names
  the directory).
- The cbb local golden skips (with the reason) in the camp-sim mirror, which has no top-level `fixtures/`
  (ORCHESTRATOR REQUEST 7).

## SKEPTIC ROUND

Findings of `skeptic.md` (2026-12-18). Each was reproduced first with the reviewer's script (all seven reproduced as
reported); after the fixes the same script prints the outcomes quoted below. Mutation proof: N01-N23 and S01-S53 in
MUTATIONS, all KILLED.

- S1 fixed — `checkJsonTarget` lstat's the target and refuses a symbolic link (existing or dangling) before any read;
  repro now `rc=2 … is a symbolic link`, manifest unchanged, no `new.json` in the run. Tests: CLI refusal cases
  file-link / dangling / sub-link (a link to a dir BELOW the run, which kills the S07 realpath mutant), with the run
  manifest byte-compared and the run's directory listing checked.
- S2 fixed — `lanekit.main.run` now owns stdout (closed mid read-out: one line, exit 2; after main returned: main's code,
  quiet; geomlib's own re-raising flush guarded); both JS ports call `lk.guardStdout()`. Repro now: Python `rc=2
  stderr lines=1`, pps port `rc=0 stderr lines=0`; on `wave54-final | true` all three ports `rc=0`, 0 stderr lines
  (`proofs.txt`). Root cause in geomlib/cli.py:30 filed as ORCHESTRATOR REQUEST 6 (not our file).
- S3 fixed — each port loads the kit in one guarded step: wrong `TITAN_LANEKIT` → `rc=2 stderr lines=1` (`could not
  load the lane kit`); Python port with no `geomlib` → `rc=2 stderr lines=1`. Tests in both port-refusal tests.
- S4 fixed — (a) `runs.cells(rdir, keep='last')` for the csr port (frozen `cells_of` assigned per key): frozen and port
  both print `cells: web P 0.9`; DIFFERENTIAL test row 8 + `test_cells_keep_last`. (b) `runs.is_scored` uses JS
  truthiness for `scoreExcluded` (`js_truthy`): repro prints `{}` (= loadRun's 0 cells); parity edge cells `[]` /
  `{}` / `0` / `''` + `test_is_scored`. The note's FOLLOW-UPS now also lists the frozen-csr digit-suffix difference.
- S5 fixed — every one of the 12 mutants is now killed (MUTATIONS: S03 S30 S02 S01 S07 S06 S16 S08 S10 S33 S38 S53).
  The wire.py docstring and the csr port header no longer claim the record depends on the FIRST declaration: the
  synthetic run's doubled `FontVariantNumeric` pins it in the differential instead.
- S6 fixed — `checkJsonTarget` is exported and the pps port calls it: repro now `rc=2 … is inside the run dir`, manifest
  unchanged. Tests: pps `--json` at the run's manifest and at a new file inside the run (nothing written).
- S7 fixed — `docComponents` refuses a non-object document, non-array/non-object `components` and non-object entries;
  `iterDocs` names the file. Repro now `rc=2`, one line (`s/per-test-ir/wpt__s__a.json: "components" must be an
  array …`). Tests: tree (10 shapes) + CLI shape test (3 shapes). `docs` still reads all 1435 documents of each local
  run (`proofs.txt`).

Re-run after the fixes: `# tests 52` in all four environments (`tests.txt`); goldens rows 1-4 IDENTICAL (`proofs.txt`
15:08Z); ignored-files check empty; forward-use grep empty; test-file literal-run guard empty; `git status --short --
'tools/titan/results/wave5*'` clean; no `__pycache__` under `tools/titan/lanekit`.

## ROUND 3

Items of `verify.md` (2026-12-18). Each reproduced first exactly as written (N1: `>&-` rc=1 with a 19 / 24-line
traceback, `1</dev/null` rc=120; N2: `TypeError: lk.guardStdout is not a function`, rc=1; N3: the other run's manifest
overwritten, rc=0; N5: 288 `lanekit-test-*` dirs in $TMPDIR; X03 / X06 survived; N7: `SyntaxError` without the file).

- N1 (MAJOR) fixed — `lanekit.main.run` owns stdout with ONE rule (CLI section): a closed pipe after the read-out or no
  stdout at all → main's code, quiet (node, too, writes a closed fd 1 to /dev/null); a pipe closed mid read-out, any
  other stdout failure, or an error met while stdout was failing → one line, exit 2 (the line names main's error, not
  the flush's echo); a broken stderr is still exit 2. The reviewer's repro now: `>&-` rc=0, 0 lines; `1</dev/null`
  rc=2, 1 line (both interpreters; also on wave54-final). JS: `guardStdout` ends with the tool's own code on EPIPE
  (X03 now KILLED by the exit-code 1 / 2 cases). Tests: 7 new StdoutFails cases, the real failing-stdout test (`>&-`,
  EBADF, `/dev/full` where present, healthy-pipe partial output), the guardStdout cases. Mutants R01-R06, R18-R20,
  M15, X03: KILLED.
- N3 (item 2) fixed — `checkJsonTarget(json, runDir, { runsRoot })` refuses a target inside ANY run dir on the physical
  parent chain or inside a runs root; `lanekit.mjs` and the pps port pass their `--runs-root`. Repro now: rc=2 `is
  inside a run dir (…/other-open)`, manifest unchanged (`proofs.txt`). Tests: CLI refusals (4 new targets) + JS-port
  refusals (2 new), both runs' bytes and listings checked. Mutants R09-R13: KILLED. X06 (lstat rethrow) pinned by an
  EACCES case: KILLED.
- N2 (item 3) fixed — each JS port checks, inside its one guarded load step, that the module exports every function
  it calls (guardStdout included; cbb also REPO_ROOT). Repro now: rc=2, one line `… is not the lane kit (it lacks …)`
  for `gate-common.mjs` and `score-gate.mjs`. Tests: three JS-port refusal rows. Mutants R14-R16: KILLED.
- N5 (item 4) fixed — `lanekit.test.mjs` removes its temp root on exit (`process.once('exit')`, best effort; chmod'd
  test dirs restored in a `finally`). Test: a `--test-only` child imports the file under its own TMPDIR, prints the
  root, and the test asserts it is gone and the TMPDIR empty. Mutant R17: KILLED. The 288 stale `lanekit-test-*` /
  `lanekit-mut-*` dirs earlier runs left in $TMPDIR were removed (only those older than 3 minutes, none in use).
- N6 (item 5) fixed — `proofs.sh.txt` records the csr `| true` outcome as the RULE (`RULE-HOLDS … rc 0 + empty
  stderr, or rc 2 + one line`), with and without `PYTHONUNBUFFERED=1`; the host-dependent "rc=0" line is gone. The
  JS `| true` rows stay rc=0 (deterministic: EPIPE arrives after main returned).
- N4 fixed — X03 and X06 KILLED (above).
- N7 fixed — a per-test IR file that is not JSON is refused with its name: `lanekit.mjs iterDocs` (one try around
  parse + shape) and `lanekit.runs.iter_docs` (Python: `ValueError('<sec>/per-test-ir/<file>: …')`). Tests: the CLI
  shape test (`{`) + `test_iter_docs_names_a_document_that_is_not_json`. Mutants R07 / R08 (and re-anchored N07): KILLED.
- Environment 3 — the cbb local golden was red in camp-sim (`no fixtures/ under <mirror>`: the mirror has no
  top-level `fixtures/`). The golden now passes `--runs-root` and `--tree-root` explicitly and skips with the reason
  where this repository has no `fixtures/`; the env-3 mutant (skip removed) is red. ORCHESTRATOR REQUEST 7.

Tests (`tests.txt`): local `# tests 62` pass 62 / skipped 0 (also with /usr/bin/python3 3.9.6); CI-like `# tests 62`
pass 18 / skipped 44 (python3 present: pass 59 / skipped 3); campaign-like `# tests 62` pass 61 / skipped 1 (stated
reason). Goldens (`proofs.txt`, round 3): rows 1-4 IDENTICAL (cbb 3561 B, pps 40412 B + 125498 B, csr 15703 B under
both interpreters), row 9 3 of 3 IDENTICAL. Ignored-files check: empty. Forward-use grep and the test-file literal-run
guard: empty. `git status --short -- 'tools/titan/results/wave5*'`: clean; no `wave56-*` in W; no `__pycache__` under
`tools/titan`; no symlink at the top of W or under the lane paths. Digests: FILES (all post-round-3). Mutations: 97,
0 survivors, 62 tests / 0 unproven (`mutations.txt`).

## ROUND 4

Item of `verify3.md` (2026-12-18), the last fix round, 2026-12-20. Only `lanekit.test.mjs` changed (no tool, port or
fixture byte): the refusal code was already right, the tests now notice a regression in every line of it.

- S1 (SERIOUS: surviving mutants of the `--json` "never into ANY run / runs root" refusal) fixed — reproduced first:
  the harness (`mutate.mjs.txt`, ids T01-T18 = every line of lanekit.mjs 200-247 plus the pps port's call) on the
  round-3 suite left T01 (= verify3 V12, `insideAnyRun` without realpath), T02 (= V13, `$TITAN_RUNS_ROOT` ignored),
  T03 (= V14, a runs root matched only as the target's own directory) and my own T16 (the env default emptied),
  T17 (the run message names the target dir, not the run found), T18 (pps port checks only with `--runs-root`)
  SURVIVING, 62 of 62 green. New rows in the CLI refusal test, each with the run read given as a PATH, no
  `--runs-root`, `$TITAN_RUNS_ROOT` unset: an output below a directory link into a run that sits under no known
  runs root; an existing directory below that link; another letter case of the link (case-insensitive volume:
  refused, the message naming the real run; case-sensitive: `no such directory` — each volume its own exact
  expectation); a target in, and in a subfolder of, a root named only by `$TITAN_RUNS_ROOT`; and with `--runs-root`
  a target in a runs-root subfolder that is not a run (`<root>/_notes/x.json`). A control row per env shows a
  target outside every run is still written (rc 0). Listings + manifest bytes of the unrooted run, the env root and
  the runs-root subfolder are checked afterwards. Two matching rows in the JS-port refusal test (dir link, env root).
  After: T01-T07, T09-T18 KILLED, and every earlier mutant of the refusal re-run (M11 M12 S06 S07 S16 N01 N09 X06
  R09-R13) still KILLED (`mutations.txt`, ROUND 4 block). T08 (inode compared without the device) SURVIVES as an
  equivalent mutant on one volume: killing it needs two mounts sharing an inode number, which no portable test can
  build; documented here, not hidden.
- Class check: the only other caller of `checkJsonTarget` is the pps port (now pinned for the unrooted cases, T18);
  the cbb and csr ports write no file. No other lane's test imports lanekit (`grep -l lanekit tools/titan/*.test.mjs`
  lists only this file), so no caller to re-run.
- No new documented difference (no tool behaviour changed). `# tests` stays 62 (rows added to existing tests).

Tests (`tests.txt`, round 4): local `# tests 62` pass 62 / skipped 0 (also with /usr/bin/python3 3.9.6); CI-like
`# tests 62` pass 18 / skipped 44 (python3 present: pass 59 / skipped 3); campaign-like `# tests 62` pass 61 /
skipped 1 (stated reason: the camp-sim mirror has no top-level fixtures/). Goldens: `proofs.sh.txt` re-run, output
equal to round 3's `proofs.txt` except the date header (rows 1-4 IDENTICAL, row 9 3 of 3); `proofs.txt` refreshed.
Ignored-files check, forward-use grep, test-file literal-run guard: empty. `git status --short | grep -v '^?? tools/titan'`:
empty; `results/wave5*` clean; no `lanekit-*` left in $TMPDIR; no `__pycache__`; no symlink at the top of W.
Digest refreshed: `lanekit.test.mjs` 3b4977c3… (FILES); the 17 other owned files unchanged. Mutations: 97 + 18
(T01-T18), all KILLED except the equivalent T08.

FOLLOW-UPS from verify3.md left as they were (minor; none is a few-line fix that cannot change a recorded byte
with a test of its own, except m7, the note's own line count, corrected above): m1 a `--json` beside runs in a
directory nobody named a runs root is written; m2 Python with stderr closed prints the REFUSED line on stdout;
m3 a killed test process leaves its temp root; m4 the temp-root test proves only an empty root is removed; m5 `_lost`
first-line cut unpinned; m6 `REPO_ROOT` (cbb) / `checkJsonTarget` (pps) kit-check members unpinned; m8 non-array
`properties` handled differently by the two languages.

## CLOSING STEP

Item: `verify4.md` S1 (2026-12-20) — the `--json` refusal for an output inside THIS TREE'S OWN `tools/titan/runs` (the
default layout: a run given by id from the tree that holds it) was pinned by no test; mutants U11 (`ownRoot:
'/nonexistent-own'` in `checkJsonTarget`'s `runsRoots` call) and U19 (roots spelled `[runsRoot,
env.TITAN_RUNS_ROOT].filter(Boolean)`) kept the suite green while the mutated CLI wrote into the runs root.

What changed: only `lanekit.test.mjs` (no tool, port or fixture byte; `lanekit.mjs` still fc33d4d3…). The shipped code
was already right (verify4 confirmed it refuses), so this is a test-only fix. New rows at the end of the existing CLI
refusal test (`# tests` stays 62, so no doc count changes): the test builds a MIRROR tree under its temp root —
copies of `lanekit.mjs`, `gate-common.mjs`, `score-gate.mjs` in `<tmp>/own-tree-N/tools/titan/`, a synthetic run at
`<tmp>/own-tree-N/tools/titan/runs/own-run`, a `runs/_notes/` subfolder and a directory link to it — and runs THAT
copy of the kit (its own runs root is fixed by where its `gate-common.mjs` sits) with `$TITAN_RUNS_ROOT` unset and no
`--runs-root`. Four targets, each refused with exit 2, usage + one line naming the mirror's own runs root (its real
path: node loads the kit by its real path), stdout empty: `runs/x.json` with the run by id; the same with the run as
a path; `runs/_notes/x.json` (a parent is the root); `<side>/notes-link/x.json` (a dir link into it). A control row
shows the mirror kit writes a target outside every run (rc 0), and the listings of `runs/` and `runs/_notes/` are
checked afterwards (nothing created). No test creates `W/tools/titan/runs` (checked: absent after all runs).

Mutants (mirror copy under `mktemp -d` of the files verify4's repro lists; env 2-like: TITAN_* unset,
`TITAN_PYTHON=/nonexistent`; sed applied to the mirror's `lanekit.mjs` line 245, applied = digest changed):
- BASE (unmutated mirror): `# tests 62` pass 18 / fail 0 / skipped 44.
- U11 `insideWhich(dir, runsRoots({ runsRoot, env, ownRoot: "/nonexistent-own" }))`: KILLED — `not ok 9` (the CLI
  refusal test), 17 pass / 1 fail; failure `own-run → <mirror>/tools/titan/runs/x.json` (status 0: it wrote).
- U19 `insideWhich(dir, [runsRoot, env.TITAN_RUNS_ROOT].filter(Boolean))`: KILLED — same test, 17 pass / 1 fail,
  same first failing row.
- The real code passes in all four environments (below). The mirror was removed afterwards.

Goldens: rows 1-4 are the `local golden` tests, green in environment 1 (byte-for-byte IDENTICAL to the wave-55
records on `wave54-final`); no tool byte changed, so rows 5-9 are unaffected (5-8 green as suite tests).

Tests (2026-12-20, this step):
- 1 local inputs (`TITAN_RUNS_ROOT`/`TITAN_TREE_ROOT` = CAMP): `# tests 62` / pass 62 / fail 0 / skipped 0
- 2 CI-like (`TITAN_PYTHON=/nonexistent`): `# tests 62` / pass 18 / fail 0 / skipped 44 (41 python interpreter not
  runnable, 3 no gate runs)
- 2b CI-python (bare 3.12 venv, no PIL / numpy): `# tests 62` / pass 59 / fail 0 / skipped 3 (the local goldens: no
  gate runs)
- 3 campaign-like (`camp-sim.sh CAMP "$(mktemp -u)" tools/titan/lanekit.test.mjs`): `# tests 62` / pass 61 / fail 0 /
  skipped 1 (cbb local golden: the mirror has no top-level `fixtures/`, ORCHESTRATOR REQUEST 7)

Tree checks: `git status --short | grep -v '^?? tools/titan'` empty; `git status --short --ignored -- tools/titan |
grep '^!!'` empty; test-file literal-run guard empty; no `lanekit-*` left in `$TMPDIR`; no symlink into CAMP created
(CAMP was only read, through `TITAN_RUNS_ROOT` / `TITAN_TREE_ROOT` and camp-sim's copy). `lanekit.test.mjs` is now
861 lines (the length deviation above stands).

ORCHESTRATOR REQUESTS (this step): none new — the test count stays 62 (request 4 unchanged), no code-paths line,
no README row changes. Requests 1-3 and 5-7 above still stand.

Not fixed (recorded, minor, from verify4): m-a (walk cut at 4 dirs survives), m-b (`(root)` matched loosely in the
older rows — the new rows match the exact root), m-c, m-d, m-e (`proofs.sh.txt` builds its row-9 mirror with a link
into `$TITAN_RUNS_ROOT`; it was NOT re-run in this step; a later re-run should `cp -cR` the three runs instead).

STATUS: COMPLETE
