# probe-readout lane note

Lane `probe-readout`. Built 2026-12-18 in W (HEAD 919db670), node v22.21.0.
Source: `tools/titan/results/wave55-plan/probe-readout.mjs`, git blob
`d341ae46c85594e6faa4ed02bc3abfe782f131c7`. That copy was not edited, moved or
run in place. The differential test runs a COPY of it under `os.tmpdir()`, and
`git status -- tools/titan/results/wave5*` is empty.

## FILES

| file | sha256 |
|---|---|
| `tools/titan/probe-readout.mjs` (CLI, 61 lines) | `a0b277eb81b95de7ef10b21ac24460325208350a15c77a49c6d6a5584dfeafce` |
| `tools/titan/probe-readout-lib.mjs` (pure engine, 294 lines) | `799dde92d3ce9c5fc464617a44b5099d101b9be717ded79c929d50af85f567a9` |
| `tools/titan/probe-readout.test.mjs` (24 tests, 415 lines) | `26df0a7b67fec2f8dac918b77c3c74e73971f78c7314319564d8a2c6180d1747` |
| `tools/titan/fixtures/probe-readout/goldens.json` | `09f8315c90737a4a6e4c97f6bf39243fdd4a2d2e9e80a30c7d7d7a58216d6224` |
| `tools/titan/fixtures/probe-readout/README.md` | `5e9c5e4e62bc88a22d812b2a90eec395f36a929af0f264736df1298f070a1828` |

Files kept beside this note: `goldens-run.txt` (the golden commands I ran by hand,
with their `cmp` / `diff` output) and `mutations.txt` (the mutation transcript).
Fixtures total 8 KB.

Ignored-files check (`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`):
empty (no output); re-run after the skeptic round and after the verify round, still empty. `git status --short -- 'tools/titan/results/wave5*'` is empty.

## CLI

```
node tools/titan/probe-readout.mjs <score.json> (--exp <expectations.json> | --wave <NN>) [--base <run-id>]
     [--stage1] [--sections a,b] [--lanes L1,L2] [--may-move-owner <lane>:<unit>]
```

- `<score.json>`: the output of `score-gate.mjs <base> <probe> --movers 0 --json <file>`.
- Plan: exactly one of `--exp` / `--wave` (`planPathFromArgs`). There is no default.
- `--base`: an explicit value wins. Otherwise the plan's `base` is used. With neither, the tool refuses (exit 2). There is no literal run id.
- May-move owner: the plan's optional `mayMoveOwner: {lane, unit}` is read first, then `--may-move-owner`.
  - A plan that has a may-move class (any `unionMayMoveCaptures` stem) and no owner is refused.
  - A flag that disagrees with the plan key is refused.
  - An owner lane the plan does not have is refused.
  - The printed short label (wave 55: "L6") is the owner lane id up to its first `-`. Without an owner, the label is plain `may-move` / `the 0.002 band`.
- `--stage1`, `--sections`, `--lanes`: same meaning as in the wave-55 copy.
- Exit codes:
  - 0: holds.
  - 1: a rule fired.
  - 2: refused. Causes: a usage error, a flag without its value, a flag given more than once, an unknown option, an empty `--sections` entry, SELF (a record of a run against itself, round 4), ORDER, NOT A --movers 0 RECORD, UNKNOWN --lanes, no base, a missing owner, an owner lane or unit the plan lacks, a malformed record (`checkRecord`: a missing cell list, totals, sections or missingSections, or a cell without string `test` and `sec`), a plan shape that would be MISREAD without crashing (`checkPlan`: not an object, no lanes object, a non-object lane / revertUnits / unit, non-object captures or a non-array captures list, non-array predictions or a row without a string cell, a malformed unionMayMoveCaptures, a look without string cell/run/picture/why, a FIRING prediction row without `units`), a plan with no `<run>.sections`, or an empty `<run>.sections` with no `--sections`.
  - 2 also for ANY other error that stops the read (a plan shape that crashes, e.g. a string mustNotMove or a null in probeDecisions.reverted): gate-common `runMain` prints one `REFUSED — could not finish: <Error>: <message> (exit 2; TITAN_DEBUG=1 prints the stack)` line. Never exit 1, never a bare stack.
  - 3: incomplete read.
- It writes nothing. Output goes to stdout; refusals go to stderr.
- Library: `readProbe(score, exp, {base, stage1, sections, lanes, owner})` returns `{out, err, exitCode, fired, named, missing, unmeasured}`. Also exported: `resolveOwner`, `parseOwner`, `checkPlan`, `checkSectionsOpt`, `BAND`. A wrong-shaped input may throw a non-UsageError: a caller other than the CLI must run it under `runMain` (or the same catch-all) so every throw is exit 2.

## GOLDENS

| record | command (W cwd) | result | CI | local inputs / last green |
|---|---|---|---|---|
| `wave55-gate/final/probe-readout.txt` | `node tools/titan/probe-readout.mjs tools/titan/results/wave55-gate/score-final.json --wave 55 --may-move-owner L6-android-paint-order:U2` | IDENTICAL (cmp, 10381 B, exit 0) | yes | tracked only; 2026-12-18 |
| same record, from runs | in-test: `score-gate.mjs` `loadRun`/`diffRuns(wave55-open, wave55-final, moverThreshold 0)`. The JSON must equal the tracked `score-final.json` byte for byte; reading it then gives the record | IDENTICAL (score JSON 887501 B, and the read-out) | no (skips: no runs) | runs `wave55-open`, `wave55-final` (CAMP via TITAN_RUNS_ROOT); 2026-12-18 |
| `wave55-gate/stage1/wave55-pre/probe-readout.txt` | `… score-stage1.json --exp <git show 55dd4cd9:tools/titan/results/wave55-plan/expectations.json> --sections css-counter-styles,…,selectors --may-move-owner L6-android-paint-order:U2` | IDENTICAL (14005 B, exit 1) | no (local-history) | commit `55dd4cd93b902142f87e3555e7f5706ce775d18d`; 2026-12-18 |
| `wave55-gate/stage1/wave55-pre/regen/probe-readout.txt` | same, plan `git show 00201165:…` | IDENTICAL (10693 B, exit 1). Also identical with plan@821eb727 (checked by hand, not pinned) | no (local-history) | commit `0020116540e8c8af18538d03b6db58ca4b9458b1`; 2026-12-18 |
| `wave55-gate/stage2/wave55-probe/probe-readout.txt` | `… score-stage2.json --exp <plan@00201165> --sections <the 26 probeRun sections> --may-move-owner …` | IDENTICAL (10154 B, exit 1) | no (local-history) | commit `00201165…`; 2026-12-18 |
| `wave54-gate/final/probe-readout.txt` | `… wave54-gate/score-final.json --wave 54 --base wave54-open` | PROJECTION(wave54-labels), exit 0 | yes | tracked only; 2026-12-18 |
| `wave54-gate/stage2/probe-readout.restated.txt` | `… wave54-gate/stage2/score-probe.json --wave 54 --base wave54-open` | PROJECTION(wave54-labels), exit 1, 11 leak signals | yes | tracked only; 2026-12-18 |
| synthetic (10 argument sets) | the frozen `wave55-plan/probe-readout.mjs` copied to a tmp mirror and run with `--exp <synthetic plan> --base synth-open [...]`, against the shared CLI with `--exp <same plan> --may-move-owner L6-android-paint-order:U2 [...]`. The sets cover holds, rule 1, `--lanes`, may-move beyond, complement leak + `--stage1`, MISSING, stray NOTE, ORDER, NOT A --movers 0, UNKNOWN --lanes | DIFFERENTIAL(frozen blob d341ae46c85594e6faa4ed02bc3abfe782f131c7, synthetic inputs): stdout, stderr and exit equal | yes | none |

Projection `wave54-labels` (defined in `proj54()` in the test; applied to both sides):
- It drops the non-carrier header line. Wave 54 prints `leak signals (score side of rule 5) — …`; wave 55 prints `non-carrier cells — …`.
- It reduces the count line to `N non-carrier cells read (M must-not-move lines); K leak signal(s)`. This drops wave 55's `, 0 may-move of which 0 moved within the band`.
- It maps `recorded for another stage` to `recorded for another lane`.
- It cuts the PROBE "fired" line after `revert the named units`. Wave 55 adds `; may-move: look first`.

Why: wave 54's reader had no may-move class and a different label table. The contract's v1 scope rules out a `--format wave54`. On the two pinned records, verdicts, exit codes and every per-cell line are equal (see `goldens-run.txt`: 3 or 4 changed lines per record, all label lines). That equality is a claim about these two records only: on other inputs wave 54 has a fifth label the projection does not map, `MISSING probed sections` (wave 55: `MISSING listed sections`), e.g. on wave 54's own `stage1/score-pre.json` read without `--sections` (skeptic S3; FOLLOW-UPS). The LEAK one-side tail, the other difference the skeptic found, is fixed (S3 below).

Records not reproduced, and why:
- `wave54-gate/stage1/probe-readout.txt` and `wave54-gate/stage2/probe-readout.txt`: they need plan@075059e8, and wave 54's `--stage1` implied `--lanes L1,L2`. Not built; the frozen per-wave copy is the record.
- `wave55-gate/final/probe-readout.looks-proof.txt`: the filter command was never recorded. Out of scope per the scope note.
- `wave54-plan/fix-r2/*`: the inputs were not retained. Out of scope.

## TESTS

24 top-level tests, a static list:
- 1 CLI symlink launch.
- 3 committed-record goldens (CI).
- 3 local-history goldens.
- 1 local-run golden.
- 1 differential (CI).
- 14 unit tests (the earlier "14" was a miscount of 13; the verify round added the catch-all test): guards (record and plan shapes, one part at a time), usage, catch-all (crashing plan shapes → one line, exit 2), rule 1, rule 2, down-preregistered, rule 3, sections, non-carrier classes, may-move beyond, probe decisions, owner, base, and forward use end to end (a wave-97 plan by `--exp`; also writes nothing; `--wave 97` refused).
- 1 no-wave-literal grep.

- With local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/probe-readout.test.mjs`):
  `# tests 24  # pass 24  # fail 0  # skipped 0` (verify round; was 23/23)
- Without (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test …`):
  `# tests 24  # pass 23  # fail 0  # skipped 1` (verify round; was 23/22/1). The local-run golden skips. The 3 local-history goldens still run here, because W's object store has the commits.
- On a CI-like copy (`git archive HEAD tools/titan` + this lane's files, no `.git`): verify round, without local env `# tests 24 # pass 20 # fail 0 # skipped 4` (3 local-history goldens skip through `gitCommitOrSkip`, the local-run golden skips); with `TITAN_RUNS_ROOT` set `# pass 21 # skipped 3` (the mutation baseline).
- No Python. No interpreter is used, and 0 Python tests.

## MUTATIONS

Test numbers in the build and skeptic rounds below are the 23-test order; the verify round inserted the catch-all test as test 12, so those numbers from 12 up are one lower than today's.

Protocol: `cp` → sha256 → edit → run the whole file → `cp` back → sha256 verify. Each line gives the mutation and the test(s) it targets; every one was KILLED. All restored digests matched (lib `84e4b0b64cbc…`, cli `91c417cd271b…`). The full transcript is in `mutations.txt`. Test numbers are the file's order.

1. Main guard replaced by the bare `argv[1] === pathname` test. Test 1 failed.
2. May-move label taken from 2 lane-id segments. Test 2 (w55 final) failed.
3. `recorded for another lane` changed to `recorded for other lanes`. Tests 3 and 4 (the w54 projections) failed.
4. LEAK tail `bisect by commit` changed to `bisect`. Test 4 failed.
5. Header tag `, --sections` changed to `, sections`. Tests 5, 6, 7 failed.
6. `probeDecisions.reverted` ignored. Tests 6 and 7 failed.
7. (covered by mutations 5 and 6.)
8. `show()` prints `p` for a pass on the base side. Test 8 (local-run) failed.
9. NOTE tail `read anyway` changed to `read`. Test 9 (differential) failed.
10. ORDER guard disabled. Test 10 failed.
11. Unknown-option refusal disabled. Test 11 failed.
12. Rule 1 ignores `--lanes`. Test 12 failed.
13. Rule-2 bar changed to -0.0025. Test 13 failed.
14. Down-preregistered bar disabled (the readers-selfcheck C8 analogue). Test 14 failed.
15. Rule-3 floor relaxed by 0.01. Test 15 failed.
16. Missing sections never detected. Test 16 failed.
17. May-move class removed (the C9 analogue). Test 17 failed.
18. May-move band widened to 0.01. Test 18 failed.
19. A reverted unit still carries its cells. Test 19 failed.
20. Plan-vs-flag owner disagreement accepted. Test 20 failed.
21. The plan's base wins over `--base`. Test 21 failed.
22. The plan's `mayMoveOwner` ignored. Test 22 failed.
23. A wave literal on a code line. Test 23 failed.

Skeptic round (2026-12-18). Mutations made on a CI-like mirror COPY (`git archive HEAD tools/titan` + this lane's files under `mktemp -d`); the W files were never edited, so no restore digests apply (W digests after the round are in FILES). Every one KILLED; transcript appended to `mutations.txt`. Mirror baseline: 19 pass, 0 fail, 4 skipped.

- M1 (S1) repeated-flag refusal disabled → test 11 failed.
- M2 (S2) exit 3 on an unmeasured row dropped (`missing.length || unmeasured` → `missing.length`) → test 16 failed.
- M3 (S2) rule-2 bar made exclusive (`d <= bar` → `d < bar`) → test 13 failed.
- M4 (S2) rule 1 ignores the read sections → test 12 failed.
- M5 (S2) "ok" line threshold `>= BAND` → `> BAND` → test 13 failed.
- M6 (S3) one-side tail on every non-must-not-move leak (the old behaviour) → test 17 failed.
- M7 (S4) `checkPlan` skipped in `resolveOwner` (the null-plan path) → tests 10 and 11 failed.
- M8 (S4) a null lane accepted → test 10 failed.
- M9 (S4) look shape unchecked → test 10 failed.
- M10 (S4) a firing row without `units` accepted → test 10 failed.
- M11 (S5) owner unit unchecked → tests 11 and 20 failed.
- M12 (S6) empty sections list accepted → test 11 failed.
- Re-run of the earlier mutations for the tests that gained assertions: #10 (tests 9, 10, 21), #11 (11), #12 (9, 12), #13 (9, 13), #16 (9, 16), #20 (20) — all still killed.

Verify round (2026-12-18). Mutants applied to a CI-like mirror COPY under `mktemp -d` by a runner that restores each file and checks its sha256 (all "restored ok"); the W files were never mutated. Mirror baseline: 21 pass, 0 fail, 3 skipped; every mutant below KILLED (failing test numbers in brackets; transcript appended to `mutations.txt`).

- V1 (N2) S3 tail without the `c.cur == null` half → [18].
- V2–V12 (N2) checkPlan, one check or sub-condition removed at a time: revertUnits type [10]; absent-revertUnits allowance [10]; unit object [10]; captures whole [10], its `!isObj` part [10], its every-array part [10]; absent-captures allowance [23]; predictions whole [10], its Array part [10], its string-cell part [10]; absent-predictions allowance [10, 23].
- V13–V17 unionMayMoveCaptures whole [10], `!isObj` part [10], every part [10], the `s == null` allowance [10]; no-lanes refusal [10]; lane object [10]; plan object [10, 11].
- V18–V21 looks: `cell` dropped [10]; `why` dropped [10]; Array part [10]; absent-looks allowance [3, 4, 10].
- V22 (N2) S6 guard made unconditional (`!sectionsOpt &&` removed) → [11].
- V23–V25 (N2) repeated-flag refusal exempting `--lanes`, `--exp`, `--wave` → [11] each.
- V26–V32 checkRecord: lists [10]; totals [10]; sections [10]; missingSections [10]; the new cell check whole [10], its `sec` part [10], its `test` part [10].
- V33 (N1) the CLI's `runMain` bypassed (`process.exitCode = main(argv)`) → [1, 11, 12, 22, 23].
- V34 firing-row `units` guard off → [10].

## DEVIATIONS FROM CONTRACT

- None that break a rule.
- §3 says wave-55 wording by default. It is kept, except where the owner-derived label needs it:
  - When a plan has no may-move class and no owner, the header and count line print `may-move` without a lane prefix.
  - The band text then reads `the 0.002 band` instead of `L6's 0.002 band`.
  - Wave 54's plan is such a plan, so this shows in its projection; no record pins the line.
- The source used `'wave55-open'` and `L6-android-paint-order U2` as defaults. Those defaults are gone, per §2 Parameters.
- Skeptic round: four behaviours now differ from the frozen wave-55 copy on inputs no record pins. (a) The LEAK tail `(scored on one side only)` is printed only when one side has no score; the source printed it on every non-must-not-move leak, movers included (wave 54 printed no tail there, so this also brings wave 54 closer). (b) A malformed plan, an owner unit the owner lane lacks, and an empty `<run>.sections` with no `--sections` are refused (exit 2); the source crashed (exit 1) or read nothing and printed "hold" (exit 0). (c) A repeated flag is refused with the shared REFUSED line, where the source printed only its usage line (both exit 2). All 5 wave-55 records stay IDENTICAL and the 10-case differential is unchanged (none of its cases reaches these paths).
- Verify round: (d) a score cell without a string `test` or `sec` is refused (exit 2, `not a score-gate.mjs --json record (… a cell without string test and sec)`). Input that shows it: `score-final.json` with `movers[0].sec` deleted — the frozen copy skips that cell silently (a lost carrier there would vanish and the read could print "hold"); with `test` deleted the frozen copy crashes (exit 1). Every tracked wave-5x score record (31 files; the one exception is the synthetic `wave54-plan/skeptic-r1/synth-score.json`, not a score-gate output) has both keys on every cell. (e) Every other wrong shape — e.g. `probeDecisions.reverted: [null]`, a string `mustNotMove`, `ringFenced.cells: 5`, a non-string capture stem — is exit 2 with one `REFUSED — could not finish: TypeError: …` line (the frozen copy: TypeError stack, exit 1). Two checkPlan checks of the skeptic round (non-array `revertOrder`, non-array `mustNotMove`) were removed as redundant with that catch-all (those shapes only crash); their refusal text changes from `malformed plan: …` to the catch-all line, exit 2 both ways. The differential test reaches none of these inputs.
- Round 4: (f) a score record of a run against itself (`prev` = `cur`, letter case ignored) is refused, `SELF: …`, exit 2, and a record without non-empty string `prev` / `cur` is a named checkRecord refusal (exit 2). Input that shows it: any score record with `cur` set to `prev` and a plan whose floors it meets (the test's `mkScore(HOLD, { cur: 'synth-open' })`) — the frozen copy prints "hold", exit 0. No record or differential case is a self record; goldens unchanged.

## ORCHESTRATOR REQUESTS

- `tools/titan/README.md` row: `probe-readout.mjs` (+ `probe-readout-lib.mjs`): "plan revert rules 1/2/3 + must-not-move read off one `score-gate.mjs --movers 0 --json` record. `node tools/titan/probe-readout.mjs <score.json> --exp <plan> | --wave <NN> [--base <id>] [--stage1] [--sections a,b] [--lanes L1,L2] [--may-move-owner <lane>:<unit>]`. Exit 0 holds / 1 fired / 2 refused / 3 incomplete. Replaces `results/wave5{4,5}-plan/probe-readout.mjs`."
- `tools/titan/fixtures/README.md` row: `probe-readout/` holds `goldens.json` (the golden table; runs `wave55-open`, `wave55-final`; plan commits `55dd4cd9`, `00201165`). Nothing is vendored; the inputs are tracked per-wave records read in place.
- `code-paths.txt`: no change needed. The reader is not device-built code, and no file of this lane sits under a pathspec device runs build from. If the file lists `tools/titan/` broadly, add exclude lines `:(exclude)tools/titan/probe-readout.mjs`, `:(exclude)tools/titan/probe-readout-lib.mjs`, `:(exclude)tools/titan/probe-readout.test.mjs`.
- plan-build / readout lanes: the pre-registered command for the stage probes becomes `node tools/titan/probe-readout.mjs <score> --wave <NN> --sections … [--may-move-owner <lane>:<unit>]`. Future plans may emit `mayMoveOwner: {lane, unit}` instead (an optional key, read when present).
- Doc test-count stamps: this file adds 24 tests (was 23 before the verify round) to the `tools/titan/*.test.mjs` count.

## FOLLOW-UPS

- The fixed text "L6" no longer carries the wave-55 name: it comes from the owner lane. Remaining fixed text: "PLAN §10"-style prose comes from the plan's `looks[].why`, not the tool. Nothing left to lift there.
- The band (0.002) is a module constant (`BAND`), not a plan key or flag. Lifting it would need a new optional key; no plan has needed it.
- Wave-54 wording (`--format wave54`) and the wave-54 stage-1/stage-2 records (plan@075059e8) are not reproduced. The frozen wave-54 copy is the record.
- Inferred, not exercised: `stemOf()` assumes `.html` tests with the `wpt__` prefix, so a `.xht` / `.svg` may-move stem would never match. This is the source's behaviour, kept for byte identity.
- Wave-54 label `MISSING probed sections` (wave 55: `MISSING listed sections`) is not mapped by `proj54`. No pinned wave-54 record has a missing section, so neither projection golden reaches it; the wave-54 records that would (stage 1 / stage 2 with plan@075059e8) are not reproduced anyway. Left as is; a `--format wave54` remains out of scope.
- `probe-readout.test.mjs` is 415 lines against the 300-line target (verify note). The contract gives this lane ONE top-level test file and a test in a subfolder never runs; splitting would need a second top-level test file this lane does not own, or test code under `fixtures/`. Left as is; the orchestrator may grant a second test file.
- The wave-55 plan's pre-registered `readOut.floors` strings name the old per-wave path and `--stage1`, which the stage-1 read did not actually use. The goldens use the commands as they actually ran. Regenerating those plan strings is plan-build's business.

## SKEPTIC ROUND

Reviewer findings in `skeptic.md` (same folder). Each was reproduced first, on the pre-round files (digests `91c417cd…` / `84e4b0b6…`), then fixed and re-checked with the reviewer's own commands.

- S1 fixed — repeated value or bare flag now refused: `--sections css-backgrounds --sections css-flexbox` → `REFUSED — --sections given more than once: only the first would be read`, exit 2 (was: 1 section read, "hold", exit 0); same for `--base x --base y`. Pinned in test 11 (four repeated-flag cases); mutation M1 killed.
- S2 fixed — four new pins: exit 3 for an unmeasured non-gating row with nothing fired and nothing missing (test 16), rule 2 exactly at the bar `Δ-0.002` fires (test 13, title corrected), the "ok" line from `|Δ| = 0.002` up and not at 0.0019 (test 13), a lost carrier outside `--sections` is not decided (test 12). The reviewer's three mutants plus the ok-threshold mutant are killed (M2–M5).
- S3 fixed — the tail is printed only when `prev` or `cur` is null: the reviewer's repro (`score-final.json --wave 54 --base wave55-open | grep -c '[movers] (scored on one side only)'`) now prints 0 (was 16). No record contains the tail on a mover (grep over `results/wave5*`: only the frozen script itself), so all goldens stay as they were. A mirror run of the frozen wave-54 reader vs the shared one under `proj54`, 4 cases (wave55 score-final / wave54 stage1 score-pre × base wave55-open / wave54-open): exits equal in all 4, lines equal in 3, the 4th differs only by `MISSING probed` vs `MISSING listed sections`. The note's equality claim is narrowed to the two pinned records and the fifth label is under FOLLOW-UPS. Pinned in test 17; M6 killed.
- S4 fixed — `checkPlan` (lib) runs in `resolveOwner` and `readProbe`; a firing row without `units` is refused where it fires. Repros: plan `null` → `REFUSED — the plan is not a JSON object`, exit 2; looks without `why` → `REFUSED — malformed plan: probeDecisions.looks (…)`, exit 2. Null lane and unit-less firing row pinned in test 10. Checked that every wave-55 plan used (55dd4cd9, 00201165, 821eb727, HEAD) and both wave-54 plans (HEAD, 075059e8) pass `checkPlan`'s checks, so no key wave 54/55 lacks becomes required. M7–M10 killed.
- S5 fixed — `--may-move-owner L6-android-paint-order:NOPE` → `REFUSED — may-move owner unit NOPE is not a revert unit of lane L6-android-paint-order (U1, U2, U3)`, exit 2; the plan key path is checked the same way. Pinned in tests 11 and 20; M11 killed.
- S6 fixed — `probeRun.sections: []` → `REFUSED — the plan's probeRun.sections is empty and no --sections was given: nothing would be read`, exit 2 (was "hold", exit 0). Pinned in test 11; M12 killed.

After the round: `# tests 23` in both environments (with local inputs 23 pass / 0 skipped; without 22 pass / 1 skipped); all 5 wave-55 records IDENTICAL by `cmp` (plus the 821eb727 plan by hand), the two wave-54 projections unchanged (6 and 8 changed label lines, see `goldens-run.txt`), the local-run golden green on wave55-open / wave55-final; ignored-files check empty; tool code has no wave literal on a code line.

## VERIFY ROUND

Second reviewer's findings in `verify.md` (same folder). Reproduced first on the files at the skeptic-round digests (`19f7f0c4…` / `a32f97f3…` / `8916cd34…`, which matched FILES at the start of this round), then fixed. Approach: close the CLASS. Shapes that crash are left to gate-common `runMain`'s catch-all (exit 2, one line); `checkPlan` keeps only the checks whose absence gives a WRONG VERDICT without a crash, and each of those is pinned by its own row.

- N1 fixed (class closed by runMain, then pinned). Reproduced with the reviewer's command on the unchanged files: already `REFUSED — could not finish: TypeError: (d.mustNotMoveAfter || []).map is not a function (exit 2; …)`, exit 2, empty stdout — runMain changed after the review. The same held for all eight listed shapes (reverted `[null]`, reverted an object, `mustNotMoveComplement.cells` a string, `ringFenced.cells: 5`, a non-string capture stem on a non-reverted unit, a score cell without `test`, a `null` cell): exit 2, one stderr line. New test 12 drives six crashing plan shapes through the CLI and asserts exit 2, empty stdout and exactly one `REFUSED — could not finish: TypeError: …` line; mutant V33 (runMain bypassed) is killed. Lib and CLI headers now say that a malformed plan is named by checkPlan only when it would be misread, and that a library caller must use the same catch-all. A cell without `test` / `sec` is now a named checkRecord refusal (deviation (d)).
- N2 fixed. Every listed mutant now fails a test (V1, V2–V21, V22, V23–V25), plus the sub-conditions and allowances of each kept check and the checkRecord parts (V26–V32), which no earlier test pinned one at a time. Two unpinned checks were DELETED instead of pinned, because the catch-all already makes their shapes exit 2: non-array `revertOrder` and non-array `mustNotMove` (they only ever crash). Classified by running every shape with checkPlan off on a mirror copy: revertUnits / unit / captures / predictions / unionMayMoveCaptures / look-cell shapes give a wrong exit 0 or 1 with no crash (kept, pinned); revertOrder / mustNotMove / predictions-as-object shapes crash (left to the catch-all; predictions stays because a string list or a row without a cell is misread).
- Note "test file 368 lines": now 415. FOLLOW-UP (one test file per lane; a split needs a file this lane does not own).
- Note "score cell without `sec`" (inherited): fixed. checkRecord refuses it (deviation (d)); before this it was skipped and a lost carrier in it could read as "hold". No record changes: every cell of the 31 tracked wave-5x score records has string `test` and `sec`.
- Note "S6 refusal comes before ORDER / --movers 0": no change needed. All three are exit 2; no record pins their order.
- Note "scratch dirs left for the OS": no change needed (reviewer housekeeping, not lane code). This round's scratch is under `$TMPDIR` mktemp dirs and the session scratchpad `pr2/`.

Evidence after the round:
- Tests: with local inputs `# tests 24 # pass 24 # fail 0 # skipped 0`; without (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`) `# tests 24 # pass 23 # fail 0 # skipped 1`; CI-like mirror without env `# tests 24 # pass 20 # skipped 4`.
- Goldens re-run by hand (appended to `goldens-run.txt`): w55-final, w55-stage1, w55-stage1-regen (plans @00201165 and @821eb727), w55-stage2 all IDENTICAL by `cmp` (10381 / 14005 / 10693 / 10693 / 10154 B, exits 0 / 1 / 1 / 1 / 1). w54-final changes only lines 94, 95, 97 and w54-stage2-restated only 94, 106, 108, 110 — the same label lines as before; both projection tests green. Local-run golden green on wave55-open / wave55-final.
- Mutations: 36 mutants on a mirror copy, all KILLED, all restores digest-verified (MUTATIONS, verify round; `mutations.txt`).
- Ignored-files check: empty. `git status --short -- 'tools/titan/results/wave5*'`: empty; no `wave56-*` path in W. Forward-use grep: the only `wave[0-9]{2}` hits in the two tool files are the provenance comment lines (CLI line 9, lib line 8). No `runs/wave<digits>` on a test code line. No fs / process / spawn in the lib.
- Digests: see FILES (CLI `a0b277eb…`, lib `799dde92…`, test `26df0a7b…`; goldens.json and README unchanged).

(verify-round status line superseded by ROUND 4 below)

## ROUND 4

Item from `cross/verdict-integrity.md` S2 (sibling of control-check). Reproduced first on the verify-round files
(lib `799dde92…`, CLI `a0b277eb…`): `score-final.json` relabelled `cur = prev` → `PROBE: rules 1, 2, 3 and the
must-not-move read hold`, exit 0; the test's synthetic HOLD record with `cur = prev` → exit 0.

- S2 (self record) — FIXED. `readProbe` refuses `prev = cur` (exact, or equal ignoring letter case: one folder on the
  campaign's case-insensitive volume) before ORDER: one stderr line `SELF: this record is score-gate.mjs X → X, a run
  scored against itself: every rule would hold having compared nothing. Score the probe run against <base>. Refusing.`,
  exit 2, empty stdout. Real repro: `score-gate.mjs $CAMP/tools/titan/runs/wave55-open <same> --movers 0 --json
  $S/self.json` (output in a mktemp dir) then `probe-readout.mjs $S/self.json --wave 55 --may-move-owner
  L6-android-paint-order:U2` → SELF, exit 2 (the frozen copy on the same record: rules fire on the plan's floors,
  exit 1; with a floorless plan it holds, exit 0). Class closed: a record without non-empty string `prev` / `cur`
  (which ORDER / SELF compare) is a named checkRecord refusal (exit 2) instead of a TypeError or a read; all 31
  tracked wave-5x score records have both as strings and none is a self record. A near name (`synth-open2`) is still
  read (equality, not prefix). Pinned in new test 24.
- Documented exits — CONFIRMED and PINNED. The CLI header `// Exit:` block (the text readout-lib's VERDICT_EXITS /
  readout.test.mjs DOCUMENTED_EXITS read, phrase `3 nothing fired but a listed section is missing` kept verbatim) now
  lists SELF under 2; test 24 parses that block and asserts its codes are exactly `0 1 2 3` with those meanings, then
  drives the CLI to each: HOLD → 0, a lost carrier → 1, a self record → 2 (one stderr line, empty stdout), an
  unmeasured prediction row → 3. The USAGE line itself carries no exit text (unchanged: its bytes are pinned by test 1
  and readout's usage checks); the header block is the documented source.

Documented difference (f), added to DEVIATIONS: a score record whose `prev` equals `cur` (case ignored), or without
string `prev` / `cur`, is refused exit 2; the frozen copy read it (input: any score record with `cur` set to `prev`,
e.g. the test's `mkScore(HOLD, { cur: 'synth-open' })` with a floorless plan → frozen exit 0 "hold"). No differential
case uses a self record (all ten use `cur = synth-probe`), so the differential is unchanged; all goldens unchanged.

Mutants (fresh mirror copies under mktemp -d, files restored and sha256-checked, W never mutated; mirror baseline
21 pass / 0 fail / 4 skipped): R1 SELF guard off (the reviewer's case) → [24]; R2 case-sensitive compare → [24];
R3 prefix compare → [24]; R4 SELF refusal exit 1 → [24]; R5 prev/cur record check removed → [24]; R6 empty string
prev/cur allowed → [24]; R7 exit 3 → 4 → [9, 17, 24]; R8 header documents `4 nothing fired` → [24]; R9 header drops
SELF → [24]. All KILLED.

Tests (25 top-level; was 24):
- local inputs: `# tests 25 # pass 25 # fail 0 # skipped 0`
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 25 # pass 24 # fail 0 # skipped 1` (local-run golden: no runs)
- campaign-like (camp-sim.sh): `# tests 25 # pass 22 # fail 0 # skipped 3` (the 3 local-history goldens: commits not in the depth-1 copy)
- TITAN_PYTHON=/usr/bin/python3: `# tests 25 # pass 24 # skipped 1` (no Python is used by this lane)
- callers in env 2 (`readout.test.mjs`, `plan.test.mjs`): `# tests 50 # pass 38 # fail 0 # skipped 12`.

Goldens re-run by hand, `cmp`: w55-final IDENTICAL (10381 B, exit 0); w55-stage1 @55dd4cd9 IDENTICAL (14005 B, exit 1);
w55-stage1-regen @00201165 and @821eb727 IDENTICAL (10693 B, exit 1); w55-stage2 IDENTICAL (10154 B, exit 1); w54-final
changes only lines 94, 95, 97 and w54-stage2-restated only 94, 106, 108, 110 (the projection's label lines, as before).
Ignored-files check empty; `git status --short | grep -v '^?? tools/titan'` empty; `results/wave5*` untouched; the tool
files hit `wave[0-9]{2}` on comment lines only; no `runs/wave<digits>` on a test code line.

Digests and counts (supersede FILES): `probe-readout.mjs` 61 lines `9bc6eb5f0eb569f035f1a0fe8f8999f624a310b17006502a1f03e60e7f245691`;
`probe-readout-lib.mjs` 300 lines `1afeb9c7491e12e20af5824843d2f29e20024f9872e9b088ab7d3f1bb4111a8f`;
`probe-readout.test.mjs` 25 tests, 450 lines `530c4b238e9b151d4d2ffb00c8555630fc8080138212bb5203f278ca899ca7da`;
goldens.json and fixtures README unchanged. Orchestrator: the doc test-count stamp for this file is now 25.

FOLLOW-UPS (unchanged in substance): the test file is 450 lines against the 300 target (one test file per lane).

STATUS: COMPLETE
