TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w59/trees/L7-lines-lists

# Wave 59, lane L7: lines and lists

Branch wave59/L7-lines-lists, ten commits U1 to U10 on campaign/wave59 (49faae605).
"Score" is `diffWebVsRef` of inject-wpt-block.mjs on the picture against the frozen
reference. iOS pictures come from `mac.sh` (Mac replay), Android pictures from `droid.sh`.
"dev" is the recorded simulator picture of wave58-final, "mac" the replay of the unchanged
code. All 108 iOS pictures that changed in `mac.sh ALL` were scored; the ones that are not
noise were looked at beside the reference.

## U1 hyphen points (59.8, iOS)
- Wrong: SwiftUI cut a word at a dictionary point and looked up the rest as a new word:
  im/ple/men/tati/on, hy/phen/ati/on.
- Changed: `GreedyLineBreaker.split` puts the points on the word, `WordBreakOpportunities.
  Word.isRest` keeps the rest from being looked up again; `hasUnbreakableOverflowingLine`
  lost its `dictionaryHyphenation` argument (no point is left when a line overflows).
- Proof: hyphenate-character-002 ios 2594 -> 2339 pixels, 0.9823 (dev 0.9771) -> 0.9911,
  looked at: im/ple/men/ta/tion as in Chrome. The 30 other hyphens pages: unchanged.
- Tests: testTheRestOfAWordKeepsTheDictionaryPointsOfTheWord, testTheRestOfAWordIsNeverLookedUp;
  both seen failing with the fix removed. Removed with their function: three
  AutoHyphenationTests of `hasDictionaryOpportunity` (testLetterRunsOfFivePlusAreHyphenatable,
  testDigitRunsAndShortWordsAreNot, testTheLetterRunMustBeContiguous); it has no caller.

## U2 raised letter (59.41, iOS; the 2 px of Android)
- Wrong: the growth of a line under a raised member was known for the bundled face only. iOS
  refused the fold in a document font (-002: three lines) or drew without growth (-006: 7 px
  high). Android raised by Inter's ascent, 34 px for 36.
- Changed: `ShiftedSpanLineGrowth.Face` (iOS), called with the line height in use, `normal`
  included; the refusal in `InlineRunFlow` is gone. Android `InlineSpanContent.spanStyle(ascentEm)`
  and `DocumentFontTypefaces.ascentEm`.
- Proof: boundary-shaping-002 ios 1349 -> 299 pixels, 0.9694 -> 0.9989; -006 ios 975 -> 297,
  0.9832 -> 0.9991; android -002 735 -> 366, 0.9892 -> 0.9990; -006 432 -> 364, 0.9979 ->
  0.9992. Looked at. Pages with sup/sub in Inter (inset-005, -006, subelements-002, -003,
  decorating-box-001) are unchanged on Android.
- Tests: testTheLineGrowsInTheMetricsOfItsOwnFace, "spanStyle - a raised letter moves by the
  ascent of its own face"; both seen failing. MemberBoxFoldTests.
  testLengthRaisesTheLetterByItsOwnFontSize pinned the refusal (the defect) and was changed.

## U3 line strut (59.5, Android and iOS)
- Wrong: an empty inline-block of 50 px has no ink, was dropped, and the line stayed 20 px high.
- Changed: `LineStrut` (both), a strut in the text run; `ShiftedSpanLineGrowth` counts it;
  `InsideMarkerText` lets the marker join a text that struts follow.
- Proof: marker-text-matches-armenian ios 860 -> 91 pixels, 0.9752 -> 0.9998; android 843 ->
  117, 0.9756 -> 0.9994. Looked at. The only page of the corpus with this shape (script).
- Narrow on purpose: a box with a paint, a margin, an alignment, in RTL, or without px sizes is
  not taken; such boxes are dropped as before.
- Tests: LineStrutTest, LineStrutTests, seen failing.

## U4 marker ends the line (59.10, Android and iOS)
- Wrong: the space after an inside marker took room although nothing follows it: `001. ‣. 1.`.
- Changed: `ListMarkerEmptyItem.endsLineAfterMarker` (both): no gap, no trailing space of a
  `<string>` marker. iOS also gives the marker the height of the list's line (it stood 2 px high).
- Proof: name-case-sensitivity ios 2468 -> 1861 pixels, 0.9544 -> 0.9706, android 2131 -> 1842,
  0.9605 -> 0.9709; looked at, breaks its lines like Chrome. What is left is the width of the
  digits. The other 21 documents with empty items (script): iOS all unchanged; Android eight
  drawn, unchanged.
- Tests: ListMarkerEmptyItemTest / Tests, seen failing. ListMarkerSuffixGapRowSeamTest matched
  the text of the old call and follows it.
- OPEN DECISION, digits on web. Chrome sets `font-variant-numeric: tabular-nums` on `::marker`.
  The natives do this. The web runtime bakes inline markers with ordinary digits
  (`bakedMarkerPlan`). With tabular digits there (webprobe, not committed):
  armenian/css3-counter-styles-008 0.9981 -> 0.9516, name-case-sensitivity 0.9928 -> 1,
  cssom-negative-setter(-invalid) 1 -> 0.9954, cssom-pad-setter(-invalid) 1 -> 0.9973,
  cssom-range-setter(-invalid) 1 -> 0.9999. No cell is lost, but seven right pictures get
  worse: the references hold ordinary text there. Web is unchanged.

## U5 item fills its list (59.9, iOS)
- Wrong: every item with a marker counted as standing beside it and shrank to its text.
- Changed: `ListMarkerRow.takesWidth`, used for the fill width in ComponentRenderer.
- Proof: scope-pseudo-element 1603 -> 483 pixels, 0.9958 -> 0.9987, looked at. `mac.sh ALL`:
  no other list page changes by its width.
- Test: testOnlyAMarkerBesideItsItemTakesWidthFromIt, seen failing.

## U6 baseline row (59.27, half of 59.42, iOS)
- Wrong: Chromium rounds ascent and descent one by one and floors the half-leading. SwiftUI kept
  fractions, and text stood one row low where the fraction passes a half: 32 px in 40 px lines,
  24 px serif in 48, 80 px in 100.
- Changed: `LineBaseline` (new): a pinned label is moved by the rest, measured on the label itself
  (`firstTextBaseline`), only when it lands on another row and by less than 2 px.
- Proof: `mac.sh ALL`, 75 pages. Where dev and mac agree (39 pages) all go up or stay, e.g.
  first-line-line-height-001 0.9277 -> 0.9865 (was failing), first-letter-digraph 0.9522 ->
  0.9888, first-letter-005 0.9747 -> 0.9934, text-decoration-inset-009 0.9786 -> 0.9948,
  inherit-computed-002 0.9794 -> 0.9964. All looked at beside the reference.
- Not seen on the simulator. About 35 pages (25 px lists in 31.25 px lines, 13 px monospace, 100 px
  dotted lines) stood a row low in the replay only and were right on the device; after the unit the
  replay equals the device there. The step needs a measured baseline on a wrong row, so on the
  device nothing should move on them. Watch at the gate: armenian/css3-counter-styles-006 to -009,
  bengali 116 to 118, cambodian 158 to 160, cjk-decimal 001/004/005, cjk-*-202 to -206,
  text-decoration-dotted-001/-002, block-ellipsis-003/-012, display-inline-dynamic-001.
- line-clamp-001 to -004 get 0.0019 to 0.0024 worse in the replay only: the Mac sets their serif
  lines 33 px apart, the device 32, and the first row is right now.
- Tests: LineBaselineTests, seen failing.

## U7 root margin keeps its fraction (59.42, iOS)
- Wrong: 18.72 px above and below the `<h3>` were 19 and 19, and the page below stood a row low.
- Changed: `UABlockMargin.rootVertical` returns the table unrounded.
- Proof: with U6 text-decoration-color 19910 pixels, 0.8733 -> 0.9364, looked at: all line colours
  are on Chrome's rows. U10 makes it pass. Of the corpus only this page, counter-list-item and inherit-computed-001 have such roots (script).
- Tests: UABlockMarginFontBasisTests held the rounded values 21, 19 and 20 (the defect); they hold
  21.44, 19.2 and 19.92 now, seen failing with the rounding back.

## U8 baseline of a monospace element (59.43, Android)
- Wrong: the rule for lines without a glyph of the first font assumed Inter and skipped other
  first fonts; a CJK text in a monospace element stood 6 px low.
- Changed: `SystemFaceLine.firstFont` / `Metrics`, `HalfLeadingBaseline.refBaselineFromLineTopPx`.
- Proof: hanging-punctuation-block-bound-001 android 11820 -> 5069 pixels, 0.8454 -> 0.9594: the
  cell passes. hanging-punctuation-inline-bound-001 0.6176 -> 0.6324 (still another shape).
  block-ellipsis-030 unchanged. Looked at.
- Test: "a CJK line of a monospace element stands on the baseline of the monospace font", seen
  failing (it reads two corpus documents: they were copied into the tree for the run).

## U9 the page below a heading (59.42, Android)
- Wrong: 18.72 + 46.8 + 18.72 = 84.24 px were laid out as 19 + 47 + 19 = 85; the page below the
  `<h3>` stood a row low, and with it every underline.
- Changed: `HeadingRootEnd` (new, Android harness): once its lines are measured, the box of a plain
  heading takes up the difference. `rootStackMargin` keeps the fraction of a UA margin.
- Proof: text-decoration-color android 15778 -> 5214 pixels, 0.9091 -> 0.9819: the cell passes.
  Looked at. counter-list-item, inherit-computed-001, align-self-003, backdrop-filter-border-radius-
  change, -corner-shape-change and counter-reset-increment-overflow-underflow: unchanged. The last
  one refuted a first version that only added up the gaps (0.9985 -> 0.9902).
- Tests: HeadingRootEndTest, seen failing. UaBlockMarginsTest y1 holds 19.2 for 19.

## U10 exact font size (the rest of text-decoration-color, iOS)
- Wrong: `Font.custom(_:size:)` follows Dynamic Type and rounds the size to a whole pixel even at
  the default text size. The 18.72 px `<h3>` was drawn with 19: 341 px wide, Chrome 336. `sup` and
  `sub` of 13.33 px were drawn with 13. The runtime measures with the exact size, so lines were
  measured and drawn with two sizes.
- Changed: `Font.css` (new, ExactFontSize.swift), used by the text label: exact at the default text
  size; a reader who set another text size gets the scaled font as before (this second half is not
  tested: Catalyst has no text sizes). `LineBaseline.target` counts the growth of a line under a
  raised member, because such lines now have their right, taller members.
- Proof: `mac.sh ALL`: 14 pages change against U1 to U9, none gets worse than on dev.
  text-decoration-color ios 0.8733 on dev, 0.9364 with U7, 0.9761 now: the cell should pass.
  inherit-computed-001 0.9767 -> 0.9937, counter-reset-increment-overflow-underflow 0.9789 ->
  0.9929, text-decoration-inset-005 0.9719 -> 0.9931, -006 0.9731 -> 0.9936, subelements-003
  0.9897 -> 0.9959, block-ellipsis-004 to -006 0.988 -> 0.990. Looked at beside the reference.
- Left: in text-decoration-color the line with sub and sup stands 1 px low now; before U10 its
  letters were on the right row and too small. Without the growth in LineBaseline that line is right
  (0.9809) and inset-005 / -006 fall from 0.993 to 0.976; the fractions of raised letters are
  rounded one by one in Chrome and together in SwiftUI.
- Tests: ExactFontSizeTests, and the `<h1>` of inset-005 in LineBaselineTests; both seen failing.

## Not done
- 59.10 digits of the web runtime: see U4, open decision.
- block-ellipsis-030 android: the last box ends 1 px early. Heights of whole pixels are added up;
  it needs a carry between the children of a stack.
- hyphenate-character-005 android: the system font is wider than Chrome's.
- inline-box-orthogonal-child-with-margins android: the dashed box closes at 358 px. Not started.
- hyphens-auto-control: the font of 59.44, not these items.
- hanging-punctuation-inline-bound-001 android (0.6324) is another shape: the letters hang in Chrome.
- boundary-shaping-009 ios 0.9086 -> 0.9424 still fails: letters do not join across inline members.
- 59.43: on iOS an inline word's background is half a pixel low, and `text-align: justify` is not
  drawn. No failing page depends on either; not started.
- hyphenate-character-002 web belongs to 59.45.

## For the gate
- No unit was drawn on the iOS simulator. U6 and U10 are the wide ones: watch the pages listed in U6.
- Fixture baselines that may move: iOS text whose size has a fraction (now narrower or wider by up to
  half a pixel per em) and iOS text whose baseline passes a half pixel. Only under WPT capture:
  LineBaseline (pinned boxes) and HeadingRootEnd. In every mode: ExactFontSize, U1, U2, U4, U5.
- Two tests of SystemFaceLineTest read the corpus run and are skipped without it.
- Whole suites on the last commit, without the corpus run (its tests skip): Swift 3065 passed, 3
  skipped; Kotlin runtime and harness green. With the documents of wave58-final copied in, the twelve
  Compose classes about lists and lines are green; the other corpus tests (Compose, SwiftUI) were
  not run with them.

## After the check
One defect reported, reproduced, repaired on wave59/fix-lines.
- fix-1 (U1, iOS): `international` broke as in/ternational and ran out of its box, `extraordinary` as ex/traordinary. Apple's
  dictionary names only the first point of such words and has the others for the rest. The points of the whole word still come
  first; a rest that has no point left is looked up again (GreedyLineBreaker.split; `Word.isRest` is gone). The same guard had
  stopped the word behind an author's hyphen: `well-implementation` was not hyphenated at all; it is again.
  Looked at, 4.5ch and 7.5ch: in/ter/na/tion/al, ex/tra/ordi/nary, in/terna/tional as in Chrome; un/der/stand/ing and strengths,
  which the lane had repaired, stay right.
  Model over 1530 words against Chrome's own lines: 4.5ch 1391 right before, 1405 now; 1ch 1128 -> 1141; 7.5ch 1522 -> 1528.
  What is left: Chrome looks up EVERY rest (com/muni/cation), which gives all 1530, but it then breaks implementation as
  im/ple/men/tation, while the frozen reference of hyphenate-character-002 (soft hyphens by hand) has im/ple/men/ta/tion. The
  points of the whole word are css-text-3 5.3 and are kept. After an author's hyphen Chrome also puts the first piece on the same
  line (well-in/terna/tional); the runtime starts a new one, as before the wave.
  Corpus: the 11 pages with `hyphens: auto` are byte-equal to the lane's pictures (hyphenate-character-002 2339).
  Tests: testARestWithoutAPointIsLookedUp, testThePartBehindAHyphenIsHyphenated, both seen failing without the repair. The first
  replaces testTheRestOfAWordIsNeverLookedUp, which pinned the defect.
- fix-2: two comments corrected: InlineSpanContent.kt names again that system and script-fallback faces count with Inter's
  ascent (U2); UABlockMargin.swift no longer says that the Kotlin harness rounds (U7/U9).
- The other remarks of the check (U6 on the simulator, two headings in a row, two struts, U10 for other faces) are untouched.

STATUS: PARTIAL — ten units done; open: the digits decision of 59.10, the parts listed under "Not done"
