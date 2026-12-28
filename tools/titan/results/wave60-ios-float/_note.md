TREE: <scratch>/w60/trees/ios

# iOS lane, text beside floats

## S1, S2 (border-box on an inline member; pseudo entries without a box)
Already in the joined code: `typography/inline/InertInitialValue.swift`, `content/PseudoWithoutBox.swift`, both with tests. No commit.

## S3 calculator (all 65 vectors pass) — names for the Android twin
`StyleEngine/layout/`: `FloatBand` (Rect, Room, slack, units, beside, room, bottom, nextLine, clearLine, placed, plus, inside, shortensLines),
`FloatClear` (option set left/right), `FloatFlowPlan` (hostID, items, topIsOpen, heldMargin), `FloatFlowEdges`,
`FloatItem` (id, kind: float(edge) / block / box / below(reason), margins, insets, clear, width),
`FloatFlowWalk.walk(plan, band, measure) -> Result(placed, height, heldMargin, band)`,
`FloatTextPieces.cut(lineHeight, band, lines) -> Cut(pieces, height)`.

Deviations from DESIGN-float.md, section 5:
- `FloatItem` is one struct with a kind, not four classes; the four share every field.
- No `FloatFlowMargins`: the runtime has the margins of nested blocks already (iOS `BlockMarginRun`); the walk takes them per item.
- `FloatTextPieces.cut` gets the lines from a closure (offset, width) -> lines with start, end, next, letter width and an optional height.
  So the caller keeps its own breaker, marks and boxes in the line. A line higher than the line height is asked against the band with its own height.
- `slack` is 1/128 and lengths are cut to 1/64 (section 16). A test compares with 0.01 + 1/64: the vectors are rounded to two decimals.
- `inside` keeps a float that lies outside the child's sides: a `clear` further in still looks at it. `shortensLines` says if a line gets shorter.
- An empty block without `clear` lets its margins collapse through (CSS 2.1 §8.3.1).

## S4 host, S6 formatting contexts, S7 nested blocks (one commit: they share the files)
Compose pass `layout/FloatFlowHost.applied` (after PseudoSpan, before DrawnSmallCaps and AnonymousLine). A claimed block gets
floats | blocks | anonymous blocks `<id>#float<n>#line` as children and the mark `meta.flowsAroundFloats` (not on the wire).
Refusals, each logged as `float-flow:<reason>:<id>`: display, vertical, rtl, ColumnCount/ColumnWidth/TextOverflow/LineClamp/MaxLines,
selectors, pseudo-content, absolute-child, marker-host, other-plan (FloatAvoidPlan and FloatClearance keep the shapes they draw right),
line (a line that cannot be folded, or a float behind words of its line), only-floats (the float rows keep it), shape-outside,
negative-margin, inline-child, blocked-ancestor (a refused block keeps the blocks of its formatting context on the old path too).
- `FloatFlowItems.kind`: float / box (flow-root, flex, grid, table, overflow, columns, contain, img, form controls, hr) / block / below(reason:
  white-space, rtl, vertical, hanging-punctuation, pseudo-content, absolute-child, line, nested). A block that cannot be shortened stands below the float.
- `FloatClearfix.dropped`: `::after { content: ""; clear: both }` holds floats in, the host does that itself.
- `ComponentRendererFloats` makes the plan with probed sizes (a paragraph must know its floats before it breaks), `FloatFlowLayout` walks
  again with the real sizes. Margins: BlockMarginRun and the collapse plan, not computed twice.
- The band reaches a child as an environment value WITH the child's id (`FloatBandHere`), not a map keyed by id.
- The walk hands `measure` the band for every kind, only `.block` keeps it: a height of 0 with a band means "below its top a float ends".
- `FloatTextLabel.besideFloats`: pieces with justify, links, boxes and automatic hyphens too (the design refused justify and hyphens).
Census: 8 pages (blog, club, comment, magazine, news, press release, recipe, basket); 6 scored documents, pictures byte-equal.

## S5 drop cap
A float that is the first content of an inline element comes out of it, with the inherited properties it hands down (not small-caps).
Under `hyphens: auto` members were measured in the paragraph's face; `FaceMarks.breakOffsets` reads the letters without marks.
DrawnSmallCaps runs after the float pass, so "very morning at eight" is drawn in capitals.
Tests: PageFloatsTests (page excerpts; seen failing without the pass, without `blocked`, without the unmarking), FloatFlowVectorsTests.
Pages, pixels unlike Chrome before -> after: recipe 49993 -> 16169, news 62009 -> 23168, blog 67675 -> 18371, magazine 89763 -> 31845,
comment 50791 -> 30886, basket 64743 -> 7579, club 51994 -> 31778, press release 9749 -> 10120. The 22 others unchanged.
Risk: a host inside a flex item whose width is not known keeps the old layout (`unknown-width`, logged).

## S8 a float in the body
`layout/RootFloatFlow.rewrite`, in `StylePageRoots.splitRoots` right behind RootFloatForest: all roots behind the body become one property-less block
`<id>#float-page`, claimed by FloatFlowHost. Not when RootFloatForest made a block, the body lays its children out itself or has content, or a root is inline
(`float-flow:page:<reason>`). Page: encyclopedia 95732 -> 90761 (height 1385 -> 1122, Chrome 1054). Scored documents taken: none (pinned in PageFloatsTests).

## S9 a picture with max-width in per cent inside a cell
`table/TableCellExtents.of`: such a picture has a least width of 0 also when it has a width of its own. Encyclopedia 90761 -> 50428: the information box is right.

## S10 small capitals of a size in em
`Models/DrawnSmallCaps`: pieces of 70 % when the size is not in px.

All 1435 scored documents drawn after S10: 0 pictures differ from round three.

## S11 a styled text area has its `rows`
`widgets/StyledControl.area`: `rows` lines (2 without the attribute), at least those of its value. Test testAnAreaHasItsRows.

## S12 a full line of the system font
`SystemUiLine.fitting`: when asking whether a line fits, half a font unit per letter is taken off, because Chrome rounds each advance.
A line full to a tenth of a pixel broke one word early (signup subtitle). Only the fit question, never the drawing.

## S13 a round fieldset
`borders/FieldsetRound.swift` (twin of the Compose file of that name): the whole round border once, a mask takes the stretch behind the legend out.
iOS draws any mix of sides and radii in px; a radius in per cent keeps the plain box. Test on the signup page's check boxes.

## S14 arrow of a styled drop-down, grip of a styled text area
`widgets/SelectArrow.swift` (twin of SelectArrow.kt, mark `RuntimeSelectArrow`). Also: a drop-down has the normal line of its font whatever the
author says, plus 1px above and below (measured in Chrome: 18px line, 20px box). The Compose twin has neither.

## S15 `inherit` and `unset` for every inherited property
`InheritedText.takesInherited`: only Color did. `font: inherit` on a link lost the line-height of its parent (basket 7579 -> 2924, height 1024 -> 1029 = Chrome).
Five more pages carry the keywords and do not change. Compose: check `mergeInherited`, whose comment has the same colour-only scope.

## S16 border on the body, negative body margin, body with its own blocks
`Page/StylePageBodyBorder.swift`: the sheet draws the border between margin and padding, the component loses it; a border-box width holds it.
`StylePageLayout.flowOrigin` counts a negative margin (new field `shift`). A body with children of its own is padded by itself only.
Body padding in rem already works (`Renderer/ComputedLengths` gives the pixels; the signup page has it).
The three are tested on small documents written for the test: no scored document and no page has any of them.

## S17 a check box of 100% width
`UAWidgetView.markRoom`: the mark in the middle of its box, as in Chrome.

## Tried and taken back
`sans-serif` and `serif` alone as Helvetica and Times (what Chrome uses on a Mac): of 13 scored documents 8 came nearer, 4 went away from Chrome
(boundary-shaping-009/010 and direction-upright-001: Arabic and Hebrew letters come from a fallback face and stand 3px higher; text-decoration-inset-025:
the side padding of a wrapped `<u>` is not reserved). The encyclopedia's text needs it: its lines break elsewhere, 68px of height.

## Left
- `sans-serif` and `serif` alone (above); the encyclopedia stays 68px too high because of it.
- "Contents" of the encyclopedia is not centred: block children of a `display: table` box without a width hug their own text, the widest gives no width to the others.
- A wide check box stands 5px higher than in Chrome (signup, page 1053 high, Chrome 1058).
- Input of 100% width in a cell: not looked at.
- library-hebrew: a full line breaks a word early, bold cells of the first column are drawn regular, time ranges run the other way round (10:00-13:00).
- Drop-down in Arial: 1px too high (Chrome leaves the font's line gap out).
- press-release 9749 -> 10120 unlike pixels: looks the same beside Chrome.

## Risks
- A host whose width is not known keeps the old layout (logged); so does every refused block, with the blocks of its formatting context.
- `floatProbe` measures a paragraph in a hosting controller of its own: a long page with many floats costs more layout time. Not measured on a phone.
- The gitignored `tools/titan/runs/wave59-final/sections/*/per-test-ir` in the tree is a copy, so that the census tests run there.

## Final proof (code of 258819f34)
- All 1435 scored documents drawn: 0 pictures differ from round three.
- 30 pages: 10 changed, 20 the same; unlike pixels in all 904129 -> 554168. Final numbers and heights (Chrome's height): blog 18371, 1304 (1309);
  club 31778, 1169 (1172); comment 22588, 1146 (1150); encyclopedia 50428, 1122 (1054); magazine 31869, 1633 (1633); news 23168, 1236 (1236);
  press release 10120, 950 (950); recipe 16169, 1030 (1029); basket 2924, 1029 (1029); signup 26774 -> 11847, 1053 (1058).
- Swift: 3342 tests, 1 skipped, 0 failures. Spec citations: 15 pass.

STATUS: PARTIAL — the rows under "Left"
