# Review: can someone who is not a specialist use it?

Verdict: mostly yes. The warnings are honest and the page renders well. Several words are undefined or misread, and two
outputs contradict or mislead. Nothing found that blocks.

## What I ran (read-only for the tree)

- `rank wave55-final --tried tools/titan/target-picker-tried.tsv --json $S/r.json --html $S/r.html` (with TITAN_RUNS_ROOT and
  TITAN_TREE_ROOT set): exit 0, "0 of 324 pictures not found".
- `backtest tools/titan/fixtures/target-picker/history.json`: exit 0.
- Refusals: no history flag, wave56-open, wave35-webmap, unknown run, missing / bad-header / bad-row tried file, bad `--json`,
  `--top 0`, run is a file, bad history file, no arguments, unknown flag. All exit 2.
- Page rendered with headless Chrome at 1280 wide (first 3,200 px looked at): four pictures side by side, readable.
- Page source: 324 `<img>`, all with alt text, 0 "picture not found", 20 groups, each of the four TO DO lines 20 times, a legend.
- Forbidden words (expected, probability, likely, ceiling, %): none in the table, backtest, page, README or new GATE-TOOLKIT lines.
- Not run: the test suites (not this question). `doc-staleness-check.sh` was started and did not finish in time; no result claimed.

## Findings (all should-fix unless marked)

1. **The score and the pass mark are never explained.** The table, page and README do not say the score is likeness to the
   browser's picture (0 to 1) or that passing needs 0.95 plus three rules. The page says `FAIL 0.9918 (coverage)` and
   "within 0.001 of the bar" with no bar defined. Repro: `grep -c '0.95 or' r.html` is 0.
   Add to the header lines and page: `A score says how close our picture is to the browser's (the "reference"), 1 = identical.
   A cell passes with 0.95 or more and no rule against it.` Replace "within 0.001 of the bar" with "within 0.001 of the pass mark 0.95".
2. **The history line reads as a fact.** `A wave closed since 2026-10-21 must have added its rows.` can be read as "surely did".
   The tool cannot know. Design wording (amendment F6), misleading, so it may change:
   `If a wave closed after 2026-10-21, check that its rows were added to the tried file; this tool cannot tell.`
3. **Legend `linked` is wrong.** "name = same test name": borders-002..006 are different names. Use
   `name = names that differ only by a number or letter; mixed = different names joined because their documents are alike,
   check these first; single = one test`.
4. **`+1`, `+2`, `+3` after group names is not explained** (`css-break/block-max-height +1`). Legend row:
   `group  the first name family in the group; +2 means two more families are in it`.
5. **Legend `counted` cannot be followed.** "per test, the untried cells with nearly the same score" does not say "the same as
   each other", "the largest such set", or "added over the tests". Design wording, unclear; suggested:
   `only for sorting. For each test: the most platforms that fail with scores within 0.005 of each other, not counting tried
   or blank ones (at least 1, or 0 if every failing platform was tried); added over the group. Not a prediction`.
6. **`--partial` prints two different section counts.** `rank wave56-open --tried ... --partial`:
   `PARTIAL: 2 of 30 planned sections are present` then `1 of 30 planned sections`. One counts folders, the other folders
   with results. Suggest `1 of 30 planned sections have results` / `2 of 30 planned section folders exist`.
7. **Missing pictures with no next step.** `env -u TITAN_TREE_ROOT ... rank wave55-final ... --html x.html` prints
   `81 of 324 pictures not found` (every reference), exit 0, nothing else. Append:
   `: reference pictures are looked for under <tree root>; set TITAN_TREE_ROOT or --tree-root to the checkout that holds the run`.
8. **Several refusals do not say what to do.**
   - incomplete / short captures alone: no mention of `--partial` (repro: a copy of wave56-open/sections with no driver.log,
     `--sections` naming both). Append `; finish or re-run these sections, or pass --partial`.
   - `--tried x: first line is not the header`: add `; the first line must be test, platform, date, kind, attempt, source, reason, tab-separated`.
   - `--tried /nope.tsv: cannot read`: add `; the list is tools/titan/target-picker-tried.tsv, or use --no-history`.
   - `no run dir with sections/ for "x"` (shared helper, wrap in the picker): `set TITAN_RUNS_ROOT or --runs-root`.
   - `not a target-picker-history/1 file: Unexpected token`: add `; use tools/titan/fixtures/target-picker/history.json`.
9. **"OPEN means only that no record was found"** - the word OPEN appears nowhere else in the table or page. Design wording,
   meaningless here: `A cell not marked tried only means that no record was found.`
10. **Backtest columns not explained:** `failing`, `won`, `picker`, `first 150 failing cells`, and why counts have decimals
    (36.00, 23.25). Add: `failing = failing cells before the wave; won = those the wave made pass; picker and the other order
    columns = won cells among the first 150 of that order (a group cut at 150 counts in part, hence decimals).`
11. Minor. The page shows "average similarity ... 0.72" and the legend "average 0.60 or more" without saying what it is
    (`0 = nothing in common in the converted styles, higher = more alike`). The legend prints literal backticks around `8=` in
    HTML. "veto" is never tied to the "rule" words (say `score/rule/both` or `veto = one of the three rules`). "Order below
    rank 22" refers to rows not printed (20 are): `After rank 22 the order means little`.
