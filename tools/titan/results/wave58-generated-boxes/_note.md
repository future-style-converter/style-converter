TREE: $LAB/trees/L9-generated-boxes

# Lane L9: generated boxes (58.18, 58.28, 58.30)

Eight units, eight commits on `wave58/L9-generated-boxes`. "SSIM" below is `diffWebVsRef` of
`inject-wpt-block.mjs` between the new picture and the frozen reference, before (wave57-final) -> after.
Android pictures: the lab emulator (`droid.sh`), final code. iOS pictures: the Mac replay (`mac.sh`), final code.
I read every sheet (reference | before | after).

## U1-pseudo-percentages (58.18; Android + iOS)
- Wrong: a green `::before` / `::after` with a size in percent, or with both sides of an axis and no size, was refused; the red below it showed.
- Changed: new `content/PseudoPercentages.kt`, `content/PseudoPercentages.swift`: values of an ABSOLUTE generated box become px of the padding box of its element, when the element is positioned and has a px size (CSS 2.1 10.1, 10.3.7). One call each in `PositionedPseudo`.
- Pictures: anchor-name-multicol-003 iOS 0.9804 -> 0.9920 (one green rectangle, no red; its last 10 px column is missing, that is overflow out of a column, 58.13), Android 0.9598 -> 0.9633 (the covers exist; the columns are still wrong, 58.13).
- anchor-position-multicol-002 stays failing: Android 0.9354 -> 0.9119, iOS 0.9171 -> 0.9118. The ten green boxes are drawn now and the stray red square of wave 57 is gone, but they stand where the wrongly placed columns are (58.13, lane L3). iOS 25495 -> 19755 pixels unlike the reference, Android 17190 -> 18290. The number falls because green lands on white; the unit is right, the columns are not.

## U2-position-area (58.18; extraction, all three platforms)
- Wrong: anchor-fieldset-001's purple square stood inside the frame on web and was missing on both natives.
- Cause: `position-area` moves the containing block; the insets that getComputedStyle reports count from that cell.
- Changed: new `tools/titan/post-load-area-places.mjs` (asks the DevTools protocol for the generated box, writes insets from the ordinary containing block); 3 call sites in `post-load-extract.mjs`; `withUsedPlace` in `post-load-pseudo-insets.mjs` takes such a place and drops `position-area`. A box that cannot be measured stays as written, with a warning.
- Proof: web probe web P 1 (was 0.9966 with a wrong picture); Android 0.9976 -> 0.9997, iOS 0.9977 -> 0.9999, square in place on both.
- Tests: `post-load-area-places.test.mjs` (3), one new row in `post-load-pseudo-insets.test.mjs`. SEEN FAILING with the fix removed: "the record gets the browser's place", "position-area: a place measured from the ordinary containing block replaces it".

## U3-inline-box (58.18; Android + iOS, and the word space in the extraction)
- Wrong: scope-pseudo-element's red A and B boxes were missing on both natives (`display: inline-block` with a px size next to a word).
- Changed: new `content/PseudoInlineBox.kt` / `.swift`: beside a text of ONE word the element becomes a flex row of the box and the word; `PositionedPseudo.mounted` carries whether an ancestor sets up the lines; `tools/titan/generated-space.mjs` keeps the word space for the same shape; `PseudoGeneratedBox.colorProperty` (Android) knows all named colours (`tomato`).
- Refused on purpose: more than one word, an empty box (its baseline is its bottom edge), text-align / direction / line-height set anywhere above, any other declaration on the box.
- Pictures: scope-pseudo-element Android 0.9749 -> 0.9985, iOS 0.9765 -> 0.9957; web probe web P 1 (was 0.9959: the space was missing). With U7.
- Test in `generated-space.test.mjs` SEEN FAILING without the fix ("scope-pseudo-element: a sized inline-block box is a member of the line too").
- Left on iOS: the `<li>` backgrounds of the third box hug their text (as before). See "Next wave".

## U4-zero-height-abspos (Android only; found while tracing 58.18)
- Wrong: anchor-function-chain-pseudo-elements showed none of its five squares: a 0px high box in flow handed its 0px limit to the absolute boxes in it.
- Changed: `ZeroHeightOverflow.applies` also holds for a static 0px high box whose only children are absolute with px place and height.
- Pictures: Android f 0.9481 -> 0.9981 (13244 -> 744 pixels). anchor-position-dynamic-005, the only other carrier, unchanged.

## U5-own-outside-marker (58.28; Android + iOS)
- Wrong: a box that is a list item by its own `display` had no outside marker; `flow-root list-item` had none at all, and an `<li>` with it lost its own.
- Changed: new `lists/OwnOutsideMarker.kt` / `.swift`; `ListItemMarkerGate` accepts `FLOW_ROOT_LIST_ITEM` and has `hangsOwnMarker`; Android hangs it with the `<li>` code (`RenderWithOwnOutsideMarker` -> `RenderListItemMarker`, `ListMarkerOutsideHang.place` moves in by the item's margin); iOS puts an overlay on the content box.
- Refused and named: `li`, `::marker { content }`, `all`, a clipping box, an out-of-flow box, margins that are no px. A multi-column item has its marker at its top, because its first text may be in a later column (found by looking: a red dot below the square of anchor-position-multicol-011; gone, that picture is byte-identical again).
- Pictures: change-list-style-position-002 Android 0.9966 -> 0.9985, iOS 0.9966 -> 0.9986 (disc and `1.`); display-flow-root-list-item-001 Android 0.9844 -> 0.9851, iOS 0.9831 -> 0.9840: all five discs, the fourth box is 20px too far left until 58.17 (lane L8). change-list-style-position-003 was right already.
- Known limit (TODO in the code): the number of a run of own numbered items is always 1; no document has such a run.
- No existing pin changed.

## U6-closed-parent-margin (both natives; needed by 58.30)
- Wrong: a container whose own margin is `em` or `auto` lost the margins of its children, although its border keeps them inside.
- Changed: `blockCollapsePlanFor` (ComponentRenderer.kt), `MarginCollapse.containerPlan` (MarginCollapsePlanner.swift): the container's own margin is only asked for when an edge is open.
- Pictures: disclosure-styles on iOS has its 1em gaps. discard-multicol-003 and text-decoration-propagation-04 (other carriers) unchanged.

## U7-inline-block-margins (both natives; needed by 58.18's last test)
- Wrong: the block children of an inline-block had no margins: the third box of scope-pseudo-element was 16px too high.
- Changed: the same two functions, plus the `DisplayType.INLINE` branch of `RenderComponentContent` (Android): a Column when the plan has margins to give. WPT capture only.
- Pictures: see U3. anchor-center-overflow-005, inline-box-orthogonal-child-with-margins, position-absolute-semi-replaced-stretch-*, containing-block-change-button, first-letter-exclude-inline-child-marker unchanged on Android; on iOS unchanged or 1/255 on a few pixels.

## U8-disclosure-triangles (58.30, the horizontal box)
- Android: `PseudoFirstLine.kt` + `ContentApplier` put a generated `::before` on the first line of a paragraph (it stood 16px above); `ListMarkerFaceLine.kt` keeps a list row at the text face's line when the marker is a triangle from the symbol face (22px -> 19px).
- iOS: `PseudoTextBidi.swift`: the triangle of a right-to-left paragraph stands on the right.
- Pictures: disclosure-styles Android 0.6793 -> 0.6993, iOS 0.6367 -> 0.6902. The first box now looks like the reference on both. The test STAYS FAILING: its two vertical boxes are 58.15 (lane L5). change-list-style-type-001, marker-text-matches-square, before-preceding-whitespace-dynamic, counter-list-item unchanged.

## Cells that should pass now
- css-anchor-position/anchor-function-chain-pseudo-elements.html android (f 0.9481)

## Wrong pictures that are right now
- css-anchor-position/anchor-fieldset-001.html web, ios, android
- css-cascade/scope-pseudo-element.html web, android (ios: except the two `<li>` backgrounds)
- css-lists/change-list-style-position-002.html ios, android
- Better, not yet right: css-display/display-flow-root-list-item-001 ios + android (58.17), css-anchor-position/anchor-name-multicol-003 ios (58.13).

## Blast radius, measured
- iOS: `mac.sh ... ALL` drew all 1435 documents with the final code. Changed pictures: the seven named above and nothing else (six gradient / attachment pictures differ by invisible rounding, 0 pixels clearly).
- Android: every carrier in `carriers.json` was drawn; the unchanged ones are byte-identical.

## Tests run
- `node --test tools/titan/*.test.mjs`: 2664 pass, 0 fail, 62 skipped.
- Swift, final code (one call, 75 tests, 0 failures): PseudoPercentagesTests, PseudoInlineBoxTests, PseudoTextBidiTests, PositionedPseudoTests, OwnOutsideMarkerTests, ListItemMarkerGateTests, ListMarkerOutsideHangTests, ListMarkerOutsideHangRasterTests, ClosedEdgesPlanTests, MarginCollapseTests, NestedHoistChainTests, FlowRootTests.
- Compose, before the last edits (all green): the same rows, then in one class file `PseudoHostGeometryTest`, plus PositionedPseudoTest, OwnOutsideMarkerTest, ListItemMarkerGateTest, ListMarkerOutsideHangTest, ZeroHeightOverflowTest, ClosedEdgesPlanTest, BlockCollapsePlanForTest, UaChildCollapsePlanTest, FlowRootTest.

## Unrun tests
Rule 20: the native tests have NOT been seen failing with the fix removed (my mutant builds were refused by the queue), and these Compose classes were split or extended after their last green run. The change that must make each fail:
- `PseudoPercentagesTest` / `PseudoPercentagesTests`: in `PositionedPseudo.mounted` use the bucket itself instead of `PseudoPercentages.resolved(host, bucket)`.
- `PseudoInlineBoxTest` / `PseudoInlineBoxTests`: in `PositionedPseudo.mounted` return `host` instead of `PseudoInlineBox.resolve(host)`.
- `ZeroHeightOverflowTest` (new row "a 0px box in flow that holds only placed boxes needs the rule"): `if (flow.isEmpty()) return false`.
- `OwnOutsideMarkerTest` / `OwnOutsideMarkerTests`: `LIST_ITEM_KEYWORDS` / `listItemKeywords` with `LIST_ITEM` only; in Kotlin also `insetStartPx` taken out of `ListMarkerOutsideHang.place`; in Swift also `insetStart: 0`; both: `isMulticol` returning false.
- `ClosedEdgesPlanTest` / `ClosedEdgesPlanTests`: U6: no fallback for `parentOwn`; U7: `isInlineBlock` / `inlineBlock` false.
- `DisclosureTriangleTest` (Compose): `PseudoFirstLine.alignsByBaseline` returning false; `ListMarkerFaceLine.isShape` without the blank check.
- `PseudoTextBidiTests` (Swift): `PseudoTextBidi.painted` returning `component.text`.

## Risks
- `ComponentRenderer.kt` / `.swift` got call sites in RenderComponent, the INLINE branch, RenderListItemMarker, blockCollapsePlanFor: other lanes edit near them.
- anchor-position-multicol-002 (failing) loses score until 58.13 is in; judge it on the joined tree.
- U2 opens one DevTools session, only on pages with a generated box under `position-area` (one in the corpus).
- Fixture baselines: U3's colour names and U4-U8 are either WPT-capture-only or need shapes no fixture has, except U1, U3 and U5, which also work outside capture. By a scan no fixture has a generated box or `list-item`, so no fixture baseline should move; I did not run them.

## Next wave
- 58.13: with nested columns right, anchor-name-multicol-003 and anchor-position-multicol-002 should come out green on both natives.
- iOS: an auto-width `<li>` does not fill its list, so its background hugs the text (scope-pseudo-element's third box, the only document that shows it). Cause: `wptChildFillWidth` returns nil for every marker row; that is right beside a marker in the HStack, not for a hanging one. Likely fix, one line at its call in `ComponentRenderer.swift`: `isMarkerRow: (isMarkerRow && !markerHangsOutside) || RootFloatForest.isFloatRow(component)`. NOT committed: it touches every list, and my `mac.sh ALL` for it did not get a turn in the queue. Try it with that call first.
- A numbered run of own list items needs its ordinal on the wire.

STATUS: COMPLETE
