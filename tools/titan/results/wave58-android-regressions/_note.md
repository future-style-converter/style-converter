TREE: $LAB/trees/L40-android-regressions

# L40 android-regressions

Base: wave58/join (6714e36e9). Branch wave58/L40-android-regressions, 7 commits, Compose only. No Swift file is
touched. `git merge-tree` with wave58/L37-ios-regressions (at 2835baca6) is free of conflicts.
All numbers are pixels unlike the reference from droid.sh (lab emulator): wave57 -> present join -> now. "Now" is
one run over 109 documents with the last commit (U7). I opened the pictures of every target page and of the
neighbours named below; the rest I compared by number only.

## Units

### U1-currentcolor-text-list (d2f4ae9e2)
- Wrong: css-color/currentcolor-003, words grey. L6 made the text read a list that starts from the DECLARED
  properties (`VerticalFlexAxes.turned(component, declaredProperties)`), so L11's resolved `currentcolor` was lost.
- Changed: `VerticalFlexAxes.flowList` = turned + `CurrentColorLayers.resolve`; one call site in ComponentRenderer.
- iOS: right already (seen in the join's picture).

### U2-margins-need-room (550736f36)
- Wrong: anchor-scroll-chained-fallback (orange square) and change-list-style-type-002 (word of item 5). A margin takes
  its px from the height limit first. The rules that lift the limit (ScrollBoxContent, L24 U9; ZeroHeightOverflow, L2 U3)
  counted heights only, so the box between the margins got 0px.
- Changed: `ContentHeightFloor.withMargins` / `marginsPx`, used by both rules.
- Numbers: 40000 -> 10000 -> 0; 1002 -> 495 -> 402.
- Neighbours: 13 documents meet the new condition; 10 selectors/invalidation pages are unchanged, and
  filter-effects/backdrop-filter-edge-behavior is not moved by this lane: 1420 in the join and now (3122 in wave57).
- iOS: right already.

### U3-system-face-baseline (254e20853)
- Wrong: css-counter-styles 201, 203, 204, 206 about 3px low. The item text was that low before the wave too; only the
  decimal markers used to stand right. Android splits the leading around the fallback face (CJK ascent 1.16em), and
  HalfLeadingBaseline refuses a step of 2px or more.
- Changed: new typography/SystemFaceLine.kt, called for text, marker and ::before/::after. It also counts the half that
  the line box snap already moved. My first version did not, and stood 2px too HIGH; the pictures showed it.
- Numbers: 201 9649 -> 8834 -> 4472, 203 2377 -> 2304 -> 1542, 204 7884 -> 7467 -> 3518, 206 2369 -> 2267 -> 1555.
  Best vertical shift against the reference is now 0px on all four, on cjk-decimal 001, 004, 005 and counter-cjk-decimal,
  hanging-punctuation-first-002. hanging-punctuation-inline-001 is 1px off (32px letters).
- Not covered: several lines that are further apart than their CSS boxes, and a declared font family
  (hanging-punctuation-block-bound-001 stays 6px low, as before).
- iOS: CJK pages about 1px low at most; left.

### U4-auto-makes-no-columns (2a83ff2ab)
- Wrong: attachment-local-positioning-5, clipping-image-3/-6, clipping-color-3/-6. The documents read back after their
  script now carry `column-count: auto; column-width: auto`. Compose asked "is it declared", made one column of the
  box, and that column cut the absolute child at the CONTENT box.
- Changed: `MultiColumnExtractor.makesColumns` (css-multicol-1 §2), asked by extractDisplayConfig and the three sizing rules.
  Other readers still refuse on the mere presence of these two properties (FloatClearanceModel, FractionalStack,
  FloatAvoidPlan, OwnOutsideMarker and more): no wrong picture known, not changed.
- Numbers: positioning-5 1559 -> 534 -> 54; the others with U6.
- iOS: right already (`isMulticolContainer` reads the value).

### U5-span-fills (959dc3529)
- Wrong: scope-visited, backgrounds 1px low. Android fills the line box behind a span, and the 1px baseline step moves that
  fill down with the letters. The span fills were 1px low before the wave as well; L15 U7 made the link a span too.
- Changed: new typography/inline/SpanFills.kt takes the backgrounds out of the text and paints them from the baseline.
- Numbers: 1982 -> 2063 -> 1649; coral is on rows 16 to 36 like the reference.
- 47 documents have such a span; 7 besides scope-visited moved, all closer to the reference: four caret pages of css-ui,
  first-letter-background-image and its -dynamic twin, attr-style-sharing-1.
- iOS: the same fill is about half a pixel low (row 16 is half covered). Not repaired.

### U6-see-through-border (9e82568d8)
- Wrong: clipping-color-6 and -image-6 after U4: the child showed between the two lines of the double border, because
  overflow was cut at the border box. This fault is older than the wave.
- Changed: `PaintContainmentClip` also cuts at the padding edge for a box that clips both axes and has a double, dashed,
  dotted or translucent border.
- Numbers: color-6 22218 -> 8351 -> 346, image-6 48567 -> 8422 -> 440, color-3 31900 -> 11010 -> 10, image-3 60048 -> 11052 -> 52.
  The other 8 clipping pages have the same numbers as in the join.
- iOS: the round clip of these pages is L37 U2's; not checked here.

### U7-text-shadow-blur (7ceb15f26)
- Wrong: the words of currentcolor-003 were pale and soft even with U1. Android makes a deviation of 1.65px from a 2px
  radius, CSS means 1px. Box shadows already convert it (`ShadowApplier.blurMaskRadius`); text shadows did not.
- Numbers (U1 + U7): 18690 -> 2621 -> 1333. iOS was right already.
- NOT limited to WPT capture: Android baselines with a blurred text shadow can move (below). I did not draw them.

## Pages without a fix
- display-flow-root-list-item-001: right with the present join (1362 -> 152): grey box and 4th bullet are in place.
- arabic-indic/102: not repaired. Rows start at 95 126 158 189 220 251 283 314 345 376 408 now, reference 94 125 157 188 220
  251 282 313 344 376 408, before 95 126 157 188 219 250 281 312 343 374 405. So most rows are 1px low now, two of them (the
  third and fourth) were exact before, and the lower half, up to 3px high before, is within 1px. Better as a whole. I did not trace the last pixel.
- anchor-position-multicol-004 (blank below the text) and -002 (red): NOT fixed, and there is no small general fix. Both need
  a transformed box cut across the columns together with the absolute boxes in it. The planner that can cut boxes
  (MulticolBoxTree) refuses transforms, margins, positioned boxes with insets and generated content, and -002 has all four.
  Unit L3 U2 stacks the children (right by CSS), which moved them out of the visible column. Before the wave both were wrong
  in another way. The present iOS and web pictures of -004 are blank too; web -002 is right, iOS -002 red.

## Tests
Focused classes: 0 failures with the fixes. With all fixes taken out at once, each unit's test was SEEN failing: CurrentColorLayersTest,
ScrollBoxContentTest, ZeroHeightOverflowTest, SystemFaceLineTest, MultiColumnDeclaredValuesTest (D4), SpanFillsTest,
PaintContainmentClipTest; U7 separately (CurrentColorLayersTest, TypographyWave2Test).
SpanFillsTest pins the taking out of the fills and the geometry; the drawing itself is proven by pictures only.
D4 adds the two `auto` values to the wave57 box by hand, because the run of record does not have them.
Changed pin: TypographyWave2Test "text-shadow first layer", 4 -> 2.598 (it held the unconverted radius).
Many of these tests SKIP in a lane tree without the run of record: I copied wave57-final's per-test-ir into my tree.
Full :runtime suite (after U6, before U7) with that copy: 4409 tests, 3 failed: FloatAvoidPlanTest (census), OutOfFlowContainingBlockTest (P3 P4)
and TransformMarginBoxTest (negative margin). The same three fail on wave58/join without my commits. THE JOIN OWNER HAS TO LOOK AT THEM.

## Fixtures whose Android baselines may move
- U7: fixtures/visual-test.json TextShadow_Simple, TextShadow_Glow (and their rows in visual-test-controls.json);
  fixtures/properties/typography/text-shadow.json (all rows with a blur); audit-phase12.json Typography_TextShadow_*;
  fidelity/typography.combos.json Typography_C18_TextOverflow; fidelity/trees/inheritance-extended.json IE_TextShadow.
- U4: fixtures/properties/columns/longtail.json ColumnCount_Auto, ColumnWidth_Auto; fidelity/columns.combos.json Columns_TextBlock.
- U6: a scan of fixtures/ found no box with such a border and clipped overflow.

## For the next wave
1. A box with absolute children cut across columns (anchor-position-multicol-002, -004).
2. The half pixel of inline backgrounds on iOS.
3. The other readers of `ColumnCount`/`ColumnWidth` that do not look at the value.
4. SystemFaceLine for several lines and for declared families.

Left behind: tools/titan/runs/wave57-final (per-test-ir only, 11 MB, gitignored) in my tree. git status is clean.
STATUS: COMPLETE

## After the check (Fable, 117 pages drawn twice: 30 pictures change, all closer, none worse)

- U6 meets 13 pages, not 12 (background-attachment-local-hidden), U5 eight more pages with an inline background. All nine were drawn: unchanged.
- U4 also meets CSS2/floats-clear/clear-on-parent-and-child and css-overflow/column-style-change-triggers-relayout; both pictures are unchanged.
- `column-height` alone makes columns: the checker doubted it, headless Chrome 155 does it. The Compose rule stays. iOS (`ColumnsConfig`)
  asks only for count and width: open, no page has the shape.
- The two unused shadow builders in TextShadowApplier use the same blur conversion now; the comment of SpanFillsTest says what it pins.

STATUS: COMPLETE
