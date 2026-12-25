TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L16-vertical

# Wave 56, lane L16-vertical

Branch `wave56/L16-vertical`, seven commits on campaign/wave56 @ 9e7de932. All six planned units are built.
U5-ios-rotated is two commits (U5b = the turn on iOS, U5a = the start corner on both natives); `carriers.json` and
the plan call them together `U5-ios-rotated`.

| commit | unit | web | iOS | Android |
|---|---|---|---|---|
| eb3c6ab2 | U1-grid-start | - | - | 2 flips |
| ac755693 | U6-h1-axis | 2 flips | (with U5) | (with U4 + U5) |
| 94f3d99d | U2-row-mode | 2 flips | 2 flips, 2 more with U5b | 2 flips, 2 more with U4 |
| fc5680eb | U4-android-pad | - | - | 1 flip |
| bf38b299 | U5b-ios-rotation | - | 2 flips | - |
| 3d7cdd7a | U5a-static-anchor | - | 2 flips | 2 flips |
| a44e89e3 | U3-static-side | - | 1 flip | 1 flip |

**Dependencies.** U3 needs U5a (it uses `VerticalFlowStart`). U2 on ch-units-vrl-005/006 needs U4 on Android and U5b on
iOS. inset-012/-013 on iOS need U6 + U5a + U5b, on Android U6 + U4 + U5a. `VerticalFlowStartTests` needs U5b, so U5b sits
before U5a in the branch. The U5b test commit also adds a case to `UprightLineMetricsTests` (from U2).

## How the iOS pictures were proven without a simulator

A throwaway Catalyst test (removed again, not in the branch) compiled the harness's own `ComposedCaptureCanvas` into the
test target and rendered whole per-test IR documents to PNG, scored with `inject-wpt-block`'s `diffWebVsRef` against the
frozen refs. **At base it reproduces the recorded wave56-open iOS scores within 0.002** on every document whose IR had
not changed. All 1435 per-test documents of wave56-open render in about 20 s, so it was run twice over the whole corpus
(base sources against this branch, same IR): 47 pictures differ; 8 of them by at most 4/255 (gradient noise), the other
39 are vertical-writing documents and all of them are in `carriers.json`. The method is worth keeping for the next wave.

There is no such probe on Android: Android is unit tests on the real wires, arithmetic, and the replayed pixel edits.

## U1-grid-start (Android)

- Wrong: a block grid with `width: auto` arrives with a minimum width equal to its container but reported only its tracks;
  Compose centres a layout that reports less than its minimum, so the grid slid to the middle.
- Changed: `layout/grid/GridReportedWidth.kt:px` (new), call site in `GridRenderer.kt`.
- Proof: `GridReportedWidthTest`; without the fix 1 failure (expected 356, was 202).
- Predicted: img-intrinsic-size-contribution-001/-002 android .8826 -> ~.961 (the iOS picture, which has the grid at the
  left, scores .9613). HIGH.

## U6-h1-axis (extractor)

- Wrong: the UA `h1 { margin-block }` was baked as margin-top/bottom in vertical modes too.
- Changed: `tools/titan/ua-heading-axis.mjs` (new: `usedWritingMode`, `uaHeadingPropsForMode`), call site in
  `extract-fixture.mjs` buildComponents.
- After the check: an author `margin-left` / `margin-right` on the h1 now beats the UA margin, each side on its own.
  `margin-inline-*` needs no guard: in a vertical mode it is top / bottom, so it never meets the two UA margins.
- Proof: `ua-heading-axis.test.mjs` 5 pass, 2 fail without the unit; the author-margin test fails (21.44px, not 5px)
  without the new guard. Web probe `l16-a`: inset-012 .9856 PASS (was .9405),
  inset-013 .9872 PASS (was .9417); inset-001 .987, inset-014 .9975 unchanged.
- Census over all sections: a UA heading in a vertical mode occurs in inset-012/-013 only.
- Risk: L18's heading-margin unit touches the same call site; expect a small merge conflict.

## U2-row-mode (extractor + both natives)

- Wrong, three things: a table row's writing-mode / text-orientation / line-height never reached its cells; a line-height
  in `ch` was dropped by both natives; an upright column took its width from the glyph and its advance from the horizontal
  line box (five digits = 125 px on Android, 121 on iOS, 120 in Chrome).
- Changed: `tools/titan/table-row-inherit-bake.mjs:rowInheritedProps` (new). Compose `typography/text/UprightLineMetrics.kt`
  (new), used by `VerticalRunIntrinsics.kt:uprightFlowMeasurePolicy`, `VerticalTextFlowLayout.kt` and the label. SwiftUI
  `StyleEngine/typography/writing/UprightLineMetrics.swift` (new), used by `VerticalTextFlowLayout.swift`, the label, and
  `StyleBuilder` (the `ch` measurement is now the shared `StyleBuilder.chPx`; same code, moved).
- After the check: `inherit` / `unset` / `revert` on the cell or on a row now means the value further out, for all three
  properties. A row line-height that cannot be written on the cell (font-relative and the font changes; or `font` beside
  `line-height: inherit`, whose order the merged bag does not keep) puts `row-line-height-not-baked` in the lossy reasons,
  and an outer row's line-height no longer steps in for it. Both new tests fail without the change.
  All 1435 tests of wave56-open, put through the static extractor (no post-load pass) before and after both follow-ups, are byte-identical: no picture moves and
  `carriers.json` is unchanged.
- Not handled: a `font` shorthand on a ROW should reset an outer row's plain-number line-height; no corpus document has it.
- Proof: `table-row-inherit-bake.test.mjs` 6 pass; the unit's own tests fail without the fix; `UprightLineMetricsTest` (Compose), 2 failures
  without it; `UprightLineMetricsTests` (Catalyst raster of the real table), 3 failures without it (6 and 25 px, not 63
  and 120). Web probe: 001/002 .9761 PASS (were .9254), 005/006 .9761 (were .9578), 003/004 same, 007/008 .917 FAIL as before.
  iOS probe: 001/002 .8771 -> .9725, 003/004 .9536 -> .9725, 005/006 .9420 -> .9720, 007/008 .911 -> .914 (still fail).
- Predicted: iOS 001/002/005/006 PASS (HIGH). Android 001/002 PASS (MED-HIGH), 005/006 PASS (MED, needs U4).
- Census: 261 row components scanned, exactly these 4 documents declare any of the three properties; `ch` line-heights
  occur in the same 4.
- direction-upright-001/-002 change on both natives and stay far below the pass line (iOS probe .549 -> .547, .610 -> .594).

## U4-android-pad

- Wrong: the rotated branch kept a hard-coded 4 dp padding where the horizontal label uses 0 in composed captures, and
  skipped the line-box snap: every rotated run was 8 px too big and 4 px in.
- Changed: `ComponentRenderer.kt` `verticalGlyphRun` modifier.
- Proof: `RotatedRunBoxTest`; fails without the fix. Replayed on the recorded pictures: line-through-vertical .9447 ->
  .9571 PASS, orthog-block-001 .9531 -> .9928, flex-gap-031/032 .9585 -> .9609, select-vertical .955 -> .9625,
  available-size .978-.985 (no passing cell falls below .95).
- Predicted: line-through-vertical android PASS (MED, thin margin).

## U5-ios-rotated

- U5b wrong: iOS drew Latin text in a vertical mode horizontally. Changed: `Renderer/VerticalRotatedRunLayout.swift` (new),
  applied to the leaf label in `ComponentRenderer.swift`; the label wraps at the box's height
  (`VerticalUprightGate.budgetPx`) and is turned +90, or -90 for sideways-lr. WPT capture only: the dark-stage
  baselines were taken without it and do not move.
- U5a wrong: an inset-free absolute box in a vertical container was put at the top left. Changed:
  `layout/position/VerticalFlowStart.{kt,swift}` (new) and the positioned-child mounts of both renderers.
- Proof: `VerticalRotatedRunTests`, `VerticalFlowStartTests` (Catalyst rasters), `VerticalFlowStartTest` (JVM); each fails
  without its fix (e.g. ink 222 wide instead of 38). iOS probe: line-through-vertical .910 -> .9709, inset-012 .8933 ->
  .9761, inset-013 .8968 -> .9741, orthog-block-001 .944 -> .9971 (not in the plan's list).
- iOS passing cells that move and stay passing: available-size-001/003/005/012/013/014 .9771 -> .9751, select-vertical
  .9616 -> .9600, flex-gap-031/032 .9592 -> .9596, baseline-with-orthogonal-flow-001 .9834 -> .9826, available-size-002/004
  .9796 -> .9843, -017/018 .9785 -> .9823, float-vlr-014 same. The .002 falls are real: the red and green boxes now have
  the right shape but are still not on top of each other.
- Predicted: the four iOS cells above PASS (HIGH); Android inset-012 ~.97, inset-013 ~.97 (MED).
- inset-012/-013 pass with the underline under the whole heading instead of only "brown"; that is a separate gap.

## U3-static-side (both natives)

- Wrong: a child with its own writing mode was laid out full-width at the left of its vertical container; the inset-free
  absolute box in it took up room (Android) or sat in the corner (iOS).
- Changed: `layout/position/VerticalBlockStartChild.{kt,swift}` (new) and call sites in both renderers. Gate: relative
  block container with declared width and height, exactly one in-flow child, that child declares its own writing mode and
  no width/float/display, no text in it. Census and corpus A/B: abs-pos-border-offset-003 only.
- Proof: `VerticalBlockStartChildTest(s)`; without the fix blue is at (25,10) instead of (65,10), (55,30) on iOS.
  iOS probe .9361 -> .9926 PASS (HIGH). Android predicted ~.98 (MED-HIGH).
- Known rest: case 4 (rtl child) is 10 px too far left on both natives, and case 5 probably so on Android, because the
  border band is mirrored under rtl (`StyleApplier.borderContentInset` uses start/end). Left alone: it is a global rule.

## Tests run on the final tree

- Compose: whole `:runtime:testDebugUnitTest` suite, green.
- SwiftUI on Catalyst: whole suite, 2251 tests, 3 failures, all `IRDecodeSeamTests`, which read the gitignored corpus run of
  record that is not in a lane tree ("no such file"). None touches this lane.
- Tooling: `node --test` on the two new files + `extract-fixture*.test.mjs`: 541 pass, 0 fail.
- The commits that are now 94f3d99d, bf38b299 and 3d7cdd7a (native sources unchanged since) were each built and tested alone on iOS. The Android halves were built only
  together.
- No pinned test was changed.
- The "fails without the fix" runs removed all units' fixes at once, one build per platform; each unit's own test class failed,
  then the sources were restored from the commit.

## Risks

- L5's `U5-ios-rtl-overlay` edits the same iOS overlay (`positionedChildren`). If it makes the overlay physical, the pinned
  x = 55 of case 4 in `VerticalBlockStartChildTests` may become 65, which is Chrome's value: update the pin, do not revert.
- Android has no end-to-end picture yet, and the Android placement of U3 and U4 is proven only by gate functions and by
  string checks on `ComponentRenderer.kt`: no Android test measures where the box or the run lands, and the geometry tests
  there cannot fail from a renderer mistake. Look first on the device run at abs-pos-border-offset-003,
  line-through-vertical (thin), ch-units-vrl-003/004 (a thin pass at .9508 that U2 changes) and ch-units-vrl-005/006.

## For the next wave

- `VerticalUprightTextFlowLayout` (iOS) never places its fallback subview, and SwiftUI draws an unplaced subview centred: the
  glyphs of available-size-011 and direction-upright-001 are painted twice. The comment there says the opposite.
- available-size-011 iOS plans one column because `max-height: 1em` is not a wrap budget.
- A rotated run in a `-rl` box with a declared width should stand at the RIGHT edge; both natives draw it left
  (flex-gap-decorations-031/032).
- ch-units-vrl-007/008 stay a wall on all three platforms.
- `webprobe.sh` needs the gitignored `tools/titan/wpt-buckets.json` copied into a lane tree first.

STATUS: COMPLETE
