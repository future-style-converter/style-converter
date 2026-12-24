# Lane `ab` — second close-out verification (2026-12-18, after the verify round)

Independent re-run of `verify.md` (N1, N2, and its three "looked at" notes) against the builder's "VERIFY ROUND" section
of `_note.md`. Everything below was executed. Scratch lived under `mktemp -d`; every git command on W was read-only with
`GIT_OPTIONAL_LOCKS=0`; no frozen script ran in place (copies or a `git archive` mirror only); no device; CAMP was only
read. I edited no lane file: the sha256 of the ten owned files and the six `.txt` records beside the note is the same
before and after my runs and equals the note's FILES table. Mutations were applied to mirror copies only. The one file
I wrote in W is this one.

Result: **N1 fixed, N2 fixed, L1–L3 validly left unchanged.** Tests 22 / 22 in both environments. Every GOLDENS row
that can run reproduces byte for byte. Hygiene clean. **One new serious finding (P1)**, which is not from this round's
edits but from the port itself (the pathspec list became a file), and nine minor ones (m1–m9).

## Verdicts on verify.md

| id | verdict | what I ran | what it shows now |
|---|---|---|---|
| N1 | fixed | The behaviour, on W's unmutated files copied to a mirror: the include run only under `runs/` beside the reader copy; then only as a dir named like the run at the top of `--root` (the cwd door); then a positive control. The mutant in its new shape, plus three neighbours, on mirror copies | Own-tree form: `rc=7`, record = `no run dir for wave97-final`. Cwd form: `rc=7`, same record. Control (run under `--root`'s `runs/` with a block naming HEAD): `rc=0`, `records verified`, `flip P→f web P 0.9 → f 0.1`. Mutants A1 (`ownRoot: ''` dropped), A2 (`env: {}` → `env`), A3 (bare id instead of the joined path), A3b (the pre-round lookup): each turns ab-diff test 10 RED. Not hidden: the lookup really has one candidate (`path.resolve(runsRoot, id)`, no root left for `runsRoots()` to add) |
| N2 | fixed | The finding's repro as written, plus seven other `--against` values (`../x`, `a/b`, `..`, `id/`, `./id`, `-x`, empty); repo state before / after; the S1 env form again | As written: `rc=2`, `REFUSED — --against wants a run id (one name under --root's tools/titan/runs/), got '<path>'`, repo byte-identical, nothing written. All seven variants `rc=2`. S1 env form still `rc=7`. Mutant B1 (the check replaced by `true ||`) turns self-test check G4c RED; mutants A4 / A5 (reader's bare-id refusal removed / widened) turn ab-diff test 3 RED. The help text ("both runs are read from --root's runs/ only") is now true, and DEVIATION 6 records the difference from the frozen runner |
| L1 | refuted validly | `ab-diff.mjs good good --platforms andriod` and `--platforms ''` | `compared 0 cells`, rc 0: a true read-out. The runner turns it into exit 7 (T6f; mutant B3 RED). No change needed (see minor m5) |
| L2 | refuted validly | SIGTERM during step 8 (a read-out stub that sleeps 6 s), untracked record | `rc=130`, the arm's block still in the record (2 `== ` lines), tree on `main`, clean, no arm branch. Truncation is confined to an arm in flight, as designed |
| L3 | refuted validly | Both test files together, timed four times | 57–67 s; no hang from the orphaned stub `sleep` |

## Tests

`node --test tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`

- with `TITAN_RUNS_ROOT=<CAMP>/tools/titan/runs TITAN_TREE_ROOT=<CAMP>`: `# tests 22` · pass 22 · fail 0 · skipped 0
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: `# tests 22` · pass 20 · fail 0 · skipped 2
  (the two local-run differentials, "no gate runs on this machine")
- `# tests` equal: yes (22 / 22).
- no git identity (`HOME=<tmp> GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1`, author / committer env unset): 22 · pass 20 · skipped 2.
- `LC_ALL=C LANG=C`: 22 · pass 20 · skipped 2.
- `gate-testkit.test.mjs` (the goldens guard) with local inputs: 8 / 8.

Not run: bash 5 / GNU userland (no such shell, no GNU tools and no running container engine on this machine). Read for
it instead: `ab-arms.sh`, the self-test and the frozen `ab-arms55.sh` (which the `diff` section runs on CI) use only
`shasum`, `perl`, `mktemp -d <template>`, `sed -n`, `awk` without gawk extensions, `wc | tr`, `cmp`, `sleep 0.5`.
Nothing I found is BSD-only.

## GOLDENS re-run

| row | result |
|---|---|
| 1 | stderr `cmp`-IDENTICAL to `wave55-gate/final/ab-drop-L6-U2.refused.txt` (sha256 8cf0f8a7c5a23e1a…), rc 2, stdout 0 B; also with the env unset |
| 2 | the CI differential test: green in all four environments above |
| 3 | frozen (mirror from `git archive HEAD`, blob 13121a32) rc 0, shared rc 0; shared == frozen == vendored, 3110 B, sha256 9890109399b928e8…; also through `--runs-root <CAMP runs> --only-runs-root` with the env unset |
| 4 | same, 3808 B, sha256 28ea03ce35051e61… |
| 5 | by hand (`AB_FROZEN=<copy> AB_DIFF_WAVE=55 AB_CODE_PATHS=<fixture> bash ab-arms.selftest.sh <scratch> ab-arms.sh diff`): rc 0, 9 / 9 as required |
| 5b | the skeptic's `e2e.sh` (extracted from skeptic.md): rc 0/0, 7/7, 7/7; all five records SAME and refs / status same in the three scenarios |
| 6–11 | NOT REPRODUCIBLE as stated (CAMP runs: wave35-webmap, wave54-final, wave55-final, wave55-open, wave56-open) |

Eight further frozen-vs-shared argument sets on local runs (three wave54-final pairs, threshold 0 = 434 899 B,
`--platforms android`, threshold 1, a missing run on either side): stdout, stderr and rc all SAME.
Frozen blob shas (`git rev-parse HEAD:<path>`) equal goldens.json: 13121a32…, 13f84b31…, cd26ecfa…, 69cb409f….

## Hygiene

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: 0 `!!` lines.
  `git ls-files --others --ignored --exclude-standard -- <owned paths>`: empty.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. `git status --short --untracked-files=no`: empty (no
  tracked file modified by anyone). No `tools/titan/runs` or `tools/wpt` in W. No symlink under `fixtures/ab`.
- `grep -nE 'wave[0-9]{2}'`: comment lines only in `ab-diff.mjs` and `ab-arms.sh`. No `runs/wave<digits>-` code line in
  either test. No child `node --test`. `shellcheck -S warning ab-arms.sh`: clean.
- The transcript beside the note: 110 `as required`, 0 `NOT as required` (= the ten pinned counts, 18+2+1+6+19+8+11+11+25+9).
- Note figures checked against the files: ten sha256, six record digests, line counts (159 / 273 / 378 / 503 / 87): all equal.

## Mutations on mirror copies (W untouched; a fresh copy per mutant; control green)

ab-diff (20 mutants, all RED): the four lookup doors and two id rules above; `>=` → `>`; flips-first removed; the
4-place rounding removed; flip labels swapped; one-sided cells dropped; Δ sign; platform filter removed; missing run
exits 1; no-section refusal removed; split at the first `|`; only-exclude / only-include swapped; absent sections
dropped; include checked before exclude; corrupt manifest exits 1.

ab-arms.sh (23 mutants; 16 RED, 7 survive — see m3):

| mutation | guard | result |
|---|---|---|
| `--against` run-id check removed | G4c | RED |
| same-repository guard removed | G6, G6b, G6c | RED |
| pool not given to the hasher | G11 | RED |
| `--only-runs-root` not passed | T6d | RED |
| 0-cell check removed | T6f | RED |
| failing driver no longer sets exit 1 | T6a | RED |
| records-not-verified exits 1, not 7 | T6c, T6d, T6f | RED |
| code-dirty precondition removed | T5b2 | RED |
| run dir without a block no longer refused | P4 | RED |
| MISMATCH / MISSING on the include run no longer refused | AB2 | RED |
| truncate on restore removed | G10 | RED |
| `--run` without a pool no longer refused | G7 | RED |
| pool markers not removed | T1 | RED |
| NOT READ branch removed | T6b, T6b2 | RED |
| ancestor check removed | T5d, D1 | RED |
| existing arm run dir no longer refused | T5i | RED |
| step 7: record sha256 check removed | — | GREEN |
| step 7: HEAD == BASE check removed | — | GREEN |
| step 9: one-block-per-arm check removed | — | GREEN |
| step 9: empty read-out / empty driver copy checks removed (2 mutants) | — | GREEN |
| pre-arm "tree at BASE, clean" stop removed | — | GREEN |
| "build-hashes.txt already has a block" refusal removed | — | GREEN |

## New finding — serious

### P1 — a code-paths file with a mistyped magic word makes the code-dirty check pass: `DRY RUN OK`, exit 0, on a tree with untracked code

`code_dirty()` runs `git status --porcelain … -- <pathspecs>` and reads only its stdout. When a pathspec is invalid
(`:(exlude)*.md`), git dies with `fatal: Invalid pathspec magic`, stdout is empty, and the runner reads that as
"clean". The dry run then prints `DRY RUN OK` and exits 0 with an untracked source file under `runtimes/` in the tree —
the case self-test T5b2 pins as a refusal. `run_arm`'s pre-arm check uses the same function, so `--run` starts the arm
too. git's message does reach stderr, but nothing in the exit code or the verdict line shows it.

This is new with the shared copy, not this round: the frozen runner embedded the list, so there was no file to
mistype. The sister tool already refuses this input (`build-hash.sh`: "git status over the code paths failed", exit 2;
its header cites the same reasoning). `gate-common.test.mjs` does not catch such a line in the default
`code-paths.txt`: it only looks at lines that start with `:(exclude)`.

Bounds, measured: when the include run already has its corpus-launch block (the usual order), the `--against` check
fails closed — `git diff --quiet` also dies, and the runner refuses with exit 2, though with a misleading reason
(`HEAD differs from it in code ()`). The open case is an include run that "has not run yet". With the default hasher
reading the same broken file, the arm then ends as NOT READ, exit 1, after a full device arm.

```bash
# P1 repro — self-contained; everything under mktemp -d; W is only read.
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
S="$(mktemp -d)"; S="$(cd "$S" && pwd -P)"; R="$S/r"; mkdir -p "$S/tmp" "$S/pool"; export TMPDIR="$S/tmp/"; unset AB_ROOT TITAN_DEVICE_POOL_DIR TITAN_RUNS_ROOT
git init -q -b main "$R"; git -C "$R" config user.name p1; git -C "$R" config user.email p1@invalid; git -C "$R" config commit.gpgsign false
mkdir -p "$R/tools/titan/results/wave97-gate" "$R/src"
printf '#!/usr/bin/env bash\nDEFAULT_SECTIONS="css-text"\necho "run-id: $1"\n' >"$R/tools/titan/gate-driver.sh"; chmod +x "$R/tools/titan/gate-driver.sh"
printf 'kill_own_gradle_daemons() { :; }\n' >"$R/tools/titan/own-processes.sh"; printf '== wave97-open\n\n' >"$R/tools/titan/results/wave97-gate/build-hashes.txt"
printf 'a0\n' >"$R/src/a.txt"; git -C "$R" add -A; git -C "$R" commit -q -m base
printf 'a1\n' >"$R/src/a.txt"; git -C "$R" commit -q -am U; U="$(git -C "$R" rev-parse --short HEAD)"
printf 'c\n' >"$R/src/c.txt"; git -C "$R" add -A; git -C "$R" commit -q -m head
printf 'drop-U css-text web %s\n' "$U" >"$S/arms.txt"; printf '#!/usr/bin/env bash\n' >"$S/hasher.sh"
mkdir -p "$R/runtimes"; printf 'stray\n' >"$R/runtimes/StrayLaneFile.kt"          # UNTRACKED code a device run would build
GOOD="$W/tools/titan/fixtures/ab/wave55.code-paths.txt"; sed 's/:(exclude)\*\.md/:(exlude)*.md/' "$GOOD" >"$S/typo.txt"   # one mistyped magic word
for cp in "$GOOD" "$S/typo.txt"; do
  bash "$W/tools/titan/ab-arms.sh" "$S/arms.txt" --root "$R" --wave 97 --code-paths "$cp" --hasher "$S/hasher.sh" >"$S/o.txt" 2>"$S/e.txt"
  echo "rc=$? :: $(grep -E 'DRY RUN OK|^  - ' "$S/o.txt" | cut -c1-120) :: stderr: $(sort -u "$S/e.txt" | cut -c1-70)"
done
```
Got: good file → `rc=2`, `code differs from HEAD (… UNTRACKED …): ?? runtimes/StrayLaneFile.kt`; mistyped file →
`rc=0`, `DRY RUN OK — nothing written; --run would start the 1 arm(s) above`, stderr
`fatal: Invalid pathspec magic 'exlude' in ':(exlude)*.md'`.

Suggested fix: one checked git read of the pathspec up front, as build-hash.sh does
(`CDIRTY="$(code_dirty)" || refuse "git status over the code paths failed: $CODE_PATHS_FILE"`), the same test inside
`run_arm`, and a self-test check beside T5b2.

## New findings — minor

- **m1 — an arm's own MISMATCH never reaches the exit code (inherited; missing from FOLLOW-UPS).** A hasher that prints
  `android  MISMATCH` and exits 1, for an arm that reads android: the runner prints `installed-build read: rc 1 (android
  MISMATCH )`, then `records verified`, `ALL ARMS DONE (exit 0)`. The frozen runner has the same lines, so this is
  parity; but the shared `build-hash.sh` now returns a real rc (1 MISMATCH, 2 refusal) that the runner only echoes. The
  include run's blocks are checked for MISMATCH / `+ uncommitted`; the arm's own block is not. Belongs under FOLLOW-UPS.
- **m2 — the NOT READ line names the wrong cause when the hasher refuses.** A hasher that exits 2 with nothing on stdout
  after the driver did reach attempt 1 → exit 1 (correct class, "no hash read"), block text `NOT READ: the driver never
  reached "attempt 1 starting" (driver rc 0)`. Inherited wording.
- **m3 — seven runner checks have no test** (the GREEN rows above): two of the step-7 restore checks (HEAD == BASE, the
  record's sha256), three of the five step-9 record checks, the pre-arm stop, and the "already has a block" refusal. They are
  second lines of defence, each covered in practice by a neighbour (T3 goes red through either the pre-arm stop or the
  step-7 sha check), and the frozen self-test did not pin them either. The L18 order itself is pinned.
- **m4 — a non-integer `AB_POLL_SEC` aborts the arm loop mid-arm (inherited).** `AB_POLL_SEC=0.5 … --run`: `line 307:
  0.5: syntax error: invalid arithmetic operator`, the loop is abandoned without the restore, `records verified` is
  printed for zero arms, then `TREE NOT AT … ON main at the end`, exit 6, tree left on `wave97-ab-drop-U`. Same
  arithmetic in the frozen runner (line 254). No real wave sets a fraction; validating the two env knobs as integers
  would close it.
- **m5 — ab-diff accepts flag values it cannot use.** `--platforms andriod` or `--platforms ''` → `compared 0 cells`,
  rc 0 (L1; frozen parity; the runner validates platforms and refuses 0 cells); `--platforms 'web, ios'` silently drops
  ios; `-h` is counted as a run ("got 1"); `--threshold -1` makes every cell a mover; a repeated flag keeps its first
  value. 58 runs on malformed run dirs and odd flag sets all exit 0 or 2, none with a stack.
- **m6 — the FOLLOW-UP on the bash catch-all quotes one shell's number.** bash 3.2 here exits 127 on an unbound
  variable (measured); no bash 5 was available here, so the figure on CI is unmeasured and the note should not rest
  on 127. Its reason for deferring held under my runs: 42 odd arms files and flag sets in dry-run and refusal paths
  all exited 0 or 2 and left the scratch repo byte-identical.
- **m7 — self-test cosmetics.** The guard banner still says `G1-G10` (checks run to G12b). The self-test exits with the
  number of failed checks, so two failures exit 2, its own usage code; the driver only tests for 0.
- **m8 — the hasher is not given the runner's `--code-paths`** (the call is fixed by CONTRACT §3). A wave-55 replay
  passing the fixture to the runner leaves `build-hash.sh` on its default file, so the two can read different
  pathspecs. Worth a line under ORCHESTRATOR REQUESTS item 5.
- **m9 — G12's wait is capped at 20 s.** On a host slow enough that the in-arm append has not happened by then, the
  kill lands earlier and every assertion still holds, so the check passes without exercising the truncation. Not a red
  risk; mutant M29 shows the check can fail on a normal host.

## Looked at, not findings

- Integration with the real `build-hash.sh` (copied beside a runner copy; `ADB` / `XCRUN` stubs; a `mktemp` pool):
  the block is recognised (`== wave97-ab-drop-U (A/B arm of wave97: …`), recorded once, serial read from the named pool.
- `--only-runs-root` with a relative `--runs-root` resolves against the cwd; the runner always passes an absolute one.
- An interrupt after the last restore leaves step-8 records in place (L2); a re-run then refuses the arm as already
  recorded, by design.
