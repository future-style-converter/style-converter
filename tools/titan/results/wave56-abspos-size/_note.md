TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L11-abspos-size

# Wave 56, lane L11-abspos-size

Branch `wave56/L11-abspos-size`, five commits on campaign/wave56 (9e7de932), one per unit.
All five units are built. Each commit reverts on its own without a conflict (tried with
`git revert --no-commit`, one at a time); no unit needs another one. No converter,
extractor or web code changed, so the web probe does not apply and the wire is unchanged.

What was NOT done: no device picture. The iOS results are rasters of the real renderer on
Mac Catalyst; the Android results are unit tests of the rules plus source checks that the
renderer calls them. Android has no local raster, so its cells are less certain than iOS's.

## Test runs (all through heavy.sh)

- Compose, `:runtime:testDebugUnitTest`, packages layout, sizing, animations, widgets, core,
  table, columns at the final commits: 1701 tests, 0 failures. The five new classes hold 22.
- SwiftUI, Mac Catalyst, 38 classes around abspos, tables, sizing and widgets at the final
  commits: 385 tests, 0 failures. The three new classes hold 11.
- Fix removed (campaign versions of both ComponentRenderers restored, the new Kotlin rules made
  to answer nothing): 13 of the 22 Compose tests and 8 of the 11 SwiftUI tests fail. The iOS
  rasters without the fix agree with the opening run's pictures: nothing for abspos-007 and
  -014, 45x100 for -008, a full-width bar for -009, 100x200 and 200x100 for center-007 and
  -006, a 52x20 button. Everything was restored afterwards.
- No existing test had to be changed.

## U2-android-floor (Android) — built

- Wrong: the renderer took "the final property list has a width the list before the animation
  step lacked" to mean "an animation supplied it". The stretched width of an out-of-flow box is
  appended later and was floored to 50px.
- Changed: new `animations/AnimatedSizeFloor.kt`; `ComponentRenderer.kt` (`animatedSizeFloor`)
  now asks it about the animation step's own output.
- Proof: AnimatedSizeFloorTest, 4 tests on the real document.
- Predicted: flexbox-abspos-child-002 android .9847 to pass. Sure.
- Checked: the ratio tests abspos-003…006, 015, 019…021 stretch to 100x50 or more, above the
  50x30 floor, so they do not change.

## U3-table-insets (both natives) — built

- Wrong: an auto-sized abspos table with two opposing insets was stretched between them. A
  table's automatic size is its content size, so with auto margins it is centred.
- Changed: new `layout/position/AbsposTableFitContent.kt` and `.swift` write the content size
  before AbsposInsetStretch; the existing AbsposAutoMargin then centres the box.
- Proof: AbsposTableFitContentTest (4), AbsposTableFitContentTests (3, two of them rasters):
  green at 0,50 100x100 for center-007 and at 50,0 100x100 for center-006.
- Predicted: center-007 android .9445 and ios .9451 to pass; center-006 stays a pass and rises
  (.9692 / .9699 today with a square twice as wide as the reference). iOS sure, Android likely.
- Scope: both insets in px, both margins auto, no spacing or bands, children plain px blocks.
  absolute-tables-008…016 do not match and keep their rule.

## U1-ratio (both natives) — built

- Wrong: a box with an aspect-ratio, both sizes auto and no inset pair got no size at all; the
  toolkit's ratio modifier painted nothing or the largest box on offer.
- Changed: new `layout/position/AbsposRatioShrinkToFit.kt` and `.swift`: width = shrink-to-fit
  of the content, limited by min/max width and by min/max height through the ratio; height from
  the ratio, not below the content height. iOS also resolves a percentage height first
  (`resolvingPercentHeight`), which Compose already did; that is the abspos-009 half.
- Proof: AbsposRatioShrinkToFitTest (6), AbsposRatioShrinkToFitTests (5, four of them rasters):
  100x100 at the origin for 007, 008, 009 and 014.
- Predicted: 007 android .9525 / ios .9532, 009 ios .9027, 014 android .6409 / ios .9532 to pass;
  008 android .6409 to pass. iOS sure, Android likely.
- NOTE for the gate: abspos-008 ios is listed as "must not move". It passes today (.9682) with a
  45x100 bar where the reference is 100x100, and this unit makes it 100x100. It should move UP.
- Not answered on purpose: content that needs text layout, padded or bordered boxes, vertical flow.
- Both files are about 225 lines, a little over the 200-line target.

## U4-button-fill (both natives) — built

- Wrong: control replicas are always drawn at text size, so a button with four insets sat in
  the corner of its 144x94 box. On iOS the stretch itself was lost as well: the wire says
  `Width: "auto"`, and the guard only accepted a missing width.
- Changed: new `widgets/UAButtonStretch.kt` and `.swift`; optional `box` on `UAWidgets.Render` and
  `UAWidgetView`; the iOS guard accepts the `auto` keyword.
- Proof: UAButtonStretchTest (4), UAButtonStretchTests (3, two of them rasters): chrome 144x94,
  outline 148x98, baseline 52. Reference: 144x94 with its baseline at 52. Opening-run pictures
  edited by hand to the new geometry and scored with the campaign's scorer: button
  .9843/.9783 to 1.0000 on both.
- Predicted: stretch-button android .9843 / ios .9783 to pass. Likely (the label glyphs are the
  platform's own face, which the edited pictures do not show).
- stretch-input (.4555 android, .4425 ios) and stretch-other (.4686, .4624) stay failing. The same
  hand edit gives input .4706 / .4705 and other ios .4781; other android is not touched by the code.
- The iOS guard also stretches the output, label, fieldset, select, progress and meter boxes of
  stretch-other. That is correct CSS, but their pictures were only estimated.

## U5-definite-height (Android) — built in a narrow form

- Wrong: `Modifier.height(0.dp)` limits the children to 0, so the 100x100 child of a 0x0 block
  disappeared.
- Changed: new `sizing/ZeroHeightOverflow.kt`, chained innermost in `ComponentRenderer.kt`: in
  capture mode, a visible-overflow block of exactly 0px, outside any multicol container, whose
  in-flow children all state a px height, measures its content without a height limit.
- Proof: ZeroHeightOverflowTest (4): the gate on the real document and the constraint
  arithmetic. This is the least proven unit: the modifier itself has not been run in a layout.
- Predicted: empty-render-target-capture android .9565 to pass. Likely.
- The plan asks for a device comparison for this unit. The narrow gate has one carrier in 1435
  documents; the wide form (every parent shorter than its child, 98 documents) was not built.

## Blast radius

carriers.json comes from a scan of all 1435 documents of wave56-open with gates at least as wide
as the code's. Other 0px parents with taller children and why U5 skips them: ancestor-toggle-
spanner-001, abspos-in-offset-relpos and block-in-inline-011 (inside multicol), position-absolute-
dynamic-relayout-004 (float), calc-size-flex-005/006 (flex). stretch-other android is listed under
U4 only because the plan predicts it.

## For the next wave

- css-sizing abspos-021 (.9527 android, .9534 ios) paints 200x100 where the reference is
  100x100: a stretched width is not limited by max-height through the ratio. Left alone because
  the plan lists it as "must not move"; the arithmetic is in `AbsposRatioShrinkToFit.resolve`.
- Text fields, selects and textareas stretched by insets still paint at natural size
  (stretch-input, stretch-other), and a submit or reset input without a value has no default label.
- The wide form of U5 needs a device comparison first.

## Checker's minor remarks, settled

- U3 (Android): a covered table with a declared `width: auto` / `height: auto` stretched again,
  unlike iOS. `AbsposTableFitContent.inject` now drops the covered axis's size entries before it
  appends the px size. New test `a declared auto size does not bring the stretch back`
  (center-006 with a leading `Width: "auto"`): fails with the drop removed (5 tests, 1 failed),
  passes with it. AbsposTableFitContentTest 5/5, ZeroHeightOverflowTest 4/4. No corpus document
  has this case, so no picture, prediction or carrier changes.
- U5: the header of ZeroHeightOverflowTest.kt now names its one corpus document and calls the
  other cases synthetic variants.
- Both folded into their unit's commit; still five commits. Swift unchanged.

STATUS: COMPLETE
