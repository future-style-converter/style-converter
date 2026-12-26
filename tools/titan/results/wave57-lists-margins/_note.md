TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L9-lists-margins

# Lane L9 lists-margins (wave 57), builder note

9 commits on wave57/L9-lists-margins, base campaign/wave57. 1 unit dropped (U8).
No device was used. Native pictures are predictions from unit tests and arithmetic; web pictures were rendered and scored.

## Order and dependencies
Pick the commits in branch order: U3, U4, U2, U1, U5, U7, U6, U6b, U9.
- U7 needs U5 (nested lists have no browser margins). U9 needs U6. U6b's test sits in the same file as U6's.
- U4's rule for a declared line height has no carrier until U6 is in (descriptor-suffix, name-case-sensitivity).

## Final test runs (whole tree)
- Compose :runtime:testDebugUnitTest, all: green. Harness :app:testDebugUnitTest, all: green.
- SwiftUI Catalyst, all of StyleConverterRuntimeTests: 2470 run, 3 skipped, 0 failures.
- node --test tools/titan/*.test.mjs: 2590 run, 56 skipped, 0 failures. With a tools/titan/runs folder that holds only
  probe runs, 31 "local golden" tests fail (they look for the run of record). So the probe runs were moved out of the tree.
- apps/web-harness vitest: 47 files, 358 tests, green; tsc clean.

## Blast radius
Every collapse plan of all 1435 documents of wave57-open was dumped from the Kotlin planner, base against lane
(before U6, U6b and U9). Changed: inherit-computed-002, access-from-shadow-dom, override-in-shadow-dom (2 roots),
shadow-dom-part, counter-list-item-slot-order, counter-list-item (3 roots), counter-reset-increment-overflow-underflow
(2 roots). Nothing else. The Swift planner was not dumped; its twin tests pin the same numbers.
Wire: the changed documents were re-extracted by web probes and compared with wave57-open: 7 documents differ (carriers.json).

## U3-heading-margins (f0fbedf3) both natives
- Wrong: an h3 margin was 16 px; Chrome uses 1em of the heading's own 18.72 px.
- Changed: compose spacing/UaBlockChildMargins.kt uaVerticalBlockMargins; swift UABlockMargin.vertical(forTag:).
- Fix removed: HeadingRowsPlanTest / HeadingRowsPlanTests (real wire) fail, 16 for 18.72. NOTE: U2 alone also gives this
  number, so the corpus test fails only with U2 and U3 both removed; the table tests fail with U3 alone removed.
- Old pins that encoded the defect, updated: Compose UaBlockChildMarginsTest (U1 table, U10), UaBlockMarginFontBasisTest (h1),
  UaChildCollapsePlanTest REF-D, RootHoistBandTest; harness UaBlockMarginsTest.headings_scaleWithHeadingFont;
  Swift UABlockMarginTests, UABlockChildMarginTests (U1, U10, REF-D), UABlockMarginFontBasisTests (Y2, U13), ComposedRootStackTests.
- Expect: css-lists/counter-reset-increment-overflow-underflow ios (high). Also moves text-decoration-color (stays failing), counter-list-item.

## U4-heading-before-text (0c34d4db) Android
- Wrong: an h3 with only a ::before painted 16 px regular digits; Chrome paints them bold at 18.72 px.
- Changed: new content/BeforeAsOwnText.kt, called from PseudoTextFold.resolve. Applies to h1-h6 and to an element that declares
  a font or line height. No Swift twin: iOS already folds every ::before.
- Fix removed: PseudoTextFoldTest, "a heading with nothing but a before ..." and "a paragraph with its own line height ..." fail.
- Expect: counter-reset-increment-overflow-underflow android (.75; needs U3).

## U2-own-font-margins (1c3351ed) both natives
- Wrong: a 2em paragraph got 16 px browser margins, Chrome 32.
- Changed: new pair spacing/UaBlockEdgeContext.kt / UABlockEdgeContext.swift, passed through the planners and NestedHoistChain.
- Fix removed: UaBlockEdgeContextTest / UABlockEdgeContextTests fail (16 for 32, and 16 for 40), on the wire of inherit-computed-002.
- Expect: CSS2/cascade/inherit-computed-002 android and ios (high).

## U1-inside-gap (b3ecb729) Android
- Wrong: the gap after an inside square was swallowed by the symbol's fixed width; text at x 74, reference 78.
- Changed: ListMarkerSuffixGap.insideBox, used by ComponentRenderer's inside marker.
- Fix removed: ListMarkerSymbolPaintTest "an inside symbol and its gap put the text 22px in" fails. Pin updated: ListMarkerSuffixGapRowSeamTest.
- Expect: css-lists/change-list-style-type-001 android (high; the plan simulated .9649). change-list-style-position-001 moves too, up.
  css-pseudo/first-letter-exclude-inline-child-marker android moves too (its text 4 px right, 75 to 79 like iOS) and keeps failing.

## U5-nested-list-margins (ffcbb165) both natives
- Wrong: a list whose items hold only a marker, or a nested list, turned the collapse plan off, so the outer list sat 16 px too high.
- Changed: new pair GeneratedLineBox (a marker or ::before text is a line), insideList in UaBlockEdgeContext.
- Fix removed: "a list inside a list has no browser margins" and "a list whose items hold only their marker keeps its margins" fail on both.
  The ::before / ::after half alone removed: "text of a before or an after is a line" fails on both.
- Corrects 8 false passes (list 16 px too high): access-from-shadow-dom, override-in-shadow-dom, shadow-dom-part, counter-list-item-slot-order.

## U7-text-and-lists (a48041da) both natives
- Wrong: "Ordered lists" plus three <ol> in a float: an empty 20 px line between the lists, and no margins around them.
- Changed: new pair TextAmongBlocks; computePlan / fold take "breaks" (where the parent's text stands); a float's children keep their margins.
- Fix removed: TextAmongBlocksTest / TextAmongBlocksTests fail (no-line test with the filter off, "text between two lists" with breaks off).
  The closesEdge call alone removed: "a margin escapes from a container with text only on the side without text" fails on both.
- Expect: css-lists/counter-list-item ios and android (medium). Canvas 950 to 1028 px, the reference's height, by arithmetic.

## U6-author-counters (94d06994) extractor
- Wrong: any counter in a document stopped the marker bake, and counter() refused every author style.
- Changed: new counter-style-names.mjs, counter-style-scope.mjs; counter-style-bake.mjs, counter-bake.mjs, counter-style-author.mjs.
  Also found and fixed: predefined names ignore letter case, author names do not; a suffix without a space (",") goes out
  as a <string> marker when something follows it in the item, so no runtime adds a gap; a redefined predefined name goes out the same way; a counter-reset on the
  next sibling replaces the counter (we printed two numbers for counters()).
- Fix removed: 3 tests of counter-bake.test.mjs and the U6 / T7 ones of counter-style-bake.test.mjs fail.
- Old pins that encoded the defect, updated: "a counter STYLE name is case-sensitive: Decimal is not decimal" (the reference says it is),
  "dynamic counters bail the WHOLE fixture" (unrelated counters no longer do).
- Web probe: name-case-sensitivity .9593 f to .9928 PASS; descriptor-suffix .9533 to .9721 (all 15 lines).
  cssom-prefix-suffix-setter and -invalid: same document as before, still 1 (see Corrections).
  counter-list-item-2, -3, -slot-order: same score; they now carry baked markers with the numbers they painted before.

## U6b-counter-range (e96d187a) extractor
- Wrong: we printed 2150000000; Chrome does not take a step out of the 32-bit range and repeats 2100000000.
- Fix removed: the U6b test fails. Web probe: counter-reset-increment-overflow-underflow .997 to 1.

## U9-disclosure-web (d1d9d53e) extractor and web capture skin
- Wrong: "1." for the triangles, nothing for the ::before ones.
- Changed: new disclosure-symbols.mjs; a ::marker rule stops the bake only when it sets content;
  apps/web-harness TextBesideGenerated.ts: an element's text shares the line with its ::before / ::after.
- Fix removed: the U9 tests of both bake test files fail. TextBesideGenerated.test.tsx "is a bare text node" fails too;
  the web probe before that change scored .7017.
- Web probe: disclosure-styles .8652 f to 1 PASS. Old and new pictures compared by eye for the others:
  display-contents-before-after-002 .9712 to .9789, now reads PASS on one line. Better but still not right:
  scope-pseudo-element .9741 to .9959 (spaces around B and A missing), counter-order-display-contents .9715 to .9907
  (C=1 three times, reference 1 2 3), before-preceding-whitespace-dynamic .9884 to .9961 ("twowords"),
  first-letter-with-before-after .9907 to .9998 (F not green).

## Dropped: U8-display-markers
An outside marker of a list item that is not an <li> must hang from the border edge, inside the item's margin, on the baseline
of its first line. The hang layout wraps the whole item, margin included, so in change-list-style-position-002 (nested boxes with
40 px margins) the marker would land 40 px off. Neither renderer has a place between margin and border for it. It wins no cell, and
a wrong guard puts a bullet on a passing page (anchor-position-multicol-011 has nothing on the wire that tells it apart). Needs a device.

## Risks for the gate
- descriptor-suffix ios and android are within .01 of the line (.9596 / .9593) and their text changes completely (U6). Look at both.
- U7 on Android: medium; line heights inside the float were not measured.
- disclosure-styles on the natives gets triangles in place of discs; it keeps failing for its columns.
- L-other: the web lane's unit for text of a display:list-item div edits the same lines of apps/web-harness ComponentRenderer.tsx.

## Next wave
- counter-order-display-contents: the counter restarts in every parent; the reference counts on.
- change-list-style-position-001: the second line starts at x 78 on both natives, should be 56.
- Spaces next to a ::before / ::after are lost in extraction (scope-pseudo-element, before-preceding-whitespace-dynamic).

## Corrections (after the independent check)
- U1 carriers: first-letter-exclude-inline-child-marker (android) added; the report was right. disclosure-styles (android) added as
  well: its items paint through the same marker Row until U9 changes their document.
  first-letter-exclude-block-child-marker is NOT added, that half of the report is wrong. All 8 of its <li> start with a child of
  display list-item, so ListMarkerLinePlacement.ownsFirstLine is true and RenderListItemMarker returns before the changed Row. The
  item paints the marker itself (RenderOwnListMarker), with ListMarkerSymbol.paint alone: no gap, no fixed width, no U1 code.
  ListMarkerLinePlacementTest pins that answer on this document's own wire. That is also why the disc stands alone on its line.
  Script over all 1435 documents, every inside item with a disc, circle or square: the four listed ones, the one above, and
  change-list-style-position-003, whose items are not in a list and paint through RenderOwnListMarker too.
- U6: cssom-prefix-suffix-setter and -invalid are back at 1. A suffix without a space goes out as a <string> only when the item
  has text, boxes or generated content after the marker (counter-style-bake.mjs isEmptyItem); with nothing there, the gap cannot be
  seen and the marker text stays. Both documents are identical to wave57-open again, so they left carriers.json, and the three
  test pins changed for them are back to their old text. New test "U6: a suffix without a space goes out as a <string> only in
  front of content": fails with the rule removed and with the <string> removed. Web probe of all 56 tests again (wave57-l9e):
  the two are 1, every other score is as before (descriptor-suffix .9721, name-case-sensitivity .9928, disclosure-styles 1).
- U5 / U7 untested halves: every plan of all 1435 documents was dumped with each half off: no plan changes, but corpus documents do
  reach both, so they stay and got a test each, on both natives, on those documents' wire:
  css-lists/counter-reset-reversed-siblings-003 (text only in ::before, not a list item) for U5, and
  css-lists/counter-reset-reversed-nested (an item with text and a list after it) for U7. Each edge and the text on either side
  are covered. Seen failing with only that half removed: Compose 1 failure each (::before, ::after, the out-of-flow filter, the gate),
  SwiftUI 1 failing test each (::before, ::after, the gate). As written neither document has a margin; the tests add one (a <p>, a 10px list margin).
- Runs after the corrections: Compose both classes 13 tests green, SwiftUI both classes 12 green, node --test tools/titan 2590 run, 0 failures.
  No native source file changed, so the full native suites were not run again.

STATUS: COMPLETE
