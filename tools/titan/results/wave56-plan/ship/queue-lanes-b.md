# Queue from seven lane notes, wave 56 (converter-values, clip-path, transforms, abspos-size, margin-collapse, roots-floats, tables)

Sources: `tools/titan/results/wave56-{converter-values,clip-path,transforms,abspos-size,margin-collapse,roots-floats,tables}/_note.md`.
Scores are from the reviewed run `wave56-probe`. The repairs 39bb8618..d340c49d landed after it, so cells of lists, vertical text and columns may have moved since.
Every cause was read in the code at 1a670f2e unless the entry says "not traced". P = pass, f = fail. "False pass" = the number passes, the picture is wrong.
Order: most promising first (small and certain, then large and valuable, then small remainders). "Updates" names the BACKLOG row an entry replaces.

## A. Small, cause known

### 1. Nested `<p>` with its own font size gets a 16px margin instead of 1em (iOS, Android)
- Wrong: the inner box sits 16px too high. wave56-probe CSS2/cascade/inherit-computed-002 ios f 0.6866, android f 0.6853 (web P 1). Both borders are now right (31b3446e), so this should be the last fault there.
- Cause: the UA margin of a nested block is taken from the 16px table. `UABlockMargin.childBlockEdges` (Swift) has an `ownFontSizePx` parameter that every caller leaves nil; `uaChildBlockEdges` in Compose `ComponentRenderer.blockCollapsePlanFor` has no font input. Only roots use `UABlockMarginFontBasis` / `UaBlockMarginFontBasis`.
- Fix: pass the child's own computed font size into both calls (Swift callers: `MarginCollapsePlanner`, `NestedHoistChain`).
- Risk: any nested p, h1-h6, ul or pre with its own font size moves. Known second carrier: css-counter-styles/counter-style-at-rule/disclosure-styles (fails on both). List all carriers first.
- Pointers: `runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/spacing/UABlockChildMargin.swift`, `runtimes/compose/src/main/java/com/styleconverter/runtime/spacing/UaBlockMarginFontBasis.kt`. New; no BACKLOG row.

### 2. A container sized in `ch` is an unknown block for its absolute child (Android)
- Wrong: mostly red; the green box covers 51x20 of a 101x101 square. wave56-probe css-values/ch-unit-001 android P 0.9742, a false pass. iOS P 0.9769 is right.
- Cause: `DynamicValueResolver.childContainingBlock` publishes only resolved px and percentages. `Height: 10ch` gives no height, so `AbsposInsetStretch.resolve` does not stretch.
- Fix: resolve `ch` with the existing `ChUnitMetrics` before publishing the block. Android only.
- Risk: low; it touches containers whose own size is in `ch`.
- Pointers: `runtimes/compose/src/main/java/com/styleconverter/runtime/core/variables/DynamicValueResolver.kt`. New.

### 3. Stretched absolute box ignores `max-height` through its aspect ratio (iOS, Android)
- Wrong: green 200x100 instead of 100x100. wave56-probe css-sizing/aspect-ratio/abspos-021 android P 0.9527, ios P 0.9534, both false passes (web is right).
- Cause: `AbsposInsetStretch.resolve` has no max-height input. The arithmetic exists in `AbsposRatioShrinkToFit.resolve`, but its `inject` stops when an inset pair is present.
- Fix: apply the transferred maximum in the stretch path, both twins.
- Risk: low; needs ratio + inset pair + max on the other axis.
- Pointers: `runtimes/{compose,swiftui}` files `AbsposInsetStretch`, `AbsposRatioShrinkToFit` under `layout/position/`. New.

### 4. `circle(<percent>)` uses the shorter side on iOS
- Wrong: circles too small on non-square boxes. wave56-probe css-transforms/css-scale-of-clip-path ios P 0.9793 against android P 0.9999. Painted height in the capture: iOS 198px, Android 204, web 206; the box is 620x671 at scale .25, so radius 310 against 323 explains it.
- Cause: `CircleClip` in `ClipShapes.swift` returns `min(width, height) * radius`; css-shapes says sqrt((w²+h²)/2). Compose `ClipRadialShapes` already does this.
- Risk: square boxes do not change. The fixture `ClipPath_Circle_AtCorner` changes on iOS, so refresh a committed baseline on purpose if one covers it.
- Pointers: `runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/effects/clip/ClipShapes.swift`, `fixtures/properties/effects/clip-path-basic-shapes.json`. New.

### 5. Margined inline-block roots with `vertical-align: top` stack in one column (iOS, Android)
- Wrong: the reference has two boxes per line; natives have one, so the canvas is 1036px high instead of 844. wave56-probe css-position/position-absolute-semi-replaced-stretch-input android f 0.4701, ios f 0.4703; css-position/position-absolute-semi-replaced-stretch-other android f 0.4686, ios f 0.4782 (web P 1 / P 0.9965).
- Cause: `InlineBlockAtom.rootBox`, rule B8: a root with margins and a `vertical-align` other than baseline is refused, because the packer only knows baseline rows. These two tests are the only documents in the run with that shape.
- Fix: a `top` row in the packer (row height = tallest margin box, boxes at the row top), both twins. This is the larger share of the score; do it before entry 6.
- Risk: css-cascade/scope-pseudo-element is let in today without margins and with `top`; keep it unchanged or judge it separately.
- Pointers: `runtimes/compose/src/main/java/com/styleconverter/runtime/layout/InlineBlockAtom.kt` and the Swift twin. The lane note did not know why the roots stack; this is the reason. BACKLOG only names these tests for other faults.

### 6. Form controls other than buttons do not stretch; submit and reset have no default label (iOS, Android)
- Wrong: same two tests as entry 5: colour, text, file, range, select, textarea, progress and meter keep their natural size; submit and reset without `value` are blank.
- Cause: `UAButtonStretch.usedBox` accepts only `Kind.BUTTON`. `UAWidgetsResolve` uses `value.orEmpty()`; its comment that the defaults do not matter for the corpus is wrong for stretch-input.
- Risk: medium; every control kind has its own painter. The lane's hand edit gained almost no score without entry 5.
- Pointers: `UAButtonStretch`, `UAWidgetsResolve` under `widgets/` in both runtimes; `tools/titan/results/wave56-abspos-size/_note.md`.

### 7. Grid: `justify-self: safe end` is dropped, and a vertical item keeps the horizontal axes (iOS, Android)
- Wrong: box 1 is 7px too far left; box 3 overflows right instead of left. wave56-probe css-grid/abspos/grid-abspos-staticpos-align-self-safe-001 android P 0.9853, ios P 0.9853, false passes (web P 1).
- Cause: `JustifySelfPropertyParser` emits `{"type":"raw","value":"safe end"}`. Compose `ItemPlacementExtractor.justifySelf` reads that as AUTO and `GridRenderer.absposStaticSpecs` hard-codes `safe = false` on the inline axis. iOS `AbsposStaticAlignment.resolveSelf` reads a typed keyword or a `Generic`, not the typed raw. Neither side reads the writing mode of boxes 1 and 3.
- Fix: read the raw value on both natives, then swap the axes for vertical boxes.
- Risk: raw `justify-self` also occurs in css-anchor-position/anchor-center-safe (android P 0.9534, close to the floor) and css-flexbox flex-abspos-staticpos-justify-self-001 (passes). Watch both.
- Updates BACKLOG 0(j′), whose scores are old.

### 8. `flow-root list-item` paints no marker (iOS, Android)
- Wrong: all five bullets missing. wave56-probe css-display/display-flow-root-list-item-001 android P 0.9844, ios P 0.9831, false passes.
- Cause: `ListItemMarkerGate` compares with LIST_ITEM only; a TODO there says so. `ListMarkerLinePlacement` already knows the value (ae9c294b).
- Risk: an `<li>` with this value currently loses its marker; no test has that. The picture is only right together with entry 10 (overhang).
- Pointers: `runtimes/compose/src/main/java/com/styleconverter/runtime/lists/ListItemMarkerGate.kt` and twin.

### 9. `right` / `bottom` alone on an absolute child of a column flex container (Android; partly iOS)
- Wrong: half the green square. wave56-probe css-flexbox/alignment/flex-align-baseline-column-rtl-direction android P 0.9709 (iOS P 0.9992, fixed this wave). flex-align-baseline-column-vert-lr-rtl-wrap-reverse and -vert-rl-rtl-wrap-reverse android P 0.9713, ios P 0.9721: vert-lr measured as a half square on both natives. All false passes.
- Cause: on Android `FlexRowEndInset.endEdgePx` handles rows with one child only; other shapes stay at the start edge and log `Right[flex-row-start-anchored]`. The two vertical tests on iOS: not traced.
- Risk: low; three tests carry it.
- Pointers: `runtimes/compose/src/main/java/com/styleconverter/runtime/layout/position/FlexRowEndInset.kt`.

## B. Larger, worth a lane

### 10. Floated roots: what the float row still leaves out (iOS, Android)
- Wrong:
  - A float followed by an in-flow root that must sit beside it. wave56-probe css-contain/contain-content-001 ios f 0.8908, android f 0.8898 (web P 1): the orange box is under the blue float instead of to its right.
  - A float hanging out of one root into the next. wave56-probe css-display/display-flow-root-001 android P 0.9898, ios P 0.9884 (false passes): the grey box is drawn full width, 20px too far left. Same in display-flow-root-list-item-001. iOS also draws the outer border over the float.
  - Floated `<table>` roots: see entry 11.
- Cause: `RootFloatForest` rows accept only untagged or `div` roots with a definite size (`hasOwnSize`), only left floats, no percentages, no `clear` on a member. In-flow roots always start below the row. `FloatAvoidPlan.shape` works inside one container and refuses boxes with margins.
- Fix: carry the float's remaining rectangle to the next root and let a root that starts a new formatting context (`contain: content`, `flow-root`) use it.
- Risk: medium. Nine documents have a float root followed by an in-flow root; css2 floats-clear clear-after-top-margin and adjoining-float-nested-forced-clearance-004 pass and must not move. css-counter-styles name-case-sensitivity (web f 0.9593, ios f 0.9354, android f 0.9364) has two other recorded faults.
- Pointers: `RootFloatForest`, `FloatAvoidPlan` under `layout/` in both runtimes; 30314519, 0678c67d.

### 11. Tables: spans and border conflicts (iOS, Android)
- Wrong:
  - wave56-probe css-tables/border-conflict-resolution android f 0.8391, ios f 0.8539 (web P 1). Android: cells two, three and four missing, one cell stretched. iOS: losing borders drawn, cells only as wide as their text.
  - wave56-probe CSS2/borders/border-conflict-style-107 android f 0.3124, ios f 0.623 (web P 0.999). Reference: one 200px green square. Natives: a tall stack (1254 and 1654px high, reference 600).
  - False passes: css-tables/colspan-004 android P 0.9873, ios P 0.9847 (square 105 / 110px wide, not 100).
- Cause: `colspan` / `rowspan` arrive in `meta.attrs` since 3615244e, but no native code reads them; the decoders only list the names. `CollapsedTableGeometry` works only if all cells share one border and neither table nor rows have one; the conflict rules (CSS 2.1 17.6.2.1) are not modelled.
- Fix, in this order: read the spans; resolve conflicts per edge, including col, colgroup and row groups; then for -107 let floated tables share a row (`RootFloatForest`) and size tables to content on Android.
- Risk: high for the table path. border-collapse-rowspan-cell (android P 0.9951, ios P 0.9985) and collapsed-border-color-change-with-compositing (android P 0.9822, ios P 0.986) pass today. Three documents carry spans. -107 needs all parts before it can pass.
- Updates the border-conflict-style-107 text in ranked item 1. Pointers: 2e63d545, `tools/titan/results/wave56-tables/_note.md`.

### 12. Absolute children of vertical boxes land in the wrong corner (iOS, Android)
- Wrong: the pink mark and orange box are in the wrong corner in many of the small boxes. wave56-probe css-writing-modes/abs-pos-border-offset-001 ios f 0.9063, android f 0.906; css-writing-modes/abs-pos-border-offset-002 ios f 0.8368, android f 0.8395 (web P 1).
- Cause: the static position is computed for horizontal text only. The other half, the rows of floated boxes, was fixed by 30314519 (iOS and Android were near .45 / .34).
- Fix: map the static position through the container's writing mode and direction. Count correct boxes per test; do not judge by the score alone.
- Risk: medium; only vertical containers.
- Updates BACKLOG 0(j).

### 13. Vertical tables are laid out as horizontal ones (iOS, Android)
- Wrong: rows run down instead of across. wave56-probe css-tables/baseline-vertical ios f 0.6933, android f 0.7469; collapsed-border-vertical-rtl-overflow ios f 0.8732, android f 0.8549; collapsed-border-sideways-rl-rtl-overflow the same scores; collapsed-border-vertical-lr-rtl-overflow ios f 0.8675, android f 0.8578 (web P 1 on all).
- Cause: the table path does not read the table's `WritingMode`. Seen in the pictures; exact place not traced.
- Fix: swap the row and cell axes, then the collapsed overlap. The three overflow tests also need unequal borders (entry 11).
- Risk: medium. td-different-subpixel-padding-in-same-row-vertical-rl passes (android P 0.9609, ios P 0.9638).

### 14. Colours with a `none` component (all platforms)
- Wrong: bars 2 and 3 blank, bar 1 without its middle stop, others with a wrong hue. wave56-probe css-images/gradient/gradient-none-interpolation web f 0.8199, ios f 0.8175, android f 0.8177.
- Cause: `color(srgb none .5 .5)` leaves the converter as a raw string without a colour; elsewhere `ColorParser` turns `none` into 0, so the information is lost.
- Fix: a wire form for missing components, then split such a stop in two so each side takes its neighbour's value.
- Risk: a wire change on three platforms for one scored test. Updates ranked item 5(b) (scores there are old).

### 15. `background-attachment: local` is treated as `scroll` (iOS, Android)
- Wrong: the whole red square shows. wave56-probe css-backgrounds/background-attachment-350 android f 0.9535, ios f 0.9543 (web P 0.9987).
- Cause: no native code places the image against the scrollable content; `RootBackgroundPropagation` treats LOCAL like scroll in both runtimes.
- Risk: 18 documents carry it, 16 of them unscored. 3c0f9724 moves attachment-local-positioning-2/-3/-4 about 3px away from the reference until this exists. background-attachment-local-hidden passes.

### 16. Percentage-height scroller in a table cell (iOS, Android)
- Wrong: 200px tall instead of 100. wave56-probe css-tables/height-distribution/percentage-sizing-of-table-cell-007 android P 0.9558, ios P 0.9558, false passes.
- Cause: `height: 100%; min-height: 100px; overflow-y: scroll` in a `td` grows to its content. The content of a scroller should not raise the row height. Place in the code not traced.
- Risk: one document has this shape.

### 17. Fixed table height is not shared among the rows (iOS, Android)
- Wrong: large blue block under two thin rows. wave56-probe css-contain/contain-content-004 android f 0.8344, ios f 0.8263 (web P 0.9985). iOS also puts the second column and PASS outside the table.
- Cause: extra table height goes to the table background, not to the rows. On iOS the column fault is separate and not traced.
- Updates the contain-content-004 lines in BACKLOG: the red strip on iOS is gone.

## C. Needs a device comparison before any code

### 18. Boxes with only absolute children, and children taller than their parent (Android)
- `OutOfFlowOnlyBox.collapses` gives an empty relative box zero height only when it has a transform. The lane counted 27 other scored tests with the shape. Following boxes would move up.
- `ZeroHeightOverflow` acts at exactly 0px (text-only boxes added by 39bb8618). A parent merely shorter than its child is still clamped: 98 documents, about 75 passing cells.
- No failing cell is known for either; measure first. Pointers: `tools/titan/results/wave56-transforms/_note.md`, `tools/titan/results/wave56-abspos-size/_note.md`.

### 19. Backdrop filter: percentage `translate` is held back (iOS, Android)
- `TranslatePercent` skips boxes with `backdrop-filter` (it logs `Transform[translate-percent-under-backdrop]`), because the backdrop crop uses the capture canvas rather than the page. The lane's iOS replay of filter-effects/backdrop-filter-image-size-filter-size-mismatch fell from .984 to .9732 without the hold.
- Fix the crop in `BackdropSampleGeometry` first, then remove the hold.

### 20. Empty child disables margin collapse for its whole container (iOS, Android)
- Rule B9 ("self-collapsing child") drops the plan. wave56-probe css-tables/anonymous-table-cell-margin-collapsing ios P 0.9703: green 150px tall, not 100. Android P 0.9955 has the right size but a 1px black line around it.
- Fix: collapse through empty blocks. Risk: every container with an empty child that has margins.
- Pointer: `ComponentRenderer.blockCollapsePlanFor`.

## D. Small remainders without a failing cell

### 21. Backgrounds
- A gradient on a bordered box with no declared origin still starts at the border box: `BackgroundOriginBoxes.forLayer` skips non-images. 12 documents; almost all pass, so there is risk and no gain.
- Compose `ColorApplier`, branch for `background-blend-mode`: ignores origin, size, position and repeat, and skips image layers. No corpus document has the property. Image layers also ignore `background-clip`.

### 22. Converter values still unread
- `rem` border widths become 0: `BorderWidthContext.settle` handles only em. Carriers: `fixtures/properties/borders/border-widths.json`, `fixtures/fidelity/pairwise/pairs-02.json`.
- Three-value `background-position` stays raw; `background-size: auto X%` and mixed px/percent pairs are not read; `hyphenate-limit-chars: 6 2 auto` reads as `6 2`. No scored carrier known.

### 23. `hyphenate-limit-chars` is not applied on natives
- wave56-probe css-text/hyphens/hyphenate-limit-chars-001 android f 0.8581, ios f 0.8926 (web P 1 since this wave). The property is only registered (`TextExtractor`; `UnsupportedSpacingExtractor`). One test; needs own line breaking. This one does fail; it is here because it is one test for real work.

### 24. Clip-path
- Compose `ClipPathExtractor.extractShape` has no `rect` case, so `clip-path: rect()` does not clip on Android. No corpus document; the fixture `ClipPath_Rect` has it.
- Web `resolveCornerRadii` gives up when the box has padding, borders, min/max or non-px sizes. No cell.

### 25. Tables
- iOS `CollapsedTableGeometry.childBoxes` skips the half-border rule for a root or out-of-flow table, and drops the vertical overlap when a row has a height; Compose does neither.
- `TableRowBoxes.paint` also colours the border-spacing gaps and only logs a row's `background-image`.
- `AnonymousTableFixup` leaves loose table parts mixed with other content alone.
- Android collapsed-border-positioned-tr-td (P 0.9866) is about 1px too wide.

### 26. Margins and transforms
- iOS `UABlockMargin.composedRootHoistBand` does not pass the vertical-flow flag to `MarginCollapse.containerPlan`. No visible effect today.
- The containment rule in `BlockMarginCollapse.hoistGates` / `MarginCollapse.hoistAllowed` also runs outside capture mode, and no picture covers it. Add a fixture.
- iOS: `margin: auto` on the cross axis of a flex item was reported as not centring, on an edited input only. Reproduce before staffing.
- iOS logs and skips `perspective()` before `matrix()`. No corpus document.

### 27. Wrong pictures seen on this wave's carriers, causes not traced
Likely owned by text, list or paint lanes; merge with their entries.
- css-text-decor/text-decoration-propagation-04 android P 0.9862, ios P 0.9875: inherited underline, overline and line-through missing on several words. False passes.
- css-cascade/scope-pseudo-element ios P 0.9767: the "A" and "B" boxes are missing. Web P 0.9741: they sit on their own lines.
- CSS2/abspos/static-inside-inline-002 android P 0.9589, ios P 0.9593, web P 0.9601: green about 100px too high, whole red square visible. False pass on all three.
- css-text/hyphens/hyphenate-character-002 android P 0.9503: hyphens shown that must not be.
- filter-effects/backdrop-filter-fixed-clip android f 0.9726, ios f 0.9733: inner square dull pink, not pale cyan.
- CSS2/css21-errata/s-11-1-1b-001 web P 0.997, CSS2/css21-errata/s-11-1-1b-008 web P 0.997, CSS2/css21-errata/s-11-1-1b-009 web P 0.9963: a 5px red strip above the black box. css-display/display-contents-td-001 web P 0.9701: PASS stacked one letter per line.

## Dropped: in the notes, no longer true
- "IRDecodeSeamTests and the FloatAvoidPlan census read a deleted run": fixed by 0baf48b0 (`tools/titan/corpus-run-of-record.txt`).
- "ZeroHeightOverflow does not cover boxes with only 0px text": done in 39bb8618.
- "ch-unit-001 improves on Android but fails": it now passes with a wrong picture; see entry 2.
- "The wide absolute box in css-scale-of-clip-path may come out empty on Android": it did not (android P 0.9999).
- "Android baseline-empty-cell-001 and border-collapse-rowspan-cell may fall": they pass (0.9966, 0.9951).
- "Web all-prop-001 may go either way": it rose from .9689 to .9822; both natives are unchanged.
- "The row half of abs-pos-border-offset": done in 30314519; entry 12 is the rest.
