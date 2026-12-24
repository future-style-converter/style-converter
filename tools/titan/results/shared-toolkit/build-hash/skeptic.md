# Lane build-hash — skeptic read (2026-12-18)

Reviewed at W HEAD 919db670; lane files at the digests in `_note.md` FILES
(re-hashed before and after: unchanged). macOS, bash 3.2.57, node 22.21.0,
git 2.51.1. Not run on Linux (no Docker daemon here) — portability is by
reading only. Nothing in W was edited except this file; every mutation ran on
a copy under `mktemp -d`; every `build-hash.sh` run had `TITAN_DEVICE_POOL_DIR`,
`ADB` and `XCRUN` pointed at scratch stubs.

Verdict: no blocking finding. The proofs in the note hold and extend to inputs
the builder did not run. Three major findings (two silent exit-0 paths in
`build-hash.sh`, one group of refusal cases that cannot fail) and five minor.

## What held

- Tests: `build-hash.test.mjs` 10/10 with and without local inputs;
  `watchlist-check.test.mjs` 11/11 local, 8 pass + 3 skip CI-like. `# tests`
  equal in both modes (10 and 11).
- GOLDENS rows 1–3: re-run, `cmp` IDENTICAL, same sha256 as `goldens-run.txt`.
  The pinned 746-line list equals `grep -v -x -F` of the three lines.
- New differential, watchlist-check (frozen wave-52 copy in a scratch mirror
  vs shared): 3 runs (wave55-final, wave55-open, wave54-final) x 5 tracked
  lists (wave55/54/53/52-plan, wave50-gate) = 15 pairs, plus a run given as a
  path (with and without trailing slash), an unknown run, and a synthetic run
  with regex-special / non-ASCII test names, a section without a manifest, an
  empty section, CRLF + BOM list, duplicate lines: stdout and exit code equal
  in every case. Only difference: a missing list (frozen: stack trace, rc 1;
  shared: refusal, rc 2).
- New differential, build-hash (frozen wave-55 copy inside a scratch repo
  whose path contains a space, pool literal rewritten, vs shared): 13
  scenarios — clean, label with `% $ \` " \n *` and non-ASCII, a dirty zoo
  (modified, staged add, staged rename, deletion, names with spaces and
  non-ASCII, untracked nested dir, `*.md`, results/, non-code), ANDROID_SERIAL,
  empty pool, CRLF / blank-first-line pool markers, no asset in either bundle,
  odd file names + a symlink in the .app, an extra file in the container, a
  different installed apk, multi-line adb output, no builds at all, detached
  HEAD. stdout, stderr, appended record and adb argv byte-equal in all 13;
  exit codes differ only as the note says (frozen always 0).
- CLI: both tools through a symlink in `$TMPDIR` with no arguments exit 2 with
  the usage line; every flag without a value exits 2; `--exp`, `--wave`, both
  together, unknown flags, bad `--root` (missing, not a repo, a subdirectory,
  a `.git` dir), missing `--code-paths`, missing `--out` dir all exit 2 with
  empty stdout. Relative and chained symlinks to `build-hash.sh` resolve.
- Write discipline: a copy of `build-hash.sh` run with `--out` changed nothing
  in the repo it read (`.git/index` included, with stat-dirty files), nothing
  beside itself, nothing in the pool, left no temp file; `--out` == stdout.
  `git status --short -- 'tools/titan/results/wave5*'` empty afterwards.
- Never reaches CI: no `!!` line under tools/titan; no symlink under the two
  fixture dirs; no code line spelling `runs/wave<digits>-`; no `node --test`
  spawn; no RegExp built from input in the tools.
- Forward use: `grep -nE 'wave[0-9]{2}'` hits build-hash.sh:33 and
  watchlist-check.mjs:15 only, both comment lines.
- Mutations (on a mirror copy, digest verified after each restore): all ten
  build-hash tests and all eleven watchlist-check tests were made to fail
  (7–9 need the local runs), including the note's B1, B4, B6, B9, B9b, B10,
  W1, W5b and W7.

## Findings

Setup used by S1 and S2 (scratch repo where built == installed):

```bash
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
T=$(mktemp -d); R=$T/repo; APKD=$R/apps/android-harness/app/build/outputs/apk/debug
APP=$R/apps/ios-harness/build/Build/Products/Debug-iphonesimulator/StyleConverterTest.app
mkdir -p $R/runtimes $APKD $APP $T/pool $T/stubs $T/outdir
git -C $R init -q -b main; git -C $R config user.name s; git -C $R config user.email s@example.invalid; git -C $R config commit.gpgsign false
echo 'build/' > $R/.gitignore; echo a > $R/runtimes/a.kt; git -C $R add -A; git -C $R commit -q -m base
echo apk > $APKD/app-debug.apk; echo plist > $APP/Info.plist
printf '#!/bin/sh\necho "%s  /data/app/base.apk"\n' "$(shasum -a 1 < $APKD/app-debug.apk | cut -d' ' -f1)" > $T/stubs/adb
printf '#!/bin/sh\necho "%s"\n' "$APP" > $T/stubs/xcrun; chmod +x $T/stubs/adb $T/stubs/xcrun
bh() { TITAN_DEVICE_POOL_DIR=$T/pool ADB=$T/stubs/adb XCRUN=$T/stubs/xcrun bash $W/tools/titan/build-hash.sh "$@"; }
echo edit >> $R/runtimes/a.kt; echo new > $R/runtimes/new.kt     # dirty in code
printf 'runtimes\n:(exclude)*.md\n' > $T/good.txt; printf 'runtimes\n:(exlude)*.md\n' > $T/typo.txt
```

### S1 (major) — a failed `git status` is read as "clean": dirty tree recorded as clean, exit 0

```bash
bh L --root $R --code-paths $T/good.txt | head -3      # control
bh L --root $R --code-paths $T/typo.txt; echo "rc=$?"
```

Control prints `… HEAD cbd8d26 + uncommitted code changes (tracked or untracked)`
and the two files. With one mistyped magic word in the code-paths file git
dies (`fatal: Invalid pathspec magic 'exlude'`, stderr only), `DIRTY` is
empty, and the block says `== L — … — HEAD cbd8d26` with android MATCH, ios
MATCH, rc=0. build-hash.sh:130 never checks git's exit status. The frozen copy
had the same unchecked call but an embedded list that could not be malformed;
the list is now a hand-edited shared file (and the note asks for more lines in
it). Under `ab-arms.sh:295` stderr goes to a stage file, so the arm prints
`rc 0 (android MATCH ios MATCH)`.

### S2 (major) — a failed `--out` append still exits 0

```bash
bh L --root $R --code-paths $T/good.txt --out $T/outdir > /dev/null; echo "rc=$? files=$(ls -A $T/outdir | wc -l)"
echo earlier > $T/ro.txt; chmod 444 $T/ro.txt
bh L --root $R --code-paths $T/good.txt --out $T/ro.txt > /dev/null; echo "rc=$? record=[$(cat $T/ro.txt)]"
```

Both print rc=0; nothing is appended (`files=0`, `record=[earlier]`); the only
trace is bash's own `Is a directory` / `Permission denied` on stderr.
build-hash.sh:107 checks only that the parent directory exists, and line 150
ignores the result of `cat >>`. Expected: exit 2 (or non-zero) when the record
the caller asked for was not written.

### S3 (major) — three refusal rules of build-hash.sh are not pinned: the cases that name them cannot fail

Mutants on a copy, each leaves `build-hash.test.mjs` at 10 pass / 0 fail:

```bash
mirror() { M=$(mktemp -d); mkdir -p $M/tools/titan/results/wave55-gate $M/tools/titan/fixtures; ( cd $W/tools/titan && cp gate-common.mjs build-hash.sh build-hash.test.mjs code-paths.txt $M/tools/titan/ && cp -R fixtures/build-hash $M/tools/titan/fixtures/ && cp results/wave55-gate/installed-build-hash.sh $M/tools/titan/results/wave55-gate/ ); }
tally() { ( cd $M && node --test tools/titan/build-hash.test.mjs 2>&1 | grep -E '^# (pass|fail)' | tr '\n' ' '; echo ); }
mirror; perl -0pi -e 's/    --\*\)          refuse "unknown flag \$1" ;;/    --*)          shift ;;/ or die' $M/tools/titan/build-hash.sh; tally   # unknown flags silently eaten
mirror; perl -0pi -e 's/ && "\$2" != --\* \]\]/ ]]/ or die' $M/tools/titan/build-hash.sh; tally                                              # a flag taken as another flag's value
mirror; perl -0pi -e 's/ && -n "\$2" && / && / or die' $M/tools/titan/build-hash.sh; tally                                                  # an empty value accepted
```

Why: in test 2 the cases `['L','--json','x']` and `['L','--out','--root',s.R]`
still exit 2 under the mutants, through the trailing token ("unexpected
argument"), and the assertion accepts any `REFUSED — ` message. No case has a
bare unknown flag or an empty value. The real script is right today (checked
by hand); the tests would not notice it stop being right.

### S4 (minor) — more behaviours with no pin (surviving mutants, same `mirror` / `tally`)

```bash
mirror; perl -0pi -e 's/ADB="\$\{ADB:-\$\{ANDROID_HOME/ADB="\${NOPE:-\${ANDROID_HOME/ or die' $M/tools/titan/build-hash.sh; tally   # $ADB ignored
mirror; perl -0pi -e 's/XCRUN="\$\{XCRUN:-xcrun\}"/XCRUN=xcrun/ or die' $M/tools/titan/build-hash.sh; tally                       # $XCRUN ignored
mirror; perl -0pi -e 's/ \| tr -d .\\r.\)"/)"/ or die' $M/tools/titan/build-hash.sh; tally                                        # CR not stripped
mirror; perl -0pi -e 's/^trap .*EXIT\n//m or die' $M/tools/titan/build-hash.sh; tally                                             # temp file never removed
mirror; perl -0pi -e 's/UDID="\$\(head -1/UDID="\$(tail -1/ or die' $M/tools/titan/build-hash.sh; tally                           # UDID from the last pool line
```

All five: 10 pass / 0 fail. `ADB` / `XCRUN` are the contract's fixed env
interface and the "stubs only" safety rule, but every test also puts the same
stubs on PATH and under `ANDROID_HOME` (the frozen oracle needs that), which
masks the override. The adb stub's CR sits after the path, which `cut` drops
before `tr` runs. The iOS pool marker has one line. Also: swapping two
adjacent lines of the mirror's `wave55.watchlist-746.txt` fails test 9 locally
but nothing in the CI-like run (test 10 compares sets and counts, not order).

### S5 (minor) — build-hash.test.mjs depends on the developer's global git config

```bash
printf '[core]\n\tabbrev = 12\n' > $T/gitconfig
( cd $W && GIT_CONFIG_GLOBAL=$T/gitconfig node --test tools/titan/build-hash.test.mjs 2>&1 | grep -E '^not ok|^# (pass|fail)' )
```

Tests 3, 7 and 8 fail (7 pass / 3 fail). The test's `head()` helper runs git
with the caller's config; the script runs with `HOME` = the scratch dir. CI
has no global config, so CI is green; a developer with `core.abbrev` set is
not.

### S6 (minor) — the run-not-found refusal does not say what was searched, and no record pins its wording

```bash
( cd $W && env -u TITAN_RUNS_ROOT node tools/titan/watchlist-check.mjs --run no-such-run --watch tools/titan/results/wave55-plan/watchlist.txt; echo "rc=$?"
  GIT_OPTIONAL_LOCKS=0 git grep -n 'run dir not found' -- tools/titan/results )
```

Prints `watchlist-check: run dir not found for no-such-run`, rc=2. The only
tracked hit is the frozen script's source line; no committed record contains
it. CONTRACT §2 keeps a recorded line byte for byte and gives `requireRun()`
wording (every root named) to refusals no record pins. The note calls it "the
per-wave refusal line … kept byte for byte".

### S7 (minor) — watchlist-check: stack trace and exit 1 (the "unmatched" code) on malformed inputs

```bash
mkdir -p $T/ok/sections $T/bad/sections/css-a; echo '{not json' > $T/bad/sections/css-a/manifest.json; echo 'x.html' > $T/l.txt
( cd $W; node tools/titan/watchlist-check.mjs --run $T/bad --watch $T/l.txt; echo "rc=$?"
  node tools/titan/watchlist-check.mjs --run $T/ok --watch $T; echo "rc=$?" )
```

A corrupt `manifest.json` → `SyntaxError` stack, rc=1. `--watch <directory>` →
`EISDIR` stack, rc=1 (the existence check passes for a directory). Same for a
run whose `sections` is a file (`ENOTDIR`) and a manifest that is JSON `null`
(`TypeError`). The first matches the frozen copy; exit 1 is documented as
"some line unmatched".

### S8 (minor) — an empty or comment-only watchlist passes

```bash
( cd $W && node tools/titan/watchlist-check.mjs --run $T/ok --watch /dev/null; echo "rc=$?" )
```

Prints `… watch-lines=0 …` then `  unmatched 0`, rc=0 — the exact line the
read-out is told to look for. Same as the frozen copy; no record pins it.

### Smaller observations (not filed)

- `build-hash.sh -h` is taken as the label `-h` and runs the whole read
  against the default root.
- With neither `HOME` nor `ADB` nor `ANDROID_HOME` set the script dies at line
  113 (`HOME: unbound variable`), rc=1, no block.
- A code-paths line with a trailing comment (`runtimes # engines`) is one
  pathspec that matches nothing, so that path silently leaves the dirty check
  — the same reading as `readCodePaths()`, by design of the shared file.
- `--runs-root <dir>` that lacks the run falls through to the other roots
  without a word (contract order; the header prints only the basename).

## Commands for the checks above

```bash
cd $W; export CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
# 1. tests, both modes
for f in build-hash watchlist-check; do
  TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/$f.test.mjs | grep -E '^# (tests|pass|fail|skipped)'
  env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/$f.test.mjs | grep -E '^# (tests|pass|fail|skipped)'
done
# 2. golden rows 1-3
export TITAN_RUNS_ROOT=$CAMP/tools/titan/runs; O=$(mktemp -d)
node tools/titan/watchlist-check.mjs --run wave55-open  --watch tools/titan/results/wave54-plan/watchlist.txt > $O/1; cmp $O/1 tools/titan/results/wave55-gate/watchlist-check.wave55-open.txt
node tools/titan/watchlist-check.mjs --run wave54-final --watch tools/titan/results/wave54-plan/watchlist.txt > $O/2; cmp $O/2 tools/titan/results/wave54-gate/watchlist-check.wave54-final.txt
node tools/titan/watchlist-check.mjs --run wave54-final --watch tools/titan/fixtures/watchlist-check/wave55.watchlist-746.txt > $O/3; cmp $O/3 tools/titan/results/wave55-plan/watchlist-check.wave54-final.out.txt
# 3. watchlist-check differential on other runs / lists (scratch mirror)
M=$(mktemp -d); GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan/score-gate.mjs tools/titan/results/wave52-plan/watchlist-check.mjs | tar -x -C $M; ln -s $CAMP/tools/titan/runs $M/tools/titan/runs
for run in wave55-final wave55-open wave54-final; do for wl in wave55-plan wave54-plan wave53-plan wave52-plan wave50-gate; do
  L=$W/tools/titan/results/$wl/watchlist.txt
  ( cd $M && RUN=$run WATCH=$L node tools/titan/results/wave52-plan/watchlist-check.mjs > $O/f; echo $? > $O/frc )
  node tools/titan/watchlist-check.mjs --run $run --watch $L > $O/s; echo $? > $O/src
  cmp $O/f $O/s && cmp $O/frc $O/src && echo "SAME $run $wl rc=$(cat $O/src)"
done; done
# 6/7. write discipline and CI reach
GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'
GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'
find tools/titan/fixtures/build-hash tools/titan/fixtures/watchlist-check -type l
grep -nE "runs/wave[0-9]+-|'runs', *'wave[0-9]+-" tools/titan/build-hash.test.mjs tools/titan/watchlist-check.test.mjs
grep -nE 'wave[0-9]{2}' tools/titan/build-hash.sh tools/titan/watchlist-check.mjs
```

The build-hash differential harness (13 scenarios) built, per scenario, a
`git init` repo under a scratch dir, a zip apk, a .app and its container
copy, stubbed `adb` / `xcrun` / `date`, copied the frozen script to
`<repo>/tools/titan/results/wave55-gate/` with `sed
"s#/tmp/titan-device-pool#$POOL#g"` (count asserted = 2), ran it with the
label only, then ran the shared script with `--root <repo> --code-paths
fixtures/build-hash/wave55.code-paths.txt --out <file>` and compared with
`cmp`.
