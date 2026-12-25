# Mining report: position, flex and form controls

Run read: `tools/titan/runs/wave56-final`. Every score below comes from that run.
Read-only work: no build, browser, emulator or simulator was used. "Sim" means:
the corrected region was painted into a copy of the capture and scored with
`diffWebVsRef` against the frozen reference. The painted pixels are reference
pixels, so a sim is an upper limit, not a forecast.

Paths: Compose = `runtimes/compose/src/main/java/com/styleconverter/runtime/`,
Swift = `runtimes/swiftui/Sources/StyleConverterRuntime/`.

## Short table

| Item | What | Verdict | Effort | Failing cells that may turn | False passes made right |
|---|---|---|---|---|---|
| 57.3 | stretched form controls | take-part | large | 4 | 0 |
| 57.9a | Android: an absolute child takes room in the flex line | take | small-medium | 0 | 2 |
| 57.9b | natives: flex column in vertical writing | take-part | medium | 0 | 4 |
| 57.13 | max-height not carried through aspect-ratio | take | small | 0 | 2 |
| 57.14 | Android: `ch` container height unknown to children | take | small | 0 | 1 |
| 57.16 | tidy-ups | take-part | small | 0 | 0 |
| 57.44 | align-self-016 | skip | small | 0 | 0 |
| 57.48a | generated boxes with a position | take | medium | 2 | 0 |
| 57.50a | iOS: nested absolute box not sent to the page | take | medium | 1 | 2 |
| 57.50b | packer adds a space that is not in the source | take | small | 0 (makes 57.50a honest) | 3 |
| 57.55a | report of thrown-away properties | take | small | 0 | 0 |
| 57.55b | `rule-color`, `rule-width`, `rule-style` | take | small | 0 | 3 |
| 57.55c | web drops `align-self: safe end` and two decoration lines | take | small | 0 | 3 |
| 57.55d | `*-rule-inset-cap/junction-*` | skip | medium | 0 | 6 small ones |

## 57.3 Stretched form controls (`stretch-input`, `stretch-other`, natives)

Cells: css-position/position-absolute-semi-replaced-stretch-input ios f .4703,
android f .4701; css-position/position-absolute-semi-replaced-stretch-other ios f
.4782, android f .4686.

Picture. Reference: rows of two 156 px boxes, one row every 116 px. Natives: one
column, 111 px pitch, page about 200 px too high. Controls other than buttons
sit at their natural size in the top-left corner of their box. The submit and
reset buttons are blank, the password shows letters, the date input is a text
field. On Android the green outline of the label box is 150 px too far right.

Cause (confirmed, more than the queue says):
1. `InlineBlockAtom.rootBox` (both natives) refuses a root box with margins and
   a `vertical-align` other than baseline:
   `if (carriesMargins && !verticalAlignIsBaseline(properties)) return null`.
   No pair is formed, so no row.
2. The same function refuses a box with own text or runs. In `stretch-other` the
   label's text sits in the parent, so label and fieldset would still not pair.
   For `vertical-align: top` with a definite size the baseline is not needed.
3. `UAButtonStretch.usedBox` answers only for `Kind.BUTTON`; every other control
   stays at natural size.
4. `UAWidgetsResolve.resolve` has no default label ("Submit", "Reset"), and
   `kindFor` maps password and date to a plain text field.

The queue says the row layout is most of the score. It is not enough:

| Sim, cumulative | input ios / android | other ios / android |
|---|---|---|
| layout only | .8632 / .8626 | .8398 / .8369 |
| + submit/reset labels; label + fieldset | .8707 / .8701 | .8579 / .8627 |
| + colour input; progress + meter | .9109 / .9103 | .9566 / .9614 |
| + range; select | .9403 / .9397 | .9721 / .9768 |
| + text, password dots | .9734 / .9727 | |
| + date | .9963 / .9955 | |

Fix: (a) let `top` rows with margins into the packer, and let boxes with text in
when the row is `top` and the size is definite; (b) make `usedBox` answer for all
control kinds when all four insets are set; (c) give `UAWidgetsGeometry.plan` the
stretched box (track = half the height, centred, for progress and meter; range
track; colour swatch); (d) default labels; (e) dots for a password. The date
control can be left out. (b) must keep the "four insets" gate.

Files: `layout/InlineBlockAtom.kt` + Swift twin, `apps/android-harness/.../ComposedRootInlineFlow.kt`
and its iOS twin, `UAButtonStretch`, `UAWidgetsResolve`, `UAWidgetsGeometry`, `UAWidgets` on both natives.

Reach: `vertical-align: top` root boxes: scope-pseudo-element (already in, no
margins, P .9741/.9767/.9749), semi-replaced-stretch-button (one root),
css-text/bidi/empty-span-001 (12 roots split by `<br>`, no run of two), and the
two targets. Controls with four insets: only stretch-button, -input, -other.
Thin passing cell to keep out: css-gaps/flex/flex-gap-decorations-023 (ios .9542,
android .9548), which is not in the gate.

Turns: input ios .50, android .45; other ios .45, android .45. Each needs nearly
the whole list; done in part it turns nothing. Risk: medium, seven drawings.
Tests: a pin per refused gate (margins + top, text + top), the plan at 150x94 for
each control kind, "two insets set keeps natural size", default labels.

## 57.9 `flex-align-baseline-column-*`

Cells (all css-flexbox/alignment/flex-align-baseline-column-...): rtl-direction
android P .9709; vert-lr-rtl-wrap-reverse and vert-rl-rtl-wrap-reverse ios P
.9721, android P .9713.
They pass today with a wrong picture: Android `rtl-direction` shows the left 50 px
of the 100 px green square; the two vertical tests show the top half on both natives.

**The queue's cause for Android is wrong.** In `column-rtl` the absolute child is
in the right place. The normal child is missing.

### 57.9a An absolute child takes room in the flex line (Android)
Cause (confirmed): `ComponentRenderer.absposStaticMeasure` and
`absposOverflowMeasure` report the child's own size through
`absposReportedAxis(...)`. In the 100 px `Column` of `RenderColumnContent` a
100 px absolute child leaves 0 px for the normal one. `RenderRowContent` does
the same, and `justify-content` counts it as an item. css-flexbox-1 §4.1: an
absolutely positioned child does not take part in flex layout.
Also new: `css-flexbox/abspos/flexbox_absolute-atomic` android P .984 is a false
pass by the same fault (`space-around` spaces three items, not two).

Fix: when a Row/Column flex box has normal children, absolute children report 0
on the main axis and are left out of the arrangement; mount them in an overlay
Box over the line. File: `core/renderer/ComponentRenderer.kt` and a small helper
in `layout/flexbox/`.
Reach: 6 documents have a flex box with both kinds of children: the 3 baseline
tests, flexbox_absolute-atomic, css-position/position-absolute-dynamic-relayout-003
(P .9967) and css-values/calc-size/calc-size-flex-007 (P .9967, wrap-reverse).
All pass; none within .01 of the line. Sim column-rtl .9984.
Turns none; 2 false passes. Risk low. Tests: normal child keeps 100 px beside an
absolute one; space-around with two normal + one absolute child.

### 57.9b Flex column in vertical writing with RTL (both natives)
Cause (confirmed): the absolute box is right; the normal item is at the top and
should be at the bottom. `FlexAxes` / `FlexboxApplier.decide` read
`flex-direction` only, not the writing mode.
Fix (narrow): place a single normal item with the axis map that
`AbsposStaticPosition.axisMap` already has. Exactly 2 documents have this shape;
12 have a flex box in vertical text at all. The general repair is the
flex-gap-decorations-006 part of 57.48 and would replace this. Sim .9992 ios,
.9984 android. Turns none; 4 false passes. Take only with the general work, or
if the lane already holds the file.

## 57.13 `css-sizing/aspect-ratio/abspos-021`
Cells: ios P .9534, android P .9527. Picture: 200x100 green, reference 100x100.
Cause (confirmed): `layout/position/AbsposInsetStretch.kt` `resolve` (and the
Swift twin) has no minimum or maximum. It stretches the width to 200 and derives
the height; `max-height: 100px` cuts the height later, and the width stays 200.
`AbsposRatioShrinkToFit.inject` stands aside when an inset pair is set.
Fix: give `resolve` the min and max sizes and limit the stretched width to
`max-height x ratio` (css-sizing-4, limits carried through the ratio) first.
Reach: of 10 documents with absolute + ratio + inset pair, only 021 has a limit.
Sim .9974 / .9967. Turns none; 2 false passes, and both are thin, so this also
secures them. Risk very low. Tests: max-height, min-height, both axes, and the
nine untouched shapes.

## 57.14 `css-values/ch-unit-001` (Android P .9742)
Picture: red 102x101 with a green 51x20 strip; reference all green. iOS is right.
Cause (confirmed): `DynamicValueResolver.childContainingBlock` (called at
`ComponentRenderer.kt:2041`) reads px and percentages only. A height of `10ch`
gives null, so `AbsposInsetStretch` does not stretch the two spans. The
resolver's `convertRelativeToPx` ends with `else -> null // ch/ex/lh/cq*`.
Fix: resolve `ch` with `ChUnitMetrics.measure` + `fitSafePx`, as
`SpacingResolve` does, before the block is published.
Reach: `ch` container with an absolute child: ch-unit-001, css-text/hyphens/hyphens-out-of-flow-001
and -002 (.9943), css-writing-modes/available-size-003, -004, -005, -013, -014,
-017 (.9777 to .9849). All pass, none thin, and none of them has a child sized
in percent of the block or an opposite inset pair.
**The six available-size cells are false passes on Android** (a red box, or red
beside green; the pictures were opened for 003, 005, 013, 017). This fix does not repair them. They
need the available size of a vertical block in a `ch` container.
Sim .9742, unchanged: the score does not see red against green. 1 false pass.
Risk low. Tests: 10ch height publishes the measured px; a relative-font `ch`.

## 57.16 Tidy-ups: what is still true today
- `UAElementFontRule.headingStandsDown`: still there (line 122), no caller; named
  in `UAElementFontRuleTest.kt:12` and also in `UAElementFontRuleSeamWiringTest.kt:17`.
  No test calls it either; only comments name it. TRUE, safe to delete.
- Gray column rule: `MultiColumnApplier.kt:492`. TRUE. One document has a rule
  and no colour: css-multicol/column-height-009 (android f .8541), where text is
  black. It makes that picture better and turns nothing.
- `wave54-web-tail/_note.md` "rule 1": two places, lines 77 and 352. TRUE for 77.
  Line 352 quotes CSS 2.1 §17.2.1 rule 1 and is right; leave it.
- `ComposedRootSeparator.ts:61` `TODO(wave-55+)`. TRUE.
- `ColorApplier.kt:109` "left as future work". TRUE.
- `ListMarkerOutsideHangTest.kt:89` "the inline-END side". TRUE.
- `ContentBoxRelativeInflationTest.kt:180` "a layout-time add is future work". TRUE.
- Comments that name wave 54 only: `ComponentRenderer.kt:2036`,
  `DynamicValueResolver.kt:225` and `:255`, `ContainingBlockBands.kt:3`. TRUE;
  neither of the last two files mentions wave 55.
- `PercentContentBoxBandTest`: **partly out of date**. P-U2-1, -3 and -4 check
  numbers of `measureSpec` and `placementOffset`. Only P-U2-5 checks source order
  and class names. What is missing is a measured node, not every number.
- `PositionedParentRtlOriginTest` still reads source text (lines 92 to 94). TRUE.
- File sizes today: `extract-fixture.mjs` 12420, `ComponentRenderer.kt` 8813,
  `ComponentRenderer.swift` 6683, `ScreenshotCaptureScreen.kt` 2575,
  `bidi-bake.mjs` 1335, `ComposedCaptureGallery.tsx` 1304, `CaptureCanvas.swift`
  1166, `GreedyLineBreaker.swift` 574, `PreBreakPipeline.kt` 239 (**now within
  the size rule: take it off the list**).
  **Larger and not on the list**: `wpt-not-applicable.mjs` 2749,
  `inject-wpt-block.mjs` 2707, `view-transition-bake.mjs` 2614,
  `TextStyleApplier.kt` 2061, `post-load-extract.mjs` 1938, `GridRenderer.kt` 1805,
  `StyleBuilder.swift` 1584.
- Not checked: the six fixtures without a baseline and the items carried from wave 55.
- New stale text: the `UAWidgetsResolve` comment that Chromium defaults matter
  only outside the corpus (stretch-input is in it); the `FixedHoist.swift` parity
  note (57.50a); the cause of 57.9 in the queue; the cause of 57.3 ("most of the score").

Verdict: take the text fixes and the gray rule with a lane that holds the file.
Do not split the big files in a wave whose lanes edit them.

## 57.44 `css-flexbox/align-self-016`
Cells: web f .9226, ios f .9209, android f .9202.
Picture: reference green 200x200; web and Android green 200x100; iOS 100 px
green, 100 px red.
Who is wrong: the document carries every property the test uses. The web renderer
gives those same properties to Chrome, and Chrome lays out 200x100. So the test
most likely expects newer behaviour (csswg issue 11784) that this Chrome does not
have. **Not proven**: opening the test file itself in Chrome settles it, and no
browser was allowed now. If it shows 200x100 there, the cell belongs in the
existing list of references the browser itself does not reach
(`wpt-not-applicable.mjs`), which the gate owner decides.
iOS: painting it like web and Android scores .9209, the same as today.
Verdict skip. One minute in a browser is worth doing.

## 57.48a Generated boxes with a position
Cells: css-anchor-position/anchor-function-chain-pseudo-elements ios f .9489,
android f .9481. Web is right.
Picture: five green 50x50 boxes in a row are missing; only the frame is drawn.
Cause (confirmed): the document has the boxes as raw `pseudos` with
`position: absolute; left: calc(anchor(--box right) + 10px)`. Two stops:
`content/PseudoGeneratedBox.kt` `claim` (and `PseudoBoxBridge.swift`) needs a
declared block-level `display` (gate 1) and refuses `position` on purpose (gate 2,
file header). And nobody resolves the anchor: `post-load-extract.mjs` reads the
live geometry with `getComputedStyle(el)` for elements only.
Fix: (a) in the extractor, for a generated box whose computed position is absolute
or fixed, read `getComputedStyle(el, '::before' / '::after')` and write used px for
top, left, width, height; (b) in both bridges accept `position: absolute|fixed`
with px insets, treat it as block-level (CSS 2.1 §9.7), and let the synthetic child
go through the normal absolute path. A pseudo without `content` paints nothing.
Files: `tools/titan/post-load-extract.mjs`, `content/PseudoGeneratedBox.kt`,
`StyleEngine/content/PseudoBoxBridge.swift`, and the `PseudoBoxFold` twins.
Reach, all documents with a positioned pseudo (5):
- anchor-function-chain-pseudo-elements: target.
- anchor-fieldset-001 (P .9966/.9628/.9629): purple square missing on natives, at
  the wrong place on web. Gets better, stays not quite right (legend).
- anchor-name-multicol-003 (P 1/.9804/.9598): red boxes on every platform, web
  included. Gets four green boxes, but the anchors are also wrong: stays wrong.
- anchor-position-multicol-002 (ios f .9175, android f .9381): 13 pseudos; the
  fragments are wrong too. Not claimed.
- before-dynamic-display-none: `display: none`, must stay undrawn. **Trap**: gate 1
  must still refuse it, or the word FAIL appears on two passing cells.
Watch anchor-name-multicol-003 android (.9598, within .01).
Sim .9989 ios, .9981 android. Turns: ios .75, android .75. The loss is for the
extractor half: a pseudo's computed inset has not been tried in this pipeline.
Risk medium-low. Tests: five computed lefts 0, 60, 120, 180, 240; the claim with
position; no claim for `display: none` or missing `content`.

## 57.50 `css-anchor-position/anchor-position-005`
Cells: ios f .9419; android P .9889 is a false pass (red visible).
Picture: iOS shows the whole red square, the anchored green box 72 px too low and
the second inline block on a second row. Android shows the top half of the red.
Three faults, all traced.

### 57.50a iOS keeps a nested absolute box in its static parent
`Renderer/FixedHoist.swift` `strippingFixedDescendants` lifts fixed boxes only
(plus one column-spanner case). CSS 2.1 §10.1 rule 4: with no positioned
ancestor the containing block is the page. Compose does this in
`CanvasRootHoist.shouldHoistToCanvasRoot`. Old queue item 6(e); the blocker its
comment gives is not real.
Fix: use the Compose rule: absolute, some inset, no positioned or transformed
ancestor, **and no clipping ancestor**. Swift has no twin of
`establishesUnescapableClip`; it has to be ported.
Files: `Renderer/FixedHoist.swift`, a small clip helper, `FixedHoistTests.swift`
(one row says EXPECTED-DIVERGENT and has to flip).
Reach: 11 documents. Repaired: CSS2/abspos/remove-block-between-inline-and-abspos
(ios P .9625, red visible, sim .9974) and css-anchor-position/anchor-name-005 (ios
P .9643, red, sim .9991). Partly better: anchor-position-multicol-008 (P .9699).
Must not move: css-masking/clip-path/clip-path-blending-offset (P 1, needs the
clip rule) and css-transforms/backface-visibility-hidden-003 (P .9992, needs the
transform rule). Harmless: flexbox_absolute-atomic, display-contents-state-change-001,
two offscreen capture tests. CSS2/css21-errata/s-11-1-1b-005 stays failing.
Turns: anchor-position-005 ios .85. Sim with this fix alone .9699: it would pass
with red on the left. Do 57.50b with it: sim .9974.

### 57.50b The packer adds a space between boxes that touch
`InlineAtomFlow` puts a fixed 4.5 px between two inline blocks
(`UAWidgetIntrinsics.ATOM_GAP_PX`, `layout/InlineFlowLayout.kt:109`;
`Renderer/InlineAtomBlockLayout.swift:138`; root rows through `ROOT_ATOM_GAP_PX`).
The document already says where a space is: `meta.role: "ws-after"`.
100 + 4.5 + 100 does not fit in 200, so the second box wraps.
Fix: gap 0 after a box without `ws-after`. On Android also place the row
mirrored under RTL (`place` is used today; SwiftUI mirrors by itself).
**css-multicol/baseline-008 is a false pass by the same fault** (ios P .9804,
android P .9798): two green bars with a white slit instead of one square. The
source has no white space between the two boxes.
Reach: 8 documents besides color-layers-no-blend-mode: anchor-position-005,
baseline-008, has-style-sharing-003 to -006 (P 1; the second box is invisible),
appearance-auto-non-html-namespace-001 (all invisible), anchor-center-overflow-005
(not scored). The six scored sources other than the target were read: none has
white space between the two boxes, so the missing role is right in all of them.
Sims: Android 005 .9967. Turns none alone; false passes: android 005 and
baseline-008 on both natives = 3. Risk low.
Tests: gap per pair, exact fit 100 + 100 in 200, RTL order on Android.

## 57.55 Properties the converter throws away

Method: each `[CSS Parser] Parsed N properties` line of `gradle-convert.log`
belongs to the component at the same place in `out/tmpOutput.json`. N equalled the
property count of that component for every component in all 30 sections, so the
lines before it can be given to a test. A 40-line script does this in seconds.
Two kinds: "removed" (name unknown) and "generic" (value not understood; it stays
in the document as `Generic`, and most readers ignore it).

### A. Removed by name
| Property | Tests | Explains |
|---|---|---|
| `text-decoration-inset` | text-decoration-inset-001 to -009, -011 to -016, -024, -025, inset-orthogonal-block-001 | See 57.19. Failing with it: 005, 006 (natives), 007, 008 (android), 011 (natives), 025 (all), orthogonal-block-001 (natives). The rest pass with a wrong underline length. Other causes are possible in the big failures |
| `column-height`, `column-wrap` | column-height-001 to -013 | See 57.32. Failing: 005 (web, ios), 009 (all) |
| `rule-color`, `rule-width`, `rule-style` | flex-gap-decorations-019 | **3 false passes**: red cross on every platform |
| `column-rule-inset-cap/junction-*`, `row-rule-inset-cap/junction-*` | flex-gap-decorations-029, -030 | 6 passes with rules 1 to 10 px too short or too long |
| `caret-animation` | 5 caret-color-*-shape-text-color tests, caret-shape-block-color-001 | nothing; the pictures of the two opened are right |
| `text-decoration-skip-spaces` | text-decoration-skip-spaces-001 to -004 | nothing; the value is the default, pictures right |
| `block-overflow` | discard-multicol-001, -003, -004 | nothing visible. The wrong pictures there (web "Line 7", iOS without columns) have other causes |
| `&` (nested rule) | anchor-fixed-pos-descendant | 3 false passes: the pink box is a nested `&::before` that the extractor does not flatten |
| `direciton` | anchor-center-overflow-001 to -004 | nothing; spelling error in the test, not scored |

### B. Declarations dropped as invalid (all correct)
`align-self: left` and `right` in 10 grid-abspos-staticpos-align-self tests;
`background: attr(*|bar type(*))` in attr-namespace-wildcard.

### C. Value not understood (`Generic`)
| Declaration | Tests | Explains |
|---|---|---|
| `align-self: safe end` | flex-abspos-staticpos-align-self-safe-003 | **web P .9818 is a false pass**: all four boxes in the wrong corner. Natives read it |
| `align-self: safe center` | flex-...-safe-001, -002; grid-...-safe-001 | flex pictures right (the box overflows, so it is the start side). Grid natives P .9853 are false passes: `justify-self: safe end` stays raw as well |
| `text-decoration-line: grammar-error` / `spelling-error` | the two *-error-color-001 tests | **6 false passes**: no marker drawn on any platform |
| `height: calc-size(auto, min(size, 100px))` | calc-size-flex-008 | natives P .98 / .9793 are false passes: 120 px high, not 100 |
| `min-height: calc(700px)`, `max-height: calc(2px)` | calc-height-table-1 | not the main cause of the two native failures: cells are not centred, and Android loses the second column |
| `continue: collapse` | line-clamp/continue-001 | false pass on all three (5 lines, or lines 2 to 4). Web may not support it: not claimed |
| `display: inline list-item` and `inline flow-root list-item` | first-letter-exclude-inline-marker, -inline-child-marker | part of 6 failing cells; `::first-letter` is the other part |
| `-webkit-text-stroke-*`, `-webkit-text-fill-color` | text-decoration-color | part of the native failures (.674 / .672) |
| `-webkit-box-decoration-break` | currentcolor-003 | failing for `::first-line` (57.17) |
| `anchor-scope` | anchor-fixed-pos-descendant, 6 unscored | see `&` above |
| `inset-inline-start: anchor(...)` | anchor-position-005 | nothing; the baked left wins |
| `-webkit-text-decoration` | text-decoration-dotted-001, -002 | nothing; `text-decoration` is there too |
| `caret-color` with two values, `display: revert/unset/absolute/caption`, `vertical-align: initial`, `border-*-radius: calc(-10px)`, `-webkit-clip-path`, `-webkit-locale` | 14 tests | no wrong pixel traced to them; not every picture was opened. (boundary-shaping-001 is a false pass on three platforms, "of / f / ice" on three lines, for another reason) |

The extract log also refuses `color-mix` values in color-mix-percents-02 and
angles in angle-units-001, and says it cannot run post-load for
overlay-transition-backdrop, -entry and backdrop-animate-002.

### 57.55a The report itself: take
A small tool that prints table A, B, C per run and marks what is new since the
last run. File: `tools/titan/dropped-properties.mjs` + test, called by the opening
run. The count check above must be part of it: if N differs, stop. Effort small, no pixels.

### 57.55b `rule-color`, `rule-width`, `rule-style`: take
css-gaps-1: each sets the column and the row longhand. Add three expanders (and
`rule`) next to `RowRuleExpander`, plus the names in `CssPropertyValidator`.
The three renderers already draw both families. Files: `ShorthandRegistry.kt`,
`CssPropertyValidator.kt`, one new expander file. Reach: 1 document. Turns none;
**3 false passes**. Risk very low. Tests: expansion, later `row-rule-color` wins.

### 57.55c Web gives known static values to the browser: take
`StyleBuilder.ts` `applyGeneric` passes only values with `var(`, `calc(` or
`calc-size(`. Let it also pass `align-self` with `safe` / `unsafe`, and
`text-decoration-line` with `grammar-error` / `spelling-error`, and still log it.
Do not open it for every property: `display: inline list-item` would add a
browser marker beside ours, and `display: absolute` tests the drop itself.
Reach: 6 documents plus one unscored (align-self 4 + 1, decoration line 2).
False passes: web safe-003 and the two web error-colour cells = 3. Risk low;
flex-safe-001/-002 and grid-safe-001 (web P 1) must not move.
Tests: the two properties pass, `display` does not.

### 57.55d Rule insets at caps and junctions: skip for now
Eight new longhands on the wire and in three renderers for 6 cells that pass at
.996 to .997 with small length errors. Correct, but dear.

## Notes for the planner
- The score cannot see red against green: `rgb(255,0,0)` and `rgb(0,128,0)` have
  almost the same grey. css-anchor-position/anchor-name-multicol-003 web scores
  **1** with red strips on both sides. Look at the pictures, not at the numbers.
- 57.50a and 57.50b belong together. 57.9a and 57.14 both edit `ComponentRenderer.kt`.
- css-anchor-position/anchor-position-005-print (f .878 on all three) was not
  looked into; it is not part of item 57.50.
- Only seven cells can turn in this area, about 4.2 by the odds above; most of
  the value is in false passes.
