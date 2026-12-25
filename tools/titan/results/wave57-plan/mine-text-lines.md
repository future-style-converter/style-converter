# Wave 57 mining: text-lines

Read-only pass over `wave56-final`. Every picture named here was opened next to
its reference. "Simulated" means: the corrected region was painted into a copy
of the recorded capture and scored with `diffWebVsRef` (SSIM only; the colour
and missing-ink vetoes were not run). No code was changed and nothing was run on
a device. Probabilities allow for one or two pixels of error on the device.

Paths are shortened: `swift/` = `runtimes/swiftui/Sources/StyleConverterRuntime/`,
`compose/` = `runtimes/compose/src/main/java/com/styleconverter/runtime/`.

## Summary

| id | verdict | effort | likely turns | false passes made right |
|---|---|---|---|---|
| 57.19 underline range, inset, owner | take | large | ios 005, 006 (ios 011 a coin at best) | about 39 |
| 57.27a em offsets (iOS) | take | small | ios subelements-002 (.55) | 0 |
| 57.27b inherited lines, coloured member lines | take-part | medium | subelements-003 x2, text-decoration-color x2 | about 5 |
| 57.39 absolute text wraps (Android) | take | small | android 005, 006 | 1 |
| 57.47 Arabic letters joined | skip | medium | ios .35 | 1 |
| 57.48a hyphenate-limit-chars | take-part | medium | ios .5, android .4, loses ios hyphenate-character-002 | 0 |
| 57.48b ruby | take | medium | ios, android | 0 |
| 57.48c heading with only `::before` | take | small | ios, android | 0 |
| 57.48d links with a background | take | small to medium | ios, android | 2 |
| 57.50a empty-span-001 | take | small | ios | 1 |
| 57.50b min-content | take | small | ios | 1 |
| 57.50c counter-004 | skip | - | none | 0 |
| 57.50d block-ellipsis-032 | skip | - | none | 0 |
| 57.50e bidi-plaintext-br-001 | skip | - | none | 0 |
| 57.51a three hyphen dictionaries | skip | - | none | 0 |

Corrections to the queue text:
- 57.50 empty-span-001: the cause is not bidi and not one spacing constant. It is
  `vertical-align: top` read as an 8 px lift that leaks into child text.
- 57.48 heading: half of it is a wrong UA margin for `h3` (16 instead of 18.72),
  on both natives. The same number spoils text-decoration-color (57.27).
- 57.48 links: `InlineRunPlan` is not the refuser. Two gates in the fold are
  (see 57.48d).
- 57.51 hyphens: fixing the picture on iOS makes it match web, and web fails.

---

## 57.19 Underlines cover the whole sentence, ignore the inset, and follow raised words

**Pictures.** text-decoration-inset-001..004, 009, 012, 013, 015, 016, 024 (all
platforms): the whole sentence is underlined where only one word should be, and
the ends are not pulled in. 005/006 iOS: the line is right in extent but 9 px too
low (rows 178-180, reference 169-171), through the subscript. 005/006 Android:
the line jumps with each raised or lowered word, and the text runs off the page
(57.39). 011 natives: small, not bold, no lines, wrong wraps.

**Cause (confirmed, two losses plus two native painters).**
- `tools/titan/extract-fixture.mjs`, `collapseInlineRun` (3057) and its
  `pushEntry`: a chain of spans that only decorate is folded into
  `meta.decorations`, and only `{line, color}` is kept. The text range, the
  inset, offset, thickness and style are lost.
- `text-decoration-inset` is unknown to the converter
  (`CssPropertyValidator.kt`, about 138-140) and has no IR property.
- iOS folded spans use SwiftUI's own `.underline()`, which draws at the lowest
  shifted run. `DecorationMetrics.ownedUnderlineOffset` serves only whole
  components.
- Compose folded spans use `SpanStyle(textDecoration)`
  (`InlineSpanContent.spanStyle`), so each shifted word carries its own line.

**Fix.** (1) Give each `meta.decorations` entry an optional range and its own
inset, offset, thickness and style; absent range = whole text, so old documents
read the same. (2) Add `text-decoration-inset` (irmodel, parser, registry, three
triplets). (3) One band painter per native for folded spans: one y per
decorating box and per line, taken from the decorating box's own font, drawn
across shifted words. (4) Web: `DecorationSpans.ts` wraps the range only, and
passes the inset through when the browser supports it.

**Files.** `tools/titan/extract-fixture.mjs`; converter irmodel, parser,
registry, validator; `schema/spec` decoration wire; `DecorationWire` twins;
`swift/StyleEngine/typography/decoration/DecorationMetrics.swift`,
`swift/StyleEngine/typography/inline/InlineSpanRing.swift`,
`swift/Renderer/ComponentRenderer.swift` (about 6350-6560);
`compose/typography/inline/InlineSpanContent.kt`, `InlineSpanRing.kt`,
`UnderlineOffset.kt`; `runtimes/web/src/renderer/DecorationSpans.ts`.

**Reach.** 19 scored documents carry `meta.decorations`; 10 have an underlined
folded span. Passing cells near the line: inset-009 ios .9586, inset-004 ios
.9635, line-through-vertical android .9571, has-visited ios .9571 and android
.9579, all-prop-001 ios .9641 and android .9642.

**Cells.**
- inset-005 ios .85, inset-006 ios .85. Simulated .9719 and .973 with the line on
  the right row; .9707 and .9718 without any inset.
- inset-011 ios .25. Simulated .9909 in place, .9446 one pixel off. It also needs
  the fold to accept a line colour, `<br>`, and a 10em width against a 2em font.
- inset-011 android cannot pass: ceiling .8959.
- 025 and orthogonal-block-001 stay failing.
- Android 005/006 turn through 57.39, not here.
- False passes made right: 30 (ten tests, three platforms), 007 and 008 on web
  and iOS (4), 014 on three, 005/006 on web (2): about 39.

**Risk.** Medium to large. The wire change touches three runtimes at once. The
web part depends on the bundled Chrome 156 having `text-decoration-inset` on by
default: the feature name is in the binary, but `CSS.supports` could not be run.
Without it, web still gets the right range. Land the native painter and the
range first; both failing cells need only the painter.

**Tests.** Extractor: one word underlined in a sentence keeps its range; nested
chains keep two ranges. Converter: parser variants (one value, two values, auto).
Native unit tests: y of the band is the same with and without sup/sub; range
across a line wrap gives one band per line, inset only at the outer ends.

---

## 57.27a iOS ignores em and rem in top/left/right/bottom

**Picture.** text-decoration-subelements-002 iOS: both sentences are drawn over
each other at the top (`top: 1em` and `3em` ignored).

**Cause (confirmed).** `swift/StyleEngine/core/variables/DynamicValueResolver.swift`
resolves em and rem only for FontSize and LineHeight. The inset wire
`{"original":{"v":1,"u":"EM"}}` has no `px`, so `PositionExtractor.extractPx`
returns nil and the inset is dropped.

**Fix.** Resolve em and rem (not ch, ex, cap) for the four physical and four
logical insets in the same resolver, against the element's own computed font size.

**Files.** `DynamicValueResolver.swift`.

**Reach.** One scored document has em insets (this one). Six more use `1ch`
(available-size-*); they pass and are left alone.

**Cells.** subelements-002 ios .55. Simulated .9452 from Android's thin glyphs;
Android itself passes at .9776.

**Risk.** Very low. **Tests.** em, rem, negative em, nested font size.

---

## 57.27b Lines of a parent do not reach child blocks; a member with its own line colour does not fold

**Pictures.** subelements-003 natives: the sup sits on its own line; Android has
no blue underline. text-decoration-color natives: everything 3 to 5 px too high
(57.48c), sub and sup stacked in two lines, Android without lines.
propagation-05, currentcolor-004, color-mix-currentcolor-visited Android: no
underline. propagation-02/03 iOS: underline wrongly enters an inline-flex or
inline-grid. propagation-04: the last two lines miss their right decorations.
propagation-dynamic-001: neither bold nor underlined (a script change that is
not on the wire).

**Cause (confirmed).** Compose does not hand a parent's line and colour to block
children at all. iOS does it by accident: SwiftUI's `.underline()` is an
environment value, so nothing stops it at an inline-block, float or absolute
child. `InlineSpanRing` on both natives refuses a member whose line colour
differs from its text colour (`TextDecorationColor-divergence`), so sup and sub
fall out onto their own lines. propagation-04 is the extractor: `walkChildren`
loses the unclosed `<div>`.

**Fix.** Carry line, colour and thickness down to in-flow block children in both
renderers, and stop at floats, absolute boxes, inline-block, inline-flex,
inline-grid and tables (css-text-decor-3 section 2.1). Let the ring admit a
coloured line once 57.19's band painter draws it.

**Files.** Both `ComponentRenderer`s, both `InlineSpanRing`s.
`extract-fixture.mjs` only if the unclosed div is taken too (left out here).

**Reach.** 11 scored documents: currentcolor-004,
color-mix-currentcolor-visited, propagation-02..05, subelements-003,
text-decoration-color, inset-025, ruby-text-decoration-01, scope-visited.

**Cells.**
- subelements-003 android .65 (simulated .9746 without the blue line, .9939
  with), ios .55 (.9638; one pixel off .9517).
- text-decoration-color android .45 (.986 when all is right), ios .25 (.9431,
  the heading is 5 px wider on iOS). Both also need 57.48c.
- False passes made right: propagation-05 android, propagation-02/03 ios, and
  Android's missing lines in two more: about 5.

**Risk.** Medium. Depends on 57.19's painter; do it after, by the same person.
**Tests.** Propagation stops at each of the six boundaries; colour stays the
parent's; a child's own line adds to the parent's.

---

## 57.39 Absolute text does not wrap (Android)

**Picture.** text-decoration-inset-005 and -006 Android: the sentence runs off
the right edge in one line; the reference wraps it at the page.

**Cause (confirmed).** `compose/core/renderer/ComponentRenderer.kt`:
`RenderAbsoluteChild` (about 4949) measures through `absposOverflowMeasure`
(5145), which uses unbounded `Constraints()`. An `auto` width therefore becomes
the one-line width. CSS 2.1 section 10.3.7 says shrink-to-fit: the smaller of the
one-line width and the room left in the containing block, never below the longest
word. `CanvasRootHoist.staticPositionShrinkToFit` already does this for one shape.

**Fix.** Pass a maximum width (containing block minus the given left or right,
floored at the longest word) when the child has auto width, no left+right pair,
and is text only or an all-inline run. Leave out tables and box subtrees:
intrinsic measurement crashes on subcomposed layouts.

**Files.** `ComponentRenderer.kt` (or a small helper beside it).

**Reach.** 24 scored documents have nested absolute auto-width text of several
words; only 8 are wide enough to change. s-11-1-1b-005 uses the hoisted path and
does not move; absolute-tables-008..011 are tables, excluded, and pass today.
That leaves inset-005, 006 and 009. inset-009 passes and gets nearer.

**Cells.** inset-005 android .8 (simulated .9611 with the wrap alone, .987 with
the right lines), inset-006 android .8 (.963 and .9877). If line 2 lands 6 px
off, 005 falls to .9507. False passes: inset-009 android, 1.

**Risk.** Low. iOS already wraps. **Side finding:** `color: transparent` on a
table does not reach the `<td>` text in absolute-tables-008..011 on either
native: black X's show in cells that pass.

**Tests.** Wrap at the containing block with left only, right only and neither;
floor at the longest word; a table child keeps its measure.

---

## 57.47 Arabic letters that should join across two colours

**Picture.** boundary-shaping-009, all platforms: in rows 5 to 8 the last letter
before the colour change keeps its end form. iOS also sits about 1 px low.
Android's words touch and its font is wider.

**Cause.** As the queue says: `tools/titan/bidi-bake.mjs` places the two words as
two boxes, so no shaper sees both. I read the evidence note's conclusion, not
every line of the bake.

**Fix.** Keep touching words in one text with coloured runs.

**Cells.** ios .35. Simulated .9555 with perfect rows 5-8 pasted, .9733 with the
first rows also moved up one pixel; moving everything up one pixel without the
joining gives .9424. Android cannot pass. Web's false pass becomes right.

**Reach.** Only this document has the shape, but the bake serves every
right-to-left document, so all of them must be compared byte for byte.

**Verdict: skip.** A third of a cell for medium work in a shared tool. If the
bidi bake is opened for another reason, add it there.

---

## 57.48a hyphenate-limit-chars-001 (both natives)

**Picture.** The reference breaks `ex-/am-/ple`, `exam-/ple` or not at all,
letting the text overflow a one-character box. Both natives break letter by
letter; on iOS the rows also overlap and each box is one line high.

**Cause (corrected).** Not only the missing limit (`HyphenateLimitChars` is on a
parse-only list in both runtimes). The word is wider than the box, and the
dictionary path gives up:
- iOS `GreedyLineBreaker.split` calls dictionary points with
  `overflowFallback: false`, so no point is taken when none fits; then
  `hasUnbreakableOverflowingLine` stands down for any run with a dictionary
  (`hasDictionaryOpportunity`), and TextKit chops letters.
- Android `PreBreakPipeline.preBreak` stands down the same way for
  `hyphens: auto`, and Minikin chops letters.

**Fix.** iOS: filter `AutoHyphenation.breakOffsets` by the limit (word, before,
after); allow the fallback for the opening word; treat what is left as
overflowing. Android: read the dictionary points from an off-screen
`StaticLayout` with hyphenation on, hand them to the breaker, then the same rule.

**Files.** iOS `GreedyLineBreaker.swift`, `AutoHyphenation.swift`,
`ComponentRenderer.swift`; Android `PreBreakPipeline.kt`, `GreedyLineBreaker.kt`,
`AutoHyphenation.kt`, `ComponentRenderer.kt`; a small extractor on each side.

**Reach.** 9 scored documents use `hyphens: auto` with a language. Near the line:
hyphens-punctuation-001 ios .9588, hyphenate-character-002 ios .964 and android
.9503.

**Cells.** limit-chars ios .5, android .4. Simulated .9855 on the right rows,
.9689 one pixel right, .9568 one pixel low, .9475 both. **Loss:**
hyphenate-character-002 ios goes to about .932, because `tation` then overflows
as in Chrome, and web already fails that test for the same reason. So iOS is
about zero net; Android is the gain.

**Verdict: take-part**, low priority: the limit and the overflow rule on Android,
and on iOS only if the honest loss is accepted. **Risk** medium.
**Tests.** Limits 5/2/2, 8, auto; a word with no point overflows whole.

---

## 57.48b Ruby text is stacked under its base (both natives)

**Picture.** ruby-text-decoration-01: the reference shows small kana above each
kanji on one underlined line. Both natives show twelve separate lines, 48 px
apart; Android without underlines.

**Cause (confirmed).** The wire is right: `ruby` > `rb`, `rt` with
`Display: RUBY`, `RUBY_BASE`, `RUBY_TEXT`. No renderer path exists for those
displays; children fall into the block stack. Compose `typography/ruby/` holds
only a config and an extractor.

**Fix.** One small layout per native for `Display: RUBY`: pair each base with the
text that follows, reading text at 50 % size, centred, on top of the base, pairs
side by side with a shared baseline; a pair is as wide as the wider of the two.
The paragraph's underline is drawn once, under the bases.

**Files.** New `RubyLayout` in `swift/StyleEngine/typography/ruby/` and
`compose/typography/ruby/`; one dispatch line in each `ComponentRenderer`.

**Reach.** Two scored documents hold ruby: this one and direction-upright-002
(fails on all three platforms for other reasons; gate the layout to horizontal
text so it does not move).

**Cells.** ios .7, android .7. Simulated from each platform's own glyphs, with
the kana reduced to half size: ios .9905 (.9935 one pixel lower), android .9906
(.9937). The base glyphs must also start at the reference's columns: the third
and fourth pairs are wider than their kanji, which the rule above gives.

**Risk.** Low, no passing cell uses it. The underline on Android needs 57.27b's
propagation, or a line drawn by the ruby layout itself; prefer the second, so the
lane stands alone. **Tests.** Pair width, half size, baseline, vertical refused.

---

## 57.48c Heading whose only content is a `::before` text (and the h3 margin)

**Picture.** counter-reset-increment-overflow-underflow. iOS: rows 39 to 40 px
apart instead of 42, first row 3 px high. Android: numbers small, not bold, 20 px
apart, no margins.

**Cause (confirmed).**
- Both natives: `UABlockMargin.vertical(forTag:)` (Swift) and
  `uaVerticalBlockMargins` (Compose) give `h3` 16 px. The heading's font is
  1.17em since `UAElementFontRule`, so 1em is 18.72 px. h2 is 19 for 19.92, h4 21
  for 21.28, h5 27 for 22.18, h6 37 for 24.98.
- Android: the `::before` text is drawn by the wrapper in the parent's style.
  `PseudoTextFold.resolve` folds only `::after`, and `::before` only into
  `meta.runs`; the heading's own font and margins see an element with no text.

**Fix.** Correct the h2 to h6 margins to factor times the UA font size. In
`PseudoTextFold`, when a component has no own text, no children and no `::after`,
make an unstyled `::before` text its own text and drop the bucket.

**Files.** `UABlockMargin.swift`, `UaBlockChildMargins.kt`, `PseudoTextFold.kt`,
and the pins in `UaBlockChildMarginsTest.kt` (46-47) and `UABlockMarginTests.swift`
(45).

**Reach.** Margins: 3 scored documents have h2 to h6 (counter-list-item, this
one, text-decoration-color); all fail today, so no passing cell can fall. Leave
h1 at 21 (21.44 is right, but passing pages use it). `::before` fold: 29 scored
documents have an element with only a `::before` text, 28 of them passing. To
keep those still, **limit the fold to tags with their own UA font or margin (h1
to h6)**: then only this document changes.

**Cells.** ios .9 (simulated .9856, .9746 with a pixel of jitter), android .75.

**Risk.** Low with that limit; without it 28 passing Android cells move.
**Tests.** Margin table per tag; fold with and without own text, styled bucket
refused.

---

## 57.48d Links with a background break onto their own lines (both natives)

**Picture.** scope-visited. Rows 1 and 2: the link's background fills the whole
page width. From row 5 on, `Main` and the link are on separate lines, so nine
rows become fourteen or more.

**Cause (traced).**
- `InlineSpanRing.styledMemberTags` (both natives) has no `a`, so a host with an
  `<a>` member is refused with `member-tag`.
- `classify` passes `flat: !hasNested`, and `admit` refuses `BackgroundColor` for
  a member that has members of its own; `composeNested` would drop the outer
  background behind inner words.
- `InlineTagShrinkToFit.hugs` claims only elements whose children are all `<br>`,
  so a painted `<a>` holding a `<span>` keeps the page-wide fill.

**Fix.** Add `a` to the ring (its colour and underline are already on the wire).
Let a member with nested members keep its own background and have
`composeNested` paint the outer background where the inner member has none. Let
`hugs` accept an element whose content folds into one line of text.

**Files.** `InlineSpanRing`, `InlineRunFlow.swift` / `InlineRunFold.kt`,
`InlineTagShrinkToFit` on both natives.

**Reach.** `<a>` as a member of a text run: 2 scored documents, scope-visited and
has-visited (ios .9571, android .9579). Painted inline element with runs:
scope-visited, revert-val-002 (P .997), first-line-inherited-with-transition
(P .982, its box is two lines and already the right width) and currentcolor-003
(fails for other reasons).

**Cells.** ios .8, android .8. Simulated .988 and .9885 by moving each platform's
own rows together. False passes: has-visited on both natives has its links on
their own lines (on iOS two lines overlap); it becomes web's picture, which
passes at .997. Its link colours stay wrong on every platform.

**Risk.** Low to medium. Check has-visited first: it is within .008 of the line,
but moves toward the reference. **Tests.** `a` member folds with colour and
underline; outer background under a nested member without and with its own;
hug with a nested span; nested `a` in `a`.

---

## 57.50a empty-span-001 (iOS)

**Picture.** All twelve rows are exactly 4 px too high.

**Cause (found; the queue's guess is wrong).** The baked `<span>` root has
`vertical-align: top`. `VerticalAlignExtractor.swift` maps `top` to
`offsetPx = 8` and `bottom` to -8, and `TypographyApplier` (82, 219) applies it
as `.baselineOffset`, which SwiftUI passes to all text inside. The lines grow by
8 px and the text sits 4 px high. `vertical-align` is not inherited, and
`top` / `bottom` align a box in its line; they do not lift glyphs.

**Fix.** `top`, `bottom`, `text-top` and `text-bottom` give no baseline offset,
and an offset must not reach child elements (reset it at the child boundary).

**Files.** `VerticalAlignExtractor.swift`, `TypographyApplier.swift`.

**Reach.** Documents with a non-baseline value and text: scope-pseudo-element
(ios P .9767; its texts are 4 px high for the same reason and become right),
semi-replaced-stretch-button (P .9998), decorating-box-001 (length -10, P .9901,
keep), boundary-shaping-002 and 006 (keep), and two that fail for other reasons.
The fixture baselines may use `top`: check them.

**Cells.** ios .9 (simulated .9859). False passes made right: 1.

**Risk.** Low. The `super` = 4 pin in TypographyTests stays.
**Tests.** `top` gives zero; a child of a `super` span is not lifted twice.

---

## 57.50b hyphens-auto-min-content

**Picture.** The reference is a box with `2020-` and `12-12` on two lines. iOS
draws a one-pixel green bar and no text. Android draws one or two characters per
line in a narrow box, and passes.

**Cause (confirmed).** iOS `MinContentWidthLayout` offers one pixel and keeps
whatever the text answers, which for text without a space is nothing. Android
`BreakWordMinIntrinsicModifier` (`ComponentRenderer.kt` 7867, 8777) caps the
smallest width at one em, copied from the old web harness that broke inside words.

**Fix.** Smallest width = the widest piece between two places where a line may
break (spaces, after a hyphen before a letter or digit, ideographs), measured
with the run's font. iOS: compute it with the existing breaker and offer it.
Android: when capturing in WPT mode and the width is `min-content`, use that
number instead of the one-em cap.

**Files.** `MinContentWidthLayout.swift`, `SizeApplier.swift`;
`ComponentRenderer.kt`.

**Reach.** Scored documents with `min-content`: this one, and calc-size-grid-repeat
(P .975 on both, a `max-width` on an element without text; must not move). The
fixture baselines (PW_Sizing_Spacing_02) pin today's answer: keep the change to
WPT mode on both platforms.

**Cells.** ios .85 (simulated .9955). Android's false pass becomes right.

**Risk.** Low. **Tests.** `2020-12-12`, two words, one long word, CJK.

---

## 57.50c counter-004 (Android): skip

**Picture.** The Georgian letters are the same, but the first row wraps two
letters earlier. Android's Georgian font is wider. Confirmed; no layout fault.
Only another font could turn it.

## 57.50d block-ellipsis-032 (Android): skip

**Picture.** A red band stands between the text and the "..." on all three rows.
Taking all the red out gives .9447, less than today's .9453, so the queue is
right. The band is wrong on web too (P, false pass) and iOS leaves the third row
unjustified. A right picture needs the hanging space dropped before the "...",
plus right-aligned and justified last lines. No cell comes from it.

## 57.50e bidi-plaintext-br-001 (Android): skip

**Picture.** Words wider than the box stick out on the right in right-aligned
rows. Wider glyphs; I confirmed the picture and did not repeat the queue's
simulation (.9444 when moved inside, below today's .9482).

## 57.51a Three hyphen dictionaries: skip

**Picture.** hyphenate-character-002. The reference spells the breaks out by
hand. Web lacks `ta/tion`; iOS splits `tati/on` and `atio/n`; Android paints
hyphens that `hyphenate-character: ""` forbids, and breaks `re/al`, `a/tion`.
**Simulated.** Android without the hyphens .9532 (today .9503), still with wrong
breaks. iOS with Chrome's breaks .9322, a lost cell. Three dictionaries cannot
agree with a hand-written list. If 57.48a's Android part is taken, the hyphens go
away by themselves.

---

## Order and dependencies

- 57.48c's margin table comes before 57.27b (text-decoration-color needs both).
- 57.19's band painter comes before 57.27b and before 011 on iOS.
- 57.48d and 57.19 both edit `InlineSpanRing` and the two folds: one owner, or
  57.48d first (it is the smaller).
- 57.48b, 57.50a, 57.50b, 57.39 and 57.27a are independent of everything else.
