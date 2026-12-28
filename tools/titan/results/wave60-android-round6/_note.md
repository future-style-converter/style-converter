TREE: <scratch>/w60/trees/android

# Android, round 6 (code, floats, depth, cards, controls, tables, tags)

Rules for both phones are in wave60-plan/design/SHARED-7.md. Commits: 5bd797104, 6958ebcf5, 40e12b18f, 537971e3a, 3c97d3e33, e5c787775, 8ef6f1797. SlotComposer and ComponentRenderer hold call sites of several units.

## Units
- U1-code: `<pre><code>` with tokens is one text again (tabs, bold, italic, comments over lines, long lines). Work A.
- U2-floats: floats wrap; a float behind words of its line; the next paragraph beside a float of the one before; columns in %;
  max-width in %; lists beside a float; card with a badge; `<br clear>`; clearfix, also the old one with a hidden dot. mustFix 1, 2, 3, 4, 5, 8, 10, 12.
  A paragraph far below a float is built as plain text at once (`FloatReach`), mustFix 14.
- U3-depth: answers about content width are remembered for one measure pass (work C).
- U4-cards: bars with a height in %, strip on an edge, number in a ring, flex-basis calc().
- U5-controls: select with the page's letters or width (mustFix 7), as wide as its widest option; fields, areas, check boxes; the line of a form.
- U6-tables: table in a table, th in the middle, two pictures in two cells, right-to-left tables and inline sides.
- U7-tags: all: unset, visible in hidden, quotes, text-emphasis, larger/smaller, address, legend align, dashed fieldset, body with its own words.

## Measured
- Depth, 20 levels: inline-block, table, flex, grid 1.09 to 1.27 s; tables with spans 1.47 s, collapsed 1.28 s, inline-tables of spans 1.27 s, all kinds mixed 1.13 s.
  r4-flex7 1.12 s, r4-deepflex30 1.11 s (no picture before).
- Page with 60 paragraphs and 20 floats: 1.86 s against 1.37 s without floats (warm); 3.2 s against 1.5 s as one of the first pages after a start.
- Pages (check 5, seven new, the 30): 70 pages; three had no picture before (r4-flex6, r4-flex7, r4-deepflex30), 21 of the other 67 changed, all nearer to Chrome by eye; two rows have slightly more unlike pixels and look right (u5-b 31, u6-a 27). Two regressions were found by that comparison and repaired: the ground
  of a menu with an old clearfix, and the width of a drop-down with letters of its own.
- 1435 scored documents against the base (base-droid2, docs4; drawn with docs5/corpus): 3 changed in the full run (position-absolute-semi-replaced-stretch-input
  and -other 1px worse, baseline-with-orthogonal-flow-001 nearer). `RootControlLine` was made narrower for them. After that, and after `FloatReach`, the 100 documents
  with floats and 10 with inline-level roots were drawn again: 0 changed. The other 1325 were not drawn again; neither change can reach them. The very last change
  (an unset button is an inline-block) came after that; no scored document has `all: unset` on a button.
- Tests: 4967 runtime and 51 app tests pass. Each new test was seen failing with its rule taken out.

## Pinned tests changed
- PageControlsTest.unstyledControlStaysNative (the drop-down of the product grid has letters of its own: a box now), PositionedPseudoTest (inset with auto),
  InlineRunFoldTest (depth two folds), PageFloatsTest (two refusals lifted), PercentContentBoxBandTest P-U2-5.

## Open
- Long pages with many floats: still half a second more than without; each word beside a float is a node of its own.
- `float: inline-start` alone in a right-to-left block fills the width; a `pre` beside a float stands below it.
- Marker of a nested list is a disc, not a circle; the dotted line under `<abbr>` is missing.
- Escaped names in grid-area: the converter's.
- The native select's line is 3px higher than Chrome's in some fonts (product grid).

## Needs of the next wave
- Fixture baselines under tools/visual/baseline were not drawn: fixtures with drop-downs, fields, check boxes and floats may move.
- The four pages f7 (20 levels of tables with spans and others) were made for time only; there is no Chrome picture of them.

## Risks
- `RootControlLine` counts inline-blocks of the body only beside a native control.
- `HiddenAround` copies a hidden box with clear colours; a hidden box without a visible child is not touched.

STATUS: COMPLETE — A, B, C and D done; small remainders under Open.
