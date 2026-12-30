# wave61 / lane boxes: sizes, tables, small capitals, converter, web

Branch `wave61/boxes`, head eb739d189, with `wave61/units` up to 463d3c9cd merged (LengthShare). Not merged: 36917e00c, da5600915 and later.

## U1 math-gates 8eedecdcf (converter, 02-values.md)
Wrong: properties with an expression form of their own looked for "calc(" in lower case, knew part of the functions, and took `sign()` as a length.
Changed: `ExpressionDetector`, `MathFunctionType`, `LengthParser`, the width/height/inline/block/flex-basis parsers; units rcap rex rch ric; the list of shapes in the spec.
Proof: `MathFunctionSweepTest`, `MathFunctionTypeTest`: 5 of 15 fail on the old sources. Census of the scored fixtures: 10948 components, 0 change.

## U2 web-values 4b33e3f1b, cites eb739d189
Wrong: `block-size: inherit` and its kind dropped; `right 10px bottom calc(1em)` became a position of three parts; a list that starts with url() and holds a gradient with calc() refused whole.
Changed: `LengthValue.ts`, `RawMath.ts`, `BackgroundPositionExtractor.rawAxis`, `BackgroundImageExtractor.ts`, `GenericStaticPassThrough.ts`, `borders/sides/_shared.ts`.
Proof: `MathLengths.test.ts`, 16 fail on the old sources. All own samples (9 pages) equal Chrome's pixels.

## U3 inherited-and-table-sizes f4eb21ea9
`inherit` of sizes, limits, margins, paddings, insets, gaps, radii: `InheritedSizes` (both phones), once on the composed tree. `<table>` is border-box: `TableBorderBox`. Blockified cells keep their limits: `TablePartLimits`.

## U4 box-size-math 90fa71e12
Heights, limits, flex bases, insets with a share and a length: `BoxSizeMath.kt`, `BoxSizeWithoutBasis.swift`, `AbsoluteMount`, `FlexFlowItem`, `InlineSides`, `FlexBasisValue.math`, `AbsposInsetStretch.strictInsets`. No basis: height auto, maximum none, share of a minimum 0. Unreadable: the initial value and one log line. Sample 075 (box missing on the iPhone): 7918 pixels off, now 0.

## U5 tables-translate-limits 863fca6ed
`TableOwnLimits.kt`, `TableColumnPlan.OwnLimits`: the columns and rows share the table's used size. `TransformMarginBox.moved`: a translate share without the margins. Percentage min/max-height from the containing block's height (finding 4).

## U6 percent-and-block-cells bc8f35e9f
`AutoHeightBlock.kt`: height in per cent in an auto-height block is auto. `WordBox.raisesLine` did not read a font-size in per cent: that was the badge too high in sample 108 (2303, now 267). Blockified cells say `display: block` (a float to the right stood beside the one to the left).

## U7 small-capitals d369d7968
`normal` or another size inside a small-caps line: `MemberSmallCaps`/`InlineRunFold` (Android), `DrawnSmallCaps.isMixed` (iPhone). iPhone: text-transform before the cut (`MemberCase.apply(_:after:)`); the default sans-serif face has no small capitals and drew ordinary letters.

## U8 grid-areas 607a77f6d (not on the list, found with own samples)
Shares of a grid item in calc(), and paddings and margins in per cent, counted from the whole grid on both phones; max-width in calc() from the page on Android. `GridCellBlock.kt`, `GridStretchWidth.countsFromArea`/`margins`, `BlockFillMaxWidth`. Only where the columns are px, % or fr.

## U9 lone-cells-and-pins eb739d189
Android drew nothing for `display: table` around one `table-cell` of text (dev too, px too): `AnonymousTableFixup.isTextCell`.

## Proof
- Seen to fail: with the fixes of U3 to U7 undone together, 22 Kotlin tests fail and tests in 6 Swift classes (InheritedSizes, TablePartLimits, BoxSizeMath, TableFittedColumns, PageFonts, PageLineMembers); with U1 and U2 undone, see there. NOT seen to fail: the tests of U8 and U9 (written with the change; the fault was seen in the drawings), and `BlockFillMaxWidth` with calc() has a drawing only.
- 160-sample gallery at the head: every number equal to ph4.json.
- First blind set, un1 to now: 075 iPhone 7918 to 0; 108 Android 2303 to 267; 118 6400 to 0 / 0 / 37; 056, 081, 083, 106, 111, 116 smaller on Android. Larger: 088 (2389 to 2759) and 090 (1656 to 2265) on Android: `ch` in an expression is unreadable here, so the initial value, as on the iPhone. The eight box samples with ch, ex, lh written as px are right on both phones, so they need the font units of lane units and nothing here.
- Scored documents. Web: 2 change in the output, both 0 pixels from wave 60 and from the reference. Android: all 1435 drawn at U7, 0 changed; the 71 that U8 and U9 can reach drawn again, 0 changed. iPhone: all 1435 at U7, 2 changed (first-letter-003, block-ellipsis-015.tentative), the two the unchanged base draws differently as well; the 71 again, 0 changed.
- Suites at the head: converter 706, conformance valid, web 1619, web harness 380, Compose and app pass, Swift 3613, 0 failures. Tooling: 32 fail; 31 fail on dev as well (gate runs that are not in these trees). The 32nd is the check of spec citations: 6 left, all in files of lane units (4 fixed by 36917e00c, 2 in tests follow there).

## Pins changed because they held the fault
`TableFittedColumnsTest` (a height in px goes on the tracks, as on the iPhone), `InlineRunFoldTest` (member of another size in a small-caps line), `PageLineMembersTests.testSmallCapsNameStaysInItsSentence` (ordinary letters; drawn and compared with Chrome first), `TableGuardsTest`/`TableGuardsTests` (an absolute row has `display: block`).

## Risks
- `MathFunctionTypeTest` and the converter now refuse more: a function that is no length drops the declaration, as in Chrome.
- Merge order: `da5600915` and later of lane units are not in here; after the merge draw 081, 084, 085, 088, 090, 105, 111, 116 again.

## Stays wrong
- Both phones, px too: `position: sticky; top` does nothing at rest; a background list `url(), gradient with calc()` draws nothing (reader of the other lane; web is right).
- Grid items in `auto` columns: a share counts from the whole grid still; iPhone does not stretch such an item (47 wide, Chrome 76).
- iPhone: one cell in a `display: table` with min-width or height does not fill it (samples css-table-minw, cell-pad).
- Android: rows beside a cell with a height share the table's height equally, Chrome gives it to the auto rows.

# Second round (CHECK2, from 825cbcfe6 to 92aa2bc83)

## U10 number-math 6a0f6deac (F4, F10, the type errors under EARLIER)
Wrong: calc() where a number, an angle or a time stands was dropped or left unread; shorthands were cut at the spaces inside parentheses; font-size: calc(2) and gap: calc(2) counted as lengths.
Changed: converter expanders of animation, transition, flex, columns; `MathFunctionType.isTime/isNumber`; the list parsers of the animation and transition longhands; `GridLineParsing.integer`. Phones: one place, `ComputedNumbers` (.kt, .swift), on the composed tree, with the typed `CalcEvaluator`. Web hands the text on (`RawMath.mathExpression`). No new wire key; section "Numbers, angles and times" in 02-values.md.
Transforms: rotate, scale and skew arguments are folded in `LengthText.plain` with the names of `LengthScan.name`; the reader of translate() is not touched.
Proof: `ShorthandMathTest` (6), `ComputedNumbersTest(s)`, `MathNumbers.test.ts`; each seen to fail undone. 28 pairs of samples, px and math: equal numbers on all three but for skew and an angle of a gradient on Android (4 and 1 pixels) and calc() inside rgb(), which stays wrong.

## U11 span-spaces 9b6a9074b (F2, iPhone)
Wrong: a space at the edge of a 24px member was counted as wide as one of the 16px text around it; the line came out 158.17 for 160.10, SwiftUI broke it once more, and the lines lay on each other. Changed: `FaceMarks`, `DrawnSmallCaps.sheetSized`. Proof: `SpanSpacesTests`, seen to fail; sample 1712 to 1226, others 2069 to 694, clean lines.

## U12 table-share 7edd38cb4 (F5, iPhone)
`TableSpanGrid.shareText`, `TableColumnPlan`, `TableBorderBox.holdsEdges`, `TableCellExtents`. Six samples equal their px twin (were 2700 to 4500 off). Test in `TableFittedColumnsTests`, seen to fail.

## U13 weighted-minmax d7d7af53a (F8, iPhone)
`GridTrack.Kind.floored`, `GridTrackMath.shared`. `minmax(40px,1fr) minmax(40px,2fr)` in 150 is 50 and 100. `PageGridTests.testAFlexibleTrackWithALeastSizeHasItsWeight`, seen to fail (75, 75).

## U14 height-of-the-area 2282060a7 (F6 1 to 4, iPhone)
`GridRowAreas` (rows known before the layout), `LineShare` (rows and lines as high as their content), `CSSGridLayout`. `ShareOfHeightTests`, seen to fail.

## U15 areas-android 97caf504e (F3, and F6 2, 3, 5 on Android)
`GridCellBlock.rows/blocks`, `LineShare.kt`, `GridAreaMaxHeight.kt` (max-height of a stretched item was ignored in px, too), `BoxSizeMath.atomHeight` (inline block).
F3: `GridAreaSizesTest` goes from the declarations of a grid to pixels: 46 for calc(100% - 14px) of 60, 6 for padding 10%, 85 for max-width calc(50% + 5px) of 160, the last measured through the modifier. This suite cannot compose (no Robolectric), so what hands the blocks to the items is pinned in the source; seen to fail with the wiring undone.

## U16 edges-of-items b1f8ecc2d
Found with own samples. Padding and margins of a share (both phones). iPhone, px too and on dev: a stretched item stops at its max-height; `width: 60px; padding: 5px` in a row where nothing grows was 60 wide, now 70.

## F1, the heading of restaurant-menu on Android: nothing to repair, left
- Factor: Chrome cuts to 0.7. Drawn at 32px, HHHHHH small and full: Chrome 108/156, iPhone 110/157, Android 105/153 (0.692, 0.701, 0.686: one pixel of rounding). Height of the ink of "The Cop": 23 on all three.
- Advance: "The Cop" 110, 110, 106 px; "THE COP" in full letters 137, 137, 134; with letter-spacing 2px 81, 81, 79 and 98, 98, 95. The small and the full letters are narrower by the same part.
- So it is the face: Georgia sets the bold heading 299 px wide in a box of 286 and breaks; the serif face Android paints is about 278 wide and does not (Times in Chrome: 281, no break either). One line less moves the page: 64954 unlike pixels, 43937 on dev, where the heading had ordinary letters. The page is 48 px shorter than Chrome's.

## F9: not reproduced
The table with max-width 70px has its frame around all lines on Android, here and on dev, in two forms of the sample (540 and 520 unlike pixels, letters only).

## Proof at the end
- 160-sample gallery: every number equal to ph4.json on web, iPhone, Android.
- 124 own samples (numbers, heights, tables, tracks, small capitals, content boxes) against Chrome, here and on dev: 75 better on a phone, none worse. Web: equal to Chrome in all but one (86 pixels, the frame of a missing picture, as on dev).
- Scored documents. Converter: 10948 components, 0 changed since 825cbcfe6. Web: no scored document holds math in a property that changed. iPhone, all 1435 drawn: 2 differ from the base, first-letter-003 and block-ellipsis-015.tentative, the two of the first round. Android, all 1435 drawn: 3 differ, discard-multicol-001, -002, -004: the third column stands a pixel nearer to the reference; the run of lane units before this round lists them too.
- Suites at 92aa2bc83: converter 712, conformance valid, web 1630 and types, web harness 380, Compose 5223 (33 skipped), Android app 55, Swift 3658 (4 skipped), 0 failures. Tooling: 31 fail, the same 31 as on dev (gate runs that are not in these trees).

## Stays wrong
- calc() inside rgb(): the phones do not read it (3973, 3994). Web is right.
- Android: several boxes with a share of a height one under the other in an item count from what is left (sample gtwo: 23 high, Chrome 35).
- iPhone, px too, as on dev: a column flex box does not grow or shrink an item with a height of its own.
- Android `FaceMarks`: spaces inside a member are measured in the size of the paragraph; harmless while Compose breaks the lines itself.
- A grid row `fr` counts as known without looking at a content that is higher than its share (both phones).

## For the next wave: F7, the height of html and body (not touched)
The page root carries no height. Six repros, 390x600:
1. `body{display:flex;flex-direction:column;min-height:100vh}` with `main{flex:1}`: the footer stands at the top on all three (27000 pixels).
2. `html,body{height:100%}`, `.wrap{height:100%;display:flex;align-items:center}`: iPhone fills, web and Android do not.
3. `main{min-height:100vh;display:grid;place-items:center}`: right on all, keep it so.
4. `html,body,main{height:100%}` with two halves of 50%: none fills (196000).
5. An absolute side bar with height:100% under `body{min-height:100%}`: right on all, keep it so.
6. App shell with height:100% and flex: iPhone fills, web and Android do not.
Needs: height and min-height of html and body in the root of the document, or the root as the viewport where they are declared.

STATUS: COMPLETE
