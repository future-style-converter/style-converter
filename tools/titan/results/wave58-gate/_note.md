# Wave 58 device runs

## No opening run

`wave57-final` measured the code of 9310feb8. Between that commit and dev 9a5c2210, where this wave starts, only tests and two
tool scripts changed (`git diff --stat 9310feb8 9a5c2210`), and the changed tool answers the same on all 47235 WPT pages.
A new run would have measured the same code, so `wave57-final` is the base of every comparison.

## Trial (no quiet machine needed)

The joined tree was drawn in full before the closing run: the web pictures of all 1435 pages from the real harness, the iOS
pictures by the SwiftUI runtime on the Mac, the Android pictures on a private hidden emulator. Every changed picture was looked
at; what was worse was repaired or accepted in the lane notes (`../wave58-*/_note.md`).

## Closing run `wave58-final` (2026-12-26)

- **Launch 1** (tree ab5b7008, code of da9ea7f3): 29 of 30 sections complete, four of them on the second attempt; css-contain
  lost its web pictures twice. Cause: late macOS file events made the harness's web server reload the page during the run
  (`final/driver-summary.launch1.txt`).
- **Launch 2** (tree a8848b0e, server without a file watcher): css-contain only, 48/48/48. Same installed builds
  (`build-hashes.txt`). `final/sections.status.txt`: 30 of 30.
- **Score** (`score-final.txt`): 39 gained, 1 lost, 144 newly measured, 0 no longer measured.
- **Rules** (`final/adjudicate-final.txt`): R1 FAILS on the one lost cell, `css3-counter-styles-158` android (0.9605 to 0.9481).
  It was known from the trial and accepted, but not written into the plan; the plan was not changed afterwards. R2 to R5 hold.
  The probe read-out names the same cell and the two list units behind it.
- **Control** (`final/control-final-union.txt`): holds, no picture outside the plan's lists changed.
- **Against the trial**: web 1387 of 1387 and Android 1435 of 1435 pictures identical to the reviewed ones. The iPhone simulator
  draws 90 pages visibly differently from the Mac (fonts, underlines); 71 iPhone pictures were read again.
- **Picture record**: `final/cell-review.json`, two models, 183 cells: 177 right, 6 pass with something visible wrong.
- **Red on passing pictures**: 23, from 106 (`final/red-square-census.txt`).
- **Fixture net** (`final/fixture-net.txt`): exit 0 on all nine fixtures. Ten lines of
  `tools/visual/cross-platform-expectations.json` had run out; each was measured again on this run and renewed to 2027-02-28
  with today's numbers. They are not repaired: the queue has an item for them.
