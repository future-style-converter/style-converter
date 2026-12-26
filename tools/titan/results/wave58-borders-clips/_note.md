TREE: $LAB/trees/L28-borders-clips

# Wave 58, lane L28 (borders and clips), both native runtimes

Branch wave58/L28-borders-clips, one commit per unit. Paths below are in both runtimes (Kotlin and Swift twin) unless said otherwise.

## Units

U1 border width snap (A2.14). A border of 49.75px was drawn and measured as 49.75px; browsers floor it to a whole pixel (css-backgrounds-3 4.3, "snap as a border width"). `BorderSideExtractor.snapWidth`. A width above 0 and below 1 is 1px.
U2 one-axis clip (A9.5). A box with overflow-x: clip only and a 50% radius cut its child at the round corner. The radius counts only if both axes clip. `OverflowConfig.clipsBothAxes`, `StyleBuilder.ownOverflowClipIsRounded`.
U3 table overflow (A1.10). A table box ignores overflow auto and scroll (CSS 2.1 11.1.1). New `TableBoxOverflow`, called in both ComponentRenderers.
U4 3D shades (A3.15). groove, ridge, inset, outset (borders and outlines) used the shades of an older browser. `BlinkBorderShade` now holds the rule measured in Chrome 155 (dark side and light side, black gives 84 and 168).
U5 gap rules in 3D (A6.7). column-rule and row-rule with groove, ridge, inset, outset were one flat band; now two half bands, inset is drawn as ridge and outset as groove (css-gaps-1, css-multicol-1). `GapDecorationPainter.carvedBands`, `GapDecorationsPainter.draw`.
U6 shadow corners (A15.4). The corners of a shadow with spread grew by the whole spread; css-backgrounds-3 6.1.1 keeps a sharp corner sharp and shrinks the growth for small radii. New `RoundedBox`, used by the outset and inset shadow painters.
U7 background clip box (A2.6, A2.10). background-attachment: local ends the background at the padding edge; background-clip padding-box and content-box get the inner radius of that box. New `BackgroundClipBox`; Compose image layers are now cut at background-clip too.
U8 border rings (A2.8, A2.9). Rounded double, groove and ridge borders were drawn as straight lines or one flat ring, and sides of different colours met on a straight edge. New `BorderRingPlan` + `BorderRingPainter` (kt) / `BorderRingView` (swift): pieces follow the outer and inner radius, sides meet on the diagonal.
U9 paint containment (A15.6). `contain: paint` (also strict, content) did not cut the content. Now it does, at the overflow clip edge (padding box, moved by overflow-clip-margin). New `PaintContainmentClip`.

## Dropped

A16.1 (dash rhythm of outlines): lane L13 does it in the same code (`BlinkDashRhythm`), left to L13 as the lane plan asks.
A5.20 (a float over the borders of later siblings): not traced; the audit calls it low value and only useful together with 58.17.

## Checks

iOS (mac.sh on the final code, 86 documents, then ALL 1435 corpus documents): 40 pictures changed, every one looked at or measured, none worse by CSS. Pixels unlike the reference, before -> after:

| unit | picture | before | after |
|---|---|---|---|
| U1 | background-clip-padding-box-001 | 198 pixels unlike Chrome's own picture of the document | 0 |
| U2 | clip-008 | 2949 | 673 (text only) |
| U3 | s-11-1-1b-003, -004 | black strip of 5px | whole 20px square, rows 53 to 72, exactly the rows Chrome paints for this document |
| U4 | nth-child-of-attr-largedom | 7375 | 702 |
| U4 + U8 | border-color-currentcolor | 9040 | 704 |
| U4 + U8 | calc-height-table-1 (still fails, 0.904) | 10776 | 8388 |
| U5 | flex-gap-decorations-017, -018 | 1128 | 128 |
| U6 | fractional-box-with-shadow-new, -old | 112 | 0 |
| U7 | background-clip-content-box-with-border-radius-002, -003 | 582, 2488 | 39, 18 |
| U7 | background-clip-padding-box-with-border-radius-002, -003 | 487, 1249 | 36, 4 |
| U7 | background-attachment-local-hidden | 7 (3996 pixels a shade off) | 0 |
| U7 | attachment-local-clipping-color-1, -2, -3 | 4506, 4506, 31906 | 906, 906, 28306 |
| U7 + U8 | attachment-local-clipping-color-4, -5, -6 | 15860, 15860, 29136 | 339, 339, 13884 |
| U7 + U8 | attachment-local-clipping-image-4, -5, -6 | 50035, 50035, 55600 | 34842, 34842, 40526 |
| U9 | inline-child-with-filter, -with-composited-filter | 1290 | 0 |

s-11-1-1b-003/-004 count MORE pixels unlike the reference (902 -> 1202): their reference is the page of another test (-001) with a caption, 25px lower. The web cell has the same place and passes with 0.9906; iOS goes 0.9917 -> about 0.989.
flex-gap-decorations-023 (passes with 0.9542): its button border is grey now, like Chrome's; the SSIM of the replay goes up (0.9463 -> 0.9485), the count goes 3425 -> 3519.
A pale line one pixel wide is left between ring and background in background-clip-padding-box-with-border-radius-002 (1 of 255 on the diagonal); Chrome has the same line in -content-box-...-002.

Android (droid.sh, 89 documents on the lab emulator, before -> after): local-hidden 759 -> 0; clipping-color-1/-2 4500 -> 780, -4/-5 8942 -> 563, -6 22218 -> 14113; clipping-image-4/-5 43004 -> 35056; background-clip content/padding-box-003 4463 -> 32 and 2615 -> 15; border-color-currentcolor 9177 -> 841; gap 017/018 1144 -> 144; clip-008 3088 -> 836; fractional-box 271 -> 181; inline-child 118 -> 0; nth-child-of-attr-largedom 8164 -> 1493; calc-height-table-1 10814 -> 8426 (still fails); gradient-button 39 -> 26. s-11-1-1b as on iOS. All `contain` documents, css-break borders, clip-path and backdrop-filter neighbours unchanged. Changed pictures looked at.
That run showed one regression: background-clip-padding-box-with-border-radius-002 and -content-box-...-002 (both pass with 1.0) lost their border (4 -> 5654 and 6544). The cut around the colour was opened in one draw step and closed in another, and the border ring that follows was cut too. Fixed in `BackgroundClipBox.fill`: the colour is cut and drawn in one step (new test `the colour is cut and drawn in one step`, seen failing with the old code). Image layers keep the two-step cut only in a box that clips its overflow (`cutImages`), where the border is painted outside those steps. The two pictures are seen now and right, see Corrections.
Difference between the twins: in a box with VISIBLE overflow iOS cuts a background image at background-clip, Android still paints it under the border as before (TODO in ColorApplier.kt). No corpus document shows it.

## Unrun tests

None is left. Kotlin, all changed or new classes through gradle (`:runtime:testDebugUnitTest`): 61 tests, 0 failures. Swift, those classes and 7 neighbours through xcodebuild (Mac Catalyst): 88 tests, 0 failures. After that run U7 got one more Android fix (see Android below); the Kotlin suite was then run again in one JVM outside gradle: 4024 tests, 34 failures, all of them classes that need the Android font classes this setup lacks, the same ones that fail there without my change.
On Kotlin the fix of every unit was taken out once and at least one test failed each time. Not done on Swift: use the table on the joined tree.

| unit | classes (kt / swift) | change that must make them fail |
|---|---|---|
| U1 | BorderWidthSnapTest / BorderWidthSnapTests | snapWidth returns the side unchanged |
| U2 | OneAxisRadiusClipTest / OneAxisRadiusClipTests | clipsBothAxes with `or`; ownOverflowClips at the radius call site |
| U3 | TableBoxOverflowTest / TableBoxOverflowTests | resolve returns its input |
| U4 | BorderShadeBlinkGateTest, BorderFidelityWave3Test, BorderFidelityWave4Test, OutlineShadeDelegationTest / BordersTests | the light shade returns the base colour |
| U5 | GapDecoration3DStyleTest / GapDecoration3DStyleTests | 3D styles take the one-band branch |
| U6 | ShadowSpreadCornerTest, ShadowMarginBoxTest / ShadowSpreadCornerTests | RoundedBox.grown returns radius + by also for radius 0 |
| U7 | BackgroundClipBoxTest / BackgroundClipBoxTests | localEndsAtPaddingBox returns false |
| U8 | BorderRingPlanTest / BorderRingTests, BorderRadiusClipPolicyTests | BorderRingPlan.handles returns false |
| U9 | PaintContainmentClipTest / PaintContainmentClipTests | clipBox returns null / margin returns nil |

Older pins changed because they held the older browser rule: BorderShadeBlinkGateTest (whole), BorderFidelityWave3Test `light band is the declared color made lighter`, BorderFidelityWave4Test `black keeps a visible two-tone`, OutlineShadeDelegationTest `black outline gains two grey bands`, BordersTests.testShadePalette, testShadeBlinkModelDivergesFromFlatMultiplier, testBorderShadesOfChrome; ShadowMarginBoxTest (argument gone); BorderRadiusClipPolicyTests.testNonSelfRoundingBordersKeepLegacyClip (those borders now round themselves).

## Risks

Fixture baselines that may move (not touched): Shadow_Spread, maybe Shadow_Multiple, BorderRadius_Mixed, Edge_InsetRoundShadow.
attachment-local-clipping-* are excluded from the score (wptPass null), so U7 and U8 bring no new passing cell there, only right pictures.
Lane L13 changes dash lengths in the same BorderSideApplier files (other functions): a small text conflict is possible.

## Next wave

attachment-local-clipping-image-1..6: the reference is scrolled by 15px, the runtimes do not scroll a local background image.

## Corrections (after the independent check)

U8 (the crescent, must-fix). True, reproduced from the checker's pictures: 628 and 649 pixels unlike the reference on background-clip-padding-box-with-border-radius-002 and -content-box-...-002, Android. The inner edge of a ring was one round rect, and Skia scales an 80px arc on a 60px side down to 60px. Now `BorderRingPlan.edges` gives every edge as `RoundedBox.parts()` and the painter intersects them (`commonPath` in RoundedBox.kt), as RoundedBox.swift does. Seen on the emulator: 628 -> 23 and 649 -> 28, the crescent is gone.
They are not back to 4, and that is right: what is left is the hairline between two smoothed edges (ring and background), at most 85 of 255, and Chrome's own picture of the same two documents (wave57-final web capture) has it too: pixels above 48 of 255 inside the arc, padding-box / content-box: Chrome 38 / 29, Android 19 / 24, iOS 31 / 34. SSIM of these cells: Android 0.9973 / 0.9967 (it was 1.0), Chrome's own 0.9961 / 0.9969. Both still pass. Before, Android painted the background under the border, so no edge showed.
All other Android pictures of U6, U7 and U8 (43 documents) and 10 neighbours (css-break borders-003/-004/-005/-008, clip-path content/paddingBox-1e, backdrop-filter-clip-radius-zoom, -clip-rect-2, -clip-rect-zoom, box-shadow-001): the captures are byte-identical to the build the checker saw wherever it drew them; the 10 neighbours are unchanged against wave 57.
U6 (inset shadow, minor). True. `InsetShadowPainter.kt` now takes the hole's corners from `RoundedBox.spread` (`ShadowGeometry.insetHoleRadiusPx`), like iOS. No corpus document has an inset shadow with a spread; box-shadow-001 (the only inset one) is unchanged. A fixture with an inset spread may move on both platforms.
U7 (test, minor). True. New test `only a rounded box takes the rounded fill` tells the two fills apart.
Tests (gradle, on the corrected code): 14 classes of borders, shadow, clip box and paint containment, 104 tests, 0 failures. Each new test seen failing with its fix taken out: BorderRingPlanTest `the inner edge keeps an arc longer than its side`, BackgroundClipBoxTest `only a rounded box takes the rounded fill`, ShadowSpreadCornerTest `the hole of an inset shadow grows by the same rule`. No Swift file changed.
carriers.json: no change needed, both cells were listed under U7 and U8 and the inset change reaches no document.
Commits after the rebase: U6 d70930998, U7 c8488139e, U8 5688d8b94, U9 ceb6315af; U1 to U5 as before.

STATUS: COMPLETE
