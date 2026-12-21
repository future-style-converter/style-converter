# Lane note — adjudicate

Built 2026-12-18 on `tooling/shared-gate-toolkit` (HEAD 919db670). Source:
`tools/titan/results/wave55-gate/adjudicate.mjs` (git blob
54e02a380a34e3c59017b77e8867e2e493595b30), a strict superset of the wave-54
copy. The rules moved word for word into a pure library; the CLI takes the
plan as `--exp`/`--wave` and the base from `exp.base` or `--base`.

## FILES

sha256 of each file this lane owns (all untracked, nothing staged):

```
d9c425e6c1e8f195b6a9cee06734e503c373a4e30923f092d3892dea58a85bf0  tools/titan/adjudicate.mjs            (109 lines, CLI)       [round 4]
1fd2fe3eb04b2a67854ab107b825de9b7b008cba9798157831a1d4b2671c7ca3  tools/titan/adjudicate-lib.mjs        (268 lines, pure lib)  [round 4]
649c55c425d90ba675e9dd6f1be06dca0cd35ccee630bedf82b953ef28c96bbe  tools/titan/adjudicate.test.mjs       (475 lines, 18 tests)  [round 4]
c615e49432368f39aac3967d053d5a06278788e07d937a03d7870c5a733b6067  tools/titan/fixtures/adjudicate/README.md
34d72df15a51ecd87bb6ee8af8af7fbc88c16e9b06efc46254c819043263418e  tools/titan/fixtures/adjudicate/goldens.json
```

Beside this note: `goldens-proof.txt` (the golden commands, exits, cmp
results, digests), `mutations.txt` (the build and skeptic-round mutation
transcripts plus the script), `mutations-verify.txt` (the verify-round
transcript) and `mutations-verify.mut.mjs.txt` (the script that produced it).

Ignored-files check, `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`:
no `!!` lines at all (none of mine, none of anyone's). No per-wave file was
touched: git status shows only `??` lines.

Forward-use grep, `grep -nE 'wave[0-9]{2}' tools/titan/adjudicate.mjs tools/titan/adjudicate-lib.mjs`:
8 hits. All are comment lines (provenance and the example commands in the
headers: adjudicate.mjs:12,18,21-24; adjudicate-lib.mjs:29,42). Test 17
enforces this.

## CLI

```
node tools/titan/adjudicate.mjs <score.json> (--exp <expectations.json> | --wave <NN>) [--base <run>] [--geometry <geometry.json>]
```

- `<score.json>`: `score-gate.mjs <base> <run> --movers 0 --json …` (the plan's `scoreOfRecord`).
- `--exp` / `--wave` (exactly one) go through `planPathFromArgs`. There is no default plan.
- `--base`: the plan's `base` key when it has one, else the flag. With neither, exit 2. If the plan and the flag disagree, exit 2 (see DEVIATIONS).
- `--geometry`: R6 retirement only. Its path is printed as typed.
- Exit codes: 0 = R1–R5 hold; 1 = a rule broke; 2 = usage error, unreadable or non-JSON input, unknown flag, a value flag with no value, an empty value or given more than once, ORDER, NOT A --movers 0 RECORD, GEOMETRY PAIR, or could not finish: valid JSON of the wrong shape makes a rule throw and gate-common `runMain`'s catch-all prints ONE line (`REFUSED — could not finish: TypeError: …`, exit 2) with nothing on stdout. There are no per-shape checks.
- Output goes through console.log / console.error (as in the frozen copy), so a reader that closes the pipe early does not change the exit code.
- Library: `adjudicate({score, exp, geometry, geometryPath, base}) -> {exit, stdout: string[], stderr}`, plus `guardMessage`, `chooseBase`, `cellKey`, `MNM_TOLERANCE`. It imports `PLATFORMS` and `revertedDecisions` from gate-common.mjs. The CLI also exports `run(argv)` and `USAGE` for the readout lane; `run()` throws `UsageError` for a refusal and may throw any other error (a TypeError) on a wrong-shape input — a caller wraps it in `runMain` or its own catch-all and treats any throw as exit 2.

## GOLDENS

| # | command (cwd = W; the test runs with cwd = a mktemp dir and absolute input paths) | expected record | result | CI | last green |
|---|---|---|---|---|---|
| G1 | `node tools/titan/adjudicate.mjs tools/titan/results/wave55-gate/score-final.json --geometry tools/titan/results/wave55-gate/geometry-final.json --wave 55` (base from plan: wave55-open) | `tools/titan/results/wave55-gate/final/adjudicate-final.txt` (sha256 44c6a944…dbfa, 19177 B), exit 0 | IDENTICAL (cmp) | yes (all inputs tracked) | 2026-12-18 |
| G2 | `node tools/titan/adjudicate.mjs tools/titan/results/wave54-gate/score-final.json --geometry tools/titan/results/wave54-gate/geometry-final.json --exp tools/titan/results/wave54-plan/expectations.json --base wave54-open` | `tools/titan/results/wave54-gate/adjudicate-final.txt` (sha256 f1ffbdfd…454c, 24583 B), exit 0 | IDENTICAL (cmp) | yes (all inputs tracked) | 2026-12-18 |
| G3 | the frozen `wave55-gate/adjudicate.mjs` (blob 54e02a38…, sha256 262d22c3…) is copied into a scratch mirror and run beside the shared CLI on 14 synthetic records: all-hold, R1+R2+R3 fail, R4+R5 fail with withdrawn / demoted / non-corpus / complement / probe-revert rows, R6 retired / FAIL row / no geometry / no row / stay-degenerate / reverted unit, ORDER, thresholded, GEOMETRY PAIR, prediction rows with no cell / a numeric cell, and (verify N2) a plan with no expected.unmeasuredNow / newlyMeasured, a lane that is an array, a gating row with no floor, an empty degenerateRetirementCheck and a rowless geometry JSON R6 never reads | stdout, stderr and exit equal for every case | DIFFERENTIAL(54e02a380a34e3c59017b77e8867e2e493595b30, synthetic records built in the test) | yes | 2026-12-18 (re-run after the verify round) |

`goldens.json` has `runs: []` and `commits: []`: adjudicate reads no run dir
and needs no off-dev commit. The two record digests are pinned there, and
G1/G2 fail if a record changes. No run-dir proof is needed, so no proof row
here goes stale after a wave.

Not built as goldens, as the scope note says (the frozen copies stay the
record): the wave-53 final and probe records (the 54/55 guards refuse a
thresholded record, and three strings differ), and wave-52
`adjudication.txt` / `adjudication-ship.txt` (a different rule family with
three inputs). A wave-53 `--compat` mode and a wave-52 `calib` mode are out
of v1.

## TESTS

18 tests, a static top-level `test()` list, all of them CI:

1. committed-record golden: G1 (wave 55)
2. committed-record golden: G2 (wave 54)
3. differential: G3
4. unit: R1
5. unit: R2 (both surprises; each allow-list alone; both pre-registered holds)
6. unit: R3
7. unit: R4 (identity misses, met, below the floor, above the floor with a fail verdict, withdrawn, not a corpus cell, a gating row with no floor read out and not counted)
8. unit: R5 (complement +0.003 labelled, +0.0019 holds, probe-revert:<unit> label, 0.002 float pin, a lost / gained / unmeasured-now / newly-measured cell inside the tolerance is MOVED)
9. unit: R6 (retired, honesty list, reverted unit, no geometry, FAIL row, FAIL verdict with the right line, PASS with the wrong line, no check)
10. unit: the three guards (the prev side and the cur side of the --movers 0 count each alone; GEOMETRY PAIR on run and on base)
11. unit: chooseBase / cellKey
12. CLI: usage refusals (14 argv cases: incl. five repeated-flag cases and two empty-value cases)
13. CLI: symlinked launch with no arguments gives exit 2 and the usage line
14. CLI: wrong-shape inputs (a score passed as the plan, a null plan, withdrawnPredictions / mustNotMoveAfter not lists, a geometry row with a numeric line, units with no entry for the gain's platform) each exit 2 with exactly one stderr line `REFUSED — could not finish: TypeError: …` and empty stdout
15. CLI: stdout piped into `head -c 1` (~300 KB output) still exits 0 with empty stderr (skips only without bash/head)
16. forward use: a synthetic wave-97 plan through `--exp` end to end; `--wave 97` is refused
17. no wave literal on a code line of either tool file
18. pure library: the only import is `{ PLATFORMS, revertedDecisions } from './gate-common.mjs'`; no `fs.`, `node:`, `process.`, `console.`, `require(`

Both `# tests` lines:
- with local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`): `# tests 18`, pass 18, fail 0, skipped 0
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/adjudicate.test.mjs`: `# tests 18`, pass 18, fail 0, skipped 0

The test file is 406 lines, past the ~300 target (a target for tool files; the
test is one static list and splitting it would put tests in a second file the
doc count must also know about).

No Python in this lane: 0 Python tests, and PIL / numpy are not used.

## MUTATIONS

Protocol for each mutation: back the file up to mktemp, take its sha256,
make an exact-string edit in place, run `node --test adjudicate.test.mjs`,
copy the backup back, and check the sha256 again. Every restore matched:
adjudicate.mjs e8f09e45…, adjudicate-lib.mjs f4eaff84…. The full transcript
is in `mutations.txt`. Each test failed under at least one mutation:

- M1 lib: drop the R5 mustNotMoveComplement walk. Failed tests 1, 3, 8.
- M2 CLI: ignore `--base`. Failed tests 2, 3, 12.
- M3 lib: GEOMETRY PAIR wording "Refusing." becomes "Refused.". Failed tests 3, 10.
- M4 lib: R1 never fails. Failed tests 3, 4.
- M5 lib: R2 newly-measured check inverted. Failed tests 3, 5.
- M6 lib: R3 ignores short columns. Failed test 6.
- M7 lib: an absent gating cell counts as met (R4). Failed tests 3, 7.
- M8 lib: R5 tolerance doubled. Failed tests 3, 8.
- M9 lib: R6 honesty list ignored. Failed tests 3, 9.
- M10 lib: ORDER guard removed. Failed tests 3, 10.
- M11 lib: a plan/flag base contradiction is accepted. Failed test 11.
- M12 CLI: unknown flags silently accepted. Failed test 12.
- M13 CLI: bare `argv[1] ===` main guard. Failed test 13.
- M14 CLI: base forced to the wave-55 literal. Failed tests 2, 3, 12, 14, 15.
- M15 lib: a wave literal on a code line. Failed test 15.
- M16 lib: the library imports `node:fs`. Failed test 16.

(M1–M16 above used the pre-skeptic numbering. Skeptic-round mutants, numbered
1 G1 … 18 purity as in TESTS, each applied to a COPY in a mktemp mirror; full
transcript and script appended to `mutations.txt`:)

- C0 control, R1 never fails: failed 4, 16.
- S5a R4 verdict half dropped: failed 7.
- S5b R5 list membership dropped: failed 8.
- S5c R2 unmeasured-now allow-list ignored: failed 5.
- S5d R2 newly-measured allow-list ignored: failed 5.
- S5e --movers 0 guard, cur side dropped: failed 10.
- S5f GEOMETRY PAIR base not compared: failed 10.
- S5g R6 PASS verdict not required: failed 9.
- S5h R6 line suffix not required: failed 9.
- S1 repeated-flag refusal removed: failed 12.
- S2 console.log back to process.stdout.write: failed 15.
- S3 corpus-cell test without String(): failed 3.
- S4a CLI shape refusal a no-op: failed 12.
- S4b planShapeError never reports: failed 12, 14.
- S4c geometryShapeError ignores a missing rows: failed 12, 14.
- S6 PLATFORMS copied back into the library: failed 18.

- V1 lib: --movers 0 guard, prev side dropped: failed 10.
- V2–V4 lib: R5 gained / unmeasuredNow / newlyMeasured membership each dropped: failed 8 (each).
- V5 lib: a gating row with no floor enforced: failed 3, 7.
- V6 CLI: empty-value refusal removed: failed 12.
- V7 CLI: catch-all bypassed (main() called without runMain): failed 12, 13, 14, 16.
- V8 lib: read-out printed line by line (partial stdout before a throw): failed 1, 2, 3, 14, 18.
- V9/V10 CLI: a plan / geometry shape refusal re-added: failed 3 (each).
- Control (identity edit): passed 18/18.
(Verify-round mutants V1–V10 were applied to a COPY in a mktemp mirror; transcript in `mutations-verify.txt`, every restore digest-checked.)

## DEVIATIONS FROM CONTRACT

- `--base` when both the plan's `base` and `--base` are given and they
  differ: exit 2 ("--base X contradicts the plan's base Y"). §2 says to read
  the optional plan key first, then the flag. Letting the plan key win
  silently would discard a value the operator typed, so a disagreement is
  refused instead. When they agree, or only one is present, behaviour is
  exactly as §2 says. No record is affected (wave 55 passes no flag; the
  wave-54 plan has no key).
- Usage refusals with no pinned record get new wording through `runMain`:
  an extra or missing positional, an unknown flag, unreadable JSON. The
  wave-55 copy printed the bare usage line for a wrong positional count,
  rejected nothing for unknown flags, and crashed (exit 1) on bad JSON. No
  record pins any of these.

- Differences from the frozen wave-55 copy, each with an input that shows it
  (no record holds any of these inputs):
  - a wrong-shape input the rules cannot read: the frozen copy prints part of
    the read-out, then a stack, exit 1; the shared tool prints nothing on
    stdout and one stderr line `REFUSED — could not finish: TypeError: …`,
    exit 2. Input: `probeDecisions.reverted[0].withdrawnPredictions` a string
    (test 14 lists six such inputs). Wrong-shape input that does NOT make a
    rule throw is adjudicated exactly as the frozen copy does (test 3,
    `frozenAccepts`: a plan with no `expected.unmeasuredNow` holds, exit 0).
  - a repeated value flag is refused (exit 2). The frozen copies refused it
    only through their positional count. Input: `--base a --base b`.
  - an empty value (`--base ""`, `--geometry ""`, any value flag) is refused
    (exit 2) with `--X given an empty value`. The frozen copy took an empty
    `--base` literally (base "", so the ORDER guard refused, exit 2); the
    pre-verify shared version read it as absent and used the plan's base
    (exit 0). Input: `score-final.json --wave 55 --base ""`.
  The differential (test 3) feeds neither copy such an input, so it does not
  depend on the old behaviour.

## ORCHESTRATOR REQUESTS

1. `tools/titan/code-paths.txt`: append these two lines in the reader block
   (adjudicate reads a finished run; it is not built into a device run):
   ```
   :(exclude)tools/titan/adjudicate.mjs
   :(exclude)tools/titan/adjudicate-lib.mjs
   ```
2. `tools/titan/README.md`, the shared-tools table, one row:
   `| adjudicate.mjs (+ adjudicate-lib.mjs) | closing-gate rule verdict R1–R5 (+ R6 read-out) from the --movers 0 score of record, the plan and the geometry JSON; exit 0 hold / 1 broke / 2 refused | node tools/titan/adjudicate.mjs <score.json> (--exp <file> \| --wave <NN>) [--base <run>] [--geometry <file>] | replaces wave5{3,4,5}-gate/adjudicate.mjs (frozen, still the record for waves 52–53) |`
3. `tools/titan/fixtures/README.md`, one row:
   `| adjudicate/ | goldens.json (runs [], commits [], the two record digests + argv, the frozen differential oracle's blob); no vendored inputs — the wave-54/55 score, geometry and plan files are read in place |`
4. readout lane: `adjudicate.mjs` exports `run(argv)`; on a wrong-shape input
   it throws a plain error (not a `UsageError`). Call it through
   `runMain` or a catch-all that maps any throw to exit 2.
5. The next wave's plan generator (plan-build lane) should emit
   `adjudicate: node tools/titan/adjudicate.mjs <G>/score-final.json --geometry <G>/geometry-final.json --wave <NN>`.
   This works with no `--base` as long as the plan carries `base`, which
   wave 55's does.

## FOLLOW-UPS

- Wrong-shape plan values that do not throw are not refused (they never were
  by the frozen copy): `lanes.<id>.predictions` given as a string iterates
  its characters as "not a corpus cell" rows; `expected.lost` /
  `unmeasuredNow` / `newlyMeasured` given as strings become sets of
  characters. Refusing them needs per-shape checks, which this round removed
  in favour of the catch-all (they refused inputs the frozen copy read and
  their branches were not all pinned). The plan generator writes lists; a
  schema check belongs to plan-build.

Each of the following was left unfixed because fixing it would break byte identity
with a record, or because it is out of v1:

- R4 floor semantics: `cur >= floor` is also required when `to` is a fail
  verdict, so a gating P→f prediction reads its floor as a minimum. The
  CONTRACT names this as a follow-up.
- R5 duplicate count: `must-not-move cells N` counts a cell once for each
  list that names it (lane list, complement, probe-revert hold). The
  CONTRACT names this as a follow-up.
- docs/BACKLOG.md:755-760 header wording: the wave-55 header named
  `hyphenate-character.geometry.py`, but the code reads `RC.script`. The
  shared header no longer names a script. The BACKLOG wording itself is an
  orchestrator or docs edit.
- R5 strictness in floating point: a move printed as 0.002 (for example
  0.97 → 0.972) is 0.0020000000000000018 in binary, so it counts as MOVED.
  "Within 0.002" really means "below 0.002 plus float noise". Test 8 pins
  this. A fix (compare at the records' 4-decimal precision) would change
  verdicts.
- R6 suffix match (`c.test.endsWith(t)`) could over-match short entries in
  `degenerateByConstruction`. Today every entry is a full path. Left as is.
- Label text that says "this wave" ("never written as a fix this wave") is
  kept word for word.
- Operator hints that name the per-wave script `geometry-gate.py` (the shared
  gate is `geometry/gate.py`): the GEOMETRY PAIR refusal ("… is
  geometry-gate.py <run> --base <base> …") and the R6 "no --geometry JSON
  (geometry-gate.py <run> --base <base> --json …)" reason. Both lines are in
  the wave-54/55 records and the frozen copy's output, so they stay verbatim.
  Rewording them to `geometry/gate.py` needs a `--format` switch or a new
  record.
- The NOT A --movers 0 RECORD refusal names "the --movers 0.005 JSON … (scoreReadout /
  corpusSnapshotSource)": wave-55 plan-key names and the wave-55 threshold,
  kept verbatim for the same reason.
- Wave-53 `--compat` / `--allow-thresholded` and the wave-52 `calib` mode
  are out of scope. The frozen copies are the record.
- Sibling logic (withdrawn → must-not-move, the complement) is duplicated in
  probe-readout and control-check. Sharing it is for after stage 1.

## SKEPTIC ROUND

Findings from `skeptic.md`, each reproduced first on the pre-round files
(digests e8f09e45… / f4eaff84… / aa94b206…, matching this note), then fixed
and re-proven. After the round: 18/18 in both environments, G1 and G2 cmp
IDENTICAL (appended to `goldens-proof.txt`), every new or changed test failed
under a mutant (MUTATIONS), no `!!` line in the ignored-files check.

- S1 fixed — repro gave exit 0 on all five argv (three printed "R1–R5 hold"). `run()` now refuses any value flag given more than once ("--exp given more than once", exit 2); the five repros exit 2. Test 12 has the five cases; mutant S1 fails it.
- S2 fixed — repro: exit 1 + "Error: write EPIPE" piped to `head -1`. main() now prints with console.log / console.error like the frozen copy (same bytes); piped: exit 0, 0 bytes of stderr. New test 15; mutant S2 fails it. G1/G2 still IDENTICAL.
- S3 fixed — repro: TypeError, exit 1. isCorpusCell now does `String(name)` (the coercion the frozen regex did); the repro prints "  L  undefined: f → P (not a corpus cell — read elsewhere)" and holds, as the frozen copy does. G3 gained the case; mutant S3 fails test 3.
- S4 fixed — repro: TypeError at adjudicate-lib.mjs:107, exit 1. New lib shape checks, called by the CLI: the repro now gives exit 2 "REFUSED — tools/titan/results/wave55-gate/geometry-final.json is not an expectations.json plan: expected is missing". Every listed shape is covered in test 14; four CLI cases in test 12; listed under DEVIATIONS.
- S5 fixed — all eight mutants re-run on the old tests gave pass 16 / fail 0 (confirmed); new cases in tests 5, 7, 8, 9, 10 make each one fail (S5a–S5h above).
- S6 fixed — the library now imports `PLATFORMS` and `revertedDecisions` from gate-common.mjs; test 18 allows exactly that import line; mutant S6 fails it. G1/G2/G3 unchanged.
- S7 fixed (note) — confirmed: the grep on the note found nothing. The text stays verbatim (it is in the wave-54/55 records and the frozen copy's output), and the geometry-gate.py hints plus the scoreReadout / corpusSnapshotSource wording are now under FOLLOW-UPS.


## VERIFY ROUND

Items from `verify.md` (second reviewer), each reproduced first on the files
at the skeptic-round digests (cf3b2e2c… / 4678a674… / 5029ce4d…, which matched
this note; 18/18 green before any edit). After the round: 18/18 in both
environments (`# tests 18` = `# tests 18`), G1 and G2 cmp IDENTICAL (appended
to `goldens-proof.txt`), G3 green with 14 cases, no `!!` line, no tracked file
modified, forward-use grep 8 comment-only hits.

- N1 fixed (class) — reproduced as written on current files: both repros already exit 2 with one line (`REFUSED — could not finish: TypeError: … (exit 2; TITAN_DEBUG=1 prints the stack)`) because runMain now catches every synchronous throw; adjudicate's whole path is synchronous and prints only after run() returns, so stdout stays empty. Closed the class, not the shapes: test 14 pins exit 2 + one stderr line + empty stdout for six wrong-shape inputs (incl. both N1 repros); V7 (catch-all bypassed) and V8 (partial stdout) fail it.
- N2 fixed — reproduced (frozen exit 0 "R1–R5 hold", shared exit 2 "expected.unmeasuredNow is not a list"). Deleted scoreShapeError / planShapeError / geometryShapeError and the three CLI calls (the catch-all makes them redundant for the exit code); the shared tool now refuses nothing the frozen copy adjudicates. New differential case `frozenAccepts` (test 3) pins that; V9/V10 (a shape refusal re-added) fail it. DEVIATIONS rewritten with the inputs; lib comment corrected. The non-throwing wrong shapes the checks used to refuse are under FOLLOW-UPS.
- N3 fixed — all five mutants confirmed surviving on the old tests; new cases: prev-side-only --movers 0 count (test 10, kills V1), gained / unmeasuredNow / newlyMeasured cells inside the tolerance (test 8, kill V2–V4; the gained cell is 0.9495 → 0.9505 so the tolerance cannot catch it), a gating row with no floor (test 7 and the differential, kills V5). TESTS item 10 now says what is tested.
- N4 fixed (note) — forward-use hits now cited as adjudicate.mjs:12,18,21-24 and adjudicate-lib.mjs:29,42 (re-run after the edits), enforced by test 17.
- N5 fixed — reproduced (exit 0, "R1–R5 hold"). One line in run() refuses an empty value for ANY value flag (`--X given an empty value`, exit 2), which also closes the same silent drop for `--geometry ""`. Two cases in test 12; V6 fails it. No recorded output changes (no record passes an empty value); listed under DEVIATIONS.

STATUS: COMPLETE (verify round)


## ROUND 4

Items from `cross/verdict-integrity.md` (whole-toolkit review). Resumed from
the verify-round files (digests 7b7ee21b… / 7cd598f7… / cf8ee521…, matching
the FILES block of that round: no unrestored mutation). Both items reproduced
first on those files with a synthetic record in a mktemp dir.

- S2 (adjudicate side) fixed — repro: a `prev → prev` --movers 0 record with a floorless plan printed `ADJUDICATION: R1–R5 hold`, exit 0. The library now refuses a record whose prev and cur are the same canonical run id: `SAME RUN: this record is score-gate.mjs <prev> → <cur>, a run scored against itself; every Δ is zero by construction, so it judged nothing. Adjudicate the closing run against the base. Refusing.` (exit 2, one stderr line, empty stdout). It sits AFTER ORDER, so every record the frozen copy refused with ORDER keeps its ORDER line. Class closed: (a) one side spelled as a path (`synth-open` vs `tools/titan/runs/synth-open/`) is the same run (runId); (b) two different ids that are one run dir (a link alias, a letter-case spelling on a case-insensitive volume) are refused by the CLI when both resolve through gate-common resolveRun to the same device + inode (`sameRunDir` in adjudicate.mjs; when either id resolves nowhere, e.g. on CI, nothing is decided there). Tests: guards (10), CLI usage (12, incl. a temp runs root with an alias link passed as TITAN_RUNS_ROOT in an explicit env), differential (3, pins frozen exit 0 / shared exit 2). Mutants M1 (reviewer's: guard removed), M5, M6, M8, M11 each fail a test.
- S4 (adjudicate side) fixed — repro: a geometry record naming the run by absolute path gave `GEOMETRY PAIR: … is geometry-gate.py /…/runs/synth-final --base prev; …`, exit 2, against the matching score record. The GEOMETRY PAIR guard now compares canonical run ids (`runId`: the last path segment after folding "", "." and ".."; a value with no last segment — "", "/", ".." — or a non-string is returned unchanged and matches no id), for both run and base. A truly different run is still refused, by id or by path (`/abs/tools/titan/runs/synth-bad`, `/abs/synth-final/sections`, a base of `/abs/runs/other-open`, "", "/" — all exit 2 with the unchanged GEOMETRY PAIR line, which still prints the record's value as written). A path-named geometry row also retires an R6 cell. Siblings fixed in the same pass: ORDER (`--base tools/titan/runs/synth-open/` with no plan base is the record's prev) and chooseBase (a --base by path agrees with the plan's id; a different run by path still contradicts). Mutants M2 (reviewer's: raw-string compare), M3, M4, M7, M9, M10 each fail a test (M10 survived the first pass; the ORDER-by-path assertion was added and it fails now).

Mutations: 12 mutants (M0 control + M1–M11) on a `cp -cR` mirror of tools/titan under mktemp, environment 2; every restore sha256-checked (lib 1fd2fe3e…, CLI d9c425e6…). Transcript: `mutations-r4.txt` beside this note.

New DOCUMENTED DIFFERENCES from the frozen wave-55 copy (pinned in test 3's `documented` block, which asserts both exits):
- A score record of a run against itself (input: `makeScore({ cur: 'synth-open' })`, plan with no floor, `--base synth-open`): frozen exit 0 `ADJUDICATION: R1–R5 hold`; shared exit 2 `SAME RUN: …`.
- A geometry record naming the same run by path (input: `{ run: '/abs/tools/titan/runs/synth-final', base: 'synth-open', rows: [] }` beside the synth-open → synth-final record): frozen exit 2 `GEOMETRY PAIR`; shared adjudicates (exit 0).
- `--base` given as a path to the record's prev run (no plan base, or a plan base with the same id): frozen exit 2 (ORDER, or the contradiction refusal); shared adjudicates.
- A record whose prev and cur are different ids of ONE run dir that both resolve on this machine: frozen adjudicates; shared exit 2 `SAME RUN`.
No differential case depended on the old behaviour: the 14 G3 cases are unchanged and still byte-equal; none uses a self record, a path-named run or a link alias.

Tests (18 in every environment):
- env 1 (local inputs, TITAN_RUNS_ROOT/TITAN_TREE_ROOT = CAMP): `# tests 18 # pass 18 # fail 0 # skipped 0`
- env 2 (CI-like, TITAN_PYTHON=/nonexistent): `# tests 18 # pass 18 # fail 0 # skipped 0`
- env 3 (camp-sim.sh): `# tests 18 # pass 18 # fail 0 # skipped 0`
This lane runs no Python, so no TITAN_PYTHON=/usr/bin/python3 run applies.

Callers in environment 2 (`grep -l adjudicate tools/titan/*.test.mjs`): readout.test.mjs 35 tests 0 fail, plan.test.mjs 10 tests 0 fail, corpus-snapshot.test.mjs 17 tests 0 fail (skips are their own local-run goldens). A first combined run showed 2 failures in readout.test.mjs while the readout lane was editing its files (mtimes 20:45–20:47); re-run green with no change of mine. Readout passes `--base {pre}`: a path-form pre that matches the plan's base is now accepted rather than contradicted.

Goldens: G1 (wave-55) and G2 (wave-54) re-run with cwd = a mktemp dir — cmp IDENTICAL, sha256 44c6a944…dbfa and f1ffbdfd…454c, exit 0, empty stderr. Ignored-files check: no `!!` line. `git status --short | grep -v '^?? tools/titan'`: empty. Forward-use grep: 8 hits, all comment lines (adjudicate.mjs:12,18,21-24; adjudicate-lib.mjs:29,44).

FOLLOW-UPS (round 4): a link alias whose ids resolve on neither this tree nor TITAN_RUNS_ROOT is not detected (the CLI has no --runs-root; records carry ids only); two different run dirs that share a basename (`/a/runs/x` vs `/b/runs/x`) cannot be told apart from records that hold ids only — the geometry lane records the canonical id, as score-gate does.

STATUS: COMPLETE
