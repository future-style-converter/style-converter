# Lane readout — skeptic findings (2026-12-18)

Reviewed: `tools/titan/readout.mjs` (sha256 2d4c1bcb…), `readout-lib.mjs`
(1b5adcfb…), `readout.test.mjs` (4d15e7c8…), `fixtures/readout/` — the digests
in `_note.md` FILES match the files on disk. Nothing below is taken from the
note: every row was re-run. I wrote only this file and scratch under
`$TMPDIR` / the session scratchpad. Mutations were applied to a mirror copy,
never in the worktree. Frozen per-wave scripts were run only from a scratch
mirror (CONTRACT §2). `git status --short -- 'tools/titan/results/wave5*'`
was empty before and after; no file under the campaign tree's runs or refs is
newer than my start marker.

Host: macOS, node v22.21.0, bash 3.2, `/opt/homebrew/bin/python3.12` present,
`/usr/bin/python3` = 3.9.6.

## Result in one paragraph

The wave-55 goldens are real: all 10 + 4 + 6 records are byte-identical when
I replay them by hand, and two differentials the builder did not run also
hold (the closing read-out WITH the geometry step actually running, and the
opening read-out against the frozen wave-56 script on another run pair). The
defects are elsewhere: (1) a scoring step that fails does not stop the closing
read-out, so the verdict is computed from whatever old `score-final.json` is
in the gate folder — exit 0, HOLDS; (2) with no refs tree (this worktree's
default) the red-square census record is written as 0 / 0 with exit 0;
(3) the opening read-out's exit code and several default commands are not
pinned by any test; (4) several inputs that should be refused are accepted
(a non-numeric band, an output path that is also an input, a frozen-copy path
spelled `./tools/…`, a plan whose `lanes` is a number).

## Setup used by the synthetic repros (bash; run once per shell)

```bash
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
RO="node $W/tools/titan/readout.mjs"
T=$(mktemp -d); WD=$T/world
cat > $T/mkworld.mjs <<'EOF'
// A synthetic world shaped like readout.test.mjs's: 4 runs (synth-prev/open/final/probe), refs, a wave-97 plan + watchlist, a data file, a geometry record.
import fs from 'node:fs'; import path from 'node:path';
const { requireSharp } = await import(process.argv[3]);
const sharp = requireSharp(); const WORLD = process.argv[2];
const png = async (file, rgb) => { fs.mkdirSync(path.dirname(file), { recursive: true }); await sharp({ create: { width: 8, height: 8, channels: 3, background: { r: rgb[0], g: rgb[1], b: rgb[2] } } }).png().toFile(file); };
const SEC = 'css-sx', TESTS = ['t0', 't1'], DIRS = { web: 'screenshots', ios: 'ios-screenshots', android: 'android-screenshots' };
async function makeRun(name, cells) {
  const sdir = path.join(WORLD, 'runs', name, 'sections', SEC); fs.mkdirSync(sdir, { recursive: true });
  fs.writeFileSync(path.join(sdir, 'tests.list'), TESTS.map(t => `css/${SEC}/${t}.html`).join('\n') + '\n');
  const results = {};
  for (const t of TESTS) { const diffs = {};
    for (const pf of Object.keys(DIRS)) { const [ssim, pass, rgb] = cells[`${t} ${pf}`] || [0.99, true, [40, 90, 200]]; diffs[`${pf}-ref`] = { ssim, wptPass: pass }; await png(path.join(sdir, DIRS[pf], `wpt__${SEC}__${t}.png`), rgb); }
    results[`css/${SEC}/${t}.html`] = { browserRef: { path: `tools/wpt/refs/r/${SEC}/${t}.png`, diffs } }; }
  fs.writeFileSync(path.join(sdir, 'manifest.json'), JSON.stringify({ wpt: { results } }));
  fs.mkdirSync(path.join(WORLD, 'runs', name, 'gate-driver'), { recursive: true });
  fs.writeFileSync(path.join(WORLD, 'runs', name, 'gate-driver', `${SEC}.status`), 'OK attempt=1 web=2/2 android=2/2 ios=2/2 \n');
}
for (const t of TESTS) await png(path.join(WORLD, 'tree', 'tools', 'wpt', 'refs', 'r', SEC, `${t}.png`), [40, 90, 200]);
const GAIN = { 't1 ios': [0.97, true, [60, 120, 230]] }, BASE = { 't1 ios': [0.9, false, [40, 90, 200]] };
await makeRun('synth-prev', BASE); await makeRun('synth-open', BASE); await makeRun('synth-final', GAIN); await makeRun('synth-probe', GAIN);
const PLAN = { wave: 97, base: 'synth-open', expected: { lost: [], unmeasuredNow: [], newlyMeasured: [] },
  lanes: { 'L1-synth': { predictions: [{ cell: `${SEC}/t1.html ios`, to: 'P', confidence: 'MED', units: ['U1'] }], mustNotMove: [`${SEC}/t0.html web`], revertUnits: { U1: { captures: { ios: [`wpt__${SEC}__t1`] } } } } },
  unionCaptureCarriers: { web: [], ios: [`wpt__${SEC}__t1`], android: [] }, unionWireCarriers: [], probeRun: { sections: [SEC] }, probeDecisions: { reverted: [], looks: [] } };
fs.mkdirSync(path.join(WORLD, 'plan97'), { recursive: true });
fs.writeFileSync(path.join(WORLD, 'plan97', 'expectations.json'), JSON.stringify(PLAN, null, 1));
fs.writeFileSync(path.join(WORLD, 'plan97', 'watchlist.txt'), `${SEC}/t1.html ios\n`);
fs.writeFileSync(path.join(WORLD, 'readout97.json'), JSON.stringify({ gateDir: 'g97', open: { prev: 'synth-prev', cur: 'synth-open', band: '0.005' }, final: { cur: 'synth-final', band: '0.005', probeRun: 'synth-probe', abThreshold: '0.002' } }, null, 1));
fs.writeFileSync(path.join(WORLD, 'geo97.json'), JSON.stringify({ run: 'synth-final', base: 'synth-open', rows: [], gatingFail: [], gatingUnmeasured: [] }, null, 1));
EOF
node $T/mkworld.mjs $WD $W/tools/titan/gate-common.mjs
unset TITAN_RUNS_ROOT TITAN_TREE_ROOT
A="--data $WD/readout97.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/tree"
```

Every synthetic repro below starts in a fresh `cd $(mktemp -d)`, so the
tool's cwd-relative records (`g97/…`) land in scratch. The setup block and
every repro were run once more from a clean `bash` before this file was
written.

## Findings

### S1 — BLOCKING — a failed scoring step does not stop the closing read-out: the verdict is read from a stale `score-final.json`, exit 0

`runFinal` prints `rc=<n>` for `scoreOfRecord` / `scoreReadout` and goes on
(readout.mjs:318, 320). `adjudicate` and `probe-readout` then read
`<gateDir>/score-final.json` — whatever is there. The gate folder normally
already holds one (a re-read after a re-capture, or the tracked record). So
when score-gate cannot score the current run (it exits 1 with a stack on a
manifest it cannot parse, an unreadable watchlist, an unwritable `--json`),
the read-out still says HOLDS and exits 0. This is check 11's question: the
stage-1 exit is read as nothing at all.

```bash
X=$(mktemp -d); cd $X
$RO final $A --geo $WD/geo97.json > r1.txt 2>&1; echo "run 1 exit $?"; tail -1 r1.txt
printf '{"wpt": {"results": {' > $WD/runs/synth-final/sections/css-sx/manifest.json   # the current run can no longer be scored
$RO final $A --geo $WD/geo97.json > r2.txt 2> e2.txt; echo "run 2 exit $?"; grep -E '^rc=|^adjudicate exit|^FINAL' r2.txt
node $T/mkworld.mjs $WD $W/tools/titan/gate-common.mjs   # rebuild the world for the next repro
```

Observed: run 2 prints `rc=1`, `rc=1` (both scoring steps; score-gate's
SyntaxError stack is on stderr), `adjudicate exit 0`, and
`FINAL READ-OUT HOLDS — R6 … exit 0 · adjudicate exit 0 · union control exit 0`,
process exit 0. `g97/score-final.json` has the same sha256 before and after
run 2 (cf9d112b…): the verdict is run 1's. Expected: exit 2, UNFINISHED
(a scoring step whose exit is not 0 judged nothing), and no reader run on a
record this read-out did not produce. The frozen script had the same hole;
closing it changes no record (it is on the failure path only).

### S2 — BLOCKING — with no refs tree the red-square census record is written as 0 / 0, exit 0

`resolveTreeRoot()` falls back to this tree even when it has no
`tools/wpt/refs` (this worktree, CI). `runLib` hands that root to
`censusRun()`, which finds no ref, counts nothing and does not throw; the
read-out writes the line as a record. scope/readout.md (ownership-and-hazards
B1) names exactly this silent zero. review-sheets refuses in the same
situation ("no refs tree"); the census does not.

```bash
G=tools/titan/results/wave55-gate; m=$(mktemp -d); mkdir -p $m/$G
for f in score-final.json geometry-final.json score-final.movers0005.json; do cp $W/$G/$f $m/$G/; done
(cd $m && env -u TITAN_TREE_ROOT TITAN_RUNS_ROOT=$CAMP/tools/titan/runs node $W/tools/titan/readout.mjs final \
   --data $W/tools/titan/fixtures/readout/wave55.readout.json --wave 55 --score $G/score-final.json --geo $G/geometry-final.json | tail -1; echo "exit $?")
cut -c120-330 $m/$G/final/red-square-census.txt; cut -c120-330 $W/$G/final/red-square-census.txt
```

Observed: exit 0, `FINAL READ-OUT HOLDS`, and the record says
`scored cells 4096 | PASSING red 0 (web 0 / ios 0 / android 0) over 0 tests | FAILING red 0 …`;
the committed record says `PASSING red 150 (web 22 / ios 62 / android 66) over 80 tests | FAILING red 58 …`.
The same happens with a mistyped `--tree-root` (a directory that does not
exist): `$RO final --data $WD/readout97.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/no-such-tree --geo $WD/geo97.json`
→ exit 0, HOLDS. Expected: the one REFUSED line in the record (as the tool
already does when the census throws), or a refusal before the run when the
tree root has no `tools/wpt/refs`. The verdict line is not affected (the
census does not gate); the record is wrong.

### S3 — MAJOR — the opening read-out's exit code is not pinned by any test

`open` exits with the worst step exit. No test runs `open` with a failing
step, so these mutants pass all 24 tests WITH local inputs:

| mutant (mirror copy) | result |
|---|---|
| readout.mjs `const w = worstExit(rcs);` → `const w = worstExit([]);` (open always exits 0) | 24 pass / 0 fail |
| readout.mjs the watchlist step's exit not pushed into `rcs` | 24 pass / 0 fail |
| readout.mjs `r.status === null ? 2 : r.status` → `? 0 :` (a reader killed by a signal counts as pass) | 24 pass / 0 fail |
| readout.mjs `sections OK:` counts every line, not the `: OK` ones (final and open) | 24 pass / 0 fail |
| readout.mjs the `--- control` summary lines of `open` removed | 24 pass / 0 fail |

Runner: the block under "Mutation runner" below, ids O6 O6b O7 O9 O9b O26.
Expected: at least one end-to-end `open` whose control or watchlist step
exits 1 and one where it exits 2, asserting the process exit.

### S4 — MAJOR — default commands that no test (or no CI test) pins

Mutants of `DEFAULT_TOOLS` in readout-lib.mjs, whole suite:

| mutant | local inputs | CI shape |
|---|---|---|
| `probeToFinal`: `{probe}`/`{cur}` swapped and `--threshold 0.9` | 24 pass | (same) |
| `geometry`: `{cur}`/`{pre}` swapped and `--json {geo}` dropped | 24 pass | (same) |
| `sheets`: `{pre}`/`{cur}` swapped | killed by the local final golden | 21 pass, 3 skipped |
| `predictionCells`: `{pre}`/`{cur}` swapped | killed by the local final golden | 21 pass, 3 skipped |
| `controlOpen`: `{pre} {pre}` (a run against itself) | killed by the local open golden | 21 pass, 3 skipped |
| census run on `preDir` instead of `curDir` | (not run) | 21 pass, 3 skipped |

So the default geometry command and the default probe→final command are
executed by no test at all (every test passes `--geo`; the wave-55 probe run
is pruned and the wave-97 assertion is only `out.includes('rc=0')`), and four
more are guarded only by goldens that need run dirs with a shelf life of one
wave (CONTRACT §0.3). The M11 row of the note pins the threshold of the
FROZEN table fixture, not of `DEFAULT_TOOLS`. Ids O16 O20b O17 O19 O27 O29.
(I ran the geometry step by hand — see "Differentials" — and it is correct
today; nothing keeps it so.)

### S5 — MAJOR — the band is not checked: a typo gives `movers(|Δ|>=NaN) 0`, exit 0

`band` only has to be a non-empty string. score-gate turns anything
non-numeric into NaN and reports zero movers. This is the class of error the
lib's header says it fixes ("open56 shipped with the wrong mover band").

```bash
G=tools/titan/results/wave55-gate; m=$(mktemp -d); mkdir -p $m/$G $m/tools/titan/results/wave55-plan
cp $W/$G/geometry-final.json $m/$G/; cp $W/tools/titan/fixtures/watchlist-check/wave55.watchlist-746.txt $m/tools/titan/results/wave55-plan/watchlist.txt
jq '.final.band="0.005x"' $W/tools/titan/fixtures/readout/wave55.readout.json > $m/data.json
(cd $m && TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node $W/tools/titan/readout.mjs final --data data.json --wave 55 --geo $G/geometry-final.json | grep -E 'sheets-movers|^FINAL'; echo "exit ${PIPESTATUS[0]}")
grep per-cell $m/$G/score-final.txt $W/$G/score-final.txt
```

Observed: exit 0, HOLDS, `0 cells → 0 sheet(s) in …/sheets-movers`, and
`score-final.txt` says `movers(|Δ|>=NaN) 0` where the record says
`movers(|Δ|>=0.005) 14`. Synthetic, opening gate:
`cd $(mktemp -d); jq '.open.band="0.005x"' $WD/readout97.json > d.json; $RO open --data d.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/tree`
→ `score (movers 0.005x) exit 0`, `movers(|Δ|>=NaN) 0`, worst step exit 0.
`"-1"` is accepted too. Expected: exit 2 for a band that is not a
non-negative number (same for `abThreshold`, which ab-diff itself refuses).

### S6 — MAJOR — `--out` does not cover the score and geometry records; they are written into `<gateDir>` relative to the cwd

```bash
X=$(mktemp -d); O=$(mktemp -d); cd $X
$RO final $A --geo $WD/geo97.json --out $O/records > /dev/null 2>&1; echo "exit $?"; find . -type f | sort
```

Observed: `./g97/score-final.json`, `score-final.movers0.txt`,
`score-final.movers0005.json`, `score-final.txt` under the cwd (plus
`geometry-final.json` / `geometry-final.out.txt` when the geometry step
runs), although `--out` named another directory. There is no flag for these
six paths; they come from `gateDir` in the data file. With the lane's own
fixture (`gateDir: tools/titan/results/wave55-gate`) and cwd = the repo
root, `readout.mjs final --data fixtures/readout/wave55.readout.json --wave 55 --out /tmp/x`
would rewrite the tracked `wave55-gate/score-final.*` records (with today's
774-line watchlist, so with other bytes). I did not run that in the worktree.
CONTRACT §2: "Write only to the paths given by `--json` / `--out`". Expected:
`--out` (or one more flag) moves every record, or the tool refuses to write
into a `gateDir` that holds tracked records unless told to.

### S7 — MAJOR — an output path that is also an input is not refused; the input is overwritten, exit 0

The only "same file" check is pre ≠ cur run dir. Four cases, each exit 0 /
HOLDS:

```bash
# (a) --score is a hard link of an output path: the score record is truncated mid-run
X=$(mktemp -d); cd $X; $RO final $A --geo $WD/geo97.json > /dev/null 2>&1
mkdir in; cp g97/score-final.json in/score.json; rm -rf g97; mkdir -p g97/final; ln in/score.json g97/final/probe-readout.txt
shasum -a 256 in/score.json | cut -c1-12
$RO final $A --geo $WD/geo97.json --score in/score.json > o.txt 2>&1; echo "exit $?"; tail -1 o.txt | cut -c1-22; shasum -a 256 in/score.json | cut -c1-12
# (b) --geo under another letter case of an output path (case-insensitive volume)
X=$(mktemp -d); cd $X; mkdir -p g97/final; cp $WD/geo97.json g97/final/CONTROL-FINAL-UNION.JSON
$RO final $A --geo g97/final/CONTROL-FINAL-UNION.JSON > o.txt 2>&1; echo "exit $?"; head -c 40 g97/final/CONTROL-FINAL-UNION.JSON
# (c) the watchlist is an output path: it is truncated before score-gate reads it
X=$(mktemp -d); cd $X; mkdir g97; cp $WD/plan97/watchlist.txt g97/score-final.movers0.txt
jq '.final.watch="g97/score-final.movers0.txt"' $WD/readout97.json > d.json
$RO final --data d.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/tree --geo $WD/geo97.json > o.txt 2>&1; echo "exit $?"
# (d) --out inside a run dir
X=$(mktemp -d); cd $X; cp -R $WD/runs runs
$RO final --data $WD/readout97.json --exp $WD/plan97/expectations.json --runs-root $X/runs --tree-root $WD/tree --geo $WD/geo97.json --out $X/runs/synth-final/sections/css-sx > o.txt 2>&1; echo "exit $?"; ls runs/synth-final/sections/css-sx | head -3
```

Observed: (a) exit 0 HOLDS, `in/score.json` sha cf9d112b… → 562c9da4… (it
now holds probe-readout's refusal text); (b) exit 0 HOLDS, the geometry
record now starts `{ "pre": "synth-open", "post": …` (control-check's JSON);
(c) exit 0 HOLDS, the watchlist is gone; (d) exit 0, 11 records written
inside the run's section dir (CONTRACT §2: "never inside a run dir").
Expected: exit 2 before anything is written, comparing device + inode of
every input with every output that exists (the tool already has `sameDir`).

### S8 — MAJOR — the "print-only" refusal of a frozen per-wave tool is a string prefix; other spellings run the frozen copy in place

`runRefusal` tests `tool.startsWith('tools/titan/results/')`.

```bash
# print-only evidence (nothing is executed): the [run refused] mark disappears
X=$(mktemp -d); cd $X
for t in tools/titan/results/wave55-gate/adjudicate.mjs ./tools/titan/results/wave55-gate/adjudicate.mjs tools/titan/../titan/results/wave55-gate/adjudicate.mjs; do
  jq --arg t "$t" '.tools={final:{adjudicate:{run:"node",tool:$t,args:["{score}","--geometry","{geo}"],stdout:"{out}/adjudicate-final.txt",merge:true}}}' $WD/readout97.json > d.json
  $RO final --data d.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/tree --geo $WD/geo97.json --print | grep '^adjudicate' | grep -c 'run refused' | sed "s|^|$t -> lines marked [run refused]: |"
done
# executed, in a MIRROR (so the frozen copy runs inside the mirror, never in the worktree)
M=$(mktemp -d); mkdir -p $M/tools/titan/results
rsync -a --exclude results --exclude runs $W/tools/titan/ $M/tools/titan/
(cd $W && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan/results/wave55-gate/adjudicate.mjs tools/titan/results/wave55-plan/expectations.json | tar -x -C $M)
cp $W/package.json $M/; ln -s $W/node_modules $M/node_modules
X=$(mktemp -d); cd $X
jq '.tools={final:{adjudicate:{run:"node",tool:"./tools/titan/results/wave55-gate/adjudicate.mjs",args:["{score}","--geometry","{geo}"],stdout:"{out}/adjudicate-final.txt",merge:true}}}' $WD/readout97.json > d.json
node $M/tools/titan/readout.mjs final --data d.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/tree --geo $WD/geo97.json > o.txt 2> e.txt; echo "exit $?"; grep -c 'frozen per-wave copy' e.txt; head -1 g97/final/adjudicate-final.txt | cut -c1-110
```

Observed: marks 1 / 0 / 0; in the mirror the read-out does not refuse (0
lines of "frozen per-wave copy") and `adjudicate-final.txt` starts
`ORDER: this record is score-gate.mjs synth-open → synth-final; adjudication needs wave55-open FIRST`
— the wave-55 copy's own text, so it ran. Also not refused (each tried in
the mirror): `tools//titan/results/…`, `tools/titan/Results/…` (case-insensitive
volume), `tools/titan/./red-square-census.mjs` (the census CLI), and
`../../../../../../../../bin/echo` — a path outside the tree is handed to
node and its exit 1 is printed as `FINAL READ-OUT FAILS`. Expected: the tool
path is normalised (and real-pathed) before the test, and a tool that
resolves outside `tools/titan/` is refused (exit 2). CONTRACT §1 forbids
running a frozen copy from its tracked location; with the worktree's own
tool, `./tools/titan/results/…` in a data file would do exactly that.

### S9 — MAJOR — a plan whose `lanes` is a number, `true` or `""` gives HOLDS, exit 0

`predictionTerms` does `Object.values(exp.lanes)`; for 5, `true` and `""`
that is `[]`, so the tool reads "no prediction rows" and skips the step
(for `null`, a string with characters, or a list with entries it is a clean
one-line exit 2).

```bash
X=$(mktemp -d); cd $X; mkdir p; jq '.lanes=5' $WD/plan97/expectations.json > p/expectations.json; cp $WD/plan97/watchlist.txt p/
$RO final --data $WD/readout97.json --exp p/expectations.json --runs-root $WD/runs --tree-root $WD/tree --geo $WD/geo97.json > o.txt 2>&1; echo "exit $?"; grep -E 'prediction rows|^FINAL' o.txt
```

Observed: `the plan has no corpus prediction rows`, `FINAL READ-OUT HOLDS`,
exit 0 (adjudicate and control-check accept the same plan: "gating
predictions 0", so the verdict is theirs too — but `lanes` is a level this
tool reads itself). Expected: exit 2, one line (`lanes` must be an object).
The full sweep (18 plan keys × 10 shapes + 7 raw files, and the same for the
data file) found no exit 1 for a non-verdict and no stack from readout's own
code; the other exit-0 rows are shapes readout does not read.

### S10 — MINOR — `final.pre` silently replaces the plan's `base` for probe-readout (a differential the note does not explain)

Second input for the frozen/shared differential: PRE = wave54-final,
CUR = wave55-open (wave-55 plan, whose `base` is wave55-open), scores
computed, geometry record given.

```bash
m=$(mktemp -d); cd $W && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan package.json | tar -x -C $m     # frozen mirror
ln -s $CAMP/tools/titan/runs $m/tools/titan/runs; mkdir -p $m/tools/wpt; ln -s $CAMP/tools/wpt/refs $m/tools/wpt/refs; ln -s $W/node_modules $m/node_modules
G=tools/titan/results/wave55-gate
(cd $m && CUR=wave55-open PRE=wave54-final GEO=$G/geometry-final.json OUT=outA SCORE0_TXT=outA/s0.txt SCORE5=outA/s5.json SCORE5_TXT=outA/s5.txt bash $m/$G/final55-analysis.sh > frozen.txt 2>&1; echo "frozen exit $?")
s=$(mktemp -d); mkdir -p $s/$G $s/tools/titan/results/wave55-plan; cp $W/$G/geometry-final.json $s/$G/; cp $W/tools/titan/results/wave55-plan/watchlist.txt $s/tools/titan/results/wave55-plan/
jq '.final.cur="wave55-open" | .final.pre="wave54-final"' $W/tools/titan/fixtures/readout/wave55.readout.json > $s/data.json
(cd $s && TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node $W/tools/titan/readout.mjs final --data data.json --wave 55 --geo $G/geometry-final.json --out outA > shared.txt 2>&1; echo "shared exit $?")
diff $m/frozen.txt $s/shared.txt
```

Observed: identical records for sections, both scores, union control, the
three sheet indexes and prediction cells. Different: (1) probe-readout —
frozen `rc=2` with `ORDER: this record is … wave54-final → wave55-open; the
probe read needs wave55-open FIRST`, shared `rc=1` with `PROBE: revert rules
fired` (the default table passes `--base {pre}`, and probe-readout lets it
override the plan's base); (2) adjudicate exits 2 in both, but the shared
read-out prints no reason line: the shared adjudicate refuses with
`REFUSED — --base wave54-final contradicts the plan's base wave55-open`, and
the summary grep (`ORDER|NOT A|…`) does not match `REFUSED`; (3) the verdict
word, FAILS/1 vs UNFINISHED/2 (the note's deviation 3). Expected: the
read-out refuses up front when `final.pre` contradicts the plan's `base`
(adjudicate already does), or the note lists it.

### S11 — MINOR — bare node stacks on stderr, and the "every output can be written" pre-check skips the `--json` outputs

```bash
X=$(mktemp -d); cd $X; mkdir p; cp $WD/plan97/expectations.json p/; mkdir p/watchlist.txt        # the watchlist is a directory
$RO final --data $WD/readout97.json --exp p/expectations.json --runs-root $WD/runs --tree-root $WD/tree --geo $WD/geo97.json > o.txt 2> e.txt; echo "exit $? stderr lines $(wc -l < e.txt) stack lines $(grep -c '^    at ' e.txt)"
X=$(mktemp -d); cd $X; mkdir -p g97/score-final.json                                              # a --json output path is a directory
$RO final $A --geo $WD/geo97.json > o.txt 2> e.txt; echo "exit $? stack lines $(grep -c '^    at ' e.txt) files written: $(find . -type f ! -name o.txt ! -name e.txt | wc -l)"
```

Observed: exit 2 both times (in a clean gate dir; with an older score record
present it is S1), but 34 stderr lines with 12 stack lines in the first and
6 stack lines plus 15 files written in the second. The same with a
`chmod 000` watchlist. Expected (the exit-code rule; the note's "an output
that cannot be written … before anything is written"): one line, nothing
written — the watchlist checked as a readable regular file, and
`writableProblem` applied to `{score}`, `{score5}`, `{geo}` and the control
`--json` path as well as to the `stdout` records. The stack is score-gate's
(not editable), which is why the pre-check has to be here.

### S12 — MINOR — a non-gating reader that refuses leaves HOLDS / exit 0; the prediction-cells step counts the refusal as rows

```bash
X=$(mktemp -d); cd $X
jq '.tools={final:{predictionCells:{run:"node",tool:"tools/titan/cells.mjs",args:["lookup","{terms}","{pre}","{cur}","--no-such-flag"],stdout:"{out}/prediction-cells.txt",merge:true}}}' $WD/readout97.json > d.json
$RO final --data d.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/tree --geo $WD/geo97.json > o.txt 2>&1; echo "exit $?"; grep -E '^rows|^FINAL' o.txt | cut -c1-40; cat g97/final/prediction-cells.txt
```

Observed: exit 0, `rows: 2` — the two lines are cells.mjs's usage and
REFUSED lines; its exit code is not printed anywhere. probe-readout and
ab-diff refusals print `rc=2` and likewise leave HOLDS / exit 0 (S7a shows
one). The note states that non-gating steps never change the exit; it does
not say a refusal is counted as data. Expected: print the step's exit, and
do not report `rows:` for a step that exited non-zero.

### S13 — MINOR — runs given as paths (CONTRACT §2 allows them)

```bash
X=$(mktemp -d); cd $X
jq --arg r "$WD/runs" '.open.prev=($r+"/synth-prev") | .open.cur=($r+"/synth-open")' $WD/readout97.json > d.json
$RO open --data d.json --exp $WD/plan97/expectations.json --tree-root $WD/tree > o.txt 2>&1; echo "exit $?"; find g97 -name '*.txt' -path '*watchlist-check*'
jq --arg r "$WD/runs" '.final.pre=($r+"/synth-open")' $WD/readout97.json > d2.json
$RO final --data d2.json --exp $WD/plan97/expectations.json --runs-root $WD/runs --tree-root $WD/tree --geo $WD/geo97.json > o.txt 2>&1; echo "exit $?"; sed -n 2p g97/final/adjudicate-final.txt | cut -c1-160
```

Observed: (open) exit 0, but the watchlist record is
`g97/watchlist-check./var/folders/…/world/runs/synth-open.txt` — a directory
tree named after the path, because the record name is built from `{cur}` as
typed; (final) exit 2,
`REFUSED — --base /…/runs/synth-open contradicts the plan's base synth-open`:
the same run named by path cannot be the base. Expected: the record name
from the run's basename, and `{pre}` compared with the plan's base by run
dir, or the data-file doc says "ids only".

### S14 — MINOR — the `red-square-census.txt` golden row is IDENTICAL only at this machine's campaign path

The committed record starts
`red-square census /Users/dranak/…/trusting-bohr-bd6fbf/tools/titan/runs/wave55-final: …`
and `censusLine` prints the resolved run dir. With the same run reached by
another path the row is DIFFERENT — I saw it: the frozen script run from my
scratch mirror (`…/frozen/tools/titan/runs/wave55-final`) differs from the
record in that file and in no other. On another machine that holds the run,
the local golden FAILS instead of skipping. Expected: the note says so, or
the golden compares the line after its run-dir prefix.

## What held (re-run by me)

- **Tests**, three shapes: local inputs `# tests 24 / pass 24 / fail 0 / skipped 0`;
  `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent` →
  `# tests 24 / pass 21 / fail 0 / skipped 3`; local inputs with
  `TITAN_PYTHON=/usr/bin/python3` → 24 / 24. Same count everywhere; the 3
  skips are the local goldens.
- **GOLDENS** by hand, `cmp` per file, into a mirrored cwd: G3 all 10
  IDENTICAL; G4 stdout differs from the record in line 34 only; G5 all 4
  IDENTICAL; G6 all 6 IDENTICAL; G7 the two control-open files differ and
  are equal after the v1-keys projection (the JSON projection re-done in
  Python); G2 the 73 terms recomputed in Python with gen.py's own expression
  equal the fixture. No false IDENTICAL row.
- **Differential the builder did not run, 1** — the closing read-out with
  the geometry step actually running (no `--geo`): frozen
  `final55-analysis.sh` from a scratch mirror vs the shared tool with
  `--tree-root <the mirror>`, wave55-open → wave55-final, score record
  given. stdout identical except the census line's run-dir prefix;
  `geometry-final.json` and its `.out.txt` byte-identical between the two;
  the nine text records identical. Both say `R6 exit 1` / FAILS today (the
  refs were rewritten after the record; the committed record's R6 is 0) —
  the two tools agree, which is what the differential tests.
- **Differential 2** — the opening read-out against the frozen
  `open56-readout.sh` (vendored copy + the vendored wave-56 control-check,
  placed in the scratch mirror only), pair wave55-open → wave55-final,
  `--no-plan`, band `0.01` (the frozen script's effective band). Both exit 1.
  `sections-open.status.txt`, `control-open.{txt,json}`,
  `watchlist-check.wave55-final.txt`, `score-open.json`,
  `score-open.movers0.json` byte-identical; `score-open.txt` identical after
  the `json →` path; `score-open.movers0.txt` differs by the WATCHLIST block
  only; stdout differs by the header line, the band label and the final
  line — all three stated in the note.
- **Forward use**: `grep -nE 'wave[0-9]{2}'` on the two code files — 4 hits,
  all comment lines. No run id, lane id, band or plan default in code; no
  path derived from the script's location other than `REPO_ROOT` for the
  tool to spawn.
- **CLI**: through a symlink in `$TMPDIR` with no arguments → exit 2 and the
  usage line; a flag without its value, twice, or empty → exit 2; both
  `--exp` and `--wave`, a missing plan (the message names the path searched),
  an unknown run (names every root searched), `--wave ../55`, `--wave 5`,
  a data / plan / `--geo` / `--score` that is a directory or `chmod 000` →
  exit 2, two lines (usage + REFUSED), nothing written.
- **Pipe closed early**: `final … | head -1`, `final … | true`,
  `open … | true` → exit 2, one line.
- **Write discipline**: no `!!` line under `tools/titan`; no symlink under
  `fixtures/readout`; no code line of the test spells `runs/wave<digits>-`;
  `git status --short -- 'tools/titan/results/wave5*'` empty at the end.
- **Mutations of the note**, re-applied to a mirror copy: M1 M9 M13 M14 M17
  M18 M19 M23 M29 M30 — each makes its named test fail (fail 1, pass 0).
- **Inputs unlike wave 55**: no `probeDecisions` / no `probeRun` key (HOLDS);
  an empty carrier list (control exit 1, FAILS — a verdict); a section
  without a manifest (adjudicate R3 fails, control refuses → UNFINISHED,
  exit 2); a test present in one run only (R2 + three LEAK lines, FAILS);
  a test named `t(1)+é[x]$^.*` (three rows found, HOLDS).

## Mutation runner (mirror copy)

```bash
M=$(mktemp -d); mkdir -p $M/tools/titan/results
rsync -a --exclude results --exclude runs $W/tools/titan/ $M/tools/titan/
(cd $W && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan/results/wave55-gate tools/titan/results/wave55-plan tools/titan/results/wave52-gate tools/titan/results/wave52-plan tools/titan/results/wave54-plan | tar -x -C $M)
cp $W/package.json $M/; ln -s $W/node_modules $M/node_modules
# one mutant: edit $M/tools/titan/<file> (replace the anchor exactly once), then
(cd $M && TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/readout.test.mjs | grep -E '^# (tests|pass|fail|skipped)|^not ok')
# CI shape: (cd $M && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/readout.test.mjs | grep -E '^# ')
# restore: cp $W/tools/titan/<file> $M/tools/titan/<file>
```

The unmutated mirror gives `# tests 24 / pass 24`. Anchors and replacements:

| id | file | anchor → replacement | result |
|---|---|---|---|
| O6 | readout.mjs | `const w = worstExit(rcs);` → `const w = worstExit([]);` | survives (24 pass, local) |
| O6b | readout.mjs | `step('watchlist-check', runTool(T('watchlist').cmd, err).rc);` → run it, print `exit 0`, push nothing | survives (local) |
| O7 | readout.mjs | `r.status === null ? 2 : r.status` → `r.status === null ? 0 : r.status` | survives (local) |
| O9 / O9b | readout.mjs | the `.filter(l => l.includes(': OK'))` / `': OK '` dropped from the two section counts | survive (local) |
| O26 | readout.mjs | the `--- control` summary loop of `runOpen` deleted | survives (local) |
| O16 | readout-lib.mjs | probeToFinal args `['{cur}', '{probe}', '--threshold', '0.9', …]` | survives (local) |
| O20b | readout-lib.mjs | geometry args `['{pre}', '{plan}', '--base', '{cur}', '{runsRoot}', '{treeRoot}', '{extra}']` | survives (local) |
| O17 / O19 / O27 / O29 | readout-lib.mjs / readout.mjs | sheets and cells `{pre}`↔`{cur}`; controlOpen `{pre} {pre}`; `censusRun(ctx.preDir, …)` | survive in CI shape (21 pass, 3 skipped); O17 O19 O27 killed by the local goldens |
| O15 | readout-lib.mjs | adjudicate without `--geometry {geo}` | killed (fill / render unit test) |
| O21 | readout.mjs | score step not run, `rc=0` printed | killed (3 tests) |
| O22 | readout.mjs | control exit forced to 0 | killed |
| O25 | readout.mjs | probe→final always skipped | killed (2 tests) |
| O28 | readout.mjs | geometry exit forced to 0 when the step runs | killed (the missing-interpreter case) |

## Smaller observations (not findings)

- The data file is not quite "checked as a whole": the other kind's section
  is not looked at (`"open": 5` passes `final`), and `tools.final` = `5`,
  `true` or `[]` is accepted and ignored (the default table is used).
- With `--wave NN` the plan is read from the tool's own tree
  (gate-common `planPath`), while the default watchlist is
  `tools/titan/results/wave<NN>-plan/watchlist.txt` relative to the cwd. The
  goldens rely on this (G5 scores with the 746-line list placed in the
  mirror while the plan comes from the worktree); a caller whose cwd is
  another checkout gets a plan from one tree and a watchlist from the other
  under one printed path.
- `readout.test.mjs` leaves its `readout-test-*` directory in `os.tmpdir()`.
