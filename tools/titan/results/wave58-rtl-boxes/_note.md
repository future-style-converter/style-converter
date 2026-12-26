TREE: $LAB/trees/L44-rtl-boxes

# Lane L44-rtl-boxes: right-to-left boxes (from the check of L37)

Branch wave58/L44-rtl-boxes, cut from wave58/join at ef6b4a339, five commits.
No picture of the corpus changes: none of the 1435 documents has the shapes below. The proof is
four probe pages (converted by the real converter, headless Chrome 155 as the reference).

Pixels unlike Chrome (a channel off by more than 64):

| probe page | iOS before | iOS after | Android after |
|---|---:|---:|---:|
| 18 relative boxes (px, %, logical, both sides, own direction) | 13984 | 0 | 0 |
| 11 rounded boxes (borders, ovals, shadows, clip of a child) | 4291 | 373 | 1073 |
| 9 clip shapes | 21320 | 1 | 4000 |
| 7 extras (float, flex, absolute, sticky) | 8400 | 8400 | 6800 |

Android was not drawn before the change, so there is no "before" number for it.
What is left: iOS 373, not traced (no difference to be seen in the sheet); Android 1073 mainly the inset
shadow and 4000 the absolute box without insets (both under "Found on the way"); extras see "Not fixed".

## U1-relative-insets-android
- Wrong: under rtl `inset-inline-start` moved a relative box right, and of `left` + `right` left won.
- Changed: new layout/position/RelativeInsetPlacement.kt `resolve`, called once in ComponentRenderer.
  It leaves the one physical side that counts, before the style chain reads the insets, so
  percentages, shadows and backdrops follow. Left-to-right boxes get the same list back.
- Not the prescription of the check: its layout modifier takes the direction of the box for both
  questions. Logical insets go by the BOX's direction, left against right by the CONTAINER's.
  My first version, on the inherited `Direction`, got the second one wrong in the first drawing.
- Tests: RelativeInsetPlacementTest, 4 of 6 fail with `resolve` returning its input.

## U2-relative-insets-ios
- Changed: RelativeOffsetPlacement.swift `overConstrainedX` and `rtlX` as prescribed; the sentence about
  the Compose twin corrected. Added: PositionedRtlOrigin `.ownDirection`, for logical insets on a box
  that declares its own direction (iOS used the container's; two rows of the probe).
- Tests: RelativeOffsetPlacementTests, 3 new ones, each seen failing with its rule removed.
- Open: `left` beside `inset-inline-end` under rtl (both the left side) is not told apart on iOS.

## U3-physical-shapes-ios
- New borders/radius/PhysicalShape.swift. All Shape structs of the runtime were read:
  - changed, corners: BorderRadiusShape, RoundedPaddingEdge, RoundedBorderRing, CornerShapeBand,
    ShadowEdgeShape (was always fixed). They are fixed for physical corners and mirrored when the
    corners were declared with flow-relative names only (BorderRadiusConfig.flowRelative); a plain
    `.fixed`, as prescribed, would have broken `border-start-start-radius`, which was right;
  - changed, coordinates: the nine clip shapes of ClipShapes.swift (clip-path and clip were mirrored
    too, see the probe) and InsetShadowShape;
  - left alone: InsetBoxShape (fixed already); AxisClipRect, IcbClipBand, UprightFallbackClip (same on
    both sides); ColumnWindowClip (its overhang is at the inline end, so the mirror is right).
- Tests: PhysicalShapeTests, 4 rasters. Corner, child clip and clip-path fail with `.mirrors`; the
  flow-relative one passes either way with `.mirrors` and guards against a plain `.fixed` (not run so).

## U4-physical-corners-android
- Cause: physical and flow-relative corners share the start/end slots, and RoundedCornerShape,
  EllipticalCornerShape, RoundedBox, RoundedDashedBorder, CornerShapeOutline and BackdropClipGeometry
  all swapped them under rtl.
- Changed: BorderRadiusConfig.flowRelative + `startIsLeft`, asked by those painters. Uneven circular
  physical corners use AbsoluteRoundedCornerShape; even ones keep RoundedCornerShape.
- Tests: PhysicalCornersRtlTest, 3 of 5 fail with `startIsLeft` = ltr, the shape test without the
  Absolute branch. Pins changed because they encoded the defect: BackdropAdversarialProbeTest and
  BackdropClipGeometryTest (rtl swap, now flowRelative), BehindContentBorderTest P2e (shape class).
- Open: OutsetShadowPainter and ClipReferenceBox never swap, so flow-relative corners are not turned
  there under rtl (as before). Same for InsetBoxShape on iOS.

## U5-absolute-left-android
- Cause: the Box that holds the absolute children of a RELATIVE container aligns them to its start,
  the right edge under rtl; the physical `left` was added there. Not about inheriting: a container
  with its own `direction: rtl` was wrong too (last box of the rounded page).
- Changed: new layout/position/RtlPhysicalLeft.kt, chained in RenderAbsoluteChild.
- Tests: RtlPhysicalLeftTest, 2 of 3 fail with `applies` false; the third pins the call in the source
  and was not run without it.

## Regression check
- Scan of the 1435 documents: 59 with rtl anywhere, 37 with a radius, 4 relative with left and right
  (all ltr), 0 with a logical inset or logical radius, 0 with a radius, clip or shadow under rtl.
- iOS: 156 documents redrawn (those, plus every clip and box-shadow): 149 identical to join1/ios3, 7
  differ by one colour level.
- Android: 102 redrawn, 97 identical to join1/droid. Five differ (clipping-color-6, clipping-image-6,
  hyphenate-character-005, 3dtransform-and-position-sticky-001 and -002); all five are identical to the
  newer drawings of the join without this lane (join1/droid3), so other lanes moved them.
- The Android app drawn had the U5 call written one line lower in the same chain order; it was
  reworded afterwards to keep the pin of PaddingBoxOriginTest.
- Compose suite: 4438 tests, 0 failures. Swift: the classes touched and their neighbours only.
  spec-cite-validate: 15 pass.

## Not fixed (traced)
- `float` under rtl, both natives: the wrapper uses the direction-relative end (iOS `.topTrailing` in
  ComponentRenderer.swift, Android `Alignment.TopEnd` in floatEndAlignment), so `right` lands left, and
  `left` has no wrapper and stays at the start, the right. A wrapper for `left` would widen
  shrink-to-fit parents, and float rows were being changed by L42. No document has `float: left` in rtl;
  two have `float: right` (css-grid descendant-static-position-002 and -004).
- Relative flex item under its static sibling, both natives: children are drawn in document order;
  only an explicit z-index (and absolute children on Android) is lifted. CSS 2.1 appendix E step 8 asks
  for a lift of every relative box in every container: too wide for this lane.

## Not a fault
- Android sticky with `left: 40px`: Chrome moves the box as well, although nothing scrolls. A box at 0 in
  its scroller has to stay 40px from the edge, and Android's picture equals Chrome's. iOS, which does not
  move it, is the wrong one. Android would still be wrong for a box that already stands 40px in: it adds
  the inset without looking at the place (PositionApplier STICKY).

## Found on the way (Android, older, not fixed)
- The inset shadow ignores the per-corner radius: ShadowApplier passes only the single `cornerRadius` on.
- An absolute box without insets in a static rtl block starts at the right edge instead of ending there
  (last row of the clip page). Not traced further.
- css-logical-1 has the insets in section 4.3; older comments cite 4.1 for them. New text uses 4.3.

## After the check (Opus: accept, two minor points)
- iOS: an inset shadow on a box whose corners have only flow-relative names curved its hole at the wrong
  side, because InsetShadowShape is fixed (its offset is physical). It now takes corners that are already
  turned (`BorderRadiusConfig.physical(isRTL:)`), with a raster test in PhysicalShapeTests.
- U5 and documents: 12 documents have an absolute child with `left` alone under an rtl parent. Their
  parents are absolute or static, not the relative-container slot; all were redrawn and are identical.
- `left` beside a logical inset under rtl: the twins differ (Android takes `left`, iOS minus `right`).

STATUS: COMPLETE
