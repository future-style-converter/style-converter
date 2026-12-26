TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w59/trees/L2-columns-break

# Lane L2 — boxes that break over columns (items 59.24 css-break pages, 59.11)

Branch `wave59/L2-columns-break`, two commits and three repairs after the check. Both units act in WPT capture only
(both runtimes gate the column planner on it), so no fixture picture under
`tools/visual/baseline` can move. No wire change, no web change.

## U1-boxes-out-of-flow-in-columns (35b5bd061)

**What was wrong.** The column planner of wave 58 (MulticolBoxFlow and its files) refused
every page with a positioned box, a float, opacity, a `<br>` between boxes, a picture,
`column-width`, or an uncuttable box taller than its column. The old path then drew
such boxes whole in one column (iOS) or not at all (Android).

**What changed** (Swift and Kotlin twins, same names):
- `MulticolBoxFrame` (new): a containing block that stands in the columns, and the
  absolute boxes that wait for its end. Insets count along one strip of all columns
  (css-break-3 section 2); a negative `top` goes back over the columns.
- `MulticolBoxPass`: `Hold` (free, cut, stay) says what a box may do when its start
  does not fit; `stretched` keeps the bottom of an uncuttable box taller than its column,
  so that the boxes around it are not cut above it.
- `MulticolBoxLayers` (new) and `MulticolBoxPieces`: paint order (floats above blocks,
  positioned and faded boxes above both, in tree order), opacity over one painted box.
- `MulticolBoxTree`: reads `position: relative`, absolute boxes with px insets, one left
  float as wide as its column, `opacity`, `column-width`, percent heights, `br`, `img`,
  an inline box around blocks only, `transparent` backgrounds as no paint.
- `MulticolBoxGate`: refuses the shapes that were not proven (see Risks).
- `MulticolBoxValues` (new file, moved out of MulticolBoxTree, no change but `isColored`).

**Proof.**
- Chrome itself: about 44,000 random pages (absolute boxes, floats, tall uncuttable boxes,
  overflow; seeds of their own) laid out by hidden Chrome and by the Swift planner.
  Of the pages it accepts: absolute 4722 alike, 0 different; floats 9568 / 0; tall 10362 / 0;
  overflow 7393 / 3. The 3: two were wrong before this lane too; one is new (a box whose
  only part before the column edge is its top border).
- Old against new planner on 8000 pages of the old shapes: 509 pages newly right (4 of them
  wrong before), 9 right ones now refused, 1 refused one now wrong (a forced break after
  an uncuttable box taller than its column), 35 wrong in both.
- The Kotlin planner compiled alone gave the same answer as the Swift one on every row.
- Tests: `MulticolBoxFrameTest(s)` U1-U8 read seven corpus documents, expected places taken
  from Chrome's own rects; `MulticolBoxFlowTest(s)` B1 has 29 more Chrome rows (now 68).
  Seen to fail without the fix: U1-U8 on both platforms; B1 on Swift (8 assertions).
  In Kotlin B1 was not seen red with these last rows; the rows are the same.
- Pins changed, because they held the defect: B3 "whole box taller than a column is refused"
  (now laid out as Chrome does; the row now holds a box with `break-inside: avoid` and a
  choice of breaks); T7 "a relative child is refused" (now `sticky`).

**Cells that should pass now** (score of the campaign's own function, lab pictures):
- `css-break/block-in-inline-011.html` ios .9355 -> .999 (13004 -> 504 px)
- `css-break/block-max-height-004.html` android .9655 -> .9992 (3639 -> 332 px)
- `css-break/block-end-aligned-abspos-with-overflow.html` android .9761 -> .9977
  (3775 -> 875 px; the boxes were not drawn at all)

**Passing cells whose wrong picture is right now** (each one opened):
- ios: abspos-in-opacity-001, -002, -003, block-in-inline-000, block-max-height-004,
  block-end-aligned-abspos-with-overflow
- android: abspos-in-opacity-002, -003 (the red veil was missing), block-in-inline-000, -011

What still differs on these pages is the text and, on block-max-height-004, Chrome's
broken-image icon (lane L6). No red pixel is left on any of the eight.

## U2-grid-rows-in-columns (6083b4434)

**What was wrong.** A grid in balanced columns stood whole in the first column.

**What changed.** The patch of wave 58 (`MulticolGridRows`: one grid per row, rows balanced
as whole boxes) with two repairs. Its `minWidth` repair for Android did NOT work: the
picture had shrunken tracks. Now every row grid says `width: 100%`, because a grid without a
declared width hugs its tracks (`GridRenderer.definiteWidth`). On iOS the text of a cell was
broken at the width of the whole grid; `GridCellBasis` (new, `layout/grid`) gives a cell of
equal `fr` tracks its own width.

**Proof.** `css-multicol/balance-grid-container.html`, opened on both: rows, tracks and the line
break in "Relevant / Countries" stand where Chrome has them.
- android 7260 -> 5495 px, .8854 -> .9418
- ios 7560 -> 6050 px, .8845 -> .9347 (without the cell width 5956 px and .9307: the word that now stands
  on the second line adds ink in another font, the place is right)
The cells still FAIL. What is left is the font: the page asks for `sans-serif`, Chrome draws
Helvetica, the natives draw their own. Kept as the lane's order says: nearer on both.
Tests: `MulticolGridRowsTest(s)` G1-G4; G1 (width of the rows) seen to fail on both without
the repair, G4 (cell width, iOS only) on Swift.

## Carriers

`carriers.json`. For U1 both readers' Kotlin twins (before and after) ran over all documents of
wave58-final that hold column values (182 containers): 8 newly planned, 42 planned the same,
132 refused as before. abspos-in-opacity-000 takes the new path with the same picture.
For U2 a script looked for the shape in all sections: one page.
`mac.sh ALL` (1435 pages): 6 pictures changed clearly, all on this list, plus -002 and -003 of
abspos-in-opacity (a faint veil, so not "clearly"). The other changed pictures (gradients, buttons,
an nth-child page) differ by a few pixels or by unseen amounts, hold no columns and no grid, and score the same
to 0.0001: run noise.

## Risks

- A plan can still differ from Chrome on shapes that the corpus does not hold: see "After the check".
- Refused on purpose, old path kept: several floats, a float beside lines or narrower than its
  column, floats in absolute boxes, opacity over more than one painted box, borders on boxes out
  of flow in balanced columns, a padded containing block, percent insets, `right`.
- `GridCellBasis` acts on every grid of equal `fr` tracks with a declared width. The corpus has
  one such page; other pages may meet it.
- The Mac replay is not the simulator; the iOS numbers are for the replay.

## After the check

The checker found six kinds of wrong plan and two false claims in headers. All six were run again
here and are real; none was refuted. Commits: fix-1 (76e254a1f), fix-2 (91c54dbeb), fix-3 (b77d1da1f).

Repaired, the plan is Chrome's now (fix-1):
- an absolute box behind an uncuttable box that runs out of its column (static place, `top`, `bottom`);
- nested borders in front of an uncuttable box taller than its column;
- forced breaks: one before a first child is a break before the parent, and a break always goes to the
  next column. This also repairs most of the breaks that wave 58 had wrong;
- a border alone at the end of a column goes with its content.

Refused, the old path is kept (fix-2). These pictures are NOT right, they are as before the lane:
- a float inside a bordered box in balanced columns (the third hand-made page: the old path does not
  balance, so that picture is further from Chrome than the 73px columns that the checker saw);
- a float before content that runs out of its box; an absolute box beside a forced break; a break
  beside a spanner or in a box that avoids breaks; a closing border over overflow in balanced columns;
  a cloned border over overflow that cannot be cut.

Headers (fix-3 and fix-1): MulticolBoxFlow says what can still differ; MulticolGridRows says that a row
taller than the balanced column stays whole though a browser cuts it.
That second one is a documented limit, not a repair; it rests on the checker's Chrome picture and on the code
(the rows are `whole` boxes), it was not drawn again here.

Numbers, accepted pages, alike / different:
| pages | before the repair | after |
|---|---|---|
| the checker's own rows | 7951 / 232 | 8355 / 52 |
| new seeds, 150,301 rows | 65637 / 1328 | 67435 / 243 |
| new seeds, 62,972 rows | 24937 / 777 | 26146 / 182 |
What is left is nearly all one thing: beside content that is cut, Chrome counts the insets of an absolute
box from the outer edge of its containing block's border; the planner counts from the padding edge
(CSS 2.1 section 10.1). Without those, about 1 planned page in 8000 differs, mostly in the height of
balanced columns with a border at a column edge.
The price: 754 of the last 24,937 pages that were right have no plan now.
The Kotlin planner compiled alone gives the same answer as the Swift one on 115,947 rows.

Corpus: before and after the repair the reader and planner ran over the 182 containers. All 50 plans are
kept; 49 are the same, block-in-inline-013 differs in boxes without paint only. A first version of fix-2
lost the plan of box-decoration-break-clone-002; it was narrowed, and the page is a row of B1 now.

Tests: B1 has 17 more Chrome rows (85), B5 (new) six refused pages, same rows in both twins. Seen to fail in
Kotlin with the planner before (B1 and B5). The Swift planner before, compiled alone, fails 16 of the 17 rows
(the 17th is the clone page); the Swift test class itself was not run against it.
Green: Compose `columns.*` 329 tests, Swift the four classes of the lane 27 tests.

Pictures: drawn again on the lab's Android emulator and with the Mac replay, opened.
- The checker's three hand-made pages: the first two are laid out as in Chrome on both runtimes now, the
  third is on the old path (above).
- The 13 pages of the lane: the same pixel counts as before the repair on both (for example
  block-in-inline-011 504 ios / 691 android, block-max-height-004 332 / 332, balance-grid-container 6050 / 5495).
- block-in-inline-013 and box-decoration-break-clone-002: unchanged against wave 58 on both.
So `carriers.json` stays as it was.

## For the next wave

- L6 U13 sends `attrs: {"src": ""}` for the `img` of block-max-height-004. The reader refuses attributes,
  so this lane admits exactly that one (test U5); without it the old wrong picture would return at the merge.
  Drawn with such a document on Android: 332 px, the same picture. On iOS too, 332 px. The test of this one line was not seen red.
- `GridCellBasis`: unequal `fr` and px tracks could be had without measuring too.
- borders-003 to -005 (css-break) are drawn right by all three runtimes; their reference is not cut.
- balance-grid-container can pass only with the font of the reference; see the font items.

STATUS: COMPLETE
