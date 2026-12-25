# Wave 56 mining: css-writing-modes

51 failing cells in 48 tests (run of record `wave55-final`). All pictures were viewed.
"sim" = the captured PNG was edited by hand to show the fixed picture and scored with the repo's `diffWebVsRef`.
The scorer reproduced the recorded scores on unmodified captures. No sim is a device run; none proves the code fix produces that picture.
Test paths are `css/css-writing-modes/<name>.html`. Paths below are relative to the repo root.

| # | cause | cells in share | likely | confidence | effort |
|---|---|---:|---:|---|---|
| 1 | text placed directly under `<html>` is dropped | 3 | 3 | high | small |
| 2 | `<label>` becomes a `<div>` on web | 4 | 4 | high | small |
| 3 | Android auto-width grid is centred | 2 | 2 | high | small |
| 4 | the body's border is not a box around the content | 3 (+ others outside) | 2 | medium | medium |
| 5 | table row writing-mode / orientation / line-height never reach the cell | 10 | 6 | medium | medium |
| 6 | vertical-rl container: box side and static position | 2 | 2 | medium | medium |
| 7 | `<bdo>` loses its bidi override on web | 1 | 1 | medium | small |
| 8 | Android sideways text keeps a 4dp padding | 0 (1 outside) | 0 | medium | small |
| 9 | iOS has no sideways text | 0 (2 outside) | 0 | medium | medium |
| - | walls and unexplained | 26 | 0 | | |

Honest total for this share: about 20 of 51. Causes 5 and 6 are the ones most likely to undershoot.

## 1. Text placed directly under `<html>` is dropped

Defect: all three captures are blank; the reference shows one line of text. SSIM is 0.9710 but the missing-ink veto fails it.
Cause: the script does `documentElement.insertBefore(textNode, body)`. `tools/titan/post-load-extract.mjs` `inPageWalker` starts at
`document.body` and walks elements, so a text node that is a child of `<html>` is never recorded.
Cells: direction-propagation-body-contain-root android, ios, web 0.9710.
Fix: in the walker, collect non-whitespace text-node children of `<html>` (before / after body) and emit them as a text root in that order.
Do not nest it under the body: the body is RTL and the point of the test is that this does not propagate.
Risk: the only carrier found by grep in the gate corpus. No passing cell uses the path.
Prior: none.

## 2. `<label>` becomes a `<div>` on web

Defect: the red label sits beside the widget as its own column; in the reference it follows inline and its -30px margin hides it behind the widget.
Cause: `apps/web-harness/src/sdui/ComponentRenderer.tsx` `TAG_ALLOWLIST` has no `label`, so `mapTag` returns `div`.
Cells, web: forms/checkbox-appearance-native-vertical-lr-baseline.optional 0.8468, forms/checkbox-appearance-native-vertical-rl-baseline.optional 0.8659,
forms/radio-appearance-native-vertical-lr-baseline.optional 0.8574, forms/radio-appearance-native-vertical-rl-baseline.optional 0.8770.
Fix: add `label` to `TAG_ALLOWLIST` and `INLINE_ALLOWLISTED_TAGS`.
Test to change on purpose: `apps/web-harness/tests/sdui/ComponentRenderer.spanInline.test.tsx` line 165 pins `label`, `bdo`, `bdi`, `rt` as `<div>`.
It calls promotion "a tag-MAPPING change, a different measurable", so it is a scope note, not a refused idea.
Risk: one other carrier, css-position/position-absolute-semi-replaced-stretch-other web P 0.9965. Its label is absolutely positioned, so it is
blockified either way, but its text is on the parent's run list: check that cell.
The 8 native cells of these tests stay failing (see the end).
Prior: none in BACKLOG.

## 3. Android auto-width grid is centred

Defect: the orange / blue item is 77 px too far right; web and iOS put it on the left.
Cause: `runtimes/compose/src/main/java/com/styleconverter/runtime/layout/grid/GridRenderer.kt` `GridPlacedGrid` reports `gridW` (the footprint)
even when `constraints.minWidth` is larger. Compose then centres the smaller result. Height is already coerced; width is not.
Cells, android: img-intrinsic-size-contribution-001 0.8826, img-intrinsic-size-contribution-002 0.8826.
Sim with the item at the left: 0.9613, equal to the passing iOS cell.
Fix: report `gridW.coerceAtLeast(constraints.minWidth)`; keep the footprint for track placement.
Risk: census of grids without a Width: contain-inline-size-grid-stretches-auto-rows and -indefinite-height-min-height-flex-row android P 0.9713;
display-contents-alignment-002 (has Width). Grids with a bounded definite width do not change.
Not fixed: `html { writing-mode: vertical-lr }` is lost, so the container is 356 px wide instead of 202. The score passes; the picture is still wrong.
Prior: none.

## 4. The body's border is not a box around the content

Defect: the blue body border is a flat line and the content is drawn below it, instead of a frame around the content.
Cause: the `meta.role: 'body-root'` component is a sibling of the content. `tools/titan/extract-fixture.mjs` `shouldSlotBodyChildren`
nests the children only when the body declares an absolute height.
Cells: inline-box-border-vlr-001 android 0.8474, ios 0.8905, web 0.8919.
Fix: also slot when the body has a visible border, and give that box the reference's `min-height: 100vh`
(`tools/titan/capture-browser-ref.mjs` `canvasFrameCss`). The min-height is required, not optional:

| sim | web | ios | android |
|---|---:|---:|---:|
| frame down to y=603 (viewport height), content moved in | 0.9963 | 0.9889 | 0.9557 |
| frame hugging the content | 0.9116 | 0.9043 | 0.8711 |

An earlier, rougher sim gave android 0.9344: its first box fills the full width. Not counted without cause 8.
Outside this share (all fail today): css-values/calc-size/calc-size-no-body-height-quirk-001 x3 (~0.905, sim 0.954, thin);
css-position/position-{absolute,fixed}-root-element-{flex,grid} x3 platforms (0.71-0.85; a frame of the wrong height gives only 0.9329, not counted).
Risk: no passing cell has a body border. Do not include MaxWidth: css-ui/box-sizing-007/008/009 pass.
Overlap: cause 1 of `mine-break-multicol.md` (declared body width, web) touches the same body-as-container gap. Plan them together.
Prior: wave 17 built the slotting; nothing recorded for borders.

## 5. Table row properties never reach the cell

Defect: the green cell is a 6 px bar; the reference is a wide block.
Cause: `writing-mode`, `text-orientation` and `line-height` are declared on the `<tr>` / `<tbody>`.
- Android: `core/renderer/ComponentRenderer.kt` `RenderTableContent` renders the cells directly, so the row's inherited values are never merged.
- Both natives: `TextOrientation` is missing from the inherited sets (`INHERITED_PROPERTY_TYPES`; `Renderer/InheritedText.swift` `inheritedTypes`).
- Both natives: the upright layouts use glyph width as the column width; CSS uses the line height
  (`VerticalTextFlowLayout.swift` `extents`, `VerticalRunIntrinsics.kt` `uprightFlowMeasurePolicy`).
- Web: Chromium itself does not pass writing-mode through table rows, so 001/002 can only be fixed by a bake.

Cells and sims with a correct cell:

| test | android | ios | web |
|---|---|---|---|
| ch-units-vrl-001, -002 | 0.8744 -> 0.9518 | 0.8771 -> 0.9535 | 0.9254 -> 0.9761 |
| ch-units-vrl-005, -006 | 0.9347 -> 0.9529 | 0.9420 -> 0.9603 | passes |

Fix: in the extractor, copy those three inherited values from the row / row group onto the `<td>` when the cell does not declare them;
then correct the upright column width on both natives.
Counted 6: web 2, android 001/002 2, ios 001/002 2. Android 005/006 need exact width: a cell 8 px too wide (cause 8's padding) scores 0.9454.
iOS 005/006 also need cause 9.
Risk: ch-units-vrl-003/004 pass at android 0.9507 and ios 0.9535, and share the upright layout. The available-size family also uses it.
Only these tests declare inherited values on rows.
Prior: wave 52 lane L8 tried 005/006 and missed (tried.tsv; BACKLOG ~2205-2282). BACKLOG calls inheriting text-orientation in the runtimes an
unmeasured change. New idea here: bake it in the extractor for table rows only. -007/-008 are a recorded wall (BACKLOG 2235).

## 6. Vertical-rl container: box side and static position

Defect: in a definite-width vertical-rl container the blue box starts at the left instead of the right edge, and the absolute item is offset.
Cause: `VerticalBlockFlowLayout.{kt,swift}` and `layout/flexbox/AbsposStaticPosition.{kt,swift}` (iOS also `AbsposStaticOffset.swift`).
Cells: abs-pos-border-offset-003 android 0.9276, ios 0.9361.
Sims: android right-align only 0.9797. iOS right-align only 0.9495 (fails); with the after-sibling offset 0.9727.
Fix: place the first in-flow box at the block-start (right) edge when the container width is definite, then the static offset after a sibling.
Risk: flexbox_align-items-stretch-writing-modes, the css-break vertical containers, css-tables/baseline-vertical, grid abspos-staticpos-vertWM.
Prior: a known mover of wave 52 L3, never fixed. BACKLOG 1677-1678.

abs-pos-border-offset-001 (android 0.4508, ios 0.4519) and -002 (0.3383, 0.3384) need this plus float rows at the root.
The wave 54 replay of float rows alone gave 0.906 and 0.837-0.840, so it was refused. Large; expect 0.

## 7. `<bdo>` loses its bidi override on web

Defect: in the second row the characters run in the opposite order.
Cause: same `TAG_ALLOWLIST` gap as cause 2. `<bdo>` renders as `<div>`, so the UA `unicode-bidi: isolate-override` is lost.
`Direction: LTR` is on the wire; the override is not.
Cell: direction-upright-001 web 0.9269. Sim with row 2 fixed: 0.9824.
Fix: map `bdo` to the real tag; update the same pin test as cause 2.
Risk: css-cascade/all-prop-001 web P 0.9689 has a `bdo` under `all: initial`. Check it; if it moves, gate it.
Prior: BACKLOG 797 and 2959 mention the test (a 2 px gain, no flip).

## 8. Android sideways text keeps a 4dp padding (outside this share)

Defect: rotated text is 8 px too large on both axes ("Baseline" is 28x72, reference 20x64).
Cause: `core/renderer/ComponentRenderer.kt` line ~7931, `Modifier.padding(4.dp)` on the vertical glyph run, not removed in WPT capture as it is for horizontal text.
Flips outside: css-text-decor line-through-vertical android 0.9447, sim 0.9571-0.9604. In share: helps causes 4 and 5, flips nothing alone.
Risk: forms/select-appearance-none-vertical-lr/rl android P 0.9549 rises to 0.9571 in a sim. Not simulated: available-size (0.978-0.980),
flex-gap-decorations-031/032 (0.9585), column-fill-balance-orthog-block-001 (0.9531, thin).
Prior: none.

## 9. iOS has no sideways text (outside this share)

Defect: Latin text in vertical modes is drawn horizontally.
Cause: `Renderer/VerticalTextFlowLayout.swift` handles upright runs only; its header says so.
Flips outside: css-multicol/column-fill-balance-orthog-block-001 ios 0.9440 (sim 0.9984); css-text-decor line-through-vertical ios 0.9100 (sim 0.9587).
In share: iOS ch-units-vrl-005/006 need this and cause 5.
Risk: select-appearance-none-vertical ios P 0.9615 falls to 0.9581 in a sim that borrowed Android's glyphs; available-size (0.977-0.980);
flex-gap-decorations-031/032 (0.9592); baseline-with-orthogonal-flow-001 (0.9834); float-vlr-014.
Prior: BACKLOG 1728 (F6), described, not staffed. `mine-break-multicol.md` cause 10 wants it limited to a multicol child.

## Explained, but not worth a lane

- bidi-plaintext-br-001 android 0.9482. The text face is wider than the baked runs, so Hebrew lines pass the box edge.
  Moving the lines back inside in a sim gives 0.9444, lower than today. No fix found.
- available-size-011 android 0.9297, ios 0.9317. The paragraph's first line fits one more word than in Chromium, by about 1 px.
  Fixing the paragraph gives 0.9942 / 0.9836 in a sim; fixing the vertical word alone gives 0.9365 / 0.9489. It is a font-width difference.
  Separate iOS bug: "SSAP" under `max-height: 1em` is drawn as one overlapping column.

## Not explained, or a wall

- ch-units-vrl-007, -008: android 0.9034, ios 0.9110, web 0.9170 (6 cells). Recorded wall, BACKLOG 2235.
- direction-upright-001 android 0.4896, ios 0.5491; direction-upright-002 android 0.5935, ios 0.6092, web 0.7002 (5 cells).
  Several defects each: stacked floats, ruby annotation size, table column paint, bidi order.
- The four checkbox / radio tests on natives (8 cells): checkbox lr 0.8231 / 0.8453, rl 0.8333 / 0.8453; radio lr 0.8167 / 0.8385, rl 0.8254 / 0.8385
  (android / ios). Upright glyph size, sideways text, the widget not sharing a line with its label, and shifted paragraphs all differ. Causes 8 and 9 alone do not fix them.
- abs-pos-border-offset-001, -002 natives (4 cells): see cause 6.

## Seen on the way, outside this share

- css-text/hyphens/hyphens-vertical-001 web 0.8909: a 20 px gap above the first paragraph is the whole difference (sim 1.0). Cause not traced.
