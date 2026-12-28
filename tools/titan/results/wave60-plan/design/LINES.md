# LINES: how a line is built from a box's runs (wave 60, round 3)

Written by the iPhone lane; the Android lane writes the same rules. Paths of the iPhone files are below
`runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/inline/`. A twin has the same name in `typography/inline/*.kt`.

## 1. What makes a line
A block container (also list item, table cell, caption, inline-block, flow-root, flex or grid item) with `meta.runs` has its
text pieces and its inline-level children in document order. The whole list is ONE paragraph (CSS 2.1 §9.4.2). The fold
(`InlineRunFlow` / `InlineRunFold`) walks it; every child becomes one of four things:

| kind | which child | in the paragraph |
|---|---|---|
| glyphs | an inline element with text (also nested) | its text as a range with a style, and its box (`MemberBox`) |
| break | `<br>` | a forced line end |
| **atom** | see 2 | one mark character with the measured size of the box |
| nothing | an empty inline element that paints nothing | dropped, counted |

A box WITHOUT text whose children are all inline-level gets its runs from `AnonymousLine` as before (a space where `ws-after`).
Blocks between the pieces cut the list into anonymous blocks as before (`AnonymousLineCut`); an atom may stand in such a piece.
Not a line: a flex or grid container, a vertical writing mode, a host with a floated or out-of-flow child (as before; float lane).

## 2. Which boxes can stand on a line as an atom (`LineAtom.isAtom`)
- `display: inline-block | inline-flex | inline-grid | inline-table` (but a badge of ONE word stays a range: `WordBox`)
- replaced: `img`, `svg`, `canvas`, `video`, `picture`, `object`, `iframe`
- controls: `button`, `input`, `select`, `textarea`, `meter`, `progress`
- last resort: an inline element the fold cannot take apart (generated content that is no text). Log `inline-member:as-box:<tag>`.

## 3. How an atom is measured
- Width: max-content, but never wider than the line (shrink-to-fit, CSS 2.1 §10.3.9). Percent counts from the line's width.
- The size is the MARGIN box. The child does not take the block fill width and gives no margin away (no collapsing).
- Baseline: the last text line of the child, measured from the top of the margin box. Without a text line, for a replaced box
  and for an inline-block whose overflow is not `visible`: the bottom margin edge (§10.8.1).
- `up` = what is above the line's baseline, `down` = what is below. Both follow from `vertical-align`:

| vertical-align | up | down |
|---|---|---|
| baseline, unknown | baseline | height - baseline |
| middle | height/2 + x/2 | height/2 - x/2 (x = x-height of the LINE's font) |
| sub / super / length / percent | baseline shifted (sub -(size/5+1), super size/3+1, percent of the line height) | rest |
| text-top | ascent of the line's font | height - up |
| text-bottom | height - down | descent of the line's font |
| top, bottom | not aligned to the baseline; only makes the line as high as itself, then stands at its top or bottom | |

## 4. The line box
- Every line holds the strut: the line's own font and `line-height` (`up0`, `down0`; Blink's rounding in `ShiftedSpanLineGrowth.box`).
- Line height = max(up) + max(down) over the strut, the glyph members (their own line-height box, raised by their shift) and the atoms;
  then at least the highest `top` / `bottom` box. For `top` the room is added below, for `bottom` above.
- Lines stand one under the other without extra spacing (`LineRows` holds up and down of every line).
- A line may end before and after an atom also without a space, but not beside a no-break space (css-text-3 §5.1).
- `text-align`, `text-indent` (first line only) and `letter-spacing` treat the atom as one character without a gap of its own.
- The atom is placed on whole px: x and y rounded.

## 5. A declaration that is not understood
The DECLARATION is lost and logged; the member stays in the sentence and the sentence stays whole. Never bail out of the paragraph.
- Log key `inline-member:dropped:<PropertyType>`, once each; message `inline member: <type> is not drawn, the text stays`.
- Understood now, so not dropped: `opacity` (multiplies the alpha of ink, ground and border), `text-transform: capitalize`
  (first letter of each word of the member), `line-height` above the paragraph's (makes its line higher), `vertical-align: middle`
  of text (half the x-height of the line minus half of (ascent - descent) of the member), `position: relative` with `top`/`bottom`/`left`/`right`
  is dropped (log), the text stays at its place in the line.
- An unknown or unstyled tag (`label`, `abbr`, `q`, `bdi`, `font`, `big`, `nobr`, `output`, ...) is a `span`.
  `q` has the quotation marks “ ” (inner ‘ ’) unless the wire carries them.
- Nested members: any depth. Style = outer over inner; ground, border and padding of each level are a `MemberBox` of its own.
  A shift inside a shift: the inner one is dropped (log `inline-member:dropped:VerticalAlign`).
- `letter-spacing`, `font-family`, `text-decoration` etc. as before.
- Hosts with `text-transform: capitalize`: each piece is capitalised by itself, no refusal.
Still refused (whole host, old path): vertical writing, a tab in the text, `unicode-bidi` in a line with right-to-left text, a run that names no child.

## 6. Names, as built on the iPhone
`LineAtom` (`isAtom`, `Box{width,up,down}`, `box` = section 3, `pinned` = the child with its measured width), `LineAtomLayer` (places the
children over the paragraph), `LineRows` (up and down of every line), `LenientMember` (drops one declaration at a time), `LineFold`
(walks the runs; `fold`, `takes`, `inside`), `MemberCase` (capitalise). The exact fold (`InlineRunFlow.fold`) is asked first, `LineFold` when it refuses or
when a member has bold or slanted pieces of its own.
Log keys: `inline-member:dropped:<PropertyType>`, `inline-member:as-box:<tag>`, `line-atom:align-failed`, `pseudo-declaration:dropped:<name>`.

Not built, or different from the sections above:
- A right-to-left line WITH a box in it is not folded (old path). Text alone is.
- `abbr[title]` has no dotted line: the title is not on the wire.
- A link without a colour on the wire is not taken into the line: its ink is not known.
- `overflow-wrap: anywhere` on a member alone is dropped. A member in a larger font makes its line 2 to 4 px too high.
- A member that holds a FLOAT (a drop cap) stops the fold: the box keeps its old path until floats are built. A member that holds a
  placed box stands on the line as one piece.

## Android differs
The rules of sections 1 to 5 are the same. The construction is another one, below
`runtimes/compose/src/main/java/com/styleconverter/runtime/typography/inline/`.

**A line is made of pieces, not of one paragraph with marks.** `LinePieces.of(runs, children, properties)` cuts the runs into
pieces: a word (or as many words as cannot be parted), a member's word, a box, a break. `PieceLines` gives each piece one node
of a plain `Layout`, and `BoxLine.place` makes the lines with the up and down of section 4.
Reason: Compose wants the size of an `InlineTextContent` BEFORE the text is laid out; the child is known only after it is measured.
The way out, `SubcomposeLayout`, refuses intrinsic sizes, and flex items, grid tracks, table cells and shrink-to-fit boxes all ask
a sentence for its least and its greatest width. A plain `Layout` answers both.

- The paragraph fold (`InlineRunFold`) is still asked first: a sentence without a box, a larger member or a moved member stays ONE
  paragraph. `LinePieces.raisesLine` says when it may not.
- Because each piece is an ordinary box, more is really drawn than section 5 asks: `opacity` as a layer, `position: relative` and
  `translate` move the drawing and not the line (`movedDown` takes the shift out of the baseline), `line-height` of a member makes its line higher.
- Ground, border and padding of a member stand on each of its words; the left side only on the first, the right side only on the
  last (`edges`). A ground over several words is closed by the space piece between them, so a seam of less than a pixel can show.
- Direction: a word has the bidi level of its text (UAX #9), `BoxLine.place` puts the levels of a line in order (rule L2).
  Section 5 keeps `unicode-bidi` refused; so does Android.
- A word longer than 24 letters may break inside when the author allows it (`overflow-wrap`, `word-break`); otherwise it sticks out.
- `text-align: justify` widens the gaps between the pieces (`BoxLine.place(justify = true)`).
- When a parent only asks for a height there is no baseline (`IntrinsicMeasureScope`): a box with text counts as standing with its
  line in the middle (`BoxLine.guessedBaseline`), one without text on its bottom edge.
- `abbr[title]` gets no dotted line: the title is not on the wire for this runtime.
- Log keys as in section 5, through `PropertyTracker.markUnhandled`.

Names here: `LinePieces` (`Piece`, `isAtom`, `isInline`), `PieceLines`, `BoxLine` (`Box`, `Strut`, `place`), `TextStyledRuns` (bold ranges
of a text among elements become `<b>` and `<i>`), `LineWidth`.

