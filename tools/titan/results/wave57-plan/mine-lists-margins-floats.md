# Wave 57 mining: lists, margins, floats

Read-only study against `wave56-final`. No renderer was run. Every "simulated" score below is a copy of the capture with
the corrected region painted in, scored by `diffWebVsRef`. A simulation shows that the right geometry passes. It does not
show that the fix produces that geometry, so the probabilities are lower than the simulated scores suggest.
"Reach" is counted by a script over the recorded documents, not by a build.

K = `runtimes/compose/src/main/java/com/styleconverter/runtime`, S = `runtimes/swiftui/Sources/StyleConverterRuntime`.

## Summary

| id | what | verdict | effort | cells expected to turn | false passes made right |
|---|---|---|---|---|---|
| 57.1 | Android gap after an inside symbol marker | take | small | 1 | 0 |
| 57.2 | browser margin uses the element's own font size | take | small | 2 | 0 |
| 57.40a | nested list has no margins; a marker counts as a line | take | small | 0 | 8 |
| 57.40c | exact heading margins (new) | take | small | 1 | 0 |
| 57.40b | text plus lists in one block | take, after a and c | medium | 1 (iOS) | 0 |
| 57.42a | author counter styles beside `counter()` (new) | take | small | 1 (web) | 3 |
| 57.42b | disclosure markers | take-part (web only) | medium | 1 (web) | 0 |
| 57.29a | page-level float beside a formatting-context box | take | medium | 2 | 0 |
| 57.51c-web | `caption` is not a real caption on web (new) | take | small | 0 | 6 |
| 57.51c-native | table clip must leave the caption out | take-part | medium | 0 | 9 |
| 57.51a | iOS fill width forgets the box's own margins | take | small | 0 | 2 |
| 57.7a | markers for every list-item box, natives | take | medium | 0 | 2 |
| 57.7b | web list-item text on its own line | take | small | 0 | 2 |
| 57.29b, 57.42 natives, 57.48, 57.51b, 57.52 a/b/c, 57.53 | | skip | | 0 | |

Corrections to the queue:
- 57.40 "not traced" is now traced. It has three separate causes.
- 57.51 "right margin in em" is not about `em` and not about the right side only. It is the fill width.
- 57.51 red strip is on all three platforms. The three causes differ, and web is a missing word in a tag list.
- 57.7: change-list-style-position-003 is already right on the natives. Position-002 and -003 are wrong on WEB.
- 57.42: the web picture has the same layout as the reference. Only the marker glyphs are wrong.
- css-counter-styles/counter-style-at-rule/descriptor-suffix passes on all three platforms with a third of its text missing.

## 57.1 Android gap after an inside symbol marker

- Picture (css-lists/change-list-style-type-001, android f .9375): the text after the square starts at x 74, reference 78.
- Cause, confirmed: K/core/renderer/ComponentRenderer.kt `RenderListItemMarker`, the inside `Row`. The suffix gap
  (`ListMarkerSuffixGap.gapDp`) is chained inside `markerSymbolPaint`, whose layout reports a fixed width, so it is lost.
- Fix: chain the gap padding right after `markerBaselineClaim(...)` and before `markerSymbolPaint`. Text markers do not change.
- Files: ComponentRenderer.kt.
- Reach: two scored documents with an inside symbol marker: the target, and css-lists/change-list-style-position-001 (P .988,
  expected about .99). No cell within .01 of the line.
- Cells: change-list-style-type-001 android, p .88. Simulated .9649 with 4 px, .9561 with 5 px. An error of 1 px still passes.
- Risk: low.
- Test: measure the complete modifier chain (marker plus gap), not only the paint modifier.
- Left over: in change-list-style-position-001 the second line starts at x 78 on both natives and should start at 56,
  because an inside marker moves the whole item box. Separate defect.

## 57.2 Browser margin uses the element's own font size

- Picture (css2/cascade/inherit-computed-002, ios f .6866, android f .6853): the inner box is 16 px too high, the outer box
  32 px too short.
- Cause, confirmed: `uaChildBlockEdges` (K/spacing/UaBlockChildMargins.kt) and `childBlockEdges`
  (S/StyleEngine/spacing/UABlockChildMargin.swift) take `ownFontSizePx`, and no caller passes it. A `<p>` of 2em text gets
  16 px margins instead of 32.
- Fix: pass `UaBlockMarginFontBasis.ownFontSizePx(properties, inheritedPx, tag)` in `ComponentRenderer.blockCollapsePlanFor` (child and
  own edges), `NestedHoistChain.edges`, and both Swift twins. The page-level band must use the same value.
- Files: K ComponentRenderer.kt, spacing/NestedHoistChain.kt, spacing/UaBlockChildMargins.kt;
  S StyleEngine/spacing/MarginCollapsePlanner.swift, NestedHoistChain.swift, UABlockChildMargin.swift.
- Reach: one scored document. A search for nested browser-margin elements with another font size or a monospace family and an undeclared
  block margin finds only the target. The monospace `<p>`s in block-ellipsis-011 and -012 declare their margins as 0, so they do not move.
- Cells: ios p .88 (simulated .9794), android p .9 (simulated .9976).
- Risk: low. disclosure-styles has 16 px text and does not move.
- Test: nested `p { font-size: 2em }` in a planner table on both runtimes, and one with a 13 px monospace size.

## 57.40 List and heading margins

### 57.40a A nested list has no margins, and a marker counts as a line

- Picture (counter-style-at-rule/access-from-shadow-dom, override-in-shadow-dom, shadow-dom-part, css-lists/counter-list-item-slot-order,
  both natives, all pass): the list is 16 px too high.
- Two causes:
  1. The browser sheet sets the block margins of a list inside a list to 0. `uaVerticalBlockMargins` does not. The inner 16 px makes
     `NestedHoistChain` report a margin and rule B10 then drops the outer margins.
  2. `NestedHoistChain.separatesEdges` ignores the marker and `::before` text, so a list of empty items counts as an empty box.
- Fix: an "inside a list" input that returns 0, and a painted marker or generated text separates the edges. Do both together: part 2 alone
  gives a wrong 16 px to counter-list-item-2 (iOS) and counter-list-item-3 (both).
- Files: as 57.2.
- Reach (JavaScript port of the plan): exactly those 4 documents per native, 8 cells, all pass today.
- Cells: no failing cell turns. 8 false passes become right. slot-order android .9516 (within .01 of the line) goes to .9792 simulated,
  ios .9779 to .9917.
- Risk: low.
- Test: a planner table with ol in ol, marker-only items, an empty `ul`, and a list with only `::before`.

### 57.40c Exact heading margins (new)

- Picture (css-lists/counter-reset-increment-overflow-underflow, ios f .857): the rows are 39.3 px apart, reference 42.1.
- Cause: the heading table is rounded or wrong in `uaVerticalBlockMargins` and `UABlockMargin.vertical(forTag:)`.

  | | h1 | h2 | h3 | h4 | h5 | h6 |
  |---|---|---|---|---|---|---|
  | ours | 21 | 19 | 16 | 21 | 27 | 37 |
  | Chrome (em factor x font size at 16 px) | 21.44 | 19.92 | 18.72 | 21.28 | 22.18 | 24.98 |

- Fix: compute from the em factors and the browser font sizes. Keep fractions and round once, at placement.
- Files: K spacing/UaBlockChildMargins.kt, S StyleEngine/spacing/UABlockMargin.swift, and the harness copies of the table if they have their own.
- Reach: 3 scored documents have headings with undeclared margins in flow: the target, css-lists/counter-list-item and
  css-text-decor/text-decoration-color. All fail natively, so no passing cell is in reach.
- Cells: counter-reset-increment-overflow-underflow ios, p .8 (simulated .9856). Android also paints the `::before` text apart from the
  heading and stays failing. text-decoration-color improves (ios .674 to .811, android .672 to .845) and still fails.
- Risk: low. Unit tests that pin the old table must change, with the reason written down.

### 57.40b Text and lists in one block

- Picture (css-lists/counter-list-item, ios f .7875, android f .7863): blank 20 px lines between lists, list margins missing.
- Causes: a container with its own text gets no collapse plan (`_text` check in `blockCollapsePlanFor`, gate 3 in Swift).
  White-space-only runs between blocks are kept by `InlineRunPlan` and paint as lines (CSS 2.1 section 9.2.2.1 says they make no box).
  The h2 margin (57.40c) is short.
- Fix: drop white-space runs whose neighbours are block-level or the container's edge. In the plan, a real text run is a barrier without
  margins: nothing collapses or hoists through it.
- Files: InlineRunPlan.kt/.swift, ComponentRenderer.kt, MarginCollapsePlanner.swift.
- Reach: the white-space rule changes 1 document. The text-aware plan also sees text-decoration-propagation-04, which must not move
  because real text separates its blocks. counter-reset-reversed-nested is only stable with 57.40a.
- Cells: ios p .55 (simulated .9856, but .9339 with an error of 1 px), android p .08 (simulated .9292 at best).
- Risk: medium. Needs 57.40a and 57.40c first.

## 57.42 Counter styles

### 57.42a Author counter styles beside `counter()` (new, extractor only)

- Pictures:
  - css-counter-styles/counter-style-at-rule/descriptor-suffix (web .9533, ios .9596, android .9593, all pass): the reference has 15 lines
    with "," and an ideographic comma as suffix. We paint 10 lines with "." and lose the last five completely, on all three platforms.
  - counter-style-at-rule/name-case-sensitivity (web f .9593): "001." and the triangle are "01." and "1.", and the 8 `counter()` texts are missing.
- Cause, confirmed: tools/titan/counter-style-bake.mjs `DYNAMIC_SIGNAL_RX` gives up on a document that has any `counter(`,
  `counter-reset` or `counter-increment`, even for a counter that has nothing to do with lists. In tools/titan/counter-bake.mjs
  `resolveBag` calls `counterRepresentation(style, value)` without the author table, gets null for an author style, and refuses the document.
  `counterRepresentation` already accepts the table as its fourth argument.
- Fix: give up only when a declaration touches the `list-item` counter (or cannot be parsed). Pass the author table to `resolveBag`.
- Files: tools/titan/counter-style-bake.mjs, tools/titan/counter-bake.mjs.
- Reach: 10 scored list documents are stopped by that expression today. counter-reset-reversed-list-item and its -start twin change
  `list-item` and stay out. counter-list-item, counter-reset-reversed-nested and disclosure-styles stay out through the `reversed` / `::marker`
  rule. counter-list-item-slot-order stays out through its script. What changes: descriptor-suffix, name-case-sensitivity, and
  counter-list-item-2 / -3, whose baked markers should equal the ones they paint now (check the re-extracted documents).
- Cells: name-case-sensitivity web p .6 (its layout is Chrome's; only the strings are wrong; not simulated). The natives still fail, because
  each float in its own list starts a new row. descriptor-suffix: 3 false passes become right.
- Risk: low to medium. descriptor-suffix is within .01 of the line on all three platforms. The right text should raise it, but the natives add
  a suffix gap that a bare "," does not have in Chrome. Measure before shipping.
- Tests: author style in `counter()`, a document with an unrelated counter, a document that resets `list-item`.

### 57.42b Disclosure markers (css-counter-styles/counter-style-at-rule/disclosure-styles)

- Picture: web (f .8651) has the same boxes, lines and columns as the reference. It paints "1." / "2." for the triangles and nothing for `p::before`.
  iOS (f .6305) and Android (f .7038) paint discs and also misplace the vertical columns; iOS loses the list margins.
- Cause: `buildAuthorTable` marks a style that extends a disclosure style as `bullet`, `counterRepresentation` returns null for it, and any
  `::marker` rule stops the bake although this one sets only `font-family`.
- Fix (web part): let the bake continue when no `::marker` rule sets `content`. Resolve disclosure-open/-closed to the triangle for the
  item's writing mode and direction (closed points along the inline direction, open along the block direction), suffix one space.
- Files: tools/titan/counter-style-bake.mjs, counter-style-author.mjs, counter-bake.mjs, tests.
- Reach: the only scored list document whose `::marker` rules never set `content`, and the only one with a disclosure style.
- Cells: web p .5. The natives stay failing: skip them.
- Risk: low for others.

## 57.29 Page-level floats

### 57.29a css-contain/contain-content-001 (both natives, .8908 / .8898)

- Picture: the orange box is below the blue float. It should stand beside it at x 144, y 88. The blue box is 8 px too high (88, should be 96).
- Cause, confirmed: `RootFloatForest.rewrite` handles a run of two or more left floats, or a float plus a clearing box. One float followed by a
  box that makes its own formatting context (here `contain: content`) stays stacked. `FloatAvoidPlan.shape` could place the pair, but it asks for a
  float without text, margins or padding and with px sizes; this one has text, 8 px margins and padding, and a `6em` width.
- Fix: a third shape in RootFloatForest: one float, then an in-flow box that makes a formatting context and has a definite width, no `clear`.
  FloatAvoidPlan accepts a float with bands when its width resolves (px or em) and uses the MEASURED margin box; the layout already passes measured sizes to `place`.
  The top margin of the float must not join the page's margin fold.
- Files: K layout/RootFloatForest.kt, FloatAvoidPlan.kt, FloatAvoidLayout.kt; S StyleEngine/layout/RootFloatForest.swift, FloatAvoidPlan.swift,
  Renderer/FloatBlockLayout.swift.
- Reach: 9 scored documents have a page-level float followed by a box in flow. The new shape matches one, the target.
  clear-after-top-margin and adjoining-float-nested-forced-clearance-004 are followed by a plain box, direction-upright-001/-002 by a
  clearing `hr`, abs-pos-border-offset-* by clearing boxes: none match.
- Cells: ios p .65 (simulated .9987), android p .65 (simulated .9977). Text inside both boxes is transparent, so only the boxes count.
- Risk: medium, two layouts and the page margin fold. Tests: the shape for the target, "no shape" for the other eight.

### 57.29b A float that hangs out of its box (display-flow-root-001, display-flow-root-list-item-001): skip

- Picture: the last grey box starts at x 16 / 116, reference 37 / 137, because the float of an earlier box hangs beside it. Four native cells
  pass at .983 to .990. It needs float positions across page-level boxes, which no layout has. No failing cell.

## 57.51 Known places

### 57.51a iOS fill width forgets the box's own margins

- Picture (selectors/has-style-sharing-001, -002, ios P .9868): both bars run to x 374, reference 358.
- Cause, now traced: S/Renderer/ComponentRenderer.swift `styledContent`, the `wptBlockFlowFillWidth` fold (about line 1203). It sets
  width = containing block minus padding and border. CSS 2.1 section 10.3.3 also subtracts the margins. The box is 32 px too wide, and
  the page clip at x 374 hides half of it, which is why it looked like a missing right margin. This is "C1 margins-in-fill-width" from wave 38.
- Fix: subtract the resolved left and right margins (px, em, percent of the containing block; `auto` is 0; a negative margin widens).
- Files: ComponentRenderer.swift. The twin fold for vertical writing modes has the same gap for top and bottom; leave it unless its reach is counted.
- Reach: 9 scored documents have an auto-width block with a horizontal margin in block flow. 7 pass on iOS: has-style-sharing-001/-002, display-flow-root-001,
  display-flow-root-list-item-001, absolute-tables-010.tentative (.9707, negative margin), text-decoration-dotted-001 (.9764) and -002 (.9753). None within .01 of the line.
  The others are disclosure-styles and text-decoration-inset-011, which fail.
- Cells: no failing cell turns. 2 false passes become 1.0000 (simulated).
- Risk: low. Watch absolute-tables-010: its intermediate box goes from 100 to 200 px wide.
- Test: a raster or size test with px, em, percent, auto and negative margins.

### 57.51b Static position inside an inline (CSS2/abspos/static-inside-inline-002): skip

- Picture, all three: green at y 16-88 with red below it at 88-188, part of the sentence covered. Reference: green at 88-188, no red. All pass near .96.
- The wrapper stands where CSS puts it (its -100 px margin). The absolute box must take its static position one 100 px line lower,
  because the inline's left border makes the line before it a real line (CSS 2.1 section 9.4.2). All three put it at 0.
- Not fully traced. On web Chrome does the layout itself, from an almost identical tree, so Chrome may simply fail this test. That was not checked.
  The queue should not call it a renderer defect on web until it is. One document, no failing cell.

### 57.51c Red strip in s-11-1-1b-001 / -008 / -009

- Picture, all three platforms: a red strip above the black square. Black should start at y 78, and nothing should show above it.
- **Web cause (new)**: `TAG_ALLOWLIST` in apps/web-harness/src/sdui/ComponentRenderer.tsx (line 745) has table, thead, tbody, tfoot, tr, td and th, but not `caption`.
  A `<caption>` is drawn as a `<div>`, which Chrome wraps in an anonymous cell inside the grid. The comment in UaBoxlessDisplay.ts says `caption` is in the list; it is not.
  - Fix: add `caption` (one word) and correct the comment.
  - Reach: 7 scored documents with a caption, all pass on web. Six become right: s-11-1-1b-001, -008, -009 (simulated 1.0000), css-tables/caption-relative-positioning (.9842,
    red frame around two green bars), CSS2/abspos/table-caption-is-containing-block-001 (.992) and table-caption-passes-abspos-up-001 (.9955). The last three are expected from the
    pictures, not simulated. s-11-1-1b-002 changes and stays at about .989: its reference has a 60 px margin the test has not.
  - Risk: very low. Test: a caption renders as `<caption>`.
- **Native cause**: the overflow clip sits around the whole table, caption included. CSS 2.1 section 17.4 puts it on the grid box only.
  iOS also gives a table that holds only a caption the 2 px border-spacing band (`TableSeparatedTracks.outerBandApplies`).
  Android has no such band: its three caption pictures are already right.
  - Fix: before layout, split a table with a caption into a wrapper block with the caption(s) and the table without them, top or bottom by `caption-side`. Margin and position go to the
    wrapper; clip, border, background and size stay on the grid. A grid without rows has no height and no band.
  - Files: new K table/TableCaptionWrapper.kt and S StyleEngine/table/TableCaptionWrapper.swift, one call in each ComponentRenderer.
  - Reach: the same 7 documents, all pass (.9825 to .9967), none within .01 of the line.
  - 9 false passes become right: s-11-1-1b-001, -008, -009 on both natives (simulated .9992 / .9983), and the three caption tests on iOS.
  - Risk: medium. The three Android caption tests are right today and must not move. An absolute box inside a caption keeps the caption as its containing block.

## 57.7 Markers for boxes that are list items by `display`

### 57.7a Natives

- Picture: css-lists/change-list-style-position-002 (.9966 both) has no outer bullet and no "1."; display-flow-root-list-item-001 (.9831 / .9844) has none of its five bullets.
- Cause, confirmed: `ListItemMarkerGate` (.kt / .swift) accepts only `list_item`, not `FLOW_ROOT_LIST_ITEM`, and `rendersOwnLeadingMarker` accepts only `inside`.
- Fix: accept both displays, and hang an outside marker with the existing outside-hang code. No marker when `::marker { content: none }`,
  when `list-style-type` is none, or when the box clips its overflow.
- Files: K lists/ListItemMarkerGate.kt, core/renderer/ComponentRenderer.kt; S StyleEngine/lists/ListItemMarkerGate.swift, Renderer/ComponentRenderer.swift.
- Reach: 17 scored documents have a list-item display. The ones that must not change and need a guard: counter-reset-reversed-list-item and -start (.9991 / .9982, `content: none`),
  all-prop-001 (.9641 / .9642, clipped), first-letter-list-item-dynamic-001, anchor-position-multicol-011 (no bullet in its reference). None within .01 of the line, but all-prop-001 is the thinnest.
- Cells: none turn. 2 false passes become right (position-002 on both natives). display-flow-root-list-item-001 gets its bullets on both and keeps its float fault.
- Risk: medium, because a wrong guard adds a bullet to a passing page.

### 57.7b Web

- Picture: in change-list-style-position-002 (.9981) and -003 (.9941) the marker and its text stand on two lines, and the text runs out of the box.
- Cause: `renderEmptyContent` in apps/web-harness/src/sdui/ComponentRenderer.tsx (line 1043) returns bare text only for `li`, widgets and inline tags. A `div` with `display: list-item` gets a block placeholder.
- Fix: also return bare text when the computed `display` is a list item. Capture mode only, as the existing rule.
- Reach: 5 documents: the two targets, css-cascade/all-prop-001 (.9822), display-flow-root-list-item-001 (1.0) and first-letter-exclude-block-child-marker (fails; expect no change of verdict).
- 2 false passes become right. Risk: low; check that display-flow-root-list-item-001 stays at 1.0.

## 57.48 Float after text (CSS2/abspos/between-float-and-text): skip

- Picture: iOS (f .9221) green at y 68-268, red to 328. Android (f .9527, stopped by a veto) green 40 px high, red below. Reference: green 88-288.
- Four gaps: static position of an absolute box after text, the margin and paint order of the float under it, a negative page-level margin, and a line that holds only a no-break space.
  All four are needed at once for two cells.

## 57.52 Three rules

- a. Android `OutOfFlowOnlyBox.collapses` needs a transform; `ZeroHeightOverflow` acts at exactly 0 px. Code read, conditions as the queue says. The general rules would touch 27 and 98 documents,
  most of them passing, and no failing cell is known. Skip.
- b. `TranslatePercent` holds back under `backdrop-filter`. Code read, both natives as described. It needs the backdrop sample geometry first. Skip here; it belongs with the backdrop items.
- c. An empty child turns the collapse plan off. The port says one scored document changes: css-tables/anonymous-table-cell-margin-collapsing. iOS (.9703) is 50 px too tall;
  Android (.9955) is right apart from a black 1 px grid line, which has another cause. The queue's "every container with an empty child is in reach" is too wide. One false pass; skip, or take with 57.40a if that file is open.

## 57.53 Margins, Right to left: skip

- Relative box in rtl: 3 scored documents have one with an inset (css-flexbox/abspos/abspos-autopos-*-rtl), and all pass above .996. No picture shows the mirrored offset.
- `left` plus `right` on an absolute rtl box: 0 scored documents. `rotate()` on an rtl box: 0. These are unit-test work.
- `composedRootHoistBand` and the vertical flag: the wave-56 note measured a band of 0, no picture.
- Not checked at the code: `hoistGates` outside capture mode, `margin: auto` across an iOS flex row, and the page-level plan that gives up on one box.

## Notes for planning

- 57.2, 57.40a, 57.40b and 57.40c edit the same margin files on both runtimes. 57.1 and 57.7a edit the same list code.
- 57.7b and the web part of 57.51c edit the same file, in different places.
- Order inside the margin group: 57.40c, 57.2, 57.40a, then 57.40b.
- Seen in passing, not in this area: css-tables/absolute-tables-010.tentative has transparent text that all three platforms paint black, and iOS does not wrap it.
