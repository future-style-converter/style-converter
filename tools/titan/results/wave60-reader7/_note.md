TREE: w60/trees/reader (branch wave60/reader, ten commits on campaign/wave60 e62493a8b)

Documents: w60/docs8 (pages, pages5, gallery, corpus, extra, check7, own7), compared with docs7 by script: 2 of 1435 scored documents, 0 of 30 pages, 0 of 24 extra pages, 1 of 62 gallery pages, 4 of the checker's 29 pages. All 1504 documents are valid against the v2 schema. No new wire key.

## edge spaces, mustFix 1
- edge-spaces.mjs walks the whole line now, across every inline boundary (css-text-3 4.1.1): any number of elements, elements in elements, pictures and buttons between them, a space-only span. One space stays; none at a line break, a block edge or beside generated text.
- Tried: 44 rows (p, li, td, h2, button, label, flex items; with and without own rules) and 40 more kinds. All spaces are right on web, and in every row that both phones draw as one line.
- Scored: inherit-computed-001 had two spaces around an empty <em>, now one. Web 0.9953, passes; both phones same picture.

## <picture>, mustFix 9
- picture-place.mjs: a <picture> without a box of its own lends its place to its <img>. It is always the <img>'s src, not the <source> a browser would choose.

## background box words, mustFix 7
- BackgroundExpander writes BackgroundOrigin and BackgroundClip lists, one entry per layer: one word sets both, two set origin then clip (css-backgrounds-3 2.10). `text` sets the clip only.
- The usual gradient border (two layers, padding-box and border-box) is right on web, 12 rows 0.0 %.
- iPhone, one small commit (BackgroundClipExtractor.oneMode): it cut all layers at the box of the first one, so an icon with `content-box` shrank the gradient under it, which was right before. It cuts at the widest box now. No scored document has a list with different boxes, so no scored picture can change. NOT in the iPhone tree yet when it joined this lane (that join holds the first nine commits).
- FOR THE PHONE LANES: a gradient border still draws nothing on either phone, because one box is used for all layers (iPhone) or the box is not used for pictures at all (Android; also a single gradient with `padding-box` paints under the border there). Origin lists are read per layer already. `linear-gradient(...) text` in the shorthand: right on web and now on Android; on the iPhone an inline <b> with it draws nothing, with the longhand too. Page x7-back shows all of it.

## select with an optgroup
- optgroup-options.mjs: grouped options are options of the <select>. Not done: the label of a group in a list box (no place on the wire), and a closed select is about 15 px narrower than Chrome's when the grouped option is the widest.

## body text (found with the lines above)
- A picture among loose words, a <br> between them, and <font>, <del>, <ins>, <big>, <tt>, <strike>, <acronym> stand on their line. Before, every element and word had a line of its own.
- Scored: baseline-with-orthogonal-flow-001, `aaa` stands beside its boxes as in Chrome. Web 0.985 -> 1, iPhone 0.9824 -> 0.9838, Android 0.9817 -> 0.9903. On both phones `ccc` stands about 28 px too far right.
- Pin changed: body-runs U3 (a loose <img> beside words is a run now, a floated one is not; same for <br>).

## gallery-30-with
- Two NUL bytes became « and ». The shared copy in w60/gallery/pages has the same fix. 0.0 % on web against a fresh picture.

## Seen on the phones, not reader faults, for the native lanes (pictures in w60/reader7-pages/pictures)
- A <button> with elements in its text loses those words on both phones.
- Android: a line with a <big>, or with a <font> that holds two words, breaks at every element. The old documents did the same.
- Both phones: a line with an empty absolutely placed element (row 13 of x7-more) breaks; a multi-row <select> is drawn closed and empty; the ground of a space-only span is not painted.

## Left out
- Ground and underline under an edge space end one space early on all platforms: the space would have to go inside the element, and that needs proof on both phones.
- <q>x </q>y loses the space inside the quotes.
- Quirks pages: the margin of a heading at the top of the page stays (22 px too low).
- background with var() still goes to background-image as it is.

## Checks
- Web: 30 pages 0.0 %; 24 extra pages as before (0.0 to 0.9 %); gallery 53 of 62 at 0.0 %, the rest as before; checker's pages 0.0 to 2.1 %. None worse.
- Swift: BackgroundClipBoxTests and BackgroundClipInheritanceTests, 7 pass; the full Swift suite was not run.
- Both phones: the 2 scored tests and 8 pages drawn; the 1435 were not drawn on phones (2 documents differ, the one runtime change cannot reach a scored document).
- Converter tests 683, all pass (--rerun-tasks). Tooling 3638: 3587 pass, 0 fail, 51 skipped as before. Web 380 pass. Schema conformance and citations pass. With the old edge-spaces.mjs 7 of its 11 tests fail, with the old body-runs.mjs 3 of 12.

STATUS: COMPLETE
