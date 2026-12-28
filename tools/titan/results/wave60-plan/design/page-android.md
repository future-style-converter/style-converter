# A public page view on Android: what moves, what stays, what is missing

State read: branch `campaign/wave60`, commit 1737cfa72. Nothing was built or run. Statements are read from the code unless marked "inferred" or "not checked".

Short names used below (repository root = `<repo>`)

| Short | File |
|---|---|
| H/ | `apps/android-harness/app/src/main/java/com/styleconverter/test/screenshot/` |
| HT/ | `apps/android-harness/app/src/test/java/com/styleconverter/test/screenshot/` |
| R/ | `runtimes/compose/src/main/java/com/styleconverter/runtime/` |
| SCS | `H/ScreenshotCaptureScreen.kt` (2579 lines) |
| CR | `R/core/renderer/ComponentRenderer.kt` (9695 lines) |

## 0. The result in short

1. A real app that calls `ComponentHost.Render` today does not get browser rules. It gets the rules of the dark test gallery: light grey text, 4 dp text padding, a 50x30 minimum box, border-box sizing, line height 1.2, no default margins of `p`, `h1`, `ul`. Both flags that switch on browser behaviour default to false, and only SCS:587-590 sets them.
2. The capture flag is misnamed. Of 103 reads in the library, 89 switch on normal browser behaviour, 5 are for pictures only or dead, 9 need a decision (section 3).
3. The move needs no edit in the renderer. Everything the page assembly calls is already public, because the test app is another Gradle module.
4. The move is not enough for an app. Must be fixed before it is announced as usable: borders forced to scale 1, `fixed` boxes that scroll away, state shared by the whole process, a stale wrap width after rotation, and css px mixed with device px. All captures run at density 1 (`test-all.sh:983-984`: 390x844, 160 dpi), so **no test can see the unit mistakes today**.

## 1. What must move

### 1.1 Six whole files

All are pure functions plus small modifiers. None touches the capture code. They import only public library symbols.

| File in H/ | Lines | Content | Note |
|---|---:|---|---|
| `UaBlockMargins.kt` | 690 | default margins of root blocks, margin collapse between roots (:161, :175, :214), root plan (:610), paint order of lifted roots (:470), hoist band (:336) | needs `isOutOfFlowRoot` from SCS:1141 (used at :633) |
| `StaticEmMargins.kt` | 197 | `em` margins of roots | uses MarginExtractor, MonospaceUAFontSize |
| `ComposedRootInlineFlow.kt` | 285 | root-level inline boxes in one line (:86, :134, :162, :178, :225) | density handled |
| `CanvasBodyWidth.kt` | 72 | declared width of `body` | |
| `NegativeRootGaps.kt` | 72 | negative gaps between roots | |
| `HeadingRootEnd.kt` | 59 | rounds the end of a heading root | mixes device px and css px, see 3.4 |

The iPhone library already holds its twins of most of these: `runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/spacing/{UABlockMargin,StaticEmMargins,CanvasBodyWidth,ComposedRootStack}.swift`. So the Android move also makes the two trees alike again.

### 1.2 Parts of ScreenshotCaptureScreen.kt

| Part | Lines | Depends on |
|---|---|---|
| `CaptureCanvasFrame` (16 dp), `CanvasPadding`, `CanvasMargin`, minimum height | 1205, 1219-1238, 1245-1272, 1283 | constants of WptCaptureMode / WptComposedGeometry |
| Canvas and page background | 1314, 1346, 1362 | `composedCanvasBackground`, `containmentBlocksCanvasPropagation` |
| Body padding, body margin | 1408, 1471, 1490-1522, 1537 | MarginExtractor, table display names |
| `composedCanvasRoots`: root background, table body, root floats, single grid item, root control line | 1563-1578 | RootBackgroundPropagation, TableBodyForest, RootFloatForest, GridSoleItem, RootControlLine |
| `PagePlacement.rewrite` (static position and paint order of lifted boxes) | 1622 | `R/layout/position/PagePlacement.kt` |
| Body of `ComposedCaptureCanvas` | 1673-2302 | below |
| Load a document: decode, fonts, images, slot composition, backdrop check, keyframes | 295, 305, 319, 320, 328-329, 339 | IRDocumentDecoder, DocumentFontRegistry, DocumentImageRegistry, SlotComposer, BackdropPassCoordinator |
| Two-pass driver of `backdrop-filter` | 489-509, 562 | BackdropPassCoordinator |
| Setting of the two flags | 587-590 | |

Inside `ComposedCaptureCanvas`:

- Modifier chain, in this order: width, minimum height, draw into a layer (:1883), root clip-path and background (:1913), root background image (:1930), clip band (:1959), test tag (:1974), position callback (:1975-2000). The callback does two things: it publishes origin and size to the backdrop coordinator (the library needs that), and it freezes the viewport height (picture only).
- Values for the tree (:2016-2066): `LocalContainingBlock`, `LocalRenderSurfaceWidthPx`, `LocalComposedViewport`, `FractionalStack.LocalSlots`, `LocalForcedStates`, `LocalDocumentKeyframes`, `LocalForcedAnimationTime`.
- `CanvasRootHoist.Host` (:2093), the layer for boxes lifted out of the flow.
- The column of roots (:2140), `renderRootAt` (:2164), two loops (:2241, :2251).

### 1.3 Visibility

There is no `explicitApi` in the library. Everything used is public today only because the test app lives in another module. After the move the page view is the only caller of at least these, and they can become `internal`: `PagePlacement`, `TableBodyForest`, `RootFloatForest`, `GridSoleItem`, `RootControlLine`, `RootBackgroundPropagation.canvasModifier`, `CanvasRootHoist`, `rootCanvasClipShape` (`R/effects/clip/RootCanvasClip.kt:116`), `composedRootHoistBand` (CR:386), `documentDeclaresBackdropFilter`. Do that at the end of the wave, in its own commit; it is not needed for the move.

`isOutOfFlowRoot` (SCS:1141) stays public in the library: the per-component capture (SCS:1078-1125) also calls it.

### 1.4 Tests

Move with the code, 13 files in HT/ (124 tests):
CanvasBodyWidthTest 6, ComposedCanvasIcbClipSourceTest 4, ComposedCanvasMarginTest 10, ComposedCanvasPaddingTest 7, ComposedCanvasRc1ZOrderSourceTest 4, ComposedCanvasRootBackgroundTest 9, ComposedCanvasTableBodyTest 1, ComposedRootInlineFlowTest 9, DisplayNoneRootStackTest 2, HeadingRootEndTest 2, NegativeRootGapsTest 1, StaticEmMarginsTest 18, UaBlockMarginsTest 51. (Counts are lines matching `@Test`.)

Stay: AtomicPngTest, TitanInboxTest, HarnessLabelChromeTest, HarnessLabelChromeSourceTest, DependsOnBackdropTest, ComposedFullHeightCaptureTest. Split or decide: OutOfFlowAnchorTest (part about `isOutOfFlowRoot`), WptCaptureModeTest (tests a library function already).

**Tests and tools that read the source text of SCS and break on a move**

| Where | Lines |
|---|---|
| HT/CanvasBodyWidthTest | 62-67 |
| HT/ComposedCanvasIcbClipSourceTest | 46-111 |
| HT/ComposedCanvasRc1ZOrderSourceTest | 51-106 |
| HT/ComposedCanvasRootBackgroundTest | 231-248 |
| HT/ComposedFullHeightCaptureTest | 63-150 |
| HT/HarnessLabelChromeSourceTest | 48-177 |
| library tests: SeamReachabilityTest (starts its walk at the file named ScreenshotCaptureScreen.kt; still works as long as SCS calls the page view), FractionalStackTest:87, RootFloatForestTest:106, PagePlacementTest:12, GridSoleItemTest:67 | |
| `tools/titan/wpt-white-canvas.test.mjs` | from 172 |

Also name the moved files: `tools/visual/doc-staleness-check.sh`, `label-chrome-tripwire.test.mjs`, docs/BACKLOG.md, docs/STATUS.md, `schema/spec/04-metadata-fields.md`, test counts in the README.

## 2. What is only for taking pictures

### 2.1 Stays in the test app

- Taking and saving: PixelCopy (SCS:658), `captureComposedLayer` (:712), `isCapturableLayerSize` (:741), waiting times, inbox loop, `ScreenshotManager.kt`, `TitanInbox.kt`, `AtomicPng.kt`.
- The per-component canvas `CaptureView` / `CaptureCanvas` (:783-1133): 390 wide, 16 dp padding, #1A1A2E, label.
- `flattenComponents`, `parentCreatesContext`, `dependsOnBackdrop` (:2402-2544).
- Start options of MainActivity, the 390x844 phone frame, and the `verticalScroll` at :1617 that only serves to give the page unlimited height.

### 2.2 Becomes a parameter

| Parameter | App | Test app (value of today) |
|---|---|---|
| Width | width the host gives | 390 |
| Frame around the page | 0 | 16 dp. Used by body padding, clip band, origin of lifted boxes, root clip shape, background image, `publishCanvasSize` |
| Minimum height | viewport height, or 0 inside a list | 600 |
| Viewport height | real height, given by the host | follows the content once, then frozen (:1701-1716, :1995-1999) |
| Forced state, forced animation time | none, live | from start options; the two channels exist in the library |
| Border rounding scale | screen density | 1 |

**Proposal: no picture code in the library.** Drawing into a layer, the test tag and the freeze callback go through the ordinary `modifier` of the page view, which is outermost. The size is the same there, so the recorded picture should be the same (inferred; prove it with pictures). One detail must survive: the recording block reads `BackdropPassCoordinator.current.pass` (SCS:1883 ff.), so that the layer is recorded again when the second backdrop pass starts. The test app therefore needs a readable pass or "ready" state from the page. The part of the callback that publishes origin and size to the backdrop coordinator stays in the page.

**The clip band is not only for pictures.** With frame 0 it cuts at the left, right and top edge of the page, as a browser window does. Its lower edge is open by 1,000,000 px. In an app, content that overflows the page at the bottom would therefore paint over whatever the host puts below. The page must either count that overflow in its height or cut there.

## 3. The capture flag in the library

### 3.1 Count

103 reads of `LocalWptCaptureMode` (77), `LocalWptComposedMode` (22) and `LocalComposedViewport` (4), comments, imports and definitions left out. 91 of them are in CR. About 150 further lines only hand the value on as a parameter.

| Group | Reads |
|---|---:|
| Normal browser behaviour, right in an app | 89 |
| Only for a picture | 3 |
| Dead code (switch `MECHANISM_ENABLED` is off) | 2 |
| Unclear, needs a decision | 9 |

The first group in words: content-box sizing; percentages against the containing block; blocks fill the width; no 50x30 minimum and no 4 dp text padding; default styles and margins of HTML tags; tables, floats and clearance, columns, inline boxes, vertical writing; static position, insets and auto margins of positioned boxes; inherited colour, black text, `line-height: normal`; line breaking and line box rounding; no made-up name as text; fieldset frame; viewport units. I read the code around nearly all of them. Table details at CR:3078-3154 and CR:7688 were read less closely.

### 3.2 Only for a picture

| Place | What it does | What an app needs |
|---|---|---|
| CR:911 → `R/borders/sides/BorderPixelSnap.kt:21-22` | borders are rounded as if one css px were one device px | the real density |
| CR:8094-8098, written at CR:9169-9172 | the rule (browser-like line breaking) is right, but the available width is stored once and never again | store it again when the width changes; stale after rotation today |
| CR:1418 → `R/typography/SystemUiLine.kt` | gives `system-ui` text the line height of Apple's SF font, because the reference pictures come from a Mac | the metrics of the font the phone draws. Same at CR:9093-9095 (inside a read that is otherwise right) |
| CR:6552, CR:6833 | dead | remove |

Library helpers that contain picture numbers and must take them as parameters: `R/core/renderer/WptCaptureMode.kt`:191 (frame), 214, 266-278, 287, 304; `R/core/renderer/WptComposedGeometry.kt`:49 (600), 92, 121, 161.

### 3.3 Unclear

| Place | Question | My proposal |
|---|---|---|
| CR:7833 (`WptCaptureMode.kt:110`, `:128`) | default line height 1.25, measured from Chromium with the bundled Inter font. Same constant: `LhUnitLineHeight.kt:110,116`, `LineClampCap.kt:134`, `LineBoxChildMetrics.kt:79`, `LineClampCapResolve.kt:86`, `HeadingRootEnd.kt` | keep; Inter is the bundled default font |
| CR:4902, 5267, 5341, 5448, 8042 | Arabic, Armenian, Bengali, Hebrew and Khmer text uses bundled fonts instead of the phone's; regular weight only | keep in wave 60, so that app = test; make it an option later |
| CR:3755 | form controls are drawn as a picture of Chromium's control; nothing can be typed or ticked | keep the look, document "not interactive"; real controls are separate work |
| CR:1952 | the content of an `overflow: auto` block gets its full height and is cut. Only flex rows and columns really scroll (CR:2984, CR:3025) | an app needs real scrolling; separate work |
| CR:4203 | list row offsets are remembered under component ids | check that they are renewed when the document changes |
| `R/StyleApplier.kt:350` (gets the flag as a parameter, not counted) | draws the resize grip; nothing can be dragged | off in an app |

### 3.4 Right rules, wrong units when density is not 1

- CR:9084-9103 with `UprightLineMetrics.kt`: the advance is in css px, the line height in device px.
- `VerticalTextFlowLayout.kt:175-179` → `VerticalRunIntrinsics.kt`: the fallback limit is in css px, compared with measured device px. Neither file converts.
- `H/HeadingRootEnd.kt`: same mix. Estimated error 1 to 2 device px.
- To review, because they measure or draw without any conversion (being on this list is not proof of a mistake): VerticalBlockFlowLayout, FitContentSqueeze, CalcSizeLayout, CalcSizeMinLayout, ZeroHeightOverflow, TableBoxTree / ColumnText, MulticolFloatStrip*, MulticolCloneMeasure, VerticalMulticolMeasure, FlexAutoMinSize, PositionedParentRtlOrigin, PositionedAncestorAnchor, VerticalBlockStartChild, EmptyInlineBox, RubyLine, UnbreakableInlineOverflow, PercentWidthOverflow.

One cheap test finds most of this at once: draw some pages at density 1 and at density 2, scale down, compare. This is the most valuable new check of the wave.

## 4. What a real app needs beyond the move

| Need | Today | What to do |
|---|---|---|
| **Width** | Without the page, falls back to the screen width (CR:1235). `R/spacing/SpacingResolve.kt:45-46` has 390x844 fixed for viewport units in spacing, and no caller passes other values | page measures the space it gets and passes it down; hand the real viewport to SpacingResolve |
| **Viewport height** | read by every component (CR:1381), so a change redraws the page | host passes it. In a scroller the page is offered unlimited height and cannot know it |
| **Scrolling by the host** | works as a tall box. The whole column is built at once, nothing is lazy | acceptable for a first version; say so in the docs |
| **`fixed`** | `R/layout/position/CanvasRootHoist.kt:1013-1116` puts fixed boxes and page-anchored absolute boxes in one layer at the top of the page, so fixed boxes scroll away | split the two; move the fixed ones by the scroll offset when placing, not when composing |
| **`sticky`** | not implemented. `StickyPositionWrapper.kt` has no caller, `PositionLayoutApplier.kt:85-89` does nothing | separate work; needs the same scroll offset |
| **Safe area** | nothing in the library | host pads, or a `contentPadding` parameter; no automatic insets |
| **Dark mode** | the system setting is read at CR:1239 and `FormStylingApplier.kt:256`; it drives media queries and `light-dark()`. The page stays white with black text, as in a browser, unless the page declares otherwise. No way to override | parameter `colorScheme`; both places read one value |
| **Text size setting** | not mentioned in the library. Text grows (`sp`), but margins, `em` boxes, line boxes and `ch` do not, so text overlaps or is cut | in the page set the font scale to 1, and offer `textScale` that multiplies font sizes before layout. Fixing the scale at 1 with no `textScale` would be an accessibility loss: ship both together |
| **Links** | the document has no link target: `IRAttrs` (`R/core/ir/IRModels.kt:115`) has no such field, and neither the converter sources nor the schema define one (search for `href`). `StateHandler.kt:140` adds a click handler that does nothing and swallows taps | needs a new field in the document format, so all three platforms and the schema. Not part of a mechanical move |
| **Several pages on one screen** | shared by the whole process: `BackdropPassCoordinator.current` (:191), `DocumentFontRegistry` (:123), `DocumentFontTypefaces` (:43), `DocumentImageRegistry` (:172, :183), `BorderPixelSnap.scale` (:17), `GapDecorationHook.kt:98` (keyed by component id), `ChUnitMetrics.kt:89`. The second document replaces the fonts and images of the first; equal component ids collide | give each page its own font, image and backdrop objects through a CompositionLocal. Until then allow one page at a time and state it |
| **Rotation, resize** | stale wrap width (CR:8095), frozen height, `remember(roots)` without width | fix the first; the second disappears with a real viewport |
| **`backdrop-filter` live** | two passes, driven by the test app. In the first frame such elements draw nothing. The snapshot is not renewed on scroll, animation or change of content | the page drives the passes and repeats them on size or content change; reports "ready" for the test app |
| **Recomposition cost** | `IRComponent` (:336) compares by content, so `remember(roots)` compares whole trees when the object is a new one. Line box rounding and pre-breaking need a second frame, so the first frame can move by a pixel | one prepared-document object, compared by identity |
| **Overflow** to the right or below | not reachable by scrolling | see clip band, 2.2 |

## 5. How the gallery and the per-component pictures stay the same

`tools/visual/baseline` holds 136 Android pictures (136 per platform). They come from the per-component capture (`CaptureCanvas`). The gallery on screen (`apps/android-harness/.../ui/ComponentListScreen.kt:163,489`) has no committed pictures. Both call `ComponentHost.Render` directly, with both flags false.

Four rules keep them identical:

1. `CaptureView` and `CaptureCanvas` do not move and do not use the page view.
2. The defaults of the two flags stay false. Only the page view sets them to true.
3. The per-component WPT run (first flag true, second false) keeps setting its flag itself in the test app.
4. The renderer is not edited in the move commits.

Consequence to state openly: `ComponentHost.Render` alone keeps the gallery rules. Apps must use the page view. Its documentation should say so.

**Proof after each move commit** (one heavy job at a time)

1. Library and app unit tests.
2. `BASELINE=1 ./test-all.sh` for the 136 pictures.
3. All 1435 WPT documents drawn before and after on Android: 0 different pixels.
4. The 30 ordinary pages: 0 different pixels.
5. One per-component inbox run: 0 different pixels.

Steps 2 to 5 once per pushed group of commits is enough if each commit passes step 1.

## 6. Conflicts, and keeping the move mechanical

**Files changed in each of the last four waves** (#185 to #188): CR (182 to 832 changed lines a wave), `R/StyleApplier.kt`, `H/ScreenshotCaptureScreen.kt`, `H/UaBlockMargins.kt`, `R/layout/RootFloatForest.kt`, `R/sizing/SizingApplier.kt`, `R/typography/UAElementFontRule.kt`, the `R/typography/inline/` group. Every wave also touched or added a root-stacking file in H/.

So the conflict is in H/, not in the renderer. **The move must be the first merge of the wave, and lanes that change root stacking start after it.**

| Commit | Content | Touches CR? |
|---|---|---|
| 1 | `git mv` of the six files and their tests to `R/page/`; change only package, imports, test paths | no |
| 2 | cut the resolvers of SCS:1205-1578 into 2 or 3 files in `R/page/`, text unchanged | no |
| 3 | body of `ComposedCaptureCanvas` to `R/page/`, parameters set to today's values, modifier order unchanged; test app calls it | no |
| 4 | loading and backdrop driver into a prepared-document object | no |
| 5 | public view for apps: frame 0, real viewport | no |
| 6 and on | one fix per commit: border scale, wrap width, units, `system-ui` metrics, fixed boxes, state per page | yes, few lines each |

Further rules

- Do not rename `LocalWptCaptureMode` in this wave. CR mentions the flags on 108 lines, and a rename collides with every other lane. Rename after the last lane is merged.
- Do not tidy moved code. A reviewer should see pure moves (`git diff -M`).
- Update the source-text tests (1.4) in the same commit as the lines they read.
- Commit 6 and on: border scale and wrap width change nothing at density 1 and constant width, so the pictures must still be identical. That is their proof of no harm; the density-2 check is their proof of use.

**Sketch of the public surface**

```kotlin
val document = rememberStyleDocument(json, fontsDir, imagesDir)

StylePage(
    document = document,
    modifier = Modifier,
    viewport = StyleViewport.FromHost,   // or an explicit size when inside a scroller
    scrollState = null,                  // lets fixed boxes stay in place
    colorScheme = StyleColorScheme.System,
    textScale = 1f,                      // default: open question 2
    onReady = {},
)
```

The test values (frame, minimum height, viewport that follows the content, forced state, animation time, border scale) go in one separate options object marked `@RequiresOptIn`. `onLinkClick` comes when the document carries link targets.

## 7. Suggested scope, open questions, limits of this study

**Suggested for wave 60:** commits 1 to 5; then border scale, wrap width, `system-ui` metrics, units, real viewport, dark mode parameter, text scale, density-2 check. **If there is room:** fixed boxes, state per page. **Later:** sticky, links, scrolling of block boxes, real form controls, lazy roots.

**Decisions needed**
1. Bundled script fonts in apps: keep (app = test), or use the phone's fonts?
2. Text size setting: should the page follow the phone by default? I would say yes, once `textScale` works.
3. One page at a time in the first version, or state per page first?
4. Overflow at the bottom: count it in the page height, or cut it?

**Not checked:** size of the unit mistakes on a device; whether the row offsets at CR:4203 survive a document change; how the web and iPhone studies name the parameters (they should match).
