# Wave 57 mining: inline text and generated content (area "inline-pseudo")

Items: 57.17 (split 17a / 17b / 17c), 57.5 (split 5a / 5b), 57.11, 57.12, 57.20, 57.21, 57.25, 57.46, and "Boxes generated beside text" from 57.51.

How this was checked. All pictures named were opened beside the reference picture. Scores are from the `wave56-final` run. "Simulated" means: the corrected pixels were painted into a copy of the capture, and the copy was scored against the reference with the campaign's own diff function (that scorer first reproduced six recorded scores exactly). Nothing was built, no test was run, no fix was tried in code. "Read" means seen in code; "inferred" means not proven.

"False pass" = the picture is visibly wrong but scores as a pass.

## Summary

| Item | Verdict | Effort | Failing cells expected to turn (sum of probabilities) | False passes made right (estimate) |
|---|---|---|---|---|
| 57.17a first-letter | take | medium | 0.35 of 1 | about 55 |
| 57.17b first-line | take | medium | 4.0 of 5 | about 12 |
| 57.17c native line height for a monospace first line | skip | medium | 0.2 of 2 | 0 |
| 57.5a `em` margin on the body | take | small | 2.65 of 3 | 0 |
| 57.5b `display: inline list-item` | take-part | medium | 3.3 of 6 | 0 |
| 57.11 custom hyphen string | take | small | 0 | 3 |
| 57.12 run member with only empty children | take | small | 0 | 2 |
| 57.20 loose body text | take-part | medium | 0 | about 17 |
| 57.21 `display: contents` with before/after | take-part | medium | 0 | about 16 |
| 57.25 web stacks words | take | small | 0 alone | about 14 |
| 57.46 text field | take | medium | 2.45 of 3 | 3 |
| 57.51 boxes beside text | skip | medium | 0 | 2, only partly |

The queue text was wrong or incomplete in these places:
- 57.5 says "expect 0 to 2". Simulation says the margin alone turns all three block-child-marker cells.
- 57.17: adding the two pseudo-elements to the extractor's supported list would REMOVE the trigger that gives these documents their live-browser data (see the trap below).
- 57.21: its two failing cells (`display-contents-fieldset-nested-legend` iOS and Android) lack the fieldset border and legend box. That is 57.36, not this item. Removing the wrapper in the runtimes alone would still stack the letters.
- 57.46: fixing the border without the placeholder text would turn passing cells into failures.
- 57.51: the "existing inline-atom layout" cannot take text and boxes on one line; its own header says "no text interleaving".

Shared fault. 57.21, 57.25, part of 57.17a and part of 57.5b are one weakness: generated text is not part of the element's list of inline runs, so each renderer has to join it and mostly does not. The cheapest common repair is in the extractor (see 57.21).

---

## 57.17 — first-letter and first-line

**Picture.** The coloured, enlarged or otherwise styled first letter (or first line) is drawn as ordinary text on all three platforms. Usually the letter should be green and is black.

**Cause (confirmed by reading).** `SUPPORTED_PSEUDO_ELEMENTS` in `tools/titan/extract-fixture.mjs` (line 5517) holds `before`, `after`, `marker`. A rule with any other pseudo-element is dropped in `parseCompound` and counted as unsupported. No renderer has code for either pseudo-element.

**Trap.** Every one of these documents gets live-browser data today only because that dropped rule is counted (`shouldPostLoadExtract(naTags, unsupportedRules)` in `post-load-extract.mjs`, line 827). Adding the names to the supported list would silently take the live data away. Keep the count, and take the styles from the live page.

**Mechanism for both steps.** Extractor only: no change to the wire format or to any renderer. A new module (suggested `tools/titan/first-fragment-bake.mjs`) runs in the settled live page, before the bidi and counter bakes. It
1. walks the page's CSS rules, finds selectors ending in the pseudo-element, and matches the base selector to get the host elements;
2. reads `getComputedStyle(el, '::first-letter')` or `'::first-line'`;
3. writes flat coloured runs into the host's `_runs` and `children`, as `span` members, which all three renderers already draw.

What the native run folder accepts (`InlineSpanRing.admit`, both twins): colour, font size, weight, style, decoration line, flat background, hyphens, and initial values. It refuses line height, font family, vertical alignment, text transform and nested backgrounds. So write only values that differ from the host, and never nest.

### 57.17a — first letter

**Fix.** Letter range from css-pseudo-4: skip leading white space, empty inlines and outside markers; take leading punctuation, one grapheme cluster, then following punctuation; take the "IJ" digraph as one letter when the language is Dutch; block containers only. The letter may sit inside a nested span or inside `::before` text; in that second case the plain-text `::before` becomes a real first run (this also repairs the web stacking in `first-letter-with-before-after`). Opacity goes into the colour's alpha. When the letter or the host has `text-transform`, write the transformed characters and drop the property, because natives refuse a host that has it. A floated letter with the same font size becomes an ordinary run with the following white space dropped. A background image on the letter works on the web only.

**Files.** New `tools/titan/first-fragment-bake.mjs` and its test; the call in `tools/titan/post-load-extract.mjs` or `extract-fixture.mjs` main.

**Reach.** 36 scored tests have a `::first-letter` rule (32 css-pseudo, 4 css-display). Almost all pass today. Already right and expected to stay as they are: width x2, 003, block-to-inline, sibling-display-change, display-contents-first-letter-002, dynamic-before-after-first-letter-001. No passing cell is within 0.01 of the line; the nearest is first-letter-004 Android at .9617.

**Cells.**
- `css-pseudo/first-letter-digraph` iOS: 0.35. Simulated by recolouring only: .949, just under. With the large text also moved up 1 px: .9732, but this fix does not move it. The web and Android copies score .9967 and .988 and pass already.
- False passes made right: about 55, counted by looking at the pictures, not measured by a run. Families: 001, 002, 004, 005, background-image x2 (web only), capitalize, digraph, insert-text, list-item-dynamic, opacity x2, punctuation x2, skip-empty x2, skip-marker, text-and-display, before-after, quote, span, and-whitespace, display-contents-first-letter-001. In "quote" the natives will still lack the quote marks. `display-first-line-002` is not one of these: it needs `float: right`.

**Risk.** Medium-low. Splitting a word into two runs loses kerning across the split and could move following letters by a fraction of a pixel. Hosts gain runs, so a native host that refuses runs (vertical writing, tabs) falls back to text order; log it and do not bake there.

**Tests to add.** Letter-range unit table (punctuation, combining mark, emoji cluster, IJ with and without `nl`, leading empty span, marker). Fixture test for a letter in `::before`, in a nested span, with opacity, with capitalize. A pin that these documents still receive live data. A pin that a document without the rule is byte-identical.

### 57.17b — first line

**Fix.** Measure the first line in the settled page with per-character rectangles. Split the host text (and any inline child that is only partly on line 1) into: first-line pieces, a `br`, the rest. Put the first line's colour, decoration and background on the innermost flat pieces. For children whose own value depends on the first line (`currentcolor`), set the first line's inherited values inline on the host for a moment with transitions off, read, and restore. An inside marker is written into the first-line run and `list-style` set to none.

**Files.** Same module as 17a. Ship after 17a; it reuses the host finder and run writer.

**Reach.** 12 to 13 scored tests have the rule. Passing ones all have room above the line.

**Cells.**
- `css-pseudo/first-line-and-marker` web 0.9, iOS 0.85, Android 0.85. Simulated with the cyan band painted: .9879 / .9942 / .9919 without the marker, .9908 / .9968 / .9945 with it. Today the coverage check fails them.
- `css-pseudo/first-line-line-height-001` web 0.8. The browser does the line height itself; not simulated.
- `css-pseudo/currentcolor-003` web 0.6. Today it fails the colour check only (score 1.0). Natives have several other faults there; expect nothing.
- False passes made right: about 12 (inherited x2, insert-text-node-dynamic, display-contents-first-line-001, display-inline-dynamic-001 on the platforms where they are wrong now). `block-ellipsis-007/008/009` also need the clamp ellipsis and are NOT fixed. `text-decoration-color-selection-pseudo-01` is only half fixed.

**Risk.** Medium. The baked line break comes from the browser's font. If a native font is wider, the first piece may wrap early and give an extra line. Skip the bake when line 1 already fills its box to within about 2 px, or accept and look at each picture.

**Tests to add.** Line split with a partly covered inline child; currentcolor child; marker in the first line; a one-line host (no `br` written); state restored after the temporary inline style.

### 57.17c — native line height for a monospace first line (skip)

`first-line-line-height-001` on the natives also needs a line height on a run (refused by both rings) and a baseline for the monospace face. `HalfLeadingBaseline.kt` uses Inter's ascent for every face, so monospace text sits 1 px low. Shifting the text gives .9606 (iOS) and .9605 (Android) only once the band and line height are right too. Probability 0.1 each. A general monospace shift was checked against six other monospace tests: scores fall or stay failing. Skip.

---

## 57.5 — inline list items in body with an `em` margin

**Picture.** In all three `first-letter-exclude-*-marker` tests the whole picture is 60 or 80 px too far left. In the two inline ones "item" also sits over "after", the outside marker word is missing, and the count reads "2." where the reference has "3.". In the block-child one the web stacks "marker" over "item" in the last two lists.

**Cause (confirmed).**
- Margin: the body component carries `MarginLeft` as 5 em with no px value. All three readers take concrete px only and use 0: `bodyMarginLeafPx` in `ComposedCaptureGallery.tsx`, `canvasBodyMargin` in `ComposedRootStack.swift`, `resolveComposedCanvasMargin` in the Android harness.
- Display: `DisplayPropertyParser.kt` returns null on purpose for `inline list-item` and `inline flow-root list-item`, so they arrive as `Generic` and are not applied.
- Count: `ListOrdinal.ordinals()` (both twins) counts only `li` slots.

### 57.5a — the margin

**Fix.** In the converter, resolve `em` margins to px for the component whose role is `body-root`, using the font size `BorderWidthContext` already carries down the tree (`CssParsing.kt`, convertToIR). Body only, so no other document's wire form changes. No renderer change.

**Files.** `converter/.../CssParsing.kt` and a converter test.

**Reach.** 3 documents have an `em` body margin, exactly these. 8 css-contain documents have `auto` and must stay as they are.

**Cells.** `css-pseudo/first-letter-exclude-block-child-marker`: web 0.85, iOS 0.9, Android 0.9. Simulated by shifting only: .9858 / .9966 / .9932. The two inline tests do NOT turn from this alone (.833 to .912).

**Risk.** Low. The body element's font size must be read, not the root's (12 px gives 60, 16 px gives 80).

**Tests to add.** em margin on a body with its own font size; on a body without; `auto` unchanged; `em` on an ordinary element unchanged on the wire.

### 57.5b — the two display values

**Fix.** Add the two values to the display enum, parser and schema. The web writes them as they are and the browser draws the marker; its leaves need 57.25, or "item" and "after" stay stacked. Natives treat the element as an inline span, put the resolved marker string in front when the marker is inside, and log an outside marker. Count nested list items that belong to no inner list, in both `ListOrdinal` twins.

**Files.** Display property and parser in the converter, schema, web display applier, `InlineRunFold.kt`, `InlineRunFlow.swift`, `ListOrdinal.kt` and `.swift`. The members have unknown tags (`ibi`, `ibo`); the extractor should tag a non-HTML inline element `span`.

**Reach.** 2 documents use the display values. The count change touches the three exclude tests plus `all-prop-001` and `change-list-style-position-002` / `-003` (passing: look at them).

**Cells.** Needs 57.5a, 57.25 and 57.17a (the green letter).
- `first-letter-exclude-inline-child-marker`: web 0.65, iOS 0.5, Android 0.5. Shifted reference with the outside marker words blanked: .9836.
- `first-letter-exclude-inline-marker`: web 0.65, iOS 0.5, Android 0.5. Same upper bound: .975.
These bounds assume the natives place everything else correctly, which is why the probabilities are low.

**Risk.** Medium: a wire enum gains two values. Four separate parts must all work.

**Tests to add.** Parser rows for both values; schema fixture; ordinal of an `li` holding an inline list item; native fold with an inside marker.

---

## 57.11 — `hyphenate-character` string lost

**Picture.** `css-text/hyphens/hyphenate-character-005`: the stretch mark after the first broken line is missing, and the last letter before the break has its end-of-word shape. Same on all platforms.

**Cause (confirmed).** `bidi-bake.mjs` rewrites each line as a positioned run from the text node's own characters. The line text is stored as the word plus U+00AD, with `white-space: pre`. The browser's inserted hyphen is not a character of the node, so `groupCharRuns` never sees it, and the soft hyphen is invisible in a one-line box. (`textStyle` in `inPageBidiWalker` does not read `hyphenate-character` either.)

**Fix.** Read `hyphenate-character` in `textStyle`. When a baked run ends in a USED soft hyphen, replace it with that string (the normal hyphen for `auto`) and, for a joining script, a zero-width joiner so the letter keeps its joined form. Widen the run's box by the string's measured width, towards the left for right-to-left text.

**Files.** `tools/titan/bidi-bake.mjs`, `tools/titan/bidi-bake.test.mjs`.

**Reach.** One scored document ends a text in a soft hyphen: this one. Web .9970, iOS .9654, Android .9664, all false passes.

**Cells.** No failing cell turns. 3 false passes made right.

**Risk.** Low, but the native margins are thin (.0154 and .0164 above the line). The added mark moves the picture toward the reference; not simulated with native fonts.

**Tests to add.** Run ending in a used soft hyphen with a custom string, with `auto`, and an UNUSED soft hyphen mid-line (unchanged).

---

## 57.12 — run member that holds only empty children

**Picture.** `selectors/invalidation/nth-child-of-has`, line "Selectively ignored": "ignored" drops to a second line (iOS) or is missing (Android).

**Cause (confirmed in both twins).** `InlineRunFold.fold` (line 434) and `InlineRunFlow.swift` (`hasNested`, about line 731) treat a member as empty only when it has no text AND no children. Here the member is three nested empty spans, so it goes to the text path, and `flattenNestedRuns` gives up with "member-has-children". The three spans carry exactly the same 26 initial-value declarations as the sibling "ignored" span that already joins its line, so property admission will not refuse them.

**Fix.** Treat a member as empty when no descendant at any depth has text or paint (no size, border, background, padding, before/after). Both twins.

**Files.** `InlineRunFold.kt`, `InlineRunFlow.swift`, and their tests.

**Reach.** 11 documents hold a textless member with only textless children, but nine are css-break block-max/min-height tests whose members have height and background; they have no tag and paint, so the paint test must keep them out. `css-multicol/baseline-005` has a column-span member: its path must also stay unchanged. Only nth-child-of-has should change.

**Cells.** No failing cell turns. 2 false passes made right (iOS .9845, Android .9887).

**Risk.** Low if the paint test is strict.

**Tests to add.** Nested empty spans fold; a nested child with only a background, a size or a column span does not.

---

## 57.20 — loose text directly in the body is stacked

**Picture.** css-text `boundary-shaping-001` to `-008` and `-010` show "of", "f", "ice" on separate lines where the reference shows "office" on one. `css-values/attr-style-sharing-1` has two lines for one on the natives.

**Cause (confirmed).** Body children are emitted by `extract-fixture.mjs` as separate top-level components: `__text`, `__0`, `__text1` and so on (around lines 11913 to 11950). Nothing records that they are neighbours on one line.

**Fix.** Wrap a run of body text and plain inline elements in one unnamed host component with `_runs`. Move the inherited body values (font size, family, line height) onto the host and off the members, or the natives refuse the members. Do not wrap a run that contains an inline-block, a positioned element, or an element followed by a block.

**Files.** `tools/titan/extract-fixture.mjs` and its test; the path mapping that joins live data to components (`staticPathsForHtml`, `componentAtPath`) and the bidi bake's paths must agree, which is the real cost.

**Reach.** 19 scored documents have at least two inline neighbours in the body. About 12 remain with the limits above. Others seen: static-inside-inline-block, block-in-inline-015-print, scope-pseudo-element, color-layers-no-blend-mode (fails), display-contents-before-after-003, baseline-008, position-absolute-semi-replaced-stretch-input / -other (natives fail, inline-blocks), any-link-attribute-removal. Thinnest passing cells: boundary-shaping-010 Android .9610, web .9641, iOS .9650. None within .01.

**Cells.** No failing cell turns. False passes made right, about 17: web all nine boundary-shaping; natives 001, 008, 010 and attr-style-sharing-1. Tests 002 to 007 have members with vertical alignment, margin, padding or a border, which natives refuse; they stay stacked there.

**Risk.** Medium. Component ids change for these documents.

**Tests to add.** Text / inline / text gives one host; a block between them gives two; inline-block is not wrapped; live-data paths still map after wrapping.

---

## 57.21 — `display: contents` with before/after text

**Picture.** css-display `display-contents-before-after-001`, `-003`, `-details`, `-dynamic-before-after-001`, `-fieldset`, `-inline-001` / `-002` and others show P / A / S / S on separate lines on the natives, for "PASS" on one line.

**Cause (confirmed for the first half).** `ContentsUnboxing.isUnboxable` (both twins) keeps the wrapper when the element has `pseudos`; the code comment calls this a known approximation. Second half: even when it does unbox, `splice` makes the text a separate carrier component, so sibling texts are separate blocks (read in `splice`; the stacking itself is inferred). Dropping the condition alone would therefore not join the letters.

**Fix.** Do it in the extractor. For a `display: contents` element whose before/after are plain text (no box, or `display: contents`), and whose parent is a normal block container, replace the element by its before text, own text and after text in the parent's `_runs`; carry the inherited values onto the pieces. Do not do this when the parent is flex, grid or a table part, where each piece is its own item. This also fixes the web for the same documents and is the same step 17a needs for a letter inside `::before`.

**Files.** `tools/titan/extract-fixture.mjs` and its test. The runtimes stay as they are, so the `ContentsUnboxingTest` pins remain valid.

**Reach.** 40 scored documents contain `display: contents`; about a dozen have before/after text. Failing among all 40: display-contents-sharing-001 (all three), and dynamic-fieldset-legend-001, fieldset-002 and fieldset-nested-legend on natives; none turns from this.

**Cells.** 0. The nested-legend pair (.9451 / .9453) needs 57.36. False passes made right: about 16 native cells. `-tr-001` and `-td-001` stay (table parents). `-details-001` is another fault: a closed details drawn open. `counter-order-display-contents` shows C=1 three times on every platform, a wrong counter bake, and is not fixed.

**Risk.** Medium-low. The live-data merge maps by path, so the dissolve must happen after it.

**Tests to add.** Contents leaf with before/after in a block parent joins; in a flex and a table parent it does not; nested contents; a pseudo with a real box is not folded.

---

## 57.25 — web stacks words around before/after

**Picture.** On the web, about 15 documents show before text, own text and after text on separate lines.

**Cause (confirmed).** `renderEmptyContent` in `apps/web-harness/src/sdui/ComponentRenderer.tsx` (from line 992) returns bare text only for form controls, `li` and a short list of inline tags. All else goes through `PlaceholderContent` (line 1289), a span with `display: block`. This is the test harness, not the web runtime.

**Fix.** Under `WPT_MODE` only: return bare text (or nothing when there is no text) when the component has before/after text, computes to a list item, or has `display: contents` or an inline display.

**Files.** `apps/web-harness/src/sdui/ComponentRenderer.tsx` and its test.

**Reach.** 27 documents with text (web: 23 pass, 4 fail) and 27 without text, many of them at 1.0000. The placeholder span also sets black text and has a height; both go away, so inherited colour starts to apply. Compare all 54 before and after in the hidden browser first.

**Cells.** None alone. It is needed for the web cells in 57.5b and for a right picture in 57.5a. False passes made right: about 14 (before-after-001/002/003, dynamic-before-after-001, details, fieldset, inline-001/002, td-001, whitespace-inside-inline, counter-reset-reversed-pseudo-001/-003, before-preceding-whitespace-dynamic, scope-pseudo-element). Most of the css-display ones are also covered by the extractor step in 57.21; count them once. Letters in details and fieldset are also in a serif font on the web; cause not looked at.

**Risk.** Low to medium: many perfect cells change markup. Committed baselines are not affected because of the `WPT_MODE` condition.

**Tests to add.** Render tests for host with before text, list-item display, contents display, and a textless host; one that non-WPT markup is unchanged.

---

## 57.46 — text field chrome and placeholder

**Picture.** `css-cascade/revert-layer-015` and `css-pseudo/first-line-and-placeholder`: the reference has a thin 1 px grey border and placeholder text (grey on a green bar; red Arial 13.3 px). Ours has a 2 px inset border and no text; natives draw two borders.

**Cause (confirmed).**
- The live overlay bakes the browser's own default border, padding and background as if the author had set them (`overlayComputedOnComponent` in `post-load-extract.mjs`). A rule for exactly this fault exists, but only for `progress` and `meter` (`BAR_CONTROL_TAGS`, `barControlAuthorBoxSuppression`), because their default equals the CSS initial value.
- `placeholder` is not in `WIDGET_ATTR_KEYS` (`extract-fixture.mjs`, line 5020) nor in the three decoders, and the TEXTFIELD label is the `value` attribute only (`UAWidgetsResolve`).
- `::placeholder` is an unsupported pseudo-element.

**Fix.** Both parts together.
(a) For a text input the author did not style, compare its computed border, padding and background with a pristine input made in the same page, and do not write values that are equal.
(b) Forward the `placeholder` attribute and a small `placeholder` style bag (colour, background, from the cascade including `revert-layer`; the live page's `getComputedStyle(el, '::placeholder')` gives the result). Web: write the attribute and a `::placeholder` rule. Natives: use the placeholder as the label when `value` is empty, with its colour and band.

**Files.** `post-load-extract.mjs`, `extract-fixture.mjs`, the converter's meta model, `schema/ir-v2.schema.json` plus its spec pages, the three decoders, `runtimes/web/src/renderer/WidgetAttrs.ts`, `UAWidgetsResolve` and the text field plan on both natives.

**Reach.** Inputs in live-extracted documents: display-contents-state-change-001, revert-layer-015, first-line-and-placeholder, and suppression-dynamic-001 (author border: must stay).

**Cells.** `css-cascade/revert-layer-015` web 0.85, iOS 0.8, Android 0.8. Simulated: the green bar alone inside today's box scores .9865; the right border and bar without text .9997. False passes made right: 3 (first-line-and-placeholder).

**Risk.** Medium. Order matters: first-line-and-placeholder with the right border but no text scores .9925 and FAILS the coverage check, so (a) without (b) loses passing cells. The attribute is a schema change.

**Tests to add.** Unstyled input writes no border; author-styled input keeps it; a border set by script keeps it; placeholder on the wire through all decoders; label choice between value and placeholder.

---

## 57.51 — boxes generated beside text (skip)

**Picture.** `css-cascade/scope-pseudo-element`: the reference has a red box "B" beside "Foo" and a red box "A" after it. iOS draws neither; Android draws a plain "B" and no "A". The "One / Two" list also sits one line too high on natives.

**Cause (confirmed).** `PseudoTextBridge.inlineRun` refuses a before/after with a width, height, background or an own display, on purpose, and names this very test in its comment.

**Why skip.** The queue suggests the existing `InlineAtomFlow`; its header says it places opaque boxes only, "no text interleaving", so text beside a box would need new layout on both natives. In the corpus 20 documents have an in-flow box pseudo beside content, but only this one has a box on a text line; the 16 css-contain ones are blocks above children, and the css-display ones are `display: contents`, where the box declarations have no effect. Result: 0 failing cells turned, 2 false passes (iOS .9767, Android .9749) partly repaired, since the list fault stays.
The web side of this test (.9741) is 57.25.

---

## Dependencies between the items

- 57.5b needs 57.5a, 57.25 (web) and 57.17a (green letter).
- 57.17b reuses 57.17a's code. 57.17a and 57.21 both need "generated text becomes a run"; write it once.
- 57.21 and 57.25 fix many of the same web pictures. Do not add their counts.
- 57.17, 57.20, 57.21, 57.11 and 57.46 all edit `tools/titan/` extractor code, and three of them the same two files. They change documents, so every changed document needs the three captures looked at.
