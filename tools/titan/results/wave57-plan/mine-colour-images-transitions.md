# Mining report: colour, images, transitions

Read-only study. Run measured: `wave56-final`. "Simulated" means: the corrected region was painted into a
copy of the capture and scored with the repo's own `diffWebVsRef` plus its three vetoes (presence, colour,
coverage ratio). A simulated score says what a right picture would score, not that the fix will produce it.
No code was run on a device or in a browser.

## Summary

| item | verdict | size | failing cells that could turn | false passes made right |
|---|---|---|---|---|
| 57.43 `none` colour component in gradients | take | medium | 3 | 0 |
| 57.45 gradients made by a script | take | medium | 3 | 2 |
| 57.49a `zoom` on the body (new, cheap) | take | small | 3 | 0 |
| 57.6 hidden snapshots still painted | take | small to medium | 0 | 10 |
| 57.8 Oklab default for modern colours | take | small | 0 | 6 |
| 57.51a closed shadow roots | take | small | 0 | 3 |
| 57.53a gradient starts at the border box | take | small | 0 | 2 |
| 57.15 circle percentage on iOS | take | small | 0 | 1 |
| 57.51c inline box cut on Android | take | small | 0 | 1 |
| 57.48 `background-attachment: local` | take-part | medium | 2 | 0 |
| 57.28 `view-transition-name: auto` | take-part (trial first) | medium | 9, unlikely | 0 |
| 57.33 reference window | decision for the user | small + calibration | 6, only if decided | 0 |
| 57.53b converter line | take-part | small | 0 | 0 |
| 57.53c clip path line | take-part | small | 0 | 0 |
| 57.49b the other backdrop pages | skip | large | - | - |
| 57.51b page after a view transition | skip | large | 0 | 2 natives; web is an instrument matter |

Corrections to the queue text, most important first:

- 57.45: the gradient is not "unrecorded". It is recorded, then deleted.
- 57.43: no wire change is needed.
- 57.51b: the web picture is right and the reference is distorted by our own frame.
- 57.33: the frame's `min-height: 100vh` is what makes the page grow. The absolute root alone does not.
- 57.15: the fixture that changes is `ClipPath_Circle_AtCenter`, not `ClipPath_Circle_AtCorner`.
- 57.6: the two animating-new-content pages have a second fault (wrong colours) and, on Android, a third.
- 57.49: clip-radius-zoom is a one-place extraction fault, not a layout gap.

One warning for whoever reads scores here: pure red and `green` have nearly the same luminance, so a red
patch inside a green square costs almost nothing. `css-break/background-image-005` passes at .9973 on both
natives with about half the square red. Open the pictures.

---

## 57.6 Hidden snapshots of a view transition are still painted — TAKE

**Picture.** content-with-transform-old-image / -new-image: a stray 10 px grey square at (16,116) that the
reference does not have; all else right. animating-new-content and -subset: the same grey square, AND the
target is blue with a green child where the reference shows grey on grey; on Android the child's text is also
shifted up and cut.

**Cause (confirmed).** `planViewTransitionBake` in `tools/titan/view-transition-bake.mjs` gives up on these
pages (`non-uniform-snapshot target/...`), and `driveViewTransitionBake` then returns the ordinary page. That
page knows nothing of the pseudo-element rules, so an element whose snapshots are all hidden is painted.
`leafPainted(group, leaf)` (same file, line 644) already answers the question. The wrong colours are the
script's change made after the transition is ready: `deliverSettledPage` in
`tools/titan/settled-page-extract.mjs` only runs when the transition is no longer active.

**Fix.** On a give-up of this kind while the transition is active, take every live element whose computed
`view-transition-name` has a group and no painted leaf, set `visibility: hidden` on it in the live page, and
hand that page to `deliverSettledPage`. No name-to-component table is needed.
Deliver only when every painted leaf is a `new` one (the live page is what `new` shows), or when the settled
page, before hiding, equals the fixture. `break-inside-avoid-child` paints an `old` leaf and changed its DOM,
so it must stay as it is.

**Files.** `tools/titan/view-transition-bake.mjs`, `tools/titan/settled-page-extract.mjs`, their tests.

**Reach.** The give-ups of this kind are about a dozen pages. Those with a hidden group are the 4 pages above
(12 cells, all pass) plus element-with-overflow and far-away-capture (both fail and stay failing). The four
fractional-box-with-* pages must stay byte-identical. Pages that never drop `reftest-wait` (hit-test-*) are
not touched. No passing cell of the reach is within .01 of the line: the lowest is
animating-new-content android .9643.

**Cells.** No failing cell turns. False passes made right: 10 (content-with-transform ×2 on three platforms;
animating ×2 on web and iOS). Simulated: content-with-transform 1.0 / .9997 / .9997; animating-new-content web
.9984, iOS .9985, Android .9784. The two Android animating cells keep the wrong text.

**Risk.** Low to medium. A wrongly hidden element would blank a passing page, so the test must pin the four
fractional-box pages and break-inside-avoid-child as unchanged.

**Tests.** A pin per rule: hidden group hides the element; painted `new` does not; painted `old` with a
changed DOM refuses. Byte comparison of all css-view-transitions documents before and after.

---

## 57.8 Modern colours interpolate in sRGB by default — TAKE

**Picture.** Rows 3 and 4 of analogous-missing-components-004 and the bar of
css-color-4-colors-default-to-oklab: dark and muddy in the middle where the reference is bright.

**Cause (confirmed).** `GradientValueParsers.interpolationMethodOf` answers null without an `in` clause, and
the three gradient parsers in `BackgroundImagePropertyParser.kt` (linear, radial, conic) pass that null on.
Every runtime reads null as sRGB. css-images-4 says Oklab as soon as one stop is not a legacy colour.

**Fix.** In a helper shared by the three parsers: no `in` clause and at least one stop in a non-legacy syntax
(lab, lch, oklab, oklch, color(), color-mix(), or rgb()/hsl()/hwb() holding `none`) gives `in oklab`. Look at
the raw stop text, because `none` has become 0 later on. No wire change; masks inherit it.

**Files.** `GradientValueParsers.kt`, `BackgroundImagePropertyParser.kt`, converter tests.

**Reach.** Exactly 2 scored tests, 6 cells, all passing (.9711 to .9926). No fixture, baseline or conformance
golden has such a gradient without an `in` clause. Some converter tests use `color-mix(in srgb, ...)` stops
without a clause (BackgroundImagePropertyParserTest near lines 285, 349, 508; GradientPrefixGuardSoundnessTest
259) and may need a corrected expectation.

**Cells.** None turns. 6 false passes made right. Simulated for 004: .9867 / .9838 / .9803.

**Risk.** Low. Overlaps 57.43 in the same file; build both together.

---

## 57.15 Percentage circle radius on iOS — TAKE

**Picture.** css-scale-of-clip-path: iOS discs are slightly too small (radius 77.5 against 80.75 px).

**Cause (confirmed).** `CircleClip.path` in the Swift `ClipShapes.swift`, line 140, uses
`min(width, height) * radius`. css-shapes-1 uses `sqrt(w² + h²) / sqrt(2)`. Compose
(`ClipRadialShapes.resolveCircleRadius`) already does.

**Fix.** One line, same formula.

**Reach.** Scored documents with a percentage circle: css-scale-of-clip-path (iOS P .9793, becomes about
.9999), clip-path-filter-radius-clips (100×10 box, all P 1; Android already has the spec radius and scores 1),
clip-path-circle-002 and -003 (square boxes, no change). Fixtures: `ClipPath_Circle_AtCenter` (160×120, 48 to
56.6 px) changes; `ClipPath_Circle` in visual-test is 100×100 and does not, so its committed baseline holds.
Other percentage circles to look at: visual-test-controls, layout/offset-path, shapes/longtail,
effects/clip-path-ref-and-box, the pairwise files.

**Cells.** 1 false pass made right. **Risk.** Very low. **Test.** 160×120 at 40% gives 56.57.

---

## 57.28 `view-transition-name: auto` — TAKE-PART: run the trial, build only if it succeeds

**Picture.** The reference is a purple page with a green and a yellow square side by side, half way through
their move. Ours is a white page with green above yellow (the shadow page lacks the yellow one).

**Cause (partly confirmed).** The extract log says `transition-not-frozen (active: true -> false)`. Our bake
browser does not know the `auto` name, so nothing is captured and the transition ends at once. Two more
give-ups wait behind it: the `generated-names` guard in `planViewTransitionBake`, and `root-not-captured`,
because these pages set `:root { view-transition-name: none }`. The shadow page also needs its shadow tree
read (`[shadow: declined — view-transition]`).

**The trial, to run when the machine is free (about ten minutes, throwaway script outside the tree).**
1. Launch puppeteer with the bake's own `BROWSER_LAUNCH_ARGS` plus
   `--enable-blink-features=CSSViewTransitionAutoName`; viewport 358×568, scale 1.
2. As `openFrozenPage` does, inject `REFTEST_WAIT_SHIM` and the canvas frame before the document loads.
3. Open css-view-transitions/auto-name.html, auto-name-from-id.html and auto-name-from-id-shadow.html, and
   wait until the root drops `reftest-wait`.
4. Print, for each:
   - `CSS.supports('view-transition-name', 'auto')`;
   - `document.documentElement.matches(':active-view-transition')`, twice, 100 ms apart;
   - the computed `viewTransitionName` of every `.item`;
   - `document.getAnimations().map(a => a.effect.pseudoElement)`;
   - for every group name found there, `getComputedStyle(document.documentElement,
     '::view-transition-group(NAME)')` width, height and transform;
   - a screenshot.
5. Repeat once without the flag as a control.

Success is all of: the picture is purple with two squares; the group names can be listed; each gives
100px × 100px and a transform half way. If the picture is right but names cannot be read, drop the item:
wave 41 met that wall with `match-element`. If the flag changes nothing in the picture, drop it too.

**Fix if it succeeds.** The flag on the bake browser only, never on the reference capture. Accept the browser's
generated names when they are readable. Allow a bake without a root group when `::view-transition` paints an
opaque background.

**Reach.** 3 tests, 9 failing cells. The flag must be shown to leave every other baked document
byte-identical (it is one browser for all bakes).

**Cells.** Simulated from the boxes: 1.0. Probability .25 for auto-name and auto-name-from-id, .12 for the
shadow page. **Risk.** Low, provided the byte comparison is made.

---

## 57.33 The reference window grows with the page — a decision, not lane work

**Picture.** position-absolute-root-element-flex and -grid: our dashed box ends at y 543, the reference's at
578, on a picture 635 px high instead of 600.

**Cause (traced further than the queue).** Our capture is right. The root is absolute, 488 px high (568 minus
its 70 and 10 offsets). The frame we inject gives the body `min-height: 100vh` = 568, so the body sticks out
to 35 + 568 = 603. `capture-browser-ref.mjs` measures 603, enlarges the window to 603 and lays the page out
again, and the root grows with it.
The same rule overrides an author's `body { height: 500px }`. That is the 11 px error in
element-stops-grouping-after-animation (57.51b).

**Options and what they cost.**

| option | gains | what moves | cost |
|---|---|---|---|
| A. leave it | none | nothing | 6 cells stay unwinnable |
| B. never lay out again after measuring | simulated .9872 / .9842 / .9839 | 64 references are taller than 600 px; 5 of them depend on the window height | background-attachment-fixed-inside-transform-1 (P 1 / 1 / .9643) and cross-fade-target-alpha (P .998 / .996 / .9957) could move, wrongly |
| C. no `min-height` when the root is absolutely positioned | simulated .9864 / .9833 / .9829 | one shared reference file | smallest |
| C+. also when the author gives the body a height | as C, and 57.51b becomes honest | plus the two element-(stops|is)-grouping references | the bake page uses the same frame and must change with it |

Any option but A needs a new `CANVAS_REV`, with the unmoved references cloned and byte-checked, its own
calibration step, and its gains reported apart from rendering gains. position-fixed-root-element-* pass and do
not move under C.
Recommendation if the user wants it: C+. Six cells, probability .9 once decided.

element-with-overflow is not solved by any option. Its reference draws at an 8 px body margin that neither
page declares, and shows a second pair of boxes. It needs both a bake and a margin rule. Leave it.

---

## 57.43 A `none` colour component in a gradient — TAKE

**Picture.** gradient-none-interpolation: rows 2 and 3 blank, row 1 without its middle colour, rows 4 and 5
the wrong hue, row 7 green to yellow where it should be solid yellow.

**Cause (confirmed).** Two parts, both in the converter. `ColorParser.colorFunctionRegex` (line 97) does not
accept `none`, so `color(srgb none ...)` gets no colour at all. `parseRgbValue`, `parseHslValue`,
`parseHslHue`, `parseLabValue` and `parseScaledComponent` read `none` as 0.

**Fix.** Resolve it in the converter; no wire change. When the raw stop says `none` and the interpolation
space is the same or analogous, take the component from the neighbouring stop (css-color-4 §12.2). A middle
stop whose two sides want different values becomes two stops at one position. Both sides `none` gives 0. When
positions are automatic, compute them first; if positions mix units so that they cannot be computed, keep 0.
Make `color()` accept `none`.

**Files.** A new small file beside `GradientValueParsers.kt`, `BackgroundImagePropertyParser.kt`,
`ColorParser.kt`, tests.

**Reach.** 3 scored tests hold `none` in a colour: this one, analogous-001 (P .9999 / .9997 / .9999, hsl `none`
under `in srgb`, which is NOT analogous and must stay byte-identical) and analogous-004 (57.8).

**Cells.** gradient-none-interpolation web .85, iOS .8, Android .8. Simulated .996 when all rows are right, and
still .9587 / .9549 / .9548 if only the RGB rows are. So a partly right build may pass by a hair: look at the
rows, not at the score.

**Risk.** Low outside gradients. Tests: each row of the page as a parser test; analogous-001 pinned.

---

## 57.45 Gradients made by a script — TAKE

**Picture.** gradient-eval-predefined-color-spaces: a blank page; the reference shows six 100×50 swatches.

**Cause (corrected).** The page's serialized style attribute does carry the gradient. Then
`overlayComputedOnComponent` in `tools/titan/post-load-extract.mjs` deletes the `background` shorthand because
it conflicts with the computed colour (`SHORTHAND_CONFLICTS`, line 437) and writes back `background-color`
only.

**Fix, three steps, all needed for honest pictures.**
1. Extractor: before deleting a `background` shorthand that holds a pure gradient, keep the computed
   `background-image`.
2. Converter: resolve a stop written as `calc(<one length>)`, e.g. `calc(-1e+08px)` (extend
   `DegenerateCalcRewriter`). `LengthParser` already reads exponents.
3. Natives: `GradientInterpolation.spaceFor` does not know display-p3, display-p3-linear, a98-rgb,
   prophoto-rgb and rec2020 and falls back to sRGB. Add the transfer functions and matrices in
   `GradientColorMath` on both sides.

Step 3 matters: with steps 1 and 2 only, four or five native swatches would be the wrong olive and the page
would still score .9911, a new false pass.
Expected swatches: (128,128,0) (188,188,0) (180,150,26) (200,128,0) (196,169,5) (197,160,16).

**Reach.** 287 scored tests go through this overlay; this is the only one that loses a gradient this way. Step
3 also reaches display-p3-linear-gradient on the natives (P .9904 / .9906), whose bars are wrong today.

**Cells.** web .85, iOS .75, Android .75. 2 false passes made right. Simulated 1.0.

**Risk.** Low to medium: the Swift and Kotlin colour code must stay twins; huge stop positions (±1e8 px) must
not break the native ramps. Tests: the six colours above on both natives; a post-load test that the image
survives.

---

## 57.48 `background-attachment: local` — TAKE-PART (only if a native background lane has room)

**Picture.** background-attachment-350: both natives show a red 100×100 square; the reference shows only the
sentence. Web is right.

**Cause (confirmed by reading).** A `local` image is placed against the whole scrollable content, not the
visible box. Neither native does that. Swift `BackgroundAttachmentApplier` does nothing and
`BackgroundImageApplier` never asks; Compose `ColorExtractor` reads LOCAL and `ColorApplier` ignores it. Here
the content is two 100 px lines in a 100 px box, so `bottom right` lies below the visible part.

**Fix.** For a `local` layer on a box whose overflow is not visible, use the measured content size (never
smaller than the box) as the positioning area, and clip to the box. The content size is known only after
layout; no existing helper offers it, so each native needs a small measuring hook around the content.

**Files.** Compose `color/ColorApplier.kt`, `color/BackgroundOriginBox.kt` and the content measuring point in
the renderer; Swift `BackgroundImageApplier.swift`, `BackgroundAttachmentExtractor.swift`, `StyleBuilder.swift`.

**Reach.** 5 documents in the run carry `local`; 2 are scored: this one and background-attachment-local-hidden
(P 1 / .9973 / .9938, colour only, so its path must not change).

**Cells.** iOS .45, Android .45. Simulated .998 and .9972. The chance is lowered because the hook is new on
both sides and the natives' text height must exceed the box for the image to leave it.

**Risk.** Medium for two cells. Condition the hook on `local` plus an image, so nothing else is measured.

---

## 57.49 Backdrop-filter pages

### 57.49a clip-radius-zoom: `zoom` on the body is lost — TAKE

**Picture.** All three platforms draw two tiny black pills in the top left corner; the reference draws them five
times larger.

**Cause (confirmed).** The page says `body { zoom: 5 }`. On the wire the body is a component of its own and its
children are its siblings, so the zoom sits on an empty box. `ROOT_INHERITED_TRIGGER_PROPS` in
`tools/titan/extract-fixture.mjs` copies inherited properties to the children; `zoom` is not inherited, but its
effect multiplies through descendants (css-viewport-1), so the same copy is needed.

**Fix.** Beside `rootInheritedBakeProps`, multiply a body (or html) `zoom` into each top-level child's own
`zoom` (absent = 1). All three runtimes already draw `zoom` on an element.

**Files.** `tools/titan/extract-fixture.mjs` and its tests.

**Reach.** 5 pages in the run use `zoom`; only 2 put it on the body or html: this one, and
backdrop-filter-clip-rect-zoom, which is not scored. The three passing zoom pages (anchor-css-zoom,
clip-path-path-with-zoom, its interpolation twin, all P 1) put it on elements and do not change.

**Cells.** web .85, iOS .6, Android .6. Simulated by enlarging our own captures five times: .9868 / .9861 /
.9861, so the natives' different dash rhythm is affordable. If a native moved the second pill by 5 px instead
of 25, it would still score .965. The unknown is the native backdrop filter inside a zoomed box (Compose
`BackdropModifier` samples from `positionInWindow`, Swift from the canvas coordinate space); the backdrop here
is plain white, which helps.

**Risk.** Very low.

### 57.49b the other pages — SKIP

| page | what is wrong | why skip |
|---|---|---|
| border-radius-change (iOS .6637, Android .6397) | second heading and the pill 100 px too low; pill drawn as one rounded box over two lines | two faults. `margin: -100px 0` on a page-level box is not folded (`ComposedRootStack.staticDeclaredEdges` gives up on negatives, twin `UaBlockMargins.kt`), and natives draw one box, not one per line. Simulated with the margin right only: .9254 / .9008, still failing. Both right: .9947 / .9948 |
| corner-shape-change (.8454 / .5503 / .5296) | as above, and circles where the reference has scooped corners | needs `corner-shape: scoop` too, on web as well |
| inline-positioning (.8814 / .4685 / .468) | web: box 4 is a full-width bar with its border round the digit only; natives: boxes 50 px too low | the reference picture has a white rim because the blue boxes touch the page's edge, ours an orange one. Even with box 4 right web is .9255 with a colour veto. Cannot be won without an instrument change |
| backdrop-root-clip-path-2 (iOS .6698, Android .5396) | the inline box's padding makes its parent taller; children in the wrong place | an inline box holding boxes needs real inline layout |
| fixed-clip (iOS .9733 f, Android .9726 f) | the small box is pinkish, not pale blue: the fixed red square is drawn over it | `CanvasRootHoist` / `FixedHoist` draw fixed boxes above everything. The fix is to lift later siblings too, with their clip, and to let their backdrop see the lifted box. Simulated .9982 / .997, but I would give it .3 for a large change to a shared path |

The page-level negative margin is worth remembering for a margins lane: few documents carry it on an in-flow
page-level box, and most of those pass.

---

## 57.51a Closed shadow roots — TAKE

**Picture.** lang-pseudo-class-across-shadow-boundaries: the second of four green strips is missing (25 px),
on all three platforms.

**Cause (confirmed).** `shadowFlattenTrigger` in `tools/titan/shadow-flatten.mjs` refuses a page whose script
says `mode: 'closed'`; `hasClosedRoot` refuses the rest. The page reader uses `el.shadowRoot`, which is null
for a closed root (`shadow-flatten-page.mjs`, lines 59 and 109).

**Fix.** Before the page loads, wrap `Element.prototype.attachShadow` so that each root is remembered in a
private map; the page reader asks `el.shadowRoot ?? map.get(el)`. The page's own scripts still see a closed
root. Keep the refusal for closed roots the map does not know (declarative ones) by comparing with
`hasClosedRoot`.

**Files.** `shadow-flatten.mjs`, `shadow-flatten-live.mjs`, `shadow-flatten-page.mjs`, tests.

**Reach.** One test of the 1435 in the run, 3 passing cells (.9818 / .9804 / .9794). **Cells.** 3 false passes
made right; simulated 1.0 / .9986 / .9977. **Risk.** Very low.

## 57.51b The page after a view transition — SKIP

**Picture.** element-stops-grouping-after-animation: natives show a full green square; the reference shows a
blue square with a smaller green one inside. Web shows the small green square 11 px higher than the reference.

**Cause.** Web is right: `body { height: 500px }` puts the vanishing point at y 250. The reference has 284
because our frame's `min-height: 100vh` overrides the author's height (57.33, option C+). Do not "fix" web.
On the natives the `perspective` of an ancestor never reaches the children at all; the comment in
`TransformsApplier.swift` line 101 says it is the children's, and nothing hands it to them. The child's
`matrix3d` moves it 500 px back, which without a perspective changes nothing.

**Reach of a real fix.** 6 scored documents have a 3D transform below a perspective through `preserve-3d`, and
7 more directly below one. All pass, and 3d-transform-outgoing on Android passes at .9504, right on the line.

**Verdict.** 2 false passes for a large, shared transform change with a cell on the line. Native right picture
would score .987 against today's reference.

## 57.51c Inline box cut at its parent's width on Android — TAKE

**Picture.** inline-child-with-overflow-shadow: green and yellow boxes 100 px wide, 141 in the reference.

**Cause (confirmed by reading).** `InlineTagShrinkToFit.hugs` answers yes, so `ComponentRenderer` (near line
1666) drops the fill, but Compose still limits the text to the parent's 100 px. CSS lets an unbreakable run
stick out.

**Fix.** Where `hugs` is true, add a layout step that measures with
`max(constraints.maxWidth, minimum intrinsic width)` and reports that width without centring. The minimum
intrinsic width of a text is its longest unbreakable run, so wrapping text is unaffected.

**Files.** Compose `InlineTagShrinkToFit.kt`, `ComponentRenderer.kt`, a test. iOS is right.

**Reach.** 34 documents satisfy the gate; by a width estimate only this one has a run wider than its parent.
**Cells.** 1 false pass made right (.9849 to about .990). Both natives keep a box 4 px too tall (125 against
121: line height instead of the font's own height), not addressed. **Risk.** Low.

---

## 57.53a Backgrounds — TAKE the origin half

**Picture.** css-break/background-image-004: a green square with two red dashes near the bottom on both
natives; none in the reference.

**Cause (confirmed).** `BackgroundOriginBoxes.forLayer` returns null for a gradient without a declared
`background-origin`, on both natives, so the gradient starts at the border box instead of the padding box
(css-backgrounds-3 §2.5). The comment there says it was left for its own unit. In this page the 10 px shift is
exactly what uncovers the red stop.

**Fix.** Drop the raster-only condition: the padding box applies to gradients too. The path for an authored
origin exists and scores 1.0 on gradient-content-box.

**Files.** `runtimes/compose/.../color/BackgroundOriginBox.kt`,
`runtimes/swiftui/.../background/BackgroundOriginBox.swift`. Two pins must be turned round:
`BackgroundOriginBoxTest.kt` line 61 and `BackgroundOriginBoxTests.swift` line 64.

**Reach.** 11 scored documents with a gradient, a border and no origin that pass on both natives:
background-image-004/005/006, gradient-button, analogous-001, infinity-001/002, powerless-hue-hsl/hwb/lch/oklch
(lowest: background-image-006 iOS .9712), plus currentcolor-003 (fails for another reason). The powerless-hue
bars shift by 1 px toward the reference. No committed fixture outside the WPT copies has the shape, and no
baseline moves.

**Cells.** 2 false passes made right (004 on both natives). 005 and 006 improve and stay wrong: their column
fragments are misplaced. **Risk.** Low; check rounded corners on gradient-button.

The other half, Compose `ColorApplier` ignoring origin, size, position and repeat when
`background-blend-mode` is set, has no scored document at all. Skip it.

## 57.53b Converter — TAKE-PART

No scored test source contains any of: a `rem` border width, a three-value `background-position`,
`background-size` with `auto X%` or mixed units, `6 2 auto`, or a quoted marker with a space. So nothing here
moves a cell.

- Take: `rem` border widths in `BorderWidthContext.settle` (16 px times the value, unless the root has its own
  size). The committed fixture `borders/border-widths.json` draws no border today where 4 px is right.
- Take: `ListStyleExpander` must keep a quoted string whole (`TokenizationUtils.tokenizeBySpace` splits it).
- Take if cheap: `background-size: auto X%` and mixed pairs in `BackgroundSizePropertyParser`.
- Leave: `display: unset` / `revert`, `position: initial`, `vertical-align: initial`. 4 scored documents carry
  them as generic values (revert-val-001, unset-val-002, boundary-shaping-001, plus an unscored one); all their
  cells pass. Changing them risks passing cells for nothing visible.
- Leave: two-value `caret-color`. 5 scored documents, all passing, and no caret is drawn in any picture.
- Leave: `6 2 auto`. It needs a wire change and no test uses it.

**Risk.** Low. The `rem` change needs the web engine checked too, since it re-emits the author's unit.

## 57.53c Clip path — TAKE-PART

- Take: add the `rect` case to Compose `ClipPathExtractor.extractShape` (line 181 to 187). The converter emits
  it (`ClipPathSerializers.kt` line 98) and Swift reads it. Convert to the same insets as `inset`, with `auto`
  as 0 or the full size. Fixture `ClipPath_Rect` is unclipped on Android today. No scored test uses it.
- Leave: web `resolveCornerRadii` with padding, borders or non-px sizes. 3 scored documents use corner radii,
  all with plain px boxes, all passing at .9979 or better.

---

## Notes for planning

- 57.8 and 57.43 edit the same two converter files; 57.45 step 2 is beside them. One lane.
- 57.45 step 3 (native colour spaces) and 57.53a are native background work.
- 57.6, 57.28, 57.45 step 1, 57.49a and 57.51a are extraction only: no runtime build is needed to check the
  documents, and each can be proven by a before/after byte comparison of all documents.
- 57.33 and the web half of 57.51b are one decision for the user.
- Not traced: why Android centres the overflowing text in animating-new-content, and why the natives place the
  column fragments of background-image-005 and -006 wrongly.
