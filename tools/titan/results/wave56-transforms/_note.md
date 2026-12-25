TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L10-transforms

# Wave 56, lane L10 (transforms) — builder note

Eight units, eight commits on `wave56/L10-transforms`. All are native-only: no extraction, converter or web change, so no web probe was run and `wire` is empty everywhere. No device or simulator was used; every forecast below is from unit tests, arithmetic and replays, not from a native capture.

## Test runs

- SwiftUI, Mac Catalyst, full `StyleConverterRuntimeTests`, at the U2 commit (the later commits touch only Compose): 2248 passed, 3 failed. The 3 are `IRDecodeSeamTests`, which open `tools/titan/runs/wave48-final/...`; that folder is not in the lane tree ("no such file"). They were not run on the base.
- Compose `:runtime:testDebugUnitTest`, full, final code: 3574 passed, 0 failed.
- Harness `:app:testDebugUnitTest`: passed.
- Fix-removed runs: one iOS build and one Android build, each with all of that platform's fixes disabled together. iOS: 27 run, 22 assertion failures, in every one of the four units' tests. Android: 24 run, 11 failed, in every one of the four units' tests. Fixes restored by `git checkout`.
- What the Android tests are: they check the decisions and the arithmetic. The lines in `ComponentRenderer.kt` / `TransformApplier.kt` that use them are only checked by matching the source text, because this module cannot compose or draw in a unit test. So no Android picture has been drawn with these fixes. The iOS tests for U1, U2, U7 and U8 do draw and read pixels.

## U1-ios-matrix (76f57ee2)
Wrong: `matrix()` / `matrix3d()` were applied about the top-left corner instead of `transform-origin`, and the perspective row of `matrix3d` was dropped.
Changed: new `StyleEngine/transforms/MatrixEffect.swift` (`ProjectiveMatrix`, `MatrixEffect`); `TransformsAggregate` case `.projective`; `TransformsExtractor` keeps d1/d2/d4; `TransformsApplier.matrixEffect`.
Proof: `MatrixTransformOriginTests` (5, one raster); 3 fail with the fix removed. The computed corners match the reference trapezoid (incoming 207.3,9.9 / 292.7,9.9 / 189.7,106.7 / 310.3,106.7) and the outgoing top-left (61.3,100.5).
Predicted: ios 3d-transform-incoming, 3d-transform-outgoing, content-with-transform-new-image. High confidence.
Risk: 31 documents take the changed path. Only 5 of them carry a matrix whose linear part or perspective is not identity: backface-visibility-hidden-animated-001, backface-visibility-hidden-animated-002, 3d-transform-incoming, 3d-transform-outgoing and content-with-transform-new-image (census over the wave56-open per-test IR, matrix/matrix3d entries checked against identity). The other 26 are pure translations or identity, where the arithmetic is the same. backface-visibility-hidden-animated-001/-002 ios (pass 0.9646) will move: today they are drawn 200 px wide, they should become the right 100 px picture. Look at them. A `perspective()` function before a matrix in one list is not composed (logged once; 0 corpus carriers).

## U7-ios-filter-order (c2828e0a)
Wrong: the element's own `filter` was applied under its filtered backdrop, so the backdrop escaped the filter.
Changed: `FilterApplier.swift` body, backdrop attached before the filter loop. Compose got this correction in wave 41.
Old pins turned round because they encoded the defect: `BackdropContractParityTests.testFilterApplierAttachesTheBackdropOutsideTheForegroundChain` (now `...InsideTheForegroundChain`) and `BackdropTwoPassRasterTests.testOwnFilterDoesNotReInvertTheBackplate` (now `testOwnFilterIsAppliedOverTheBackplate`). Both fail with the fix removed.
Predicted: ios backdrop-filter-plus-filter. High. It is the only document with both properties on one element.

## U8-ios-shadow (761a6202)
Wrong: SwiftUI `.shadow` shadows opaque pixels only, so a transparent box with a spread-0 shadow drew none.
Changed: `BoxShadowApplier.opaqueFill`, `BoxShadowConfig.hasOpaqueFill`, passed from `StyleBuilder`. Boxes that are not opaque use the silhouette path that already existed for spread; opaque boxes, boxes with a background image and unresolved colours keep `.shadow`.
Proof: `BoxShadowTransparentBoxTests` (3, two raster); both raster tests fail with the fix removed.
Predicted: ios contrast-color-interpolation. High. ios backdrop-filter-box-shadow (passes 0.9855) gains the grey shadow it is missing and should rise.
Risk: the ten `__no_background_color` rows of `fixtures/visual-test-controls.json` have no committed baseline; the seven or so with an outer spread-0 shadow will now draw it on iOS.

## U2-ios-labels (dd354477)
Wrong, two faults: `translateX(100%)` in a function list lost its percentage; an absolute child without a declared height ignored `align-items: center`.
Changed: new `transforms/TranslatePercent.swift`, `TransformsExtractor.parseFunction`; new `layout/flexbox/AbsposMeasuredAlign.swift`, one modifier in `ComponentRenderer.positionedChildren`.
Proof: `PowerlessHueLabelTests` (4, one raster: the label paints at x 210..250, y 15..35 of the row); 2 fail with the fix removed, including the raster (170,0 instead of 210,15).
Predicted: ios gradient-powerless-hue-hsl / hwb / lch / oklch. Good confidence; both faults must be fixed together (percentage alone replays at 0.948–0.951).
Gate: percentages are NOT honoured on an element that also has `backdrop-filter` (logged). The one carrier, backdrop-filter-image-size-filter-size-mismatch, replayed 0.984 → 0.9732 on iOS with it, because the backdrop crop does not know the page edge. It is listed as a carrier but should not move.
Limit: vertical axis only, and only in a container with a declared height, in WPT capture mode.

## U4-backface-parent (5d3f5411)
Wrong: Compose judged a back face by the element's own rotation alone.
Changed: new `transforms/BackfaceAncestry.kt` (a CompositionLocal with the X/Y rotation of the preserve-3d context); `BackfaceCull.isBackFacing/decide` take it; `StyleApplier` and `ComponentRenderer` pass it. Turned over on both axes now counts as front, as on iOS.
Proof: `BackfaceAncestryTest`; hidden-004, both-axes and the wiring test fail with the fix removed.
Predicted: android backface-visibility-hidden-004. High.
Not the same as iOS in one shape: iOS also accumulates through a FLAT parent that has `perspective`; css-transforms-2 does not, so Compose does not. No corpus document tells them apart (hidden-001 gives the same answer both ways).

## U5-backface-block (942cbfa1)
Wrong: a `backface-visibility: hidden` child of a preserve-3d parent is a containing block in Chrome; in Compose its absolute child was an ordinary column item and was squeezed to nothing.
Changed: `BackfaceAncestry.hiddenFaceContainsOutOfFlow`, one OR in `ComponentRenderer` where the positioned-container branch is chosen.
Proof: two tests fail with the fix removed (the decision and the wiring).
Predicted: android backface-visibility-hidden-003. Medium: that the child was squeezed is read from the picture and the code, not traced on a device.
No iOS change: iOS passes 0.9992, and the hoist rule needs no clause because the preserve-3d parent already vetoes the hoist. `TransformContainingBlock` is untouched on both platforms.

## U6-scale-height (3f418b66)
Wrong: absolute children gave their auto-height parent a height (671 px), so `scale(.25)` used the wrong origin and drew 251 px too low.
Changed: new `layout/position/OutOfFlowOnlyBox.kt`, one modifier on the positioned-container Box.
Proof: `OutOfFlowOnlyBoxTest` (5); 2 fail with the fix removed. 671 × 0.5 × 0.75 = 251.6 matches the offset in the picture.
Predicted: android css-scale-of-clip-path. Medium.
Risk: the transform layer now has height 0. Nothing in the code clips it, but this is not proven on a device; if the picture is EMPTY, this is why. Gate: relative, used transform, no height/min-height/aspect-ratio, only out-of-flow children. One corpus document.

## U3-android-labels (452492a5)
Wrong, three faults: the lost percentage (as U2); `right: -10px` measured from the row's start edge; a list whose items show no marker did not collapse the items' margins (rows 72 px apart, not 62).
Changed: new `transforms/TranslatePercent.kt`, `TransformFunction.Translate.xFraction/yFraction` and the four routes that read them; new `layout/position/FlexRowEndInset.kt`, `absposStaticMeasure(endEdgeXDp)`; `blockCollapsePlanFor` list bail.
Proof: `PowerlessHueLabelTest` (9); 4 fail with the fix removed, at least one for each fault.
Predicted: android gradient-powerless-hue-hsl / hwb / lch. Medium. oklch had no forecast in the plan; the brief's replay gives 0.9809, so it may pass too.
Risk: the list change also reaches css-lists/counter-reset-reversed-nested android (passes 0.9852). Its items declare no margins, so no plan should be built and it should not move; it is listed as a carrier.
Gate: only a sole child of an LTR row with a declared width and no inline padding; others keep the start anchor and log. flex-align-baseline-column-* are column containers and are not reached.

## Dropped units
None.

## For the next wave
- `right` / `bottom` alone on absolute children of COLUMN flex containers, and of rows with several children, still anchor at the start edge on Compose.
- 27 other scored tests have an auto-height relative box with only absolute children and no transform; Compose still gives those boxes the child's height.
- The backdrop pass on both natives crops against the canvas, not the page. Once it knows the page edge, the backdrop gate in both `TranslatePercent` files can go.

STATUS: COMPLETE
