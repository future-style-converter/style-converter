# Fixer "cli-print-html" (and docs)

Written 2026-12-22. Paths are relative to `tools/titan/`. No group, rank or backtest number changed through these files (the live tried list, changed by the reader's fixer, does move ranks); with the old tried list `groups`, `nothingDrawn`, `failedOnlyByRule`
and `rule` in the JSON of `wave55-final` are identical before and after (compared), and the backtest prints the same numbers.
`target-picker-lib.mjs` and `target-picker-backtest.mjs` were not touched.

## Fixed

| finding | change | test |
|---|---|---|
| `--json` / `--html` that differ only in letter case | folder compared by identity, name after NFC and lower case (`samePlace`). Also refused on Linux | C17 |
| output ending in `/` | refused: `names a folder, not a file`. All checks look at the resolved path, the one written to | C17 |
| a failed write destroys the old file, or leaves one of two outputs | `writeAll`: every output goes to a temporary name in its folder; renamed only when all are written; temporaries removed; permissions kept | C18 |
| output over a file of the tool (tried list, note, history, goldens, code) | an existing file directly in `tools/titan/` or `fixtures/target-picker/` is refused | C17 (on a copy of the tool) |
| output over a reference picture | anything inside `<tree root>/tools/wpt/refs` is refused | C17 |
| unknown counts printed as 0 or "no test" | `?` after the number in `blank` and `score/veto/both`; `Nothing drawn: unknown for <n> failing cells.` | C19 |
| two section counts on a partial run | `1 of 30 planned sections with results`; the line of a complete run is unchanged | C4 |
| "renamed test" hint on a partial run | `the run is PARTIAL: their section may not have been read` | C20 |
| terminal escapes U+0080-009F, direction marks, line separators | `clean()` replaces them; refusal texts pass through it, so they stay one line | C16, C21 |
| reference path that leaves the tree | "picture not found" | C21 |
| C6 depends on the temp folder's name | the temp folder is taken out before the search. Shown with a TMPDIR holding `%`: green now, red without the change | C6 |
| missing reference pictures without a next step | a second line names the folder searched and the setting | C1, C10, C21 |
| README / GATE-TOOLKIT omit earlier drafts, order chosen on the same waves, names-only result, narrow pass, split causes, wave 55 | added. I re-ran the numbers: names only 37 against 43; no same-score credit 30.25 against 45; without one of three wave-52 groups 42/43, 38/41, 41/42; LCH pair at rank 84 (82 with the reader's 12 new `wall` rows; 27 groups); fixup at 22, 22, 144 (now 142); wave 55's wins at 28 and 177. The draft figures (49.5, 28.3) I only read in `design/process.md` 8.1 | - |

From the reader's fixer (`fix-read.md`): `excludedCells` and `otherWithoutDocument` are in the JSON's `read` object and printed when not zero (C1, C16).
Two refusals now give a next step (C3): run not found, and a history file of another shape.

"Failed only by a rule: no test." stays when the rule fields are missing: that list goes by the score, so it is complete without them.

## Words of the design that were changed (each shown wrong, unclear or misleading by a reviewer)

- legend `tried`: adds "or that are recorded as not winnable", because the live list now holds `wall` rows
- history line: `If a wave closed after <date>, check that its rows were added to the tried file; this tool cannot tell.` (was "must have added its rows")
- new header line: what a score is, what a cell is, and the pass mark 0.95
- legend `counted`, `linked`, `at risk`, `score/veto/both` reworded; new legend row `group` for `+2`; backticks around `8=` dropped
- `After rank <n> the order means little` (was "Order below rank")
- last line: `A cell that is not marked tried means only that no record was found.` (was "OPEN means ...", a word printed nowhere)
- page: `within 0.001 of the pass mark 0.95` (was "of the bar"), and one line saying what similarity is
- note file ending (amendment C): `... (a fit to known data, not proof; most of it from one wave).` No wave number, because the text is a constant in code.
  C11 now also checks that one judged wave holds more than half of the picker's won cells. **The orchestrator should confirm this wording.**
- backtest: the columns are explained; "The grouping and the order were chosen on these same waves"; one line for the waves after the first (14.00, random mean 10.29, random high 20.00)

## Shown to fail

25 changes on a copy (each fix undone in turn), 22 tests each time; the unchanged copy had 0 failures and every change turned at least one test red.
The original faults (letter case, slash, partial write, partial-run words, missing hint) were reproduced on the real tool before the fix and
run again after it.

## The four environments (three files: `target-picker.test.mjs`, `-page`, `-more`)

| env | # tests | # pass | # fail | # skipped |
|---|---:|---:|---:|---:|
| 1 local runs | 22 | 22 | 0 | 0 |
| 2 no runs, no Python | 22 | 21 | 0 | 1 (C12, no runs) |
| 2b CI Python | 22 | 21 | 0 | 1 (C12, no runs) |
| 3 camp-sim | 22 | 22 | 0 | 0 |

## Limits that stay

- If the second rename itself fails (not seen), the first output is already in place. A killed process can leave a `.target-picker-<pid>-<n>.tmp` file.
- Other files of the campaign folder can still be overwritten when their path is typed; the design promises no more.

## REQUESTS

1. Integrator: six new tests (C17-C22, new file `target-picker-more.test.mjs`) change the stamped test counts in `README.md`, `docs/STATUS.md`, `CLAUDE.md`.
2. Integrator: `notes/table-wave55-final.txt` and `notes/backtest-output.txt` show the old words; make them again. The README points to the first.
3. Orchestrator: record the changed words above in `DESIGN-AMENDMENTS.md` (not my file).
4. Integrator: README item 1 of "What is not done yet" says nobody has done the picture check; update it when the check is closed.

Not run: Linux, CI, the full tooling suite, a look at the page in a browser after the word changes.

STATUS: COMPLETE
