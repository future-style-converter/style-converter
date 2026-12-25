# Passes with a wrong picture, wave 56

The second reader of the review labelled 45 gained cells DEGENERATE and 11 HONEST_FAIL: the score passes, a visible detail is wrong. Below they are grouped by cause: 23 causes, 56 cells, each cell once.

- Scores and pictures: run `wave56-probe`, `tools/titan/results/wave56-gate/stage2/wave56-probe/` (`score.json`, `review/batch*.second.json`). Causes were read in the code at 1a670f2e.
- Six repair commits landed after that run. By their notes none of them corrects one of the 56 details. Take the scores again from the closing run.
- "Older passes" passed before this wave too. Their pictures or their wire documents were looked at; the list is not a complete search. They are written as test, platform, score, all from the same run and all P.
- The red-ink check already marks three HONEST_FAIL cells (`novelInkFailed` on entries 9, 10 and 16) but the mark does not change the verdict. first-letter-001/-002 and abspos-in-offset-relpos ios show red and stay under its limit. `docs/BACKLOG.md` says not to arm it by lowering the limit; nothing here asks for that.

| entry | cells | where the fix starts |
|---|---|---|
| 1. `::first-letter` and `::first-line` styles are not drawn on any platform | 14 | extractor, wire, 3 runtimes |
| 2. The underline of one word is drawn under the whole sentence | 8 | extractor, 3 readers |
| 3. `text-decoration-inset` is unknown to the converter | 2 | converter, 3 runtimes |
| 4. An unclosed `<div>` gives the text to the wrong box, and Android does not hand a parent's line to child blocks | 1 | extractor; Compose |
| 5. A flow-root box at page level does not move beside the float before it, and `flow-root list-item` has no bullet on the natives | 4 | both natives |
| 6. iOS does not draw a `::before` / `::after` box that has a size or a background beside text | 1 | iOS |
| 7. An absolute child of a grid ignores its grid area and `safe` | 2 | both natives |
| 8. A gradient with modern colours is blended in the wrong colour space | 2 | converter |
| 9. Content that overflows a `height: 0` box is not carried into the next column | 1 | both natives |
| 10. A box with `margin-left: auto; width: 50%` paints nothing inside a column on Android | 1 | Android, needs a probe |
| 11. A scrolling box with `height: 100%` in a table cell grows to its content | 1 | both natives |
| 12. Arabic letters do not join across two differently coloured words | 1 | bidi bake |
| 13. The hyphen string is lost when the bidi bake cuts a word | 2 | bidi bake |
| 14. Android ignores `hyphenate-character` when the dictionary breaks the word | 1 | Android |
| 15. Soft hyphens and `<br>` in vertical text | 2 | both natives |
| 16. An absolute box is not stretched when its parent's height is in `ch` | 1 | Android |
| 17. View transitions: an element whose image pair is hidden is still drawn | 4 | view-transition bake |
| 18. Android cuts an inline box to the width of its parent | 1 | Android |
| 19. Under `direction: rtl` the left and right borders swap their inset | 2 | both natives |
| 20. Upright text in a right-to-left vertical box keeps right-to-left order on web | 1 | check Chromium first |
| 21. A writing mode on `<html style>` never reaches the wire | 2 | extractor, then natives |
| 22. A side border on an inline box makes a vertical line wider on the natives | 1 | both natives |
| 23. Empty nested spans split or lose the rest of the line | 1 | both natives |

## 1. `::first-letter` and `::first-line` styles are not drawn on any platform (14 cells)

- Wrong: the letter or line has the plain text style. Green or orange letters are black, the large letter is small, "Should be bold" is regular. In first-line-inherited-with-transition Android also paints the span background as one rectangle, so line 2 is as wide as line 1.
- Cells:
  - `wave56-probe css-pseudo/first-letter-005 android P 0.9932`
  - `wave56-probe css-pseudo/first-letter-005 ios P 0.974`
  - `wave56-probe css-pseudo/first-letter-005 web P 0.9982`
  - `wave56-probe css-pseudo/first-letter-insert-text-node-dynamic android P 0.9953`
  - `wave56-probe css-pseudo/first-letter-insert-text-node-dynamic ios P 0.9969`
  - `wave56-probe css-pseudo/first-letter-insert-text-node-dynamic web P 0.9998`
  - `wave56-probe css-pseudo/first-letter-skip-marker android P 0.9921`
  - `wave56-probe css-pseudo/first-letter-skip-marker ios P 0.9944`
  - `wave56-probe css-pseudo/first-letter-skip-marker web P 0.9999`
  - `wave56-probe css-pseudo/first-line-inherited-no-transition android P 0.9912`
  - `wave56-probe css-pseudo/first-line-inherited-with-transition android P 0.9823`
  - `wave56-probe css-pseudo/first-line-insert-text-node-dynamic android P 0.994`
  - `wave56-probe css-pseudo/first-line-insert-text-node-dynamic ios P 0.9954`
  - `wave56-probe css-pseudo/first-line-insert-text-node-dynamic web P 0.9981`
- Cause: `SUPPORTED_PSEUDO_ELEMENTS` in `tools/titan/extract-fixture.mjs` holds `before`, `after` and `marker` only. A rule with another pseudo-element is dropped at selector parsing, so the wire has no trace of it, and no runtime has a mechanism to draw it. The first missing step is the extractor, not a renderer.
- Fix touches: the extractor (new buckets), the wire schema for them, and all three runtimes. Web can write a real CSS rule. The natives need a text range: the first letter can be computed from the string (css-pseudo-4: punctuation belongs to it); the first line is known only after layout. First-letter colour alone is a sensible first unit.
- Risk: medium to large. A larger first letter changes line height and wrapping; colour and background do not. The rule must not reach text whose first letter comes from a marker or `::before`.
- Older passes with the same fault: `css-pseudo/first-letter-001` web 0.9806, ios 0.9793, android 0.9785; `css-pseudo/first-letter-002` web 0.9821, ios 0.9807, android 0.9799 (both show a RED block). `css-pseudo/first-letter-004` web 0.9985, ios 0.9794, android 0.9617; `css-pseudo/first-letter-background-image` web 0.9978, ios 0.9977, android 0.9976; `css-pseudo/first-letter-background-image-dynamic` web 0.9978, ios 0.9977, android 0.9976; `css-pseudo/first-letter-capitalize-supplementary-char` web 0.9996, ios 0.9925, android 0.9747; `css-pseudo/first-letter-digraph` web 0.9778, android 0.9679; `css-pseudo/first-letter-list-item-dynamic-001` web 0.9999, ios 0.9995, android 0.9964; `css-pseudo/first-letter-opacity-001` web 0.9982, ios 0.9982, android 0.9983; `css-pseudo/first-letter-opacity-float-001` web 0.9974, ios 0.9975, android 0.9974; `css-pseudo/first-letter-punctuation-and-space` web 0.9986, ios 0.9834, android 0.9931; `css-pseudo/first-letter-punctuation-dynamic` web 0.9999, ios 0.9989, android 0.9985; `css-pseudo/first-letter-skip-empty-span` web 0.9999, ios 0.9993, android 0.999; `css-pseudo/first-letter-skip-empty-span-nested` web 0.9999, ios 0.9993, android 0.999; `css-pseudo/first-letter-text-and-display-change` web 0.9934, ios 0.9922, android 0.9905; `css-pseudo/first-letter-with-before-after` web 0.9907, ios 0.9988, android 0.993; `css-pseudo/first-letter-with-quote` web 0.9998, ios 0.9948, android 0.9948; `css-pseudo/first-letter-with-span` web 0.9999, ios 0.9999, android 0.9998; `css-pseudo/first-line-inherited-no-transition` web 0.9927, ios 0.9908; `css-pseudo/first-line-inherited-with-transition` web 0.9853, ios 0.9821; `css-pseudo/first-line-and-placeholder` web 0.9834, ios 0.9743, android 0.9743; `css-display/display-contents-first-line-001` web 0.9997, ios 0.9986, android 0.9978. Commit 39bb8618 (repair R1) touches first-letter-list-item-dynamic-001 after this run; it repairs the marker, not the letter.
- Evidence: `docs/BACKLOG.md` item 0(m) already asks for this; `tools/titan/results/wave56-repairs/R1-lists.md`.

## 2. The underline of one word is drawn under the whole sentence (8 cells)

- Wrong: in `the quick <u>brown</u> fox` the line runs under all four words.
- Cells:
  - `wave56-probe css-text-decor/text-decoration-inset-007 ios P 0.9823`
  - `wave56-probe css-text-decor/text-decoration-inset-008 ios P 0.9824`
  - `wave56-probe css-text-decor/text-decoration-inset-012 android P 0.9767`
  - `wave56-probe css-text-decor/text-decoration-inset-012 ios P 0.9736`
  - `wave56-probe css-text-decor/text-decoration-inset-012 web P 0.9856`
  - `wave56-probe css-text-decor/text-decoration-inset-013 android P 0.9849`
  - `wave56-probe css-text-decor/text-decoration-inset-013 ios P 0.9714`
  - `wave56-probe css-text-decor/text-decoration-inset-013 web P 0.9872`
- Cause: `collapseInlineRun` in `tools/titan/extract-fixture.mjs` merges the `<u>` into its parent text and moves the line to `meta.decorations`, whose entries are `{line, color}` with no text range. `DecorationWire` on both natives and the web runtime can then only decorate the whole text. The `text-decoration-inset` shift is lost as well (entry 3).
- Fix touches: the wire entry (add start and end offsets) and its three readers, or keep the `<u>` as a child in `meta.runs`. The natives can already underline a run: text-decoration-inset-014 does.
- Risk: medium. The comment above the collapse records that keeping the child cost about 0.16 on inset-001/-002 on both natives; that was before the inline fold could carry a span, so measure again. Offsets must follow the text through white-space collapsing.
- Older passes with the same fault: `css-text-decor/text-decoration-inset-001` web 0.987, ios 0.9707, android 0.9849; `css-text-decor/text-decoration-inset-002` web 0.989, ios 0.9706, android 0.9858; `css-text-decor/text-decoration-inset-003` web 0.9859, ios 0.9706, android 0.984; `css-text-decor/text-decoration-inset-004` web 0.9935, ios 0.9635, android 0.9859; `css-text-decor/text-decoration-inset-009` web 0.9715, ios 0.9586, android 0.9639 (009: the black line is missing and the green one is too long). `css-text-decor/text-decoration-inset-015` web 0.9806, ios 0.971, android 0.9812; `css-text-decor/text-decoration-inset-016` web 0.9761, ios 0.9659, android 0.9758 (015 and 016 should show no line under these words at all). `css-text-decor/text-decoration-inset-024` web 0.9869, ios 0.9707, android 0.9813 (Android also underlines the 40 px indent). `css-text-decor/text-decoration-inset-007` web 0.9913; `css-text-decor/text-decoration-inset-008` web 0.9917.
- Evidence: `tools/titan/results/wave56-vertical/_note.md` ("-012/-013 pass with the underline under the whole heading").

## 3. `text-decoration-inset` is unknown to the converter (2 cells)

- Wrong: the underline of "brown" starts and ends at the word instead of 0.5ch outside it.
- Cells:
  - `wave56-probe css-text-decor/text-decoration-inset-014 android P 0.9867`
  - `wave56-probe css-text-decor/text-decoration-inset-014 ios P 0.9937`
- Cause: no converter parser, wire property or runtime triplet exists for `text-decoration-inset`. Only the extractor names it. Here the `<u>` survives as its own run, so this is the only fault left.
- Fix touches: a new property in `converter/` (model, parser, registry) and three triplets. Web writes the declaration. On the natives the band painter needs a start and end offset.
- Risk: low for the property itself. It does nothing visible for the merged texts of entry 2 until that is fixed.
- Older passes with the same fault: `css-text-decor/text-decoration-inset-014` web 0.9975; `css-text-decor/text-decoration-inset-005` web 0.9983; `css-text-decor/text-decoration-inset-006` web 0.9985; `css-text-decor/text-decoration-inset-011` web 0.9927. Every document of entry 2 needs this too.
- Evidence: the pictures of the run; `tools/titan/extract-fixture.mjs` (the decoration longhand list) is the only place that mentions the property.

## 4. An unclosed `<div>` gives the text to the wrong box, and Android does not hand a parent's line to child blocks (1 cell)

- Wrong: no underline under ipsum, sit, amet and adipiscing, no line-through on amet, no overline on consectetur.
- Cells:
  - `wave56-probe css-text-decor/text-decoration-propagation-04 android P 0.9862`
- Cause: two faults. (1) `walkChildren` in `tools/titan/extract-fixture.mjs`: with fewer closers than openers it gives the outermost `<div>` the last `</div>`. In HTML a closer ends the innermost open element and the outer one runs on to the end. So "consectetur", "adipiscing" and "amet" are attached to the wrong box on the wire. `adoptsUnclosedBody` handles only an element with no closer at all. (2) Compose paints decoration lines per component (`PlaceholderContent` in `ComponentRenderer`) and does not pass them to in-flow block children (css-text-decor-3 section 2.1). iOS does, because its underline modifier wraps the whole box.
- Fix touches: the extractor for (1); Compose for (2), as an ambient value like the inherited text properties, cut at floats, absolute boxes and inline-block, inline-flex and inline-table boxes.
- Risk: medium. (1) must be compared over the whole corpus. (2) must not underline what propagation-02 and -03 forbid.
- Older passes with the same fault: fault 1: `css-text-decor/text-decoration-propagation-04` web 0.9922, ios 0.9875. Fault 2: `css-text-decor/text-decoration-propagation-05` android 0.9928 (the table text has no underline). The opposite fault on iOS, which passes the line into an inline-flex child where CSS stops it: `css-text-decor/text-decoration-propagation-02` ios 0.9844; `css-text-decor/text-decoration-propagation-03` ios 0.9844. Another cause, same area: `css-text-decor/text-decoration-propagation-dynamic-001` web 0.984, ios 0.9827, android 0.983 shows neither underline nor bold (the script's change is not on the wire).
- Evidence: IR and picture of the run; `tools/titan/results/wave56-corpus-run/_note.md`.

## 5. A flow-root box at page level does not move beside the float before it, and `flow-root list-item` has no bullet on the natives (4 cells)

- Wrong: the grey box covers the pink float instead of standing beside it; in the list-item document the two bullets are missing too.
- Cells:
  - `wave56-probe css-display/display-flow-root-001 android P 0.9898`
  - `wave56-probe css-display/display-flow-root-001 ios P 0.9884`
  - `wave56-probe css-display/display-flow-root-list-item-001 android P 0.9844`
  - `wave56-probe css-display/display-flow-root-list-item-001 ios P 0.9831`
- Cause: the float hangs out of one root box and the flow-root is in the next one. `FloatAvoidPlan` / `FloatAvoidAutoBfc` work inside one parent only (clause G2 states that no outside float intrudes), and `RootFloatForest` handles floated roots and clearing roots only. Bullets: `ListItemMarkerGate` on both natives compares with `LIST_ITEM` and has a TODO for `FLOW_ROOT_LIST_ITEM`.
- Fix touches: `RootFloatForest` (carry an overhanging float to the next root) on both natives, and one extra keyword in each `ListItemMarkerGate`.
- Risk: the bullet is small and safe. The float part changes how page-level boxes are placed; gate it on a root that is a new formatting context after a root with an overhanging float.
- Older passes with the same fault: none found. This is the only scored document with `FLOW_ROOT_LIST_ITEM`; web draws both documents right.
- Evidence: `tools/titan/results/wave56-roots-floats/_note.md` lists both as next-wave work; commit dd4a5235.

## 6. iOS does not draw a `::before` / `::after` box that has a size or a background beside text (1 cell)

- Wrong: the tomato "B" and "A" boxes are missing in the inline item and the list sits about 10 px high.
- Cells:
  - `wave56-probe css-cascade/scope-pseudo-element ios P 0.9767`
- Cause: `PseudoTextBridge.inlineRun` refuses the whole pseudo-element when it declares a width, height, background or `display: inline-block`; `PseudoBoxBridge.claim` takes block-level boxes only. The box falls between the two.
- Fix touches: `PseudoTextBridge` or a third bridge that makes the pseudo-element an inline atom (`InlineAtomFlow` places atoms in a line already).
- Risk: medium; every styled pseudo-element beside text would change. The lost list margin is a separate detail.
- Older passes with the same fault: other platforms misplace the same boxes: `css-cascade/scope-pseudo-element` web 0.9741, android 0.9749. Related, pseudo-element letters stacked instead of on one line: `css-display/display-contents-dynamic-before-after-001` web 0.9898, ios 0.9888, android 0.988; `css-display/display-contents-before-after-002` web 0.9712.
- Evidence: `PropertyTracker` prints "beyond the inline-text fold" for this case; `docs/BACKLOG.md` mentions the web cell.

## 7. An absolute child of a grid ignores its grid area and `safe` (2 cells)

- Wrong: the boxes are aligned in the whole grid instead of in their own cell, and `safe end` does not fall back to start.
- Cells:
  - `wave56-probe css-grid/abspos/grid-abspos-staticpos-align-self-safe-001 android P 0.9853`
  - `wave56-probe css-grid/abspos/grid-abspos-staticpos-align-self-safe-001 ios P 0.9853`
- Cause: for a positioned grid the containing block of the child is its grid area (css-grid-1 section 9.1). `AbsposGridStaticPosition` (iOS) aligns in the container content box, and so does the out-of-flow branch of `GridRenderer` with `absposStaticSpecs` (Compose). Neither reads the child's row and column. `JustifySelfPropertyParser` also sends `safe end` in a raw form that `AbsposStaticAlignment` (iOS) and `ItemPlacementExtractor` (Compose) do not read, and a vertical writing mode does not swap the axes.
- Fix touches: both grid renderers (the area rectangle from the resolved tracks) and the two readers of `justify-self`.
- Risk: medium. Start with the area; one fix should correct most of the list below. The align-items, center, end and large-border-padding variants of the family pass too and were not looked at.
- Older passes with the same fault: `css-grid/abspos/grid-abspos-staticpos-align-self-001` ios 0.9671, android 0.9671; `css-grid/abspos/grid-abspos-staticpos-align-self-002` ios 0.9789; `css-grid/abspos/grid-abspos-staticpos-align-self-img-001` ios 0.9563; `css-grid/abspos/grid-abspos-staticpos-align-self-img-last-baseline-001` ios 0.9925, android 0.9932; `css-grid/abspos/grid-abspos-staticpos-align-self-img-last-baseline-002` ios 0.9926, android 0.9956; `css-grid/abspos/grid-abspos-staticpos-align-self-last-baseline-001` ios 0.9948, android 0.9948; `css-grid/abspos/grid-abspos-staticpos-align-self-last-baseline-002` ios 0.9965, android 0.9965; `css-grid/abspos/grid-abspos-staticpos-align-self-rtl-001` ios 0.9657, android 0.9645; `css-grid/abspos/grid-abspos-staticpos-align-self-rtl-002` ios 0.9657, android 0.9645; `css-grid/abspos/grid-abspos-staticpos-align-self-rtl-003` ios 0.9791, android 0.9778; `css-grid/abspos/grid-abspos-staticpos-align-self-rtl-004` ios 0.9791, android 0.9778; `css-grid/abspos/grid-abspos-staticpos-align-self-rtl-last-baseline-001` ios 0.9949, android 0.9949; `css-grid/abspos/grid-abspos-staticpos-align-self-rtl-last-baseline-002` ios 0.9949, android 0.9949; `css-grid/abspos/grid-abspos-staticpos-align-self-rtl-last-baseline-003` ios 0.9966, android 0.9965; `css-grid/abspos/grid-abspos-staticpos-align-self-rtl-last-baseline-004` ios 0.9966, android 0.9965; `css-grid/abspos/grid-abspos-staticpos-align-self-vertWM-001` ios 0.9613, android 0.9613; `css-grid/abspos/grid-abspos-staticpos-align-self-vertWM-002` ios 0.9615, android 0.9615; `css-grid/abspos/grid-abspos-staticpos-align-self-vertWM-003` ios 0.9669, android 0.9669; `css-grid/abspos/grid-abspos-staticpos-align-self-vertWM-004` ios 0.9683, android 0.9683; `css-grid/abspos/grid-abspos-staticpos-align-self-vertWM-last-baseline-001` ios 0.9946, android 0.9946; `css-grid/abspos/grid-abspos-staticpos-align-self-vertWM-last-baseline-002` ios 0.9946, android 0.9946; `css-grid/abspos/grid-abspos-staticpos-align-self-vertWM-last-baseline-003` ios 0.995, android 0.995; `css-grid/abspos/grid-abspos-staticpos-align-self-vertWM-last-baseline-004` ios 0.995, android 0.995; `css-grid/abspos/grid-abspos-staticpos-justify-self-001` ios 0.9662, android 0.9667; `css-grid/abspos/grid-abspos-staticpos-justify-self-002` ios 0.9821, android 0.9823; `css-grid/abspos/grid-abspos-staticpos-justify-self-img-001` ios 0.9628, android 0.9657.
- Evidence: `docs/BACKLOG.md` already names the family; IR of the run.

## 8. A gradient with modern colours is blended in the wrong colour space (2 cells)

- Wrong: the middle of the ramp is too dark.
- Cells:
  - `wave56-probe css-images/gradient/gradient-analogous-missing-components-004 android P 0.9711` (HONEST_FAIL)
  - `wave56-probe css-images/gradient/gradient-analogous-missing-components-004 ios P 0.9748` (HONEST_FAIL)
- Cause: when a stop is not in legacy syntax the default space is Oklab (css-color-4, interpolation). The converter sends `interp` only when the author wrote it (`GradientValueParsers.interpolationMethodOf`), and `ColorParser.parseRgbValue` turns `none` into 0, so the runtimes cannot know. They use `GradientInterpolation.Space.LEGACY`.
- Fix touches: `BackgroundImagePropertyParser`: set `in oklab` when the author gave no space and a stop is not a legacy colour (this test uses `rgb(none 255 0)`). The missing component itself (take the other stop's value) needs a mark on the stop.
- Risk: low; the runtimes already draw Oklab ramps. Compare all documents with modern colour stops.
- Older passes with the same fault: `css-images/gradient/gradient-analogous-missing-components-004` web 0.9782; `css-images/gradient/css-color-4-colors-default-to-oklab-gradient` web 0.9924, ios 0.9926, android 0.9924.
- Evidence: `tools/titan/results/wave56-inline-runs/_note.md` predicted the pass from text placement only.

## 9. Content that overflows a `height: 0` box is not carried into the next column (1 cell)

- Wrong: the right half of the square is red.
- Cells:
  - `wave56-probe css-break/abspos-in-offset-relpos android P 0.9966` (HONEST_FAIL)
- Cause: the first child declares `height: 0` and holds 200 px of content. Column slicing uses the box height, so the second 100 px never reach column two. On Android that is `MulticolRunFragmentMeasure`; on iOS `MulticolSlicePlan.run`, fed by `MulticolInkExtent`. Commit 71631f3f repaired only the left half.
- Fix touches: the two slicers: use the ink height, not the flow height, for the slices, while the flow position keeps the declared height.
- Risk: medium; the column plan is shared by many passing documents.
- Older passes with the same fault: `css-break/abspos-in-offset-relpos` ios 0.9706 (right half red, and the green strip runs 100 px below).
- Evidence: `tools/titan/results/wave56-multicol/_note.md`; the red-ink check marks this cell (see the end).

## 10. A box with `margin-left: auto; width: 50%` paints nothing inside a column on Android (1 cell)

- Wrong: the right quarter of the square is red.
- Cells:
  - `wave56-probe css-multicol/abspos-multicol-in-second-outer-clipped android P 0.9966` (HONEST_FAIL)
- Cause: not found. The builder of the lane reached the same point. The box is an in-flow child of a relative, vertically clipped box that is split over two columns.
- Fix touches: unknown; needs a device probe with the auto margin and the percentage removed one at a time. Places to look: `MultiColumnApplier`, `MulticolRunFragmentMeasure`.
- Risk: unknown.
- Older passes with the same fault: none; iOS and web draw it right.
- Evidence: `tools/titan/results/wave56-multicol/_note.md`; the red-ink check marks this cell.

## 11. A scrolling box with `height: 100%` in a table cell grows to its content (1 cell)

- Wrong: the green box is 200 px tall instead of 100.
- Cells:
  - `wave56-probe css-tables/height-distribution/percentage-sizing-of-table-cell-007 android P 0.9558` (HONEST_FAIL)
- Cause: the cell has no definite height, so both natives treat the percentage as `auto` and take the 200 px content. For a scroll container in a cell the content must count only up to `min-height`; then the percentage resolves against the finished cell. No code for this rule exists: `SizingApplier` turns the percentage into a fill of an unbounded height, and the table files (`TableBoxTree`, `TableSeparatedTracks`) do not look at overflow.
- Fix touches: cell measuring on both natives.
- Risk: low if gated on a scroll container with a percentage height directly in a cell.
- Older passes with the same fault: `css-tables/height-distribution/percentage-sizing-of-table-cell-007` ios 0.9558 (same picture).
- Evidence: `tools/titan/results/wave56-tables/_note.md` names it as open; commit 1a147ce6 repaired only the 2 px spacing.

## 12. Arabic letters do not join across two differently coloured words (1 cell)

- Wrong: in lines 5 to 8 the letters at the word joint have their end form instead of the connecting one.
- Cells:
  - `wave56-probe css-text/boundary-shaping/boundary-shaping-009 web P 0.9726`
- Cause: `tools/titan/bidi-bake.mjs` writes each piece as its own positioned box, so the browser shapes them separately. A zero-width joiner does not help (tried in the repair).
- Fix touches: the bake: keep neighbouring pieces in one text with coloured runs. All three runtimes then need the run colours.
- Risk: medium to large; the bake serves all right-to-left documents.
- Older passes with the same fault: none with this cause. boundary-shaping-001 to -008 and -010 also pass on all three platforms, but the pieces of the word stand on three lines where the reference has one. That is another fault, seen on -002, -006, -008 and -010: loose inline content of `<body>` becomes one root per piece, with no `meta.runs`. `css-text/boundary-shaping/boundary-shaping-002` web 0.9685, ios 0.9694, android 0.9694; `css-text/boundary-shaping/boundary-shaping-006` web 0.9708, ios 0.9716, android 0.9715; `css-text/boundary-shaping/boundary-shaping-008` web 0.9785, ios 0.9789, android 0.9788; `css-text/boundary-shaping/boundary-shaping-010` web 0.9641, ios 0.965, android 0.961 were looked at; -001 has the same wire shape; the others were not opened.
- Evidence: `tools/titan/results/wave56-repairs/R3-bidi.md`.

## 13. The hyphen string is lost when the bidi bake cuts a word (2 cells)

- Wrong: the kashida mark after line 1 is missing and the last letter has its end form.
- Cells:
  - `wave56-probe css-text/hyphens/hyphenate-character-005 android P 0.9664`
  - `wave56-probe css-text/hyphens/hyphenate-character-005 ios P 0.9654`
- Cause: the bake emits line 1 as text ending in U+00AD with `white-space: pre`. Nothing breaks there any more, so no runtime draws `hyphenate-character`, though the property is on the parent.
- Fix touches: `tools/titan/bidi-bake.mjs`: when a baked line ends at a taken soft hyphen, replace it with the used hyphen string and keep the joining form.
- Risk: low; only baked lines that end in U+00AD.
- Older passes with the same fault: `css-text/hyphens/hyphenate-character-005` web 0.997 (same missing mark).
- Evidence: IR of the run; `tools/titan/results/wave56-bidi-text/_note.md`.

## 14. Android ignores `hyphenate-character` when the dictionary breaks the word (1 cell)

- Wrong: every broken line ends in "-" although the test asks for an empty string, and "real" is split into "re-/al-".
- Cells:
  - `wave56-probe css-text/hyphens/hyphenate-character-002 android P 0.9503` (HONEST_FAIL)
- Cause: for `hyphens: auto` with a language the platform breaks the words and paints its own hyphen. `HyphenateCharacterApplier.preBreakString` returns the author's string, but `PreBreakPipeline.preBreak` stays out of dictionary runs, so it is never used; the applier logs this once. The value itself is read correctly, including the empty string. The extra "re/al" break comes from the platform dictionary.
- Fix touches: `PreBreakPipeline` and its call in `ComponentRenderer`. Idea, not tried: read the line ends of the first layout, then draw the run again with those breaks as hard newlines and the author's string.
- Risk: low if gated on a declared `hyphenate-character` together with a dictionary run. The dictionary difference stays.
- Older passes with the same fault: none with this cause. `css-text/hyphens/hyphenate-character-002` ios 0.964 has other wrong breaks ("tati/on"): the iOS dictionary has no break there and the over-wide line is wrapped again.
- Evidence: the two files above; the carriers -001, -003 and -004 use soft hyphens and are right.

## 15. Soft hyphens and `<br>` in vertical text (2 cells)

- Wrong: Android breaks "hyphenati/on" without a hyphen and draws the second box as one line that leaves the frame. iOS breaks "hyphena-/tion", and draws the second box horizontally. The reference has "hyphen-/ation" twice.
- Cells:
  - `wave56-probe css-text/hyphens/hyphens-vertical-001 android P 0.9588` (HONEST_FAIL)
  - `wave56-probe css-text/hyphens/hyphens-vertical-001 ios P 0.9685` (HONEST_FAIL)
- Cause: no vertical run is pre-broken. Compose writes the wrap width only from the horizontal `Text`, so `PreBreakPipeline` never runs for `VerticalRotatedTextRun`. iOS refuses in `SoftHyphenPolicy.admitsPreBreak(horizontal:)`; its reason, that the wrap width is the physical width, no longer holds, because `VerticalRotatedRun.budgetPx` now passes the box height. Second box: its text and a `<br>` sit in `meta.runs`, and neither vertical path reads runs.
- Fix touches: iOS: admit the run when a rotated-run budget exists. Compose: hand the vertical budget to the pre-break. Both: turn a `<br>`-only run list into newlines before the vertical path.
- Risk: low to medium; the only scored document with a soft hyphen in vertical text.
- Older passes with the same fault: none; web is right.
- Evidence: `tools/titan/results/wave56-vertical/_note.md`, `tools/titan/results/wave56-repairs/R2-vertical.md`.

## 16. An absolute box is not stretched when its parent's height is in `ch` (1 cell)

- Wrong: mostly red; green covers only a 20 px strip at the top left.
- Cells:
  - `wave56-probe css-values/ch-unit-001 android P 0.9742` (HONEST_FAIL)
- Cause: the child has `top: 0; bottom: 0` in a parent of `height: 10ch`. `DynamicValueResolver.childContainingBlock` reads only px and percentages, so the containing height is unknown and `AbsposInsetStretch.resolve` declines the stretch (clause S1).
- Fix touches: `childContainingBlock`: resolve `ch`, and other font units, with `ChUnitMetrics`. It needs the parent's font.
- Risk: low; more children get a known percentage base, so compare all documents with sizes in font units.
- Older passes with the same fault: none; the only scored document with this shape. iOS and web are right.
- Evidence: IR of the run; the red-ink check marks this cell.

## 17. View transitions: an element whose image pair is hidden is still drawn (4 cells)

- Wrong: a 10 px grey square shows that `::view-transition-image-pair(hidden) { opacity: 0 }` hides.
- Cells:
  - `wave56-probe css-view-transitions/content-with-transform-new-image ios P 0.9987`
  - `wave56-probe css-view-transitions/content-with-transform-old-image android P 0.9987`
  - `wave56-probe css-view-transitions/content-with-transform-old-image ios P 0.9987`
  - `wave56-probe css-view-transitions/content-with-transform-old-image web P 0.999`
- Cause: `planViewTransitionBake` in `tools/titan/view-transition-bake.mjs` gives up on the document because the `target` snapshot is not one flat colour. The page elements are then delivered as they are, without the pseudo-element opacities, although the walk has them.
- Fix touches: the give-up path of `driveViewTransitionBake`: on a frozen, active transition, hide each element whose group has no painted leaf (`leafPainted` answers this).
- Risk: low; needs a map from the transition name to the component. Documents that never settle must stay as they are.
- Older passes with the same fault: `css-view-transitions/content-with-transform-new-image` web 0.999, android 0.9987; `css-view-transitions/animating-new-content` web 0.9715, ios 0.9714, android 0.9643; `css-view-transitions/animating-new-content-subset` web 0.9957, ios 0.9954, android 0.9849. In the last two the large box or the inner box also has the wrong colour (the old and new snapshots differ).
- Evidence: `tools/titan/results/wave56-transition-bake/_note.md`; the give-up reason is printed in the extract log of the run.

## 18. Android cuts an inline box to the width of its parent (1 cell)

- Wrong: the green box and its yellow shadow are 100 px wide instead of 141.
- Cells:
  - `wave56-probe css-view-transitions/inline-child-with-overflow-shadow android P 0.9849`
- Cause: the `<span>` holds five no-break spaces at 100 px in a parent of `width: 100px`. An inline box may run past its parent. `InlineTagShrinkToFit.hugs` only stops it from filling the line; Compose still limits it to the parent's maximum width. Read from code and picture, not probed.
- Fix touches: the block-width step of `ComponentRenderer`: measure such a box without a maximum when its text cannot break.
- Risk: medium; gate on text with no break opportunity.
- Older passes with the same fault: none found; iOS and web are right.
- Evidence: `tools/titan/results/wave56-inline-runs/_note.md` (unit U1), `tools/titan/results/wave56-transition-bake/_note.md`.

## 19. Under `direction: rtl` the left and right borders swap their inset (2 cells)

- Wrong: the blue box stands 10 px too far left: Android in rows 5 and 6, iOS in row 5. The borders are 25 px and 15 px.
- Cells:
  - `wave56-probe css-writing-modes/abs-pos-border-offset-003 android P 0.9853`
  - `wave56-probe css-writing-modes/abs-pos-border-offset-003 ios P 0.9926`
- Cause: the physical left border is stored as `start` and applied as a start inset, which a right-to-left layout puts on the right: `StyleApplier.borderContentInset` / `borderBandInsets` on Compose, `AllBordersConfig.bandInsets` on iOS.
- Fix touches: both functions: map left and right physically, and only the logical properties by direction. `BorderSideExtractor` folds `BorderLeftWidth` and `BorderInlineStartWidth` into one field, so it must keep them apart.
- Risk: medium; it is a rule for every box. Only right-to-left boxes with unequal side borders can move.
- Older passes with the same fault: `css-flexbox/abspos/abspos-autopos-htb-rtl` ios 0.9974, android 0.9967; `css-flexbox/abspos/abspos-autopos-vlr-rtl` ios 0.9974, android 0.9967; `css-flexbox/abspos/abspos-autopos-vrl-rtl` ios 0.9974, android 0.9967 (borders 20 and 10, a 10 px red strip; same size of error, the link is inferred). `css-grid/abspos/descendant-static-position-002` ios 0.9616, android 0.9724; `css-grid/abspos/descendant-static-position-004` ios 0.9753, android 0.9736 have unequal borders under rtl and 1 to 2 px errors; check them with the fix.
- Evidence: `tools/titan/results/wave56-vertical/_note.md` ("Known rest"); `docs/BACKLOG.md` lists the autopos rows as a 10 px residue without this cause.

## 20. Upright text in a right-to-left vertical box keeps right-to-left order on web (1 cell)

- Wrong: the first two boxes of the top row read 7-6-5-4-3-2-1; the reference has 7-3-4-5-6-2-1.
- Cells:
  - `wave56-probe css-writing-modes/direction-upright-001 web P 0.9824` (HONEST_FAIL)
- Cause: `text-orientation: upright` makes the text count as left-to-right (css-writing-modes-3 section 5.1). The wire carries the property on each `<span>` and the web runtime writes it. The order is then the browser's. The likely reading is that Chromium does not apply the rule, and the reference, which uses `<bdo dir=ltr>`, shows what it should do. Not confirmed: open the test page itself in the pinned Chromium.
- Fix touches: if confirmed, `tools/titan/bidi-bake.mjs` or an accepted browser difference. Today the bake declines this document because a span is split into three pieces.
- Risk: low value; one document.
- Older passes with the same fault: none (-002 fails).
- Evidence: `tools/titan/results/wave56-bidi-text/_note.md`. Commit bde059a6 touches this document after the run; read the closing score.

## 21. A writing mode on `<html style>` never reaches the wire (2 cells)

- Wrong: the blue frame is as wide as the page instead of closing around the image, and the orange box is not stretched to the 150 px height.
- Cells:
  - `wave56-probe css-writing-modes/img-intrinsic-size-contribution-001 android P 0.9613`
  - `wave56-probe css-writing-modes/img-intrinsic-size-contribution-002 android P 0.9613`
- Cause: both tests write `<html style="writing-mode: vertical-lr">`. `propsForBodyRoot` in `tools/titan/extract-fixture.mjs` reads stylesheet rules only, so the IR holds no writing mode at all and every runtime lays the page out horizontally. The same declaration in an `html {}` rule does arrive (dynamic-offset-vrl-002).
- Fix touches: the extractor first: merge the inline style of `<html>` and `<body>` into the root bag. Then the other roots must inherit it (`ROOT_INHERITED_TRIGGER_PROPS` does not list `writing-mode`), and the natives need shrink-to-fit width for an auto-width grid in a vertical parent. The missing stretch of the orange box is a second native fault.
- Risk: medium; every document with an inline style on `<html>` or `<body>` changes.
- Older passes with the same fault: `css-writing-modes/img-intrinsic-size-contribution-001` web 0.9623, ios 0.9613; `css-writing-modes/img-intrinsic-size-contribution-002` web 0.9623, ios 0.9613 (web stretches the orange box over the whole page width).
- Evidence: commit 93bcfca7 repaired only the horizontal position; `tools/titan/results/wave56-vertical/_note.md`.

## 22. A side border on an inline box makes a vertical line wider on the natives (1 cell)

- Wrong: the frame is 20 px too wide and the "a" 20 px too far right.
- Cells:
  - `wave56-probe css-writing-modes/inline-box-border-vlr-001 ios P 0.9688` (HONEST_FAIL)
- Cause: in a vertical line the left border of a `<span>` lies in the block direction and must not change the line size (CSS 2.1 section 10.8.1). The natives lay the span out as a box, so its 20 px border counts.
- Fix touches: the box layout of an inline leaf in a vertical parent on both natives: paint the block-direction border outside the measured size. `VerticalInlineLeaf.isInline` can recognise the leaf. The rotation code is not involved.
- Risk: low; one document.
- Older passes with the same fault: none (Android has the same picture and fails; web is right).
- Evidence: `tools/titan/results/wave56-repairs/R2-vertical.md` leaves it open.

## 23. Empty nested spans split or lose the rest of the line (1 cell)

- Wrong: "Selectively" and "ignored" stand on two lines.
- Cells:
  - `wave56-probe selectors/invalidation/nth-child-of-has ios P 0.9845`
- Cause: the line holds a `<span>` with two more empty spans inside. The inline fold accepts an empty member only when it has no children (`InlineRunFold.fold` on Compose, its twin in `InlineRunFlow.swift`), so the whole line is refused.
- Fix touches: both folds: a member whose whole subtree has no text and no ink counts as empty.
- Risk: low; the only scored document with this shape.
- Older passes with the same fault: `selectors/invalidation/nth-child-of-has` android 0.9887 (the word "ignored" is missing).
- Evidence: `tools/titan/results/wave56-inline-runs/_note.md` ("empty spans nested three deep").

## Claims checked and dropped or changed

- Entry 21 looks like a native grid fault, and lane L16 worked on it there. The wire has no writing mode, so the extractor comes first.
- `SoftHyphenPolicy` says vertical runs cannot be pre-broken because the wrap width is the wrong axis. That is no longer true for rotated runs: lane L16 gave them the box height (entry 15).
- css-tags-paint-order (and -with-entry), hit-test-unpainted-element pass on all platforms with a yellow box the reference does not have. They are not entry 17: the first two are baked in full, the third never settles. Cause not looked for.
- Wrong pictures among the review's movers with causes outside these entries: eleven css-writing-modes/available-size tests on the natives (a visible "0" or a red box), static-inside-inline-002 (red square shows), block-ellipsis-002/-003/-009 android (no ellipsis), text-decoration-style-multiple (solid instead of dashed and wavy). See `review/batch*.second.json`.
