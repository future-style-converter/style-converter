TREE: $LAB/trees/L15-lists-text

Lane L15-lists-text, wave 58. Branch wave58/L15-lists-text, one commit per unit. Numbers are SSIM against Chrome's picture;
"lab" = the Android lab emulator (droid.sh) or the Mac replay (mac.sh). Before = wave57-final (Android) or the unchanged Mac base (iOS).

## U1-contents-counters (extraction, all three platforms) — built
Wrong: an element with `display: contents` opened a counter scope of its own, so counters started again in every such parent
(counter-order-display-contents 1,1,1 for 1,2,3) and an element's own reset/set ran on a box it does not have
(counter-reset-increment-set-display-contents 667 for 7). css-lists-3 §4.6: an element without a box does not touch counters.
Changed: tools/titan/counter-bake.mjs (+ test). Proof: 35 tests pass; with the old file the 3 new ones fail. Extraction before/after
over 1435 tests: exactly those two documents change. Web probe: both PASS 1. iOS replay with the new documents:
.9903→.9993 and .9950→.9991. Android lab: .9866→.9980 and .9945→.9985, picture looked at: 7. Both tests passed before with a wrong number.

## U2-marker-digits (both natives; 58.38) — built
Wrong: `1.` was 2 to 4 px narrower than `2.`, so markers with a 1 (and inside text after them) stood off.
css-lists-3 §2.2 / the browser's rule: `::marker { font-variant-numeric: tabular-nums }`.
Changed: ListMarkerTextStyle.kt (TABULAR_NUMS); ListMarkerDigits.swift + 4 one-line calls in ComponentRenderer.swift.
Pin updated because it encoded the defect: ListMarkerTextStyleTest "an empty inherited style narrows to Inter…" (now expects tnum).
Mac replay of U1-U7 over ALL documents (1435 compared): 70 pictures move, no pass/fail flip. first-letter-exclude-inline-child-marker .9586→.9921,
change-list-style-type-001 .9693→.9947, counter-list-item .9741→.9798, slot-order .9963→.9991. Android lab: .9547→.9877, .9649→.9901.
Lower but as Chrome's own `::marker` draws it, because these reference pages are plain text, not lists: descriptor-suffix ios
.9955→.9703 (web scores .9721 for the same reason), marker-text-matches-decimal(-leading-zero) .999→.991 (web .9909),
cssom-negative/pad-setter .9995→.996. All still pass. Chrome checked with a small page of real lists: `(1)` and `(3)` equally wide.

## U3-inside-marker-first-line (both natives; "second line after an inside marker") — built
Wrong: an `inside` marker stood beside the whole item, so a block after the text started behind the marker (x 78, not 56).
Changed: twins InsideMarkerFirstLine.kt/.swift, one call in each ComponentRenderer. CSS 2.1 §9.2.1.1, css-lists-3 §3.5.
change-list-style-position-001: Android .9904→.9964, iOS .9916→.9978. Measured again at HEAD, picture looked at: right
(U11 broke it in between, see Corrections).

## U4-reversed-start (web; 58.36) — built
Wrong: `<ol reversed>` whose items carry `value` counted from the number of items. Changed: ReversedListStart.ts + call in NodeRenderer.ts.
Test in WidgetAttrs.test.tsx (21 pass), SEEN FAILING without the call. Web probe counter-list-item PASS 1; list reads 32,31,30,29,35,34.

## U5-clamp-hanging-space (Android) — built
Wrong: four red spaces and the "…" after them (block-ellipsis-032). css-overflow-4 §4.2 drops hanging spaces before the "…".
Changed: PreBreakPipeline.kt (spacesHangBeforeMarker, alignsAwayFromStart), BrokenRunJustify.kt, call sites in ComponentRenderer.kt.
Android .9453→.9606: PASSES. Picture: no red, right-aligned and justified rows at their edges.

## U6-text-cut (Android; "text lines cut after a transition") — built
Wrong: five lines in a 50 px box were moved 25 px up (counted twice). Changed: ComposedLinePitch.firstLineTopPx.
animating-new-content .9792→.9993, -subset .9877→.9995. 32 documents with text taller than its box pictured: only these two move.

## U7-link-strip (both natives) — built
Wrong: a 1 px line of the link's colour around the white part of scope-visited. Changed: twins PaintedInlineHost.kt/.swift.
Android .9937→.9947, iOS .9952→.9960; the strip is gone in both pictures.

## U8-hyphenate-character (Android) — built
Wrong: Minikin painted its own hyphen although the author wrote `hyphenate-character: ""`. Changed: DictionaryCuts.kt.
hyphenate-character-002 .9503→.9757 (one break, phena/tion, still differs: another dictionary).

## U9-generated-text-style (Android) — built
Wrong: text of `::before`/`::after` that is not folded into its element was drawn in Roboto and in default colour and size.
CSS 2.1 §12.1: it inherits. Changed: PseudoTextMetrics.kt (parityStyle family, withInherited), ContentApplier.kt.
counter-list-item .9292→.9782: PASSES (with U2). 33 of its 41 documents pictured: 23 better, 2 lower
(name-case-sensitivity -.0004, display-contents-before-after-003 -.0001). The other 8 are in carriers.json, not pictured.

## U10-calendar-markers (extraction; both natives) — built
Wrong: cjk-earthly-branch and cjk-heavenly-stem were not in the marker table, so both natives drew 1. 2. 3.
css-counter-styles-3 §6.4: fixed styles, past their range cjk-decimal. Changed: counter-style-table.mjs, counter-style-names.mjs.
Test in counter-style-bake.test.mjs: 42 pass; with the old table file the new one fails (41/1). Web probe: all six stay PASS.
iOS replay, base → now: earthly-branch-201 .8615→.9667 PASSES, heavenly-stem-204 .8831→.9703 PASSES, 203 .9716→.9897,
206 .9724→.9904; 202 .6762→.7018 and 205 .6789→.7077 stay red (text wrapped behind the marker, see next wave).
Android lab: the right characters now, still red because of the CJK face and its 1 to 2 px lower row: 201 .8584→.8857,
204 .8806→.9030, 202 .6573→.6793, 205 .6592→.6786; 203 and 206 pass and rise.

## U11-inside-marker-text (both natives) — built
Wrong: an `inside` counter marker stood in a box of its own with a 4 px gap for a space that is 7 px wide at 25 px, and a long
row did not wrap where the browser wraps. css-lists-3 §3.5: the marker is the item's first inline box.
Changed: twins InsideMarkerText.kt/.swift (`join`), one call in each ComponentRenderer; the web runtime does this since wave 27.
Keeps the old row for: right-to-left text and Arabic digits, ASCII digits of decimal lists (equal-width digits, U2), and `、`
markers. The last was tried and taken out: iOS then broke the ideographs over a box one line high (cjk-decimal/004).
iOS replay, base → now: armenian-007 .8363→.9637 PASSES, -008 .9351→.9852 PASSES, bengali-117 .8627→.9540 PASSES,
cambodian-159 .8497→.9490 (a hair under), 006/009/116/118/158/160 all up. Pictures looked at: right, also where rows wrap.
marker-text-matches-decimal(-leading-zero) .9996→.9908 is U2, not this unit.
cjk-decimal/001 reads .9919 in the gate and .973 in the replay, before and after: replay noise, not a loss.
Android lab, before → now: armenian-007 .8507→.9912 PASSES, -008 .9423→.9946 PASSES, 006 and 009 up.
LOSES ONE CELL: cambodian-158 android .9605→.9481. Looked at: the gap is now the 7 px of the reference; Android's Khmer digits
have other shapes and are wider than macOS's, and the gap that was too narrow made up for part of that. Also lower for the
same reason: cambodian-160 .9887→.9848 (passes), -159 .7456→.7444, bengali-117 .8516→.8472, -118 .9917→.9883 (passes),
georgian .9974→.9963 (passes). Not special-cased: right by CSS, a font matter. Net of U11 on Android: +2 -1.

## Tests: all run (05:00 to 05:37)
Kotlin: the whole :runtime unit test suite passes, 4053 tests. Swift: whole suite 2684 tests, three assertions of LineBoxPinTests fell
because of a test of this lane (fixed, see Corrections) and BackgroundImageURLTests.testPercentEncodedDataURIDecodes failed once
and passed in the next whole run (an image cache, not this lane). After the last test change: the lane's classes and LineBoxPinTests, 92 pass.
SEEN FAILING without the fix, one change at a time (Kotlin) or one class each (Swift):
- U2 ListMarkerTextStyleTest, InsideMarkerFirstLineTests.testMarkerDigitsHaveEqualWidth; U3 InsideMarkerFirstLineTest(s)
- U5 PreBreakPipelineClampHyphenTest (both rules), BrokenRunJustifyTest; U6 ComposedLinePitchTest
- U7 PaintedInlineHostTest(s), also with only the generated-content check taken out; U8 DictionaryCutsTest; U9 PseudoTextMetricsTest
- U11 InsideMarkerTextTest(s): symbol rule, string rule and persian digits (Kotlin each alone, Swift together), and `join` returning null (Kotlin)

## Dropped
- The gap after the minus sign: that is Chrome's own `::marker`; the reference is another page of plain text. Nothing to fix.
- hanging-scrollable-001: Chrome has no hanging-punctuation; the difference is not on the wire.
- available-size-011: Chrome's full-width letters are 16.33 px on macOS, 16 on the natives; a font matter.
- counter-004 Android (system Georgian face), bidi-plaintext-br-001 (wider glyphs): fonts.

## Fixture baselines that may move
Fixtures with numbered lists (digit width) under fixtures/properties/lists on Android and iOS. U5-U9 act in WPT capture only,
except the hanging-space rule and the alignment of broken runs (clamped text with preserved spaces: no fixture has it).

## For the next wave
- `text-align: justify` does not exist on iOS (TextAlignExtractor falls back to leading). Its lines are known in
  PlaceholderLabel (`broken.text`), so a twin of BrokenRunJustify is possible, but it must measure bold members, which
  GreedyLineBreaker does not. Seen in block-ellipsis-032, third box (passes).
- display-contents-before-after-003 passes on Android with a wrong picture: P / AS / S on three lines, the reference has PASS on one.
- Ideographs: cjk-decimal/004, earthly-branch/202, heavenly-stem/205 need a line breaker that breaks between ideographs on iOS;
  then the `、` clause of InsideMarkerText can go on both natives.
- A decimal `inside` marker (`1.`) in front of text that wraps still keeps the second line behind the marker on both natives.
- arabic-indic/102 Android .823 and cambodian/159 Android: other digit shapes, a font matter.

## Corrections
1. MUST-FIX, right: U11 took the bullet of the one-item list that U3 builds and redrew it as text. Reproduced in the checker's
   pictures (bullet 8 px left, a small glyph). Now `join` asks the item's resolved marker state and declines what the row paints as a
   shape (disc, circle, square) and a `<string>` marker, which carries its own spaces and got an extra one (U3 can hand one on too).
   Twins; tests on both sides include `join` on what `split` writes. Drawn again at HEAD: Android .9964, 1621 → 1438 pixels unlike
   the reference; iOS .9978; the painted disc stands in its 22 px box and `axxx` at the item's edge, looked at on both.
   Blast radius, HEAD before against now: iOS all 1435 documents, only this picture moves (three others by 1 colour step or replay
   noise: two backdrop-filter pages and nth-child-of-attr-largedom); Android the 18 carriers of U3, U7, U11, only this one.
   So the U11 carriers are right as they stand; the document belongs to U3 alone.
2. cambodian-158 android stays lost (.9605→.9481), net of U11 on Android +2 -1. Accepted knowingly, a font matter: the marker gap now
   equals the reference; to keep the cell the rule would have to name a script because of its face.
3. Right-to-left test: Kotlin now uses the same blocks as Swift. Pinned with the persian marker `۱.` in both.
4. Link strip: SwiftUI wraps before the generated-content fold, as Compose does, and both take an empty `pseudos` for none.
   Pinned in both. No picture moves (1435 documents).
5. Found by running the tests:
   - PaintedInlineHostTest did not compile (missing import). It would have stopped every Kotlin test of the joined tree.
   - Pin changed, U5: PreBreakPipelineTest.theClampAloneNeverFires used the very text of block-ellipsis-032 with its eight hanging
     spaces, so it held the defect. It has one space now; the eight are in PreBreakPipelineClampHyphenTest.
   - Pin changed, U11: ListMarkerSuffixGapInsideRasterTests. Its control row is joined text now, so a real 6 pt space follows, not
     the 4 pt stand-in; the `、` row it guards has not moved.
   - InsideMarkerFirstLineTests left a 16 px Inter in the font cache, which LineBoxPinTests then measured. The digit test registers
     Inter by itself and draws at 24 px; the others need no Inter.
STATUS: COMPLETE
