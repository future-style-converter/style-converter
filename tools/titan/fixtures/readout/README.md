# fixtures/readout — inputs of readout.test.mjs

| file | kind | what |
|---|---|---|
| `goldens.json` | synthetic (test data) | run ids (`runs`), the frozen-table golden's markers, the record lists of the three local goldens, the vendored-file provenance |
| `wave55.readout.json` | back-filled per-wave data | wave 55's read-out data for the SHARED readers (default tools table): run ids, band, probe run, ab-diff threshold, title, the plan sha the STALE guard pins, and the per-step args wave 55 needs (`--may-move-owner`, `--residual-specs`). Every value is read from a wave-55 record (see its `_` key) |
| `wave55.frozen.readout.json` | back-filled per-wave data | the same plus a `tools.final` table naming the per-wave readers `final55-analysis.sh` ran at their frozen paths. Print-only (readout.mjs refuses to run a tool under `tools/titan/results/`); its golden compares every rendered command with the tracked `final55-analysis.sh` |
| `probe97/expectations.json`, `probe97/watchlist.txt` | generated (synthetic) | the plan the shared `plan/plan-build.py` writes for `fixtures/plan/synthetic` (wave 97, a wave that does not exist), built as `plan.test.mjs` synthSetup() builds it; `generatedWith` replaced by a provenance note (its inputs were scratch paths). The probe read-out's differential runs this plan's `stage1Probe.readOut` / `probeRun.readOut` strings as written; a local-python test regenerates the plan and compares it (generatedWith aside) |
| `probe97/code-paths.txt` | synthetic | the code-paths list `probe97/expectations.json` is generated with (`plan-build.py --code-paths`, in the test and in `results/shared-toolkit/readout/probe97-regen.mjs.txt`): wave 55's seven lines. Without it plan-build.py reads the LIVE `tools/titan/code-paths.txt` into `beforeEveryDeviceRun`, and a line added there turned the fixture test red |
| `wave56/open56-readout.sh.txt` | verbatim | `tools/titan/results/wave56-gate/open56-readout.sh`, untracked in the campaign tree, copied 2026-12-18 (sha256 and `git hash-object` in `goldens.json`); provenance of the opening read-out's step runner. No record of it exists |

The synthetic runs, refs and the wave-97 plan of the open / final CI tests,
and the runs and mirror tree of the probe tests, are built at test time under
`os.tmpdir()`. The 746-line wave-55 watchlist is read from
`fixtures/watchlist-check/` (not copied).
