# Check of lane L1-columns-anchor (wave 59)

Tree: (lost with the restart) trees/L1-columns-anchor (7 commits, head dba6ec9eb). `git status` empty at the end, no commit made.
Scratch: (lost with the restart) check-L1-columns-anchor/

## Verdicts
| unit | verdict |
|---|---|
| U1 page reader | HOLDS |
| U2 planner, iOS | DEFECT (must-fix 1, 2) |
| U3 planner, Android | DEFECT (same two, the twins agree) |
| U4 overlay lift | HOLDS |
| U5 negative z-index, iOS | HOLDS |
| U6 lifted box inherits, Android | HOLDS |
| U7 fixed under transform, Android | HOLDS |

## Executed
1. Planner against hidden Chrome. The four Swift planner files compiled alone (sw/planner), random pages
   (gen.mjs: 1-4 columns, gaps, auto/balance, horizontal / vertical-lr / vertical-rl, relative holders with and
   without borders and padding, absolute boxes with negative insets, boxes of 300px in 40-100px columns, spanners),
   getClientRects of every box against the plan's pieces (cmp.py).
   - no spanner, no border/padding: 6000 pages, 2294 accepted, 0 differ (r2.jsonl).
   - mixed 3000 pages (r1.jsonl): 1074 accepted, 203 differ. All 203 have a spanner (134) or a holder with a
     border/padding (69).
   - spanner pages: 173 accepted, 134 differ.
   - plain vertical absolute block (the "one column" entry): 1500 pages, 475 accepted, 39 differ (r3.jsonl).
2. Twins: the same 9000 rows through the Kotlin planner (temporary unit test in the gradle queue): 9000 of 9000
   the same plan or the same refusal reason as Swift.
3. End to end, own hand-made documents, Chrome | iOS base | iOS lane | Android lane: e2e/mac-D1.png, mac-N1.png,
   mac-F1.png, e2e2/mac-S.png, e2e3/mac-P.png.
4. U1: 11 own anchored pages in hidden Chrome (u1/probe.mjs): the reader's insets, written as plain insets,
   put the box at the same rectangles in 9 pages; in 2 the reader keeps the reported insets. Its test goes red
   when the block-end rule is taken out (test 1). Removing the two call sites turns no unit test red.
5. Kotlin mutations (U4 lift off, U6 carries nothing, U7 absolute only): MulticolOverlayLiftTest 2 red,
   HoistedInheritanceTest 1 red, PaddingBoxOriginTest 1 red; all green on the clean tree. Swift tests not re-run.
6. Blast radius by own scripts over all 1435 wave58-final documents (scan.py, HoistProbeTest):
   U5 negative z-index child of a bordered box: only multicol-002. U7 fixed child of a transform-like box with
   padding: only multicol-002 (three more have no padding). U6 through the lane's own collectCanvasHoisted on the
   87 documents that could be touched: only multicol-008 (WritingMode). Planner on old documents: 7 pages, all in
   carriers.json. U1 candidates by source (columns + anchors): 18 tests, all in the builder's list.
7. Pictures opened: the builder's final iOS and Android sheets (004, 014, 015 rows), my five sheets.

## Must-fix
1. U2/U3: a spanner with an absolute box that reaches past the content before it is accepted and drawn wrong;
   134 of 173 accepted spanner pages differ from Chrome. The box is cut off at the spanner or disappears, the
   spanner stands too high. The check "a box past balanced columns" (MulticolPlacedBoxes.rows) only looks at the
   last row.
   D1: `column-count:2; column-fill:auto; 120x150` > relative div > absolute `top:20px; 60x100`, then a spanner of
   40px. Chrome: box in two pieces of 60px columns, spanner at y=60. Lane, iOS and Android: no blue box at all,
   spanner at y=0. Base iOS drew the box (wrong place). e2e/mac-D1.png row D1.
   D2: balance, 120x120, relative 80px + absolute 20x300 + spanner: lane shows 40px of the 300px box. Row D2.
   The header's "refuses what is not known to the pixel" and the note's "spanners" are not true for this shape.
2. U2/U3: the "one column that never breaks" entry (isAbsoluteVerticalBlock, a box WITHOUT columns) does break:
   a child that is longer than its parent's declared size gets a second piece 76px further on (60 + the 16px
   "normal" gap). 39 of 60 accepted pages with such a child differ.
   S2: `position:absolute; 100x60; writing-mode:vertical-lr` > div `width:30px` > div `width:130px`. Chrome: one box
   130x60. Base iOS: the same as Chrome. Lane, iOS and Android: 100x60 and a stray 30x60 piece below the box.
   A picture that was right is wrong now. e2e2/mac-S.png rows S1, S2.

## Should know
- A containing block with a border or padding that is cut by a column: Chrome counts `top` from the border edge
  (the peculiarity U1 names), the planner from the padding edge. 69 of 396 accepted pages with such a holder
  differ, e.g. `columns 2, 90x75` > 100px > relative with `border-top:10px` > 100px + absolute `top:0`: Chrome
  y=25, planner y=35. Wrong before as well.
- U5: right for top/left, bottom/right, all four insets and unequal borders (e2e3/mac-P.png). Still wrong, as
  before: a container with a margin (the box is counted from the margin edge, e2e/mac-N1.png N1), a box without
  insets (P3), and a negative z-index child of a stacking context with a background is painted behind that
  background on both natives (N1b).
- U7: F1, F2 right on Android, same as iOS. A fixed box without insets under a transform stands at the top of
  the content box, not after the content before it, on both natives; not from this lane.
- U4: M1 right on both natives (base iOS wrong).
- Kotlin exempts every inheritable type from the container's allow-list (INHERITED_PROPERTY_TYPES is the set of
  all such names, not what was inherited); Swift checks the container's own list. No row of mine separates them.
- MulticolPlacedReader is 283 / 268 lines, as the note says.
- No scratchpad path, no stray file, no test-specific code in the diff.