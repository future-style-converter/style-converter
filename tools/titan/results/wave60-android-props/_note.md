TREE: <scratch>/w60/trees/android

Branch wave60/android, on c03c84aa8 (round seven). Paths are under runtimes/compose/src/main/java/com/styleconverter/runtime; tests under the mirror test folder, page/Sample*Test.kt.
Bases checked: scored documents w60/a7/full/cap (1435, final code of c03c84aa8), pages w60/a7/a7p/cap (58), gallery w60/android8/g0/cap (62 pictures, drawn from the unchanged tip).
Final captures: gallery w60/android8/g9/cap (62), pages w60/android8/p9/cap (58), scored w60/android8/full9/cap (1435). App: w60/android8/k9.apk.
Tests were seen failing: the rules were neutralised in two runs (w60/android8/mut.py, mut2.py): 51 of the 57 new tests fail then. The other six check a neighbour case of a test that does fail.

U16-flexrows (boxes-044, 045, 046, 055 to 058, 053 bare)
- Wrong: a row with a width in px, or an item with a logical padding, was refused by the page flex layout and went down the older path.
- Fix: layout/flexbox/FlexFlowContainer.kt (gate: only a negative margin or a calc-size refuses), FlexFlowItem.kt (logical paddings and margins).
- Risk: boxes-053 bare has one line of 1px between two rows (rounding of a stretched row).

U17-order (boxes-096, boxes-124)
- Wrong: absolute siblings were painted in the order of the document whatever their z-index; `will-change: transform` held no absolute child.
- Fix: layout/position/AbsoluteLayer.kt, AbsoluteMount.kt `level`.

U18-markers (flow-033 to 037)
- Wrong: the marker had the letters of the list, not of the item (a few px too high); list-style-image was not drawn; an inside symbol did not move the first line.
- Fix: lists/ListMarkerOwnStyle.kt, InsideSymbolMarker.kt, ListMarkerPicture.kt.

U19-borders (paint-023, 032, 041, 071; column and gap dashes in U20, U25)
- Fix: borders/sides/MixedBorderMitre.kt (a dotted side shares its corner on the diagonal), borders/image/BorderImageTiles.kt (round, repeat, space).
- Risk: a thin diagonal seam in the corner, 14 -> 20 px off of 19200.

U20-grids (flow-012 to 027, boxes-066)
- Fix: columns/GridGapRules.kt, GapDecorationPainter.kt (rhythm of a dashed border), layout/grid/GridColumnFlow.kt (grid-auto-flow: column), GridPageCells/Layout.

U21-masks (effects-013, 014, 017 to 022, paint-082, paint-000)
- Wrong: size, place, origin, clip, repeat and composite of a gradient mask were not read; blended layers lost their size; a fixed background was laid out in the box.
- Fix: effects/mask/MaskLayers.kt (a mask is a stack of background layers), color/ColorApplier.kt `blended`, color/FixedBackground.kt, color/GradientStopResolver.kt (px stops count from the size of the gradient).
- Trap: a layer opened in one draw node may not be closed in another one: the image between them draws the content inside its own clip. The content is recorded and drawn afterwards.

U22-motion (boxes-108 to 113)
- Fix: layout/advanced/MotionPath.kt, OffsetPath*.kt: path(), distance, rotate, anchor, position.

U23-words (text-050, 051, 068, 083 to 086, 089, 103, 121, flow-047)
- Fix: core/ir/LegacyNames.kt (word-wrap, page-break-*, line-break: anywhere), typography/wrapping/LastLineAlign.kt, UnderlineOffset.kt `underPx`, EmphasisMark.kt (drawn shapes), the older clamp cuts between letters (DrawnLineClamp.LETTERS, GreedyLineBreaker, ClampedRunLines).

U24-content (boxes-118 to 121, paint-092, 097, 114, flow-031, boxes-125)
- Fix: performance/SizeContainment.kt (contain-intrinsic-*, content-visibility: hidden), table/EmptyCellsHide.kt, images/ObjectViewBox.kt, scrolling/OverflowConfig.kt.
- Pin changed: SizeContainmentTest "everything outside the rule keeps its chain": contain-intrinsic-size is read now (500 x 500); the old pin was the refusal.

U25-columns (flow-004, 005, 006, 009, 011, 044, 046, 047, text-117)
- Fix: columns/MulticolLinesDown.kt (`Room`, `Flow.decides`, breaks, orphans, widows), ColumnTextAmongBlocks.kt (bare text beside blocks, a spanning heading, lines with <br>), MultiColumnApplier.kt (asked before the older passes when a rule about breaks is said).

U26-floats (effects-074, 075, 076, text-046)
- Fix: layout/FloatShape.kt (shape-outside, margin, threshold), FloatBand.kt `lineRoom`, FloatFlowItems.kt `pulled`, ComposedLinePitch.kt `uncut` (one px of tolerance).
- Risk: effects-074: the float is painted over the words that enter it; in Chrome the words are on top.

U27-letters (text-002, 010, 024, 025, 033, 034, 061, 062, 070 to 073, 098, 108, 030)
- Fix: TypographyExtractor/Config (features, synthesis), InlineSpanRing, RubyPairs/RubyLine (ruby in a line, position, align, spread kana), MemberBidi.kt `override`, TextBoxTrim.kt, AutoSpace.kt, LinePieces.kt `standsOnFirstLine`, core/renderer/CombinedUpright.kt.
- Pin changed: MemberBoxFoldTest: the row that refused `bidi-override` refuses `plaintext` now.

U28-controls (paint-081, 085, 098, 115)
- Fix: widgets/DarkControls.kt, StyledControl.kt (`field-sizing`, a bare check box is a border box and keeps its margins), UAWidgetIntrinsics.kt (width of a slider).

Not repaired
- paint-072 box-decoration-break: clone over lines: every line would need its own start and end padding inside one paragraph of the platform. Not reached.
- text-021 font-stretch: the bundled Inter has no width axis and no condensed face. text-029 font-variant-east-asian: traditional: the font on the phone has no `trad` feature.
- text-026 font-synthesis-weight: none: still bold. Compose hands the generic monospace family to the platform, which has one face (400) and thickens it itself; the repair is to ask for weight 400 when the weight may not be made up and the family is a generic one of one face. Seen after the proof had begun, not reached.
- effects-053 lighting-color: the reader paints the filter into a picture without the colour of the light. boxes-129 scroll-marker-group: the document has the property but no markers and none of their style. boxes-124 and boxes-125: the box stands 10px to the left in the document. effects-109 math-depth: the letters shrink through `font-size: math`, which the converter passes on as unmapped text; not reached.
- flow-031: the empty cells are gone; the words of the cells stand 4px too high (a cell with a height of its own does not centre its words).
- boxes-125: the content goes out over the border as it should, but the border is drawn on top of it.
- text-059: right, the base word is as in Chrome (listed because `ab` is a hair higher).
- text-030: colour now; the bare case (sun and heart without a rule) is the platform's choice.
- text-073 bare: ideographs beside sideways digits lie down in a vertical line of mixed text (no rule in the list).

Proof with the final code
- Scored documents: 1435 drawn, 2 changed, both looked at, both nearer to Chrome: css-gaps/flex/flex-gap-decorations-046 (third row 1px higher, now exact), css-writing-modes/direction-upright-002 (the ruby of the horizontal box is a line with readings above, it was a column; the order of the pairs in that right-to-left line is not Chrome's yet, and the vertical boxes have their readings in the line as before).
- Pages: 58 drawn, 3 changed: s6-cards and p6-a (clamped lines now cut at the letter Chrome cuts at), club-homepage-2008 (markers 1px lower, on their line). p6-a row 53: three paragraphs in two columns run down instead of across; Chrome also cuts the middle one, we do not (widows).
- Gallery: 153 of the 836 pictures (bare and with) changed, all looked at, none that was right is wrong.
- Tests: runtime 5074, test app, tools/visual 572 (0 failed), spec citations 0 failed.

STATUS: PARTIAL - the samples under "Not repaired" are open
