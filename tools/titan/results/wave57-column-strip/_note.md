TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L7-column-strip

# Wave 57, lane L7-column-strip

Branch `wave57/L7-column-strip`, three commits on `campaign/wave57` 2d5110d9. Android and iOS only: no wire key, no converter, no web change.

| unit | commit | state |
|---|---|---|
| U1-body-width | cf3ca15a | built |
| U2-strip-per-column | 452a9d2c | built (needs U1) |
| U3-painted-extent | 6745235d | built (edits lines U2 added: revert U3 before U2) |

No device ran in this lane. The iOS pictures below are real rasters from Mac Catalyst. The Android half is proven by numbers and source scans only.

## U1-body-width

**Wrong.** `html, body { width: 300px }` lands on the `body-root` component, whose children are sibling roots. Both natives laid every block out in the 358px page: columns of 103px (iOS) and 108px (Android) where the reference has 84px. The web harness got the rule in wave 56.

**Changed.** The web rule (`resolveCanvasBodyWidth`), unchanged:
- iOS: `CanvasBodyWidth.swift` `UABlockMargin.canvasBodyWidth`, used for `flowWidth` in `CaptureCanvas.swift`. That one line is harness-only code and was NOT compiled here.
- Android: `CanvasBodyWidth.kt` `resolveComposedCanvasBodyWidthPx` and `Modifier.canvasBodyWidth`, used in `ScreenshotCaptureScreen.kt` for the containing block and the flow column.
- The page clip stays at 16 to 374.

**Proof.** `CanvasBodyWidthTests` 5 of 5, `CanvasBodyWidthTest` 6 of 6. With the rule answering "none", 2 tests fail on each side. Reach over all sections of wave57-open: exactly the 8 documents of U2. No result is expected from U1 alone.

## U2-strip-per-column

**Wrong.** A container holding `BEFORE <block> AFTER` is one strip that the columns cut. Android gave each of the three its own column, iOS stacked them in column one. Two more causes sat behind that: the natives do not size a content-box block from `min-height`/`max-height` with its borders added, and Android used 16px for a `normal` gap where CSS says 1em (24px here).

**Changed** (twins on both sides):
- `MulticolRunStrip.resolve`: an allow-list admits word / block / word containers, turns min/max-height into the used `height`, and proves flow height and paint extent.
- `MulticolStripBalance.plan`: columns of T / N (a fraction, each edge rounded on its own), or of the declared height with overflow columns; a line is never cut but moved whole.
- iOS draws it through `MulticolSliceWindows`, with one offered width per item and a clip that reaches to the middle of the gap ("BEFORE" is wider than its column).
- Android: `MulticolRunStripMeasure`, called in `MultiColumnApplier` before the spanner pass; `MulticolInkExtent.kt` (new twin); `openHeightOverflow` with `LocalMulticolOverflowingBoxes`, so a block's overflow is not squeezed to the block before it is sliced; `normal` gap = 1em under capture.

**Proof.** `MulticolRunStripTests` 9 of 9 (with a raster of all four containers against the reference's pixels), `MulticolStripBalanceTest` 5 of 5, `MulticolRunStripTest` 4 of 4. Seen failing without the fix: on iOS the raster test fails at 10 points, and B4 and B5 fail with the line rule removed; on Android 3 tests fail.

Catalyst rasters of the whole documents (canvas mirrored in a throwaway test, now deleted), scored with the scorer's own SSIM call:

| document | iOS in wave57-open | iOS raster now |
|---|---|---|
| block-max-height-001, 002, 003 | 0.4489 | 0.9670 |
| block-max-height-001b, 002b, 003b | 0.4672 | 0.9631 |
| block-min-height-001 | 0.4263 | 0.9656 |
| block-min-height-001b | 0.3982 | 0.9689 |

All boxes match; what differs is the text (1px lower, other glyph edges). The real capture may differ a little from the mirror.

**Reach** (scan of all sections, both runtimes): the 8 documents, 4 containers each, and nothing else. The Android gap rule touches the same 8 (every other container without a gap has a 16px font). baseline-000, baseline-005 and block-max-height-004 are pinned as refused.

**Checked after review: one height for all column windows is right.** With a column height of 76.67px the window of column two is 77px, so its last row is also the first row of column three. The browser does the same: in the reference of block-max-height-001 the first container's yellow block is 77 rows high (y 16 to 92) in column one and in column two. A window of 76px would turn one correct yellow row grey in the 8 documents, so nothing was changed.

**Follow-up, a pure move:** on Android the choice of strip, spanner or plain children left ComponentRenderer for `columns/MulticolCaptureContent.kt`; on iOS the placing of absolute boxes went into `MulticolPositioned.childBoxes`. The new file holds parts of U2 and of U3: take the follow-up back before either unit. No picture changes. One more Android test (strip only in capture), seen failing.

## U3-painted-extent

**Wrong.** An absolute box inside a relative one takes no room in the flow, but the browser cuts the columns from what is painted. Both natives counted only the flow, so a 200px box ran down column one of a 100px square. An absolute box without `top` was also drawn at the top of its parent instead of below its siblings (hidden in 002: green on green).

**Changed.**
- `MulticolPositioned` (new twins): admits relative boxes and the absolute boxes directly inside them (px `top` or none, px height); every other inset ends the proof. It declares the static place of an absolute box without `top`.
- `MulticolInkExtent` takes them in only when asked (`positioned`), so the sole-child plans keep refusing.
- The `column-fill: auto` run and the segments around a spanner end with the paint (`runPlan(inkPx:)`, `MulticolSegmentSlices`).
- Android `ChildSpec.paint` carries the proof, used only when the measured height equals the proven one; the sliced container takes the height of the segments, not of the flow plan.

**Proof.** `MulticolPositionedTests` 8 of 8, `MulticolPositionedTest` 8 of 8. The iOS raster of all three documents is exactly 10,000 green pixels in a 100x100 square and no red. Seen failing without the fix: on iOS the two plan tests and the picture test, on Android 3 tests.

**Pictures corrected that already pass**, both natives:
- column-balancing-with-span-and-oof-002: a 50px wide strip became the 100x100 square.
- abspos-in-offset-relpos: the right half was red (and on iOS green ran 100px too far down); now all green.

**Reach**: the three documents. The iOS scan also names background-image-003 and block-in-inline-001 to 003. They have ONE child, and this path needs two, so they should not move; they are in carriers.json to be safe, and the raster test of block-in-inline-001 to 003 still passes. No anchor-position, abspos-in-opacity, block-end-aligned or abspos-after-spanner document is reached.

## Wider suites, all green at the final commit

- Compose runtime 1318 tests (columns, sizing, layout, and every test that reads an edited file), 0 failures, 3 skipped.
- Android harness 177 of 177.
- SwiftUI 320 of 320 (Multicol, composed root, capture mode and neighbouring raster tests).

No existing test was changed or re-pinned.

## Predicted results and confidence now

| cells | confidence |
|---|---|
| 8 block-(max or min)-height documents, ios | high: 0.963 to 0.969 in the raster |
| the same 8, android | good, not seen as pixels |
| column-balancing-with-span-and-oof-001, ios | high: raster 0.9648, boxes exact |
| the same, android | good, not seen as pixels |

## Risks

- Android was never drawn. Look first at: "BEFORE" on one line past its column, the block's inner box at full length in columns two and three, and the overflow column at x 340.
- The iOS harness line in `CaptureCanvas.swift` still has to be compiled.
- Edges in a container with a fractional top may be 1px off, because column edges are rounded inside the container.

## For the next wave

- `min-height`/`max-height` still do not add borders and padding under content-box outside this strip.
- The strip admits single words only; several words or inline boxes need line layout per column.

STATUS: COMPLETE
