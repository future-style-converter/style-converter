# Cross-lane review — lens "Can any tool damage something?"

2026-12-18. Reviewer: write-safety lens, whole toolkit. Nothing in `W` was
edited except this file. `CAMP` was only read (`ls`, `stat`, `find`, and
`cp -cR` clones OUT of it). Every tool run below happened in a scratch
mirror or a throwaway `git init` repo under the session scratchpad / `mktemp`.

Short version

- **1 major defect**: the same-repository guard of `ab-arms.sh` can be
  bypassed in four ordinary ways of starting it; `land-units.sh` closed
  exactly these holes, `ab-arms.sh` did not (S1).
- **1 major incident (not a tool defect)**: the campaign tree's run of
  record `wave55-final` holds a stray symlink created today during this
  toolkit work; `camp-sim.sh` copies it, so a campaign-like mirror contains a
  path that leads back into the real run dir (S2).
- **14 minor items** (listed at the end).
- `land-units.sh`'s guard held in every start mode tried; `--check` and
  `--dry-run` leave a repository byte-identical; the tests write nothing
  into `W`, into a tree's own runs / refs, into `HOME` or the cwd.

---

## S1 (major, lane `ab`) — `ab-arms.sh --run` runs arms in the repo that holds it, without `--live`

CONTRACT.md lines 238-244: the two git tools "refuse (exit 2) when `--root`
has the same `git rev-parse --git-common-dir` as the repo holding the script
unless `--live` is given".

The guard, `tools/titan/ab-arms.sh`:

```
69  SELF="$0"
70  while [[ -L "$SELF" ]]; do ... done
71  HERE="$(cd "$(dirname "$SELF")" && pwd -P)"
...
111 common_dir() { (cd "$1" 2>/dev/null && d="$(git --no-optional-locks rev-parse --git-common-dir 2>/dev/null)" && cd "$d" && pwd -P); }
112 ROOT_COMMON="$(common_dir "$ROOT")"; SELF_COMMON="$(common_dir "$HERE")"
113 if [[ -n "$ROOT_COMMON" && "$ROOT_COMMON" == "$SELF_COMMON" && "$LIVE" != 1 ]]; then
```

Three weaknesses, each of which `land-units.sh` handles (its lines 43-57 and
317: `unset CDPATH`, `${BASH_SOURCE[0]}`, discovery variables cleared for the
holder lookup, fail closed when the holder cannot be found):

1. `$0` instead of `${BASH_SOURCE[0]}`: with `bash ab-arms.sh` found through
   `PATH`, or the script on stdin, `$0` is not the file, `HERE` becomes the
   cwd, `SELF_COMMON` is the cwd's repo (or empty).
2. No `unset CDPATH`: with an exported `CDPATH` holding `.` (or an absolute
   entry) and a relative script path, `cd` prints the directory, `HERE` is
   two lines, `common_dir "$HERE"` fails, `SELF_COMMON` is empty.
3. The holder lookup inherits `GIT_CEILING_DIRECTORIES`: with the tree root
   (or `<root>/tools`) in it, discovery from `tools/titan` stops,
   `SELF_COMMON` is empty; `--root` itself is still found (it IS the root).

An empty `SELF_COMMON` never equals `ROOT_COMMON`, so the test at line 113 is
simply false: the guard does not fail closed.

Reproduced (throwaway repo; `ADB` / `XCRUN` stubs; a stub gate driver; no
device; the pool dir is a scratch dir):

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
T=$(mktemp -d); H=$T/holder; export TMPDIR=$T/tmp; mkdir -p $TMPDIR $T/pool $T/elsewhere
git init -q -b main $H && git -C $H config user.name t && git -C $H config user.email t@invalid && git -C $H config commit.gpgsign false
mkdir -p $H/tools/titan/results/wave97-gate $H/src
cp $W/tools/titan/{ab-arms.sh,build-hash.sh,ab-diff.mjs,gate-common.mjs,score-gate.mjs,code-paths.txt} $H/tools/titan/
printf '#!/usr/bin/env bash\nDEFAULT_SECTIONS="css-text"\n[[ "$*" == *--plan* ]] && exit 0\necho "x: attempt 1 starting"; sleep 1; echo OK\n' > $H/tools/titan/gate-driver.sh; chmod +x $H/tools/titan/gate-driver.sh
printf 'kill_own_gradle_daemons() { :; }\n' > $H/tools/titan/own-processes.sh
printf '== wave97-open\n\n' > $H/tools/titan/results/wave97-gate/build-hashes.txt
echo a0 > $H/src/a.txt; git -C $H add -A; git -C $H commit -q -m base
echo a1 > $H/src/a.txt; git -C $H commit -q -am U; U=$(git -C $H rev-parse --short HEAD)
echo c > $H/src/c.txt; git -C $H add -A; git -C $H commit -q -m head
printf 'drop-U css-text web %s\n' $U > $T/arms.txt; touch $T/pool/provisioned-android
printf '#!/bin/sh\nexit 1\n' > $T/adb; cp $T/adb $T/xcrun; chmod +x $T/adb $T/xcrun; export ADB=$T/adb XCRUN=$T/xcrun AB_POLL_SEC=1
RD="--hasher $H/tools/titan/build-hash.sh --ab-diff $H/tools/titan/ab-diff.mjs --code-paths $H/tools/titan/code-paths.txt"
# control: refused, exit 2, "--root … shares its git repository … pass --live"
bash $H/tools/titan/ab-arms.sh $T/arms.txt --root $H --wave 97 --run --pool-dir $T/pool
# A: default readers, one environment variable
GIT_CEILING_DIRECTORIES=$H bash $H/tools/titan/ab-arms.sh $T/arms.txt --root $H --wave 97 --run --pool-dir $T/pool
# B: exported CDPATH and a relative path
(cd $H && export CDPATH=. && bash tools/titan/ab-arms.sh $T/arms.txt --root $H --wave 97 --run --pool-dir $T/pool $RD)
# C: the bare name found through PATH, from another directory
(cd $T/elsewhere && PATH="$H/tools/titan:$PATH" bash ab-arms.sh $T/arms.txt --root $H --wave 97 --run --pool-dir $T/pool $RD)
# D: the script on stdin
(cd $T/elsewhere && bash -s -- $T/arms.txt --root $H --wave 97 --run --pool-dir $T/pool $RD < $H/tools/titan/ab-arms.sh)
git -C $H reflog; git -C $H status --short; ls $T/pool
```

Expected: A-D refuse like the control (exit 2, nothing changed).

Actual, each of A-D: no refusal; the tool prints

```
=== drop-U: revert <sha>, sections css-text, read platforms web ===
arm tree: <sha>  (Revert "U")
tree restored to <sha> (main), verified
```

and the holder repo has three new reflog entries per run (`checkout -B
wave97-ab-drop-U`, `revert`, `checkout -f main`), new objects, the TRACKED
`tools/titan/results/wave97-gate/build-hashes.txt` appended (`git status`:
` M`), `…/wave97-gate/final/ab-drop-U.{driver.txt,txt}` and
`tools/titan/runs/wave97-ab-drop-U/` created, and the pool marker
`provisioned-android` deleted. Same result with `--root` = a linked worktree
of the holder. With stub readers the run ends `ALL ARMS DONE` exit 0.

Honest limits. The tool does restore the branch and verifies it; nothing is
lost in these runs. In B, C and D with the DEFAULT readers the run stops at
`REFUSED (3)` exit 2 — by accident (the default reader paths are derived
from the same broken `HERE`), not by the guard; route A needs no extra flag.
A real campaign run passes `--live` anyway: the guard protects rehearsals,
self-tests and a mistyped `--root`, which is where it failed.

`land-units.sh`, same attempts and 20 more (real landing attempts, no
`--check`): refused every time (list in "What I ran", section B).

## S2 (major, lane `orchestrator`) — incident: a stray symlink inside the campaign tree's run `wave55-final`; `camp-sim.sh` copies it

Not a defect of any tool; no file in the toolkit creates it. It is real
damage in the tree the contract calls read-only, it is still there, and it
weakens environment 3.

```
$ stat -f "%N | %HT | birth=%SB | link=%Y" $CAMP/tools/titan/runs/wave55-final/wave55-final
…/runs/wave55-final/wave55-final | Symbolic Link | birth=Dec 18 13:39:01 2026 | link=…/trusting-bohr-bd6fbf/tools/titan/runs/wave55-final
$ ls $CAMP/tools/titan/runs/wave55-final
gate-driver  manifest.json  sections  wave55-final      # dir mtime Dec 18 13:39, was Oct 12
```

This is the shape `ln -s <CAMP run> <mirror>/tools/titan/runs/wave55-final`
leaves when the mirror's `runs` (or that entry) is already a link into CAMP:
`ln` follows the directory link and creates the new link INSIDE the real
run. `census/verify3.md` (line 153) mentions it in passing; nobody removed
it. New facts:

- `camp-sim.sh` line 36-39 clones each run with `cp -cR`; the link is copied
  as is, so every campaign-like mirror holds
  `tools/titan/runs/wave55-final/wave55-final -> <the REAL CAMP run dir>`
  (seen in my own clone of the runs: the path is in the file list taken
  before the run). The mirror is therefore not isolated: one path in it
  leads back into CAMP.
- I searched every `ln -s` in `tools/titan/*.test.mjs`, the two self-tests
  and `results/shared-toolkit/**`: none links a single run by name
  (`fs.symlinkSync` / `os.symlink` cannot produce this; only shell `ln -s`
  without `-n` can). I cannot name the command that did it.
- Nothing else in `CAMP/tools/titan/runs` or `CAMP/tools/wpt/refs` is newer
  than 2026-12-18 11:00 (`find … -newermt`): two entries, the run dir and
  the link. Nothing under `CAMP/tools/titan` outside `runs` changed today.

Asked of the orchestrator: have CAMP's owner remove that one link (it is
their tree); make proof scripts that link runs use `ln -sfn` or copy.

---

## What I ran

A. **Inventory of write sites** (read every new non-test file; grep for the
write, rename, delete, git-write and mktemp calls). Result by tool:

| tool | what it writes | target decided by | guard | atomic |
|---|---|---|---|---|
| `land-units.sh` | git index + commits in `--root`; export dir in `$TMPDIR`; `--emit-manifest` file | `--root`, `--manifest` | same-store guard, robust; export dir must be outside the tree | manifest: temp + `mv` |
| `ab-arms.sh` | branch, revert commits, `checkout -f`, `branch -D` in `--root`; `--hashes` append; `ab-<arm>.*` records; pool markers removed | `--root`, `--wave`, `--out`, `--hashes`, `--pool-dir` | same-repo guard, **bypassable (S1)** | records staged in `$TMPDIR` |
| `build-hash.sh` | append to `--out` | `--out` | writability only | append; nothing on a refused run |
| `readout.mjs` | records in `--out` (child stdout, child `--json`) | `--out`, the data file's tools table | identity with inputs + inside its own three runs | in place |
| `lanekit.mjs` | `--json` | flag | symlink, `nlink > 1`, any run, runs roots | in place |
| `cell-census.mjs`, `doc-audit.mjs` | `--json` | flag | this run, section / capture dirs, refs | temp + rename |
| `plan/plan-build.py` | `expectations.json`, `watchlist.txt` in `--out` | `--out` (required) | inputs by `samefile`; staging names with `'x'` | `os.replace` |
| `plan/plan-prose.py --fill` | the plan prose file | `--out` / positional / `<plan dir>/PLAN.md` | inputs by `samefile` | no (line 725) |
| `cells.mjs dump`, `control-check.mjs --json`, `corpus-snapshot.mjs`, `review-sheets.mjs`, `geometry/gate.py --json`, `wave-workflow/render.mjs --out` | the named file / dir | the argument | writability only | in place |

No tool writes to a path it derives from a plan value, a manifest value or
an environment variable alone, with two exceptions that are by design:
`plan-prose --fill --wave NN` (the tree's `wave<NN>-plan/PLAN.md`) and
`geometry/gate.py`, which RUNS the plan's `probe['cmd']` in the tree.

B. **`land-units.sh` guard, real landing attempts** in a throwaway holder repo
with a linked worktree. Refused (exit 2, "shares its git store", nothing
landed): absolute path (root = holder, root = worktree); relative path;
`./name`; bare name from its dir; `bash land-units.sh` through `PATH`; `PATH`
with the exec bit; absolute symlink; relative symlink chain; symlink found
through `PATH` from `/`; through a symlinked directory; sourced; other letter
case; engine inside the linked worktree (both roots); `GIT_DIR` = holder
`.git`; `GIT_DIR` = the worktree's gitdir; `GIT_WORK_TREE`;
`GIT_CEILING_DIRECTORIES`; exported `CDPATH`; `GIT_INDEX_FILE` elsewhere.
Fail-closed exit 2 with another message: stdin, `GIT_DIR` = an empty repo,
`GIT_COMMON_DIR` = an empty dir. Not refused: `GIT_DIR` = a `--shared`
clone of the holder — the known minor m7 (land-units/verify3); I add only
that the holder worktree's FILES are rewritten while the commits go to the
clone. Two of my root-spelling cases (root through a symlink, root with
`..`) were broken by my own harness and are not counted.

C. **`ab-arms.sh` guard, `--run` with stubs.** Refused: absolute path (both
roots); relative path; bare name from its dir; `PATH` with exec bit; absolute
symlink; relative symlink chain; symlinked directory; sourced; other letter
case; engine in the worktree (both roots); the three `GIT_DIR` /
`GIT_WORK_TREE` cases; exported `CDPATH` with an absolute path; root through
a symlink; root with `..` and a trailing slash. **Bypassed: S1 routes A-D**
plus a symlink named `ab-arms.sh` found through `PATH` from `/`.

D. **`--check` / `--dry-run` leave the repo byte-identical.** Engine copies
outside any repo, scratch holder + linked worktree, a stat-dirty index, one
stash. `land-units.sh --check` (both roots, also `--no-revert-dry-runs`) and
`ab-arms.sh --dry-run` (both roots; a two-commit arm): every file of the
common store, the per-worktree gitdir and the working files compared before
and after, plus `stash list` and `worktree list`: identical. No leftover in
`$TMPDIR`; pool dir untouched. SIGTERM / SIGHUP in the middle of `--check`:
exit 143 / 129, no export dir left.

E. **`readout.mjs open` output attacks** in a mirror holding clones of three
real runs and the refs. Refused, nothing written: `--out` inside the current
run, inside a previous run's section, a symlink to the run, symlink + new
sub-dir, other letter case, `..`, trailing slash, dangling symlink into the
run, data `gateDir` inside the run (also with `../`), tools-table `stdout` =
a run manifest, `--json` = a run manifest, a record hard-linked to the data
file, a record symlinked to the watchlist or to a run manifest. Accepted:
minors 2-4. Three read-outs at once on one `--out`: all exit 0, eight
records, byte-equal to a single run (except the echoed `--out` path).

F. **`--json` target matrix** (11 targets: inside the run, a section dir,
through a symlinked dir, other letter case, `..`, file symlink to a
manifest, hard link to a manifest, dangling symlink into the run, another
run, the runs root, the refs tree) against `lanekit cells`, `cell-census
red-square`, `cells.mjs dump`, `control-check`. Results in minors 1, 5, 6.

G. **`plan-build.py`**: six runs at once on one `--out` → five exit 0, one
refused on the taken staging name, output byte-equal to a single run, no
staging file left; a target that is a hard link or a symlink to another
file → the other file is untouched (rename replaces the entry).

H. **`land-units.sh --emit-manifest`**: six at once on one manifest → valid
JSON, no temp left; onto a hard link / symlink of the tables file → the
tables stay intact; `--manifest` == `--tables` and SIGTERM → minors 11, 12.

I. **`build-hash.sh`** (stubs, scratch pool): a refused run (bad
`--code-paths`; unusable `TMPDIR`) creates no `--out` file and leaves no
temp file.

J. **Tests, where do they write.** All 21 new test files, 488 tests:

- CI-like (`TITAN_PYTHON=/nonexistent`, no `TITAN_*`), `HOME`, cwd and
  `TMPDIR` pointed at fresh scratch dirs: 292 pass, 196 skip, 0 fail.
  `git status --short --ignored` of `W` identical before and after (71
  lines); the only files newer than the start are another reviewer's
  (`census/verify3.md`); `HOME` and the cwd stayed empty;
  `/tmp/titan-device-pool` untouched (empty, mtime Dec 17); no symlink at
  the top of `W` or under `tools/`, no `__pycache__`, no `wave56-*` folder.
- Campaign-like (inside my mirror: own `tools/wpt/refs`, own
  `tools/titan/runs` with three real runs, no `TITAN_*`): 478 pass, 10 skip,
  0 fail. List of every file and link under the mirror's `tools/` before and
  after: identical apart from one link I removed myself during the run (the
  copy of S2); no file under runs / refs / results / fixtures newer than the
  start.
- Temp dirs left behind: minor 14.

---

## Minor items (14)

1. **Seven tools do not police where their output lands, while five siblings
   do.** `cells.mjs dump --json|--tsv|--summary` (lines 128-134),
   `control-check.mjs --json` (104), `review-sheets.mjs <outDir>` (280),
   `geometry/gate.py --json` (287), `wave-workflow/render.mjs --out` (295),
   `build-hash.sh --out`, and `plan-build.py --out` as to location. Run in
   the mirror: `cells.mjs dump <run> --json <that run's CSS2 manifest>` exit
   0, manifest replaced by the dump (also through a symlink and through a
   hard link); `control-check.mjs … --json <post run's manifest>` exit 0,
   same; `review-sheets … <run>/sections/CSS2/zz-sheets` exit 0, index
   written in the run; `plan-build.py --out <run>/zz-plan` exit 0;
   `render.mjs --lanes x --out x` exit 0, the lanes file is now the
   generated workflow. (`corpus-snapshot` output == input is already
   cells-snapshot/verify2 minor 10.) The user typed the path each time; the
   point is the uneven rule: lanekit, cell-census, doc-audit and readout
   refuse the same targets with "records never go into a run".
2. **readout: a record name that is a HARD link passes the guard.** `--out`
   dir holding `control-open.json` hard-linked to
   `runs/wave55-open/sections/CSS2/manifest.json`: guard passes, the child
   rewrites the run's manifest in place (sha 85d230bf → 45b99f2f), read-out
   exit 1. Needs a pre-existing hard link named like a record; lanekit's
   `nlink > 1` refusal is the sibling fix.
3. **readout guards only the three runs of its own read-out** (line 347).
   Accepted, exit 0, records written: `--out` inside a third run
   (`runs/wave55-final/gate-of-other`), a new dir in the runs root,
   `tools/wpt/refs/zz-readout`.
4. **readout sees a step's outputs only as `stdout`, the value after
   `--json`, or `{out}/…`** (`stepOutputs`, lines 201-212). A data tools
   table with `cells.mjs dump {cur} --tsv {curDir}/sections/CSS2/zz.tsv`
   wrote into the run.
5. **lanekit `--json` inside `tools/wpt/refs`** is accepted (exit 0, file
   written); every run-side target is refused.
6. **cell-census `--json` inside ANOTHER run or the runs root** is accepted
   (new file written); this run, its sections and the refs are refused.
7. **ab-arms compares an unresolved `$TMPDIR` with the resolved root**
   (lines 250-251, 287-288). `TMPDIR=/tmp/…/<tree>/tmpin` (the `/tmp` →
   `/private/tmp` spelling): `--dry-run` says `DRY RUN OK`; `land-units.sh`
   with the same `TMPDIR` refuses ("lies inside the work tree"; it resolves
   with `pwd -P`, line 322).
8. **ab-arms with `GIT_COMMON_DIR` set** exits 2 but prints raw git
   `fatal:` lines before its one `REFUSED` line.
9. **`geometry/gate.py --json <dangling symlink>`** (probe, lines 112-116):
   the probe creates the link's TARGET and then removes the LINK. Run:
   link → `<run>/sections/CSS2/zz-created-by-probe.json`, a run that is then
   refused for another reason: an empty file is left in the run's section
   dir and the user's link is gone.
10. **`plan-prose.py --fill` rewrites the plan file in place**
    (`open(target, 'wb')`, line 725): a crash mid-write leaves a truncated
    `PLAN.md`. From the code; not run.
11. **`land-units.sh --emit-manifest` with `--manifest` == `--tables`**:
    exit 0, "wrote t.tables", the tables file is now the JSON manifest (the
    input is gone). plan-build and plan-prose refuse this case by `samefile`.
12. **`--emit-manifest` killed mid-way** (SIGTERM, line 304): exit 143 and
    `<manifest>.tmp.<pid>` stays beside the manifest (no signal trap).
13. **`geometry/gate.py`, `geometry/residual_cli.py` and `python -m lanekit`
    write `__pycache__` under `tools/titan` when run without `-B`**
    (`tools/titan/__pycache__`, `geometry/geomlib/__pycache__`,
    `lanekit/__pycache__`); `plan-build.py` and `plan-prose.py` set
    `sys.dont_write_bytecode`. The folders are gitignored; several lane
    notes state "no `__pycache__` under `tools/titan`".
14. **The tests leave 37-39 temp dirs (17 MB) in `$TMPDIR` per full run**:
    `ab-arms-*` ×11, `ab-diff*` ×6-8, `corpus-snapshot-*` ×7, `cells-*` ×5,
    `adjudicate*` ×3 (known, adjudicate/verify2 M9), `watchlist-*` ×2,
    `control-check`, `probe-readout`, `build-hash`. geometry, readout,
    land-units, lanekit, plan and the rest clean up.

## Could not check

- The real device path of `ab-arms.sh --run` and `build-hash.sh` (gate
  driver, adb, simulator): stubs only.
- Environment 1 (`TITAN_RUNS_ROOT` / `TITAN_TREE_ROOT` = CAMP) was not run by
  me. Indirect evidence only: after a day of other agents' runs, nothing
  under CAMP's runs / refs is newer than 11:00 today except S2.
- CI itself (Linux, GNU userland, bash 5): the guard and write checks ran on
  macOS, bash 3.2.57, APFS. `CDPATH`, `$0` and `GIT_CEILING_DIRECTORIES`
  behave the same on bash 5 / Linux git, but I did not run it there.
- Hard-link and letter-case results depend on the file system
  (case-insensitive APFS here).
- Which command created the S2 link.
- `plan-prose.py --fill` variants and minor 10 were read, not run.
- A crash (power loss, SIGKILL) in the middle of an in-place write: reasoned
  from the code, not provoked, except the two signal cases above.
