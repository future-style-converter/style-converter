# look-3: blog-pull-quote-drop-cap, encyclopedia-entry-infobox, magazine-feature, pricing-plans, settings-screen

Paths are relative to the tree that was drawn (`w60/trees/pages`, same code as the repository).
RT-A = `runtimes/compose/src/main/java/com/styleconverter/runtime`, RT-I = `runtimes/swiftui/Sources/StyleConverterRuntime`.
Crops: `w60/look/s3/crop-<page>-0.png` / `-1.png` (Chrome, web, iPhone, Android). "Proven" = one value followed through fixture, IR and code.
The sheets were redrawn at 01:02; an earlier drawing without the pictures (img) is not counted here.

## Faults, heaviest first

| id | platforms | pages | weight | size | proven |
|---|---|---|---|---|---|
| inline-fold-refuses-border-box | both phones | blog, encyclopedia, magazine, pricing | 10 | small | yes |
| used-sizes-baked | all (seen on phones) | blog, magazine, settings | 9 | medium | yes |
| text-beside-float | both phones | blog, encyclopedia, magazine | 9 | large | partly |
| contentless-pseudo-boxes | all (seen on web) | pricing, blog, magazine | 7 | small | yes |
| table-grid-refuses-box-sizing | both phones | encyclopedia | 8 | small | yes |
| body-var-not-resolved | all | settings | 7 | small | yes |
| named-entities-missing | all | pricing | 7 | small | yes |
| flex-column-auto-width-no-stretch | Android | pricing | 7 | small | yes |
| svg-shapes-lost | all | settings, pricing | 6 | medium | yes |
| rem-radius-lost | iPhone | pricing | 6 | small | yes |
| text-align-needs-width | Android | pricing, encyclopedia | 6 | small | yes |
| generated-box-bridge-narrow | both phones | settings | 6 | medium | yes |
| body-padding-twice | all | encyclopedia | 5 | small | yes |
| checked-knob-transform | all | settings | 5 | small | yes |
| image-max-width-percent | Android | encyclopedia | 6 | small | yes |
| self-alignment-flag-leaks | Android | pricing | 5 | small | yes |
| caption-wrapper-too-wide | both phones | encyclopedia | 5 | medium | yes |
| display-table-box-with-blocks | Android | encyclopedia | 6 | medium | no |
| inline-flex-fills-line | iPhone | pricing | 4 | medium | yes |
| sans-and-georgia-replaced-by-inter | iPhone | pricing, encyclopedia, blog, magazine | 4 | small | yes |
| lang-lost-in-re-extraction | all | magazine, blog | 3 | small | yes |
| hyphens-auto-not-done | both phones | magazine | 2 | medium | no |
| italic-serif-measured-upright | iPhone | magazine, blog | 4 | small | no |
| small-caps-shrinks-capitals | iPhone | magazine | 3 | small | yes |
| drop-cap-too-low | Android | blog, magazine | 3 | small | no |
| stacked-run-keeps-space | Android | encyclopedia, magazine | 2 | small | yes |
| button-text-weight | iPhone | pricing | 2 | small | no |
| font-smoothing-lost | web | settings | 2 | small | yes |

## Details

**inline-fold-refuses-border-box.** Every link, bold word, `sup`, `code`, `small` stands on a line of its own. IR of encyclopedia: the link "Lantern" is `BoxSizing: BORDER_BOX` + color. `RT-A/typography/inline/InertInitialValue.kt:41` and `RT-I/StyleEngine/typography/inline/InertInitialValue.swift:35` call only `CONTENT_BOX` harmless, so `InlineSpanRing` answers "member-prop:BoxSizing" (`.swift:405`, `.kt` about 413), the paragraph is not joined and each piece is stacked. All five pages (and most of the web) say `* { box-sizing: border-box }`. The property does nothing to an inline box without width and height: let any value pass.

**used-sizes-baked.** `tools/titan/post-load-extract.mjs:204` and `:368-369` (`width/height: { requirePx: true }`) write Chrome's used width and height on every box as soon as a page goes through the browser (`:checked`, `::first-letter`). magazine: `p` has `Width 322, Height 184.406`, the page gives neither. With another font the text needs more lines: iPhone paints them over the next box (last paragraph over the footer in magazine and blog), Android cuts them (last paragraph and "Plan a visit" gone; the rule of the quote runs through the text).

**text-beside-float.** No text flows beside drop cap, pull quote, photo and infobox. The phones only have special cases (`FloatLooseText`, `FloatAvoidPlan`, `FloatClearance*`), refused by `pseudos` (`FloatLooseText.swift:30`, `.kt:36`), by `BoxSizing` (`FloatAvoidPlan.swift:217`, `.kt:206`) and by text in the float; none of them shortens the lines of a paragraph that carries links.

**table-grid-refuses-box-sizing.** `isPlainTrack` (`RT-I/StyleEngine/table/TableSpanGrid.swift:70`, `RT-A/table/TableSpanGrid.kt:70`) takes rows and row groups only when `Display` is their only declaration. IR: `tr` and `tbody` have `BoxSizing: BORDER_BOX`, so the table gets no column grid. iPhone: the values stand outside the 160 px frame. Android: the first cell fills the row, the second gets no width and its text blows the row up.

**contentless-pseudo-boxes.** `*::before { box-sizing: border-box }` has no `content`, so no box exists. `extract-fixture.mjs:11340-11381` and `:11914-11962` still write `_pseudo`, and `runtimes/web/src/renderer/PseudoNodeRenderer.ts:58-110` draws an empty `<span>`; in a flex box it is an item and takes a gap. pricing: cards 21 px lower (gap 1.25rem), feature text 8 px to the right; blog: title 10 px to the right, menu 6 px. On phones the bag switches off all rules that want `pseudos == nil`.

**body-var-not-resolved.** settings: `body { background: var(--bg) }` is in the fixture as it stands, the IR has `BackgroundImage: [{raw: "var(--bg)"}]` and `Color: var(--label)`; `:root { --bg }` is not on the wire. The page is white instead of #f2f2f7 and the white cards vanish. The other elements get computed values, the body does not (`post-load-extract.mjs:806` reads only its color).

**named-entities-missing.** `&euro;0`: `extract-fixture.mjs:3415` has Latin-1 and a few more names; `:3484` leaves the others as text.

**flex-column-auto-width-no-stretch.** pricing `main.plans`: column flex box, max-width 64rem, no width. `RT-A/core/renderer/ComponentRenderer.kt:6605` calls the cross size definite only with a declared width, `layout/flexbox/FlexCrossStretch.kt:178` then refuses the stretch: cards 1 and 3 are as narrow as their text. A block-level flex box in flow has a definite width.

**self-alignment-flag-leaks.** `ComponentRenderer.kt:6617` (also 6264, 6177) sets `LocalSelfAlignmentHandled = true` for the whole subtree of a flex box and nothing puts it back, so block children deeper down (`:1819`) no longer fill: `ul` rule and `display: block` buttons are narrow, even in the wide middle card.

**svg-shapes-lost.** Arrow, chevrons, check marks: the fixture has `_tag: svg / path` and nothing else; `REPLACED_SRC_TAGS` (`extract-fixture.mjs:5443`) and `widgetAttrsFor` (`:5337`) carry no `viewBox`, `d`, `stroke`.

**rem-radius-lost.** IR `BorderTopLeftRadius {original: {v: 0.5, u: REM}}`; `RT-I/StyleEngine/borders/radius/BorderRadiusExtractor.swift:95-130` knows percent and px, all else gives nil and square corners.

**text-align-needs-width.** `RT-A/core/renderer/ComponentRenderer.kt:8702` fills the line only for a declared width (`placeholderFillsParentWidth`, `:7340`); in an auto-width block the text box is as wide as its text and `center` has no room. Title, subtitle, toggle, footnote, "Classification", "Adult at rest" stand left. In magazine the same text is centred, because a width was baked there.

**image-max-width-percent.** `img { max-width: 100%; height: auto }` 240x300 in a 146 px cell: `RT-A/images/ReplacedImageContent.kt:192` resolves no percentage, the image keeps 300 px height while the box cuts the width: the face is stretched. iPhone is right.

**generated-box-bridge-narrow.** Switch knob: `RT-A/content/PseudoGeneratedBox.kt:138-205`, `RT-I/StyleEngine/content/PseudoBoxBridge.swift:114-165` refuse the whole box for `border-radius` (iPhone log: "::before declaration 'border-radius' is beyond the generated-box bridge").

**checked-knob-transform.** `:checked` is not in SUPPORTED_PSEUDO_CLASSES (`extract-fixture.mjs` about 5540, dropped at `:5806`); the browser pass writes computed values for elements only (`post-load-extract.mjs:1546`), not for `::before`, so `translateX(20px)` is lost.

**body-padding-twice.** encyclopedia: everything 36 px too low (12 + 24). The page canvas takes the body padding (`apps/web-harness/src/ui/ComposedCaptureGallery.tsx:1000-1003`, `CaptureCanvas.swift:556`, `ScreenshotCaptureScreen.kt:1408`), and the empty body component is drawn as first box with the same padding. For the margin this was solved (`withCanvasOwnedBodyMargin`, tsx:678, kt:1539), for the padding not.

**caption-wrapper-too-wide.** The infobox stands left, not right. `RT-I/StyleEngine/table/TableCaptionWrapper.swift` (and .kt) split it in wrapper + table; the file head says "the wrapper is as wide as its container, not as the grid": a full-width box cannot float right, and the caption is not centred over the table.

**display-table-box-with-blocks.** Contents box (`display: table` with a title div and a list): Android shows one entry in an empty box 250 px high. Place in the code not found.

**inline-flex-fills-line.** `RT-I/Renderer/ComponentRenderer.swift:1388-1392` excludes only `display: inline` and form controls / links (`InlineAtomFlow.isAtom`) from filling the width; `inline-flex` div fills. Compose has `AtomicInlineShrinkToFit`, iPhone has no twin.

**sans-and-georgia-replaced-by-inter.** `RT-I/StyleEngine/typography/font/FontFamilyExtractor.swift` (`isGeneric`) counts `ui-sans-serif` as generic, so `InstalledNamedFonts.faceName` stops before `system-ui`; its table lacks Georgia and Menlo. Inter is about 4 % wider: the pricing title and subtitle wrap.

**lang-lost-in-re-extraction.** `post-load-extract.mjs:1005-1009` builds `<html>` without its attributes, so `documentLanguage` finds nothing: magazine and blog have no `meta.lang`, settings has 59. Without a language `hyphens: auto` does nothing on web ("sin-gle").

**hyphens-auto-not-done.** With the language back the phones still do not hyphenate; iPhone log: "dictionary hyphenation unavailable".

**italic-serif-measured-upright.** Standfirst breaks "keep / old ship / lanterns burning.": lines are cut with one face (sheared upright serif) and painted with the real, wider italic (`ComponentRenderer.swift:6793` against `measurementFont`, about 6927).

**small-caps-shrinks-capitals.** `ComponentRenderer.swift` about 6800, `f.smallCaps()` makes small capitals of both cases.

**drop-cap-too-low.** The letter with line-height 0.85 / 0.9 stands 7 to 10 px too low on Android; likely the line box is not allowed below the font's own height. Not located.

**stacked-run-keeps-space.** `RT-A/typography/inline/StackedRunText.kt:18-21` leaves the leading space after an inline member. Goes away with the first repair.

**button-text-weight.** "Get started" is weight 600 in the IR and looks like 500 on iPhone; "Monthly", also 600, is right. Not located.

**font-smoothing-lost.** `-webkit-font-smoothing` is on the body component only (Generic, unmapped) and not in ROOT_INHERITED_TRIGGER_PROPS (`extract-fixture.mjs:9977`): text on web is bolder.
