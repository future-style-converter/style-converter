TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w59/trees/L6-page-reader

# Lane L6: the page reader (items 59.31, 59.1, 59.2, 59.3, 59.4 part 1, 59.16, 59.30, 59.37, 59.40, 59.36, 59.15, 59.17)

Thirteen units, one commit each. Numbers: SSIM of the wave58-final picture -> of my picture against the reference
("px" = pixels unlike the reference, from droid.sh / mac.sh). Web pictures are drawn in a hidden browser with the
harness of my tree; that setup gives the wave58 scores back exactly. iOS is mac.sh, Android the lab emulator. None of
these numbers is a gate result.

Extraction: all 1435 listed pages were read again after the units and once more at the end. 14 documents changed, all
named below. Native code: `mac.sh ... ALL` with the old documents moves two pictures clearly, both wanted
(align-self-016, anchor-fixed-pos-descendant); 14 others differ in single shades ("0 clearly").

## U1 contained-counters (59.1)
- Wrong: `contain: style` did not hold the counter changes of a box inside it.
- Changed: tools/titan/counter-bake.mjs.
- Proof: css-contain/contain-content-011 web .9873 -> 1.0000, ios .9854 -> .9972 (1485 -> 788 px), android .9849 ->
  .9972 (1781 -> 1054 px). counter-containment.test.mjs: 6 of 7 fail with the fix removed.

## U2 joined-arabic-runs (59.31)
- Wrong: the bidi bake makes one box per run, so a word cut by a `<span>` lost its joined letters.
- Changed: tools/titan/bidi-joined-runs.mjs (new), called from bidi-bake.mjs. Runs of one line that touch and whose
  letters join are one text with a coloured span; where a gap stands, both boxes stay, as wide as the text they hold.
- Proof: boundary-shaping-009 web .9726 -> .9990, ios .9086 -> .9408, android .7685 -> .7475; boundary-shaping-010 (with
  U8) web .9700 -> 1.0000, ios .9706 -> .9956, android .9684 -> .9849. Sheets of both natives looked at. All other
  bidi documents are unchanged.
- STILL FAILING: 009 on both natives. iOS: joined and coloured right, every row 1 px too low (a shift by one pixel
  halves the difference); the baseline of the system's Arabic font, not touched. Android: the letters now join in the
  last four rows, but its Arabic font is wider, so the words of the first four rows still touch. ITS SCORE WENT DOWN
  (15890 -> 16734 px) although the picture is closer to the page.
- Tried: `direction: rtl` on runs that are all Arabic. Web the same, Android worse (bidi-lines-001 5411 -> 5585 px).
- Tests: bidi-joined-runs.test.mjs, 3 of 7 fail with the fix removed.

## U8 unclosed-div (59.3)
- Wrong: a `<div>` without an end tag did not own the text behind it, so its centring was lost.
- Changed: tools/titan/unclosed-tags.mjs `adoptsUnclosedText`: also for a div, over text and plain phrase elements.
- Proof: 010 above. OLD PIN TURNED: `adoptsUnclosedText('div', '<div>a', 5) === false` in unclosed-tags.test.mjs.
- Seen failing with the fix removed.

## U3 closed-details (59.2)
- Wrong: the hidden content of a closed `<details>` was on the wire, and both natives drew it.
- Changed: tools/titan/closed-details.mjs (new); natives lists/DisclosureTriangle (new, twins), ListMarkerString,
  ListMarkerLinePlacement, one call in each ComponentRenderer. The triangle is a painted shape with the measures of
  Chrome's (.66em high, bottom on the baseline, text .4em behind).
- Proof: display-contents-details-001 ios .9849 -> .9999, android .9851 -> .9992, web 1.0 as before;
  appearance-auto-details-list-item ios .9673 -> .9997, android .9675 -> .9988, web 1.0. Sheets looked at.
- Tests: closed-details.test.mjs (3 of 3 fail without), SummaryTriangleTest(s).
- Limits (see also fix-1 and fix-2 below): vertical summaries keep the glyph; an `open` one is not in the corpus and was not drawn.

## U4 transition-paint-order (59.4 part 1)
- Wrong: groups of a view transition stood in document order; the browser makes them in paint order.
- Changed: tools/titan/vt-auto-names.mjs `inPaintOrder`, view-transition-bake.mjs.
- Proof: css-tags-paint-order and -with-entry, all three .9791 -> .9980 (natives 7500 -> 5000 px). The rest is part 2 (the
  yellow box). Two other documents changed (shared-element, dialog-in-top-layer) and their pictures did not.
- Tests: two in vt-auto-names.test.mjs, both seen failing; one needs POST_LOAD_E2E=1.

## U5 flex-children-are-items (59.16)
- Wrong: `A <span>B</span>` in a flex or grid container was one text; it is two items.
- Changed: tools/titan/extract-fixture.mjs `holdsInlineItems`.
- Proof: direction-upright-002 web .9519 -> 1.0000. The natives fail as before (ios .5810 -> .5768, android .5789 -> .5796):
  they do not lay out the floats and the ruby of this page. ONE DETAIL IS WORSE THERE: the page is vertical, and the
  natives put the two items of its flex box side by side, where one text "A B" used to stand below each other. The
  document is right now; the main axis of a flex box in vertical writing is missing on the natives.
- Tests: body-runs.test.mjs, seen failing.

## U6 inline-box-in-body-line (59.30)
- Wrong: `P<div style="display: inline-flex">...</div>S` in the body stood on three lines.
- Changed: tools/titan/body-runs.mjs; natives typography/inline/WordBox (new, twins) and one call in the line fold.
- Proof: display-contents-before-after-003 web .9712 -> .9811, ios .9691 -> .9767, android .9702 -> .9775; "PASS" on one
  line on all three, looked at.
- Tests: body-runs.test.mjs, WordBoxTest(s), seen failing. A pin of the test "a run that touches something else" is
  turned: an inline-block beside text now joins the line.

## U7 nested-floats-wrap (59.36, web)
- Wrong: the capture harness put neighbouring floats into a max-content box at every depth; only a page root needs it.
- Changed: apps/web-harness/src/sdui/ComponentRenderer.tsx `planChildRuns`.
- Proof: align-self-016 web .9236 -> 1.0000; CSS2/floats-clear/floats-bfc-003 web had a red half at score 1.0 and is all
  green. The other 32 pages with two left floats in a row are pixel-identical.
- Test: in ComponentRenderer.floatRuns.test.tsx, seen failing with the fix removed.

## U11 column-wrap-item-height (59.36, natives)
- Cause, new: css-flexbox-1 takes the item's height at the container's width and its width from the line, which is wider
  here. The natives size an item once.
- Changed: layout/flexbox/ColumnWrapItemSize (new, twins), rule T5 of ComposedTreeRules. It declares both sizes only
  where the document proves them (equally tall left floats, one line).
- Proof: align-self-016 ios .9225 -> .9989 (20504 -> 504 px), android .9217 -> .9981 (20691 -> 691). The other two pages with
  such a container and no height are unchanged.
- Tests: ColumnWrapItemSizeTest(s), seen failing on both natives.

## U10 pseudo-inset (59.37)
- Wrong: the bridge for generated boxes knew top, right, bottom and left but refused `inset`.
- Changed: content/PositionedPseudo `insets`, PseudoGeneratedBox.kt, PseudoBoxBridge.swift. The only page with it.
- Proof: anchor-fixed-pos-descendant 200 -> 0 px on both natives.
- Limit: a box with `inset` AND a side of its own is refused on both natives (fix-4; the sentence that stood here was wrong).

## U9 inserted-body-text (59.40)
- Wrong: post-load-own-text.mjs left out the body's own text; the page was refused later (pseudo-remap-mismatch).
- Changed: tools/titan/post-load-own-text.mjs. A line begun by a script is joined now (body-runs.mjs, contents-texts.mjs).
- Proof: display-contents-dynamic-pseudo-insertion-001 shows PASS, not ASS: web .9956 -> 1.0000, ios .9958 -> 1.0000,
  android .9954 -> .9997. The page was not scored; it is delivered now, so THREE CELLS MAY JOIN THE COUNT.
- Tests: post-load-own-text.test.mjs, 3 of 6 fail without. OLD PINS TURNED: the two that said body text is not compared.

## U12 slanted-word-beside-br (59.17)
- Changed: tools/titan/phrase-runs.mjs (new), phrase-styles.mjs, one condition in extract-fixture.mjs. No runtime change:
  the word becomes an `<em>` child between the pieces.
- Proof: text-decoration-skip-spaces-001 web .9955 -> 1.0000, ios .9829 -> .9879, android .9622 -> .9667; slanted on all
  three, looked at. The big letters on the natives are still a few px low (as before).
- Limit: a bold word beside a `<br>` stays plain; the natives do not join a `<strong>`. No corpus page has one.

## U13 empty-image-source (59.15)
- Changed: extract-fixture.mjs `replacedSrcFor`, `wptImageSrc` in the web harness, one bullet in
  schema/spec/04-metadata-fields.md (no schema change: `attrs` is open).
- Proof: block-max-height-004 web .9995 -> 1.0000; both natives unchanged to the pixel. OLD PIN TURNED: an empty `src` on
  an `<img>` was dropped.

## Not done
- 59.30 and 59.4 beyond the parts named in the task; 59.31 on the natives (see U2).
- Fixture baselines under tools/visual/baseline: none expected to move. A scan of fixtures/ found no `disclosure`, no
  `runs`, no generated box with `inset` and no wrapping column without a height.

## For the next wave
- iOS, boundary-shaping-009 at .9408: the baseline of a text in a fallback font. Measure it on the simulator, not on the
  Mac, because the font is the system's.
- Natives: a flex row in vertical writing runs down the page (direction-upright-002, see U5).
- Android: Arabic text is wider than Chrome's (boundary-shaping-009, bidi-lines-001).

## Suites
On the final commits: node tools/titan/*.test.mjs with POST_LOAD_E2E=1: 2881 tests, 2832 pass, 49 skipped, 0 fail. Web harness
372 pass, runtimes/web 1547 pass, Compose 4497 pass, Swift 3066 run with 3 skipped and 0 failures. The converter's own
(root Gradle) tests were not run: no Kotlin of the converter changed.
The four native fixes (U3, U6, U10, U11) were switched off once on each native: their tests fail there.

Looked at: every picture named with a new score, on all three platforms, except css-tags-shared-element,
dialog-in-top-layer-during-transition-old (0 px before and after), direction-upright-002 on Android, and
block-max-height-004 on iOS (3022 px before and after, unchanged). On Android 15 more pages that could take a new path (WordBox, `disclosure-*`
markers, wrapping columns, a details without a summary) were redrawn: unchanged.

## After the check
Six defects reported, all six reproduced, none refuted. The checker's pages (zz-*) are not in the repository; the rules are
pinned by tests. "Chrome" is the page itself in a hidden browser.

- fix-1 (U3): a closed `<details>` inside another box was not closed: buildNode puts a COPY of every nested component in the
  tree and the mark was held for the original. The mark is a symbol on the component now, which a copy keeps
  (closed-details.mjs `CLOSED`). In a div, an li, a section and an open details: closed on Android as in Chrome.
- fix-2 (U3): a summary the bidi bake took apart gets no list-item declarations, only the stamp `marker-not-baked`. On Android
  the right-to-left summary is back on its row, without a glyph. LIMIT: natives show no triangle there, and web shows it at
  the left as before the lane; Chrome has it at the right.
- fix-3 (U2): letters leave their inline box only if the box does nothing beyond colour, font and place. The page is asked:
  computed style against a bare `<span>` in the same spot (bidi-joined-runs.mjs `inlineExtras`). `visibility: hidden`,
  `opacity`, a border and `position: relative` keep their box, as before the lane: web and Android looked at. Those words
  stay unjoined, as in the base.
- fix-4 (U10): `inset` with a side of its own is refused on both natives and logged. The wire keeps keys in the order of
  their FIRST appearance, so not even Kotlin, which keeps that order, can know which is later. No corpus page has the pair
  (one page has `inset` at all).
- fix-5 (U11): an item that stretches is as wide as its line; `align-self: auto` reads the container's `align-items`. The
  checker's row 1 is 200x40 on Android, as in Chrome. Older and not touched: three 60px floats in a 150px item stand in one row.
- fix-6 (U5, iOS): the text of a flex or grid box behind or between its children is an item of its own, in place (new
  StyleEngine/layout/flexbox/FlexOwnTextItems.swift, twin of the Kotlin one; called as rule T6 of ComposedTreeRules). `A <span>B</span>
  C <b>D</b>` is "A B C D" again on iOS, as in Chrome and on Android; also looked at: grid, column, wrap, space-between,
  inline-flex, text behind only. A text that only leads keeps the old path, so no corpus page moves: the 8 pages with such
  runs are byte-equal before and after. LIMITS: a box with its own selectors or media keeps the old order; ranged lines and bold
  words of a text cut into items are not drawn (logged; the same on Android).
Corpus: all 1435 pages read again with the repaired code: 2870 fixtures, 0 differ from the lane's before the repair, so the
documents and carriers.json stay as they were. Android, all 13 native carriers drawn again: the numbers above, to the pixel.
Suites: tools/titan/*.test.mjs with POST_LOAD_E2E=1: 2885 tests, 2836 pass, 49 skipped, 0 fail. Each new test was seen
failing with its fix removed (tooling, Compose).
iOS (Mac replay, repaired tree wave59/fix-lines): the 13 native carriers give the lane's numbers. Looked at on own pages:
closed details in a div, li, section and open details as in Chrome; the right-to-left summary on its row, no glyph; hidden and
faint Arabic letters stay hidden and faint; the stretched column-wrap item is 200x40. Seen there and older than the lane: Android
does not centre an item (`align-items: center`) in a column-wrap line wider than its box, and both natives lost the alef of an
unjoined `اب` before the lane (iOS draws it now, Android still not).
Swift tests: PositionedPseudoTests (fix-4), ColumnWrapItemSizeTests (fix-5), PseudoBoxBridgeTests, FlexOwnTextItemsTests (fix-6),
ComposedTreeRulesTests pass; fix-6's test was seen failing without the call. fix-3 changed tooling only, it has no Swift test.
A MISTAKE OF THIS REPAIR: `vite --open false` is read as "open the path /false", so at 16:10 one tab
(http://localhost:4983/false) opened in the user's own Chrome. The server was stopped a minute later; the tab was left alone,
it can be closed. Start the harness without any `--open`.

STATUS: COMPLETE
