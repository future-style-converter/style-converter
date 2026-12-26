TREE: $LAB/trees/L29-form-controls

# Lane L29 — form controls (both natives)

Every cell of this lane already passes in wave57-final (overlay-button-appearance is not scored), so no
failing test turns green here: the units correct wrong pictures of passing tests.
"a -> b" = pixels unlike the reference in the iOS replay (mac.sh), before -> after. Android numbers: see "Android".

## U1 control-shapes (490512574) — A13.20, A14.14, A14.15, the icon of A13.25
- Wrong: square corners on text fields, areas and list boxes; round-ended progress and meter fills; a meter
  green that Chrome no longer uses; a thin select arrow made of two lines and a select 4px too wide; a grey
  resize grip; a small check mark; no broken-image icon on `<input type=image>`.
- Changed: `UAWidgetsGeometry` (all plans), `UAWidgetOp.Polyline` and its two painters, `UAControlStretch`,
  new `UABrokenImage`. Twins on both sides. Shapes were measured in the reference pictures.
- iOS: appearance-*-001 (12 pages) 2050 -> 1313, appearance-revert-001 1922 -> 1149,
  accent-color-visited 17 -> 0, stretch-input 1020 -> 923, stretch-other 1026 -> 915 (with U2 and U8).

## U2 lone-control-space (fd2bf5010) — A13.21, A13.22
- Wrong: a control alone on its line lost its left margin (range 2, checkbox 4, radio 5); a control whose
  natural height is written in the document lost the space its line puts above it.
- Changed: `UAWidgetBlockLine.Lead.startPx`, IMAGE and FILE in `UAWidgetIntrinsics`, new `UADeclaredControlLead`
  with one call in each ComponentRenderer (padding outside the margins; the control is marked as a run member
  so it is not led twice).
- iOS: appearance-progress-bar-002 884 -> 0, appearance-revert-001 (above).

## U3 text-then-checkbox (4bedbe2f8) — A13.19
- Wrong: "The following checkbox should be red:" had its checkbox on the next line.
- Changed: new `TextControlLine` (a host with one text run and one checkbox or radio becomes a wrapping row).
- iOS: accent-color-parent-currentcolor 622 -> 371; the checkbox stands 1px right of the reference
  (Inter against the reference's text width). Android 624 -> 381, see "Corrections".

## U4 root-control-line (837f49ad9) — A10.7, A13.25
- Wrong: controls that are direct children of `<body>` were stacked, because the harness lays out the roots.
- Changed: new `RootControlLine`; one call in `ScreenshotCaptureScreen.composedCanvasRoots` and in `CaptureCanvas`.
- iOS: overlay-button-appearance 775 -> 377 (rest: the "popover" text, see below),
  appearance-auto-input-non-widget-001 2036 -> 440.

## U5 button-box (3174842df) — A10.3, A5.5
- Wrong: a button could draw two boxes (its own and the native one); an unboxed button still drew one.
- Changed: new `UAButtonBox`, `ContentsUnboxing` drops the tag of an element without a box.
- iOS: containing-block-change-button 336 -> 0, display-contents-button 2189 -> 1948 (rest: text edges),
  flex-gap-decorations-023 3425 -> 2330 (rest: the gap rules, set by a script click, not drawn).

## U7 resize-grip (81b367b25) — A1.25
- Wrong: a `resize` box that scrolls had no grip. Changed: new `UAResizeGrip`, called by StyleApplier / StyleBuilder.
- iOS: anchor-fixed-pos-descendant 210 -> 200 (the pink child is still missing, not this lane's cause).

## U8 mono-face (0daa1fcba) — found on the way, iOS only
- Wrong: text areas and date fields were set in Courier; every reference shows Menlo.
- Changed: `UAWidgetView.MONO_FACE`. appearance-*-001 1406 -> 1313, stretch-input 1008 -> 923.

## Dropped
- U6 devolved controls (A15.9): lane L6 has already committed the same (DevolvedSelect, DevolvedTextField).
- The vertical checkbox and radio pages and input-range-zero of css-writing-modes/forms: looked at, already right on
  iOS apart from letter edges. number-input-vertical-overflow and select-appearance-none-vertical-* are L6's (A15.9).

## iOS blast radius
`mac.sh ALL` (every document of wave57-final): 31 pictures changed. 26 are the ones in carriers.json; the other 5
moved by 1 to 55 pixels, none clearly (two clip-path 1e pages, two backdrop-filter pages, nth-child-of-attr-largedom):
none holds a form control, so replay noise.

## Android
`droid.sh`, 38 documents, pixels unlike the reference before -> after (pictures looked at):
appearance-*-001 (12 pages) 2175 -> 1580, appearance-revert-001 1930 -> 1258, appearance-progress-bar-002 884 -> 0,
appearance-auto-input-non-widget-001 1951 -> 896, accent-color-visited 20 -> 0, overlay-button-appearance 771 -> 426,
display-contents-button 2156 -> 1928, flex-gap-decorations-023 3185 -> 2315, containing-block-change-button
10336 -> 3800, anchor-fixed-pos-descendant 210 -> 200; revert-layer-015 70, first-line-and-placeholder 307 and
stretch-input 1262 keep their number, stretch-other 1092 -> 1087. Nothing got worse.
One thing is not right there:
- U5, containing-block-change-button: the grey box is gone and the green square is drawn, but 10px too far right and
  down. Cause: Android gives the absolute child of a `position: relative` box with padding the content box as its origin
  (CSS wants the padding box). That is a general fault of the renderer, not of buttons; see "Next wave".

## Pinned tests updated (old pin held the defect)
UAWidgetsGeometryTest / UAWidgetsTests, UAControlStretchTest(s), InlineAtomFlowTest(s) (select width 53),
UAWidgetBlockLineTest(s) (image and file inputs had no line).

## Kotlin tests: run
62 tests in 9 classes, all green. With the changes below made in a copy of the tree, 20 of them fail, at least one for
each unit: MENU_ARROW_W 17.42 and RADIUS 0 (UAWidgetsGeometryTest 11, UAControlStretchTest 1), startPx 0
(UAWidgetBlockLineTest), `UADeclaredControlLead.of` null, `TextControlLine.resolve` returns its host,
`RootControlLine.rewrite` its roots, `UAButtonBox.resolve` its component (2), `UAResizeGrip.isShown` false.
InlineAtomFlowTest holds its own table of widths, so no change to this lane's code reaches it.

## Swift tests: run
71 tests in 10 classes, all green (Mac Catalyst): UAWidgetsTests, UAControlStretchTests, InlineAtomFlowTests,
UAWidgetBlockLineTests, UADeclaredControlLeadTests, TextControlLineTests, RootControlLineTests, UAButtonBoxTests,
UAResizeGripTests, UAMonoFaceTests.

## Unrun tests
None unrun. Not yet seen failing: the Swift classes. The twins of the Kotlin changes above must make them fail; for
UAMonoFaceTests (no Kotlin twin) it is `MONO_FACE = "Courier"` (5 dark pixels under the r instead of 2, counted in the
before and after pictures).

## Merging
- L2 has a unit that also stops a button with children and a background from drawing the native box
  (`UAWidgetsResolve.holdsBoxes`); either one is enough for containing-block-change-button.
- L6 adds lines next to mine in the `.let` chain (Compose) and the else-if chain (Swift): keep both.

## Next wave
- Android: an absolute child of a padded `position: relative` box starts at the content box, not at the padding box
  (ComponentRenderer.RenderContent, the `isPositionedContainer` branch: its Box lies inside the padding).
- "popover" text is drawn on all three runtimes (overlay-button-appearance): a closed popover should not be in the document.
- A button the author painted AND that holds text still keeps the browser's grey box. No document of the corpus has one.

## Corrections
- U3 on Android (the checker was right: 624 -> 618, still two lines). Cause: in a FlowRow the renderer fills the line
  with every child that declares no display (`blockFlowWidth`), and that held for the checkbox as well as for the text.
  Only the text had been given `display: inline-block`, so the checkbox still asked for the whole width and wrapped.
  `TextControlLine.resolve` now gives both items `inline-block`. Android only: SwiftUI has no such fill, its half is unchanged.
- Seen (droid.sh on the lane tree, picture opened): accent-color-parent-currentcolor 624 -> 381, one line, checkbox after the
  colon as in the reference; drawn with it, appearance-checkbox-001 2175 -> 1580 and accent-color-visited 20 -> 0, as before.
- TextControlLineTest now asks that neither item takes the block fill. Run: 2 tests green with UAWidgetsResolveTest; with the
  checkbox passed on unchanged (`listOf(label, control)`) the first one fails. Swift tests and mac.sh not run again: no Swift changed.
- carriers.json: unchanged, the picture was already listed for U3 on Android.

STATUS: COMPLETE
