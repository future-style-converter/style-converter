TREE: $LAB/trees/L49-guards-tables-web

Lane L49, review findings F4 (10). Branch wave58/L49-guards-tables-web, nine commits on 07c47254c.
No page of the 1435 is meant to change; none of those redrawn did. No new passing cells.

## U1 clamp and discard passes on the web (a7ca1e5e9, 2f7ee214a) - findings 6 (must-fix) and 7
- Wrong: placeClamp mixed drawn sizes (getBoundingClientRect, with every transform) with CSS sizes, and pinned them. The text cut of continue: discard was never undone.
- Changed: new engine/typography/PlacedAfterLayout.ts (drawnAsLaidOut, placedRef); LineClampPlacement.ts, ClampCut.ts (pinHeight gone), regions/ContinueDiscard.ts. A box drawn scaled or turned is left to the browser's own clamp; the pass returns its undo as the ref's cleanup.
- Proof: headless Chrome, before -> after: scale(.5) pinned at 20 px -> browser's 40; scale(2) pinned at 80 -> browser's; rotate(90deg) cut to one letter -> whole. Discard measured again at 600 px after 220: 109 characters -> 231, one marker. New unit tests fail on the old sources (10 failures). Full web suite 1547 pass, tsc clean.
- Pictures: 39 pages with a clamp or continue redrawn, all identical. No page has both one of these and a transform.
- Limit: under zoom, a scale or an SVG viewBox the clamp is the browser's own, without the runtime's correction.

## U2 white-space: pre-line in decorated and bold runs (35aa7fb1d) - finding 8
- Wrong: 'pre-line' is truthy, so flattenInlineText returned the raw source with its indentation.
- Changed: tools/titan/extract-fixture.mjs (flattenInlineText), decoration-ranges.mjs (appendPreLine), white-space-modes.mjs.
- Proof: new test fails on the old sources; the four extractor test files pass (506), all tools/titan tests pass (2797).
- Corpus: one page uses pre-line, css-display/display-contents-text-inherit-002. css-display, css-overflow and css-pseudo extracted before and after: documents identical, web pictures of 41 pages identical.

## U3 mac-replay (6c315dd2a) - finding 9
- A leftover .part folder is removed before the copy. New test fails without the line, 6 pass with it.

## U4 quadratic work in tables (77dc51e67, and the index in TableSpanLayout.kt in b77acc91d) - finding 4
- CollapsedTableBands (both), TableCellLayers (both), TableSpanLayout.kt: maps and per-row maxima instead of searches.
- Proof: Compose, 12000 rows: 9.7 s before, 0.8 to 2.4 s after on this busy host (the bound in the test is 5 s). SwiftUI, 3000 rows: test fails before, 0.9 s after.

## U5 rounded cell of a vertical table (6d3e10e37) - finding 2
- VerticalTableLayout.kt: the early return passes the ground of the row, not its borders, like the SwiftUI twin. Compose only. Test fails before.

## U6 parts without a cell (da5f09db7) - findings 1, 3, 5
- TableContentsFixup, both twins: isEmptyBlock knows images, controls, runs, markers and rules; textStyles, decorations and lang go with the text; only a RELATIVE row loses a percentage offset.
- Proof: one test per finding and twin, all failing before. A drawn "Total <b>42</b>" is bold on both phones, on iOS it was not before.

## U7 widths of collapsing tables (b77acc91d, 3e08a808a) - finding 0, PARTLY fixed
- The proposed early return for a percentage width was built and drawn first: on iOS the old row path loses the whole second column. Dropped.
- Instead TableSpanGrid.Grid.fills / TableSpanLayout take the used width from the constraints or the proposal. A width: 100% table with short texts fills the canvas on both phones (looked at).
- Compose also wraps a table that is too wide (TableSpanGrid.fitted). The first version let short columns shrink under their words, because the break-word shim answers one em as every text's narrowest width; seen in the picture and corrected.
- NOT fixed on iOS: a long sentence in a cell still runs out of the table on the right, as before this lane, for every width of the table. The text is broken at the canvas width before the column is known; capping the column broke the lines twice and they overlapped, so no cap was kept.
- Proof: tests for the percentage on both twins fail before. fitted() is new, so its assertions had no "before" run.

## Pictures of the natives
35 pages reached (30 collapsing, 4 vertical, 3 with spans, 1 with text in a table, 1 with a percentage row offset; some in two groups), found by a scan of the 1435 documents. iOS 35 of 35 and Android 35 of 35 pixel-identical to the join. No page has a percentage width on a collapsing table.

## Tests
Compose: TableGuardsTest 7, TableContentsFixupTest 9, TableSpanGridTest 7, CollapsedTableBandsTest 7, VerticalTableFlowTest 4, VerticalTableGridTest 3, all pass; after the last commit only TableGuardsTest ran again.
SwiftUI: TableGuardsTests, TableContentsFixupTests, TableSpanGridTests, VerticalTableGridTests, 17 pass. spec-cite-validate 15 pass.

## Risks
- A Compose table wider than its place now wraps where it used to run out. Equal shares are this runtime's choice (the spec leaves it open); a very long word can still be broken.
- TableSpanGrid.kt is 248 lines, over the 200 target.

## For the next wave
- iOS: give a table cell's text its column width before the lines are broken (containingBlockWidth from the solved tracks). Then the Compose cap can be mirrored.

STATUS: PARTIAL — finding 0 on iOS: long texts in collapsing tables still overflow
