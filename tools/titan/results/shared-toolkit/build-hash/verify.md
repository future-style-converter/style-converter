# Lane build-hash — closing verification (2026-12-18)

Independent re-run of the skeptic findings S1–S8 against the lane files at the
digests in `_note.md` FILES (re-hashed before and after my runs: unchanged).
W HEAD 919db670. macOS, bash 3.2, node 22.21.0. Not run on Linux. Nothing in W
was edited except this file; every mutation ran on a copy under `mktemp -d`;
every `build-hash.sh` run had `TITAN_DEVICE_POOL_DIR`, `ADB` and `XCRUN`
pointed at scratch stubs. No git write, no device, nothing run in CAMP except
reading run dirs through `TITAN_RUNS_ROOT`.

Result: all eight findings are fixed. Tests, goldens and the ignored-files
check hold. Four new minor findings (N1–N4); none blocks the lane.

## Verdicts

| id | verdict | what I ran and saw |
|---|---|---|
| S1 | fixed | Reviewer's repro. Control still prints `+ uncommitted code changes` and both files. `:(exlude)` list: git's `fatal: Invalid pathspec magic` on stderr, then `REFUSED — git status over the code paths failed …: <file>`, rc=2, 0 bytes on stdout. Same for an unclosed `:(top,exclude` and `../outside`. Mutants on a mirror: status refusal removed, HEAD refusal removed, git's stderr hidden — each fails test 2. |
| S2 | fixed | Reviewer's repro. `--out <dir>`: `REFUSED — --out is a directory, not a file`, rc=2, files=0. chmod-444 file: `REFUSED — --out is not writable`, rc=2, record=[earlier]. Mutants: each of the three pre-checks removed, and the pre-checks moved after the device calls — each fails test 2. The post-append branch is unpinned (see N2). |
| S3 | fixed | The three reviewer mutants now each print `not ok 2 … # pass 9 # fail 1` (baseline mirror 10/0). |
| S4 | fixed | The five reviewer mutants: ADB, XCRUN, CR strip and UDID-last-line fail test 6; trap removed fails test 3. Two adjacent lines swapped in a mirror copy of the pinned list, CI-like env: `not ok 10`, 7 pass / 1 fail / 3 skipped. |
| S5 | fixed | `GIT_CONFIG_GLOBAL` with `core.abbrev = 12`: `# pass 10 # fail 0`. Also green with the same key through `GIT_CONFIG_COUNT`, and with a `$HOME/.gitconfig` carrying `core.abbrev`, `status.showUntrackedFiles=no`, `commit.gpgsign=true`, `init.defaultBranch=trunk`. |
| S6 | fixed | `REFUSED — no run dir with sections/ for "no-such-run" (tried it as a path, then under: <W>/tools/titan/runs)`, rc=2. `git grep 'run dir not found' -- tools/titan/results` still hits only the frozen script's source line, so no record pins the old wording. Mutant: `--runs-root` dropped from `requireRun` fails tests 2, 5, 11. |
| S7 | fixed | Corrupt manifest, `--watch <dir>`, `sections` a file, JSON-null manifest: each one `REFUSED` line, rc=2, no stack. Also a manifest that is a directory or unreadable: rc=2. Mutants: isFile check removed, loadRun uncaught, `e.stack` instead of the first line — each fails test 2. One sibling input is still open (N1). |
| S8 | fixed | `/dev/null`: `watchlist is not a file`, rc=2. Empty file and comment-only file: `watchlist has no watch line`, rc=2. Mutant: refusal removed fails test 2. |

## Tests

```
build-hash.test.mjs       local:   # tests 10  # pass 10  # fail 0  # skipped 0
build-hash.test.mjs       CI-like: # tests 10  # pass 10  # fail 0  # skipped 0
watchlist-check.test.mjs  local:   # tests 11  # pass 11  # fail 0  # skipped 0
watchlist-check.test.mjs  CI-like: # tests 11  # pass 8   # fail 0  # skipped 3
```

`# tests` is equal in both environments for both files (10 and 11). CI-like =
`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`.

## Goldens

| row | result |
|---|---|
| 1 | IDENTICAL (cmp) with `wave55-gate/watchlist-check.wave55-open.txt`; rc=0, 49886 bytes, sha256 02659fb7…bcbf7c |
| 2 | IDENTICAL (cmp) with `wave54-gate/watchlist-check.wave54-final.txt`; rc=0, 49887 bytes, sha256 da255158…ced69f3 |
| 3 | IDENTICAL (cmp) with `wave55-plan/watchlist-check.wave54-final.out.txt`; rc=0, 51775 bytes, sha256 3746799b…d072ee3. Control with the current 749-line list differs in the header and three `ok` rows. `grep -v -x -F` of the three dropped lines over the tracked list is byte-equal to the pinned fixture; `fromSha256` matches. |
| 4 | DIFFERENTIAL green (watchlist test 6, both environments). |
| 5 | DIFFERENTIAL green (build-hash test 9, both environments). |

Same sizes and sha256 as `goldens-run.txt`. Oracle blob shas match
(`890be6e9…`, `7ff1bb56…`). The three expected records are tracked and
unmodified.

## Ignored files and per-wave folders

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`
is empty (count 0). `git check-ignore -v --no-index` on each of the 16 lane
files: rc=1 (none ignored). `git status --short -- 'tools/titan/results/wave5*'`
is empty; no `wave56-*` path exists in W; no `tools/titan/build-hashes.txt`.

## New findings

All minor. N2 and N3 predate the skeptic round or are admitted in the note;
N1 and N4 come from the S7/S8 fix.

- **N1 — watchlist-check: a regular but unreadable list still prints a stack and exits 1.**
  `echo x.html > $T/noread.txt; chmod 000 $T/noread.txt; node tools/titan/watchlist-check.mjs --run $T/ok --watch $T/noread.txt; echo rc=$?`
  → `Error: EACCES: permission denied, open …` with a Node stack, rc=1.
  The `readFileSync` at watchlist-check.mjs:93 is outside any try, so the
  header's "Exit 1 means ONLY a watch line is unmatched" is not yet true.

- **N2 — build-hash: the post-append refusal is reachable portably, and is unpinned.**
  The note's FOLLOW-UP says there is no portable way to make the append fail
  once the pre-checks pass. Two inputs do it on this host:
  `bh L --root $R --code-paths $T/good.txt --out $T/newname/` (trailing slash on a
  name that does not exist) and `ln -s $T/nowhere/h.txt $T/dangling.txt; bh … --out $T/dangling.txt`.
  Both print the block (507 bytes), reach adb once, then
  `REFUSED — could not append the block to --out …`, rc=2. On a mirror,
  replacing the check with a bare `cat >>` and dropping its `exit 2` both
  leave `# pass 10 # fail 0`. Either input would make a test for the branch;
  a pre-check could also refuse them before the device call.

- **N3 — build-hash: two rules of the code-paths reading are unpinned, and each mutant reads a dirty tree as clean.**
  Removing the trim line (build-hash.sh:99) or the `|| [[ -n "$line" ]]`
  last-line guard (:98) on a mirror leaves `# pass 10 # fail 0`. With a
  modified `runtimes/a.kt`: the trim-less copy on `printf 'runtimes\r\n'`
  prints `== L — … — HEAD <sha>` (no dirty marker); the guard-less copy on
  `printf 'docs\nruntimes'` prints the same. The real script prints
  `+ uncommitted code changes` on both, and agrees with `readCodePaths()`.
  Same failure class as S1; not introduced by the fixes.

- **N4 — watchlist-check: the `isFile()` check also refuses piped lists the frozen copy accepted.**
  `echo x.html | node tools/titan/watchlist-check.mjs --run $T/ok --watch /dev/stdin`
  and `--watch <(echo x.html)` → `REFUSED — watchlist is not a file`, rc=2.
  The frozen copy in a scratch mirror with `WATCH=/dev/stdin` prints the
  report, rc=0. No tracked caller passes a pipe (`git grep` for
  `WATCH=`/`--watch` with `/dev/` or `<(` is empty); the note records only
  `/dev/null`.

Checked and fine: `--out` relative path from another cwd; a symlinked or
relative `--root`; a git worktree as `--root`; a read-only `.git`; missing
`$TMPDIR` (refusal, rc=2); labels with `% \ n`; a symlinked watchlist. Other
mutants of mine that fail a test: `--untracked-files=normal` / `-uno` on the
code line, pathspecs dropped from the status call, `refuse` exiting 1,
`--exp` eaten, the empty code-paths refusal removed, comment lines kept, the
full sha in the header, the no-watch-line refusal as a plain Error.
