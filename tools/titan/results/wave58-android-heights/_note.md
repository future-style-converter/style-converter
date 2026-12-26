TREE: $LAB/trees/L2-android-heights

Lane L2-android-heights, wave 58. Branch `wave58/L2-android-heights`, one commit per unit.
Items: 58.1 (U1), 58.3 and the first half of 58.39 (U2), the second half of 58.39 (U3),
58.2 (U4), 58.23 (U5). All five items are built. U6 to U9 are extra: Android pictures
that pass today and are plainly wrong, found by listing the tests where iOS scores
much higher than Android. They are in no backlog item.

"Lab" is the real Android picture (droid.sh). Scores are `diffWebVsRef` against the
frozen reference, the function of the gate. "Seen failing": the test was run once with
the fix taken out and failed. This holds for U1 to U5 only (31 Compose tests, 13 failures;
Swift 7 failures over 4 tests). Every test of U6 to U11, and one of U4, was NEVER RUN: see
"Unrun tests". The full Compose suite was never run on this branch either; it was started
once and I stopped it because a temporary scan test of mine held it up (201 tests, 0
failures until then). Android lab pictures of U1 to U5 were taken before U6 to U11 existed.

## U1-zero-height-absolute-child (58.1), Android
- Wrong: a block of height 0 gave its height to the one absolute child it holds (a
  positioned `::after`), so the child vanished.
- Changed: `sizing/ZeroHeightOverflow.kt: applies`.
- Test: `ZeroHeightOverflowTest`, "a 0px block shows its positioned after box", on the wire
  of anchor-function-chain-pseudo-elements. Seen failing.
- Should pass: css-anchor-position/anchor-function-chain-pseudo-elements android
  (0.9481 -> 0.9981 in the lab; five green boxes, seen).
- Risk: low. Two carriers; anchor-position-dynamic-005 is unchanged.

## U2-absolute-child-adds-no-height (58.3, 58.39), Android
- Wrong: an absolute child reported its height to the auto-height relative box around it.
  In column-balancing-with-span-and-oof-001 that box measured 200 px for 100 px of flow,
  so `ChildSpec.paint` no longer matched the proof and the columns fell back.
- Changed: `layout/position/OutOfFlowOnlyBox.kt: autoHeight, collapses` (the transform is no
  longer asked for), `ComponentRenderer.kt: RenderAbsoluteChild, absposOverflowMeasure`.
- Source pins: `AbsposTextWrapTest`, `VerticalFlowStartTest` and `PositionedBoxTextTest` look for
  the text of two calls that got one more argument. They now look for the call without its
  closing bracket. Not run since.
- Test: `OutOfFlowOnlyBoxTest`, two new ones; the first is seen failing. The old pin
  "without a used transform nothing changes" encoded the missing measurement (its own
  comment said so) and is replaced.
- Should pass: css-multicol/column-balancing-with-span-and-oof-001 android (0.9443 -> 0.9984).
- All 38 documents of the shape were drawn in the lab: 37 are byte-identical.

## U3-content-higher-than-its-box (58.39), Android
- Wrong: a block of any px height clamped a higher child to its own height; until now only
  0px was exempt.
- Changed: new `sizing/ContentHeightFloor.kt` (a lower bound of the content's height, or
  null when lifting the limit could change something), `sizing/ZeroHeightOverflow.kt`.
- Test: `ZeroHeightOverflowTest`, "a block lower than its content keeps the content whole".
  Seen failing. Old pins "50px high", "float" and the 50px row of the constraints test
  encoded the old limit; replaced by an equal-height box, a vertical box and a percentage child.
- Pictures that pass today and are right now:
  CSS2/floats-clear/adjoining-float-nested-forced-clearance-004 android (0.9745 -> 0.9984, the
  square was cut), css-position/position-absolute-dynamic-relayout-004 android (5836 -> 836
  unlike pixels). css-view-transitions/element-with-overflow is better but still fails (the
  extractor's picture misses the second half on web too).
- The backlog's 98 documents: nearly all are inside a multi-column box, where the limit is the
  column's business and the rule stays off.

## U4-fractional-edges (58.2), Android
- Wrong: Compose adds up rounded heights. Fourteen fieldsets of 19.5 px ended 3 px too low, 24
  list items of 31.25 px ended 6 px too high.
- Changed: new `layout/FractionalStack.kt` plans the exact edges of the page from the IR and
  gives each box the pixels between its rounded edges; `borders/FieldsetFrame.kt` takes its
  inner edges (border line, content) from the same plan; one provider in the harness's composed
  canvas (`ScreenshotCaptureScreen.kt`), one modifier in `ComponentRenderer.kt`.
- Test: `FractionalStackTest`. Seen failing with an empty plan / the renderer reading another id,
  except "the frame of a fieldset snaps its own edges", which passes and was not run without the fix.
- Should pass: css-display/display-contents-dynamic-fieldset-legend-001 android (0.5593 -> 0.9904).
- css-counter-styles/arabic-indic 101 and 102: every row now starts where the reference's does
  (+-1 px); 102 is excluded from the score, 101 is 0.9736 -> 0.9706, letter shapes only.
- Reach: 11 documents get slots, 4 change. No document has a fractional line height that adds up,
  so text needs nothing. The runtime alone (without the composed capture) is unchanged.
- Uses `ContentHeightFloor` of U3: revert U3 only together with U4.

## U5-contents-pseudo-text (58.23), both natives
- Wrong: the gap of 117 px was the fieldset's own `::after`, drawn one letter per line beside a
  full-width box; generated text of `display: contents` elements was lost; such an element kept
  its box and border as soon as it had a pseudo-element; on Android a `::before` stood left of
  the frame of a legend.
- Changed: new `content/ContentsPseudoText.kt` and `StyleEngine/content/ContentsPseudoText.swift`,
  a pass over the tree beside `PositionedPseudo.mounted` (called from `SlotComposer.compose` and
  `FixedHoist.split`): the text joins the element's own text or becomes an anonymous line.
- Tests: `ContentsPseudoTextTest` (4) and `ContentsPseudoTextTests` (4), on the document's wire;
  all seen failing. `FieldsetBoxTest` "a legend without a box is no rendered legend" pinned the
  kept box and now asserts that its text stands in the fieldset.
- Should pass: css-display/display-contents-fieldset-002 android (0.4507 -> 0.9955; the picture is
  the reference's, seen) and ios (0.7816 -> 0.9973 in the Mac replay, seen).
- Not built: the padding default of a fieldset in em of an inherited font size. No document has
  one (all five fieldsets without a wire padding have the default size).

## U6-ltr-text-in-rtl (extra), Android
- Wrong: a text box with its own `direction: ltr` inside an rtl box was set from the right.
- Changed: new `typography/LtrInsideRtl.kt: applies`, called where `ComponentRenderer` provides the direction.
- Lab, seen: contain-body-dir-001..004 and contain-html-dir-001..004 0.9667 -> 0.9985; bidi-tab-001,
  dir-style-01a and -02a slightly better; hyphenate-character-005 same score and same look; the
  other carriers are pixel-identical.

## U7-ratio-calc-size (extra), Android
- Wrong: `calc-size(auto, …)` lost the aspect ratio; auto margins did not centre a box whose width
  comes from its ratio.
- Changed: new `sizing/RatioCalcSize.kt`, `SizingApplier.applySizing`, `ComponentRenderer.autoMarginAlignment`.
- Lab, seen: calc-size-aspect-ratio-001 0.9709 -> 0.9984, -002 0.9713 -> 0.9984, auto-margins-001
  0.9692 -> 0.9967.
- CUT BACK after the pictures: my first form also took padding and borders out of the ratio, on both
  natives. Lane L30's U1 (`RatioUsedSize`) does that and more, so I removed mine. The lab app had the
  first form in it; the kept lines are the same, but the cut-back tree itself was NOT compiled.
  block-aspect-ratio-004 to -007 are therefore L30's to claim, and get worse again if L30 U1 is dropped.

## U8-evenodd-path (extra), Android
- Wrong: the fill rule of `clip-path: path(evenodd, …)` was read past; a frame was filled.
- Changed: `ClipShape.Path.evenOdd`, `ClipPathExtractor.extractPath`, `ClipRectShapes.createPathShape`.
- Lab, seen: clip-path-path-002 0.9824 -> 0.9983 (a frame); clip-path-path-001 unchanged.

## U9-clipping-boxes (extra), Android
- Wrong: higher content of a box with `overflow: clip | hidden` was cut to the box's height BEFORE it
  was moved by its own `top`, so part of the box stayed empty.
- Changed: `sizing/ZeroHeightOverflow.kt: applies` (U3's rule also for boxes that clip; scrollers stay out).
- Old pins "clips" (HIDDEN) in `ZeroHeightOverflowTest` became "scrolls" (SCROLL).
- Lab, seen: css-overflow/clip-002 0.9779 -> 1, clip-003 0.9844 -> 0.9997, clip-004 0.9694 -> 1,
  clip-005 0.9689 -> 0.9991. The other 28 carriers are pixel-identical.

## U10-insets-from-padding-box (extra), Android
- Wrong: `top: 0` of an absolute child counted from the content box of a relative container, too low by
  its padding (CSS 2.1 §10.1 says padding box; iOS had it right).
- Changed: new `layout/position/PaddingBoxOrigin.kt`, mounted in `ComponentRenderer.RenderAbsoluteChild`.
- Not behind the capture mode: the product changes too. Fixture whose Android baseline moves:
  fixtures/properties/layout/absolute-positioned-children.json, APC_MixedStatic (by 6 px).
- Not handled: a child stretched between two insets; percentage insets; children of an absolute,
  fixed or sticky container (`PositionedParentFlowSlot`, whose header names the same gap).
- Lab, seen: 3d-rendering-context-and-z-ordering-001..003 0.984 -> 1, abspos-container-change-dynamic-001
  0.9943 -> 0.9999.
- FALSE PASS: css-anchor-position/anchor-position-multicol-002 android goes 0.9354 -> 0.9736 and will count
  as passed. ITS PICTURE IS WRONG: red and yellow where the reference is one green box. Only the red box
  moved to its right place. Do not book it as a gain.
- anchor-position-multicol-004 android goes 0.9591 -> 0.9575 (still passes; wrong before and after, red
  shows). anchor-position-multicol-nested-001 stays at 0.9336. backdrop-filter-backdrop-root-clip-path-2
  0.5396 -> 0.6982, still fails.

## U11-button-with-elements (extra), both natives
- Wrong: a `<button>` was always drawn as a widget with a label, so elements in it were lost (Android)
  or stood under a grey stub (iOS).
- Changed: `UAWidgetsResolve.holdsBoxes` (Kotlin and Swift). Only with a background on the wire.
- iOS (Mac replay, seen): containing-block-change-button 0.9962 -> 1.0000. The other button pages checked
  (appearance-button-001, position-absolute-semi-replaced-stretch-button) keep their numbers.
- Not handled: in-flow elements in a button are not centred vertically; no page has them.
- Lab, seen: containing-block-change-button android 0.9869 -> 1 (with U10).

## Unrun tests
Written, never run and never compiled as tests (rule 20; the app itself compiled). Class: change that must make it fail.
- LtrInsideRtlTest: in `LtrInsideRtl.applies` drop `|| component.properties.any { … }`.
- RatioCalcSizeTest: make `calcSize` in `SizingApplier` call `calcSizePreferred` always (test 1); drop the
  AspectRatio clause of `hasDefiniteWidth` (test 2). It drives the real modifier chain through a small
  fake layout; if that fake fails to run, the fault is in the test.
- ClipPathExtractorTest "an evenodd path keeps its hole": `evenOdd = false` in `extractPath`.
- ZeroHeightOverflowTest "a clipping box does not shorten…": take CLIP and HIDDEN out of the accepted set.
- PaddingBoxOriginTest: `shift` returns `0f to 0f`; the last test: mount removed from the renderer.
- UAWidgetsResolveTest.aButtonWithElementsIsABox and UAWidgetsTests.testAButtonWithElementsIsABox:
  `holdsBoxes` answers false.
- FractionalStackTest "the frame of a fieldset snaps its own edges" (passes; not tried without the fix):
  leave the frames out of `slots`.
- Run again because of changed pins: AbsposTextWrapTest, VerticalFlowStartTest, PositionedBoxTextTest,
  OutOfFlowOnlyBoxTest, FieldsetBoxTest; and SeamReachabilityTest (new files).

## For the next wave (seen, not fixed)
- css-flexbox/abspos/position-absolute-007, flex-abspos-staticpos-margin-002/003 android: an absolute flex
  child is centred as if it had no size.
- css-gaps/flex/flex-gap-decorations-007 android: `align-items: flex-end` is ignored when lines wrap.
- css-view-transitions/3d-transform-outgoing android: shifted and clipped.
- CSS2/floats-clear/clear-with-top-margin-after-cleared-empty-block android: 20 px short.
- css-tables/collapsed-border-positioned-tr-td android: 1 px.
- css-anchor-position/anchor-fieldset-001 android: the purple square is missing.
- css-position/position-absolute-center-001: wrong on both natives.

STATUS: PARTIAL — U1 to U11 are committed; the tests of U6 to U11 and four changed pins were never run, and U7 was not compiled after it was cut back.
