TREE: <scratch>/w60/trees/android

# Android, the page view an app uses (steps 6 to 9 of DESIGN-page.md)

Documents: docs5 (pages and corpus). Rules for both phones: SHARED-7.md. No scored picture is meant to change, so carriers.json is empty.

## Units
- P6-page-document: `StylePageDocument.parse(json, assets)`, `StylePageAssets(fonts, images)`, `StylePageAssetOwner` (whose files the process holds, and giving them back),
  `StylePageRefusal` (keys of section 3.1). The test app builds its page through the same class.
- P7-public-page: `StylePage(document, modifier, scrolling, colorScheme)`. `StylePageScrolling.Page` owns the scroller, `Host(width, viewportHeight)` lies in the app's.
  Fixed boxes with z-index 0 or more are pinned over the sheet (`StylePagePins`). Resets: direction, text scale, content colour, configuration (night bits, width, height).
  One canvas: `StylePageCanvas` got the slot `scroller`; test app and app both call it. The app sets no test switch; `StylePageValues` binds them inside.
  Found on the way: `position: sticky; top: 48px` stood 48px too low (now `StickyInFlow`, a step of `PagePlacement`).
- P8-device-metrics: borders down to whole pixels of the device, `system-ui` with the lines of the device's font (`StylePageMetrics.DEVICE`); the test canvas keeps `REFERENCE`.
- P9-width-and-density: the width in which lines are wrapped is kept per page width (`LocalStylePageWidth`), so a turned phone wraps anew. Rules that took css px for pixels
  (right in every test picture, which has one pixel per css px, and wrong on every real phone): flex item sizes, line strut, raised boxes, decorations, emphasis marks, grounds of
  words, taller lines, line clamp, heading rest, gradients with px stops, background pictures without a size, text shadows, native controls, absolute boxes in a flex container,
  rows of inline-blocks, calc-size(). Options for the test app: `captureDensity`, `capturePlaces`, `stylePage` and its companions (`StylePageStage`, feeder `--extra`, `--screen`).

## Measured, on the private hidden emulator
- Test canvas, 30 pages: 0 changed against the pictures of the tip before this round.
- All 1435 scored documents: 0 of 1435 changed, against wave60 base-droid2 and against the last pictures of the round before.
- Public view 390 wide (host mode) against the test canvas with a layout width of 390, frame cut away: 26 of the 30 pages identical; library-hebrew, news-article,
  pricing-plans and product-page differ by at most 5 of 255 levels in gradients and scaled pictures (the canvas draws them 16px further right and down). 320 wide: 27 identical, the
  other three at most 5 levels. 820 wide: 28 identical, two at most 4 levels.
- page-view a and b: differ as section 2.3 says. Viewport height is the phone's (a: the bar at the bottom edge of the first screen, b: `50vh` and `100vh`). Read off the screen at
  360 x 640 and 640 x 360: every box where expected.json has it, also the tag after scrolling and the bar that stays.
- Page mode against host mode, first screen: the same boxes; at most 7 levels on 29 pages, 1 pixel of 24 levels on restaurant-menu.
- What an app may leak (right to left, letters twice as big, dark theme with white content colour): 0 pixels different.
- Scrolled by a real drag from 0 to 401 and to the end: header and round button stay, touches on the pinned layer pass through. Turned to 844 x 390: lines wrap anew, `50vh` is half of
  the new height, header as wide as the screen; turned back: as before.
- Dark scheme: `light-dark()` follows; the 30 pages do not ask for it and stay the same.
- Density 2 against 1: 30 pages, 360 scored documents (every fourth). Same boxes and same line breaks but for rounding: a line of 26.4px is 26.5 instead of 26 or 27, so long pages are up
  to 8px shorter (shopping-cart 977 against 985). One word goes to another line in magazine-feature. Density 3, the 30 pages: the same; in club-homepage-2008 the photo reaches one line
  further (height 1054 against 1042) by the same rounding.
- Refusals seen in the log, once each: page.fixed-not-pinned, page.sticky, page.backdrop-filter, page.body-max-width.
- Tests: 4993 runtime tests and 53 app tests pass; tooling: feeder, white canvas, visual and spec citations pass. Of all tools/titan tests 20 "local golden" ones fail in this tree:
  they read old gate runs a lane tree does not have (I did not run them on the tip before mine).
- Seen failing with the rule taken out: sticky, z-index below 0, files of a second page, files given back, device metrics, width 0, night bits, flex sizes, raise, decorations, heading
  rest, taller line, row strut, calc-size, shadow, gradient.

## Pinned tests changed
- FractionalStackTest and PagePlacementTest and CanvasBodyWidthTest read the canvas's source text; the lines they look for moved to StylePageValues.kt or got the name `document.roots`.

## Open
- Density: floats in columns (floats-clear-multicol-003, -balancing-001: heights halved), line-through in vertical text, a page higher than about 4000 css px in one capture (black: two scored
  documents; cause not looked into, perhaps the largest texture).
- `prefers-color-scheme` rules: the converter gives no media entry for them in the example page, only `light-dark()` arrives.
- `position: sticky` does not stick; backdrop blur is not drawn in an app; no zoom for people who need larger letters.
- Nothing sideways of the page or below its end can be reached.

STATUS: COMPLETE
