# Wave 60, gate notes

## Opening device run: skipped

The base is `wave59-final`, which measured da0853230. Wave 59 landed on dev as a497e6923. Outside docs, gate
records and baselines these files differ between the two:

- CLAUDE.md
- README.md
- apps/android-harness/README.md
- apps/web-harness/README.md
- fixtures/properties/effects/filter-sepia-amounts.json
- runtimes/compose/README.md
- runtimes/compose/src/test/java/com/styleconverter/runtime/layout/position/AbsposPaddingOriginTest.kt
- runtimes/compose/src/test/java/com/styleconverter/runtime/layout/position/OutOfFlowContainingBlockTest.kt
- runtimes/swiftui/README.md
- runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift
- runtimes/swiftui/Tests/StyleConverterRuntimeTests/OutOfFlowContainingBlockTests.swift
- runtimes/web/README.md
- tools/titan/corpus-run-of-record.txt
- tools/titan/red-square-census.test.mjs
- tools/titan/target-picker-tried.tsv
- tools/visual/cross-platform-expectations.json
- tools/visual/cross-platform-gate.test.mjs

Only one of them draws: `ComponentRenderer.swift`, where five sizes became named values (36a20a83b, compile time).
Proof that it draws the same: all 1435 documents of `wave59-final` were drawn on the Mac with the SwiftUI runtime of
both commits on 2026-12-27; 0 of 1435 pictures differ by a single pixel. Android and web have no changed source.
No browser, compiler or library was upgraded in between.

## Closing run `wave60-final` (2026-12-28)

- **Launches.** The first try was stopped at once: the Xcode project was stale (`final/driver.stopped-stale-xcodeproj.txt`).
  The first full corpus launch (code bef1031bf, `final/driver.attempt1-web-line-breaks.txt`) lost 21 web cells by a rule for `<br>`;
  repaired in 5c5f4decc and f0f32551e. A launch with 5c5f4decc was stopped after minutes, because a check found the repair too
  broad. The run of record measures f0f32551e: 30 of 30 sections at the first attempt (`final/driver-summary.txt`). Installed builds
  equal the built ones (`build-hashes.txt`).
- **Score** (`score-final.txt`): 1 gained, 0 lost, 0 newly measured, 0 no longer measured. Red on passing pictures: 1, as before.
- **Rules** (`final/adjudicate-final.txt`): R1 to R4 hold, **R5 fails**: three web cells moved beyond the band that the plan had held to
  must-not-move (hyphenate-character-001, -003, -004), all three from 0.997 to 1. The control (`final/control-final-union.txt`)
  names six web pictures outside the carriers: these, hyphenate-character-002 and block-ellipsis-005 and -006. Same documents on
  both sides; each has `<br>` among its words, which is a real `<br>` since the wave. All six were looked at: five are identical to
  Chrome, -002 is nearer and fails as before. No unit is reverted. The carriers had come from drawings of the phones and from the
  web units' own tests; the plan was not changed after the run.
- **Control, the rest**: web 23, iOS 24 and Android 12 pictures changed; the phones only where the plan says so.
- **Picture record** (`final/cell-review.json`): the 32 cells that moved by 0.002 or more.
- **Fixture net** (`final/fixture-net.txt`): exit 0 on all ten fixtures at the first pass, no baseline refreshed.
- **One change after the run: the page reader** (`post-load-extract.mjs`, `live-pass-scope.mjs`). The second look at the property
  samples found two boxes without their left margin on all three platforms. Cause, made in this wave: on a page with one rule
  the reader cannot match, only the longhands of that rule are asked of the browser, but every shorthand that sets one of them
  was deleted: `margin: 10px` came back as `margin-top: 10px` alone. Now the shorthand stays and the longhand stands behind it.
  **The run still holds:** all 1435 scored pages and their references were read again with the fixed reader, 2870 files, 0 bytes
  differ. The 30 ordinary pages do not change either. The converter and the runtimes are the measured ones.
- **Ordinary pages with the final code** (not scored): `report/pages-final.txt`.

## The public page view on an iPhone simulator (2026-12-28)

Seven ordinary pages were opened in the test app with `-stylePage page`, so through the public `StylePage`, on the seed
simulator without a window (`looks/iphone-page-view-seven-pages.jpg`); one was scrolled with a finger movement
(`looks/iphone-page-view-scrolled.jpg`). Safe areas, white cards with shadows and scrolling are right. The photos and logos
are missing there because the pages were installed without their picture files. The simulator had only been replaced by the
Mac renderer before.
