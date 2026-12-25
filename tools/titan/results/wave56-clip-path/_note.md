TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L9-clip-path

# Wave 56, lane L9-clip-path (branch wave56/L9-clip-path, base 9e7de932)

Five commits, in this order: U1, U3, U2, U4, U4b. No device was used. Web scores
are from the hidden-browser probe; Android and iOS are unit tests on real
per-test IR, plus iOS pictures drawn in a Catalyst test.

## U1-path-keyframes (9498531d)
- Wrong: the static sampler could not blend two `path()` keyframes, so
  `clip-path-path-interpolation-with-zoom` shipped an unsampled animation and
  was drawn unclipped on all three platforms (.7702).
- Changed: new `tools/titan/css-path-lerp.mjs` (`lerpPathFunction`: same fill
  rule and same command list blend number by number, arcs refused), called from
  `extract-fixture.mjs:lerpCssValue`.
- Proof: `node --test` on both files, 486 pass. With the call site removed the
  real-corpus test fails (2 pass, 1 fail). Web probe `l9-u1`: target
  .7702 -> 1.0, `clip-path-path-with-zoom` stays 1.0.
- Pin updated: 'wave35 B7: composite values interpolate component-wise' expected
  null for a `path()` pair, which was the defect.
- Cells: web, ios, android of the with-zoom test. HIGH: the wire is now the same
  kind as `clip-path-path-with-zoom`, which passes at 1.0 on all three.

## U3-reference-box (8e391965)
- Wrong: on Android a box with a definite width wider than its parent is painted
  in full but reports the parent's width, and the clip shape only saw that
  (circle-007: centre 179 instead of 200).
- Changed: new `effects/clip/ClipDeclaredWidth.kt` passes the width the sizing
  step paints; `ClipReferenceBox.widenToDeclared` uses it when it exceeds the
  node by more than 1px, spilling to the inline end. Call site: `StyleApplier`
  step 3. `SizingApplier.clampLength` is now internal.
- Proof: `ClipDeclaredWidthTest` 5/5, through the real
  `StyleApplier.applyProperties`. With the call site bypassed 4 of 5 fail.
- Cells: `clip-path-circle-007` android, HIGH (centre 200, radius 100, the
  reference's numbers).

## U2-corner-radii (7c7c8165)
- Wrong: the converter dropped `closest-corner` / `farthest-corner`, so every
  runtime drew closest-side. iOS also read any px `at` offset as the centre.
- Changed: converter `ShapeRadius.KEYWORDS` + `parseShapeRadius`; Compose
  `ClipRadialShapes.cornerDistance`; SwiftUI `cornerDistance`, `ClipAxisPosition`
  and `ClipExtractor.extractPosition` (px, far edge, flattened form); web
  `ClipCornerRadius.ts:resolveCornerRadii`. Chrome 155 does not accept the
  keywords, so web writes px when the box and centre are plain px and otherwise
  the authored keyword, which Chrome drops. Spec: `02-values.md`.
- Proof: web probe `l9-u2u4`: .7445 -> .9999, .6544 -> 1.0, .856 -> .9998.
  Android radii 250 / 250 / 247.487 x 125 = the references' numbers. iOS
  pictures (`ClipPathRasterTests`): both circles start at 66,66 and end at row
  565, the ellipse spans 94,91 to row 340, as computed from the references.
  Tests fail with the keywords removed: converter 1, web 3, Compose 2, iOS 2.
- Cells: all nine cells of the three corner tests. Web HIGH, iOS HIGH, android
  MEDIUM-HIGH (radii proven, picture not seen).
- iOS `clip-path-ellipse-004` (.9514, a weak pass) should rise: its centre was
  25px off. `clip-path-ellipse-001` is a carrier by trigger; no change expected.

## U4-inset-round (e800d0ce)
- Wrong: `round 50% 50% 0 0` and `round a / b` are not one length, so the clip
  lost its corners everywhere.
- Changed: optional wire field `roundCorners: {h:[4], v:[4]?}` on inset / rect /
  xywh (converter `ClipRoundRadii`, `ClipRoundRadiiParser`); web `roundTail`;
  Compose `ClipCornerRadii.kt`, `ClipRectShapes.insetRoundRect`; SwiftUI
  `ClipRoundCorners.swift`, `ClipReferenceBox.usedRadii`. One-value `round` keeps
  its bytes.
- Proof: web probe `l9-u2u4`: .9447 -> 1.0. Android arithmetic gives 255.86 x
  172.25 top corners and square feet, the reference's own numbers. Tests fail
  with the fix removed: converter 2, web 2, Compose 2, iOS 2.
- Pins updated for the extra enum value only (no expectation changed):
  `ClipReferenceBoxTests` line 175 and `EffectsTests` line 56.
- Cells: web HIGH. android MEDIUM and needs U3 as well (its box is 661px wide).
  ios needs U4b.

## U4b-inline-block-fill (db076b1a) — not in PLAN.md, added to finish U4 on iOS
- Wrong: iOS drew `clip-path-inset-round-rendering` blank with or without a clip.
  Its only child has a background and `height: 100%` but no width, and a sized
  inline-block gave its child no width to fill.
- Changed: `StyleEngine/layout/InlineBlockFill.swift`, call site in
  `ComponentRenderer`. WPT capture only, definite width, exactly one in-flow
  child, no own text, not multicol.
- Proof: a raster before the change had 0 green pixels, also at 300x200 and
  unclipped. After it, green spans 91,67 to row 409 with the corner cut.
- Census of the rule: it publishes a width in 6 tests. In two of them,
  `selectors/has-style-sharing-005` and `-006` (ios P 1), that is a no-op: the
  child declares its own `width: 16px`, and the child-side fold only fires when
  the child has no width. They are therefore not carriers.
- UNPREDICTED MOVER: `css-cascade/scope-pseudo-element` ios FAILS today
  (f .9668; the .9752 once quoted here is its Android score). Its picture
  changes: both `main` bars and the `li` bars inside the `ul` get the full
  width, as in the reference and on Android. Estimated by painting the bars out
  on the opening iOS picture: 4000 px filled, 3023 become right, 448 become
  wrong (the list sits 16px too high, a separate defect), wrong pixels 6207 ->
  3632. Expect it to rise; no claim that it passes. It is not re-drawn.
- The two carriers that pass on iOS today, `baseline-008` (P .9804, green text
  on green) and `appearance-progress-bar-002` (P .9845), were judged from their
  opening pictures, not re-drawn, and should not change.
- Cell: `clip-path-inset-round-rendering` ios, MEDIUM-HIGH.
- Depends on U2 and U4 for its raster tests only; the code stands alone. It can
  be dropped by itself, which costs that ios cell and the mover's expected rise.

## Checks across the lane
- Web probe `l9-u2u4`: 51 tests, every test in the opening run that has a
  clip-path plus the targets. All pass except three that did not pass before
  either and keep their scores: `clip-path-on-fixed-position-scroll` .9886
  (unscored), `clip-path-larger-than-border-box...` .9067,
  `backdrop-filter-plus-mask-large` .606.
- Converted documents of both probes against wave56-open: only the 5 target
  documents changed.
- Full suites: converter 566/0, Compose 3561/0, conformance 35/0. SwiftUI 2251
  with 3 failures, all in `IRDecodeSeamTests`: it opens
  `tools/titan/runs/wave48-final/...` files this tree does not have.
- Root `npx vitest run`: no failure in a file under `runtimes/`. 11 tests failed:
  6 census scripts in `tools/titan/results/wave54-web-tail/` and 5 copies of
  `FontFaces.test.tsx` inside this lane's own probe output. None is a test of
  this change; I did not run them on the base. 113 more files hold no vitest
  suite (they belong to `node --test`).
- The first web probe of U2/U4 ran before the U4b commit, which is Swift only.

## Risks
- U3 can reach three absolutely positioned Android boxes wider than 358px
  (`clip-path-filter-order`, `css-scale-of-clip-path`,
  `backdrop-filter-plus-mask-large`). From the code they are measured without a
  limit, so nothing should move; not confirmed on a device.
- Dark-stage fixture `ClipPath_Circle_AtCorner` moves on iOS to its correct place
  (px centre); its committed iOS baseline will differ.

## For the next wave
- iOS resolves `circle(<percent>)` against min(w, h) instead of
  sqrt(w^2 + h^2)/sqrt(2). Left alone: `css-scale-of-clip-path` and
  `clip-path-filter-radius-clips` would move.
- Android has no reader for `clip-path: rect()` at all.
- Web leaves corner keywords unresolved when the box has padding, borders,
  min/max sizes or a non-px size.

## Corrections
- After the independent check, both defects reproduced and both are in the note
  only; no code, test or commit changed (HEAD still db076b1a).
  1. U4b said its three other carriers pass on iOS and gave
     `scope-pseudo-element` as .9752. `cells.mjs lookup` and the frozen
     cells-wave56-open.json say ios f .9668. Paragraph rewritten.
  2. The census said 4 tests; it is 6. A second census, written separately over
     1435 converted documents, finds the same 6. Paragraph rewritten.
- `carriers.json` checked, unchanged: it already lists `scope-pseudo-element`
  under U4b ios, and the two no-op tests cannot change.
- Re-run on HEAD: `ClipPathRasterTests` 4/4 (Catalyst).

STATUS: COMPLETE
