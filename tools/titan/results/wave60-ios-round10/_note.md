TREE: <scratch>/w60/trees/ios (branch wave60/ios, six commits on campaign/wave60 9776b7b34)

# Wave 60, iPhone, round ten: the faults of the ninth check

What each unit does stands in its commit message; the rules for both phones are in SHARED-9.md, "Round ten (iPhone)".

## The check (check9-last-round.json)
- mustFix 1: U55 `HiddenUnderGround`, `ComponentRenderer.negativeLayer`. Cause: the box was drawn behind the host with the size of an empty box (no used size handed down). Row 3 of x9-rows (hidden under the ground of the parent) comes from the same rule.
- mustFix 4: U56 `ColumnGrounds`, `CollapsedBorderConflict`. Cause: TableSpanGrid refuses a painted column and a column group with children; the rows then stood alone. Also found: among columns with a width those without one were dropped.
- mustFix 2: U57 `ButtonContent.centred`; bold words `PlainControl.needsBox`.
- mustFix 7: U57 `ButtonContent.hugs`.
- mustFix 6: U58 `MulticolWholeBoxes.areMixed`, `ColumnLists`, the margin under the last box (`trail`), one paragraph alone (`lone`).
- mustFix 8: U59, one condition in ComponentRenderer (the width of a block with `width: auto` was asked for with a column count only).
- mustFix 3: U60. The log said float-flow: negative-margin, as the check supposed. `FloatFlowItems.refusal`, `FloatFlowWalk.joined` and `beside`.

## Pictures (tool: 5 x 5 px tolerance, colour difference above 80; <scratch> = the w60 folder)
- Pages of check-9 (documents check-9/ir, final captures <scratch>/ios11/d8, base check-9/after): c9-article parts 3092 to 443, 10907 to 3, 10909 to 0; c9-table 2417 to 5; c9-settings 49 to 0; c9-shop and c9-dash as before (27 and 571 at most). x9-rows 3: 200 to 3, 7: 120 to 0, 10: 10 to 0, 11: 29 to 13, 16: 21 to 3, 25: 491 to 12, 32: 779 to 4, 33: 1650 to 3. No row and no part worse.
- 55 rows drawn by me for the same faults (y1-rows, y2-rows; sources <scratch>/ios11/pages, pages2; web runtime of the tree as a second reader of y2: PASS 1): 35 better, 0 worse against the code before (y1.png, y2.png beside Chrome).
- Pages, gallery and extra pages with the predecessor's lists and documents (<scratch>/ios10/{p1,g1,n1,e1}/stage, base ios10/{p1,g1,n1,e1}/cap, final ios11/{p1,g1,n1,e1}/cap): 5 different pictures changed, all looked at beside Chrome. gallery-30-bare (columns in order, 6490 to 1857 unlike pixels), w7-html and v9-probe (column colours, columns of a table that did not line up), ck-flex (label of a button centred, 1 px), p6-a (below, "left"). The 29 pages of docs8/check7 are in the first list; the two of them that changed are w7-html and v9-probe, both nearer. The gallery changed in gallery-30-bare only.
  All lists, the check's pages and the 1435 documents were drawn with the committed sources.
- 1435 scored documents (docs8/corpus/all, final code, <scratch>/ios11/a2/cap). Against ios9/allf/cap and ios10/a1/cap: 2 changed, both carriers, both nearer: css-writing-modes/direction-upright-002 0.5997 to 0.5998 (two tables have the colours of their columns, as the reference has), css-text-decor/text-decoration-inset-025 0.4026 to 0.4180 (both columns begin at the top). Against open-new/cap: exactly the 79 names of trial/ios-changed.txt; none falls below 0.95; three rise above it. All 79 with their scores are at the end of this note.

## Tests
3574 Swift tests, 0 failures, 1 skipped, on the committed sources. The 16 tests of the six new classes against the old sources: every drawing test fails (36 failures).
Two tests call the new functions directly and cannot fail that way: testWhichGroundHides, testMarginsBelowZeroJoin. ColumnGrounds, HiddenUnderGround, MulticolWholeBoxes and FloatFlowWalk.swift stayed in that build, unused.
spec-cite-validate 15 of 15. No old pin changed. Only the tip was built and tested, not each commit.

## Looked at and left
- c9-dash part 0 (571): the faces in the header stand about 2 px off, as before; not in the check's list.
- p6-a, last row (an extra page): a paragraph with bold words, two more after it, in two columns. It was in the wrong order and is in order now, but the second paragraph is not cut over the columns as in Chrome (a paragraph with runs stays whole among others).
- y1-rows 12: a word after an inline-flex button stands on a line of its own. y2-rows 7: `<input type=submit>` with a width breaks its label (Chrome keeps one line). y2-rows 18: a figure is not cut between its picture and its caption. y2-rows 26: one paragraph in columns with a height is not cut. All as before the round.
- `<col span="2">`: the wire has no `span` for a column, so the columns after it are counted one short. Needs the page reader and the schema.
- `ButtonContent`: a button with a generated box in its line (an arrow) keeps the old path, its label is at the top when stretched.
- A negative box that is only half covered by a ground is drawn whole (the tree has one place per box).

## Risks
- The negative layer is now inside the margins of its host (capture and page view only). A host with opacity or a transform is a stacking context and holds the box itself, as before.
- A row of floats beside `margin: 0 -8px` flex rows is claimed by the float calculator now; the scored float documents did not move.

## The 79 pictures against open-new/cap: score before, score now, recorded in wave 59
- css-text-decor__text-decoration-inset-025 | 0.4332 -> 0.4180 | recorded f 0.4332 
- css-overflow__line-clamp__block-ellipsis-023 | 0.9874 -> 0.9858 | recorded P 0.9931 
- css-overflow__line-clamp__block-ellipsis-024 | 0.9874 -> 0.9858 | recorded P 0.9931 
- css-overflow__line-clamp__block-ellipsis-025 | 0.9894 -> 0.9881 | recorded P 0.9938 
- css-lists__add-inline-child-after-marker-001 | 0.9978 -> 0.9978 | recorded P 0.9978 
- css-lists__add-inline-child-after-marker-002 | 0.9982 -> 0.9982 | recorded P 0.9982 
- css-lists__change-list-style-position-001 | 0.9978 -> 0.9978 | recorded P 0.9978 
- css-lists__content-property__marker-text-matches-circle | 0.9990 -> 0.9990 | recorded P 0.999 
- css-lists__content-property__marker-text-matches-decimal | 0.9908 -> 0.9908 | recorded P 0.9908 
- css-lists__content-property__marker-text-matches-disc | 0.9992 -> 0.9992 | recorded P 0.9992 
- css-overflow__line-clamp__block-ellipsis-004 | 0.9994 -> 0.9994 | recorded P 0.9975 
- css-overflow__line-clamp__block-ellipsis-005 | 0.9989 -> 0.9989 | recorded P 0.9972 
- css-overflow__line-clamp__block-ellipsis-006 | 0.9989 -> 0.9989 | recorded P 0.9972 
- css-pseudo__first-line-inherited-with-transition | 0.9996 -> 0.9996 | recorded P 0.9996 
- css-ui__appearance-auto-details-list-item | 0.9997 -> 0.9997 | recorded P 0.9997 
- css-cascade__scope-pseudo-element | 0.9987 -> 0.9988 | recorded P 0.9988 
- css-counter-styles__counter-style-at-rule__broken-symbols | 0.9991 -> 0.9992 | recorded P 0.9992 
- css-counter-styles__counter-style-at-rule__name-case-sensitivity | 0.9706 -> 0.9707 | recorded P 0.9711 
- css-counter-styles__cssom__cssom-negative-setter | 0.9962 -> 0.9963 | recorded P 0.9963 
- css-counter-styles__cssom__cssom-negative-setter-invalid | 0.9962 -> 0.9963 | recorded P 0.9963 
- css-lists__content-property__marker-text-matches-decimal-leading-zero | 0.9909 -> 0.9910 | recorded P 0.991 
- css-lists__content-property__marker-text-matches-square | 0.9996 -> 0.9997 | recorded P 0.9997 
- css-pseudo__backdrop-animate-002 | 0.9990 -> 0.9991 | recorded P 0.999 
- css-text-decor__text-decoration-inset-014 | 0.9967 -> 0.9968 | recorded P 0.9967 
- css-counter-styles__arabic-indic__css3-counter-styles-103 | 0.9975 -> 0.9977 | recorded P 0.9977 
- css-counter-styles__counter-style-at-rule__access-from-shadow-dom | 0.9997 -> 0.9999 | recorded P 0.9999 
- css-counter-styles__counter-style-at-rule__shadow-dom-part | 0.9997 -> 0.9999 | recorded P 0.9999 
- css-counter-styles__cssom__cssom-additive-symbols-setter | 0.9997 -> 0.9999 | recorded P 0.9999 
- css-counter-styles__cssom__cssom-additive-symbols-setter-invalid | 0.9997 -> 0.9999 | recorded P 0.9999 
- css-counter-styles__cssom__cssom-symbols-setter-invalid | 0.9997 -> 0.9999 | recorded P 0.9999 
- css-lists__counter-list-item-3 | 0.9995 -> 0.9997 | recorded P 0.9997 
- css-lists__counter-list-item-slot-order | 0.9991 -> 0.9993 | recorded P 0.9993 
- css-overflow__line-clamp__block-ellipsis-013 | 0.9978 -> 0.9980 | recorded P 0.9987 
- css-overflow__line-clamp__block-ellipsis-014 | 0.9978 -> 0.9980 | recorded P 0.9987 
- css-overflow__line-clamp__block-ellipsis-015.tentative | 0.9978 -> 0.9980 | recorded P 0.9987 
- css-overflow__line-clamp__block-ellipsis-017 | 0.9978 -> 0.9980 | recorded P 0.9987 
- css-pseudo__first-letter-exclude-inline-marker | 0.9932 -> 0.9934 | recorded P 0.9934 
- css-pseudo__first-line-and-marker | 0.9979 -> 0.9981 | recorded P 0.9981 
- css-counter-styles__cssom__cssom-fallback-setter | 0.9996 -> 0.9999 | recorded P 0.9999 
- css-counter-styles__cssom__cssom-fallback-setter-invalid | 0.9996 -> 0.9999 | recorded P 0.9999 
- css-counter-styles__cssom__cssom-pad-setter | 0.9975 -> 0.9978 | recorded P 0.9978 
- css-counter-styles__cssom__cssom-pad-setter-invalid | 0.9975 -> 0.9978 | recorded P 0.9978 
- css-counter-styles__cssom__cssom-range-setter | 0.9996 -> 0.9999 | recorded P 0.9999 
- css-counter-styles__cssom__cssom-range-setter-invalid | 0.9996 -> 0.9999 | recorded P 0.9999 
- css-lists__change-list-style-type-001 | 0.9947 -> 0.9950 | recorded P 0.995 
- css-lists__counter-list-item-2 | 0.9967 -> 0.9970 | recorded P 0.997 
- css-counter-styles__cssom__cssom-prefix-suffix-setter | 0.9992 -> 0.9995 | recorded P 0.9995 
- css-counter-styles__cssom__cssom-prefix-suffix-setter-invalid | 0.9992 -> 0.9995 | recorded P 0.9995 
- css-lists__change-list-style-type-002 | 0.9994 -> 0.9997 | recorded P 0.9997 
- css-counter-styles__counter-style-at-rule__descriptor-suffix | 0.9703 -> 0.9707 | recorded P 0.9707 
- css-counter-styles__counter-style-at-rule__fallbacks-in-shadow-dom | 0.9967 -> 0.9971 | recorded P 0.9971 
- css-counter-styles__counter-suffix | 0.9948 -> 0.9952 | recorded P 0.9938 
- css-counter-styles__cssom__cssom-name-setter | 0.9993 -> 0.9997 | recorded P 0.9997 
- css-counter-styles__cssom__cssom-name-setter-invalid | 0.9993 -> 0.9997 | recorded P 0.9997 
- css-pseudo__first-letter-exclude-inline-child-marker | 0.9921 -> 0.9925 | recorded P 0.9925 
- css-writing-modes__direction-upright-001 | 0.8299 -> 0.8304 | recorded f 0.8159 
- css-counter-styles__counter-style-at-rule__override-in-shadow-dom | 0.9991 -> 0.9997 | recorded P 0.9997 
- css-lists__counter-list-item | 0.9903 -> 0.9910 | recorded P 0.991 
- css-pseudo__first-letter-skip-marker | 0.9978 -> 0.9986 | recorded P 0.9986 
- css-counter-styles__arabic-indic__css3-counter-styles-101 | 0.9939 -> 0.9950 | recorded P 0.994 
- css-overflow__line-clamp__block-ellipsis-016 | 0.9975 -> 0.9988 | recorded P 0.9972 
- css-counter-styles__armenian__css3-counter-styles-007 | 0.9896 -> 0.9910 | recorded not scored 
- css-writing-modes__baseline-with-orthogonal-flow-001 | 0.9824 -> 0.9838 | recorded P 0.9824 
- css-overflow__line-clamp__block-ellipsis-026 | 0.9926 -> 0.9943 | recorded P 0.9915 
- css-overflow__line-clamp__block-ellipsis-027 | 0.9926 -> 0.9943 | recorded P 0.9915 
- css-overflow__line-clamp__block-ellipsis-022 | 0.9957 -> 0.9975 | recorded P 0.994 
- css-overflow__line-clamp__block-ellipsis-001 | 0.9938 -> 0.9961 | recorded P 0.9916 
- css-overflow__line-clamp__block-ellipsis-031 | 0.9937 -> 0.9961 | recorded P 0.9914 
- css-overflow__line-clamp__discard__discard-multicol-001 | 0.9925 -> 0.9958 | recorded P 0.9902 
- css-overflow__line-clamp__discard__discard-multicol-004 | 0.9925 -> 0.9958 | recorded P 0.9902 
- css-overflow__line-clamp__discard__discard-multicol-002 | 0.9921 -> 0.9958 | recorded P 0.9898 
- css-counter-styles__arabic-indic__css3-counter-styles-102 | 0.9671 -> 0.9709 | recorded not scored 
- css-counter-styles__armenian__css3-counter-styles-008 | 0.9915 -> 0.9959 | recorded not scored 
- css-text-decor__text-decoration-color | 0.9761 -> 0.9846 | recorded P 0.9761 
- css-counter-styles__cjk-heavenly-stem__css3-counter-styles-205 | 0.9566 -> 0.9704 | recorded not scored 
- css-writing-modes__direction-upright-002 | 0.5768 -> 0.5998 | recorded f 0.5768 
- css-counter-styles__cjk-decimal__css3-counter-styles-004 | 0.9382 -> 0.9715 | recorded not scored <<<<
- css-counter-styles__cjk-earthly-branch__css3-counter-styles-202 | 0.9310 -> 0.9707 | recorded not scored <<<<
- css-counter-styles__counter-style-at-rule__disclosure-styles | 0.9094 -> 0.9847 | recorded P 0.9607 <<<<

The run folders k12ref and k13 (Chrome pictures of my own rows) were moved from the tree to <scratch>/ios11. The untracked test section css/ordinary-pages of the tree now holds y2-rows and the pictures of all earlier page sets.
STATUS: COMPLETE
