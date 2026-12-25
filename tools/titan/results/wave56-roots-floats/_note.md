TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L13-roots-floats

# wave 56 lane L13 roots-floats — all four units built, branch wave56/L13-roots-floats

Commits (base campaign/wave56 9e7de932): U1 57a556a4, U2 66114662, U3 3d15805f, U4 aa538b3b.
U3 builds on U2 (same file RootFloatForest): dropping U2 means dropping U3. U1 and U4 stand alone, except that
U4 touches two lines next to a U2 hunk in ComponentRenderer.swift (expect a small textual conflict if U2 goes).

No device was used. Native numbers below come from a Catalyst raster test (removed again): the wave56-open JSON drawn
through ComponentRenderer in a stand-in for the harness stack, scored against the frozen reference with diffWebVsRef.
Its text uses the Mac system font (not Inter) and no root background, so scores of pages with text read LOW.
Android has no raster: its evidence is the shared rule, tested as pure functions, plus source-wiring pins.

## U1-none-roots
- Wrong: a `display:none` root generates no box, but its 15 px margins still entered the root margin fold, so
  fractional-box-new/-old sat 15 px too low.
- Changed: UaBlockMargins.kt:composedRootStackPlan + generatesNoBox (Android harness), ComposedRootStack.swift:
  composedRootStackPlan — "shape 0": such a root adds (0,0), is margin-transparent, and its declared margins are stripped.
- Proof: DisplayNoneRootStackTest 2, DisplayNoneRootStackTests 2 (both fail on both runtimes with the guard off);
  UaBlockMarginsTest 49 and ComposedRootStackTests still pass. Raster: both boxes land on Chrome's rows (31 and 97).
- Census (1435 documents): only the two targets have non-zero margins on a none root. The other none roots carry 0.
  display-contents-suppression-dynamic-001 and dir-selector-auto-direction-change-001 become "transparent" at 0 px: no move
  expected, listed as carriers anyway.
- Predicted: fractional-box-new/-old ios + android -> 1.0000. Confidence HIGH.

## U2-float-row
- Wrong: children of <body> are sibling roots, stacked in a column; consecutive `float:left` ones never shared a row.
- Changed: new RootFloatForest (.kt/.swift, runtime): a maximal run of >=2 left-floated roots gets one anonymous block parent
  and the existing float-row packing lays it out, wrapping at the body width (FloatRowLayout.kt / FloatBlockLayout.swift
  `wrapAtContainer`, true only for this parent). Called in ScreenshotCaptureScreen.composedCanvasRoots and
  CaptureCanvas.splitRoots. Left alone: tables, percentage sizes, `clear`, auto-size vertical boxes, vertical bodies.
- Proof: RootFloatForestTest 6, RootFloatForestTests 7 (incl. raster). Seen failing: rewrite off -> 3 / 5 tests;
  size gate off -> 1 / 1; canvas call off -> Android wiring pin; wrapAtContainer off -> iOS offset-002 raster.
- Raster vs reference (before -> after): safe-001 .9448 -> .9853; ch-unit-001 .8112 -> .9642; abs-pos-border-offset-001
  .5523 -> .9063; -002 .4564 -> .7600; counter-list-item and name-case-sensitivity unchanged.
- Predicted: safe-001 ios + android pass at ~.985 (MED-HIGH; the teal boxes still miss their align-self:safe spot).
  ch-unit-001 ios passes (MED), android improves but keeps red below 20 px (its abspos child does not stretch).
  offset-001/-002 improve a lot, still fail (vertical abspos positions).

## U3-float-clear
- Wrong: a single floated root took 100 px of stack height although the next root clears it from inside.
- Changed: RootFloatForest shape B pairs the two when FloatClearance proves a plan; FloatClearance (.kt/.swift) heldMargin/
  holdsFloat accept a top margin held by its parent's padding or BFC edge.
- Proof: in the RootFloatForest tests; held rule off -> 1 Kotlin / 2 Swift tests fail (raster: green rows 0-99, white at 100).
  FloatClearance suites pass (16 Kotlin). Raster .8824 -> .9648 (the rest is the test's font).
- Census: old and new FloatClearance.resolve agree on every existing component; the pair rule fires on ONE document.
  adjoining-float-nested-forced-clearance-004 (passes today) is pinned unchanged.
- Predicted: clear-after-top-margin ios ~.999, android ~.998. Confidence HIGH on iOS, MED-HIGH on Android.

## U4-flow-root (all three parts, one commit; do not ship half)
- (1) BlockMarginCollapse.hoistGates / MarginCollapsePlanner: a flow-root keeps its children's margins (new FlowRoot).
- (2) FloatAvoidPlan `bfcFillsGap` + new FloatAvoidAutoBfc: an auto-width flow-root after one float takes the width left.
- (3) Converter: `flow-root list-item` -> FLOW_ROOT_LIST_ITEM (was an unmapped Generic); web DisplayExtractor spells it back.
- Pins changed because they encoded the defect: FloatAvoidPlanTest P5 + census, FloatAvoidPlanTests testP5 + census
  (display-flow-root-001 box 3 was listed as refused). The two census tests are SKIPPED here (they read a pruned run).
- Proof: FlowRootTest 3, FlowRootTests 3 (raster: box 1 is 98 px tall; box 3 is 20 px with its inner border at x 21),
  FloatAvoidPlanTest 19 (1 skipped), FloatAvoidPlanTests, DisplayPropertyParserTest 2, DisplayExtractor.test.ts 2; web suite
  1392 pass. Seen failing: gates off, fillsGap off, iOS fill width off, parser alias off, web spelling off.
- Web probe w56-l13-u4, 24 tests (all display:list-item / flow-root pages): display-flow-root-list-item-001 .8003 F -> 1.0000 P;
  the other 23 have the same score and verdict as wave56-open. Re-extracted JSON differs only in that one document.
- Census: hoist plan changes only in display-flow-root-001; the new avoid arm fires only on its box 3.
- Raster: display-flow-root-001 .9882, display-flow-root-list-item-001 .9830 (no native markers).
- Predicted: web list-item-001 1.0 (HIGH, measured); flow-root-001 ios + android ~.99 (HIGH / MED-HIGH);
  list-item-001 ios + android ~.98 pass (MED: the bullets are missing).

## Risks
- CaptureCanvas.swift (iOS harness, 1 call) cannot be compiled here; checked by reading and a source pin only.
- Lane L12 edits the same margin planners; the U4 hunks there are 2-3 lines each.
- name-case-sensitivity android: two auto-width floats may now share a row (Chrome also draws one line); fails today.

## Next wave
Tables as floated roots (border-conflict-style-107), right-float runs, in-flow roots beside a float row, the grey root that Chrome
pushes beside the overhanging float in display-flow-root-001, native markers for `flow-root list-item`, stretched abspos height
in ch-unit-001 on Android, `overflow:hidden` auto-width boxes beside a float.

## Checker remark on U4 (settled, comments only)
- Both FlowRoot comments gave the wrong reason for the missing native marker. ListItemMarkerGate reads the Display keyword,
  not the tag, and accepts LIST_ITEM only. Comments corrected; TODO added at that gate on both runtimes. No behaviour change.
- Open for next wave: an `<li>` declaring `flow-root list-item` now LOSES its native marker (before U4 the value was not a
  Display on the wire, so the li kept it); a span gets none, as before. No wave56-open document has that `<li>` shape.
- After the edit: Compose ListItemMarkerGateTest 15 + FlowRootTest 3, Catalyst ListItemMarkerGateTests 15 + FlowRootTests 3,
  0 failures. carriers.json unchanged.

STATUS: COMPLETE
