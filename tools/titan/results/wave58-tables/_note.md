TREE: $LAB/trees/L7-tables

Lane L7-tables, branch `wave58/L7-tables` on `campaign/wave58`. Items: 58.22, 58.6, the Tables bullet of 58.40.
Eight units, one commit each. Compose and SwiftUI only: no web, extractor or wire change. K = runtimes/compose main
source, I = runtimes/swiftui source. SSIM is the picture lab's, before -> after (before = wave57-final's pictures).

Test runs: Compose `*.table.* *.borders.* *Shadow* *RootFloatForest* *Contents*` 371 tests, 0 failures (02:54, before the
last edit of U6). Swift, 14 classes: 89 tests, 2 failures (03:08): TableContentsFixupTests/testTheRowsAreAsHighAsTheirCollapsedMargins
(a real defect, fixed after the run, see U6) and TableCaptionWrapperRasterTests/testTheOtherNegativeMarginsOfTheFamilyLookTheSame
(an old pin of the defect U6 removes, moved). iOS lab over ALL 1435 documents: 21 pictures changed; 19 clearly, all of them carriers; 2 by
sub-threshold pixels (two backdrop-filter documents), which replays do by themselves.

## U5 border palette (58.6)
Wrong: inset, outset, groove and ridge had an older Chromium rule (`<table border>` 84/0, Chrome 155 draws 168/84; #008000
light side 008000 for 00d400). Changed: BlinkBorderShade.{kt,swift}: the rule read off Chrome's pixels for 12,000 colours; it
depends on luminance only. No fit to a test picture. Proof: border-color-currentcolor .9914->.9961 / iOS .9922->.9969, nth-child-of-attr-largedom .9848->.9970 / .9863->.9981,
flex-gap-decorations-023 .9548->.9558 / .9542->.9555. Pins of the old rule moved: BorderShadeBlinkGateTest (rewritten), BorderFidelityWave3Test
(light band), BorderFidelityWave4Test (black), OutlineShadeDelegationTest (black), BordersTests (testBlinkBorderPalette, testShadePalette,
testShadeBlinkModelDivergesFromFlatMultiplier).

## U2 collapsed borders of rows, groups and columns; paint order
Wrong: only cells and table competed, only with a span; the lines were painted with their own cell, so a neighbour covered them. Changed: CollapsedTableBands (new),
TableCellLayers (new), CollapsedBorderConflict, TableSpanGrid, TableSpanLayout. CSS 2.1 17.6.2.1 and Appendix E: lines above block
backgrounds, below inline content. Cells without vertical-align stand in the middle of the row.
Proof: paint-phase-001 .9702->.9967 (Android; iOS had 5000 red px, none now), -002 .9534->.9967 (Android), color-change-with-compositing .9826->.9965 / .9860->.9956,
remove-row-group iOS .9853->.9997, border-conflict-resolution corners right (.9860->.9868 / .9827->.9808: one word 1 px lower on iOS).

## U1 inset shadow
Wrong: an inset shadow was measured from the border edge; css-backgrounds-3 6.1.1 says padding edge. Changed: InsetShadowPainter.kt + ShadowConfig.withBorderBands, BoxShadowApplier.swift + StyleBuilder.swift.
Proof: box-shadow-001 1200 red px -> 0 on both. ShadowMarginBoxTest moved: the painter captures two bands.

## U3 floated tables
Wrong: a float row needs every size; empty tables had none. Changed: FloatedTableSize (new), call site in RootFloatForest. Proof with U2:
border-conflict-style-107 .3123->.9967 Android, .6230->.9974 iOS: one green square, no red.

## U4 absolute table width
Wrong: an absolute table with text took one long line, wider than its containing block. Changed: AbsposTableLimit (new). Proof: absolute-tables-008 .9752->.9984 Android;
-008 -010 -011 .9760->.9992 iOS.

## U6 table contents
Wrong: `display: contents` rows/cells, loose blocks in a row and loose text in a table had no anonymous boxes; `overflow: auto`, columns and `top: 100%` of a row
were applied to tables. Changed: TableContentsFixup (new), first in the table chain of both ComponentRenderers. Proof: display-contents-tr-001 .9920->.9972 / .9924->.9981 (one word, was two lines), td-001 .9753->.9775 (all four
letters) / .9762->.9767, position-relative-008 iOS .9558->.9992, with-table4 Android .9935->.9998, anonymous-table-ws-001 .9937->.9979 Android,
s-11-1-1b-003/-004: whole 20 px square on both (SSIM .9908->.9889 / .9917->.9898: the reference page has the square elsewhere; ours now equals Chrome's picture of the TEST and the web runtime's).
anonymous-table-cell-margin-collapsing iOS .9703->.9974 (150 px high before, 100 x 100 now, like the reference). Two earlier versions were wrong and changed:
200 px high (blocks joined without one margin), then a red half (the second row had no width); the last one gives every row the width of the one column.

## U7 cells of a one-row table (Compose only; iOS does it already)
Wrong: the first cell filled the row and pushed the next one out. Changed: TableCellHug.isAutoRow. Proof: baseline-empty-cell-001 .9966->.9974, both cells there. TableCellHugTest `everyRealTable_followsItsHost_noHug` no longer lists that document: the pin held the lost cell.

## U8 text column to the nearest pixel (SwiftUI only)
Wrong: a Text box is rounded up; two 26.2 px columns gave a table 70 px wide, Chrome draws 68. Changed: CalcHeightCells.swift columnWidth/ColumnText, one call at the Text; only for the generated columns of CalcHeightCells.
Proof (U5 + U8): calc-height-table-1 iOS .9026->.9997. The Compose half had no effect on the picture and was taken out (see Corrections).

## The last Android pictures (drawn 04:41 from the final code, sheet looked at)
percentage-sizing-of-table-cell-children-006: the old picture again (836 pixels unlike the reference, as before; .9967). anonymous-table-cell-margin-collapsing and position-relative-008: unchanged and right.
display-contents-tr-001 .9920->.9972 (one word on one line), td-001 .9753->.9775 (all four letters), box-shadow-001 no red (2036->836 px).
calc-height-table-1 .9023->.9189: the colours of U5 only, still 70 px wide; the file is byte for byte the one drawn without U8, so U8 is dropped on Android.

## Cells that should now pass
CSS2/borders/border-conflict-style-107.html ios, android; css-values/calc-height-table-1.html ios. Android of the latter still fails (.9189).

## Unrun tests
Compose `*.table.* *RootFloatForest* *.borders.* *Shadow*` (359 tests) and the four Swift classes CollapsedTablePaintTests, TableContentsFixupTests, CalcHeightCellsTests, TableCaptionWrapperRasterTests (22 tests)
ran on the final tree at 04:43 without a failure. Not run on it: BordersTests and the other Swift classes. Each class, and the one line that must make it fail:
- CollapsedTablePaintTests (Swift), CollapsedTableBandsTest (Kotlin): U1 `ShadowConfig.withBorderBands` returns `this` / StyleBuilder passes `borderBands: EdgeInsets()`;
  U2 `TableCellLayers.isBackgroundOnly` returns false (paint order), `CollapsedTableBands.onHorizontal` and `onVertical` return no edges (`a wider row, group or column wins its own lines only` /
  testAWiderRowGroupOrColumnWinsItsOwnLinesOnly; seen failing on Compose at 04:16), `TableCellLayers.offsets` with share 0 (td centred);
  U3 `FloatedTableSize.measured` returns null; U4 `AbsposTableLimit.resolve` returns its argument / nil.
- TableContentsFixupTests, TableContentsFixupTest: U6 `TableContentsFixup.resolve` returns its argument / nil at once; for `...CollapsedMargins` / `empty blocks in a row ...`: `columnWidth` returns 0.
- TableCaptionWrapperRasterTests/testTheOtherNegativeMarginsOfTheFamilyLookTheSame: `isInapplicable` returns false for OverflowX/Y.
- BorderShadeBlinkGateTest, BorderFidelityWave3Test, BorderFidelityWave4Test, OutlineShadeDelegationTest, BordersTests: U5 drop the dark-colour branch of `BlinkBorderShade`.
- TableCellHugTest/oneRowOfAutoCells_hugs: `isAutoRow` returns false. ShadowMarginBoxTest.
- CalcHeightCellsTests/testTheColumnsAreAsWideAsTheirText: `columnWidth` returns the ceiling.
Seen failing before the fix: testTheRowsAreAsHighAsTheirCollapsedMargins (100x50 at 03:08, without `columnWidth`).

## Fixtures whose baselines may move (not touched)
U5: every fixture with inset, outset, groove or ridge: visual-test.json, visual-test-controls.json, components/FormInput.json, properties/borders/{border-style,border-styles,outline,audit-phase12}.json, fidelity/*.combos.json, fidelity/pairwise/pairs-01..05.json.
U1: inset shadow with a border: visual-test.json, visual-test-controls.json, components/FormInput.json, fidelity/{layout,performance,transforms,paging,experimental,animations,counters,print,math,color,lists,navigation,shapes}.combos.json, pairs-02.json.

## Risks
- U2 rewrites every collapsed table with a painted line; documents of 31 carriers were drawn on Android and all on iOS, other pages not.
- border-conflict-resolution iOS -.0019 (one word 1 px lower), s-11-1-1b-003/004 -.0019 (reference differs), direction-upright-002 Android .5875->.5859 (fails anyway).
- TableCaptionWrapperRasterTests is touched by lane L14 too (another line).

## Dropped (58.40, Tables): no corpus document shows any of the three, so no picture can prove them
- half-border rule for a page-level or positioned table: the one document with a size and a frame is a child in flow and right.
- row background in the gaps: all painted rows of the corpus have one cell. Rule for later: 17.5.1, a row's background is painted cell by cell.
- loose parts between other content: the one document (static-inside-table-cell) is right on both.

## For the next wave
- vertical tables (lane L6), s-11-1-1b-005 (58.4, L1), mitred corners of ridge and inset borders in border-color-currentcolor, `#` th in largedom not bold and centred.
- absolute-tables-006: the document lacks the inner table its script makes. s-11-1-1b-002: the reference differs from the test.
- calc-height-table-1 on Compose: each column is 27 px for 26.2 px of text; a layout box around the Text did not narrow it, find what sets the column width.
- Compose auto-width tables of several rows have no common column plan; a caption is not centred over a narrower table; rows of `table-cell` boxes without a row do not take a percentage height (percentage-sizing-of-table-cell-children-006 is kept on its old path for that).
- collapsed-border-positioned-tr-td Android: 1 px rounding.

## Corrections
- U2, no test where a band wins: right, the old claim about `onHorizontal` was false (the cell wins there with or without bands). New test in both twins on a made 2 x 2 table, since no corpus page
  has such a band: a row, a row group, a column and a column group each win somewhere by width or, at equal width, by the order of rule 4; expected lines of all four cells are listed.
  Compose: passes; with `onHorizontal`/`onVertical` emptied it fails (all lines 2 px black).
- U2, unlike twins in `isBorderBand`: the same rule on both now. "sized" needs at least one cell and a height on every one; a background must be readable and have alpha 0 (a dynamic colour keeps the old path).
  The corpus has one background value on such boxes, a static transparent one.
- U4, inherited font: `AbsposTableLimit.resolve` takes the inherited font size as the width of a letter, and leaves the table alone when the containing block or a box on the way down declares a font. Tests in both twins.
  None of the five carriers declares a font.

- U6, Android pictures: drawn, all as wanted (above). U8 on Android: dropped, it changed nothing; the unit's commit is iOS only now, and carriers.json with it.
- iOS lab over all 1435 documents on the final code (04:35): the same 19 pictures change clearly, equal pixel for pixel to the checker's; 7 more by sub-threshold pixels (at most 55 px, in documents without a table), a number that varies from replay to replay.
- Not redrawn on Android after these corrections: the U2 and U4 carriers outside the seven documents. The predicate reads the one corpus value as before, and no U4 carrier declares a font.
- The Swift band test was not seen failing (its twin was); the change that must break it is in the list above.

STATUS: COMPLETE
