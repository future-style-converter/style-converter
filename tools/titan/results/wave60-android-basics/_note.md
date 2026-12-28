TREE: <scratch>/trees/android

# Wave 60, lane android: basic layout of ordinary pages on Android

Paths are below `runtimes/compose/src/main/java/com/styleconverter/runtime/`. "iPhone U<k>" is the unit of the iPhone
lane's note with the same rule. Everything new acts on a composed page only (`LocalWptComposedMode`, or the composed tree).
Tests: `runtimes/compose/src/test/java/com/styleconverter/runtime/page/Page*Test.kt`, on excerpts of the real pages.
Tree order: PseudoWithoutBox, PositionedPseudo, ContentsPseudoText, ComputedLengths, StyledControl, ComposedTreeRules ...,
PseudoSpan, AnonymousLine. "Red" = the tests that failed with the change taken out, in a copy of the tree.

## U1-lines (iPhone U1, U2, U5, U10)
- Wrong: phrases, links, badges and lone boxes of one line stood below each other; `* { box-sizing }` refused every fold.
- Changed: `InertInitialValue.isBoxSizing`, `PseudoWithoutBox.applied`, `AnonymousLine`, `AnonymousLineCut`, `MemberCase`,
  `MemberTextStyle`, `MemberSmallCaps`, `WordBox.badge`, `PseudoSpan`, `layout/BoxLine` + `BoxLineLayout`.
- Refused: boxes of vertical lines (`BoxLine.isVertical`), boxes in columns that may be cut (`KnownWidth.InColumns`).
- Red: PageLinesTest sentenceThenBar, whichChildrenShareALine, spansWithoutTextBetweenThemStandOnOneLine,
  pseudoWithoutContentHasNoBox, whatKeepsItsBoxes, badgeBehindATextKeepsItsBox.
- Pins changed (each held the old refusal): PositionedPseudoTest (an `after` without content has no box),
  FirstFragmentFoldTest and InlineRunFoldTest (upper and lower case fold now, `capitalize` is still refused).

## U2-known-width (Android only, CAUSES part B)
- Wrong: a flex row, a column, an item, auto margins and a relative box looked at a declared width only.
- Changed: ONE answer, `layout/KnownWidth.kind`: DECLARED, FILLS, SHRINKS or UNKNOWN; handed down as `KnownWidth.Local`.
  `flexbox/FlexFlowContainer`, `FlexFlowPlan`, `FlexFlowLayout`, `FlexFlowItem`; `BlockFillMaxWidth.modifier(autoSide)`.
  It also holds the flex growth of iPhone U11. `LocalSelfAlignmentHandled` ends at the item.
- UNKNOWN keeps the old path: vertical writing, tables, `aspect-ratio`, columns that may be cut.
- Red: PageKnownWidthTest autoMargins, linesOfAWrappingRow, whoGivesTheWidth.

## U3-grids (iPhone U9, android-grid-auto-width-hugs, android-grid-auto-row-align)
- `grid/GridTrackForms`, `GridTrackSolver`, `GridPageLayout`, `GridPageCells`; `DynamicValueResolver.keepsRepeatedTracks`
  (`repeat(auto-fit, ...)` was read as one length). Rows are stretched to one height, which the iPhone does not do yet.
- Red: PageGridsTest repeatIsNoLength. It also holds three columns of at least 80px in 374px (picture: rows 38 to 40 of `ck-probe`).

## U4-lengths-and-margins (iPhone U3, U6)
- `core/renderer/ComputedLengths` gives em and rem their pixels once, with the sheet's size for h1 to h6 (the iPhone lacks
  that); `spacing/BlockMarginRun.plan` joins margins pair by pair.
- Refused, in the log: `floated child`.
- Red: PageLengthsAndMarginsTest paragraphThenList, pictureSizeInRem, marginsAndPaddingInRem, nestedFirstMarginsJoin,
  emptyBoxBetweenTwoParagraphs, emCountsFromTheOwnFontSize.
- Pins changed (the old plan gave up, or added margins): ClosedEdgesPlanTest, NestedHoistChainTest, UaChildCollapsePlanTest,
  FractionalStackTest (em to vw), RootFloatOverhangTest, EmptyBlockMarginsTest (source pin), TextAmongBlocksTest (2),
  UaBlockEdgeContextTest (2).

## U5-tables (iPhone U7, android-display-table-box-with-blocks)
- `table/TableContentsFixup`, `TableSpanGrid.isPlainTrack`, `TableOwnWidths`, `TableCaptionWrapper`.
- Refused: absolute tables. Red: PageTablesTest boxSizingOnRowsKeepsTheGrid, blocksInATableBoxGetACell.

## U6-pictures (iPhone U8, android-image-least-width, android-percent-width-minus-own-margin)
- `images/ReplacedPageSize`, `ReplacedCorners`, `sizing/ContainerShare`.
- Red: PagePicturesTest percentMaximumOfAPxWidth, ownMarginsDoNotShrinkAPercentage.
- Pin changed: PercentContentBoxBandTest (source pin of `applySizing`).

## U7-generated-and-absolute (iPhone U13, android-hidden-pseudo-painted, -bottom-inset, -absolute-badge-without-circle)
- `content/PseudoBoxStyle`; `position/AbsoluteLayer` lays out the flow alone and puts absolute children on the finished
  padding box; `AbsoluteMount`.
- Refused (old path): auto margins, size keywords, `aspect-ratio`, negative z, controls stretched by insets, an inset in a font
  unit, a child without insets in a flex or grid container, a child placed in a grid area.
- Red: PageAbsoluteTest whatIsNotMounted, numberInACircle, shadowAndShift, roundBadgeIsABox, barInPercent, trackOfASwitch,
  itemsAndAreasStayWithTheirContainer.

## U8-styled-controls (iPhone U14, android-auto-width-button-fills)
- `widgets/StyledControl`. Buttons and drop-downs are border boxes also without a reset on the page (the iPhone is not).
- Red: PageControlsTest stepperBecomesThreeBoxes, placeholder, buttonsAreBorderBoxes.
- Logged as not drawn: `styled-control:select-arrow`.

## U9-whole-boxes-in-columns (iPhone U12)
- `columns/MulticolWholeBoxes`. Red: PageColumnsTest cardsKeepTheirOrder.
- This commit also holds the call sites of `KnownWidth.InColumns` and `BoxLine.isVertical` in ComponentRenderer. No unit test
  goes red without those call sites; the proof is the pictures named below.

## The 1435 documents (rule 20)
- One full drawing: 31 pictures changed, 30 clearly. I looked at 14 of them beside the reference; the others are members of
  the same families (alignment in grids, gradient labels, available-size). All looked at were worse, or equal in one case.
- The gates were narrowed after that. All 31 were drawn again with the final code: 29 are equal to before.
- The two left: `css-writing-modes__direction-upright-001` (one right-aligned Hebrew line moves about 1px, 12447 to 12477 pixels
  unlike the reference: a hair worse, `right` is now the right side in right-to-left text) and
  `css-text-decor__text-decoration-inset-025` (1 pixel, not clearly).
- The FULL set was not drawn again with the final code. What was drawn after the changes: 379 documents that the
  changes could touch (an intermediate state), then with the final code 50 and another 150 (columns, vertical lines,
  absolute boxes with font units): of the 150 none differs from before.
- No corpus picture got better, so `carriers.json` is empty.

## The 30 pages (percent of clearly different pixels, 390px wide)
| page | Chrome height | before | after | height before | height after |
|---|---|---|---|---|---|
| admin-dashboard | 835 | 6.4 | 5.3 | 837 | 833 |
| api-reference | 1198 | 9.5 | 9.8 | 1270 | 1178 |
| blog-pull-quote-drop-cap | 1309 | 13.9 | 14.0 | 1309 | 1309 |
| club-homepage-2008 | 1172 | 12.0 | 15.8 | 1174 | 1129 |
| comment-thread | 1150 | 12.7 | 12.0 | 1364 | 1253 |
| contact-corporate | 1150 | 21.1 | 8.1 | 1100 | 1151 |
| curriculum-vitae | 795 | 15.4 | 13.5 | 634 | 805 |
| docs-getting-started | 1369 | 34.6 | 16.0 | 1911 | 1348 |
| encyclopedia-entry-infobox | 1054 | 19.3 | 12.9 | 2022 | 1263 |
| event-schedule-speakers | 1409 | 13.0 | 15.7 | 1417 | 1369 |
| faq-membership | 1173 | 13.4 | 9.2 | 1262 | 1180 |
| greenfold-landing | 1296 | 26.6 | 8.2 | 1216 | 1296 |
| interview-bold-questions | 1215 | 12.3 | 13.6 | 1470 | 1291 |
| library-hebrew | 1439 | 15.1 | 11.3 | 2869 | 1478 |
| magazine-feature | 1633 | 12.1 | 12.1 | 1633 | 1633 |
| news-article-floated-photo | 1236 | 17.9 | 15.0 | 1414 | 1351 |
| newsletter-email | 1195 | 44.8 | 5.3 | 1264 | 1195 |
| order-confirmation-email | 1062 | 9.2 | 5.3 | 1847 | 1061 |
| portfolio-masonry | 1319 | 40.0 | 4.0 | 1370 | 1329 |
| press-release-floated-logo | 950 | 14.1 | 12.5 | 977 | 953 |
| pricing-plans | 1418 | 11.6 | 6.3 | 1469 | 1423 |
| product-grid | 1222 | 38.8 | 8.3 | 1265 | 1225 |
| product-page | 1295 | 19.5 | 7.0 | 1807 | 1282 |
| property-listings | 1383 | 45.3 | 4.9 | 1460 | 1384 |
| recipe-floated-photo | 1029 | 11.8 | 13.3 | 1205 | 1114 |
| restaurant-menu | 1101 | 13.5 | 9.7 | 1221 | 1120 |
| settings-screen | 850 | 4.6 | 3.7 | 853 | 853 |
| shopping-cart | 1029 | 16.3 | 14.0 | 1438 | 1376 |
| signup-form | 1058 | 12.1 | 9.4 | 1238 | 1046 |
| weather-forecast | 1022 | 6.7 | 3.5 | 1135 | 1023 |

Sum before 543.6, after 299.7. Android uses other fonts than Chrome, so about 3 to 6 per page stay even when the layout is right.
Higher number than before: api-reference, blog-pull-quote-drop-cap, club-homepage-2008, event-schedule-speakers, interview-bold-questions, recipe-floated-photo. The structure is right on club, event and interview, and lines break elsewhere because
the font is narrower; recipe has text that should flow around a picture; blog and api-reference moved by 0.1 and 0.3.

## What is left
- Floats (float lane): blog, magazine, news, recipe, encyclopedia, comment-thread, shopping, club, press-release.
- signup: 6px too much below a row, select arrow, fieldset gap at the legend, `rows` of a textarea (not on the wire), checkbox.
- curriculum: contact list 1px too high per row. library: bold labels lost on the second and third line of the contact box.
- The page background is painted to the edge of the canvas on several pages (page-view lane).
- `CHECK-OF-THE-IPHONE-TWIN.md` came during the work. I drew its probe page (83 rows, `ck-probe`) with the final code and
  looked at every row beside Chrome. Nothing of this was repaired; the next lane should start here:
  - SAME fault, text and a box on one line: rows 29 to 37. Text and a picture, checkbox, button or inline-block stand below
    each other. The line must be built from the runs.
  - SAME fault, one refused member breaks the whole sentence: rows 8, 10, 14, 16, 19, 20, 23, 25, 27, 28 (small picture, badge of two words,
    abbr, q, opacity, capitalize, vertical-align middle, relative, label, larger line-height). Bold inside a link is lost (21).
  - SAME fault, `::before`: bold (63), padding (67), ground (68, 69), width (70) and an empty box with a size (71, 72) are lost, a block
    `::before` stands after the text (73). The text itself stays, which it does not on the iPhone.
  - SAME fault: a column of fixed height with a `flex: 1` child is as narrow as its text and does not grow (59);
    negative side margins (50, 51, 52); cell alignment top and bottom (80); boxes in columns without `break-inside` go across (79);
    plain text is not cut into two columns (78).
  - One line more than Chrome in the text item beside a 60px box (55, 57); not traced.
  - RIGHT here: auto-fit with three columns (38 to 40), a grid without a template (41, 42), heading margins in em (45), joined margins
    (46 to 49, within 1px), shrinking items (53, 54), picture beside wrapping text (56), auto margin in a header (58), columns of whole cards
    (75, 76), full-width buttons (81, 82).
  - Its other nine pages (`ck-lines` to `ck-controls`) were drawn too but not looked at, so `max-width: 100%` of a large picture,
    margins of blockquote, figure and dl, and `text-indent` are not examined.
- The fixture app was not drawn. Fixtures do not set the page mode; the unit tests of the app are green.
- Unit tests: runtime 4837, harness app 51, no failure.

STATUS: PARTIAL — floats, select arrow and fieldset gap; the faults of the iPhone check that Android shares are listed, not repaired
