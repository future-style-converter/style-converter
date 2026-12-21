# Lane `ab` — third close-out verification (2026-12-18, after round 3)

Independent re-run of `verify2.md` item P1 against the builder's "ROUND 3" section of `_note.md`. Everything below was
executed. Scratch lived under `mktemp -d` and the session scratchpad; every git command on W was read-only with
`GIT_OPTIONAL_LOCKS=0`; no frozen script ran in place (copies or a `git archive` mirror only); no device; CAMP was only
read. I edited no lane file: the sha256 of the ten owned files and the seven `.txt` records beside the note is the same
before and after my runs and equals the note's FILES table. Mutations were applied to mirror copies only. The one file
I wrote in W is this one.

Result: **P1 fixed** (the repro, and the class). Tests 22 / 22 / 22 in the three environments. Every GOLDENS row that can
run reproduces byte for byte. Hygiene clean. **One new serious finding (S1), narrow**: the new check T5b3 greps git's
English error text, so the `refuse` section is red under a non-English locale with a git that translates its messages
(the Homebrew git on this machine does). It is green in all three required environments and on CI. Seven minor ones.

## Verdict on verify2.md

| id | verdict | what I ran | what it shows now |
|---|---|---|---|
| P1 | fixed | verify2's repro as written (throwaway `git init` repo, untracked `runtimes/StrayLaneFile.kt`, the fixture pathspec file with `:(exlude)*.md`), dry run and `--run`; then siblings of my own, below | good file: `rc=2`, `code differs from HEAD … ?? runtimes/StrayLaneFile.kt`. Mistyped file: `rc=2`, stdout has no `DRY RUN OK`, stderr is ONE line `ab-arms.sh: REFUSED — git status failed (rc 128) in <root>: fatal: Invalid pathspec magic 'exlude' in ':(exlude)*.md'`. `--run` with the mistyped file: `rc=2`, one line, branch `main`, no arm branch. Not hidden: `git_read` checks the exit status of the status read itself (mutants A1, A2, A4 below turn T5b3 / T5b4 / T6g / T6h red), and a CLEAN tree with the mistyped file is also `rc=2` (no verdict without a read) |

Siblings (the same pattern elsewhere in `ab-arms.sh`; each in a fresh throwaway repo):

| sibling | result |
|---|---|
| the `--against` `git diff --quiet` with the mistyped file and an include run that has its block (verify2's "bounds" case, formerly refused with the empty reason `differs … ()`) | `rc=2`, one line, `git status failed` (the status read is reached first) |
| another malformed magic: `:(glob` (unterminated) | `rc=2`, one line `Missing ')' at the end of pathspec magic` |
| a read still left bare, `revert_check`'s `git diff`: the blob of the reverted commit's parent deleted | `rc=2`, a collected refusal (`the revert … does not apply … No valid patches in input`), git's `fatal: unable to read <sha>` on stderr. Fails closed (pipefail), as the note says; the reason text is the wrong one |
| a read still left bare, `rev-parse -q --verify <against>^{commit}`: a block naming a commit that is not there | `rc=2`, refusal `names HEAD deadbeef1, which is not a commit here` |
| an index corrupted mid-arm (the restore's reads) | `rc=2`, last stderr line ours with the stage dir (see m2, m3) |
| an empty ref file for the arm's branch; arm names that are no valid ref (`a..b`, `x.lock`) | `show-ref -q --verify` exits 1 for all three, so `git_test` reads "no such branch": dry run OK (see m6) |
| CRLF line ends in the pathspec file; a directory given as `--code-paths`; `--root` a sub-directory; an unborn branch | the untracked file is still seen (`rc=2`); `no code pathspec`; `not the top of a git work tree`; `HEAD names no commit` — all `rc=2`, nothing on stderr |

Checked reads now: `git_read status` ×2 (the two helpers behind all four call sites), `git_test` on `diff --quiet`,
`show-ref` ×2, `merge-base --is-ancestor` ×2. Every remaining bare `gitr` read (`rev-parse` ×13, `symbolic-ref` ×4,
`ls-files`, the `revert_check` diffs and the shortstat inside a message, `common_dir`) was read and, where I could
build an input, run: each fails closed (an empty answer is a mismatch or a refusal), or is
left unchecked on purpose with the reason in a comment (`ls-files --error-unmatch`).

## Tests

`node --test tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`

- local inputs (`TITAN_RUNS_ROOT=<CAMP>/tools/titan/runs TITAN_TREE_ROOT=<CAMP>`): `# tests 22` · pass 22 · fail 0 · skipped 0
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 22` · pass 20 · fail 0 · skipped 2
  (the two local-run differentials, "no gate runs on this machine")
- campaign-like (`camp-sim.sh <CAMP> "$(mktemp -u)" tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`): `# tests 22` · pass 22 · fail 0 · skipped 0
- `# tests` equal: yes (22 / 22 / 22).
- extra, CI-like plus `LC_ALL=fr_FR.UTF-8 LANG=fr_FR.UTF-8`: `# tests 22` · pass 19 · **fail 1** · skipped 2 (S1).

Not run: bash 5 / GNU userland (none on this host). Read for it: the round-3 code uses `local`, `$( )`, `(( ))`,
`${VAR:+…}`, `head -1`, `sed 's/…/…/'` with a BRE, `wc -l | tr -d ' '` — nothing BSD-only. The git texts the new checks
grep (`Invalid pathspec magic`, `index`) are git's untranslated strings, which is what CI's `C.UTF-8` gives.

## GOLDENS re-run

| row | result |
|---|---|
| 1 | stderr `cmp`-IDENTICAL to `wave55-gate/final/ab-drop-L6-U2.refused.txt` (sha256 8cf0f8a7c5a23e1a…), rc 2, stdout 0 B; also with the env unset |
| 2 | the CI differential test: green in the three environments |
| 3 | frozen (mirror from `git archive HEAD`, blob 13121a32) rc 0, shared rc 0; shared == frozen == vendored, 3110 B, sha256 9890109399b928e8…; also through `--runs-root <CAMP runs> --only-runs-root` with the env unset |
| 4 | same, 3808 B, sha256 28ea03ce35051e61… |
| 5 | by hand (`AB_FROZEN=<copy> AB_DIFF_WAVE=55 AB_CODE_PATHS=<fixture> bash ab-arms.selftest.sh <scratch> ab-arms.sh diff`): rc 0, 9 / 9 as required; and as test 10 in the three environments |
| 5b | the skeptic's `e2e.sh` (lines 199–260 of skeptic.md, run as a copy): normal rc 0/0; include run missing rc 7/7; include run only in `$TITAN_RUNS_ROOT` rc 7/7 (read-out = `no run dir for wave55-final`); the five records SAME and refs / status same in all three |
| 6–11 | NOT REPRODUCIBLE as stated (CAMP runs: wave35-webmap, wave54-final, wave55-final, wave55-open, wave56-open) |

Frozen blob shas (`git rev-parse HEAD:<path>`) equal goldens.json: 13121a32…, 13f84b31…, cd26ecfa…, 69cb409f….

## Hygiene

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: 0 `!!` lines.
  `git ls-files --others --ignored --exclude-standard -- <owned paths>`: empty.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. `git status --short --untracked-files=no`: empty.
  `git status --short | grep -v '^?? tools/titan'`: empty. No symlink at W's top, no `tools/titan/runs`, no `tools/wpt`,
  no symlink under `fixtures/ab` or beside the note.
- `grep -nE 'wave[0-9]{2}'`: comment lines only in `ab-diff.mjs` and `ab-arms.sh`. No `runs/wave<digits>-` code line in
  either test. No child `node --test`. `shellcheck -S warning ab-arms.sh`: clean.
- The transcript beside the note: 116 `as required`, 0 `NOT as required` (= 18+2+1+6+21+10+11+12+26+9, the pinned counts).
- Note figures checked against the files: ten sha256, seven record digests, the five line counts: all equal.

## Mutations of the round-3 code (mirror copies; W untouched, digests before = after; control 87 / 87 green)

| id | mutation | sections | result |
|---|---|---|---|
| A1 | `tracked_dirty` through bare `gitr` | refuse fail | RED (T5b4, T6g, T6h) |
| A2 | `git_failed`: `exit 2` → `return 2` (the failed read falls through as "clean") | refuse | RED (T5b3, T5b4) |
| A3 | `git_failed`: `exit 2` → `exit 1` | refuse fail against | RED (P6) |
| A4 | `git_read`: git's own stderr no longer dropped (two lines) | refuse | RED (T5b3, T5b4) |
| A5 | `git_test`: `rc <= 1` → `rc <= 128` (a died diff reads "differs") | against | RED (P6) |
| A6 | `git_test`: git's stderr no longer dropped | against | RED (P6) |
| A7b | `run_arm`: the tracked read's `|| exit 2` dropped | fail | RED (T6g) |
| A12 | the whole-second check accepts dots | guard | RED (G3c and three later checks) |
| A14 | `restore_tree`: `|| exit 2` → `|| exit 6` | fail | RED (T6h) |
| A7 | `run_arm`: the code read's `|| exit 2` dropped | fail | GREEN — the tracked read fails first; no input separates them |
| A8 | preconditions: `git_test show-ref` back to bare `gitr` | refuse | GREEN |
| A9 | restore: `git_test show-ref` back to bare `gitr` | run fail | GREEN |
| A10 | `git_test merge-base … HEAD` back to bare `gitr … 2>/dev/null` | refuse | GREEN |
| A11 | the `AB_WAIT_MAX_SEC` half of the whole-second check dropped | guard | GREEN |
| A13 | `git_failed`: `head -1` dropped | refuse fail against | GREEN (no test has a multi-line git error) |
| A15 | precondition: `|| exit 2` → a collected refusal | refuse | GREEN (same verdict: exit 2, one stderr line, no DRY RUN OK) |

No survivor touches the core verdict or a refusal on an input I could build: A8 / A9 need `show-ref -q --verify` to exit
≥ 2, which it does only when the repository itself is unreadable (then other refusals fire; measured with a garbage
`.git/HEAD`); A10 fails closed either way; the note already lists these three sites under FOLLOW-UPS as checked by
reasoning. A11 is m1's second half. All counted once, as m5.

## New finding — serious (narrow)

### S1 — the new check T5b3 depends on the machine's locale: the `refuse` section is red where git translates its messages

T5b3 asserts `grep -c '^ab-arms.sh: REFUSED — git status failed (rc 128) .*Invalid pathspec magic'`. The runner is
right in every locale (exit 2, one line), but the line carries git's own message, and git translates it. With
`LANG=fr_FR.UTF-8` the Homebrew git on this machine (2.51.1, with catalogs) says `fatal : La spécification magique de
chemin 'exlude' est invalide dans ':(exlude)*.md'`, the grep counts 0, and the section reports 20 as required + 1 NOT —
so `ab-arms.test.mjs` test 5 fails. It is the only check that does (T5b4's `index` and P6 survive French; every
pre-round-3 check is green). New with round 3.

Scope, measured: green in the three required environments and green on CI (`C.UTF-8`); this machine's login shell is
`LANG=C.UTF-8`, AppleLocale `en_US`. It turns red only on a machine or session with a non-English `LANG` / `LC_ALL` /
`LC_MESSAGES` and a git built with translations. That is a machine-dependent test result, which is why it is listed
here and not below.

```bash
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
S="$(mktemp -d)"; CP="$W/tools/titan/fixtures/ab/wave55.code-paths.txt"
env -u LC_ALL LANG=fr_FR.UTF-8 AB_CODE_PATHS="$CP" bash "$W/tools/titan/ab-arms.selftest.sh" "$S/fr" "$W/tools/titan/ab-arms.sh" refuse | grep -c '!! NOT as required'   # 1 (T5b3), exit 1
LC_ALL=C                       AB_CODE_PATHS="$CP" bash "$W/tools/titan/ab-arms.selftest.sh" "$S/c"  "$W/tools/titan/ab-arms.sh" refuse | grep -c '!! NOT as required'   # 0
# the driver:  cd "$W" && LC_ALL=fr_FR.UTF-8 LANG=fr_FR.UTF-8 node --test tools/titan/ab-arms.test.mjs   →  fail 1 (self-test refuse)
```

Suggested fix (one line, either): `export LC_ALL=C` near the top of `ab-arms.selftest.sh` (beside `export TMPDIR`), or
drop `.*Invalid pathspec magic` from the T5b3 pattern (the `git status failed (rc 128)` prefix is ours and already
pins the cause; the `DRY RUN OK` count pins the verdict).

## New findings — minor

- **m1 — the whole-second check (verify2 m4) lets `08` / `09` through.** `^[0-9]+$` accepts a leading zero, and bash
  reads `08` as a bad octal. `AB_POLL_SEC=08 … --run` (a driver that prints `attempt 1 starting` after 2 s): `line 335:
  08: value too great for base`, the arm loop abandoned without the restore, `records verified` for zero arms, `TREE NOT
  AT … ON main at the end`, exit 6, tree left on `wave97-ab-drop-U` — verify2 m4 exactly. `AB_WAIT_MAX_SEC=09
  AB_POLL_SEC=1`: the same arithmetic error on stderr at every poll, the wait cap never applies, exit 0. No real wave
  sets either. `^(0|[1-9][0-9]*)$` closes it. G3c pins only `AB_POLL_SEC=0.5`.
- **m2 — "one line on stderr" does not hold when the repository itself is broken.** A garbage `.git/HEAD`, dry run:
  exit 2 (right), but three stderr lines — two raw `fatal: not a git repository` from the bare `symbolic-ref` /
  `rev-parse --verify HEAD` reads (no `2>/dev/null`), then ours (`git show-ref failed`) — and the collected REFUSED
  list is never printed. An index corrupted mid-arm: two lines (checkout's own `fatal:`, then ours). T6h asserts only
  the last line.
- **m3 — a read that fails during the restore exits 2 with the tree still on the arm branch.** Measured: exit 2,
  branches `main` + `wave97-ab-drop-U`, HEAD on the arm branch; the line says `stopped mid-run: records in <stage>` but
  not that the tree was not put back. Before round 3 this state was exit 6 `RESTORE NOT VERIFIED`. The header documents
  it and T6h pins it, so it is as designed; a caller that reads 2 as "nothing touched" would be wrong. Adding "tree
  NOT restored" to that one message would be enough.
- **m4 — `git_read` hides git's warnings on a read that succeeds.** An unreadable directory under a code path
  (`chmod 000 runtimes/hidden`, untracked code inside): `git status` exits 0 with `warning: could not open directory`;
  the runner prints `DRY RUN OK` with an empty stderr. The verdict is the frozen runner's; the warning it let through
  is now dropped (`2>/dev/null`).
- **m5 — branches of the round-3 code that no check pins** (mutants A7–A11, A13, A15 above).
- **m6 — arm names that are not valid branch names pass the dry run (inherited).** `a..b`, `x.lock`: `DRY RUN OK`;
  `--run` then fails at `git checkout -B` (three git lines on stderr), restores, `records verified` for zero arms,
  exit 3. The name check is the frozen runner's (line 122).
- **m7 — a mistyped plain directory in `--code-paths` is not an error (not the P1 class: git succeeds).** `runtimez`
  for `runtimes`, untracked `runtimes/Stray.kt`: `DRY RUN OK`, exit 0; the good file refuses. The default
  `code-paths.txt` is guarded by `gate-common.test.mjs` (its first seven lines are pinned), so only a hand-made file
  can do this. A NOTE line for a positive pathspec that matches no tracked file would show it; a refusal would break
  the differential on stub repos (`apps`, `converter`, `Package.swift` do not exist there).

## Looked at, not findings

- A clean tree with the mistyped file is refused too (exit 2): no read, no verdict.
- `:(attr:binary)apps` in the pathspec file: git 2.51 accepts it for `status`; dry run OK.
- The runner's message is in git's language under a non-English locale; exit code and line count are unchanged.
- `_note.md` round-3 section against the files: the dispositions, the mutant list (MP1–MP11) and the three test lines
  match what I measured; the `m4 FIXED` row holds for the input it names (`0.5`) and not for `08` (m1).
