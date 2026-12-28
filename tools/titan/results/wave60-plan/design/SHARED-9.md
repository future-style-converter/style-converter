# Round eight: the rules of the property samples

Written by the Compose lane; the names are the same on SwiftUI. Each rule holds for every document. The files are
in `runtimes/compose/src/main/java/com/styleconverter/runtime/`; the tests with the rows are `page/Sample*Test.kt`.

## Rows, boxes, order
- **FlexFlowContainer.box**: a flex row with a width in px is solved like any other (css-flexbox-1 §9.7); it no longer goes to the older path. Two forms still do: an item with a negative margin, an item with `calc-size()`. **FlexFlowItem**: `padding-inline-start` … count in the size of an item like the physical names.
- **AbsoluteLayer.split / AbsoluteMount.level**: `z-index` is the paint order among the absolute children of one box. A box with `will-change: transform`, a transform or `contain: paint` holds its absolute children too; without absolute children it keeps its own path (or the split never ends).
- **GridColumnFlow**: `grid-auto-flow: column` is the row placement with the axes exchanged, over the written rows.
- **SizeContainment.intrinsic / skips**: `contain-intrinsic-*` is the content size of a contained box; `content-visibility: hidden` neither measures nor paints the content.
- **OverflowConfig.clipOutsetPx**: `overflow-clip-margin` widens the clip by px, only when both axes are `clip`.
- **EmptyCellsHide**: `empty-cells: hide` (inherits) takes ground and border colours from a cell without text and children, only with separated borders.

## Lists
- **ListMarkerOwnStyle**: the marker inherits font, line height and colour from its `li`, not from the list.
- **InsideSymbolMarker**: a disc, circle or square `inside` is a `text-indent` of the symbol's advance plus the symbol painted at the start of the content box. Numbers stay joined to the text.
- **ListMarkerPicture**: `list-style-image`: the picture in its natural size, on the baseline of the first line; one higher than the ascent pushes the text down by height minus baseline; 7px between it and the item.

## Borders, backgrounds, masks
- **MixedBorderMitre**: a corner is cut on the diagonal only where two sides differ in style AND one of them is dotted. Cutting every corner leaves hairlines, and dashed sides must not be cut.
- **BorderImageTiles**: the slice is first scaled to the thickness of the edge; `round` = nearest whole number of tiles, `space` = whole tiles with equal room before, between and after, `repeat` = one tile in the middle.
- **GridGapRules**: one rule in the middle of every gap of a grid, along the whole grid; an item that spans the gap cuts it; `intersection` cuts at every crossing gap. A dashed rule has the rhythm of a dashed border side.
- **MaskLayers**: a gradient mask is a stack of background layers (size, position, repeat, origin, clip, composite) kept with source-in on the border box. The older painter then gets no mask.
- **ColorApplier.blended**: `background-blend-mode` holds for `url()` layers as well: a saved layer with that mode.
- **ObjectViewBox**: `object-view-box: inset()` cuts the picture, and the cut part is the picture from then on (natural size and ratio too). `image-rendering: pixelated` is no filtering.

## Words
- **LegacyNames** (when the document is read): `word-wrap` -> `overflow-wrap`, `page-break-inside` -> `break-inside`, `line-break: anywhere` -> break-all plus overflow-wrap anywhere.
- **LastLineAlign**: `text-align-last` for the last line and lines before a forced break; `text-justify: inter-character` shares the room of a line among its letters (not after the last one).
- **UnderlineOffset.underPx**: `text-underline-position: under` = rounded descent plus the declared offset below the baseline.
- **EmphasisMark.shapes**: dots, circles and triangles are drawn: middle 1.11em over the baseline, or 0.435em under it; radius 0.06em (dot), 0.0975em (circle).

## Motion, shapes, columns
- **MotionPath**: `path()` counts from the box's own place (Chrome), a ray from its containing block; the anchor (`offset-anchor`, else `transform-origin`) lies on the path; `auto` turns with the path.
- **FloatShape**: `shape-outside` as one stretch per css px of height. Only LINES follow it (FloatBand.lineRoom); boxes, other floats and `clear` go by the margin box. circle, ellipse, inset, polygon, linear gradient with `shape-image-threshold`; `shape-margin` grows the shape; nothing outside the margin box counts.
- **MulticolLinesDown.flow / Room**: columns of a known height: `column-fill: auto` fills one after the other, what is over goes into more columns beside, or with `column-height` (wrap) into the next row under `row-gap` (`normal` = 1em). Forced breaks cut; `orphans` and `widows` as declared.
- **StyledControl**: a check box or radio button with `appearance: none` is still `box-sizing: border-box`.

## Added at 20:22 (android lane)
- Text box (`TextBoxTrim`): `text-box-trim` with `text-box-edge` moves the box edges to the cap height and the baseline (css-inline-3); bundled Inter: cap 0.727 em. Read the longhands the wire has, trim both sides from the line box.
- Features: the wire writes `FontFeatureSettings` as `{"type":"features","features":[{tag,value}]}`. Read that form. A member of a line keeps its own features: `font-variant-position/numeric/ligatures`, `font-feature-settings` and small caps go on the run of the member, not on the paragraph.
- Synthesis: `font-synthesis-weight | -style: none` draws no made-up weight or slant; `font-synthesis-small-caps: none` leaves the letters small. Inter has real bold, no italic in the bundle.
- `font-variation-settings: "wght" N` is read as `font-weight: N` when the face has no axes (`LegacyNames`); other axes are ignored.
- `font-variant-emoji`: text or emoji form of the glyph (android: locale script Zsym/Zsye; iPhone: append U+FE0E/U+FE0F to a code point that has both).
- `unicode-bidi: bidi-override | isolate-override` on a member: put U+202E (rtl) or U+202D (ltr) before its text and U+202C behind; the pieces of a line are ordered by level (`MemberBidi.levels`), so three words in one rtl override run from the right.
- `baseline-source: first` on an inline block: its first line stands on the line's baseline (`LinePieces.standsOnFirstLine`); default for an inline block is the last.
- Ruby as written (`<ruby>text<rt>..`, no `display`): bases are the bare texts between the `rt` (`RubyPairs.written`). `ruby-align: start` puts the reading at the start of the base, `ruby-position: under` below it. Among words of a line it is one box that no line breaks. Letters are not spread (space-around) on either phone.
- `mask-position-x` / `-y` longhands do nothing in Chrome; ignore them. A gradient stop with px and percent both on the wire: the px value counts, over the length of the gradient line.
- `color-scheme: dark` is inherited; bare controls (input, button, check box) draw dark: field and button ground #3B3B3B, border #858585, white text (`DarkControls`).
- `field-sizing: content` drops the browser's default width of an input. A range, progress or meter with a `width` is drawn in that width.
- A float with a negative side margin takes that much less room beside it (CSS 2.1 9.5.1).
- `-webkit-line-clamp` with `-webkit-box-orient: vertical`: the marker stands behind any letter of the last line; `line-clamp` hides back to a soft wrap opportunity as before.
- `text-autospace: normal | auto`: 1/8 em between a Han or kana letter and a letter or digit beside it; without a declaration none. `text-spacing-trim: space-all`: features chws and vchw off.

## Added at 20:38 (android lane)
- `background-attachment: fixed` (`FixedBackground`): the image is placed in the page's canvas without its frame, the box is a window on it; inside a transformed box it counts as `scroll`. Origin of the area = canvas corner + frame - the box's corner.
- Text beside blocks in columns (`ColumnTextAmongBlocks`, a step on the composed tree): bare text becomes an anonymous block, so it runs down the columns; a `column-span: all` child ends one row of columns and begins the next, each row a block with the Column* declarations of its own.
- `text-combine-upright: all` (`CombinedUpright`): the member is a box of the vertical line, 1em long, horizontal inside, pressed together (scaleX) when its letters are wider than 1em; ideographs around it stand upright.
- A ruby among words is one box of the line (`RubyPairs.isWritten` in `LinePieces.flatten`); `ruby` is an inline tag.
- Bare check box or radio (`appearance: none`): border-box, and it keeps the sheet's margins 3 3 3 4 (radio 5).
- `initial-letter`: the reader writes a float of 54px for a line of 54.8px; do not cut the letter to that height (`ComposedLinePitch.uncut`, one px of tolerance), else it stands 11px too low.
- A mask of two layers with `mask-composite: exclude`: join the layers first, then cut the content with the result (content must not be drawn inside the open layer).

## Added at 20:58 (android lane), all seen right on the phone
- Columns of a known height: `MulticolLinesDown` runs BEFORE the older passes when a rule about breaks is said (`break-before/after`, `break-inside: avoid`, `orphans`/`widows` other than 2) or the columns come in rows (`column-height` with wrap): `Flow.decides`. The older passes read none of these.
- A sentence with `<br>` directly in the container of columns is one paragraph: it becomes one anonymous block (`ColumnTextAmongBlocks`), else each line was a box and they read across.
- Ruby: kana or ideographs of a reading narrower than its base are placed one by one with equal room around each (`ruby-align: space-around`, the initial value): `RubyPairs.letters`, `RubyPairs.places`. Not for Latin words, not with `start`.

## From the iPhone builder

- UAItemMargins (HTML §15.3, css-flexbox-1 §3): a flex or grid item with a tag of the browser's margin table (`p`, `h1`-`h6`, `ul`, `ol`, `dl`, `blockquote`, `pre`, `figure`) has that margin above and below, in em of its OWN font size, on each edge it does not declare; a list inside a list has none. Margins of items never collapse, so they stand beside the `gap`. Items out of flow and vertical writing are left out. Written into the tree once, after em lengths are resolved (page t6-p: "one", "two", an empty `<p>`, "three" = 14 + 20 + 14 + 10 + 20 + 10 + 28 + 10 + 20).
- Last word (text-045): with `hyphens: auto` the LAST word of the text is not cut to fill a line; it goes to the next line whole and is cut only if it is wider than that line (checked in Chrome with nine samples; a word before a `<br>` or before more text is cut as usual).
- **Last word, second half**: only where the word fits a line of its own. "1 example" in a box of 5ch stays "1 ex-/ample" (css-text/hyphens/hyphens-auto-last-word-001 is a scored document).
- **MarkerLetters**: number and dot of an item have the size and the family of the ITEM; the room behind a number is the space of that font (Arial 24px: 6.7px, not 4). Page p8-marks.
- **Cloned boxes** (`box-decoration-break: clone`): every line of an inline box has its own border, corners and padding on both sides; the lines it goes on in start that much later.
- **NoPairKerning**: `font-kerning: none`: Arial's kerning is in the old table, which the feature switch does not reach. The pair's kerning is measured and put back as room between the two letters.
- **MathDepthSize**: `font-size: math`: parent size times 0.71 for each level the depth is deeper.
- **Cell text in the middle**: a `td`/`th` with a height of its own and one text: the text stands in the middle (sheet of the browser: `vertical-align: inherit` from `middle`).
- **Fixed background**: a `fixed` layer is placed in the window, except inside a transformed box, where it is an ordinary one.
- **Written ruby**: not in vertical writing (css-writing-modes/direction-upright-002 got worse with it).
- **column-span: all** with bare text among the blocks: text becomes blocks of its own; the spanning box cuts the columns in rows.
- **Clipped text**: the gradient of `background-clip: text` is mixed in sRGB and runs in its declared direction.
- **Bars and fields with a width in per cent**: the control takes the width its box got.

- **A wrapping row inside a row** (page p12-pills): asked for its ideal width, a `flex-wrap: wrap` box answers with all its items on one line (css-flexbox-1 §9.9.1). On the iPhone three labels beside a title stood as a column; check Android with the same page.
- **Empty cells**: done on the iPhone as "Found by the check" says (space, tab, LF, FF, CR only). The blending of the lowest layer was right there already (page p9-check, eight boxes against Chrome).
- **Converter, both phones**: `background: url(a) 10px 10px, linear-gradient(...)` writes ONE entry of BackgroundPosition; the second layer has the initial place in CSS but repeats the first one's 10px on the wire. Not repaired in a runtime.

## Found by the check

- `background-blend-mode` (ColorApplier.blended): the LOWEST layer must not be joined to the page behind the box by that mode. The layers of one box blend among themselves and with its own background colour only, as one isolated group (compositing-1 §3.2); the group then goes onto the page as usual. Seen on Android: `background: url(icon.png) no-repeat 10px 10px/40px 40px, linear-gradient(#09c,#063); background-blend-mode: overlay` on a white page draws nothing at all (before the round: the gradient). Any mode other than multiply or darken whitens a box without a background colour on a white page.
- iPhone: when you save a layer with the mode, open one plain layer for the whole background first (colour and all images) and blend inside it; a box whose lowest image has a mode and which has no background colour is the test.
- `empty-cells: hide` (EmptyCellsHide): a cell whose text is `&nbsp;` is NOT empty (CSS 2.1 §17.6.1.1: only white space that collapses away counts as nothing; U+00A0 does not collapse). Chrome paints `<td>&nbsp;</td>`; Android hides it since this round, because `isNullOrBlank` takes U+00A0 for a space.
- iPhone: `allSatisfy(\.isWhitespace)` in EmptyCellsHide.swift has the same hole; test for space, tab, line feed, form feed and carriage return only.

## Added at 23:30 (android lane, round nine), all seen right on the phone unless marked

- **ColorApplier.blends**: when any layer has a blend mode other than normal, colour and images of the box are painted into ONE isolated layer; inside it each layer takes its own mode; the group goes onto the page with source-over.
- **Bare fields** (`appearance: none`, also with `font: inherit`): a text field keeps the browser's default width (its `size`, 20 letters) and one line of height, a `textarea` its cols/rows, a `select` its widest option (no arrow). Only the look goes, never the size. `StyledControl.bareNeedsBox`.
- **NativeFrame.needsBox**: a plain `button` with children (b, i, span, img) is drawn as a box with those children, not as the picture of a button with its text. The same for a control with `field-sizing: content`: input and textarea are as wide as their text, a select as the option it shows.
- **BoxLine.hasOwnLetters**: controls in a row stand on the line of the PAGE's letters. When the block has a `font-size` other than 16px or a `line-height`, the pack of native controls (lines of 16px letters) gives way to the line layout. Baselines: field, button 6px over the bottom, select 5.
- **StackingContext.isRoot**: positioned with `z-index`, `opacity` < 1, `transform`, `filter`, `mix-blend-mode`, `isolation: isolate`, `will-change`, ... In such a host an absolute child with a negative `z-index` is mounted in the host: over its ground, under its words. In any other host it goes under the ancestor as before.
- **ItemPaintOrder**: `z-index` counts for flex and grid items without `position`. When the item sits in a cell view of its own, the CELL needs the number.
- **TableLeastWidths.anywhere**: in an auto table `word-break: break-all | break-word`, `overflow-wrap: anywhere` and `line-break: anywhere` make the least width of a column one letter (`overflow-wrap: break-word` does not). All inherit from the table.
- **BorderImageGradient**: `border-image: linear-gradient(...)`: the source is CSS text on the wire. Parse it into the runtime's own gradient and paint it into a picture of the border image area, one px each, then slice. Corners (`to top right`) use the box's proportions.
- **ColumnGrounds.onCells**: `<col>`/`<colgroup>` with a `background-color`: the colour goes to the cells of that column (counting colspan and rowspan) unless cell, row or row group has a ground; the col itself paints nothing and takes no column.
- **ColumnTextAmongBlocks**: a `column-span: all` heading beside paragraphs WITHOUT bare text is cut into rows of columns too. A row that is one plain paragraph has the columns inside the paragraph, so its lines are shared out.
- **MulticolLinesDown.decides** is true for every text in columns of a known height: lines are never cut in two, and `column-fill: balance` shares them out also when the height is given (7 lines in 2 columns of 108px: 4 and 3).
- **LastLineAlign**: the lines before a `<br>` are last lines too; works with bold words and links in the text; `text-align-last: justify` fills one line alone and does not need `text-align: justify`. The text must be as wide as its block then.
- **MemberEmphasis**: `text-emphasis` on an `em` in a sentence: marks over the letters of that member only. The first line grows at the top by floor(0.38 x size - (line - 1.15 x size) / 2), not below 0 (measured in Chrome, 13 to 24px, within 1px).
- **font-synthesis-weight: none** with the monospace family: ask for weight 400; the platform thickens it on its own otherwise.
- **FloatFlowItems.isWordsOnly**: with `shape-outside` words may enter the float's box; words without a ground stand OVER the float.
- **text-box** shorthand: the converter has it now (`text-box: trim-both cap alphabetic` = the two longhands); nothing to do in the runtime.

- **MulticolLinesDown, orphans before widows** (measured in Chrome, 48 cases): a paragraph is cut after its second line at the earliest; `widows` is only reached by taking lines along while `orphans` stay in the column before; otherwise it is given up. Three lines in two columns: 2 and 1. Five in three: 2, 2, 1. Seven in three: 3, 2, 2. [1 line, 3 lines] in two: 1+2 and 1.
- **decides** needs WORDS in every box of the flow: empty boxes and floats of a known size stay with the older passes (CSS2/floats-clear-multicol-* are scored).
- **UAItemMargins** also for the children of a box with `column-count` or `column-width`.
- **Layers with their own area** (`background-clip: padding-box, border-box`): each image is cut at its own box, the colour at that of the LAST layer. This is the usual gradient frame: `border: 4px solid transparent; background: linear-gradient(#fff,#fff) padding-box, linear-gradient(90deg,red,gold) border-box`.
- **AbsoluteLayer, baselines**: an absolute child (a hint, a badge) gives the box no baseline: a row of tags stood 6px apart in height because one has a hidden hint.
- **vertical-align: top** on inline blocks of a row with letters of its own: the line layout places them, not the pack of atoms.
- **TableSharedColumns**: words in a cell with a declared width AND height go on the tracks too, there they stand in the middle.
- **Bars in a dark page**: the track of a range and a progress is #3B3B3B with an edge of #858585 (a button is #6B6B6B); a range with its look paints no `background-color`, though the document has the one of the sheet: it was a light plate on every coloured ground.

- **Generated boxes keep `z-index`** (PseudoGeneratedBox dropped it): `a::before { z-index: -1; background: #06c }` is the ground of a button and lies under its label. A generated box with a negative level stays with its host also when the host is no stacking context (the bar behind highlighted words): under the words, over the ground of the host.
- **BorderImageInstead** (css-backgrounds-3 §5): where the image is sure to be drawn (a gradient, or a `data:` picture in png, jpeg, gif, webp) the four sides get a clear colour in the tree; the widths stay. The black frame under the clear corners goes. A picture from a file keeps the sides: it may be missing, and then they are drawn.

## Page view, after the check

- **Picture cache** (`images/PictureCache.kt`): decoded pictures up to an eighth of the app's memory, at most 64 MB (width x height x 4, plus the text of a `data:` key); the least recently used goes first; the newest one stays however large. A view on screen holds its own picture. A miss is remembered with the file's date (0 = no file) and tried again when that changed, and logged once. The whole `data:` text must not be read again at each lookup: a JVM string keeps its hash; in Swift use a key that is made once per box (for example the component's id or a digest made when the document is parsed), not the string.
- **parse** outside composition / the view's body, off the main thread, with the error caught. README lists the errors (no JSON or a field of the wrong type; a missing or unknown `irVersion`; an unknown key at the top, in a box, in `meta.attrs`), how to add the library, that picture paths lie under the images folder exactly as the document writes them, and how the document and its folders are made.
- **Fixed background** (`PageWindow`): the area is the visible window (page width x viewport height), not the sheet. Keep the box's corner ON THE SHEET (it does not change while scrolling, so nothing is written per frame) and read the scroll offset only while painting: area origin = (0, scrolled) - corner. In `Host` mode nobody tells the offset: the window is the first `viewportHeight` of the page, as for `position: fixed`.
- **A page that gets its files back** is built again but keeps its scroll place; only a NEW document starts at the top.
- **An empty document** is an empty page of the screen's height (test in StylePageInAppsTest).
- **alt**: content description = `meta.attrs.alt`, else the box's own text, trimmed; empty or missing = nothing is said. The reader does not write `alt` for an `<img>` that has a `src` yet.

### The same on the iPhone (ios lane, 23:35)

- **Picture cache** (`PictureCache.swift`): 64 MB, least recently used goes first, the newest one stays. The key is the string, but only its length and about 100 of its bytes are hashed, and comparing it with itself is free (the document hands out the same string); it is trimmed only when it begins or ends with a space. A miss keeps the file's date, as on Android. `background-image: url(data:…)` has the same cache.
- **UnevenLines** counts from the page's own coordinate space (`StylePageSpace`), and the label is compared by number: SwiftUI asks a `GeometryReader` again at every scroll step, so an unchanged answer alone is not enough.
- **Fixed background**: in page mode the space is the scroller's (`StylePageSpace.window`), in host mode the sheet's corner.
- New document: top (`.id(serial)`); files that came back: scroll place kept. `page.no-height` in the log for page mode without a height (Android throws). `StylePageDocument` is `Sendable`. `alt`, else the box's own text.
- **Negative z-index** (`StackingContext`): a box that is a stacking context (position with a z-index, fixed, sticky, isolation, transform, opacity, filter, mask, clip-path, `will-change`) paints its negative children above its OWN ground and below its content. Then an `lh` in a mask must count from the box itself (css-images/conic-gradient-line-height-relative-units-003 and -004: the red box was hidden before for the wrong reason).
- **Columns**: a container of columns keeps the margin of its first child inside (css-multicol-1 §2: a block formatting context). `<div class=columns><ul>`: the list is cut between items and lines, the marks stand before the column. A `column-span: all` child among ordinary paragraphs cuts the columns into rows, as with bare text.
- **Wrapping rows**: a text is measured in whole device px rounded up, so a line of n texts is up to n/2 px longer than in Chrome: that much is given before a line breaks.
- **Generated boxes**: `place-items | place-content | place-self`, `align-content`, `justify-items`, `justify-self` are read; the text of a generated grid is an item of it (`GridTextItem`), so the number in the hole of a ring is centred.
- **Whole cards in columns** (`break-inside: avoid`): the margin at the top of a further column is cut off (css-break-3 §5.2), so its first card stands as high as the first of the first column.
- **Spanning heading in a box with a height**: the columns around it are balanced anyway; only `column-fill: auto`, a greatest height or `column-height` keeps the older path.
- **Negative side margins**: in a flex row a negative right margin counts once; on a line of pictures `margin-left: -10px` takes 10 px of the line away (overlapped faces).
- `image-rendering: pixelated` on a background picture; `::marker { font-size }`.

## Round ten (android)

All seen beside Chrome on the phone (pages of the ninth check and two pages drawn for their faults).

- **Generated ground beside a heading and words** (U40, PositionedPseudo.besideRuns): `<aside><h4>…</h4>words</aside>` with `aside::before { position: absolute; inset: 0; z-index: -1; background }`. The host has runs with a block among them, so it is not one line and the box used to be dropped. It is a child outside the runs, on the finished box, under the words.
- **… hidden when a ground lies over it** (U40, PseudoUnderGround): walk down the tree with the nearest opaque ground. It ends at a stacking context (its own ground lies UNDER its negative layers); a flex or grid item with a `z-index` is one; the ground of the body belongs to the page and does not count; an absolute, floating or shifted box may stand outside and ends it too. The box is dropped only when it lies inside that ground as a whole: insets no further out than the paddings on the way, no margin, transform, shadow or outline, a size of at most 100% (a px height of at most 16). A half transparent ground hides nothing.
- **A picture as a flex item with side margins** (U41): the width of the item in the line is the margin box; 100% of it must not get the margins added again (36px avatar with `margin-right: -8px`, or 10px: it became an oval).
- **Button content** (U42, ButtonContent; HTML standard, "Button layout"): whatever is in a `button` (words over several lines, `<b>`, an icon) is centred in the height that the row, `height` or `min-height` gives. Not with `display: flex | grid`: there it is an ordinary item; bare text in a flex button without `justify-content` stands at the START of the row, `text-align: center` of the sheet does not reach it.
- Where the letters stand, `line-height: normal` (measured in Chrome, 11 to 20px, four heights, exact): line = round(0.905 s) + round(0.212 s) + round(0.033 s), baseline = (height - line) / 2 + round(0.905 s). Centring our line of 1.2 em is up to 1px off.
- **Button width** (U42): a button with `display: block | flex | grid | flow-root` and `width: auto` in a BLOCK parent is as wide as its content and stands where its `auto` margins say (none: left; both: middle; left only: right). Nothing stands beside it. In a flex row or column or a grid the parent decides, as for any item. The same for `input type=button | submit | reset`.
- **Floats beside a widened block** (U43): a block child WITHOUT a width and with negative side margins (the figure that runs to the edges) must not turn off the float layout of its parent. One with a width of its own still does on Android.
- **Negative side margins in a flex row** (U44): base size, least size and the size of an inline flex box all count the margin box: `margin-right: -6px` takes 6px off, once.
- **List in columns** (U45): as your U45, but as one list per item: `start` = the number of the item, margins and paddings of the list only at its two ends. Not when the container has `continue`, `line-clamp`, `max-lines` or `block-ellipsis`, nor for a list with a ground or border.


## Round ten (iPhone)

Seen beside Chrome on the Mac renderer (pages of the ninth check and 55 rows drawn for their faults).

- **HiddenUnderGround / the negative layer** (U55): a box with `z-index` below zero whose host is no stacking context is dropped when a box between the host and the nearest stacking context has an opaque colour (not the body), and drawn behind the host otherwise. It is drawn behind the box of the host BEFORE the margins of the host are added: behind the margin box it stands too far left by `margin-left`. Its sizes and opposite sides count from the used padding box of the host. The room between two sides holds the border and padding of the box itself, also with `box-sizing: content-box` (`inset: 0; border-left: 4px solid` was 4px too wide).
- **ColumnGrounds** (U56): the rule of `onCells`, and besides: a `<colgroup>` without a ground or border gives way to its `<col>` boxes, its width goes to those without one; when no column says anything they are all left out; when ONE has a width all of them stay, or the others move up. Not in a vertical table (css-writing-modes/direction-upright-002). `<col span>` is not on the wire.
- **ButtonContent** (U57): as your U42. Also: a badge (absolute `::after`) does not keep the label from being centred; `max-width` breaks the label (max-width less border and padding); words in a `<button>` with a width may take several lines, an `<input>` keeps one.
- **Columns in order** (U58): headings, paragraphs, lists, cards and pictures of a known size go down the first column, then the second, at the least height that holds them. Needed: every child is a block in the flow with words, or a picture; no height (but on a picture), break, clear, span or position. The margin under the LAST box counts neither for the balance nor for the height of the container. One paragraph alone is cut like many when nothing limits the height.
- **column-width without column-count** (U59): the number of columns needs the width of the box, so a block with `width: auto` has to know the width of its line first; `column-width: auto` and a box that shrinks to its content are left out.
- **Blocks beside floats** (U60): a block without a width, whatever its `display`, may have negative margins on all four sides: `hr`, a full-width figure, a flex row of `margin: 0 -8px`, a banner pulled up to the border of its card. Up and down margins join as max(above zero) + min(below zero). A box that keeps clear of floats (hr, flex, table) takes its own margin at a side without a float, and the edge of the float at the other. Still refused: one with a width of its own, an inline block, a picture, a control.
