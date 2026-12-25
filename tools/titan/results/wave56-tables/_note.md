TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L14-tables

# Lane L14-tables (branch wave56/L14-tables)

Five commits. Natives were not run on a device: iOS is proven by unit tests plus
pictures rendered on Mac Catalyst, Android by unit tests plus arithmetic only.

| commit | unit | needs |
|---|---|---|
| 0c9f27d4 | U1-web-tables | - |
| 51cffccc | U4-hidden-rows | - |
| a1eba30a | U2-collapsed | - |
| 7f4b6a40 | U3-anonymous | U2 (its renderer call sits inside U2's hunk, both natives) |
| 3a35667e | U3b-direct-cells | U3 (same file) |

If U2 has to go but U3 stays, keep U2's two call-site hunks and make
`CollapsedTableGeometry` return its input; a plain revert of U2 will conflict.

## U1-web-tables
Wrong: (a) `BorderSpacingExtractor.ts` read a shape the converter never sends, so
`border-spacing` was always dropped on web. (b) colspan / rowspan never left the
extractor. (c) a `<table>` the source never closes lost its rows to the page.
Changed: `BorderSpacingExtractor.ts:borderSpacing`; new
`tools/titan/cell-span-attrs.mjs` + one line in `extract-fixture.mjs:widgetAttrsFor`;
`adoptsUnclosedBody` (UNCLOSED_TABLE_PART); `WidgetAttrs.ts`; schema enum + spec 01/04;
key sets in `IRDocumentDecoder.kt` and `IRWireV2Reader.swift` (both strict readers
would otherwise REJECT the document). Natives accept the two keys and ignore them.
Proof:
- webprobe run L14-u1, 31 tests (3 targets, 28 at risk): baseline-vertical .8028 -> 1,
  border-conflict-resolution .9404 -> 1, colspan-004 red veto -> PASS .999. All 27
  that passed still pass; absolute-tables-006 is not applicable (null) before and after.
  17 passing cells rose; the only fall is s-11-1-1b-002 .9891 -> .9889.
- Old vs new extractor over the 1435 corpus tests: exactly 4 fixtures differ
  (baseline-vertical, border-collapse-rowspan-cell, border-conflict-resolution, colspan-004).
- `extract-fixture-table-wire.test.mjs` 4/4 (3 fail on the old extractor); web suite
  1396/1396 (5 fail with the old extractor/WidgetAttrs); schema/conformance 35/35;
  both decoder tests fail without the keys.
- `cells.test.mjs` / `cell-census.test.mjs` fail 5 "run wave54/55 is not on this machine"
  in this tree. Reason given by the tests: my probe made a runs/ folder. Not a code change.
Confidence: certain for the three web cells. Natives of baseline-vertical (both fail
today) get a different document.

## U4-hidden-rows (Compose only)
Wrong: Compose never renders the row component, so `display: none` rows were drawn
and row backgrounds lost. Changed: new `table/TableRowBoxes.kt` (`boxed`, `paint`), two
lines in `RenderTableContent`. A row `background-image` is logged, not painted.
Not capture-gated: no committed fixture has a hidden or coloured row inside a table.
Proof: `TableRowBoxesTest` 5 tests on real IR; 3 fail with the unit removed. (The "two rows
are green" and "gets its own list back" tests were not made to fail.)
Predicted: nth-child-of-attr-largedom android .9442 -> about .98 (likely);
bonus anonymous-table-cell-margin-collapsing android, today only a red veto at .9954
(likely). Not seen on a device.

## U2-collapsed (both natives)
Wrong: every collapsed grid line was drawn twice; a baked `display: table-column` box took
a row's place; a table's own border was added whole instead of half.
Changed: new `CollapsedTableGeometry` (.kt / .swift). Overlap only when ALL cells have the same
width, style and colour, and neither table nor rows have a border. On iOS the vertical overlap
is 0 when a row declares a height (that height already is the line distance); Compose ignores
row heights and always overlaps. Compose also drops its demo grid lines there.
Test pin changed: `TableUaDisplayTest` "a column box is dropped, tagged or declared" pinned the
passthrough of a declared column group, which was the defect; it still pins it outside capture.
Proof: 5 Kotlin + 6 Swift tests, all fail with the fix broken or removed.
Catalyst pictures of the full per-test IR vs the reference, pixels differing by more than 24
levels: border-collapse-empty-cell 6740 -> 0, border-collapse-dynamic-col-001 1302 -> 0,
collapsed-border-positioned-tr-td 1169 -> 0 (for these three the old code on Catalyst equals the
wave56-open device capture exactly). dynamic-oof was drawn as table + parent only: an exact
100x100 green square, no red.
Two pages with text do not reproduce the device capture on Catalyst (different text), so
they prove little: rowspan-cell 933 -> 929, baseline-empty-cell-001 631 -> 661 (WORSE there).
By arithmetic on the device capture baseline-empty-cell-001 should improve (its lines move
from x 74,75,78 to 74,77; reference 73,76). Both pass at .998: watch them.
Predicted: dynamic-col-001 ios, empty-cell ios + android, dynamic-oof ios pass (iOS near
certain, android likely). Android dynamic-col-001 (.9812 pass) now shows the real grid.
Limits: different borders are not resolved (17.6.2.1), so color-change-with-compositing and
border-conflict-resolution keep the old native layout. The own-border rule on iOS runs from the
parent, so a ROOT table with its own border is not covered there (Compose covers it). No carrier.

## U3-anonymous (both natives)
Wrong: cells / rows / row groups without a table were laid out as separate boxes.
Changed: new `AnonymousTableFixup` (.kt / .swift): a parent whose whole in-flow content is at
least two loose table parts gets one generated table.
Proof: Kotlin + Swift tests on the four pages' IR, fail without the fix; Catalyst raster: each
of the four is exactly the 100x100 green square (before: 204x50, 204x50, 104x100, 50x184+).
Predicted: inline-table-001 / -002 ios + android and anonymous-table-001 ios pass (iOS near
certain, android likely). Already passing and expected to rise: inline-table-003 both,
anonymous-table-001 android.
Limit: a mix of loose parts and ordinary boxes or text is left alone (no carrier).

## U3b-direct-cells (Compose only, own commit so it can go alone)
`<table><td>` lost its 2 px spacing. Only percentage-sizing-of-table-cell-007 android matches.
Expected .9412 -> about .956, i.e. barely over the .95 line: it only moves the box to where iOS
draws it (iOS passes at .9558); the box stays 200 px tall instead of 100. A coin toss with a
small margin. Unit test fails without the rule.

## Checks
carriers.json: border-collapse-dynamic-section added to U2-collapsed iOS after review (the iOS overlap gate
matches it; horizontal -25, vertical 0; by reading, the picture should not move; iOS passes at .9974).
Compose: full `:runtime:testDebugUnitTest` green. SwiftUI: 8 classes, 88 tests green; the full
Swift suite was NOT run. Carriers in carriers.json come from a script over all wave56-open
documents that repeats the gates of the code.

## For the next wave
- Natives do not span cells: colspan / rowspan now arrive in `meta.attrs`.
- Border conflict resolution on both natives.
- percentage-sizing-of-table-cell-007: `overflow-y: scroll` + `height: 100%` in a table cell should
  stay at its 100 px min-height on both natives.
- U2 own-border rule, iOS vs Compose: Compose applies it to every component, iOS only to in-flow
  children (`CollapsedTableGeometry.childBoxes`), so a root or out-of-flow collapsing table with its own
  border differs. Apply it to the root and out-of-flow lists on iOS. No wave56-open test reaches this.
  Same twin gap: iOS drops the vertical overlap when a row declares a height, Compose always overlaps.
- U4: `TableRowBoxes.paint` colours the whole Compose Row, so a separated table with several cells per
  row would also colour the border-spacing gaps (a browser shows the table background there). Not
  reached in the corpus. Paint behind each cell, or log it, when such a row appears.

STATUS: COMPLETE
