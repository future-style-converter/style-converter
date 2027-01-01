# com.styleconverter.runtime — the Android runtime

The Android runtime style engine: an AGP library module that turns Style
Converter IR into Jetpack Compose UI, one **Config / Extractor / Applier**
triplet per property under
`src/main/java/com/styleconverter/runtime/<category>/` (the canonical
33-category tree shared with `runtimes/web` and `runtimes/swiftui` — see
the repo-root `CLAUDE.md` for the per-property contract). The module has
no `settings.gradle` of its own: `apps/android-harness/settings.gradle.kts`
includes it as `:runtime` via an out-of-tree `projectDir`.

```bash
# from the repo root — needs JDK 21 + Android SDK
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
(cd apps/android-harness && ./gradlew :runtime:testDebugUnitTest)   # JUnit suite (5404 tests)
```

Rendered and screenshot-tested by [`apps/android-harness/`](../../apps/android-harness/)
via `./test-all.sh`.

## Show a whole page

`StylePage` shows a whole document as a browser would show the page: it lays it
out in the width it is given, scrolls it, and keeps `position: fixed` boxes on
screen. The test pictures are drawn by the same code (`StylePageCanvas`).

Parse the document once, away from the main thread and outside composition, and
catch the error: a broken document throws, and in composition that ends the app.

```kotlin
class TermsModel : ViewModel() {
    var page by mutableStateOf<StylePageDocument?>(null)
    var error by mutableStateOf<String?>(null)

    fun load(json: String, folder: File) = viewModelScope.launch {
        try {
            page = withContext(Dispatchers.Default) {
                StylePageDocument.parse(json, StylePageAssets(fonts = File(folder, "fonts"), images = File(folder, "images")))
            }
        } catch (e: IllegalArgumentException) {
            error = e.message
        }
    }
}

@Composable
fun Terms(model: TermsModel) {
    val page = model.page ?: return
    StylePage(page, Modifier.fillMaxSize().background(page.canvasColor).systemBarsPadding())
}
```

- **What `parse` throws:** an `IllegalArgumentException`. Text that is no
  JSON, or that has a field of the wrong type (`SerializationException` is one);
  a missing `irVersion` or one that this library does not read; a key it does not
  know at the top of the document, in a box or in `meta.attrs`. A CSS property it
  does not know is no error: it is left out and logged. A document without boxes
  is an empty page.
- **Fonts and pictures:** two folders on the device, each may be left out. The
  document names files by a path without a leading `/`; the file must lie under
  the folder at exactly that path: `src="css/shop/logo.png"` is
  `images/css/shop/logo.png`. PNG, JPEG, GIF, WebP, BMP, HEIF and AVIF are drawn;
  an SVG file is not. A picture written into the document (`data:`) needs no
  folder. A background picture is drawn from a `data:` address only. A missing
  file leaves its box empty; it is looked for again the next time the page is
  drawn. Decoded pictures are kept up to an eighth of the app's memory, at most
  64 MB. The `alt` text in `meta.attrs` is what a screen reader says.
- **In a list or scroller of your own:** `scrolling = StylePageScrolling.Host(width, viewportHeight)`.
  The page is then as high as its content; `fixed` boxes and backgrounds stand in the first
  `viewportHeight` of it and scroll with it. Without
  this, a page in a scroller throws: it needs a bounded height.
- **Dark theme:** `colorScheme` is what `prefers-color-scheme` answers; the default is the system's.
- **Rotation:** let your activity keep the page over it (`android:configChanges`), it lays itself out anew.
- **`position: sticky`** sticks in a page that scrolls itself, not in a scroller of your own, nor in a few
  layouts the log names (`page.sticky`).
- **Not supported**, each said once in the log (`page.*`): `backdrop-filter`, fixed boxes under others, two pages with files of their own at a time. Form controls are
  drawn but take no input, and links lead nowhere.
- **The text size of the phone's settings is not followed.** Give people who need larger letters another way to read a long text.

### Add the library to an app

It is a source module; nothing is published yet. In the app's `settings.gradle.kts`:

```kotlin
include(":runtime")
project(":runtime").projectDir = File(rootDir, "<this repository>/runtimes/compose")
```

and `implementation(project(":runtime"))` in the app module. It needs `minSdk` 24 and the
plugins and versions of the example,
[`apps/android-harness`](../../apps/android-harness/) (its `build.gradle.kts`), which
is a complete app.

### Make a document and its folders

The converter turns boxes with CSS declarations (its JSON input, see
`fixtures/visual-test.json`) into a document, `out/tmpOutput.json`:

```bash
./gradlew :converter:run --args="convert --from css --to ir -i <input>.json -o out"
```

`tools/titan/extract-fixture.mjs` makes that input from an HTML page. The steps for whole pages
are in `tools/titan/results/wave60-ordinary-pages/scripts/`. Copy the fonts and pictures that the
document names (`fontFaces`, `meta.attrs.src`) into the two folders under the same paths.
