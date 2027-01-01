# Wave 63: `position: sticky`

Goal: a box with `position: sticky` stays in view on the iPhone and on Android while the page scrolls, and stops at the
end of its parent, as Chrome and our web renderer do (queue item 62.2).
Measure: pages drawn beside Chrome in a window of 390 x 600, at rest and really scrolled. 50 known samples were used for
the first build. Two sets were written by a model that did not know the code and judged by a second model that did not
know which picture was ours: 120 after the first build, 60 after the first repairs (`../wave63-unseen/`). Then two sets
of pages on which only one phone was wrong, the older property samples and the 30 ordinary pages.
The scored pages must not lose; no gain is forecast there.

## Work

| step | what |
|---|---|
| 1 | a tool that scrolls a page on both phones and photographs it (`../wave63-shot/`) |
| 2 | one rule for the shift, with one table of examples that both test suites read (`tools/titan/fixtures/sticky-shift/table.json`) |
| 3 | sticky boxes in the flow, in rows and grids, in lists, and rows, groups and cells of tables |
| 4 | who covers whom, shadows, and the ground behind numbers and margins |
| 5 | repairs after the first unseen set, a code review of the joined code and a second unseen set |
| 6 | page reader: a right-to-left block with a sticky box is left as written; the font of `body` beats the font size of `html` |

One heavy job at a time (16 GB Mac), at most two agents that build, one copy of the tree each.

## What may move in the scored pages

Two of the 1435 documents hold a sticky box (`css-transforms/3dtransform-and-position-sticky-001`, `-002`). Neither moves.
All 1435 were drawn by each phone's lane on its last commit. Four pictures differ from dev:

| page | phone | how |
|---|---|---|
| `css-color/currentcolor-003` | iPhone | at most 2 of 255 per colour, not visible |
| `css-view-transitions/inline-child-with-filter` | iPhone | at most 2 of 255 per colour, not visible |
| `css-pseudo/first-letter-exclude-block-child-marker` | iPhone | a little closer to the reference |
| `css-pseudo/before-preceding-whitespace-dynamic` | Android | a little closer to the reference |

- The reader was run over all 1435 documents again: every document is the same, byte for byte.
- `filter-effects/backdrop-filter-basic-blur` (ring-fenced) is not moved by this wave.
- Known losses: none. The converter and the web renderer do not change.
- Fixture net: single components were not drawn by the lanes. No baseline should move.

## Not in this wave

Sticky in columns, in vertical writing, inside a phrase of a text line, under `zoom` or a 3D transform; a sticky row or
group whose plain cell holds an absolute box; scroll areas inside a page, which do not scroll on the phones yet.
