TREE: <scratch>/w60/trees/ios (branch wave60/ios, bccf93102 = campaign/wave60 with wave60/reader, to a582b6e51; 12 commits U40 to U51)

# iOS lane, round nine: the last repairs before the device run

What each unit does stands in its commit message; the rules shared with Android are in SHARED-9.md, "The same on the iPhone (ios lane, 23:35)".

## The check
- mustFix 1 U41, 2 U40, 3 U45 (and U49), 4 and 5 U42, 6 and 8 U43, 7 (a) and (b) U44, 9 U46. Not done: 7 (c), a box with `left` only after a block and words (x8-items 39): it needs the height of the block before it.
- pages.mustFix of check 7 on the iPhone: 2 and 8 U42, 4 U40, 12 U45. 1, 7 and 9 are the reader's and converter's and come with wave60/reader. x8-paint 26 to 29 (`::first-letter`) not looked at.
- The page view (key view) 1 to 3 and shouldKnow: U47. The runtime reads `alt`; the reader does not write it yet (489 pictures in 155 documents, none with alt), so nothing is read out until it does.
- shouldKnow of the check: pixelated backgrounds (U47), `::marker { font-size }` (U50).
- Left by the predecessor: ring numbers U48, paragraphs in columns U45. Found on the way: the second column of cards 4 to 10 px low (U49), overlapped items and faces (U50).

## Pictures (tool: 5 x 5 px tolerance, colour difference above 80)
Final captures: pages <scratch>/w60/ios9/nf/cap, gallery .../gf/cap, extra pages .../ef/cap, scored .../allf/cap.
- 92 pages of the checkers and the 30 pages (documents ios9/docs, base ios9/pb/cap): 13 pictures changed, 33 labelled rows, all better, none worse.
- Gallery (62, same documents folder, base gb/cap): 0 changed.
- 167 extra pages (documents iosp/pg2/stage/docs, base iosp/pg2/cap): 3 changed, all nearer: portfolio-masonry 9868 to 35, r4p-cards 215 to 46, ck-probe 160 to 35.
- 1435 scored documents (documents docs8/corpus/all, base iosp/all8/cap drawn with docs7): 1 changed, css-writing-modes/baseline-with-orthogonal-flow-001, 1221 to 1336 unlike pixels. It is the document's change:
  the sources of before this round draw docs8 pixel by pixel the same. The three words stand on one line now, as in the reference, instead of below each other. No unit has a carrier.
- s7-long: no picture, longer (18470 px) than the renderer's largest one. The log says so at once now.

## Tests
3547 Swift tests, 0 failures, 1 skipped, on the final sources (only one comment changed after that run). spec-cite-validate 15 of 15. No old pin changed.
Seen failing: all row tests against the old sources; of the page view the tests for scrolling, new document, no height, cache limit, missing file, alt, and the mask test with their repair taken out.
NOT seen failing: empty document, document read off the main thread, long picture names, fixed picture, CapturePaintedRows.
Only the tip was built and tested, not each commit.

## Left out
- x8-items 39 (above); paint-081 and paint-085 (the table of the controls is tuned to scored documents); the 1 px of a field or button in a flex row, not traced.
- v8-probe 26: a flex item of content-box with a border is 2 px narrower than Chrome's (80, not 82), as before, not traced.
- Still unlike Chrome, as before: v7-paint 28 (mask of two layers), v8-probe 0 and v7-paint 23 (blend), v7-z 9, 20, 25, v7-words 34.
- ::first-letter, `background` box words and `<picture>`: reader or converter.
STATUS: PARTIAL — mustFix 7 (c), paint-081/085 and the 1 px of a control in a flex row are left; everything else done and proven
