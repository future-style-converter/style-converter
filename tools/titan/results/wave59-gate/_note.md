# Wave 59 device runs

## No opening run

`wave58-final` measured the code of da9ea7f3 and, for css-contain, a8848b0e. Between a8848b0e and dev 334b8dd7, where this wave
starts, `git diff --stat a8848b0e 334b8dd7` lists only docs (`CLAUDE.md`, `README.md`, `docs/STATUS.md`, `docs/BACKLOG.md`), gate
records and the ledger dates, the run pointer, the picker's tried list, tests (three Compose files, one Swift file, three tool
tests) and two tool scripts:

- `tools/titan/dropped-properties.mjs` only reads a finished run;
- `tools/titan/phrase-styles.mjs`, a helper of the extractor, repeats one removal until nothing changes. On all 47235 WPT pages
  the second pass removes nothing, so no document changes.

The browser (installed 2026-11-05), Xcode 27.2 (2026-10-23) and the libraries (lock file of 2026-12-24) are the ones of that run. So
`wave58-final` is the base of every comparison.

## Trial (no quiet machine needed)

The joined tree was drawn in full before the closing run: web in a hidden browser, the SwiftUI runtime on the Mac, the Compose
runtime on a private hidden emulator. 12, 143 and 63 pictures changed; every one was looked at (iOS and Android: `looks/`; web: only recorded for the closing run, `final/cell-review.json`). A check of the joined
code and of the late repairs is in `checks/`.

## Closing run `wave59-final` (2026-12-26)

- **Corpus** (tree and code da0853230): 30 of 30 sections on the first attempt (`final/driver-summary.launch1.txt`). Installed
  builds equal the built ones (`build-hashes.txt`).
- **Score** (`score-final.txt`): 24 gained, 0 lost, 3 newly measured, 0 no longer measured.
- **Rules** (`final/adjudicate-final.txt`): R1 to R5 hold. The probe read-out (`final/probe-readout.txt`) fires rule 2
  on two cells that failed before and fell a little: `boundary-shaping-009` Android (0.7685 to 0.7475; forecast to pass) and
  `direction-upright-002` iOS (0.581 to 0.5768). That rule proposes a revert after a probe run. The units were kept: on the first
  page the Arabic letters join now, as in the reference; the second page is wrong before and after, and the same unit brings
  `disclosure-styles` over the line and brings `direction-upright-001` much nearer (iOS 0.5536 to
  0.8159, Android 0.5475 to 0.8289; both still fail). Both have an item in the queue (60.34, 60.28).
- **Control** (`final/control-final-union.txt`): holds. Web 12, iOS 102 and Android 63 pictures changed, all named in the plan.
- **Against the trial**: no picture changed on a device that was not on the reviewed lists. 41 of the 143 pictures that changed in
  the Mac replay are unchanged on the simulator.
- **Picture record**: `final/cell-review.json`, two models, 126 pictures. 20 of 24 gained cells are right, 4 pass with something
  visibly wrong; neither reader called a picture worse than before, two are mixed (`direction-upright-002` and
  `anchor-position-multicol-004`, both iOS).
- **Red on passing pictures**: 1, from 23 (`final/red-square-census.txt`).
- **Fixture net, first pass** (`final/fixture-net.attempt1.txt`): exit 5, six stale ledger lines and one stale waiver, three
  baselines moved, nothing unexpected. The lines and the waiver were deleted. 21 baselines of `visual-test.json` and
  `filter-sepia-amounts.json` were refreshed after a look: next to the old picture and the web picture, 14 of the 19 of `visual-test.json` are
  nearer to web; of the other five, one differs by single colour steps (`iOS__035`) and four by some edge pixels, up to 18 of
  255 on a channel (`iOS__091`, `093`, `097`, `105`).
- **Fixture net, second pass** (`final/fixture-net.txt`): exit 0 on all ten fixtures.
- **What became of the old queue**: `old-queue.md`.
- **After the closing run**: one edit of the iOS runtime. In `ComponentRenderer.swift` five choices between optional sizes are named
  values now, with the same operators in the same order; the type checker needed 3.0 s for them in one expression (under 0.3 s before
  this wave), which a CI machine may refuse. All 3219 SwiftUI tests pass. The devices were not run again.
