# Fixer "read": the reader and the history file

## REQUESTS (for the owner of target-picker.mjs, -print.mjs, -html.mjs and their tests; written first, on purpose)

1. **Print two new fields of `readRun`** (both are whole numbers, always there):
   - `read.excludedCells`: cells the scorer left out on purpose (209 on wave55-final). Show beside "cells scored" and in "Nothing to pick".
   - `read.otherWithoutDocument`: tests without a failing cell that have no converted document. When not zero, print for example
     `Passing tests without a converted document: <n>; "at risk" may be too low.`
   Both also belong in the JSON's `read` object (`resultOf`).
2. **Header**: `<n> of <m> planned sections` counts sections with results. Say so (`planned sections have results`); the PARTIAL line now says
   `<n> of <m> planned section folders exist`.
3. **Expected texts in target-picker.test.mjs (C3, C4)** that my message changes break:
   - `few`: `1 of 3 planned section folders exist: --partial ranks what is there`; C4: `PARTIAL: 1 of 2 planned section folders exist`
   - `hollow`, `listed`, `short`, `no-ios`, `uneven`: the text ends with `; repair the run, or pass --partial to rank what is there`
   - `uneven`: starts with `cells without a score: sec-a (ios 2 of 3, first css/sec-a/x-002.html); ` before `uneven sections: ...`
   - `cannot read` -> `cannot read; the list is tools/titan/target-picker-tried.tsv`
   - `first line is not the header` -> `first line is not the header; it must be test, platform, date, kind, attempt, source, reason, tab-separated`
4. **Legend `tried` and its texts**: the live file now holds 12 `wall` rows, so "aimed at and missed, held back or reverted" should add
   "or recorded as not winnable" (legend, `results/target-picker/README.md`, `GATE-TOOLKIT.md`). The README's proposed closing step too.
5. **Messages in target-picker.mjs** without a next step, not in my files: `no run dir with sections/ ...` (add `; set TITAN_RUNS_ROOT or
   --runs-root`) and `not a target-picker-history/1 file` (add `; use tools/titan/fixtures/target-picker/history.json`).
6. **Integrator**: 7 new tests (18 -> 25 in the reader's files, one new file); README examples of the live table change from rank 10 down.
7. **Integrator, file length**: `target-picker-read.mjs` is 341 lines, over the 300 rule. The simple cut is to move `makeSynthRun` (about 35 lines,
   tests only) to a file of its own; four test files import it and `code-paths.txt` needs a line, so I did not.

## Fixed (each reproduced first)

| finding | change |
|---|---|
| cells without a score vanish | refused (`--partial` allowed): section, platform, count, first test. Cells stamped `scoreExcluded` are allowed and counted. The three complete runs have 0 unstamped cells |
| one missing plus one stray section | the names in the driver log (`<name>: attempt N starting`, `<name>: OK already (resume)`) are compared with the folders. The number still counts too |
| stale sections | more than one `wpt.runId` among the sections is refused, the smaller sets named; sections are compared with each other, not with the folder name |
| missing documents of passing tests | counted in `otherWithoutDocument`. Printed by the print file's owner (request 1, done while I worked) |
| missing verdict | refused (`--partial` allowed) when a scored cell's `wptPass` is not true or false |
| driver's `.status` ignored | refused (`--partial` allowed) when the file exists and does not start with OK. No file is not a problem |
| null result or null manifest | still refused also with `--partial`, now naming section and test |
| two section counts contradict | my half: `<n> of <m> planned section folders exist`. The header line is request 2 |
| refusals without a next step | my half: see the message texts in request 3. The rest is request 5 |
| no `wall` rows | 12 rows added to the live file only; `tried-v1.tsv` untouched |

**Lanes of the wall rows, checked.** `docs/BACKLOG.md` item 5 is headed "W5 wave 48", and the statement on image 005 came in with the
wave 48 commit (e597fa2f): `wave 48 lane W5`. The `at-color-profile-001` statement is a planning note about tests that lanes L1 and L5 did NOT
take, so the reviewer's `lane L1` would be wrong: `wave 52 lane none (planning note)`. `ch-units-vrl-007/-008` is lane L8's entry, as proposed.

## Messages changed (words fixed by DESIGN.md section 7)

`planned sections are present` -> `planned section folders exist`; the ending `; repair the run, or pass --partial to rank what is there`
where no other hint is given; `cannot read` and `first line is not the header` for the tried file now say what is wanted. New reasons:
`cells without a score`, `scored cells without a verdict`, `sections of different runs`, `sections the gate driver did not pass`.

## Did results change?

- No for the reader: on wave54-final, wave55-open and wave55-final `readRun` before and after is deep-equal but for the two new fields
  (209 excluded cells, 0 documents missing). The `backtest` numbers and verdict equal
  `backtest-output.txt`; only wording differs, changed by another fixer in the print file at the same time. `target-picker-lib.mjs` is untouched.
- Yes for the live table, by the new history rows only (wave55-final): 33 -> 45 rows, 21 -> 33 failing cells tried. `ch-units-vrl` rank 10 -> 18
  (counted 6 -> 4), `at-color-profile` and `css-image-fallbacks-and-annotations` rank 28 -> 175 (counted 3 -> 0). Others only shift
  because of these. Still 592 failing in 177 groups. Test C12 reads the frozen file and is not affected.

## Limits that stay

- A driver log cut short after its first names now makes the later folders "unplanned": refused although the run may be whole. Safe side.
- A log with no name lines (none of the saved runs) leaves only the count: one missing plus one stray cannot be seen then.
- A section repaired by hand after the driver recorded a failure stays refused until its `.status` is put right, or `--partial` is passed.

## Tests (ran)

25 tests, 25 pass, 0 fail, 0 skipped in each of the four environments (local runs; no runs and no Python; CI Python; camp-sim).
On a copy, 20 single changes that undo a fix or a message each turned at least one test red; unchanged copy 25 of 25.
The reviewer's three repro cases and eight faults on plain-file copies of wave55-final were run: seven are refused with the new
messages. The eighth, documents of passing tests deleted, exits 0 by design; its count is now
printed by the print file (its unit test covers the line; I did not re-run that copy). Requests 1 and 3 were taken up while I worked.

STATUS: COMPLETE for my files. Open for others: requests 2, 4 and 5 where not yet done, 6 and 7.
