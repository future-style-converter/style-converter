# Chrome beside floats: measured

Headless Chrome 155.0.8059.39 (the repository's puppeteer, `BROWSER_LAUNCH_ARGS`), scale 1.
Numbers are in `vectors.json` (65 vectors); extra readings for M9 and M10 are in `raw.json`.
Run again with `node measure.mjs` (two runs gave byte-identical files).

## Questions

| question | expected by the design | Chrome | verdict |
|---|---|---|---|
| M1 margins 16/16, 0/16, 16/0, 8/20 | float / block at 36/36, 20/36, 36/36, 28/40 | 36/36, 20/36, 36/36, 28/40 | same |
| M2 float first, next block margin-top 16 | open top: float 16; closed top: float 0, block 16 | 16 / 16; 0 / 16 (same with a text paragraph) | same |
| M3 line overlaps float bottom by 1, 0.4 px | short | short | same |
| M3 overlap 1/64 px | unsure (R4 as written: full) | short (2/64 also short) | **different** |
| M3 overlap 0 (and 0.01, which snaps to 0) | full | full | same |
| M4 first word wider than the room | text at the float's bottom, box stays at its place | text at y 50 (two floats: 50; after two words: 70), box at y 0 | same |
| M5 line height 0.85 and 2 | the line box counts, not the letters | the line box | same |
| M6 `clear: both`, margin-top 20, float bottom 60 | block ends 30: 60; ends 45: 65 | 60; 65 (ends 39 and 40: 60) | same |
| M7 letter 52.41 / 53 px beside 26.4 px lines | 2 / 3 short lines, third line at 52.8 | 2 / 3 short lines, third line at 52.78 | counts same, **positions different** |
| M8 auto width, margin-left 0, 10, 30 (and 70) | x = max(margin, float edge), takes the room | x 50, 50, 50, 70; widths 150, 150, 150, 130 | same |
| M8 declared width fits / misses by 1 | stays / goes below | 150 stays at x 50; 151 goes to y 40 | same |
| M8 declared width with a large left margin | (R5: "must fit") | the margin is ignored in the fit test: width 150 with margin-left 60 stays at x 60 and overflows by 10 | same as `walk.py`; R5 should say it |
| M8 right margin, float on the right | not stated | auto width = min(float edge, host width − margin-right) − x: margin 30 gives 150, margin 70 gives 130 | **missing from R5** |
| M8 auto width, room below 1 px (0.5 and 0) | goes below the float (needs at least 1 px) | stays beside, 0.5 or 0 px wide, with or without text | **different** |
| M8 word wider than the room (hidden, flow-root) | takes the room, box stays | 150 wide beside the float, word overflows | same |
| M9 padded block with background beside a float | background full width, lines short | box 300 wide, lines 12..228 short of a 60 px float, full after it; float is painted on top | same |

## What the rules should say instead

1. **R4, overlap slack.** Snap float edges and line tops down to 1/64 px and call them overlapping when the overlap is greater than 0 (in code: a slack smaller than 1/64, for example 1/128), because Chrome already shortens a line at an overlap of exactly 1/64.
2. **R4, line positions.** Line `n` should start at `n × floor(lineHeight × 64) / 64`, because Chrome lays a 26.4 line out as 26.390625 (31.2 as 31.1875, 24.8 as 24.796875).
3. **R4, a consequence of 2.** A float that ends exactly two nominal lines down (52.8) does shorten the third line in Chrome (the line starts at 52.78125, the float ends at 52.796875), so the calculator must snap both numbers before comparing.
4. **R5, right margin.** An auto-width formatting context ends at the smaller of the float's edge and `host width − margin-right`; a right margin may lie under a right float.
5. **R5, fit of a declared width.** Only the border box must fit between the floats' edges; its own margins do not count, even when the box then overflows the host.
6. **R5, the 1 px minimum.** Chrome has no such minimum for `overflow: hidden`; keep it only as a deliberate deviation and say so.

## Effect on the worked numbers of section 8

Every short/full decision and line count in section 8 holds. These values differ by more than the 0.01 tolerance:

| place | design | Chrome |
|---|---:|---:|
| A: `h1` height, photo y, list y | 62.4, 70.4, 239.9 | 62.38, 70.38, 239.88 |
| B: paragraph height, second piece top, heading top (from B) | 211.2, B+20+158.4, B+262.4 | 211.13, B+20+158.34, B+262.31 |
| B: first letter short-line x, third line top | 61.963, 52.8 | 61.95, 52.78 |
| News: float margin box | 163.96 × 155.953 | 163.95 × 155.91 |

Snapping every input length and line height down to 1/64 removes most of this. The vectors were not bent: a calculator without snapping will fail them at tolerance 0.01.

The one height seen that did not snap downwards: `line-height: 26.4px` written as a length (not used in the vectors) gave 26.40625.

## M10, recorded only (`raw.json`, `m10-markers.png`)

- **Markers, left float 60 x 30, `ul` with padding 20:** the `li` boxes stay full width at x 20; lines beside the float start at 60, and their markers move with them, drawn just left of the text over the float. The third item (below the float) is at x 20 as usual.
- **Justify, right float 60 wide:** short lines are stretched to the room (ink ends at 140), including the last line of the short piece. The full-width last line happened to be exactly 200, so it shows nothing about the final line.
- **Right to left:** left float: short lines occupy 70..200; right float: 10..140. Both keep to the float edge and align right.
- **Tables, left float 60 x 30:** an auto-width table stands beside the float (x 60, width 70); a following `width: 100%` table goes below it (y 30, width 200).

## Not measured

- The box of `::first-letter` itself: a script cannot read it. In `example-B-blog-first-letter` the lines are measured, the float's bottom (52.41) comes from the CSS.
- Example pages use system fonts, so their line strings cannot be reproduced by a 10 px per letter unit test; feed line counts and compare piece positions and widths.

## Files

`vectors.json`, `MEASURED.md`, `measure.mjs`, `pages/` (one page per vector, plus four `example-*.html` with `pages/support/`), `raw.json`, `m10-markers.png`.
