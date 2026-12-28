TREE: <scratch>/w60/trees/ios (branch wave60/ios, on campaign/wave60 7ce33ee08); documents: check-5/ir1, ir2, reader4-pages, docs5/corpus

# iOS lane, round six: code blocks, floats, broken line heights, controls

Numbers "row N" are rows of the checker's pages, 0-based; own rows are in the lane's pages i6-x and i7-x. "ink" = left, top, right, bottom in the row, Chrome / before / after.
All paths below `runtimes/swiftui/Sources/StyleConverterRuntime/`. New logic is in new files; ComponentRenderer has call sites.

## U1-code (task A)
Wrong: `<pre><code>` with coloured spans put every token on a line of its own. Cause: `LineFold.fold` refused a text with a tab, and the break before `</code>` made a line that the older path then split. An italic token of the monospaced face was upright.
Change: `TabStops` (css-text-3 §4.2: a tab goes to the next stop; `tab-size` as number or length), `LineFold` (no refusal, a break that ends the block makes no line), `InlineSpanRing.alignment` (a tab is one wide space), `SlantedFace`.
Proof: page r4p-docs; own rows 0 to 13 (tokens, tabs, tab-size 4, comment over a line, long line cut, pre-wrap, a span per line, nested tokens, marks).
## U2-floats (task B 1, 2, 4, 5, 10, 11, 14)
Wrong: `FloatFlowHost` refused floats alone, a float behind words, a list item, an absolute child, a line of boxes, a `<pre>`; a float did not reach the next paragraph.
Change: these are taken. `FloatReport` (a block tells the one around it where its floats hang; and where the line of a float behind words starts), `FloatHangs`, `FloatFlowWalk` (`encloses`, `behind`, hanging floats), `ComponentRendererFloatMarkers`. `<br clear>` ends its line; alone on its line it is as high as an empty line. A label that clears stands beside the second field.
Time (14): `FloatFlowMemo` keeps the solved layout. A page with 60 floats: 1.12 s to 0.86 s for the whole picture, 0.49 s of it without a float.
Proof: f5-a, f5-b, f5-c, f6-a: all rows of mustFix 1, 2, 4, 5, 10, 11 looked at; f6-a 1 (six thumbs) 3 to a row; f5-c 13 label at 40 / 63 / 40.
Still refused (written in SHARED-7.md and the code): shape-outside, right-to-left hosts, vertical text, pre-wrap and pre-line, negative margins.
## U3-broken-line-heights (task C)
Wrong: every line of 21.6px was rounded up. Change: `UnevenLines`: the text is laid out once, reads its own place on the page, and is drawn with line i at round(top + i * L); `LineRows.of(phase:)`. The box keeps n * L.
Proof: own rows 14 to 19 (line tops 5, 27, 48, 70 as in Chrome); event-schedule badge whole; the 1435 scored pictures: 13 line-clamp pictures nearer, 4 by at most 11 pixels further (looked at: the lines stand as in Chrome, the letters are the machine's).
## U4-controls (task B 7, part of D)
Wrong: the native look ignored font, colour, width in per cent, `rows` and `cols`. Change: `PlainControl` (the browser's frame as a box, width of a letter measured in Chrome), `StyledControl` (hands inherited values down, the browser's resets), `LineAtom.isCut`, `BoxLine.lowerSide` 0. `all: unset` on buttons, links, headings, phrases.
Proof: u5-a, u6-a, ck-controls: 28 to 30 rows equal to Chrome; own rows 25 to 33.
## U5-system-font (task B 15)
Wrong: weight 500 and 600 were UIKit's 510 and 590, so a full line lost a word. Change: `SystemUiLine.opticallySized(axis:)`; `fitting` only for sizes with a part of a pixel. Proof: u5-a and u6-a, rows S12.
## U6-small-boxes (part of D)
`GridTextItem` (hole of a ring), `ShownInHidden`, `TableSpanGrid.isMirrored` and `CollapsedBorderConflict` (right-to-left tables), `TableSharedColumns` (two pictures in two cells), `TableCellExtents` (nested table), `RoundedBox.bareCorners` (dark pixel of a note), `LineFold.quotes` (inner marks), `BlockMarginRun` (`font`, `big` and other phrase tags), `FlowNamedAutoMargins`.
Proof: r4p pages; own rows 20 to 24, 34 to 47; u5-b 1, 24, 25; r5-a 38; r6-sc 8, 9.
## U7-used-widths (found on the way, and the rest of "body with max-width")
Wrong: a block with `max-width` smaller than the page was drawn that wide, but everything in it counted from the whole line: text crossed the edge of the card. On every page with a `max-width` card.
Change: `ContainingBlockBasis.definiteBorderBox` applies max-width and min-width. `FlexBasisValue.mixed` (`flex: 0 0 calc(50% - 8px)` was no basis at all), `GridImplicitColumns.extend`, an absolute picture with `max-width`.
Proof: own rows 0 to 8, 15 to 24 of i7-x; u5-body; u5-b 19, 21, 27.

## U8-legends-buttons-pictures (found on own pages i8-x, i9-x, i10-x)
Wrong: a button of one word (`a { display: inline-block; padding: 8px 16px }`) in a sentence was painted over the lines around it; a legend with `text-align: center` or auto margins stood at the left; cells with `border: 1px solid` had black lines under a coloured text; `img { width: 100% }` in a box with a `height` was too small, in a grid item as wide as the whole grid; `h3 { display: inline }` was plain; the words after `img { display: block }` stood beside the picture or as low as a line picture leaves them.
Change: `WordBox.isTall`, `FieldsetFrameMetrics.share` and `legendLeft`, `FieldsetValues.withFieldsetDefaults(inherited:)`, `TableCellBox`, `ReplacedImageView`, `GridStretchWidth.areas`, `PhraseMember.headings`, `LineAtom.isAtom`, `TextAmongBlocks.isInFlowBlock`.
Proof: u5-b 29 (3213 pixels unlike Chrome to 61), i8-x 5, 6, 9, 16, 17, 18; i9-x 2 to 17; i10-x 0 to 14; i11-x 0 to 7. A first form of the heading rule made every `<h2>` an inline box; the 30 pages showed it, the 1435 pictures did not: draw the pages too before a join.

## Old pins changed
- PageFloatsTests.testARowOfFloatedLinksWraps: floats alone are taken now (pinned the refusal); testTheScoredDocumentsItTakes: 20 more documents with rows of floats and a clearing `<br>`, each drawn the same as before.
- StyledControlTests.testUnstyledControlStaysNative (now testUnstyledControlKeepsTheBrowsersFrame): pinned that a font of its own is ignored. testAnAreaHasItsRows: the height instead of padded lines, and a longer value is cut.
- TableGuardsTests.testAnImageOrAControlInALooseBlockIsContent: asks for the id, not the tag. TableFittedColumnsTests.testATableWithAnUnknownCellKeepsItsLayout: a float in a cell is known now (mustFix 11).

## Not done, and why
- Alignment of a legend by the attribute `align`, the colour of `::placeholder` in two of the checker's rows, `font-size: inherit` on `small` and `code`: they are not in the document (converter or reader).
- f6-a row 10: two `style` attributes on one element; the reader keeps the second.
- Marks of `text-emphasis`: not cheap (each letter needs a place of its own in a line that TextKit lays out).
- `grid-column: 1 / -1` in a grid that also gets implicit columns (u5-b 20): the numbers of the lines are counted before the columns are added.
- Floats in a right-to-left host, and beside `pre-wrap` or `pre-line` text: the older path draws them.
- The ground of a `display: block` span inside code goes only as far as its letters.
- An inline-block around one picture without text shows no ground in the space under the picture (i11-x 9).
- ck-fonts-em 52 (three columns in a box 3px wide): Chrome draws nothing of the pictures, here one is drawn in its own size. It was wrong before too.

## For the next wave
- The page checks need the drawings of all pages, not only the 1435 documents: two faults of this round were seen only there.
- Android: the shared rules of this round are in SHARED-7.md (entries "ios 14:27", "14:56", "15:13").

## Proof of the whole
- Tests: 3418, 0 failures, 1 skipped, on the final code. Without the fixes: on the sources of the base commit 28 of the 32 tests of U1 to U7 that compile there fail, and with the fixes of U8 switched off all 7 of U8 fail. Four pass on the base too and only pin what must stay: testACommentKeepsItsLine, testATableInACellIsAsWideAsItsLine, testAWordStandsOnTheLastLineOfABoxWithAFloat, testTheSecondLineOfACell. Two name new functions and do not compile there: testATabReachesTheNextStop, testTheRowsHangOnThePhase.
- 1435 scored documents, final code against the last round: 22 changed. 18 nearer to the reference (5 counter styles, 8 block-ellipsis, 3 discard-multicol, text-decoration-color, text-decoration-inset-014), 4 a little further (block-ellipsis-022 to 025: 3 to 11 pixels of the edges of letters; the lines stand as in the reference). The 4 documents of changed.txt are unchanged and right.
- The 30 pages: 507259 pixels unlike Chrome before, 464371 now. The checker's and the seven new pages: 1464094 before, 1088088 now.
- Slightly further on the 30 pages, all by lines or boxes with a part of a pixel: api-reference, comment-thread (text area 104.8px high, drawn 104, in Chrome 105), docs-getting-started, faq-membership, order-confirmation-email, product-page, recipe-floated-photo (100 to 1600 pixels each, heights of the pages within 1px of before).

## Cells that may change their verdict
Only the 22 of carriers.json (U3); nothing else in the corpus moved.

STATUS: PARTIAL — left: legend `align`, two values lost before the runtime, text-emphasis marks, grid-column to -1 with implicit columns, ground under a picture in an inline-block
