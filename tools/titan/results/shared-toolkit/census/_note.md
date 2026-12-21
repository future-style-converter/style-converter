# Lane census — note

Shared `cell-census.mjs` (modes `red-square`, `frame-ink`) and
`doc-audit.mjs` (mode `cells`). Built 2026-12-18 on
`tooling/shared-gate-toolkit`, node v22.21.0, macOS.

## FILES

Owned files written (sha256 at the end of round 3, 2026-12-18):

| file | sha256 |
|---|---|
| `tools/titan/cell-census.mjs` (294 lines) | `a706b452343dc7c16c95c16c6b279267958f4f558fe028f84e0dd4647456246f` |
| `tools/titan/cell-census.test.mjs` | `688a1f860e463b1096522287115670bcfdaec5ad918258c9fe4739717a7b4ab3` |
| `tools/titan/doc-audit.mjs` (254 lines) | `560cb4a0790de53c7468ed56af48df1751683377d159148226f0b1858c4ae1b1` |
| `tools/titan/doc-audit.test.mjs` | `8da8924a00a935c5ed84a03d03a11fd5315ab38d6afa431d08cf176191580903` |
| `tools/titan/fixtures/census/README.md` | `de3a3981955c81ec67df146f36b7645ce59bd1460b6a19f5de3c26e3081bddd9` |
| `tools/titan/fixtures/census/goldens.json` | `c46aaf8c4da43befcf3ce69d5da873cc7365035f58666667e7996f3d6610188e` |
| `tools/titan/fixtures/census/wave54-final.brief-cells-slice.json` (25 KB) | `c774951e9a92ba14978cd7840429c843077f6861ea02d46394e9e8ebf1597cf3` |
| `tools/titan/fixtures/census/wave55.brief-cells.json` (21 KB) | `45ee717143d70d76c06ac27789a09deeaa8bc347e2825f1d9284a8cf15dc0053` |

Records beside this note: `goldens.txt` (the golden commands and their cmp
results; re-run in the skeptic round), `frame-ink.wave55-final.stdout.txt`
(shared = frozen stdout on the real run), `doc-audit.cells.local.stdout.txt`
(full shared stdout on local inputs, three runs absent; unchanged by the
skeptic round), `mutations.txt` (both mutation transcripts), `skeptic.md`
(the reviewer's findings).

Ignored-files check, `git status --short --ignored --` over every owned path
and this folder, `!!` lines: none (empty output).

Nothing outside the owned paths was written; no tracked file under
`tools/titan/results/wave5*-*/` changed (`git status --short -- tools/titan/results/wave5*` empty).

## CLI

```
node tools/titan/cell-census.mjs red-square <runId|runDir> [--section <sec>] [--json <out.json>] [--runs-root <dir>] [--tree-root <dir>]
node tools/titan/cell-census.mjs frame-ink  <runId|runDir> --refs <refs-rev-dir> [--json <out.json>] [--runs-root <dir>] [--tree-root <dir>]
node tools/titan/doc-audit.mjs cells --cells <brief-cells.json> [--runs-root <dir>]
```

- Runs: `resolveRun()` order (the path, `--runs-root`, `tools/titan/runs/`,
  `$TITAN_RUNS_ROOT`). Tree root: `resolveTreeRoot()` (`--tree-root`, this
  tree when it has `tools/wpt/refs`, `$TITAN_TREE_ROOT`).
- `red-square`: calls `censusRun(runDir, { sections, repoRoot: treeRoot })`
  from `red-square-census.mjs` (loaded on use: frame-ink and doc-audit start
  without pngjs); prints that CLI's one summary line; `--json` is that CLI's
  shape. The label is the RESOLVED run dir for an id (the committed records
  carry the absolute dir) and the path as typed for a path. Refuses (2) a
  tree root without `tools/wpt/refs`, a `--section` that is not a section dir
  of the run, NO scored cell, and ANY scored cell whose ref cannot be read
  under the tree root (a thin or wrong tree: the old CLI printed zeros with
  exit 0), and a census where NOT ONE scored cell has a readable capture
  (round 3: a run copied without its pictures judged nothing). When only
  SOME captures are missing (the run's own fact, never flagged as before)
  it adds ONE stderr line; stdout stays the record's. Exit 0.
- `frame-ink`: the wave-52 census. `--refs` is the refs revision dir
  (absolute, or relative to the TREE ROOT, never the cwd; refused when the
  cwd holds a different dir by the same relative name — identity by device +
  inode). The report prints the dir's basename as the "refs" label, as the
  frozen copy printed its rev-name argument. Exit 1 when overrun-right +
  overrun-left > 0 (the frozen tripwire), else 0. Refuses (2) when NO cell
  was compared (e.g. `--refs` one level too high); when some cells were
  skipped it adds ONE stderr line with the reasons (no capture / no ref /
  width mismatch); stdout, `--json` and the exit code stay the frozen copy's.
- `doc-audit cells`: the table is `{ "rows": [[brief, line, run, test,
  platform, expected], …] }` (extra keys allowed). Stdout is byte for byte
  the frozen auditor's. Exit 0 all OK; 1 a FAIL; 2 when a row names a run not
  on this machine (the full report is still printed, then one stderr line
  naming the runs). Modes `pointers` / `anchors` are refused by name (not
  built, see §3).
- Manifests (all three modes, `checkRun` in doc-audit.mjs; rule since round
  3): every result shape `score-gate.mjs loadRun` reads is accepted with the
  same cells — `browserRef`, `browserRef.diffs` or a platform diff that is
  null or absent is "no cell" (the injector writes `diffs: null`), and an
  entry of `sections/` that is not a directory (a Finder `.DS_Store`, a
  dangling link) is skipped. Refused (exit 2, naming the file): an empty
  `sections/`, a section dir without a manifest, a manifest that is not JSON
  or has no `wpt.results` object, a result that is not an object (loadRun
  throws on null), a value of the wrong TYPE where an object belongs
  (array / number / string / boolean, which loadRun drops in silence), and
  for red-square a scored result without `browserRef.path`. All five runs on
  this machine pass the check, wave35-webmap (`.DS_Store`, one `diffs: null`)
  included; wave56-open (a stalled partial) is refused for its section
  without a manifest.
- Both tools: `--exp` / `--wave` / `--no-plan` refused (they read no plan);
  unknown flag, flag given twice, empty value, missing value, a flag of the
  other mode: exit 2. `--json` is checked (not a dir, parent an existing
  writable dir, NOT inside the run dir, a section or capture dir of it
  (where a symlink places one outside the run), the tree's `tools/wpt/refs`
  or the `--refs` dir — by device + inode on every real ancestor, so
  symlinked and re-cased spellings are caught — and for red-square NOT any
  ref a manifest places outside `tools/wpt/refs`: same parent dir by
  identity + same inode) before any work, and written only after
  everything was read, through a temp file + rename (a hard link to an input
  keeps the input's bytes). One catch-all per CLI (async work included) →
  exit 2 with one line (`runMain` format; `TITAN_DEBUG=1` for the stack); a
  stdout `error` (reader gone: EPIPE; read-only fd: EBADF) → exit 2 with one
  line `REFUSED — <tool>: could not write stdout: <code> (exit 2)`.

## GOLDENS

| # | command (local inputs: `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`) | expected record | result | CI | runs / last green |
|---|---|---|---|---|---|
| G1 | `cell-census.mjs red-square wave54-final` | `results/wave54-gate/final/red-square-census.txt` | IDENTICAL (cmp; label = resolved dir, which is the record's path on this machine; the test substitutes the dir elsewhere; stderr empty) | no | wave54-final, 2026-12-18 (skeptic round) |
| G2 | `cell-census.mjs red-square wave55-final` | `results/wave55-gate/final/red-square-census.txt` | IDENTICAL (cmp; stderr empty) | no | wave55-final, 2026-12-18 (skeptic round) |
| G3 | `cell-census.mjs red-square <synthetic run>` (with and without `--section`) vs `tools/titan/red-square-census.mjs` CLI | — | DIFFERENTIAL(`1aa6646ea051737e2bb3d6298e334830781e800d`, synthetic tree in a scratch mirror): stdout + `--json` bytes equal | yes | 2026-12-18 |
| G4 | `cell-census.mjs frame-ink <synthetic run> --refs …` vs `results/wave52-gate/frame-ink-census.mjs` | — | DIFFERENTIAL(`3385ad1ad801618cbadb3086ff5f2236d945fa2d`, synthetic tree with every class, both skip reasons, a height mismatch, 41 right overruns): stdout + `--json` bytes + exit code equal, for a tripping and a calm run | yes | 2026-12-18 |
| G5 | `cell-census.mjs frame-ink wave55-final --refs tools/wpt/refs/9b5435e5…/white-black-ink-font-lh-imgpad-htmlpins-rootbg-uamargin` vs the frozen copy (mirror) on the same run | — | DIFFERENTIAL(`3385ad1a…`, wave55-final + frozen refs): stdout + `--json` + exit (1) equal; shared stderr empty (4096 compared) | no | wave55-final, 2026-12-18 (skeptic round) |
| G6 | `results/wave52-gate/frame-ink-census.final.json` | that record | NOT REPRODUCIBLE (its run wave52-ship is not on this machine; the frozen copy is the record) | — | — |
| G7 | `doc-audit.mjs cells --cells fixtures/census/wave55.brief-cells.json` | `results/wave55-plan/briefs-audit.cells.out.txt` | PROJECTION(wave54-final-rows): the 141 rows naming wave54-final byte-identical; dropped: the 46 rows of wave54-open / -ab-drop-U3b / -probe (RUN-MISSING here, runs absent), the blank line and the summary line | no | wave54-final, 2026-12-18 (skeptic round) |
| G8 | same, on a synthetic run built from the vendored slice `fixtures/census/wave54-final.brief-cells-slice.json` | same record | PROJECTION(wave54-final-rows), as G7 | yes | 2026-12-18 |
| G9 | `doc-audit.mjs cells` vs `results/wave55-plan/briefs-audit.cells.mjs` (mirror) | — | DIFFERENTIAL(`026f2954b5aeb182a09fe50c0fb60dbcd410e3f5`, all four runs present — the slice's real data plus three synthetic runs with every 5th row perturbed — then one run removed): stdout bytes equal. Proves the vendored table = the frozen ROWS (every row prints all six fields). Since the skeptic round the shared tool runs as a COPY inside the same mirror (no node_modules there), so neither side can see the real tree's runs | yes | 2026-12-18 |
| G10 | pointers / anchors records | `briefs-audit.{pointers,anchors}.out.txt` | NOT REPRODUCIBLE (tree state at 0d0d3a3d and the untracked plan folder of that day; not built, per CONTRACT §3) | — | — |

`goldens.txt` beside this note holds the G1, G2, G5 and G7 transcripts.

## TESTS

`cell-census.test.mjs` 25 tests: unit 1-6 (constants, stem, frame counts at
the tolerance boundary, class precedence, report/JSON/verdict text,
red-square line); CLI 7-13 (symlinked launch, argv refusals, input
refusals incl. symlink + case-variant identity, `--json` pre-checks,
undecodable picture / manifest, both modes end to end incl. the partial
note and RGB pictures); differential 14-15 (CI); local-run 16-17; forward
use 18 (incl. `$TITAN_TREE_ROOT`); hygiene 19; skeptic round, CLI/unit, CI:
20 nothing judged refused, 21 wrong-shaped manifests, 22 `--json` placement
+ `writeOutput`, 23 unwritable stdout, 24 no pngjs / no sharp; round 3,
CI: 25 loadRun parity (every shape loadRun reads gives the same cells in
red-square, frame-ink and doc-audit; the refusals beyond loadRun by name).

`doc-audit.test.mjs` 14 tests: unit 1-4 (table shape, precision rule,
lookup, report text); CLI 5-7 (symlinked launch, refusals, exit codes);
committed-record golden 8 (CI, PROJECTION from the slice); differential 9
(CI); local-run 10 (projection on the real run + slice re-derived);
forward use 11; skeptic round, CI: 12 wrong-shaped manifests (CLI +
`checkRun`), 13 stdout guard (unit + EPIPE + EBADF), 14 starts without
pngjs, one line without score-gate.mjs.

```
(round 3, the three environments of the task; counts below)
cell-census.test.mjs, local inputs set:                    # tests 25  # pass 25  # fail 0  # skipped 0
cell-census.test.mjs, env -u … TITAN_PYTHON=/nonexistent:  # tests 25  # pass 23  # fail 0  # skipped 2  (16, 17: no gate runs)
cell-census.test.mjs, camp-sim.sh:                         # tests 25  # pass 25  # fail 0  # skipped 0
doc-audit.test.mjs, local inputs set:                      # tests 14  # pass 14  # fail 0  # skipped 0
doc-audit.test.mjs, env -u … TITAN_PYTHON=/nonexistent:    # tests 14  # pass 13  # fail 0  # skipped 1  (10: no gate runs)
doc-audit.test.mjs, camp-sim.sh:                           # tests 14  # pass 14  # fail 0  # skipped 0
```

No Python in this lane (0 Python tests; PIL / numpy not used). The
differentials need `sharp` and `pngjs` from the workspace `node_modules`
(installed by `npm ci` on CI, as review-sheets' differential needs).

## MUTATIONS

Protocol: a COPY of `tools/titan` (git archive HEAD + the untracked stage-1
helpers + this lane's files) in a `mktemp -d` mirror; per row ONE file of
the copy is edited, ONE test is run by its exact title
(`--test-name-pattern`), it must report `not ok` (and not SKIP), then the file
is restored and its sha256 verified (driver: `mutate-driver.py.txt` beside this note, which reads the mirror
path from a scratch file; transcript `mutations.txt`). 40 mutations,
40 killed, 40 restored; W was never mutated (mirror digests of the tools =
the FILES digests above).

Skeptic round: the same driver (updated rows for code that moved, plus one
row per branch added in this round) on a mirror rebuilt from W: CI tier
(`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT`) 79 mutations, 79 killed and
restored; local tier (`… local`, rows whose test is a local-run test:
cell-census 16, doc-audit 10) 2 of 2 killed. Old #17 (`ensureAlpha`) is now
killed on the CI tier by test 13 (RGB pictures). Mirror files compared equal
to W afterwards.

cell-census.test.mjs:
1. `pad: 16` → 17 — failed.
2. stem `.slice(2)` → `.slice(1)` — failed.
3. tolerance `> tol` → `>= tol` — failed.
4. all-sides needs only left+right — failed.
5. row cap `listMax` → `listMax + 1` — failed.
6. passing `over ${p.tests} tests` → `${p.total}` — failed.
7. `isMain` → bare `argv[1] ===` main guard — failed.
8. doubled flag accepted; empty value accepted; other mode's flag accepted; empty run accepted — each failed.
9. refs-tree refusal removed; identity by realpath instead of dev+ino (case variant); `--section` traversal accepted — each failed.
10. writable-parent check removed; directory check removed; parent-is-a-file check removed — each failed.
11. catch-all removed (`throw e`) — failed.
12. typed path printed resolved (`label: dir`); unread-cell note dropped — each failed.
13. width mismatch not counted as skipped — failed.
14. `--json` predicate text `cap>0.50%` — failed.
15. JSON key `tolerance` → `tol` — failed.
16. `repoRoot: job.dir` (refs resolved against the run) — failed.
17. `ensureAlpha()` removed (only the real RGB captures expose it) — failed.
18. `--wave` dropped from the plan-flag list — failed.
19. a `wave55` literal on a code line of doc-audit.mjs — failed.
13 (added). frame-ink partial note dropped; no-capture skip counted as
    no-ref; width skip not counted by reason; `ensureAlpha()` removed (RGB
    fixture) — each failed.
12 (added). missing captures not counted (note text) — failed.
18 (added). `$TITAN_TREE_ROOT` ignored (`env: {}` in prepare) — failed.
20. frame-ink 0-compared refusal removed; red-square no-scored-cell refusal
    removed; only an all-missing refs tree refused; a missing ref with a
    capture not refused (S7a); empty `sections/` accepted — each failed.
21. scored result without `browserRef.path` accepted; red-square asks no
    refPath; red-square `--section` checks every section; frame-ink skips
    the manifest check — each failed.
22. `--json` placement check removed; tree refs dir not guarded; absolute
    `--refs` not guarded; ancestors not realpath'd; identity by string
    (letter case — killed on this case-insensitive volume only); write in
    place (hard link); temp written with flag `w` (planted symlink); temp
    left on failure — each failed.
23. cell-census stdout guard removed; guard callback does nothing — each failed.
24. `red-square-census.mjs` imported statically (frame-ink without pngjs
    crashes) — failed.

doc-audit.test.mjs:
1. expected regex accepts `P .9`; platform not checked — each failed.
2. tolerance one unit instead of half — failed.
3. absent run returns null (reads as unscored) — failed.
4. `'OK  '` → `'OK '` — failed.
5. bare `argv[1] ===` main guard — failed.
6. pointers/anchors no longer named — failed.
7. FAIL exits 0; missing run exits by verdict — each failed.
8. `got` printed `toFixed(4)` — failed.
9. summary `(runs: ` → `(runs ` — failed.
10. one ssim in the vendored slice changed — failed.
11. `--runs-root` ignored — failed.
12 (added). empty `sections/` accepted; missing manifest not named;
    top-level shape unchecked; `wpt.results` shape unchecked; arrays taken
    for objects; a null result crashes instead of refusing; platform diff
    shape unchecked; refPath required on unscored results; `sections`
    option ignored; doc-audit skips the manifest check — each failed.
13 (added). guard logs every error; guard does not set the code; doc-audit
    stdout guard removed; guard callback does nothing — each failed.
14 (added). `need()` does not rethrow; a failed import not caught — each failed.
9 (S8, by hand): the shared CLI run from W instead of the mirror copy, with
    `<mirror>/tools/titan/runs/wave54-open/sections` present — failed;
    restored sha256 `82c1b525…` = W.

## DEVIATIONS FROM CONTRACT

1. **No separate `-lib.mjs` files.** CONTRACT §3 gives this lane exactly
   `cell-census.mjs` and `doc-audit.mjs`. The pure functions (frame-ink
   counts/class/report/JSON/verdict, red-square line/JSON, checkArgv;
   checkRows/judge/findCell/auditCells) are exported from the tool files and
   unit-tested; fs and process live only in `prepare` / `frameInkRun` /
   `execute` / `cli` / `main`, and the CLI runs only behind `isMain`.
   Since the skeptic round the shared input discipline (`checkArgv`,
   `checkRun`, `sameDir`, `insideAny`, `writeOutput`, `guardStdout`,
   `load` / `need`) lives in `doc-audit.mjs` and `cell-census.mjs` imports
   it: doc-audit.mjs imports only node and gate-common statically, so it
   starts without pngjs (S6), and both files stay under 300 lines.
2. **Forward use without `--exp`.** Neither tool reads a plan
   (expectations.json), so both REFUSE `--exp` / `--wave` (as the contract
   asks for plan-less tools). The forward-use tests drive each tool end to
   end on a tree, runs (`synth-open`, `synth-final`) and — for doc-audit — a
   `wave97.brief-cells.json` table for a wave that does not exist, passed by
   `--cells`, and assert `--wave 97` is refused.
3. **Red-square label for a typed RELATIVE path.** The old CLI printed
   `resolve(target)`; this prints the path as typed (CONTRACT §2). An id
   still prints the resolved dir, because that is what both committed records
   carry. No record pins the relative-path case.
4. **frame-ink "refs" label** is `basename(--refs)`, not the value as typed:
   the frozen copy's argument WAS the rev-dir name and the record's `refs`
   field carries that name; printing the typed path would break the
   differential and the record shape.
5. **doc-audit exit codes** differ from the frozen copy (always 0): 1 on a
   FAIL, 2 when a run is absent. Stdout is unchanged byte for byte.
6. **Refusals the frozen copies did not make** (skeptic round): a
   wrong-shaped / missing manifest, red-square with no scored cell or an
   unreadable ref, frame-ink with nothing compared, `--json` inside the run
   dir or a refs tree, an unwritable stdout — all exit 2 where the old copies
   printed a record (zeros, or a silently smaller count) with exit 0. No
   committed record or differential input is in any of these states, so
   every IDENTICAL / DIFFERENTIAL row above still holds (re-run).

## ORCHESTRATOR REQUESTS

1. `tools/titan/code-paths.txt`, reader block (both read finished runs or
   documents; neither is built into a device run):
   ```
   :(exclude)tools/titan/cell-census.mjs
   :(exclude)tools/titan/doc-audit.mjs
   ```
2. `tools/titan/README.md`, shared-tools table:
   `| cell-census.mjs | per-cell pixel censuses over every scored cell: red-square (strict red where the ref has none; censusRun of red-square-census.mjs with --tree-root) and frame-ink (capture ink in the ref's 16 px frame); exit 0 / 1 frame-ink side overrun / 2 refused or nothing judged | node tools/titan/cell-census.mjs red-square <run> [--section s] [--json f] [--runs-root d] [--tree-root d] · node tools/titan/cell-census.mjs frame-ink <run> --refs <rev-dir> [--json f] [--runs-root d] [--tree-root d] | replaces wave52-gate/frame-ink-census.mjs (frozen) and the red-square CLI's tree-bound run/ref lookup |`
   `| doc-audit.mjs | checks the cell scores a planning document quotes against the runs it names (cells mode, table in a per-wave JSON); exit 0 / 1 FAIL / 2 refused or a run absent | node tools/titan/doc-audit.mjs cells --cells <brief-cells.json> [--runs-root d] | replaces wave55-plan/briefs-audit.cells.mjs (frozen); pointers/anchors not built |`
3. `tools/titan/fixtures/README.md`: one row — `census/ | cell-census.test.mjs, doc-audit.test.mjs | goldens.json, the wave-55 brief-cells table (from the frozen ROWS) and a 25 KB slice of wave54-final manifests |`.
4. The tooling `# tests` count rises by 39 (25 + 14) for the doc stamps
   (was 38 after the skeptic round, 30 before it).

## FOLLOW-UPS

- frame-ink derives the stem by hand (`split('/').slice(2).join('__')`), not
  `safe(fixtureStem())` like red-square; a test name that `safe()` rewrites
  would be skipped as "no file". Kept for the differential; switch once a
  record need not be reproduced.
- frame-ink takes refs only by `--refs`; defaulting to each cell's manifest
  `browserRef.path` (as red-square does) would remove the rev argument.
- frame-ink's exit rule counts only overrun-right/-left; a `--fail-on
  <classes>` switch was proposed by the map and left out of v1.
- red-square `--section` takes one section (as the old CLI); a list form is
  easy but unasked.
- `red-square-census.mjs` (orchestrator-owned) still has the bare
  `resolve(argv[1]) === fileURLToPath(...)` main guard and no `--tree-root`;
  this tool is the parameterised entry point, the README could point there.
- doc-audit `pointers` / `anchors` and tripwires stay frozen (CONTRACT §3).
- red-square with SOME captures missing stays a stderr note with exit 0
  (not a refusal): the CI differential against `red-square-census.mjs`
  covers a scored cell with no capture and both must exit 0; frame-ink's
  partial skips likewise stay a note. Not one capture readable, no cell
  compared, no scored cell and an unreadable ref are refusals (round 3).
- `checkRun` is stricter than `loadRun` in two named ways (test 25): a
  section dir without a manifest (loadRun counts a section with no cells)
  and a value of the wrong type (loadRun drops it). No run on record but the
  stalled partial wave56-open has either; a `--sections` filter (below)
  would let such a run be judged on its finished sections.
- A doc-audit run on a stalled partial run (a section dir without a
  manifest, as `wave56-open` has) is now exit 2; a `--sections` filter for
  doc-audit would let a table that names only finished sections be judged.

## SKEPTIC ROUND

Findings in `skeptic.md` beside this note; every one reproduced first (the
repro commands from the findings, run 2026-12-18 on node v22.21.0).

- S1 fixed — frame-ink: `if (!r.compared) throw UsageError` (exit 2, "compared 0 of N … is --refs <x> this run's refs revision dir?") + a partial-skip stderr line by reason; repro now exit 2 (`compared 0 of 4096 … no ref 4096`); wave55-open vs `…-imgpad` prints `2768 of 4096 scored cell(s) not compared` on stderr; tests 13, 20.
- S2 fixed — red-square refuses no scored cell, and any scored cell whose ref is unreadable under the tree root (`4096 of 4096 … have no readable ref`, exit 2); empty `sections/` and a `--section` without a manifest are refused by `checkRun`; a missing capture stays a note (FOLLOW-UPS); test 20.
- S3 fixed — `guardStdout(process.stdout, …)` in both CLIs: EPIPE and EBADF give exit 2 with `REFUSED — <tool>: could not write stdout: <code> (exit 2)`, no stack; the repro gives `red-square exit 2`, `doc-audit exit 2`; cell-census 23, doc-audit 13.
- S4 fixed — `--json` refused inside the run dir, the tree's refs or `--refs` (identity on every real ancestor: symlink and letter case caught) and written via temp + rename (a hard link keeps the input's bytes); repro now exit 2, manifest unchanged; test 22.
- S5 fixed — `checkRun` refuses a missing / wrong-shaped manifest (every listed shape, a deleted manifest, a stray file, empty `sections/`, a scored result without `browserRef.path` for red-square) in all three modes; repro second run now exit 2 naming the manifest; cell-census 21, doc-audit 12. Real runs: 90/90 sections pass.
- S6 fixed — no static import beyond node + gate-common in doc-audit.mjs (shared helpers moved there); score-gate / cell-rows load inside a catch, red-square-census.mjs (pngjs) only on use; without node_modules doc-audit runs (exit 0 on a table), red-square is exit 2 one line naming pngjs, a missing score-gate.mjs is exit 2 one line; cell-census 24, doc-audit 14.
- S7 fixed — (a) killed by test 20 (a missing ref with a capture is a refusal now), (b) killed by test 18 (`$TITAN_TREE_ROOT` via prepare and via the CLI), (c) killed on CI by test 13 (RGB colour-type-2 pictures). The harmless survivors (`+ 1e-12`, `--no-plan` in PLAN_FLAGS) left as they are: removing either changes no outcome.
- S8 fixed — the doc-audit differential runs the shared tool as a copy inside the same mirror, so "this tree's runs" is the mirror's for both sides; the repro (mirror with `tools/titan/runs/wave54-open/sections`) now gives `ok 9`; the old form fails there (mutation row above). Test 10 then fails by design (localRunOrSkip "pruned").


## ROUND 3

Items N1-N5 of `verify.md`, each reproduced first with the reviewer's
command (2026-12-18, node v22.21.0, macOS), then fixed as a class.

- N1 fixed — red-square refuses when not one scored cell has a readable capture (`if (noCap === res.cells.length) throw UsageError`); the repro (wave55-final manifests only, real refs) is now exit 2, stdout empty, `none of 4096 scored cell(s) has a readable capture under …; nothing was judged`; one capture of six left → exit 0 + the note (byte identity kept: G1/G2 cmp identical, differential 14 green); class: frame-ink already refused 0 compared, doc-audit reads no picture; test 20; mutants "refusal removed" (20) and "any missing capture refused" (12, 14) killed.
- N2 fixed — `checkRun` rule rewritten from "object required" to "null or absent is no cell (as loadRun), a wrong TYPE is refused", at every level (browserRef, diffs, platform diff); the repro is now `OK … cells 1 · OK 1`, exit 0; wave35-webmap passes `checkRun` (10,199 loadRun cells, refPath too); test 25 builds one synthetic run with every loadRun-readable shape and asserts loadRun's cell keys = red-square's `--json` cells = frame-ink's compared count = doc-audit's verdicts; doc-audit 12, cell-census 21 updated (wrong types still refused); mutants "diffs null refused" (reviewer), "null refused at any level", "browserRef null refused", "type unchecked" ×3 killed.
- N3 fixed — `checkRun` skips entries of `sections/` that are not directories (`isDirAt`, follows links; a dangling link skipped), as loadRun / censusRun do; the repro (`red-square wave35-webmap`) now gets past `.DS_Store` and is refused for a real reason (`34 of 10199 scored cell(s) have no readable ref` — that run's refs revision is not the tree's); cell-census 21 / doc-audit 12 now assert the stray file is skipped and the run judged (the old "refused" pins were the bug); test 25; mutants "stray read as a section" ×3 and "dotfiles skipped instead of non-directories" killed.
- N4 fixed — every test that needs a run ABSENT or a tree WITHOUT refs no longer depends on the tree it runs in: `main()` (doc-audit) and `prepare()` (cell-census) take `ownRoot` for the run lookup too; doc-audit 8 passes `ownRoot: <scratch>`; doc-audit 7 drives a COPY of the CLI with no runs of its own; cell-census 8 checks the unknown run in-process with `ownRoot`; cell-census 18 drives the CLI-through-`$TITAN_TREE_ROOT` case from a copy with no refs; 15 passes `--tree-root`. Repro (mirror with `tools/titan/runs/wave54-open/sections`): doc-audit 8 now `ok` (10 fails there by the testkit's "pruned" rule, by design). camp-sim: 25/25 and 14/14. Camp-tier mutants (mirror with `tools/wpt/refs` + planted runs wave54-open, nope, two): reverting each of the four isolations fails its test, 4/4.
- N5 fixed — red-square's `--json` is refused when it is any ref a manifest places (`checkRun` returns every `browserRef.path`; same parent dir by identity + same inode, so dotted / re-cased spellings count), and when it lands in a section or capture dir that a symlink places outside the run (the sibling: files read there were unguarded); frame-ink reads refs only under `--refs` (guarded). Repro shape now `REFUSED — --json …/elsewhere/css-a/t1.png: a ref this run reads`, ref bytes unchanged; a sibling path in that dir is still allowed; test 22; mutants "guard removed" (reviewer), "refs resolved against the run", "checkRun returns no refs" ×2, "identity by string", "symlinked section/capture dirs not guarded" ×2 killed.

Documented differences from the frozen copies added this round (no
differential or record depends on the old behaviour; all re-run green):
red-square vs `red-square-census.mjs` CLI — a run whose captures are all
missing (input: the 30 wave55-final manifests without pictures) is exit 2
where the old CLI printed `PASSING red 0 … FAILING red 0`, exit 0; `--json`
onto a ref outside `tools/wpt/refs` or into a symlinked section / capture
dir is exit 2 where the old CLI overwrote it. `diffs: null`, a null /
absent browserRef and a `.DS_Store` are now read exactly as the frozen
copies and loadRun read them (the round-2 refusals of those are withdrawn).

Tests (both files; equal `# tests` everywhere, nothing failed):

```
local inputs (TITAN_RUNS_ROOT/TITAN_TREE_ROOT=CAMP):  cell-census # tests 25 pass 25 skip 0 | doc-audit # tests 14 pass 14 skip 0
CI-like (env -u … TITAN_PYTHON=/nonexistent):         cell-census # tests 25 pass 23 skip 2 (16, 17) | doc-audit # tests 14 pass 13 skip 1 (10)
campaign-like (camp-sim.sh CAMP <tmp> <file>):        cell-census # tests 25 pass 25 skip 0 | doc-audit # tests 14 pass 14 skip 0
TITAN_PYTHON=/usr/bin/python3 (3.9.6): same as CI-like (no Python in this lane; 0 Python tests)
```

Goldens re-run (cwd a mktemp dir, local inputs): G1 `cmp` identical
(`138ba082ed45be1e…`, stderr 0 bytes), G2 identical (`1bc2bf1943255a58…`,
stderr 0 bytes), G5 frame-ink on wave55-final exit 1, stderr empty, stdout
`cmp` = `frame-ink.wave55-final.stdout.txt` (`6c35c66b0a7a3a7c…`, json
`62b7674e9f074e13…`), G7 exit 2, stdout `cmp` = `doc-audit.cells.local.stdout.txt`,
141 wave54-final rows `cmp` = the record's; G3/G4/G8/G9 green in all three
environments.

Mutations (`mutate-driver.py.txt`, sha256 `927d7c1ea3e7a459…`, updated rows
for code that moved + 22 round-3 rows + 4 camp rows; transcript appended to
`mutations.txt`): CI tier 101/101 killed and restored, local tier 2/2, camp
tier 4/4. Mirrors compared equal to W afterwards, then removed.

Checks: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`
— no `!!` line; `grep -nE 'wave[0-9]{2}'` on both tools — comment lines
only; no gate-run literal on a test code line; no symlink under
`fixtures/census`; no symlink or stray file at the top of W from this lane;
`git status --short -- 'tools/titan/results/wave5*'` empty; no `wave56-*`
path in W. Files 294 and 254 lines.

STATUS: COMPLETE
