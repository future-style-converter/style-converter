TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w59/trees/L8-floats-grid-tables

Branch wave59/L8-floats-grid-tables, eight commits on 49faae605, three more after the check (see "After the check"). Order of the items: 59.32, 59.18, 59.14, 59.28, 59.19, 59.39, 59.12, 59.35, 59.34; all nine are built, some in part (see "left").
K = runtimes/compose/.../runtime, S = runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine.
"px" = pixels unlike the reference as mac.sh / droid.sh print them (wave58-final -> this code). No SSIM was measured; cells that "should pass" are forecasts.

## U1 after-the-line (29639dc27) — 59.32 and 59.14
- Wrong: after a line of text on the page, a float started below the line, an absolute block stayed beside the text, and the float covered the positioned box (red showed). An inline box after a break kept the padding of the first line.
- Change: layout/position/OutOfFlowAfterLine.{kt,swift}, one call in PagePlacement.{kt,swift}. CSS 2.1 9.5.1, 9.5.2, 10.6.4, Appendix E.
- Proof: CSS2/abspos/between-float-and-text ios 16504 -> 504, android 40691 -> 691, no red pixel on either. CSS2/abspos/hypothetical-inline-alone-on-second-line ios 753 -> 580, android 1091 -> 787: "Line 2" stands under "Line 1". The rest is text smoothing. A modified document with visible text also stands right of the float on both.
- Should pass: between-float-and-text ios (was f 0.9237) and android (was f 0.9541).
- Scan of all sections: only these two documents have the shape.

## U2 flex-auto-margins (415f58f81) — 59.19
- Wrong: auto margins of flex items did nothing on iOS across the row; on Android the item was still stretched; along the row they did not take the free space before justify-content.
- Change: layout/flexbox/FlexAutoMargins.{kt,swift}; CSSFlexLayout.swift plan/placeSubviews, ItemPlacement.swift FlexClaim.autoMargins; ComponentRenderer.{kt,swift} call sites. css-flexbox-1 8.1, 9.4 step 11, 9.5 step 12.
- Proof: new fixture fixtures/properties/layout/flex-margin-auto.json, drawn as a document on both; all five components as the rules ask, and the same on both (final code redrawn on Android).
- No corpus page carries it (auto margins only on absolute children there; flex-abspos-staticpos-margin-001 drawn, unchanged on both).
- Left: wrapping flex containers keep the old rule. Android does not honour *_REVERSE for items in the flow (older fault).

## U3 table-column-text (93adcd4a3) — 59.18, Android only
- Wrong: css-values/calc-height-table-1 was 70 instead of 68 px wide. Compose rounds a paragraph's widest line up; the two columns each gained a pixel, everything after them moved.
- Change: K/table/ColumnText.kt (width from the caret position, to the nearest pixel), one call at the leaf text; only in columns CalcHeightCells made.
- Proof: android 8426 -> 230. Should pass: calc-height-table-1 android (was f 0.9189). iOS was right already.

## U4 known-float-context (be40f4e02) — 59.28, first piece
- Wrong: FloatClearanceModel refuses a formatting context of automatic height (CSS 2.1 10.6.7), so red showed.
- Change: layout/KnownFloatContext.{kt,swift} (which contexts), layout/KnownFloatFlow.{kt,swift} (floats, clearance, line beside a float), call in PagePlacement. Only a page-level context in which every size is px.
- Proof: CSS2/floats-clear/adjoining-float-nested-forced-clearance-003 ios 12504 -> 504, android 5441 -> 691, no red. Neighbours adjoining-float-nested-forced-clearance and adjoining-float-new-fc unchanged.
- Scan: 3 documents qualify, two are already owned by FloatClearance; so one page moves. Web -003 is Chrome's own error (59.57), not touched.

## U5 grid-stretch-width (2c02a6b49) — 59.39, iOS only
- Wrong: an empty grid item without a width stayed 0 px wide, so its left border was missing.
- Change: S/layout/grid/GridStretchWidth.swift; ComponentRenderer.swift gridStretch returns heights and widths. Empty items, px columns, capture mode.
- Proof: css-grid/abspos/descendant-static-position-002 and -004 ios 323 -> 243, border back; -001 and -003 unchanged at 243. The 3 px error the item guessed for -001/-002 was not seen.

## U6 fewest-auto-fill (c499d0569) — 59.12
- Wrong: repeat(auto-fill) in a box as wide as its content filled the page's width; the square was 60 instead of 100 px wide.
- Change: layout/grid/GridFewestRepeat.{kt,swift}, called in GridSoleItem.deep. css-sizing-3 5.1, css-grid-2 7.2.3.2.
- Proof: css-values/calc-size/calc-size-grid-repeat ios 4382 -> 382, android 4553 -> 553: a 100 x 100 square on both. Only page with auto-fill.

## U7 abspos-grid-tracks (5b0b52594) — 59.35
- Wrong: an absolute child of a grid with fr, auto or named tracks stood in the whole grid.
- Change: layout/grid/AbsposGridTracks.{kt,swift} turns such a template into px and names into line numbers, once the content size is known; GridRenderer.kt, AbsposGridArea.kt measure(planFor), AbsposGridStaticPosition/AbsposGridMeasured.swift.
- Proof: new fixture fixtures/properties/layout/grid-abspos-area.json drawn on both, same places on both, as computed from css-grid-2 12.7, 12.8, 8.3; drawn on Android with the call removed: children at the grid's corners.
- Two corpus pages have such a grid (css-contain/contain-inline-size-grid-indefinite-height-min-height-flex-row, contain-inline-size-grid-stretches-auto-rows): unchanged on both. 13 pages of grid-abspos-staticpos-* drawn on Android: unchanged. css-anchor-position/anchor-center-safe (the page the item says to watch) drawn on Android and iOS: unchanged.
- Pinned test changed: AbsposGridAreaTest "the grid overlay places its children by the plan" is a source pin; the name of the local variable changed (measure(plan) -> measured).
- Left: percent sizes of the child still use the whole container, not its area; an auto track beside items in the flow stays unknown (whole grid as before); an fr track is read as its share even if an item is wider.

## U8 shared-table-columns (e1226bbd7) — 59.34, Android only, first point
- Wrong: rows of a table without a width were measured alone. In the test document (table-shared-columns.input.json here) the second column was not drawn at all and the third row stood 130 px too low.
- Change: K/table/TableSharedColumns.kt; TableSpanGrid.of accepts such tables, TableSpanLayout places them. Capture mode, like the whole path.
- Proof: drawn before and after on the emulator: columns 120 and 109 px in all three rows. No corpus page qualifies; contain-content-004, border-conflict-resolution, colspan-004, calc-height-table-1, percentage-sizing-of-table-cell-children-006, baseline-vertical, direction-upright-002, nth-child-of-attr-largedom, border-conflict-style-107 drawn: unchanged (calc-height-table-1: only U3).
- Left: collapsing tables whose borders CollapsedTableGeometry draws keep the old path (common in real pages); rows with paint or a size of their own; a caption over a narrower table; percent height in cells without a row. The iOS drawing of the test document was not looked at.

## Checks on the final code
- Full Compose unit suite: BUILD SUCCESSFUL. Full SwiftUI suite on Catalyst: TEST SUCCEEDED. tools/visual node tests 567 of 570 pass, 3 skipped, 0 fail. Web and converter have no change; their suites were not run.
- Red proof (corrected after the check: U2, U3, U7 and U8 were disabled inside their helper files, not at the call): with every repair taken out, 12 Kotlin tests and 25 Swift assertions fail, at least one per unit and platform (U1, U2, U4, U6, U7 both; U3, U8 Kotlin; U5 Swift). U1, U3, U4, U5, U6 test on corpus documents; U2, U7, U8 on converted fixtures or a document of my own, because no page carries them.
- iOS, all 1435 documents: 20 pictures changed, 6 clearly, exactly the six named above. The other 14 have 0 clearly changed pixels (gradients, controls, backdrop filters; filter-effects among them, none by a rule of this lane).
- Android: only the pages named in this note were drawn, not all sections. The full Android run is the gate's.

## Fixture baselines that may move
U2: spacing/spacing-all, spacing/margin-basic, spacing/audit-phase12, paging/longtail, layout/flex-parent-with-margin-children, fidelity/trees/block-flow, fidelity/pairwise/pairs-06. None drawn through the fixture pipeline. New fixtures without baselines: layout/flex-margin-auto, layout/grid-abspos-area.

## For the next wave
Collapsing tables of automatic width on Android (one plan for them as in U8); percent sizes against the grid area; auto margins in wrapping flex containers; grid items WITH content still hug on iOS (U5 covers empty ones).

## After the check
Both defects reproduced on both platforms with the checker's documents and with four documents of my own (55 more cases, each compared with hidden Chrome).

### fix-1 (0fbd5d4ce) — U2, free space that is not real
- Reproduced: items at 0/200/250 instead of 0/50/100 in a floated flex box (both), an inline-flex box (iOS), `max-width: 200px` (Android). More of the same found: a flex line in a floated block (both), in an inline block and in a fit-content box (Android), max-width in percent (Android), columns with side margins `auto` in all of these.
- Cause: the page's block fill makes the box as wide as its container; Android's fill also stood outside `max-width`, which then could not cut it.
- Change: layout/flexbox/FlexAutoMarginHug.{kt,swift}, called in SlotComposer.kt and IRComposer.swift: a flex box with a side margin `auto` in it that shrinks to fit (CSS 2.1 10.3.5, 10.3.9), and the blocks between, get `width: fit-content`. K/sizing/BlockFillMaxWidth.kt (Android only, WPT capture only): the fill stops at `max-width` (10.4), for every block. iOS CSSFlexLayout leastMain/leastCross: a px min-width or min-height gives auto margins its space, as on Android (the twin difference L08 of the check is gone).
- Tests: FlexAutoMarginHugTest.kt (4), FlexAutoMarginHugTests.swift (2, drawn), new fixture fixtures/properties/layout/flex-margin-auto-shrink.json (no baseline). Seen red with the calls taken out in SlotComposer, ComponentRenderer and IRComposer. The Kotlin test also pins the U2 calls in the renderer.
- Corpus: no document has a flex item with an auto margin in the flow; three have a filled block with a maximum (css-ui/box-sizing-007, -008, -009), all wider than the page, drawn on Android: unchanged.
- Left: a wider sibling in the shrinking box gives the line real space and the items stay together, as at base. A block with a side margin `auto` AND a max-width keeps the base drawing on Android (an empty one is not drawn, one with content hugs it). iOS: max-width with padding and a border in a content box leaves the inside too narrow (base fault), so the auto margin there gets 10 px instead of 30. A `display: table` box around a flex line is 50 px too wide on Android, as at base.

### fix-2 (3da873348) — U6, the minimum of the box
- Reproduced: F03 and F07, grid 50 px wide with one column.
- Change: GridFewestRepeat.{kt,swift}: a px `min-width` of the box is a definite width, the grid gets as many repetitions as fit (F03: 200 px, four columns, one row, as Chrome, on both). A minimum in another unit (F07, `100%`), any maximum of the box, a border-box minimum with padding, and a gap that is not px leave the grid alone.
- So F07 is not repaired: it draws as at base (Android as wide as the page, iOS only the box). It needs the width of the parent, which is not known where the rewrite runs.
- Tests: one more in GridFewestRepeatTest.kt and GridFewestRepeatTests.swift, seen red with the new branch off. calc-size-grid-repeat still ios 4382 -> 382, android 4553 -> 553.

### fix-3 (e3a0089cd)
- CalcHeightCellsTest pins the call of ColumnText in the renderer (seen red without it). The comment of GridStretchWidth.swift no longer says that Compose fills every cell.

### Noted from the check, not changed
- Row-reverse and column-reverse on Android; wrapping lines; content alignment of 0 px tracks and an fr row in a grid of automatic height on iOS (U7); empty grid items on Android (U5, U6); U5 and U8 in capture mode only. All as at base.

@@CHECKS@@
STATUS: COMPLETE
