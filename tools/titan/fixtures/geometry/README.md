# fixtures/geometry — inputs of the shared geometry gate's tests

Read by `tools/titan/geometry.test.mjs` and the Python cases under `tools/titan/geometry/tests/`.

| file | kind | what |
|---|---|---|
| `goldens.json` | synthetic (authored) | `runs` (gate runs the local goldens read: wave54-final, wave55-final, wave55-open), `commits` (none), every frozen per-wave path + blob sha the tests copy into a scratch mirror, the golden argument sets, and the named projection of the wave-55 closing record (the 5 rows that read the pruned run wave55-pre). Tests read paths from here so no test code line carries a wave literal. |
| `wave55_residual_specs.py` | verbatim + header | Lines 82-151 of `tools/titan/results/wave55-plan/residual-read.py` (blob `5f37efd912b3ac8cc854c83ca22d4306b61509bd`) below a marker line: wave 55's per-cell residual declarations (SPECS, WINDOWS_ALSO, WINDOWS). A per-wave data module the engine executes; pass it with `--residual-specs`. Pinned verbatim by the test `data: the specs module is the frozen engine file's declaration block, verbatim`, and equal-as-data to the frozen module by the Python case `test_specs_module_equals_frozen_declarations`. |

No PNG is vendored: synthetic run trees and pictures are built at test time under `os.tmpdir()`; real pictures come
from the run dirs named in `goldens.json` (local-run tier) and the frozen refs (`TITAN_TREE_ROOT`).

A later wave adds its own `wave<NN>_residual_specs.py` beside its plan (or here) and passes it with
`--residual-specs`, or names it in its plan as `geometryGate.residualSpecs` (relative to the tree root).
