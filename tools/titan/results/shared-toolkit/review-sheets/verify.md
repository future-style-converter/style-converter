# Verify — lane review-sheets (independent close-out of the skeptic round)

Run 2026-12-18, W HEAD 919db670, node v22.21. Lane files as verified (sha256,
all equal to the note's FILES block):

```
665078bfe176cbe6…  tools/titan/review-sheets.mjs        (279 lines)
6ff4db8b6e00d5e2…  tools/titan/review-sheets-lib.mjs    (173 lines)
05b20e39640e9c23…  tools/titan/review-sheets.test.mjs   (548 lines)
1a22a1590c8472e7…  tools/titan/fixtures/review-sheets/goldens.json
```

Nothing of the lane's was edited. Scratch only under `mktemp -d`; mutants ran
against a `git archive HEAD` copy with the lane files copied in, never in W.

## 1. Findings — verdicts

| id | verdict | what I ran and saw |
|---|---|---|
| S1 | fixed | The skeptic's command: exit 2, `tree root /nonexistent/tree (from --tree-root /nonexistent/tree) is not a directory`, no `o/`. Same for `TITAN_TREE_ROOT=/nonexistent/tree`, `--refs /nonexistent`, and no tree root at all (`no refs tree: $W/tools/wpt/refs …`). A tree root that is a file: exit 2. Control with `--tree-root $CAMP`: exit 0 and `gained-index.txt` cmp-identical to the record. Mutants "dir check dropped" and "refs-tree check dropped" fail test 7. Residual, see N3. |
| S2 | fixed | The skeptic's command: exit 2, message names `$CAMP/myrefs` and adds `$T/myrefs exists — a relative --refs resolves against the tree root, pass it as an absolute path`. Absolute `--refs` and `--tree-root . --refs myrefs` both use the cwd picture (no ref MISSING). Residual, see N2. |
| S3 | fixed | `missingSections` → exit 2 `missingSections[0] in s3.json is not a {test, platform} cell: not an object`; `odd` → exit 2 `platform "desktop" is not one of web, ios, android`; no out dir. The check refuses 0 of the 40 604 cells in the four lists of all 43 tracked score records. |
| S4 | fixed | null score, `[null]`, test-less, one-segment: all exit 2, one REFUSED line, no `o4/`. outDir a file: exit 2 (reached with `--refs`; the skeptic's literal command stops earlier at "no refs tree", also exit 2). Zero-byte capture: exit 2 `cannot decode picture <file>`, no out dir. Mutant "mkdir before reading" fails test 8. Residual, see N1. |
| S5 | fixed | The skeptic's mutant (`[job.prev, job.cur]`) in a fresh copy: tests 8 and 9 fail. `--tree-root` as given: 7 and 9 fail. Run-as-path against the process cwd: 9 fails. The fourth mutant's code (`dir ? … : null`) is gone; the platform is checked in prepare and that check's mutants fail tests 3 and 7. |
| S6 | fixed | The skeptic's command from a run-dir cwd: exit 2 `empty run argument (an unset shell variable?)`, no `o6/`. Empty curRun too. `.` from a run-dir cwd is still accepted and echoed as `.`, which is a typed path. |
| S7 | fixed | Broken manifest (with a tree root so it is reached): exit 2 `cannot parse manifest $T/r/c/sections/css-a/manifest.json: …`, no out dir. Captures print under the root as typed: `r/p/sections/…` for `--runs-root r`, the env value for `$TITAN_RUNS_ROOT`. Mutants for both parts fail (tests 8; 5 and 9). |
| S8 | fixed | Two full runs of the test file: `review-sheets-*` dirs in os.tmpdir() 0 → 0 → 0. With the `after()` hook removed in a copy, one run leaves one 9.0 MB dir, so the hook is what cleans up. It also ran after failing tests (20 mutant runs left nothing). |

## 2. Tests

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/review-sheets.test.mjs
# tests 18   # pass 18   # fail 0   # skipped 0

env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/review-sheets.test.mjs
# tests 18   # pass 16   # fail 0   # skipped 2   (14 and 15: "no gate runs on this machine")
```

`# tests` is equal (18). 18 top-level `test(` calls, no `describe`, no subtests.
Wave-56's `literalRunReferences` (from `campaign/wave56-corpus-run`) gives 0
hits on the test file. `grep -nE 'wave[0-9]{2}'` on the two tool files: 2
hits, both comment lines.

## 3. Goldens (re-run by CLI, cwd = a mktemp mirror)

| row | result |
|---|---|
| G1–G3 | `gained` / `lost` / `movers` index files cmp-identical to the records (6b8f03af, 6a822b67, cd5838f8); stdout identical to `final55-analysis.out.txt:37-39`. 4 PNGs, same names and dimensions as the record (924x938, 924x2802, 924x2802, 924x938); 3 byte-equal, `movers-01.png` differs (the rewritten ref, as the note says). |
| G4 | frozen blob 7f34e4a7 from a mirror, same argv: stdout and all 7 output files byte-equal to the shared CLI's. |
| G5, G6, G7 | tests 11, 12, 13 pass in both modes. `goldens.json` records = the 18 tracked `*-index.txt` (set-equal to `git ls-files`), sha256 and byte length all match, none has a MISSING suffix; `runs` names only wave55-open and wave55-final. |
| extra | Not a row of the note: the full 4094-cell `movers` list of `wave55-gate/score-final.json` on the real runs, frozen vs shared: index identical, 683 of 683 PNGs byte-equal. |

## 4. Ignored files and per-wave folders

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: no `!!`
line at all. `git status --short -- 'tools/titan/results/wave5*'`: empty. No
`wave56-*` folder, no `tools/titan/runs` or `tools/wpt` in W.

## 5. New findings (all minor; none is a silent wrong pass on a realistic call)

- **N1 — write-phase failures still give a stack and exit 1; a list name
  with `/` escapes or half-creates the out dir.** S4 covered "outDir is a
  file" only.
  `cd $T; echo hi > afile; node review-sheets.mjs s.json gained p c afile/sub --runs-root r --refs $T/refs`
  → `ENOTDIR … mkdir` stack, exit 1 (same for an unwritable parent). A score
  key `a/b` → sharp "unable to open for write" stack, exit 1, empty `oslash/`
  left behind. A key `../esc` with outDir `out` → exit 0 and `esc-01.png`,
  `esc-index.txt` written beside `out/`, not in it. The frozen copy does the
  same; the list name is not validated.
- **N2 — S2's contradiction is still reachable when the relative `--refs`
  exists under both roots.**
  `mkdir -p myrefs/css-a tree/myrefs; cp x.png myrefs/css-a/t.png; TITAN_TREE_ROOT=$T/tree node review-sheets.mjs s.json gained p c o --runs-root r --refs myrefs`
  → exit 0, `MISSING myrefs/css-a/t.png`, while `ls myrefs/css-a/t.png`
  succeeds. The note's sentence "The output can no longer print MISSING for a
  file that exists" is too strong.
- **N3 — a tree root that exists but lacks the refs revision still greys the
  whole ref column with exit 0.**
  `mkdir -p other/tools/wpt/refs; node review-sheets.mjs …/score-final.movers0005.json movers wave55-open wave55-final o --runs-root $CAMP/tools/titan/runs --tree-root other`
  → exit 0, 14 of 14 rows `MISSING tools/wpt/refs/9b5435e5…`. This is the
  per-file MISSING case the note defers under FOLLOW-UPS (`--strict`); S1's
  "exit 0 with every ref MISSING" is closed only for a root that is absent.
- **N4 — three new branches are pinned by no test** (mutants in a copy, all
  18/18 pass): the absolute-`--refs` exemption from the tree-root check
  (`if (!isDir(treeRoot)) throw`); "an absent manifest falls back"
  (`if (fs.existsSync(file))` → `if (true)`, which would turn every run
  without a manifest into exit 2); the `$TITAN_TREE_ROOT` / `this tree` label.
  Behaviour is right today (checked by hand); nothing guards it.
- **N5 — a run id typed with a trailing slash prints `…/p//sections/…`.**
  `node review-sheets.mjs s.json gained p/ c/ sh --runs-root tools/titan/runs …`
  → `MISSING tools/titan/runs/p//sections/…`; the frozen copy prints
  `tools/titan/runs/p/sections/…`. Only in a MISSING suffix, only for an id
  (a path is stripped).
- **N6 — peak memory now grows with the list** (every tile is held until all
  inputs are decoded, the S4 "nothing written on a refusal" design): 4094
  cells → 358 MB RSS against the frozen copy's 150 MB; 300 cells → 123 MB vs
  131 MB. No effect at review sizes (14–17 cells).
- **Note nits**: TESTS item 7 says "29 usage refusals" in-process; the `cases`
  array holds 28 (29 with the real launch). A manifest that parses but has
  the wrong shape (`[]`, `{"wpt":5}`, `null`) still reads as "no
  browserRef.path", exit 0.
