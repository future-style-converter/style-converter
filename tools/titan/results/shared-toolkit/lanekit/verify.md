# Lane lanekit — verification of the skeptic round

Independent re-run, 2026-12-18 (node v22.21.0; python3.12 3.12.12 and /usr/bin/python3 3.9.6; macOS).
Nothing in the lane was edited. Every mutation ran on a `mktemp -d` mirror; the owned files' sha256 were
compared with the note's FILES table before and after (all 18 equal).

Result: S1-S7 are all fixed as the builder says. One new MAJOR problem was introduced by the S2 fix
(N1 below), plus six MINOR ones.

## 1. Findings S1-S7

| id | verdict | what I ran, and what it shows now |
|---|---|---|
| S1 | fixed | The reviewer's repro: both calls `rc=2`, `--json … is a symbolic link (it may point into a run)`; `cmp` of the run manifest is silent; `ls` of the section shows only `manifest.json per-test-ir` (no `new.json`). Not hidden: the check is an `lstat` before any read; mutants N01 (link accepted), N02 (stat for lstat) and S07 (`realpathSync` → `path.resolve`) are all KILLED in my own harness run. A relative `--json x.json` with cwd inside the run is refused too. |
| S2 | fixed | The reviewer's repro: Python `rc=2 stderr lines=1` (3.9.6 and 3.12.12), pps port `rc=0 stderr lines=0`, `lanekit.mjs docs` `rc=0`, 0 lines. Under bash, on wave54-final, wave55-open and wave55-final: pps, cbb, csr (both interpreters), `lanekit cells`, `lanekit docs \| head -1` — all `rc=0`, empty stderr. A csr read-out longer than the pipe buffer (72,770 B synthetic) into `\| true` and `\| head -1`: `rc=2`, one line. But see N1: the fix opened a different stdout hole. |
| S3 | fixed | The reviewer's repro: `rc=2 stderr lines=1` (`could not load the lane kit (TITAN_LANEKIT): Cannot find module …`) and `rc=2 stderr lines=1` (`… ModuleNotFoundError: No module named 'geomlib'`). No `__pycache__` left. Residual variant: N2. |
| S4 | fixed | The reviewer's repro: frozen and port both print `cells: web P 0.9`; `lanekit.mjs cells par-open` = `0 scored cells in 0 documents` and Python `cells()` = `{}`. Extra: Python `cells()` (keep first and last) equals `lanekit.mjs cells --json` on all three real runs (1373 stems, 4096 cells, EQUAL ×6); the real runs hold 41 string-valued `scoreExcluded` per run, 0 duplicated stems, 0 non-`.html` keys. FOLLOW-UPS now lists the frozen digit-suffix difference. |
| S5 | fixed | Ran the builder's harness myself on a fresh mirror (local inputs set, baseline 52 pass / 0 skipped): 75 of 75 KILLED, `# 52 tests, 0 unproven`. The 12 reviewer mutants (anchors compared with the reviewer's text) are each KILLED: S03 S30 S02 S01 S07 S06 S16 S08 S10 S33 S38 S53. 13 of 15 further mutants of my own are KILLED (N4 lists the two survivors). |
| S6 | fixed | The reviewer's repro: `rc=2`, `--json … is inside the run dir`, manifest unchanged. `checkJsonTarget` is exported and the pps port calls it (mutant N09 KILLED). |
| S7 | fixed | The reviewer's repro: `rc=2`, one line naming `s/per-test-ir/wpt__s__a.json` (`"components" must be an array …`); with that file removed, the `7` document is refused the same way. `docs` still reads 1435 documents on wave54-final. |

## 2. Tests

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/lanekit.test.mjs
  # tests 52   # pass 52   # fail 0   # skipped 0
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/lanekit.test.mjs
  # tests 52   # pass 17   # fail 0   # skipped 35
```
`# tests` equal (52). Also: no runs + python3 present: 52 / pass 49 / skipped 3; local inputs with
`TITAN_PYTHON=/usr/bin/python3` (3.9.6): 52 / pass 52; from cwd `/private/tmp`: 52 / pass 52.

## 3. Goldens (bytes, `cmp`)

| row | result |
|---|---|
| 1 cbb port, wave54-final | IDENTICAL, 3561 B, rc 0, empty stderr |
| 2 pps port stdout | IDENTICAL, 40412 B |
| 3 pps port `--json` | IDENTICAL, 125498 B |
| 4 csr port (3.12.12 and 3.9.6) | IDENTICAL, 15703 B, both |
| 5-8 differentials | the suite tests of that name pass in both environments that have what they need (rows 7-8 need python3) |
| 9 frozen csr (scratch mirror) vs port | byte-equal on wave54-final (15703 B), wave55-open (15702 B), wave55-final (15704 B) |

Extra, not a row: the frozen cbb and pps censuses run from a scratch mirror against their ports on all three
local runs — stdout (and pps `--json`) byte-equal, 9 of 9.

## 4. Tree state

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty (0 lines, whole
  `tools/titan`). `git check-ignore` on lane files: none ignored. No `__pycache__`, no symlink under the lane paths.
- `git status --short -- 'tools/titan/results/wave5*'` and `git diff --stat HEAD` on the same: empty. No
  `wave56-*` folder in W. The three frozen census blobs equal the ids the note cites.
- Wave-literal grep and the test-file literal-run grep: empty.

## 5. New findings

**N1 — MAJOR.** `lanekit.main.run` (the kit's "one catch-all") ends in a traceback when stdout fails in any
way other than a closed pipe. With stdout closed (`>&-`) it is exit 1 — the verdict code — and that case is a
regression of the S2 fix: `geomlib.cli.run` alone exits 0 there.
```
W=<this worktree>; T=$(mktemp -d); mkdir -p $T/runs/synth-open/sections/s/per-test-ir
printf '{"components":[{"id":"a"}]}' > $T/runs/synth-open/sections/s/per-test-ir/wpt__s__a.json
C=$W/tools/titan/fixtures/lanekit/ported/counter-suffix-rows.census.py.txt
PYTHONDONTWRITEBYTECODE=1 python3 -B $C synth-open --runs-root $T/runs 2>$T/e1 >&-;        echo "rc=$? lines=$(wc -l < $T/e1)"
PYTHONDONTWRITEBYTECODE=1 python3 -B $C synth-open --runs-root $T/runs 2>$T/e2 1</dev/null; echo "rc=$? lines=$(wc -l < $T/e2)"
```
Measured: `>&-` → `rc=1`, 19 stderr lines (24 under 3.12), last line `AttributeError: 'NoneType' object has no
attribute 'flush'`; `1</dev/null` (fd 1 not writable, EBADF — the same `OSError` path as a full disk) →
`rc=120`, 21 lines (25 under 3.12), `OSError: [Errno 9] Bad file descriptor`. Cause: `_flush_quietly()` assumes
`sys.stdout` exists and catches only `BrokenPipeError`; the error reaches geomlib's handler, whose own
`sys.stdout.flush()` (cli.py:30) raises again outside every `except`. The JS side does this right: the pps port
and `lanekit.mjs docs` with `1</dev/null` are `rc=2`, one line. No test covers a non-pipe stdout error in Python.

**N2 — MINOR.** A `TITAN_LANEKIT` that names a module which loads but is not the kit is exit 1 with a stack.
`TITAN_LANEKIT=$W/tools/titan/gate-common.mjs node <copy>/pps.mjs synth-open` → `rc=1`, 8 stderr lines,
`TypeError: lk.guardStdout is not a function` (same for the cbb port, and with `score-gate.mjs`).
`lk.guardStdout()` sits at top level, after the guarded load step and outside `runMain`.

**N3 — MINOR** (not introduced by the round). `checkJsonTarget` guards only the run being read. `node
tools/titan/lanekit.mjs docs synth-open --runs-root $R --json $R/other-open/sections/s/manifest.json` → `rc=0`
and the other run's manifest is overwritten. The code comment says "a tool never writes into a run".

**N4 — MINOR.** Two branches of the round's code are not pinned (my mutants X03 and X06 survive all 52 tests):
`guardStdout` `process.exit(process.exitCode ?? 0)` → `process.exit(0)` (every JS closed-pipe test ends with
code 0, so "ends with ITS code" is pinned for Python only), and the `lstat` rethrow in `checkJsonTarget`
(`if (e.code !== 'ENOENT') throw e` → swallow).

**N5 — MINOR.** `lanekit.test.mjs` never removes its `os.tmpdir()` root. `ls -d $TMPDIR/lanekit-test-* | wc -l`
showed 309 directories, 525 MB, on this host part-way through my session (the builder's mutation rounds plus
my own first runs; about 2 MB per suite run). `gate-common.test.mjs` removes its own on exit. I removed the 79
my own runs left; 282 older ones remain.

**N6 — MINOR.** The proof line "csr port | true on wave54-final: rc=0" is host-dependent. It holds here because
the 15,703-B read-out fits the 16,384-B pipe block size Python buffers with on macOS. `PYTHONUNBUFFERED=1
python3 -B <csr port> wave54-final | true` → `rc=2`, one line; a Linux pipe (4096-B block size) would give the
same. Both outcomes obey the exit-code rule and the suite's own closed-stdout case prints 1,644 B, so no test
is affected — only the record line.

**N7 — MINOR.** A per-test IR file that is not JSON at all is refused without its name: `REFUSED — could not
finish: SyntaxError: Unexpected end of JSON input` (`lanekit.mjs docs`, the pps port; `JSONDecodeError` in the
csr port). Exit 2, one line — but the note's "one line naming the file" holds for shape errors only.
