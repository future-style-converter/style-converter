TREE: $LAB/trees/L20-web

# Wave 58 lane L20-web — web runtime and web harness

Nine units, one commit each on `wave58/L20-web`. No converter, extractor or native
code changed. Nearly all of it corrects pictures that already pass; one failing
cell is expected to pass (U7).

How the carriers were found: every one of the 1435 documents of wave57-final was
rendered to markup at each commit and compared with the commit before. U5, U6, U8
and U9 work on the laid-out page, so their lists come from a census of the wire.

## Checks
- `npx vitest run runtimes/web apps/web-harness`: 165 files, 1895 tests pass; tsc
  is clean for both. `node --test tools/titan/wpt-white-canvas.test.mjs`: 21 pass.
- webprobe.sh over 68 tests, all commits in (before the last small U5 fix for a
  line that ends in `<br>`; the 38 clamp and discard pictures were rendered again
  after it and are the same). Scores, wave 57 to now:
  direction-upright-002 0.8983 FAIL to 0.9519 PASS (thin: the limit is 0.95);
  direction-upright-001 0.9824 to 0.9999; appearance-auto-details-list-item 0.9674
  to 1; calc-size-grid-repeat 0.9759 to 1; position-absolute-fit-content 0.9557 to
  0.999; block-max-height-004 0.9971 to 0.9995; counter-list-item 0.9975 to 1; both
  inline-child-with-*filter 0.9956 to 1; every changed block-ellipsis and
  discard-multicol 0.9999 or 1; s-11-1-1b-002 0.9889 to 0.9885, still PASS
  (black square, no red; see Corrections).
  No passing test of the 68 fails now.
- Pictures looked at beside their references: all 13 of U1, all of
  U2 to U4, the 13 changed clamp pictures, discard 001, 002 and 004, both
  direction-upright, ch-units-vrl-001, and a padded closest-corner circle.

## U1-wire-objects (A1.2, A15.5, A13.18; 2f8955e4)
- Wrong: values that arrive as an object with only a tag, or as a list of
  keywords, came out of the web extractors as nothing, without a word.
- Changed: new `core/types/WireObjectCss.ts`; `_phase10_shared.ts:keywordOrRaw`;
  `core/types/ColorValue.ts:cssWideColor` (color: unset, inherit, initial). Also
  read now: caption-side, overflow-clip-margin, `repeat(auto-fill)`, subgrid and
  auto templates, `max-height: fit-content`, svg paint and dashes, scroll-snap,
  overscroll-behavior, scrollbar colour and gutter, touch-action, cursor url,
  list-style-image, container, a calc line height.
- Proof: a census of distinct corpus values the runtime drops went from 99 to 3
  background colours (initial and unset, the same as nothing) plus the counters
  (written into the text upstream). `WireObjectCss.test.ts`: 33 pass; most fail
  with the extractors put back.
- Pin changed: `tests/color/ColorInitial.test.ts`, "leaves `inherit` out" is now
  "emits `inherit`": a link or a control has a browser colour to beat.
- Right now: calc-size-grid-repeat, position-absolute-fit-content,
  accent-color-parent-currentcolor, inline-child-with-filter and
  -with-composited-filter.
- Also right now: CSS2/css21-errata/s-11-1-1b-001, -008 and -009. They passed
  with a red strip above the black square; the strip is gone (Corrections 1).
- Risk: s-11-1-1b-002 loses 0.0004. Its square stands 44 px above the reference
  (34 before): the reference page has a 60 px margin the test page has not.
  Chrome puts the square of the original page at the same place as ours.

## U2-summary-text (A13.24; 315139af)
- Wrong: the harness wrapped a summary's text in a block, a second line under the
  triangle; and Chrome 155 drops the bullet of an li with `appearance: auto`.
- Changed: `ComponentRenderer.tsx:renderEmptyContent`;
  `engine/appearance/InertAppearance.ts`.
- Proof: `ComponentRenderer.listItemText.test.tsx`, both fail without the fix.
- Right now: css-ui/appearance-auto-details-list-item. Unchanged:
  appearance-auto-001, display-contents-details-001.

## U3-reversed-start (A8.7; aa11cab5)
- Wrong: HTML numbers `<ol reversed>` from the item count; css-lists-3 starts it
  so that the first item with a value gets that value.
- Changed: `renderer/ReversedListStart.ts` writes `start`.
- Proof: `ReversedListStart.test.ts`; the renderer test fails without the wiring.
- Right now: css-lists/counter-list-item (32 31, was 6 5).

## U4-no-placeholder-picture (A2.16; 6e1b6e0f)
- Wrong: the harness put its grey test picture into an image without a source.
- Changed: `ComponentRenderer.tsx:resolveImageSource`, only under `?wpt=1`.
- Pin changed: `ComponentRenderer.replacedSrc.test.tsx`, "a source-less <img>
  still gets the deterministic placeholder" is now "stays without a source". It
  fails without the fix.
- Right now: css-break/block-max-height-004 (salmon, no grey disc). The reference
  also has Chrome's broken-image icon, which ours does not.

## U5-line-clamp-end (A9.6, A9.7; cecaa7da)
- Wrong: Chrome has only `-webkit-line-clamp`. It cuts the last line at any
  letter, sets its ellipsis behind hanging spaces, and needs `overflow: hidden`,
  which also cuts wide words at the side.
- Changed: `typography/ClampLines.ts` reads the line boxes and asks the browser
  for the soft wrap opportunities; `ClampCut.ts` picks the cut and writes it;
  `LineClampPlacement.ts` decides and hands the box back to React as it was. It
  steps in only where the browser's marker is wrong. `LineClampApplier.ts` cuts a
  clamp without a marker below its last line only. One place chooses an element's
  ref: `renderer/MeasuredPasses.ts`.
- Proof: `LineClampPlacement.test.tsx` (texts of 001, 013, 027, 029); five tests
  fail without the applier and the wiring, one more without the <br> rule. All 34 line-clamp pictures rendered:
  13 changed, each now like its reference; no pixel of the others moved by more
  than 16 of 255.
- Pins changed in `TextDecoration.test.ts`: "line-clamp auto resolves the count
  from a max-height in lh", "line-clamp 4 no-ellipsis clamps by geometry, never
  the trio", "line-clamp 4 with an empty string marker behaves like no-ellipsis".
  They held `overflow: hidden`.
- Limits, each with a console.warn: vertical and right-to-left boxes and
  right-to-left text keep the browser's clamp.
- Not fixed: block-ellipsis-015.tentative wants no break at a `<wbr>` under
  `white-space: pre`; Chrome breaks there.

## U6-discard-text (A9.15 and the ContinueDiscard line of 58.40; fb6e6634)
- Wrong: `continue: discard` hid element children only; a bare line stayed
  painted beside the box.
- Changed: `regions/ContinueDiscard.ts:discardOverflowText`, with the
  `block-ellipsis` marker on the last line that stays.
- Proof: two new tests in `ContinueDiscard.test.tsx` fail without the fix. The
  test "reports text left in an overflow column" became "says so when the box is
  still wider than itself", because the text goes now.
- Right now: discard-multicol-001 and -002. Unchanged: -003, -004.

## U7-upright-direction (A15.10; b9af85a8)
- Wrong: `text-orientation: upright` makes the used direction ltr and every
  character strong left-to-right (css-writing-modes-3 5.1). Chrome does neither.
- Changed: `typography/UprightDirection.ts`, the inherited values handed down by
  `NodeRenderer`.
- Proof: `UprightDirection.test.ts`, two tests fail without the wiring.
- Right now: direction-upright-001. direction-upright-002 has every box in the
  right order; what is left is `A <span>B</span>` in a flex container, merged
  into one text by the extractor. ch-units-vrl-001 to -008: unchanged.

## U8-measured-corner (clip path line of 58.40; 60861237)
- Wrong: `circle(closest-corner)` was resolved only for a box with plain px sizes.
- Changed: `effects/clip/ClipCornerMeasured.ts` reads the laid-out reference box.
  Adding padding to the declared size would be a guess: the wire does not say
  which `box-sizing` the page has.
- Proof: `ClipCornerMeasured.test.tsx`; the renderer test fails without the
  wiring. clip-path-circle-closest-corner with 90 px of its size moved into
  padding gives the same picture to the pixel. No corpus test needs it today.

## U9-inherited-3d-colour (ThreeDCurrentColor line of 58.40; aae3d42a)
- Wrong: Chrome paints 3D borders grey for `currentColor`; only an element's own
  colour was put in its place.
- Changed: `borders/ThreeDCurrentColor.ts:threeDColorRef` reads the computed one.
- Proof: a new test in `ThreeDCurrentColor.test.ts` fails without the wiring; it
  replaces "reports, and keeps the keyword, when the colour is only inherited".
  border-color-currentcolor with its colour moved to a parent gives the same
  picture to the pixel. No corpus test needs it today.
- Limit: a colour changed later by a hover rule on a parent is not followed.

## Dropped
- A16.3, backdrop-filter-nested-border-radius-clip, -3 and -4: Chrome 155 shows
  the same square corners on the original pages. A browser fault.
- css-color/at-color-profile-001: Chrome has no `@color-profile`.
- Two lines of "Web and extractor" are extractor code and were left alone:
  `sampleKeyframesAnimation` with `animation-timeline`, and
  `table-row-inherit-bake.mjs` with a `font` shorthand. A search of the test
  sources found no corpus test for either.

## Fixture baselines that may move
Not touched: typography line-clamp and line-height; the longtail suites for
scrolling, container, lists, svg and regions; grid templates; table caption-side;
clip-path with corner keywords. The visual pipeline was not run.

## For the next wave
- Extractor: keep `A <span>B</span>` apart in a flex container
  (direction-upright-002). `border: inherit` loses widths and styles in the
  converter (CSS2/cascade/inherit-computed-001, the black bar).

## Corrections
All in the commit of their unit; the branch was rebuilt, so the hashes are new.
1. U1, red strip in s-11-1-1b-002: confirmed. Chrome does show it on the original
   page (looked at: black 50 to 75, red 75 to 80), because it clips a table
   together with its caption. CSS 2.1 clips the table box only. New
   `engine/table/TableCaptionClip.ts`: after layout, when cell content sticks out
   of the table box towards a caption, the rows get a `clip-path` at that edge.
   So caption-side stays, for tables that clip too. The same fault, with the
   caption above, painted red in -001, -008 and -009; all red pixels are gone (100
   to 0 in each). Six corpus tables clip; the other two have no caption and stay.
   `TableCaptionClip.test.tsx`: 3 of 4 fail without the wiring.
   Limits: a vertical or transformed table, and rows with their own clip-path, are
   left to the browser with a console.warn. Text lines that overflow without a box
   of their own are not looked at. The clip makes the rows a stacking context.
2. U1, `container: none / size`: confirmed. `containerCss` writes `none / size`,
   `none / inline-size`, `none / normal` when the name is absent. Three test rows,
   all fail without the fix. No corpus test has the property.
3. U5, box type under a clamp without a marker: confirmed. New
   `LineClampApplier.ts:clampedBoxStyle`, called by NodeRenderer, where the element
   is known: a plain block gets `flow-root`, a list item `flow-root list-item`;
   every other box keeps its type and the old `overflow: hidden`. Eight test rows,
   7 fail without the wiring. All corpus carriers are plain blocks.
- Picture lab (webprobe.sh) over 20 tests, all PASS: s-11-1-1b-001, -007, -008,
  -009 at 1, -002 at 0.9885, caption-relative-positioning 0.999 (same pixels as wave 57),
  block-ellipsis-001, -013, -023, -024, -029 at 1, -007 and -009 0.9934 and
  line-clamp-001 to -007 at 1 (both groups: same pixels as wave 57). Looked at: 001, 002,
  block-ellipsis-023 and the caption test beside their references.
- The other U1 pictures were not rendered again: no code of theirs changed.
- `LabelChrome.raster.test.tsx` failed once in one full run on the busy host and
  passed in the full run before it and in the two runs alone after it.

STATUS: COMPLETE
