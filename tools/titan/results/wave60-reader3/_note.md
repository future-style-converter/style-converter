TREE: <scratch>/w60/trees/reader

# Lane reader, round four (faults of check3-reader-android.json)

Branch wave60/reader on 3cda0497b. One commit per unit. Every unit has a test that was seen failing with the old source file put back (reader/without.sh).

| unit | what was wrong | what changed | proof |
|---|---|---|---|
| R1-noscript | the reader emptied noscript and template, the passes that read the live page did not, so the two lists of elements differed and the passes gave up | post-load-extract.mjs:staticPathsForHtml calls emptyUnshown | unshown-content.test.mjs, fl-noscript, fl-template, ck-nos |
| R2-one-word | one Arabic or Hebrew word anywhere refused ::first-letter and ::first-line for the page | first-fragment-bake.mjs:inPageTurnedFragment refuses only when the letter or line itself is turned; bidi-bake.mjs:bidiBakeFixture takes the rewritten page | first-fragment-checks.test.mjs; cv-cq 23 to 29 now equal Chrome |
| R3-phrases | a text with meta.runs did not say which words are bold | phrase-pieces.mjs (new) notes the phrase beside its piece; the last step makes it the <strong>, <b>, <em>, <i> or <code> of the page. No new wire key | phrase-pieces.test.mjs; library-hebrew contact box and ck-lines 0 to 4 drawn on web, Mac and Android |
| R4-shorthands | text-decoration, list-style and font did not undo earlier longhands | ShorthandReset.kt; list-style writes the initial value because its longhands are inherited; font-shorthand-reset.mjs for font-variant | Wave60ShorthandResetTest.kt, cv-short 21, 22, cv-font 11 |
| R5-wbr | wbr was an element and cut the paragraph | word-breaks.mjs (new): a zero-width space in the text | word-breaks.test.mjs, rd-more 0 to 3 |
| R6-tags | tags inside script, style, textarea or attribute text were read as tags; hidden=until-found was shown | unshown-content.mjs reads tags as a browser does; hiddenUntilFound | cv-hidden 18, cv-script 0 |
| R7-centre | a flex centre centred its items; a reset table was not centred; a kept margin was lost | legacy-centre.mjs, presentational-hints.mjs:legacySide | cv-centre 5, 13, 17. The old expectation "margins of its own are left alone" (margin:0 7px) was wrong and is changed |
| R8-anchored | an anchored box went out with px sizes nobody wrote | anchored-boxes.mjs asks whether the box is as large as its content | anchored-boxes.test.mjs |
| R9-container-units | cqw and its kin went out as written | container-units.mjs (new), Chrome's px for each element and its generated boxes | cv-cq 11, rd-more cq rows |
| R10-right-to-left | the bidi pass wrote direction: ltr and turned margin-inline-start round; corner radii were not ordered by strength | flow-side-names.mjs (new), cascade-order.mjs | cv-flow 5, 17 |
| R11-small-gaps | a script or style inside a sentence cost its spaces; an open dialog filled the line | extract-fixture.mjs:scanOwnText, presentational-hints.mjs. An old test that recorded the lost order as expected is replaced | cv-script 1, cv-hidden 5 |
| R11-drop-cap-pages | on a page with a drop cap the places were counted in the authored page, svg and math had lost their names, a weaker rule's picture came back; data scripts counted as scripts; a gradient in a display:none tree was drawn | chrome-page.mjs, post-load-extract.mjs, live-pass-scope.mjs, inline-svg-picture.mjs | page-of-a-drop-cap.test.mjs (new), cv-cq 7, 30 to 32, cv-svg 10, 11 |
| R11-linked-sheets | anchors plus a linked style sheet: Chrome refused the rules and the page could not be read at all; an anchored box on a page with ::first-line stood in the corner | chrome-page.mjs:openLinkedSheets, post-load-extract.mjs | page-of-a-drop-cap.test.mjs, cv-cq 16 |

## Proof
- The check's pages drawn on web again (49 pages, row by row against Chrome; "before" is the check's own pictures, evidence/ck3a to c): 24 rows better, 1 row counts more pixels (ck-nos2 5: 487 to 637, because "ab" is one word now and the text of <object> under it became visible), all other rows as before. Row counts: w60/reader/rows0.txt (before) and rows5.txt (after).
- 46 rows of my own (rd-more, rd-turned, rd-caps, rd-script): all equal to Chrome but rd-more 4, rd-turned 1, and two of fewer than 41 pixels (kerning at a wbr, an initial letter).
- The 30 pages: 1 document changed against docs3 (library-hebrew, R3-phrases: the bold labels of the contact box; web 0.9862 to 0.9944 against Chrome, page drawn alone, looked at). The 62 gallery documents: none changed.
- All 1435 scored documents: 1 changed (css-overflow/line-clamp/block-ellipsis-015.tentative, R5-wbr). Web SSIM 1 (0.9796 in wave59-final); iPhone and Android pictures the same with the old and the new document.
- New documents: w60/docs4/{pages,gallery,corpus}, corpus/changed.txt and corpus/changed-reasons.txt.
- Tests: tools/titan 2989 (2940 pass, 0 fail, 49 skipped), tools/visual 572 (569 pass, 0 fail, 3 skipped), converter 671 pass. No runtime file was touched, so no runtime test was run.

## Pictures looked at
rd-more, rd-turned, ck-lines, library-hebrew beside Chrome on web, Mac (SwiftUI) and Android; the row sheets of cv-misc, cv-short, cv-hidden, cv-cq, cv-svg, ck-nos2.

## Not solved
- wbr inside white-space: nowrap: Chrome breaks there, the zero-width space does not (rd-more 4).
- a link with dir=ltr followed by a Latin word in a right-to-left line: the two change places, because the reader does not send unicode-bidi: isolate (rd-turned 1; a decision of wave 15 written in extract-fixture.mjs).
- a page with one underlined link inside a turned paragraph still gets no word-by-word placing (old refusal of bidi-bake).
- a closed dialog that an author rule shows is still as wide as the line (cv-hidden 4). ck-nos2 5: the text of <object> stands on its own line, as before.
- initial-letter next to other drop caps: the whole page keeps its old way (cv-misc 13).
- font: caption, white-space-collapse: preserve-breaks, positionLength without schema text: not touched.

## For the next wave
- iPhone: a text with a zero-width space in a box of fixed width is measured one line high and cut at the top (rd-more 1; new with R5, before that the paragraph was cut in pieces); font-size: clamp(8px, 20px, 30px) is drawn at the inherited size (rd-more 14); a flow-named corner in a right-to-left box is on the wrong side (rd-turned 6); margin-inline: auto 20px in a right-to-left box stands at the right (rd-turned 7).
- Android: a table with margin auto stays at the left (rd-more 12, 13); margin-inline: auto 20px loses the 20px (rd-turned 7).
- The reader puts the rules of linked sheets behind those of the <style> elements whatever their order in the page (extractFixture). A page with <link> first and an overriding <style> after it is then read wrongly at equal strength. Not measured.

## Risks
- Chrome is asked for one more thing on pages with container units; the size of an anchored box is measured by changing its style for a moment and putting it back.
STATUS: COMPLETE
