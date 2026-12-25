# Wave 56 mining: css-text, CSS2, css-overflow

Read-only pass over `wave55-final`. 45 failing cells: css-text 28, CSS2 15, css-overflow 2. Every picture was looked at.

**"sim"** = I edited a real capture to look as it would after the fix (moved or repainted pixels) and scored it with the campaign's own
scorer (`diffWebVsRef` in `tools/titan/inject-wpt-block.mjs`). A sim is not a device run. It says "if the fix does exactly this, the
cell crosses". It does not prove that the fix will do it. Cells without a sim say so.

Path shorthands: `EX` = `tools/titan/extract-fixture.mjs`; `K/` = `converter/src/main/kotlin/app/`;
`C/` = `runtimes/compose/src/main/java/com/styleconverter/runtime/`; `S/` = `runtimes/swiftui/Sources/StyleConverterRuntime/`.

## Summary

| # | cause | cells at stake | likely | confidence | effort |
|---|---|---:|---:|---|---|
| 1 | `3e2px` dropped by the converter | 3 | 3 | high | small |
| 2 | bidi bake keeps a source newline inside a `white-space: pre` run | 2 | 2 | high | small |
| 3 | inline root with `dir=rtl`: no isolation, wrong alignment | 3 | 3 | medium | small |
| 4 | UTF-8 BOM becomes a line of text | 3 (+4 web in css-lists) | 3 (2 are wrong pictures) | high web, medium natives | small |
| 5 | stray `</col>` ends the table fragment | 1 | 1 | high | small |
| 6 | web harness declares `lang="en"` for every page | 1 | 1 | high | small |
| 7 | `hyphenate-limit-chars: auto N N` dropped | 1 (+2 natives, separate) | 1 | high | small |
| 8 | bidi bake counts an inline margin twice | 1 | 1 | high | small |
| 9 | `em` and `inherit` border widths | 3 | 1 (+2 with the UA-margin half) | medium | small / medium |
| 10 | float root + clear in the next root | 2 | 2 | medium | medium |
| 11 | second `rel=match` reference ignored | 2 | 2 | medium | medium, scoring rule |
| 12 | iOS rounded line box (re-land with a guard) | 1 | 1 | medium | small |
| 13 | iOS `min-content` box collapses | 1 | 1 | low | medium |
| 14 | web has no `continue: discard` | 1 | 1 | medium | medium |
| 15 | s-11-1-1b-005: out-of-flow child loses its margin | 2 | 1 (wrong picture) | low | medium |
| 16 | between-float-and-text | 2 | 0-1 | low | medium |
| 17 | hanging-punctuation | 7 | 1 | low | medium |

Items 1-8 are small, mostly one file each, and sum to **15 likely** cells here (13 with a right picture). Items 9-14 could add about 8-10
more; count half of that. Items 15-17 should not be counted.

Duplicates of other briefs: #1 is also in `mine-break-multicol.md`; #4 is also `mine-pseudo-lists-counters.md` #2; #12 is also
`mine-requeued.md` #5. Count them once. #2 replaces the "no cheap idea" verdict on hyphenate-character-005.

---

## 1. Numbers written `3e2px` are dropped

- Picture: the bars span the whole width; the reference has 300px bars. Same on the three platforms.
- Cause: `K/parsing/css/properties/primitiveParsers/LengthParser.kt`, `lengthRegex` has no exponent, so the value becomes an unmapped
  Generic property.
- Cells: `CSS2/css-e-notation-test-2` web .9035, ios .8996, android .9002. Sim: 1.0000 / .9961 / .9967.
- Fix: optional `(?:e[+-]?\d+)?` before the unit. It needs a digit, so `1em` and `1ex` still parse as units. Mirror it in any sibling
  number regex the test uses. Add a converter test for `1em`, `1ex`, `1e2em`.
- Risk: every length goes through this regex. A census of the 1435 per-test IR files finds this value in this test only.
- Prior: none.

## 2. Bidi bake puts a source newline inside a run that preserves newlines

- Picture: in the introduction, `", and shaping is not interrupted."` splits: `",` stays on line 3 and `and shaping is` falls onto a
  line of its own, over the next content.
- Cause: `tools/titan/bidi-bake.mjs`, `groupCharRuns`. The source newline was collapsed to a 4.5px space by Chromium, so it has a positive
  box and is pushed as the raw character. `runProperties` then emits `white-space: pre`. The IR text is `"\",\nand shaping is"` in a
  20px-high box, so each runtime breaks the line at the newline.
- Cells: `css-text/hyphens/hyphenate-character-005` ios .9428, android .9475 (web passes at .9740 with the same defect).
  Sim with only the introduction corrected: ios .9672, android .9682, web .9971.
- Still wrong afterwards: the kashida line and the letter width of the word box. Both are in the sims.
- Fix: in `groupCharRuns`, a `\n`, `\r` or `\f` that owns a positive-width box is stored as a space. A preserved newline has no
  positive-width box and still ends the run, so `pre` text is unaffected.
- Risk: near zero. Census: this is the only baked run in the corpus with an interior newline.
- Prior: BACKLOG 610 and 3776 blame the kashida width; the newline is not mentioned there. This is a new idea.

## 3. `dir` on an inline root: no isolation, wrong alignment

- Picture: web paints the pieces in left-to-right order; iOS and Android have the right order but sit about 277px too far right.
- Cause: `EX` dir-attribute mapping (~9195-9210, 9408, 11453-11458) emits `direction: rtl` without `unicode-bidi: isolate`. Its comment says no
  runtime applies unicode-bidi; web does (`runtimes/web/src/engine/typography/UnicodeBidiApplier.ts`). The natives align the inline root
  to the start of *its own* direction instead of its container's. The bidi bake declined ("no block-level bake root for <span>").
- Cells: `css-text/bidi/empty-span-001` web .9037, ios .7929, android .7934. Sim of the shift: ios .9842, android .9930.
  Web is not simulated; it should be close to 1 because Chromium then gets the author's own CSS.
- Fix: for an inline-level root with a `dir` hint in an LTR container, also emit `unicode-bidi: isolate` and `text-align: left`.
  `text-align` does nothing on a web inline box.
- Risk: this is the only document in the corpus with an RTL inline *root*. Restrict the change to roots; all-prop-001 and bidi-tab-001 (pass)
  carry the shape on nested children and must stay byte-identical.
- Prior: none.

## 4. A UTF-8 BOM is extracted as text

- Picture: everything is one 20px line too low.
- Cause: `EX` `extractFixture` reads the file as utf8 and keeps U+FEFF, which becomes the text of component 0. The stylesheet reads
  (~8974, ~9095, ~9113) and the post-load twin have the same read.
- Cells here: `css-text/hyphens/hyphens-vertical-001` web .8909, ios .8801, android .8819. Sim: 1.0000 / .9702 / .9616.
- Warning: both native pictures stay **wrong** after the fix. iOS paints the text horizontally; Android breaks "hyphenat/ion" and overflows
  the second box. Book them as passes with a wrong picture. No veto fired on the sims.
- Outside this share: css-lists counter-001 to counter-004 on web (.78-.87, sim .9999-1.0), counted in the other brief.
- Fix: strip one leading U+FEFF after each read.
- Risk: only 5 scored documents start with a BOM. All 5 are failing today.
- Prior: none.

## 5. A stray `</col>` ends the table

- Picture (web): green shape with one red square and five missing squares; the reference is a full 200px green square.
- Cause: `EX` `walkChildren`: `if (html.startsWith('</', i)) break;`. HTML ignores an end tag with no open element. The test writes
  `<col></col>`, and `col` is void, so the walk stops at `</col>` and drops the cells that follow. IR: tables 3, 4, 8, 12 and 17 hold only a
  col or colgroup; tables 7, 13 and 14 hold an empty tbody.
- Cells: `CSS2/borders/border-conflict-style-107` web .9381. Sim: .9990.
- Why the rest should be right: Chromium does the border conflict itself, and every table whose cells reached the wire is already correct.
- Fix: in `walkChildren`, skip an end tag whose name is `col` instead of stopping.
  Do **not** skip every stray end tag: `discard-multicol-003` has a stray `</p>` whose dropped siblings help it today, and `</br>` creates a
  real `<br>` in HTML. `scanOwnText` (~3529) already skips stray end tags. Table 4 (`<colgroup>` never closed) also works out: `adoptsUnclosedBody`
  declines without a `style` attribute, so its cell becomes a sibling, as in HTML.
- Risk: this is the only scored document with `</col>`.
- Natives: ios .6564, android .3262 stay red. They need collapsed-border conflict resolution and float rows (BACKLOG 2145-2160). Large; expect 0.
- Prior: BACKLOG 2145-2160 records the native half. The dropped cells are new.

## 6. The web harness declares English for every page

- Picture: web hyphenates the words of a page that has no language; the box is 884px tall.
- Cause: `apps/web-harness/index.html` line 2, `<html lang="en">`. `decorateProps` in `apps/web-harness/src/sdui/ComponentRenderer.tsx`
  sets `lang` only when `meta.lang` exists, so pages without a language inherit English and its dictionary.
- Cells: `css-text/hyphens/hyphens-auto-001` web .7606. Not simulated; the natives do not hyphenate and score .9950 / .9910.
- Fix: in WPT mode clear the document language. Keep it for the ordinary fixtures.
- Risk: all web cells of pages without a language: font fallback for CJK, `quotes: auto`, case mapping. The references were taken on
  pages without a language, so moves should be towards them. Needs a web-only before/after diff over every section.
- Prior: BACKLOG 2218 covers the natives only.

## 7. `hyphenate-limit-chars: auto N N` is dropped

- Picture (web): the boxes using `auto` tokens hyphenate without the limits; the box with a plain `8` is right.
- Cause: `K/parsing/css/properties/longhands/typography/HyphenateLimitCharsPropertyParser.kt` returns `Raw` when the first token is `auto`;
  `runtimes/web/src/engine/typography/HyphenateLimitCharsExtractor.ts` ignores `raw`.
- Cells: `css-text/hyphens/hyphenate-limit-chars-001` web .9068. Not simulated; the plain-number box shows Chromium does the rest.
- Fix: parse `auto` as a missing value; the web extractor already prints `auto` for one. Update the converter goldens if any carry it.
- Risk: only carrier in the corpus.
- Natives (ios .8919, android .8581): a separate, medium unit; not counted. iOS needs the overflow fallback and the limits in
  `S/StyleEngine/typography/GreedyLineBreaker.swift` `split`; Android needs dictionary positions as our own line breaks
  (`C/typography/wrapping/AutoHyphenation.kt`, `PreBreakPipeline.kt`), because Minikin breaks at every letter in a 1ch box.
  `hyphenate-character-002` iOS passes by .0034 on this path.
- Prior: none for the parser.

## 8. Bidi bake counts an inline margin twice

- Picture (web): rows 2 and 4 have a 20px gap between the Arabic pieces; the reference has 10px.
- Cause: `tools/titan/bidi-bake.mjs`, `boxProperties`: the box is emitted `position: absolute; left: <border-box left>`, but the element
  keeps its own `margin-left/right: 10px`, which shifts it again.
- Cells: `css-text/boundary-shaping/boundary-shaping-009` web .9482. Sim: .9726. Natives with the same fix: ios .9087, android .7648, so
  they stay red (different Arabic glyph widths, joins not kept across the span).
- Fix: `boxProperties` emits zero margins. Do it for nested boxes only, not for roots.
- Risk: only this document has a margin on a baked nested box.
- Prior: none.

## 9. `em` border widths become 0 and `inherit` becomes 3px

- Picture: the outer 16px border is missing and the inner one is 3px instead of 16px. The natives also place the inner paragraph 16px too high.
- Cause: `K/irmodels/ValueTypes.kt`, `BorderWidthValue.fromLength` (`length.pixels ?: 0.0`) and `fromKeyword` (anything unknown becomes
  `medium`, 3px). The runtimes trust that number: `runtimes/web/src/engine/borders/sides/_shared.ts`, `C/borders/sides/BorderSideExtractor.kt`,
  `S/StyleEngine/borders/sides/BorderSideExtractor.swift`.
- Cells: `CSS2/cascade/inherit-computed-002` web .6068, ios .5945, android .5933. Not simulated.
- Fix: resolve both in the extraction, where the element's font size and the parent's computed width are known. No runtime change.
- Natives also need the UA margin of a nested `<p>` with its own font size: callers of `C/spacing/UaBlockChildMargins.kt`
  `uaChildBlockEdges` and `S/StyleEngine/spacing/UABlockChildMargin.swift` `childBlockEdges` pass no own font size
  (`MarginCollapsePlanner.swift` 151 and 202). The helper `UaBlockMarginFontBasis.ownFontSizePx` exists. That half moves every nested
  `p` or heading with its own font size, so treat it as a separate unit with its own census.
- Risk of the first half: the only other `em` border carrier is `text-decoration-inset-025` (all red).
- Prior: wave 46 did the UA margin for roots only.

## 10. A float at the root, cleared inside the next root

- Picture: natives draw the green box 100px too low and 90px tall.
- Cause: `C/layout/FloatClearance.kt` `resolve` and `S/StyleEngine/layout/FloatClearance.swift` work inside one composed root. Here the float
  is its own root and takes 100px in the root stack (`apps/android-harness/.../ScreenshotCaptureScreen.kt` ~1786, iOS `ComposedRootStack.swift`).
  The resolver also declines when a wrapper between them has a margin; here it has 80px.
- Cells: `CSS2/floats-clear/clear-after-top-margin` ios .9168, android .9160. Sim: .9992 / .9984.
- Fix: resolve over a synthetic body that holds all roots, give the root float no height, and allow a wrapper margin when padding stops
  it from escaping.
- Risk: every CSS2/floats-clear native cell. Thinnest: clear-on-child-with-margins ios .9505,
  adjoining-float-nested-forced-clearance-003 ios .9557, -002 android .9648. Arm it only when a root float is followed by a clearing descendant.
- Prior: BACKLOG 0(j') stages "composed-root float rows" for wave 56. Same area; plan them together.

## 11. A test with two accepted references is scored against the first only

- Picture: the test accepts "1 ex-/ample" or "1 / exam-/ple". Web and Android paint the second exactly.
- Cause: `EX` `extractRefHref` (654) keeps the first `rel=match`; `tools/titan/capture-browser-ref.mjs` (801-825, 980) and
  `inject-wpt-block.mjs` know one reference. WPT says matching any of them passes.
- Cells: `css-text/hyphens/hyphens-auto-last-word-001` web .9458, android .9450. Sim: android against the second layout .9979.
- This is a **scoring-rule change**, not a rendering fix. It needs a decision by the orchestrator, a new frozen reference, and honest
  separate booking. It can only raise scores. 10 scored tests have more than one match link; no other failing cell gains.
- Prior: none.

## 12. iOS rounded line box (NB-ios)

- Picture: lines drift down by a fraction of a pixel each.
- Cells: `css-text/hyphens/hyphenate-character-004` ios .9477 (device measured about .975 in wave55-pre).
- Prior: reverted in wave 55 (22c51ee9) because `hyphenate-character-002` ios fell .9534 to .9165. BACKLOG 486-512, target-picker-tried rows 34 and 46.
- New idea: re-land `tools/titan/results/wave55-hyphen-ios-linebox/unit-NB-ios.patch` with `seam-1.patch`, but not when
  `hyphenate-character` is the empty string. Probe -002 and -004 on a device first.

## 13. iOS `width: min-content` collapses

- Picture: iOS paints a 2px sliver and no text; the reference wraps `2020-` / `12-12`.
- Cause: `S/StyleEngine/sizing/SizeApplier.swift` `MinContentWidthLayout` proposes zero width; a text with no space yields almost no width. The
  exact step that returns zero was not traced.
- Cells: `css-text/hyphens/hyphens-auto-min-content` ios .9849 (coverage and degenerate vetoes). Not simulated.
- Fix: minimum width = widest piece between line-break opportunities; a hyphen between digits needs the exact UAX 14 rule.
- Risk: only carrier in the corpus. Android passes at .9697 with a wrong picture (one character per line) and web at 1.0.
- Prior: none found.

## 14. Web has no `continue: discard`

- Picture: web paints the "Spanner 1" row that should be discarded; the box is one line taller.
- Cause: Chromium does not support it; `runtimes/web/src/engine/regions/ContinueApplier.ts` only passes the declaration through. The natives
  discard overflow columns (`C/columns/MultiColumnApplier.kt`, `discardOverflow`).
- Cells: `css-overflow/line-clamp/discard/discard-multicol-003` web .8901. Not simulated; the rest of the picture matches.
- Fix: after layout, the web renderer removes children from the first overflow column onward, when `Continue` is discard on a multicol box.
  Needs a measured pass, so it is not a pure style rule.
- Risk: three more carriers, web passing: discard-multicol-001 .9946, -002 .9942, -004 1.0000.
- Prior: BACKLOG 3774 (d) recorded it, never tried.

## 15. s-11-1-1b-005 natives

- Picture: Android paints the text at x16,y26 instead of x24,y42; iOS clips it to "Te". The black square is missing on all three;
  web passes without it.
- Cause: the UA margin of an ordinary (non-heading) out-of-flow child is not applied (BACKLOG R9, ~655); body `overflow: hidden` is applied to the
  body box instead of the viewport on iOS; the body background is replaced by the html one in `EX`.
- Cells: `CSS2/css21-errata/s-11-1-1b-005` ios .9536 (vetoed), android .9307. Sim android with the text moved: .9929 without the square, .9983 with it.
- Expect 1 at best (android), a wrong picture without the square. `mine-requeued.md` found no cheap idea either.

## 16. between-float-and-text natives

- Picture: iOS puts the green box at y68 with red below it; Android paints the red float over the green box.
- Cause: four separate gaps: an extra line from the whitespace after the positioned child; a float after text drops below the line; the positioned box
  must paint above the float; the iOS static position ignores the no-break-space line.
- Cells: `CSS2/abspos/between-float-and-text` ios .9220, android .9527 (vetoed). Sim: .9974 / .9967.
- Four fixes for one test. Not recommended.

## 17. hanging-punctuation

- Picture: the reference hangs the full stop or bracket past the line edge; we wrap it onto a new line or keep it inside.
- Cause: no engine implements it, Chromium included; web only prints the declaration.
- Cells: block-bound-001 web .8415, ios .7361, android .7450; inline-bound-001 web .8467, ios .6789, android .6176; inline-001 android .9452.
- Sims with right line breaks: block-bound web .9730, android .8394; inline-001 android .9532 (too thin to count).
- Web idea: `margin-inline-end: -1em` on the hanging character plus a 1em collapsible space after it. inline-bound also needs its
  background not to cover the hung glyph.
- iOS also has its own bug: CJK text without spaces keeps a one-line box and overflows upward (`singleLineText`, `S/Renderer/ComponentRenderer.swift`
  ~4960). Fixing it reaches about .84 only.
- Prior: BACKLOG 2850-2861 and 3732-3746 (listed as an exclusion candidate; I do not recommend excluding it).

---

## Not winnable cheaply, or not explained

| cell | why |
|---|---|
| hyphenate-character-002 web .9344 | Chromium's own dictionary breaks "tation"; the reference wants "ta/tion". Missed in wave 54 (tried row 33). Wall. |
| hyphenate-character-002 android .9249 | paints `-` for an empty hyphenate-character, a leading space takes a line after `<br>`, "re/al" split. Needs the native unit in #7; no sim. |
| boundary-shaping-009 ios .8919, android .7531 | glyph widths and joins across spans. #8 is not enough. |
| block-ellipsis-032 android .9452 | removing the red band alone gives .9447 (sim). Also needs hanging space dropped before the ellipsis and the ellipsis column. Missed in waves 50 and 52 (BACKLOG 2755-2800, tried row 8). |
| border-conflict-style-107 ios, android | see #5. |
| hyphenate-limit-chars-001 ios, android | see #7. |
| hyphens-auto-min-content ios | the exact reason for the near-zero width is not proven (#13). |
