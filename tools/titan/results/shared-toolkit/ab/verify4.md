# Lane `ab` — final-round review (verify4)

Reviewer, 2026-12-20. Owned files as reviewed: ab-arms.sh 5ee22e95… (439 lines), ab-arms.selftest.sh 87a56e72…,
ab-arms.test.mjs 6430fcee…, ab-diff.mjs ee553620…, ab-diff.test.mjs ab867b8e… (they match the ROUND 4 digests). All scratch
work was under one `mktemp -d` (`/var/folders/.../tmp.jJwT8owNdm`). No link pointed into CAMP: the CAMP runs were COPIED
(`cp -cR`) into a mirror for the frozen-oracle runs. W was not edited.

## Verdicts

| id | verdict | evidence |
|---|---|---|
| WS-S1 | fixed | The write-safety S1 repro (a fresh holder repo for each start mode, `--run`, stub driver, ADB/XCRUN stubs) gives rc 2, reflog +0, clean status and the pool marker kept for: control, A (ceiling = holder), A2 (ceiling = `<holder>/tools`), B (`CDPATH=.`), B2 (`CDPATH=<abs>`), C (bare name through PATH), D (`bash -s` on stdin), D2 (`bash -c`). A–C refuse with `shares its git repository (<holder>/.git)` and D/D2 with `cannot locate this script's own file`. Siblings I added, all refused: S1 a relative symlink in another dir with `--root <holder>/src`; S2 a detached linked worktree of the holder under every env trick at once; S3 `GIT_DIR=<missing> GIT_WORK_TREE=/`; S4 `source`; S5 the holder's `objects/` set to mode 000 (`cannot tell which git repository holds this script`, so it fails closed). Positive control S6: a copy outside any repo runs the arm (rc 7, reflog +3). That is correct, because it is not the holder's repo. |
| verify3 S1 | fixed | `export LC_ALL=C` is in the self-test, and the runner's `gitr`, `common_dir` and `git apply` all carry `LC_ALL=C`. The whole ab-arms file passes CI-like with `LC_ALL=fr_FR.UTF-8 LANG=fr_FR.UTF-8`: `# tests 12`, 12 pass. Homebrew git 2.51.1 has a French catalog here, so the check can actually fail on this host (unpinned git prints `fatal : La spécification magique…`). `LANGUAGE=fr` with `LC_ALL=C` still gives English. Sibling check: every bare `git` call in the runner is a mutating call whose exit status is read, never its text. |
| m8 | fixed | ab-arms.sh line 373 calls `bash "$HASHER" … --code-paths "$CODE_PATHS_FILE"`, and build-hash.sh accepts the flag (line 78). Tests G8d (the default beside the runner) and G11c (an explicit file) pin it, and so does the forward-use call-line assertion. My mutant X9 (the default passed instead of the named file) is RED on G11c. T6e runs the REAL hasher (stub ADB) and is green. |

## Tests (`tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`)

- env 1 (local inputs), run 1: `# tests 22` · pass 22 · fail 0 · skipped 0. Run 2 gave the same, and run 2 was made under load (alongside camp-sim and a French-locale run).
- env 2 (CI-like): `# tests 22` · pass 20 · fail 0 · skipped 2 (the two local-run differentials).
- env 3 (camp-sim): `# tests 22` · pass 22 · fail 0 · skipped 0.
- "# tests" is equal (22) in all three environments.
- Callers, run CI-like: gate-common, plan, readout and build-hash tests: `# tests 86` · pass 70 · fail 0 · skipped 16. None is broken.

## Goldens (cmp)

- Row 1: refusal record IDENTICAL (rc 2, stdout 0 B).
- Rows 3 and 4: shared output == vendored output, also through `--runs-root <CAMP runs> --only-runs-root` with the env unset.
- The frozen wave52 ab-diff.mjs was run from a `git archive HEAD` mirror, with the runs COPIED in. Its output == the shared tool's output for both rows.
- Rows 2 and 5 are tests, green in all three environments.

## Hygiene

- No `!!` line under tools/titan.
- `git status --short | grep -v '^?? tools/titan'` prints nothing.
- Nothing under wave5* changed, and no tracked file is modified.
- No top-level symlink in W, and no `tools/titan/runs` or `tools/wpt` in W.
- Nothing under CAMP `tools/titan/runs` or `tools/wpt/refs` is newer than one hour (0 entries).

## Mutants (copies under mktemp; self-test sections run against the copy; X0 = unmodified control: guard 39/39)

| id | mutation | result |
|---|---|---|
| X1 | `GIT_CEILING_DIRECTORIES` dropped from the unset list | RED (G13a) |
| X2 | `GIT_WORK_TREE` dropped from the unset list | survives. It fails closed: with `GIT_WORK_TREE` set, the precondition refuses ("is not the top of a git work tree") and nothing is written. Minor |
| X3 | the holder's fail-closed branch becomes `true` | RED (G14a, G1-G7, G8b…) |
| X4 | the --root fail-closed branch becomes `true` | RED (G14b) |
| X5 | `-ef` becomes a string `==` | survives (equivalent on this host: both sides come from `pwd -P`). Minor |
| X6 | `--code-paths` no longer made absolute | survives (no test passes a relative --code-paths from another cwd). Minor |
| X7 | `repo_shaped` loses its bare-store branch | survives (no real wave runs the script from inside a bare store). Minor |
| X8 | relative symlink targets no longer resolved against the link's dir | survives. It fails closed (`-f` fails, HERE is empty, the run is refused). Minor |
| X9 | the hasher gets `$HERE/code-paths.txt` instead of the named file | RED (G11c) |
| X10 | `common_dir` uses `rev-parse --git-dir` instead of `--git-common-dir` | **SURVIVES every section** (guard, run, mL18, mperarm, dry, refuse, fail, revert, against). **SERIOUS**, see below |

## New SERIOUS

**N1: the guard's handling of a linked worktree of the holder is not pinned by any test.** CONTRACT §2 defines the guard
by `git rev-parse --git-common-dir`, and write-safety S1 says it reproduced the bypass "with `--root` = a linked worktree of
the holder". The self-test only covers the same work tree (G6) and a subdirectory of it (G6b). If `common_dir` switches to
`--git-dir` (mutant X10), the guard still passes every check, yet `--root <linked worktree of the holder, on a branch>`
then RUNS THE ARM in the holder's repository, which shares its refs and objects. Measured: rc 7, a stage dir, the arm branch
`wave97-ab-drop-U` created and reverted in the holder's refs, the pool marker removed. The real code is correct today: the
unmutated runner refuses (rc 2, `shares its git repository`). But a safety refusal whose regression no test can catch is a
core test that cannot fail. The fix is one self-test check: `git -C rg worktree add -b side <dir>`, then `--root <dir>` must be refused.

Command (scratch; `repro.sh` is the write-safety S1 setup with mode `S2b`, i.e. `git -C $H worktree add -q -b side $T/wt HEAD`
followed by `bash $H/tools/titan/ab-arms.sh $T/arms.txt --root $T/wt --wave 97 --run --pool-dir $T/pool <readers>`):

```
python3 mk.py tools/titan/ab-arms.sh X10.sh 'rev-parse --git-common-dir 2>/dev/null)" && cd "$d"' 'rev-parse --git-dir 2>/dev/null)" && cd "$d"'
AB_CODE_PATHS=tools/titan/fixtures/ab/wave55.code-paths.txt bash tools/titan/ab-arms.selftest.sh $(mktemp -d)/work X10.sh guard   # 39/39 as required
bash repro.sh <scratch> <dir holding X10 as ab-arms.sh + readers> S2b   # rc 7, arm ran in the holder's repository
```

## Minor (5)

X2, X5, X6, X7 and X8 above: each is an unpinned branch that either fails closed or is equivalent on any real input. Known and
unchanged: ab-arms.sh is 439 lines against the 300-line target (DEVIATION 2). This is not counted.
