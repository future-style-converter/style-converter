# Wave 57 mining: columns and breaks

Items 57.4, 57.23, 57.32, 57.37, 57.41 and the grid part of 57.48.
Base: branch campaign/wave57 at f7de2bb7, run wave56-final (web 1326/1373,
iOS 1252/1362, Android 1248/1362). Nothing was built or run: causes come from
reading the code, reach from the recorded documents, and "simulated" means a
corrected region was painted into a copy of the capture and scored with
`diffWebVsRef`. A simulation shows that a right picture passes. It does not
show that the code will produce it. Simulated scores are SSIM only; coverage
and colour checks are mentioned where they matter.

"False pass" = the cell passes and the picture is visibly wrong.

## Overview

| id | what | verdict | effort | failing cells, summed probability | false passes made right |
|---|---|---|---|---:|---:|
| 57.23a | body width on the natives | take, with b | small | 0 alone | 0 |
| 57.23b | text, block, text as one strip cut per column | take | large | 16 cells, about 10 to 11 if it works | 0 |
| 57.32a | column-height / column-wrap in the converter and web | take | medium | 2 cells, 1.75 | 10 (web) |
| 57.32b | the same on the natives | take-part (one row only) | medium | 1 cell, 0.55 | 1 |
| 57.4 | extractor depth limit | take | small | 7 cells, about 2.6 | 2 (web) |
| 57.37a | columns balance and cut by painted extent | take | medium | 2 cells, 1.1 | 4 |
| 57.37b | overflow of boxes that must not be cut | skip | medium | 1 cell, 0.2 | 1 |
| 57.37c | Android auto margin inside a cut column | skip until traced | small | 0 | 1 |
| 57.41 | anchored boxes baked as one rectangle | skip | large | 3 cells, low | several |
| 57.48g | columns do not split a grid | skip | medium | 0 | 0 |

The 57.23b cells stand or fall together: count them as one bet, not sixteen.

## 57.23a Body width twin on the natives

Picture: css-break/block-max-height-001. The reference has four bordered boxes
300 px wide. Both natives draw them across the whole 358 px page.

Cause (confirmed): the web harness lays the page out in the body's declared
width (`apps/web-harness/src/ui/CanvasBodyWidth.ts`, `resolveCanvasBodyWidth`).
The natives take only the body's margin and padding off the canvas width:
`flowWidth` in `apps/ios-harness/StyleConverterTest/Screenshot/CaptureCanvas.swift`
(about line 752, same sum near 870, 1045 and 1097), and the containing block
width in `ScreenshotCaptureScreen.kt` after `resolveComposedCanvasMargin`
(about line 1469).

Fix: port the web rule unchanged. Body-root component with a px `Width`, no
slotted children, not a table box; a border-box body gives up its own padding
unless `BoxSizing` is content-box. Cap the in-flow width with the answer. Keep
the page clip where it is (16 to 374), because the overflow column is painted
outside the 300 px box.

Files: `ScreenshotCaptureScreen.kt`, `CaptureCanvas.swift`,
`ComposedRootStack.swift` (put the pure rule here so that the Catalyst tests
reach it).

Reach: 40 scored documents have a width on the body. The web rule accepts
exactly 8, the 8 block-(max|min)-height documents of 57.23b. That is 16 native
cells, all failing. No passing cell changes.

Cells: none alone. It is a precondition of 57.23b.

Risk: very low. If a builder writes the rule wider than web does (for bodies
with slotted children), css-flexbox/abspos/position-absolute-005 and 31 other
documents come into play. Do not widen it.

Tests: twin of `CanvasBodyWidth.test.tsx` in `ComposedCanvasMarginTest.kt` and
in the Swift composed-root tests: px width, percentage width, slotted children,
table body, both box-sizings.

## 57.23b Text, block, text in balanced columns

Picture: the reference cuts one strip (BEFORE, the bordered block with its
overflowing content, AFTER) into columns 84 px wide. iOS stacks everything in
column one. Android gives each piece its own column and squeezes the inner box
to the max-height.

Cause (confirmed):
- iOS: the slicing branch in `Renderer/ComponentRenderer.swift` (about line
  1791) needs `multicolDistributes`, that is two or more element children, and
  an empty `component.text`. These documents have one element child and text.
- Android: the renderer composes three measurables (text, block, text) from
  `meta.runs`, but `MulticolSpannerFlow.specsFor` returns two specs (one text,
  one child). `measureRunFragment` sees the mismatch and gives up, so
  `MultiColumnDistribution.distribute` places whole children.
- Android, second fault: `MultiColumnApplier.kt` uses `columnGap ?: 16.dp`.
  `normal` is 1em (css-align-3 section 8), here 24 px. iOS has this right.
- Android, third fault: Compose clamps a 200 px child to a `max-height` of
  160 px instead of letting it overflow. `ZeroHeightOverflow.kt` lifts this
  only for parents of exactly 0 px, outside columns.

Geometry checked by hand against the references: the strip length T is the
larger of the flow end and the end of the painted overflow. T / 3 is the
column height, as a fraction: 230/3 = 76.67 (001), 245/3 = 81.67 (001b),
248/3 = 82.67 (min-001), 244/3 = 81.33 (min-001b). A declared height caps it.
If T is longer than three columns, a fourth column is painted at x = 340 and
clipped at 374. A text line that would straddle an edge goes to the next
column whole.

Fix:
1. Use `normal` = 1em on Android.
2. Admit content made of single-line text runs and blocks with proven heights,
   in `meta.runs` order, as one run in the existing plans. Emit one spec per
   run on Android (`specsFor`).
3. Prove the block's flow height with `min-height` / `max-height` applied to
   the content box, and its painted extent from the child's declared height.
4. Let overflow columns exist when T > N x H.
5. On Android measure the declared-height child unbounded inside an engaged
   strip.

Files:
- Android: `columns/MultiColumnApplier.kt`, `MulticolRunFragmentMeasure.kt`,
  `MulticolRunFragment.kt`, `MulticolSpannerFlow.kt`,
  `core/renderer/ComponentRenderer.kt` (about 2852 to 2905 and 3500 to 3532),
  `sizing/ZeroHeightOverflow.kt`.
- iOS: `StyleEngine/columns/MulticolSlicePlan.swift`, `MulticolInkExtent.swift`,
  `MulticolOverfullColumns.swift`, `Renderer/ComponentRenderer.swift`.

Reach: 10 scored documents have a column box with its own text and element
children: these 8 plus css-multicol baseline-000 and baseline-005 (iOS .9979,
Android .9923, passing). Both must stay on today's path; their children are
inline or there are two of them. The gap default changes only these 8
documents: no other multicol has another font size and no declared gap.
No cell within 0.01 of the line is touched.

Cells: ios and android of block-max-height-001, 001b, 002, 002b, 003, 003b and
block-min-height-001, 001b. Simulated .9980 to .9988. With containers 2 to 4
shifted by 1 px: .956 to .965. Without the overflow column: .980 to .985. So
one rounding error is survivable, two are probably not. Probability 0.65 per
cell on iOS and 0.6 on Android, because Android needs five changes.
block-max-height-004 android (.9655) is not covered: its first child is an
image that may not be cut. Probability 0. Keep the max-height proof out of
`column-fill: auto` boxes, or block-max-height-004 iOS (P .9643, wrong picture)
changes path.

Risk: low for other cells, high for the work itself. The queue's note that
wave 56 barely moved these scores is explained: neither change of that wave
reached the three gates above.

Tests: plan tests with the four T values above, a declared height below T / N,
a line that straddles an edge, `normal` gap at 24 px, and refusal tests for
baseline-000 and baseline-005.

## 57.32a column-height and column-wrap: converter and web

Picture: column-height-005 web shows a strip beside red where a green square
belongs; 009 shows one tall column instead of three rows. In the passing
tests 001 and 010 the red area is 10,000 px, as large as the whole square.

Cause (confirmed): `CssPropertyValidator.kt` does not list the two names, and
`PropertiesParser.kt` (line 134) drops them. The convert log of css-multicol
has 13 such lines.

Does the capture browser know them? The installed Chrome for Testing
(155.0.8059.39) contains both names as strings, the same number of times as
`column-fill`. That is strong evidence, not proof, since no browser could be
started here. The first step of the work should be
`CSS.supports('column-height: 10px')`.

Fix: two IR properties (`column-height`: auto or a length; `column-wrap`:
auto, nowrap, wrap), two parsers, registry and validator entries, a triplet
each on web, registration on the natives. `csstype` has no types for them, so
the web applier needs a cast. The `columns` shorthand should reset
`column-height`; check its current expansion.

Files: `irmodels/properties/columns/ColumnHeightProperty.kt` and
`ColumnWrapProperty.kt`, `irmodels/PropertyScope.kt`, two parsers under
`longhands/columns/`, `PropertyParserRegistry.kt`, `CssPropertyValidator.kt`,
`runtimes/web/src/engine/columns/` (six files and `_dispatch.ts`), web
`PropertyRegistry.ts`, native `PropertyScope` and `ColumnsRegistration.kt`,
a fixture under `fixtures/properties/columns/`.

Reach: 13 scored documents carry the properties (column-height-001 to 013).
On web 11 pass and 2 fail. Thin passes: 001 and 010 at .9559, 004 at .9600.
These rise, since their pictures become right.

Cells: 005 web, simulated .999, p 0.9. 009 web, simulated .9833 (the
reference's own rules are 8 px off), p 0.85.

False passes made right, web: 001, 002, 003, 004, 006, 007, 008, 010, 012,
013 = 10. Web 011 is right already.

Risk: low in pictures, medium in bookkeeping. The catalogue grows by two, so
the census tests, coverage tables and goldens move. Commit 32fdece72 added
eight gap properties in wave 24 and is the pattern to copy. If the browser
does not know the properties, web gains nothing and the item is a skip.

Tests: parser tests per value, a web applier test, registry counts.

## 57.32b column-height on the natives

Picture: column-height-005 iOS is half red with a strip; Android is a false
pass, half red. Over all 13 tests, nine iOS and ten Android cells pass with red in the
picture. 001 and 010 look right by accident.

Cause: as above; in addition `MulticolSlicePlan.swift` and
`MulticolRunFragmentMeasure.kt` know only the box's own height, and no code
places a second row of columns.

Fix, part to take: with `column-wrap: nowrap`, use `column-height` as the
column height H and let extra columns overflow sideways. This needs the
overflow columns of 57.23b, so do it after that.
Part to leave: rows of columns. `column-wrap: auto` wraps when `column-height`
is set, so every other test needs them, and 009 needs rows, text lines and
column rules at once.

Reach: 1 document for the first part (005). 13 for the second; 23 of their 26
native cells pass today (failing: 005 iOS, 009 iOS, 009 Android). Closest to
the line: 002 Android, .9600, with red in the picture.

Cells: 005 iOS, simulated .9974, p 0.55. 009 iOS and Android, simulated .9832
and .9824, p 0.1 without the rows. False passes: 005 Android.

Risk: low for the first part. Leave 001 and 010 alone.

Tests: plan test for 005, refusal when wrapping would apply.

## 57.4 The extractor stops at level five

Pictures:
- css-color/clip-opacity-out-of-flow: only the yellow square is there; the
  blue band and the green band are missing on all three platforms.
- css-break/block-end-aligned-abspos-with-overflow: both squares are missing
  on all three. Web passes at .9784 with an empty picture.
- css-anchor-position/anchor-position-multicol-nested-001: the tall green bars
  are missing, only the corner squares are drawn. Web passes at .9742.

Cause (confirmed): `extractBodyTreeNested(html, maxDepth = 5)` in
`tools/titan/extract-fixture.mjs` (line 4289, cut at line 4465). The same
number is written separately in `tools/titan/bidi-bake.mjs` (line 1249) and
`tools/titan/post-load-extract.mjs` (lines 1004 and 1747). All must move
together, or the browser bake and the static walk stop agreeing on nodes.

Fix: one shared constant, 12, used at all four places, and a logged note when
a document is still cut.

Reach (correction): 7 scored documents are cut, not 13. Counted by running the
extractor's own walker at depth 5 and 12 over all 1373 scored tests.

| test | nodes at 5 / 12 | web | iOS | Android |
|---|---|---|---|---|
| anchor-name-multicol-003 | 14 / 19 | P 1 | P .9804 | P .9598 |
| anchor-position-multicol-004 | 17 / 19 | P .9897 | P .9712 | P .9687 |
| anchor-position-multicol-nested-001 | 18 / 30 | P .9742 | f .9704 | f .9688 |
| block-end-aligned-abspos-with-overflow | 6 / 8 | P .9784 | f .9770 | f .9761 |
| clip-opacity-out-of-flow | 5 / 7 | f .9271 | f .9271 | f .9271 |
| position-absolute-005 | 6 / 9 | P 1 | P .9991 | P .9984 |
| selectors/dir-style-01a | 20 / 30 | P .9999 | P .9889 | P .9748 |

14 of the 21 cells pass today. One is within 0.01 of the line:
anchor-name-multicol-003 Android, .9598, a red picture.
The count uses the plain walk without the inline-merge option; repeat it as a
diff of all documents before landing.

Cells:
- clip-opacity web 0.85: the browser does the rest.
- clip-opacity iOS 0.35, Android 0.25. The two boxes must leave the inner clip
  but keep the 50 % opacity. If they stay clipped at 200 px the score is .9604
  on both, but Android trips the colour flag. If they are lifted out and lose
  the opacity, the colours are wrong.
- block-end-aligned iOS and Android 0.4 each. A right picture scores .9986 and
  .9977. The likely first result is a green square left uncut at the bottom of
  column one: .9662 and .9653, which would pass and still be wrong.
- nested-001 iOS and Android 0.15 each: two levels of nested columns.

False passes made right: block-end-aligned web and nested-001 web.
anchor-position-multicol-004 web is also incomplete today and may improve.

Risk: medium. dir-style-01a has nested spans whose text is shown today through
a flattened run; with real nodes the natives may draw the text differently.
If it moves, look there first. position-absolute-005 is all plain boxes, low
risk.

Tests: a seven-level tree; equality of the limit across the three files; the
log line for a cut.

## 57.37a Columns balance and cut by painted extent

Pictures:
- css-multicol/column-balancing-with-span-and-oof-001: a 50 x 200 green strip
  instead of a 100 x 100 square, both natives.
- css-multicol/column-balancing-with-span-and-oof-002 (not in the queue): a
  50 x 100 half square on both natives. Passes at .9718 and .9709.
- css-break/abspos-in-offset-relpos: right half red on both. Passes at .9706
  and .9966.

Cause (confirmed): the balance step uses the child's own height.
- Android `MulticolSegmentSlices.plan` returns null when the crossing child has
  no `explicitBlockSize`; the absolute box adds nothing to T.
- iOS `MulticolSlicePlan.provenHeights` refuses a child whose painted extent
  differs from its flow height, and `MulticolInkExtent` has no `Position` in
  its allow-list, so a relative child with an absolute box is never proven.
- In offset-relpos the first child has height 0 with 200 px of content; the
  second is shifted by `top: 25px`. Both are refused for the same reasons.

Fix: let the extent proof admit (a) a relative child with px offsets, (b) an
absolute child with a px height and a px `top`, or no `top` when its static
position is proven. Such a box adds to the painted extent only, never to the
flow. Balance with the larger of the two, keep the flow position by the flow
height. Android needs a twin of `MulticolInkExtent`, since Compose reports only
the measured size.

Files: iOS `MulticolInkExtent.swift`, `MulticolSlicePlan.swift`. Android a new
`columns/MulticolInkExtent.kt`, `MulticolSegmentSlices.kt`,
`MulticolRunFragmentMeasure.kt`, `sizing/ZeroHeightOverflow.kt`.

Reach: 31 scored documents have a column box with a positioned child or
grandchild. The intended change is 3 documents (6 native cells: 2 failing,
4 false passes). The other documents must be pinned as unchanged. The ones that
sit closest are abspos-in-opacity-001 to 003, block-end-aligned-abspos-nested,
anchor-position-multicol-011 and 012, anchor-position-multicol-colspan-003 and
abspos-after-spanner. Thin native passes in that set:
anchor-position-grid-001 Android .9553, anchor-name-multicol-003 Android .9598
(both red pictures).

Cells: 001 iOS 0.6, simulated .9992. 001 Android 0.5, simulated .9984.
False passes made right: 002 on both natives, offset-relpos on both. The last
two are the least sure, because the Android zero-height squeeze must also be
lifted inside the strip.

Risk: medium, shared column plan. Admit by explicit shape, not by removing the
refusal.

Tests: extent tests for the three shapes; refusal tests for the documents named
above.

## 57.37b block-in-inline-011

Picture: mostly red on both natives. iOS fails at .934, Android passes at .976:
the Android cell is a false pass the queue does not list.

Cause (partly traced): the boxes have `contain: size` and may not be cut. They
are 100 px tall in 70 px columns, sit in a span without a height, and a floated
wrapper has height 0. Both plans refuse; whole children then stack. The right
picture needs boxes that overflow their column uncut.

Fix: a rule for boxes that must not be cut, with overflow past the column
bottom. New behaviour in both plans.

Cells: iOS 0.2, simulated .9974. False passes: Android 1.
Verdict: skip. One cell for a new mechanism.

## 57.37c abspos-multicol-in-second-outer-clipped, Android

Picture: the right quarter of the square is red. iOS is right.

Cause: not traced. The missing part is the in-flow box with
`margin-left: auto; width: 50%`. `autoMarginAlignment` in
`ComponentRenderer.kt` (line 5335) does accept that shape (left auto and any
declared width), so the simple explanation "auto margins are not handled" is
wrong. What remains is that the wrapper is skipped or measured differently
inside a cut column with an absolute sibling. This needs a device probe.

Verdict: skip as a planned item. One false pass, no failing cell. Good filler
for whoever works in this code on a device.

## 57.41 Anchored boxes in columns

Pictures: anchor-position-multicol-002: the reference cuts the anchored boxes
at the column edges; the natives draw single rectangles over a red box. 007
iOS: a red box below. anchor-position-grid-001 iOS: one uncut box. Android
passes 007 at .952 and grid-001 at .9553, both with red.

Cause (confirmed): `tools/titan/post-load-extract.mjs` (lines 627 and 656)
reads `getBoundingClientRect` and writes one rectangle per element. For a box
in several columns that is the box around all pieces, so the natives receive
numbers from which the pieces cannot be recovered.

Fix: record the pieces (`getClientRects`) and carry them on the wire, or keep
the anchor functions and resolve them in the runtimes. Both are large.

Cells: ios 002, android 002, ios 007 (and ios grid-001): 0.1 or less with
anything small. The two thin Android passes would be at risk.

Verdict: skip. Design work first.

## 57.48 (part) Columns do not split a grid

Picture: css-multicol/balance-grid-container. The reference moves the third
grid row to column two. Both natives keep it under the address, and
"Relevant Countries" runs into "Ireland" instead of wrapping.

Cause (confirmed): neither native column folder has a grid path. A grid child
is one unbreakable piece.

Correction to the queue: a right layout does not pass. The third row was moved
to column two, wrapped, and the last line pulled up, in both captures: iOS
.9330, Android .9413. The rest of the gap is the typeface. The page asks for
`sans-serif`; the reference and web draw it in another face than the natives.
So this item turns no cell before that is solved.

Reach: 1 document. Verdict: skip.

## Seen on the way, not in the queue

A scan of css-break and css-multicol for pictures with red where the reference
has none found these native false passes outside the items above:

- balance-break-avoidance-000 and 001, both natives (.9973, .9966). A box with
  `break-inside: avoid` is cut into columns, so 75 % and 50 % of the square is
  red. `MulticolSpannerFlow.engages` on Android does not look at `BreakInside`.
  It looks like a small fix with 4 false passes. The other two column documents
  with that property (baseline-002, break-inside-avoid-child) pass and declare
  a height. The iOS condition was not traced.
- background-image-003 to 006, box-decoration-break-clone-001 and 002,
  block-in-inline-000, block-in-inline-009: both natives.
- block-in-inline-001 to 003 and as-column-flex-item: Android only, iOS right.
- abspos-autopos-contained-by-viewport-000: both; 001: iOS.
