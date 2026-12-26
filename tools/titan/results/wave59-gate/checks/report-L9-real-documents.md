# Check of lane L9-real-documents, wave 59

Checker scratch: (lost with the restart) check-L9-real-documents
Own pages (14, none of them the builder's): pages/*.html. Chrome drew the reference (web probe), then web harness,
Mac replay (iOS, lane code and base code) and the lab emulator (Android, lane code). Sheets: t_*.png (round 1),
u_*.png (round 2): reference | web | iOS base | iOS lane | Android lane. Counts are pixels more than 48/255 from Chrome.

## Must-fix

1. U11, both natives: loose text after a left and a right float is drawn ABOVE the floats.
   `<div style="overflow:hidden;width:300px"><div style="float:left">..</div><div style="float:right">..</div>Loose text</div>`
   (pages/flo2.html row 3, pages/flo.html row 9 "logo / menu"). Chrome and web: floats on top, text between them.
   Base iOS: floats, then the text. Lane iOS and Android: the text first, the two floats under it. Sheet u_flo2.png, t_flo.png.
   With a `<p>` after the floats the order is right (flo2 row 1).
2. U9, Android only: a chain of colour functions is one matrix product without the clamp between the functions.
   `backdrop-filter: brightness(0.5) contrast(2) hue-rotate(180deg)` over #e74c3c / #16a085 stripes (pages/bac.html row 7):
   Chrome, web, iOS (68,39,64) and (26,66,66); Android (123,26,26) and (26,37,51) = exactly the unclamped product
   (computed). 4000 pixels on Android, 0 on iOS. BackdropRecolour.kt says "Each function clamps its result", which
   holds for its `apply` only, not for the path that drew the picture.
3. U3 + U7, both natives: a row whose cell spans all columns and holds a long sentence makes the cells above it wrap.
   pages/tabA.html table 4 (`One | Two words | Three little words`, then `colspan=3` with a sentence). Chrome and base
   iOS: the three cells on one line (row 27 px high). Lane iOS and Android: "Three little words" breaks, row 47 px,
   first column 100 px wide for "One". Cause by reading: TableFittedColumns.columns takes the one-line widths from
   TableSpanGrid.columnWidths, which gives a spanning cell's excess to the columns in equal shares. Sheet t_tabA.png.
   (With `colspan=2` beside a third cell the natives equal Chrome, u_tab2.png.)
4. U3, iOS only: a table with a cell TableCellExtents cannot measure leaves the page. pages/tabB.html table 4 (a nested
   table in a cell): lane iOS draws the outer table wider than the body and "outer right" is cut to "outer rig";
   Android wraps and fits; base iOS showed all text. The comment in TableCellExtents.swift ("gives nil, and its table
   keeps the layout it had") is false: TableSpanGrid.of now returns a grid for it, TableColumnPlan.solved returns nil,
   and the table goes on shared tracks with one-line widths. By the list `replaced`, the same holds for a cell with an
   img, input, button or select (not drawn by me).
5. U2: `text-indent` of the body is copied onto every piece of loose text and every block.
   pages/ind.html, pages/bod.html. Chrome indents the first line of the first loose text only (CSS 2.1 16.1).
   Web and Android now also indent the loose text after a `<div>` (was right before); and in bod.html the pieces
   behind a styled span. On iOS every line of every paragraph of the page moves by the indent (x 46 instead of 16),
   because the SwiftUI runtime moves the whole text; before the lane it had no indent at all. The note says "Test page
   tool only, no runtime": the natives were not looked at.

## Holds

- U1: 14 positions of my own (bottom / right alone, three values, percent with px, calc(), -x/-y longhands, negative
  offsets, rtl, a list, the shorthand): web 1200 px, both natives 1360 px, all of it the second layer of a position
  list, which every runtime puts at the first entry (stated in the code, as before). Web and Kotlin golden tests fail
  with the reader switched off.
- U4: spread, inset with offset, inset with spread in a round box, four layers, three layers, flat box, inset under a
  border with two radii: Android 1001 px, iOS 6281 px, of which nearly all is an inline-block that iOS draws full width
  (same in base).
- U5/U6: bold and slanted words beside a span or link are right on both natives (bol.html rows 4 to 7, bol2.html rows
  5 to 7); tests fail with the fix off (node, Kotlin).
- U10: drop-shadow(0 0 10px) equals box-shadow(0 0 20px) in Chrome (max difference 6/255 over the lower half), on iOS
  (8) and Android (8); base iOS 39 and 3547 pixels. filter-effects-1: the third length is the standard deviation.
  Partial sepia, grayscale, invert, blur + sepia on translucent boxes: iOS 160 px in all (base 272).
- U11 otherwise: 10 + 7 rows of floats, three floats, clear, rtl: both natives equal each other and are far nearer to
  Chrome than base.
- Corpus: iOS replay of all 1435 documents with the final code: 8 pictures change, none by more than a few levels
  (gradients, buttons). Android: 31 carriers (the lane's and my own census of tables, row styles and mixed floats)
  byte-identical to wave58-final.

## Not checked
- U8 on a device (rule of the wave). Tool test passes (2), the patch applies.
- Swift tests with the fix off (the builder's run only). Kotlin: U4 was not mutated by me.