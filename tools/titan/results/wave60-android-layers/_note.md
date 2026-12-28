TREE: <scratch>/w60/trees/android
Branch wave60/android on campaign/wave60 (d4506a27e). What Android needed for documents with one entry per background layer.

Numbers "a -> b" are pixels that differ from Chrome in that row of the page (letters of another font always leave some).

## U46-layer-places
Cause: ColorExtractor.extractBackgroundPosition read the first entry of the list and moved every layer by it. Size, repeat, origin
and attachment were already read per layer (ColorConfig.backgroundSizes, backgroundRepeats, BackgroundOriginBoxes).
Now ColorConfig.backgroundPositions / positionAt(index). A shorter list starts again (css-backgrounds-3 §2.1), an entry that cannot be read
is 0% 0%, a later background-position-x or -y holds for all layers: the rules of the iPhone's U53.
Mask layers use the same reading, so mask-position lists are right too. Found there: MaskLayers read a percentage of mask-position as 0; repaired.
PseudoBackground writes a list with one entry; unchanged.
Seen: v8-probe row 3 stays 0 with the new document; blend rows v7-paint 23 and v8-probe 0 1400 -> 0; v7-paint 14 93 -> 21, 15 66 -> 2;
own page x9-layers rows 15 to 18, 20, 21: 0 to 14; row 19 (528) and 22 (171) are edges of small pictures. y1-layers 16 (longhand after the list) 0, 17 (mask) 800 -> 0.

## U47-layer-boxes
1. One image with padding-box or content-box in a box that does not clip its overflow: ColorApplier cuts each layer by itself, as it did for
   layers with different boxes; the border drawn afterwards stays whole. Boxes that clip their overflow keep their old way.
2. `background-clip: text, border-box`: LayerClips matches the list to the layers. A text layer is drawn by the letters and holds its place
   as `none`; the boxes stay. The colour lies in the box of the last layer. Nothing is drawn as a box only when all layers are text.
Seen: x7-back 4 206 -> 0, 5 690 -> 0; x9-layers 31 box and letters; x9-layers 23 cut at the padding box (what is left are the dashes of the border);
y1-layers 0 to 7 (child that hangs out, words, double border with radius, tiles, opacity, colour below, blend).

## U48-gradient-words
LetterGradient (twin of LetterGradient.swift): `background-clip: text` on a span or b in a sentence. Every letter takes the colour the gradient
has at its middle, over nested words and over a line break; a gradient from top to bottom is drawn whole. A member's own ink covers it.
A solid background colour in the letters, and -webkit-text-fill-color of a member, are read too.
Seen: x9-layers 29, 30; y1-layers 8 to 13 and 18.

## Left out
- Radial gradients and pictures inside words of a line draw nothing (y1-layers row 14), as before and as on the iPhone; the loss is logged.
- A block with gradient words: the gradient always runs from corner to corner, whatever its angle and stops (ComponentRenderer.clipTextBrush), as before.
- A block with a plain colour and `background-clip: text` draws no letters (logged), as before. The iPhone fills them.
- x7-back rows 9 and 10 (a lone span with gradient words): same look, the colour goes in steps of a letter now (149 -> 153, 86 -> 92).
- A top to bottom gradient in words of a paragraph with several lines is spread over all lines of the paragraph.
- mask-clip and mask-size lists: the document has one entry.

## Proof
Documents: docs8 (as android10/docs, with the two pages of check7 and own9 the converter wrote again). App: k3.apk, whose main sources are those of the last commit.
Pictures in <scratch>/w60/android-layers, the last ones before the device run: g/cap gallery (62), ck/cap checker's pages (37), p/cap the 30 pages and
extra pages (90), c7/cap pages of the ninth check (8), sm/cap (5), full/cap all 1435; f3/cap and y2/cap the pages of the layers. Base: the captures of round ten.
- Own page x9-layers (32 rows) and y1-layers (19 rows, written for this round, source in android-layers/src): all right except y1 row 14 (radial,
  left out). Looked at beside Chrome: all of y1, x9 rows 16 to 23 and 27 to 31; x9 rows 0 to 15 and 24 to 26 by their numbers (0 to 66). x9-layers has no earlier capture with the same crop; before-pictures are ios10/as1.png, as2.png.
- Gallery, pages, extra pages, ninth check: 3 pictures changed (v7-paint, v8-probe, x7-back), 6 rows better; x7-back 9 and 10 by 4 and 6 pixels (see Left out).
- All 1435 against base-droid/cap: exactly the 12 expected names, discard-multicol-003 not among them. Against round ten: 0 pictures changed, so its scores
  hold: none fell from above 0.95 to below. The Mac slept for some hours inside the run (batch 7); that batch has 0 changes too.
  Census: no scored document has a list of places; 12 (background-attachment-local) have an image with padding-box, 1 (text-decoration-color) a fill colour; none moved.
- Fixtures that may move (none has a baseline picture): background-clip Clip_Text, audit-phase12 Audit_Multi4Layers and Audit_ClipTextGradient,
  mask-position MaskPosition_Pcts, pairs-01 PW_Background_Color_02, _Effects_01, _Lists_03, pairs-03 PW_Effects_Images_01, _Lists_01, _Lists_02.
- Tests: BackgroundLayersTest, LayerClipsTest, LetterGradientTest, 7 tests on real rows (LayerRows), each seen failing with its rule removed. No old test changed.
  Runtime and app with --rerun-tasks: 5179 tests, 0 failed. The first two commits alone build and pass the colour tests. Citations 15 of 15.
STATUS: COMPLETE
