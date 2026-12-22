# How lanes were found in past waves, and what a picker can compute once

Written 2026-12-22. Read-only study; nothing built, captured or gated.

Paths: `W54/` = `tools/titan/results/wave54-plan/`, `W55/`, `W53/`, `W52/` likewise (this tree). `W56/` =
`/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf/tools/titan/results/wave56-plan/` (other session, read only).

Terms. *Cell* = one test on one platform. *Flip* = a cell going fail → pass. *Lane* = one group of tests fixed by one builder.
*Per-test IR* = the JSON document the renderers were given for one test (`<run>/sections/<sec>/per-test-ir/wpt__*.json`).
*Census* = a script that lists every test whose per-test IR has a given shape, with its three cells. *Carrier* = a cell a
fix can reach, passing or failing. *Replay* = editing a saved picture to imitate the fix, then scoring it with the gate's
own metric. *Degenerate pass* = passes although the picture is visibly wrong. *Veto* = a check that fails a cell whatever
its SSIM (presence, colour, coverage-ratio).

**What I ran** (throwaway scripts in my own scratch, deleted with it): line counts; a join of the plans' `expectations.json`
predictions with the before/after cell tables of waves 53-55; look-ups in `W56/cells.wave55-final.tsv`; fail causes from the
`wave55-final` manifests. **What I only read**: every script named below, its output, the briefs, PLANs, BACKLOG, STATUS.
I did not re-run any mining script, so their printed numbers are theirs.

## 0. The short version

1. Almost every mining script is the same program with a different middle line: walk per-test IR → test one hand-written
   shape → join the three scored cells → print passing (at risk) and failing (candidates). The shape is the only new part.
2. Wave 55 started from the BACKLOG queue, not from the failing cells. Wave 54 did too, plus two scouts told to look beyond
   it; one scout found an **untracked** group in the web failures (`web-root-separator`, all 4 predicted flips landed). Wave 52,
   the +75 net wave, had 14 miners, one told to cluster *every* native failure at SSIM ≥ 0.93 and one all web failures.
3. Estimates were good. The targets were small. Wave 55's plan promised 2 cells (ceiling 9) and got 2. The picker's job is
   to put larger groups in front of the planner, not to predict single cells better.
4. A named, priced, never-fixed group is sitting in the queue now: wave 52's T8-T11, 15 cells still failing (§4.3).
5. The wave-56 `mine-*` files are unfinished: that wave was stopped about six minutes into mining and its own record says
   "UNREVIEWED scratch: treat none of their numbers as findings" (`wave56-gate/_note.md`, section "STOPPED at the owner's
   request"). They show which questions were asked, not results.

## 1. The scripts

"Generic" = runs on any run for any bug. "Shape-bound" = generic frame, one bug's predicate. "One family" = tests or colours hard-coded.

### 1.1 Pool scripts (start from failing cells) — the rare and most reusable kind

| script | question | signal | output | lane? | generic? |
|---|---|---|---|---|---|
| `W52/native-near-misses.census.mjs` (66 lines) | which iOS/Android cells fail at SSIM ≥ 0.93, and why? | manifest `wpt.results[t].browserRef.diffs[p-ref]`: ssim, wptPass, presence/colour/coverageRatioFailed, semanticPresence, degenerate, novelInk, frame, colorDivergent; the other platforms' verdicts; `lossyReasons`, `nativeParity`, `postLoadExtracted`, `bidiBaked`, `counterStyleBaked` | 206 cells with a `failCause` | **yes, several** (fed wave-52 L2, L4, L8) | **generic**; the picker's closest ancestor. Hard-codes run and root |
| `W52/nnm-print.mjs`, `nnm-ink.mjs`, `nnm-lines.mjs`, `nnm-ir.mjs` | show one cell: flags / ink box per colour / text line bands / one IR line per component | manifest, PNG, IR | text | support for the above | generic |
| `W52/nnm-carriers.mjs` | reach of each proposed fix T1-T8 | IR shapes | carriers per fix | yes | shape-bound, several shapes in one file |
| `W52/web-tail.failing-cells.json` | the 164 failing web cells, sorted by SSIM with vetoes | manifest | JSON (I found no committed generator) | yes (web-tail lane) | generic data |
| `W56/cells.mjs`; `W54/`, `W55/snapshot-cells.mjs` | the scored-cell table | `score-gate.mjs` `loadRun` | TSV / JSON; the wave-56 one also lists failing tests with platforms side by side (592 cells, 269 tests) | input to all | generic |
| `W56/mine-inline-webtail.webfails.txt` (no script beside it) | web fails, grouped by whether natives fail too | cell table | `ALL3 …` rows | none (stopped) | generic |
| `W56/mine-instruments.covratio.mjs` | which cells fail only on the coverage-ratio veto? | coverageRatioFailed without the other vetoes, semanticPresence a/b % | table with ratio | none (stopped) | generic |
| `W56/mine-instruments.excl-disagree.mjs` | excluded tests whose platforms differ by > 0.1 | scoreExcluded, ssim | 8 of 74 tests | none; an instrument question | generic |

### 1.2 Shape censuses (start from a hypothesis)

All read per-test IR and join cells. All are shape-bound.

| script | shape asked about | lane |
|---|---|---|
| `W53/spaceless-soft-hyphen.census.py` | space-less strings holding U+00AD | wave-53 L2 |
| `W53/contents-root-background.census.mjs` | body-root carrying a BackgroundImage | wave-53 L3 (9 cells) |
| `W53/layout-degenerates.census.py`, `.census-anchor.py` | block-formatting box beside floats; anchor-in-multicol | wave-53 L4; the anchor half recorded as a wall |
| `W53/nested-list-extractor.census.mjs`, `.wire-census.py` | `<li>` whose close trigger sits in a nested list (reads WPT **source**) | wave-53 L1 |
| `W53/rtl-marker-bake.census.mjs`, `.padding-census.py`; `W54/rtl-marker-bake.census.mjs` | right-to-left list markers; padded bake roots | L1 in both waves (reverted, then redone) |
| `W53/display-table-body.census.py`; `W54/compose-table-body-cell.census.mjs` | `display: table` body | wave-53 L3 (Compose half reverted), wave-54 L2 |
| `W54/hyphenate-character.census.mjs`, `.b2-census.mjs` | the property, undecoded escapes, and **`<br>` with a wrong height** | wave-54 L3, the biggest lane of that wave |
| `W54/ua-heading-face.census.mjs`; `W55/ua-heading-margin.census.mjs` | headings without an author font size / margin | wave-54 L5 (+1), wave-55 L4 (all reverted) |
| `W54/web-out-of-flow-hyphen-box.census.mjs`, `web-root-separator.census.mjs` | word split by an out-of-flow box; adjacent inline roots | wave-54 L6 (5 predicted flips, all landed) |
| `W54/queue-scout-layout.census.mjs` | four shapes at once (containing block, float roots, zero gaps, content-box percent) | three briefs → wave-54 L4; float roots NO-GO |
| `W54/queue-scout-text-web.cjk-pin.census.mjs` | space-less CJK text on iOS | NO-GO |
| `W54/label-chrome-all-reset.census.mjs` | fixtures using `all` | wave-54 L7, no corpus cell |
| `W55/cbb-android.census.mjs` | percentage size + padding band | wave-55 L2 (+1) |
| `W55/positioned-parent-slot.census.mjs` | out-of-flow child of a positioned parent | wave-55 L3 (+1) |
| `W55/hyphen-ios-linebox.census.mjs` | text with declared `line-height: normal` | wave-55 L1 (reverted) |
| `W55/counter-suffix-rows.census.py`, `android-paint-order.census.mjs` | list-marker suffix rows; child over parent border | L5, L6: no flip predicted, correctness only |
| `W55/instruments.census.mjs` | proves an empty carrier set | L7, no cell |
| `W56/mine-bugs-gaps.{icb,phantom,transform,vflex}-census.mjs` | four BACKLOG sub-items | none (stopped). `transform` and `filter-clip` print 0 hits |
| `W56/mine-item0-…rtl-census.mjs` and `mine-w55-leftovers.rtl-band-census.py` | right-to-left box with unequal left/right border | none (stopped). **Two miners wrote the same census in two languages and found the same 8 tests** |
| `W56/mine-w55-leftovers.{b4-bail,rtl-oof}-census.py` | container with an out-of-flow child and a UA margin; RTL overlay children | none. `b4-bail` prints 0 documents |

A "0 hits" census is only worth something if its predicate can match at all. None of the zero-hit wave-56 scripts prints a
positive control (for example, how many documents were read; `transform-census` is the exception, it prints
`transformProps=138`). The picker should always print documents read and components tested.

### 1.3 Picture scripts ("look")

- Ink boxes per colour: `W54/queue-scout-layout.ink.py`, `W56/mine-bugs-gaps.inkbox.mjs`, `W52/nnm-ink.mjs`. **Same probe,
  written three times** with slightly different colour bounds. Generic; takes files or tests.
- Text line bands (runs of inked rows, with left/right edge): `W54/hyphenate-character.bands.py`,
  `W55/hyphen-ios-linebox.{linetops,pitch}.py`, `W56/mine-counters-multicol.inkcols.py`, `W52/nnm-lines.mjs`. Generic idea,
  mostly one-family code.
- Colour runs along one row/column: `W55/cbb-android.look.py`. One family.
- Ink the reference has and the capture lacks: `W54/queue-scout-layout.gaps-scan.py`. Section-bound, easy to generalise.
- Per-box position difference: `W56/mine-item0-…boxes.py`, `W54/…grid-safe.py`, `…float-rows-sim.py`. One family.
- Red where the reference has none: `tools/titan/red-square-census.mjs`, now `cell-census.mjs red-square`. Generic, shared,
  and it did produce a lane (the red-square class → wave-54 L4).

### 1.4 `snapshot-cells`, `briefs-audit`, `build-workflow`

- `briefs-audit.{pointers,anchors,cells}.mjs` (wave 55) check the finished briefs: do paths exist, does each `file:line` hold
  what is claimed, do quoted scores match the run. Not mining. Shared today as `doc-audit.mjs` (`tools/titan/GATE-TOOLKIT.md:51`).
- `build-workflow.js` fans out the builder lanes. The mining fan-out is only committed for wave 52
  (`W52/plan-workflow.js`): 14 family prompts, one of which is "regenerate the list … cluster the whole pool by mechanism …
  This lane is the wave's '+N cells' engine".

## 2. Signals that recur — compute once

| # | signal | source | seen in | today |
|---|---|---|---|---|
| S1 | scored cell table, before/after | `score-gate.mjs` `loadRun` | 52-56 | shared (`lanekit.mjs cells`) |
| S2 | **why** a cell fails: SSIM only, or which veto | manifest flags | 52, 56 | rewritten each time |
| S3 | which platforms fail together | S1 | 52, 54, 56 | rewritten |
| S4 | distance to the bar | ssim | 52, 54 | rewritten |
| S5 | IR shape → tests, split into failing / passing | per-test IR | every wave, ~25 scripts | walker shared (`lanekit.mjs docs`); shape is new each time |
| S6 | frame height/width capture vs reference | `diffs.frame` | 52, 56 (`phantom-census`) | rewritten |
| S7 | ink box per colour, and its offset from the reference | PNG | 52, 54, 56 | rewritten 3× |
| S8 | text line bands | PNG | 52, 54, 55, 56 | rewritten 4× |
| S9 | red where the reference has none | PNG | 49, 50, 54 | shared |
| S10 | extraction flags: lossyReasons, post-load, baked | manifest | 52 | rewritten |
| S11 | history: is the test already named, tried, a wall? | BACKLOG, old briefs, expectations | by hand, every wave | **no tool** |

Measured on `wave55-final` (592 failing cells, 269 tests):

- **Fail cause.** SSIM only: web 73, iOS 124, Android 117. Colour veto: 21 / 53 / 56. Coverage-ratio veto: 19 / 36 / 42.
  Presence veto: 16 / 18 / 17. **108 failing cells already have SSIM ≥ 0.95** and fail on a veto alone (63 coverage ratio,
  24 colour, 21 presence). (First matching veto in the order presence, colour, coverage ratio; the order used by
  `W52/native-near-misses.census.mjs`.) Ranking by SSIM alone would mislead on these.
- **Platforms together** (web/iOS/Android, by test): all three fail 119; both natives fail and web passes 81; only iOS 29;
  only Android 29; only web 7; others 4. All-three suggests an upstream cause (extractor, converter); both-natives suggests
  a twin gap in the two native renderers, where one idea wins two cells per test. These are leads, not proofs.

**Near-miss distance is a weak filter.** Starting SSIM of the cells actually won in waves 53-55:

| wave | won | tests | from ≥ 0.93 | 0.90-0.93 | < 0.90 |
|---|---|---|---|---|---|
| 53 | 13 | 6 | 2 | 0 | **11** (three root-background tests × 3 platforms, from 0.34-0.54, plus two) |
| 54 | 30 | 21 | 12 | 10 | 8 |
| 55 | 2 | 2 | 2 | 0 | 0 |

19 of 45 wins started below 0.90. A picker that keeps only cells ≥ 0.93 would have hidden most of wave 53.

## 3. What a lane brief needs

Sections found in the wave-54/55 briefs (and asked for in the wave-52 miner prompt, `W52/plan-workflow.js`):

1. Verdict and size: GO / GO-SMALL / NO-GO, effort S-L, number of units.
2. Targets: test, platform, score, visible defect, what the reference shows, role (target / watch / control).
3. Mechanism with `file:line`, the CSS rule, and the arithmetic of the defect.
4. Files owned, shared files touched, conflicts with other lanes.
5. Units, and what may be reverted without what.
6. Carriers: failing cells it can win **and passing cells it can break**, with the script that found them.
7. Predictions per cell: from → to, confidence, minimum score, what would refute it.
8. A picture check that says right or wrong independent of SSIM, and proof the check can fail.
9. Cells that will still be degenerate if they pass; walls; what was not verified.
10. Evidence pointers that are repo paths or gate cells, never a scratch folder.

The picker can supply 2 (without the visible defect), the test lists of 6, the evidence paths of 10, plus history. It cannot
supply 3, 4, 5, 8. It should say so instead of filling them in.

**Model: `W55/cbb-android.md`** (wave-55 L2). Its target table:

> | `filter-effects/backdrop-filter-nested-border-radius-clip-3 android f 0.9574` | P 0.9668, **GEOMETRY WRONG** (the revert) | **the 0(g) target** (U2, needs U1) |

Its hypothesis ruling, which is why the lane worked:

> **The hypothesis "the nested clip's second border band", ruled on.**
> - CONFIRMED in quantity: it is the second level's (#middle's) padding band, 10 + 10 per axis.
> - REFUTED in locus: the band is not lost in the containing-block channel.

Its prediction row and total:

> f 0.9574 → **P ≈ 0.999** (replay on Android's own re-laid probe pixels 0.9999 …) | MED-HIGH …
> **Totals.** Android +1 (1128 → **1129/1362**).

Result: P 0.9999. Note the size: an excellent 2-unit brief with 14 carriers for **one** cell.

## 4. Estimates and results

### 4.1 How an estimate was made

1. List target cells by name. 2. Census the shape for reach and risk. 3. Replay: edit the saved picture as the fix would,
and score it with the gate's metric; or use a sibling already correct on that platform; or an earlier device probe. 4. Give a
tier (HIGH, MED-HIGH, MED, MED-LOW, LOW). 5. The plan's headline counts HIGH + MED-HIGH; MED and MED-LOW make the ceiling;
LOW is listed, never counted (`W54/PLAN.md:195`, `W55/PLAN.md:536`).

### 4.2 How they came out

| wave | headline (HIGH + MED-HIGH) | ceiling (+ MED, MED-LOW) | won | source |
|---|---|---|---|---|
| 52 | about +19 / +27 / +26 (web/iOS/Android) = 72 | not computed here | 89 from rendering (18/35/36), + 13 from the scoring change; 8 lost, all announced | `docs/STATUS.md` wave 52 |
| 53 | 1 / 3 / 2 = 6 | 3 / 6 / 5 = 14 | 13 | `W53/PLAN.md:134` |
| 54 | 4 / 3 / 6 = 13 | 9 / 9 / 10 = 28 | 30 (11/6/13) | `W54/PLAN.md:195` |
| 55 | 0 / 0 / 2 = 2 | 0 / 4 / 5 = 9 | 2 | `W55/PLAN.md:536` |

(Wave 52's +75 net = 102 won − 8 lost − 19 passes that left the denominator.)

**Discrepancy to settle.** The task text gives the last four waves as +75, +13, +30, **+26**. The first three match waves 52, 53
and 54. The record for wave 55 is **+2** (`docs/BACKLOG.md:21-23`; pass totals 3,502 → 3,504, and my cell join agrees). I found no
source for +26. Falling returns are therefore steeper than the task assumes.

By tier, waves 53-55, from `expectations.json` joined to the cell tables:

| tier | predicted | won | with rows withdrawn or held before the final file added back |
|---|---|---|---|
| HIGH | 13 | 13 | 13 / 13 |
| MED-HIGH | 8 | 7 | 7 / 8 |
| MED | 16 | 11 | 11 / 20 |
| MED-LOW | 7 | 4 | 4 / 10 |

The last column adds wave 53's `bidi-lines-001` android (reverted) and wave 54's six `text-decoration-inset` flips (unit held
back), which the committed files no longer list as flips. **Caveat:** these files were edited after the device probe, so
this is not a clean before/after test, and the tier labels were given by the same process that later judged them.

What the misses were:
- Of the 16 misses in the last column, 15 were units **reverted or held back**, because another cell fell or the picture was
  wrong. Only one was a fix that shipped and fell short: `hyphenate-character-004` iOS, 0.9134 → 0.9477, predicted 0.979.
- The six inset flips were counted in two consecutive plans (waves 54 and 55) and won nothing either time.
- Ten of wave 54's 30 wins were not counted: they were listed LOW or LOW-MED. Nine came from the hyphenate-character lane,
  where one wrong rule (a `<br>` that ends a text line drawn 20 px tall) reached **18 tests**, several of them in unrelated
  sections. The census of a rule's reach held value the named targets did not show.
- Census errors run in the dangerous direction: wave 50 reported 9 tests where 22 were touched, and a claimed "+3" came in as
  +1 certain, a claimed "+6" as 0 of its own (`docs/BACKLOG.md:154-165`).
- Not every win is real: 11 of wave 52's 102 were degenerate on inspection.

### 4.3 The wave-52 pool brief, checked today

`W52/native-near-misses.md` §5 estimated +15 at HIGH/MED-HIGH (its own total; the T1-T7 rows sum to 16 including one MED
pair) and +17 speculative. State at `wave55-final`:

- T1-T7: all 16 named native cells pass. T12: both pass.
- **T8, T9, T10, T11: 15 cells still fail, unchanged.** The `W52/PLAN.md` §6 note called T10 and T11 "wave-53 lanes"; BACKLOG
  carries them at item 11(h). They were not staffed in waves 53-55.
  - T8 `css-values/attr-style-sharing-1`, `-3`: 4 cells (coloured inline tag drawn full width). Expected hard: 9 passing carriers.
  - T9 `css-images/gradient/gradient-{decreasing,increasing}-hue-lch`: 4 cells, 0.958, colour veto.
  - T10 `css-tables/fixup-dynamic-anonymous-*`: 5 cells (its iOS and Android rows minus one that already passed).
  - T11 `css-position/position-absolute-center-007`: 2 cells.

This is the best single test for the picker: on `wave55-final` it should surface T10 and T9 without being told.

### 4.4 How the BACKLOG lists candidates

`docs/BACKLOG.md` is 5,130 lines. "Next-wave obligations" (`:242`) comes first, then "Ranked queue (wave 51+)" (`:1274`), items
0-12 with lettered sub-items. An entry mixes mechanism, history, cells and what is closed, in prose; cells are cited as
`<run> <section>/<test> <platform> <P|f> <score>`. No field holds cells at stake, so the queue cannot be sorted by return, and
quoted scores age. Of 269 failing tests, 76 are named by full file name in BACKLOG and 139 in a wave 52-55 brief; 121 are in
neither. That undercounts: prose abbreviates families as "-002". Still, a large share has probably never been examined.

The wave instructions ask for little: "Mine before staffing: every lane brief names its target tests, current scores, and the
visible defect from the PNGs" (wave `SKILL.md` Phase 1). They do not ask for cells at stake or a ranking. Wave 55's seven
lanes were by its own words "the seven next-wave obligations" (`W55/PLAN.md` §5): leftovers of the previous wave. That is a
plausible reason for the falling return, on two waves of evidence, not a proven one.

## 5. Script lines per wave

`wc -l` over `.mjs .js .py .sh` in each plan folder, sorted by file name into classes (my classification; borderline files exist).

| class | 52 | 53 | 54 | 55 | 56 (stopped) |
|---|---|---|---|---|---|
| **mining: census + look** | 653 | 619 | 1,474 | 2,163 | 558 |
| replay / estimate | 0 | 218 | 776 | 1,020 | 0 |
| picture (geometry) checks | 0 | 598 | 1,060 | 2,921 | 0 |
| plan and landing machinery | 402 | 897 | 2,003 | 4,290 | 54 |
| skeptic and fix rounds | 65 | 0 | 5,149 | 19,254 | 0 |
| **plan folder total** | 1,120 | 2,332 | 10,462 | 29,648 | 612 |
| lane + gate folders | 8,935 | 3,641 | 12,262 | 8,128 | 368 |

- Mining is 7-27 % of plan-folder script lines before wave 56 (wave 52 is 58 %, since it had almost nothing else), and it
  fell to **7 %** in wave 55 while the total rose 26-fold from wave 52. Cells won over those waves: 102, 13, 30, 2.
- Script lines the picker removes directly are modest: the copied frame of each census ("about a third of each census's code",
  `tools/titan/lanekit.mjs` header) and the repeated ink / band / cell-table probes. My estimate: 700-1,200 lines a wave.
- The larger saving is indirect: checking cost is per lane, not per cell. Wave 55 spent about 37,800 script lines for 2 cells.
  Choosing lanes with more cells is worth far more than writing mining scripts faster.

## 6. What this means for the picker

1. Start from all failing scored cells, not from the queue. Use the queue only to annotate.
2. Print fail cause, platform pattern and distance for every group; do not filter by distance.
3. Rank by plausible cells, and print passing carriers beside it as the risk. A group with 2 to win and 27 to break
   (`flex-gap-decorations-006`, priced and declined repeatedly) must look bad.
4. Group on more than one signal. Shared IR shape is what every past lane rested on; section and file-name family are only hints.
5. Count tests **and** cells, and keep twin wins (both natives) visible.
6. Print three numbers, never one: cells in the group, a discounted estimate, and the basis ("shape only", "replay", "probe").
   A shape-only group has not earned even the MED tier (11 of 20 here).
7. Carry history: named before, tried and reverted (with the reason), recorded wall, unstaffed since wave N.
8. Separate three pools: cells to flip; passing-but-wrong pictures (no score return); vetoes that may be a measuring question.
9. Offer the look for each group: reference and capture paths, ink box, line bands, frame size. It shortens the brief; it does
   not replace opening the picture.
10. Always print what was read (run, documents, cells, skipped) and refuse on missing input.
11. Self-test on the past: `wave54-final` and `wave55-final` are on disk. Can it surface T9/T10, and would it have ranked
    wave 55's seven lanes low? `wave53-final` is not on disk; only its cell table is (`W54/cells-wave53-final.json`), so shape grouping
    cannot be replayed for wave 54's choice.

## 7. Unknown

- How long mining took, and what it cost in agent time: not recorded in these folders.
- How often a mined family was dropped before a brief existed: only NO-GO briefs and scouts are kept.
- Who wrote the wave-56 mining prompts, and their text: not in the folder.
- Which wave-54 rows changed tier when `expectations.json` was regenerated: the branch was squash-merged and git shows one version.

STATUS: COMPLETE
