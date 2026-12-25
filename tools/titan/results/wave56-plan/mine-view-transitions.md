# Wave 56 miner — css-view-transitions

Read-only pass, 2026-12-25. 49 failing cells (web 13, iOS 19, Android 17), 20 tests. Section wins in web/iOS/Android order below.
Evidence: `runs/wave55-final/sections/css-view-transitions` (pictures, per-test IR, `extract.log`).
"Simulated" = I edited the real wave55 captures (or drew the expected boxes) in a scratch dir and scored them with the repo's own
`diffWebVsRef` plus the presence/colour/ratio vetoes. That proves the target picture passes; it does not prove the fix produces it.
No test here is in `target-picker-tried.tsv`. Line numbers drift; symbols are exact.

Order of value for effort: 1, 2, 4, 5 (small, 16 cells), 3 (medium, 12), 6 (small, 2), 8, 7, 9.

## 1. Natives: a `display:none` root still pushes its margins into the canvas flow — 4 cells, small, high
- Picture: `fractional-box-{new,old}`: both green boxes right size and x, but 15 px low on iOS (canvas 615) and 45 px low on Android (645). Web 1.0000.
- Cause: the bake retires live boxes with `display:none`; they keep `margin: 15px`. `composedRootStackPlan` has no `display:none` shape, so the
  root-gap fold still emits the margins. Android `apps/android-harness/.../screenshot/UaBlockMargins.kt`; iOS `runtimes/swiftui/.../StyleEngine/spacing/ComposedRootStack.swift`.
- Cells: fractional-box-new ios 0.9206, android 0.8658; fractional-box-old ios 0.9206, android 0.8658.
- Fix: first shape in both twins: `Display == NONE` -> `RootStackMargin(0, 0, stripDeclared: true, marginTransparent: true)`. Check strip on a none root is harmless; add the shared pin row.
- Simulated: captures shifted up by 15 / 45 px score 1.0000 on both.
- Risk: census of all 30 sections: these two tests are the ONLY ones with a `display:none` root (body-root excluded) carrying block margins or a UA-margin tag. Passing cells touched: 0.
- Prior: none found.

## 2. The frame-ring stamp is withheld from two bail classes that need it — 6 cells, small, high
- Picture: `inline-child-with-overflow-shadow`: boxes right, page white instead of rebeccapurple. `html-becomes-fixed`: box and "A" right, page white instead of #eee.
- Cause: `tools/titan/view-transition-bake.mjs` `isSolveClassBail` / `applyBailFrameRingStamp` (wave 52 F-B) stamp the measured canvas colour only for snapshot-solve bails.
  These two bail `root-not-captured` (transition active, author backdrop on screen) and `no-active-transition` (settled, `<html class=f>` paints #eee).
- Cells: inline-child-with-overflow-shadow web 0.5653, ios 0.5627, android 0.5557; html-becomes-fixed web 0.9969, ios 0.9969, android 0.9968 (colour/presence/ratio vetoes).
- Fix: allow both classes. `driveViewTransitionBake` returns early on `!walk.active`, before the ring sample; sample there, after settle + stability. `applyBailFrameRingStamp` also requires `walk.active === true`; relax only for `no-active-transition`.
- Simulated on the real captures: inline-child 1.0000 / 0.9901 / 0.9849 (Android keeps a 100 px wide span vs 141; still passes); html-becomes-fixed 1.0000 / 1.0000 / 0.9999. No veto fires.
- Risk: other tests in these classes: empty-render-target-capture, escaped-name, element-stops-grouping-after-animation, fragmented-during-transition-skips. Their refs have a white ring, so the sample should answer null -> bytes unchanged. Verify in extract.log.
- Prior: BACKLOG 5(j) names html-becomes-fixed as "serializer drops the html class", S-M. New idea: no serializer change; that route also needs `propsForBodyRoot` to accept class selectors (it refuses them today).

## 3. View-transition bake refuses snapshots whose ink leaves the box — 12 cells, medium, medium
- Picture: pink `::view-transition` ground missing on all four tests (ref: pink inside a white 16 px pad). class-specificity also lacks the 10 px green border; mixed-descendants natives also lack the 10x10 green square.
- Cause: `view-transition-bake.mjs`: `isolationWindow` is the content box only (ignores pseudo border/padding, ink overflow) -> `probeSnapshotOverflow` bails; a 500 px group fails the viewport check;
  `fitTwoColourSnapshot` handles two regions, not an L or two separate boxes. A ring stamp cannot help: the ring is non-uniform and the ref pad is white.
- Cells: class-specificity 0.8773 x3; clip-path-larger-than-border-box-on-child-of-named-element 0.9067 x3; column-span-during-transition-doesnt-skip 0.9453 x3; capture-with-visibility-mixed-descendants web 0.9215, ios 0.9196, android 0.9196.
- Fix: (a) measure ink over the whole 358x568 composite, isolating with a ~64 px translate so left/top overflow is visible; bail if ink touches an edge the group itself does not reach; clip a window wider than the viewport.
  (b) replace "uniform or two-colour" by an exact flat-rectangle decomposition (merge equal rows, cap ~12 rects, every pixel within the existing tolerance, else today's raster bail).
- Simulated from boxes: class-specificity, clip-path, column-span 1.0000. mixed-descendants 0.9647 at canvas 600 (ref is 732 tall), 1.0000 if the tree is as tall as the document.
- Cheaper half (backdrop only, page left in place): also passes all 12 numerically, but class-specificity would pass at 0.9582 WITHOUT its green border (the thing tested). Do not ship that for class-specificity.
- Risk: run the new path only when today's ring is null, so the 12 passing `fractional-box-with-*` cells keep their bytes. Newly baked and passing today: content-with-child-with-transparent-background (0.9977 x3); inline-child-with-{filter,composited-filter} should still bail (blur). If `fractional-box-with-*` ever bake, natives need fix 1 first.
- Prior: wave 39 baked cropped boxes and went back to bailing (deleted ink); this measures the ink instead. Column-span queued at 0(ad), also in `mine-requeued.md` #2: count once.
- mixed-descendants natives do not need the visibility work of BACKLOG ~3508 (which predicted 0 flips): the bake replaces the page's boxes.

## 4. iOS applies `matrix()` / `matrix3d()` about the top-left corner and drops perspective — 3 cells, small, high
- Picture: 3d-transform-outgoing rotated square 25 px left, 15 px low, clipped; 3d-transform-incoming a parallelogram instead of a trapezoid; content-with-transform-new-image 200x300 at the corner instead of centred.
- Cause: `runtimes/swiftui/.../transforms/TransformsApplier.swift` `case .matrix` uses a bare `.projectionEffect` with no transform-origin (skew/scale/rotate were fixed for this; matrix was not).
  `TransformsExtractor.swift` `case "matrix3d"` collapses to 2D and drops d1/d2. Measured offsets equal M·(50,50)+(20,100) exactly, i.e. no origin.
- Cells: 3d-transform-incoming ios 0.9328, 3d-transform-outgoing ios 0.9488, content-with-transform-new-image ios 0.7892.
- Fix: a `MatrixEffect: GeometryEffect` conjugated about the anchor like `SkewEffect`, carrying the 3x3 projective matrix from columns 1, 2, 4.
- Expect: ~1.000 for the two 3d tests; new-image ~0.988 like web 0.9885 / Android 0.9882 (stray grey square and a cut-off top band remain on all three).
- Risk: only 4 other tests ship a non-translate matrix (30-section census): backface-visibility-hidden-animated-001/-002 (ios 0.9646, two mirrored matrices that cancel), element-is-grouping-during-animation (1.0000), element-stops-grouping-after-animation (0.9639). Look at all four.
- Side note: Android `TransformApplier.applyTransformsWithSkew` rotates the matrix's own translation, so 3d-transform-outgoing android is 39 px off and passes at 0.9504. Drawing `Matrix` through `TransformMatrixPathApplier` would fix it. No cell, removes a coin-flip.

## 5. A `<meta>` before `<html>` creates a phantom 100x100 box — 3 cells, small, high
- Picture: content-with-transform-old-image: whole drawing 100 px too low, extra green "ared" band on top.
- Cause: `tools/titan/extract-fixture.mjs` body locator: the peel is anchored at the doctype, so `<!DOCTYPE><meta ...><html class=reftest-wait>` leaves `<html>` as an element; `buildComponents` gives it the 100x100 placeholder (IR component `_tag: html`).
  The post-load pass then bails `element count: static 5 vs browser 4`.
- Cells: content-with-transform-old-image web 0.8714, ios 0.8721, android 0.8722.
- Fix: twin of step 1.5: when only head-only tags precede it, drop the `<html ...>` start tag (HTML parsing merges its attributes).
- Simulated: with the box gone the page equals content-with-transform-new-image; those captures score 0.9885 (web) and 0.9882 (Android) against this ref. iOS needs fix 4: post-load then ships `matrix(2,0,0,3,0,0)`.
- Risk: only scored test with a `_tag: html` component. css-pseudo/first-letter-width and -2 also have `<meta>` before `<html>` and pass; keep their IR byte-identical.
- Prior: none.

## 6. UA view-transition keyframes unknown to the static sampler — 2 cells, small, medium
- Picture: animation-name-ua-prefix: natives show a red square, ref is blank. Web passes (Chromium knows the keyframes).
- Cause: `extract-fixture.mjs` `sampleKeyframesAnimation`: `-ua-view-transition-fade-out` has no author `@keyframes`; and even with one, the 1 ms animation is refused because it is sampled at t=0 as well as t=1000 ms.
- Cells: animation-name-ua-prefix ios 0.9570, android 0.9570 (vetoed).
- Fix: add the two UA fade keyframes when an animation-name starts with `-ua-view-transition-`; for delay + active duration <= 50 ms use only the after-phase value (capture is >= ~100 ms after load).
- Risk: only corpus user of the name; no other scored test has a tiny forwards animation. Web would also get `opacity:0`: still blank.

## 7. `view-transition-name: auto` is off in the bake browser — 9 cells, medium, low
- Picture: ref purple page, green and yellow squares side by side at y=50 (transition half way); captures white, squares stacked (shadow test: no yellow).
- Cause: names do not resolve, transition ends (`transition-not-frozen, active true -> false`). The module banner calls this unreachable.
  New fact: the pinned Chrome 151 binary contains the runtime feature name `CSSViewTransitionAutoName` and the prefix `-ua-auto-`, so `--enable-blink-features=CSSViewTransitionAutoName` on the bake browser may turn it on.
- Cells: auto-name 0.5550 x3, auto-name-from-id 0.5550 x3, auto-name-from-id-shadow 0.5621 x3.
- Fix: PROBE FIRST (one headless drive, 10 minutes): do the groups exist, can `-ua-auto-*` be enumerated and read with `getComputedStyle`? If yes: list those names in `inPageVtWalker`, lift the `generated-names` bail when all are addressable,
  and allow a root-less bake when the `::view-transition` background is opaque (it covers the whole page).
- Simulated from boxes: 1.0000. All three platforms move together. If the probe fails: drop it, do not write a polyfill tonight.
- Risk: the flag must stay on the bake browser only, never the ref browser. Prior: wave 41 found `match-element` groups unaddressable; same wall possible.

## 8. Settled DOM is never re-extracted when the test ends without a transition — 3 cells, medium, medium
- Picture: fragmented-during-transition-skips: ref splits the 950 px bar over two columns; captures show one long column.
- Cause: the post-load page (`post-load-extract.mjs`) has no reftest shim, so `failIfNot` throws and `container.classList.add("fragment")` never runs. The bake drive does reach the final DOM, then throws it away (`no-active-transition`).
- Cells: web 0.9196, ios 0.9196, android 0.9246.
- Fix: on `no-active-transition` with a settled page, run `structureExtractFromLivePage` on that page.
- Expect: web should pass (plain CSS columns). Natives split a single tall child well elsewhere (css-break/background-image-004 passes x3), but here a second child straddles columns 2/3 and the third column is off-screen: count 1 of 2.
- Risk: only 3 tests hit this bail; element-stops-grouping-after-animation (0.9639 x3 passing) would be re-extracted.

## 9. Android clamps a definite height to the parent's height — 1 cell, small code, wide blast radius
- Picture: empty-render-target-capture: green 100x100 square missing (parent is 0x0). element-with-overflow Android box is 100 instead of 110 tall for the same reason.
- Cause: `runtimes/compose/.../sizing/SizingApplier.kt` `applyHeight` uses `Modifier.height`, which coerces; width got `exactWidth` in wave 12, height never did.
- Cells: empty-render-target-capture android 0.9565.
- Fix: `exactHeight` twin (measure at declared, report clamped, place at top), WPT capture mode only.
- Risk: 75 passing Android cells have an in-flow child taller than its fixed-height parent. Needs the device A/B; do not take it for one cell alone.
- Honesty note: selectors/featureless-002/-003/-004 android also collapse this way, but web and iOS "pass" them with a red band showing. A gain there would be a false pass; do not count it.

## Cells with no honest fix (6)
- far-away-capture web 0.2117, ios 0.2118, android 0.2118: five snapshots contain text digits; the bake refuses rasters by design. Wall.
- element-with-overflow web 0.8497, ios 0.8497, android 0.8483: ref hard-codes the browser's 8 px body margin, our frame zeroes it, so a perfect bake still sits 8 px off (simulated 0.8228; 1.0000 with the margin). Needs a margin-contract change in the instrument.

Unexplained cells: none.
