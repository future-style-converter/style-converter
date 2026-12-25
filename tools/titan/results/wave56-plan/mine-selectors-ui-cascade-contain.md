# Mine: selectors, css-ui, css-cascade, css-contain (run of record wave55-final)

63 failing cells in 30 tests. Every picture was looked at (reference and all three platforms). Read-only: no build, device, browser or
replay was run, so every expected score below is reasoning from sibling tests, not a measurement. "Census" = a script over all
per-test IR of the run. None of these tests has a row in `target-picker-tried.tsv`. a = android, i = ios, w = web.
Paths: C = `runtimes/compose/src/main/java/com/styleconverter/runtime`, S = `runtimes/swiftui/Sources/StyleConverterRuntime`.

| # | cause | failing | likely | confidence | effort | count once with |
|---|---|---|---|---|---|---|
| 1 | SVG with one intrinsic dimension gets a false ratio | 7 | 7 | high | small-medium | |
| 2 | Inline fold refuses spans that carry inert computed defaults | 3 | 3 | high | small | |
| 3 | Bidi bake gives up on a culled inline span | 2 | 1 | high | small | requeued #4 for ios |
| 4 | Empty child margins stack; `contain` does not close margins | 2 | 2 | high | small | |
| 5 | `<p>` margins dropped when a sibling block has children | 2 (+2) | 2 | high | small | |
| 6 | Block caret never painted; `>` in quoted `<meta>` leaks prose | 9 | 6 | medium | medium | |
| 7 | Size containment missing on natives | 2 | 2 | medium | small-medium | |
| 8 | Android table ignores hidden rows and row backgrounds | 1 | 1 | high | small | tables #13 (same function) |
| 9 | Shadow trees never flattened | 15 | 12 | medium | large | pseudo-lists #5 already counts 6 of the 12 |
| 10 | Line with only an inline-block has no strut | 2 | 2 | medium | medium | |
| 11 | auto-fit grid tracks on natives | 2 | 1 | low | medium | writing-modes #3 |
| 12 | BFC box beside a root float | 2 | 1 | low | medium-large | tables #6, #10 |
| 13 | fieldset / legend box | 4 | 0 | low | large | tables #12 |
| 14 | input placeholder and UA border | 3 | 0 | low | medium-large | |

Not counted anywhere: dir-style-02a i (requeued #4), scope-visited x3, scope-pseudo-element i, contain-content-004 x2.

## 1. SVG with one intrinsic dimension gets a false aspect ratio

- Defect: the second green box has the wrong size. 012: 47px wide, ref 100. 013: 23px tall, ref 100. 022: 195 tall, ref 150. 023: fills 358, ref 300.
- Cells: `css-ui/box-sizing-012` a .9489; `-013` a .9436 i .9450; `-022` a .8773 i .8788; `-023` a .9344 i .9358.
- Cause: `tools/titan/svg-preraster.mjs` rasterises `w100.svg` to 100x150 and `h100.svg` to 300x100 (header lines 62-75 says a missing
  dimension cannot be represented). `DocumentImageRegistry.DecodedImage.aspectRatio` (C and S twins) derives a ratio the vector does not
  have, so `ReplacedBoxSizing.constrainAutoSize` runs the CSS 2.1 10.4 ratio table instead of the no-ratio branch it already has.
- Fix: when the SVG has no viewBox and lacks a dimension, `applyPrerasterRewrite` writes a marked file name (for example
  `w100.svg.noratio.png`) and both registries return `aspectRatio = null` for it. No schema change. Also check `mode()`: with a null ratio it
  downgrades one definite axis to INTRINSIC and must keep the definite axis.
- Why it crosses: 010/011/014-021/024/025 use the same layout and pass at .981 on natives. 012 ios passes today at .9503 with the wrong picture.
- Risk: census finds ratio-less SVGs only in 008/009/012/013/022/023. 008/009 pass (a .9712/.9789, i .9726/.9799); hand arithmetic gives the same boxes.
- Prior: recorded as a known limit in the svg-preraster header (wave 44), never attempted. The parked decision "pre-raster default ON" (BACKLOG 4159) is untouched.

## 2. Inline fold refuses spans that carry inert computed defaults

- Defect: "Not ignored" is split. iOS puts "ignored" on a second line, over the next paragraph. Android loses it (box pinned at 20px).
- Cells: `selectors/invalidation/nth-child-of-in-ancestor` a .9606 (coverage veto) i .9387; `nth-child-of-has` i .9367.
- Cause: `InlineSpanRing.admit` (C and S) refuses `Position=STATIC`, `BoxSizing`, transparent `BackgroundColor`, zero margins and paddings,
  `Display=INLINE`, visible overflow. `post-load-extract.mjs` pins all of these on every element. The empty-member gates
  `EMPTY_MEMBER_INERT_TYPES` (`InlineRunFold.kt`) and `emptyMemberInertTypes` (`InlineRunFlow.swift`) refuse for the same reason.
- Fix: a shared "value is the inert initial value" predicate, both twins, used in both gates.
- Remaining error: one line of nth-child-of-has (empty spans 3 deep) stays wrong, worth about .013. Android passes that test at .9598 with the full split.
- Risk: census finds only four tests that change: these two, `css-display/display-contents-first-letter-001` (P .9937/.9907), `display-inline-dynamic-001` (P .9944/.9901).
- Prior: the inline-run wall (BACKLOG 4(a), 2673+; 2839(f)) never covered this case.

## 3. Bidi bake gives up on a culled inline span

- Defect: in `dir-style-01a` the RTL rows sit at the right edge (test says `text-align: left`), iOS puts the full stop on the wrong side, and the words
  "this element should inherit ltr/rtl" are missing on all platforms.
- Cells: `selectors/dir-style-01a` a .8172 i .8479 (web passes at .9564 with the words missing).
- Cause: extract.log says `bidi-bake: bailed - fragmented inline <span> at 3.3.0 (8 client rects)`. The span is one line. It holds 8 nested spans, and
  Chromium returns one rect per descendant for a box-less inline. `planBidiBake` (`tools/titan/bidi-bake.mjs` ~925) reads that as a split across lines.
- Fix: bail only when the rects are on different lines (tops differ by more than the rect height); on one line the union rect is right. The walker's
  `collectText` already gives text below depth 5 to its deepest kept ancestor, so the bake also restores the missing words.
- Why it crosses: `dir-style-02a` is the same page baked: android .9854, web 1.0. iOS 02a is .9455 because rows 6 and 9 use the RTL overlay bug
  (`mine-requeued.md` #4), and 01a has the same two rows. Land that and iOS 01a should pass too (+1, not counted in the 1).
- Risk: the only other test with this bail is `css-writing-modes/direction-upright-001` (fails everywhere). Web 01a changes and should rise.
- Prior: none for this bail. BACKLOG 640 covers 02a ios only.

## 4. Empty child margins stack; `contain` does not close margins

- Defect: the lime stripe is 60px, ref 30, so everything under it is 30px low.
- Cells: `css-contain/contain-content-002` a .8600 i .8626.
- Cause: bail B9 `isSelfCollapsingCandidate` (`C/core/renderer/ComponentRenderer.kt` ~687, `MarginCollapseChildGates.swift` ~74) falls back to stacking 30+30.
  `BlockMarginCollapse.hoistGates` (~277-328) also ignores `contain: content/layout/paint/strict`; the outer stripes are right only because another bail fires.
- Fix, both together: a sole self-collapsing child contributes max(top, bottom); layout or paint containment closes the hoist gates.
- Why it crosses: nothing else is wrong in the picture.
- Risk: census finds one other carrier, `css-tables/anonymous-table-cell-margin-collapsing` (a fails .9953, i passes .9541, thin).
- Prior: BACKLOG 3809-3811 (T2-children) queued the family with 0 predicted flips and did not name this test.

## 5. `<p>` margins dropped when a sibling block has children

- Defect: text and square are 16-32px too high.
- Cells: `css-cascade/scope-implicit-005-print` a .9076 i .9065. `scope-implicit-006-print` a .9076 i .9065 needs this and #9.
- Cause: bail B11 "nested-hoist chain (ua)" in `ComponentRenderer.kt` `blockCollapsePlanFor`; twin `MarginCollapsePlanner.swift` /
  `MarginCollapseChildGates.isNestedHoistChainChild`. It fires for any block sibling with children, even when every edge margin below is 0.
- Fix: bail only when the chain can hoist a non-zero margin (recursive, UA defaults included).
- Why it crosses: a p over a green square is the commonest passing picture in the corpus (.997-.999).
- Risk, all other carriers of the shape: `adjoining-float-before-clearance` (P .9967/.9974), `position-absolute-in-inline-margin-top` (P .9967/.9974),
  `counter-list-item-3` (P .9947/.9965), `clear-after-top-margin` and `disclosure-styles` (fail).
- Prior: none for these tests. #4 and #5 edit the same functions: one lane.

## 6. Block caret never painted; `>` inside a quoted `<meta>` leaks prose

- Defect: ref shows a 45x97 block behind the "a" (black, black, lime; in 001 the "a" is white). No capture has it (coverage veto). 001 also shows
  the end of its own `<meta name=assert>` sentence as text, which pushes "abc" 60px down.
- Cells: `css-ui/caret-color-block-shape-text-color-001` a .8631 i .8615 w .8608; `-002` a .9666 i .9620 w .9674; `caret-shape-block-color-001` a .9822 i .9758 w .9842.
- Cause 1: `locateBodyContent` returns the whole file (no `<body>`) and the `walkChildren` tag scan in `extract-fixture.mjs` ends the tag at the `>` of
  `<color>` inside the quotes. The IR has a component whose text is `value and caret-shape is block, ...`.
- Cause 2: no platform paints a caret, and `caret-color: black white` is on the wire as an unmapped Generic.
- Fix: honour quotes in the tag scan. In the post-load bake, when the focused editable has `caret-shape: block` and `caret-animation: manual`, wrap
  the glyph after the caret in a span with `background-color` = caret colour (and the second colour as text colour). 97px is about Inter's
  content height at 80px, so an inline background should match.
- Not proven: natives painting that span background at the right height; hence 6 of 9.
- Risk: census of `>` inside quoted attributes: only 001, plus `revert-val-001` and `background-color-hsl-003`, whose IR is already clean. Other caret
  tests: `-004` (P .9626/.9583/.9635) also has a block caret and would change; the bar and underscore tests (P .990-1.0) must not trigger.
- Prior: BACKLOG 3099 lists it as "no caret paints in a capture", never tried.

## 7. Size containment missing on natives

- Defect: a 129x225 green frame with a red core; ref is a 100x100 green square.
- Cells: `css-contain/contain-animation-001` a .9162 i .9169.
- Cause: `Contain=[STRICT]` is parsed (`C/performance/PerformanceExtractor.kt`) but no sizing code reads it; a 100px nbsp still sizes the box.
- Fix: on an auto axis that shrinks to fit, SIZE/STRICT makes content count as 0. INLINE_SIZE does the same on the inline axis only.
- Risk: other SIZE boxes have definite width and height, except `css-break/block-in-inline-008/009` (height only, pass; auto width must stay fill). The
  INLINE_SIZE half also touches wrong-but-passing `contain-inline-size-grid`, `-flex` (.9528/.9535, red showing) and `-intrinsic` (.9686/.9694). Ship SIZE first.
- Prior: none.

## 8. Android table ignores hidden rows and row backgrounds

- Defect: Android shows rows 1..41 and no grey; ref shows 2,3,4,5,7,10,... with grey stripes.
- Cell: `selectors/invalidation/nth-child-of-attr-largedom` a .9442.
- Cause: `ComponentRenderer.RenderTableContent` (~3108-3200) loops over the cells and never looks at the row component; `TableBoxTree.rowsOf` keeps `Display=NONE` rows.
- Fix: drop NONE rows; paint the row background behind its cells.
- Why it crosses: iOS passes at .9863 with the same leftover (header not bold).
- Risk: one other row-background carrier, `anonymous-table-cell-margin-collapsing`. NONE rows: same gate.
- Prior: only a metric remark at BACKLOG 4049.

## 9. Shadow trees never flattened; shadow styles read as document styles

- Cause: `post-load-extract.mjs` `inPageWalker` / `inPageSerializer` never enter `shadowRoot`; `extract-fixture.mjs` `extractInlineStyle` reads a
  `<template shadowrootmode>` `<style>` as a document sheet and its children as ordinary children.
- Cells:
  - `selectors/invalidation/nth-child-in-shadow-root` x3 .9749, `nth-child-of-in-shadow-root` x3 .9700: blank captures. 6 likely, already counted in `mine-pseudo-lists-counters.md` #5.
  - `selectors/featureless-002`, `-003` a .9631, `-004` a .9597: host is wrongly 100x25/10 and later children have no height. 3 likely. Web and iOS
    "pass" with red showing, so an Android-only height fix would be a false pass; do not count that.
  - `css-cascade/scope-implicit-006-print` a .9076 i .9065 w 1.0000 (red square, colour veto): 3 likely, natives need #5 as well.
  - `css-cascade/scope-part` x3 .7946: `::part` backgrounds; possible with computed styles, 0 counted.
- Fix: serialise the flat tree with computed styles, and drop shadow sheets from the static cascade.
- Risk, passing shadow tests: layer-slotted-rule, revert-layer-004/013/014, display-contents-shadow-host-whitespace, display-contents-slot-attach-whitespace,
  counter-list-item-slot-order (.9514-.9523, thin), text-decoration-propagation-shadow, attr-in-slotted, featureless-001/005, featureless-002..004 web/ios,
  lang-pseudo-class-across-shadow-boundaries.
- Prior: BACKLOG 3094-3097 and 3829-3838, queued, never built.

## 10. A line holding only an inline-block has no strut

- Defect: green box 48px, ref 52 (16px inline-block plus the text descent), so the next box is 4px high. iOS also ignores the em right margin on
  roots, but `-002` passes at .9624 with both defects.
- Cells: `selectors/has-style-sharing-001` a .9281 i .9160.
- Cause: the native inline-block row takes the atom's height with no line strut (CSS 2.1 10.8). Exact native function not traced (`layout/InlineBlockAtom` area).
- Risk: about 30 passing tests have containers with only inline-blocks (calc-size-min-max-sizes-001..006, absolute-tables-013..015,
  position-absolute-center-001/002, extra-height-*, block-aspect-ratio-018, all-prop-002). Needs a gate and a device probe.
- Prior: none found.

## 11. auto-fit grid tracks on natives

- Defect: the green square is missing (coverage veto). Cells: `css-contain/contain-inline-size-grid-auto-fit` a .9542 i .9551.
- Cause: `GridRenderer.parseTrackExpr` returns null for `repeat(auto-fit, minmax(0, 1fr))`; iOS `GridExtractor.parseTrackExpr` makes `.adaptive` with no
  minimum. Auto rows are not stretched to the definite 100px, and the auto-width grid does not fill.
- Three small faults, one test. Row stretch would also correct `contain-inline-size-grid-stretches-auto-rows` (passes at half height). Only this test carries that track expression. Prior: none.

## 12. BFC box beside a root-level float

- Defect: orange is under blue instead of beside it, and the float is 8px high (paragraph margin collapses with the float's margin).
- Cells: `css-contain/contain-content-001` a .8898 i .8908.
- Cause: `FloatAvoidPlan.shape` (C and S) needs a container; these are canvas roots. It also refuses boxes with margins (`boxBails`).
- Both the root-stack path and the margin refusal must change. 0-1 per platform. Prior: FloatAvoidPlan is wave 53 and refuses this by design.

## 13. No fieldset / legend box

- `css-contain/contain-inline-size-fieldset` a .8267 i .8686; `-legend` a .8427 i .8535. Same cause as `mine-tables-display-flex-grid.md` #12, plus
  inline-size containment (#7). Large. Expect 0 this wave.

## 14. Input placeholder and UA border

- `css-cascade/revert-layer-015` a .9663 i .9663 w .9755 (coverage veto). The placeholder text and its green 145x15 background are missing, and the input
  has a hard inset border, not the rounded UA one.
- Cause: the `placeholder` attribute and `::placeholder` rule are not on the wire (`extract-fixture.mjs` ~5426 leaves them out), and the post-load bake
  pins the UA border as author borders (suppression exists only for progress/meter). `first-line-and-placeholder` (P .9743/.9743/.9834) would change. Expect 0-1.

## Already in another brief

- `selectors/dir-style-02a` i .9455: out-of-flow overlay is top-leading under RTL. `mine-requeued.md` #4 (BACKLOG 640). Same fix gives 01a ios after #3.

## Not explained, or a wall

- `css-cascade/scope-visited` x3 .8760: browsers hide `:visited` colours from `getComputedStyle`, so a bake cannot read them. Wall.
- `css-cascade/scope-pseudo-element` i .9668 (coverage veto): iOS paints no `::before`/`::after` inline-block boxes; list markers are discs, not "M". Not traced to a function.
- `css-contain/contain-content-004` a .8332 i .8094: table height not shared to rows, red span over the whole cell, iOS second column outside the table,
  abspos in a contained cell. Several faults, large (BACKLOG 2979, 3026; `mine-queue-b.md`).
