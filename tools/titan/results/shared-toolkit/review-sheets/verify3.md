# Verify 3 — lane review-sheets (close-out of the third fix round)

Run 2026-12-18, W HEAD 919db670, node v22.21.0 (macOS). Lane files as verified
(sha256, all five equal to the note's FILES block):

```
9258f15960f0c78f…  tools/titan/review-sheets.mjs        (300 lines)
b17b2ab8abff86fb…  tools/titan/review-sheets-lib.mjs    (175 lines)
7756999232198d10…  tools/titan/review-sheets.test.mjs   (608 lines)
c5167d8fb60efce6…  tools/titan/fixtures/review-sheets/README.md
1a22a1590c8472e7…  tools/titan/fixtures/review-sheets/goldens.json
```

Nothing of the lane's was edited; the digests were re-checked at the end.
Scratch only under `mktemp -d`. Mutants and hostile-tree probes ran in two
mirrors, never in W: the camp-sim copy (own `tools/wpt/refs` + own
`tools/titan/runs`, cloned from CAMP) and verify2's X1 mirror
(`git archive HEAD tools/titan` + the lane's files, an empty `tools/wpt/refs`).
After each mutant the three lane files in the mirror were restored from a
pristine copy and compared with `cmp`.

## 1. The item — verdict

**X1 (test 16 red in a tree that holds its own refs; the class "a test that
needs a particular tree or runs root must name it") — fixed.**

| what | command / where | result |
|---|---|---|
| verify2's repro, unchanged | mirror with `tools/wpt/refs`, `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/review-sheets.test.mjs` | `# tests 18 # pass 16 # fail 0 # skipped 2` (was `not ok 16`) |
| same, env vars pointing at hostile places | `TITAN_RUNS_ROOT=<empty dir> TITAN_TREE_ROOT=<tree with empty refs>` | 16 pass, 2 skip, 0 fail |
| campaign-like | `camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/review-sheets.test.mjs` | 18 pass, 0 fail, 0 skip |
| the fix is load-bearing, not a mask (A9) | camp-sim mirror, test 16's `'--tree-root', path.join(root, 't')` removed | `not ok 16` (17 pass, 1 fail) |
| the pre-round shape (A9b) | camp-sim mirror, tree handed through `$TITAN_TREE_ROOT` only | `not ok 16` |
| the tool was not bent to make the test pass | camp-sim copy of the CLI, synthetic tree in `$TITAN_TREE_ROOT`, no `--tree-root` | exit 0, row says `MISSING tools/wpt/refs/r9/css-a/one.png` (own refs win, as the contract says); with `--tree-root t`: no MISSING |

Class check — every `runCli` / `prepare` / `spawnSync` call site of the test
file read: each passes `--runs-root` + `--tree-root` (or an absolute `--refs`),
or `ownRoot` / `ownRunsRoot`, or is refused before a root is read. Siblings of
my own, all in the camp-sim mirror:

| sibling | result |
|---|---|
| S1 — the tree's OWN runs root holds empty runs named like the tests' synthetic ids (`p c prev cur wave97-open wave97-final nope`) | 18/18 |
| S2 — S1 plus `TITAN_RUNS_ROOT` = a root with the same ids and `TITAN_TREE_ROOT` = a tree with same-named refs dirs | 18/18 |
| A10 — S1's `nope`, test 7's `ownRunsRoot: noOwnRuns` guard removed | `not ok 7` (the guard is what keeps it green) |
| S4b / S4c — `node --test` launched from `tools/titan/runs` and from `tools/titan` | 18/18 both |
| tool side — camp-sim copy of the CLI, no env var, no flag (its own runs and refs), the three wave-55 final commands | three index files and stdout `cmp`-IDENTICAL to the records |

Two residual tree dependences remain, both on inputs no wave produces (minor
items 1 and 2).

verify2's minors, re-checked: 1 fixed (DEVIATIONS says test 16); 2 fixed
(label `XX` → `not ok 9`); 3 fixed (`here !== dir` → `not ok 7`); 4 fixed
(`: arg` → `not ok 9`); 5 fixed (mode 000 and a directory: exit 2,
`cannot read manifest …`, no out dir; `{broken` and zero bytes:
`cannot parse manifest …`; mutant "read says parse" → `not ok 8`); 6
deferred-acceptably (ORCHESTRATOR REQUESTS item 5 carries the `grep ' MISSING '`
instruction for the readout lane).

## 2. Tests — three environments

```
1 local     TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/review-sheets.test.mjs
            # tests 18   # pass 18   # fail 0   # skipped 0
2 CI-like   env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/review-sheets.test.mjs
            # tests 18   # pass 16   # fail 0   # skipped 2   (14, 15: "no gate runs on this machine")
3 campaign  bash tools/titan/results/shared-toolkit/camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/review-sheets.test.mjs
            # tests 18   # pass 18   # fail 0   # skipped 0
```

`# tests` is 18 in all three. 18 top-level `test(` calls; no `describe`, no
subtest, no `node --test` spawn; 0 `runs/wave<N>-` hits on code lines; wave
literal grep on the two tool files: 2 hits, both comment lines (:18, :17).
`review-sheets-*` dirs in `$TMPDIR`: 0 before, 0 after every run (mutant runs
included). CI-like was also run in a tree made only of tracked files plus the
lane's (the X1 mirror): 16 pass + 2 skip, so no test reads an untracked input.

Not run: Linux / node 24 (no such runtime here without a download). Read for
it instead: the round-3 additions use `EISDIR` on a directory read, a symlink
to the test's own tmp root, and `process.chdir` restored in `finally` inside a
synchronous block — none is macOS-specific.

## 3. Goldens (re-run by CLI, cwd = mktemp dirs; frozen copy from a mktemp mirror)

| row | result |
|---|---|
| G1–G3 | `gained` / `lost` / `movers` index files `cmp`-identical to the records (6b8f03af, 6a822b67, cd5838f8) three ways: env vars; explicit `--runs-root` / `--tree-root`; the camp-sim copy with neither. stdout `cmp`-identical to `final55-analysis.out.txt:37-39` (env and campaign-like). 0 MISSING. PNG names and dimensions equal to the record (924x938; none; 924x2802, 924x2802, 924x938); 3 of 4 byte-equal, `movers-01.png` differs (the rewritten ref, as the note says). |
| G4 | frozen blob 7f34e4a7 (hash-object = `HEAD:` blob) from a mirror, same argv: stdout and all 7 output files byte-equal to the shared CLI's. |
| G5, G6, G7 | tests 11, 12, 13: pass in all three environments. |

## 4. Ignored files, per-wave folders, tracked files, strays

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: 0 `!!`
lines. `git status --short -- 'tools/titan/results/wave5*'`: empty. No status
line other than `??`; `git status --short | grep -v '^?? tools/titan'`: empty.
No `runs`, `tools/titan/runs`, `tools/wpt` or `wave56-*` in W; no symlink under
the lane's fixtures or note folder.

## 5. Mutants of this round's code (mirror copies)

| # | mutant | failed |
|---|---|---|
| A1 | CLI ignores `--tree-root` | 5 6 7 9 13 16 |
| A2 | `ownRunsRoot` not forwarded to `resolveRun` | 9 |
| A3 | own-root label `XX` | 9 |
| A4 | a manifest read failure reported as a parse failure | 8 |
| A5 | realpath half of the same-dir exemption dropped | 7 |
| A6 | no-root fallback prints the arg, not the dir | 9 |
| A7 | CLI ignores `--runs-root` | 5 6 7 8 9 12 13 16 |
| A12 | an unreadable manifest read as "no ref" (exit 0 instead of the refusal) | 8 |
| A9, A9b, A10 | test-side guards removed (see section 1) | 16, 16, 7 |
| A14 | catch-all returns 1 | 7 8 10 16 |
| A16 | no fallback to prevRun's manifest | 5 9 |
| A8 | `prepare` lets `$TITAN_TREE_ROOT` beat the tree's own refs | **none** (minor 4) |
| A13 | default own runs root renamed (`runsX`) | **none** (minor 3) |

No survivor touches a verdict or a refusal.

## 6. New findings

### SERIOUS (0)

None.

### MINOR (8)

1. **Residual, documented.** Test 7's spawned refusal fails if the checkout's
   own runs root holds a run literally named `missing-run` (planted in the
   camp-sim mirror: `not ok 7`). The note's FOLLOW-UPS says so. A random
   suffix on that id would close it.
2. **Process cwd.** The in-process `prepare` calls go through gate-common's
   `resolveRun`, which tries the id as a path under the PROCESS cwd first.
   `node --test` launched from a directory that holds run dirs named `p`, `c`,
   `nope` reds 7 and 9. From the repo root, `tools/titan` or `tools/titan/runs`
   (real ids only): 18/18.
3. **Unpinned: the default own runs root** (A13). It is the path a campaign
   run uses when no flag is given, and no test reads through it (tests 14 / 15
   pass `--runs-root`). A wrong default is a loud exit 2, not a wrong sheet;
   today's behaviour is right (section 3, campaign-like row).
4. **Unpinned in this lane: own refs beat `$TITAN_TREE_ROOT`** (A8). Pinned
   upstream (`gate-common.test.mjs:231`), so only a lane-side override would
   slip through.
5. **`--refs ""` with cwd = the tree root** is accepted: exit 0, the ref
   column grey, `MISSING /css-a/one.png`. From any other cwd it is refused as
   ambiguous. Sibling of the empty-run refusal (S6); no real command passes
   `--refs`.
6. **Note drift.** TESTS item 7 says "3 accepted controls"; there are 4 since
   round 3 (the `--tree-root self` symlink control). The tool's header comment
   (exit list, :50-57) does not mention the unreadable manifest.
7. **`mutations.txt`, round-3 script.** "X1-before" copies the pre-round test
   file from a session scratchpad path, so that row cannot be re-run from
   tracked material (the contract's preamble rules such paths out as
   pointers); the `own()` block and its three calls are pasted twice.
8. **For the orchestrator (not lane-owned).** In a tree whose `tools/wpt/refs`
   exists but lacks the frozen revision, with runs supplied by
   `$TITAN_RUNS_ROOT`, test 14 fails: `localTreeOrSkip` returns the own tree
   and every row gains `MISSING tools/wpt/refs/9b5435e5…`. Shown with an empty
   refs dir (`not ok 14`, 17 pass). None of the three environments has that
   shape.

Checked and clean (not items): refusals are exit 2 with usage + `REFUSED` and
nothing written (`--tree-root ""` and `--runs-root ""` from a scratch cwd, an
unreadable / directory / unparseable / zero-byte manifest); an unforeseen
write failure is exit 2 with one line, and `TITAN_DEBUG=1` adds the stack
without changing the exit; a broken prevRun manifest is never read when
curRun's names the ref (exit 0, no MISSING).
