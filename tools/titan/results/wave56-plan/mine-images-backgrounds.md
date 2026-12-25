# Wave 56 mining: css-images and css-backgrounds

37 failing cells in 15 tests (css-images web 4 / iOS 12 / Android 12; css-backgrounds 3 / 3 / 3).
All 15 references and every failing capture were viewed. Baseline: `wave55-final`.

"Replay" below means: I edited the existing capture PNG into the picture the fix should give, then
scored it with the campaign's own `diffWebVsRef`. It proves the metric would pass IF the device
paints that picture. It does not prove that the device will. No product code was run.

Paths: converter = `converter/src/main/kotlin/app/parsing/css/properties/`;
compose = `runtimes/compose/src/main/java/com/styleconverter/runtime/`;
swiftui = `runtimes/swiftui/Sources/StyleConverterRuntime/`; web = `runtimes/web/src/`.

| # | cause | cells | honest likely | effort |
|---|---|---:|---:|---|
| 1 | lch stops clipped to sRGB before the ramp (natives) | 4 | 4 | small |
| 2 | `background-clip: inherit` lost | 3 | 3 | small |
| 3 | `background` shorthand starting with a hex colour swallowed | 3 | 3 | small |
| 4 | powerless-hue labels, iOS (percent translate, abspos centring) | 4 | 4 | medium |
| 5 | own text in a centred flex box (natives) | 2 | 2 | small |
| 6 | no `background-origin` on natives | 2 | 2 | medium |
| 7 | powerless-hue labels, Android (three faults) | 4 | 3 | medium |
| 8 | `background-position: bottom right` and `local` attachment | 3 | 1 | small web / large natives |
| 9 | script-made gradients not baked (predefined spaces) | 3 | 1 | medium |
| 10 | `none` colour components have no wire shape | 3 | 0 | large |
| 11 | server template in an image URL | 3 | 0 | medium |
| 12 | fallbacks-005: wall | 3 | 0 | - |

Honest total: 23 of 37. Causes 1, 2, 3, 5 give 12 for little work.

---

## 1. LCH stops are clipped to sRGB before the polar ramp (natives) - 4 cells
**Visible:** the bands are washed out (pinks and purples) where the reference is saturated.
**Cause:** the wire carries the authored colour (`original: {type:"lch", l:50, c:150, h:..}`) but
compose `color/ColorExtractor.kt extractColorStops` -> `ValueExtractors.extractColor` keeps only the
clipped sRGB value; `GradientStopResolver.fixup` then builds `RGBAStop` from it and
`GradientRamp.interpolate` converts the clipped colour back to lch, so chroma and hue are already wrong.
Same on iOS (`GradientStopResolver.swift`, `GradientApplier+Stops.swift`). Web solved this already
(`engine/background/BackgroundImageExtractor.ts typedLabOriginalCss`).

- css/css-images/gradient/gradient-decreasing-hue-lch.html: android 0.9583, ios 0.9584
- css/css-images/gradient/gradient-increasing-hue-lch.html: android 0.9582, ios 0.9584

(SSIM already passes; the colour veto fails them.)

**Fix:** carry unclipped sRGB doubles for typed lab/lch/oklab/oklch stops into `RGBAStop`, clip only the
output. Better when the stop space equals the ramp space: use the authored components directly, so equal
hues do not become 0/360 noise under increasing/decreasing. The code reads oklch L on a 0..1 scale: keep
the BACKLOG 4639 rule (oklch L scale is a converter/web pair).
**Why it should pass:** a numeric simulation of the unclipped ramp with per-channel clip matched both
reference PNGs on all 8 bands: max channel error 1, mean at most 0.17. The hsl twins pass at 0.999.
**Risk:** every native gradient with typed stops: cross-fade-premultiplied-alpha,
css-color-4-colors-default-to-oklab-gradient, gradient-powerless-hue-lch/oklch (in gamut, should not move).
**Prior:** none for these two tests on natives.

## 2. `background-clip: inherit` is lost - 3 cells
**Visible:** a 160x160 red square around the green 100x100 one.
**Cause:** the child's IR says `BackgroundClip: "inherit"`, the parent's `["CONTENT_BOX"]`. Web
`engine/background/BackgroundClipExtractor.ts toCssKeyword` maps the unknown word to `border-box`;
compose `color/ColorExtractor.kt` (BackgroundClip arm) reads only arrays; the SwiftUI
BackgroundClipExtractor drops it too. The wave-49 tree pass (`BackgroundColorInheritance.kt`, called from
`ComponentHost.kt`; `BackgroundColorInheritance.swift`, called from `Models/IRModels.swift`) resolves only
BackgroundColor.

- css/css-backgrounds/background-clip-006.html: android 0.9052, ios 0.9060, web 0.9076

**Fix:** let web pass `inherit` through; widen the native tree pass to BackgroundClip.
**Why it should pass:** replay with the red ring removed: web 0.9990, iOS 0.9974, Android 0.9967, equal to
the passing twin background-clip-005.
**Extra carrier outside this share:** css/CSS2/cascade/inherit-computed-002 (`border-width: inherit`;
a0.5933 i0.5945 w0.6068). Same class, but its unit is `em` on the parent, so the COMPUTED px must be
inherited, not the text. Not counted here. A scan of the section fixtures found no other `inherit` on a
non-inherited property except background-color, `transform`, `border` and `all`.
**Risk:** low, clip-006 is the only carrier. Keep inherit-computed-001, color-mix-currentcolor-001/002 and
currentcolor-002 as controls (they use the same pass).
**Prior:** none for this test; `InheritedDefaultResolution.kt` names explicit inherit as the open case.

## 3. A `background` shorthand that starts with a hex colour is swallowed whole - 3 cells
**Visible:** a red square with the dotted border, where the reference has a green one.
**Cause:** converter `shorthands/BackgroundExpander.kt expand()` calls `isSimpleColor` on the WHOLE value;
`primitiveParsers/ColorSyntaxClassifier.kt isColorValue` says yes to anything starting with `#` (and to
`rgb(..) url(..)`, by prefix). `#CCC url(..) top left / 100% auto no-repeat` becomes one unmapped
`background-color`, so the red longhand under it survives. Its position is also `top left`, so the swap
in cause 8 is needed too.

- css/css-backgrounds/background-334.html: android 0.9759, ios 0.9777, web 0.9794 (all vetoed for the red)

**Fix:** take the whole-value path only when the value is one top-level token; keep the position swap in
`shorthands/BackgroundPositionExpander.kt` in the same change.
**Why it should pass:** replay with the red turned green: 0.9794 / 0.9777 / 0.9759; no colour divergence,
novel ink 0.09 to 0.2 % (it was 10 %). With the grey 5px ring correct as well: 0.9986 / 0.9969 / 0.9951.
Natives will miss the ring until cause 6 lands (they size the image to the border box), but should pass.
**Risk:** low. In the fixtures scanned, 334 is the only `background` value starting with a colour and
followed by more. `BackgroundExpanderColorTest` pins the single-colour path.
**Prior:** none.

## 4. powerless-hue family on iOS: labels misplaced - 4 cells
The gradients are now RIGHT on both natives. BACKLOG 5(e) (about line 2969, "needs polar interpolation")
is outdated. What is wrong is the label beside each box: an abspos `.info` with `right:-10px;
transform: translateX(100%)` inside `li {display:flex; align-items:center}`.
**Visible (iOS):** labels sit on top of the box instead of right of it, and at its top instead of centred.
**Causes:**
1. swiftui `StyleEngine/transforms/TransformsExtractor.swift parseFunction` reads list translates with
   `lenPx`; `100%` becomes 0. `TransformFn.translate` already has `xFrac/yFrac`, and `TranslateEffect` uses them.
2. `AbsposStaticOffset.swift staticOffset`: `childFrameExtents` is nil for an auto-sized child, so
   `align-items: center` falls back to the padding start.

- css/css-images/gradient/gradient-powerless-hue-hsl.html ios 0.9430
- css/css-images/gradient/gradient-powerless-hue-hwb.html ios 0.9445
- css/css-images/gradient/gradient-powerless-hue-lch.html ios 0.9350
- css/css-images/gradient/gradient-powerless-hue-oklch.html ios 0.9334

**Fix:** feed `xFrac/yFrac` from percent wires; centre through the child's measured size when its extent
is unknown (a Layout or alignment), only for the CENTER/END cases.
**Why it should pass, and the trap:** replay of fix 1 ALONE gives 0.9478 / 0.9499 / 0.9506 / 0.9507, a coin
toss. Both fixes together give 0.999 on all four. Ship both or expect about 2.
**Risk:** fix 1 touches 5 corpus tests with a percent translate in a list; the passing one is
filter-effects/backdrop-filter-image-size-filter-size-mismatch (a0.9841 i0.9840). Fix 2 is on the path of
css-flexbox/abspos/* and css-position/position-absolute-center-001..004; most declare sizes, so gate on
"extent unknown".
**Prior:** wave-52 marker fix (aaf676c5) gave +0.01; BACKLOG 615, 2580, 2963-2975.

## 5. Own text inside a centred flex container stays at the top (natives) - 2 cells
**Visible:** text at the top of each 50px row (reference: centred). Rows 3 and 4 also have a darker ramp on
all three platforms; web passes anyway at 0.9782.
**Cause:** a childless flex container that holds its own text is demoted to a block. compose
`core/renderer/ComponentRenderer.kt`: the `demotesEmptyContainer` branch puts the content in a
`Box(modifier)` with no `contentAlignment`. swiftui `Renderer/ComponentRenderer.swift`: `.flexRow` with
`hasChildren == false` uses a top-leading `VStack`. That is right for the harness's placeholder name label,
wrong for real `text`, which css-flexbox-1 section 4 wraps in an anonymous flex item.

- css/css-images/gradient/gradient-analogous-missing-components-004.html: android 0.8581, ios 0.8574

**Fix:** when the component has real text and `align-items` is center or end, align the content on the cross
axis. Leave placeholder labels alone (`Flex_AlignCenter` in the visual-test fixture must stay at the top).
**Why it should pass:** replay with text centred and the wrong ramps left in: iOS 0.9766, Android 0.9753.
**Optional margin:** `rgb(none 255 0)` is a non-legacy colour, so the default ramp is oklab. The converter
(`longhands/background/GradientValueParsers.kt`, `ColorParser.kt`) drops that fact. Replay with both fixed:
0.998 / 0.997. Not needed to pass; see cause 10.
**Risk:** passing tests with own text in flex (display-contents-dynamic-flex-001-*,
display-contents-flex-001, anonymous-flex-item-001, multicol baseline-000/003..006,
text-decoration-propagation-02): none uses center/end, so the gate skips them.
**Prior:** none.

## 6. Natives have no background positioning area (`background-origin`) - 2 cells
**Visible:** one continuous stripe pattern over the whole 280x280 box; the reference repeats a 200x200
content-box tile with visible seams.
**Cause:** compose `color/ColorApplier.kt applyBackgroundImage` / `planTilePass` always use the full box;
`BackgroundBoxExtractor/Applier` exist but are not wired. swiftui `BackgroundOriginApplier.swift
engineBackgroundOrigin` returns its input; `BackgroundImageApplier`, `BackgroundGradientTileView` and
`BackgroundImageGeometry.origin` use the full box.

- css/css-images/gradient-content-box.html: android 0.7291, ios 0.7276 (web 1.0)

**Fix:** size and position tiles against an inset origin box, repeat out to the painting box; reuse the
inset arithmetic already written for background-clip. First scope: explicit `BackgroundOrigin`, plus
`url()` layers on a bordered box (default padding-box). This also gives cause 3 its grey ring.
**Why it should pass:** nothing else in the picture differs, and web is 1.0. Not replayed; tile seams with
fractional positions are the one unknown.
**Risk:** passing image + border tests: css-break background-image-004/005/006, gradient-border-box,
gradient-button, gradient-analogous-missing-components-001, gradient-infinity-001/002. Leaving gradients
without an explicit origin alone keeps the gradient ones out of the path.
**Prior:** none. css-color/currentcolor-003 (a0.7794 i0.7707) also has an image + border; not analysed.

## 7. powerless-hue family on Android: three faults - 4 cells
**Visible:** labels drawn inside the box at its left; rows 72px apart instead of 62, first row 10px low.
**Causes:**
1. compose `transforms/TransformExtractor.kt extractTranslateXFunction` (and Y/Z/3d/translate):
   `extractDp ?: 0.dp` drops the percent. `translateXFraction` exists, fed only by the `translate` longhand.
2. `right:-10px` ends up as a +10 start offset for an abspos child in the flex Row loop
   (`ComponentRenderer.kt RenderRowContent`; `layout/position/EndInsetAnchor.kt` rule A4 falls back to the
   start edge when the container extent is unknown). I read the rule and the loop, but did not confirm by
   running which branch fires.
3. `ComponentRenderer.kt blockCollapsePlanFor` gives up on margin collapsing for every list container, even
   when no item paints a marker (all are `display:flex`; `ListItemMarkerGate.displayTakesMarkerAway`).

- css/css-images/gradient/gradient-powerless-hue-hsl.html android 0.7542
- css/css-images/gradient/gradient-powerless-hue-hwb.html android 0.7550
- css/css-images/gradient/gradient-powerless-hue-lch.html android 0.7013
- css/css-images/gradient/gradient-powerless-hue-oklch.html android 0.6991

**Why they should pass:** replay with all three fixed: 0.9814 / 0.9817 / 0.9849 / 0.9809. Fault 3 alone:
0.930 to 0.941, so there is no partial win: all three or nothing. Hence 3, not 4.
**Risk:** fault 2 sits on css-flexbox/abspos/* and flex-align-baseline-column-* (end insets, about 0.97).
Fault 3 must keep the bail when any item shows a marker (css-lists).
**Prior:** as in cause 4.

## 8. `background-position: bottom right`, and `background-attachment: local` - 3 cells
**Visible:** a red 100x100 square where the reference is blank.
**Cause (all):** converter `shorthands/BackgroundPositionExpander.kt expand()` always reads the first word as
x. Vertical-first pairs give x=`bottom`, y=`right`, both unmapped. Four-value forms have the same flaw;
three-value forms return nothing.
**Cause (natives, after the swap):** with `local` the image belongs at the bottom of the 200px scrollable
content, clipped away. Both natives ignore `local` (compose extracts `BackgroundAttachment.LOCAL` and never
uses it; swiftui documents a deliberate no-op), so the red square stays.

- css/css-backgrounds/background-attachment-350.html: web 0.9550, ios 0.9543, android 0.9535 (vetoed)

**Fix:** swap when the first word is top/bottom or the second is left/right. Web then follows from the browser.
**Why web should pass:** replay with the red gone: 0.9987 (natives would be 0.998 / 0.997).
**Natives:** need the content height after layout as the positioning area. Large for 2 cells; not counted.
**Risk:** in the fixtures scanned, only 334 and 350 carry a vertical-first position.
**Prior:** none.

## 9. Script-made gradients are not baked - 3 cells
**Visible:** blank page; the reference shows six olive/orange swatches.
**Cause:** BACKLOG (about line 2964, "zero styled components") is outdated: six components now arrive, but
without their gradient. `tools/titan/post-load-extract.mjs POST_LOAD_COMPUTED_PROPERTIES` records
`background-color` only, and `SHORTHAND_CONFLICTS` documents that other background parts are dropped.

- css/css-images/gradient/gradient-eval-predefined-color-spaces.html: 0.9247 on android, ios and web

**Fix:** also record computed `background-image` when it is a pure gradient on a script-made element. The
converter must then accept stops at `calc(..)` / plus-minus 1e8 px. Web re-emits the space natively. Natives
also lack display-p3, a98-rgb, prophoto-rgb and rec2020 (`GradientInterpolation.spaceFor` falls back to
sRGB) and would work at 1e8 px in float.
**Likely:** web 1, medium confidence; not replayed. Natives 0 without new colour matrices.
**Risk:** 277 fixtures go through the post-load bake; only 2 of those sources contain `gradient(` (this one
and css-color/currentcolor-003, web 1.0 today), so the gate is narrow.
**Prior:** BACKLOG entry only, no attempt.

## 10. `none` colour components have no wire shape - 3 cells
**Visible:** bands 2 and 3 of 7 are blank, band 1 lacks its split; others drift.
**Cause:** converter `ColorParser.kt` turns `none` into 0 in rgb/oklch, and leaves `color(srgb none ..)` as
raw text without an sRGB value, so the stop is dropped.

- css/css-images/gradient/gradient-none-interpolation.html: android 0.8125, ios 0.8125, web 0.8199

**Fix:** a null channel in `original` (a wire-format change), web re-emission, and the css-color-4 section
12.2 carry rule in both native ramps. Large for 3 cells; 0 counted. Web alone could re-emit the raw text.
Would also give cause 5 its margin.
**Prior:** BACKLOG about line 2963, 5(b): already recorded as needing a wire shape.

## 11. WPT server template in an image URL - 3 cells
**Visible:** blank where the reference shows a 50x100 image.
**Cause:** `http://{{host}}:{{ports[http][1]}}/..../exif-orientation-6-ru.jpg` never resolves
(`tools/titan/extract-fixture.mjs inlineUrlsInValue`). The file is in the local mirror.

- css/css-images/cross-fade-cross-origin-orientation.sub.html: android 0.9477, ios 0.9698, web 0.9717

**Idea:** resolve the token to the mirror and bake the image already rotated, because a data URL counts as
same-origin and would obey `image-orientation: none`. Replay: 1.0 / 0.998 / 0.976. But the bake would hard-code
the answer the test checks, so the pass would not be honest. Recommend not doing it; 0 counted.
**Prior:** rule 41 in `tools/titan/wpt-not-applicable.mjs`: "unpassable AS SCORED", exclusion undecided.

## 12. css-image-fallbacks-and-annotations005 - 3 cells, recorded wall
The reference is shared with test 001 and has different prose and a solid green box.

- css/css-images/css-image-fallbacks-and-annotations005.html: android 0.9034, ios 0.9034, web 0.9038

**Prior:** BACKLOG 2966; target-picker-tried.tsv lines 2-4 (wave 48, lane W5). Leave it.

---

## Cells I cannot explain
None. Least certain traces: cause 7 fault 2 (the branch was read, not run) and cause 9 after the bake
(never rendered).

## Limits of the evidence
- Replays use my edited PNGs; real device text and edges will differ slightly. Causes 6, 9 and 10 have none.
- The carrier scans covered the fixtures and IR on disk for the 30 scored sections, not all of WPT.
