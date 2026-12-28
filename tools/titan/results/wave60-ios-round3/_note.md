TREE: <scratch>/trees/ios
# Lane ios, round 3: sentences with boxes, generated boxes, pictures, rows, grids, margins, tables

Nine commits on wave60/ios, one per unit of the brief. Paths are below `runtimes/swiftui/Sources/StyleConverterRuntime/`.

## Proof in numbers
- Swift tests: 3318 run, 3 skipped, 0 failures. `spec-cite-validate`: 15 of 15.
- 1435 scored documents against the unchanged code: 6 pictures changed, each looked at.
  | document | unlike pixels before -> after | seen |
  |---|---|---|
  | css-text/bidi/empty-span-001 | 3022 -> 2274 | better (unit 8) |
  | selectors/dir-selector-change-004 | 551 -> 195 | better (unit 8) |
  | css-counter-styles/counter-suffix | 870 -> 831 | better |
  | css-text/hyphens/hyphenate-character-005 | 3359 -> 3364 | the same to the eye, a shift below one pixel |
  | css-pseudo/first-line-inherited-with-transition | 281 -> 281 | the same |
  | css-text-decor/text-decoration-inset-025 | 69829 -> 72410 | the NUMBER is worse; the boxes now wrap in two columns like the reference instead of lying over each other. It fails before and after. |
- Checker pages, rows that equal Chrome (at most 12 unlike pixels, one pixel of tolerance; text rows right to the eye often count as unlike,
  because the letters are drawn thinner):
  | page | rows | before | after |
  |---|---|---|---|
  | ck-controls | 52 | 22 | 24 |
  | ck-flex | 52 | 19 | 31 |
  | ck-fonts-em | 53 | 13 | 28 |
  | ck-grids | 52 | 31 | 43 |
  | ck-lines | 50 | 8 | 13 |
  | ck-margins | 52 | 41 | 48 |
  | ck-pictures | 48 | 39 | 47 |
  | ck-probe | 83 | 9 | 35 |
  | ck-pseudo | 46 | 13 | 33 |
  | ck-tables | 44 | 14 | 17 |
  | sum | 532 | 209 | 319 |
  One row is worse in the number: ck-probe 57 (625 -> 906): the text wraps now, but into three lines instead of two (it fits to the pixel).
- The 30 pages, pixels clearly unlike Chrome: 912500 -> 904129. 24 pages have the same number; the others (all looked at but newsletter-email):
  | page | before | after | |
  |---|---|---|---|
  | product-grid | 34241 | 28070 | cards of a row have one height |
  | api-reference | 28460 | 27102 | last status row has its height, page 1199 high (Chrome 1198, before 1178) |
  | greenfold-landing | 15128 | 14455 | icons keep their width, texts no longer cut at the edge |
  | encyclopedia-entry-infobox | 96084 | 95732 | |
  | newsletter-email | 4733 | 4721 | |
  | settings-screen | 4785 | 4980 | the title stands 1px further left; the same to the eye |
  What is still far away needs floats: encyclopedia, magazine, shopping-cart, news, recipe, blog, comment-thread, club.
- Speed: the resolver ran 4300 times for product-grid, now 750 (counter built in for the measurement, removed again). No picture changed (1435 + 40).
- Tests seen to fail with the unit switched off, all in one run: PageLineAtoms (2), PagePseudoChild (3), PageImages (1), PageFlexRow (2),
  PageGridColumns (auto-fit), PageSheet (side margins), PageTableTracks (footer), PageBidiLeaf, PageResolvedOnce. The column widths test was seen failing before its fix.

## The units
- **U1 a sentence with boxes** `typography/inline/LineFold, LineAtom, LineAtomLayer, LineRows, LenientMember`. Rules and residues: LINES.md.
- **U2 ::before / ::after** `content/PseudoChild, PseudoDeclarations, PseudoValues`: generated boxes become children with every declaration. A host or child
  with `display: contents` keeps the old reader.
- **U3 pictures** `images/ReplacedUsedSize` (min/max, percent of the containing block, ratio), `images/ObjectOffset` (px positions). An absolute picture keeps its path.
- **U4 rows** `layout/flexbox/FlexRowSolver` (the algorithm), `FlexItemExtent` (measures), `FlexRowContent`, `layout/FillsLine` (heights the layout proposes).
- **U5 grids** `layout/grid/GridImplicitColumns`, `GridExtractor` (repeat(auto-fill, 90px)), `DynamicValueResolver.trackLists`, `CSSGridLayout.alignContent`.
- **U6 sheet and margins** `spacing/UASideMargins`, `Renderer/ComputedLengths.sheetShare`, `MarginApplier` (negative right side), `StyledControl` (buttons are border boxes),
  `typography/spacing/FirstLineIndent`.
- **U7 tables, columns** `table/TableTrackSizes`, `table/TableSectionOrder`, `TableCaptionWrapper`, `columns/MulticolWholeBoxes.areTexts`.
- **U8** `typography/wrapping/TextAlignExtractor.isItsText`.
- **U9** `Renderer/ResolvedOnce`.

## Pins changed (each held the old refusal)
PageRowsTests (a full row was left alone), PageLineMembersTests (a tall member), TableFittedColumnsTests (one of fixed layout and height alone),
UAHeadingFoldGateTests (a member with word-spacing), InlineNotTransformableTests (where the span stands), FieldsetBoxTests (the absolute ::before is a child),
TextAmongBlocksTests (the item's number is a line above the inner list).

## Risks
- Only the end of the branch was compiled and tested; the commits in between were not built one by one.
- Widths of flex items and cells are worked out from the document before layout. A box that cannot be measured falls back to the old path.
- `ResolvedOnce` holds only for captures and boxes without states or media rules; a new input of the resolver must go into its key.

## Names for the Android twin
UASideMargins, TableSectionOrder, TableTrackSizes, ObjectOffset, GridImplicitColumns, FlexRowSolver, PseudoChild, FirstLineIndent (Compose has its own first-line indent).

## Left
- Lines: right to left with a box; bold words missing where the document has no `textStyles` beside `runs` (ck-lines 0 to 4, converter).
- Pseudo: ck-pseudo 17, 21, 25, 30 (::marker colour), 37 (::first-letter height).
- Flex: text-overflow ellipsis with min-width 0 (8); a text that fits its item to the pixel wraps (ck-probe 55, 57).
- Grid: auto margins of an item (25), min-content track (33), inline-grid (50).
- Margins: last child under a parent with min-height (19). A negative text-indent still moves every line (logged).
- Tables: an input of 100% width in a cell (42). Columns: a card's margin stays at the top of the next column, 4px (ck-probe 79).
- Fonts: small-caps on a block (ck-fonts-em 20, 21), `serif` and `sans-serif` alone (10, 11), Helvetica's normal line height (27).
- Floats: not in this round.

STATUS: PARTIAL — the rows under "Left"; floats
