TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L12-margin-collapse
Branch wave56/L12-margin-collapse, base campaign/wave56 (9e7de932). Five units, one commit each, none dropped.
Each commit reverts alone without a text conflict (tried one by one; not rebuilt after each revert).

Terms: a "collapse plan" is the list of top/bottom margins a block container hands to its children so that
touching margins count once (CSS 2.1 §8.3.1). A "carrier" is a test whose output a unit can change.
Nothing here was run on a device or simulator. The iOS numbers below marked "painted" come from Mac Catalyst
pictures of the real test IR; everything on Android is JVM tests on the real test IR.

## U2-sibling-p — 08ffe449
Wrong: a container holding a nested, open-edged container got no plan at all, and with the plan went the 16px
default margins of a sibling <p>. Text and square stood too high.
Changed: new NestedHoistChain.kt / .swift (`edgeCarriesMargin`), called from bails B10/B11 in
ComponentRenderer.kt:chainNeedsBail and MarginCollapsePlanner.swift. The bail stays unless the nested chain
provably has no margin to let out. WPT capture only.
Proof: NestedHoistChainTest (5), NestedHoistChainTests (5). With the fix removed the scope-implicit-005 test
fails on both platforms (no plan).
Census over all sections: only two tests get a different plan, scope-implicit-005-print and -006-print, both platforms.
Predicted: css-cascade/scope-implicit-005-print ios .9065 -> pass, android .9076 -> pass (confidence high).
-006-print moves the same way but also needs the shadow-tree lane: not claimed.

## U1-contain-margins — 7967f11e
Wrong: (a) an empty block's own two margins were added up instead of collapsing; (b) by the code (css-contain-2),
layout or paint containment did not close the hoist gates. No test in the corpus shows (b) as a wrong picture.
Changed: new EmptyBlockMargins.kt / .swift (`override`), used where a child has no plan entry
(ComponentRenderer.kt:renderBlockChild, ComponentRenderer.swift child environment). WPT capture only.
Gate G6 for layout/paint containment in BlockMarginCollapse.kt:hoistGates and MarginCollapse.swift:hoistAllowed
(ComponentStyle.isContained). G6 is NOT limited to WPT capture; no fixture under fixtures/ puts `contain` on a
box with children, so the 327 baselines cannot see it.
G6 is UNPROVEN BY ANY PICTURE and is live on the product path. The checker's Android and iOS census with G6 off/on:
the only plan differences are contain-content-002 boxes __1-040 and __1__0-041 (no plan, "nested-hoist chain" ->
perChild (30,30), hoist 0/0, which paints the same as the declared stacked margins); contain-content-004,
clip-path-filter-radius-clips and change-insets-inside-strict-containment-nested change only the logged bail reason.
The same differences appear with the capture flag off. The 30px stripe comes from the empty-block override alone.
G6 is kept because it is the spec behaviour; only its unit test pins it.
Proof: EmptyBlockMarginsTest (6), EmptyBlockMarginsTests (5). Painted on Catalyst: the lime stripe of
contain-content-002 is 30px with the fix and 60px without. Removing only G6 fails the containment test on both.
The Android call site is pinned by a source test, because composing needs a device.
Predicted: css-contain/contain-content-002 ios .8626 and android .8601 -> pass (high).
Also moves: css-text-decor/text-decoration-propagation-04 on both (ios .9504, passing but thin, 16px less below "sit",
should rise); css-tables/anonymous-table-cell-margin-collapsing (ios .9541 thin: the red-free box should go from
200 to 150px tall where Chrome has 100, so it should rise; android fails today at .9954 and is probably unchanged). Look at these two first.

## U3-ios-vertical — b8a47e28
Wrong: in a vertical-rl/-lr container the block margins are left and right, but the plan wrote them as top margins,
20px on each following box.
Changed: MarginCollapse.containerPlan has a `verticalFlow` argument (nil plan when true); both callers in
ComponentRenderer.swift pass `verticalBlockFlowZ2() != nil`. Compose's renderer already returned before asking
for a plan.
NOT changed: a third caller, UABlockMargin.composedRootHoistBand (ComposedRootStack.swift, used by the root-stack
fold and the iOS harness's ComposedRootInlineFlow.swift), passes no verticalFlow, so for a vertical ROOT it still
reads the horizontal plan although the renderer now makes none. Today the band is 0: the only vertical containers
with a plan are the roots of background-image-001/-002, whose first child has no block-start margin (top 0) and
whose InlineSize is their height (gate G5 closes the bottom). A vertical root with open edges and a child margin
would get a band the renderer never planned.
Proof: VerticalFlowMarginPlanTests (2). Painted: yellow spans 470 rows with the fix, 490 without.
Census: the only vertical containers in the corpus that had a plan are the two targets, so the baked
anchor-position-multicol cells cannot move.
Predicted: css-break/background-image-001 ios .3094 and -002 ios .5458 -> pass (medium-high: the test leaves out the
picture-filled inner boxes, which I did not check).

## U4-ios-auto — 97fc1b84
Wrong: `margin-top/-bottom: auto` was drawn as vertical centring. In block flow it is 0 (CSS 2.1 §10.6.3).
Changed: MarginConfig.zeroingAutoTopAndBottom, applied in ComponentRenderer.swift:styledContent only when the
block-fill channel is set (children of a block container in WPT capture), not for out-of-flow or vertical boxes.
This differs from my first idea (parent override): the parent override cannot be given for one side only.
Proof: BlockAutoMarginTests (3). Painted: the square starts at row 0 with the fix, row 150 without (in a 400px frame).
Census: the only in-flow, non-flex box with an auto block margin in the corpus is the target.
Predicted: css-sizing/aspect-ratio/auto-margins-001 ios .9091 -> pass (high).

## U5-android-empty — fbbaf24f
Wrong: text runs painted as stacked boxes kept the leading space of the line after a <br> (4-5px too far right).
Changed: new StackedRunText.kt (`painted`), called in the stacked loop of ComponentRenderer.kt. Trims only when the
entry starts a line: first entry, after a break, or after a block-level child. Text after an inline member and
preserved white space are untouched. The fold's own refusal rules are unchanged.
Proof: StackedRunTextTest (6); with the trim removed 5 of 6 fail.
Census: 42 tests, all android. The passing ones were checked line by line for the first ink column (opening run
against the reference): where a line starts late (x 21-22, one at 27) the reference has 16-18, so the shift goes the
right way; the others already start at the edge or hold transparent text, except css-cascade/all-prop-001 (below).
WATCH on the device run: css-cascade/all-prop-001 android (passing, P .9642, 0.014 over the line). Its ' 321' run
is trimmed only because the IR keeps float:left on the bdo sibling (`all: initial` was not applied by the
converter), the text is RTL and right-aligned near x 345-370, and the picture is already wrong ("654 987" / "321"
on the right where the reference has "123 456 789" on the left) yet passes. The trim moves "321" by about one
space; the line-start rule cannot say whether that is toward the reference. display-contents-details-001,
block-ellipsis-007/-008/-009 and appearance-auto-details-list-item paint lines the reference lacks, so their
4-5px shift is neither right nor wrong; expect tiny movement. This census reads properties without the inheritance
the renderer adds, so an inherited `white-space: pre` would only make the real list shorter.
Predicted: css-text-decor/text-decoration-skip-spaces-001 android .9389 -> .961 (medium);
text-decoration-propagation-04 android .9439 -> .985 (medium, needs U1 AND U5: do not land one without the other
if this cell is counted). filter-effects/backdrop-filter-fixed-clip android .9482 should rise, but iOS fails at .9733
there, so SSIM is not its only problem: not claimed.

## Checks
Scripts are wrappers around the queue; final head fbbaf24f.
- Compose :runtime:testDebugUnitTest for core.renderer, spacing, typography.inline, layout: 1209 tests, 0 failures.
- SwiftUI Catalyst, 17 classes (margin, root stack, float clearance, vertical seam, containing block, list gate,
  multicol): TEST SUCCEEDED, 1 skipped.
- Not run: the full suites, the app harness's own tests, any device capture.
- No existing pinned test was changed.
- Fix-removed runs were done in a copy of the tree, not on the branch.

## Risks
- Look first at the thin cells: anonymous-table-cell-margin-collapsing ios (.9541), propagation-04 ios (.9504),
  all-prop-001 android (.9642, direction unknown, see U5),
  clip-path-filter-order android (.9549), backdrop-filter-edge-clipping / -paint-order android (.9533, should rise).
- The Android call sites of U1 and U5 have only source pins, so the first real proof is the device run.

## Next wave
- Pass the root's vertical-flow decision to composedRootHoistBand too (see U3) before a vertical root with open
  edges enters the corpus.
- iOS flex items with `margin: auto` on the cross axis are not centred: seen with a changed copy of the
  auto-margins-001 IR in a flex box; the same with and without U4. Not in the corpus as an in-flow case.
- Empty blocks still do not join their neighbours' margins (bail B9 stays); that needs a maximum over more than two.
STATUS: COMPLETE
