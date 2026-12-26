TREE: $LAB/trees/L17-extract-dom

# Lane L17-extract-dom: what the static reader and the live pass did not know

Twelve units, one commit each on wave58/L17-extract-dom (base fcdb0e87). Extractor only: tools/titan. No runtime, converter,
schema, scoring or reference change, no new wire key.

HOW IT WAS CHECKED
- Tests: every unit has a test on corpus source or corpus numbers; U1 to U10 were SEEN failing with only that unit's lines removed (a script put the
  file back hunk by hunk). U11, U12 and dropFinalBreaks: failing with the function returning at once.. All tools/titan tests that touch no queue or git tool: 2689 tests, 0 fail, 60 skipped.
  Not run: land-units, build-queue, ab-arms, gate-driver, own-gradle, wave-workflow, web-probe, lane-tree (they wait for the shared queues).
- Blast radius: all 1435 tests of wave57-final extracted twice (base and lane, with POST_LOAD_EXTRACT, BIDI_BAKE, VT_BAKE).
  36 documents change, no others; they are carriers.json. No test fails to extract any more (before: 1).
- Web pictures: NOT the official probe (stopped after 30 minutes in the queue). The lane's documents were converted with the
  tree's compiled converter and drawn by the lane's own hidden vite + capture-screenshots.mjs (WPT_MODE, WPT_COMPOSED).
  Four untouched css-lists documents came out byte-identical to wave57-final. Numbers are pixels unlike the reference;
  the same pictures were also scored with inject-wpt-block.mjs diffComposedVsRef (its default rules, no <meta fuzzy>): 37 of 38 pass on web, most at 1;
  36 of 38 on iOS (misses: overlay-transition-backdrop, L18's; anchor-position-grid-001 on iOS, 0.9331 before and after).
- iOS pictures: mac.sh with the kept build of the base runtime (this lane changes no Swift). 19 pictures better, 19 the same, 0 worse.
- Android pictures: droid.sh on the private emulator with the lab tree's app (its compose and harness sources are byte-identical to this
  tree's, so nothing was built). 18 pictures better, 19 the same, 1 with more unlike pixels: display-contents-text-inherit-002, see U8.
  Scored the same way: 37 of 38 pass (miss: overlay-transition-backdrop).
- Sheets looked at: all changed pictures on web, every changed shape on iOS and Android (reference | before | after).

## U1-table-scope (A11.4)
Wrong: an omitted end tag (`<td>`, `<tr>`, …) was searched without looking at inner tables, so the live, serialized page of
css-tables/absolute-tables-006 lost its nesting. Changed: extract-fixture.mjs IMPLIED_CLOSE_SCOPE / TABLE_PART_SCOPE.
web 10000 -> 0, iOS 10382 -> 382, Android 10553 -> 553 (text antialiasing). Was not scored; is delivered now.

## U2-attribute-selectors (A15.8)
Wrong: a rule with `[attr]` was dropped by the static matcher. Changed: new selector-attributes.mjs; parseCompound, compoundMatches,
splitCompounds, splitSelectorChain. Such sheets still count as unsupported, so they still ask the live page.
input-range-zero-inline-size web 318 -> 0 (two blue sliders gone). The nth-child-of-attr pages and caret-color-visited: same pictures.
The two overlay-transition-backdrop pages change on the wire only (hidden box instead of a transparent 100 x 100 one); they belong to L18.
Pin changed: extract-fixture.test.mjs "A-RC1 :not() — an UNSUPPORTED inner selector" used `[hidden]` as its unsupported example; now `[hidden=1]`.

## U3-nested-rules (A1.24)
Wrong: a rule inside a rule was lost. Changed: new nested-rules.mjs; parseCss scanNested. A parent selector that text cannot stand for is refused.
anchor-fixed-pos-descendant web 200 -> 0. iOS and Android 210 -> 210: the wire has the ::before, the native runtimes do not draw it.

## U4-constant-keyframes (A3.8, A3.9)
Wrong: an animation whose keyframes all say the same was not sampled, and `revert-layer` in a keyframe was not read.
Changed: new settled-constant.mjs; sampleKeyframesAnimation, bakeSampledAnimation. Important declarations stay above (css-cascade-5 §6.1).
important-prop web 3976 -> 199, iOS 4457 -> 673 (red frame and FAIL gone); revert-layer-010 web 5199 -> 199, iOS 5673 -> 673. Android 4590 -> 836 and 5836 -> 836.
The 199 px left are the bold "no red" of the shared sentence.

## U5-anchor-painted-places (A1.21)
Wrong: one box whose resolved inset is not its painted place made the live pass drop the whole page. Changed: new anchor-painted-places.mjs;
two call sites in post-load-extract.mjs and one in mergePostLoadIntoFixture. The painted place is written as px and the alignment removed.
Plain aligned boxes (`inset: 0; justify-self: end`) of such a page too, only where they differ.
anchor-center-overflow-005 web 22200 -> 0, iOS 23850 -> 0, Android 23075 -> 0; anchor-center-safe-rtl web 4931 -> 49, iOS 5194 -> 659, Android 5000 -> 993 (text antialiasing).

## U6-body-gone (A10.21)
Wrong: first-letter-of-html-root-refcrash removes its body, the live pass appended to a missing head and the test had no fixture.
Changed: postLoadAugmentOnce puts an empty head and body back and re-reads the structure. "PASS" is drawn: web 241 -> 0, iOS 234 -> 5, Android 234 -> 96.
Test post-load-body-gone.test.mjs needs Chromium and the corpus, else it is skipped.

## U7-br-line-box (A1.20, A5.3, A9.3)
Wrong: the `clear` attribute of `<br>` was not a clear declaration; the second of two clearing breaks had no line; an empty line ignored
an inherited line-height and could be cut by columns. Changed: new br-line-box.mjs; the br branch of buildNode.
flex-abspos-staticpos-fallback-justify-content-001 web and iOS 624 -> 0, Android 744 -> 192 (the row is right, the squares of the middle boxes stand at the end: a native
static-position fault that was there before); baseline-007 web 2650 -> 0, iOS 3017 -> 1667, Android 3136 -> 1786 (still wrong:
the native baseline of a multicol box in a flex row). baseline-001…006, anchor-position-grid-001, block-in-inline-000: pictures unchanged.
Pin changed: extract-fixture-br-line-context.test.mjs "U3b negative" said an inherited line height counts as 20px. That was the defect.

## U8-pre-line (A5.9)
Wrong: `pre-line` was treated like `normal`. Changed: new white-space-modes.mjs; scanOwnText, buildRunProto, walker.
display-contents-text-inherit-002 web 385 -> 0, iOS 967 -> 656 (two lines, rest is antialiasing).
Android first came out 10 px too high: Compose counted the break at the end of the block as a third line. That last break opens no line in CSS, so
dropFinalBreaks takes it off. After it: web 0 and iOS 656 again. NOT SEEN on Android: the redraw at 03:4x
failed because the emulator's app folder refused `rm` (Permission denied; other lanes will meet that too). Expected there: the two lines 10 px lower,
at their right place, because the text is now two lines of 20 px in a 40 px box. LOOK AT THIS PICTURE FIRST in the closing run.

## U9-header-cell (A16.6)
Wrong: `<th>` was not bold and centred on the natives. Changed: new ua-header-cell.mjs. nth-child-of-attr-largedom iOS 7375 -> 7253, Android 8164 -> 8057, seen in the picture.

## U10-empty-p (A13.16)
Wrong: an empty `<p>` became a 100 x 100 placeholder. Changed: one condition in buildNode.
css-transforms-3d-on-anonymous-block-001 web 684 -> 0, iOS 1337 -> 1021, Android 1404 -> 1147: the remaining line is at its right place, the first "Test" is still missing
there (A13.17, a native fault: a transform on an inline box). change-list-style-type-002: only the order of declarations on the wire.

## U11-clearing-break (A1.20, native half)
Wrong: the natives read `clear` from blocks only, so `<br clear>` alone would move the orange line to another wrong place (backlog, multicol float
residuals 3a). Changed: new clearing-break.mjs, called after the line joins. Where the part pushed down cannot be seen, the `clear` moves to the box that shows it.
floats-clear-multicol-000/001 web 510 -> 0, balancing-000/001 970 -> 0; iOS 1594 -> 994 and 1885 -> 825, Android 1893 -> 1293 and 2224 -> 1164, the line is in the third column.
General clearance of a line inside a box with a background stays open for the natives; the unit leaves those breaks alone.

## U12-float-rows (found while looking at U5)
Wrong: all three runtimes lay floats in one row whatever the width (FloatRowPacking), so anchor-center-overflow-001…004 stayed wrong after U5.
Changed: new settled-float-rows.mjs. A live-read block of equal left floats that needs more than one row gets them as boxes at their places.
Census: only these four documents have the shape. With U5: web 25134 / 27510 / 18090 / 35508 -> 0, iOS 25044 / 25356 / 25734 / 32874 -> 0, Android 25806 / 26010 / 24966 / 33642 -> 0.

## Cells
Now delivered, were not scored, should pass: anchor-center-overflow-001…005, anchor-center-safe-rtl, absolute-tables-006, first-letter-of-html-root-refcrash.
Passed with a wrong picture, right now: see the units.

## Merging with other lanes
- L18 also handles displaced anchored boxes (scroll-bake.mjs) and edits the same lines of postLoadAugmentOnce. Two conflicts: the import block
  (keep both) and the `if (anchorGap …)` block. Keep L18's block with its test written `(anchorGap && !placeAnchoredBoxes(snap2.records))` instead of
  `anchorGap`; the `bodyGone` line stays behind it. If L18's version is preferred, U5 can be left out alone; U12 is still needed and is independent.
- L16: one conflict in the import block of post-load-extract.mjs, keep both.
- extract-fixture.mjs merged cleanly with L16, L18 and L30 at 02:47.

## Not built
- A1.22 (popover page) and the overlay pages: top layer, L18 builds them (top-layer-bake.mjs).
- A3.11 (space beside a sized generated box): done by L9 in its U3, together with the native box it needs.

## Risks
- display-contents-text-inherit-002 on Android was drawn before the last fix of U8 only (0.9858, passes, 10 px too high; 0.9881 before the lane).
- U5 and U12 put 24 cells into the scored set that were outside it.
- U2 lets rules match that were dropped before. Over the corpus only the listed pages change.

## Next wave
- Native: ::before of a fixed box in a textarea page (anchor-fixed-pos-descendant); baseline of a multicol box in a flex row (baseline-007).
- Native: the transform of an inline box (A13.17); line clearance inside a painted box (U11 leaves it); static position of an absolute child in a
  centred flex box on Android (flex-abspos-staticpos-fallback-justify-content-001).
- No fixture baseline under tools/visual/baseline is affected: the fixtures are not extracted from HTML.

STATUS: PARTIAL — one Android picture (display-contents-text-inherit-002) to look at after U8's last fix; A1.22 is with L18, A3.11 with L9
