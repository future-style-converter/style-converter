# StyleConverterRuntime — the iOS runtime

The iOS runtime style engine: a SwiftPM package (manifest at the repo-root
`Package.swift`, sources here) that turns Style Converter IR into SwiftUI
views, one **Config / Extractor / Applier** triplet per property under
`Sources/StyleConverterRuntime/StyleEngine/<category>/` (the canonical
33-category tree shared with `runtimes/web` and `runtimes/compose` — see
the repo-root `CLAUDE.md` for the per-property contract). `Models/` decodes
the IR, `Renderer/` (StyleBuilder + ComponentRenderer) builds the views.
iOS 16+, Swift 5 language mode.

```bash
# from the repo root — needs Xcode 26 (Swift 6.3 toolchain) or newer:
# Package.swift declares `// swift-tools-version:6.3`
xcodebuild test -scheme StyleConverterRuntime \
  -destination 'platform=macOS,variant=Mac Catalyst,arch=arm64'   # XCTest suite (3836 tests)
```

## Show a whole page

`StylePage` lays a whole document out as a browser does. Parse the document once,
outside the view's body, and catch the error: a broken document throws.

```swift
import StyleConverterRuntime
import SwiftUI

struct TermsScreen: View {
    let json: Data
    let folder: URL
    @State private var page: StylePageDocument?
    @State private var message: String?

    var body: some View {
        Group {
            if let page {
                StylePage(page).background(page.canvasColor.ignoresSafeArea())
            } else {
                Text(message ?? "")
            }
        }
        .task {
            let assets = StylePageAssets(fonts: folder.appendingPathComponent("fonts"),
                                         images: folder.appendingPathComponent("images"))
            // Off the main thread; the document may be handed over (it is Sendable).
            do {
                page = try await Task.detached { [json] in try StylePageDocument.parse(json, assets: assets) }.value
            } catch {
                message = "This page cannot be shown."
            }
        }
    }
}
```

- **What `parse` throws:** a `DecodingError`. Data that is no JSON, or that has a
  field of the wrong type; a missing `irVersion` or one that this library does not
  read; a key it does not know at the top of the document, in a box or in
  `meta.attrs`. A CSS property it does not know is no error: it is left out and
  logged. A document without boxes is an empty page.
- **Fonts and pictures:** two folders on the device, each may be left out. The
  document names files by a path without a leading `/`; the file must lie under the
  folder at exactly that path: `src="css/shop/logo.png"` is
  `images/css/shop/logo.png`. PNG, JPEG, GIF, WebP, BMP, HEIF, AVIF, ICO and TIFF
  are drawn; an SVG file is not. A picture written into the document (`data:`)
  needs no folder. A missing file leaves its box empty; it is looked for again the
  next time the page is drawn. Decoded pictures are kept up to 64 MB, the ones used
  last. The `alt` text in `meta.attrs` is what VoiceOver says.
- **In a scroller of your own:** `StylePage(page, scrolling: .host(width: w, viewportHeight: h))`.
  The page is then as high as its content; `fixed` boxes and backgrounds stand in the
  first `viewportHeight` of it and scroll with it. Without this, a page in a
  `ScrollView` is 10 points high, and the log says so (`page.no-height`).
- **Another document** in the same view starts at its top.
- **Dark theme:** `colorScheme` is what `prefers-color-scheme` answers; the default is
  that of the view around the page.
- **`position: sticky`** boxes stay in view while the page scrolls. They need the page to
  scroll itself: in a scroller of the app (`.host`) they stay at their normal place.
- **Limits, each named in the log (`page.…`):** a sticky box in columns, in vertical
  writing, in a line of text, under a zoom or in 3D stays at its normal place; what scrolls by
  itself inside a page is drawn at its start, and does not move; `backdrop-filter` is not
  drawn as such; two pages with files of their own at a time. Form controls are
  drawn but take no input, and links lead nowhere; what hangs below the end of the page
  is cut.
- **The text size of the phone's settings is not followed.** Give people who need larger
  letters another way to read a long text.

### Add the library to an app

It is a Swift package, its manifest at the root of this repository; nothing is
published yet. In Xcode: File, Add Package Dependencies, Add Local, and choose the
folder of this repository. In a `Package.swift` of your own:

```swift
.package(path: "<this repository>"),
// and in the target:
.product(name: "StyleConverterRuntime", package: "<name of that folder>"),
```

It needs iOS 16. [`apps/ios-harness`](../../apps/ios-harness/) is a complete app that uses it.

### Make a document and its folders

The converter turns boxes with CSS declarations (its JSON input, see
`fixtures/visual-test.json`) into a document, `out/tmpOutput.json`:

```bash
./gradlew :converter:run --args="convert --from css --to ir -i <input>.json -o out"
```

`tools/titan/extract-fixture.mjs` makes that input from an HTML page. The steps for whole pages
are in `tools/titan/results/wave60-ordinary-pages/scripts/`. Copy the fonts and pictures that the
document names (`fontFaces`, `meta.attrs.src`) into the two folders under the same paths.

Rendered and screenshot-tested by [`apps/ios-harness/`](../../apps/ios-harness/)
via `./test-all.sh` (or `./test-ios.sh` for iOS alone).

Wave 8 (#35/#36): `@keyframes` animations and state-flip transitions
execute in **property space** — pure state-at-t math in
`StyleEngine/animations/` (`AnimationDriver` phase arithmetic,
`KeyframeInterpolator` per-segment easing + tier interpolation,
`AnimationResolver`/`TransitionResolver` glue) driven by
ComponentRenderer's TimelineView clock or the pinned
`CAPTURE_ANIMATION_TIME` hook (`schema/spec/07-animations.md` §5,
`docs/DYNAMIC_CAPTURE.md` §4). `background-image: url(...)` raster
layers (data URIs, local files) now paint with background-size /
-position / -repeat honored (`StyleEngine/background/BackgroundURLImage`
+ the pure `BackgroundImageGeometry`); remote http(s) URLs stay a
defined, logged no-op for capture determinism.
