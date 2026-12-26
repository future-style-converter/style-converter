# The shared gate toolkit

## (a) What it is

A **wave** is one round of the applier campaign: a set of runtime changes planned together, built in parallel, checked
on devices, and shipped as one pull request. A **gate** is the device run that decides whether a wave ships; a wave has
an opening gate (the "before" picture), optional probes, and a closing gate. Until now every wave copied its gate helper
scripts into `tools/titan/results/wave<NN>-gate/` and `wave<NN>-plan/` and edited the run ids and paths by hand.
This toolkit is ONE shared, tested copy of each helper under `tools/titan/`. A wave now passes its ids and paths as flags
and data files, and writes no gate code. The per-wave copies stay where they are, as the record of their waves.

Words used below, each in one line:

- **run**: one gate run's folder, `tools/titan/runs/<run-id>/` (gitignored), with one `sections/<section>/` folder per
  test section (`manifest.json` with the scores, the capture PNGs, the per-test IR documents).
- **cell**: one (test, platform) score inside a run, for example `css-text/hyphens/x.html ios`. It is SCORED when it has a
  numeric `ssim` and is not `scoreExcluded`; it PASSES when `wptPass === true`.
- **lane**: one parallel work stream of a wave (one agent, one set of owned files). Lanes are named `L1-alpha`,
  `L2-beta`, ...; a lane delivers **revert units** (`U1`, `U2`, ...): the smallest change that can be reverted alone.
- **plan**: the wave's pre-registered expectations, `tools/titan/results/wave<NN>-plan/expectations.json`, written by
  `plan-build.py` before any device run. Every verdict is judged against it.
- **probe**: a small device run of only the sections that hold a lane's cells, read before the closing gate.
  Stage 1 runs before the landing, stage 2 after it.
- **geometry probe / geometry key**: a lane-written script that measures one property of a capture (where an edge is,
  which colour sits in a box) and prints one `GEOMETRY OK / WRONG / MISSING` line per key. The geometry gate (rule R6)
  runs a plan's probes.
- **base**: the run the wave is compared against, normally its own opening run (`wave<NN>-open`).

## (b) The tools

All commands run from the tree root. Every tool prints its usage line when called with no arguments (exit 2).
"Plan" means `--exp <expectations.json>` or the shorthand `--wave <NN>`; there is never a default plan. A run is given
as an id (looked up in `tools/titan/runs/`, then `--runs-root`, then `$TITAN_RUNS_ROOT`) or as a path.

| # | tool (lane) | question it answers | inputs | exit codes |
|---|---|---|---|---|
| 1 | `node tools/titan/control-check.mjs <pre> <post> (--exp F \| --wave NN \| --no-plan) [--lane id] [--sections a,b] [--json out]` | Are all captures and per-test IR documents byte-identical between two runs, except the cells the plan lets change (carriers, may-move, ring-fenced)? | two runs, the plan (or `--no-plan`: every change is a leak) | 0 holds · 1 a change outside the plan · 2 refused |
| 2 | `node tools/titan/adjudicate.mjs <score.json> (--exp F \| --wave NN) [--base run] [--geometry geometry.json]` | Do the closing-gate rules R1-R5 hold (and R6, the geometry record, when given)? | the `--movers 0` score record, the plan, the geometry record | 0 hold · 1 a rule broke (do not ship) · 2 refused |
| 3 | `node tools/titan/probe-readout.mjs <score.json> (--exp F \| --wave NN) [--base id] [--stage1] [--sections a,b] [--lanes L1,L2] [--may-move-owner lane:unit]` | Did a probe fire a revert rule (1 lost carrier, 2/3 prediction rows) or a must-not-move leak? | one `--movers 0` score record of the probe, the plan | 0 nothing fired · 1 a rule fired (units named) · 2 refused · 3 nothing fired but a section is missing or a prediction row unmeasured (re-run) |
| 4 | `node tools/titan/ab-diff.mjs <excludeRun> <includeRun> [--threshold N] [--platforms a,b] [--runs-root D [--only-runs-root]]` · `bash tools/titan/ab-arms.sh <arms-file> --root <checkout> --wave NN [--dry-run \| --run] [--against run] [--pool-dir D] [--live] …` | ab-diff: which cells differ between two runs (flips first, then \|Δ\| ≥ threshold)? ab-arms: run the A/B arms (the tree with one unit reverted) on devices, then read them | two runs · an arms file, a checkout, the hash record | ab-diff: 0 printed · 2 refused. ab-arms: 0 every arm OK (dry run: `--run` would start) · 1 an arm's driver failed or no hash read · 2 refused, nothing touched · 3 a revert did not apply · 6 a restore not verified · 7 records written but not verified · 130 interrupted |
| 5 | `node tools/titan/cells.mjs lookup '<terms>' <run>…` · `node tools/titan/cells.mjs dump <run> --json/--tsv/--summary <out>` · `node tools/titan/corpus-snapshot.mjs <score.movers0005.json> <note.txt> <out.json> --args <snapshot.args.json>` | cells: what does each run score for these cells / for every cell? corpus-snapshot: write the wave's `corpus-v6-<n>.json` snapshot | runs · the 0.005 score record, the wave note, the snapshot args, the cell review | cells: 0 done · 2 refused. corpus-snapshot: 0 written · 2 any refusal (ORDER, NO CELL REVIEW, UNREVIEWED GAINS, CELL REVIEW NOT FOR THIS RUN, run = base, …) |
| 6 | `bash tools/titan/build-hash.sh <label> [--out F] [--root D] [--code-paths F]` · `node tools/titan/watchlist-check.mjs --run <id\|path> --watch <file>` | build-hash: are the apps installed on the emulator / simulator byte-identical to the ones built from this tree? watchlist-check: does every watchlist line match a scored cell? | the tree, the built and installed apps (env `TITAN_DEVICE_POOL_DIR`, `ADB`, `XCRUN`) · a run and the plan's `watchlist.txt` | build-hash: 0 both MATCH · 1 a MISMATCH or a missing side · 2 refused. watchlist-check: 0 all matched · 1 unmatched lines · 2 refused |
| 7 | `bash tools/titan/land-units.sh --tables F --manifest F --exp F --root D [--check \| --emit-manifest \| --print-order \| --contingency L:U] [--live]` | Can the lanes' delivered patches land as one commit per revert unit, in the planned order (`--check`)? Then land them. | the landing tables, the landing manifest, the plan, the lane folders, a git checkout | 0 ok / landable · 1 defects or an ORDER / CONSTRAINTS rule fired · 2 refused, nothing touched · 3 stopped mid-landing (tree back at the last landed commit) · 70 internal guard |
| 8 | `PY tools/titan/geometry/gate.py <run> (--exp F \| --wave NN) [--base run] [--lanes …] [--sections …] [--json out] [--residual-specs F] [--self-test]` · `PY tools/titan/geometry/residual_cli.py <run> --base <base> --residual-specs F [cell …]` | gate.py: do the plan's geometry probes PASS on this run (rule R6 / revert rule 4)? residual_cli: is each declared cell's pixel residual inside its zone? | a run, its base, the plan, the lanes' probe scripts, the residual specs module | gate.py: 0 every gating key PASSes · 1 a gating FAIL or a probe self-check failure · 2 refused (including "0 keys in scope") · 3 a gating key UNMEASURED. residual_cli: 0 all OK · 1 a cell not OK · 2 refused |
| 9 | `node tools/titan/wave-workflow/render.mjs --lanes <lanes.json> [--exp F \| --wave NN] [--out F \| --check F]` | Write the wave's BUILD Workflow script (builder, skeptic, fix, re-verify per lane) from its lanes file; `--check`: has a committed render drifted? | `lanes.json`, the plan (cross-check) | 0 rendered / matches · 1 drift (`--check`) · 2 refused |
| 10 | `PY tools/titan/plan/plan-prose.py (--fill [--out F] \| --check \| --render NAME) (--exp F \| --wave NN)` · `PY tools/titan/plan/json-intended-diff.py <before.json> <after.json> <label> <generator> [--appends-only \| --intended F]` | plan-prose: render / check the generated blocks of the wave's `PLAN.md`. json-intended-diff: what changed between two plans, and was it only appends (or only the intended paths)? | the plan, the plan-build report, the cells snapshot, the landing manifest, `PLAN.md` · two JSON files | plan-prose: 0 written / holds · 1 violations · 2 refused. json-intended-diff: 0 listed · 1 not appends-only, or a stray / missing path · 2 refused |
| 11 | `node tools/titan/review-sheets.mjs <score.json> <list> <prevRun> <curRun> <outDir> [rows] [--tree-root D] [--refs D]` | Contact sheets (reference \| before \| after) and an index for one list of a score record (gained, lost, movers, newlyMeasured), for a person to look at | a score record, two runs, the frozen references | 0 written · 2 refused (a missing picture is a grey tile, exit 0) |
| 12 | `node tools/titan/readout.mjs <open\|final\|probe> --data <gate>/readout.json (--exp F \| --wave NN \| --no-plan) [--stage 1\|2] [--score F] [--geo F] [--out D] [--print]` | Run the gate's readers in order, keep each record, print one verdict line (opening gate, stage probe, closing gate) | the gate's `readout.json`, the plan, the runs | open: the worst step's exit. probe / final: 0 HOLDS · 1 FAILS · 2 UNFINISHED or refused |
| 13 | `PY tools/titan/plan/plan-build.py (--exp F \| --wave NN) --out <plan dir> [--code-paths F]` | Write the wave's `expectations.json` and `watchlist.txt` from its data files, refusing a plan that fails a check | `plan.json`, three data modules, the probe decisions, the cells snapshot, `code-paths.txt` | 0 written · 1 a plan check failed (nothing written) · 2 refused, nothing written |
| 14 | `node tools/titan/lanekit.mjs docs\|cells <run> [--json F]` (plus the Python library `tools/titan/lanekit/`) | The readers a lane writes its own census or probe on: walk a run's per-test IR and its scored cells | a run | 0 printed · 2 refused |
| 15 | `node tools/titan/cell-census.mjs red-square <run>` · `node tools/titan/cell-census.mjs frame-ink <run> --refs <rev dir>` · `node tools/titan/doc-audit.mjs cells --cells <brief-cells.json>` | cell-census: which scored cells are strict red where the reference has none; which captures put ink in the reference's 16 px frame? doc-audit: do the scores a lane brief quotes match the runs it names? | a run (and the refs) · a table of quoted scores | cell-census: 0 computed · 1 frame-ink found an overrun · 2 refused. doc-audit: 0 every row OK · 1 a row FAILed · 2 refused or a run absent |
| 16 | `node tools/titan/target-picker.mjs rank <run> (--tried F \| --no-history) [--sections F] [--partial] [--top N] [--json F] [--html F]` · `node tools/titan/target-picker.mjs backtest <history.json> [--json F]` · `node tools/titan/target-picker.mjs forward class\|close\|verdict ...` | rank: which failing tests of a finished run look related, how many cells fail in each group, and what has been tried before? backtest: did that order rank usefully on past waves? forward: does it on waves planned after it? | one complete run, the list of tried cells · the reduced past-waves file · the committed ranking, the plan, the closing run and the corpus snapshot that names it | rank: 0 printed · 2 refused. backtest: 0 the three rules hold · 1 they do not · 2 refused. forward class, close: 0 written · 2 refused. forward verdict: 0 keep the order · 1 drop it · 2 not tested, or refused |
| 17 | `node tools/titan/dropped-properties.mjs <run> [--since <run>] [--json out] [--runs-root D]` | What did the converter throw away, per test: names removed, declarations dropped, values kept only as `Generic`? With `--since`: what is new | a run's `gradle-convert.log` and `out/tmpOutput.json` per section (and a second run) | 0 printed · 2 refused (including a log that does not line up with its document) |

`PY` stands for the plan's interpreter, `/opt/homebrew/bin/python3.12 -B` on the campaign machine (the geometry tools
need PIL and numpy; `plan-build.py`, `plan-prose.py` and `json-intended-diff.py` need only the standard library and run
on python 3.9-3.12).

Shared helpers used by every tool (not run by hand): `gate-common.mjs` (run and tree lookup, flag parsing, the exit-2
wrapper), `gate-testkit.mjs` (tests only), `gate_common.py` (the Python twin) and `code-paths.txt` (the one list of
"code a device run builds from", read by `build-hash.sh`, `ab-arms.sh` and the plan's pre-run check).

### Choosing what to work on next: the target picker (tool 16)

It is used before a wave is planned, so it is not one of the steps of section (c). It reads the last complete run, puts
every failing test in exactly one group (same name family, or similar converted documents), and orders the groups. With
each group it shows what earlier waves tried, which passing cells a fix might break, and, on the page, the pictures.

```bash
node tools/titan/target-picker.mjs rank <run> --tried tools/titan/target-picker-tried.tsv --json <out.json> --html <out.html>
node tools/titan/target-picker.mjs backtest tools/titan/fixtures/target-picker/history.json
```

- **It may say**: "these failing tests look related, for this printed reason, and this many cells fail."
- **It may not say** that a fix will land, that a group has one cause, or how many cells will be won. `counted` only sorts
  the list; `failing` is the most a fix could win in a group. Open the pictures before giving a group to a lane.
- **The tried list**, `tools/titan/target-picker-tried.tsv`, holds one row per cell and wave for cells that a wave aimed at
  and missed, held back or reverted, or that are recorded as not winnable (`wall`). A cell listed there no longer pushes its group up. The person or session that closes
  a wave must add that wave's rows; nothing does it automatically, and without them failed lanes return to the top.
  `fixtures/target-picker/tried-v1.tsv` is a frozen copy for the tests: never edit it.
- **Backtest, as measured on 2026-12-22** (first 150 failing cells of each wave; 10,000 random orders of the same groups).
  All three rules hold, exit 0, which is a fit to known data and not proof. Before the rule was fixed, drafts of nearly the
  same rule had been scored on these waves with the same 150-cell budget (49.5 wins, against 28.3 for the average random
  order), so a pass was likely. Both the grouping and the order, including the same-score credit, were chosen from these
  waves, and the documents were saved after their fixes. With test names only, without documents, rule 1 fails (37 against 43).

  | rule | picker | had to be more than |
  |---|---:|---:|
  | 1. waves 52-54: beats chance (95th percentile of the random orders) | 50 won cells | 45 |
  | 2. waves 53 and 54 alone: beats the random mean | 14 | 10.29 |
  | 3. waves 52-54: beats ordering by failing cells only | 50 | 35.25 |

  36 of the 50 come from wave 52. In wave 53 the picker found 0 of 13, below the random mean of 3.03. In wave 54 it found
  14 of 30, the same as plain name families ordered by size. Waves 53 and 54 together beat the random mean, not the 95th
  percentile (14 against 20). Wave 55, for information only: 0 of 2.
- **Picture check, 2026-12-22**: 12 of the first 15 groups with two or more tests held (9 were needed). The readers were three
  agents that had not built the tool, not a person. Not holding: `css-break/borders`, `css-sizing/aspect-ratio/abspos` and
  `css-contain/contain-content`. One judgement call: `css-text-decor/text-decoration-inset` holds, but other faults in its
  pictures are easier to see. Record: `tools/titan/results/target-picker/picture-check.json`.
- **Known work can rank low**: two groups known since wave 52, the table fix-up and the LCH gradients, are split over small groups
  outside the first 20. Search the JSON for tests you already know.
- **The forward check** asks whether lanes aimed at the first 20 groups win more cells than other lanes, over the next two waves.
  The rule was fixed before those waves. In order: `rank --json` before the lanes are chosen (commit it), `forward class` when the
  plan is built (after step 2 of section (c), before any builder lane or probe run; commit it), `forward close` when the
  wave's corpus snapshot is written (step 18 of section (c)), `forward verdict` after the second wave:

  ```bash
  node tools/titan/target-picker.mjs forward class <plan>/target-picker-rank.json <plan>/expectations.json --json <plan>/target-picker-class.json
  node tools/titan/target-picker.mjs forward close <plan>/target-picker-class.json <closing run> --record tools/titan/results/corpus-v6-<n>.json --json <plan>/target-picker-won.json
  node tools/titan/target-picker.mjs forward verdict <first plan>/target-picker-won.json <second plan>/target-picker-won.json
  ```

  Every prediction row of the plan must start its `from` and `to` with `P` or `f`; otherwise `forward class` refuses and names the
  row. Correct it in the plan's data file (`lanes.txt`) and build the plan again; a change made in `expectations.json` is lost at the
  next build. The three files stay together in the plan folder, unedited; `close` takes only the
  run that the snapshot's `artifact` names (often `wave<N>-final`, but wave 52 shipped from `wave52-ship`), whole and newer than the
  ranking's run; one wave alone is "not tested". A refusal prints the usage line, then a line `REFUSED — ...`. Only `verdict` refuses
  waves up to 55. `class` with another `--json` name writes a second class file; only the commits show which came first. Step by step, with the limits: `tools/titan/results/target-picker/README.md`.
- **Still open**: no wave has gone through the forward check yet, and the tool has not run on Linux
  until the online checker runs. Design, limits and next steps: `tools/titan/results/target-picker/README.md`.

## (c) Running a wave with the shared tools

Every command below was run, as written, on a synthetic wave 97 (two lanes, two sections, five simulated runs, stub
`adb` / `xcrun`) in a scratch copy of this tree on 2026-12-21. The exceptions are listed at the end of this section.
Replace `97` with the wave number and `wave96-final` with the previous wave's closing run.

Run the steps in **bash**, from the tree root. Set:

```bash
PY="/opt/homebrew/bin/python3.12 -B"      # the plan's "interpreter"; zsh does NOT split "$PY" into two words
P=tools/titan/results/wave97-plan          # the plan folder (data files in, plan out)
G=tools/titan/results/wave97-gate          # the gate folder (read-out data in, records out)
```

Before step 1 the wave writes its data files (section (d)). The device runs themselves (`gate-driver.sh`) are not part
of this toolkit; they appear below only where a reader needs their output.

1. **Snapshot the previous wave's closing run.**
   `node tools/titan/cells.mjs dump wave96-final --json $P/cells-wave96-final.json`
   - Writes the snapshot that plan-build and plan-prose read.
   - 0: done. 2: unknown run or unwritable output.
   - Without it, step 2 exits 2 and prints this exact command.
2. **Build the plan.**
   `$PY tools/titan/plan/plan-build.py --wave 97 --out $P > $P/plan-build.out.txt`
   - Writes `$P/expectations.json` and `$P/watchlist.txt`; the report goes to stdout, and plan-prose reads it from
     `plan-build.out.txt`.
   - 0: written. 1: a plan check failed (the line says which), nothing written; fix the data files. 2: refused, nothing
     written (missing input, bad flag); the one stderr line says what.
   - A plan with no geometry key at all gets `geometryGate.notApplicable` and the report line
     `geometry gate: NOT APPLICABLE — 0 geometry keys in this plan`; see "A wave with no geometry key" below.
3. **Try each lane's geometry probe** (only when lanes have one).
   `$PY $P/alpha.geometry.py wave97-open` (and the same on later runs)
   - Prints one `GEOMETRY OK / WRONG / MISSING` line per key; writes nothing.
   - The exit is 1 only when a self-check line was WRONG. A `WRONG` key on the opening run is expected for a gating
     key (that is the defect the lane fixes): read the lines, not only the exit.
4. **Landing manifest.**
   `bash tools/titan/land-units.sh --tables $P/landing.tables --manifest $P/landing-manifest.json --emit-manifest`,
   then `bash tools/titan/land-units.sh --tables $P/landing.tables --print-order` to read the order back.
   - Writes `$P/landing-manifest.json`; `--print-order` touches nothing.
   - 0: written. 1: an ORDER / CONSTRAINTS rule fired; fix the tables. 2: refused (unreadable or ill-formed tables).
5. **PLAN.md.** Get the names of the generated blocks:
   `$PY tools/titan/plan/plan-prose.py --render '?' --wave 97` (exits 2 on purpose and lists them after `have:`).
   Write `$P/PLAN.md` by hand: one
   `<!-- gen:NAME (plan-prose.py; do not edit by hand) -->…<!-- /gen:NAME -->` pair per block, a `### L<n> · <name>`
   heading per lane (its `L<n>-…` blocks under it), and a `## 9.` section with a table row per `planDecisions` id.
   Then:
   `$PY tools/titan/plan/plan-prose.py --fill --wave 97`, then `$PY tools/titan/plan/plan-prose.py --check --wave 97`
   - `--fill` rewrites the blocks inside `PLAN.md`; `--check` writes nothing.
   - 0: written / HOLDS. 1: violations, each listed (before `--fill` a fresh skeleton lists many; that is normal).
     2: an input is missing or malformed.
6. **Lane workflow.**
   `node tools/titan/wave-workflow/render.mjs --lanes $P/lanes.json --wave 97 --out $P/build-workflow.gen.js`, then
   `node tools/titan/wave-workflow/render.mjs --lanes $P/lanes.json --wave 97 --check $P/build-workflow.gen.js`
   - Writes the script the Workflow tool runs for the builder lanes (see `tools/titan/wave-workflow/README.md`).
   - 0: written / matches. 1: drift (`--check`): re-render and commit. 2: invalid lanes file or plan mismatch.
   - With `--wave` / `--exp`, a lane whose plan entry has no geometry probe is told it owes no geometry self-test.
7. **Installed-build hash**, once per device launch (opening gate, each probe, closing gate), right after provisioning:
   `bash tools/titan/build-hash.sh "wave97-open corpus launch (opening gate, launch 1)" --out $G/build-hashes.txt`
   - Prints the block and appends it to `--out`.
   - 0: both platforms MATCH. 1: a MISMATCH or a missing side: the run does not measure this tree; stop and reprovision.
     2: refused.
   - The same with `"wave97-pre corpus launch (stage-1 probe, launch 1)"`,
     `"wave97-probe corpus launch (stage-2 probe, launch 1)"` and `"wave97-final corpus launch (closing gate, launch 1)"`.
8. **Opening read-out.** `node tools/titan/readout.mjs open --data $G/readout.json --no-plan`
   (`--print` first lists the five steps and runs nothing)
   - Writes `$G/sections-open.status.txt`, `score-open.{json,txt}`, `score-open.movers0.{json,txt}`,
     `control-open.{json,txt}`, `watchlist-check.wave97-open.txt`.
   - Exit = the worst step's exit; the last line says `OPENING READ-OUT worst step exit N`. 2 means a step could not
     judge: read its record.
   After it, list what the converter threw away, marked against the previous wave's closing run:
   `node tools/titan/dropped-properties.mjs wave97-open --since wave96-final > $G/dropped-properties.txt`
   - 0: written. A `NEW` row or a `*` test is a declaration that started to be thrown away: read it before lanes are
     planned. 2: refused; the log and the converted document of the named section do not line up.
9. **Watchlist on the opening run.**
   `node tools/titan/watchlist-check.mjs --run wave97-open --watch $P/watchlist.txt`
   - 0: `unmatched 0`. 1: a watchlist line matches no scored cell: fix the plan data, rebuild (step 2). 2: refused.
10. **Stage-1 probe read-out.** `node tools/titan/readout.mjs probe --data $G/readout.json --wave 97 --stage 1`
    - Reads the plan's `stage1Probe` (run id, sections).
    - Writes `$G/stage1/wave97-pre/{abdiff.txt, score.json, score.movers0.txt, floors.txt, controls.{json,txt},
      geometry.{json,txt}}`.
    - 0: `PROBE READ-OUT HOLDS`. 1: `FAILS`: a revert rule fired (`floors.txt` names the units) or a control leaked
      (`controls.txt`); revert, record the decision (step 20), re-probe. 2: `UNFINISHED` or refused: a reader did not
      judge.
    - `--run <id|path>` and `--sections a,b` override the stage's run and sections (a re-probe has its own id);
      `--out <dir>` moves the records.
11. **Stage-2 probe read-out.** The same with `--stage 2`; records go to `$G/stage2/wave97-probe/`.
12. **Landing rehearsal** in a throwaway clone. `git clone -q <tree> <mktemp dir>/lu-repo`, set `user.name` /
    `user.email` in that clone, copy the lane folders (`tools/titan/results/wave97-<lane>/`) into it, then:
    `bash tools/titan/land-units.sh --tables $P/landing.tables --manifest $P/landing-manifest.json --exp $P/expectations.json --root <mktemp dir>/lu-repo --check`
    - Touches nothing (no checkout, no rm, no apply on the tree).
    - 0: `landable`. 1: defects, each listed. 2: refused.
13. **The landing**: the same command with `--root <tree> --live` and without `--check`.
    - Writes commits: the lane records first, then one commit per revert unit.
    - 0: landed. 1: defects (nothing landed). 2: refused: a busy host (a gate, an arm or another `gate-driver.sh` /
      `ab-arms*.sh` process is running), a staged index, a lane file younger than `freshSecs`, or `--root` sharing
      this tree's git store without `--live`. 3: stopped mid-landing; the tree is back at the last landed commit, and
      the line says how to resume.
14. **Closing read-out.** `node tools/titan/readout.mjs final --data $G/readout.json --wave 97`
    (`--print` first lists the 13 steps)
    - Writes `$G/score-final.json`, `score-final.movers0.txt`, `score-final.movers0005.json`, `score-final.txt`,
      `geometry-final.json`, `geometry-final.out.txt`, and under `$G/final/`: `sections.status.txt`,
      `adjudicate-final.txt`, `probe-readout.txt`, `control-final-union.{json,txt}`, `probe-to-final.txt`,
      `sheets-{gained,lost,movers}/`, `red-square-census.txt`, `prediction-cells.txt`.
    - 0: `FINAL READ-OUT HOLDS` (R6, adjudicate and the union control all hold). 1: `FAILS`: do not ship; the line
      names the failing reader. 2: `UNFINISHED` or refused.
    - `--score F` / `--geo F` reuse existing records, but only records of this same run pair (else exit 2).
15. **Cross-check with the plan's own closing commands.** The plan stores four command strings: `scoreOfRecord`,
    `scoreReadout`, `geometryGate.closingCmd`, `adjudicate`. Run each as
    `bash -c "$(node -e 'console.log(JSON.parse(require("fs").readFileSync(process.argv[1],"utf8"))[process.argv[2]])' $P/expectations.json adjudicate)"`
    (and the same for the others; `closingCmd` sits under `geometryGate`).
    - They rewrite the same files as step 14; on the synthetic wave the result was byte-identical.
    - adjudicate: 0 `R1–R5 hold` · 1 a rule broke · 2 refused.
16. **A/B arms, dry run.** Write `$G/arms-final.txt`, one line per arm: `<arm> <sections,> <platforms,> <sha…>`
    (the plan's `abArms`, with the landed commit shas, child first). Then:
    `bash tools/titan/ab-arms.sh $G/arms-final.txt --root <tree> --wave 97 --dry-run --live`
    (`--live` only because `--root` is the checkout holding the script).
    - Writes nothing; prints the gate driver's own `--plan`.
    - 0: `DRY RUN OK`: `--run` would start (a device window, after the closing gate). 2: refused, every reason listed.
      Section names must be real `gate-driver.sh` corpus sections (`css-ui`, …): a made-up name is refused.
17. **Cell review** (written by people or a review workflow; no tool writes it): `$G/final/cell-review.json`,
    `{ "run": "<closing run>", "against": "<base>", "gained": { "<sec>/<test>.html <platform>": {"label": "FAITHFUL|DEGENERATE|HONEST_FAIL", "what": "<what the picture shows>"} } }`,
    one entry per gained cell of the 0.005 score record. Use the sheets of step 14 to look.
18. **Corpus snapshot.**
    `node tools/titan/corpus-snapshot.mjs $G/score-final.movers0005.json $G/snapshot.note.txt tools/titan/results/corpus-v6-22.json --args $G/snapshot.args.json`
    - Reads the previous snapshot (`prev` in the args), the plan, the cell review, `build-hashes.txt`.
    - Writes the new snapshot.
    - 0: written. 2: any refusal, for example `NO CELL REVIEW` (step 17 missing), `UNREVIEWED GAINS` (a gained cell
      without a review entry), `CELL REVIEW NOT FOR THIS RUN`, run = base.
19. **Censuses and audits** (readers, run as needed):
    - `node tools/titan/cell-census.mjs red-square wave97-final` (0; 2 refused)
    - `node tools/titan/cell-census.mjs frame-ink wave97-final --refs tools/wpt/refs/<rev>` (1 = an overrun)
    - `node tools/titan/lanekit.mjs cells wave97-final`, `node tools/titan/lanekit.mjs docs wave97-final`
    - `$PY tools/titan/geometry/residual_cli.py wave97-final --base wave97-open --residual-specs $P/residual_specs.py`
      (1 = a cell not OK)
    - `node tools/titan/review-sheets.mjs $G/score-final.movers0005.json gained wave97-open wave97-final <outDir>`
    - `node tools/titan/cells.mjs lookup 'a1' wave97-open wave97-final`
    - `node tools/titan/doc-audit.mjs cells --cells <brief-cells.json>` (1 = a quoted score does not match its run)
20. **A stage-1 revert** (when step 10 or 11 fired a rule). Append a row
    `{"lane": "<plan lane key, e.g. L2-beta>", "unit", "run", "rule", "commit", "revertCommit"}` to
    `$P/probe-decisions/reverted.json`. Then, in the same commit:
    - `$PY tools/titan/plan/plan-build.py --wave 97 --out $P > $P/plan-build.out.txt` (exit 0);
    - `$PY tools/titan/plan/json-intended-diff.py <copy of the old expectations.json> $P/expectations.json "after the L2 U1 revert" tools/titan/plan/plan-build.py --appends-only`
      answers `appends only: NO` and exits 1, by design: the decision file's own sha256 changes under
      `generatedWith.inputs`. Read the listed paths instead of the verdict;
    - `plan-prose.py --check` exits 1 until `--fill` re-renders, then HOLDS;
    - the read-outs (steps 10, 11, 14) now FAIL (exit 1) on runs that still carry the reverted unit;
    - land-units `--check` stays landable; corpus-snapshot reports `probeReverts 1`; render `--check` still matches.

**A wave with no geometry key** (no lane has a geometry probe and the plan names no residual specs). Verified on a
variant of the same synthetic wave:

- step 2 writes `geometryGate.notApplicable` (a sentence), no `geometryGate.closingCmd`, and an `adjudicate` command
  without `--geometry`; the report says `geometry gate: NOT APPLICABLE`;
- step 5: `--check` HOLDS; the record block says `closingCmd: none — the geometry gate does not apply to this wave`;
- step 6: the probe-less lanes are told they owe no geometry self-test;
- steps 10, 11, 14: the geometry step prints `SKIP … NOT APPLICABLE`, and the verdict lines read
  `PROBE READ-OUT HOLDS — … geometry not applicable (no geometry key in the plan)` and
  `FINAL READ-OUT HOLDS — R6 not applicable (no geometry key in the plan) · adjudicate exit 0 · union control exit 0`;
- step 15: there is no `closingCmd` to run; the plan's `adjudicate` holds without a geometry record;
- refused (exit 2) on purpose: `readout final … --geo <file>` ("there is no geometry record to give"), and `gate.py` on
  that plan (`0 keys in scope … the read-outs skip the gate (R6 not applicable)`). A flag on a plan that does have keys,
  or zero keys without the flag, is an inconsistent plan: the read-outs refuse it before running anything.

**Not verified by running** (no devices here, or no tool to run):

- the device runs themselves (`tools/titan/gate-driver.sh`), so every run the readers read was simulated;
- step 7 against real `adb` / `xcrun` (stubs returned matching digests);
- `ab-arms.sh --run` (only `--dry-run`; a dry run with the synthetic section names is refused, with a real section name
  it reads `DRY RUN OK`);
- step 13 on the real campaign tree (it ran with `--live` on a scratch git repository; the busy guard did not fire
  there, but other sessions' short-lived `gate-driver.sh` / `ab-arms*.sh` stubs have blocked it before);
- step 17, which has no tool; the review file was hand-written;
- the generated Workflow script of step 6 under the real Workflow tool (only rendered and `--check`ed).

## (d) What a wave writes: data, not code

A wave writes these files and no gate tool. (Lanes still write their own geometry probe scripts and residual specs:
those are lane deliverables, measured like tests, not gate tools.)

Plan folder `tools/titan/results/wave<NN>-plan/`:

| file | written by | what |
|---|---|---|
| `plan.json` | the wave | scalars: `runOfRecord`, `base`, `sharedRoot`, `interpreter`, `planDir`, `gateDir`, `laneTreePrefix`, `sectionOrder`, `modules` (and an optional `tools` table) |
| `lanes.txt`, `expectations.txt`, `decisions.txt` | the wave | the three plan data modules (Python-syntax data that plan-build executes in its own namespace): lanes, predictions and carriers; arms, closing commands, `expected`; plan decisions. Format: `tools/titan/fixtures/plan/README.md` and `fixtures/plan/synthetic/` |
| `probe-decisions/{reverted,restate,contingency,looks,holds}.json` | the wave, append-only | decisions taken at a probe (start as `[]` or `{}`) |
| `landing.tables` | the wave | landing order, constraints and commit text (format: `tools/titan/fixtures/land-units/README.md`) |
| `lanes.json` | the wave | the lanes for the Workflow render (format: `tools/titan/wave-workflow/README.md`, `lanes.schema.json`) |
| `PLAN.md` | the wave (hand-written parts) + plan-prose (gen blocks) | the readable plan |
| `<lane>.geometry.py`, `residual_specs.py` | lanes | geometry probes and residual declarations (only when lanes have them) |
| `cells-<run of record>.json` | step 1 | snapshot of the previous closing run |
| `expectations.json`, `watchlist.txt`, `plan-build.out.txt` | step 2 | the plan and its report |
| `landing-manifest.json` | step 4 | the landing manifest |
| `build-workflow.gen.js` | step 6 | the BUILD Workflow script |

Gate folder `tools/titan/results/wave<NN>-gate/`:

| file | written by | what |
|---|---|---|
| `readout.json` | the wave | `gateDir`, `open: {prev, cur, band, watch}`, `final: {cur, band, probeRun, abThreshold, args?}` (example: `tools/titan/fixtures/readout/wave55.readout.json`) |
| `arms-final.txt` | the wave | one A/B arm per line (step 16) |
| `final/cell-review.json` | people / a review workflow | one label per gained cell (step 17) |
| `snapshot.args.json`, `snapshot.note.txt` | the wave | `prev`, `snapshot`, `run`, `base`, `exp`, `gate`, `date`, `devSha`, `against`; the snapshot's note text |
| `build-hashes.txt` | step 7 | one block per device launch |
| everything else | steps 8-19 | records |

Lane folders `tools/titan/results/wave<NN>-<lane>/` hold each lane's patches and `_note.md` (format: the header of
`land-units.sh`).

## (e) The exit-code rule

- **0**: the tool computed its answer, or the rule holds.
- **1**: the tool's own verdict: a rule failed, a leak, drift, a mismatch.
- **2**: anything that stopped the tool from judging: a refusal, a wrong-shaped input, an unreadable file, a failed
  child command, an unwritable stdout, an unplanned error. It prints ONE line on stderr (after the usage line for a
  usage error), never a bare stack trace, and is never reported as 0 or 1.
- A tool that already had more codes keeps them: `probe-readout` 3, `geometry/gate.py` 3, `land-units.sh` 3 and 70,
  `ab-arms.sh` 3, 6, 7 and 130 (table above).

`TITAN_DEBUG=1` prints the stack of an unplanned error. Scripts that chain tools must read the exit code before the
output: some tools write their `--json` record before refusing (`control-check` with a missing carrier).

## (f) Tests and the four test environments

Each tool has a top-level test file `tools/titan/<tool>.test.mjs` (Python packages are driven by `geometry.test.mjs`,
`plan.test.mjs`, `plan-prose.test.mjs`, `lanekit.test.mjs`). Inputs are synthetic or committed under
`tools/titan/fixtures/<tool>/`. Some tests also read a real gate run ("local-run goldens") or an old commit; they skip,
with the reason, where that input is absent. The set of tests is fixed: the `# tests` count must be the same in all
four environments.

| environment | command | models |
|---|---|---|
| 1 local inputs | `TITAN_RUNS_ROOT=<campaign tree>/tools/titan/runs TITAN_TREE_ROOT=<campaign tree> node --test <files>` | a developer machine with the gate runs and frozen references |
| 2 CI-like | `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test <files>` | no runs, no refs, no Python (every Python-backed test skips) |
| 2b CI-python | `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=<venv>/bin/python3 node --test <files>`, with `<venv>` from `python3.12 -m venv --without-pip <venv>` | the online checker: python 3.12 without PIL or numpy (stdlib Python tests run) |
| 3 campaign-like | `bash tools/titan/results/shared-toolkit/camp-sim.sh <campaign tree> "$(mktemp -u)" <test files, repo-relative>` | a copy of the tooling folders that holds its own `tools/titan/runs` and `tools/wpt/refs`, with no `TITAN_*` variable set; the shared tools prefer a tree's own runs and refs, which is how waves run them |

`camp-sim.sh` clones the campaign tree's refs and runs (`cp -cR`, never a link), so the campaign tree is only read. Its
scratch directory must not exist yet. Pass the test files: with none, about twenty older tests fail because the copy
holds no `apps/`, `runtimes/` or `.git`.

Without `TITAN_PYTHON`, the tools use `/opt/homebrew/bin/python3.12` when it exists. On the campaign machine that
interpreter has PIL and numpy, so only environment 2b shows what CI will run.

## (g) Known limits

- **Never run on Linux.** CI runs ubuntu-latest (node 24, bash 5, GNU coreutils / sed / awk, `LANG=C.UTF-8`, a depth-1
  clone with no git identity). The toolkit has run only on macOS (node 22, bash 3.2, BSD userland); the Linux paths
  (for example the `/proc/<pid>/cwd` fallback in `land-units.sh`) were read, not run. The first CI run is the proof.
- **`cell-review.json` has no writer.** `corpus-snapshot.mjs` refuses without it, and refuses a review that misses a
  gained cell, but no tool, template or coverage check produces it (step 17).
- **96 open follow-ups** are listed in `tools/titan/results/shared-toolkit/FOLLOW-UPS.md` (18 whole-toolkit, the rest
  per tool). The ones a wave meets first:
  - a closed or full stdout can lose a tool's summary line while it still exits 0 (about a dozen tools); one shared
    checked-write helper would fix all;
  - several tools do not refuse an output path inside a run or over an input (`cells dump --json`,
    `control-check --json`, `review-sheets <outDir>`, `gate.py --json`, `render --out`, `build-hash.sh --out`);
  - `review-sheets.mjs` draws a missing reference as a grey tile and exits 0 (no `--strict`);
  - a bare run id is looked up in the current directory before `--runs-root`, so a folder named like a run in the
    current directory wins;
  - five tools accept a repeated flag (keeping one value) where the others refuse it;
  - cells are spelled four ways across tools (`sec/css/sec/t.html`, `sec/t.html <platform>`, `sec/t`,
    `wpt__sec__t`) with no converter;
  - wave-55 label text is kept in generic output for byte identity with old records ("geometry-gate",
    "residual (round 6)", `(L6 band: …)`);
  - the plan's stored command strings and readout's own tools table are not checked against each other;
  - several files are above the 300-line target;
  - the test suites leave scratch folders in `$TMPDIR` (about 20 MB a full run).
- **Not built here** (the frozen per-wave copies stay the record): `tripwires.mjs`, doc-audit `pointers` / `anchors`,
  mutation-check, patch-mode A/B arms (`device-ab.sh`), the wave 52-54 plan generators, `integrate-seams`, ports of the
  geometry probes onto the shared pixel library.
- **The per-wave folders are history.** No file under `tools/titan/results/wave5*-*/` was edited or replaced, and the
  frozen per-wave copies must not be run from where they are (many write beside themselves or run git on their repo).

## (h) Lane trees, web probes, the build queue and the Mac replay

Four scripts for the build phase of a wave, when several lanes work side by side on one host.

```bash
export TITAN_LANE_DIR=<folder outside the repository> TITAN_LANE_PREFIX=<branch prefix>
W=$(bash tools/titan/lane-tree.sh L1 <base-commit>)       # or --dir D --prefix P
bash tools/titan/web-probe.sh "$W" <run-id> <tests-file>  # one "css/<section>/...html" per line
bash tools/titan/build-queue.sh gradle bash -c 'cd <tree> && ./gradlew ...'
bash tools/titan/mac-replay.sh "$W" <out> <stems-file|ALL> --run <run folder>   # iOS pictures without a simulator
```

- **`lane-tree.sh <lane> <base>`** makes `<dir>/<lane>` on branch `<prefix>/<lane>` and prints its path (an existing one is
  only printed). It COPIES what git does not track (`node_modules`, `tools/wpt`, the warm Gradle outputs,
  `local.properties`, `wpt-buckets.json`) from the tree it sits in, never links it. 0 printed, 2 usage.
- **`web-probe.sh <tree> <run-id> <tests>`** runs `section-runner.sh --web-only` on the listed tests only and prints one
  `test comparison PASS|FAIL ssim` line each. It narrows the tree's `wpt-buckets.json` while it runs, so it refuses any
  tree `lane-tree.sh` did not make. It queues as kind `web`. 0 ran, 1 a section failed, 2 usage or an unknown test.
- **`build-queue.sh <kind> <command…>`** runs one job per kind at a time across every tree of this user, waits while
  `gate-driver.sh` runs, and refuses to start with less than 24 GB free. Exit is the command's, 2 usage, 3 disk.
  `TITAN_QUEUE_DIR`, `TITAN_GATE_PATTERN`, `TITAN_MIN_FREE_GB`, `TITAN_QUEUE_POLL` change those defaults.
- **`mac-replay.sh <tree> <out> <stems|ALL> --run <run folder>`** draws the run's per-test documents with the tree's
  SwiftUI runtime and the iOS harness's own `ComposedCaptureCanvas` on Mac Catalyst and writes `<out>/cap/<stem>.png` (a
  stem is `wpt__css-lists__counter-001`). `--ir DIR` takes newer documents, for example a web probe's. Documents, fonts
  and images are prepared by the tree's own `feed-lib`, `svg-preraster` and `mono-pin` rules, as `feed-ios.mjs` does.
  Missing assets, documents that do not decode and documents that kill the process are named. Runtime messages are in
  `<out>/draw.log`. 0 all drawn, 1 some missing, 2 usage, 3 build failed or refused.
  - It copies the sources into a package of its own, so the tree stays clean and its unit tests need not compile. Give
    several trees one `--build` folder to compile only what differs between them. Only the build waits in the queue (kind
    `xcode`), and code that was built before is not built again.
  - The drawing file is `mac-replay/MacReplayTests.swift`. It is not in the package's test target, because it needs the
    harness's canvas, which that target does not have.
  - **How close it is to the simulator** (1435 documents of wave57-final): 333 pictures identical, 1212 within 8/255 on
    every pixel, 1329 without a clearly visible pixel (more than 48/255). The other 106 are: text whose
    baseline lands one pixel lower or higher (list counters, DejaVu Sans Mono pages, decorated large text), glyphs from
    the Mac's system fonts, sideways text. Compare a change with a replay of the unchanged code, never with a simulator
    capture, and do not promise a score from it. Two replays of the same code differ by a few pixels at 1/255 at most.
