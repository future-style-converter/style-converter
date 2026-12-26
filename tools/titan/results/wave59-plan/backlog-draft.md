# Draft of the queue for wave 60

Written before the closing run of wave 59. It is a draft for `docs/BACKLOG.md`,
not a part of it. Three parts: what became of the wave-59 queue, the new queue,
and the lessons of the wave.

Places marked [FINAL] wait for a number of the closing run. Cells are those of
`wave58-final` until then. "Trial drawing" means the joined tree drawn before
the closing run: web in a hidden browser, the SwiftUI runtime in the Mac replay
(not the simulator), the Compose runtime on a private emulator. Its scores are
no gate scores, and no committed file holds them; the closing run replaces them.
The judgements by eye are in `tools/titan/results/wave59-gate/looks/`.

The code of the wave is on the branch `wave59/join`, read at 6fb3367b5. The
pictures were judged at a3bf8ea05, before the five late repairs. Three more
repairs were being written when this draft was made (60.1, 60.2 and
60.4). [FINAL: did they land?]

## 1. The wave-59 queue, item by item

The queue of wave 59 runs from 59.1 to 59.61, with 59.23b. There is no item
59.62 in `docs/BACKLOG.md`.

"Done" means: the lane note says so, the check of the lane agrees, and the
picture was judged right. Where the picture was judged ALMOST or WRONG the item
is "partly done". Items without a scored page have no picture in the looks; for
them the proof is the check of the lane, and it says so.

Keys for the proof:

- Note 1 to 9: the lane notes.
  1 `tools/titan/results/wave59-columns-anchor/_note.md`,
  2 `tools/titan/results/wave59-columns-break/_note.md`,
  3 `tools/titan/results/wave59-inline-boxes/_note.md`,
  4 `tools/titan/results/wave59-backdrop-3d/_note.md`,
  5 `tools/titan/results/wave59-vertical/_note.md`,
  6 `tools/titan/results/wave59-page-reader/_note.md`,
  7 `tools/titan/results/wave59-lines-lists/_note.md`,
  8 `tools/titan/results/wave59-floats-grid-tables/_note.md`,
  9 `tools/titan/results/wave59-real-documents/_note.md`.
- Check 1 to 9: the reports
  `tools/titan/results/wave59-gate/checks/report-L1-columns-anchor.md` to
  `tools/titan/results/wave59-gate/checks/report-L9-real-documents.md`.
- Look iOS: `tools/titan/results/wave59-gate/looks/ios-mac-replay.json`. Look
  Android: `tools/titan/results/wave59-gate/looks/android-emulator.json`. There
  is no such file for web. Twelve web pages changed; their proof is the lane
  note and the trial drawing.

| Old | State | What is left, and the proof |
|---|---|---|
| 59.1 | done | Note 6 U1; looks: right on both natives. |
| 59.2 | done for closed boxes | Summaries in right-to-left or vertical text and open boxes: 60.17. Note 6 U3, fix-1, fix-2; looks: right, on iOS one page ALMOST for a grey bullet, which is most likely the replay (60.41). |
| 59.3 | done | Note 6 U8; looks: right on both. |
| 59.4 | partly | The order of the boxes is right. The yellow strip stays, 50 px instead of 75: 60.49. Note 6 U4; looks: ALMOST on both. |
| 59.5 | done | Two inline-blocks on one line, and empty ones with paint, margin or right-to-left text: 60.31. Note 7 U3; looks: right on both. |
| 59.6 | done | Note 4 U1; looks: right on both. |
| 59.7 | done | A box under the perspective of its parent still turns its backdrop: 60.35. Note 4 U1; looks: right on both. |
| 59.8 | done | The rule differs from Chrome's in 46 of 634 cases: 60.44. A hyphen of the author: 60.11. Note 7 U1; look iOS: right. |
| 59.9 | done | Note 7 U5; look iOS: right. |
| 59.10 | partly | The gap at the end of an item is gone and the lines break right. A gap inside the marker and the digits on web are left: 60.39, 60.18. Note 7 U4; looks: ALMOST on both. |
| 59.11 | done in the picture | Rows go into columns as in Chrome. Both cells still fail by the letter shapes: 60.43. Note 2 U2; looks: right on both. |
| 59.12 | done for its page | Other grids of this kind: 60.14. Note 8 U6 and "After the check"; looks: right on both. |
| 59.13 | done | Note 3 U1; looks: right on both. |
| 59.14 | done | Note 8 U1; looks: right on both. |
| 59.15 | done on web | The natives draw no icon for a broken image: 60.37. Note 6 U13. |
| 59.16 | done on web | The natives have the same fault in vertical text: 60.28. Note 6 U5. |
| 59.17 | partly | The slanted word is right on all three. The 3 px on Android and a bold word beside a `<br>`: 60.40, 60.21. Note 6 U12; looks: ALMOST on both for the lines, not for the word. |
| 59.18 | done | Note 8 U3; look Android: right. |
| 59.19 | done in a box of one line | Wrapping and reversed boxes: 60.19. No scored page. Note 8 U2; check 8. |
| 59.20 | not taken | 60.21. Only the strips of `<code>` and `<mark>` came, with another item (note 3). |
| 59.21 | not taken | 60.22. |
| 59.22 | partly | Done: `background-position` with three or four values, and round corners of an inset shadow on Android. The rest: 60.23. No scored page. Note 9 U1 and U4; check 9. |
| 59.23 | partly | Done: a float in right-to-left text, and the radius of single corners in Android's inset shadow. The rest: 60.24. No scored page. Note 9 U11 and U4; check 9. |
| 59.23b | partly | Done: long text in a collapsed table on iOS, the `nowrap` heading, `text-wrap` above a table, the shadow of a box of zero height, `pre-line` on the body. The rest: 60.25. No scored page. Note 9 U2, U3, U4, U7; check 9. |
| 59.24 | partly | All listed pages are right except two: css-anchor-position/anchor-position-multicol-004 (the reference wraps, 60.50) and css-break/block-max-height-004 (60.37). What the planner refuses: 60.27. Notes 1 and 2; looks. |
| 59.25 | partly | disclosure-styles passes on Android by .0008 in the trial and has small faults (60.38). direction-upright-001 is ALMOST, -002 is WRONG (60.28). Note 5; looks. |
| 59.26 | partly | Three of its four pages are right. filter-effects/backdrop-filter-inline-positioning is WRONG on both: 60.29. Notes 3 and 4; looks. |
| 59.27 | partly | The lines on iOS are right. Android's block-ellipsis-030 and the clamp on web: 60.40. Note 7 U6; look iOS. |
| 59.28 | first piece done | The box now holds its floats; the page is right on both natives. The rest: 60.33. Note 8 U4; looks: right on both. |
| 59.29 | done | Limits: 60.35. Note 4 U3 and the repairs; looks: right on both. |
| 59.30 | partly | display-contents-before-after-003 is right (iOS ALMOST by the font). The vertical member and the refused alignments: 60.31. Note 6 U6; looks. |
| 59.31 | partly | iOS is right. Android fails by the font and has one real fault: 60.34. Note 6 U2; looks: right on iOS, ALMOST on Android. |
| 59.32 | done | Note 8 U1; looks: right on both. |
| 59.33 | not taken | 60.20. |
| 59.34 | first point done | Rows share their columns on Android. The rest: 60.32. No scored page. Note 8 U8; check 8. |
| 59.35 | mostly done | 60.36. No scored page. Note 8 U7; check 8. |
| 59.36 | done | A wrapping column in general: 60.2, 60.3. Note 6 U7, U11, fix-5; looks: right on both, web equal to the reference in the trial. |
| 59.37 | done | The written form `inset` with a side of its own is refused: 60.16. Note 6 U10; looks: right on both. |
| 59.38 | code done, not proven | The ledger lines wait for the fixture run: 60.42. Note 9 U4, U8, U9, U10. [FINAL] |
| 59.39 | done | Note 8 U5; look iOS: right. |
| 59.40 | done | Three cells are measured for the first time. Note 6 U9; looks: right on both. |
| 59.41 | done | Note 7 U2; looks: right on both. |
| 59.42 | partly | Both cells pass in the trial and the lines stand right. Tints and single pixels: 60.40. Note 7 U6, U7, U9, U10; looks: ALMOST on both. |
| 59.43 | partly | hanging-punctuation-block-bound-001 on Android is right. clip-path-borderBox-1e is no fault (Chrome has the same tint). The rest: 60.40. Note 7 U8; look Android. |
| 59.44 | not taken, wall | 60.43. One cell, css-pseudo/first-line-line-height-001 iOS, came right with 59.42 (look iOS). |
| 59.45 | not taken, wall | 60.44. Its iOS half was 59.8. |
| 59.46 | not taken, wall | 60.45. |
| 59.47 | not taken, wall | 60.46. |
| 59.48 | not taken, accepted | 60.47. |
| 59.49 | not taken, owner | 60.48. |
| 59.50 | not taken, owner | 60.49. |
| 59.51 | not taken, owner | 60.50. |
| 59.52 | not taken, owner | 60.51. |
| 59.53 | not taken, owner | 60.52. |
| 59.54 | not taken, owner | 60.53. |
| 59.55 | not taken, owner | 60.54. |
| 59.56 | not taken, owner | 60.55. |
| 59.57 | not taken | 60.56. |
| 59.58 | ring-fenced | 60.57. |
| 59.59 | not taken | 60.58. |
| 59.60 | partly | One queue and a memory guard replace two of its points. The rest: 60.60. |
| 59.61 | not taken | 60.61. |

Failing cells: 110 in `wave58-final`. The trial drawing brings 23 of them over
the pass line: 11 on iOS, 11 on Android, 1 on web. All three:
css-flexbox/align-self-016. Both natives: CSS2/abspos/between-float-and-text,
css-anchor-position/anchor-position-multicol-002,
css-text/hanging-punctuation/hanging-punctuation-inline-bound-001,
css-text-decor/text-decoration-color,
filter-effects/backdrop-filter-backdrop-root-clip-path-2. iOS:
css-anchor-position/anchor-position-grid-001 and anchor-position-multicol-007,
css-break/block-in-inline-011, css-pseudo/first-line-line-height-001,
css-text/boundary-shaping/boundary-shaping-009. Android:
css-break/block-end-aligned-abspos-with-overflow and block-max-height-004,
css-text/hanging-punctuation/hanging-punctuation-block-bound-001,
css-values/calc-height-table-1, disclosure-styles. The other 87 failing cells
have an item in part 2. The plan forecast 15
(`tools/titan/results/wave59-plan/mine-predictions.json`). No cell fell under
the line in the trial. [FINAL: gained, lost, newly measured.]

## 2. Ranked queue for wave 60

These items come from the lane notes of wave 59, its check reports, the look at
every changed picture, the check that drew the repairs, and what is left of the
queue for wave 59. One item per cause. "Merged" names the old items.

P, f and the scores behind the pages are those of `wave58-final`. [FINAL: put in
the cells of the closing run.] Other scores say where they come from. The counts
of cells are upper limits, and they count what still fails or is still wrong in
the trial drawing. "Read, not run" means that nobody tried the fix. "Both
natives" means iOS and Android. HTML in backticks is a repro. Those of 60.1,
60.2 and 60.4 were drawn beside Chrome by the check. The others were
written out from the notes for this queue and not drawn again: draw them first.

Order: small repairs with a known cause, larger themes, what is not traced or
only half, walls, then faults that are not ours, then tools and tests.

### A. Small, cause known

60.1. **Android: a group made by `opacity` alone gives its child no backdrop
filter** (no scored cell) [FINAL: repair under way when this was written]
- Wrong: a child with `backdrop-filter` in such a group shows no filter at all.
- Repro:
  `<div style="position:absolute;width:100px;height:60px;opacity:.8"><div style="position:absolute;width:50px;height:30px;background:yellow"></div><div style="position:absolute;left:25px;top:15px;width:60px;height:40px;backdrop-filter:invert(1);border:1px solid #000"></div></div>`
  on a pink box. Filtered pixels: Chrome 336, iOS 336, Android 0. Before wave 59
  Android had 336 with the opacity applied twice. With a transform on the group
  it works.
- Cause: a repair of this wave (4816a4cfc) took the double opacity away and the
  filtered patch with it. Files: `effects/backdrop/BackdropRoot.kt`,
  `effects/EffectsFacade.kt`, `color/ColorApplier.kt` of the Compose runtime.
- Tried: reading the repair called it right. Only a drawing showed the fault.
- Evidence: `tools/titan/results/wave59-backdrop-3d/_note.md`.

60.2. **A stretched item in a wrapping column is not as wide as its line**
(no scored cell) [FINAL: repair under way when this was written]
- Wrong: iOS always; Android when the line is wider than the box. The item gets
  the width of the box.
- Repro:
  `<div style="display:flex;flex-flow:column wrap;width:100px;height:100px"><div style="background:yellow"><div style="float:left;width:60px;height:20px"></div><div style="float:left;width:60px;height:20px"></div></div><div style="width:200px;height:20px;background:green"></div></div>`
  Chrome draws the yellow item 200 x 40, both natives 120 wide. In a box of 300
  x 60 iOS still draws 120, Chrome 300. An empty stretched item is not drawn on
  iOS.
- Cause: `layout/flexbox/ColumnWrapItemSize` (both twins) sizes the item before
  the line is known.
- Merged: old 59.36 (rest).
- Evidence: `tools/titan/results/wave59-page-reader/_note.md` (U11, fix-5).

60.3. **Android does not centre an item in a column-wrap line that is wider
than its box** (no scored cell)
- Wrong: with `align-items: center` the item stays at the start of the line.
- Repro: the page of 60.2 with `align-items: center` on the box and a width
  of 50 px on the first item.
- Cause: the place of the item is computed from the box, not from the line. Same
  family of files as 60.2; do it after that item.
- Tried: seen and left by the lane.
- Evidence: `tools/titan/results/wave59-page-reader/_note.md` ("After the
  check").

60.4. **An absolute child of an empty inline box** (no scored cell) [FINAL:
first half under repair when this was written]
- Wrong, Android: the child takes a line of its own. Repro:
  `<div style="background:yellow;width:150px;line-height:20px"><span style="padding:0 30px;border:1px solid red"><div style="position:absolute;width:20px;height:20px;background:green"></div></span></div>`
  The block is 40 px high, in Chrome 20.
- Wrong, both natives: with `top` and `left` on that child its place is counted
  from the block of the line and not from its containing block. It stands 30 px
  too low.
- Cause: `typography/inline/EmptyInlineBox` (both twins) asks whether the box
  holds anything in the flow, not who holds the absolute child.
- Evidence: `tools/titan/results/wave59-backdrop-3d/_note.md` (U2).

60.5. **A box in a justified paragraph stands 6 to 8 px left of its words**
(no scored cell)
- Wrong: on both natives the border or background of an inline box is drawn left
  of the words it belongs to, as soon as a stretched space stands before it on
  the line.
- Repro:
  `<p style="width:260px;text-align:justify">The quick brown fox jumps <span style="border:1px solid red;padding:0 4px">in a box</span> over the lazy dog while the band plays on.</p>`
- Cause, iOS: `runMeasurer` in `Renderer/ComponentRenderer.swift` measures the
  line without `justifiedGaps`, the widths that `JustifiedLines` adds to the
  spaces. Android: not traced.
- Fix: hand the gaps to the measurer. Read, not run.
- Evidence: `tools/titan/results/wave59-inline-boxes/_note.md`.

60.6. **`text-align`: what is left** (no scored cell; four pages declare it in
right-to-left text)
- `text-align: right` in `direction: rtl` goes to the left, and `left` to the
  right, on both natives. The words are read as "end" and "start":
  `typography/TypographyExtractor.kt` (line 478),
  `typography/TextStyleApplier.kt` (571),
  `typography/wrapping/TextAlignExtractor.swift` (18). Repro:
  `<p dir="rtl" style="width:200px;text-align:right">abc</p>`. Pages with the
  shape: css-text/bidi/empty-span-001,
  css-text/hyphens/hyphenate-character-005, the counter-suffix pages,
  dir-selector-change-004. They were not seen wrong; look at them before and
  after.
- `text-align-last: center` is ignored on both natives, `text-align-last:
  justify` on Android.
- iOS: in a justified right-to-left paragraph the full stop stands on the wrong
  side when the text is not baked.
- Evidence: `tools/titan/results/wave59-real-documents/_note.md` ("Not done, for
  the next wave").

60.7. **`<bdo>` with plain text does nothing on the natives** (no scored cell)
- Wrong: `<bdo dir="rtl">abc def</bdo>` reads "abc def" on both natives, "fed
  cba" in Chrome. In horizontal and in vertical text.
- Cause: the page reader writes `Direction` and the tag, but not the override.
  `UprightSpans.resolve` (both twins) returns early for a box of plain text. An
  rtl `<bdo>` in a vertical line is only logged.
- Fix: write the override characters into the text in the page reader, as it
  does for `unicode-bidi: bidi-override`. Read, not run.
- Evidence: `tools/titan/results/wave59-vertical/_note.md`,
  `tools/titan/results/wave59-gate/checks/report-L5-vertical.md`.

60.8. **`<code>` without a box is drawn as body text** (no scored cell; four
pages of the corpus)
- Wrong: in `<p>Plain <code>code</code> here.</p>` the word has the face and the
  size of the paragraph, on all three runtimes. Headings too. With a background,
  a border or padding it is right since wave 59.
- Cause: `tools/titan/phrase-styles.mjs` folds the element into the text, and
  `meta.textStyles` has no place for a font face.
- Fix: a face in `meta.textStyles`, or keep the element as a child. The first
  needs the schema, the spec and a golden. `<kbd>`, `<samp>` and `<tt>` are the
  same.
- Evidence: `tools/titan/results/wave59-inline-boxes/_note.md`.

60.9. **The font size of `<code>`: `calc()` and keywords** (no scored cell)
- Wrong: a monospaced element is made smaller although its size is absolute.
  `<code>` in a paragraph with `font-size: calc(1em + 8px)` is 19.5 px, in
  Chrome 24. In a paragraph with `font-size: large` Chrome keeps the full size
  of the line; the natives count it as relative.
- Cause: `typography/FontSizeOrigin` (both twins) knows lengths only. `calc()`
  and keywords count as relative. The header of the file says so.
- Also not proven: `5vw` on iOS, the list of the grandparent on Android, and
  `<b><b>` inside weight 300, which gives 400 (CSS: 700).
- Tried: `rlh` was wrong too and is repaired (988d02b1c).
- Evidence: `tools/titan/results/wave59-inline-boxes/_note.md`.

60.10. **`text-indent` on the body** (no scored cell)
- Wrong: nothing is indented on any runtime. Repro:
  `<body style="text-indent:30px">First loose text.<div>A div.</div>Second loose text.<p>A paragraph.</p>`
  Chrome 155 indents the first text, the div and the paragraph, and not the
  second loose text.
- Cause: `tools/titan/root-text-flow.mjs` leaves the property off its list on
  purpose. On iOS `typography/spacing/TextIndentApplier.swift` moves every line
  of a text and not only the first, so a copy would push whole paragraphs. On
  Android the line behind a hard break is indented too.
- Fix: indent the first line only on both natives, then add the property to the
  list.
- Evidence: `tools/titan/results/wave59-real-documents/_note.md` (U2).

60.11. **iOS: a hyphen of the author starts a new line** (no scored cell)
- Wrong: `<p style="width:60px;hyphens:auto" lang="en">well-international</p>`
  Chrome writes "well-in / terna / tional". iOS breaks behind "well-" first.
- Cause: `typography/GreedyLineBreaker.swift` takes the break behind the written
  hyphen and does not try the points of the dictionary in the rest of the line.
- Evidence: `tools/titan/results/wave59-lines-lists/_note.md`.

60.12. **iOS: an `inline-flex` box takes the full width** (no scored cell)
- Wrong: the background of the box runs to the end of the line. Repro:
  `<div style="width:300px"><div style="display:inline-flex;background:yellow"><div style="width:50px;height:24px"></div></div></div>`
  Chrome draws 50 px. The items stand in the right places; only the box is too
  wide. The items of an `inline-grid` box do not fill their cell.
- Cause: not read further than that the box is laid out as a block.
- Evidence: `tools/titan/results/wave59-floats-grid-tables/_note.md` ("After the
  check").

60.13. **Android: an empty grid item has no background** (no scored cell)
- Wrong: `<div style="display:grid;grid-template-columns:50px 50px;grid-auto-rows:30px"><div style="background:teal"></div><div style="border:2px solid"></div></div>`
  The first item is not drawn, the second is as wide as its borders.
- Cause: `layout/grid/GridRenderer.kt` does not stretch an item without content
  over its cell. iOS has the repair since wave 59 (`GridStretchWidth.swift`),
  for empty items in px columns and in capture mode only. Items with content
  still hug it on iOS.
- Fix: the twin of the iOS repair, then both for all column kinds.
- Evidence: `tools/titan/results/wave59-floats-grid-tables/_note.md` (U5, "After
  the check").

60.14. **`repeat(auto-fill, …)` outside one case** (no scored cell)
- Wrong: `<div style="width:300px;display:grid;grid-template-columns:repeat(auto-fill,50px)">`
  Empty items cannot be seen; items with text stand in one column as narrow as
  the text. A `fit-content` box with `min-width: 100%`, or with a minimum and a
  maximum, is wrong too.
- Cause: `layout/grid/GridFewestRepeat` (both twins) knows a box as wide as its
  content with no minimum or a `min-width` in px. Everything else falls back to
  `layout/grid/GridRenderer.kt` and `layout/grid/CSSGridLayout.swift`, which do
  not count repetitions of fixed tracks.
- Fix: count the repetitions where the width of the grid is known, in the layout
  itself. Then the special file can go.
- Evidence: `tools/titan/results/wave59-gate/checks/report-L8-floats-grid-tables.md`.

60.15. **An absolute box in a box with a border that a column cuts** (no
scored cell)
- Wrong: the containing block has a border or padding at its start, and a column
  edge cuts it. Chrome counts `top` from the outer edge of the border, the
  planner from the edge of the padding.
- Repro:
  `<div style="columns:3;column-gap:0;column-fill:auto;width:270px;height:75px"><div style="height:100px"></div><div style="position:relative;border-top:10px solid"><div style="height:100px"></div><div style="position:absolute;top:0;width:20px;height:20px;background:green"></div></div></div>`
  Chrome puts the green box at y = 25 of the second column, the natives at 35.
- The same with an absolute box without insets behind a box that must not be
  cut.
- Cause: known, written in the headers of `columns/MulticolBoxFlow` and
  `columns/MulticolPlacedBoxes` (both twins). CSS 2.1 supports the natives,
  Chrome does otherwise; the reference is Chrome.
- Evidence: `tools/titan/results/wave59-columns-anchor/_note.md`,
  `tools/titan/results/wave59-columns-break/_note.md`.

60.16. **`inset` together with a side of its own is refused** (no scored cell)
- Wrong: both natives drop the place of a generated box such as
  `.a::before { inset: 0; left: 10px }`.
- Cause: the shorthand and the side both arrive, and the readers do not know
  which came last.
- Evidence: `tools/titan/results/wave59-page-reader/_note.md` (U10).

60.17. **The triangle of `<summary>`: what is left** (no scored cell)
- Right-to-left summary: no triangle on the natives; on web it stands left, in
  Chrome right. Vertical summary: none. An open box whose triangle is painted by
  the page is not drawn on the natives, and web shows open boxes closed.
- Repro: `<details dir="rtl"><summary>Title</summary>Text</details>` and
  `<details open><summary>Title</summary>Text</details>`.
- Cause: the page reader writes the triangle as a marker for a plain closed box
  only.
- Merged: old 59.2 (rest).
- Evidence: `tools/titan/results/wave59-page-reader/_note.md` (U3, fix-1,
  fix-2).

60.18. **Web: marker digits of one width, yes or no** (no failing cell;
a decision)
- `bakedMarkerPlan` in `runtimes/web/src/engine/lists/ListStyleTypeApplier.ts`
  could ask for digits of one width, as Chrome's own markers have. Measured by
  the lane on web: css-counter-styles/counter-style-at-rule/name-case-sensitivity
  .9928 to 1, but css3-counter-styles-008 of armenian .9981 to .9516, the
  negative setter pages 1 to .9954, the pad setter 1 to .9973, the range setter
  1 to .9999.
- The references differ: some use lists, some imitate them with plain text. So
  no rule is right for all pages. Decide once and write it down.
- Merged: old 59.10 (second half).
- Evidence: `tools/titan/results/wave59-lines-lists/_note.md` (U4).

60.19. **Flex boxes: small rests** (no scored cell)
- Automatic margins in wrapping boxes on both natives, and in `row-reverse` and
  `column-reverse` on Android. There both directions are ignored for items in
  the flow.
- Three items of 50 px with `flex: none` in a box of 100 px: Android draws the
  middle one 25 px wide. Items that should shrink do not, on either native.
- iOS: `max-width` with padding in a content box is too narrow. Android:
  `margin: auto` with `max-width` on a block; `display: table` around a flex
  line is 50 px too wide.
- Merged: old 59.19 (rest).
- Evidence: `tools/titan/results/wave59-floats-grid-tables/_note.md`.

60.20. **`calc-size(auto, min(size, 100px))` never reaches the natives** (2
passing cells with a wrong picture)
- Pages:
  `wave58-final css-values/calc-size/calc-size-flex-008.html ios P 0.9816`,
  `wave58-final css-values/calc-size/calc-size-flex-008.html android P 0.9808`.
- Cause: `reduceAffine` in `CalcSizeParser.kt` refuses every bracket, so the
  value goes out raw.
- Fix: a type for a cap or a floor on the wire, and both flex layouts must treat
  the main size as unknown while they make lines. A plain cap at 100 px would
  wrap the column into two lines, which is wrong; the lane of wave 58 dropped it
  for that. A new wire key needs the schema, the spec and a golden.
- Merged: old 59.33.
- Evidence: `tools/titan/results/wave58-converter/_note.md`,
  `tools/titan/results/wave58-ios-text-calc/_note.md`.

60.21. **Small limits of text, lines and lists, no page fails by them** (no
scored cell)
- `text-underline-position: left | right` in vertical text is not read
  (`DecorationLineRules`). The natives paint an underline over the letters,
  Chrome under them. The width of `-webkit-text-stroke` and the fill colour have
  no type on the wire and do not inherit.
- `HangingPunctuation.kt`: `first` over several lines is only logged. The third
  value of `hyphenate-limit-chars` and its inheritance. The Swift
  `ScriptRunSegmenter` cuts a word at a zero-width joiner.
- Compose: a paragraph in an inline host whose first child cannot be folded
  (`<bdo>`, `all`) takes the whole row, and the text behind it is lost.
- A page with any right-to-left text keeps the old folding of bold words, so a
  bold word beside a box stays regular there (`tools/titan/phrase-boxes.mjs`,
  `tools/titan/bidi-bake.mjs`). A bold word in a text with a `<br>` stays plain.
  `text-transform: uppercase` on the body makes bold loose words regular on the
  natives. iOS draws a span of weight 400 in a bold paragraph bold.
- `MemberSideSpace` and the strips on iOS work only for letters below U+0590.
- Two headings in a row on Android stand one row too high (`HeadingRootEnd.kt`).
  The exact font size of wave 59 holds for the label's own font only;
  `ScriptFallbackFonts`, `ListMarkerSymbol` and `UAWidgetView.swift` still
  round.
- Lists: a list item with a `display` of its own counts as 1
  (`OwnOutsideMarker`). `prefix` and `suffix` on a counter style that extends a
  bullet are not read (`extendedBulletSymbol` in
  `tools/titan/counter-style-bake.mjs`). A nested counter reset writes
  "1 / 13.1" where Chrome has "102 / 13.102". A decimal marker in wrapping text,
  long lists drifting on Android, and a vertical `<ul>` on iOS, whose padding
  lies across the lines, are open.
- `BeforeAsOwnText` does not see an inherited `visibility`. `&quot;` in a
  `url()` is read as it stands. `RoundedWidthLine.kt` keeps a text on one line
  that is 0.5 px too wide.
- Merged: old 59.20, 59.10 (old rest), 59.17 (rest).
- Evidence: `tools/titan/results/wave58-underlines/_note.md`,
  `tools/titan/results/wave58-inline-members/_note.md`,
  `tools/titan/results/wave58-markers/_note.md`,
  `tools/titan/results/wave59-lines-lists/_note.md`,
  `tools/titan/results/wave59-real-documents/_note.md`.

60.22. **Small limits of boxes, no page fails by them** (no scored cell)
- `PaddingBoxOrigin.kt` and `AbsposPaddingOrigin.kt` answer the same question.
  Check that nothing moves twice, then keep one. Neither takes percent or em
  paddings, two insets, or a parent that is absolute, fixed or sticky.
- `AbsposInsetStretch` (both twins): a `fit-content` box larger than its inset
  area grows past it; CSS cuts it to its content.
- A minimum height is read as a border-box size on both natives. A second copy
  of the `calc-size()` code in `SizingApplier.kt` does not know the aspect
  ratio.
- A painted button that holds text keeps the grey box of the browser
  (`UAButtonBox`). The children of a button are not centred. An
  `<input style="width:80px">` is drawn wider and runs under the button beside
  it on both natives.
- `contain: inline-size` on a grid works for one item of known height.
  `ColumnWrapFillWidth` assumes a space between inline boxes that touch.
- `composedRootHoistBand` does not say that the flow is vertical;
  `hoistAllowed` also runs outside capture mode and needs a fixture.
- On web a float box of the page level with a declared width keeps a wrapper as
  wide as its content.
- Merged: old 59.21.
- Evidence: `tools/titan/results/wave58-android-boxes/_note.md`,
  `tools/titan/results/wave58-page-lift/_note.md`,
  `tools/titan/results/wave58-form-controls/_note.md`,
  `tools/titan/results/wave59-real-documents/_note.md`.

60.23. **Small limits of borders, backgrounds and shapes, no page fails by
them** (no scored cell)
- The second entry of a `background-position` list is ignored on all three
  runtimes.
- Compose draws a background image under the border of a box that does not clip,
  and ignores origin, size, position and repeat with `background-blend-mode`. It
  paints an inset shadow over the content. A translucent border has dark
  corners.
- Rounded outlines with ridge, groove, inset or outset stay square on both
  natives. Dashed column and gap rules on Compose use 10 on, 10 off;
  `BlinkDashRhythm` has Chrome's numbers.
- Corner shapes: no inset shadow and no unequal sides on Compose, no `corner`
  shorthand, no clip-path reference box.
- The rows of a table get their clip on web only for a horizontal, untransformed
  table (`TableCaptionClip.ts`).
- Not in any scored page: a `none` component in the wide colour spaces, a
  fieldset border colour written as a longhand, `sampleKeyframesAnimation` with
  an `animation-timeline`, view transitions with `match-element`.
- Merged: old 59.22 (rest).
- Evidence: `tools/titan/results/wave58-corner-shape/_note.md`,
  `tools/titan/results/wave58-borders-clips/_note.md`,
  `tools/titan/results/wave58-web/_note.md`,
  `tools/titan/results/wave59-real-documents/_note.md`.

60.24. **Right-to-left boxes: what is left** (no scored cell)
- A plain `rotate()` may be mirrored: write one raster test first. The outsets
  of an iOS border image count leading and trailing.
- A relative flex item is painted under its static sibling. iOS does not move a
  sticky box that starts closer than its inset. An Android absolute box without
  insets starts at the right edge. `left` beside a logical inset gives two
  answers. Flow-relative corners do not turn in Android's outer shadow, in
  `ClipReferenceBox` and in the iOS `InsetBoxShape`.
- Merged: old 59.23 (rest).
- Evidence: `tools/titan/results/wave58-rtl-boxes/_note.md`,
  `tools/titan/results/wave58-bidi-fonts/_note.md`.

60.25. **Left by the reviews of wave 58** (no scored cell)
- iOS: a parent's `drop-shadow()` is painted over its child's own shadow.
- Compose: `BackgroundScrollArea.probe` asks each nested scroll box twice, so
  the cost doubles per level. `BorderPixelSnap` holds one screen scale per
  process, on both natives. A flex column with `overflow-y: auto` and a very
  large negative margin is measured without a limit. A margin in `em` is read as
  16 px for a hanging marker (`ValueExtractors.extractDp`).
- iOS `ColumnsConfig` does not know `column-height` without `column-count`. The
  call of `borderStaysOnTop` in `ComponentRenderer.swift` looks unused.
- Tests: `AbsposStaticRehome` has no Swift case for pseudo elements, a marker or
  text runs; the guard in `FloatClearance` has no test that fails without it.
- Merged: old 59.23b (rest).
- Evidence: `tools/titan/results/wave58-guards-layout/_note.md`,
  `tools/titan/results/wave58-guards-text/_note.md`,
  `tools/titan/results/wave58-guards-paint/_note.md`,
  `tools/titan/results/wave58-guards-tables-web/_note.md`.

### B. Larger work, largest themes first

60.26. **Text does not flow beside a float on the natives** (no failing cell;
every real page with a floated picture)
- Wrong: the text starts below the row of floats. In a browser the lines stand
  beside the float and get longer once it ends.
- Repro:
  `<div style="overflow:hidden;width:300px"><div style="float:left;width:60px;height:30px;background:blue"></div><div style="float:right;width:60px;height:30px;background:red"></div>Loose text that is long enough to need a second line and a third.</div>`
- Cause: no line of either native knows a float. `layout/FloatLooseText` (both
  twins) puts the text into a block below the row, on purpose, because that is
  the least wrong place.
- Fix: lines of different widths. Both natives break lines themselves in some
  paths (`GreedyLineBreaker.swift`), so a list of free widths per line is the
  natural first step. Start with one float and one paragraph.
- Smaller faults on the way: an iOS list item that starts with floats draws its
  marker beside the text; loose text in a flex or grid box with floated children
  stands before them on iOS; a column box with floats and text overlaps on iOS
  and puts the text first on Android; floats with a percent width, and rows
  where one float clears, keep two rows; a float that does not fit starts below
  the highest box. Two call sites of `FloatLooseText` have no test.
- Risk: high, all text is in reach. Draw the whole corpus.
- Evidence: `tools/titan/results/wave59-real-documents/_note.md` ("After the
  check").

60.27. **Columns: what the planner still refuses or gets wrong** (no failing
cell)
- What it is: since wave 59 both natives plan the pieces of boxes in columns
  before they draw (`columns/MulticolBoxFlow`, `MulticolBoxPass`,
  `MulticolBoxTree`, `MulticolPlacedBoxes`, `MulticolPlacedReader`). A shape it
  does not know is refused and takes the old path, which draws boxes whole. It
  works in the capture of test pages only, not in an app.
- **Several floats** are refused (`floatCount` in `MulticolBoxTree`). Before the
  bar is lifted two rules must be right: a second float of full width goes below
  the first, and a float of automatic height grows around a float inside it.
  Without them 262 of 351 random pages differ from Chrome.
- Also refused: a float beside lines or narrower than the column, `opacity` over
  more than one painted box, a containing block with padding, insets in percent,
  `right`, a box without a px size, text, a painted `<img>`, boxes behind a
  spanner, a float in a bordered box in balanced columns, a forced break beside
  a spanner.
- Wrong: balanced heights by 1/64 px now and then, and after a spanner inside
  the containing block. A grid row taller than the balanced column stays whole.
  iOS: a box with a negative `z-index` whose container has a margin, or that has
  no insets. A fixed box without insets under a transform stands at the top of
  the content box. A border cut by a column is item 60.15.
- Proof so far: compared with Chrome on random pages, 9 of 2489 and 6 of 1446
  accepted plans differ (counted by the last fixer, no committed record).
- First step: let it run outside capture mode, with a fixture. Then floats.
- Merged: old 59.24 (rest), 59.11 (rest).
- Evidence: `tools/titan/results/wave59-columns-anchor/_note.md`,
  `tools/titan/results/wave59-columns-break/_note.md`.

60.28. **Vertical text: flex, grid, table and ruby** (4 failing cells)
- Pages: `wave58-final css-writing-modes/direction-upright-002.html ios f 0.581`,
  `wave58-final css-writing-modes/direction-upright-002.html android f 0.5789`
  (WRONG by eye; on iOS one pair "A B" is now torn into two columns);
  `wave58-final css-writing-modes/direction-upright-001.html ios f 0.5536`,
  `wave58-final css-writing-modes/direction-upright-001.html android f 0.5475`
  (ALMOST: right lines and order; the Hebrew face is another one, boxes are 1 to
  3 px and letters up to 6 px off; about .83 on both in the trial). [FINAL]
- Cause of -002: `layout/flexbox/VerticalFlexAxes` (both twins) returns early
  for a box with text of its own, so `FlexOwnTextItems` makes the items after
  the axes should have been turned. Besides: the writing mode is not read as
  inherited; `text-orientation: upright` must force left to right; vertical
  tables with column groups, grids and ruby are not built.
- First step: make the items of own text before the axes are turned. That heals
  the torn pair.
- Web: letters and order are right since wave 59. The first sideways box is 1 px
  too short, and everything below it stands 1 px high.
- Chrome 155 itself fails -001 when it opens the page. A fresh Chrome is no
  judge here; use the reference.
- Also: css-writing-modes/baseline-with-orthogonal-flow-001 needs a vertical
  member in a line, see 60.31.
- Merged: old 59.25 (rest), 59.16 (natives).
- Evidence: `tools/titan/results/wave59-vertical/_note.md`,
  `tools/titan/results/wave59-gate/looks/ios-mac-replay.json`,
  `tools/titan/results/wave59-gate/looks/android-emulator.json`.

60.29. **filter-effects/backdrop-filter-inline-positioning** (3 failing
cells)
- Pages:
  `wave58-final filter-effects/backdrop-filter-inline-positioning.html web f 0.8952`,
  `wave58-final filter-effects/backdrop-filter-inline-positioning.html ios f 0.4685`,
  `wave58-final filter-effects/backdrop-filter-inline-positioning.html android f 0.468`
  (.72 on both natives in the trial). [FINAL]
- Wrong: three of the four boxes are right now. Box 4 stands 51 px too low (y =
  632, Chrome 581), and the page is 890 px high instead of 719.
- The orange fills the whole page, while the reference has a white margin of 16
  px. That is the frame decision, item 60.49; web fails by it alone. So the
  cells cannot pass before the decision.
- Never use or change filter-effects/backdrop-filter-basic-blur here; it is
  ring-fenced.
- Merged: old 59.26 (rest).
- Evidence: `tools/titan/results/wave59-inline-boxes/_note.md` (U3),
  `tools/titan/results/wave59-gate/looks/ios-mac-replay.json`.

60.30. **Inline boxes with a border or background: what is left** (no
scored cell)
- Not drawn right: a padded box in a padded box; a box in a right-to-left
  paragraph; a box in a clamped paragraph or before a one-line ellipsis; a
  centred box over two lines, which is one rectangle; `box-decoration-break:
  clone`, drawn as `slice`; a space at the end of the box stands outside it (4
  px).
- The box of the next line is not painted over the letters of the line above.
  A filter behind an inline box does not see the letters of its own paragraph,
  and only blur and invert work there.
- Android: a centred paragraph without a width stands left when it holds a box
  (`placeholderFillsParentWidth`). iOS: a line with a bigger member stands 2 px
  low.
- Repro for the first:
  `<p>One <span style="border:1px solid;padding:2px">two <span style="background:yellow;padding:0 4px">three</span></span> four</p>`
- Evidence: `tools/titan/results/wave59-inline-boxes/_note.md` ("For the next
  wave"), `tools/titan/results/wave59-gate/checks/report-L3-inline-boxes.md`.

60.31. **Inline-blocks and vertical members in a line** (3 passing cells
with a wrong picture)
- Pages:
  `wave58-final css-writing-modes/baseline-with-orthogonal-flow-001.html web P 0.985`,
  `wave58-final css-writing-modes/baseline-with-orthogonal-flow-001.html ios P 0.9824`,
  `wave58-final css-writing-modes/baseline-with-orthogonal-flow-001.html android P 0.9817`.
- Cause: the page reader joins a plain inline-block or inline-flex box with its
  text since wave 59 (`tools/titan/body-runs.mjs`); a vertical one it leaves
  alone. The natives fold only a box of one word without a style.
- Also refused: `vertical-align: top`, `bottom`, `middle`, `text-top`,
  `text-bottom` and percent (78 members in the corpus, `MemberVerticalAlign`);
  negative, percent and right-to-left side space (`MemberSideSpace`); styles
  spread over two levels (`MemberChain`).
- Two empty inline-blocks on one line, and empty ones with paint, a margin or
  another alignment, do not make the line as high as they are.
- Text that only stands before such a box keeps the old path (8 pages).
- Merged: old 59.30 (rest), 59.5 (rest).
- Evidence: `tools/titan/results/wave59-page-reader/_note.md` (U6),
  `tools/titan/results/wave59-lines-lists/_note.md` (U3),
  `tools/titan/results/wave58-inline-members/_note.md`.

60.32. **Tables: what is left** (1 passing cell with a wrong picture)
- Right-to-left tables, and tables with a height, keep the old path without
  common columns. Tables with collapsed borders still go through
  `CollapsedTableGeometry` alone.
- A caption is not centred over a narrower table, on both natives. On iOS a
  centred `<th>` and `text-align` in cells of a fitting table stay left. The
  last column is 1 px too wide on Android. With `width: 100%` the columns get up
  to 16 px more or less than in Chrome.
- Cells without a row box take no percent height. Rows with paint or a size of
  their own are refused.
- `wave58-final css-tables/collapsed-border-positioned-tr-td.html android P 0.9866`
  is 1 px off.
- Pages to draw: `tools/titan/results/wave59-real-documents/pages/tables.html`,
  `tools/titan/results/wave59-real-documents/pages/ledger.html` and
  `tools/titan/results/wave59-real-documents/pages/zebra.html`.
- Merged: old 59.34 (rest).
- Evidence: `tools/titan/results/wave59-floats-grid-tables/_note.md` (U8),
  `tools/titan/results/wave59-real-documents/_note.md`.

60.33. **Floats and clearance: what is left** (1 passing cell with a wrong
picture)
- `wave58-final CSS2/floats-clear/adjoining-float-nested-forced-clearance-003.html web P 0.9906`:
  Chrome's own fault, item 60.56. The natives are right since wave 59.
- Not built: clearance of a line inside a painted box. A float that hangs below
  its parent narrows the next page-level box only where the document proves its
  size (`RootFloatOverhang`). A measured hand-over would replace the proof.
- Tidy: two rules in `RootFloatForest` for a row of floats at page level, keep
  one; `PositionedBoxStack.kt` and the clearance plan both stack the children of
  a relative box on Android.
- Merged: old 59.28 (rest).
- Evidence: `tools/titan/results/wave59-floats-grid-tables/_note.md` (U4),
  `tools/titan/results/wave58-floats/_note.md`.

60.34. **Arabic words that join across elements** (1 failing cell; 1 passing
cell with a wrong picture)
- Pages:
  `wave58-final css-text/boundary-shaping/boundary-shaping-009.html android f 0.7685`
  (.7475 in the trial, although the picture is nearer: in rows 1 to 4 the words
  touch, rows 5 to 8 are too wide, by the wider face); [FINAL]
  `wave58-final css-text/bidi/bidi-lines-001.html android P 0.9629` (about a
  word too wide to the right).
- Real fault, both natives: a lam and an alef that stand in two components lose
  the alef. Android also loses the alef of `اب` when nothing joins it. Repro:
  `<p dir="rtl"><span style="color:red">ل</span><span>ا</span></p>`
- Cause: `tools/titan/bidi-joined-runs.mjs` keeps joined words together for the
  shapes of the corpus; the ligature across two components has no home.
- Merged: old 59.31 (rest).
- Evidence: `tools/titan/results/wave59-page-reader/_note.md` (U2, "After the
  check"), `tools/titan/results/wave59-gate/looks/android-emulator.json`.

60.35. **Backdrop filters and 3D: known limits** (no scored cell)
- Backdrop: a box with a backdrop filter inside another is no group of its own.
  `opacity()`, `drop-shadow()` and `url()` in a chain refuse the whole chain. An
  absolute child with a filter behind a block sibling stands too low on both
  natives. A box under the perspective of its parent still turns its backdrop.
- 3D: a translucent or rounded box does not hide what is behind it. The box with
  `preserve-3d` itself is not cut. Nothing is drawn under a parent seen from its
  edge. iOS takes only the shift in z from a `matrix3d()`. The order by
  `z-index` on iOS.
- An inline box whose parent becomes flex or grid only through a media or hover
  rule is held back from transforms (`InlineNotTransformable`).
- Merged: old 59.7 (rest), 59.29 (rest).
- Evidence: `tools/titan/results/wave59-backdrop-3d/_note.md` ("Next wave").

60.36. **Absolute children of a grid: what is left** (no scored cell)
- Percent sizes use the whole box and not the area. An automatic track beside
  items in the flow is not known. The share of an `fr` track is wrong when an
  item is wider than it. `justify-content: center` with automatic tracks. iOS:
  an `fr` row in a grid of automatic height.
- Cause: `AbsposGridArea` (both twins) computes the tracks from the document;
  only the layout knows them.
- Fix: read the tracks after layout, as `AbsposGridMeasured` does for sizes. The
  fixture exists: `fixtures/properties/layout/grid-abspos-area.json` (on
  `wave59/join`).
- Merged: old 59.35 (rest).
- Evidence: `tools/titan/results/wave59-floats-grid-tables/_note.md` (U7).

### C. Not traced, or only half

60.37. **css-break/block-max-height-004: a black border too much, an icon too
little** (2 passing cells with a wrong picture)
- Pages: `wave58-final css-break/block-max-height-004.html android f 0.9655` (it
  passes in the trial). [FINAL] iOS passes.
- Wrong, both natives: a black bottom border of 5 px under the teal box, where
  Chrome has none. The icon and the grey frame of the broken image are missing
  on the salmon bar.
- Known: the icon is not built on the natives; web has it since wave 59. The
  border is not traced. Ask first whether the planner closes a box at the column
  edge that goes on.
- Merged: old 59.24 (rest), 59.15 (natives).
- Evidence: `tools/titan/results/wave59-gate/looks/ios-mac-replay.json`,
  `tools/titan/results/wave59-columns-break/_note.md`.

60.38. **disclosure-styles: triangles and labels a few pixels off** (1
failing cell; 1 cell that passes by a hair)
- Pages:
  `wave58-final css-counter-styles/counter-style-at-rule/disclosure-styles.html ios f 0.6853`,
  `wave58-final css-counter-styles/counter-style-at-rule/disclosure-styles.html android f 0.7023`
  (trial: iOS .9094, Android .9508). [FINAL]
- Android: the triangles of the first box stand 3 px too far out, the text of
  the left-to-right boxes 2 px left. iOS: the labels are 2 to 4 px longer, so
  the right-to-left ones start 4 px early.
- Known: the labels on iOS are the width of the system font. The simulator may
  differ from the replay.
- Merged: old 59.25 (first page).
- Evidence: `tools/titan/results/wave59-vertical/_note.md` (U1), both files
  under `tools/titan/results/wave59-gate/looks/`.

60.39. **A gap of 5 px inside a marker** (2 passing cells with a wrong
picture)
- Pages:
  `wave58-final css-counter-styles/counter-style-at-rule/name-case-sensitivity.html ios P 0.9544`,
  `wave58-final css-counter-styles/counter-style-at-rule/name-case-sensitivity.html android P 0.9605`.
- Wrong: between "001." and the triangle, twice on the line. What follows stands
  11 to 13 px too far right. The lines break in the right places now.
- Not traced. The triangle is a drawn symbol (`ListMarkerSymbol`, both twins);
  look at its own side space first.
- Merged: old 59.10 (rest).
- Evidence: both files under `tools/titan/results/wave59-gate/looks/`.

60.40. **Small shifts and tints, one page each** (no failing cell)
- css-text-decor/text-decoration-color, both natives: the outlined text without
  a fill is darker than Chrome's grey. Android: the link line is bluer, and
  "subscript text" with an overline stands 1 px too high (worse than before).
  iOS: the raised and lowered words 1 px low.
- css-text-decor/text-decoration-skip-spaces-001: Android draws the big letters
  and their underline 3 px low and the two short orange lines 4 px high; iOS
  draws those lines paler.
- css-text-decor/text-decoration-inset-011 iOS: the first blue and the first
  green underline begin 8 to 9 px too far left. The right ends are right.
- css-tables/border-conflict-resolution iOS: the table is 2 px too wide, two
  blue lines are cut slantwise at their lower ends, the green border at the left
  is 2 px too long.
- filter-effects/backdrop-filter-corner-shape-change Android: the tips of the
  star are about 5 px shorter than Chrome's.
- css-overflow/line-clamp/block-ellipsis-030 Android: the last box ends 1 px
  early. On web, vertical and right-to-left boxes keep the clamp of the browser
  (`ClampLines.ts`).
- css-text-decor/line-through-vertical iOS: the line stands 2.5 px left, because
  the metrics of the two Times faces differ. css-text/hyphens/hyphens-vertical-001:
  the hyphen 1 px low on both. css-text/hyphens/hyphenate-character-005 Android:
  an offset and a wider face.
- css-writing-modes/inline-box-orthogonal-child-with-margins Android: the dashed
  box is closed at 358 px, in Chrome it runs out of the page.
- filter-effects/backdrop-filter-plus-filter-2 iOS: the blur is sharp at the
  left and top page edge, seen on the simulator only.
- css3-counter-styles-102 of arabic-indic Android: 1 px low. An inline word on
  iOS has its background half a pixel low.
- Merged: old 59.17 (3 px), 59.27 (rest), 59.42 (rest), 59.43 (rest).
- Evidence: both files under `tools/titan/results/wave59-gate/looks/`,
  `tools/titan/results/wave59-lines-lists/_note.md`.

60.41. **iOS: list markers look dark grey in the Mac replay** (no failing cell)
- Seen by the look at the pictures on css-lists/counter-list-item,
  css-display/display-flow-root-list-item-001,
  css-ui/appearance-auto-details-list-item, disclosure-styles and
  name-case-sensitivity: bullets, numbers and triangles have the grey 39 instead
  of black. The bullets of the second page also stand 1 to 2 px low.
- Most likely the replay and not the runtime: in the captures of `wave58-final`
  name-case-sensitivity has 302 black and 23 such grey pixels, the replay of the
  same code has 106 and 180. So look at the closing run first. If the markers
  are black there, strike this item. [FINAL]
- Evidence: `tools/titan/results/wave59-gate/looks/ios-mac-replay.json`.

60.42. **The ledger of the fixture net** (no scored cell)
- Repaired in the code, not proven on a device: the shadow of Neumorphic_Light,
  the translucent `sepia()`, the round inset shadow, and the backdrop filters of
  the composition fixture.
- After the fixture run delete from
  `tools/visual/cross-platform-expectations.json`: Neumorphic_Light (2 lines),
  Sepia_Translucent (2 lines, and the waiver in
  `fixtures/properties/effects/filter-sepia-amounts.json`), Edge_InsetRoundShadow
  (2 lines). [FINAL]
- The four Backdrop lines need another capture:
  `tools/titan/results/wave59-real-documents/test-all-composed-backdrops.patch`
  makes `test-all.sh` draw that fixture as one page. The patch was never applied
  and never ran on a device. Without it the lines stay.
- The lines run to 2027-02-28. Do not renew them a second time without a repair.
- Merged: old 59.38 (rest).
- Evidence: `tools/titan/results/wave59-real-documents/_note.md` (U4, U8 to
  U10).

### D. Walls

60.43. **Fonts: the largest wall** (13 failing cells)
- The natives have no Arial, Times, Lucida Grande or CJK faces like the
  reference; Android also lacks Courier New and draws Khmer, Arabic, Georgian
  and Hebrew in other faces. Words wrap elsewhere and lines get other heights.
- Failing:
  `wave58-final css-text-decor/text-decoration-dotted-001.html android f 0.5459`;
  `wave58-final css-text-decor/text-decoration-dotted-002.html android f 0.5925`;
  `wave58-final css-text-decor/text-decoration-inset-007.html android f 0.8731`;
  `wave58-final css-text-decor/text-decoration-inset-008.html android f 0.8691`;
  `wave58-final css-text-decor/text-decoration-inset-011.html android f 0.6004`;
  `wave58-final css-lists/counter-004.html android f 0.8839`;
  `wave58-final css-writing-modes/available-size-011.html ios f 0.9496`,
  `wave58-final css-writing-modes/available-size-011.html android f 0.9297`;
  `wave58-final css-writing-modes/bidi-plaintext-br-001.html android f 0.9482`;
  `wave58-final css-pseudo/first-line-line-height-001.html android f 0.9275`;
  `wave58-final css-counter-styles/cambodian/css3-counter-styles-158.html android f 0.9481`;
  new here, because the layout is right since wave 59 and the letters are what
  is left:
  `wave58-final css-multicol/balance-grid-container.html ios f 0.8845`,
  `wave58-final css-multicol/balance-grid-container.html android f 0.8854`
  (.9347 and .9418 in the trial). [FINAL]
- Passing or not scored: css-pseudo/first-letter-004,
  css-display/display-contents-before-after-003 iOS (letters a little tight),
  css-text/hyphens/hyphens-auto-control Android, the cjk-decimal pages.
- Decision needed: see "Android has no Arial and no Times" under "Instrument
  decisions pending" in `docs/BACKLOG.md`. A lane alone can win nothing here.
- Merged: old 59.44, 59.11 (the letters).
- Evidence: `tools/titan/results/wave58-bidi-fonts/_note.md`,
  `tools/titan/results/wave58-markers/_note.md`,
  `tools/titan/results/wave59-columns-break/_note.md`,
  `tools/titan/results/wave59-lines-lists/_note.md`.

60.44. **Hyphenation dictionaries differ** (1 failing cell; 1 passing cell in
reach)
- Pages:
  `wave58-final css-text/hyphens/hyphenate-character-002.html web f 0.947`:
  Chrome leaves "tation" whole on our page, while the reference spells its
  breaks out by hand.
  `wave58-final css-text/hyphens/hyphenate-character-002.html android P 0.9853`:
  its dictionary knows one more point.
- iOS follows the reference since wave 59. Chrome looks up the rest of a cut
  word again at every line, so the rule of iOS differs from it in 46 of 634
  cases. Kept, because the reference has the other breaks. The comments of the
  code say so.
- Merged: old 59.45, 59.8 (rest).
- Evidence: `tools/titan/results/wave59-lines-lists/_note.md` (U1),
  `tools/titan/results/wave58-audit/groups.json`.

60.45. **A page that a script scrolls** (no scored cell)
- css-masking/clip-path/clip-path-on-fixed-position-scroll and
  filter-effects/backdrop-filter-clip-rect-zoom (not scored): the reference is
  the scrolled view. Scrolled boxes inside a page are built
  (`tools/titan/scroll-bake.mjs`); the page is not.
- Merged: old 59.46.
- Evidence: `tools/titan/results/wave58-extract-scripts/_note.md`.

60.46. **Pages that a still picture cannot show** (15 failing cells)
- `wave58-final css-view-transitions/far-away-capture.html web f 0.2117`,
  `wave58-final css-view-transitions/far-away-capture.html ios f 0.2118`,
  `wave58-final css-view-transitions/far-away-capture.html android f 0.2118` and
  `wave58-final css-view-transitions/element-with-overflow.html web f 0.8497`,
  `wave58-final css-view-transitions/element-with-overflow.html ios f 0.8497`,
  `wave58-final css-view-transitions/element-with-overflow.html android f 0.8497`
  (snapshots with text or several colours, refused by design);
  `wave58-final css-transforms/css-transform-scale-001-manual.html web f 0.9067`,
  `wave58-final css-transforms/css-transform-scale-001-manual.html ios f 0.9053`,
  `wave58-final css-transforms/css-transform-scale-001-manual.html android f 0.9039`
  (needs a mouse);
  `wave58-final css-images/cross-fade-cross-origin-orientation.sub.html web f 0.9717`,
  `wave58-final css-images/cross-fade-cross-origin-orientation.sub.html ios f 0.9698`,
  `wave58-final css-images/cross-fade-cross-origin-orientation.sub.html android f 0.9682`
  (server address in the image);
  `wave58-final css-anchor-position/anchor-position-005-print.html web f 0.8783`,
  `wave58-final css-anchor-position/anchor-position-005-print.html ios f 0.8778`,
  `wave58-final css-anchor-position/anchor-position-005-print.html android f 0.8779`
  (print; the reference loses a spacer).
- Merged: old 59.47.
- Evidence: `tools/titan/results/wave58-extract-scripts/_note.md`,
  `tools/titan/results/wave58-audit/groups.json`.

60.47. **Differences of the drawing system, accepted** (1 failing cell)
- Chrome on the Mac paints a 1 px text outline at about 60 % strength; the
  natives paint it full. Texts of drawn form controls are 1 px off. iOS does not
  say where the letters of a right-to-left line are, so its underline has no
  gaps there.
- Accepted in wave 56:
  `wave58-final css-transforms/backface-visibility-hidden-003.html web f 0.9479`.
- Merged: old 59.48.
- Evidence: `tools/titan/results/wave58-underlines/_note.md`,
  `tools/titan/results/wave58-vertical-tables/_note.md`.

### E. Faults of the reference, the harness or Chrome itself

No runtime change repairs these. 60.48 to 60.55 need the owner's
decision: each changes how pages are scored. Book such a change apart from the
wave.

60.48. **The reference is laid out in a taller window than ours** (9 failing
cells)
- Pages:
  `wave58-final css-position/position-absolute-root-element-flex.html web f 0.9073`,
  `wave58-final css-position/position-absolute-root-element-flex.html ios f 0.9044`,
  `wave58-final css-position/position-absolute-root-element-flex.html android f 0.9042`;
  `wave58-final css-position/position-absolute-root-element-grid.html web f 0.9073`,
  `wave58-final css-position/position-absolute-root-element-grid.html ios f 0.9044`,
  `wave58-final css-position/position-absolute-root-element-grid.html android f 0.9042`;
  `wave58-final filter-effects/backdrop-filter-plus-mask-large.html web f 0.606`,
  `wave58-final filter-effects/backdrop-filter-plus-mask-large.html ios f 0.606`,
  `wave58-final filter-effects/backdrop-filter-plus-mask-large.html android f 0.606`
  (reference 2132 px high against 600).
- Passing with a wrong height:
  css-view-transitions/capture-with-visibility-mixed-descendants,
  css-view-transitions/fragmented-at-start-ignored,
  css-writing-modes/inline-box-border-vlr-001.
- Cause: `tools/titan/capture-browser-ref.mjs` lays a page out again when it is
  taller than 600 px.
- Decision: give our captures the same height, yes or no.
- Merged: old 59.49.
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

60.49. **Frame, background and colour of the reference picture** (3 failing
cells; 6 passing cells with a yellow strip)
- Pages:
  `wave58-final filter-effects/backdrop-filter-boundary.html web f 0.9184`,
  `wave58-final filter-effects/backdrop-filter-boundary.html ios f 0.9181`,
  `wave58-final filter-effects/backdrop-filter-boundary.html android f 0.9183`.
- The yellow strip: css-view-transitions/css-tags-paint-order and
  css-view-transitions/css-tags-paint-order-with-entry on all three. A yellow
  block of 50 px stands between green and blue. The reference gets a white
  background on `html` from `tools/titan/capture-browser-ref.mjs`. So its pink
  body is a box of its own and hides the yellow box behind it (`z-index: -1`).
  Our pages paint the body on the whole page, as CSS says without that white.
  The order of the boxes was repaired in wave 59; nothing else can be done here.
- Also: filter-effects/backdrop-filters-blur-large;
  css-view-transitions/break-inside-avoid-child (ink in the 16 px frame is cut in
  the reference only); the white margin of 60.29; a hairline between ring
  and background on background-clip pages with a radius.
- Decision: the frame colour (`padColorFor`) and the white on `html`.
- Merged: old 59.50, 59.4 (rest).
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave59-page-reader/_note.md` (U4), both files under
  `tools/titan/results/wave59-gate/looks/`.

60.50. **The reference page wraps in our narrow page** (9 failing cells)
- Pages: `wave58-final css-break/borders-003.html web f 0.9042`,
  `wave58-final css-break/borders-003.html ios f 0.9012`,
  `wave58-final css-break/borders-003.html android f 0.8994`;
  `wave58-final css-break/borders-004.html web f 0.9061`,
  `wave58-final css-break/borders-004.html ios f 0.9031`,
  `wave58-final css-break/borders-004.html android f 0.9012`;
  `wave58-final css-break/borders-005.html web f 0.9096`,
  `wave58-final css-break/borders-005.html ios f 0.9066`,
  `wave58-final css-break/borders-005.html android f 0.9047`.
- Passing with a wrong picture:
  css-anchor-position/anchor-position-multicol-004 on all three: the green bar
  of the reference (20 x 50 px) exists only because its floats wrap at 390 px;
  css-text-decor/text-decoration-inset-016: the short black line at the right
  edge; css-break/borders-002; css-multicol/broken-column-rule-1.
- Decision: draw these references wider, or do not count the pages.
- Merged: old 59.51, 59.24 (one page).
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave59-columns-anchor/_note.md`,
  `tools/titan/results/wave59-gate/looks/ios-mac-replay.json`.

60.51. **The reference shows something else than the test** (12 failing cells)
- Failing: `wave58-final css-writing-modes/ch-units-vrl-007.html web f 0.9409`,
  `wave58-final css-writing-modes/ch-units-vrl-007.html ios f 0.9366`,
  `wave58-final css-writing-modes/ch-units-vrl-007.html android f 0.9323`;
  `wave58-final css-writing-modes/ch-units-vrl-008.html web f 0.9409`,
  `wave58-final css-writing-modes/ch-units-vrl-008.html ios f 0.9366`,
  `wave58-final css-writing-modes/ch-units-vrl-008.html android f 0.9323`;
  `wave58-final css-images/css-image-fallbacks-and-annotations005.html web f 0.9038`,
  `wave58-final css-images/css-image-fallbacks-and-annotations005.html ios f 0.9034`,
  `wave58-final css-images/css-image-fallbacks-and-annotations005.html android f 0.9034`;
  `wave58-final css-text-decor/text-decoration-inset-025.html web f 0.4421`,
  `wave58-final css-text-decor/text-decoration-inset-025.html ios f 0.4332`,
  `wave58-final css-text-decor/text-decoration-inset-025.html android f 0`.
- Passing: the descriptor-suffix page and the two marker-text-matches-decimal
  pages (plain text instead of a list); the black square of
  CSS2/css21-errata/s-11-1-1b-002 to -004, 25 px higher than in the reference on
  all three and in Chrome itself, do not move it;
  css-pseudo/before-as-flex-container; css-multicol/column-height-009 web.
- Decision: leave the four failing pages out of the count, or keep them as known
  failures.
- Merged: old 59.52.
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-lists-text/_note.md`,
  `tools/titan/results/wave58-margins/_note.md`.

60.52. **The harness shows in the picture** (3 failing cells)
- `wave58-final css-display/display-contents-sharing-001.html web f 0.6815`,
  `wave58-final css-display/display-contents-sharing-001.html ios f 0.6815`,
  `wave58-final css-display/display-contents-sharing-001.html android f 0.6816`:
  the reference shows the style text that our own tool puts into the page.
- Times and not Inter on web after `all: initial`: css-cascade/all-prop-001,
  css-cascade/all-prop-initial-color, css-cascade/all-prop-initial-visited,
  css-display/display-contents-button. Start Chrome with Inter as its standard
  font.
- Decision: draw the reference again without our style text.
- Merged: old 59.53.
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

60.53. **Only the first allowed reference is used** (2 failing cells)
- `wave58-final css-text/hyphens/hyphens-auto-last-word-001.html web f 0.9458`,
  `wave58-final css-text/hyphens/hyphens-auto-last-word-001.html android f 0.945`.
  `extractRefHref` in `tools/titan/extract-fixture.mjs` returns the first link.
- Decision: capture all and count the best, as the test suite itself does.
- Merged: old 59.54.
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

60.54. **The score cannot see red in place of green** (no scored cell)
- `computeSsim` compares brightness, and CSS red (76) and green (75) have the
  same. The audit proposes a veto at 20 or more strong red pixels where the
  reference has none.
- In `wave58-final` 23 passing cells have red on more than 0.5 % of the picture
  (web 2, iOS 10, Android 11). Most were pages of old 59.24, which are green
  now. [FINAL: count again with `tools/titan/red-square-census.mjs`.]
- Decision: write the rule down first and book its effect apart from the wave.
  After wave 59 it costs little.
- Merged: old 59.55.
- Evidence: `tools/titan/results/wave58-gate/final/red-square-census.txt`.

60.55. **Counter-style pages that are not scored on the natives** (no scored
cell)
- `tools/titan/inject-wpt-block.mjs` (`NATIVE_FONT_PARITY_REFUSED_TESTS`) leaves
  out eleven tests on both natives as "font-bound": arabic-indic 102, armenian
  007 and 008, bengali 117, cambodian 159, cjk-decimal 001 and 004,
  cjk-earthly-branch 201 and 202, cjk-heavenly-stem 204 and 205.
- For 201, 202, 204 and 205 the fault was a missing marker and a text that did
  not wrap under it. Both were repaired in wave 58. Their scores in that closing
  run, not counted: iOS .9874, .9311, .9903, .9566; Android .9742, .7717, .9809,
  .7727. Wave 59 changes them in the Mac replay only. [FINAL]
- Decision: count again the ones that are not font-bound, as a change of the
  score and not as a repair.
- Merged: old 59.56.
- Evidence: `tools/titan/results/wave58-markers/_note.md`,
  `tools/titan/results/wave59-lines-lists/_note.md`.

60.56. **Chrome itself does not do it** (9 failing cells)
- Unknown to the capture browser: `hanging-punctuation`
  (`wave58-final css-text/hanging-punctuation/hanging-punctuation-block-bound-001.html web f 0.8416`;
  `wave58-final css-text/hanging-punctuation/hanging-punctuation-inline-bound-001.html web f 0.8467`;
  the natives draw both right), `text-decoration-inset` (16 passing pages on web
  with a wrong underline), `@color-profile`
  (`wave58-final css-color/at-color-profile-001.html web f 0.9346`,
  `wave58-final css-color/at-color-profile-001.html ios f 0.9335`,
  `wave58-final css-color/at-color-profile-001.html android f 0.9327`), the
  value in
  `wave58-final css-color/color-layers-no-blend-mode.html web f 0.5189`,
  `wave58-final css-color/color-layers-no-blend-mode.html ios f 0.5189`,
  `wave58-final css-color/color-layers-no-blend-mode.html android f 0.5189`.
- Chrome 155 fails the original page too:
  `wave58-final css-text-decor/text-decoration-dotted-001.html web f 0.9027`,
  CSS2/floats-clear/adjoining-float-nested-forced-clearance-003 web,
  CSS2/abspos/static-inside-inline-002 web, css-lists/counter-list-item-2,
  css-text/bidi/bidi-lines-002, css-writing-modes/available-size-003, -005, -013
  and -014 web, css-writing-modes/direction-upright-001 (new),
  css-pseudo/active-selection-051 to -054,
  css-text-decor/text-decoration-decorating-box-001 web,
  filter-effects/backdrop-filter-nested-border-radius-clip with -3 and -4,
  css-images/gradient/gradient-none-interpolation, css-pseudo/first-letter-001
  web, and the break at a `<wbr>` in block-ellipsis-015.
  CSS2/floats-clear/floats-bfc-003 web is off this list: it is green since wave
  59 (page reader, U7).
- CSS2/cascade/inherit-computed-001: a thick black bar between "size" and "and"
  is missing on web and iOS. `border: inherit` keeps the colour only
  (`parseBorderValue` in `BorderExpander.kt`). Typing it would add a red bar,
  because Chrome computes a red border there. Dropped on purpose.
- Merged: old 59.57.
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-converter/_note.md`,
  `tools/titan/results/wave58-web/_note.md`,
  `tools/titan/results/wave59-page-reader/_note.md` (U7).

60.57. **Ring-fenced: filter-effects/backdrop-filter-basic-blur** (1 failing
cell)
- Cell:
  `wave58-final filter-effects/backdrop-filter-basic-blur.html android f 0.9076`.
  It belongs to another session; no code for it here. If a general repair moves
  it, say so and do not count it.
- Merged: old 59.58.
- Evidence: `tools/titan/results/wave58-ios-boxes/_note.md`.

### F. Tools, tests and tidy-ups

60.58. **Repairs of wave 59 that nobody saw in a picture** (no scored cell)
- **c87be102d**: a `<bdo dir="ltr">` around a vertical line keeps its override
  for Hebrew words of several letters. **d2c6b0a48**: the two twins treat a
  no-break space and vowel signs alike. Both have unit tests only. Files:
  `UprightSpans` and `VerticalLineBidi`, both twins. Repro:
  `<div style="writing-mode:vertical-rl;height:130px;font-size:20px"><bdo dir="ltr"> <span style="color:red">זחט</span> <span style="color:blue">גד</span> <span style="color:green">הו</span> בא</bdo></div>`
  In Chrome the letters stand in the order of the source, top to bottom. The
  spans need a style: the page reader folds plain ones into the text, and the
  code is not reached.
- The five late repairs have unit tests and no picture: d33f046f5 (a forced
  break does not move a float in columns), 988d02b1c (`rlh`), 16720bb0b (a
  no-break space behind floats on Android). The last one touches
  CSS2/abspos/between-float-and-text on Android; look at it in the closing run.
  [FINAL]
- Nothing of the wave was seen on the iOS simulator before the closing run. The
  new line rule (`LineBaseline.swift`) moves about 35 pages in the Mac replay
  that already stood right on the simulator. On the simulator they must not move:
  armenian 006 to 009, bengali 116 to 118, cambodian 158 to 160, the cjk lists,
  text-decoration-dotted-001 and -002, block-ellipsis-003 and -012,
  css-lists/counter-list-item. If one of them falls, start with this rule.
  line-clamp-001 to -004 lost .002 in the replay only. [FINAL]
- Two changes on Android reach far and were checked by the full drawing only:
  `BlockFillMaxWidth.kt` (every block with `max-width`) and the bounds of the
  layer of every element with `opacity` or `isolation`.
- From wave 58: tests that were never seen failing. Each lane note names the
  line that must make its test fail.
- Merged: old 59.59.
- Evidence: `tools/titan/results/wave59-vertical/_note.md`,
  `tools/titan/results/wave59-gate/looks/ios-mac-replay.json`,
  `tools/titan/results/wave58-gate/_note.md`.

60.59. **Fixtures without baselines, and baselines that may move** (no scored
cell)
- New on `wave59/join`, without baselines:
  `fixtures/combinations/transform-margin-pivot.json` (in the gate list),
  `fixtures/properties/layout/flex-margin-auto.json`,
  `fixtures/properties/layout/flex-margin-auto-shrink.json`,
  `fixtures/properties/layout/grid-abspos-area.json`,
  `fixtures/properties/typography/inline-code-and-mark.json`.
- May move, look at each before it is accepted: the fixtures with `margin: auto`
  in a flex box (listed in the note of the lane), Shadow_Multiple, Card_Complete,
  Neumorphic_Light and the Sepia rows on iOS, Edge_InsetRoundShadow on Android,
  and iOS texts with a broken font size. [FINAL]
- Evidence: `tools/titan/results/wave59-floats-grid-tables/_note.md` ("Fixture
  baselines that may move"), `tools/titan/results/wave59-real-documents/_note.md`.

60.60. **Tools and process** (no scored cell)
- `tools/titan/build-queue.sh` runs one job per kind. On a machine of 16 GB all
  heavy jobs must share one kind. Make that the default, and commit the memory
  guard of the wave, which lived outside the repository.
- No committed tool draws the whole corpus without a quiet machine. The three
  drawings of the wave were one-off scripts. Commit them, and a file that keeps
  their scores.
- `LabelChrome.raster` fails now and then on a busy machine. The queue tools
  were not run on Linux. A run folder left in a lane tree makes about 31 local
  tests fail.
- Merged: old 59.60 (rest).
- Evidence: `tools/titan/results/wave59-gate/_note.md`,
  `tools/titan/results/wave58-tidy/_note.md`.

60.61. **Carried tidy-ups** (no scored cell)
- A Swift test leaves Inter registered in a cache at 16 px, which
  `LineBoxPinTests` then measures. Find which test makes the font first.
- Weak tests: `PercentContentBoxBandTest`, `PositionedParentRtlOriginTest`. Six
  fixtures with 44 exempt nodes have no baseline.
- From wave 55: L1 U3b-exact; the 71 list items of the CJK family without baked
  markers (`tools/titan/results/wave55-plan/counter-suffix-rows.md`; count
  again); the instrument items SK-X3, L6 note-D3, wave-54 L7 S3 and X4 / N3; the
  pin gaps L7 D2, `NormalLineBox.faceMetrics` and heading seam 4; the two limits
  in `InertOutOfFlowWordJoin.ts`; a second look at the Compose drop shadow.
- Files over the size rule: `ComponentRenderer.kt` and `.swift`,
  `tools/titan/extract-fixture.mjs`, `tools/titan/bidi-bake.mjs`,
  `ComposedCaptureGallery.tsx`, `ScreenshotCaptureScreen.kt`,
  `CaptureCanvas.swift`, `GreedyLineBreaker.swift`, `MulticolBoxTree`
  (434 lines in Swift, 373 in Kotlin), `MulticolBoxFlow` (337 and 321),
  `ParentPerspective.swift` (334), `MulticolPlacedReader` (292 and 279).
  `Renderer/ComponentRenderer.swift` is 7723 lines long and grew by 242 in the
  wave. Split each in a commit that changes no byte of output.
- The rule `requires-tree-nesting` in `tools/titan/wpt-not-applicable.mjs` is
  stricter than the extractor. To change it changes the score.
- Merged: old 59.61.
- Evidence: `tools/titan/results/wave58-tidy/_note.md`,
  `tools/titan/results/wave59-columns-anchor/_note.md`.

### Old numbers that have no item here

59.1, 59.3, 59.6, 59.9, 59.13, 59.14, 59.18, 59.32, 59.37 (but for 60.16),
59.39, 59.40 and 59.41 were built and seen right. Of the others the parts that
are not named above were built too. [FINAL: check that every failing cell of the
closing run has an item.]

## 3. Recipes and lessons of wave 59

### Wave 59 lessons (2026-12-26; records under `tools/titan/results/wave59-gate/`)

- **Too many jobs crashed the machine.** Nine agents built, drew and ran an
  emulator together on a Mac with 16 GB. 44 GB were in use when it went down.
  One picture script had 27 GB, the file watcher of the system 18 GB, Java 7 GB.
  The rules since then:
  1. At most two agents that build. Reading agents do not count.
  2. One queue for all heavy jobs: Gradle, Xcode, browser drawings, emulator and
     large picture scripts. Give them all the same kind in
     `tools/titan/build-queue.sh`; two kinds run side by side.
  3. A memory guard stops a script of ours above 3 GB. It must read the
     footprint, as `top` shows it, and not `rss`: the system compresses memory,
     and `rss` hides that part. Test the guard with a script that grows on
     purpose. It may stop only processes that we started.
  4. Gradle stops after 2 idle minutes. A picture sheet holds about 20 pictures.
     No search over whole trees with `du` or `find`.
- **A restart wipes the scratch folder.** Lane trees, helper scripts, pictures
  and the edits of two fixers that were not committed were gone. Commit repair
  by repair. Keep notes, check reports and short repros in the repository. A
  report that names a picture in a scratch folder has no proof the next day.
- **Draw every repair, do not only read it.** Unit tests and two readers had
  passed the repairs of the join. A third check drew them on small pages beside
  Chrome and found three faults (60.1, 60.2, 60.4). One was new:
  a repair had removed a wrong effect and the right one with it. So a repair is
  finished when somebody has seen it beside Chrome on each platform it touches.
- **Random pages find what the author did not think of.** The builders of the
  column planner compared it with Chrome on their own random pages and found
  little, because each generator varied one thing. A generator that mixes
  floats, absolute boxes, spanners and breaks found the rest. A shape that
  differs is refused, not guessed.
- **The whole corpus can be drawn without a quiet machine.** All 1435 pages were
  drawn before the closing run: web in a hidden browser, SwiftUI in the Mac
  replay, Compose on a private emulator without a window, in parts of about 180
  pages. 12, 143 and 63 pictures changed. Every changed picture was looked at.
  This does not replace the gate: other machine load, no simulator, no gate
  scores. It shows losses while they are cheap to repair.
- **Compare a replay only with a replay.** The Mac replay differs from the
  simulator: serif lines stand 33 px apart instead of 32, and markers look grey.
  About 35 of the 143 changed iOS pictures only became what the simulator had
  shown before. A fall that only the replay shows is no loss, and such a gain is
  no gain.
- **A score can fall while the picture gets better.**
  css-text/boundary-shaping/boundary-shaping-009 on Android fell from .7685 to
  .7475 in the trial, and its words are nearer to Chrome's. Write such a cell
  into the plan before the closing run. Rule R1 of `tools/titan/adjudicate.mjs`
  fails otherwise.
- **A fresh Chrome is not always the judge.** Chrome 155 fails
  direction-upright-001 when it opens the page. For vertical and right-to-left
  pages use the stored reference.
- **Never pass an `--open` option to the web harness.** `--open false` opens a
  tab on the owner's screen. Start it without the option.
- **Find the commits of a lane** with `git log --grep "wave59/L4"` on
  `wave59/join`. The squash commit on dev has none of them. [FINAL]
