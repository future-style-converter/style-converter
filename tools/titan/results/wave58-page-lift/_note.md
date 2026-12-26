TREE: $LAB/trees/L1-page-lift

# Wave 58, lane L1: boxes that are lifted to the page

Branch `wave58/L1-page-lift`, seven commits on `campaign/wave58` (fcdb0e87), one per unit.

New in both native runtimes: `layout/position/PagePlacement`, the list of
rewrites the composed page runs on the document's roots BEFORE a box is lifted
(`CanvasRootHoist` / `FixedHoist`). One line in each harness calls it
(`ScreenshotCaptureScreen.kt` ComposedCaptureView, `CaptureCanvas.swift`
splitRoots). U2 to U7 each add one step with its own small file, twin files on
both platforms. A plain (non-composed) capture does not run them, so no fixture
baseline can move.

## How it was measured

- iOS: `mac.sh <tree> … ALL`: all 1435 documents drawn with the final code. 16
  pictures differ from the base: the ten targets below, and six with 1 to 19
  pixels changed and none of them clearly (flex-gap-decorations-023,
  clip-path-borderBox-1e, clip-path-contentBox-1e,
  containing-block-change-button, overlay-button-appearance,
  nth-child-of-attr-largedom), which no unit touches: noise of the drawing.
- Android: `droid.sh`, one run of ten tests at 02:23 with U1 to U5 and U7. A second
  run (U6, the new wire of U3, the ten `position: static` documents, the
  neighbours) never drew: 55 minutes in the queues, then the lab emulator's
  package service was down twice ("Can't find service: package"), then the
  deadline. The app itself was built from the final code at 03:14, so all
  Kotlin sources compile. To run it: `droid.sh <tree> <out>
  W58/L1/s2.txt W58/L1/ir` (the ir folder holds the probe's document of 005).
- Web: `webprobe.sh` for s-11-1-1b-004, -005, -006.
- Tooling: `node --test` over all extractor, body and root suites: 566 of 566.
- Census: scripts over all documents of wave57-final for the shapes each unit
  asks for (carriers.json).

Pixels unlike the reference, before -> after:

| test | iOS | Android |
|---|---|---|
| css-position/position-relative-008 | 20382 -> 382 | 553 (was right) |
| css-position/position-relative-002 | 20673 -> 673 | 836 (was right) |
| css-display/display-contents-oof-001, -002 | 1585 -> 536 | 1711 -> 753 |
| CSS2/css21-errata/s-11-1-1b-005 | 3501 -> 402 | 3401 -> 2505 with the OLD wire (text right in height); NOT DRAWN with the new wire |
| filter-effects/backdrop-filter-fixed-clip | 12964 -> 864 | 13401 -> 1301 |
| filter-effects/backdrop-filter-edge-pixels-2 | 3957 -> 0 | 3963 -> 0 |
| css-color/clip-opacity-out-of-flow | 10000 -> 0 | 10000 -> 0 |
| css-position/position-fixed-scroll-nested-fixed | 10000 -> 0 | NOT DRAWN |
| CSS2/abspos/static-inside-inline-002 | 17569 -> 673 | 17657 -> 836 |

What is left in the rows that are not 0 is the edge of letters. I looked at all
these pictures beside the reference.

## U1 inset-basis (iOS)

- Wrong: the green square of position-relative-008 and -002 stood 100 px too low
  and a red one showed. -008: `top: 100%` of a table row whose table body has an
  auto height is 0; the runtime could not tell "auto" from "not known" and used
  the bare number as pixels. -002: `top: -100%` inside a `<span>` counts from the
  block around the span; the span published no height.
- Changed: `RelativeInsetBasis.swift` (new environment value: the block container
  of an in-flow child, handed through by an inline box), published in
  `ComponentRenderer.swift` at the in-flow child site, read by
  `PositionApplier.PercentInsetPositioned` for relative boxes only;
  `PercentInsetResolve.resolve(heightIsAuto:)`.
- Reach: 7 documents have a percentage inset on a relative box; the other five
  are pixel for pixel the same. Android draws all seven right, so it has no twin.

## U2 contents-position (both natives)

- Wrong: `position` on a `display: contents` box makes no box at all, but both
  natives lifted it: a red PASS in the page corner (both cells pass today on the
  score alone).
- Changed: `ContentsPosition.rewrite` drops position, insets and z-index there.
- Reach: ten more documents declare `position: static` on such a box; dropping
  that changes nothing (iOS: none of the ten changed; Android: not drawn).

## U3 lifted-box-start (58.4; all three)

- Wrong: the sentence of s-11-1-1b-005 stood 16 px too high and 8 px too far
  left, and the black square was missing, on the web too (web passes on the score).
- Changed: (a) `LiftedBoxStart.rewrite`: a NESTED box that will be lifted gets the
  browser margin of its tag, and, with neither `left` nor `right`, a `left` where
  its parent's content starts, when every box on the way is a plain block or the one
  cell of a table body. (b) Extractor, `root-table-body.mjs` +
  `extract-fixture.mjs buildComponents`: a table `<html>` with a table-cell
  `<body>` is written as two boxes, the shape s-11-1-1b-006 already has.
- Wire: only this document changes (the only one in the corpus with that pair).
  Web probe: 005 1.0000 (was 0.9658, a wrong picture), 004 and 006 as before.
- Reach of (a): this is the only nested lifted box with a tag margin; the one other
  nested box with an open x axis (flexbox_absolute-atomic) is in a flex box and refused.

## U4 paint-after-lift (backdrop-filter-fixed-clip; both natives)

- Wrong: boxes of one z-level paint in document order; the lifted one came out on
  top of everything after it.
- Changed: `PaintAfterLift.rewrite`. A later sibling next to a lifted fixed box
  gets a third layer: the outer boxes once more, without paint, so that their
  position and clip still apply. A later root without insets, on a page with
  nothing in the flow above it, gets `top: 0; left: 0` and so joins the page layer
  in document order.
- Reach: the four other documents where a lifted box has a later positioned one
  (css-multicol/abspos-containing-block-outside-spanner and three
  css-view-transitions) do not have these shapes and are right already.

## U5 clip-escape (both natives)

- Wrong: the blue and green areas of clip-opacity-out-of-flow were cut at 200 px.
- Changed: `ClipEscape.rewrite` moves the clip down onto a copy of the painted flow
  content, so the positioned boxes stand beside it, still in the same opacity
  group. Only where every box from the clip to the positioned ones sits at the
  clip's corner (px size, first and only child, no edges).

## U6 fixed-in-scroller (both natives)

- Wrong: a fixed box without insets, first in a fixed scroller, was cut by it
  (css-position/position-fixed-scroll-nested-fixed). Found with the census for U5.
- Changed: `FixedFirstInScroller.rewrite` makes it the root after the scroller.
- The test does not count for the score (it is marked as needing a script).

## U7 static-after-inline-start (both natives)

- Wrong: static-inside-inline-002, the green square 100 px too high.
- Changed: `StaticAfterInlineStart.rewrite`: an inline box that starts with a
  margin, a border or a padding has a line before the block-level box in it, so the
  box stands one line lower and outside the block's clip.
- The WEB picture stays wrong: Chrome itself draws this test wrong (checked in
  headless Chrome: the box is at y -32, the reference has 68). A web runtime that
  hands the CSS to the browser cannot do better without faking it.

## Cells

- Should now pass: CSS2/css21-errata/s-11-1-1b-005 ios, android;
  filter-effects/backdrop-filter-fixed-clip ios, android.
- Pass today with a wrong picture and are right now: position-relative-002 ios,
  position-relative-008 ios, display-contents-oof-001 and -002 ios and android,
  s-11-1-1b-005 web, backdrop-filter-edge-pixels-2 ios and android,
  clip-opacity-out-of-flow ios and android, static-inside-inline-002 ios and android.
- Right now, but not scored: position-fixed-scroll-nested-fixed ios (android
  expected, not drawn).
- s-11-1-1b-005 android rests on the twin code and on iOS, not on an Android picture.

## Unrun tests

Native unit tests were not run, and the test files not compiled (rule 20). The switch that must make
each class fail is one line in `PagePlacement.kt` / `PagePlacement.swift`:

| classes (Compose `…Test`, SwiftUI `…Tests`) | delete or bypass |
|---|---|
| ContentsPosition | `ContentsPosition.rewrite(roots)` -> `roots`. Its last test reads the harness: remove the `PagePlacement.rewrite` call there |
| LiftedBoxStart | the line `out = LiftedBoxStart.rewrite(out)` |
| PaintAfterLift | the line `out = PaintAfterLift.rewrite(out)` |
| ClipEscape | the line `out = ClipEscape.rewrite(out)` |
| FixedFirstInScroller | the line `out = FixedFirstInScroller.rewrite(out)` |
| StaticAfterInlineStart | `return StaticAfterInlineStart.rewrite(out)` -> `return out` |
| RelativeInsetBasis (SwiftUI only) | the `.environment(\.relativeInsetBasis, …)` modifier in ComponentRenderer.swift |

Existing classes to run with them: CanvasRootHoistTest, TableBodyForestTest,
PercentInset*Test, harness ComposedCanvas*; FixedHoistTests, AbsposPageHoistTests,
TableBodyForestTests, PercentInsetResolveTests, NestedHoistChainTests.
Run by me: `root-table-body.test.mjs`, 2 of 2; the first fails when `tableRoot` is
set to null in `extract-fixture.mjs`. No old test was changed.

## Risks

- The rewrites give copies new ids (`#later`, `#clipped`, `#clip`); nothing looks
  these up, but a tool that maps ids to elements would see them.
- U3 (b) changes what the extractor writes for one document. A stored
  extraction of s-11-1-1b-005 must be made again for the native cells to pass.

## For the next wave

- css-transforms/css-transform-3d-transform-style: both natives draw the green
  square half a square to the right (nested 3D rotation is flattened); the cells
  pass at 0.957. Not touched.
- css-anchor-position/anchor-center-scroll-001 and anchor-scope-scroll need the
  scroll offset, which the wire does not carry.
- Backlog items to close: 58.4, the fixed-clip bullet of 58.35, and in 58.37
  "Boxes that should escape a clip", "Static position of an absolute box inside an
  inline" (natives; web is a browser bug), "iOS, a relative box is 100 px too low".

STATUS: PARTIAL — draw on Android: s-11-1-1b-005 with its new wire, position-fixed-scroll-nested-fixed, and the ten display: contents documents with position: static
