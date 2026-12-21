# Lane lanekit — skeptic findings

Reviewed 2026-12-18 against `_note.md` (STATUS: COMPLETE) and CONTRACT.md v2. Everything below was run, not read.
Nothing in `W` was edited except this file; mutations ran on `mktemp -d` mirrors; frozen per-wave censuses ran only
from scratch mirrors. After the review the owned files still match the 18 sha256 digests in the note
(`cd tools/titan && grep -E '^[0-9a-f]{64}  ' results/shared-toolkit/lanekit/_note.md | shasum -a 256 -c -`: all OK).

Shorthand: `W` = this worktree, `CAMP` = the campaign tree (read only).

## What holds (re-run, no finding)

- **Tests, four environments** — `# tests 41` in every one, `fail 0` in every one:
  local inputs + python3.12: pass 41 / skipped 0; local inputs + `TITAN_PYTHON=/usr/bin/python3` (3.9.6): 41 / 0;
  `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: 15 / 26; no runs, python present: 38 / 3.
  Also `PYTHONNOUSERSITE=1 TITAN_PYTHON=/usr/bin/python3` without runs (the real "no PIL, no numpy" case: on this
  host `/usr/bin/python3` DOES see PIL 11.3.0 / numpy 2.0.2 through the user site): 38 / 3, so the package and
  `geomlib.cli` import without either library.
- **GOLDENS rows 1-4** — re-ran each command, `cmp` against the tracked record: all IDENTICAL
  (3561, 40412, 125498, 15703 bytes; row 4 under both 3.12 and 3.9.6). Rows 5-7 run inside the suite (blob ids of the
  three frozen files equal `git rev-parse HEAD:<path>`).
- **A proof the builder did not run** — frozen census (scratch mirror: `git archive HEAD` of `score-gate.mjs`,
  `wave55-plan`, `wave54-plan`, `fixtures`; `tools/titan/runs` → `$TITAN_RUNS_ROOT`) against its port on
  `wave55-final`, `wave55-open` and `wave54-final`: cbb stdout, pps stdout + `--json`, csr stdout — byte-equal in all
  9 pairs (12 `cmp`s).
- **Kit cell lookup vs the scorer's exact key** on those three runs: 1435 documents, 4096 cells, 0 lookup
  differences, 0 stems without a document, no key outside its section; Python `cells()` + `cell_text` and
  `lanekit.mjs` print the same 4096 lines per run.
- **Forward use**: no `wave[0-9]{2}` on a code line of `lanekit.mjs`, `lanekit/**/*.py` or the ports; no run id,
  plan or unit default; the port driven with the wave-53 and wave-55 plans refuses an absent unit (exit 2) and runs
  with a wave-55 unit (`A vs wave-55 probeDecisions NB-ios …`).
- **CLI**: through a symlink in `$TMPDIR` with no arguments exit 2 + usage; flag without a value, flag twice, empty
  value, `--exp`, `--wave`, both, unknown run (message lists the roots searched), `--json=x`, `--help`: all exit 2.
- **Exit-code rule, lanekit.mjs CLI**: 32 wrong-shaped run dirs × `docs` / `cells` (manifest null / list / number /
  not JSON / a directory / unreadable; `wpt`, `results`, a result, `browserRef`, `diffs`, a cell of the wrong type;
  a document that is not JSON / a directory / unreadable; `sections` a file; `per-test-ir` a file): never exit 1,
  never a stack; every refusal is one line (S7 is the one shape that is accepted when it should not be).
  `| head -1` and `| true` on a real run: exit 0, empty stderr.
  The cbb port with 24 plan bodies plus a directory and a missing file (null, list, number, string at every level
  it reads): 24 end in exit 2 with one line or a usage refusal; the two that are well-formed (an empty carrier list,
  a list with a null) run and exit 0.
- **Write discipline**: run from a copy, only the two `--json` files appeared; a refusal leaves no file; an
  unwritable directory, a hard link to a run file, another letter case of the run dir, a relative path into the
  run: refused (exit 2), run file intact. `git status --short -- 'tools/titan/results/wave5*'`: empty. The three
  CAMP runs hold no file newer than the start of the review.
- **Never reaches CI**: no `!!` line under `tools/titan`; no symlink under `fixtures/lanekit` or `lanekit/`; no
  `__pycache__`; wave 56's `literalRunReferences` (from `campaign/wave56-corpus-run:tools/titan/corpus-run.mjs`)
  returns `[]` for `lanekit.test.mjs`.
- **Mutations**: 26 of the builder's 41 were re-applied to a mirror and all KILLED — M01 M05 M06 M07 M10 M11 M12
  M13 M14 M15 M16 M18 M20 M21 M22 M24 M25 M26 M28 M29 M30 M31 M33 M35 M37 M38 — plus my T01-T05 (EPIPE exits 1; an
  empty flag value accepted; `--exp` / `--wave` not special-cased; the `--json` directory check dropped; the
  inside-run check dropped). Every one of the 41 tests failed under at least one mutant I ran, so no test is unable
  to fail.

## Findings

Repro for S1-S4, S6, S7 is one bash script (writes only under `mktemp -d`); the block is at the end of this file.

### S1 — major — `--json` through a symlinked FILE writes into the run dir and overwrites a run input, exit 0

`checkJsonTarget` resolves the target's DIRECTORY (`realpath` + device/inode walk) and refuses a hard link, but
never looks at whether the target itself is a symlink. `--json side/link.json` where `link.json` →
`<run>/sections/s/manifest.json` passes every check, `writeFileSync` follows the link, and the manifest `cells` had
just read is replaced by the tool's own JSON; exit 0. A dangling link creates a new file inside the run dir.
The note's claim ("not inside the run dir … survives a symlinked spelling") is true only for a symlinked directory.
Expected: exit 2, as for the hard link. Actual: `rc=0`, `RUN MANIFEST OVERWRITTEN`; `new.json` listed in the run.
Related: mutant S07 (`fs.realpathSync(dir)` → `path.resolve(dir)` in `isInsideDir`) survives all 41 tests — the
test's `run-link` points at the run dir itself, which `statSync` already follows.

### S2 — major — a reader that closes the pipe early: the kit's Python catch-all and both JS ports end in a stack

- `lanekit.main.run` (the note's "one top-level catch-all of a lane script"; it is `geomlib.cli.run`): with a
  read-out longer than one pipe buffer and `| head -1`, the `BrokenPipeError` is caught, then `sys.stdout.flush()`
  inside the handler raises it again: two tracebacks (17 lines under 3.9.6, 20 under 3.12), exit 120.
  The root cause sits in `geometry/geomlib/cli.py:30` (geometry lane's file); lanekit re-exports it untested for
  this case, and the Python half has no counterpart of `guardStdout`.
- The ported JS censuses (`cbb`, `pps`) import the kit but never call its exported `guardStdout`: `| true` gives
  `Unhandled 'error' event … write EPIPE`, 25 stderr lines, **exit 1**. Their headers promise "2 refused / could
  not finish (one line on stderr)". On `wave54-final` both reproduce the same way.
- The csr port as shipped, on `wave54-final | true`: exit 120, two `Exception ignored … BrokenPipeError` lines.

`lanekit.mjs` itself is clean (exit 0, empty stderr) — the fix it has is simply not applied to the code a later wave
is told to copy.

### S3 — minor — a wrong `TITAN_LANEKIT` or a missing `geomlib` is exit 1 with a stack

The JS ports `await import(TITAN_LANEKIT)` before `runMain`: a path that does not exist gives
`ERR_MODULE_NOT_FOUND`, 20 lines, exit 1 (an EMPTY value is refused cleanly, a wrong one is not). The Python port
with the package but no `geometry/` beside it: `ModuleNotFoundError: No module named 'geomlib'`, traceback, exit 1.
Both fail loudly, but with the code and shape the exit-code rule reserves for a verdict.

### S4 — minor — two behaviour differences from the frozen copies / the scorer that the note does not list

- **Duplicate stem, csr census**: with `css/s/dup.html` (web f 0.1) and `css/s/dup.htm` (web P 0.9) in one manifest
  the frozen csr census prints `cells: web P 0.9` (its `cells_of` assigns, so the LAST key wins) and the port prints
  `cells: web f 0.1` (first wins). FOLLOW-UPS lists the `.htm` case for cbb only. Not in the corpus (0 non-`.html`
  keys in the three local runs).
- **`scoreExcluded: []` / `{}`**: `score-gate` `loadRun` excludes the cell (JS truthy), `lanekit.runs.cells` scores
  it (Python falsy): `0 scored cells` vs `{'wpt__s__a': {'web': (0.5, True), 'ios': (0.6, True)}}`. The note says
  the parity run "holds every edge case". No manifest carries such a value today.

### S5 — minor — core rules that no test pins (mutants that survive all 41 tests, local goldens included)

Applied to a mirror with `TITAN_RUNS_ROOT` / `TITAN_TREE_ROOT` set (baseline 41 pass, 0 skipped):

| id | file | mutation | result |
|---|---|---|---|
| S03 | lanekit.mjs | `rest.lastIndexOf('.')` → `rest.indexOf('.')` (extension cut at the FIRST dot) | SURVIVED |
| S30 | lanekit/runs.py | `rest.rfind('.')` → `rest.find('.')` | SURVIVED |
| S02 | lanekit.mjs | `pctOf`: drop `d.type === 'percentage' &&` | SURVIVED |
| S01 | lanekit.mjs | `dp`: `['EM', 'REM']` → `['EM']` | SURVIVED |
| S07 | lanekit.mjs | `isInsideDir`: `fs.realpathSync(dir)` → `path.resolve(dir)` | SURVIVED |
| S06 | lanekit.mjs | `checkJsonTarget`: drop `fs.accessSync(dir, W_OK)` | SURVIVED |
| S16 | lanekit.mjs | `checkJsonTarget` only when `o.cmd === 'cells'` (`docs --json` unguarded) | SURVIVED |
| S08 | lanekit.mjs | `guardStdout`: non-EPIPE error `process.exit(2)` → `process.exit(0)` | SURVIVED |
| S10 | lanekit.mjs | `tree`: first component of a duplicated id wins | SURVIVED |
| S33 | lanekit/runs.py | `cells`: drop the "no manifest → skip the section" guard | SURVIVED |
| S38 | lanekit/probe.py | `emit`: `if not why` → `if why is None` (docstring: `''` / `[]` are OK) | SURVIVED |
| S53 | ported csr census | `prop = wire.first_data` → `wire.last_data` | SURVIVED |

S03 / S30 matter most: each local run has **42 scored keys with more than one dot** (`*.tentative.html` and the
like), so the "last dot" rule is live on real data, yet neither a unit test (the only dotted case is `x.v2`) nor a
local golden (the three censuses print none of those documents) would notice it regress. S53 contradicts the port
header and the note ("the census read the FIRST declaration, and its record depends on it"): the record is
byte-identical with the LAST. 26 other mutants of mine were killed (S04 S05 S09 S11 S12 S13 S17 S18 S19 S20 S31 S32
S34 S35 S36 S37 S39 S40 S52 S54 S55, T01-T05); S14, S15 are equivalent mutants; S50 / S51 (pps `clipCb`,
`isMulticol`) survive because neither the synthetic run nor `wave54-final` reaches them.

### S6 — minor — the ported pps census writes `--json` anywhere, the run dir included

Its header says `--json` "is checked writable before the walk"; that is the only check. `--json
<run>/sections/s/manifest.json` exits 0 and replaces the manifest. `lanekit.mjs` exports `isInsideDir` but keeps
`checkJsonTarget` private, so a census written on the kit cannot reuse the guard (and would inherit S1 if it could).
The frozen original did the same; CONTRACT §2 "never inside a run dir" is about shared tools, hence minor.

### S7 — minor — `docComponents` reads a string as components

`{"components":"abc"}` is listed as `components=3` (the characters) and a document that is the number `7` as
`components=0`, exit 0. A census on the kit would walk three "components" with no id. The frozen cbb census crashed
on such a document; the Python half refuses it (exit 2, `TypeError`). Not in any local run (0 documents with
non-array components).

## Checked and not a finding

- `tree()` / `ancestors()` / `.htm` lookup / dot-file differences from the frozen copies: declared in FOLLOW-UPS.
- Python `1e-07` / `1.0` vs JS `1e-7` / `1`: declared; no such value in the three local runs (parity is byte-equal).
- `--json` on an existing read-only file: the read-out is printed, then one line, exit 2, file untouched.
- The cbb port takes `--exp` only (no `--wave`) and re-reads the plan itself instead of `loadPlan` /
  `revertedDecisions` (the kit does not re-export them): a fixture, every wrong shape still ends in exit 2.
- Portability by reading: no shell, no git, no BSD flag, no child `node --test`, no `RegExp` from input in the kit
  (the ports' patterns are literals); the letter-case refusal test accepts both outcomes, so it holds on a
  case-sensitive volume.

## Repro script (bash)

```bash
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
T=$(mktemp -d); mkdir -p $T/runs/synth-open/sections/s/per-test-ir $T/side
printf '{"components":[{"id":"a"}]}' > $T/runs/synth-open/sections/s/per-test-ir/wpt__s__a.json
printf '{"wpt":{"results":{"css/s/a.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.5,"wptPass":true}}}}}}}' > $T/runs/synth-open/sections/s/manifest.json
cp $T/runs/synth-open/sections/s/manifest.json $T/manifest.orig
echo "## S1a: --json is a symlink to the run's manifest"
ln -s $T/runs/synth-open/sections/s/manifest.json $T/side/link.json
node $W/tools/titan/lanekit.mjs cells synth-open --runs-root $T/runs --json $T/side/link.json >/dev/null; echo "rc=$?"
cmp $T/manifest.orig $T/runs/synth-open/sections/s/manifest.json || echo "RUN MANIFEST OVERWRITTEN"
cp $T/manifest.orig $T/runs/synth-open/sections/s/manifest.json
echo "## S1b: --json is a dangling symlink into the run dir"
ln -s $T/runs/synth-open/sections/s/new.json $T/side/dangling.json
node $W/tools/titan/lanekit.mjs docs synth-open --runs-root $T/runs --json $T/side/dangling.json >/dev/null; echo "rc=$?"; ls $T/runs/synth-open/sections/s
echo "## S2a: lanekit.main.run, reader closes the pipe early"
cat > $T/big.py <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from lanekit.main import run
def main():
    for i in range(20000):
        print('line %d of a census read-out that is longer than one pipe buffer' % i)
    return 0
sys.exit(run(main))
PY
( set -o pipefail; PYTHONDONTWRITEBYTECODE=1 python3 -B $T/big.py $W/tools/titan 2>$T/py.err | head -1 >/dev/null ); echo "rc=$? stderr lines=$(wc -l < $T/py.err)"; head -1 $T/py.err
echo "## S2b: ported JS census, reader closes the pipe early"
cp $W/tools/titan/fixtures/lanekit/ported/positioned-parent-slot.census.mjs.txt $T/pps.mjs
( set -o pipefail; TITAN_LANEKIT=$W/tools/titan/lanekit.mjs node $T/pps.mjs synth-open --runs-root $T/runs 2>$T/js.err | true ); echo "rc=$? stderr lines=$(wc -l < $T/js.err)"; sed -n 2p $T/js.err; sed -n 5p $T/js.err
echo "## S2c: same reader, the kit's own CLI (for contrast)"
( set -o pipefail; node $W/tools/titan/lanekit.mjs docs synth-open --runs-root $T/runs 2>$T/cli.err | true ); echo "rc=$? stderr lines=$(wc -l < $T/cli.err)"
echo "## S3: a wrong TITAN_LANEKIT / a missing geomlib"
TITAN_LANEKIT=/nonexistent/lanekit.mjs node $T/pps.mjs synth-open >/dev/null 2>$T/e1; echo "rc=$? stderr lines=$(wc -l < $T/e1)"
mkdir -p $T/kit && cp -R $W/tools/titan/lanekit $W/tools/titan/gate_common.py $T/kit/
TITAN_DIR=$T/kit PYTHONDONTWRITEBYTECODE=1 python3 -B $W/tools/titan/fixtures/lanekit/ported/counter-suffix-rows.census.py.txt synth-open --runs-root $T/runs >/dev/null 2>$T/e2; echo "rc=$? stderr lines=$(wc -l < $T/e2)"; tail -1 $T/e2
echo "## S4a: two manifest keys, one stem - frozen csr census (scratch mirror) vs port"
M=$T/mirror; mkdir -p $M/tools/titan/results/wave55-plan $M/tools/titan/runs/dup-open/sections/s/per-test-ir
cp $W/tools/titan/results/wave55-plan/counter-suffix-rows.census.py $M/tools/titan/results/wave55-plan/
printf '{"components":[{"id":"ul","meta":{"sourceTag":"ul"},"properties":[]},{"id":"li-1","slot":{"parent":"ul"},"meta":{"sourceTag":"li","markerText":"a. "},"properties":[{"type":"Direction","data":"RTL"}]}]}' > $M/tools/titan/runs/dup-open/sections/s/per-test-ir/wpt__s__dup.json
printf '{"wpt":{"results":{"css/s/dup.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.1,"wptPass":false}}}},"css/s/dup.htm":{"browserRef":{"diffs":{"web-ref":{"ssim":0.9,"wptPass":true}}}}}}}' > $M/tools/titan/runs/dup-open/sections/s/manifest.json
( cd $M && PYTHONDONTWRITEBYTECODE=1 python3 -B tools/titan/results/wave55-plan/counter-suffix-rows.census.py dup-open ) | grep -m1 'cells:'
PYTHONDONTWRITEBYTECODE=1 python3 -B $W/tools/titan/fixtures/lanekit/ported/counter-suffix-rows.census.py.txt dup-open --runs-root $M/tools/titan/runs | grep -m1 'cells:'
echo "## S4b: scoreExcluded [] / {} - score-gate loadRun vs lanekit.runs.cells"
mkdir -p $T/runs/par-open/sections/s
printf '{"wpt":{"results":{"css/s/a.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.5,"wptPass":true,"scoreExcluded":[]},"ios-ref":{"ssim":0.6,"wptPass":true,"scoreExcluded":{}}}}}}}}' > $T/runs/par-open/sections/s/manifest.json
node $W/tools/titan/lanekit.mjs cells par-open --runs-root $T/runs | head -1
PYTHONDONTWRITEBYTECODE=1 python3 -B -c "import sys; sys.path.insert(0, sys.argv[1]); from lanekit import runs; print(runs.cells(runs.run_dir('par-open', runs_root=sys.argv[2])))" $W/tools/titan $T/runs
echo "## S6: ported pps census --json inside the run dir"
TITAN_LANEKIT=$W/tools/titan/lanekit.mjs node $T/pps.mjs synth-open --runs-root $T/runs --json $T/runs/synth-open/sections/s/manifest.json >/dev/null; echo "rc=$?"
cmp $T/manifest.orig $T/runs/synth-open/sections/s/manifest.json || echo "RUN MANIFEST OVERWRITTEN BY THE PORT"
cp $T/manifest.orig $T/runs/synth-open/sections/s/manifest.json
echo "## S7: a document whose components is a string"
mkdir -p $T/runs/shape-open/sections/s/per-test-ir
printf '{"components":"abc"}' > $T/runs/shape-open/sections/s/per-test-ir/wpt__s__a.json
printf '7' > $T/runs/shape-open/sections/s/per-test-ir/wpt__s__b.json
node $W/tools/titan/lanekit.mjs docs shape-open --runs-root $T/runs; echo "rc=$?"
```

Output on this host (2026-12-18, node v22.21.0, `python3` = 3.9.6):

```
## S1a   rc=0   …manifest.json differ: char 2, line 1   RUN MANIFEST OVERWRITTEN
## S1b   rc=0   manifest.json  new.json  per-test-ir
## S2a   rc=120 stderr lines=17   Traceback (most recent call last):
## S2b   rc=1 stderr lines=25     throw er; // Unhandled 'error' event   Error: write EPIPE
## S2c   rc=0 stderr lines=0
## S3    rc=1 stderr lines=20  |  rc=1 stderr lines=6   ModuleNotFoundError: No module named 'geomlib'
## S4a   cells: web P 0.9   (frozen)   |   cells: web f 0.1   (port)
## S4b   lanekit cells over par-open: 0 scored cells in 0 documents  |  {'wpt__s__a': {'web': (0.5, True), 'ios': (0.6, True)}}
## S6    rc=0   RUN MANIFEST OVERWRITTEN BY THE PORT
## S7    s wpt__s__a css/s/a.html components=3   s wpt__s__b css/s/b.html components=0   rc=0
```

## S5 harness

Mirror = the builder's file list (`mutate.mjs.txt`): `tools/package.json`, `lanekit.mjs`, `lanekit.test.mjs`,
`lanekit/`, `score-gate.mjs`, `gate-common.mjs`, `gate-testkit.mjs`, `gate_common.py`, `geometry/geomlib`,
`fixtures/lanekit`, `results/wave54-plan/expectations.json`, the three frozen censuses and their four records, and
the repo's `fixtures/`, copied with `fs.cpSync` into `fs.mkdtempSync(os.tmpdir() + '/lk-skeptic-mut-')`. Per mutant:
assert the anchor occurs exactly once, replace it in the MIRROR file, run
`node --test --test-reporter=tap <mirror>/tools/titan/lanekit.test.mjs` with
`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`, list the `not ok` lines, write the original back.
The anchors and replacements are the "mutation" column of the table above, verbatim.
