TREE: <scratch>/w60/trees/android

# Android lane, round four: hard cases, text beside floats

## U7-hard-cases (0a6dc3751) — the mustFix entries of check3-reader-android.json
"Hangs" were crashes the harness waited for. All 20 stress documents (ka-*, cv-*) draw.
- `GridRenderer.columnsFor`: `grid-column: 2 / span 2` in two columns makes a third one (css-grid-1 8.5); where no column can be added the item ends at the last one.
- `FlexFlowItem`: `calc(100% - 500px)` is never less than 0. That was ka-intrinsic.
- `AbsoluteMount.shareOfMost`: a picture of 99999px in an absolute box keeps its `max-width: 100%`.
- `KnownWidth.tableSide / standsAt`: a table without a width obeys auto side margins.
- `FlexAutoMargins.ends(rtl)`, `KnownWidth.autoSide(rtl)`: auto side margins in right-to-left lines.
- `ComputedLengths`: `cqw` in a container of a known width; a block in such an item fills it.
Tests: page/PageStressTest + StressRows (each seen red without its rule).
Not a fault of the runtime: a page higher than about 8192px comes out of the lab emulator blank (texture limit), so ka-img is an empty picture there. Cut into its rows it draws.

## S1, S2
Already in the joined code (InertInitialValue / LenientMember, PseudoWithoutBox). No commit, as on iPhone.

## S3 calculator (e4b34eda2)
`layout/FloatBand, FloatFlowPlan (FloatItem, FloatFlowEdges), FloatFlowWalk`: names and results as on iPhone. All 65 vectors pass (layout/FloatFlowVectorsTest).
`layout/BoxLineBand.kt`: `BoxLine.place(boxes, band, ...)` makes one line at a time, each with the room its own height has, and hands the rest to the ordinary `BoxLine.place` once no float is left. So there is ONE line maker, that of sentences with boxes (LINES.md). There is no `FloatTextPieces` on Android.

## S4 host, with S5 drop cap, S6 boxes beside, S7 nested blocks (09a3fc8e0; they share the files)
- `layout/FloatFlowHost.applied`, compose pass in SlotComposer in front of AnonymousLine: a claimed block gets floats | blocks | anonymous blocks `<id>#float<n>#line`, and `IRComponent.flowsAroundFloats` (@Transient, not on the wire).
- `ComponentRenderer.FloatFlow` + `layout/FloatFlowLayout`: a plain Layout that runs the walk ONCE with the real sizes. A child is measured when the walk reaches it, so no size is probed.
- The band reaches a child through a `FloatBandSlot` (matched by component id), written in the parent's measure and read where the child places its lines. When a picture arrives later only the lines beside it are placed again.
- A block beside a float draws its words with `LinesOfPieces(band)`. A plain block with blocks in it becomes a FloatFlowLayout with the parent's band.
Refusals (logged `float-flow:<reason>:<id>`): the iPhone's list plus `columns` (a host inside columns: the column code cuts it; two scored documents had got worse).
Differences from the iPhone: `line` takes every sentence LinePieces can cut; no `unknown-width` refusal, a host in a flex item works; `white-space: nowrap` stands beside the float; `FloatItem.side` (auto side margins).

## S8 a float in the body (7859c99ca)
`layout/RootFloatFlow`, behind RootFloatForest in `page/StylePageRoots`. Same rules as on iPhone. No scored document.

## S9 edges (bd0241573) — 67 small cases of my own beside Chrome, see the commit message
FOR THE IPHONE to check, same shapes: a float that is the first content of an INLINE-BLOCK must stay in it (`leadingFloat`); a heading with a float in it keeps its bold face (the fold gate stood down); `margin: 0 auto` of a block, a table and a picture beside a float; `max-width: 40%` of a float; a box that hugs a float and a `<p>` is as wide as the wider one (Blink adds floats only to a line of the host or a formatting context).

## U8 badges in lines (62052564b)
Words before two badges or controls share their line (`LinePieces.holdsWords`); a one-word badge whose padding is higher than its line is a box of the line (`WordBox.raisesLine`, an estimate where the size of the line is not known). iPhone: same rule in WordBox.swift is open.

## Census test
`DynamicValueResolverTest` "CBB census": two documents added (height in em has pixels since round two). It failed on the joined base too (checked at 3cda0497b); nobody saw it because the corpus was not in the trees. This tree has a copy of wave59-final/per-test-ir now, 0 tests are skipped.

## Pages, pixels unlike Chrome before -> after (documents docs4), heights Chrome / before / after
blog 99079 -> 89883 (1309 / 1364 / 1254) · club 82594 -> 92496 (1172 / 1129 / 1110) · comment 104878 -> 32026 (1150 / 1281 / 1148) · encyclopedia 138540 -> 56278 (1054 / 1263 / 1059)
magazine 207257 -> 125184 (1633 / 1861 / 1714) · news 120789 -> 92771 (1236 / 1351 / 1286) · press release 48794, unchanged (its floats were right) · recipe 113413 -> 52473 (1029 / 1114 / 1016) · basket 192704 -> 33074 (1029 / 1376 / 1031)
The other 21 pages: identical, signup-form 3 pixels. All 30: 2020042 -> 1534970.
Club: the picture is right now (the text stands beside the photo, before it stood below); the number is higher because the part below moved up by 19px while Chrome's menu wraps to a second row in its wider face (Verdana).
What is left of blog, news and magazine is where the lines break: other faces, and Chrome hyphenates the magazine (`hyphens: auto`), Android does not, with or without a float.

## Not done, for the next wave
- A float behind words of its line (`<p>Total <span style="float:right">12.50</span></p>`): refused by the design (`line`), stands on a line of its own. It is common on real pages: worth a rule on both phones.
- Refused by the design: right-to-left hosts, a list item with a marker as host, a list with markers beside a float (stands below it), an absolute child in the host, negative margins, `pre`.
- A host encloses its floats (R6): the text of a following block does not go around a float of the block before it.
- `<input size>` is not read on Android: the field is always 20 letters wide.
- `<img src=a/b.png>` without quotes comes out of the page reader without its `src` (seen in my own test pages; not looked into).
- Text under `line-height: 0` loses the words of its badges, and a block of width 0 the words of a lone badge (ka-lines, sections 14 and 8). The builds before this lane do the same.
- A host of width 0 puts its text below the float, Chrome beside it.
- `fit-content` around a picture of 99999px (ka-img, case fc): the host is 15360px high, before 2635. It is measured without a limit. A constructed case; not repaired.
- first-letter-003 is one pixel wider than in the oldest base: from before this lane, see the note of round three.

## Final proof (code 2f73d64db)
- All 1435 scored documents (docs3) drawn, tree untouched meanwhile. Against the pictures in android/all6 8 differ: block-ellipsis-004/-005/-006, first-letter-003, first-letter-capitalize-supplementary-char, first-line-inherited-with-transition, text-decoration-inset-025, direction-upright-001.
  None is from this lane: all6 was drawn at 04:11, before round three, whose note lists the same 8. Drawn again today with the app from before this lane (base.apk, built 08:31 from round three) and with the final app, the 8 are equal pixel for pixel.
- Census: 4 scored documents are claimed as float hosts, all four pictures equal. The list is pinned in PageFloatsTest.
- 30 pages (docs4), all drawn; the 8 changed ones looked at beside Chrome with the final app.
- 20 stress documents, all drawn; 4 changed against the first unit: ka-lines (10121 -> 4813px high, Chrome 4256; blank before because of the height limit), ka-img (18310 -> 32092, Chrome 21446: further off in height, rows look nearer, only the first rows looked at), ka-rtl (two rows right now), ka-scroll (1714 -> 1726, Chrome 1702: total further off, first box right now).
- ka-lines cut into its 17 sections: 14 change with S9 and U8. Looked at 5 of them (1, 5, 8, 14, 15): words, badges and controls share lines, before each stood on a line of its own.
- Small float cases (80, six sheets) drawn with the app before the last change (S6 test commit removed a rule that did nothing).
- Compose tests 4901 run, 0 failed, 0 skipped. App tests pass. spec-cite 15 of 15.
- 15 rules of the float and badge units taken out one by one: a test turned red for 13; for one the test was added (aFormattingContextIsABox), and the rule about small capitals of a drop cap was removed because nothing depended on it.
STATUS: PARTIAL — the points under "Not done"; the units themselves are complete
