# Lane geometry - closing check (verify5), 2026-12-21

| item | status | command that shows it |
|---|---|---|
| verify4 X1: test for a --runs-root holding a same-named but DIFFERENT run dir | **closed** | On a `cp -cR` mirror of tools/titan under `mktemp -d`, unmutated: `node --test tools/titan/geometry.test.mjs` = 108/108 pass. After `sed` of gate.py:151 to `name = run_id(run_dir, gate_common.runs_roots(runs_root))`: 107 pass, 1 fail - `not ok 29 - unusable input (exit 2, no traceback, nothing probed): a --runs-root whose run is a same-named but different dir from the tree's`. That is the only test that fails. |

Test lines (geometry.test.mjs, the lane's only node test file; it drives the python tests):

```
1  local inputs:   # tests 108  # pass 108  # fail 0  # skipped 0
2  CI-like:        # tests 108  # pass 2    # fail 0  # skipped 106
2b CI-python:      # tests 108  # pass 89   # fail 0  # skipped 19
3  campaign-like:  # tests 108  # pass 108  # fail 0  # skipped 0
```

Counts equal (108; the note's 107 plus the later no-geometry-wave test).

Goldens: the G1-G6 golden tests are inside geometry.test.mjs. They ran, not skipped, in env 1 and env 3 (0 skipped) and reproduced. Env 2b skips only the 19 PIL/numpy cases.

Checks: `git status --short | grep -v '^?? tools/titan'` prints nothing; no symlink under tools/titan/fixtures; no `__pycache__` under geometry. CAMP's `git status` shows only two untracked dirs, `tools/titan/results/wave56-gate/` and `wave56-plan/`, which belong to the other session; I wrote nothing there.

Not checked: no flaky-test loop (the item is not a flaky test). Not run: the earlier waves' proof commands apart from the G1-G6 tests. The `mktemp -d` mirror was left in $TMPDIR because the rm was blocked by the safety check; it is outside W and CAMP.

Minors: none new.
