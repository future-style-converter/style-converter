# wave63-ios: `position: sticky` on iPhone (U0 to U6)

## U0: the six probes (throwaway program, nothing committed)

Run as a standalone SwiftUI program on Mac Catalyst (macOS 27.0.1) and headless on an iPhone simulator with iOS 26.2 of my own (made for this, deleted again). Same results on both. Every step of the scroll was ONE layout and render pass.

| probe | result |
|---|---|
| P1 `visualEffect` in `_UIHostingView`, header at 0 in the same pass | yes, at 107.3, 300 and 700; body counters unchanged. The same with the GeometryReader way |
| P2 a descendant's `frame(in: page)` sees the shift of a box around it | yes, in both ways. So a sticky box in a sticky box works directly, and `UnevenLines` must take the shift off |
| P3 the two corner spaces | right in left-to-right. In right-to-left a `GeometryEffect` is mirrored: its x has to be turned by `\.layoutDirection` |
| P4 `.zIndex` as last modifier in a custom `Layout` | reorders |
| P5 right-to-left: `frame(in:).minX`, `.offset(x:)` | the first is physical, the second is mirrored: turn the width in the modifier, never in `StickyShift` |
| P6 band probe in a custom Layout by preference and `@State` | settles in one pass, never changes while scrolling (for the table unit) |

Also seen: a later plain sibling paints over the moved box, so levels are needed. `contentOffset` is rounded to device pixels (107.33 at 3x).
Not proved: a real iOS 16 or 17. No such runtime is installed (26.0 and 26.2 are); the iOS 16 way is run by forcing `StickyShiftModifier.usesReader`.

## U1: `StickyShift` (commit `wave63/ios U1-sticky-shift`)

- What: css-position-3 section 3.4 for one axis, pure: `StyleEngine/layout/position/StickyShift.swift` `StickyShift.of`. The 33 rows of CONTRACT.md are in `tools/titan/fixtures/sticky-shift/table.json`, byte for byte the Android lane's file (`cmp`).
- Proof: `StickyShiftTests.testTheSharedTable`. With the bottom inset switched off 11 rows fail; with the real function all 33 are right.

## U2: sticky boxes on a page (commit `wave63/ios U2-sticky-boxes`)

What was wrong: a sticky box was drawn as a plain one and refused as a whole (`page.sticky`).

What changed (under `runtimes/swiftui/Sources/StyleConverterRuntime`):
- `StyleEngine/layout/position/StickyShiftModifier.swift`: moves the box between its effects and its margin. `visualEffect` from iOS 17 on, `GeometryReader` with an unseen copy before (`usesReader` forces it).
- `StickyStyle.swift` `offset`: the only place that reads geometry. `StickyInsets.swift`: insets, shares, late lengths.
- `StickyAround.swift`: containing block, window, sticky boxes around a place; `StickyCorners` gives a place its distance to all four sides of the block in one pass.
- `StickyLimit.swift` (whose edge holds a box), `StickyScroller.swift`, `StickyPaint.swift` (levels, `covered` for `page.sticky-order`), `StickyRefusal.swift` (reasons).
- `Page/StylePageSticky.swift`: the page's window, the body as a containing block (`rootBands`). `StylePageFlow.swift` `rootSpacing` split out for it. `StylePageRefusal.found` asks `StickyRefusal`, with the media blocks in force (`StylePage.shown`).
- `Renderer/ComponentRendererSticky.swift` `stickyRoom`, `stickyLevels`; `ComponentRendererFloats.floatFlowView` levels.
- `UnevenLines.swift`: takes the shift off, or every scroll step would lay the text out again.
- `StyleEngine/lists/StickyMarker.swift`: the marker of a sticky list item is joined to it inside the moved part.

Pinned test changed: `StylePagePinnedTests.testTheOtherRefusals`. The old row pinned the defect (a plain sticky box is refused); now it is not, and a Host row is.

Repaired after the first drawing of the samples: k050. `display: contents` with `overflow: hidden` counted as a scroller; it has no box (css-display-3 section 2.5).

Proof:
- `StylePageStickyTests` (15), each in both ways: places against the rules at many scroll positions, `scrollInOneFrame` = ONE layout and render pass after the scroll. Header at 0 at 100, 107, 300 and 1100. Also bottom bar at rest, both grid cases of the contract (500 and -140), nested, percent, margins, root margins, body height, right-to-left, contents, list marker, Host.
- Nothing is made again: `testNothingIsMadeAgainWhileThePageScrolls` scrolls 20 steps. `StickyStyle.asked` (every component body and the page's canvas on a sticky page) and `UnevenLines.drawn` do not change. `StylePage.body` itself is not counted here; P1 counted a page body.
- `StickyRulesTests` (9): limits, levels, reasons, log lines, and a scan of the sources for every box the runtime makes itself.
- Seen red: (A) nothing around: 111 failures. (B) contents rule, levels, marker join and `UnevenLines` broken together: `testABoxInContents`, `testWhatCoversWhat`, the marker test and the text counter (4 to 16) among the failures. (C) five pure rules broken: 13 failures. NOT seen red: that the `asked` counter would rise if a body did run again, and the Host page test (it guards a behaviour that did not change).
- 235 tests of pages, lists, floats, contents, positions and margins are green. The whole Swift suite was not run.
- Scored pages: all 1435 documents drawn on the Mac, 0 pictures changed against macbase (the two sticky ones, 3dtransform-and-position-sticky-001 and -002, included). The one line added after that run only counts, and not in a test picture.
- Known samples: all 12 sheets looked at beside Chrome. `spec-cite-validate`: 15 of 15.

### After U2 (older state, the final list is at the end): still wrong, by sample (solid pixels before -> now)

| sample | numbers | why | whose |
|---|---|---|---|
| k021 @250 | 14209 -> 14209 | sticky header cells | table unit |
| k022 @300 | 14126 -> 14126 | sticky `thead`. The table also loses its columns, already at rest (110) and already before this unit; the cause was not looked for | table unit |
| k023 @100 | 9826 -> 2579 | the title is right now; the first column belongs over it | table unit |
| k024 @0, @200 | 15132, 15100 -> same | sticky `tfoot` | table unit |
| k039 @0, @150 | 12669 -> 12669 | sticky at the bottom of an inner scroller | inner scroller unit |
| k047 @300 | 30214 -> 15704 | the bottom bar is right; the sidebar is not. The converter turns the right-to-left row into absolute boxes and `sticky` is not in the document any more. The web runtime has the same 15704 | converter, no runtime can |
| k044 @300 | 12308 -> 224 | the sticky box is right. Its `position: relative` parent sticks out 30 px over the next plain block and is drawn under it. Levels are only given beside a sticky box (contract section 4), so this stays | page paint order, not sticky |
| k032 @0 | 6846 -> 2834 | the sticky bar is right. The float before it stands 14 px too low, as before; probably the first paragraph's margin, not looked into | floats, not sticky |
| k012, k029, k030 | 13, 4, 1 | letter edges, the same at rest and before | none |

k036, k038 and k040 are at 0 because their boxes must scroll away or stand still at these positions. k038 moved inside its panel is not proved.

### Risks and doubts
- iOS 16 and 17 themselves were not run, no such runtime is installed. The iOS 16 way was run on newer systems only. It draws the box's content twice (once unseen).
- One reason is not in the contract: `inside an area that scrolls by itself`, for boxes in an inner scroller until the next unit. Without it they would stick to the page or be left out of the log.
- `transform` and `drawn apart from its parent` still stand; their units are next.
- A counter or string marker of an `inside` list whose item holds blocks after the text is a part of the item's text and goes along; the marker row used where neither the hanging nor the overlay form applies is not joined and would stay behind.
- My simulator is deleted; nothing I started is running.

## U3 and U5: scrollers, transforms, pinned boxes, tables (one commit, `3a40a4a39`)

One commit for two units: the table work changed the same files as U3 before U3 was committed. The state of this commit was built and tested without U6 (45 tests green).

What was wrong: a sticky box in an inner scroller, under a transform or in a box its host draws later was refused. Tables did not stick, and a sticky `thead` or `tfoot` lost its columns even at rest.

What changed (under `runtimes/swiftui/Sources/StyleConverterRuntime`):
- `StyleEngine/layout/position/StickyScroller.swift`, `StickyLimit.swift`, `StickyAround.swift`: the content box of the inner scroller holds the box, at rest; the body's overflow is still the page's. The reasons `transform`, `drawn apart from its parent` and `inside an area that scrolls by itself` are gone.
- `StickyStyle.swift`, `StickyShiftModifier.swift`: measured inside the transform, so the shift is drawn through it.
- `StyleEngine/table/StickyTableParts.swift` (which cells move as one part, order, lines, row colours) and `Renderer/StickyTable.swift` (draws it). `TableCellLayers`, `TableSpanLayout.areas`, `TableRowStyles`, `CollapsedBorderConflict`: collapsed lines stay, the colour of a row stays unless the row or group sticks.
- `TableSpanGrid.sticks`: a table with a sticky cell, row or group goes on shared tracks. `rowHeights` starts at `grid.floors`: a cell over two rows with heights of their own made the last row too high. This is outside sticky.

## U6: boxes over the sticky one (commit `858390bb6`), and the rest of U4

What was wrong: a plain block after the header is painted under it, its positioned boxes over it. SwiftUI gives a view one place in the order.

What changed: `StickyGhost.swift` draws such a block a second time at the level of its positioned boxes, showing only them; the block itself hides what the copy shows, so a translucent box is not doubled and VoiceOver finds one element. `StickyCopies` places a copy in flex and grid. `StickyPaint`, `PaintedLater`, `ComponentRendererSticky.stickyCopies`, `MarkerInk`, `StickyTable` follow. StickyRoom was already in U2. U4's paint levels in flex and grid: `testLevelsAmongItems`.

## Proof for U3 to U6

- Whole Swift suite, once, on the final state: 3785 tests, 0 failures, 4 skipped.
- Census on the final state: 1435 of 1435 documents drawn, 0 pictures changed against macbase. `spec-cite-validate`: 15 of 15.
- `StylePageStickyAroundTests` (14) and `StylePageStickyTableTests` (14), `bothWays` where they scroll. The expected places were measured in headless Chrome on pages of my own. One difference is on purpose: in a collapsed table the runtime gives a line to the cell before it, so a column is noted as 10 to 140 where Chrome has 10 to 145.
- Seen red with parts of the code switched off, in two sets. Every test of the two new classes failed in one of them except these, NOT seen red: `testInAPinnedBox`, `testTheColourOfARowStaysWhenOnlyACellSticks`, `testAHeadWithAnAbsoluteBoxStays`, `testNothingIsMadeAgainWhileThePageScrolls` in both classes.
- Known samples drawn on the final state; every one of the 12 sheets looked at beside Chrome (looked at on two earlier drawings; the final pictures are pixel for pixel the same).

Pinned tests changed: `StickyRulesTests`, the rows for the three reasons that no longer exist. The test of the drawn-apart refusal is replaced by one that looks at the screen.

Tried and taken out: snapping the cells of a moved row to whole device pixels. It did not change k021.

## Still wrong at the end (solid pixels before -> now)

| sample | numbers | why |
|---|---|---|
| k047 @300 | 30214 -> 15704 | the converter turns the right-to-left row into absolute boxes and drops `sticky`; the web runtime has the same 15704 |
| k032 @0 | 6846 -> 2834 | the float stands 14 px too low; the bar is right. Not a sticky matter. The cause was not found |
| k044 @300 | 12308 -> 224 -> 0 | repaired in U8 |
| k021 @0, @250 | 20, 14209 -> 20, 45 | a light line one pixel wide between two header cells whose edge falls between pixels. There at rest and before |
| k012, k023, k029, k030, k047 @0 | 13, 2, 4, 1, 4 | letter edges |

k022, k023 (but for 2 pixels), k024 and k039 are right now.

## Limits, risks

- No second copy in wrapping flex, rows of floats, tables' own cells of plain parents, columns, blocks with a row gap, phrases, or blocks above 300 boxes. There a positioned box stays under the header, logged as `page.sticky-order`.
- Absolute and fixed boxes of the page with a lower level than the header are still drawn over it (left open by the contract).
- An inner scroller is drawn at its start; a sticky box in it does not follow a finger inside that panel, because the runtime does not scroll it.
- Still refused and logged: columns, vertical writing, a line of text, zoom, 3D, a sticky row or group with an absolute box in it (`a table that cannot move its rows`).
- iOS 16 and 17 were not run. The iOS 16 way was forced on newer systems; it draws the content of a sticky box twice, once unseen.
- `TableSpanGrid.swift` is 308 lines, over the size aim.
- Host mode: a table with sticky parts is on shared tracks there too, without a shift.

## Disclosed

A wildcard `tail` over the log folder showed me the last 20 lines of the log of the unseen samples (ids s112 to s120 with pixel counts, no page content). Nothing was derived from them; the two unseen folders were not opened.

## Repair after the independent check (U7 to U11)

| finding | verdict | what |
|---|---|---|
| 1 block edges under a transform | REAL, repaired, U7 | `StickyAround.movesInBlock`: only the transforms between the box and the spaces of its block are taken off the block's edges (`StickyStyle.offset`). The page and an inner scroller still use `moves`. Found beside it: a sticky box in a STICKY cell was held by the unmoved cell; `Cell.shifts` / `StickyBlock.shifts` |
| 2 bar in a moved parent under the next block | REAL, repaired, U8 | `StickyPaint.lifting`: levels and copies also beside a positioned or stacking box that holds a sticky one deeper in it, if it can lie over a neighbour (transform, relative with an inset, negative vertical margin). Reads "parents that hold a sticky box" of the contract as "at any depth"; LANE-RULES asks for it. Android does not do this yet |
| 3 number of an `inside` list | REAL, repaired, U9 | number and text are one text on the item's ground (`InsideMarkerText.join(digitsToo:)`), else the row moves as a whole (`withMarker` around the last branch). No refusal needed |
| 4 a page without a sticky box | PARTLY, repaired where a plain `if` can, U10 | `StyleBuilder.applyRoom` split off, so the turn and the move are only put on boxes that have them; the environment value is only written where there is one; `StickyLevel` reads no environment. LEFT: one modifier per child of a loop that hands its content through, three environment reads per component, the branch in `PlaceholderLabel` |
| 5 tables | "by construction" was too much, corrected here | The claim holds for the SHIFT. Tables with a sticky part are laid out on shared tracks everywhere, the test canvas and Host too: a sticky box takes its normal place, so the columns must be the ones of the same table without it. `rowHeights` is right by CSS 2.1 section 17.5.3 and a two-row head needs it; now with its own test (U11). `holdsAbsolute` without media blocks: REFUTED by picture, the way in the code was not traced (own pages e10, e11: absolute child in a media block in force: the head stays and the table is on nested rows; not in force: it sticks) |
| 6 counter and walks | counter repaired (U10, debug builds only); walks REFUTED | A whole walk of 1111 boxes takes 0.5 ms in a debug build, building that page 2500 ms. `StickyLimit.holds` stops at the first box that is not passed, it is no subtree walk; the others run only for tables, scrollers and transformed boxes. Nothing runs while scrolling |
| 7 body with a px height | REFUTED for the contract | Plain Chrome (getBoundingClientRect): the bar leaves with the 400px body (-10 at 360, -150 at 500). The scorer's own sheet gives every body `min-height: 100vh`, so in its picture the body is 600 high. That the iPhone page does not scroll over what sticks out of such a body is real, old, and outside this lane |
| 8 comment | REAL, repaired, U7 | `StylePageSticky` |

Proof
- Tests seen red with the repairs switched off: `testTheEndOfABlockThatIsMoved`, `testABoxInACellThatSticks`, `testAMovedParentIsOverTheNextBlock`, `testLevelsBesideAMovedBoxWithAStickyOneInIt`, `testTheNumberOfAListItemGoesAlong` (both halves), `testACellOverTwoRowsWithHeights`. U10 has no red test: it changes no result.
- Whole Swift suite: 3790 tests, 0 failures, 4 skipped (before U11, which adds one test; that class was run alone, green). U7 and U8 were not built as single commits; U9 and later were. `spec-cite-validate` 15 of 15.
- Census after U10: 1435 of 1435 drawn, 0 changed against macbase.
- Checker's pages, solid: d10 6984, 10864 -> 0, 0; d11 13780, 25377 -> 0, 0; d02@500 14744 -> 0; d01 14556, 10776 -> 0, 0; c21 1011, 12090, 12090, 12145 -> 3, 3, 3, 0. The other pictures are the same to the pixel.
- Known samples: one picture of 114 changed, k044@300 224 -> 0. All pictures of both sets looked at beside Chrome.
- 13 pages of my own (e01 to e13) looked at.
- Cost, page of 1111 boxes without a sticky one, debug build, median of 9: base 2485 ms, U9 2547, U10 2522 to build; ten scrolls 550, 554, 562. The spread between runs is about 1%.

Still wrong, seen here
- c12, d05, d06 (20532): side margins of items in a column flexbox are lost. Old, d05 has nothing sticky.
- c21, d07, d08: the other items of an `inside` decimal list are as narrow as their text. Old; only the sticky item is full width now.
- e04@0 (5404): the ground of a cell with a `transform` stays where it was on shared tracks, its content moves. A sticky box in the cell puts the table there.
- e10@300 (14762): a head whose cell gets an absolute child: refused as the contract says, and the table loses its columns. That is what every sticky head did before U5; this page was not drawn on the base.

## Repair after the 120 samples (R1 to R4)

### R1: levels reach the box (`46ce092b4`), s036

- Cause: of two `.zIndex` on one view SwiftUI takes the INNER one (tried in a small program: inner 2 under outer 7 is drawn at 2). `StickyTable` orders the layers of a table by an outer `.zIndex(n)`. The content of a cell with a `z-index` kept its own 2 and was drawn under its ground.
- It was NOT there before this wave: `unseen-before/ios/s036@0.png` and the build of `403a9ff34` show "ID". U5 brought it in.
- Same cause, found on pages of my own: every cell with a `z-index` in a table with a sticky part, sticky or only positioned, with a text, a box or an absolute box in it. And outside of tables: a sticky box with `z-index: 0` was covered by the next plain block (blocks and grid); a plain block with a `z-index`, which says nothing there, covered the header and hid its own positioned box; a float covered a header with `z-index` 0 or 1. Flex items with a `z-index` were right.
- Changed: `StickyAround.Level` (id and number). `View.paintLevel(_:of:)` in `StickyGhost.swift` and `StickyTable.room` say it, `ComponentStyle.paint(at:)` uses it in place of the box's own number. Only for a child with a `z-index` and only where levels are given.
- Tests: `testACellWithAZIndexShowsWhatIsInIt`, `testAZIndexOfZeroIsStillOverThePlainBoxes`. Seen red.

### R2: one shadow for the whole box (`8b80380b1`), s110

- Cause: SwiftUI's `.shadow` on a group is a shadow of each view in it. An outline, a text, a child with a shadow of its own threw one over the ground of the same box.
- Changed: `FilterApplier`: `.compositingGroup()` before each `drop-shadow()`. `engineFadeAfterShadow`: `opacity` and `mix-blend-mode` of such a box come after the filter (filter-effects-1 section 5); a faded box let its shadow through, a blended box was not blended.
- This also settles two old notes of docs/BACKLOG.md: "a parent's drop-shadow() is painted over its child's own shadow" and "drop-shadow() on an opaque box with text paints the letters a second time". The file is not in this lane, so they still stand there.
- Tests: `testNothingOfADropShadowIsInTheBox`, seen red. `testAFadedBoxHidesItsDropShadow` was NOT seen red against the old state (corrected after the second check): it fails only when the group is added and `opacity` stays inside it. `blend` has a picture only (rd6).

### R3: the scroller along the containing blocks (`ec694140c`), D3

- `StickyAround.inside` carries three ways down the tree: of the place, of the nearest positioned box, of the nearest box that holds fixed boxes. `StickyScroller.start`, `containsAbsolute`, `containsFixed` are the rule. An absolute box WITH an inset was right before, because it is drawn by its containing block (AncestorLift); without an inset it stays in its parent and took that for its scroller.
- Tests: `testTheScrollerIsFoundAlongTheContainingBlocks` (24 ways), `testAPanelThatCountsFromFurtherOutFollowsThePage`. Seen red.

### R4: lines of collapsed columns (`7c802e428`), s040

- Cause: a track holds the whole line after its cell, the first one the outer line too. The free room was shared by the width of the TRACKS, so the first column got too much (198 for 194). It is shared by the width of the columns now (`CollapsedLineShare.lineShares`), in `TableColumnPlan`, `table-layout: fixed` too, and in `TableSpanGrid.columnWidths`.
- Test: `testCollapsedColumnsShareTheWidthWithoutTheirLines`. Seen red.

### Proof of R1 to R4

- Red: with the four repairs switched off, the new tests fail (25 failures in the five classes). With them, the whole Swift suite: 3798 tests, 0 failures, 4 skipped.
- The four commits were built and tested together, not one by one.
- 120 samples: 6 of the pictures changed, all closer to Chrome. s036 @0 2224 to 2167 and @250 2519 to 2462 ("ID" is there), s040 @0 6127 to 1791 and @240 7107 to 2125 (line at 194), s110 1472 to 0 at both places. The other pictures are the same as before, byte for byte in pixels. All were looked at beside Chrome.
- 50 known samples: 1 picture changed, k044 @300, 403 to 103. All were looked at.
- Own pages: 113 pictures for z-index, shadows, scrollers and collapsed tables, 22 more for cells, each beside Chrome; all 135 also drawn at `403a9ff34`, the state before the sticky work. None is further from Chrome than there.
- Census of 1435 documents: NOT 0. Two pictures changed: `css-color/currentcolor-003` (2059 pixels) and `css-view-transitions/inline-child-with-filter` (291 pixels), both by at most 2 of 255 per channel, 0 pixels clearly. (Corrected: only the first has a `drop-shadow()`; the second has a `blur()`, see the next section.) For the first it is the rounding of the extra layer of R2. The summed distance to the reference grows by 0.01 % and 0.09 %, so they are not closer; the count of clearly different pixels stays (1297 and 0). To the eye they are the same. R1, R3 and R4 change no scored picture.
- `node --test tools/visual/spec-cite-validate.test.mjs`: 15 of 15.

### What stayed wrong then (the first two are repaired by R7; all of it drawn the same at `403a9ff34`, so not from this wave)

- An absolute box in a table cell (badge, `::after` line, `inset: 0` cover) counts its `top`, `bottom` and height from the content of the cell, not from the cell: a badge with `top: 4px` stands at 10 to 15, a line at `bottom: 0` runs under the text. Sticky headers with such a line are common. Cause: the ground of a cell is one layer and the content another, and the content layer is only as high as the text.
- `opacity`, `transform` and `filter` of a cell reach its content only, not its ground. Same cause.
- An absolute panel WITHOUT an inset in a static `overflow: hidden` box is still cut by that box (css-overflow-3: it is not). What sticks in it is at the right place since R3.
- A collapsed table with a wide border of its own draws both borders, the table's and the cells'. A collapsed table written right to left draws some inner lines twice as thick.
- s113 @0: the float to the right drops to a second row. The web runtime draws it right, so it is the float code of the phones, not `sticky`. Not touched, no unit asked for it.
- s115 and k047 @300: right-to-left rows lose `sticky` in the converter; the web runtime has the same.
- Fine lines between header cells at fractional edges, as k021.

## Repair after the second check (R5 to R7)

### Findings, one by one

1. Thin collapsed lines drawn as two grey pixels (g06): NOT a fault of the runtime, a trait of the photo. The lines stand on half points, as Chrome's do (its cells start at 197.98 too). The Mac host lays out for two pixels per point and the photo tool draws one per point, so a line at half a point is mixed. Drawn with two pixels per point it is two dark pixels; laid out for one pixel per point it is one dark pixel (195, 131/263, 389 as in Chrome; one of the lines at 198 for Chrome's 197). Rounding to whole CSS pixels would be wrong at 3 pixels per point, where Chrome paints on thirds. Pinned by `testAThinLineIsCrispOnItsScreen` (a guard, green before too). The tool was not changed.
2. Census, two pictures: see the proof below. `inline-child-with-filter` has a blur and no drop-shadow; drawn alone or with the other one (three runs) it is byte-equal to the base picture, only in the run over all documents it differs. So nothing of its own page is drawn in another way. `currentcolor-003` really changes, by one or two steps in a dithered green; it has a box-shadow, a text-shadow and a drop-shadow.
3. `testAFadedBoxHidesItsDropShadow`: true, corrected above and in the test's own comment.
4. Uneven left lines: real, R6. 5. and 6. Cell effects and absolute lines: real, R7. 7. Clipped shadow and order of the list: real, R5; the visible child of a hidden parent (f09) is left.
8. Not touched: f14, c06, e03, f19 (converter), g01, a03, d06, s036. Older than the wave.

### R5: the shadow of the whole box (`cd1ea94f5`)

- `StyleBuilder` left the filter inside of the cut of `overflow`. For a box with a `drop-shadow()` the order is now: cut, box-shadow, outline, filter, `clip-path`, `opacity`, blend (`engineShadowOfWhole` in `FilterApplier.swift`, in place of `engineFadeAfterShadow`). `ShadowOfCutBox.isCut` keeps the box-shadow of such a box. `opacity()` in the same list fades the box as one picture. Boxes without a drop-shadow() keep their order.
- Tests: `testABoxThatCutsItsContentThrowsItsShadow`, seen red (3 failures). `testAListFadesTheBoxWithItsShadow` and `testABlendedBoxWithADropShadowIsBlended` are guards, NOT seen red: ImageRenderer draws the old order right, only the screen's compositor did not. The proof for the list is the pictures b03 (12052 to 161) and j02 (18690 to 0).

### R6: uneven outer lines (`266c8ac95`)

- `CollapsedBorderConflict.resolve` gave up when the left lines of the rows differ, so all lines were drawn twice and rows were 4 px too high. CSS 2.1 section 17.6.2: the outer lines have one middle. `Grid.outerGaps` (`CollapsedLineShare.swift`) says how far a cell stands inside its tracks; `TableCellExtents`, `FloatedTableSize`, `TableSpanLayout` and `StickyTableParts.halfLines` use it. It holds for tables without a sticky part too. Uneven UPPER lines still give up, as before.
- Test: `testAThickerOuterLineInTheRows`, seen red.

### R7: a cell is one box (`40a17da41`)

- New layer `TableCellLayers.Layer.whole`: ground, lines and content in one, as high as the row, for a cell that has an effect, may turn, has an outline or a relative offset, or holds an absolute box (`StickyTableParts.isWhole`, `whole`, `joined`; `StickyAround.whole`; `ComponentStyle.cellShare` in `MinBoxFloor`). Only in tables with a sticky or positioned part. In a collapsed table a cell painted over the lines ends at them; before it covered them.
- Tests: `testACellIsOneBox`, `testAPositionedCellLeavesTheLines`, seen red.

### Proof of R5 to R7

- Red run: sources at `46ce092b4` with the new tests, 23 failures in the four tests named "seen red".
- Whole Swift suite: 3805 tests, 0 failures, 4 skipped. `spec-cite-validate`: 15 of 15.
- 120 samples (277 pictures) and 50 known ones (114): every picture is equal, pixel for pixel, to the one of the last round, so the six changes against the judged state are still s036, s040, s110, all closer. All were looked at beside Chrome.
- The checker's 65 pages (200 pictures): 20 changed, all closer or equal. Clearly different pixels: d04 65595 to 4756, f17 36451 to 3716, a10 16785 to 1409, b03 12052 to 161, f04 8039 to 4553, f05 3672 to 1337, b05 2327 to 231, a02 4034 to 2102, f08 3378 to 1958.
- Own pages: 20 new ones (37 pictures: cells with lines, badges, covers, fades, turns, offsets, filters, outlines; uneven lines left, right, only in the head, right to left, wrapped text, without anything sticky; shadows with cuts, rounding, lists), beside Chrome and beside the state before this round. None is further from Chrome.
- Census of 1435 documents: the same two pictures as in the last round and byte-equal to them. This round changes 0. Both were looked at beside their reference.
- The three commits were built and tested together, not one by one.

### What stays wrong after R7

- A collapsed table written right to left with a sticky head: the converter bakes `sticky` away, and the lines are drawn double (i04, f19, d05).
- A head cell with `<br>` in it makes its column too wide, as if its text were one line (cause not looked into): h08, the next column stands about 30 px off; same before.
- A thin pale seam between cells at a fractional edge in the photo; in f08 the blue shadow is seen in it as one pale column.
- A visible child of a hidden parent with a drop-shadow() throws none (f09).
- The list above without its first two entries.

## Repair after the 60 samples (V1 to V6)

Tree: `campaign/wave63` at `9b6ed3a67`, branch `wave63/ios`. Numbers are clearly different pixels before and after (`result.json`).

### V1: `display: contents` at the top of the page (`1d2ade221`), parity-a e01, e02, e03, f02, g04

- Wrong: the wrapper stayed as a box round the sticky one, and a sticky box cannot leave its block, so it scrolled away. Same fault as S1 on Android.
- Changed: `ContentsUnboxing.unboxRoots` puts the children of such a wrapper among the top-level boxes. Boxes the runtime makes itself carry a mark (`IRMeta.isMade`, `IRComponent.made`) that no document can carry; `StickyLimit.passesThrough` reads it and no longer the end of an id (D7 b).
- `testWhatIsPassedThrough` was changed: its rows with ids like `x#line` pinned the old rule. `testTheRuntimesOwnBoxesAreAllKnown` became `testTheRuntimesOwnBoxesSayWhatTheyAre`.
- 14744 to 0 in all of them; d15 (sidebar) 9424 to 0 through the same change.

### V2: the number of an `inside` item (`246f2acb6`), d16, e13, f09

- Wrong: the number of a sticky item was only joined with plain text. An item with a phrase, a box, a `<br>`, a list or a block lost it or got it on the wrong line.
- Changed: `InsideMarkerText.join`, `InsideMarkerFirstLine.split`, `ListMarkerLinePlacement.startsWithBlock`, `HandedListMarker.ink`.
- d16 9296 to 14, e13 11117 to 2, f09 17421 to 16. That a sticky item stops at the end of its list was right already; `testAStickyItemStopsAtTheEndOfItsList` is a guard, never red.

### V3: pages only the iPhone drew wrong (`c26fb57ee`)

| page | cause | change | before, after |
|---|---|---|---|
| d22 | cells with px widths kept the nested rows, where a cell is as high as its content: the sticky box had no way to go | `TableSharedColumns.sticks` (twin of Compose), read by `TableSpanGrid.of` and `CollapsedBorderConflict.resolve` | 7182, 0 |
| e19 | the grid beside a caption took the level of its sticky cells, so all of it was painted over the sticky caption | `StickyPaint.levels(among:)`: the grid is a plain box there, a copy shows its sticky cells | 2597, 45 |
| d27 | in a copy of a paragraph the letters were hidden together with the sticky box on the line | `UnseenLetters` in `PlaceholderLabel` | 1433, 0 |
| d32 | a line with an inline-block was not cut at the block after it, so the column was too narrow | `AnonymousLineCut.isOnLine` | 5516, 89 |
| e14 | text and boxes in an inline-block were laid out as a row | `RowHostBreaks.folds`: an inline-block is a block container inside | 1066, 0 |
| f12 | the blocks in an inline-block with a width did not fill it, unless there was only one | `InlineBlockFlow.fills` | 3166, 2 |
| i d06 | `expialidocious-word` was measured to break after the hyphen, but the box got one line | `SoftHyphenPolicy.admitsPreBreak` | 2559, 510 soft units left (6 px lines, see seams) |
| d15 | see V1 | | 9424, 0 |
| e16 | NOT repaired: `display: inline-table` among words is drawn as a block. The line code knows no table as a box on a line; the same page is wrong on Android | | unchanged |

e14, f12, d32 and d06 are faults without any sticky box too. d32 keeps 2 px: the line in the cell is 2 px less high than in Chrome.

### V4: the samples (`c6792d1bd`)

- u006: a top-level box has no parent that says its width, so a share of padding was 0. `ComponentRenderer` now takes the width the box fills. 36 to 0.
- u009: `BoxLine.place` broke the line although `white-space: nowrap` was set; the fourth chip stood on a second line that the bar cut off. New argument `breaks`. 1546 to 2.
- u039, u059: `MarginCollapse.hoistAllowed` took `clip` for a formatting context (css-overflow-3 section 3.1 says it only cuts). u039 59418 to 0; u059 had no clearly different pixel in the count, its summed distance went from 436 to 93. The float code (`FloatAvoidPlan`, `FloatClearanceModel`) still takes `clip` for one; no page shows it, both phones have it in one table, so it was left.
- u037: on a screen SwiftUI stretches `AngularGradient` with the box (in a picture of ImageRenderer it does not, so no raster test had seen it). `ConicField` draws it in a square and cuts it. Only on pages: single components keep their accepted pictures.
- u029: `StickyPaint.spilled`: a sticky box with an outer shadow in a plain parent is drawn by a copy over the plain box after the parent. Only `box-shadow`; an `outline` in the same place is still covered.
- u018 (pale line between head cells) NOT changed: a seam at a fractional edge in the photo with one pixel per point, see R5 to R7, finding 1.
- u026 (pale ring round a circle) NOT changed: ground and border are both smoothed at the same outer edge, and the ground is seen through. Chrome makes the ground smaller where an opaque border hides it. The same change here would touch every rounded box with a border in the scored set, so it is no small one.

### V5: the review, iPhone side (`6f96bfc87`)

| nr | what |
|---|---|
| 1, 5, 6 | held already; rows added for a variable without a value beside another inset |
| 2 | held already (`TableOverflow.resolve`); row added |
| 3 | V1 |
| 4 | the iPhone was right (D7 c); row added |
| 7 | `TableSpanGrid.swift` 280, `FilterApplier.swift` 300 lines; moved to `TableCellContent.swift` and `FilterChain.swift`, nothing else changed in them |
| 8 | `StickyRefusal.order`: all reasons are collected, the first of that order is told |
| 9 | `StickyTableParts.holdsAbsolute` stops at every box that contains absolute ones (filter, containment, animation too) |
| 10 | `StickyScroller.holds`: a phrase is none. `StickyAround.inside(moves:)`: an animated transform holds fixed boxes |
| 11 | held already: `UASideMargins` writes the side margins into the document. Guard `testASheetMarginAtTheSides`, never red |
| 12 | `StickyStyle.of` logs `the page has no box for it` |
| 13 | `usesReader` can only be set in debug builds |

A row of a plain item: a phrase that is an item of a flexbox and scrolls is a block in CSS, but both phones ask only the box itself, so it is no scroller there. No page shows it.

### V6: wrong on both phones (`db1c1a3d7`, only the text half of c06)

- c06, one half: a lifted fixed box lost the font and size of its parents (`FixedHoist.strippingFixedDescendants`); now it brings them along like the absolute ones. Also d08 and f01 (62 to 0, 124 to 0). Android has the same fault. The other half stays: a fixed panel is drawn over the whole page, so a later transformed box does not cover it.
- e03: `display: grid` on the body is not laid out, its children are stacked. The page places top-level boxes by itself (`StylePageRoots`).
- f14: an absolute panel with `right: 0` only is lifted to the page, and there its automatic `top` is 0 and not its static place. The overlay would have to know a place from the flow.
- g01: an item with `z-index: -1` must go under the ground of its grid, which is no stacking context (CSS 2.1 Appendix E). The ground is painted by the grid's own view.
- b07: two inline-blocks with margins right in the body stand below each other: `ComposedRootInlineFlow` takes no boxes with margins and effects.

### Proof of V1 to V6

- Every new test was seen red with the sources of the commit before (V1 and V2: 18 failures; V3 to V6: 15 test methods), but for the guards named above and `testTheCentreStaysInTheBox` (arithmetic of the new `ConicField`). For V3 to V6 that was the old source with the new tests; two of them (`testALineWithABoxIsCutAtABlock`, `testAWideBox`) passed there at first, so they tested nothing, and were rewritten until they failed. Numbers 7, 12 and 13 of V5 have no test of their own.
- Whole Swift suite: 3826 tests, 0 failures, 4 skipped. It was run twice: the first time 4 assertions in 3 older tests failed, because the new `ConicFieldTests` opens a page and left Inter registered for the tests after it. `StickyScreenCase.tearDown` now takes it away as the other page tests do; no source file changed between the runs. `spec-cite-validate`: 15 of 15.
- Drawn again: 50 known, 120 and 60 samples, both parity sets. Compared pixel by pixel with the round before: known 0 and the 120 samples 0 pictures changed, the 60 samples 11, parity-a 39, parity-i 6. The 56 changed pictures were looked at beside Chrome in groups (each page, not each place of the scroll). By summed distance all are closer, but for c06@200 (5050 to 5052, the letters are now of the right size in a panel that should be covered), d01@0 (71 to 72, 4 pixels) and d04@0 (same, 8 pixels). d01, d04 and f18@200 changed by 4 to 28 pixels; no reason in this work is known for that, they are right to the eye.
- `result.json` counts clearly different pixels only and does not see u037 or u029; those were judged by eye and by summed distance (2110 to 210, 279 to 181).
- Census of 1435 documents: 3 pictures changed, none clearly. `currentcolor-003` (accepted) and `inline-child-with-filter` as in the rounds before, at most 2 of 255. `css-pseudo/first-letter-exclude-block-child-marker`: its numbers are now black as in Chrome (V2), distance to the reference 345044 to 333680.
- The commits V3 to V6 were built and tested together, not one by one. After the drawings and the census only a comment in `FixedHoist.swift` changed in the sources.

### Risks

- `StickyPaint.levels` now looks through all children on a page with a sticky box, not only the passed ones. Only when a body is evaluated, never while scrolling (`testNothingIsMadeAgainWhileThePageScrolls`).
- `RowHostBreaks` and the hyphen rule hold for single components as well, not only for pages. A search of `fixtures/` for a `text` value with a hyphen between letters found none; text beside boxes in an inline-block was not searched for, and the single-component baselines were not drawn again.

## Repair after the third check (W1 to W5, last round)

The checker reported seven findings. Four are repaired, two in part, one is refuted as a fault of `clip`.

| finding | verdict | commit |
|---|---|---|
| 1 nowrap cell of chips | right, brought in by V4; repaired | W1 `80911ebe2` |
| 2 font of a lifted fixed box | right, half brought in by V6; repaired | W2 `564757c89` |
| 3 sticky `inside` item with `<br>` / with a float | `<br>` repaired; the float is older and stays | W3 `5f6bf1b70` |
| 4 share of a top margin does not collapse | right; repaired for top-level boxes | W5 `93d400adc` |
| 5 `overflow: clip` keeps margins inside | the pictures are right, the cause is not `clip`; stays | none |
| 6 hyphen word with letter-spacing | right; repaired | W4 `a8c916353` |
| 7 first line of an `inside` item not centred | right; repaired for numbers, not for discs | W3 |

### What was wrong and what changed

- W1: V4 stopped the line from wrapping, but the table still measured the cell as if it wrapped. `TableCellExtents.content`: with `nowrap` the least width is the whole line; a `<br>` ends the line. The same measure serves flex items, where chips lay over the words beside them too.
- W2: `AbsposPageHoist` carried `.8em` to the page and the page counted it from 16 px. It now carries the computed size in pixels, and the bold and slant that a tag (`h1`, `b`, `i`) gives. Holds for absolute boxes that are lifted, too.
- W3: `InsideSymbolMarker.plan` now takes a sticky item with phrases and `<br>`, so the disc is painted on the first line. Its room is a `text-indent`, and that moved every line of a text with a `<br>`: `FirstLineIndent.applies(isCut:)` and `behindFirstLine` keep it to the first line (css-text-3 section 8.1). This also repairs every ordinary paragraph with `text-indent` and a `<br>` (page n08: 7 paragraphs, all but the hanging one wrong before). `ListMarkerRow.isAlignedLine`: the line that was cut out of a centred or right-aligned item is one text with its number.
- W4: `SpentHyphen.opportunityText`: a line that ends in its hyphen has no break in front of it.
- W5: `StylePageRoots.rootPlans(for:width:)` gives the width of the page to the collapse of top-level margins, so a share counts there.

Test pinned the other way and changed: `HangingIndentTests.testOnlyTheLabelThatBeginsTheBlockHangs` held that a positive indent stays on text behind a `<br>`. That was the fault itself; it is now `testOnlyTheLabelThatBeginsTheBlockIsIndented`.

### Proof

- Red first: 8 test methods (6 new, 2 extended) failed with the changed rules switched off again by hand in the sources (one run, 18 failed assertions), and pass with them. The old files themselves were not put back, since the new tests use new arguments.
- Whole Swift suite: 3832 tests, 0 failures, 4 skipped. `spec-cite-validate`: 15 of 15.
- Census of 1435 documents: every picture is the same file as in the round before, so the same three differ from the base (`currentcolor-003` accepted, `inline-child-with-filter`, `first-letter-exclude-block-child-marker`), none clearly.
- Drawn again: known, unseen, unseen2, both parity sets. Nothing changed but d04@0 (8 pixels), s015@150 (8) and f18@200 (28). That is noise of the photo: drawn again, d04 and f18 give the picture of the round before, and the state before that round gives the new picture of s015. This also explains the "no reason known" for d04 and f18 above.
- The checker's own pages: 16 pictures changed; summed distance to Chrome falls or stays in all. p09 7865 to 695, p16 1591 to 1241, q05 1777 to 1364, q12 1481 to 930, q13@0 8672 to 8230, q21@520 6352 to 6236 (the other three places the same: what is left there is the 20 px of the float), r04 2355 to 1422, t01 to t04 625 to 212, t05 1109 to 523. All 16 were looked at beside Chrome.
- Eight own pages (n01 to n08) were looked at beside Chrome.
- The five commits were built and tested together, not one by one.

### What stays, with the cause

- Finding 5: an ordinary box (`overflow: visible`) with `min-height`, or with a negative `margin-top`, keeps the margins of its children inside just the same (page n02: 38 px high instead of 30, with or without `clip`). It is a gap of the margin collapse in general, older than the wave.
- An `inside` item with a float: `InsideMarkerFirstLine.within` refuses floats, because the float code knows the item by its id and would lose it when the line is cut out. Item 20 px too high, all after it too low; the same before V1 to V6.
- `text-align: center` with an `inside` item that is only text and does not stick ("1. Plain"), and with a disc: the marker stays at the left. Older.
- A child with a share of margin inside a block: its margin does not go out through the block (n06). Only top-level boxes were repaired.
- `<button>`s in a nowrap cell still stand on two lines; the column is now as wide as in Chrome. Another packer than the one for inline-blocks, same before.
- The other old faults the checker lists (non-sticky `inside` items, top-level inline-blocks and floats, `max-width` and `display: flex` on the body, fixed box in `display: none`, repeating conic gradients, captions, row spans) were not touched.
- Still open from V3 to V6: e16, u018, u026, c06 (the covering half), e03, f14, g01, b07.
- For Android: the fault of finding 2 was not looked for there in this round.

### Risks

- W3 changes `text-indent` for every page and scored document with a `<br>`; the census shows no document that it reaches.
- W1 and W4 hold for single components as well. Their baselines were not drawn again.

STATUS: PARTIAL — findings 1, 2, 4, 6 repaired, 3 and 7 in part, 5 refuted as a fault of clip; left with causes above: floats and centred discs in inside items, margins through min-height, and from before e16, u018, u026, c06 covering, e03, f14, g01, b07

## Last read: repairs X1 to X4

Four commits on `wave63/ios`, on top of `b9e301e6b`.

- X1 `e6139f4dd`, half right. A size by `var()` that comes to pixels (`11px`, a fallback, `.6em`, `calc(var(--fs) * 2)`) was right already: `ComputedLengths` resolves it with the variables before the box is lifted, and the page reader writes no variables at all (12 pages with lifted boxes are as in Chrome, before and after). Two faults were real, both only in documents that carry variables: a size nobody knows yet (`--fs: 5vw`) became the size of the parent, and a lifted box lost the variables of its ancestors, so a colour by `var()` was gone. `AbsposPageHoist.variables` now goes down the walk and with the box. Seen in a test, not on a page.
- X2 `cd9e237da`, right. `FirstLineIndent.leavesLine`: a float, `display: none` (also in a media block that holds) and an empty phrase leave the first line to the text; text behind the last child asks the same. A run of text now gets its indent on the first line only, before it moved all its lines; that also repairs plain text with a block after it (b06). A space before the words is dropped, or the strip of the indent went with it.
- X3 `614506c80`, right. `StickyLimit.free` finds once per page which boxes have no sticky box in them; `StickyAround.free` carries them, and `StickyPaint.levels`, `StickyGhost.levels`, `stickyRoom` and `stickyParts` do not look into those. The map is below the guard. A box the runtime makes later is not in the list and is looked through as before. One pass of `levels` over 4095 boxes: 48 ms before, 1.6 ms after, and 6 ms once for the list (one timing, test not kept).
- X4 `734f7a5c5`, ported. `TableOverflow.doesNothing`, read by `TrackPaintsNothing.holds` and `CollapsedBorderConflict.isBorderBand`: `overflow: auto`, `scroll` and `visible` on rows, groups and columns keep the columns. The header of `TrackPaintsNothing` now says where its list and the one of Compose differ.

Proof:

- New tests, each seen red: X1, X2 and X4 with the old sources, the space of X2 and the lookup of X3 with that one rule switched off.
- Whole Swift suite: 3836 tests, 0 failures, 4 skipped. `spec-cite-validate`: 15 of 15.
- Drawn again and compared with the last joined pictures: known 114 of 114, unseen 277 of 277, unseen2 176 of 176 are the same files.
- Census of 1435 documents: the same three differ from the base (`currentcolor-003`, `inline-child-with-filter`, `first-letter-exclude-block-child-marker`), none clearly.
- 32 own pages (a01 to a12, b01 to b16, c01 to c04) looked at beside Chrome. Single-component baselines were not drawn again.

What stays, all older:

- A hidden box in the middle of a line, with a block after it, cuts the line in two (`First <span hidden>x</span> and more`, b05; also `<b>` with a block after it, b09).
- An empty `<a name=x></a>` before the text still takes the indent away: `a` is not among the empty phrases (`InlineRunFlow.emptyMemberTags`, same list on Compose).
- An empty inline-block at the start of a line, and `visibility: hidden` on a line whose letters are painted (b10).
- `overflow: hidden` on a row still gives one column per table width (c04), on Compose too by its test.
- A lifted box that sets a variable again which its parent used for an inherited value gets that value with its own variable.
- Whether Android has the faults of X1 and X2 was not looked at.

STATUS: PARTIAL — X1 to X4 done; left are the older faults named in this section and in the one before
