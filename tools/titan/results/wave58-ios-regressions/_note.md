TREE: $LAB/trees/L37-ios-regressions (branch wave58/L37-ios-regressions, cut from wave58/join at b9a850512)

# Lane L37 — iOS pictures that the joined copy made worse

Input: 26 pages the reviewers of the joined iOS pictures called worse than before the wave.
Every page was opened (reference | before | now). Three causes were real and are fixed, one unit each.
The rest is listed under "Verdicts" with the reason.

## U1-relative-left-rtl (commit fad2631da)

Wrong: `attachment-local-positioning-3` and `-4`. The scroll bake (L18 U7) now delivers the scrolled content as
`position: relative; left: 40px; top: -10px` inside a `direction: rtl` box. The text line stood 80px too far
left ("Lorem" cut off at the left border).
Cause: SwiftUI mirrors the x of `.offset` under a right-to-left environment, so `left: 40px` moved the box
40px to the LEFT. CSS 2.1 9.4.3: `left` moves a relative box right whatever the direction. The same mirror was
repaired for absolute boxes in wave 56 (PositionedRtlOrigin); relative boxes were left out.
Change: new `StyleEngine/layout/position/RelativeOffsetPlacement.swift` (`RelativeOffsetPlacement.place`,
`PhysicalRelativeOffset`); one call in `PositionApplier.insetGeometry`, case `.relative`. Only a box with
exactly one physical inline inset takes the new path; logical insets and boxes that move only up or down keep
the plain offset.
Compose: no twin needed, it uses `Modifier.absoluteOffset` (physical) already.
Proof (Mac replay, pixels unlike the reference, joined -> now): positioning-4 1074 -> 173, positioning-3
1288 -> 217. Both pictures looked at: the line starts where the reference has it, the small corner tile stays.
Blast radius (scan of all 1435 documents: a relative box with a px `left`/`right` under an rtl ancestor): these
two documents only.
Test: `RelativeOffsetPlacementTests` (the real positioning-4 boxes, the moved box painted blue).

## U2-overlay-clip-box (commit c28adc4f1)

Wrong: `attachment-local-clipping-image-6` (and `-color-6`, same boxes). The round clip of the absolute children
(L26 U7) cut the "T" of "Test" at the top and did not cut the image at the bottom, where it covered the border
ring.
Cause: `PositionedOverlayClip` laid the clip shape out in `.frame(maxWidth: .infinity, maxHeight: .infinity)`.
A flexible frame without a minimum grows with a child larger than the proposal, so with the 500px child the
circle of a 300px box was drawn on a 300x525 frame.
Change: `PositionedOverlayClip.body`: the frame gets `minWidth` / `minHeight` 0 (`frameMinimum`), which pins it
to the border box.
Compose: L26 U7 is iOS only; no twin.
Proof (joined -> now): clipping-image-6 4082 -> 91, clipping-color-6 4185 -> 77. Both
looked at: whole word, image cut at the curve, ring complete.
Blast radius (scan: a positioned rounded box that clips both axes and has an absolute child): 8 documents, the
two above and six `filter-effects/backdrop-filter-*clip*`; those six are byte-identical in the full run.
Test: `PositionedOverlayClipTallChildTests` (the real clipping-image-6 boxes, the image replaced by blue).

## U3-comma-marker-text (commit 2835baca6)

Wrong: `cjk-earthly-branch/css3-counter-styles-202`, `cjk-heavenly-stem/-205` (and `cjk-decimal/-004`). L15 U10
made the markers the right CJK digits, which are as wide as the text. L15 U11 (an inside marker is part of the
text) left out markers that end in `、`, because the iOS breaker could not break between ideographs then. In a
box of its own the wide marker left the text a column of one or two characters, printed over the next rows.
L15's note names this as the next step once a breaker exists; L27 U5 brought it (IdeographBreaks).
Change: `InsideMarkerText.join` on both natives no longer declines a `、` marker; `separator(after:)` /
`separatorAfter` joins it without the space other suffixes get (css-counter-styles-3: this suffix has none).
Proof, iOS (Mac replay, joined -> now): 202 32196 -> 18500, 205 32372 -> 15539, 004 32598 -> 18979; page heights
are the reference's again (1260 / 1292 / 1323, were 87px more). 201 5361 -> 5074, 204 4543 -> 4345, 001
3187 -> 3025, 206 1681 -> 1651, 203 1702 -> 1705, 005 1278 -> 1301 (005 and 203: same place as before, the
comma one pixel nearer the reference; the count moves with the smoothing of one run instead of two).
202 looked at next to the reference: same lines, same wraps.
Proof, Android (droid.sh, the 9 documents): 202, 205, 004 now wrap under the marker like the reference and have
the reference's height (1260 / 1292 / 1323, were about 1950 / 1980 / 2010). The pixel count against the
reference does not fall (202 32210 -> 34086, 205 33014 -> 35062, 004 33853 -> 35622): every row is now a few
pixels off the reference's row grid instead of being elsewhere altogether. 202 looked at. The six one-line
documents are byte-identical on Android.
Blast radius (scan: a marker that ends in U+3001): 11 documents; 9 move on iOS, 3 on Android;
`counter-style-at-rule/name-case-sensitivity` and `counter-suffix` do not move (outside markers).
Tests: `InsideMarkerTextTests.testAnIdeographicCommaMarkerJoinsWithoutASpace`, Kotlin `InsideMarkerTextTest`
"an ideographic comma marker joins without a space". Older pin changed because it held the declined case: the
`、` line of `testEveryOtherItemKeepsItsMarkerRow` / "every other item keeps its marker row" on both natives.

## Checks

Full Mac replay (1435 documents) of the lane tree against a replay of its own base (b9a850512, same documents):
U1 + U2 move 4 pictures (the four named above), U3 moves 9 (named above). Nothing else moves.
The joined pictures the reviewers saw came from an older join (7f82978d6); 19 more pictures differ between that
and the lane's base. They come from the joins made in between (floats, 3D, keep-all), not from this lane.

Kotlin: `InsideMarkerTextTest` and the other marker classes of `runtime/lists` through gradle, 0 failures. With
the `、` clause put back, "an ideographic comma marker joins without a space" fails (seen).
Swift: see "Swift tests" at the end.

## Verdicts on the other pages

- background-clip-content-box-with-border-radius-002, -padding-box-...-002: NOT a fault. The "white arc" is a
  line one pixel wide and at most 64 of 255 bright, between the ring and the clipped background. Chrome's own
  picture of the two tests has the same line (pixels above 48 inside the arc: Chrome 29 / 38, iOS 34 / 31; the
  reference is another page, which is solid). L28 declared it. Left as it is.
- marker-text-matches-decimal, -decimal-leading-zero, cssom-pad-setter(-invalid), cssom-negative-setter(-invalid),
  descriptor-suffix: accepted by the task (marker digits of equal width, as in Chrome).
- s-11-1-1b-003, -004: accepted by the task (our picture equals Chrome's picture of the test).
- css-tables/border-conflict-resolution: not worse. The table edges and dividers are where they were before the
  wave (measured: identical columns). "one" is one pixel lower than the other words now, and so it is in the
  reference (baseline 172 against 171); before, it was level with them.
- position-absolute-semi-replaced-stretch-other: not worse. The thin grey line inside the fieldset is the
  fieldset's own border, and the reference has it all around.
- clip-path-borderBox-1e: not worse. Same circle, same place; the painted area is nearer the reference's
  (7860 pixels against 7853; before 7812). The count rises on smoothed edge pixels only.
- css-break/borders-008: not worse (706 -> 695 against the reference; edge smoothing of the new border rings).
- line-clamp/block-ellipsis-004: better. The reviewer read the reference wrongly: it has a closed box around
  "Line 3"; we now draw its left and right sides, before none. Top and bottom are still missing (not new).
- hanging-punctuation-inline-bound-001: mixed, on a page that was wrong before and still is. All text is
  visible now; the green box is one block instead of three line boxes. Not repaired (see next wave).
- direction-upright-002: mixed, on a page that was wrong before and still is. Colours and highlights are right
  now; the narrow boxes are 4px narrower. Not traced.
- line-clamp-005, -006, -007: the ellipsis is drawn now (better), the line that holds it sits one pixel lower
  than before, and the ellipsis is three full stops, not the font's `…`. Not traced in the time (L31 units).

## Risks

U1 changes the view type of a relative box with one physical inline inset (a ViewModifier around the same
`.offset`); in a left-to-right block the offset is the same number, and the full run shows no picture moving.
U3: a fixture with an inside cjk-decimal list may move on both natives (none checked; baselines not touched).

## Next wave

- line-clamp-005/-006/-007: the clamped line one pixel low, the ellipsis glyph.
- hanging-punctuation-inline-bound-001: one background box per line for an inline box that wraps.
- direction-upright-002: width of the narrow vertical boxes.
- A relative box with BOTH `left` and `right` under rtl (CSS 2.1 9.4.3: `right` wins) is not modelled; no
  document in the corpus has it.
- Android row grid of the joined `、` items is a few pixels off the reference by the end of the long lists.

## Swift tests

Run through xcodebuild (Mac Catalyst) on the committed code: RelativeOffsetPlacementTests,
PositionedOverlayClipTallChildTests, PositionedOverlayClipTests, InsideMarkerTextTests,
ListMarkerSuffixGapInsideRasterTests, InsideMarkerFirstLineTests, PositionedRtlOriginTests: 22 tests, 0 failures.
Each fix taken out once, all three in one build (then restored): `offsetX` returns `x` -> RelativeOffsetPlacementTests
fails (the blue box ends at x 162, not 202); `frameMinimum` nil -> PositionedOverlayClipTallChildTests fails (row
280 painted from x 50 to 249, blue below the box); the `、` clause back -> InsideMarkerTextTests.
testAnIdeographicCommaMarkerJoinsWithoutASpace fails. 8 failures of 9 tests, as expected. No unrun tests.

STATUS: COMPLETE
