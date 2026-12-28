TREE: <scratch>/w60/trees/android

# Lane android, round nine

Branch wave60/android on campaign/wave60 + wave60/reader (4ebfd2730). Documents docs8. The commits stand in `git log`, U29 to U39.

## Done

| unit | finding | what holds now |
|---|---|---|
| U29-blend-group | pages 3 (regression) | the layers and the colour of one box blend among themselves only; each layer has its own area (gradient frame made with `padding-box, border-box`) |
| U30-no-break-cell | pages 10 (regression) | a cell with a no-break space is not empty |
| U31-bare-controls | pages 2, 8; field-sizing in a line; select, range and progress in a dark page | fields with `appearance: none; font: inherit` keep their size; a button shows its bold words and pictures; no light plate behind a range |
| U32-depth | pages 4; shouldKnow 6; shape-outside | negative z-index over the ground and under the words, also for `::before`; z-index of flex and grid items; words over a float with a shape; a hint laid over a box does not move the box |
| U33-tables | pages 5, 11; words 4px high | break-all and anywhere in an auto table; ground of `<col>`; words in the middle of a high cell |
| U34-gradient-frame | pages 6 | gradient as border image; no black frame under a border picture with clear corners |
| U35-columns | pages 12; shouldKnow 7 | paragraphs around a spanning heading; columns of a given height; three lines are two and one |
| U36-item-margins | t6-p | margins of the sheet for a `<p>` as flex item, grid item and in columns |
| U37-words | verdict 6; font-synthesis | text-align-last at a line break and with bold words, justify on one line; emphasis marks in a sentence; `font-synthesis-weight: none` |
| U38-text-box | verdict 6 | the `text-box` shorthand in the converter (it was dropped); trim on inline-block buttons and two-line paragraphs was only waiting for it |
| U39-page-in-apps | view 2, 3 and all of shouldKnow | cache with a limit in bytes, README, fixed ground in a scroller, scroll place, empty document, alt texts |

The rules for the twin are in SHARED-9.md: "Added at 23:30 (android lane, round nine)" and "Page view, after the check".

## Left out, with the reason

- boxes-125, `overflow-clip-margin` under the border: the box stands 10px further left in the document than in Chrome, and the border would have to be drawn over overflowing content; not safe tonight.
- paint-072, `box-decoration-break: clone` over several lines: needs a padding of its own on every line of the text.
- Dark range and progress stand 4px and 2px off the line of Chrome (v7-ctl row 5), the colours are right.
- `z-index` that leaves its parent (a child with 99 in a parent without a stacking context; v7-z rows 9, 25).
- Negative `margin-right` on inline blocks (v7-z row 5); `margin-left` works.
- A spanning heading in a column box that has a height itself (v7-cols rows 4, 5); the same with an auto height is right.
- `appearance: none` on a range and a progress (v7-ctl row 17).
- `<b><span style="position:relative">`: the span is not bold (v8-probe row 18), as before.
- Emphasis marks make only the first line higher when the words wrap.

Causes in the converter or the reader, not in this runtime:
- a px position in a mask gradient (`#000 24px`) and the size inside the `mask` shorthand are lost (v7-paint rows 26, 28);
- the reader writes no `alt` for an `<img>` with a source that loads;
- `background-position` with a list of two layers (p9-check, 10px), known.
- `<hr>` in r4p-plain: the document names #808080 for its inset border where Chrome draws the pair #9A9A9A over #EEEEEE (other pages have #EEEEEE there). Since docs7; both phones draw the line darker than Chrome.

## Proof (documents docs8, everything drawn with the final code)

- Scored documents, 1435: two pictures changed. `css-writing-modes/baseline-with-orthogonal-flow-001`: the new document (named in docs8/corpus/changed.txt), nearer to Chrome. `css-writing-modes/direction-upright-002` (U33-tables): the columns of a horizontal table have their grounds now, as in Chrome (pink and purple cells). Its pixel count against Chrome rises by 3 % because the whole table stands elsewhere, as before; the picture is nearer. Base: `android8/full9/cap`, new: `android9/full9/cap`.
- The checker's pages (37): 66 rows better than before the round, none worse; base `android9/b0/cap`, new `android9/c9/cap`.
- Property samples (62): 11 changed, all looked at, none worse; new `android9/g9/cap`.
- The 30 pages and the extra pages (90): one changed, r4p-plain (dotted line under `<abbr>` right, `<hr>` darker), and the code before the round draws the same picture from the same document: it is the document. New `android9/p9/cap`; five small pages `android9/s9/cap` (p9-check: cells 30px high as in Chrome, 26 before).
- Compose tests and those of the test app: 5162, no failure. Converter: 686, no failure. `spec-cite-validate`: 15 of 15.
- Every commit was checked out alone and built with its page, layout, colour and column tests: all green.
- Every rule taken out once: 31 of 33 new tests in the runtime and both in the converter failed as they should; `anEmptyDocumentIsAnEmptyPage` and `theLimitIsAShareOfTheMemory` hold a state and have no rule to remove. The test for words over a shaped float held nothing at first, was repaired and then seen to fail.

`android9` and `android8` lie in the scratch folder of the wave.

STATUS: COMPLETE
