# Text beside a floated box: iPhone (SwiftUI)

Design study for BACKLOG 60.26. Read-only: nothing in the repository was changed, built or run.
Base: `campaign/wave60` at `1737cfa72`.

Paths starting with `Renderer/` or `StyleEngine/` are under
`<repo>/runtimes/swiftui/Sources/StyleConverterRuntime/`.
`CR` is `Renderer/ComponentRenderer.swift`.

Kinds of evidence:
- **[code]** read in the source.
- **[picture]** seen in the captures in `w60/pg0-ios/cap/`, next to Chrome's in `w60/trees/pages/tools/wpt/refs/`. Another job made both.
- **[data]** counted in JSON.
- **[proposal]** not built, not tried.

## 0. Answer in short

1. Today no line of text knows about a float. Text next to a float starts below it. [code, picture]
2. **Proposal:** compute the whole block formatting context (BFC) before the views are built, with a pure function. Hand
   out the result by component id through the environment, as `floatClearancePlan` already does. No layout is read back.
3. **Text:** a paragraph beside a float becomes 2 or 3 ordinary labels stacked without a gap, one per free width. Our own
   line breaker finds the cut, and each label uses today's drawing code unchanged.
4. **TextKit exclusion paths are out:** captures use `ImageRenderer`, which does not draw UIKit text views.
5. **Two things must be fixed first**, or the pages stay wrong whatever the float code does:
   - An inline `strong` or link that carries `box-sizing: border-box` is not folded into its sentence.
   - Boxes that carry empty `::before` / `::after` entries are refused by most float code.
6. **Tests:** of the 100 scored documents with `Float`, I expect none to take the new path if it runs only after today's
   plans have declined. This must be proved with a before/after capture.

## 1. How floats, clearance and block stacks are laid out today

**Everything here except `FloatSide` needs `wptCaptureMode`.** An app that does not set it gets a plain stack.

### 1.1 Order of the branches in `flowContainer` (CR 1722 ff)

| Order | Path | Where | What it does |
|---|---|---|---|
| 1 | columns | CR ~2050-2229, `StyleEngine/columns/MulticolFloatStrip*.swift` | own float strip per column |
| 2 | vertical writing | before CR 2303 | separate layouts, out of scope |
| 3 | `FloatAvoidLayout` | CR 2310-2319, gate CR 3737; `Renderer/FloatAvoidLayout.swift`, `StyleEngine/layout/FloatAvoidPlan.swift` | px floats, then ONE last BFC beside them |
| 4 | `FloatBlockLayout` | CR 2320-2349, segments CR 3743-3778; `Renderer/FloatBlockLayout.swift` | rows of floats; every other child stacked below |
| 5 | `InlineAtomBlockLayout` | CR 2350-2364 | inline-block lines |
| 6 | plain `VStack` | CR ~2400-2426 | all other block content |

- A **lone right float** gets `.frame(maxWidth: .infinity, alignment: ...)` (CR 1676-1682, `StyleEngine/layout/FloatSide.swift`).
- A **lone left float** is an ordinary stacked child. That is the `news`, `recipe` and `comment-thread` fault. [picture]

### 1.2 Rewrites and plans around those branches

| Path | Where | Limits that matter here |
|---|---|---|
| `FloatLooseText` | `StyleEngine/layout/FloatLooseText.swift:28`, called at CR 1044 | puts the box's own text in blocks `id#float-text{n}` below the row; needs `pseudos == nil` (line 30) |
| `FloatClearance` | `StyleEngine/layout/FloatClearance.swift`, `FloatClearanceModel.swift:94`, `ClearanceZeroFlow.swift:56`; CR 2445-2461 | one clearing box, px only, no pseudos. **Its id-keyed environment plan is the pattern to copy** |
| `KnownFloatContext` / `KnownFloatFlow` | `StyleEngine/layout/KnownFloatContext.swift:24`, `KnownFloatFlow.swift:44-140` | a complete block layout with floats, clearance, held margins and `room()`. Refuses text, paints absolute boxes. **Nearest skeleton for the new solver** |
| Row packing | `StyleEngine/layout/FloatRowPacking.swift`, `FloatMixedRow.swift`, `FloatDrop.swift` | runs of two or more floats |
| BFC helpers | `StyleEngine/layout/FloatAvoidAutoBfc.swift`, `FloatAvoidTextPair.swift`, `FloatAvoidInlineTail.swift`, `FloatClearedStack.swift` | auto width only for a declared flow-root. `overflow: hidden` is not accepted, which is why `comment-thread` fails |
| Page level | `StyleEngine/layout/RootFloatForest.swift:50`, `RootFloatCarrier.swift`, `RootFloatOverhang.swift`; called from `apps/ios-harness/StyleConverterTest/Screenshot/CaptureCanvas.swift:393` | fixed shapes A-E; none is "float, then text" |
| Clearfix | `StyleEngine/content/PseudoTextFold.swift` | `::after` on a box with children is only logged, so a clearfix has no effect |

### 1.3 Margins

- `StyleEngine/spacing/MarginCollapsePlanner.swift:151` gives up on a container with any floated child.
- Then the children's own margins **add up** instead of collapsing. The capture log says so for `recipe`, `blog`, `club`,
  `comment-thread` and `press-release` ("floated child - legacy sum spacing applies").
- `news` gives up earlier, at the page level, because of the article's `auto` side margins.
- A planned margin reaches a child through `marginCollapseOverride` (CR 5015-5030). This is the channel to reuse.

### 1.4 What the example pages show today [picture]

| Page | iPhone today, compared with Chrome |
|---|---|
| news | figure on its own row, text below at full width; `nine to two` and the link on lines of their own |
| encyclopedia | infobox stands left, not right, on its own row; its table cells run outside the box; inline words stacked |
| blog | "W" on its own row; the paragraph has a baked height, so its end runs over the next paragraph; text after the quote starts below it |
| recipe | the 130 px picture row is a gap, text below |
| press-release | header is right already apart from the picture (see 1.5); nothing flows beside a float |
| club | the two outer columns stand where Chrome puts them; the picture in the news box has its own row |
| comment-thread | every comment stands below its avatar, at the full width |

### 1.5 Two faults of that capture run, not of floats

- **No picture was delivered.** The log has "declined image ... no file at .../stage/images/...", so images of automatic
  height collapsed to zero. Deliver the pictures before judging this work: the planner needs their sizes.
- Several line breaks differ from Chrome because another font is used (`news`, `encyclopedia`). Float lines cannot match
  Chrome where the font does not.

## 2. How text is measured and drawn

### 2.1 The paths

| Path | Where | Free width and start per line? |
|---|---|---|
| **`PlaceholderLabel`**, nearly all text | CR 5781-6660 | **Yes, by slicing (2.3).** Lines are broken beforehand by `GreedyLineBreaker` and joined with a line break |
| Folded inline members (`b`, `a`, `span`, `br`, `sup`) | `InlineRunFlow.fold`, called at CR 4158, drawn at CR 4239 | yes: same label, with spans, decorations and boxes cut along |
| Unfolded inline members | `InlineRunPlan`, CR 3904 | **no**: every piece is its own block |
| Text left to the system (`nowrap`, `pre`, words our breaker refuses) | CR 6085-6117, `SoftHyphenPolicy.admitsPreBreak` (`SoftHyphenPolicy.swift:155`) | no: one width only |
| Tight lines (line height below the font height) | `TightLineStack`, CR 6466 | yes, through the slice; one view per line already |
| Justified | `StyleEngine/typography/wrapping/JustifiedLines.swift:42` | yes: `maxWidth` is per call; the last line of a slice needs `lastLines = true` |
| Several labels for one text | `StyleEngine/columns/MulticolTextColumns.swift`, CR 3456 | **existing precedent** for a sliced paragraph |
| List markers | `markerPlacement`, CR 5531 ff; `ListMarkerOutsideHang.swift`, `OwnOutsideMarker.swift` | marker hangs outside the first line; see 6.2 |
| Right to left | environment layout direction | leading/trailing swap by themselves; left/right offsets need `physicalPadding` (`PhysicalInsets.swift:46`). Step 2 |
| Vertical | CR 6443 and others | no |

### 2.2 Facts the design relies on [code]

- The break width is known **when the view is built**, from the document (`textWrapWidth`, CR 3367; used at CR 6093), not
  from layout. So the line count is known before layout too.
- In capture mode a label's height is pinned to lines x line height (`LineBoxMetrics.swift:171`), plus growth for raised
  spans. **So the height of a text can be computed exactly before layout.** Outside capture mode it is not pinned.
- `GreedyLineBreaker.fold/open/split` (`GreedyLineBreaker.swift:334, 403, 440`) take one `maxWidth`. The index of the
  current line is always `out.count`, so a function of the line index is a small change.
- `text-indent` is a leading padding on **all** lines (CR 6659), a known fault. With slices only the first one gets it.

### 2.3 How one paragraph gets lines of different widths [proposal]

1. The solver walks the lines with the per-line form of the breaker. It returns *bands*, for example
   `[(start 164, width 162, lines 7), (start 0, width 326, rest)]`.
2. The text is cut at the word where each band ends. Greedy breaking looks only backwards, so a slice breaks into the
   same lines as the whole text did.
3. Draw a `VStack(alignment: .leading, spacing: 0)` with one `PlaceholderLabel` per band. Each has its own `wrapWidth`,
   start padding and `frame(width:)`.
4. Spans, underlines and inline boxes are cut to the slice. `TextRanges.swift` (`taken`) and `ClampSlice.swift` already do this.
5. Centre, right and justify work inside each band's own frame.

### 2.4 Rejected

| Idea | Why not |
|---|---|
| TextKit exclusion paths | `ImageRenderer` (`apps/ios-harness/.../ScreenshotManager.swift:106`) does not draw UIKit views; it would also lose the fold, justify and decoration code |
| SwiftUI `TextRenderer` | needs iOS 17 (from memory); the harness targets 16.0 |
| One view per word | loses kerning, costs many views |
| Drawing all text in a `Canvas` | rewrites every text feature |
| A mutable float list shared during SwiftUI layout | SwiftUI caches sizes per proposal and may ask in any order |
| Preference or `@State` round trip | second pass; the task forbids it |

## 3. How a float reaches lines two levels deeper

**[proposal]** A pure planner, here called `FloatTextFlow`, called once at the box that opens the BFC.

```
BFC root (view build time)
  tree as it will be drawn -> FloatTextFlow.solve -> Plan { id: Box }
  -> environment(\.floatTextPlan, plan) -> any depth -> each child reads plan[its id]
```

The solver is `KnownFloatFlow` with three additions:

| Addition | Taken from |
|---|---|
| a text measurer (closure giving line count and height) | `StyleEngine/table/TableCellExtents.swift` with the closure at CR 3572: it already walks a subtree, inherits text properties and measures with a throwaway label |
| block heights from text, padding, border | `LineBoxMetrics.pinnedBoxHeight` |
| float heights: picture by ratio, text blocks, table rows | `DocumentImageRegistry.resolve` (`DocumentImageRegistry.swift:241`), `TableFittedColumns.widths` |

Floats are kept in the coordinates of the BFC. A paragraph two levels deeper asks `room(y, lineHeight)` in the same
coordinates and subtracts its own left edge. Depth costs nothing extra.

**What the plan holds per id**

| Box | Entry | Existing hook |
|---|---|---|
| float | zero height in the flow, offset from its slot, drawn above later backgrounds | `ClearanceZeroFlow.swift:56`, `.zIndex` |
| paragraph | its bands | new: slices in the label path |
| BFC beside a float | shift and used width | `wptBlockFlowFillWidth`, `containingBlockWidth` (CR 4964-4973) |
| every child | used top and bottom margin | `marginCollapseOverride` (CR 5015) |
| box that must enclose floats | extra space at the bottom | new, a bottom padding |

**Backgrounds come out right without extra work.** A block's box keeps its full width and runs under the float; only its
lines are shortened. The float must be painted later (CSS 2.1 Appendix E: floats after block backgrounds).

**Heights that are not known**
- While no float is active, an unknown height is harmless: the solver starts a new origin after that box.
- While a float is active, the solver refuses the whole BFC and logs the reason once. Today's drawing stays.

**The planner must see the tree that is drawn.** CR ~925-1046 rewrites components first (pseudo text, `display: contents`,
loose text). The solver calls the same pure rewrites, and refuses where another one applies.

**Safety net:** a small `Layout` around each float logs once when its real height differs from the planned one by more than 1 px. It changes nothing.

## 4. Where the paragraph starts, and margins

| Rule used | CSS 2.1 |
|---|---|
| A float's margin box stands at the current position of the flow, not higher than earlier floats | 9.5.1 (rules 4-6) |
| It is as high as possible, then as far to its side as possible (rules 8, 9); it moves down if it does not fit (rules 2, 3, 7) | 9.5.1 |
| Margins of a float never collapse, not even with its children | 8.3.1 |
| Following blocks are placed as if the float did not exist; only line boxes next to it are shortened | 9.5 |
| A line that does not fit its first word moves down until it fits or no float is left | 9.5 |
| A table, a replaced block or a box that opens a new BFC does not overlap the float's margin box; it may be narrower or go below | 9.5 |
| `clear` puts the border top at or below the float's bottom edge; clearance stops the collapse | 9.5.2, 8.3.1 |
| Floats count for the height only of a box that opens a BFC | 10.6.3, 10.6.7 |
| Text beside a block child stands in anonymous blocks | 9.2.1.1 |

Consequences for the solver:

1. **The paragraph's box starts where it would without the float**, so its first line can stand higher or lower than the float's top.
   In `news` the figure has 4 px of top margin and the first line starts beside it, slightly higher. [picture]
2. **Sibling margins collapse through the float.** The margin above the float and the top margin of the next paragraph are
   one group. With `held` = 14 and a paragraph margin of 0 the result is 14. Today they are added (1.3).
3. **The open case** is a next paragraph with a larger top margin than the held one: is the float at the held margin or at
   the collapsed one? `KnownFloatFlow.swift:53` places a float only when every held margin is 0, so it avoids the question. It must be measured (6.4, M1).
4. A line `[y, y + lineHeight)` is short when it overlaps `[float top, float bottom)` including the float's margins.
   `news`: 7 short lines, then "round by road." at full width. [picture]
5. `clear` with a top margin: the `h2` in `news` has `clear: both` and is already past the float, so its margin collapses as usual.

## 5. Which scored tests would change

Counts from `tools/titan/runs/wave59-final/sections/*/per-test-ir/*.json`: [data]

- 100 documents contain `Float`; 89 have a box that really floats.
- 98 of the 100 score 0.95 or more on iPhone today. The two below are `direction-upright-001` (0.816) and `-002` (0.577), both vertical text.
- **8 have any text after a float:**

| Document | iPhone score | Takes the new path? |
|---|---:|---|
| `css-contain/contain-content-001` | 0.9987 | no: `FloatAvoidTextPair` claims it first |
| `css-display/display-flow-root-001` | 1.0000 | no: `FloatAvoidAutoBfc.swift:29` claims its float + flow-root pair first |
| `css-display/display-flow-root-list-item-001` | 0.9977 | no: same arm |
| `css-lists/counter-list-item` | 0.9910 | no: the texts stand inside three floats in a row, nothing beside them |
| `css-values/ch-unit-001` | 0.9992 | no: only floats and absolute boxes follow |
| `css-writing-modes/direction-upright-001`, `-002` | 0.816, 0.577 | no: vertical, refused |
| `css-writing-modes/float-vlr-014` | 0.9990 | no: vertical, refused |

- Six more have a BFC after floats and all score 0.998 or more: `floats-bfc-003`, `contain-inline-size-bfc-floats-001` / `-002`,
  `display-flow-root-001` / `-002`, `adjoining-float-nested-forced-clearance-002`.

**Rules that keep passing tests the same**

1. Ask today's plans first: page shapes A-E, `KnownFloatContext`, `clearanceScopePlan` (own or inherited), `floatAvoidShape`. The new solver runs only
   when all are nil.
2. After solving, use the result only if a visible line or an auto-width BFC **really overlaps** a float. Otherwise drop
   the plan, and the tree is drawn exactly as today. This also covers the 81 documents with no text after a float.
3. Proof: capture all 100 before and after; every picture must be byte-identical, or be looked at and explained.

**The two prerequisites are safe for the tests by count** [data]
- `box-sizing: border-box` on an unfloated inline member of a mixed line: **0** scored documents.
- Boxes whose pseudos have no `content`: 2 scored documents, none with a float. Capture those two as well.

**Consequence:** this work gains no WPT result. Its value shows on ordinary pages only.

## 6. Smallest first version

### 6.1 Steps, one commit each

| # | Step | Makes right |
|---|---|---|
| 0a | `box-sizing` never matters on an inline member. Today `border-box` is refused: `InertInitialValue.swift:35` knows only `CONTENT_BOX`, then `InlineSpanRing.swift:405` refuses | sentences with bold words and links in news, blog, recipe, encyclopedia, comment-thread |
| 0b | A pseudo without `content` does not exist (CSS 2.1 12.2: `normal` generates nothing). Drop it once, at decode or at the top of the renderer, not in 30 gates | opens the float paths for pages with a `*::before, *::after` reset |
| 0c | Widen `FloatAvoidAutoBfc` (`FloatAvoidPlan.swift:57`): accept `overflow` other than visible as the BFC, and an `img` float with margins and px width. Three more refusals must open for this page: `BoxSizing` (`FloatAvoidPlan.swift:219`), the `img` tag, and the article's own clearfix `::after` (`FloatAvoidPlan.swift:179`); with the clearfix the article must be at least as tall as the avatar | comment-thread at all depths, **without the solver** |
| 1 | Solver + bands: floats with a px or percentage width (a picture, or blocks of text and pictures), paragraphs, headings, plain boxes, `clear` | recipe, news, the pull quote in blog |
| 2 | Float among the box's own text (through `FloatLooseText`'s anonymous blocks) | drop cap in blog |
| 3 | Floated picture with padding and border, clearfix height | picture in club |
| 4 | BFC beside a float inside the solver, `display: table` that fits | the general case; contents box in encyclopedia |
| 5 | Page-level shape "float, then its following siblings" in `RootFloatForest`, plus table heights | encyclopedia |

- Steps 0a, 0b and 0c are small, useful alone and should be shipped first. 0c shares its arm with two passing tests
  (`display-flow-root-001`, `-list-item-001`): the widened gate must only add boxes, not change the width formula.
- Step 5 is the largest risk: it needs the table's height before layout, and that table is drawn wrongly today for its
  own reasons (1.4). If it slips, the other six pages do not depend on it.
- `press-release` needs none of this; only its picture must be delivered.

### 6.2 Lists

- The box of a list beside a **right** float is untouched and its lines are shortened. Version 1 takes it.
- Beside a **left** float the marker hangs outside the first line's start. Chrome's placement must be measured (M6).
  Version 1 refuses a list with visible markers there.

### 6.3 Refused in version 1, each logged once by name

- vertical writing; right to left (step after version 1: mirror the bands, then test)
- columns; flex or grid beside an active float unless its height is declared
- `nowrap`, `pre`, `line-clamp`, `text-overflow`; text with members the fold refuses; a cut inside a hyphenated word
- `shape-outside`; transforms or positioning on a box involved; negative margins
- an unknown height while a float is active, including a picture that was not delivered
- everything outside `wptCaptureMode`. **Real apps therefore do not get it yet.** Heights are pinned only under capture;
  lifting that is a separate decision for all float paths together.

### 6.4 To measure from Chrome before step 1

| # | Question | Section |
|---|---|---|
| M1 | float's top when the next paragraph's top margin is larger than, equal to, or smaller than the held margin | 9.5.1, 8.3.1 |
| M2 | same, float as first child of a parent whose top margin collapses through | 8.3.1 |
| M3 | a line that only touches the float's bottom; one that overlaps it by 1/64 px and by 1 px | 9.5 |
| M4 | first word wider than the gap: how far down, and what the paragraph's height is | 9.5 |
| M5 | BFC with a width that does not fit; BFC taller than the float; auto width with a wide word | 9.5 |
| M6 | outside and inside markers beside a left float | 9.5, 12.5 |
| M7 | `clear: both` with a top margin: float below, level with, and above the box | 9.5.2 |
| M8 | centre, right, justify and `text-indent` in short lines | 9.5, 16.1, 16.2 |
| M9 | padded box with a background: do its lines measure from its padding edge | 9.5 |
| M10 | `display: table` beside a float: is its preferred width used, or the gap | 9.5, 17.5.2 |

For each: one small page, line tops and widths read with `getClientRects`. The Android twin should use the same numbers as test pins.

### 6.5 Tests to add

- Solver: pure tests with a fake measurer (10 px per letter), one per M row. No simulator needed.
- Breaker: constant widths must give the same result as today for the existing cases.
- Slices: joined slices equal the original text, and span ranges cover the same letters.
- Pages: the 7 examples with pictures delivered, compared by eye. A matching score alone does not prove placement.

## 7. Not verified

- Nothing in sections 3 and 6 was built. "Bands re-break the same" follows from the code of the greedy fold, not from a run.
- Section 5's last column comes from reading documents and gates, not from a run. The before/after capture decides.
- Rule numbers in section 4 are from my knowledge of CSS 2.1; I did not open the spec during this study.
- `TextRenderer`'s minimum iOS version is from memory.
- I did not measure the cost of solving a long page. Text is measured once in the solver and again when drawn; a cache
  keyed by text, font and width would remove the second time.
