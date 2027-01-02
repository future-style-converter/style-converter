# Wave 64, phones: layout faults (branch wave64/phones, commit 5c81ad325)

S = runtimes/swiftui/Sources/StyleConverterRuntime, K = runtimes/compose/src/main/java/com/styleconverter/runtime.
"Clear" = pixels clearly different from Chrome, before -> after (iPhone / Android). What is left in a right picture is the edges of letters.

| page | phone | cause | fix | clear pixels | right now |
|---|---|---|---|---|---|
| s057 | both | a `<br>` at the end of a line of text was kept as a line of its own | the last break of a line is cut: S/StyleEngine/typography/inline/{LastBreak,InlineRunFlow,LineFold}.swift, K/typography/inline/InlineRunFold.kt | 10456->705 / 10835->1930 | yes |
| s073 | both | every box held its floats | HungFloats.{swift,kt}: a plain block ends with its flow, its floats hang out, the formatting context around keeps the room | 3826->130 / 3987->291 | yes |
| u024 | Android | `padding: 5%` was not added to the width of a content box | LineWidth.sidesInPx: per cent sides become px of the container's width | 6606->3551 | yes |
| u028 | Android | the same | the same | 12350->2208 | yes |
| u042 | Android | NOT FOUND: the heading stands at y=56 in Chrome and on both phones, before my changes too | none | unchanged | see below |
| u008 | iPhone | the 80px basis was claimed again after the row was solved (108px) | FlexRowContent.hasBasis | 2703->848 | yes |
| u022 | iPhone | a `minmax(70px, auto)` row took its content only | GridTrackMath.bounded, and such rows stretch | 43869->1396 | yes |
| s108 | iPhone | a stretched item ignored its margins | FlexAutoMargins.bleed is signed | 8306->434 | yes |
| u020 | both | the word was centred only in a box with a height of its own | ChildlessFlexText.{swift,kt} | 484->238 / 1539->1322 | yes |
| u027 | iPhone | the square corner of a child over the round corner cast a shadow | BoxShadowConfig.coversCorners, StyleBuilder: then the shadow is that of the border box | 951->909 | yes |
| u047 | iPhone | floats below a heading, one of them clearing, had the old row packer | FloatFlowHost, ComponentRendererFloats: the float calculator takes them | 94962->256 | yes |
| s096 | both | columns as high as the boxes; Chrome: no lower than an equal share of all the content, the last margin with it | MulticolWholeBoxes.columns, MulticolParagraphs.equalShare (Swift), MulticolLinesDown.plan (Kotlin) | 139->59 / 171->91 | yes |
| s097 | iPhone | the heading's margin was counted in the columns below it | ColumnTextAmongBlocks: boxes that stay whole get a row of columns below the heading, as on Android | 24044->633 | yes |
| u056 | iPhone (Android: rule 5px longer) | the same | the same | 26350->1492 / 3866->3861 | yes |
| u060 | both | `<legend>` was no block, so the labels after it made no line | StackedRunText.kt, TextAmongBlocks.swift | 4790->1220 / 5968->5520 | yes; Android's fieldset is 1px lower in height than Chrome's |

u027: Chrome does not round the children's corners either (`overflow: hidden` of the body goes to the window), so those stay square.

## Tests
- New: PageFlowEndsTest.kt, PageBoxSizesTest.kt, PageFlowEndsTests.swift, PageBoxSizesTests.swift; changed: ChildlessFlexTextTest.kt, ChildlessFlexTextTests.swift.
- Run against the old code: the 7 Swift tests that compile there (break, labels, basis, rows, margins, columns below a heading, clearing float) all fail. The others need new functions and do not compile there; the Kotlin ones were not run against the old code.
- No test draws u027's shadow: only the decision is tested.
- All tests, Android: 5421, 1 fails: RootControlLineTest "a hidden input takes no place in the line". It reads a third root that commit 70dfddff1 (before me) removes; I read that in the code, I did not run it there. Left alone.
- All tests, iPhone: 973, 1 fails: StylePageStickyAroundTests.testNothingIsMadeAgainWhileThePageScrolls. It fails with the same numbers (599/557, 672/630) on the code before me. Left alone.

## No regressions
- known (65 pictures a phone): no picture differs from known-a3 (limit: 24 levels in a colour channel).
- unseen (132) and unseen2 (69) against the "-after" pictures: every picture that changed is nearer to Chrome or equal; all looked at. Some of these come from commits before mine (s034, s061, s075, s076, s078, s098-s100, s105, u032, u044, u057).
- The WPT pages were NOT drawn: the column height and the floats-only rule can change results there.

## Left
- u042 Android: the yellow mark behind "07:40" is as high as the line (28px), in Chrome about 18; "full table" wraps one word earlier.
- iPhone: a block of one float only, followed by text in the same parent (`<div><div><img float></div>words</div>`): the words still start below the float, as before. Android sets them beside it.
- Columns: a paragraph between boxes that refuse a cut stays whole on iPhone; Chrome may cut it between its lines.

Later in the wave: both failing tests named above pass since the repairs after the checks. The scored pages that this work can
touch were drawn with the joined code: five are nearer to Chrome on the iPhone, two differ by pixels that cannot be seen.
That drawing was not valid for Android: the script took the old descriptions. See `../wave64-gate/_note.md`.

STATUS: COMPLETE
