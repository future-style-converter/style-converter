TREE: $LAB/trees/L25-android-text-flex

Lane L25-android-text-flex, wave 58. Branch wave58/L25-android-text-flex, 13 commits on campaign/wave58. Android only.
Every target cell passes today with a wrong picture (letter P in the audit), so no failing cell is promised.
Blast radius: scratch script over all documents of wave57-final (one predicate per unit, the gate the Kotlin code uses); result in carriers.json.

Proof for all units
- Unit tests (the gradle queue was free at 04:25, so they were run): all of :runtime:testDebugUnitTest 4059 tests, 0 failures. Each new or extended class was seen failing: 14 one-line mutations in a private copy of the tree, 19 tests fail, at least one per class (list under "Tests").
- Real Android pictures: droid.sh with 34 documents, reference | before | after looked at for every changed one. Pixels unlike the reference (over 48 levels), before -> after:
  U1: display-contents-flex-001 1345 -> 1295, dynamic-001-inline and -none 1330 -> 1201, baseline-000/-003/-004/-005 1212 -> 1118 (rest: thinner glyphs of Android).
  U3: flexbox_align-items-stretch-writing-modes 10731 -> 731 (the red is gone). U4: flex-gap-decorations-007 721 -> 144.
  U5: change-list-style-type-002 1002 -> 769. U6: counter-reset-reversed-display-none 124 -> 84.
  U7+U9+U10: discard-multicol-001 3507 -> 2409, -002 3527 -> 2415, -003 2842 -> 2554, -004 3426 -> 2409.
  U8: clip-path-marginBox-1c 587 -> 44, -1d 105 -> 9. U11: anonymous-table-ws-001 817 -> 732. U13: clip-path-path-002 3104 -> 604.
  U12: hyphenate-character-005 3645 -> 3658: the count is no better (the line stands about 10 px left of the reference, before 4 px right of it), but the last letter now has the joining form of the reference, which is what the page tests.
  Unchanged: baseline-001, -002, flexbox_absolute-atomic, clip-path-contentBox-1e, clip-path-path-001, abspos-containing-block-outside-spanner, change-list-style-position-002/-003, flex-gap-decorations-001/-002, align-self-011.
  baseline-006: the first picture had PA too low; corrected afterwards (see U2), second run over all 16 css-multicol documents with a spanner: baseline-006 1212 -> 1118 and the word reads PASS on one line; the other 13 besides -007 are unchanged or as in the first run.

## Units (commit order; all under runtimes/compose/src/main/java/com/styleconverter/runtime)

U1 flex-own-text (A5.7, A9.1). Wrong: a flex box that has text and element children painted the children only (PASS read ASS or SS).
  Changed: new layout/flexbox/FlexOwnTextItems.kt (withTextItems: each run an anonymous item in meta.runs order; blockified: an `inline` item is a block); call in ComponentRenderer at the ContentsUnboxing step.
  Right now: css-display/display-contents-flex-001, -dynamic-flex-001-inline, -dynamic-flex-001-none; css-multicol/baseline-000, -003, -004, -005, -006.
U2 flex-baseline (rest of A9.1). Wrong: align-items: baseline was the top edge. Changed: new layout/flexbox/FlexBaselineItem.kt, one branch in RenderRowContent.
  Needed by css-multicol/baseline-004 and -006 (the SS starts lower than the PA). In -006 the column box is painted by replay from a strip, so the inherited baseline was that of the strip: the first picture had PA 66 px too low. MulticolSegmentSlices.firstBaseline now names the painted one (MulticolSpannerFlowMeasure hands it to layout).
  baseline-007 was wrong and is still wrong: its <br> lines are 20 px boxes without a baseline instead of 40 px lines. The two green boxes now meet at the bottom instead of the top, 3136 px wrong as before.
U3 flex-auto-line (A15.7). Wrong: in a row without a height the shorter items kept their own height. Changed: new layout/flexbox/FlexAutoLineStretch.kt (the Row gets its probed line height as maximum, stretched items fill it; a refused intrinsic probe changes nothing), RenderRowContent takes it as `autoLine`.
  Right now: css-writing-modes/flexbox_align-items-stretch-writing-modes. Also through the path: css-display/display-contents-flex-001, css-flexbox/abspos/flexbox_absolute-atomic.
U4 flex-wrap-align (A6.3). Wrong: FlowRow left short items at the top of their line. Changed: FlexWrapLines.itemsNeedLines, asked by wrapRowStretchPlan and wrapColumnStretchPlan. wrap-reverse stays as it was.
  Right now: css-gaps/flex/flex-gap-decorations-007.
U5 marker-first-line (A7.5). Wrong: the outside marker stood at the item's top although the first line starts lower. Changed: ListMarkerRow.firstLineIsAtTop, asked by the hang call only.
  Better now: css-lists/change-list-style-type-002 (markers). Its items 4 and 5 lose their TEXT for another cause (child squeezed by a short parent: A9.4/A10.10, lane L2).
U6 hidden-before (A8.3). Wrong: the ::before number of a hidden <li> was painted. Changed: "Visibility" in BeforeAsOwnText.FACE_PROPERTIES.
  Right now: css-lists/counter-reset-reversed-display-none. Limit: visibility inherited from a parent is not seen there (no such document).
U7 column-gap-ch (A9.17). Wrong: `column-gap: 1ch` fell back to 1em. Changed: MulticolCaptureContent.declaredGap.
  Right now: css-overflow/line-clamp/discard/discard-multicol-001 and -003 (and part of -002, -004). css-multicol/abspos-containing-block-outside-spanner has 1em, the same value as before.
U8 round-outline (A8.5). Wrong: the ring had square corners, and on the clip route the radius clip cut it away. Changed: new borders/outline/OutlineRoundedRing.kt, a radius parameter on OutlineApplier.applyOutline, BordersFacade.apply chains the outline outside the clip, ClipReferenceBox.borderRadii is internal.
  Right now: css-masking/clip-path/clip-path-marginBox-1c, -1d. clip-path-borderBox-1e goes from 2 to 99 px unlike the reference: a faint red fringe on the circle, because its red outline now touches the clip edge, as the page says it should; Chrome's own drawing of our page has the same fringe (147 px). ridge/groove/inset/outset keep the square ring.
U10 discard-ellipsis (A9.19). Wrong: no ellipsis with `continue: discard` and `block-ellipsis: auto`. Changed: new columns/MulticolDiscardEllipsis.kt, one more source of `ownLines` in ComponentRenderer. A height it cannot count in lines is reported to PropertyTracker.
  Right now: css-overflow/line-clamp/discard/discard-multicol-002.
U9 columns-max-lines (A9.18). Wrong: max-lines capped a column box. Changed: ComponentRenderer.placeholderMaxLines.
  Right now: css-overflow/line-clamp/discard/discard-multicol-004.
U11 table-own-text (A11.11). Wrong: text of a childless display: table box was not drawn. Changed: ComponentRenderer.demotesEmptyContainer(hasText).
  Right now: css-tables/anonymous-table-ws-001.
U12 zwj-run (A12.19). Wrong: U+200D made a font run of its own and the Arabic letter before it took its final form. Changed: ScriptRunSegmenter.segment.
  Better now: css-text/hyphens/hyphenate-character-005 (the first word; its lines also stand too far right, not touched).
U13 clip-evenodd (A8.4). Wrong: the fill rule of path() was not read. Changed: ClipShape.Path.evenOdd, ClipPathExtractor.extractPath, ClipRectShapes.createPathShape. The converter writes no rule for polygon().
  Right now: css-masking/clip-path/clip-path-path-002.

## Not built
A10.2 (line-clamp-004, no ellipsis with white-space: pre): lane L31 builds it (ClampedRunLines.hard, its test names line-clamp-004). Two solutions would collide.

## Tests
All were run and seen failing. Class and the one-line change that makes it fail:
- layout.flexbox.FlexOwnTextItemsTest: `return component` as first line of withTextItems.
- layout.flexbox.FlexBaselineItemTest: "BASELINE" -> "NONE" in FlexBaselineItem.aligns.
- layout.flexbox.FlexAutoLineStretchTest: `return false` as first line of FlexAutoLineStretch.engages.
- layout.flexbox.FlexWrapLinesTest (new: flex-gap-decorations-007): drop `|| plainWrap && plan.any {…}` in itemsNeedLines.
- columns.MulticolSegmentSlicesTest (new: the first baseline is where the replay paints the line): `y` for `y + it.translateY` in the last line of firstBaseline.
- lists.ListMarkerFirstLineTest: `return true` as first line of firstLineIsAtTop.
- content.BeforeAsOwnTextHiddenTest: take "Visibility" out of FACE_PROPERTIES.
- columns.MulticolDeclaredGapTest: `return null` as first line of declaredGap.
- borders.outline.OutlineRoundedRingTest: `RoundRect(box.inflate(by))` without corners in grown.
- columns.MulticolDiscardEllipsisTest: `return null` as first line of clamp (U10); the MaxLines filter out of placeholderMaxLines (U9).
- core.renderer.ComponentRendererPlaceholderParityTest (new: a table without children but with text): `return false` for TABLE.
- typography.font.ScriptRunSegmenterTest (new: a zero-width joiner stays): `val s = scriptOf(cp)`.
- effects.clip.ClipPathExtractorTest (new: the evenodd rule of path): drop the evenOdd argument in extractPath. (That the fill type reaches the Path cannot run on the JVM: android graphics.)
No pinned test was changed.

## Fixtures whose Android baseline can move (rule 11; files not touched)
U3: properties/spacing-all, spacing/gap, spacing/audit-phase12 (flex gaps), layout/flex-wrap (Nowrap), layout/reading-flow, layout/nested-flex-grid, layout/multicol-in-flex-item, layout/audit-phase12, fidelity/trees/nested-3level and mixed-direction, fidelity/tokens (TK_*). Only where items of one row differ in height; the web runtime stretches them already.
U2: properties/layout/flex-align-items AI_Baseline. U8: components/FormInput, fidelity/pairwise/pairs-02 PW_Borders_Effects_04, _Lists_02, _Lists_03, _Sizing_01, _Typography_03.

## Risks and conflicts
ComponentRenderer.kt has call sites in 9 places (U1-U5, U9-U11); L15, L31, L2 and L9 edit the same file elsewhere. OutlineApplier.applyOutline: L13 adds a DASHED arm to the same `when`; keep both, a dashed outline WITH a radius stays in OutlineRoundedRing. ListMarkerRow: no other lane touched it.
U3 bounds the Row by an intrinsic height: an item whose real height is larger than its intrinsic one would hang out of the row by the difference.

## For the next wave
- The SwiftUI twin of ScriptRunSegmenter still cuts at U+200C/U+200D; its picture is right, the tables differ now.
- A flex item with `margin-top/bottom: auto` still stretches (old limit of FlexCrossStretch).
- Rounded ridge, groove, inset and outset outlines.

STATUS: COMPLETE
