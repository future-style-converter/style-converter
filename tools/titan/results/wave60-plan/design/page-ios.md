# A public page view for the iPhone runtime

Read at commit 1737cfa72, branch campaign/wave60. Nothing was built, run or tested: everything below comes from reading the code. Points marked "to check" are expectations, not facts.

Short names: `R/` = `runtimes/swiftui/Sources/StyleConverterRuntime/`, `T/` = `runtimes/swiftui/Tests/StyleConverterRuntimeTests/`, `H/` = `apps/ios-harness/StyleConverterTest/`, `CR` = `R/Renderer/ComponentRenderer.swift`.

## 0. Answer in short

- The rules are already in the library. What is in the test app is the **assembly**: one view of about 820 lines (`ComposedCaptureCanvas`), one file for inline rows between root blocks, 22 lines for the two-pass backdrop, and two lines that publish the keyframes and the flag.
- Everything that view calls is already `public`, because it is called across a module border today. The move needs no visibility change. It needs about four real parameters: width, frame, viewport height, clip.
- The capture flag stands on 218 code lines in 29 library files. 97 only pass it on. Of the 121 that decide something, **92 are plain browser behaviour**, **7 are only for a picture**, **22 are a product decision** (drawn form controls, reference fonts).
- So: the page view sets the flag to true, and the picture-only part gets its own switch, which only the test app sets.
- Biggest gaps for a real app: page width and viewport height, fixed boxes while scrolling, content that hangs below the flow cannot be scrolled to, the phone's text size, dark pages, links (the address is not in the document at all), and state shared by all pages in the process.

## 1. What must move

### 1.1 `H/Screenshot/CaptureCanvas.swift`, `struct ComposedCaptureCanvas` (308-1125)

| piece | lines | library parts it uses (all public) |
|---|---|---|
| root rewrites and split into flow and hoisted boxes, `splitRoots` | 369-398 | PagePlacement, RootBackgroundPropagation, TableBodyForest, RootFloatForest, GridSoleItem, RootControlLine, UABlockMargin.withCanvasOwnedBodyMargin / canvasBodyMargin / withUaBlockMarginOnHoistedRoot, FixedHoist.split |
| page background picture | 405-423 | RootCanvasBackground |
| margin plans of the root blocks | 438-452 | UABlockMargin.composedRootStackPlan |
| page background colour, with the `contain` exception | 483-519 | ComponentRenderer.resolvedBackgroundColor, WPTCanvas.composedBackground |
| body padding (absolute lengths only, others fall back to the frame) | 556-590 | wire values only |
| body margin, positive and negative half | 623-648 | UABlockMargin.canvasBodyMargin |
| drawing one root block | 656-722 | ComponentHost, StaticPositionAnchor, UABlockMargin margin strip / hoist band |
| paint order (hoisted boxes behind and above the flow) | 724-745, 924-932, 963-968 | FixedHoist.paintPartition, FixedHoistOverlay, UABlockMargin.composedRootsPaintingAboveFlow |
| body content width | 760 | UABlockMargin.canvasBodyWidth |
| stacking with margin collapse, inline rows, negative gaps | 768-881 | UABlockMargin.stackedSpacing / splitPulls, InlineBlockAtom, the file in 1.2 |
| frame, clip, backgrounds, root clip | 887-1031 | WPTCanvas.IcbClipBand, `.rootCanvasClip` |
| viewport and containing block for the renderer | 1052-1063 | StyleViewport, WPTCanvas.icbExtent |
| height measuring | 1087-1101, 1175-1182 | see 2 |
| fill width for block boxes | 1114 | `wptBlockFlowFillWidth` |
| backdrop root | 1123 | `.backdropCanvasRoot(pageFrame:)` |

`DynamicCaptureHooks` (1139-1162) and `CaptureCanvas` (39-268, the dark stage for one component) do **not** move.

### 1.2 Other pieces

- `H/Screenshot/ComposedRootInlineFlow.swift` (286 lines): the whole file. `composedRootInlineBoxes` 92, `atomNeutralPlan` 141, `neutralizedStackedSpacing` 164, `ComposedRootInlineRow: Layout` 197.
- `H/Screenshot/ScreenshotManager.swift` 192-213, `renderBackdropTwoPass`: the order of the passes moves, with the image maker as a closure. `render` (105-117) and `trimFabricatedRows` (138-166) stay. Pass A renders trimmed, nested roots untrimmed (`trim: false`); keep that difference. The collaborators (BackdropPlate, BackdropRootCollector, BackdropCapture.needsTwoPass, backdropPass, backdropRootPlates) are already in the library.
- `H/Screenshot/ScreenshotCaptureView.swift` 340-360: the page view itself must publish `styleKeyframes = document.keyframes` and the flag. A host cannot be asked to know these.
- `H/Screenshot/InboxCaptureView.swift` 105-120: registering the document's fonts and pictures before drawing. Needs a library entry that takes the asset folders. `H/ContentView.swift` 53-69 (bundled document) registers neither, so an app that copies that path loses fonts and pictures.
- `H/StyleConverterTestApp.swift` 22-29: registers Inter from the test app's Resources. The library ships only five Noto script faces, but uses the name "Inter" as its default face (`CR`:6766, `NormalLineBox.swift` faceMetrics). An app without Inter measures with a table and draws another face. Ship Inter in the library, or make it a stated requirement.

### 1.3 Visibility

Nothing to open up for the move. After it, many `public` marks (UABlockMargin and its extensions, the root rewrites, FixedHoist, FixedHoistOverlay, StaticPositionAnchor, RootCanvasBackground, InlineAtomSpacing) have no outside caller except tests that use `@testable`; close them later, not in this wave. Needed later and internal today: `FixedHoist.isFixed` (67), `hasAnyInset` (80). `IRDocument` is decodable only and not Equatable; a page that prepares its work once needs an identity for the document (see 4.9).

### 1.4 Unit tests

In `apps/ios-harness/StyleConverterTestTests`; they need a booted simulator and I found them in no documented sweep. In the package they would run in the Catalyst suite.

| test file | tests | what to do |
|---|---|---|
| ComposedCanvasPaddingTests | 8 | move; uses `resolvedPadding`, `width`, `viewport` |
| ComposedCanvasIcbClipTests | 6 | move and re-point; it **reads the source text** of CaptureCanvas.swift between the struct line and the DynamicCaptureHooks declaration |
| ComposedRootInlineFlowTests | 3 | move, with its two JSON files |
| InboxModeTests (7), OutOfFlowAnchorTests (5) | 12 | stay |

The pure parts already have package tests (ComposedRootStackTests, ComposedIcbClipTests, FixedHoistTests, RootFloatForest, WPTCaptureModeTests and others).

Places outside the app that read these files by path or text, and break if code leaves them:

- `T/PagePlacementTests.swift`:12-21 (wants `PagePlacement.rewrite(document.components)` in CaptureCanvas.swift)
- `runtimes/compose/src/test/java/com/styleconverter/runtime/layout/RootFloatForestTest.kt`:108
- `tools/titan/wpt-white-canvas.test.mjs`:219-240 (counts **three** `.background(canvasBackground)` in that file and wants `WPTCanvas.composedBackground(` there)
- `tools/titan/mac-replay.sh`:34-35, `mac-replay/MacReplayTests.swift`:66-70, `mac-replay.test.mjs`:105-120 (wants `let canvas =` with `ComposedCaptureCanvas(document: document)`)
- `T/CaptureCanvasMirror.swift` (copy of the per-component stage; unaffected if that stage stays)
- `apps/ios-harness/project.yml` copyFiles, `tools/visual/doc-staleness-check.sh`:194-200, `tools/titan/fixtures/README.md`:32-45

Keeping the name `ComposedCaptureCanvas(document:)` as a thin wrapper keeps the replay tools and the capture path working. The first three still need re-pointing.

## 2. Only for a picture

| what | where | in the page view |
|---|---|---|
| width 390 | CaptureCanvas 318, 908 | parameter; app: available width |
| 16 px frame on every side | 330, used at 556-590, 930, 966, 993, 1031, 1054-1060, 1123 | parameter `frame`; app: 0. It is the stand-in for body padding and is part of the clip, viewport and backdrop arithmetic, so it has to be one value, not many |
| minimum height 600 | 334, 340, 909, 1060 | parameter; app: viewport height (0 when embedded in other content) |
| viewport height = measured height of the content, latched once | 340-342, 1052-1063, 1087-1101 | picture mode only. In an app the viewport height is the window or scroll view. With the latch, rotation or a changed document would keep the old height |
| clip band (open downwards) | 993, `WPTCanvas.IcbClipBand` | parameter; with frame 0 it is "cut left, right and top at the page" |
| forced hover/active/focus, pinned light scheme, animation time, test tag | DynamicCaptureHooks 1139-1162 | stay; the wrapper puts them around the page |
| drawing into an image, scale 1, sRGB, trimming rows, file names, inbox | ScreenshotManager, ScreenshotCaptureView, InboxCaptureView | stay |
| line height 1.25 injected into the reference pages | library, see 3.2 | own switch, set by the test app |

## 3. The capture flag in the library

Counted with a script (comments removed): 218 code lines, 29 files, 146 or so in `CR`. The sorting of the deciding lines was done by reading them.

| group | lines |
|---|---:|
| only pass the flag on (environment reads, parameters, arguments) | 97 |
| a browser's normal behaviour | 92 |
| only for a picture | 7 |
| unclear, needs a decision | 22 |

### 3.1 Browser behaviour (92): right for an app page

Content-box sizing by default (`SizeApplier.swift`:383), auto width fills the containing block (`CR`:1381), default margins and their collapse, no 50x30 minimum box (`StyleBuilder.swift`:1101), no 4 px inset around text (`CR`:6666), percent margins, paddings and insets, tables with captions and column widths, floats and clearance, inline boxes in lines, columns, vertical text, line clamp, fieldsets, line box metrics, 1/64 px layout units, no debug name in empty boxes.

Three caveats:
- `CR`:7624 and `WPTCaptureMode.swift`:393: black default text, right for a light page only (4.5).
- `VerticalTextFlowLayout.swift`:186 uses the viewport height; right once a real one is published.
- With the flag off, an app gets the fixture rules instead (dark stage, light text, minimum boxes). That is what an app sees today.

### 3.2 Only for a picture (7 lines)

- `CR`:754 and `R/StyleEngine/typography/line/LhUnitLineHeight.swift`:106: undeclared line height is font size x 1.25, because the reference tool injects that. A browser without the injection uses the font's own `normal`.
- `CR`:950 and `BorderPixelSnap.swift`:25: borders snap to whole px instead of device pixels.
- `HarnessLabelChrome.swift`:95 and 115: the debug label.
- `WPTCaptureMode.swift`:245: white instead of the dark stage for one component.

The 1.25 is also used without the flag: `LineClampCap.swift` lineBoxPx, `LhUnitLineHeight.swift`:99, `VerticalTextFlowLayout.swift`:99 and 109 (pass `true` as a constant). And three constants assume 16 px Inter on a 20 px line: `UAWidgetIntrinsics.swift` atomGapPx 4.5 and strut 16/4, `FloatRowPacking.swift` strutPx 20. For Inter at 16 px `normal` is also 20 px (15.5 and 3.86, each rounded), so body text does not change; at 24 px it is 29 instead of 30, at 32 px 39 instead of 40. The difference between app and test is therefore small, but it exists, and must be tested once with the switch off.

### 3.3 Unclear (22 lines): a decision, not a move

- **Drawn copies of desktop Chrome's form controls, which cannot be used** (6): `CR`:980, 983, 986, 2261, 4038, `UAResizeGrip.swift`:46. Right as a picture; in an app a field that takes no text is misleading. Suggestion: keep drawing them, document it, and later offer real controls.
- **Bundled Noto faces for some scripts, chosen to match the reference machine** (14): `CR`:5604, 5633, 5664, 5750, 6542, 6827, 6855, 7013, 7108, 7340, 7433, 7450, 7532, `OwnOutsideMarker.swift`:132. An app would normally want the phone's own faces. But measuring and drawing must use the same choice, so it has to be one switch for all 14.
- **Named installed fonts and system-ui** (2): `CR`:1088, 5549 (and the system-ui half of `CR`:512). Honouring Arial when the phone has it is what a browser does; Android has other fonts, so the platforms differ. Suggestion: leave on.

Suggestion for the wave: all 22 stay on with the page view, so that the tests keep measuring what an app draws.

## 4. What a real app needs

1. **Width.** Fixed at 390 now. The width is needed as a number (flow width, `StyleViewport`, fill width), not only as a layout proposal, so the page must measure it. The library also falls back to 390/844/358 when no viewport is published: `CR`:219, 500-504, 1003, `MediaQueryEvaluator.swift`, `CalcEvaluator.swift`:43-44, `PaddingConfig.swift`:84-85, `FieldsetFrame.swift`:75. Media queries know width and dark mode only; no height or orientation.
2. **Viewport height.** Must be the visible height, for `vh`, `minHeight` and fixed boxes. Not the content height.
3. **Scrolling.** The library has no ScrollView; `overflow: scroll` boxes only cut (`VisibilityApplier.swift`, stated as a TODO). Page height is the flow height; hoisted boxes are overlays and the clip is open downwards, so anything absolute below the flow is drawn but cannot be scrolled to. The page has to report the larger height.
4. **Fixed and sticky.** `FixedHoist.split` (150) puts fixed and absolute boxes in one list and `FixedHoistOverlay` (422) lays both out against the whole canvas. Correct for a picture that is one screen long. In a scrolled page fixed boxes belong to the visible area and absolute ones to the first screen-sized block. The list must be split in two; the hard part is the paint order when both kinds have a z-index. Sticky does nothing (`PositionApplier.swift`:153-157).
   Simplest good solution: the page owns its ScrollView, and fixed boxes are an overlay (or background, for negative z-index) **outside** it. No scroll offset is needed, so scrolling costs no redraw. When the host scrolls instead, the host must hand in the visible rectangle, or fixed boxes scroll along (documented limit).
5. **Dark mode.** Media queries and `light-dark()` follow the phone (`CR`:132, 220). The page stays white with black text (`WPTCanvas.background`, `composedBackground`, `RootCanvasClip.swift`:130). That is what a browser does for a page that declares nothing, so it is the right default. Missing: `color-scheme: dark` on the root should turn canvas and default text dark; `LightDarkResolver.usedDark` already has the scheme rule. Side effect to know: on a dark phone, `light-dark()` in a page that declares no color-scheme gives the dark value on a white page; a browser gives the light one.
6. **Text size of the phone.** Fonts are fixed only at the setting "large" (`ExactFontSize.swift`:17-18); at any other setting the glyphs are scaled while line breaking and line boxes use the CSS size (`CR`:5783, 6741-6766, 6884). Text would overflow or be cut. The page must pin `.dynamicTypeSize(.large)`. Real text zoom is a later option that has to scale the CSS sizes.
7. **Links.** The address is not in the document: no `href` in the converter or the schema, and `IRAttrs` (`IRModels.swift`:202) has no such field. So this needs the extractor or input format, the converter, the schema and three runtimes. Its own unit, not part of the move. The library has no tap handling except the press bridge for `:active` (`InteractionBridge.swift`:76-93). To check there: a zero-distance drag in a ScrollView may not get its end event when the scroll takes over, which would leave `:active` stuck.
8. **Settings leaking in from the host.** Layout direction (right-to-left phones: `PaddingApplier.swift`:27 and others read it), text size, font, line limit, tint, disabled state. The page must set direction to left-to-right, text size to large, and reset the rest. The test app never notices, because it has the defaults.
9. **Cost.** `body` of the canvas runs about ten tree rewrites, all plans and spacings at every evaluation, and the stack is not lazy. Prepare once per document and width into a value (`PagePlan`), and keep the scroll position out of `body`. Also: a component with a finished animation keeps its frame clock running (`CR`:1047-1060; the clock pauses only for captures), so an app page with one finished animation keeps redrawing.
10. **Several pages on one screen.** Shared by the whole process: `BorderPixelSnap.scale` (a static, written in every component body, depends on the flag), `DocumentFontRegistry.shared` (a new document replaces the old one's faces), `DocumentImageRegistry.shared` (configure clears), PropertyTracker. Two pages with their own fonts or pictures disturb each other; a page beside a component without the flag may get the wrong border snapping. Border scale is easy to make a local value; per-page registries are more work. First version: state "one document with assets at a time" openly.
11. **Rotation and size changes.** Work once width and height are values and the latch is off. The backdrop image has to be made again.
12. **Backdrop filters in a live app.** Two or more extra full image renders of the page on the main thread. Do it only if `needsTwoPass`, again on document, size or scheme change; the image goes stale under animation or state changes. Limits to state: long pages at 3x use a lot of memory. Without it a page draws unfiltered, as today.
13. **Safe area.** Nothing in the library. Page background under the safe area, content inside, as the default; a host can turn it off.
14. **Known limits that come along:** body padding in em, % or calc is ignored; hoisted boxes take inherited text style from the page, not always from their parent; pictures from the network are not loaded.

## 5. Gallery and committed pictures stay the same

The per-component capture (`ScreenshotCaptureView.captureNext` 107-151 to `CaptureCanvas`) and the gallery (`H/UI/ComponentGallery.swift`, `ComponentHost` directly) never set the flag and never touch `ComposedCaptureCanvas`. There are 136 committed iOS pictures in `tools/visual/baseline`. They stay identical if:

- `CaptureCanvas`, `HarnessLabelChrome` and the gallery stay where they are;
- the default of the flag stays false, and no "flag off" side of a rule is touched;
- new environment values have defaults equal to today's behaviour with the flag off. In particular the 1.25 switch must not be read where the flag is false.

Proof, on the machine that may build: (a) the bundled captures before and after, byte for byte; (b) all 1435 composed pages with `tools/titan/mac-replay.sh`, old tree against new tree, 0 pixels different, as was done for this wave's opening; (c) a few pages on the simulator, since the replay runs on the Mac; include one with a backdrop filter and one with an animation, because those take other paths.

Risk to watch: the height latch works through state and a preference inside one image render. Another view level around it could change the number of passes. Pages with `vh` are the ones to compare first.

## 6. Collisions with other work

- Hot files: `CR` (7732 lines, 8 changes in the last three months), `StyleBuilder.swift` (6), `CaptureCanvas.swift` (6), then `GreedyLineBreaker`, `InlineRunFlow`, `InlineSpanRing`, `FixedHoist.swift`, `RootFloatForest.swift` (4 to 5 each).
- The move itself needs no line in `CR`. The picture switch needs two (754, 950) plus three small files. So the move can run beside renderer work; only `CaptureCanvas.swift` must be closed to others until step 1 is in.

### Proposed interface

```swift
public struct StylePageView: View {
    public init(document: IRDocument, options: StylePageOptions = .init())
}
public struct StylePageOptions {
    public enum Scrolling {
        case page                                  // fills its space, scrolls itself, fixed boxes stay put
        case host(width: CGFloat?, viewportHeight: CGFloat) // grows to its content; the app scrolls
    }
    public var scrolling: Scrolling = .page
    public var backgroundUnderSafeArea = true
    public var assets: StylePageAssets? = nil      // folders for the document's fonts and pictures
}
```

The test app uses the inner view, not public options, for picture settings: `StylePageCanvas(document:, geometry:)` with `geometry = (width 390, frame 16, minHeight 600, viewportHeight: measured, clip: band)`. It can be public under `@_spi(Capture)`, so app authors do not see it. **Both must go through the same `StylePageCanvas`**; otherwise the tests again measure something else than an app draws.

### Order of work

1. **Move, no change.** New folder `R/Page/`: `StylePageCanvas.swift` (the struct, cut and pasted, constants still constants), `RootInlineFlow.swift` (`git mv`), `BackdropTwoPass.swift`. The test app keeps `ComposedCaptureCanvas(document:)` as a wrapper that adds DynamicCaptureHooks. Keep the modifier order: today the hooks sit between the fill width (1114) and the backdrop root (1123); with the wrapper they land outside the backdrop root. That is the only change of order in the move and has to be proven harmless, or solved with a slot. Move the tests. Proof as in 5.
2. **Constants become a geometry value** with today's numbers in the test app. The page view publishes flag and keyframes itself. Same proof.
3. **Picture switch.** New environment value for reference line height and px snapping, read at the lines in 3.2, set by the test app. Same proof, plus one run with it off to see what an app differs in.
4. **`StylePageView` for apps:** width, viewport height, own ScrollView, fixed boxes outside it, pinned direction and text size, safe area, Inter in the library, assets entry. The gallery app gets one screen that uses it, so it is really used.
5. **Prepared plan**, for cost; rotation.
6. Separate units afterwards: scrollable height with absolute boxes, `color-scheme: dark`, sticky, live backdrop, links, per-page registries.
7. Rename `wptCaptureMode` to something like `browserPageRules` as the very last commit, by a plain replace, when no other branch is open: it touches 29 library files and 93 test files. Not needed for the goal.

To test step 4 without a reference browser on the phone: the 14 small pages in `tools/titan/results/wave59-real-documents/pages` through `StylePageView` at 390 and at another width, compared with Chrome at the same width and without the injected line height.

### Decisions needed

1. Does the page scroll itself by default (suggested), or always the host?
2. Do the 22 unclear lines stay on in an app (suggested: yes)?
3. Does the library ship Inter (suggested: yes; the four faces are about 2.5 MB, and neither THIRD_PARTY_LICENSES.md nor NOTICE names Inter today)?
4. Is "one document with own fonts or pictures at a time" acceptable for the first version?
