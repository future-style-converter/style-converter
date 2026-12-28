TREE: <scratch>/trees/android

# Wave 60, lane android, round 3: the faults Android shared with the checked iPhone code

Paths are below `runtimes/compose/src/main/java/com/styleconverter/runtime/`; tests below `.../src/test/.../runtime/`,
new ones in `page/`, on rows of the checker's pages (`page/CheckerRows.kt`, verbatim documents). Everything new acts on a
composed page only. "Red" = the test that failed with the rule taken out (28 rules, one at a time).
Tree order now: TextStyledRuns, PseudoWithoutBox, PositionedPseudo, ContentsPseudoText, PseudoSpan (moved up),
SheetSideMargins, ComputedLengths, PageTableSizes, PagePictures, StyledControl, ComposedTreeRules ..., AnonymousLine.

## U1-pseudo
- Wrong: one declaration that was not understood lost the whole box, or its text; empty boxes with a size, shorthands,
  pictures and line feeds in `content` were not drawn; block ones stood in the line.
- Changed: `content/PseudoDeclarations` (one reader; what it does not know is lost alone, log key
  `PseudoDeclaration::<name>`), `content/PseudoBackground` (one gradient or url), `PseudoSpan`, `PseudoGeneratedBox`.
- Red: PagePseudoRoundTest oneUnknownDeclarationIsLostAlone, boldTextBefore, emptyBoxWithASize, pictureAsContent,
  twoLinesOfContent, ruleUnderAHeading, gradientGround.
- Pins changed: PositionedPseudoTest (two: a declaration not read is lost alone; an empty box in the flow is a child),
  PseudoGeneratedBoxTest (anchor-fieldset-001 keeps its box), PseudoInlineBoxTest (the box is a member of the line),
  PseudoPercentagesTest (the percentage goes to the layout).

## U2-sizes
- Wrong: negative side margins only moved a box; heights of rows and tables and the widths of `<col>` were lost with the
  vertical alignment; `flex: 1` in a column of a height in px; `calc(50% - 6px)` as a flex width.
- Changed: `spacing/NegativeSideMargin`, `table/PageTableSizes`, `TableSpanGrid.leastHeight`, `FlexFlowContainer/Item/Layout`.
- Red: PageRowsAndColumnsTest rowHeightsReachTheCells, aTableOnItsSideKeepsItsHeight, colWidthsReachTheCells,
  columnWithAHeightIsSolved, shareLessAFewPixels, theContentOfATurnedCellKeepsItsHeight. No unit test: NegativeSideMargin (a layout step; seen in pictures only).
- Pin changed: TableFittedColumnsTest (a cell's height is a least height of its row).
- Rows 55 and 57 (one line too many): the structure is right; Roboto is wider than Arial and the text needs the line.
- Limit: the height of a table is shared by its rows in equal parts.

## U3-lines (the shared rule, plan/design/LINES.md; section "Android differs" added there)
- Wrong: where the paragraph refused a line, its texts and boxes stood below each other.
- Changed: `typography/inline/LinePieces` (runs to words and boxes), `LinePieceBox` (the member's style around one word),
  `PieceLines` (the layout), `TextStyledRuns`, `SpanFills.lastPixel` (no seam between two words of one ground),
  `BoxLine` (raise, both directions, justify, `guessedBaseline`), `AnonymousLine.lines`.
- A text parted by `<br>` alone and a phrase alone in its line keep the paragraph.
- Log key: `inline-member:dropped:<type>`.
- Red: PageSentencesTest theSentenceStaysWhole, aRaisedWordLeavesItsLineAlone, wordsHaveTheirOwnDirection,
  aTextWithLineBreaksIsNotCut, aFieldIsAsHighAsItsLine.
- The 6px below a signup row were here: a parent that asks for a height got no baseline (`guessedBaseline`).

## U4-edges
- Changed: `spacing/SheetSideMargins` (blockquote, figure, dd, dl), `layout/LineWidth` (percent margins and `width: 50%`
  beside margins), `table/CaptionWidth`, `images/ObjectOffset` (object-position in px), `images/PagePictures` (height in
  percent, stretched in a flex row, max-width in percent), `grid/GridTrackForms.repeated`, `GridPageCells` (auto margins),
  `list-style: none` items collapse their margins like blocks.
- Red: PageEdgesTest sideMarginsOfTheSheet, aShareIsOneOfTheContainer, aPicturePlacedInPixels, heightsOfPictures, tracksThatFill.
- Pins changed: ImagesFidelityWave3Test (object-position in percent is 25/75, not the nearest corner),
  TableCaptionWrapperTest (two: the wrapper is `max-content`, the caption breaks inside).

## U5-columns
- Changed: `columns/MulticolLinesDown` (where to cut) and `MulticolLinesDownPlacement`. A text is cut between its lines,
  two at least on each side; boxes fill the first column first. Columns with a height keep the old path.
- Red: PageColumnsDownTest threeLinesStayTogether, boxesGoDown.

## U6-controls
- Changed: `widgets/NativeFrame` (a native control with a padding, a width, rows or `disabled` is a box in the browser's
  own frame), `SelectArrow`, `ControlOwnWidth` (`width: 100%` in a cell asks for 153px), `StyledControl` (rows, cols,
  placeholder colour, `background: none`), `borders/FieldsetRound` (gap at the legend with round corners).
- Red: PageControlBoxesTest, all nine rules.
- Pins changed: FieldsetBoxTest (a positioned ::before is a child), TableGuardsTest (an input with a width is a box).

## Proof
- Checker's pages, 532 rows on 10 pages (both sides drawn on the same emulator, base = the joined code, with the page's
  pictures present for both). Measure: both pictures blurred by 3px, best of a shift of 1 or 2px, at most 60 pixels unlike.
  337 rows before, 470 after, no row worse. By page: controls 40 to 48 of 52, flex 46 to 51 of 52, fonts-em 14 to 30 of 53,
  grids 46 to 49 of 52, lines 17 to 33 of 50, margins 40 to 50 of 52, pictures 37 to 48 of 48, probe 43 to 76 of 83,
  pseudo 17 to 44 of 46, tables 37 to 41 of 44. Of the 62 others most have only other letter shapes or line ends (fonts-em, lines).
- 30 pages, unlike pixels: curriculum-vitae 13.5 to 12.0, library-hebrew 11.3 to 9.7, portfolio 4.0 to 3.1, signup-form
  9.4 to 6.7 (height 1058 = Chrome's), comment-thread 12.0 to 11.8 (its text area has its rows); the other 25 the same; no page worse against the joined code. The heights that are still far off (magazine 1861 for 1633,
  shopping-cart 1376 for 1029, encyclopedia, news, comment-thread) come from floats, the float lane's work.
- All 1435 scored documents, twice. The first drawing found six kinds of difference (tables whose lines run down, soft
  hyphens, a flex row with a negative margin, a phrase alone in its line, texts parted by `<br>`, seams); all repaired.
  The second drew the final code but for the exact place of a word in its line (PieceLines), which came after it; for that the
  94 documents that can have such lines (carriers.json, U3), and the 26 that had differed, were drawn again.
  Result: 8 of 1435 pictures differ from the old base.
  - From this lane, 4: block-ellipsis-004, -005, -006 (no pixel clearly different, as near to the reference as before) and
    first-line-inherited-with-transition (20 pixels clearly; 11 to 31 pixels unlike the reference: edges of a ground).
  - Already in the joined code, 4: first-letter-capitalize-supplementary-char (better: 2006 to 1742 unlike),
    text-decoration-inset-025 (1 pixel), direction-upright-001 (13485 to 13513 unlike of the same picture: letters of one
    row up to 2px beside; not repaired), first-letter-003 (a floated letter is 29px wide for 28; NOT repaired, cause not found).
- Tests: runtime 4874 run, 0 failed, 32 skipped (4837 before); app 51, 0 failed; spec citations 15 of 15. Each of the six commits compiles.

## Not done, and why
- Bold ranges beside `meta.runs` are not on the wire (`textStyles` is absent when a text has runs): "admin rights" in ck-lines
  0 to 4, the second and third label of library-hebrew's contact box. Reader or converter work; the runtime draws them when they come.
- Also not on the wire: `:disabled { opacity }` (controls 3), the tag of `<tfoot>` (tables 7), the title mark of `<abbr>`.
- `1fr` has no automatic minimum (grids 36; the reason is in GridTrackSolver); `inline-grid` with two columns (grids 50);
  a border around a member that wraps misses its top and bottom on the middle words (lines 10); margin of a last child under a small
  `min-height` (margins 19); the ground of a nested larger member is as high as the paragraph's letters (margins 51);
  half pixels of block positions (probe 46, 47); colour of `::marker` (pseudo 30); a negative right margin on generated content (pseudo 25);
  native `progress` is too wide (controls 51); soft hyphens in a line with boxes in it.

## Risks
- Every word of such a line is a node of its own: a long page with boxes in its text has more nodes.
- Words stand between two pixels as in a paragraph, each in a layer of its own when it does (PieceLines); boxes stand on whole ones.
- No unit test sees that place, `SpanFills.lastPixel`, `CaptionWidth` or `ReplacedPageHeight`: pictures only.
- Pages are drawn from the tree after `StyledControl`: a native control with a size is a `div` there.

## For the next wave
- Converter: `textStyles` beside `meta.runs`; `:disabled`, `<tfoot>` on the wire.
- first-letter-003: one pixel, from the round before this one.
- Floats decide the pages that are still far off.

STATUS: PARTIAL — first-letter-003 is one pixel wider than in the old base; the points under "Not done"
