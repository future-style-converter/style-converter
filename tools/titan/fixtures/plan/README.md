# fixtures/plan — inputs of tools/titan/plan.test.mjs (the shared plan engine)

The engine is `tools/titan/plan/plan-build.py` (CLI) + `tools/titan/plan/plan_engine.py`. A wave's plan is
**data**: a `plan.json` of scalars and three Python data modules (`lanes`, `expectations`, `decisions`) that the
engine executes in its own namespace, in that order. See the lane note
`tools/titan/results/shared-toolkit/plan-build/_note.md` for the CLI and the data-module contract.

| path | what | verbatim or synthetic |
|---|---|---|
| `wave55/lanes.txt` | phase 1 of wave 55: censuses, lanes L1–L7, the `lanes` dict, and the hooks (`check_look`, `after_disjoint`, `apply_looks`, `after_order`, `check_reverted_row`, `on_revert`, `report_union_tail`, `report_before_exclusions`, `RING`) | VERBATIM lines of `tools/titan/results/wave55-plan/plan-build.py` (blob 50772ae0), 97–105 + 236–1110, plus a prologue (`P55, G55`, `P54, P53`, `L4_GO_SMALL`) and the hook bodies, which are the frozen lines 109, 1146–1150, 1153, 1176–1183, 1225–1228, 1265–1267, 1319–1326, 1887, 1927; one line adapted: `on_revert` returns `{'android': stems}` (the engine no longer names the platform) |
| `wave55/expectations.txt` | phase 2: arms, the expectations dict, TALLY, the degenerate-retirement asserts, the watchlist header / extra blocks | VERBATIM frozen 1387–1390, 1396–1418, 1420, 1422–1553, 1562–1647, 1655–1660, 1681–1689, 1833–1842, 1853–1856 (line 1554–1561 became `BEFORE_EVERY_DEVICE_RUN()`) |
| `wave55/decisions.txt` | phase 3: N_GATING prose, `unionMayMoveCaptures`, `planDecisions` | VERBATIM frozen 1692–1698, 1735–1812 |
| `wave55/plan.json` | wave 55's scalars and the per-wave reader paths of frozen 1349–1382 as a `tools` table | values copied from the frozen script |
| `wave55.code-paths.txt` | wave 55's pathspec (the 7 lines `beforeEveryDeviceRun` embeds) | VERBATIM: identical to `fixtures/ab/wave55.code-paths.txt` |
| `wave55.run-listing.txt` | the 1435 capture stems + 30 sections of run `wave54-final`, so CI rebuilds the run as empty files | VERBATIM listing of the campaign tree's run dir (2026-12-18) |
| `wave55.run-ir/…json` | the one per-test IR document the wave-55 data reads (frozen line 944) | VERBATIM copy (1171 bytes) |
| `synthetic/` | a 2-lane, 2-section plan for wave 97 (a wave that does not exist), its decision files and its run (`run.json`); it declares `geometryGate.residualSpecs` because the shared geometry gate reads gating keys only with one | SYNTHETIC |
| `synthetic/landing.tables` | the landing tables of that plan (L1-alpha U1-ios; L2-beta U1 + contingency U1b): the hand-off test feeds them, with the plan plan-build wrote, to `land-units.sh --emit-manifest` and `--check` in a throwaway git repo | SYNTHETIC |
| `goldens.json` | `runs` (the local run of record), `commits` (none), and the PROJECTION parameters | — |

The split recipe that produced `wave55/*.txt` is kept beside the lane note as `split-wave55.py.txt`.

## Hand-off keys

plan-build refuses (exit 2, nothing written) a plan that lacks a key a downstream tool reads without a default, listing
every offender with its readers in one line. The table is `HANDOFF_KEYS` in `tools/titan/plan/plan-build.py`: every
REQUIRED row of `fixtures/plan-prose/plan-keys.json` (plan-prose) plus the keys other tools consume —
`lanes.<id>.dir` (land-units.sh --check compares it with `<laneDirPrefix><slug>`), `scoreOfRecord`, `scoreReadout`,
`geometryGate.closingCmd` (readout.mjs, adjudicate.mjs, plan-prose) and `expected.{lost,unmeasuredNow,newlyMeasured}`
(adjudicate.mjs R1 / R2). A wave's data modules supply them; the default tools table renders the three closing-gate
commands (`TOOL('scoreOfRecord' | 'scoreReadout' | 'geometryClosing', run=<closing run>)`), as `synthetic/` shows.
