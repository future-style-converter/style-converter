TREE: <scratch>/w60/trees/ios (branch wave60/ios, on 1b7d52ae8); documents: docs5 (pages, corpus) and tools/titan/fixtures/page-view a, b

# iOS lane, the page view an app uses (steps 6, 7, 8 of DESIGN-page.md)

All paths below `runtimes/swiftui/Sources/StyleConverterRuntime/`.

## P6-page-document
Was: only the test app could load a page with its files; Inter lay in the test app.
Now: `Page/StylePageDocument`, `Page/StylePageAssets` (+ `StylePageAssetOwner`, the process-wide registries follow the page with files of its own), `BundledInter`, Inter in `Resources/Fonts`, entries for Inter and Noto in THIRD_PARTY_LICENSES.md. The test app's inbox loads through StylePageDocument.
## P7-page-view
Now: public `StylePage` (`.page` scrolls by itself, `.host(width:viewportHeight:)` for a scroller of the app), around the same `StylePageCanvas`; `StylePagePinned` (fixed boxes over the scroller), `StylePageReset`, `StylePageRules`, `StylePageRefusal` (section 3.1). `-stylePage page|host` in the test app, `mac-replay.sh --view`, README "Show a whole page".
## P8-device-metrics
Now: `StylePageMetrics`, `reference` by default, `device` in the geometry of StylePage only; `BorderPixelSnap.bind(...metrics:)`.

## Proof
- 1435 scored documents and the 30 pages + 2 examples, drawn after each step: 0 pictures changed.
- Public view, whole page (`.host`), against the test canvas cut to the same width: 390, 320, 820. No difference over 48 levels but in example a (tag and bar stand by the visible height, not by the page's: section 2.3). Fainter ones, on nearly every page: gradients and letter edges drawn 16 px further, 1 to 8 levels; list marks up to 39 levels, because `.primary` is 85% black on a Mac and the page asks for black.
- Dark = light, pixel for pixel, in both modes. Scale 2 and 3, averaged down, against scale 1 (means of 8x8): only example a differs, as above; scale 2 looked at.
- `.page` 390x844 at offset 0 and 400 against the whole page, means of 8x8 pixels: same but for two. Example a: the bar stays, as it must. event-schedule: white cards with a shadow are BLACK in the test photograph. That is the photograph: `layer.render(in:)` draws no such group; the compositor's own renderer (CARenderer) drew them white, and so does `.host`.
- Tests, not pictures: a page in a scroller of the app, a turned phone and back (equal to a page that begins in that size), what the app sets round the page, a touch beside a pinned box, no size, every refusal key.
- Library: 3437 tests, 0 failures, 1 skipped. Test app compiles for the simulator. Node: mac-replay, spec-cite-validate, wpt-white-canvas.

## Pictures looked at
Evidence 1 to 6 in this folder; also event-schedule and contact-corporate in `.page`, landing and product page at 320, 390, 820.

## Risks, and what the next wave needs
- NOT seen on a phone or simulator: finger scrolling, safe areas, the shadow cards on a real screen. Start the test app with `-stylePage page` and photograph event-schedule first.
- `testExampleAIsDrawnAtTheSharedNumbers` had to change: it looked for the fixed bar in the sheet of `page`; the pinned layer draws it now.
- The body's own background answers no dark question: documents hold computed styles, no corpus document has `media`.
- After joining, use THIS mac-replay.sh: an older one does not find Inter at its new place.
- The runtime README's test count (3219) is old: step 10.

STATUS: COMPLETE
