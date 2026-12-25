TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L17-multicol

# Wave 56 lane L17-multicol

Four units, four commits on `wave56/L17-multicol`, in this order: U2 15d31841, U4 2f63efe6, U1 e7c295ee, U3 d8fe6e10 (hashes after the corrections at the end of this note).
U3's iOS half needs U1 (it uses U1's slice plan and window view). U2 and U4 stand alone.
Converter, wire and web runtime are untouched. All four units act only in the composed WPT capture.

No device was used. iOS pictures below are Catalyst rasters of the runtime on a copy of the composed canvas; Android is unit tests and code reading only.

## U1-ios-slices (iOS) — built
Wrong: iOS plans column slices before layout. It gave up on a child with no declared height, and never sliced when a container held several children.
Changed:
- `StyleEngine/columns/MulticolInkExtent.swift` (new): proves a box's height from the IR for plain px boxes. It is an allow-list; any other property refuses.
- `MulticolSlicePlan.swift` `run` (new): several children in a definite-height `column-fill: auto` container, using the run plan Compose already has; only when a child really crosses a column edge.
- `MulticolSliceWindows.swift` (new): one clipped window per band.
- `ColumnsApplier.fragmentPlan(childProvenInkPx:)`.
- `MulticolCaptureBox.swift` (new): the container's used box and `slicePlan`; `ComponentRenderer` has the branch and a five-line accessor (`multicolBox`).
Proof: `MulticolInkSliceTests` (9 tests, 7 before the corrections). Fix switched off: `testBlockInInlinePaintsAFullGreenSquare` (7500 red px) and `testBorders002PaintsSlicesInColumnsTwoToFour` fail. The others test the pure functions and cannot see the switch.
Predicted ios: block-in-inline-001/002/003 pass (sure of the picture: exact green square); borders-002 passes, thin (Android's same picture scores 0.9582).
Also moves, for the better: borders-001 (P 0.9679, now cut 100 + 20 like the reference) and background-image-005 (P 0.9815, becomes Android's picture, P 0.9966; both still show red that the reference does not have). Both are on the must-not-move list; the move is an improvement.
Unchanged against the prediction list: block-in-inline-011.

## U2-hyphen-break (Android) — built
Wrong: Compose text does not break a line after a literal hyphen when the word would overflow; Chrome does.
Changed: `typography/wrapping/HardHyphenCuts.kt` (new), `PreBreakPipeline` (`hardHyphenBreaks`, `tookHardHyphen`), one call site in `ComponentRenderer`.
Proof: `HardHyphenCutsTest` plus the pre-break and greedy-breaker suites pass. Trigger forced off: 4 `HardHyphenCutsTest` tests fail, among them `borders006BreaksAfterTheHyphenLikeTheReference`.
Pin touched: `PreBreakPipelineTest` (a comment only).
Predicted android: borders-006, borders-007 pass (fairly sure). May improve: cross-fade-cross-origin-orientation.sub (f 0.9477), text-decoration-line (P 0.9564, on the must-not-move list, one line now breaks as the reference does), hyphens-none-012/013.
Risk: the break is decided with measured widths; on the device a width within a pixel of the limit may fall the other way. A 2 px guard keeps rounding cases (anchor-center-safe) out. The other listed carriers are caution only; 17 of them (the contain-body/contain-html family and contain-inline-size-fieldset) were added by the corrections.

## U3-spanner-slices (Android and iOS) — built
Wrong: with a painted `column-span: all` child, each box beside it was placed whole in one column and ran out below the container. iOS also drew the spanner one column wide and drew no column rules in multicol containers.
Changed:
- `MulticolSegmentSlices.kt` and `.swift` (new twins, same G-table): each segment balances at ceil(T/N) and shows as one band per column. Refuses unless the cut child is alone in its segment and declares its height.
- Android `MulticolSpannerFlowMeasure`; iOS `MulticolSlicePlan.segments`.
- iOS `MulticolCaptureBox.spansColumns` (spanner width) and `MulticolRuleLayer.swift` (column rules, same geometry as Compose).
Proof: `MulticolSegmentSlicesTest` (Kotlin, 9) and `MulticolSegmentSlicesTests` (Swift, 10). Off: Kotlin `the live paged-001-print children are measured into five bands` fails; Swift `testPaged001PaintsBothBoxesInBothColumns` and `testBalanceOrphans000RuleCoversTheRedGap` (8000 red px) fail.
Predicted: column-balancing-paged-001-print passes on android and ios (fairly sure; the iOS raster has the reference's layout).
Also moves on ios: balance-orphans-widows-000 (P 0.9973, red gap becomes green), broken-column-rule-1 (f 0.9752, becomes the picture that passes on Android at 0.9895: may pass), column-height-009 (f 0.8804, gains two rules, stays a fail, score may go either way).
Android baseline-003/004/006/007 enter the new path with nothing painted in the sliced boxes: no visible change expected.
Not moved: column-balancing-with-span-and-oof-001. Its child declares no height and holds an abspos box; the pass refuses it.

## U4-android-abspos (Android) — built, LOW confidence for the score
Wrong: an auto-width relative child of a multicol published no width, so `width: 100%` on its abspos child stayed a percentage, which the unbounded abspos measure ignores. The box had no width and painted nothing. Found by reading the code; not seen on a device.
Changed: `columns/MulticolAbsposWidth.kt` (new), two fields on `ContainingBlock` (`columnWidthPx`, `absWidthPx`), publish and read sites in `ComponentRenderer`. Only the out-of-flow branch reads it.
Proof: `MulticolAbsposWidthTest` (7). Off: the two "one column wide" tests fail (measured with 6 tests, before the pass-through test was added).
Predicted android: abspos-in-offset-relpos may pass. Expect the left half green and the right half still red, which is what iOS shows and passes with (0.9706). abspos-multicol-in-second-outer-clipped improves, may pass. abspos-inside-relpos-inside-monolithic (P 0.9966, half red today) should become all green.
Still wrong afterwards: the right half of both failing documents. In the first, content overflowing a `height: 0` child is not carried into column two. In the second, an in-flow `margin-left: auto; width: 50%` box is missing; cause not found.
Left out on purpose: relative children without a declared height (abspos-in-opacity-002/003). Their abspos content would run out below the container instead of into the next column, and both cells pass today.

## Blast radius
- iOS U1 and U3: every one of the 131 documents of wave56-open (of 1435) that has a ColumnCount, ColumnWidth or ColumnSpan was drawn with each fix on and off (temporary test and switch, not committed) and compared pixel by pixel. Exactly 10 change; they are the ios lists in `carriers.json`. All 10 pictures were looked at beside the reference. Two renders with both fixes off were identical for all 131.
  Limit: the replica canvas has no root margins and uses the Mac text renderer.
- Android U2, U3, U4: scripts over the IR of all sections, repeating each unit's conditions.
- wire and web: none.

## Final runs at the branch tip
- Compose: `columns.*`, `core.renderer.*`, `core.variables.*`, `layout.position.*` and the wrapping suites: 902 tests, 0 failures.
- SwiftUI (Catalyst): 23 multicol, fragment, gap-decoration, fill and capture classes: 246 tests, 0 failures. The full SwiftUI suite was not run.

## For the next wave
- Android draws a column rule without a colour in gray; CSS (and now iOS) uses the text colour. Only column-height-009 shows it.
- Overflow of a child with a declared, smaller height is sliced on iOS only when it is provable, and on Android not at all.
- Android: find why `margin-left: auto; width: 50%` paints nothing in abspos-multicol-in-second-outer-clipped (needs a device probe).

## Corrections (after the independent check)
All five reports were right. Each fix sits in its unit's own commit.

1. U3 carriers, must-fix. Confirmed: spanners 18 and [32, 18] followed by a 20px box in three columns give a plan (new row G7, `a box behind the last spanner is sliced on its own`). css-multicol baseline-003 and baseline-004 are now in `U3-spanner-slices.android`. No visible change expected: the sliced box is 0px wide and unpainted, and the container keeps its 25px height. That Compose measures the br box at 20px was not run on a device.
   The search was repeated over all sections: 14 documents have a multicol container with a direct spanner, 8 have one deeper down. No further Android carrier. The near ones are refused: baseline-005 (its first segment is text), the two span-and-oof tests (the first child declares no height), abspos-after-spanner and its -static-pos twin (abspos child), always-balancing-before-column-span (the spanner paints nothing, so the older sole-child replay keeps it).
2. U3 last band. Confirmed: a 100px box in three columns showed 2px of the spanner. The last band now ends with the segment, in both twins. New row G6 in both test tables, seen failing on the old code on both platforms.
3. U1 text guard. Confirmed: text is now held against the box's own content width, and against its parent's when the parent is the narrow one. Side padding and borders count; a width that needs layout admits no text. Two new tests, seen failing on the old code.
4. U2 pin. The test now uses the document's 200px box and real Inter advances: untouched at 200 and 196px, cut at 195px. It passed on the old code too, so it is a truer pin and not a new fix. The family is 16 documents, not 20 (contain-body and contain-html, dir and w-m, 001 to 004). They are 4.2px from the trigger and are now listed as caution carriers. A sweep over all texts found one closer document, contain-inline-size-fieldset, about 2px away; it is listed too.
5. Renderer size. The three helpers moved to `columns/MulticolCaptureBox.swift`. The SwiftUI `ComponentRenderer` now gains 36 lines (was 79): call sites and one accessor.

iOS pictures after the corrections: the 131 multicol documents were drawn on Catalyst with the old and the corrected code, and all 131 are pixel-identical. One caution about that check: borders-004 has two renderings that depend on what else ran in the test process. It differed in the first comparison, and old and corrected code each produced both renderings afterwards. The iOS carrier lists are unchanged.
The U1 commit was also built and tested on its own (9 tests, 0 failures).

## Minor remark after the check

The Swift suite stopped at G6 while the comments said both suites carry the same G table. Added `testG7ABoxBehindTheLastSpannerIsSlicedOnItsOwn` (same inputs, offsets, band heights and container height as the Kotlin row) to the U3 commit. `MulticolSegmentSlicesTests` on Catalyst: 10 tests, 0 failures. The G7 row was not run against a switched-off fix. Test only, so `carriers.json` is unchanged.

STATUS: COMPLETE
