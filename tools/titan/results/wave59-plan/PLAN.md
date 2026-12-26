# Wave 59 plan

- **Base run:** `wave58-final`. No opening run: nothing that draws, extracts or scores has changed since (`../wave59-gate/_note.md`).
- **Ranking:** `target-picker-rank.json`, committed in 0d97839d before the lanes were chosen. Of the 110 failing cells, 83 were tried before
  or are walls; the 13 groups with untried cells are all taken below, except the fenced `backdrop-filter-basic-blur`.
- **What is left to win.** 33 failing cells are in reach of these lanes and 15 are forecast to pass. The larger part of the queue is wrong
  pictures on tests that pass, so the pass count will show little of this wave.
- **Forecasts first.** `mine-predictions.json` was written before any builder started. It does not change afterwards.
- **Models:** Opus 5.6 builds and plans, Fable 5.2 checks finished work, plain scripts count.
- **Gate:** joined tree, full redraw without a quiet machine (web harness, SwiftUI on the Mac, a private hidden emulator), every changed
  picture looked at, repairs, then one closing device run and the fixture net. A loss accepted in the trial goes into the plan before
  the closing run.
- **Left out:** queue parts D (walls) and E (faults of the reference, the harness or Chrome). E changes what is measured and needs the owner.

| lane | queue items | forecast to pass |
|---|---|---|
| L1-columns-anchor | 59.24, css-anchor-position pages: absolute boxes cut at columns, one rectangle per piece in the bake | multicol-002 iOS and Android, multicol-007 iOS, grid-001 iOS |
| L2-columns-break | 59.24, css-break pages (`abspos-in-opacity` first); 59.11 grid rows shared over columns | block-in-inline-011 iOS, block-max-height-004 Android, block-end-aligned-abspos-with-overflow Android |
| L3-inline-boxes | 59.13, 59.26 without the nested backdrop roots: one box per line with border, padding and backdrop | none |
| L4-backdrop-3d | 59.6, 59.7, the backdrop roots of 59.26, 59.29, the page edge blur of 59.43 | none |
| L5-vertical | 59.25 | disclosure-styles iOS and Android |
| L6-page-reader | 59.1 to 59.4 (order only), 59.15 to 59.17, 59.30, 59.31, 59.36, 59.37, 59.40 | boundary-shaping-009 iOS and Android |
| L7-lines-lists | 59.5, 59.8 to 59.10, 59.27, 59.41 to 59.43 | hanging-punctuation-block-bound-001 Android |
| L8-floats-grid-tables | 59.14, 59.28, 59.32, 59.12, 59.18, 59.19, 59.34, 59.35, 59.39 | between-float-and-text iOS and Android, calc-height-table-1 Android |
| L9-real-documents | 59.38 (shadows, sepia, composed capture of the fixture net), 59.23, 59.23b, 59.20 to 59.22, 59.33 | none |
