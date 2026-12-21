# Cross-lane review — lens: "Can any tool say "fine" without having judged?"

Date 2026-12-18. Reviewer: one of six cross-lane reviewers. Machine: macOS (Darwin 27), node v22.21.0, bash 3.2 as
`bash`, python 3.12 with PIL at `/opt/homebrew/bin/python3.12`. Nothing in W was edited; this file is the only thing
written in W. All mutations and synthetic inputs lived under the session scratch dir and `mktemp -d`. CAMP was only read.

Abbreviations used below: `W` = this worktree, `CAMP` = the campaign worktree (read only), `T` = `W/tools/titan`,
`S` = my scratch dir (gone after a few days — every repro below is self-contained and does not need it).

## 1. Result in one paragraph

Five SERIOUS items (all major, none blocking), fifteen minor. The one that matters most: `readout.mjs final` prints
`FINAL READ-OUT HOLDS`, exit 0, for a run whose own read-out FAILS, when it is handed the score and geometry records
of ANOTHER (good) run with `--score` / `--geo` — no tool in the chain compares the records' `cur` / `run` with the run
being read out. The other four: a verdict tool that passes a run compared with itself (control-check, while geometry and
readout refuse exactly that), land-units answering exit 1 "the tables are inconsistent" when only stdout is closed, a
run named by PATH that can never get through geometry → adjudicate (and so never through `readout final`), and a stray
symlink that somebody created today inside the campaign tree's run of record. The three test environments are green
with the same count (section 5).

## 2. SERIOUS

### S1 (major — readout; crosses score-gate, geometry, adjudicate) — `readout final` HOLDS on another run's records

`readout.mjs final --score <record> --geo <record>` skips scoring and the geometry gate and adjudicates the records it
is given. `prepare()` checks that pre and cur are different dirs, that `final.pre` is the plan's base, and that outputs
are outside the run dirs. It never checks that the score record's `cur` is `final.cur`, nor that the geometry record's
`run` is. adjudicate only checks the record's `prev` against the plan's base (ORDER) and the geometry record against the
SCORE record (GEOMETRY PAIR) — so two stale records that agree with each other pass every guard. The header even
prints both facts side by side: `readout final: synth-open → synth-bad · records …/g97/score-final.json`.

Self-contained repro (writes only under `mktemp -d`):

```sh
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; X=$(mktemp -d); cd "$X"
cat > "$X/world.mjs" <<'EOF'
import fs from 'node:fs'; import path from 'node:path';
const W = process.argv[2], WORLD = process.argv[3];
const sharp = (await import(W + '/tools/titan/gate-common.mjs')).requireSharp();
const png = async (f, rgb) => { fs.mkdirSync(path.dirname(f), { recursive: true }); await sharp({ create: { width: 8, height: 8, channels: 3, background: { r: rgb[0], g: rgb[1], b: rgb[2] } } }).png().toFile(f); };
const SEC = 'css-sx', TESTS = ['t0', 't1'], DIRS = { web: 'screenshots', ios: 'ios-screenshots', android: 'android-screenshots' };
const BLUE = [40, 90, 200], NEW = [60, 120, 230];
async function run(name, cells) {
  const s = path.join(WORLD, 'runs', name, 'sections', SEC), results = {};
  for (const t of TESTS) { const diffs = {};
    for (const pf of Object.keys(DIRS)) { const [ssim, wptPass, rgb] = cells[`${t} ${pf}`] || [0.99, true, BLUE]; diffs[`${pf}-ref`] = { ssim, wptPass }; await png(path.join(s, DIRS[pf], `wpt__${SEC}__${t}.png`), rgb); }
    results[`css/${SEC}/${t}.html`] = { browserRef: { path: `tools/wpt/refs/r/${SEC}/${t}.png`, diffs } }; }
  fs.writeFileSync(path.join(s, 'tests.list'), TESTS.map(t => `css/${SEC}/${t}.html`).join('\n') + '\n');
  fs.writeFileSync(path.join(s, 'manifest.json'), JSON.stringify({ wpt: { results } }));
  fs.mkdirSync(path.join(WORLD, 'runs', name, 'gate-driver'), { recursive: true });
  fs.writeFileSync(path.join(WORLD, 'runs', name, 'gate-driver', `${SEC}.status`), 'OK attempt=1 web=2/2 android=2/2 ios=2/2 \n');
}
for (const t of TESTS) await png(path.join(WORLD, 'tree/tools/wpt/refs/r', SEC, `${t}.png`), BLUE);
await run('synth-open', { 't1 ios': [0.9, false, BLUE] });
await run('synth-final', { 't1 ios': [0.97, true, NEW] });                                   // the predicted gain, nothing else
await run('synth-bad', { 't1 ios': [0.5, false, NEW], 't0 web': [0.4, false, BLUE], 't0 android': [0.4, false, BLUE] });   // gain missed, two cells LOST
fs.mkdirSync(path.join(WORLD, 'plan97'), { recursive: true });
fs.writeFileSync(path.join(WORLD, 'plan97/expectations.json'), JSON.stringify({ wave: 97, base: 'synth-open', expected: { lost: [], unmeasuredNow: [], newlyMeasured: [] },
  lanes: { 'L1-synth': { predictions: [{ cell: `${SEC}/t1.html ios`, to: 'P', confidence: 'MED', units: ['U1'] }], mustNotMove: [`${SEC}/t0.html web`], revertUnits: { U1: { captures: { ios: [`wpt__${SEC}__t1`] } } } } },
  unionCaptureCarriers: { web: [], ios: [`wpt__${SEC}__t1`], android: [] }, unionWireCarriers: [], probeRun: { sections: [SEC] }, probeDecisions: { reverted: [], looks: [] } }, null, 1));
fs.writeFileSync(path.join(WORLD, 'plan97/watchlist.txt'), `${SEC}/t1.html ios\n`);
const data = cur => JSON.stringify({ gateDir: 'g97', final: { cur, band: '0.005' } });
fs.writeFileSync(path.join(WORLD, 'good.json'), data('synth-final')); fs.writeFileSync(path.join(WORLD, 'bad.json'), data('synth-bad'));
const geo = run => JSON.stringify({ run, base: 'synth-open', rows: [], gatingFail: [], gatingUnmeasured: [] });
fs.writeFileSync(path.join(WORLD, 'geo-good.json'), geo('synth-final')); fs.writeFileSync(path.join(WORLD, 'geo-bad.json'), geo('synth-bad'));
EOF
node "$X/world.mjs" "$W" "$X/w"
R() { env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node "$W/tools/titan/readout.mjs" final --exp "$X/w/plan97/expectations.json" --runs-root "$X/w/runs" --tree-root "$X/w/tree" "$@"; }
R --data "$X/w/good.json" --geo "$X/w/geo-good.json" | grep '^FINAL'; echo "1 good run, its own records: exit ${PIPESTATUS[0]}"
R --data "$X/w/bad.json"  --geo "$X/w/geo-bad.json" --out "$X/fresh" | grep '^FINAL'; echo "2 bad run, its own records: exit ${PIPESTATUS[0]}"
R --data "$X/w/bad.json"  --score "$X/g97/score-final.json" --geo "$X/w/geo-good.json" --out "$X/stale" | grep '^FINAL'; echo "3 bad run, the GOOD run's records: exit ${PIPESTATUS[0]}"
```

Measured (zsh prints `pipestatus`; the exits were read directly):

| # | run read out | records | exit | last line |
|---|---|---|---|---|
| 1 | synth-final | scored fresh | 0 | `FINAL READ-OUT HOLDS — R6 (geometry gate) exit 0 · adjudicate exit 0 · union control exit 0` |
| 2 | synth-bad | scored fresh | 1 | `FINAL READ-OUT FAILS — R6 (geometry gate) exit 0 · adjudicate exit 1 · union control exit 0` |
| 3 | synth-bad | `--score` = record of run 1 (`prev synth-open, cur synth-final`), `--geo` = run 1's | **0** | **`FINAL READ-OUT HOLDS — R6 (geometry gate) exit 0 · adjudicate exit 0 · union control exit 0`** |

Expected for 3: exit 2, one line, e.g. "the score record is synth-open → synth-final, the read-out is of synth-bad".
The mixed cases are caught (`--score` good + `--geo` bad → exit 2 UNFINISHED by GEOMETRY PAIR; `--geo {}` → exit 2), so
the hole is exactly "both records from the same other run" — which is what a re-run of the read-out after re-capturing
the final run, with last time's records still in the gate dir, looks like.

### S2 (major — control-check; crosses adjudicate, probe-readout, corpus-snapshot, review-sheets) — a run compared with itself passes

The geometry gate refuses `--base` = the run ("every base-relative read … would compare the picture with itself and
pass"), by `samefile`, through links and letter-case spellings. `readout.mjs` refuses pre = cur the same way. The
union control — one of the three legs of the final verdict — does not, and neither does anything else that takes two runs:

```sh
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
cd "$W" && TITAN_RUNS_ROOT=$CAMP/tools/titan/runs node tools/titan/control-check.mjs wave55-final wave55-final --wave 55 --sections CSS2; echo "exit $?"
```

Measured: `CONTROL HOLDS: every changed capture and wire document is a carrier the plan named`, exit 0 (also with
`--no-plan`, with a symlink alias of the run, with `runs/prev` vs `runs/PREV`). Expected: exit 2, as the geometry gate
and readout answer for the same mistake. plan-build renders this command for the operator to paste (`controls`), so it
is used outside readout's guard. Same family, synthetic inputs (rows in the table): `adjudicate.mjs` on a
`score-gate prev prev` record with a plan that has no floor to meet → `ADJUDICATION: R1–R5 hold`, exit 0;
`probe-readout.mjs` on the same record → holds, exit 0; `corpus-snapshot.mjs` run == base → snapshot written, exit 0;
`ab-diff.mjs X X` → "0 differ" (ab-diff has no verdict, but ab-arms verifies its records with it). With the real
wave-55 plan the self record does break a rule (floors are not met), so the adjudicate half needs a floorless plan; the
control-check half needs nothing. This is frozen behaviour carried over, not a regression — but the shared copies now
disagree with each other about whether "the same run twice" is a refusal.

### S3 (major — land-units) — stdout closed reads as "the tables are inconsistent", exit 1

```sh
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
TB=$W/tools/titan/fixtures/land-units/wave55.landing.tables
bash $W/tools/titan/land-units.sh --tables $TB --print-order >/dev/null; echo "stdout open:   exit $?"
bash $W/tools/titan/land-units.sh --tables $TB --print-order >&-;        echo "stdout closed: exit $?"
```

Measured: open → exit 0. Closed → exit 1, six stderr lines (`line 297: echo: write error: Bad file descriptor`, …),
the last one `land-units: the ORDER / CONSTRAINTS tables are inconsistent — fix the table, nothing was read or
touched`. The same with `1</dev/null`, with `--emit-manifest` (no manifest written) and with `--check`. The tables are
the committed wave-55 tables and are consistent. Cause, from the code: `land-units.sh:299`
`if ! TC="$(table_check)"; then echo "$TC"; die "the ORDER / CONSTRAINTS tables are inconsistent …" 1; fi` — with fd 1
unusable the helper functions' command substitutions come back empty, the check reads its own rows as bad, and the
`die … 1` is the verdict code. Expected: exit 2 and one line (what build-hash.sh and plan-build.py answer: "could not
write … to stdout" / "stdout is closed: the report would be lost"). It fails closed — nothing is landed and it never
says "landable" — but it is exit 1 with a false sentence for a run that judged nothing. The lanekit lane fixed the same
class as MAJOR (its verify3, row 1); land-units' verify3 lists only the `| head -1` case (m4).

### S4 (major — geometry ↔ adjudicate ↔ readout hand-off) — a run named by path cannot pass GEOMETRY PAIR

Every reader accepts a run as an id or as a path (CONTRACT, `resolveRun`: "the value as a path" comes first), and
`readout.mjs` was fixed for a `final.pre` given by path (its note, S13). For the current run the chain is still broken:
`geometry/gate.py:288` writes `{'run': run, …}` with the run AS TYPED; `score-gate.mjs` records basenames;
`adjudicate-lib.mjs:88–95` compares the two strings. So with the run named by path the geometry record can never match:

```sh
# continuing in the world of S1 ($X): a geometry record as gate.py writes it when the run is given by path
printf '{"run":"%s","base":"synth-open","rows":[],"gatingFail":[],"gatingUnmeasured":[]}' "$X/w/runs/synth-final" > "$X/geo-bypath.json"
node "$W/tools/titan/adjudicate.mjs" "$X/g97/score-final.json" --exp "$X/w/plan97/expectations.json" --geometry "$X/geo-bypath.json"; echo "exit $?"
node "$W/tools/titan/adjudicate.mjs" "$X/g97/score-final.json" --exp "$X/w/plan97/expectations.json" --geometry "$X/w/geo-good.json"; echo "exit $?"
```

Measured: `GEOMETRY PAIR: …/geo-bypath.json is geometry-gate.py …/w/runs/synth-final --base synth-open; the score
record is synth-open → synth-final. Refusing.`, exit 2; with `run: "synth-final"` → `ADJUDICATION: R1–R5 hold`, exit 0.
End to end, with the real gate.py, in a campaign-like mirror (own `tools/titan/runs`, plan-build's synthetic wave-97
plan plus an `expected` block; rows at the end of the table): `readout.mjs final` with `"final":{"cur":"synth-final"}`
→ a verdict (exit 1, adjudicate judged); with `"cur":"tools/titan/runs/synth-final"` or the absolute path → `FINAL
READ-OUT UNFINISHED — R6 exit 0 · adjudicate exit 2`, exit 2, and `geometry-final.json` holds
`"run": "tools/titan/runs/synth-final"`. It fails closed (exit 2, never a false pass); it is a refusal of a valid way to
name a run that `score-gate.mjs` scores, with a message that blames the pairing. Expected: one canonical run id in the
geometry record (the basename, as score-gate), or the guard comparing basenames.

### S5 (major — orchestrator; origin NOT proven) — a stray symlink inside the campaign tree's run of record

```sh
ls -la /Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf/tools/titan/runs/wave55-final/
```

Measured: `wave55-final -> …/trusting-bohr-bd6fbf/tools/titan/runs/wave55-final`, created `Dec 18 13:39` (2026), which
also moved the run dir's mtime from Oct 12 to today. CAMP is read-only for this whole effort and I did not create it
(my first read of the dir already showed it). It is the shape `ln -s <CAMP>/tools/titan/runs/wave55-final
<mirror>/tools/titan/runs/wave55-final` leaves when `<mirror>/tools/titan/runs` is itself a link to CAMP's runs: `ln`
then creates the link INSIDE the existing dir. No toolkit test can do it (`fs.symlinkSync` fails with EEXIST instead of
nesting; I read every `symlinkSync` call in the tests), so it came from a hand-typed repro during today's review
rounds — several notes build mirrors with `ln -s $CAMP/tools/titan/runs $m/tools/titan/runs`. I could not find the
exact command. Effect today: none on the readers (they read `sections/` only); a `find -L` or a `cp -RL` over the run
would loop. It needs the owner of CAMP to remove it (`rm` of the link, not of the dir). W's own top level is clean.

## 3. MINOR (15)

1. **corpus-snapshot writes a snapshot from an all-zero record and from a MISMATCH launch block.** A `score-gate`
   record of two empty-of-cells runs plus a build-hashes block reading `android  MISMATCH` → snapshot written, totals
   0/0, `androidMatch: "android  MISMATCH"`, exit 0. Frozen parity (it is a recorder), but nothing stops a snapshot of
   nothing.
2. **corpus-snapshot accepts run == base** (exit 0, written). See S2.
3. **review-sheets does not compare the score record with its two run arguments.** Runs swapped, the same run twice,
   or two runs unrelated to the record → exit 0, sheets captioned with the record's SSIM values over other pictures.
   adjudicate / probe-readout have ORDER guards for the same record.
4. **doc-audit `cells` with `rows: []`** → exit 0, `cells 0 · OK 0 · FAIL 0` (pinned by its test as frozen parity).
5. **cells.mjs / lanekit readers on a run without scored cells** (`sections/` empty, manifests missing, `diffs: null`):
   `lookup` prints nothing and exits 0; `dump` writes `0 scored cells — web 0/0 …`, exit 0; lanekit `docs` / `cells`
   print a `0 …` header, exit 0. Readers, not verdicts — but a `0/0` line is easy to paste as a result.
6. **readout does not gate on the driver's section status.** `open` on a run whose only section status is `FAILED` →
   `sections OK: 0 / 1` in the body and `OPENING READ-OUT worst step exit 0`. Frozen parity with the per-wave scripts.
7. **Closed stdout is five different answers across the toolkit** (table rows `>&-`): plan-build, build-hash,
   json-intended-diff → exit 2 one line (good); control-check, adjudicate, probe-readout, geometry gate → the verdict's
   exit code, nothing printed; plan-prose `--check` and wave-workflow `render` → exit 0, nothing printed (for `render`
   to stdout that is "rendered" with nothing rendered); land-units → S3.
8. **geometry `geomlib/cli.py:30`** calls `sys.stdout.flush()` inside the catch-all; with stdout closed `sys.stdout`
   is `None`, so an unplanned error becomes a 33-line traceback and exit 1 (measured with an undecodable PNG and
   `>&-`). A double fault; verify2 minor 1 covers the early-closed pipe (exit 120) and says "never 0 or 1" — with `>&-`
   it is 1. Also: gate.py's planned refusals (`--base … is the run itself`, `unknown scope`, `0 keys in scope`) are
   printed on STDOUT, so with stdout closed they are exit 2 with zero bytes anywhere.
9. **A directory in the cwd wins over `--runs-root` / `$TITAN_RUNS_ROOT` for a bare run id** (contract order of
   `resolveRun`). With a `prev/sections` dir in the cwd, `control-check prev cur --runs-root R` and `doc-audit` read
   the cwd's `prev` and print the opposite verdict, naming only `prev`. Only ab-diff has `--only-runs-root`.
10. **plan-build does not check the cells snapshot's own `run`.** `cells-<runOfRecord>.json` holding
    `"run": "synth-other"` → plan generated, exit 0 (plan-prose refuses the same file: `is of run "synth-other", not
    the run of record`). When a predicted cell differs the plan check does fire, but its line says
    `synth-final says "P 0.4321"` — a value the run of record does not hold.
11. **plan-build emits a plan without an `expected` block without a word** (its own synthetic fixture); the adjudicate
    command that plan embeds then ends `REFUSED — could not finish: TypeError: Cannot read properties of undefined
    (reading 'lost')`, exit 2. Fail-closed; the message does not say which key is missing (adjudicate's skeptic note
    knows the TypeError; the plan-build side is the new part).
12. **plan-build accepts a `--code-paths` file git rejects** (`:(exlude)*.md`) → exit 0; build-hash.sh refuses the same
    file at device time (`git status over the code paths failed`, exit 2). The typo is found one stage late.
13. **land-units `--check` folds "cannot read the plan" into the verdict**: `--exp` a truncated JSON → one `ERROR
    plan: … is not a JSON plan` row among the others and exit 1 `NOT landable`, not exit 2. Same for a missing
    manifest. Fail-closed.
14. **ab-arms.sh dry-run with stdout closed** → exit 2 (right) with ten `printf: write error` lines (not one).
15. **cell-census refuses two runs `loadRun` scores** (wave35-webmap: 34 of 10199 scored cells without a readable
    ref; wave56-open: a section without a manifest), exit 2. Documented in the census note as deliberate; counted here
    only because the brief asks for the comparison with `loadRun`.

## 4. Looked for and NOT found (or already known — not re-reported)

- No tool printed a pass line for an empty run (`sections/` present and empty): control-check, ab-diff, cell-census,
  doc-audit, geometry gate exit 2; probe-readout exit 3 INCOMPLETE; adjudicate exit 2.
- Manifests without captures: control-check exit 2 ("compared 0 captures"), cell-census exit 2.
- An id prefix (`cu` for `cur`) resolves nowhere (exit 2); a trailing slash is the same run.
- Swapped score records: adjudicate and probe-readout exit 2 (ORDER).
- `{}` plan, all-empty plan, another wave's plan: adjudicate, probe-readout, geometry, plan-prose, wave-workflow all
  exit 2. Exception by design: control-check treats `{}` like `--no-plan` and still FAILS a moved run (exit 1).
- `--sections` / `--lanes` matching nothing: control-check, cell-census, geometry exit 2; probe-readout exit 2 / 3.
- Truncated JSON, unwritable outputs: exit 2 everywhere tried.
- git: not a repository, unborn HEAD → exit 2 one line in land-units, ab-arms, build-hash; detached HEAD is judged.
- plan-build's rendered commands, run as written in a campaign-like mirror: score, abDiff, floors, controls,
  geometry, watchlist all accepted by the shared CLIs (exits 0 / 0 / 1 / 0 / 0 / 0; the 1 is a rule that fired).
- Known and left alone: ab-arms does not turn an arm's own hasher MISMATCH into its exit code (ab verify2 m1);
  ab-diff "compared 0 cells" exit 0 and bad `--platforms` (ab verify2 m5); geometry "a probe that cannot start is a
  self-check failure, exit 1" (geometry verify2 2); watchlist-check on a cell-less run exits 1 UNMATCHED (build-hash
  verify2); corpus-snapshot's reproduce line (cells-snapshot note); `| head -1` on land-units (verify3 m4).

## 5. Test sweeps (21 test files, the toolkit's static list)

| environment | # tests | pass | fail | skipped |
|---|---|---|---|---|
| 1 local inputs (`TITAN_RUNS_ROOT` / `TITAN_TREE_ROOT` = CAMP) | 488 | 488 | 0 | 0 |
| 2 CI-like (`env -u … TITAN_PYTHON=/nonexistent`) | 488 | 292 | 0 | 196 |
| 3 campaign-like (`camp-sim.sh CAMP "$(mktemp -u)" <files>`) | 488 | 478 | 0 | 10 |

The count is 488 in all three, no `not ok` line in any. Environment 2 skips the 196 tests that need local runs or a
python interpreter (each with its stated reason); environment 3 skips 10. Run under a machine load of 30–50 (five
other reviewers), so no timing conclusion is drawn.

## 6. Could not check here

- A full disk: `/dev/full` does not exist on macOS; the closest stand-ins run were unwritable paths, `>&-` and
  `1</dev/null`.
- CI's real machine (ubuntu, GNU userland, bash 5, node 24, python without PIL, depth-1 clone, no git identity): only
  the CI-like environment above, on macOS / bash 3.2 / node 22.
- Anything with devices: `ab-arms.sh --run`, `build-hash.sh` against a real emulator / simulator (stubs that print
  nothing only), the gate driver.
- `land-units.sh` in landing mode and `--check` on a tree that really holds the patches (only refusals and the
  throwaway-repo `--check`); `ab-arms.sh` past its dry-run refusals (the throwaway repo has no real gate driver).
- The real geometry gate on wave55-final by path (it needs the wave's residual specs, which the tracked tree does not
  hold); S4 end to end was shown on a synthetic mirror instead.
- Who created the stray link of S5.

## 7. The table — lane × probe × (exit, last line)

One row per probe as run: `label | exit N | out(lines): last stdout line | err(lines): last stderr line`. Synthetic runs:
`prev` and `cur` identical, `moved` (every capture and score changed), `nocaps` (manifests, no captures),
`nomanifest`, `diffsnull` (`browserRef.diffs: null`), `empty` (`sections/` empty), `dsstore`. `$S` = the scratch dir.

```
### control-check
cc same-run-twice --no-plan | exit 0 | out(13): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
cc prev cur --no-plan (identical) | exit 0 | out(13): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
cc prev moved --no-plan | exit 1 | out(31): CONTROL FAILED: 18 capture(s) and 0 wire document(s) changed outside the carriers | err(0): 
cc empty empty --no-plan | exit 2 | out(1): --no-plan: no expectations read — every changed capture or wire document is listed as a leak | err(1): REFUSED — no section to compare: runs/empty and runs/empty have no sections/<sec> directory (exit 2)
cc prev empty --no-plan | exit 2 | out(1): --no-plan: no expectations read — every changed capture or wire document is listed as a leak | err(1): REFUSED — section(s) css-a, css-b absent from runs/empty / runs/empty: a section that cannot be compared is not "unchanged" (pass --sections for a partial run; exit 2)
cc empty prev --no-plan | exit 2 | out(1): --no-plan: no expectations read — every changed capture or wire document is listed as a leak | err(1): REFUSED — section(s) css-a, css-b absent from runs/empty / runs/empty: a section that cannot be compared is not "unchanged" (pass --sections for a partial run; exit 2)
cc nocaps nocaps --no-plan | exit 2 | out(1): --no-plan: no expectations read — every changed capture or wire document is listed as a leak | err(1): REFUSED — section(s) css-a, css-b compared 0 captures: nothing was read there (exit 2)
cc prev nocaps --no-plan | exit 1 | out(37): CONTROL FAILED: 18 capture(s) and 6 wire document(s) changed outside the carriers | err(0): 
cc nocaps prev --no-plan | exit 1 | out(37): CONTROL FAILED: 18 capture(s) and 6 wire document(s) changed outside the carriers | err(0): 
cc prev moved --exp {} | exit 1 | out(30): CONTROL FAILED: 18 capture(s) and 0 wire document(s) changed outside the carriers | err(0): 
cc prev moved --exp emptylists | exit 1 | out(30): CONTROL FAILED: 18 capture(s) and 0 wire document(s) changed outside the carriers | err(0): 
cc prev moved --sections nosuch | exit 2 | out(1): --no-plan: no expectations read — every changed capture or wire document is listed as a leak | err(1): REFUSED — section(s) nosuch absent from runs/prev and runs/moved: a section that cannot be compared is not "unchanged" (pass --sections for a partial run; exit 2)
cc prev moved --sections css-a,nosuch | exit 2 | out(1): --no-plan: no expectations read — every changed capture or wire document is listed as a leak | err(1): REFUSED — section(s) nosuch absent from runs/prev and runs/moved: a section that cannot be compared is not "unchanged" (pass --sections for a partial run; exit 2)
cc prev/ cur/ trailing slash | exit 0 | out(13): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
cc id prefix: --runs-root runs  cu | exit 2 | out(0):  | err(2):   REFUSED — no run dir with sections/ for "cu" (tried it as a path, then under: runs, $W/tools/titan/runs)
cc prev moved >&- (stdout closed) | exit 1 | out(0):  | err(0): 
cc prev moved | head -1 | exit 0 | out(2): pipestatus=2 | err(1): REFUSED — could not finish: Error: write EPIPE (exit 2; TITAN_DEBUG=1 prints the stack)
cc prev moved --json /nonexistent/x.json | exit 2 | out(29): wire: 6 documents compared · 0 content-changed · 0 renumbered (ids only, explained by earlier carriers) · 0 outside the plan's wire carriers | err(1): REFUSED — could not finish: Error: ENOENT: no such file or directory, open '/nonexistent/x.json' (exit 2; TITAN_DEBUG=1 print…
cc prev cur --json /nonexistent/x.json | exit 2 | out(11): wire: 6 documents compared · 0 content-changed · 0 renumbered (ids only, explained by earlier carriers) · 0 outside the plan's wire carriers | err(1): REFUSED — could not finish: Error: ENOENT: no such file or directory, open '/nonexistent/x.json' (exit 2; TITAN_DEBUG=1 prints …
### ab-diff
abd prev prev (same run) | exit 0 | out(2): compared 18 cells: 0 differ (flip, or |Δ| ≥ 0.002), 18 within threshold | err(0): 
abd prev cur | exit 0 | out(2): compared 18 cells: 0 differ (flip, or |Δ| ≥ 0.002), 18 within threshold | err(0): 
abd prev moved | exit 0 | out(20):   flip P→f     android  P 0.99    → f 0.9     Δ-0.09  css/css-b/t2.html | err(0): 
abd empty empty | exit 2 | out(0):  | err(1): no section in the run dir for runs/empty
abd prev empty | exit 2 | out(0):  | err(1): no section in the run dir for runs/empty
abd nomanifest nomanifest | exit 0 | out(2): compared 0 cells: 0 differ (flip, or |Δ| ≥ 0.002), 0 within threshold | err(0): 
abd prev nomanifest | exit 0 | out(20):   only-exclude android  P 0.99    → —         Δ+0  css/css-b/t2.html | err(0): 
abd diffsnull diffsnull | exit 0 | out(2): compared 0 cells: 0 differ (flip, or |Δ| ≥ 0.002), 0 within threshold | err(0): 
abd prev diffsnull | exit 0 | out(20):   only-exclude android  P 0.99    → —         Δ+0  css/css-b/t2.html | err(0): 
abd dsstore prev | exit 0 | out(3): compared 18 cells: 0 differ (flip, or |Δ| ≥ 0.002), 18 within threshold | err(0): 
abd prev moved --platforms nosuch | exit 0 | out(2): compared 0 cells: 0 differ (flip, or |Δ| ≥ 0.002), 0 within threshold | err(0): 
abd prev moved --platforms web,nosuch | exit 0 | out(8):   flip P→f     web      P 0.99    → f 0.9     Δ-0.09  css/css-b/t2.html | err(0): 
abd prev moved --threshold 5 | exit 0 | out(20):   flip P→f     android  P 0.99    → f 0.9     Δ-0.09  css/css-b/t2.html | err(0): 
abd prev moved --threshold -1 | exit 0 | out(20):   flip P→f     android  P 0.99    → f 0.9     Δ-0.09  css/css-b/t2.html | err(0): 
abd prev moved >&- | exit 0 | out(0):  | err(0): 
abd prev moved |head -1 | exit 0 | out(2): ps=0 | err(0): 
abd prev moved --only-runs-root w/o runs-root | exit 2 | out(0):  | err(2):   REFUSED — --only-runs-root needs --runs-root DIR
abd cwd-trap: id prev in cwd (holds moved), runs-root has real prev | exit 0 | out(20):   flip f→P     android  f 0.9     → P 0.99    Δ+0.09  css/css-b/t2.html | err(0): 
abd cwd-trap --only-runs-root | exit 0 | out(2): compared 18 cells: 0 differ (flip, or |Δ| ≥ 0.002), 18 within threshold | err(0): 
cc cwd-trap: prev(cwd=moved) vs cur --runs-root | exit 1 | out(31): CONTROL FAILED: 18 capture(s) and 0 wire document(s) changed outside the carriers | err(0): 
### adjudicate
adj prev-cur --exp plan-min | exit 0 | out(16): ADJUDICATION: R1–R5 hold | err(0): 
adj prev-cur --exp {} | exit 2 | out(0):  | err(1): REFUSED — could not finish: TypeError: Cannot read properties of undefined (reading 'lost') (exit 2; TITAN_DEBUG=1 prints the stack)
adj prev-cur --exp {} (no base) | exit 2 | out(0):  | err(2):   REFUSED — no base run: the plan has no `base` key, so --base <run> is required
adj prev-cur --exp emptylists | exit 2 | out(0):  | err(1): REFUSED — could not finish: TypeError: Cannot read properties of undefined (reading 'lost') (exit 2; TITAN_DEBUG=1 prints the stack)
adj prev-moved --exp {} --base prev | exit 2 | out(0):  | err(1): REFUSED — could not finish: TypeError: Cannot read properties of undefined (reading 'lost') (exit 2; TITAN_DEBUG=1 prints the stack)
adj prev-moved --exp emptylists | exit 2 | out(0):  | err(1): REFUSED — could not finish: TypeError: Cannot read properties of undefined (reading 'lost') (exit 2; TITAN_DEBUG=1 prints the stack)
adj prev-moved --exp plan-min | exit 1 | out(34): ADJUDICATION: 1 rule(s) broken — do not ship | err(0): 
adj empty-empty record --exp plan-min --base empty | exit 2 | out(0):  | err(1): REFUSED — could not finish: TypeError: Cannot read properties of undefined (reading 'lost') (exit 2; TITAN_DEBUG=1 prints the stack)
adj prev-prev (same run) --exp plan-min | exit 0 | out(16): ADJUDICATION: R1–R5 hold | err(0): 
adj cur-prev swapped --exp plan-min | exit 2 | out(0):  | err(1): ORDER: this record is score-gate.mjs cur → prev; adjudication needs prev FIRST (score-gate.mjs prev <run> --movers 0 --json …). Refusing.
adj prev-nomanifest --exp plan-min | exit 1 | out(34): ADJUDICATION: 2 rule(s) broken — do not ship | err(0): 
adj nocaps-nocaps --exp {} --base nocaps | exit 2 | out(0):  | err(1): REFUSED — could not finish: TypeError: Cannot read properties of undefined (reading 'lost') (exit 2; TITAN_DEBUG=1 prints the stack)
adj prev-cur --exp plan-pred (prediction on unmoved cell) | exit 0 | out(17): ADJUDICATION: R1–R5 hold | err(0): 
adj truncated score | exit 2 | out(0):  | err(2):   REFUSED — cannot read score record score-trunc.json: Unterminated string in JSON at position 300 (line 24 column 7)
adj score={} | exit 2 | out(0):  | err(1): ORDER: this record is score-gate.mjs undefined → undefined; adjudication needs prev FIRST (score-gate.mjs prev <run> --movers 0 --json …). Refusing.
adj prev-cur >&- | exit 0 | out(0):  | err(0): 
adj prev-moved >&- | exit 1 | out(0):  | err(0): 
adj prev-moved | head -1 | exit 0 | out(2): ps=1 | err(0): 
adj --wave 55 on synthetic score (plan for another wave) | exit 2 | out(0):  | err(1): ORDER: this record is score-gate.mjs prev → cur; adjudication needs wave55-open FIRST (node tools/titan/score-gate.mjs wave55-open wave55-final --watch tools/titan/results/wave55-plan/watchlist.txt --movers 0 --json tools/titan/results/wave55-gate/sc…
adj --wave 55 --base prev on synthetic | exit 2 | out(0):  | err(2):   REFUSED — --base prev contradicts the plan's base wave55-open
### probe-readout
pr prev-cur plan-probe | exit 0 | out(16): PROBE: rules 1, 2, 3 and the must-not-move read hold | err(0): 
pr prev-moved plan-probe | exit 1 | out(35): PROBE: revert rules fired — revert the named units (leaks: bisect; may-move: look first) | err(0): 
pr prev-prev (same run) | exit 0 | out(16): PROBE: rules 1, 2, 3 and the must-not-move read hold | err(0): 
pr cur-prev swapped | exit 2 | out(0):  | err(1): ORDER: this record is score-gate.mjs cur → prev; the probe read needs prev FIRST (score-gate.mjs prev <probe> --movers 0 --json …), so that Δ = probe − prev. Refusing.
pr empty record --base empty | exit 3 | out(16): PROBE: no rule fired, but the read is INCOMPLETE — re-run the missing sections | err(0): 
pr prev-cur --exp {} | exit 2 | out(0):  | err(2):   REFUSED — the plan has no "lanes" object
pr prev-moved plan nolanes | exit 1 | out(33): PROBE: revert rules fired — revert the named units (leaks: bisect; may-move: look first) | err(0): 
pr prev-moved plan emptylane | exit 1 | out(33): PROBE: revert rules fired — revert the named units (leaks: bisect; may-move: look first) | err(0): 
pr prev-moved plan probeRun.sections=[] | exit 2 | out(0):  | err(2):   REFUSED — the plan's probeRun.sections is empty and no --sections was given: nothing would be read
pr prev-moved plan probeRun.sections=[zzz] | exit 3 | out(16): PROBE: no rule fired, but the read is INCOMPLETE — re-run the missing sections | err(0): 
pr prev-moved --sections nosuch | exit 3 | out(17): PROBE: no rule fired, but the read is INCOMPLETE — re-run the missing sections | err(0): 
pr prev-moved --stage1 othersec plan | exit 3 | out(16): PROBE: no rule fired, but the read is INCOMPLETE — re-run the missing sections | err(0): 
pr prev-moved --lanes L9 | exit 2 | out(0):  | err(1): UNKNOWN --lanes "L9": a prefix of no lane in L1-x — nothing would decide. Refusing.
pr prev-moved --lanes L1-x | exit 1 | out(35): PROBE: revert rules fired — revert the named units (leaks: bisect; may-move: look first) | err(0): 
pr prev-moved --lanes L1 | exit 1 | out(35): PROBE: revert rules fired — revert the named units (leaks: bisect; may-move: look first) | err(0): 
pr prev-nomanifest | exit 3 | out(16): PROBE: no rule fired, but the read is INCOMPLETE — re-run the missing sections | err(0): 
pr prev-moved --wave 55 (another wave)  | exit 2 | out(0):  | err(2):   REFUSED — the plan has a may-move class (unionMayMoveCaptures) but no owner: add mayMoveOwner {lane, unit} to the plan or pass --may-move-owner <lane>:<unit>
pr prev-moved >&- | exit 1 | out(0):  | err(0): 
pr prev-moved |head -1 | exit 0 | out(2): ps=1 | err(0): 
### cells.mjs
cells lookup t0 prev | exit 0 | out(6): css-b/t0.html|web                                                              P 0.99    | err(0): 
cells lookup nosuchterm prev | exit 0 | out(0):  | err(0): 
cells lookup '' prev | exit 2 | out(0):  | err(2):   REFUSED — lookup needs non-empty <terms>
cells lookup t0 empty | exit 0 | out(0):  | err(0): 
cells lookup t0 nomanifest | exit 0 | out(0):  | err(0): 
cells lookup t0 diffsnull | exit 0 | out(0):  | err(0): 
cells lookup t0 dsstore | exit 0 | out(6): css-b/t0.html|web                                                              P 0.99    | err(0): 
cells lookup t0 prev prev | exit 0 | out(6): css-b/t0.html|web                                                              P 0.99    → P 0.99    | err(0): 
cells lookup t0 cu --runs-root runs (prefix) | exit 2 | out(0):  | err(2):   REFUSED — no run dir with sections/ for "cu" (tried it as a path, then under: runs, $W/tools/titan/runs)
cells dump empty --json | exit 0 | out(1): runs/empty: 0 scored cells — web 0/0 · ios 0/0 · android 0/0 → o/cells-empty.json | err(0): 
cells dump nomanifest --json | exit 0 | out(1): runs/nomanifest: 0 scored cells — web 0/0 · ios 0/0 · android 0/0 → o/cells-nomanifest.json | err(0): 
cells dump prev --json | exit 0 | out(1): runs/prev: 18 scored cells — web 6/6 · ios 6/6 · android 6/6 → o/cells-prev.json | err(0): 
cells dump prev --json /nonexistent/x | exit 2 | out(0):  | err(2):   REFUSED — --json /nonexistent/x.json: directory /nonexistent does not exist or is not writable
cells dump prev --summary >&- | exit 0 | out(0):  | err(0): 
cells lookup t0 prev >&- | exit 0 | out(0):  | err(0): 
cells lookup t0 prev |head -1 | exit 0 | out(2): ps=0 | err(0): 
### lanekit
lanekit docs prev | exit 0 | out(7): css-b wpt__css-b__t2 css/css-b/t2.html components=2 | err(0): 
lanekit docs empty | exit 0 | out(1): lanekit docs over runs/empty: 0 per-test IR documents | err(0): 
lanekit docs nocaps (no per-test-ir) | exit 0 | out(1): lanekit docs over runs/nocaps: 0 per-test IR documents | err(0): 
lanekit cells prev | exit 0 | out(19): wpt__css-b__t2 android P 0.99 | err(0): 
lanekit cells empty | exit 0 | out(1): lanekit cells over runs/empty: 0 scored cells in 0 documents | err(0): 
lanekit cells nomanifest | exit 0 | out(1): lanekit cells over runs/nomanifest: 0 scored cells in 0 documents | err(0): 
lanekit cells diffsnull | exit 0 | out(1): lanekit cells over runs/diffsnull: 0 scored cells in 0 documents | err(0): 
lanekit cells dsstore | exit 0 | out(19): wpt__css-b__t2 android P 0.99 | err(0): 
lanekit cells prev >&- | exit 0 | out(0):  | err(0): 
lanekit cells prev --json /nonexistent/x | exit 2 | out(0):  | err(2):   REFUSED — --json /nonexistent/x.json: no such directory
### watchlist-check
wl prev watch | exit 0 | out(4):   unmatched 0 | err(0): 
wl prev watch-nomatch | exit 1 | out(3):     css-a/nosuch web | err(0): 
wl prev watch-empty | exit 2 | out(0):  | err(2):   REFUSED — watchlist has no watch line (only blanks / comments): watch-empty.txt
wl empty watch | exit 1 | out(4):     css-b/t1 ios | err(0): 
wl nomanifest watch | exit 1 | out(4):     css-b/t1 ios | err(0): 
wl nocaps watch | exit 0 | out(4):   unmatched 0 | err(0): 
wl diffsnull watch | exit 1 | out(4):     css-b/t1 ios | err(0): 
wl dsstore watch | exit 0 | out(4):   unmatched 0 | err(0): 
wl moved watch | exit 0 | out(4):   unmatched 0 | err(0): 
wl prev watch >&- | exit 0 | out(0):  | err(0): 
wl prev watch-nomatch >&- | exit 1 | out(0):  | err(0): 
wl prev watch-nomatch | head -1 | exit 0 | out(2): ps=1 | err(0): 
wl env RUN=runs/moved + --run runs/prev | exit 0 | out(4):   unmatched 0 | err(0): 
wl env RUN only | exit 0 | out(4):   unmatched 0 | err(0): 
wl cwd-trap prev --runs-root | exit 0 | out(4):   unmatched 0 | err(0): 
### corpus-snapshot
cs prev→cur | exit 0 | out(1): wrote o/snap.json totals {"web":{"passing":6,"measured":6},"ios":{"passing":6,"measured":6},"android":{"passing":6,"measured":6}} gained 0 lost 0 movers 0 builds 1 probeReverts 0 degenerateGains 0 | err(0): 
cs empty→empty (all-zero record, MISMATCH build block) | exit 0 | out(1): wrote o/snap-empty.json totals {"web":{"passing":0,"measured":0},"ios":{"passing":0,"measured":0},"android":{"passing":0,"measured":0}} gained 0 lost 0 movers 0 builds 1 probeReverts 0 degenerateGains | err(0): 
cs prev→prev (run == base) | exit 0 | out(1): wrote o/snap-same.json totals {"web":{"passing":6,"measured":6},"ios":{"passing":6,"measured":6},"android":{"passing":6,"measured":6}} gained 0 lost 0 movers 0 builds 1 probeReverts 0 degenerateGains  | err(0): 
cs --movers 0 record | exit 2 | out(0):  | err(1): NOT THE 0.005 RECORD: 18 of its 18 movers have |Δ| < 0.005 (e.g. css-a/css/css-a/t0.html android Δ 0); the snapshot's source is the --movers 0.005 record (expectations.json corpusSnapshotSource). Refusing (nothing written).
cs out unwritable | exit 2 | out(0):  | err(1): REFUSED — could not finish: Error: ENOENT: no such file or directory, open '/nonexistent/snap.json' (exit 2; TITAN_DEBUG=1 prints the stack)
cs >&- | exit 0 | out(0):  | err(0): 
### cell-census
census red-square prev --tree-root tree | exit 0 | out(1): red-square census runs/prev: scored cells 18 | PASSING red 0 (web 0 / ios 0 / android 0) over 0 tests | FAILING red 0 (web 0 / ios 0 / android 0) over 0 tests | predicate strict-red r>200&g<80&b<80, c | err(0): 
census red-square prev (no tree root; W has no refs) | exit 2 | out(0):  | err(3):   REFUSED — no refs tree: $W/tools/wpt/refs is not a directory; pass --tree-root <a tree with tools/wpt/refs>
census red-square empty | exit 2 | out(0):  | err(3):   REFUSED — $S/runs/empty: no section to read under sections/
census red-square nocaps | exit 2 | out(0):  | err(3):   REFUSED — runs/nocaps: none of 18 scored cell(s) has a readable capture under $S/runs/nocaps; nothing was judged
census red-square nomanifest | exit 2 | out(0):  | err(3):   REFUSED — $S/runs/nomanifest/sections/css-a/manifest.json: missing
census red-square diffsnull | exit 2 | out(0):  | err(3):   REFUSED — runs/diffsnull: no scored cell, nothing to census
census red-square dsstore | exit 0 | out(1): red-square census runs/dsstore: scored cells 18 | PASSING red 0 (web 0 / ios 0 / android 0) over 0 tests | FAILING red 0 (web 0 / ios 0 / android 0) over 0 tests | predicate strict-red r>200&g<80&b<80 | err(0): 
census red-square prev --section nosuch | exit 2 | out(0):  | err(3):   REFUSED — --section nosuch: no such section in runs/prev
census red-square prev --section css-a | exit 0 | out(1): red-square census runs/prev: scored cells 9 | PASSING red 0 (web 0 / ios 0 / android 0) over 0 tests | FAILING red 0 (web 0 / ios 0 / android 0) over 0 tests | predicate strict-red r>200&g<80&b<80, ca | err(0): 
census frame-ink prev --refs rev1 | exit 2 | out(0):  | err(3):   REFUSED — frame-ink compared 0 of 18 scored cell(s) (no capture 0 / no ref 18 / width mismatch 0); is --refs rev1 this run's refs revision dir?
census frame-ink prev --refs refs (one too high) | exit 2 | out(0):  | err(3):   REFUSED — frame-ink compared 0 of 18 scored cell(s) (no capture 0 / no ref 18 / width mismatch 0); is --refs refs this run's refs revision dir?
census frame-ink empty | exit 2 | out(0):  | err(3):   REFUSED — $S/runs/empty: no section to read under sections/
census frame-ink nocaps | exit 2 | out(0):  | err(3):   REFUSED — frame-ink compared 0 of 18 scored cell(s) (no capture 18 / no ref 0 / width mismatch 0); is --refs rev1 this run's refs revision dir?
census red-square prev >&- | exit 0 | out(0):  | err(0): 
census frame-ink prev | head -1 | exit 0 | out(1): ps=2 | err(3):   REFUSED — frame-ink compared 0 of 18 scored cell(s) (no capture 0 / no ref 18 / width mismatch 0); is --refs rev1 this run's refs revision dir?
census red-square prev --json /nonexistent/x | exit 2 | out(0):  | err(3):   REFUSED — --json /nonexistent/x.json: /nonexistent is not a writable directory
### doc-audit
da ok | exit 0 | out(4): cells 2 · OK 2 · FAIL 0 (runs: prev) | err(0): 
da fail (wrong expected) | exit 1 | out(3): cells 1 · OK 0 · FAIL 1 (runs: prev) | err(0): 
da rows=[] | exit 0 | out(3): cells 0 · OK 0 · FAIL 0 (runs: ) | err(0): 
da {} | exit 2 | out(0):  | err(2):   REFUSED — the cells table must be a JSON object with a "rows" array
da run missing | exit 2 | out(3): cells 1 · OK 0 · FAIL 1 (runs: nosuchrun) | err(1): doc-audit: 1 run(s) not on this machine, their rows were not judged: nosuchrun
da empty run | exit 2 | out(0):  | err(2):   REFUSED — $S/runs/empty: no section to read under sections/
da ok, cwd-trap (cwd/prev holds 'moved' data; --runs-root has the real prev) | exit 1 | out(4): cells 2 · OK 0 · FAIL 2 (runs: prev) | err(0): 
da ok >&- | exit 0 | out(0):  | err(0): 
da fail | head -1 | exit 0 | out(2): ps=1 | err(0): 
### review-sheets
rs lost prev moved | exit 0 | out(1): 18 cells → 3 sheet(s) in o/rs-lost | err(0): 
rs gained (empty list) prev moved | exit 0 | out(1): 0 cells → 0 sheet(s) in o/rs-gained | err(0): 
rs lost, runs swapped (moved prev) | exit 0 | out(1): 18 cells → 3 sheet(s) in o/rs-swapped | err(0): 
rs lost, same run twice (prev prev) | exit 0 | out(1): 18 cells → 3 sheet(s) in o/rs-same | err(0): 
rs lost, unrelated runs (cur2 nocaps) | exit 0 | out(1): 18 cells → 3 sheet(s) in o/rs-unrel | err(0): 
rs lost prev empty | exit 0 | out(1): 18 cells → 3 sheet(s) in o/rs-empty | err(0): 
rs lost nocaps nocaps | exit 0 | out(1): 18 cells → 3 sheet(s) in o/rs-nocaps | err(0): 
rs lost, no tree root (W has no refs, env unset) | exit 2 | out(0):  | err(2):   REFUSED — no refs tree: $W/tools/wpt/refs is not a directory (tree root from this tree); pass --tree-root <a tree with tools/wpt/refs> or --refs <dir>
rs lost >&- | exit 0 | out(0):  | err(0): 
rs lost outDir under a file | exit 2 | out(0):  | err(1): REFUSED — could not finish: Error: ENOTDIR: not a directory, mkdir '$S/watch.txt/x' (exit 2; TITAN_DEBUG=1 prints the stack)
### real runs: loadRun (score-gate) vs readers
score-gate wave54-final wave54-final | exit 0 | out(3246):     css-ui/css/css-ui/box-sizing-020.html android  P 0.9811 → 0.9811 (0) | err(0): 
cells dump wave54-final | exit 0 | out(1): wave54-final: 4096 scored cells — web 1243/1372 · ios 1131/1362 · android 1128/1362 → real/cells-wave54-final.json | err(0): 
cells lookup 'a' wave54-final | exit 0 | out(0):  | err(0): 
lanekit cells wave54-final | exit 0 | out(1): lanekit cells over wave54-final: 4096 scored cells in 1373 documents | err(0): 
lanekit docs wave54-final | exit 0 | out(1): lanekit docs over wave54-final: 1435 per-test IR documents | err(0): 
watchlist wave54-final | exit 1 | out(4):     css-b/t1 ios | err(0): 
ab-diff wave54-final wave54-final | exit 0 | out(1): compared 4096 cells: 0 differ (flip, or |Δ| ≥ 0.002), 4096 within threshold | err(0): 
census red-square wave54-final | exit 0 | out(1): red-square census $CAMP/tools/titan/runs/wave54-final: scored cells 4096 | PASSING red 156 (web 22 / ios 62 / android  | err(0): 
score-gate wave55-open wave55-open | exit 0 | out(4133):   json → real/score-wave55-open.json | err(0): 
cells dump wave55-open | exit 0 | out(1): wave55-open: 4096 scored cells — web 1243/1372 · ios 1131/1362 · android 1128/1362 → real/cells-wave55-open.json | err(0): 
cells lookup 'a' wave55-open | exit 0 | out(0):  | err(0): 
lanekit cells wave55-open | exit 0 | out(1): lanekit cells over wave55-open: 4096 scored cells in 1373 documents | err(0): 
lanekit docs wave55-open | exit 0 | out(1): lanekit docs over wave55-open: 1435 per-test IR documents | err(0): 
watchlist wave55-open | exit 1 | out(4):     css-b/t1 ios | err(0): 
ab-diff wave55-open wave55-open | exit 0 | out(1): compared 4096 cells: 0 differ (flip, or |Δ| ≥ 0.002), 4096 within threshold | err(0): 
census red-square wave55-open | exit 0 | out(1): red-square census $CAMP/tools/titan/runs/wave55-open: scored cells 4096 | PASSING red 156 (web 22 / ios 62 / android 7 | err(0): 
score-gate wave55-final wave55-final | exit 0 | out(4133):   json → real/score-wave55-final.json | err(0): 
cells dump wave55-final | exit 0 | out(1): wave55-final: 4096 scored cells — web 1243/1372 · ios 1131/1362 · android 1130/1362 → real/cells-wave55-final.json | err(0): 
cells lookup 'a' wave55-final | exit 0 | out(0):  | err(0): 
lanekit cells wave55-final | exit 0 | out(1): lanekit cells over wave55-final: 4096 scored cells in 1373 documents | err(0): 
lanekit docs wave55-final | exit 0 | out(1): lanekit docs over wave55-final: 1435 per-test IR documents | err(0): 
watchlist wave55-final | exit 1 | out(4):     css-b/t1 ios | err(0): 
ab-diff wave55-final wave55-final | exit 0 | out(1): compared 4096 cells: 0 differ (flip, or |Δ| ≥ 0.002), 4096 within threshold | err(0): 
census red-square wave55-final | exit 0 | out(1): red-square census $CAMP/tools/titan/runs/wave55-final: scored cells 4096 | PASSING red 150 (web 22 / ios 62 / android  | err(0): 
score-gate wave35-webmap wave35-webmap | exit 0 | out(10404):   json → real/score-wave35-webmap.json | err(0): 
cells dump wave35-webmap | exit 0 | out(1): wave35-webmap: 10199 scored cells — web 7138/10199 · ios 0/0 · android 0/0 → real/cells-wave35-webmap.json | err(0): 
cells lookup 'a' wave35-webmap | exit 0 | out(0):  | err(0): 
lanekit cells wave35-webmap | exit 0 | out(1): lanekit cells over wave35-webmap: 10199 scored cells in 10199 documents | err(0): 
lanekit docs wave35-webmap | exit 0 | out(1): lanekit docs over wave35-webmap: 0 per-test IR documents | err(0): 
watchlist wave35-webmap | exit 1 | out(4):     css-b/t1 ios | err(0): 
ab-diff wave35-webmap wave35-webmap | exit 0 | out(1): compared 10199 cells: 0 differ (flip, or |Δ| ≥ 0.002), 10199 within threshold | err(0): 
census red-square wave35-webmap | exit 2 | out(0):  | err(3):   REFUSED — wave35-webmap: 34 of 10199 scored cell(s) have no readable ref under $CAMP (first: css/css-backgrounds/background-image-001.html); pass --tree-root <the tree holdin
score-gate wave56-open wave56-open | exit 0 | out(155):   json → real/score-wave56-open.json | err(0): 
cells dump wave56-open | exit 0 | out(1): wave56-open: 141 scored cells — web 44/47 · ios 41/47 · android 41/47 → real/cells-wave56-open.json | err(0): 
cells lookup 'a' wave56-open | exit 0 | out(0):  | err(0): 
lanekit cells wave56-open | exit 0 | out(1): lanekit cells over wave56-open: 141 scored cells in 47 documents | err(0): 
lanekit docs wave56-open | exit 0 | out(1): lanekit docs over wave56-open: 48 per-test IR documents | err(0): 
watchlist wave56-open | exit 1 | out(4):     css-b/t1 ios | err(0): 
ab-diff wave56-open wave56-open | exit 0 | out(1): compared 141 cells: 0 differ (flip, or |Δ| ≥ 0.002), 141 within threshold | err(0): 
census red-square wave56-open | exit 2 | out(0):  | err(3):   REFUSED — $CAMP/tools/titan/runs/wave56-open/sections/css-anchor-position/manifest.json: missing
### control-check on real runs
cc wave55-final wave56-open --no-plan | exit 2 | out(1): --no-plan: no expectations read — every changed capture or wire document is listed as a leak | err(1): REFUSED — section(s) css-backgrounds, css-break, css-cascade, css-color, css-contain, css-counter-styles, css-display, css-flexbox, css-gaps, css-grid, css-images, css-lists, cs…
cc wave55-final wave56-open --no-plan --sections CSS2 | exit 0 | out(10): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
cc wave55-final wave56-open --no-plan --sections css-anchor-position | exit 1 | out(196): CONTROL FAILED: 138 capture(s) and 48 wire document(s) changed outside the carriers | err(0): 
cc wave35-webmap wave35-webmap --no-plan --sections compositing | exit 0 | out(10): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
cc wave54-final wave55-open --wave 54 --sections CSS2 | exit 0 | out(10): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
cc wave55-open wave55-final --wave 55 --sections CSS2 | exit 0 | out(10): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
### readout
ro final good (--geo good) | exit 0 | out(44): FINAL READ-OUT HOLDS — R6 (geometry gate) exit 0 · adjudicate exit 0 · union control exit 0 (outputs: g97/final/) | err(0): 
ro final cur=synth-bad (scores lost), fresh scoring, --geo for bad | exit 1 | out(46): FINAL READ-OUT FAILS — R6 (geometry gate) exit 0 · adjudicate exit 1 · union control exit 0 (outputs: $TMP/tmp.6LqnxAqUq7/bad1/) | err(0): 
ro final cur=synth-bad, --score = the GOOD run's record, --geo = the good run's | exit 0 | out(44): FINAL READ-OUT HOLDS — R6 (geometry gate) exit 0 · adjudicate exit 0 · union control exit 0 (outputs: $TMP/tmp.6LqnxAqUq7/bad2/) | err(0): 
ro final cur=synth-bad, --score good record, --geo bad | exit 2 | out(44): FINAL READ-OUT UNFINISHED — R6 (geometry gate) exit 0 · adjudicate exit 2 · union control exit 0 (outputs: $TMP/tmp.6LqnxAqUq7/bad3/) | err(0): 
ro final good --geo {} | exit 2 | out(44): FINAL READ-OUT UNFINISHED — R6 (geometry gate) exit 0 · adjudicate exit 2 · union control exit 0 (outputs: $TMP/tmp.6LqnxAqUq7/g0/) | err(0): 
ro final cur=synth-failed (driver FAILED status) | exit 2 | out(44): FINAL READ-OUT UNFINISHED — R6 (geometry gate) exit 0 · adjudicate exit 2 · union control exit 0 (outputs: $TMP/tmp.6LqnxAqUq7/f1/) | err(0): 
ro open good | exit 0 | out(21): OPENING READ-OUT worst step exit 0 | err(0): 
ro open cur=synth-failed (driver FAILED) | exit 0 | out(21): OPENING READ-OUT worst step exit 0 | err(0): 
ro open --no-plan (watch absent) | exit 2 | out(0):  | err(2):   REFUSED — no watchlist: set watch in the read-out data (with --no-plan there is no plan dir to take it from)
ro final >&- | exit 0 | out(0):  | err(0): 
ro final | head -1 | exit 0 | out(2): ps=2 | err(1): REFUSED — could not finish: Error: write EPIPE (exit 2; TITAN_DEBUG=1 prints the stack)
### wave-workflow render
wf render wave55 → stdout | exit 0 | out(1): return { lanes: results.filter(Boolean).map((r) => ({ id: r.id, status: r.fixed?.status || r.built?.status, summary: (r.fixed || r.built)?.summary?.slice(0, 500), patches: (r.fixed || r.built)?.patche | err(0): 
wf --check same | exit 0 | out(1): render --check: o/wf55.js matches $W/tools/titan/fixtures/wave-workflow/wave55.lanes.json | err(0): 
wf --check drift | exit 1 | out(0):  | err(1): render --check: DRIFT — o/wf55.js differs from a fresh render of $W/tools/titan/fixtures/wave-workflow/wave55.lanes.json
wf --check missing file | exit 2 | out(0):  | err(2):   REFUSED — cannot read --check file o/nosuch.js: ENOENT: no such file or directory, open 'o/nosuch.js'
wf --check empty file | exit 1 | out(0):  | err(1): render --check: DRIFT — o/empty.js differs from a fresh render of $W/tools/titan/fixtures/wave-workflow/wave55.lanes.json
wf --lanes {} | exit 2 | out(0):  | err(2):   REFUSED — lanes file lacks "wave"
wf lanes=[] | exit 2 | out(0):  | err(2):   REFUSED — lanes file has no lanes
wf wave97 lanes + --wave 55 plan (another wave) | exit 2 | out(0):  | err(2):   REFUSED — plan lanes [L1-hyphen-ios-linebox, L2-cbb-android, L3-positioned-parent-slot, L4-ua-heading-margin, L5-counter-suffix-rows, L6-android-paint-order, L7-instruments] differ from the lanes file [L1-x]
wf wave55 lanes + --exp {}  | exit 2 | out(0):  | err(2):   REFUSED — plan lanes [] differ from the lanes file [L1-hyphen-ios-linebox, L2-cbb-android, L3-positioned-parent-slot, L4-ua-heading-margin, L5-counter-suffix-rows, L6-android-paint-order, L7-instruments]
wf wave55 lanes + --exp emptylists (lanes {}) | exit 2 | out(0):  | err(2):   REFUSED — plan lanes [] differ from the lanes file [L1-hyphen-ios-linebox, L2-cbb-android, L3-positioned-parent-slot, L4-ua-heading-margin, L5-counter-suffix-rows, L6-android-paint-order, L7-instruments]
wf wave55 lanes + --wave 55 | exit 0 | out(1):      110 | err(0): 
wf --out /nonexistent/x.js | exit 2 | out(0):  | err(2):   REFUSED — cannot write --out file /nonexistent/x.js: ENOENT: no such file or directory, open '/nonexistent/x.js'
wf render >&- | exit 0 | out(0):  | err(0): 
wf render | head -1 | exit 0 | out(1): ps=0 | err(0): 
wf --check with stdout closed | exit 1 | out(0):  | err(1): render --check: DRIFT — o/wf55.js differs from a fresh render of $W/tools/titan/fixtures/wave-workflow/wave55.lanes.json
### plan-build rendered commands, run as written (cwd = a mirror, TITAN_RUNS_ROOT = synthetic runs)
pb-cmd stage1Probe.score | exit 2 | err: score-gate: run dir not found (synth-open) — a run-id under tools/titan/runs/ or a path with sections/
pb-cmd probeRun.score | exit 2 | err: score-gate: run dir not found (synth-open) — a run-id under tools/titan/runs/ or a path with sections/
pb-cmd stage1Probe.abDiff | exit 0 | err: 
pb-cmd stage1Probe.floors | exit 2 | err:   REFUSED — cannot read score record tools/titan/results/wave97-gate/stage1/synth-pre/score.json: ENOENT: no such file or directory, open 'tools/titan/results/wave97-gate/stage1/synth-pre/score.json'
pb-cmd stage1Probe.controls | exit 0 | err: 
pb-cmd stage1Probe.geometry | exit 2 | err: 
pb-cmd probeRun.floors | exit 2 | err:   REFUSED — cannot read score record tools/titan/results/wave97-gate/stage2/synth-probe/score.json: ENOENT: no such file or directory, open 'tools/titan/results/wave97-gate/stage2/synth-probe/score.json'
pb-cmd probeRun.controls | exit 0 | err: 
pb-cmd probeRun.geometry | exit 2 | err: 
pb-cmd adjudicate | exit 2 | err:   REFUSED — cannot read score record tools/titan/results/wave97-gate/score-final.json: ENOENT: no such file or directory, open 'tools/titan/results/wave97-gate/score-final.json'
pb-cmd open.alsoRun0 | exit 0 | err: 
pb-cmd snapshot | exit 0 | err: 
### plan-build rendered commands, run AS WRITTEN in a campaign-like mirror (own runs, own refs dir)
pbm-cmd stage1Probe.score | exit 0 | err: 
pbm-cmd stage1Probe.abDiff | exit 0 | err: 
pbm-cmd stage1Probe.floors | exit 1 | err: 
pbm-cmd stage1Probe.controls | exit 0 | err: 
pbm-cmd stage1Probe.geometry | exit 2 | err: REFUSED — could not finish: UnidentifiedImageError: cannot identify image file '$S/pbm/tools/titan/runs/synth-pre/sections/sec-a/ios-screenshots/wpt__sec-a__a1.png' (exit 2; TITAN_DEBUG=1 prints the stack)
pbm-cmd probeRun.score | exit 0 | err: 
pbm-cmd probeRun.abDiff | exit 0 | err: 
pbm-cmd probeRun.floors | exit 1 | err: 
pbm-cmd probeRun.controls | exit 0 | err: 
pbm-cmd probeRun.geometry | exit 2 | err: REFUSED — could not finish: UnidentifiedImageError: cannot identify image file '$S/pbm/tools/titan/runs/synth-probe/sections/sec-a/ios-screenshots/wpt__sec-a__a1.png' (exit 2; TITAN_DEBUG=1 prints the stack)
pbm-cmd open.alsoRun0 | exit 0 | err: 
### land-units
lu --print-order | exit 0 | out(1):   L5:U1-ios < L5:U1-ios-LRM | counter-suffix-rows §9 R1 (round 2, S2): the LRM re-cut sits on U1-ios (it edits ListMarkerBidi.swift, which U1-ios creates) | err(0): 
lu --check, root = not a repo | exit 2 | out(1): land-units.sh — wave 55 (CHECK: read-only) | err(1): land-units: $S/o is not a work-tree root
lu --check, root = unborn HEAD repo | exit 2 | out(1): land-units.sh — wave 55 (CHECK: read-only) | err(1): land-units: $TMP/tmp.bnraz44ZQG/repo has no commit (HEAD does not resolve) — there is nothing to land on
lu --check, manifest missing | exit 1 | out(125): SUMMARY  64 error(s), 0 warning(s) — NOT landable as is (--check touched nothing: no checkout, no rm, no apply on the tree) | err(0): 
lu --check, exp {} + emitted manifest | exit 1 | out(125): SUMMARY  63 error(s), 0 warning(s) — NOT landable as is (--check touched nothing: no checkout, no rm, no apply on the tree) | err(0): 
lu --check, detached HEAD | exit 1 | out(125): SUMMARY  63 error(s), 0 warning(s) — NOT landable as is (--check touched nothing: no checkout, no rm, no apply on the tree) | err(0): 
lu --check, truncated exp | exit 1 | out(119): SUMMARY  57 error(s), 0 warning(s) — NOT landable as is (--check touched nothing: no checkout, no rm, no apply on the tree) | err(0): 
lu --print-order minimal tables (header only) | exit 2 | out(0):  | err(1): land-units: the tables file $S/o/tables-min.txt is not a well-formed tables file: missing header key: subjectPrefix; missing header key: laneDirPrefix; missing header key: laneIds; missing header key: landedBy;
lu --check >&- | exit 1 | out(0):  | err(6): land-units: the ORDER / CONSTRAINTS tables are inconsistent — fix the table, nothing was read or touched
lu --check | head -1 | exit 0 | out(2): ps=141 | err(3): land-units: stopped by an unplanned error (status 1) before a verdict — nothing was judged
### plan-prose / json-intended-diff
pp --check --wave 55 (tracked plan, wave55 prose) | exit 0 | out(2): plan-prose --check: HOLDS | err(0): 
pp --check --wave 55 >&- | exit 0 | out(0):  | err(0): 
pp --check --wave 55 | head -1 | exit 0 | out(2): ps=0 | err(0): 
pp --check --exp {} | exit 2 | out(0):  | err(2):   REFUSED — the plan has no lanes object
pp --check --exp emptylists | exit 2 | out(0):  | err(2):   REFUSED — no run of record: the plan has no readAgainst and the prose data no runOfRecord
pp --check --exp emptylists + empty PLAN.md beside it | exit 2 | out(0):  | err(2):   REFUSED — no run of record: the plan has no readAgainst and the prose data no runOfRecord
pp --check PLAN.md without any gen block | exit 2 | out(0):  | err(2):   REFUSED — no run of record: the plan has no readAgainst and the prose data no runOfRecord
pp --check wave55 plan vs a PLAN.md with no gen block | exit 1 | out(117): plan-prose --check: FAILS — 115 violation(s) | err(0): 
pp --fill --out /nonexistent/x.md | exit 2 | out(0):  | err(2):   REFUSED — cannot write /nonexistent/x.md (No such file or directory)
jd a b (no mode) | exit 0 | out(10): # top-level keys: before 2 · after 2; planDecisions ids: before 0 · after 0 | err(0): 
jd a a --appends-only (identical files) | exit 0 | out(6): # appends only: YES | err(0): 
jd a b --appends-only (a value changed) | exit 1 | out(11): # appends only: NO — /a | err(0): 
jd a b --intended {paths:{}} | exit 1 | out(11): # the structural diff is exactly the intended set: NO | err(0): 
jd a a --intended {paths:{}} | exit 0 | out(7): # the structural diff is exactly the intended set: YES | err(0): 
jd a a --intended {a} (intended change did not happen) | exit 1 | out(7): # the structural diff is exactly the intended set: NO | err(0): 
jd a b --appends-only >&- | exit 2 | out(0):  | err(1): REFUSED — could not finish: AttributeError: 'NoneType' object has no attribute 'write' (exit 2; TITAN_DEBUG=1 prints the stack)
jd a b --appends-only | head -1 | exit 0 | out(2): ps=1 | err(0): 
jd truncated before | exit 2 | out(0):  | err(2):   REFUSED — before is not valid UTF-8 JSON: score-trunc.json (Unterminated string starting at: line 24 column 4 (char 297))
### geometry gate (campaign-like mirror, plan = the plan-build synthetic wave 97)
geo synth-pre --exp (base from plan) | exit 2 | out(0):  | err(1): REFUSED — could not finish: UnidentifiedImageError: cannot identify image file '$S/pbm/tools/titan/runs/synth-pre/sections/sec-a/ios-screenshots/wpt__sec-a__a1.png' (exit 2; TITAN_DEBUG=1 prints the stack)
geo synth-pre --base synth-pre (itself) | exit 2 | out(1): REFUSED — --base synth-pre is the run itself: every base-relative read (L1 glyphs, L6 [X], L3 / L5 [C] / [K], L4 crop) would compare the picture with itself and pass; read against the opening run (t | err(0): 
geo synth-pre --sections nosuch | exit 2 | out(1): REFUSED — unknown scope: --sections ['nosuch'] (neither a key's section nor a section of synth-pre); --lanes - (a prefix of no lane in ['L1-alpha', 'L2-beta']): an empty scope would read as a vacuou | err(0): 
geo synth-pre --sections sec-b (no key there) | exit 2 | out(3): REFUSED — 0 keys in scope (lanes all, sections sec-b): nothing was gated, and that is not a pass | err(0): 
geo synth-pre --lanes L2 (lane without probes) | exit 2 | out(1): REFUSED — 0 keys in scope (lanes L2, sections all): nothing was gated, and that is not a pass | err(0): 
geo synth-pre --lanes L9 | exit 2 | out(1): REFUSED — unknown scope: --sections - (neither a key's section nor a section of synth-pre); --lanes ['L9'] (a prefix of no lane in ['L1-alpha', 'L2-beta']): an empty scope would read as a vacuous pa | err(0): 
geo --exp {} | exit 2 | out(0):  | err(2):   REFUSED — the plan $S/plan-empty.json is not a geometry plan this gate can read: no "interpreter" string (the pinned probe interpreter); no "lanes" object
geo --wave 55 on synth run (another wave's plan; no wave55 plan in mirror) | exit 2 | out(0):  | err(2):   REFUSED — plan not found: tools/titan/results/wave55-plan/expectations.json
geo synth-pre >&- | exit 1 | out(0):  | err(33): AttributeError: 'NoneType' object has no attribute 'flush'
geo synth-pre | head -1 | exit 0 | out(1): ps=2 | err(1): REFUSED — could not finish: UnidentifiedImageError: cannot identify image file '$S/pbm/tools/titan/runs/synth-pre/sections/sec-a/ios-screenshots/wpt__sec-a__a1.png' (exit 2; TITAN_DEBUG=1 prints the stack)
geo synth-pre --json /nonexistent/x.json | exit 2 | out(0):  | err(2):   REFUSED — --json /nonexistent/x.json cannot be written (FileNotFoundError)
geo from another cwd with --tree-root | exit 2 | out(0):  | err(1): REFUSED — could not finish: UnidentifiedImageError: cannot identify image file '$S/pbm/tools/titan/runs/synth-pre/sections/sec-a/ios-screenshots/wpt__sec-a__a1.png' (exit 2; TITAN_DEBUG=1 prints the stack)
residual synth-pre --base synth-open | exit 2 | out(0):  | err(1): REFUSED — could not finish: UnidentifiedImageError: cannot identify image file '$S/pbm/tools/titan/runs/synth-pre/sections/sec-a/ios-screenshots/wpt__sec-a__a1.png' (exit 2; TITAN_DEBUG=1 prints the stack)
residual synth-pre --base synth-pre (itself) | exit 2 | out(0):  | err(1): REFUSED — could not finish: UnidentifiedImageError: cannot identify image file '$S/pbm/tools/titan/runs/synth-pre/sections/sec-a/ios-screenshots/wpt__sec-a__a1.png' (exit 2; TITAN_DEBUG=1 prints the stack)
residual synth-pre nosuchcell | exit 1 | out(1): nosuch/cell.html ios                                                           NO SPEC  residual: no declared zone for nosuch/cell.html ios | err(0): 
residual >&- | exit 1 | out(0):  | err(33): AttributeError: 'NoneType' object has no attribute 'flush'
### plan-build
pb synthetic ok | exit 0 | out(1):     L2-beta: sec-a/a1.html ios  -> carrier of L1-alpha | err(0): 
pb cells snapshot all-zero (cells {}) | exit 1 | out(0):  | err(1): PLAN REFUSED — a plan check failed: prediction on an unscored cell: sec-a/a1.html ios (exit 1; nothing written)
pb cells snapshot of ANOTHER run (run: synth-open) under the run-of-record's file name | exit 0 | out(21):     L2-beta: sec-a/a1.html ios  -> carrier of L1-alpha | err(0): 
pb --runs-root = empty dir (run of record absent) | exit 2 | out(0):  | err(2):   REFUSED — no run dir with sections/ for "synth-final" (tried it as a path, then under: $S/o, $W/tools/titan/runs)
pb --runs-root where run of record has empty sections/ | exit 1 | out(0):  | err(1): PLAN REFUSED — a plan check failed: alpha.geometry.py [A] a1 ios: no ios capture of sec-a/a1.html in synth-final (exit 1; nothing written)
pb cwd-trap: cwd holds synth-final/sections (empty) | exit 1 | out(0):  | err(1): PLAN REFUSED — a plan check failed: alpha.geometry.py [A] a1 ios: no ios capture of sec-a/a1.html in synth-final (exit 1; nothing written)
pb --out unwritable | exit 2 | out(0):  | err(2):   REFUSED — --out cannot be written: /nonexistent/out
pb >&- | exit 2 | out(0):  | err(2):   REFUSED — stdout is closed: the report would be lost (nothing written; run with stdout open)
pb | head -1 | exit 0 | out(2): ps=0 | err(0): 
pb --code-paths empty file | exit 2 | out(0):  | err(2):   REFUSED — code-paths file has no pathspec: $S/watch-empty.txt
pb --code-paths with a mistyped pathspec | exit 0 | out(1):     L2-beta: sec-a/a1.html ios  -> carrier of L1-alpha | err(0): 
### ab-arms.sh (dry-run only, throwaway git init repo)
ab dry-run arms ok | exit 2 | out(13):   - arm drop-U1: section css-a is not one of gate-driver.sh's corpus sections | err(0): 
ab dry-run empty arms file | exit 2 | out(8):   - no arm in $S/o/arms-empty.txt | err(0): 
ab dry-run comment-only arms file | exit 2 | out(8):   - no arm in $S/o/arms-comment.txt | err(0): 
ab --run empty arms file | exit 2 | out(8):   - no arm in $S/o/arms-empty.txt | err(0): 
ab dry-run root = not a repo | exit 2 | out(0):  | err(3): ab-arms.sh: REFUSED — git show-ref failed (rc 128) in $S/o: fatal: not a git repository (or any of the parent directories): .git
ab dry-run --hasher missing | exit 2 | out(14):   - arm drop-U1: section css-a is not one of gate-driver.sh's corpus sections | err(0): 
ab dry-run --ab-diff missing | exit 2 | out(14):   - arm drop-U1: section css-a is not one of gate-driver.sh's corpus sections | err(0): 
ab dry-run detached HEAD | exit 2 | out(14):   - arm drop-U1: section css-a is not one of gate-driver.sh's corpus sections | err(0): 
ab dry-run >&- | exit 2 | out(0):  | err(10): $W/tools/titan/ab-arms.sh: line 282: printf: write error: Bad file descriptor
ab dry-run | head -1 | exit 0 | out(2): ps=141 | err(0): 
cc prev prev --exp plan with a carrier (same run) | exit 0 | out(12): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
cc prev PREV (case variant of the same dir) --no-plan | exit 0 | out(13): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
cc prev alias-link --no-plan | exit 0 | out(13): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
abd prev alias-link | exit 0 | out(2): compared 18 cells: 0 differ (flip, or |Δ| ≥ 0.002), 18 within threshold | err(0): 
cc wave55-open wave55-open --no-plan --sections CSS2 (real run against itself) | exit 0 | out(10): CONTROL HOLDS: every changed capture and wire document is a carrier the plan named | err(0): 
score-gate + adjudicate: wave55-open → wave55-open with --wave 55 | exit 0 | out(1): ADJUDICATION: 1 rule(s) broken — do not ship | err(0): 
probe-readout on the same self record --wave 55 | exit 0 | out(1): PROBE: revert rules fired — revert the named units (leaks: bisect; may-move: look first) | err(0): 
### hand-off: plan-build synthetic plan → the readers it names
plan97(plan-build synthetic).adjudicate as written | exit 2 | out(0):  | err(1): REFUSED — could not finish: TypeError: Cannot read properties of undefined (reading 'lost') (exit 2; TITAN_DEBUG=1 prints the stack)
### readout final: the current run named by id / by path (campaign-like mirror, real geometry gate)
readout final, final.cur by id | exit 1 | FINAL READ-OUT FAILS — R6 (geometry gate) exit 0 · adjudicate exit 1 · union control exit 0 (outputs: /pri
readout final, final.cur by path | exit 2 | FINAL READ-OUT UNFINISHED — R6 (geometry gate) exit 0 · adjudicate exit 2 · union control exit 0 (outputs:
readout final, final.cur by abs | exit 2 | FINAL READ-OUT UNFINISHED — R6 (geometry gate) exit 0 · adjudicate exit 2 · union control exit 0 (outputs:
### build-hash.sh (ADB / XCRUN stubs that print nothing, pool dir = mktemp, throwaway repos)
bh label, no device, no built app (both sides missing) | exit 1 | out(6): asset    sha1 ios=MISSING android=MISSING  (the last test-all IR both bundles embed: compare digests only with the same asset line) | err(0): 
bh root = not a repo | exit 2 | out(0):  | err(2):   REFUSED — --root $S/o is not inside a git work tree
bh root = unborn HEAD | exit 2 | out(0):  | err(3):   REFUSED — --root $TMP/tmp.JnYEfjz8Oa/unborn has no HEAD commit
bh --code-paths with a mistyped pathspec magic | exit 2 | out(0):  | err(3):   REFUSED — git status over the code paths failed (see git's message above): $S/o/cp-bad.txt
bh --code-paths empty file | exit 2 | out(0):  | err(2):   REFUSED — code-paths file has no pathspec: $S/watch-empty.txt
bh --out unwritable | exit 2 | out(0):  | err(2):   REFUSED — --out cannot be appended to: /nonexistent/h.txt
bh >&- | exit 2 | out(0):  | err(1):   REFUSED — could not write the block to stdout
bh | head -1 | exit 0 | out(2): ps=1 | err(0): 
bh ADB stub missing (/nonexistent/adb) | exit 1 | out(6): asset    sha1 ios=MISSING android=MISSING  (the last test-all IR both bundles embed: compare digests only with the same asset line) | err(0): 
geo synth-final ok-run >&- | exit 0 | (verdict kept, nothing printed)
```
