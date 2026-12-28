TREE: <scratch>/w60/trees/ios (branch wave60/ios, from 440d5a3cc to 123c144b3, 27 commits U13 to U39)

# iOS lane, round eight: the property samples

What each unit does stands in its commit message; the rules shared with Android are in SHARED-9.md, "From the iPhone builder".
New logic is in new files; ComponentRenderer and StyleBuilder have call sites. New passes over the tree run in IRComposer.

## Pictures
- Gallery (418 usable samples, final captures <scratch>/w60/iosp/n7/cap, base iosp/b0/cap): 169 cells changed. Three count more unlike pixels than before; looked at enlarged:
  paint-002 (gradient text: the colours are Chrome's now, edges of letters differ), text-059 (the reading stands over its base now, before it was a line of full size below; the line is 1 px low),
  flow-035 (Roman numbers are in the face of the item now, up to 1 px too far left).
- Pages (167 with a picture from Chrome): 3380055 unlike pixels to 2950236. Counted worse: only s6-form (+76), whose field edge is nearer (Chrome 333, was 331, is 332); the page is 16 px higher than Chrome's as before.
  r4p-cards 55894 to 3224 and as high as Chrome's (U39). Eleven more pages have no picture from Chrome (r4-deep*, r4-flex*, t6-*): only t6-p changed, it has its paragraph margins now (U16).
- 1435 scored documents against ios7/all3: 50 differ, 48 of them by this lane. 47 have a marker that is black now and not dark grey (U35); direction-upright-002 has its ruby in the
  horizontal box (56374 to 53914). One pair counts higher: cssom-negative-setter and its -invalid twin (336 to 347, edges of the darker letters). All changed ones were looked at beside Chrome: no marker moved.
- Base check: ios7/all3 was drawn before the predecessor's last commit. The sources of 440d5a3cc drawn again differ from it in four documents by 14 to 63 pixels: first-letter-003,
  block-ellipsis-015.tentative, block-max-height-001 and -001b. The first two are the other two of the 50, so they are not this lane's.

## Tests
3516 Swift tests, 0 failures, 1 skipped (as before). The generated tests on sample rows were seen to fail with the base sources (run once, before the last ones were added); the tests of U38 and U39 with their own repair taken out. Rule tests of new types (MarkerLetters, UAItemMargins, ObjectViewBox, FixedBackground, PresentationForms, ListMarkerPicture) cannot be compiled there.
Old pins changed: PageRowsTests (238), RadialGradientShapeKeyTests (the size word travels with the shape), SizeContainmentTests (the pin "no intrinsic size" is gone).
The two shared files were parsed at each of the first 25 commits; only the tip was built and tested.

## Left out
- effects-053: `lighting-color` in an SVG lighting filter; the edge light is missing.
- Ruby and the height of its line: this runtime always makes the line higher by what the reading needs. Chrome lets it use the room above in some places. Measured (24px Arial, page p11-ruby, height of the box):
  line-height 26 and 28 after a block: 37, 38; 30 to 40 after a block: not higher; first in a flow-root: 30 to 39, 38 to 43; after a plain paragraph: 30 to 37. No rule found that fits all rows.
- paint-085: check box 4 px too near to the button; paint-081: controls 1 px right, 2 px low. The table of the controls is tuned to scored documents.
- Marker of 13px: up to 1 px left of Chrome's, its text box takes whole pixels.
- r4p-cards: the numbers inside the rings stand about 13 px too high (as before, not traced).
- Two layers in `background` with one position: the converter writes one entry, so the second layer takes the place of the first. Both phones follow the wire.
- text-063: the stray letters belong to the neighbour sample. boxes-125: 20 px to the side is the reader's.

## What the device run may show
- The marker colour moves 47 list and counter documents.
- `idealIsOneLine` (U39) and most new passes act in the capture mode only; fixtures outside of it should not move, but the committed baselines were not run here.

STATUS: COMPLETE
