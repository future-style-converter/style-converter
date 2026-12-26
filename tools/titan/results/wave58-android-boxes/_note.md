TREE: $LAB/trees/L24-android-boxes

Lane L24-android-boxes, wave 58. Nine units committed, one item (A2.2) dropped. Android only.

## What was checked, and what was not
- One picture round (droid.sh, APK of 03:42 = the committed main code): 158 documents, `feed rc=0`; 37 pictures changed, 121 did not.
  The 37 were scored with the project's own helpers (fitToRefFrame, countOverflowInk, ssim.js 'fast'): the recomputed BEFORE score equals the recorded one on all 37. "score" below is that number, before -> after.
- That round drew all nine units together. The final HEAD was drawn again at 05:11: all 158 pictures are byte-identical to it.
  Drawn for three pages only: the main code at U1, U3, U6 and U7, and HEAD without U2, U7 or U8 (see "Corrections"). So the main code at U1, U3, U6 and U7 compiles by itself; at U2, U4, U5 and U8 it was not built alone.
- Unit tests: the whole Compose suite was run at the final code with the wave57-final corpus present: 4059 run, 0 skipped, 0 failed. See "Tests".
- Not every changed picture was viewed: contain-{body,html}-dir-002..004/-html-001, 3d-rendering-context-002/-003 are judged by numbers equal to a viewed sibling's.

## Units
K = runtimes/compose/src/main/java/com/styleconverter/runtime

U1 ff00c0cd (A5.1, A6.2) flex static position. An absolute child without insets was placed as if it had no size. Now the flex line places it by its own size and margins. K/layout/flexbox/AbsposAlignItemsFallback.kt, OutOfFlowInLine.kt places(), ComponentRenderer PlacedByFlexLoop.
  flex-abspos-staticpos-margin-002 0.9775 -> 1, -margin-003 0.9794 -> 1, position-absolute-007 0.9695 -> 0.9967 (red gone).
  Better, still wrong: fallback-justify-content-001 0.9873 -> 0.9882 (audit target NOT fixed: the small boxes still stand too high); position-absolute-center-001 0.9704 -> 0.9867 (some red left; U1 and U8 both touch it).
U2 fdc2f851 (A14.8) matrix(). It was taken apart with the translation inside the turned frame. Now drawn by its exact matrix. K/transforms/TransformMatrixComposer.takesMatrixPath; the decomposition in TransformApplier is gone.
  3d-transform-outgoing 0.9504 -> 1. content-with-transform-new/old-image: unchanged.
U3 05e03fcd (A2.13) transform origin counted from the margin box. K/transforms/TransformMarginBox.kt conjugate, MarginApplier signedInsets, StyleApplier step 2.
  background-attachment-fixed-inside-transform-1 0.9643 -> 1.
U4 2e1e63f5 (A11.3) auto margins: height + aspect-ratio is a definite width. ComponentRenderer autoMarginAlignment.
  aspect-ratio/auto-margins-001 0.9692 -> 0.9967.
U5 fbbcf2fb (A4.1) ltr text leaf in an rtl box. K/typography/LtrInsideRtl.kt turnsBack.
  contain-body-dir-001..004 and contain-html-dir-001..004: 0.9667 -> 0.9985 each. Slightly better: bidi-tab-001 0.9929 -> 0.9947, dir-style-01a 0.9817 -> 0.9829, dir-style-02a 0.9854 -> 0.9866. hyphenate-character-005: picture moved, score and pixel count equal.
U6 4cda4bb7 (A2.12) column-count does not stop a table being one. K/table/UaTableFold.kt folds.
  background-color-animation-with-table4 0.9935 -> 0.9998.
U7 fd930b76 (A2.15, A13.14) absolute insets count from the padding edge. K/layout/position/AbsposPaddingOrigin.kt.
  3d-rendering-context-and-z-ordering-001/002/003 0.984 -> 1; abspos-container-change-dynamic-001 0.9943 -> 0.9999.
  Better, still wrong: attachment-local-positioning-3 0.9532 -> 0.9878, -4 0.9578 -> 0.9884 (text right, the background tile is too big); boundary-shaping-009 0.7645 -> 0.7685.
  LOWER SCORE: backdrop-filter-backdrop-root-clip-path-2 0.5396 -> 0.469, failing before and after. The absolute box now stands at the right corner (as on iOS); the page is wrong because the padded inline box gets a block's height.
  No effect: containing-block-change-button (expected to move, did not: the green child is still missing).
U8 0b5f515e (A1.1) children of a relative box, or of a static box that a transform makes a containing block, stand below each other. K/layout/position/PositionedBoxStack.kt mode/column.
  clear-with-top-margin-after-cleared-empty-block 0.981 -> 0.9984; abspos-multicol-in-second-outer-clipped 0.9966 -> 0.9967 (red band gone).
  Better, still wrong (red left): anchor-name-multicol-003 0.9598 -> 0.9799, -004 0.9966 -> 0.9966 (narrower red band).
  A1.1 is only PARTLY done: adjoining-float-nested-forced-clearance-003 and clear-on-child-with-margins are unchanged. A float followed by a box with a top margin needs the clearance plan of lane L33.
U9 babb6208 (A16.15) scroll container children keep their heights. K/sizing/ScrollBoxContent.kt applies (WPT capture only).
  backdrop-filter-edge-behavior: score 0.9506 -> 0.9502 and pixels unlike 3122 -> 3722, so both numbers got slightly WORSE. Kept on the picture: the box has its full height, is cut by the frame and shows the red glow the test asks for; Android now looks like web and iOS. The rest is the reference's scroll position, which no runtime applies. It is the only picture U9 moves (32 other carriers unchanged). If the numbers must decide, drop this commit; nothing depends on it.

## Beware at the gate: passes with a wrong picture
- anchor-position-multicol-002 0.9354 -> 0.9655 and anchor-position-multicol-nested-001 0.9336 -> 0.9763 fail today and are now above 0.95, yet BOTH STILL SHOW RED. They may flip to pass; do not count them as repaired.
- anchor-position-multicol-002: 17190 -> 22530 pixels unlike. Its picture is now nearly the iOS one.
- anchor-position-multicol-004 passes today (0.9591 -> 0.9876) and now draws NOTHING below the text where a green box belongs. It was wrong before too (two red boxes, green in the wrong place), and web draws nothing there either.
- Isolated now, pixels unlike / score:
  | page | today | U1..U6 | + U7 (U8 off) | U8 without U7 | all |
  |---|---|---|---|---|---|
  | -002 | 17190 / 0.9354 | same picture | 15630 / 0.9737 | 23960 / 0.9238 | 22530 / 0.9655 |
  | -004 | 4465 / 0.9591 | same picture | 4490 / 0.9575 | 1765 / 0.9876 | 1765 / 0.9876 |
  | nested-001 | 6990 / 0.9336 | same picture | 6878 / 0.9336 | 3422 / 0.9742 | 3118 / 0.9763 |
  U2 moves none of them. U7 puts the big red block of -002 where the reference has its green one, which alone lifts the score over 0.95. U8 empties -004 and lifts nested-001.
- Decision: U7 and U8 stay as they are. In both pages the static transformed box now stacks its children, as CSS asks and as iOS does; what is missing is slicing them per column (58.13), so in -004 they run out of the 100px high first column and are clipped. Limiting U8 to `position: relative` would bring the two red boxes of -004 back and would NOT stop -002 from passing, because U7 alone does that. If the gate owner wants it anyway: add `extractPositionType(component.properties) == PositionType.RELATIVE &&` to the condition of `val stack` in ComponentRenderer; it touches these two pages only. PositionedBoxStackTest would stay green: it asks the rule, not the call site.

## Dropped
A2.2 (percent-wide absolute box in a multicol child without height): only right together with slicing per column (58.13). The width alone gives a strip hanging 500 px down, as on iOS.

## Tests
X = runtimes/compose/src/test/java/com/styleconverter/runtime. All green, each class seen failing with its fix removed (by the checker for U1, U3, U4, U5, U6, U9; by me for U2, U7, U8: 8 of the 9 tests of those three classes failed, the ninth asserts a case that must stay on the overlay).
The two tests added in the corrections ("a static box with a transform is a containing block too", "the static transformed boxes of anchor-position-multicol-004 stack too") were seen failing the same way: shift returns Zero, mode returns OVERLAY.
Classes: layout.flexbox.AbsposAlignItemsFallbackTest (U1), transforms.Matrix2dRouteTest (U2), transforms.TransformMarginBoxTest (U3), spacing.AutoMarginRatioWidthTest (U4), typography.LtrInsideRtlTest (U5), table.UaTableFoldTest (U6), layout.position.AbsposPaddingOriginTest (U7), layout.position.PositionedBoxStackTest (U8), sizing.ScrollBoxContentTest (U9).
They read the wave57-final corpus through CorpusTree.kt/CorpusRun and SKIP when that run is absent (21 of them do in a bare lane tree): check on the joined tree that they ran.
Pinned tests updated (U7): layout.position.PositionedBoxTextTest "the renderer emits the text once, inside the Box, before the children" and layout.position.VerticalFlowStartTest "the positioned branch mounts it". Both looked for the source text `RenderAbsoluteChild(child, verticalFlowStart)`; the call has a third argument now, so they look for `RenderAbsoluteChild(child, verticalFlowStart,`. Nothing else in them changed. No test pinned the old matrix() decomposition.

## Fixtures whose Android baselines may move (found by script, not drawn)
- U8: composition-test (ZOrder_Ascending/Descending/SourceOrder_NoIndex, Nested_OpacityGroup), combinations/transform-abspos-pivot (TAP_*), layout/absolute-positioned-children (APC_Corners), position-keywords (Pos_Relative/Absolute/Sticky), z-index (ZI_*), audit-phase12 (Abs_Top_Right_Only, Inset_Logical_RTL, ZIndex_Negative_Stacking), fixed-sticky-in-scroll (FS_Fixed_InScroll), fidelity/trees/block-flow (B_RelativeAnchor), fidelity/placement/z-stack (PL_ZOverlap/ZTies/ZNegative)
- U3: combinations/perspective-translatez (PTZ_*), transform-list-order (TLO_*), radius-overflow-transform (ROT_SelfRotate_ClippedChild), fidelity/pairwise/pairs-06 (PW_Spacing_Transforms_01)
- U2: transforms/transform-functions (Transform_Matrix), audit-phase12 (Audit_Matrix_SkewTrans)
- U7: layout/absolute-positioned-children APC_MixedStatic (not gated to WPT capture): its absolute child moves 6px right and 6px down, to 10px from the padding edge, which is the place CSS gives it. The other lines of this list do not have an inset child in a px padded box.
- No fixture (446 scanned) has an absolute child in a static box with a transform, filter or the like, so that part of U7 and U8 moves none.
- U1, U4: none found. U5, U6, U9: WPT capture or table cases, none listed.

## Risks and next wave
- U8 keeps the old overlay for: a negative z-index child, floats without a matching clear, list items, text runs, vertical writing. Absolute children without a vertical inset still start at the top of the box.
- U7 moves by px paddings only; percent and em paddings keep the content corner.
- ComponentRenderer.kt is touched by six units: expect merge conflicts with other lanes there.
- Next: the button's absolute child (containing-block-change-button), padded inline boxes that hold only an absolute child, column slicing (58.13), clearance with margins (L33), then U8's two float pages.

## Corrections
1. Two red pins (U7): reproduced, both updated in U7's commit (see "Tests").
2. Three wrong tests (U2, U7, U8): reproduced and corrected in their commits. Matrix2dRouteTest takes the matrix that turns (b != 0); the end-inset child of AbsposPaddingOriginTest is absolute now; PositionedBoxStackTest takes the one box that holds both kinds of children. The runtime was right in all three.
3. Census (U7): right, and U8 had the same gap. Counted again with the runtime's own functions over every document of the run: -002 and -004 were the only pages missing, in both units; both lists in carriers.json have them now. They also stay under U2, whose route they take without a visible change. One test per unit now covers -004.
   The cause is not U7 as the check supposed for -004: U8 empties it. Numbers and decision under "Beware at the gate".
4. APC_MixedStatic: right, moved from U8 to U7 in the fixture list.
5. U9: no change. Both numbers are slightly worse and 0.9502 is 0.0002 above the line, so a small shift from another lane can turn it into a failure. The picture is the right one for an unscrolled page, as on web and iOS. The gate owner may drop babb6208; nothing depends on it.
No main code changed except comments (ComponentRenderer at `val stack`, the head of PositionedBoxStack.kt).

STATUS: COMPLETE
