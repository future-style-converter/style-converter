# Lane lanekit — verification of round 4 (final)

Independent re-run, 2026-12-20 (node v22.21.0; /opt/homebrew/bin/python3.12 and /usr/bin/python3 3.9.6; macOS,
case-insensitive APFS). Nothing in the lane was edited: all 18 owned files match the sha256 in the note's FILES
table (`shasum -a 256 -c` on those lines: all OK). Every mutation ran on a `mktemp -d` mirror. No symlink pointing
into CAMP was created: row 9's frozen-csr mirror got CLONES of the three runs (`cp -cR`), and the local goldens got
`--runs-root <CAMP runs>` explicitly. (I did NOT run `proofs.sh.txt` itself: it runs `ln -s "$TITAN_RUNS_ROOT"
<mirror>/tools/titan/runs`, a link into CAMP — see m-e.)

Result: the three mutants verify3 named (V12 / V13 / V14) are now KILLED, and so are the builder's T01-T07, T09-T18.
But "mutate every line of the refusal" turned up one more surviving mutant of the same safety refusal: the third runs
root, **this tree's own `tools/titan/runs`**, is pinned by no test (S1 below). By the rubric that is SERIOUS, and the
item (make a regression of the refusal noticeable) is still open for that branch. Five MINOR.

## 1. Item

| item | verdict | evidence |
|---|---|---|
| lanekit step (verify3 S1: surviving mutants of the `--json` "never into ANY run / runs root" refusal) | still-open | Named mutants fixed: on a mirror (env 2-like, `TITAN_PYTHON=/nonexistent`), the builder's T01 (= V12, `insideAnyRun` without realpath), T02 (= V13, env ignored), T03 (= V14, root matched only as the target's own dir), T16, T17, T18 are KILLED, as are T04-T07, T09-T15; T08 (inode without device) survives as the equivalent mutant the note documents. My own 20 mutants of the refusal (table §5): 13 KILLED; U11 / U19 (the tree's own runs root dropped from the root check) SURVIVE with 62/62 green, and the mutated CLI then writes `tools/titan/runs/x.json` into the tree's own runs root (S1). Siblings of the added cases, run on the SHIPPED code, all refused with nothing created: letter case of an unrooted run dir itself (`lone-b/RUN-B/sections/s/y.json`), a dir link into the tree's own runs root, the same link in upper case, a dir link into a root named only by `$TITAN_RUNS_ROOT`, a letter-case path into the run being read. So the shipped code is right; the test gap is what remains. |

## 2. Tests, three environments

```
1a TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/lanekit.test.mjs
   # tests 62  # pass 62  # fail 0  # skipped 0
1b (same, second run)                                    # tests 62  # pass 62  # fail 0  # skipped 0
2  env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/lanekit.test.mjs
   # tests 62  # pass 18  # fail 0  # skipped 44   (41 "python interpreter not runnable: /nonexistent", 3 "no gate runs on this machine")
3  bash tools/titan/results/shared-toolkit/camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/lanekit.test.mjs
   # tests 62  # pass 61  # fail 0  # skipped 1    (cbb local golden: "<mirror> has no fixtures/ …", ORCHESTRATOR REQUEST 7)
```
`# tests` equal (62) in all three; environment 1 stable over two runs. `ls $TMPDIR | grep -c '^lanekit-'`: 0 before
and after.

## 3. Goldens (cmp, bytes; ports copied to a temp dir; `--runs-root` = CAMP runs passed explicitly, TITAN_* unset)

| row | result |
|---|---|
| 1 cbb port, wave54-final | IDENTICAL 3561 B, rc 0, empty stderr; also IDENTICAL with `--tree-root` = CAMP |
| 2 pps port stdout | IDENTICAL 40412 B |
| 3 pps port `--json` | IDENTICAL 125498 B |
| 4 csr port | IDENTICAL 15703 B under python3.12 and /usr/bin/python3 3.9.6 |
| 5-8 differentials | the suite tests of those names pass (env 1 both runs; 5-6 also env 2 and 3) |
| 9 frozen csr (mirror, blob 45d5f3ff… verified by `git hash-object`) vs port | byte-equal: wave54-final 15703 B, wave55-open 15702 B, wave55-final 15704 B (runs cloned, not linked) |

## 4. Tree state

- `git status --short --ignored -- tools/titan | grep '^!!'`: empty.
- `git status --short -- 'tools/titan/results/wave5*'` and `git diff --stat HEAD` on it: empty.
- `git status --short | grep -v '^??'`: empty. `git status --short | grep -v '^?? tools/titan'`: empty.
- `find $CAMP/tools/titan/runs $CAMP/tools/wpt/refs -newermt <one hour ago>`: empty.
- No symlink at the top of W, no `tools/titan/runs` / `tools/wpt` in W, no `__pycache__` or link under the lane paths.
- Wave-literal grep on the kit and the test-file literal-run guard: empty.

## 5. Mutations (my own, on a mirror; env 2-like: TITAN_* unset, TITAN_PYTHON=/nonexistent; baseline 18 pass / 0 fail)

| id | mutation | result |
|---|---|---|
| U01 | `insideWhich`: realpath → `path.resolve` (root walk does not follow a dir link) | KILLED |
| U02 | `insideWhich`: device only (over-refuses) | KILLED (control rows) |
| U03 | `insideWhich`: only the first listed root | KILLED |
| U04 | CLI call passes `env: {}` | KILLED |
| U05 | pps port call passes `env: {}` | KILLED |
| U06 | `insideAnyRun` walk limited to 3 directories | KILLED (the `deeper` row) |
| U07 | `insideAnyRun` walk limited to 4 directories | SURVIVED — m-a |
| U08 | `dir` not resolved | SURVIVED — equivalent (every fs call resolves against cwd) |
| U09 | `insideWhich` starts at the parent | KILLED |
| U10 | runs-root message names the dir, not the root | SURVIVED — m-b |
| U11 | root check drops the tree's own runs root (`ownRoot: '/nonexistent-own'`) | **SURVIVED — S1** |
| U12 | `--runs-root` dropped inside `checkJsonTarget` | KILLED |
| U13 | dangling link allowed | KILLED |
| U14 | run test by exact readdir, excluding the target dir | KILLED |
| U15 | realpath only on the parent of the target dir | KILLED |
| U16 | read-run identity check only when `--runs-root` given | SURVIVED — m-c (safety-equivalent: `insideAnyRun` refuses the same targets, only the message differs) |
| U17 | every lstat error but EPERM swallowed | KILLED |
| U18 | nlink threshold 2 | KILLED |
| U19 | roots spelled explicitly `[runsRoot, env.TITAN_RUNS_ROOT]` (a plausible rewrite) | **SURVIVED — S1** |
| U20 | a run whose `sections` is a symlink not counted | SURVIVED — m-d (no wave produces it) |

Builder's T01-T18 re-run in the same harness: as in the note (T08 the only survivor, equivalent).

## 6. Callers

No other test file names lanekit (`grep -rl lanekit tools/titan` outside the lane: only `code-paths.txt` and a
readout fixture string; neither imports or runs the kit). This round changed only `lanekit.test.mjs`: no caller can
be affected.

## 7. Findings

**S1 — SERIOUS (surviving mutant of a safety refusal).** The `--json` refusal names three runs roots (`--runs-root`,
this tree's `tools/titan/runs`, `$TITAN_RUNS_ROOT`); round 4 pinned the first and third, but nothing pins the second —
which is the campaign's default layout (run given by id from the tree that holds it). Mutants U11 / U19 keep 62/62 green
and the CLI then writes into the runs root. Repro (needs only W):
```
W=<this worktree>; T=tools/titan; m=$(mktemp -d)
(cd $W && tar cf - tools/package.json $T/lanekit.mjs $T/lanekit.test.mjs $T/lanekit $T/score-gate.mjs $T/gate-common.mjs \
  $T/gate-testkit.mjs $T/gate_common.py $T/safe-name.mjs $T/geometry/geomlib $T/fixtures/lanekit \
  $T/results/wave54-plan/expectations.json $T/results/wave55-plan/{cbb-android,positioned-parent-slot,counter-suffix-rows}.census.*) | tar xf - -C $m
sed -i '' 's/insideWhich(dir, runsRoots({ runsRoot, env }))/insideWhich(dir, [runsRoot, env.TITAN_RUNS_ROOT].filter(Boolean))/' $m/$T/lanekit.mjs
(cd $m && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test $m/$T/lanekit.test.mjs | grep -E '^# (pass|fail)')
# → # pass 18  # fail 0
mkdir -p $m/$T/runs/r/sections/s/per-test-ir; echo '{}' > $m/$T/runs/r/sections/s/manifest.json
(cd $m && env -u TITAN_RUNS_ROOT node $T/lanekit.mjs docs r --json $T/runs/x.json; echo rc=$?; ls $T/runs)   # → rc=0, x.json created
```
The shipped code refuses the same command (rc 2, `is inside a runs root (<m>/tools/titan/runs)`). Fix: one row that
runs a MIRROR copy of the kit (lanekit.mjs + gate-common + score-gate in `<tmp>/tools/titan/`, a run under
`<tmp>/tools/titan/runs/`, as `mirror()` already builds) with `--json <tmp>/tools/titan/runs/x.json` and
`…/runs/_notes/x.json`, no `--runs-root`, `$TITAN_RUNS_ROOT` unset. No test may create `W/tools/titan/runs`.

**m-a — MINOR.** U07: a walk cut at 4 directories survives (an arbitrary-constant mutant; only an unrooted other run
reached 4+ levels below the target's directory would escape).

**m-b — MINOR.** U10: the runs-root refusal's `(root)` is matched only as `/is inside a runs root \(/`.

**m-c — MINOR.** U16: the read-run identity check is redundant with `insideAnyRun` for safety; only its distinct
message is pinned, and only in rows that pass `--runs-root`.

**m-d — MINOR.** U20: a run whose `sections` is a symlink; no wave produces one.

**m-e — MINOR (process).** `proofs.sh.txt` builds its row-9 mirror with `ln -s "$TITAN_RUNS_ROOT" <mirror>/tools/titan/runs`
— allowed by CONTRACT §2 "Scratch mirror", but a link into CAMP is exactly what this round's incident rule forbids;
`cp -cR` of the three runs (what I did) gives the same result.

verify3's m1-m6 / m8 remain as the note's FOLLOW-UPS list them (not re-counted).
