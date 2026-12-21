# fixtures/land-units

Inputs of `tools/titan/land-units.sh` and its tests (`tools/titan/land-units.test.mjs`).

| file | kind | provenance |
|---|---|---|
| `wave55.landing.tables` | verbatim | Wave 55's per-wave data, lifted from `tools/titan/results/wave55-plan/land-units.sh` (blob `b1966f33d4f6e434c5315a1f3c15d9fac44a2007`): the constants of lines 82-99, the ORDER (106-135), OPTIONAL (143-144) and CONSTRAINTS (152-178) rows and the FORCE_ADD list, byte for byte; the `[MANIFEST]` block is the object literal of its `emit_manifest` (lines 271-281), evaluated and written as JSON. A test pins the rows against the frozen script. |
| `goldens.json` | synthetic | The commits the history replays need (`commits`, read with `git archive` / a `git clone --shared` throwaway) and the replay recipe. No gate run is read (`runs: []`). |

The tables file format: `key: value` header lines (`wave`, `subjectPrefix`, `laneDirPrefix`, `laneIds`, `landedBy`,
`planRef`, `commitTrailer`, `freshSecs`, `recordsSubject`, `recordsBody` required; `forceAddLane`, `forceAddNote`, `c12`,
`seam.<token>`, `sharedOk` optional), then the blocks `[ORDER]`, `[OPTIONAL]`, `[CONSTRAINTS]`, `[FORCE_ADD]` and
`[MANIFEST]` (JSON, optional; a field it omits gets a neutral default, never wave 55's literal: `branch` null, `sources`
[], `forceAddWhy` null, and `deliveryContract` null, which means "this wave states no delivery contract" — plan-prose
reads a null `deliveryContract` as none). A new wave writes its own file under `tools/titan/results/wave<NN>-plan/` and passes it
with `--tables`. The self-test (`land-units.selftest.sh`) writes a complete example for a wave that does not exist (97).
