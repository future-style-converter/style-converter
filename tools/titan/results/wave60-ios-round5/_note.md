TREE: <scratch>/w60/trees/ios (branch wave60/ios, on campaign/wave60 4c540d21c)

# iOS lane, round five: faults of the fourth check

Numbers "row N" are rows of the checker's pages, 0-based; box = left, top, right, bottom of a colour in the row: Chrome / before / after.
All paths below `runtimes/swiftui/Sources/StyleConverterRuntime/`. New logic is in new files; ComponentRenderer has call sites.

## T1-bigger-member
Wrong: a line with 30px words (or bold, or code) was measured with the paragraph's spaces, commas and brackets, and broke at other words.
Change: `FaceMarks` marks ASCII signs too, and a span with a space has a face of its own, so its spaces are measured in it. A break never depends on a marked sign (`plain`).
Proof: k4-lines 42: 9..331 / 17..349 / 9..331.
## T2-break-anywhere
Wrong: `overflow-wrap: anywhere`, `break-word`, `word-break: break-all` were left to TextKit; the boxes in the line stood where our own count of lines put them. A zero-width space was no break: a box of fixed width was one line high and the rest was cut.
Change: `AnyBreak` (mode, cuts, least pieces), read by `GreedyLineBreaker`, `MinContentText`, `SoftHyphenPolicy`; `WordBreakOpportunities` knows U+200B.
Proof: k4-lines 9 badge 140,34 / 9,34 / 140,34; k4-lines 11; rd-more 1.
## T3-ellipsis-and-clamp
Wrong: `text-overflow: ellipsis` counted only plain text; `display: -webkit-box` arrives as FLEX and made items of the members.
Change: `LineEllipsis`, `ClampBox` (composer pass: a clamped old flex box is a block), `Clamp.byLetter` (its mark stands behind the last letter that fits; `line-clamp` keeps words). A box the clamp took away is not drawn.
Proof: k4-lines 29 to 33.
## T4-line-ending-in-a-box
Wrong: a right or centred line that ends with a badge stood too far right by the badge. Cause: TextKit leaves the tracking of a line's last glyph out when it aligns the line.
Change: a glyph without width behind the strip. Proof: k4-lines 12 ink from 222 / 266 / 222.
## T5-clearfix-and-hidden-boxes
Wrong: `content: " "; display: table` made a line; a `display: none` box broke the line. Change: `PseudoChild.withoutLoneSpace`, `AnonymousLine.isHidden`.
Proof: k4-gen 18, 5, 47.
## T6-active-tab
Wrong: an inline element with only placed boxes beside its text became a block. Change: `PseudoChild`, `LineFold.takes`. Proof: k4-gen 44: bar 8..65 / 8..350 / 8..65.
## T7-columns-and-close-lines
Wrong: members kept a paragraph in one column; a container of paragraphs was cut between blocks only; lines closer than their letters stood a natural height apart.
Change: `TightLines` (each line its own label), `MulticolParagraphs` (blocks, margins, cuts between lines, 2 lines on each side of a cut). Proof: k4-grid 36, 37, 39; k4-lines 18.
## T8-right-to-left-line
Wrong: a box in a right-to-left line was refused; then its layer was mirrored and stood outside; time ranges ran from the left.
Change: `BidiCells` (visual places from the UBA order: `left`, `band`), `LineAtomLayer` and `MemberBoxLayer` count from the left edge, `LineBaseDirection` puts the paragraph's direction in front of a text without a strong letter.
Proof: k4-lines 16, 17; library-hebrew (all time ranges); page of mine, rows 31, 33.
## T9-controls-and-chips-on-the-line
Wrong: baselines. Change: `ControlOnLine` (check box and radio: lower edge, with the browser's margins; select: 5px), `FirstItemBaseline` (flex and grid chips), `BoxLine.lowerSide`. A field behind a label with a generated star: the label was 6px too low.
Proof: k4-lines 35, 36, 44, 45; k4-gen 39.
## T10-size-of-a-control
`UAFieldSize`: `size="n"` is 7px a letter + 5, + 8 of frame (69 / 83 / 97 / 153 / 223 for 8 / 10 / 12 / 20 / 30 in Chrome); a native field in a flex row takes the row's width and height; `UAWidgetView.markScale`: a check box with both sizes set; a wide box keeps the height of its padding.
Proof: k4-flex 35; ck-controls 39; own rows 19, 20, 28 to 30; gallery-15-bare.
## T11-stretch-in-a-box-with-a-height
`GridTrackMath.stretched` (css-grid-1 §11.8), lines of a wrapping row, `wrap-reverse`, a column that wraps at its `max-height`.
Proof: k4-grid 0 to 6 and others, k4-flex 10 to 15, 25, 37, 41.
## T12-shares-of-a-hugging-row
`FlexRowContent.hugged`: the row's width without the per cents, then the shares of it. A picture in a row: least width from its height and ratio, and it takes the row's width.
Proof: k4-flex 1, 3, 20, 21.
## T13-resolved-once
The key has the colour scheme and the element name; the key of the asker is stored on a hit (its lists are equal but new, so the next reads compare storage). Test with a live box whose scheme changes.
## T14-heading-that-is-a-row
`h4 { display: flex }` with a rule in `::after` lost the weight the browser's sheet gives a heading: the gate that hands the weight to member boxes stood down for its text too. Proof: k4-gen 23 ink 9..54 / 9..50 / 9..54.
A heading beside a float (the shape Android repaired) was right here before; it has a test now.
## T15-clamp-as-a-font-size
`CalcEvaluator` reads `min()`, `max()`, `clamp()`; per cent of a font size is of the parent's.
## T16-flow-named-margins-and-corners
`FlowBorderSides.corner`, `LogicalSides.forPadding` for margins, `MarginApplier` is physical (`padding`, `offset`, `frame` follow the direction around them).
## T17-title-in-a-hugging-table
`HuggedColumn`: `display: table` around plain blocks, one of them centred: as wide as the widest, texts fill it.
## T18-floats-in-a-line
An inline-block is the host of its floats (it was not: they were lifted out). Auto margins beside a float: a block against the whole line, a formatting context against the gap. A `max-width` box is no longer the older plan's.
## T19-letters-of-the-next-family
`SystemUiLine`: cascade to the next listed family for Hebrew and Arabic letters (Arial on library-hebrew, as Chrome draws). Lines break at the same words now.
## T20-shares-of-a-font-size-in-a-cell
Wrong: `code { font-size: 85% }` in a table cell was measured at 16px: the column was too wide (Name 90px, Chrome 73), the texts beside it broke early.
Change: `TableCellExtents.sized` resolves the size against the one handed down. Proof: api-reference, the table's columns and rows stand as in Chrome.

## Result
Rows that equal Chrome, before -> after: k4-flex 18 -> 29 of 50, k4-gen 22 -> 29 of 48, k4-grid 11 -> 21 of 42, k4-lines 12 -> 16 of 52 (sum 63 -> 95 of 192). The older probe pages (ck-*): no row fewer, 4 more.
30 pages, pixels unlike Chrome: 554257 -> 507259. Changed: library-hebrew 49864 -> 12593 (height as Chrome), api-reference 27102 -> 18197, interview 23999 -> 23304, pricing-plans 12138 -> 11753, club-homepage 31778 -> 31736, encyclopedia 50428 -> 50413, magazine-feature 31869 -> 32184 (worse by 315: first line in small capitals, moved by a part of a pixel).
All 1435 scored documents, last code against the pictures this lane drew before the join (the four that differ also against the joined tree): css-overflow/line-clamp/block-ellipsis-004, -005, -006 change, 8 faint pixels each, not visible. css-pseudo/first-letter-003 differs from this lane's older pictures by one column (box 29px, Chrome 28); drawn with the joined tree's sources without this round it is the same, so it came with the join.
Tests seen failing with the sources of campaign/wave60: every new test but two, testFlowNamedCornersFollowTheBox and testAHeadingStaysBoldBesideItsFloat, which guard what was right already (T16 and T14 have another test that fails). testLettersTheSystemFontLacksComeFromTheNextFamily does not compile without T19, so it was left out of that run. All Swift tests with the last code: 3378 run (one of them a measurement, since removed), 1 skipped, 0 failures. spec-cite-validate: 15 of 15.
Pins changed: PhraseStylesTests (a full stop in a bold member is marked now: the old pin was the fault of T1). DocumentFontRegistryTests registers a copy of Impact, not of Arial: after it the pages of later tests were drawn in boxes.
Checked shapes of Android: float at the start of an inline-block (repaired, T18), auto margins and per cent max-width beside a float (repaired, T18), heading with a float (right already).

## Not done
- signup-form: the wide check box still stands 5px too high; the page is 5px short. T10 repairs the rows of the probe page, not this one.
- event-schedule: the word in the badge "Workshop" (0.7rem in a 0.9rem table) stands 2px too low and is cut. Seen, not repaired. The second line of every cell stands 2px too low as well (23px under the first, Chrome 21), though the label gets line height 21.6, size 14.4 and extra spacing 3.6. The same text in a plain block has lines 22, 22, 21, 22, 21 apart. So a line height that is no whole number is rounded up line by line, more so when the cell itself begins at a part of a pixel; the badge's ground stands where our own count puts it, its letters where the text engine does. Likely repair: whole-pixel lines as LineRows makes them for lines with boxes, in every paragraph with such a line height; that touches many pictures and wants a round of its own.
- k4-flex 2 (picture in a row of fixed height takes its width from the stretched height), 16 (tags 1 to 3px wide of Chrome, widths are rounded up one by one), 22, 26, 27; k4-grid 21 (baseline cell: right within 1px).
- k4-gen 10 belongs to the reader.
- The commits were cut from one working tree; the last one is what was compiled, drawn and tested. The ones between were not built one by one.

STATUS: PARTIAL — the wide check box of signup-form, the badge word of event-schedule, k4-flex 2, 16, 22, 26, 27 and the rows of k4 that still differ
