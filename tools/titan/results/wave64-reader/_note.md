# Wave 64, page reader and canvases: a body that lays out its content is a box

Queue items 63.2 and 62.1.

## Cause

`extract-fixture.mjs` folds `<html>` and `<body>` into one empty component (`_role: body-root`) and writes the blocks of the page beside it.
The three canvases use its colour, its padding and margins in px and its width in px. The body's own layout had nobody to act on: the
blocks were no children of a flex box. So all three platforms were wrong in the same way.

## What changed

| where | what |
|---|---|
| `body-layout.mjs` (new) | when `<body>` or `<html>` arranges, sizes, centres or moves its content, or holds a line of boxes directly, the body-root stays as the canvas and a box `__body_cell` behind it holds the page; `__html_box` stands around that when `<html>` needs a box too. Heights in per cent of `<html>` are written in `vh` |
| `body-runs.mjs` | words and a button directly in such a body are one line, also when a line break follows |
| `body-border-slot.mjs`, `post-load-extract.mjs`, `live-pass-scope.mjs` | know the new box |
| web `CanvasOwnedBodyPadding.ts`, `CanvasBodyFont.ts` | the padding of a body that is a box is counted once; an empty line in the page has the height the body says |
| phones `PageReach`, `PageBodyMargin`, `RootTile` | a page scrolls to the end of a body that is too full; the body's margin meets that of its first block; a background picture is as high as the content |
| phones `StackedPercentHeight`, `OwnCell`, `BlockMarginRun`, `OverTallContent`, `FloatFlowItems` | general faults such pages showed: per cent heights of stacked blocks, ordinary boxes directly in `display: table`, the margin of a block that goes below a float, a box too tall for its place, a placed block beside floats |
| phones `IRComposer`, `SlotComposer` | `<input type=hidden>` has no box |

Everything else keeps the old shape. Wave 30 measured what nesting all pages costs, so the trigger names the declarations that need a box.

## Scored pages

Static part of the reader, old against new: 49 of the 1435 documents differ. The 49, and 32 others that the changed rules on the phones
can reach, were drawn on all three platforms and compared with the references: one is further away
(`css-writing-modes/baseline-with-orthogonal-flow-001`, iPhone, 64 more pixels, not visible), none loses its result.

## Web: what the picture tool has to do itself

The gallery draws a page on a sheet of its own. For the comparison with Chrome the tool gives `<html>` the background and the least height
of the body, as a real page has them. That is in the tool, not in the web renderer.

## Left

- Text beside a float that stands in the middle of a paragraph: the float comes a line too late, on all three (u046).
- List bullets of right-to-left pages stand 5 px too close to the text (s077, u048).
- The ground behind a phrase with its own line height is a little too high or too low (s062).
