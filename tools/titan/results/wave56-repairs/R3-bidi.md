TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/R3-bidi

# Repair R3 — boundary-shaping-009, words colliding on Android (lines 2 and 4)

Result: NO code change, no commit. Keep L5 U3-inline-margin (3bf1b1a5).

## Why the gap disappeared
- The document lost nothing. In lines 2 and 4 of the wave56-probe document `عليكم` is the box 100.31–165.42 and
  `السلام` starts at 175.42 (line 4: 100.11–166.78, then 176.78). That is the reference's 10px, once.
- The Android runtime drops nothing. It draws each word at the stated `left`.
- The cause is the glyph width. The boxes are measured with Chromium's Arabic font; Android's own Arabic font is wider.
  `عليكم` paints x116–195 on Android, against x116–182 in the reference, so it runs about 14px past its 65px box
  (which ends at x181) and covers the 10px gap.
- Lines 1 and 3 have the same boxes (gap from padding instead of margin) and ALREADY collided in wave56-open; the wave
  did not change a pixel of them. In wave56-probe Android line 2 is pixel-identical to line 1, and line 4 to line 3, as
  in the reference, where lines 1–4 are all identical.
- So the earlier gap in lines 2 and 4 was an accident: U3's defect (margin counted twice, 20px) hid the wide font. It
  also put `السلام` 9px too far right (ink from x202; reference x193; now x192).

## Scores (re-computed with inject-wpt-block's diffWebVsRef, against the frozen reference)
| | wave56-open | wave56-probe |
|---|---|---|
| android | .7531 fail | .7645 fail |
| ios | .8919 fail | .9086 fail |
| web | .9482 fail | .9726 pass |

Removing U3 would lose the web pass and lower all three.

## What was considered and not done
1. Let an over-wide right-to-left word spill to the left (CSS Text 3 section 6.1: overflow goes past the END edge). The bake
   states `direction: ltr` on words made only of Arabic letters, so today they correctly spill right. Needs two changes:
   the bake must state `rtl` for such words, and Compose must place the overflow on the left (I expect it does not
   today; read from how Compose sizes unwrapped text, not run).
   - A mock-up from Android's own glyphs shows the gap back in lines 1–4, but the score does not improve (.7618, against
     .7732 for the same mock-up in today's positions; the mock-up itself reads about .009 high). Still failing.
   - Reach of the bake half: 9 documents have such words. Besides this one: css3-counter-styles-101 and -102, bidi-lines-001 and
     -002, empty-span-001, hyphenate-character-005, bidi-plaintext-br-001, dir-selector-change-004. Nearly all their
     cells pass. `runProperties` in bidi-bake.mjs records that `rtl` on such words moves web pixels in bidi-lines-001.
   - Not small, not safe without a device run, wins no cell. Left for a wave of its own.
2. Squeeze a word into its measured box. CSS does not ask for that. Not done.

## Web lines 5 to 8 (joined letters) — a different cause, not repaired
- The reference joins the red and black words because no margin or padding falls between them. The bake writes each word as its own
  positioned box, so the letters at the border take their unjoined forms on every runtime.
- Older than the wave: web lines 5–8 are untouched by it (only lines 2 and 4 changed between the runs). The web pass
  comes from the right gap in lines 2 and 4; the reviewer's DEGENERATE label for lines 5–8 is fair.
- The cheap trick, a zero-width joiner (U+200D) at the border of both words, was tried in headless Chromium with this
  font: the letters stay unjoined. A real repair must keep both words in one shaped text with two colours.

## Evidence
- Pictures opened: reference, android before/after, ios after, web after, side by side; ink columns and per-line pixel
  differences measured for all seven.
- `node --test tools/titan/bidi-spent-margin.test.mjs`: 4/4. Its second test already pins the 10px gap on this
  document's recorded browser walk, so no test was added.
- Nothing changed, so no passing cell can move; R3-bidi.carriers.json is empty.

## For the next wave
- Android boundary-shaping-009 cannot pass by placement: the letter shapes and widths are another font's.

STATUS: COMPLETE
