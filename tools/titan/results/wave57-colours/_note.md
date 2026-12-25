TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L14-colours

# Wave 57, lane L14-colours

Branch `wave57/L14-colours`, base 2d5110d9, seven commits, one per unit. Seven units built, one dropped (U6).
Order: U2 needs U1 (it reads the colour space U1 chooses). All others stand alone.

| unit | commit | cells expected to flip | false passes made right |
|---|---|---|---|
| U1-oklab-default | 47d3337b | - | css-color-4-colors-default-to-oklab-gradient and gradient-analogous-missing-components-004, web/ios/android |
| U2-none-component | 693c4812 | gradient-none-interpolation web/ios/android | - |
| U3-body-zoom | 257d65aa | backdrop-filter-clip-radius-zoom web/ios/android | - |
| U5-gradient-origin | 4a9589f5 | - | css-break/background-image-004 ios/android |
| U4-circle-percent | 7dbb56b6 | - | css-transforms/css-scale-of-clip-path ios |
| U8-clip-leftovers | 194f4e4a | none (no scored test) | - |
| U7-converter-leftovers | eea8beb2 | none (no scored test) | - |

No device was used. Native results below are predictions; only the web numbers are measured.

## Proof shared by the converter units (U1, U2, U7)

The 30 combined inputs of wave57-open were converted again with this branch's converter and compared byte for
byte with the run's own `out/tmpOutput.json`. 29 sections are identical. In css-images exactly 9 components
differ, all of them in the three documents named for U1 and U2. The whole converter suite passes: 615 tests, 0 failed.

## U1-oklab-default

Wrong: a gradient that names no colour space was always blended in sRGB. css-color-4 §13 says Oklab as soon as one
stop is not a legacy colour. The runtimes read an absent `interp` as sRGB, so all three drew the wrong ramp.
Changed: new `GradientDefaultSpace.of`; `BackgroundImagePropertyParser` writes `in oklab` for linear, radial and conic.
Proof: web probe: css-color-4-colors-default-to-oklab-gradient .9924 -> 1, analogous-missing-components-004
.9782 -> 1. With the fix off, 3 of `GradientDefaultSpaceTest` and the turned pin fail.
Pin turned round: `BackgroundImagePropertyParserTest` "a color-mix stop does not fabricate an interpolation
method" (null -> `in oklab`); it recorded the sRGB default.
Right now, wrong before: the middle of both ramps. Web confirmed; natives use the same wire and already have the Oklab ramp.

## U2-none-component

Wrong: `none` in a stop colour became 0. css-color-4 §13.2 takes the component from the neighbouring stop.
Changed: new `GradientMissingComponents.resolve` and `SrgbToGradientSpace`; `ColorParser.colorFunctionRegex` accepts `none`.
A stop with different neighbours is written twice, once for each side. A `none` that cannot be borrowed stays 0 and is logged.
Proof: web probe gradient-none-interpolation f .8199 -> P .9999; analogous-001 and the two powerless-hue pages probed
stay at .9999. With the fix off, 6 of `GradientMissingComponentsTest` fail.
Prediction: web certain, natives high (plain resolved stops, a path they already draw at .997 or better).

## U3-body-zoom

Wrong: `zoom` on `html` or `body` went to the wrapper box we throw away, so the page was drawn unzoomed.
Changed: new `tools/titan/root-zoom-bake.mjs`, one call in `extract-fixture.mjs` `emitTopLevel`. The factor is multiplied
into each top-level element's own zoom and the change is marked `body-zoom-baked`.
Proof: web probe backdrop-filter-clip-radius-zoom f .907 -> P 1. Other zoom pages probed are unchanged at 1 (anchor-css-zoom,
clip-path-path-with-zoom). With the call off, 3 of 6 tests in `root-zoom-bake.test.mjs` fail. 647 extractor tests pass.
Prediction: web certain, natives medium. The box is 390 wide after zoom and the page cuts it at x=374; a native that paints
on to x=390, or places the top a pixel off, would score about .986 in simulation.
backdrop-filter-clip-rect-zoom also changes; it is not scored (web .976 there).

## U5-gradient-origin

Wrong: both natives started a gradient at the border box. css-backgrounds-3 §2.5 says the padding box, which url() images already used.
Changed: `BackgroundOriginBoxes.forLayer` on both natives; its `raster` argument is gone.
Proof: Compose 381 focused tests pass, SwiftUI focused classes pass. With the fix off,
`BackgroundOriginBoxTest` and `BackgroundOriginBoxTests` each fail on the 004 case and on background-334.
Pins turned round: Compose "a gradient without an authored origin keeps the whole border box"; SwiftUI
`testAGradientWithoutAnAuthoredOriginKeepsTheWholeBox`. Both recorded the defect.
Right now, wrong before: background-image-004 showed two red dashes at the bottom of the square on both natives.
background-image-005 and -006 improve but STAY WRONG (column fragments misplaced); do not count them.
Risk: every bordered gradient now takes the tile path. 12 documents: 11 pass today, currentcolor-003 fails for another
reason. Look at gradient-button (rounded, 5px border) and background-image-006 iOS (.9712, the lowest).

## U4-circle-percent

Wrong: SwiftUI measured `circle(50%)` against the shorter side; css-shapes-1 §3.1 says the diagonal over the square root of 2.
Compose was already right. Changed: `CircleClip.path`, one line.
Proof: `testAPercentRadiusMeasuresAgainstTheDiagonal` uses the 620x671 tile of css-scale-of-clip-path (323.0, was 310) and fails without the fix.
Right now, wrong before: css-scale-of-clip-path iOS, two discs of radius 77.5 where the page has 80.75 (.9793, expect
about .9999 as on Android). clip-path-filter-radius-clips also has such a circle, on a box that paints nothing.
Fixture `ClipPath_Circle_AtCenter` changes on iOS (radius 48 -> 56.6), toward web and Android.

## U8-clip-leftovers

Wrong: `clip-path: rect()` was ignored on Compose; the converter writes it and SwiftUI reads it.
Changed: `ClipShape.Rect`, `ClipPathExtractor.extractRect`, `ClipRectShapes.createRectShape`.
Proof: `ClipPathRectTest`, 4 tests, all 4 fail without the fix. No document of the run has `rect()`.
Fixture `ClipPath_Rect` changes on Android. A percentage side reads as `auto` on both natives. The web corner-radius half was left, as planned.

## U7-converter-leftovers

- `rem` border widths: 16px times the value (`BorderWidthContext.settle`); were 0. Fixture `Width_Rem_0_25` now writes 4px and keeps the author's unit.
- `list-style: "* " inside`: the string stays whole (`TokenizationUtils.tokenizeBySpace(keepStrings)`, only `ListStyleExpander` asks for it).
- `background-size: auto 50%`, `100px 50%` and similar (`BackgroundSize.MixedValue`): no new key; two new value combinations (`{"h":50}` without `w`, and a number beside a px object), pinned by the golden `v2/background-size-mixed.json` and read by all three runtimes (one test each).

Proof: 6 of 12 tests fail without the fixes. A page that sets its own root font size still gets 16px per rem.

## U6-local-attachment: DROPPED

background-attachment-350 draws a red square on both natives. The fix needs the height of the content behind the clip, which
neither native measures. I did not build it, for two reasons.
(1) Its content is two lines of non-breaking spaces split by a line break. Whether Compose lays those out at 200px cannot be
seen here: the Compose tests cannot measure text and this lane may not use a device.
(2) SwiftUI needs a second layout pass to feed the height back, and the capture may be taken before it.
Two cells at .45 do not pay for new measuring code that cannot be checked.
For whoever takes it: no new geometry is needed. A NEGATIVE bottom inset of (content height - box height) passed to
`BackgroundOriginBox.area` already places the image correctly on both natives. Only the measurement is missing.
Condition it on `local`, an image, and overflow not visible. background-attachment-local-hidden must not move.

## Next wave

- Misplaced column fragments of css-break/background-image-005 and -006: false passes on both natives. A red patch in a green square costs almost nothing in the score.
- U6 with a device probe first.

## Corrections

All three reported defects were real and are fixed inside their own unit's commit (hashes above are the new ones). No picture
changes: the 30 inputs of wave57-open, converted again, give the same result as before (29 identical, the same 9 css-images
components differ). `carriers.json` is therefore unchanged.

1. Wrong spec section (U1, U2). css-color-4 §12 is colour comparison; interpolation is §13 and missing components §13.2.
   Renumbered in comments and commit messages. `spec-cite-validate.test.mjs`: 14 of 15 before, 15 of 15 now.
2. A `none` read as 0 in silence (U2). `GradientMissingComponents.readAsZero` now prints one line for each case: a neighbour with
   no value in the blend space, a stop with no value there itself, a colour hint in the gradient, and the old `<length>` case.
   The three examples from the check each print one line. The colour itself is still wrong there (0 instead of the borrowed
   value): display-p3, xyz, a98-rgb, prophoto-rgb and rec2020 have no formula in `SrgbToGradientSpace`. No scored page is
   affected, and no input of the run prints the line. New test `a none that cannot be borrowed is logged`, seen failing with the
   print removed.
   Follow-up: beside a colour hint the line was also printed for a `none` that is 0 by the rule itself, where nothing is lost.
   It now names the first stop whose `none` would have borrowed, and stays silent when there is none. Log only: the 30 converted
   sections are byte-identical, and still no input prints the line. Same test, two rows more, seen failing.
3. "No new wire shape" was too strong (U7). Added the golden `v2/background-size-mixed.json` (real converter output), its README
   row, and one test per runtime that reads it through the runtime's own extractor.

Runs: converter 615 pass; Compose `SchemaConformanceTest` and `ColorExtractorTest` 58 pass; SwiftUI `ConformanceTests` and
`ColorBackgroundTests` 42 pass; web background and conformance files 92 pass; schema goldens valid. Whole CI tooling suite
(tools/visual and tools/titan): 3155 tests, 0 failed, 60 skipped. It was run with this tree's `tools/titan/runs` moved aside,
as on CI: with my probe run lying there, 31 "local run" goldens believe the machine carries the gate runs and fail.

For the wave's end: this lane adds tests on every platform and one golden, so the test counts quoted in the docs need the usual refresh.

STATUS: COMPLETE
