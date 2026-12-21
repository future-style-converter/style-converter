# Lane build-hash — third closing verification (2026-12-18)

Independent re-run of `verify2.md` (X1, plus the ab lane's P1 class in
`build-hash.sh`) against the lane files at the digests in `_note.md` FILES.
Re-hashed before and after: `build-hash.sh` 9cc1296e…, `build-hash.test.mjs`
8e670280…, `watchlist-check.mjs` cf82494a…, `watchlist-check.test.mjs`
a903e3c0…, the six fixture files — every digest matches the note. W HEAD
919db670. macOS, bash 3.2.57, node 22.21.0.

**Not run on Linux.** No Linux host here: the container client is installed,
its daemon is not running, and I did not start it. No GNU userland and no
bash 5 on this machine either. Everything said below about ubuntu is from
reading the code plus one simulation (described under X1), not from a run.

Nothing in W was written except this file. Every mutation ran on a copy under
`mktemp -d` (the camp-sim mirror, and a second plain copy of `tools/titan`);
both were removed at the end. Every `build-hash.sh` run had
`TITAN_DEVICE_POOL_DIR`, `ADB` and `XCRUN` pointed at scratch stubs. No git
write in W, no device, CAMP only read (camp-sim clones it).

Result: **X1 is fixed, and no wrong behaviour was found in either tool.**
Tests, goldens and the ignored-files check hold in all three environments.
Two test gaps are reported as serious because the review rule says a
surviving mutant of a core verdict or of a safety refusal is serious (G1,
G2); in both the tool itself gives the right answer on the input. Eight minor
findings (m1–m8).

## Verdict

| id | verdict | what I ran and saw |
|---|---|---|
| X1 (test portable, tool the same on Linux) | fixed | `watchSource()` maps `-`, `/dev/stdin`, `/dev/fd/0` to file descriptor 0, so the list is read from the descriptor and never re-opened by name. Over node's socket stdin (`spawnSync(…, { input })`, measured `socket true fifo false`): all three names exit 0 with the report. **Linux simulation**: a `--require` preload that makes `fs.readFileSync` / `fs.openSync` throw `ENXIO` for `/dev/stdin`, `/dev/fd/0`, `/proc/self/fd/0` (what the Linux kernel does for a socket): current tool still 0 / 0 / 0; a mirror that opens by name (round-2 behaviour) gives `REFUSED — could not finish: Error: ENXIO … open '/dev/stdin'`, exit 2 — so the simulation does detect the old defect. N4 not weakened: shell pipe on `/dev/stdin` and on `-` rc 0; `<(…)` rc 0; a `mkfifo` path is read; `< file` with `/dev/fd/0` rc 0; golden row 1 fed through a pipe under each of the three names is byte-identical to the record; a 3 MB list over the socket and over a pipe is read whole; an empty pipe, `/dev/null` and a closed stdin are `watchlist has no watch line`, exit 2; a piped list with an unmatched line exits 1. My mirror mutants: `-` dropped from the names → test 4 fails; isFile guard back → tests 2 and 4 fail. |
| X1 (P1 class in build-hash.sh) | fixed (no change was needed) | Scratch repo with a DIRTY code file. Typo'd `:(exlude)` → git's message + `REFUSED — git status over the code paths failed`, rc 2, 0 bytes stdout, 0 adb calls. Siblings of my own, same dirty tree: a corrupt `.git/index` → rc 2 (`index file smaller than expected` + REFUSED); a branch ref pointing at a missing object → rc 2 (`bad object HEAD` + REFUSED); `GIT_DIR=/nonexistent/.git` leaked from the caller → rc 2; `.git/objects` mode 000 → rc 2; git absent from PATH → rc 2. None printed a block, none reached adb. Mirror mutants: status failure hidden and read as clean (`2>/dev/null … \|\| DIRTY=""`) → test 2 fails; the HEAD refusal replaced by `\|\| true` → test 2 fails. One sibling does read clean: m6. |

## Tests (three environments)

```
                           build-hash.test.mjs                      watchlist-check.test.mjs
1 local inputs             # tests 10 # pass 10 # fail 0 # skipped 0   # tests 11 # pass 11 # fail 0 # skipped 0
2 CI-like                  # tests 10 # pass 10 # fail 0 # skipped 0   # tests 11 # pass 8  # fail 0 # skipped 3
3 campaign-like (camp-sim) # tests 10 # pass 10 # fail 0 # skipped 0   # tests 11 # pass 11 # fail 0 # skipped 0
both files in one run:  1: 21 / 21 / 0 / 0     2: 21 / 18 / 0 / 3     3: 21 / 21 / 0 / 0
```

`# tests` is 10 and 11 in all three. The three skips are the local-run
goldens, each with its reason. Registration is static (10 and 11 top-level
`test(`, no `describe`, no subtest).

Also green, CI-like, 21 / 18 / 0 / 3 each: another cwd with absolute test
paths; no git identity (`HOME=<empty> GIT_CONFIG_GLOBAL=/dev/null
GIT_CONFIG_NOSYSTEM=1 LC_ALL=C`); a caller's global git config with
`core.abbrev=12`, `status.showUntrackedFiles=no`, `status.short`,
`status.branch`, `init.defaultBranch=trunk`; `env -i PATH HOME`; `umask 077`;
three runs at once. With local inputs and stdin closed: 21 / 21. In the
mirror, every stub rewritten to `#!/bin/dash` (what `/bin/sh` is on ubuntu):
10 / 10.

Read for ubuntu, not run: the `ulimit -f 0` case (ignored SIGXFSZ survives
`exec`; the stubs' own log writes fail quietly behind `2>/dev/null`), the
closed-stdout case (GNU `cat` fails on its start-up `fstat` of fd 1, rc 1),
`od -An -c | tr -d ' '` (GNU and BSD both give `\n\n`), `<(…)` for
`--code-paths` and `--watch` (a pipe re-opened through `/proc/self/fd/<n>`,
which Linux allows), `exec 3<` on a mode-000 file as a non-root runner. I
found nothing that should be red.

## Goldens

| row | result |
|---|---|
| 1 | IDENTICAL (cmp) with `wave55-gate/watchlist-check.wave55-open.txt`; rc 0, 49886 bytes, sha256 02659fb7…, stderr empty |
| 2 | IDENTICAL (cmp) with `wave54-gate/watchlist-check.wave54-final.txt`; rc 0, 49887 bytes, sha256 da255158… |
| 3 | IDENTICAL (cmp) with `wave55-plan/watchlist-check.wave54-final.out.txt`; rc 0, 51775 bytes, sha256 3746799b…. Control with the tracked 749-line list differs. `grep -v -x -F` of the three dropped lines over the tracked list is byte-equal to the pinned fixture; `fromSha256` matches (77f5873f…). |
| 4 | DIFFERENTIAL green (watchlist test 6) in all three environments |
| 5 | DIFFERENTIAL green (build-hash test 9) in all three environments |

Rows 1–3 were each run three ways — run found through `$TITAN_RUNS_ROOT`,
through an explicit `--runs-root`, and inside the camp-sim tree through its
own `tools/titan/runs` — nine `cmp`, all identical. Same sizes and sha256 as
`goldens-run.txt`. Oracle blob shas match HEAD and the working files
(`890be6e9…`, `7ff1bb56…`).

## Ignored files, per-wave folders, tracked files, strays

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep -c '^!!'`
→ 0. `git check-ignore -q --no-index` on the ten owned files and five note
files → rc 1 each. `git status --short -- 'tools/titan/results/wave5*'` →
empty. `git status --short | grep -v '^??'` → empty.
`git status --short | grep -v '^?? tools/titan'` → empty. No symlink at the
top of W, no `tools/titan/runs`, no `tools/wpt`, no `wave56-*` path, no
`tools/titan/build-hashes.txt`, no symlink under the two fixture folders.
Forward-use grep hits the two provenance comment lines only. No code line in
either test spells `runs/wave<digits>-`. All re-checked after my last run.

## Mutation

Builder's transcript: 71 rows, none `failed 0`, digests are the current
files'. Mine, on the mirror (baseline 10 / 10 and 11 / 11 before and after;
mirror files byte-equal to W's at the end):

| id | mutant | result |
|---|---|---|
| A1 | build-hash: subshell no longer hands `rc` back (a MISMATCH exits 0) | killed (tests 5, 9) |
| A2 | build-hash: temp-file check asks only "not empty" | **survived** → G2 |
| A3 | build-hash: closed stdout exits with the verdict code, not 2 | killed (test 4) |
| A4 | build-hash: the `rc > 1` half of the temp-file check dropped | survived → m3 (no input tells them apart) |
| A5 | build-hash: `--code-paths` may be repeated | killed (test 2) |
| A6 | build-hash: pathspecs read from the script's stdin, not fd 3 | killed (9 tests) |
| A7 | build-hash: temp-file refusal exits 1 | killed (test 4) |
| A8 | build-hash: held stderr replayed before the temp-file check | killed (test 3) |
| A9 | build-hash: failed `rev-parse --short HEAD` not refused | killed (test 2) |
| A10 | build-hash: git status failure hidden and read as clean | killed (test 2) |
| C1 | watchlist: `main()` opens `/dev/stdin`, `/dev/fd/0` by name again; only `-` reads fd 0 | survived here → m2 (fails under the Linux simulation) |
| C2 | watchlist: exactly one unmatched line exits 0 | killed (tests 4, 6) |
| C3 | watchlist: empty value refused for `--run` only | killed (test 2) |
| C4 | watchlist: a flag may be given twice | killed (test 2) |
| C5 | watchlist: unreadable run reported as a usage error | killed (test 2) |
| C6 | watchlist: the last line of the list is dropped | **survived** → G1 |
| C7 | watchlist: `-` is a path again | killed (test 4) |
| C8 | watchlist: a FIFO / `/dev/fd/<n>` path refused again | killed (tests 2, 4) |
| C9 | watchlist: a list read from fd 0 is never judged unmatched | **survived** → G1 |
| C10 | watchlist: fd 0 read with ONE 64 KiB `readSync` instead of to end of file | **survived** → G1 |

## Serious (by the review rule; both are test gaps, the tools are right)

- **G1 — watchlist-check: what the verdict depends on is not pinned for a
  list on stdin (added this round), nor for a list without a final newline.**
  Test 4 feeds stdin one line that matches and asserts exit 0 and the bytes.
  Nothing in the file feeds stdin an unmatched line, more than one line, or
  any list whose last line has no newline. Three mutants that give a silent
  pass therefore stay green:
  - C9: `printf 'nope.html\n' | tool --watch -` prints the UNMATCHED block
    and exits **0**;
  - C10: a piped list longer than one read is cut short and the rest is never
    checked;
  - C6: `printf 'one.html\nnope.html' | tool --watch -` prints `unmatched 0`,
    exit **0** (also for a file).

  To see it (any of the three; here C9), on a throwaway copy:

  ```
  W=<this worktree>; m=$(mktemp -d); mkdir -p $m/tools; cp -R $W/tools/titan $m/tools/; cp $W/package.json $m/; cd $m
  perl -0pi -e 's/return rep\.unmatched\.length \? 1 : 0;/return rep.unmatched.length && watchSource(opts.watch) !== 0 ? 1 : 0;/' tools/titan/watchlist-check.mjs
  env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/watchlist-check.test.mjs | grep -E '^# (pass|fail)'
  → # pass 8   # fail 0
  ```

  The real tool is right on all three inputs (run: unmatched line through a
  pipe → exit 1; last line without a newline, by file, pipe and socket → exit
  1 with the line listed; row 1's 776-line list through a pipe → identical to
  the record; 3 MB over a socket → read whole). The fix is three assertions
  in test 4: feed the socket and the pipe `LIST` (several lines, one
  unmatched) and expect exit 1 with the same bytes as the file run, and once
  a list with no final newline.

- **G2 — build-hash: the "block not written whole" refusal is pinned only
  for a block of zero bytes.** Test 4 uses `ulimit -f 0`. With the check
  weakened to `[[ ! -s "$BLOCK" ]]` (A2) all 10 tests pass, and that mutant,
  under `trap '' XFSZ; ulimit -f 1` with a block over 1 KiB, prints and
  appends a block cut in the middle of the iOS line and exits **0**.

  ```
  (same throwaway copy)
  perl -0pi -e 's/\[\[ "\$\(tail -c 2 "\$BLOCK" 2>\/dev\/null \| od -An -c \| tr -d \x27 \x27\)" != \x27\\n\\n\x27 \]\]/[[ ! -s "\$BLOCK" ]]/' tools/titan/build-hash.sh
  env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/build-hash.test.mjs | grep -E '^# (pass|fail)'
  → # pass 10   # fail 0
  ```

  The real script is right there: same input → `REFUSED — could not write the
  block to its temp file …`, exit 2, one line, nothing printed, the record
  untouched. Weight: a really full disk gives all or nothing for a block this
  small, so only a byte-granular limit reaches the half-written case. The fix
  is one more case in test 4 (`ulimit -f 1` and a 700-character label).

## Minor

- **m1 — no round ran anything on Linux.** X1 is closed by reading (fd 0 is
  never re-opened by name) and by the ENXIO simulation above. The first CI
  run of `watchlist-check.test.mjs` test 4 and `build-hash.test.mjs` tests 4
  and 7 is the real proof.
- **m2 — on macOS the suite cannot tell C1 from the real code.** The
  stdin-name table checks the exported `watchSource()`, not that `main()`
  uses it; macOS re-opens a socket by name without complaint. Under the Linux
  simulation C1 gives exit 2 for `/dev/stdin` and `/dev/fd/0`, so the socket
  loop has teeth on CI only.
- **m3 — `[[ $rc -gt 1 ]]` in the temp-file check is dead weight.** Dropping
  it (A4) changes nothing on any input I tried (limit 0 and 1, SIGXFSZ
  ignored or not): the `\n\n` check catches each one.
- **m4 — `ulimit -f` without `trap '' XFSZ` gives two stderr lines**, bash's
  own `Filesize limit exceeded: 25 ( emit_block; … )` and then the REFUSED
  line. Exit 2, nothing printed or appended. A full disk raises no signal, so
  only the emulation shows it.
- **m5 — the X1 class is still open in the sibling tool, as a refusal.**
  `build-hash.sh --code-paths /dev/stdin` opens that name (`exec 3<`). With a
  shell pipe it works here (rc 0). With a socket stdin Linux will answer
  ENXIO and the script will say `code-paths file cannot be read`, exit 2,
  where macOS reads the list. Not run (no Linux). No test and no caller pass
  a list that way; the CLI text promises "a pipe / process substitution".
- **m6 — an unreadable directory under a code path reads clean.** `mkdir
  runtimes/hidden; echo x > runtimes/hidden/new.kt; chmod 000
  runtimes/hidden`: git prints `warning: could not open directory
  'runtimes/hidden/': Permission denied`, exits 0, and the header carries no
  `+ uncommitted code changes`. Readable again, the block lists `??
  runtimes/hidden/new.kt`. git's warning does reach stderr. No real tree has
  such a directory.
- **m7 — a non-blocking stdin that has no data yet is refused.** fd 0 set
  `O_NONBLOCK`, the writer one second late: `REFUSED — could not finish:
  Error: EAGAIN: resource temporarily unavailable, read`, exit 2, one line.
  The right exit code, never a partial read; not documented, not pinned.
- **m8 — a `$TMPDIR` with a space turns the build-hash differential red**
  (`TMPDIR="/x/tmp dir"` → 21 / 17 / 1 / 3). The oracle edit pastes the pool
  path unquoted into the frozen script, which then reads `serial=none`. Since
  round 1. Neither CI (`/tmp`) nor this Mac's default has a space.

Checked and fine: `POSIXLY_CORRECT=1`, `bash --posix` and `sh build-hash.sh`
with a mode-000 code-paths file (rc 2, the `cannot be read` line — the failed
`exec 3<` does not end a posix-mode shell silently); a directory, an absent
file, `/dev/null` and a piped `/dev/stdin` as `--code-paths`; `--out` twice
(neither file created); a closed stdout with and without `--out` (rc 2, one
line, record appended whole); stdout open read-only (rc 2); stdin closed (rc
0); all three descriptors closed (rc 2, record appended); CRLF list by file
and by stdin (same bytes); `--run ""` with `RUN` exported, a repeated
`--watch`, `--watch` without a value (each rc 2, exact line); a corrupt
manifest (one line naming the run; the stack only with `TITAN_DEBUG=1`);
`/tmp/titan-device-pool` not created by any run.
