# Miner brief: css-position, css-anchor-position, css-values (55 failing cells, wave55-final)

Method: read-only. Every failing test was looked at (reference, web, iOS, Android). "Sim" = the capture repainted by hand to
what the fix should draw, scored with the campaign's own `diffWebVsRef`. A sim is an upper bound: it does not prove the runtime
will draw that picture. Extractor claims were tested with patched scratch copies of `extract-fixture.mjs` over all 1373 scored tests.
Nothing was built, run on a device or rendered in a browser.

| # | cause | cells in share | honest wins | effort | confidence |
|---|---|---:|---:|---|---|
| 1 | `@media` blocks never applied, `calc()` in a media query | 6 | 6 | small | high |
| 2 | stray end tag stops the DOM walk | 3 | 3 (natives need 3) | small | high |
| 3 | coloured inline span fills the full width on natives | 4 | 4 | small | medium-high |
| 4 | page top frame band is not clipped | 3 | 3 | small | high |
| 5 | content is not inside the bordered root/body box | 15 | 7, +2 with an Android step | medium | medium |
| 6 | abspos table stretched between its insets | 2 | 2 | small | medium |
| 7 | button chrome ignores the stretched box | 2 | 2 | medium | medium |
| 8 | positioned `::before`/`::after` not painted on natives | 2 | 1 | medium | low |
| 9 | two root floats stacked, not side by side | 2 | 1 | medium | low |
| 10 | walls, instrument problems, not cheap | 16 | 0 | | |

Total honest expectation: 29 of 55, 31 with the Android step in 5.

## 1. `@media` blocks are dropped by the extractor

Defect: calc-in-media-queries-001/-002 paint a whole red page; the reference is green.
Cause: `tools/titan/extract-fixture.mjs` `parseCss` (l.1211) skips every at-rule. `mediaQueryListMatches` (l.391) already evaluates
queries against the 358x568 viewport but is used only for `@import`. `mqLengthPx` (l.288) returns null for `calc()`.
Cells: css-values/calc-in-media-queries-001 and -002, android/ios/web, all 0.9997 (colour veto).
Fix: before `const rules = parseCss(allCss)` (l.8982) inline the bodies of `@media` blocks that provably match; let `mqLengthPx` read
`calc()` of px terms, clamped at 0 as the spec requires for these features. A query the evaluator cannot decide stays dropped, as today.
Why it crosses: score is already 0.9997 and only the colour is wrong. In the patched copy the page background comes out green.
Risk: differential over 1373 scored tests: only these two documents change. No passing cell moves.
Prior: BACKLOG 3904 only counts them as an honest failure. Never attempted.

## 2. A stray end tag stops the DOM walk

Defect: attr-style-sharing-2 shows only an unstyled "green"; the reference has a green-backed "green" and a second line "not green".
Cause: the source is `<span data-foo="green">green</div></div><div><span>not green</div></div>`. `walkChildren`
(`extract-fixture.mjs` l.1716) breaks at the first `</`, and `adoptsUnclosedBody` (l.2116) refuses an unclosed span that holds only text.
Cells: css-values/attr-style-sharing-2 android 0.9857, ios 0.9857, web 0.9859.
Fix: skip stray end tags (HTML ignores them, except `</p>` and `</br>`); let an unclosed inline tag adopt a text-only body.
Why it crosses: the IR takes the same shape as attr-style-sharing-3, whose web cell scores 1.0. Web wins alone.
The native cells then have the defect of cause 3, so they need cause 3 as well (sim 0.9999 ios, 0.9996 android).
Risk: differential over 1373 tests: three documents change. This one; CSS2/borders/border-conflict-style-107 (stray `</col>`, the same
fix as mine-text-css2 #5, web 0.9381 with sim 0.9990); css-backgrounds/background-clip-color (passes x3), where only the
extracted REFERENCE tree changes and the test tree is byte-identical, so its captures cannot move.
Prior: none. Give this and mine-text-css2 #5 to one lane.

## 3. A coloured inline span fills the full width on natives (old item T8)

Defect: the green bar behind "green" is 358px wide instead of word-wide.
Cause: Compose `core/renderer/ComponentRenderer.kt` `blockFlowWidth` (about l.1545-1597) adds `fillMaxWidth()`. Its opt-out,
`layout/position/AtomicInlineShrinkToFit.kt` `suppressesBlockAutoWidth`, only knows DECLARED inline-block/flex/grid, and a `<span>` has
no Display on the wire. SwiftUI `Renderer/ComponentRenderer.swift` `wptBlockFlowFillWidth` (about l.1150) has the same hole.
Cells: css-values/attr-style-sharing-1 android 0.9447, ios 0.9445; attr-style-sharing-3 android 0.9513, ios 0.9515 (colour veto).
Fix: extend both guards to UA inline tags (`meta.sourceTag` span, a, b, ...) that have own text, no Display, and a visible
background or border, and whose parent has no text run that already inlines them.
Why it crosses: sim -3 0.9999 / 0.9996. Sim -1 is 0.9835 / 0.9837 with the hug only: "not green" would still sit on
the next line instead of the same line, yet it passes. With the row fixed too: 0.9996 / 0.9993.
Risk (census of the narrow rule): passing natives CSS2/abspos/static-inside-inline-002 (0.9617/0.9622, thin) and -003 (0.9967/0.9974),
css-text/boundary-shaping/boundary-shaping-005 (0.9774 on both). Failing cells that would also move: contain-content-004,
display-flow-root-list-item-001, text-decoration-inset-025, hanging-punctuation-inline-bound-001, inline-box-border-vlr-001,
and the four checkbox/radio-appearance-native-vertical documents.
Prior: BACKLOG 3790-3797 (T8, wave 52 near-miss list). Never staffed.

## 4. The top frame band of the page is not clipped

Defect: anchor-center-no-default's first text line lies above the viewport. The reference shows only the second line ("viewport"); all
three captures also paint the first line, inside the 16px top frame.
Cause: the composed canvases clip only the inline axis. Web: `composedIcbStyle.overflowX: 'clip'` in
`apps/web-harness/src/ui/ComposedCaptureGallery.tsx` (about l.1242). Android: `clipRect(top = -COMPOSED_ICB_CLIP_VERTICAL_SLACK_PX)` in
`ScreenshotCaptureScreen.kt` (about l.1938) with `core/renderer/WptCaptureMode.kt` `composedIcbClipBandPx`. iOS: `WPTCanvas.IcbClipBand` in
`CaptureCanvas.swift` (about l.974) and `Renderer/WPTCaptureMode.swift`. The written reason for leaving the block axis open is about
the BOTTOM; nothing above y=0 can ever be in a reference.
Cells: css-anchor-position/anchor-center-no-default android 0.9865, ios 0.9864, web 0.9865.
Fix: clip the top at y=16 and keep the bottom open. On web use `clip-path: inset(0 ...)`, not `overflow-y` (it would clip the bottom).
Why it crosses: sim 1.0 web, 0.9996 ios, 0.9996 android.
Risk: ink census of the top band over all captures. 14 passing cells have ink there and all move toward their reference:
CSS2/abspos/static-inside-inline-002 x3, css-grid/.../grid-abspos-staticpos-align-self-img-last-baseline-001 and -002 web,
css-text-decor/text-decoration-style-multiple x3, css-transforms/backface-visibility-hidden-003 web,
css-view-transitions/content-with-transform-new-image web+android, filter-effects/backdrop-filter-scale-transform x3. A web `clip-path`
also makes a stacking context, which can matter to blend and backdrop tests: check those. Pins to edit: ComposedCanvasIcbClip.test.tsx,
ComposedCanvasIcbClipSourceTest, ComposedIcbClipTest.
Prior: wave 52 Fix A (BACKLOG 1767-1800) did the inline axis only.

## 5. Content is not inside the root or body box that has a border

Defect: calc-size-no-body-height-quirk-001 draws the body border as a flat 6px line with the text outside it. The
root-element tests draw an empty dashed frame with the text and squares outside it.
Cause: the body-root is emitted as an empty SIBLING of the content. `shouldSlotBodyChildren` (`extract-fixture.mjs` l.9799) nests content
only when the body declares an absolute height (`bodyDeclaresAbsoluteHeight`, l.9657).
Cells likely after the slot fix (7):
- css-values/calc-size/calc-size-no-body-height-quirk-001 android 0.9053, ios 0.9061, web 0.9053. Sim 0.9984 / 0.999 / 1.0.
- css-position/position-fixed-root-element-flex and -grid: web 0.8456 each, ios 0.8467 each. Sim about 0.9955 web, 0.994 ios. That sim
  partly borrows reference glyphs, so treat it as an upper bound.
Two more with an Android step: position-fixed-root-element-flex and -grid android 0.7120 each (sim 0.9954). Android draws the root
frame 10px tall. By reading (not run): the harness provides `ContainingBlock(widthPx = ...)` with no `heightPx`
(`ScreenshotCaptureScreen.kt` about l.1993) and `CanvasRootHoist.Host` does not add it, so `AbsposInsetStretch.inject` cannot
stretch a hoisted root between top and bottom. Fix: supply the ICB height for hoisted roots, for the stretch only.
Census: these four root tests are the only boxes in the corpus with that shape, so a stretch-only change touches nothing else.
Zero expected, 6 cells: position-absolute-root-element-flex and -grid, each android 0.7222, ios 0.7626, web 0.7619. The best sim is 0.903. Their
reference is 635px tall with the bottom border about 35px lower than in the fixed variant, because
`capture-browser-ref.mjs` measures scrollHeight 603 (body `min-height:100vh` inside `html{top:30px}`) and re-renders with that taller
viewport. A page-height feedback in the instrument; it needs a reference re-freeze decision, not a runtime fix.
Fix sketch: add "root bag has a visible border" to the slot trigger, with two details: (a) drop `display:flex/grid` that came from
`<html>` when slotting, because body is its single item and the slotted children would otherwise become a row; (b) give the
slotted root min-height 100vh as the reference does, but not when the body declares a height (calc-size must hug its text).
Risk: exactly 6 documents have a bordered body-root: the five above plus css-writing-modes/inline-box-border-vlr-001. All six fail on all
platforms, so no passing cell is touched. Do not widen the trigger.
Prior: wave 17 created slotting; wave 30 tried slotting UNSIZED bodies and natives regressed (text-decoration-inset-001/002, 0.97 to
0.81), hence the border-only trigger. Overlaps mine-writing-modes #4: one lane.

## 6. An absolutely positioned table is stretched between its insets (old item T11)

Defect: position-absolute-center-007: green block is 100x200 and covers the text; the reference is 100x100, centred.
Cause: `AbsposInsetStretch.kt` `resolve()` (and `AbsposInsetStretch.swift`) sizes an auto-height TABLE to cb minus insets. CSS 2.1
tables keep their content height. `AbsposAutoMargin` then has nothing to centre.
Cells: css-position/position-absolute-center-007 android 0.9445, ios 0.9451. Sim 0.9974 / 0.9967.
Fix: never stretch a table with auto height on the block axis, then centre it from its measured height when both block margins are auto. iOS
`VAutoFrameModifier` appears to centre already; Compose has only a horizontal auto-margin alignment and needs the vertical one.
Risk: the only absolutely positioned table in the corpus with both top and bottom and no height. absolute-tables-016 has an explicit size.
Prior: BACKLOG 3801-3806. Never staffed.

## 7. Button chrome ignores the stretched box

Defect: semi-replaced-stretch-button: the button stays at its text size in the top-left corner; the reference fills the box.
Cause: `ComponentRenderer.kt` about l.3258 mounts `UAWidgets.Render(spec)` and `ComponentRenderer.swift` about l.3274 mounts
`UAWidgetView(spec:)`. Both draw at `UAWidgetsGeometry.intrinsicSize`, whatever the box is.
Cells: css-position/position-absolute-semi-replaced-stretch-button android 0.9843, ios 0.9783 (ink-ratio veto; similarity already passes).
Fix: for BUTTON, when the used box is definite, draw the chrome at that box and centre the label. Same work as mine-requeued #6: one lane.
Risk: every button in css-ui with a declared size. Limit to out-of-flow boxes with both insets if the wider form moves passing cells.
Also in the family, 0 expected: position-absolute-semi-replaced-stretch-input android 0.4555, ios 0.4425; -other android 0.4685, ios 0.4623. They also
need rows of inline-block roots, default "Submit"/"Reset" labels, password dots, a date control, progress, meter, fieldset and label.
Prior: target-picker-tried.tsv 24-26 (wave 54 L4, reverted: a content-band unit, a different idea). Wave 55 stretched the
Android outline and moved -button from 0.9739 to 0.9843 (BACKLOG 602-608); the control itself was left.

## 8. Positioned `::before`/`::after` boxes are not painted on natives

Defect: anchor-function-chain-pseudo-elements: the reference has a row of green squares; the natives draw no generated box.
Cause: two parts. The `pseudos` bucket carries the raw `left: calc(anchor(--box right) + 10px)`, because `post-load-extract.mjs` bakes
geometry for elements but not for pseudos. And `content/PseudoGeneratedBox.kt` (twin PseudoBoxBridge.swift) refuses any bucket that
declares `position`, on purpose, as its header says.
Cells: css-anchor-position/anchor-function-chain-pseudo-elements android 0.9481, ios 0.9489.
Fix: bake used px `left`/`top` for pseudos with `getComputedStyle(el, '::before')`, then admit an absolute, empty-content pseudo with
px width, height and offsets.
Risk: five documents carry positioned pseudos. Passing natives: anchor-fieldset-001 (0.9629/0.9628), anchor-name-multicol-003 (0.9598/0.9804),
before-dynamic-display-none (0.9979/0.9991). Admit px offsets only: the multicol ones use percentages and stay refused.
Honest value: 1. If all boxes land it should pass (web is 1.0), but nothing was simulated and the bridge is new ground.
Prior: only a mention in a wave 50 lane note as "does not move".

## 9. Two root floats stack instead of sitting side by side

Defect: ch-unit-001: two 101px pieces should be adjacent; natives stack them and the second fills 358px. Android also loses the
stretched span, since a `10ch` height is not published as a containing-block height.
Cause: the harness root loop does not use the runtime float packer (`ScreenshotCaptureScreen.kt` root Column, `ComposedRootInlineFlow.kt`,
`CaptureCanvas.swift` about l.794); an auto-width root float is not shrink-to-fit.
Cells: css-values/ch-unit-001 android 0.8229, ios 0.8235.
Honest value: 1 (ios more likely). Web itself scores only 0.9779 because the bold text wraps differently, so the margin is thin.
Same cause as mine-tables-display-flex-grid #6; do it there. Prior: none for this test.

## 10. Not cheap, instrument problems and walls (0 expected)

- calc-height-table-1 android 0.8989, ios 0.8742. Cell text is drawn at the top; the reference centres it (UA `vertical-align: middle` on td).
  Borders are too dark on natives and Android loses one column. Would touch many passing table cells. Not simulated.
- anchor-position-005 ios 0.9417. Two defects: two inline-blocks in an RTL block stack instead of sharing a line, and SwiftUI's overlay
  reads physical `left` as leading under RTL (same as dir-style-02a in mine-requeued #4). Android passes at 0.9889 while still
  showing about 5000 red pixels, so a win here would be a degenerate pass.
- anchor-position-005-print android 0.8778, ios 0.8778, web 0.8783. The reference omits a 30px spacer that a page break swallows. A print
  test in a screen capture: exclusion candidate.
- anchor-position-multicol-002 android 0.9381, ios 0.9175; anchor-position-multicol-007 ios 0.9398; anchor-position-grid-001 ios 0.9069.
  Boxes must be split across columns. The wire carries one unfragmented rectangle per box (002's inner anchor is 72x320), so natives
  place it wrongly and red or yellow shows. grid-001 iOS also has its targets one column off. BACKLOG records 007 Android as a red-ink wall.
- anchor-position-multicol-nested-001 android 0.9688, ios 0.9703. Similarity passes; the ink-ratio veto fires (2.03 and 2.08). The green bars
  are missing because the extractor stops at DOM depth 5 (`extractBodyTreeNested`, mine-break-multicol #8). Restoring them unsplit adds
  a wrong bar, and web passes today only at ratio 1.98, so the deeper walk could also break web. BACKLOG 4048 proposes a metric change;
  that is not a fix.
- position-absolute-root-element-flex/-grid x3 (6 cells, listed in 5) and semi-replaced-stretch-input/-other natives (4 cells, listed in 7).

## Cells not fully explained

- calc-height-table-1: only the top part of the page was compared closely; the dark border colour was not traced to a symbol.
- anchor-position-005 ios: why the two inline-blocks are refused by the inline packer was not pinned down.
- anchor-position-grid-001 ios: the one-column offset was not traced to a symbol.
- Android root frame height in 5: the cause is read from code, not observed.
