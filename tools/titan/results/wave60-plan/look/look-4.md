# look-4: faults on club-homepage-2008, event-schedule-speakers, news-article-floated-photo, product-grid, shopping-cart

Read by eye from the sheets drawn at 01:02 and traced through fixture, IR and code. No builds, tests or captures were run by this look.
"Proven" = one real value followed from fixture to the line of code. Paths are relative to the repository; C = runtimes/compose/src/main/java/com/styleconverter/runtime, S = runtimes/swiftui/Sources/StyleConverterRuntime.
The photos missing in the first sheets (00:59) were the setup; they are back in the new ones and are not listed.

Crops in this folder: look-4-club-all.png, look-4-club-nav.png, look-4-event-top.png, look-4-event-mid.png, look-4-event-speakers-iphone.png, look-4-news-top.png, look-4-news-phones.png, look-4-grid-chrome-web.png, look-4-grid-phones.png, look-4-cart-chrome-web.png, look-4-cart-phones.png

## Page reader and converter (all platforms)
1. **pseudo-without-content-makes-a-box** (web, weight 9, proven). `*:before,*:after{box-sizing:..}` has no `content`, still `_pseudo` is written (tools/titan/extract-fixture.mjs:11914-11962) and drawn as an empty span (runtimes/web/src/renderer/PseudoNodeRenderer.ts:51). It takes the first grid cell, so every card moves one place; toolbar and pagination shift. Fix: no box when content is absent, normal or none (css-content-3 §2).
2. **box-sizing-inherit-lost** (all, 6, proven). body-root merges html and body (extract-fixture.mjs:7151-7281) and keeps `inherit`; the converter has no parser for box-sizing: inherit -> Generic (PropertiesParser.kt:285). Pagination 50 px instead of 32 on web.
3. **losing-shorthand-resets-winning-longhand** (all, 4, proven). `copyInDocumentOrder` (extract-fixture.mjs:6907, called at 7034) sorts the keys by first appearance, so `padding-bottom:4px` (won) stands before `padding:0 12px` (lost) and is reset by it. Fix: the winner's cascade position decides the order where shorthand and longhand overlap.
4. **named-entities-missing** (all, 7, proven). extract-fixture.mjs:3416 has no ldquo, rdquo (nor lsquo, rsquo, euro, trade ..). The text shows "&ldquo;".
5. **bold-lost-beside-br** (all, 4, proven). tools/titan/phrase-runs.mjs:19 refuses bold ranges when a `<br>` is in the text; "Tue & Thu" and "Saturday" are not bold.
6. **align-attribute-ignored** (all, 3, proven). `<p align=center>`: no mapping of HTML §15.3 presentational attributes in the reader.
7. **minmax-in-repeat-not-parsed** (both phones, 10, proven). GridTemplateColumnsPropertyParser.kt isComplexExpression: `contains("max(")` also hits `minmax(`; IR has `{"expr":"repeat(2, minmax(0, 1fr))"}`; phones read no tracks (GridRenderer.kt:1204, GridExtractor.swift:195). One column, cards wider than the page, cut at the right.

## Web
8. **line-height-inherit-dropped** (web, 4, proven). `font:inherit` on input and button: IR `LineHeight {original:{type:keyword,keyword:inherit}}`; runtimes/web/src/engine/typography/LineHeightExtractor.ts:17-36 has no branch for keyword, so the browser's `normal` stays: 35 px instead of 41, all below 6 px higher.
9. **del-ins-not-inline-on-web** (web, 5, proven). apps/web-harness/src/sdui/ComponentRenderer.tsx:749 and :880 lack del, ins; they become div: stacked prices, no strike line.
10. **body-padding-twice** (all, 5, proven on web, same +20 px seen on the phones). ComposedCaptureGallery.tsx:509 and :675; CaptureCanvas.swift:556; ScreenshotCaptureScreen.kt:1408, 2141.

## Both phones
11. **box-sizing-breaks-inline-text** (10, proven). InlineSpanRing.kt:420 / .swift:405 refuse a member with BoxSizing (InertInitialValue.kt:41 / .swift:35 accept only content-box). Sentences break into pieces on lines of their own. The h1 "Your basket" also loses bold: UAHeadingFoldGate.kt (standsDown) takes the heading font away when the text does not join.
12. **box-sizing-breaks-table-columns** (10, proven). TableSpanGrid.kt:70 / .swift:71 isPlainTrack allows only Display on rows. First column is as wide as the page.
13. **no-text-beside-floats** (9, proven). A lone float stays a "single" in the block stack (FloatRowPacking.swift segment/flush, .kt twin); FloatAvoidPlan.shape (swift, .kt) admits only childless px floats without margin and one BFC box at the end, and refuses BoxSizing. Photo above the text, cart thumb above its text.
14. **grid-items-not-stretched-in-width** (8, proven). GridStretchWidth.swift:43, CSSGridLayout.swift:257; GridRenderer.kt:284, 1287.
15. **column-flex-items-not-stretched** (7, proven on Android; iPhone by reading). FlexCrossStretch.kt:178 `if (!containerCrossDefinite) return false`; S/Renderer/ComponentRenderer.swift:4417, 4610 need a known width. Card buttons and titles hug and stand left.
16. **styled-button-and-field-keep-native-look** (8, proven). UAButtonBox.kt:57 (and .swift): `centred` keeps the replica, UAButtonBox.isComplete wants the whole set; for input and select no such rule at all (UAWidgetsResolve.kt:104). Grey native buttons inside the author's box.
17. **text-align-ignores-inline-children** (6, proven). text-align reaches only a box's own text; the stack of children is fixed at the start (ComponentRenderer.swift VStack(alignment:.leading); InlineAtomFlow without alignment). "Continue shopping", avatars, digits in min-width boxes.
18. **inline-only-children-stacked** (6, proven). InlineRunPlan.kt:68 / .swift:50 return nothing without `runs`; the reader writes none when only white space stands between inline boxes. Old and new price, qty box and "Remove".
19. **del-strike-lost-outside-a-line** (3, proven in Android code, seen on both). The strike of `<del>` lives in PhraseMember.kt:49, only used when the text joins.
20. **image-not-clipped-by-its-radius** (5, proven on both). BorderRadiusApplier.swift:106-120, BorderRadiusApplier.kt:144-164: no case for a replaced element. Square avatars.
21. **margin-collapse-off-beside-a-float** (4, proven). One float child turns the plan off for the whole block: ComponentRenderer.kt:568, MarginCollapsePlanner.swift:152.
22. **float-right-in-cart-stands-left** (6, not proven). FloatSide should put it right; why it does not was not found.

## iPhone
23. **float-fills-the-line** (8, proven). ComponentRenderer.swift:1381: the block fill has no guard for Float; the first menu item takes the whole bar.
24. **object-fit-cover-spills** (8, proven). ReplacedImageContent.swift, case .cover: `.clipped()` stands before the frame, so it cuts at the picture's own size.
25. **italic-measured-with-another-face** (6, proven). Drawn with `.italic()` (ComponentRenderer.swift:6795), measured with a slanted upright face (:6941). A line breaks again, 4 lines in a box of 3, runs into the title.
26. **inline-flex-fills-the-line** (4, proven). Same fold, no guard for INLINE_FLEX (Android has AtomicInlineShrinkToFit). The frame of the quantity box goes over the whole page.
27. **flexed-field-paints-its-own-width** (both phones, 4, not proven).

## Android
28. **centred-one-line-text-stands-left** (7, proven). ComponentRenderer.kt:7340 placeholderFillsParentWidth fills only with a declared Width; an auto-width block hugs its text (:8703).
29. **hidden-pseudo-is-painted** (6, proven). PseudoBucketExtractor.kt:193: visibility, height and clear are logged and the "." is drawn anyway.
30. **percent-width-minus-own-margin** (3, proven). SizingApplier.kt:372 fillMaxWidth inside the margin: 46 % of 312 = 144 instead of 46 % of 326 = 150.
31. **absolute-badge-without-circle** (4, not proven). "Sale" at the left, no red circle.
32. **list-margins-not-collapsed** (2, proven). ComponentRenderer.kt:516: a list with markers gets no plan; 4 px + 6 px under "Quick Links".
