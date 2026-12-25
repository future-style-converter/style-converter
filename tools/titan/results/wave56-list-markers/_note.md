TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L4-list-markers
Branch `wave56/L4-list-markers`, five commits on `campaign/wave56` (9e7de932). U1-U4 are built in full. U5 is built without the plan's "tabular digits" part, on purpose: the correct rule would lower passing native cells (reason under U5). No unit is dropped.
No device was used: every iOS / Android cell below is a prediction. Every web number is from `webprobe.sh` (run ids `l4probe`, `l4probe2`).

## U1-cssom-setters — 981eaa7f
**Wrong.** A test that changes a `@counter-style` rule from script (`rule.pad = '3 "0"'`) made the marker bake give up, so all runtimes painted `1. 2. 3.`.
**Changed.** New `counter-style-setters.mjs: applyCssomSetters` replays the valid setters on copies of the rules before the author table is built (`counter-style-bake.mjs: bakeCounterStyles`). `counter-style-author.mjs` now records which sheet and rule each setter reaches. It still gives up when the sheet holds other rules, because rule indexes cannot be trusted there.
**Proof.** Web, open -> probe: pad f.9898 -> 1, prefix-suffix f.9919 -> 1; additive-symbols, fallback, name, negative, range .992-.998 -> 1. Re-extraction of all 1373 scored tests: only these 7 documents change. With the fix removed 3 of 5 tests in `counter-style-setters.test.mjs` fail, the corpus test included.
**Pin changed.** `counter-style-bake.test.mjs`: the half of "T7 ... a setter that takes effect bails" that pinned the giving-up is gone; it encoded the defect.
**Predicted.** pad and prefix-suffix on web (measured), iOS, Android; negative on iOS, Android. High: the natives paint the same baked text as the `-invalid` twins, which score .9994-.9999.

## U2-counter-spans — b8540367
**Wrong.** `<span>`s that hold only a `counter()` were separate boxes; both natives stacked them one per line.
**Changed.** New `counter-span-fold.mjs: foldCounterSpans`, called in `extract-fixture.mjs` after the generated-content bake, writes such a row as one text on the parent. It also folds the second line's plain, style-less spans (counter-003 / -004), which the brief missed: they stack too.
**Proof.** 4 tests; the corpus test fails with the call removed. Only counter-001..004 change. Web picture unchanged (.869 / .7991 / .8053 / .778).
**Depends on lane L1.** All four files start with a byte order mark that adds a 20px line. WITHOUT L1's U1-bom none of these cells passes, on any platform.
**Predicted (with L1 U1-bom).** counter-001..004 on iOS and Android. 001-003 medium-high; 004 medium (Georgian letters need the fallback face).

## U3-marker-none — 0b5b088d (web only)
**Wrong.** Web drew an empty 8px box for any `::marker` rule and ignored `::marker { content: none }`.
**Changed.** New `runtimes/web/src/renderer/MarkerPseudo.ts: markerSuppression`; `NodeRenderer.ts` merges it, `PseudoNodeRenderer.ts` returns nothing for a marker without text.
**Proof.** Web: counter-reset-reversed-list-item and -start f.938 -> P 1; anchor-position-multicol-011 .987 -> .999; disclosure-styles f.6454 -> f.8652 (still fails). 3 of 4 tests in `MarkerPseudo.test.tsx` fail with the fix removed.

## U4-string-markers — 62188525
**Wrong.** (a) `list-style-type: "x"` lost its quotes and its case in the converter, so no reader could tell it from an unknown style name. (b) `li::marker { content: "x" }` had no reader on the natives; web painted its own counter and an extra box.
**Changed.**
- Converter: `ListStyleTypeProperty.ListStyleType.StringMarker`, written as a quoted CSS string token (`"\"2. \""`). This is a WIRE CHANGE for string values only (before: the bare lower-cased text); `schema/spec/04-metadata-fields.md` says so.
- Extractor: new `marker-string-bake.mjs: bakeMarkerStrings` moves a `::marker` whose content is exactly one string to the item's own `list-style-type`. It refuses image markers, and items whose nested list item would inherit the string.
- `counter-style-bake.mjs: bakeNode`: a string type is out of scope, no longer counted as declined.
- Compose / SwiftUI: new `ListMarkerString` (decode, spaces kept as U+00A0), `ListStyleConfig.markerString` / `ListMarkerConfig.markerString`, no suffix gap for a string (`ListMarkerSuffixGap`, `isString`).
- Web: `ListStyleTypeExtractor.ts` no longer lower-cases a quoted value. The first probe showed `m` for `M` in scope-pseudo-element; the score alone (.9725, PASS) would have hidden it.
**Proof.** Web: first-letter-skip-marker f.9638 -> P .9999; scope-pseudo-element P.9629 -> P.9741; first-line-and-marker f.9538 -> f.9679. Seen failing with the fix removed: converter 3 of 4, node 3 of 7 (corpus test included), web 1 of 2, Compose 4 of 6, SwiftUI 4 of 6.
**Got worse, already failing.** first-letter-exclude-block-child-marker web f.8489 -> f.838 and -inline-child-marker f.7361 -> f.7354. The marker texts are now the right ones (`marker item`); the rest of the picture (`<o>` / `<ibi>` items absolutely placed over "after") is a different defect.
**Pins changed.** `ListMarkerSuffixGapHangSeamTest`, `ListMarkerSuffixGapRowSeamTest`: they match the call's source text, which gained an argument.
**Predicted.** first-letter-skip-marker iOS and Android: medium-high (the green first letter is still missing on all three runtimes, web passes without it). Not claimed: scope-pseudo-element iOS (its `::before` / `::after` boxes are missing) and first-line-and-marker (needs `::first-line` background).

## U5-marker-geometry — 44bcaecc (natives only) — PARTLY BUILT
**Wrong.** Painted disc / circle / square were 0.35em, centred in the line, in a box as wide as a font glyph: they sat 1-2px high and text after an `inside` symbol started 3-10px early. On iOS each `inside` square row was 21pt tall instead of 20.
**Changed.** New `ListMarkerSymbolMetrics` (Kotlin and Swift twins): Chromium's integer arithmetic on the font ascent, for size, height and box width. `ListMarkerSymbol` uses it; the SwiftUI symbol is measured in Inter and hangs from the baseline.
**Proof.** Numbers checked against two reference pictures (16px and 12px). Compose `lists.*` tests pass; SwiftUI 115 list tests pass, one of them a raster test of an `inside` square row (5x5 ink, text at 22, 7px above the baseline). Broken constants: Compose 2 of 3 fail, SwiftUI 3 of 3.
**Simulated, not measured.** I moved the ink in the wave56-open captures and scored them with the project scorer: change-list-style-type-001 iOS .851 -> .9695, Android .9303 -> .9649; change-list-style-position-001 iOS .9877 -> .9916, Android .9868 -> .9904. The simulation pastes the reference's own symbol ink, so it is a little optimistic.
**Pins changed.** `ListMarkerSymbolTest` / `ListMarkerSymbolTests`: the 0.35em, centred-top and constant-parity tests are replaced by the metrics tests; they encoded the defect.
**Not built: tabular digits.** The browser lays `1.` out with tabular digits and the natives do not. Inside markers of marker-text-matches-decimal, descriptor-suffix and the cssom tests have references that spell the marker as plain text, so the correct rule would lower passing native cells. Limited to a list's own un-baked `decimal`, it would add about .025 to change-list-style-type-001.
**Predicted.** change-list-style-type-001 iOS and Android: medium-high; margin over .95 is about .015 on Android.

## Blast radius
`carriers.json`. U1 / U2 / U4 come from re-extracting all 1373 scored tests with both trees (static pass), plus a search of the wave56-open documents for string markers, which covers the post-load ones. U3 is every document with a `marker` bucket. U5 is every document with a symbol list item (`u5-census.py`; a style name the natives do not model counts as the list's own type, as they paint it), over-reported on purpose: outside `display: list-item` boxes that are not `<li>` paint no native marker.
Watch natively, passing and moved: scope-pseudo-element Android (.9752), appearance-auto-details-list-item (.9677 / .968), change-list-style-position-001.

## Commands
- `node --test` over the extract-fixture, counter, marker, generated, post-load, bidi and view-transition test files: 942 pass, 18 skipped, 1 fail. The failure was mine: the probe leaves a partial `fixtures/wpt`, which stops "T7 integration" from skipping. It passes against the full fixtures of the shared checkout (37 of 37) and skips here after I removed the partial folder.
- `npx vitest run` 1396 pass; `npx tsc --noEmit` clean.
- `:converter:test` (ListStyle, UrlCasePreservation, Conformance, ValidatorRegistryParity filters), `:runtime:testDebugUnitTest --tests 'com.styleconverter.runtime.lists.*'`, SwiftUI `List*Tests` + `KoreanHangulFormalTests`: all pass. The full native suites were not run.

## For the gate and the next wave
- counter-suffix web reads .9985 in a probe and 1 in wave56-open. I probed the base commit with the same list: also .9985. It is the CJK fallback face of a short run, not this lane.
- `tools/titan/wpt-buckets.json` is needed by `extractFixture` and is not provisioned in a lane tree; I copied it from the shared checkout.
- Known gap: the converter splits a quoted string that contains a space inside the `list-style` SHORTHAND. No scored test has it.
- `::first-letter` / `::first-line` styling, and `<ibi>` / `<o>` list items, are what still fails the four css-pseudo marker tests.

## Corrections (after the independent check; all inside the U5 commit)
All four defects were real.
1. **Carriers.** `disclosure-styles` was missing for iOS and Android: its items name `disclosure-closed2` / `-open2`, which both natives do not know, so they paint the `<ul>`'s disc. The old script read the unknown name as "not a symbol". The new `u5-census.py` in this folder skips names that are absent from `ListStyleExtractor.typeFromKeyword`. Over all 1435 documents of wave56-open it finds 19, exactly one of them new. Added to both lists. The cell fails today on both (.6255 / .6127) and is not predicted to pass.
2. **Right-to-left lists on Android.** The ink was drawn at the box's left edge in both directions. `ListMarkerSymbol.paint` now puts it at the right edge when the draw scope's `layoutDirection` is `Rtl`, as SwiftUI's `.leading` already does. The wave56-open captures show the same split: the Android disc touches the text, the iOS one sits at the list's right edge. New twin tests: `ListMarkerSymbolPaintTest` (ink 0-5 in ltr, 13-18 in rtl, in an 18px box) and `testAnInsideSquareRowMirrorsInAnRtlList` (raster).
3. **Compose box width had no test.** `ListMarkerSymbolPaintTest` runs the modifier's own layout node: 18px inside, 13px outside, the glyph's width when alone on its line. It also pins the `hangsOutside` argument in the renderer source.
4. **Note.** Second line reworded: U5 has no tabular digits.

Seen failing: Compose with the width pin off, 1 of 3; with the rtl flip and the call-site argument removed, the other 2 of 3. SwiftUI with the list's direction ignored, the new rtl test only (ink at 42-46 instead of 55-59, which is exactly where Android painted it).
Real code: Compose `lists.*` 140 tests, 0 failures; SwiftUI list classes 116 tests, 0 failures.
Still a prediction, not a capture: the rtl position on a device.
STATUS: COMPLETE
