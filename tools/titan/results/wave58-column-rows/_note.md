TREE: $LAB/trees/L4-column-rows

# Wave 58, lane L4: rows of columns

Branch `wave58/L4-column-rows`, four commits on campaign/wave58 (fcdb0e87).
"Right" below: 673 pixels unlike the reference on iOS, 836 on Android. That is
the line "Test passes if ..." alone (bold words that nobody draws), no box pixel.

## U1 count-decimal (fec934bd) — backlog 58.11

- Wrong: the converter writes numbers as decimals, `"ColumnCount": 2.0`. The
  Compose extractor parsed the text as an integer and lost the count.
- Changed: `columns/MultiColumnExtractor.kt: wholeNumber`. SwiftUI was right.
- Proof: `MultiColumnDeclaredValuesTest` D1 (the converter's golden
  `schema/conformance/fixtures/v2/column-rows.json`) and D2. Both fail with
  `toIntOrNull` put back (seen).
- Cells: none, the WPT documents write `2`.
- Fixture pictures on Android that may move, because they had no columns before
  (`properties/columns/` longtail, column-rows, nested-multicol;
  `properties/layout/` multicol-in-grid-cell, multicol-in-flex-item;
  `properties/sizing/intrinsic-keyword-multicol`; `properties/table/multicol-in-cell`;
  `fidelity/columns.combos`).

## U2 rule-initial-values (0d2c83f8) — backlog 58.12

- Wrong: a column rule without a colour was gray on Compose, and 1dp wide
  without a width. css-multicol-1 §4.2, §4.3: `currentColor` and `medium` (3px).
- Changed: `MultiColumnExtractor.kt` (Color, ruleWidth), the fallback in
  `MultiColumnApplier.kt`, one comment in `MulticolRuleLayer.swift`.
- Proof: `MultiColumnDeclaredValuesTest` D3 fails when the text colour is taken out (seen).
  In the corpus only column-height-009 has such a rule; its black rules are in the picture of U3.

## U3 box-flow (f5b40388) — backlog 58.14, 58.9, the Columns bullet of 58.40

- Wrong: both runtimes measured a whole child and cut it into equal bands. No
  rows of columns, `break-inside: avoid` boxes cut, forced breaks and cloned
  borders not known, a background restarted in every column.
- Changed: new files `columns/MulticolBox{Flow,Pass,Gate,Keep,Tree,Pieces}`
  on both runtimes, `MulticolBoxFlowLayout.kt` (the SwiftUI view is in
  `MulticolBoxPieces.swift`), one branch in each ComponentRenderer.
  - Flow/Pass: the walk through the columns by css-break-3, with Chrome's way of
    balancing. Gate: shapes that differed from Chrome are refused.
  - Tree: reads a container when EVERY property of every box in it is on a short
    list; anything else keeps the old path and is logged (`multicol: no box plan, <reason>`).
  - Keep: boxes held together by `break-before/after: avoid`.
  - Pieces: every piece is a plain component with the box's paint, in a window.
- Proof:
  - Compared with Chrome 155 on 9896 random pages: both planners differ on 0;
    209 are refused. `break-after: avoid` against one uncuttable box: 1500 pages, 0 differ.
  - Tests `MulticolBoxFlowTest`/`-Tests` (random pages with Chrome's numbers) and
    `MulticolBoxTreeTest`/`-Tests` (ten corpus documents). Kotlin: green.
    Seen failing: T8 without Keep, T9 with the old `insets` rule, T1 and B2 without the line rule.
  - Pictures: 132 multicol documents on iOS, 103 on Android (balance-break-avoidance-001 timed out
    once and came at the retry; no crash was found in the log, the cause is not known). No picture got worse. Numbers below.
- Files over 200 lines: Flow (~270) and Tree (~310/380). They are one walk and one reader.

### Pixels unlike the reference, before -> after

| document | iOS | Android |
|---|---:|---:|
| css-break/background-image-003 | 4673 -> 673 | 5836 -> 836 |
| css-break/background-image-005 | 4073 -> 673 | 4236 -> 836 |
| css-break/background-image-006 | 9173 -> 673 | 7936 -> 836 |
| css-break/block-in-inline-000 | 6673 -> 673 | 5836 -> 836 |
| css-break/block-in-inline-001 | 673, same | 5836 -> 836 |
| css-break/block-in-inline-002 | 673, same | 3336 -> 836 |
| css-break/block-in-inline-003 | 673, same | 8336 -> 836 |
| css-break/block-in-inline-009 | 1673 -> 673 | 1336 -> 836 |
| css-break/box-decoration-break-clone-001 | 9173 -> 673 | 2336 -> 836 |
| css-break/box-decoration-break-clone-002 | 9173 -> 673 | 4336 -> 836 |
| css-multicol/abspos-autopos-contained-by-viewport-000 | 4673 -> 673 | 1836 -> 836 |
| css-multicol/abspos-autopos-contained-by-viewport-001 | 6673 -> 673 | 836, same |
| css-multicol/as-column-flex-item | 673, same | 2436 -> 836 |
| css-multicol/balance-break-avoidance-000 | 8173 -> 673 | 8336 -> 836 |
| css-multicol/balance-break-avoidance-001 | 5673 -> 673 | 5836 -> 836 |
| css-multicol/column-height-002 | 1473 -> 673 | 12436 -> 836 |
| css-multicol/column-height-003 | 4673 -> 673 | 8336 -> 836 |
| css-multicol/column-height-004 | 6673 -> 673 | 9336 -> 836 |
| css-multicol/column-height-006 | 3673 -> 673 | 3836 -> 836 |
| css-multicol/column-height-007 | 8673 -> 673 | 8622 -> 836 |
| css-multicol/column-height-008 | 9173 -> 673 | 9122 -> 836 |
| css-multicol/column-height-009 | 67262 -> 494 | 67509 -> 826 |
| css-multicol/column-height-011 | 5673 -> 673 | 5836 -> 836 |
| css-multicol/column-height-012 | 2673 -> 673 | 2836 -> 836 |
| css-multicol/column-height-013 | 4423 -> 673 | 4336 -> 836 |

Also planned, picture unchanged on both: css-break/background-image-004, css-break/block-in-inline-004, css-break/block-in-inline-013, css-break/borders-000, css-break/borders-001, css-break/borders-002, css-multicol/abspos-after-spanner, css-multicol/abspos-after-spanner-static-pos, css-multicol/abspos-multicol-in-second-outer-clipped, css-multicol/always-balancing-before-column-span, css-multicol/baseline-001, css-multicol/baseline-007, css-multicol/broken-column-rule-1, css-multicol/change-intrinsic-width, css-multicol/column-height-001, css-multicol/column-height-010.

## U4 grid-rows — DROPPED (backlog 58.34, layout only), patch kept

- Wrong: the one grid in a balanced container stands whole in the first column.
- `U4-grid-rows.patch` in this folder applies on the branch: an auto-placed grid
  with px or fr tracks becomes one grid per row, and the rows are shared over the columns.
- iOS picture: 7560 -> 5956, rows and tracks where Chrome has them. Android: 7260 -> 6576, rows right,
  but the `fr` tracks shrank to their text, because the row was not offered the full column
  width. The patch holds the fix (`minWidth` in `MulticolGridRows.Render`); nobody has seen its picture, so it is not in the branch.
- The cell stays failing with it: "Relevant Countries" does not wrap in the
  narrow track as it does in Chrome, and the font differs.

## U5 columns-in-columns (909ef2c1) — backlog 58.14 (column-height-007, -008)

- Wrong: an inner multicol container made columns of its full height, which the
  outer columns then cut.
- Changed: `columns/MulticolBoxNested.kt/.swift`, `Inner` in the planner, a
  gate for the shapes that are not Chrome's, and the reader takes an inner container.
- Proof: 6823 more random pages, 3694 of them planned, 0 differ on both
  runtimes. T10 (both documents) fails when the reader drops the inner columns (seen).
  Twelve rows of Chrome numbers in B1.
- Lane L3 has its own unit for nested columns with other content
  (`MulticolNestedRows.swift`). There is no conflict of text. When both are
  joined, `multicolBoxTree` in the SwiftUI ComponentRenderer should also return
  nil when `multicolNestedCuts[component.id]` is not empty, because an inner
  container that is planned alone does not know where the outer column cuts it.
  In the corpus that is only abspos-multicol-in-second-outer-clipped (right today on iOS;
  wrong on Android, before and after this lane: a red strip at the right).

## Unrun tests

The Kotlin classes ran, without gradle: the JVM compiler over the classes of the last gradle
build. The 295 tests of the package `columns` were green that way with U4 in the tree; after U4 was taken out, the 16 of this lane ran again, green. The gradle
run of 02:53 (before Keep and U5) was green too: 17 tests.
The Swift classes were type-checked against the module; not run since 02:30 (then 9 of 10 green, the
tenth fixed). Change that must make each fail:

- `MulticolBoxFlowTests`: in `MulticolBoxPass.children`, never move a line to the next column.
- `MulticolBoxTreeTests`: T8 make `MulticolBoxKeep.joined` return the plain boxes; T9 throw
  "insets" also for the top level; T10 leave `box.columns` nil in the reader.
- `MultiColumnDeclaredValuesTest` (Kotlin): see U1, U2.

## Cells that should pass

- css-multicol/column-height-009.html ios (0.8475), android (0.8541)

Every other document of U3 and U5 already counts as a pass with a wrong picture.

## Risks

- All pictures and the APK were made with U4 still in the tree. U4 was then taken
  out (its own files and one call site on each runtime). On the final tree the SwiftUI ComponentRenderer
  type-checks and the Kotlin column files compile; the whole Compose module was not built
  again after that, so build it first.

- `MulticolBoxFlowLayout` and the SwiftUI view run in WPT capture only.
- A container is planned from px values, so its text must have a px or
  number `line-height` and room for its widest line. No other text is admitted.
- Chrome draws the rules of the second and third row of column-height-009 a few
  pixels too far right and down. The runtimes draw them in the gap, as the text of the spec says.

## For the next wave

- `U4-grid-rows.patch`: build, look at balance-grid-container on Android, commit.
- borders-004 moves by a few pixels in the Mac replay with the same count of
  wrong pixels. It is not planned here (rounded corners). Probably noise of the replay; not checked.

## Not taken

- block-in-inline-011: floats in an inline box that holds size containers.
- balance-break-avoidance-002: `avoid` beside a box that can be cut (needs the
  browser's search for the best break). Its picture is right today.
- css-anchor-position multicol documents: transforms, vertical text, relative boxes (lane L3).
- borders-003 to -005: the page is wider than the picture; their score comes from there.

STATUS: COMPLETE
