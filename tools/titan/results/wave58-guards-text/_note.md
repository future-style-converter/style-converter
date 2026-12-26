TREE: $LAB/trees/L47-guards-text

Lane L47, branch wave58/L47-guards-text, cut from wave58/join (07c47254c). Twelve review findings (review-F2.json), all twelve true, all fixed, seven commits.

## U1-pixel-picture (c550e6099)
- Wrong: a PNG data URI of a header alone, or with a chunk length near the largest Int, read past the array inside composition and ended the app.
- Changed: OnePixelPicture.kt, a size check in front of the header and an overflow-safe chunk bound. iOS decodes with UIImage and has no such reader.
- Proof: OnePixelPictureTest, seen failing (ArrayIndexOutOfBounds, IndexOutOfBounds).

## U2-offset-range (64f018e1e)
- Wrong: `Int(d)` on an offset such as 1e30 traps on iOS; no `try` catches that.
- Changed: IRTextStyle.offset (32 bits, like the Kotlin reader), used by the ranged decorations of IRWireV2Reader too; IRValue.intValue gives nil past the range.
- Proof: PhraseStylesTests.testAnOffsetNoTextCanHaveIsADecodeError; without the fix the test process dies ("Double value cannot be converted to Int").

## U3-justified-counts (5d5acb669, iOS only)
- Wrong: the lines were folded from the marked text (bold words in their own face), the counts per paragraph from the unmarked one and 1/64 px narrower. The real last line could be stretched.
- Changed: ComponentRenderer.swift, one `folded` text and one width for both. Compose has no such count: BrokenRunJustify takes the lines themselves, in the marked faces.
- Proof: JustifiedLinesTests.testTheLastLineOfATextWithBoldWordsIsNotStretched, drawn at 20 widths; without the fix wrong at 5 of them (150 px: last line ends at 146 in place of 85). The first form of this test passed without the fix and was replaced.

## U4-box-variables (1bf8a322e, both)
- Wrong: ComposedTreeRules `opened` dropped an inline box together with the custom properties its children inherit.
- Changed: a box with variables is not opened. Proof: ComposedTreeRulesTest(s), seen failing on both.

## U5-ink-gaps (9289fbe13, Android only)
- Wrong: one nested clip per descender gap (StackOverflowError on a long underlined line), and the gaps were measured again on every draw.
- Changed: DecorationInkGaps.cutOut is one loop in one transform; DecorationInkGaps.Cache keeps the gaps per layout and is remembered at the call site. iOS was flat already.
- Proof: DecorationInkGapsTest, seen failing (StackOverflowError; found twice in place of once).

## U6-marker-log (83631cf9e, both)
- Wrong: OwnOutsideMarker gave up without a word. Now `OwnOutsideMarker::<reason>` / `own-outside-marker:<reason>`. Silent on purpose: content none and a clipping box, where CSS has no visible marker.
- Proof: OwnOutsideMarkerTest(s), seen failing. Seen on the way, not changed: Android reads an `em` margin as 16 px (ValueExtractors.extractDp), iOS refuses it and logs.

## U7-text-ranges (27dabc50c, both)
- Wrong: meta.textStyles and ranged meta.decorations count from the start of the text. Code that put text in front, cut it, or gave it a box of its own left them where they were, or dropped them.
- Changed: new TextRanges.kt / TextRanges.swift (moved, cut, taken, joined). On iOS IRMeta is copied with `with { }`; no rewrite of an existing IRMeta names its fields any more.
- From the findings: InsideMarkerText, ContentsPseudoText, PseudoTextBidi, UAButtonBox.metaWithoutBox, and a log for a range past the text (PhraseStyles).
- Found by looking for the same cause, both: PseudoTextFold, PseudoInlineBox, FieldsetBox, CalcHeightCells, TableContentsFixup, the clamp cut (the ranges end where the text ends; the "…" stays plain), ContentsUnboxing.
- Android only: FlexOwnTextItems. ContentsUnboxing now copies a grandchild whole; it had lost runs, ranges, marker, language, attributes.
- iOS only: TextControlLine, InsideMarkerFirstLine, StaticAfterInlineStart, UnbrokenMembers, VerticalBoxLine, VerticalTextAmongBlocks, IRComponent.withContent (it had dropped textStyles), and the older decoder of IRModels, which did not read the offsets of a decoration.
- Proof: TextRangesTest / TextRangesTests, PseudoInlineBoxTest(s), CalcHeightCellsTest(s), each seen failing on both platforms. NOT covered by a test of their own: FieldsetBox on iOS and the iOS-only places above (one line each through the tested helper; their existing classes pass).
- Changed pin: PhraseStylesTests calls TextRanges.moved in place of PhraseStyles.moved (same rule, moved).
- Limit: pieces cut out of meta.runs carry no ranges. The producer never writes textStyles and runs on one element (scan: 0 pages).

## Pictures
- Scan of all 1435 documents of w58-trial: textStyles on 325 pages, on none of them together with a marker, generated text, clamp, table, fieldset, button, flex or display: contents; ranged decorations on 12 pages (css-text-decor/text-decoration-inset-*), each a leaf h1 without runs, children, generated text or clamp; no range past the text, no opened box with variables. So U1, U2, U4 and U6 reach no picture, U3 one (block-ellipsis-032.tentative, iOS), U7 three (display-contents flex, Android), U5 every page with a skip-ink underline.
- iOS, all 1435 pages with the final sources, against join1/ios3: 1430 identical, 4 differ by one colour level in 1 to 24 pixels (two buttons, two backdrop filters; not reached by any rule here), and block-ellipsis-004 differs. That last one is not from this lane: its picture is byte-identical to lane L43's own (l43/mac1), which was joined after ios3 was drawn. Looked at it: right now, the clamped box stays open at the marker like the reference.
- Android, the 93 pages that U5 and U7 reach, against join1/droid3: 93 of 93 identical.
- No cell should flip and no wrong picture becomes right: these are guards for documents the test pages do not contain.

## Tests run
- Kotlin: 273 of 273 (new classes, Clamp*, PhraseStyles, Decoration*, InsideMarker*, content.*, ContentsUnboxing*, FlexOwnTextItems, CalcHeightCells, TableContentsFixup, FieldsetBox).
- Swift: 19 classes (120 tests) and a second run of seven after the last test edits: pass. Then 22 neighbouring classes on the finished tree (165 tests: Clamp*, Decoration*, UnbrokenMembers, TextControlLine, StaticAfterInlineStart, Vertical*, IRModels, UAButton*): pass.
- spec-cite-validate: 15 of 15.

## Risks and next wave
- Joining: ComponentRenderer.swift (two places) and ComponentRenderer.kt (three lines around inkGaps); drawBand and drawRanges take a cache in place of a Boolean.
- Next wave: read `em` margins the same way for the outside marker on both platforms.

STATUS: COMPLETE
