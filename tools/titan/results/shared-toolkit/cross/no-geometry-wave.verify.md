# Independent check of the no-geometry-wave change

2026-12-21. I checked the change described in `cross/no-geometry-wave.md`. It closes N1 and N2 of `cross/forward-use-chain-2.md`.
I did not write the change. Everything ran in my own scratch dir `S` = `$TMPDIR/ngvverify.ZPyY0pPE3g`. Nothing in W was
written except this file, and nothing under CAMP was written, linked or renamed.

## Verdict

**No blocking item.** The design is implemented as described. No attempt produced a false HOLDS, the wave-97 regression
chain still ends HOLDS with the same closing records, the wave-55 goldens reproduce, and the seven named test files are
green in all four environments with equal counts (248).

Two of my five mutants **survived**: X2 and X5 (section 5). The shipped code is correct on both inputs (checked
directly), but no test pins those two branches. These are test gaps, not wrong verdicts, so they are listed as minors.

The 17 sha256 digests in the report's "Files changed" block all match W (`shasum -c`), so the files I tested are the
files the report describes.

## How the mirror was built

- `S/m` holds a `cp -cR` copy of `W/tools/titan`, W's `package.json` and `tools/package.json`, and a link to W's
  `node_modules`, which is only read.
- The author inputs came from the forward-use reviewer's mirror. That mirror was read, never written. The inputs are
  `plan.json` (only `sharedRoot` changed), `lanes.txt`, `expectations.txt`, `decisions.txt`, `probe-decisions/`
  (`reverted.json` reset to `[]`), `landing.tables`, `lanes.json`, `alpha.geometry.py`, `residual_specs.py`,
  `readout.json`, the snapshot args and note, and the lane dirs. Apart from run ids they equal
  `fixtures/plan/synthetic/*` (I diffed them).
- Runs and refs are synthetic. They were written by that reviewer's `world.mjs` from `spec.json`, as runbook §6
  describes. `S/m` is a `git init` repo with a local identity. `cells.mjs dump` ran first (runbook step 1).
- The chain is the reviewer's `chain.sh`, which follows runbook steps 2, 4, 5, 6, 12, 8, 10, 11, 14 and 15. Every
  input a step reads is a file an earlier tool wrote.
- Harness note, not a toolkit defect: `chain.sh` builds the PLAN.md skeleton from `plan-prose --render '?'` BEFORE it
  emits the landing manifest. On a fresh plan dir it therefore gets no block list, and the first `--fill` refuses with
  exit 2 ("blocks missing"). Re-running in the runbook's order (manifest at step 4, PLAN.md at step 5) gives the results
  below.

## 1. Zero-key wave (`S/mv3`: both lanes `geometryProbes: []`, no `residualSpecs`)

| step | result |
|---|---|
| plan-build `--wave 97 --out $P` | exit 0. Report line 17: `geometry gate: NOT APPLICABLE — 0 geometry keys in this plan (the read-outs record this and do not judge R6)`. The plan has `geometryGate = {"notApplicable": "the plan declares no geometry key: …"}` and no `closingCmd`. `adjudicate` has no `--geometry`. `stage1Probe.readOut` / `probeRun.readOut` keys are `order, records, abDiff, score, floors, controls` (no `geometry`) |
| land-units `--emit-manifest` / `--check` (throwaway clone) | exit 0 / exit 0, `0 error(s), 1 warning(s) — landable` |
| plan-prose `--fill` / `--check` | `21 blocks rendered`, exit 0 / `HOLDS`, exit 0. PLAN.md says ``geometryGate.closingCmd`: none — the geometry gate does not apply to this wave (…; the read-outs record R6 as not applicable)`` |
| render.mjs `--wave 97 --out`, run under stub-harness | exit 0. Both lanes, all 4 prompts each: the "owes no geometry self-test" sentence, 0 self-test commands |
| readout open | exit 0 |
| readout probe `--stage 1` / `--stage 2` | exit 0. The record has `## geometry gate — NOT APPLICABLE: the plan declares no geometry key; R6 is not judged`. The last line is `PROBE READ-OUT HOLDS — stage 1 wave97-pre · floors exit 0 · controls exit 0 · geometry not applicable (no geometry key in the plan)` (stage 2 likewise) |
| readout final | exit 0. The title says `no geometry record (R6 not applicable)`, the record has the same `## geometry gate — NOT APPLICABLE` heading, and there is no `R6 exit` line. The last line is `FINAL READ-OUT HOLDS — R6 not applicable (no geometry key in the plan) · adjudicate exit 0 · union control exit 0` |
| `--print` (final, probe 1) | `geometry  SKIP — geometry gate — NOT APPLICABLE: the plan declares no geometry key; R6 is not judged` |
| the plan's `adjudicate` as written | `ADJUDICATION: R1–R5 hold`, exit 0 |
| **broken floor** (`S/mv3f`: a1 ios = 0.93 / fail in pre, probe and final) | probe 1: `PROBE READ-OUT FAILS — … floors exit 1 … geometry not applicable …`, **exit 1**. Probe 2: likewise, exit 1. Final: `FINAL READ-OUT FAILS — R6 not applicable (…) · adjudicate exit 1 · union control exit 0`, **exit 1** |

## 2. Attempts at a false pass (none printed HOLDS)

| attempt | probe 1 | probe 2 | final | other tools |
|---|---|---|---|---|
| A: keyed plan + `geometryGate.notApplicable` added by hand to expectations.json | exit 2, nothing written: `inconsistent: geometryGate.notApplicable is set, but the plan declares 3 geometry key(s)` | same | same | gate.py judges normally (exit 0, record written: the keys exist). plan-build with the flag set in the data module: exit 2 `REFUSED — the data module sets geometryGate.notApplicable, but the plan declares 1 geometry probe(s) / 2 key(s) …`, expectations.json unchanged |
| B: zero-key plan with the flag removed | exit 2, nothing written: `the plan declares no geometry key, but geometryGate.notApplicable is not set` | same | same | gate.py exit 2, no hint (no flag). plan-prose `--check` exit 2: `required key(s) missing: geometryGate.closingCmd` |
| B2: zero-key plan with flag `"   "` | exit 2 `must be a sentence (a non-empty string)` | same | same | — |
| C: keys, geometry step forced to exit 2 (residual_specs.py deleted) | `PROBE READ-OUT UNFINISHED — … geometry exit 2`, exit 2 | same | `FINAL READ-OUT UNFINISHED — the geometry gate exit 2: …`, exit 2 | — |
| C2: keys, the lane's probe script exits 2 | `FAILS … geometry exit 1`, exit 1 | same | `FAILS — R6 (geometry gate) exit 1`, exit 1 | gate: `SELF-CHECK FAILED`, both keys UNMEASURED (by design, the gate's differential test 28) |
| D: L1 has a probe, L2 has none (the base plan). The final picture is wrong for L1's gating key, the score passes | `FAILS … geometry exit 1`, exit 1 | same | `FAILS — R6 (geometry gate) exit 1 · adjudicate exit 0 · union control exit 0`, exit 1 | the gate ran and judged L1 (`[A] a1 ios FAIL [GATING -> revert U1-ios]`, `[A] a2 ios PASS`) |
| zero-key + `--geo <a record>` | — | — | exit 2 `declares no geometry key (geometryGate.notApplicable): there is no geometry record to give` | — |
| zero-key + `final.args.adjudicate: ["--geometry", …]` | — | — | exit 2 `step adjudicate passes --geometry, but the plan … declares no geometry key` | plan-build with a hand-written `adjudicate … --geometry`: exit 2, plan unchanged |
| gate.py on the zero-key plan | — | — | — | exit 2, no `--json` written. Stdout: `REFUSED — 0 keys in scope … that is not a pass; this plan declares no geometry key: the read-outs skip the gate (R6 not applicable)` |

## 3. Lane prompts (base plan: L1 with a probe, L2 without)

render.mjs `--lanes $P/lanes.json --wave 97` was evaluated under `fixtures/wave-workflow/stub-harness.mjs` (8 agent
prompts).

- L1: 4 of 4 prompts carry the self-test command. There is exactly one distinct command: `gate.py wave96-final --exp …
  --residual-specs … --base wave97-open --lanes L1 --self-test`.
- I ran it as rendered, from another cwd: **exit 0**, `self-test: HOLDS — 0 violation(s)`.
- L2: 0 of 4 prompts contain any `gate.py` or `--self-test`. All 4 carry `… geometryProbes is empty), so it owes no
  geometry self-test`.
- Zero-key plan: no prompt holds a self-test command, so there is nothing to run.

## 4. Regression

**The wave-97 chain on the keyed plan** (`S/m`): plan-build 0, land-emit 0, prose-fill 0 (21 blocks), prose-check HOLDS,
render 0, land-check landable, open 0, probe 1 / probe 2 HOLDS (geometry exit 0), final `FINAL READ-OUT HOLDS — R6
(geometry gate) exit 0 · adjudicate exit 0 · union control exit 0`. The plan's closingCmd, scoreOfRecord, scoreReadout
and adjudicate as written all exit 0.

I compared the records with the reviewer's own run of the runbook (its `m/…/wave97-gate`):

- **Byte-identical:** `adjudicate-final.txt`, `control-final-union.json`, `control-final-union.txt`,
  `prediction-cells.txt`, `probe-readout.txt`, `probe-to-final.txt` (the six closing records), plus
  `sections.status.txt`, `geometry-final.json`, `geometry-final.out.txt`, `score-final.json` and
  `score-final.movers0005.json`.
- **Equal after replacing the mirror path:** `red-square-census.txt`.
- **Differ only in the `json →` output path** (my `--out` dir instead of the gate dir): `score-final.movers0.txt` and
  `score-final.txt`.

**The wave-55 goldens**, reproduced by hand in `S/m`:

- plan-build golden invocation (`--runs-root` = CAMP runs, `--out` scratch): exit 0.
  - `watchlist.txt` is IDENTICAL to the tracked record (44148 B).
  - `expectations.json` equals the record outside `generatedWith`. This is the contract's PROJECTION; byte identity is
    not expected there. It has no `notApplicable` key.
- plan-prose: `--check --wave 55 --prose fixtures/plan-prose/wave55.prose.json` exits 0, and its stdout equals
  `wave55.check.expected.txt` byte for byte. All **36/36** blocks of the tracked `wave55-plan/PLAN.md`, rendered one by
  one with `--render`, are byte-equal.
  - Without `--prose`, `gen:record` differs in one heading line. Expected: wave 55's plan has no `planProse`, so the test
    passes the fixture.
- wave-workflow: `render --check` of the pin `wave55.build-workflow.gen.js.txt` exits 0 (sha256 `b3d6ddfd…`, as
  `goldens.json`). The A–C differentials and the readout wave-55 goldens are inside the test files below.

**The seven test files in the four environments.** Files: `plan.test.mjs plan-prose.test.mjs readout.test.mjs
wave-workflow.test.mjs geometry.test.mjs adjudicate.test.mjs land-units.test.mjs`.

```
1  local inputs:  # tests 248  # pass 248  # fail 0  # skipped 0
2  CI-like:       # tests 248  # pass 99   # fail 0  # skipped 149
2b CI-python:     # tests 248  # pass 225  # fail 0  # skipped 23   (19 no PIL/numpy; 4 local-run goldens: no gate runs)
3  campaign-like: # tests 248  # pass 243  # fail 0  # skipped 5    (5 commits not in the copy: no .git)
```

These numbers equal the report's. Machine: macOS Darwin 27, node v22.21.0, python 3.12.12 (CI-python = the bare 3.12.12
venv).

## 5. My own mutants

Method:

- Each mutant was applied to its own `cp -cR` of a mirror of `tools/titan` under `S`, as one exact-match replacement
  asserted to occur exactly once.
- Tests ran in environment 1, from the mirror.
- Control (no change): readout + wave-workflow + plan-prose, 94 tests, 0 fail.

| id | file | mutation | result |
|---|---|---|---|
| X1 | readout-verdict.mjs | `flagSet && n > 0` → `n > 1` (a plan with exactly 1 key + the flag reads as not applicable) | **killed**: readout 47 (unit), 48 (chain) |
| X2 | readout-verdict.mjs | `!flag.trim()` → `!flag` (a blank `"   "` sentence counts as a flag) | **SURVIVED** (48 tests, 0 fail). The real code refuses `"   "` (attempt B2), but no test feeds a blank-but-non-empty flag to the read-outs |
| X3 | wave-workflow/render.mjs | `probes.length === 0` → `<= 1` (a lane with one probe treated as probe-less) | **killed**: wave-workflow 4, 13, 20, 21 |
| X4 | readout-prepare.mjs | `kind !== 'open'` → `kind === 'final'` (the probe read-outs skip the applicability decision) | **killed**: readout 48 |
| X5 | plan/plan-prose.py | `r_record`: `gg.get('closingCmd') is not None` → `not gg.get('notApplicable')` (a plan holding both keys prints the sentence instead of its closing command) | **SURVIVED** (plan-prose + plan, 38 tests, 0 fail). The real code prints the closing command for a keyed plan with a hand-added flag (checked on attempt A's plan), but the "both keys" case the report says it rewrote is not pinned |
| X6 (extra) | readout-prepare.mjs | the skip text replaced by `geometry gate skipped` | killed: readout 48 |
| X7 (extra) | readout-run.mjs | probe verdict text for NA becomes `geometry exit 0` | killed: readout 48 |

5 mutants of my own: 3 killed, 2 survived. Plus 2 extra, both killed.

## Minors (not blocking)

- m1. **Test gap (X2).** No test feeds the read-outs a whitespace-only `geometryGate.notApplicable`. Suggested pin: in
  `no-geometry (unit)`, `geometryApplicability({…zero-key, geometryGate: {notApplicable: '   '}})` has a problem.
- m2. **Test gap (X5).** plan-prose's `r_record` for a plan holding both `closingCmd` and `notApplicable` is not pinned.
  plan-build never writes such a plan and the read-outs refuse it, so this only affects a hand-edited plan. Suggested
  pin: `--render record` on such a plan prints the closing command and not the sentence.
- m3. gate.py's not-applicable hint goes to stdout only. Stderr carries the short `REFUSED — 0 keys in scope …` line
  without it. This matches the design ("the line gains …", the gate's existing two-stream print), but someone reading
  only stderr does not see where R6 went.
- m4. Already in the report's follow-ups: `wave-workflow/README.md` still describes rule 4 as a self-test for every
  lane.

## Hygiene

- `GIT_OPTIONAL_LOCKS=0 git -C W status --short | grep -v '^?? tools/titan'` prints nothing.
- `git status --short --ignored -- tools/titan | grep '^!!'` prints nothing.
- All scratch is under `S`, including camp-sim's copy at `S/camp`.
- The forward-use reviewer's mirror was only read. No process other than my own was touched.
