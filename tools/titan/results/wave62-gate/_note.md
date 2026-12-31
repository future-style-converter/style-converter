# Wave 62, gate notes

## Opening device run: skipped

The base is `wave61-final`, which measured cabbce787. Wave 61 landed on dev as 412203b97. No app, converter, page
reader, capture script or scoring rule differs between the two. These files outside docs, gate records and tests differ:

- `TypedCalc.kt`, `LengthText.kt`, `CalcEvaluator.swift`, `LengthScan.swift`: `env()` and container units on the phones.
  No scored document holds one (`tools/titan/results/wave61-gate/_note.md`, "Changed after the run").
- `ComponentRenderer.kt`, `MemberSmallCaps.kt`, `DrawnSmallCaps.swift`: kept tabs are measured only when their text or
  style changes, and comments. No scored document holds a kept tab (same note).
- `BackgroundImageExtractor.ts`: reads the address in a `url()` by position. The same answer as before on 400,000 random
  texts (same note).
- `tools/titan/corpus-run-of-record.txt`: names the run.

No browser, compiler or library was upgraded in between.

## Closing run `wave62-final` (2026-12-31)

- **Launches.** Two, both complete at the first try: the 30 sections, then the fixture net. The run measures 24cd2768d. Installed
  builds equal the built ones (`build-hashes.txt`). 30 of 30 sections at the first attempt (`final/driver-summary.txt`).
- **Score** (`score-final.txt`): 0 lost, 0 newly measured, 0 no longer measured. One cell went from f to P:
  `wave62-final filter-effects/backdrop-filter-basic-blur.html android P 0.9958` (0.9076 before). It is ring-fenced and not
  counted as a gain. Red on passing pictures: 1, as before.
- **Rules** (`final/adjudicate-final.txt`): R1 to R5 hold.
- **Control** (`final/control-final-union.txt`): of 1435 pictures per platform, web and iOS have 0 changed and Android 1, the
  ring-fenced one, which `../wave62-plan/PLAN.md` named before the run. No document has another IR.
- **The read-out ends UNFINISHED, exit 2**, for one reason: `probe-readout` refuses a plan without probe sections. This wave had no
  probe run, so there was nothing to read.
- **Picture record** (`final/cell-review.json`, `final/sheets-gained/basic-blur-android.png`): the three boxes stand as in Chrome.
- **Fixture net** (`final/fixture-net.txt`): exit 0 on all ten fixtures at the first pass, no baseline refreshed.
- **Builds.** `build-hashes.txt` was read for the corpus launch only.
- **After the run** four comments got other spec section numbers (`css-fonts-4 §2.7`, `css-grid-2 §10.2`). No line of code changed since
  24cd2768d.
