TREE: <scratch>/w60/trees/android

Branch wave60/android, on campaign/wave60 33a1f7613. Paths below are under runtimes/compose/src/main/java/com/styleconverter/runtime.
"unlike" = share of pixels that differ from Chrome's picture of the same page, in per cent; "row n" = sum of a row of the checker's page (smaller is better).
Before = pictures of the exact joined head (58 documents: the checker's pages, the 30 pages, the 12 extra pages, the 6 pages of the reader).

U1-table-rows (check 6 no. 4; fixed table; col widths)
- Wrong: TableSpanGrid refused a table when a row had any declaration it does not draw (cursor, counter-increment): the row lost its cells. `table-layout: fixed` without a width was laid out fixed. A `<col>` width was not handed to the cells.
- Fix: table/TableSpanGrid.kt `paintsNothing`, table/CollapsedBorderConflict.kt, table/PageTableSizes.kt.
- Proof: BoxesOnPagesTest aRowThatPaintsNothingKeepsTheColumns, aFixedTableWithoutAWidthIsNotFixed, columnsHaveWidths. q6-a rows 7 to 10, 13, 14 looked at.

U2-least-width (no. 7)
- Wrong: the least width of a text was one letter under overflow-wrap: break-word; a flex item was cut in the middle of a word.
- Fix: typography/TextStyleApplier.kt `breaksLeastWidth`, one call in ComponentRenderer. `anywhere` and `word-break` keep the old width.
- Proof: ItemsOnPagesTest breakWordKeepsTheLeastWidth. q6-a row 40 looked at.

U3-picture-share (no. 8)
- Wrong: the basis of a picture in a flex row was its width attribute, the per cent width was used only when it was drawn.
- Fix: layout/flexbox/FlexFlowItem.kt `shared`, `natural`, `content`; FlexFlowLayout.kt, FlexFlowContainer.kt.
- Proof: ItemsOnPagesTest aShareOfTheRowIsThePicturesBasis. p6-c row 27: 31239 -> 789; q6-a row 43: 31239 -> 789.

U4-generated-boxes (no. 9; counter in a cell; place-items in an inline-grid; stacked inline-grid chip)
- Wrong: a floated ::before was left out; the generated text of a cell was a box beside the cell; the words of a grid without elements were no item; inline-grid was a block.
- Fix: content/PseudoSpan.kt `floated`, `wordsOfAGrid`, CELLS; content/PseudoDeclarations.kt; ComponentRenderer.extractDisplayConfig(composed).
- Proof: aFloatedBeforeIsAFloat, aCounterIsInsideItsCell, theWordsOfAGridAreAnItem. r5p-help (round letters), q6-a rows 34, 35.

U5-controls-as-items (no. 10; the button and select half of no. 1; select with flex: 1; styled button 6px low)
- Wrong: the browser's own size of a control was taken for a declared one, so nothing stretched it.
- Fix: widgets/ControlAsItem.kt, StyledControl.kt, NativeFrame.kt (a button with a size is a box too), ControlOwnWidth.kt (keeps the own width as the least one).
- Proof: aColumnStretchesItsControls, aRowOfKnownHeightStretchesItsControls. q6-a rows 45 to 47: 2850 -> 756, 1166 -> 245, 2015 -> 1050; p6-c row 11: 2175 -> 1066.
- Pin changed: TableGuardsTest "an image or a control in a loose block is content": a button with a width is a box now, as a field was already.

U6-shade (hero)
- Wrong: absolute children were always painted over the flow of their box.
- Fix: layout/position/AbsoluteMount.kt `under`, AbsoluteLayer.kt `standsUnder`: only when every box of the flow is positioned and later in the document.
- Proof: theShadeIsUnderTheWords. r5p-company: words over the shade. `align-items: flex-end` with min-height and the three floats of 33.333 % are right on the same page (24.6 -> 24.2; what is left there is one more line of wider letters above, which moves the rest of the page).

U7-marker-style (li::marker)
- Fix: lists/ListMarkerOwnStyle.kt (colour, weight, style), two calls in ComponentRenderer. Proof: aMarkerHasItsOwnLetters. r5p-help (the coloured bold numbers) looked at.
- Pin changed: InsideMarkerFirstLineTest reads the source of the call, which has one more function round it.

U8-no-box (hidden noscript and template)
- Wrong: display: none elements between two blocks were inline boxes with a line of their own; the blanks round an inline box between two blocks were lines too.
- Fix: layout/NoBox.kt (called at the end of composedCanvasRoots), spacing/TextAmongBlocks.kt.
- Proof: aHiddenBoxMakesNoLine, theBlanksRoundHiddenBoxesAreOne, aBlankBesideABlockMakesNoLine. h6-sheets 14.7 -> 7.4; h7-soup was 101px too long, now 7px too short (the rest is the converter's: broken tags, `<br>` in the nested list item).

U9-measured-line (archive link, border longer than its words, tags)
- Wrong: a document that was read after its layout has the widths of Arial and Georgia on every box; Android's letters are wider or narrower.
- Fix: layout/MeasuredLine.kt, last step of composedCanvasRoots, a modifier in StyleApplier. Only boxes that were one line in the document's measure; a row with an item that grows keeps all widths.
- Proof: aMeasuredLineStaysOne, aMeasuredInlineBlockIsAsWideAsItsWords, aMeasuredButtonKeepsItsWidth, noMeasureNoLine. r5p-blog.

U10-middle-cell (display: table, vertical-align: middle, a height)
- Fix: table/MiddleCell.kt, one step in SlotComposer. Proof: aWordInTheMiddleOfATable, columnsHaveWidths. q6-a rows 30 and 33 (the first had no text at all), p6-b row 56.

U11-clamped-width (first line of a clamped paragraph past the card's edge)
- Fix: typography/wrapping/UnbrokenWidth.kt, one modifier. Proof: aClampedTextWantsItsWholeLine. s6-cards 24.0 -> 22.4: picture 50px wide as in Chrome, no word cut.

U12-drop-cap
- Wrong: the letters (79px high) were cut to the height of the box before their line was centred.
- Fix: typography/ComposedLinePitch.kt `uncut`: letters more than a fifth taller than their box are measured whole. Proof: ComposedLinePitchTest lettersTallerThanTheirBoxAreMeasuredWhole. r5p-blog and six drawn variants.

U13-float-sides (float in a right-to-left block, kept spaces beside a float)
- Fix: layout/FloatMirror.kt (same names as on SwiftUI), FloatFlowHost/Items/Layout, LinePieces, PieceLines. Proof: aRightToLeftBlockHasFloats, keptSpacesFlowBesideAFloat; the four rows of the SwiftUI lane drawn and looked at.
- Left: in a right-to-left block a line of left-to-right words is 3px (one blank) too far left, because the blank at its end stands on the right. Older than this round, small.

U14-page-change (C)
- The test app shows a page that was another one first (--es pageChanges document,width,scheme). 58 pages: after another document, width and scheme, and after another width and scheme alone, no pixel differs from the fresh page. Nothing had to be repaired: StylePage starts a new composition for a new document (key(document)), IntrinsicMemo lives inside one outermost measure, RememberedSizes is keyed by constraints and density. Proof of the changed document: StylePageChangeTest.

(D) A page of 7150 css px in StylePage's own scroller, density 2 and density 3, screen pictures of the top, the middle and the end: drawn, not black. Only the capture of the whole page as one picture is limited by the texture. Nothing to repair.

Pin changed too: VerticalFlexAxesTest reads the source of the call extractDisplayConfig(flowProperties, onThePage).

Left out, with the reason
- The dotted line of <abbr>: it is drawn when the document has the declaration (r5p-shop, r5p-results). On r4p-plain the browser's rule `abbr[title]` is not on the wire. Converter.
- The circle of a nested list is drawn already (r4p-plain, h7-soup).
- The line under a heading's first letter that is 3px lower on r5p-shop: Android's letters.

Proof of the whole
- All 1435 scored documents with the final code (same app file as the page pictures) against the pictures of round six: 1434 without a changed pixel, one changed and looked at: css-writing-modes bidi-plaintext-br-001, better (U12: the Hebrew lines stood 2px too low, now where Chrome has them).
- 58 pages against the joined head: 10 changed (h6-sheets, h7-soup, p6-a, p6-b, p6-c, q6-a, r5p-blog, r5p-company, r5p-help, s6-cards), all looked at; the other 48 have no changed pixel. No row became wrong. Four rows have a higher sum: p6-b row 56 and q6-a row 30 had no text before and have it now; q6-a rows 7 and 8 have the sign in the line of the cell now, in the phone's letters.
- Density 2 against density 1, 58 pages: same boxes and lines but for rounding. s6-para (7900 css px in ONE capture) is black at density 2, as known: the limit of a picture, not of the page view (D).
- 5017 Compose tests, 55 of the test app, 15 of the citation check: none fails. Every rule was taken out once: its test failed each time.

For the next wave
- A row with `position: relative` without an offset, `opacity: 1` or `will-change` is still refused by the table (SwiftUI's TrackPaintsNothing takes them).
- WordWrap (`word-wrap: break-word`, the old name) is not read by TextStyleApplier.extractOverflowWrap; Compose breaks a long word anyway.

STATUS: COMPLETE
