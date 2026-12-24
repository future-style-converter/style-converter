# Closing environment matrix (2026-12-21)

Files: the 21 untracked tools/titan/*.test.mjs of this tree (ab-arms, ab-diff, adjudicate, build-hash, cell-census, cells,
control-check, corpus-snapshot, doc-audit, gate-common, gate-testkit, geometry, land-units, lanekit, plan-prose, plan,
probe-readout, readout, review-sheets, watchlist-check, wave-workflow).

## 1. The 21 files together, four environments

| env | tests | pass | fail | skipped | exit |
|---|---:|---:|---:|---:|---:|
| 1 local inputs | 524 | 524 | 0 | 0 | 0 |
| 2 CI-like (TITAN_PYTHON=/nonexistent) | 524 | 312 | 0 | 212 | 0 |
| 2b CI-python (bare 3.12) | 524 | 480 | 0 | 44 | 0 |
| 3 campaign-like (camp-sim.sh) | 524 | 514 | 0 | 10 | 0 |

"# tests" is 524 in all four. No failures.

## 2. Online checker command: node --test tools/visual/*.test.mjs tools/titan/*.test.mjs (via bash -c, from W)

| env | tests | pass | fail | skipped | failing tests |
|---|---:|---:|---:|---:|---|
| 1 | 2875 | 2832 | 0 | 43 | none |
| 2 | 2875 | 2620 | 0 | 255 | none |
| 2b | 2875 | 2788 | 0 | 87 | none |

## 3. Depth-1 emulation

Scratch git repo, one commit of a copy of tools/ (no runs, no node_modules; node_modules linked to W's), no user.name or
user.email in any config (commit made with -c), HOME = empty dir, GIT_CONFIG_NOSYSTEM=1, LC_ALL=C,
TITAN_PYTHON=ci-py, TITAN_RUNS_ROOT/TITAN_TREE_ROOT unset.

| run | tests | pass | fail | skipped |
|---|---:|---:|---:|---:|
| 21 files, depth-1 | 524 | 472 | 0 | 52 |

Skips versus env 2b (+8): the 5 local-history goldens and 3 wave-55 read-out goldens whose commits are not in a depth-1
clone ("commit ... is not in this clone (CI clones at depth 1 ...)"), plus local-run goldens with no gate runs. All stated.
Note: the first attempt of this step ran the whole tools/titan tree because bash 3.2 has no mapfile (file list empty);
that run was discarded and redone with an explicit list.

## 4. Flake hunt (env 1; runs 1-7 unloaded, runs 8-15 under 4 x "yes > /dev/null")

| file | tests per run | failures (of 15) | failing tests |
|---|---:|---:|---|
| ab-arms.test.mjs | 12 | 0/15 | none |
| land-units.test.mjs | 15 | 0/15 | none |
| readout.test.mjs | 48 | 0/15 | none |

Load pids 91124 91125 91126 91127 were killed by pid; `pgrep -x yes` prints nothing and `ps -p` shows none.

## 5. Leftovers

| check | result |
|---|---|
| $TMPDIR entries left by one env-1 run (before / after) | 15186 -> 15228 and, repeated, 42 new entries both times; 0 removed |
| leaked names (all 42 reproducible) | ab-arms-{against,diff,dry,fail,guard,link,mL18,mperarm,refuse,revert,run}, ab-diff, ab-diff-{fwd,only,own,s4}, ab-diff-mirror x3, adjudicate, adjudicate-{link,mirror,runs}, build-hash, cells-link, cells-mirror x3, cells-test, control-check, corpus-snapshot-{bad,cwd,diff,f3,link,root,same,test,w97}, probe-readout, watchlist-check, watchlist-mirror (each with a 6-char suffix) |
| git status --short --ignored "!!" lines | 1: `!! node_modules/` (the install, ignored by design; no other ignored path) |
| tracked file modified | none (`status --short` minus `?? tools/titan` prints nothing; checked after every step) |
| symlinks under trusting-bohr-bd6fbf/tools/titan/runs (find -maxdepth 3 -type l) | 0 |

## Blocking

- No failure and no unequal count in any environment.
- Non-blocking finding: tests in ab-arms, ab-diff, adjudicate, build-hash, cells, control-check, corpus-snapshot,
  probe-readout and watchlist-check leave 42 mkdtemp directories in $TMPDIR per run (no cleanup in their teardown).
