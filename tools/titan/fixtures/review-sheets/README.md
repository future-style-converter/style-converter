# fixtures/review-sheets

Inputs and pins for `tools/titan/review-sheets.test.mjs`.

| file | kind | what |
|---|---|---|
| `goldens.json` | synthetic (hand-written table) | `runs` (the two local runs the local tier needs: `wave55-open`, `wave55-final`), `commits` (none), `frozen` (path, git blob and hard-coded refs dir of the frozen oracle `results/wave52-gate/review-sheets.mjs`), `stdoutRecord` (the three summary lines in `results/wave55-gate/final/final55-analysis.out.txt:37-39`, with that file's sha256), `localGolden`, and `records`: the eighteen committed `*-index.txt` records of waves 53-55, each with the tracked score JSON, list, run ids and outDir that produced it, plus the record's sha256 and byte length |

Nothing else is vendored. The score JSONs, index records and committed PNGs are
read in place from the tracked per-wave folders. The capture and ref PNGs the
tests need are synthesised under `os.tmpdir()`. No committed index has a MISSING
suffix, so the index text depends only on the score JSON. Which score JSON made
each record was found by rendering every tracked score JSON against every record:
the match is unique once the columns' run ids are fixed.
