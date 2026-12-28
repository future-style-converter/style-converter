# Why ordinary web pages look wrong: one list of causes

Merged from look-1.md to look-6.md (30 pages, six readers, about 170 reports). 90 causes: 68 checked, 22 open.

- **Checked** means I read the code place myself and the page data (IR) or the drawing log fits. Nothing was built, run or drawn for this list. "Expected picture" is what the standard asks for, not a measured result.
- **Open** means the fault is visible but its cause is not proven. Trace it before building. Many should go away with a bigger repair; that is said where I think so.
- **Rank** is damage (1 to 10) times the square root of the number of pages. It orders the work, it does not predict scores. The page counts are what readers saw or the data shows, so they are lower limits.
- **IR** is the document the page reader and converter hand to the three runtimes. CRk and CRs in the notes are the two ComponentRenderer files.
- Repro pages: put them in a complete HTML file, 390px wide. `a.png` is any picture, `wide.png` one wider than high.

## Start with these

1. `box-sizing-refuses-inline-line` and `table-rows-with-box-sizing-refused`: two small edits per phone. They hide many other faults, so redraw the pages after them.
2. `pseudo-without-content-makes-a-box`, `inherit-on-non-inherited-property`, `named-entities-missing`, `minmax-in-repeat-not-parsed`, `pre-without-default-white-space`: small, in reader and converter, for all platforms.
3. `custom-properties-dropped`: medium, eight pages; nearly all colours, spaces and corners there.
4. Android: one helper "is the width of this box known by layout", then `android-text-align-needs-declared-width`, `android-grid-auto-width-hugs`, `android-flex-row-needs-declared-width`, `android-flex-column-not-stretched`; and `android-item-flag-leaks` with it.
5. Then redraw all 30 pages and check the open entries again before anybody traces them.

Order that matters: `minmax-in-repeat-not-parsed` before `grid-track-forms-not-read`; `box-sizing-refuses-inline-line` before `inherited-text-properties-refuse-inline-member`; `body-root-is-an-empty-sibling` together with `body-padding-applied-twice`.

## Covered by the two designs

| Design | Causes |
|---|---|
| Text beside floats (float-ios.md, float-android.md) | `text-beside-floats`; the float reason in `collapse-plan-gives-up-for-whole-block`; the float part of `block-fill-for-non-block-boxes`; probably `float-right-in-cart-stands-left`, `right-float-below-left-float`, `android-drop-cap-too-low`. Step 0a is `box-sizing-refuses-inline-line`, step 0b the phone guard of `pseudo-without-content-makes-a-box`: build them once |
| Page view in the libraries (page-ios.md, page-android.md) | `viewport-height-from-content`; the place of `body-padding-applied-twice` (they move that code but do not name the fault); touches `body-root-is-an-empty-sibling` |

Everything else is in neither design.

## Corrections to the reports

- Custom properties: extract-fixture.mjs:7816 is the @keyframes parser, not the reader of body or inline styles. The two real places are :1437 and :6983.
- "text-align needs a declared width" was reported for both phones. On Android it holds for every block. On iPhone plain blocks get their width from the block fill; only table cells are hit (`table-cell-text-align`).
- `box-sizing: inherit` was reported as a phone fault. It starts in the page reader: `inherit` is never resolved. The phones only refuse the unknown word.
- Table and line refusals by `box-sizing` are two causes (row check, inline check) and are listed separately from `inherit`.
- "Space kept at the start of a stacked piece" (Android) is only a consequence of the broken sentence, no entry of its own.
- "Body colour variable not resolved" (settings-screen) is part of `custom-properties-dropped`.
- "Percent positions in a grid cell" (weather-forecast, iPhone) follows from `grid-items-not-stretched`.
- The right-to-left table: the refusal is in the code, but the table in the IR has no direction of its own, so the row check may be the only thing that stops it. Kept open.
- column-start margin: the place named in the report (ComponentRenderer.swift:5021) only hands a value down. Kept open.
- Missing photos on the phones in the first sheets were a fault of the drawing setup and are not listed.

## Risks

- `used-sizes-pinned-by-browser-pass`, `body-root-is-an-empty-sibling`, `font-family-table`, `styled-controls-keep-native-look`, `html-presentational-attributes` and `named-entities-missing` can change many conformance pictures. Compare all of them before and after.
- `heading-loses-bold-with-child`: the gate that takes the bold away was put there on purpose in wave 54. Read tools/titan/results/wave54-ua-heading-face first.
- ComponentRenderer.kt and ComponentRenderer.swift are each touched by about ten entries: one builder per file.

## Ranking

| # | Cause | Where | Pages | Damage | Size | Checked |
|---:|---|---|---:|---:|---|---|
| 1 | `box-sizing-refuses-inline-line` | both phone runtimes | 20 | 10 | small | yes |
| 2 | `android-text-align-needs-declared-width` | Android runtime | 16 | 9 | small | yes |
| 3 | `pseudo-without-content-makes-a-box` | page reader | 14 | 9 | small | yes |
| 4 | `margin-in-em-or-rem-stops-collapse` | both phone runtimes | 14 | 8 | small | yes |
| 5 | `custom-properties-dropped` | page reader | 8 | 10 | medium | yes |
| 6 | `radius-does-not-clip-replaced-content` | both phone runtimes | 11 | 8 | small | yes |
| 7 | `text-beside-floats` | both phone runtimes | 8 | 9 | large | yes |
| 8 | `styled-controls-keep-native-look` | both phone runtimes | 6 | 10 | large | yes |
| 9 | `collapse-plan-gives-up-for-whole-block` | both phone runtimes | 16 | 6 | large | yes |
| 10 | `inherited-text-properties-refuse-inline-member` | both phone runtimes | 11 | 7 | medium | yes |
| 11 | `named-entities-missing` | page reader | 8 | 8 | small | yes |
| 12 | `android-grid-auto-width-hugs` | Android runtime | 6 | 9 | medium | yes |
| 13 | `grid-items-not-stretched` | both phone runtimes | 6 | 9 | medium | yes |
| 14 | `android-flex-row-needs-declared-width` | Android runtime | 7 | 8 | medium | yes |
| 15 | `grid-track-forms-not-read` | both phone runtimes and web | 5 | 9 | medium | yes |
| 16 | `android-item-flag-leaks` | Android runtime | 4 | 9 | small | yes |
| 17 | `inherit-on-non-inherited-property` | page reader | 4 | 9 | small | yes |
| 18 | `table-rows-with-box-sizing-refused` | both phone runtimes | 4 | 9 | small | yes |
| 19 | `used-sizes-pinned-by-browser-pass` | page reader | 4 | 9 | medium | yes |
| 20 | `android-wrap-row-items-fill-line` | Android runtime | 5 | 8 | small | yes |
| 21 | `lone-or-textless-inline-content-has-no-line` | both phone runtimes | 6 | 7 | medium | yes |
| 22 | `block-fill-for-non-block-boxes` | iPhone runtime | 4 | 8 | small | yes |
| 23 | `pseudo-declarations-half-understood` | both phone runtimes | 4 | 8 | medium | yes |
| 24 | `inline-svg-content-dropped` | page reader | 5 | 7 | large | yes |
| 25 | `html-presentational-attributes` | page reader | 3 | 9 | medium | yes |
| 26 | `italic-measured-upright` | iPhone runtime | 6 | 6 | small | yes |
| 27 | `object-fit-cover-spills` | iPhone runtime | 3 | 8 | small | yes |
| 28 | `minmax-in-repeat-not-parsed` | converter | 2 | 9 | small | yes |
| 29 | `pre-without-default-white-space` | page reader | 2 | 9 | small | yes |
| 30 | `element-attributes-not-sent` | page reader | 3 | 7 | small | yes |
| 31 | `body-padding-applied-twice` | page assembly (test apps) | 3 | 6 | small | yes |
| 32 | `android-auto-margin-hugs` | Android runtime | 2 | 7 | small | yes |
| 33 | `android-flex-column-not-stretched` | Android runtime | 2 | 7 | small | yes |
| 34 | `links-in-sentence-taken-as-atom-row` | both phone runtimes | 2 | 7 | small | yes |
| 35 | `text-width-in-flex-item` | iPhone runtime | 2 | 7 | medium | yes |
| 36 | `web-line-height-inherit-dropped` | web runtime | 6 | 4 | small | yes |
| 37 | `shorthand-expanded-over-winning-longhand` | page reader | 2 | 6 | small | yes |
| 38 | `android-wrap-percent-items` | Android runtime | 1 | 8 | small | yes |
| 39 | `body-root-is-an-empty-sibling` | page reader | 1 | 8 | medium | yes |
| 40 | `font-family-table` | iPhone runtime | 4 | 4 | small | yes |
| 41 | `image-size-in-rem-ignored` | iPhone runtime | 1 | 8 | small | yes |
| 42 | `multicol-order` | both phone runtimes | 1 | 8 | medium | yes |
| 43 | `heading-loses-bold-with-child` | both phone runtimes | 2 | 5 | small | yes |
| 44 | `android-relative-box-fills` | Android runtime | 1 | 7 | small | yes |
| 45 | `table-cell-with-display-block` | both phone runtimes | 1 | 7 | small | yes |
| 46 | `bold-lost-when-text-has-pieces` | page reader | 3 | 4 | small | yes |
| 47 | `android-hidden-pseudo-painted` | Android runtime | 1 | 6 | small | yes |
| 48 | `android-image-percent-max-width` | Android runtime | 1 | 6 | small | yes |
| 49 | `android-relative-host-ignores-runs` | Android runtime | 1 | 6 | small | yes |
| 50 | `radius-in-rem-lost` | iPhone runtime | 1 | 6 | small | yes |
| 51 | `text-align-right-mirrored-in-rtl` | iPhone runtime | 1 | 6 | small | yes |
| 52 | `small-caps-shrinks-capitals` | iPhone runtime | 3 | 3 | small | yes |
| 53 | `android-auto-width-button-fills` | Android runtime | 1 | 5 | small | yes |
| 54 | `android-bottom-inset` | Android runtime | 1 | 5 | medium | yes |
| 55 | `caption-wrapper-too-wide` | both phone runtimes | 1 | 5 | medium | yes |
| 56 | `rounded-fieldset-refused` | both phone runtimes | 1 | 5 | medium | yes |
| 57 | `state-pseudo-classes-not-matched` | page reader | 1 | 5 | small | yes |
| 58 | `viewport-height-from-content` | page assembly (test apps) | 1 | 5 | medium | yes |
| 59 | `web-del-ins-not-inline` | web runtime | 1 | 5 | small | yes |
| 60 | `android-percent-width-minus-own-margin` | Android runtime | 2 | 3 | small | yes |
| 61 | `lang-lost-in-re-extraction` | page reader | 2 | 3 | small | yes |
| 62 | `flex-basis-em-ignored` | both phone runtimes | 1 | 4 | small | yes |
| 63 | `table-cell-text-align` | iPhone runtime | 1 | 4 | small | yes |
| 64 | `android-grid-auto-row-align` | Android runtime | 1 | 3 | small | yes |
| 65 | `del-strike-lost-outside-a-line` | both phone runtimes | 1 | 3 | small | yes |
| 66 | `font-shorthand-does-not-reset` | converter | 1 | 3 | small | yes |
| 67 | `code-font-lost-in-merged-text` | page reader | 1 | 2 | small | yes |
| 68 | `font-smoothing-not-inherited` | page reader | 1 | 2 | small | yes |
| 69 | `rtl-table-refused` | both phone runtimes | 1 | 8 | medium | open |
| 70 | `column-flex-items-not-stretched` | iPhone runtime | 2 | 5 | medium | open |
| 71 | `android-display-table-box-with-blocks` | Android runtime | 1 | 6 | medium | open |
| 72 | `float-right-in-cart-stands-left` | both phone runtimes | 1 | 6 | small | open |
| 73 | `single-column-table-not-fitted` | both phone runtimes | 1 | 6 | medium | open |
| 74 | `line-pitch-one-px-more` | iPhone runtime | 2 | 4 | small | open |
| 75 | `grown-empty-item-keeps-min-width` | iPhone runtime | 1 | 5 | medium | open |
| 76 | `paragraph-measured-one-line-short` | iPhone runtime | 1 | 5 | small | open |
| 77 | `right-float-below-left-float` | iPhone runtime | 1 | 5 | medium | open |
| 78 | `text-with-inline-block-gets-no-runs` | page reader | 1 | 5 | medium | open |
| 79 | `android-drop-cap-too-low` | Android runtime | 2 | 3 | small | open |
| 80 | `android-absolute-badge-without-circle` | Android runtime | 1 | 4 | small | open |
| 81 | `column-start-margin` | iPhone runtime | 1 | 3 | small | open |
| 82 | `pill-row-too-short` | iPhone runtime | 1 | 3 | small | open |
| 83 | `rtl-number-ranges` | iPhone runtime | 1 | 3 | small | open |
| 84 | `table-column-widths-off` | iPhone runtime | 1 | 3 | small | open |
| 85 | `android-image-least-width` | Android runtime | 1 | 2 | small | open |
| 86 | `button-text-weight` | iPhone runtime | 1 | 2 | small | open |
| 87 | `corner-ticks-on-one-sided-border` | iPhone runtime | 1 | 2 | small | open |
| 88 | `hyphens-auto-not-done` | both phone runtimes | 1 | 2 | medium | open |
| 89 | `web-rows-one-px-off` | web runtime | 2 | 1 | small | open |
| 90 | `hebrew-italic-upright` | iPhone runtime | 1 | 1 | small | open |

## A. Page reader and converter

tools/titan/*.mjs and converter/. One builder; extract-fixture.mjs is touched by nearly every entry, so do not split it between two.

### 3. pseudo-without-content-makes-a-box

**::before / ::after without `content` becomes a real box.** Platforms: all (seen on web; on the phones it closes other paths). Damage 9, size small, checked.

- Pages: curriculum-vitae, recipe-floated-photo, api-reference, docs-getting-started, pricing-plans, blog-pull-quote-drop-cap, magazine-feature, product-grid, event-schedule-speakers, product-page, signup-form, faq-membership, greenfold-landing, property-listings
- Cause: tools/titan/extract-fixture.mjs:11358-11381 (root) and :11914-11962 (elements) only test whether the bag is empty. runtimes/web/src/renderer/NodeRenderer.ts:295-296 and PseudoNodeRenderer.ts:92-111 draw whatever arrives, as an empty span, which becomes a flex or grid item.
- Rule: css-content-3 section 2: for ::before and ::after `content: normal` computes to `none`, and `none` generates no box. An empty string "" does generate a box.
- Repair: Do not write the pseudo bag when content is absent, none or normal. Same guard in the web renderer for older documents.
- Design: Float designs, step 0b (phone side guard only).
- Repro:

```html
<style>*::before{box-sizing:border-box}</style><div style="display:flex;gap:20px"><b>A</b><b>B</b></div>
```

- Expected picture: A at the left edge, B 20px behind it. Today an empty item stands before each.

### 5. custom-properties-dropped

**Custom properties (--x) are thrown away, var() is never replaced.** Platforms: all. Damage 10, size medium, checked.

- Pages: admin-dashboard, curriculum-vitae, docs-getting-started, product-page, signup-form, greenfold-landing, property-listings, settings-screen
- Cause: tools/titan/extract-fixture.mjs:1437 (rule bodies) and :6983 (inline style) skip every `--x`; :7470-7485 only marks var() as lossy. tools/titan/post-load-extract.mjs:806 reads only the body colour on the second path. The IR holds raw `var(--gray-100)`; the iPhone log has thousands of "guaranteed-invalid var()" lines.
- Rule: css-variables-1 sections 2 and 3: a custom property cascades and inherits like any property (also from @media rules); var() is replaced per element at computed-value time, with fallback and nesting, BEFORE a shorthand is split. A reference that resolves to nothing makes the declaration invalid at computed-value time (inherit or initial).
- Repair: Keep custom properties in the cascade, inherit them per element, substitute var() before shorthand expansion. Body and root included.
- Note: The report named X:7816 as a third place; that line is the @keyframes parser. It should also substitute, but it is not the cause here. Substituting too late loses border colour and radius, because the shorthand splitter cannot read a var().
- Repro:

```html
<style>:root{--c:red;--s:16px}.k{--c:blue}p{color:var(--c);padding:var(--s);border:1px solid var(--c)}</style><p>a</p><div class="k"><p>b</p></div>
```

- Expected picture: a red with red frame, b blue with blue frame, 16px inner space in both.

### 11. named-entities-missing

**Named characters such as &ldquo; &rsquo; &euro; are printed as code.** Platforms: all. Damage 8, size small, checked.

- Pages: interview-bold-questions, portfolio-masonry, press-release-floated-logo, pricing-plans, news-article-floated-photo, comment-thread, greenfold-landing, order-confirmation-email
- Cause: tools/titan/extract-fixture.mjs:3415 (table: Latin-1 plus a few) and :3465-3492 (unknown names stay as they are, a semicolon is required).
- Rule: HTML section 13.5: the full table of named character references, longest match, including the old names without a semicolon.
- Repair: Use the complete table from the standard as a data file.
- Repro:

```html
<p>&ldquo;it&rsquo;s&rdquo; &euro;5 &hellip; &copy 2026</p>
```

- Expected picture: Curly quotes, euro sign, ellipsis, copyright sign; no "&" on the page.

### 17. inherit-on-non-inherited-property

**`inherit` on box-sizing and other non-inherited properties is sent as a word.** Platforms: all. Damage 9, size small, checked.

- Pages: api-reference, event-schedule-speakers, product-grid, blog-pull-quote-drop-cap
- Cause: tools/titan/extract-fixture.mjs:7151-7281 (propsForBodyRoot) merges html and body, so body keeps `inherit`; elements keep the word too. IR: Generic `box-sizing: inherit`. No runtime can answer it: phones refuse the inline line and the table columns, on the web padded boxes get too big (page numbers 50 instead of 32px).
- Rule: css-cascade-4 section 7.3: `inherit` takes the computed value of the PARENT, for every property. body inherits from html.
- Repair: Resolve `inherit` (and `unset`, `revert` where possible) in the reader against the computed value of the parent, html before body.
- Repro:

```html
<style>html{box-sizing:border-box}*{box-sizing:inherit}</style><div style="width:100px;padding:20px;background:red">x</div>
```

- Expected picture: A red box exactly 100px wide.

### 19. used-sizes-pinned-by-browser-pass

**Second reading pass in the browser writes used pixel sizes for auto sizes.** Platforms: all (seen on phones). Damage 9, size medium, checked.

- Pages: blog-pull-quote-drop-cap, magazine-feature, settings-screen, faq-membership
- Cause: tools/titan/post-load-extract.mjs:367-368 (WRITE_RULES width/height, requirePx). Reached because tools/titan/extract-fixture.mjs:~6870-6885 counts any selector with `[` as unsupported, although it was matched, and through ::first-letter and :checked. extract.log names the four pages.
- Rule: CSS 2.1 sections 10.2 and 10.5: `auto` is the computed value; the used pixel size belongs to the font of the browser that measured it and must not be written as a declaration.
- Repair: Write a size only when the page declares one (or a script set it). Do not count matched [attr] selectors as unsupported.
- Note: Two halves: fewer pages go through the pass, and the pass writes less. Do both.
- Repro:

```html
<style>details[open]{color:red}</style><a style="display:inline-block;padding:10px 22px">Write to us</a><style>p::first-letter{color:red}</style><p>Long text over several lines ...</p>
```

- Expected picture: Link and paragraph as big as their text on every platform, nothing cut off or overlapping.

### 24. inline-svg-content-dropped

**Inline <svg> pictures arrive empty.** Platforms: all. Damage 7, size large, checked.

- Pages: settings-screen, pricing-plans, greenfold-landing, property-listings, weather-forecast
- Cause: tools/titan/extract-fixture.mjs:5133 (WIDGET_ATTR_TAGS) and :5443 (REPLACED_SRC_TAGS) contain neither svg nor its parts; path, rect, circle and use arrive as empty boxes without attributes.
- Rule: HTML section 4.8.16 with css-images-3 section 4: an inline svg is a replaced element with its own size and ratio; SVG 2 `use` copies its target; fill, stroke and currentColor come from the cascade.
- Repair: Write the finished svg (use replaced, currentColor and CSS fill/stroke resolved) as one replaced element with a data address and its size; do not send its parts. The phones need a rasterised copy, as the image files have today.
- Repro:

```html
<svg width="0" height="0"><symbol id="s" viewBox="0 0 24 24"><path d="M4 12l5 5L20 6" stroke="currentColor" fill="none"/></symbol></svg><p style="color:green"><svg width="24" height="24"><use href="#s"/></svg></p>
```

- Expected picture: A green tick, 24 by 24.

### 25. html-presentational-attributes

**width, height, align, valign, bgcolor and image size attributes are ignored.** Platforms: all. Damage 9, size medium, checked.

- Pages: newsletter-email, order-confirmation-email, club-homepage-2008
- Cause: tools/titan/extract-fixture.mjs:11039-11090 (htmlTablePresentationProps) knows border, cellpadding and cellspacing only; tools/titan/extract-fixture.mjs:5463-5490 (replacedSrcFor) carries `src` only; no `align`, `valign` or `bgcolor` anywhere in the file.
- Rule: HTML section 15 (rendering), tables and replaced elements: these attributes are presentational hints, author level with zero specificity, so any author rule beats them. width and height of an image also give its ratio.
- Repair: Map the attributes to declarations below all author rules: width/height (px and %), align (on cells and rows also aligning blocks inside, table align=center as auto margins), valign, bgcolor, img width/height/hspace/vspace/border, <center>, <font>.
- Repro:

```html
<table width="100%"><tr><td bgcolor="#1f3b26" align="center" valign="top" height="120"><img src="a.png" width="60" height="60"></td></tr></table><p align="right">x</p>
```

- Expected picture: Full-width dark green cell 120px high, picture 60 by 60 centred at its top, x at the right.

### 28. minmax-in-repeat-not-parsed

**repeat(2, minmax(0, 1fr)) is kept as an unread expression.** Platforms: phones (web passes it through). Damage 9, size small, checked.

- Pages: product-grid, greenfold-landing
- Cause: GridTemplateColumnsPropertyParser.kt:~59 and GridTemplateRowsPropertyParser.kt:~55 test `value.contains("max(")`, which also hits `minmax(`. IR: {"expr":"repeat(2, minmax(0, 1fr))"}; the iPhone log says "unresolvable, unset".
- Rule: css-grid-1 section 7.2: minmax() is a track size, max() is a math function; compare whole function names.
- Repair: Match min( / max( / calc( / clamp( only at a name boundary. The phone half is in grid-track-forms-not-read.
- Repro:

```html
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px"><b>A</b><b>B</b><b>C</b></div>
```

- Expected picture: Two equal columns, C under A.

### 29. pre-without-default-white-space

**<pre> loses its line breaks.** Platforms: all. Damage 9, size small, checked.

- Pages: api-reference, docs-getting-started
- Cause: tools/titan/extract-fixture.mjs:11267-11291 (resolveWhiteSpace) ends at `normal`, no default for the tag; the text is collapsed at :3936 and :3977.
- Rule: HTML section 15.3.3: pre, listing, plaintext, xmp have `white-space: pre`, textarea `pre-wrap`; the value inherits. The first line break after <pre> is dropped (13.2.6.4.7).
- Repair: Give the tags their default before the cascade, use it for collapsing, and send it.
- Repro:

```html
<pre>
a {
  b: 1;
}</pre>
```

- Expected picture: Three lines, the second indented by two characters.

### 30. element-attributes-not-sent

**details[open] and textarea rows/cols do not reach the runtimes.** Platforms: web (details), all (textarea). Damage 7, size small, checked.

- Pages: faq-membership, comment-thread, signup-form
- Cause: tools/titan/extract-fixture.mjs:5137-5150: the lists of passed attributes lack details, open, rows and cols. The web app draws a closed <details>, all answers of faq-membership are missing.
- Rule: HTML sections 4.11.1 and 15.5.16: an open details shows its content; the height of a textarea is rows times the line height.
- Repair: Send the attributes; web WidgetAttrs passes them on, phones use rows and cols for the default size.
- Repro:

```html
<details open><summary>Q</summary>Answer</details><textarea rows="4" cols="30"></textarea>
```

- Expected picture: Answer visible; text field four lines high.

### 37. shorthand-expanded-over-winning-longhand

**A losing shorthand overwrites a longhand that won.** Platforms: all. Damage 6, size small, checked.

- Pages: newsletter-email, product-grid
- Cause: tools/titan/extract-fixture.mjs:6907 (copyInDocumentOrder), :7034 and :~1530 (resolveLayeredCascade) keep the order in which a name first appeared, so the later split wins. IR: PaddingLeft 32 instead of 20 (newsletter), PaddingBottom 0 instead of 40 (product-grid).
- Rule: css-cascade-4 section 6: importance, specificity and order are decided per longhand, after the shorthand is split.
- Repair: Split shorthands before the cascade, or write each winner behind the losers it overrides.
- Repro:

```html
<style>.p{padding-left:20px!important}.a .b{padding-bottom:40px}.b{padding:0 12px}</style><div class="p" style="padding:24px 32px">x</div><div class="a"><div class="b">y</div></div>
```

- Expected picture: x 20px from the left; 40px free under y.

### 39. body-root-is-an-empty-sibling

**The body is sent as an empty box before its children.** Platforms: all. Damage 8, size medium, checked.

- Pages: signup-form
- Cause: tools/titan/extract-fixture.mjs:9895-9912 (bodyDeclaresAbsoluteHeight) nests the children only for an absolute `height`. signup-form has min-height:100vh, so the card starts one screen too low. In all 30 IRs the body-root has no children.
- Rule: CSS 2.1 sections 8.4, 9.1 and 10.7: the children of body stand inside its content box; min-height and padding belong to the box that holds them.
- Repair: Nest the children whenever body declares height, min-height, or display flex or grid; plain bodies may stay flat.
- Design: Touches the page-view designs: decide it together with body-padding-applied-twice.
- Repro:

```html
<body style="min-height:100vh;padding:16px;background:#eee"><div style="background:white">card</div></body>
```

- Expected picture: Card at 16px from the top; page exactly one screen high.

### 46. bold-lost-when-text-has-pieces

**<strong> loses its weight when the text also has a <br> or a kept child.** Platforms: all. Damage 4, size small, checked.

- Pages: club-homepage-2008, order-confirmation-email, library-hebrew
- Cause: tools/titan/phrase-runs.mjs:19 refuses fontWeight when the text has pieces, phrase-styles.mjs settleTextStyles then drops it; extract.log names the pages. The comment that phones cannot join <strong> is out of date since wave 59.
- Rule: HTML section 15.3.4 (strong, b: bolder) applies whatever else stands in the line.
- Repair: Keep the element, or write ranges per piece.
- Repro:

```html
<p><strong>Total</strong> 5<br>thanks</p>
```

- Expected picture: "Total" bold.

### 57. state-pseudo-classes-not-matched

**:checked, :disabled and similar never match.** Platforms: all. Damage 5, size small, checked.

- Pages: settings-screen
- Cause: tools/titan/extract-fixture.mjs:~5557 (SUPPORTED_PSEUDOS) lacks them; the pseudo-element rules are rebuilt with the same matcher (tools/titan/post-load-extract.mjs:1290-1310).
- Rule: selectors-4 section 12: they match from the attributes of the document (checked, disabled, required, placeholder-shown ...).
- Repair: Match these from the attributes in the static matcher.
- Repro:

```html
<style>input:checked+span::after{left:20px}span{position:relative;display:block;width:44px;height:24px;background:#ccc}span::after{content:"";position:absolute;left:2px;top:2px;width:20px;height:20px;background:white}</style><input type="checkbox" checked hidden><span></span>
```

- Expected picture: White square at the right half.

### 61. lang-lost-in-re-extraction

**The second reading pass forgets lang and dir of <html>.** Platforms: phones. Damage 3, size small, checked.

- Pages: magazine-feature, blog-pull-quote-drop-cap
- Cause: tools/titan/post-load-extract.mjs:1005-1009 (buildSyntheticHtml) writes a bare <html>; tools/titan/extract-fixture.mjs:9776 (documentLanguage) then finds nothing.
- Rule: HTML section 3.2.6.1: lang inherits from the root; it decides fonts, quotes and hyphenation.
- Repair: Copy the attributes of <html> and <body>.
- Repro:

```html
<html lang="de"><style>p::first-letter{color:red}</style><p><q>Wort</q></p>
```

- Expected picture: German quotation marks.

### 66. font-shorthand-does-not-reset

**`font:` leaves style and weight of the old value.** Platforms: all. Damage 3, size small, checked.

- Pages: restaurant-menu
- Cause: FontExpander.kt:93-133 only writes what it finds; only line-height is reset (after :150).
- Rule: css-fonts-4 section 2.7: the shorthand resets every part it does not name to its initial value.
- Repair: Write font-style, font-weight, font-variant-caps and font-stretch as normal when missing.
- Repro:

```html
<h2 style="font:20px Georgia">Menu</h2>
```

- Expected picture: Not bold.

### 67. code-font-lost-in-merged-text

**<code> inside a merged sentence loses its font.** Platforms: all. Damage 2, size small, checked.

- Pages: contact-corporate
- Cause: tools/titan/phrase-styles.mjs:14-16 knows bolder and italic only.
- Rule: HTML section 15.3.4: code, kbd, samp, tt use monospace, and monospace alone means 13px.
- Repair: Add family and size to the text ranges, or keep the element.
- Repro:

```html
<p>Send <code>ref-12</code> to us.<br>x</p>
```

- Expected picture: ref-12 in a fixed-width font.

### 68. font-smoothing-not-inherited

**-webkit-font-smoothing on body does not reach the text.** Platforms: web. Damage 2, size small, checked.

- Pages: settings-screen
- Cause: tools/titan/extract-fixture.mjs:9977 (ROOT_INHERITED_TRIGGER_PROPS) lacks it.
- Rule: The property is inherited; the body-root is an empty sibling, so the value must be handed down.
- Repair: Add the name to the list.
- Repro:

```html
<body style="-webkit-font-smoothing:antialiased"><p>x</p></body>
```

- Expected picture: Thinner strokes, as in Chrome.

### 78. text-with-inline-block-gets-no-runs

**Order of text and inline boxes is not written for some lines.** Platforms: phones. Damage 5, size medium, **open**.

- Pages: comment-thread
- Cause: tools/titan/extract-fixture.mjs: seen on the author line of comment-thread; the place that skips `_runs` was not found.
- Rule: CSS 2.1 section 9.4.2: text and inline boxes share one line in source order.
- Repair: Write runs whenever inline boxes and text stand together; first find the rule that skips it.
- Repro:

```html
<p><b>Ann</b> <span style="display:inline-block;padding:2px 6px">host</span> 2 h ago</p>
```

- Expected picture: One line: Ann, box, time.


## B. Both phone runtimes

The same rule on both phones, one half each. Give the Swift half to the iPhone builder and the Kotlin half to the Android builder; both use the same test page. (The web part of grid-track-forms-not-read goes to the web builder.)

### 1. box-sizing-refuses-inline-line

**box-sizing on a word in a sentence breaks the sentence into blocks.** Platforms: iPhone and Android. Damage 10, size small, checked.

- Pages: interview-bold-questions, recipe-floated-photo, portfolio-masonry, api-reference, docs-getting-started, library-hebrew, restaurant-menu, blog-pull-quote-drop-cap, encyclopedia-entry-infobox, magazine-feature, pricing-plans, news-article-floated-photo, shopping-cart, event-schedule-speakers, comment-thread, faq-membership, product-page, signup-form, contact-corporate, weather-forecast
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/inline/InertInitialValue.swift:35 and runtimes/compose/src/main/java/com/styleconverter/runtime/typography/inline/InertInitialValue.kt:41 accept only CONTENT_BOX; the default branch of InlineSpanRing (.kt:~420, .swift:~405) then refuses the member. 46 page and tag pairs in the 30 IRs carry BORDER_BOX on such members.
- Rule: css-sizing-3 section 3.3 with CSS 2.1 section 10.3.1: width and height do not apply to an inline, non-replaced box, so box-sizing has no effect on it, whatever its value.
- Repair: Treat every value of box-sizing (typed and Generic) as without effect on an inline member. Do this first: it uncovers most of the others.
- Design: Also step 0a of both float designs. Build it once.
- Repro:

```html
<style>*{box-sizing:border-box}</style><p>one <em>two</em> three</p>
```

- Expected picture: One line: one two three.

### 4. margin-in-em-or-rem-stops-collapse

**One margin in em or rem switches margin collapsing off for the whole block.** Platforms: iPhone and Android. Damage 8, size small, checked.

- Pages: signup-form, restaurant-menu, property-listings, product-grid, pricing-plans, news-article-floated-photo, library-hebrew, interview-bold-questions, event-schedule-speakers, docs-getting-started, admin-dashboard, product-page, curriculum-vitae, greenfold-landing
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/spacing/BlockMarginCollapse.kt (plainPxOrNull) and runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/spacing/MarginCollapse.swift, MarginCollapsePlanner.swift:~174 give up on anything but px. The iPhone log names 12 of the pages. The default margins of p and h1 vanish with the plan.
- Rule: CSS 2.1 section 8.3.1 works on used values: em, rem and percent margins become px first.
- Repair: Resolve em against the font size of the box itself, rem against the root, percent against the container width. If the plan is refused, keep the default margins.
- Repro:

```html
<h2 style="margin:0 0 .5em">Title</h2><p>one</p><p>two</p>
```

- Expected picture: 10 to 12px under the title, 16px between the paragraphs.

### 6. radius-does-not-clip-replaced-content

**Pictures ignore border-radius.** Platforms: iPhone and Android. Damage 8, size small, checked.

- Pages: admin-dashboard, curriculum-vitae, interview-bold-questions, portfolio-masonry, recipe-floated-photo, library-hebrew, event-schedule-speakers, shopping-cart, comment-thread, greenfold-landing, property-listings
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/images/ReplacedImageContent.kt and runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/images/ReplacedImageContent.swift draw a plain rectangle; runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/borders/radius/BorderRadiusApplier.swift:106-120 clips only for overflow.
- Rule: css-backgrounds-3 section 5.3: the content of a replaced element is always trimmed to the content edge curve, whatever overflow says.
- Repair: Clip replaced content to the radius minus border and padding.
- Repro:

```html
<img src="a.png" width="80" height="80" style="border-radius:50%">
```

- Expected picture: A round picture.

### 7. text-beside-floats

**No text beside a floated picture.** Platforms: iPhone and Android. Damage 9, size large, checked.

- Pages: news-article-floated-photo, club-homepage-2008, shopping-cart, comment-thread, recipe-floated-photo, blog-pull-quote-drop-cap, encyclopedia-entry-infobox, magazine-feature
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/layout/FloatAvoidPlan.swift and runtimes/compose/src/main/java/com/styleconverter/runtime/layout/FloatAvoidPlan.kt take only childless px floats without margin and one such box behind; everything else is stacked.
- Rule: CSS 2.1 section 9.5: lines beside a float are shortened, lines below it are full width; a box with its own formatting context stands beside the float.
- Repair: As designed.
- Design: Covered by the float designs (float-ios.md, float-android.md). Not in their first version: justified or hyphenated text beside the float, floats in vertical or right-to-left text.
- Repro:

```html
<img src="a.png" width="120" height="90" style="float:left;margin:0 12px 6px 0"><p>Long text ... over many lines ...</p>
```

- Expected picture: Text at the right of the picture, below it full width.

### 8. styled-controls-keep-native-look

**Buttons and fields with author styles are drawn as grey native controls inside the styled box.** Platforms: iPhone and Android. Damage 10, size large, checked.

- Pages: comment-thread, product-page, signup-form, shopping-cart, product-grid, contact-corporate
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/widgets/UAWidgetsResolve.swift:~124 and the Kotlin twin look at `appearance` only; UAButtonBox (.kt:~57) keeps the drawn replica when the label is centred or one of its properties is missing; fields have fixed sizes (153 wide, 36 high).
- Rule: css-ui-4 section 7 (appearance: auto): as soon as the author sets background or border on a button, text field, select or textarea, the native look is off. It is then an ordinary box with the author font, colour and padding; a button centres its label in both directions; value or placeholder stands inside a field.
- Repair: One rule for "native look off", used for button, input text types, select and textarea; checkbox and radio stay native. Then draw through the ordinary box path.
- Note: That a flexed field paints its own width (shopping-cart, newsletter field) is taken as part of this; not proven separately.
- Repro:

```html
<button style="background:#2f7d4f;color:white;border:0;border-radius:8px;padding:12px 20px;font:600 16px Arial">Buy</button><input style="border:1px solid #ccc;padding:10px;width:100%" placeholder="Mail">
```

- Expected picture: Green rounded button with white text; white field across the page with grey "Mail".

### 9. collapse-plan-gives-up-for-whole-block

**Lists, floats and nested blocks switch margin collapsing off.** Platforms: iPhone and Android. Damage 6, size large, checked.

- Pages: recipe-floated-photo, news-article-floated-photo, press-release-floated-logo, club-homepage-2008, shopping-cart, comment-thread, portfolio-masonry, product-page, greenfold-landing, weather-forecast, settings-screen, property-listings, faq-membership, newsletter-email, restaurant-menu, pricing-plans
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:~505-518 (lists with markers) and :566-570 (floats), runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/spacing/MarginCollapsePlanner.swift:~151. Reasons in the iPhone log: floated child, out-of-flow child, inline-level child, nested chain, self-collapsing child.
- Rule: CSS 2.1 section 8.3.1: boxes out of flow and floats are skipped, list items collapse like other blocks, and nested first and last margins join into one maximum.
- Repair: Refuse the pair, not the block. Work reason by reason, most frequent first.
- Design: The float reason belongs to the float designs; the rest does not.
- Repro:

```html
<ul><li><p>a</p></li><li><p>b</p></li></ul><div><div><p>c</p></div></div><p>d</p>
```

- Expected picture: 16px between all four lines.

### 10. inherited-text-properties-refuse-inline-member

**letter-spacing, small caps, colour `inherit`, line-height or direction on a word break the sentence.** Platforms: iPhone and Android. Damage 7, size medium, checked.

- Pages: club-homepage-2008, product-page, interview-bold-questions, magazine-feature, portfolio-masonry, encyclopedia-entry-infobox, restaurant-menu, library-hebrew, api-reference, docs-getting-started, event-schedule-speakers
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/inline/InlineSpanRing.swift (admit, colour at :~615) and runtimes/compose/src/main/java/com/styleconverter/runtime/typography/inline/InlineSpanRing.kt (:~420, :~645) have no case for LetterSpacing, FontVariantCaps, LineHeight, Direction, for a colour without srgb and for padding in em.
- Rule: CSS 2.1 section 9.4.2: a style never takes an inline box out of its line; each property applies to its own piece of text.
- Repair: Add the properties to the member styles of the text line; a value equal to the inherited one has no effect; em against the font size of the member.
- Note: Becomes visible only after box-sizing-refuses-inline-line.
- Repro:

```html
<p>one <span style="letter-spacing:2px;font-variant:small-caps;color:inherit">Two</span> three <a style="padding:0 .3em;background:#eee">four</a></p>
```

- Expected picture: One line, "Two" spaced and in small capitals.

### 13. grid-items-not-stretched

**Grid items keep the width of their content.** Platforms: iPhone and Android. Damage 9, size medium, checked.

- Pages: admin-dashboard, curriculum-vitae, event-schedule-speakers, weather-forecast, greenfold-landing, product-page
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/layout/grid/CSSGridLayout.swift measures with sizeThatFits(.unspecified) and places at the own size; GridStretchWidth.swift helps only empty items in px columns; runtimes/compose/src/main/java/com/styleconverter/runtime/layout/grid/GridRenderer.kt:275-310 fills only the height.
- Rule: css-grid-1 section 6.2 and css-align-3 section 6.1: an item with auto size and justify-self normal or stretch fills its grid area; the height is then worked out at that width (also from aspect-ratio).
- Repair: Measure and place each item at the width of its area unless it declares a size or another alignment. iPhone must inject the width into the paint chain, as the flex path does.
- Note: The temperature bars of weather-forecast (percent positions inside a cell, iPhone) follow from this.
- Repro:

```html
<div style="display:grid;grid-template-columns:1fr 1fr;gap:10px"><div style="background:red">a</div><div style="background:blue">b</div></div>
```

- Expected picture: Two boxes, each half the page wide.

### 15. grid-track-forms-not-read

**Grid columns in rem, percent, max-content, minmax() and auto-fit are dropped.** Platforms: all. Damage 9, size medium, checked.

- Pages: curriculum-vitae, contact-corporate, weather-forecast, product-grid, greenfold-landing
- Cause: IR forms: 36 (percent), "max-content", {"original":{"v":3.5,"u":"REM"}}, flat min and max, repeat "auto-fit". runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/layout/grid/GridExtractor.swift:~139-190 reads objects only; runtimes/compose/src/main/java/com/styleconverter/runtime/layout/grid/GridRenderer.kt:1147-1204 has no rem, no max-content, repeat as a number only; runtimes/web/src/engine/layout/grid/_grid_shared.ts:17-47 does not know `original`.
- Rule: css-grid-1 sections 7.2 and 7.2.3: a track is any length, percentage, fr, min-content, max-content, auto, minmax() or fit-content(); repeat(auto-fill or auto-fit) counts the tracks from the container width.
- Repair: One track reader per runtime for all forms, using the common length reader.
- Note: Three builders, one small part each. product-grid and greenfold need minmax-in-repeat-not-parsed first.
- Repro:

```html
<div style="display:grid;grid-template-columns:3.5rem 36% max-content 1fr;gap:8px"><b>A</b><b>B</b><b>C</b><b>D</b></div><div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr))"><i>1</i><i>2</i><i>3</i></div>
```

- Expected picture: A 56px, B 36 percent, C as wide as its letter, D the rest; second grid with two columns on a phone.

### 18. table-rows-with-box-sizing-refused

**A table loses its common columns when rows carry box-sizing.** Platforms: iPhone and Android. Damage 9, size small, checked.

- Pages: encyclopedia-entry-infobox, event-schedule-speakers, api-reference, library-hebrew
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/table/TableSpanGrid.swift:70 and runtimes/compose/src/main/java/com/styleconverter/runtime/table/TableSpanGrid.kt:70 (isPlainTrack) allow only Display. CollapsedBorderConflict takes typed BoxSizing but not the Generic one.
- Rule: CSS 2.1 section 17.5: rows and row groups have no width, padding or margin of their own; properties without effect there must not change the path.
- Repair: Skip every property that has no effect on a row or group (box-sizing, margins, inherited text properties already handed down).
- Repro:

```html
<style>*{box-sizing:border-box}</style><table><tr><td>a</td><td>long text here</td></tr><tr><td>longer</td><td>b</td></tr></table>
```

- Expected picture: Second column starts at the same x in both rows.

### 21. lone-or-textless-inline-content-has-no-line

**A single button, link or picture ignores text-align; inline boxes without text are stacked.** Platforms: iPhone and Android. Damage 7, size medium, checked.

- Pages: portfolio-masonry, faq-membership, event-schedule-speakers, shopping-cart, product-grid, comment-thread
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/layout/InlineAtomFlow.swift:~124 and runtimes/compose/src/main/java/com/styleconverter/runtime/layout/InlineAtomFlow.kt:~131 make a line only from two boxes on; InlineRunPlan (.swift:50, .kt:68) stops without `runs`; the atom layout reads no text-align.
- Rule: CSS 2.1 sections 9.4.2 and 9.2.1.1, css-text-3 section 7.1: any inline-level content of a block makes line boxes, even a single box, and text-align places the content of the line.
- Repair: One line path for all inline-level children, from one box on, with text-align (start, end, left, right, center).
- Repro:

```html
<div style="text-align:center"><a style="display:inline-block;padding:8px;background:#ddd">Go</a></div><div><s>9</s> <b>7</b></div><div style="text-align:center"><img src="a.png" width="40" height="40"></div>
```

- Expected picture: Button and picture in the middle; 9 and 7 side by side.

### 23. pseudo-declarations-half-understood

**::before / ::after with position, margin, radius or shadow are refused.** Platforms: iPhone and Android. Damage 8, size medium, checked.

- Pages: recipe-floated-photo, settings-screen, docs-getting-started, product-page
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/content/PseudoBoxBridge.swift (default branch) and PseudoTextBridge, PseudoTextFold.swift ("runs own the content slot"); runtimes/compose/src/main/java/com/styleconverter/runtime/content/PseudoGeneratedBox.kt (else branch): one unknown declaration refuses the whole box. The values are raw CSS words, the length reader takes px only.
- Rule: css-pseudo-4 section 4.1: a generated box is an ordinary child box, first or last in its element, and takes every property.
- Repair: Send typed declarations for pseudo elements (converter), let the phones insert an ordinary generated child, also when the element has runs.
- Note: Joins the reports on step circles, switch knobs, breadcrumb slashes and lost margins. The converter part belongs to the reader and converter builder.
- Repro:

```html
<style>li{position:relative;padding-left:40px;list-style:none}li::before{content:"1";position:absolute;left:0;top:0;width:28px;height:28px;border-radius:50%;background:#c33;color:white;text-align:center}a+a::before{content:"/";margin:0 8px}</style><ul><li>Mix <b>well</b></li></ul><a>x</a><a>y</a>
```

- Expected picture: Red circle with a 1 left of the text; x / y.

### 34. links-in-sentence-taken-as-atom-row

**Two links in a sentence tear the sentence apart.** Platforms: iPhone and Android. Damage 7, size small, checked.

- Pages: signup-form, newsletter-email
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:3921 gives up the run order when a row of atoms exists; runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:2350-2404 takes the atom layout, which draws the whole text first and the links below. InlineAtomFlow.isAtom counts a text-only <a> as an atom.
- Rule: CSS 2.1 section 9.2.2: <a> is a plain inline box, not an atomic one; its text breaks with the line.
- Repair: When the block has runs, use the text line; let <a> count as an atom only in a block without text.
- Repro:

```html
<p>I accept the <a href="#">terms</a> and the <a href="#">privacy notice</a>.</p>
```

- Expected picture: One sentence with two links.

### 42. multicol-order

**Columns are filled by height instead of in order.** Platforms: iPhone and Android. Damage 8, size medium, checked.

- Pages: portfolio-masonry
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/columns/MulticolBoxTree.swift:184 and runtimes/compose/src/main/java/com/styleconverter/runtime/columns/MulticolBoxTree.kt:154 refuse box-sizing (log: "multicol: no box plan ... box-sizing"); the fallback puts each box into the shortest column.
- Rule: css-multicol-1 sections 3 and 7.1: the content flows down the first column, then the second; the height is the smallest that fits (balance).
- Repair: Resolve border-box sizes instead of refusing; let the fallback keep source order too.
- Repro:

```html
<style>*{box-sizing:border-box}</style><div style="columns:2"><div style="height:80px;background:red">1</div><div style="height:40px;background:green">2</div><div style="height:60px;background:blue">3</div></div>
```

- Expected picture: 1 left; 2 and 3 right.

### 43. heading-loses-bold-with-child

**A heading with a link inside is drawn thin.** Platforms: iPhone and Android. Damage 5, size small, checked.

- Pages: property-listings, shopping-cart
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/typography/UAHeadingFoldGate.kt:84 and the Swift twin (standsDown) take the heading font away when the children cannot be joined to one line.
- Rule: HTML section 15.3.6: h1 to h6 have their own size and weight, always; children inherit it.
- Repair: Always put the default font on the heading and hand it down.
- Note: An earlier attempt is held back in tools/titan/results/wave54-ua-heading-face; read why first.
- Repro:

```html
<h3><a href="#">Oak Street 4</a></h3><h1>Your <span style="display:inline-block">basket</span></h1>
```

- Expected picture: Both bold and large.

### 45. table-cell-with-display-block

**<td style="display:block"> is not drawn as a block.** Platforms: iPhone and Android. Damage 7, size small, checked.

- Pages: order-confirmation-email
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/table/TableContentsFixup.kt:~161 and runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/table/TableContentsFixup.swift:210, :224 accept only div, p or no tag.
- Rule: CSS 2.1 section 17.2.1: a box in a row that is not a cell gets an anonymous cell around it; the tag does not matter, only display.
- Repair: Accept every tag whose computed display is block.
- Repro:

```html
<table><tr><td style="display:block;width:100%">A</td><td style="display:block">B</td></tr></table>
```

- Expected picture: A above B.

### 55. caption-wrapper-too-wide

**A table caption takes the page width, not the table width.** Platforms: iPhone and Android. Damage 5, size medium, checked.

- Pages: encyclopedia-entry-infobox
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/table/TableCaptionWrapper.swift (its own header says "the wrapper is as wide as its container") and the Kotlin twin.
- Rule: CSS 2.1 section 17.4: the box around table and caption is as wide as the table; the caption is laid out in that width.
- Repair: Give the wrapper the measured table width; a floated table shrinks as a whole.
- Design: The float around it is in the float designs, the width is not.
- Repro:

```html
<table style="width:200px"><caption>Name</caption><tr><td>x</td></tr></table>
```

- Expected picture: "Name" centred over 200px.

### 56. rounded-fieldset-refused

**A <fieldset> with round corners shows its legend inside.** Platforms: iPhone and Android. Damage 5, size medium, checked.

- Pages: signup-form
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/borders/FieldsetBox.swift:167-174 and runtimes/compose/src/main/java/com/styleconverter/runtime/borders/FieldsetBox.kt:161-168 refuse any radius (log: "drawn as a plain block: BorderTopLeftRadius").
- Rule: HTML section 15.3.13: the legend stands on the top border; border-radius, background picture and shadow do not change that.
- Repair: Draw the rounded border as one path with a gap for the legend.
- Repro:

```html
<fieldset style="border:1px solid #888;border-radius:10px"><legend>Plan</legend>x</fieldset>
```

- Expected picture: "Plan" in a gap of the rounded top line.

### 62. flex-basis-em-ignored

**flex-basis in em or rem is ignored.** Platforms: iPhone and Android. Damage 4, size small, checked.

- Pages: api-reference
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/layout/flexbox/FlexboxExtractor.swift:229-272 and runtimes/compose/src/main/java/com/styleconverter/runtime/core/placement/ItemPlacementExtractor.kt:154-160 read px only.
- Rule: css-flexbox-1 section 7.2.1: flex-basis takes any length.
- Repair: Use the common length reader.
- Repro:

```html
<div style="display:flex"><b style="flex:0 0 10em">a</b><b>b</b></div>
```

- Expected picture: b starts 160px from the left.

### 65. del-strike-lost-outside-a-line

**<del>, <ins>, <s> lose their line when they stand alone.** Platforms: iPhone and Android. Damage 3, size small, checked.

- Pages: product-grid
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/typography/inline/PhraseMember.kt:49 and the Swift twin hold this table; only the text line uses it.
- Rule: HTML section 15.3.4: del, s, strike are struck through, ins and u underlined, wherever they stand.
- Repair: Use the same table for the default style of any element.
- Repro:

```html
<div style="display:flex;gap:8px"><del>20</del><b>15</b></div>
```

- Expected picture: 20 struck through.

### 69. rtl-table-refused

**Right-to-left tables have no common columns.** Platforms: Android (seen), iPhone by code. Damage 8, size medium, **open**.

- Pages: library-hebrew
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/table/TableSpanGrid.kt:118 and the Swift twin return nothing for Direction RTL. The table in the IR carries no Direction of its own (header, main and body do), so it is open whether this line or only the box-sizing one refuses it.
- Rule: CSS 2.1 section 17.5: with direction rtl on the table the first column is the right one; otherwise the same layout.
- Repair: Repair the row rule first, then look again; then mirror the tracks instead of refusing. After the row repair the table may come out UNMIRRORED if the inherited direction is not read.
- Repro:

```html
<div dir="rtl"><table><tr><td>a</td><td>long text</td></tr><tr><td>longer</td><td>b</td></tr></table></div>
```

- Expected picture: First column at the right, equal in both rows.

### 72. float-right-in-cart-stands-left

**The price with float:right stands at the left.** Platforms: iPhone and Android. Damage 6, size small, **open**.

- Pages: shopping-cart
- Cause: Not traced; the side is read correctly in the float code.
- Rule: CSS 2.1 section 9.5.1.
- Repair: Look again after the float work.
- Design: Covered by the float designs (float-ios.md, float-android.md). Expected to go with them.
- Repro:

```html
<div style="overflow:hidden"><span style="float:right">9.90</span>Tea</div>
```

- Expected picture: Tea at the left, 9.90 at the right, same line.

### 73. single-column-table-not-fitted

**A table with one column runs out of the page.** Platforms: iPhone and Android. Damage 6, size medium, **open**.

- Pages: newsletter-email
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/table/TableSharedColumns.swift:20 and the Kotlin twin :25 require more than one column. Whether this alone causes the picture was not proven; html-presentational-attributes and picture sizes also act here.
- Rule: CSS 2.1 section 17.5.2.2: one column follows the same rule: between least and preferred width, never wider than the container unless the content cannot be narrower.
- Repair: Recheck after html-presentational-attributes, then allow one column.
- Repro:

```html
<table><tr><td>A long sentence that must break on a phone, because it is wider than the page</td></tr></table>
```

- Expected picture: Text breaks inside the page.

### 88. hyphens-auto-not-done

**hyphens: auto does nothing.** Platforms: iPhone and Android. Damage 2, size medium, **open**.

- Pages: magazine-feature
- Cause: Only logged on iPhone; Android not read.
- Rule: css-text-3 section 5.4: with a known language words may break with a hyphen.
- Repair: Leave for later; needs lang-lost-in-re-extraction.
- Repro:

```html
<p lang="en" style="width:120px;hyphens:auto">extraordinary circumstances</p>
```

- Expected picture: extraordi- / nary ...


## C. iPhone runtime only

runtimes/swiftui.

### 22. block-fill-for-non-block-boxes

**Floats, inline-flex boxes and block pictures are stretched over the page.** Platforms: iPhone. Damage 8, size small, checked.

- Pages: club-homepage-2008, pricing-plans, shopping-cart, newsletter-email
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:1381-1412 leaves out only absolute boxes, inline ones, atoms, boxes with a ratio, some tags and tables.
- Rule: CSS 2.1 sections 10.3.5 and 10.3.9: floats and inline-block, inline-flex, inline-grid shrink to fit; section 10.3.4: a block-level picture keeps its own or its declared width.
- Repair: Add float, INLINE_FLEX, INLINE_GRID and replaced elements to the exceptions (Android: AtomicInlineShrinkToFit).
- Design: Float part also in float-ios.md; the rest is not.
- Repro:

```html
<ul style="list-style:none"><li style="float:left;padding:4px">A</li><li style="float:left;padding:4px">B</li></ul><span style="display:inline-flex;border:1px solid">1</span><img src="a.png" width="60" style="display:block">
```

- Expected picture: A and B side by side; small frame; picture 60 wide.

### 26. italic-measured-upright

**Italic text is measured with another face than it is drawn with.** Platforms: iPhone. Damage 6, size small, checked.

- Pages: interview-bold-questions, news-article-floated-photo, greenfold-landing, magazine-feature, blog-pull-quote-drop-cap, restaurant-menu
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:~6795 draws with .italic(), :~6942 measures an upright face with an added slant.
- Rule: CSS 2.1 section 10.8 needs one font for measuring and painting.
- Repair: Measure with the face that is drawn; slant only when the family has no italic.
- Note: The report "text broken twice" on restaurant-menu is joined here; that page is probable, not proven.
- Repro:

```html
<p style="font-style:italic;width:300px;background:#eee">Three lines of italic serif text ...</p><h2>Next</h2>
```

- Expected picture: Text ends inside its grey box.

### 27. object-fit-cover-spills

**object-fit: cover paints outside its box.** Platforms: iPhone. Damage 8, size small, checked.

- Pages: product-grid, shopping-cart, property-listings
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/images/ReplacedImageContent.swift:~238-246: `.clipped()` stands before the frame (cases cover and none).
- Rule: css-images-3 section 5.5: the picture is fitted into the content box and clipped there.
- Repair: Frame first, then clip.
- Repro:

```html
<img src="wide.png" style="width:100px;height:100px;object-fit:cover">
```

- Expected picture: A 100 by 100 square, nothing outside.

### 35. text-width-in-flex-item

**Text in a flex item breaks at the width of the row, not of the item.** Platforms: iPhone. Damage 7, size medium, checked.

- Pages: greenfold-landing, api-reference
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:3367-3382 (textWrapWidth) uses the width of the containing block.
- Rule: css-flexbox-1 section 9.7: the item gets its used width first, its text is laid out in that width.
- Repair: Hand the solved item width down as the wrap width.
- Note: The page api-reference is probable, not proven.
- Repro:

```html
<div style="display:flex;gap:12px"><i style="flex:none;width:40px">x</i><p>A sentence that needs two lines on a phone screen</p></div>
```

- Expected picture: Text breaks inside the page, nothing cut.

### 40. font-family-table

**Georgia, Menlo, Verdana, Helvetica and others are replaced by Inter.** Platforms: iPhone. Damage 4, size small, checked.

- Pages: pricing-plans, encyclopedia-entry-infobox, blog-pull-quote-drop-cap, magazine-feature
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/font/FontFamilyApplier.swift and its neighbours; the log lists the families as "installed but not used"; ui-sans-serif is taken as final generic name.
- Rule: css-fonts-4 section 5.3: the first installed family in the list is used.
- Repair: Ask the system for each name in order. Expect changed test pictures.
- Note: The conformance tests compare against pictures with chosen fonts; keep the capture rule behind the test switch.
- Repro:

```html
<p style="font-family:Georgia,serif">Georgia</p>
```

- Expected picture: Drawn in Georgia.

### 41. image-size-in-rem-ignored

**Picture sizes in rem, em or vw are ignored.** Platforms: iPhone. Damage 8, size small, checked.

- Pages: admin-dashboard
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/images/ReplacedBoxSizing.swift:119-128 takes px and percent only.
- Rule: CSS 2.1 section 10.3.2: any declared length counts.
- Repair: Use the resolved length.
- Note: The Kotlin twin tests px only in the same way (hasDefiniteSize); check it with the same picture.
- Repro:

```html
<img src="a.png" style="width:2.25rem;height:2.25rem">
```

- Expected picture: 36 by 36.

### 50. radius-in-rem-lost

**border-radius in rem or em is lost.** Platforms: iPhone. Damage 6, size small, checked.

- Pages: pricing-plans
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/borders/radius/BorderRadiusExtractor.swift:95-130 knows percent and px.
- Rule: css-backgrounds-3 section 5.1: length or percentage.
- Repair: Use the common length reader.
- Note: More pages after custom-properties-dropped (variables like --radius:.5rem).
- Repro:

```html
<div style="border-radius:1rem;background:red;padding:20px">x</div>
```

- Expected picture: Corners of 16px.

### 51. text-align-right-mirrored-in-rtl

**text-align: right becomes left in right-to-left text.** Platforms: iPhone. Damage 6, size small, checked.

- Pages: library-hebrew
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/wrapping/TextAlignExtractor.swift:17-18 maps right to trailing, which SwiftUI mirrors.
- Rule: css-text-3 section 7.1: left and right are physical; only start and end follow the direction.
- Repair: Turn left and right into leading or trailing with the direction of the box.
- Repro:

```html
<p dir="rtl" style="text-align:right">abc</p><p dir="rtl" style="text-align:left">abc</p>
```

- Expected picture: First at the right, second at the left.

### 52. small-caps-shrinks-capitals

**small-caps also shrinks real capitals.** Platforms: iPhone. Damage 3, size small, checked.

- Pages: interview-bold-questions, restaurant-menu, magazine-feature
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:6802 uses smallCaps(); also runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/font-variant/FontVariantCapsApplier.swift:14.
- Rule: css-fonts-4 section 6.6: small-caps changes lower-case letters only.
- Repair: lowercaseSmallCaps(); smallCaps() only for all-small-caps.
- Repro:

```html
<p style="font-variant:small-caps">Noor Ali</p>
```

- Expected picture: N and A larger than the rest.

### 63. table-cell-text-align

**text-align in a table cell has no effect without a width.** Platforms: iPhone. Damage 4, size small, checked.

- Pages: order-confirmation-email
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:~5213 fills the line only when a width is declared; blocks get one from the block fill, cells do not.
- Rule: css-text-3 section 7.1 with CSS 2.1 section 17.5: the line is as wide as the cell.
- Repair: Fill inside cells laid out by the table tracks.
- Repro:

```html
<table width="100%"><tr><td>Tea</td><td style="text-align:right">9.90</td></tr></table>
```

- Expected picture: 9.90 at the right edge.

### 70. column-flex-items-not-stretched

**Items of a column flex box hug their text.** Platforms: iPhone. Damage 5, size medium, **open**.

- Pages: product-grid, admin-dashboard
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:4417 and :4610-4622 inject the stretch width only when flexContentSize is known; whether it is unknown for a card with auto width was not proven.
- Rule: css-flexbox-1 section 9.4 step 11.
- Repair: Take the width the container was laid out with.
- Repro:

```html
<div style="display:flex;flex-direction:column"><a style="background:red">x</a></div>
```

- Expected picture: Red bar across the page.

### 74. line-pitch-one-px-more

**Lines are 1px further apart.** Platforms: iPhone. Damage 4, size small, **open**.

- Pages: interview-bold-questions, recipe-floated-photo
- Cause: Guess: the natural height is rounded up before the spacing is added.
- Rule: CSS 2.1 section 10.8.1: the line height is used as it is.
- Repair: Measure on one page first.
- Repro:

```html
<p style="line-height:1.55;font-size:17px">many lines</p>
```

- Expected picture: 26.35px per line.

### 75. grown-empty-item-keeps-min-width

**An empty item with flex:1 paints only its least width.** Platforms: iPhone. Damage 5, size medium, **open**.

- Pages: restaurant-menu
- Cause: Not traced (dotted leader between dish and price).
- Rule: css-flexbox-1 section 9.7: the used size is the grown one.
- Repair: Find where the empty item is painted.
- Repro:

```html
<div style="display:flex"><b>Soup</b><i style="flex:1;min-width:10px;border-bottom:1px dotted"></i><b>6</b></div>
```

- Expected picture: Dots from Soup to 6.

### 76. paragraph-measured-one-line-short

**A paragraph is measured with 4 lines and drawn with 5.** Platforms: iPhone. Damage 5, size small, **open**.

- Pages: product-page
- Cause: Not traced.
- Rule: Measuring and drawing must break the same way.
- Repair: Trace after italic-measured-upright.
- Repro: Text block of product-page
- Expected picture: No overlap below the text.

### 77. right-float-below-left-float

**A right float stands below the left float.** Platforms: iPhone. Damage 5, size medium, **open**.

- Pages: press-release-floated-logo
- Cause: Not traced.
- Rule: CSS 2.1 section 9.5.1 rule 3.
- Repair: Part of the float work.
- Design: Covered by the float designs (float-ios.md, float-android.md).
- Repro:

```html
<img src="a.png" width="80" style="float:left"><p style="float:right">3 May</p><p style="clear:both">x</p>
```

- Expected picture: Logo left, date right, same height.

### 81. column-start-margin

**The first box of the second column keeps its top margin.** Platforms: iPhone. Damage 3, size small, **open**.

- Pages: portfolio-masonry
- Cause: Reported at runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:5021; the line only hands the collapse result down, the cause stands elsewhere.
- Rule: css-break-3 section 5.2: a margin next to an unforced break is cut to zero.
- Repair: Do with multicol-order.
- Repro:

```html
<div style="columns:2"><p>a</p><p>b</p></div>
```

- Expected picture: a and b at the same height.

### 82. pill-row-too-short

**Table rows with a pill are 41 instead of 43px high.** Platforms: iPhone. Damage 3, size small, **open**.

- Pages: admin-dashboard
- Cause: Guess: a single inline-block gets no line.
- Rule: CSS 2.1 section 10.8.1: a line has the strut of its block.
- Repair: Expected to go with lone-or-textless-inline-content-has-no-line.
- Repro:

```html
<td><span style="display:inline-block;padding:2px 8px">ok</span></td>
```

- Expected picture: 43px.

### 83. rtl-number-ranges

**Number ranges are turned round in Hebrew text.** Platforms: iPhone. Damage 3, size small, **open**.

- Pages: library-hebrew
- Cause: Not traced.
- Rule: CSS Writing Modes 4 section 2.4 with the Unicode bidi algorithm; dir="ltr" on a span isolates it.
- Repair: Recheck after inherited-text-properties-refuse-inline-member (Direction).
- Repro:

```html
<p dir="rtl">10:00-19:00 <span dir="ltr">02-555</span></p>
```

- Expected picture: As in Chrome.

### 84. table-column-widths-off

**Columns of a table stand 14px too far left.** Platforms: iPhone. Damage 3, size small, **open**.

- Pages: admin-dashboard
- Cause: Not traced; cells with padding in rem.
- Rule: CSS 2.1 section 17.5.2.2.
- Repair: Look again after custom-properties-dropped.
- Repro: Table of admin-dashboard
- Expected picture: STATUS column as in Chrome.

### 86. button-text-weight

**Button text is a little too bold or thin.** Platforms: iPhone. Damage 2, size small, **open**.

- Pages: pricing-plans
- Cause: Not traced.
- Rule: css-fonts-4 section 2.2.
- Repair: Maybe only letter shapes; low priority.
- Repro:

```html
<a style="font-weight:600">Buy</a>
```

- Expected picture: As Chrome.

### 87. corner-ticks-on-one-sided-border

**Small ticks at the ends of a one-sided border.** Platforms: iPhone. Damage 2, size small, **open**.

- Pages: docs-getting-started
- Cause: Suspect: BorderRingPlan.swift:53.
- Rule: css-backgrounds-3 section 4.3.
- Repair: Trace.
- Repro:

```html
<div style="border-left:4px solid blue;border-radius:4px;padding:10px">x</div>
```

- Expected picture: A bar without ticks.

### 90. hebrew-italic-upright

**Hebrew italic is upright.** Platforms: iPhone. Damage 1, size small, **open**.

- Pages: library-hebrew
- Cause: Not traced.
- Rule: css-fonts-4 section 2.4: a slanted face is made when none exists.
- Repair: Low priority.
- Repro:

```html
<em dir="rtl" lang="he">text</em>
```

- Expected picture: Slanted.


## D. Android runtime only

runtimes/compose.

### 2. android-text-align-needs-declared-width

**Centred or right-aligned text stands left when no width is declared.** Platforms: Android. Damage 9, size small, checked.

- Pages: portfolio-masonry, recipe-floated-photo, press-release-floated-logo, library-hebrew, restaurant-menu, docs-getting-started, pricing-plans, encyclopedia-entry-infobox, news-article-floated-photo, product-grid, event-schedule-speakers, club-homepage-2008, signup-form, greenfold-landing, order-confirmation-email, weather-forecast
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:8703-8707 fills only when placeholderFillsParentWidth (:7340) finds a declared width.
- Rule: css-text-3 section 7.1 and CSS 2.1 section 10.3.3: the line is as wide as the block, and an auto-width block fills its container.
- Repair: Fill the line in every block whose width is given by layout.
- Note: Same root as the other "needs a declared width" entries (function hasDefiniteSize, ComponentRenderer.kt:7340-7365). Build one helper first: is the width of this box known by layout? Yes for a block-level box with auto width (CSS 2.1 section 10.3.3), no for floats, absolute boxes, inline-* boxes and flex or grid items that shrink.
- Repro:

```html
<h1 style="text-align:center">Menu</h1>
```

- Expected picture: Menu in the middle.

### 12. android-grid-auto-width-hugs

**A grid without a declared width shrinks to its content.** Platforms: Android. Damage 9, size medium, checked.

- Pages: admin-dashboard, curriculum-vitae, weather-forecast, greenfold-landing, product-page, event-schedule-speakers
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/layout/grid/GridRenderer.kt:117 and :881-887 turn fr and percent into auto.
- Rule: css-grid-1 section 5.1 and CSS 2.1 section 10.3.3: a block-level grid fills its container; fr and percent tracks share that width.
- Repair: Take the incoming width for block-level grids.
- Note: Same root as the other "needs a declared width" entries (function hasDefiniteSize, ComponentRenderer.kt:7340-7365). Build one helper first: is the width of this box known by layout? Yes for a block-level box with auto width (CSS 2.1 section 10.3.3), no for floats, absolute boxes, inline-* boxes and flex or grid items that shrink.
- Repro:

```html
<div style="display:grid;grid-template-columns:1fr 1fr"><b>A</b><b>B</b></div>
```

- Expected picture: B starts in the middle of the page.

### 14. android-flex-row-needs-declared-width

**flex-grow, flex-basis and shrinking need a declared width.** Platforms: Android. Damage 8, size medium, checked.

- Pages: recipe-floated-photo, docs-getting-started, restaurant-menu, signup-form, product-page, weather-forecast, contact-corporate
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:6233, 6463 and 6936-6937 (flexLineSpec returns null without a px width).
- Rule: css-flexbox-1 sections 9.2 and 9.7: the available width is the one the row is laid out in.
- Repair: Solve the line at measuring time with the incoming width.
- Note: Same root as the other "needs a declared width" entries (function hasDefiniteSize, ComponentRenderer.kt:7340-7365). Build one helper first: is the width of this box known by layout? Yes for a block-level box with auto width (CSS 2.1 section 10.3.3), no for floats, absolute boxes, inline-* boxes and flex or grid items that shrink.
- Repro:

```html
<div style="display:flex;gap:10px"><div style="flex:1;background:red">a</div><div style="flex:2;background:blue">b</div></div>
```

- Expected picture: Red one third, blue two thirds.

### 16. android-item-flag-leaks

**One flex or grid item makes all its descendants shrink.** Platforms: Android. Damage 9, size small, checked.

- Pages: admin-dashboard, curriculum-vitae, recipe-floated-photo, pricing-plans
- Cause: LocalSelfAlignmentHandled is set in runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:4360, 4429, 6177, 6264, 6617 and GridRenderer.kt:293, 387, and reset only in FieldsetFrame.kt:102; runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:1819 then skips the block fill for every box below.
- Rule: css-flexbox-1 section 4 and CSS 2.1 section 10.3.3: only the item is sized by the flex or grid box; blocks inside it fill it.
- Repair: Read the flag once at the item and reset it for its children.
- Repro:

```html
<div style="display:flex"><div style="flex:1"><p style="background:red">x</p></div></div>
```

- Expected picture: Red bar across the page.

### 20. android-wrap-row-items-fill-line

**Every item of a wrapping row takes a whole line.** Platforms: Android. Damage 8, size small, checked.

- Pages: portfolio-masonry, docs-getting-started, library-hebrew, property-listings, product-page
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:2806-2838 and :2974 draw the items without marking them as items; :7064 sends every list tag to this plain path.
- Rule: css-flexbox-1 sections 4 and 9.2: an item starts at its content width; the block fill does not apply to items.
- Repair: Mark items there too; use the full wrap layout for lists that show no marker.
- Repro:

```html
<ul style="display:flex;flex-wrap:wrap;gap:8px;list-style:none;padding:0"><li>One</li><li>Two</li><li>Three</li></ul>
```

- Expected picture: Three chips in one row.

### 32. android-auto-margin-hugs

**A box with margin: 0 auto shrinks to its content.** Platforms: Android. Damage 7, size small, checked.

- Pages: greenfold-landing, contact-corporate
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/spacing/MarginApplier.kt:290-293 wraps to content; runtimes/compose/src/main/java/com/styleconverter/runtime/sizing/BlockFillMaxWidth.kt:~37 leaves such boxes out.
- Rule: CSS 2.1 sections 10.3.3 and 10.4: with width auto, auto margins are 0 and the box fills; after max-width cuts it, the margins centre it.
- Repair: Fill up to max-width, then centre.
- Repro:

```html
<div style="max-width:200px;margin:0 auto;background:red">x</div>
```

- Expected picture: Red bar of 200px in the middle.

### 33. android-flex-column-not-stretched

**Items of a column flex box hug their text.** Platforms: Android. Damage 7, size small, checked.

- Pages: pricing-plans, product-grid
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:6605 and runtimes/compose/src/main/java/com/styleconverter/runtime/layout/flexbox/FlexCrossStretch.kt:178 stop when the container has no declared width.
- Rule: css-flexbox-1 section 9.4 step 11: align-items stretch fills the width.
- Repair: Same helper as above.
- Note: Same root as the other "needs a declared width" entries (function hasDefiniteSize, ComponentRenderer.kt:7340-7365). Build one helper first: is the width of this box known by layout? Yes for a block-level box with auto width (CSS 2.1 section 10.3.3), no for floats, absolute boxes, inline-* boxes and flex or grid items that shrink.
- Repro:

```html
<div style="display:flex;flex-direction:column"><a style="background:red;text-align:center">Buy</a></div>
```

- Expected picture: Red bar across the page, Buy in the middle.

### 38. android-wrap-percent-items

**Percent widths in a wrapping row are taken of the item content.** Platforms: Android. Damage 8, size small, checked.

- Pages: contact-corporate
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/layout/flexbox/FlexWrapLayout.kt:115-135 and :177-178.
- Rule: css-flexbox-1 section 9.2 step 3: percent resolves against the content width of the container.
- Repair: Resolve percent and px against the line before asking for content widths.
- Repro:

```html
<div style="display:flex;flex-wrap:wrap"><div style="flex:0 0 50%">a</div><div style="flex:0 0 50%">b</div><div style="flex:0 0 100%">c</div></div>
```

- Expected picture: a and b share a line, c below.

### 44. android-relative-box-fills

**position: relative makes a box take all the space.** Platforms: Android. Damage 7, size small, checked.

- Pages: admin-dashboard
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:4122 gives the inner box fillMaxSize().
- Rule: css-position-3 section 3.1: a relative box keeps the size it has in the flow.
- Repair: Only the layer for absolute children matches the parent size.
- Repro:

```html
<div style="display:flex;justify-content:space-between"><div style="position:relative">a<i style="position:absolute;right:0;top:0">1</i></div><b>b</b></div>
```

- Expected picture: a left with a small 1, b right.

### 47. android-hidden-pseudo-painted

**The hidden dot of a clearfix is drawn.** Platforms: Android. Damage 6, size small, checked.

- Pages: club-homepage-2008
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/content/PseudoBucketExtractor.kt:~193 logs the three properties and returns the text anyway.
- Rule: CSS 2.1 section 11.2 with 9.5.2: visibility:hidden paints nothing; height:0 takes no room; clear moves the box.
- Repair: Draw nothing for hidden text; keep the clearing.
- Design: The height of the clearfix is in float-android.md; the visible dot is not.
- Repro:

```html
<style>.c::after{content:".";display:block;height:0;clear:both;visibility:hidden}</style><div class="c">x</div><p>y</p>
```

- Expected picture: No dot.

### 48. android-image-percent-max-width

**max-width: 100% on a picture is ignored.** Platforms: Android. Damage 6, size small, checked.

- Pages: encyclopedia-entry-infobox
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/images/ReplacedImageContent.kt (constrainedAutoContentSize) takes exact lengths only.
- Rule: CSS 2.1 section 10.4.
- Repair: Resolve percent against the container.
- Repro:

```html
<div style="width:100px"><img src="wide.png" style="max-width:100%"></div>
```

- Expected picture: 100px wide, ratio kept.

### 49. android-relative-host-ignores-runs

**Text and words are out of order in a position: relative box.** Platforms: Android. Damage 6, size small, checked.

- Pages: recipe-floated-photo
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:3913 returns no run order for a relative box.
- Rule: CSS 2.1 section 9.4.3: relative position does not change the inline layout.
- Repair: Drop the exception for boxes without absolute children first, then for all.
- Repro:

```html
<p style="position:relative">Mix <b>8 minutes</b> then rest</p>
```

- Expected picture: One sentence.

### 53. android-auto-width-button-fills

**A button without a declared display fills the line.** Platforms: Android. Damage 5, size small, checked.

- Pages: comment-thread
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:1819-1846 with runtimes/compose/src/main/java/com/styleconverter/runtime/layout/position/AtomicInlineShrinkToFit.kt, which needs a declared display.
- Rule: CSS 2.1 section 10.3.9 and HTML section 15.5: button, input, select are inline-block.
- Repair: Take the default display of the tag into account.
- Repro:

```html
<button style="padding:8px">Send</button>
```

- Expected picture: As wide as its label.

### 54. android-bottom-inset

**bottom: 0 counts from the top when the parent has auto height.** Platforms: Android. Damage 5, size medium, checked.

- Pages: property-listings
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/layout/position/PositionedAncestorAnchor.kt:276-279: an unbounded height gives null, and the box goes to the top.
- Rule: css-position-3 section 4: insets refer to the finished padding box of the containing block.
- Repair: Place absolute children after the parent is measured.
- Repro:

```html
<div style="position:relative"><img src="a.png" width="200" height="100"><b style="position:absolute;left:0;bottom:0">Sold</b></div>
```

- Expected picture: Sold at the lower left of the picture.

### 60. android-percent-width-minus-own-margin

**A percent width is taken after the own margin is subtracted.** Platforms: Android. Damage 3, size small, checked.

- Pages: news-article-floated-photo, club-homepage-2008
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/sizing/SizingApplier.kt:372-378.
- Rule: CSS 2.1 section 10.2: percent of the containing block, margins outside.
- Repair: Measure against the containing block width that is already published.
- Repro:

```html
<div style="width:46%;margin-right:14px;background:red">x</div>
```

- Expected picture: 150px on a 326px page.

### 64. android-grid-auto-row-align

**align-items has no effect in rows of auto height.** Platforms: Android. Damage 3, size small, checked.

- Pages: weather-forecast
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/layout/grid/GridRenderer.kt (cellHeightDefinite gate).
- Rule: css-align-3 section 6.2: the item aligns in its finished row.
- Repair: Offset inside the resolved row.
- Repro:

```html
<div style="display:grid;grid-template-columns:1fr 1fr;align-items:center"><b style="height:60px">a</b><b>b</b></div>
```

- Expected picture: b at half height.

### 71. android-display-table-box-with-blocks

**display: table on a box with blocks inside is laid out wrong.** Platforms: Android. Damage 6, size medium, **open**.

- Pages: encyclopedia-entry-infobox
- Cause: Not traced (contents box of the encyclopedia).
- Rule: CSS 2.1 section 17.2.1: missing row and cell are generated; the box shrinks to fit.
- Repair: Trace.
- Repro:

```html
<div style="display:table;border:1px solid"><p>Contents</p><ol><li>a</li></ol></div>
```

- Expected picture: Frame as wide as the list.

### 79. android-drop-cap-too-low

**Drop caps stand 7 to 10px too low.** Platforms: Android. Damage 3, size small, **open**.

- Pages: blog-pull-quote-drop-cap, magazine-feature
- Cause: Not traced.
- Rule: CSS 2.1 sections 9.5.1 and 10.8.
- Repair: Do with the float work.
- Design: Covered by the float designs (float-ios.md, float-android.md).
- Repro:

```html
<style>p::first-letter{float:left;font-size:60px;line-height:1}</style><p>Once ...</p>
```

- Expected picture: Letter level with the first line.

### 80. android-absolute-badge-without-circle

**The "Sale" badge has no red circle.** Platforms: Android. Damage 4, size small, **open**.

- Pages: product-grid
- Cause: Not traced.
- Rule: css-position-3 section 4.
- Repair: Look again after minmax-in-repeat-not-parsed.
- Repro:

```html
<div style="position:relative"><b style="position:absolute;top:8px;right:8px;background:red;border-radius:50%;padding:10px">Sale</b></div>
```

- Expected picture: Red circle top right.

### 85. android-image-least-width

**A picture does not count for the least width of its column.** Platforms: Android. Damage 2, size small, **open**.

- Pages: order-confirmation-email
- Cause: Not traced; TableLeastWidths.kt.
- Rule: CSS 2.1 section 17.5.2.2.
- Repair: Recheck after html-presentational-attributes.
- Repro:

```html
<table width="100%"><tr><td><img src="a.png" width="60"></td><td>long text</td></tr></table>
```

- Expected picture: Picture not squeezed.


## E. Web

runtimes/web and apps/web-harness/src/sdui.

### 36. web-line-height-inherit-dropped

**line-height: inherit is dropped.** Platforms: web. Damage 4, size small, checked.

- Pages: comment-thread, contact-corporate, product-grid, product-page, shopping-cart, signup-form
- Cause: runtimes/web/src/engine/typography/LineHeightExtractor.ts:17-36 does not know {"original":{"type":"keyword","keyword":"inherit"}}; FontSizeExtractor.ts:37 does.
- Rule: css-cascade-4 section 7.3; the browser can do it if the word arrives.
- Repair: Pass CSS-wide keywords on; check the other font properties too.
- Note: After inherit-on-non-inherited-property the reader could also send the value; keep both.
- Repro:

```html
<div style="line-height:30px"><button style="line-height:inherit">x</button></div>
```

- Expected picture: Line of 30px.

### 59. web-del-ins-not-inline

**<del> and <ins> become <div>.** Platforms: web (test app). Damage 5, size small, checked.

- Pages: product-grid
- Cause: apps/web-harness/src/sdui/ComponentRenderer.tsx: TAG_ALLOWLIST (:749) and INLINE_ALLOWLISTED_TAGS (:880) lack both; the list at :277 too.
- Rule: HTML section 15.3.4: both are inline and carry a line.
- Repair: Add del, ins (and s-like tags, address, pre, hr) to the lists.
- Repro:

```html
<p><del>20</del> <ins>15</ins></p>
```

- Expected picture: 20 struck through, 15 underlined, one line.

### 89. web-rows-one-px-off

**Rows drift by 1px.** Platforms: web. Damage 1, size small, **open**.

- Pages: comment-thread, contact-corporate
- Cause: Not traced.
- Rule: -
- Repair: Ignore for now.
- Repro: comment-thread, contact-corporate
- Expected picture: -


## F. Page assembly in the test apps

ComposedCaptureGallery.tsx, CaptureCanvas.swift, ScreenshotCaptureScreen.kt. The page-view work moves the two phone files; the same person should do these.

### 31. body-padding-applied-twice

**Body padding is added twice at top and bottom.** Platforms: all. Damage 6, size small, checked.

- Pages: restaurant-menu, encyclopedia-entry-infobox, club-homepage-2008
- Cause: The canvas takes the padding (apps/web-harness/src/ui/ComposedCaptureGallery.tsx:509, apps/ios-harness/StyleConverterTest/Screenshot/CaptureCanvas.swift:556, apps/android-harness ScreenshotCaptureScreen.kt:1408), and the empty body box is drawn with the same padding as first box. withCanvasOwnedBodyMargin (tsx:678, kt:1537) removes margins only. Measured: +24, +36, +20px.
- Rule: CSS 2.1 section 8.4: one padding, one owner.
- Repair: Take the sides the canvas has used off the body box, as for the margin, in all three.
- Design: The page-view designs move this code into the libraries but do not mention the fault. Whoever moves it repairs it there. Padding in em, percent and calc is also theirs.
- Note: signup-form joins these pages as soon as var() is resolved.
- Repro:

```html
<body style="margin:0;padding:12px"><p style="margin:0">x</p></body>
```

- Expected picture: x 12px from the top (plus the frame of the test app).

### 58. viewport-height-from-content

**100vh follows the content height on the phones.** Platforms: iPhone and Android. Damage 5, size medium, checked.

- Pages: signup-form
- Cause: apps/ios-harness/StyleConverterTest/Screenshot/CaptureCanvas.swift:1052-1060 publishes the measured page height.
- Rule: css-values-4 section 5.1.2: vh is the height of the viewport.
- Repair: As designed: a real viewport height as parameter.
- Design: Covered by page-ios.md and page-android.md.
- Repro:

```html
<body style="margin:0;min-height:100vh;background:#eee">x</body>
```

- Expected picture: One screen, not more.

