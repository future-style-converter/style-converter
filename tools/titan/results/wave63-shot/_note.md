# Lane shot: photographs of scrolled pages on four renderers

No sticky was implemented. Branch `wave63/shot`, base 372ad9c79.

## Units

**U1-android-page-scroll (73dff5099).** The test app could show a page but not scroll it.
- `PageScroller.kt` (new; `wanted`, `scrollTo`, `note`), `StylePageStage.kt` (`--es pageScroll 400|name`), `ScreenshotCaptureScreen.kt` (hands over the document's name).
- Scrolls by the semantics action ScrollByOffset on the page's own scroller, after layout. No library change.
- Test: `StylePageStageTest` "a page is scrolled by the option's number...". Seen failing (line 38) with the name rule broken, green with it.

**U2-mac-replay-scrolled (403a9ff34).** The Mac replay could not go to a place per document, and `layer.render(in:)` loses blurs and paints a white card with a shadow black.
- `PageViewReplayTests.swift` (`offset=name`, `photo=compositor`, end of the page measured), `CompositorPhoto.swift` (new, CARenderer), `mac-replay.sh`.
- Test: `mac-replay.test.mjs` "--view brings the page view, its photograph...". Seen failing with the old mac-replay.sh. It checks the packaging only; drawing and scrolling are proved by the runs below.

No pinned test was changed.

## Proof

`bash W63/shoot.sh W63/trees/shot W63/shot/own6.json W63/shot/out6` (19 positions) and `photo.json` (2 positions).
- Place reached and end of page equal Chrome's on all platforms at all 21 positions.
- plain-ruler and fixed-bars (7 positions, no letters): 0 different pixels on web, iPhone and Android.
- past-the-end (99999 asked, 481 reached): letters on both phones, plus soft box edges on iPhone (below).
- Sticky samples: web 0; both phones differ by about the effect, the missing sticky.
- Repeat: 40 samples x 2 positions gave 320 of 320 equal numbers, in 204 s with warm builds.
- Another tree, with a 50x50 mark put into both phone runtimes: exactly 2500 different pixels on both. 109 s from a cold tree.
- Node: mac-replay, feed-android, spec-cite: 68 passed, 1 skipped, 0 failed.
- Looked at: both sheets of out6, and photo-check from Chrome, iPhone (0 and 40) and, in an earlier run, web and Android (40).

## What stays wrong

- iPhone at 1x smooths an edge that lies on half a point; Chrome and Android put it on a whole pixel. past-the-end@99999 shows thin light lines between bars.
- Letters differ on both phones, so judge by `solid` and by eye, not by `pixels` alone.
- photo-check: a turned box lies under the next box on both phones and over it in Chrome. Not from the camera, not looked into.
- The Mac replay has no window: the scroller's content size is set by the test, from the page's height in host mode. A sticky solution that reads contentSize or a window is not proved by this instrument.
- Not compared with a simulator or a real iPhone in this lane.

STATUS: COMPLETE
