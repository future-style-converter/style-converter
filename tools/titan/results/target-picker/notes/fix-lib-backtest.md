# Fixer note: grouping library, backtest and their fixtures

One finding was assigned (file-safety, minor): `fixtures/target-picker/make-history.mjs` wrote to any path without a check.

**Real.** Reproduced on scratch files: naming an existing `.tsv`, or a `manifest.json` in a stand-in runs folder, replaced it
with 109827 bytes of history JSON, exit 0.

## Fix

- `make-history.mjs`: before any run is read, `checkOutput` refuses a path that already exists (a link counts, even one that leads
  nowhere), then calls lanekit's `checkJsonTarget`, which refuses a missing folder and any place inside a run or a runs root. An empty
  path is refused too. The write uses flag `wx`, so a file that appears during the work is not replaced. All refusals exit 2.
- Usage words changed from `<out.json>` to `<new file>`; the fixture README says the same, and that `history.json` is replaced
  by hand after a comparison.
- New test in `target-picker-backtest.test.mjs`: `make-history.mjs refuses an existing file and any place inside a run, before it
  reads anything` (existing file, dangling link, inside a run, inside a runs root; nothing is written). It fails on a copy that holds the
  old script. That copy had no saved runs, so there it fails on the missing refusal message; the overwriting itself was shown by hand.

## Checks

- With the saved runs: a new file is written, byte-identical to the committed `history.json` (sha256 95126c16...).
- `backtest` prints exactly the saved `backtest-output.txt`.
- Test files run: lib, lib-join, backtest. Environments 1, 2, 2b and 3: 28 tests, 28 pass, 0 fail, 0 skipped in each (one more than before).
- Not run: the other fixers' test files; no saved run was written to.

## Results changed

No. `target-picker-lib.mjs` is untouched (sha256 923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09), as are
`target-picker-backtest.mjs`, `history.json` and `goldens.json`.

## REQUESTS

- `README.md` and `docs/STATUS.md` (not my files) say 2936 tooling tests: add 1 for this test, plus what the other fixers add.
- Any other total of the picker's tests goes up by one, because of the new test.

STATUS: COMPLETE
