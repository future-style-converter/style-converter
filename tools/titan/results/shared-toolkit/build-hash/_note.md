STATUS: COMPLETE (closing step 2026-12-20: verify4 S-A / S-B closed by tests; SIGPIPE scan of build-hash.sh found no instance — see CLOSING STEP)

# Lane build-hash — note

Built 2026-12-18 in W (HEAD 919db670, branch tooling/shared-gate-toolkit). Two tools:
`build-hash.sh` (from `results/wave55-gate/installed-build-hash.sh`, blob
890be6e9712832d0d9bc20908fcc0e5430370108) and `watchlist-check.mjs` (from
`results/wave52-plan/watchlist-check.mjs`, blob 7ff1bb56d7116853e0e66140b5391da65a162929).

## FILES

Owned files written (sha256; refreshed after ROUND 3, 2026-12-18 ~16:50Z; fixtures unchanged since round 1):

```
9cc1296ee40fae4319434bf4d338399be1a1301c65822985a6845b30c3249114  tools/titan/build-hash.sh            (196 lines)
8e670280e10ea8652a1523c9338d91189e0614b30de7875e66f25f0fcffcf75a  tools/titan/build-hash.test.mjs      (483 lines)
cf82494afa985e4f93c26b18b1aacb4540bcddcc8964bf98332c49b13a365442  tools/titan/watchlist-check.mjs       (134 lines)
a903e3c068b04d75b0184c3f036ac64adb23c731bac8ba823a88c2f675415a47  tools/titan/watchlist-check.test.mjs  (282 lines)
9904bde7f954ae5df741938f1adc3d1729cec87e8f94156b0fd9851aae1991e6  tools/titan/fixtures/build-hash/README.md
cf50d4c3f0dff264317444e3ab663ad862dfa1ef2d42db1f0dbaf844ed6ecde1  tools/titan/fixtures/build-hash/goldens.json
62e8ca76bee4eb970932e3e0f9cf2a6b29670c7b22381fc9e5f22efa46795d28  tools/titan/fixtures/build-hash/wave55.code-paths.txt
c5d38766b66f1d3c84b172ca663f2aed255e1178ab7f77396f5042ed8307a9f1  tools/titan/fixtures/watchlist-check/README.md
954b6b418a37c5de938cba53c919c037a83c4b6a1dec8651461395fd2dab9925  tools/titan/fixtures/watchlist-check/goldens.json
57b6adc79a565d9594d5ca2d51d7a917c6275e0d3bf0bb78032c7158d77771fe  tools/titan/fixtures/watchlist-check/wave55.watchlist-746.txt
```

Beside this note: `goldens-run.txt` (the golden commands, cmp results),
`mutations.txt` (the mutation transcript), `mutations.json` + `mutate.py.txt`
(the mutation list and the runner that applied it to a mirror copy; stored
`.txt` so it is not code).

Fixture sizes: fixtures/build-hash 12 KB, fixtures/watchlist-check 52 KB.

Ignored-files check: `git status --short --ignored -- tools/titan | grep '^!!'` → empty
(no `!!` line at all); `git check-ignore -v --no-index` on every owned file → none ignored (rc 1).

Forward-use grep: `grep -nE 'wave[0-9]{2}' tools/titan/build-hash.sh tools/titan/watchlist-check.mjs`
→ two hits, both comment lines (the provenance lines, :33 and :15).

No file under `tools/titan/results/wave5*-*/` was touched (`git status --short -- tools/titan/results/wave5*` empty).

## CLI

```
build-hash.sh <label> [--out <file>] [--root <dir>] [--code-paths <file>]
  env TITAN_DEVICE_POOL_DIR (default /tmp/titan-device-pool), ADB (default
  ${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb), XCRUN (default xcrun),
  ANDROID_SERIAL (else line 1 of $POOL/provisioned-android).
  Prints the wave-55 block on stdout ALWAYS; appends the same bytes to --out only when given
  (its directory must exist). --root default: the repo holding the script (must be a git work
  tree's top level). --code-paths default: code-paths.txt beside the (symlink-resolved) script.
  Exit 0 both MATCH; 1 any MISMATCH / missing side; 2 usage or refusal (missing label, flag
  without value or with an empty / flag-shaped value, a value flag given twice, unknown flag,
  --exp / --wave, extra positional, bad --root, --root with no HEAD commit, a code-paths file
  that is missing, a directory, unreadable or has no pathspec, a `git status` over the code
  paths that fails (bad pathspec), an --out that one real open-for-append refuses (missing
  dir, directory, read-only file or dir, `name/`, dangling link: `--out cannot be appended to:
  <path>`), a block that cannot be written whole to its $TMPDIR temp file, an append to --out
  that fails afterwards, a stdout that cannot be written (after the append: the record is kept)).
  All refusals happen before any device call, except the last three (one bare REFUSED line).
  The --out probe creates an absent --out empty just before the device calls. --code-paths may
  be a pipe / process substitution (read like a file).

node tools/titan/watchlist-check.mjs --run <id|path> --watch <file> [--runs-root <dir>]
  env RUN / WATCH accepted as fallbacks (a flag wins). Run resolution = gate-common resolveRun
  (path, --runs-root, tools/titan/runs/, $TITAN_RUNS_ROOT). Report bytes = the wave-52 copy's.
  Exit 0 all matched; 1 some unmatched (ONLY that); 2 usage / refusal: a list with no watch
  line (blank / comment only), missing run (requireRun wording naming every root tried — no
  committed record pins the per-wave copy's bare line), and ANY other throw (a list that is
  missing, unreadable or a directory; a corrupt or null manifest; `sections` not a directory)
  through gate-common runMain: one `REFUSED — could not finish: <Error>: <first line>` line, no
  stack; a run whose manifests cannot be read is named in it (`<Error>: run <dir>: …`).
  `--watch -`, `/dev/stdin` and `/dev/fd/0` read file descriptor 0 itself (a pipe, a socket or a
  redirected file, the same on Linux and macOS); `<(…)` and a FIFO path are read like a file.
  --exp / --wave / unknown flags / extra positionals / a value flag given twice / an empty
  --run or --watch value (never replaced by env RUN / WATCH) refused (exit 2).
```

`ab-arms.sh` (ab lane) calls `bash "$HASHER" "<label>" --out "$HASHES" --root "$ROOT"` — this
CLI accepts exactly that.

## GOLDENS

| # | command | expected record | result | CI | local inputs / last green |
|---|---|---|---|---|---|
| 1 | `watchlist-check.mjs --run wave55-open --watch tools/titan/results/wave54-plan/watchlist.txt` | `results/wave55-gate/watchlist-check.wave55-open.txt` | IDENTICAL (cmp) | no | run wave55-open; 2026-12-18 |
| 2 | `watchlist-check.mjs --run wave54-final --watch tools/titan/results/wave54-plan/watchlist.txt` | `results/wave54-gate/watchlist-check.wave54-final.txt` | IDENTICAL (cmp) | no | run wave54-final; 2026-12-18 |
| 3 | `watchlist-check.mjs --run wave54-final --watch tools/titan/fixtures/watchlist-check/wave55.watchlist-746.txt` | `results/wave55-plan/watchlist-check.wave54-final.out.txt` | IDENTICAL (cmp). The input list is RECONSTRUCTED: the tracked wave-55 list minus its 3 post-gate L6 lines (derivation in goldens.json, pinned by a test). Control: the current 749-line list differs in the header + 3 ok rows (goldens-run.txt) | no | run wave54-final; 2026-12-18 |
| 4 | frozen `wave52-plan/watchlist-check.mjs` (copied with score-gate.mjs into a mktemp mirror, `RUN=<dir> WATCH=<list>`) vs `watchlist-check.mjs --run <dir> --watch <list>` | — | DIFFERENTIAL(7ff1bb56, synthetic 2-section run; two lists: one with an unmatched line → exit 1, one all-matched → exit 0): stdout and exit code byte-equal | yes | — |
| 5 | frozen `wave55-gate/installed-build-hash.sh` (copied into a git-init scratch repo at its own relative path) vs `build-hash.sh <label> --root <repo> --code-paths fixtures/build-hash/wave55.code-paths.txt --out <file>` | — | DIFFERENTIAL(890be6e9 with ONE edit: its two `/tmp/titan-device-pool` literals → the scratch pool, count asserted; synthetic repo + stored-zip apk + 3-file .app, stubbed adb/xcrun/date; scenarios match, dirty+mismatch, missing apk): stdout, stderr and the appended record byte-equal. Exit codes differ by design (oracle always 0 — see DEVIATIONS) | yes | — |
| 6 | `installed-build-hash.sh '<label>'` | `results/wave5{2,3,4,5}-gate/build-hashes.txt` | NOT REPRODUCIBLE (live device state and wall-clock timestamps; out of scope per the scope note) | — | — |
| 7 | `RUN=wave54-open|wave53-final … watchlist-check.mjs` | `results/wave54-gate/watchlist-check.wave54-open.txt`, `results/wave54-plan/watchlist-check.wave53-final.out.txt` | NOT REPRODUCIBLE (run dirs absent on this machine; out of scope) | — | — |

`goldens.json`: fixtures/watchlist-check → `"runs": ["wave54-final", "wave55-open"]`, `"commits": []`;
fixtures/build-hash → `"runs": []`, `"commits": []`.

## TESTS

`build-hash.test.mjs` — 10 tests, all Unit/Differential, all CI:
1 usage via temp symlink (exit 2 + usage line); 2 refusals (27 argument sets, 24 as root; each
with its EXACT REFUSED line, nothing on stdout, no stub reached; a read-only --out keeps its
bytes; no refusal creates a dir or `newname`); 3 exact block on a clean tree, stdout only, nothing
beside the script, tree untouched, no temp file left in $TMPDIR, a step's stderr (a warning date
stub) replayed once and the block unchanged; 4 `--out` appends the stdout
bytes, and an --out swapped for a directory by the adb stub mid-run is refused exit 2 with the
block on stdout (post-append check); a block that cannot be written to its temp file (`ulimit -f
0`) is exit 2 with ONE line, nothing printed or appended; a closed stdout is exit 2 with ONE line
and the block appended (round 3); 5 MISMATCH / MISSING exit 1
(4 scenarios); 6 device inputs: ANDROID_SERIAL vs pool marker, line 1 of a 2-line iOS marker,
$ADB / $XCRUN reached while PATH and ANDROID_HOME decoys are not, a bare "<sha>\r" adb answer
matches only through the CR strip, empty pool; 7 dirty check (tracked + untracked listed, `*.md`,
results/ and non-code excluded, a narrow `--code-paths` sees clean, the same list spelled with
CRLF / padding / no final newline / through a process substitution gives the same block); 8 default `--code-paths`
is the file beside the symlink-resolved script; 9 DIFFERENTIAL vs the frozen wave-55 copy (3
scenarios); 10 forward use (made-up wave label + `results/wave97-gate/` record path) + no wave
literal in code.

`watchlist-check.test.mjs` — 11 tests: 1 usage via temp symlink; 2 refusals (8 argument sets,
5 empty-value / repeated-flag sets with env RUN / WATCH set (exact line), 8 unreadable inputs as
non-root (a corrupt / null manifest and `sections` a file each name the run dir, one exact
message each) — corrupt / null manifest, `sections` a file, list a directory,
missing, mode 000, empty and comment-only list: exit 2, no stdout, no stack, one line for the
runMain cases — and the missing-run line naming its roots); 3 report on a synthetic run (Unit);
4 exit 1/0, exact all-matched output, and the same bytes from a list on stdin: `/dev/stdin`, `-`
and `/dev/fd/0` over node's socket stdin, a shell pipe on /dev/stdin, a process substitution;
plus the stdin-name table (Unit); 5 run lookup + env fallback precedence (Unit); 6 DIFFERENTIAL vs the
frozen wave-52 copy (CI); 7–9 local-run goldens (rows 1–3); 10 the pinned 746-line list is the
tracked list minus exactly the 3 lines, in the tracked list's order (committed-record, CI); 11 forward use (made-up
`results/wave97-plan/watchlist.txt` + run `synth-open`) + no wave literal in code.

Both counts:

```
build-hash.test.mjs       local:    # tests 10  # pass 10  # fail 0  # skipped 0
build-hash.test.mjs       CI-like (env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent):
                                    # tests 10  # pass 10  # fail 0  # skipped 0
build-hash.test.mjs       camp-sim: # tests 10  # pass 10  # fail 0  # skipped 0
watchlist-check.test.mjs  local:    # tests 11  # pass 11  # fail 0  # skipped 0
watchlist-check.test.mjs  CI-like:  # tests 11  # pass 8   # fail 0  # skipped 3   (the three local-run goldens)
watchlist-check.test.mjs  camp-sim: # tests 11  # pass 11  # fail 0  # skipped 0
```

Python: none in this lane (no Python tests; interpreter, PIL, numpy not used).

Host tools the build-hash tests use un-stubbed: bash, git, shasum, find/sort/xargs, unzip (if
`unzip` is absent the expected asset line is `android=MISSING`, so the count does not change),
node >= 22.2 (zlib.crc32 for the synthetic apk). Tested on macOS (bash 3.2); not run on ubuntu.

## MUTATIONS

Re-run in full in ROUND 3 (71 mutations, none survived; `mutations.txt` is that round's
transcript; eight earlier rows were re-targeted to the code round 3 rewrote — see ROUND 3). The tables below are the first round's, still true; the skeptic- and
verify-round additions are under SKEPTIC ROUND and VERIFY ROUND (the verify round REPLACED the
skeptic round's B12 / B12b / B12c and W9 / W9b, whose target code was removed). All applied to
COPIES in a minimal mirror under mktemp (runner `mutate.py.txt`, list
`mutations.json`, transcript `mutations.txt`); W files were never edited for a mutation. Each
copy was sha256'd before, after the edit and after restore (all restores verified; full digests
in mutations.txt). Unmutated mirror baseline: 10/10 and 11/11 pass. Every test failed under at
least one mutation; no mutation survived.

build-hash.test.mjs:
- t1 usage — B1 no-label message reworded → failed.
- t2 refusals — B2 top-of-work-tree check removed → failed; B7b `--code-paths` value ignored → failed.
- t3 exact block — B3 serial from the last pool line → failed; B3b pool ignores TITAN_DEVICE_POOL_DIR → failed; B9 asset text drift → failed.
- t4 --out — B4 `>>` → `>` → failed; B4b --out ignored → failed.
- t5 MISMATCH exit 1 — B5 android MISMATCH no longer sets rc → failed; B5b back to the `{…} | …` pipe (rc lost) → failed.
- t6 ANDROID_SERIAL — B6 ANDROID_SERIAL ignored → failed.
- t7 dirty check — B7 `--untracked-files=no` → failed; B9b 2-space indent → failed; B7b → failed.
- t8 default code-paths — B8 default code-paths.txt (mirror copy) loses its fixtures exclude → failed; B8b default = wave-55 fixture → failed; B2b symlink-resolution loop removed → failed.
- t9 DIFFERENTIAL — B3, B3b, B4b, B5, B5b, B7, B9, B9b → failed.
- t10 forward use — B10 code line `OLD_GATE=wave55-gate` → failed (also B3, B3b, B4b, B8b).

watchlist-check.test.mjs:
- t1 usage — W1 bare `argv[1] === pathname` guard instead of isMain → failed (exit 0 through the symlink).
- t2 refusals — W2 (now) missing-run refusal back to a bare line naming no root → failed; W2b unknown flags silently ignored → failed.
- t3 report — W3 padStart(4)→(3) → failed; W3b distinct ignores platform → failed; W6b no trim → failed.
- t4 exit codes — W4 always exit 0 → failed; W3, W3b, W6 → failed.
- t5 run lookup — W5 --runs-root dropped → failed; W5b env RUN wins over --run → failed.
- t6 DIFFERENTIAL — W3, W3b, W4, W6, W6b → failed.
- t7/t8/t9 local goldens — W3, W3b, W6 → each failed (t9 also W7).
- t10 pinned list — W7 a dropped line appended to the mirror's 746-line copy → failed.
- t11 forward use — W8 code line `export const STALE = 'wave55-final'` → failed (also W3, W5, W6).

## DEVIATIONS FROM CONTRACT

- §0 item 5 (forward use "with a synthetic plan … passed by --exp"): neither tool reads a plan,
  and §2 says build-hash and watchlist-check accept neither `--exp` nor `--wave` (both refused,
  tested). The forward-use tests instead drive each tool end to end with every per-wave value
  made up and passed explicitly: label `wave97-open corpus launch (attempt 1)` and record path
  `…/results/wave97-gate/build-hashes.txt` under os.tmpdir(); watchlist
  `…/results/wave97-plan/watchlist.txt` and run `synth-open`.
- build-hash exit code: the frozen copy computes `rc` inside `{ …; } | tee -a`, a subshell, so it
  ALWAYS exits 0 (confirmed: the differential asserts oracle rc 0 on mismatch scenarios). The
  shared script exits 1 on a MISMATCH or missing side, as the frozen header documents. No byte
  of output changes and no record pins the rc (`ab-arms55.sh:257` only echoes it). Mutation B5b
  pins it.
- build-hash output is now written after the block is complete (temp file in this shell, then
  cat + append) instead of streamed through `tee`; the bytes are identical (row 5).
- DIFFERENTIAL oracle edit: the frozen installed-build-hash.sh reads `/tmp/titan-device-pool`
  unconditionally for the UDID; to keep §1 ("nothing reads /tmp/titan-device-pool") its two
  literal occurrences are replaced by the scratch pool in the mirror copy — the only edit, the
  occurrence count is asserted by the test.
- Skeptic round: both tools now refuse (exit 2) inputs on which the frozen copies exited 0 or 1
  (build-hash: failed git read, unwritable --out; watchlist-check: corrupt / null manifest,
  directory, unreadable or empty list) and watchlist-check's missing-run line is the requireRun
  wording. No committed record covers any of these inputs; report / block bytes on valid inputs
  are unchanged (goldens rows 1–3 IDENTICAL, differentials 4–5 green). Inputs that show each
  difference vs the frozen copy: `WATCH=<dir>` (frozen: EISDIR stack, exit 1; shared: exit 2),
  `WATCH=<mode-000 file>` (frozen: EACCES stack, exit 1; shared: exit 2), an empty list (frozen:
  `unmatched 0`, exit 0; shared: exit 2), a manifest `{not json` (frozen: SyntaxError stack, exit
  1; shared: exit 2). A piped list (`/dev/stdin`) is NOT a difference any more (verify N4). The
  differential (test 6) runs only valid inputs, so it does not depend on either behaviour.
- Verify round: build-hash's --out is now refused by one real open-for-append before the device
  calls (`--out cannot be appended to: <path>`); a missing --out file is created empty at that
  point instead of at the append. The frozen copy took no --out (it appended beside itself), so
  no differential input covers it.
- Round 3 (verify2): further differences from the frozen copies, none on an input a committed
  record or a differential covers (goldens rows 1–3 IDENTICAL, differentials 4–5 green, all
  on files and pipes the frozen copies read the same way):
  - watchlist-check `--watch -` reads stdin (frozen: `WATCH=-` → ENOENT stack, exit 1);
    `--watch /dev/stdin` when stdin is a socket (node `spawn({ input })`) on Linux reads it
    (frozen: ENXIO stack, exit 1; on macOS both read it);
  - watchlist-check: a manifest that cannot be read prints one line naming the run
    (`SyntaxError: run <dir>: …`; frozen: a stack, exit 1);
  - watchlist-check: `--run ""` / `--watch ""` and a repeated value flag are refused (the
    frozen copy had no flags; `RUN=""` fell back to its wave-51 default run);
  - build-hash: `bash build-hash.sh … >&-` exits 2 with the block appended to --out (frozen,
    whose `tee -a` appended beside itself: exit 0); a block that cannot be written to the
    $TMPDIR temp file exits 2 with one line (frozen: no temp file, streamed through tee);
    `--out a --out b` and any repeated value flag are refused (the frozen copy took no flags).
- `build-hash.test.mjs` is 483 lines (338 before the skeptic round, 407 before the verify round, 435 before round 3), over the ~300-line target (stub/zip/bundle builders plus
  10 tests); not split, because a test helper module would be a second file outside this lane's
  owned list.

## ORCHESTRATOR REQUESTS

- `tools/titan/code-paths.txt`: add `:(exclude)tools/titan/watchlist-check.mjs` (a reader that
  runs after a gate run; not built into a device run). `build-hash.sh` gets NO exclude line (per
  the contract it stays "code", like ab-arms.sh). `*.test.mjs` and `fixtures/` are already excluded.
- `tools/titan/README.md` rows:
  - `build-hash.sh <label> [--out <file>] [--root <dir>] [--code-paths <file>]` — records whether
    the installed emulator/simulator apps are byte-identical to the built ones (one labelled block
    to stdout, appended to --out). Replaces `results/wave5x-gate/installed-build-hash.sh`.
  - `watchlist-check.mjs --run <id|path> --watch <file>` — every watchlist line must match a scored
    cell ("unmatched 0"). Replaces `results/wave52-plan/watchlist-check.mjs`.
- `tools/titan/fixtures/README.md` rows:
  - `build-hash/` — wave-55 code pathspecs for the differential; everything else is built at test time.
  - `watchlist-check/` — the pinned 746-line wave-55 watchlist (input of
    `wave55-plan/watchlist-check.wave54-final.out.txt`; readout reads it here).
- Doc test counts: +21 tooling tests (10 + 11) — unchanged by the skeptic round (no test added).
- readout lane (stage 2), for information: watchlist-check's missing-run refusal is now the
  requireRun wording (`no run dir with sections/ for "<id>" (tried it as a path, then under: …)`,
  after the usage line), not `watchlist-check: run dir not found for <id>`; exit code still 2.
  Since the verify round, an unreadable list or run is reported by runMain as
  `REFUSED — could not finish: <Error>: <first line> (exit 2; …)` (no usage line); the
  `watchlist not found` / `watchlist is not a file` / `cannot read run` wordings are gone. Exit
  code unchanged (2). build-hash's four --out refusals are now one: `--out cannot be appended to:
  <path>` (exit 2, before any device call).
  Round 3: a manifest that cannot be read now reads `REFUSED — could not finish: <Error>: run
  <dir>: <first line> …`; `--watch -` / `/dev/stdin` / `/dev/fd/0` read fd 0 (a Node caller may
  pass the list with spawn `input:` on Linux too); `--run ""`, `--watch ""` and a repeated value
  flag are usage refusals (exit 2). readout's own exit-code reading is unaffected.

## FOLLOW-UPS

- ab lane: the shared hasher exits 1 on MISMATCH (frozen: always 0). ab-arms.sh only echoes it
  today; if it ever branches on it, an arm with a mismatched install would stop being silent.
- ab lane: when ab-arms.sh passes `--root` but not `--code-paths`, the hasher reads the
  code-paths.txt beside build-hash.sh (not the one in the checked-out arm commit) — by design,
  same rule as the readers beside ab-arms.sh.
- Older build-hash formats (wave 52–54: `git diff --quiet` dirty check over runtimes/apps/converter,
  no asset line, other header wording) get no `--compat`: no reproducible record exists; the
  frozen per-wave copies are the record.
- APK / APP paths and the package id stay built in (relative to --root), as in wave 55; an env
  override was proposed by the map but not by the contract.
- watchlist-check records for wave54-open / wave53-final are not reproducible here (runs absent).
- The local goldens (rows 1–3) have a one-wave shelf life; rows 4–5 are the CI guards.
- (closed in the verify round, N2) the post-append check now has a test: the adb stub swaps
  --out for a directory between the probe and the append. A full disk stays untested (no
  /dev/full on macOS) but takes the same branch.
- build-hash has no top-level catch-all for an unplanned bash failure (exit-code rule). The
  round-2 claim that no input reaches one was wrong (verify2 M1: a failed write of the block's
  temp file); that point is now checked and pinned (ROUND 3). Every failure point now known is
  checked (git reads, code-paths open, mktemp, --out probe, block temp file, append, stdout);
  `set -u` has every variable defaulted. Add a check if a new step is introduced.
- watchlist-check with a CLOSED stdout (`>&-`) still exits 0 with no report, as the frozen copy
  did (verify2 M4): node re-opens a closed fd 0-2 on /dev/null at start-up, so the tool cannot
  tell it from `>/dev/null`. No caller closes it.
- Not run on Linux in any round (no Linux host or running container engine here, and no bash 5
  / GNU userland). The Linux-specific X1 behaviour (ENXIO on /dev/stdin over a socket) is
  closed by construction (fd 0 is read, never re-opened by name) and the test that exercised it
  now passes on macOS through the same code path; it has not been executed on ubuntu.

## SKEPTIC ROUND

Reviewer findings in `skeptic.md` (2026-12-18). Each reproduced first with the reviewer's own
commands; fixes in owned files only; tests re-run in both environments (counts unchanged: 10/10
and 11/11 local, 10/10 and 8 pass + 3 skipped CI-like); goldens rows 1–3 re-run, cmp IDENTICAL,
same sha256 as round 1 (`goldens-run.txt`); differential row 5 green; full mutation list re-run
(`mutations.txt`); ignored-files check empty; no wave5* file touched.

- S1 fixed — repro: typo'd `:(exlude)` gave `fatal: Invalid pathspec magic` + a clean header,
  MATCH/MATCH, rc=0. Now the `git status` and `rev-parse --short HEAD` reads run once before the
  block and are checked: rc=2, git's message kept on stderr, `REFUSED — git status over the code
  paths failed (see git's message above): <file>` (and `--root <dir> has no HEAD commit`), no
  device call. Pinned in t2; mutations B11 (status refusal removed) and B11b (HEAD refusal
  removed) both fail t2. Differential bytes unchanged.
- S2 fixed — repro: --out <dir> and a chmod-444 file both rc=0, nothing appended. Now refused
  (exit 2) before any device call: `--out is a directory, not a file`, `--out is not writable`,
  `--out directory is not writable`; the append itself is checked (exit 2). Pinned in t2 (the
  permission cases only when not root); B12 / B12b / B12c each fail t2. The post-append branch
  is untestable portably (FOLLOW-UPS). [Superseded in the VERIFY ROUND (N2): those three lines
  are now ONE, `--out cannot be appended to: <path>`, from a real open-for-append; the
  post-append branch IS pinned (t4, adb stub swaps --out for a directory).]
- S3 fixed (tests) — repro: the 3 reviewer mutants passed 10/10. t2 now asserts the EXACT
  refusal message per case and adds a bare unknown flag (`--bogus` last), `--out --root <R>`
  (message must be "--out given without a value"), empty values for --code-paths and --root.
  B13 (unknown flag eaten), B13b (flag accepted as a value), B13c (empty value accepted): each
  fails t2. Script unchanged for this finding.
- S4 fixed (tests) — repro: the 5 reviewer mutants passed 10/10; the list-order swap passed CI-like.
  t6 now runs with $ADB / $XCRUN pointing at chosen stubs while the PATH and ANDROID_HOME copies
  are decoys (asserted never reached), a bare `<sha>\r` adb reply, a 2-line iOS marker; t3
  asserts no `build-hash.*` temp file left in $TMPDIR; watchlist t10 compares the pinned list
  with the tracked list in ORDER. B14 ($ADB), B14b ($XCRUN), B14c (CR strip), B14e (UDID last
  line) fail t6; B14d (trap removed) fails t3; W11 (two adjacent pinned lines swapped, run in the
  CI-like env) fails t10.
- S5 fixed — repro: GIT_CONFIG_GLOBAL with core.abbrev=12 → # pass 7 # fail 3. head() now runs
  `git rev-parse --short` with the script's own env (HOME = scratch dir). Same command after:
  # pass 10 # fail 0. (Environment-dependent; shown by the env repro, not a code mutation.)
- S6 fixed — repro: `watchlist-check: run dir not found for no-such-run`, rc=2, no root named;
  `git grep 'run dir not found' -- tools/titan/results` hits only the frozen script's source
  line, so no record pins it. Now requireRun (usage + `REFUSED — no run dir with sections/ for
  "no-such-run" (tried it as a path, then under: …)`), rc=2; t2 pins the roots; W2 (back to the
  bare line) fails t2. Readout informed under ORCHESTRATOR REQUESTS.
- S7 fixed — repro: corrupt manifest SyntaxError stack rc=1; --watch <dir> EISDIR stack rc=1;
  `sections` a file ENOTDIR rc=1; null manifest TypeError rc=1. Now each is one REFUSED line,
  rc=2 (`cannot read run <dir>: <first line>`, `watchlist is not a file: <path>`). Pinned in t2
  (no stdout, no `    at ` stack line); W9 (isFile check removed) and W9b (loadRun errors
  uncaught) fail t2. Report bytes unchanged (goldens IDENTICAL, differential green).
  [Superseded in the VERIFY ROUND (N1/N4): both wordings are gone; every such input is one
  runMain line `REFUSED — could not finish: <Error>: <first line>`, and since ROUND 3 (M6) a run
  that cannot be read is named in it (`<Error>: run <dir>: …`). A list is no longer refused for
  not being a regular file.]
- S8 fixed — repro: `--watch /dev/null` printed `unmatched 0`, rc=0. A list with no watch line
  (empty, blanks, comments) is now refused rc=2 `watchlist has no watch line …` (/dev/null itself
  is refused as "not a file"). Pinned in t2 (empty and comment-only files); W10 fails t2. No
  record has an empty list, so byte identity is unaffected. [Superseded in the VERIFY ROUND
  (N4): /dev/null is now read like any file and refused as `watchlist has no watch line`.]

## VERIFY ROUND

Second reviewer's findings in `verify.md` (2026-12-18): S1–S8 confirmed fixed; new items N1–N4
(the "Checked and fine" closing paragraph lists no defect). Each reproduced first. Fixes in owned
files only. Tests (both environments): build-hash 10/10 local and CI-like; watchlist-check 11/11
local, 8 pass + 3 skipped CI-like — `# tests` 10 and 11 in both. Goldens rows 1–3 re-run: cmp
IDENTICAL, same bytes and sha256 as rounds 1–2 (`goldens-run.txt`); differentials (rows 4–5)
green. Mutation list re-run in full on a mirror: 51 mutations, none survived (`mutations.txt`).
Ignored-files check: 0 `!!` lines. Forward-use grep: provenance comment lines only (:33, :15).
`git status --short -- 'tools/titan/results/wave5*'` empty.

- N1 fixed (already closed by runMain for exit code; class closed in the tool) — repro today:
  mode-000 list → `REFUSED — could not finish: Error: EACCES …`, rc=2 (the shared runMain changed
  after the reviewer ran). The per-shape guards made redundant by that catch-all were DELETED
  (stat / isFile check, the try around loadRun): every unreadable list or run now goes through the
  one runMain catch-all. Test 2 adds a missing list and a mode-000 list (non-root) and asserts one
  line, no stack, exit 2 for each runMain case. Mutants: W9b (runMain bypassed) fails t1, t2, t4…;
  W9c (unreadable run read as "unmatched", exit 1) fails t2.
- N2 fixed — repro: `--out $T/newname/` and a dangling symlink both printed the block, reached
  adb, then `REFUSED — could not append …`, rc=2; the post-append branch was unpinned. Now the
  four predicate pre-checks are replaced by ONE real open-for-append probe (`: >>"$OUT"`) after the
  git reads and before any device call: `--out cannot be appended to: <path>` for a missing dir,
  a directory, `name/`, a dangling link, a read-only file or dir (all pinned in t2, adb never
  reached, nothing created). The post-append check stays and is pinned in t4 by an adb stub that
  swaps --out for a directory mid-run (exit 2, block on stdout, nothing written). Mutants B12
  (probe removed), B12b (probe failure ignored), B12c (probe moved after the device calls) fail
  t2; B15 (append failure ignored) and B15b (its exit 2 dropped) fail t4. FOLLOW-UP removed.
- N3 fixed (tests) — repro: trim-less and last-line-guard-less mirrors passed 10/10. t7 now runs
  the same list spelled `converter\nruntimes\n`, with CRLF, with tab/space padding and without a
  final newline, on a dirty tree, and asserts identical blocks with the dirty marker. Mutants B16
  (trim removed) and B16b (`|| [[ -n "$line" ]]` removed) each fail t7. Script unchanged here.
- N4 fixed — repro: `--watch /dev/stdin` and `<(…)` refused "not a file", rc=2 (frozen: report,
  rc=0). Closed by the N1 deletion: no isFile guard, a pipe is read like a file again. Pinned in t4
  (piped list on /dev/stdin, same bytes, rc=0); W9 (the isFile guard put back) fails t4. No longer
  a difference from the frozen copy (DEVIATIONS updated).
- Note drift corrected: FILES digests / line counts, CLI refusal lists, TESTS argument-set
  counts, MUTATIONS count (46 → 51), the build-hash.test.mjs line count, the stale FOLLOW-UP
  ("no portable way to make the append fail").

## ROUND 3

Third reviewer's findings in `verify2.md` (2026-12-18): X1 serious, M1–M8 minor. Each reproduced
first (macOS, bash 3.2.57, node 22; no Linux host, no bash 5). Fixes in owned files only; no
recorded output changed (goldens rows 1–3 cmp IDENTICAL, same sizes and sha256 as rounds 1–2;
differentials 4–5 green). `goldens-run.txt` refreshed.

- X1 fixed (tool + test) — repro: node `spawnSync(…, { input })` gives the child a socket
  (`isSocket true, isFIFO false`), which Linux refuses to re-open as /dev/stdin (ENXIO). Fix at
  the root, in the TOOL: `--watch -`, `/dev/stdin` and `/dev/fd/0` read fd 0 directly
  (`watchSource()`), so a list on stdin behaves the same on Linux and macOS whatever fd 0 is; any
  other value is a path (`<(…)` / FIFOs still opened like files, N4 kept). Test 4 now feeds the
  list three ways over node's socket, through a real shell pipe on /dev/stdin and through a
  process substitution, and pins the stdin-name table. Mutants R1 (no fd-0 read), R1b
  (/dev/stdin dropped from the names — the Linux case, killed on macOS by the table), R1c (own:
  prefix match) and the re-targeted W9 (isFile guard back) each fail t4. Not executed on Linux
  (FOLLOW-UPS). The ab lane's P1 class in build-hash.sh: every git call's status is checked
  (`rev-parse --show-toplevel`, `status --porcelain` over the code paths, `rev-parse --short
  HEAD`); the typo'd-magic repro gives rc=2 + git's message; X1b (status failure read as clean)
  fails t2. No change needed there.
- M1 fixed — repro: `( trap '' XFSZ; ulimit -f 0; … )` → echo write errors, a garbage block,
  rc=1; bash 3.2 also flushed the unwritten text into the next builtin's output. Now the block is
  written in a subshell (the stale buffer dies with it; rc comes back as its exit status), its
  stderr is held in a second temp file and replayed only on success, and the temp file must end
  in the block's closing "\n\n": else ONE line `REFUSED — could not write the block to its
  temp file …`, rc=2, nothing printed or appended. Pinned in t4 (`ulimit -f 0`); R5 (check
  removed), R5b (own: block in this shell — bash 3.2 leaks into the refusal), R5c (own: stderr
  not held) fail t4; R5d (own: held stderr never replayed) fails t3 (warning date stub); B5b
  re-targeted (subshell rc dropped) fails t5/t9.
- M2 fixed — repro: `--code-paths <(printf …)` and a directory → `code-paths file not found`.
  The file is now opened once for real on fd 3: a process substitution is read like a file
  (t7, same block), a directory is `code-paths is a directory, not a file: <path>` (t2). R6, R6b
  fail; B16b / B7b re-targeted to the fd-3 / once() lines, still fail t7 / t2.
- M3 fixed — repro: mode-000 code-paths → bash's `Permission denied` + `has no pathspec`. Now ONE
  refusal `code-paths file cannot be read: <path>` (t2, non-root); R7 fails t2.
- M4 fixed in part — `--out a --out b` (and any repeated value flag, both tools) is refused
  (t2 each; R8, R3, R3b fail). build-hash with a closed stdout: exit 2 with ONE line, AFTER the
  block is appended to --out (the record is kept); cat's own EBADF line hidden (t4; R9, R9b own
  — check before the append, record lost —, R9c own — two lines — fail). `| head -1` still
  appends the record whole, and build-hash's exit there is still its verdict (1 in the
  scratch repro, which has no built apk), not 2 — measured. watchlist-check
  with a closed stdout is LEFT: node re-opens a closed fd 1 on /dev/null at start-up, so the tool
  cannot see it (FOLLOW-UPS).
- M5 fixed — repro: `RUN=<ok> … --run ""` reported on `<ok>`, rc=0. An empty `--run` / `--watch`
  value is now `REFUSED — --run given an empty value`, rc=2, never replaced by env (t2, with RUN /
  WATCH set). R2 fails t2. My own R2b (`return v || fallback`) is EQUIVALENT — the empty value
  has already thrown one line above, so both spellings agree on every value that reaches it —
  and is not in the committed list. W5b re-targeted (env wins over the flag) fails t2/t5.
- M6 fixed — repro: corrupt manifest → `SyntaxError: Expected property name …`, no file named.
  The loadRun error now carries the run dir, class kept: `REFUSED — could not finish:
  SyntaxError: run <dir>: …` (t2 pins it for the corrupt, null and `sections`-a-file runs). R4
  (prefix removed), R4b (own: class lost) fail t2; W9c re-targeted fails t2.
- M7 fixed (note) — SKEPTIC ROUND paragraphs S2, S7, S8 now carry a bracketed
  "[Superseded in the VERIFY ROUND …]" line with the current wording; nothing else rewritten.
- M8 fixed (test) — the `sections`-is-a-file case now accepts ONE message (`Error: run <dir>:
  ENOTDIR …`, what requireRun + loadRun really give) and is under the one-line assertion; the
  `no run dir` exemption is gone from that loop. Covered by R4.
- Re-targeted earlier mutants (same intent, new code lines): W5b, B5b, B7b, B14d (the trap that
  now covers both temp files — the old one is shadowed, so removing it was equivalent), B12c,
  B16b, W9, W9c. All fail.

Tests (round 3, final digests): build-hash 10/10 in local, CI-like and camp-sim;
watchlist-check 11/11 local, 8 pass + 3 skipped CI-like (the local-run goldens), 11/11
camp-sim; `# tests` 10 and 11 in all three. Also green with no git identity (`HOME=<tmp>
GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1 LC_ALL=C`, CI-like): 21 · 18 pass · 3 skipped.
No Python in this lane (TITAN_PYTHON irrelevant). Test registration still static (10 and 11
top-level `test(`). Mutations: 71 on mirror copies, none survived; W digests verified unchanged
before and after (`shasum -c`). Ignored-files check: 0 `!!` lines. Forward-use grep: the two
provenance comment lines only (build-hash.sh:33, watchlist-check.mjs:15). No `runs/wave<NN>-`
spelling in either test. `git status --short -- 'tools/titan/results/wave5*'` empty; no tracked
file modified; no symlink at the top of W.

## ROUND 4

Fourth reviewer's findings in `verify3.md` (2026-12-18): G1, G2 serious (test gaps; both tools
already right), m1–m8 minor (not in this round's scope; see FOLLOW-UPS below). Both reproduced
first on a mktemp mirror (C9 → watchlist 8 pass 0 fail CI-like; A2 → build-hash 10/10). Only the
two TEST files changed; neither tool changed (build-hash.sh 9cc1296e…, watchlist-check.mjs
cf82494a…, same as round 3), so no recorded byte can move and there is no new documented
difference.

- G1 fixed (test) — watchlist test 4 now pins the VERDICT over stdin and for a list without a
  final newline: three lists (LIST: several lines, one unmatched; a 2-line list with no final
  newline; a 4001-line, >64 KiB list with the unmatched line last) are each run by file (exit 1,
  UNMATCHED line listed; the no-newline one byte-exact), then over node's socket under `-`,
  `/dev/stdin`, `/dev/fd/0` and through a shell pipe under `/dev/stdin` and `-`: exit 1, same bytes
  as the file run. Reviewer mutants C9 (stdin never unmatched), C6 (last line dropped), C10 (one
  64 KiB readSync) and my own C12 (first 4000 lines only), C13 (stdin loses its last line) each
  fail test 4.
- G2 fixed (test) — build-hash test 4 adds two part-way cuts under `trap "" XFSZ; ulimit -f 1`:
  a 700-character label (the cut lands inside the ios line; the test first proves the unlimited
  block is >1024 bytes with the ios line starting before byte 1024) and a label sized so the
  header + android lines end EXACTLY at byte 1024 (the half block ends in one "\n"). Both: exit 2,
  the one REFUSED line, empty stdout, --out untouched. Reviewer mutant A2 (`! -s`) and my own A2c
  (size ≥ 200) fail test 4; my own A2b ("ends in \n") SURVIVED the 700-char case alone — that is
  why the line-boundary case exists — and fails it. A4 (`rc > 1` half dropped, verify3 m3) still
  survives: equivalent on every input tried; left as FOLLOW-UP.
- Class sweep (own files): the code-paths reader's "last line without newline" is already pinned
  (test 7, `nonl.txt`, plus the round-2 mutant); the --out append and the stdout write rely on
  cat's own exit status (no content predicate whose strength could be weakened), pinned by the
  swapped-directory and closed-stdout cases. No other content check in either tool.
- Mutation rows appended to `mutations.txt` (9 rows; 8 killed, A4 equivalent). Mirror removed;
  mirror files byte-equal to W's at the end.

Tests (round 4):
- local inputs: build-hash 10 · 10 pass · 0 fail; watchlist-check 11 · 11 pass · 0 fail
- CI-like:      build-hash 10 · 10 pass · 0 fail; watchlist-check 11 · 8 pass · 0 fail · 3 skipped (the local-run goldens)
- camp-sim:     build-hash 10 · 10 pass · 0 fail; watchlist-check 11 · 11 pass · 0 fail
Also CI-like with no git identity (HOME=<tmp>, GIT_CONFIG_GLOBAL=/dev/null, GIT_CONFIG_NOSYSTEM=1,
LC_ALL=C): 21 · 18 pass · 3 skipped. No Python in this lane. Callers of either tool
(ab-arms, corpus-snapshot, gate-common, plan, readout tests), CI-like: 97 · 84 pass · 0 fail · 13
skipped. Registration still static (10 and 11 top-level `test(`).

Goldens re-run (`goldens-run.txt` refreshed): rows 1–3 cmp IDENTICAL, same bytes and sha256 as
rounds 1–3 (49886 / 02659fb7…, 49887 / da255158…, 51775 / 3746799b…); differentials 4–5 green.

Refreshed digests (fixtures unchanged since round 1):
```
9cc1296ee40fae4319434bf4d338399be1a1301c65822985a6845b30c3249114  tools/titan/build-hash.sh            (196 lines, unchanged)
0fa27f16f12f0f1120bce560454ac1c46c58472bbe4f6bcef0db2508fe8df542  tools/titan/build-hash.test.mjs      (513 lines)
cf82494afa985e4f93c26b18b1aacb4540bcddcc8964bf98332c49b13a365442  tools/titan/watchlist-check.mjs       (134 lines, unchanged)
1b81cefd7f91f26dbc364e344c2e2288e052ba8af1cff9f538ba188926bc1432  tools/titan/watchlist-check.test.mjs  (320 lines)
```
Hygiene: `git status --short --ignored -- tools/titan | grep -c '^!!'` → 0; `git status --short |
grep -v '^?? tools/titan'` → empty; `git status --short -- 'tools/titan/results/wave5*'` → empty;
forward-use grep → the two provenance comment lines only (build-hash.sh:33, watchlist-check.mjs:15);
no `runs/wave<NN>-` spelling in either test; no symlink at the top of W.

FOLLOW-UPS (round 4, from verify3 minors, not fixed here): m1 (nothing run on Linux — first CI run
is the proof), m2 (macOS cannot tell C1 from the real code; only the Linux ENXIO case can), m3 / A4
(`rc > 1` half of the temp-file check is dead weight), m4 (`ulimit -f` without the XFSZ trap gives
bash's own line before REFUSED), m5 (`--code-paths /dev/stdin` over a socket on Linux → refusal),
m6 (an unreadable directory under a code path reads clean; git warns, exits 0), m7 (non-blocking
empty stdin → EAGAIN refusal, exit 2, unpinned), m8 (a `$TMPDIR` with a space breaks the build-hash
differential's oracle edit).

## CLOSING STEP

Closing step (2026-12-20), items from `verify4.md` S-A, S-B, plus the `cross/linux-ci.md` S1 SIGPIPE
scan. Nothing else was touched. Both TOOLS are byte-unchanged (build-hash.sh 9cc1296e…, watchlist-check.mjs
cf82494a…); only the two test files changed, so no recorded output can move.

What changed and why:
- S-A (test gap) — `watchlist-check.test.mjs` test 4 adds two lists, run by file through the CLI:
  (a) one ok line + TWO unmatched lines, one a bare path with no platform token (`zz-none/missing.html`)
  and one with a token (`css-z/nothing.html android`): exit 1 and the exact report, `UNMATCHED (2)` with
  both lines in list order; (b) one ok line + ONE unmatched line with no platform token: exit 1 and the
  exact report, `UNMATCHED (1)`. Before, every CLI case had exactly one unmatched line and it always
  carried a token, so a verdict that fired only for exactly one unmatched line (V6) or ignored token-less
  lines (V7) printed a pass on realistic lists.
- S-B (test gap) — `build-hash.test.mjs` test 4 runs the three temp-file cuts (`ulimit -f 0` with a short
  label; `ulimit -f 1` with the 700-char label; `ulimit -f 1` with the line-boundary label) a second time
  WITHOUT `--out`: each must exit 2 with the one REFUSED line and an empty stdout. Before, all three ran
  with `--out`, so a check guarded by `[[ -n "$OUT" ]]` (H4) passed and printed the half block.
- SIGPIPE class (linux-ci S1: a pipeline under `set -o pipefail` whose reader exits before its writer is
  done) — every pipeline in build-hash.sh was read: :133 `find | sort -z | xargs shasum | shasum | cut`,
  :157/:166 `shasum | cut`, :158 `"$ADB" … | cut | tr`, :167 `unzip -p | shasum | cut`, :179
  `tail -c 2 | od | tr`. Every reader (`sort`, `xargs`, `shasum`, `cut`, `tr`, `od`) consumes its input
  to EOF; none is `head`, `grep -q`, `awk …exit` or similar. The two `head -1` at :130/:131 read a FILE
  argument (no pipe). The `pm path … | head -1 | sed` at :158 is a string run by the DEVICE's shell via
  `adb shell` (not under this script's pipefail; its stderr goes to adb's stderr, sent to /dev/null).
  No instance; no code change.

Mutants (mirror copy of `tools` under my own `mktemp -d`, CI-like env, `TITAN_DEVICE_POOL_DIR` = scratch;
each file sha256 before / mutated / restored, first 16 hex):
| id | mutant | result |
|---|---|---|
| V6 | `return rep.unmatched.length === 1 ? 1 : 0;` | KILLED — t4 fails at `two-unmatched.txt` (exit 0); watchlist 11 · 7 pass · 1 fail (· 3 skipped); cf82494a… → 568d2e46… → cf82494a… |
| V7 | `watches.filter(w => !hits.get(w) && w.includes(" "))` | KILLED — t4 fails at `two-unmatched.txt` (UNMATCHED (1) printed for 2); 11 · 7 · 1; cf82494a… → bdbe82e4… → cf82494a… |
| H4 | temp-file check wrapped as `if [[ -n "$OUT" ]] && { …; }; then` | KILLED — t4 fails at `limit 0, label of 6` (exit 0, half block on stdout); build-hash 10 · 9 · 1; 9cc1296e… → c19b8f2c… → 9cc1296e… |
Unmutated mirror: 21 · 18 pass · 0 fail · 3 skipped (CI-like). verify4 recorded V6, V7 and H4 SURVIVING
the previous test files (11/11 and 10/10). Mirror files byte-equal to W's at the end for every owned file.

Tests (both files in one run; `# tests` equal in all four):
```
1  local inputs   # tests 21 # pass 21 # fail 0 # skipped 0
2  CI-like        # tests 21 # pass 18 # fail 0 # skipped 3   (the three local-run watchlist goldens)
2b CI-python      # tests 21 # pass 18 # fail 0 # skipped 3   (same three; no Python in this lane)
3  camp-sim       # tests 21 # pass 21 # fail 0 # skipped 0
```
Per file: build-hash 10 (all four: 10 pass), watchlist-check 11 (11 pass in 1 and 3; 8 pass + 3 skipped
in 2 and 2b). Registration still static (10 and 11 top-level `test(`); no new test, assertions added
inside existing tests 4. Goldens rows 1–3 ran green as watchlist tests 7–9 in environments 1 and 3
(byte compare against the tracked records); the differentials (rows 4–5) green in all four. Tools
unchanged, so their bytes cannot have moved.

Refreshed digests:
```
9cc1296ee40fae4319434bf4d338399be1a1301c65822985a6845b30c3249114  tools/titan/build-hash.sh            (196 lines, unchanged)
4684931feab4a229d0c6f65c70fcdc60d654a17044fa4af6e27dd7920bf46440  tools/titan/build-hash.test.mjs      (523 lines)
cf82494afa985e4f93c26b18b1aacb4540bcddcc8964bf98332c49b13a365442  tools/titan/watchlist-check.mjs       (134 lines, unchanged)
895a77269444fdc04e7f1b9b21b32f0a901e86a59c8fe33bb564d5c4d183d5a1  tools/titan/watchlist-check.test.mjs  (338 lines)
```
Fixtures unchanged since round 1. Hygiene: `git status --short --ignored -- tools/titan | grep -c '^!!'`
→ 0; `git status --short | grep -v '^?? tools/titan'` → empty; no `runs/wave<NN>-` spelling in either
test; nothing written under CAMP; scratch removed.

ORCHESTRATOR REQUESTS (closing step): none new. Test counts unchanged (+21 tooling tests: 10 + 11, as
before); no code-paths or README row changes beyond those already listed above.

STATUS: COMPLETE
