STATUS: COMPLETE — closing step done (verify4 P1 pinned; probe97 fixture generated from fixture inputs only)

# Lane readout — note

Stage 2 lane (CONTRACT.md §3 "readout"). Builds ONE shared gate read-out,
`tools/titan/readout.mjs` (thin CLI) + `tools/titan/readout-lib.mjs` (pure step
list, tools table, summary emulation), replacing the per-wave
`wave54-gate/final54-analysis.sh`, `wave55-gate/final55-analysis.gen.py` →
`final55-analysis.sh` and the untracked `wave56-gate/open56-readout.sh`. It
CALLS the stage-1 tools (score-gate, geometry/gate.py, adjudicate,
probe-readout, control-check, ab-diff, review-sheets, cells lookup,
watchlist-check) as child processes and `censusRun()` from
red-square-census.mjs as a library; it copies none of their logic.

## FILES

Owned files written (sha256 at the time STATUS was written, 2026-12-20, after
round 4 readout-probe: readout.mjs / readout-lib.mjs split, four new code
files, probe mode, probe97 fixture):

```
6e9112fa150694411ee9b9243adf14b2a079243d4cfbf9cd5167b2ae76e2fccb  tools/titan/readout.mjs
b09e7de9dfb0fa608d01ecd756364162a3246150976a357b95a18ead58d8bdf2  tools/titan/readout-lib.mjs
dc875309df8d8a5829167b348dff583aa47ce97b947e60de2f4bc0c4676b64fa  tools/titan/readout-verdict.mjs     (new, round 4)
bde1f61a15cf74c5f47fd7deaa37fb5bab2ab18a6e6a51342ba22831b2b0ccbc  tools/titan/readout-prepare.mjs     (new, round 4)
6505327699e4294a0ce14e708873de1eb1a28158c14edbb645a2129547facb0e  tools/titan/readout-run.mjs         (new, round 4)
b439af09376dac508902f678ba75d922f2e313899b4749b675857a7c456279b6  tools/titan/readout-paths.mjs       (new, round 4)
420a0a35267a2feae14d96f129c7fa1cb6552661f0c6ddfcac1437c311adbc89  tools/titan/readout.test.mjs                 (closing step)
241513834a038ed901b1939944c182fa23f0d292e3b7f5dd6c2f41179a0d1eb8  tools/titan/fixtures/readout/README.md   (closing step)
d8f78c356c7b3a6ed9c65bfe2d85af10328a42537654e73e697e5de5095ebce0  tools/titan/fixtures/readout/goldens.json
e49784b947c6be1a3ddeb6b00d69ae55bf6ba9bc758f7cd5087eb677aaa8edf4  tools/titan/fixtures/readout/wave55.frozen.readout.json
c2455e7078cff81c47efec87b8902916b603d87b3c7df36692c38f0e722b9e72  tools/titan/fixtures/readout/wave55.readout.json
40aa06640e11415309a202eecf4a31f41394ab1b5c012e666afc3222bec7bd4c  tools/titan/fixtures/readout/wave56/open56-readout.sh.txt
a0cdc6ceeb5ae3ce26a490d69399f27f9eba499c030c9a379b385251f6699425  tools/titan/fixtures/readout/probe97/expectations.json   (new, round 4; regenerated, closing step)
19bffc71bc5d9337c090ccb158e2211696077f68d2b49191c36047fd308d4077  tools/titan/fixtures/readout/probe97/code-paths.txt       (new, closing step)
6581fe3a433bf6c35dacb7bbc36a66582bdf85c0f58a9316e690f07300709435  tools/titan/fixtures/readout/probe97/watchlist.txt       (new, round 4)
```

Beside this note (records, not code): `goldens.out.txt` (the three golden
replays with cmp verdicts), `final55.readout.out.txt` (stdout of the wave-55
closing re-read), `open55.readout.out.txt` (stdout of the wave-55 opening
read-out), `mutations.runner.py.txt` (the mutation runner, stored as .txt),
`mutations.out.txt` (its 32 result rows). Skeptic round: `skeptic.md` (the
reviewer's findings), `skeptic-repro.sh.txt` + `skeptic-repro.out.txt` (the
findings re-run before and after the fixes), `mutations.skeptic.runner.py.txt`
+ `mutations.skeptic.out.txt` (43 mirror-copy mutants), `goldens.out.txt`
(re-run after the fixes). Round 3: `verify.md` (the closing reviewer's
N1–N7), `round3-repro.sh.txt` + `round3-repro.out.txt` (N1–N7 re-run after
the fixes), `mutations.r3.runner.py.txt` + `mutations.r3.out.txt` (25
mirror-copy mutants), `goldens-replay.r3.sh.txt` + `goldens.r3.out.txt`
(the golden replays, cmp per record, after round 3).

Sizes (round 4, after readout-probe): readout.mjs 132 lines, readout-lib.mjs
307, readout-verdict.mjs 186, readout-prepare.mjs 281, readout-run.mjs 227,
readout-paths.mjs 111, readout.test.mjs 1439; fixtures/readout 44 KB.

Vendored untracked source: `fixtures/readout/wave56/open56-readout.sh.txt` =
campaign-tree `tools/titan/results/wave56-gate/open56-readout.sh`, copied
2026-12-18T15:20+01:00, sha256 40aa0664…, git hash-object e967be41… (both in
goldens.json `vendored`).

Ignored-files check: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`
→ empty (no `!!` line at all under tools/titan). No tracked per-wave file
changed (`git status --short -- 'tools/titan/results/wave5*'` → empty).

Forward-use grep: `grep -nE 'wave[0-9]{2}' tools/titan/readout.mjs tools/titan/readout-lib.mjs`
→ 4 hits, all comment lines (readout-lib.mjs:21, 26, 28, 35: provenance).

## CLI

```
node tools/titan/readout.mjs final --data <readout.json> (--exp <expectations.json> | --wave <NN>)
     [--score <movers0.json>] [--geo <geometry.json>] [--out <dir>] [--runs-root <dir>] [--tree-root <dir>] [--print]
node tools/titan/readout.mjs open  --data <readout.json> (--exp <expectations.json> | --wave <NN> | --no-plan)
     [--out <dir>] [--runs-root <dir>] [--tree-root <dir>] [--print]
node tools/titan/readout.mjs probe --data <readout.json> (--exp <expectations.json> | --wave <NN>) --stage <1|2>
     [--run <id>] [--sections <a,b>] [--out <dir>] [--runs-root <dir>] [--tree-root <dir>] [--print]
```

- `probe` (round 4, F5): the stage-1 / stage-2 device-probe read-out — the
  plan's own `stage1Probe.readOut` (`--stage 1`) or `probeRun.readOut`
  (`--stage 2`) commands, in the plan's order, from the same kind of tools
  table: `abDiff` (ab-diff base → run at the threshold; non-gating) →
  `score` (score-gate --movers 0 with the plan's watchlist; floors reads its
  record) → `floors` (probe-readout `--sections`, `--stage1` on stage 1:
  rules 1-3) → `controls` (control-check `--sections`: rule 5) → `geometry`
  (the geometry gate `--sections`, the plan's interpreter: rule 4). The run
  and the sections are the stage's `runId` / `sections`; `--run` /
  `--sections a,b` override them (a re-probe has its own run id; the plan's
  stage object is then not needed). The base is the plan's `base` (refused
  without one; the run may not be the base's dir). Records go to
  `<gateDir>/stage<N>/<basename of run>/` (abdiff.txt, score.json,
  score.movers0.txt, floors.txt, controls.json, controls.txt, geometry.json,
  geometry.txt — the plan's names and its `readOut.records` dir), or under
  `--out`. Data: the `probe` section is optional (`abThreshold` default
  `"0.002"`, plan-build's own; `title`, `watch` default `<plan dir>/watchlist.txt`,
  `args` per step); `tools.probe.<step>` overrides a template. Exit: 0 =
  floors, controls and geometry all 0 and no step counted 2 (HOLDS); 1 = one
  of the three gave a failing verdict (1, or 3 = a listed section / gating key
  unmeasured, like R6's 3) (FAILS); 2 = any step counted 2 — a refusal, a
  crash, an exit the reader does not document, a tool that cannot start, a
  refusing ab-diff (`· did not judge: abDiff exit N`) — (UNFINISHED), or any
  refusal before the run. A score step that does not finish STOPS the
  read-out (`PROBE READ-OUT UNFINISHED — score exit N: no reader runs on a
  record this read-out did not produce`). stdout: a header, `## <step>` with
  `<step> exit N` and the reader's summary lines (ab-diff's count line, the
  probe-readout and control greps of the closing read-out, the geometry
  record's last line), and `PROBE READ-OUT <HOLDS|FAILS|UNFINISHED> — stage N
  <run> · floors exit a · controls exit b · geometry exit c (outputs: …/)`. No
  byte golden exists (stage-readout55.sh is lost): the mode is proven by a
  differential against the plan's own command strings (ROUND 4 — readout-probe).
  Refusals added for probe (exit 2, before anything is written): `--stage`
  missing or not 1 / 2; `--stage` / `--run` / `--sections` on open / final,
  `--no-plan` / `--score` / `--geo` on probe; a plan without the stage object
  when a value is not given by flag; a `runId` that is not a non-empty string;
  sections that are not a non-empty list, an empty name, a name twice; a plan
  without `base`; the run = the base dir; plus every open / final output,
  tools and watchlist check (shared code, readout-paths.mjs).

- `--data` (required): the per-wave read-out data file (this tool's own
  schema, checked as a whole; unknown keys refused; `_`-prefixed keys are
  comments):
  ```
  { "gateDir": "<dir>",                                  required
    "final": { "cur": run, "band": "0.005",              required
               "pre": run (else the plan's base, else refused),
               "probeRun": run, "abThreshold": "0.002" (required with probeRun),
               "title": "<line-1 label>" (default "readout final"),
               "expSha256": "<sha of the plan>" (STALE guard, exit 2),
               "watch": file (default <plan dir as typed>/watchlist.txt),
               "args": { "<step>": ["--flag", "value", …] } },   appended where the template has {extra}
    "open":  { "prev": run, "cur": run, "band": "0.005", "title", "watch", "args" },
    "tools": { "final": { "<step>": template }, "open": { … } } }   optional override of DEFAULT_TOOLS
  ```
  `band` and `abThreshold` must be plain non-negative decimals (`"0.005"`;
  `"0.005x"`, `"-1"`, `"1e3"` refused). `final.pre` may only name the plan's
  base run (by id, path or alias — it is then passed on as the base's id,
  and score-gate gets the base's run dir, so the record names the base);
  another run is refused (the plan readers judge against the base).
  A template is `{ "run": "node"|"python", "tool": "tools/titan/…", "args": [...], "stdout": "…", "merge": bool }`
  or `{ "lib": "sectionStatus"|"censusRun", "stdout": "…" }`. Placeholders
  `{pre} {cur} {curName} (basename of cur) {probe} {preDir} {curDir} {probeDir} {watch} {score} {score0Txt}
  {score5} {score5Txt} {geo} {geoTxt} {out} {band} {abThreshold} {terms} {list}`;
  whole-element tokens `{plan}` (→ `--wave NN` / `--exp <file>` / `--no-plan`),
  `{python}` (→ the plan's `interpreter`, else pythonPath() -B), `{extra}`,
  `{runsRoot}`, `{treeRoot}` (→ the flag only when given). An unknown
  placeholder or a missing value is an error.
- Steps. final: `sections` (lib) → `scoreOfRecord` (--movers 0) →
  `scoreReadout` (--movers band) → `geometry` (R6 = exit) → `adjudicate` →
  `probeReadout` → `control` → `probeToFinal` → `sheets` ×3 (gained/lost/movers)
  → `census` (lib, censusRun with repoRoot = tree root) → `predictionCells`
  (cells.mjs lookup with the terms computed from the plan's prediction rows,
  final55-analysis.gen.py's rule). open: `sections` → `scoreOpen` (band +
  watch) → `scoreOpenMovers0` (--movers 0, no watch) → `controlOpen` (plan
  flag passed through; `--no-plan` allowed) → `watchlist`.
- Default record paths: final records under `<gateDir>/` (score-final.json,
  score-final.movers0.txt, score-final.movers0005.json, score-final.txt,
  geometry-final.json, geometry-final.out.txt) and `<gateDir>/final/`;
  open records under `<gateDir>/`. `--out <dir>` moves EVERY record there
  (the six score / geometry records too; nothing is written under gateDir).
  `--score` / `--geo` name an existing record and skip the scoring / geometry
  step (the frozen SCORE= / GEO=); with `--score` the band record the sheets
  read is the `score-final.movers0005.json` BESIDE it (an input, never under
  `--out`). The opening watchlist record is
  `watchlist-check.<basename of cur>.txt`.
- Tools are spawned from THIS tree (`REPO_ROOT/<tool>`) with cwd = the
  caller's cwd and the caller's env; every path is read relative to the cwd
  and printed as typed. score-gate gets resolved run DIRS (its CLI reads no
  runs root; it prints basenames, so records do not change).
- stdout: final = final55-analysis.sh's lines (headings, `rc=` / `exit` lines,
  the grep|head|cut summaries emulated byte-wise, verdict line). open =
  open56-readout.sh's step lines and summaries plus a header and an
  `OPENING READ-OUT worst step exit N` line (`OPENING READ-OUT UNFINISHED —
  …` when the worst counted exit is 2).
- Exit codes. Every spawned step is counted by ONE rule (readout-lib
  `countedExit`, round 3): its exit when that exit is one of the step's
  verdicts, read from each reader's documented exits (round 4: score-gate,
  ab-diff, review-sheets, cells lookup: 0 only; geometry gate and
  probe-readout: 0 / 1 / 3; adjudicate, control-check, watchlist-check:
  0 / 1; no default), else 2 (it judged nothing: a crash, a signal, no
  start, a refusal). probe-readout's 3 is non-gating: HOLDS / FAILS still
  come from R6, adjudicate and the union control. final: 0 = R6, adjudicate and union control all 0 AND no other
  step counted 2 (HOLDS); 1 = one of the three failed (FAILS, includes R6 3 =
  UNMEASURED); 2 = one of the three counted 2, or ANY other step
  (probe-readout, probe → final, a sheet, the census, the prediction lookup)
  counted 2 — the verdict line then ends `· did not judge: <step> exit N,
  census` — (UNFINISHED), or any refusal before the run.
  A record producer that does not finish — a scoring step exiting non-zero, or
  the geometry gate exiting anything but 0 / 1 / 3 — STOPS the read-out there:
  `FINAL READ-OUT UNFINISHED — <step> exit N: no reader runs on a record this
  read-out did not produce`, exit 2 (an older record in the gate folder is
  never read as this run's). open:
  the worst COUNTED step exit (a score step that exits 1 crashed: its line
  reads `exit 1 (did not finish: counted as 2)`); with a 2 the last line is
  `OPENING READ-OUT UNFINISHED — worst step exit 2 (did not judge: <steps>)`,
  else `OPENING READ-OUT worst step exit N`. Non-gating steps' VERDICTS
  (exit 1: probe-readout, ab-diff, sheets, cells) never change the closing
  exit, as in the frozen read-out; a prediction lookup that exits non-zero
  prints `prediction cells rc=N (no rows counted: …)` instead of `rows:`,
  and a census that cannot read a scored cell's ref writes one REFUSED line
  (`N of M scored cells have no readable ref under <tree>`) instead of a
  count (TITAN_DEBUG=1 prints its stack on stderr, as the line says). A
  spawned tool that cannot start or dies by a signal counts as exit 2. 2
  also for every
  refusal, all made before anything is written: usage (unknown flag, a flag
  twice, an empty or missing value, a flag of the other kind, extra
  positional, no/two plans, no --data), a bad data file, a plan that is not a
  JSON object, STALE (data's expSha256 ≠ the plan), an unresolved run, pre and
  cur the same dir (device+inode: symlink, letter case), an open run without
  gate-driver/ or missing a status for a section of the previous run, a
  missing --score/--geo record, a --geo that is not a JSON object, a missing
  watchlist, a probeRun without abThreshold, a tool under
  `tools/titan/results/` or the census CLI in the table (print-only; the path
  is normalised and compared without letter case, and a tool outside
  `tools/titan/` is refused), a tool missing from this tree, an output that
  cannot be written (every stdout record, every `--json` path, every argument
  under the out dir, the out dir itself), an output that is one of the inputs
  (data, plan, watchlist, --score, --geo, the band record beside a given
  --score; device + inode: hard link, letter case), an output inside a run
  dir (pre / base, cur, probe; judged on the REAL path, so an out dir that is
  a symlink into a run counts), an output that goes through a dangling
  symlink, a tools entry that is not a file or not a script of its runner
  (node: .mjs / .js / .cjs; python: .py), a watchlist that is not a readable
  regular file, a non-decimal band / threshold, a plan whose `lanes` is not an
  object, a `final.pre` that is not the plan's base, a closing read-out whose
  tree root has no `tools/wpt/refs`. Anything unplanned
  → gate-common runMain one line; a reader closing stdout early → one
  `REFUSED — could not finish: Error: write EPIPE` line, exit 2.
- `--print`: the rendered step list (one line per step, `[run refused: …]`
  marks a print-only tool, `SKIP — reason` a skipped step); runs that do not
  resolve print as their id. Exit 0.
- Library (readout-lib.mjs, which re-exports readout-verdict.mjs): `PROBE_STAGES, PROBE_AB_THRESHOLD, gateVerdict, probeVerdict` (round 4) and `SHEET_LISTS, STEP_IDS, DEFAULT_TOOLS, VALUE_KEYS,
  TOKEN_KEYS, LIBS, runRefusal, RUNNER_EXT, runnerProblem, spawnExit, isDecimal, censusBlindCells, templateProblem, fill, render, steps,
  shQuote, formatPrint, predictionTerms, pyTruthy, geoR6, sectionStatusText,
  cutBytes, textLines, grepHeadCut, tailCut, wcL, SUMMARY, censusLine,
  VERDICT_EXITS, countedExit, finalVerdict(r6, adj, ctl, unjudged), worstExit, openVerdictLine`. CLI exports `USAGE, parseArgs, checkData, prepare, main` (checkData / prepare live in readout-prepare.mjs; the runners `runFinal, runOpen, runProbe` in readout-run.mjs; the write-safety checks `sameDir, writableProblem, existingAncestor, insideDir, stepOutputs, checkRunnable, checkOutputs` in readout-paths.mjs).

Per-wave data for a new wave: commit `tools/titan/results/wave<NN>-gate/readout.json`
with `gateDir`, `final.cur`, `final.band` (+ `probeRun`/`abThreshold`,
`args` where a reader needs a flag the plan lacks), no `tools` key; call
`readout.mjs final --data … --wave <NN>`; the opening read-out passes the
PREVIOUS plan (`--wave <NN-1>`) or `--no-plan` with `open.watch`; each stage
probe is `readout.mjs probe --data … --wave <NN> --stage 1` (then `--stage 2`)
with the same data file.

## GOLDENS

| # | command | expected record | result | CI | local inputs / last green |
|---|---|---|---|---|---|
| G1 | `steps('final')` via `prepare(--data fixtures/readout/wave55.frozen.readout.json --wave 55 --print)` | every command of `wave55-gate/final55-analysis.sh` (blob fd4d4253…) — 12 commands (2 scores, geometry, adjudicate, probe-readout, control, ab-diff, 3 sheets, census, cells incl. the 73-test terms), shell variables expanded to the script's own defaults | PROJECTION(expanded-sh-commands): argv, `>` target and `2>&1` equal for all 12; dropped: the shell control flow around them (if/echo/grep), which the lib renders as step skips and summaries | yes | — |
| G2 | `predictionTerms(wave55-plan/expectations.json)` | `fixtures/cells/wave55.prediction-terms.txt` (the inline terms of final55-analysis.sh), count 73 | IDENTICAL | yes | — |
| G3 | cwd = mirror; `readout.mjs final --data fixtures/readout/wave55.readout.json --wave 55 --score tools/titan/results/wave55-gate/score-final.json --geo tools/titan/results/wave55-gate/geometry-final.json` | `wave55-gate/final/{sections.status.txt, adjudicate-final.txt, probe-readout.txt, control-final-union.txt, control-final-union.json, sheets-gained/gained-index.txt, sheets-lost/lost-index.txt, sheets-movers/movers-index.txt, red-square-census.txt, prediction-cells.txt}` | IDENTICAL (all 10). red-square-census.txt embeds the absolute run dir: IDENTICAL only where wave55-final resolves to the recorded path (this machine's campaign tree); elsewhere the test compares it, and stdout's census line, after the run-dir prefix — PROJECTION(census-run-dir-prefix) — so the golden holds on any machine that has the run | no | runs wave55-open, wave55-final + campaign refs; 2026-12-18 (re-run after the skeptic round; the projection branch also run green with TITAN_RUNS_ROOT through a symlink) |
| G4 | same run, stdout | `wave55-gate/final/final55-analysis.out.txt` | PROJECTION(drop-probe-to-final-line): line 34 only (`rc=0` in the record, `no wave55-probe run (a calibration run)` here: wave55-probe was pruned); the other 44 of its 45 lines byte-equal | no | same; 2026-12-18 |
| G5 | cwd = mirror with `fixtures/watchlist-check/wave55.watchlist-746.txt` at `tools/titan/results/wave55-plan/watchlist.txt`; `readout.mjs final --data … --wave 55 --geo …` (scoring mode) | `wave55-gate/score-final.json`, `score-final.movers0.txt`, `score-final.movers0005.json`, `score-final.txt` | IDENTICAL (all 4) | no | runs wave55-open, wave55-final; 2026-12-18 |
| G6 | cwd = mirror; `readout.mjs open --data fixtures/readout/wave55.readout.json --wave 54` | `wave55-gate/{sections-open.status.txt, score-open.txt, score-open.json, score-open.movers0.txt, score-open.movers0.json, watchlist-check.wave55-open.txt}` | IDENTICAL (all 6) | no | runs wave54-final, wave55-open; 2026-12-18 |
| G7 | same run | `wave55-gate/control-open.{txt,json}` (written by the wave-54 reader) | PROJECTION(v1-keys), control-check lane's projection: txt — `, N may-move, N ring-fenced` dropped on `total ` lines; json — `missingCarriers`, `mayMove`, `ringFenced`, `totals.<pf>.{mayMove,ringFenced}`, `sections.<sec>.<pf>.{mayMove,ringFenced}` dropped, then bytes | no | same; 2026-12-18 |
| G8 | `final/probe-to-final.txt` | — | NOT REPRODUCIBLE(run wave55-probe pruned 2026-11-17) | — | — |
| G9 | sheet PNGs | — | NOT COMPARED (CONTRACT §2: PNGs are never byte goldens; the index files are, G3) | — | — |
| G10 | wave-54 closing records, stage1/stage2 read-outs, readers-calibration.txt, toolkit-proofs.txt | — | NOT REPRODUCIBLE (wave54-open absent; stage-readout55.sh lost; the proofs write into the tree) — scope/readout.md out of scope | — | — |

The CI proof rows are G1 and G2 (plus the end-to-end wave-97 tests, which
drive every shared reader). Replays recorded in `goldens.out.txt`.

## TESTS

`tools/titan/readout.test.mjs`: 35 top-level tests, static list (24 + 8
added in the skeptic round + 3 in round 3; a top-level `after()` removes the
scratch tree and registers no test).

- with local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`):
  `# tests 35` / `# pass 35` / `# fail 0` / `# skipped 0`
- CI shape (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/readout.test.mjs`):
  `# tests 35` / `# pass 32` / `# fail 0` / `# skipped 3` (the three local goldens: "no gate runs on this machine")
- campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/readout.test.mjs`):
  `# tests 35` / `# pass 35` / `# fail 0` / `# skipped 0`
- `TITAN_PYTHON=/usr/bin/python3` (3.9.6), no runs / tree: `# tests 35` / `# pass 32` / `# skipped 3`
- Round-3 tests (all CI): `round 3 N1 N7` (open score crash → UNFINISHED;
  probe-readout / probe → final / a sheet refusing → UNFINISHED);
  `round 3 N2 N5 N6` (13 refusals before any write, cwd and the runs under
  it unchanged byte for byte); `round 3 N3 N4` (re-read with --score and
  --out draws the sheets; the band record is an input; an alias pre HOLDS).
  Changed in round 3 (toward the new rule, none weakened): the census and
  prediction-lookup tests now expect exit 2 UNFINISHED; S3's refusing
  control expects the UNFINISHED line; the FAILS test's plan gained the
  `units` its prediction lacked and pins `rc=0` for probe-readout; the
  refusal snapshot records symlinks.
- Skeptic-round tests (all CI): `skeptic (unit)` (runRefusal spellings,
  spawnExit, isDecimal, lanes shapes, REFUSED in the summary greps, blind
  census cells); `skeptic (CI): every DEFAULT command renders its pinned
  argv` (all 13 final + 5 open commands, literal); `skeptic S1` (scoring /
  read-out score / geometry stop); `skeptic S3` (open worst exit 1 by a
  leak, 1 by the watchlist, 2 by a refusal; section count; control
  summary); `skeptic S4` (probe→final record, census of the current run,
  cells and sheets open → final, sections OK count); `skeptic S2 S5 S7 S8
  S9 S10 S11` (17 refusals, cwd unchanged byte for byte; the letter-case
  one runs only on a case-insensitive volume); `skeptic S6 S12 S13` (--out
  takes every record, a --score kept under out is an input, a refusing
  lookup counts no rows, runs as paths); `skeptic S2: a census …` (blind
  refs → REFUSED line).

Kinds:
- unit (CI, 13): parseArgs ×2, checkData, predictionTerms (synthetic),
  geoR6, sectionStatusText, grep/tail/cut/wc emulation, finalVerdict /
  worstExit, fill/render/steps, runRefusal at run time, symlink launch,
  EPIPE, forward-use literal scan.
- committed-record golden (CI, 2): G2 prediction terms; G1 frozen tools table.
- end to end on a synthetic wave 97 (CI, 6): `--print` with the DEFAULT table
  (every spawned tool exists under tools/titan/ outside results/, plan readers
  carry `--exp`); `final` HOLDS through every shared reader; `open` five steps
  (band reaches score-gate, no --watch at movers 0); refusals before any
  write (18 cases; the letter-case one runs only on a case-insensitive volume); FAILS / UNFINISHED verdicts; non-gating census failure + a tool that
  cannot start.
- local-run golden (3): G3+G4, G5, G6+G7. Run ids in goldens.json `runs`:
  wave54-final, wave55-open, wave55-final.
- Python: none of the 35 tests spawns Python (the geometry step is given
  `--geo` everywhere; one test checks that a missing interpreter is exit 2).
  0 Python tests ran; nothing to skip for PIL / numpy.
- Literal-run guard: no code line spells `runs/wave<N>-` or
  `'runs', 'wave<N>-'` (checked by grep).

## MUTATIONS

Protocol: in place, one mutation at a time (`mutations.runner.py.txt`): copy →
sha256 → replace one exact anchor → `node --test --test-name-pattern <target>
tools/titan/readout.test.mjs` with local inputs → copy back → sha256 verify.
All 32 rows in `mutations.out.txt`: the target test failed (fail 1, pass 0)
and the file was restored (readout.mjs 2d4c1bcb…, readout-lib.mjs 1b5adcfb…,
wave55.frozen.readout.json e49784b9… before = after).

- M1 parseArgs repeat check off → "parseArgs: a flag twice…" FAILED
- M2 two-plan check off → "parseArgs: one kind…" FAILED
- M3 unknown top-level data key allowed → "checkData…" FAILED
- M4 non-corpus rows kept in the terms → "predictionTerms: final55…" FAILED
- M5 terms not sorted → "golden (CI): predictionTerms…" FAILED
- M6 empty list truthy → "geoR6…" FAILED
- M7 status sorted without the .status suffix → "sectionStatusText…" FAILED
- M8 cut by characters, not bytes → "grepHeadCut…" FAILED
- M9 a refusal counted as FAILS → "finalVerdict…" FAILED
- M10 unknown placeholder passed through → "fill / render…" FAILED
- M11 frozen table ab-diff threshold 0.003 → "golden (CI): the wave-55 per-wave tools table…" FAILED
- M12 DEFAULT adjudicate without {plan} → "forward (CI)…" FAILED
- M13 runRefusal off for results/ → "a per-wave tool…" FAILED
- M14 main guard = plain argv path test → "launched through a symlink…" FAILED
- M15 DEFAULT control without {runsRoot} → "end to end (CI): wave 97 final…" FAILED
- M16 DEFAULT scoreOpen without --movers band → "end to end (CI): wave 97 open…" FAILED
- M17 same-run check off → "refusals happen before any write…" FAILED
- M18 verdict ignores adjudicate → "a failing reader…" FAILED
- M19 census summary cut 199 → "local golden: wave-55 final with…" FAILED
- M20 scoreReadout at 0.01 → "local golden: wave-55 final scoring…" FAILED
- M21 movers-0 open score gets --watch → "local golden: wave-55 open…" FAILED
- M22 a wave literal in a code line → "forward use: no wave literal…" FAILED
- M23 stdout EPIPE handler removed → "a reader that closes stdout early…" FAILED
- M24 abThreshold check off → refusals test FAILED
- M25 --geo shape check off → refusals test FAILED
- M26 out-exists-as-file check off → refusals test FAILED
- M27 tool-exists check off → refusals test FAILED
- M28 watchlist-exists check off → refusals test FAILED
- M29 census catch rethrows → "non-gating steps…" FAILED
- M30 unstartable tool counted as 1 → "non-gating steps…" FAILED
- M31 partial-open-run check off → refusals test FAILED
- M32 STALE check off → refusals test FAILED

Skeptic round (2026-12-18), on a MIRROR copy (rsync of tools/titan without
results/ and runs/ + `git archive HEAD` of the per-wave folders the tests
read; the worktree was never edited by a mutant): runner
`mutations.skeptic.runner.py.txt`, 43 rows in `mutations.skeptic.out.txt`,
each: the targeted tests fail (fail ≥ 1) and the mirror file equals the
worktree file again (restored true). Env per row: `ci` = the CI shape (no
runs, no tree, no python), `local` = local inputs.

- K1 scoreOfRecord stop removed → skeptic S1 FAILED
- K2 scoreReadout stop removed → skeptic S1 FAILED
- K3 geometry stop off → skeptic S1 FAILED
- K4 spawnExit: signal counts 0 → skeptic (unit) FAILED
- K5 spawnExit: no-start counts 1 (old M30) → non-gating steps FAILED
- K6 open exit = worstExit([]) → skeptic S3 FAILED
- K7 watchlist exit not pushed → skeptic S3 FAILED
- K8 open section count without the OK filter → skeptic S3 FAILED
- K9 final section count without the OK filter → skeptic S4 FAILED
- K10 open `--- control` summary removed → skeptic S3 FAILED
- K11 probeToFinal runs swapped, threshold 0.9 → skeptic (CI) pin + S4 FAILED
- K12 geometry runs swapped, --json dropped → skeptic (CI) pin FAILED
- K13 sheets pre/cur swapped → pin + S4 FAILED (CI shape)
- K14 cells pre/cur swapped → pin + S4 FAILED (CI shape)
- K15 controlOpen pre pre → pin + S3 FAILED (CI shape)
- K16 census on preDir → skeptic S4 FAILED (CI shape)
- K17 decimal check off → skeptic S2 S5 … FAILED
- K18 isDecimal accepts any character → skeptic (unit) FAILED
- K19 lanes shape check off → unit + refusals FAILED
- K20 pre ≠ base refusal off → refusals FAILED
- K21 pre-as-base normalisation off → skeptic S6 S12 S13 FAILED
- K22 output = input check off → refusals FAILED
- K23 inside-run-dir check off → refusals FAILED
- K24 --json outputs not collected → refusals FAILED
- K25 out-dir argument outputs not collected → refusals (sheets dir) FAILED
- K26 a --score under out counted as an output → skeptic S6 … FAILED
- K27 watchlist readable check off → refusals FAILED
- K28 tree-root refs check off → refusals FAILED
- K29 census blind-ref check off → skeptic S2: a census FAILED
- K30 runRefusal without normalise → unit + refusals FAILED
- K31 runRefusal case-sensitive → unit FAILED
- K32 outside-tools/titan check off → unit + refusals FAILED
- K33 adjudicate grep without REFUSED → unit FAILED
- K34 probe-readout grep without REFUSED → unit FAILED
- K35 rows printed on a failed lookup → skeptic S6 … FAILED
- K36 open watchlist record named from {cur} → pin + S6 FAILED
- K37 --out does not move the score records → skeptic S6 FAILED
- K38 prediction-row error not turned into a usage refusal → refusals FAILED
- K39 'file' kind check off (a --json path that is a dir) → refusals FAILED
- K40 watchlist isFile check off → refusals FAILED
- M13b / M26b / M28b: old M13, M26, M28 re-anchored on the new code → their
  original tests FAILED.
- S14 (changed local golden), by hand on the mirror: the census line format
  changed (`PASSING  red`) with TITAN_RUNS_ROOT through a symlink →
  "census PROJECTION(run-dir-prefix)" FAILED; `censusCut 199` with the
  symlink → "stdout line 40 (census, run-dir prefix)" FAILED; `censusCut
  199` with the plain path → "stdout line 40" FAILED. Mirror file restored
  (cmp equal) after each.

Round 3 (2026-12-18), on a MIRROR copy (runner `mutations.r3.runner.py.txt`,
25 rows in `mutations.r3.out.txt`, CI shape, `--test-name-pattern` on the
targeted tests; every row: the targeted test fails and the mirror file
equals the worktree file again, restored=True):

- R1 open step pushes the raw exit → round 3 N1 FAILED
- R2 open verdict line never UNFINISHED → skeptic S3 + round 3 N1 FAILED
- R3 score steps take exit 1 as a verdict → unit + round 3 N1 FAILED
- R4 a refusing census not counted → non-gating steps + skeptic S2: a census FAILED
- R5 / R6 / R7 probe-readout / probe → final / sheet refusal not counted → round 3 N1 FAILED
- R8 prediction lookup refusal not counted → skeptic S6 S12 S13 FAILED
- R9 finalVerdict ignores the unjudged list → unit + non-gating steps FAILED
- R10 existing ancestor not real-pathed (reviewer's N2) → round 3 N2 FAILED
- R11 dangling-symlink check off → round 3 N2 FAILED
- R12 run dirs without the probe run, R13 without the pre / base run (N6) → round 3 N2 FAILED
- R14 inputs without the data file, R15 the plan entry → null (N6) → round 3 N2 FAILED
- R16 the watchlist R_OK line deleted (N6) → round 3 N2 FAILED
- R17 control summary grep without REFUSED (N6) → skeptic (unit) FAILED
- R18 band record under --out even with --score (N3) → round 3 N3 FAILED
- R19 the given band record not an input → round 3 N3 FAILED
- R20 alias pre keeps the alias dir (N4) → round 3 N3 N4 FAILED
- R21 tool isFile check off, R22 runnerProblem accepts any extension (N5) → round 3 N2 (+ unit) FAILED
- R23 census TITAN_DEBUG stack not printed → skeptic S2: a census FAILED
- R24 open watchlist step counted by the score rule → skeptic S3 FAILED
- R25 open step line hides `(did not finish: counted as 2)` → round 3 N1 FAILED

The 32 in-place rows above (M1–M32) were proven on the pre-skeptic files; the
anchors of M13, M26, M28 and M30 no longer exist (rewritten) and are re-proven
as M13b, M26b, M28b and K5.

## DEVIATIONS FROM CONTRACT

1. File length: RESOLVED in round 4 (readout-probe). readout.mjs (CLI) and
   readout-lib.mjs (tables) were split into six code files, none past ~300
   lines (sizes in ROUND 4 — readout-probe); the four new files need §3
   ownership and code-paths lines — ORCHESTRATOR REQUESTS 1 and 4.
2. Wave-specific values (runs, band, probe run, threshold) come from the
   per-wave data file (`--data`), not from an optional expectations key /
   CLI flag (§2 Parameters). The §3 readout decision mandates per-wave data
   with a tools table; flags for the same values would be a second source.
   `pre` still falls back to `exp.base` (§2 `--base` rule).
3. Exit 2 where the frozen closing read-out exited 1: when R6, adjudicate or
   the union control exits 2, or a gating tool cannot start, the verdict line
   says `UNFINISHED` and the exit is 2 (the exit-code rule: a refusing reader
   judged nothing). The frozen script printed FAILS / exit 1. No record pins it.
   Skeptic round: a scoring step that exits non-zero, or a geometry gate exit
   other than 0 / 1 / 3, now stops the read-out (UNFINISHED, exit 2) — the
   frozen script went on and read whatever older score record was in the gate
   folder. Failure path only; no record changes.
4. New refusals no frozen copy had (no record pins them): pre and cur the same
   run dir; an opening run without gate-driver/ or with a section of the
   previous run missing its status (the partial-run guard map/… proposed); a
   frozen per-wave tool or the census CLI in a tools table is print-only.
5. The red-square census line is formatted here (`censusLine`, from
   censusRun()'s summary and the exported RED_SQUARE_PREDICATE) because the
   census CLI must not be called and does not export its one-line format — a
   duplicated format string, not duplicated logic. See ORCHESTRATOR REQUESTS 3.
6. The opening read-out's stdout is a new format (open56's step lines and
   summaries plus a header and a final line); no record of an opening stdout
   exists (open55-readout.sh lost, open56 never run).
7. Skeptic-round refusals no frozen copy had (failure paths only; every
   wave-55 golden re-ran byte-identical): a non-decimal band / abThreshold;
   a plan whose `lanes` is not an object; `final.pre` naming a run other
   than the plan's base (frozen final55-analysis.sh with PRE=wave54-final
   ran on and printed probe-readout `rc=2 ORDER…` / adjudicate `rc=2`, FAILS
   exit 1 — skeptic S10; the shared read-out now refuses before running);
   an output that is an input or lies inside a run dir; a watchlist that is
   not a readable regular file; a closing read-out whose tree root has no
   `tools/wpt/refs`; any tool path outside `tools/titan/` after
   normalisation.
8. The adjudicate and probe-readout summary greps carry one more
   alternative, `REFUSED` (the control grep had it), so a refusing reader's
   reason is printed under its exit line. Neither wave-55 record contains the
   word (grep -c → 0), so the recorded stdout is unchanged (G4 re-run).
9. Round 3 (verify.md), documented differences from the frozen copies, all on
   failure paths (every wave-55 golden re-ran byte-identical,
   `goldens.r3.out.txt`):
   a. open: a score step that exits 1 (score-gate crashed) counts as 2 —
      open56-readout.sh took the raw worst exit (1). Input: `round3-repro`
      N1 (the previous run's manifest cut short): frozen rule exit 1, shared
      `OPENING READ-OUT UNFINISHED — worst step exit 2 (…)`, exit 2. The open
      last line reads UNFINISHED whenever the worst counted exit is 2.
   b. final: a NON-gating step that did not judge (probe-readout, ab-diff, a
      review sheet or the prediction lookup counted 2, or a census REFUSED)
      makes the read-out UNFINISHED, exit 2 — final55-analysis.sh computed the
      verdict from R6, ADJ and CTL only and printed HOLDS / exit 0. Input:
      `round3-repro` N7 (one ref deleted: census REFUSED) and the S12 input
      (a refusing lookup). The verdict line gains `· did not judge: …` only
      in that case, so the HOLDS / FAILS lines are unchanged. Supersedes the
      S12 "refuted (verdict)" disposition. The rule also caught a fixture
      error: the FAILS test's plan had a prediction with no `units`, on which
      probe-readout refused (now given `units`).
   c. `--score` given: the band record (sheets) is read BESIDE `--score`;
      the frozen SCORE5 default was `$G/score-final.movers0005.json`
      whatever SCORE was. Same path when `--score` is in the gate folder (the
      wave-55 re-read); differs for e.g. `--score o1/score-final.json` with
      gateDir g97 (frozen: g97/…, shared: o1/…).
   d. adjudicate / union control exits other than 0 / 1 / 2 count as 2
      (UNFINISHED) where finalVerdict read them as FAILS. Neither documents
      one (round 4: probe-readout does have a verdict 3; see ROUND 4).
   No differential test depends on the old behaviour (G1 is print-only; no
   committed record holds an UNFINISHED or a non-gating refusal).

## ORCHESTRATOR REQUESTS

1. `tools/titan/code-paths.txt`, reader block (the read-out reads finished runs; it is not built into a device run):
   ```
   :(exclude)tools/titan/readout.mjs
   :(exclude)tools/titan/readout-lib.mjs
   :(exclude)tools/titan/readout-verdict.mjs
   :(exclude)tools/titan/readout-prepare.mjs
   :(exclude)tools/titan/readout-run.mjs
   :(exclude)tools/titan/readout-paths.mjs
   ```
   (the last four are new in round 4, readout-probe: the split of readout.mjs / readout-lib.mjs)
2. `tools/titan/README.md`, one row in the shared-tools table (round 4: probe mode and the split files added):
   `| readout.mjs (+ readout-lib.mjs, readout-verdict.mjs, readout-prepare.mjs, readout-run.mjs, readout-paths.mjs) | the gate read-out: probe (a stage-1 / stage-2 device probe: the plan's readOut commands — ab-diff, score at --movers 0, probe-readout, control-check, geometry gate — over the stage's run and sections; exit 0 HOLDS / 1 FAILS / 2 UNFINISHED or refused), open (sections, score at the band + watchlist, score at --movers 0, control, watchlist check; exit = worst step) and final (sections, scores, geometry R6, adjudicate, probe-readout, union control, probe→final ab-diff, review sheets, red-square census, prediction cells; exit 0 HOLDS / 1 FAILS / 2 UNFINISHED or refused); every command rendered from a tools table (default = the shared tools) | node tools/titan/readout.mjs <open|final|probe> --data <gate>/readout.json (--exp f | --wave NN [| --no-plan]) [--score f] [--geo f] [--stage 1|2 [--run id] [--sections a,b]] [--out d] [--runs-root d] [--tree-root d] [--print] | replaces wave54-gate/final54-analysis.sh, wave55-gate/final55-analysis.gen.py + final55-analysis.sh, wave56-gate/open56-readout.sh, and the lost wave55-gate/stage-readout55.sh |`
3. `tools/titan/red-square-census.mjs`: export the one-line summary format
   (e.g. `export function summaryLine(runDir, summary)`, used by its own CLI)
   so readout-lib's `censusLine` can be deleted. Until then G3's
   red-square-census.txt row pins the two formats together.
4. Ownership (CONTRACT §3, row "readout"): add the four code files split out
   in round 4 (readout-probe) — `readout-verdict.mjs`, `readout-prepare.mjs`,
   `readout-run.mjs`, `readout-paths.mjs` — and `fixtures/readout/probe97/`
   (already under `fixtures/readout/`).
5. `tools/titan/fixtures/README.md`, one row (round 4: probe97/ added):
   `| readout/ | probe97/ (the plan plan-build.py writes for fixtures/plan/synthetic, generatedWith replaced; the probe differential's plan); goldens.json (runs wave54-final/wave55-open/wave55-final, commits [], the frozen-table markers, the local goldens' record lists, provenance of the vendored open56-readout.sh.txt); wave55.readout.json (wave-55 read-out data, shared readers) and wave55.frozen.readout.json (the same plus the per-wave tools table, print-only); wave56/open56-readout.sh.txt verbatim (untracked source, provenance only); synthetic runs built in os.tmpdir() |`
6. Doc test count: readout.test.mjs adds 46 tests to the tooling suite (24 + 8 from the skeptic round + 3 from round 3 + 5 from round 4 readout-fix + 6 from round 4 readout-probe); restamp the three docs.
7. The probe read-out's differential reads `fixtures/readout/probe97/expectations.json`, the plan the shared
   `plan/plan-build.py` writes for `fixtures/plan/synthetic`. If the plan-build lane changes plan-build.py or that
   fixture after this step, `probe fixture (local python)` turns red where Python runs (not on CI); refresh with
   `cp tools/titan/results/shared-toolkit/readout/probe97-regen.mjs.txt "$T/regen.mjs" && node "$T/regen.mjs" "$PWD"`
   from the tree root (it rewrites only the two probe97 files) and re-run readout.test.mjs.

## FOLLOW-UPS

- (round 4, probe) The stage read-out writes the plan's records only (ab-diff,
  score at --movers 0, floors, controls, geometry). Wave 55's lost runner also
  wrote a sections status, a 0.005 score, review sheets and prediction cells
  for each stage; adding them means new plan-side commands first (plan-build
  owns the readOut strings), then steps here.
- (round 4, probe) No CI test executes the default geometry gate of the probe
  read-out (as for the closing read-out); its argv is pinned against the
  plan's string, its run is the geometry lane's.

- `cut -c` is emulated in BYTES (BSD cut on the wave-55 host, LC_CTYPE=C); a
  UTF-8 locale cut would count characters. No wave-55 summary line was long
  enough for the two to differ.
- Section-status order is file-name byte order including `.status` (the bash
  glob in the frozen script); `css-text-decor` sorts before `css-text`. Kept for
  byte identity; a human might expect the other order.
- The fixed headings keep wave-55 prose that names its own mechanics ("terms
  emitted … by the generator", "R1-R5", "probeRun's sections"); kept verbatim
  for byte identity.
- Open read-out takes its control plan from the plan flag (the wave-55 record
  used the previous wave's plan, `--wave 54`); wave 56 meant `--no-plan`. The
  wave's choice is a flag, not a default.
- The frozen read-out printed the census / review-sheets / probe-readout
  exits without gating on their VERDICTS; kept for exit 1. A refusal (counted
  2) of any of them now makes the read-out UNFINISHED (deviation 9b).
- The probe→final step will start reproducing `probe-to-final.txt` only for a
  wave whose probe run is still on disk.
- A review sheet's exit is not printed on its own line (the frozen stdout
  shows only each sheet's last line); a refusing sheet is named on the
  verdict line only. Adding an `rc=` line would change the recorded stdout.
- A node crash exits 1, like a reader's verdict: it cannot be told apart by
  the exit for readers whose verdicts include 1 (adjudicate, probe-readout,
  control-check, watchlist-check, the geometry gate; for the readers with no
  exit-1 verdict it counts 2 since round 4). Round 3 refuses the tools
  entries node cannot load (not a file, not .mjs/.js/.cjs) before the run;
  a reader that crashes at run time with exit 1 still reads as its verdict.
- The census REFUSED line reuses gate-common `unfinishedLine` (`(exit 2;
  TITAN_DEBUG=1 prints the stack)`); since round 3 both halves are true
  (the read-out exits 2; TITAN_DEBUG prints the census stack).
- Score-gate's own stack still reaches stderr when it crashes (its stderr is
  merged into its record for the open steps, inherited for the closing
  ones); score-gate is orchestrator-owned.
- The default geometry command is pinned in CI by its rendered argv (skeptic
  (CI) pin test) and by the skeptic's own differential; no CI test EXECUTES
  gate.py (it needs PIL / numpy and real captures). A synthetic geometry run
  would be the geometry lane's fixture, not this lane's.
- With `--wave NN` the plan is read from this tool's tree while the default
  watchlist path is cwd-relative (skeptic "smaller observations"); the
  goldens rely on it. Left as is; `final.watch` / `open.watch` override.

## SKEPTIC ROUND

Findings in `skeptic.md` (2026-12-18). Each reproduced first
(`skeptic-repro.sh.txt`, "before" half of `skeptic-repro.out.txt`), then
re-run after the fix ("after" half). Tests after: 32 / 32 local, 32 / 29 + 3
skipped CI shape; goldens re-run byte-identical (`goldens.out.txt`).

- S1 fixed — runFinal stops after a scoring step with exit ≠ 0 (and a geometry exit ∉ {0,1,3}): `FINAL READ-OUT UNFINISHED — scoreOfRecord exit 1: no reader runs …`, exit 2, older score record untouched (repro: run 2 exit 0 HOLDS → exit 2). Test `skeptic S1`; mutants K1–K3.
- S2 fixed — a closing read-out whose tree root has no `tools/wpt/refs` is refused before anything runs (repro: exit 0 HOLDS → exit 2, the wave-55 repro without TITAN_TREE_ROOT likewise); a census with any scored cell whose ref cannot be read writes one REFUSED line instead of a count. Tests `skeptic S2 S5 …` (no refs), `skeptic S2: a census …`; K28, K29.
- S3 fixed — new test `skeptic S3`: open with a leaking control (worst 1), an unmatched watchlist line (worst 1), a refusing control (worst 2), plus the section and control summaries; the signal case pinned through the new pure `spawnExit` (unit). The skeptic's O6 O6b O7 O9 O9b O26 are K6 K7 K4 K9 K8 K10, all killed.
- S4 fixed — new CI test pins every DEFAULT command's rendered argv / record / 2>&1; `skeptic S4` checks behaviour: probe-to-final record (`exclude=synth-probe include=synth-final`, `|Δ| ≥ 0.002`), census of the current run (PASSING red 1), cells and sheets open → final, sections OK 1 / 2. O16 O20b O17 O19 O27 O29 = K11–K16, all killed in the CI shape.
- S5 fixed — band / abThreshold must be a plain non-negative decimal (`0.005x` → exit 2 one line; was exit 0 `movers(|Δ|>=NaN)`). K17, K18.
- S6 fixed — `--out` moves every record, the six score / geometry records included (repro: 4 files under the cwd → none). Test `skeptic S6 …`; K37.
- S7 fixed — every output is compared (device + inode) with every input (data, plan, watchlist, --score, --geo) and checked not to be inside a run dir, before anything runs (repro a/b/c/d: exit 0 → exit 2, input sha unchanged cf9d112b… = cf9d112b…). K22–K26.
- S8 fixed — runRefusal normalises the path (posix.normalize), compares `results/` and the census CLI without letter case, and refuses anything outside `tools/titan/` (repro: marks 1/0/0/0/0/0/0 → 1/1/1/1/1/1/1). K30–K32. No realpath step: it would only matter for a symlink inside tools/titan/, which no test may create in W.
- S9 fixed — predictionTerms throws unless `lanes` is an object; prepare turns any prediction-row error into a usage refusal (repro: exit 0 HOLDS → exit 2 one line). K19, K38.
- S10 fixed — `final.pre` naming a run other than the plan's base is refused up front (the S10 differential's input now refuses before running; listed as deviation 7); REFUSED added to the adjudicate / probe-readout summary greps (deviation 8). K20, K33, K34.
- S11 fixed — the watchlist must be a readable regular file; writableProblem covers every `--json` path and every argument under the out dir, by kind (repro: 34 stderr lines / 12 stack lines → 2 lines / 0; 15 files written → 0). K24, K25, K27, K39, K40. Child stderr is still inherited for steps the frozen script did not redirect.
- S12 fixed (rows) / refuted (verdict) — a lookup that exits ≠ 0 prints `prediction cells rc=N (no rows counted …)` and no `rows:` (K35); non-gating refusals keeping HOLDS is the frozen design, stated in CLI and FOLLOW-UPS.
- S13 fixed — the opening watchlist record is named `watchlist-check.<basename of cur>.txt` (`{curName}`); a `final.pre` that is the base's run by path is passed on as the base id (repro: dir tree → `watchlist-check.synth-open.txt`; exit 2 → exit 0 HOLDS). K21, K36.
- S14 fixed — the local golden compares the census record and stdout's census line after the run-dir prefix when the run is reached by another path (IDENTICAL at the recorded path); GOLDENS G3 says so. Proven both ways with TITAN_RUNS_ROOT through a symlink (green; and failing under two mutants).

## ROUND 3

Closing reviewer's findings in `verify.md` (N1–N7). Resumed from STATUS:
COMPLETE with the round-2 digests equal on disk (no unrestored mutation).
Each finding reproduced first exactly as written (all seven gave the
observed result), then fixed; re-run in `round3-repro.out.txt`. One rule
instead of per-case guards: readout-lib `countedExit` (a step's exit counts
only when it is one of that step's verdicts, else 2) drives both read-outs,
and any step counted 2 makes either read-out UNFINISHED, exit 2.

- N1 (MAJOR) fixed — open counts each step by countedExit: score-gate's exit 1 (a crash) counts 2; last line `OPENING READ-OUT UNFINISHED — worst step exit 2 (did not judge: score (movers 0.005), score (movers 0))`, exit 2 (repro: exit 1 → exit 2). Class: final's stops use the same rule; non-gating closing steps too (N7). Test `round 3 N1 N7`; R1–R3, R24, R25.
- N2 fixed — existingAncestor real-paths the nearest existing ancestor before the inside-a-run test, and refuses a dangling symlink on the way (sibling: a write through it would create its target anywhere). Repro: exit 0 + 15 files in the run → exit 2, 0 files. Test `round 3 N2 N5 N6`; R10, R11.
- N3 fixed — with `--score` the band record is the one beside it (an input, so an output that is it is refused). Repro: `no reread/score-final.movers0005.json` → `1 cells → 1 sheet(s) in reread/sheets-gained`. Deviation 9c. Test `round 3 N3 N4`; R18, R19.
- N4 fixed — a `final.pre` that is another name of the base also hands score-gate the base's run dir. Repro: adjudicate exit 2 ORDER alias-run, exit 2 → adjudicate exit 0, HOLDS. Test `round 3 N3 N4`; R20.
- N5 fixed — a tools entry that is not a file, or not a script of its runner, is refused before the run. Repro: four tools exit 1 FAILS → exit 2 REFUSED. Test `round 3 N2 N5 N6`; R21, R22.
- N6 fixed — every listed branch now pinned: probe run and pre run in runDirs, the data file and the plan in inputs, the unreadable watchlist (chmod 000; skipped only as root), REFUSED in the control grep. R12–R17 all killed.
- N7 (and item 4) fixed — a census REFUSED (or any non-gating step counted 2) makes the closing read-out UNFINISHED, exit 2, named on the verdict line (`· did not judge: census`); TITAN_DEBUG prints the census stack the line mentions. Repro: exit 0 HOLDS → exit 2 UNFINISHED. Deviation 9b. Tests `non-gating steps`, `skeptic S2: a census`, `skeptic S6 S12 S13`, `round 3 N1 N7`; R4–R9, R23.

Tests (static list, 35):
- local inputs: `# tests 35` / `# pass 35` / `# fail 0` / `# skipped 0`
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 35` / `# pass 32` / `# fail 0` / `# skipped 3` (the three local goldens)
- campaign-like (`camp-sim.sh`): `# tests 35` / `# pass 35` / `# fail 0` / `# skipped 0`
- `TITAN_PYTHON=/usr/bin/python3` (3.9.6): `# tests 35` / `# pass 32` / `# skipped 3` (no test spawns Python)

Goldens re-run (`goldens.r3.out.txt`, cmp per file, mirror cwd): G3 10 / 10
IDENTICAL, inputs unchanged, G4 stdout differs in line 34 only; G5 4 / 4
IDENTICAL; G6 6 / 6 IDENTICAL; G7 control-open.* differ as expected
(PROJECTION(v1-keys), checked by the test). All exit 0, 0 stderr bytes.

Write discipline: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'` → empty;
`git status --short -- 'tools/titan/results/wave5*'` → empty; no `runs`,
`tools/titan/runs` or `tools/wpt` in W; no `readout-test-*` / `readout-*`
temp dir left by my runs. Forward-use grep: 4 hits, comment lines of
readout-lib.mjs (21, 26, 28, 35). No code line of the test spells
`runs/wave<digits>-`. Digests: FILES above.

## ROUND 4

Last fix round: verify3.md A–D and cross/verdict-integrity.md S1 and S4
(readout's side). Started from STATUS: COMPLETE with the round-3 digests equal
on disk (no unrestored mutation). Each item reproduced first, then fixed for
the class; every new branch pinned and shown killable on a mirror copy
(`mutations.r4.runner.py.txt` → `mutations.r4.out.txt`: 18 mutants, whole
file, CI shape, 18 KILLED, every mirror file restored and sha-verified; the
reviewers' own mutants are Q1–Q4).

- (1) verify3 A — FIXED. readout-lib `VERDICT_EXITS` is now the complete table of every spawned step's DOCUMENTED verdict exits, read from each reader's header (score-gate, ab-diff, review-sheets, cells: 0; geometry gate and probe-readout: 0 / 1 / 3; adjudicate, control-check (both steps), watchlist-check: 0 / 1) with NO default (`countedExit` throws for a step without a row). Repro (B1, probe-readout exit 3 with adjudicate failing R2): `UNFINISHED`, exit 2 → `FINAL READ-OUT FAILS … adjudicate exit 1`, exit 1; B2 (the cell in `expected.unmeasuredNow`): exit 2 → `HOLDS`, exit 0. Class: the same default also gave ab-diff / review-sheets / the cells lookup an exit-1 verdict they never document (verify3 minor 1) — now counted 2. Tests `round 4 A (unit)` (every (step, exit) pair for exits 0 1 2 3 4 7 137 null undefined "0", the DEFAULT tool of each step, and the header phrase each row is read from, so a reader that changes its documented exits fails here) and `round 4 A C` (end to end); Q1, Q5–Q7.
- (2) verdict-integrity S1 — FIXED. A `--score` / `--geo` record, and the band record beside `--score` (the sheets draw from it: the sibling), must be a record of final.pre → final.cur: its `prev` / `cur` (score) or `base` / `run` (geometry) must equal the canonical ids — the basename of the resolved run dir, what score-gate records — else exit 2 before any write (`REFUSED — --score … is a record of synth-open → synth-final, but this read-out is of synth-open → synth-bad (final.pre → final.cur, by run dir): …`). Repro (the reviewer's world.mjs, case 3): `FINAL READ-OUT HOLDS`, exit 0 → that REFUSED line, exit 2, the `--out` dir never created; cases 1 / 2 unchanged (HOLDS 0 / FAILS 1). Test `round 4 S1` (both stale, geo stale, score stale, band record stale, a geometry record naming the run by path, another base, a score record without prev; the bad run's own records still FAIL, exit 1); Q8–Q11.
- (3) verdict-integrity S4, readout's side — FIXED. Readers whose records are paired with score-gate's now get canonical ids: adjudicate and probe-readout `--base {preId}` (they compare the string with the score record's prev), the geometry gate `{curRun}` / `--base {preRun}` (the id when that id finds the same dir by the same lookup, else the resolved dir) — so gate.py records the id even before the geometry lane's change, and the given records are compared by canonical id (item 2). Test `round 4 S4`: the good and the bad run each named by id, by absolute path, by `runs/<id>`, with a trailing slash and as `runs/./<id>/.` — same exit and byte-equal verdict line; `--print` shows the id reaching gate.py, a run outside every runs root reaching it as its dir, and (plan without base, final.pre by path) `--base synth-open` for adjudicate / probe-readout / gate.py, end to end HOLDS; Q11–Q17.
- (4) verify3 B — FIXED. The EPIPE test no longer races: the CLI's stdout is the write end of a FIFO whose only reader was opened non-blocking and closed before the spawn (no shell; a first bash/FIFO attempt hit EINTR on macOS bash 3.2 in 9 of 356 loaded runs and was dropped). Stress, 12 normal-priority spinners, niced loop, 80 s: wrong in 0 of 912 runs. Q18 (handler removed) KILLED.
- (5) verify3 C and D — FIXED. C: `round 4 A C` drives adjudicate, the union control and the cells lookup exiting 3 (probe-readout run in their place through a tools entry): UNFINISHED, exit 2, named on the verdict line; the reviewer's two mutants Q2, Q3 KILLED. D: `round 4 D` — `--out outlink/deep` (deep exists inside the run) and `outlink/deep/new` refused, nothing written; the reviewer's mutant Q4 KILLED.

Documented differences from the frozen read-out (final55-analysis.sh), added
this round (all on inputs no wave-55 record holds; G1–G7 unchanged):
- e. A `--score` / `--geo` record (or the band record beside `--score`) of another run pair is refused, exit 2 (frozen: SCORE= / GEO= read as given). Input: verdict-integrity S1 case 3.
- f. A probe → final, review-sheet or prediction-lookup exit 1 counts 2 (UNFINISHED, exit 2); the frozen script printed the rc and ignored it. Input: such a reader that dies at load (verify3 minor 1). probe-readout's exit 3 is again a non-gating verdict, as in the frozen script (round 3 had made it UNFINISHED).
- g. The geometry gate gets the runs' canonical ids and adjudicate / probe-readout `--base` the base's id (frozen: `$RUN` / `$BASE` as set). Input: `final.cur` given as a path → gate.py argv carries the id. Same bytes for wave 55 (ids).
No differential test depends on the old behaviour: G1 renders the frozen per-wave table (its own `{pre}` / `{cur}`), G3–G7 use ids.

Tests (static list, 40 = 35 + 5 new: round 4 A (unit), round 4 A C, round 4 S1, round 4 S4, round 4 D; the EPIPE test rewritten in place):
- local inputs: `# tests 40` / `# pass 40` / `# fail 0` / `# skipped 0`
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 40` / `# pass 37` / `# fail 0` / `# skipped 3` (the three local goldens: no gate runs)
- campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/readout.test.mjs`): `# tests 40` / `# pass 40` / `# fail 0` / `# skipped 0`
- `TITAN_PYTHON=/usr/bin/python3` (3.9.6, local inputs): `# tests 40` / `# pass 40` (no test spawns Python)
- Callers: no other lane's test runs readout.mjs (grep of tools/titan/*.test.mjs: only probe-readout.test.mjs names readout-lib, in a comment).

Goldens re-run (`goldens-replay.r4.sh.txt` → `goldens.r4.out.txt`, cmp per
file, mirror cwd, 2026-12-20): G3 10 / 10 IDENTICAL, inputs unchanged, G4
stdout differs in line 34 only; G5 4 / 4 IDENTICAL; G6 6 / 6 IDENTICAL; G7
control-open.* differ as expected (PROJECTION(v1-keys), checked by the test).
All exit 0, 0 stderr bytes.

FOLLOW-UPS added: verify3 minors 2–7 and 9 stay as listed there (none is a
few-line fix that cannot move a recorded byte); minor 1 and minor 8 (note
drift: CLI exit text, deviation 9d, the node-crash follow-up) are closed by
this round. Size: readout.mjs 574 lines, readout-lib.mjs 418 (contract
target 300; a split is a follow-up, not done in a fix round). 143
`readout-test-*` dirs from 2026-12-18 runs sit in $TMPDIR (not this round's;
every run this round cleaned up its own).

Write discipline: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'` → empty;
`git status --short | grep -v '^?? tools/titan'` → empty; nothing written,
linked or renamed under CAMP (CAMP read through TITAN_* and camp-sim.sh's
copy only). Forward-use grep: 4 hits, comment lines of readout-lib.mjs
(21, 26, 28, 35); readout.mjs 0. No code line of the test spells
`runs/wave<digits>-`. Digests: FILES above.

## ROUND 4 — readout-probe (F5)

Item: cross/forward-use-chain.md F5 — the stage-1 / stage-2 probe read-out had
no shared entry point. Started from the readout-fix step's STATUS: COMPLETE,
its digests equal on disk (no unrestored mutation); its 40 tests green (CI
shape 40 / 37 + 3 skipped) before any change.

- F5 — FIXED. `readout.mjs probe --stage 1|2` runs the plan's stage read-out
  (CLI section above). Built like open / final: `STEP_IDS.probe` + 
  `DEFAULT_TOOLS.probe` in readout-lib (pure `steps('probe', cfg)`, the same
  render / tools-table override / `{extra}` args), counted by the same
  `countedExit` table (rows added: abDiff 0; score 0; floors 0 / 1 / 3;
  controls 0 / 1; geometry already 0 / 1 / 3), verdict `probeVerdict` =
  the shared `gateVerdict` (now also behind `finalVerdict`, same results) over
  floors / controls / geometry: exit 1 only on a verdict, 2 when any step
  did not judge, never HOLDS over a refused step. Run and sections from the
  plan's stage object, `--run` / `--sections` override; records in
  `<gateDir>/stage<N>/<run>/` (the plan's `readOut.records` dir) or `--out`.
  What wave 55 did: its `stage-readout55.sh` is LOST (scope/readout.md; the
  wave-55 note quotes `stage-readout55.sh stage1 wave55-pre`), and its
  record dirs (`wave55-gate/stage1/wave55-pre/`, `stage2/wave55-probe/`) hold
  names the plan's strings do not write (score.txt, control.txt, sheets…,
  read through the per-wave readers). So there is NO byte golden: the mode
  follows the shared plan's command strings, and is proven by a DIFFERENTIAL
  against them — the forward-use reviewer's `plan-cmds.mjs` (step 9) is what
  this mode replaces.
  Evidence: test `probe differential (CI)` — on synthetic runs (synth-open /
  synth-pre / synth-probe built from fixtures/plan/synthetic/run.json, a
  mirror tree with COPIES of the top-level tools and the plan at its
  planDir), (1) every `--print` line of both stages equals the plan's readOut
  string (prose after `   (` dropped) token for token, score-gate's two run
  dirs read as their basenames; (2) the plan's `records` mkdir and its
  abDiff / score / floors / controls strings run one by one with bash from
  the mirror; (3) `readout.mjs probe` over the same runs into the same dir:
  the six records BYTE-IDENTICAL (abdiff.txt, controls.json, controls.txt,
  floors.txt, score.json, score.movers0.txt), the same four exits; stage 1
  HOLDS exit 0, stage 2 FAILS exit 1 (rule 3 + a must-not-move leak). Forward
  use: `probe forward use (CI)` (wave 97 has no plan in this tree: `--wave 97`
  is a one-line refusal; `--exp` at the plan's own planDir works; only shared
  tools outside results/, plan readers carry `--exp`, `--run` / `--sections`
  without the plan's stage object, `--out`, `probe.abThreshold`, `probe.args`,
  `--runs-root` / `--tree-root`, no wave-5x literal). Refusals: `probe
  refusals (CI)` (26 cases, exit 2, empty stdout, no stack, the mirror's
  results/ and runs/ unchanged). Verdicts: `probe (CI): a step that does not
  judge …` (a refusing control → UNFINISHED; a refusing ab-diff → UNFINISHED
  over three holding readers, `· did not judge: abDiff exit 2`; a score that
  does not finish stops before floors / controls / geometry write anything; a
  geometry exit 3 → FAILS; a controls exit 3 (not one of its verdicts) →
  UNFINISHED). Unit: `probe (unit)` (step order = the plan's readOut key
  order, the five pinned argv, `{stage1}` on stage 1 only, countedExit rows,
  the verdict table). Fixture: `probe fixture (local python)` regenerates the
  plan with plan-build.py and compares it with the committed probe97 plan
  (generatedWith aside); skipped where Python cannot run (CI shape).
- Geometry in the differential: gate.py needs PIL and real geometry keys (no
  CI test executes it, FOLLOW-UPS), so its rendered DEFAULT command is
  compared with the plan's string, and the RUN stands probe-readout in for it
  through `tools.probe.geometry` (the records compared are the other six).
  Recorded as PROJECTION(geometry-argv-only).
- File split (the item's "keep both readable"): readout.mjs 574 → 132 lines
  (CLI, flags, main), with readout-prepare.mjs 281 (checkData, prepare for
  the three kinds), readout-run.mjs 227 (runFinal / runOpen unchanged,
  runProbe), readout-paths.mjs 111 (the write-safety checks, plus
  checkRunnable / checkOutputs factored from prepare, same checks in the same
  order); readout-lib.mjs 418 → 307 (tables, render, steps) with
  readout-verdict.mjs 186 (text emulation, census line, verdict rules;
  re-exported by readout-lib). open / final code moved verbatim but for the
  factored helpers; every pre-existing test unchanged in body (the
  forward-use literal scan now covers all six code files) and green; the
  three wave-55 goldens re-run byte-identical (below). New files: ORCHESTRATOR
  REQUESTS 1, 2, 4, 5.
- Class siblings checked: the refusal of another kind's flag is now derived
  from every kind's flag lists (ALL_FLAGS), so `--stage` / `--run` /
  `--sections` on open / final and `--no-plan` / `--score` / `--geo` on probe
  are refused by name (test cases); the probe kind reuses the open / final
  output, input, run-dir, tool and watchlist checks (one code path,
  readout-paths.mjs), not a copy.

Mutations (mirror copy, `mutations.r4probe.runner.py.txt` →
`mutations.r4probe.out.txt`; CI shape unless marked py): 30 mutants P1–P30,
29 KILLED on the first pass, P10 (gating exits passed raw to the verdict)
SURVIVED → test case added (a controls exit 3 is UNFINISHED) → KILLED on
re-run; every mirror file restored and sha-verified. P1 step order, P2
floors without {stage1}, P3 --stage1 on stage 2, P4 stages swapped, P5
default threshold, P6 verdict ignores unjudged, P7 score stop removed, P8
ab-diff refusal not noted, P9 floors 3 not a verdict, P10 raw gating exits,
P11 record dir, P12 score-gate given ids, P13 controls without --sections,
P14 duplicate sections, P15 no-base check, P16 same-run check, P17 --stage
value, P18 outputs unchecked, P19 tools unchecked, P20 watchlist unchecked,
P21 --run ignored, P22 --sections ignored, P23 --stage accepted by final,
P24 probe section required, P25 plan interpreter ignored, P26
probe.abThreshold ignored, P27 empty section name, P28 gateVerdict refusal →
FAILS (also kills the closing-verdict tests), P29 (py) fixture drift from
plan-build, P30 the shared inside-run check off (kills the round-3 N2 test
and the probe refusals: the moved check is still pinned). No reviewer mutant
was given for F5.

Documented differences: none from a frozen copy (no frozen stage runner
survives). From the plan's own strings, both invisible in every record (the
differential compares the bytes): h. score-gate is handed the resolved run
DIRS where the plan's string names the ids (its CLI reads no runs root);
i. `{runsRoot}` / `{treeRoot}` add `--runs-root` / `--tree-root` to ab-diff,
control-check and the geometry gate only when given (the plan's strings run
from the tree root, where the ids resolve). The stage read-out writes only
the plan's six-plus-two records: no sections status, no 0.005 score, no
review sheets, no prediction cells (wave 55's lost runner wrote those; the
plan names none of them) — FOLLOW-UP.

Tests (static list, 46 = 40 + 6 new: probe (unit), probe differential (CI),
probe forward use (CI), probe refusals (CI), probe (CI) unjudged, probe
fixture (local python)):
- local inputs: `# tests 46` / `# pass 46` / `# fail 0` / `# skipped 0`
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 46` / `# pass 42` / `# fail 0` / `# skipped 4` (the three local goldens: no gate runs; the probe fixture: python not runnable)
- campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/readout.test.mjs`): `# tests 46` / `# pass 46` / `# fail 0` / `# skipped 0`
- `TITAN_PYTHON=/usr/bin/python3` (3.9.6, local inputs): `# tests 46` / `# pass 46` (the probe fixture test runs plan-build.py under 3.9)
- Callers: no other lane's test imports or runs readout*.mjs (grep of tools/titan/*.test.mjs: plan.test.mjs / probe-readout.test.mjs match only `probe-readout.mjs` / a comment naming readout-lib); both run green in the CI shape (35 tests, 25 pass, 10 skipped, 0 fail).

Concurrent change seen: during this step another lane changed
`plan/plan-build.py` and `fixtures/plan/synthetic/{lanes,expectations}.txt`
(lanes.<id>.dir, geometryGate.closingCmd, scoreOfRecord / scoreReadout,
expected); the probe fixture test caught the drift (env 1 red), and the
fixture was regenerated with `probe97-regen.mjs.txt` (beside this note); the
readOut strings were unchanged, so the differential was unaffected. If that
lane changes either again, the same command refreshes the fixture
(ORCHESTRATOR REQUESTS 7).

Goldens re-run (`goldens-replay.r4.sh.txt` → `goldens.r4probe.out.txt`, cmp
per file, mirror cwd, 2026-12-20, after the split): output identical to
`goldens.r4.out.txt` but for its date line — G3 10 / 10 IDENTICAL, inputs
unchanged, G4 stdout differs in line 34 only; G5 4 / 4; G6 6 / 6; G7
control-open.* differ as expected (PROJECTION(v1-keys)). All exit 0, 0
stderr bytes.

Write discipline: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'` → empty;
`git status --short | grep -v '^?? tools/titan'` → empty; nothing written,
linked or renamed under CAMP (read through TITAN_* and camp-sim.sh's copy
only); the only symlinks made are test-time `node_modules` links inside
os.tmpdir() mirrors pointing at THIS tree's node_modules. Forward-use grep
over the six code files: 5 hits, all comment lines (readout-lib.mjs 22, 27,
29, 40; readout-verdict.mjs 11). No code line of the test spells
`runs/wave<digits>-`. Digests: FILES above.

## CLOSING STEP

Items: verify4.md P1 (SERIOUS) and the live-file fixture (CONTRACT.md
addendum). Started from STATUS: COMPLETE with all 14 owned-file digests equal
on disk (no unrestored mutation).

- (1) verify4 P1 — the rule "an exit 1 from a reader whose only verdict is 0
  judged nothing" is now pinned at both probe call sites. Code was right; only
  the test was missing. Three cases added to the existing test `probe (CI): a
  step that does not judge` (no new test, count unchanged). watchlist-check
  over a one-line list that matches no cell exits 1 (its own verdict) and
  stands in for a reader that dies with 1:
  - score exits 1 on a RE-PROBE into the same record dir. Run 1 HOLDS and
    leaves score.json. Run 2 must print `PROBE READ-OUT UNFINISHED — score exit
    1: no reader runs …`, exit 2, and leave floors.txt byte-unchanged. This is
    the reviewer's hazard: under V10 run 2 printed HOLDS, exit 0.
  - ab-diff exits 1. Expected: UNFINISHED, exit 2, `· did not judge: abDiff
    exit 1` over three holding readers.
  - the geometry gate exits 2 (the stand-in reads a score file that does not
    exist). Expected: UNFINISHED, exit 2, `geometry exit 2`. This kills V9.
- (2) Live-file fixture. `fixtures/readout/probe97/expectations.json` embedded
  the live `tools/titan/code-paths.txt` (plan-build.py's default) in
  `beforeEveryDeviceRun`. New `fixtures/readout/probe97/code-paths.txt`
  (synthetic: wave 55's seven lines) is passed with `plan-build.py
  --code-paths` in BOTH `probe97-regen.mjs.txt` and the test `probe fixture
  (local python)`. The fixture was regenerated with the regen script. Diff
  against the old fixture: only `beforeEveryDeviceRun` (the pathspec list) and
  the `generatedWith` provenance note changed; `watchlist.txt` is
  byte-unchanged; the readOut strings the differential runs are unchanged. The
  fixtures/readout README has a row for the new file.
  Proof, on a mirror, environment 1, whole readout.test.mjs: per-test results
  with the mirror's code-paths.txt as is, and with
  `:(exclude)tools/titan/closing-step-probe-line.mjs` appended, are identical
  (46 / 46 pass both times). The line was removed afterwards and the sha was
  verified. The mutant F1 (the test without `--code-paths`, so the live list
  is read again) fails the fixture test.
  Every other committed fixture of the lane was checked for the same
  dependence. None depends on a live file. `wave55.readout.json` and
  `wave55.frozen.readout.json` are hand back-filled from wave-55 records. The
  `expSha256` they pin is that of the tracked
  `results/wave55-plan/expectations.json`, which is frozen history (CONTRACT
  §1). `goldens.json` pins blobs of frozen wave-55 scripts. `wave56/` is a
  verbatim vendored copy. `probe97/watchlist.txt` comes from
  fixtures/plan/synthetic only. probe97 still depends on another lane's fixture
  inputs (fixtures/plan/synthetic) and on the plan-build.py / cells.mjs code:
  if those change, the same regen command refreshes it (ORCHESTRATOR
  REQUESTS 7, unchanged).

Mutants (mirror copy; `mutations.closing.runner.py.txt` →
`mutations.closing.out.txt`; every file restored and sha-verified):
V10 (score stop only on `sc === 2`) KILLED — actual exit 0 (HOLDS) where 2 was
expected. V16 (probe `note` on raw `rc === 2`) KILLED — actual exit 0. V9
(geometry exit 2 passed to the verdict as 1) KILLED — actual exit 1. F1 (test
without `--code-paths`) KILLED. Control, unmutated mirror: pass. Before this
step, V10 and V16 survived (verify4) and so did V9. V12 stays equivalent, as
verify4 minor 3 says.

Goldens: `goldens-replay.r4.sh.txt` → `goldens.closing.out.txt`. It equals
`goldens.r4probe.out.txt` apart from the date line: G3 10 / 10 IDENTICAL with
inputs unchanged, G4 line 34 only, G5 4 / 4, G6 6 / 6, G7 control-open.*
PROJECTION(v1-keys). No tool code changed in this step.

Tests (static list, still 46; readout.test.mjs only):
- 1 local inputs: `# tests 46` / `# pass 46` / `# fail 0` / `# skipped 0`
- 2 CI-like: `# tests 46` / `# pass 42` / `# fail 0` / `# skipped 4` (three local goldens: no gate runs; probe fixture: python /nonexistent)
- 2b CI-python (bare 3.12.12, no PIL / numpy): `# tests 46` / `# pass 43` / `# fail 0` / `# skipped 3` (three local goldens; the probe fixture test RAN: plan-build.py is stdlib-only)
- 3 campaign-like (camp-sim.sh): `# tests 46` / `# pass 46` / `# fail 0` / `# skipped 0`

Write discipline: `git status --short | grep -v '^?? tools/titan'` → empty;
`git status --short --ignored -- tools/titan | grep '^!!'` → empty. Nothing
written, linked or renamed under CAMP. All scratch was under one `mktemp -d`.

ORCHESTRATOR REQUESTS (closing step): none new. The test count is unchanged
(46). No code-paths line is needed: the new file sits under
`tools/titan/fixtures`, which is already excluded. No shared README row is
needed: tools/titan/fixtures/README.md does not list readout files.

## CLOSING STEP — no-geometry wave

Cross-lane closing step (2026-12-21): a wave whose plan declares no geometry key can now finish (`cross/forward-use-chain-2.md` N1 / N2). Full record — the design, files changed with sha256, 58 mutants (all killed), the four environment lines — in `cross/no-geometry-wave.md` (runner `cross/no-geometry-wave.mutate.py.txt`, transcripts `cross/no-geometry-wave.mutants.txt`). This lane's part:
- `readout-verdict.mjs` (`GEOMETRY_NA_LINE`, `planGeometryKeys`, `geometryApplicability`), `readout-prepare.mjs`, `readout-run.mjs`: final and probe decide from the plan, flag AND own key count; not applicable → the gate is not run, the step list and record say "geometry gate — NOT APPLICABLE: …", adjudicate gets no `--geometry`, the verdict line says "R6 not applicable"; the flag with keys, 0 keys without the flag, `--geo` or a `final.args` `--geometry` on such a plan → exit 2. `readout.mjs`: header paragraph only. `readout-lib.mjs` / `readout-paths.mjs` unchanged.
- `readout.test.mjs`: 48 tests (was 46) — `no-geometry (unit)`, `no-geometry chain (local python)`; `PLAN97` gained one probe (a key-less plan without the flag is now refused by design).

STATUS: COMPLETE
