# Forward use, second pass: wave 97 re-walked through the whole toolkit, tool output → next tool

Reviewer lens: "Second pass: can a wave that does not exist yet use it end to end?" (2026-12-20, final round).

Everything ran in my own scratch mirror `M` (under `mktemp -d`). Nothing in W was written except this file. Nothing
under CAMP was written, linked or renamed (CAMP was read only through `TITAN_*` and camp-sim.sh's own copy).
`GIT_OPTIONAL_LOCKS=0 git -C W status --short | grep -v '^?? tools/titan'` prints nothing. There are no symlinks at the
top of W or of `W/tools/titan`.

## Short answer

- **All five hand-offs from the first pass (F1–F5) and the three verdict items are closed.** I re-ran each one with
  only files the tools themselves wrote as the next tool's input. No key was added by hand and no helper script was
  written. The plan plan-build writes goes straight into plan-prose (21 blocks, `--check` HOLDS) and into
  `land-units.sh --check` (0 errors, landable). land-units' own `"deliveryContract": null` manifest renders. The
  probe read-out is a mode of `readout.mjs`.
- **Two new SERIOUS items (both major), both found in hand-offs the first pass could not reach:**
  - **N1: a wave with no geometry keys can never reach a verdict.** plan-build accepts the plan, but the gate refuses
    "0 keys in scope". So `readout.mjs final`, `readout.mjs probe --stage 1/2` and the plan's own `adjudicate`
    command all exit 2, every time.
  - **N2: the lane workflow asks every lane for a geometry self-test that must exit 0.** A lane with no geometry probe
    gets exit 2 from that command. The plan lane's own synthetic L2 is such a lane.
- **Plans with one lane, with three lanes, a lane with no predictions and a wave with no A/B arms all go through the
  whole chain.** The runs I simulated decide the verdicts, and the tools reach them correctly.
- **The three test environments are green** with the same count, `# tests 514`, over the 21 toolkit test files.

## 1. F1–F5 and the verdict items: closed or not

`M` = my mirror; commands run with cwd = `M` and no `TITAN_*` variable. `PY=/opt/homebrew/bin/python3.12 -B`,
`P=tools/titan/results/wave97-plan`, `G=tools/titan/results/wave97-gate`.

| item | status | command (as run) and what it printed |
|---|---|---|
| F1 plan-build → plan-prose | **closed** | `$PY tools/titan/plan/plan-build.py --wave 97 --out $P > $P/plan-build.out.txt` exit 0. Then `$PY tools/titan/plan/plan-prose.py --fill --wave 97` gives "21 blocks rendered", exit 0, and `--check --wave 97` gives HOLDS, exit 0. The PLAN.md skeleton was built from the block list that `--render '?'` prints, plus the hand-written §9 row and lane headings that `--check` asks for. Same result under python 3.9.6 (`/usr/bin/python3`): plan-build output equals 3.12's apart from `generatedWith`, and `--check` HOLDS |
| F1 plan-build → land-units | **closed** | `bash tools/titan/land-units.sh --tables $P/landing.tables --manifest $P/landing-manifest.json --exp $P/expectations.json --root <git clone of M under mktemp> --check` prints "2 plan revert units (+ 1 contingency) agree with the table: lane dirs, unit names, revertOrders" and "0 error(s) … landable", exit 0. No `dir` key was added by hand: `lanes.<id>.dir` comes from the lane data module, as plan-build now requires |
| F2 null deliveryContract | **closed** | `land-units.sh --emit-manifest` writes `"deliveryContract": null` (line 20 of the manifest). plan-prose `--fill` and `--check` on that manifest both exit 0 |
| F3 uncovered gained cell | **closed** | `node tools/titan/corpus-snapshot.mjs $G/score-final.movers0005.json $G/snapshot.note.txt tools/titan/results/corpus-v6-22.json --args $G/snapshot.args.json`. No review: `NO CELL REVIEW`, exit 2. `{"gained":{}}`: `UNREVIEWED GAINS … 1 of the 1 gained cells … "sec-a/a1.html ios"`, exit 2. A review of wave97-probe: `CELL REVIEW NOT FOR THIS RUN`, exit 2. A full review: written, `gained 1 … degenerateGains 0`, exit 0 |
| F4 reproduce line | **closed** | the written snapshot's `reproduce` ends `adjudicate with node tools/titan/adjudicate.mjs <score.json> --exp tools/titan/results/wave97-plan/expectations.json --geometry tools/titan/results/wave97-gate/geometry-final.json` |
| F5 stage read-out runner | **closed** | `node tools/titan/readout.mjs probe --data $G/readout.json --wave 97 --stage 1`, then `--stage 2`. Both print `PROBE READ-OUT HOLDS — … floors exit 0 · controls exit 0 · geometry exit 0`, exit 0, and write 8 records each under `$G/stage1/wave97-pre/` and `$G/stage2/wave97-probe/`. `--print` lists the plan's five readOut commands |
| V1 a run by path = the same run by id, through geometry → adjudicate → readout | **closed** | (a) `readout final` with `final.cur` = `tools/titan/runs/wave97-final`, then = `$M/tools/titan/runs/wave97-final/`, and with `final.pre` = an absolute path: HOLDS, exit 0 each time. score-final.json, geometry-final.json, adjudicate, control, probe-readout and prediction-cells are byte-equal to the run named by id. Only the census label differs (by design: a path is printed as typed). (b) `gate.py tools/titan/runs/wave97-final --wave 97 --base $M/tools/titan/runs/wave97-open --json …` writes `run wave97-final, base wave97-open`. adjudicate takes it next to an id-made score record (R1–R5 hold, exit 0). (c) A score record made with two paths gives prev/cur `wave97-open wave97-final`, and adjudicate and probe-readout both accept it |
| V2 a run compared with itself is refused | **closed** | control-check id/id and id/path: `REFUSED — … are the same run dir`, exit 2. gate.py with `--base` = the run's own path: "is the run itself", exit 2. adjudicate on a `wave97-open → wave97-open` record: `SAME RUN …`, exit 2. probe-readout on a self record: `SELF: …`, exit 2. corpus-snapshot with args `run` = `WAVE97-OPEN`, `base` = `wave97-open`: refused, exit 2. readout open (`prev` given as a path to cur), final (`cur` given as the base's path) and probe (`--run` = the base's path): `REFUSED — … are the same run dir`, exit 2. ab-diff and review-sheets on a self pair exit 0, which is correct: they are readers and give no verdict |
| V3 readout refuses records of another run | **closed** | Reading out `cur=wave97-probe` with `--score` / `--geo` taken from wave97-final: each one is refused ("is a record of wave97-open → wave97-final, but this read-out is of wave97-open → wave97-probe"), exit 2. A stale **band record** next to a correct `--score` is refused too. A `--geo` record that was made with a PATH for wave97-final is refused for wave97-probe. With the run's own records the read-out HOLDS, exit 0 |

## 2. SERIOUS (new)

### N1 — a wave with no geometry keys cannot reach a verdict (major; owners geometry + readout, and plan-build accepts the plan)

Repro (variant `v3` of the mirror): the main plan data with both lanes' `geometryProbes: []` and no
`geometryGate.residualSpecs`. Every step is a tool's own output fed to the next.

| step | result |
|---|---|
| `plan-build.py --wave 97 --out $P` | exit 0; report line `geometry keys: 0 = gating 0 + report 0 + control 0 + withdrawn 0; … probes 0`; the plan still renders `geometryGate.closingCmd` and an `adjudicate` command with `--geometry` |
| plan-prose `--fill` / `--check`; land-units `--emit-manifest` / `--check`; render.mjs | all exit 0 |
| `readout.mjs probe --stage 1` / `--stage 2` | `PROBE READ-OUT UNFINISHED — … floors exit 0 · controls exit 0 · geometry exit 2`, exit 2 |
| `readout.mjs final --data $G/readout.json --wave 97` | `FINAL READ-OUT UNFINISHED — the geometry gate exit 2: no reader runs on a record this read-out did not produce`, exit 2 |
| the plan's `geometryGate.closingCmd` as written | exit 2: `REFUSED — 0 keys in scope (lanes all, sections all): nothing was gated, and that is not a pass` (gate.py:260) |
| the plan's `adjudicate` as written | exit 2: `cannot read geometry JSON …/geometry-final.json: ENOENT` |
| `adjudicate.mjs $G/score-final.json --wave 97` (without `--geometry`) | `ADJUDICATION: R1–R5 hold`, exit 0. The verdict exists, but readout has no way to reach it |

readout-run.mjs:106 stops the closing read-out whenever the gate's counted exit is 2. The probe kind counts it as
"did not judge". Neither `--geo` nor a `tools` override is a way out: `--geo` needs an existing JSON record, and no
tool writes one for "no keys". The gate's refusal is right for a gate asked to judge keys it does not have. The broken
part is the hand-off: plan-build writes a plan that gate.py, and therefore readout, will never close, and nothing
warns before the closing gate. Plausible for a real wave: an instruments-only or wire-only wave, where every lane is
like the synthetic L2.

Possible fixes: readout skips R6 (recording "no geometry keys in this plan") when the plan's lanes declare no probe;
or plan-build refuses or warns on a zero-key plan; or gate.py writes a well-formed "0 keys, nothing to gate" record
with its own exit code, which readout reads as not-applicable.

### N2 — the lane workflow tells a lane with no geometry probe to get exit 0 from a gate self-test that exits 2 (major; owner wave-workflow)

`render.mjs --lanes $P/lanes.json --wave 97 --out $P/build-workflow.gen.js` gives exit 0, and `--check` matches.
Evaluated under `fixtures/wave-workflow/stub-harness.mjs`, the generated script puts this hard rule (4) into every
lane's prompt (prompts.mjs:75):

`… re-run your lane's geometry probe(s) on wave96-final as a self-test (`/opt/homebrew/bin/python3.12 -B <M>/tools/titan/geometry/gate.py wave96-final --exp <M>/…/expectations.json --residual-specs <M>/…/residual_specs.py --base wave97-open --lanes L2 --self-test`, exit 0: every GATING key FAILS today, every CONTROL key PASSES)`

I ran it as rendered, from another cwd. L1 gives `self-test: HOLDS`, exit 0. **L2 gives `REFUSED — 0 keys in scope
(lanes L2, sections all)`, exit 2.** L2 here is the plan lane's own synthetic lane, `geometryProbes: []`. The same
happens to L3 of the three-lane variant and to both lanes of N1. A builder agent cannot meet the rule as written, and
its skeptic would report verification as owed. Wave 55 never met this case: all seven of its lanes had probes (2, 2,
1, 2, 3, 1, 2). With `--wave`/`--exp` the renderer already reads the plan (`crossCheckPlan`), so it could leave the
clause out, or reword it, for a lane whose plan entry has no `geometryProbes`.

## 3. Hand-offs the first pass could not reach

| case | how | result |
|---|---|---|
| plan with ONE lane and no A/B arms (`v1`) | lanes.txt with L1 only, `ARMS = []`, tables with one ORDER row, lanes.json with one lane | plan-build, plan-prose (18 blocks, HOLDS), land-units emit / check (landable), render (`1 lanes`), open, probe 1 / probe 2 HOLDS. final **FAILS**: R5 "must-not-move cells 16, moved 1" and union control "1 capture … outside the carriers". Both are correct: the simulated final run still changes b1 android, and in this variant no lane owns that cell. `ab-arms.sh` with an arms file that has only a comment: `REFUSED (1): no arm in …`, exit 2 (correct: a wave with no arms runs no arm; nothing else reads arms) |
| plan with THREE lanes, the third with no predictions, carriers, probes or stage sections (`v2`) | L3 gamma, one revert unit with no captures; a landing row for it | every step exit 0. plan-prose 24 blocks HOLDS, land-units landable, final HOLDS, the plan's adjudicate R1–R5 hold. N2 applies to L3 |
| a wave with no geometry keys (`v3`) | — | N1 |
| each run named once by id and once by PATH | control-check, ab-diff, score-gate, gate.py (run and base), residual_cli, adjudicate `--base`, readout open / probe `--run` / final `cur` + `pre`, watchlist-check, cells lookup / dump, review-sheets, cell-census red-square / frame-ink, lanekit cells / docs | same verdicts and same records. The only bytes that differ are a run echoed as typed (control-check `post`, the ab-diff header, the census label), all by design. Runs that take ids only: probe-readout `--base` (documented `<run-id>`) and corpus-snapshot args `run`. Both refuse a path with exit 2, worded as `ORDER: …` (minor m3). plan.json and lanes.json validate ids |
| a run held only in `--runs-root` | `readout probe … --run wave97-repro --runs-root <alt>` | the gate refuses, exit 2 ("not a run the probes can read … pass a --tree-root whose tools/titan/runs holds this run"), so the probe read-out is UNFINISHED, exit 2. Documented in the geometry note; one clean line |
| `--sections` override | `readout probe --stage 2 --sections sec-a` | HOLDS; the sec-b key prints NOT PROBED |
| a stage-1 revert | `reverted.json` row → plan-build in place → consumers | details in step 23 of the runbook. Every consumer reacts as the first pass reported |
| notes' CLI lines run as written | plan-build "Golden invocation" (python3 = 3.9, `--runs-root <CAMP runs>`, `--out` scratch) | exit 0; `watchlist.txt` IDENTICAL to the tracked wave-55 one. Every other CLI line I used ran as documented, except the doc drift in m4 |

## 4. Minors (new: 4)

- m1 (wave-workflow) `render: wrote … (wave 97, 1 lanes)`: no singular form (render.mjs:299).
- m2 (plan-build) the refusal before the cells snapshot exists prints the plan dir RESOLVED
  (`/private/var/…/wave97-plan/cells-wave96-final.json`), not as typed. The suggested command next to it is correct.
- m3 (probe-readout, cells-snapshot) a run given as a path where an id is required (probe-readout `--base`, the
  snapshot args `run`) is refused with an `ORDER:` message ("the probe read needs tools/titan/runs/wave97-open FIRST
  …"), which reads like a wrong run order instead of "give an id". The refusal is safe (exit 2).
- m4 (build-hash note) the CLI section says ab-arms calls `bash "$HASHER" "<label>" --out "$HASHES" --root "$ROOT"`,
  but ab-arms.sh's help and its code pass `--code-paths <file>` as well.

Known items still open (not re-counted): plan-prose's header still says the cells file is "written by
`snapshot-cells.mjs`" (first pass m1, in every PLAN.md). Four cell spellings (first pass m2): the review-sheets index
prints `css/sec-a/a1.html [ios]`, a key that corpus-snapshot refuses (safely, `UNREVIEWED GAINS`). The land-units busy
guard (first pass m12): other agents' short-lived `ab-arms*.sh` / `gate-driver.sh` stubs blocked the landing in my
mirror until I put a `pgrep` shim on PATH, as the self-test does. The geometry label "residual (round 6)". code-paths.txt
lacks the four readout split files (readout ORCHESTRATOR REQUEST 1, pending). `json-intended-diff --appends-only`
answers NO after any decision regeneration (first pass m7).

## 5. Test environments (all 21 toolkit test files)

| environment | result |
|---|---|
| local inputs (`TITAN_RUNS_ROOT`/`TITAN_TREE_ROOT` = CAMP) | `# tests 514`, pass 514, fail 0, skipped 0 |
| CI-like (`env -u … TITAN_PYTHON=/nonexistent`) | `# tests 514`, pass 310, fail 0, skipped 204 |
| campaign-like (camp-sim.sh) | `# tests 514`, pass 504, fail 0, skipped 10. All 10 skips are "not a git checkout / commit not in this clone", plus one "has no fixtures/" |

Machine: macOS (Darwin 27), node v22.21.0, bash 3.2, python 3.12.12 with PIL 12.2.0 / numpy 2.4.4, python 3.9.6 at
`/usr/bin/python3`.

## 6. What I bent, and what I could not check

- `--live` was passed twice, to `land-units.sh` (the landing) and `ab-arms.sh --dry-run`, both with `--root` = `M`.
  `M` is a `git init -q -b main` repository under my `mktemp -d`, with a local identity and no link to W or CAMP.
  `M/node_modules` is a link to W's node_modules, which is read only.
- Simulated devices (unavoidable): synthetic runs and refs written by a 40-line generator using sharp, stub `adb` /
  `xcrun` scripts, and a fake apk / .app under `M/apps/**/build/`. The cell review, lane patches + notes, arms file,
  plan data modules, landing tables, lanes.json, readout.json, snapshot args and note, PLAN.md hand-written sections,
  the lane's geometry probe and residual specs are author-written data that the notes document. None of them is a key
  added to a tool's output.
- `ab-arms.sh --dry-run` stopped at `section sec-a is not one of gate-driver.sh's corpus sections`. This is the real
  gate driver's `--plan` refusing my synthetic section names, which is correct. Every other precondition (root, the
  `--against` corpus-launch block, the revert check) printed no refusal. A rehearsal that needs DRY RUN OK must name
  sections from gate-driver.sh's DEFAULT_SECTIONS.
- Not run: anything on devices; `ab-arms.sh --run`; the real adb / xcrun; the third clause of `beforeEveryDeviceRun`;
  the workflow under the real Workflow tool (only under the stub harness); CI itself (ubuntu, GNU userland, bash 5,
  LANG=C.UTF-8, no PIL). Its test count and skip shape were only reproduced on macOS with `TITAN_PYTHON=/nonexistent`.

## 7. Runbook — the chain exactly as I ran it

Conventions: cwd = the tree root, in bash. `PY="/opt/homebrew/bin/python3.12 -B"` (the plan's `interpreter`),
`P=tools/titan/results/wave97-plan`, `G=tools/titan/results/wave97-gate`. The tree holds its own `tools/titan/runs/`
and `tools/wpt/refs/`, and no `TITAN_*` variable is set. Exit codes follow the toolkit rule: 0 computed / holds; 1 the
tool's own verdict (a rule failed); 2 it could not judge (refusal, bad input, failed child, unplanned error), with one
line on stderr. Author-written inputs: `$P/plan.json` + `lanes.txt` / `expectations.txt` / `decisions.txt`,
`$P/probe-decisions/*.json`, `$P/landing.tables`, `$P/lanes.json`, a lane's probe script and residual specs module,
`$G/readout.json`, `$G/snapshot.args.json` + note, `$G/final/cell-review.json`, `$G/arms-final.txt`, PLAN.md's
hand-written sections.

1. **Cells snapshot of the run of record.** `node tools/titan/cells.mjs dump wave96-final --json $P/cells-wave96-final.json`
   - reads: the run of record's manifests
   - writes: the snapshot
   - exit: 0 done; 2 unknown run or unwritable output.
   - plan-build without it: exit 2, naming this command.
2. **The plan.** `$PY tools/titan/plan/plan-build.py --wave 97 --out $P > $P/plan-build.out.txt`
   - reads: `$P/plan.json` and its modules, the probe decisions, the cells snapshot, `tools/titan/code-paths.txt`
   - writes: `$P/expectations.json`, `$P/watchlist.txt`; the report on stdout (plan-prose reads it)
   - exit: 0 written; 1 `PLAN REFUSED` (a plan check); 2 refusal, nothing written.
3. **A lane's geometry probe.** `$PY $P/alpha.geometry.py wave97-open` (and `-pre`, `-final`)
   - reads: the run's captures
   - writes: stdout (the `GEOMETRY OK` / `WRONG` / `MISSING` line protocol)
   - exit: 1 only when a self-check line was WRONG.
4. **Landing manifest.** `bash tools/titan/land-units.sh --tables $P/landing.tables --manifest $P/landing-manifest.json --emit-manifest`, then `--tables $P/landing.tables --print-order`
   - reads: the tables
   - writes: the manifest
   - exit: 0; 1 an ORDER / CONSTRAINTS rule; 2 refused.
5. **PLAN.md.** Author the skeleton:
   - get the block names from `$PY tools/titan/plan/plan-prose.py --render '?' --wave 97` (it exits 2 and lists them)
   - write one `<!-- gen:NAME (plan-prose.py; do not edit by hand) -->…<!-- /gen:NAME -->` per block, plus the `### L<n> · <name>` headings and a §9 row per `planDecisions` id

   Then `$PY tools/titan/plan/plan-prose.py --fill --wave 97` and `… --check --wave 97`.
   - reads: the plan, the cells snapshot, `plan-build.out.txt`, `landing-manifest.json`, `PLAN.md` (all beside the plan)
   - writes: PLAN.md (`--fill` only)
   - exit: 0 written / HOLDS; 1 violations; 2 usage or unrenderable input.
6. **Lane workflow.** `node tools/titan/wave-workflow/render.mjs --lanes $P/lanes.json --wave 97 --out $P/build-workflow.gen.js`, then `--check $P/build-workflow.gen.js`
   - reads: lanes.json and the plan (cross-check)
   - writes: the Workflow script
   - exit: 0; 1 drift (`--check`); 2 usage, invalid lanes or plan mismatch.
   - Note N2 for lanes without probes.
7. **Installed-build hash** (per launch, devices up). `bash tools/titan/build-hash.sh "wave97-open corpus launch (opening gate, launch 1)" --out $G/build-hashes.txt`. Env: `TITAN_DEVICE_POOL_DIR`, `ADB`, `XCRUN`.
   - reads: the tree's code status, the built apk / .app, the installed ones
   - writes: the block, on stdout and appended to `--out`
   - exit: 0 both MATCH; 1 a MISMATCH or missing side; 2 refusal.
   - Same for `wave97-pre … (stage-1 probe, launch 1)`, `wave97-probe … (stage-2 probe, launch 1)`, `wave97-final … (closing gate, launch 1)`.
8. **Opening read-out.** `node tools/titan/readout.mjs open --data $G/readout.json --no-plan` (`--print` first shows the 5 steps)
   - reads: `open.prev` / `open.cur` / `open.watch` from the data
   - writes: `$G/sections-open.status.txt`, `score-open.{json,txt}`, `score-open.movers0.{json,txt}`, `control-open.{json,txt}`, `watchlist-check.wave97-open.txt`
   - exit: the worst counted step exit; 2 means UNFINISHED.
9. **The plan's extra opening command.** `node tools/titan/watchlist-check.mjs --run wave97-open --watch $P/watchlist.txt`
   - exit: 0 all matched; 1 unmatched; 2 refusal.
10. **Stage-1 probe read-out.** `node tools/titan/readout.mjs probe --data $G/readout.json --wave 97 --stage 1`
    - reads: the plan's `stage1Probe` (run, sections), its `base`, the watchlist
    - writes: `$G/stage1/wave97-pre/{abdiff.txt,score.json,score.movers0.txt,floors.txt,controls.{json,txt},geometry.{json,txt}}`
    - exit: 0 HOLDS (floors, controls and geometry all 0); 1 FAILS; 2 UNFINISHED or refused.
    - `--run <id|path>` / `--sections a,b` override the stage object; `--out` moves the records.
11. **Stage-2 probe read-out.** the same with `--stage 2`; records go to `$G/stage2/wave97-probe/`.
12. **Landing rehearsal** in a throwaway repository: `git clone -q <tree> <mktemp>/lu-repo` (local identity), with the lane dirs copied in. Then `bash tools/titan/land-units.sh --tables $P/landing.tables --manifest $P/landing-manifest.json --exp $P/expectations.json --root <lu-repo> --check`.
    - exit: 0 landable; 1 defects; 2 refused.
13. **The landing**: the same command with `--root <tree> --live`, without `--check`.
    - writes: commits (records, then each unit)
    - exit: 0; 1; 2 refused (busy host, shared store without `--live`, …); 3 stopped mid-landing (restored).
14. **Closing read-out.** `node tools/titan/readout.mjs final --data $G/readout.json --wave 97` (`--print` first: 13 steps)
    - writes: `$G/score-final.json`, `score-final.movers0.txt`, `score-final.movers0005.json`, `score-final.txt`, `geometry-final.json`, `geometry-final.out.txt`, plus under `$G/final/`: `sections.status.txt`, `adjudicate-final.txt`, `probe-readout.txt`, `control-final-union.{json,txt}`, `probe-to-final.txt`, `sheets-{gained,lost,movers}/`, `red-square-census.txt`, `prediction-cells.txt`
    - exit: 0 HOLDS (R6, adjudicate and union control all 0); 1 FAILS; 2 UNFINISHED or refused.
    - `--score` / `--geo` reuse records, but only records of THIS run pair.
15. **The plan's closing commands as written** (cross-check of step 14): `scoreOfRecord`, `scoreReadout`, `geometryGate.closingCmd`, `adjudicate`, each run as `bash -c "<string>"`.
    - writes: the same files as step 14, byte-identical.
    - exit: adjudicate 0 / 1 / 2.
16. **A/B arms, dry run.** `bash tools/titan/ab-arms.sh $G/arms-final.txt --root <tree> --wave 97 --dry-run [--live when root holds the script]`. The arms file has one line per arm, `<arm> <sections,> <platforms,> <sha…>`, taken from the plan's `abArms` and the landed commits.
    - writes: nothing
    - exit: 0 `--run` would start; 2 refused.
    - Section names must be gate-driver.sh corpus sections.
17. **Cell review** (author): `$G/final/cell-review.json`, `{ "run": <final.cur>, "against": <base>, "gained": { "<sec>/<test>.html <platform>": {"label", "what"} } }`, one entry per gained cell of the 0.005 record.
18. **Corpus snapshot.** `node tools/titan/corpus-snapshot.mjs $G/score-final.movers0005.json $G/snapshot.note.txt tools/titan/results/corpus-v6-22.json --args $G/snapshot.args.json`
    - reads: the previous snapshot (`prev`), the plan, the review, `build-hashes.txt`
    - writes: the new snapshot
    - exit: 0 written; 2 any refusal: ORDER, NO CELL REVIEW, UNREVIEWED GAINS, CELL REVIEW NOT FOR THIS RUN, run = base, …
19. **Censuses and audits** (readers):
    - `node tools/titan/cell-census.mjs red-square <run>`
    - `node tools/titan/cell-census.mjs frame-ink <run> --refs tools/wpt/refs/<rev>` (exit 1 = overrun)
    - `node tools/titan/lanekit.mjs cells|docs <run>`
    - `$PY tools/titan/geometry/residual_cli.py <run> --base <base> --residual-specs <specs>` (exit 1 = a cell not OK)
    - `node tools/titan/review-sheets.mjs <score.json> <list> <prev> <cur> <outDir>`
20. **A stage-1 revert.** Add a row `{lane: "<plan lane key>", unit, run, rule, commit, revertCommit}` to `$P/probe-decisions/reverted.json`. Then:
    - `$PY tools/titan/plan/plan-build.py --wave 97 --out $P > $P/plan-build.out.txt`: exit 0.
    - `$PY tools/titan/plan/json-intended-diff.py <before> $P/expectations.json "after the L2 U1 revert" tools/titan/plan/plan-build.py --appends-only`: exit 1, by design (first pass m7).
    - plan-prose `--check`: exit 1 RED, until `--fill` makes it HOLD.
    - `readout final` / `probe`: FAILS (exit 1) on runs that still carry the reverted unit.
    - land-units `--check`: still landable.
    - corpus-snapshot: prints `probeReverts 1`.
    - render `--check`: still matches.
