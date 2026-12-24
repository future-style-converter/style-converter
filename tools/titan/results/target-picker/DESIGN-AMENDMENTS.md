# Target picker: amendments to DESIGN.md (binding)

Written 2026-12-22 by the orchestrator, after the completeness critic (`design/critic.md`) and **before any tool code or backtest
result exists**. Where this file and `DESIGN.md` disagree, this file wins. Nothing here changes a constant of sections 2, 3 or 9.1
(0.0050, 40, 0.60, 150 cells, 10,000 rounds, seed 1, the three rules).

## A. Rulings on the "Decisions for the orchestrator"

1. Test counts in `README.md`, `docs/STATUS.md`, `CLAUDE.md`: the integrator restamps all three; the edit is shown to the user with the commit.
2. Base: branch `tooling/target-picker`, stacked on `tooling/shared-gate-toolkit` (pull request 177). Not pushed without the user's yes.
3. If 9.1 fails, the tool ships with the "NOT shown to beat chance" note and the order stays a plain sort. No search for a rule that passes.
4. Picture check (9.2): three reader agents that built nothing, five groups each, on a different model from the builders where possible.
5. Adding rows to the tried file at each wave's close: proposed in the hand-over note, not applied to the wave instructions here.
6. The simple tried rule of section 5 stands.
7. Forward check (9.3): the user's call, asked at the end. Rule fixed in F9 below.

## B. Files moved or added

| was | now |
|---|---|
| `results/target-picker/tried.tsv` (live history) | `tools/titan/target-picker-tried.tsv` (flat, beside the note file; owner A) |
| - | `fixtures/target-picker/tried-v1.tsv`: a frozen copy of the first version (33 rows; owner A). Never edited again |

- Tests R9 and C12 and `make-history.mjs` read **only the frozen copy**. A new test R10, `the live tried file parses`, checks the live
  file's format and asserts no count (critic B1).
- Owner B is split in two builders: **B-lib** (`target-picker-lib.mjs`, its test) and **B-back** (`target-picker-backtest.mjs`, its
  test, `fixtures/target-picker/{history.json, make-history.mjs, goldens.json, README.md}`).
- Build order (critic item 2): A and B-lib first, in parallel. Then an independent check that A + B-lib reproduce the section 4 table
  on `wave55-final`. Only then B-back (which needs `readRun`) and C, in parallel. Then the integrator.

## C. The note file (critic B3 and minor 4)

`target-picker-note.txt` has one or two lines.

- Line 1: `Backtest on waves <a>-<b>: ` followed by exactly one of
  `the order did better than chance (a fit to known data, not proof).` or
  `the order was NOT shown to beat chance. Use the groups, not the ranks.`
  `<a>` and `<b>` are whole numbers. The two endings are constants in code; the wave numbers live only in the file. Test C11 checks
  that the ending matches the verdict of the committed history and that `<a>-<b>` are the first and last judged waves of that file.
- Line 2, optional: exactly `Groups were checked by eye: <n> of 15 held.` with n from 0 to 15. When absent the table prints
  `Groups have not been checked by eye.` in its place. C3 covers a malformed line 2 (refused); C11 covers only line 1.
- Until B-back has a verdict, C commits the "NOT shown" ending. The integrator sets the real one.

## D. Picture check, rule fixed now (critic B2)

A group **holds** when more than half of its tests, **and at least two**, show one same fault on one same platform where they fail.
A reader states the fault per test in a few words before deciding. Judgements go to `results/target-picker/picture-check.json`:
`[{rank, group, tests:[{test, platform, fault}], holds, why}]`, 15 rows. 9 or more hold: usable. 8 or fewer: not.

## E. Backtest details fixed now (critic item 1, 3, 10)

- Random arm: groups start in picker order; Fisher-Yates from the last index down; one `mulberry32(1)` stream for the whole test; inside
  each of the 10,000 rounds the waves are shuffled in the order 52, 53, 54. Rule 1 compares against the value at index 9499 (zero-based)
  of the sums sorted ascending; the picker must be strictly greater.
- `goldens.json` records, per wave: the group count, and every winning group with its rank and wins. Test B6 compares all of it.
- Test B4 covers waves 52, 53 and 54, and checks every `sources[].sha256` against the tracked file.
- **Integrity.** B-lib's code and tests are finished and checked against section 4 before `history.json` exists. After the first backtest
  number is seen, no grouping, ordering or backtest code may change except to fix a defect that a unit test or the section 4 check
  exposes; any such change is listed in the build note with the numbers before and after.

## F. Smaller rulings (critic items 4 to 9, minors)

4. Why a cell fails: `score` = ssim < 0.95 and no veto; `veto` = ssim >= 0.95 and a veto; `both` = ssim < 0.95 and a veto;
   anything else failing (for example a rule this tool does not know) = `unknown`, counted and printed. R7 covers it.
5. Input cases: (a) the same test key in two section folders is refused, naming the key, also under `--partial`. (b) A result without
   a `browserRef.diffs` object is counted and listed as a problem (`--partial` allowed); if no result in the whole run has one, the run
   is "another layout" and refused. (c) Section folders beyond the planned count are a problem (`unplanned sections: ...`, `--partial`
   allowed). (d) No top-level `manifest.json`: the date prints as `manifest date unknown`; not a refusal.
6. The history line is a plain statement, no question:
   `History: <n> tried rows read, newest <date>; this run's manifest is of <date>. A wave closed since <newest> must have added its rows.`
7. Tried fields: `attempt` is free text of the form `wave <n> lane <id>`; `source` is a repo path (optionally `:line`); `reason` is one
   short clause. Under a group, one line per distinct attempt and kind, oldest first: `tried: <k> cells, <kind> in <attempt> (<source>)`.
8. Forbidden words: the refusal reads `first line is not the header`. The forbidden-word test excludes test names, traits and the three
   free-text tried fields.
9. Forward check: a lane is a "picker lane" when more than half of its target failing cells lie in groups ranked 1 to 20 of the committed
   JSON, classed and written into the wave plan when the wave is planned. If two planned waves do not give 6 picker lanes and 3 others,
   one more wave may be added; after that the verdict is "not tested" and the order stays unproven.
- Section 4 list 3: 6 of the 15 blank tests are tagged `requires-shadow-dom` (not 5). Tests must compute it, not assert 5.
- Legend `counted`: add "blank cells get no same-score credit; a fully tried test counts 0".
- `HISTORY NOT READ` is one of the header lines, directly after the `TARGET PICKER` line (after `PARTIAL` when present).
- Interfaces owned by C: `renderTable(result, {top, note, eyeLine}) -> string`; `toJson(result) -> string`;
  `renderHtml(result, {top, pictureOf}) -> {html, missing}` where `pictureOf(test, platform|'ref')` returns a relative path or null.
  `history.passingNow` and `history.notScored` are computed by B-lib's `rankGroups`.
- Documents are matched to result keys with `stemOfKey(section, testKey)`, never by assuming `.html`.
- C3's mutation: make the argument check accept everything.
- C12 opens the run named in `goldens.json` through `localRunOrSkip`; it skips where that run is absent.

## G. Added after the core check (2026-12-22, before any backtest number exists)

- The build notes live in `results/target-picker/notes/` (a folder named `build/` is ignored by git).
- One more completeness refusal, built by A and accepted: a section whose results are not the tests its `tests.list` names
  (or with no `tests.list`). Message: `<run>: results do not match tests.list: <section> (...), ...`. `--partial` allowed.
  Tests R11 and R12 cover it.
- Extra unit tests beyond the design's list are welcome (L14 to L16, R11, R12); the same count must hold in all four environments.
- C: after `PARTIAL: ` print the reasons joined by `; `. A cell that passes now may still carry history rows: count and print
  tried lines only for failing cells.
- The core check (notes/check-core.md, round 3) found the reader and the library reproduce every number of DESIGN.md section 4
  on `wave55-final`. Its remaining items are test gaps (the code is right); they are closed before the backtest is built.

## H. After the review round (2026-12-22)

Seven reviewers and three picture readers looked at the built tool (`review/`). No constant, grouping rule, order rule or backtest
rule changed; `target-picker-lib.mjs` is byte-identical to the copy the backtest was run on, and the backtest numbers are unchanged.

- **Reworded texts.** Reviewers showed several design-fixed sentences to be wrong or misleading for a newcomer. The replacements are
  listed in `notes/fix-cli-print-html.md` and `notes/fix-read.md`; they replace the wording of DESIGN.md sections 4 and 7 and of
  amendments C and F6. Accepted.
- **The note file.** The "better than chance" ending now reads `(a fit to known data, not proof; most of it from one wave).`
  This replaces the ending in amendment C. It is a statement about the committed history file: whoever rebuilds that file must
  re-read it. Accepted, because most readers see only this line and 36 of the 50 wins come from one wave.
- **New refusals in the reader** (all allowed under `--partial`): cells without a score, section names taken from the driver log
  (a planned section without a folder, a folder the log never names), section manifests of more than one run id, passing tests
  without a converted document (printed, not refused). Accepted: each closed a way to print a normal-looking table from an
  incomplete run.
- **The live tried file** gained 12 rows of kind `wall`, each with its `docs/BACKLOG.md` line (checked by the orchestrator:
  lines 2235, 2966, 3100). The frozen copy `fixtures/target-picker/tried-v1.tsv` is unchanged, so the backtest and tests that read
  it are unaffected. On the saved run the live table therefore differs from DESIGN.md section 4 from rank 10 down.
- **Picture check (section 9.2, rule of amendment D): 12 of the first 15 groups hold. Usable (the mark was 9).** Not holding:
  `css-break/borders` (one fault in exactly 3 of 6 tests: half, not more than half), `css-sizing/aspect-ratio/abspos`,
  `css-contain/contain-content`. One judgement call: `css-text-decor/text-decoration-inset` holds on underline ends not moving,
  but other faults in the same pictures are more visible. Readers looked at full-size side-by-side montages they made from the
  linked pictures. The orchestrator looked at two tests of `css-lists/counter` and agrees with the reader. Recorded in
  `picture-check.json`; line 2 of the note file is `Groups were checked by eye: 12 of 15 held.`
- **Test helper.** `makeSynthRun` moves out of the reader into `tools/titan/target-picker-testkit.mjs`.
- **Not met, stated plainly:** `map/past-mining.md` proposed as a test that the picker should surface two groups known since
  wave 52 and never staffed (table fix-up, LCH gradients). It does not: the LCH pair is split into two small groups. The README says so.
- **Still open:** the forward check (section 9.3); Linux, which only the online checker can show.

- **Line 2 of the note file, reworded last** (final check): it now reads
  `Groups were checked from their pictures by reviewer agents: <n> of 15 held.`, because "by eye" read as a check by a person.
  This replaces the form given in amendment C and in the bullet above.
- **Final state, run by the orchestrator:** whole tooling suite 2952 tests, 0 failing, in environments 1, 2 and 2b; the picker's
  tests green in the campaign-like environment; `doc-staleness-check.sh` exit 0; `target-picker-lib.mjs` sha256 unchanged.
  Not run: `smoke.sh --quick` (owed before a push), Linux.

## I. The forward check as built (2026-12-22, before any wave was classed by it)

The rule (section F item 9, with the orchestrator's ruling of the same day). It stands in code in `tools/titan/target-picker-forward-rule.mjs` and does not change after a wave has been classed.

a. Before a wave chooses its lanes, `rank` runs on the newest complete run and its JSON is committed in the wave's plan folder ("the committed ranking").
b. When the plan is written, each lane is classed. Its target cells are its prediction rows whose cell fails in the committed ranking's run and that the plan predicts to pass. No target cell: class "none", left out. More than half of the target cells in groups with rank number 20 or less ("20=" counts as 20): picker lane. Otherwise: other lane. A cell whose test is in no group of the ranking is not a target cell, and the output says so. The classes are written once, at planning time, and never recomputed.
c. After the closing run, a lane's won count is the number of those target cells that pass, scored by `score-gate.mjs` through the picker's reader. A reverted or held lane wins what passes. Gains outside the target cells and lost cells are printed for information only.
d. Over the next two planned waves (a third only if the counts fall short): fewer than 6 picker lanes or fewer than 3 other lanes is "not tested". Picker lanes winning more than 3.5 cells each on average AND more per lane than the other lanes is "keep the order". Anything else is "drop the order; keep groups, pages and history". 3.5 is 45 cells from 13 lanes that predicted a gain, waves 53 to 55. It counted every net gain; counting only target cells makes the bar harder to pass, not easier.

How the tool holds to it (`forward class`, `forward close`, `forward verdict`):

- **Exit codes.** class, close: 0 written or counted, 2 refused. verdict: 0 keep, 1 drop, 2 not tested or refused. "Not tested" prints its table and a stderr line that starts with `NOT TESTED`; a refusal prints the usage line and then a line `REFUSED — ...`.
- **One wave alone is "not tested"**, whatever its counts, because the check was fixed for two waves. (Reading confirmed by the orchestrator on 2026-12-22, with the next one.)
- **A prediction text** counts as P or f only when it starts with that letter, does not also say the other one, and has no hedge word directly after the letter ("P unlikely"). A hedge further on ("P 0.97 unlikely") is still read as P: write such a row as `f`. One unreadable row refuses the whole plan. The row is corrected in the plan's data file, not in `expectations.json`, which is generated. Rows of kind `non-corpus` with "-" in both fields are left out and counted.
- **A plan in which no lane has a target cell** is refused and nothing is written.
- **The closing run** is the wave's run of record: the run named in the `artifact` field of the wave's corpus snapshot (`tools/titan/results/corpus-v6-<n>.json`), which `forward close` is given with `--record` and checks. Its name starts with `wave<N>-` but need not end in `final`: wave 51 shipped from `wave51-fix` and wave 52 from `wave52-ship`, after `wave52-final` had stopped the ship. It must also be complete, be newer than the ranking's run, and have scored tests in every section where the ranking had failing cells. Opening runs, probe runs, older runs and a closing run that was thrown away are refused. Not refused by name: a calibration run (`wave<N>-cal`) given with its own `-cal` snapshot; the dates stop it when the steps are followed in order. (Corrected the same day: the orchestrator first wrote that every closing run since wave 47 was named `wave<N>-final` and had the tool demand that name; the re-check showed both wrong, before any wave used it.)
- **The files of a wave stay together in its plan folder.** The class file records the sha256 of the ranking, the won file that of the class file, and both carry a seal over their own content. `close` and `verdict` refuse a file that does not fit and print the class file's sha256. This stops slips and quiet edits, not somebody who writes a new seal. Only the commits prove when a file was written, and after a squash merge they can be seen only in the pull request, so their hashes go into the pull request text and the corpus note.
- **`--replace`** writes only over the same kind of file for the same wave, and prints which lanes changed (class, target cells, and for a won file each cell's result). `class` given another `--json` name writes a second class file without `--replace`; only the commits show which one was first.
- **verdict refuses** a wave given twice, two waves counted on one closing run, waves up to 55 (over when the rule was written; only `verdict` refuses them, `class` and `close` do not), more than three waves, and a third wave when the first two already have enough lanes. A wave missing between the given ones is named, not refused.
- **A cell that is a target of several lanes** counts in each and is printed.

Known biases are not corrected, because the rule was fixed first; the README lists them under "What the check cannot show". The largest: the first 20 groups hold about 10 failing cells each, against 2.5 in the others, so the check cannot tell the picker's order from "take the biggest groups first".

Wave 55 cannot serve as an example: 3 rows of its plan are unreadable by rule b, and the rule was not bent.

Amendment A5 is overtaken: since 2026-12-22 the wave instructions (`.claude/skills/wave/SKILL.md`) contain the picker steps, including adding a wave's rows to the tried file. They take effect when this branch is merged.

When "not tested" comes out after two waves, the next wave is the third and last, by the wave instructions; nobody chooses whether to add it after seeing the wins.

Written by the orchestrator from the builder's and the fixer's text, after four reviews (`review/forward-*.md`) and before any wave was ranked for the check. Not yet run on a real wave, on Linux or on a device. Section F item 9 says a third wave "may be added"; this section settles it: it follows automatically after "not tested", and the tool's own line still uses the older words.

STATUS: COMPLETE
