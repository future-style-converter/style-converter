TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w59/trees/L9-real-documents

# Lane L9, wave 59: what an ordinary page runs into

Items: 59.38, then parts of 59.23, 59.23b, 59.20 to 59.22 and 59.43. 59.33 was not started.

How it was judged. No scored page shows most of these, so I wrote 14 small pages (tables, nowrap headings, floats in
a right-to-left block, justified text, shadows of flat boxes, background positions, pre-line body text, shadow and
sepia of the ledger, striped tables, bold words in sentences, backdrop filters). Chrome drew the reference, the web
harness, the Mac replay (iOS) and the lab emulator (Android) drew the runtimes. The count below is "pixels that
differ from Chrome by more than 48 of 255", so glyph edges are in it: a page of text that is right has 1000 to 9000.

| page | web before / after | iOS before / after | Android before / after |
|---|---|---|---|
| tables | 0 / 0 | 29326 / 3763 | 37560 / 8734 |
| nowrap headings | 0 / 0 | 35096 / 5275 | 35817 / 9023 |
| floats, rtl | 9600 / 0 | 70941 / 4029 | 68463 / 5310 |
| background-position | wrong / 0 | 14400 / 0 | wrong / 0 |
| flat box shadows | 0 / 0 | 5575 / 481 | 0 / 0 |
| shadow falloff | 0 / 0 | 8918 (over 8) / 2 | 1627 / 0 |
| sepia | 0 / 0 | 9727 (over 8) / 282 | 1191 / 222 |
| backdrop colours | 0 / 0 | 4000 / 0 | refused / 0 |
| striped tables | 0 / 0 | not drawn before / 4064 | not drawn before / 6938 |
| ledger fixtures, same CSS | 0 / 0 | not drawn before / 4 | not drawn before / 13 |
| justified text | 0 / 3841, see below | 10027 after | 12026 / 12026 |

The justified page holds a right-to-left paragraph. Such a page keeps the old folding of bold words (U5), so its bold
and slanted words are regular on all three platforms, and that paragraph, whose lines are baked, is not stretched. That
is how it was before this lane: nothing was gained on this page. The 0 for web is from a version of U5 that had no
such limit and that I had to narrow (see U5). The other lines are stretched like Chrome's on both natives.

## Units

Commits, in their order on the branch:
- 8f56fef48 U2-loose-body-text
- af300ad7a U5-bold-beside-box
- 26e0c2d93 U8-backdrop-pictures
- ed266f6bd U1-background-position
- faf5d9a06 U6-bold-member
- e83d5f93e U9-backdrop-colours
- 1d7774049 U10-filter-colours
- 5bc566aeb U4-box-shadows
- ccd8f7cbb U11-floats
- f32b84fdc U3-tables-ios
- b5c53c22d U7-tables-android

### U1 background-position
- Wrong: `right 10px top` was dropped by the parser and `right 10px bottom 20px` became a raw text no runtime read, so
  an icon at the right end of a field stood at its left. `calc(100% - 10px)` was lost too. In the `background`
  shorthand a layer without a repeat or size took over the one of its neighbour.
- Changed: `BackgroundPositionSyntax.kt` (new), the three position parsers, `BackgroundPositionExpander`,
  `BackgroundExpander`; web `BackgroundPositionExtractor.ts`; iOS `BackgroundPositionExtractor`,
  `BackgroundPositionConfig.farEdge`, `BackgroundImageGeometry`; Compose `ColorExtractor`.
- The wire: BackgroundPositionX/Y already had `edge-offset`; `BackgroundPosition` (one property for both axes) gets
  the same form. Golden `background-position-edges.json`, real converter output, read by a test on every platform.
- Proof: the page is equal to Chrome's on all three. `BackgroundPositionEdgesTest` (5) and the three golden tests were
  seen failing without the fix. No corpus document changes.

### U2 loose body text (59.23b)
- Wrong: `white-space: pre-line`, `text-transform`, `text-indent`, `overflow-wrap`, `word-break` and `hyphens` on
  `html` or `body` did not reach text that stands directly in the body; its bold words were regular.
- Changed: `tools/titan/root-text-flow.mjs`, `body-runs.mjs`, call sites in `extract-fixture.mjs`. Test page tool only,
  no runtime. No corpus page changes. Two pins changed, named in the commit; both listed the gap as known.

### U5 bold beside a box, and U6 a bold box is bolder
- Wrong: in `The <b>brown fox</b> sat <span class=red>on it</span>` the bold and slanted words came out regular on
  every platform: with a box in the sentence there is no single text for the ranges of wave 58.
- Changed: `tools/titan/phrase-boxes.mjs` (new): such a phrase becomes a box of its own with its place in `meta.runs`.
  U6: `InlineSpanRing.{kt,swift}` make a `<b>` or `<strong>` box bolder than its host.
- Corpus: two pages change, css-text-decor/text-decoration-skip-spaces-001 and -subelements-002. Web scores 1 on both
  (probe). iOS and Android were drawn with the new documents: skip-spaces-001 3240 to 2830 and 4813 to 4473 (the
  words "but no further" are slanted now), subelements-002 the same picture.
- A page with right-to-left text keeps the old folding. A first version did not: `bidi-bake.mjs` compares the tree
  with its own walk, refused the page, and css-text/hyphens/hyphenate-character-005 fell apart on both natives. Seen
  in pictures, repaired, pinned in `phrase-boxes.test.mjs`, page drawn as before (web .9997, both natives equal).
- Pin changed: `InlineRunFlowTests` held that a `<strong>` with letters is refused; it folds with its weight now.
- No corpus page has a bold box in a styled sentence, so U6 is proven by my page and by unit tests only.

### U9 colour functions of backdrop-filter (59.38)
- Wrong: the ledger says "not a runtime gap" for `Backdrop_Saturate_OverStripes`. It is one: both natives refused
  every chain with a colour function, so even in a composed capture nothing would have been drawn.
- Changed: `BackdropRecolour.{kt,swift}` (new), the chain and image code beside them. `opacity()`, `drop-shadow()` and
  `url()` still refuse the whole chain. Page with blur, saturate(4) and blur + saturate: 0 pixels on both natives.
- Pins that named colour functions as refused now name `opacity()`: `BackdropChainTest`, `BackdropContractParityTest`,
  `BackdropAdversarialProbeTest`, and `BackdropMathTests`, `BackdropTwoPassRasterTests`, `BackdropContractParityTests`.
- `backdrop-filter-basic-blur` is untouched. No corpus page has more than blur and invert.

### U8 pictures of the backdrop fixtures (59.38): a tool, and a patch for test-all.sh
- A backdrop needs the page behind it, and the fixture run captures one component at a time. `tools/visual/
  backdrop-composed.mjs split` writes a document per fixture with the box alone; the natives draw it in composed mode;
  `patch` cuts the box out and puts it over the picture of the fixture run.
- `test-all-composed-backdrops.patch` in this folder adds step 5b to `test-all.sh`, after both captures and before the
  comparison. It runs `split`, feeds the documents with `feed-ios.mjs --composed --no-build --udid $SIM_UDID` and
  `feed-android.mjs --composed --skip-install`, then `patch`. Nothing happens for a fixture file without a backdrop,
  and a failed feed is a warning: the old pictures and the ledger lines then decide, as today.
- Checked: `git apply --check`, `bash -n`, and `test-all-guards` (24 of 24) with the patch applied. The split ran on
  the converted `composition-test.json` and gives the two fixtures. NOT run on a device: rule of this wave.

### U10 sepia and drop-shadow (59.38)
- Wrong, iOS: `sepia(80%)` drew the filtered picture over the plain one with source-over, which leaves a half
  transparent box too much of its own colour. `FilterMix.swift` adds the two weighted layers instead. The ledger says
  that was tried and flattened text; each layer is now flattened by itself first, and text keeps its filter
  (`testWordsOverATranslucentBoxAreFilteredToo`).
- Wrong, both natives: the third length of `drop-shadow()` is the standard deviation (filter-effects-1 6.1); it was
  halved as if it were box-shadow's. Chrome draws `drop-shadow(0 0 10px)` as `box-shadow: 0 0 20px`.
- Pins `FilterBlurSigmaTest` and `FilterDropShadowMathTest` held the half; they hold the length now.
- Corpus: two documents have a drop-shadow. css-color/currentcolor-003 has no blur; in css-masking/clip-path/
  clip-path-filter-order (20 px) the clip cuts the shadow off. Both pictures are unchanged, so no corpus page shows it.

### U4 box shadows (59.38, 59.23b)
- iOS: a box without height or width had no shadow (`ShadowRoom.swift`); a second shadow was cast by the box together
  with its first shadow, so it was too large and too strong. This, not the falloff, was the difference of
  `Neumorphic_Light`. The falloff of a single shadow equals Chrome's.
- Android: an inset shadow was cut square inside a round box, because the radius never reached the painter
  (`InsetShadowPainter`, `ShadowGeometry.insetHole`). That is the Android line of `Edge_InsetRoundShadow`.
- Both: the first inset shadow of a list is on top.
- Left on the flat-box page (iOS, 481): only the shadow that would leave the canvas at the top.

### U11 floats (59.23, and floats of both sides)
- Wrong: under `direction: rtl` a `float: left` stood right and the other way round. And a left and a right float after
  one another (logo left, menu right) stood on two rows on both natives.
- Changed: `FloatSide`, `FloatMixedRow` (new, both natives), `FloatRowPacking`, `FloatRowLayout.kt`,
  `FloatBlockLayout.swift`; web: the float row is physical (`FloatRowPacking.ts`).
- Kept apart as before: floats with a percentage width, floats that clear, floats before a box that clears one side
  only, and floats a clearance plan places. Each of these came from a corpus picture that got worse in a first version
  (CSS2/floats-clear/adjoining-float-nested-forced-clearance-002 on iOS, floats-clear-multicol-* on Android) and is
  right again; the two cases are pinned with the corpus documents.
- Simplification: a float that no longer fits starts below the highest box of the row, never beside a lower one.

### U3 (iOS) and U7 (Android) ordinary tables (59.23b)
- Wrong: a table without widths was laid out row by row. Rows disagreed about their columns; on iOS a long sentence ran
  out of the page; a nowrap heading ran into the next cell; colours and text rules of rows and row groups were lost
  behind the cells.
- Changed: `TableFittedColumns` (used widths, css-tables-3 3.9.3), `TableSharedColumns` (which tables), `TableRowStyles`
  on both natives; iOS also `TableCellExtents` and `TableColumnPlan`, which measure the text before it is broken;
  Android gives a cell's own text the width of its column (a centred `<th>` stood at the left). `text-wrap` inherits.
- Kept on their old path: `table-layout: fixed`, a table with a height, a cell with a percentage height, a table whose
  cells all say their size or hold no text. The first two came from css-contain/contain-content-004, which got worse
  in a first version and is pinned.
- Pins changed: `TableGuardsTest` (three widths; they held equal shares for cells without a common column),
  `TableSpanGridTest` ("a table without a span keeps its path" is now without a span or a text), and the two lists of
  inherited properties.
- Corpus: all 86 documents with a table were drawn on Android and all 1435 on iOS. No picture changes.

## Result in cells

No failing cell is expected to pass, and no scored picture became right. text-decoration-skip-spaces-001 comes closer to
the reference on both natives. The gain of this lane is in pages the corpus does not have.
The composed capture was not run on a device, and the fixtures themselves were not captured.

## For the orchestrator

Ledger lines (`tools/visual/cross-platform-expectations.json`) to delete after the fixture run. I drew the CSS of these
fixtures on one page of my own (`pages/ledger.html`), not the fixtures themselves; there iOS differs from Chrome in 4
pixels and Android in 13 (over 48 of 255).
- `Neumorphic_Light.png`: iOS-Android and iOS-web.
- `Sepia_Translucent.png`: iOS-Android and iOS-web. The waiver `_expect.waive.iOS` in
  `fixtures/properties/effects/filter-sepia-amounts.json` is stale with them.
- `Edge_InsetRoundShadow.png`: Android-web and iOS-Android. The Android corners are round now; I expect both to go.
- `Backdrop_Blur_OverStripes.png` and `Backdrop_Saturate_OverStripes.png`, iOS-web and Android-web: only together with
  `test-all-composed-backdrops.patch`. Without the patch they stay, and the reason in the Saturate lines is wrong.

Baselines that may move: iOS `Shadow_Multiple`, `Card_Complete`, `Neumorphic_Light`, `Sepia_Half`, `Sepia_Fixture`,
`Sepia_Translucent`, `Filter_Sepia`; Android `Edge_InsetRoundShadow`. Fixtures without a baseline that change: the
`*_Decorated` boxes of the fidelity corpus (inset shadow in a round box), `Filter_DropShadow_*`, partial sepia and
invert, and the backdrop boxes of `composition-test.json`.

Shared files: both `ComponentRenderer` files (small hunks), `TableSpanGrid` and `FloatRowPacking` on both natives. Lane
L8 works on tables and floats too, so expect to merge by hand there.

## Seen failing without the fix

A copy of the tree with every fix switched off: 17 Compose, 20 Swift, 5 converter and 3 web tests fail, at least one
per runtime unit. A second copy with only the exceptions switched off (floats that clear, floats of a clearance plan,
tables with a height, cells with their own size): 5 Compose and 2 Swift tests fail.
Most of these tests use converter output of fixtures or of my own pages, not of a corpus page: no corpus page shows the
fault. Corpus documents are used for the exceptions of U11, U3 and U7 and for U5.

## Test runs

Compose runtime: all pass. Converter: all pass. Web: 1549 pass. `tools/titan` and `tools/visual`: 3374 pass, 60 skip.
SwiftUI: 3081 tests, no failure, 3 skipped; two tests of shadows were added after that run
and pass with the four others of their class.
iOS replay of all 1435 documents: 12 pictures change, none visibly (gradients and backdrops by at most 2 of 255; I did
not touch gradients and did not look for the cause). Android: 261 of the 1435 documents were drawn, chosen by what the
units touch: tables, floats, shadows, backdrops, filters, background positions, bold boxes. One picture changes,
text-decoration-skip-spaces-001, for the better; its document changed. The other 1174 were not drawn.

## Not done, for the next wave

- 59.33: not started; it needs a new wire type and changes to the flex row.
- 59.43 says iOS has no `text-align: justify`. That is out of date: wave 58 built it (`JustifiedLines.swift`), my page
  shows it. Left: `text-align-last: center` is ignored on both natives, `text-align-last: justify` on Android, and in a
  justified right-to-left paragraph iOS puts the full stop on the wrong side when the text is not baked.
- `<code>`, `<kbd>` and `<samp>` in a sentence lose their typewriter face on all three runtimes. An ordinary page has
  that often; four corpus pages do. `meta.textStyles` has no place for a face yet.
- A page with any right-to-left text keeps the old folding of bold words (U5), so bold words beside a box stay regular
  there. Both sides of `bidi-bake.mjs` would have to learn the rule.
- Floats: one box anywhere behind them that clears one side only keeps the two rows of before. Floats with a percentage
  width too, so a header with `width: 50%` columns still breaks into two rows.
- Tables: a right-to-left table and one with a height keep the old path. A last column can be 1 px wider than Chrome's
  on Android, enough to keep "b c d" on one line where Chrome breaks it.
- Android paints an inset shadow over the content of the box, not under it. A `drop-shadow()` of a parent over the
  shadow of a child (59.23b) is untouched. A box with its own `white-space: normal` under `text-wrap: nowrap` stays on
  one line.
- The other points of 59.23, 59.20, 59.21 and 59.22 were not started.
- My test pages are in `pages/`. To draw one, copy it into `tools/wpt/css/css-tables/` with a match link to a copy of
  itself and add it to bucket A.

## After the check

The checker proved five defects. All are repaired on `wave59/fix-documents`, one commit each (`wave59/L9 fix-1` to
`fix-5`), and each has a test that was seen failing with the repair switched off.

1. Loose text behind a left and a right float was drawn above them (both natives). `FloatLooseText.{kt,swift}` puts the
   text in anonymous blocks (CSS 2.1 9.2.1.1), so it stands below the row of floats; a float in the middle of a sentence
   goes up to the top of its line and the sentence stays whole. Bold words, links and line breaks stay on their line: U5
   made them boxes, and beside floats each had fallen on a line of its own. No corpus page has such a box.
2. Android: a chain such as `brightness(0.5) contrast(2)` in backdrop-filter clamps after each function now
   (`BackdropChain.clampsBetween`). My page: 4000 pixels unlike Chrome before, 0 after.
3. A cell over all columns with a long sentence shares its width by content, as Chrome does (`TableFittedColumns`,
   `TableSpanGrid`, both natives). The first row of the checker's table is on one line again.
4. iOS: a table with a cell of unknown width stays inside the page. Form controls, loaded images, nested tables and
   `pre-wrap` texts are measured; with any other unknown cell the table keeps its layout from before the wave.
5. The body's `text-indent` is no longer copied to every loose text and block. This is a narrower gate, not the whole
   rule: Chrome indents the first line of the first loose text, and now no line is indented, as before the wave.

Pictures: 20 carriers and 3 tables with spans on both natives are the same before and after these repairs, on iOS also
all 86 table documents (drawn before the last form of fix 1; no corpus box has a float and text of its own). Tests: 232 on iOS, the Backdrop, Float, Table, InlineRun and TextAmong classes on Android, 489
in the page reader: no failure.

Left for the next wave:
- No line stands beside a float yet: text behind floats starts below the row, where Chrome lets it flow around them.
- `text-indent` on the body: the reader has to know the first formatted line; iOS indents all lines of a text, and
  Android also the line after a hard break.
- iOS draws the marker of a list item that starts with floats beside its text; Chrome and Android draw it at the top.
- iOS: loose text in a flex or grid box that has floated children stands before them, and in a box with columns floats
  and text overlap; Android puts the text of such a column box first. Both are older than this wave.

STATUS: PARTIAL — the 11 units are finished; 59.33 and the points of 59.20 to 59.23 named above were not started
