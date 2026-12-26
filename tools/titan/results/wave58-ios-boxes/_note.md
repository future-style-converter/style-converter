TREE: $LAB/trees/L26-ios-boxes

# Wave 58, lane L26: iOS boxes (borders, outlines, gap rules, absolute children)

iOS only. Ten units built, one commit each, one item dropped (A16.17).
Paths below are under `runtimes/swiftui/Sources/StyleConverterRuntime/`.

How it was proved
- Pictures: `mac.sh <tree> l26/all ALL` drew all 1435 pictures: 46 changed. After that run one regression was
  repaired (U8, collapsed tables), and `mac.sh <tree> l26/r2 l26/st2.txt` drew the 46 changed ones and every
  page with a collapsed table again. The full set was NOT drawn a second time: the repair only acts in cells
  of collapsed tables. Every number is "pixels unlike Chrome's picture, before -> after" in the Mac replay.
  Nothing was drawn on the simulator.
- Tests: the queue let one job through. 10 new or changed classes plus 36 neighbouring classes: 329 tests, 0 failures.
  Then every fix switched off at once: 21 failures, at least one in each of the 10 classes.
- That run showed one blind test (BorderBehindContentTests, the overflowing grid passed with the fix off). It got one
  more assertion and was run again alone: 3 tests green; border always on top: 4 failures, one or more in each test;
  the collapsed rule off: 2 failures. Only the tip of the branch was compiled, not each commit.

## U1 vertical columns count a child's own borders (A3.2) 09a749a7
- Wrong: css-break/borders-007, a content-box child of `block-size:250px` was cut as 250 px; with borders it is 270.
- Changed: `StyleEngine/columns/VerticalMulticolPlan.swift` (`verticalBlockBandsPx`), flag passed in `ColumnsApplier.swift`.
- Proof: borders-007 5365 -> 1765; looked at: the border columns now stand as in the reference, the rest is text.

## U2 gap rules lie under the flex items (A6.8) f13b3315
- Changed: `StyleEngine/columns/GapDecorationsApplier.swift`, `.backgroundPreferenceValue`, as Compose does.
- Proof: flex-gap-decorations-033 rules muted by the half-transparent items as in the reference (5200 px changed,
  0 -> 0 at the threshold); -008 200 -> 189, -011 313 -> 297, -027 178 -> 166 (part of these three is U8).

## U3 auto margins that cannot be resolved are 0 (A5.2) 3cfac74b
- Wrong: an absolute box with an auto inset or auto size was pushed to the far side by `margin: auto`.
- Changed: new `StyleEngine/layout/position/AbsposDeadAutoMargin.swift`, one call in `Renderer/ComponentRenderer.swift`.
- Proof: flex-abspos-staticpos-margin-001/-002/-003 288/270/248 -> 0.
- RING-FENCED PAGE: this rule also moves filter-effects/backdrop-filter-basic-blur, 4738 -> 1032. Nothing in the
  code names it; the page has absolute boxes with auto margins. To be said plainly in the wave PR.

## U4 a display:none root takes no gap (A16.4) d31e0845
- Changed: `StyleEngine/spacing/ComposedRootStack.swift` (`RootStackMargin.noBox`, `stackedSpacing`).
- Proof: selectors/dir-selector-auto-direction-change-001 3873 -> 673; the square is back at its place.
- `DisplayNoneRootStackTests` had a pin on the plan's fields; it gained `noBox: true`.

## U5 rounded solid border is the band between two edges (A2.11) 78b426c9
- Wrong: the radius was reduced after the inset and the band was a stroke, so large corners were too square.
- Changed: `StyleEngine/borders/radius/BorderRadiusShape.swift` (`usedRadius`), new `RoundedBorderRing.swift`,
  one branch in `StyleEngine/borders/sides/BorderSideApplier.swift`.
- Proof: background-clip-content-box-with-border-radius-002 582 -> 5, -padding-box- 487 -> 5,
  background-attachment-local-hidden 7 -> 0, gradient-button 22 -> 20. The rule was measured in headless Chrome.

## U6 outline radius grows by offset plus the whole width (A8.6) fd9fe5fe
- Changed: `StyleEngine/borders/outline/OutlineApplier.swift` (`grownRadius`, used radius from the box size).
- Proof: clip-path-marginBox-1c 609 -> 101, -1d 131 -> 63: the white corners inside the green ring are gone.
- Worse in number: clip-path-borderBox-1e 32 -> 110 and -paddingBox-1e 127 -> 144, a thin antialiased fringe.
  Chrome's own picture of the web runtime has the same fringe on borderBox-1e (120 px), so the geometry is right.

## U7 a rounded box that clips also clips its absolute children (A16.2) 83037420
- Changed: new `StyleEngine/borders/radius/PositionedOverlayClip.swift`, one call in ComponentRenderer.
- Proof: backdrop-filter-nested-border-radius-clip 597 -> 97, -3 566 -> 6, -4 168 -> 120.

## U8 a border lies under the content of its box (A6.11 and A14.12) e150dd59
- Changed: `Renderer/StyleBuilder.swift` (`borderBehindContent`, a second call place for the border),
  `BorderSideApplier.swift` (`attach`), new `StyleEngine/table/CollapsedBorderPaint.swift`.
- Kept on top, on purpose: boxes that clip at the border edge (own overflow clip, some rounded boxes), because
  there the clipped content would cover the band; and a collapsed cell border with a painted block in the cell.
- Proof: collapsed-border-paint-phase-001 5673 -> 673 (red gone); -002 673 -> 673 and unchanged (the first version
  of this unit turned it red, 10673; that is what CollapsedBorderPaint repairs);
  align-self-016 30673 -> 20673 (red gone, still half as tall as it must be); break-inside-avoid-child 5100 -> 4800;
  block-max-height-004 3172 -> 3022; flex-gap-decorations-023 3425 -> 3215; display-flow-root-001 1358 -> 1338,
  -list-item-001 1450 -> 1430.
- Worse in number: display-contents-fieldset-002 8686 -> 9748. Already wrong: iOS draws a border on a
  `display:contents` legend, and that border now lies over the fieldset's bottom border, the correct order.
  hyphens-punctuation-001 3387 -> 3407: text now over the line, as CSS says.
- Limit: a collapsed cell holding BOTH a painted block and an inline box over the border can only be right for the block.

## U9 static position starts inside the parent's padding (A6.12) b3f24c8d
- Changed: new `StyleEngine/layout/position/AbsposBlockStaticPosition.swift`, `blockShift` in ComponentRenderer.
  Only block parents without text, only in WPT capture mode.
- Proof (with U8): css-grid descendant-static-position-001 1483 -> 243, -002 1043 -> 323, -003 1083 -> 243.

## U10 align-items: baseline works in a flex row (A9.2) 5a283923
- Changed: new `StyleEngine/layout/flexbox/CSSFlexBaseline.swift`, used by `CSSFlexLayout.swift`.
- Proof: css-multicol/baseline-004 and -006 1081 -> 853, the four letters stand on one line.
- baseline-007 3017 -> 3017: wrong before and after; an iOS `br` line is 20 px instead of 40 there.

## Dropped
- A16.17 (backdrop-filter-plus-filter-2): not visible in the Mac replay, which is already right (red at x=16:
  reference 213, replay 213, simulator 178). It cannot be proved without the simulator. Likely cause, not proved:
  the simulator evaluates the blur inside the page clip in `CaptureCanvas.swift` and repeats the edge.

## Cells that should now pass
None is claimed for certain. The only failing cells that change clearly stay wrong pictures (align-self-016,
display-contents-fieldset-002). The gain of this lane is in pictures that pass today and were wrong.

## Risks
- Numbers come from the Mac replay, not the simulator.
- U8 changes the paint order of nearly every bordered box. Outside the corpus, content that overflows a border now covers it.
- Fixture baselines (tools/visual/baseline, iOS) that may move by antialiasing, U5: Button_Outline, Avatar_Circle,
  Input_Field, Glass_Effect, Edge_DeepNesting. Not touched and not drawn by this lane.

## Unrun tests
None unrun, see the top. The orchestrator may repeat this on the joined tree. The change that makes each class fail:
- VerticalFragmentGeometryTests: `VerticalMulticolPlan.swift`, use `declared` without `verticalBlockBandsPx`.
- GapRulesUnderItemsTests: `GapDecorationsApplier.swift`, `.overlayPreferenceValue(` for `.backgroundPreferenceValue(`.
- AbsposDeadAutoMarginTests: `ComponentRenderer.swift`, `_ = AbsposDeadAutoMargin.zeroed(`.
- DisplayNoneRootStackTests: `ComposedRootStack.swift`, remove `if plans[i].noBox { continue }`.
- RoundedBorderRingTests: `BorderRadiusShape.swift`, take the inset off the radii before the factor; and the ring branch off (`w < 0`).
- OutlineRoundedInnerEdgeTests: `OutlineApplier.swift`, `by: outer` for `by: outer + cfg.width / 2`.
- PositionedOverlayClipTests: `ComponentRenderer.swift`, remove `.modifier(PositionedOverlayClip(style: style))`.
- BorderBehindContentTests: `StyleBuilder.borderBehindContent` always false; `s.borderStaysOnTop` always false.
- AbsposBlockStaticPositionTests: `ComponentRenderer.swift`, `blockShift` zero.
- CSSFlexBaselineTests: `CSSFlexLayout.swift`, remove `+ p.baselineShift[i]`.

## For the next wave
- descendant-static-position-002 and -004, third row: an empty rtl grid item with a 2-px left border is not drawn at
  its place on iOS (before and after). Cause not proved; the runtime hands a grid item
  its row height (`gridStretchHeight`) but no column width, so an empty item probably has no width.
- align-self-016: the item must be 200 px tall (two floats under each other), all three platforms.
- `display:contents` legend still draws its border on iOS (display-contents-fieldset-002).
- A `br` line's height in a larger line-height (baseline-007).
- A16.17 on the simulator.

STATUS: COMPLETE
