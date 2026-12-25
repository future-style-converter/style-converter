# Miner brief: filter-effects, css-masking, css-color, css-transforms

Evidence: run of record `wave55-final`, frozen refs `white-black-ink-font-lh-imgpad-htmlpins-rootbg-uamargin`.
59 failing cells over 26 tests; every reference and capture was looked at. Read-only session: **no fix below has been run**,
all "likely" figures are reasoning, not measurement. Paths: `RC` = `runtimes/compose/src/main/java/com/styleconverter/runtime`,
`RS` = `runtimes/swiftui/Sources/StyleConverterRuntime`, `MK` = `css/css-masking/clip-path`.
Prior attempts: a grep of `docs/BACKLOG.md` and `target-picker-tried.tsv` for all 26 names hit only at-color-profile-001,
border-color-currentcolor, currentcolor-003 and basic-blur. "Prior: none" below means none under the test's name.

Honest total: about 19 renderer/converter cells if every likely call holds (causes 1-9), plus 3 that are an instrument change (cause 10, not a renderer win).

## 1. `path()` keyframes are not interpolated by the static sampler - 3 cells, likely 3, high, small
- Visible: the whole 300 px green square paints; the ref shows two small overlapping squares.
- Cause: `tools/titan/extract-fixture.mjs:lerpCssValue` returns null for a `path()` pair, so `sampleFramesAt` drops the whole sample; `ClipPath` never reaches the IR.
- Cells: `MK/animations/clip-path-path-interpolation-with-zoom.html` android .7702, ios .7702, web .7702.
- Fix: a `path()` family in `lerpCssValue`: same fill rule, same command letters in the same order, lerp the numbers; anything else stays null.
- Why it should cross: at progress 0.5 the lerped path, scaled by the test's zoom 3, gives the ref's coordinates; sibling `clip-path-path-with-zoom` passes 1.0000 on all three.
- Risk: this is the only scored test whose keyframes hold `path()` (census over all sections). Prior: none.

## 2. `closest-corner` / `farthest-corner` radii dropped by the converter - 9 cells, likely 7, medium-high, medium
- Visible: a small circle/ellipse with red showing where the ref has a large green shape.
- Cause: `converter/.../longhands/effects/ClipPathPropertyParser.kt:parseShapeRadius` knows only the two `-side` keywords; the wire carries no radius. The runtimes would not know the words either: web `ClipPathExtractor.ts:shapeRadius` maps an unknown keyword to closest-side; Compose `effects/clip/ClipPathConfig.kt:ClipRadius` + `ClipRadialShapes.kt`; iOS `effects/clip/ClipConfig.swift:ShapeRadiusKind` + `ClipShapes.swift`.
- Cells: `MK/clip-path-circle-closest-corner.html` a .7429 i .7609 w .7445; `MK/clip-path-circle-farthest-corner.html` a .6527 i .6843 w .6544; `MK/clip-path-ellipse-closest-farthest-corner.html` a .8543 i .8709 w .8560.
- Fix: add both keywords to parser + `ShapeRadius`, resolve in each runtime. Radius = straight-line distance from the centre to that corner, and the refs show the SAME distance used on each ellipse axis (not the gradient rule that scales the side ratio). Checked against the refs: circle 200,150 -> 250 px in both tests; ellipse 250x275 at 175,100 -> rx 247.5 (farthest), ry 125 (closest).
- iOS ALSO needs px `at` positions: `ClipExtractor.swift:extractPosition/axisFraction` turns px into the 50% centre (documented TODO) and does not read the flattened `x`/`y` form.
- Web caveat (UNVERIFIED): needs a Chrome that accepts the keywords. Probe headless `CSS.supports('clip-path','circle(closest-corner)')` first; otherwise compute a px radius when size and position are px. The 6 native cells do not depend on this. Hence 7, not 9.
- Risk, all passing today: `clip-path-circle-001..006/008`, `ellipse-001..008`, `clip-path-filter-radius-clips`, iOS `css-scale-of-clip-path`. iOS `clip-path-ellipse-004` P .9514 is a weak pass with the wrong centre; px positions should fix it but it can move. Adjacent iOS bug: `CircleClip` percent basis uses min(w,h), spec is sqrt(w2+h2)/sqrt2.
- Prior: none (BACKLOG:1807 covers ellipse-006..008 only).

## 3. iOS: the element's `filter` does not reach its backdrop - 1 cell, likely 1, high, small
- Visible: overlap box is pink where the ref is dark purple/magenta: only the element's own paint is inverted.
- Cause: `RS/StyleEngine/effects/filter/FilterApplier.swift:body` attaches `BackdropApplier` AFTER the foreground loop. That order came from a wave-26 skeptic fix; Android had the same order and wave 41 reversed it because this very test's Chrome ref refutes it (`RC/effects/EffectsFacade.kt`, "wave-41 correction"). iOS was never updated.
- Cell: `css/filter-effects/backdrop-filter-plus-filter.html` ios .9499.
- Fix: attach the backdrop modifier before the loop; correct the comment; any test pinning the wave-26 order must change with it.
- Why: Android passes .9709 with this order. Remaining difference: paragraph font noise.
- Risk: the only scored test declaring both properties on one element (census), so nothing else moves. Prior: wave 26 iOS order, wave 41 Android.

## 4. Android: backface culling ignores the parent's 3D rotation - 1 cell, likely 1, high, small
- Visible: red card instead of green (scores .9980, fails on colour).
- Cause: `RC/transforms/BackfaceCull.kt:isBackFacing` sums only the element's own rotateX/rotateY. The card parent is `rotateX(180deg); preserve-3d`, so both decisions come out swapped.
- Cell: `css/css-transforms/backface-visibility-hidden-004.html` android .9980.
- Fix: publish the accumulated rotateX/rotateY degrees of preserve-3d/perspective ancestors down the tree (same shape as `LocalInheritedTransform` in `TransformInheritance.kt`) and add it in the DECISION only. iOS does this (`BackfaceCulling.swift`, ios passes .9992).
- New idea versus the wave-19 "Compose wall": the wall was painting through an ancestor matrix. Here nothing about painting changes, only the cull test.
- Risk: census of all 18 elements with `backface-visibility: hidden`: the decision changes for exactly the two cards of this test. Keep `matrix3d` non-flipping (animated-001/002 depend on it). Prior: BACKLOG 1433-1455 (wave 52 own-face cull).

## 5. Android: `backface-visibility: hidden` in a 3D context is not a containing block - 1 cell, likely 1, medium-high, small
- Visible: blue sibling shows, green box missing (hoisted to the canvas and offset off screen).
- Cause: `RC/layout/position/TransformContainingBlock.kt` has no such clause, so `CanvasRootHoist.shouldHoistToCanvasRoot` hoists the `top:-100px` child to the canvas.
- Cell: `css/css-transforms/backface-visibility-hidden-003.html` android .9845 (colour veto).
- Fix: treat a hidden-backface box whose PARENT is preserve-3d as a containing block. The table is per-element, so the parent flag must be passed in. Twin file rule: change `TransformContainingBlock.swift` with it.
- Risk: other hidden-backface boxes with out-of-flow children (animated-001/002, 004) already have the block through another clause or ancestor. `z-index:-1` must stay local to the box. Web P .9508 is a weak pass (green in the wrong place), untouched. Prior: none.

## 6. Android: clip reference box uses the clamped width - 1 cell alone, enables cause 8, likely 1, high, small
- Visible: circle 21 px too far left; a 400 px box is clipped as if 358 wide.
- Cause: `RC/sizing/ExactWidthOverflow.kt` reports the parent max as node size; `RC/effects/clip/ClipReferenceBox.kt:resolve` reads that size.
- Cell: `MK/clip-path-circle-007.html` android .9178.
- Fix: carry the declared definite border-box width into the clip geometry and use max(node, declared).
- Risk: only clipped boxes declared wider than the canvas; `css-scale-of-clip-path` (620 px, abspos, measured unbounded) must not change. Prior: none.

## 7. iOS: box-shadow with spread 0 on a transparent box paints nothing - 1 cell, likely 1, high, small
- Visible: green shadow square missing.
- Cause: `RS/StyleEngine/effects/shadow/BoxShadowApplier.swift`: `spread == 0` uses SwiftUI `.shadow`, which shadows opaque pixels only.
- Cell: `css/css-color/animation/contrast-color-interpolation.html` ios .9551 (veto).
- Fix: send spread 0 through the existing silhouette branch (fill, offset, punch out the box).
- Risk: `backdrop-filter-box-shadow` ios P .9855 (spread 0, blur 10, no background) changes path and is the cell to watch; `currentcolor-003` and `inline-child-with-overflow-shadow` also change but fail already. `box-shadow-001` is inset, the fractional-box pair has spread 7. Prior: none.

## 8. `inset(... round 50% 50% 0 0)`: multi-value radii dropped - 3 cells, likely 2 (web, android with cause 6), medium, medium
- Visible: web and android show square top corners; android rect is also 56..333 instead of 74.6..586; iOS is ENTIRELY blank.
- Cause: `ClipPathPropertyParser.kt:parseInset` gives the whole radius list to `LengthParser` and gets null (same for rect/xywh).
- Cells: `MK/clip-path-inset-round-rendering.html` android .8235, ios .7483, web .9447.
- Fix: new optional per-corner field on the wire, only when multi-valued so existing bytes stay identical; emit on web; per-corner path on natives.
- iOS blank is a separate, untraced fault (inline-block 661x445 with an auto-width `height:100%` child; the only scored test with that shape). Not counted.
- Risk: single-value `round` users (`clip-path-inset-round-percent`, `backdrop-root-clip-path-2`) keep their field. Prior: none.

## 9. Two single-cell fixes, medium confidence
**9a. Web, grey `currentColor` on 3D borders** - `css/css-color/border-color-currentcolor.html` web .9038, likely 1, small.
Inset/outset/ridge/groove boxes come out grey; ref is green. `engine/borders/sides/_shared.ts:emitColor` emits `currentcolor`. Belief, NOT verified: Blink swaps in light grey for a literal currentcolor on these styles. Fix: for those four styles emit the element's concrete `Color`; probe headless first. This is the only test in the corpus with that pairing. Prior: BACKLOG:2919 queued it, "traced no further".

**9b. Android, a transformed box holding only abspos children gets their height** - `css/css-transforms/css-scale-of-clip-path.html` android .9350, likely 1, small-medium.
Picture is 251 px too low = 0.75 x 671/2: the box is 671 tall instead of 0, so the scale origin moves. `RC/core/renderer/ComponentRenderer.kt:absposOverflowMeasure` reports the child's size to the parent. Fix: report height 0 when the parent has auto height, only out-of-flow children AND a used transform. Do NOT do it generally: 27 other scored tests have an auto-height relative box with only abspos children, most pass. Prior: none.

## 10. Reference frame is white when ink touches the page edge - 3 cells, likely 3, medium, small code, costly process. INSTRUMENT, not a renderer win
- Visible: ref has a white 16 px frame around a coloured page; captures have the page colour.
- Cause: `tools/titan/capture-browser-ref.mjs:padColorFor` samples the border ring; a tile touching the edge makes it non-uniform, so white. The code comment names this limit and says no such ref exists; two do.
- Cells: `css/filter-effects/backdrop-filter-boundary.html` a .9183 i .9181 w .9184 (also part of `backdrop-filter-inline-positioning`, which will not pass from this alone).
- Fix: take the pad from the propagated root/body background. Needs a canvas-revision decision and re-frozen refs. Census of body-background tests: only these two change.
- Still wrong after: third-column tiles tinted differently (ref 74,73,77 against 39,143,57), about 2% of the area.

## 11. Fixed box painted over a later sibling - 2 cells, likely 0, large
- Visible: overlap is (225,106,119), ref (192,227,255): the red fixed box is drawn again on top of the cyan one.
- Cause: `CanvasRootHoist.kt` / `RS/Renderer/FixedHoist.swift:split` lift the fixed box into an overlay above everything, losing tree order.
- Cells: `css/filter-effects/backdrop-filter-fixed-clip.html` android .9481, ios .9733.
- Rendering it in place is not enough: its ancestor's `overflow:hidden` would then clip it. The later sibling would have to be hoisted too, with its clip. Prior: none.

## 12. Depth cap of the fixture extractor - 3 cells, likely 0-1 (web), low
- `css/css-color/clip-opacity-out-of-flow.html` x3 .9271. The blue and green out-of-flow boxes are absent from the IR. They sit below level 5, the `maxDepth = 5` default of `extract-fixture.mjs:extractBodyTreeNested`, which drops deeper nodes. Raising the cap touches every deep fixture (census needed). Natives would then also need abspos boxes to escape the inner clip.

## 13. Expensive layout gaps - 13 cells, likely 0
- `backdrop-filter-border-radius-change` a .6397 i .6636, `backdrop-filter-corner-shape-change` a .5296 i .5503 w .8454: natives ignore a -100px margin between page-level boxes (page 1216 tall, ref 1016); inline backgrounds per line missing; `corner-shape: scoop` unsupported everywhere.
- `backdrop-filter-backdrop-root-clip-path-2` a .5396 i .6698: padded `display:inline` box laid out as a block.
- `backdrop-filter-inline-positioning` a .4204 i .4685 w .8813: inline boxes stacked as blocks; web splits an inline div; plus cause 10.
- `backdrop-filter-clip-radius-zoom` x3 .9070: `zoom:5` on the body root ignored; ref 2872 px tall.

## Walls and exclusions - 16 cells, likely 0
- `backdrop-filter-plus-mask-large` x3 .6060: ref 2132 tall against 600; scoring-frame issue (BACKLOG near 1833).
- `at-color-profile-001` a .9327 i .9335 w .9346: needs the ICC profile; tried (tried.tsv 19-21, BACKLOG:3100).
- `color-layers-no-blend-mode` x3 .5189: value set by script and rejected by the browser; nothing to extract.
- `css-transform-scale-001-manual` a .9039 i .9053 w .9067: needs `:hover`; exclusion candidate.
- `currentcolor-003` a .7794 i .7707: `::first-line` currentColor not modelled, plus drop-shadow silhouette (BACKLOG:666); web 1.0000 fails on colour for the same reason.
- `backdrop-filter-basic-blur` a .9076: ring-fenced (BACKLOG:84), no work proposed.

## Not explained
- iOS `clip-path-inset-round-rendering` .7483: capture is one uniform white; the clip code reads correctly, cause not found.
- `backdrop-filter-boundary`: the third-column tint difference.
