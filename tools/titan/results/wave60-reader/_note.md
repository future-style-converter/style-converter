TREE: <scratch>/trees/reader

Branch wave60/reader, 15 commits on campaign/wave60 (U1 to U12 with U10b, U14, U15; U13 was dropped). Phone runtimes not touched.

## Documents for the phone lanes
- 30 ordinary pages, last run rd5: `<scratch>/trees/reader/tools/titan/runs/rd5/sections/ordinary-pages/per-test-ir`
- 1435 scored documents, last run c5: `<scratch>/reader/c5/<section>/per-test-ir`; the 19 changed ones alone in `c5/all`.
- Do NOT use rd1, rd2 or c2: three pages there carry `meta.attrs` keys the iPhone refuses, and an auto-fit grid is empty on both phones.

## Units
- U1 custom properties. `--x` was dropped and var() went out as written. var-substitution.mjs, custom-properties.mjs, calc-fold.mjs. No scored document changes.
- U2 ::before/::after without content made a box. contentless-pseudo.mjs. Pin changed: extract-fixture.test "U5: ctx.bodyAttrs dresses the body sentinel" (now declares content).
- U3 named character references: html-entities.mjs is generated, decode-references.mjs reads it; html-latin1-entities.mjs is gone.
- U4 layout attributes of HTML 15.3/15.4: presentational-hints.mjs, below every author rule. textarea rows/cols are NOT done, see below.
- U5 cascade order: cascade-order.mjs, used in copyInDocumentOrder and resolveLayeredCascade.
- U6 browser pass: live-pass-scope.mjs. A page without scripts takes only what its unreadable rules declare; a part of the page without text still takes every used value; a value written with currentcolor is asked for with the colour. The attributes of <html> (lang) are kept.
- U7 bold beside <br>: phrase-runs.mjs makes <strong> pieces. Pin changed: phrase-styles.test "bold words before a <br> stay in the text". Item 7b (boxes separated by white space only) was already covered by inline-only-runs.mjs; two parents on the 30 pages stay without runs (comment-thread `span span:inline-block span`, the signup label).
- U8 box-sizing: inherit resolved (box-sizing-inherit.mjs); <pre> keeps its lines. Pin changed: root-text-flow.test (pre carries white-space).
- U9 minmax() is no max(): GridTrackListParser.hasMathFunction. `repeat(auto-fit|auto-fill, minmax())` stays an expression on purpose: both phones read it from the text, and drew nothing for the structured form.
- U10 empty body box no longer repeats the canvas's padding and minimum height: CanvasOwnedBodyPadding.ts (web harness).
- U10b del, ins and the other phrase tags are inline on web; rem/em grid tracks; line-height: inherit. Pins changed: ComponentRenderer.spanInline.test (bdi), SkepticFontShorthandLh.test (font: inherit).
- U11 inline <svg> becomes an image: inline-svg-picture.mjs. No scored test has one.
- U12 the font shorthand undoes slant and weight around it: font-shorthand-reset.mjs.
- U14 web opens a <details> whose content is on the wire: OpenDetails.ts. No wire key needed.
- U15 the summary of an open <details> has its triangle (closed-details.mjs). No picture of the scored corpus or number of the pages changed.

## Proof
- Corpus: 1435 documents extracted and converted against wave59-final, 19 differ (c5/changed.txt). anchor-function-chain-pseudo-elements: U2. lang-pseudo-class-across-shadow-boundaries: U3, a `-webkit-locale` nobody reads. The other 17: U6, no used values written on boxes with text.
- Web: 69 tests drawn (all that had changed in c2 or c3, the 38 with a padded or min-height body box, the re-mapped tags): no score differs by more than 0.0002, no pass or fail changed. Drawn before U15, whose scored documents are byte-identical.
- Android: the 19 drawn, none changed.
- iPhone look (mac.sh): the 19 drawn, 17 unchanged. all-prop-initial-visited changed with an equal count (321). **css-pseudo/first-letter-003 is slightly WORSE: 495 -> 558 pixels**, one column: the green box is 29 px wide where Chrome's baked width was 28.08. Not repaired; not scored by the gate here.
- First versions of U4, U6 and U9 did make phone pictures worse (has-style-sharing-003 to -006, input-range-zero-inline-size, contain-inline-size-grid-auto-fit, color-mix-currentcolor-visited); narrowed until the pictures were as before.
- Tests: runtimes/web 1551 pass, web-harness 378 pass, converter 655 pass (last run before U14/U15, which do not touch it). Tooling 2882 pass, 31 fail: they compare with gate runs of waves 54 to 56 that are not in this tree; in a copy without a runs folder they skip, except four files that could not load pngjs there.
- Each unit's test was seen failing with the fix removed. For U4 the test catches hints switched off, but NOT hints placed behind the author rules inside the bucket: their specificity decides, not their place.

## Ordinary pages: clearly different pixels, pg0 -> rd5
| page | web before | web after | iPhone before | iPhone after |
|---|---|---|---|---|
| admin-dashboard | 2.0% | 0.0% | 7.0% | 5.4% |
| api-reference | 5.5% | 0.3% | 9.5% | 9.6% |
| blog-pull-quote-drop-cap | 1.9% | 2.6% | 15.6% | 15.6% |
| club-homepage-2008 | 17.7% | 0.0% | 17.7% | 17.8% |
| comment-thread | 4.4% | 3.9% | 11.8% | 11.7% |
| contact-corporate | 6.4% | 3.5% | 35.0% | 35.0% |
| curriculum-vitae | 8.6% | 2.6% | 13.3% | 13.3% |
| docs-getting-started | 23.4% | 0.5% | 27.7% | 31.9% |
| encyclopedia-entry-infobox | 22.6% | 1.9% | 22.2% | 22.2% |
| event-schedule-speakers | 8.7% | 1.5% | 15.8% | 16.8% |
| faq-membership | 1.9% | 1.1% | 10.1% | 13.2% |
| greenfold-landing | 21.2% | 0.9% | 27.6% | 19.8% |
| interview-bold-questions | 19.0% | 3.2% | 16.0% | 12.1% |
| library-hebrew | 0.3% | 0.7% | 14.5% | 14.5% |
| magazine-feature | 4.2% | 2.2% | 13.4% | 13.4% |
| news-article-floated-photo | 3.2% | 2.4% | 16.0% | 16.1% |
| newsletter-email | 38.6% | 0.0% | 37.7% | 28.5% |
| order-confirmation-email | 22.5% | 1.0% | 22.7% | 15.4% |
| portfolio-masonry | 5.2% | 0.5% | 32.2% | 29.4% |
| press-release-floated-logo | 7.3% | 6.2% | 18.1% | 17.9% |
| pricing-plans | 11.9% | 2.0% | 17.6% | 17.2% |
| product-grid | 35.9% | 0.4% | 50.2% | 50.6% |
| product-page | 16.5% | 2.6% | 18.3% | 18.4% |
| property-listings | 43.1% | 1.7% | 45.1% | 19.3% |
| recipe-floated-photo | 1.9% | 1.3% | 11.6% | 11.6% |
| restaurant-menu | 16.5% | 0.0% | 16.6% | 16.6% |
| settings-screen | 1.1% | 1.1% | 3.5% | 4.2% |
| shopping-cart | 4.7% | 0.0% | 17.5% | 17.5% |
| signup-form | 7.4% | 5.0% | 5.5% | 6.3% |
| weather-forecast | 5.2% | 0.6% | 5.9% | 4.8% |

Web numbers move by a few per cent between runs of the SAME document (press-release 0.1, 0.0, 6.2): the page lands on another fraction of a pixel. So blog and library-hebrew (up) are not known to be worse, and single small gains are not proof either. Sheets looked at on web: rd1 docs, cart, comments, portfolio and eleven others; rd2 encyclopedia, contact, newsletter, restaurant; rd4 signup, order-confirmation, club.
iPhone went up on docs (code blocks keep their lines now, and each piece still stands on a line of its own), faq (boxes grow with their text instead of overprinting it; `account page` breaks the line), settings, signup, event-schedule (tables are right now, what follows moved down). The picture of the settings page lost its round avatar: the radius is 50% now instead of Chrome's px, and the iPhone does not clip an image with it.

Android, the 30 pages drawn once from rd5 (before -> after, height in brackets where it moved much): better or nearer in height: event-schedule 4.6 -> 13.0 (5541 -> 1417, Chrome 1409), api-reference 3.3 -> 9.5 (3454 -> 1270, Chrome 1198), product-grid 41.7 -> 38.8 (2090 -> 1265, Chrome 1222), newsletter 49.4 -> 44.8, interview 16.3 -> 12.3. Two sheets looked at: property-listings 33.2 -> 45.3 looks right in colours, padding and icons now, the number rises because all stands 25 px lower; **encyclopedia 18.5 -> 20.2 is worse**: the picture has its width attribute now and sticks out of the infobox. Also up, not looked at on Android: docs 30.7 -> 34.6, faq 10.2 -> 13.4, settings 3.9 -> 4.6, signup 5.0 -> 5.5.

## Left for others
- textarea rows/cols: `meta.attrs` is a closed list (schema/ir-v2.schema.json) and the iPhone refuses the whole document for an unknown key. Needs schema, golden and the readers of both phones, then textarea-details-attrs.patch (its `open` part is replaced by U14). Until then the text area of signup and comment-thread is two lines high on web.
- code-face.patch (dropped U13): plain <code> in a sentence as a box of the line, so that it keeps its face. Right on web; on the iPhone the sentence of contact-corporate then broke into seven lines. Take it when the phones join such lines.
- Phones: rem/em grid tracks (the wire carries no px for relative units, schema/spec/02-values.md); rem padding of the body box as in U10; 50% radius on images; inline pieces on one line; signup's card stands about 1600 px too low on the iPhone, before and after.
- Not done: bold beside a kept child on right-to-left pages; unknown colour names of letters only pass as written; an author's text-align between a legacy align and an inner table.

STATUS: COMPLETE
