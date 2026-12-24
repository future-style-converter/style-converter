# Independent check 3: `forward close` and the run of record (2026-12-22)

In short: the change does what it claims. Nothing that blocks and nothing that should be fixed before use. Three minor points.
All cases were run on made-up runs in my own temporary folder. Not run: a real wave, Linux, a device.

## Results

- `forward close` cases, all as wanted: snapshot names wave97-ship and that run is given (exit 0; the won file holds the
  snapshot's path, sha256 and artifact); an identical copy called wave97-final (2); no `--record` (2); not JSON, no
  `artifact`, `artifact` a number, the real corpus-v6-21.json (2); wave97-open named by a snapshot (2); a link called
  wave97-ship to a folder with another name (2); artifact without " (gitignored)" (0); the wave51-fix shape parses and is
  refused for the wave number (2); older, incomplete, missing section, short captures (2).
- Editing the won file's artifact, sha256, snapshot path or run name by hand: `verdict` refuses (seal). A won file resealed
  without the snapshot record is refused too.
- `--replace`: class files with 2 targets each but different cells, and won files with 1 win each but different cells, list
  the lane and the cells.
- Rule limits: exactly 3.5 = drop; equal averages = drop; half in the first 20 groups = other (rank 20 in, 21 out); one
  wave = not tested (exit 2); 5 picker or 2 other lanes = not tested.
- Undo-proof on scratch copies: without the name comparison G9 goes red (27/28); with `--replace` comparing counts only,
  G12 and F6 go red (26/28).
- Picker tests (tests/pass/fail/skipped): 1: 105/105/0/0 · 2: 105/104/0/1 · 2b: 105/104/0/1 · 3: 105/105/0/0.
- lib sha256 unchanged; no picker file over 300 lines; `git status` lists no path outside the allowed ones; the campaign
  tree shows only wave56-gate and wave56-plan; no link under its runs folder.

## Findings (all minor)

1. A calibration run can be counted as the closing run. A wave may have a second snapshot, `corpus-v6-<n>-cal.json` (wave 48
   has one), for a run with no lane changes. Given that file, `close` accepts `wave97-cal`: exit 0, 0 wins. Section I says
   opening runs are refused. In the order of the wave instructions the calibration run comes before the ranking, so it would
   be refused by date; the printed "Closing run of record" line also shows the name. Possible fix: refuse a name or snapshot
   ending in `-cal`.
2. A prediction text that takes itself back after the number is read as P: "P 0.97 unlikely", "P 0.5, unlikely",
   "P 0.96, not expected", "P 0.96 only if the probe holds". Section I says a text counts only when it does not take the
   letter back; only a word directly after the letter is caught. `forward class` counts such a row as a target cell.
3. `close --replace` with another closing run (another snapshot) but the same results prints "Lanes that differ: none" and
   does not say that the run of record changed. The new name is printed above, the old one nowhere.
