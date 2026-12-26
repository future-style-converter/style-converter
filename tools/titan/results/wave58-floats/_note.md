TREE: $LAB/trees/L8-floats

# Wave 58, lane L8-floats (items 58.16, 58.17, the between-float-and-text bullet of 58.34)

Second round (rule 22). The two patches of the first round were applied, built, drawn on both
natives and committed; a third unit (the second half of 58.17) was written, drawn and committed.
Branch wave58/L8-floats: three commits on campaign/wave58 (after the corrections: b79fc1447 U1,
b1f370f79 U2, 7b1e13a91 U3; the hashes further down are the ones before the corrections), tree clean. Native runtimes only: no
wire, converter, extraction or web change.

Picture labs (reference | before | after sheets were opened and read for every stem below):
`droid.sh` = the private Android emulator, `mac.sh` = the SwiftUI replay on the Mac. Numbers are
"pixels unlike the reference, before -> after".

| stem | android | ios (replay) |
|---|---|---|
| css-pseudo/first-letter-001 | 2641 -> 1775 | 2453 -> 1587 |
| css-counter-styles/counter-style-at-rule/name-case-sensitivity | 2700 -> 2051 | 2928 -> 2396 |
| css-grid/abspos/grid-abspos-staticpos-align-self-img-last-baseline-001 | 248 -> 144 | 488 -> 384 |
| css-grid/abspos/grid-abspos-staticpos-align-self-img-last-baseline-002 | 224 -> 140 | 480 -> 396 |
| css-grid/abspos/grid-abspos-staticpos-align-self-last-baseline-001 | 168 -> 48 | 168 -> 48 |
| css-grid/abspos/grid-abspos-staticpos-align-self-last-baseline-002 | 144 -> 48 | 144 -> 48 |
| css-display/display-flow-root-001 | 1270 -> 32 | 1358 -> 148 |
| css-display/display-flow-root-list-item-001 | 1362 -> 147 | 1450 -> 263 |

Unchanged on both natives (guards, drawn): css-pseudo/first-letter-002,
CSS2/abspos/between-float-and-text, CSS2/floats-clear/adjoining-float-nested-forced-clearance-004,
CSS2/floats-clear/clear-after-top-margin, css-contain/contain-content-001.

Blast radius, measured: `mac.sh <tree> <out> ALL` over all 1435 documents of wave57-final with all
three units: exactly these 8 pictures differ from the base replay, no other. For Android the gates
are the same code shape (Kotlin twins) and the Python twin of the U1/U2 gates (`blast.py`,
`scan.py` in this folder) names the same documents; Android has no "ALL" lab, so "no other Android
picture moves" rests on that, not on pictures.

## U1-inline-beside-float (58.16) — built, commit bacac2e5f

- Wrong: css-pseudo/first-letter-001 on iOS and Android showed a red strip of 14 x 63 px beside
  the green letter. The document: an absolutely positioned 42.14 x 62.5 red box holding a
  `float: left` letter and an inline white `<span>` of one no-break space; both natives stacked
  the span under the float.
- Cause (verified in code): `FloatAvoidPlan.shape` refused the container at G3 (position must be
  static) and the tail at G4 (it must establish a formatting context); no arm took an inline box.
- Change: new `FloatAvoidInlineTail.{kt,swift}` (`shape`, `unbreakable`), one call at the top of
  `FloatAvoidPlan.shape` in each runtime. Gate: exactly two children; a childless px-sized left
  float without margins; then a childless `display: inline` box whose text has no break
  opportunity (letters, digits, U+00A0, no CJK), so it is provably one line; the container is
  page-level or absolutely positioned. The existing float-avoid layout then puts the box at the
  float's right edge (CSS 2.1 §9.5).
- Proof: pictures above; the red strip is gone on both natives and the picture equals the
  reference apart from the bold face of the sentence (not this lane). Tests
  `FloatAvoidInlineTailTest` (Kotlin, 4) and `FloatAvoidInlineTailTests` (Swift, 4) green; SEEN
  RED on both with the hook line removed from `FloatAvoidPlan.shape` (2 of 4 fail each).
- Cells: `css-pseudo/first-letter-001.html ios` and `android` pass today with a wrong picture and
  are right now.
- Risks: an inherited `direction: rtl` from the body is not visible to the gate.

## U2-float-carriers (58.17, first half) — built, commit 38b7d270d

- Wrong: counter-style-at-rule/name-case-sensitivity drew 14 rows where Chrome draws two lines
  (ios 0.9157 f, android 0.9192 f). Twelve `<ol>` each hold one `float: left` `<li>`; two floated
  `<div>` stand between them.
- Cause (verified in code): `RootFloatForest.rewrite` only grouped roots that float themselves;
  an `<ol>` that only carries a float is a root of height 0 (CSS 2.1 §10.6.3) and was stacked.
- Change: new `RootFloatCarrier.{kt,swift}` (`carries`, `runEnd`, `member`) and shape D in
  `RootFloatForest.rewrite` (+ its pre-gate). A carrier is a page-level in-flow block with no
  text, no box of its own and exactly one child, a left float without percentage sizes or
  `clear`. A run of two or more carriers and float-left roots with at least one carrier becomes
  the existing float row.
- Proof: pictures above. name-case-sensitivity now has two lines with the reference's line break
  on both natives; the marker glyphs have a little more space after them than Chrome's (older,
  not this unit), so the score must be read at the gate. The four css-grid/abspos pictures now
  have their two boxes side by side as in the reference (they passed stacked); the absolutely
  positioned content of the second box is still wrong (see Corrections). Tests
  `RootFloatCarrierTest` (4) / `RootFloatCarrierTests` (4), `RootFloatForestTest(s)` (6 / 7) green;
  SEEN RED on both with the shape-D branch disabled (2 of 4 fail; the Swift run with the branch
  disabled stopped in the row test with an index error, which is also a failure).
- Cells: should pass `css-counter-styles/counter-style-at-rule/name-case-sensitivity.html ios` and
  `android` (not scored here: the lab prints pixel counts, not SSIM). Pictures IMPROVED, not
  corrected (see Corrections): the four grid-abspos-staticpos-align-self-{img-,}last-baseline-00{1,2}
  on both natives: box position right, static position of the overflowing item still wrong.
- Risks: name-case-sensitivity may still score under the line because of the marker spacing.

## U3-float-overhang (58.17, second half) — built, commit 8b3546b10

- Wrong: css-display/display-flow-root-001 and -list-item-001 (false passes on both natives): the
  grey flow-root of the fifth page-level box started at the left edge; in Chrome it starts 21 px
  to the right, because the 40-px float of the fourth box hangs 1 px below that box's bottom
  margin edge (content 18, border 1, margin-bottom 20) and a flow-root may not overlap a float.
- Cause: page-level boxes are stacked and no measured height goes from one to the next.
- Change: new `RootFloatOverhang.{kt,swift}` (`rewrite`, `reach`, `narrowed`), called on the first
  line of `RootFloatForest.rewrite` (the old body is now the private `forest`). The overhang is
  PROVED from the document or nothing happens: the parent has only inherited wires, borders and a
  bottom margin; its children are exactly a childless px-sized left float and a childless
  flow-root of one unbreakable line; the parent's `line-height` is a number, so the line is
  number x font-size (§10.8.1). The next page-level box must hold exactly one flow-root with one
  text child whose two px margins are at least the overhang (so the float ends inside it). In
  memory that flow-root gets `MarginLeft` = the float's right edge; with an auto width this is the
  rectangle the rule gives.
- Proof: pictures above; in both natives the grey box now starts at the float's right edge exactly
  as in the reference. display-flow-root-list-item-001 still lacks its five bullets (item 58.28,
  not this lane), so that picture is better, not right. On iOS the bordered flow-root of the
  FOURTH box (float and flow-root in one parent, wave 56) still draws its left border under the
  float instead of at the float's right edge (the 148 pixels left on iOS; older, not touched). Tests `RootFloatOverhangTest` (Kotlin, 4)
  and `RootFloatOverhangTests` (Swift, 4) on both verbatim documents; SEEN RED on both with the
  call removed from `RootFloatForest.rewrite` (2 of 4 fail each).
- Cells: picture corrected `css-display/display-flow-root-001.html ios` and `android`; improved
  `css-display/display-flow-root-list-item-001.html ios` and `android`.
- Risks: the gate is narrow by design (two documents of the corpus). A viewport too narrow for
  the flow-root beside the float (it would move below, §9.5) is not modelled; the lab viewport is
  far wider than the 60 px needed here. The proof relies on the natives drawing a one-line box of
  `line-height: 1` as font-size tall, which the pictures confirm.

## Dropped

- 58.34, between-float-and-text (ios f 0.9221, android f 0.9527): not started, no code. Three
  separate gaps in the inline-runs path of both natives, verified only by reading the pictures and
  the document: a float after text starts under the line instead of at the line top; a
  block-level absolutely positioned box after text takes the line top instead of the line bottom
  as its static position; on Android the float also paints over the positioned box. Each needs
  work inside both large renderers' inline-runs path; none fit the time left after U3.

## What the next wave needs

1. between-float-and-text as above (one test, two cells).
2. A general hand-over of a measured float overhang from one page-level box to the next would
   replace U3's static proof; U3 is right for what it proves but covers only provable documents.
3. name-case-sensitivity: if it still fails at the gate, the rest is the space after marker
   glyphs in floated list items, not the layout.

Fixture baselines under tools/visual/baseline: none expected to move (the three gates need
floats in shapes the fixture suites were not checked for; not verified by a fixture run).

All unit tests of the lane were run here (rule 9), none is unrun:
Kotlin `:runtime:testDebugUnitTest` FloatAvoidInlineTailTest 4, RootFloatCarrierTest 4,
RootFloatOverhangTest 4, RootFloatForestTest 6, FloatAvoidPlanTest 19 (1 skipped),
FloatAvoidTextPairTest 3: all green. Swift (Catalyst) FloatAvoidInlineTailTests 4,
RootFloatCarrierTests 4, RootFloatOverhangTests 4, RootFloatForestTests 7, FloatAvoidPlanTests 19
(1 skipped): all green (FloatAvoidPlanTests was last run before U3 was added; U3 does not touch
FloatAvoidPlan).

## Corrections (after the independent check)

All five reported defects were reproduced and are real. Fixes are squashed into their unit's
commit (rule 5): U1 b79fc1447, U2 b1f370f79, U3 7b1e13a91.

1. U1, must-fix, absolutely positioned container without a Width wire — FIXED. Reproduced with
   the checker's document (first-letter-001 without the container's Width): the old gate accepted
   it. `FloatAvoidInlineTail.shape` (both twins) now returns null when the container is ABSOLUTE or
   FIXED and has no px Width (CSS 2.1 §10.3.7 shrink-to-fit is not computed by this layout).
   Pictures: that document is now drawn exactly as the base on both natives (android 1769 -> 1769
   "picture unchanged", ios 1584 -> 1584 "picture unchanged"; no red bar).
2. U1, must-fix, text wider than the gap — FIXED the first way the checker proposed. New shape
   flag `bfcIsInlineBox`; `FloatAvoidLayout` (both twins) measures the inline box unbounded and
   passes the width to `FloatAvoidPlan.place(bfcInlineSize:)`, which places the box beside the
   float only when that width fits the gap, else on the first line below the float (§9.5 "shifted
   downward until ... some content fits"). The wrong comment "any gap holds the start of a line" is
   gone. One judgement in it: `MEASURE_SLACK_PX = 1` — a measured width up to 1 CSS px over the gap
   still counts as fitting, because the natives measure text and floats in whole device pixels and
   the wire rounds px to 4 decimals (first-letter-001: the gap is 14.0625 and the space is as wide).
   Pictures: the checker's "WORD" document now has the word under the float at the container's
   left edge on both natives (opened: L8c/droidv/sheet.png and L8c/macv/sheet.png in the wave
   scratch folder), and the real first-letter-001 is as before (android 2641 -> 1775, ios
   2453 -> 1587, no red).
3. U3, must-fix, Kotlin NaN for a margin or border without px — FIXED. Kotlin `band()` now returns
   `Double?` (null for em, percentage, keyword), `reach()` and `narrowed()` return null on it, and
   the remaining guards are written positively (`!(below > 0.0)`), so a NaN cannot pass either.
   The false comment is replaced. Swift was already right (it returned nil); only the twin test
   was added there. Picture: the checker's 5em document on Android now has the grey box at the
   left edge like iOS and Chrome (L8c/droidv/sheet.png, row 3).
(Items 4 and 5 are done in the joined tree, by d98cf489b and 431e0ec94: all twelve last-baseline pages have 0 differing
pixels on both natives, wave58-float-axes/_note.md. The carrier rule itself was widened there too.)

4. U2, minor, eight more wrong pictures — NOT fixed (not trivial in the time: it needs the eight
   pictures drawn on both natives after a gate change), LEFT OVER for the next wave:
   css-grid/abspos/grid-abspos-staticpos-align-self-rtl-last-baseline-001..004 and
   -vertWM-last-baseline-001..004 stay stacked on both natives. Cause: `RootFloatCarrier` refuses a
   carried float with its own Direction or WritingMode. The checker is right that this is not the
   CSS rule (a float is placed by its containing block's writing mode). Only the comment on
   AXES / axes was corrected in both twins to say so. Proposed fix: drop Direction from AXES and
   allow WritingMode when both sizes are lengths, as `RootFloatForest.hasOwnSize` does.
5. U2, minor, "corrected" was too strong — wording fixed in the U2 section: the four
   grid-abspos-staticpos-align-self-{img-,}last-baseline-00{1,2} pictures are IMPROVED (box
   position right); the static position of the absolutely positioned, overflowing item is still
   wrong on both natives (android 48 to 144 px left). Passed to the next wave.

Re-run after the corrections (all on the corrected code):
- Android lab, real documents: first-letter-001 2641 -> 1775, first-letter-002 unchanged,
  display-flow-root-001 1270 -> 32, -list-item-001 1362 -> 147, name-case-sensitivity 2700 -> 2051,
  grid ...last-baseline-001 168 -> 48, display-flow-root-002 0 -> 0 unchanged,
  contain-inline-size-bfc-floats-001 unchanged. Same numbers as before the corrections.
- iOS replay, real documents: 2453 -> 1587, unchanged, 1358 -> 148, 1450 -> 263, 2928 -> 2397
  (2396 in the first run: one pixel, not looked into), 168 -> 48, 0 -> 0 unchanged, unchanged.
  The "ALL" blast run was NOT repeated; the corrections only narrow gates or move a box that is
  wider than its gap, and no wave57-final document has such a shape (the checker's finding).
- Kotlin: FloatAvoidInlineTailTest 6, RootFloatOverhangTest 5, RootFloatCarrierTest 4,
  RootFloatForestTest 6, FloatAvoidPlanTest 19 (1 skipped), FloatAvoidTextPairTest 3,
  FloatAvoidSeamWiringTest 2: green. SEEN RED with the three fixes removed: exactly the three new
  tests fail ("no px Width", "a word wider than the gap", "a margin without a px value").
- Swift (Catalyst, one call): FloatAvoidInlineTailTests 6, RootFloatOverhangTests 5,
  RootFloatCarrierTests 4, RootFloatForestTests 7, FloatAvoidPlanTests 19 (1 skipped): 41 green.
  SEEN RED with the two U1 fixes removed: exactly the two new U1 tests fail. The new Swift
  em-margin test was NOT seen red: Swift never had that defect, so there is no fix to remove.
  FloatAvoidLayoutRasterTests was not run.
- carriers.json: unchanged on purpose; the corrections move no picture of the corpus.

Next wave, added: items 4 and 5 above (twelve css-grid/abspos pictures in all).


STATUS: COMPLETE
