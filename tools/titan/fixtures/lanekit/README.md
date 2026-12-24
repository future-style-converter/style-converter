# fixtures/lanekit

Inputs of `tools/titan/lanekit.test.mjs` (the lane kit: `tools/titan/lanekit.mjs` and the Python package
`tools/titan/lanekit/`).

| file | kind | what |
|---|---|---|
| `goldens.json` | data | `runs` (the one local run the golden rows read: `wave54-final`), `commits` (none), and `records`: per ported census, the argv that reproduces its committed record and the record's path (`treeRoot` on the cbb record: the test passes `--tree-root` = this repository, whose top-level `fixtures/` section C walks, and skips with the reason where that folder is absent — a tooling-only copy of the tree). |
| `ported/cbb-android.census.mjs.txt` | port (code stored as `.txt`) | `tools/titan/results/wave55-plan/cbb-android.census.mjs` (blob 430c8f90…) re-written on `lanekit.mjs`; the lane logic is verbatim. The test copies it to a temp dir as `.mjs` (this folder is under `tools/package.json`'s `"type": "module"`, where node refuses a `.txt` entry point) and sets `TITAN_LANEKIT`. |
| `ported/positioned-parent-slot.census.mjs.txt` | port | `wave55-plan/positioned-parent-slot.census.mjs` (blob 6a68dd90…) on `lanekit.mjs`; same mechanics. |
| `ported/counter-suffix-rows.census.py.txt` | port | `wave55-plan/counter-suffix-rows.census.py` (blob 45d5f3ff…) on the `lanekit` package; Python runs the `.txt` in place (`TITAN_DIR` may point it at another `tools/titan`). |

Everything else the tests read is built at test time under `os.tmpdir()` (synthetic run dirs, a synthetic plan
for a wave that does not exist, a scratch mirror for the frozen per-wave censuses) or read in place from the
tracked records under `tools/titan/results/wave55-plan/`.
