# Wave 57 device runs

## Opening run `wave57-open` (2026-12-25, tree f7de2bb7, the code wave 56 shipped)

- Corpus: 30 sections of 30 complete at the first attempt. Against `wave56-final`: 0 gained, 0 lost, 0 newly measured, 0 no longer measured, 0 moved at any difference (`score-open.txt`, `score-open.movers0.txt`). All 1435 pictures per platform and all 1435 documents are byte-identical (`control-open.txt`).
- Builds measured: built equals installed on both platforms (`build-hashes.txt`). The iOS digest equals `wave56-final`'s; the Android package differs although the runtime code is the same, and every Android picture is identical.
- Watch list: 2 of 1328 lines match nothing, both `css-view-transitions/animation-name-ua-prefix` (not scored since wave 56).
- Fixture net: exit 0.
- The first launch was refused by the quiet-host check at load 6.21, right after the opening test suites (`open-launch.refused.driver.txt`). It was relaunched when the load had settled, not forced.

## Trial run `wave57-probe` and short run `wave57-probe2` (2026-12-25)

- `wave57-probe`: 30 sections, 123 gained, 0 lost. Its builds were not hashed in time; the pictures are explained by the lists of the plan (`stage2/wave57-probe/controls.txt`) and were all looked at twice (`stage2/wave57-probe/review/`). No unit was dropped; three forecasts were restated (`../wave57-plan/PLAN.md` section 10).
- `wave57-probe2`: the ten sections the repairs reach, built equals installed. 26 pictures changed against `wave57-probe`, all intended.

## Closing run `wave57-final` (2026-12-25/26, tree 9310feb8, code of c75e53a1)

- Corpus: 30 sections of 30 complete at the first attempt. Against `wave57-open`: 123 gained (web 18, iOS 58, Android 47), 0 lost, 0 newly measured, 0 no longer measured (`score-final.txt`, `score-final.movers0.txt`).
- Rules: the adjudicator and the control hold (`final/adjudicate-final.txt`, `final/control-final-union.txt`). 145 web, 256 iOS and 268 Android pictures changed, all of them named by the plan; no document changed outside the plan's list.
- Against `wave57-probe` 28 pictures of 4305 differ: the 26 of `wave57-probe2` and the two of the last repair.
- Picture record: `final/cell-review.json`. Red squares on passing pictures: 106, from 139 in `wave56-final` (`final/red-square-census.txt`).
- Fixture net (second launch): exit 0 on all nine fixtures, 369 baseline comparisons, none worse (`final/fixture-net.txt`).
- Builds measured: block `wave57-final corpus launch` in `build-hashes.txt`, built equals installed on both platforms.
