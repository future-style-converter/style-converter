# Lane build-hash — second closing verification (2026-12-18)

Independent re-run of `verify.md` (N1–N4, plus a regression pass over S1–S8)
against the lane files at the digests in `_note.md` FILES (re-hashed before
and after: `build-hash.sh` 66253e22…, `build-hash.test.mjs` bfbfb07f…,
`watchlist-check.mjs` ce3b720b…, `watchlist-check.test.mjs` 6ceb4118…, all
six fixture files — every digest matches the note). W HEAD 919db670. macOS,
bash 3.2.57, node 22.21.0. **Not run on Linux**: no Linux host here (a
container client is installed but its daemon is not running, and I did not
start it). Nothing in W was written except this file. Every mutation ran on
a mirror under `mktemp -d`; every `build-hash.sh` run had
`TITAN_DEVICE_POOL_DIR`, `ADB` and `XCRUN` pointed at scratch stubs. No git
write, no device, CAMP only read through `TITAN_RUNS_ROOT`.

Result: N1–N4 are fixed in the tools, S1–S8 still hold, tests / goldens /
ignored-files check hold on this machine. **One serious finding (X1): the
test added for N4 cannot pass on Linux, so the suite would be red on CI.**
Eight minor findings (M1–M8).

## Verdicts

| id | verdict | what I ran and saw |
|---|---|---|
| N1 | fixed | `chmod 000` list: `REFUSED — could not finish: Error: EACCES: permission denied, open '…/noread.txt' (exit 2; TITAN_DEBUG=1 prints the stack)`, rc=2, one line, no stack (stack only with `TITAN_DEBUG=1`). Same for a list that is a directory (EISDIR), a corrupt manifest (SyntaxError), a null manifest (TypeError), `sections` a file (ENOTDIR): each one line, rc=2. An unmatched line is still rc=1, all matched rc=0. Not hidden: my mutant "catch-all returns 1 for a non-usage error" fails tests 1 and 2; the builder's W9b / W9c also fail. |
| N2 | fixed | `--out $B/newname/` and `--out <dangling link>`: `REFUSED — --out cannot be appended to: <path>`, rc=2, 0 adb calls, `newname` and `nowhere` not created. A directory and a 0444 file: same line, rc=2, the 0444 file keeps its bytes. A new file in an existing dir: rc=0, 551 bytes appended. Mirror mutants: post-append check replaced by a bare `cat >>` → test 4 fails; its `exit 2` → `exit 1` → test 4 fails; probe truncating (`: >`) → test 4 fails; probe stderr not hidden → test 2 fails; `mkdir -p` of the parent before the probe → test 2 fails. |
| N3 | fixed | Dirty tree, `printf 'runtimes\r\n'` and `printf 'docs\nruntimes'`: both print `+ uncommitted code changes` and ` M runtimes/a.kt`. Mirror mutants: trim line removed, right trim only removed, left trim only removed, last-line guard removed — each fails test 7. |
| N4 | fixed (tool) — but see X1 | `echo x.html \| node … --watch /dev/stdin` and `--watch <(echo x.html)`: the report, rc=0. An empty pipe and `/dev/null`: `watchlist has no watch line`, rc=2. Mutant "isFile guard back" fails tests 2 and 4. The pin for this fix (test 4) is the one that breaks on Linux. |
| S1–S8 | still fixed | Re-ran each after this round's edits: typo'd `:(exlude)` → git's message + REFUSED, rc=2, 0 bytes stdout, 0 adb calls; `--out` dir / read-only → rc=2; corrupt / null manifest, `sections` a file → rc=2 one line; empty and comment-only list → rc=2; missing run names its roots, rc=2; `GIT_CONFIG_GLOBAL` with `core.abbrev = 12` → `# tests 10 # pass 10 # fail 0`. |

## Tests

```
build-hash.test.mjs       local:   # tests 10  # pass 10  # fail 0  # skipped 0
build-hash.test.mjs       CI-like: # tests 10  # pass 10  # fail 0  # skipped 0
watchlist-check.test.mjs  local:   # tests 11  # pass 11  # fail 0  # skipped 0
watchlist-check.test.mjs  CI-like: # tests 11  # pass 8   # fail 0  # skipped 3
```

`# tests` equal in both environments (10 and 11). CI-like =
`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`, on
this Mac — it does not stand in for Linux (X1). Test registration is static:
10 and 11 top-level `test(` calls, no `describe`, no subtests; the
`getuid() !== 0` branches are inside tests.

## Goldens

| row | result |
|---|---|
| 1 | IDENTICAL (cmp) with `wave55-gate/watchlist-check.wave55-open.txt`; rc=0, 49886 bytes, sha256 02659fb7…bcbf7c, stderr empty |
| 2 | IDENTICAL (cmp) with `wave54-gate/watchlist-check.wave54-final.txt`; rc=0, 49887 bytes, sha256 da255158…ced69f3 |
| 3 | IDENTICAL (cmp) with `wave55-plan/watchlist-check.wave54-final.out.txt`; rc=0, 51775 bytes, sha256 3746799b…d072ee3. Control with the tracked 749-line list differs (5 diff lines). `grep -v -x -F` of the three dropped lines over the tracked list is byte-equal to the pinned fixture; `fromSha256` matches. |
| 4 | DIFFERENTIAL green (watchlist test 6, both environments here) |
| 5 | DIFFERENTIAL green (build-hash test 9, both environments here) |

Same sizes and sha256 as `goldens-run.txt`. Oracle blob shas match the
working files and HEAD (`890be6e9…`, `7ff1bb56…`). The three expected
records are tracked and unmodified.

## Ignored files, per-wave folders, tracked files

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep -c '^!!'`
→ 0. `git check-ignore -q --no-index` on the ten owned files and the five
note files → rc=1 each. `git status --short -- 'tools/titan/results/wave5*'`
→ empty. `git status --short | grep -v '^??'` → empty (no tracked file
modified by anyone). No `wave56-*` path in W; no `tools/titan/build-hashes.txt`;
no symlink under the two fixture folders.

Builder's mutation transcript: 51 rows, none with `failed 0`, no `!!` row,
before/after digests are the current files'. My own 24 mutants on a mirror
(16 build-hash, 8 watchlist-check, core verdict lines included: MATCH with
both sides empty, exit always 0, rc not set on iOS MISMATCH, unmatched → 2,
hit counting, platform filter): all killed; mirror baseline 10/10 and 11/11
before and after; mirror files byte-equal to W's at the end.

## Serious

- **X1 — watchlist-check test 4 fails on Linux, so CI goes red.**
  Added this round (N4): `watchlist-check.test.mjs:166-169` runs the CLI with
  `--watch /dev/stdin` through `spawnSync(…, { input })` and asserts
  `p.status === 0`. Node gives a spawned child a **socket** for a piped
  stdin (libuv makes the pair with `socketpair`), not a FIFO. Measured here:

  ```
  node -e "const {spawnSync}=require('child_process');console.log(spawnSync(process.execPath,['-e','const s=require(\"fs\").fstatSync(0);console.log(s.isSocket(),s.isFIFO())'],{encoding:'utf8',input:'x\n'}).stdout)"
  → true false          (a shell pipe gives: false true)
  ```

  On macOS `/dev/stdin` duplicates fd 0, so reading it works for a socket
  and the test is green here. On Linux `/dev/stdin` is `/proc/self/fd/0`,
  and the kernel refuses to open a socket through `/proc` (`ENXIO`). The
  tool then prints `REFUSED — could not finish: Error: ENXIO: no such device
  or address, open '/dev/stdin'` and exits 2; the test's `assert.equal(p.status, 0)`
  fails. `.github/workflows/ci.yml:101` runs `tools/titan/*.test.mjs` on
  ubuntu-latest.
  Evidence level: the socket is measured; the Linux refusal is the kernel's
  documented behaviour and I could not execute it (no Linux host). To
  confirm on Linux:
  `node -e "const {spawnSync}=require('child_process');const r=spawnSync(process.execPath,['tools/titan/watchlist-check.mjs','--run',process.argv[1],'--watch','/dev/stdin'],{encoding:'utf8',input:'x.html\n'});console.log(r.status,r.stderr)" <a run dir>`
  — expected `2 REFUSED — could not finish: Error: ENXIO …`.
  The tool itself is right for a real pipe (`echo … | tool --watch /dev/stdin`,
  `<(…)`); only the harness is wrong. Fix in the test: feed the list through
  a real pipe (`spawnSync('bash', ['-c', 'printf "%s\n" "$1" | "$2" "$3" --run "$4" --watch /dev/stdin', …])`).
  Side effect to record in the note: a Node caller that passes the list with
  `input:` gets exit 2 on Linux; the CLI text "a piped list is read like a
  file" holds for shell pipes only.

## Minor

- **M1 — build-hash has no check that the block was written (the missing
  catch-all is reachable).** The note's FOLLOW-UP says no input reaches a
  catch-all. A failed write of the block temp file does:
  `( trap '' XFSZ; ulimit -f 0; bash tools/titan/build-hash.sh L --root $R --code-paths $B/good.txt )`
  (every write to a regular file fails, as on a full `$TMPDIR`) on a tree
  where both sides match: seven `echo: write error` lines, a block with
  `ios      MISMATCH`, rc=1. bash 3.2 keeps the unwritten text buffered and
  the next `$( … )` picks it up, so the digests compared are garbage. Exit 1
  here is not a verdict. Only a full or size-limited temp volume gets there,
  so minor. One line closes it: `emit_block >"$BLOCK" || <exit 2 line>`
  (the function's status is its last `echo`) plus `[[ -s "$BLOCK" ]]`.
- **M2 — build-hash: `--code-paths <(printf …)` and a directory are refused
  as `code-paths file not found`.** rc=2 is right; the wording is wrong for
  both, and watchlist-check now reads a pipe. No caller passes one.
- **M3 — build-hash: an unreadable code-paths file (mode 000) prints bash's
  own `Permission denied` line and then `code-paths file has no pathspec`.**
  rc=2, two lines, wrong cause named; unpinned.
- **M4 — both tools: a closed stdout exits 0.** `build-hash.sh … --out f >&-`
  → `cat: stdout: Bad file descriptor`, rc=0 (the record is appended);
  `watchlist-check … >&-` → rc=0, no report (same as the frozen copy). Also
  `--out a --out b`: the last wins silently. No real wave does either.
- **M5 — watchlist-check: an empty `--run ""` / `--watch ""` falls back to
  env `RUN` / `WATCH` without a word.** `RUN=$T/ok node … --run "" --watch l`
  → the report for `$T/ok`, rc=0. A caller with an unset shell variable and
  an exported `RUN` would check another run than it typed.
- **M6 — watchlist-check: the catch-all line for a corrupt or null manifest
  names no file.** `REFUSED — could not finish: SyntaxError: Expected property
  name …` — in a 30-section run the reader cannot tell which manifest. The
  wording deleted this round (`cannot read run <dir>: …`) named the run.
- **M7 — note drift in SKEPTIC ROUND.** Paragraphs S2, S7 and S8 still quote
  refusal lines this round removed (`--out is a directory, not a file`,
  `--out is not writable`, `cannot read run <dir>`, `watchlist is not a
  file`, "/dev/null itself is refused as not a file", "the post-append
  branch is untestable portably (FOLLOW-UPS)"). VERIFY ROUND and CLI are
  right; a reader of S8 alone gets the wrong line for `/dev/null`.
- **M8 — watchlist-check test 2: the `sections`-is-a-file case accepts two
  different messages** (`ENOTDIR` or `no run dir with sections/`) and the
  second is exempt from the one-line assertion. Not core verdict logic.

Checked and fine: `POSIXLY_CORRECT=1` and `sh build-hash.sh` with an
unappendable `--out` (rc=2, the REFUSED line); missing `$TMPDIR` (rc=2);
`ADB` nonexistent (`installed … MISSING`, `android  MISMATCH`, rc=1 — the
documented "missing side"); stdout closed early by `| head -1` (record still
appended whole, 8 lines); watchlist-check on a real run piped to `head -1`
five times (rc=0, no stderr); CRLF and BOM lists (same as the frozen copy);
a run with an empty `sections/` or a section without a manifest
(`scored-cells=0`, UNMATCHED, rc=1 — byte-equal to the frozen copy in a
scratch mirror); a code-paths line that matches nothing reads clean (git
pathspec semantics; a list may name a path an arm lacks); an exclude-only
list still sees the dirty file; no code line in either test spells
`runs/wave<digits>-`; forward-use grep hits the two provenance comment
lines only.
