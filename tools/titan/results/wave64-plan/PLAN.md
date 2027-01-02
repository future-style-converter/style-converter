# Wave 64: the page `<body>`

Goal: a page whose `<html>` or `<body>` lays out its content itself looks as in Chrome on web, iPhone and Android (queue items
63.2 and 62.1). `body { display: flex }`, `body { max-width: 600px; margin: 0 auto }`, `html, body { height: 100% }`, two buttons
side by side directly in the page.
Measure: pages drawn beside Chrome in a window of 390 x 600. 65 known samples were used for the first build. Two sets were written by
a model that did not know the code and judged by a second model that did not know which picture was ours (`../wave64-unseen/`): 120
and 60. Then the older sample sets and the 30 ordinary pages.
The scored pages must not lose; no gain is forecast there.

## Work

| step | what |
|---|---|
| 1 | page reader: a body that arranges, sizes or centres its content is written as a real box that holds it, and `<html>` as one around that when it needs one (`tools/titan/body-layout.mjs`). Per cent heights of both count from the screen |
| 2 | the three canvases: a body that is such a box has its padding once (web); the page scrolls to the last line of a body that is too full, its margin meets that of its first block, the background picture is measured with the content (phones) |
| 3 | phones: general faults of nested boxes that such pages show |
| 4 | repairs after the unseen sets, a code review, the older sets again |

One heavy job at a time (16 GB Mac), at most two agents that build, one copy of the tree each.

## What may move in the scored pages

The reader was run over all 1435 documents, old and new: 49 have another description (`carriers.json`, wire). Those pages and 98
more with lists, floats, columns or grids were drawn with the last code on web, on the Mac and on an Android emulator.

- Web: no picture changes. One did in the last round before the closing run: the table body of
  `CSS2/css21-errata/s-11-1-1b-006` became as high as the screen (1.000 to 0.908). Repaired, 1.000 again.
- Android: none of the 147 pictures changes.
- iPhone: 20 pictures differ from `wave63-final` by more than a shade (`carriers.json`). Nearer to the reference:
  `css-display/display-contents-dynamic-fieldset-legend-001`, `css-pseudo/first-letter-with-preceding-new-line`,
  `css-text-decor/text-decoration-inset-007`, `-008`, `-011`. A little further: `text-decoration-inset-orthogonal-block-001`,
  `css-writing-modes/baseline-with-orthogonal-flow-001`. The other 13 were drawn on the Mac, whose shadows and controls are not
  those of the simulator; they may well not move there.
- **Correction after the first closing run.** The Android line above is wrong. The script that drew those pages took the
  descriptions of `wave63-final` when it found no new ones, so it compared old input with old input. Drawn with the new
  descriptions, 19 Android pages moved, and the first closing run lost three cells. What was wrong, what was repaired and the
  drawing of all 172 pages that can move is in `../wave64-gate/_note.md`; that drawing is the forecast for the second run.
- No pass is forecast. Known losses: none. `filter-effects/backdrop-filter-basic-blur` (ring-fenced) is not moved by this wave.
- The converter does not change. Fixture net: no baseline should move.
