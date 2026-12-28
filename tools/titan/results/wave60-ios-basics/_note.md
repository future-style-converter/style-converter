TREE: <scratch>/trees/ios

# Wave 60, lane ios: basic layout of ordinary pages on the iPhone

Paths are below `runtimes/swiftui/Sources/StyleConverterRuntime/`. "Twin" names what the Android lane should
write; a twin that a file header names does not exist yet unless said so here.

The composed tree is rewritten in this order (`Models/IRComposer.swift`, end of `compose`):
`PseudoWithoutBox` (per node) → `ComputedLengths.resolved` → `StyledControl.applied` → `ComposedTreeRules`,
`FlexAutoMarginHug`, `AbsposStaticRehome` (as before) → `DrawnSmallCaps` → `PseudoSpan` → `AnonymousLine`
(with `AnonymousLineCut`).

## Commit U1: box-sizing (cause 1, step S1)
- Wrong: `* { box-sizing: border-box }` puts `BoxSizing` on every span; the readers of a line refused it.
- Changed: `InertInitialValue.isBoxSizing(_:)`, read by InlineSpanRing, MemberBox, WordBox, InertInitialValue.holds.
- A box with a size of its own is still refused: there `box-sizing` does count.

## Commit U2: pseudo-elements without content (step S2)
- `StyleEngine/content/PseudoWithoutBox.swift` `dropped`: `before`/`after` buckets whose `properties.content` is
  missing, `none` or `normal` go away when the tree is composed. The bucket is `{ properties: {…}, _text }`:
  ask `properties`, not the bucket (my first version did, and lost every real pseudo-element; the test shows it).
- `box-sizing` in a bucket is inert (`PseudoTextBridge.inertDeclarations`).

## Commit U3: lengths in em and rem (causes 4, 41, 50, 62)
- `Renderer/ComputedLengths.swift` `resolved`: one walk, own font size known → every `original {v,u: EM|REM}` of a
  length gets its `px`, and `original` is REMOVED (extractLength reads `original` first and answers "relative").
  em counts from the box's own size, for FontSize from the parent's. Unknown size (keyword, var) → left alone.

## Commit U5: lines (causes 10, 21, 34, 43, 65, 78)
- `typography/inline/MemberTextStyle.swift` (`own` of a member: letter-spacing px/em, line-height, family, small caps),
  `MemberCase.swift` (text-transform written into the merged text; `capitalize` refused: `host-text-transform`),
  `MemberFace.swift` (family and bold face of a member).
- `Models/AnonymousLine.swift`: phrase members without text around them get `meta.runs` (space where `ws-after`);
  among blocks they go into an anonymous block `<id>#line`.
- `Models/AnonymousLineCut.swift`: a box with runs that name phrase members AND blocks is cut into anonymous blocks.
  Refused: generated content, `meta.textStyles`, preserved white space, a child the runs do not name in order.
- `blockInlineAtomSegments` returns nil when the paragraph folds (links of a sentence were an atom row).
- `WordBox.badge`: an `inline-block` of ONE word with padding or a ground is a member with its box; `vertical-align:
  middle` of a badge in its own (smaller) size counts as baseline. Refused with a size, position, overflow or
  vertical margin of its own.
- `MemberBox.of` keeps `Border*Width: 0` when it filters inert values (else `border: 0 solid` becomes 3px).
- A line that is full to a pixel is not wrapped again by TextKit (`fillsUnit`).

## Commit U10: lines of boxes (cause 21, 82)
- `layout/BoxLine.swift` (pure: `groups`, `align`, `place`, `Strut`) + `Renderer/BoxLineLayout.swift`.
  Leading lines of two or more controls stay with InlineAtomBlockLayout. nil with a float, `display: none` or runs.
- `layout/FillsItsLine.swift` (cause 22): images, floats, `inline-flex`, `inline-grid` do not take the block fill.

## Commit U6: margins (causes 4, 9)
- `spacing/BlockMarginRun.swift` `plan`: pair by pair; `MarginCollapseOverride.ownsBands`, `Plan.untouched`,
  `Plan.override(at:)`; `MarginCollapsePlanner.pagePlan`.
- Refused: a floated child; log `margin-collapse emulation off for '<id>': floated child` (float lane).

## Commit U9: grids (causes 13, 15)
- `GridTrack.Kind.content` (min-/max-content), `GridTrack.collapses` (auto-fit), bare number = percent,
  `minmax(0, 1fr)`; `grid/GridRepeatCount.swift` `writeOut`; `GridStretchWidth.plan(… contentWidth:extent:)`:
  items with content are stretched; an item with `aspect-ratio` too (its height follows).

## Commit U11: flex rows (cause "Add to basket")
- `flexbox/FlexRowContent.swift` `plan`: items that grow beside items as wide as their text.
  Refused: an item nobody can measure, a side margin on a growing item, a row that is already full.

## Commit U7: tables (causes 18, 45, 55, 63, 73)
- `TableSpanGrid.isPlainTrack`, `CollapsedBorderConflict`, `TableContentsFixup.isBlock`,
  `TableSharedColumns.fromText`, `TableCaptionWrapper.wrap`, `TableCellExtents.yieldingImageWidth`,
  `TableColumnPlan.alignsText`.

## Commit U8: replaced content and corners (causes 6, 27)
- `ComponentStyle.isReplaced` cuts the picture at the curve; `object-fit: cover | none` is clipped.

## Commit U4: fonts (causes 26, 40, 52, 86)
- `InstalledNamedFonts`: Georgia, Helvetica, Verdana, Menlo, Trebuchet, Palatino, Iowan, Tahoma; `ui-*` names are skipped.
- `SystemUiLine.system`: `kCTFontOpticalSizeAttribute: "auto"`; UIKit's system font is 0.3px per letter wider below 20px.
- italic is measured in its own face; `small-caps` changes lower case only; `Models/DrawnSmallCaps.swift` draws the
  small capitals (0.7 of the size) for a named face without them. Refused under an inherited `small-caps`.

## Commit U8 too: `text-align: left | right` under rtl (cause 51)
- `TextAlignExtractor`: physical sides; SwiftUI's leading edge is the right one there.

## Commit U12: whole boxes in columns (cause 42)
- `columns/MulticolWholeBoxes.swift` `holds` (every child `break-inside: avoid`), `distribute` (in order, least height).

## Commit U13: generated boxes (cause 23)
- `content/PseudoBoxStyle.swift` `typed`: border-radius, box-shadow (one, no spread), one translate, color, font-weight,
  text-align, line-height px. Anything else refuses the box as before (`pseudobox-unsupported-<role>-<prop>`).
- `PositionedPseudo.besideLine`: a positioned box beside a sentence with `meta.runs`.
- `content/PseudoSpan.swift`: an inline box with only margin-left/right and colour becomes a `<span>` member.

## Commit U14: controls (cause 8)
- `widgets/StyledControl.swift` `resolve`: a control with an author background or border is an ordinary box.
  Checkbox and radio stay native and lose ground, border and padding. Log: `styled-control:select-arrow`.
  `rows` of a textarea is not on the wire: always 2.

## Rules found after the first drawing (all in the commits above; the twin needs them)
- `AnonymousLine` leaves alone: a wrapper that `MemberChain` merges (`isChain`), a vertical writing mode, one lone member
  with a ground and no padding or corner (`isLoneGround`), `<br>` with its own `LineHeight`, members with `meta.textStyles`.
- `BoxLine.groups`: a streak of only `<br>` is a block (the wire gives it a height); a streak needs an atom (inline-*,
  replaced, control) or, among blocks, phrases without ground; every other child of it must be `AnonymousLine.isMember`,
  else nil; native controls that stand each alone on their line -> nil.
- `BoxLine.hugs`: children of a line take no block fill, EXCEPT an inline box around a block (CSS 2.1 9.2.1.1); without
  that exception css-break/block-in-inline-008 and -014 lost their green.
- `MemberTextStyle`: a member line-height above the paragraph's is refused, log `member-prop:LineHeight-higher`.
- `MemberBox.linePx`, `WordBox.linePx`: a badge's ground is as high as its own line height.
- `LineBoxMetrics.drawnLineHeight(_:faceName:)`: the measured distance of drawn lines (five lines once, cached).
  Not for Helvetica, Times, Courier, Palatino: there the text engine that measures adds a sixth, the one that draws does not.
- `SystemUiLine.italic`: an italic made from the system font loses its optical size; it is set again.
- `DrawnSmallCaps` leaves no `FontVariantCaps: NORMAL` on the host.
- `StyledControl`: the browser's own `Width` goes also when `FlexBasis` is declared; `display: contents | none` is left alone.
- `FlexRowContent`: side margins in px count; other units -> no plan. Measured widths are rounded up and get 1px.

## Proof
- `iosb/mut`: the same tree with every repair switched off: 26 tests of the 13 new classes, 42 failures, every class fails.
- One drawing with everything in; the single commits were cut out of the finished tree afterwards and were NOT built one by one.
- All SwiftUI test classes: 3292 tests, 3 skipped, 0 failures (macOS Catalyst), on the final tree.
- Fourteen old tests failed at first run. Pins changed because they fixed the old refusal:
  ClosedEdgesPlan (em margin unknown), LineStrut and RootFloatOverhang (em unknown; now asked with vw), NestedHoistChain,
  TextAmongBlocks, UABlockChildMargin B11, UABlockEdgeContext (two), FirstFragmentFold and InlineRunFlow (upper case of
  the host refused; `capitalize` still is), InstalledNamedFonts (Georgia), VerticalFlowContent (optical size).
- Three were right and the code was repaired: InheritedInk (a lone link without a colour of its own is no member, else it
  takes the paragraph's colour), UAMonoFace (`all` on a control: StyledControl stays out), UAButtonBox (a button with its
  complete computed style belongs to UAButtonBox).
- Known limit, pinned as it is: a list of only empty items lets 16px out at both edges (32), the browser 16.
- Rule 20: 1435 of 1435 documents drawn, 8 pictures changed (pixels unlike the reference, before -> after):

| document | before | after | by eye |
|---|---:|---:|---|
| css-counter-styles/counter-style-at-rule/disclosure-styles | 7268 | 3898 | better |
| css-writing-modes/direction-upright-002 | 39556 | 37910 | better, still wrong |
| css-text/hyphens/hyphenate-character-005 | 3364 | 3359 | same |
| css-writing-modes/direction-upright-001 | 12134 | 12141 | same |
| css-counter-styles/counter-suffix | 831 | 870 | same (sub-pixel) |
| css-text/bidi/empty-span-001 | 2274 | 3022 | WORSE by up to 1px: Hebrew letters stand further left |
| selectors/dir-selector-change-004 | 195 | 551 | WORSE by up to 1px, same reason |
| css-text-decor/text-decoration-inset-025 | 64952 | 69829 | number WORSE; the text now wraps inside its columns as in the reference, the old picture overlapped; still wrong |

  The two 1px shifts come from `text-align: left` under rtl (commit U8): the text is a fraction wider than its baked box.
  "None worse" is therefore not fully met; the gate has to decide about these three.
- carriers.json: which commit moves which of the 8 pictures is read from the kind of change, not measured per commit.
- The switch-off run was made before the last repairs of the day (03:31); the tests added later were not run against it.

## The 30 pages (share of unlike pixels in %, page height in px)

| page | Chrome height | before | after | height before | height after |
|---|---:|---:|---:|---:|---:|
| admin-dashboard | 835 | 5.4 | 2.3 | 830 | 829 |
| api-reference | 1198 | 9.6 | 6.8 | 1271 | 1178 |
| blog-pull-quote-drop-cap | 1309 | 15.6 | 11.7 | 1309 | 1309 |
| club-homepage-2008 | 1172 | 17.1 | 12.5 | 1140 | 1174 |
| comment-thread | 1150 | 11.7 | 11.8 | 1359 | 1235 |
| contact-corporate | 1150 | 35.0 | 4.6 | 1319 | 1149 |
| curriculum-vitae | 795 | 13.3 | 4.2 | 1229 | 795 |
| docs-getting-started | 1369 | 31.9 | 4.7 | 1905 | 1369 |
| encyclopedia-entry-infobox | 1054 | 22.7 | 19.8 | 1483 | 1385 |
| event-schedule-speakers | 1409 | 16.8 | 3.9 | 1479 | 1409 |
| faq-membership | 1173 | 13.2 | 4.6 | 1255 | 1173 |
| greenfold-landing | 1296 | 19.8 | 3.3 | 1253 | 1296 |
| interview-bold-questions | 1215 | 12.1 | 5.7 | 1450 | 1216 |
| library-hebrew | 1439 | 14.5 | 9.7 | 1505 | 1463 |
| magazine-feature | 1633 | 13.4 | 11.4 | 1633 | 1633 |
| news-article-floated-photo | 1236 | 16.1 | 13.4 | 1383 | 1325 |
| newsletter-email | 1195 | 28.5 | 1.1 | 1133 | 1195 |
| order-confirmation-email | 1062 | 15.4 | 5.2 | 985 | 1066 |
| portfolio-masonry | 1319 | 29.4 | 5.0 | 1307 | 1319 |
| press-release-floated-logo | 950 | 17.9 | 3.0 | 1007 | 950 |
| pricing-plans | 1418 | 17.2 | 2.4 | 1524 | 1418 |
| product-grid | 1222 | 50.6 | 8.0 | 2140 | 1225 |
| product-page | 1295 | 18.4 | 1.8 | 1811 | 1295 |
| property-listings | 1383 | 19.3 | 1.8 | 1383 | 1383 |
| recipe-floated-photo | 1029 | 11.6 | 12.7 | 1243 | 1132 |
| restaurant-menu | 1101 | 13.4 | 2.7 | 1201 | 1102 |
| settings-screen | 850 | 4.2 | 1.6 | 867 | 850 |
| shopping-cart | 1029 | 17.5 | 13.6 | 1429 | 1366 |
| signup-form | 1058 | 13.4 | 7.3 | 1090 | 1056 |
| weather-forecast | 1022 | 4.8 | 0.9 | 1534 | 1022 |

Sum (before, after): 529.8 197.5

recipe-floated-photo is worse in the number: its paragraphs beside the float are now set as lines, and they still do not
flow around the picture (float lane).

## What is left
- Floats (float lane): recipe, blog, news, magazine (drop cap), encyclopedia (picture in the floated table), comment-thread,
  club (tabs), shopping (rows).
- Grid rows: items are not stretched to one height when the rows are `auto` (event-schedule, product-grid).
- `rows` of a textarea is not on the wire. The arrow of a styled select is not drawn. The gap of a fieldset's border at its
  legend is missing. A checkbox with `width: 100%` is not centred.
- library: the order of number ranges in Hebrew text (cause 83).
- signup: "... lend to friends." is 278.1 wide in 278 and wraps. api-reference: a code path wraps and the last status row
  lies over the border (20px too short). restaurant: the V badge is drawn italic.
- text-align left under rtl: place the text by its real width, then the two 1px shifts go.

STATUS: PARTIAL — auto grid rows, select arrow, fieldset gap; three corpus pictures differ more from the reference than before
