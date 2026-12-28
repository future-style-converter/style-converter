TREE: <scratch>/w60/trees/ios (branch wave60/ios, on campaign/wave60 33a1f7613); documents: check-6/irnew and ir2, reader5-pages, docs6/corpus; own page m1-x (75 rows)

# iOS lane, round seven: least heights, table rows, paint order, moved inlines, floats, marks

Row numbers are those of the pages, 0-based. 167 pages (30 pages, 12 extra pages, all checkers' pages, reader's pages, own pages) hold 1510 rows; "equal" = the runtime's picture of a row is Chrome's but for the edges of letters.
All paths below `runtimes/swiftui/Sources/StyleConverterRuntime/`. New logic is in new files; ComponentRenderer has call sites.
Task A 1 (CSS width of fields, buttons, selects, text areas) and the button half of A 10 were right on the joined code already (q6-a 15 to 23, p6-b 15); nothing was changed for them.

## U1-least-height (A 2; D "body as a column")
Wrong: a flex, grid or wrapping box with `min-height` placed its items in the height of the content. Cause: only `height` was a definite cross or main size for `CSSFlexLayout`, `FlowLayout`, `CSSGridLayout`; `min-height` was a frame around them.
Change: `LeastSize`, `GridFlexRows` (`1fr` rows share the free height), `FlexAutoMargins.leastContent` (em, vh) and `bleed` (a stretched item with negative side margins).
Proof: q6-a 25, 27, 28, 29; h7-page (footer at the bottom, header 340 wide); r5p-company hero; m1-x 0 to 11.
## U2-table-rows (A 4, A 5; D "display:table, middle, height")
Wrong: `cursor`, a counter, a transition on a row broke the table up; a flex row, a grid or an inline-flex box in a cell made the other cells disappear. Cause: `TableSpanGrid.isPlainTrack` knew few harmless declarations; `TableCellExtents` had no width for such children and the column got all of it.
Change: `TrackPaintsNothing` (also for collapsed borders), `TableItemExtents`, `LoneCell` (`vertical-align` in a table of one cell, or a cell without a table).
Proof: q6-a 7, 8, 11, 12, 13, 30, 33; p6-c 3, 15; m1-x 54, 55, 65 to 72.
## U3-paint-order (B shade, li::before)
Wrong: every absolute child was an overlay. Change: `PaintedUnder` (CSS 2.2 appendix E), `AbsposBlockStaticPosition` (a `::before` without `top` stands inside the padding).
Proof: r5p-company, r5p-shop ticks; m1-x 14 to 18, 34, 35.
## U4-moved-inline (D nav bar, raised span, line-height 0)
Change: `RelativeMember`, `InlineOverhang`, `ComputedLengths` (insets in em), `TightLineStack` and `LineBoxMetrics` (a line of 0).
Proof: q6-a 2, 3, 5; p6-c 46; m1-x 42 to 48.
## U5-least-width (B min-width, inline-grid, li::marker)
Change: `LineInMinWidth`, `GridTextItem` (in U1), `MarkerInk`. Proof: r5p-results pager, r5p-shop sizes and count, r5p-help letters and numbers; m1-x 20 to 30.
## U6-cut-shadow (B search field)
Change: `ShadowOfCutBox`. Proof: r5p-help; m1-x 38. The placeholder has the colour of `::placeholder` where the wire carries it.
## U7-floats (D, left by round six)
Change: `FloatMirror`, `KeptSpaceLines`. Proof: m1-x 59 to 62; f5-c 38534 unlike pixels to 29019.
Still refused: an outside marker in a right-to-left list item beside a float.
## U8-emphasis (D, left by round six)
Change: `EmphasisMark`, drawn by `MemberBoxLayer`. Proof: r4-escapes; m1-x 63. The line does not grow (as on Android), so marks over the first line of a cut box are cut (m1-x 64); Chrome's line grows by about 6 px.
## U9-faces (B weight 600; found on the way)
Wrong: the bold face found for 600 was asked for 600 again and became the medium one (Helvetica Neue); 800 took the condensed black face; `small { display: block }` kept its parent's size.
Change: `InstalledNamedFonts.isBoldAlready`, `FontFaceMatcher.weight`, `UAPhraseFace`. Proof: r5p-help, r5p-company, r5p-shop.
## U10-forgotten-float (C)
Laboratory: 20 documents, about 15 changes each (text, colour, size, width, ground, inherited size, child removed and added, dark scheme, and back again): 294 pictures of a page that was changed against a fresh page, none differed. `ResolvedOnce` (T13) keeps nothing over a new document.
Found by reading, not by the laboratory: `FloatFlowMemo` did not compare variables, viewport, `meta` and generated boxes, so `float { width: var(--w) }` with another `--w` kept its old place. Repaired; `StylePageChangeTests` fails without it.
## U11-boxes-on-a-line (B tags, centred link in a cell; "field beside a number field")
Change: `BoxLine.isTorn`, the line's own letters count for rows of inline-blocks, `AnonymousLine.isLoneGround` (`transparent` is no ground). Proof: r5p-blog (tags, calendar), p6-b 16, i6-x and i9-x (spaces between buttons).
## U12-hidden-blocks (D noscript/template)
Wrong: a blank beside a hidden element, or between a block and an inline box, was an empty line of 18 px. Change: `TextAmongBlocks.withoutBlockGaps`. Proof: h7-soup (its other differences are the reader's, seen on the old documents).

## Pictures
167 pages: rows equal 775 of 1510 to 818; unlike pixels 3494274 to 3380055; 21 pages nearer, 6 further by at most 357 pixels (looked at: half a pixel of centred words in product-page; marks that are drawn now in r4-escapes; the same wide page as before in h6-rem).
1435 scored documents, final code against the joined code: 1434 the same pixel for pixel, one nearer (css-pseudo/backdrop-animate-002: the white ring around the dialog is drawn, 1035 pixels unlike the reference to 627).
Tests: 3468 Swift tests, 0 failures, 1 skipped (as before). The new tests were run with the Sources of the base commit: 27 of the 31 new ones and the changed pin fail there; the other four are guards (plain words under a shade, borders of a row with a cursor, rows and tables of a changed page, its colour scheme).

## Old pins changed
- LineBoxPinTests.testNoPinWithoutADeclaredLineBox: pinned that `line-height: 0` has no box. It has one, of no height.
## Left out
- A check box in a flex row lacks the browser's 3 px behind it; a field or button in a flex row stands 1 px low (`UAWidgetBlockLine` gives a line's lead to an item): p6-b 1, 9, 17. Not known on the item's side whether it is one.
- `display: -webkit-box; -webkit-box-orient: vertical` without a clamp draws block children in a row (all three runtimes): p6-a 25. Three paragraphs in two columns are not split (p6-a 53).
- `word-break: break-all` cell: the neighbour cell is not in the middle (p6-a 15). Hyphens where Chrome has none (p6-a 16).
- li::marker with a `content` of its own is smaller than Chrome's (m1-x 25).
- r5p-results: the arrow in the route is narrower in the Mac's font, so one line does not wrap. s6-cards: each card is 2 px less high than in Chrome, not traced.
- html { font-size } (rem) is not this lane's: h6-rem stays as large as before.

## What the device run may show
- fixtures outside of the capture mode: `fixtures/components/MaterialCard.json` (overflow hidden and a shadow) has its shadow now.
- Of the scored pictures only css-pseudo/backdrop-animate-002 moved on the Mac.

## Next wave needs
- The rules on SHARED-8.md that only Android has (a picture with a width in per cent in a flex row, MeasuredLine, UnbrokenWidth, floated ::before) were not compared with the iPhone's older ones row by row.
- An item of a flex row that is a native control should lose the line's lead (see "Left out").

STATUS: COMPLETE
