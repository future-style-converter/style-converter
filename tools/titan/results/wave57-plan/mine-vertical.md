# Mining report: vertical writing modes (wave 57)

Method: every capture and reference named here was opened. Reach was counted over the 1435 recorded documents of
`wave56-final`. "Sim" means: the corrected region was painted into a copy of the capture and the copy was scored with
`diffWebVsRef`. A sim proves the score of a right picture. It does not prove the code will draw that picture.
Nothing was built or run on a device.

Paths: `C` = runtimes/compose/src/main/java/com/styleconverter/runtime, `S` = runtimes/swiftui/Sources/StyleConverterRuntime.

## Summary

| id | what | verdict | effort | cells to win (expected) | false passes made right |
|---|---|---|---|---|---|
| 57.24a | start corner of absolute and vertical boxes | take | medium | 4 (3.3) | 0 |
| 57.31 | control and label on one vertical line | take | medium | 8 (4.2) | 0 |
| 57.48-flex | flex box in a vertical mode | take | medium | 2 (1.3) | 4, uncertain |
| 57.26a | border of an inline box; page-wide first box | take | small | 1 (0.85) | 1 |
| 57.30a | vertical table: swap rows and cells | take | medium | 2 (1.1) | 2 |
| 57.24b | left/right borders swapped under rtl | take | small | 0 | 8 |
| 57.22b | inherited text colour (new finding) | take | small | 0 | 18 |
| 57.10 | short words at the wrong side | take | small | 0 | 4 |
| 57.38 | writing-mode on the html tag | take | small | 0 | 6 |
| 57.22a | wrap limit from max-height / min-height / scroller | take-part | medium | 0 | up to 16 |
| 57.26b+c | soft hyphens and `<br>` in vertical text | take-part | medium | 0 | 2 |
| 57.30b | the three collapsed vertical tables | skip unless 57.35 is taken | large | 0 (6 with 57.35) | 0 |
| 57.26 rest | direction-upright, inset-orthogonal | skip | large | 0 | 0 |

Corrections to the queue text:
- 57.31 is not hopeless. The place of the second paragraph alone decides all 8 cells.
- 57.26 part 1 does not win the Android cell. The page-wide first box does.
- 57.22: the black digits are not a table or vertical fault; an inherited colour is not painted. It also hits web.
- 57.48 flex: `FlexAxes.kt` does not read the writing mode. Only 4 documents are in reach, not 27 cells.
- 57.10: the `ch-units-vrl` tests use the upright layout and are not in reach.

---

## 57.24a Start corner of absolute boxes and of sized vertical boxes

**Picture.** abs-pos-border-offset-001 (36 boxes) and -002 (64 boxes), both natives: the orange boxes and pink marks stand
in the top left corner instead of the start corner of the writing mode.

**Cause, confirmed.**
- `VerticalBlockStartChild.corner` (`C/layout/position/`, `S/StyleEngine/layout/position/`) refuses a child that declares a
  size (`OWN_LANE_TYPES` holds Width, InlineSize, BlockSize). `isDefiniteBlock` reads only Width/Height, not InlineSize/BlockSize.
- An absolute child without insets in a non-positioned vertical block never asks for a corner:
  `VerticalFlowStart.containerCorner` needs a relative container. Call sites: `C/core/renderer/ComponentRenderer.kt`
  about 3671-3735, 3833 and 4954-4980; `S/Renderer/ComponentRenderer.swift` about 1256, 1964 and 2159-2180.

**Fix (both natives).**
1. Accept a single in-flow child that has its own writing mode and a declared size. Let `isDefiniteBlock` accept the logical sizes.
2. Give an inset-free absolute child of a static vertical block with a declared size and no in-flow content the start corner.
   Rule: x is right for `*-rl`, else left; y is bottom when (sideways-lr) differs from (rtl), else top.
   For horizontal boxes: right when rtl.
   Traps: the iOS `slot` puts such a child after the content, at the far edge. For empty content that must be the start corner.
   The Compose slot is `layout(0,0)` at the column start; use a fill-the-container mount like `VerticalFlowStart.mount`.

**Sim.** An exact model of all 100 boxes gives 1.0000 for the full fix and reproduces today's iOS scores exactly.

| | today iOS / Android | only one of the two rules | both rules, 57.24b not done | all |
|---|---|---|---|---|
| 001 | .9063 / .906 | .9406 to .9452 | .9834 | 1.0 |
| 002 | .8368 / .8395 | .8778 to .8801 | .9754 | 1.0 |

One rule alone wins nothing.

**Reach.** Only 001 and 002. Test 003 already takes the path (no sized child). No passing cell changes.
**Cells.** iOS .85 each, Android .8 each. **Risk.** Low.
**Tests.** Corner table for 5 modes x 2 directions; a sized child; logical sizes; a static container with and without content.

## 57.24b Physical left and right borders swap under rtl

**Picture.** abspos-autopos-{htb,vlr,vrl}-rtl show a 10 px red strip at the right. In abs-pos-border-offset-003 some boxes are
10 px too far left. In 001 and 002 rtl boxes are 2 px off.

**Cause, confirmed.** The painter is physical, the space kept free is logical. `C/StyleApplier.kt borderContentInset` calls
`padding(start, end)`; `S/StyleEngine/borders/sides/BorderSideApplier.swift bandInsets` uses leading/trailing (used at
`S/Renderer/ComponentRenderer.swift:1382`). Both mirror under rtl. `C/spacing/PaddingApplier.kt` treats left as start as well.

**Fix.** Keep space by physical side: `absolutePadding` on Compose; swap leading and trailing for rtl on iOS. Only a truly
logical side follows the direction. The extractor folds `BorderLeft*` and `BorderInlineStart*` into one `start` field, so keep a
note of which was declared.

**Reach.** 8 documents have unequal side borders under rtl:
- css-flexbox/abspos/abspos-autopos-htb-rtl, -vlr-rtl, -vrl-rtl: pass on both, become right pictures (6 cells).
- css-writing-modes/abs-pos-border-offset-003: iOS .9926, Android .9853, become right (2 cells).
- css-grid/abspos/descendant-static-position-002 (iOS .9616, Android .9724) and -004 (.9753 / .9736): 1 to 3 px better; other
  faults stay. The iOS -002 cell is the nearest to the line.
- 001 and 002 above.

No recorded document has logical side borders under rtl. Three have them in vertical modes; leave those as they are.
**Risk.** Low to medium: the function is used everywhere, but it changes only for rtl with unequal sides.
`C` `LineClampCap.kt:171` reads the same band. **Tests.** Unequal sides, rtl and ltr, physical and logical.

## 57.31 Checkbox / radio and its label on one vertical line

**Picture.** The reference has a red bar (label, 20 x 80) that covers the control, a second paragraph 146 px below the first
paragraph's last line, and a second bar 20 x 64. iOS: bar 16 x 101, 11 px too high; second paragraph 40 px too low, its bar over the
last line. Android: bar 16 x 120 over the paragraph text, the control visible beside it; second paragraph 46 px too low.

**Cause, now split up.** The reference height of the first block is the inline line, downwards:
control with margins 3 + 13 + 3, space 4.5, label 5 x 16, minus 30 for `margin-top: -30px` = about 73 px
(radio: 3 px less, its lower margin is 0). The natives give 113 (iOS) and 119 (Android):
1. **Glyph advance.** An upright kana glyph advances by its line box (20 px iOS, 24 px Android), not by 1em.
   `UprightLineMetrics.of` (`C/typography/text/`, and the Swift twin) answers only for `text-orientation: upright`,
   because it asks `VerticalInlineAxis.chAdvanceIsVertical`. For upright glyphs in `mixed` it returns NONE.
   That also makes the bar 16 instead of 20 wide.
2. **Negative margin.** The 30 px move the label but do not shorten the block.
3. **Control extent.** Its 3 px margins and the space after it (role `ws-after`) are not counted.
4. **Android only.** The vertical block seam in `C/core/renderer/ComponentRenderer.kt` (about 2925-3045) treats control and label as
   blocks and puts them side by side: `VerticalInlineLeaf.isInline` is false for the control (no text), so `allTextOnlyLeaves` is
   false. iOS declines there (`isInlineAtom` in `verticalBlockFlowZ2`).

**Fix (both natives).** A small layout for a vertical container whose in-flow children are all inline (a native control or a bare
text leaf) with at least one control: place them downwards, add physical top and bottom margins (negative ones count), add one
space after a `ws-after` child, make the line `line-height` wide and centre each child. Second part: use an advance of 1em and the
line-height line box for runs whose glyphs all stand upright in `mixed`. This layout is the start of the vertical inline line that
the rest of 57.26 needs.

**Sim, all 8 cells.** Only moving the second paragraph (bars left wrong), run on checkbox-lr and radio-rl: .9553 to .9792, pass.
Everything placed right: .9871 to .9919. **The paragraph must be within 1 px**: 1 px off .9628 to .9765 (pass), 2 px off
.9395 to .9474 (fail). So the 4.5 px space and the 0 lower margin of the radio button matter.

**Reach.** Vertical containers with a control among inline children: only these 4 documents. Upright glyphs in `mixed`: these 4 and
available-size-011 (fails today). No passing cell in reach.
**Cells.** iOS .55, Android .5 each. All four of one platform succeed or fail together. Read the paragraph position
in a probe before counting on them. **Risk.** Low for other tests, medium for the 1 px.
**Files.** new `C/core/renderer/VerticalInlineLine.kt` and `S/Renderer/VerticalInlineLine.swift`, both ComponentRenderers,
both `UprightLineMetrics`.
**Tests.** Block height 73 for checkbox and 70 for radio from given child sizes; margin sums; advance for mixed kana;
unchanged for `ch-units-vrl` (upright).

## 57.48 (flex part) A flex box in a vertical mode keeps its horizontal axis

**Picture.** flex-gap-decorations-006: the reference stacks items downwards in two columns with a blue vertical band; both natives
draw the exact transpose (rows, blue horizontal band). The words inside the items are already right.

**Cause, confirmed.** `FlexboxApplier.decide` (`C/layout/flexbox/FlexboxApplier.kt`) and `FlexboxExtractor.swift` take
`flex-direction: row` as horizontal. No in-flow flex code reads WritingMode. The gap painters
(`C/columns/GapDecoration*.kt`, `S/StyleEngine/columns/GapDecoration*.swift`) take rows and columns as physical as well.

**Fix.** One small pure step on the container's properties before the flex code: in a vertical mode exchange row and column in
`flex-direction` (reverse where the block or inline start is at the far side), and exchange `row-gap`/`column-gap` and
`row-rule-*`/`column-rule-*`. Only when there is an in-flow item. The absolute children must still get the original properties,
because `AbsposStaticPosition` does this mapping itself.
The column-wrap path with rules already works on both natives: flex-gap-decorations-015 to -018, -043, -045 score .986 to .9997,
and align-content-wrap-004 (column, wrap, centre) .997.

**Sim** (items cut from each capture, placed as in the reference): iOS .9978, Android .9921.

**Reach.** Vertical flex boxes with in-flow items: 006; flex-align-baseline-column-vert-lr-rtl-wrap-reverse and -rl- (P .9721 /
.9713, false passes: half of the square is missing); forms/input-range-zero-inline-size (P .9993 / .9989, one empty
child, no visible change expected). The two baseline tests need the item at the bottom: with rtl the inline start is the bottom and
`baseline` falls back to it, not to the wrap-reversed edge. Count those 4 only if that rule is added.
**Cells.** iOS .7, Android .65. **Risk.** Low.
**Tests.** Mapping table for 5 modes x 2 directions x 4 flex directions; gap and rule exchange; unchanged for abspos-only containers.

## 57.26a Border of an inline box in vertical text (inline-box-border-vlr-001)

**Picture.** Android: the first box is as wide as the page (316 instead of 27 px). Both: the second box is 20 px too wide and its
glyph 20 px too far right.

**Cause.**
- First box, Android only: `blockFlowWidth` in `C/core/renderer/ComponentRenderer.kt` (about 1610-1650). The text child inherits
  the vertical mode but does not declare it, and `LocalVerticalFlowScope` is false because the seam declined
  (`allTextOnlyLeaves`). So the horizontal branch `fillMaxWidth()` runs.
- Second box, both: left and right borders of an inline box count into the size. CSS 2.1 section 10.8.1: borders in the block
  direction do not make the line bigger.

**Fix.** (1) A bare inline text leaf in a vertical mode never fills the width. (2) Paint left and right border and padding of a
childless inline leaf in a vertical mode outside its measured size.

**Sim.** Android: second box only .9418 (still fails), first box only .9692 (passes), both .9746. iOS: .9688 to .9741.
**Reach.** Part 1, Android: also forms/select-appearance-none-vertical-lr and -rl (P .9602, about .01 above the line; the
leaves have no background, so no change is expected, but look at them), disclosure-styles, direction-upright, checkbox/radio (all fail).
Part 2: this document only.
**Cells.** Android .85. One iOS false pass becomes right. **Risk.** Low.
**Tests.** Width rule for a leaf with an inherited mode; reported size with side borders.

## 57.26b and 57.26c Soft hyphens, and text with only `<br>`, in vertical text (hyphens-vertical-001)

**Picture.** The reference shows "hyphen-" and "ation" in both boxes, at the right side. iOS breaks "hyphena-/tion" in box 1 and draws
box 2 horizontally. Android breaks "hyphenati/on" without a hyphen and draws one overflowing line in box 2.

**Cause, confirmed.** b: `SoftHyphenPolicy.admitsPreBreak` (`S/StyleEngine/typography/wrapping/`) refuses vertical runs. On
Compose the wrap width for `PreBreakPipeline.preBreak` is recorded only by the horizontal Text. c: a `<br>` child makes the text
"mixed", so the vertical leaf path is not used.
**Fix.** b: allow vertical runs and pass the wrap limit along the inline axis (the box height). c: fold a text whose only children are
line breaks into one text with newlines before the vertical check. Needs 57.10 as well for the right side.
**Reach.** One document, P .9685 iOS and P .9588 Android (within .01 of the line). 0 flips, 2 false passes. All three
parts are needed. **Verdict.** Take only when 57.10 is built and time is left. **Risk.** The Android cell can fall below the line half way.

## 57.26, the rest

direction-upright-001 and -002: inline-blocks one per row, page-wide boxes on Android, no cell backgrounds, no ruby, reversed
order. text-decoration-inset-orthogonal-block-001: words horizontal on iOS, no underlines on Android, one box 80 px off. Several
faults each. **Skip**; expect 0 flips. The inline line of 57.31 is the first step.

## 57.10 Short words stand at the wrong side of their box

**Picture.** Words in 70 px wide `vertical-rl` flex items stand at the left edge; the reference has them at the right.
**Cause, confirmed.** The rotated run reports only its ink size and the box puts it at the start:
`rotatedRunMeasurePolicy` (`C/core/renderer/VerticalRunIntrinsics.kt`), `VerticalRotatedRunLayout`
(`S/Renderer/VerticalRotatedRunLayout.swift`). Neither looks at the block start side.
**Fix.** For `*-rl` in a box with a declared width: report the offered width and place the run at the right. Intrinsic sizes stay.
**Sim.** The two flex tests (031, 032): iOS .9607 to .9977, Android .9609 to .9913.
**Reach.** 031, 032 and hyphens-vertical-001 (P .9685 / .9588, gets better). Not `ch-units-vrl-*`: those use the upright layout,
so change only the rotated one. 0 flips, 4 false passes. **Risk.** Low.
**Tests.** Placement for rl and lr with a bounded and an unbounded width.

## 57.22a Wrap limit for text in a vertical box (available-size)

**Picture.** iOS shows a red box and, 25 to 37 px lower, the green box that should cover it. Android shows only the red one.
Tests 001, 003, 005, 012, 013, 014, 017, 018. Tests 002 and 004 have the green box in the right place.
**Cause, confirmed.** `VerticalInlineAxis.orthogonalBudget` knows only a definite height or the page height. `max-height`,
the `min-height` floor and the scroller are not published.
**Fix (css-writing-modes-4 section 7.3.1).** Limit = the parent's definite height, or its max-height, with min-height as floor;
else the nearest scroller's fixed height or max-height. Never the max-height of a further ancestor that does not scroll (002, 004).
The values are in `ch`, so they must be resolved with the font. iOS also ignores `top: 1ch` and `padding: 1ch` here (the red box is
16 px too high).
**Reach.** These documents only. All pass today between .974 and .985; they can only be made honest. Up to 16 false passes, and only
together with 57.22b. **Verdict.** Take-part: it is real work for 0 flips.
**Web.** 003, 005, 013 and 014 show a red box too (P .983 to .988). Not traced; Chrome itself may fail these tests, since the web
capture is laid out by Chrome.
**available-size-011** (fails on both natives): the word alone gives .9503 iOS (at the line) and .9381 Android; the paragraph alone
.9853 / .9916; both 1.0. The paragraph wraps one word later than in the reference (a font width difference), so expect 0 flips.
The iOS word is one vertical column instead of four across.

## 57.22b Inherited text colour is not painted (new, all platforms)

**Picture.** Text that must be transparent, blue or pale green is black. Clear cases: absolute-tables-008 to -011 (black X on the
green square), color-mix-currentcolor-003 and -nested (black instead of pale green), anchor-center-safe (black instead of dark blue),
available-size-002 and -004 (black 0 on the green box).
**Cause, confirmed.** By design from the old fixture stage: when `Color` is only inherited, the leaf paints the default ink.
- Compose: `colorIsInheritedOnly` in `ComponentRenderer.kt:1822`, then `textColor = null` at 1847, then `defaultTextInk` = black.
- iOS: `colorIsInheritedOnly` at `ComponentRenderer.swift:396`, used at 4525, then `WPTCanvas.textInk`.
- Web: `PlaceholderContent` in `apps/web-harness/src/sdui/ComponentRenderer.tsx` about 1336: `#000000` when the leaf has no own
  colour. Tags such as `span` already inherit there.
**Fix.** In WPT capture mode only: paint the inherited colour; web uses `inherit`. The old stage must stay as it is, because its
baselines depend on it.
**Reach.** 29 documents have a text leaf or mixed text that inherits a colour other than black. Many are already right, because the
inline text path paints the inherited colour (scope-visited, nth-child-of-has).
**False passes made right: 18.**
- Web 10: available-size-002, -004; absolute-tables-008 to -011; color-mix-003 and -nested; anchor-center-safe;
  display-contents-fieldset-nested-legend.
- Natives 8: available-size-002 and -004 (4); absolute-tables-009 (2) and -010 Android; anchor-center-safe iOS.
Better but not right: the other tables on natives (137 px instead of 100 wide), text-decoration-style-multiple, has-visited,
and the natives of color-mix if they can not compute a mix with currentColor (not checked).
**Flips.** None. **Risk.** Low; every change goes towards the reference. Watch selectors/has-visited (iOS .9571,
Android .9579, both within .01): its link text turns from black to the parent's green or yellow-green while the reference has link
colours. anchor-center-safe Android .9534 is also within .01.
**Tests.** One leaf test per platform: inherited transparent, inherited colour, no colour, and the old stage unchanged.

## 57.30 Vertical tables

**Picture.** baseline-vertical: the reference has four green cells in one tall column. iOS has two side by side per table plus an extra
frame from the row's border. Android has the second cell outside the table and red showing. The three collapsed tests: the reference
has two orange cells on top of each other with thin blue cells beside them; the natives have them side by side with blue above.

**Cause, now traced.** iOS: `tableTrackPlan()` (`S/Renderer/ComponentRenderer.swift` about 3159) uses `.vertical` for the table and
`.horizontal` for a row, whatever the mode is. Android: `RenderTableContent` (`C/core/renderer/ComponentRenderer.kt:3218`) always
builds rows downwards with `TableApplier.TableRow` across. Neither reads WritingMode.

**57.30a, take.** Exchange the axes when the table's used mode is vertical: rows side by side (first row at the right for `*-rl`), cells
downwards (from the bottom for rtl). `border-spacing` keeps following inline and block. Do not take border and padding of a
`<tr>` into the layout in the separated model (CSS 2.1 section 17.6.1); Android already drops them, iOS does not. Limit
that second rule to vertical tables: 10 documents have rows with border or padding, 8 of them pass today.
Remove the demo grid lines in `TableApplier.TableCell` (COLLAPSE branch) for vertical tables: they are the grey hairlines on Android.
- Cells: baseline-vertical iOS .6, Android .5. A right picture is 1.0, there is no text in it. The Android cell width fault is not
  traced; that is the reason for .5.
- False passes: css-tables/height-distribution/td-different-subpixel-padding-in-same-row-vertical-rl (P .9638 iOS, P .9609 Android):
  today a wide box 118 x 28 where the reference has a tall one.
- Reach: 5 tables plus direction-upright-002 (fails). Effort medium. Risk low to medium: the .96 pair is about .011 above the line
  and must come out right, not half right.

**57.30b, not alone.** The three collapsed tests after the exchange only: sim .9227 and .9281, still failing. They
need unequal shared borders (57.35): the wider border wins and the thin cells stretch to 90 px. With both, a right
picture; I would give each of the 6 cells .4. **Skip unless 57.35 is taken.**

**Tests.** Track origins for rl, lr and rtl; a horizontal table must stay unchanged.

## 57.38 `writing-mode` on the `<html>` tag

**Picture.** The blue frame is 358 px wide, the reference closes it around the image (204 px). On web the orange frame is
stretched too; on natives it is 100 px high instead of 148.
**Cause, confirmed.** `propsForBodyRoot(rules)` (`tools/titan/extract-fixture.mjs:7014`, called at 11081) gets only the
stylesheet rules. `ROOT_INHERITED_TRIGGER_PROPS` (9835) has no `writing-mode`, so it would not reach the children either.
**Fix.** Merge the html tag's `style` as the last declaration of the html scope; add `writing-mode` to the list. The wire then has
the mode on the grid itself, and Compose `blockFlowWidth` already lets a box with its own mode hug its content. iOS: not checked.
**Sim** with a 204 px blue frame and the short orange frame left as it is: .9973 on both natives.
**Reach.** A style on `<html>` or `<body>`: only these 2 documents. The new list entry reaches 12 more documents
that set the mode by a rule. In 8 (css-contain/contain-body-w-m, contain-html-w-m) the child already has it. In 4
(dynamic-offset-vrl-001, -002, -rtl-001, -rtl-002, all pass at .9955 to 1.0) the children get it new; they are absolute with px
positions from the browser, so no change is expected. Check these 12 cells.
**Cells.** 0 flips, 6 false passes (web certain, natives likely). They sit at .9613 to .9623, about .012 above the line; if the
natives draw the grid wrong in the new mode they can fall. **Effort** small. Needs a new wire for these documents.
**Tests.** Extractor: html style merged after rules; the exact trigger list; a child with its own mode is not overwritten.

---

## Seen on the way

- forms/select-appearance-none-vertical-lr and -rl pass on both natives at .960, but draw all five options and no frame. The reference
  shows only "Option 1" in a frame.
- display-contents-fieldset-nested-legend natives fail at .945 because the frame of the fieldset is missing (item 57.36).
- currentcolor-003 web is marked failing by the review rule with a score near 1: it is red where it must be green. Not in this area.

## Suggested order inside this area

57.24a with 57.24b, then 57.31, then 57.48-flex, 57.26a, 57.30a, then the cheap honest ones 57.22b, 57.10, 57.38.
`ComponentRenderer` of both natives is touched by almost all of them; 57.24, 57.26a and 57.31 touch neighbouring lines.
