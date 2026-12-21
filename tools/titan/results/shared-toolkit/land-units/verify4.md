# land-units — closing review after the FINAL fix round (round 4)

2026-12-20. Reviewer run after the builder's "ROUND 4" (`_note.md`). The only file written in W is this one. Every engine
run acted on a throwaway repo under my own `mktemp -d` (the self-test's `git init` repos, or one
`git clone --shared --no-checkout` of W's object store). Every mutant was a copy. Nothing was linked or written under
CAMP. Host: macOS, /bin/bash 3.2.57 (no bash 5 / GNU userland on this host), node v22, git 2.51.

Owned-file digests at the start and the end equal the note's FILES table: `land-units.sh` fa3189bf…,
`land-units.selftest.sh` 0c7cac77…, `land-units.test.mjs` b9191d84…, `wave55.landing.tables` d67a7edd…,
`goldens.json` d7bd10fb…, `README.md` 34bb6a3b….

## 1. Items

### (1) verify3 S1 — a failed freshness scan is ignored → **fixed**

The verify3 repro (a `find` shim that lists a vanished `.gone.tmp`, `-print0` form added), on a fresh section-G repo:

| run | before (verify3) | now |
|---|---|---|
| `--check`, note touched, no shim | 1 warning | 1 warning, exit 0 |
| `--check`, vanished path | 0 warnings, "landable" | 1 warning (names `.gone.tmp` and `_note.md`), exit 0 |
| landing, vanished path | exit 0, 3 commits landed | exit 2, "lane files were written less than 120s ago — refusing", commits stay 1 |

Siblings I tried (all lane files backdated, only the planted thing fresh):

1. A real file whose name holds a newline (no shim): `--check` warns, printing `evil\nname.txt`; the landing refuses
   (exit 2, nothing landed).
2. The scan's node killed by SIGKILL (a node shim that kills itself when its script names `LU_SECS`): `--check` and
   the landing both exit 2 with one line "the freshness scan … failed:  — nothing was judged", nothing landed. (The
   message part is empty: minor, wording.)
3. The scan's `find -print0` exits 1 after listing (a shim): the landing exits 2 with one line carrying find's message.

The class ("every child whose output is read as a list or a verdict"): I read every child call in the engine.
`set -o pipefail` is on, so the piped scans (`find | wc`, `find -print0 | node`) carry find's status. The listed calls
are checked: find ×3, grep on `patch:` lines, git ls-files / diff-index / log / rev-parse, pgrep, the plan node, tar,
cp. Unchecked calls I found, none on a plausible input:

- `common_of` (`git rev-parse --git-common-dir … || return 0`): a failing lookup returns empty, and the same-git-store
  refusal is then skipped. I copied the engine INSIDE a scratch repo and used `--root` = that repo: exit 2, refused.
  With a git shim that fails only `--git-common-dir`, `--check` says "landable" and the landing exits 0 with 3 commits
  in the holder. A git that fails this one subcommand while the others work is not a real input (a "dubious ownership"
  git fails `--show-toplevel` first, and that is checked) → minor. The `|| return 0` is there so that an engine
  outside any repo is accepted; for `--root`, which passed `--show-toplevel`, a failure could be exit 2.
- `git cat-file -e HEAD:<path>` (line 592): a failure counts as "not tracked", so the "tracked at HEAD but its first
  patch creates it" error would be skipped. It needs a git that fails on one object → minor.

### (2) verdict-integrity S3 — closed / not-writable stdout → **still-open** (the repro is fixed; a sibling is not)

The repro as written, with the wave-55 tables:

| input | before | now |
|---|---|---|
| `--print-order >/dev/null` | 0 | 0 |
| `--print-order >&-` | exit 1, six lines, "tables are inconsistent" | exit 2, one line "cannot write to stdout (closed or not writable)…" |
| `--print-order 1</dev/null` | exit 1 | exit 2, one line |
| `--emit-manifest >&-` | exit 1 | exit 2, one line, no manifest written |
| `-h >&-` | — | exit 2, one line |

The fix checks only the FIRST write (the banner, in a subshell). Siblings:

1. `--print-order | head -1` (default SIGPIPE): the engine dies of SIGPIPE (pipe status 141) with three stderr lines.
   Conventional and not 0 or 1; this is the known verify3 m4.
2. **stdout breaks after the banner and no signal kills the engine** (SIGPIPE ignored by the parent). The failed
   `echo` leaves bash's buffer, which leaks into later command substitutions. That is the same mechanism the round-4
   comment describes, but it is handled only for the banner. Here the leak reaches `(( $(idx "$h") >= 0 ))` at line
   349, which fails with `root: unbound variable`, and bash 3.2 exits with **status 0**. The trap sees `st=0`
   (`bash -x`); a copy without the trap also exits 0, so the exit-code trap cannot catch it. The same happened in 3 of
   3 runs:

   ```
   S1=<a fresh LU_SELFTEST_ONLY=G scratch>; W=<this worktree>
   A="--tables $S1/plan/wave97.landing.tables --manifest $S1/plan/landing-manifest.json --exp $S1/plan/expectations.json --only L1 --root $S1/r-G"
   ( trap '' PIPE; PATH=$S1/shim:$PATH TMPDIR=$S1/tmp bash $W/tools/titan/land-units.sh $A --check 2>e | head -1 >/dev/null; echo "exit ${PIPESTATUS[0]}" )   # 0
   ( trap '' PIPE; PATH=$S1/shim:$PATH TMPDIR=$S1/tmp bash $W/tools/titan/land-units.sh $A 2>e | head -1 >/dev/null; echo "exit ${PIPESTATUS[0]}" )           # 0, nothing landed
   echo '{}' > $S1/empty-plan.json   # a plan that cannot agree: exit 1 "NOT landable" with stdout open
   ( trap '' PIPE; … --exp $S1/empty-plan.json … --check 2>e | head -1 >/dev/null; echo "exit ${PIPESTATUS[0]}" )        # 0
   ```

   So `--check` exits 0 ("landable") on a plan it would otherwise reject, and the landing exits 0 ("landed") having
   landed nothing, both with a stray bash line on stderr. `--print-order` likewise exits 0, with 34 `write error`
   lines. Reach: it needs a writer that fails without a fatal signal: an ignored SIGPIPE (a wrapper with
   `trap '' PIPE`, a service manager that ignores it), or ENOSPC / EIO on a redirected transcript, which is how wave 55
   recorded its landing (`> landing/land-units.run.txt`). Node, Python's subprocess and the Claude Bash tool restore
   the default SIGPIPE, so the ordinary pipe case is sibling 1. The frozen copy very likely does the same (the no-trap
   copy does), so this is inherited. It contradicts the note's claim that "a stdout that cannot be written" is exit 2
   "in every mode", and it inverts a verdict (1 → 0). A fix that would close it: check every report write, or redirect
   the whole report through one checked writer; at the least `trap '' PIPE` plus a `printf` status check in `err` /
   `warn` / the section echoes, and an exit 0 only after a final checked write.

### (3) forward-use-chain F2, land-units side → **fixed**

- Default: `deliveryContract: pick("deliveryContract", null)` (line 270), unchanged.
- The engine comment (lines 233–237) and `fixtures/land-units/README.md` (lines 13–15) both say that null means "this
  wave states no delivery contract" and that plan-prose reads it as none. plan-prose.py's `conform()` (line 191) maps
  null to its neutral `{}` and is called on the landing manifest (line 847). The two sides agree.
- plan-prose's vendored `fixtures/plan-prose/synthetic/landing-manifest.land-units.json` is byte-identical to what the
  engine writes today from that folder's `landing.tables` (cmp).
- The committed wave-55 manifest still regenerates byte-identical (G1 below).
- R89 pins the default. My mutant `pick("deliveryContract", undefined)`, which drops the key, fails R89.

## 2. Tests, three environments

| environment | result |
|---|---|
| 1 local inputs, run 1 | `# tests 15  # pass 15  # fail 0  # skipped 0` |
| 1 local inputs, run 2 | `# tests 15  # pass 15  # fail 0  # skipped 0` |
| 2 CI-like | `# tests 15  # pass 15  # fail 0  # skipped 0` (the history commits are in this object store; on a depth-1 clone G5/G6 skip) |
| 3 camp-sim | `# tests 15  # pass 13  # fail 0  # skipped 2` (G5/G6: "commit b4f64963… is not in this clone", the stated gitCommitOrSkip reason) |

`# tests` is 15 in all three, and the two environment-1 runs agree.

## 3. Goldens (my own harness, `cmp`)

| # | result |
|---|---|
| G1 | `--emit-manifest` from the wave-55 tables: cmp IDENTICAL to `wave55-plan/landing-manifest.json` (blob b378d575), 34140 bytes, sha256 f7050c387f06728c… |
| G2 | green inside the test runs (all three environments); frozen blob on disk = b1966f33 |
| G3 / G4 | green inside the test runs (all three environments; they need only tracked files) |
| G5 | my own throwaway replay at b4f64963 (lane dirs from fb94a502, backdated, pgrep shim): exit 0, empty stderr; after dropping lines 2–3, cmp IDENTICAL to `check-shared.txt` and to `check-throwaway.txt` (28943 bytes) |
| G6 | the same clone, landing: exit 0, empty stderr, 28 commits; `git log --format=%T%n%B` cmp IDENTICAL to b4f64963..5bbc2a41 (17200 bytes); output cmp IDENTICAL to `land-units.run.txt` after the projection (33396 bytes); final tree 513ff80f on both |

## 4. Hygiene

- `git status --short --ignored -- tools/titan`: no `!!` line at all.
- Nothing under `tools/titan/results/wave5*` is modified (`git status` and `git diff --stat HEAD`: empty).
- No tracked file is modified. `git status --short | grep -v '^?? tools/titan'`: empty. No symlink at the top of W.
- `find $CAMP/tools/titan/runs $CAMP/tools/wpt/refs -newermt <one hour ago>`: empty.
- Forward-use grep: comment lines 8 and 10 only.
- The camp-sim mirror (a `mktemp -u` path in `$TMPDIR`, outside W) is left in place: camp-sim does not remove it, and
  I cannot tell it apart from other agents' mirrors without risking theirs.

## 5. Mutants of the round-4 code (copies, through `land-units.selftest.sh <scratch> <copy>`, section R; baseline 92 / 0)

| mutant | result |
|---|---|
| m01 freshness `find` without `-print0` | caught R67 R74 R82 R87 |
| m02 a vanished file (ENOENT) throws instead of counting as fresh | caught R67 R69 R81 |
| m03 a vanished file counts as NOT fresh (the frozen behaviour) | caught R67–R70 R73 R74 R82 R84 R85 R87 R88 |
| m04 pgrep: any status counts as "no process" | caught R75 R77 |
| m05 a failed index check reads as "nothing staged" | caught R78 |
| m06 grep status 2 on the `patch:` lines accepted | **survived** 92 / 0 (no row makes grep fail on a readable note; minor) |
| m07 banner write unchecked | caught R59 R60 R61 R63 R64 |
| m08 banner checked, but not in a subshell | caught R59 R60 R61 R63 R64 |
| m09 export `tar` status ignored | caught R84 |
| m10 unreadable-note refusal removed | caught R81 |
| m11 `git log` status ignored | caught R80 |
| m12 `deliveryContract` omitted instead of null | caught R89 |
| m13 records-filter (`diff-index -z`) status ignored | caught R82 R87 R88 |
| m14 `git ls-files` (ignored-files scan) status ignored | caught R79 |

13 of 14 caught. The survivor is a fail-closed branch that a real input cannot reach: the STATUS grep on the same note
runs first and errors.

## 6. Callers (environment 2)

| file | result |
|---|---|
| plan-prose.test.mjs | `# tests 22  # pass 1  # skipped 21` (Python skipped by design); with `TITAN_PYTHON=/usr/bin/python3`: 22 / 22 pass, including the F2 forward-use test that feeds land-units' default manifest |
| plan.test.mjs | `# tests 12  # pass 1  # skipped 11`; with python3: 11 pass, 1 skip, 0 fail |
| wave-workflow.test.mjs | `# tests 19  # pass 18  # skipped 1`, 0 fail |

Round 4 broke no caller.

## 7. Sorted

Still open (item 2): stdout that fails after the banner with no fatal signal → exit 0 in `--check` (even on a plan
that cannot agree), in the landing (nothing landed) and in `--print-order`. Inherited mechanism, narrow reach,
verdict-inverting. Commands in section 1 (2).

Minor (4):

- m-a `common_of`: a failed `git rev-parse --git-common-dir` silently skips the same-git-store refusal (shim-only
  trigger).
- m-b `git cat-file -e` at line 592 is unchecked (fail-open for one preflight rule; shim-only trigger).
- m-c The grep status ≥ 2 check on the `patch:` lines is pinned by no row (m06 survived).
- m-d A killed freshness-scan node gives an empty message part ("failed:  — nothing was judged").

Carried over from verify3 and listed in the note's FOLLOW-UPS, not counted again: m1–m4, m6, m7, and the awk passes
over the engine's own temp files.
