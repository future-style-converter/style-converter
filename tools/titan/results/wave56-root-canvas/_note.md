TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L6

# Wave 56, lane L6 root-canvas

Branch `wave56/L6`, three commits on `campaign/wave56`, each independent of the others.
Three units built, none dropped. Web scores are measured; native results are unit tests plus arithmetic, no device was used.

Web probe: `webprobe.sh <tree> l6a L6-tests.txt`, 84 tests over 16 sections (all targets, all 49 backdrop/blend tests, the passing tests at risk). Scores are compared with `cells-wave56-open.json`. Every change of 0.0005 or more is listed below.

## U1-body-width (dfe69b13), web only

- Wrong: the composed web page ignored a declared body width, so a 100px-wide body was laid out 358px wide.
- Changed: new `apps/web-harness/src/ui/CanvasBodyWidth.ts:resolveCanvasBodyWidth`; `ComposedCaptureGallery.tsx` puts the result on the existing `data-capture-flow` wrapper. Only a px width counts; a table body or a body that already holds its children is refused.
- Proof: `npx vitest run --root apps/web-harness`, 350 of 350. New `CanvasBodyWidth.test.tsx` uses the verbatim block-max-height-001 body; with the width line removed `blockMaxHeight001_...` fails.
- Probe: the eight `css-break/block-{max-height-001,001b,002,002b,003,003b,min-height-001,001b}` went from 0.67-0.70 to 1.0. They are the only carriers in the corpus.
- Pin updated: `ComposedCanvasMargin.test.tsx` `autoAndEmLeaves_keepZero_noWrapper` rendered its body without the child nested, a shape the real document does not have; it now nests it.

## U2-top-band (69b42a5e), web + iOS + Android

- Wrong: the reference is the viewport picture plus a 16px frame, so nothing laid out above y=0 can be in it. All three composed canvases drew such ink into the top frame band.
- Changed: web, the outer canvas's 16px top padding became a transparent 16px top border, so its own `overflow: hidden` crops there (`clip-path` would have cut backdrop-filter off from the page behind it), and `RootBackgroundPropagation.ts` positions the background from the border box to stay put. Compose, `ComposedIcbClipBand.topPx`, read in `ScreenshotCaptureScreen.kt`. SwiftUI, `WPTCanvas.icbClipBand` minY and `IcbClipBand.path`.
- Proof, fix removed (web: `borderTop` back to `paddingTop`, `backgroundOrigin` back to `padding-box`): 3 `apps/web-harness` tests fail (`canvas_cropsAtTheViewportTop` and the two `ComposedCanvasPadding` pad-wiring tests; an earlier version of this note said 4) and 1 `runtimes/web` test fails (`a1_target_oneUniformLayer_withThatUrl`, whose `backgroundOrigin` assertion was added after the check; it also fails with that one line reverted alone); 6 of 7 Compose `ComposedIcbClipTest` tests fail (`top_isTheFrame_soInkAboveTheViewportIsCropped` among them); SwiftUI `testShapeClipsTheInlineAxisAndTheTopOnly` fails. With the fix: Compose 7/7, `:app` `ComposedCanvas*` 35/35, SwiftUI Catalyst `ComposedIcbClipTests` + `WPTCaptureModeTests` 45/45, `runtimes/web` 1390/1390. The change in `apps/ios-harness` is a comment.
- Probe: anchor-center-no-default web 0.9865 -> 1.0. Up: content-with-transform-new-image 0.9885 -> 0.999, backdrop-filter-scale-transform 0.9843 -> 1.0, text-decoration-style-multiple 0.9852 -> 0.9901, backdrop-filter-plus-filter-2 -> 1.0.
- Replay on the saved native pictures (band blanked, then scored): anchor-center-no-default iOS 0.9996, Android 0.9996.
- Pins updated, all of which stated the old open top: two in `ComposedCanvasPadding.test.tsx`, the band tuples in `ComposedIcbClipTest.kt`, `testShapeClipsTheInlineAxisAndTheTopOnly` (renamed) in `ComposedIcbClipTests.swift`, `clip_startsAtTheViewportTop_andLeavesTheBottomOpen` in `ComposedCanvasIcbClipSourceTest.kt`.

**This unit makes one passing cell fail: `css-transforms/backface-visibility-hidden-003` web, 0.9508 -> 0.9479.** The old pass was false. The page draws a blue square with a green one over the text; the reference is one green square below the text. The unit only removes the part of the green square that lay in the frame band, where the reference is white. Headless Chrome draws the same wrong page from the test's own HTML, so the web cell cannot honestly pass. LANE-RULES 9 says narrow or drop when a passing cell gets worse; plan section 5 rule 1 keeps a unit when the picture is more correct. **Decided by the integrator: U2 stays, web half included.** The lost web cell was a false pass, so plan rule 5.1 applies. Expect this cell to fail at the closing gate; it is not a regression to chase. Net on web alone is +1 -1.

Falls of 0.002 or more that still pass, all with a cleaner band: static-inside-inline-002 web 0.963 -> 0.9601 (measured), iOS 0.9622 -> 0.9593, Android 0.9617 -> 0.9589 (replayed).

## U3-root-box (4bde3fd3), extractor + Android

- Wrong: the extractor emits the body's children as siblings of the body box. A root or body with a border therefore drew as a flat line with the content below it.
- Changed: new `tools/titan/body-border-slot.mjs` (trigger: a border that paints; it also prepares the box) and a second arm beside `shouldSlotBodyChildren` in `extract-fixture.mjs:buildComponents`. In-flow boxes with no height get the reference page's 568px body floor, em margins become px, and a `display` declared only on `<html>` is dropped. Compose: `CanvasRootHoist.hoistedContainingBlock` gives a hoisted box the page height through the abspos-only channel, so `top` + `bottom` stretch it. iOS and web already did that, so SwiftUI has no change.
- Proof: `node --test tools/titan/body-border-slot.test.mjs` 6/6 on the corpus stylesheets, 3 fail with the arm removed; `extract-fixture*.test.mjs` 530/530. Compose `HoistedIcbHeightTest` 4/4: three on the real IR geometry (498 x 328), 2 of which fail with the body of `hoistedContainingBlock` removed; the fourth, added after the check, is a source pin that `CanvasRootHoist.Host` provides that block around the render call, and it is the only one that fails with the `LocalContainingBlock provides` line removed; `CanvasRootHoistTest`, `CanvasHostActivationTest`, `AbsposInsetStretchTest`, `AbsposCbUsedHeightTest` 84/84.
- Blast radius: all 10681 bucket-A tests extracted statically (no browser passes) with and without the arm. Exactly six of the 1435 corpus documents differ. Outside the corpus 52 more tests would change (33 in css-grid); nobody has looked at those.
- Android height: only the four root-element tests have a hoisted box with both insets and no height. `css-cascade/initial-background-color` also resolves its `height: 100%` now, on a transparent box.
- Probe: calc-size-no-body-height-quirk-001 0.9053 -> 1.0; position-fixed-root-element-flex and -grid 0.8456 -> 1.0; inline-box-border-vlr-001 0.8919 -> 0.9749; position-absolute-root-element-flex and -grid 0.7619 -> 0.9073, still failing.

## Predicted cells

- Web, measured: 13 new passes (8 U1, 1 U2, 4 U3), 1 loss (above).
- iOS: anchor-center-no-default (high); calc-size-no-body-height-quirk-001 (high); position-fixed-root-element-flex, -grid (medium-high).
- Android: the same four; the two fixed-root ones medium, because the stretch and the nested text have only been checked by unit test, and the `Host` wiring only by reading its source text. The device gate is the first real proof.
- No native pass predicted for inline-box-border-vlr-001: the box should now be right, but both natives still draw its vertical text wrong (iOS upright, Android a full-width first box). That belongs to L16.

## For the next wave

- position-absolute-root-element-flex, -grid: the box and text are right, but the reference is 635px tall. The capture grew its second viewport to the overflow of the first, and the box grew with it. That is the reference instrument, not a renderer defect.
- inline-box-border-vlr-001 shows the same effect: the reference body is 608px tall and its bottom border falls outside the picture. We draw 568 with the border visible.
- The 52 changed tests outside the corpus should be probed before the corpus is widened to them.

STATUS: COMPLETE
