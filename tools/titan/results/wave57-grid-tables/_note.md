TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L11-grid-tables

# Wave 57, lane L11 (grid and tables)

Branch `wave57/L11-grid-tables`, one commit per unit, six of six built. No wire key, reference, threshold or score rule changed.
K = `runtimes/compose/src/main/java/com/styleconverter/runtime`, I = `runtimes/swiftui/Sources/StyleConverterRuntime`.

Whole suites on the final tree: Compose `:runtime:testDebugUnitTest` 3814 tests, 0 failures; web `npx vitest run` 356, 0 failures;
Swift on Catalyst 2470 tests, 0 failures (3 skipped; `BackgroundImageURLTests.testPercentEncodedDataURIDecodes` failed in one earlier
run of the whole suite, it is the unstable cache test already in docs/BACKLOG.md). No device was used: every native claim below rests on tests, not on a capture.

Fix-removed runs: for Compose and for Swift, one run with ALL native fixes of the lane broken at once (each at its own place), then
restored with `git checkout`. Compose: 28 tests, 11 failed, at least one for each of U1, U3, U5, U6. Swift: failures in the tests of
U3, U4, U5 and U6. U2 was checked the same way on its own. The names are given per unit.

## U1-demo-grid-lines (Compose) — 06114235

- Wrong: a real table in a capture still got the demo cell stroke of TableApplier (black hairlines that no CSS asks for).
- Changed: `TableCellHug.chrome(component, fabricatedDefault)` (stroke only outside captures), new `TableCellHug.demoStroke`, used by
  `TableApplier.TableCell`; call site in `ComponentRenderer`.
- Proof: `TableCellHugTest`, `TableCellHugSeamWiringTest`. With `fabricatedDefault` ignored, `everyRealTable_followsItsHost_noHug` fails.
- Old pins that encoded the defect: `TableCellHugTest.declaredTable...keepsTodaysStroke` (replaced by two tests) and the wave-38
  predicate pin in `TableCellHugSeamWiringTest` (replaced).
- Cells: no flip. Right now where the hairlines were seen (android, all pass today): anonymous-table-cell-margin-collapsing, background-clip-001, box-shadow-001,
  abspos-container-change-dynamic-001, collapsed-border-remove-row-group, and in height-distribution/: percentage-sizing-of-table-cell-children-003
  to -006, extra-height-given-to-all-row-groups-001/-002/-005, td-different-subpixel-padding-in-same-row-vertical-rl.
- Risk: low. The tables outside captures keep the stroke.

## U2-caption-web — 4f8ab322

- Wrong: `caption` was missing from the tag list, so it was drawn as a `<div>` inside the grid, with the spacing band round it.
- Changed: `TAG_ALLOWLIST` in `apps/web-harness/src/sdui/ComponentRenderer.tsx`; comment in `UaBoxlessDisplay.ts`.
- Proof: `ComponentRenderer.caption.test.tsx` (corpus data); without the word it fails: `['table','div']` instead of `['table','caption']`.
  Web probe of 33 caption tests, before -> after: table-caption-is-containing-block-001 .992 -> .999,
  table-caption-passes-abspos-up-001 .9955 -> .999, caption-relative-positioning .9842 -> .999, s-11-1-1b-009 .9963 -> .997;
  s-11-1-1b-001 .997, -002 .9889, -008 .997 as before. No fall.
- Looked at: the red frames of the three first pages are gone.
- CORRECTION TO THE BRIEF: the red strip of s-11-1-1b-001/-008/-009 stays on web. Chrome paints it itself: the original test page,
  loaded unchanged in the hidden browser, has 5 red rows too (its overflow clip takes the caption in). This is no renderer defect.
- `css-flexbox/flexbox_stf-table-caption` prints FAIL in the probe. It has no document in wave57-open, so it is not a scored cell.

## U3-caption-natives — 33660a67

- Wrong: table and caption were one box, so clip and spacing band covered the caption.
- Changed: new `K/table/TableCaptionWrapper.kt`, `I/StyleEngine/table/TableCaptionWrapper.swift`: wrapper block + caption(s) + grid
  (CSS 2.1 §17.4). Position, float and margins go to the wrapper. Call sites in both ComponentRenderers, capture only.
- Proof: `TableCaptionWrapperTest` (Compose), `TableCaptionWrapperRasterTests` (Swift, drawn). With the rewrite off, 3 Compose and
  5 Swift tests fail; the drawn red strip of s-11-1-1b-001 comes back (20 x 5 px).
- Pin changed: `CollapsedTableGeometryTest` matched the exact text `withHalvedOwnBorder(folded)`; the argument is now wrapped.
- Right now, expected: s-11-1-1b-001, -008, -009 (both natives: no red), caption-relative-positioning,
  table-caption-is-containing-block-001, table-caption-passes-abspos-up-001 (ios: no 2 px band). The last three were already right on android.
- Not right: s-11-1-1b-002 keeps its red bar. A negative margin moves a box on iOS but does not shorten its container.
- Limit: the wrapper is as wide as its container, so a caption's text is not centred over a narrower table.

## U4-own-margins-width (iOS) — a261b1a6

- Wrong: the fill width of an auto-width block did not leave room for its own margins (has-style-sharing-001: bar to x 374, not 358).
- Changed: new `I/StyleEngine/spacing/BlockFillMargins.swift`, spent in the `wptBlockFlowFillWidth` fold of `ComponentRenderer.swift`.
- Proof: `BlockFillMarginsTests` (drawn bar 326 wide, plus px, em, percent, auto, negative); without the subtraction both tests fail (358).
- Right now, expected: selectors/has-style-sharing-001 and -002 ios.
- Risk: medium-low. Watch absolute-tables-010.tentative ios (negative margin, .9707) and text-decoration-dotted-001/-002 ios.

## U5-grid-area (both natives) — ec76793a

- Wrong: an absolute child was aligned in the whole grid. Its lines were not read, `safe` was ignored, keywords sat on the wrong axis in
  vertical-rl, and an own `normal` or `stretch` took the container's `center`.
- Changed: new twins `AbsposGridArea.{kt,swift}`; `GridRenderer.kt` and `AbsposGridStaticPosition.swift` now only spend its plan.
- Proof: the model was checked against the reference pixels first (all marks except those clipped at x 16). `AbsposGridAreaTest(s)`
  carry marks of 10 pages. With the column lines unread, 4 tests fail on each native.
- Old pins that encoded the defect: the NORMAL row and the "Alignment fold" section of `GridAbsposPartitionTest`; the `effectiveSpec` and
  `axisOffset` tests of `AbsposGridStaticPositionTests` (functions removed); `RootFloatForestTests.testSafe001PaintsTheGridsInOneRow`
  read the third grid's border at y 30, where Chrome's picture has the teal child over it. It now reads y 3 and pins the teal at y 30.
- Predicted: anchor-position-grid-001 ios .907 -> about .933 (simulated), still a fail; p of a pass 0.15.
- Right now, expected: the 28 staticpos pages with grid lines on both natives (align-self, safe, rtl, vertWM, last-baseline, justify-self).
  Exception: on iOS the 5 `img` pages move to the start of the right area but are not aligned in it (the image size is not known there).
- Limits: percent sizes still use the container; `right`/`bottom` insets keep today's anchor; `fr`, `auto` and named tracks count as unread
  lines, so the child keeps the whole content box. Not capture-gated.

## U6-cell-spans (both natives) — 2a52bc85

- Wrong: no native read `colspan`/`rowspan`, and every box drew its own collapsed border.
- Changed: `IRAttrs.colspan/rowspan` (keys already legal on the wire); new twins `TableSpanGrid` (slot table, column widths, row heights),
  `CollapsedBorderConflict` (CSS 2.1 §17.6.2.1), `TableSpanLayout` (cells on shared tracks, box and content as two layers).
  Call sites in both ComponentRenderers, capture only.
- Gate: a table with a real span, plain rows and row groups, no caption or column box, horizontal and ltr. Three documents of the corpus.
- One choice: a line belongs whole to the cell left of or above it instead of half and half. The content stands at the same place.
- Proof: `TableSpanGridTest` (Compose, numbers read off the references) and `TableSpanGridTests` (Swift, drawn with the capture font).
  Drawn on iOS code: conflict table 287 x 99 (Chrome 285 x 99), no red pixel; green cell exactly 100 x 100; row span 111 x 24, as Chrome.
  I compared the three drawn pictures with the references: same picture. With the fix off all three drawn tests fail
  (red 155 x 52 px; green 110 wide; 108 x 27).
- Predicted: border-conflict-resolution ios f .8539 -> P (p about 0.75), android f .8391 -> P (p about 0.6). The Compose layout itself
  cannot be run on the JVM: only its numbers and its call sites are tested. A cell whose max-content width cannot be read
  counts as an equal share and is logged.
- Right now, expected: colspan-004 (green 100 px wide, was 110 on ios and 105 on android), border-collapse-rowspan-cell (second column drawn).
- Not done: the hug rule for auto-width tables WITHOUT a span on Compose, conflicts in tables without a span, columns, row groups and rows
  with borders (57.35b, border-conflict-style-107); cell content is top-aligned ("one" stands 1 px too high).

## For the merge

- U6 edits the same call-site lines as U3 (`TableCaptionWrapper...` in both ComponentRenderers). Reverting U3 alone conflicts there;
  keep the U6 half of the expression.
- Lanes L6 (vertical tables) and L10 (table heights) also work near `RenderTableContent` and `tableTrackPlan`; my edits there are one early branch each.

## Next wave

- iOS: a negative margin does not shorten its container (s-11-1-1b-002).
- Compose: auto-width cells of a real table without a span still fill the row (7 documents, two of them must-not-move).

## Corrections (after the independent check)

U5 changed, so U5 and U6 have new hashes (above). Compose `:runtime:testDebugUnitTest` on the final tree: 3816 tests, 0 failures.
Swift and web code are untouched, their suites were not run again.

- U1, must-fix, CONFIRMED: carriers.json lacked extra-height-given-to-all-row-groups-001 and -005 (android). Reproduced: the three android
  captures are the same file (md5 7d029594...), with the demo line at y 88, x 16-115. Cause: the lane's script looked for ROW or CELL in the
  role of the table's children; `thead` and `tfoot` are TABLE_HEADER_GROUP and TABLE_FOOTER_GROUP, which contain neither. Fixed and run
  again over all sections: exactly these two are new (64 -> 66), every other list is unchanged. U3 and U6 do not use that test.
  The 13 other documents with a table box that stay unlisted were scanned for dark lines longer than a letter: none has a demo line in its android picture
  (the dark pixels of empty-table-height and s-11-1-1b-006 are their own declared border and fill).
- U5, minor, NOT AS REPORTED: `component.properties` in `RenderGrid` is not the grid's own list. `ComponentRenderer` passes `mergedComponent`
  (own + inherited), and `Direction` and `WritingMode` are both in `INHERITED_PROPERTY_TYPES`, so an rtl or vertical ancestor does reach
  the plan. New test `an inherited direction or writing mode places the mark like a declared one`: the rtl and vertical pages with the
  declaration moved to an ancestor give the same marks; with `Direction` taken out of the inherited types it fails.
  "Own declaration or LocalLayoutDirection" would be wrong: that local stays rtl under a grid that declares `ltr` inside an rtl ancestor.
- U5, a narrower real case found on the way, FIXED: a host app in a right-to-left locale, where no element declares a direction. The in-flow
  grid mirrors there, the absolute child did not. `AbsposGridArea.plan(hostRtl)` is used only when no direction is declared.
  Test `an rtl host mirrors a grid without a direction only`; it fails without the fix. No capture can move (captures run ltr).
  iOS was read, not tested, for this case: its overlay mirrors with the host, but the padding edge it adds is still the left one.

STATUS: COMPLETE
