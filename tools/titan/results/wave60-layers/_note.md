TREE: <scratch>/w60/trees/ios
Branch wave60/ios on 9c03872cf; joins campaign/wave60 (da6603936) without a conflict.

U52-layer-lists (converter, web): every layer of a `background` shorthand has its own entry in position, size, repeat and attachment (initial value where it names none). `background-position: a, b` is written whole. The web runtime read the first place only and reads the list now. No new wire shape.
U53-layer-boxes (iPhone): clip box, origin box and place per layer; the colour is cut at the box of the last layer. Replaces "layers with different boxes are cut at the widest".
U54-gradient-words (iPhone): `background-clip: text` on a span or b in a sentence; `-webkit-text-fill-color` of such a member.

MUST BEFORE THE DEVICE RUN (Android): the runtime reads only the first BackgroundPosition entry (ColorExtractor.kt, extractBackgroundPosition). `gradient, url() center/cover` was right there by luck and is WRONG with the new converter: check7/v8-probe row 3, 0 to 3818 unlike pixels. No scored document has it.

Documents: old and new converter over the same 30 scored sections and 200 fixture files: no scored document changes, one fixture (properties/background/audit-phase12, Audit_Multi4Layers; it has no baseline picture). docs8/check7 v7-paint and v8-probe replaced, docs8/own9/x9-layers new; reasons in docs8/corpus/changed-reasons.txt.
Pictures (scratch w60/ios10): own page 32 rows, sheets s1.png, s2.png; Android as1.png, as2.png.
- all 1435 scored documents (a1/cap against ios9/allf/cap): 0 changed.
- 92 pages (n1/cap against ios9/nf/cap): 2 changed, 5 rows, all better, none worse. v7-paint 14, 15, 23; v8-probe 0, 15.
- gallery 62 (g1/cap): 0 changed. Extra pages 167 (e1/cap): 0 changed.
- One run with pages AND gallery together moves 24 pictures by up to 1753 faint pixels: an effect of the grouping, not of the code. Compare with the same list of names as the base.
Tests: Swift 3557, 0 failures. Converter all with --rerun-tasks, conformance all valid. Web 1561. Citations 15 of 15.
Seen failing with the fix removed: all new tests, except the converter test that one-layer shorthands stay as they are (it holds on both sides by design).
Pin changed: BackgroundClipBoxTests, testLayersWithDifferentBoxesAreCutAtTheWidest is testTheColourHasTheBoxOfTheLastLayer now; it held the stop-gap.

Left: a block with gradient words spreads the gradient over the words, Chrome over the box (own page rows 27, 31; was so before). A diagonal or vertical gradient on inline words that contain a hard line break takes one colour per letter. Gradient letters inline: linear gradients only, radial and pictures as before. `local` attachment with different clip boxes uses the colour's box. Several places on the page's own canvas background are not modelled. `mask-clip` lists: first entry only.
Carriers: none.
STATUS: COMPLETE — three units; the Android reading of the place list is open and needed.
