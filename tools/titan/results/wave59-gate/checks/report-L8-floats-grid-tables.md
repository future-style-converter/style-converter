# Check of lane L8-floats-grid-tables (wave 59)

Tree: (lost with the restart) trees/L8-floats-grid-tables (8 commits on 49faae605).
All scratch output: (lost with the restart) check-L8-floats-grid-tables/

## Method
- Own documents, never the builder's: CSS fixtures converted with the tree's converter (b2/, b3/, u2/), and hand-written
  documents in the shape of the corpus pages for U1 and U4. The same CSS as an HTML page, drawn by hidden Chrome
  (shot.cjs, puppeteer headless) at 390 x 710, is the judge.
- Each document drawn with the lane code AND with the base code (runtimes/ restored to campaign/wave59, then put back)
  on the Mac replay (iOS) and on the lab emulator (Android): m2/d2, m3/d3 = lane; m2base/d2base, m3base/d3base = base.
- Scorer of the harness (diffComposedVsRef of tools/titan/inject-wpt-block.mjs, score.mjs here) on my own drawings of
  the claimed cells (m4/, d4/).
- Corpus scans of my own (scan.py, scan8.py) over the 1435 documents of wave58-final.

## Scores of the claimed cells (my drawings, harness scorer, no veto fired)
| cell | recorded wave58-final | now |
|---|---|---|
| CSS2/abspos/between-float-and-text ios (Mac replay) | fail 0.9237 | pass 0.9990 |
| CSS2/abspos/between-float-and-text android | fail 0.9541 | pass 0.9981 |
| css-values/calc-height-table-1 android | fail 0.9189 | pass 0.9996 |
Others that move, all still passing: hypothetical-inline-alone-on-second-line ios 0.9922 -> 0.9987, android 0.9852 -> 0.9975;
calc-size-grid-repeat ios 0.9751 -> 0.9992, android 0.9743 -> 0.9984; adjoining-float-nested-forced-clearance-003
ios 0.9605 -> 0.9990, android 0.9828 -> 0.9981; descendant-static-position-002/-004 ios 0.9955/0.9970 -> 0.9995.
Unchanged pictures (byte-equal): adjoining-float-nested-forced-clearance, adjoining-float-new-fc, the two css-contain grid
pages (both platforms), descendant-static-position-002/-004 android, calc-height-table-1 ios.
The iOS numbers are from the Mac replay, not from a simulator.

## Verdicts
- U1 after-the-line: HOLDS. Five own variants (u1-5way.png): visible text + abs + float, host margin-top -10 with a float
  margin, two-line text + abs, host margin-left with float before abs: all four handled ones equal Chrome on both
  natives, all wrong at base. Page with three floats, clear and an abs with top: refused, byte-equal to base on both.
- U2 flex-auto-margins: DEFECT (see must-fix 1). 37 own cases. Right on both natives, wrong at base: hidden sibling, gap,
  space-between, flex-end, fixed margin on the other side, cross axis (one side, both, not stretched, align-items centre),
  column, column + rtl, rtl row (both sides), abs sibling, nested flex, max-width on iOS, min-height column on Android.
- U3 table-column-text: HOLDS (corpus cell only; scored 0.9996, picture opened).
- U4 known-float-context: HOLDS. Three own documents (two floats + clear + later float; nested margins + bottom margin;
  floats that do not fit beside each other): equal Chrome on both, changed against base (u4-3way.png).
- U5 grid-stretch-width: HOLDS on iOS (borders, margin, span over a gap, justify-self start, rtl, justify-items centre:
  u5-3.png equal Chrome). Its comment about Compose is not true for my document (should-know).
- U6 fewest-auto-fill: DEFECT (must-fix 2). Five of seven cases right (one track, two tracks + gap, padding, max-content).
- U7 abspos-grid-tracks: HOLDS. repeat(2,1fr) + gaps + padding, 0.5fr, auto + fr, named areas, unknown name, auto-width
  grids: equal Chrome on both. Remaining wrong cases are unchanged from base (should-know).
- U8 shared-table-columns: HOLDS. Own table (three columns with spacing, cell padding, uneven rows, table border, one
  row, vertical-align) equals Chrome on Android (u8-2.png).

## Must-fix
1. U2: auto margins spread the items of a flex box that the runtime draws wider than Chrome does (shrink-to-fit boxes).
   Base had the items at Chrome's places; the lane moves them to the far end.
   Repro: b3/u2c/fixture.json (cases L01, L04, L06), pictures u2c-base-ios.png and u2c-base-droid.png
   (Chrome | base | lane).
   - `float:left; display:flex` with children 50px, 50px `margin-left:auto`, 50px in a 300 px block: Chrome items at
     0/50/100; iOS and Android lane 0/200/250 (base 0/50/100).
   - `display:inline-flex` in a block: iOS lane 0/200/250 (base 0/50/100; Android right).
   - `display:flex; max-width:200px`: Chrome 0/100/150; Android lane 0/200/250 (base 0/50/100; iOS right).
   Also top-level inline-flex on iOS (b2/u2b K09).
2. U6: GridFewestRepeat fixes the grid at one repetition although the fit-content box has a width of its own.
   Repro: b2/u6/fixture.json F03 (`width:fit-content; min-width:200px` around `repeat(auto-fill, 50px)`) and F07
   (`min-width:100%` in a 260 px parent). Chrome: 4 and 5 columns, grid 200 / 260 px wide. Lane, both natives: grid 50 px
   wide, one column, four rows (u6-3.png). Base was wrong too, in another way (Android grid as wide as the page, iOS grid
   not drawn). The comment "the width a fit-content box gets from such a grid is known before layout: one repetition" is
   false when the box declares a minimum.

## Should know
- No test guards the renderer wiring of U2/U7 on Compose: see mut-kt.log if present (call sites removed, helper tests).
  The note's "every repair taken out at its call" is not exact: red.py disabled U2, U3, U7, U8 inside the helper files.
- U2 twin difference: a column with `min-height` (no height): Android gives the free space to `margin-top:auto`, iOS
  does not (L08). Wrapping lines keep the old rule on both (as the note says). Android ignores row-reverse and
  column-reverse with or without auto margins (older fault, K01/K05).
- U7: with `justify-content:center` and auto tracks without items the child still stands at the grid's corner on both
  (G03, same as base): tracks become 0 px but the content offset is not applied. iOS: an fr row in a grid of automatic
  height is not resolved (G06/H03: Android right, iOS child at the top or not visible, as at base).
- U5: "Compose's GridRenderer fills the cell already" does not hold for b3/u5: on Android the empty bordered items are
  as wide as their borders and the items with a background are not drawn (unchanged from base); iOS is right now.
- U5 and U8 only run in capture mode; a host app does not get them.
- carriers.json and the scans agree with mine: no corpus document carries U2; 2 carry U7 (unchanged); 1 carries U6.
- Fixture baselines with a flex item with an auto margin (my scan): spacing-all, spacing/margin-basic,
  spacing/audit-phase12, layout/flex-parent-with-margin-children; as the note lists.
- No scratchpad path, stray file or test-specific code in the diff.
