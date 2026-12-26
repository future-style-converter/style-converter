TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L6-vertical-lines

# Wave 57, lane L6 — vertical lines

Branch `wave57/L6-vertical-lines`, four commits, native runtimes only (no converter, no extraction, no web).
No device or simulator was used. The SwiftUI pictures were drawn on Mac Catalyst from the real per-test IR and compared with
the pixel positions of the reference pictures. On Compose only rules and call sites can be tested here; the Android pictures
are reasoned, not seen.

Order: U1 and U2 stand alone. U4 needs U3 (`VerticalFlowSides`). U3 stands alone. Every commit was built and its tests run
on its own, on both natives.

## U1-inline-border — built
- Wrong: on Android a bare line of text in a vertical box stretched the box to the page width (316 px, not 27). On both
  natives `<span style="border-left: 20px">` made its line 20 px too wide (47 px, not 27).
- Changed: `VerticalInlineBox.hugsLine` / `.overhang` (Compose `core/renderer/VerticalInlineBox.kt`, called from
  `blockFlowWidth` and `sizedModifier` in ComponentRenderer), `VerticalInlineBox.overhang` + `VerticalInlineOverhang`
  (SwiftUI `Renderer/VerticalInlineBox.swift`). `InlineTagShrinkToFit.isInlineLevel` became readable for both.
- Proof: SwiftUI raster of the whole test page: frames 27 x 84 px as in the reference; 47 with the fix off. Compose: 3 tests;
  the call-site test fails with the old renderer.
- Predicted: inline-box-border-vlr-001 android passes (.85); ios passes today with a frame 20 px too wide and is right now.
- Reach on Android: 10 documents. disclosure-styles is inside the vertical flow and was not filled before. The two
  select-appearance-none tests (.960, near the line) have unpainted options at the left edge: no pixel should move.

## U2-control-and-label — built
- Wrong: check box / radio and label stood side by side (Android) or the control had a block line of its own (iOS), so the bar
  began at the wrong place and the second paragraph was too low; the kana bar was 101 (iOS) / 120 (Android) px, not 80.
- Changed: `VerticalInlineLine` twins (`core/renderer/VerticalInlineLine.kt`, `Renderer/VerticalInlineLine.swift`), tried before
  the vertical block flow. `UprightLineMetrics.ofMixed` (both): kana in a `mixed` run advance by 1em, the line is `line-height`
  wide; runs with white space are left alone (available-size-011 unchanged). WPT capture only on both natives (Compose did it
  in every render until the follow-up; captures are the same).
- Limit: a sideways label reaches 0.2 of its thickness to the left of its baseline. That is the strut of the inline rows, 4 of
  20 px, so it holds for the default face at `line-height: normal` only. The follow-up takes the number from
  `UAWidgetIntrinsics` instead of a constant of its own; the value is the same.
- Proof: SwiftUI raster of all four box shapes: the red bars stand exactly where Chrome has them (x 1/2/0/1, y -6/-9, 80 px); off:
  y 23 instead of 34. Compose: 5 tests with the same numbers; the call-site test fails with the old renderer.
- Predicted: all 8 cells. iOS .7, Android .6 (the picture was not seen).

## U3-vertical-flex — built
- Wrong: `row` and `column` are the inline and block axis; in a vertical mode both natives had them swapped.
- Changed: `VerticalFlexAxes.turned` (both, `layout/flexbox/`) rewrites the used list once: direction, wrap, alignment, row/column
  gap and rule names, rule overlap. `VerticalFlowSides` (both) holds the start sides. Callers: `flowProperties` in both renderers.
- Proof: SwiftUI raster of flex-gap-decorations-006: blue rule, red rules and items on the reference's rectangles; with the fix off
  they lie on their side. The two baseline tests give the full 100 x 100 green square (100 x 50 with the fix off).
- Predicted: flex-gap-decorations-006 ios (.85) and android (.7).
- Must-not-move cell css-writing-modes/forms/input-range-zero-inline-size (.9989 android, .9993 ios) IS reached: its four
  vertical flex containers are turned. No pixel should move, because each is a baked 16 x 0 box with one 16 x 0 child. That is
  arithmetic, not a picture: look at both native pictures in the device check.
- Right now for the right reason: flex-align-baseline-column-vert-{lr,rl}-rtl-wrap-reverse on iOS (half the square was missing).
- NOT on Android: the flex Row there gives a positioned child room in the line and knows no bottom edge for it, so turning these
  two would lose a box. A container with a positioned child is refused and recorded; the two Android passes stay false.
- Refused and recorded: `align-self` with a side, baseline rows, mixed sized/unsized items on the far side. In-flow
  `*-reverse` order and `wrap-reverse` line order are still not drawn by either native (older gap).

## U4-vertical-tables — built
- Wrong: rows and cells of a vertical table lay on their side. iOS gave `<tr>` its border and padding. On Android the first cell
  took the whole row (the block fill of a vertical `td` in a bounded row) and drew the demo grid lines.
- Changed: `VerticalTableFlow` (Compose `table/VerticalTableFlow.kt`, a layout of its own; SwiftUI `StyleEngine/table/`, which gives
  `TableSeparatedLayout` exchanged axes and `fromRight`/`fromBottom`). Horizontal tables are untouched.
- Proof: SwiftUI raster of baseline-vertical's table in both modes: 90 x 248 frame, cells 116 px apart, as in the reference; the
  collapsed row of the subpixel-padding test is 28 x 124 as in the reference (119 x 28 with the fix off). Compose: 3 tests;
  the call-site test fails with the old renderer.
- Predicted: baseline-vertical ios (.8), android (.65).
- Must-not-move cell td-different-subpixel-padding-in-same-row-vertical-rl: both native pictures DO change, from a frame lying on
  its side to the right one. They pass today with a wrong picture (.964 / .961) and should score higher. Look at both.
- In reach, still failing: the three collapsed rtl tables (columns are not made equally wide across rows), direction-upright-002.

## U5-only-breaks, U6-soft-hyphens — dropped
One document, hyphens-vertical-001, passing on both natives and within .01 of the line on Android (.9588); on the must-not-move
list. The picture is right only with both units AND lane L5's right-hand alignment, no cell is gained, and the Android half
cannot be checked without a device. Half of it could cost the Android cell.

## Tests
- SwiftUI (Catalyst): 11 new tests; 439 in the neighbouring classes (vertical, table, flex, gap, atoms, widgets) at the tip, and 555
  in a wider set before the split, all green. With the four fixes switched off: 21 assertion failures, in all four new classes.
- Compose: 15 new tests; about 2150 in renderer, table, layout, columns, typography, widgets, spacing: green. With the old
  ComponentRenderer: 4 call-site tests fail.
- No older test was changed.

## Next wave
- Compose flex Row: overlay positioned children instead of giving them room, then lift the refusal in `VerticalFlexAxes`.
- Both natives: equal column sizes across table rows (the three collapsed vertical tables need it).
- hyphens-vertical-001 as one piece, with a device check.

STATUS: COMPLETE
