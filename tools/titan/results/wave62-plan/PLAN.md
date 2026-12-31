# Wave 62: absolute boxes in plain wrappers

Goal: a box with `position: absolute` whose positioned ancestor stands further out than its parent is placed and sized
from that ancestor on the iPhone and on Android, as Chrome and our web renderer do (queue item 62.106).
Measure: samples drawn beside Chrome. Four sets were used for the repairs (`../wave62-boxes/`); one set of 120 was
written by a model that did not know the code, drawn once before the first repair and once after the last, and not
looked at in between (`../wave62-unseen/`). Then the 30 ordinary pages of wave 60. The scored WPT pages must not lose; no
gain is forecast there.

## Work

| step | what |
|---|---|
| 1 | one pass over the document that hands such a box to its positioned ancestor (`AncestorLift`, both twins), with what it inherits from the wrappers between |
| 2 | where it stands without insets: the place it would have had in its wrapper (`StaticPlace`, `StaticShare`) |
| 3 | who covers whom, also with `z-index` (`PaintSequence`, `PaintedLater`) |
| 4 | the same under media rules, `:hover`, animations and in whole pages (`PlacedInForce`) |
| 5 | repairs from five checks by a second model (Fable) |
| 6 | repairs after the unseen set was judged: sizes with `min-`/`max-width`, negative and `auto` margins, menus without edges below a paragraph or a button |
| 7 | the blocks in an `inline-block` box stand below each other; they stood in a row, so a menu's place was wrong there |

One heavy job at a time (16 GB Mac), one copy of the tree with the changes, one with dev's code for comparison.

## What may move in the scored pages

One picture, on Android: `filter-effects/backdrop-filter-basic-blur`. 33 of the 1435 documents hold a box from step 1;
none of them moves. All 1435 were drawn with the new and the old code on both phones. The converter and the web renderer
do not change.

- That page is ring-fenced: no code names it, and it does not count as a gain. A general repair of step 6 moves it:
  absolute boxes with negative side margins stood 100 px too far right, and stand where Chrome has them now. The plan
  tool takes no ring-fenced page as a carrier, so it stands only in this text and in the plan's `ringFenced` cells. This
  line was added after the complete drawing showed it (30 December 2026), before the closing device run.
- The same drawing showed one loss, `css-writing-modes/baseline-with-orthogonal-flow-001` on both phones, by step 7. It
  was repaired: an inline-block box with a vertical block in it keeps its line.
- Known losses: none.
- Fixture net: no baseline should move.

## Not in this wave

What is left of item 62.106, `position: sticky` (62.2), widths of cards in grid rows (62.111).
