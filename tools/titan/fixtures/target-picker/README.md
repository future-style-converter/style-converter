# fixtures/target-picker — inputs for the target picker's tests and its backtest

| file | kind | provenance |
|---|---|---|
| `history.json` | generated | what waves 52 to 55 looked like before each began: failing cells with scores, which were won, which had been tried before, and the document traits of those 334 tests. Written by `make-history.mjs`; never edit by hand |
| `make-history.mjs` | script | rebuilds `history.json`. Run by hand, never by CI: it needs the saved runs `wave54-final` (documents) and `wave55-final` (wave 55's result) |
| `goldens.json` | data | `runs` / `commits` (the two keys every goldens file has), the digest of `history.json` and the recorded result of the backtest |
| `tried-v1.tsv` | frozen copy | the first version of `tools/titan/target-picker-tried.tsv` (33 rows). Never edited again, so that the tests do not move when a wave adds rows |

Rebuild, from the repo root, into a new file outside any run; an existing file is refused, `history.json` too, so compare and then move
it over by hand (the output is byte-identical when the inputs are):

    TITAN_RUNS_ROOT=<folder with the saved runs> node tools/titan/fixtures/target-picker/make-history.mjs <new file>

## history.json, schema `target-picker-history/1`

- `sources`: every tracked input file (path from `tools/titan/`) with its sha256. Test B4 checks them.
- `documentsFrom`, `documents`: the run the documents come from and how many it has.
- `traits`: `[name, documents in the whole run that have it]`; only traits that a listed test has.
- `tests`: `[test, [trait index, ...]]`.
- `waves`: `wave`; `judged` (does the verdict use it); `date` (only rows tried before it count as tried); `before`, `after` (the inputs);
  `cells` = `[test index, web, ios, android]`, score x 10000, `null` = not failing or not scored; `won` and `tried` = `[test index, platform]`.
  A cell that had been tried but passes in the wave's opening table is left out of `tried`, because it cannot change the order.

## What the backtest can and cannot show

The rule was fixed before it was run (`results/target-picker/DESIGN.md` section 9.1). Limits that stay whatever the result says:

- A pass is a fit to known data, not proof. The grouping constants were chosen on these same waves.
- The documents were saved after the fixes of waves 52 to 54, which may flatter the grouping.
- The old tables do not say which cells were blank, so the blank rule is not exercised.
- A group nobody worked on shows 0 wins. The test partly measures agreement with what past planners chose.
- Wave 52's 13 cells that began to pass through a corrected reference picture count as failing and not won.
