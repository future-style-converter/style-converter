TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L8

# Wave 57, lane L8-column-height

Branch `wave57/L8`, three commits, one per unit. All three units built, none dropped.
U3 needs U2 (its two wire types). U1 stands alone.

| unit | commit | cells expected to flip | false passes made right |
|---|---|---|---|
| U1-extract-depth | dfe9983d | clip-opacity-out-of-flow web, block-end-aligned-abspos-with-overflow ios (android uncertain) | anchor-name-multicol-003, anchor-position-multicol-nested-001, block-end-aligned-abspos-with-overflow, all web |
| U2-column-height-web | 22671e21 | column-height-005 web, column-height-009 web | column-height-001, 002, 003, 004, 006, 007, 008, 010, 012, 013 web |
| U3-column-height-natives | 6647926a | column-height-005 ios | column-height-005 android |

No device was used. Web numbers are measured (`webprobe.sh`, runs l8a, l8b, l8c); native results are predictions.

## Must be done when landing

- **CLAUDE.md was NOT changed.** The catalogue is now 560 properties. CLAUDE.md still says 558 (lines 63, 338, 339, 347),
  web real appliers 516 (now 518, line 347) and web applier files 520 (now 522, line 354). I am a subagent and may not
  edit that file. `tools/visual/doc-staleness-check.sh` runs in CI and fails until it is updated.
- The other documents carry 560 (README, STATUS, COVERAGE.md, coverage-audit.test.mjs). If another lane adds a property,
  the counts add up and these files conflict.
- Test counts in the documents are not updated (this branch alone: converter 598, web 1429, compose 3804, swiftui 2464).

## U1-extract-depth

Wrong: the static extractor stopped at body level 5 and dropped everything deeper without a word, so a page lost boxes.
Changed: new `tools/titan/walk-depth.mjs` (`BODY_WALK_MAX_DEPTH` = 12, `cutElements`, `cutNote`); the five places that
said 5 use it (`extract-fixture.mjs` twice, `post-load-extract.mjs`, `bidi-bake.mjs`, `post-load-own-text.mjs`). A page
that is still cut now prints a warning.
Proof:
- all 1435 tests extracted statically at 5 and at 12: 7 documents differ. A browser scan of the 268 script and shadow
  tests adds hanging-scrollable-001, which the brief had missed. absolute-tables-006 also reaches deeper, but its
  document stays the same and it is not scored.
- `walk-depth.test.mjs` 5 pass; with the constant put back to 5, tests 1 and 2 fail (seen).
- the extractor suites: 924 tests, one failure, the old pin. Pin updated: "extfixA: extractBodyTreeNested honours
  maxDepth=5 cap" now passes 5 itself, as the default is no longer 5. extract-fixture.test.mjs after that: 483 pass, 0 fail.
- web: clip-opacity 0.9271 → 1; block-end-aligned 0.9784 (empty) → 1; nested-001 0.9742 → 1; anchor-name-multicol-003 1;
  position-absolute-005 1; dir-style-01a 0.9999 → 0.9998; anchor-position-multicol-004 0.9897 and hanging-scrollable-001
  0.9914, both unchanged.
Pictures: anchor-name-multicol-003 web had red patches, now all green; nested-001 web now has its tall green bars;
block-end-aligned web was an empty box, now the green and hotpink squares.
Risks (natives):
- block-end-aligned: the plan said 0.95 for both. The positioned box is 10px tall with 60px of content. iOS probably
  draws it uncut in column one: a pass (about 0.966) with a picture that is still not right. Android may limit the
  children of a box with a declared height to that height; then it stays failing. About even.
- clip-opacity and nested-001 natives: may improve, not predicted.
- anchor-name-multicol-003 android passes with a margin of only 0.0098. The new boxes paint green inside red strips that
  are there today, nearly the same brightness, so it should not fall.

## U2-column-height-web

Wrong: the converter knew neither `column-height` nor `column-wrap` (css-multicol-2) and dropped both.
Changed: IR `ColumnHeightProperty`, `ColumnWrapProperty`; their two parsers, registry, validator and container scope;
`ColumnsExpander` reads the height after the slash (`columns: 2 / 10px` used to become a 10px column width); a web triplet
each; both natives claim the names; fixture `fixtures/properties/columns/column-rows.json`; golden
`schema/conformance/fixtures/v2/column-rows.json`, real converter output, compared with the converter by a test.
The fixture is a file of its own because the fidelity generator reads `longtail.json` (INPUTS.lock).
Left as it is: `columns` without a slash does not reset the two new longhands. No test sets them before the shorthand.
Proof:
- web probe, 13 of 13 pass. 005 0.9476 → 0.999, 009 0.9092 → 0.9832, the other eleven 0.999. All 13 pictures opened.
- red pixels in the web picture, before → now: 001 10000, 002 8400, 003 4000, 004 6000, 005 7500, 006 2600, 007 2500,
  008 1000, 010 10000, 012 2000, 013 2000 → 0 in every one.
- converter suite 598 pass. With the names taken out of the validator, 4 of the 6 tests in `ColumnRowsWireTest` fail (seen).
- web suite 1429 pass; tools/visual and conformance 600 pass.
Pins changed: `PropertyScopeTest` (container list, two names more), `coverage-audit.test.mjs` (558 → 560).
Follow-up: `columns: calc(100px/2)` became `column-height: 2)`, because the value was cut at every slash. Only a slash outside
parentheses separates now; new test in `ColumnRowsWireTest` (7 tests), seen failing. All 30 converted sections are unchanged.
Reach: exactly the 13 documents column-height-001 to -013. No other scored test uses either property or a slash in `columns`.

## U3-column-height-natives

Wrong: both natives took the column height from the container. In column-height-005 (two 25px columns of 100px in a box
50 x 400, a 400px child) iOS drew one column of 25 x 400 and Android two columns, with red beside them.
Changed: new `MulticolColumnHeight.kt` and `MulticolColumnHeight.swift`. With `column-wrap: nowrap` and a column height in
px, the columns are that tall and as many as the content needs; the extra ones overflow sideways. Called from
`MultiColumnApplier.MultiColumnDistributionLayout`, before every other pass, and `ColumnsApplier.fragmentPlan`, before every
other horizontal pass (vertical writing modes leave that function earlier).
Refused, with one log line: `wrap` and `auto` (rows), a column rule, a child with text or children, more than one child.
Follow-up: a vertical writing mode and a container of unknown width were refused without a word on both; they log the same line
now (one new test each, seen failing). No scored test has either together with `nowrap`.
Only in WPT capture, like the other fragment passes.
Proof:
- Swift, the real document drawn on the capture canvas: 0 red pixels, 10000 green, a 100 x 100 square at the reference's place.
- Compose, the real measure pass on the real document: four fragments, x 0, 25, 50, 75, each 25 x 100.
- seen failing without the fix: Swift 1 of 5 tests (the picture, two assertions) with the call switched off; Compose 2 of
  6 with `nowrap` not read. Whole suites with the fix: Swift 2464, Compose 3804, 0 failures.
Expected: the picture is then the one of column-height-001, which scores ios 0.9974 and android 0.9967 today.
005 ios f 0.9459 → about 0.997 (confidence high). 005 android passes today at 0.9966 with 5000 red pixels → right.
Reach: only 005 declares `nowrap`. The other twelve ask for rows or have no column height, and keep today's picture.
Risk: on Android the third and fourth column are drawn outside the box's own bounds. Nothing in this document clips, and
the overfull pass of wave 56 draws the same way, but no device has shown it.

## Next wave

- Rows of columns on the natives. Red pixels today: 002 android 8400; 003 ios 4000, android 7000; 004 ios 6000, android
  8000; 006, 007, 008, 012, 013 both. 009 fails on both (0.85) and needs rows, rules and text lines.
- column-height-011 ios and android, 5000 red pixels each: `column-count: 1` with overflow columns, no column height.
- **Android loses `column-count` in a document straight from the converter.** The wire says `2.0`;
  `MultiColumnExtractor.extractColumnCount` uses `toIntOrNull`, which refuses it, so the count is null (seen by decoding
  the new golden). The WPT runs do not show it, because their per-test files are rewritten by JavaScript as `2`.
- The rule `requires-tree-nesting` in `wpt-not-applicable.mjs` still describes depth 5; not touched.
- anchor-position-multicol-004 is still incomplete on web (0.9897).

STATUS: COMPLETE
