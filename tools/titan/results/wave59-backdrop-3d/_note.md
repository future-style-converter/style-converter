TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w59/trees/L4-backdrop-3d

# Lane L4 — backdrop-filter geometry, backdrop roots, shared 3D space

Items 59.6, 59.7, 59.26, two of 59.43, 59.29. Three units, both natives, no web change, no wire change.
"Pixels" below are pixels unlike the reference, as the picture tools print them. SSIM was computed with
diffWebVsRef of inject-wpt-block.mjs on the lane's own drawings (iOS: Mac replay, not the simulator).

## U1-backdrop-place — what a backdrop is read from (59.6, 59.7, first need of 59.26)

Wrong before:
- a turned or scaled box turned its backdrop with it (iOS), or filtered the wrong rectangle (Android);
- a box left of the page read the 16 px frame of the canvas, so a blur bled white into the page edge;
  the percent translate had been held at 0 under a backdrop-filter to hide that;
- Android stopped `width: 200%` at 100%;
- a backdrop looked through a parent with clip-path, opacity, filter, mask, blend mode or will-change
  (filter-effects-2 section 2.1: behind such a parent's own paint there is nothing).

Changed:
- effects/backdrop/BackdropMapping (.kt, .swift): the place of the box on the page as a plane projection. Page read under the
  upright bounds, filtered, drawn back through the inverse (BackdropWarp.kt; BackdropApplier.swift warped).
- effects/backdrop/BackdropRoot (.kt, .swift): a backdrop root keeps a transparent picture of its own content in the first pass.
- BackdropSampleGeometry.sample framePx/frame: nothing lies left of or above the page, the blur mirrors there.
  To the right and below the frame is still read. A first version cut at the right too; it made
  backdrop-filter-basic-blur worse on iOS (1032 -> 1064) and was taken back.
- transforms/TranslatePercent, TransformExtractor(s): the hold is gone.
- sizing/PercentWidthOverflow.kt: Android paints a width above 100% wide and reports the width of the parent.
- Harness: ScreenshotManager.swift, CaptureCanvas.swift, ScreenshotCaptureScreen.kt hand over the frame and draw the root pictures.

Proof:
- drawn: all 48 documents of the corpus with a backdrop-filter, both natives; every changed picture looked at.
- backdrop-filter-transform: Android 5690 -> 76, iOS 3594 -> 223. SSIM 0.9609 -> 0.9999, 0.9676 -> 1.
- backdrop-filter-image-size-filter-size-mismatch: Android 4104 -> 2304, iOS 3519 -> 1719 (what is left is the text). SSIM 0.9841 -> 0.9948, 0.984 -> 0.997.
- backdrop-filter-backdrop-root-clip-path-2: the blue ring is gone (with U2: right on both).
- 3d-transform-perspective 185 -> 28 and nested-3d-transform-perspective 202 -> 97 on Android (smooth edges now).
- changed by rounding only: border-radius-change, box-shadow (max 3 of 765), inline-positioning, plus-filter-2 (iOS), corner-shape-change (Android).
- backdrop-filter-basic-blur (out of bounds, no code for it): Android 16425 -> 16425, iOS 1032 -> 1032, not one pixel changed.
- tests: BackdropPlaceTest.kt (6), BackdropPlaceTests.swift (6, two of them drawn). Seen failing with the fixes taken out (Compose, in a copy).

## U2-empty-inline-box — an inline box of padding only stands over one line (second need of 59.26)

`display: inline; padding: 100px` with only an absolute child was laid out as a block and made its parent 400 px high;
CSS 2.1 section 9.4.2 and 10.8.1 give one line, 220 px. typography/inline/EmptyInlineBox (.kt, .swift), call sites in both ComponentRenderers.
Census over all sections: one carrier.
- backdrop-filter-backdrop-root-clip-path-2: Android 99340 -> 0, iOS 101440 -> 0. SSIM 0.6982 -> 1, 0.6698 -> 1. Looked at.
- Drawn alone as the FIRST document after a start, Android had one wrong row (200 px): the system face (19 px) answers until Inter (20 px) is loaded.
  LoneInlineBox has the same dependence, it is not new.
- tests: EmptyInlineBoxTest.kt, EmptyInlineBoxTests.swift. Seen failing with the fix taken out (Compose).

## U3-shared-3d-space — preserve-3d (59.29)

css-transforms-2 section 4.1.2. The matrix of the parent is multiplied into the child before anything is flattened, and a later
box leaves out the part an earlier opaque box covers, cut along the line where the two planes meet (transforms/Space3D .kt, .swift;
ParentPerspective .kt, .swift; ParentPerspectivePlace.swift; TransformsApplier.swift).
- 3dtransform-and-position-sticky-001 and -002: Android 4006 -> 132, iOS 3905 -> 29. SSIM 0.9891 -> 0.9999 on both.
- css-transform-3d-transform-style: Android 10929 -> 929, iOS 10642 -> 642 (text). SSIM 0.9744 -> 0.9978, 0.9754 -> 0.9988.
- the other 21 documents with preserve-3d or a perspective over a transformed child: drawn on both. iOS: 3d-transform-outgoing changed, 0 pixels unlike before and after.
  Android: none changed except the two backdrop ones above.
- pivot of a transform on a box with a margin (Android): already right since wave 58 (TransformMarginBox). Now held by the fixture
  fixtures/combinations/transform-margin-pivot.json (5 scenes, _expect boxes, in gate-fixtures.txt).
  Drawn on both natives: 40x40, 54x54, 80x40, 19x42, 40x40, the same on both and inside the stated tolerances. NOT drawn on web; no baseline yet.
- pinned tests changed: ParentPerspectiveTest.kt and ParentPerspectiveTests.swift. "A transformed preserve-3d box between ends the
  perspective" pinned the defect; an untransformed one now hands it on through the space.
- tests: Space3DTest.kt, Space3DTests.swift (two drawn). Seen failing with the cut taken out (Compose).
- limits, in the file headers: only an opaque box with square corners hides others; a box that is itself preserve-3d is not cut;
  below a parent seen exactly edge-on nothing is drawn; iOS keeps only the z translation of a matrix3d().

## Dropped

- backdrop-filter-plus-filter-2 on iOS (59.43): the Mac drawing is right before and after (0 pixels). In the simulator the element's own
  blur is sharp at the left and top page edge; the lane cannot draw there. U1 does change what is behind the box (an empty root instead of the
  white page), so look at the simulator picture in the gate.
- clip-path-borderBox-1e on iOS (59.43): no defect. The reference picture is the reference PAGE; Chrome's own drawing of the test has the
  same red fringe (web 343 px, iOS 382 px, the test allows 400).
- backdrop-filter-boundary (0.918 on both natives, unchanged): the page background is painted into the 16 px frame, outside this lane.

## For the merge

- L3: its new InlineBackdrop.kt uses BackdropSlot().originInWindow, which is gone. It needs no slot: replace it by a local
  `var at = Offset.Unspecified` written in onGloballyPositioned. Add `framePx = coordinator.framePx` to its BackdropPainter.paint call.
- L3 and L5 change LoneInlineBox; this lane only made its registered face internal (Kotlin).
- L9: BackdropImageOps.swift, one conflict beside `case .invert` (keep `opaque:`). Its BackdropRecolour.apply must take `opaque` too:
  the picture of a backdrop root is premultiplied and partly empty, and a colour matrix with an offset would colour the empty part.
- Visual baselines: none expected to move. No fixture of the gate set has a changed value on the per-component canvas.

## Next wave

- A backdrop-filter inside a backdrop-filter is still not a root (no corpus page). Rounded or see-through boxes in a 3D space do not hide others.
- Page overflow to the left (right-to-left or vertical-rl pages) would make the left frame readable; no corpus page with a backdrop.

## Checks of the whole lane

- Compose: 395 focused tests (backdrop, transforms, sizing, StyleApplier, inline boxes; 4 skipped, 0 failed), 66 source-scanning seam tests
  and all 180 harness app tests pass. SwiftUI: 128 tests of 20 classes pass on Catalyst. Node: 231 tests of the visual guards pass.
  The full suites were not run.
- Mac replay ALL: 1435 pictures, 17 changed. 6 clearly: the ones named above. 11 below sight; 7 of those (gradient-border-box, gradient-move-stops,
  four with form buttons, nth-child-of-attr-largedom) change in every lane's replay, so they are noise of the tool.
- Android: 76 documents drawn, among them all 70 carriers; not the whole corpus.
- Swift tests were not run with the fixes taken out; only the Compose twins were seen failing. The tests of the turned-box mapping were not tried that way on either.
- The first and second commit were not built on their own; the pictures and tests are of all three together.
- Not seen: anything in the iOS simulator; the new fixture on web and on the per-component canvas.

STATUS: COMPLETE
