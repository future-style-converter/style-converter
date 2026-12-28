# look-5: comment-thread, faq-membership, newsletter-email, product-page, signup-form

Read from the redrawn sheets of 01:02 (photos present on phones). "x" in the last column = value followed through fixture, IR and code.
Paths: SW = runtimes/swiftui/Sources/StyleConverterRuntime, KT = runtimes/compose/src/main/java/com/styleconverter/runtime.

## Page reader (all platforms)
| cause | where | seen | proven |
|---|---|---|---|
| custom properties dropped | extract-fixture.mjs:1437, 6983, 7816 | product-page, signup-form: colours, borders, radius, spacing lost, buttons white on grey | x |
| pseudo without `content` becomes a box | extract-fixture.mjs:11920-11962, 11358-11381; PseudoNodeRenderer.ts renderPseudoNode | extra flex and grid items on web; phone layout gates switched off | x |
| table attributes width/align/valign/bgcolor ignored | extract-fixture.mjs ~11042-11090 | newsletter: no button, no Jobs box, no dark footer, too wide | x |
| `<img width height>` dropped | extract-fixture.mjs ~5475 replacedSrcFor | newsletter: photos at natural size | x |
| `!important` longhand loses to a later shorthand | extract-fixture.mjs ~1497-1600, 7055 | newsletter: 32 instead of 20 px indent | x |
| named entities | extract-fixture.mjs:3415 | comment-thread: `&ldquo;` printed | x |
| `rows`/`cols` dropped | extract-fixture.mjs:5146 | textareas too low | x |
| `open` of details not sent | extract-fixture.mjs:5137-5160 | faq on web: answers missing | x |
| body-root is an empty sibling | extract-fixture.mjs ~9895-9912 | signup: card one screen too low | x |
| used px sizes pinned because of `[open]` | extract-fixture.mjs ~6885, post-load-extract.mjs:944 | faq phones: clipped and overlapping text | x |

## Phones
| cause | where | seen | proven |
|---|---|---|---|
| `box-sizing` refuses the inline fold | InertInitialValue.swift/.kt, InlineSpanRing ~405 | links, bold, dates on their own lines, 4 of 5 pages | x |
| two links in a sentence become an atom row | InlineAtomFlow.swift:98 / .kt:101 | signup consent, newsletter footer | x |
| controls drawn as default widgets inside the styled box | SW/StyleEngine/widgets/UAWidgetsResolve.swift:124, UAWidgetView.swift; KT/widgets twins | all buttons, fields, selects, textareas | x |
| grid with auto width not definite, items at ideal size | KT/layout/grid/GridRenderer.kt:117,881; CSSGridLayout.swift solve/placeSubviews | product thumbnails | x |
| lone inline box or image not aligned by text-align | InlineAtomFlow segment() | faq logo and button at left | x |
| float beside a BFC refused | FloatAvoidPlan.swift | comment avatars above text | x |
| radius does not clip a replaced element | BorderRadiusApplier.swift:106, StyleBuilder.swift:1317 | square avatars | x (iPhone), Compose twin same rule |
| rounded fieldset refused | FieldsetBox.swift unsupported() | signup legend inside the box | x, logged |
| single-column tables | TableSharedColumns `cols > 1` | newsletter runs out at right | |

## Android
| cause | where | proven |
|---|---|---|
| text-align only when width declared | KT/core/renderer/ComponentRenderer.kt:7340, 8703 | x |
| flex-grow only when width declared | ComponentRenderer.kt:6233, 6463 | x |
| auto-width button filled like a block | ComponentRenderer.kt:1819-1834, AtomicInlineShrinkToFit.kt | x |
| items of a wrapping row filled like blocks | ComponentRenderer.kt:2829-2837 | x |

## iPhone
| cause | where | proven |
|---|---|---|
| `::before` with margin refused | SW/StyleEngine/content/PseudoTextBridge.swift | x, logged |
| `display:block` image stretched to its container | SW/Renderer/ComponentRenderer.swift:1378-1412 | x |
| default paragraph margin lost when a sibling margin is in em | MarginCollapsePlanner.swift:174 | x |
| paragraph measured 4 lines, drawn 5 | not traced | |

## Web
`line-height: inherit` dropped: runtimes/web/src/engine/typography/LineHeightExtractor.ts parse() has no branch for `original.keyword`. Proven.

## Crops (same folder)
look-5-signup.png (Chrome, web, iPhone, Android, cards aligned), look-5-product-thumbs.png, look-5-product-android.png,
look-5-product-ios-text.png, look-5-faq-phones.png, look-5-comment-phones.png, look-5-newsletter-ios-foot.png
