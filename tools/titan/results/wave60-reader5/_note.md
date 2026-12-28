TREE: w60/trees/reader (branch wave60/reader, twelve commits on campaign/wave60 7ce33ee08)

Documents: w60/docs6 (pages, gallery, corpus as in docs5; pages5 holds the five new pages). Compared with docs5: 0 of 1435 scored documents, 0 of 30 pages, 1 of 62 gallery pages changed (gallery-26-bare: its table has no <tbody>, so the right-to-left pass now runs there as on gallery-26-with; web 0.0 % before and after, both phones differ by 2 px in one word, a word is placed where Chrome's letters put it).

## linked sheets (9c646b862)
- Wrong: url(img.png) in css/site.css was looked for beside the page. Hero pictures and icons of a page with its CSS in a folder were lost. Now rewritten as those of an imported sheet were.
- Same directory: nothing changes, so no scored document does.

## first letters (7f0bd8a8d), check 5 mustFix 6
- Wrong: Chrome hides the rules of a linked sheet of a file page, so ::first-letter and ::first-line were not found. The sheet is opened as a <style> first (openLinkedSheets, as the other pass does).
- One paragraph from right to left refused the whole page. Now only that one is left out, and the pass for turned text gives its first letter and line their own style (bidi-first-fragments.mjs).
- Pin changed: first-fragment-checks "an Arabic word elsewhere": its third assertion wanted the page refused.

## tables without tbody (f7d8090c1), mustFix 13
- The walkers in the page see through a <tbody>, <tr> or <colgroup> that the parser put in (window.__kidsOf), so the lists agree and turned words and anchored boxes are placed.
- Beyond the order: rules are matched as if it stood there (implied-tbody.mjs). `tbody tr:nth-child(even)` striped nothing, a header row was counted with the rows, and `table > tr` matched. The places for container rules, container units and anchored boxes count it too. XHTML pages have none.
- Not done: a <td> directly in a <table> gets a <tbody> for rules, not a <tr>.

## scripted pages (66ef5e9ce, 80d562d3b), shown by the help centre and the blog
- A plain <span> in a flex container was not counted, so each later child got the values of its neighbour (a question drawn in the blue of the "+").
- Chrome's computed height of a table counts its caption; written back, the rows grew.

## textarea (694bdf1ca), mustFix 9 closed
- Checked all shapes of the finding: tags in the attribute of a <span> and a <div>, `<img alt="a > b">`, tags as text of a textarea. The attributes were right since the last round, the textarea is now. Its probe page 0.4 % on web (edges).

## inherit, unset, initial (45755f0d6)
- Kept by the converter on small, sub, sup, code, kbd, i, em, th and the rest of HTML 15.3; web hands them on for text-align, text-transform, font-style, font-weight. `font-size: inherit` on code, kbd, samp, pre is still dropped: the sheet gives these no size, and with it Android lost the fit of the letters (docs-getting-started).
- The reader writes weight and slant out (the wire has no inherit for them), and an element right under the body gets the body's value for color or font: inherit.
- `* { font: inherit }` or `* { font-weight: initial }` reaches a <b> or <i> folded into a line.

## escapes in names (ca39f6d86), abbreviations (9b883b0a8)
- grid-area: \61, font-family: \5FAE\8F6F. What would not be part of a name without its backslash keeps it.
- <abbr title> has its dotted line on all three.

## web runtime (43683d72b, 43a285aba, aad1e08d2)
- Floats with a width in percent are not packed. One scored document has such a float: clear-on-child-with-margins-2, web 1 (PASS).
- li::marker colour and font (MarkerRule.ts). Two widgets without a space between them have no gap on the composed canvas; no scored document has such a pair.
- Pin changed: interInlineWs "leaves the wave-20 widget rule unconditional" moved to the per-component capture, where it still holds.

## closed without a change
- cqmax without a sized container: document and web picture equal to Chrome.
- A link with a strong in a right-to-left paragraph: colours right in the document and on web, underlined or not. The pass for turned text still leaves a paragraph alone when its link is underlined.
- <i> in a <pre> and in a sentence: not dropped. It is in meta.textStyles of the text it was folded into, by design; the phones read it there.

## proof
- Seen failing without the change: every new test. Tooling 3601 (3550 pass, 51 skipped, 0 fail; spec citations among them), converter all, web 1560, web harness 380, both typecheck.
- Web: 30 pages, 62 gallery pages, 5 new pages, 11 probe pages; the 30 pages show the same share of unlike pixels as in the last round, none worse. New pages 0.4 to 2.4 %.
- Phones: the five pages once on each: w60/reader5-pages/LIST.txt, pictures/. Drawn with this tree, not with the other lanes' round six.
- The shared Mac build folder held a test file of another lane (PageViewReplayTests.swift) that this tree cannot compile; I built in a copy of the folder. Whoever owns it should take it out.

## for the next wave
- Phones, by weight: positioned boxes in document order (text under the shade of a hero picture); place-items in an inline grid; text-align in a box with min-width (iPhone); floats in percent (Android); li::marker colour.
STATUS: COMPLETE
