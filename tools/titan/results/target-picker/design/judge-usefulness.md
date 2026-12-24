# Judgement of the three target-picker designs: usefulness to the person choosing lanes

Words. A "cell" is one test on one platform. A "lane" is a group of tests given to one builder. A "wave" is one round of lanes
followed by a device check. A "score twin" is simplest's rule that joins two tests of one section whose scores are within 0.001.

## What I ran and what I read

- Read: the three designs, and the past-mining, lane-history, signal-test, noise and walls notes (parts of run-data and toolkit-rules).
- Ran: a scratch re-implementation of simplest's grouping and ranking on wave55-final, without history. It gave 201 groups,
  33 with two or more tests, 168 single tests, and `css-break/borders` at 12 shared cells, matching the design.
- Ran: looked at saved pictures for a few tests in the top groups (reference against one or two phone captures).
- Not run: evidence's or process's grouping, any backtest, any gate. Their ranks below are their own figures.

## Verdict

| design | score | in one line |
|---|---:|---|
| process (process.md) | 7 | Saves the most preparation work and crosses file names and sections; its sorting number is opaque |
| evidence (evidence.md) | 6 | Most candid about limits; the table does not show why a row ranks where it does, and its win range reads as a forecast |
| simplest (simplest.md) | 5 | Easiest to read and rebuild; mostly the failing list sorted, and one of its top three groups is a false join |

Winner: **process**, with its `rank` table rewritten in plain columns and its records machinery cut down.

## Would the ranking have changed waves 55 and 56?

- Wave 55 (took only leftovers; won 2 cells, not the 26 some briefs quote): no design would have pointed at the two winners
  (simplest ranks 22 and 202; evidence 70 and 74 at best; process 14 and 86). All three would have kept the lane that failed
  near the top (`text-decoration-inset`: simplest 1, process 5, evidence 8). So no design is shown to have improved wave 55.
- What would have changed: each puts large never-attempted groups in front of the planner (ch-units, borders, counters,
  blank shadow-DOM captures). Whether those win is unknown; nothing in the history can say.
- Wave 56 (stopped before any brief; `wave56-gate/_note.md:112-136`): its half-written miner files are about leftovers and
  queue items (their file names). A picker list would have offered other candidates. No outcome exists to compare.

The honest selling point is therefore "shows candidates the queue never showed, and does the look-up work", not "picks winners".
The built tool's header should say so.

## What the pictures showed (wave55-final)

1. simplest section 4, row `access-from-shadow-dom +2` (rank 3 in my run, 9 shared cells) is **two unrelated faults**.
   `cssom-prefix-suffix-setter` draws "1. 2. 3." on iOS where the reference has "(A) (B) (C)". `access-from-shadow-dom` is a
   blank iOS capture. The score-twin rule joined them because 0.992 and 0.9925 differ by 0.0005. Two near-white pages score
   alike whatever is wrong with them. simplest section 2 limits twins to one section for this reason; it is not enough.
2. simplest section 3, `css-break/borders` (12 shared, rank 1 of its table) holds at least two faults. On Android, `borders-003`
   draws the box split across columns where the reference has one tall box. `borders-006` draws the right boxes 20 px low
   because the instruction paragraph wraps to five lines instead of four. So 12 overstates one fix.
3. evidence section 3 C, `block-max-height-001`: the iOS and Android pictures do differ completely, but neither lays the content
   in columns as the reference does. The likely common cause (no column splitting on the phones) is pushed to rank 96 by the
   "phones agree" sorting key.

A few minutes of looking overturned two group claims. That is the strongest argument that the tool must put the pictures side by side.

## process.md: 7/10

Strengths
- Section 5.3: the brief stub carries targets, scores, picture paths, look-alikes at risk and past attempts with sources. This is
  most of what past-mining section 3 says a picker can supply, and the blanks marked TO DO keep it honest.
- Section 2: grouping by converted document finds cross-section causes. The blank shadow-DOM group (21 cells, 4 sections) is a
  lead a file-name rule cannot produce.
- Sections 3.4 and 5.1: OPEN / TRIED / WALLED with the reason under the row; a separate passing-but-wrong list.
- Section 3: says points are not wins, and defines OPEN as "no record found".

Flaws
- Section 5.1: "points" (31.5, 15.25) cannot be checked from the row. The near, agree and tried multipliers are not columns.
- Section 5.1: group ids like `g3f9a1` mean nothing and change with membership. The row label is one test name plus "+ 6";
  nothing says what the tests share, although the JSON has `sharedTraits`.
- Section 5.1: "far", "near", "watch" and "phones 7 of 7" need the legend every time. "watch" reads as a to-do, not "may break".
- Sections 3.2-3.3 and 8: no printed top ten, so a reader cannot judge the list the tool would give.
- Section 3.3: a family that has failed twice still ranks 8 of 147; 0.25 on 6 of 18 cells barely moves it (section 10 admits this).
- Sections 1 and 4: four commands, a `sources.json`, a hand records file, prose mention matching and adapters for two review
  layouts. This is a lot to maintain before the first ranking is useful; without the files the tool refuses or prints HISTORY NOT READ.
- Section 2.2: 10 of 17 past multi-test fixes are still split, so a lane chooser must still mine across groups.
- Section 9: cells that fail only on a veto with a passing score (108 of them, past-mining section 2) get no list of their own,
  although some are questions about the measurement and not renderer faults.

## evidence.md: 6/10

Strengths
- Section 0: a table of what may and may not be claimed. No success probability.
- Section 4: the table has at-risk, tried, veto and platform columns, a "why" line and a note line. These are the things a chooser asks.
- Section 3: "Large but the phones disagree" keeps demoted big groups visible; section 3 gives its own top ten and its own misses.
- Section 8: a fair forward test that requires lanes from low-ranked groups.

Flaws
- Sections 3 and 4: the sort keys FRESH and WEIGHT are not printed. `same-wrong` minus `tried` does not give FRESH, because tried
  cells need not be same-wrong cells. The reader cannot see why row 2 is above row 3.
- Section 3: "if a fix lands, 3 to 11" is computed only from past groups that won something (section 3, "Shares"), with 11 groups
  for the large size. A non-specialist will read it as the expected result. Wave 55 won 2 of 9 predicted cells.
- Sections 3 and 4: "same-wrong" is not plain words, and "phones agree" as the main key buries shared gaps that draw differently
  on each phone (block-max-height above).
- Section 4: no picture paths and no brief. The chooser still has to find the images by hand.
- Section 1: `--tried` is a hand-kept tab-separated file that does not exist; section 8 shows the ranking recommends the withdrawn
  lane until someone writes it.
- Section 2: "document 0.71" per test does not say which shared feature joined it.

## simplest.md: 5/10

Strengths
- Section 4: the clearest table and legend; "linked by" says why tests are together; "tried" and "score/veto/both" are plain.
- Sections 3 and 8: two worked examples and an openly printed "clear failure".
- Needs only scores, so it runs on committed cell tables, and the ranking can be checked by hand.

Flaws
- Section 2: the score-twin rule makes false joins (finding 1).
- Sections 2 and 10: 168 of 201 groups are single tests (my run). Outside the 33 multi-test groups it restates the failing list.
- Section 3 and section 4 legend: "shared" is labelled a ceiling and "the most cells one fix could plausibly win". It is not a
  ceiling: tried cells and unalike scores are left out, and a fix can flip them. `text-decoration-inset` shows 5 of 21.
- Section 4: no picture paths, no which-veto, no reason text for tried cells, so the past-mining signals S2, S5-S8 and most of S11
  are still done by hand. "history: 3 records" covers only reverted units.
- Section 4 "passing": counts only same-name tests, so risk in other families shows as 0 (the rank 2 row).
- Section 2 "Known hole": no cross-section causes at all, which is where 7 of 16 past multi-test fixes were.

## Ideas to take from the losers

- From simplest: the "linked by" column; the legend style; ties marked `=`; "nothing to pick" wording rules; a backtest on committed
  cell tables that runs without any saved run; the line "order below rank N means little".
- From evidence: the "why" line under each row; the "Large but the phones disagree" side table; the "at risk" column name; the
  table of allowed claims printed as a header note; forward test comparing top-20 lanes with lanes from outside it.

## Must be fixed before anyone builds

1. The sort must be readable from the row: print every number the order uses, in plain words (for example "failing cells",
   "already tried", "close to passing", "both phones wrong the same way"). No unexplained points, no hidden keys.
2. Give each group a plain description: the shared traits or name stem, the sections, and how it fails (blank, wrong score,
   which veto). Replace hash ids with a short readable name.
3. Put the pictures next to the group: an HTML page or brief with reference and three captures per test, built from paths already
   in the run (no image processing). Version 1, not later.
4. Never join on score closeness alone. Require the same failure kind as well, or drop the rule; test it against the setter and
   shadow-DOM pair.
5. No win range in the table. Print "cells in the group" only, or keep a past-share figure in the brief with its condition
   ("among groups that won anything").
6. Ship history with the tool: a small committed tried/walls file (wave 54 held cells, wave 55 reverts). Without it the top of the
   list repeats a failed lane.
7. Cut records to what exists as structured data plus that one hand file; leave prose mention matching out of version 1.
8. Publish the real top 15 on wave55-final, and have a person open the pictures for them and say how many are one cause, before
   any claim that the ranking helps. process's own stop rule (section 8.3, item 2) can be run today at no device cost.
9. List veto-only cells with passing scores separately, by veto, so a measuring question is not staffed as a renderer fault.

STATUS: COMPLETE
