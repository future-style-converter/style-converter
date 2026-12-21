# land-units — closing review after the third fix round

2026-12-18. Reviewer run after the builder's "ROUND 3" (note `_note.md`). Nothing owned by the lane and no tracked file was
edited; this file is the only thing written in W. Owned-file digests at the start and at the end of this run equal the
note's FILES table (`land-units.sh` e370eb63…, `land-units.selftest.sh` 635d4ea4…, `land-units.test.mjs` 255e4d61…,
`wave55.landing.tables` d67a7edd…, `goldens.json` d7bd10fb…, `README.md` 8674353b…). Every engine run acted on a throwaway
repo under the session scratch dir (`git init`, or one `git clone --shared --no-checkout` of this repo's object store);
every mutant was a copy. Host: macOS, /bin/bash 3.2.57, node v22.21.0, git 2.51.1. No bash 5 and no GNU userland on this
host (no Homebrew bash / coreutils, Docker daemon down): the GNU path is still unrun; section 6 says what I read for it.

## 1. X1 — verdict: fixed (one sibling of its class is open: S1 below)

The repros of verify2, run again as written on the synthetic wave-97 tables:

| input | round 2 | now |
|---|---|---|
| `chmod 000` tables, `--print-order` | exit 1, two lines (bash's raw line) | exit 2, one line "cannot be read (permission denied)" |
| the plan passed as `--tables` | exit 1 | exit 2, one line "is not a well-formed tables file: …" |
| zero-byte / binary (4 KB of /bin/ls) / CRLF copy | exit 1 | exit 2, one line each ("is empty", "holds NUL bytes", "has CRLF line endings") |
| `--emit-manifest` into a 555 dir | exit 1, two lines | exit 2, one line, nothing left in the dir |
| `--emit-manifest`, node absent from PATH | exit 1, two lines | exit 2, one line "node is not on PATH"; `--print-order` with no node still exits 0 |
| `[MANIFEST]` not JSON | 1 under `--emit-manifest`, 2 under `--check` | exit 2, one line in both modes, no temp file |

Controls (the verdicts did not move): clean `--check` 0; `--print-order` 0; `--emit-manifest` 0 and byte-equal to the
self-test's manifest; an ORDER rule that fired → exit 1 under `--print-order`, `--emit-manifest` and `--check`;
`--check` with a plan that cannot agree → exit 1, "NOT landable"; the landing with a preflight error → exit 1, HEAD unchanged.

The rest of what X1 asked for: the header and the note's CLI block describe 1 as a verdict and 2 as "nothing judged";
R14, R16 and R25 pin 2; the note's DEVIATIONS lists the differences from the frozen copy (I ran two on the frozen copy
in a scratch mirror: `--root` with no commit → frozen exit 1 with three raw `fatal:` lines, shared exit 2 with one line;
`--emit-manifest` with a failing node → frozen 127, shared 2 — the second is pinned inside the G3 test).

Siblings of my own:

1. **Inputs of the wrong kind, other modes** — all exit 2: tables = a directory, a dangling symlink, a FIFO (usage
   refusal); `--exp` = a directory; an unreadable tables file under `--emit-manifest`, `--check` and the landing; a
   one-line tables file; UTF-16; a UTF-8 BOM; `[MANIFEST]` = `null` (exit 2, one line, in both modes); `--manifest` in a
   missing dir; `--root` missing / a bare repo; git absent from PATH.
2. **A child command that fails** — the manifest and plan calls are folded (exit 2, one line). The freshness scan is
   not: its node process dying is ignored and the landing goes on to exit 0. That is S1.

## 2. Tests, three environments

| environment | result |
|---|---|
| local inputs (`TITAN_RUNS_ROOT`, `TITAN_TREE_ROOT` set) | `# tests 15  # pass 15  # fail 0  # skipped 0` |
| CI-like (`env -u … TITAN_PYTHON=/nonexistent`) | `# tests 15  # pass 15  # fail 0  # skipped 0` |
| campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/land-units.test.mjs`) | `# tests 15  # pass 13  # fail 0  # skipped 2` |

`# tests` is 15 in all three. The two skips are G5 / G6 with the stated reason (the mirror has no `.git`, so commit
b4f64963 is absent). The camp-sim mirror was removed afterwards. `lu-*` dirs in `$TMPDIR`: 92 before, 92 after my runs
(more appeared from 18:08 on, while I was writing this, from another session running this test file; none of my processes was alive then).

## 3. Goldens, re-run with my own harness and compared with `cmp`

| # | result |
|---|---|
| G1 | `--emit-manifest` from the wave-55 tables: IDENTICAL to `wave55-plan/landing-manifest.json` (34140 bytes, sha256 f7050c387f06728c…). |
| G2 | Frozen script on disk = blob b1966f33. ORDER 30 rows = lines 106–135, OPTIONAL 2 = 143–144, CONSTRAINTS 27 = 152–178, FORCE_ADD 6 = 93–98: each IDENTICAL. |
| G3 | Frozen copy in a scratch mirror vs the shared engine, my own synthetic L6 repo (other patches and dates than the test's): `--check --only L6` — stdout (3817 bytes), stderr, exit, log, status IDENTICAL. |
| G4 | Same pair, landing: stdout (4673 bytes), stderr, exit, `git log --format=%H%n%T%n%B` (4 commits, ids included), status IDENTICAL. |
| G5 | `--check` replay at b4f64963 in a `git clone --shared --no-checkout` throwaway: exit 0, stderr empty; IDENTICAL to `check-shared.txt` and `check-throwaway.txt` after dropping lines 2–3 (28943 bytes; 2 raw lines differ). |
| G6 | Landing replay: exit 0, stderr empty, 28 commits; `git log --format=%T%n%B b4f64963..HEAD` IDENTICAL to `..5bbc2a41` (17200 bytes); final tree 513ff80f on both; output IDENTICAL to `land-units.run.txt` after the projection (33396 bytes; 32 raw lines differ). |

## 4. Ignored files, per-wave folders, stray paths

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: 0 `!!` lines. `git ls-files --others --ignored
  --exclude-standard` on the lane's paths: empty.
- `git status --short -- 'tools/titan/results/wave5*'` and `git diff --stat HEAD -- …`: empty; no file there newer than
  the start of this run; no `wave56-*` path, no `tools/titan/runs`, no `tools/wpt`, no top-level symlink in W.
- No tracked file is modified anywhere in W. `git status --short | grep -v '^?? tools/titan'`: empty.
- Forward-use grep: comment lines 8 and 10 only. No code line of the test file spells a wave run path. `bash -n` ok.

## 5. Mutants of the round-3 code (copies, through the tracked self-test or `LAND_UNITS_ENGINE`)

| mutant | result |
|---|---|
| the trap lets an unplanned status through unchanged | caught: R50 R51 |
| the trap keeps exit 2 but drops its one line | caught: R50 R51 |
| the trap no longer passes exit 3 (a mid-landing stop becomes 2) | caught: B1 B4 |
| the trap no longer passes exit 70 | caught: B24 |
| a failed `--emit-manifest` prints "wrote" and exits 0 | caught: R25 R26 R48, and the G3 test (expected 2, actual 0) |
| a failed `--emit-manifest` leaves its temp file | caught: R26, and the G3 test ("left a file") |
| a failed `--emit-manifest` exits 1 as a marked verdict | caught: the G3 test (expected 2, actual 1) |
| the `--emit-manifest` line drops the child's message | caught: the G3 test (stderr differs) |
| a landing refused for defects exits 2 instead of the verdict 1 | caught: B10 C15 |
| an ORDER rule that fired exits 2 instead of 1 | caught: B22 |
| an agreeing plan is not counted as a verdict line | caught: 51 rows of A and B |
| node absence refused up front only outside `--emit-manifest` | caught: R49 |
| an unplanned status 1 marked as a verdict at the knob | caught: R50 |
| the freshness scan's child replaced by `false` | caught: A11–A14 (the refusal row; the failure path itself is S1) |
| the child's message not cut to one line (`| head -1` removed, `--emit-manifest`) | **survived**, 61 / 0 — minor, m3 |

14 of 15 caught; the survivor is outside the verdict and the refusals.

## 6. New findings

### Serious

- **S1 — a failed freshness scan is ignored: the landing proceeds and exits 0; `--check` prints "0 warning(s) —
  landable".** `fresh_in` (line 448) pipes `find <lane dir> -type f` into ONE node process that calls `statSync` on
  every listed path. If one path is gone by then (a writer's temp file renamed away between the listing and the stat —
  the case the guard exists for — or a file name holding a newline), node throws, prints nothing more, and the engine
  reads an empty list: `FRESH` stays empty, the refusal "lane files were written less than 120s ago" is skipped, the
  landing commits and exits 0 with a node stack on stderr. Nothing checks the child's status. The frozen copy stats
  file by file and still refuses on the same input, so this is also an unlisted difference from the oracle (introduced
  in round 1 with the node-based mtimes, not in round 3). Measured, same lane dir (note touched now, one listed path
  that no longer exists):

  | engine | landing | `--check` |
  |---|---|---|
  | frozen (scratch mirror) | exit 2, "written less than 120s ago — refusing", 0 new commits | 1 warning |
  | shared | **exit 0, "landed 3 unit commit(s)", 4 new commits** | **0 warnings, "landable"** |
  | shared, without the vanished path | exit 2, refused | 1 warning |

  The note's FOLLOW-UPS mentions the scan ("would print its own stack … Not reachable from any file input"): it does
  not say the refusal is skipped, and it is reachable from a file that disappears or from a newline in a name. Reach is
  narrow (a race of tens of milliseconds, or an odd name), which is why earlier rounds missed it; it is sorted here
  because it is exit 0 on something the engine could not judge, in a safety refusal. A fix that closes it: catch the
  stat error per file and report that file as fresh, and treat a non-zero status of the scan as exit 2.

  Repro (self-contained; the vanished file is simulated by a `find` shim that lists one path that does not exist):

  ```
  W=<this worktree>; S=$(cd "$(mktemp -d)" && pwd -P)
  LU_SELFTEST_ONLY=G bash $W/tools/titan/land-units.selftest.sh $S > /dev/null
  touch $S/r-G/tools/titan/results/wave97-alpha/_note.md
  mkdir $S/fs; printf '#!/bin/sh\n[ "$#" = 3 ] && [ "$2$3" = "-typef" ] && echo "$1/.gone.tmp"\nexec /usr/bin/find "$@"\n' > $S/fs/find; chmod +x $S/fs/find
  A="--tables $S/plan/wave97.landing.tables --manifest $S/plan/landing-manifest.json --exp $S/plan/expectations.json --only L1 --root $S/r-G"
  PATH=$S/shim:$PATH TMPDIR=$S/tmp bash $W/tools/titan/land-units.sh $A; echo "exit $?"          # control: exit 2, refused
  PATH=$S/fs:$S/shim:$PATH TMPDIR=$S/tmp bash $W/tools/titan/land-units.sh $A; echo "exit $?"    # exit 0, landed 2 unit commit(s)
  ```

### Minor

- **m1 (new this round).** `LAND_FAULT_EXIT` is passed through the trap as the engine's own code:
  `LAND_FAULT_EXIT=0 … --check` prints the banner and exits 0 with nothing judged (also with a plan that cannot agree);
  `=3` exits 3. Only a deliberately set variable does it. Refuse the values 0, 2, 3 and 70, or rehearse on a planted
  copy as B24 does.
- **m2 (inherited, line 322).** `TMPDIR` missing or not writable under `--check`: exit 2, but two or three stderr lines
  (bash's `cd:` line, mktemp's line, then the engine's). With `TMPDIR` missing the engine asks for
  `mktemp -d /land-units.XXXXXX` at the filesystem root.
- **m3.** No row pins that a multi-line child message is cut to one line (the surviving mutant; with `[MANIFEST]` =
  `null` the mutant prints 17 stderr lines, the real engine one).
- **m4 (new this round, cosmetic).** `--print-order | head -1`: the trap is now installed from the top, so a broken
  pipe prints three stderr lines, the last "stopped by an unplanned error (status 1) … nothing was judged" (20 of 20
  runs with the wave-55 tables; the engine still dies of SIGPIPE, status 141).
- **m5.** An unreadable lane note or patch under `--check`: exit 1 "NOT landable" (fails closed), with 3 to 11 raw
  grep / awk / shasum lines on stderr and an error count that is noise.
- **m6.** An ORDER row with too few columns leaves through `table_check` with exit 1 ("inconsistent"), also under
  `--print-order`, not with exit 2 ("not a well-formed tables file"). Documented as kept from the frozen copy.
- **m7 (inherited; nothing here sets it).** An exported `GIT_DIR` is trusted. The engine then lands into that repo,
  not `--root`'s (scratch test: `--root` = worktree A, `GIT_DIR` = scratch repo B → B went from 1 to 4 commits, exit
  0). The self-test under an absolute `GIT_DIR` wrote its identity and a "synthetic base" commit into that scratch repo
  and reported 10 / 0: the "is this the scratch repo" check (`rev-parse --show-toplevel`) passes there. Hooks run from
  a linked worktree export an absolute `GIT_DIR`; this repo has no hook and CI exports none. Clearing `GIT_DIR`,
  `GIT_WORK_TREE` and `GIT_INDEX_FILE` at the top of the engine, the self-test and the test's env closes it (the same
  check is the contract's, so other git lanes may share it).
- **m8 (note drift).** `golden-proofs.txt` was not refreshed in round 3: its last re-run line names the verify-round
  engine 4b3dca30…, the engine is now e370eb63….

### Checked, not a finding

- SIGTERM in the middle of a unit: exit 143, the unit's patch left staged — as the frozen copy; the trap does not turn
  a signal death into exit 2.
- The same-git-store refusal after the m1 edit: engine inside a throwaway holder, `--root` = a linked worktree of it →
  exit 2, nothing landed, also with the engine path typed in another letter case.
- A plan that is not JSON (truncated file): exit 1, one `ERROR   plan:` line, "NOT landable" — left as in verify2 and
  listed in the note's FOLLOW-UPS.
- For the GNU / bash 5 path I read every row added this round (R40–R58) and `emitDifference`: `sed 's/$/\r/'`,
  `printf '\000'`, the `nonode` PATH of four symlinks, the root-user branches (same count), the case-volume branch (same
  count), `${BASH_SOURCE[0]:-}` on stdin. I found nothing that must fail there; it has not run there.
