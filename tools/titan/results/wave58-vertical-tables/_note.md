TREE: $LAB/trees/L6-vertical-tables

Branch wave58/L6-vertical-tables, six commits on campaign/wave58. Paths below are under
runtimes/compose/src/main/java/com/styleconverter/runtime/ and
runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/. No web change, no wire change.

"Unlike the reference" = pixels that differ from Chrome's reference picture, before -> after.
Android pictures: droid.sh. iOS pictures: mac.sh.

## U1 last-baseline-overflow (58.10) — built
- Wrong: a mark larger than its grid area, aligned to the last baseline, was pushed back to the start and cut to 4 px.
- Changed: `layout/grid/AbsposGridArea` (both): LAST_BASELINE is not a "safe" alignment, so the mark may pass the start edge.
- Pins changed because they wrote the defect down: AbsposGridAreaTest(s) "LAST_BASELINE 3 0" -> "3 -4" and "-4 3" -> "0 3";
  GridAbsposPartitionTest K3a.
- Pictures: the ten *last-baseline-* tests, both natives. The marks now stand on the reference's place relative to their grid. The small grid
  itself still stands below the big one (58.16, lane L8), so the pixel counts are equal or +16 until that lands. No cell flips.

## U3 vertical-grid-column (58.37, orange frame) — built
- Wrong: in a vertical writing mode the lone column runs down the page and takes the declared height; the runtimes gave it the image's height.
- Changed: `layout/grid/GridSoleItem.upright` (both). The item gets the full height as a border-box minimum, because both natives read a
  minimum height as a border-box size (a known remark, lane L4).
- css-writing-modes/img-intrinsic-size-contribution-001 and -002: 496 -> 0 on both natives.

## U4 devolved-select (58.37, five options) — built
- Wrong: `appearance: none` drew all five options in one line without a frame.
- Changed: new `widgets/DevolvedSelect` (both), one call in each ComponentRenderer. One option in a 1 px frame, as long as the longest option.
- css-writing-modes/forms/select-appearance-none-vertical-lr/-rl: Android 2476 -> 1125, iOS 2242 -> 740; the frame is exact (17 x 53), the
  text is 1 px off because the control font is not Arial here.

## U5 vertical-table-tracks (58.21) — built
- Wrong: every row was laid out alone, so cells of one column had different sizes; collapsed borders were drawn per cell.
- Changed: new `table/VerticalTableGrid` (shared tracks), `table/VerticalTableLines` (one winning border per grid line, half on each side),
  `table/VerticalTableLayout`; small call sites in `VerticalTableFlow.kt` and both ComponentRenderers; `CollapsedBorderConflict.edge` and the
  span painter's `paint`/`transparent` are no longer private.
- Refused and logged: spanning cells, floated or positioned cells, stray children. They keep the old layout. None in the corpus.
- collapsed-border-vertical-rtl-overflow: Android 10680 -> 0, iOS 33728 -> 0. -vertical-lr-rtl: 11484 -> 0, 33776 -> 0.
  -sideways-rl-rtl: 10680 -> 0, 33728 -> 0. baseline-vertical 0 -> 0, td-different-subpixel-...-vertical-rl unchanged (704 / 445).
- css-writing-modes/direction-upright-002 (iOS with U7 too: 39119): the fuchsia and purple column backgrounds are there now. The count goes up (38479 -> 40448,
  38111 -> 39668) because the boxes are stacked where the reference floats them, so right colours lie on other pixels. It stays a failure.

## U6 devolved-text-field (found beside U4) — built
- Wrong: a text field with `appearance: none` was not drawn at all.
- Changed: new `widgets/DevolvedTextField` (both): sunken 2 px frame, padding, white ground, control font, its value, 145 px where no size is
  declared. Numbers measured in headless Chrome.
- css-writing-modes/forms/number-input-vertical-overflow: Android 1361 -> 735, what is left is the text above and two corner pixels; iOS the same picture.
  css-cascade/scope-ua-shadow-host 836 -> 836 on Android, unchanged on iOS.

## U7 flow-borders (found beside U5) — built
- Wrong: border-inline-* and border-block-* were read as in a horizontal left-to-right box.
- Changed: new `borders/sides/FlowBorderSides` (both), one call in each ComponentRenderer, WPT capture only.
- iOS picture looked at: every frame of direction-upright-002 has the reference's four colours on the reference's sides.
- The ANDROID PICTURE WAS NOT SEEN: the lab emulator's app folder answered "Permission denied" and the feed gave up. The pure function is tested with
  the six frames of the reference; look at the picture in the device run.
- Only css-writing-modes/direction-upright-002 changes; the three other carriers also have the physical borders on the wire, later in the list.

## Proof
- iOS over all 1435 documents (mac.sh ALL, state with U1 to U6 and the dropped image unit): 24 pictures clearly changed, all of them carriers;
  11 more differ below the clear threshold (gradients and antialiasing), which this lane does not touch.
- Kotlin: all lane tests pass; with every fix taken out 12 of 41 fail, at least one per unit (AbsposGridAreaTest 2, GridAbsposPartitionTest 1,
  GridSoleItemTest 1, DevolvedSelectTest 2, VerticalTableGridTest 3, DevolvedTextFieldTest 2, FlowBorderSidesTest 1).
- Swift (Mac Catalyst, final tree): 34 tests, 0 failures. With every fix taken out 10 of the 34 fail, at least one per unit (AbsposGridAreaTests,
  GridSoleItemTests, DevolvedSelectTests, VerticalTableGridTests, DevolvedTextFieldTests, FlowBorderSidesTests).

## Dropped
- iOS alignment of absolute images in a grid (58.26, not this lane's item). It was built and made align-self-img-001/-002 and
  justify-self-img-001 exact (1776, 1864, 2284 -> 0), but lane L30 has a more general layout for the same thing (AbsposGridMeasured). BOTH TOGETHER
  WOULD MOVE THE IMAGE TWICE. The patch is beside this note (dropped-abspos-image-align.patch), for the case that L30's unit does not land.
- VerticalFlexAxes, positioned child (58.40): two tests in the corpus (css-flexbox/alignment/flex-align-baseline-column-vert-lr- and
  -rl-rtl-wrap-reverse), both right already on all three platforms. Nothing to win, so no change.
- Visibility from the live page for input[type=range] (css-writing-modes/forms/input-range-zero-inline-size shows two blue sliders on web):
  lane L17's attribute selectors deliver it.

## For the join
- Lane L29 is writing the same as U4 and U6 (UADevolvedControl: select and text field under `appearance: none`). Its call comes earlier in
  the renderer. Keep one of the two; if L29's lands, U4 and U6 can go.
- U1 touches the tests lane L8 (floats) will move; look at them together.

## Risks
- U4 and U6 decline a control with its own font or size attribute, and log it.
- Fixtures under tools/visual/baseline: U1, U3 and U5 change only grids and tables in vertical modes or at the last baseline; U4 to U7 run in WPT capture
  mode only. No fixture is expected to move.

## Left for the next wave
- direction-upright-002: floats in a row, ruby, letter line. Horizontal rtl table column backgrounds are missing there too.
- Vertical tables with spanning cells.
STATUS: COMPLETE
