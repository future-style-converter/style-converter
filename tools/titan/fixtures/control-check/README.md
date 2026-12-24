# fixtures/control-check — inputs and records for `tools/titan/control-check.test.mjs`

| file | kind | provenance |
|---|---|---|
| `goldens.json` | synthetic (index) | run ids for the local-run goldens (`runs`), the records each golden reproduces, the frozen oracles and their git blob shas, and the sha256 + copy date of the two vendored files below |
| `wave56/control-check.mjs.txt` | verbatim | `tools/titan/results/wave56-gate/control-check.mjs`, untracked in the campaign tree, copied 2026-12-18 (sha256 and `git hash-object` in `goldens.json`). Stored as `.txt` (vendored code, CodeQL). It is the starting point of the shared tool and the second differential oracle: the test copies it into a `mktemp` mirror as `.mjs` and runs it there, never from here |
| `wave56/control-check.calibration.txt` | verbatim | `tools/titan/results/wave56-gate/control-check.calibration.txt`, untracked in the campaign tree, copied 2026-12-18. A hand-assembled excerpt (selected output lines per pair, plus two refusals), compared by the projection `calibration-quoted-lines`; its §3 line 2 refusal is reproduced on CI with synthetic runs |

Synthetic runs (tiny PNGs, small IR documents) are built at test time under
`os.tmpdir()`; none are stored here. Run dirs are never vendored.
