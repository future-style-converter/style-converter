# Check of lane L3-inline-boxes (wave 59)

Checker run 2026-12-26 15:53-16:40. Tree: (lost with the restart) trees/L3-inline-boxes
(HEAD 2ffe45219, `git status` empty at the end, nothing committed).
All scratch: (lost with the restart) check-L3-inline-boxes/

## What was executed

- Seven own pages (pages/chk-a..g.html, about 70 sentences the builder did not use) drawn by hidden Chrome
  (webprobe, chrome-155; pictures in chrome/), by the lane's Android build on the lab emulator (droid*/),
  by the lane's SwiftUI runtime on the Mac lab (mac*/), and by a build of campaign/wave59 on both (…-base/).
  Sheets Chrome | base | lane: ios3-{a,b,c,e,f,g}.png, and3-{a,b,c,e,f,g}.png.
- chk-d is the lane's fixture written out as HTML (six components); fixture3.png puts Chrome beside the
  converter output of the fixture JSON on Android and iOS.
- Own census over the 1435 documents of wave58-final (census.py): 7 with a boxed member, 9 with a lone
  inline box, 3 with an inline backdrop filter, 5 with hanging punctuation, 0 with a phrase tag as a member.
  Those 23 documents drawn on both natives with the lane's code against wave58-final / macbase.
- Mutation of four places in the Kotlin code, focused tests (mut.log), tree restored.

## Verdicts

- U1-member-boxes: DEFECT (4 must-fix). The corpus claims hold, most ordinary shapes are right on both natives.
- U2-lone-box-over-lines: HOLDS.
- U3-inline-backdrop-filter: HOLDS, with the limit the note states.
- Blast radius / carriers.json: HOLDS.
- Fixture: HOLDS on the three platforms through an HTML transcription; the JSON itself was not drawn by the web harness.
- Tests fail without the fix: HOLDS for Kotlin (executed), NOT-CHECKED for Swift.

## Must-fix

1. iOS, U1: with `letter-spacing` on the paragraph the strips lose width, the letters leave their box.
   chk-e row 1, `<p style="letter-spacing:3px">Wide <span style="border:2px solid blue;padding:0 4px">box</span> gap.</p>`:
   blue box x 74..122 in Chrome, iOS base and iOS lane; first letter of "box" at x 82 (Chrome), 81 (iOS base), 78 (iOS lane);
   "g" of "gap" at 132 / 131 / 125. Each strip is 3 px (= the letter-spacing) too narrow. chk-a "Spaced ... blue":
   the "b" stands left of its box (zoom-spaced.png). Android is right.
   Where: MemberSideSpace.swift `text(_:)` (U+2011 with `kern`), measured by ComponentRenderer.swift `runMeasurer`.
2. iOS, U1: the box does not follow its line when a bigger member makes a line of fixed `line-height` grow.
   chk-e row 3, `<p style="font-size:16px;line-height:24px">Edge <span style="font-size:26px;border:2px solid red">large edge</span> bordered.</p>`:
   red box rows 85..119 in Chrome, 81..115 on iOS lane (4 px high; the bottom border runs through the descenders).
   chk-b "Mixed small boxed sizes and large tinted": both boxes of that line are 3-4 px high, the letters of
   "small boxed" sit on the bottom border (zoom-mixed.png). Android is right; with `line-height: normal` iOS is right too (chk-g row 4).
   Where: ComponentRenderer.swift `memberBoxLayer` baseline closure (line * advance + ShiftedSpanLineGrowth.baselineDrop + ascender).
3. Android, U1: a `<code>`, `<kbd>` or `<samp>` member in a bold line is not bold. chk-f row 1
   `<p style="font-weight:bold">Bold host <code>code</code> x.</p>`, row 3 `<h3>Heading <code>code</code> ...`,
   chk-e `<h2>Title with <code>code</code>`, chk-g last row (kbd, samp). Chrome bold, iOS lane bold, Android base bold
   (stacked, in Inter), Android lane regular: 122 dark px in the word against 180 in Chrome (and3-f.png).
   A whole bold monospaced paragraph is bold on Android (chk-g row 3), so only the member's face loses the weight.
   Where: InlineSpanContent.kt, `fontFamily = CssFontFamilyResolver.resolveEntry("monospace")`. Cause not traced further.
4. Android, U1, and a false statement in code: PhraseMember.kt `sizeFactor` says "in a 1.5em one 19.5px".
   chk-f row 2 `<p style="font-size:1.5em">Em host <code>code</code> x.</p>` and chk-e `<h2 style="font-size:1.5em">`:
   Chrome 19.5 px (box 55x23), iOS lane 56x23, Android lane 24 px (box 28 high). The wire of `1.5em` is
   `{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}`, and the test `original.type == "length"` takes it for an absolute size.
   The Swift twin has the same test and still draws the right size, so the two receive different host lists; not traced.

## Should know

- Still wrong as before, on both natives (not worse): a box with a padded box inside it and a box in a `dir=rtl`
  paragraph stay stacked; a box in a `-webkit-line-clamp` paragraph (chk-c) and in a one-line `text-overflow: ellipsis`
  paragraph (chk-g: two bars, no top and bottom); a centred lone inline box over two lines stays one rectangle (chk-f).
- A space at the end of a box (`<span> spaced </span>end`) stands outside the box on both natives, inside in Chrome (4 px).
- iOS breaks one word earlier than Chrome in two places: the fixture's first sentence (the note says so: SF Mono) and
  chk-b "dashed em and" in an indented paragraph.
- Android paints a translucent border with darker corner squares (chk-e "translucent edge"); iOS and Chrome are even.
- With padding larger than the line gap Chrome paints the next line's box over the letters of the line above; both natives
  paint all boxes under all letters (chk-c "Tight lines").
- U3: Chrome inverts the letters of the same paragraph that lie in the rectangle ("Stripes", "block." in chk-f); both natives
  leave them black. This is the limit the note states. The one-rectangle claim holds in Chrome.
- The corpus has no member with a phrase tag: PhraseMember (code, kbd, mark, strong, small, del, ins) is carried only by the
  fixture, which has no baseline yet.
- The iOS boxes are placed by measurement (own line breaker), not from the laid-out text: every disagreement between the
  breaker and TextKit shows as a box beside its letters (items 1 and 2 are two such cases).
- Rule 12: ComponentRenderer.swift grew by 89 lines (`memberBoxLayer`, `runMeasurer`). MemberSideSpace.kt's class comment
  still speaks of a `Spacer`.
- Left by the builder in the tree, untracked and ignored: tools/wpt/refs/.../css-text/zz__inline-box-{spans,tags}.png (two folders).
- Not re-run: the full Compose and Swift suites, any Swift mutation (no derived data in the tree, six jobs waiting for xcode).
- The fixture JSON was not drawn by the web harness itself (test-all.sh is out of bounds); chk-d is its HTML transcription,
  web equals Chrome there (SSIM 1).
- From this check: the lane tree's ignored fixtures/wpt/_section-css-text.json now holds the last probe's section;
  the shared W59/macbuild cache was used for a build of campaign/wave59.

## Numbers reproduced

Android lane (own run): block-ellipsis-004/-005/-006 1260 -> 253, 1305 -> 302, 1305 -> 302; hanging-punctuation-inline-bound-001
55282 -> 5090; -block-bound-001 11820 -> 5069; backdrop-filter-border-radius-change 5562 -> 5175; -inline-positioning 75880 -> 42317;
the other 16 documents pixel-identical. iOS lane: 1010 -> 1004, 1070 -> 1053, 1070 -> 1053, 53399 -> 2663, 5283 -> 4893, 75522 -> 41861;
15 unchanged, two differ by one pixel of 1/255. The two Android passes near the bar were opened (hp-inline-and.png, hp-block-and.png):
three boxes cut at the line ends, the stop hangs, rows as in the reference.

Mutations (Kotlin), each made a test fail: MemberBox.pieces without the slice rule -> MemberBoxTest; LoneInlineBox without the
paragraph -> LoneInlineBoxTest; InlineBackdrop.chain = null -> InlineBackdropTest (2); StripMarks.measuring without the strips
-> HangingPunctuationTest. 28 tests, 5 failed.
