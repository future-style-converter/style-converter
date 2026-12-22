# Build note: B-lib (grouping and ordering library)

Files: `tools/titan/target-picker-lib.mjs` (300 lines), `tools/titan/target-picker-lib.test.mjs` (300 lines, 16 tests),
`tools/titan/target-picker-lib-join.test.mjs` (72 lines, 3 tests; added in fix round 3).
Sizes and digests of the finished files (sha256):

    923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09  target-picker-lib.mjs
    831fd3843311dbf590a3a509a8da8abf904f6238b9ceba7ec6650c34f61da38a  target-picker-lib.test.mjs
    11231919deef77ceec6ed6a8e5ac57c3fe2b8ac121712ccee92ba2c4be452b71  target-picker-lib-join.test.mjs

The library imports nothing at all. No wave number, `localeCompare`, clock or random call in either file (grep ran).

## Test environments (first build; the current counts, 19 tests, are under fix round 3)

| env | tests | pass | fail | skipped |
|---|---:|---:|---:|---:|
| 1 local inputs | 16 | 16 | 0 | 0 |
| 2 CI-like | 16 | 16 | 0 | 0 |
| 2b CI python | 16 | 16 | 0 | 0 |
| 3 campaign-like (camp-sim.sh) | 16 | 16 | 0 | 0 |

The tests use made-up data in memory only, so the environments cannot differ by input.

## Mutation proof (ran on a copy; the tree files had the same digests before and after)

An unchanged copy gives 0 red tests. "Red tests" lists every test that failed under the change.

| test | change | result | red tests |
|---|---|---|---|
| L1 | one trailing letter not allowed | RED | L1 |
| L1 | single-letter variant kept | RED | L1 |
| L2 | component name used as a trait | RED | L2 |
| L3 | all weights 1 | RED | L3, L5, L6, L13, L16 |
| L4 | damping 0 | RED | L3, L4, L6, L12, L13 |
| L5 | best pair instead of average | RED | L5 |
| L5 | tie to the last pair | RED | L5 |
| L6 | keys not sorted in groupTests | RED | L6 |
| L6 | history rows not sorted | RED | L6, L15 |
| L7 | < for <= | RED | L7 |
| L7 | neighbours only | RED | L7 |
| L7 | floats instead of integers | RED | L7 |
| L8 | history ignored in counted | RED | L8, L9, L10 |
| L9 | blank ignored | RED | L9, L12 |
| L10 | limit 0.0100 | RED | L7, L10 |
| L11 | failing first | RED | L10, L11 |
| L11 | names compared by locale | RED | L11 |
| L12 | score-closeness join | RED | L11, L12, L16 |
| L13 | failing cells counted at risk | RED | L13 |
| L13 | similar documents left out | RED | L13 |
| L13 | family left out | RED | L13 |
| L14 | unread vetoes read as none | RED | L14 |
| L15 | attempts counted, not cells | RED | L15 |
| L16 | rare limit off | RED | L16 |
| L16 | traits of the first member only | RED | L16 |

One earlier version of L16 did NOT go red for "traits of the first member only"; the test was corrected and then did.

## Fix round 1 (after `check-core.md`): test gaps closed, library code unchanged

The checker was right on all three points for this lane: each change below left all 16 old tests green (reproduced on a copy). In each case
the code already follows the design, so only tests changed (`target-picker-lib.mjs` has the same digest as before; no constant touched).
Five more changes of my own ("own") also survived the old tests and are now caught. Three tests were tightened (L3, L13, L14); the count stays 16.

| change on a copy | before | now | red tests |
|---|---|---|---|
| a trait on one document keeps its weight | green | RED | L3 |
| at-risk limit 0.5 | green | RED | L13 |
| at-risk limit 0.61 (own) | green | RED | L13 |
| at-risk limit applied to the rounded number (own) | green | RED | L13 |
| nothingDrawn lists passing blank cells too | green | RED | L14 |
| group column `blank` counts passing blank cells too (own) | green | RED | L14 |
| `joinAt` 0.5 (own) | green | RED | L3, L13 |
| joining stops at 0.59 instead of 0.60 (own) | green | RED | L3 |

The limit is pinned with corpus sizes 4623 and 4625, where two documents sharing one trait are 0.59998 and 0.60001 alike.
Rerun against the new test file: 21 of the 25 changes in the table above, all still RED (the L12 change was written more crudely this time and
turned more tests red). Not rerun: "history rows not sorted", "neighbours only", "floats instead of integers", "names compared by locale";
their tests (L6, L7, L11, L15) were not edited. The four environments were rerun with the new file: 16 / 16 / 0 / 0 in each.
The real-data check below was not rerun, because the library is byte-identical.
The checker's other two items (short manifest against `tests.list`; blank field and one-half limit in the reader tests) are builder A's files: not touched.

## Fix round 2 (after `check-core.md` round 2): test gaps closed, library code unchanged

The checker was right on all five points: each change below left all 16 old tests green (reproduced on a copy). The code already follows
the design in each case, so only the tests changed; `target-picker-lib.mjs` is byte-identical (923f7d68...) and no constant was touched.
I then tried more changes of my own; nine of those also survived the old tests and are now caught. L3, L5, L14 and L16 were tightened; the
count stays 16. "Before" is the old test file (d4aaeaed...), "now" is the current one.

| change on a copy | before | now | red tests |
|---|---|---|---|
| (a) failed-only-by-rule uses > instead of >= 0.95 | green | RED | L14 |
| (b) members not re-sorted after a join | green | RED | L3 |
| (c) similarityToGroup includes the test itself | green | RED | L16 |
| (d) nothingDrawn drops its tags | green | RED | L14 |
| (e) web/iOS/And column skips blank cells | green | RED | L14 |
| at-risk similarity includes the test itself (own) | green | RED | L16 |
| test rows drop their tags (own) | green | RED | L14 |
| test rows drop their lossyReasons (own) | green | RED | L14 |
| web/iOS/And column counts passing cells (own) | green | RED | L14 |
| similarityToGroup is 0, not null, without a document (own) | green | RED | L16 |
| similarityToGroup not rounded to 4 decimals (own) | green | RED | L16 |
| a cell's vetoes lost in the output (own) | green | RED | L14 |
| a cell's blank flag lost in the output (own) | green | RED | L14 |
| ties compared exactly, without the 1e-12 allowance (own) | green | RED | L5 |

Whole set rerun against the new test file: 52 changes, all RED, clean copy green. It includes every change of the two tables above
(also the four not rerun in round 1), so each of L1 to L16 is shown able to fail with the current file.
The four environments were rerun with the new file: 16 / 16 / 0 / 0 in each. The real-data check below was not rerun by me, because the
library is byte-identical; the checker's round 2 found no mismatch with these library bytes.
The checker's other items (planned-names count and the 314 lines of the reader: builder A; ignored `build/` folder: integrator) are not my files.

## Fix round 3 (after `check-core.md` round 3): test gaps closed, library code unchanged

Digest of `target-picker-lib.mjs` before and after: 923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09, both times.
No gap needed a code change. New file `target-picker-lib-join.test.mjs` with three tests:

- J1 `after a join the average is over all cross pairs: high enough, so the third group joins` (five tests in three starting groups; true
  average 3.66 / 6 = 0.61).
- J2 `... too low, so the third group stays out` (same shape; 3.52 / 6 = 0.587). J1 and J2 run with four name orders, so that the joined group
  sorts before the third group, after it, or on both sides of it. The arithmetic is in the comments. The trait counts are made up so that
  similarity is exactly shared traits / 100; the constants 40 and 0.60 are the real ones.
- J3 `a test with no passing cell is never at risk, in the group or beside it`.

L1 got four more names (`-01ab`, `-01A`, `-ab`, `_a`, all kept whole). L15 got unscored cells on three platforms and a later test.
"Before" is the old test file (c27d0c47...), "now" both current files. All ran on copies; an unchanged copy is green.

| gap | change on a copy | before | now | red tests |
|---|---|---|---|---|
| 1 | sum divided by the left group's size only (checker) | green | RED | J1, J2, J3 |
| 1 | merged sums replaced, not added (checker) | green | RED | J1 |
| 1 | merged sums left as they were (own) | green | RED | J1 |
| 1 | mean of the two old averages (own) | green | RED | J1, J2 |
| 1 | column of the joined group not removed (own) | green | RED | J1 |
| 1 | wrong half of the table read for the joined group (own) | green | RED | J1 |
| 1 | sum divided by the right group's size only (own) | RED | RED | L5, J1, J2 |
| 1 | higher of the two old averages (own) | RED | RED | L5, J2 |
| 2 | a test with no passing cell listed (checker) | green | RED | J3 |
| 2 | ... only when in the group (own) | green | RED | J3 |
| 2 | ... only when outside the group (own) | green | RED | J3 |
| 3 | platforms in text order (checker) | green | RED | L15 |
| 3 | platforms in file order (own) | green | RED | L15 |
| 3 | platforms in reverse order (own) | green | RED | L15 |
| 3 | platform compared before the test name (own) | green | RED | L15 |
| 4 | all trailing letters dropped (checker) | green | RED | L1 |
| 4 | up to two letters dropped (own) | green | RED | L1 |
| 4 | an upper-case letter dropped (own) | green | RED | L1 |
| 4 | `-ab` dropped like `-a` (own) | green | RED | L1 |
| 5 | `_x` treated like `-x` (checker) | green | RED | L1 |
| 5 | only `_x` dropped, not `-x` (own) | RED | RED | L1 |
| 5 | any last letter dropped (own) | RED | RED | L1, L11, L12, L14, J3 |

"Platform compared before the test name" also survived my first version of the L15 change; the later test was added for it.
Of the older tables I reran only the changes that hit the two edited tests: one letter not allowed, single-letter variant kept (L1), rows
counted instead of cells (L15), history rows not sorted (L6, L15). All still RED. The other tests of the old file were not edited.

Four environments, both files (ran with the digests above):

| env | # tests | # pass | # fail | # skipped |
|---|---:|---:|---:|---:|
| 1 local inputs | 19 | 19 | 0 | 0 |
| 2 CI-like | 19 | 19 | 0 | 0 |
| 2b CI python | 19 | 19 | 0 | 0 |
| 3 campaign-like (camp-sim.sh) | 19 | 19 | 0 | 0 |

The checker's gaps in the reader's tests are builder A's: not touched. The real-data check below was not rerun by me (library byte-identical).

## Check on real data: run `wave55-final` (throwaway script, not kept in the tree)

The script read the run with `loadRun`, the manifests and `iterDocs`, and typed the tried rows from the DESIGN section 5 wave table.
It did not use builder A's reader or tried file.

- 1,435 documents, 4,096 scored cells, 592 failing in 269 tests: as designed.
- 177 groups; 45 with two or more tests holding 137 tests; 21 mixed; 132 single; largest 9: as designed.
- 33 tried rows, 21 failing cells tried (as designed), 5 distinct cells pass now, 0 not scored.
- Last rank counting 4 or more: 22; groups counting 3 or fewer: 154; 2 or 3: 87; 1: 66; 0: 1. All as designed.
- 15 tests with a blank failing cell, 6 tagged `requires-shadow-dom` (amendment F); 47 tests failed only by a rule. 0 cells "unknown".
- `cssom-prefix-suffix-setter` is in the group of rank 5, `access-from-shadow-dom` is alone and counts 1. Without history `text-decoration-inset` counts 12.
- Input order: tests, documents, traits and tried rows reversed give byte-identical output.
- `wave54-final` and `wave55-open`: 270 failing tests, 178 groups each (the design gives no figure to compare with).

First 15 rows against the DESIGN section 4 table, every column (rank, counted, failing, tried, blank, tests, web/iOS/And,
score/veto/both, at risk, linked, group), and `share` where the design prints it (rows 1 to 3; it is cut there for the others):

| rank | counted | failing | tried | blank | tests | platforms | why | at risk | linked | same as design |
|---|---:|---:|---:|---:|---:|---|---|---:|---|---|
| 1 | 12 | 12 | 0 | 0 | 6 | 3/4/5 | 12/0/0 | 15 | name | yes, share too |
| 2 | 9 | 25 | 0 | 0 | 9 | 8/8/9 | 8/1/16 | 2 | mixed | yes, share too |
| 3 | 9 | 9 | 0 | 0 | 3 | 3/3/3 | 0/0/9 | 0 | mixed | yes, share too |
| 4 | 8 | 12 | 0 | 0 | 4 | 4/4/4 | 12/0/0 | 0 | mixed | yes |
| 5 | 8 | 8 | 0 | 0 | 3 | 2/3/3 | 0/8/0 | 31 | mixed | yes |
| 6 | 7 | 12 | 0 | 0 | 4 | 4/4/4 | 12/0/0 | 0 | name | yes |
| 7 | 7 | 9 | 0 | 0 | 3 | 3/3/3 | 2/6/1 | 6 | mixed | yes |
| 8= | 7 | 7 | 0 | 0 | 4 | 0/3/4 | 7/0/0 | 62 | name | yes |
| 8= | 7 | 7 | 0 | 0 | 3 | 1/3/3 | 0/5/2 | 5 | name | yes |
| 10 | 6 | 16 | 4 | 0 | 6 | 4/6/6 | 14/0/2 | 8 | name | yes |
| 11 | 6 | 7 | 0 | 0 | 5 | 1/3/3 | 0/3/4 | 56 | name | yes |
| 12 | 6 | 6 | 0 | 0 | 2 | 2/2/2 | 3/0/3 | 0 | mixed | yes |
| 13 | 5 | 21 | 8 | 1 | 9 | 3/9/9 | 19/0/2 | 30 | name | yes |
| 14 | 5 | 12 | 0 | 0 | 4 | 4/4/4 | 12/0/0 | 0 | mixed | yes |
| 15= | 5 | 6 | 0 | 0 | 3 | 0/3/3 | 4/0/2 | 9 | name | yes |

No difference found, so nothing was adjusted. No backtest was run and no win data was looked at.

## Points the design leaves open, and what I chose

1. **Tie within 1e-12**: "the pair whose first tests sort lowest" = lowest first test, then lowest first test of the other group,
   among all pairs within 1e-12 of the highest average.
2. **Unknown blank (`null`)** keeps the same-score credit; only `blank === true` loses it. The past cell tables have no blank field.
3. **Unknown vetoes (`null`)**: the cell's reason is `unknown`, also when its score is below 0.95 (`score` and `both` cannot be told
   apart). In `failedOnlyByRule` the test's `vetoes` is then `null`; otherwise it is the sorted union over its failing cells.
4. **At risk, similarity**: average over the group's tests other than the test itself. `null` when the test has no document, or when it
   is the only test of the group. `similarityToGroup` is the same number. Both are rounded to 4 decimals in the output only; the
   0.60 limit is applied to the unrounded number.
5. **Share, equal weight**: alphabetical by plain code units (this gives the order printed in the design).
6. **`+n` and `families`**: the first test's family first, then the others in the order of the sorted tests.
7. **Letters and digits** in keywords are ASCII only.
8. **A single-letter variant** (`-a`) is removed only when something is left before it.
9. **History counts** are distinct cells, not rows. On this run 21 + 5 + 0 = the 26 distinct cells of section 5.
10. **A trait without a document count** in `stats` throws a plain Error (it means statistics of other documents were passed).

## For the other builders (shape of what `rankGroups` returns)

- `{ groups, nothingDrawn, failedOnlyByRule, history }`. `history` is `null` when `triedRows` is `null` or left out, else
  `{ failingTried, passingNow, notScored }`; the CLI adds `file`, `rows` and `newest`.
- `RULE` is exported and has exactly the four keys and values of the JSON `rule` block. `PASS_BAR` is exported too.
- `traits` must hold the documents of the whole run, passing tests too, and `stats` must come from the same documents.

## REQUESTS

- Builder C: a cell that PASSES now still lists its history rows in `cells.<platform>.tried`, so that nothing is hidden. The group's
  `tried` number and the `tried:` lines under a row are about FAILING cells only: skip cells with `pass: true` when counting them.
- Integrator: 19 tests here, not 13, in two files. L14 to L16 are additions (why a cell fails, history counts, labels and share), and so are
  J1 to J3 in `target-picker-lib-join.test.mjs` (fix round 3).

STATUS: COMPLETE
