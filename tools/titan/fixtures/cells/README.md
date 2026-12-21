# fixtures/cells — inputs for tools/titan/cells.test.mjs

| file | kind | provenance |
|---|---|---|
| `goldens.json` | data | run ids of the local-run goldens (`runs`), their expected records, the TSV pin (sha256 + length) and the sha256 of each vendored file |
| `wave55.prediction-terms.txt` | verbatim | the single-quoted terms argument of `tools/titan/results/wave55-gate/final55-analysis.sh` line 57 (the call that wrote `wave55-gate/final/prediction-cells.txt`), plus a trailing newline the test strips |
| `wave56/cells.mjs.txt` | verbatim | the campaign tree's untracked `tools/titan/results/wave56-plan/cells.mjs`, copied 2026-12-18; stored `.txt`; the differential test copies it into a scratch mirror as the oracle for `cells.mjs dump --tsv/--summary` |
| `wave56/cells.wave55-final.summary.txt` | verbatim | the campaign tree's untracked `wave56-plan/cells.wave55-final.summary.txt` (output of the file above on run wave55-final), copied 2026-12-18 |

Everything else the tests use (synthetic run dirs, scratch mirrors) is built under `os.tmpdir()` at test time.
