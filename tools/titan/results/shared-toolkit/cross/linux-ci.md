# Whole-toolkit review — "will it be green on the real CI machine?"

Reviewer lens: CI is `.github/workflows/ci.yml` job `test-tooling` (ubuntu-latest, node 24,
python3 3.12 without PIL / numpy, depth-1 clone, no git identity, GNU userland, bash 5,
LANG=C.UTF-8, 15-minute timeout) running `node --test tools/visual/*.test.mjs tools/titan/*.test.mjs`.
Nothing in W was edited; this file is the only write. All scratch lived under one `mktemp -d`.

## Verdict

Nothing found that would be red on CI. Every emulation of the CI machine that this Mac can
make ran green: 2865 tests, 0 failures, in a depth-1 clone with the new files committed and
freshly checked out. One SERIOUS item turned up in a different environment: a flaky stray
stderr line from `land-units.sh` line 168. It failed a local-history golden once in
environment 1. That test skips on CI.

## What I ran

| # | environment | files | tests | pass | fail | skip | time |
|---|---|---|---:|---:|---:|---:|---:|
| 1 | local inputs (TITAN_RUNS_ROOT / TITAN_TREE_ROOT = CAMP), W | 21 new | 514 | 513 | **1** | 0 | 207 s |
| 2 | CI-like as specified (`TITAN_PYTHON=/nonexistent`), W | 21 new | 514 | 310 | 0 | 204 | 235 s |
| 3 | campaign-like (`camp-sim.sh`), own mirror | 21 new | 514 | 504 | 0 | 10 | 233 s |
| E1 | **CI emulation A**: depth-1 `file://` clone of W + rsync of the untracked tools/titan (minus runs); `env -i`, HOME=fresh, GIT_CONFIG_GLOBAL=/dev/null, GIT_CONFIG_NOSYSTEM=1, LC_ALL=C, PATH=`<venv>:<node>:/usr/bin:/bin` (no homebrew), python = a **python 3.12 venv with no site-packages (no PIL, no numpy)**, TMPDIR a non-symlinked dir | full CI glob | 2865 | 2770 | 0 | 95 | 156 s |
| E2 | the same with `--test-concurrency=3` (ubuntu-latest has 4 vCPU) | full CI glob | 2865 | 2770 | 0 | 95 | 161 s |
| E3 | **CI emulation B**: new files COMMITTED in the scratch clone, then a second `git clone --depth 1` (so every file has checkout-time mtimes and index modes, no untracked files) | full CI glob | 2865 | 2770 | 0 | 95 | 142 s |
| E4 | **case-sensitive APFS** scratch volume (hdiutil, 600 MB) holding the clone, TMPDIR on that volume too | tools/titan glob | 2299 | 2207 | 0 | 92 | 264 s |

Skips in E1–E3: 28 that print no reason (older tests), 24 "no gate runs on this machine", 19
"python at python3 cannot import PIL, numpy" (geometry), 8 "commit … not in this clone",
and 16 older tests that skip for a missing WPT mirror or run. The case-sensitive volume was
detached and deleted afterwards.

Other targeted checks:

- **Linux-only branch** `lanekit.test.mjs:561` (`/dev/full`, never taken on macOS). I emulated
  ENOSPC with `trap "" XFSZ; ulimit -f 0` on a regular-file stdout, using the python 3.12 venv.
  Both scripts the test drives (the ported counter-suffix-rows census and the 20000-line
  read-out) print one `REFUSED — … OSError: [Errno 27] File too large …` line and exit 2, which
  is what the test asserts.
- **python 3.12 hygiene**: I compiled every new `.py` with `-W error` (no invalid-escape
  warnings) and grepped for utcnow / distutils / imp / argparse-message pins. None found.
- **errno and signal numbers that differ between Darwin and Linux** (ENOTEMPTY, ELOOP, EAGAIN,
  SIGUSR*, …): none are pinned. The only pinned numbers (EPIPE 32, EFBIG 27, SIGINT→130) are
  the same on both systems.
- **V8 / node message text** (JSON.parse, TypeError): none pinned except one synthetic message.
- **node-24 removals and experimental APIs** (util.is*, url.parse, Buffer(), fs.glob,
  import.meta.dirname, …): none used by any new `.mjs`.
- **BSD-only flags** in the new `.sh` (sed -i '', stat -f, date -j, mktemp -t, readlink -f,
  cp -c, tail -r): none in the shared tools. `readlink` is used only one hop at a time, with no
  `-f`. `land-units.sh` reads mtimes through node and falls back from lsof to /proc. The frozen
  `land-units.sh` uses `stat -f %m || stat -c %Y`, and the differential shims `stat` for it
  (`land-units.test.mjs:150`). `od -An -c` and `wc -l` output spacing is stripped with `tr -d ' '`.
- **bash 5.2 `patsub_replacement`** (`&` in `${x//p/r}`): no occurrence.
- **localeCompare**: one use (`land-units.sh:259`, lane ids `L<n>`), which is the same in the
  en-US and POSIX collations. Ties in control-check break by code units.
- **Executable bits**: no fixture is executable. Drivers spawn `bash` / `python -B` / `node`.
- **chmod-based refusal tests**: all guard on `getuid() !== 0` or need none. The CI runner is
  the non-root `runner` user.

## SERIOUS

### S1 — `land-units.sh:168` adds a pipe that can print a stray `echo: write error: Broken pipe` (red test in environment 1)

```
seamfile_of_tok() { [[ -n "$1" ]] || return 0; echo "$SEAM_LINES" | awk -F= -v t="$1" '$1==t {print substr($0, length(t)+2); exit}'; }
```

The script runs under `set -uo pipefail` (line 42). awk exits at the first match, so `echo`
can write its next line into a closed pipe. In the full run of environment 1 the test
`local-history golden: the wave-55 --check replay …` (`land-units.test.mjs:252`, assertion
at :256 `r.stderr === ''`) failed with:

```
+ '/Users/…/shared-gate-toolkit/tools/titan/land-units.sh: line 168: echo: write error: Broken pipe\n'
- ''
```

Line 169 calls the function for every seam token (kt, swift, tsx — none of them on the last
line of the four-line table), and lines 204 and 558 call it per seam spec. So any run of the
engine with the wave-55 tables is exposed. The frozen copy
(`results/wave55-plan/land-units.sh:207`) used a `case` statement with no pipe, so this race
is new in the shared engine. The engine's contract is ONE stderr line per refusal; when the
race fires before a refusal, the refusal has two lines.

How often: once in five runs of that test (the full environment-1 run, then 4 isolated
reruns × 2 engine runs, all clean). The isolated pattern never reproduced in 336 000 calls
from node children, under load and under `nice -n 19`. In every child I checked, SIGPIPE is
neither ignored nor blocked; with the default disposition the `echo` subshell dies silently
(status 141, which the callers ignore). I could not establish what made SIGPIPE non-fatal in
the failing run. I did not observe this on CI: the test that failed skips at depth 1. But the
CI-run differential and self-test drive the same line with the same tables.

Fix (for the lane owner): read the table without a pipe writer, e.g.
`awk -F= -v t="$1" '…' <<<"$SEAM_LINES"` (the here-string form lines 346–347 already use),
or go back to the frozen `case`.

## MINOR (6)

1. **Environment 2 does not model CI for Python.** `TITAN_PYTHON=/nonexistent` skips 179
   Python-driving tests, but CI has `python3` and runs them (only the 19 PIL / numpy tests skip
   there). Environment 2 therefore proved nothing about those 179. E1 and E3 above ran them
   under python 3.12 without PIL: all green.
2. **`pythonPath()` prefers `/opt/homebrew/bin/python3.12`** (`gate-common.mjs:261`). On this
   machine that interpreter HAS PIL and numpy, so any local "no TITAN_PYTHON" run silently uses
   a PIL-equipped python and never models CI. To get CI's view locally, set
   `TITAN_PYTHON=python3` with a no-site-packages python 3.12 first on PATH, as E1 did.
3. **Scratch left in $TMPDIR.** One full run leaves about 140 directories (28 MB). About 35 of
   them come from the new suites: ab-arms-*, ab-diff-*, adjudicate-*, cells-*,
   corpus-snapshot-*, watchlist-*, probe-readout, build-hash, control-check. This is harmless
   on an ephemeral CI runner but piles up on the campaign Mac.
4. **The doc test count is stale for the orchestrator.** README.md:216 and CLAUDE.md:296 quote
   2351 tooling tests; the live CI glob counts 2865 (+514 new) in E1–E3. That count was the
   same in every emulation (static test list holds). `doc-staleness-check.sh:85` hard-fails on
   a mismatch wherever it can extract `# tests`.
5. **`ab-arms.sh:175` calls `shasum` with no fallback.** `land-units.sh:78` falls back to
   `sha256sum`. ubuntu-latest ships perl's `shasum`, so this is fine there; it is only
   inconsistent.
6. **`build-hash.sh:133` `bundle_digest` on an empty bundle differs by userland.** With no
   files, GNU xargs runs `shasum` once on empty stdin, while BSD xargs runs nothing. Built and
   installed sides use the same pipeline, so MATCH / MISMATCH is unaffected. No test covers an
   empty bundle.

## Could not check on this machine

- **node 24**: only node 22.21 is installed (no nvm 24, fnm, volta or homebrew node). Static
  check only (no removed / experimental API in use). Whether node 24's `node --test`
  reporter still prints `# tests` when piped (doc-staleness-check.sh:85 greps for it) was not
  verified.
- **bash 5, GNU coreutils / sed / sort / xargs / tar, mawk** (Ubuntu's default awk): none are
  installed. The shell tools were read for GNU / BSD and bash-3.2 / bash-5 differences (above),
  but ab-arms.selftest.sh and land-units.selftest.sh ran only under bash 3.2 and BSD awk / sed.
- **The Linux kernel paths**: `/proc/<pid>/cwd` fallback (`land-units.sh:400`); `/dev/stdin`
  re-open on a socket (watchlist-check reads fd 0, so this should not matter); the real
  `/dev/full` (emulated with RLIMIT_FSIZE); 4 KiB pipe reads.
- **Whether ubuntu-latest's python3 has PIL or numpy** (assumed absent, per the brief). If
  present, the 19 geometry PIL tests would run there; they were not run under python 3.12 with
  PIL by me.
- **The real 15-minute budget**: the suite took 142–161 s here, even at concurrency 3. A 4-vCPU
  runner is slower per core, but this is far inside the limit.
