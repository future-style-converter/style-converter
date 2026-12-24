# Lane `ab` — closing check (verify5)

Independent check, 2026-12-21. Digests of ab-arms.sh 49c6258e…, ab-arms.selftest.sh b5b44db3…, ab-arms.test.mjs 51a8a7d9… match
the note. All mutants ran on mirror copies under one mktemp -d; W was not edited.

| item | state | command that shows it |
|---|---|---|
| verify4 N1 (linked worktree of the holder) | closed | mirror with `rev-parse --git-common-dir` -> `--git-dir` (X10), `ab-arms.selftest.sh <S>/work <mirror>/ab-arms.sh guard`: rc 2, 38 as required, NOT: G6d (exit 0, arm ran in the worktree) and G13i (pool markers gone). Unmutated: guard 40/40 |
| contract-audit S1 (P6 flake) | closed | 20 runs of `node --test --test-name-pattern='self-test against' tools/titan/ab-arms.test.mjs` in env 1: 10 idle, 10 under four `yes` (mine, killed by pid): 0 failures. Mirror self-test that repacks rx before the rm (MC4): RED on P6a (`was a loose file (no) ... (1 packs)`) and P6, so the precondition is asserted before the runner runs and the runner's output is printed on failure |
| linux-ci S1 class (SIGPIPE) | closed | MC1 (`awk 'NR <= 24'` back to `head -24`): RED on T6i (`grep: stdout: Broken pipe`). MC2 (`grep -q` here-string back to `grep \| grep -q`): RED on AB5. Rescan of both files for `\| head`, `grep -q`/`-m` after a pipe, `awk ... exit`, `sed ... q`: every remaining `grep -q` reads a here-string or a file; no pipe-fed early-exit reader is left |

Control (unmutated closing code): against + fail + guard, 65 as required, 0 NOT.

## Tests (`tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`)

- 1 local inputs: `# tests 22` pass 22 fail 0 skipped 0
- 2 CI-like: `# tests 22` pass 20 fail 0 skipped 2 (the two local-run differentials)
- 2b CI-python: `# tests 22` pass 20 fail 0 skipped 2
- 3 campaign-like (camp-sim): `# tests 22` pass 22 fail 0 skipped 0

"# tests" is 22 in all four.

## Goldens

Row 1 refusal record: rc 2, stdout 0 B, stderr cmp IDENTICAL to wave55-gate/final/ab-drop-L6-U2.refused.txt. Rows 3 and 4 (env unset, `--runs-root <CAMP runs> --only-runs-root`): cmp IDENTICAL to the vendored frozen outputs. Rows 2 and 5 are tests (green in all four environments).

## Hygiene

`git status --short | grep -v '^?? tools/titan'` prints nothing; no symlink under tools/titan/fixtures; nothing under CAMP runs/ or tools/wpt/refs modified in the last 90 minutes; no `yes` process left.

## Not checked / minor

- Not run: the full 40-run count of the original item 2 (I did the 20 the closing step asked for: 0 failures); Apple Git 2.54 vs Homebrew git (only the session's git was available to me, the packing effect was shown by forcing the repack, MC4).
- Minor, unchanged from verify4: X2, X5, X6, X7, X8 (fail closed or equivalent). Counted: 0 new.
