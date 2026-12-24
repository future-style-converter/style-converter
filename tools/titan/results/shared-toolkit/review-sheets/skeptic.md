# Skeptic findings — lane `review-sheets`

Reviewed 2026-12-18 on `tooling/shared-gate-toolkit` (HEAD 919db670), node
v22.21.0, sharp 0.35.6. Everything below was run; nothing is taken from the
lane note. Owned-file digests at review time equal the note's
(`review-sheets.mjs` fe7e6b10…, `-lib.mjs` d8722390…, `.test.mjs` 3a2e3f78…,
`goldens.json` 1a22a159…, fixtures `README.md` c5167d8f…) and were re-checked
after the mutation runs. No lane file and no tracked file was edited; all
mutations ran on a copy.

Shell variables used in every command:

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
```

## Verdict

No blocking finding. Every proof row in the note reproduces, both test runs
are green with an equal `# tests`, and the frozen copy and the shared tool
agree byte for byte on inputs the builder did not use. One major finding
(S1) and seven minor ones.

## What holds (reproduced)

- **Tests.** With local inputs: `# tests 16`, pass 16, fail 0, skipped 0.
  With `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`:
  `# tests 16`, pass 14, fail 0, skipped 2 (tests 12 and 13).
- **CI simulation.** `git archive HEAD tools/titan package.json tools/package.json`
  into a scratch dir, plus the lane's five files and `gate-common.mjs` /
  `gate-testkit.mjs`, no `tools/titan/runs`, no `tools/wpt`: 16 tests, 14
  pass, 2 skip, 0 fail. All 26 files `goldens.json` names are tracked; the
  18 pins (sha256, bytes, header run ids) match disk; no record has a
  MISSING suffix.
- **G1–G3.** Re-run from a scratch cwd: the three index files `cmp`-equal to
  the records, stdout equal to `final55-analysis.out.txt:37-39`, 4 PNGs with
  equal dimensions. 3 of 4 PNGs are byte-equal; `movers-01.png` differs in
  197 pixels, all inside the row-1 ref tile (the ref file's mtime is
  2026-12-12 15:01), as the note says.
- **G4.** The frozen copy (blob 7f34e4a7, verified with `git hash-object`)
  run from a scratch mirror with the record argv: stdout and all 7 output
  files byte-equal to the shared tool's.
- **G5/G6.** All 18 committed index records reproduced through the real CLI
  (not the test's in-process path) with a synthetic PNG at every input:
  18 of 18 `IDENTICAL`, PNG counts equal.
- **Second input (not in the note).** Frozen mirror vs shared CLI, every
  output byte compared with `diff -rq`:
  - 144 cells drawn from four sections × three platforms,
    `wave54-final → wave55-final`, 5 rows per sheet: identical (32 files);
  - a fresh `score-gate.mjs wave54-final wave55-final --movers 0.005` JSON
    (scored in the mirror), lists `movers` and `gained` (1 row per sheet):
    identical;
  - `wave55-final → wave56-open` (a partial run: one section has no
    manifest, 34 MISSING lines) and `wave56-open → wave54-final`: identical,
    so the fallback to prevRun's manifest and the MISSING text match;
  - `wave35-webmap → wave55-final`: identical; an empty list: identical;
  - eight synthetic test names with non-ASCII and regex-special characters,
    spaces, `.htm`, `.html.html`, `.HTML`, a duplicate cell and a cell
    captured on one side only: identical.
  - `wave55-final → wave35-webmap` differs in one PNG. Explained by the
    note's deviation: the shared tool takes the ref from curRun's manifest
    (`…-htmlpins`), the frozen copy from its hard-coded revision. With
    `--refs <the hard-coded dir>` the output is byte-identical again.
- **Env only.** The 144-cell input with no flags, only `TITAN_RUNS_ROOT` and
  `TITAN_TREE_ROOT`: identical to the frozen output. Runs given as absolute
  paths: same PNG bytes, the index echoes the paths as typed.
- **Forward use.** `grep -nE 'wave[0-9]{2}'` on the two tool files: two hits,
  both comment lines. No run id, lane id, refs revision or path derived from
  the script's location in the code. The test file has no code line that
  spells `runs/wave<N>-` or `'runs', 'wave<N>-`.
- **CLI refusals** through a symlink in `$TMPDIR`: no arguments, each of the
  three value flags without a value, an unknown run (the message lists both
  roots searched), `--exp`, `--wave`, `--exp` with `--wave`, `--no-plan`,
  `--json`, `--help`, `--refs=x`, an unknown list, a missing score file — all
  exit 2 with the usage line, and nothing is written.
- **Write discipline.** Run from a copy with private copies of two run
  sections: the only new files are the four PNGs and the index under the
  typed outDir; the copy's script dir and run dirs are unchanged by sha256;
  nothing newer under `$CAMP` refs or runs; `git status --short` in `W`
  unchanged; `git status --short -- 'tools/titan/results/wave5*'` empty.
- **Never-reaches-CI check.** No `!!` line under `tools/titan`; no symlink
  under `fixtures/review-sheets`; `git check-ignore` matches none of the
  lane's files.
- **Mutations the note claims** (re-run on a copy, local inputs set):
  M3 → 3, 5, 11; M9 → 6, 9, 10; M10 → 7; M12 → 8; M15 → 11; M19 → 5. All as
  stated.
- **Portability by reading.** JS only: no shell, no BSD flag, no git call, no
  `node --test` child, no regex in either tool file, no `fs.existsSync(null)`
  (deprecated at runtime in node 24) on any path.

## Findings

### S1 (major) — a tree root or refs dir that does not exist is accepted; exit 0 with every ref MISSING

```
cd "$(mktemp -d)" && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT \
  node $W/tools/titan/review-sheets.mjs \
  $W/tools/titan/results/wave55-gate/score-final.movers0005.json gained \
  wave55-open wave55-final o --runs-root $CAMP/tools/titan/runs \
  --tree-root /nonexistent/tree; echo "exit $?"; cat o/gained-index.txt
```

Output: `2 cells → 1 sheet(s) in o`, `exit 0`, and both rows end in
`MISSING tools/wpt/refs/9b5435e5…/filter-effects/….png`. The same happens
with `TITAN_TREE_ROOT=/nonexistent/tree`, with `--refs /nonexistent`, and
with no tree root at all in a tree that has no `tools/wpt/refs` (which is
`W` itself: drop the `--tree-root` pair from the command).

Expected: exit 2. CONTRACT §2 gives exit 2 for "missing input", and the tool
already refuses a run that resolves nowhere for exactly this reason ("the
frozen copy drew a sheet of grey tiles"). A whole column of grey ref tiles
is the same failure one level up. The note's follow-up on MISSING exit codes
covers an absent capture file, not a root that is not there. The readout
lane will call this tool in worktrees like `W` and can only see exit 0.

### S2 (minor) — a relative `--refs` resolves against the tree root, not the cwd, and the MISSING line then names a file that exists

```
T=$(mktemp -d); cd $T; mkdir -p r/p/sections r/c/sections myrefs/css-a
cp $W/tools/titan/results/wave55-gate/final/sheets-gained/gained-01.png myrefs/css-a/t.png
echo '{"gained":[{"test":"css/css-a/t.html","platform":"web","prev":0.1,"cur":0.2}]}' > s.json
env -u TITAN_RUNS_ROOT TITAN_TREE_ROOT=$CAMP node $W/tools/titan/review-sheets.mjs \
  s.json gained p c o --runs-root r --refs myrefs; echo "exit $?"
cat o/gained-index.txt; ls myrefs/css-a/t.png
```

Output: exit 0, the index says `MISSING myrefs/css-a/t.png`, and `ls` shows
that exact path. Every other relative argument (score, outDir,
`--runs-root`, `--tree-root`, a run path) is relative to the cwd. The header
comment documents the rule, so this is a design choice, but the printed
path contradicts the disk. With `--refs "$T/myrefs"` the ref is found.

### S3 (minor) — a list whose entries are not cells exits 0 with rows of `undefined`

Same scratch dir as S2:

```
echo '{"missingSections":["css-a","css-b"],"odd":[{"test":"css/css-a/t.html","platform":"desktop"}]}' > s3.json
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node $W/tools/titan/review-sheets.mjs \
  s3.json missingSections p c o3 --runs-root r; echo "exit $?"; cat o3/missingSections-index.txt
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node $W/tools/titan/review-sheets.mjs \
  s3.json odd p c o3b --runs-root r --refs "$T/myrefs"; echo "exit $?"; cat o3b/odd-index.txt
```

Output: exit 0 both times. The first index reads
`missingSections-01 row 1: undefined [undefined] — → — MISSING … /sections/undefined/undefined/wpt__undefined__.png`;
the second has `…/sections/css-a/undefined/wpt__css-a__t.png`.
`missingSections` is a real array key of every score-gate JSON (strings),
and the usage says `<list>` is "a key that holds an array". The frozen copy
crashed on both inputs (`test.split` of undefined, `path.join` of
undefined). Expected: exit 2 naming the first entry that is not a
`{test, platform}` cell with a known platform.

### S4 (minor) — malformed input gives a stack trace and exit 1, sometimes after writing

Same scratch dir:

```
echo null > null.json
echo '{"nul":[null],"notest":[{"platform":"web"}],"oneseg":[{"test":"solo.html","platform":"web"}]}' > s4.json
node $W/tools/titan/review-sheets.mjs null.json gained p c o4 --runs-root r; echo "exit $?"
node $W/tools/titan/review-sheets.mjs s4.json nul p c o4 --runs-root r; echo "exit $?"
node $W/tools/titan/review-sheets.mjs s4.json notest p c o4 --runs-root r; echo "exit $?"
node $W/tools/titan/review-sheets.mjs s4.json oneseg p c o4 --runs-root r; echo "exit $?"
echo hi > afile; node $W/tools/titan/review-sheets.mjs s.json gained p c afile --runs-root r; echo "exit $?"
```

Each prints a `TypeError` / `EEXIST` stack and exits 1. The three cell cases
leave an empty `o4/` behind. A zero-byte or corrupt capture PNG does the
same from inside `render` ("Input file contains unsupported image format",
no file named), leaving the sheets written so far and no index. The frozen
copy crashes on the same inputs, so nothing regressed; exit 1 is not a
silent pass. Expected: a `UsageError` (exit 2) from `prepare` for a score
that is not an object and for a cell without a usable `test`, and the
offending file named for an undecodable picture.

### S5 (minor) — the "curRun's manifest first, else prevRun's" rule is not pinned by any test

Mutation on a copy (`review-sheets.mjs:128`):
`for (const r of [job.cur, job.prev])` → `for (const r of [job.prev, job.cur])`.
Result: 16 of 16 pass. Every synthetic tree gives both runs the same
`browserRef.path`, and the real wave-55 runs share one refs revision. The
rule decides which picture is shown on real data: `wave55-final →
wave35-webmap` (above) differs from the frozen copy in the ref tile because
of it. Three smaller survivors, also 16 of 16: `--tree-root` taken as given
instead of resolved against `cwd`; the run-as-path check against the
process cwd instead of `cwd`; and the `dir ? … : null` guard for an unknown
platform removed. Expected: one case in test 5 where the two manifests name
different ref files and the sheet shows curRun's.

### S6 (minor) — an empty run argument is accepted when the cwd is a run dir

Same scratch dir as S2:

```
cd $T/r/p && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node $W/tools/titan/review-sheets.mjs \
  $T/s.json gained "" c $T/o6 --runs-root $T/r --refs $T/myrefs; echo "exit $?"; head -1 $T/o6/gained-index.txt
```

Output: exit 0 and `columns: re-frozen ref |  | c`. `prepare()` tests
`<cwd>/<arg>/sections` itself before calling `resolveRun`, and
`path.resolve(cwd, '')` is the cwd. `resolveRun('')` refuses an empty value
on purpose (gate-common.mjs:66-68), and from any other cwd the tool does
exit 2. An unset shell variable is the realistic source of an empty run.

### S7 (minor) — two MISSING texts name something the tool did not look at

- A run named by id prints its missing capture as
  `tools/titan/runs/<id>/sections/…` even when the run was found under
  `--runs-root` or `$TITAN_RUNS_ROOT` and this tree has no
  `tools/titan/runs` at all. Seen in the S2 output:
  `MISSING tools/titan/runs/p/sections/css-a/screenshots/wpt__css-a__t.png`
  while the run is `$T/r/p`. The note documents it as the frozen copy's
  display; no committed record has a MISSING suffix, so only the
  differential needs it. CONTRACT §2 asks for paths as typed.
- A manifest that is not valid JSON is treated as absent, and the row reads
  `MISSING ref (no browserRef.path for this test in the c or p manifest)`:

  ```
  mkdir -p $T/r/c/sections/css-a && echo '{broken' > $T/r/c/sections/css-a/manifest.json
  cd $T && node $W/tools/titan/review-sheets.mjs s.json gained p c o7 --runs-root r; cat o7/gained-index.txt
  ```

### S8 (minor) — each test run leaves about 8.8 MB in `os.tmpdir()`

```
ls -d ${TMPDIR}review-sheets-* | wc -l; du -shc ${TMPDIR}review-sheets-* | tail -1
```

On this host: 66 directories, 488 MB, from this lane's runs today. The test
file makes `review-sheets-XXXXXX` with `mkdtempSync` and never removes it.
`score-gate.test.mjs` does not clean up either, but its trees are a few
kilobytes; these hold PNG sheets. The mutation protocol runs the file about
twenty times per pass.

## Checks that found nothing

- A cell in neither run's manifest shows no ref where the frozen copy found
  one in its hard-coded dir. This is the note's stated deviation, and
  score-gate lists only cells that are in at least one manifest.
- `rowsPerSheet 9999` on 144 cells: one 924×67110 sheet, exit 0.
- `constructor` and `__proto__` as list names: exit 2.
- A score path that is a directory, a run path without `sections/`: exit 2.
