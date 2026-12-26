# Check of lane L2-columns-break (wave 59)

Tree: (lost with the restart) trees/L2-columns-break (two commits, 35b5bd061 and 6083b4434).
All scratch of this check: (lost with the restart) check-L2-columns-break/

## Verdicts

| unit | verdict |
|---|---|
| U1-boxes-out-of-flow-in-columns | DEFECT |
| U2-grid-rows-in-columns | HOLDS (one false sentence in a file header, see must-fix 7) |

## What was executed

1. The builder's own rows, re-run with the planner compiled from the tree (swiftc, six files):
   abs 4722 alike / 0, float 9568 / 0, tall 10362 / 0, overflow 7393 / 3, mixed 8000 old against new:
   505 refused -> right, 4 wrong -> right, 9 right -> refused, 1 refused -> wrong, 35 wrong in both.
   The note's numbers are true.
2. The builder's four modes with other heights and other seeds (24,000 new pages, hidden Chrome 155):
   abs 3444 / 1 (container height only), float 4658 / 0, tall 5159 / 0, overflow 3639 / 0.
3. An own mode that mixes the kinds in one page (gen2.mjs, mode `all`; 22,000 pages, seeds 777, 4242, 99).
   19,829 of them hold at most one float (what MulticolBoxTree admits). The planner accepts 8183 and
   232 of those differ from Chrome:

   | kind of page | accepted | differ |
   |---|---:|---:|
   | no forced break, in-flow boxes only | 2393 | 1 |
   | no forced break, with absolute boxes or a float | 4259 | 37 |
   | the same, the containing block has a top border | 583 | 49 |
   | forced break, in-flow only (wave 58 shapes) | 367 | 26 |
   | forced break with absolute boxes or a float | 518 | 97 |
   | forced break, bordered containing block | 63 | 22 |

4. Kotlin twin: the Kotlin planner compiled alone gives the same answer as Swift on 39,845 rows
   (23,044 right, 16,562 refused, 239 wrong: the same 239).
5. Three counter-examples as hand-made documents through the real reader, drawn by the lane's SwiftUI
   runtime (Mac replay, already-built code) and by the lane's Compose runtime (lab emulator):
   e2e/compare.png and e2e/compare-droid.png (Chrome left, runtime right). No "no box plan" line in the
   draw log, so the new planner drew them. All three wrong on both runtimes, the same way.
6. Kotlin tests on the clean tree: 25 green (Flow 4, Frame 8, Tree 10, GridRows 3).
   With three mutations (no `stretched`, no `width: 100%` on row grids, no empty-`src` admission):
   B1, U5 and G1 red. With only the empty-`src` line removed: U5 red at its second assertion (line 93).
   So the two tests the note had not seen red in Kotlin do fail without their code.
7. Swift tests with two mutations (GridCellBasis returns nil, no `stretched`): see the end of this file.
8. Pictures opened: the builder's Android and iOS sheets of the eight U1 carriers (reference, before,
   after): the after pictures match the references; block-max-height-004 lacks only Chrome's icon.
9. U2: four hand-made grids and one grid in columns, Chrome against the Mac replay
   (grid/compare.png, grid2/compare.png).

## Must-fix (U1 unless said)

Row format: `width count gap height - - 0 fill | boxes`; `rel` = position: relative, `whole` = contain: size,
`abs:top:bottom:left`, `wp` = width in percent, `tN`/`bN` = top/bottom border.

1. An absolute box behind an uncuttable box that runs past the column end is put at the wrong place.
   `60 2 0 60 - - 0 auto | (auto rel (80 whole) (50 wp:100 abs:-:-:-))`
   Chrome: the absolute box starts 20px down the second column and ends in a third (30,20,30,40 and 60,0,30,10).
   Planner: top of the second column, whole (30,0,30,50). With `bottom`:
   `60 2 0 60 - - 0 auto | (130 rel (100 wp:50 abs:-:10:-) (100 whole)) (30)` Chrome 0,20,15,40 + 30,0,15,60; planner 0,-20,15,80 + 30,0,15,20.
   Picture: e2e, first row (blue box), iOS and Android.
2. Two bordered boxes around an uncuttable box taller than its column: a column is left empty.
   `120 4 0 75 - - 0 auto | (auto t10 (auto t10 (120 whole)))`
   Chrome: the borders in column 1, the box in column 2. Planner: outer border in column 1, inner border in
   column 2, the box in column 3. The old planner refused it. Picture: e2e, second row.
3. A float in a box with a top border, balanced columns: wrong column height.
   `110 3 10 - - - 0 balance | (60) (auto t10 (30 float wp:100))`  Chrome 40px columns, planner 36.66px.
   The gate line "borders out of flow in balanced columns" looks at the float's own borders only.
   Picture: e2e, third row.
4. A float that holds an uncuttable box, beside a tall uncuttable box:
   `50 2 10 60 - - 0 auto | (10) (50 (auto float wp:100 (45 whole)) (120 whole)) (75)`
   Chrome moves the parent to the next column; the planner leaves it in the first.
5. Forced breaks together with boxes out of flow were never compared (the builder's abs and float modes
   have no break) and are wrong in 97 of 518 accepted pages. Two short ones:
   `50 2 10 60 - - 0 auto | (30) (5 rel (auto break) (20 avoid wp:100 abs:-:-:-))`
   `80 3 10 100 - - 0 auto | (25) (10 rel (45 wp:100 abs:-:-:-) (10 break)) (30)`
   The shape the note itself names is confirmed and minimal: `20 1 10 40 - - 0 auto | (45 whole) (50 (20 break))`
   (old planner refused, new one puts the break box one column too far).
6. The other shape the note names (only the top border before the column edge) is confirmed:
   `40 2 0 40 - - 0 auto | (35) (auto (40 t5 (100)))`. It is older than this lane (wrong at the base too);
   the lane only lets more pages reach it.
7. False sentences in code. MulticolBoxFlow (both twins): "a plan is either the browser's or absent".
   MulticolGridRows (both twins): "that is the one thing the split cannot see" - Chrome also cuts inside a
   row that is taller than the balanced column (grid2/compare.png: Chrome 4 lines + 3 lines and the next row;
   the runtime keeps the row whole, the column is 140px instead of 80px). Not worse than before (the grid
   stood whole in one column), but the header says otherwise.

## Should know

- Chrome places an absolute box from the BORDER edge of its containing block when that block is cut by a
  column, and from the padding edge when it is not (probe1.mjs: top:0 lands at y=25 against 30). The planner
  follows CSS 2.1 section 10.1. 49 of 583 such pages differ from the reference maker for this reason alone.
- The builder's comparison never looked at the container's height; 2 pages differ there (an absolute box
  above the columns in a container of auto height: Chrome 5px, planner 0).
- Forced breaks of wave 58 are wrong in 26 of 367 accepted pages without any box out of flow, e.g.
  `20 1 10 60 - - 0 auto | (auto) (80 break) (40)` and `20 1 0 100 - - 0 auto | (25) (100 (25 break)) (80)`.
- GridCellBasis: right for what it does. With equal `fr` tracks the item's text now breaks at the cell
  (grid/compare.png row 1). Chrome makes `1fr 1fr` tracks unequal when an item is wider than its share
  (row 2: 220/80); the runtime's own grid draws 150/150, so the basis agrees with what is drawn. The header's
  "the containing block of a grid item is its grid area" is only done for the item itself: a child of an
  item with `width: 50%` is still half the whole grid (row 3: 150px instead of 75px). I did not draw the
  base code for these documents, so "not worse than before" is read from the code, not seen.
- Twins: the same refusal reasons in every file pair. One difference: Swift `MulticolGridRows.slots` returns
  an empty plan when the planner refuses, Kotlin lets the exception out.
- The new call sites in both ComponentRenderers are labelled "Wave 58 (L4)".
- No scratchpad path, no stray file, no test-specific code found in the diff. `git status` of the tree is
  empty at the end of this check.
