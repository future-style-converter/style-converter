# Lanes plan-prose + plan-build: fourth (final) verification (2026-12-20)

This reviewer closes out ROUND 4 of both lane notes. No lane file and no tracked file was edited. Every mutation ran on a
per-mutant `cp -cR` clone of a lean mirror (W's `tools/titan` without `runs`, `package.json`, a `node_modules` link
inside the mirror) under my own `mktemp -d`. The runner refused a no-op edit, and its scratch was removed afterwards.
Interpreter: `/opt/homebrew/bin/python3.12`. The owned files' digests match both ROUND-4 digest lists (plan-prose.py
2880c74a…, json-intended-diff.py 1f9f402b…, plan-prose.test.mjs 41b264c9…, plan-keys.json 4a4c412c…, plan_engine.py
afbd3aca…, plan-build.py dadf3350…, plan.test.mjs 6785c951…, synthetic lanes / expectations / landing.tables).

## Verdicts

| id | verdict | evidence |
|---|---|---|
| plan-prose F1 (prose side) | fixed | I ran the reviewer's repro: plan-build exit 0, then `plan-prose --fill` exit 0 with "21 blocks rendered" (it used to be `KeyError: 'recorded'`). My own siblings on plan-build's real output: (a) four required keys deleted plus one mistyped gives ONE refusal that lists all five, exit 2, in `--fill`, `--check` and `--render`; (b) 7 optional top-level keys + 5 lane keys + `closingCmd` + `openingGate.cmd` deleted and `openingGate.expect: null` renders (exit 0); (c) `abArms: null` is reported as missing and `expected: []` as the wrong type, in one line. `plan-keys.json` == `plan_keys_doc()` (84 of 144 plan rows are required). plan-prose's hand-written wave-97 fixture passes plan-build's `check_handoff`. |
| plan-prose F2 | fixed | I ran the reviewer's repro: land-units writes `"deliveryContract": null`, `--fill` exit 0, `--check` HOLDS. Siblings: `seamFiles` / `orderConstraints` / `counts` / `sharedPaths` / `about` each `null` give no crash; `deliveryContract: []` gives one type refusal (exit 2). |
| X1 (class) / S1 | fixed | All five of my json-intended-diff mutants are red (tiny-inputs or G6 test): the removed id-keyed entry made silent (J1); the append guard via `cut()` (J2); and three siblings of my own: the list-length guard dropped (J3), `rc` ignoring "intended but unchanged" (J4), a removed key reported as `+` (J5). |
| X2 (class) / S2 | still-open | verify3's S2 mutants are now red (§9 end dropped, the heading's `\b` dropped, the heading searched in `text`: G4). But three more verdict-line mutants of `check()` survive with both suites green (34 · 30 · 0 · 4 on the mirror). Two of them give a silent HOLDS on real wave-55 inputs. See NEW SERIOUS. The builder's "325 mutants, only docstring survivors" sweep did not use these operators. |
| plan-build F1 (build side) | fixed | `check_handoff` runs on the bytes about to be written. The forward-use plan carries `lanes.*.dir`, `scoreOfRecord`, `scoreReadout`, `geometryGate.closingCmd` and `expected`. The keys probe-readout / control-check / adjudicate read with no default (`ringFenced.cells` / `.captures`, `mustNotMoveComplement.cells`) are emitted by the engine, and those readers default them anyway. 7 of 7 of my mutants of the check are red: null treated as present, dir accepted unless absolute, empty cmd accepted, `*` walking only the first lane, the check run with lanes emptied, wrong-type dropped, and synthetic L1 dir `…/wave97-alpha/sub` (red in test 33 AND the land-units half of test 34). |
| plan-build hand-off test | fixed | Test 34 feeds the files plan-build WROTE to land-units `--emit-manifest` then `--check` (git init under mktemp, local identity), and to plan-prose `--render ?` → `--fill` → `--check`. It fails on drift from either side: my plan-prose mutants P5 (landing not conformed), P13 (lane dir never rendered), P14 (scoreOfRecord rendered "not recorded"), P15 (null deliveryContract crash) and plan-build mutant B6 each turn it red. |

## Tests (both files: `plan-prose.test.mjs` 22 + `plan.test.mjs` 12)

| env | `# tests` · pass · fail · skipped |
|---|---|
| 1 local inputs, run 1 | 34 · 34 · 0 · 0 |
| 1 local inputs, run 2 | 34 · 34 · 0 · 0 |
| 2 CI-like (`TITAN_PYTHON=/nonexistent`) | 34 · 2 · 0 · 32 |
| 2 without TITAN_*, real python (closer to CI, which has python3) | 34 · 33 · 0 · 1 (plan test 32, the local run, skips) |
| 3 camp-sim | 34 · 31 · 0 · 3 (the three local-history goldens: no .git in the copy) |

`# tests` is equal in every environment. The callers' file, `readout.test.mjs`, in env 2: 46 · 42 · 0 · 4, and with real
python 46 · 43 · 0 · 3. Nothing broken.

## Goldens (by hand, `cmp`)

- plan-prose:
  - G1: IDENTICAL (sha256 97a81175cdfe95cb…).
  - G2: exit 0, IDENTICAL.
  - G7: exit 0, IDENTICAL.
  - G8: exit 1, IDENTICAL.
  - G9: exit 1, IDENTICAL (materialized exactly as `historyGolden` does).
- plan-build on `wave54-final` (CAMP runs root via `--runs-root`):
  - exit 0.
  - watchlist.txt `cmp` IDENTICAL.
  - expectations.json: equal outside generatedWith; the 20 recorded inputs are equal; the 5 extra rows are the fixture
    data files; argv is equal; stdout line 1 is "25 input files".

## Tree

- `git status --short --ignored -- tools/titan | grep '^!!'`: empty.
- `git status --short | grep -v '^?? tools/titan'`: empty.
- `results/wave5*`: untouched.
- No tracked file is modified.
- No `runs` link in W.
- `find $CAMP/tools/titan/runs $CAMP/tools/wpt/refs -newermt <1 h ago>`: empty.
- No `__pycache__`, `.pyc` or symlink under the owned paths.

## Mutants run (33: 29 red, 4 survivors)

- plan-prose `conform`:
  - P1 null-required-present: red.
  - P2 first-missing-only: red.
  - P3 no-type-check: red.
  - P4 bool accepted as number: SURVIVED (minor).
  - P5 landing not conformed: red.
  - P6 cells not conformed: red.
- plan-prose `check`:
  - P7 §9 end dropped: red.
  - P8 heading `\b` dropped: red.
  - P9 heading in `text`: red.
  - P10 check-6 kind branch off: red.
  - P11 check-6 revertOrder compared on `[:1]`: SURVIVED.
  - P12 check-3 SSIM ignored (verdict letter only): SURVIVED.
  - C1 check-4 first dep only: red.
  - C2 check-1 first two lines only: red.
  - C3 check-6 a `kind: contingency` unit unknown to the plan accepted: SURVIVED.
  - C4 check-2 id prefix match: red.
  - C5 check-3 unscored citation tolerated: red.
  - C6 check-4 extra unit tolerated: red.
- plan-prose renderers:
  - P13 lane dir never rendered: red.
  - P14 scoreOfRecord rendered "not recorded": red.
  - P15 null deliveryContract crash: red.
- json-intended-diff: J1–J5 all red.
- plan-build: B1–B7 all red.

## NEW SERIOUS

**V1 — plan-prose `--check` check 3 accepts a hand-typed citation whose SSIM is wrong.** The suite stays green when
`elif CELLS['cells'][key] != f'{verdict} {ssim}'` becomes a test of the verdict letter only.

Input: the wave-55 PLAN.md with one prose citation changed from `wave54-final filter-effects/backdrop-filter-basic-blur
ios P 0.9526` to `… 0.9527`.

- The real tool exits 1 with `RED 3. cited cell disagrees with cells-wave54-final.json`.
- The mutant exits 0 with `plan-prose --check: HOLDS`.
- The suite on the mutant: 34 · 30 · 0 · 4.

No G4 variant changes only the number of a citation.

**V2 — plan-prose `--check` check 6 has two halves no test pins.** Each mutant below leaves the suite green.

- (a) `ru['revertOrder'] != u['revertOrder']` → compared on `[:1]`. Input: the wave-55 landing-manifest with L6 U1's
  revertOrder `['U2','U1']` cut to `['U2']`, and PLAN.md re-filled from it. The real tool exits 1 with `RED 6. L6 U1:
  revertOrder ['U2'] in landing-manifest.json vs ['U2', 'U1']`. The mutant exits 0 with HOLDS.
- (b) `if ru is None and cu is None:` → `… and u['kind'] != 'contingency'`. A manifest unit marked contingency that the
  plan does not have is then accepted.

Both are verdict lines that item (3) required to be swept until no mutant survived.

## Minor (3)

- m1 — `conform` accepts a JSON bool where `number` is required (`units[].seq: true`): mutant P4 is equivalent today.
  land-units never writes such a value.
- m2 — a list element that is not an object (for example `planDecisions: [{…}, 5]`) is not listed by `conform`. It ends
  in the catch-all `REFUSED — could not finish: TypeError …` (exit 2, one line), not in the one-refusal list.
- m3 — note drift:
  - item (3) asked for the list of mutants run; the note gives operator families and the survivors only, with the raw
    transcripts discarded;
  - the "no code survivors" claim is contradicted by V1 / V2.
