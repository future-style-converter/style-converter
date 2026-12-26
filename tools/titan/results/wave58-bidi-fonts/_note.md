TREE: $LAB/trees/L34-bidi-fonts

Lane L34-bidi-fonts, branch wave58/L34-bidi-fonts, two commits on campaign/wave58. The lane had 17 minutes.

## U1-all-overrides-on-the-wire (A3.5) — built; see Corrections: digits now in order on all three, the `display` rewrite is gone
- Wrong: the runtimes apply `all` when they style a box, but layout steps read the raw list. all-prop-001 kept margin 10em, float and width .5em.
- Changed (converter): new AllShorthandReset.kt, one call in PropertiesParser.parse after shorthand expansion. Declarations before `all` leave the wire, except direction and unicode-bidi (css-cascade-4 3.1, 6.4). `All` stays.
- Proof and pictures: see Corrections (the first version's numbers no longer apply).
- Blast radius: 2 documents of 30 sections have declarations before `all`: all-prop-001 and css-ui/appearance-revert-001.tentative.
- Fixtures whose wire changes: fixtures/properties/global/longtail.json (All_Initial, All_Inherit, All_Unset, All_Revert, All_RevertLayer) and fixtures/combinations/all-then-color.json (ATC_PropsThenAll_InGreenParent). The runtimes already dropped these values when styling.
- Not covered: `all: initial` on a block tag stays a block on the natives, whatever `display` it had.

## U2-courier-new (A12.13, iOS) — built
- Wrong: Courier New was left out of InstalledNamedFonts, so iOS drew its monospace fallback, and `ch` was measured in that fallback (box 118 px for 117).
- Second cause, found by the first picture (which did not move): the capture host registers a document face for `monospace`, so the label already had a face and the installed-name step stood down. It now walks the list in order: a document face wins only when its name comes first (css-fonts-4 5.2).
- Changed: InstalledNamedFonts.families gains "courier new"; new overload apply(to: ComponentStyle) also re-measures `ch` in the installed face through StyleBuilder.chPx(installedFace:); the ComponentRenderer call passes the style, not its text part.
- Checked by reading the font files: iOS 26.0 and 26.2 simulator runtimes and this Mac both carry version 5.00.2x with the same metrics; advance 9.6016 px at 16 px, so 12ch + borders = 117.2 px, the reference's 117.
- Proof: mac.sh, 8 documents (every one that names Arial, Times, Times New Roman or Courier New): hyphens-auto-control 2324 -> 375 pixels unlike the reference, the other seven byte-identical. Looked at: typewriter letters and box widths like the reference.
- Blast radius: 1 document names Courier New, and it is the only one that has a named installed family together with `ch`. WPT capture only.
- Pin changed: testTheFirstAvailableNameWins used Courier New as its "installed but unchecked" family; it now uses Georgia.
- Android has no such font: part of the font decision 58.42.

## Unrun tests
- InstalledNamedFontsTests (Swift), RUN: 7 tests, 0 failures. testTheFirstAvailableNameWins must fail without the "courier new" row; testTheChUnitMeasuresTheNamedFace must fail when the line `s.spacing.context.chAdvancePx = ch` is removed. testADocumentFaceWinsOnlyWhenItsNameComesFirst was SEEN failing with the old `fontFaceName == nil` guard.

## Dropped
- A13.13 (standalone <i>): lane L16 already has it, commit 53b89ad5a (UAPhraseFace on both natives). Not built twice.
- A16.20 (Hebrew too narrow): it is the face. Advances at 16 px: Lucida Grande 122.1 (the reference's box is 121.0), SF Hebrew 112.9 (what iOS falls to), Noto Sans Hebrew 117.8 (Android). iOS ships no Lucida Grande. Belongs to the font decision 58.42.
- A1.16 (absolute box after <br>): not started beyond confirming the pictures. The two natives fail differently (iOS puts the box at the host's origin, Android one line too low and with the host's padding twice), so it needs two fixes and a device picture.
- 58.33 (Arabic words that touch) and the right-to-left bullet of 58.40: not started, no time.

## For the next wave
- A1.16, 58.33 and the 58.40 bullet are untouched.
- Android: an inline host (a Row) whose first child cannot be folded into one paragraph gives that child the whole width, and the text behind it is lost (ComponentRenderer, DisplayType.INLINE; InlineRunFold bails with `member-tag:bdo` / `member-prop:All`). No corpus picture shows it now. Fix it before the converter states `display: inline` for `all: initial`.

## Corrections
1. U1 on Android (must-fix): reproduced from the checker's sheet. Cause read in the code: the rewrite made the div an inline host, i.e. a Compose Row; the fold refuses `bdo` and `All`; the first text fills the Row and " 321" gets no width.
   - The `display: inline` rewrite is REMOVED from the converter (the bake below makes it unnecessary, and any other document of this shape would lose text on Android).
   - The cause of the wrong digits is fixed for all three runtimes in the bidi bake (tools/titan): it declined because the div is an inline override under <body>. An inline with only blocks beside it is a paragraph of its own, so nothing can reorder with it and it can be baked whatever its unicode-bidi (bidi-inline-root.mjs: isAloneInParagraph, offsetInLine, dropWhatAllResets; bidi-bake.mjs: five small call sites). Nine digits, each at Chromium's place.
   - Pictures, all looked at. Android 2291 -> 2055 pixels unlike the reference, iOS (Mac replay) 2202 -> 1851: "123 456 789" on one line at the left under the text on both. Web: byte-identical to wave57-final (score 0.9822, PASS). What still differs from the reference is the face: `all: initial` gives Times, as Chrome itself draws the test; the reference page is in Inter.
   - Controls: css-text/bidi/empty-span-001 (the other inline-root test) has the same document, the same web picture and unchanged native pictures. appearance-revert-001, all-prop-initial-color and display-contents-button: web pictures byte-identical; appearance-revert-001 unchanged on Android, one colour level of edge smoothing on iOS.
   - Blast radius of the bake: extract.log of all 30 sections has one test with "no block-level bake root", all-prop-001.
   - Tests: bidi-*.test.mjs 94 pass, 0 fail, 5 skipped. "wave 58: all-prop-001" SEEN failing without the `alone` rule, and without dropWhatAllResets. :converter:test green. All tooling tests: 2659 pass, 2 fail (land-units wave-55 replays 1500/1501), the same 2 fail on campaign/wave58 without this lane.
   - Pin changed: "U2: all-prop-001 still declines" encoded the defect; it is now "an override with text beside it still declines" on the same walk. The recorded walk gained the two new facts (alone, offsetInLine 2).
2. U2 (minor): the test is added and run, and was seen failing with the old guard ("ArialMT" is not equal to "CourierNewPSMT").

STATUS: COMPLETE
