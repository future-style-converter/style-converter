TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L2-inline-joins

# Wave 57, lane L2-inline-joins

Branch `wave57/L2-inline-joins`, base 6f2fd9e8, five commits, one per unit. All five units of the plan are built, none dropped.
Order: U3 needs U4 (both use `tools/titan/inline-pieces.mjs`, which the U4 commit adds). The other units stand alone.

| unit | commit | cells expected to flip | pictures made right |
|---|---|---|---|
| U1-empty-members | 8377e743 | - | nth-child-of-has ios/android |
| U2-baked-hyphen | 0b72988d | - | hyphenate-character-005 web (measured), ios/android (predicted) |
| U5-placeholder | 141a4537 | revert-layer-015 web/ios/android | first-line-and-placeholder web (measured), ios/android (predicted) |
| U4-contents-texts | 5197b248 | - | display-contents-inline-001/-002 all three; first-line-002 ios/android |
| U3-body-runs | 1040afd4 | - | boundary-shaping-001 and -005, attr-style-sharing-1, display-contents-before-after-001, -details, -fieldset, -dynamic-before-after-001 (see U3 for which platform); boundary-shaping-002, -003, -004, -006, -007, -008 web only |

No device was used. Every ios/android result below is a prediction; only the web numbers are measured.

## Proof shared by all units

- Final web probe, 43 tests (`webprobe.sh <tree> l2-final`): 41 pass. The two failures are display-contents-dynamic-pseudo-insertion-001 (.9956, was .9914) and display-contents-sharing-001 (.6815, document unchanged). Component comparison with wave57-open: every document that differs is in `carriers.json`.
- `node --test tools/titan/*.test.mjs tools/visual/*.test.mjs`: 3171 tests, 3111 pass, 0 fail, 60 skipped. This was run with the tree's own `tools/titan/runs/` moved aside. With it in place 31 "local golden" tests fail, because they see a runs folder and look for old gate runs that this tree does not have. That was seen before the last U4 fixup, and not one of the 31 is about a file of this lane.
- web vitest 1428 pass and web harness 355 pass, schema conformance all valid, converter SchemaConformance passes (run before the last fixup, which touches only `inline-pieces.mjs` and its test).
- Native suites were run focused, not whole: numbers per unit.
- Blast radius of U3 and U4: both passes run over all 1434 test fixtures in the shared tree (wave57-open has 1435 tests; first-letter-of-html-root-refcrash has no fixture); 19 documents change.
- Follow-up: line-joins-batch.test.mjs runs the extractor program itself on boundary-shaping-001 (U3) and display-contents-inline-001 (U4). It fails with either call taken out of the batch, which the units' own tests did not notice.
- `doc-staleness-check.sh` reports the test counts in README, CLAUDE.md and STATUS as stale. The integrator has to refresh those once for the whole wave.

## U1-empty-members (57.12)

- Wrong: a line member holding only empty boxes (`<span><span></span></span>`) made both native folds refuse the line, so its words were stacked.
- Changed: `InertMemberSubtree.kt/.swift` (new twins), one call each in `InlineRunFold.kt` and `InlineRunFlow.swift`; `InlineAtomRing.isInheritColor` is now internal.
- Proof: Compose InertMemberSubtreeTest 3/3, InertInitialValueTest 3/3, InlineRunFoldTest 45/45; Catalyst 51 tests, 0 failures. With the fix removed one test fails on each platform. In the final wire the Compose fold joins all five lines of nth-child-of-has.
- Prediction: nth-child-of-has ios/android stay passing, up from .9845/.9887. Fairly sure.

## U2-baked-hyphen (57.11)

- Wrong: the bidi bake rewrites a line broken at a soft hyphen and lost the page's own `hyphenate-character`.
- Changed: `tools/titan/bidi-used-hyphen.mjs`, called from `bidi-bake.mjs`.
- Proof: 92 bidi tests pass; the unit's test 5 fails with the call removed. Web .9997 (was .997), picture opened.
- Prediction: ios/android stay passing, up from .9654/.9664. The second line is a right-to-left run whose native drawing was not checked.
- Known departure: Chromium draws the letter before the hyphen in its final form.

## U5-placeholder (57.46)

- Wrong: an unstyled text field was written with measured box values that replaced its native look, and its placeholder text was not on the wire at all.
- Changed: `tools/titan/text-field-bake.mjs` with call sites in `post-load-extract.mjs` and `extract-fixture.mjs`; web `PlaceholderRule.ts`; natives `UAPlaceholder.kt/.swift` plus geometry and resolve; three optional `meta.attrs` keys (`placeholder`, `placeholderColor`, `placeholderBackground`) in the schema, spec 01 and 04, and golden `text-field-placeholder.json`.
- Pins changed: `UAWidgetsResolveTest.metaAttrs_unknownKeyIsLoud` and `UAWidgetsTests.testMetaAttrsUnknownKeyIsLoud` used `placeholder` as their example of an illegal key. It is legal now, so they use `pattern`.
- Proof: Compose UAPlaceholderTest 3, UAWidgetsResolveTest 11, UAWidgetsGeometryTest 15, IRDocumentDecoderTest 21, UAWidgetBlockLineTest 11, SchemaConformanceTest 31; Catalyst ConformanceTests 35, UAPlaceholderTests 3, UAWidgetBlockLineTests 11, UAWidgetsTests 21. All pass. With the fix removed: tooling 2 of 5 fail, web 1 of 3, Compose 2 of 3, iOS 2 of 3. Web revert-layer-015 1 (was a failing .9755), first-line-and-placeholder 1 (was .9834), pictures opened.
- Prediction: revert-layer-015 web certain; ios/android likely, the plan's .8 stands. The label position in the native field is computed (line at y 3, 15 high), not seen.
- display-contents-state-change-001 changes on the wire only: its input is off screen.

## U4-contents-texts (57.21)

- Wrong: a `display: contents` element stayed a component, and a component starts a new line. PASS stood on several lines, and Android lost the last piece.
- Changed: `contents-texts.mjs:joinContentsTexts` and `inline-pieces.mjs`, one call in `extract-fixture.mjs` after the counter bake.
- Proof: 7 tests; 5 of the then 6 failed with the pass disabled, and the seventh (added after) fails when its own part is removed. Web inline-001/-002 1 (were .9903). A throwaway Compose test on the probe's wire folded inline-002 and first-letter-001 to 'PASS'; inline-001 and first-line-002 are one plain text and need no fold.
- STILL WRONG: display-contents-first-letter-001. The "P" is black where the reference has it green, on web (.9999, unchanged) and in the new wire for the natives. The natives should gain the single line, not the colour.

## U3-body-runs (57.20)

- Wrong: loose body texts and the inline elements beside them became separate top-level components, so `of<span>f</span>ice` was three lines.
- Changed: `body-runs.mjs:wrapBodyRuns` puts such a run in one block; edge notes in `extract-fixture.mjs` keep the white space the trim removes.
- Proof: 5 tests, 4 on real corpus pages and 1 on a hand-written tree; all 5 fail with the pass disabled. Web: boundary-shaping-001 to -008 1 (001 .9787, 004 .9769, 006 .9708 before), attr-style-sharing-1 1, dynamic-before-after-001 1 (.9898), before-after-001 / details / fieldset .9789 (.9701 / .9724 / .9708), pictures opened. attr-style-sharing-1 was already right on web; its gain is ios/android.
- Compose fold on the new wire (one throwaway test, not committed; the Swift fold was NOT run on it): joins boundary-shaping-005, attr-style-sharing-1, dynamic-before-after-001. One plain text, no fold needed: boundary-shaping-001 and -010, before-after-001, details, fieldset.
- STILL WRONG on ios/android: boundary-shaping-002, -003, -004, -006, -007, -008. The fold refuses vertical-align, padding, margin, unicode-bidi and nested members, so they should stay stacked as today, now inside one block. -002 is on the must-not-move list; its margin is .019.
- STILL WRONG everywhere: boundary-shaping-010 is now one joined word but stands left, not centred (the `<div>` is never closed in the source, and the extractor closes it). Web .97 (was .9641). Its native margins are thin (.965/.961): read these two first at the gate.
- STILL FAILING on web: dynamic-pseudo-insertion-001 shows ASS; the script-inserted "P" is missing. The red frame in today's native pictures should go, because its box is no longer on the wire.
- In details and fieldset the body's `all: initial` resets are dropped; only kerning can differ.

## Risks

- Component names change in the U3 documents (the block is `<first id>__line`). Anything that looks components up by name in those 15 documents has to be re-read.
- U3 and U4 run after every pass that finds components by path. A new pass that does so must be placed before them.
- The new fold results come from unit tests on the wire, not from pictures.

## What the next wave needs

- Native lines with members that have margin, padding, vertical-align or nesting: boundary-shaping-002, -003, -004, -006, -007 (and -008, unicode-bidi).
- The first letter through `display: contents` (first-letter-001).
- inline-flex beside text (before-after-003), the lost space in whitespace-inside-inline, `td`/`tr` with `display: contents`.
- A script-inserted text in a page body (dynamic-pseudo-insertion-001), unclosed elements (boundary-shaping-010).
- The open or closed state of `<details>` on the wire.

STATUS: COMPLETE
