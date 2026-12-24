# Second, independent implementation of the backtest

Written 2026-12-22. Throwaway program in a mktemp folder
(`/var/folders/34/h7173byn5kb_lddtbn4hqt9w0000gn/T/tmp.cBDxvEUAHb`: `me.mjs`, `me2.mjs`, `step2.mjs`, `w55.mjs`).
Step 1 imports nothing from the tool. It was written and run before goldens.json, B-back.md or the backtest code were opened.
I had read DESIGN.md and the amendments whole (the hard rules require it), history.json's first 3,000 bytes, and nothing of the builders'.

## Step 1 and 3: numbers (mine = theirs, every recorded field)

| wave | groups | tests | failing | won | Picker | Size | first 20 | by name | Random mean | at index 9499 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 52 | 207 | 332 | 733 | 89 | 36 | 23.25 | 42 | 16 | 18.238475 | 32 |
| 53 | 188 | 291 | 637 | 13 | 0 | 0 | 6 | 4 | 3.026133 | 9 |
| 54 | 185 | 285 | 624 | 30 | 14 | 12 | 14 | 14 | 7.259764 | 16 |
| 55 (info) | 178 | 270 | 594 | 2 | 0 | 0 | 0 | 0 | 0.50865 | 2 |

Waves 52-54: Picker 50, Size 35.25, Random mean 28.52437190476191, index 9499 = 45.
Waves 53+54: Picker 14, Size 12, Random mean 10.285896904761914, index 9499 = 20.
Rules 1, 2, 3 hold; overall holds.

`me2.mjs` compares group counts, tests, failing, won, Picker, Size, first 20, by name, Random mean and high, every winning
group (rank, tied, name, counted, failing, wins), the two pooled blocks, the rules and the verdict with goldens.json
(tolerance 1e-9): **0 differences**. `target-picker.mjs backtest history.json --json` is deep-equal to `goldens.backtest`, exit 0.

One first-pass difference, my choice and not a defect: "first 20 groups" for wave 52 was 48 in my first program (first 20
groups by position, tie order alphabetical) against 42. The builder gives a tie across place 20 its proportional share
(B-back.md choice 4), which follows the tie-block rule; with that, 42. Information only, never part of the verdict.

Ambiguity checked: "groups start in picker order" read as "every round restarts from picker order" (mine and the
builder's). Read as "keep shuffling the previous round's array": mean 28.5156, index 9499 = 45.25, 53+54 mean 10.3715.
All three verdicts are the same either way.

## Step 2: history.json against the tracked sources

All 7 `sources[].sha256` match the tracked files. Rebuilt per wave (failing cells / tests / won): 733/332/89,
637/291/13, 624/285/30, 594/270/2. Failing cell keys, scores, won cells and tried cells (from tried-v1.tsv, dated before
the wave) equal history.json for waves 52-55; 0 differences.
Wave 55's won cells need the saved run `wave55-final` (read only). That check uses `loadRun` from score-gate.mjs
(`w55.mjs`): the two cells match. `step2.mjs` prints "won 0 / wondiff 2" for wave 55 because my own hand-written manifest
reader there used the wrong key (`web` for `web-ref`); `w55.mjs` replaces it.

## Digests seen

    95126c169ba2a26274783899b57710dd03d8c7dd437f705f0ba56041a500dbb1  history.json (= goldens historySha256)
    9068d922b4d96242d8657fcbfb7d1ec5f55cc27c258b33be71f89bc49153c43e  target-picker-backtest.mjs
    923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09  target-picker-lib.mjs
    b02fa221e929e482bca153c382f0786f4f8e8c4f23644bcc5a758fab9a9b45d1  target-picker-read.mjs

## Not done

No unit tests were asked of this step, so none were written or run in the four environments. I did not rerun the builders'
tests or mutations. goldens.json's "first and only recorded run" is a claim I cannot check.

## REQUESTS

- Integrator: `target-picker-note.txt` still holds the "NOT shown to beat chance" line (allowed by amendment C until a
  verdict exists). The verdict is now "holds", so line 1 must become
  `Backtest on waves 52-54: the order did better than chance (a fit to known data, not proof).`
  Reproduce: `cat tools/titan/target-picker-note.txt`.

STATUS: COMPLETE
