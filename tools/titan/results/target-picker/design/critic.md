# Completeness critic of DESIGN.md (the target picker, before build)

"Cell" = one test on one platform. "Lane" = a group of tests given to one builder. "Wave" = one round of lanes plus a device check.
"Backtest" = section 9.1 (does the order rank past wins better than chance). "Picture check" = section 9.2. "Forward check" = section 9.3.

## Ran and only read

- Ran (scratch script in a `mktemp -d` folder, now deleted; saved runs read only): my own re-implementation of sections 2-3 on `wave55-final`.
  It **matches** the design: 1,435 documents, 4,096 scored cells, 592 failing cells in 269 tests, 177 groups (45 multi-test, 137 tests,
  21 mixed, largest 9); table rows 1-15 (rank, counted, failing, tried, blank, platforms, score/veto/both, at risk, share lines);
  worked examples A (6/16/4) and B (5/21/8); 21 tried cells failing; "22" and "154 groups"; 15 blank tests; 47 veto-only tests;
  the 37-of-48 platform share; the rank 18 pair. Tried rows were matched by test name from the section 5 table.
- Ran: the source cell tables. Failing cells/tests/won = 733/332/89, 637/291/13, 624/285/30, 594/270; 334 tests in the union, all with a
  document in `wave54-final`. Completeness on wave54-final, wave55-open, wave55-final: no short capture, no result without `browserRef.diffs`.
- **One number does not match:** of the 15 blank tests, **6** are tagged `requires-shadow-dom`, not 5 (section 4, item 3).
- Not run: the backtest (on purpose: a verdict seen by a critic would spoil the pre-registration), any unit test, any gate. Not checked:
  the "9 to 21 of 35 pairs" figures of section 2.

## Blocks build

**B1. Sections 5, 8 (tests R9, C12; `make-history.mjs`).** R9 asserts that the live `tried.tsv` has "33 rows, 26 cells", and C12 asserts
ranks and counts that depend on it. Section 5 says each wave's closing step must add rows, so both tests go red at the first wave close,
and whoever closes the wave must edit a test. It also breaks the toolkit rules "no assertion about the enclosing repo's state" and
"fixtures are generated from fixture inputs only".
Fix: commit a frozen copy `fixtures/target-picker/tried-v1.tsv`; R9, C12 and `make-history.mjs` read only that. A separate R test checks
that the live file parses, with no count.

**B2. Section 9.2 can pass trivially.** A group "holds" if "at least half its tests" show the same fault. In a two-test group one test is
half, and one test always shows "the same fault" as itself. A four-test group split 2+2 between two unrelated faults also holds.
Fix (before anyone opens a picture, since the rule is pre-registered): a group holds when **more than half of its tests, and at least two**,
show one fault on one platform; name the reader and the file where the 15 judgements are recorded.

**B3. Sections 4 and 9.2 cannot be implemented as written.** "Every table must say `Groups were checked by eye: <n> of 15 held.`" No input
carries `<n>`: the note file allows exactly two strings and anything else is refused (exit 2); no other file or flag exists; no owner.
Fix: give `target-picker-note.txt` an optional second line of exactly that form (n from 0 to 15), say how C3 and C11 treat it, and assign
it to C. Or drop the sentence.

## Fix during build

1. **Section 9.1, random arm underdefined.** Not said: the shuffle algorithm, the starting order of the groups, whether one generator runs
   across the three waves, whether "position 9,500" is index 9499. A marginal verdict can flip on these. Fix: write them down before the
   first run (Fisher-Yates from the end; start in picker order; one mulberry32(1) stream, waves 52, 53, 54 inside each round; index 9499).
2. **Section 8, build order is wrong.** `make-history.mjs` (B) calls `readRun` (A), and `target-picker-note.txt` (C, test C11) depends on
   B's verdict. Fix: say A's reader first, then B's fixture and backtest, then the orchestrator picks the note line. "B builds first" is not true.
3. **Test B6 may not be able to fail.** "change 0.60 to 0.50" turns it red only if a recorded number moves; a sum of wins may not.
   Fix: record per wave the group count and the winning groups in `goldens.json`.
4. **Sections 4 and 6, `score/veto/both` has no formula and no unknown case.** Define: score = ssim < 0.95 and no veto; veto = ssim >= 0.95
   and a veto; both = ssim < 0.95 and a veto; otherwise `unknown`. The scorer also has `novelInkFailed` and `degenerateFailed`
   (`inject-wpt-block.mjs:645-672`), off by default: in a run made with them on, a cell can fail with ssim >= 0.95 and none of the three
   listed flags. On wave55-final that is 0 cells. Fix: count it as `unknown`, print the count, and add the case to R7.
5. **Section 7, missing input cases.** (a) The same test key in two section folders: `tests: Map<key,...>` would overwrite silently. Refuse
   and name it. (b) "results without `browserRef.diffs`": say whether one result is enough or all. (c) More section folders than planned.
   (d) A missing top-level `manifest.json` under `--partial` (`generatedAt` null, so the history-age line cannot be computed).
6. **Section 7, the history-age warning fires on the normal case.** A wave's opening run is always newer than the last wave's commit date, so
   "newest is older than this run: were the last wave's rows added?" prints even when the rows are there. A warning that always shows will be
   ignored. Fix: add a wave-or-run column to `tried.tsv` and warn only when the ranked run is newer than the newest listed wave's final run
   and is not the next opening run; or reword it as a plain statement of the two dates.
7. **Section 4 vs 5, history line.** "tried: 4 cells, missed in wave 52 lane L8 (path)" needs wave and lane; the tsv has neither column.
   Fix: state that `attempt` is the text `wave <n> lane <id>`, what goes in `source` and `reason`, and how several attempts print.
8. **Section 4 forbidden words vs other rules.** The refusal `first line is not the expected header` contains "expected" while the rule says
   "any output"; free-text `reason` values in `tried.tsv` are printed in table, JSON and page and are not among the exceptions. Fix: reword
   the refusal; C6 excludes attempt/source/reason, or R8 refuses those words in them.
9. **Section 9.3, forward check undefined.** "lanes taken from the first 20 groups" has no membership rule, so lanes can be classed after the
   gains are known. Fix before the next wave is planned: a picker lane = more than half its target cells lie in one of groups ranked 1-20 of
   the committed JSON, classed and recorded at planning time; say what happens if two waves never give 6 and 3 lanes.
10. **Section 8, `history.json` is only half checked.** B4 covers waves 53 and 54; `sources[].sha256` is checked by nothing. Wave 52 supplies
    89 of 132 wins and its two sources are tracked (I reproduced 733/332/89 from them). Fix: B4 also covers wave 52.

## Minor

- Section 4 item 3: "5 of them tagged requires-shadow-dom" should be 6.
- Section 4 legend `counted` omits that blank cells get no same-score credit and that a fully tried test counts 0.
- Section 1 says `HISTORY NOT READ` is the second line; with `PARTIAL` first and the `TARGET PICKER` line, it is the third.
- Section 4: the stated reason for `target-picker-note.txt` does not hold: the CLI must contain both strings to validate the file. Either
  keep the strings in code (they do not match `wave[0-9]{2}`) or keep the file and drop the reason.
- Section 8 interfaces: no signature for the printer or the page; nobody is named to compute `history.passingNow` / `notScored`.
- Section 8: `iterDocs` keys every document `.html`; a result key with another extension would read as "without a document". Match with
  `stemOfKey(section, testKey)` instead.
- Test C3's mutation "return an empty list" does not say of what.
- Test C12 is pinned to the local run `wave55-final`; when runs are pruned it fails by design. Note it beside `tools/titan/corpus-run-of-record.txt`.

## Checked and found sound

No two builders own one file. Empty run, zero scored cells, missing manifest, missing or uneven platform, and no driver log all have stated
behaviour. Ranking everything as one tie cannot pass backtest rule 1 (it gets the proportional share, about the random mean). The design
already says the constants were chosen on the tested waves.

STATUS: COMPLETE
