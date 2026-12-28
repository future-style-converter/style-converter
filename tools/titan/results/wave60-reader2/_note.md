TREE: <scratch>/trees/reader

Branch wave60/reader, 24 commits on 5d16d59a4 (one per unit). Phone runtimes touched only in U24 (reading two keys).

## READ FIRST, phone lanes
- Documents: `<scratch>/docs3/pages` (30), `docs3/gallery` (62 pages with the property samples), `docs3/corpus` (complete, 1435; the 33 changed ones also in `corpus/all`, names in `corpus/changed.txt`).
- comment-thread and signup-form (pages) and gallery-05-with carry `meta.attrs.rows/cols`. An iPhone or Android build WITHOUT U24 refuses the whole document. Take U24 first.
- Both phones read rows/cols but do not use them yet for the size of a textarea.

## Units and what they answer
A = mustFix item of check1-reader.json, S = shouldKnow item, B = property samples, C = textarea.
- U1 A6: a shorthand takes earlier longhands away (converter ShorthandReset.kt). Also mask, border, animation, transition, outline, columns, grid.
- U2 B: grid-template with areas and sizes (GridTemplateExpander.kt, GridExpander.kt).
- U3 B: radius in px of a gradient circle (RadialRadius.kt). No new wire key: stops at lengths.
- U4 B: position-area with one word (PositionAreaPropertyParser.kt).
- U5 A5, A10: `font` beside weight and slant (font-shorthand-reset.mjs).
- U6 A9: flow names and side names in one order (cascade-order.mjs).
- U7 A2: hidden, noscript, template, closed dialog, datalist (unshown-content.mjs).
- U8 A8: center and align=center move a sized box (legacy-centre.mjs).
- U9 A3, A4: gradients, clips, symbols of another svg; non-scaling-stroke (inline-svg-picture.mjs).
- U10 A1: hr. Each longhand of the browser's sheet gives way only to the author's own. A solid line follows Chrome (measured: filled box, 1 px borders), not HTML 15.3.12, which suggests two borders of half the size.
- U11 S6, S7, B: chrome-facts.mjs, chrome-page.mjs, container-rules.mjs, anchored-boxes.mjs. DECISION on @container and on anchors: evaluated in the page reader from Chrome's answers, not passed on. A captured page stands still, so there is one answer, and the phones have neither containers nor anchors. Price: such a page does not react to another width.
- U12 S9 body-box.mjs. U13 S8 generated-space.mjs. U14 S5 empty element. U15 S3 kept-phrases.mjs, also `<code>` in a sentence. U16 S4 first-letter pages.
- U17 B initial-letter. U18 B math as a picture. U19 B white-space-collapse. U20 B color-scheme: dark. U21 A7 var() in a keyframe.
- U22 A11: capture asks for a light page. Script proof: 1435 scored tests and everything they load (2310 files: references, sheets, scripts), no `prefers-color-scheme`, `color-scheme` or `light-dark(`. So no reference of the scored corpus can move.
- U23 B: web only: text-overflow, empty-cells, br, line-clamp, font-stretch, font-size-adjust.
- U24 C: rows and cols. Schema, spec 01 and 04, golden textarea-size.json (written by the converter), both phone readers.
  An unknown meta.attrs key refuses the document ON PURPOSE: schema/spec/05-versioning.md, tolerance rule 2 (unknown envelope keys, meta included, must error), while rule 1 tolerates unknown property types. Not loosened; a test pins it.

## Proof
- Corpus: 1435 extracted and converted, 33 differ from docs2/corpus (carriers.json has them by unit). 5 differ in order only. 17 first-letter tests: used sizes no longer written, colours in their authored form. 4 empty elements lost their 100x100 placeholder. 3 attachment-local tests and css-image-fallbacks: U1. gradient-single-stop-005: U3. active-selection-057: hr colour. display-contents-suppression-dynamic-001: the textarea keeps its line break.
- Web: the 33 drawn, all pass. iPhone look (mac.sh): the 33 drawn, 32 unchanged; clip-path-circle-farthest-corner changed with an equal count (399 -> 399). Android NOT drawn. The other 1402 documents are equal, so they were not drawn either.
- A first form of U16 made three iPhone pictures worse (first-letter-001 507 -> 1426, first-letter-002 495 -> 558, first-line-line-height-001 3901 -> 16073). Narrowed: a letter in a box that shrinks around it, and cut lines, keep the measured sizes. Those documents are now equal to docs2.
- 30 pages, web, against rd5 (pixels clearly unlike Chrome, each block of 8 rows may stand one row up or down): comment-thread 9638 -> 46, signup-form 17101 -> 74, curriculum-vitae 2045 -> 468, magazine-feature 342 -> 0, news-article 694 -> 348, weather-forecast 364 -> 40, contact-corporate 618 -> 281.
  NINE PAGES ROSE in the run with all pages (docs 294 -> 773, product-page 57 -> 272, shopping-cart 8 -> 212, library-hebrew 1550 -> 1707, portfolio 36 -> 158, newsletter 0 -> 113, restaurant 0 -> 102, greenfold 50 -> 142, product-grid 282 -> 311). Cause: the harness draws the pages one below the other, and the pages in front changed height by fractions of a pixel. Each of the nine drawn ALONE: 0, 0, 0, 1550, 0, 0, 0, 2, 0. None is worse than rd5. rd5 itself was drawn in the long list, so its numbers carry the same noise.
- Property samples, web, 430 visible: samples with any wrong pixel 52 -> 27, more than 10 px 45 -> 19. Of the 66 called broken or partly before, 46 now equal Chrome.
- Tests seen failing with the fix removed: every unit with tooling or web code (U5 to U23) and the web half of U24. Converter U1 to U4 in a copy with the old parsers: 10 of 14 tests fail (U1: only the one through PropertiesParser; the other three call the new object themselves). U24: the web test fails without it; the two phone tests were NOT run without the fix.
- Suites: converter 669 pass. runtimes/web 1554, web harness 379. Compose focused (UAPlaceholder, UAWidgetsResolve, IRDocumentDecoder, SchemaConformance) 71. Swift on Catalyst (UAPlaceholder, Conformance, UAWidgets) 65. Conformance goldens all valid. Tooling and tools/visual in the clean tree: 3534 tests, 3482 pass, 51 skipped, 1 fail: spec-cite-validate names two lines of the iPhone runtime (SystemUiLine.swift:46, StyledControl.swift:111) that were in the base; the campaign branch has them corrected in cf92178e7. It ran before the last commit, which adds one converter test.

## Old pins rewritten because they held the fault
extract-fixture-ua-hr (4), extract-fixture-col-placeholder (2), extract-fixture "wave30 A4" (2), generated-space (2), first-fragment-letter "live: one word in one element" (authored colour), web Fonts (FontStretch, FontSizeAdjust), web BackgroundImage "percentage arm wins" (the length wins now), harness bareOwnText (br without display).

## Property samples still not right on web
- Not done: background-attachment: fixed (7000 px), font-palette (3219; the font of the sample is not delivered, by design), math-depth with font-size: math on text (694), scroll-marker-group (246).
- Chrome itself shows no effect: mask-position-x and -y; our web picture does move.
- Drawn as a picture at three times the size, so edges differ: shape-rendering crispEdges (324), lighting-color (338), dominant-baseline (317), paint-order (257), math-shift (84), fill, stroke, stroke-width, text-anchor, alignment-baseline, baseline-shift (3 to 11).
- line-clamp cuts one word earlier (83), cause not traced. initial-letter 27. math-style 5.
- zoom rose 0 -> 262 with an identical document: place on the capture page.

## Other gaps left (rows of the checker's pages)
`all: unset` in a strong rule, `content: inherit`, `hidden=until-found`, `<xmp>`, `<font color>` with a name that is no colour, `<body link=>`, img without src, `<image>` in an svg, `min-height: 100vh` on body (the web harness is 900 px high, the reference 568), dark form controls on the phones.

## Risks
- U11 loads a page a second time in the browser when it has such rules or anchors.
- U18: no page of the test corpus holds a formula with content; the test draws a page of its own.
- For the next wave: draw ordinary pages one per run, or give each a whole-pixel place in the harness. The long list moves pictures by a row.

## Commits
- 5c04893ca wave60/reader U1-shorthand-resets: a shorthand undoes the longhands it does not name
- 7f52c45f7 wave60/reader U2-grid-template: area strings and sizes in one declaration
- 46d98e226 wave60/reader U3-circle-radius: a gradient circle with a radius in px
- 15fbdbb92 wave60/reader U4-position-area: one word names one side
- 5df27ffa3 wave60/reader U5-font-shorthand: weight and slant around the shorthand
- aefb965f4 wave60/reader U6-flow-names: margin-inline-start and margin-left are one side
- 545046fe3 wave60/reader U7-unshown-content: what the browser never shows stays away
- 6d67107a5 wave60/reader U8-centre: <center> and align move a sized box
- 444dcb484 wave60/reader U9-svg-references: a drawing brings what it names elsewhere
- 300361d5d wave60/reader U10-hr-line: every part of the browser's line for itself
- b9a63c4a8 wave60/reader U11-chrome-answers: what only a browser can decide is asked there
- a278a215b wave60/reader U12-paper-body: a sheet of paper on a coloured page
- 180f85337 wave60/reader U13-generated-space: the space between a drawn bullet and its text
- 43b488082 wave60/reader U14-empty-element: an empty element is empty
- 2c9d51fed wave60/reader U15-phrases: one Arabic word no longer costs a page its bold words
- 943244de8 wave60/reader U16-first-letter: only what the reader missed is taken from the live page
- 693bc9e11 wave60/reader U17-initial-letter: a letter three lines high
- a5a73aa55 wave60/reader U18-math: a formula is a picture
- c51708ecf wave60/reader U19-white-space: the two halves as one keyword
- abf4e6e68 wave60/reader U20-dark-box: Canvas and CanvasText under color-scheme: dark
- 8b96a0d4a wave60/reader U21-keyframe-values: var() in a keyframe
- 5cf9e1e37 wave60/reader U22-light-capture: references and extraction ask for a light page
- 68278f5f0 wave60/reader U23-web-text: ellipsis, empty cells, line breaks, clamp, font width
- 0370ed136 wave60/reader U24-textarea-size: rows and cols on the wire

STATUS: COMPLETE
