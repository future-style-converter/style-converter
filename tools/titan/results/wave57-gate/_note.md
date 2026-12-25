# Wave 57 device runs

## Opening run `wave57-open` (2026-12-25, tree f7de2bb7, the code wave 56 shipped)

- Corpus: 30 sections of 30 complete at the first attempt. Against `wave56-final`: 0 gained, 0 lost, 0 newly measured, 0 no longer measured, 0 moved at any difference (`score-open.txt`, `score-open.movers0.txt`). All 1435 pictures per platform and all 1435 documents are byte-identical (`control-open.txt`).
- Builds measured: built equals installed on both platforms (`build-hashes.txt`). The iOS digest equals `wave56-final`'s; the Android package differs although the runtime code is the same, and every Android picture is identical.
- Watch list: 2 of 1328 lines match nothing, both `css-view-transitions/animation-name-ua-prefix` (not scored since wave 56).
- Fixture net: exit 0.
- The first launch was refused by the quiet-host check at load 6.21, right after the opening test suites (`open-launch.refused.driver.txt`). It was relaunched when the load had settled, not forced.
