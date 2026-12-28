# Design: a public page view in the iPhone and the Android library

Status: design, read from the code at 1737cfa72. No build or test was run for it. One claim (section 6) was measured on pictures that already existed.
Both builders follow this file. Where it differs from `page-ios.md` or `page-android.md`, this file wins (section 10 says why).

Short names for paths:

| short | path |
|---|---|
| `Hi/` | `apps/ios-harness/StyleConverterTest/Screenshot/` |
| `Ha/` | `apps/android-harness/app/src/main/java/com/styleconverter/test/screenshot/` |
| `Ri/` | `runtimes/swiftui/Sources/StyleConverterRuntime/` |
| `Ra/` | `runtimes/compose/src/main/java/com/styleconverter/runtime/` |
| `CRi` | `Ri/Renderer/ComponentRenderer.swift` |
| `CRa` | `Ra/core/renderer/ComponentRenderer.kt` |
| `SCS` | `Ha/ScreenshotCaptureScreen.kt` |

Words used here:

- **Page**: the white sheet a whole document is drawn on. **Flow**: the normal top-to-bottom stack of the page's blocks.
- **Frame**: the 16 px white border the test pictures have on all sides. An app has none (0).
- **Viewport**: the part of the page that is visible at once. In a test picture it is the whole page.
- **Hoisted box**: a `fixed` box, or an `absolute` box without a positioned parent, that the runtime lifts out of the flow and draws on a page-wide layer.
- **Pinned box**: a `fixed` box that stays on screen while the page scrolls. New here.
- **Browser rules flag**: `wptCaptureMode` (iPhone), `LocalWptCaptureMode` + `LocalWptComposedMode` (Android). Off means the dark gallery's rules, on means browser rules.

---

## 1. What we build, in one picture

Today the code that lays out a whole page lives in the two test apps. An app that uses the library gets the dark gallery's rules (light grey text, extra padding, no browser margins). The page code moves into the libraries, and the test apps become users of it.

```
 TEST APP                                    YOUR APP
 ComposedCaptureCanvas (thin, stays)         StylePage  (new, public)
   - forced states, animation time             - finds its width and height
   - test tag, picture recording               - owns the scroller
   - backdrop second pass                      - pins fixed boxes
          |                                    - resets what the host leaks in
          |                                            |
          +--------------------+-----------------------+
                               v
                  StylePageCanvas(document, geometry)      <- one copy, in the library
                    1 rewrites of the root list
                    2 margins, padding, body box
                    3 flow of roots
                    4 hoisted layer behind / in front
                    5 cut at the page edge, white or body background
                               v
                        ComponentHost / renderer           <- not edited by the move
```

**The main rule: the test app and an app go through the same `StylePageCanvas`.** Otherwise the 1387 iPhone and 1375 Android results prove nothing about what an app shows. All differences are values in `StylePageGeometry`; there is no second path.

---

## 2. Public interface

Folder `Ri/Page/`, package `com.styleconverter.runtime.page` in `Ra/page/`. No such name exists in the repository today (grep).

| name | what it is | who uses it |
|---|---|---|
| `StylePageDocument` | a parsed document, made once, compared by identity | apps, test app |
| `StylePageAssets(fonts, images)` | the two folders the document's own fonts and pictures lie in; both optional | apps, test app |
| `StylePage` | the view / composable | apps |
| `StylePageScrolling` | `page` or `host(width, viewportHeight)` | apps |
| `StyleColorScheme` | `system`, `light`, `dark` | apps |
| `StylePageCanvas`, `StylePageGeometry` | the inner sheet and its numbers | test app only |
| `StylePageLayout` | pure arithmetic of section 4, no drawing | internal, unit tests |

"Test app only" is enforced: `@_spi(Capture) public` in Swift, `@RequiresOptIn annotation class StylePageCaptureApi` in Kotlin. Everything else that moves is `internal`.

### 2.1 Swift

```swift
public struct StylePageAssets: Equatable, Sendable {
    public var fonts: URL?; public var images: URL?
    public init(fonts: URL? = nil, images: URL? = nil)
    public static let none = StylePageAssets()
}
public final class StylePageDocument {
    public static func parse(_ json: Data, assets: StylePageAssets = .none) throws -> StylePageDocument
    public let canvasColor: Color          // for painting behind the safe area
}
public enum StylePageScrolling: Equatable { case page; case host(width: CGFloat, viewportHeight: CGFloat) }
public enum StyleColorScheme { case system, light, dark }
public struct StylePage: View {
    public init(_ document: StylePageDocument, scrolling: StylePageScrolling = .page, colorScheme: StyleColorScheme = .system)
}
```

Use:

```swift
struct TermsScreen: View {
    let page: StylePageDocument            // parsed once, outside body
    var body: some View {
        StylePage(page).background(page.canvasColor.ignoresSafeArea())
    }
}
```

### 2.2 Kotlin

```kotlin
data class StylePageAssets(val fonts: File? = null, val images: File? = null) { companion object { val None = StylePageAssets() } }
@Stable class StylePageDocument private constructor(/* … */) {
    val canvasColor: Color
    companion object { fun parse(json: String, assets: StylePageAssets = StylePageAssets.None): StylePageDocument }
}
sealed interface StylePageScrolling {
    data object Page : StylePageScrolling
    data class Host(val width: Dp, val viewportHeight: Dp) : StylePageScrolling
}
enum class StyleColorScheme { System, Light, Dark }
@Composable fun StylePage(document: StylePageDocument, modifier: Modifier = Modifier,
    scrolling: StylePageScrolling = StylePageScrolling.Page, colorScheme: StyleColorScheme = StyleColorScheme.System)
```

Use:

```kotlin
val page = remember(json) { StylePageDocument.parse(json) }
StylePage(page, Modifier.fillMaxSize().background(page.canvasColor).systemBarsPadding())
```

`parse` passes on the errors of the existing decoders (`Ra/core/ir/IRDocumentDecoder.kt:187`, `Ri/Models/IRWireV2Reader.swift:67`) unchanged: an unknown or missing version is an error, never an empty page.

### 2.3 The geometry (test app only)

| field | `capture(width = 390)` | app, `page` | app, `host(w, h)` |
|---|---|---|---|
| `width` | 390 | measured | w |
| `frame` | 16 | 0 | 0 |
| `minHeight` | 600 | visible height | 0 |
| `viewport` | `followsContentOnce` | `fixed(visible height)` | `fixed(h)` |
| `bottomEdge` | `open` | `cut` | `cut` |
| `pinsFixed` | false | true | false |
| `metrics` | `reference` | `device` | `device` |

- `followsContentOnce` is today's rule: the page is measured, the first settled height becomes the viewport and never changes. Right for one picture, wrong for a rotating phone.
- `open` is today's clip: cut left, top and right, but not at the bottom (`IcbClipBand` / `composedIcbClipBandPx`).
- `metrics` is a new environment value / CompositionLocal whose **default is `reference`**, today's behaviour. Only the app page sets `device`. So gallery and test app need no edit.

---

## 3. Rules shared by both platforms

1. **Flags.** `StylePageCanvas` switches the browser rules flag on itself and provides the document's keyframes. The defaults stay off. The test apps keep their own, now redundant, lines, because `tools/titan/mac-replay.test.mjs:98-115` compares them.
2. **Scroller.** In `page` mode the page owns one vertical scroller. The flow and all hoisted boxes scroll. Pinned boxes lie in a layer **outside** the scroller, so no scroll offset is read and nothing is redrawn while scrolling.
3. **Pinned or not.** A box is pinned only if all of these hold: `position: fixed`; it is already hoisted by today's rule (so it has an inset and no transformed or clipping ancestor); its `z-index` is absent or >= 0; the root has no clip path. Any other fixed box stays on the page layer, as in the pictures, and is logged.
   - Containing block of a pinned box: the visible area. Among themselves: today's order (z-index, then document order). The layer is clipped to the visible area and drawn above the page. Touches outside a pinned box must reach the page below.
   - Known limit: an absolute box with a higher `z-index` than a pinned box is still drawn below it.
   - iPhone: partition `split.hoisted` with `FixedHoist.isFixed` (`Ri/Renderer/FixedHoist.swift`) and reuse `FixedHoistOverlay` for the pinned half.
   - Android: `CanvasRootHoist.Host` (`Ra/layout/position/CanvasRootHoist.kt`, about 1013-1116) takes a filter for its collected nodes. `LocalActive` must stay true even when the filter leaves none; otherwise the box would be drawn a second time in the flow.
4. **Absolute boxes** without a positioned parent are placed against the first screen: viewport width x viewport height, at the top of the page. This is what CSS says; they scroll away. In `capture` the same formula gives the whole page, because there the viewport is the page.
5. **Bottom edge.** `cut` ends the page at the page height of section 4. An absolute box below that is cut and cannot be scrolled to. Sideways overflow is cut; there is no sideways scrolling.
6. **Reset of what the host leaks in**, in `StylePage` only: left-to-right direction and text scale 1 on both; on iPhone also font, line limit, alignment, line spacing, tint and text case back to defaults; on Android `LocalContentColor = Color.Black`. The last one is a fault neither study saw: list markers without a colour fall back to Material's `LocalContentColor` (`CRa:4912`, `CRa:5194`), so in an app with a dark Material theme they would be white on white.
7. **Text size.** Fixed at scale 1. On both platforms glyphs would grow while line boxes, margins and line breaking would not. This is an accessibility limit and must stand in the README of both libraries and in the doc comment of `StylePage`. A page zoom is the first follow-up.
8. **Colour scheme** drives media queries and `light-dark()` only; the page stays white with black text unless the document colours it. iPhone: `\.colorScheme`. Android: a changed copy of `LocalConfiguration` (`uiMode` night bits, and `screenWidthDp`), because `isSystemInDarkTheme()` and the media width at `CRa:1232-1239` read it. No renderer edit.
9. **Line height `normal` stays 1.25 times the font size, in apps too.** CSS leaves the value to the browser. The constant stands in many files, on both platforms, also outside the flag; switching some of them would misalign rows. The difference is at most 1 px on a heading line (Inter's own metrics give 29 instead of 30 at 24 px, 39 instead of 40 at 32 px).
10. **Drawn form controls, resize grip, bundled script fonts, installed named fonts**: the app shows what the tests show. Drawn controls take no input; documented.
11. **Fonts and pictures** of a document are installed once, when a page with that document appears, not in later evaluations of the body. The registries are process-wide, so only one document with its own fonts or pictures can be on screen at a time. Documents without own assets have no such limit and must not clear the registries of another page.
12. **Safe area**: the page never reads it. It draws in the bounds it is given; the host may paint `canvasColor` behind.
13. **Backdrop blur** needs a second drawing pass that only the test app drives. In an app the box is drawn without the blur, and logged.

### 3.1 The same refusals, with the same log keys

Log through the existing trackers (`Ri/StyleEngine/core/dynamic/PropertyTracker.swift:36`, `Ra/PropertyTracker.kt:90`), once per document and key.

| key | when | what happens |
|---|---|---|
| `page.fixed-not-pinned` | fixed box fails rule 3, or `host` mode | scrolls with the page |
| `page.sticky` | `position: sticky` | stays at its normal place |
| `page.backdrop-filter` | blur behind a box | drawn without blur |
| `page.body-box-unresolved` | body padding or min-height that is not a plain px value (or `vh` for min-height) | padding: today's behaviour; min-height: ignored |
| `page.body-max-width` | `max-width` on the body | ignored, as today |
| `page.assets-replaced` | a second page with own assets appears | the last one wins |
| `page.no-size` | width <= 0 or not finite | nothing is drawn |

`page` mode inside a parent with unlimited height: Android throws `IllegalStateException("StylePage needs a bounded height. Use StylePageScrolling.Host inside a scrolling parent.")`. iPhone cannot detect it (a `GeometryReader` silently becomes 10 pt high); the doc comment says so. This is the one place where the platforms differ.

---

## 4. The numbers

`StylePageLayout` holds this arithmetic as a pure function on both platforms. `StylePageCanvas` uses its results; unit tests check it without drawing.

```
f = frame, W = width; pad, mar = the body's px padding and margin; + means max(0, x)
icbWidth       = W - 2f                                  (icb = the box the page is laid out in)
flowWidth      = body px width (canvasBodyWidth rule), else icbWidth - padL - padR - marL+ - marR+
viewportHeight = fixed h,   or in capture: max(first measured height, 600) - 2f
bodyHeight     = max(bodyMin, padT + flowHeight + padB)   (box-sizing content-box: padT + max(bodyMin, flowHeight) + padB)
pageHeight     = max(minHeight, 2f + marT+ + bodyHeight + marB+)
clip band      = x from f to W - f; top f; bottom open, or pageHeight - f when cut
flow origin    = (f + marL + padL, f + marT + padT)       (negative margins move, they do not inset; as today)
```

The body counts as `border-box` unless it declares `content-box`, as `canvasBodyWidth` and the reference pictures do today.

### Example A: absolute and fixed boxes

```
body   margin 10; padding 20
.hero  height 100
.main  height 900
.tag   position absolute; right 10; bottom 10; 50 x 20
.bar   position fixed; left 0; right 0; bottom 0; height 48
```

| | capture 390 | app, `page`, 360 x 640 | app, `host(360, 640)` |
|---|---|---|---|
| layout width / flow width | 358 / 298 | 360 / 300 | 360 / 300 |
| page height | 1092 | 1060 (scrolls 420) | 1060 |
| viewport height | 1060 | 640 | 640 |
| hero x, y, w, h | 46, 46, 298, 100 | 30, 30, 300, 100 | same |
| main y, h | 146, 900 | 130, 900 | same |
| tag x, y | 314, 1046 | 300, 610, scrolls away | same |
| bar x, y, w, h | 16, 1028, 358, 48 | 0, 592, 360, 48 **on screen**, always | 0, 592, 360, 48 **on the page**, scrolls |

Working: capture page 32 + 10 + (20 + 1000 + 20) + 10 = 1092; tag y = 16 + 1060 - 10 - 20 = 1046; bar y = 16 + 1060 - 48 = 1028. App tag y = 640 - 10 - 20 = 610; bar y = 640 - 48 = 592.
Short variant (`.main` removed): `page` height 640; `host` height 10 + 20 + 100 + 20 + 10 = 160, so the tag at y 610 is cut there.

### Example B: `vh`, rotation, body minimum height, borders

```
body   margin 0; padding 20; min-height 100vh
h1     margin 0; font-size 32px; one line; line-height normal
.hero  height 50vh
```

| | 360 x 640 | after rotation, 640 x 360 | capture 390 |
|---|---|---|---|
| flow width | 320 | 600 | 318 |
| viewport height | 640 | 360 | 568 |
| h1 x, y, h | 20, 20, 40 | 20, 20, 40 | 36, 36, 40 |
| hero y, h | 60, 320 | 60, 180 | 76, 284 |
| body height | max(640, 400) = 640 | max(360, 260) = 360 | 364 (min-height ignored) |
| page height | 640, no scrolling | 360, no scrolling | 600 |

Border width (rule of `BorderPixelSnap`: down to whole device pixels, at least one): 1.5 px and 0.4 px become 1 and 1 with `reference`; 1.333 and 0.333 at density 3; at density 2.625 a 1 px border is 2 device pixels = 0.762 px.

Both examples and their numbers become a shared fixture, `tools/titan/fixtures/page-view/{a,b}.json` with `expected.json`, read by the unit tests of both libraries.

---

## 5. Steps

One commit per step and platform. Each can be tested and merged alone. "Moved" means `git mv` plus package line and visibility, no other edit. One heavy job at a time on this machine (the shared queue).

### Step 0, shared, by the coordinator, before the two copies are made

Two test files are touched by both platforms. Make them accept the old and the new place, so that the builders never edit the same lines:
- `runtimes/compose/src/test/.../RootFloatForestTest.kt:106` (Android path) and `:108` (iPhone path);
- `tools/titan/wpt-white-canvas.test.mjs` 169-210 (Android), 214-252 (iPhone).

Add the page-view fixture and draw the "before" pictures of all 1435 documents with this commit: Mac replay for iPhone, private emulator for Android. (No such base exists yet in the wave's folder.)

### Steps 1 to 4: the move. No picture may change. No line in `CRi` or `CRa`.

| step | iPhone | Android |
|---|---|---|
| 1 whole files | `Hi/ComposedRootInlineFlow.swift` (286 lines) + 3 tests | `UaBlockMargins`, `StaticEmMargins`, `ComposedRootInlineFlow`, `CanvasBodyWidth`, `NegativeRootGaps`, `HeadingRootEnd` (1375 lines) + `isOutOfFlowRoot` and inset helpers (`SCS:1141-1175`) + their tests |
| 2 resolvers | padding, background and root-rewrite chain of `Hi/CaptureCanvas.swift` 308-725 as extensions in `Ri/Page/` | `SCS:1205-1578` into two or three files + their tests |
| 3 the sheet | body (725-1125) becomes `StylePageCanvas`, constants unchanged | `SCS:1673-2302` becomes `StylePageCanvas`, constants unchanged |
| 4 geometry | constants become `StylePageGeometry.capture()`, the arithmetic of section 4 becomes `StylePageLayout` with its tests (without `bodyMin`, which comes in step 5); flag and keyframes set inside | same |

What stays in the test apps after step 3:

- **iPhone.** `ComposedCaptureCanvas(document:)` remains (the replay tool needs that name). Its body is `StylePageCanvas(…).modifier(DynamicCaptureHooks()).backdropCanvasRoot(pageFrame:)`, exactly the last two modifiers of today (1114-1123). So the order does not change.
- **Android.** `ComposedCaptureCanvas` remains between `ComposedCaptureView` and `CompleteView` (`ComposedFullHeightCapture…Test` reads that text). `StylePageCanvas` gets two slots: `recording: Modifier`, used at today's place (after the minimum height, before the background, `SCS:1883-1894`), and `onPlaced(coordinates)`, called at the end of today's callback (`SCS:1975-2000`). The Android study wanted to pass both through the normal outer `modifier`; that would change what is recorded.
- Forced states, animation time, test tag, picture recording, row trimming, backdrop pass order.

Order inside step 3 that must not change: iPhone stack, bottom pulls, flow width, padding + margin, negative offset, page frame, background half, overlay half, clip band, root image, canvas colour, root clip, viewport value, height latch, fill width. Android: width, minimum height, recording, root clip and background, root image, clip band, tag, callback.

**Merge steps 1 to 4 before any other work on root stacking.** Both float studies change exactly these places (`SCS:2241-2297`, `CaptureCanvas.swift:393`).

### Step 5: the body's own box (a real fault, section 6). Both platforms, one commit each.

### Step 6: document and assets

`StylePageDocument` and `StylePageAssets`; the test apps load through them. iPhone: the four Inter files (about 2.5 MB) move with `git mv` from the test app to `Ri/Resources/Fonts`; one function registers them, called by `StylePage` and by the test app's start, **not** by `StylePageCanvas` or `parse`. Reason: `FontFaceMatcher` takes another path when "Inter" is not registered, and package tests rely on that. `tools/titan/mac-replay.sh` must accept both folders. Android already ships Inter. Add Inter and Noto (both SIL OFL 1.1) to `THIRD_PARTY_LICENSES.md`, which names neither today.

### Step 7: `StylePage` for apps

Measured size, scroller, pinned layer, resets, colour scheme, refusals. Each test app gets one start option that opens a document in `StylePage` (`page` or `host`), so that real screens can be photographed.

### Step 8: device metrics

- Both: border snapping uses the real screen density when `metrics` is `device` (`CRi:950`, `CRa:911`).
- Android also: `system-ui` text uses the font's own metrics instead of Apple's numbers (`CRa:1418`, `CRa:9093`). iPhone needs no such change: there the system font is Apple's.

### Step 9: Android only, one commit each

1. Wrap width (`CRa:8094-8098`) is stored once and never renewed, so text would keep its old line breaks after rotation. Key it by a new `LocalStylePageWidth` (default null, constant in pictures). Check the row offsets at `CRa:4203` the same way.
2. Places that mix css px and device px. Confirmed: `HeadingRootEnd.kt`, `CRa:9084-9103`, the fallback in `VerticalRunIntrinsics`. Search for more.
3. How to find them: the test app gets a start option `captureDensity`. Draw all documents at density 2, shrink by 2, compare with density 1. Every box that moves by more than 1 css px is explained or fixed.

iPhone does the same comparison once with image scale 2; no fault is expected, because points are not pixels there.

### Step 10: finish, by the coordinator

Remove the old paths from the step-0 tests; test counts in README.md, CLAUDE.md, docs/STATUS.md and the runtime READMEs (`tools/visual/doc-staleness-check.sh` checks them: 124 tests move on Android, 18 on iPhone); limits of section 3 in both READMEs.

---

## 6. Step 5 in detail: the body's padding is counted twice

The converter emits the body as an empty component and the page's blocks as its **siblings**. The sheet pads the flow by the body's padding. But the empty body component is still drawn as the first block, with its own padding and minimum height. The margin has a rule against this (`withCanvasOwnedBodyMargin`), the padding has none.

Measured on this wave's pictures of ordinary pages (first row that is not background):

| page | body | Chrome | web test app | iPhone | Android |
|---|---|---|---|---|---|
| club-homepage-2008 | padding 10 | 26 | 46 | 46 | 46 |
| encyclopedia-entry-infobox | padding 12 14 24 | 33 | 69 | 71 | 70 |
| restaurant-menu | padding 12 | 28 | 52 | 52 | 52 |
| signup-form | min-height 100vh, padding by variable | 60 | 888 | 1509 | 1496 |
| news-article (control, no body padding) | none | 37 | 37 | 38 | 37 |

The surplus is exactly top + bottom padding (20, 36, 24). For `min-height: 100vh`, a very common line, a whole empty screen or more stands before the content. Neither study saw it, because only one of the 1435 scored documents has a body padding other than 0, and that one only on the left.

**Rule, only for a body component without children, text, generated text or a declared height:**
1. Remove from it each `Padding*` side whose px value the sheet has already used. Unresolved sides stay, as with the margin.
2. Always remove `MinHeight` / `MinBlockSize`. A px value, or `vh` of a **fixed** viewport, becomes `bodyMin` in section 4. In `capture` the `vh` value is ignored: there the viewport is measured from the page itself, and the page would push itself longer.
3. Do it beside the margin rule, **after** `PagePlacement.rewrite`. `PaintAfterLift.isEmptyBody` asks whether the body has padding; it must still see it.

Example: `body { padding: 20px }`, first block with `margin-top: 16px`: block at y 16 + 20 + 16 = 52 in capture, 36 in an app. Today it is 40 lower.
Refused: a body with children. The converter nests them only when the body has a height; padding is then handled by the box itself. 31 scored documents have such a body with a height of 200 px; not one may change.

The web test app has the same fault (`apps/web-harness/src/ui/ComposedCaptureGallery.tsx`, `resolveCanvasPadding` 509, `withCanvasOwnedBodyMargin` 678). It is a third, separate commit for the coordinator, not for the two builders.

---

## 7. Tests that pin old behaviour

| test | what it pins | change, and why it is right |
|---|---|---|
| `PagePlacementTests.swift`, `PagePlacementTest.kt:12-16`, `GridSoleItemTest.kt:67`, `FractionalStackTest.kt:87`, `RootFloatForestTest.kt:106,108` | that a call stands in the test app's file | new path. The meaning ("the page makes this call") is kept, and becomes true for apps as well |
| `wpt-white-canvas.test.mjs` 169-252 | background and padding code, exactly three white backgrounds | new path, same assertions |
| `HarnessLabelChromeSourceTest` 68-71 | uses `isOutOfFlowRoot` as the end mark of a text cut | another end mark; the tested code stays |
| iPhone `ComposedCanvasPaddingTests` 8, `ComposedCanvasIcbClipTests` 7, `ComposedRootInlineFlowTests` 3 | the sheet | move to the package. The clip test reads the file by `#filePath`, no longer as a copied resource |
| Android, 13 files, 124 tests | resolvers and stacking | move, unchanged; counted again: 124 |
| tests of the body-padding resolver | `padding` resolves to frame + px | **unchanged**: the resolver was right, the second owner was wrong. Step 5 only adds tests |
| `ComposedFullHeightCapture…`, `mac-replay.test.mjs`, `SeamReachabilityTest`, inbox tests | the test apps | must pass **without** an edit. If one fails, the wrapper was changed too much |

No test's expected number may change in steps 1 to 4. A builder who needs that has made a mistake in the move.

New tests, same names on both platforms: `StylePageLayoutTest` (examples A and B from the shared fixture), `StylePageBodyBoxTest` (section 6), `StylePagePinnedTest` (rule 3 with each refusal), `StylePageDefaultsTest` (flag and metrics are off outside a page), and one source test that `StylePage` and the test app both call `StylePageCanvas`.

---

## 8. What could go wrong, and the proof per step

| results today | why they stay |
|---|---|
| web 1396 | no file of the web runtime or web test app changes in the two builders' work. Only the separate commit of section 6 does; proof: all web pictures drawn again, 0 different |
| iPhone 1387 | the Mac replay draws all 1435 documents with the old and the new tree |
| Android 1375 | the private emulator draws all 1435 documents before and after |

| step | proof | passes when |
|---|---|---|
| 1, 2 | unit tests; Android and iPhone 1435 once for both | 0 different pixels |
| 3, 4 | the same 1435, plus on the iPhone simulator: the 48 documents with a backdrop filter, the 35 with a fixed box, the 2 with a root clip | 0 different pixels |
| 5 | 1435 and the 30 ordinary pages | 0 different scored documents; the three padding pages start within 2 px of Chrome's row; signup, expected near y 80 (its padding stays unresolved), no longer near 1500 |
| 6 | 1435 (8 documents have own fonts), package tests | 0 different pixels |
| 7 | 1435; screenshots of examples A and B in `page` mode at three scroll positions, after rotation, and in `host` mode | 0 different; box edges within 1 px of section 4 |
| 8, 9 | 1435 at density 1; ordinary pages at the phone's real density | 0 different at density 1; density-2 list explained |

Also after steps 4 and 9: the 136 committed pictures per platform with `BASELINE=1 ./test-all.sh`. They never use the page or the flag, so they move only if a default was changed.

Largest risks:
1. **iPhone, step 3**: one more view level can disturb the height latch, which feeds `vh` and the containing block of absolute boxes. The corpus has **no** document with a viewport unit, so 0 different pixels does not prove `vh`. Draw example B by hand before and after.
2. **iPhone, step 3**: the hooks must stay outside the sheet and inside the backdrop root. Hence the 48 backdrop documents on a real simulator; the Mac replay is not enough evidence for a second pass.
3. **Android, step 3**: position of the recording slot. A wrong place gives a picture without background, visible at once.
4. **Android, step 7**: a pinned box drawn twice or not at all (`LocalActive`, rule 3).
5. **All page-mode behaviour is outside the scored tests.** `ImageRenderer` cannot draw a scroll view, so `page` mode needs real screenshots; `host` mode can go through the replay.
6. When comparing an ordinary page with Chrome, use the same width, Inter, and the injected 1.25 line height. Otherwise font differences hide the layout.

---

## 9. Left out of this wave

| what | why |
|---|---|
| links | the address is not in the document format at all; needs converter, schema and three runtimes |
| `sticky` | 6 of the 30 ordinary pages use it, so it is the most useful next step, but it needs the scroll position inside the flow |
| following the phone's text size, page zoom | needs one scale for glyphs, line boxes and breaking |
| body padding in em, rem, % or variables; body `max-width` | same limit as today; the tests pin "do not guess". Matters on tablets; good first follow-up |
| dark page canvas, live backdrop blur, real form fields, the phone's own script fonts | each its own piece of work |
| reaching boxes below the page end, inner scroll areas | needs overflow measuring |
| assets per page, drawing only visible blocks | registries are process-wide; page length is not a known problem yet |
| line height from the font | rule 9 |
| renaming the flags | about 320 lines in files other lanes edit; pure cost now |

---

## 10. Where the studies disagree or were wrong

| question | iPhone study | Android study | decision |
|---|---|---|---|
| fixed boxes | layer outside the scroller | follow the scroll offset | outside: no redraw, no lag, same on both |
| text size | pin | follow the phone | pin: following it gives overlapping lines today |
| line height 1.25 | picture only, switch off | treated as normal | stays on (rule 9) |
| resize grip and drawn controls | leave on | grip off in apps | on: app equals test |
| picture recording | outside the sheet | through the outer modifier | iPhone outside (true today); Android a slot at today's place |
| picture-only switch | 7 lines | 3 lines | only border snapping, and `system-ui` metrics on Android |
| view name | `StylePageView` | `StylePage` | `StylePage` on both |
| tests to move, iPhone | 17 | - | 18: the clip test has 7, not 6 |
| marker colour in a dark app | - | not seen | rule 6 |
| body padding | not seen | not seen | section 6 |

Not verified: how large the unit mistakes of step 9 are on a phone; whether the double body box is the only cause on the signup page (its padding is a variable that the sheet cannot resolve); that a pinned layer lets touches through on both platforms without extra code.
