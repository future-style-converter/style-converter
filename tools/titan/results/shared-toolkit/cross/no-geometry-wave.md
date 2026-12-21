# Closing step — a wave without geometry keys can finish

2026-12-21. Closes `forward-use-chain-2.md` N1 (a plan with zero geometry keys could never reach a verdict) and N2 (the
lane prompt told every lane to get exit 0 from a geometry self-test, which exits 2 for a lane with no probe).

This step was started by an earlier agent that crashed at 01:01 after editing the code and most tests. It wrote no
report, ran no mutants and ran only environment 1. I resumed it. I read every changed file against the design, point by
point, using a pre-step copy of the files as the baseline: the forward-use reviewer's scratch mirror, whose digests equal
the lane notes' FILES digests. Then I finished the missing parts, corrected what departed from the design, ran the
mutation proof and the four environments.

## The design (decided by the orchestrator) and where each point stands

| # | design point | state found after the crash | what I did |
|---|---|---|---|
| 1 | **plan-build.** A plan with zero geometry keys in total (no probe in any lane, no residual specs, so no gating / report / control / withdrawn key) gets `geometryGate.notApplicable = "the plan declares no geometry key: no lane has a geometry probe and the plan names no residual specs"`. It gets no `geometryGate.closingCmd`, and `adjudicate` is rendered without `--geometry` (new default tool `adjudicateNoGeometry`). The report gains one line: `geometry gate: NOT APPLICABLE — 0 geometry keys in this plan (the read-outs record this and do not judge R6)`. Refused (exit 2, nothing written): `notApplicable` set by the data module on a plan that has keys, and a hand-written `adjudicate` that still passes `--geometry` on a zero-key plan. The stage read-outs' `readOut.geometry` command (it could only ever refuse) is not written. A plan WITH keys is unchanged. | **done** (plan_engine.py, plan-build.py). The hand-off check waives `closingCmd` only when `notApplicable` is a non-empty string (`HANDOFF_UNLESS`, the same column as plan-prose's `unless`). | **corrected**: the engine also popped `readOut.geometry` from `stage1Probe.reprobes.*`, a key no tool writes or reads (invented). That dead branch is removed. **finished** tests: residual specs without a probe is NOT a zero-key plan; a keyed plan without `closingCmd` is still refused; `waived()` asked directly (blank / null / bool / dict do not waive); land-units `--check` (throwaway git repo) on the zero-key plan, through a helper factored out of test 12 with no change in behaviour. The wave-55 goldens (tests 8–10: `watchlist.txt` IDENTICAL, `expectations.json` PROJECTION, the frozen differential, the local run) are green. `notApplicable` does not appear in them, because the projection compares every other key. |
| 2 | **The read-outs** (probe stage 1 and 2, final) decide from the plan, checked twice: the flag, and their own count of the plan's keys (`readout-verdict.mjs` `planGeometryKeys` / `geometryApplicability`: every probe's expect ∪ gating ∪ report ∪ withdrawn key, at least 1 per probe, every tally key, and 1 for residual specs). If the flag is set and the count is 0, the gate is not run. Its place in the step list (`--print`: `geometry  SKIP — geometry gate — NOT APPLICABLE: the plan declares no geometry key; R6 is not judged`) and in the record (`## geometry gate — NOT APPLICABLE: …`, with no `R6 exit` / `geometry exit` line) says so. adjudicate runs without `--geometry`, and the title says `no geometry record (R6 not applicable)`. The verdict line says `FINAL READ-OUT HOLDS — R6 not applicable (no geometry key in the plan) · adjudicate exit 0 · union control exit 0 …` or `PROBE READ-OUT HOLDS — stage 1 … · geometry not applicable (no geometry key in the plan)`. These cases are refused (exit 2, the toolkit's usage + one `REFUSED` line, nothing judged or written): the flag set while the plan has keys; zero keys without the flag; a malformed flag; a flag on a plan whose keys cannot be counted; `--geo` given for a zero-key plan; and a `--geometry` that reaches adjudicate through `final.args`. Unchanged: a geometry step that RAN and exited 2 is "did not judge" (UNFINISHED), never skipped. | **done** (readout-verdict.mjs, readout-prepare.mjs, readout-run.mjs) with the unit test and the chain test | **finished**: a chain case for `final.args.adjudicate: ["--geometry", …]` (refused before anything runs), and a header paragraph in readout.mjs that documents the rule. No logic change. |
| 3 | **geometry/gate.py** still refuses 0 keys in scope with exit 2. Only when the plan carries a non-empty `geometryGate.notApplicable` does the line gain `; this plan declares no geometry key: the read-outs skip the gate (R6 not applicable)`. No new exit code and no record. | **done**, with its test (4 rows: flag, no flag, empty flag, non-string flag; exit 2, no `--json` written) | verified only |
| 4 | **plan-prose** renders a plan without `closingCmd` as ``- `geometryGate.closingCmd`: none — the geometry gate does not apply to this wave (<sentence>; the read-outs record R6 as not applicable)``. In `fixtures/plan-prose/plan-keys.json` `closingCmd` becomes required with `"unless": "geometryGate.notApplicable"`, and `notApplicable` is optional (default `""`). | **done**, plan-keys.json regenerated from `plan_keys_doc()` (pinned byte for byte by plan-prose.test.mjs) | **rewrote** the record-block branch: the crashed version printed BOTH lines for a plan holding both keys, and printed a `notApplicable` that was only blanks. It now prints the closing command when one is present (not null), else the sentence. conform() guarantees the sentence is non-empty there. |
| 5 | **Lane workflow.** With `--exp` / `--wave`, `render.mjs` lists the lanes whose plan entry has no geometry probe (key absent, null or `[]`; a non-list is left to the plan's own checks) in `C.noGeometryProbe`, written only when non-empty. Rule (4) of those lanes ends `this lane declares no geometry probe (<plan> lanes["<key>"].geometryProbes is empty), so it owes no geometry self-test.` Lanes with probes keep the wave-55 text byte for byte. The wave-55 differentials A–C (frozen `build-workflow.js` vs render) are green. The self-pin `wave55.build-workflow.gen.js.txt` was re-rendered from `fixtures/wave-workflow/wave55.lanes.json` (the template source it embeds changed; `render --check` matches) and `goldens.json` pins its new sha256 `b3d6ddfd…` / 19392 B. | **done**, both tests present and green (the crash came after the last edit of wave-workflow.test.mjs, which was complete) | verified, including `render --check` of the pin |

## Files changed in this step (sha256 after the step)

```
f678ae260c2bfde80f7fda26be51e38393fd148ef06ee33e6b3c30f92931bc6f  tools/titan/plan/plan_engine.py
1f1360aeb6c63256e70c67d8d017f2dbb2ab6cd369c5ac1b0e8a4b744c65e2ca  tools/titan/plan/plan-build.py
5245b38a4506417c7a87f1d8bd2bb99ad2b89433450a9a12ad7697f959c231bd  tools/titan/plan.test.mjs
6816e3fee7ba622383777af6c24ad65bc137c072968238c8a8ac803b6eadd1ee  tools/titan/plan/plan-prose.py
bb771994d98100f73ac032cde51749d54b92c0eb169f8285328a49bd176894c1  tools/titan/fixtures/plan-prose/plan-keys.json
945256c70da49e82e602054213b14cf9adffc65c670ff82bb73a3c263e6f1950  tools/titan/geometry/gate.py
95acfe451d61aac487eaf1aadfd3669b4e30a1c8ac2899b03600e86f93a0f282  tools/titan/geometry.test.mjs
30e584cff8385d235d2f85ae3d48471a485b9a709a33150da343920206741a1a  tools/titan/readout.mjs                (header comment only)
4f6c451b134bc9a9c48a51d9addae2c10764b8c84e1847b23818e329af106e8d  tools/titan/readout-verdict.mjs
a381a820c8691d62be0aac9e013b4ecec18e758c587b195c8be62e939a4b1909  tools/titan/readout-prepare.mjs
6f7bb0ef6bf153e69ee2b5ce5a33111624a396675b32d507a2efad8e0df45edf  tools/titan/readout-run.mjs
7fea83b9d05c350647326f7e18a759264264296df5ffd7481e26af84cab84a9d  tools/titan/readout.test.mjs
2ae2783546ca2a70f3bffb5f2bcc82a7bcc344706d017658831e9dccf1dd0348  tools/titan/wave-workflow/prompts.mjs
3d44bdecfea9fdebe53a6c7dcad9db14dc4d4500ed50e308a1d390bf49da06e2  tools/titan/wave-workflow/render.mjs
e69b599be21bd09d9e4d133aacd0e75501ba15a4b99ce8db108a4755fe89938d  tools/titan/wave-workflow.test.mjs
44de5520873d6d4f9057a15a14b161592e07c2dada374716e5ba96763dce3d12  tools/titan/fixtures/wave-workflow/goldens.json
b3d6ddfd9ecad16bafb0f4df4194eafcd3cfb357e72568cbb7ebba8f49aa3ae6  tools/titan/fixtures/wave-workflow/wave55.build-workflow.gen.js.txt
```

Unchanged by this step: readout-lib.mjs, readout-paths.mjs, plan-prose.test.mjs, json-intended-diff.py, every
`fixtures/plan/`, `fixtures/readout/` and `fixtures/geometry/` file. That includes `probe97/expectations.json`: the
engine writes a keyed plan byte for byte as before, and the probe-fixture test re-derives it. The regenerated fixtures
were produced from fixture inputs only: plan-keys.json from `plan_keys_doc()`, and the render pin from
`fixtures/wave-workflow/wave55.lanes.json`.

Tests added. All are static top-level tests in the lanes' existing files.

- plan.test.mjs test 13 (`plan-build: a plan with no geometry key is written …`). It covers: the zero-key plan as
  designed; plan-prose `--render record` / `--fill` / `--check`; land-units emit + `--check`; a blank sentence that
  waives nothing; the keyed plan unchanged, and refused by plan-prose without its `closingCmd`; residual specs alone is
  a keyed plan; and three plan-build refusals. Test 11 also gained `HANDOFF_UNLESS` vs plan-keys.json (both ways) and
  direct `waived()` cases.
- readout.test.mjs: `no-geometry (unit)` (the count, the two-way decision, the step-list sentence) and `no-geometry
  chain (local python)`. The chain test feeds plan-build's own output for the key-less synthetic plan into readout
  probe stage 1 and stage 2, and into final, over synthetic runs with real PNGs. Results: HOLDS exit 0 on good runs;
  exit 1 on a broken floor and on a leaking control (probe and final); exit 2 for the two inconsistent plans in all
  three read-outs, with nothing written; `--geo` refused; `final.args` `--geometry` refused. The NOT APPLICABLE
  wording is asserted in the record, in `--print` and on the final line. The fixture plan `PLAN97` of the older tests
  gained one probe, because a plan with no key and no flag is now (by design) refused.
- wave-workflow.test.mjs: `no-geometry lanes: a lane without probes gets the one sentence …`. In all 12 HARD-RULES
  prompts of a 3-lane plan, the lane with a probe is byte-equal to the no-plan render, and the probe-less lanes differ
  only by the sentence. Also `… every geometry self-test command rendered … exits 0 when run`: the rendered L1 command
  runs against copies of the shared gate and exits 0, and the clause the L2 prompt no longer carries would have exited
  2. The forward-use test's plan gives every lane a probe.
- geometry.test.mjs: `refusal (exit 2): 0 keys in scope of a plan that declares no geometry key …`.

## Mutants

Each mutant was applied to its own clone (`cp -cR`) of a mirror of `tools/titan` under my own `mktemp -d`, never in
place. Each mutant is one exact-match replacement, asserted to occur exactly once. The whole named test files were run
with the environment-1 variables. Runner: `no-geometry-wave.mutate.py.txt`. Transcripts with every failing test:
`no-geometry-wave.mutants.txt`. Control (no mutation): 215 tests, 0 fail. **58 mutants, 58 killed.** One survived
the first sweep and was killed after a test was added (B2, see below).

| id | file | mutation | killed by |
|---|---|---|---|
| E1 | plan_engine | flag never written (`GEOMETRY_NA = False`) | plan 13, readout chain |
| E2 | plan_engine | count ignored: probes and keys do not stop the flag (skip taken although keys exist) | plan 3, 8, 9, 10 (forward use, the wave-55 golden and differentials) |
| E3 | plan_engine | residual specs ignored in the zero-key test | plan 13 (residual-only case) |
| E4 | plan_engine | hand-set `notApplicable` on a keyed plan accepted | plan 13 |
| E5 | plan_engine | `closingCmd` still rendered on a zero-key plan | plan 13, readout chain |
| E6 | plan_engine | `--geometry` still passed to adjudicate | plan 13, readout chain |
| E7 | plan_engine | hand-written adjudicate `--geometry` accepted | plan 13 |
| E8 | plan_engine | stage `readOut.geometry` still written | plan 13 |
| E9 / E10 | plan_engine | report line dropped / printed for every plan | E9: plan 13, readout chain · E10: plan 9, 10 (wave-55 differentials), 13 |
| E11 | plan_engine | "not applicable" sentence dropped (`'n/a'`) | plan 13 |
| B1 | plan-build | hand-off check ignores the waiver | plan 13, readout chain |
| B2 | plan-build | `waived()` true for any present value (blank / non-string) | plan 11 (survived sweep 1: the engine never writes such a value, so test 11 now asks `waived()` directly) |
| B3 | plan-build | the no-geometry adjudicate template passes `--geometry` | plan 13, readout chain |
| B4 | plan-build | `HANDOFF_UNLESS` emptied | plan 11, 13 |
| B5 | plan-build | `closingCmd` never checked | plan 13 (keyed plan without closingCmd) |
| P1 | plan-prose | conform ignores the waiver | plan 13 |
| P2 | plan-prose | a blank `notApplicable` waives | plan 13 (blank case) |
| P3 | plan-prose | "does not apply" wording dropped | plan 13 |
| P4 | plan-prose | `closingCmd` back to optional | plan-prose "plan keys (round 4, F1)" (the pin), plan 11, 13 |
| G1–G3 | gate.py | hint dropped / for an empty flag / for a non-string flag | geometry refusal test |
| V1 | readout-verdict | flag ignored | readout unit + chain |
| V2 | readout-verdict | count ignored (flag with keys = not applicable) | readout unit + chain |
| V3 | readout-verdict | zero keys without the flag judged | readout unit + chain |
| V4–V6 | readout-verdict | key-less probe counts 0 / residual specs not counted / tally keys not counted | readout unit |
| V7 | readout-verdict | NOT APPLICABLE wording dropped from the step line | readout unit |
| V8 / V9 | readout-verdict | malformed flag / uncountable plan with the flag accepted | readout unit |
| R1 | readout-prepare | decision ignored: the gate is run on a zero-key plan | readout chain |
| R2 | readout-prepare | inconsistent plan judged | readout chain |
| R3 | readout-prepare | skip taken although keys exist | 24 readout tests |
| R4 / R5 | readout-prepare | `--geometry` not stripped / stripped without its value | readout chain |
| R6 / R7 | readout-prepare | `--geometry` from `final.args` / `--geo` accepted on a zero-key plan | readout chain |
| R8 / R9 | readout-prepare | probe / final step list without the sentence | readout chain (`--print`) |
| R10 | readout-prepare | probe kind not checked | readout chain |
| U1–U5 | readout-run (final) | heading dropped / "R6 not applicable" dropped / verdict via finalVerdict / title names a record / gate run anyway | readout chain |
| U6–U9 | readout-run (probe) | heading dropped / wording dropped / verdict via probeVerdict / gate run anyway | readout chain |
| W1 / W2 | render | no probe-less lane recorded / key written even when empty | wave-workflow (W2 also the wave-55 pin) |
| W3 / W4 | render | non-list read as "no probe" / CLI ignores the plan | wave-workflow |
| W5–W7 | prompts | self-test for every lane / sentence for every lane / wording dropped | wave-workflow |

## The four environments (the seven named test files)

`plan.test.mjs plan-prose.test.mjs readout.test.mjs wave-workflow.test.mjs geometry.test.mjs adjudicate.test.mjs
land-units.test.mjs` — per file 13 · 25 · 48 · 21 · 108, and 33 for adjudicate + land-units (unchanged).

```
1  local inputs:   # tests 248  # pass 248  # fail 0  # skipped 0
2  CI-like:        # tests 248  # pass 99   # fail 0  # skipped 149   (TITAN_PYTHON=/nonexistent: every Python-backed test skips; no gate runs)
2b CI-python:      # tests 248  # pass 225  # fail 0  # skipped 23    (19 cannot import PIL / numpy; 4 local-run goldens: no gate runs)
3  campaign-like:  # tests 248  # pass 243  # fail 0  # skipped 5     (5 local-history goldens: the copy has no .git)
```

The total is unchanged from the post-crash count of 248. This step added assertions only, no top-level tests. Against
the per-lane closing steps: plan 13 (was 12), readout 48 (was 46), wave-workflow 21 (was 19), geometry 108 (was 107).
Machine: macOS Darwin 27, node v22.21.0, bash 3.2, python 3.12.12 (PIL 12.2.0 / numpy 2.4.4), CI-python = a bare 3.12.12
venv.

Hygiene: `GIT_OPTIONAL_LOCKS=0 git status --short | grep -v '^?? tools/titan'` is empty. The ignored-files check (`!!`
under tools/titan) is empty. There is no `__pycache__` or symlink under the owned paths. Nothing was written, linked or
renamed under CAMP. Every piece of scratch went under my own `mktemp -d`. The forward-use reviewer's mirror was only
read, as a baseline. No per-wave file was touched.

## Not done / follow-ups

- `wave-workflow/README.md` (wave-workflow lane, outside this step's files) still describes rule 4 as a self-test for
  every lane. It should get one line: "a lane whose plan entry has no geometryProbes owes no self-test (render with
  --exp / --wave)".
- The plan's `stage1Probe.readOut` / `probeRun.readOut` of a zero-key plan simply lack the `geometry` entry. readout
  renders its own step list and prints the NOT APPLICABLE sentence there. A human who runs the plan's strings by hand
  sees four commands and, in plan-build's report, the NOT APPLICABLE line.

## ORCHESTRATOR REQUESTS

- Test-count stamps: plan.test.mjs 13 (+1 vs its lane note's 12), readout.test.mjs 48 (+2), wave-workflow.test.mjs 21
  (+2), geometry.test.mjs 108 (+1). The total over the toolkit's test files rises by 6.
- `code-paths.txt`: no new file.
