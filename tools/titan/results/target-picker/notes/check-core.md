# Check of the core (reader + library), round 3

Independent checker. Only this note was written in the tree; digests of the six target-picker files were equal before and after.
Verdict: the numbers match the design; no defect found that changes results. Some rules are still not pinned by a unit test.
Digests checked: lib 923f7d684d5d, lib test c27d0c47d3bd, read b02fa221e929, read test f25b660f9698, both tried files 9433771fd4c6.

## 1. Join on wave55-final (ran: readRun + readTried(frozen file) + traitsOf/traitStats/rankGroups)

No mismatch: header 30 of 30, manifest 2026-10-12, 4,096 scored, 592 failing in 269 tests, 1,435 documents, 177 groups;
45 multi holding 137, 21 mixed, 132 single, largest 9; table rows 1-15 every column, `share` of rows 1-3; examples A
(6/16/4, each test row) and B (5/21/8, blank 1, 12 without history, second by failing); blank example counted 1; setter and
shadow tests in different groups; 33 rows, newest 2026-10-21, 21 tried (5 pass now, 0 not scored); 22 and 154; 15
nothing-drawn, 6 requires-shadow-dom (amendment F replaces DESIGN's 5); 47 only-by-rule.

## 2. Tests (ran)

| environment | # tests | # pass | # fail | # skipped |
|---|---:|---:|---:|---:|
| 1 local inputs | 28 | 28 | 0 | 0 |
| 2 CI-like | 28 | 28 | 0 | 0 |
| 2b CI python | 28 | 28 | 0 | 0 |
| 3 camp-sim | 28 | 28 | 0 | 0 |

The DESIGN section 8 mutation of each of R1-R9 and L1-L13, applied on a copy, turned its test red. No test that could not fail.

My own mutations, on a copy (clean copy 12/12 and 16/16):
- read, red: passing cells' unknown blanks counted; unscored-only test kept.
- read, survived (code is right today): last data row of a tried file without a trailing newline dropped; last key keeps a
  shared document stem; --sections names not de-duplicated; absent platform also listed under short captures; a file named
  just `.html` accepted; unreadable document swallowed instead of refused.
- lib, red: 4 shared traits; rare share 0.2; ties ignore failing.
- lib, survived (code is right today): average divided by the left group's size only; merged similarity sums replaced
  instead of added; a test with no passing cell listed at risk; history `notScored` platforms in text order; several
  trailing letters dropped from a name; `_x` treated like `-x`.
  The first two matter: run on wave55-final they give 100 groups (largest 123) and 185 groups instead of 177, and all 16
  lib tests stay green. No unit test joins three or more groups in a way that depends on the average after a join.
  Only a real-data golden (C12 / B6, not part of the core) would see it.

## 3. Code against DESIGN 2, 3, 7 and amendments (read), adversarial inputs (ran, scratch copy of wave55-final)

Rules and messages: no difference found. wave54-final, wave55-open, wave55-final read complete (594, 594, 592);
wave56-open refused, partial marked PARTIAL (141 cells, 15 failing); wave35-webmap, empty folder, sections without
manifests: refused, also with partial. iOS diffs gone from one section, Android gone everywhere, results as an array, a
whole section scoreExcluded, ssim as a string, section folder removed: refused, partial marks them. Same key in two
sections: refused, also with partial. A `null` result entry: refused both ways ("cannot read: Cannot read properties of
null"), exit 2 but poorly worded.
Still reads as complete (allowed by the design): fewer than half of one section's iOS diffs removed (19 failing ones:
4,077 cells, 573 failing).

## 4. Toolkit rules

No wave literal, process.exit, localeCompare, Date.now or Math.random in the four code and test files (grep). Sizes 300,
300, 283, 294. Comments present. `results/target-picker/build/` is ignored by git (A-read.md REQUEST 1).

## Note on my scratch copy

`cp -cR` of the saved run carried 30 `web/node_modules` links that point into the campaign tree. I removed the links from
my scratch copy (links only), then the copy and the camp-sim clone. Nothing outside my scratch was written.

STATUS: COMPLETE
