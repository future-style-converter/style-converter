# fixtures/adjudicate

Inputs for `tools/titan/adjudicate.test.mjs`.

| file | kind | what |
|---|---|---|
| `goldens.json` | synthetic (hand-written index) | `runs: []` and `commits: []` (adjudicate reads no run dir and no off-dev commit); `records`: the two committed-record goldens — record path, its sha256 and byte length, the exact CLI arguments and the expected exit; `frozen`: the wave-55 copy used as the differential oracle (git blob + sha256). |

No other file is vendored: every golden input (score-final.json,
geometry-final.json, expectations.json of waves 54 and 55) is a tracked file
read in place from `tools/titan/results/wave5{4,5}-{gate,plan}/`, and the
synthetic records for the unit and differential tests are built in
`os.tmpdir()` at test time.
