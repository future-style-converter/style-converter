TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/R2-vertical

# Wave 56 repairs, R2-vertical: iOS vertical text

Branch `wave56/R2-vertical`, three commits on campaign/wave56 @ 46180096. **L16 U5b-ios-rotation (104c9507) stays.**

| commit | unit | repairs |
|---|---|---|
| 85468857 | U1-initial-mode (converter) | (b) |
| df552780 | U2-upright-inherits (both natives) | (a) |
| cd4663c6 | U3-vertical-rtl (iOS, one rule on both natives) | (c) |

The units are independent of each other in code.

## How the iOS pictures were proven

The Catalyst method of the L16 note: the harness's `ComposedCaptureCanvas` compiled into the test target (not committed),
all 1435 per-test documents of wave56-probe rendered before and after. At base it is within 0.003 of the recorded iOS scores
on the six documents compared. **Before against after, exactly five pictures differ, all five fail in wave56-probe on iOS,
and the other 1430 are identical to the pixel.** So no iOS cell that passes today can be moved by this branch. Scores below
are from this method, not from a device. There is no such method for Android.

| iOS document | before | after | picture |
|---|---|---|---|
| direction-upright-002 | .594 | .605 | letters upright where the reference has them upright, sideways in the sideways boxes; order of columns now as in the reference |
| direction-upright-001 | .547 | .554 | glyphs painted once, not twice |
| available-size-011 | .933 | .936 | glyphs painted once; still one column (`max-height` is no wrap budget) |
| text-decoration-inset-orthogonal-block-001 | .742 | .739 | "horizontal" horizontal again |
| disclosure-styles | .670 | **.629** | every item readable, upright way round, in the reference's order, inside its box. The score FALLS although the picture is better |

## (a) direction-upright-002: repaired

- Cause: as traced. `text-orientation` is inherited (css-writing-modes-4 5.1), neither native inherited it.
- Changed: `InheritedText.inheritedTypes`, `INHERITED_PROPERTY_TYPES`; the comments that said otherwise (StyleBuilder,
  both VerticalInlineAxis files, table-row-inherit-bake.mjs, whose bake is still needed for web).
- The double painting: SwiftUI centres and draws a subview its layout does not place. A layout cannot hide a subview, so
  the fallback sits in `UprightFallbackSlot`, which has size zero (and is clipped away) for one special proposal, sent only
  when the plan succeeds. A declined plan places it as before.
- Tests: InheritanceWave9Tests, InheritanceAndFlexGatingTest (lists extended), `testCellsUnderAnUprightBoxStandUpright`
  and its Kotlin twin, `testUprightRunHasTheInkOfOneLabel` (295 dark pixels without the fix, 156 for one label).
- Reach: 14 documents declare `text-orientation`. On ch-units-vrl-001/002/005/006 the cells already carry the same value;
  003/004/007/008 and direction-upright-001 declare it on the box with the text; the four checkbox / radio documents
  inherit `sideways`, which for Latin text is what `mixed` does. Only direction-upright-002 changes.
- Not repaired there: no cell backgrounds, no ruby, frame colours, boxes one per line. All older.

## (b) text-decoration-inset-orthogonal-block-001: repaired to what it was, and web now passes

- Cause: not the merge. The `div` says `writing-mode: initial`; the converter did not parse the keyword and sent an unknown
  property, so the runtimes never saw an own writing mode. The rotation only made it visible.
- Changed: `WritingModePropertyParser` and `TextOrientationPropertyParser` read `initial` as the initial value
  (css-cascade-4 7.1). `inherit` and `unset` stay undeclared, which already means the parent's value.
- Proof: converter test; web probe .7469 -> **1.0000 PASS**, picture opened, equal to the reference. iOS shows the three words
  horizontally, as before the wave; "vertical" and "text" are still not turned (text mixed with child boxes has no vertical
  path on iOS) and there are no underlines. Android: "horizontal" should stand horizontally now.
- Reach: the only document of the 1435 with an unparsed `writing-mode` or `text-orientation` keyword.
- `direction: initial` is dropped the same way; no corpus document has it, left alone.

## (c) disclosure-styles: three causes, repaired; bullets not

- Upside down = the rotation. SwiftUI mirrors a rotation under rtl. `VerticalRotatedRunModifier` now turns in physical
  coordinates and hands the direction back to the label, so rtl lines also end at the bottom, as in the reference.
- Open over closed = NOT the rotation. The list's items were stacked downwards, each one box height (160 px) below the
  last; already so in wave56-open, but there the horizontal words fell into free space. The guard that keeps bare inline
  text in one line took `<li>` for such text. List items are block-level, so they go side by side: `VerticalInlineLeaf`
  on both natives. The `<option>` lists it was made for keep their lane (tested).
- Order of rtl blocks = `VerticalBlockFlowLayout` was mirrored under rtl too; `VerticalBlockFlow` pins it. Compose always
  placed physically.
- Tests: `VerticalRtlFlowTests` (Catalyst rasters of the real box), `VerticalInlineLeafTest`.
- Reach: `<li>` in a vertical mode occurs in this document only. An effective direction of rtl inside a vertical writing mode
  (own or inherited) occurs in 19 of the 1435 documents: this one, direction-upright-001/002, and the 16 listed in
  "The other 16 rtl-vertical documents" below, none of which changes. (An earlier version of this note named only the three.)
- Left: the bullet stands beside the middle of its item instead of before its first letter, which needs a vertical marker row on
  both natives; bullets instead of triangles is the marker text, not this.

### The other 16 rtl-vertical documents

U3 has three parts. The rotated-run turn (iOS) needs a text run. `VerticalBlockFlow` (iOS) needs a vertical block container with
in-flow children. The list-item rule (both natives) needs an `<li>`. None of the 16 has text, a pseudo, a marker or an `<li>` in
an rtl-vertical box, so only `VerticalBlockFlow` could reach them. "No text" alone does not settle that one, so its gates were
replayed per document. All 16 render byte-identically before and after on Mac Catalyst (compared again on the checker's two
sets of 1435 pictures). On Android U3 changes nothing but the list-item rule, so it cannot reach them.

| documents | wave56-probe, iOS / Android | why `VerticalBlockFlow` leaves them alone |
|---|---|---|
| css-anchor-position/anchor-center-overflow-001..004 | not scored (tagged not applicable, `scoreEligible: false`) | the rtl-vertical boxes hold only absolutely positioned children; the gate needs an in-flow child |
| css-flexbox/abspos/abspos-autopos-vlr-rtl, -vrl-rtl | pass .9974 / .9967, both | same; also a flex container, which has its own layout |
| css-flexbox/alignment/flex-align-baseline-column-vert-lr-rtl-wrap-reverse, -vert-rl-rtl-wrap-reverse | pass .9721 / .9713, both | flex container, laid out in the flex branch |
| css-tables/collapsed-border-sideways-rl-rtl-overflow, -vertical-rtl-overflow | fail .8732 / .8549, both | table and rows take the table-track branch, which is tested first |
| css-tables/collapsed-border-vertical-lr-rtl-overflow | fail .8675 / .8578 | same |
| css-writing-modes/abs-pos-border-offset-001 | fail .9063 / .9060 | containers hold only absolute children, or a child with its own writing mode, which the gate refuses |
| css-writing-modes/abs-pos-border-offset-002 | fail .8368 / .8395 | same |
| css-writing-modes/abs-pos-border-offset-003 | pass .9926 / .9853 | **one box does reach it** (the fifth `.parent`, vertical-lr rtl): it has one in-flow child, the layout is exactly as wide as that child, so mirroring moved nothing; the child is transparent as well. The blue box is absolute and not part of this layout |
| css-writing-modes/dynamic-offset-vrl-rtl-001 | pass 1.0000 / 1.0000 | the rtl-vertical box has no children |
| css-writing-modes/dynamic-offset-vrl-rtl-002 | pass .9955 / .9955 | same |

So 7 of the 16 pass on both natives, and all 7 keep their picture on iOS.

## (d) inline-box-border-vlr-001: not touched

The width comes from the span's own box: `border-left: 20px` takes part in its layout, so the second box is 20 px wider than
the first. It was 20 px wider before the wave as well (34 against 14 px, now 47 against 27). The rotation code only turns the
label and never sees the border. The rule needed (borders in the block direction of an inline box do not grow the line,
CSS 2.1 10.8.1) belongs to inline spans on both natives. The rotation makes this picture more like the reference: keep it.
The iOS pass is earned by score only.

## Tests run

- SwiftUI on Catalyst: whole suite green. Compose `:runtime:testDebugUnitTest`: 3785, 0 failures. Converter: 592, 0 failures.
  Tooling: table-row-inherit-bake 6 pass.
- Every new or extended test was seen failing with its fix removed (two mutation runs; restored from the commits).
- No old expectation was changed; two lists were extended.
- After the checker's finding (note only, no code change): VerticalRtlFlowTests, VerticalRotatedRunTests and
  InheritanceWave9Tests run again on Catalyst at cd4663c6, 14 tests, 0 failures.

## Risks

- Android has no picture proof. Look at direction-upright-002, disclosure-styles and text-decoration-inset-orthogonal-block-001
  on the next device run; all three fail on Android today.
- disclosure-styles iOS will read as a score loss (about .04). Judge the picture.
- Plain CSS `rotate()` on an rtl element may be mirrored by SwiftUI in the same way; not examined.

STATUS: COMPLETE
