TREE: w60/trees/reader (branch wave60/reader, nine commits on campaign/wave60 33a1f7613)

Documents: w60/docs7 (pages, pages5, gallery, corpus; extra/ holds the 19 other extra pages). Compared with docs6: 4 of 1435 scored documents (made again with the last commit), 1 of 30 pages (settings-screen, order of properties only), 0 of 5 in pages5, 1 of 62 gallery pages. Every web picture was drawn again: 1435 scored ones with the old driver and docs6 against the new driver and the new documents (drawn from an earlier state of this lane, whose documents differ from the final ones in one unused value of text-decoration-color), 15 changed, all 15 nearer to Chrome, 0 worse. The 30 pages are 0.0 % unlike Chrome; before, 25 of them were further off. Most of the extra pages 0.0 to 0.9 %, soup pages 5.2 % (h6, 18 px too high) and 3.7 % (h7, 3 px too short), both with all their content. 53 of 62 gallery pages 0.0 %, the rest 0.1 to 3.2 %.

## web pages: each on a whole pixel (carriers: 15 scored pictures, see carriers.json)
- Wrong: the pages that "look right" and score 0.87 to 0.94 (s6-form, s6-table, s6-para, s6-cards and eleven of the 30) had nothing wrong in them. The capture page stacks one canvas per test, and a canvas of 1831.75 px put the next one between two pixels: Chrome drew its rows one pixel up or down. The score of a page hung on which pages stood above it.
- Also: the window was 390 x 844 and the reference's is 358 x 568, so 100vh was 844 px (h7-page and r4p-framework: 876 px high instead of 600 and 699). Not a body padding counted twice.
- Now: capture-canvas-place.mjs moves each composed canvas to the next whole pixel and gives composed runs the reference's window. The per-component run is untouched (baselines). No reference, score or threshold changed.
- Scored: 14 counter-styles pictures and direction-upright-002. Ten of them now equal the reference pixel for pixel.
- Pin changed: capture-isolated, the window of an isolated page. r5-drop was right already.
- The web score of a page before this commit cannot be compared with one after it.

## stray </p> (wire: discard-multicol-003), mustFix 3
- walkChildren ended the list at </p> and </br>. Both make an element now, as in the browser. discard-multicol-003 has the browser's empty paragraph; same web picture. Pins changed: unclosed-tags, three assertions that wanted the walk to stop there.

## broken HTML (no scored document changes)
- browser-tree.mjs: the hidden browser parses the source with scripts off (DOMParser, 26 ms a page) and elements, attributes and texts are compared with the reader's. Where they differ the page is read from the browser's own tree, by every pass (read-source.mjs). Where they agree the source stays.
- 4 of 1435 scored pages differ (discard-multicol-003, text-decoration-propagation-shadow, appearance-progress-bar-002, nth-child-of-in-ancestor), and only the first changes its document. h6-soup, h7-soup: all content is there now.
- Pages left out: not .html, framesets, declarative shadow roots, and a page whose written-out tree still differs (a warning says so).
- gallery-30-with: a NUL character in an attribute becomes U+FFFD, as in Chrome.

## rem, mustFix 6 (no scored page uses rem)
- Written out in px where the root is not 16px: sheets, style attributes, calc(), custom properties. Media conditions stay at 16px. A root size of calc(), vw or var() is asked of the browser. No new wire key.
- Shown by it: an em or % font size on an element right under the body counted from 16px, whatever the body says (body 14px, 1.2em gave 19.2px instead of 16.8). It is written in px now.
- Not done: a root size inside a media query that is chosen at run time; the reader's own window decides.

## capitals (no scored document changes)
- COLOR:#c0c, 4PX, RED. Strings, addresses, --names, names an author gives, hex colours stay. LinkText, currentColor, translateX keep that spelling, because the reader and the runtimes know them by it.

## empty element (wire: dir-selector-change-001, -003, -004, order of the properties only)
- The 100 x 100 box for an empty element without a rule is kept only for the element that is alone on its page. A page whose content sits in one <div> had one for each. Pins changed: A-RC1 part 2 and the last assertion of wave52-L5 F-E.

## form widgets
- Text beside a <select>, <input>, <button>, <textarea> or a label with one, directly in the body, is one line with it. It was lost on every page with a lang attribute: loose text has none of its own, and the lines were joined only between members of one language. That also joins `text <b>bold</b>` there.

## edge spaces (found on the soup pages, no scored document changes)
- `<strong>Note: </strong>text` was "Note:text" and `see<a> link </a>here` "seelinkhere" on all three platforms, on sound pages too, when the element has a rule of its own. The space now stands between the two pieces. An underline ends one space early.

## drop caps
- The blog page lost its drop cap now and then: the photograph that proves the rewritten page was now and then two pixels off in height for an instant. It is taken again before the page is given up. 3 of 12 runs met it before, 0 of 14 after. No unit test of its own. No scored document changes.

## Proof that the tests see it
Seen failing with the repair taken out: unclosed-tags (3, one on discard-multicol-003), browser-tree (on nth-child-of-in-ancestor), root-rem (2), declaration-case (2), body-runs (1), capture-canvas-place (1), edge-spaces (2), live-pass-scope (it caught translateX written small by the capitals unit; repaired). rem, capitals, widgets and edge spaces have no scored page that needs them, so those tests use small pages.

## Not done, for the next wave
- iPhone and Android: `<p>` in a flex column loses the browser's paragraph margins (t6-p). Runtime, not document.
- h6-trans, h6-quirks: pictures in table cells have room below them in almost-standards mode; quirks sizes. Drawn 14 % off on web, as before.
- h6-soup: text after a block inside an unclosed <b> begins a new line.
- Reference side: the 16 px frame is white in the reference of a page with a coloured root and coloured on web (curriculum-vitae 0.937, r4p-tables 0.923). The page itself is equal.
- `-webkit-font-smoothing` has no effect on web, r5p-* pages are 0.3 to 0.9 % off by the edges of letters.
- Phones: only t6-p, t6-case, t6-sp, h7-rem and h7-soup were drawn on the Mac build of the iPhone runtime and on Android (all content there, one line where Chrome has one). The 30 pages and the scored documents were not drawn on phones by this lane: no runtime file changed, and the documents are the same but for those named.
- Tests at the end: tooling 3623, 3572 pass, 0 fail, 51 skipped; web test suite 380 pass; citations pass. No converter file changed.
- The tooling suite fails its local golden tests as long as a tree holds run folders under tools/titan/runs; they pass or skip once these are gone.

STATUS: COMPLETE
