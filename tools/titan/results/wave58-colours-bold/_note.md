TREE: $LAB/trees/L16-colours-bold

# Lane L16: colours of links, bold and slanted words (backlog 58.29, 58.37; audit A3.7, A3.17, A13.11, A13.13)

**For lane L34: audit finding A13.13 (a standalone `<i>` is upright) is DONE here as U3. Do not build it again.**

## U1 link-and-currentcolor-ink (commit 019ef517)

Wrong: a link of a WPT test points at the page itself, so Chrome paints it as visited (purple, or what
`:visited` says). Our extractor always wrote #0000EE, and a script only ever gets the unvisited colour.
And `color: color-mix(in lch, currentcolor, …)` reached the runtimes unresolved, so the text was gray or black.

Changed (extractor only): new `tools/titan/ink-colours.mjs` (`inkNeedsBrowser`, `visitedStyles`,
`readLinkInk`) reads the painted colours through the browser's own inspector protocol
(`CSS.getComputedStyleForNode`); call sites in `post-load-extract.mjs`, `shadow-flatten-live.mjs` and one
line in `extract-fixture.mjs`. No runtime change.

Proof
- `node --test tools/titan/ink-colours.test.mjs`: 5 pass. Seen failing: without the clause
  `!(tag === 'a' && opts.link)` the has-visited test fails.
- Census over all sections: 13 tests have a link or a text colour made from currentcolor; all 13 drawn on all
  three platforms, 9 change, 4 stay as they were.
- Web probe: 13 of 13 pass, 12 at 0.9991 or higher (all-prop-initial-visited 0.9843: colour right, but the
  font is Times, see "Left").
- iOS (mac.sh), pixels unlike the reference: color-mix-currentcolor-visited 6894 -> 368, currentcolor-004
  1501 -> 397, nested 1141 -> 163, 003 935 -> 230, has-visited 2602 -> 1568, caret 1802 -> 785.
- Android (droid.sh): 003 0.9940 -> 0.9991, nested 0.9911 -> 0.9992, has-visited 0.9935 -> 0.9964;
  caret 1642 -> 607 pixels.
- Looked at: all 13 on web, iOS and Android next to the reference. Every colour is right.

Now right (passed before with a wrong picture): all 12 cells of 58.29, and the same tests on the other
platforms: css-cascade/all-prop-{initial,revert,unset}-visited, css-color/color-mix-currentcolor-{003,
nested-for-color-property,visited}, css-color/currentcolor-004, selectors/{caret-color-visited-inheritance,
has-visited} (web: the colour; ios, android).

## U2 bold-and-slanted-words (commit 16b89ec4)

Wrong: `<p>there is <strong>no red</strong>.</p>` reaches the wire as one text, so 325 pages showed the words
regular and upright.

Changed
- Extractor: new `tools/titan/phrase-styles.mjs` lists the ranges (`_textStyles`). They are measured with
  `elementRanges` of `decoration-ranges.mjs`; if the markup does not fold to the text, nothing is written.
  `settleTextStyles` drops ranges whose text a later pass replaced, and says so.
- Converter and wire: new optional key `meta.textStyles`
  `[{start, end, fontWeight?: "bolder", fontStyle?: "italic"}]` (UTF-16 offsets, end exclusive), in
  `schema/ir-v2.schema.json`, spec 01 and 04, golden `schema/conformance/fixtures/v2/text-styles.json`
  (real converter output).
- Web: `renderer/TextStyles.ts`, spans inside the text; also inside decorating boxes.
- Natives: `PhraseStyles` (twins) turns the ranges into the styled spans the label already draws for folded
  members. `FaceMarks` (twins) lets the line breaking measure a bold word as bold: without it a bold word was
  measured in the regular face and the line ended too late.

Proof
- Web probe, ALL 328 pages with such words: 323 closer to the reference, 0 farther; nearly all are 0.9999 or
  1.0 now. No pass is lost.
- iOS, mac.sh, all of them: 335 pictures closer (with U1 and U3), 0 farther, 9 unchanged.
- Android, droid.sh, sample of 67: 65 closer (SSIM), 0 farther.
- Nearest to the line: every one of them moved AWAY from it (android anchor-position-multicol-007 0.9520 ->
  0.9534, ios anchor-position-multicol-017 0.9511 -> 0.9526, android hyphenate-character-002 0.9503 -> 0.9639).
- Looked at, on all three: first-letter-001, text-decoration-line, subelements-002 and -003,
  hyphenate-character-002, box-sizing-012, ch-unit-001, css-transform-3d-transform-style, all-prop-001,
  propagation-dynamic-001, ch-units-vrl-007, flex-gap-decorations-019. The words are bold or slanted as in the
  reference, and lines now break where Chrome breaks them (box-sizing-012, ch-unit-001 were wrong before).
- Tests: `phrase-styles.test.mjs` 7 pass, 3 of them seen failing with the call `noteTextStyles(node, cmp)`
  removed. Converter: `IRWireV2Test`, `CssParsingTextAndChildrenTest`, `SchemaConformanceTest` pass. Web: 1456
  pass, conformance included. Extractor suites: 642 pass, 0 fail.

Should pass now: none is certain. Still failing on web, but closer: ch-units-vrl-007 and -008 0.917 -> 0.9409,
hyphenate-character-002 0.9344 -> 0.947.
Now right: `pictures-corrected.txt` in this folder (cells that passed with plain words and where nothing else is
wrong; for Android only the sampled ones are listed, the others are expected to follow).

Risks
- Every page with "no red" changes its first line, so recorded native texts or pictures of older waves differ.
- Under `hyphens: auto` with a dictionary the lines are still cut at the regular face's widths (no such page
  has bold words today).
- Behind an inside list marker the natives keep the words plain and log it (no corpus page).
- iOS: a paragraph with bold words no longer takes the special path for very tight line heights
  (`tightLines`); no corpus page has both.

## U3 phrase-element-face (commit 53b89ad5)

Wrong: an `<i>` that is a box of its own (floated or positioned) came out upright on both natives.
Changed: new `UAPhraseFace` (twins), called first in `UAElementFontRule.apply`: strong, b are `bolder`; cite, dfn,
em, i, var are italic; the author's own declaration wins. Comment above `testUntabledTagsAreInert` updated; no
pin changed.
Proof: 6 documents have such an element. backface-visibility-hidden-animated-001 and -002: iOS 152 -> 52 pixels
(0.9985 -> 0.9999), Android 154 -> 74; the other four are unchanged. Looked at: 001 on both, slanted as in the
reference. `mac.sh ALL` with the old documents (1435 pages):
only these two pictures change clearly; 16 more differ only faintly (none by more than 48 levels); the same ones appear in the
lists of other lanes that do not touch text. The new line measuring changes nothing where no word is bold.
Now right: css-transforms/backface-visibility-hidden-animated-001 and -002, ios and android.

## Unrun tests

Written and read, not run (rule 20). The one-line change that must make each fail:
- Compose `typography.inline.PhraseStylesTest`: in `PhraseStyles.spans` return null -> "the words of the source"
  and "bolder counts" fail; in `FaceMarks.of` return null -> "the fold measures a bold word as bold" fails.
- Compose `typography.UAPhraseFaceTest`: remove the `UAPhraseFace.apply` line in `UAElementFontRule.apply` -> the
  first two fail.
- SwiftUI `PhraseStylesTests`, `UAPhraseFaceTests`: the same two changes.
- Please also run, because they share the code: Compose `typography.UAElementFontRuleTest`, `typography.inline.*`,
  `typography.wrapping.*`, `core.ir.*`, `SchemaConformanceTest`; SwiftUI `UAElementFontRuleTests`,
  `ConformanceTests`, `InlineSpanRingTests`, `GreedyLineBreakerTests`, `PseudoTextFoldTests`.
The runtime code itself is compiled on both natives (mac.sh, droid.sh).

## Left

- css-text-decor/text-decoration-skip-spaces-001: "but no further" stays upright on all three. The sentence has a
  `<br>`, so its text goes out in pieces (`meta.runs`). It is the only page of this kind. Keeping the `<em>` as a
  child there would be the clean way, but five scanners of the extractor must then agree. Not worth it for one
  passing page.
- css-cascade/all-prop-initial-visited, all-prop-001, all-prop-initial-color on web: Times instead of Inter after
  `all: initial` (audit A3.4). The web runtime does what CSS says; the test page has Inter only as an inherited
  font. This is a matter of the capture page, not of a runtime.
- css-text-decor/text-decoration-propagation-dynamic-001: bold now, the underline is still missing (lane L12).
- css-cascade/scope-visited on the natives: the 1 px strip of link colour (lane L15).
- Fixture baselines: none expected to move (no fixture of ours has these tags outside fixtures/wpt).

STATUS: COMPLETE
