TREE: $LAB/trees/L5-vertical-line

# Wave 58, lane L5-vertical-line (backlog 58.15), after the second round

Branch `wave58/L5-vertical-line`, seven commits on `campaign/wave58`:
`5cb45f47` U1, `b0c5fe6e` U2 (first round), `ab263653` U3, `e2f40613` U4, `6fc5ba96` U5,
`c540a7bd` U6, `2375999f` U7. Tree clean. Web and the wire are untouched by all units.

## The design (U1, U2)

A vertical paragraph whose line holds words and inline blocks is rewritten once into
children: one anonymous leaf per word (`#vline-word<i>`), the inline blocks as they are,
two hidden probes that measure one space. A small layout breaks them greedily at the
available length and stacks the lines, rightmost first for vertical-rl. The length follows
css-writing-modes-4 7.3.1: own height or max-height, else the containing block's, else the
nearest scroll container's, else the page. A `<br>` starts a new line (U2). The gate is
narrow (`VerticalBoxLine.rewrite`): no pseudo elements, decorations, list item, rtl, spacing
properties, columns; words not upright; capture mode only.

## U3-declared-limit (Compose)

- Wrong: the Compose layout read its height constraint, which has paddings taken off and
  knows no scroller further up; round one let only the exact shapes wrap (`usable`).
- Changed: `VerticalLineLimit.contentLimitPx` resolves min(height, max-height) floored by
  min-height from the declarations; the scope carries px. `usable` and the flags are gone.
- Proof: device pictures (`pictures/android-sheet-U3U5.png`, joined code + this lane):
  all ten available-size documents show the green box and NO red; before, eight were red.
- DEPENDS ON THE JOIN: 001, 003, 012, 013 are right only together with "insets count from the
  padding edge" on Android, which is lane L2 U10 (already joined when I drew) or L24 U7.
  On this branch alone these four still show red, 25 pixels more than before.
- Test: VerticalBoxLineTest `only the containing block and the nearest scroller limit the
  lines`, `the limit is the content height`; the first SEEN FAILING without the min-height
  floor. Pin changed: `Compose wraps only where its height constraint is the CSS limit`
  pinned `usable` and is gone with it.

## U4-ch-lengths (both natives)

- Wrong: iOS dropped an inset in `ch` (`top: 1ch` was read as auto), so the red box stood
  12 px too high. Android took half of 16 px for one `ch`, whatever the font.
- Changed: iOS `RelativeInsetWire.px` measures `ch` in the element's own font and takes half
  an em for `ex`; Android new `core/variables/GlyphLengthWire.kt` does insets, paddings and
  margins, called from `DynamicValueResolver` and `RenderAbsoluteChild`.
- Proof: iOS 001/003/005/012/013/014 2457 -> 1557 pixels unlike the reference, no red left
  in any of the ten (`pictures/ios-sheet-U3U7.png`).
- Tests: `testChAndExInsetsUseTheOwnFont`, `testGreenBoxHeadsTheSecondLine` (now asserts no
  red), `GlyphLengthWireTest`; each SEEN FAILING without the fix. Pin changed:
  `testOtherValuesAreLeftAlone` said "ch gives nil", which was the defect; it uses `cap` now.
- Census: ch/ex insets, paddings, margins are in eight documents, the seven of the family and
  css-text/hyphens/hyphenate-character-005 (`margin-left: 10ch`, Android only).
- Risk: hyphenate-character-005 android passes with less room, lab SSIM 0.9587 (recorded
  0.9673). The left edge of its long word is nearer (reference 140, before 124, now 145 px
  on the sheet), but the Arabic glyphs differ from the reference font.

## U5-soft-hyphen (both natives)

- Wrong: "hyphen&shy;ation" in a vertical box broke one letter late on iOS and ran out of
  the box on Android.
- Changed: on a vertical line a word is cut at its soft hyphens; the hyphen leaf shows only
  where the line breaks; `hyphens: none` and an own `hyphenate-character` are refused.
- Proof: hyphens-vertical-001 iOS 1811 -> 1130, Android 2005 -> 1410; both boxes read
  "hyphen-" / "ation" like the reference. Lab SSIM ios 0.9949, android 0.9875.
- Tests: one per platform, both SEEN FAILING with soft hyphens ignored.

## U6-own-limit (iOS)

- Wrong: the paragraph's own max-height was not asked before the parent's limit.
- Changed: one line at the call site. Compose has it since U3. No corpus picture moves
  (hyphens-vertical-001 passes through it, unchanged).
- Test: `testTheOwnMaxHeightLimitsTheLines` (001 with the limit moved to the paragraph; a
  variant of a recorded document, since none has the shape), SEEN FAILING without it.

## U7-text-among-blocks (both natives)

- Wrong: css-text-decor/text-decoration-inset-orthogonal-block-001: "vertical",
  <div>horizontal</div>, "text" in a sideways-lr box were stacked downwards; iOS drew the
  words as horizontal rows.
- Changed: new `VerticalTextAmongBlocks.{kt,swift}`: the text entries become anonymous
  blocks (CSS 2.1 9.2.1.1) for the existing vertical block flow; a sideways-lr flow starts
  at the bottom edge and is as tall as its content.
- Proof: Android 15084 -> 4039 pixels, lab SSIM 0.9762 (recorded 0.7882)
  (`pictures/android-sheet-U7.png`); iOS 21338 -> 7940, lab SSIM 0.9192 (recorded 0.7075).
  Both pictures have the shape of the reference.
- Cells to pass: that test, android. iOS is right in shape but its letters stand up to 3 px
  and its line 4 px lower than in the reference; not expected to pass.
- `text-decoration-inset` is not applied to such text, and that is logged. The reference
  browser does not apply it there either.
- Tests: `VerticalTextAmongBlocksTest` SEEN FAILING without the text blocks;
  `VerticalTextAmongBlocksTests.testTheBlocksStandSideBySide` SEEN FAILING without the call
  (longest upright stretch 47 px, not 218).
- After the pictures the iOS call moved into a branch of its own in `ComponentRenderer`, so
  that it merges without conflict; the raster test above ran on the moved call.
- Census: one document in the corpus has text beside a block child in a vertical box.

## Tests and join

- Kotlin VerticalBoxLineTest, GlyphLengthWireTest, VerticalTextAmongBlocksTest: 13 tests, 0
  failures. Swift VerticalBoxLineTests, RelativeInsetWireTests, VerticalTextAmongBlocksTests:
  14 tests, 0 failures. The full suites were not run by this lane.
- `git merge-tree` of the branch with `wave58/join` (05:57): no conflict.
- Lab SSIM is ssim.js over the lab pictures, not the gate's own scorer.

## Dropped

- css-writing-modes/direction-upright-001 and -002 (five failing cells). Seen on the device
  (`pictures/android-direction-upright.png`): they need, all at once, floats with vertical
  content packed in rows, bidi order of an rtl vertical line, upright spans inside a turned
  line, column and cell backgrounds, ruby beside a vertical line and markers above it. No
  single part changes a cell or makes a picture right.
- Markers and ruby on a vertical line: no other document in the corpus has them, so there is
  nothing to prove them on.
- Web, available-size-003, -005, -013, -014 (red on web): traced. Chrome 155 draws the red
  box for the original test files too, opened directly. Not our wire; nothing to fix.

## What the next wave needs

1. Look at the ten available-size pictures on Android in the joined tree (no red).
2. iOS at 64 px: underline 1 to 4 px and letters up to 3 px lower than Chrome; that alone
   keeps the iOS cell of U7 from passing.
3. direction-upright: start with the packing of floats that hold vertical text.

STATUS: COMPLETE
