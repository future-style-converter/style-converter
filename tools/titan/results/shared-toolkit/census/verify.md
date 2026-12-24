# Lane census — closing verification

Run 2026-12-18, node v22.21.0, macOS. Everything below was executed; nothing
is taken from the lane note. No lane file was edited: the eight owned-file
digests equal the note's `FILES` table before and after. Scratch lived under
`mktemp -d`; mutations were applied to a mirror copy only (mirror files
compared equal to `W` afterwards).

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
```

## 1. Findings of the skeptic round

| id | verdict | what was run, and what it showed |
|---|---|---|
| S1 | fixed | The repro (`frame-ink wave55-final --refs tools/wpt/refs/9b5435e5…`, one level too high) now gives exit 2, stdout empty, `REFUSED — frame-ink compared 0 of 4096 scored cell(s) (no capture 0 / no ref 4096 / width mismatch 0)`. Partial rev (wave55-open vs `…-imgpad`): stdout unchanged, plus one stderr line `2768 of 4096 scored cell(s) not compared`. A run with no scored cell and an empty `sections/`: exit 2. Mutant "0-compared not refused" fails test 20. |
| S2 | fixed | The repro (tree root with an empty `tools/wpt/refs`) now gives exit 2, stdout empty, `4096 of 4096 scored cell(s) have no readable ref`. One ref missing out of three: exit 2. Empty `sections/`, `--section` without a manifest, no scored cell: exit 2. Mutants "only an all-missing refs tree refused" and "missing ref never refused" fail test 20. The capture-side twin of this finding is still there — see N1. |
| S3 | fixed | The repro gives `red-square exit 2` and `doc-audit exit 2`, each with `REFUSED — <tool>: could not write stdout: EPIPE (exit 2)` and no stack. frame-ink on wave55-final into a closed pipe: exit 2. Read-only stdout (`1< file`): exit 2 with `EBADF` in both tools. stdout and stderr both into a closed pipe: exit 2. Mutants "stdout guard removed" fail cell-census 23 and doc-audit 13. |
| S4 | fixed | The repro as written is now refused earlier for another reason (its manifest has no `browserRef.path`), so it was re-run on a synthetic run WITH pictures and ref paths: manifest, capture PNG, ref PNG, upper-case manifest path, upper-case run path, a new file in the run dir and in `sections/`, a symlinked dir into the run, a relative path with cwd = run dir, and a file in an absolute `--refs` dir are all exit 2 with the tree byte-unchanged (sha256 of every file before and after). A hard link to the manifest outside the run: exit 0, the manifest keeps its bytes. No temp file left. Mutants "run dir not guarded", "`--refs` dir not guarded" and "write in place" fail test 22. |
| S5 | fixed | Second run of the repro: exit 2, `…/css-a/manifest.json: not a manifest (no wpt.results object)`. Same for `7`, `"s"`, `{}`, `null`, `{"wpt":null}`, `{"wpt":{"results":[]}}`, a null result, `browserRef` null, `diffs` `[]`, an empty file and a deleted manifest, in doc-audit, red-square and frame-ink (stdout empty each time). The three runs the goldens use pass the check (30/30 sections each). The check is tighter than the scorer in two ways that refuse real runs — see N2 and N3. |
| S6 | fixed | The repro prints the usage line and exits 2. In the same module-less mirror doc-audit judges the real table (141 OK); red-square is exit 2 with one line naming `pngjs`, frame-ink exit 2 naming `sharp`; a missing `score-gate.mjs`, a missing `safe-name.mjs` and a `score-gate.mjs` with a syntax error are each exit 2 with one line. Mutant "static import of score-gate" fails doc-audit 14. |
| S7 | fixed | In a mirror, CI tier: (a) missing ref not refused → test 20 fails; (b) `env: {}` in `resolveTreeRoot` → test 18 fails; (c) `ensureAlpha()` removed → test 13 fails. `# tests` stayed 24 for each. |
| S8 | fixed | Mirror with `tools/titan/runs/wave54-open/sections`: `ok 9` (the differential). Test 10 fails there by the test kit's "pruned" rule, as the note says. The same repro now also turns test 8 red — see N4. |

## 2. Tests

```
cell-census.test.mjs  local inputs set   # tests 24  # pass 24  # fail 0  # skipped 0
cell-census.test.mjs  env -u … /nonexistent  # tests 24  # pass 22  # fail 0  # skipped 2  (16, 17)
doc-audit.test.mjs    local inputs set   # tests 14  # pass 14  # fail 0  # skipped 0
doc-audit.test.mjs    env -u … /nonexistent  # tests 14  # pass 13  # fail 0  # skipped 1  (10)
```

`# tests` equal both ways (24 and 14; 38 together). Four more CI-tier runs of
each file and one run of both files in one runner: same figures, no flake.

Mutation spot check (21 mutants of my own choosing on the code added in the
skeptic round, mirror copy, CI tier, whole file run each time): 21 killed, 21
restored, `# tests` unchanged for every mutant.

## 3. Goldens

| row | result |
|---|---|
| G1 | `cmp` identical to `wave54-gate/final/red-square-census.txt`, exit 0, stderr empty (sha256 `138ba082ed45be1e…`) |
| G2 | `cmp` identical to `wave55-gate/final/red-square-census.txt`, exit 0, stderr empty (`1bc2bf1943255a58…`) |
| G3, G4 | tests 14 and 15 pass on both tiers; test text read: stdout, `--json` bytes and (G4) exit code compared against the frozen copy run from a mirror, blob sha asserted |
| G5 | frozen wave-52 copy (from a `git archive` mirror) vs shared on wave55-final: stdout and `--json` identical, both exit 1, shared stderr empty; stdout `6c35c66b0a7a3a7c…`, json `62b7674e9f074e13…`; equals `frame-ink.wave55-final.stdout.txt` |
| G7 | exit 2 (three runs absent); the 141 `wave54-final` rows `cmp` identical to the record's; full stdout equals `doc-audit.cells.local.stdout.txt` |
| G8, G9 | doc-audit tests 8 and 9 pass on both tiers |
| G6, G10 | NOT REPRODUCIBLE as stated (nothing to run) |

Frozen blob shas match the note (`3385ad1a…`, `026f2954…`, `1aa6646e…`).

## 4. Tree state

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: no `!!` line at all.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. No `wave56-*` path in `W`.
- No symlink under `fixtures/census`; no wave literal on a code line of either tool; 280 and 226 lines.
- `goldens.json` names only `wave54-final` and `wave55-final`.

## 5. New findings

**N1 — MAJOR — red-square still prints an all-zero record with exit 0 when no
capture is readable.** The fix for S2 covers refs only. A copy of
wave55-final that holds its 30 manifests and no pictures, against the real
refs tree:

```
cd $W && T=$(mktemp -d) && for s in $CAMP/tools/titan/runs/wave55-final/sections/*/; do mkdir -p $T/thin/sections/$(basename $s) && cp $s/manifest.json $T/thin/sections/$(basename $s)/; done && node tools/titan/cell-census.mjs red-square $T/thin --tree-root $CAMP; echo "exit $?"
```

prints `scored cells 4096 | PASSING red 0 … | FAILING red 0 …`, exit 0, one
stderr line `4096 scored cell(s) had no readable capture (never flagged)`.
The committed record for that run is `PASSING red 150 … FAILING red 58`.
frame-ink refuses the same input (`compared 0 of 4096`). The note defers
"missing capture" for byte identity with the differential; that reason holds
for SOME captures missing (the differential fixture has one), not for ALL of
them, where nothing was judged. Not introduced by the fix round; left by it.

**N2 — MAJOR — `checkRun` refuses `browserRef.diffs: null`, which is what the
injector writes for a test with no ref diff.** `inject-wpt-block.mjs:2313-2328`
writes `diffs: … : null` (and `available: false`) when no platform produced a
diff. One such result makes red-square, frame-ink and doc-audit refuse the
whole run, while `score-gate.mjs loadRun` scores it:

```
cd $W && T=$(mktemp -d) && mkdir -p $T/runs/r/sections/css-a && echo '{"wpt":{"results":{"css/css-a/noref.html":{"browserRef":{"available":false,"path":null,"diffs":null}},"css/css-a/u.html":{"browserRef":{"diffs":{"web-ref":{"ssim":1,"wptPass":true}}}}}}}' > $T/runs/r/sections/css-a/manifest.json && echo '{"rows":[["b",1,"r","css-a/u","web","P 1"]]}' > $T/t.json && node tools/titan/doc-audit.mjs cells --cells $T/t.json --runs-root $T/runs; echo "exit $?"
```

gives `REFUSED — …: css/css-a/noref.html: no browserRef.diffs object`, exit 2
(expected `OK`, exit 0). A real run on this machine has the shape: in
wave35-webmap, `css/css-images/svg-script-is-ignored.html` carries
`{"available":false,"path":…,"diffs":null}`; `loadRun` scores 10,199 cells of
that run, the shared tools refuse it. The three runs the goldens use do not
have it, which is why every test passes. No test pins `diffs: null` either
way. Introduced by the S5 fix (S5 asked for `browserRef` null and `diffs` `[]`).

**N3 — MINOR — a stray non-directory under `sections/` (a Finder `.DS_Store`)
makes all three modes refuse the run.**

```
cd $W && TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node tools/titan/cell-census.mjs red-square wave35-webmap; echo "exit $?"
```

gives `REFUSED — …/sections/.DS_Store/manifest.json: unreadable (ENOTDIR…)`,
exit 2. That file exists in the real run dir. `loadRun` and the old
red-square CLI skip it. Tests cell-census 21 and doc-audit 12 pin the refusal
(`stray`), so it is deliberate; the note's "every gate run on record meets
this" covers only the three runs it lists. Introduced by the S5 fix.

**N4 — MINOR — doc-audit test 8 (committed-record golden, CI tier) depends on
the tree's own `tools/titan/runs`, as test 9 did in S8.** It calls `main()`
in-process, which looks an id up under this tree's runs after `--runs-root`,
and asserts exit code 2 "the other three runs are absent". The S8 repro
(mirror copy of the lane, then
`mkdir -p <mirror>/tools/titan/runs/wave54-open/sections && cd <mirror> && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/doc-audit.test.mjs`)
now reports `not ok 8 … wave54-open: no section to read under sections/`
(before the fix round test 8 passed there). Not reachable today: none of the
three runs is in a tree's own runs dir.

**N5 — MINOR — `--json` may still replace a ref that a manifest places outside
`tools/wpt/refs`.** With `browserRef.path` = `elsewhere/t1.png` (tree-relative)
in a synthetic manifest,
`node tools/titan/cell-census.mjs red-square <run> --tree-root <tree> --json <tree>/elsewhere/t1.png`
exits 0 and the ref PNG now starts `{ "runDir": …`. Synthetic only: all 4,305
`browserRef.path` values of wave54-final, wave55-open and wave55-final start
with `tools/wpt/refs`.

Nothing else turned up: closed stderr, closed stdout (`>&-`), a refusal into a
closed pipe, an undecodable picture, an existing read-only `--json` target, a
file symlink as `--json` target (replaced, its target intact) all behave as
the note says.
