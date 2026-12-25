# Queue items from the wave-56 lane notes, part C

Sources: the notes of `inline-runs`, `vertical`, `multicol`, `headings-fonts`, `replaced-caret`, `instruments`, `corpus-run`
(`tools/titan/results/wave56-<name>/_note.md`) and the four repair notes (`tools/titan/results/wave56-repairs/`, files R1 to R4).

- Checked against the code at 1a670f2e and against the captures and per-test documents of `wave56-probe`. Causes marked
  "read in the code" or "seen in the document" were checked for this list; "not traced" means nobody knows yet.
- `wave56-probe` ran BEFORE the four repairs (39bb8618, ae9c294b, bde059a6, e9167c38, ecff0d69, d340c49d). Cells marked (R)
  must be read again in the closing run before their score is copied.
- "P, wrong picture" = the cell passes but the picture does not show what the test asks. Never count it as a fix.
- Picture labels come from `tools/titan/results/wave56-gate/stage2/wave56-probe/review/batch*.second.json`.
- Items are merged by cause, most promising first. The order is a judgement, not a forecast. No score below is promised.

## A. Renderer, converter and extractor items

### 1. Underlines on part of a run: the wire has no range, no inset and no owner for the offset (all three platforms)
- **Wrong:** in `the quick <u>brown</u> fox` the whole sentence is underlined, on web too. `text-decoration-inset`, the property
  these tests are about, does nothing anywhere. In -009 the web and Android pictures show one green line where the reference
  has a black and a green one, each under its own words.
- **Tests:** 18 scored tests use `text-decoration-inset`. Those with a wrong picture and a pass on every platform: -001 to -004,
  -009, -012, -013, -015, -016 (opened: 001, 003, 009, 012, 016; the others have the same document shape). -007 / -008 pass on web and iOS the same way.
  Failing: `wave56-probe css-text-decor/text-decoration-inset-005 ios f 0.9475`, `wave56-probe css-text-decor/text-decoration-inset-006 ios f 0.9483`, `wave56-probe css-text-decor/text-decoration-inset-005 android f 0.9444`, `wave56-probe css-text-decor/text-decoration-inset-006 android f 0.9468`.
- **Cause (seen in the documents and read in the code), two losses:**
  1. The converter drops the property: `text-decoration-inset` is not in `CssPropertyValidator`, so the log says "Removed invalid
     properties: text-decoration-inset" (43 times in the css-text-decor section). There is no IR property for it.
  2. The extractor's inline-chain collapse writes a partial wrapper into `_decorations` as `{line, color}` only. The words it
     covers, its offset, thickness, style and inset are gone (`DECORATION_MODIFIER_PROPS` says so).
- **Correction to the lane note:** it says iOS ignores the property. No runtime can see it.
- **Fix:** give each `meta.decorations` entry a start / end in the run's text plus its own inset, offset, thickness and style; parse
  `text-decoration-inset`; read both in `DecorationSpans.ts` (web) and `DecorationWire` + the row painters (`DecorationMetrics.swift`, `DecorationColorOps.kt`).
  With an owner per entry, `ownedUnderlineOffset` no longer has to stand down when a run has several underlines (-009).
- **Also low, cause not checked here:** `wave56-probe css-text-decor/text-decoration-inset-011 ios f 0.7865 / android f 0.6928`,
  `wave56-probe css-text-decor/text-decoration-inset-025 web f 0.4421 / ios f 0.437 / android f 0`.
- **Left on -005 / -006 after that:** iOS draws one straight line under the shifted words too, where the reference breaks it at the subscript;
  Android moves the line with the sup / sub. Android also needs item 9.
- **Risk:** medium. It is an additive wire change (spec 05 meta key, schema and three readers), and about 30 passing cells change picture. They should rise.
- **Evidence:** `wave56-probe css-text-decor/text-decoration-inset-007 ios P 0.9823` and `wave56-probe css-text-decor/text-decoration-inset-012 web P 0.9856` (both DEGENERATE);
  `tools/titan/results/wave56-headings-fonts/_note.md`; the older entry is "the underline-inset wall" in `docs/BACKLOG.md`.

### 2. `none` colour components are lost in gradients (all three platforms)
- **Wrong:** `gradient-none-interpolation`: two of seven bars are missing, no stop is split in two, the last bar runs from green to
  yellow instead of plain yellow. `gradient-analogous-missing-components-004`: boxes 3 and 4 are muddy (sRGB) instead of oklab.
- **Cells:** `wave56-probe css-images/gradient/gradient-none-interpolation web f 0.8199 / ios f 0.8175 / android f 0.8177`.
  P, wrong picture: `wave56-probe css-images/gradient/gradient-analogous-missing-components-004 web P 0.9782 / ios P 0.9748 / android P 0.9711`.
- **Cause (seen in the documents):**
  1. `ColorParser.parseRgbValue` and its siblings turn `none` into 0, and the wire keeps no trace of it.
  2. `color(srgb none 0 0)` gets no sRGB value at all, so the bar is not painted.
  3. A gradient without an `in <space>` gets no `interp`. css-images-4 makes oklab the default as soon as one stop is not legacy
     colour syntax, and `rgb(none 255 0)` is not.
- **Fix:** a "missing" marker on the colour in the IR; resolve it in the converter where possible (carry it from the neighbour, split a middle stop in two);
  write `interp: "in oklab"` in `BackgroundImagePropertyParser` when no method is written and a stop is not legacy syntax. Part 3 alone repairs -004 and needs no new wire shape.
- **Risk:** low for part 3 (search the corpus for non-legacy stops first), medium for the rest.
- **Evidence:** `docs/BACKLOG.md`, the queue entry "`none` colour components need an IR wire shape"; `tools/titan/results/wave56-converter-values/_note.md`.

### 3. `::first-letter` and `::first-line` never leave the extractor (all three platforms)
- **Wrong:** green first letters, bold or orange first lines and large first lines are painted in the normal style.
- **Tests:** 35 scored tests have a `::first-letter` rule, 16 a `::first-line` rule. Most pass because little ink is involved. Fails that
  need it: `wave56-probe css-pseudo/first-line-line-height-001 web f 0.6812 / ios f 0.689 / android f 0.6914`,
  `wave56-probe css-pseudo/first-line-and-marker web f 0.9679 / ios f 0.9739 / android f 0.9725`.
  P, wrong picture, new in this wave: `first-letter-005` ×3, `first-letter-skip-marker` ×3, `first-line-inherited-no-transition` android and
  `first-line-inherited-with-transition` android (all css-pseudo). `first-letter-001` still shows a red box where the reference is green, and passes ×3.
- **Cause (read in the code):** `SUPPORTED_PSEUDO_ELEMENTS` in `tools/titan/extract-fixture.mjs` holds `before`, `after` and `marker` only.
- **Fix:** `::first-letter` can be baked as a coloured inline span on the first typographic letter; both native folds now accept a
  member with its own colour and background (wave-56 caret unit, `InlineSpanRing.admit(flat:)`). `::first-line` needs the browser's
  line break: take the first line from the settled page, as the bidi bake does.
- **Risk:** large extractor change, about 40 passing tests in reach. Do `::first-letter` alone first. Only a few cells flip; the value is correctness.
- **Evidence:** `docs/BACKLOG.md` queue entry (087); `tools/titan/results/wave56-repairs/R1-lists.md`.

### 4. first-letter-exclude-*: body margin in `em`, unread `display` values, wrong counter (all three platforms)
- **Wrong:** the three pictures stand too far left (60 px in the block-child test, 80 px in the two inline ones). In the inline tests "item" and "after" are
  printed over each other (web, iOS) or "after" is missing (Android), the "marker" text is missing, and the second number is `2.` where the reference has `3.`.
- **Cells:** `wave56-probe css-pseudo/first-letter-exclude-inline-marker web f 0.8317 / ios f 0.8329 / android f 0.8458`,
  `wave56-probe css-pseudo/first-letter-exclude-inline-child-marker web f 0.7354 / ios f 0.737 / android f 0.7549`, `wave56-probe css-pseudo/first-letter-exclude-block-child-marker web f 0.838 / ios f 0.8408 / android f 0.8436` (R).
- **Causes, each checked:**
  1. `body { margin-left: 5em }` arrives without px, and `resolveCanvasMargin` (web), `resolveComposedCanvasMargin` (Android) and `UABlockMargin.canvasBodyMargin` (iOS) accept px only, by a written rule.
     Best place: the converter. `BorderWidthContext` already carries the font size down the tree for border widths; do the same for the body's margins. These three documents are
     the only ones with an `em` body margin, so nothing else moves. (The kdoc in `ScreenshotCaptureScreen.kt` still counts `inline-box-border-vlr` among them; that one arrives in px now.)
  2. `display: inline flow-root list-item` and `inline list-item` are unmapped and reach the runtimes as `Generic`. The converter has no such value.
  3. The inner `display: list-item` boxes do not count.
- **Risk:** low for cause 1, but it flips nothing alone. Expect 0 passes until 1, 2 and item 3 are in.

### 5. `column-height` and `column-wrap` are not modelled (all three platforms)
- **Wrong:** column-height-005 is a strip beside red instead of a green square; column-height-009 has one tall column (web: one row of columns) instead of three rows.
- **Cells:** `wave56-probe css-multicol/column-height-005 web f 0.9476 / ios f 0.9459`,
  `wave56-probe css-multicol/column-height-009 web f 0.9092 / ios f 0.8475 / android f 0.8541`.
  P, wrong picture: `wave56-probe css-multicol/column-height-005 android P 0.9966`, half red.
- **Cause (seen in the convert log):** the converter removes both properties as invalid; 13 scored tests use them.
- **Fix:** two IR properties and parsers; web can then hand them to the browser. Check first whether the capture Chromium knows them (not known). If yes, web is
  nearly free. On the natives the height goes into `MulticolSlicePlan` / `MulticolRunFragmentMeasure`; rows of columns need a new placement.
- **Risk:** column-height-001 / 002 / 003 / 004 / 006 / 007 / 008 / 010 to 013 pass today without it (001 and 010 web at 0.9559, thin).
- **Evidence:** `tools/titan/results/wave56-plan/mine-break-multicol.md` section 9 (not staffed in wave 56).

### 6. A parent's `max-height` does not limit vertical text (iOS and Android); transparent text is painted black
- **Wrong:** in `available-size-001 / 003 / 005 / 012 / 013 / 014 / 017 / 018` the line should wrap so that a green box covers a red one. On iOS the green box lands lower and the
  red one shows; on Android a red box shows and no green one (-005 and -014 android were not reviewed this wave). iOS -011 prints its letters in one column instead of side by side.
  In all of them a black `0` is drawn although the text is `color: transparent`.
- **Cells:** P, wrong picture: `wave56-probe css-writing-modes/available-size-001 ios P 0.9742 / android P 0.9818` and its siblings.
  Failing: `wave56-probe css-writing-modes/available-size-011 ios f 0.9316` (R).
- **Cause:** `VerticalInlineAxis.orthogonalBudget` takes the nearest definite height or the viewport, and its own comment says that `max-height` is published by neither
  native. The black text is not traced: the document carries the colour with alpha 0 on the parent.
- **Fix:** publish the parent's `max-height` as the vertical wrap limit only, never as a definite height for percentages. Look at the inherited transparent colour separately.
- **Risk:** the passing siblings are in reach; the change should only remove red.
- **Evidence:** `tools/titan/results/wave56-vertical/_note.md` "For the next wave".

### 7. Vertical boxes: content that is not one plain line of text (iOS and Android)
One mechanism is missing: a vertical line that holds inline boxes, markers or children. Seen in:
- `wave56-probe css-writing-modes/direction-upright-002 ios f 0.595 (R) / android f 0.5751 (R)`: no cell backgrounds, no ruby, wrong frame colours, one box per row.
- `wave56-probe css-text-decor/text-decoration-inset-orthogonal-block-001 ios f 0.7446 (R) / android f 0.8168 (R)`: a box holding words and a child box is not turned on iOS; both underlines are missing. (Web is repaired
  by bde059a6 in a web probe, 0.7469 to 1; confirm.)
- `wave56-probe css-counter-styles/counter-style-at-rule/disclosure-styles ios f 0.6708 (R) / android f 0.673 (R)`: the bullet stands beside the middle of its item instead of before the first letter; it needs a vertical `ListMarkerRow`.
- `wave56-probe css-writing-modes/inline-box-border-vlr-001 ios P 0.9688` (wrong picture), `wave56-probe css-writing-modes/inline-box-border-vlr-001 android f 0.9364`: the span's `border-left: 20px` makes its line 20 px wider. A border in the block direction of an inline box
  must not grow the line (CSS 2.1 10.8.1). Android also draws the first box over the full width.
- `wave56-probe css-gaps/flex/flex-gap-decorations-031 android P 0.9609 / ios P 0.9607` and -032: in a `vertical-rl` box with a declared width the text stands at the left edge, not the right.
  Smallest of the five: place the run through `VerticalFlowStart` at the call site of `VerticalRotatedTextRun` (Compose) / `VerticalRotatedRunModifier` (iOS).
- **Risk:** the edge fix also reaches `ch-units-vrl-001..008` and `hyphens-vertical-001` (vertical-rl text with a declared width); the others are failing tests of low score.
- **Evidence:** `tools/titan/results/wave56-repairs/R2-vertical.md`, `tools/titan/results/wave56-vertical/_note.md`.

### 8. Left and right borders swap under `direction: rtl` (iOS and Android)
- **Wrong:** in `abs-pos-border-offset-003` the fifth blue box (both natives) and the sixth (Android) stand 10 px too far left.
- **Cells:** P, wrong picture: `wave56-probe css-writing-modes/abs-pos-border-offset-003 ios P 0.9926 / android P 0.9853`. The same tests with more cases fail:
  `wave56-probe css-writing-modes/abs-pos-border-offset-001 ios f 0.9063 / android f 0.906`, `wave56-probe css-writing-modes/abs-pos-border-offset-002 ios f 0.8368 / android f 0.8395`.
- **Cause (read in the code):** the border band uses reading-direction edges: `StyleApplier.borderBandInsets` / `borderContentInset` (Compose, `padding(start, end)`) and `AllBordersConfig.bandInsets` (iOS, leading / trailing).
  A physical `border-left` therefore lands on the right under rtl. That this is also what is wrong in -001 / -002 was not checked;
  there the narrow gate of `VerticalBlockStartChild` refuses the containers too.
- **Fix:** make physical border sides physical in the band and in the painter; keep logical sides logical. It is a global rule, so change both together.
- **Reach:** 8 of 1435 documents have an rtl box with unequal left and right borders: these three, `css-flexbox/abspos/abspos-autopos-{htb,vlr,vrl}-rtl`, `css-grid/abspos/descendant-static-position-002` and `-004`. The last five pass.

### 9. Android: absolutely positioned text does not wrap at the page width
- **Wrong:** the heading of `text-decoration-inset-005`, `-006` and `-009` runs off the right edge ("fox" is cut); the reference wraps it.
- **Cells:** `wave56-probe css-text-decor/text-decoration-inset-005 android f 0.9444`, `wave56-probe css-text-decor/text-decoration-inset-006 android f 0.9468`, `wave56-probe css-text-decor/text-decoration-inset-009 android P 0.9639` (wrong picture).
- **Cause (read in the code):** `ComponentRenderer.absposOverflowMeasure` measures an out-of-flow child with `Constraints()`, that is without any limit. CSS 2.1 10.3.7 gives such a box min(max-content, max(min-content, available width)).
- **Fix:** pass the available width as `maxWidth` when the child has auto width, no left+right pair, and text that can wrap. `CanvasRootHoist` already does this for one shape. iOS wraps these headings today.
- **Risk:** medium. Every auto-width positioned text box is in reach; boxes that overflow on purpose must keep doing so. Census first.

### 10. Android: columns do not receive content that overflows a short box
- **Wrong:** red stays where green should flow into the next column: the right half of `abspos-in-offset-relpos`, the right quarter of `abspos-multicol-in-second-outer-clipped`. Both came in as "gained" cells this wave.
- **Cells:** `wave56-probe css-break/abspos-in-offset-relpos android P 0.9966`, `wave56-probe css-multicol/abspos-multicol-in-second-outer-clipped android P 0.9966`, both HONEST_FAIL.
  On iOS the first shows the same red (`wave56-probe css-break/abspos-in-offset-relpos ios P 0.9706`, per the lane note); the second is right.
- **Cause:** in the first test the children of a `height: 0` box overflow it, and the slicing uses the box's own height. iOS slices such overflow only when `MulticolInkExtent` can prove it; Android never does.
  In the second an in-flow box with `margin-left: auto; width: 50%` does not show; why is not known.
- **Fix:** give Android the twin of `MulticolInkExtent` and feed it to `MulticolRunFragmentMeasure`; look at the second test on a device.
- **Risk:** `css-break/abspos-in-opacity-002` / `-003` were left out on purpose and pass. No cell flips: this removes false passes.

### 11. Columns do not split a grid between its rows (iOS and Android)
- **Wrong:** in `balance-grid-container` "Relevant Countries" stays below the address instead of moving to the second column.
- **Cells:** `wave56-probe css-multicol/balance-grid-container ios f 0.8845 / android f 0.8854`; web P 1.
- **Cause:** the container has one child, a grid, and neither native has a break point inside a grid.
- **Fix:** offer the grid's row edges as break points to the column plan (`MulticolRunFragment.runPlan`, `MulticolSlicePlan`). Row heights are known only after measuring, which Compose has and iOS plans before layout.
- **Risk:** low reach (this shape only), real work on iOS.

### 12. `writing-mode` written on the `<html>` tag is lost (all three platforms)
- **Wrong:** in `img-intrinsic-size-contribution-001` / `-002` the outer frame spans the page instead of hugging the picture.
- **Cells:** P, wrong picture: `wave56-probe css-writing-modes/img-intrinsic-size-contribution-001 web P 0.9623 / ios P 0.9613 / android P 0.9613`, same for -002. The Android passes are new this wave.
- **Cause (seen in the documents):** the tag is `<html style="writing-mode: vertical-lr">`. `propsForBodyRoot` in `tools/titan/extract-fixture.mjs` reads stylesheet rules only, and the wire carries no writing mode for the page.
- **Fix:** merge the root tag's inline style as the last `html`-scope declaration. Then a grid whose intrinsic width comes from a sideways image must work in each runtime.
- **Risk:** these two are the only scored tests with a style attribute on `<html>`. The scores may fall before the runtimes follow.

### 13. Inline boxes that still become blocks (all natives; first one also web)
- `static-inside-inline-002`: the green square stands about 100 px too high and the red one shows. `wave56-probe CSS2/abspos/static-inside-inline-002 web P 0.9601 / ios P 0.9593 / android P 0.9589`, wrong picture. Cause not traced.
- `attr-style-sharing-1`: "green" and "not green" stand on two lines, the reference has one: the page root stacks inline siblings. `wave56-probe css-values/attr-style-sharing-1 ios P 0.9835 / android P 0.9837`.
- `nth-child-of-has`: "ignored" drops to a second line (iOS) or is missing (Android). `wave56-probe selectors/invalidation/nth-child-of-has ios P 0.9845 / android P 0.9887`. Cause (read in the code): `InlineRunFold.flattenNestedRuns` and its Swift twin refuse
  empty spans nested more than one deep (`member-has-children`). Smallest of the three: admit members with neither text nor paint at any depth.
- iOS keeps an `HStack` with a gap for inline hosts whose members are spans; `RowHostBreaks` moved break-only hosts. No picture shows it now: `selectors/dir-style-01a` is FAITHFUL.
- Around an UNPAINTED parent the 4 px below a lone inline-block are still missing (`SoleInlineBlockStrut` is limited to painted parents on purpose).

### 14. Outside bullets of `display: list-item` boxes that are not `<li>` (iOS and Android)
- **Wrong:** all five bullets of `display-flow-root-list-item-001` are missing, and its grey box starts 20 px too far left; so are the two outer markers of `change-list-style-position-002` / `-003`.
- **Cells:** P, wrong picture: `wave56-probe css-display/display-flow-root-list-item-001 ios P 0.9831 / android P 0.9844` (web P 1), `wave56-probe css-lists/change-list-style-position-002 ios P 0.9949 / android P 0.995`.
- **Cause (read in the code):** `ListItemMarkerGate` (both natives) answers for `inside` only, because a marker in the content would push the text down.
- **Fix:** hang the marker outside the box; `ListMarkerOutsideHang` already does this for real lists.
- **Risk:** low; the tests pass today and should rise.

### 15. `contain: inline-size` is not applied (iOS and Android)
- **Tests:** 11 documents declare it. Failing on both natives: `wave56-probe css-contain/contain-inline-size-fieldset ios f 0.8686 / android f 0.8268`, `wave56-probe css-contain/contain-inline-size-legend ios f 0.8535 / android f 0.8427`,
  `wave56-probe css-contain/contain-inline-size-grid-auto-fit ios f 0.9551 / android f 0.9542`. That containment is the cause of these six was not checked.
- **Where:** `SizeContainment.{kt,swift}` leaves this value out on purpose; the lane found two passing css-contain tests with a wrong picture that it would change.
- **Fix:** measure those two and the three above first, then add the width axis.

### 16. Column-wrap flex containers with items wider than the line
- **Wrong:** `align-self-016`: the reference is a 200x200 green square; web and Android paint 200x100, iOS a green and a red 100x100.
- **Cells:** `wave56-probe css-flexbox/align-self-016 web f 0.9226 / ios f 0.9209 / android f 0.9202`.
- **Cause:** the lane note names iOS only (`ColumnWrapFillWidth` refuses an item wider than the container). Web is wrong as well, so look at the document first. Not traced.
- Items holding text also get no answer from `ColumnWrapFillWidth` on iOS; they need a measured width. No test in the run shows it.

### 17. iOS: right margin in `em` missing on page-level boxes
- **Wrong:** both bars of `has-style-sharing-001` / `-002` run 16 px too far right; the left margin is there.
- **Cells:** `wave56-probe selectors/has-style-sharing-001 ios P 0.9868`, `wave56-probe selectors/has-style-sharing-002 ios P 0.9868`; Android P 1.
- **Cause:** not traced. The document has `margin: 1em` on all four sides, unresolved. Found by the reviewers, not by the lane.

### 18. Arabic words baked as separate boxes (all three platforms)
- **Wrong:** `boundary-shaping-009` lines 5 to 8: the red and black word should join, but each keeps its unjoined letter forms. On Android the words of lines 1 to 4 also touch.
- **Cells:** `wave56-probe css-text/boundary-shaping/boundary-shaping-009 web P 0.9726` (wrong picture), `wave56-probe css-text/boundary-shaping/boundary-shaping-009 ios f 0.9086 / android f 0.7645`.
- **Cause:** the bidi bake writes one positioned box per word. A zero-width joiner was tried and does not help. The Android collision is another font's letter width, not a lost gap.
- **Fix:** keep words that touch in one shaped text with two colours. Separately, a word wider than its measured box should spill to the left: `runProperties` in `tools/titan/bidi-bake.mjs` must state `rtl` for all-Arabic words, and Compose must place the overflow left.
- **Risk:** the second part reaches 9 documents whose cells nearly all pass, and is known to move web pixels in `bidi-lines-001`. It wins no cell.
- **Evidence:** `tools/titan/results/wave56-repairs/R3-bidi.md`.

### 19. Hyphenation comes from three different dictionaries
- **Wrong:** `hyphenate-character-002`: Android paints hyphens although `hyphenate-character: ""` asks for none, and breaks "re-al"; iOS and web keep "tation" whole, iOS then cuts it as "tati/on".
- **Cells:** `wave56-probe css-text/hyphens/hyphenate-character-002 web f 0.9344`; P, wrong picture: `wave56-probe css-text/hyphens/hyphenate-character-002 ios P 0.964`, `wave56-probe css-text/hyphens/hyphenate-character-002 android P 0.9503` (HONEST_FAIL, thin).
- **Correction to the lane note:** Chrome does not break `ta-tion` here either. The reference spells the breaks out by hand, so web fails for the same reason as iOS.
- **Fix, Android only:** on `hyphens: auto` runs with a declared `hyphenate-character`, take the break points and let `PreBreakPipeline` paint the author's string; `HyphenateCharacterApplier` logs this as a wall because Compose has no such setting. Compose offers no way to read the points, so they would have to come with the document.
- **Risk:** low value. A correct Android picture would match web's, which fails.

### 20. Small and safe
- **Android column rule without a colour is gray.** CSS uses the text colour, and iOS does so since this wave. `config.ruleColor ?: Color.Gray` in `MultiColumnApplier.kt`. One document: column-height-009 (fails anyway).
- **An empty box under `column-fill: auto` moves whole to the next column; Chrome cuts it.** `monolithic` in `MulticolRunFragmentMeasure` and the same rule in `MulticolSlicePlan.run`. d340c49d lifted it for overfull balanced runs only. Risk: `css-break/background-image-006` android (P 0.9966, a red-square pass).
- **CSS-wide keywords reach the wire as `Generic`** for some properties: `display: unset` / `revert`, `position: initial`, `vertical-align: initial`. `direction: initial` is dropped too (`DirectionPropertyParser`). `writing-mode` and `text-orientation` are done (bde059a6). No failing cell was traced to these.
- **`caret-color` with two values is still `Generic`** (`CaretColorPropertyParser`); nothing reads it. Bar and underscore carets are not painted; no scored test shows a visible one.
- **iOS drops `text-underline-offset` on `double` / `wavy` lines** (`DecorationMetrics.reportBuiltInUnderline` logs it). No document has the combination.
- **A `font` shorthand on a table ROW** should reset an outer row's line-height in `tools/titan/table-row-inherit-bake.mjs`. No document has it.
- **Plain `rotate()` on an rtl element may be mirrored by SwiftUI**, as the vertical turn was before ecff0d69. Not examined; write one raster test.

### Failing cells the notes name, with no cause yet
Not an item each; look at the picture before staffing any of them.
- `wave56-probe css-multicol/column-balancing-with-span-and-oof-001 ios f 0.9452 / android f 0.9443` (web P 1): the balance pass refuses it, because its child declares no height and holds an absolutely positioned box.
- `wave56-probe css-break/block-in-inline-011 ios f 0.934` (Android and web pass): predicted to move in the multicol lane, did not.
- `wave56-probe css-text-decor/text-decoration-subelements-002 ios f 0.7988`, `wave56-probe css-text-decor/text-decoration-subelements-003 ios f 0.9043 / android f 0.9159` (web passes).
- `wave56-probe css-images/cross-fade-cross-origin-orientation.sub web f 0.9717 / ios f 0.9698 / android f 0.9682`: the image is missing on all three.

## B. Decision needed

### 21. Android has no Arial, no Times and another Arabic font
- **Wrong:** other widths and line breaks than the reference. iOS gained four cells from `InstalledNamedFonts.swift`; Android cannot follow, because the system ships neither family.
- **Cells:** `wave56-probe css-text-decor/text-decoration-dotted-001 android f 0.5459`, `wave56-probe css-text-decor/text-decoration-dotted-002 android f 0.5925`, `wave56-probe css-text-decor/text-decoration-inset-007 android f 0.8652`, `wave56-probe css-text-decor/text-decoration-inset-008 android f 0.8637`, and item 18's Android cell. That a font alone would pass them is not shown.
- **To decide:** may the Android test app carry free fonts with the same metrics, as it already carries the documents' own fonts? This changes the instrument, not the runtime, so it needs a yes before a lane takes it.

## C. Tools and process

### 22. Keep the Mac picture replay as a tracked tool
- Three lanes (`vertical`, `headings-fonts`, repair R2) each built the same thing and threw it away: the harness's `ComposedCaptureCanvas` compiled into the Catalyst test target, all 1435 documents rendered before and after in about 20 s, scored with `diffWebVsRef`. `multicol` did it on 131 documents with a copied canvas.
- **Value:** it gives the exact list of iOS pictures a change moves, without a device.
- **Limit, measured this wave:** on unchanged documents it agrees with the device to about 0.003, but not always where fonts or line boxes change: `text-decoration-inset-005` ios was predicted 0.9632 and measured f 0.9475; `text-decoration-dotted-001` ios predicted 0.9531, measured P 0.9764. Use it for reach, not for promises.
- There is no such tool for Android; its reach is still found by scripts over the documents.

### 23. Report the properties the converter throws away
- `PropertiesParser` prints "Removed invalid properties" into `gradle-convert.log` and nothing reads it. In `wave56-probe` it names `text-decoration-inset` (43 lines), `column-height` / `column-wrap` (13), `caret-animation` (6), `text-decoration-skip-spaces` (4, all four tests pass), `block-overflow` (3), and gap-rule shorthands and junction insets (3).
- **Fix:** collect the names per test in the converter step and list them at each opening gate. Items 1 and 5 would both be on that list.

### 24. Gradle does not know the corpus run
- `runtimes/compose/build.gradle.kts` declares `schema` and `fixtures` as test inputs, but not `tools/titan/corpus-run-of-record.txt` nor the run it names. After the pointer moves, the Compose corpus tests may be reported up to date without running.
- **Fix:** declare the pointer file and, when present, the named run's per-test documents as inputs. Until then use `--rerun-tasks`.
- **Evidence:** `tools/titan/results/wave56-instruments/_note.md`.

### 25. Native corpus counts change with runtime code
- `FloatAvoidPlanTest`, `OutOfFlowContainingBlockTest`, `PercentContentBoxBandTest`, `DynamicValueResolverTest` and their Swift twins run today's code over the recorded run. A red count after a lane lands may be right: read which document changed before writing a new number (9f4be74c did this once this wave).

## D. To read in the closing run
- `css-view-transitions/fragmented-during-transition-skips` ios, android (R4, d340c49d): must show the reference picture. If not, L1 `U8-final-dom` goes (`tools/titan/results/wave56-plan/PLAN.md`). The probe read ios f 0.8991, android f 0.9041.
- `css-pseudo/first-letter-list-item-dynamic-001` android (R1): the X must be back.
- `css-pseudo/first-letter-exclude-block-child-marker` ios, android (R1): readable, still failing; a fall to about 0.837 is expected and is not a loss.
- `css-lists/change-list-style-position-002` / `-003` ios, android (R1): passing pictures that change on purpose.
- `disclosure-styles` ios (R2): the replay says about 0.63 with a better picture. Judge the picture.
- `direction-upright-001` / `-002`, `available-size-011`, `text-decoration-inset-orthogonal-block-001` (R2), the last one also on web.
- At ship: move `tools/titan/corpus-run-of-record.txt` to the closing run and add that run to `FULL_BANNERS` in `tools/titan/red-square-census.test.mjs`.

## E. Named in the notes, dropped here
- **Upright letters painted twice on iOS** (`VerticalUprightTextFlowLayout`): fixed by e9167c38 (`UprightFallbackSlot`).
- **`text-orientation` not inherited on the natives:** fixed by e9167c38; the BACKLOG sentence saying otherwise is out of date.
- **Android units never drawn on a device** (inline runs U1 / U4 / U5, vertical U3 / U4, multicol U2 / U3): drawn in the probe; the predicted cells pass.
- **`text-decoration-dotted-001` / `-002` ios a toss-up:** passed, 0.9764 and 0.9753, FAITHFUL.
- **Hyphen break within a pixel of the limit on a device:** the 16 contain-body / contain-html documents did not change verdict; borders-006 / -007 android are FAITHFUL.
- **Compose caret band up to 3 px too tall:** `wave56-probe css-ui/caret-shape-block-color-001 android P 0.9976`, FAITHFUL.
- **iOS declared-`normal` line box losing `hyphenate-character-002`:** it kept its pass; what is left is item 19.
- **Local golden "final - PROJECTION" of `geometry.test.mjs` failing:** settled by 9f4be74c; it skips when the reference pictures were drawn again.
- **Test counts to restamp, merge conflicts, `expectations.json` missing carriers:** done while integrating (c57dd740, 1a670f2e, d1f43f7f).
- **`ch-units-vrl-007` / `-008`:** cannot pass as scored (the reference expects 63 px where the rules give 120); already recorded in `docs/BACKLOG.md`. `wave56-probe css-writing-modes/ch-units-vrl-007 web f 0.917`.
- **`courier new` and `times` on iOS:** left out or approximated on purpose; `line-through-vertical` ios passes at 0.9753, FAITHFUL.
