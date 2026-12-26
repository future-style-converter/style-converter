TREE: $LAB/trees/L30-ratio-contents

# Lane L30-ratio-contents

All target cells pass today with a wrong picture. This lane corrects pictures; it does not turn a failing cell green.
Numbers are pixels unlike Chrome's picture (difference over 64 in a channel), before -> after. About 400 (iOS) or 505
(Android) is the rest on a page with one line of text: glyph edges and a missing bold, not this lane.

## U1-ratio-box (A11.1, A11.2) - built
Wrong: `aspect-ratio` was put on the padded box also when `box-sizing` or `auto` says content box, and content larger
than the ratio size did not make the box grow (css-sizing-4 §4).
Change: `sizing/RatioUsedSize` on both runtimes, one call in each ComponentRenderer.
Pictures: iOS 8 documents 5399 -> 399; Android 10 documents 5505 or 10505 -> 505.

## U2-contents-rules (A5.4, A5.8, A5.10) - built
Rules on the composed tree (`ComposedTreeRules`): a `display: contents` element loses position and insets; an inline
flex or grid item with children is a block; loose cells of a table share one row.
Pictures: oof-001/-002 iOS 1379 -> 333, Android 1355 -> 364; flex-001 iOS 673 -> 630 ("0" now under the first S);
tr-001 iOS 501 -> 375 ("PASS" on one line).
Android tr-001 and percentage-sizing-of-table-cell-children-006 were WRONG in the first Android run ("SS" lost, a 150 px
high square). Changed since: the cells of the shared row hug their text (`TableCellHug.chrome`), and a cell with a
percentage height refuses the rule.
Final Android run: tr-001 470 -> 365 ("PASS" on one line, opened), percentage-sizing-006 unchanged and right (opened).
NOT right: Android flex-001 (837 -> 859, "ASS" with the "0" below) still lacks the leading "P": the own text of a flex box is not an item there. Lane L25 has that fix
(FlexOwnTextItems.kt), which also turns inline items into blocks; both rewrites give the same tree.

## U3-abspos-static-centre (A10.8, A10.9) - built
Wrong: an absolute child of an unpositioned flex box took insets and paint order from that flex box.
Change: `layout/position/AbsposStaticRehome` on both runtimes computes its static position and makes it a child of the
positioned ancestor. If that ancestor is itself a flex box, its solved items are placed as absolute boxes too.
Pictures: center-003/-004 iOS 2899 -> 399, Android 3005 -> 505.
center-001/-002: iOS 6399 and 7199 -> 399, Android 4305 -> 505, green square without red on both (opened).

## U4-column-reverse-wrap (A6.4) - built
A wrapping column-reverse box filled its columns from the top. FlowLayout / FlexWrapColumn mirror each column and the gap
rules read the items in placement order. iOS now sorts the lines across the box, as Compose did.
Pictures: flex-gap-decorations-016 Android 882 -> 156; iOS all six words in place and both rules drawn.

## U5-all-inherit (A3.6) - built
The extractor writes the inherited `display` for `all: inherit` (`tools/titan/all-inherit-display.mjs`).
Web probe of the only two bucket A documents with `all: inherit`: both PASS, all-prop-002 picture identical. Its wire gains
`Display: INLINE` twice; all-prop-inherit-color's wire is unchanged. Test seen failing with the fix off: 2 of 3 fail.
The runtimes stacked the two inline boxes, so the wire alone changed nothing on iOS. ComposedTreeRules T4: the inline-blocks
of an inline box that declares nothing else take its place in the line. No recorded wave57 document has that shape.
Pictures: all-prop-002 iOS 5399 -> 399, Android 5505 -> 505 (opened); all-prop-inherit-color unchanged.

## U6-grid-abspos-measured (58.26, iOS) - built
An absolute grid child without a px size could not be centred or ended. It is measured first now (`AbsposGridMeasured`).
Pictures: align-self-img-001 1776 -> 0, -002 1864 -> 0, justify-self-img-001 2284 -> 0 (with U7).

## U7-br-after-float (58.26) - built
A clearing `<br>` after a SINGLE float has a 20 px line too; the rows below stood 9 px too high (`FloatRowPacking`).
Pictures: 12 documents to 0 on both runtimes. The three -img- documents were right on Android before and did not move.

## U8-float-only-roots (58.26) - built
Two root boxes that hold only floats stand in one row (`RootFloatForest`, shape D). 12 documents on both runtimes, for
example last-baseline-001 168 -> 48.
Left: the small item stands 2 px (images 12 px) lower than Chrome's. css-align-3 §4.2 asks for SAFE end, Chrome does not
do it; the runtimes follow the text.

## U9-border-under-content (58.26, iOS) - built
iOS drew every border over the content; CSS 2.1 Appendix E paints it below. `BorderPaintPhase` names the three cases that
keep the old order: a box that clips, a radius clip, a collapsed cell that holds only blocks.
The full iOS replay (1435 documents) of the final code changed 63 pictures, 13 of them by this unit: align-self-016 30399 -> 20399,
collapsed-border-paint-phase-001 5399 -> 399, descendant-static-position-001 1386 -> 986 and -002 946 -> 226, seven more
slightly better, one worse by count: display-contents-fieldset-002 7900 -> 8956. That page draws a border round some
legends that Chrome does not draw; before, half of that wrong border was hidden under the fieldset's own.
Not gated to the capture mode: visual fixtures whose content overlaps its border can move on iOS.

## Native tests: what was run
The queue accepted unit test jobs again after 04:17 (rule 20 refuses them only while it is long), so they were run here.
- Compose: the whole :runtime unit test task, 4049 tests, 0 failures, on the final code.
- Compose with the fixes switched off: 11 of 40 tests fail, at least one in each of the six classes RatioUsedSizeTest,
  ComposedTreeRulesTest, AbsposStaticRehomeTest, GapDecorationReversedColumnTest, FloatRowPackingTest, RootFloatForestTest.
  T4 alone switched off: its test fails. The cell hug (TableCellHug.chrome) was not switched off by itself.
- Swift: 12 classes, 79 tests, 0 failures, on the final code. NOT run: the other Swift classes, among them GapDecoration*,
  FlowLayoutColumnWrap, FlowLayoutDistribution, FlexWrap*, CollapsedTableGeometry, SlotComposer and AllReset tests.

## Unrun tests
The Swift tests pass but were NOT seen failing. The change that must make each fail:
- RatioUsedSizeTests: `RatioUsedSize.inject` returns its input.
- ComposedTreeRulesTests: `applied` returns its input; for T4 `opened` returns `[box]`.
- AbsposStaticRehomeTests: `applied` returns its input.
- FlowLayoutColumnReverseTests: no mirroring in FlexWrapPlan / FlowLayout; or the sort in GapDecorationLines removed.
- AbsposGridMeasuredTests: the measured size is ignored.
- FloatRowPackingTests: `loneOnLine` is always false.
- RootFloatForestTests: `isFloatsOnly` returns false.
- BorderUnderContentTests: the strokes are always an overlay; `isCollapsedBlockCell` returns false.

## For the next wave
- iOS and Android: `display-contents-fieldset-002` should not draw a border on a legend that is not the rendered legend.
- iOS: descendant-static-position rows 2 and 3 stand 3 px off (a border on the child's own start side).
- iOS: a double border on a rounded box is drawn square (attachment-local-clipping-color-4 ... -6).
- The align-self-016 box is still too short on iOS (20399 pixels left).
- The Android pictures cover the target and at-risk documents, not the whole corpus; iOS was replayed whole.
- Merge: L25 (FlexOwnTextItems) next to T2, L28 (borders-clips) in the same border files, both ComponentRenderers, StyleBuilder.
- Noise pictures of the Mac replay are not in carriers.json (0 clear pixels, or backdrop-filter and hyphens pages).

STATUS: COMPLETE
