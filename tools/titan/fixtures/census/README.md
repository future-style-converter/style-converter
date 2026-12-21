# fixtures/census

Inputs and pins for `tools/titan/cell-census.test.mjs` and
`tools/titan/doc-audit.test.mjs`.

| file | kind | what |
|---|---|---|
| `goldens.json` | synthetic (hand-written table) | `runs` (the local runs the local tier needs: `wave54-final`, `wave55-final`), `commits` (none); per tool the frozen oracle (path, git blob, files copied beside it in the scratch mirror), the committed records with sha256 and byte length, and the doc-audit projection rule |
| `wave55.brief-cells.json` | verbatim data, re-encoded | the 187 rows of the `ROWS` literal of `tools/titan/results/wave55-plan/briefs-audit.cells.mjs` (git blob `026f2954b5aeb182a09fe50c0fb60dbcd410e3f5`, lines 13-161), evaluated once on 2026-12-18 (the literal builds some rows with `.map` / `.flatMap`) and written in order as JSON. That the table equals the frozen `ROWS` is proven by the CI differential in `doc-audit.test.mjs`: every output row prints all six fields |
| `wave54-final.brief-cells-slice.json` | verbatim slice of a run | from run `wave54-final` (campaign tree, read 2026-12-18): for the 91 tests the table names for that run, `browserRef.diffs[web-ref / ios-ref / android-ref]` with only `ssim`, `wptPass`, `scoreExcluded`, under the section whose manifest holds the test. It lets the 141-row projection golden run on CI; the local tier re-derives it from the real run and requires equality |

Nothing else is vendored. The red-square records and the frozen scripts are
read in place from the tracked per-wave folders. Every PNG the tests need is
synthesised under `os.tmpdir()`.
