TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w59/trees/L5-vertical

Lane L5-vertical, wave 59. Branch wave59/L5-vertical, two commits on campaign/wave59. No wire key, no web change.
Scores are computed with the settings of inject-wpt-block (ssim.js fast, reference frame, overflow ink folded in).
iOS pictures are from the Mac replay, not from the simulator.

## U1-disclosure-styles (39e2d03c1), item 59.25
Page: css-counter-styles/counter-style-at-rule/disclosure-styles, both natives.
Wrong: in the vertical boxes the triangles lay beside their lines, rtl lines started at the top, the UA margins stood
above and below, and the lines were 19-20 px instead of 18.
Changed:
- VerticalFlowContent.resolve: in a vertical box the string marker of an inside item and an unstyled ::before become
  part of the text; UA block margins become left/right margins, collapsed.
- VerticalBoxLine.rewrite / place, VerticalLineBidi: a line with a shape word is laid out word by word, the shape upright;
  an rtl line stands at the bottom in bidi order. The ids of the words carry a mark so a word is not rewritten again.
- SystemUiLine: `line-height: normal` under `system-ui` is SF's rounded ascent + descent (15 + 3 at 16 px); iOS also draws
  the family in the system font (it drew Inter). Compose: ContentApplier holds a generated run to that line (lineBox).
- UprightLineMetrics.ofShape: the advance of an upright shape. ListMarkerSymbol: a text marker in that font.
All of it only in WPT capture, so no fixture baseline should move (not run).
Proof: Android drawn on the device: 12642 -> 5343 pixels, 0.7023 -> 0.9508. The bar is 0.95, so it passes by a hair.
  iOS on the Mac: 13310 -> 7268, 0.6905 -> 0.9094. All box borders on the reference's rows on both platforms.
  Tests VerticalFlowContentTest / VerticalFlowContentTests; the Compose ones were seen failing with the fix removed.
  U1 alone compiles and passes its focused tests on both platforms.
Pinned tests updated (they pinned "an rtl paragraph keeps its flow"): VerticalBoxLineTest `any other paragraph keeps its
  flow`, VerticalBoxLineTests testRewriteTakesOnlyTheCoveredShape.
Risk, iOS: NOT seen on the simulator. In the replay "closed ltr" is 70.0 px wide, in the reference 67.1, and that is most
  of what is left. Read directly, the simulator's SFUI.ttf and the Mac's SFNS.ttf both give 67.1 px, so the extra width may be
  Catalyst's alone. That was not confirmed: the cell is not forecast to pass, only to come much nearer.

## U2-direction-upright (20b5c4300), item 59.25
Page: css-writing-modes/direction-upright-001, both natives.
Wrong: the eight floats stood in one column, 2814 px high on the Mac replay; upright spans were boxes of their own.
Changed:
- RootFloatForest.hasOwnSize: a vertical float of auto size whose lines are words may join a float row.
- FloatDrop.layout (called by FloatRowPacking.layout when a run wraps between floats of different heights): CSS 2.1 9.5.1.
- FloatDrop.cleared: the top margin of a root that clears the row goes into the clearance (9.5.2).
- UprightSpans: `text-orientation: upright` spans, <br> and a <bdo> around the line are folded into the text of a
  horizontal or sideways line, or are words of their own in VerticalBoxLine. End-aligned vertical lines stand at the bottom.
Proof: Android drawn: 21014 -> 12447 pixels, 0.5472 -> 0.8289, page height 626 like the reference. iOS on the Mac:
  20380 -> 12134, 0.5542 -> 0.8299, height 628. Both rows look like the reference's. Both cells still fail.
  Tests UprightSpansTest(s), FloatDropTest(s), RootFloatForestTest(s); the Compose ones were seen failing with the fix removed.
Pinned tests updated: RootFloatForestTest `a vertical auto-size float leaves its whole run stacked` and its Swift twin
  testAVerticalAutoSizeFloatLeavesItsWholeRunStacked: they used this page as the stacked case.
What is left on the page: Chrome's upright Hebrew letters take about 21 px, ours 24 (fallback font), so letters are 3-6 px off;
  other glyph shapes. Not fitted.

## Checked for both
- Android: 84 documents drawn (every page with two or more floats, vertical floats or UA margins in a vertical box): only the
  two pages changed. After that one line moved (SystemUiLine.apply now runs behind the resolver, as on iOS; two wiring
  tests pin that hand-over); 11 documents redrawn, the two pages the same as before, the other nine unchanged.
- iOS: full Mac replay: 16 pictures changed. Two are ours. The other 14 differ by at most 2 of 255 levels and changed in
  other lanes' replays too (gradients, native buttons, backdrop filters, nth-child-of-attr-largedom): replay noise.
- Compose focused tests pass; 231 SwiftUI tests in 39 classes pass (1 skipped). The full suites were not run.
- The SwiftUI tests were not run with the fix removed.

## Dropped
- direction-upright-002: vertical tables with column groups, flex, grid and ruby in one page. Picture unchanged.
- line-through-vertical, iOS (59.43): the page asks for Times. The reference machine has the Mac's Times (line 63 px at
  50 px), the simulator only Times New Roman, so the run stands about 2 px left. The Mac replay has the real Times and
  cannot show the defect or a repair.
- hyphens-vertical-001 (59.43): the hyphen is 1 px low because we round the word's end and Chrome does not. Rounding down would
  fit one picture. The cell passes.

## For the next wave
- `text-align: right` (and `left`) in `direction: rtl` is mapped to end / start, the wrong side: TextStyleApplier.kt:572,
  TypographyExtractor.kt:478, TextAlignExtractor.swift:18. U2 works around it only for its folded text. Carriers: counter-suffix,
  css-text/bidi/empty-span-001, hyphenate-character-005, dir-selector-change-004.
- iOS: a vertical <ul> without a declared padding gets its 40 px UA padding across the lines, not along them (seen in a test
  raster; no corpus page seen with it).
- If disclosure-styles misses on the simulator, measure the width of its system font text first.

STATUS: COMPLETE
