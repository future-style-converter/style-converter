TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L10-contain-tables

# Wave 57, lane L10 — contain and tables

Branch `wave57/L10-contain-tables`, six units, one commit each, on `campaign/wave57` (6f2fd9e8). All six are native only: no extraction, converter, web or schema change, so no web probe was run and the `web` and `wire` carrier lists are empty.

## What was run

- Compose, whole runtime suite: 3819 tests, 0 failures, 4 skipped. Harness app suite (`:app:testDebugUnitTest`): green.
- SwiftUI (Catalyst), whole suite: 2476 tests, 0 failures, 3 skipped.
- Tooling tests that read the two capture canvases: 248, 0 failures, 1 skipped.
- Corpus tests keyed to a gate run are SKIPPED in this tree (it carries no `runs/`). They must run in the campaign checkout.
- Seen failing without the fix: one build per platform with all six triggers switched off (each requires a component named "MUTANT"). Compose 12 of 25 focused tests failed, SwiftUI 11 of 22, at least one per unit on each platform. Restored, tree clean.
- Blast radius: the shipped Kotlin and Swift functions were run over all 1435 documents of wave57-open by a throwaway test; both platforms name the same documents. That list is `carriers.json`.
- Nine of the thirteen scored carrier pages were drawn off screen on iOS (Catalyst, ImageRenderer) and looked at; geometry agrees with what the references show, but no pixel diff against a reference was made. Not looked at: contain-inline-size-grid and -grid-indefinite-height-min-height-flex-row (pixel tests only), -bfc-floats-002 and -fieldset (never drawn). **Android was never drawn**: its proof is the same rewrite, unit tests and arithmetic. No device was used, and no score was measured for any cell.

## Units

### U1-fixed-table-height — d60b02d7
Wrong: contain-content-004's 206x206 fixed table drew 20 px high cells on an empty blue square.
Changed: `FixedTableTracks` (.kt / .swift, new), called in Compose `RenderComponent` and iOS `inFlowChildren`. Separated fixed table, px width and height, no sized row or cell, one-line cells: the columns share the width and the rows the height, written on the cells as border-box sizes. `IRComponent.withProperties` added on iOS.
Proof: 206 = 3 x 2 + 2 x 100 both ways; iOS pixel test finds every spacing line at columns and rows 0-1, 102-103, 204-205.
Predicted: contain-content-004 ios and android pass. Sure.
Risk: equal row heights hold only for rows of equal content; everything else declines.
Follow-up: "one line" now means one word (or white space), because several words could wrap in their column, and the row share must be at least one 20 px line. Limit: a font larger than the page's is not looked at. Two new tests per platform, seen failing; the two functions run over all 1435 documents still change contain-content-004 only.

### U5-percent-scroller — 346d8d1d
Wrong: percentage-sizing-of-table-cell-007 passed with a 100x200 green box.
Changed: `CellScrollerHeight` (new): in a cell without a height, a lone percent-height scroll container gets its min-height. Cells with a height (children-003 to -006) keep their instance.
Follow-up: the rule now starts at the table and declines when the table, a row group or a row declares a height or minimum height, or when a second cell shares the row; the finished cell could be higher than the min-height there. A percentage height on the table still counts as `auto`, which it is on -007. One new test per platform, seen failing; over all 1435 documents it still changes -007 only.
Now right: green 100x100 (iOS pixels 3-102 both ways). Sure.

### U3-contain-inline-size — 6e0fff40
Wrong: -flex and -grid passed with a 100 px red band between the borders; -intrinsic passed as 75x50 over 100x70.
Changed: `SizeContainment.axes` / `inlineAxis` / `reportedSize`: a shrink-to-fit box with `contain: inline-size` reports 0, or its px `contain-intrinsic-inline-size`; in a vertical writing mode the axis is the height. `size` and `strict` are unchanged.
Now right: -flex, -grid, -intrinsic are one green 100x100 square. Sure on iOS, fairly sure on Android.
Pin changed on purpose: SizeContainmentTest / SizeContainmentTests listed INLINE_SIZE among the tokens that change nothing; it is now its own row.
Also carried: -bfc-floats-001 / -002 (right today, must not move; iOS pixel test on -001) and -fieldset (fails today, narrower now, still needs L12's fieldset frame).
Not modelled: text is not re-broken at the contained width; an inherited vertical mode is not seen. No corpus page has either.

### U2-float-beside-context — 34ab0923
Wrong: contain-content-001 stacked the orange `contain: content` box under the blue float.
Changed: `FloatAvoidTextPair` (new), shape C in `RootFloatForest.rewrite`, one line in `FloatAvoidPlan.shape`. Only the LAST two roots, whitelisted properties only, only under the synthetic parent's own role.
Proof: float margin box 128, box 208, 336 <= 358, so x 128 / y 0; iOS pixels: blue from (8, 8), orange 128-335 from row 0.
Predicted: contain-content-001 ios and android pass. iOS sure; Android fairly sure.

### U4-auto-fit — 7b34bfff
Wrong: -grid-auto-fit painted nothing; -grid-stretches-auto-rows and -grid-indefinite-height-min-height-flex-row passed with half the square.
Changed: `GridSoleItem.rewrite` (new), called by both capture canvases. A grid with ONE in-flow item and a definite height or min-height gets its row in px; the one auto-fit column becomes the block it is equal to; a lone `last baseline` item is `end`.
Predicted: -grid-auto-fit ios and android pass; the other two become a full square. iOS sure, Android fairly sure.
NARROWER than the plan: several items are not handled, and neither is an item of unknown content height, so img-intrinsic-size-contribution-001 / -002 do NOT improve (unchanged).
The iOS call is in `CaptureCanvas.swift` (harness): one nested call, parsed but NOT compiled here. Without it the iOS half does nothing.
anchor-center-scroll-002 / -003 are touched but have no score.

### U6-calc-table — 0be7613b
Wrong: calc-height-table-1 lost its second column on Android, stopped at 600 px on iOS, and had its text at the top.
Changed: `CalcHeightCells` (new) and `TableCellHug.chrome`: a table whose cells ALL have a `calc(<n>px)` height and one line of text. Row and group heights go, columns hug, the text is centred.
Proof: iOS pixel test: 1016 px high, text at the middle of both rows, two columns.
Predicted: better on both, but passing is a coin flip. The planning simulation gave .9519 against .95, and the border greys are left alone. NOT in the expected passes.
Scope is one page by design: px cell heights are left out although the same rules hold there.

## Must-not-move cells
Touched as intended, picture corrected: contain-inline-size-flex, percentage-sizing-of-table-cell-007. Touched, should look the same: contain-inline-size-bfc-floats-001. All other names on the list are not touched by any unit.

## Order and dependencies
U5 and U6 need U1 (`withProperties`, the `childBoxes` chain). The Swift tests of all units need `ComposedRaster.swift` from U1. U6 follows U5 in the same call chain. U2, U3 and U4 are otherwise independent.

## For the next wave
- Grid rows for more than one item, or an item of unknown height, need the row floor inside both grid layouts.
- L12 owns the fieldset frame; check -fieldset after both lanes are together.

## Dropped units
None.

STATUS: COMPLETE
