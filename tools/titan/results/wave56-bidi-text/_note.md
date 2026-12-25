TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L5-bidi-text

# Wave 56 lane L5 — bidi text

Branch `wave56/L5-bidi-text`, five commits, no unit dropped. Order: U1, U3, U4, U2, U5.
U2 only works with U4 (it calls U4's one-line test). The others stand alone;
dir-style-01a on iOS needs U4 and U5 together.

The "bake" below is `tools/titan/bidi-bake.mjs`: it asks Chromium where each piece
of mixed-direction text was painted and writes those pieces as positioned boxes.

Final web probe: `webprobe.sh <tree> w56-L5-final`, 39 tests = every wave56-open test
whose extract log mentions the bake (baked or declined). A normalised diff of the 39
converted documents against wave56-open shows FIVE changed, 34 identical.
Tests: `node --test bidi-*.test.mjs` 92/92 pass; bidi + extract + inject test files
853 run, 840 pass, 0 fail, 13 skipped (that wider run predates the narrowing below).

After the check, U2's glyph split was narrowed (see U2). Rerun of the same 39 tests,
`w56-L5-narrow`: all ten section documents, all 39 web pictures and all 39 scores are
identical to `w56-L5-final`, so every number and carrier below still holds. The bidi,
extract-fixture, section-runner, view-transition and white-canvas test files: 755/755 pass.

## U1-pre-newline (a3da842b)
- Wrong: a source newline that Chromium had collapsed into a space went into a run
  as a raw newline; runs are `white-space: pre`, so every runtime broke the line.
- Changed: `bidi-bake.mjs: groupCharRuns` writes a newline that owns a positive-width
  box as a space. A preserved newline has no such box and still ends the run.
- Proof: hyphenate-character-005 web .974 -> .997. `bidi-bake-newline.test.mjs` (3), 1 fails
  without the fix. Only that document changes.
- Cells: hyphenate-character-005 ios, android. Sure (same defect in both pictures).
- Its web cell is on the must-not-move list; it moves UP. The missing hyphen sign in
  the big Arabic word is a separate, older gap and is untouched.

## U3-inline-margin (1e84dd09)
- Wrong: the baked `left`/`top` already contains the margin, but the margin stayed on
  the component and was added a second time.
- Changed: `bidi-spent-margin.mjs` (new), `planBidiBake`, `applyBidiBakePlan`. Nested
  boxes with a non-zero used margin get `margin: 0`. Roots are never touched.
- Proof: boundary-shaping-009 web .9482 -> .9726. `bidi-spent-margin.test.mjs` (4), 2 fail
  without the fix.
- Second carrier, not in the plan: css-anchor-position/anchor-center-safe-rtl (two `<p>`,
  UA margin; text sat 16px too low on web, now inside its box). It is not scored and
  still fails (.9029) for its anchor placement. The natives already drew it right.
- Cells: boundary-shaping-009 web, sure. ios may rise (open .9376) but I do not claim it;
  android (.76) stays failing on the font.

## U4-nested-span (ee2f9c21)
- Wrong: an inline element without a box of its own reports one rectangle per
  descendant; the bake read that as "split across lines" and gave up on the test.
- Changed: `bidi-one-line-inline.mjs: isOneLineInline` (new), walker field `lineRects`,
  `planBidiBake`. Rectangles on one line that abut are one box; another line, a gap or an
  unknown shape still declines.
- Proof: dir-style-01a web .9564 -> .9999, 5 roots / 32 runs, missing words back.
  `bidi-one-line-inline.test.mjs` (4): with `isOneLineInline` forced false 3 of them fail,
  plus 5 of U2's tests (U2 needs U4). direction-upright-001 still declines, same document.
- Cells: dir-style-01a android — confident; same shape as dir-style-02a, which android
  passes at .9854. ios — with U5; the SwiftUI raster shows all 13 rows right.

## U2-rtl-root (45de9a94)
- Wrong: empty-span-001 is twelve `<span dir=auto>` rows directly under `<body>`; the bake
  needs a block-level root and declined.
- Changed: `bidi-inline-root.mjs` (new) + `selectBakeRoots` / `planBidiBake`: an ISOLATED
  inline under `<body>`, one line, no margin/border/padding, becomes an
  `inline-block; vertical-align: top` root. NOT the plan's "isolate + text-align: left":
  both natives map `left` to the start side, so that would have left them at the right edge.
- Second half, found by drawing the new document with SwiftUI: the piece `1;` (painted `;1`)
  has no letter, SwiftUI's Text ignores the stated direction then, and 11 of 12 rows read
  `2341;`. `bidi-weak-rtl-run.mjs` (new): such a run leaves one glyph per run. No other
  baked document has one. The split applies only to a right-to-left run with NO letter of
  either direction. It first also caught Latin text under `direction: rtl; unicode-bidi:
  bidi-override` and so hid it from the override guard; now `abc` painted `cba` stays one
  run and the test declines (`direction-ambiguous run`), as before this wave. No predicted
  test needed the wider rule.
- Proof: web .9037 -> .9999. `bidi-inline-root.test.mjs` (7): 5 fail with
  `isInlineBakeRoot` forced false, 2 fail without the glyph split (one of them is also among
  the 5), 1 fails with the wider split condition (the new override pin). After the split the SwiftUI raster shows twelve
  equal rows. all-prop-001 (`bidi-override`) still declines, document identical, web .9689.
- Cells: empty-span-001 web sure; ios fairly sure; android fairly sure but only by
  reading the code (Compose falls back to the layout direction, and no run needs it now).
- Risk: vertical pitch of the rows on the natives. They are inline-block roots separated by
  `<br>` in the harness's own root layout, which no test here runs. Check on the device
  probe that the rows are 20px apart.

## U5-ios-rtl-overlay (45ddece4)
- Wrong: SwiftUI mirrors both frame alignment and `.offset` x inside a right-to-left
  container, so `left: 4.61px` was measured from the right edge.
- Changed: `layout/position/PositionedRtlOrigin.swift` (new: decision + modifier),
  `PositionApplier.swift` (frame/offset moved into that modifier), one argument in
  `ComponentRenderer.swift`. Applies only in an RTL container to a box with exactly ONE
  px `left` or `right`. Logical insets, no inset, LTR containers: exact old chain. Two
  insets or a percentage: old placement + breadcrumb, like the Compose twin.
- Difference from the twin: Compose also requires a px-wide parent (its geometry needs it);
  iOS does not need that.
- Proof: `PositionedRtlOriginTests` (5, three on vendored real documents) — with the fix
  removed 4 of 5 fail with the captured defect's numbers (ink x220-355 instead of 1-137;
  column 20 instead of 70). Whole SwiftUI package suite on Catalyst: the only 3 failures are
  `IRDecodeSeamTests`, which read a gitignored wave48-final run this tree does not have.
- Score by editing the opening ios capture (rows 6 and 9 replaced by the correct row 3):
  dir-style-02a .9456 -> .992. Square completed: flex-align-baseline-column-rtl-direction
  .9725 -> .9992.
- Must-not-move cells that WILL move, for the better: bidi-tab-001 ios (4 rows mirrored
  today) and dynamic-offset-rtl-001 ios (dot at 20px today, reference 70px). The same for
  dynamic-offset-rtl-002 and -vrl-rtl-001/-002. All pass today and should rise.
- anchor-position-005 ios: the lower green box goes to the right column but is still at the
  wrong height; .9417 -> .9419 by the same method, still failing.
- anchor-center-overflow-001..004 (not scored) change on ios: the single-inset
  dots land where the reference has them. Their two-inset boxes decline.

## Pinned tests changed
None. New vendored data: `tools/titan/fixtures/bidi-walks/` (5 recorded walks) and
`tools/titan/fixtures/per-test-ir/wave56-open/` (3 documents), both listed in the fixtures README.

## Limits of the evidence
No device, simulator or emulator ran. The SwiftUI rasters stack the roots in a plain
column on Catalyst, not in the ios harness. No Compose build was run: no Kotlin changed.

## For the next wave
- A `position: relative` box with `left` in an RTL container is mirrored on iOS too
  (`PositionApplier`, `.relative`, plain `.offset`). No corpus test has it today.
- `left` + `right` under RTL (CSS 2.1 10.3.7: drop `left`) is modelled on neither native;
  anchor-center-overflow-001..004 are the only carriers.
- direction-upright-001 still declines: a span really split into 3 pieces.

STATUS: COMPLETE
