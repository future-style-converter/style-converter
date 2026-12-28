# Text beside a floated box: Android (Compose)

Repository: `<repo>`, branch `campaign/wave60`.
Short names: **R** = `runtimes/compose/src/main/java/com/styleconverter/runtime`, **CR** = `R/core/renderer/ComponentRenderer.kt`, **H** = `apps/android-harness/app/src/main/java/com/styleconverter/test/screenshot`.
Nothing was built or run. What was read in code is stated plainly; what I conclude or did not check is marked "not checked".

## 0. The answer in short

- No Android path knows a float when it breaks a line. Text goes through one function (`PlaceholderContent`, CR:7392) that ends in one `Text` with one width for all lines (CR:9135).
- Build one new block layout, the **float flow**. It measures the float first, then lays out each following child with the free band already known, and hands that band down through nested plain blocks. It is a `SubcomposeLayout`, so the band is known before a child is composed. Nothing is read back into state.
- A paragraph that gets a band cuts its text into **pieces**: the lines beside the float, then the lines below. Each piece is an ordinary call of `PlaceholderContent` with one width, so links, bold words, underlines, code boxes and the line-height rules keep working.
- Of the 100 scored documents with a `Float` property, 11 have any content behind an open float, and only one of those (`css-display/display-flow-root-list-item-001`) has a text line there. All 11 pass on Android now. The new path starts only where no older plan claims the container and text or a formatting context really stands behind a float.

```
 container (float flow)                     what each part gets
 +--------------------------------------+
 | paragraph before                     |   no band
 | +--------+ [bg of p2 runs under .....|   box: full width
 | | float  | line line line line       |   piece 1: x = 114, width = 244
 | |        | line line line line       |
 | +--------+ line line line line       |   last line that still touches the float
 | line line line line line line line   |   piece 2: x = 0, width = 358
 | [heading, border over full width]    |   band ended: null, old path
 +--------------------------------------+
```

## 1. How floats, clearance and block stacks are laid out today

### Block stack
| What | Where | Rule |
|---|---|---|
| A block box | CR:3432-3542 | a Compose `Column`: 3504 with a collapse plan, 3524 without |
| Margin collapse | CR:481-665 `blockCollapsePlanFor` | static, px only. **Any floated child drops the plan for the whole container** (CR:566-570), as do out-of-flow (559-562), `display:none` (544), inline-level (551) children, and auto, negative or unresolved relative margins (626-628) |
| Each child | CR:4209-4336 `renderBlockChild` | list item 4214, clearance 4232, collapsed margin 4238-4249, float without flow height 4324, shifted box 4328 |
| Positioned container | CR:4050-4179 | may become an overlay `Box` (`PositionedBoxStack`) |
| Children of `<body>` | `H/ScreenshotCaptureScreen.kt:2241-2297` | sibling roots, one `Spacer` per gap (2247, 2286), gaps folded in `H/UaBlockMargins.kt` |

So in an article with one float, paragraph margins add up instead of collapsing. This is a second visible fault on every page with a float, independent of line widths.

### Floats: every path
Loose text, the formatting-context path, rows and clearance run only in WPT capture mode (`LocalWptCaptureMode`, or `tableRulesActive` in the rewrite chain at CR:1143). The rewrite of floated `<body>` children is called by the test app, not by the runtime.

| Path | Where | Handles | Refuses |
|---|---|---|---|
| Loose text behind a float | CR:1185, `R/layout/FloatLooseText.kt:34-86` | puts it into anonymous blocks; a float in mid sentence goes to the top of the line (76) | any box with `pseudos` (36), columns, clamp, ellipsis |
| Float beside a formatting context | CR:4345-4370, `R/layout/FloatAvoidPlan.kt:45-141`, `FloatAvoidLayout` | childless px floats plus one last BFC root; also `FloatAvoidAutoBfc`, `FloatAvoidTextPair`, `FloatAvoidInlineTail`, `FloatClearedStack` | floats with content or margins, `overflow:hidden` with automatic width |
| Row of floats | CR:4378-4446, `blockFloatSegments` CR:6004-6043, `FloatRowPacking`, `FloatMixedRow`, `FloatDrop`, `FloatRowLayout` (floats measured without a width limit, line 65) | two or more floats next to each other | relative widths; everything after the row starts below it |
| One float alone | `renderBlockChild`; right side by `FloatSide.alignment`, CR:2511 | an ordinary block in the column | takes block height, which CSS forbids |
| Clearance | CR:3450-3459, `R/layout/FloatClearance.kt`, `FloatClearanceModel.kt`, `FloatClearanceChain.kt`, `ClearanceZeroFlow.kt` | static px scopes with one clearing box | text |
| Known px context | `R/layout/KnownFloatFlow.kt`, called from `R/layout/position/PagePlacement.kt:20` | real float flow for px-only boxes: placement 102, free room 143, `clear` 95, margins 67-93 | text, floats with children |
| Floated children of `<body>` | `R/layout/RootFloatForest.kt:52`, `RootFloatCarrier.kt`, `RootFloatOverhang.kt`; called at `H/ScreenshotCaptureScreen.kt:1573` | shapes A to E of its header | in-flow roots after a row start below it (header, line 32) |
| Floats in columns | `R/columns/MulticolFloatStrip*.kt` | strips of floats | text beside them |
| Floated table | `R/table/FloatedTableSize.kt` | tables of empty cells with px sizes | tables with text |

`KnownFloatFlow` already contains the right model. Its placement, room and collapse functions are the ones to reuse, with measured sizes in place of declared ones.

## 2. How text is measured and drawn

There is **one** funnel, `PlaceholderContent` (CR:7392-9199). Its callers: a leaf text CR:4693, leading text of a box with children CR:3931, a sentence with inline children folded into one string CR:4598, and the fallback that stacks each piece on its own line CR:4648.

| Text path | Where | One width per line possible? |
|---|---|---|
| System line breaking | `Text` CR:9135 | no: one width per `Text`. Yes if the text is cut into pieces |
| Our own breaks for words that do not fit | `PreBreakPipeline.preBreak` CR:8187, `GreedyLineBreaker.kt:306` | takes one `maxWidth`. Its width is saved into state in `onTextLayout` (CR:8095, 9169), a second pass. A piece knows its width beforehand, so it can skip that |
| Bold, links, code (styled spans) | CR:8336, 8362 | yes: spans are ranges and can be cut with the string |
| Inline boxes (`InlineTextContent`) | CR:8306 | yes, if a box is never cut; one taller than the line needs a line height that is not constant, so refuse at first |
| Underline, inline backgrounds, emphasis marks | CR:8414, 8510-8638, 9187-9197 | yes, if each piece has its own `TextLayoutResult` |
| Line height | `composedLineBoxSnap` CR:8749: height = `round(lines * lineHeight)` | yes, but see "rounding" below |
| List marker outside | `ListMarkerOutsideHang.Hang` CR:5316 | the item text is an ordinary text. The marker needs a shift: `place` already has `insetStartPx` |
| List marker inside | `Row` CR:5359, or prefix CR:4699 | the prefix form works; refuse the `Row` form |
| Justified | system; for our own breaks `BrokenRunJustify` CR:8274-8288 | needs care: Android does not stretch a paragraph's last line, so the last line of piece 1 stays short. Reuse `spaceGrowth` for that line |
| Right to left | layout direction CR:2535, `TextAlign.Start` | yes: a piece is placed by physical x and width |
| `hyphens:auto` | `DictionaryCuts` CR:8139 | later: the cut may fall inside a word |
| Vertical text, clamp, ellipsis, `pre-wrap`, hanging punctuation | 9025-9129, 8159, 8181 | refuse |

### The three ways to get lines of different widths
1. **`ParagraphStyle` / `TextIndent`**: only a start offset, no end offset, and every style forces a new paragraph. Not enough.
2. **`StaticLayout.Builder.setIndents(left[], right[])`** (API 23; our minimum is 24, `runtimes/compose/build.gradle.kts:29`): exact offsets per line, and one system paragraph, so justification stays right. But Compose does not expose it. We would have to convert the styled string ourselves, and there is no `TextLayoutResult`, so every painter in the table above would need a second version. The repository uses `StaticLayout.Builder` nowhere.
3. **Pieces with `TextMeasurer`** (chosen). Measure the rest of the text at the width that is free now, keep the lines that touch the band, cut at the end of the last one, go on below. One float gives two pieces; two floats of different height give three.

### The cut, in steps
Inside `PlaceholderContent`, once the styled string and style exist (after CR:8288) and a band is present:
1. `y` = top of the first line, `rest` = whole string, line height `lh` (declared; for `normal`, the measured pitch).
2. Free room for the strip from `y` to `y + lh`. If the first unbreakable word does not fit, move `y` to the next float bottom and repeat.
3. Measure `rest` at that width with the `TextMeasurer` that exists already (CR:8099). Keep lines while the room for their own strip is the same.
4. Cut at `getLineEnd` of the last kept line and drop the spaces around the cut.
5. Emit the piece: `PlaceholderContent` again with the sliced text, spans and boxes, **no band**, inside a box of that x and width. `text-indent` only for the first piece.
6. When no float is left below `y`, emit the rest at full width.

Calling the whole function per piece is better than cutting only the final `Text`: all painters count characters from the start of their own text, and each stays right without a change.

**Rounding.** Do not add up rounded piece heights. The piece that starts after `n` lines goes to `round(n * lh)`, and the total is `round(all lines * lh)`, the same as today for an uncut text (CR:8773). Otherwise a 24.8 px line can move the text below by 1 px.

**Same breaks twice.** The measured and the drawn piece must break equally. That holds for greedy breaking (`LineBreak.Simple`); `line-break: normal` maps to `LineBreak.Paragraph` (`R/typography/TypographyConfig.kt:278`), which balances over all lines. Force `Simple` with a band, or refuse.

## 3. How the band reaches the lines, in one pass

**What does not work**
- Position callbacks into state: a second frame, and forbidden by the task.
- A plain object that the parent fills before it measures each child: right on the first pass, but Compose skips measuring a child whose constraints did not change. When a float changes height later, the text would keep the old band.
- Snapshot state written during measuring: delivered in the next frame.

**What works: `SubcomposeLayout`.** A flow container, inside its own measure step:
1. composes and measures a float when it is reached, with the real container width (so 45 % works);
2. places it (section 4);
3. works out the next child's top, then composes that child with `LocalFloatBand` set to the floats **relative to the child's content box**, and measures it;
4. a nested plain block that receives a band is a flow container too, so it repeats step 3 for its children. This covers paragraphs two or more levels deeper;
5. once the running position is below the last float, it provides `null`, and the child takes exactly today's path.

If a float changes size later, Compose measures the container again, the band value differs, and only the children concerned are composed again.

**Shifting the band per level.** Each level subtracts its own margin, border and padding (left and top) from the rectangles. The place is the provider block CR:2366-2440, where `LocalContainingBlock` (2389) is published. The values come from the resolved style; percentages use the container width the flow knows. The band must be set to `null` for the content of floats, absolute boxes, flex, grid, table, inline-block, multicol and every other formatting context.

**A float that hangs out of a nested block** (an `<img>` floated inside a short `<p>`, very common in blogs) must also reach the *next* sibling of that block. Compose has a channel for this: a custom `AlignmentLine`. The nested flow reports the bottom and inner edge of its open floats as alignment lines; padding layers add their offset on the way up, and the parent reads them right after measuring. This is part of the measure result, not state. One left and one right float need four lines. Not checked on a device: whether each modifier in our style chain passes them on.

**Cost and danger.** `SubcomposeLayout` throws when a parent asks for its intrinsic size, and that kills the app. Askers today: `FlexIntrinsicLayout.kt:92,178`, `FlexAutoLineStretch.kt:54`, `GridRenderer.kt:927`, `TableSpanLayout.kt:81`, `InlineFlowLayout.kt:156`, `ObjectFitApplier.kt:288` and others; only some are guarded by `IntrinsicChannel.probe` (`R/layout/IntrinsicChannel.kt:79`). Two measures, both needed:
- wrap the flow in a layout modifier that answers the four intrinsic questions itself (widest child, sum of heights) and never asks inside;
- refuse the new path inside flex items, grid items, table cells and shrink-to-fit boxes in version 1. An ancestor flag (a CompositionLocal, set where those contexts begin) decides it.

**Paint order.** Compose paints siblings in order, so a paragraph's background would cover the float before it. Place floats with `zIndex` 1 and later positioned children above that (Appendix E: block backgrounds, then floats, then inline content, then positioned boxes). Text drawn under the float's layer does no harm, as it never overlaps the float.

## 4. Where things start, and margins

Rules used, by section of CSS 2.1 (in my words):

| Section | Rule | Effect here |
|---|---|---|
| 9.5 | the float is out of flow; block boxes after it are laid out as if it were absent | backgrounds and heading borders keep full width, under the float |
| 9.5 | line boxes next to the float's **margin box** are shortened | room counts from the outer edge with margin |
| 9.5 | if a shortened line is too small for any content, it moves down | step 2 of the cut |
| 9.5 | a table, a block-level replaced element, or a new formatting context must not overlap the float's margin box; it may go below | `overflow:hidden` is narrowed as a whole, or drops |
| 9.5.1, rules 1-9 | stay in the container; next to or below earlier floats; not above an earlier float or line; as high, then as far to its side, as possible | `KnownFloatFlow.float` (102-126) |
| 9.5.2 | clearance puts the border edge at the float's outer bottom, unless the box is below it already | the top margin is swallowed, not added |
| 8.3.1 | margins of a float collapse with nothing; blocks before and after it collapse as if it were not there | the collapse plan must skip floats instead of giving up |
| 10.6.3, 10.6.7 | an automatic height ignores floats, except in a formatting context root | plain block: no height; root: at least the float's bottom |
| 9.2.1.1 | text beside block children goes into anonymous blocks | already done by `FloatLooseText` |

**Where a float starts.** At the bottom border edge of the previous sibling plus that sibling's bottom margin; then its own top margin inside its margin box. The next paragraph starts at `max(previous bottom margin, own top margin)`, as if no float were there. So a float and the paragraph after it can have different tops:
- news page: the figure has 4 px top margin and stands 4 px below the paragraph's top;
- blog page: the pull quote also has 4 px;
- a paragraph with a 16 px top margin after one with a 0 px bottom margin starts 16 px *below* the float's top.

**The hard case** is a float that is the first thing in its parent while the next paragraph's top margin collapses through the parent. The parent then moves down, and the float with it. No page of the goal set needs it; measure it (section 6), and refuse it if the answer is not simple.

**Drop cap in numbers** (from the page's document): line height 16 x 1.65 = 26.4 px; the letter's margin box is 3.456 + 48.953 = 52.41 px high. Two lines end at 52.8 px, so exactly two lines are short and the third is full. The start of line 2 is above 52.41, the start of line 3 is below. A comparison with rounded heights could go wrong here; keep fractions.

**Sizes.** Compose gives whole pixels. For "does it fit" use the declared or percentage width in fractions where there is one, and the measured width otherwise. The club page has columns of 32 % and 68 %: both together must count as fitting.

## 5. The scored documents

Scripts: `design/corpus.py` and `design/corpus2.py` next to this file. They read the 1435 documents of `tools/titan/runs/wave59-final` and walk each formatting context.

- 100 documents contain a `Float` property. In 11 of these it never makes a float in flow (value `none`, or the box is absolute).
- In **89** nothing in flow stands behind an open float except line breaks, clearing boxes and empty boxes.
- **11** have a formatting context, an inline-block or a text behind an open float:

| Document | Behind the float | Android now (SSIM) |
|---|---|---|
| CSS2 floats-clear/adjoining-float-nested-forced-clearance-002 | empty BFC | 0.9984 |
| CSS2 floats-clear/adjoining-float-nested-forced-clearance-003 | empty inline-block | 0.9981 |
| CSS2 floats-clear/floats-bfc-003 | empty BFC | 0.9981 |
| css-break/block-in-inline-011 | empty BFC | 0.9981 |
| css-contain/contain-content-001 | BFC with text | 0.9977 |
| css-contain/contain-inline-size-bfc-floats-001 and -002 | empty BFC | 0.9973, 0.9974 |
| css-display/display-flow-root-001 | two BFCs with text, one empty | 0.9999 |
| css-display/display-flow-root-002 | empty BFC | 1 |
| **css-display/display-flow-root-list-item-001** | **text, twice** | 0.9963 |
| css-writing-modes/float-vlr-014 | inline-block with text | 0.9981 |

Two of the 100 score below 0.95 on Android (`css-writing-modes/direction-upright-001` 0.83 and `-002` 0.58). Both are about upright text; floats will not repair them. So this work gains **no** scored cell; its value is in real pages.

**About the one with text.** Its text stands in a `display: flow-root list-item` box. That is a formatting context, so it must be narrowed as a whole or left alone. The script counted it as text because the keyword is `FLOW_ROOT_LIST_ITEM`. The new code must ask `FlowRoot.isDeclared` (`R/layout/FlowRoot.kt:18`), which knows both keywords, or it will break this passing test.

**How to keep passing ones the same**
1. Order of claims: clearance plan, `FloatAvoidPlan`, `FloatClearedStack`, column strips and `RootFloatForest` shapes A to E come first, unchanged. The float flow asks last.
2. It claims a container only if a float is followed, before clearance, by a text line in the same formatting context, or by a formatting context **with text**. Empty boxes never trigger it. By the table, three documents can then be asked at all (contain-content-001, display-flow-root-001, display-flow-root-list-item-001; float-vlr-014 has an inline-block, refused). Which older plan owns each of the three was not checked.
3. A container without a claim does not get the new layout, not even as a pass-through. `LocalFloatBand` is `null` there, and `PlaceholderContent` with `null` runs the same code as today.
4. The changes to shared code are three: the `pseudos` test in `FloatLooseText.kt:36`, a new shape in `RootFloatForest`, and the band check in `PlaceholderContent`. For each, a unit test over all 1435 documents that lists which ones it changes (expected: none, or named).
5. Then draw the 100 documents before and after and compare the pictures byte for byte.
6. The capture-mode gate: the older paths run only in WPT capture. For a real product the float flow should run always; the dark-stage fixtures with a float need a look first. Suggested: capture mode in this wave, the gate lifted as its own change.

**Free test material:** bucket A of `tools/titan/wpt-buckets.json` holds 58 `CSS2/floats` and 9 more `CSS2/floats-clear` tests that the scored run does not contain (new-fc-beside-float*, floats-wrap-bfc*, float-nowrap-*, floats-line-wrap-shifted-001, floats-placement-*). They fit this work better than the scored ones.

## 6. The smallest first version

### What to build
| # | Part | Where | Needed by |
|---|---|---|---|
| 1 | `FloatFlowPlan`: pure decision, claims or refuses with a named reason | new, `R/layout/` | all |
| 2 | `FloatBand` and placement: float rectangles in fractions, room for a strip, float placement, clear, fit test. Lift from `KnownFloatFlow` | new, pure, unit-tested | all |
| 3 | `FloatFlowLayout`: the `SubcomposeLayout`, own margin collapse without floats, `clear`, zIndex, own intrinsic answers | new; called in CR before 4378 | all |
| 4 | Band per level | CR:2366-2440 | lists, nested blocks |
| 5 | Text pieces | `PlaceholderContent` after CR:8288, geometry in a new pure file | all but comment-thread |
| 6 | BFC, table, flex, grid beside a float: measured at the remaining width, else below the float | in part 3 | comment-thread, encyclopedia (contents box) |
| 7 | Clearfix (`::after` with `clear:both`) and BFC containers grow to the float's bottom | in part 3 | club, comments, press release |
| 8 | `FloatLooseText` accepts `pseudos` without `content` (these pages carry only `box-sizing` there) | `FloatLooseText.kt:36` | drop cap |
| 9 | All roots of a page with such a float go into one synthetic block, whose flow does all the margins | `RootFloatForest`, new shape | encyclopedia |
| 10 | Marker shift for list items beside a left float | `ListMarkerOutsideHang.place`, `insetStartPx` | lists |

Part 9 takes **all** roots, not only those from the float on: the root stack folds margins between neighbours itself (`H/ScreenshotCaptureScreen.kt:2247`), and a synthetic block in the middle would hide the margins of its first and last child. Refuse it when the page has lifted or absolute roots, since the root stack does extra work for those (2204-2239).

### The example pages
| Page | Needs | After version 1 |
|---|---|---|
| news-article | 1-5, `clear` on a heading with `em` margins | right |
| recipe | 1-5, a link in the paragraph, `clear` on a flex list | right |
| blog | 1-5, 8; inline code boxes in cut text. Its blocks have fixed px heights from Chrome, so only line widths change | right |
| encyclopedia | 1-6, 9; table of measured size, `clear:right` | right |
| comment-thread | 1-3, 6, 7, nested three levels | right |
| club-homepage | 1-5, 7; relative widths, a flow inside a float | right |
| press-release | 7 only; no text runs beside a float | should not change except the header's height; compare |

Suggested order, each step visible on a page: parts 1-3 and 5 (recipe, news), 8 (blog), 6 and 7 (comments, club), 9 (encyclopedia), 4 and 10 throughout with a list fixture of their own.

### What version 1 refuses (keeps today's picture, with a logged reason)
- vertical writing modes; multicol; line clamp, ellipsis, `pre`, `pre-wrap`, `break-spaces`;
- `text-align: justify` and `hyphens: auto` with a band. Both occur on `magazine-feature`, which is not in the goal set. Justify is the first thing to add;
- text with an inline box higher than the line, raised or lowered words, emphasis marks;
- a flow inside flex or grid items, table cells, shrink-to-fit boxes, and overlay containers;
- `shape-outside`, negative margins on floats, more than one open float per side hanging out of a nested block;
- a float in the middle of a sentence that would not fit on its line (today's rule, up to the line top, stays).

### What to measure in Chrome first
Each as a small page with fixed px sizes, reading line boxes with `Range.getClientRects()`:
1. A line whose top is above and whose bottom is below the float's bottom; then with 0.4 px, 0.02 px and 0 px of overlap. Expected: short for any overlap, equal edges do not count.
2. Is it the line box (line height) or the glyph box that counts? Try line height 0.85 and 2.
3. Tops of float and next paragraph with previous bottom margin / own top margin of 16/16, 0/16, 16/0, 8/20.
4. The hard case: float first in its parent, next paragraph with a top margin, parent without padding; and the same directly in `<body>`.
5. A word wider than the free room: the line drops to the float's bottom. Does the paragraph's box stay where it was?
6. BFC beside a float: automatic width with its own left margin of 0, 10 and 30 px (does the margin overlap the float?); a declared width that fits, or misses by 1 px; an automatic width with an unbreakable word that is too wide.
7. A table with automatic width in the same places (contents box, infobox).
8. `clear` on a box with a 20 px top margin, float bottom 10 px and 30 px below.
9. The marker of a list item beside a left float: does it hang left of the shortened line, over the float, or at the item's edge? And where is the marker when only the item's second line is short?
10. Float after text in the same paragraph, fitting and not fitting.
11. Justified text: is the last short line stretched? Expected yes.
12. Two columns of 32 % and 68 %, and three of 33.33 %, in 358 px.
13. Drop cap: letter box 52.41 px beside 26.4 px lines (two short lines), and the same with 53 px (three).
14. Right to left with a left and with a right float.

### Risks, largest first
1. An intrinsic question that reaches the new layout stops the app. Needs the modifier with its own answers, the ancestor refusal, and a test that asks all four questions.
2. The style chain of a nested block may drop the alignment lines, so a hanging float is lost for the next sibling. Check on a device with one page before relying on it; the fallback is to refuse hanging floats.
3. Margins. The flow must take them from the same function as today (`R/spacing/UaBlockEdgeContext.kt:42`), including `em` values, which arrive without px (news heading) and are resolved in `UaBlockMarginFontBasis.kt:232`. A second set of margin rules would drift.
4. Compose with Inter or a system face breaks lines a little differently from Chrome. Beside a float a one-word difference moves everything below. Check pages by line count first, by picture second.
