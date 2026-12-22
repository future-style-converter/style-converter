# Verifier of the fix round (2026-12-22). I wrote none of the fixes. Only this file was added to the tree.

A "cell" is one test on one platform. All lines below were run on the current tree unless said otherwise.

## Verdict
Every "blocks" and "should-fix" finding in the list I was given is fixed, or is a documented limit. Four things are still open.

## Still open
1. should-fix (reader): with one planned section missing and one stray folder, `--partial` prints
   `PARTIAL: 29 of 30 planned section folders exist; unplanned sections: css-stray` and then
   `30 of 30 planned sections with results`. css-break is absent. `sectionsRead` counts unplanned folders too.
2. should-fix (docs): the live tooling suite has 2950 tests. README.md and docs/STATUS.md say 2936, CLAUDE.md says 2875
   (needs the user's yes). `doc-staleness-check.sh` exits 1 on all three.
3. should-fix (docs): README says rows 1 to 15 on wave55-final are the ones the design gave. With the live tried file
   they differ from row 10 down. notes/table-wave55-final.txt and notes/backtest-output.txt show old words (and the table old ranks).
4. should-fix (docs): DESIGN-AMENDMENTS.md records none of the changed wording; the note file's ending no longer matches
   amendment C, which wins over the code.

Minor: target-picker-read.mjs is 341 lines; the fixer's proposed cut (makeSynthRun, 32 lines) would still leave about 309.
The similarity line added to the HTML page has no test. README still says nobody did the picture check, although
review/picture-check-*.md exist and are not folded in.

## Findings, re-run (faults applied to a plain copy of wave55-final, or made-up runs)
- cells without a score: fixed. `REFUSED ... cells without a score: CSS2 (web 3 of 48, ...)`; css-break iOS: `(ios 19 of 48`.
- missing + stray: fixed for the refusal (see open 1 for --partial).
- stale sections: fixed. `sections of different runs: 29 of wave54-final, 1 of wave55-final (CSS2)`.
- missing documents of passing tests: fixed. `have no converted document: 1166; "at risk" may be too low.`
- counts not read: fixed. `Nothing drawn: unknown for 592 failing cells.`, `0?`, `0/0/0?`.
- verdict absent, driver status, null result: fixed (refused by name).
- letter-case outputs, trailing slash, partial write (8893 bytes kept), tool files, reference pictures (also other case),
  make-history: fixed. Portability four: fixed (page test 7/7 with % in TMPDIR).
- newcomer and integrity wording: fixed (table, page, backtest, README, GATE-TOOLKIT read).
- wall rows: fixed, 12 rows; tried-v1.tsv equals the live file minus later rows. Split causes: stated in README (ranks 82, 22, 142 confirmed).

## Damage check
- Rows with the frozen tried-v1.tsv are identical to notes/table-wave55-final.txt. With the live file they differ only by
  the declared wall rows (ch-units-vrl 10 -> 18). 592 failing, 177 groups.
- backtest: same numbers and verdict (50/45, 14/10.29, 50/35.25); test B6 (goldens) passes; only words differ.
- target-picker-lib.mjs sha256 923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09 (unchanged).

## New tests fail without their fix
38 single reverts on a copy of tools/ (unchanged copy: 75 pass). All turned a test red except the similarity line.
(The slash revert first looked green because my edit was wrong; removing the line turns C17 red.)

## Tests
Picker files: env1 75/75/0/0; env2 75/74/0/1; env2b 75/74/0/1; env3 75/75/0/0 (tests/pass/fail/skipped).
Whole suite: env1 2950/2907/0/43; env2 2950/2694/0/256; env2b 2950/2862/0/88.

## Code checks
No `wave[0-9]{2}`, localeCompare, Math.random or Date.now in target-picker*.mjs; process.exit only in two comments.
git status: only the allowed paths.

Not run: Linux, CI, the page in a browser. The driver's "OK already (resume)" line was only read, not produced by a real resume.
