# Text that flows around floats: one design for iPhone and Android

Two builders follow this file, one per platform, at the same time, each in a copy of the tree of their own.
Names, rules, numbers and refusals are the same on both. Only the last layer, the one that talks to SwiftUI or Compose, differs.

Nothing was built, run or changed in the repository. Marks used below:
**[code]** read in the code at `1737cfa72`; **[picture]** read from pixels of a Chrome reference picture;
**[count]** counted by a script over the 1435 documents of `wave59-final`; **[memory]** a CSS rule or a behaviour of Chrome that I know but did not measure.
All **[memory]** rules must be settled by step S0 before the step that uses them is committed.

Short names for paths:

| short | path |
|---|---|
| `I/` | `runtimes/swiftui/Sources/StyleConverterRuntime/` |
| `A/` | `runtimes/compose/src/main/java/com/styleconverter/runtime/` |
| iOS CR | `I/Renderer/ComponentRenderer.swift` |
| Android CR | `A/core/renderer/ComponentRenderer.kt` |
| iOS tests | `runtimes/swiftui/Tests/StyleConverterRuntimeTests/` |
| Android tests | `runtimes/compose/src/test/java/com/styleconverter/runtime/` |

Words used below:

| word | meaning |
|---|---|
| float | a box with `float: left` or `right`. It leaves the stack, moves to a side, and the lines beside it get shorter. |
| margin box | a box with its margins added. Lines keep away from the margin box, not from the border. |
| band | the list of float margin boxes that are open at some height. It answers: how much room does a line here have? |
| host | the block whose children are laid out by the new code. |
| formatting context (BFC) | a box that keeps outside floats out (`overflow: hidden`, `display: flow-root`, table, flex). It stands beside a float as a whole, its lines do not wrap around it. |
| piece | a run of neighbouring lines of one paragraph that have the same room. |
| held margin | the bottom margin of the last block, not yet spent. |
| open top | the host has no top padding and no top border and is not a BFC, so its first child's margin comes out through it. |

---

## 1. The answer in short

1. A small calculator without any view code (`FloatFlowWalk`) walks the children of a host from top to bottom. It places floats, blocks and formatting contexts, and tells every paragraph its band. It is the same code on both platforms, checked by the same numbers from one shared JSON file.
2. A paragraph beside a float is cut into pieces at line ends. Each piece is an ordinary label of today's text code with one width. Links, bold words and underlines keep working because the label is the old one.
3. iPhone runs the calculator while the views are built, because a SwiftUI view cannot be rebuilt during layout. Android runs it in a `SubcomposeLayout`, because a text style exists there only once the text is composed.
4. Two small repairs come first and help every page: a bold word with `box-sizing: border-box` breaks its sentence, and `::before`/`::after` rules without `content` switch float code off.
5. A child that cannot be shortened goes **below** the floats. That is close to today's picture, and nothing overlaps.
6. I expect no scored cell to be gained or lost. 0 of 1435 documents have content the new code claims **[count]**. The value is on real pages: recipe, news, blog, comments, shopping cart.

---

## 2. Decisions where the studies differ or are wrong

| question | iPhone study | Android study | decision and reason |
|---|---|---|---|
| Static plan or measured layout? | plan while building views | measure, then compose the next child | Both, behind one calculator. iOS CR has no way to rebuild a view during layout, and Android knows a text style only inside `PlaceholderContent` (Android CR 7392). The rules live in the calculator, so they cannot drift apart. |
| "One pass, no state read back" on Android | - | claimed | **Not true today.** The height snap of a text reads the `layoutResult` of the previous frame (Android CR about 8749-8800), so a text reaches its height in frame 2 **[code]**. Beside a float, the height must come from the known line count: `round(lines × line height)`. No second frame. |
| Bold words on their own line | step 0a, iPhone only | not mentioned | **Both platforms.** `InertInitialValue` has the same table in both languages with only `BoxSizing → CONTENT_BOX`, and `InlineSpanRing` refuses the rest (`InlineSpanRing.swift:233, 405`; `InlineSpanRing.kt:261`) **[code]**. The Android capture of the recipe page shows it too. |
| `::before`/`::after` without `content` | drop them in float code | clearfix only | **Drop once, for all code, when the tree is composed.** About 50 files per platform ask `pseudos == null`; one fix in each float file would leave the others wrong. Not in the wire reader: the wire must keep every value it reads. |
| Documents with such pseudos | 2 | - | **1** **[count]**: `css-anchor-position/anchor-function-chain-pseudo-elements`, no float. |
| Scored documents with text behind a float | 8 | 11 with content, 1 with text | Both counts are loose. Counted over sibling lists: text in a plain block 0, own text of the host 0, formatting contexts with content 3, all three claimed by older code today, and one vertical document, refused **[count]**. New claims: **none**. |
| Justified text | possible | refuse | Refuse on both. The last line of a piece is not the last line of the paragraph and would have to be stretched; neither label can do that today. |
| Right to left | refuse | works | Refuse on both. The same refusal is worth more than a one-sided feature. |
| Lists beside a float | right float only | in part 10 | Left out on both. Where a marker stands beside a left float is not measured. |
| Comment thread | widen the older `FloatAvoidAutoBfc` | in the new flow | In the new flow. The older arm carries scored tests and keeps its exact gate. |
| Float directly in `<body>` | give it its next siblings | put all roots in one block | Left out of this wave. When it is built: all roots, because the text beside a tall infobox reaches past the next sibling. |
| Club page, 32 % + 68 % columns | - | "must count as fitting" | **They do not fit.** Both columns have padding outside their width. The right column stands below the left one in the Chrome picture **[picture]**. |
| Float hanging out of its host | extends to the parent | report upward with alignment lines | Left out. The host always encloses its floats (rule R6). |
| Example pages with a float | not counted | not counted | **9** pages have a float **[count]**. Both studies missed `shopping-cart`: its price is a right float **without a width**. It is in this design. `magazine-feature` is mentioned only by the Android study; it is justified text and stays refused. |

---

## 3. What the code does today (checked, both platforms)

- No line of text knows about a float. A lone left float is an ordinary stacked child. Rows of floats go to `FloatBlockLayout` / `FloatRowLayout`. Narrow px shapes go to `FloatAvoidPlan`. All of it needs the capture flag **[code]**.
- One floated child switches off margin collapsing for the whole container: `MarginCollapsePlanner.swift` about line 151, Android CR 566-570 **[code]**.
- `FloatLooseText` (`.swift:28`, `.kt:34`) already turns loose text of a host into blocks `id#float-text{n}` behind the floats. So **after it has run, text beside a float is always a block of its own**. The new code builds on this and does not change it **[code]**.
- `KnownFloatFlow` (twins in `layout/`) already holds most of the right rules: a list of rectangles, room at a height, held margins, clearance. It refuses text, and refuses a float while a margin is held. It stays as it is; the new `FloatBand` takes over its way of counting **[code]**.
- `GreedyLineBreaker` exists on both platforms and returns the lines of a text for a width. iPhone knows the lines before layout (`lines(at:clamp:)`, iOS CR 6845). Android has a path that draws lines that were broken before: `PreBreakPipeline.Result(lines.joinToString("\n"), true)`, the `ownLines` arm in `PlaceholderContent` **[code]**.
- A subtree walk with a closure that measures text exists on iPhone: `TableCellExtents.swift`, closure built at iOS CR 3572 **[code]**.
- `SubcomposeLayout` throws when a parent asks for its intrinsic size; `A/layout/IntrinsicChannel.kt` explains it **[code]**.
- `PositionedPseudo.generates` (both twins: `.swift:39`, `.kt:42`) already answers "is there a box at all?" for a `::before` **[code]**.

---

## 4. What a user of the library sees

**No new public name.** The CSS is the interface. A host that draws pages under the existing flag gets the feature:

```html
<div style="overflow:hidden;width:300px">
  <div style="float:left;width:60px;height:30px;background:blue"></div>
  <div style="float:right;width:60px;height:30px;background:red"></div>
  Loose text that is long enough to need a second line and a third.
</div>
```

iPhone, existing API:

```swift
ComponentHost(component: IRComposer.compose(document.components)[0])
    .environment(\.wptCaptureMode, true)
```

Android, existing API:

```kotlin
CompositionLocalProvider(LocalWptCaptureMode provides true) {
    ComponentRenderer.RenderComponent(SlotComposer.compose(document).first())
}
```

The gate stays the capture flag. The page view of this wave (`page-ios.md`, `page-android.md`) plans to set this flag for real apps, so they get floats through it. This design must not add a second flag. If the page view decides for another name, only the one line in `FloatFlowPlan.claim` changes.

---

## 5. Shared names

Same names in both languages. Swift in `I/StyleEngine/layout/`, Kotlin in `A/layout/`. Everything is internal. Target: at most 200 lines per file.

| file | holds | view code? |
|---|---|---|
| `FloatBand` | rectangles, room, placing, clearance | no |
| `FloatFlowMargins` | px edges of a component; margin chain through nested blocks | no |
| `FloatFlowPlan` | the claim: component → items, or a reason for refusing | no |
| `FloatFlowWalk` | the calculator | no |
| `FloatTextPieces` | cuts a text into pieces | no |
| `FloatFlowLayout` | adapter: SwiftUI `Layout` / Compose `SubcomposeLayout` | yes |
| `PseudoWithoutBox` (in `content/`) | step S2 | no |

Kotlin form; Swift has the same members, `Double` everywhere:

```kotlin
internal enum class FloatEdge { LEFT, RIGHT }

/** Margin boxes of floats in px, seen from the content corner of one block. A value: equal bands are equal. */
internal data class FloatBand(val width: Double, val rects: List<Rect> = emptyList()) {
    data class Rect(val edge: FloatEdge, val x0: Double, val y0: Double, val x1: Double, val y1: Double)
    data class Room(val left: Double, val right: Double)          // x of the first and last free px
    fun beside(y: Double, h: Double): List<Rect>                   // R4
    fun room(y: Double, h: Double): Room
    fun bottom(): Double?                                          // null without floats
    fun clearLine(clear: ClearValue): Double?                      // R3
    fun placed(edge: FloatEdge, w: Double, h: Double, top: Double): Rect   // R2
    fun plus(rect: Rect): FloatBand
    fun inside(left: Double, top: Double, right: Double): FloatBand        // R8: seen from a child
    companion object { const val SLACK_PX = 1.0 / 64 }
}

internal sealed interface FloatItem {                              // one child of the host, in order
    val id: String; val margins: Edges; val clear: ClearValue
    data class Float(..., val edge: FloatEdge) : FloatItem
    data class Block(...) : FloatItem                              // plain block: gets the band
    data class Box(..., val widthPx: Double?) : FloatItem          // BFC or replaced box; null = takes the gap
    data class Below(..., val reason: String) : FloatItem          // R10: cannot be shortened
}

internal object FloatFlowPlan {
    data class Plan(val hostId: String, val items: List<FloatItem>, val topIsOpen: Boolean)
    sealed interface Answer { data class Claimed(val plan: Plan) : Answer; data class Refused(val reason: String?) : Answer }
    fun claim(host: IRComponent, inherited: List<IRProperty>, scope: Scope): Answer   // reason null = no float business here
}

internal object FloatFlowWalk {
    data class Placed(val id: String, val x: Double, val y: Double, val width: Double, val height: Double, val band: FloatBand?)
    data class Result(val placed: List<Placed>, val height: Double)
    /** measure: item, width offered, band seen from the item's content corner → border-box size. */
    fun walk(plan: FloatFlowPlan.Plan, width: Double, band: FloatBand,
             measure: (FloatItem, Double?, FloatBand?) -> Size): Result
}

internal object FloatTextPieces {
    data class Piece(val start: Int, val end: Int, val x: Double, val y: Double, val width: Double, val lines: List<String>)
    data class Cut(val pieces: List<Piece>, val height: Double)
    fun cut(text: String, lineHeight: Double, band: FloatBand, lines: (String, Double) -> List<String>): Cut?
}
```

`Scope` carries what a component cannot see alone: capture flag on, vertical or right-to-left context, "blocked ancestor" (see 7.2).
`start`/`end` are offsets into the text as it is drawn; spans and decorations are cut with the existing range helpers (`TextRanges`; `InlineSpanRing.alignment`, `.swift:688`, `.kt:722`). In Swift use `Int` offsets of UTF-16 units, so both platforms give the same numbers.

Names that reach through the view tree:

| purpose | iPhone | Android |
|---|---|---|
| plans and bands for descendants, by component id | environment `floatFlowPlan: FloatFlowSolved?` | not needed |
| the band of the block being drawn now | read from `floatFlowPlan` by id | `LocalFloatBand` |
| an ancestor that asks for intrinsic sizes | environment `floatFlowBlocked` | `LocalFloatFlowBlocked` |

An example of the calculator, which is also the first unit test:

```kotlin
val plan = Plan("d", listOf(Float("a", 60×30, LEFT), Float("b", 60×30, RIGHT), Block("t")), topIsOpen = false)
FloatFlowWalk.walk(plan, 300.0, FloatBand(300.0)) { item, width, band -> ... }
// a: x 0 y 0    b: x 240 y 0    t: x 0 y 0 width 300, band = both rectangles
```

---

## 6. The rules

All numbers in CSS px, fractions kept. `collapse(m…)` = largest positive margin (negative margins are refused, 7.1).

**R1. Held margin** (CSS 2.1 §8.3.1). After a block its bottom margin is held. Floats neither add to it nor use it up.

**R2. Where a float goes** (§9.5.1). Its margin box starts at the lowest of:
the bottom of the last block + the held margin; the top of every earlier float; its own clear line.
If it does not fit there (`free room + 1/64 < its width`), go to the next float bottom and try again. It stands at the left or right end of the room. Its own margins never collapse.
The **next** paragraph's top margin does not move the float, except by R7.

**R3. Where the next block goes.** `y = bottom of last block + collapse(held, own top margin)`, as if the floats were not there. With `clear`: the larger of that and the bottom of the cleared floats.

**R4. How long a line is** (§9.5). A line that covers `[y, y + line height)` is beside a float when the two overlap by more than 1/64 px:
`float.top < y + h − 1/64` and `float.bottom > y + 1/64`. Equal edges do not count.
One float px is enough to shorten the whole line. Lines with the same room form one piece.
- Lines are broken by `GreedyLineBreaker` on both platforms, with the width of the piece; the words after a piece are broken again for the next width.
- If the first word is wider than the room and a float is beside, the text continues at the next float bottom. The gap counts into the height of the paragraph.
- Line `n` starts at `n × line height`, never at a sum of rounded heights. Android rounds only when it places: `round(n × line height × density)`; total height `round(all lines × line height × density)`. iPhone keeps fractions.
- A line's height is the CSS line height, not the height of the letters.

**R5. A formatting context or a replaced box beside a float** (§9.5). Look at the room at its top.
Width `auto`: it takes the room if that is at least 1 px (same constant as `FloatAvoidAutoBfc.MIN_GAP_PX`). Declared width: it must fit, otherwise it goes to the next float bottom and tries again.
`x` = the larger of its own left margin and the float's edge: its margin may lie under the float.

**R6. The height of the host** = the larger of the bottom of the flow (last block + held margin, as today) and the bottom of the lowest float. Correct for formatting contexts and for the "clearfix" (`::after { clear: both }`). For other hosts Chrome would let the float hang out; we log `float-hangs-out` and enclose it. Nothing ever overlaps.

**R7. A float as first child.** In a host with an open top the first block's margin comes out through the host and the float goes with it, so float and paragraph stay level: floats before the first block start at that block's top margin. In a host with a closed top they start at 0. The margin planners keep refusing such containers (`floated child`), so the margin stays inside our host. For root boxes nothing changes.

**R8. Blocks inside blocks.** A plain block child gets the band moved by its own offset: left by margin + border + padding, up by its y + border + padding. Its background and border keep the **full** width and run under the float; only the lines get shorter. If it holds blocks itself and a float is open beside it, the same calculator lays them out. Margins chain through open tops and bottoms.

**R9. Sizes of a float.** Declared px sizes first, with fractions; then `%` of the host's content width; then the picture's ratio with the declared width; then text. A float **without a width** (the shopping cart price) that holds only text takes its one-line width, at most the host's width. Border and padding are added outside unless `box-sizing` is `border-box`.

**R10. A child that cannot be shortened goes below the floats**, as if it had `clear: both`, and the reason is logged once. The rest of the host still flows.

**R11. Painting order** (Appendix E). Floats are drawn above the backgrounds of later blocks: `zIndex(1)` on the float in the adapter.

---

## 7. What is refused

### 7.1 The host is claimed only if

- the capture flag is on;
- it is a plain block: no `Display` declared, or `BLOCK`, or `FLOW_ROOT`; or a list item without a visible marker (shopping cart, comments); position `STATIC`;
- one of its own children floats in flow (after `FloatLooseText`), and behind the float, before any clearance, stands a line of text or a formatting context **with content**. Empty boxes never cause a claim;
- no older plan takes it. Order of asking: clearance scope, `FloatAvoidPlan` and its arms, `KnownFloatContext`, column strips, `RootFloatForest`, **then this one**, then plain float rows. It wins over plain float rows only when text or content follows.

Otherwise today's drawing stays. Reasons, spelled the same on both platforms and logged once per host (`PropertyTracker.logOnce`, key `float-flow:<reason>:<id>`):

`vertical`, `rtl`, `columns`, `positioned-host`, `marker-host`, `blocked-ancestor`, `unknown-width` (host), `unknown-float-size` (table or flex content, picture not delivered, float with blocks but no width), `negative-margin`, `auto-margin`, `shape-outside`, `transform`, `absolute-child`, `pseudo-content` (a `::before`/`::after` that draws something; an empty clearfix is accepted and draws nothing).

### 7.2 Blocked ancestor

Set by: flex and grid items, table cells, inline-block, floats without a width, every box that shrinks to its content. Reason: these ask for intrinsic sizes, and the Compose adapter cannot answer well. The iPhone could; it refuses too, so that both draw the same.

### 7.3 The child goes below the floats (R10)

`white-space` other than `normal`; `text-align: justify`; `hyphens: auto` or a soft hyphen in the text; line clamp or ellipsis; `text-indent` other than 0; boxes inside the line (`inline-block`, `code` with padding, pictures); raised or lowered words; a sentence the inline fold refuses; lists with visible markers.
Also the next text block after a formatting context that stands beside a float (reason `after-box`), because its top depends on a measured height.
On iPhone also a child of unknown height while a float is open (`unknown-height`). Android can measure it, but **drops it as well**, by the same static test. Heights before the first float do not matter: everything is counted from there.

---

## 8. Worked numbers

These go into the shared file `fixtures/float-flow/vectors.json`, read by both suites. Tolerance 0.01 for numbers, 1 px in pictures. I ran the rules of section 6 in a small script and got exactly these results; the script is `<scratch>/tmp/fd/walk.py`.

### Example A: recipe page, float on the right

Host content width 298 (390 − 32 − 24 − 36). Line height 22.5 (15 × 1.5).

| item | input | y | x | size |
|---|---|---:|---:|---|
| `h1` | 2 lines × 31.2, margin-bottom 8 | 0 | 0 | 298 × 62.4 |
| photo | right, 130 × 130, margins 0 0 8 12 | 70.4 | 156 | margin box 142 × 138, bottom 208.4 |
| paragraph | 7 lines, margin-bottom 12 | 70.4 | 0 | 298 × 157.5 |
| list | `clear: both`, margin-top 0 | 239.9 | 0 | |

| line | top | beside the float (bottom 208.4)? | width |
|---:|---:|---|---:|
| 1 | 70.4 | yes | 156 |
| 2 | 92.9 | yes | 156 |
| 3 | 115.4 | yes | 156 |
| 4 | 137.9 | yes | 156 |
| 5 | 160.4 | yes | 156 |
| 6 | 182.9 | yes | 156 |
| 7 | 205.4 | yes, by 3 px | 156 |
| 8 | 227.9 | no | 298 |

One piece: `x 0, y 0, width 156, 7 lines`, height 157.5. The list is not pushed: 227.9 + 12 = 239.9 is already below 208.4.
Checked in Chrome's picture **[picture]**: 7 lines of ink; the photo covers rows 120-249 and columns 214-343 of the page; the list starts at row 290. The content of the host starts at page y 50, so 50 + 70.4 = 120.4 and 50 + 239.9 = 289.9.

### Example B: blog page, line height 26.4 (16 × 1.65), width 318

**Pull quote** on the right, 143.094 × 132.688, margins 4 0 12 16: margin box 159.094 × 148.688.
The block before ends at `B` and has margin-bottom 20. Float and paragraph both start at `B + 20`; the float's border at `B + 24`.

| lines | tops from `B + 20` | width |
|---|---|---:|
| 1-6 | 0 · 26.4 · 52.8 · 79.2 · 105.6 · 132 | 158.906 |
| 7-8 | 158.4 · 184.8 | 318 |

Two pieces: `y 0, width 158.906, 6 lines` and `y 158.4, width 318, 2 lines`. Height 211.2. The next heading (margin-top 31.2, held 20) starts 31.2 below, at `B + 262.4`.
**[picture]** 8 lines of ink; the quote's green border starts at column 211, and 52 + 158.906 = 210.9.

**First letter** on the left, 56.2031 × 48.9531, margin-top 3.456, margin-right 5.76: margin box 61.963 × 52.409.

| line | top | beside? | x | width |
|---:|---:|---|---:|---:|
| 1 | 0 | yes | 61.963 | 256.037 |
| 2 | 26.4 | yes | 61.963 | 256.037 |
| 3 | 52.8 | no, 52.8 > 52.409 | 0 | 318 |

Rounding the float up to 53 would make line 3 short. This is why fractions stay.

### Small vectors, 10 px per letter, line height 20

| name | input | result |
|---|---|---|
| two floats | width 300, floats 60 × 30 left and right, `Loose text that is long enough to need a second line and a third` | piece x 60 y 0 width 180: `Loose text that is` / `long enough to`; piece x 0 y 40 width 300: `need a second line and a third`; height 60 |
| edge touches | width 200, right float 70 × **40**, `one two three four five six seven eight nine ten` | 2 short lines (width 130), then `seven eight nine ten` at 40; height 60 |
| edge overlaps | same, float 70 × **40.4** | 3 short lines, then `nine ten` at 60; height 80 |
| long first word | width 200, left float 80 × 50, `incomprehensible words follow` | starts at 50, full width, 2 lines; height 90 |
| does not fit | width 200, left 120 × 30, right 100 × 30, box 150 wide | floats at y 0 and y 30; box at y 60 |

Margins (block 20 px high, then a left float, then a block):

| margin-bottom / margin-top | float at | next block at |
|---|---:|---:|
| 16 / 16 | 36 | 36 |
| 0 / 16 | 20 | 36 |
| 16 / 0 | 36 | 36 |
| 8 / 20 | 28 | 40 |

| case | float | block |
|---|---:|---:|
| float first, next block margin-top 16, **open** top | 16 | 16 |
| same, **closed** top | 0 | 16 |
| `clear: both`, margin-top 20, float bottom 60, block before ends at 30 | | 60 |
| same, block before ends at 45 | | 65 |

Comment thread: float 40 × 40 with margin-right 10 in 330; comment body with `overflow: hidden` at x 50, width 280. A body 21 px high still gives a host 40 px high.
News page: float 163.96 × 155.953 on the left, line height 24.8 → 7 short lines, the 8th full; Chrome shows the same **[picture]**.

---

## 9. Where it plugs in

### 9.1 iPhone

| what | where |
|---|---|
| ask `FloatFlowPlan.claim`, then solve | `flowContainer`, iOS CR, after the float-avoid branch (2303-2319) and before `FloatBlockLayout` (2320-2349) |
| text measuring closure | a throwaway label as at iOS CR 3572; lines from `lines(at:clamp:)` (6845). **That call ignores bold spans; use the measurer of `extents()` (6863, `FaceMarks` + `lineMeasurer`)**, otherwise bold sentences break in the wrong place |
| publish | environment `floatFlowPlan`, always written, so a nested tree never sees an old one. Pattern: `ClearanceZeroFlow.swift` |
| draw the pieces | the leaf label and the folded sentence (iOS CR 4158-4300): a `ZStack(alignment: .topLeading)` of labels with offsets, inside the padding and background of the paragraph. Pattern for one text as several labels: `MulticolTextColumns` |
| place children | `FloatFlowLayout: Layout`. It walks again with the real heights. If a child differs from the plan by more than 1 px while a float is open, log `float-flow:drift` once |
| child width | `wptBlockFlowFillWidth` (4958) and `containingBlockWidth` (4964) get the gap for a `Box`, the full width for a `Block` |
| child margins | `marginCollapseOverride` (5015): 0 / 0 for claimed children, the walk owns them |

A `UITextView` with exclusion paths is not possible: captures go through `ImageRenderer`, which does not draw UIKit text views.

### 9.2 Android

| what | where |
|---|---|
| claim | block loop, Android CR 3432-3542, before the Column (3504 / 3524), after `FloatAvoid` (4345-4370), before float rows (4378-4446) |
| adapter | `FloatFlowLayout`: for each item in order compose it (slot key = component id) with `LocalFloatBand provides item.band`, measure, continue the walk |
| pieces | inside `PlaceholderContent` (7392), after the style is known: `FloatTextPieces.cut` with `GreedyLineBreaker.lines`, then one `PlaceholderContent` call per piece with its lines through the `ownLines` arm (soft wrap off) and `LocalFloatBand provides null` |
| height | fixed by the line count, not by `composedLineBoxSnap` |
| every other child | `LocalFloatBand provides null` at each component, so a band never leaks to grandchildren |
| child margins | the walk owns them; tell `renderBlockChild` (4209-4336) to add none, through the collapse override it already takes |

**Largest danger: the crash.** `SubcomposeLayout` throws when asked for an intrinsic size. Three guards, all required:
1. wrap it in a layout modifier that answers the four questions itself (min/max width: the host's declared or offered width; min/max height: last measured height or 0) and does not pass them on;
2. refuse under `LocalFloatFlowBlocked`;
3. a device test that asks all four questions and puts a claimed host in a flex row, a grid cell and a table cell.

---

## 10. Steps

Each step is one commit per platform and leaves the tree working. Steps S1-S3 do not depend on each other.

| step | content | pages it helps | proof that nothing else moves |
|---|---|---|---|
| **S0** | Coordinator, once, before S4: measure Chrome (section 11) and write `fixtures/float-flow/vectors.json`. Where Chrome disagrees with section 6, the rule changes here first, then in both builds | | no code |
| **S1** | `BoxSizing: BORDER_BOX` on an inline member no longer refuses the sentence. In `InertInitialValue` (`.swift:35` and `.kt`) allow a set of keywords for `BoxSizing`. An inline box takes no width, so the property does nothing there. The table is read by 8 files per platform (`InlineSpanRing`, `MemberBox`, `MemberChain`, `MemberSideSpace`, `InertMemberSubtree`, `LineStrut`, `InlineRunFold`/`InlineRunFlow`). **Go through each**: where the element may have a width (an `inline-block`), border-box still means something and must still count | all pages with `* { box-sizing: border-box }` | 10 scored documents have a border-box inline element, **0** of them inside a mixed sentence **[count]**; capture these 10 |
| **S2** | `PseudoWithoutBox.dropped(component)`: remove `before`/`after` entries for which `PositionedPseudo.generates` is false; no entries left → `pseudos = null`. Never touch `marker`. Called first in `IRComposer.compose` (`I/Models/IRComposer.swift:40`) and in `SlotComposer.compose` (`SlotComposer.kt:37`), before the "no slots" shortcut. Return the same object when nothing changes | same pages | 1 document **[count]**, capture it; the wire readers stay as they are, so the conformance tests do too |
| **S3** | The five files without view code, with the shared vectors as tests. Not called from anywhere | | no caller, so no pixel can change |
| **S4** | Claim, adapter, pieces: a float with a block of text behind it, one level | recipe, news, pull quote, item 60.26 | census + captures (section 12) |
| **S5** | Host with its own text (the anonymous blocks of `FloatLooseText`); first letter | blog | same |
| **S6** | Formatting context beside a float; clearfix as host end; float without a width | comments, shopping cart, club, press release | same; the three scored documents with such a box stay with their older arm |
| **S7** | Plain blocks inside blocks, two levels | bodies of real articles | same |

If time runs out, stop after any step: S4 alone gives the most visible gain.
Both builders run S3 against the **same** file. A number that passes on one platform and fails on the other is a bug in the code, never a reason to edit the file; only the coordinator edits it.

### Tests to add

| step | test (same name on both) |
|---|---|
| S1 | `InertInitialValue`: `BORDER_BOX` is inert; a member with it stays in the sentence; an inline-block with it is still refused |
| S2 | `PseudoWithoutBox`: `{box-sizing}` alone dropped; `content: ""` kept; `none`/`normal` dropped; `marker` kept; unchanged tree returns the same object |
| S3 | `FloatFlowVectors`: every vector |
| S4 | `FloatFlowPlan`: each refusal reason of 7.1 and each drop of 7.3 by name; order against the older plans; **census over 1435 documents: the list of claims is empty**; the nine example pages: which host is claimed |
| S4 | raster or device test for example A: top of the paragraph, width of line 1, top of the list, 1 px |
| S4 | Android only: the four intrinsic questions; height right in the first frame |
| S5 | example B, both parts |
| S6 | comment body 21 and 120.5 px high; price without a width |
| S7 | paragraph in a padded block beside a float: background full width, lines short |

---

## 11. To measure in Chrome first (S0)

One small page each, fixed px sizes, lines read with `Range.getClientRects()`.

| | question | expected by section 6 | needed by |
|---|---|---|---|
| M1 | margins 16/16, 0/16, 16/0, 8/20 around a float | table in section 8 | S4 |
| M2 | float first, next paragraph with margin-top; open and closed top | 16 and 0 | S4 |
| M3 | overlap of line and float bottom by 1, 0.4, 1/64 and 0 px | short, short, unsure, full | S4 |
| M4 | first word wider than the room | text at the float's bottom, box stays | S4 |
| M5 | line height 0.85 and 2: does the line box count or the letters | the line box | S4 |
| M6 | `clear: both` with margin-top 20, float bottom above and below | 65 and 60 | S4 |
| M7 | first letter 52.41 and 53 px high beside 26.4 px lines | 2 and 3 short lines | S5 |
| M8 | formatting context: auto width with margin-left 0, 10, 30; declared width that fits and misses by 1 px; wide word | R5 | S6 |
| M9 | padded block with a background beside a float | background full, lines short | S7 |
| M10 | markers, justify, right to left, tables beside a float | only recorded, for a later wave | - |

---

## 12. Risk for the results that pass today

Web 1396 of 1422, iPhone 1387 of 1411, Android 1375 of 1411.

- **Web 1396:** no web file, no converter file and no wire shape changes. The browser already does all this. No run is needed beyond the normal gate.
- **iPhone 1387 and Android 1375:** the new branch only runs after a claim, and the claim list over the scored documents must be **empty**. A test in both suites holds this, over the corpus named in `tools/titan/corpus-run-of-record.txt` (it reads all 1435 documents; the reader exists: `CorpusRun.kt`, `CorpusRun.swift`). A document that turns up there is a reason to stop and look, not to extend the list.
- **After S4, S5, S6, S7:** capture the 100 documents that contain `Float`, plus the S2 document, before and after. All pictures must be **identical byte by byte**. If one differs, the step is not committed until the picture was looked at and the reason is written down.
- **After S1 and S2:** the 10 and 1 documents above, same rule. S1 and S2 reach more code than floats, so the full gate at the end of the wave must see them.
- **At the end:** the normal closing gate over all sections, once, not per step. Heavy jobs one at a time.

Expected gain in scored cells: **zero**. The plan of the wave must say so. Judge the work by the nine ordinary pages: first the number of lines in each paragraph against Chrome, then the picture.
Free test material outside the scored run: 58 tests of `css/CSS2/floats` in bucket A **[count]** and further ones in `floats-clear`. Feed some by hand after S4.

Risks, largest first:

1. **Compose crash on an intrinsic question.** Guards in 9.2.
2. **Lines break one word earlier or later than in Chrome**, because the native font differs a little. Beside a float this moves everything below. Not a fault of this work; compare line counts first and note the font.
3. **Two plans claim one host.** Fixed order in 7.1, one test per older plan.
4. **iPhone plan and real layout disagree** (`float-flow:drift`). Then a line may be short by mistake next to the float's end; it never overlaps by more than the drift.
5. **Cost.** The text is broken twice per piece. Only claimed hosts pay it.
6. **The iPhone captures of the example pages had no pictures delivered**, so pictures of automatic height had height 0. Deliver them before judging S4 on news and club.

---

## 13. Existing tests that hold old behaviour

| test | today | what to do |
|---|---|---|
| `InertInitialValueTests.swift`, `InertInitialValueTest.kt` | `CONTENT_BOX` is inert; nothing says that `BORDER_BOX` refuses | **add** the case. If another test of `InlineSpanRing` expects `member-prop:BoxSizing`, change it: the initial value of a property and a value without effect on an inline box are different questions, and the browser keeps the sentence |
| `FloatLooseTextTests.testTextBehindTwoFloatsStandsBelowTheirRow`, Android `text behind two floats stands below their one row` | checks the rewrite: floats first, then a block of text. The Android one also checks `blockFloatSegments` | the asserts stay true. **Rename** the tests to "stands behind their row": with S5 the text is drawn beside the floats, and the old name states the fault of backlog item 60.26 |
| `BlockCollapsePlanForTest` S10 (`.kt:309`), `MarginCollapseTests.testS10_floatedChildBails` (`.swift:486`) | a floated child gives no margin plan | **leave.** The new flow counts margins itself; root boxes still depend on this answer |
| `FloatAvoidPlanTest.kt` census "exactly the six carriers" (about 215-255) and its twin | six scored documents use the older plan | **leave.** A change here means the order in 7.1 is wrong |
| `KnownFloatContextTests` and twin, `FloatRowPackingTests`, `FloatMixedRowTests` | older plans | **leave** |

No other test needs to change. If a builder finds one, the change goes into the commit of the step with one sentence why.

---

## 14. Left out of this wave

| what | why |
|---|---|
| Encyclopedia page | its float is a child of `<body>`, so all roots must become one block, and the infobox is a table whose height the iPhone does not know before layout. Reaches the root stack of every scored test |
| Lists with markers beside a float | position of the marker not measured |
| Justified text, `hyphens: auto` (`magazine-feature`) | the last line of a piece needs stretching; first candidate for the next wave |
| Right to left, vertical, columns, `shape-outside` | no example page needs them |
| Boxes inside a shortened line (`code` with padding, pictures) | the cut works on plain sentences only; such a paragraph goes below the float |
| Floats that hang out into the next block of the parent | needs a way back up the tree; the host encloses them instead |
| Text after a formatting context beside the same float | its top depends on a measured height |
| Taking the capture flag away | belongs to the page view |
| Web | the browser does it |

After the wave: rewrite backlog item 60.26 (`docs/BACKLOG.md:693`) to what is left of this table.

---

## 15. Not verified

- Nothing was built or run. Whether SwiftUI places the pieces without a seam and whether the Compose guards hold is open until S4.
- The CSS section numbers and rules come from memory; S0 measures those that decide a number. Example A and B were checked against Chrome's pictures.
- The empty claim list comes from my own script over the documents, not from the claim code, which does not exist yet.
- Line numbers are from commit `1737cfa72`; "about" marks those I did not re-read at the end.

---

## 16. Corrections after the Chrome measurement (these win over sections 6 and 8)

Measured with 65 vectors, `fixtures/float-flow/vectors.json`; table in `../float-measured/MEASURED.md`.

1. **Units.** Chrome counts in 1/64 px. Float edges, line heights and line tops are cut down to 1/64: line `n` starts at `n * floor(lineHeight * 64) / 64`. A 26.4 line is 26.390625 high, so a float 52.8 high shortens a third 26.4 line.
2. **R4.** A line is short as soon as it overlaps the float by 1/64 px. Compare with a slack of 1/128, not 1/64.
3. **R5, automatic width.** The box ends at the smaller of the right float's edge and `host width - margin-right`.
4. **R5, declared width.** Only the border box has to fit beside the float; margins do not count, even when the box then leaves the host.
5. **R5, least room.** There is no 1 px minimum: a formatting context stays beside the float with 0 px of room.
6. **Section 8.** Example A: h1 height 62.38, photo y 70.38, list y 239.88. Example B: paragraph 211.13 high, second piece at B + 178.34, heading at B + 262.31. The vectors file is right where the text differs.
7. `example-*` vectors come from pages with system fonts: feed the line counts, compare positions and widths, not the words of a line. `x, y, width, height` is the border box, `marginBox` the margin box.
