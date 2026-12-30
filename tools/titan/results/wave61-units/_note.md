# wave61 / lane units: the general pass, font units, math, variables and the readers of shares

Branch `wave61/units`, head f36f3e4a1, with `wave61/boxes` (eb739d189) merged. Nothing pushed. Commits: U1 463d3c9cd, U2 36917e00c, U3 da5600915, U4 86a03607a, U5 07b61c202, U6 a0310311f, U7 a4368e867, U8 8556fa212, U9 d6562bffc, U10 c8360b37e, U11 38de0d8e2, U12 a13dd009f, U13 f36f3e4a1; merges b5bfccabb, fcefe68f4.

## Units

**U1 length-share.** One evaluator for a share and a length together: `LengthShare.px / split / isLinear / readable` (both phones, core/variables). `PercentInsetResolve.split` calls it. Before, `min(50%, 2000px)` and `round(100%, 1px)` were taken for a sum. An endless or undefined result is nil; `sign()`, CR as a blank, `svw dvh vi vb` are read.
Proof: `LengthShareTests` / `LengthShareTest`. Seen failing without the check for comparisons (run after the commit): Android 6 tests in 4 classes, iPhone 4 tests.

**U2, U10 spec-cites.** Section numbers that exist. `spec-cite-validate.mjs`: 0 unknown.

**U3 what-is-no-length.** `1e400em` crashed Android and wrote `infpx` on the iPhone: it stays as written and is logged (`length-not-finite`). Addresses, shown strings and language tags are not scanned. A font size is at least 0, and 0 is a known size. Only `monospace` alone has 13px. A state or media block with a font size counts from it, and the base style is resolved all the same. Generated boxes read `font` and the named sizes. Shadows beside a calculation know the css-color-4 functions.
Seen failing: iPhone 41 failures in 6 tests, Android 8 of 24.

**U4 font-units, U5 page-unknown.** ch, ex, cap, ic, lh and the root's are pixels of the face that is painted, from one function (`FontUnits`, `GlyphHeights`, `ComputedLine`), for the pass, math and the old places; viewport units in math; a custom property in the place of a length (`LengthVariables`). `LateLengths` runs the same pass when a box is drawn and replaces GlyphLengthWire and RelativeInsetWire. Android measures the bundled faces without a Context; where the unit tests have no metrics, one ch is half an em.

Seen failing: Android 4 of 4 probes of the old code (variable, ch, lh, calc), iPhone 2 variable tests.

**U6 share-readers.** Border radii, clip-path, background position and size, grid tracks and translate drew as if nothing were declared for `calc(50% - 0.5em)`, `min(1.5ex, 40%)`, `clamp(2ch, 50%, 6ch)`. The readers keep the text and work it out when the box is known. What cannot be read is the initial value and a log line.
Seen failing with the reader switched off: Android 17 of 27 tests, iPhone 59 failures in 12 tests.

**U7 gap-shares.** `GapShares`: `gap: 5%`, `calc(0.5em + 1%)`, `max(3ch, 5%)` count from the container's content box, once, before the first reader. On Android this has to happen at `declaredProperties`, which the flow of the content reads.
Seen failing with the function switched off (run after the commit): Android 2 tests, iPhone 1.

**U8 tab-and-hanging-indent.** Android read no length of tab-size and not `4.0`, which the wire writes, so every tab was 8 spaces. The iPhone moved every line of a paragraph with a negative indent; now only the first hangs out (`FirstLineIndent`, `GreedyLineBreaker`; sample 017).
Seen failing with the functions switched off (run after the commit): Android 3 tab tests, iPhone testTheIndentIsOnTheFirstLine. Sample 017 goes from 1718 to 1053 unlike pixels and its lines stand as in Chrome.

**U9 shares-of-text.** letter-spacing, word-spacing, text-decoration-thickness and text-underline-offset in % count from the font size; text-indent in % from the content box; `circle(calc(50% - 0.5em))` clips; `minmax(45px, 60px)` grows to its maximum before `1fr` (iPhone); kept tabs are measured where they are drawn, by count or length, also in folded lines (Android).
Seen failing with five lines switched off: Android 2 tests, iPhone 7 failures in 3 tests.

**U11 what-px-showed (Android).** The census found 7 scored documents that got worse. The px version of the same documents is equally wrong on dev: the faults lay in the px paths, hidden while `2lh` and `5ch` had no pixels.
- `MulticolLinesDown.lineCount`: lines of 16.25px have baselines 17 apart, so 7 lines were counted as 10 and cut through. `continue: discard` goes to the path that knows it.
- `PageTableSizes`: the width of an empty `<colgroup>` was lost.
- A line height in ch is no longer rounded up to the device pixel; only boxes are.

Seen failing with the three fixes switched off: 3 tests.

**U12 page-fonts-first.** A flex row reads `flex-basis: max(8ch, 30%)` of its items before they are drawn, so with a font file of the document it was the content's width. `LateLengths.page`, called by `StylePageCanvas` on both phones, runs the pass once more when the fonts are registered. Sample 086 on the iPhone is right now.
Seen failing: Android 2 tests. The iPhone test stayed green when the canvas did not call the pass; **U13 canvas-pin** sends it through the canvas, and it fails without the call.

## Measured

| | before this lane | now |
|---|---|---|
| first blind set, 120 samples, clearly off (own rough mark), iPhone | 36 (un1) | 10 |
| same, Android | 38 (un1) | 14 |
| 160-sample gallery, twin equals px: em / rem / calc, iPhone | 150 / 154 / 159 (ph4) | 150 / 154 / 159 |
| same, Android | 153 / 154 / 159 | 153 / 154 / 159 |
| same, web | 153 / 154 / 159 | 153 / 154 / 159 |

"Clearly off" is more than 400 unlike pixels and 1.3 times what the sample without the declaration has. It counts text in another face too, and is a sorting aid, not a score. The set was used for repair, so these numbers say nothing about unseen samples. uu3 was drawn before U11 and U12; after them only sample 086 changed.
Looking at the sheets: sheets 01 and 05, 06 on uu2, sheets 00, 02, 03, 04, 07, 08, 09 on uu3, so all 120 once; 01, 05, 06 were compared with uu3 by number only. Wrong for more than the letters' face: 043 to 046 and 092 on the iPhone (below).
Own set, 78 samples for what the blind set does not cover (oo2, all sheets looked at): wrong are 023 and 073 (below).
The 3 em samples left on the iPhone differ in anti-aliasing only (looked at).

Scored documents, all 1435 on both phones against the wave 60 pictures:
- iPhone: 2 differ, css-pseudo/first-letter-003 and line-clamp/block-ellipsis-015.tentative. The phones lane found that the unchanged base draws the same 2. Drawn twice: decoded plainly, and decoded as the test app does.
- Android: 7 differed before U11. After it the 214 documents with columns, `continue`, a colgroup or font units were drawn again: 3 differ, discard-multicol-001, -002, -004. In the second box line 5 is one pixel lower, level with lines 1 and 3 as in the reference; unlike pixels go from about 2410 to 2560, because all lines stand one pixel lower than in the reference there. The other 1221 were not drawn again after U11.
- Web: not drawn. The gallery and both sample sets were.

Suites on the last code: Compose 5214, 0 failures (33 skipped). SwiftUI 3645, 0 failures (4 skipped). Converter 706 and web 1619 passed on U10; no file of theirs changed after it. U13 changes a test only.

## Pins changed

- U3: `testUiMonospaceArmsTheGate` and twin (Chrome: 16px); "A state that changes the size keeps its em".
- U4: GlyphLengthWireTest became LateLengthsTest; RelativeInsetWireTests, MulticolDiscardEllipsisTest, OwnOutsideMarkerTest, FirstLetterLaneDocs follow the px.
- U6: `aTransformWithAShare` and twin (typed share instead of text). Type changes only: ShadowMarginBoxTest, BorderFidelityWave1Test, BackdropAdversarialProbeTest, BackdropClipGeometryTest, PageGridsTest.
- U9: `CodeOnPagesTest.tabsGoToTheirStops` (the tab stays in the line and is measured at drawing); TabStopsTest has the new signature.
- U12: PagePlacementTest, a source pin, names the new call.

## Still wrong

- iPhone: bare text in a container with columns is one column (043 to 046, 092). Also in px.
- `fit-content(calc(30% + 1em))` takes the limit instead of the content, both phones, also in px.
- `width: calc(infinity * 1px)`: the phones leave it as written (the full line); Chrome makes it huge. No crash.
- `circle(var(--r))` is lost in the converter.
- iPhone: in a justified paragraph with a hanging indent the first line is not filled. Tabs in lines the system breaks (`pre-wrap`) are logged, not measured.
- An indent in % counts from the containing block where the box's own width is not known before the layout.
- `8rch`, `2rlh` in the test pictures: Chrome's page has Inter on its root there, the phones count from Chrome's own default (Times 16px, line 18), which is right for an ordinary page. A document that styles its root cannot be right: the wire has no root size.
- pow(), sqrt(), sin(), pi and e are not worked out.

## For the next wave

- `tools/titan/mac-replay/MacReplayTests.swift` decodes with a plain JSONDecoder; the test app uses `StylePageDocument.parse`. Units of a font take another road there. It should decode the same way. A private copy that does drew both sample sets and all 1435 documents the same as the plain one, after U12.
- A second, unused TabSizeConfig lies in the Android TypographyConfig.
- PageTableSizes and MulticolLinesDown were touched in U11 although they are not on this lane's list; the boxes lane was finished by then.

## Accident

At the start I drew the first blind set under the run id `un1`, which existed. I stopped my own processes after 8 seconds. `un1.web.log` was emptied; un1.json and its pictures are untouched.

# Second round (repairs from the second check, 825cbcfe6 to fca1b9b91)

- **U14 (F1), 3f17bf373.** Android: a tab took its width from letter spacing, half of which the text system leaves out at the start of a line. Now a tab is one space stretched to its way (`TabStops.placed`). Pins changed, mechanism only: TabStopsTest "each tab is as wide as its way", `CodeOnPagesTest.tabsGoToTheirStops`. Gallery sample em-11 now has Chrome's indents on Android; it did not before.
- **U15 (F2), bb65a58df.** em below a box counted from the box's base size also while a matching media or state block set another. New `LengthsInForce` (both phones): a box with a font-changing block remembers its text, and when the block holds the same pass runs over its subtree with the size in force. Off again gives the base result. Without such a block nothing is remembered. Risk: a declaration that a later rewrite changed, and a generated box that a rewrite made a child, keep the px of the base state.
- **U16 (F3, F4, F5), 856c9afe4.** iPhone: overlays in a hanging paragraph know the lead of each line (`DecorationRunMeasurer.lineLeads`, `FirstLineIndent.lineLeads`), and justify also fills the first line (`JustifiedLines.gaps`). Both phones: a line after a br does not hang (`inlineRunLabel(isFirst:)`, `StackedRunText.withIndent`). A paragraph without a negative indent keeps the system path.
- **U17 (F6, F8), 35684475b.** A gradient with a stop such as `calc(50% - 10px)` lost its whole layer. `WrittenImages` keeps share and length together and the stop resolver works them out on the gradient line: linear, radial, conic, repeating, and mask gradients (`MaskStopLengths`). iPhone: an address layer keeps its place in the list, so the icon over a gradient is drawn.
- **U18 (F7), 084867bb1.** Android: a share inside clamp() of a translate counted the margins in (`TransformMarginBox`).
- **U19 (small ones), fca1b9b91.** Addresses in cross-fade() and image() are left alone (`LengthWire`). `font-size: 0` of a generated box is a known size and one below 0 is dropped (`LengthText.fontSize`, `GeneratedFont`).

Each unit has a test on the phones it changes that was seen to fail without the fix: TabStopsTest, LengthsInForceTest/Tests, HangingIndentTests, StackedRunTextTest, GradientSharesTest/Tests, TransformMarginBoxTest, RelativeLengthsEdgeTest/Tests.

## Pictures

- 160 samples, equal to the px twin: em 153/150/153, rem 154/154/154, calc 159/159/159 (web, iPhone, Android), the same as before this round. Unlike before the round: only em-11 on Android (better), nothing on iPhone.
- Own px and relative pages (tabs, hanging, gradients, moves, blocks): each pair is equal, and looked at beside Chrome; the exceptions are below.
- Census, by text search over the 1435 documents: no media or state block, no tab, no negative indent, no gradient stop with a calculation. So 81 documents were drawn whose data goes through a changed reader (gradients, masks, translate, cross-fade, image(), addresses). Clearly changed: none. iPhone has 73 faint pixels in anchor-center-safe and 7 in gradient-button, not traced to a unit.

## Still wrong after the second round

- F9, not repaired: `width: calc(100% - 1e400em)` and `height: calc(1e308 * 10em); max-height: 40px`. A result without a finite value stays as written; css-values-4 would take the largest value. Dev drew both like Chrome on Android, so this is a regression, in a case no scored document has. The clamp belongs in the evaluator every reader shares, and several pins ask for no result.
- `font: caption` and `font: menu` on a generated box: the size is the system's and stays unknown.
- Quoted "monospace" was left: the converter drops the quotes. The checker measured 80px in Chrome (16px letters) against 65px on both phones (13px letters), so this is a fault: a quoted name is not the generic one.
- `order: var(--zero)` still becomes a length.
- A positive indent with br also indents the line after the br (both phones); on iPhone every line. As on dev.
- iPhone: a `pre-wrap` line with tabs does not wrap. As on dev.
- Gradients: colour hints are drawn as an even mix (logged); `in oklab` with a calculated stop is refused; `to top left` has a fixed angle and a conic stop at a bare angle has no place, both from the converter.

# Third round (repairs from the check of the joined lanes, 153e5c1ef to f777d78a1)

- **U20 (T1), 153e5c1ef.** Android: a tab stop by count was 1.5 to 3px too wide, and letter spacing was left out. The stop is now measured on the spaces the renderer draws, between two digits, because Android drops half of the letter spacing at the edges of a line (`TabStops.placed`). A tab at the start of a line and `tab-size` as a length are kept.
- **U21 (T4), 91d33b148.** Tests of the call sites. iPhone, drawn (`HangingDrawnTests`): a box and an underline on lower lines, a br, justify. Android: the brush `MaskApplier` paints with for a stop at `calc(100% - 40px)`, and a source pin on `StackedRunText.withIndent`, the only call the hanging repair added there; boxes and justify are the system's own work on Android.
- **U22 (T3), 4c8f7d138.** iPhone: a span with a background was built without the indent of its lower lines and without the widened spaces of a justified line (`stretchedText(band:)`).
- **U23, ae26189d8.** Not on the list. The joined tree had one red test on each phone (`GradientSharesTest`, "the layer stays"): boxes U10 turns `calc(5)` into `5` before the gradient reader of U17 sees it. A number is refused as a place again.
- **U24 (T2), 73ca771a6.** iPhone: `minmax(min-content, 1fr)`, `max-content` and `auto` as the low bound keep the content of the column (`GridContentFloors`), measured as Compose does. Items over several columns do not count; under `auto` items that hide their overflow do not either.
- **U25 (T5), f777d78a1.** `calc(100% - 1e400em)` is the longest length, 8190px, and what is no number is 0; the limits come after. It took two places on each phone (`TypedCalc.held`, `CalcEvaluator.held`). 8190px and not more, because Compose throws for a box that is larger than 32766 pixels of the device on both sides.

Each test was seen to fail without its fix or with its call site undone. For U25 the changed pins are the test.

## Pins changed

- U20: the measuring function in TabStopsTest, mechanism only.
- U25, pins that asked for no result: RelativeLengthsEdgeTest and Tests, LengthShareTest and Tests, LengthVariablesTest and Tests (`1e400em` in a variable is a length now; the case uses `1e400`).

## Pictures

- 160 samples, equal to the px twin: em 153/150/153, rem 154/154/154, calc 159/159/159 (web, iPhone, Android), as before.
- Own samples, four pages of 14, beside Chrome, dev and the state before. Tabs on Android: 9 of 14 are as on dev, 4 are nearer to Chrome than dev, and one (Georgia, whose glyphs are another font's there) is 1946 pixels away against 1851 on dev; its tab line stands level with its line of spaces. Tracks and marked spans on iPhone: every cell is nearer to Chrome than before or unchanged. Endless lengths: both phones are as near as dev or nearer in every cell; only the bare `margin-left: 1e400em` is still unlike Chrome. The px and the relative page are equal on both phones.
- 28 more boxes with an endless length in sizes, edges, gaps, tracks, text and moves: no crash on either phone.
- The ordinary pages (30, and 6 more pages of this wave): no pixel changed on either phone.
- Scored documents: none has a tab, a hanging indent, such a track or a gradient stop at a number. The 56 that come closest (calculations, `fr`, marked spans in text, indents, endless numbers) were drawn before and after on both phones: no pixel changed.

Suites on the last commit (after f777d78a1 only an unused import went): Compose 5237 and app 55, 0 failures (33 skipped). SwiftUI 3677, 0 failures (4 skipped). Converter and web were not run again: no file of theirs changed.

## Still wrong after the third round

- F9 of the second round is repaired. A bare `1e400em` without calc() in `width` is not: the converter leaves it untyped. `calc(infinity * 1px)` also stays as written.
- An endless border, shadow, outline or negative inset is drawn on the phones; Chrome shows none of it. A grid with endless tracks and gaps differs too.
- Both phones: a marked span that is the whole of a hanging paragraph is painted as one box from the padding edge.
- Android: the line behind a br hangs out when the br and a marked span are in one label. As on dev.
- Android: `minmax(auto, 1fr)` counts an item that hides its overflow, and an item in a template with named lines loses its background. As on dev.
- iPhone: a template with named lines and minmax is one column; an inline grid of `minmax(min-content, 1fr)` is too narrow; an item over all columns gives a flexible track nothing (also on Android). As on dev.
- Android: with word spacing, real spaces at the start of a line lose half of it, so a tab, which is right, does not stand level with them.
# After the last check

The check of the third round found two faults more, both repaired here:

- iPhone: `minmax(auto, 1fr)` kept the content of its item although the item says `min-width: 0`. A written `min-width` now stands in the place of the automatic least size (css-grid-2 §6.6). Android has had this fault since before the wave and still has it (queue).
- `calc(NaN * 1px)` and `calc(infinity * 1px)` were not read. `NaN`, `infinity`, `pi` and `e` are numbers now on both phones (css-values-4 §10.7). Android had drawn the first one right before the wave by leaving it out.

Its third point, a calculated `font-weight` that Android would not draw bold, did not hold: the picture shows it bold.

STATUS: COMPLETE
