# Wave 56 mining: css-break, css-multicol, css-gaps

Evidence: run of record `wave55-final`. Share: 62 failing cells (css-break 46, css-multicol 14, css-gaps 2). Every failing
cell was looked at against its reference. No device or browser was run: every forecast is by reading.
"Hypothesis" marks a cause that was not proven in code.

Paths: `RC` = `runtimes/compose/src/main/java/com/styleconverter/runtime`, `RS` = `runtimes/swiftui/Sources/StyleConverterRuntime`.

Honest total: 8 web and 2 iOS cells I am confident in, up to 11 more with real doubt, and about 8 behind one large native unit. 9 cells are walls.

| # | cause | cells | likely | confidence | effort |
|---|---|---:|---:|---|---|
| 1 | body `width` ignored, web | 8 | 8 | high | small |
| 2 | iOS vertical container collapses margins on the wrong axis | 2 | 2 | high | small |
| 3 | iOS does not slice children without a declared height | 6 | 4 | medium | medium |
| 4 | Android does not break after a hyphen | 2 | 2 | medium | small |
| 5 | Android abspos in a relative box in a multicol paints nothing | 2 | 1 | low | medium |
| 6 | natives never slice text + block + text | 16 | 8 | low | large |
| 7 | spanner segments not sliced | 4 | 2 | medium | medium |
| 8 | extractor stops at DOM depth 5 | 2 | 0 | medium | small |
| 9 | `column-height` / `column-wrap` not modelled | 5 | 1 | low | medium |
| 10 | iOS vertical text leaf in a multicol | 1 | 1 | low | medium |
| 11 | Android measured height ignores overflow | 1 | 0 | low | medium |
| 12 | balanced grid container | 2 | 0 | low | large |
| 13 | flex gap decorations in a vertical writing mode | 2 | 0 | high | large |
| W | references with wrapped floats | 9 | 0 | high | none |

## 1. The composed canvas ignores a declared body width (web half)

Defect: the reference multicol is 300 px wide (columns 84, stride 108, a fourth column overflows near x=340). Ours is 358 wide.
Cause: `html, body { width: 300px }` lands on the `meta.role: 'body-root'` component, which is a SIBLING of the content.
`apps/web-harness/src/ui/ComposedCaptureGallery.tsx` `ComposedTestCanvas` resolves body padding (`resolveCanvasPadding`) and
margin (`resolveCanvasMargin`) but there is no width resolver. Same Chromium on both sides, so nothing else differs in the picture.
Cells, web: block-max-height-001/002/003 0.6858, -001b/002b/003b 0.6732, block-min-height-001 0.6979, -001b 0.6899.
Fix: `resolveCanvasWidth(roots)`; when the body-root declares a px `Width`, wrap the in-flow roots in a block of that width.
Gate: px `Width` only; body-root has no slotted children; body-root is not a table box. Do not touch MaxWidth.
Risk (all currently passing, from a census of body-root sizes): css-contain contain-body-* and contain-html-* (28 tests x3, content is
nested in the body-root, so the gate excludes them), css-flexbox/abspos/position-absolute-005 x3 (400x300),
css-ui/box-sizing-007/008/009 x3 (MaxWidth), CSS2/css21-errata/s-11-1-1b-005 web 0.9658 (20x20 table-cell body).
Prior: none in BACKLOG. Wave 52 M1 did the same for body margin and is the precedent.

## 2. iOS collapses block-end margins as physical bottom margins in a vertical container

Defect: every multicol after the first sibling sits 20 px too low; horizontal positions are right.
Cause: `RS/StyleEngine/spacing/MarginCollapsePlanner.swift` `MarginCollapse.containerPlan` reads each child's `MarginBlockEnd: 20`
through `MarginExtractor.swift` `LogicalSides.verticalOrNil(properties)`, which sees only the child's OWN writing mode. The mode is on
the parent, so the margin is taken as a bottom margin and becomes a 20 px top override, on top of the correct left margin.
Cells: background-image-001 ios 0.3094, background-image-002 ios 0.5458.
Why they should pass: Android routes these through its vertical block flow and passes 1.0000 with the same slices.
Fix: `containerPlan` returns nil when the container's resolved writing mode is vertical (call sites `Renderer/ComponentRenderer.swift`
near 1359 and 3687).
Risk (vertical containers with 2+ children that have margins): anchor-position-multicol-008/013/014/015/016/017 and -colspan-003 ios
pass today, 017 thin at 0.9511. Four failing checkbox/radio-appearance-native-vertical-* ios cells (0.8385 to 0.8453) also move; not counted.
Prior: none.

## 3. iOS does not slice a child whose height is not declared, nor a run of several children

Defect: block-in-inline-001 shows a 400 px tall green strip in column one instead of a filled 100x100 square.
Cause: `RS/StyleEngine/columns/ColumnsApplier.swift` `fragmentPlan` needs a statically known child height and returns nil otherwise.
`MulticolRunFragment.swift` (several children) is a pure module that no iOS renderer code calls; its own header says so.
Cells:
- block-in-inline-001/002/003 ios 0.9459: sole `<span>` child without a height. After slicing the picture is the reference. Likely 3.
- borders-002 ios 0.9002: two children (95 empty, 270 bordered). Android with the same plan scores 0.9581, web 0.9633. Likely 1, thin,
  because the reference's third float wraps.
- broken-column-rule-1 ios 0.9752 (presence veto): the nested multicol paints no blue rule at all. Android and web pass at 0.9895.
  Slicing alone may not draw the rule; why iOS omits it was not traced. Not counted.
- block-in-inline-011 ios 0.9339: span with floated `contain:size` boxes laid side by side. Not counted.
Fix: a measured strip-slice row, generalising `MulticolFloatStripSlice.swift` `MulticolFloatStripSliceLayout` (one clone of the strip per
column, offset by -i*H, clipped). Engage only for definite height, `column-fill: auto`, horizontal mode, 2+ columns, no forced breaks.
Risk, passing ios cells on this path: abspos-in-opacity-001/002/003, abspos-in-offset-relpos (passes at 0.9706 with red), block-in-inline-000/
004/008/009/013/014, borders-001, background-image-005/006, box-decoration-break-clone-001/002, block-max-height-004, the
anchor-*-multicol-* and floats-clear-multicol-* families. 013/014 have forced breaks and must stay on the greedy path. Clone children too.
Prior: BACKLOG 1396 (block-in-inline-000..004 android are red-ink passes), 1728 (block-in-inline-009 correctness only).

## 4. Android does not break a line after a hyphen

Defect: "The block-start" moves whole to the next line where the reference breaks "block-" / "start". The paragraph takes 5 lines, not 4,
and the picture below shifts 20 px. The boxes themselves look right.
Cause: Compose's own line breaker does not take the break after U+002D. The runtime already models it
(`RC/typography/wrapping/WordBreakOpportunities.kt`), but `PreBreakPipeline.preBreak` only fires for an unbreakable overflow or a taken
SOFT hyphen, so ordinary paragraphs stay with the platform breaker.
Cells: borders-006 android 0.8668, borders-007 android 0.8668. Web is 1.0000; iOS 0.9966 / 0.9720.
Fix: a third trigger beside `tookSoftHyphenBreak`: fire when the fold takes a hard-hyphen break. Composed capture only, like the others.
Risk: Android paragraphs with a hyphenated word. The one other passing cell seen with the same defect is text-decoration-line android 0.9563
(it should improve). Watch contain-body-dir-* / contain-html-dir-* android 0.9667, hyphens-manual-010, hyphens-none-011,
text-decoration-inset-009 android 0.9638. The fold must agree with the platform on every other break of a fired paragraph.
Prior: the F5 soft-hyphen trigger landed in wave 52 (BACKLOG 2847 region). Nothing on hard hyphens.

## 5. Android: abspos child of a relative box in a multicol paints nothing

Defect: the 100x100 square is fully red; the green abspos box is missing. SSIM is 0.9966, so only the colour vetoes fail.
Cause: HYPOTHESIS. Both boxes are `position:absolute; width:100%` inside a relative box in a definite-height multicol. Suspects are the
percent width under the column measure and the abspos overflow measure (`RC/columns/MultiColumnApplier.kt`,
`MulticolRunFragmentMeasure.kt`, `RC/layout/position/`). In the first test the `height:0` sibling may also squash its 100 px children.
Cells: abspos-in-offset-relpos android 0.9966, abspos-multicol-in-second-outer-clipped android 0.9966.
A half-green picture probably clears the veto (block-in-inline-003 android passes at 0.9966 with three quarters of the square red), so a pass may still be a wrong picture.
Fix: one on-device probe of the first test before staffing. Risk: every Android abspos-in-multicol pass (abspos-in-opacity-*, anchor-*).
Prior: none for these names.

## 6. Natives never slice "text, block, text" in a balanced multicol

Defect: Android puts BEFORE, the block and AFTER in one column each. iOS stacks all three in column one.
Cause: Android falls to `RC/columns/MultiColumnDistribution.kt` `distribute` (whole children). iOS `multicolDistributes`
(`ComponentRenderer.swift` near 2912) sees one element child and does not distribute. Both also have the body-width gap of cause 1.
Correct picture is one strip sliced per column: BEFORE 24 px, block, AFTER, with inner overflow to 230 px, so H = 77, or the declared height
when that is smaller; columns past the third paint outside the container; text lines are never cut.
Cells: block-max-height-001/002/003 android 0.4100, ios 0.4489; -001b/002b/003b android 0.4108, ios 0.4672;
block-min-height-001 android 0.3877, ios 0.4263; -001b android 0.3584, ios 0.3982. Total 16.
Fix: cause 1 on both natives (Android `ScreenshotCaptureScreen.kt`, iOS `ComposedRootStack.swift`), then a strip pass gated on exactly this
shape: text runs around one block child whose inner heights are declared. That shape occurs in these 8 tests only, so few passes are at risk.
Honest count 8 of 16: geometry must be exact on 7 px and 24 px features, and the starting scores are very low. Needs a device probe first.
Prior: none for these names. Wave 53 U2 is the warning: a web replay did not predict native column assignment.

## 7. Spanner segments place whole children instead of slicing them

Defect: column-balancing-paged-001-print: a 288 px block before the spanner should split 144/144; Android leaves it whole in column one, and
iOS shows one column with no rule. with-span-and-oof-001: a 50x200 abspos box should be two 50x100 pieces.
Cause: `RC/columns/MulticolSpannerFlowMeasure.kt` `measureSpannerFlow`: only `soleFlowFragmentReplay` slices; other segments log
"children place whole". On iOS the spanner flow does not engage for the nested multicol. For the abspos, BACKLOG 3805 region places the
stretch to 200 in `RC/layout/position/AbsposInsetStretch.kt`.
Cells: column-balancing-paged-001-print android 0.9658, ios 0.9492; column-balancing-with-span-and-oof-001 android 0.9443, ios 0.9451.
Fix: replay fragments per segment, with H = ceil(T/N) for each. Likely the two paged cells; the abspos pair needs overflow added to T.
Risk: column-balancing-with-span-and-oof-002 (android 0.9709, ios 0.9718) and every other passing spanner fixture on natives.
Prior: BACKLOG 3805 onward (T10), named as a wave-53 lane; the cells still fail.

## 8. The extractor stops at DOM depth 5

Defect: hotpink and green squares of block-end-aligned-abspos-with-overflow are missing on all platforms (web passes at 0.9784 without them).
Cause: `tools/titan/extract-fixture.mjs` `extractBodyTreeNested(html, maxDepth = 5)`, cut at line 4381.
Cells: block-end-aligned-abspos-with-overflow android 0.9761, ios 0.9770 (coverage veto).
Once the squares exist the natives still have to move the green one to column two, so 0 counted here. Outside this share,
css-color/clip-opacity-out-of-flow (0.9271 x3) loses two boxes to the same cut; web is likely there.
Risk: 13 scored tests are deeper than 5. Passing: anchor-name-multicol-003 x3, anchor-position-multicol-004 x3, -nested-001 web 0.9742,
counter-style-at-rule/descriptor-suffix x3 (0.9533 to 0.9596, thin), position-absolute-005 x3, hanging-scrollable-001 x3,
ch-units-vrl-004 x3 (android 0.9507, thin), dir-style-01a web 0.9564. Wire change, so those documents must be re-read.
Prior: none.

## 9. `column-height` and `column-wrap` are not modelled

Defect: column-height-005 is a 400 px strip instead of a 100x100 square; column-height-009 lacks its three rows of columns.
Cause: neither property exists in the converter (a search of `converter/src` finds nothing), so no runtime receives them.
Cells: column-height-005 web 0.9476, ios 0.9459; column-height-009 web 0.9092, ios 0.8804, android 0.8480.
Fix: IR property, parser, web declaration, then H = column-height in the cause 3 strip for 005 ios. It is NOT known whether the capture
Chromium supports `column-height`; if it does, web 005 and 009 may both pass. Check that first. Counted: 1.
Risk: column-height-001/002/003/004/006/007/008/010/011/013 pass today without it (001 and 010 web 0.9559, thin).
Prior: none.

## 10. iOS draws a vertical text leaf horizontally inside a multicol

Defect: "TEXT" should be rotated 90 degrees. Cause: `VerticalTextFlowLayout.swift` `VerticalUprightGate.stack` accepts upright runs only, and
its header says iOS has no other vertical path; Latin text under `mixed` is sideways. That this is the only blocker is a hypothesis.
Cell: column-fill-balance-orthog-block-001 ios 0.9440. Android passes at 0.9531 (thin).
Risk: any iOS sideways text in css-writing-modes if the gate is widened; keep it to a multicol child.
Prior: BACKLOG 1728 (F6), described and not staffed.

## 11. Android measures the child box, not its overflow

Defect: block-max-height-004 shows two compressed columns; the reference has the 80 px content overflow into later columns.
Cause: `MultiColumnApplier.kt` sole-child path takes the content height from the measured placeable, so overflow past max-height is not sliced.
Cell: block-max-height-004 android 0.9655 (coverage and degenerate vetoes). 0 counted: the image child and the div also sit side by side.
The same fix corrects partly red Android passes (block-in-inline-001/002/003, column-height-005): correctness only. Prior: none.

## 12. balance-grid-container

Defect: the grid should lay out at column width 267, honour `<br>` breaks and split after row two. Natives put the text on one overflowing
line and do not split. Cells: android 0.8724, ios 0.8735. Needs grid-row slicing and line breaks inside an inline-block. Large, 0 counted.
Prior: none.

## 13. flex-gap-decorations-006

Defect: the picture is transposed: flex main axis ignores a vertical writing mode (`FlexAxes.kt`, SwiftUI `.gapDecorations(mainHorizontal:)`).
Cells: android 0.8223, ios 0.8266. Prior: BACKLOG 3389-3411 priced it (at most 4 wins against 27 exposed passes) and declined; BACKLOG 4757
and tried-list row 23 record a wave-54 unit reverted because it passed with the wrong geometry. Do not staff in a mixed wave.

## Walls: references with wrapped floats

borders-003 web 0.9042, ios 0.9012, android 0.8993; borders-004 0.9061 / 0.9030 / 0.9011; borders-005 0.9096 / 0.9066 / 0.9047.
Each -ref.html uses three 210 px-stride floats (630 px) that wrap in the 358 px viewport, so the reference shows one 200x290 box. Our
captures, Chromium's included, show the correct sliced box. Only a wider reference viewport would change this.

## Outside this share, found on the way

CSS2/css-e-notation-test-2: web 0.9035, ios 0.8996, android 0.9002. `3e2px` is dropped because `lengthRegex` in
`converter/src/main/kotlin/app/parsing/css/properties/primitiveParsers/LengthParser.kt` has no exponent. Add `(?:e[+-]?\d+)?` before the unit
(digits required, so `3em` still parses). Likely 3; no other corpus test carries the notation. Prior: none in BACKLOG.

## Not explained

- broken-column-rule-1 ios: why the nested rule is not painted (under 3).
- abspos-in-offset-relpos and abspos-multicol-in-second-outer-clipped android: exact code cause (under 5).
