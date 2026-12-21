# probe-readout — second close-out verification

Run 2026-12-18 in W (HEAD 919db670), node v22.21.0, macOS. Everything below was run in this session; nothing
is taken from the note. No lane file and no tracked file was edited. The owned files' sha256 are the note's
FILES values before and after my runs (`probe-readout.mjs` a0b277eb81b9, `probe-readout-lib.mjs`
799dde92d3ce, `probe-readout.test.mjs` 26df0a7b67fe, `goldens.json` 09f8315c9073, fixtures `README.md`
5e9c5e4e62bc). Mutants were applied to a mirror copy under `mktemp -d` (`git archive HEAD tools/titan` plus
the lane and shared files, no `.git`) and each restore was digest-checked. The frozen wave-55 reader was run
only as a copy inside that mirror. Node 24 is not installed on this machine, so nothing here was run on it.

## Verdicts on verify.md

| id | verdict | what I ran and saw |
|---|---|---|
| N1 | fixed | The reviewer's command now prints one line, `REFUSED — could not finish: TypeError: (d.mustNotMoveAfter \|\| []).map is not a function (exit 2; TITAN_DEBUG=1 prints the stack)`, exit 2, stdout 0 B. On the real wave-55 plan and `score-final.json`: `reverted: [null]`, `reverted` an object, `mustNotMoveComplement.cells` a string or an object, `ringFenced.cells: 5`, a string `mustNotMove` are each exit 2 with exactly one stderr line and empty stdout; a cell without `test`, a `null` cell and a cell without `sec` are the named `not a score-gate.mjs --json record` refusal, exit 2. `TITAN_DEBUG=1` adds the stack and stays exit 2. Not hidden: `main()` builds the whole read before it prints, so a throw leaves no partial read-out; bypassing `runMain` on the mirror fails tests 1, 11, 12, 22, 23. |
| N2 | fixed | All of the reviewer's mutants now fail a test on the CI-like mirror (baseline 24 tests, 20 pass, 4 skipped): tail without the `cur` half → 18 (and without the `prev` half → 18); `revertUnits` type, unit object, captures, predictions, `unionMayMoveCaptures`, the no-`lanes` refusal, `cell` dropped from the looks check → 10 each; S6 guard unconditional → 11; repeated-flag refusal exempting `--lanes`, `--exp`, `--wave` (and `--stage1`, `--base`, `--may-move-owner`) → 11 each. The two checks that were deleted rather than pinned (`revertOrder`, `mustNotMove` not a list) do only crash: a string `mustNotMove` is exit 2 through the catch-all; a string `revertOrder` is read only when its unit is named, and then also ends exit 2. Also killed: the record cell check reduced to `sec` only or `test` only, `checkRecord` off, `checkPlan` off in `readProbe`, the firing-row `units` guard off (10 each). |
| note: test file length | deferred-acceptably | 415 lines against the 300-line target; under FOLLOW-UPS with a reason that holds (one top-level test file per lane; a test in a subfolder never runs). |
| note: score cell without `sec` | fixed | Now refused by name (exit 2). Scan of every score-shaped JSON under `tools/titan/results` in W: 42 real records, every cell has string `test`, `sec` and a platform, so no real record is refused; the one exception is the synthetic `wave54-plan/skeptic-r1/synth-score.json`. |
| note: S6 before ORDER / `--movers 0` | refuted-validly | All three are exit 2 and no record pins their order. |
| note: scratch dirs | refuted-validly | Reviewer housekeeping, not lane code. |

## Tests

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/probe-readout.test.mjs
  # tests 24   # pass 24   # fail 0   # skipped 0
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/probe-readout.test.mjs
  # tests 24   # pass 23   # fail 0   # skipped 1     (the local-run golden)
```

`# tests` is equal (24). CI-like mirror without env: 24 tests, 20 pass, 0 fail, 4 skipped (the three
local-history goldens and the local-run golden), as the note says.

## GOLDENS rows (cmp)

| row | exit | compare |
|---|---|---|
| w55 final, `--wave 55` + owner | 0 | `cmp` identical, 10381 B, stderr 0 B |
| w55 final from runs (in-test, runs wave55-open / wave55-final) | 0 | test 8 green with local inputs |
| w55 stage 1, plan@55dd4cd9, 9 sections | 1 | identical, 14005 B |
| w55 stage-1 regen, plan@00201165 (and plan@821eb727) | 1 | identical, 10693 B (both) |
| w55 stage 2, plan@00201165, 26 sections | 1 | identical, 10154 B |
| w54 final, `--wave 54 --base wave54-open` | 0 | differs at lines 94, 95, 97 only (label lines); projection test green |
| w54 stage-2 restated | 1 | differs at lines 94, 106, 108, 110 only; 11 leak signals; projection test green |
| synthetic differential, 10 argument sets | — | test 9 green |

Every golden input and expected record is tracked (`git ls-files --error-unmatch`, 15 of 15), and the frozen
blob is `d341ae46c85594e6faa4ed02bc3abfe782f131c7`, as the headers say.

## Tree checks

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty.
- `GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'`: empty. No `wave56-*` folder in W.
- No tracked file modified anywhere (`git status --short | grep -v '^??'` is empty).
- `git check-ignore -v --no-index` on the owned files and the note files: none ignored. No symlink under
  `fixtures/probe-readout`.
- `wave[0-9]{2}` in the two tool files: the two provenance comment lines only. No `runs/wave<digits>` on a
  test code line. No fs, process or spawn call in the lib.

## What I ran beyond the repros

- Frozen wave-55 copy against the shared CLI on real inputs: 4 wave-55 plans (HEAD, 55dd4cd9, 00201165,
  821eb727) × 8 tracked wave-55 score records × 16 argument sets = 512 cases, stdout, stderr (usage line
  normalised) and exit compared: 0 differing (shared exits: 42 × 0, 94 × 1, 364 × 2, 12 × 3).
- Random differential on synthetic plans and records, 900 cases in two mixes (exit pairs 768 × 1/1,
  119 × 0/0, 13 × 3/3): exit and stderr equal in all; stdout equal in all once the documented one-side tail
  on cells scored on both sides is set aside.
- Shared CLI over the tracked plans of waves 53, 54 and 55 × every score-shaped record of the same wave,
  with and without `--stage1` (68 runs): no `could not finish` line, every exit in 0–3, every exit 2 a named
  refusal.
- A missing section in the shape score-gate writes it (still a key of `sections`, and listed in
  `missingSections`): `MISSING listed sections (1)`, exit 3.
- The verdict exit code through a closed pipe (`| head -1`): 1 stays 1, 0 stays 0, 2 stays 2.
- 42 mutants of the core verdict logic and the CLI's flag wiring on the mirror: 34 killed, 8 survive (minor
  items 1–4; one of the eight, the order of the last two cell lists, is an equivalent mutant).

## New serious findings

None.

## New minor findings

1. The exit code when exactly ONE of rules 1, 2, 3 fires is pinned by no test. Dropping any single term from
   `anyFired = fired[1] + fired[2] + fired[3] + fired.leak` survives all 24 tests, with every local input
   present (24 pass, 0 skipped) and on the CI-like mirror. With `fired[2]` dropped the tool prints the
   `FIRES … rule 2` row, then `PROBE: rules 1, 2, 3 and the must-not-move read hold`, exit 0, and the suite
   stays green. Today's code is right. Why nothing catches it: the rule-2 and rule-3 tests assert the
   `fired` counts and the row text but not `exitCode`; the rule-1 test asserts exit 1 on a case where rule 3
   fires too; every record that exits 1 also has leak signals. Three `exitCode === 1` asserts (one per rule,
   on a case where only that rule fires) would close it.
2. Rule 3 exactly at the floor is unpinned: `c.cur < p.floor` → `<=` survives everywhere (the tests use
   0.949 against a floor of 0.95, never 0.95).
3. The two halves of the missing-section test are not pinned apart: `missingSections.includes(s)` alone, or
   `!(s in sections)` alone, survives. The test's `mkScore` removes a missing section from `sections` as
   well, while score-gate keeps it there, so the half real records depend on is the unpinned one. The code
   handles the real shape (run above).
4. A lost NON-carrier counted in the rule-1 loop (`!by.length` dropped) survives on the CI-like mirror; only
   the local-history golden w55-stage1-regen (test 6) catches it. Output lines only, the verdict is the same.
5. Three plan shapes are read without a crash and lean towards "hold", and no `checkPlan` check names them:
   a `down-preregistered` row without a numeric `predictedDelta` (the bar is NaN, rule 2 cannot fire for the
   row: a 0.05 fall read exit 0), a gating row with a non-numeric `floor`, and a prediction cell without a
   platform suffix (skipped). All three behave the same in the frozen copy. No tracked plan has the first
   two (waves 53, 54, 55: 0 rows each); the third is how real plans mark rows the reader is meant to skip
   (11 rows in wave 55). The lib comment "a shape that would be read WITHOUT crashing and give a wrong
   verdict … is refused here" is wider than what the checks cover.
6. Note drift: the verify-round mutant ids run V1–V34 but label 36 mutants (`V13–V17` covers seven); the
   transcript in `mutations.txt` has all 36. The lib comment and the note say "31 tracked wave-5x score
   records"; I count 30 files named `score*.json` under `results/wave5*` and 42 real score-shaped records
   under `results/`. The claim itself (every real cell has `test` and `sec`) holds on all 42.
7. The test file never removes its `mkdtemp` dir (289 `probe-readout-*` dirs in `$TMPDIR` after today's
   runs, mutant runs included). The model `score-gate.test.mjs` does the same.

Mutant commands for items 1–4, on a mirror copy (never in W):

```
m=$(mktemp -d); cd "$W" && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan | tar -x -C "$m" \
  && cp tools/titan/{gate-common,gate-testkit,probe-readout,probe-readout-lib,probe-readout.test}.mjs "$m/tools/titan/" \
  && mkdir -p "$m/tools/titan/fixtures" && cp -R tools/titan/fixtures/probe-readout "$m/tools/titan/fixtures/"
# item 1, in $m/tools/titan/probe-readout-lib.mjs:
#   const anyFired = fired[1] + fired[2] + fired[3] + fired.leak;  →  fired[1] + fired[3] + fired.leak
# item 2:  c.cur < p.floor)) { fired[3]++   →  c.cur <= p.floor)) { fired[3]++
# item 3:  score.missingSections.includes(s) || !(s in score.sections)  →  !(s in score.sections)
# item 4:  if (!read.has(c.sec) || !by.length) continue;  →  if (!read.has(c.sec)) continue;
(cd "$m" && node --test tools/titan/probe-readout.test.mjs 2>&1 | grep -E '^# (pass|fail|skipped)')
```

Each prints `# pass 20`, `# fail 0`, `# skipped 4`.

## Notes that are not findings

- Wave 53's plan has no `units` on any prediction row (38 rows), so a firing row there is the named
  `fires but has no "units" list` refusal, exit 2 (the frozen copy crashes). Wave 53 is outside this lane's
  scope and the outcome is a refusal, not a pass.
- CAMP has no wave-56 plan yet (`wave56-plan/expectations.json` is absent), so the shared reader could not
  be tried on a real next-wave plan.
- Scratch for this round is under `$TMPDIR` mktemp dirs and the session scratchpad `pr3/`; left for the OS.
