TREE: <scratch>/trees/ios
# Lane ios: the page canvas in the iPhone library, steps 1 to 5 of DESIGN-page.md

Branch wave60/ios, five commits, one per step. Steps 6 and later are not begun.
`Page/` = runtimes/swiftui/Sources/StyleConverterRuntime/Page/.

## U1 (step 1) row flow of inline blocks
`git mv` of ComposedRootInlineFlow.swift and its 3 tests. Test documents are read from the checkout, no longer as bundle resources (project.yml lost both entries).

## U2 (step 2) what a page reads out of its document
Verbatim out of CaptureCanvas.swift into `struct StylePageRoots { document, frame }` and two extensions:
| file | holds |
|---|---|
| StylePageRoots.swift | `splitRoots` (rewrite chain + hoist split), `rootPlans(for:)` |
| StylePageBackground.swift | `rootImagePlan`, `rootImageBackground`, `canvasBackground`, `containKeywords(of:)` |
| StylePageBodyBox.swift | `resolvedPadding` (frame + padding), `resolvedMargin`, `marginInset`, `marginOffset` |
ComposedCanvasPaddingTests (8) and ComposedCanvasIcbClipTests (7) moved with them; they read sources by #filePath.

## U3 (step 3) the sheet
StylePageCanvas.swift (frame chain, hoisted halves, clip, backgrounds, root clip, viewport, height latch) and StylePageFlow.swift (`flowStack`, `rootBody`). The test app keeps `ComposedCaptureCanvas(document:)` = `StylePageCanvas` + `DynamicCaptureHooks` + `backdropCanvasRoot(pageFrame:)`, in today's order. The static `viewport` of the old canvas had no caller but one test and is gone (the test states 390 and 358).

## U4 (step 4) geometry
StylePageGeometry.swift, StylePageLayout.swift. `IcbClipBand` got `cutsBottom` (default false = before). The canvas sets `wptCaptureMode` and `styleKeyframes` itself. Hoisted boxes sit in the first screen when the viewport is fixed (`firstScreenHeight`, nil in pictures).

## U5 (step 5) the body's box is counted once
StylePageOwnedBody.swift; one call in the rewrite chain, one `minHeight:` in the canvas.
What was wrong: the sheet pads the blocks by the body's padding, and the empty body component was drawn as first block with the same padding and its minimum height.

| page | Chrome's first row | before | after | page height Chrome / before / after |
|---|---|---|---|---|
| club-homepage-2008 | 26 | 46 | 26 | 1172 / 1160 / 1140 |
| encyclopedia-entry-infobox | 33 | 71 | 35 | 1054 / 1519 / 1483 |
| restaurant-menu | 28 | 52 | 28 | 1101 / 1225 / 1201 |
| signup-form | 60 | 1509 | 44 | 1058 / 2395 / 930 |

The other 26 pages are the same file as before. The design expected signup near row 80; it is 44, because `padding: var(--space)` on the body draws nothing at all, on the component or on the sheet (16 px are missing at the top and the sides). Reading variables for the body box is follow-up work. Its share of different pixels goes UP (5.0 % to 11.9 %) although the picture is clearly better: before, an almost empty page was compared with a light page.
Looked at: the four pages beside Chrome before and after, and the examples before and after.

## Proof
| what | result |
|---|---|
| 1435 documents on the Mac after U2 | 0 different |
| 1435 after U4 | 0 different |
| 1435 after U5 | drawn twice: 0 different in one run; in the other 2 (css-images gradient-button 7 pixels, clip-path-borderBox-1e 12 pixels, none clearly). Both documents have no body component, so U5 never touches them, and the U4 code drawn three more times differs from the before-pictures in the same two (7 and 28 pixels). It is wobble of the drawing, not U5 |
| examples a, b and b with a 150vh box, drawn before, after U1+U2, U3, U4 | the same files; so the height latch and `vh` survived the extra view level |
| examples after U5 | a 1092 high (was 1132), b 600 (was 1510), .hero of b 284 high at y 76: the shared numbers |
| whole Swift suite on the last commit (Mac Catalyst) | 3249 run, 0 failed, 3 skipped (3219 + 30) |
| tools/titan node tests (2897) | 0 failed |
| the test app and its test bundle built for the simulator SDK (not run) | both succeed |

Seen red with the fix removed: rule off -> 20 failures in StylePageBodyBoxTests; without `minHeight:` in the canvas -> example b in `host` 400 instead of 640; whole page instead of first screen -> .tag at y 1030 instead of 610.
Not run: the Compose suite (no Compose file changed; its RootFloatForestTest looks for a call that is in StylePageRoots.swift), the 136 committed fixture pictures (they never use the page; no default changed).

## Risks
- `scrolling page` and `host` geometry are proven only by the two examples (drawn, all boxes at the shared numbers). Not by ordinary pages.
- StylePageCanvas.swift is 385 lines, nearly all moved comments; the code is about 110.

## For the Android twin: copy these
- Public to apps: nothing yet (StylePage, StylePageDocument, StylePageAssets come in steps 6 and 7).
- Test app only (`@_spi(Capture)` here, `@StylePageCaptureApi` there): `StylePageCanvas(document, geometry)`, `StylePageGeometry` (type, `capture()`, `frame`), its `Viewport` and `BottomEdge`. Everything else internal.
- `StylePageGeometry`: `width`, `frame`, `minHeight`, `viewport` (`followsContentOnce` | `fixed(height)`), `bottomEdge` (`open` | `cut`). Makers: `capture(width = 390)`, `page(width, visibleHeight)`, `host(width, viewportHeight)`. DECISION: `pinsFixed` and `metrics` of the design's table are NOT there yet, because nothing reads them; step 7 adds the first, step 8 the second.
- `StylePageLayout`: `StylePageLayout(page: StylePageRoots, geometry)`; `icbWidth`, `flowWidth`, `flowOrigin`, `viewportHeight(measured)`, `fixedViewportHeight`, `firstScreenHeight`, `flowMinHeight`, `bodyHeight(flowHeight)`, `pageHeight(flowHeight)`; fields `pad` (frame + padding), `margin` (positive part), `bodyWidth`, `bodyMinHeight`, `bodyIsContentBox`.
- Body rule (step 5), on `StylePageRoots`: `standsForItsSiblings(body)`, `withCanvasOwnedBodyBox(roots)`, `bodyMinHeight(viewportHeight or null)`, `bodyIsContentBox`.
  - Owned = body-root without children, text, `Height`/`BlockSize` (except `auto`) and generated text. Generated text means a `content` in `pseudos.before/after`. `*::before { box-sizing }` is NOT generated text: 15 of the 30 pages carry it, the signup page too.
  - Taken off: PaddingTop/Right/Bottom/Left with a readable px (`px` or `original.px`), always `MinHeight` and `MinBlockSize`. A side in var/em/% stays on the component.
  - Last declaration wins. `vh`, `svh`, `lvh`, `dvh` are all the visible height. In a picture they are ignored, without a log line.
  - The minimum height is spent as the least height of the STACK: border-box `max(0, min - padT - padB)`, content-box `min`.
  - Place in the chain: innermost argument of `withCanvasOwnedBodyMargin`, after all other rewrites. PagePlacement (PaintAfterLift.isEmptyBody) must still see the padding.
  - Log key `page.body-box-unresolved:<body id>` (once per document), text starts with `page.body-box-unresolved:`.
- Files: ComposedRootInlineFlow, StylePageRoots, StylePageBackground, StylePageBodyBox, StylePageOwnedBody, StylePageFlow, StylePageCanvas, StylePageGeometry, StylePageLayout. Tests: StylePageLayoutTest, StylePageDefaultsTest, StylePageBodyBoxTest, helper StylePageExample (reads fixtures/page-view). StylePagePinnedTest belongs to step 7.
- Test method names (same on both): testExampleAInEveryGeometry, testExampleBTakesVhFromTheVisibleHeight, testThePictureFollowsItsContentAndAnAppDoesNot, testAnAppsPageIsCutAtItsBottomEdge; testTheBrowserRulesAreOffOutsideAPage, testAPageSwitchesTheBrowserRulesOnByItself, testTheTestAppDrawsWithTheRuntimesCanvas; testExampleAIsDrawnAtTheSharedNumbers, testExampleBIsOneScreenHigh, testOnlyReadPaddingAndTheMinimumHeightLeaveTheBody, testARealBoxKeepsEverything, testTheMinimumHeightCountsWithOrWithoutThePadding.
- tools/titan/wpt-white-canvas.test.mjs passed unedited (step 0 did its work); PagePlacementTests now names StylePageRoots.swift.
- .bar covers .tag in example a in every geometry: the test looks for .tag in the document without .bar.
- mac-replay.sh needed no change: CaptureCanvas.swift stays in the test app, the canvas is in the package sources it copies.

## Still owed: a real simulator (not this lane)
`simulator-stems.txt` beside this note: 48 documents with a backdrop filter (second drawing pass through the wrapper's order of hooks and backdrop root), 35 with a fixed box, 2 with a clip on the root. After U4 AND U5 once is enough.

## For the coordinator (step 10)
- Test counts: the ios-harness bundle went from 30 to 12 tests, the swiftui suite gained 18 moved + 12 new = 30. README.md, CLAUDE.md, docs/STATUS.md and runtimes/swiftui/README.md still say 30 and 3219; the suite now runs 3249.
- docs/STATUS.md and the wave52 source-pin script name the old file; history, left alone.

## Cells
No scored cell should change, on any platform. No unit was dropped. carriers.json lists the 37 scored documents whose body goes through the U5 rule (their pictures are the same).

## For the next lanes
- Steps 6 to 10 of the design, and the simulator run above.
- `padding: var(--x)` on the body (signup-form).

STATUS: COMPLETE
