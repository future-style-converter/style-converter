TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/R4-columns

# Wave 56 repair R4: fragmented-during-transition-skips on Android and iOS

One commit on `wave56/R4-columns`: 8456b981 wave56/R4 U1-overfull-balance: slice a balanced run that cannot fit in its columns. Repaired on both platforms; L1 U8-final-dom stays.
No device was used. The iOS picture is a Catalyst raster; Android is a unit test of the real measure pass.

## What was wrong
The page is `columns: 2; height: 500px` around a 950px light green box and a 200px dark green box.
`column-fill` is not set, so it is `balance`. Both runtimes slice a run of children only under `column-fill: auto`
(`MulticolRunFragmentMeasure`, `MulticolSlicePlan.run`) and place whole boxes under `balance`. So the light box ran out
below column one and the dark box stood at the top of column two. L1 U8 only made this visible: before it, the document
had no columns at all.

Two things were missing, and both are needed:
1. Content taller than all columns at the container's height leaves balance no choice: every column is full height, as
   under `auto`, and the rest goes to extra columns to the right (css-multicol-1 7.1 and 8.2).
2. The run model moves an empty box whole to the next column. Here that would push the dark box out of the picture; the
   reference cuts it (css-break-3 4.4, 5.4).

## What changed
- `columns/MulticolOverfullColumns.kt` and `.swift` (new twins): `columnCount` (null when the content fits) and
  `isPlainBlock` / `plainBlockHeightPx`, an allow-list: a px height, nothing inside, no border, padding or margin.
- Android: `MulticolRunFragmentMeasure` engages for that case; `ChildSpec.plainBlock`; one argument in `MultiColumnApplier`.
- iOS: `MulticolSlicePlan.overfull`, called from `MulticolCaptureBox.slicePlan`.
- `continue: discard`, floats, spanners, abspos children, text, vertical writing and one-column boxes are refused.
  More than 64 columns is refused too.

## Proof
- iOS raster of the page (per-test IR of wave56-probe): the sampled points match the reference and the counts are its own,
  5000 dark green and 95000 light green pixels. Fix off: 20000 and 50000, which is the block the device showed.
- Android: the real measure pass on the same document gives the bands [0,500), [500,1000), [1000,1150) and places the dark
  box at 950. Fix off: that test fails.
- Compose runtime suite 3791 tests, 0 failures, 4 skipped. SwiftUI suite 2449 tests, 0 failures, 3 skipped.
- No existing test was edited.

## Reach
The per-test IR of wave56-probe has 1435 documents; 131 declare columns, with 175 multicol containers, 84 of them not
`column-fill: auto`. A container can only enter the new path when it has two or more children and all are plain blocks.
Two do:
- fragmented-during-transition-skips: the target.
- fragmented-at-start-ignored (passes, 0.9684 everywhere): same boxes, but the container is `display: none`, so it is
  never laid out.

The near ones, and why they are safe:
- clip-path-columns-shape-001: second box has 5px borders, and 100 + 100 fits 2 x 100 exactly.
- css-multicol baseline-002: `break-inside: avoid` child, and the content fits.
- block-min-height-*, block-max-height-*: text in the container.
- floats-clear-multicol-balancing-*: children have no height, or margins.
- anchor-position-multicol-013 to 016: vertical writing. -colspan-003: a spanner.
- All `column-fill: auto` documents (borders-*, avoid-border-break, background-image-005/006, block-in-inline-*): the path
  is unchanged, including the rule that moves an empty box whole. A test pins that.

The new path runs only in the composed WPT capture, like all slicing here. Converter, wire and web are untouched.

## Prediction
Both cells should show the reference picture and pass, near 1.0. Sure for iOS. Fairly sure for Android: the drawing half
is the one that already passes the borders-* tests on the device, but this document was not drawn.

## Should L1 U8 stay?
Yes, with this repair. It reaches three tests: this one (web 0.9196 to 1), element-stops-grouping-after-animation (web
0.9639 to 0.987, natives unchanged) and html-becomes-fixed (unchanged). If the device run does not confirm this repair,
the rule applies again: on the natives alone the U8 picture was not better than before.

## For the next wave
Under `column-fill: auto` an empty box without a border is still moved whole; Chrome cuts it. Changing that would touch
background-image-006 on Android (passes at 0.9966), so it was left alone.

STATUS: COMPLETE
