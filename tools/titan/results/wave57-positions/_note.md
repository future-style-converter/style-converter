TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L15-positions

Lane L15-positions, wave 57. Branch `wave57/L15-positions`, nine commits on `campaign/wave57`, one per unit. All nine units are built, none dropped.

How the proof was made: unit tests on real corpus boxes; every fix switched off at once per platform to see its tests fail (Kotlin 22 tests, 17 failed; Swift 32 tests, 28 failed assertions, every unit's test among them); hidden-browser runs for the web; and, for iOS, 14 real documents drawn off screen by the SwiftUI runtime on Mac Catalyst (a scratch test, not committed) and compared by eye with the reference and the old capture. No device, simulator or emulator was used, so every native score below is a prediction. Android has no off-screen drawing here: its pictures are predicted from code and unit tests only.

## U5-rule-longhands (57.55b), b84eac80
- Wrong: the converter threw away `rule-color`, `rule-width`, `rule-style`, the shorthands for both gap axes.
- Changed: `BothAxesRuleExpander.kt` (new), `ShorthandRegistry`, `CssPropertyValidator`, `PropertyScope`; schema/spec/03-children.md.
- Proof: converter tests green; with the names removed from the validator the 3 new GapDecorationsWireTest rows fail. Web probe: flex-gap-decorations-019 .999.
- Predicted: flex-gap-decorations-019 keeps passing, on all three with the right rule colour. Confidence high for web, medium for the natives.
- Pin updated: PropertyScopeTest (the expected set gains the three names).

## U6-web-safe-align (57.55c), af9907ef
- Wrong: the web runtime dropped `align-self: safe ...` and the spelling/grammar marker line, both of which the browser can draw.
- Changed: `GenericStaticPassThrough.ts` (new), `StyleBuilder.ts`; `extract-fixture.mjs` no longer turns the marker into another line; `ErrorMarkerLine.kt/.swift` (new) names the marker as a loss on the natives and keeps the marked word in its text line.
- Proof: vitest 1426 passed; pass-through off, 1 fails; extractor rule off, 2 of 3 fail; native rule off, its test fails on both. Web probe: flex safe-001/002/003, grid safe-001, grammar and spelling error tests all score 1.
- Pictures: flex-abspos-staticpos-align-self-safe-003 web was a false pass (.9818), the box is now in its place. grammar/spelling-error-color-001 web now show the dotted marker.
- Not repaired: anchor-center-safe-rtl web (.9029, not scored). The natives still draw no marker.

## U3-transferred-max (57.13), 972886d9
- Wrong: an absolute box stretched by its insets ignored a max/min size carried over by its aspect ratio.
- Changed: `AbsposRatioLimits.kt/.swift` (new), `AbsposInsetStretch` takes `limits`.
- Proof: tests green, fail with the limits ignored; iOS drawing of abspos-021 is now a 100x100 square (was 200x100).
- Pictures: css-sizing/aspect-ratio/abspos-021 ios and android (.9534 and .9527, thin false passes). High.
- abspos-008/-014/-017/-018 are listed as carriers only because they declare a limit; it does not bite there.

## U2-ch-height (57.14), 9b644b76
- Wrong: Compose did not know the height of a containing block written in `ch`, so a filling absolute box had none.
- Changed: `AbsposChContainingBlock.kt` (new), call sites in ComponentRenderer.kt.
- Proof: tests green, fail with the fix off.
- Pictures: css-values/ch-unit-001 android (.9742): the red box should be fully covered by green. Medium-high.
- The other eight carriers were read and should not move; six css-writing-modes available-size cells are Android false passes this does not repair.

## U7-abspos-to-page (57.50a), 3b48ad29
- Wrong: iOS left a nested absolute box inside its static parent; with no positioned ancestor its containing block is the page.
- Changed: `FixedHoist.swift`, `AbsposPageHoist.swift` (new), `ClipPathSubtreeScope.swift` (new). The Compose twin did this already.
- Proof: tests green, fail with the lift off. Off-screen drawings: remove-block-between-inline-and-abspos, anchor-name-005, anchor-position-005 now all green, no red.
- Pin updated: FixedHoistTests, the row that recorded the difference between the two natives.
- Risk: a lifted box leaves an ancestor's group opacity (Compose does the same). iOS also refuses under a `display: none` ancestor. CSS2/css21-errata/s-11-1-1b-005 ios now shows its sentence but not its black square; it fails either way and its score may go down towards Android's .9307. The carriers with transform, contain, clip-path or display: none ancestors are not lifted.

## U4-packer-space (57.50b), 1bfae116. anchor-position-005 ios needs U4 and U7 together
- Wrong: both natives put a word space between inline boxes that touch in the source.
- Changed: `InlineAtomSpacing.kt/.swift` (new; reads the `ws-after` role), `InlineAtomFlow`, `InlineFlowLayout.kt`, `InlineAtomBlockLayout.swift`, `InlineBlockAtom` root rows, both harness root rows; Compose `RtlOverflowStart.kt` (new): an rtl box wider than its ltr container keeps its left edge.
- Proof: tests green on both, fail with the fix off; harness ComposedRootInlineFlowTest green on Android.
- Pins updated: ComposedRootInlineFlowTest.kt (3 rows) and ComposedRootInlineFlowTests.swift (4 asserts): hand-built roots lacked the `ws-after` the real wire has.
- NOT COMPILED HERE: `apps/ios-harness/.../ComposedRootInlineFlow.swift` and its tests. The integrator must build the iOS harness once.
- Flip: css-anchor-position/anchor-position-005 ios. High. It needs U7 as well, and the plan record (expectations.json) names
  both units for it: taking back either one takes this prediction with it. Pictures: the same test on android (half red under .9889); css-multicol/baseline-008 on both (white slit in the square).
- Other carriers' sources have no space either: no gap is right there; all sit well above the line, except css-color/color-layers-no-blend-mode, which fails everywhere.

## U8-positioned-generated (57.48a), 5396eb6e
- Wrong: both natives refused every `::before`/`::after` with a position.
- Changed: `post-load-pseudo-insets.mjs` (new) with a few lines in `post-load-extract.mjs`: insets that hang on an anchor are replaced by the browser's used px. `PositionedPseudo.kt/.swift` (new), `PseudoGeneratedBox.kt`, `PseudoBoxBridge.swift`, `SlotComposer.kt`, `FixedHoist.swift`: such a box becomes a real child before rendering, so the page rule of U7 sees it too.
- Proof: node, Kotlin and Swift tests green, each fails with the fix off. Web probe l15p2, 7 tests, all pass (chain 1, fieldset .9966, name-multicol-003 1, position-multicol-002 1, before-dynamic-display-none 1). The wire carries lefts 0, 60, 120, 180, 240. Off-screen iOS drawing: the five boxes stand as in the reference.
- Flips: css-anchor-position/anchor-function-chain-pseudo-elements ios (high) and android (medium).
- Follow-up: a generated box placed on both sides of an axis, with no size of its own, lost its size on the wire, because the
  second side is deleted. The used size is written then. A size that comes from the content still stays unset. New test, seen
  failing. No corpus test has the shape: all 1434 extracted documents are unchanged.
- The Swift test "a box with nothing around it goes to the page" needs U7 as well. Follow-up: it has a file of its own now,
  `PositionedPseudoPageTests.swift`, added by a commit "U7-abspos-to-page follow-up". Take back U7: that commit, then U7. Take
  back U8: that commit, the "U8-positioned-generated follow-up", then U8. Both orders were tried and leave the Swift tests green.
- Left as they were on purpose: boxes with percentages (anchor-name-multicol-003, android .9598), and with `position-area` (anchor-fieldset-001).
- Side effect: anchor-position-multicol-002, failing on both natives, gains its own red 10x10 corner box; the green that should cover it is still missing.
  Gate watch list: css-anchor-position/anchor-position-multicol-002 ios (.9175) and android (.9381). Both fail already; their
  scores can only go down.

## U1-abspos-in-flex-line (57.9a), 6ac6cf89
- Wrong: on Android an absolute child used up room on the flex line and counted for `justify-content`.
- Changed: `OutOfFlowInLine.kt` (new), `linePlaces` and call sites in ComponentRenderer.kt, `absposStaticMeasure(outOfLineX)`. WPT capture only, like the resolver it uses.
- Proof: tests green, 3 fail with the fix off.
- Pictures: flex-align-baseline-column-rtl-direction android (.9709, right half of the square missing) and flexbox_absolute-atomic android (.984, the two words too far apart). High-medium.
- Limit: `gap` still counts one gap for the absolute box when the line is content-sized; no corpus test has that.

## U9-vertical-rtl-column (57.9b), a6199f5d
- Wrong: the one baseline item of a wrapping flex column in vertical rtl writing stood at the top; it belongs at the bottom.
- Changed: `VerticalColumnBaseline.kt/.swift` (new), one call site per native. Only this shape.
- Proof: tests green on both, fail with the fix off; Swift draws it and reads two pixels; both documents drawn off screen are full squares.
- Pictures: flex-align-baseline-column-vert-lr- and -vert-rl-rtl-wrap-reverse, ios (.9721, high) and android (.9713, medium): the lower half of the square was missing.
- Replace it when general vertical flex layout lands (flex-gap-decorations-006).

## Suites run at the end
Compose runtime (layout, content, renderer, inline text, sizing): 1361 tests, 0 failures. Swift, 72 classes: 666 tests, 0 failures. Web: 1426 passed, tsc clean. Extractor: 592 tests, 0 failures. The converter was tested on the U5 classes only.

## For the next wave
- `position-area` and percentages on generated boxes; the fieldset legend.
- The spelling/grammar marker on the natives.
- css-writing-modes available-size-003/004/005/013/014/017 android: false passes.
- anchor-position-005-print fails everywhere (.878); not examined.
- ColumnWrapFillWidth still assumes a space between inline boxes.

carriers.json lists by script every document that has the shape, also where no change is expected.

STATUS: COMPLETE
