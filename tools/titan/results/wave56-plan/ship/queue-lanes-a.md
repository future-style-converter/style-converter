# Queue from seven lane notes, wave 56 (extract-reads, shadow-trees, transition-bake, list-markers, bidi-text, root-canvas, web-small)

Sources: `tools/titan/results/wave56-{extract-reads,shadow-trees,transition-bake,list-markers,bidi-text,root-canvas,web-small}/_note.md`, checked against the code at 1a670f2e, the repairs in `tools/titan/results/wave56-repairs/` and the reviewed run.

- All scores are from run `wave56-probe`; a line names the run once, for all the cells in it. The repairs 39bb8618, ae9c294b, bde059a6, e9167c38, ecff0d69 and d340c49d landed after it, so list, vertical-text and column cells may read differently in the closing run.
- P = pass, f = fail, n/s = not scored. "False pass" = the number passes, the picture is wrong. "(all)" = the same on web, iOS and Android.
- "Measured" = read from the pictures of the run (ink rows, colours) while writing this list. "Not traced" = the cause is unknown. Nothing here was run or drawn.
- Order: first what can turn the most cells for a known cause, then smaller or less certain work. Counts of false passes do not raise the score; they are given because these passes are not honest.

## A. Most cells

### 1. `view-transition-name: auto` is off in the browser that bakes transitions (all platforms, 9 failing cells)
- Wrong: the reference shows a green and a yellow square side by side on a purple page; ours stacks them on white.
- Cells: wave56-probe css-view-transitions/auto-name (all) f 0.555; css-view-transitions/auto-name-from-id (all) f 0.555; css-view-transitions/auto-name-from-id-shadow (all) f 0.5621.
- Cause: the names do not resolve, the transition ends at once, and `view-transition-bake.mjs` bails with `transition-not-frozen (active: true -> false)`. The shadow test is also refused by the shadow reader (`declined — view-transition`).
- Fix: first one short probe: does `--enable-blink-features=CSSViewTransitionAutoName` on the bake browser create the groups, and can the generated `-ua-auto-*` names be listed and read? If yes, list them in `inPageVtWalker`. If no, drop the item.
- Risk: the flag must stay on the bake browser, never on the reference browser. An earlier wave found `match-element` groups unreadable; the same wall is possible.
- Evidence: `tools/titan/results/wave56-plan/mine-view-transitions.md` item 7 (simulated from the boxes: 1.0). Nobody took it this wave, and the flag is not in `tools/titan/*.mjs`.

### 2. `::first-letter` and `::first-line` are never drawn (all platforms, 10 failing cells, 56 false passes)
- Wrong: the coloured letter, or the coloured or larger first line, has the plain text style.
- Failing cells: wave56-probe css-pseudo/first-line-and-marker web f 0.9679, ios f 0.9739, android f 0.9725 (cyan bars missing); css-pseudo/first-line-line-height-001 web f 0.6812, ios f 0.689, android f 0.6914; css-color/currentcolor-003 web f 1 (colour veto), ios f 0.7707, android f 0.7896; css-pseudo/first-letter-digraph ios f 0.932.
- False passes, measured: in 19 scored tests every coloured pixel of the reference is missing on every platform (56 passing cells plus the digraph cell above): css-display/display-contents-first-line-001, css-display/display-inline-dynamic-001, css-pseudo/first-line-insert-text-node-dynamic, and css-pseudo/first-letter- followed by 004, 005, background-image, background-image-dynamic, capitalize-supplementary-char, digraph, insert-text-node-dynamic, list-item-dynamic-001, punctuation-and-space, punctuation-dynamic, skip-empty-span, skip-empty-span-nested, skip-marker, with-before-after, with-quote, with-span.
- Cause: `SUPPORTED_PSEUDO_ELEMENTS` in `tools/titan/extract-fixture.mjs` holds only before, after and marker. The rule is dropped at parse time and no runtime has code for it.
- Fix, in two steps. (a) `::first-letter` on plain text with colour only: send the letter, with its punctuation, as a coloured inline run (`meta.runs`). (b) `::first-line`: web can emit a real rule; the natives need to lay the text out, cut the first line, and lay out again. That is a feature, not a repair.
- Risk: step (a) changes about 17 documents that pass today, for almost no score. Step (b) is what the failing cells need.
- Merge with the BACKLOG `::first-letter` item (ranked 0(m)). Its cell is outdated: css-pseudo/first-letter-005 now passes on all three with the green letter missing.
- Not part of this: css-pseudo/first-line-and-placeholder also loses its red text, but through `input::placeholder`. css-text-decor/text-decoration-color-selection-pseudo-01 needs `::first-line` and `::selection`.

### 3. Body margin in `em` is ignored, and `inline list-item` is not mapped (all platforms, 9 failing cells)
- Wrong: the lists stand 60 or 80px too far left.
- Cells: wave56-probe css-pseudo/first-letter-exclude-block-child-marker web f 0.838, ios f 0.8408, android f 0.8436; css-pseudo/first-letter-exclude-inline-child-marker web f 0.7354, ios f 0.737, android f 0.7549; css-pseudo/first-letter-exclude-inline-marker web f 0.8317, ios f 0.8329, android f 0.8458.
- Cause: the three readers of the body margin accept only concrete px by a written rule: `resolveCanvasMargin` / `bodyMarginLeafPx` (web harness `ComposedCaptureGallery.tsx`), `canvasBodyMargin` (Swift `ComposedRootStack.swift`), `resolveComposedCanvasMargin` (Android `ScreenshotCaptureScreen.kt`). These are the only 3 documents of the run with an `em` body margin.
- Fix: resolve the `em` in the extractor or converter, where the font size is known; then no runtime changes. The two inline tests also need `display: inline list-item` and `inline flow-root list-item`, which arrive as an unmapped generic value (only these two documents). On web the block-child test also needs item 4.
- Expect: the two natives of the block-child test are likely (the repair ae9c294b fixed the marker line; R1's offline mock-up at the right x scored .998). The six inline cells are uncertain. All three tests also ask for a green first letter `i` (item 2), so a pass would still have a wrong letter.
- Risk: 8 css-contain documents (`contain-*-dir`) carry `auto` body margins and pass; `auto` must stay as it is.
- Do not read a small fall of the block-child natives in the closing run (to about .837) as a loss: `tools/titan/results/wave56-repairs/R1-lists.md`.

### 4. Web harness puts the text of most elements in a block (web, 15 false passes, part of 1 failing cell)
- Wrong: a word that belongs on one line is stacked, one letter or box per line, whenever the text has a `::before`/`::after`, an inside marker or a `display: contents` neighbour.
- Cells, line counts measured: wave56-probe css-display/display-contents-before-after-001 web P 0.9701, -002 P 0.9712, -003 P 0.9701, display-contents-dynamic-before-after-001 P 0.9898, display-contents-details P 0.9724, display-contents-fieldset P 0.9708, display-contents-inline-001 P 0.9903, -002 P 0.9903, display-contents-td-001 P 0.9701, display-contents-whitespace-inside-inline P 0.9926; css-lists/counter-order-display-contents P 0.9715, counter-reset-reversed-pseudo-001 P 0.9867, -003 P 0.9936; css-pseudo/before-preceding-whitespace-dynamic P 0.9884; css-cascade/scope-pseudo-element P 0.9741. Also the last two lists of css-pseudo/first-letter-exclude-block-child-marker web f 0.838.
- Cause: `renderEmptyContent` in `apps/web-harness/src/sdui/ComponentRenderer.tsx` returns bare text only for widgets, `li` and `INLINE_ALLOWLISTED_TAGS`. Everything else goes through `PlaceholderContent`, a span with `display: 'block'`. Read from the code and the pictures, not tried.
- Fix: in WPT mode only, return bare text when the component has a before/after pseudo, computes to `list-item`, or computes to `display: contents`.
- Risk: every passing web cell with one of those shapes changes markup; run the web census first. The committed baselines are not affected (gate on `WPT_MODE`).

### 5. Inline neighbours are stacked in blocks on the natives (iOS, Android, 23 false passes, 2 failing cells)
- Wrong: the word PASS is drawn over 2 to 4 lines, or partly lost, where Chrome writes one line.
- False passes, measured, both natives: wave56-probe css-display/display-contents-before-after-001 ios P 0.968, android P 0.9692; -003 ios P 0.9691, android P 0.9703; -details ios P 0.968, android P 0.9693; -details-001 ios P 0.9849, android P 0.9851; -dynamic-before-after-001 ios P 0.9888, android P 0.988; -fieldset ios P 0.968, android P 0.9693; -inline-001 and -002 ios P 0.9892, android P 0.9886; -tr-001 ios P 0.9924, android P 0.992 (two table cells of two rows, one line in Chrome).
- Letters lost on Android, stacked on iOS: display-contents-first-letter-001 ios P 0.9907, android P 0.9937 and display-contents-first-line-002 ios P 0.9907, android P 0.9936 (only "P" is drawn on Android). Android alone: display-contents-td-001 android P 0.9753 (only "P").
- Failing: display-contents-fieldset-nested-legend ios f 0.9451, android f 0.9453 (two lines instead of one; whether this is the only fault was not checked).
- Cause: `ContentsUnboxing.isUnboxable` (both natives) keeps the box of a `contents` element that has a before/after pseudo; and once unboxed, the texts are separate block children, because the inline fold works on the runs of one host. The second half is an inference.
- Fix: unbox pseudos as first and last children, then join neighbouring inline texts of one block into one run. Same need as css-display/display-contents-dynamic-pseudo-insertion-001 (n/s).
- Risk: medium; `ContentsUnboxingTest(s)` pins the current refusal for the before/after tests on purpose.
- Note: `wave56-inline-runs/_note.md` U2 expected display-contents-first-letter-001 to become one line. The probe picture does not show it.

### 6. The reference capture grows the browser window to the page's own height (instrument decision, 6 failing cells)
- Wrong: nothing in our picture. A root box stretched by insets is 600px tall in ours and 635px in the reference.
- Cells: wave56-probe css-position/position-absolute-root-element-flex and position-absolute-root-element-grid, each web f 0.9073, ios f 0.9042, android f 0.9039. Box and text are right in all six.
- Cause: `tools/titan/capture-browser-ref.mjs` measures the document height, calls `page.setViewport` a second time with it, and the page lays out again in the taller window.
- Fix: a decision first (whether a reference may be laid out in a window our captures never have), then a taller screenshot without a new layout.
- Risk: it changes references, so it needs a census of which references move and a new freeze. Every score of a moved reference changes.
- Related: css-writing-modes/inline-box-border-vlr-001, whose reference body is 608px tall and cut at the bottom.

## B. Small, cause known

### 7. Android drops the 4px gap after an inside disc, circle or square (1 failing cell)
- Cell: wave56-probe css-lists/change-list-style-type-001 android f 0.9375 (ios P 0.9695). Measured: text ends at x 239 instead of 244. Also css-lists/change-list-style-position-001 android P 0.988.
- Cause: in the inside-marker Row of Compose `ComponentRenderer.kt` the gap (`ListMarkerSuffixGap.gapDp`) is a `padding` placed inside `markerSymbolPaint`, whose own `layout` reports the fixed `ListMarkerSymbolMetrics.boxWidth`. The gap never reaches the Row. iOS adds it as spacing and is right.
- Fix: put the gap outside `markerSymbolPaint`. `ListMarkerSymbolPaintTest` checks the paint alone, so the new test must measure the whole chain.
- Expect: a pass; the list-markers lane simulated .9649. Lowest-risk item of this list.

### 8. `lang` across closed shadow roots, and other refused shadow trees (all platforms, 3 false passes)
- Wrong: the reference has one 100px square; ours has a 25px strip missing (y 113 to 137, measured) on every platform.
- Cells: wave56-probe selectors/lang-pseudo-class-across-shadow-boundaries web P 0.9818, ios P 0.9804, android P 0.9794.
- Cause: the shadow reader refuses closed roots (`shadow: declined — closed-shadow-root` in the extraction log).
- Fix: record closed roots at `attachShadow` time in the page the extractor drives, then read them like open ones.
- Risk: low for the corpus (one scored test). Shadow trees whose slotted elements carry anchored pseudos would stay refused.

### 9. View transitions: a hidden snapshot is painted (all platforms, 6 false passes)
- Wrong: a stray 10px grey square, whose image pair the test sets to opacity 0.
- Cells: wave56-probe css-view-transitions/content-with-transform-old-image and content-with-transform-new-image, each web P 0.999, ios P 0.9987, android P 0.9987.
- Cause: the bake refuses the document (`non-uniform-snapshot`, 137 colours) and the second pass over the painted ink refuses it too, so the plain extraction keeps the element.
- Fix: leave out a snapshot whose group or image pair is fully transparent before judging whether the rest can be baked. No score to win.

### 10. View transitions: element still wrong after the page settles (4 false passes)
- wave56-probe css-view-transitions/element-stops-grouping-after-animation: web P 0.987, green square 11px too high; ios P 0.9639, android P 0.9639, no perspective drawn (100px box, Chrome 127 x 162; measured).
- Cause: on web probably the perspective origin: the reference body is taller than ours by its minimum height (inference). On the natives `perspective` on the body does not reach the root boxes beside it.
- wave56-probe css-view-transitions/inline-child-with-overflow-shadow android P 0.9849: the inline child is held to its 100px parent, Chrome and iOS draw 141px or more.

### 11. List margins inside a plain `div` (iOS, Android; 2 failing cells, 2 at risk)
- Wrong: the 16px top margin of an `<ol>` that sits in a `div` is missing; iOS also adds 16px before a nested list.
- Cells: wave56-probe css-lists/counter-list-item-slot-order ios P 0.9779, android P 0.9516 (0.0016 above the line); css-lists/counter-list-item ios f 0.7875, android f 0.7863 (also needs the whitespace between its lists).
- Cause: `UABlockMargin` (Swift) and `UaBlockChildMargins` (Compose) do not give the list its browser default under a non-root parent. The exact gate was not traced.
- Risk: 11 documents of the run have such a list without declared margins; look at each.
- Evidence: `tools/titan/results/wave56-plan/mine-pseudo-lists-counters.md` item 13.

### 12. Boxes generated beside text are not drawn (iOS, Android; 2 false passes)
- Wrong: the tomato "B" and "A" boxes before and after "Foo" are missing.
- Cells: wave56-probe css-cascade/scope-pseudo-element ios P 0.9767, android P 0.9749.
- Cause: `PseudoTextBridge.inlineRun` (Swift) refuses a pseudo with box declarations (width, height, inline-block, background); `PseudoGeneratedBox` on Compose does not take this one either.
- Fix: join such a pseudo to the text as an inline box, using the existing inline-atom layout.
- Risk: low; few carriers, no score to win.

## C. Larger, or cause not fully traced

### 13. Links with a background break onto their own lines (iOS, Android; 2 failing cells)
- Cells: wave56-probe css-cascade/scope-visited ios f 0.7929, android f 0.7912 (web P 1). Measured: 14 and 16 ink rows, Chrome has 7. Backgrounds also stretch across the page.
- Cause: the inline fold refuses coloured inline children inside `<a>`; which condition refuses was not traced (`InlineRunPlan`).
- The score fell this wave and both readers preferred the new picture, so the unit stayed (`tools/titan/results/wave56-plan/PLAN.md` section 10).

### 14. Joined Arabic letters are cut by the bidi bake (all platforms; 2 failing cells, 4 false passes)
- Wrong: each word is its own box, so letters that should join across the box edge take their separate form; the kashida mark at a line end is missing.
- Cells: wave56-probe css-text/boundary-shaping/boundary-shaping-009 web P 0.9726, ios f 0.9086, android f 0.7645; css-text/hyphens/hyphenate-character-005 web P 0.997, ios P 0.9654, android P 0.9664.
- Fix: one shaped text with two colours instead of two boxes. A zero-width joiner was tried by the lane and does not work.
- Android cannot pass by placement: its Arabic font is wider than Chrome's. `tools/titan/results/wave56-repairs/R3-bidi.md` accepts the words that now collide there; keep 3bf1b1a5.

### 15. Disclosure triangles (3 failing cells, expect 0 or 1)
- Cells: wave56-probe css-counter-styles/counter-style-at-rule/disclosure-styles web f 0.8651, ios f 0.6708, android f 0.673.
- Cause: `counter-style-author.mjs` does not bake an author style that extends `disclosure-open` or `disclosure-closed`, so its name reaches the runtimes as unknown. The natives have no disclosure marker at all, and `counter(…, disclosure-closed)` in a `::before` has no baked text.
- The repair ecff0d69 changed order and direction on the natives; it is expected to lower the iOS score (about .63) with a better picture. A vertical marker row is still missing.

### 16. iOS: rows 4px too high (1 failing cell)
- Cell: wave56-probe css-text/bidi/empty-span-001 ios f 0.9051 (web P 0.9999, android P 0.9879). All twelve rows start at y 68 instead of 72; the 20px pitch is right.
- Cause not traced: inline-block roots after a `<p>`. Likely one constant offset, so cheap once found.

### 17. iOS: anchored box at the wrong height (1 failing cell)
- Cell: wave56-probe css-anchor-position/anchor-position-005 ios f 0.9419 (web P, android P). The lower green box is misplaced. Not traced.

### 18. Static position of an absolute box inside an inline (all platforms, 3 false passes)
- Wrong: the green square is 100px too high and the red one shows.
- Cells: wave56-probe CSS2/abspos/static-inside-inline-002 web P 0.9601, ios P 0.9593, android P 0.9589.
- Cause not traced. A fix protects three passes that sit 0.01 above the line.

### 19. Vertical text: what these lanes left (iOS, Android, web)
- wave56-probe css-text/hyphens/hyphens-vertical-001 ios P 0.9685, android P 0.9588, both false: text mixed with `<br>` has no vertical path on iOS; Android draws no hyphen and ignores the forced break.
- wave56-probe css-writing-modes/inline-box-border-vlr-001 ios P 0.9688 (false), android f 0.9364: the borders of an inline box widen the line, which CSS 2.1 section 10.8.1 forbids.
- wave56-probe css-writing-modes/direction-upright-001 web P 0.9824 (top row false), ios f 0.5481, android f 0.4911, and -002 web f 0.8983. The repairs bde059a6, e9167c38 and ecff0d69 landed after these numbers; read the closing run first.
- Belongs with the vertical lane's own queue.

### 20. `element-with-overflow` cannot pass by a better bake (3 failing cells)
- Cells: wave56-probe css-view-transitions/element-with-overflow web f 0.8497, ios f 0.8497, android f 0.8483.
- Our captures set the body margin to 0 and this reference has the browser's 8px, so a perfect bake still sits 8px off (simulated .8228, and 1.0 with the margin; `mine-view-transitions.md`, last section). Decide it together with item 6 or leave it.

### 21. Digits of browser-drawn `1.` markers have the wrong width (iOS, Android; 0 cells, do not take alone)
- Left out on purpose: tabular digits would add about .025 to wave56-probe css-lists/change-list-style-type-001 but lower passing cells such as css-counter-styles/descriptor-suffix ios P 0.9596, android P 0.9593.
- Merge with the BACKLOG item on tabular digits in default markers. Any attempt needs a score per passing cell first.
- wave56-probe css-lists/counter-004 android f 0.8839 is not this: another Georgian font wraps two letters earlier.

## D. Gaps without a failing cell
- iOS `PositionApplier` moves a relative box with a plain `.offset`, which mirrors in right-to-left containers.
- `PositionedRtlOrigin.bothInsets` (and the Compose twin) declines `left` plus `right` in right-to-left containers. Carriers: css-anchor-position/anchor-center-overflow-001 to 004, not scored.
- `ListStyleExpander` splits a quoted marker string at its space (`TokenizationUtils.tokenizeBySpace`; taken from the lane note, the tokenizer was not read).
- `sampleKeyframesAnimation` in `extract-fixture.mjs`: the two-point path ignores `animation-timeline`.
- `ThreeDCurrentColor` leaves the keyword unresolved when the colour is inherited.
- `ContinueDiscard` leaves bare text lines painted: css-overflow discard-multicol-001 web P 0.9946, -002 web P 0.9942.
- List items that are not `<li>` still print the font's bullet (`ListMarkerLinePlacement` states the limit).
- An empty box without a border under `column-fill: auto` is moved whole, Chrome cuts it. Background-image-006 on Android passes with it (`R4-columns.md`).
- wave56-probe css-tables/border-conflict-style-107 ios f 0.623, android f 0.3124 (web P 0.999): scores fell, picture better; belongs to the tables queue. The BACKLOG text on its web mismatch is outdated.

## E. Tools and process
- The page console handler in `apps/web-harness/capture-screenshots.mjs` keeps only errors, so the warnings the runtimes print for unsupported values never reach the capture log. Keep `warning` too.
- The browser tests of the shadow and post-load readers are skipped in CI (they need `POST_LOAD_E2E=1` and the WPT files), so nothing required guards them.
- `tools/titan/wpt-buckets.json` is git-ignored and must be copied into every lane tree. `webprobe.sh` and `mktree.sh`, on which the plan and at least five lane notes rely, are not tracked at all.
- A run folder left in a lane tree makes about 30 local-only tests fail; compare a partial web run only with the same subset at the base.
- `ComposedRootSeparatorWire` and `LabelChrome.raster` tests time out on a loaded machine.
- If the L6 `U2` ink-overflow unit is ever reverted, keep its `shootViewport` part.
- Helpers of `reftest-wait.js` for the post-load reader: 49 tests load them, 47 are transition tests with their own shim. Low value.

## F. Look at these before the corpus is widened
- `body-border-slot.mjs` changes 52 tests outside the corpus (33 in css-grid); nobody has viewed them.
- Shadow tests outside the corpus: counter-slot-order-scoping fails (web .9009, item 4), pseudo-element-with-slotted-anchor (web .9376) is refused.

## Known, not to chase
- wave56-probe css-transforms/backface-visibility-hidden-003 web f 0.9479 (was P 0.9508): the old pass was false, accepted as decision D6 in `PLAN.md`.
- css-view-transitions/animation-name-ua-prefix, both natives: leaves the count by design (blank picture of a blank reference).
- wave56-probe css-view-transitions/far-away-capture web f 0.2117, ios f 0.2118, android f 0.2118: the snapshots contain text, which the bake refuses by design.

## Dropped: in the notes, no longer true
- scope-implicit-005-print on the natives: now ios P 0.9992, android P 0.9984 (2db27acb).
- content-with-transform "16px too high": fixed by a015b8d8; only the grey square of item 9 is left.
- first-letter-list-item-dynamic-001 on Android losing its "X": repaired by 39bb8618, after the run.
- Marker text printed over the item (list-markers' own worry, seen in the run on Android): repaired by ae9c294b, after the run.
- fragmented-during-transition-skips, ios f 0.8991 and android f 0.9041, unbroken block at the top of column two: repaired by d340c49d, after the run; not drawn on a device. If the closing run does not show it, the plan's rule removes L1 `U8-final-dom`.
- `writing-mode: initial` and inherited `text-orientation`: repaired by bde059a6 and e9167c38.
- hyphenate-character-005, dir-style-01a, counter-001 to -003 and change-list-style-type-001 on iOS, named as open: they pass now (hyphenate-character-005 with a wrong picture, item 14).
- BACKLOG lines that are done: iOS right-to-left `left` (dir-style-02a ios P 0.992, ad1ae6ac), and the entries on html-becomes-fixed, scope-implicit-006-print, column-span-during-transition-doesnt-skip, border-color-currentcolor web, abspos-016 web, discard-multicol-003 web, and the literal `&pound;` in first-letter-005.
