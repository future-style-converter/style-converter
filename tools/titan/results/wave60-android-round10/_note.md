TREE: <scratch>/w60/trees/android
Branch wave60/android on campaign/wave60 (9776b7b34). Round ten: the last repairs of what the ninth check found.

Numbers "a -> b" are pixels that differ from Chrome in that row of the page (letters of another font always leave some).

## U40-ground-by-before (mustFix 1)
Cause: `<aside><h4>..</h4>words</aside>` has runs with a block among them. PseudoBoxFold refuses a host with runs, and the way
beside a sentence takes one line only, so the ::before was dropped (log: runs own the content slot).
Now the boxes are children outside the runs, when AbsoluteLayer can lay out the rest without them. The declarations and runs of the host stay.
Second rule, PseudoUnderGround: a box with a negative z-index is not drawn when an opaque ground of an ancestor lies over it as a
whole, up to the nearest stacking context (CSS 2.2 appendix E). When in doubt (half transparent ground, box further out than the
paddings, margin, transform, shadow) it is drawn as before.
Seen: x9-rows row 3 443 -> 47, note of c9-article right, probe rows 1 to 9.
Risk: a box that sticks out behind a host with a ground OF ITS OWN is still drawn over that ground (a11-probe row 5), as before the round.

## U41-picture-item (mustFix 5)
Cause: a picture that fills its item gets `width: 100%`. The width rule adds the side margins back for a percentage; the
width of the line held them already. The width written by the runtime is marked and gets no margins. Percentages of the page are untouched.
Seen: avatars of c9-article and c9-table are round; probe rows 25, 8 (428 -> 6), 9, 10.

## U42-buttons (mustFix 2 and 7; one commit, the rules share a file)
Cause 1: a button drawn as a box put its content at the top; only one line of plain text with a height in px was centred, by its line height.
Now a layout step centres whatever is inside in the height it is given (HTML standard, Button layout). Not for flex and grid boxes.
The base line of `line-height: normal` was measured in Chrome (11 to 20px, four heights): exact in all 36, before 10 of 36 were 1px off.
Cause 2: `display: block | flex` made the button a block that fills its line. It is as wide as its content now and stands by its auto margins.
Bare text in a flex button starts at the left, as in Chrome.
Seen: x9-rows 11 (53 -> 35) and 16 (58 -> 10), probe rows 14 to 24. shopping-cart: plus and minus go up by 1px, towards Chrome.
Risk: a button of the browser's own look in a stretched row whose height is not known in advance keeps its own height (a10-probe row 14).

## U43-wide-figure-beside-floats (mustFix 3)
Real reason, from the log: float-flow:negative-margin. The child that refuses is the figure with `margin: 0 -14px`, and one refusal
turns off the float layout of the whole article. A block without a width takes the wider line itself; it no longer refuses.
A block with a width of its own, or a picture, with negative side margins still refuses (a11-probe row 17), as before.
Seen: c9-article, probe row 26, a11-probe row 18 (9806 -> 187).

## U44-pulled-items (wish 6)
The view of an item does not take a negative margin off when it is asked how wide it wants to be. FlexFlowLayout does it now.
Seen: x9-rows 13 187 -> 63, v7-flex 14 590 -> 59, inline-flex too.

## U45-list-in-columns (wish 6)
ColumnListItems cuts a list among the blocks of a container with columns into one list per item (number kept, margins at the ends).
Refused for `continue`, `line-clamp`, `max-lines`, `block-ellipsis` (the trap of tonight, with a test), for text of the container's
own, for lists with a ground or border, and when MulticolLinesDown would not take the pieces.
Seen: x9-rows 21 318 -> 44, v8-cols 7 318 -> 44, numbers 3 to 6 over two columns.

## Left out
- A mark with position:relative and a ::before stays in its sentence, but does not BREAK inside: when it does not fit on the line it goes
  to the next one as a whole (c9-article, "modest by any measure"). It is a box of its own on the line; breaking it needs the ground
  painted piece by piece. Not safe in the time.
- An inline span with such a ground alone in a heading: the stroke is as wide as the heading, not as the words (a11-probe row 6), as before.
- A list with a ground of its own in columns stays whole (a11-probe row 15), as before.

## Proof
Final app = last commit of the branch (campaign/wave60 changed nothing in the Compose runtime in between).
- Checker's pages of the ninth check: x9-rows 5 rows better, 0 worse; c9-article, c9-table, c9-settings changed, looked at beside Chrome; c9-dash, c9-shop unchanged.
- Checker's pages of round 7 to 9 (37) against round nine: 3 pictures changed, 4 rows better (v7-ctl 32, v7-flex 13 and 14, v8-cols 7), 0 worse.
- Gallery (62): 0 changed. The 30 pages and the extra pages (90, plus 5): the same 3, and shopping-cart (plus and minus 1px up, towards Chrome).
- All 1435 scored documents with the final app: against full9 one picture differs, discard-multicol-003, the repaired one; it is byte for byte that of base-droid.
  Against base-droid 12 differ, the 13 expected names without discard-multicol-003. No score fell from above 0.95 to below:
  direction-upright-002 0.5796 -> 0.5750, first-letter-003 0.9984 -> 0.9974, direction-upright-001 0.8289 -> 0.8286,
  first-line-inherited-with-transition 0.9996 -> 0.9995, block-ellipsis-004 0.9995, -005 0.9990, -006 0.9990 (the same),
  text-decoration-inset-025 0 (the same), bidi-plaintext-br-001 0.9482 -> 0.9513 (now passes), flex-gap-decorations-046 0.9947 -> 1.0000,
  first-letter-capitalize-supplementary-char 0.9722 -> 0.9778, baseline-with-orthogonal-flow-001 0.9817 -> 0.9903.
  None of these comes from this round; so carriers.json has no names.
- Tests: SampleRoundTenTest, 9 tests on rows of those pages (RowsTen), each seen failing with its rule removed (the check of the 15px
  base line inside the button test was added later and seen passing only). ItemsOnPagesTest read the width as text; it reads the number now.
  Runtime and app with --rerun-tasks: 5172 tests, 0 failed. Each commit alone builds and passes the page and widget tests. Citations: 15 pass.
STATUS: COMPLETE
