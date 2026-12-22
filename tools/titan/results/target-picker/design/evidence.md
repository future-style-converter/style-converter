# Target picker, design "evidence-calibrated"

**In one paragraph.** The tool takes one saved device run and puts every failing test into exactly one group (same name
family, or very similar converted documents). It ranks groups by one number: how many failing cells belong to tests where
iOS and Android show the same wrong picture and no fix has been tried yet. Beside that it prints a range, "if a fix lands,
expect 3 to 11 of 16", taken from what past successful fixes really won. It never prints a chance of success, because the
history cannot supply one. A `backtest` subcommand re-scores the ranking against any before/after pair, next to three rival
orderings and a random one.

Terms. *Cell*: one test on one platform. *Lane*: a group given to one builder. *Gate*: the closing device check.
*ssim*: picture similarity to the browser reference, pass bar 0.95. *Veto*: a rule that fails a cell whatever its ssim.
*Converted document*: the per-test JSON the renderers were given (`per-test-ir/`). *Won*: went from fail to pass.

**What I ran**: a throwaway prototype, in a scratch folder, of the grouping, ranking, range and backtest below, on the four
waves with before/after tables (52 to 55) and on wave55-final. All numbers marked (P) come from it. Nothing is built; the
tests, environments and forward test are plans. Everything else comes from the notes in `../map/`.

## 0. What the evidence allows

| claim | evidence | used as |
|---|---|---|
| Size alone is a poor ranking | signal-test section 2-3; (P) below | ceiling only |
| Phones wrong in the same way went with more wins per cell: 7.0% against 2.2% | signal-test section 4. By wave: 17.9/4.8, 3.7/0, 3.4/3.5, 0.4/0 percent. Clear in one wave, absent in wave 54 | ranking key |
| Similar converted documents link tests across names | signal-test section 7; (P) section 2 | grouping |
| Retrying a missed or reverted cell pays little | lane-history: three redo lanes won 1, 0 and 1 cell; `text-decoration-inset` won 0 cells in four waves | such cells do not count in the key |
| When a fix wins anything in a group, it wins only part of it | (P) section 3 | printed range |
| Chance that a lane on a group succeeds | **not measurable**: untouched groups always show 0 wins, and the known hit rates were set after replay work | never printed |
| Run noise is 0 on the same toolchain | noise note: 0 flips in 4,096 cells | no noise discount |

**Main weakness.** The key, the similarity cut-off and the damping constant were chosen after looking at the same four waves.
I tried about 8 orderings and about 20 grouping settings. The backtest figures are therefore flattering. Only a list saved
before a wave starts can prove the tool (section 8).

## 1. Command line

```
node tools/titan/target-picker.mjs rank <run>
     [--calibration <file.json>] [--tried <file.tsv>] [--plans <expectations.json>[,<more>]]
     [--earlier <run>[,<run>]] [--top <n>] [--partial] [--json <out>] [--text <out>] [--runs-root <dir>]
node tools/titan/target-picker.mjs show <run> <group id or plain substring>  [same input flags]
node tools/titan/target-picker.mjs backtest <before> <after>
     [--docs-from <run>] [--wins-only <file.txt>] [--attempted <file.txt>] [--calibration <file.json>] [--tried ...]
     [--plans ...] [--lanes <n>] [--calibration-out <file.json>] [--json <out>] [--runs-root <dir>]
```

| argument | meaning |
|---|---|
| `<run>` | run id or path, found with `requireRun`. The full path goes to `loadRun`, which does not read `TITAN_RUNS_ROOT` itself |
| `<before>`, `<after>` | a run, or a saved cell table in the shape of `wave54-plan/cells-wave53-open.json`. A table has no pair scores, so the stand-in in section 2 is used and named in the output |
| `--docs-from` | run that supplies converted documents when `<before>` is a table. Printed as "borrowed, may flatter" |
| `--wins-only` | cells to leave out of the wins, for example gains from corrected references |
| `--attempted` | tests a lane really worked on; needed for the fair forward test (section 8) |
| `--calibration` | the measured shares behind the range. Without it the range column says `not calibrated` |
| `--tried` | tab-separated: test, platform, kind (`missed`, `reverted`, `held`, `wall`), label, source |
| `--plans` | reads `probeDecisions.reverted[].withdrawnPredictions` from plan files as `reverted` rows |
| `--earlier` | runs used only to flag cells whose verdict has changed |
| `--top` | rows printed (default 20). The JSON always holds all groups |
| `--lanes` | how many top groups the backtest counts (default 10; past waves had 5 to 12 lanes) |
| `--partial` | allow an incomplete run; every heading then says PARTIAL |

There is no default run, plan, calibration or tried file; a missing optional file is named in the output. The tool writes only
to `--json`, `--text` and `--calibration-out`, each checked by `checkJsonTarget` (`lanekit.mjs`) before any reading. Unknown,
repeated or unused flags are refused. Exit 0: computed. Exit 2: refused. There is no exit 1, because a ranking is not a
verdict; a poor backtest prints its result and exits 0.

## 2. How groups are formed

Every failing test lands in exactly one group, so ceilings add up to the run's failing cells.

1. **Core: name family.** Folder plus file name with a trailing number (and optional letter) removed. Won tests that shared a
   family had the same fix every time, in all three productive waves.
2. **Widening: similar converted documents.** Each test gets a set of features: property names, short keyword values, source
   tags, roles. A feature counts by its rarity, `w = ln(documents / documents having it)`.
   `similarity(a,b) = sum of w^2 over shared features / (|a| x |b| + 40)`, with `|a| = sqrt(sum of w^2)`.
   Groups with the highest *average* similarity are merged while it is at least 0.60; ties go to the lower test name.
   The `+ 40` stops nearly empty documents from looking alike. Without it, at a cut-off of 0.8, 45 cells from
   unrelated tests form the largest group (P).
3. **Phone agreement.** Per test: *agree* when the iOS-Android pair has ssim of 0.95 or more and does not trip the scorer's
   colour rule; *differ* when both phones fail otherwise; *other* when fewer than two phones fail. Read from
   `wpt.results[test].pairs`. For cell tables the stand-in is "phone scores within 0.005", which flags 103 of the 129 tests
   that truly agree, and 5 that do not.

What step 2 buys (P): same-fix pairs of won tests placed together, and different-fix pairs wrongly joined.

| wave | family only: same / wrong | with step 2: same / wrong |
|---|---:|---:|
| 52 | 9 of 35 / 0 of 1141 | 21 of 35 / 0 of 1141 |
| 53 | 1 of 4 / 0 of 11 | 1 of 4 / 0 of 11 |
| 54 | 10 of 25 / 0 of 185 | 10 of 25 / 0 of 185 |

So the gain rests on wave 52, using documents saved after the fixes. "0 wrong" covers *won* tests only; tests
nobody fixed can be wrongly joined without our knowing. Each test is printed with what put it in its group (`name` or
`document 0.71`), and a group with several families is marked `mixed names, check`.

**Signals deliberately not used**

| signal | why |
|---|---|
| section, folder | hold 9 of 16 fixes whole, but about four in five members are unrelated. Shown as a column |
| platforms failing, veto kind, divergence class | far too coarse (share of members sharing the fix 0.02 to 0.03), or they restate the failure |
| `lossy`, `lossyReasons`, not-applicable tags | weak or no lift inside a section; 282 failing cells have no reason at all |
| `degenerateFailed`, `novelInkFailed` | not armed; also set on 630 and 166 passing cells |
| equal ssim | groups were 1.00 pure but held only 2 or 3 of 16 fixes whole |
| closeness to 0.95 | 52 of 134 wins began below 0.93; wave-52 rates by score band failed on waves 53 and 54. Shown, never ranked |
| "failed in every saved run" | true of all 592 failing cells |
| pair `semanticPresence` | measured against a dark background, meaningless on white pages |
| pictures (ink boxes, text rows) | see section 9 |

## 3. Ranking

```
sort by  FRESH  = failing cells in "agree" tests, minus cells with any tried record              (high first)
then by  WEIGHT = agree cells + 0.31 x differ cells + other cells                                (high first)
then by  first test name (so that output is stable)

range if a fix lands = floor(CEILING x low share)  to  ceil(CEILING x high share)
CEILING = all failing cells in the group
```

- **FRESH**: cells most likely to share one cause and not yet attempted. It is a sorting key, not a forecast.
- **0.31**: 2.2% / 7.0%, the measured win rate per cell for "differ" against "agree". "Other" cells won 8.2% (26 of 319) and
  are capped at 1. The ratio swings from 0 to 1.0 between waves, so it only breaks ties.
- **Shares**: over waves 52 to 54, among groups of two or more cells that won *anything*, the part of the group won (P):

| group size | groups | 10th percentile | 25th | middle | 75th | 90th |
|---|---:|---:|---:|---:|---:|---:|
| 2 to 6 cells | 29 | 0.33 | 0.50 | 0.50 | 1.00 | 1.00 |
| 7 cells or more | 11 | 0.14 | 0.20 | 0.30 | 0.64 | 1.00 |

The printed range uses the 25th and 75th percentiles. Predicting each wave from the *other* waves, 34 of 41 winning groups fell
inside it, and 39 of 41 inside the 10th-to-90th range (P). Rounding outwards helps small groups. One-cell groups print "0 or 1".
**The low end is not a floor**: every range is followed by "0 if it does not land". Lanes that missed or were reverted are
common (wave 55 won 2 of 9 predicted cells).

**Why not show a blended expected value?** It needs a chance of success. Any number there would be invented.

### Worked by hand on wave55-final (P)

**A. `css-writing-modes/ch-units-vrl`, 6 failing tests**

| tests | web | iOS | Android | iOS-Android pair | class | cells | already missed |
|---|---:|---:|---:|---:|---|---:|---:|
| 001, 002 | 0.9254 | 0.8771 | 0.8744 | 0.9906 | agree | 2 x 3 = 6 | 0 |
| 005, 006 | pass | 0.942 | 0.9347 | 0.9877 | agree | 2 x 2 = 4 | 4 (predicted in wave 52, missed) |
| 007, 008 | 0.917 | 0.911 | 0.9034 | 0.9871 | agree | 2 x 3 = 6 | 0 |

CEILING = 16. Agree = 16. FRESH = 16 - 4 = **12**. WEIGHT = 16. Seven cells or more, so the range is
floor(16 x 0.20) = 3 to ceil(16 x 0.64) = 11. **Rank 1 of 177.** At risk: 8 passing cells in 4 tests, including 003 and 004,
whose Android cells pass at only 0.9507. The row carries the note "4 cells predicted before and missed".

**B. `css-text-decor/text-decoration-inset`, 9 failing tests**

| tests | class | cells | already tried |
|---|---|---:|---:|
| 005, 006, 014 | agree | 6 | 6 (reverted) |
| 011 | differ | 2 | 2 (reverted) |
| 007, 008 | differ | 4 | 0 |
| 012, 013, 025 | differ | 9 | 0 |

CEILING = 21, the largest in the run. Agree = 6. FRESH = 6 - 6 = **0**. WEIGHT = 6 + 0.31 x 15 = 10.65.
Range 4 to 14 if a fix lands. **Rank 95 of 177**, against first by size. It stays listed, with its history.

**C. A case to argue about: `css-break/block-max-height`**, 19 cells, never attempted. The iOS-Android pair scores are 0.42 to
0.46, so the phones fail differently: FRESH = 0, WEIGHT = 0.31 x 18 + 1 = 6.58, rank 96. The tool may be wrong here. So large
groups with FRESH = 0 get their own short table, "Large but the phones disagree", instead of vanishing down the list.

First ten rows (P): ch-units-vrl 16 cells, borders 12, lists/counter 12, first-letter-exclude 9, auto-name 9, cssom setters 8,
attr-style-sharing 7, box-sizing 7, background-334 with background-clip-006 6 (mixed names), contain-content 6. That is 92 cells.
Of the groups named in wave 52 and never staffed: attr-style-sharing ranks 7, the table fix-up group 17 (one of its three tests
is left out, similarity 0.56), and the two LCH gradient tests 84 and 85, unjoined. **The LCH pair is a known miss.**

## 4. Outputs

### Text

```
TARGET PICKER  run wave55-final  30 of 30 sections, 1435 of 1435 tests, 4096 cells scored, 592 failing (269 tests)
Pair scores: read for 269 of 269 failing tests.  Documents: 269 of 269.  Tried records: 51 cells, 21 failing now.
Ranges are ESTIMATES from 40 past groups that won something. They say nothing about the chance that a fix lands.

 #  group                          tests  cells  same-wrong  tried  if a fix lands  at risk  platforms  veto  near
 1  css-writing-modes/ch-units-vrl     6     16          16      4  3 to 11 (or 0)        8  w4 i6 a6      2     4
    why: same name family (6). Phones show the same wrong picture in 6 of 6 tests.
    note: 4 cells were predicted before and missed (wave 52 lane L8).
```

(Figures from the prototype; layout is a sketch.) Legend printed under every table:

| column | plain meaning |
|---|---|
| tests, cells | failing tests, and failing test-platform pairs. Cells is the most a fix could win |
| same-wrong | cells in tests where iOS and Android fail with nearly the same picture |
| tried | cells an earlier wave predicted and missed, or fixed and took back |
| if a fix lands | cells won by the middle half of past successful groups of this size; 0 when the fix fails |
| at risk | cells passing today in tests of the same family or with similar documents; a fix may break them |
| platforms | failing cells on web, iOS, Android |
| veto | cells that also need a rule cleared, not only a better score |
| near | cells between 0.93 and 0.95, for information |

After the main table: "Large but the phones disagree"; groups whose cells are all tried; single tests, counted; what was not read.
A closing line says what the tool does not know: the mechanism, the files, the effort, and whether the picture will be right.
Passing cells with a wrong picture are out of scope and are never added to a gain.

### JSON (`"schema": "target-picker/1"`)

```
{ schema, command, run, settings: { damping, cutoff, differWeight, agreeRule },
  inputs: { sections: {expected, read, missing[]}, tests: {expected, read}, scored, failing, partial,
            pairs: {read, unknown}, docs: {read, missing[]}, calibration: {path, groups}|null,
            tried: {path, rows, unmatched[]}|null, browsers[] },
  groups: [ { rank, id, families[], tests: [ { test, joinedBy, similarity|null, phones: "agree|differ|other|unknown",
                cells: [ { platform, ssim, vetoes[], tried[], flapped } ] } ],
              ceiling, agree, differ, other, unknown, tried, fresh, weight,
              estimate: { basis, low, high, wideLow, wideHigh, pastGroups }|null,
              atRisk: { cells, tests[] }, near, needsVetoCleared, flags[] } ],
  notes[] }
```

`id` is the first test name, so it survives small changes between runs. `backtest` writes `target-picker-backtest/1`: per
ordering, wins and cells in the top N, the random share, range coverage, and every winning group with its rank.
`calibration` files (`target-picker-calibration/1`) keep raw rows `{pair, size, won}`, so shares can be recomputed and pooled.

## 5. Honesty guards

| situation | behaviour |
|---|---|
| run not found; no `sections/`; 0 sections; 0 scored cells | exit 2, one line |
| section with no manifest, no results, or tests listed but no cells; sections missing against `--earlier`; no top-level run manifest (wave56-open), or its `wpt.totalTests` differs from the records read (1435 = 1435 in wave55-final) | exit 2 naming them; with `--partial`, continue under a PARTIAL heading |
| run of another layout (no `wpt.results`, no `browserRef.diffs`) | exit 2: "this run's manifests have no per-test results" |
| 0 failing cells while cells were scored | exit 0, "nothing to pick: N cells scored, all pass". The only path to that wording |
| `show` matches nothing | exit 2, "no failing group matches", with counts |
| pair score missing | class `unknown`: never "agree", counted in the header. If missing for all tests: exit 2 for a run, stand-in for a table |
| documents missing | group by name only, and say so; missing for every test: header warning and flag on every group |
| `--tried`, `--plans` or calibration unreadable or wrong shape | exit 2. Rows matching no scored cell are listed as unmatched |
| no tried file | header: "no history given; groups that failed before are not marked" |
| calibration with fewer than 10 groups in a size class | range printed as `too few past groups (n)` |
| cells whose verdict changed in `--earlier` runs | marked `changed`, kept. Noise is not assumed: on one toolchain no cell flapped |
| browser version differs from an earlier run (`browser-ref.log`) | warning; cells within 0.001 below 0.95 marked `may move by itself` |
| web-only run | "no phone results"; ranked by WEIGHT only, and says so |

The words "expected gain", "probability" and "likely" never appear in the output; a unit test checks this.

## 6. Files

| file in `tools/titan/` | content | lines |
|---|---|---:|
| `target-picker.mjs` | arguments, writing, `runMain` | 170 |
| `target-picker-read.mjs` | run, manifest, documents, tried, plans, tables; completeness checks | 260 |
| `target-picker-lib.mjs` | pure: family, similarity, merging, classes, ranking, range | 270 |
| `target-picker-backtest.mjs` | pure: orderings, ties, random baseline, coverage | 200 |
| `target-picker-print.mjs` | text and JSON | 200 |
| `target-picker.test.mjs`, `target-picker-backtest.test.mjs` | tests, found by the CI glob | 300 + 200 |
| `fixtures/target-picker/` | README, `goldens.json` (`runs`, `commits`), tables, calibration, tried list | under 200 KB |

Node only, so no Python skips. Reuses `loadRun` (pass/fail), `iterDocs`, `checkJsonTarget`, `requireRun`, `runMain`,
`splitKey`; the scorer is not edited. The prototype took about 1 second on wave55-final. No wave number on a code line. Also needed: exclude lines in
`code-paths.txt`, a `GATE-TOOLKIT.md` row, and new test counts in three docs. The `CLAUDE.md` one needs the user's approval.

## 7. Unit tests and mutation proof

All use a synthetic run built in a temp folder (ids `prev`, `cur`), plus one end-to-end run for a made-up wave 91.

| test | mutation that must turn it red |
|---|---|
| family rule, including names that must not be cut | drop the trailing-letter case |
| rare shared feature joins two families; common ones do not | set all feature weights to 1 |
| damping keeps near-empty documents apart | set 40 to 0 |
| groups partition the failing tests; ceilings sum to failing cells | skip one merge update |
| agree needs both the score and the colour rule; missing pair is `unknown` | treat missing as agree |
| tried cell leaves FRESH but not CEILING | subtract from both |
| exact ranks and ranges for groups A and B above, from a small copied fixture | swap sort keys; change a percentile |
| every row of the guard table: exit code, one stderr line, no file written | return an empty list instead of refusing |
| "nothing to pick" only with scored > 0 and failing = 0 | remove the scored check |
| input order does not change output | remove the final tie-break |
| forbidden words absent; every column has a legend row | delete a legend row |
| backtest: ties averaged; a perfect and a reversed order give known results | count ties in file order |
| `--wins-only` cells are not wins | ignore the flag |
| launched through a symlink with no arguments: exit 2 and usage | naive main check |
| 64 KB+ JSON to a slow reader is whole | call `process.exit` |

Each mutation is made on a copy, or with before/after digests, and recorded in the build note. Goldens on
real runs go through `localRunOrSkip`. The wave 52-54 backtest runs in CI from a committed reduced table (test, group features
as numbers, scores, win flag) so that at least one real-history proof never depends on a run folder. All four environments must
show the same test count.

## 8. Backtest

**What it prints.** For each ordering (this one, WEIGHT only, size only, random): wins and cells in the first N groups, with
ties averaged; the odds that random groups with as many cells win as much; where each winning group ranked; and
how often the range held.

**Result on past waves (P, top 10 groups, cell-table stand-in for agreement, no tried list).**

| wave | wins in wave | this ordering | WEIGHT only | size only | 10 random groups | random draw of equal cells does as well |
|---|---:|---:|---:|---:|---:|---:|
| 52 | 89 | 39.4 in 115 cells | 36.0 in 133 | 24.5 in 150 | 4.2 in 35 | under 0.001 |
| 53 | 13 | 4.3 in 98 | 0.0 in 117 | 0.0 in 137 | 0.7 in 34 | 0.27 |
| 54 | 30 | 12.0 in 105 | 14.0 in 117 | 12.0 in 137 | 1.6 in 34 | 0.02 |
| 55 | 2 | 0 in 99 | 0 in 117 | 0 in 130 | 0.1 in 33 | 1.0 |

Pooled over waves 52 to 54, 17.5% of the cells in the top ten were won, against 6.6% of all failing cells and 8.6% for
size order: about 2.6 times the average. Limits:
- The wins sit in few groups: 6, 1 and 2 of the ten. Wave 53 depends on how ties fall.
- Settings were chosen on these waves; documents come from after the fixes.
- Past lanes were chosen by people, so this measures agreement with past successful choices, not the value of untried groups.
- This is better than the signal-test found because it adds agreement as the *sorting key*, which that study tried only as a group or a rate.

**Wave 55 lanes, ranked on wave54-final** (P, no tried list). The withdrawn heading-margin lane (L4) ranks 8 of 178: a wrong recommendation.
The two winning lanes rank 70 and 74 at best. Lanes 1, 5 and 6 rank 102, 156 and 86; lane 7 had no
failing target. With wave 55's own reverts recorded, L4 falls to 95, but that is hindsight. The records
from *before* wave 55 do not move it (P: still 8): wave 54 held that unit back before landing, and neither the plan files' revert
list nor the missed-prediction list names it. So `--tried` also needs a `held` kind, and someone must keep the file.

**Forward test, fixed now.** Before each wave, commit the ranked JSON. After it, run `backtest` with `--attempted`. Because lanes
will be drawn from the list, "wins were near the top" would prove nothing. The test compares only groups that were worked on.

We say the picker **does not work** if, over the next three waves, with at least 6 groups attempted from inside the top 20 and 6 from
outside it, any of these holds:
1. attempted top-20 groups win no more cells per lane than attempted groups from outside the top 20;
2. fewer than 60% of winning groups fall inside the printed range (the past figure is 34 of 41; the design value is 50%, before rounding);
3. size-only ordering does as well or better on wins per cell.

If a wave attempts nothing outside the top 20, the result is "not tested", not "passed". So each wave should give at least two
lanes to groups the picker ranks low. If 1 or 3 holds, keep the grouping and history columns and drop the ranking.

## 9. Out of scope for version 1

- **Pictures.** One past fix (page frame clip: 5 tests, 5 sections) could not be held by a section, folder or name group. Capture-frame
  overflow, already a number in the manifest, is the cheap thing to test first; image processing waits until that fails.
- Causes, files to edit, effort, conflicts between lanes. A person or agent still writes the brief and opens the pictures.
- Reading prose such as `docs/BACKLOG.md`. A small tracked tried/walls file is the better fix; 185 of 269 failing tests have no record.
- A list of passing cells with wrong pictures; reference or scorer corrections.
- Learning weights automatically. Constants change by an edit with a new backtest beside it.
- Returns per effort: past effort was only recorded as S, M or L.

## 10. Risks

1. The ranking may be fitted to wave 52, which supplies most wins. The forward test exists for this.
2. Agreement can mean "both blank for different reasons"; opening the picture stays mandatory.
3. Groups with a real shared cause but different phone pictures (perhaps block-max-height) are pushed down.
4. Without a maintained tried file, withdrawn groups come back to the top ten.
5. The range rests on 11 past groups for large sizes.
6. The task text says the last wave gained 26 cells; the score record says 2. This design uses 2.

STATUS: COMPLETE
