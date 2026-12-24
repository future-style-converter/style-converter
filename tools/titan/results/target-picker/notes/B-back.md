# Build note: B-back (backtest and committed history)

## Interface for builder C (stable since the first version of the file)

`target-picker-backtest.mjs` exports `checkHistory(json)` (throws `Error(<what>)`), `backtest(history, { shuffles = 10000, seed = 1 })`,
`HISTORY_SCHEMA`, `BACKTEST_SCHEMA`, `BUDGET`, `FIRST_GROUPS`. `backtest` calls `checkHistory` itself. It returns the object to write for
`backtest --json`, as is:

    { schema: "target-picker-backtest/1", documentsFrom, budget, shuffles, seed,
      holds: bool, exitCode: 0|1,
      rules: [ { name, picker, mustExceed, holds } x 3 ],            // in the order of DESIGN.md 9.1
      all:   { waves: [..], wins, failing, picker, size, randomMean, randomHigh },   // all judged waves; randomHigh = index 9499
      later: { same fields },                                        // judged waves after the first
      waves: [ { wave, judged, tests, failing, wins, picker, size, firstGroups, families, groups, randomMean, randomHigh,
                 winningGroups: [ { rank, tied, name, counted, failing, wins } ] } ] }

`history.waves[].judged` (true/false) is an added field: it says which waves the verdict uses, because code may not name a wave.
For the note file, `<a>-<b>` = first and last of `result.all.waves`.

## Choices made before any number was seen

1. "Groups start in picker order": every round starts again from the picker's order (alphabetical inside a tie), not from the last shuffle.
2. Two numbers closer than 1e-9 are equal, and equal does not pass: only rounding could separate them.
3. The information wave (55) is shuffled with a second stream of the same seed, after the judged rounds, so that it cannot move a judged number.
4. The proportional share also applies to a single group that crosses the budget (all three arms), and to a tie across place 20 of "first 20 groups".
5. `history.json` leaves out tried rows whose cell passes in that wave's opening table (3 rows of wave 52, `flex-gap-decorations-034`): they cannot change the order.

Code frozen before history.json was built: target-picker-backtest.mjs 9068d922b4d96242d8657fcbfb7d1ec5f55cc27c258b33be71f89bc49153c43e

## The result (run once, 2026-12-22 01:14, 10,000 shuffles, seed 1)

**Verdict: all three rules hold, exit code 0.** In the design's words: "the order ranks usefully on past data". That is a fit to known data, not proof.

| rule | Picker | must be more than | holds |
|---|---:|---:|---|
| 1. beats chance (value at index 9499) | 50 | 45 | yes |
| 2. not one wave only (waves 53 + 54, mean of Random) | 14 | 10.2859 | yes |
| 3. earns its extra rule (Size) | 50 | 35.25 | yes |

| waves | failing cells | won | groups | Picker | Size | Random mean | Random at index 9499 | first 20 groups | name families by size |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 52 + 53 + 54 (verdict) | 1994 | 132 | - | 50 | 35.25 | 28.5244 | 45 | - | - |
| 53 + 54 (rule 2) | 1261 | 43 | - | 14 | 12 | 10.2859 | 20 | - | - |
| 52 alone | 733 | 89 | 207 | 36 | 23.25 | 18.2385 | 32 | 42 | 16 |
| 53 alone | 637 | 13 | 188 | **0** | 0 | 3.0261 | 9 | 6 | 4 |
| 54 alone | 624 | 30 | 185 | 14 | 12 | 7.2598 | 16 | 14 | 14 |
| 55 (information only) | 594 | 2 | 178 | 0 | 0 | 0.5087 | 2 | 0 | 0 |

What to keep in mind next to the verdict (none of it is part of the rule):

- 36 of the 50 wins come from wave 52. In wave 53 the order found 0 wins, less than the random mean of 3.03. Rule 2 holds because of wave 54.
- Waves 53 + 54 together are above the random mean, but below the value at index 9499 (14 against 20); the same is true of wave 54 alone (14 against 16).
  Only wave 52 alone is above that value.
- In wave 54, ordering plain name families by size finds as many wins in the budget (14) as the picker; in wave 53 it finds more (4 against 0).
- Wave 55's two wins were at ranks 29 and 177 of 178.
- The limits listed in `fixtures/target-picker/README.md` apply: constants chosen on these waves, documents saved after the fixes, blank rule not exercised.

Every winning group with its rank is in `fixtures/target-picker/goldens.json`. Nothing in the grouping, ordering or backtest code changed after the
number was seen: the three digests below are those printed just before the run.

    9068d922b4d96242d8657fcbfb7d1ec5f55cc27c258b33be71f89bc49153c43e  target-picker-backtest.mjs
    923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09  target-picker-lib.mjs
    b02fa221e929e482bca153c382f0786f4f8e8c4f23644bcc5a758fab9a9b45d1  target-picker-read.mjs
    95126c169ba2a26274783899b57710dd03d8c7dd437f705f0ba56041a500dbb1  fixtures/target-picker/history.json (109,827 bytes, limit 130 KB)

## How the history was made

- `make-history.mjs` ran on the saved runs `wave54-final` and `wave55-final` (read only), both complete, without `--partial`. Two runs gave identical bytes.
- Counts equal the design's: 733/332/89, 637/291/13, 624/285/30, 594/270/2 (failing cells / tests / won); 334 tests, 748 traits, 1,435 documents, 0 tests without a document.
- **One mistake found and fixed before the backtest was run.** The first build gave 921 failing cells for wave 52: its old table also holds cells the scorer
  leaves out (`scoreEligible: false`, and 20 single cells with `scoreExcluded`). The script now uses the scorer's own `isScored` / `isPass`. Test B4, a separate
  recount written before the run, checks every failing cell with its score, every won cell and every tried cell of the three judged waves.
- Wave 55 is not covered by B4 beyond its table's digest: its result comes from a saved run, which CI does not have.

## Tests and environments

8 tests: B1 to B7, plus `documents join name families, with the counts of the whole run` (called B8 here; the made-up waves otherwise had no documents).
B1, B2, B3, B5, B7 and B8 were written and proven on made-up waves before `history.json` existed; B4 before the run; B6 after it.

| env | # tests | # pass | # fail | # skipped |
|---|---:|---:|---:|---:|
| 1 local inputs | 8 | 8 | 0 | 0 |
| 2 CI-like | 8 | 8 | 0 | 0 |
| 2b CI python | 8 | 8 | 0 | 0 |
| 3 campaign-like (camp-sim.sh) | 8 | 8 | 0 | 0 |

Also ran: `gate-common.test.mjs` + `gate-testkit.test.mjs` with the new goldens file: 26 tests, 25 pass, 0 fail, 1 skipped. Node v22.21.0 on macOS; never run on Linux or node 24 by me.

## Mutation proof (each change on a copy; an unchanged copy is green)

"B7 line n" = that check of `checkHistory` removed, one at a time. One further change stayed green because it is the same arithmetic: a block ending exactly on the
budget treated as "crossing" gives its full share either way.

| change | red tests |
|---|---|
| B1 reverse the sort | B1, B2, B5, B6 |
| B1 size sorted small first | B1, B2, B5, B6 |
| B1 tried rows dropped | B1, B6 |
| B2 blocks taken whole | B1, B2, B3, B5, B6 |
| B2 crossing block dropped | B1, B2, B3, B5, B6 |
| B2 ties not made blocks | B2, B5, B6 |
| B2 budget 120 | B1, B2, B3, B6 |
| B2 first groups 10 | B2, B6 |
| doc: traits ignored | B8, B6 |
| doc: counts of kept tests only | B8, B6 |
| doc: N = kept tests | B8, B6 |
| B3 Math.random | B3, B6 |
| B3 not reset to picker order each round | B3, B6 |
| B3 shuffle upwards | B3, B6 |
| B3 biased swap | B3, B5, B6 |
| B3 new stream per round | B3, B6 |
| B3 waves in reverse | B3, B6 |
| B3 index 9500 | B3 |
| B3 index 9498 | B3 |
| B3 seed default 2 | B3, B6 |
| B3 1000 shuffles default | B3, B6 |
| B3 text sort of sums | B3, B6 |
| B3 information wave in the judged stream | B3, B6 |
| B3 information wave judged | B3, B6 |
| B5 rule 1 dropped | B5, B6 |
| B5 rule 2 dropped | B5, B6 |
| B5 rule 3 dropped | B5, B6 |
| B5 rule 1 against the mean | B5, B6 |
| B5 rule 2 on all waves | B1, B3, B5, B6 |
| B5 equal passes | B5 |
| B5 any rule is enough | B5 |
| B5 exit code always 0 | B1, B5 |
| B7 check skipped | B7 |
| B7 backtest does not check | B7 |
| B7 line 32 removed: need(isObj(json), 'not an object'); | B7 |
| B7 line 33 removed: need(json.schema === HISTORY_SCHEMA, `schema is ${JSON.strin | B7 |
| B7 line 36 removed: need(isText(json.documentsFrom), 'documentsFrom is missing') | B7 |
| B7 line 37 removed: need(isWhole(json.documents, 1, Infinity), 'documents is not | B7 |
| B7 line 39 removed: unique(json.traits.map((t) |  |
| B7 line 43 removed: unique(t[1], `tests[${i}]: a trait is`); | B7 |
| B7 line 45 removed: unique(json.tests.map((t) |  |
| B7 line 47 removed: need(json.waves.every((w, i, all) |  |
| B7 line 49 removed: need(json.waves.filter((w) |  |
| B7 line 53 removed: need(isObj(w) && isWhole(w.wave, 1, Infinity), `${at}: wave  | B7 |
| B7 line 54 removed: need(typeof w.judged === 'boolean', `${at}: judged is not tr | B7 |
| B7 line 56 removed: need(w.cells.length > 0, `${at}: no failing cells`); | B7 |
| B7 line 65 removed: unique(w.cells.map((row) |  |
| B7 line 68 removed: unique(w[k].map((c) |  |
| B6 0.60 to 0.50 | B6 |
| B6 damping 30 | B6 |
| B6 0.0050 to 0.0100 | B6 |
| B6 golden rank edited | B6 |
| B6 golden wins edited | B6 |
| B6 golden group count edited | B6 |
| B6 golden verdict edited | B6 |
| B4 before and after swapped (won = still failing) | B4, B6 |
| B4 before table is the after table | B4, B6 |
| B4 one score changed | B4, B6 |
| B4 one win of first wave lost | B4, B6 |
| B4 one tried row lost | B4, B6 |
| B4 own-day tried rows let in | B4, B6 |
| B4 a digest changed | B4, B6 |

The B6 changes to the rule itself (0.60, 40, 0.0050) only showed "red"; the numbers they give were not printed or looked at.

## Differences from the design

1. `waves[]` in `history.json` has four more fields: `judged` (code may not name a wave, so the file says which count), `date`, `before`, `after`.
2. `sources` lists tracked files only; the two saved runs are named in `documentsFrom` and in wave 55's `after`.
3. B4's literal list `[[52, 733, 332, 89], ...]` holds wave numbers as test data; no `wave<NN>` word is on a code line.
4. One extra test (B8).

## REQUESTS

- Builder C / integrator: line 1 of `target-picker-note.txt` becomes
  `Backtest on waves 52-54: the order did better than chance (a fit to known data, not proof).` Test C11 will ask for it.
- Integrator: 8 tests here, not 7, for the stamped counts. Exclude line in `code-paths.txt` for `target-picker-backtest.mjs`.

STATUS: COMPLETE
