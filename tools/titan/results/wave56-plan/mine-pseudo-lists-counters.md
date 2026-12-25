# Wave 56 mining: css-pseudo, css-lists, css-counter-styles

76 failing cells (30 / 20 / 26), 30 tests. Every reference and platform picture was looked at.
Evidence: `wave55-final`. None of the 30 tests has a row in `target-picker-tried.tsv`.

How to read the numbers. "Simulated" means existing PNG pixels were moved or composited to imitate the fix and
scored with ssim.js against the frozen reference. It does not run the vetoes (coverage, colour, novel ink) and it is
not a prediction of what the code change will do. "Likely" is what I expect to pass, before any gate reverts.

| # | cause | cells | likely | confidence | effort |
|---|---|---:|---:|---|---|
| 1 | CSSOM counter-style setters recognised, then thrown away | 8 | 8 | high | small |
| 2 | UTF-8 BOM extracted as a 20px text line | 4 (+1 css-text) | 4 (+1) | high | small |
| 3 | counter spans stack one per line on natives (needs 2) | 8 | 6 | medium | small |
| 4 | script-inserted text node never delivered | 6 | 6 | high | small |
| 5 | shadow DOM never walked | 12 (+12 other sections) | 9 (+6) | medium | large |
| 6 | `&pound;` not decoded (duplicate of mine-requeued #1) | 3 | 3 | high | small |
| 7 | web paints `::marker {content:none}` as an empty 8px box | 2 | 2 | high | small |
| 8 | string markers ignored | 3 | 3 | medium | medium |
| 9 | native marker 2-3px off; iOS square rows 21px | 2 | 2 | medium | medium |
| 10 | Compose lays an inline span's lines side by side | 2 | 2 | medium | small |
| 11 | heading whose only text is `::before` | 2 | 1 | low | small |
| 12 | iOS large text 1px low | 1 | 0 | low | medium |
| 13-17 | remainder, see below | 23 | 0 | - | - |

Total likely in my share: 46 (43 without item 6). Discounted for overshoot, plan on 30-38.
Items 1-4, 6 are extractor/bake only: no runtime rebuild and no wire format change.

## 1. Valid CSSOM counter-style setters are recognised, then the bake bails

- Visible: markers read `1. 2. 3.` (or `-3.`) where the reference has `001.`, `(A)`, `(3).`.
- Cause: `tools/titan/counter-style-bake.mjs` `bakeCounterStyles` bails when `cssomScriptVerdict`
  (`counter-style-author.mjs`) returns `kind:'cssom'` with `mutates`. That verdict already holds the parsed
  `assignments:[{setter, value, takesEffect}]`, so the answer is computed and dropped.
- Cells: cssom-pad-setter android 0.9892 / ios 0.9894 / web 0.9898; cssom-prefix-suffix-setter 0.9919 / 0.9920 /
  0.9919; cssom-negative-setter android 0.9913 / ios 0.9918.
- Fix: apply the `takesEffect` assignments to the rule descriptors before `buildAuthorTable`, then bake as usual.
- Why it should pass: all fail on a veto only, already above 0.95, and the `-invalid` twin tests draw the same marker strings and
  pass at 0.9994-1.0 on all three.
- Touches passing cells: cssom-additive-symbols / -fallback / -name / -range setters on three platforms, cssom-negative
  web 0.9920. They pass today with a wrong picture and should improve.
- Prior: wave 52 L6 T7 built the recogniser (BACKLOG 2(e), ~2525-2550); applying the value was never tried.

## 2. A UTF-8 byte order mark becomes a line of text

- Visible: everything sits exactly 20px too low.
- Cause: `tools/titan/extract-fixture.mjs` `extractFixture` reads with `fs.readFile(path,'utf8')`, which keeps U+FEFF. It
  becomes component 0, `text: "\uFEFF"`, one 20px line. There is no BOM strip in the tooling.
- Cells: counter-001 / 002 / 003 / 004 web 0.8689 / 0.7991 / 0.8049 / 0.7779. Simulated: 0.9999 / 0.9999 / 1.0 / 1.0.
- Fix: strip one leading U+FEFF on html and css reads in `extractFixture`, and in the post-load twin.
- Corpus census: only two other scored files carry a BOM. `css-text/hyphens/hyphens-vertical-001` web F0.8909 shows
  the same 20px shift and nothing else, so it should pass (+1); its natives have separate vertical-text defects.
  `css-text/hanging-punctuation/hanging-punctuation-inline-001` shows no shift, so expect no change there.
- Risk: near zero. Prior: none for the BOM.

## 3. Inline counter spans stack one per line on Android and iOS

- Visible: `1 2 3 ...` flows across lines in the reference; natives print one number per line. Item 2's shift is on top.
- Cause: each span has no own text, only a baked `pseudos.before._text`, so the extractor's inline fold
  (`isPureInlineMergeable` / `scanOwnText`) sees nothing to merge, and the native block containers stack the children
  (Compose `ComponentRenderer` block Column; iOS likewise).
- Cells: counter-001 android 0.7934 / ios 0.7901; 002 0.7291 / 0.7235; 003 0.7351 / 0.7301; 004 0.7531 / 0.7532.
- Fix (new idea): after `bakeCounters` and `bakeGeneratedContentText`, when ALL children of a text-less parent are
  inline spans with only `counter-*` properties and a content-only `::before` text, write the joined string (a space
  where `ws-after`) into the parent's `_text`.
- Simulated with item 2: 001 ios 0.9973 / android 0.9950; 002 ios 0.9962 / android 0.9934. 003 has the same shape.
  004 is Georgian; native glyph fallback may differ, so its two cells are not counted.
- Census of per-test-ir: the shape matches exactly these four tests, so no passing cell is touched.
- Prior: BACKLOG 2337-2361 and 2681 file counter-004 natives under the "inline-run wall 4(a)". This goes around the
  wall in the bake and does not touch the runtimes.

## 4. A text node inserted by script is never delivered

- Visible: "I am adding a new text." is missing on all three platforms.
- Cause: `tools/titan/post-load-extract.mjs` `mappingMismatch` compares element count, path and tag only.
  `shouldStructureExtract` therefore stays false and the stale static `_text` ships. The log says "extracted", not
  "extracted+structure".
- Cells: first-letter-insert-text-node-dynamic android 0.9018 / ios 0.9024 / web 0.9031;
  first-line-insert-text-node-dynamic android 0.8973 / ios 0.8967 / web 0.8983.
- Fix: also compare each element's live and static own text (whitespace-collapsed) and take the existing structure path
  on a difference. Limit it to tests already tagged as needing script mutation.
- Still wrong after: the red underlined first letter / first line. The reference with that colour removed scores 0.9999
  / 0.9995. The colour veto was not computed.
- Passing tests that mutate text and would be re-extracted (diff their fixtures first): first-letter-punctuation-dynamic,
  first-letter-text-and-display-change, add-inline-child-after-marker-001/002, display-contents-suppression-dynamic-001,
  dir-selector-auto-direction-change-001, dir-selector-change-004, revert-layer-004/013/014, layer-slotted-rule.
- Prior: none.

## 5. Shadow DOM content is never walked

- Visible: the host is blank, or sized but empty.
- Cause: `post-load-extract.mjs` `inPageWalker` and `inPageSerializer` follow `parent.children` / `cloneNode` and never
  `shadowRoot`. Also `cssomScriptVerdict` calls `attachShadow` scripts 'foreign', so the counter-style bake stops.
- Cells: access-from-shadow-dom x3 0.9925; shadow-dom-part x3 0.9925; override-in-shadow-dom android 0.9805 / ios 0.9808
  / web 0.9816; fallbacks-in-shadow-dom x3 0.8821.
- Fix: in the live page, flatten open shadow roots (slots replaced by assigned nodes) in both functions, pin the
  computed style, and hoist shadow `@counter-style` rules under names unique per tree scope, rewriting
  `list-style-type` and `fallback`. `::part` from the outer document keeps the outer name.
- Count: 9. fallbacks-in-shadow-dom (div inside ol, wrapping text) is not counted.
- Other sections, pictures looked at: `selectors/invalidation/nth-child-in-shadow-root` x3 0.9749 and
  `nth-child-of-in-shadow-root` x3 0.9700 are two or three plain coloured lines on a blank capture: 6 good bets.
  `css-cascade/scope-part` x3 0.7946 is plain boxes but `::part` plus nested hosts: possible. `scope-visited` x3 0.8760
  needs `:visited` colours, which getComputedStyle hides: expect 0.
- Two stages are sensible: (a) flatten, measured on nth-child-*, then (b) counter-style scoping.
- Passing cells at risk: counter-list-item-slot-order (0.9514-0.9523, thin, and `counter-bake` bails on shadow DOM on
  purpose), display-contents-shadow-host-whitespace, display-contents-slot-attach-whitespace, revert-layer-*,
  layer-slotted-rule, text-decoration-propagation-shadow, lang-pseudo-class-across-shadow-boundaries, featureless-*,
  attr-in-slotted.
- Prior: BACKLOG 11 "C" (~3829) queued it; never built.

## 6. `&pound;` is not decoded (same item as mine-requeued.md #1; count once)

- Visible: the literal text `&pound;` where the reference has a pound sign, so the rest of the line shifts.
- Cause: `extract-fixture.mjs` `NAMED_CHARACTER_REFS` lacks `pound`.
- Cells: first-letter-005 android 0.9224 / ios 0.9054 / web 0.9248. Simulated without the green first letters:
  0.9960 / 0.9771 / 0.9980.
- Fix: add the entity. Better: add the whole Latin-1 named set, after a census of which fixtures change.
- Still wrong after: green `::first-letter`. The colour veto was not computed; first-letter-digraph passes on android and
  web without its green letters, which is encouraging, not proof.
- Prior: BACKLOG 697 and 1906 declined it as part of an "L-size" first-letter unit. The entity alone was not tried.

## 7. Web paints `::marker { content: none }` as an empty box

- Visible: two extra 20px lines and an 8px right shift on web only; natives pass at 0.998+.
- Cause: `runtimes/web/src/renderer/NodeRenderer.ts` (~267) calls `renderPseudoNode` for every marker bucket.
  `PseudoNodeRenderer.ts` always returns an inline-block span with `marginInlineEnd: 0.5em`, even for `none` and for
  elements that are not list items.
- Cells: counter-reset-reversed-list-item web 0.9380; counter-reset-reversed-list-item-start web 0.9380.
- Fix: emit nothing for a non-list-item; for `none` set `list-style-type: none` and emit no span.
- Census: ten tests carry a marker bucket. Passing web cells touched: anchor-position-multicol-011 0.9870 and
  scope-pseudo-element 0.9629. View both after the change.
- Prior: BACKLOG 11 "B" (~3815-3828) blamed the web consumer but left the two extra lines unexplained; this explains them.

## 8. String markers are ignored

- Visible: `1.`, `2.` or bullets where the reference prints the string `::marker`.
- Cause: `counter-style-bake.mjs` `MARKER_OVERRIDE_RX` bails on any `::marker` rule. A `<string>` list-style-type loses its
  quotes and is lower-cased in `ListStyleTypePropertyParser.kt` (`CustomString`), so no runtime can use it.
- Cells: first-letter-skip-marker android 0.9664 / ios 0.9664 / web 0.9638, all on the coverage-ratio veto. Simulated
  reference without green: 0.9998.
- Fix: narrow the bail so string-only `::marker{content}` and quoted types stamp `_markerText`. The gap after a
  string marker must be 0: `ListMarkerSuffixGap` on both natives, and the trailing space web appends. Do item 7 first.
- Risk: every `_markerText` carrier if the gap rule leaks; key it on an explicit string flag.
- Prior: none for strings. Also a precondition for item 14.

## 9. Native marker geometry (change-list-style-type-001)

- Visible: text after an inside square or decimal starts 3px too far left; the outside `1.` is 2px off. On iOS each inside
  square row is 21px rather than 20, so the list drifts 2px.
- Cause: natives reserve 19px for an inside symbol at 16px where the reference shows 22
  (`ListMarkerSymbol.{kt,swift}` size, `ListMarkerRow` gap 4). Chromium's UA `::marker` rule is `tabular-nums`; neither
  native marker text sets it (`ListMarkerTextStyle.kt`, `ListMarkerText.swift`). The iOS row height most likely comes from
  `ListMarkerSymbolPaint`; inferred from ink bands, not proved in code.
- Cells: android 0.9303 / ios 0.8510. Simulated: 0.9850 / 0.9909. iOS needs both halves (y only 0.9361, x only 0.8881).
- Risk: every native list test. Thin ones: descriptor-suffix 0.9593 / 0.9596, cambodian-158 android 0.9605, bengali-116
  android 0.9644. Needs a device A/B arm of its own.
- Prior: BACKLOG 0(j) carries "UA-marker tabular-nums" as open. Wave 55 U3-ios covered declared `tabular-nums` only. The
  wave-52 L6 T5 hang raised this test without passing it (BACKLOG 2519).

## 10. Compose puts the lines of an inline span side by side

- Visible: Android loses the text after `<br>`, and the green background runs full width.
- Cause: post-load stamps `display: inline` on the span. Compose `ComponentRenderer` maps INLINE and INLINE_BLOCK to
  `DisplayType.INLINE`, which is a `Row` (~2796). `InlineRunFold` returns `Bailed("br-stacked-equivalent")` for
  text + `<br>` + text, on the assumption that the members stack in a Column. In a Row the first text takes the full
  width and the second gets none.
- Cells: first-line-inherited-no-transition android 0.9755 (coverage veto), first-line-inherited-with-transition 0.9299.
- Fix: withhold the `br-stacked-equivalent` bail when the host is laid out as a Row, so the text folds with a newline.
  Leave the Column case alone: wave 48 measured that lifting it there moves 29 hosts, about 16 of them passing.
- Still wrong after: bold/orange first line; web passes without it at 0.9927 / 0.9853. The span background may still be
  full-width rather than text-width, which is why this is medium and not high.
- Census (Display INLINE* host, all children `<br>`): these two plus css-multicol/balance-grid-container (android F0.8724)
  and css-color/currentcolor-003 (android F0.7794). No passing Android cell has the shape.

## 11. A heading whose only text comes from `::before`

- Visible: Android draws the numbers regular 16px without h3 margins. iOS is bold but the row pitch is 39.5px, not 42.
- Cause (Android): `PseudoTextFold.resolve` folds `::after` only; a lone `::before` goes through
  `ContentApplier.ContentWithPseudoElements`, a wrapper outside the host, so `UAElementFontRule` never reaches it. iOS
  not traced.
- Cells: counter-reset-increment-overflow-underflow android 0.8699 / ios 0.8570. Expect 1.
- Fix: in the same bake pass as item 3, move a content-only `::before` text into `_text` for h1-h6 with no text and
  no children.
- Still wrong after: we print 2150000000 where the reference has 2100000000 (web passes at 0.997 with it).
- Census: this is the only scored test with the shape, so the fix is safe but wins nothing elsewhere.
- Prior: none found.

## 12. iOS paints large text 1px low

- Visible: first-letter-digraph (32px font, 40px line) is 1px low on iOS in every row.
- Cause: inferred only. Half-leading is fractional and the two sides round it differently; the place is the
  `leading.halfLeading` padding in iOS `ComponentRenderer` / `LineBoxMetrics.swift`.
- Cell: first-letter-digraph ios 0.9320. Simulated 1px up: 0.9652, without the green letters.
- Census: moving bands up 1px where that fits better, over the 124 iOS failures scored 0.84-0.95, brings only this one above
  0.95. A change to all iOS text for one cell is poor value; expect 0 unless someone is already in that code.

## 13. counter-list-item natives

- android 0.7850 / ios 0.7864. Whitespace-only runs between block `<ol>`s become 20px lines, and list margins beside
  anonymous text are lost (page 950px, reference 1028px).
- Idea: drop whitespace runs between block children in the extractor (CSS 2.1 9.2.2.1) and in both `InlineRunPlan`s.
  Three passing tests share the shape: display-contents-dynamic-flex-001-none / -inline, display-contents-flex-001.
- The margin half needs runtime work. Expect 0 alone. Prior: BACKLOG 2332, 2520, 3750.

## 14. first-letter-exclude-* (9 cells): expect 0

- block-child 0.8525 / 0.8600 / 0.8489; inline-child 0.7551 / 0.7363 / 0.7361; inline 0.8466 / 0.8346 / 0.8311
  (android / ios / web).
- Several defects at once: `display: inline list-item` is not mapped, string markers (item 8), child and text overlap,
  trailing text lost on Android. BACKLOG 2517 records the last as fallen in wave 52.

## 15. Real `::first-line` painting (6 cells): expect 0

- first-line-and-marker android 0.9725 / ios 0.9739 / web 0.9538 (missing cyan, coverage veto);
  first-line-line-height-001 0.6914 / 0.6890 / 0.6812 (missing 2.5em yellow first line).
- `SUPPORTED_PSEUDO_ELEMENTS` in `extract-fixture.mjs` is before / after / marker. Web could emit a real rule; natives
  need a two-pass line layout. Feature-sized. The same gap leaves items 4, 6, 10 and 12 imperfect.

## 16. name-case-sensitivity: expect 0

- android 0.9364 / ios 0.9354 / web 0.9593 (coverage veto). The bake bails on any `counter(`
  (`DYNAMIC_SIGNAL_RX`), and `counter-bake.mjs` `resolveBag` refuses author style names. Web could follow a narrower bail.
- Natives also need floats to continue past zero-height sibling lists. BACKLOG 2(c5) ~2477: an earlier attempt lowered
  them by 0.018.

## 17. disclosure-styles: expect 0

- android 0.6255 / ios 0.6127 / web 0.6454. Disclosure triangles, vertical writing modes, RTL and extra list margins
  together. BACKLOG 616.

## Not explained or not verified

- counter-004 natives (0.7531 / 0.7532): whether native Georgian glyphs match after items 2 and 3.
- fallbacks-in-shadow-dom x3 (0.8821): whether wrapping matches once content exists.
- counter-reset-increment-overflow-underflow ios: why the row pitch is 2.5px short.
- change-list-style-type-001 ios: exact code that makes a square row 21px.
- first-letter-digraph ios: the rounding site.
- Colour and ink vetoes were not run on any simulated picture.
