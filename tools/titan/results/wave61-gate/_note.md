# Wave 61, gate notes

## Opening device run: skipped

The base is `wave60-final`, which measured f0f32551e. Wave 60 landed on dev as 2d328341d. No runtime, converter, app,
capture script or scoring rule differs between the two; `tools/titan/extract-fixture.mjs` is the same file. These
files outside docs, gate records and tests differ:

- tools/titan/browser-tree.mjs
- tools/titan/corpus-run-of-record.txt
- tools/titan/dropped-properties.mjs
- tools/titan/live-pass-scope.mjs
- tools/titan/page-comments.mjs
- tools/titan/post-load-extract.mjs
- tools/titan/quirks-mode.mjs
- tools/titan/unshown-content.mjs

The page reader's helpers among them were proven in wave 60: all 2870 scored fixtures were read again with
`post-load-extract.mjs` and `live-pass-scope.mjs`, 0 bytes differed; the later repairs in `browser-tree.mjs`,
`page-comments.mjs`, `quirks-mode.mjs`, `unshown-content.mjs` and `live-pass-scope.mjs` read 47,355 pages the same
with old and new code. No browser, compiler or library was upgraded in between.

## Closing run `wave61-final` (2026-12-30)

- **Launches.** Two, both complete at the first try: the 30 sections, then the fixture net. The run measures cabbce787. Installed
  builds equal the built ones (`build-hashes.txt`). 30 of 30 sections at the first attempt (`final/driver-summary.txt`).
- **Score** (`score-final.txt`): 0 gained, 0 lost, 0 newly measured, 0 no longer measured. Red on passing pictures: 1, as before.
- **Rules** (`final/adjudicate-final.txt`): R1 to R5 hold.
- **Control** (`final/control-final-union.txt`): of 1435 pictures per platform, web and iOS have 0 changed and Android 3, the three
  carriers of the plan (discard-multicol-001, -002, -004). 5 documents have another IR, the five the plan names.
- **Picture record** (`final/cell-review.json`): the three pictures look as before.
- **Fixture net** (`final/fixture-net.txt`): exit 0 on all ten fixtures at the first pass, no baseline refreshed. The converter keeps
  the colour of `text-shadow: 2px 2px 4px rgba(0,0,0,0.3)` since this wave, so `077_TextShadow_Simple` was expected to change; it does
  not, because that sample has no text of its own and shows its label only. All 109 web pictures of visual-test.json were compared
  with their baselines: identical, pixel by pixel (compared once by hand; no file of it is kept).
- **Builds.** `build-hashes.txt` was read for the corpus launch only.
- **Changed after the run.** Fable read the whole change before the pull request and found one fault: on Android
  `padding-left: max(16px, env(safe-area-inset-left))` had become 0, because the new evaluator refuses what it cannot read and
  the old one left it out. Both phones read `env()` now: the insets of the safe area are 0 on a page, another name is its
  fallback. `cqw` to `cqmax` without a container count from the page. The tests (`BoxSizeMathTest`, `BoxSizeMathTests`)
  fail without the change on both phones. In the same commit: kept tabs are measured only when their text or style changes, and
  two comments. The run was not repeated: of the 1435 documents of `wave61-final` none holds `env(`, a container unit or
  a kept tab (all per-test IR read; `px` as the control is in 1279 of them), so no scored picture can move.
  Later, on the pull request: the web reads the address in a `url()` of a background list by position and no longer by a
  pattern that took 2.5 s for 2,000 spaces (code scanning). Old and new give the same answer on 400,000 random texts, so
  the pictures of the web stand too.
