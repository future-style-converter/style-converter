TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L18-headings-fonts

# Wave 56, lane L18: positioned headings, iOS fonts, iOS line box

Branch wave56/L18-headings-fonts: 46dd2bfa (U1), f732d887 (U2), 2121c474 (U3). No converter, extractor or web file changed, so
no web probe was needed. No device, simulator or gate was run.

How the iOS numbers below were made: every per-test IR of wave56-open (1435 documents) was rendered through a copy of the harness
canvas on Mac Catalyst, once with the base sources and once with this branch, with the document fonts the feeder pins (DejaVu Sans
Mono for monospace, the corpus @font-face files). Scored with inject-wpt-block's diffWebVsRef against the frozen references.
On unchanged documents this agrees with the wave56-open device score to about .0003-.003 (example: inset-009 .9618 here, .9586 on
the device). It is a prediction, not a device score. Result: 12 documents changed, none got a lower score. A 13th
(clip-path-borderBox-1e) differs by edge anti-aliasing only (at most 8 of 255), same score.

| document | base here | branch here | device, wave56-open |
|---|---|---|---|
| inset-005 / -006 | .8998 / .8990 | .9632 / .9640 | .8995 / .8987 |
| inset-014 | .9232 | .9948 | .9238 |
| inset-007 / -008 | .8642 / .8680 | .9681 / .9674 | .8732 / .8762 |
| dotted-001 / -002 | .5562 / .5473 | .9531 / .9528 | .5318 / .5426 |
| inset-011 | .6900 | .7658 | .7014 |
| subelements-002 | .7972 | .7984 | .7976 |
| line-through-vertical (see U2: does not predict the device) | .9091 | .9119 | .9100 |
| bidi-plaintext-br-001 | .9425 | .9962 | .9572 |
| boundary-shaping-006 | .9709 | .9711 | .9714 |

## U1-heading-margin (46dd2bfa), iOS and Compose

- Wrong: an absolutely positioned h1 got neither its UA margin nor the 2em face when it held elements. Wave 55 fixed that and
  reverted it because inset-005 / -006 then sat 5-7 px high: a sup / sub makes its line box taller (CSS 2.1 10.8.1) and neither
  runtime grew the line.
- Changed: the four wave-55 commits (85afc360, cac1d6a3, 69f95267, 1dc521c1) are back, plus ShiftedSpanLineGrowth.kt / .swift
  (the growth, with Blink's rounding: 6.667 px above and 5.733 px below for inset-005). iOS adds it to the pinned label height
  and the decoration rows; Compose lays the grown boxes (ComposedLinePitch.Plan.ownsBaseline), called through ShiftedSpanLabel.kt.
- A declared `line-height` NUMBER is inherited by the sup / sub as a factor, a length or percentage as the computed length (CSS 2.1
  10.8.1): LineHeightNormal.isDeclaredNumber on both runtimes. No document of wave56-open has such a number together with a sup / sub.
- Proof: Compose focused run 77 tests, 0 failures; Swift suites named UAHeadingFoldGate, UAPositionedHeadingMargin (+SeamWiring),
  UAElementFontRule, DecorationInsetLineBox, ShiftedSpanLineGrowth all pass. Seen failing with the fix removed: Swift raster test on
  inset-005's IR (last ink row of "the" 68, wanted 74); Compose 4 of 5 ShiftedSpanLineGrowthTest.
- Pins retargeted (they encoded the old rule "a heading with children keeps 16 px"): UAElementFontRuleTest.kt,
  UAElementFontRuleTests.swift, UAElementFontRuleSeamWiringTest.kt.
- Expected: inset-005, -006, -014 ios score above .95 (high confidence); inset-014 android too (.9867 on the device in wave 55).
  NONE of these pictures is right yet: iOS ignores `text-decoration-inset`, the property these tests are about. On inset-005 / -006 the
  text position now matches, but one continuous underline runs under the subscript and is not extended at the ends; the reference
  breaks it at the sup / sub and extends it by .25em. On inset-014 the .5ch extension at the fragment ends is missing (probe picture
  against the reference). If they pass, on either platform, look at the picture before counting them.
  inset-005 / -006 / subelements-002 android should improve; no pass promised.
- Risk: Compose still does not wrap an absolutely positioned heading at the page width, so "fox" is cut off on inset-005 / -006 /
  -009 android. If 005 or 006 android passes, its picture is still wrong: look at it before counting it.
- Growth is limited to WPT capture and the bundled Inter; a larger unshifted inline member does not grow the line.

## U2-ios-fonts (f732d887), iOS; underline offset on both

- Wrong: iOS resolved only @font-face families, so `times new roman, serif` drew New York and `arial` drew Inter: other widths,
  other line breaks. `text-underline-offset` was stored and never painted, on iOS and Compose.
- Changed: InstalledNamedFonts.swift (Arial, Times New Roman, Times; the first available name in the declared list wins, WPT capture
  only), called once from ComponentRenderer.styledContent; FontFaceMatcher reads `ArialMT` / `TimesNewRomanPSMT` as weight 400.
  The offset: DecorationMetrics.top / ownedUnderlineOffset (Swift), DecorationColorOps.bandTop / ownedUnderlineOffset (Kotlin).
- `times` is an approximation on iOS. The Mac (references, and the Catalyst probe) has a separate Times face; iOS has none and gets
  Times New Roman. One document: line-through-vertical ios (fails, .9100). Its probe value .9119 was made with the Mac's face and does
  not predict the device. No pass was predicted for it.
- iOS drops the offset for `double` / `wavy` underlines, because SwiftUI's built-in draws them and has no offset; it logs that once
  (DecorationMetrics.reportBuiltInUnderline). Compose applies it (it paints both as solid bands). No corpus document has the combination.
- The iOS 26.2 simulator image ships the same Arial 5.01.2x and Times New Roman 5.01.4x files, with the same metrics, as the Mac that
  drew the references (read from the font files). Compose has no font twin: Android ships neither family.
- inset-009 (must not move) carries two underlines and one offset; the wire does not say which line owns it (the reference offsets
  only the green one), so the offset stands down there and logs once. Its picture is unchanged in the probe.
- `courier new` is deliberately left out: its one document (hyphens-auto-control) passes on the monospace fallback.
- Proof: InstalledNamedFontsTests 4/4, UnderlineOffsetBandTest 3/3 (both on inset-007's IR). Seen failing with the fix removed: Swift
  heading right edge 316 instead of 268 and no ink row at 35-37 below the glyph top; Kotlin underline row 163 instead of 170.
- Expected: inset-007, -008 ios score above .95 (high), but these pictures are not right either: on inset-007 the underline runs under
  the whole heading, where the reference underlines only the middle words, shifted 10 px. Look before counting them.
  bidi-plaintext-br-001 ios stays passing and should rise. Android inset-007's underline moves 7 px down to the reference row; no
  pass (the font differs).
- Side effect outside WPT: a document that declares a length `text-underline-offset` now gets it on both native platforms, as on web.
  The committed 327 baselines contain none; fixtures/properties/typography/text-underline-offset.json and text-decoration-metrics.json do.

## U3-ios-linebox (2121c474), iOS

- Wrong: a declared `line-height: normal` ran on the face's raw height (18.625 px for DejaVu 16) where Chromium rounds ascent, descent
  and gap separately (19), so later blocks sat 1-2 rows high.
- Changed: wave 55's NB-ios (b7108a42, NormalLineBox.swift) is back with one more guard in PlaceholderLabel (`broken.reWraps`).
  Why it was reverted: in hyphenate-character-002 the empty hyphen string leaves `tation` wider than the box, TextKit wraps it again, and the
  pinned box is one line short per such word, so the text climbs 9 rows. Such a run now keeps its natural height.
- Proof: the loss reproduces in the probe (002: .9706 -> .9170, device .9535 -> .9165 in wave 55) and is gone with the guard (.9706, picture
  unchanged). NormalLineBoxTests 9 (1 skipped: needs a run path), NormalLineBoxSeamTests 2/2. Seen failing: without the guard the first ink
  row is 7, wanted >= 16; without the box the block is 226 px tall, wanted 229.
- hyphenate-character-001 / -003 / -004 do NOT change in the probe: Catalyst already rounds these boxes to the reference height. Their
  evidence is wave 55's device run of the same code: .9780 / .9759 / .9750.
- Expected: hyphenate-character-004 ios passes (high, from that device run). 001 and 003 keep passing and rise. 002 keeps its picture.
- dotted-001 / -002 ios are a TOSS-UP: .9531 / .9528 here, within the probe's error of the .95 line. They need U2 and U3 together. The
  whole picture is 1 px low; Chrome floors the half leading. A shift that corrects it was tried and removed: it gave +.002 there and
  took -.0013 from the passing boundary-shaping documents.
- boundary-shaping-001..008 ios: one-line box 42 -> 41 px on the device; pass today at .9695-.9792 and are expected to stay.

## Checks on the final branch

- Swift, 47 text classes: 442 tests, 1 skipped, 0 failures. Compose, typography package + seam reachability + heading margin: 564 tests,
  0 failures. Focused suites only; the full suites were not run.
- NormalLineBoxSeamTests reads Arial's metrics live because DocumentFontRegistryTests leaves a deleted copy of Arial registered in the test
  process, which answers to the same name with other metrics. Test-only.

- After the checker's remarks (46dd2bfa / f732d887 / 2121c474), touched classes only: Compose 89 tests, 0 failures; Swift 121 tests, 1
  skipped, 0 failures. The 442 and 564 counts above are from before that change and were not repeated; neither was the picture probe,
  because no corpus document reaches the changed branches. Seen failing with the number rule removed: Compose
  ShiftedSpanLineGrowthTest 1 of 6; Swift inset-005 with a declared 1.25, last ink row of "the" 77, wanted 74 (+-1).
- ComponentRenderer.kt is now +50 / -10 against the campaign branch (was +86 changed lines): the growth and offset blocks moved to
  ShiftedSpanLabel.kt and UnderlineOffset.kt. carriers.json is unchanged and still true.

## For the next wave

- The wire should say which underline a `text-underline-offset`, thickness and style belong to (inset-009).
- iOS draws one continuous underline over the whole run and ignores `text-decoration-inset`; that is most of what is left on inset-005 to -008 and -014.
- Compose: absolutely positioned headings should wrap at the available width.
- The iOS hyphenation dictionary has no break inside `tation` (`im-ple-men-tation`); Chrome breaks `im-ple-men-ta-tion`.

STATUS: COMPLETE
