# Wave 57 mining: tables, fieldset, grid

Items 57.18, 57.34, 57.35, 57.36, three pages of 57.48, one page of 57.51 and
the Tables line of 57.53. Base: campaign/wave57 at f7de2bb7, run wave56-final
(web 1326/1373, iOS 1252/1362, Android 1248/1362).

Nothing was built or run. Causes come from reading the code. Reach comes from
the recorded documents. "Simulated" means: the corrected region was painted into
a copy, with the native's own text where that matters, and scored with
`diffWebVsRef`. A simulation shows that a right picture passes. It does not show
that the code will produce it. "False pass" = passes with a wrong picture.

C = runtimes/compose/src/main/java/com/styleconverter/runtime
I = runtimes/swiftui/Sources/StyleConverterRuntime

## Overview

| id | what | verdict | effort | failing cells, summed probability | false passes made right |
|---|---|---|---|---:|---:|
| 57.34b | auto-fit columns, auto row takes the grid height | take | medium | 2 cells, 1.5 | 4 |
| 57.36 | fieldset frame with a legend (with 57.34a) | take | large | 8 cells, 4.6 | 2 (likely) |
| 57.34a | `contain: inline-size` width axis | take | small | 0 alone; needed by 4 cells of 57.36 | 6 |
| 57.48a | fixed table height and columns | take | small | 2 cells, 1.6 | 0 |
| 57.48b | calc() height table | take-part | medium | 2 cells, 0.9 | 0 |
| 57.18 | grid area for absolute children | take | medium | 1 cell, 0.15 | about 50 |
| 57.53a | no demo grid lines in WPT capture (Android) | take | small | 0 | about 10 |
| 57.51 | percent-height scroller in a table cell | take | small | 0 | 2 |
| 57.35a | cell spans and border conflicts, cells/rows/table | take-part | large | 2 cells, 0.9 | 2 |
| 57.35b | the floated-tables page | skip | large | 2 cells, 0.15 | 0 |
| 57.48c | display: table-cell page | skip | medium | 2 cells, see text | 0 |
| 57.53b | rest of the Tables line | skip | small | 0 | 0 |
| 57.36w | web: fieldset border colour | take | small | 0 | 1 (web) |

## 57.18 An absolute child of a grid ignores its grid area

Picture: the teal boxes sit against the edges of the whole grid, 2 to 3 px away
from their own cell. `safe end` does not fall back to the start. Vertical items
use the horizontal axes.

Cause (confirmed): `AbsposGridStaticPosition.staticOffset` (iOS, called from
`ComponentRenderer.swift` about line 2340) and the `absposStaticSpecs` overlay in
`GridRenderer.kt` (lines 345-420 and 805) align in the whole content box and
never read the child's grid lines. In Compose the inline spec always has
`safe = false`; `justify-self: safe end` arrives as
`{"type":"raw","value":"safe end"}` and nobody reads it.

Correction to the queue: it also covers children with insets, because the grid
area is their containing block (css-grid-1 section 9.1). That adds
- css-anchor-position/anchor-position-grid-001: ios **f 0.907** (a failing cell
  the item does not list), android P 0.9553 with red visible (false pass).
- css-anchor-position/anchor-position-grid-002: ios P 0.962, android P 0.9603,
  green square at the grid origin instead of 50,30 (two false passes).

Fix, both natives:
1. A pure helper: area rectangle from px tracks and numeric lines. An `auto`
   line means the padding edge. No lines: return today's box unchanged.
2. Use that rectangle for the static position and for insets.
3. Read the raw `safe end` value, and honour `safe` on the inline axis.
4. Swap the axes for a vertical child or container (8 vertWM tests).
5. `normal` and `stretch` mean start here. `GridAbsposPartitionTest` K3b pins the
   wrong `normal` and must turn.

All tracks and lines in the family are plain numbers, so the helper needs no
track solver.

Files: C/layout/grid/GridRenderer.kt, C/layout/grid/ItemPlacementExtractor.kt, a
new C/layout/grid/ helper; I/StyleEngine/layout/grid/AbsposGridStaticPosition.swift,
I/StyleEngine/layout/flexbox/AbsposStaticAlignment.swift, I/Renderer/ComponentRenderer.swift.

Reach: 48 documents have an absolute child of a grid. 28 of them have grid lines
on the child: 26 staticpos tests and the two anchor tests. The other 20 or so pass
and stay as they are if step 1 returns the content box.
Passing cells within 0.01 of the line: anchor-position-grid-001 android 0.9553,
grid-abspos-staticpos-align-self-img-001 ios 0.9563.

Cells: anchor-position-grid-001 ios, p 0.15. Simulated with the frame moved to
the right area: 0.9331, still a fail, because iOS also keeps the box whole where
the reference splits it over two columns. With that fixed too it would score
0.998. False passes made right: about 50 (26 tests on two natives, less a few
image cases, plus the three anchor cells).
On iOS the image children never align at all, because the child size is unknown
there. That is an extra gap; expect it to stay.

Verdict: take, medium. Honesty only.
Risk: low outside the 28 documents.
Tests: the helper on `2px 20px 2px / 3px 14px 3px`, area 2/2/3/3; auto line;
raw `safe end` with overflow; vertical child; K3b turned.
Not in this fix: css-flexbox/align-self-003 and -009 (a negative block margin). It
is another cause and I did not open those pictures.

## 57.34 `contain: inline-size`

Correction to the queue: the missing width axis explains none of the six failing
cells on its own. The four fieldset and legend cells need the fieldset frame
(57.36) as well. The two auto-fit cells have a different cause.

### 57.34a The width axis

Picture: contain-inline-size-flex and -grid draw a large red-edged box 200 px
wide where the reference has a green 100x100 square. contain-inline-size-intrinsic
has the wrong widths.

Cause (confirmed): `SizeContainment.axes` (`C/performance/SizeContainment.kt`,
`I/StyleEngine/performance/SizeContainment.swift`) returns nothing unless `size`
or `strict` is present, and it also leaves when a `contain-intrinsic-*` value is
declared.

Fix: for `inline-size`, report an inline content size of 0, or the px
`contain-intrinsic-inline-size`. Only for boxes that shrink to fit. For a vertical
writing mode the inline axis is the height.

Files: the two files above; the callers (`C/core/renderer/ComponentRenderer.kt`
line 1712, `I/Renderer/ComponentRenderer.swift` line 1358) if the axis type grows.

Reach: 11 documents declare it. Correct today and to be watched:
contain-inline-size-bfc-floats-001/-002 (ios 0.998, android 0.997) and -flexitem.
Thin false passes: -flex ios 0.9535 / android 0.9528, -grid ios 0.9535 / android
0.9528. The right picture scores 0.997 (simulated), so these get safer.
Cells: no failing cell alone. Six false passes become right (flex, grid and
intrinsic on both natives); intrinsic is the least sure, its second box is vertical.

Verdict: take, small. Do it with 57.36.
Tests: the axis per writing mode; intrinsic size; a definite width is unchanged.

### 57.34b Auto-fit columns and stretched auto rows

Picture: contain-inline-size-grid-auto-fit is blank under the text where the
reference has a green 100x100 square.
contain-inline-size-grid-stretches-auto-rows and
-grid-indefinite-height-min-height-flex-row draw only the top 50 px of the square.

Cause (confirmed):
- `repeat(auto-fit, minmax(0, 1fr))` reaches the runtimes as raw text, because
  `GridTemplateColumnsPropertyParser.isComplexExpression` tests
  `value.contains("max(")`, which every `minmax(` satisfies. Both natives then
  make an auto track (`GridRenderer.parseColumnTracks`,
  `GridExtractor.parseTrackExpr`), which is 0 wide for an empty item.
- The grid has no declared width, so neither native treats its width as definite,
  though a block-level grid fills its container.
- Neither native gives an auto or fr row the free height of the container
  (`GridPlacedGrid`, `CSSGridLayout`; css-grid-1 section 11.8).

Fix, both natives: read auto-fit with minimum 0 as one fr column per item in the
flow (section 7.2.3.2 collapses the empty ones); treat a block-level grid with fr
columns as definite in the composed capture; let one auto or fr row take the px
`height` or `min-height`. Leave the converter alone: a change there moves wire
goldens, and only two documents carry such text.

Files: C/layout/grid/GridRenderer.kt, C/layout/grid/GridLayoutExtractor.kt,
I/StyleEngine/layout/grid/GridExtractor.swift, GridTrackMath.swift,
CSSGridLayout.swift, I/Renderer/ComponentRenderer.swift.

Reach: grids with fr columns and no width: this test and
css-multicol/balance-grid-container (fails on both natives). Grids with a px
height and a non-px row: 14 documents, 12 scored, the rest pass. Nearest to the
line: css-grid/img-intrinsic-size-contribution-001/-002 at 0.9613.

Cells: contain-inline-size-grid-auto-fit ios p 0.75, android p 0.75. Simulated
0.9992 and 0.9984. Four false passes become right (the two row tests, both
natives; today ios 0.9721, android 0.9713).

Verdict: take, medium.
Risk: the row rule must respect `align-content` and must not touch grids with
several auto rows. The two img-intrinsic cells are the ones to check first.
Tests: track text to columns with 1 and 3 items; row height with `height` and
`min-height`; a grid with two auto rows is unchanged.

## 57.35 Cell spans and border conflicts

Pictures:
- border-conflict-resolution. iOS: the "hello" cell is only as wide as its text,
  and the losing red and dotted borders are drawn. Android: the first cell of each
  row fills the row and the other columns are gone.
- CSS2/borders/border-conflict-style-107. iOS: one tall red and green stack.
  Android: full-width red and green bars. The reference: small tables, four in a
  row, with no red.
- colspan-004: the green square is 110 px wide on iOS and 105 on Android.

Cause (confirmed): no native code reads `colspan` or `rowspan` for tables.
`CollapsedTableGeometry.overlap` works only when all cells share one border and
neither the table nor the rows have one. In Compose `TableApplier.TableCell` gives
an auto-layout cell no width rule and its content fills, so the first cell takes
the whole row (`TableCellHug` serves the anonymous body table only).

### 57.35a Spans, column widths, conflicts between cells, rows and table

Fix, both natives: read the spans; build one column plan (max-content of the
one-column cells, then widen for spans); decide each shared edge by CSS 2.1
section 17.6.2.1 (hidden, then wider, then style order, then cell over row over
table); hand each cell the winning borders at half width. In Compose, let cells of
a real auto-layout table hug their content.

Files: C/table/ (TableApplier.kt, TableCellHug.kt, CollapsedTableGeometry.kt, a new
conflict file), C/core/renderer/ComponentRenderer.kt;
I/Renderer/TableSeparatedLayout.swift, CollapsedTableGeometry.swift, ComponentRenderer.swift.

Reach: spans occur in 3 documents: this test, colspan-004 and
border-collapse-rowspan-cell (passes, ios 0.9985, android 0.9951). Tables with
two or more auto-width cells in a row: 7 documents. Two pass and must not move:
baseline-empty-cell-001 and percentage-sizing-of-table-cell-children-006.

Cells: border-conflict-resolution ios p 0.45, android p 0.45. Simulated with the
right frame and the native's own text: 0.9925 and 0.9965. Many edges must be right
at once, hence the low number. colspan-004: two false passes become right
(simulated 0.997).

Verdict: take-part, large. The Compose hug rule is worth doing first; 57.48b needs
it too.
Risk: high, this is the shared collapsed-table code.
Tests: the conflict order as a pure table of cases; a span of 4 over 4 columns; a
row span; the 7 documents above as unchanged or intended.

### 57.35b border-conflict-style-107

Needs all of 57.35a, plus conflicts with columns, column groups and row groups,
plus floated tables that share a row, plus shrink-to-fit. Cells: ios p 0.10,
android p 0.05. Verdict: skip.

## 57.36 There is no fieldset box with a legend in its border

Picture: plain lines, or a full rectangle with the legend inside it, where the
reference cuts the legend into the top edge.

Cause (confirmed): neither native has any fieldset code. Web uses the real tags.

Fix, both natives, for `meta` tag `fieldset` (HTML standard, section 15.3.13):
- UA values where the author set none: margin 0 2px, padding .35em .75em .625em,
  border 2px groove.
- The rendered legend is the first `legend` child after `display: contents` is
  flattened. It is drawn first even when other content precedes it. It shrinks to
  its content and has padding 0 2px.
- The top border is drawn at (legend height - border width) / 2, with a gap as wide
  as the legend's margin box. Content starts below
  max(border width, legend height).

Files: a new fieldset file under C/borders/ and I/StyleEngine/borders/, hooks in
both ComponentRenderer files. The groove painter exists
(`C/borders/sides/BorderSideApplier.kt`).

Reach: 10 documents have a fieldset.

| document | ios | android | today |
|---|---|---|---|
| css-contain/contain-inline-size-fieldset | f 0.8686 | f 0.8268 | wrong frame and width |
| css-contain/contain-inline-size-legend | f 0.8535 | f 0.8427 | wrong frame and width |
| css-display/display-contents-fieldset-nested-legend | f 0.9451 | f 0.9453 | no frame, wrong order |
| css-display/display-contents-dynamic-fieldset-legend-001 | f 0.7224 | f 0.5239 | 23 fieldsets, legends inside |
| css-display/display-contents-fieldset-002 | f 0.6092 | f 0.4785 | more faults |
| css-anchor-position/anchor-fieldset-001 | P 0.9628 | P 0.9629 | false pass, legend inside |
| css-position/position-absolute-semi-replaced-stretch-other | f 0.4782 | f 0.4686 | other cause |
| display-contents-dynamic-generated-content-fieldset-001, display-contents-fieldset, css-position/position-absolute-fieldset | P | P | no legend; must not move |

Cells (simulated with the reference frame and native text where it could be moved):
- contain-inline-size-fieldset: ios p 0.60, android p 0.60 (0.9956 / 0.9926).
  Needs 57.34a.
- contain-inline-size-legend: ios p 0.60, android p 0.55 (0.9983 / 0.9971). Needs
  57.34a.
- display-contents-fieldset-nested-legend: ios p 0.70, android p 0.70 (0.998).
- display-contents-dynamic-fieldset-legend-001: ios p 0.45, android p 0.40 (0.987 /
  0.986; one pixel of drift over the whole page costs 0.015 and still passes).
- display-contents-fieldset-002: not predicted. It also lacks its after-text and
  misplaces its before-text.
anchor-fieldset-001: the legend becomes right on both; its marker stays missing.

The queue expects one test. Four look reachable. They are not independent: a wrong
frame loses all of them.

Verdict: take, large, together with 57.34a.
Risk: three passing fieldsets without a legend. The UA values must yield to any
authored or baked value (the dynamic test has baked px sizes).
Tests: legend choice through `display: contents`, legend after other content, no
legend, gap position with a border thicker than the legend, authored padding.

### 57.36w Web: the frame colour of contain-inline-size-fieldset

Web passes at 0.9609 with a pale grey frame where the reference is black.
`border: 20px solid` leaves the colour out, but a shorthand resets it to
`currentcolor` (css-backgrounds-3 section 3.4), so the browser's fieldset colour
wins. Fix: in the web renderer, for a `fieldset` with declared border styles and no
border colour, write `currentcolor`. Reach: 2 documents, this one and
css-position/position-absolute-fieldset (web P 0.999, look at it).
File: apps/web-harness/src/sdui/ComponentRenderer.tsx or the web border applier.
One false pass becomes right. Verdict: take, small.

## 57.48a Fixed table height: css-contain/contain-content-004

Picture: the reference has four white 100x100 cells in blue lines. The natives draw
two rows 20 px high and fill the rest blue. On iOS the first cell is also as wide
as the table, and the second column lies outside it.

Cause (confirmed): `TableSeparatedLayout` (iOS) measures cells without a column
plan and spreads no height. `RenderTableContent` (Compose) spreads no height
either. The table has `table-layout: fixed`, 206x206 px and only auto cells.

Fix: a pure rewrite before layout, in the style of
`CollapsedTableGeometry.withHalvedOwnBorder`. For a separated, fixed-layout table
with px width and no cell or column widths, each column is (width - spacing) / n
(section 17.5.2.1). For a px height with only auto rows, the free height is shared
out over the rows (section 17.5.3).

Files: a new small file in C/table/ and in I/Renderer/, plus the calls in both
ComponentRenderer files.
Reach: one document has this shape. No passing cell changes.
Cells: ios p 0.80, android p 0.80. Simulated 0.9933 and 0.994.
Verdict: take, small. Risk: low. Tests: 2x2 with spacing 2; a row with a height, or
a cell with a width, declines the rewrite.

## 57.48b Table with calc() heights: css-values/calc-height-table-1

Picture: the reference has two columns and two rows of cells 500 px high, thin grey
borders, text in the vertical middle. iOS: the text is at the top, borders are black,
and the page stops at 600 px because the second row overflows. Android: the page is
the right height, but the text is at the top, borders are black and the second
column has no width.

Causes (confirmed by reading and by the picture):
1. iOS takes the height of the row group and row as fixed. For tables a height is a
   minimum (section 17.5.3).
2. Android: the first cell fills the row (see 57.35a).
3. Both: the UA rule `vertical-align: middle` for cells is not applied.
   `TableSeparatedLayout` says so in a comment. Compose centres, but the cell fills
   the height, so the centring has no effect.
4. Both: the table presentation bake in tools/titan/extract-fixture.mjs writes border
   width and style but not the grey UA colour.

Simulated on the right frame: text at the top alone 0.987; black borders alone
0.9624; both together 0.9519, too thin. So 1, 2 and 3 are needed and 4 is not.

Fix: 1 on iOS, 2 on Android, 3 on both. Leave 4: that bake touches 24 documents.
Files: I/Renderer/TableSeparatedLayout.swift, I/Renderer/ComponentRenderer.swift,
C/table/TableApplier.kt, C/table/TableCellHug.kt, C/core/renderer/ComponentRenderer.kt.
Reach: calc() heights occur in this document only. Px heights on row groups occur in
8 more, all passing; heights on cells in about 28 with content. In most the cell is
as tall as its content, so centring moves nothing. Check first:
css-tables/collapsed-border-paint-phase-002 android 0.9534, ch-units-vrl-005/-006
android 0.9602, abspos-container-change-dynamic-001 android 0.9654.
Cells: ios p 0.45, android p 0.45.
Verdict: take-part, medium. Risk: medium, because of centring in passing tables.
Tests: a row group height below its content; a centred cell; explicit
`vertical-align: top`.

## 57.48c Display: table-cell page: CSS2/css21-errata/s-11-1-1b-005

Picture: the reference has a line of text and a black 20x20 square. All platforms
miss the square. Web puts the text 8 px too far left (P 0.9658, a false pass). iOS
shows only the tops of letters. Android draws the text 16 px too high.

Causes: the extractor folds `html` and `body` into one root box and keeps html's
white background, so body's black is lost. iOS also clips the text by the body's
`overflow: hidden`, which belongs to the viewport (css-overflow-3 section 3.3).
Android gives an absolute `p` no UA margin; `UaPositionedHeadingMargin` covers
headings only.

What each fix gives: with only the native faults fixed, the picture equals the web
one and scores 0.9658 (simulated). Both cells would then pass, but as false passes:
the square, which is what the test is about, would still be missing. The right
picture needs html and body kept apart in the extractor. This is the only scored
document that declares a background on both.

Verdict: skip. If it is taken, start with the extractor. Native fixes alone would be
p 0.7 on iOS and 0.6 on Android, and I do not count them as wins.
Reach of the iOS clip: about 28 documents have a hidden or scrolling body, nearly all
pass. An absolute `p` without a margin occurs in two documents; the other
(s-11-1-1b-006) already draws its text in the right place, so a margin rule could
break it.

## 57.51 Scroller in a table cell: percentage-sizing-of-table-cell-007

Picture: the green box is 200 px high on both natives; the reference has 100.
Cause: a scroll container with a percent height in a cell without a height counts as
its minimum height, or 0, when the row is sized (css-tables-3, row layout). The
natives use its full content height.
Fix: in such a cell, drop the percent height of the scroll container and give it its
px `min-height`, or 0, as its height.
Files: a small rewrite in C/table/ and I/Renderer/, beside `AnonymousTableFixup`.
Reach: one document. children-003 to -006 look alike, but their cells have a height,
so the rule must decline there (they pass at 0.9974 / 0.9955).
Cells: none fail. Two false passes become right (P 0.9558 today, close to the line;
simulated 1.0).
Verdict: take, small. Risk: low.
Tests: this shape; a cell with px or percent height declines; `overflow: visible`
declines.

## 57.53 Tables line

### 57.53a The demo grid lines (Android)

Picture: thin black or grey lines around cells that have no border. Seen on
anonymous-table-cell-margin-collapsing, percentage-sizing-of-table-cell-children-003
to -006, background-clip-001, collapsed-border-remove-row-group,
td-different-subpixel-padding-in-same-row-vertical-rl and
extra-height-given-to-all-row-groups-001.
Cause (confirmed): `TableApplier.TableCell` paints a demo stroke in the separated
model unless the caller opts out, and the caller opts out only for a real `<table>`
without a declared display. The collapsed branch always draws right and bottom lines
when no overlap is known. No CSS rule asks for either.
Fix: in WPT capture, paint neither.
Files: C/table/TableApplier.kt, the call in C/core/renderer/ComponentRenderer.kt
(about line 2804). Compose only.
Reach: every table on Android whose cells reach `TableCell`. I erased unwanted dark
runs in the Android captures of all tables: every score went up, none down. For
example td-different 0.9609 to 0.9787, collapsed-border-remove-row-group 0.9972 to
0.9996, background-clip-001 0.9949 to 0.9967. Some of those runs are other faults,
so read this as "safe", not as a gain.
The comment in `TableApplier` says border-conflict-resolution and
border-collapse-empty-cell were measured with the collapsed lines. The first goes
from 0.8391 to 0.8416 without them. Check border-collapse-empty-cell.
Cells: none turn. About 10 false passes become right.
Verdict: take, small.
Tests: capture paints no stroke in either model; the product default is unchanged.

### 57.53b The rest

Half borders on root and out-of-flow tables (iOS), gap colouring in
`TableRowBoxes.paint`, and mixed content in `AnonymousTableFixup`: I found no scored
document that reaches any of them. Verdict: skip.

## Other wrong pictures seen, not in the queue

All of these pass today.
- css-tables/box-shadow-001, both natives: a red bar inside the green square. The
  inset shadow on a collapsed cell does not cover the background. Cause not traced.
- collapsed-border-paint-phase-001: half red on iOS, a red strip on Android.
- collapsed-border-paint-phase-002 android 0.9534: a red square, green far right.
- position-relative-008 ios 0.9558: a red square, the green one 100 px too low.
- caption-relative-positioning, web and iOS: red lines.
- hanging-scrollable-001, all platforms: a red X.
- display-contents-td-001: stacked letters on web, only "P" on Android.
- absolute-tables-008, -010, -011, both natives: boxes too wide.

## Dependencies

- 57.36 and 57.34a: four cells need both.
- 57.35a and 57.48b share the Compose rule that cells hug their content.
- 57.35a, 57.48a, 57.48b, 57.51 and 57.53a all edit the table code of the same files.
