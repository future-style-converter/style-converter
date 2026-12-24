# land-units — independent verification of the skeptic round

2026-12-18. Reviewer run after the builder's "SKEPTIC ROUND" (note `_note.md`). Nothing owned by the lane was edited.
Owned-file digests at the start and at the end of this run equal the note's FILES table
(`land-units.sh` f1ab415f…, `land-units.selftest.sh` 35688e08…, `land-units.test.mjs` 1de9ed4c…,
`wave55.landing.tables` d67a7edd…, `goldens.json` d7bd10fb…, `README.md` 8674353b…).
Every engine run acted on a throwaway repo under `mktemp -d` (git init, or `git clone --shared --no-checkout` of this
repo's object store); every mutation edited a copy. Host: macOS, /bin/bash 3.2.57 (no GNU bash here).

## 1. Findings

| id | verdict | what I ran, what it printed |
|---|---|---|
| S1 | fixed | The skeptic's block: direct `exit 2, commits 1`; via symlink `exit 2, commits 1` ("shares its git store with the repo holding this engine"). Also refused: a relative link chained to the absolute one, a symlinked directory, `./land-units.sh` and a bare-name `$0` from the link's directory. Mutation (the readlink loop removed, on a copy): section R `30 passed / 3 failed — R22 R23 R24`. A sibling gap remains: see N1. |
| S2 | fixed | The skeptic's block: (a) no `shasum:` error, `index d92adfb6…` (a real hash from a plain cwd); (b) the index-version-4 mutation: `FAIL  A13 the refusal changed the repo`, `26 passed / 1 failed`; (c) snapshot `fab982d8…` differs from the outer repo's index `4bd2bc17…`; (d) with the outer index churning: `SUMMARY  46 passed / 0 failed`. |
| S3 | fixed | `--root … is required` deleted on a copy: `FAIL  R3b`, `32 passed / 1 failed`, in a plain cwd and in the CI layout (engine + self-test at `tools/titan/` of a throwaway repo, cwd = its root). Unmutated: `33 passed / 0 failed`. |
| S4 | fixed | The skeptic's block: the real plan `6 plan revert units (+ 1 contingency) agree`, exit 0; `{}`, the manifest and an L3-only plan: `ERROR   plan: the plan has no lane L1 (selected from the table)`, exit 1, "NOT landable". Also exit 1: `null`, `[]`, `{"lanes":null}`, `{"lanes":"…"}`, `{"lanes":[…]}`. Mutation (the lane-presence loop removed): section B `53 passed / 4 failed — B48 B49 B50 B51`. G3–G6 stay byte-equal (section 3). |
| S5 | fixed | `--exp plan.bak` (byte copy of the plan): exit 0, `… agree … (plan.bak)`. `--exp empty.txt` (zero bytes): one line `ERROR   plan: --exp empty.txt is not a JSON plan: Unexpected end of JSON input`, exit 1. Mutation (back to `require()`): section B `54 passed / 3 failed — B52 B53 B55`. |
| S6 | fixed | `lu-*` dirs in `os.tmpdir()` before and after a full local run: `92 -> 92`; still 92 after the second (CI-env) run. |
| S7 | fixed | (a) malformed `[MANIFEST]`: exit 1, the manifest's directory is empty afterwards, an existing manifest is kept; (b) `--manifest <dir>` and a symlink to a dir: exit 2, nothing written; (c) `--print-order --emit-manifest`: usage line, exit 2; (d) `--check --emit-manifest`: exit 2, no file written. Mutations: temp left → `R26`; dir accepted → `R27 R28`; modes free → `R29 R30 R31 R32`. |
| S8 | fixed | In a `git clone --shared --no-checkout` at b4f64963, frozen blob b1966f33 vs the shared engine: `--check --only L9` equal up to the mktemp export-dir name (4 lines); `--check --contingency L9:X` and `… foo` BYTE-EQUAL (1 line); also equal up to that name: `--contingency L1:U1`, `--only L1,L9`, `--hold L9:X`, `--from L9:X`, `--contingency … --from …`. Exit 2 in all. The hint is pinned (old hint → `G6` fails); the `--only` order is not (N2). |
| S9 | fixed | The skeptic's block: (a) `--check` "landable", then `landed 1 unit commit(s)`, landing exit 0, `git status` empty, `rec/w-alpha/é-evidence.txt` in the records commit; (b) unit `U[1]`: `SUMMARY  0 error(s)`. The literal match still refuses a wrong sha (`differs from the note's 0000…`), trailing text, CRLF and upper-case hex, and the last line wins (as the frozen `sed … | tail -1`). Mutations: quoted paths → `E12 E13`; sed pattern → `E14 E15`. |
| S10 | fixed | The skeptic's 3-value command: `# tests 4 / # pass 3 / # fail 1` (G2 not ok). Each of c12, forceAddLane, forceAddNote, recordsBody, planRef, landedBy, subjectPrefix, laneDirPrefix, recordsSubject, commitTrailer, freshSecs, seam.kt, seam.xf changed alone fails G2 (most also G1/G3/G4); sharedOk and wave fail G1/G3/G4. Only `laneIds` with a lane appended passes all four (N4). |

## 2. Tests

- Local inputs (`TITAN_RUNS_ROOT`, `TITAN_TREE_ROOT` set): `# tests 15  # pass 15  # fail 0  # skipped 0` (82 s).
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: `# tests 15  # pass 15  # fail 0  # skipped 0`.
- `# tests` equal: 15 = 15.
- A simulated depth-1 CI checkout (a throwaway `git init` repo holding only the lane's files, the two shared helpers and
  the two tracked wave-55 files G1–G4 read; no wave-55 history): `# tests 15  # pass 13  # fail 0  # skipped 2`
  (the two local-history rows skip via gitCommitOrSkip). The same with `HOME` empty, `GIT_CONFIG_GLOBAL=/dev/null`,
  `GIT_CONFIG_NOSYSTEM=1` (no git identity at all): 15 / 13 / 0 / 2.

## 3. Goldens (re-run by hand, not through the test file)

| # | result |
|---|---|
| G1 | `--emit-manifest` from the wave-55 tables: `cmp` with `wave55-plan/landing-manifest.json` (blob b378d575) — IDENTICAL, sha256 f7050c38…. |
| G2 | Shell extraction of the tables blocks vs the frozen script (blob b1966f33 on disk = HEAD): ORDER 30 rows = lines 106–135, OPTIONAL 2 = 143–144, CONSTRAINTS 27 = 152–178, FORCE_ADD 6 = 93–98, each `cmp`-identical. |
| G3 | My own harness (frozen copy in a scratch mirror, fixed mktemp name, idle pgrep): `--check --only L6` — stdout 3839 bytes, stderr and exit byte-equal. |
| G4 | Same harness, landing: stdout 4704 bytes, stderr, exit and `git log --format=%H%n%T%n%B` (4 wave55 commits) byte-equal. |
| G5 | `--check` replay at b4f64963, lane dirs from fb94a502 backdated: exit 0, stderr empty; equal to `check-shared.txt` and to `check-throwaway.txt` after dropping lines 2–3 (28943 bytes each). |
| G6 | Landing replay: exit 0, 28 commits; `git log --format=%T%n%B b4f64963..HEAD` IDENTICAL to `b4f64963..5bbc2a41` (17200 bytes); final tree 513ff80f… on both; output equal to `land-units.run.txt` after the projection (32 raw lines differ). |

Beyond the rows: 19 defect / refusal cases on the synthetic L6 repo (plan revertOrder mismatch, plan lacking a unit,
lane-dir mismatch, plan-held unit with and without `--hold`, PARTIAL note, no TREES, stale patch, sha mismatch,
missing patch, S1 fix patch, gitignored lane file, fresh files, staged index, `LAND_FAULT_AT`, `--from` too early,
`--no-revert-dry-runs`, `--hold` breaking a dependency, dirty path) are byte-equal between the frozen copy and the
shared engine (stdout, stderr, exit, log, status). The only differences are the two listed deviations: a plan lacking a
selected lane (S4) and a plan that is not JSON (S5).

## 4. Ignored files and per-wave folders

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: 0 `!!` lines (none for any lane).
  `git ls-files --others --ignored --exclude-standard` on the owned paths: empty.
- `git status --short -- 'tools/titan/results/wave5*'` and `git diff --stat HEAD -- …`: empty; no file there is newer than
  the marker written when this run started; no `wave56-*` path exists in W.
- Forward-use grep: comment lines 8 and 10 only. 15 top-level `test()` calls. No symlink under `fixtures/land-units`.
  No export dir, planted stub process or `lu-*` dir left behind.

## 5. New findings

- **N1 (major, same class as S1).** The same-git-store guard is still off when the engine is started by bare name and
  bash finds it through PATH: `$0` is then the bare name, `HERE` becomes the current directory, and the landing runs
  without `--live` in the repo that holds the engine. Shown with the S1 setup (throwaway repo `r-E` holding a copy of
  the engine), from a cwd that does not hold the file:
  `PATH="$S/bin:$R/tools/titan:$PATH" bash land-units.sh --tables … --manifest … --exp … --only L1 --root "$R"` →
  `ok 00 … ok 03 … ok 04 … landed 2 unit commit(s) on main`, exit 0, commits 1 → 4. By path the same call exits 2.
  `${BASH_SOURCE[0]}` holds the PATH-resolved file in that case (`0=probe.sh BS=/…/bin/probe.sh`), so seeding the
  readlink loop from it closes the gap. No test covers it.
- **N2 (minor).** Half of the S8 fix has no test. With the `--only` lane check moved back before the banner (the
  pre-round order) sections R and G still give `SUMMARY  43 passed / 0 failed`; R8 checks the exit code only, and the
  history goldens run no refusal.
- **N3 (minor, records).** `golden-proofs.txt` names engine sha256 c18995ec…, and the first block of `mutations.txt`
  lists c18995ec… / c0968269… / 2a941336… as the owned-file digests: those are the pre-round files, not the ones in
  FILES (f1ab415f… / 35688e08… / 1de9ed4c…). DEVIATIONS says "one 617-line file" and "The self-test is 405 lines";
  the files are 646 and 460 lines. The goldens are green at the current digests (section 3), so only the records lag.
- **N4 (nit).** `laneIds: … L7 L8` in a copy of the wave-55 tables passes G1–G4
  (`LAND_UNITS_TABLES=<copy> node --test --test-name-pattern='^golden: |^differential: ' …` → no `not ok`). The frozen
  copy accepted `^L[1-7]$` only. Harmless today: no row uses the extra lane, so `--only L8` ends in "nothing selected".
- **N5 (nit, inherited).** `--exp` holding `{"lanes":{"L1-alpha":null}}` prints five
  `ERROR   plan agreement could not be read: …TypeError…` lines (exit 1, not landable). It fails closed; the S5 single
  clear line covers files that do not parse, not a lane that is not an object.
