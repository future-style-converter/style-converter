# land-units — closing review after the second fix round

2026-12-18. Reviewer run after the builder's "VERIFY ROUND" (note `_note.md`). Nothing owned by the lane and no tracked
file was edited; this file is the only thing written in W. Owned-file digests at the start and at the end of this run
equal the note's FILES table (`land-units.sh` 4b3dca30…, `land-units.selftest.sh` 267f21a4…, `land-units.test.mjs`
ff900b3e…, `wave55.landing.tables` d67a7edd…, `goldens.json` d7bd10fb…, `README.md` 8674353b…). Every engine run acted on
a throwaway repo under the session scratch dir (`git init`, or one `git clone --shared --no-checkout` of this repo's
object store); every mutation edited a copy. Host: macOS, /bin/bash 3.2.57, node v22.21.0, git 2.51.1. No Linux host was
available (the Docker daemon is not running), so nothing here ran on GNU userland.

## 1. The items of verify.md

| id | verdict | what I ran, what it printed |
|---|---|---|
| N1 | fixed | The repro as written (engine copy inside throwaway repo `r-E`, cwd without the file, `PATH="$R/tools/titan:$PATH" bash land-units.sh … --only L1 --root "$R"`): `exit 2, commits 1 -> 1`, "shares its git store with the repo holding this engine". Also exit 2 with nothing landed: by path, a symlink found through PATH, a relative link chained to an absolute one, sourced by path, sourced inside a function, `./land-units.sh` with the exec bit, exec through PATH, `--root .` from the holder, `--root` = a worktree of the holder. Code with no file fails closed: stdin, `bash -c "$(cat …)"`, process substitution → "cannot locate this engine's own file", exit 2. Mutations on copies: seed back to `$0` → section R `38 passed / 4 failed — R33 R34 R37 R38`; the fail-closed line deleted → `41 / 1 — R39`. The fix is real, not a hidden repro. Sibling holes of the same class remain: see m1. |
| N2 | fixed | `--check --only L9`: banner, `root`, `HEAD … export dir`, then `land-units: --only: unknown lane L9` as the last line, exit 2. Mutation (the lane check moved back before the banner, on a copy): section R `41 passed / 1 failed — R8b`. |
| N3 | fixed | `golden-proofs.txt` line 2 labels c18995ec… as builder run 1's digest and line 3 records the re-run at 4b3dca30…; the first digest block of `mutations.txt` is labelled as builder run 1's; DEVIATIONS says 653 and 483 lines (`wc -l`: 653, 483); `selftest.txt` starts with engine sha256 4b3dca3064ba3d00… and ends `SUMMARY  196 passed / 0 failed` (A 27, B 59, C 19, D 15, E 24, G 10, R 42). |
| N4 | fixed | Tables copy with `laneIds: … L7 L8`, `LAND_UNITS_TABLES=<copy> node --test --test-name-pattern='^golden: \|^differential: '`: `# tests 4 / # pass 3 / # fail 1`, G2 not ok, "laneIds vs the frozen lane regex". Dropping L7 instead also fails G2. |
| N5 | fixed | `--exp` = `{"lanes":{"L1-alpha":null}}`: exactly one line `ERROR   plan: --exp nulllane.json is not a JSON plan: Cannot read properties of null (reading 'revertUnits')`, exit 1, "NOT landable", stderr empty. One plan line and exit 1 also for `null`, `[]`, `{"lanes":null}`, a string, a number, a zero-byte file, a unit that is null, a revertOrder that is a string, a good lane followed by a null lane, a BOM, and an unreadable file (EACCES). A valid L1-only plan still agrees (exit 0). Mutation (the catch rethrows): section B `56 passed / 3 failed — B55 B56 B58`. |

## 2. Tests

- Local inputs (`TITAN_RUNS_ROOT`, `TITAN_TREE_ROOT` set): `# tests 15  # pass 15  # fail 0  # skipped 0` (98 s).
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: `# tests 15  # pass 15  # fail 0  # skipped 0` (94 s).
- `# tests` equal: 15 = 15. 15 top-level `test()` calls, all registered from literals.
- `lu-*` dirs in `os.tmpdir()`: 92 before, 92 after both runs.
- Spot mutations of the differential tests through `LAND_UNITS_ENGINE=<copy>`: the idle-index line reworded → both
  differential tests fail; the commit body without the patch sha256 list → the landing differential fails.

## 3. Goldens (re-run by hand, compared with cmp)

| # | result |
|---|---|
| G1 | `--emit-manifest` from the wave-55 tables into a scratch dir: `cmp` with `wave55-plan/landing-manifest.json` (blob b378d575) — IDENTICAL, sha256 f7050c387f06728c…. |
| G2 | Frozen script on disk = HEAD blob b1966f33. Shell extraction of the tables blocks: ORDER 30 rows = lines 106–135, OPTIONAL 2 = 143–144, CONSTRAINTS 27 = 152–178, FORCE_ADD 6 = 93–98, each `cmp`-identical. |
| G3 | My own harness (frozen copy in a scratch mirror, fixed mktemp name, idle pgrep, fixed dates): `--check --only L6` — stdout (3832 bytes), stderr, exit, log and status byte-equal. |
| G4 | Same harness, landing: stdout (4694 bytes), stderr, exit, `git log --format=%H%n%T%n%B` (4 wave55 commits) and status byte-equal. |
| G5 | `--check` replay at b4f64963 in a `git clone --shared --no-checkout` throwaway, lane dirs from fb94a502 backdated: exit 0, stderr empty; equal to `check-shared.txt` and to `check-throwaway.txt` after dropping lines 2–3 (28943 bytes each; 2 raw lines differ). |
| G6 | Landing replay in the same clone: exit 0, 28 commits; `git log --format=%T%n%B b4f64963..HEAD` IDENTICAL to `b4f64963..5bbc2a41` (17200 bytes); final tree 513ff80f on both; output equal to `land-units.run.txt` after the projection (33396 bytes; 32 raw lines differ). |

## 4. Ignored files and per-wave folders

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: 0 `!!` lines (none for any lane).
  `git ls-files --others --ignored --exclude-standard` on the owned paths and on this lane's note folder: empty.
- `git status --short -- 'tools/titan/results/wave5*'` and `git diff --stat HEAD -- …`: empty; no file there is newer than
  the marker written when this run started; no `wave56-*` path, no `tools/titan/runs`, no `tools/wpt` in W.
- No tracked file is modified anywhere in W; the lane's paths are all untracked (`??`), as expected on this branch.
- Forward-use grep: comment lines 8 and 10 only. No symlink under `fixtures/land-units`. No planted stub process and no
  export dir left behind.

## 5. New findings

### Serious

- **X1 — the exit-code rule is not applied: exit 1 where the engine judged nothing.** The engine has no top-level
  catch-all; inputs that stop it from judging leave with exit 1, some with two stderr lines, one of them bash's raw
  message. Each of these was run:
  - `chmod 000 t.tables; bash land-units.sh --tables t.tables --print-order` → exit 1, stderr
    `…land-units.sh: line 126: …/t.tables: Permission denied` then
    `land-units: the tables file … is inconsistent: missing header key: wave; missing header key: subjectPrefix; …`.
    An unreadable file is reported as ten missing keys.
  - `--tables <an expectations.json> --print-order` (the plan passed as the tables by mistake), a zero-byte file, a
    binary file, a CRLF copy of the self-test's tables → exit 1.
  - `--emit-manifest` into a directory that is not writable → exit 1, two lines; with node absent from PATH → exit 1,
    two lines (`node: command not found`, then `--emit-manifest failed`).
  - A `[MANIFEST]` block that is not JSON → exit 1 under `--emit-manifest`, but exit 2 under `--check`
    (`manifest generation failed (node)`): one defect, two codes.
  The self-test pins the code at 1 (R14, R16, R25), and the CLI text documents "1 defects / tables inconsistent".
  It fails closed everywhere: I found no exit 0 and no "landable" line on any of these inputs. `--print-order` and
  `--emit-manifest` give no verdict at all, so exit 1 there cannot be one. The frozen copy's exit 1 for an ORDER or
  CONSTRAINTS rule that fired is a verdict and is not part of this finding. The plan cases of N5 (exit 1, "NOT
  landable") are arguable and I left them out: `--check` completes, its SUMMARY is a verdict, and the frozen copy
  behaved the same.

### Minor

- **m1 (same class as S1 and N1; the strongest of the minors).** The same-git-store refusal compares two path strings
  and is skipped when the engine's own repo cannot be found, so it is still silently off in three cases. Each was a
  LANDING without `--live` in the throwaway repo that holds the engine copy: `exit 0`, `landed 2 unit commit(s)`,
  commits 1 → 4.
  - The engine started through a path whose letter case differs from the disk's, on this case-insensitive volume:
    `bash "$S/R-E/TOOLS/titan/land-units.sh" … --root "$S/r-E"`. bash's `pwd -P` keeps the typed case (trace:
    `HERE_COMMON=…/R-E/.git` against `…/r-E/.git`).
  - `CDPATH` exported and a relative engine path: `cd "$R" && CDPATH=. bash tools/titan/land-units.sh … --root "$R"`.
    `cd` prints the directory, `HERE` becomes two lines, `git -C` fails, the common dir is empty.
  - `GIT_CEILING_DIRECTORIES="$R/tools"`: the guard is skipped the same way.
  None is an input a wave or CI produces (`CDPATH` is unset on this host; agents use the exact-case path), which is why
  it is sorted here. A fix that closes the class: `unset CDPATH` at the top, compare the two common dirs with
  `[[ a -ef b ]]`, and refuse when `HERE` is not a directory or its repo cannot be read. No test covers any of the three.
- **m2.** `-h` on code read from stdin prints `sed: : No such file or directory` and exits 0.
- **m3 (wording).** An unreadable `--exp` is reported as `--exp x.json is not a JSON plan: EACCES: permission denied…`.
- **m4 (inherited, frozen line 427).** The loop that reads the plan-agreement output accepts an empty file: no `plan`
  line and no error. I could not produce an empty output with any file input (node missing or a syntax error both land
  in the file and become an ERROR); only a node killed before writing would.
- **m5 (no real wave).** `--root` = a repo with no commit: three raw git `fatal:` lines on stderr, then
  `SUMMARY  5 error(s)`, exit 1.

### Not found

- No wrong verdict or number on a plausible plan, tables or lane dir; no exit 0 without a judgement; no write outside
  `--manifest`, the private export dir and `--root`; no false GOLDENS row; no test of the core verdict logic that cannot
  fail (N1, N2, N5 and both differential tests fail under mutation); the test count does not depend on the machine.
- Unverified, as the note's own FOLLOW-UPS says: the GNU path. Reading the engine, the self-test and the test file I
  found no BSD-only construct outside the frozen copy's `stat -f %m`, which the differential tests shim.
