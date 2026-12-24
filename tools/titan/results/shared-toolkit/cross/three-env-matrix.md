# Three-environment matrix (lens: every new test, in every environment)

21 new test files (every untracked tools/titan/*.test.mjs), node 22.21, macOS, python3 = /usr/bin/python3 3.9.6.
Whole-run lines are "# tests / pass / fail / skipped".

| # | environment | tests | pass | fail | skipped |
|---|---|---|---|---|---|
| 1 | local inputs (TITAN_RUNS_ROOT / TITAN_TREE_ROOT = campaign) | 514 | 514 | 0 | 0 |
| 2 | CI-like, TITAN_PYTHON=/nonexistent | 514 | 310 | 0 | 204 |
| 3 | camp-sim.sh (own refs + runs, no TITAN_*) | 514 | 504 | 0 | 10 |
| 4 | as 1, TITAN_PYTHON=/usr/bin/python3 | 514 | 514 | 0 | 0 |
| 5 | as 2, TITAN_PYTHON unset, python3 on PATH (user site visible) | 514 | 484 | 1 | 29 |
| 5b | 5 with /usr/sbin on PATH | 514 | 485 | 0 | 29 |
| 5c | 5b + PYTHONNOUSERSITE=1 (python3 truly without PIL / numpy) | 514 | 485 | 0 | 29 |
| 6 | as 1, cwd = another dir, absolute paths | 514 | 514 | 0 | 0 |
| 7 | as 1 twice / --test-concurrency=1 | 514 x3 | 514 x3 | 0 | 0 |
| 8 | as 2 under LANG=C LC_ALL=C | 514 | 310 | 0 | 204 |
| 9 | as 1 under fr_FR.UTF-8 | 514 | 514 | 0 | 0 |
| W1 | whole suite (tools/visual + tools/titan), env 1 | 2865 | 2822 | 0 | 43 |
| W2 | whole suite, env 2 | 2865 | 2618 | 0 | 247 |

Per-test comparison (test name -> pass/skip/FAIL), env 1 against each other environment:
- 4, 6, 7a/b/c, 9: 0 differences. 2 vs 8: 0 differences. 5b vs 5c: 0 differences.
- 2 (204 skips): 179 "python interpreter not runnable: /nonexistent", 25 "no gate runs on this machine" (wave54-final 10, wave55-open 9, wave55-final 5, one "nothing to check"). All with a stated reason.
- 3 (10 skips): all "local-history" goldens (gitCommitOrSkip, wave-55 --check / landing replay, expectations-diff, stage read-outs). The mirror has no .git, as camp-sim.sh documents. No test that needs runs or refs skips there.
- 5/5b/5c (29 skips): 28 + 1 "no gate runs" only. The 179 python tests RUN on python 3.9.6 without PIL / numpy and pass, so a python3 on CI will not turn them red.
- "# tests" is 514 everywhere.

## Failures
- Env 5 only: land-units.test.mjs "selftest B: failure paths ..." fails B28b and B31 (cwd of a pid not read). Cause is my PATH (/usr/bin:/bin without /usr/sbin): lsof is /usr/sbin/lsof on macOS and macOS has no /proc. land-units.sh line 398-400 falls back to /proc, which exists on Linux. Green with /usr/sbin on PATH (5b). Not a CI problem. MINOR: on a mac whose PATH lacks /usr/sbin the test goes red instead of skipping.

## Leftovers of ONE full run in env 1 (514 tests)
- git status --short and --ignored of W: identical before and after every run (no diff).
- Nothing under campaign tools/titan/runs or tools/wpt/refs is newer than my start (find -newer).
- /private/tmp: 0 new entries.
- $TMPDIR: 42 new entries, about 20 MB, none removed. By test file: ab-arms.test.mjs about 8.9 MB (ab-arms-fail 3.2, -guard 1.9, -diff, -against, -refuse, -mL18, -run, -revert), build-hash.test.mjs 3.9 MB, probe-readout.test.mjs 2.4 MB, control-check.test.mjs 2.2 MB, corpus-snapshot.test.mjs 1.1 MB, cells.test.mjs 0.9 MB, adjudicate 0.4 MB, others under 0.2 MB. Twelve runs of mine left 873 entries. Findings (MINOR, disk only): ab-arms, build-hash, probe-readout, control-check leave more than a few MB each; CI is ephemeral so it is harmless there, a dev machine gains about 20 MB per full run.

## Serious
Nothing serious found. No red test, no count drift and no machine dependence in CI, campaign-like, locale, cwd, concurrency or python-without-PIL runs.

## Could not check
Real ubuntu / GNU userland / bash 5 / node 24 / python 3.12 (macOS only: BSD userland, bash 3.2 as /bin/bash unless PATH finds another, node 22, python 3.9). The /proc fallback of land-units.sh was read, not run. fr_FR.UTF-8 may not be installed here, so env 9 may behave as C. Concurrent agents write to $TMPDIR, so leftover counts for the 12-run total are an upper bound; the single-run figure was taken between two listings with the same caveat.
