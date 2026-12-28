# SHARED-6: faults on both phones, one rule each (append only; who comes first writes the rule)

- **Clearfix with `content: " "`** (iOS writes): a generated box that is block-level (`display: table | block | flow-root | list-item | flex | grid`, or floated or
  placed) and whose text is only collapsible white space has NO line box, its text is dropped (css-text-3 §4.1.1, CSS 2.1 §9.4.2). Where: `PseudoChild.box`. An inline one keeps its space;
  `white-space: pre*` keeps it too.
- **Clamped box** (iOS writes): `Display FLEX | INLINE_FLEX` with `BoxOrient VERTICAL` and `LineClamp <n>` is a block of text (css-overflow-4, `-webkit-line-clamp`): one pass over the
  composed tree rewrites Display to `FLOW_ROOT` / `INLINE_BLOCK` and drops BoxOrient. Name: `layout/ClampBox.asBlock(component)`. Everything else follows from the block rules.
- **Ellipsis on a line with members** (iOS writes): css-overflow-3 §5.1: from the end of the line whole letters and whole boxes are taken away until the rest plus `…` fits; the mark has the
  block's own style, the first letter or box always stays. Name: `typography/inline/LineEllipsis.cut(text, spans, boxes, items, lines, at) `. Only for `white-space: nowrap | pre` with OverflowX not visible
  and one line. The clamp's mark on a line with a box follows the same way.
- **A word that may break anywhere** (iOS writes): css-text-3 §5.2, §5.1. `word-break: break-all` = a break between any two letters (as many as fit stay on the line that is begun); `overflow-wrap: anywhere |
  break-word` and `word-break: break-word` = the same, but only for a word that does not fit a line of its own; the word first goes to a new line. Of these only `anywhere`, `break-word` of word-break and `break-all`
  make the least width of a flex item, cell or shrink-to-fit box one letter wide; `overflow-wrap: break-word` does not (css-sizing-3 §5.1).
- **An inline sibling with `display: none`** (iOS writes): it is taken out of the line and out of `meta.runs` before anything asks what kind of children there are.
- **Inline element with a placed generated box** (iOS writes): `a { position: relative } a::after { content: ""; position: absolute }` stays an inline-level piece of the line as wide as its text (an atom,
  LINES.md section 2); the placed box counts from it. Never a block of the page's width.
- **The clamp cuts by letters** (iOS writes): under `-webkit-line-clamp` the `…` takes whole letters away, not words (Chrome). Only when the box came from the BoxOrient rule above.
- **The size attribute of a text input** (iOS writes): no declared width: content = letters x 7px + 5px at the 13.333px sheet font (measured: 8 -> 69, 10 -> 83, 12 -> 97, 20 -> 153, 30 -> 223 with the sheet's 8px of padding and border). In a flex row it is the
  item's natural width; the row then stretches or shrinks the box like any other. Name: `widgets/UAFieldSize`.
- **Boxes a declared height leaves room for** (iOS writes): css-align-3 §5.3: `align-content: normal` = `stretch`: auto rows of a grid and the lines of a wrapping row share the spare height equally;
  their items (align `stretch`, height auto) paint at that height.
- **Percent items of a flex row that hugs its content** (iOS writes): `flex-basis: 50%` / `width: 50%` of inline-flex or of a placed flex box: the row is as wide as the sum of the texts' natural widths
  (the per cent counts as `auto` while measuring, css-sizing-3 §5.2.1), then the per cent is taken from that.
- **Controls and chips on a line of text** (iOS writes): a check box or radio button has margins 3 3 3 4 and its lower border edge on the baseline; a drop-down's words stand 5px above its lower edge; an
  inline-flex / inline-grid box stands on the baseline of its FIRST item (an icon: its lower edge). Names: `inline/ControlOnLine`, `inline/FirstItemBaseline`.
- **Base direction of a line** (iOS writes): the line's direction is the element's `direction`, never that of its first letter: `10:00–13:00` in a right-to-left cell runs from the right.
- **Paragraphs in columns** (iOS writes): headings and paragraphs are cut between lines, two lines stay together on each side, a margin at the top of a column is gone (css-break-3 §5.2); the lowest height
  that holds all lines in the columns wins. Name: `columns/MulticolParagraphs`.
- **Flow-named margins and corners** (iOS writes): resolved by the box's OWN direction to physical sides before anything draws; `margin-left` never mirrors.
- **Blocks in a box as wide as its content** (iOS writes): a `display: table` box with plain blocks: each block is as wide as the widest, so a centred title stands in the middle.

- Auto side margins beside a float (ios): a block with a width of its own counts them against the whole line (CSS 2.1 §10.3.3); a formatting context against the gap between the floats at its top (`FloatItem.autoLeft/autoRight/pushed`). A box with `max-width` or auto margins leaves the older one-float plan (FloatAvoidPlan) to this one.
- An inline-block is the host of the floats inside it (ios): they are not lifted out of it; without a width it is as wide as its floats and its longest line together.
- A check box or radio button with both sizes declared scales its mark: shorter side / 13 (`markScale`).
- Letters the system font lacks (Hebrew, Arabic) come from the next listed family that has them, bold with the text (ios; library-hebrew: Arial).

Android writes (round 5; names under runtimes/compose):
- **A size is asked for once in a pass**: a layout that asks its children for their least and greatest size keeps the answers until the outermost one is measured (`layout/IntrinsicMemo`, `RememberedSizes`).
- **`inherit` and `unset`** on ANY inherited property: the declaration is dropped before the merge with the parent (`core/renderer/InheritKeyword.takes`); against the browser's own style of a tag (`b { font-weight: inherit }`) it still counts.
- **Line of a drop-down**: round(0.905 x size) + round(0.212 x size) + 2px, no padding above or below unless declared, whatever `line-height` says; with a declared height the line is centred (`widgets/SelectArrow.lined`).
- **A button with letters of its own** (font-weight, -style, -size, -family, letter-spacing, text-transform, color) and `<input type=submit|button|reset>` with them is a box, not the painted replica (`widgets/NativeFrame.needsBox`).
- **Pictures as flex items**: a width in px or a basis comes from the line, border and padding counted; least width = min(declared, height x ratio) (css-flexbox-1 §4.5); `height: auto` stretches in a row of known height.
- **`table-layout: fixed`** with any width: the first row alone gives the columns; the rest is shared equally (CSS 2.1 §17.5.2.1, `table/TableFixedColumns`). Counters, `cursor` and break rules on a row are no paint.
- **Wrapping rows**: an item with a basis breaks the line by max(basis, least width): two `flex: 1` do not go beside a full row (css-flexbox-1 §9.3).
- **`line-height: 0`**: the line has no height, its letters are drawn all the same, centred on it, and its baseline is that of the letters (CSS 2.1 §10.8.1).
