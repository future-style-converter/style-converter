TREE: $LAB/trees/L12-underlines

# Wave 58, lane L12: underlines (BACKLOG 58.25 without decorating-box-001, and the Text bullet of 58.40)

Branch `wave58/L12-underlines`, eight commits in this order: U2, U1, U5 (page reader), U3, U4, U8, U9, U10 (natives).
U6 (ink gaps) and U7 (lines follow words) were built and are part of the U3 commit, because the three
change the same few lines of the same painters.

## U2-unclosed-parent (web, iOS, Android)
- Wrong: an element with fewer end tags than start tags of its name was cut off at the LAST end tag.
  text-decoration-propagation-04 lost "amet"'s strike, "consectetur"'s overline and "adipiscing"'s underline.
- Changed: `tools/titan/unclosed-tags.mjs:endTagIsTheChilds`, call in `extract-fixture.mjs` (HTML 13.2.6.4.7).
- Proof: 2 tests in `unclosed-tags.test.mjs`, seen failing with the call removed. All 1434 documents extracted again:
  only propagation-04 changes. Web probe: SSIM 1. iOS 0.9912 -> 0.9991, pixels unlike 718 -> 532.

## U1-script-lines (web, iOS, Android)
- Wrong: the overlay of the settled page did not carry any text-decoration property, and `classList` assigned by a
  script did not count as a change of the page.
- Changed: `tools/titan/post-load-decoration.mjs`, call sites in `post-load-extract.mjs`.
- Proof: 9 tests in `post-load-decoration.test.mjs`, the 4 corpus ones seen failing without the fix. Five documents
  change: line-recalc, color-recalc, style-recalc, propagation-dynamic-001, selectors/invalidation/any-link-attribute-removal.
  Web probe: 1, 1, 1, 0.9895, 1. iOS: 0.9557 -> 0.9932, 0.9819 -> 0.9932, 0.9805 -> 0.9931, 0.9827 -> 0.9882, unchanged.
- Left: propagation-dynamic-001 is underlined now but not bold on the natives; bold and italic of folded words are L16's.

## U5-inline-only-parents (web, iOS, Android)
- Wrong: a block whose children are all inline (`<sub>` and `<sup>`) had no `meta.runs`, so each child got a line of its own.
- Changed: `tools/titan/inline-only-runs.mjs:markInlineOnlyParents`, call in `extract-fixture.mjs`, one sentence in
  `schema/spec/03-children.md` 4.1 rule 3. No new wire key.
- Proof: 4 tests; "corpus: text-decoration-color keeps its <sub> and <sup> on one line" seen failing with the call
  removed. One document changes (text-decoration-color). Web probe 0.9898.

## U3-line-rules, with U6 ink gaps and U7 lines that follow words (iOS, Android)
- Wrong: thickness and rows came from ONE font size (22 px): at 32 px Android drew 2 rows for Chrome's 3, at 50 px 3 for
  5. `double` and `wavy` were solid (iOS: SwiftUI's own pattern, which also ignored the offset). Dash gaps were a dash long.
  An underline ran through descenders. An overline and a line-through stayed level over raised and lowered words.
- Changed, twins with one test table: `DecorationLineRules` (thickness = a tenth of the font size, rows, double, wave),
  `DecorationOps` (wave, dash pitch), `DecorationInkGaps` (text-decoration-skip-ink), `DecorationMembers` (lines follow the
  word), `DecorationOpPaint.kt` / `DecorationLineCanvas.swift` (painters), call sites in both ComponentRenderers. SwiftUI's
  built-in underline is not used any more.
- Oracle: Chrome 155 with the bundled Inter: 30 sizes from 10 to 100 px, four styles at four sizes, ink gaps at eight sizes.
- Proof: iOS pictures (Mac replay, replay compared with replay): 38 of 60 decorated tests change, 35 come closer to the
  reference, none drops below 0.95. style-multiple 1715 -> 208 unlike pixels (0.9811 -> 0.9991), subelements-002 4546 -> 3114,
  subelements-003 3935 -> 2730, inset-004 4235 -> 3660. All 60 pictures of tests with a decoration were drawn.
  Android pictures of the final state (real emulator, 16 of the lane's tests, all looked at): style-multiple 1453 -> 185
  unlike pixels, style-recalc 3624 -> 3143, inset-005 3404 -> 3186, inset-009 3822 -> 3440, subelements-002 4649 -> 3933, -003
  4259 -> 3794. skip-spaces-001 4685 -> 4813: its line is now as thick as Chrome's, but the big letters stand 3 px lower than
  there, so the thicker line counts more. The 63 tests the lane reaches
  were drawn on Android again with the final code (see Corrections): 43 change, worse only by count: skip-spaces-001, inset-011
  24471 -> 25234 (its text wraps elsewhere), inset-orthogonal-block-001 15084 -> 15673 (L5's layout), caret-color-visited-inheritance
  1642 -> 1644.
- Fail-first by the old pins: with the old constants DecorationLineRulesTest, DecorationInkGapsTest and "an overline and a
  line-through follow the raised and the lowered word" cannot pass (rows 3 for 2, gap lists empty, level lines).
- Pins that encoded the defect and were changed: DecorationColorOpsTest (strike rows with a fraction, 3 tests),
  DecorationOpsTest (dash counts), DecorationRangesTest (subelements-003), DecorationWireTest, DecorationWirePinTest,
  UnderlineOffsetBandTest (auto row 163 -> 162), SkepticDecorationColorProbeTest, TypographyTextPipelineFixTest; Swift:
  DecorationColorOpsTests, DecorationOpsTests, DecorationRangesTests, DecorationSkipSpacesTests, DecorationWireTests,
  IOSDecorationOwnershipTests, IOSTextLaneWave5Tests, InstalledNamedFontsTests.

## U4-error-markers (iOS, Android)
- Wrong: the browser's spelling and grammar marker was a stated loss (nothing drawn).
- Changed: `ErrorMarkerLine.lines`, `MemberDecorationLines`: the marker is a line of its own, 2 px squares 2 px apart,
  one row under the baseline, in Chrome's two colours, whatever the author's colour is.
- Proof: ErrorMarkerLineTest(s) on the two corpus documents. iOS: grammar 1509 -> 1437, spelling 1326 -> 1254; the marker
  is where the reference has it. Android: grammar 1865 -> 1793, seen in the right place.

## U8-text-outline (iOS, Android)
- Wrong: `-webkit-text-stroke` and `-webkit-text-fill-color` were not drawn; `currentColor` of a line ignored the outline.
- Changed: `GlyphInk` (twins), call sites in both renderers, `StyleBuilder.TextConfig.glyphInk`. The width keywords are 1, 3
  and 5 forty-eighths of the font size (Chrome's computed values), not border widths.
- Carrier: text-decoration-color, last two rows. iOS (Mac replay): 23297 -> 19910 unlike pixels, 0.7784 -> 0.8733, every colour and
  line where the reference has it. It still fails: the second line of the two-line h3 sits 1 px low (pitch 24 for Chrome's
  23) and takes the page below along; moved up by that pixel the same picture scores 0.9411. The rest is the outline's strength.
- Risk: Chrome on the Mac paints a 1 px outline at about 60 % strength (its glyph smoothing); the natives paint it full.
  Not copied on purpose: that is the rasteriser, not CSS. SwiftUI draws no outline on a text with styled members or
  word-spacing and says so. The properties inherit in CSS, untyped declarations do not on our wire.

## U9-ink-shadow (Android)
- Wrong: `filter: drop-shadow()` shadowed the element's BOX on Compose; css says the alpha of what is drawn. iOS had it right.
- Changed: `DropShadowLayerNode` records the element and paints the recording tinted, blurred and moved; below API 31 the
  old box shadow stays (`FilterApplier.drawBoxShadow`).
- Proof: FilterBlurUnboundedLayerTest and EffectsClipFilterOrderTest name the new node (the old `drawBehind` fails them).
  Android picture of a probe page: text casts the shadow of its letters, a round box a round shadow, blur and
  offset right.
- No corpus cell is expected to flip: the two carriers are clip-path-filter-order (shadow clipped away,
  picture unchanged) and currentcolor-003 (18690 -> 18415, wrong for other reasons).

## U10-vertical-underline (iOS, Android)
- Wrong: an `auto` underline of vertical text kept the gap of horizontal text; Chrome puts it under the em box.
- Changed: `DecorationLineRules.verticalUnderlineGap`, `isUnderEmBox`; read by both painters.
- Oracle: Chrome at 16, 22, 32, 50, 64 px: gaps 3, 4, 5, 8, 9, the same for a 10 px line; `sideways-*` unchanged.
- Proof: text-decoration-inset-012 iOS 2762 -> 2564 unlike pixels, 0.9861 -> 0.9892 (0.9831 with the horizontal gap); Android 2274 -> 1878.

## Expected to pass
None by measurement. The two target cells get every line and colour right and still score under 0.95:
`css-text-decor/text-decoration-color.html ios` 0.7784 -> 0.8733, `... android` 0.8152 -> 0.9091 fail (page 1 px low there too, and the
outline's strength).

## Pictures corrected (pass today with a wrong picture)
propagation-04, propagation-dynamic-001 (underline; bold is L16's), line-recalc, color-recalc, style-recalc on web, iOS and
Android; any-link-attribute-removal on web; style-multiple, line-grammar-error-color-001 and line-spelling-error-color-001 on
iOS and Android.

## Dropped, with the reason
- `text-decoration-inset-011 android`: the lines are right, the fallback Arabic face is wider and wraps a word earlier.
- 58.40 Text, "SoleInlineBlockStrut unpainted parent": the only corpus carriers are css-cascade/all-prop-002 (its picture is
  wrong for another reason, `all`), one floats test and table cells (L7). Nothing to prove it on.
- 58.40 Text, iOS offset on `double` and `wavy`: done by U3.
- text-decoration-dotted-001/-002 on iOS: Hebrew face and row spacing, not the dots.
- text-decoration-inset-orthogonal-block-001 is L5's.
- Chrome paints underlines UNDER the glyphs, the natives over them; visible only where ink and line touch.

## Fixture baselines that may move
All fixtures with text decorations: fixtures/visual-test.json (066 Underline, 067 Strikethrough), properties/typography/
text-decoration-{line,style,color,thickness,skip,skip-ink,metrics}.json, text-underline-offset.json,
text-underline-position.json, audit-phase12.json, fidelity/typography.combos.json; for U9 on Android
properties/effects/filter-functions.json and effects/audit-phase12.json.

## Unrun tests
None. All classes of the lane ran green on both natives and were seen failing (see Corrections). (The old advice
"`DecorationInkGaps.gaps` returns an empty list" for the Kotlin test was wrong: that test does not call `gaps`. The change that
fails it is Hebrew taken out of `mayLeaveGap`.)

## For the next wave
- `-webkit-text-stroke*` and `-webkit-text-fill-color` need typed values in the converter: then they inherit.
- `text-underline-position: left | right` in vertical text (Chrome moves the line to the other side) is not read.

## Corrections (after the independent check)
1. MUST-FIX, confirmed. `UnderlineOffsetBandTest.kt` did not compile (missing backslashes). Fixed in U10. The WHOLE Compose runtime
   suite now compiles and is green in this tree: 4032 tests, 0 failures.
   Fail-first, Compose, one run with seven changes at once (thickness, vertical gap, members, Hebrew, marker, `thin`, `drawBehind`):
   15 of 104 tests fail, at least one in each of DecorationLineRulesTest, DecorationInkGapsTest, DecorationRangesTest,
   ErrorMarkerLineTest, GlyphInkTest, UnderlineOffsetBandTest, FilterBlurUnboundedLayerTest, EffectsClipFilterOrderTest.
2. Found on the way: `DecorationLineRulesTests.swift` had a wrong number, never run before: the middle of a wavy overline at 24 px is
   -27.5, not -28.5. Chrome's picture has the overline's middle in row 95 with the baseline at 123 (rows 92 to 98), so the CODE is
   right on both platforms and the pin was wrong. Fixed in U3; the Kotlin table had left 24 px out, now it has it too (green).
   Swift: the 14 classes ran once, 132 tests, this one failure; after the fix the five new or changed classes 31 of 31 green.
   Fail-first, Swift, the same kind of changes at once: 11 of those 31 fail, at least one in each of the five classes.
3. MINOR twins, partly changed, partly stated. Both `mayLeaveGap` lists have Hebrew now. The line rule stays different, because
   Compose is right (Chrome leaves the gaps in such lines too, and the layout knows where each letter stands) and SwiftUI does not
   say where the letters of a right-to-left line are. Both files say so, SwiftUI logs it once (seen in the Mac replay). The mixed
   letters are in the Kotlin test; that Kotlin test can only ask per letter, `gaps` needs a real text layout.
   Mac replay of 60 tests before and after: the same but for a colour step of 1 in one picture. Not one picture moves.
4. MINOR Android proof, done here, not left to the joined tree: the 63 reached tests drawn on the emulator with the final code. The 17
   reached tests that were no carriers (dotted-001/-002, propagation-02/-03/-05/-shadow, shorthands, inset-015/-016,
   decorating-box-001 and -thickness-001, ruby-text-decoration-01, color-recalc-002, all-prop-001, first-letter-insert, accent-color-visited)
   are all UNCHANGED, so carriers.json gains none. It loses one: css-cascade/all-prop-002 was in U3's Android list only because my probe
   page had been drawn under that name. Looked at beside the reference: skip-spaces-002, inset-001, -004, -013, color-recalc,
   line-recalc, line-spelling-error-color-001, subelements-002: every line in the right place, colour and thickness.

STATUS: COMPLETE
