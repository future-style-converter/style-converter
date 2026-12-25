TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L3-underlines

# Wave 57, lane L3 - underlines

Four units, four commits, in this order: U2 efd1e780, U1 53261708, U3 91462f53, U4 cf2be702.
U4 needs U3 (the painter). U1 and U2 stand alone.
No device, simulator or emulator was used. iOS pictures below come from the
Swift test host (whole pages drawn to PNG and read against the reference).
Android pictures were NOT drawn: Compose is proven by tests of the same
arithmetic only, so the Android predictions need the device probe.

## U1-relative-em (iOS)

- Wrong: `top: 1em` / `3em` on relative and absolute boxes was dropped, so the
  two sentences of subelements-002 lay on top of each other.
- Changed: `RelativeInsetWire.swift`, called from `DynamicValueResolver.swift`.
- Proof: 4 tests; 3 of 4 fail with the call removed. Drawn page: both sentences
  at the reference's rows.
- Predicted: ios subelements-002 f to P, medium to high.
- Risk: none seen; the only corpus page with such a value.

## U2-abspos-wrap (Android)

- Wrong: an absolute box with automatic width did not wrap its sentence.
- Changed: `AbsposTextWrap.kt` and its call in the renderer.
- Proof: 5 tests; 2 of 5 fail when the rule returns nothing.
- Predicted: android inset-005 and inset-006 (together with U3), high. inset-009
  wraps too.
- Risk: reaches every nested absolute text box, but only text wider than its
  container changes. carriers.json lists every document where the width limit is
  set, also where the text is too short to wrap and nothing can move: ch-unit-001,
  contain-content-004, available-size-001, -003, -004, -005, -012, -013, -014,
  -017, -018, and gradient-powerless-hue-hsl, -hwb, -lch, -oklch (the last 14 were
  missing until the review). The four gradient pages are reached only if the
  positioned branch wins over the flex branch.

## U3-decoration-ranges (extractor, schema, web, Android, iOS)

- Wrong: a flattened run kept only line and colour, so a line under one word
  ran under the whole sentence; inset, offset, thickness and per-line style were
  lost; a folded member's line followed each raised or lowered word.
- Changed: `tools/titan/decoration-ranges.mjs` (called by extract-fixture.mjs);
  optional keys start, end, inset, offset, thickness, style on
  `meta.decorations[]` (schema, spec 04, golden `decoration-ranges.json`);
  web `DecorationRanges.ts`; Compose `DecorationRanges.kt`,
  `DecorationRangePaint.kt`, `DecorationExtent.kt`, `MemberDecorationLines.kt`;
  Swift twins of the same names, `DecorationRangeOverlay.swift`.
- Proof: decoration-ranges.test.mjs has 11 extractor tests (10 with the unit, one
  from the follow-up below); web 3 of 5, Compose 3 of 8, Swift 4 of 9 fail with
  the fix removed; all pass with it. Web probe, 61 tests, run again on the joined
  wave branch after the unit was committed (0e42492a plus the follow-ups): 57
  scores equal the builder's run from before the commit, the 13 below among them,
  and 4 are higher because of other lanes on that branch (color-selection-
  pseudo-01, the grammar and spelling error tests, subelements-004). An earlier
  re-run by the reviewer at the lane's own HEAD gave identical scores. No loss,
  13 better:
  inset-001 .987 to .998, 002 .989 to .998, 003 .986 to .999, 004 .994 to .999,
  007 .991 to .998, 008 .992 to .998, 009 .972 to .996, 012 .986 to .998,
  013 .987 to .998, 015 .981 to .993, 016 .976 to .989, 024 .987 to .997,
  style-multiple .990 to 1.
- Old pins changed because they stated the defect: extract-fixture.test.mjs
  ('u-inside-h1 collapses', 'currentColor is expressed by OMITTING', 'displaced
  decoration STYLE', 'displaced THICKNESS', 'carriesUnexpressibleDecoration
  names'); InlineSpanContentTest (underline remap); the "unknown key" examples
  of IRDocumentDecoderTest, SkepticDecorWireSeamTest(s) and ConformanceTests,
  which used `style`, now a legal key.
- Predicted: ios and android inset-005, inset-006 f to P, high.
- Pictures that pass today and are right now, on both natives: inset-001 to 004,
  009, 012, 013, 024 (line under the word only, with its inset), 015 (no line),
  016 (the line lies outside the page, as the CSS says; the reference draws a
  piece of it only because it is built from wrapped text), 014 (line sticks out
  by half a character at each part). iOS also 007, 008. On web the range is
  right, but the ends are not trimmed: the capture's Chrome does not know
  `text-decoration-inset`. Web is fully right only for style-multiple.
  style-multiple on natives: the overline is dashed now, the wavy line is still
  drawn straight (logged).
- Follow-up: an element without text (`<u></u>abc`) gave the range 0..0, which the
  schema refuses. It has no entry now, and its line stays off the flat longhands
  too, or the runtimes would draw it under the whole run. No corpus document has
  one: all 1434 extracted documents are unchanged.
- Follow-up: when a text-transform adds or removes letters no range can be placed. Compose then drew each line under the
  whole text, iOS under a part that could be off by some letters. Both now take the whole text and log it. Pinned in both
  DecorationRanges test classes, seen failing. No corpus document has a range together with such a transform.
- Watch: near-the-line passers inset-009 (ios .9586, android .9639), inset-004
  ios .9635, inset-016 ios .9659 all move towards the reference.
- inset-025 fails before and after. Its reference shows no insets, ours does.

## U4-line-propagation (Android, iOS)

- Wrong: Compose never drew a parent's line under a child block. iOS did so by
  accident, also inside inline-flex and inline-grid, and too low. A member whose
  line has another colour than its text did not fold and fell on its own line.
  Android lost the colour of an overline that stands alone. A `<u>` that is not
  folded had no line.
- Changed: `DecorationPropagation.kt` / `.swift`; the two `InlineSpanRing`s admit
  any line colour, style, thickness and offset; `TextStyleApplier.kt`
  extractTextDecorationConfig.
- Stops at floats, absolute and fixed boxes, inline-block/-flex/-grid/-table,
  form controls and `rt`. Tables let the line in (reference of propagation-05).
- Proof: Compose 6 of 8 and Swift 3 of 9 tests fail with the fix removed. The
  whole Compose suite passes; 667 Swift tests around lines and the renderer pass.
- Old pins changed: InlineSpanRingTest(s) (overline, colour), InlineRunFoldTest
  (inset-014 without host colour), InlineRunFlowTests (diverging colour),
  UAHeadingFoldGateTest(s), UAElementFontRuleTest, UaPositionedHeadingMarginTest
  (s): all said "inset-011 does not fold"; it folds now. The control for "does
  not fold" is the same document with a member property the ring refuses.
- Predicted: subelements-003 ios and android f to P, medium to high (the iOS page
  now looks like the reference). inset-011: iOS page nearly the reference's
  (32 px bold, blue and green lines); the first line's left end is 8 px too long.
  May pass on iOS; Android's Arabic face wraps differently, only better.
- Pictures that pass today and are right now: propagation-02, -03 ios (no line);
  propagation-05 android (line). currentcolor-004 and
  color-mix-currentcolor-visited android have their line, the text colour is as
  wrong as before. propagation-04 android: all lines but the last two rows (the
  extractor loses the unclosed div). decorating-box-001: "def" underlined, still
  on its own row.
- text-decoration-color: line colours are right on both natives, but the page
  stays 3 to 5 px too high until the h3 margin fix of the other lane (57.48c)
  lands, and sub and sup are still stacked. Not promised.

## Risks

- The mustNotMove list holds in the drawn iOS pages, with these intended small
  changes: currentcolor-004 and color-mix (iOS: line 1 px higher, as in web;
  Android: line appears). all-prop-001, has-visited, line-through-vertical and
  scope-visited look as before.
- A line whose box has no known text colour takes the child's text colour.
- `from-font` thickness is drawn as `auto`; double and wavy as solid (logged).

## What the next wave needs

- sub/sup without `runs` (text-decoration-color): the extractor drops the space
  between two inline children, so nothing folds.
- propagation-04: the extractor loses the unclosed div.
- wavy and double lines on both natives.
- The capture's Chrome needs a version with `text-decoration-inset` before web
  can show the trimmed ends.
- Test hygiene: registering Inter in a Swift test leaves a cached 16 px font
  behind that LineBoxPinTests then measures.

STATUS: COMPLETE
