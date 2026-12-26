TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L1-first-fragments

Lane L1 first-fragments, branch wave57/L1-first-fragments on 6f2fd9e8. Six units built, none dropped.
No new wire key. No scoring, threshold, reference or baseline change. No existing test pin was changed.
Follow-up (tests only): first-fragment-checks.test.mjs, 5 tests, one for each check that lets a rewritten page replace the old
extraction (pixel tolerance, list item tolerance, a page that moves, a scrolled page) and one for the space a soft line end
eats. Each of the five switched off fails exactly its own test; the 25 tests of the lane noticed none of them.

How sure each kind of proof is:
- web: measured with webprobe over all 159 tests the lane can touch (run id l1-closing, on the final commits).
- iOS: unit tests, plus pictures drawn off the device by a temporary Catalyst test that copies the composed capture
  canvas (system font instead of Inter, bold and italic do not show). For the open documents its layout matched the
  device pictures. The test is deleted.
- Android: unit tests on the real documents and a scan of the inline fold over the whole open corpus. NO picture was seen.

## U4-web-own-text (425bb6fe)
Wrong: in the composed web capture an element's own text got a block of its own whenever generated text, a <br> or a
display:contents box stood beside it, so one line became two.
Changed: apps/web-harness/src/sdui/bareOwnText.ts `ownTextStaysBare`, `isLineBreak`; call in ComponentRenderer.tsx.
Proof: ComponentRenderer.bareOwnText.test.tsx 7 tests; tests/sdui 205 pass; tsc clean. With the rule removed 3 fail; with
`isLineBreak` answering false 1 fails.
Web, open -> now: scope-pseudo-element .9741 -> .9959, display-contents-before-after-001/002/003 -> .979/.979/.971,
-dynamic-before-after-001 -> 1, -fieldset .9708 -> .9726, -fieldset-002 .9733 -> 1, -inline-001 -> 1, -inline-002 -> .998,
-td-001 .970 -> .979, -whitespace-inside-inline -> .997, counter-order-display-contents .9715 -> .9907,
counter-reset-reversed-pseudo-001/003 -> 1, before-preceding-whitespace-dynamic -> .996.
Still failing, better: display-contents-dynamic-pseudo-insertion-001 .9914 -> .9956, backdrop-filter-inline-positioning
.8814 -> .8952, disclosure-styles +.0001. One passing cell moved down: display-contents-details .9724 -> .9723 (passes).

## U5-web-list-item-text (e8f18003)
Wrong: a display:list-item element drew its text in a block under its marker.
Changed: 'list-item' joins TEXT_SHARES_A_LINE in ComponentRenderer.tsx. Own test, seen failing without it.
Web: change-list-style-position-002 .9981 -> 1, -003 .9941 -> 1.

## U1-em-body-margin (52983295)
Wrong: the runtimes read the body margin as px only; `body { margin-left: 5em }` was 0 and the picture stood 60-80px left.
Changed: converter app/parsing/css/properties/BodyMarginEm.kt `resolve`, called in CssParsing.kt; `fontSizePx` in
BorderWidthContext.kt is now visible to it. BodyMarginEmTest 5 tests; 2 fail with the call removed.
Exactly 3 of the 1435 open documents have such a margin (all three first-letter-exclude-*-marker).

## U2-first-letter (ebff8fea)
Wrong: ::first-letter has no slot on the wire, the extractor dropped it, and the letter was drawn like its text.
Changed: tools/titan/first-fragment-bake.mjs `firstFragmentFixture` (called from extract-fixture.mjs),
first-fragment-page.mjs, first-fragment-letter.mjs. The page is opened in headless Chrome, Chrome says which characters the
letter holds, the letter becomes a span, and the page as it stands then goes through the unchanged extraction. The
rewritten page must be the original picture (6 pixels allowed, corpus needs 5), else the old way. A page that looks the
same without the rule keeps its fixture byte for byte (22 pages).
Natives, twins on both: list-style on an element that is no list item, a bare-number font weight and text-transform:none
do not refuse the inline fold any more; an image behind a letter is a named loss (InertInitialValue, InlineRunFold /
InlineRunFlow, InlineSpanRing). iOS only: RowHostBreaks also folds an inline host whose text stands BEHIND an element
(drawn as a row it said "irst letter should be green F"); Compose already folded it.
Proof: first-fragment-letter.test.mjs 13; 11 single mutations each fail at least one test. FirstFragmentFoldTest (Compose)
5 tests, all 5 fail with the native change removed; FirstFragmentFoldTests (Swift) 6 tests, 5 fail without it. Swift inline /
list / text classes 282 pass; Compose typography and lists packages pass. The native change alone flips NO fold in the
1435 open documents.
Web: all 24 passing letter pages go up, most to 1 (first-letter-digraph .9778 -> 1).

## U3-first-line (b74b341f)
Wrong: the same for ::first-line.
Changed: tools/titan/first-fragment-line.mjs `measureFirstLines`, `holdTransitions`, `writeFirstLines`. The end of the line
becomes a <br>. The values go to the element the text stands in, to the elements of the line, or to one span around it: the
first way that draws the same picture. (Native runtimes draw a leaf whose colour is only inherited in the default ink,
hence "the element the text stands in"; without that PASS stayed black on iOS in display-contents-first-line-001.)
Proof: first-fragment-line.test.mjs 8, 6 mutations each seen failing.
Web F -> P: currentcolor-003, first-line-and-marker .9679 -> 1, first-line-line-height-001 .6812 -> 1.

## U6-inline-list-item (d9ac6220)
Wrong: `inline list-item` is not on the wire. Marker lost, element drawn as a block over its neighbours, 1. 2. for 1. 3.
Changed: tools/titan/first-fragment-marker.mjs `writeInlineItems`. DIFFERENT FROM THE PLAN: no new Display value. On a page
the pass rewrites anyway the marker is written as text; an outside one is an absolute box with a negative margin; the
numbers are written on the <li>. Check: 20 more pixels per item allowed (corpus needs 14; a wrong word is over 100).
Proof: first-fragment-marker.test.mjs 4, 4 mutations each seen failing.
Web F -> P: exclude-block-child-marker .838 -> .9997, exclude-inline-child-marker .7354 -> .9984, exclude-inline-marker
.8317 -> .9992.

## Predictions and how sure they are now
- Web, 6 cells: measured, pass.
- iOS exclude-* (3) and first-line-and-marker: likely. The off-device pictures show the reference's layout.
- Android, the same 4: probable. Fold decisions equal iOS, no picture seen. Least sure: the hanging marker of
  exclude-inline-child-marker / exclude-inline-marker (inline-block, relative, holding an absolute box with a negative
  margin) and exclude-block-child-marker.
- first-letter-digraph iOS (.932, fails now): the right letters are there; may pass, not counted.
- NOT expected to pass on natives: currentcolor-003 (green now, shadows still grey), first-line-line-height-001 (big yellow
  first line now, but the yellow fills the whole line height).

## Pictures of passing cells that are right now (all three platforms unless said)
Green / lime / red first letter: first-letter-004, -005, -and-whitespace, -digraph (web, android), -insert-text-node-dynamic,
-list-item-dynamic-001, -punctuation-and-space, -punctuation-dynamic, -skip-empty-span, -skip-empty-span-nested,
-skip-marker, -with-before-after, -with-quote (the quote marks were missing too), -with-span,
-capitalize-supplementary-char, display-contents-first-letter-001. Invisible letter: -opacity-001, -opacity-float-001.
Capital F: -text-and-display-change. Green PASS: display-contents-first-line-001, display-first-line-002,
display-inline-dynamic-001. Purple first line: block-ellipsis-007, -008. Bold or orange first line:
first-line-inherited-no-transition, -with-transition. Red underlined first line: first-line-insert-text-node-dynamic.
Web only for sure: first-letter-001, -002 (absolute roots, which the off-device picture does not draw).
Better but not right on natives: first-letter-background-image(-dynamic) (lime letter, image lost), block-ellipsis-009
(purple Line 3, but Line 4 is still drawn), text-decoration-color-selection-pseudo-01 (underline now there, but black and a
little too long on iOS).

## Risks
- Look at the native pictures of all 39 changed documents (carriers.json U2 + U3); most of them passed with a wrong picture,
  so a wrong new picture may pass as well.
- first-letter-004 and block-ellipsis-007 are on the must-not-move list and their documents DO change. Web went up; the
  iOS pictures looked right. The other three of that list do not change on natives.
- Extraction opens a browser for about 100 more pages; a page that is still moving when photographed falls back to the old way.
- 47 of the 159 probed tests are not scored in wave57-open, so they are not in carriers.json; some of them are baked too.
- Other lanes that change InlineRunFold / InlineRunFlow / InlineSpanRing may conflict in those files (small hunks).
- counter-style-bake.test.mjs T7 depends on git-ignored fixtures and on the folder it is started from. In this tree, from the
  repo root, it still fails (ENOENT): a web probe left part of fixtures/wpt/css-counter-styles there. From tools/titan, or
  without that folder, it skips (36 pass, 1 skipped), which is not a pass. With the whole section extracted all 42 pass (joined branch).

## For the next wave
- The static extractor reads style attributes raw: `&quot;` inside url() is not decoded. The bake writes single quotes.
- Native: a leaf whose colour is only inherited is drawn in the default ink (`colorIsInheritedOnly`).
- Native: background images inside a folded line; background height of an inline box with a large line-height.
- `inline list-item` on a page without ::first-letter / ::first-line is still not on the wire.
- Bailed with the reason in the log: 8 pages whose picture differs, one with two first-line hosts, one letter mismatch;
  3 text-transform-shaping pages belong to the bidi pass. None of them is scored in wave57-open as changed.

STATUS: COMPLETE
