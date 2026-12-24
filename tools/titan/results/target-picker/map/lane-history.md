# Past lanes, waves 52 to 56: what was predicted and what was won

A "cell" is one test on one platform. A "lane" is a group of tests one fix was aimed at. A "gate" is the closing device
check. "Wrong picture" means the cell passes but the wave's own review found the picture still wrong (the wave notes say
DEGENERATE). A "probe" is a partial device run before the gate. Machine-readable version, with every cell key and every
source line: `lane-history.json` beside this file.

## Totals

| wave | base run -> final run | predicted flips | gained | lost | net | gained with a wrong picture |
|---|---|---:|---:|---:|---:|---:|
| 52 | wave51-fix -> wave52-ship | 89 | 102 | 8 | +75 | 11 |
| 53 | wave53-open -> wave53-final | 14 | 13 | 0 | +13 | 0 |
| 54 | wave54-open -> wave54-final | 27 | 30 | 0 | +30 | 4 |
| 55 | wave55-open -> wave55-final | 9 | 2 | 0 | +2 | 0 |
| 56 | wave55-final -> none | none recorded | - | - | unknown | - |

- Wave 52's net is 102 - 8 - 19: besides the 8 losses, 19 passing cells left the denominator because their reference shows
  nothing. Only 89 of the 102 gains come from renderer changes; the other 13, and all 8 losses, come from corrected
  references on byte-identical captures (`score-ship-vs-calib.json`; wave52-plan/PLAN.md:708-715).
- **Wave 55 gained 2 cells, not 26.** The brief for this work says the last four waves gained +75, +13, +30, +26. The
  committed score file, the saved runs (re-scored here) and docs/STATUS.md:2876-2878 all say 2 gained, 0 lost. Where 26
  comes from is unknown; the nearest number is wave 54's count of gains whose picture was right (26 of 30).
- Five of the gains in waves 53 and 54 won back wave-52 losses: `display-contents-root-background` on three platforms
  (wave 53) and `flex-gap-decorations-033` on both natives (wave 54).
- Wave 56 has no lanes: planning was stopped after about six minutes and its opening run after 1 of 30 sections
  (read in the other session's wave56-gate/_note.md:112-129).

"Predicted flips" counts every cell a lane said would go from fail to pass, at any confidence, as it stood just before the
first device run that carried the lane. These numbers therefore already include what builders learned from replays on saved
pictures. Where the plan itself had a different number, it is in brackets below.

## Wave 52

**How lanes were chosen.** 14 read-only miner agents over the wave51-fix manifests and pictures, one per backlog queue family, three of them open-ended counts of failing cells (web tail, native near-misses at 0.93 or above, vertical text); a synthesizer kept at most 12 lanes ranked by expected cells per unit of effort; two plan skeptics.

**Cell-to-lane match.** mixed: recorded for L2 unpredicted gains, L6 counter-suffix, L8 hyphens, L10, L12 and the closing fix; own matching (exact predicted cell) for the rest.

| lane | cells targeted (failing) | predicted, by confidence | won | of which unpredicted | lost | outcome | main sources |
|---|---:|---|---:|---:|---:|---|---|
| L1 web-tail-colour-vt | 21 (21) | 21: 13 HIGH, 8 MED-HIGH | 21 | 0 | 0 | shipped | wave52-plan/PLAN.md:43; wave52-plan/PLAN.md:64 |
| L2 composed-canvas | 20 (20) | 20: 11 HIGH, 3 MED, 6 flip expected with a wrong picture | 22 | 5 | 0 | shipped | wave52-plan/PLAN.md:44; wave52-plan/PLAN.md:87; docs/STATUS.md:2586-2590 |
| L3 failure-ink | 4 (4) | 4: 2 HIGH, 1 MED-HIGH, 1 MED | 4 | 0 | 0 | shipped | wave52-plan/PLAN.md:45; wave52-plan/PLAN.md:142 |
| L4 small-fixes | 7 (3) | 3: 2 HIGH, 1 MED-HIGH | 3 | 0 | 0 | shipped (one planned hook withdrawn as not needed, PLAN.md:699-700) | wave52-plan/PLAN.md:46; wave52-plan/PLAN.md:179 |
| L5 extractor-cascade | 12 (9) | 9: 7 HIGH, 2 MED | 9 | 0 | 0 | shipped | wave52-plan/PLAN.md:47; wave52-plan/PLAN.md:219 |
| L6 counters-and-lists | 15 (13) | 10: 1 HIGH, 2 MED-HIGH, 6 MED-LOW, 1 MED | 11 | 1 | 0 | shipped | wave52-plan/PLAN.md:48; wave52-plan/PLAN.md:251; wave52-gate/_note.md:138-144 |
| L7 static-position | 31 (1) | 1: 1 MED-HIGH | 1 | 0 | 0 | shipped | wave52-plan/PLAN.md:49; wave52-plan/PLAN.md:297 |
| L8 vertical-wedges | 14 (14) | 10: 1 HIGH, 3 MED-HIGH, 2 MED, 2 MED-LOW, 2 LOW | 9 | 3 | 0 | shipped | wave52-plan/PLAN.md:50; wave52-plan/PLAN.md:340; wave52-gate/_note.md:145-151 |
| L9 inline-run-wall | 4 (4) | 3 [plan: 4]: 1 MED-HIGH, 1 MED, 1 MED-LOW | 2 | 0 | 0 | shipped | wave52-plan/PLAN.md:51; wave52-plan/PLAN.md:386; docs/STATUS.md:2571-2577 |
| L10 flex-nowrap-gaps | 7 (3) | 3: 1 HIGH, 1 MED-HIGH, 1 MED | 3 | 0 | 0 | shipped | wave52-plan/PLAN.md:52; wave52-plan/PLAN.md:420; docs/BACKLOG.md:3442-3447 |
| L11 all-reset-postload-colour | 16 (1) | 1 [plan: 0]: 1 MED | 1 | 0 | 0 | shipped | wave52-plan/PLAN.md:53; wave52-plan/PLAN.md:450 |
| L12 instrument-and-calibration | 18 (4) | 4: 4 MED | 13 | 9 | 8 | shipped (scorer and reference changes only) | wave52-plan/PLAN.md:54; wave52-plan/PLAN.md:483; wave52-plan/PLAN.md:708-715 |
| (not a lane) closing-gate fix aaf676c5, Android character-advance width | 0 (0) | 0: - | 3 | 3 | 0 | shipped | docs/BACKLOG.md:2266-2276; wave52-gate/_note.md:145-149 |

- L2 composed-canvas: flex-gap-decorations-034 on all three platforms was predicted here but was gained by the reference correction (L12). Four unpredicted gains (collapsed-border x3 web, cross-fade android) and one ring-fenced one (basic-blur ios).
- L6 counters-and-lists: The plan itself gave the native cssom cells MED; the pre-gate restatement lowered them to MED-LOW. All six landed. css3-counter-styles-008 ios/android (failing) left the denominator. counter-suffix android was an unpredicted gain.
- L7 static-position: The plan gives the 16 android and 12 web cells as name patterns; the individual names are our expansion against the scored corpus and the counts match (16 and 12). All 30 besides containing-block-002 were already passing.
- L8 vertical-wedges: The plan listed 14 predicted cells (005-008 at MED); the pre-gate restatement dropped 007/008 and lowered 005/006. 005/006 missed on both natives. The three hyphens gains were unpredicted; a remove-the-unit device run attributes them to this lane (the closing advance-width fix was present in both arms; the two android cells had already passed in the first closing attempt, before that fix).
- L9 inline-run-wall: The plan also gave hanging-punctuation-inline-001 android a flip (the lane row lists +1 MED-HIGH, +1 MED-LOW, +2 MED over four cells); the pre-gate restatement withdrew it and it fell 0.9495 -> 0.9452. block-ellipsis-032 rose to 0.9457 and stayed failing, a repeat of a wave-50 miss.
- L10 flex-nowrap-gaps: flex-gap-decorations-027 natives needed L2 as well; counted here, where the plan listed them.
- L11 all-reset-postload-colour: The plan predicted 0 flips (correctness work); has-visited ios was added in the lane restatement before the gate.
- L12 instrument-and-calibration: No renderer change: re-scoring byte-identical captures against corrected references gives these 13 gains and 8 losses. Two losses (033 natives) were pre-registered in the plan; the other six were declared before the closing gate, not at plan time. A further 19 passing cells left the denominator as absence-only (tests whose reference shows nothing).
- (not a lane) closing-gate fix aaf676c5, Android character-advance width: Written to repair five cells lost at the first closing attempt; flipped these three as a side effect. hyphens-punctuation-001 and hyphens-span-001 android also need lane L8.
- Predicted and not won: `css-gaps/flex/flex-gap-decorations-034.html|web` (L2), `css-gaps/flex/flex-gap-decorations-034.html|ios` (L2), `css-gaps/flex/flex-gap-decorations-034.html|android` (L2), `css-writing-modes/ch-units-vrl-005.html|ios` (L8), `css-writing-modes/ch-units-vrl-006.html|ios` (L8), `css-writing-modes/ch-units-vrl-005.html|android` (L8), `css-writing-modes/ch-units-vrl-006.html|android` (L8), `css-overflow/line-clamp/block-ellipsis-032.tentative.html|android` (L9).

## Wave 53

**How lanes were chosen.** Seven family briefs drawn from the backlog: cells wave 52 had touched, passed with a wrong picture, or lost to the reference correction, plus named queue items and known-broken entries.

**Cell-to-lane match.** recorded (docs/STATUS.md:2647-2664 names the lane for each gain).

| lane | cells targeted (failing) | predicted, by confidence | won | of which unpredicted | lost | outcome | main sources |
|---|---:|---|---:|---:|---:|---|---|
| L1 lists-bakes | 8 (1) | 1: 1 MED-LOW | 0 | 0 | 0 | shipped in part: nested-list unit kept; right-to-left marker unit REVERTED at the probe run (markers drawn on the wrong rows although the score rose) | wave53-plan/PLAN.md:128; wave53-plan/PLAN.md:154; docs/STATUS.md:2667-2673 |
| L2 soft-hyphen | 11 (8) | 2: 1 MED-HIGH, 1 MED | 2 | 0 | 0 | shipped | wave53-plan/PLAN.md:129; wave53-plan/PLAN.md:364; docs/STATUS.md:2651-2655 |
| L3 canvas-root | 12 (9) | 9: 3 HIGH, 4 MED, 2 MED-LOW | 9 | 0 | 0 | shipped in part: canvas background unit kept; Android table-body unit REVERTED at the probe run (drew an extra empty cell) | wave53-plan/PLAN.md:130; wave53-plan/PLAN.md:502; docs/STATUS.md:2655-2669 |
| L4 float-avoid | 6 (2) | 2: 2 HIGH | 2 | 0 | 0 | shipped | wave53-plan/PLAN.md:131; wave53-plan/PLAN.md:675; docs/STATUS.md:2661-2664 |
| L5 harness-hygiene | 0 (0) | 0: - | 0 | 0 | 0 | shipped (harness only, no cells targeted) | wave53-plan/PLAN.md:132; wave53-plan/PLAN.md:791 |

- Predicted and not won: `css-text/bidi/bidi-lines-001.html|android` (L1).

## Wave 54

**How lanes were chosen.** Ten briefs: the units wave 53 reverted, the backlog obligations it left, and two scouts (layout; text and web) that ranked new failing families over the wave53-final run using simulations and replays on saved pictures.

**Cell-to-lane match.** recorded (docs/STATUS.md:2705-2764 names the lane for each gain).

| lane | cells targeted (failing) | predicted, by confidence | won | of which unpredicted | lost | outcome | main sources |
|---|---:|---|---:|---:|---:|---|---|
| L1 rtl-marker-bake | 5 (1) | 1: 1 HIGH | 1 | 0 | 0 | shipped (redo of the unit reverted in wave 53) | wave54-plan/PLAN.md:187; wave54-plan/PLAN.md:228; docs/STATUS.md:2708-2715 |
| L2 table-body-cell | 1 (0) | 0: - | 0 | 0 | 0 | shipped (redo of the unit reverted in wave 53; passing-but-wrong picture became right) | wave54-plan/PLAN.md:188; wave54-plan/PLAN.md:379; docs/STATUS.md:2715-2720 |
| L3 hyphenate-character | 46 (26) | 13 [plan: 9]: 2 MED-HIGH, 4 MED, 2 MED-LOW, 2 LOW, 3 LOW-MED | 16 | 5 | 0 | shipped | wave54-plan/PLAN.md:189; wave54-plan/PLAN.md:486; docs/STATUS.md:2720-2737 |
| L4 oof-layout | 29 (12) | 7: 3 HIGH, 2 MED-HIGH, 2 MED | 6 | 0 | 0 | shipped in part: containing-block and zero-gap units kept; the Android content-band unit REVERTED at the probe run (cell passed with the wrong geometry) | wave54-plan/PLAN.md:190; wave54-plan/PLAN.md:667; docs/STATUS.md:2737-2751 |
| L5 ua-heading-face | 7 (7) | 1 [plan: 7]: 1 HIGH | 1 | 0 | 0 | shipped in part: iOS unit HELD before landing, taking six predicted flips with it | wave54-plan/PLAN.md:191; wave54-plan/PLAN.md:832; wave54-plan/PLAN.md:1632-1636 |
| L6 web-tail | 27 (7) | 5: 3 HIGH, 1 MED-HIGH, 1 MED | 6 | 1 | 0 | shipped | wave54-plan/PLAN.md:192; wave54-plan/PLAN.md:924; docs/STATUS.md:2755-2764 |
| L7 label-chrome | 0 (0) | 0: - | 0 | 0 | 0 | shipped (test tooling only, no cells targeted) | wave54-plan/PLAN.md:193; wave54-plan/PLAN.md:1049 |

- L3 hyphenate-character: Seven of the gains (clip-path-filter-order x3, balance-grid-container web, three backdrop-filter android) come from one unit, the zero-height line break (U3), which touches 18 documents and has nothing to do with the lane name. The plan as first written had 9 of the 13 predicted flips; replays during building raised clip-path-filter-order x3 and balance-grid-container web from "may move" to "flip" before any device run. The three backdrop-filter android cells were listed only as "may move". Miss: hyphenate-character-004 ios, lost to this lane's own unit U3b (0.9742 without it, 0.9477 with it).
- Predicted and not won: `css-text/hyphens/hyphenate-character-004.html|ios` (L3), `css-text/hyphens/hyphenate-character-002.html|web` (L3), `filter-effects/backdrop-filter-nested-border-radius-clip-3.html|android` (L4).

## Wave 55

**How lanes were chosen.** All lanes taken from the backlog obligations wave 54 left behind (defects named under shipped or reverted code). Failing families were not mined; the known family css-writing-modes/abs-pos-border-offset was left unstaffed.

**Cell-to-lane match.** recorded (docs/STATUS.md:2903-2926).

| lane | cells targeted (failing) | predicted, by confidence | won | of which unpredicted | lost | outcome | main sources |
|---|---:|---|---:|---:|---:|---|---|
| L1 hyphen-ios-linebox | 14 (3) | 1: 1 MED | 0 | 0 | 0 | REVERTED at the first probe run: hyphenate-character-002 ios fell from pass 0.9534 to fail 0.9165 | wave55-plan/PLAN.md:569; wave55-plan/PLAN.md:639; wave55-gate/_note.md:89-92 |
| L2 cbb-android | 14 (5) | 1: 1 MED-HIGH | 1 | 0 | 0 | shipped (redo of the unit reverted in wave 54) | wave55-plan/PLAN.md:570; wave55-plan/PLAN.md:793; docs/STATUS.md:2903-2912 |
| L3 positioned-parent-slot | 9 (3) | 1: 1 MED-HIGH | 1 | 0 | 0 | shipped | wave55-plan/PLAN.md:571; wave55-plan/PLAN.md:950; docs/STATUS.md:2920-2926 |
| L4 ua-heading-margin | 8 (8) | 6: 3 MED, 3 MED-LOW | 0 | 0 | 0 | REVERTED at the first probe run: 005/006 stayed failing on both natives (heading 5 px high); 014 passed on both natives but with the wrong letter shapes, and was withdrawn | wave55-plan/PLAN.md:572; wave55-plan/PLAN.md:1082; wave55-gate/_note.md:93-99 |
| L5 counter-suffix-rows | 5 (1) | 0: - | 0 | 0 | 0 | shipped (picture corrections on passing cells) | wave55-plan/PLAN.md:573; wave55-plan/PLAN.md:1233; wave55-gate/_note.md:106-113 |
| L6 android-paint-order | 26 (4) | 0: - | 0 | 0 | 0 | shipped (picture corrections on passing cells) | wave55-plan/PLAN.md:574; wave55-plan/PLAN.md:1396; wave55-gate/_note.md:116-118 |
| L7 instruments | 0 (0) | 0: - | 0 | 0 | 0 | shipped (test tooling only, no cells targeted) | wave55-plan/PLAN.md:575; wave55-plan/PLAN.md:1548; wave55-gate/_note.md:119 |

- Predicted and not won: `css-text/hyphens/hyphenate-character-004.html|ios` (L1), `css-text-decor/text-decoration-inset-005.html|ios` (L4), `css-text-decor/text-decoration-inset-006.html|ios` (L4), `css-text-decor/text-decoration-inset-014.html|ios` (L4), `css-text-decor/text-decoration-inset-014.html|android` (L4), `css-text-decor/text-decoration-inset-005.html|android` (L4), `css-text-decor/text-decoration-inset-006.html|android` (L4).

## How reliable were the confidence labels

| label | predicted | won | missed |
|---|---:|---:|---:|
| HIGH | 51 | 51 | 0 |
| MED-HIGH | 26 | 25 | 1 |
| MED | 32 | 27 | 5 |
| LOW-MED | 3 | 2 | 1 |
| MED-LOW | 17 | 10 | 7 |
| LOW | 4 | 2 | 2 |
| flip expected with a wrong picture | 6 | 3 | 3 |

The labels are those in force just before the device run, so they are flattered by the replays done while building. This is
not evidence that a label given at picking time would hold as well. The six wrong-picture predictions are lane L2 of wave
52; the three misses there were won anyway, by the reference correction.

## What the won cells looked like before the fix (renderer gains only, 134 cells)

| score before | cells |
|---|---:|
| below 0.90 | 33 |
| 0.90 to 0.93 | 19 |
| 0.93 to 0.95 | 42 |
| 0.95 or more (failed on a veto, not on score) | 40 |

They cover 75 distinct test-in-wave pairs: 57 cells came from tests won on all three platforms at once, 42 from tests won on
two, 35 from tests won on one. (Counted here from the committed score files.)

## Which kinds of lane paid off

This grouping is our reading of the table, not something the waves recorded.

1. **One cause shared by many failing cells, usually in the shared upstream step (converter, extractor, test-page canvas).**
   Best return. Wave 52 L1 (21), L2 (22), L5 (9), L6 (11); wave 53 L3 (9 of 13); wave 54 L3 (16 of 30) and L6 (6). In wave
   54 L3, seven of the 16 came from one unit (a line break that wrongly added a blank line) and lie in css-masking,
   css-multicol and filter-effects, not in the lane's own section.
2. **A single native near-miss or container-rule bug.** One to six cells each, reliable: wave 52 L3, L4, L7, L10; wave 53 L2,
   L4; wave 54 L4; wave 55 L2, L3.
3. **Text metrics and line layout on the natives.** Mixed, and the main source of misses and reverts: wave 52 L8 and L9 missed
   five predicted cells, wave 54 lost `hyphenate-character-004` ios to its own unit, wave 55 L1 and L4 were both reverted
   (0 of 7).
4. **Redoing a reverted unit.** At most one cell each: wave 54 L1 (1) and L2 (0), wave 55 L2 (1).
5. **Picture corrections on passing cells, and tooling.** No cells by design: wave 53 L1 (its one MED-LOW flip went with a reverted unit), L5; wave
   54 L2, L7; wave 55 L5, L6, L7.

Wave 55 is the clearest contrast: all seven lanes were defects left over from wave 54, only two of its nine predicted flips
landed, and three lanes predicted no flip at all. Waves 52 and 54, which at least partly searched the failing
cells for shared causes, gained the most. That is four waves, so a pattern, not proof; wave 52 also had twelve lanes.

## Limits of this table

- Wave 52 targets and predictions were transcribed by hand from the plan table and build-v2-result.json. Its passing targets
  are not complete (two lanes name groups such as "seven twins" without listing them).
- For most wave 52 cells the lane is inferred because the lane had predicted that exact cell; the wave does not state it.
  `flex-gap-decorations-027` on the natives needed two lanes and is counted once, under L10.
- For wave 52, "failing" targets are the predicted flips plus the other targets the plan states as failing.
- Our 56 HIGH or MED-HIGH flips for wave 52 do not match the plan's own "roughly +19 / +27 / +26" (PLAN.md:722-724). Not
  reconciled.
- The base and final runs of waves 52 and 53 and the base run of wave 54 are no longer on disk, so their flips were read from
  the committed score files, not re-scored. Wave 55 was re-scored from the saved runs and agrees.
- Lane cost was not recorded in comparable units (only S / M / L), so return per effort cannot be computed.

STATUS: COMPLETE
