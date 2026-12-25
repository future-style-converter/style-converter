# Wave 56 miner: css-tables, css-display, css-flexbox, css-grid, css-sizing

Read-only pass, 2026-12-25. Scores: `cells-wave55-final.tsv`; pictures: `runs/wave55-final`. 53 failing cells, all viewed and all listed here.
Nothing was built or run on a device. "Sim" = the frozen scorer (`diffWebVsRef`) run on an edited picture; it shows what a correct
picture would score, not that the fix produces it. None of these tests is in `target-picker-tried.tsv`.
Paths: C = `runtimes/compose/src/main/java/com/styleconverter/runtime`, I = `runtimes/swiftui/Sources/StyleConverterRuntime`.

| # | Cause | Cells | Likely | Confidence | Effort |
|---|---|---:|---:|---|---|
| 1 | Natives: abspos box with aspect-ratio not sized | 6 | 5 | medium | small-medium |
| 2 | Web tables: border-spacing, colspan, unclosed table lost | 3 | 3 | high | small |
| 3 | Android: 50px floor on inset-stretched abspos boxes | 1 | 1 | high | small |
| 4 | iOS: vertical `margin: auto` centres an in-flow block | 1 | 1 | high | small |
| 5 | Web: `auto` dropped from `aspect-ratio` | 1 | 1 | high | small |
| 6 | Natives: floats at the root stack instead of packing | 2 | 2 | medium | small-medium |
| 7 | iOS: column wrap flex measures items at infinite width | 1 | 1 | medium | small |
| 8 | Natives: collapsed borders do not overlap; `<col>` paints | 4 | 3 | medium | medium |
| 9 | Natives: no anonymous table around loose rows/cells | 6 | 5 | medium | medium |
| 10 | `flow-root`: margins, float avoidance, two-keyword display | 5 | 3 | medium | medium |
| 11 | Natives: tables ignore vertical writing-mode | 8 | 1 | low | large |
| 12 | Natives: no fieldset/legend box | 6 | 1 | low | large |
| 13 | Android: table height not given to anonymous rows | 1 | 0 | low | medium |
| - | Walls and unstaffed | 8 | 0 | | |

Sum of "likely": 27. Items 1 to 7 (14 of them) are the cheap part. Expect fewer: predictions in this campaign overshoot.

## 1. Natives do not size an abspos box that has an aspect-ratio
Same cells as `mine-queue-a.md` #3 (count once). `css-sizing/aspect-ratio/`:
- abspos-007 android 0.9525, ios 0.9532; abspos-008 android 0.6409; abspos-009 ios 0.9027; abspos-014 android 0.6409, ios 0.9532.

**Defect.** Ref is a 100x100 square. 007 both and 014 ios are blank; 008/014 android paint 358x390; 009 ios is a full-width bar.
**Cause.** `AbsposInsetStretch.resolve` (C and I, `layout/position`) returns nothing (rule S4) when both axes are auto and no inset pair stretches.
The ratio then falls to the toolkit (`C/sizing/SizingApplier.kt` `aspectRatio`, `I/.../SizeApplierMath` `.aspectRatio(.fit)`), which has no CSS shrink-to-fit.
For 009, `I/StyleEngine/layout/position/AbsposInsetStretch.swift` `resolveFor` treats `height: 100%` as unknown, so rule S6 (height x ratio) is skipped; the S6 comment records this gap. Android resolves percents first (`resolveOutOfFlowPercentSizes`) and passes.
**Fix.** (a) iOS: resolve percent width/height against cbW/cbH before `classify`. (b) New rule S7 in both twins: width = static content width
(007: px child 100; 008: inline-blocks, 200; 014: contain-intrinsic-size 500), clamped by max/min-height x ratio, height = width / ratio.
**Why it crosses.** The other squares on this page layout score 0.9967/0.9974. (a) alone gives 009 ios.
**Risk.** `abspos-001..021` and four `conic-gradient-line-height-relative-units` tests use ratio + abspos. Only seven tests have both sizes auto:
003, 004, 015 (0.997), 021 (0.9527/0.9534, thin), and 007/008/014. 008 ios passes at 0.9682 with a 45px box and should improve.
**Prior.** BACKLOG 1802-1804 names abspos-008 as failing. Never tried.

## 2. Web tables lose three facts from the source
- css-tables/colspan-004 web 0.9990 (red veto); border-conflict-resolution web 0.9404; baseline-vertical web 0.8028.

**Defect.** colspan-004: whole square red. border-conflict: "hello" spans one column instead of four. baseline-vertical: 2px gaps, and the second table is an empty box followed by a horizontal row.
**Cause, three small ones.**
1. `border-spacing` never reaches the web page. The wire is `{type:"single",px:0}`; `runtimes/web/src/engine/table/BorderSpacingExtractor.ts`
   uses `keywordOrRaw` (`_phase10_shared.ts:52`), which returns undefined for it. The browser default (2px) wins. Found by this pass; not in BACKLOG.
2. `colspan`/`rowspan` are not in the `meta.attrs` list in `tools/titan/extract-fixture.mjs`, nor in `runtimes/web/src/renderer/WidgetAttrs.ts`.
3. baseline-vertical ends with an unclosed `<table style="writing-mode: vertical-rl"><tr>`. `adoptsUnclosedBody` in `extract-fixture.mjs` adopts only when the inline style is "box-affecting"; `writing-mode` is not in `BOX_AFFECTING_PROPERTY_PREFIXES`, so the table is emitted empty and its row becomes a root.

**Fix.** Emit one or two px lengths for border-spacing; carry and set colSpan/rowSpan on `td`/`th`; adopt unclosed `<table>` (or add `writing-mode`).
**Why it crosses.** Each test uses real table tags, so the browser then lays out the original table. colspan-004 needs 1 and 2 together (2px spacing would still show red).
baseline-vertical needs 1 and 3 together: sim of stacking today's first table twice gives only 0.846.
**Risk.** Spacing: 25 tests carry the property, 23 scored on web and pass (`s-11-1-1b-001..009`, `absolute-tables-*`, `display-contents-td/tr-001`, `position-relative-008`, `contain-content-004`); most declare 0 and should move toward the ref. `s-11-1-1b-007` declares 10px: check it.
Colspan: natives must keep ignoring it (colspan-004 natives pass at 0.9873/0.9847); `border-collapse-rowspan-cell` web passes at 0.9954.
Unclosed tags: a blunt rule was measured in wave 33 (115 fixtures drift, 15 lose text). Keep it narrow and re-run the extraction diff.
**Prior.** colspan-004 web is listed as an untaken singleton (BACKLOG 3097, wave 54 PLAN). The other two are new.

## 3. Android widens inset-stretched abspos boxes to 50px
- css-flexbox/abspos/flexbox-abspos-child-002 android 0.9847.

**Defect.** The last four `left:0; right:0` children paint 50x10; ref 10x10. iOS and web score 1.0.
**Cause.** `C/core/renderer/ComponentRenderer.kt` ~1472 `animatedSizeFloor`. It applies the 50px placeholder floor when `effectiveProperties !== transitionedProperties` and a width is present that the base lacked, meaning "an animation supplied it".
`AbsposInsetStretch` also injects a Width, so it is mistaken for an animation. Read from code, not observed on a device; it matches exactly which rows are wrong.
**Fix.** Compare against the list as it was after the animation step, before the stretch injection.
**Risk.** Every Android abspos stretched box under 50 wide or 30 tall; they were wrong too. Animation fixtures keep the clamp.
**Prior.** An older fix in `flexLineSpec` (~5983) claims this floor was removed; it covered another path.

## 4. iOS centres an in-flow block with vertical auto margins
- css-sizing/aspect-ratio/auto-margins-001 ios 0.9091.

**Defect.** The square is about 198px too low; x is right.
**Cause.** `I/StyleEngine/spacing/MarginApplier.swift` `build` applies `VAutoFrameModifier` from `MarginConfig.verticalAutoAlignment`. CSS 2.1 10.6.3: auto top/bottom margins are 0 in normal flow.
**Fix.** In WPT capture mode, skip it unless the parent is flex or grid.
**Why it crosses.** Same square and text as the passing siblings (0.997). **Risk.** Census: this is the only corpus test with such margins on a non-flex/grid child. The dark-stage fixture `Margin_Auto_Vertical_Block` needs the old behaviour, hence the gate.
**Prior.** None.

## 5. Web drops `auto` from `aspect-ratio: auto 10/1`
- css-sizing/aspect-ratio/abspos-016 web 0.9043. Same as `mine-queue-a.md` #4 (count once).

**Defect.** 358x100 bar; ref 100x100. **Cause.** `runtimes/web/src/engine/sizing/AspectRatioValue.ts` `extractAspectRatio` drops `ratio.auto`; `SizeApplier.ts` 64-69 emits the plain number. **Fix.** Emit `auto 10 / 1`.
**Risk.** Four other carriers, web passing: block-aspect-ratio-004 (0.9719), -005 (0.9990), -006 (0.9716), -007 (0.9990). **Prior.** Listed in wave 54, never tried.

## 6. Natives stack floats that are root elements
- css-grid/abspos/grid-abspos-staticpos-align-self-safe-001 android 0.9448, ios 0.9448.

**Defect.** Four floated yellow boxes sit in a row in the ref, in a column on both natives. One teal box is also 6px off.
**Cause.** `FloatRowPacking` runs only over a component's children (`blockFloatSegments`, I `Renderer/ComponentRenderer.swift` 3046; Compose twin ~5139). The harness canvas stacks roots itself:
`apps/android-harness/.../screenshot/ScreenshotCaptureScreen.kt` + `ComposedRootInlineFlow.kt`; `apps/ios-harness/.../Screenshot/CaptureCanvas.swift` ~794.
**Fix.** Let the root loop pack runs of consecutive left-floated roots through the same function.
**Why it crosses.** Sim: today's iOS boxes placed in a row, 6px error kept, scores 0.9844.
**Risk.** Nine tests have adjacent floated roots; on the natives all nine fail today, so no native pass is exposed. Expect no flips in the others. Web untouched.
**Prior.** The same idea was refused in wave 54 for `abs-pos-border-offset-001/002` because those reach only 0.84-0.91 (BACKLOG 1677-1678). New here: this test crosses with rows alone. BACKLOG 1692-1693 lists it as untraced.

## 7. iOS column-wrap flex measures an item at infinite width
- css-flexbox/align-content-wrap-004 ios 0.9138.

**Defect.** The second item is about 334px wide on one line; ref wraps its inline-blocks at 100px.
**Cause.** `I/StyleEngine/layout/flexbox/FlowLayout.swift:187` measures each item with `.unspecified`. In a column flow the width is the cross size and must be capped at the container's 100px. Read from code only.
**Fix.** For column direction, if the ideal width exceeds a definite container width, re-measure at that width and place with it.
**Risk.** Every wrapping column flex on iOS whose item is wider than its container (not counted). Android passes the test. **Prior.** None.

## 8. Natives do not overlap collapsed borders, and iOS paints `<col>`
- border-collapse-empty-cell android 0.9290, ios 0.9309; border-collapse-dynamic-col-001 ios 0.9404; border-collapse-dynamic-oof ios 0.9367.

**Defect.** empty-cell: grid 144px wide, ref 134 (each shared border drawn twice). dynamic-col: grid 63px too low. dynamic-oof: 150x150 with a red hole, ref 100x100.
**Cause.** `TableSeparatedTracks.usedSpacing` returns nil for `collapse` and the renderers use spacing 0 (`tableTrackPlan` in Swift, `RenderTableContent` in Kotlin), so each cell keeps its full border.
dynamic-col: the UA-only-column drop (`TableBoxTree.generatesNoBoxes`) is not applied on iOS, and boxes with a declared `table-column` display are kept, so the baked 84x63 column is laid out as content.
dynamic-oof: the table's own border is added whole; CSS 2.1 17.6.2 counts half.
**Fix.** (a) When all cells of a collapsed table share one uniform border, use spacing = minus that border. (b) iOS: remove column boxes from the table's in-flow children. (c) Collapsed table with its own border: outer box = content + half borders.
**Why it crosses.** (b) sim: moving the grid up 63px, double lines kept, scores 0.9843. (a) gives exactly 134px on both axes; not simulated. (c) should reach the usual square score; least sure. Likely 3 of 4.
**Risk.** 30 tests carry `collapse`. Native passes to watch: collapsed-border-positioned-tr-td (0.9740/0.9826), paint-phase-001/002 (android 002 0.9534, thin), color-change-with-compositing, remove-row-group, background-clip-001, box-shadow-001, dynamic-section,
rowspan-cell, extra-height-given-to-all-row-groups-001/002/005, td-different-subpixel-padding...vertical-rl (0.9609/0.9638), ch-units-vrl-003/004 (0.9507/0.9535, thin). Gate (a) on two or more cells with equal non-zero borders.
Android's collapse branch also paints extra lines on purpose (`LocalTableFabricatedCellBorder` comment); leave them.
**Prior.** Column boxes on iOS were left alone in wave 38 (it scored the same 0.9404 then). dynamic-oof is noted in `wave52-plan/native-near-misses.md:70`, not tried.

## 9. Natives build no anonymous table around loose rows and cells
- fixup-dynamic-anonymous-inline-table-001 android 0.9440, ios 0.9456; -002 android 0.9434, ios 0.9456; fixup-dynamic-anonymous-table-001 ios 0.9451.
- height-distribution/percentage-sizing-of-table-cell-007 android 0.9412 (a `<td>` directly in a `<table>`).

**Defect.** inline-table: two 100x50 rows side by side instead of stacked. table-001: two 50x100 cells stacked instead of side by side. cell-007: box at (17,17) instead of (19,19) and 200px tall instead of clipped at 100.
**Cause.** CSS 2.1 17.2.1 wrapping is missing. `table/TableBoxTree` (both) only knows table > group > row > cell. `table/TableBodyForest` does this wrapping, but only when the body itself is a table.
For cell-007 the missing row is my explanation for the lost 2px spacing on Android; not proven. The unclipped `overflow-y: scroll` is a second defect, also on iOS, untraced.
**Fix.** A pure rewrite like TableBodyForest: wrap each run of row-group/row/cell siblings under a non-table parent in one synthetic table (and row); wrap cells directly under a table in a row. Reuse `ANONYMOUS_ROLE` so Android paints no demo border.
**Why it crosses.** The fixed picture is the plain green square that web scores 1.0 on. cell-007 sims: correct origin, still 200px tall, 0.9558 (iOS passes that way); clipped at the wrong origin, 0.979.
**Risk.** Census, 11 tests. Native passes: inline-table-003 (0.9984/0.9827), table-001 android (0.9709), display-contents-tr-001, position-absolute-dynamic-static-position-table-cell, static-inside-table-cell, s-11-1-1b-006, nth-child-of-attr-largedom ios (0.9863). Also percentage-sizing-of-table-cell-children-003..006.
**Prior.** T10 in wave 52 (`native-near-misses.md`, BACKLOG 3798-3813), pushed to wave 53 for lack of a census, never staffed. The census is above.

## 10. `display: flow-root`
- display-flow-root-001 android 0.8156, ios 0.8156; display-flow-root-list-item-001 android 0.8615, ios 0.8615, web 0.8003.

**Defect.** Child margins leak out of the box (row 1 is 58px tall, ref 98); the third box does not sit beside the float. The list-item version has no flow-root effect at all.
**Cause.** (1) `hoistAllowed` in `I/StyleEngine/spacing/MarginCollapse.swift` and `hoistGates` in `C/spacing/BlockMarginCollapse.kt` (~277) do not list flow-root as a barrier.
(2) `FloatAvoidPlan.shape` (both) refuses auto-width boxes with borders. (3) `DisplayPropertyParser.kt` returns null for `flow-root list-item`, so it ships as an unmapped generic; the web `StyleBuilder.ts` `applyGeneric` drops it.
**Fix.** All three. For (2): used width = the gap left by the float.
**Why it crosses.** Sims: flow-root-001 with (1)+(2) 0.9899. With (1) alone 0.7753, worse than today: do not ship half. list-item with right boxes but no markers 0.9957.
Web list-item needs only (3), so it can ship alone (+1). Natives: likely 2 of 4, since (2) is new layout.
**Risk.** (1): the census finds only flow-root-001 with margins on a flow-root's direct children. (2): contain-inline-size-bfc-floats-001/002, display-flow-root-002, position-absolute-in-inline-margin-top (all pass). (3): a wire change; every runtime must accept the value.
**Prior.** FloatAvoidPlan came from wave 53 and refuses this shape by design.

## 11. Native tables ignore vertical writing-mode
- collapsed-border-vertical-rtl-overflow and -sideways-rl-rtl-overflow: android 0.8549, ios 0.8732 each; -vertical-lr-rtl-overflow android 0.8578, ios 0.8675.
- baseline-vertical android 0.5727, ios 0.6209.

**Defect.** Rows are laid out horizontally; the ref runs them vertically (orange 130x220, thin blue row beside it). Red shows in baseline-vertical.
**Cause.** `RenderTableContent` / `tableTrackPlan` have no vertical axis, and the first six cells also need real half-border geometry (item 8, but unequal borders).
**Fix.** Swap row and column axes under a vertical mode, then the full collapsed algorithm. Large; likely 1 at most. Same gap as cause 5 of `mine-writing-modes.md`; plan together.
**Risk.** td-different-subpixel-padding...vertical-rl, ch-units-vrl-003/004 (thin). **Prior.** baseline-vertical did not move in wave 52 (BACKLOG 1755).

## 12. Natives have no fieldset/legend box
- display-contents-dynamic-fieldset-legend-001 android 0.5239, ios 0.7224; display-contents-fieldset-002 android 0.4785, ios 0.6092; display-contents-fieldset-nested-legend android 0.9453, ios 0.9451.

**Defect.** The ref draws a border with the legend cut into its top edge; natives draw plain lines of text.
**Cause.** Neither runtime has fieldset code. Web got the real tags in wave 35 (`apps/web-harness/src/sdui/ComponentRenderer.tsx` 751-799).
**Fix.** A fieldset container drawing its border with a gap for the legend. Large; the first two pictures have several more defects. Likely 1 (one nested-legend cell).
**Risk.** Passing: display-contents-fieldset (0.9693/0.9680), anchor-fieldset-001, position-absolute-fieldset. Outside this share the same gap fails css-contain/contain-inline-size-fieldset and -legend.
**Prior.** None on natives.

## 13. Android does not give table height to anonymous rows
- anonymous-table-cell-margin-collapsing android 0.9953 (red veto).

**Defect.** Red square with a hairline border; ref green. iOS passes at 0.9541 with a picture twice too tall.
**Cause.** In `RenderTableContent` the green rows collapse to zero height, so the table's red shows. Exact step not traced.
**Fix.** Spread spare table height over rows and paint row backgrounds. Expect 0 until traced. **Risk.** iOS pass is thin. **Prior.** BACKLOG 3811 (T2-children), 0 flips predicted, not taken.

## Walls and cells not worth staffing
- display-contents-sharing-001 android 0.6816, ios 0.6815, web 0.6815: the reference shows the pipeline's own injected `<style>` text as visible content. Recorded at BACKLOG 3964 and 3996. Only an exclusion or a new reference helps.
- align-self-016 android 0.9202, ios 0.9209, web 0.9226: ref 200x200, web 200x100 although the browser does the layout. Probably Chromium itself fails this test; not proven. Not in BACKLOG.
- border-conflict-resolution android 0.8390, ios 0.8539: needs colspan plus the full border-conflict rules on natives.
