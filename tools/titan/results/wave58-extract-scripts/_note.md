TREE: $LAB/trees/L18-extract-scripts

Lane L18-extract-scripts, wave 58. Branch `wave58/L18-extract-scripts`, one commit per unit, only `tools/titan`.
All eleven audit findings, 58.19 (scrolled boxes) and "Page after a view transition" of 58.37 are built. U8 is extra.

How it was measured
- Documents: the 337 tests that go through the post-load pass were extracted with the base code and with the final
  code; 91 documents differ, 0 extractions failed. Per unit: the same 91 extracted after each commit's code, compared with the step
  before (that is `carriers.json`; a platform lists a test when its picture changed, when it was not
  seen, or when the test becomes scored).
- "Seen failing": every unit's test file was run with the code of the unit before it and failed, then with the unit's.
- Pictures: web = webprobe.sh, iOS = mac.sh. "px" = pixels unlike the reference, before -> after.
- Web: all 91 changed tests pass (83 in one probe, then 28 with the final code of U7 and U8); 44 of them are not scored today,
  1 fails today.
- iOS: 91 drawn. Every newly delivered page scores 0.98 or more, except the six round ones named under U7.
- Android: all 91 were drawn on the lab emulator (app built from this tree, final documents). 58 pictures changed, 54 of them for the better;
  what is still wrong there is in the Corrections. 81 of 91 score as a pass.
- Tests in the tree: the nine files that touch these passes and need `apps/` or `results/`: 626 pass, 0 fail, 13 skipped.
  The 70 test files that name one of the changed modules ran in a copy: no failure but those that need files the copy lacks.

Most cells below are NOT SCORED today (excluded because the script's result was not delivered). They become scored, so
a wrong native picture would now count.

## U1-live-declarations (A12.2, A13.1, A6.9)
- Wrong: the live page was read for a fixed list of computed properties. text-decoration and the gap rules are not in it, so they
  kept the value from before the script (red underline, no gap rules).
- Changed: new `post-load-live-bags.mjs: adoptLiveBags`; `post-load-extract.mjs: rePseudoFromLivePage` now also runs for pages with
  a script and no pseudo rule.
- Test: `post-load-live-bags.test.mjs`, 7 tests, 5 seen failing.
- Pictures now right (all pass today): text-decoration-color-recalc, -color-recalc-002, -line-recalc, -style-recalc (web 1085, 322,
  2170, 395 -> 0 px), flex-gap-decorations-023 (web 2595 -> 0, iOS 3649 -> 427).
- Should pass: filter-effects/backdrop-filter-corner-shape-change web (0.8454 -> 1.0000). iOS gets the document but has no corner-shape.
- 21 more documents only change the order of keys or gain a value that is already the default; pictures unchanged on web and iOS.

## U2-obeyed-insets (A15.1)
- Wrong: with both insets and a size the overlay always dropped `right` and `bottom`; rtl and vertical-rl pages obey the other one.
- Changed: new `used-inset-side.mjs: obeyedInsets`, fed by the place the walker measured.
- Test: `used-inset-side.test.mjs`, 5 tests, 3 seen failing.
- Pictures now right: dynamic-offset-rtl-002, -vrl-002, -vrl-rtl-002 (200 -> 0 px on web and iOS).

## U3-bare-button (A6.10)
- Wrong: the browser's own 2px outset border of a plain button was written as if the author had set it.
- Changed: new `bare-button-bake.mjs`, called next to the rule for plain text fields.
- Test: `bare-button-bake.test.mjs`, 2 tests, 1 seen failing. Picture: flex-gap-decorations-023.

## U4-selection-ink (A12.11)
- Wrong: a page that selects its text by script was drawn unselected.
- Changed: new `selection-ink-bake.mjs`, called by `first-fragment-bake.mjs`. Only text selected as a whole, only a colour; else refused.
- Test: `selection-ink-bake.test.mjs`, seen failing. Picture: text-decoration-color-selection-pseudo-01 (web 1625 -> 0, iOS 1811 -> 971).

## U5-over-page (A15.2, 58.37 "Page after a view transition")
- Wrong: when the root is not captured the settled page was thrown away or baked before the hover happened.
- Changed: new `vt-over-page.mjs: deliverOverPage` (the page stays, the snapshots are boxes over it), new `pointer-actions-shim.mjs`
  (moves the real pointer for `test_driver.Actions`), call in `view-transition-bake.mjs`.
- Test: `vt-over-page.test.mjs`, 4 tests, 2 seen failing. Old pin updated: `vt-in-place-ring.test.mjs`, the reason text of
  inline-child-with-overflow-shadow (it said the page was not delivered).
- Pictures now right: hit-test-unpainted-element (yellow -> green) and hit-test-unrelated-element (red -> green), 10000 -> 0 px on web and
  iOS; inline-child-with-overflow-shadow (iOS 886 -> 0).

## U6-leading-overflow (A14.10)
- Wrong: ink above or left of a captured box lay outside the picture the bake looked at.
- Changed: new `vt-leading-overflow.mjs`; `view-transition-bake.mjs` takes one more shot and uses the in-place pass.
- Test: `vt-leading-overflow.test.mjs`, 2 tests, 1 seen failing.
- Picture now right: capture-with-offscreen-child-translated (2500 -> 0 px on web and iOS).

## U7-scrolled-boxes (58.19)
- Wrong: a page with a scrolled box was refused and shipped as written, before its script.
- Changed: new `scroll-bake.mjs`, `scroll-bake-page.mjs` (content moved by the offset in the live page; anchored boxes, floats in rows,
  columns and `background-attachment: local` get plain places; accepted only when the page's picture stays the same),
  `live-style-urls.mjs` (picture addresses in the live page), `gradient-shorthand-keep.mjs: keepsPicture`.
- Test: `scroll-bake.test.mjs`, 11 tests, 10 seen failing, `live-style-urls.test.mjs`. Old pin removed: `post-load-extract.test.mjs`
  "proving: containing-block-change-scrollframe stays static".
- Should pass, web and iOS: the 34 tests listed as not scored in `carriers.json` (clear-on-parent-and-child, anchor-center-overflow-001..004,
  anchor-center-scroll-001..003, anchor-scope-scroll, anchor-scroll-chained-*, attachment-local-*, attachment-scroll-positioning-1,
  column-style-change-triggers-relayout, containing-block-change-scrollframe, position-fixed-scroll-nested-fixed).
- NEW FAILING CELLS on iOS: attachment-local-clipping-color-4, -5, -6 and -image-4, -5, -6 score 0.81 to 0.84. The document is right (web
  0.9999); iOS draws a round `double` border square. They are not scored today.
- attachment-local-positioning-3 and -4 iOS: an overflowing rtl line starts at the wrong side (0.983, passes). iOS text gap.

## U8-held-margin (found on the way)
- Wrong: the bottom margin of a last child comes out of a box of auto height (CSS 2.2 8.3.1). The overlay writes that height as a
  number, which held the margin in, so what follows stood too high.
- Changed: `post-load-extract.mjs: inPageWalker` (bottomMargin).
- Test: `post-load-bottom-margin.test.mjs`, 3 tests, 2 seen failing.
- Picture: filter-effects/backdrop-filter-edge-behavior (web 4702 -> 0, iOS 7124 -> 2422), with U7. The other 11 carriers get the margin on the
  last box of the page: pictures unchanged.

## U9-top-layer (A10.6, A15.25)
- Wrong: a page that opens a dialog or popover was refused and shipped closed.
- Changed: new `top-layer-page.mjs`, `top-layer-bake.mjs` (the open box, its backdrop and focus ring as ordinary boxes; refused
  when the picture changes); `view-transition-bake.mjs` bakes groups in capture order with the root at the bottom. Fullscreen stays refused.
- Test: `top-layer-bake.test.mjs`, 7 tests, all seen failing. Old pins: `view-transition-bake.test.mjs` (a root with an old picture is
  known to be the bottom group), `post-load-extract.test.mjs` "proving: overlay__* stays static" (4) removed.
- Should pass, web and iOS: anchor-center-visibility-change, author-overlay-top-layer-removal, overlay-button-appearance,
  overlay-transition-backdrop, -backdrop-entry, -dialog, backdrop-animate-002, dialog-in-top-layer-during-transition-new, -old.
- overlay-transition-backdrop-entry: its popover is displayed, hidden and not yet on top; it is now written as hidden (see Corrections).
- overlay-button-appearance iOS stacks its two buttons (0.987, passes). iOS layout gap.

## U10-line-caret (A16.19)
- Wrong: the caret of a focused element is painted by the browser and in no declaration.
- Changed: new `line-caret-bake.mjs: layCaret`; a bar or underscore of one colour becomes a box.
- Test: `line-caret-bake.test.mjs`, 3 tests, 1 seen failing. Picture: caret-color-visited-inheritance has its orange line.

## U11-depth-flatten (58.37)
- Wrong: the settled page of element-stops-grouping-after-animation is a preserve-3d scene the runtimes draw flat, in page order.
- Changed: new `depth-flatten.mjs`; boxes that only move along z are written scaled and in depth order.
- Test: `depth-flatten.test.mjs`, seen failing. Picture: web 1140 -> 133 px, iOS 14378 -> 134.

## Dropped, with the reason
- css-masking/clip-path/clip-path-on-fixed-position-scroll, filter-effects/backdrop-filter-clip-rect-zoom: the document itself is scrolled.
  Their references are photographs of the whole page in that state, in odd frames, so moved boxes would not match them. Still
  refused, by name.
- css-anchor-position/anchor-center-safe-rtl and anchor-center-overflow-005: not scrolled, lane L17's.
- text-decoration-propagation-dynamic-001: lane L12's.
- caret-color-visited-inheritance: the visited purple of the link. The browser hides it from scripts on purpose.
- css-view-transitions/far-away-capture, element-with-overflow: the snapshots are pictures of many colours, not boxes.

## For the next wave
- Android runtime: the two layout faults named in the Corrections (10 test pictures).
- Merge: lane L17 also edits `post-load-extract.mjs` (imports and the `anchorGap` line). Keep both; mine only acts when a box is scrolled,
  a top layer opens or floats wrap.
- iOS: round `double` borders (six cells above), corner-shape, overflowing rtl lines.
- No baseline under tools/visual/baseline moves: only the WPT extractor changed.

## Corrections
All three findings of the check were right; each is fixed inside its unit's commit. The 91 changed documents were extracted before and after:
only overlay-transition-backdrop-entry differs, so the lists in `carriers.json` stay, except that
the Android ones no longer name the pictures seen to be unchanged.
- U9, white box in overlay-transition-backdrop-entry: `top-layer-page.mjs: inPageLowerTopLayer` now writes the computed `visibility` and
  `opacity` of every dialog and popover that is not in the top layer. Nothing depends on lane L17 any more. Web 0.9970 -> 1.0000, iOS
  196 -> 0 px (a plain green page, looked at). New test seen failing without the change.
- U8, a margin that does not come out: `bottomMargin` skips column containers and asks that box and last child end at the same place, so
  flex items, grid items and the like get no second margin. New test (plain, flex, grid, columns) seen failing without the change.
- U7, the picture check had no test: a page with given photographs, seen failing when the comparison returns null.
- Re-run: the tests of the post-load, scroll, top-layer, transition, caret, depth, inset and button modules: 326 pass, 0 fail, 6 skipped. Web probe
  of 14 tests (all nine of U9, U8's, U7's first, three of U1): all pass, 0.999 or more. iOS lab of the same 14: every picture nearer the
  reference, or equal to it.

### Android, now seen
- Right: every page of U2, U5, U6 and U9 but the known button stacking, all anchor-center-*, position-fixed-scroll-nested-fixed, attachment-local-positioning-2..4,
  the U1 underlines, the U4 text, flex-gap-decorations-023. overlay-transition-backdrop-entry: 0 px.
- NEW FAILING CELLS on Android (not scored today; the documents are right, web and mostly iOS draw them): attachment-local-clipping-color-3 (0.88),
  -4 and -5 (0.94), -6 (0.82), -image-3 (0.76), -4 and -5 (0.93), -6 (0.70), backdrop-filter-edge-behavior (0.87).
  backdrop-filter-corner-shape-change is unchanged and fails as today (0.53; no corner-shape).
- Further from the reference than before, in pixels: clipping-color-6 (22218 -> 26027), positioning-5 (1559 -> 2359, passes),
  backdrop-filter-edge-behavior (3122 -> 7111), text-decoration-style-recalc (3624 -> 3786: now dashed as it must be, the dashes fall elsewhere).
- Causes, read off the pictures and documents, not traced in the Compose code:
  1. An absolute box in a padded box that clips stands one padding too far right and down and is cut to the content box
     (clipping-*-3 and -6, positioning-5).
  2. A child in the flow that lies below its parent's written height is squeezed or not drawn before its negative relative offset lifts it
     into view (edge-behavior; the passing but wrong pictures containing-block-change-scrollframe, anchor-scroll-chained-004 and
     -fallback lack a box; -001..003 were not looked at, 2000 px unlike).
  3. Round `double` borders are drawn square, as on iOS (clipping-*-4, -5, -6).

STATUS: COMPLETE
