TREE: $LAB/trees/L27-ios-text-calc

# Wave 58, lane L27: calc-size() on both natives, the text items on iOS

Items: A9.16, A9.21, A12.3, A12.4, A13.12, A14.1 to A14.5. All ten are built.
iOS numbers are the Mac replay (mac.sh) scored with diffWebVsRef, replay before -> after.
Swift commits U3 to U7 each type-check on their own; the order matters (U5 before U6 before U7).

## U1-android-calc-size (A14.2, A14.3, A14.4)
Wrong: calc-size(auto, ...) on a ratio box read the empty content (0) as basis, and its minimum read the ratio size as content: half squares. Two empty inline-blocks were stacked, and a row of atoms answered its whole width as min-content.
Changed: sizing/SizingApplier.kt applySizing (ratioW, ratioH), CalcSizeLayout.kt ratioPx, CalcSizeMinLayout.kt fromRatio, CalcSizeValue.kt CalcSizeMath.ratioPx, layout/InlineBlockAtom.kt spec(isEmpty) + hasAutoHeight, layout/InlineFlowLayout.kt AtomRowMeasurePolicy.
Known limit: the second, width-only copy of the calc lanes in SizingApplier.kt does not know the ratio.

## U2-android-hanging-punctuation (the Android half of A12.3's pages)
Wrong: hanging-punctuation was parsed and dropped.
Changed: new typography/wrapping/HangingPunctuation.kt and IdeographBreaks.kt; ComponentRenderer.kt: inherited list, ownLines (hangingLines), withLastMember at the fold, translationX for first. WPT capture only; a run in which nothing hangs stays with Minikin.
Known limits: first is not drawn for several lines (logged). InlineSpanRing still logs a stated loss for a member's hanging-punctuation although last is drawn now.

## U3-ios-hyphenate-with-punctuation (A12.4)
Wrong: the dictionary has no entry for "example.", so TextKit cut the word after the lines were counted.
Changed: AutoHyphenation.breakOffsets, withoutOuterPunctuation.
hyphens-punctuation-001: 0.9588 -> 0.9989.

## U4-ios-calc-size (A14.1, A14.5)
Wrong: calc-size() minimums were dropped; auto and fit-content read only the min-content size.
Changed: SizeExtractor, SizeConfig, CalcSizeValue.preferredBasis / usedAsMinimum, CalcSizeSizeLayout, new CalcSizeMinLayout.swift (with FitContentWidthLayout), SizeApplier, InlineBlockAtom.spec(isEmpty), ComponentRenderer (flexMainPlan bails for a calc-size minimum), StyleBuilder.minFloor.
flex-001..006 0.975-0.982 -> 0.9992; aspect-ratio-003..005 0.972 -> 0.9992; min-max-sizes-002/003/005/006 0.982-0.987 -> 0.9992; flex-009: the red strip is gone.
Known limits: a flex item with a calc-size minimum and a preferred size larger than the container is not shrunk. The true fit-content clamp is used only for a box whose child has a calc-size() width; .fixedSize (max-content) stays for all others.

## U5-ios-lines-without-spaces (A12.3, A13.12)
Wrong: "no space in the text" meant "one line", so Japanese text was cut at the top. Typographic spaces at a line end had to fit.
Changed: new IdeographBreaks.swift, HangingSpaces.swift, HangingPunctuation.swift; GreedyLineBreaker.lines(hanging:), SoftHyphenPolicy.admitsPreBreak, InlineSpanRing.alignment, InheritedText, PlaceholderLabel in ComponentRenderer.
block-bound-001 0.7390 -> 0.9939; first-002 0.9812 -> 0.9970; inline-001 0.9557 -> 0.9803; skip-spaces-001 0.9753 -> 0.9762 (the dash is behind ABCDEF again).
Honest loss: hanging-punctuation-inline-bound-001 ios (fails before and after) 0.6820 -> 0.6273. The text was cut and ran out of its box; now all of it is readable inside, but in four lines instead of three, because the inline box is drawn as one block and its two 3px borders narrow every line.

## U6-ios-justify (A9.21)
Wrong: justify was drawn flush left everywhere on iOS.
Changed: new JustifiedLines.swift; PlaceholderLabel stretchedText. block-ellipsis-032 0.9899 -> 0.9919, third box stretched as in the reference.
Not gated to WPT capture. Fixtures whose iOS pictures may move: properties/typography/text-justify, text-align-last, text-align, audit-phase12.

## U7-ios-text-columns (A9.16)
Wrong: text directly in a multicol box ran across the whole box.
Changed: new columns/MulticolTextColumns.swift; one branch and multicolTextColumns(style:) in ComponentRenderer; inlineRunLabel passes rawText (an underscore in a text was taken for one of a name). WPT capture only.
discard-multicol-001/-002/-004 0.961 -> 0.992.
Known limit: where widows or orphans would move a line the text stays in one column (logged).

## Proof
- Pictures looked at: iOS sheet of all changed text pages; for the calc-size pages the pixel counts: all of them now differ from the reference by the 382 (or 673) pixels of their text line, the same as the pages of the family that were right before.
- mac.sh ALL (1435 documents): 29 pictures changed. 24 are this lane's. The other 5 (flex-gap-decorations-023, clip-path-borderBox-1e, clip-path-contentBox-1e, backdrop-filter-border-radius-change, backdrop-filter-clip-radius-zoom) differ by 1 to 55 faint pixels: drawing noise. No right picture became wrong.
- Swift tests were run without the queue, linked against the mac.sh build: whole suite 2696 tests, 0 failures. With the fixes disabled in two throw-away builds these failed: testOuterPunctuationDoesNotHideTheWord, testClosingMarksStayWithTheLineBefore, testAllowEndHangsTheStop, testLastHangsTheClosingBracket, testTrailingSpacesHang, testAClampedLineIsJustified, testLastLinesStayFlushLeft, testDiscardDropsTheLineAfterTheLastColumn, testBlockEllipsisMarksTheLastKeptLine, testMinimum, testPreferredBasis, testFlexItemsTakeTheirCalcSizeMinimum, testRatioBoxes, testContentSizesOfTwoInlineBlocks, testB2AnEmptyBoxWithAnAutoHeightIsZeroHigh.
- Kotlin tests were run without gradle (Kotlin compiler + JUnit on the changed files): 320 tests of 26 classes, 0 failures. With the fixes disabled 6 failed: the three CalcSizeRatioTest rows about the basis, the minimum and the ratio node, the new InlineBlockAtomTest row, and HangingPunctuationTest allow-end and last.
- Pinned test replaced: CalcSizeValueTests.testMinWidthCalcSizeKeepsTheIntrinsicFallback (it pinned the dropped minimum; now testTheMinimumsRouteToTheirCalcSlots).

## Unrun tests
None unrun, but neither suite went through gradle / xcodebuild. New or changed classes for the joined tree:
CalcSizeLayoutRasterTests, IdeographBreaksTests, JustifiedLinesTests, MulticolTextColumnsTests, CalcSizeValueTests, InlineBlockAtomTests, AutoHyphenationTests (Swift);
CalcSizeRatioTest, InlineBlockAtomTest, HangingPunctuationTest (Compose).

## Android pictures (droid.sh, 33 documents, sheet looked at)
- calc-size-aspect-ratio-001..005 0.971 -> 0.9984; min-max-sizes-002/003/005/006 0.981-0.986 -> 0.9984.
- hanging-punctuation-first-002 0.9860 -> 0.9933; -inline-001 0.9454 -> 0.9537 (should pass now); -block-bound-001 0.7450 -> 0.8454: the three lines are right, but every line stands about 5px lower than in the reference, so the cell still fails.
- hanging-punctuation-inline-bound-001 is unchanged: nothing hangs there on Android. Not traced.
- The other documents in the list are unchanged, among them every page with a row of atoms in a shrink-to-fit parent (AtomRowMeasurePolicy).

## Should pass now
css-text/hanging-punctuation/hanging-punctuation-block-bound-001.html ios
css-text/hanging-punctuation/hanging-punctuation-inline-001.html android

## Passed with a wrong picture, right now
ios: calc-size-flex-001..006 and -009, calc-size-aspect-ratio-003..005, calc-size-min-max-sizes-002/003/005/006, hyphens-punctuation-001, hanging-punctuation-first-002 and -inline-001, text-decoration-skip-spaces-001, block-ellipsis-032.tentative, discard-multicol-001/002/004
android: calc-size-aspect-ratio-001..005, calc-size-min-max-sizes-002/003/005/006, hanging-punctuation-first-002

## For the next wave
- L30 (ratio boxes) touches the same places in SizeApplier.swift and SizingApplier.kt: after the join look at calc-size-aspect-ratio-001..005 on both.
- calc-size-flex-008 (min() inside calc-size) reaches the runtimes as an unmapped Generic, calc-size-grid-repeat needs a calc-size() max-width: both still wrong on both natives.
- Android: a 60px Japanese line in a 90px line box stands about 5px low (block-bound-001). That is all that is left of this page.
- An inline box with borders over several lines (hanging-punctuation-inline-bound-001) needs a box per line.

STATUS: COMPLETE
