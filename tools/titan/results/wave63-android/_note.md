# wave63 / android — U1 to U8, repairs R1 to R7, S1 to S7, V1 to V6 and W1, W2 below (branch wave63/android)

## U1 StickyShift — eeb3b677f
- What: `StickyShift.of` (layout/position/StickyShift.kt), one axis, pure. Table `tools/titan/fixtures/sticky-shift/table.json`, 33 rows straight from CONTRACT §1.
- Proof: `StickyShiftTest` red with a mutated function (returned 0 for every box), green now.

## U2 StickyPlan — 09331e9eb
- What: `StickyPlan` + `StickyLimit`, `StickyScroller`, `StickyInset`, `StickyMargins`, `StickyBodies`, `StickyPaint`, `StickyOrder`, `StickyRefusal`; `StylePageRefusal` names the reasons, new key `page.sticky-order`; Host refuses all with the first reason alone.
- Proof: `StickyPlanTest` 17 rows (contents, inline parents, grid decision 500 / -140, hidden and clip, body overflow, fixed bar, units, rtl, UA margins, media, levels, each reason, Host). With ten rules switched off 11 of 17 red.
- Pinned test changed: `StylePagePinnedTest.testTheRefusalsAndTheirKeys` (named by CONTRACT §5: plain `top` in a page now no refusal, Host row added, key set). `StylePageInAppsTest` only passes the new argument (null).

## U3 StickyNode, StickyPage and wiring — f8d2e07f9
- What: `StickyNode` (placement only, layer of its own), `StickyPage` (sheet, layer, content boxes, body without its outer gaps), `rememberStickyPage`; `RenderComponent` / `RenderListItemMarker` take the node once (`StickyPage.LocalHeld`); wrappers of the renderer, flex, grid and page flow take the levels (`order`, `orderItem`); `FloatFlowLayout` paints floats below 0.5 on such a page; the static absolute root gets 0.5 instead of 1 there.
- SMOOTH, private emulator, state logged after every drawn frame, 1 px steps + drag + two flings (up to 107 px a frame): header at y = 0 in EVERY frame (k001 226 + 68 frames, k003 221, m018 72). Composed / measured / drawn counters did not move from the first to the last frame in k001, k003, k008, k009, k025, k043, m001, m005, m018; only the sticky nodes were placed, once a frame each. Marker and item of m001 have the same y in each frame. Same page without sticky: no StickyPage, no node, 0 placements. Counters were temporary and are not in the commit.
- `StickyPageTest` (3) red with three terms removed, green now. Whole Compose suite: 5331 tests, 0 failures. `spec-cite-validate`: 15 pass.
- Known samples, `solid` before -> now at the scrolled places: every sample of these units is at the letter noise it has at rest, apart from the ones below (k001 18187 -> 7, k004 22464 -> 13, k009 20133 -> 118, k026 11092 -> 29, k034 114848 -> 2, k042 72612 -> 2, k050 14236 -> 0). Inner scrollers k036, k038, k039, k040 are right too for the page scroll. All 12 sheets looked at beside Chrome.
- 23 samples of my own (list markers, auto / % margins, body margin + padding, collapsed margins, absolute siblings, floats, grid rows, sideways inset, opacity / overflow / transform siblings, z mix, inline-block): all stick as Chrome. They found one defect of mine, a `%` margin read as 0 where the width is only known to the line; repaired.
- Scored pages: 2 of 1435 documents hold a sticky box (css-transforms 3dtransform-and-position-sticky-001/-002); drawn, looked at: pictures unchanged (132 px -> 132). Without a sticky page each touched line gives what it gave before.

## U5 tables and U6 inner scrollers, transforms — 0f05a6b33 (ONE commit: both change the same lines of StickyPage and StickyPlan)
- Was wrong: sticky cells, rows and groups were refused; a `position` on `thead` also took the table off its tracks, so k022 drew one column.
- What: `StickyTable` (what the table holds them in, colours of rows, `holdsAbsolute`), `StickyCells` (pure: order of the layers, which boxes move each, half lines), `StickyTracks` (Compose side of it), `TableCellLayers.Part.GROUND / AREA`, `StickyInFlow` takes `Position` and `ZIndex` off sticky tracks, `StickyPage.row` for tables without tracks (each row alone). Rows and groups have no node: every layer of their cells moves with the ONE band of the row or group.
- Collapsed: lines stay in the table, WHOLE; the colour of a sticky cell ends at them (`StickyCells.colourOf`). Chrome 155 paints so: at a stuck header one sees the lines beside it and, above it, a strip of half a line where the rows pass. My first version covered half of each line; `solid` did not show it, the zoomed picture did.
- Sticky box in a cell: may go to the end of the cell's content box, which is as high as the row (`StickyPlan.areas`), as in Chrome.
- U6: `StickyBox.frames` + `StickyPage.frame / corner`: from box to box past each transform, also one that an animation or transition sets. The reason `transform` is gone. Inner scrollers needed no more code.
- Refused still, `a table that cannot move its rows`: an absolute child counts from the sticky row or group; a sticky group of several rows in a table without tracks.

## U7 what belongs over a sticky box — a171fd0fb, d6dd982b5
- Was wrong: a `position: relative` card in a plain block after a z-auto header went UNDER it; sticky cells under the page header (k023).
- What: `StickyTurns` (pure: which boxes, order, what cuts them), `StickyTurnsLayer` (the block that holds the header draws them at their turn over its content), `PaintedLater` of wave 62 is what records them (now with parts for table cells, and it draws a box normally until somebody shows it). Also for list items with their markers and for flex and grid items.
- Still counted in `page.sticky-order`: a phrase in a line, columns, vertical writing, zoom, a cutting table, a `%` or flow-relative radius on the box that cuts; header over page-level absolute or fixed boxes of a lower level.

## U8 — e1698a635, d1941cdab
- `StickyPositionWrapper.kt`, `PositionApplier.needsStickyWrapper` deleted; comments and `runtimes/compose/README.md` say what is true now. `docs/BACKLOG.md` 62.2 is NOT touched: it is one entry for both phones, for whoever closes the wave.

## Proof for U5 to U8
- SMOOTH, private emulator, every drawn frame logged, drag + two flings up to 93 px a frame: composed, measured and drawn counters the same in the first and the last frame in k021, k023, t03 (collapsed thead), x04 (two transforms), p02, p03, p08 (paint turns); only the sticky nodes are placed. Headers at one y in every frame once they stick. The first version of U7 drew the content again in each frame (p08 36 -> 1114 draws); the content has a layer of its own now (36 -> 36). Counters were temporary, not committed.
- Tests: all 7 of `StickyCellsTest`, all 5 of `StickyTurnsTest`, and the new rows in `StickyPlanTest` and `StickyPageTest` were seen red with their rules removed, in two rounds.
- Whole Compose suite: 5345 tests, 0 failures, 33 skipped. `spec-cite-validate`: 15 pass.
- Pinned rows changed, all from U2 of this lane: `StickyPlanTest` "each reason to stay" (rotate and `th` in a plain table no longer refused, CONTRACT section 5) and "boxes painted on the wrong side" (they are drawn right now).
- Pinned source text changed (each names a call of the renderer that is still made and got one more part): `BackfaceAncestryTest` "the renderer reads, applies and publishes the channel", `CanvasBodyWidthTest` "the canvas lays its flow out in it...", `OverTallContentTest` "the renderer lays the content out with it", `TableRowBoxesTest` "RenderTableContent iterates the boxed rows...".
- Own samples: 38 (tables, transforms, order) + 16 (second round) + 3 (flex boxes with `overflow: auto`), each at 2 to 4 places, looked at beside Chrome.
- Known samples, `solid` before -> now: k021@250 14626 -> 520, k022@300 14136 -> 445, k023@100 9844 -> 0, k024@0 15145 -> 40, @200 15110 -> 43 (tables at their letter noise: k021 has 423 and k022 429 at rest). No other sample changed against U3. All 12 sheets looked at; the final run is the same to the pixel in all 114 pictures.
- CENSUS: all 1435 documents drawn with the app of the base (403a9ff34) and with this one on the same emulator: 0 pictures changed, none missing. The two apps were checked to differ.

## Still wrong, by sample
- k047@300 (15712): the reader turned the right-to-left sidebar into `position: absolute` at fixed px. The document no longer says sticky, so no phone can do it. Reader's lane. My own right-to-left collapsed table (t16) is the same.
- k044@300 and a transformed block over a later plain block: repaired, see R2.
- k032@0 (2935): header right, over the float; the float is 14 px too low, because the margin of the paragraph after it moves it. Old, at rest too.
- Old, own samples, at rest too: a `%` top margin does not collapse with the parent; `width: 50%` with `%` padding is drawn as a border box; a block that holds only a float is as high as the float; a negative top margin does not go through an `overflow: clip` parent (q05, 5 px).
- `solid` does not count pale grey against white, nor thin lines: look at the sheets.

## Risks
- A way through the renderer without a probe logs the one line of `page.sticky` with `the page has no box for it` (R4).
- Inner scrollers: no box of a page scrolls in itself on Android (seen on the device: a drag on a flex column with `overflow: auto` moves the page; the `verticalScroll` in RenderComponentContent is not reached by a flex box with children). So only scroll place 0 exists. If that path is ever used, a sticky box in it has to be placed again when the inner box moves.
- The iPhone must paint the colour of a sticky cell in a collapsed table the same way (ends at the lines), or the two differ by half a line.

# Second round: R1 to R7, after 120 unseen samples and the checker

## R1 s105, a frame that never ended
- What it was: no crash and no hang, an endless loop in ONE frame. `dispatchDraw -> measureAndLayout -> BoxLineLayout -> StickyNode` in the dump the system had kept. The line of inline blocks asks its boxes for their baseline while it measures. Compose answers by placing them with `coordinates == null`, so the sticky box went to 0, then in the real placement to 10; a new place is a new baseline for Compose, so the line was measured again, asked again, and so on.
- Repair (`StickyNode`): the place stays 0 for the layout, the box moves by the translation of its own layer. Compose tells nobody below about a layer, so a sticky box inside a sticky box is placed again by hand (`StickyPage.carried`, `StickyBox.within`).
- Looked for the same loop: 18 pages of my own (baseline lines, inline-table, table cells with `vertical-align: baseline`, flex wrap with baseline items, grid, floats, nested sticky boxes, columns, lists, transforms) at 56 places: all drawn, no time out. `StaticPlace.reader()` reads `coordinates` in the same way and does not move by it.
- Test: `StickyNodeTest` places the node as a line that asks for a baseline does and counts its places: one, however often it is asked. Red with the old placement.

## R5 what holds a sticky box, and what scrolls it (D3)
- `StickyScroller.of` goes along the containing blocks: past an absolute box to the next box that is positioned or holds absolute boxes (transform, filter, contain, an animated move), past a fixed one to the next that holds fixed ones.
- `StickyLimit.isMade`: a box the runtime made for a line, for a strip beside a float, or for a cut text holds nothing (l12: the label stopped 60 px too early).
- A cell of a table without tracks tells its own height (`StickyPage.cell`); before, its box could only move inside its own content.

## R2 a moved parent (D1)
- `StickyPaint.lifting`, the twin of the iPhone rule, with its table of cases: a box that holds a sticky one at any depth and is transformed, animated, relative with an inset, or beside a negative margin gets its level and is what `StickyTurns` counts from. `StickyPaint.level` looks through `display: contents`.
- s095 is the same as Chrome to the pixel at all three places, k044@300 300 -> letters only.

## R4 the checker's findings
- One key, one sentence, made once per page (`StickyPage.lost`), nothing built per frame. `corner()` gives null for a transformed box without a probe and the box stays; before, that box was passed over.
- Cells that only move sideways: NOT done, it is not simple. Not reading the scroll place gained nothing (66 cells of s036 were still placed in every frame): Compose places a box again that asked for its coordinates whenever the page moves. Tried, measured, taken back. It is a placement only; nothing is measured or drawn again.
- D2: columns, depth, transforms and scrollers of a `display: contents` box do not count; vertical writing and zoom do, its children inherit them.
- `StylePageDocument.mayStick` is asked once for a document; `PagePlacement` and the plan do nothing without it. Comment names `StickyTurnsLayer`.
- Pinned text changed: `PagePlacementTest` "the page canvas calls the rewrites" and `InsideMarkerTextTest` "the renderer asks before it draws the row" (the same calls, one more argument each).

## R3 and R7 tables
- s036, 72 px instead of 65: LETTERS. The app has no Arial: its bold digits are 8.05 px wide at 14 px, Arial's 7.79, and its "Name" and "Score" are narrower (37 and 36.5 against 38 and 39). Compose rounds each text up to whole px. 17 : 38 : 37 of 390 is 72, 161, 157, which is what is drawn. The iPhone has Arial. Not repaired: the rule is right, a font file for the app would be the repair.
- s035, s011, s012, s047, s052: letters only; every edge stands where Chrome has it (s035: the yellow column ends at 90 in both).
- `TableSpanGrid.floors` / `rowHeights`: rows start with their own heights. On Android it only showed in a row whose cells ALL go on into the next one: `PageTableSizes` moved the height of the row to its cells and there was no cell to keep it (r13). Such a row keeps it now.
- s040, the column line at 198 instead of 194: repaired (`CollapsedLineShare`, twin of the iPhone file). It is at 194 now. Also checked: three columns, fixed layout, percent, px, colspan, unequal lines, bottom lines only: all column lines as in Chrome.
- A table with a sticky box in a cell is placed on tracks also when all its cells have a width in px: its cells are as high as the row then, and `vertical-align` counts (r16, l08).

## R6 numbers of an `inside` list
- It went along, but beside the item's ground, and the number the item passed over was seen under it. In an item that sticks it is now the first word of the text (`InsideMarkerText.join(sticks)`, as on the iPhone), also in front of a phrase like `<b>`.

## Proof of the second round
- Tests: each new test seen red, all in one run with its rule switched off (floors, line shares, tracks for sticky cells, numbers, lifting, containing blocks, silent transform, made boxes, contents). Whole Compose suite 5355 tests, 0 failures, 33 skipped. `spec-cite-validate` 15 pass.
- 120 unseen samples, 277 pictures, all looked at beside Chrome: 269 the same to the pixel as those the two readers judged; s040, s095 changed and s105 is there again, all as in Chrome. 50 known samples, 114 pictures, all looked at: only k044@300 changed, to letters only. The last commit was drawn again with 11 samples: the same pictures.
- Own pages: r01 to r16 (one or more for each unit), c01 to c12 (collapsed tables, baseline lines, scaled parent), l01 to l18 (loops).
- CENSUS 1435 documents against the pictures kept from the wave before: 1 differs, `backdrop-filter-basic-blur`, and it is not from here: the base of this wave (403a9ff34) draws the very same file. It is like its reference now; the kept picture is the older one. So 0 changed pictures by this lane.
- SMOOTH, counters on the device (temporary, in a copy of the tree), drag and two flings, k001, k003, m001, k021, s105, s095, s036, r09: composed, measured and drawn are the same in the first and the last frame, only sticky boxes are placed. Headers at one y in every frame. At rest nothing at all happens any more (two looks 3 s apart are equal), s105 too.

## Still wrong after the second round
- s113: of two floats, one left and one right, the right one drops to a second row when a `clear: both` box follows. Old, both phones, not sticky.
- s115@300 and k047@300, and collapsed right-to-left tables (c07): the reader turns right-to-left pages into absolute boxes at fixed px. Reader's lane.
- k032@0: the float 14 px too low, as before.
- r10: `list-style-position: inside` in front of a `<p>` without a `display` of its own: Chrome gives the number a line of its own, here it stands beside the paragraph and, when the item sticks, without its ground. `ListMarkerLinePlacement.ownsFirstLine` asks for a declared `display`. Old, and a rule of both phones.
- r13: what a cell over two rows needs beyond their heights goes to its last row; Chrome shares it out by their heights (67 / 33 instead of 60 / 40). Old, a rule of both phones.
- l08@0: a baseline cell whose text is in a block does not come down to the big text beside it (15 px). l11: an inline-table among words is a block. l14: `align-items: baseline` in a grid. All old, at rest too.

# Third round: S1 to S7, after the second checker (nine findings: six repaired, three left with reasons)

## S1 a sticky box in a top-level `display: contents` wrapper — 0b3809aa1
- Wrong: the wrapper was drawn as a block of the page, so the box could not leave it. The limit in the plan was right (the body), the box of the flow was not.
- `ContentsUnboxing.unboxRoots`, called by `PagePlacement.rewrite` when the page may stick: a root that is `contents` and holds only blocks is replaced by its children. `StickyPlan`: a wrapper that stays has the level of what is in it, and is never sticky itself.
- Risk / left: a root wrapper that holds words beside a sticky block is kept as a block; its words stand in lines of their own (a02@0), as before.

## S2 an absolute child of a header that also holds a fixed child — 48ca8ffef
- Wrong: the fixed child is lifted to the page, but the header still counted it as one of the boxes it places, and laid the absolute child behind its text.
- `AbsoluteLayer.split(host, pageTakesFixed)`, `CanvasRootHoist.takesFixed`, `AncestorLift.resolvePlaceable`, `ComponentRenderer.holdsPlacedBoxes`. It holds for `position: relative` too, there words and a paragraph stood on one spot (c02).
- Risk: general for relative boxes with a fixed child. Census 0 changed.

## S3 the number of an `inside` item in front of a break, a box, a list or a paragraph — 3807708c6
- `InsideMarkerText.join` asks `InlineLevel::holds`; `InsideMarkerFirstLine.split` / `within` put the number on the first line inside the item's box; `ListMarkerLinePlacement.startsWithBlock`. This also repairs r10 of the list above for items that stick, and `<b>word</b> text <ul>` at rest.

## S4 a sticky item stops where its list ends — d25716beb
- The checker saw it at the item with a nested list; the cause is another: a list drawn as marker rows keeps the bottom margin of its last item inside its box, and the limit was that box. `StickyPage.ground(id, inside)` takes the margin off (`ComponentRenderer.marginsLeftInList`).

## S5 a sticky caption and sticky cells — 049d55d87
- The caption stands beside the grid, so the grid cannot order the two. `StickyTurns` draws the sticky cells after the caption; `StickyPlan.level` no longer lifts the whole grid (its plain cells covered a sticky caption beside a sticky head, a11).

## S6 a row without a cell — ca1801d67
- `TableSpanGrid.keepsHeight` is true for it too; before, the grid was refused and the second column was lost. Older than the wave.

## S7 a box drawn at its turn, found while S5 was measured — 9f6a8881d
- The node that draws such boxes shared the layer of the page: each step of the scroll recorded all plain boxes of the page again (a10: 32 a frame). Older than this round for every host inside the page, S5 brought it to tables with a caption. `StickyTurnsLayer.inLayers` gives the node a layer outside as well.

## Not changed, with reasons
- `border-radius` with `opacity` cuts a child that leaves the box (d06, e08): `BorderRadiusApplier.selfPaintsWithoutClip` refuses partly clear boxes. Not sticky, older, and it touches scored pictures: a unit of its own.
- An `inline-table` among words is lost, not only a block as l11 above says (e16). Not sticky, older: `LinePieces` does not know it.
- What a cell over two rows needs beyond their heights goes to the last row: a rule of both phones (r13).
- `StickyNodeTest` works with stand-ins: right. The JVM suite has no Compose host, so a line that really comes to rest cannot be composed there. The pages d05, d32, e14, e15, e16 stand for it: they timed out before R1 and are drawn now.
- 72 instead of 65 px is letters: agreed, nothing to do.

## Proof of the third round
- Tests: with the rules of S1 to S6 switched off exactly the 10 new or extended tests are red; S7 seen red by itself. Whole Compose suite 5365 tests, 0 failures, 33 skipped. `spec-cite-validate` 15 pass. No pinned test was changed.
- Pictures looked at beside Chrome: 120 unseen (277), 50 known (114), the checker's 69 pages and own pages (293). Nothing that was right is worse. The checker's pages d08, d15, d19, e01, e02, e03, g04, e06, e13, e19, f01, f02, f09 differ from Chrome only in letters now (e01@300 14040 -> 7 solid, d08 3136 -> 0, e19@200 5678 -> 73, f09@250 5871 -> 22); no other of them changed. Drawn once more after S7: all 684 the same to the byte.
- CENSUS 1435 documents, drawn with S1 to S6: 1 differs, `backdrop-filter-basic-blur`, the same file as in the second round, not from this lane. S7 runs only on pages (`StickyPage.Local`), which scored documents are not; the two scored documents with a sticky box were drawn again after it: the same.
- SMOOTH, temporary counters in a copy of the tree, drag and two flings, 70 to 88 frames each: e19, a10, a11, d08, e01, f09, e13 compose and measure nothing; since S7 e19, a10, a11 draw nothing again either (128 in the first and the last frame of a10, before 128 -> 2368). At rest nothing happens.

## Still wrong after the third round
- As in the list of the second round: s113, s115@300, k047@300, k032@0, r13, l08, l14.
- Old, none of them needs a sticky box: a header with words, a `<b>`, an absolute or fixed child AND a block puts its words in lines of their own (c01 to c03: `AnonymousLineCut` wants only words and blocks); an absolute child under a relative box is covered by the next block with a ground (a06, right beside a sticky box); a list with outside markers does not collapse the margins of its items and sets the marker at the top of the margin (a09, b03); the second line of an item with a disc begins after the marker (a08); an absolute child with `aspect-ratio` or `max-content` among several children stays in the flow (b05).
- With S2 a `position: relative` header of that c02 kind (words, `<b>`, fixed child, paragraph) is 40 px higher than before: its words stood on top of the paragraph, now they are in lines of their own, as with an absolute child. Wrong both times, readable now.
- The iPhone should be asked the same five things: contents at the top, fixed beside absolute, the number in front of a break or a box, the end of a list, the caption under sticky cells.

# Fourth round: V1 to V5 (V6 in part), after the unseen samples, the parity pages and the code review

## V1 coloured items of a flex row — 323470827
- Wrong: a `span`, `a` or `b` with a ground and round corners in a flex or grid box, no `display` of its own, lost the ground (u004, u008, u029, u057). `InlineBoxFragments` took the ground away for the text to paint line by line; the text refused it when a font was inherited, so nobody painted it. In and out of sticky bars, in inline-flex, grid and floats.
- Changed: both sides ask one list; an item or a float is one box (`InlineBoxFragments`, `InlineNotTransformable.blockifiedItem`, `ComponentRenderer`). Test `InlineBoxFragmentsTest`.

## V2 cells as one box — 7db554819
- Wrong: a cell with opacity, transform, filter, outline, an offset or an absolute child was painted in parts by the layers of a sticky table; collapsed outer lines of different widths were set by the widest row; `z-index` on a static box had an effect.
- Changed: new `table/CellAsOneBox.kt`, `TableCellContent.kt` (split out of `TableSpanGrid`), `CollapsedLineShare.outerGaps`, `CollapsedBorderConflict.resolve`, `FloatedTableSize`, `TableOwnWidths`, `PageTableSizes`, `ComposedTreeRules.withoutIdleLevel`; `BackgroundImage: ["none"]` leaves a cell plain.
- Tests `StickyCellsTest`, `ComposedTreeRulesTest`, `PageRowsAndColumnsTest`, seen red.

## V3 the shadow of the whole box — 63503e717, and V3b — 2213308c0
- Wrong: opacity was applied to the box alone, so its own drop-shadow showed through; the filter list ran by kind and not in its order; outline and border did not fade; the blend group cut what leaves the box; the menu under a sticky header had no shadow.
- Changed: new `effects/filter/ShadowOfWhole.kt` (list in order, then clip, opacity, blend), `EffectsFacade.apply`, `StyleApplier` 4.5, `BlendModeApplier`. This also repairs parity-a d06 and e08. V3b: `FilterConfig.holdsPlaced`, `BlurLayerGeometry.seenAround`.
- Tests `ShadowOfWholeTest`, `BlurLayerGeometryTest`, seen red. One branch was not seen red by itself: box-shadow inside the whole.
- PIN REMOVED, it encoded the defect: `BorderRadiusSelfPaintTest` "partial opacity keeps the legacy mode" (that mode cut the child, d06/e08); a new row says the opposite. `BackdropContractParityTest` reads the last instead of the first index; `BorderRingPlanTest` and `OneAxisRadiusClipTest` lost a parameter.
- Risk: with an out-of-flow child in a layer the shadow's texture is up to twice the window each way. Only for boxes with a drop-shadow AND such a child.

## V4 lines, margins, shadows — 4c40816e1
- `::before` with text stood outside of border and padding (u044): `BeforeAsOwnText` puts it in front of the element's own text, for elements that are a box to see. First written for all elements with text: that moved a line of `disclosure-styles` away from its reference, so it was narrowed.
- `nowrap` (u009): `BoxLine.staysWhole`, `BoxLineLayout`, `InlineFlowLayout`: one line, cut by the overflow. `overflow: clip` (u039, u059): `BlockMarginCollapse`. Shadow of a bar over the next section (u029@640): `StickyPaint.reaching`.
- `text-align: left` in a right-to-left block: the line had no width to move in (`PreBreakPipeline.alignsAwayFromStart`); not for bare words in a flex row, which hug (`FlexOwnTextItems.hugsWords`).
- Tests `BeforeAsOwnTextTest`, `PageLinesTest`, `BlockMarginCollapseTest`, `StickyTurnsTest`, `PreBreakPipelineClampHyphenTest`, `FlexOwnTextItemsTest`, each seen red.
- Left out: u026, the pale ring. It is the ground's soft edge under the outer edge of the border; a repair would touch every round box with a border.

## V5 the review, D7 — 104b8c16e
- a `overflow: auto` on table parts is no scroller. b made boxes carry `IRComponent.isMade` (not in the format). c only a vertical ancestor refuses. d `var()` without a value is auto. e, f a sticky inset is never an offset; the inset of a state or media block counts once. g `holdsAbsolute` stops at every containing block. h, i, j were right here already. A NaN place moves nothing. `StylePageFlow` split (`StylePageRows`).
- Tests `StickyPlanTest`, `StickyPageTest`, `PositionResolvedOffsetTest`: every rule seen red. PIN REWRITTEN, it encoded the defect: the row of `StickyPlanTest` that knew made boxes by the ending of their id.

## V6
- d06, e08: done with V3. Not repaired, cause beyond a contained change:
  - f03: about 1 px a section, from the letters of the headings.
  - c06: a fixed box is drawn by the page above everything; Chrome puts it under a later transformed box (same level, document order).
  - f14: the static place (`StaticPlace`) is known only to a positioned host; the page's own layer has no such report.
  - e03: `display: grid` on the body is not read by the page flow.
  - g01: a grid item with z -1 must go under the ground of the grid, which is painted by the grid's own modifier.
  - b07, f10: two inline-blocks at the top of the page stand under each other: the page does not join them to a line. Same on the iPhone.

## Still wrong, seen beside it
- Grid items with a given width and `height: auto` are not stretched to the row. Inline-flex rows lack the extra line gap. A collapsed right-to-left table with inner lines of different widths draws them twice as thick (iPhone too). A round box with a dashed border or a gradient cuts a child that leaves it. A box with a width at the top of a right-to-left body stands left. Too long nowrap text with `text-align: left` in a right-to-left box shows its start, not its end. A flex row with bare words: `text-align: right` or `center` moves them, and `left` keeps `justify-content` from doing so.
- For the iPhone: the shadow of a bar over the next section, `BackgroundImage: ["none"]` in `isPlainCell`, logical insets by the box's own writing mode, bare words in a flex row.

## Proof of the fourth round
- Whole Compose suite on the final tree: 5390 tests, 0 failures, 33 skipped. `spec-cite-validate` 15 pass. The first whole run was red at three places (two source pins of the backface work, one citation); the code and the citation were changed, not the pins. So the suite ran twice.
- Two older pins of `PseudoTextFoldTest` were changed while the `::before` rule was too wide and went back to what they were when it was narrowed.
- Pictures drawn again with the final rules and compared with the joined tree: known 114 the same, unseen 277 the same. unseen2 176: 28 changed; u004, u008, u009, u029, u039, u044, u057 come close to Chrome, the others (u012, u023, u056, u059@700) differ by an invisible step or as far from Chrome as before. parity-a 235: 5 changed (d06, e08), parity-i 200: 35 changed; none is further from Chrome. The solid difference fell, for example d04 66075 -> 8119, f17 35231 -> 3889, b02 18745 -> 626, a05@380 13240 -> 343.
- After the drawing only the order of a parameter and two `copy` calls changed (for the pins): 21 pictures drawn once more, the same.
- CENSUS 1435 documents with V1 to V5: 3 differ. `backdrop-filter-basic-blur` as before this lane; `before-preceding-whitespace-dynamic` 917 -> 900 pixels unlike the reference; `disclosure-styles` a little further away, for which the `::before` rule was narrowed. The 20 documents that the three later changes (narrowed `::before`, V3b, bare words in a flex row) can reach were drawn again: only `before-preceding-whitespace-dynamic` differs. The whole census was not repeated after them.
- Not measured again in this round: frames while scrolling. V2 draws cells in layers of the sticky table and V5 reads the insets in the placement alone; both by reading, not by a counter.

# Fifth round: W1 and W2, after the check of V1 to V6

## W1 margins stay in items and cells: f801e41d4
- Wrong, brought in by V4: `overflow: clip` lets margins out, which is right for a block in the flow. A flex item, a grid item or a table cell with it lost its ground above and below its first and last paragraph (e02, e03). A plain item or cell had lost it long before.
- Changed: `ComponentRenderer.keepsMarginsByPlace`: a float, an inline-block, a table cell and an item of a flex box or a grid are formatting contexts by where they stand (css-flexbox-1 §4, css-grid-2 §6, CSS 2.1 §9.4.1). Asked by `pageCollapsePlan` and `marginsLeftInList`; the renderer hands in `AbsoluteLayer.LocalItems.isItem`. So the plain items are right too.
- Test `ClosedEdgesPlanTest`, new row, seen red. No pin changed.

## W2 `overflow: auto` on table parts: 91d26f89b
- Wrong, older than the wave: `overflow: auto` or `scroll` on a row or a row group took the table off its tracks, one column with the first cells only (t04, t05b, h04). Changed: `TableOverflow.doesNothing`, read by `TableSpanGrid.paintsNothing` (so by `CollapsedBorderConflict` too).
- The report "a bar that is sticky through a media block lies over a later sticky `th`" (h04@150) has another cause than it says: not the media block but `overflow: auto` on the TABLE. `StickyTurns` asked for the edge at which the table cuts, there is none, and the head was not drawn at its turn. `StickyTurns.overflow` now reads the used value, and `StickyScroller` asks the same function.
- Tests `TableOverflowTest`, `StickyTurnsTest`, new rows, each seen red. No pin changed.

## Refuted
- "Sticky `thead` whose plain `th` holds an absolute box does not stick" (t03, g04): seen, but it is the decided refusal of CONTRACT section 7, second row: normal place, `page.sticky` in the log. Both phones do the same, `StickyRefusal` with `holdsAbsolute`, and both fall back to one column (drawn side by side here). A repair would be a new subject on both phones: the boxes that count from the row or the group have to be taken out of the cells and drawn in a layer of their own over the whole row or group, which moves with it. In Chrome they count from there, not from the cell. Under `StylePageScrolling.Host` that layer would have to be there too.

## Proof of the fifth round, all on 91d26f89b
- Whole Compose suite 5393 tests, 0 failures. `spec-cite-validate` 15 pass.
- CENSUS, all 1435 documents, whole, after the last change of the lane: 2 differ from the base, `backdrop-filter-basic-blur` (as before the lane) and `before-preceding-whitespace-dynamic` (V4, 2309 -> 2302 pixels unlike the reference, closer). `disclosure-styles` is the same as the base again. Nothing comes from W1 or W2. This closes the open point of the fourth round.
- Pictures drawn again and compared with the end of the fourth round: known 114, unseen 277, unseen2 176, parity-a 235, parity-i 200, all 1002 the same.
- The checker's 44 pages, 77 pictures: 8 changed, each looked at beside Chrome: h04 at all three places, t04, t05b twice, e02, e03; all right now or closer. The plain count is higher for t05b (the letters of the two columns that were missing) and e03 (its lower half stands lower than in Chrome, from the two inline-blocks at the top; every item and cell has its ground).
- Own pages w01 to w07 (cards in a grid, centred and stretched items, column boxes, inline-flex, cells without padding, a sticky bar in an item, `overflow` on rows): the same as Chrome but for w02 and w07 below.
- Not measured: frames while scrolling. Neither unit touches the placement or the drawing of a frame.

## Still wrong, seen beside it
- `overflow: hidden` on a row or a row group still makes the table one column wide (w07), on both phones. Older.
- A body with `display: flex` is laid out as blocks (w02), on both phones. Its children are not known as items, so there the ground of one with `overflow: clip` ends at its paragraph, as for a plain one. This one case is a loss since V4 on a page that is wrong anyway.
- The checker's list of old faults stands as written: inline-blocks and floats at the top of a page, an effect on a cell of a table without sticky parts, the box-shadow of a `th` in a collapsed table, an inset shadow under opacity, an absolute box with `left` in a right-to-left holder, a sticky float over a later sticky block.
- For the iPhone, drawn here with the state of 9b6ed3a67: plain flex and grid items lose their ground above and below (e02, e03, w01, w03), `overflow: clip` in the flow keeps the margins inside (e01, e02), a row or a group with `overflow: auto` leaves one column (t04, t05b, w05, h04).

# Last read: repairs X1 to X4 (d8b43eb6f, 45f5eda38, cef869846, 40813e4c0)

## X1, X2 the texture of a drop-shadow(): d8b43eb6f, 40813e4c0
- Real. A box with a `drop-shadow()` and an out-of-flow child asked for a layer of up to two windows each way as soon as the canvas showed less than the whole display. On a phone that is always so, for the page is lower than the display.
- Now the out-of-flow boxes say where they stand (new `effects/filter/PlacedReach.kt`, `BlurLayerGeometry.withPlaced` instead of `seenAround`). The layer is the canvas clip and these boxes with their own box-shadows, and never farther than one window can show. A menu below another box in the header (a grandchild) counts too; its shadow was missing before (x04, 942 -> 17 clearly different pixels).
- X2: the question is asked only for a box with a `Filter`. No test of its own, the suite cannot compose.
- Layer sizes, measured at 390 x 600 px: card in an `overflow: hidden` parent 640 x 1150 -> 420 x 332; sticky header with a menu (parity-i g03) 434 x 1195 -> 434 x 174; the header of b06 420 x 1186 -> 420 x 132; a relative box with a menu in a sticky header 492 x 1188 -> 422 x 121; cards on the page itself 420 x 630 both times, because there the window was as large as the display.
- Computed, not measured, for a display of 1080 x 2400 and a page 2250 high, 12 cards of 150 x 60: 1794 x 4670 px a card, about 400 MB in all, before; 1160 x 2330 px, about 130 MB in all, after. That is what 12 cards without a badge ask for: each layer still covers the visible page.
- The shadow of the menu in g03 and b06 is the same as before (largest difference one step of 255). The page meant by "g03" is the one of parity-iospages; the g03 of parity-androidpages has no shadow, and it is the same to the byte.
- Risk: ink that sticks out of a placed box without being placed itself (a text too long for its menu) throws no shadow there when the header has a layer of its own.

## X3 a margin in per cent at the top level: 45f5eda38
- Real: `<h2>` and `margin-top: 5%` gave both margins. `StaticEmMargin.edgePx` and `verticalEdges`, `composedRootStackPlan` and `StylePageFlow` take the width of the body's content box, optional as on the iPhone, with the same test numbers (5% of 360 is 18). Page x05: 57429 -> 25 clearly different pixels, x06 (body with margin and padding, a negative share) 10735 -> 12.
- PIN CHANGED: `ComposedCanvasRc1ZOrderSourceTest` holds the text of the call, which has one more argument.

## X4 the text of a lifted box: cef869846
- Real, both faults: `font-size: .5em` counted from the page's size, and the bold and the slant of an h1, b or i were lost. `HoistedInheritance` now carries the computed font (`ComputedFont`) and the sheet's style of the tags, twin of AbsposPageHoist.swift with the same test numbers. It holds for fixed and absolute boxes (r04, and r04 with absolute boxes).
- Seen in q13 and repaired with it: a fixed box inside of `display: none` was drawn. `HoistedInheritance.isGone`; a box that a media block or a state may show again is still walked.
- What stays different in r04 is letters (Georgia is not on the phone). In q13 the paragraph with a `<b>` that holds a fixed box still stands in three lines instead of one: the old fault of c01 to c03.

## Proof
- Each new test seen red with its rule switched off. Whole Compose suite 5397 tests, 0 failures, 33 skipped; tests of the app 56, 0 failures. `spec-cite-validate` 15 pass.
- Drawn again for Android and compared with the last pictures: known 114, unseen 277, unseen2 176, all 567 the same to the byte.
- CENSUS, all 1435 documents, whole, on 40813e4c0: 2 differ from the base, `before-preceding-whitespace-dynamic` (2309 -> 2302 pixels unlike the reference) and `backdrop-filter-basic-blur` (21940 -> 3995), the two known ones. Nothing comes from X1 to X4.
- Not measured: frames while scrolling. The places are asked while drawing; nothing composes or measures for it.

## Still wrong, seen beside it
- A box with words, a placed child and a second absolute child without `top` (`left: -9999px` for a screen reader) lays the placed child below its words, 20 px too low (x07). By reading, not by a picture of the older code, it does not come from these repairs: `AbsoluteMount` refuses the layer when the static place of a child is not known.

# Last read, second check: repairs X5 and X6 (09e9f5f61, 2a72048ae)

## X5 a body that is a flex box or a grid: 09e9f5f61
- Real, brought in by X3 for shares, older for px. The stack of the top-level blocks never asked for the `display` of the body, so margins met where they never do. Only the ones in per cent had been right, because nobody could read them.
- Changed: `bodyHasItems` and `composedRootStackPlan(isItem)`: the margins of two items add up, an empty item too, and out-of-flow boxes between them are looked past. The margins of an item's children stay in the item: the renderer is told so (`AbsoluteLayer.LocalItems` in `StylePageFlow`). For sticky boxes the first and the last margin do not leave such a body (`StickyBodies`).
- With it the ground of a plain item, and of one with `overflow: clip`, on a flex body is whole again: the loss named under W2 ("A body with `display: flex` is laid out as blocks") is gone for a column. A flex ROW is still stacked as blocks.
- Clearly different pixels, before -> after: m05 37183 -> 483 (484 before X3), n01 37143 -> 600, y01 (header, main, footer) 29873 -> 261, y05 57809 -> 599, y07 33404 -> 300, y08 (sticky head and foot, scrolled by 500) 99188 -> 1023; n07 4265, the same.
- Grid bodies n02 147306 -> 140120, what it was before X3, and y02 116727 -> 117821: every margin is right, but the rows of a grid with a minimum height are stretched in Chrome and not here. y09, a flex row, 77859 -> 87556: the two items stand below each other as before, now with their grounds.
- Tests: new `BodyItemsTest`, one row in `StickyPlanTest`, seen red. PIN CHANGED: `ComposedCanvasRc1ZOrderSourceTest` holds the text of the call, which has one more argument.

## X6 a margin in per cent below the top level: 2a72048ae
- Real, and wider than reported. The width given in X3 reaches the top-level blocks only. A body with `max-width` or a border holds its blocks itself, and a page with a float puts them into one block; there, and in every plain block of the page, `BlockMarginRun` reads px only and left the shares to add up.
- Changed: new `page/MarginShares.kt`. The page says in px what the vertical shares come to, from its own width down, as long as the widths are plain arithmetic (padding, border, margins, `width`, `max-width`, `min-width` in px or per cent, both kinds of `box-sizing`). It stops at flex boxes, grids, tables, lists, floats, columns, vertical text and boxes with states or media blocks: there a share is drawn whole, as before.
- Clearly different pixels: n03 22615 -> 210, m04 35152 -> 405, n05 32570 -> 220, q03 32519 -> 169, y03 (container with a section in it) 36159 -> 341, y04 24612 -> 545, y06 (float page, shares in an article) 24378 -> 631.
- Tests: new `MarginSharesTest`, seen red. No pin changed.

## Proof
- Whole Compose suite 5404 tests, 0 failures, 33 skipped; tests of the app 56, 0 failures. `spec-cite-validate` 15 pass.
- 38 pages, 44 pictures: the 29 of the checker and 9 own ones. Of the checker's 33 pictures 26 are the same to the byte as in the check; the 7 others are m04, m05, n01, n02, n03, n05, q03. The changed pages were looked at beside Chrome.
- Drawn again for Android and compared with the last pictures: known 114, unseen 277, unseen2 176, all 567 the same to the byte.
- None of the 1435 documents has a flex or grid body, and none has a vertical margin in per cent anywhere, counted in their files. CENSUS, all 1435 documents, whole, on 2a72048ae: the same to the byte as after X4, so only `before-preceding-whitespace-dynamic` and `backdrop-filter-basic-blur` differ from the base, the two known ones.
- Not measured: frames while scrolling. Neither unit touches placement or drawing; both are worked out once for a page.

## Still open
- For the iPhone, by reading and not drawn: `ComposedRootStack.swift` does not ask for the `display` of the body either, so X5 is needed there too, and `BlockMarginRun.swift` reads px only, so X6 as well.
- A grid body with a minimum height does not stretch its rows, `flex: 1` of a flex body's item takes no room (n07), and a flex row on the body is stacked. All older.

STATUS: COMPLETE
