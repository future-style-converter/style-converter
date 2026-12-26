TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L4-text-breaks

# Lane L4 text-breaks (branch `wave57/L4-text-breaks`, six commits on `campaign/wave57`)

Nothing here touches the wire, the converter or the web runtime, so no web probe was run.

## How the numbers below were made, and what they are not

- **iOS "replica"**: a scratch Catalyst test drew all 1435 documents of wave57-open with the
  runtime before and after the lane; the two folders were compared pixel by pixel and the changed
  ones scored like the campaign does. The replica reads within about .003 of the device for the
  nine changed documents ("device" = wave57-open). It is not a device run.
- **Android**: no device was allowed and there is no replica. Android predictions rest on JVM
  tests plus scans of the 1435 documents. **No Android picture of this lane has been seen.**
- **Seen failing**: every unit's fix was removed, its test run, the failure read, the fix put back
  (`git diff` identical afterwards).

## U1-min-content — built

- Wrong: a label broke at its parent's width, so `2020-12-12` stayed on one line in a
  `width: min-content` box. `1-2` was also refused as a break; Chromium allows it after an
  ASCII letter or digit.
- Changed: `MinContentText.kt/.swift` (new), `WordBreakOpportunities.*: joinsDigits`,
  `ComponentRenderer.kt: PlaceholderContent` (`minContentLines`), `ComponentRenderer.swift:
  PlaceholderLabel.broken`.
- iOS replica .9849 -> .9969. Expect ios P (high), android stays P (was .9697, a false pass:
  a column of eight pieces of one or two characters, 2/0/2/0/-1/2/-1/2, instead of two lines).
- Pins changed, they encoded the refusal: `WordBreakOpportunitiesTest`,
  `WordBreakOpportunitiesTests` (`1-2`).
- Seen failing: `MinContentTextTest` 1, `WordBreakOpportunitiesTest` 1, `MinContentTextTests` 1
  (raster). The Swift mutation switched off `MinContentText`, not `joinsDigits`; the digit rule
  was seen failing in Kotlin only.
- Limit: a min-content run with a live dictionary keeps the older path.

## U2-valign-top-spans — built (iOS only; Android has no such offset)

- Wrong: `vertical-align: top|bottom` became an 8px baseline offset inherited by all text inside.
- Changed: `VerticalAlignExtractor.swift` (top, bottom, text-top, text-bottom -> 0).
- iOS replica: empty-span-001 .9051 -> .9944, expect P (high). scope-pseudo-element: letters now
  at the reference height, score flat (.9766 -> .9764), stays P.
- Also moves two cells that keep failing: contain-content-004 (.8267 -> .8265),
  position-absolute-semi-replaced-stretch-other (.4781 -> .479).
- Seen failing: `VerticalAlignEdgeTests` 2 assertions.

## U3-unbreakable-inline — built (Android only)

- Wrong: Compose clamped a painted inline word to its narrow parent, so background and shadow
  stopped short of the text.
- Changed: `UnbreakableInlineOverflow.kt` (new), `ComponentRenderer.kt: blockFlowWidth`.
- Expect inline-child-with-overflow-shadow android stays P (.9849, plan says ~.990) with the
  right picture. Not seen.
- Seen failing: the test that the renderer mounts the modifier (a source check) and, with the rule
  answering "no", the test "five no-break spaces are one unbreakable run". Nothing tests the width
  the modifier produces: with a modifier that does nothing every test stays green. **Open this
  Android picture first on the device.**

## U4-link-backgrounds — built (both natives)

- Wrong: `<a>` was refused as a member of an inline run, so links became blocks as wide as the line.
- Changed: `InlineSpanRing.*` (tag list, `bandOver`, `flat` removed), `InlineRunFold.kt`,
  `InlineRunFlow.swift`, `InlineTagShrinkToFit.*: flowsAsText`.
- iOS replica: scope-visited .7933 -> .9856 (expect P, high), has-visited .9581 -> .9898 (stays P,
  now web's picture). Android: folding all 1435 documents before and after changes these same two
  documents and no other; expect scope-visited android P (high), has-visited android stays P.
- Still not exact: has-visited link colours are not on the wire (web's picture lacks them too);
  a 1px coral edge remains on scope-visited rows 1-2 on iOS.
- Pins changed, they encoded the refusal: `BlockCaretBandTest`, `InlineRunFoldTest`,
  `BlockCaretBandTests`, `InlineSpanRingTests` (each now pins `white-space` as the refused case);
  `InlineTagShrinkToFitTest` source check renamed for `hugsText` (in the U3 commit).
- Seen failing: `LinkBackgroundTest` 2, `LinkBackgroundTests` all 4 methods.

## U5-ruby — built (both natives)

- Wrong: no native knew `display: ruby`; every base and reading was a line of its own.
- Changed: `RubyPairs.*`, `RubyLine.kt`, `RubyLineLayout.swift` (new), one branch in each renderer.
- iOS replica .9275 -> .994, expect P (high). Android expect P (medium: layout arithmetic is the
  same, the picture is unseen). It is the only document with `display: ruby`.
- Seen failing: `RubyPairsTest` 2, `RubyPairsTests` 2.
- Limit: one line only; a ruby that must wrap, or sits among other text, keeps the old path.

## U6-hyphenate-limits — built (both natives)

- Wrong: `hyphenate-limit-chars` was parsed and ignored, and a syllable wider than the box was cut
  between letters.
- Changed: `HyphenationLimits.*` (new); Android `DictionaryCuts.kt`, `MinikinDictionary.kt`; iOS
  `TightLineStack.swift`, `GreedyLineBreaker.swift` (an opening word may overflow at a dictionary
  point), `StyleBuilder.swift`.
- iOS replica .8937 -> .9801, expect P (high). hyphenate-character-002 and every other hyphens
  document: no pixel changed.
- Android expect P (**low to medium**). `MinikinDictionary` asks the platform's line breaker for
  the dictionary points; that call has never run, the JVM test injects the points. It needs
  Android 10; older hosts keep the old picture and log it.
- Android gate: it takes over only when a limit removes a point or the first syllable is more than
  a pixel wider than the box. By box widths no other hyphens document should enter, but that was
  reasoned, not measured. Watch hyphenate-character-002 (android .9503, no margin). hyphens-auto-001
  cannot enter: it declares no language. The one pixel is a safety margin for a head that fills its
  box exactly; no corpus document has one.
- Limit: the property is not inherited by the runtimes (only a direct declaration counts).
- Pin changed: `WordBreakOpportunitiesTests.testDictionaryPointsNeverUseTheOverflowFallback` said a
  word whose dictionary heads all overflow stays whole. It cited no reference, and box 1 of
  hyphenate-limit-chars-001 shows Chromium doing the opposite. Now
  `testDictionaryPointsUseTheOverflowFallback`. Found only by the whole-package run at the end.
- Seen failing: `DictionaryCutsTest` 1, `HyphenationLimitsTests` all 4 methods.

## Test totals on the last commit

- Compose, whole module: 3817 tests, 0 failures. Each of the six commits also passed the
  typography and inline-layout tests on its own.
- Swift (Catalyst): whole package 2477 tests, 0 failures, 3 skipped (existing tests that need
  corpus files this tree does not hold; at least two are census tests, run them where the corpus is).
- Swift was not built at the five commits before the last; if one is dropped, rebuild.

## For landing

- Lane L3 edits `InlineSpanRing`, `InlineRunFold`, `InlineRunFlow` and both `ComponentRenderer`
  files too: expect small conflicts. L3 also owns the 2px span underlines still visible in
  scope-visited.
- Android pictures to open first: inline-child-with-overflow-shadow, hyphenate-limit-chars-001,
  ruby-text-decoration-01, hyphenate-character-002.

STATUS: COMPLETE
