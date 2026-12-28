# look-6: contact-corporate, greenfold-landing, order-confirmation-email, property-listings, weather-forecast

Read from the code only (nothing built or run). All five pages were looked at again on the redrawn sheets (01:02), so
the photos missing on the phones in the first sheets were the wrong image folder and are not in this list.
R = runtimes/web, compose/.../runtime, swiftui/.../StyleConverterRuntime. X = tools/titan/extract-fixture.mjs.
"proven" = the value was followed through fixture, IR and code. No repair was tried.

## Page reader (all platforms)

| id | weight | pages | cause | repair |
|---|---|---|---|---|
| custom-properties-dropped | 10 | greenfold, property | X:1437 (rules), :6983, :7816 (inline) skip `--x`; nothing substitutes var(). `--brand:#2f7d4f` gone, IR holds `BackgroundImage raw var(--brand)` | keep custom properties in the cascade, inherit, substitute with fallback |
| size-attributes-ignored | 9 | order | X:5463 replacedSrcFor carries `src` only; `width=60 height=60` lost, 300 px natural picture drawn | HTML 15.4.3: width/height attributes as presentational hints |
| svg-content-dropped | 8 | greenfold, property, weather | X:5354/:5463 carry attributes for a few tags only; `svg`, `path`, `use` arrive with a tag and nothing else | serialise inline svg (symbols, currentColor resolved) as a picture |
| table-presentational-attributes | 7 | order | X:11040 knows border/cellpadding/cellspacing only | HTML 15.3.8/15.3.9: width, align, valign, bgcolor |
| empty-pseudo-boxes | 7 (seen on web) | greenfold, property | X:11381 and :11962 emit ::before/::after without `content`; web draws them (NodeRenderer.ts:293) and they become flex/grid items | no pseudo without a `content` other than none/normal |
| named-entities | 6 | greenfold, order | X:3415 has Latin-1 and a few names | full HTML table |
| bold-lost-in-br-text | 3 | order | phrase-runs.mjs:16 refuses bold ranges when the text has `_runs`; phrase-styles.mjs:57 then drops them (extract.log says so) | ranges per run, or `<strong>` children the phones fold |
| code-font-lost | 2 | contact | phrase-styles.mjs:14 knows bolder and italic only | font family and size in the ranges |

## Runtimes

| id | weight | platform | pages | cause | repair |
|---|---|---|---|---|---|
| relative-units-in-grid-tracks | 9 | all | weather | IR `{"original":{"v":3.5,"u":"REM"}}`; web _grid_shared.ts:17-47 and GridExtractor.swift:141 drop the track, GridRenderer.kt:1147 drops the template | common length reader for tracks |
| android-wrap-percent-items | 8 | Android | contact | FlexWrapLayout.kt:127 hypothetical size = max-content, :177-178 measured with that as maximum, so 50 % is half of the content | resolve width / flex-basis percent against the line first |
| iphone-grid-keyword-tracks | 7 | iPhone | contact | GridExtractor.swift:142 wants an object; `"max-content"` is a string | read auto/min-content/max-content and flat minmax |
| box-sizing-refuses-inline-fold | 7 | phones | contact, weather | InertInitialValue.kt:41 / .swift:35 accept CONTENT_BOX only | inert on an inline box for every value |
| android-block-grid-hugs | 7 | Android | weather, greenfold | GridRenderer.kt:109-121 definite only with a declared Width; repeat(auto-fit, minmax()) not read (:1204) | block-level grid takes its container's width |
| table-cell-display-block | 7 | phones | order | TableContentsFixup.kt:161-162 and .swift:210/224: only div/p count as blocks, `td {display:block}` is refused, the row gets no anonymous cell | accept every tag |
| grid-items-not-stretched | 6 | phones | weather, greenfold | GridStretchWidth.swift: empty items in px columns only; GridRenderer.kt:284-296 no inline fill | css-grid-1 6.2 stretch |
| iphone-text-width-in-flex-item | 6 | iPhone | greenfold | ComponentRenderer.swift:3367-3382 breaks lines at the containing block (318 px), not at the item's share | break at the flex item's used width |
| android-chips-full-width | 6 | Android | property | ComponentRenderer.kt:7064 sends `ul` to the plain FlowRow (:2829), whose items take the block fill (:1838) | mark the items as flex items; only a list that has markers is refused |
| android-auto-margin-hugs | 6 | Android | greenfold, contact | MarginApplier.kt:290-293 wraps to content for `margin:0 auto`; BlockFillMaxWidth.kt:37 leaves these out | auto width: fill up to max-width, then centre |
| text-align-needs-declared-width | 6 | phones | greenfold, order, weather | ComponentRenderer.kt:8703 + :7341 and ComponentRenderer.swift:5213 fill the text only with a declared Width | a block's text line fills the block |
| android-flex-basis-indefinite | 5 | Android | weather, contact | flexLineSpec, ComponentRenderer.kt:6936-6937 returns null without a declared Width | take the measured width of the line |
| phone-form-controls | 5 | phones | contact | UAWidgetsResolve.kt:31 / .swift:25 look at `appearance` only | author border or background turns the native look off |
| android-bottom-inset | 5 | Android | property | PositionedAncestorAnchor.kt:276: no bounded height, so `bottom` counts from the top edge | anchor after the box is measured |
| image-radius-not-clipped | 4 | phones | greenfold, property | ReplacedImageContent.kt:136 / .swift draw a square picture; the radius clips only under overflow | clip replaced content to the content curve |
| iphone-object-fit-cover-spills | 6 | iPhone | property | ReplacedImageContent.swift:238 clips before the frame | clip after the frame |
| heading-weight-behind-link | 4 | phones | property | UAHeadingFoldGate.kt:84 / .swift stand down for a heading with a child and no runs | keep the UA weight and size; children inherit it |
| rem-margin-disables-collapse | 4 | phones | greenfold | BlockMarginCollapse.kt:149, MarginCollapsePlanner.swift:174 | rem is px |
| font-inherit-line-height-web | 3 | web | contact | LineHeightExtractor.ts: `{original:{type:keyword,keyword:inherit}}` not read; 28 px row for 32.8 | pass the keyword through |
| iphone-serif-italic-measure | 3 | iPhone | greenfold | measured as sheared upright (ComponentRenderer.swift:6942), drawn with the real italic (:6795) | measure the drawn face |
| android-grid-auto-row-align | 3 | Android | weather | GridPlacedGrid places at the row start, no align-items in auto rows | offset by align inside the resolved row |
| iphone-abspos-percent-in-grid-cell | 4 | iPhone | weather | not proven; follows from the item that is not stretched | see grid-items-not-stretched |
| android-image-least-width | 2 | Android | order | not proven; TableLeastWidths.kt | picture's width counts in the column's least width |

## Not explained
- web contact: rows below "Departments" stand 1 px higher than the code line explains.
- phones: the white badges and "Sunny spells" look thinner on iPhone. IR has 700 and 600. Taken as glyph rendering, not traced.

## Crops (same folder)
s6-form.png (controls), s6-wea.png (sun, hour pills), s6-green.png (features, quote), s6-center.png (one-line centred text), s6-prop.png, s6-weight.png.
Contrast for text-align: faq-membership is centred on Android only because its IR carries a baked Width 326.
