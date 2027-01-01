# Wave 63, gate notes

## Opening device run: skipped

The base is `wave62-final`, which measured 24cd2768d. Wave 62 landed on dev as 372ad9c79. No app, converter, page reader,
capture script or scoring rule differs between the two. Outside docs, gate records and tests these files differ:

- `PseudoFont.kt`, `StaticShare.kt`, `StaticShare.swift`: a section number in one comment each.
- `tools/titan/corpus-run-of-record.txt`: names the run.

No browser, compiler or library was upgraded in between.

## Closing run `wave63-final` (2027-01-01)

- **Launches.** The first launch of the corpus half was stopped after two sections: the seed simulator was not booted,
  `provision-devices.sh` gave up, the driver went on, and the iPhone column was 0 of 48. Its folder was removed. Started
  again with the simulator booted, both halves were complete at the first try: the 30 sections, then the fixture net. The run
  measures 82d5b9eec. Installed builds equal the built ones (`build-hashes.txt`). 30 of 30 sections at the first attempt
  (`final/driver-summary.txt`).
- **Score** (`score-final.txt`): 0 gained, 0 lost, 0 newly measured, 0 no longer measured. Red on passing pictures: 1, as before.
- **Rules** (`final/adjudicate-final.txt`): R1 to R5 hold. The read-out ends HOLDS, exit 0.
- **Control** (`final/control-final-union.txt`): of 1435 pictures per platform web has 0 changed, iOS 1
  (`css-color/currentcolor-003`, at most 2 of 255) and Android 1 (`css-pseudo/before-preceding-whitespace-dynamic`,
  0.9974 to 0.9976). Both are named in `../wave63-plan/PLAN.md`. Two more iPhone carriers of the plan
  (`css-pseudo/first-letter-exclude-block-child-marker`, `css-view-transitions/inline-child-with-filter`) had changed in the Mac
  replay and did not change on the simulator. No document has another IR.
- **Fixture net** (`final/fixture-net.txt`): exit 0 on all ten fixtures at the first pass, no baseline refreshed, 4 known
  divergences in composition-test.json as before.
- **Builds.** `build-hashes.txt` was read for the corpus launch only.
