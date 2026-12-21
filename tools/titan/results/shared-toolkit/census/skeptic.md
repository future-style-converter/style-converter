# Lane census — skeptic findings

Reviewed 2026-12-18, node v22.21.0, macOS. Everything below was run; nothing is
taken from the lane note. Owned-file digests matched the note's `FILES` table
before and after. All scratch was under `mktemp -d`; mutations were applied to a
mirror copy only.

Shorthand used in the commands:

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
```

Commands run from `W` unless a `cd` is shown.

## What held

- Tests: `# tests 30` (19 + 11) both ways. With local inputs 30 pass, 0 skipped;
  with `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`
  27 pass, 3 skipped (cell-census 16, 17; doc-audit 10), 0 fail. No Python in
  the lane.
- G1, G2 (red-square records of wave54-final and wave55-final): re-run, `cmp`
  identical, stderr empty.
- G5 (frame-ink, frozen wave-52 copy from a scratch mirror vs shared, on
  wave55-final): stdout and `--json` identical, both exit 1; stdout sha
  `6c35c66b…`, json sha `62b7674e…`, as the note says.
- G7 (doc-audit projection, 141 rows): `cmp` identical. The frozen auditor
  from the mirror and the shared tool also give byte-equal FULL stdout on the
  local runs (three runs absent).
- G3, G4, G8, G9 re-run by hand outside the test file: identical.
- The vendored table equals the frozen `ROWS` literal (dumped from a scratch
  copy of the frozen script: 187 rows, JSON-equal).
- Second inputs the builder did not run, frozen vs shared, all byte-equal
  (stdout + `--json` + exit code):
  - frame-ink: wave54-final vs rev `…-htmlpins`; wave55-open vs rev `…-imgpad`
    (1328 compared, 2768 skipped);
  - red-square: wave55-open whole run; wave55-open `--section css-text`;
    wave54-final `--section css-flexbox`; wave55-final `--section css-lists`.
- Forward use: `grep -nE 'wave[0-9]{2}'` hits comment lines only; no run id,
  refs sha, lane id or script-relative path in the tool code.
- CLI: symlink + no arguments → exit 2 with usage (both tools); flag without
  value, flag twice, empty value, `--json=x`, unknown flag, unknown run (message
  lists the roots searched), `--exp` / `--wave` / `--no-plan`, run = a file,
  run = a dir without `sections/`, missing tree root: all exit 2, no stdout.
- Unreadable / directory / empty / undecodable manifest or capture, `sections`
  a file, every malformed cells table: exit 2, one line.
- Write discipline from a copy of the tools: three runs changed nothing in the
  copy or the inputs; refusals and mid-run failures left no `--json` file and
  left a pre-existing target untouched.
- `git status --short --ignored -- tools/titan`: no `!!` line. No symlink under
  `fixtures/census`. No `runs/wave<digits>-` on a test code line.
  `git status --short -- 'tools/titan/results/wave5*'`: empty, before and after.
- Mutations: 11 of the builder's replayed on a mirror; 10 killed on the CI
  tier, #17 (`ensureAlpha`) killed only with local runs, as the note states.
  25 of my own: 21 killed.
- Non-ASCII, space, `+[]$` and `|` in test names: all three modes handle them
  (the frozen frame-ink copy crashes on `|`; the shared one does not).

## Findings

### S1 — blocking — frame-ink exits 0 having compared nothing

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP \
  node tools/titan/cell-census.mjs frame-ink wave55-final \
  --refs tools/wpt/refs/9b5435e55e0b54a6cd09c1c563861eb3c999cef1; echo "exit $?"
```

`--refs` is one level too high (the refs SHA dir instead of a rev dir), an easy
slip now that the argument is a path and not a rev name.

- Expected: a refusal (exit 2), or at least a non-zero exit. With the right rev
  dir this run exits 1 (1 overrun-left, 4096 compared).
- Actual: `scored cells compared 0 (skipped: no file / width mismatch 4096)`,
  every class 0, **exit 0, stderr empty**. Exit 0 is documented as "no side
  overrun is left".

Same shape with a partly matching rev: wave55-open vs rev `…-imgpad` skips
2768 of 4096 cells with no stderr line. Also exit 0 with `compared 0` for a
run with no scored cell.

### S2 — major — red-square prints an all-zero record with exit 0 when no ref is readable

```
T=$(mktemp -d); mkdir -p $T/tools/wpt/refs
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs node tools/titan/cell-census.mjs \
  red-square wave55-final --tree-root $T; echo "exit $?"
```

- Expected: exit 2. The header says the tool "refuses where the old copies
  printed zeros"; the committed record for this run is `PASSING red 150 …
  FAILING red 58`.
- Actual: stdout `scored cells 4096 | PASSING red 0 … | FAILING red 0 …`,
  **exit 0**; one stderr line `4096 scored cell(s) had no readable capture or
  ref (never flagged)`. The refusal only checks that `tools/wpt/refs` is a
  directory. A caller that redirects stdout to a record gets a wrong record.

Related, exit 0 with zeros and no stderr line at all: a run whose `sections/`
is empty; `--section <sec>` for a section without a manifest.

### S3 — major — a reader that closes the pipe early gives exit 1 and a bare stack

```
bash -c 'TITAN_RUNS_ROOT='$CAMP'/tools/titan/runs TITAN_TREE_ROOT='$CAMP' \
  node tools/titan/cell-census.mjs red-square wave55-final --section css-lists \
  | (exec <&-; sleep 6); echo "exit ${PIPESTATUS[0]}"'
bash -c 'TITAN_RUNS_ROOT='$CAMP'/tools/titan/runs \
  node tools/titan/doc-audit.mjs cells --cells tools/titan/fixtures/census/wave55.brief-cells.json \
  | (exec <&-; sleep 3); echo "exit ${PIPESTATUS[0]}"'
```

- Expected: exit 2 with one line (or the tool's real code).
- Actual: `Error: write EPIPE`, 24-line (red-square, frame-ink) and 26-line
  (doc-audit) node stack, **exit 1**. Red-square's real code here is 0 and
  doc-audit's is 2; exit 1 is frame-ink's tripwire and doc-audit's FAIL code.
  The `cli()` catch-all does not cover the stdout `error` event. A stdout that
  cannot be written (`1< file`) does the same.

### S4 — major — `--json` is not checked against the inputs, and may sit inside the run dir

```
T=$(mktemp -d); mkdir -p $T/run/sections/css-a $T/tree/tools/wpt/refs
echo '{"wpt":{"results":{"css/css-a/t.html":{"browserRef":{"diffs":{"web-ref":{"ssim":1,"wptPass":true}}}}}}}' \
  > $T/run/sections/css-a/manifest.json
node tools/titan/cell-census.mjs red-square $T/run --tree-root $T/tree \
  --json $T/run/sections/css-a/manifest.json; echo "exit $?"
head -c 40 $T/run/sections/css-a/manifest.json
```

- Expected: exit 2 (CONTRACT §2: "never inside a run dir").
- Actual: exit 0; the manifest is replaced by the census JSON
  (`{ "runDir": …`). Also reproduced on a synthetic run with pictures: a
  capture PNG and a frozen ref PNG as `--json` (frame-ink), a hard link to the
  manifest, the manifest path in another letter case, and a new file inside
  the run dir — all written, exit 0 / 1. After the manifest is overwritten the
  next red-square on that run prints `scored cells 1 … red 0` with exit 0
  (see S5).

### S5 — major — a wrong-shaped or missing manifest is read as "no cells", and a verdict is issued

```
T=$(mktemp -d); mkdir -p $T/runs/r/sections/css-a
echo '{"wpt":{"results":{"css/css-a/t.html":{"browserRef":{"diffs":{"web-ref":{"ssim":1,"wptPass":true}}}}}}}' \
  > $T/runs/r/sections/css-a/manifest.json
echo '{"rows":[["b",1,"r","css-a/t","web","unscored"]]}' > $T/t.json
node tools/titan/doc-audit.mjs cells --cells $T/t.json --runs-root $T/runs; echo "exit $?"
echo '[]' > $T/runs/r/sections/css-a/manifest.json
node tools/titan/doc-audit.mjs cells --cells $T/t.json --runs-root $T/runs; echo "exit $?"
```

- Expected for the second run: exit 2 (the manifest is not a manifest).
- Actual: first run `FAIL … run "P 1"`, exit 1 (right). Second run
  `OK … brief "unscored" · run "unscored"`, **exit 0**. Same for `7`, `"s"`,
  `{}`, `{"wpt":null}`, `{"wpt":{"results":[]}}`, `browserRef: null`,
  `diffs: []`, and for a deleted manifest. Rows that expect a score turn into
  `FAIL … run "unscored"` with exit 1. On the same inputs red-square drops the
  section's cells (4 scored → 1, 2 red → 0) with exit 0 and no stderr line,
  and frame-ink compares fewer cells silently. Only `null` at the top level
  and a `null` result are caught (exit 2). The loaders (`loadRun`,
  `censusRun`) are not this lane's, but neither tool checks what they return.

### S6 — major — doc-audit needs `pngjs` to start; without it: exit 1 and a stack

```
T=$(mktemp -d); mkdir -p $T/tools/titan/results/wave55-plan
cp tools/titan/{doc-audit,cell-census,gate-common,score-gate,red-square-census,cell-rows,safe-name}.mjs $T/tools/titan/
node $T/tools/titan/doc-audit.mjs; echo "exit $?"
cp tools/titan/results/wave55-plan/briefs-audit.cells.mjs $T/tools/titan/results/wave55-plan/
node $T/tools/titan/results/wave55-plan/briefs-audit.cells.mjs | tail -1; echo "frozen exit $?"
```

- Expected: exit 2 with the usage line. doc-audit reads only manifests.
- Actual: `ERR_MODULE_NOT_FOUND: Cannot find package 'pngjs'`, 17-line stack,
  **exit 1** (its "a row FAILed" code), with any arguments. Cause:
  `doc-audit.mjs` imports `checkArgv` from `cell-census.mjs`, which statically
  imports `red-square-census.mjs` → `pngjs`. The frozen wave-55 auditor runs in
  the same tree (it imports only `score-gate.mjs`). A worktree without
  `npm ci` is the real case. A missing `cell-rows.mjs` gives the same exit 1 +
  stack for cell-census; a missing `sharp` is handled (exit 2, one line).

### S7 — minor — three behaviours no CI test pins

Mutants applied to a mirror copy; all tests still pass:

- `c.capRedPct === null || c.refRedPct === null` → `c.capRedPct === null`
  (the unread note for a missing REF — the thin-tree case the note exists
  for). Survives with and without local runs.
- `resolveTreeRoot({ …, env, ownRoot })` → `env: {}` (`$TITAN_TREE_ROOT`
  ignored). Survives with and without local runs: every test passes
  `--tree-root`, though the note's golden commands rely on the env var.
- `sharp(file).ensureAlpha().raw()` → `sharp(file).raw()`: survives on the CI
  tier (the note says so); only the local-run differential kills it. An RGB
  synthetic PNG would pin it on CI.

Also surviving and harmless: the `+ 1e-12` in `judge`; `--no-plan` removed
from `PLAN_FLAGS` (still exit 2 as an unknown flag).

### S8 — minor — the doc-audit differential depends on the tree's own `tools/titan/runs`

In a mirror copy of the lane, with `tools/titan/runs/wave54-open/sections/`
created in the mirror:

```
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/doc-audit.test.mjs
```

- Expected: test 9 (CI differential) is independent of the machine's runs.
- Actual: `not ok 9 - differential: frozen wave-55 cells auditor …`. The
  "one run absent" half removes `wave54-open` from the scratch runs root, and
  the shared CLI then finds it under the tree's own root. Not reachable today
  (that run is pruned from the campaign tree); it turns red if the run comes
  back.

## Not findings

- An explicit `--runs-root` that lacks the run falls through to the tree's
  own root and `$TITAN_RUNS_ROOT`: that is `resolveRun`'s contract order.
- `G6`, `G10` NOT REPRODUCIBLE: the runs and tree state are indeed absent.
- All 4096 scored cells of wave55-final are `.html`, so the frozen
  `css/<test>.html` key in doc-audit loses nothing on the corpus of record.
