# Builder A: the reader

Written 2026-12-22. Paths are relative to `tools/titan/`.

## Done

| file | lines | sha256 (first 12) |
|---|---:|---|
| `target-picker-read.mjs` | 300 | b02fa221e929 |
| `target-picker-read.test.mjs` | 283 | da06061f015f (12 tests) |
| `target-picker-read-edge.test.mjs` | 141 | f0d0d3498901 (6 tests) |
| `target-picker-tried.tsv` | 34 | 9433771fd4c6 |
| `fixtures/target-picker/tried-v1.tsv` | 34 | 9433771fd4c6 (identical bytes) |

## What `readRun` returns

The shape of DESIGN.md section 8, plus five additions:

- `reasons: string[]`: the exact texts for `PARTIAL: <every reason>`, one per kind of problem. `problems` is one entry per
  section (or `section: null` for the whole run), for the JSON.
- `withoutDocument: key[]`: failing tests with no document.
- `vetoUnknown`, `blankUnknown`: counted over FAILING cells only; nothing uses these fields on passing cells.
- `partial` is true only when `--partial` was needed, not when it was merely given.
- `sectionsRead` counts sections whose manifest gave results; "`<n>` of `<m>` planned sections are present" counts folders.
  On wave56-open that is 1 read, 2 present.

Other facts a caller needs:

- `tests` holds only tests with at least one scored cell, sorted by key in code-unit order.
- `components` holds every document, unscored tests included (1,435 on wave55-final).
- Absent `notApplicableTags` / `lossyReasons` come back as `[]`: the binding shape has no null there. They are hints only.
- `makeSynthRun(dir, spec)` is exported from `target-picker-read.mjs`; its comment gives the spec. It takes an empty temp folder.
  `readRun`, `readTried`, `plannedFromLog`, `VETO_FIELDS`, `TRIED_HEADER`, `TRIED_KINDS` are exported too.
- When several problems exist, the one refusal line carries all of them, joined by `; `. With one problem it is exactly the
  message of DESIGN.md section 7.
- Order of refusals: `--sections` file, unreadable manifest, one test in two folders, no `browserRef.diffs` anywhere, 0 scored
  cells, then everything `--partial` allows, then "no failing test has a document".

## The tried file

Built by a scratch script (not kept) from `map/lane-history.json`, the three `expectations.json` files and the six held cells.
"Failing at the opening" was read from the opening tables named in DESIGN.md section 8. **All counts of the design came out without
bending the rule: 33 rows, 26 distinct cells, 21 failing on wave55-final, rows by wave 8, 1, 13, 11.** 25 candidates were left
out because they were not failing in their wave's opening table.

Worth knowing: `flex-gap-decorations-034` (3 rows, wave 52 lane L2) is `missed` by the rule, but the wave did win these cells
through a corrected reference picture. They pass in every table I checked since (wave 53 opening, wave 54 opening, wave 54 final).
The rows stay, because the rule says so, and the `reason` says what happened. They do not affect the order on current runs.

`source` is a path from the repo root (amendment F7), so it reads `tools/titan/results/...`, longer than the sample in
DESIGN.md section 4. `reason` texts are mine, shortened from `lane-history.md` and the revert rules.

## `readRun` by hand on the saved runs (ran)

| run | outcome |
|---|---|
| wave54-final | 30 of 30, 4,096 scored, 594 failing in 270 tests, 1,435 documents |
| wave55-open | 30 of 30, 4,096 scored, 594 failing in 270 tests, 1,435 documents |
| wave55-final | 30 of 30, 4,096 scored, 592 failing in 269 tests, 1,435 documents, manifest 2026-10-12; 0 unknown vetoes or blanks |
| wave56-open | refused: `2 of 30 planned sections are present: --partial ranks what is there; incomplete sections: css-anchor-position (no manifest); short captures: css-anchor-position web 6/48, ... ios 0/48, ... android 0/48` |
| wave56-open, partial | read: 141 scored, 15 failing in 6 tests, 48 documents, date unknown |
| wave35-webmap | refused: no driver log (pass --sections or --partial); also 1 result without diffs, no scored cells on ios, none on android |
| wave35-webmap, partial | still refused: `another layout: no failing test has a document in per-test-ir` (this run saved no documents) |

wave55-final also gives 37 blank failing cells, 278 with a veto, 108 of them scoring 0.95 or more: the same as `map/run-data.md`.

## Tests in the four environments (ran)

| environment | tests | pass | fail | skipped |
|---|---:|---:|---:|---:|
| 1 local runs | 12 | 12 | 0 | 0 |
| 2 no runs, no Python | 12 | 12 | 0 | 0 |
| 2b CI Python | 12 | 12 | 0 | 0 |
| 3 camp-sim | 12 | 12 | 0 | 0 |

## Each test shown to fail (ran, on a temp copy; the real files were never changed, digests equal before and after)

Round 1: all 34 changes below (R1 to R11) turned their test red, 11 of 11 passing on the unchanged copy. The fix round adds its own table.

| test | changes that turned it red |
|---|---|
| R1 | take the last `sections=` line; match `sections=` inside another word |
| R2 | count folders only; ignore absent names; ignore surplus folders; ignore unplanned names |
| R3 | assume complete without a log; accept an empty `--sections` file |
| R4 | drop, one at a time, the manifest, results, no-cells, captures and diffs checks |
| R5 | drop the one-half check; refuse exactly half; drop the missing-platform check |
| R6 | let partial skip zero cells; accept a test in two folders; accept a run without diffs; accept a run without documents |
| R7 | veto default `[]`; blank default false; one readable veto flag is enough |
| R8 | skip bad rows; accept repeated rows; skip the header check; accept unknown kinds |
| R9 | delete a row of the frozen copy |
| R10 | unknown kind in the live file; a dropped field in the live file |
| R11 | drop the sort; assume `.html`; keep unscored tests; count stray files as sections |

## Differences from the design

- Two extra tests: R11 (`a complete run: ...`: order, matching by stem, unscored tests, date) and R12 (fix round). The design lists R1 to R10.
- One extra completeness check, results against `tests.list` (fix round). DESIGN.md section 7 has no row for it.
- "Incomplete" is slightly wider: any section with 0 scored cells is `(no scored cells)`, also when it lists no tests.
- A platform with no cells in the whole run gives one reason, and is left out of the short-capture and uneven lists.
- With only a driver log the surplus has no names: `unplanned sections: <n> folders for <m> planned`.
- A log without any `sections=` line says `no sections= line in gate-driver/driver.log, ...`; the design's text would be untrue.
- Plain files in `sections/` are ignored (wave35-webmap has a `.DS_Store` there).
- Extra refusal: `<run>: cannot read sections/<sec>/manifest.json: ...` for a manifest that is not JSON.
- Amendment F4's word `unknown` is decided in `target-picker-lib.mjs`. R7 checks what it needs from the reader: null for
  unreadable flags, `[]` for "readable, no veto".

## REQUESTS

1. Integrator: the `build/` folder of these notes is gitignored (`.gitignore:3: build/`, checked with `git check-ignore`). To commit
   the notes, use `git add -f` or another folder name. My four other files are not ignored.
2. Orchestrator: please add a row to the DESIGN.md section 7 table (or an amendment): "results that are not the listed tests" |
   `<run>: results do not match tests.list: <section> (<n> of <m> listed tests have no result, first <key> and <n> of <m> results are not listed, first <key>), ...`
   | `--partial` allowed. Only the half that applies is printed.
   The reader now does this; C's table-driven refusal test may want the case.
3. Same limit for a driver log: it gives a count, so one missing section plus one stray section reads as complete.
4. C: print `reasons.join('; ')` after `PARTIAL: `.

## Fix round (after `check-core.md`)

| item | verdict | what was done |
|---|---|---|
| A clean result from part of a run | the hole was real; the design did not list the check | new check, new test R12 |
| Blank flag and uneven limit not pinned by a test | right | R7 and R5 tightened; code unchanged |
| Three untested rules in `target-picker-lib.test.mjs` | not my file | left to B-lib, not touched |

The check compares **names, both ways**, not counts as proposed: a manifest with the right number of results but another test in it
is caught too, and so is a missing `tests.list`. Names match in every section of wave54-final, wave55-open, wave55-final (30 each)
and wave35-webmap (65), so no complete run is refused. A section with no result at all is only listed as incomplete, as before.

Checker's cases on a scratch copy of wave55-final (ran):

| change to css-break | before (checker) | now | with partial |
|---|---|---|---|
| none | 4,096 / 592 | 4,096 / 592, complete | - |
| one result left | complete, 3,955 / 547 | refused: 47 of 48 listed tests have no result | same numbers, marked partial |
| all-failing results gone | complete, 4,063 / 559 | refused: 11 of 48 listed tests have no result | same numbers, marked partial |

Its third case (`tests.list` and captures gone) is covered by R12 on a made-up run. The table of saved runs above was re-run: same outcomes.

Changes made on a temp copy (ran; clean copy 12 of 12 before and after, digests of the real files equal):

| test | changes that turned it red |
|---|---|
| R12 `results that are not the tests listed for the section are refused` | drop the check; compare counts only; missing results only; unlisted results only; accept a missing `tests.list`; keep documents only when they have a result |
| R7 | read blank from `presenceFailed` (survived before) |
| R5 | limit a third (survived before); limit 1/2.3; refuse exactly half; drop the check |
| R1 to R4, R6 to R11 | 15 of the round 1 changes repeated, at least one per test: all red |

Still accepted as complete: a listed result whose `diffs` object lacks some platforms, while each platform keeps at least half of
the fullest one's cells (the design's limit).

## Fix round 2 (after round 2 of `check-core.md`)

| item | verdict | what was done |
|---|---|---|
| Printed plan taken from `--sections` although the driver log plans more survives the tests | right, reproduced on a copy | R2 now checks the printed plan for a log of 5, 2 and 1 against two names; code unchanged |
| `target-picker-read.mjs` is 314 lines | right | 300 lines now. `makeSynthRun` stays exported from it, so nobody's import changes; six small pieces were written shorter, with no rule changed |
| Gaps in `target-picker-lib.test.mjs` | not my file | left to B-lib |
| `build/` is ignored by git | right | integrator (REQUEST 1) |

Same behaviour before and after the shortening (ran): old and new `readRun` give deeply equal results or the same refusal text on
wave54-final, wave55-open, wave55-final, wave56-open and wave35-webmap, each with and without partial.

Changes on a temp copy, each run confirmed to have executed 12 tests; clean copy 12 of 12 before and after:

| test | changes that turned it red |
|---|---|
| R2 | plan always from `--sections` (survived before); plan always from the log; `>=` for `>` on equal counts; the smaller plan |
| R1 | last `sections=` line; match inside a word; 0 instead of null |
| R3, R4, R6 | empty names file accepted; absent manifest read anyway; one test in two folders accepted |
| R7 | one readable flag is enough; veto default `[]`; blank default false |
| R8 | date not round-tripped; invalid-date guard dropped (survived at first, so the row `2001-13-01` was added) |

Equivalent, not a gap: dropping the date shape pattern, since a text equal to its own ISO date already has that shape.
Four environments, `target-picker-read.test.mjs` (ran again on the final files): 12 tests, 12 pass, 0 fail, 0 skipped in each of 1, 2, 2b and 3.

## Test-gap round (after round 3 of `check-core.md`)

Tests only. `target-picker-read.mjs` is byte-identical, sha256 before and after:
`b02fa221e929e482bca153c382f0786f4f8e8c4f23644bcc5a758fab9a9b45d1`. No gap needed a code change.
The six tests are in a new file, `target-picker-read-edge.test.mjs`, because the first file would pass 300 lines. In
`target-picker-read.test.mjs` only one comment changed (it named the old `build/` folder).

Every change below was made on a temp copy, and both files were run on it each time (6 and 12 tests executed). The clean copy passed
before and after. "C" is the checker's change; the others are mine. All 24 turned their own new test red. The six C changes left all
12 older tests green, so all six gaps were real.

| test | changes that turned it red |
|---|---|
| E1 `tried file without a final newline: ...` | C: last line always dropped; read only lines ended by a newline; always cut the last character; keep the last row but do not check it |
| E2 `two tests with one document stem: ...` | C: last key keeps the document; lowest key in text order keeps it; name guessed as `.html`; both keys get the document |
| E3 `--sections: a name written twice is one planned section` | C: no de-duplication; only adjacent repeats removed; de-duplicated before trimming; printed plan one too large |
| E4 `a platform absent from the whole run gives one reason, ...` | C: absent platform also under short captures; under both lists; absence judged per section; short captures dropped when a platform is absent |
| E5 `tried file: a test named just ".html" is refused, in any folder` | C: accepted; refused directly in the section only; every leading dot refused; names under 7 characters refused |
| E6 `an unreadable document is refused by name, also with --partial` | C: error swallowed; refused only without partial; raw error instead of a refusal; file name lost |

E2 pins "first in manifest order", the rule of the code comment and of `loadCells` in `lanekit.mjs`; the design does not name this case.
Such a pair also shares one capture file, so a run made of them reads as short captures and needs `--partial`.

Four environments (ran):

| environment | `target-picker-read.test.mjs` tests / pass / fail / skipped | `target-picker-read-edge.test.mjs` |
|---|---|---|
| 1 local runs | 12 / 12 / 0 / 0 | 6 / 6 / 0 / 0 |
| 2 no runs, no Python | 12 / 12 / 0 / 0 | 6 / 6 / 0 / 0 |
| 2b CI Python | 12 / 12 / 0 / 0 | 6 / 6 / 0 / 0 |
| 3 camp-sim | both files in one run: 18 / 18 / 0 / 0 | (same run) |

REQUEST 5, integrator: the reader now has 18 tests in two files; count both when the test totals in the docs are updated.

STATUS: COMPLETE
