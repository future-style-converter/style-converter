STATUS: COMPLETE (closing step 2026-12-20: verify4 N1, contract-audit S1, linux-ci S1 class closed; see CLOSING STEP)
# Lane `ab` — note (ab-diff.mjs + ab-arms.sh)

Built 2026-12-18 in W (branch `tooling/shared-gate-toolkit`, off dev 919db670). Sources: `tools/titan/results/wave52-gate/ab-diff.mjs`
(blob 13121a320698d4861a884e2d663b3ab3dba327b0) and `tools/titan/results/wave55-gate/ab-arms55.sh` (blob 13f84b31cc403443be8704bd2dce607bd737c4fc),
plus the tests ported from `ab-arms55.selftest.sh` (blob cd26ecfa…), `ab-arms55.revert-check-proof.sh` (blob 69cb409f…) and
`ab-arms55.against-proof.sh`. No frozen file was run in place; no file under `tools/titan/results/wave5*-*/` changed
(`git status --short -- tools/titan/results/wave5*` is empty).

## FILES

Owned files (sha256):

| file | sha256 | lines |
|---|---|---|
| `tools/titan/ab-diff.mjs` | ee553620ecc881a35add74322b942e30754819bd8d8204624f9cecc79aba4377 | 159 |
| `tools/titan/ab-diff.test.mjs` | ab867b8e7848b7dbdf51ea560fd66f7fff10a8f47cec882e4a7f11cf6de5845c | 273 |
| `tools/titan/ab-arms.sh` | ce1b2c14d40d53c8556974307e2c3028dcad1b4ede248397e6c8f20ee4167ec9 | 407 |
| `tools/titan/ab-arms.selftest.sh` | 9a1ee5a054872a0570b5218af57fb762917d0f7c051195218e8252a649660644 | 548 |
| `tools/titan/ab-arms.test.mjs` | 15d6ed6257be2204fdde03fc5f098c7a094c46d998739684dec4f1525537b276 | 87 |
| `tools/titan/fixtures/ab/README.md` | 37bdfa321dc8c7d65fd7c8ef258ba2c8761d35a530d39b74989ec82c93026eb4 | |
| `tools/titan/fixtures/ab/goldens.json` | 78f0b057ddda41146b981962e5c604b5178d1cea8badf88682ef51cfa5cd075d | |
| `tools/titan/fixtures/ab/frozen.open-to-final.txt` | 9890109399b928e863e271ba2881eff0682f437dfb6737b01a7d4371e0059b0b | 24 |
| `tools/titan/fixtures/ab/frozen.final-to-open.ios-android.txt` | 28ea03ce35051e614805bf8c6904ed825b2d67a3ebd70736669cead6317a83f9 | 30 |
| `tools/titan/fixtures/ab/wave55.code-paths.txt` | 62e8ca76bee4eb970932e3e0f9cf2a6b29670c7b22381fc9e5f22efa46795d28 | 7 |

Records beside this note (refreshed in round 3): `goldens.out.txt` (b640e11f…), `ab-arms.selftest.out.txt` (46e08932…,
all ten sections, 116 checks, scratch paths redacted), `mutations.out.txt` (35b087cb…; round 1, the skeptic round, the
verify round, then round 3), `mutations.harness.py.txt` (edc25c37…, the mutation driver M00-M31, stored .txt; unchanged),
`mutations.verify-round.sh.txt` (ede94361…, the verify-round mirror-copy mutant driver V1-V6; unchanged),
`mutations.round3.sh.txt` (85123fe5…, the round-3 mirror-copy mutant driver MP1-MP11), `skeptic-e2e.out.txt`
(dd596f02…, the skeptic's frozen-vs-shared harness with real read-outs, three scenarios, re-run in round 3).
`skeptic.md`, `verify.md` and `verify2.md` are the reviewers' reports (not mine).

Ignored-files check: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan` → no `!!` line at all (empty);
`git ls-files --others --ignored --exclude-standard -- <every owned path> tools/titan/results/shared-toolkit/ab` → empty.

## CLI

```
node tools/titan/ab-diff.mjs <excludeRun> <includeRun> [--threshold 0.002] [--platforms web,ios,android] [--runs-root DIR [--only-runs-root]]
```
Runs are ids or paths, resolved by gate-common `resolveRun` (path, --runs-root, this tree's tools/titan/runs, $TITAN_RUNS_ROOT);
with `--only-runs-root` (needs `--runs-root`) each run must be a bare id (`^[A-Za-z0-9][A-Za-z0-9._-]*$`, else a usage error) and
`<runs-root>/<id>` is the ONE candidate — not a path, not the cwd, not this tree's runs/, not the env (verify N1/N2). That is the
frozen reader's reach (its own tree's runs/), and what ab-arms.sh passes.
Output = the frozen copy's bytes. Exit 0 read-out; 2 usage error (`<usage>\n  REFUSED — …`) or a missing run, printed as the
recorded line `no run dir for <id>` (the exclude run is checked first); also 2 for a run whose manifest does not parse
(`cannot read run <id>: <msg>`) or that holds no section (`no section in the run dir for <id>`). A test name holding `|` is
compared (split at the last `|`). These three differ from the frozen copy on purpose (skeptic S4; no record pins them). `--wave` / `--exp`, unknown flags, a flag without value,
a non-numeric threshold and a positional count other than two are usage errors. Library: `abDiff(excludeRun, includeRun,
{threshold, platforms})`, `formatAbDiff(result, {excludeId, includeId, threshold, platforms})`, `parseArgs(argv)`, `main(argv, io)`.

```
bash tools/titan/ab-arms.sh <arms-file> --root <dir> --wave <NN> [--dry-run | --run] [--against <run>] [--gate-dir <dir>]
     [--hashes <file>] [--code-paths <file>] [--pool-dir <dir>] [--hasher <script>] [--ab-diff <script>] [--live]
```
- `--root` required (env `AB_ROOT` is the alias); refused (exit 2, before any git call that writes) when it shares
  `git rev-parse --git-common-dir` with the repo holding the script, unless `--live`.
- `--against` must be a run id (same rule as an arm name; a path is a usage error, exit 2 — verify N2).
- `--wave <NN>` required (2-4 digits): run ids `wave<NN>-ab-<arm>`; defaults derived from it: `--against wave<NN>-final`,
  `--gate-dir tools/titan/results/wave<NN>-gate` (records in `<gate-dir>/final/`), `--hashes <gate-dir>/build-hashes.txt`.
  Relative `--gate-dir` / `--hashes` are root-relative and printed as typed.
- `--code-paths` default `code-paths.txt` beside the script (missing/empty → refused); `--hasher` default `build-hash.sh` beside
  the script, called `TITAN_DEVICE_POOL_DIR=<pool> bash <hasher> "<label>" --out <hashes> --root <root>` (stdout = the recorded
  block); `--ab-diff` default `ab-diff.mjs` beside the script, called `node <ab-diff> <arm-run> <against> --threshold 0.002
  --platforms <p> --runs-root <root>/tools/titan/runs --only-runs-root` (both runs read off `--root` only). `gate-driver.sh` and
  `own-processes.sh` come from `<root>/tools/titan/`.
- `--pool-dir` (or `TITAN_DEVICE_POOL_DIR`): `--run` refuses without one (no `/tmp/titan-device-pool` default).
- `-h/--help` prints the header up to the `# ---- end of help ----` sentinel. Env `AB_POLL_SEC` / `AB_WAIT_MAX_SEC` as before, but
  whole seconds only (anything else is a usage error, exit 2; round 3, verify2 m4).
- (round 3, verify2 P1) every git read whose output or exit is a verdict is checked: the status reads (preconditions, the
  pre-arm check, the restore check) go through `git_read`, the yes/no reads (`diff --quiet` of the --against check,
  `show-ref`, `merge-base --is-ancestor`) through `git_test` (0 yes, 1 no). A failed read is exit 2 with ONE line on stderr,
  `ab-arms.sh: REFUSED — git <cmd> failed (rc N) in <root>: <git's first line>` (+ `(stopped mid-run: records in <stage>)`
  during --run). A mistyped pathspec in --code-paths is therefore exit 2, never "clean".
- Exit codes: 0 / 1 / 2 / 3 / 6 / 7 / 130 (2 now also = a git read failed, see above). Exit 7 now also when a read-out compared 0 cells (skeptic S4); exit 130
  truncates an untracked hash record to its pre-arm size, as the restore does (skeptic S3). Refusal texts, the --against corpus-launch check, the cumulative revert
  check, the arm loop, restore verification and records are the frozen runner's. Runner stdout differs in its header line
  (`ab-arms (<mode>) — wave<NN> · root …`), the MATCH note (names the pathspec file) and the dry-run plan lines (name the
  hasher / read-out by basename); no committed record pins runner stdout.

Self-test: `AB_CODE_PATHS=<pathspec file> bash tools/titan/ab-arms.selftest.sh <scratch> <runner> <section…>` (sections `run mL18
mperarm dry refuse fail revert against guard diff`; `diff` needs `AB_FROZEN=<copy of ab-arms55.sh>` and `AB_DIFF_WAVE=<NN>`; the
driver passes `fixtures/ab/wave55.code-paths.txt` and `"55"` from goldens.json `abArms`); writes only under `<scratch>`, refuses a scratch
inside the enclosing repo, checks each repo's `--show-toplevel` before its first commit, prints its transcript to stdout.

## GOLDENS

| # | command | expected record | result | CI | local inputs / last green |
|---|---|---|---|---|---|
| 1 | `node tools/titan/ab-diff.mjs wave55-ab-drop-L6-U2 wave55-final --threshold 0.002 --platforms android` (cwd: empty mktemp dir) | `tools/titan/results/wave55-gate/final/ab-drop-L6-U2.refused.txt` (stderr, rc 2) | IDENTICAL (cmp; sha256 8cf0f8a7…; stdout empty) | yes (test "committed record") | none needed (the arm run is absent everywhere); green 2026-12-18 |
| 2 | frozen `wave52-gate/ab-diff.mjs` copy (scratch mirror) vs shared, 4 arg sets on synthetic run dirs incl. an absent section and a missing include run | the frozen copy's stdout+stderr+rc | DIFFERENTIAL(13121a32, synthetic runs in os.tmpdir()) — byte-equal | yes | — |
| 3 | `ab-diff.mjs wave55-open wave55-final --threshold 0.002` | frozen copy's output, vendored as `fixtures/ab/frozen.open-to-final.txt` | DIFFERENTIAL(13121a32, runs wave55-open + wave55-final) — shared == frozen == vendored (3110 B, sha256 98901093…) | no (local-run) | runs wave55-open, wave55-final from CAMP; green 2026-12-18 |
| 4 | `ab-diff.mjs wave55-final wave55-open --threshold 0.0005 --platforms ios,android` | `fixtures/ab/frozen.final-to-open.ios-android.txt` | DIFFERENTIAL(13121a32, runs wave55-final + wave55-open) — byte-equal (3808 B, sha256 28ea03ce…) | no (local-run) | same runs; green 2026-12-18 |
| 5 | self-test section `diff`: frozen `ab-arms55.sh` (a copy, `AB_ROOT` set) and `ab-arms.sh --wave 55` on two byte-identical git-init repos (fixed commit dates), same arms file, same in-tree stubs (driver, wave-55 hasher, read-out) | the frozen runner's effects | DIFFERENTIAL(13f84b31, stub repos): dry-run refusal list (8 refusals) byte-identical (9 checks); dry run both exit 0; `--run` same rc, refs, HEAD, porcelain status, pool, runs dirs, and 7/7 record files byte-identical (build-hashes.txt, 2 read-outs, 2 driver copies, 2 arm-tree marks). The read-out stub prints only exclude/include/threshold/platforms, so the extra flags the shared runner passes (`--runs-root <root>/tools/titan/runs --only-runs-root`) are not part of the compared bytes — that is the only normalisation; row 5b compares REAL read-outs. D-1 also checks the code-paths fixture equals the frozen runner's embedded list | yes | — |
| 5b | the skeptic's `e2e.sh` (copy in a scratch dir): frozen `ab-arms55.sh` + frozen wave52 `ab-diff.mjs` vs `ab-arms.sh` + `ab-diff.mjs`, REAL read-outs, byte-identical git-init repos; scenarios normal / include run missing / include run only in `$TITAN_RUNS_ROOT` | the frozen pair's rc and records | DIFFERENTIAL(13f84b31 + 13121a32, stub repos) — rc 0/0, 7/7, 7/7; build-hashes.txt, 2 read-outs, 2 driver copies SAME in all three; refs/status same (`skeptic-e2e.out.txt`, re-run in the verify round: identical to the skeptic-round record but for its header time) | no (a one-off; its CI guard is self-test checks T6d/T6e) | green 2026-12-18 (verify round) |
| 6 | `ab-diff.mjs wave55-ab-drop-L6-U2 wave55-final …` | `wave55-gate/final/ab-drop-L6-U2.txt` | NOT REPRODUCIBLE (arm run `wave55-ab-drop-L6-U2` not on any machine) | — | — |
| 7 | `ab-diff.mjs wave55-ab-drop-L4-U2 wave55-pre …`; wave54 `ab-drop-{W1,Mprime,U3b}.txt`; wave52 `ab-{t5,ma,f1}.txt`; stage `abdiff.txt` / `probe-to-final.txt` records | those records | NOT REPRODUCIBLE (arm / pre / probe runs pruned) | — | — |
| 8 | `ab-arms55.selftest.sh` | `wave55-gate/ab-arms55.selftest.out.txt` | NOT REPRODUCIBLE by design (timestamps, scratch paths, T7 on the enclosing repo and real pool); its T1-T6 and five mutants are ported as sections run/mL18/mperarm/dry/refuse/fail | — | — |
| 9 | `ab-arms55.revert-check-proof.sh` | its `.out.txt` | not compared as bytes (names the runner sha); R1-R6 + M-onebyone ported as section `revert` on the shared runner's extracted `revert_check` | — | — |
| 10 | `ab-arms55.against-proof.sh` | its `.out.txt` | NOT REPRODUCIBLE (needs `git worktree add` on the shared repo; P1 needs HEAD with no code diff to 0d0d3a3d); P1-P5, AB2-AB4 rewritten as section `against` on synthetic blocks in a git-init repo | — | — |
| 11 | device arm records (build-hashes blocks, `final/ab-*.driver.txt`) | — | NOT REPRODUCIBLE (devices) | — | — |

`goldens.json` runs: `["wave55-open", "wave55-final"]`; commits: `[]`. Output of rows 1, 3, 4: `goldens.out.txt` (re-run 2026-12-18T13:43Z
after the verify-round fixes: all IDENTICAL, plus rows 3/4 again through `--runs-root <CAMP runs> --only-runs-root` with the env unset:
IDENTICAL to the vendored outputs).

## TESTS

22 tests, all top-level `test()` from literals or the tracked `goldens.json`; no Python in this lane (no interpreter needed).

`tools/titan/ab-diff.test.mjs` — 10:
1. unit: rules (flip vs mover vs within, 4-place Δ before the threshold, one-sided cells, order flips-first then |Δ|, stable ties)
2. unit: report lines (absent-section lines first, header, count line, padding)
3. unit: parseArgs refusals (plan flags refused as such, value-less / unknown flags, threshold, positional count, `--only-runs-root` without `--runs-root`; under `--only-runs-root` a run that is not a bare id — `a/b`, an absolute path, `..`, `.` — on either side, accepted without the flag)
4. unit: CLI through a symlink in os.tmpdir(), no args → exit 2 + usage line
5. committed-record golden: refusal record IDENTICAL (CI)
6. differential (CI): frozen copy vs shared on synthetic runs
7. local-run golden / differential: open-to-final (frozen mirror + shared + vendored)
8. local-run golden / differential: final-to-open-ios-android
9. unit (skeptic S4): a test name with `|` is compared; a corrupt manifest and a run with no section (either side) exit 2
10. forward use: no wave literal in code lines; end-to-end read-out of `wave97-*` runs via `--runs-root` and via env fallback; under
   `--only-runs-root` the env root is never a fallback (exclude and include side), same read-out when both are under `--runs-root`;
   and (verify N1) a COPY of the tool in os.tmpdir() whose own `tools/titan/runs/`, cwd, and both roots joined in front of the
   absolute candidate hold the runs → still `no run dir`, while the same copy without the flag reads its own runs/ (control)

`tools/titan/ab-arms.test.mjs` — 12 (each self-test section in its own scratch dir, asserted outside W; exact check counts pinned):
run (18 checks), mL18 (2), mperarm (1), dry (6), refuse (21: + T5b3 a mistyped magic word in --code-paths over untracked code
→ exit 2, one stderr line, no DRY RUN OK; T5b4 an unreadable index → exit 2, one line, no arm), fail (10: + T6g git status
failing after the preconditions, before the first arm → exit 2, one line naming the stage, no arm branch, no capture; T6h
git status failing during the restore → exit 2, not 6; + T6d include run only in `$TITAN_RUNS_ROOT` → exit 7 with
the reader's `no run dir`, T6e the positive control with the real reader, T6f a 0-cell read-out → exit 7), revert (11), against
(12: + P6 the against tree unreadable (its root tree object deleted) → `git diff --quiet` dies → exit 2, one line, no "differs"
refusal), guard (26: + G3c `AB_POLL_SEC=0.5` with --run → exit 2 before anything; + G4c a path-valued `--against` refused, exit 2 (verify N2), G11 the hasher gets `--pool-dir`'s pool over the env's, G11b the NOTE text, G12/G12b SIGTERM after the in-arm
append leaves an untracked record byte-identical and the arms re-runnable), diff (9: + D-1 the code-paths fixture equals the
frozen runner's embedded list — the CI differential), CLI through a symlink (exit 2 + usage), forward use (no wave literal in code; the reader defaults and
the hasher / read-out call lines pinned). All sections run with `--wave 97` (a wave that does not exist).

`# tests` lines (both files together, `node --test tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`):
- with local inputs (`TITAN_RUNS_ROOT=<CAMP>/tools/titan/runs TITAN_TREE_ROOT=<CAMP>`): `# tests 22` · pass 22 · fail 0 · skipped 0
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: `# tests 22` · pass 20 · fail 0 · skipped 2 (the two
  local-run differentials: "no gate runs on this machine")
- per file: ab-diff 10 / 10 (skipped 0 / 2); ab-arms 12 / 12 (skipped 0 / 0). Last run 2026-12-18 (round 3; counts unchanged:
  the new asserts are self-test checks inside existing test() entries, whose pinned check counts went 19→21, 8→10, 11→12, 25→26).
- campaign-like (`camp-sim.sh <CAMP> "$(mktemp -u)" tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`): `# tests 22` ·
  pass 22 · fail 0 · skipped 0 (round 3). No test here needed a change for it: ab-diff's local-run tests resolve through the
  tree's own runs (present in the mirror) and the forward-use test passes `--runs-root` / copies explicitly.

Python: none (interpreter, PIL, numpy not used; 0 Python tests). Shell: `bash` on PATH here is 3.2.57 (macOS), so the runner
and self-test were proven under bash 3.2; GNU userland (CI) not run locally — only portable constructs are used (no `stat`,
`readlink -f`, `sed -i`, `ls -T`; mutants via node, not python). The ab-arms file takes ~70 s (stub driver sleeps 1 s per arm; G12 waits for one interrupted arm).

## MUTATIONS

Round 3: MP1–MP11, all RED on mirror copies — listed under ROUND 3 below (driver `mutations.round3.sh.txt`).

Verify round (mirror copies under `mktemp -d`; W never edited — ab-diff.mjs ee553620… and ab-arms.sh 4d9715ee… before = after;
driver `mutations.verify-round.sh.txt`, output appended to `mutations.out.txt`). Control on the copies: fail 0.

- V1 ab-diff — `ownRoot: ''` dropped (the reader's own-tree runs/ consulted again; the reviewer's N1 mutant in the new shape) → RED (ab-diff test 10)
- V2 ab-diff — `env: {}` → `env` ($TITAN_RUNS_ROOT consulted again) → RED (test 10)
- V3 ab-diff — the joined `<runs-root>/<id>` replaced by the bare id (cwd-relative lookup) → RED (test 10)
- V4 ab-diff — the bare-id refusal under `--only-runs-root` removed → RED (test 3)
- V5 ab-diff — BARE_ID admits `/` and a leading `.` → RED (test 3)
- V6 ab-diff — the pre-round lookup `resolveRun(id, { runsRoot, ownRoot: runsRoot, env: {} })` restored → RED (test 10)
- G4c ab-arms.sh (copy at `<tmp>/tools/titan/`, self-test section guard) — the `--against` run-id check replaced by `true ||` → RED
  (24 of 25 as required; control 25 / 25)

Skeptic round: the whole harness (M00-M31) was re-run after the fixes, because the self-test stubs changed for every section
(M09's anchor follows the new read-out line) — all 32 RED, every target restored (ab-diff.mjs 7a86b940… before = after,
ab-arms.sh f69e4ea5… before = after, fixtures/ab/wave55.code-paths.txt 62e8ca76… before = after; full sha256 of all owned files
after the run = FILES above). New / changed tests:

- M21 parseArgs — `--only-runs-root` without `--runs-root` accepted → RED
- M22 inherited defects — split at the FIRST `|` (the frozen defect) → RED
- M23 inherited defects — the no-section refusal removed (0-cell read-out) → RED
- M24 inherited defects — the parse-error catch removed (stack trace) → RED
- M25 forward use — `--only-runs-root` still falls back to `$TITAN_RUNS_ROOT` → RED
- M26 fail — the runner no longer passes `--only-runs-root` (S1) → RED (T6d)
- M27 fail — the 0-cell check removed (S4) → RED (T6f)
- M28 guard — the pool not given to the hasher (S2) → RED (G11)
- M29 guard — no truncate on interrupt (S3) → RED (G12)
- M30 guard — the stale NOTE text (S2) → RED (G11b)
- M31 diff — the code-paths fixture drifts (a line dropped; S5) → RED (D-1, and the refusal list)

Round 1: all 21 test() entries shown RED (record: `mutations.out.txt`, driver: `mutations.harness.py.txt`). The tests import or spawn
the tools at their own paths, so mutations were in place: cp → sha256 → exact-string edit → `node --test --test-name-pattern`
→ cp back → sha256 verify. Restored digests: ab-diff.mjs 6a0e141dbd07bc8d… before = after for all 9; ab-arms.sh
c811792e48b860c8… before = after for all 12 (and the full sha256 of both files after the run equals FILES above).

- M00 rules — sort without flips-first → RED (first pass NOT RED: data had no mover larger than a flip; data fixed, rerun RED)
- M01 report — absent-section lines dropped → RED
- M02 parseArgs — `--wave/--exp` refusal removed → RED (first pass NOT RED: the unknown-flag branch also refused; test now asserts "reads no plan")
- M03 CLI symlink — bare `argv[1] === pathname` main guard → RED
- M04 committed record — refusal wording `no run dir for "<id>"` → RED
- M05 CI differential — `>= threshold` becomes `>` → RED
- M06 / M07 local differentials — flip labels swapped → RED (each)
- M08 forward use — a `'wave55'` literal in a code line → RED
- M09 run — read-out no longer given `--runs-root <root>/tools/titan/runs` → RED
- M10 mL18 — `# STEP-RECORDS` sentinel drifted (the mutant cannot be built) → RED
- M11 mperarm — `# STEP-RESTORE` sentinel drifted → RED
- M12 dry — dry run falls through to `--run` → RED
- M13 refuse — child-first refusal removed → RED
- M14 fail — NOT READ no longer forces exit 1 → RED (first pass NOT RED: the never-started driver also exited 1; check T6b2 with a driver that exits 0 added)
- M15 revert — cumulative reverse only `--check`ed, never applied → RED
- M16 against — the `+ uncommitted` refusal removed → RED
- M17 guard — the same-repository guard removed → RED
- M18 diff — hash-block label `A/B arm for` instead of `of` (differs from the frozen) → RED
- M19 CLI symlink — usage exits 1 → RED
- M20 forward use — `X=wave55` in a code line → RED

The self-test additionally carries its own built-in mutants (M-L18, M-per-arm, M-dry, M-onebyone ×2, M-abdiff, the
--against-check-removed P5), each asserted RED on every run.

## DEVIATIONS FROM CONTRACT

1. §0 item 5 "a synthetic plan … passed by `--exp`": neither tool reads a plan (§2: ab-diff accepts neither `--exp` nor `--wave`;
   ab-arms takes `--wave` only to name run ids and derive record paths). Forward use is proven instead by: no wave literal in any
   code line of either tool (grep, pinned by a test each), every ab-arms self-test section driving `--wave 97` (a wave that does not
   exist) end to end, and ab-diff reading `wave97-*` runs end to end through `--runs-root` and the env fallback.
2. §2 "target ≤300 lines": `ab-arms.sh` is 407 lines (the frozen runner was 319; the extra lines are the flag parsing, the tree
   guard, the code-paths reader, the checked git reads of round 3 and the review-round comments). Splitting it would move `revert_check()` and the STEP-* sentinels the ported mutants and
   the revert extraction anchor on. `ab-arms.selftest.sh` is 548 lines: it merges three frozen scripts (selftest 248 + revert
   proof 119 + against proof 55) plus the new guard and diff sections and the skeptic-round checks, and §3 gives this lane one
   self-test file name.
3. ab-arms DIFFERENTIAL (row 5) runs both runners against stub repos, not real arms (no devices). Its one normalisation is
   structural (the read-out stub does not echo `--runs-root … --only-runs-root`), named in the row; row 5b uses real read-outs.
4. §2 "tests never pass `--live`": self-test check G6c passes `--live` once, to prove the flag lifts the same-repository guard
   (skeptic S6). It is a DRY RUN of a COPY of the runner placed inside the scratch git-init repo `<scratch>/rg/bin/`, with
   `--root <scratch>/rg`, so the guard is lifted for that throwaway repo only; W and CAMP are never named, and the repo's
   `--show-toplevel` was checked by make_repo before its first commit. Dropping the check would leave `--live` untested.
5. ab-diff output differs from the frozen copy in three inputs no record pins (a `|` in a test name, a corrupt manifest, a run
   with no section; skeptic S4), and gains `--only-runs-root` (skeptic S1). §2 forbids only fixes that break byte identity with a
   record; every GOLDENS row is still IDENTICAL / byte-equal.
6. Verify round (N2), differences from the frozen copies on inputs no record pins: (a) `ab-arms.sh --against <path>` is a usage
   error, exit 2, before any git call — input `--against /x/other/wave97-final`: the frozen ab-arms55.sh found no run dir under
   its tree, printed "has not run yet … noted", and recorded a verified read-out of the other tree's run (rc 0; verify.md N2
   ran both); (b) `ab-diff.mjs … --only-runs-root` (a flag the frozen reader lacks) refuses a run that is not a bare id and
   never tries the id as a cwd-relative path. No differential depends on the old behaviour: the CI differential (row 2) and the
   local ones (rows 3/4) do not pass `--only-runs-root`; the runner differential (row 5, self-test `diff`) and row 5b use the
   default `--against wave<NN>-final`; all were re-run green after the change.

7. Round 3 (verify2 P1 / m4), differences from the frozen ab-arms55.sh on inputs no record pins (no differential depends on the
   old behaviour: rows 5 / 5b use clean or plainly dirty repos where every git read succeeds; both re-run green, 5b byte-identical
   to its previous record but for the header time):
   (a) a git read that FAILS is exit 2 with one stderr line. Input: a tracked change in a repo whose index cannot be read
       (`printf garbage > .git/index`), dry run — the frozen copy: `DRY RUN OK`, rc 0 (its `git status` printed nothing);
       shared: rc 2, `ab-arms.sh: REFUSED — git status failed (rc 128) in <root>: fatal: .git/index: index file smaller than
       expected` (measured with both, round 3). Same for a mistyped pathspec in --code-paths (the frozen copy had no file) and,
       mid --run, for a failed pre-arm or restore read (frozen: reads "clean"; shared: exit 2, not 6).
   (b) a --against block naming a commit whose tree cannot be read: frozen refuses on stdout `HEAD differs from it in code ()`
       (exit 2); shared exits 2 with the one-line `git diff failed` reason.
   (c) `AB_POLL_SEC` / `AB_WAIT_MAX_SEC` not whole seconds: usage error, exit 2 (frozen: `--run` breaks the wait loop mid-arm,
       leaves the tree on the arm branch, exit 6).
   (d) a `--root` that is not the top of a work tree no longer runs the two status reads (it is refused either way, exit 2;
       the refusal list can be shorter), and an unborn branch gets the refusal `HEAD names no commit`.
8. Round 4 (cross/write-safety.md WS-S1, verify3 S1, orchestrator decision on m8), differences from the frozen ab-arms55.sh
   (which had no same-repository guard at all: it defaulted to the checkout holding it) on inputs no record pins. No
   differential depends on the old behaviour: rows 5 / 5b start the runners as `bash <absolute path>` with none of these
   variables set and with stub hashers that ignore extra arguments; row 5 green in all three environments, 5b's normal /
   noagainst scenarios re-run byte-identical to the round-3 record but for the header time.
   (a) CDPATH and git's location variables (GIT_DIR, GIT_WORK_TREE, GIT_COMMON_DIR, GIT_INDEX_FILE, GIT_OBJECT_DIRECTORY,
       GIT_ALTERNATE_OBJECT_DIRECTORIES, GIT_NAMESPACE, GIT_CEILING_DIRECTORIES, GIT_DISCOVERY_ACROSS_FILESYSTEM, GIT_PREFIX)
       are unset for the runner and every child (driver, hasher, read-out). Input: `GIT_DIR=<another store> bash ab-arms.sh …
       --root <repo>` — frozen: every git call, `checkout -f` included, goes to the other store with <repo> as work tree;
       shared: --root's own store (G13f).
   (b) the same-repository guard fails closed: started from stdin or `bash -c` → exit 2 `cannot locate this script's own
       file`; a repository at the holder or at --root that git cannot read (garbage `.git/HEAD`) → exit 2 `cannot tell which
       git repository …` (G13g/h, G14a/b). A runner outside any repository (no `.git` / bare store above it) still runs (G8b).
   (c) the hasher is called with `--code-paths <the runner's --code-paths file>` (frozen: `installed-build-hash.sh "<label>"`,
       which embedded its list). Input: `--code-paths fixtures/ab/wave55.code-paths.txt` — the hasher reads that file, not
       the default beside it (G11c; default case G8d).
   (d) git runs under LC_ALL=C inside the runner, so a git line folded into a refusal is git's untranslated text in every
       locale (T5b3b). The driver, hasher and read-out keep the caller's locale (a real gate's builds are not affected).

## ORCHESTRATOR REQUESTS

1. `tools/titan/code-paths.txt` — add (the read-out runs after a device run and is not built into one; the self-test is a test):
   ```
   :(exclude)tools/titan/ab-diff.mjs
   :(exclude)tools/titan/ab-arms.selftest.sh
   ```
   (`ab-arms.sh` itself stays code, as §2 says; `*.test.mjs` and `fixtures/` are already excluded.)
2. `tools/titan/README.md` rows:
   - `ab-diff.mjs` — per-cell A/B read-out: `node tools/titan/ab-diff.mjs <excludeRun> <includeRun> [--threshold 0.002] [--platforms web,ios,android] [--runs-root DIR [--only-runs-root]]`; flips first, then |Δ| ≥ threshold, Δ = include − exclude. Replaces `results/wave52-gate/ab-diff.mjs` (frozen, unchanged).
   - `ab-arms.sh` — device A/B arm runner: `bash tools/titan/ab-arms.sh <arms-file> --root <checkout> --wave <NN> [--dry-run|--run] [--against <run>] [--pool-dir <dir>] …`; dry run by default; records after the last verified restore. Replaces `results/wave55-gate/ab-arms55.sh` (frozen). Self-test: `ab-arms.selftest.sh` via `ab-arms.test.mjs`.
3. `tools/titan/fixtures/README.md` row: `ab/` — ab-diff / ab-arms goldens: `goldens.json` (runs wave55-open, wave55-final), two vendored outputs of the frozen wave52 ab-diff.mjs (local differential oracles), wave 55's 7-line code pathspec. See `fixtures/ab/README.md`.
4. Docs test count: these two files add 22 tests to the tooling `# tests` (same with and without local inputs).
5. Cross-lane interfaces this lane relies on (no edit requested, for the stage-2 check): `build-hash.sh "<label>" --out <file> --root <dir>` printing its block on stdout (build-hash lane); land-units' busy pattern matching `ab-arms\.sh` (land-units lane). The self-test stubs both readers, so a drift in build-hash.sh is not caught here; G11 pins only that the hasher is given
   `TITAN_DEVICE_POOL_DIR=<--pool-dir>` (build-hash.sh reads that variable; build-hash lane).
   (verify2 m8 — DECIDED round 4: YES, done; the text below is the round-3 request, kept for history; the call is now
   `bash "$HASHER" "<label>" --out "$HASHES" --root "$ROOT" --code-paths "$CODE_PATHS_FILE"`, pinned by G8d / G11c and the
   forward-use test. Please update §3's build-hash line accordingly.) The runner did NOT pass its `--code-paths` to the hasher: the fixed call (§3) was
   `bash "$HASHER" "<label>" --out "$HASHES" --root "$ROOT"`, so build-hash.sh reads its own default `code-paths.txt`. A replay that
   gives the runner another pathspec file (the wave-55 fixture) has the two reading different pathspecs. Request: either add
   `--code-paths "$CODE_PATHS_FILE"` to the §3 call (the build-hash lane already accepts the flag), or state in §3 that both
   must use the default file.

## FOLLOW-UPS

- Not detected (inherited from the frozen runner, out of v1 scope): HEAD moved during an arm by another session (a commit on the
  arm branch is orphaned by `branch -D`); another worktree having the arm branch checked out; no EXIT trap (kill -9 leaves the
  tree on the arm branch). Also `git checkout -f` discards any concurrent tracked edit in `--root` (L18-class hazard by design).
- Patch-mode arms (`wave52-gate/device-ab.sh`) not built (§3 "not built in this branch").
- Recorded arms files are not replayable after the squash-merge (their shas are not ancestors of dev); the runner refuses them,
  correctly. Recording the arm-tree sha in the arms file is a possible later addition.
- The read-out threshold 0.002 stays fixed in the runner (no `--threshold` passthrough), as in the frozen copy.
- (skeptic S1, residual, inherited) the `--against` tree check runs once, before the first arm. An include run that is captured
  under `--root` WHILE the arms run (absent at the start, so only noted) is read at records time without that check. The frozen
  runner behaves the same; a re-check at records time would change the runner's exit for that case and is left for a later wave.
- (skeptic S3, residual) a SIGKILL still leaves the tree on the arm branch and an untracked record with the in-arm block (no
  trap can run); see the first FOLLOW-UP.
- (verify round, observation, not changed; wording corrected in round 3, verify2 m6) under the exit-code rule a bash tool should
  map an unplanned stop to exit 2 with one line. `ab-arms.sh` runs `set -uo pipefail` without `-e`, so an unbound variable (a
  bug) ends it with bash's own non-zero status, not 2 — measured 127 under bash 3.2 here; bash 5 (CI) is unmeasured. A top-level
  catch-all is not a few lines in bash 3.2 (no ERR trap under `set -u` aborts; codes 1/3/6/7 are verdicts the runner sets
  itself and the self-test pins), so it is left for a later round; no input found here reaches it.
- (corrected in round 3) `shellcheck -S warning ab-arms.selftest.sh` reports SC2010 (`ls "$S/tmp" | grep '^ab-arms-rc'`, T4) and
  two SC2124 (`local r="${@: -1}"` / `local c="${@: -1}"` in the revert section's gitr stub: the last argument, a string, as
  intended); the earlier note named only the first. All harmless. `ab-arms.sh` itself is clean.
- (verify2 m1, inherited, parity) an arm's OWN installed-build read never reaches the exit code: a hasher that prints
  `android  MISMATCH` and exits 1 gives `installed-build read: rc 1 (android MISMATCH )`, then `records verified`, exit 0. The
  include run's blocks are checked, the arm's block is only recorded. Making it exit 1 would change the runner's verdict on a
  case the frozen runner passes; left for a wave that decides the rule.
- (verify2 m2, inherited wording) when the driver did reach `attempt 1 starting` but the hasher refused with nothing on stdout,
  the recorded block says `NOT READ: the driver never reached "attempt 1 starting"` — the class (exit 1, no hash) is right, the
  cause is not. The text is written into build-hashes.txt (a record), so it is not changed here.
- (verify2 m3) seven runner checks have no dedicated test (each is a second line behind a tested neighbour): step 7's HEAD == BASE
  and record-sha256 checks, three of step 9's five checks (one block per arm, empty read-out, empty driver copy), the pre-arm
  "tree at BASE, clean" stop (its new failed-read branch IS tested: T6g), and the "build-hashes.txt already has a block" refusal.
- (verify2 m5, frozen parity) ab-diff accepts flag values it cannot use: `--platforms andriod` / `''` → `compared 0 cells`, rc 0
  (the runner validates platforms and refuses 0 cells); `--platforms 'web, ios'` drops ios; `-h` counts as a run; `--threshold
  -1` makes every cell a mover; a repeated flag keeps its first value. No crash on any of them.
- (verify2 m7) the self-test exits with its failure count, so exactly two failed checks exit 2 (its usage code); the driver only
  tests 0 and also pins the check counts, so nothing reads it wrong today. (The `G1-G10` banner was corrected in round 3.)
- (verify2 m9) G12 waits at most 20 s for the in-arm append before it sends SIGTERM; on a host too slow to append by then the
  check still passes without exercising the truncation (mutant M29 shows it fails on a normal host).
- (round 3) checked by reasoning, not by a dedicated test, because no input reaches a failure after the checks before them:
  `git_test` at the two `show-ref` and two `merge-base --is-ancestor` sites (shas and names are verified first; the helper's
  failure branch itself is tested by P6); `common_dir` (a failure skips the same-repository guard, but a --root whose git
  fails is then refused by the work-tree-top check); `revert_check`'s reads (fail closed: pipefail / an uncopied file refuses);
  the HEAD / branch comparisons (an empty read is a mismatch → exit 6 or a refusal). `ls-files --error-unmatch` in
  `truncate_untracked_record` stays unchecked ON PURPOSE: it exits 128 for a `--hashes` outside the repository, a supported
  input ("not put back by checkout -f" either way).
- ab-diff inherits score-gate's `Object.entries` section order (a numeric-looking section name would sort first) — kept for byte
  identity.
- The frozen callers (`wave55-gate/ab-arms55.sh:77`, `final55-analysis.sh:50`, baked `abDiff` strings in wave54/55 expectations)
  keep naming the per-wave ab-diff path; no shim was added (§2).

## SKEPTIC ROUND

Reviewer report: `skeptic.md` (2026-12-18). Each finding was reproduced first, with the reviewer's repro run as written from a
scratch dir (bash; the host shell is zsh), before any edit; then re-run after the fix.

- S1 (blocking) — FIXED. Repro before: rc=0, `records verified`, final/ab-drop-U.txt = `flip P→f web P 0.9 → f 0.1` read from the
  other tree. Fix: ab-diff.mjs `--only-runs-root` (lookup = the path, then `--runs-root`; no own-tree / env fallback); ab-arms.sh
  passes it. After: rc=7, `RECORDS NOT VERIFIED: ab-diff.mjs exited 2`, record `no run dir for wave97-final` (= the frozen reader's
  line). The skeptic's e2e harness: frozen and shared rc 0/0, 7/7, 7/7 with every record SAME (`skeptic-e2e.out.txt`). Guarded by
  self-test T6d (+ positive control T6e) and ab-diff forward-use asserts; mutants M25, M26 RED.
- S2 (major) — FIXED. Repro before: block `serial=emulator-OF-ANOTHER-POOL` while the named pool held THE-NAMED-POOL. Fix: the
  hasher is called with `TITAN_DEVICE_POOL_DIR="$POOL"`; the NOTE now names only gate-driver.sh / provision-devices.sh as reading
  /tmp/titan-device-pool. After: `serial=emulator-OF-THE-NAMED-POOL` (the real build-hash.sh, ADB/XCRUN stubbed, every pool a
  mktemp dir). Guarded by G11/G11b; mutants M28, M30 RED.
- S3 (minor) — FIXED. Repro before: rc=130, record ended with the in-arm block, the re-run refused. Fix: `truncate_untracked_record`
  shared by restore_tree and on_signal (CUR_I = the arm in flight). After: rc=130, `record unchanged`, the re-run dry run has no
  refusal. Guarded by G12/G12b; mutant M29 RED.
- S4 (minor) — FIXED (not deferred: no record pins these inputs). Repro before: `compared 0 cells` rc 0 for `x|y.html`; `sections=`
  rc 0 for an empty run; SyntaxError stack trace rc 1. After: the `|` flip reported (`compared 1 cells: 1 differ`), `no section in
  the run dir for empty` rc 2, `cannot read run bad: …JSON…` rc 2; and ab-arms.sh step 9 refuses a 0-cell read-out (exit 7).
  Every golden still IDENTICAL; CI differential row 2 still byte-equal. Guarded by ab-diff test 9 and T6f; mutants M22-M24, M27 RED.
- S5 (minor) — FIXED. Repro before: grep for the fixture / `codePaths` / `differentialWave` → no hit. Fix: ab-arms.test.mjs passes
  `AB_CODE_PATHS` (goldens.json `abArms.codePaths`) and `AB_DIFF_WAVE` (`abArms.differentialWave`); the self-test requires
  AB_CODE_PATHS, copies it as every section's `--code-paths`, and D-1 checks it equals the frozen runner's embedded CODE_PATHS.
  Mutant M31 (a fixture line dropped) RED.
- S6 (minor) — FIXED (declared). Repro: G6c at selftest line 360 passes `--live`; DEVIATIONS had no entry. Kept the check (it is
  the only proof that `--live` lifts the guard) and listed it as DEVIATION 4 with its confinement to a scratch repo.

After the fixes: `# tests 22` in both environments (22 pass / 20 pass + 2 skipped); goldens re-run, all IDENTICAL (`goldens.out.txt`);
mutation harness M00-M31 all RED and restored; ignored-files check empty; `git status --short -- 'tools/titan/results/wave5*'`
empty; no wave literal in a code line of either tool.

## VERIFY ROUND

Reviewer report: `verify.md` (2026-12-18; S1–S6 confirmed fixed; new N1, N2, plus three "looked at, not findings"). Each item was
reproduced first. runMain() now catches every synchronous throw, but neither N item was a crash, so that change closed nothing
here. Fix shape: ONE rule instead of per-case guards — under `--only-runs-root` the lookup has exactly one candidate,
`<runs-root>/<id>`, and the id must be a bare name; the runner refuses a non-id `--against` at parse time.

- N1 — FIXED. Repro: the reviewer's mutant (`ownRoot` dropped) left every test green. Beyond the instance, the same class had a
  third door, the cwd: resolveRun tries the id as a cwd-relative path first, and the runner `cd`s into `--root`. Fix: ab-diff
  calls `resolveRun(path.resolve(runsRoot, id), { ownRoot: '', env: {} })`, so there is one candidate. Test 10 now runs a COPY of the
  tool whose own runs/, cwd and both joined roots hold the runs → `no run dir`, plus a control without the flag (rc 0). Mutants
  V1, V2, V3 and V6 (the old lookup) RED.
- N2 — FIXED (behaviour, not just the comments). Repro as written: rc 0, `has not run yet … noted`, `records verified`, read-out
  `include=<S>/other/wave97-final`. Fix: `ab-arms.sh` refuses an `--against` that is not a run id (exit 2, before any git
  call); ab-diff refuses a non-bare id under `--only-runs-root`. The help text lines 43–44 ("read from --root's runs/ only") are
  now true. After: the same command → exit 2 `--against wants a run id …`, repo untouched. Pinned by self-test G4c (guard 24 → 25)
  and ab-diff test 3; mutants G4c, V4, V5 RED. This is a documented difference from the frozen runner (DEVIATION 6). No record
  pins it, and every golden and differential was re-run green.
- L1 (looked at: `ok ok --platforms ios` → `compared 0 cells`, rc 0) — no change: a true read-out, and the runner's step 9 turns it
  into exit 7 (T6f).
- L2 (looked at: truncation only while an arm is in flight) — no change: as the reviewer found, by design (G12/G12b).
- L3 (looked at: orphaned stub `sleep` in G12) — no change: holds only the stage file; the ab-arms file runs in ~70 s.
- Note drift — FILES digests/lines, record digests, DEVIATION 2 line counts, the guard check count (24 → 25) and the transcript
  check total (109 → 110) are corrected above.

After the fixes: `# tests 22` with local inputs (22 pass, 0 skipped) and with `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT
TITAN_PYTHON=/nonexistent` (20 pass, 2 skipped, 0 fail). Goldens rows 1, 3 and 4 were re-run: IDENTICAL, including through
`--only-runs-root`. Row 5 (self-test diff) green; row 5b (skeptic e2e) re-run: 0/0, 7/7, 7/7, every record SAME. Ignored-files
check: no `!!` line. `git status --short -- 'tools/titan/results/wave5*'`: empty. The forward-use grep (`wave[0-9]{2}` outside
comments) is empty for both tools. No `runs/wave<digits>-` code line in either test. No child `node --test`.


## ROUND 3

Reviewer report: `verify2.md` (2026-12-18; N1 / N2 fixed, L1–L3 validly left, one new serious P1, minor m1–m9). Each item was
reproduced first (P1 with the reviewer's script as written, under bash: rc 0 `DRY RUN OK` with the mistyped file, git's
`fatal:` on stderr). Fix shape: ONE rule instead of a guard per call — two helpers, `git_read` (output read as a verdict)
and `git_test` (a yes/no exit, 0 / 1), both exit 2 with one stderr line on any other git failure; every verdict read uses them.

| id | disposition | evidence |
|---|---|---|
| P1 | FIXED (class) | Repro after: good file rc 2 `code differs from HEAD … ?? runtimes/StrayLaneFile.kt`; mistyped file rc 2, 1 stderr line `ab-arms.sh: REFUSED — git status failed (rc 128) in <root>: fatal: Invalid pathspec magic 'exlude' in ':(exlude)*.md'`, no DRY RUN OK. Siblings fixed: the tracked-changes read (preconditions), both pre-arm reads in run_arm, the restore check's tracked read, the --against `diff --quiet` (rc ≥ 2 was read as "differs" with an empty reason), `show-ref` ×2, `merge-base --is-ancestor` ×2. Tests: T5b3, T5b4, T6g, T6h, P6. Mutants MP1–MP9, MP11 all RED (mirror copies; control green; W unchanged). DEVIATION 7(a)(b)(d) |
| m1 | FOLLOW-UP | changes a verdict the frozen runner gives; listed |
| m2 | FOLLOW-UP | the text is part of a record (build-hashes.txt); listed |
| m3 | FOLLOW-UP | seven tests, not a few lines; listed (the pre-arm stop's new branch is tested by T6g) |
| m4 | FIXED | whole-second check before any git write: `AB_POLL_SEC=0.5 … --run` → exit 2 `want whole seconds`. Test G3c (stub readers, so a mutant cannot reach the real hasher); mutant MP10 RED. DEVIATION 7(c) |
| m5 | FOLLOW-UP | frozen-parity input handling of ab-diff; listed |
| m6 | FIXED (note) | the FOLLOW-UP now says 127 is bash 3.2's, measured here, and bash 5 is unmeasured |
| m7 | PARTLY FIXED | banner `G1-G10` → `G1-G12` (transcript only); the exit-with-count collision listed under FOLLOW-UPS |
| m8 | ORCHESTRATOR REQUEST | item 5: the hasher does not get `--code-paths`; the §3 call is fixed, so the change is requested, not made |
| m9 | FOLLOW-UP | listed |

Mutations (round 3; driver `mutations.round3.sh.txt`, output appended to `mutations.out.txt`; each on a fresh mirror copy of
tools/titan's top-level files under mktemp -d; ab-arms.sh ce1b2c14… and ab-arms.selftest.sh before = after):
- MP1 code_dirty through bare `gitr` (the reviewer's P1 shape) → RED (T5b3)
- MP2 the precondition `CDIRTY=… || exit 2` dropped → RED (T5b3)
- MP3 the precondition `DIRTY=… || exit 2` dropped → RED (T5b4)
- MP4 run_arm's two `|| exit 2` dropped → RED (T6g)
- MP5 restore_tree's `|| exit 2` dropped → RED (T6h)
- MP6 git_read's rc check neutralised → RED (T5b3, T5b4, T6g, T6h)
- MP7 the --against `diff --quiet` back to bare `gitr` → RED (P6)
- MP8 git_test's rc ≥ 2 branch removed → RED (P6)
- MP9 (own) the failure message grows a second stderr line (the usage) → RED (T5b3, T5b4)
- MP10 the whole-second check removed → RED (G3c, and the checks after it)
- MP11 (own) the stage dir no longer named on a mid-run failure → RED (T6g, T6h)

Tests, three environments (`node --test tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`; camp-sim with the same files):
- local inputs: `# tests 22` · pass 22 · fail 0 · skipped 0
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 22` · pass 20 · fail 0 · skipped 2
  (the two local-run differentials, "no gate runs on this machine")
- campaign-like (`camp-sim.sh <CAMP> "$(mktemp -u)" …`): `# tests 22` · pass 22 · fail 0 · skipped 0
- no Python in this lane (TITAN_PYTHON irrelevant). Not run: bash 5 / GNU userland (none on this host); the new code uses only
  bash 3.2 constructs (`local`, `$(…)`, `(( ))`, `${VAR:+…}`) and git exit codes, and `shellcheck -S warning ab-arms.sh` is clean.

Goldens (re-run 2026-12-18T16:31Z, `goldens.out.txt`): row 1 IDENTICAL (cmp, sha256 8cf0f8a7…, rc 2, stdout 0 B); rows 3 / 4
shared == frozen (mirror from `git archive HEAD`, blob 13121a32…) == vendored, 3110 B (98901093…) and 3808 B (28ea03ce…), also
through `--runs-root <CAMP runs> --only-runs-root` with the env unset; row 2 and row 5 (self-test `diff`, 9 / 9) green in all
three environments; row 5b (`skeptic-e2e.out.txt`) re-run: frozen / shared rc 0/0, 7/7, 7/7, 15 × SAME, refs / status same —
byte-identical to the verify-round record but for its header time. ab-diff.mjs was not changed this round (ee553620…).

Hygiene: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan` → no `!!` line; `git status --short --
'tools/titan/results/wave5*'` empty; `git status --short --untracked-files=no` empty; no `tools/titan/runs` / `tools/wpt` in
W and no symlink at W's top or under `fixtures/ab`; forward-use grep (`wave[0-9]{2}` outside comment lines) empty for both
tools; no `runs/wave<digits>-` code line in either test; no child `node --test`. Self-test transcript: 116 `as required`,
0 `NOT as required` (= 18+2+1+6+21+10+11+12+26+9).

## ROUND 4

Inputs: `cross/write-safety.md` WS-S1, `verify3.md` S1, the orchestrator's YES on m8. Each item reproduced first: WS-S1 with the
reviewer's script (parameterised, a FRESH holder per start mode) — before the fix routes A (ceiling at the holder and at
`tools/`), B (CDPATH `.` and absolute), C (PATH bare name), D (stdin, `bash -c`) and a symlink through PATH from `/` all ran
the arm in the holder (rc 7, reflog +3, build-hashes.txt ` M`, pool marker gone); after: all eleven start modes exit 2 with
nothing touched (control and A-C, E, GIT_DIR: `shares its git repository (<holder>/.git)`; D: `cannot locate this script's own
file`; a holder whose store git cannot read: `cannot tell which git repository holds this script`). verify3 S1: under
`LC_ALL=fr_FR.UTF-8` the round-3 tree had T5b3 red (verify3's measurement); now green.

| id | disposition | evidence |
|---|---|---|
| WS-S1 | FIXED (class) | `ab-arms.sh`: `${BASH_SOURCE[0]}` seed (empty → HERE empty), `unset CDPATH` plus git's location / discovery variables for the whole run, the guard FAILS CLOSED (empty HERE → refuse; an empty common dir counts only when no `.git` / bare store sits at or above the dir, checked on the filesystem not from git's text; stores compared with `-ef`). Siblings closed: GIT_DIR / GIT_WORK_TREE redirection (the arms' own git calls, not only the guard), `--help` from stdin (exit 2, one reason). Tests G13a-i, G14a-b; mutants MR1-MR7, MR11 RED. DEVIATION 8(a)(b) |
| verify3 S1 | FIXED | `export LC_ALL=C` at the top of the self-test; the runner's git calls (`gitr`, `common_dir`, the revert check's `git apply`) carry `LC_ALL=C`. Test T5b3b runs the T5b3 refusal with `LC_ALL=fr_FR.UTF-8`; mutant MR10 (runner unpinned) RED on this host (Homebrew git has catalogs; on a git without catalogs the check cannot fail). MR12 (self-test export removed) GREEN as expected: no check reads git text the runner does not pin. Whole suite also run CI-like under `LC_ALL=fr_FR.UTF-8`: 22 / 20 pass / 2 skip. DEVIATION 8(d) |
| m8 | FIXED (decision YES) | the hasher gets `--code-paths "$CODE_PATHS_FILE"`; help text updated. Tests G8d (default file beside the runner reaches the hasher), G11c (an explicit file reaches it), forward-use assertion on the call line; mutants MR8 (flag dropped) and MR9 (default passed instead of the named file) RED. DEVIATION 8(c); ORCHESTRATOR REQUEST 5 updated (§3 line) |

Mutations (driver `mutations.round4.py.txt`, output appended to `mutations.out.txt`; every mutant a mirror copy under mktemp -d;
W digests before == after: ab-arms.sh 5ee22e95…, ab-arms.selftest.sh 87a56e72…): MR1 `$0` seed (reviewer route C) RED (G13d,
G13e) · MR2 CDPATH kept (route B) RED (G13c) · MR3 ceiling kept (route A) RED (G13a) · MR4 empty HERE accepted (route D) RED
(G13g-i, G1-G7) · MR5 fail-open repo test RED (G14a, …) · MR6 everything repo-shaped RED (G2, G8b, …) · MR7 GIT_DIR kept RED
(G13f) · MR8 / MR9 RED (G8d, G11c / G11c) · MR10 RED (T5b3b) · MR11 comparison never matches RED (G6, G6b, G6c, G13a…) ·
MR12 GREEN (explained above).

Tests (`tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`; the self-test now reports 130 checks = 18+2+1+6+22+10+11+12+39+9):
- local inputs: `# tests 22` · pass 22 · fail 0 · skipped 0
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 22` · pass 20 · fail 0 · skipped 2
  (the two local-run differentials, "no gate runs on this machine"); the same with `LC_ALL=fr_FR.UTF-8 LANG=fr_FR.UTF-8`: identical
- campaign-like (`camp-sim.sh <CAMP> "$(mktemp -u)" tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`): `# tests 22` · pass 22 · fail 0 · skipped 0
- no Python in this lane. Callers (grep for ab-arms / ab-diff in `tools/titan/*.test.mjs`): gate-common, plan, readout —
  CI-like `# tests 68` · pass 55 · fail 0 · skipped 13; none breaks.

Goldens re-run 2026-12-20 (`goldens.out.txt`, e9e29a19…): row 1 IDENTICAL (cmp, 8cf0f8a7…, rc 2, stdout 0 B); rows 3 / 4 shared ==
frozen (mirror from `git archive HEAD`, blob 13121a32…) == vendored, 3110 B (98901093…) / 3808 B (28ea03ce…), also with the env
unset through `--runs-root <CAMP runs> --only-runs-root`; rows 2 and 5 green in the three environments; row 5b normal / noagainst
re-run byte-identical to `skeptic-e2e.out.txt` but for the header (file left as the round-3 record).

Refreshed digests (sha256): ab-diff.mjs ee553620… (unchanged, 159 lines) · ab-diff.test.mjs ab867b8e… (unchanged) · ab-arms.sh
5ee22e959f9792d785fdd4a0a3152712f77e5ad858bd2b1ac4b06732f99ecf2e (439 lines) · ab-arms.selftest.sh
87a56e722624e562d261fec020d2d706bb41542fc358d48c4e07134d57a560c5 (593 lines) · ab-arms.test.mjs
6430fcee32f3e7cf1514e7a5a515320392175be64717e88027a5d5585261e20f (88 lines) · fixtures/ab/* unchanged. Records:
`ab-arms.selftest.out.txt` c3fe541b… (130 as required, 0 NOT), `mutations.out.txt` 7ab9f0cd…, `mutations.round4.py.txt` cfd5960e….

Hygiene: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan` → no `!!` line; `git status --short | grep -v '^??
tools/titan'` empty; `git status --short -- 'tools/titan/results/wave5*'` empty; no symlink at W's top, no `tools/titan/runs` /
`tools/wpt`; no link was made into CAMP (scratch repos only, under mktemp -d); forward-use grep (`wave[0-9]{2}` outside comment
lines) empty for both tools; no `runs/wave<digits>-` code line in either test; no child `node --test`; `shellcheck -S warning
ab-arms.sh` clean (the self-test's two warnings are pre-existing lines). FOLLOW-UP (unchanged in kind): ab-arms.sh is 439 lines
against the 300 target (DEVIATION 2).

## CLOSING STEP

Inputs: `verify4.md` N1, `cross/contract-audit.md` S1, `cross/linux-ci.md` S1 (the class, scanned in this lane's shell). Nothing
else was changed; no new review was started.

| id | disposition | evidence |
|---|---|---|
| verify4 N1 | FIXED (test added) | self-test check G6d: `git -C rg worktree add -q -b side <S>/rg-wt HEAD`, then the runner held in rg (`rg/bin/ab-arms.sh`) with `--root <S>/rg-wt --run`, working stub readers and a pool → exit 2, `shares its git repository (<rg's own store>)`, worktree / shared refs / pool markers untouched; the worktree and branch are removed after. The runner itself was already right (no code change). Mutant X10 (`common_dir` reads `--git-dir`) now RED: G6d (exit 0, the arm ran in the worktree) and G13i (pool markers gone); guard 38/40 |
| contract-audit S1 | FIXED (root cause found; test made deterministic) | see "S1 root cause" below. Self-test: every scratch repo gets `gc.auto 0`, `maintenance.auto false`, `gc.autoDetach false` (make_repo); new check P6a asserts BEFORE the runner runs that the tree id is 40 hex, was a loose file, is deleted, no pack exists, and `git cat-file -e` fails; every failing check now prints the latest runner()/runner_e() call's captured stdout and stderr (`bad()` → `dump_last`, lines prefixed `     \| `, so the driver's check count cannot be fooled). 48 runs of the section, 24 under self-made CPU load: 0 failures, 0 packed scratch repos |
| linux-ci S1 class | FIXED (3 sites in ab-arms.sh, 1 in the self-test) | see "SIGPIPE scan" below. Two new checks pin the two sites that can actually break: T6i (fail) and AB5 (against) |

### S1 root cause (measured, not guessed)

The failing run's scratch dir survived (`$TMPDIR/ab-arms-against-fyUh1K/work`, the depth-1 run of 22:27:04). In it: `rx.err`
empty, `rx.out` = the `HEAD differs from it in code ( 1 file changed, 1 insertion(+))` refusal, so `git diff` READ the tree.
`rx/.git/objects/pack/` held `pack-7e7f9cfe….pack` + `.idx` + `.rev` + a `multi-pack-index`, plus `objects/info/packs` and
`info/refs`, all stamped 22:27:04, holding 25 objects: everything up to the `K: code` commit, the deleted root tree
`117432bb…` included (`git cat-file -t` → tree; no `objects/11/` loose dir). The block commit's objects are loose and newer
than the pack. So a repack ran between the K commit and the block commit, while the self-test was only running two
`rev-parse` reads — i.e. git's post-commit auto maintenance (`git maintenance run --auto --quiet --detach`, seen with
GIT_TRACE), detached into the background. The `rm -f` of the loose file then removed one of two copies.

Which git: the reviewer's depth-1 environment runs `env -i PATH=…:/usr/bin:/bin`, i.e. `/usr/bin/git` = Apple Git 2.54.0
(Git-157); this session's PATH has Homebrew git 2.51.1 first. Measured on a make_repo-shaped history (5 commits, ~25
objects): Apple 2.54 packed 5 / 60 and 6 / 80 repos (about 7-8 %), Homebrew 2.51 packed 0 / 60; with `gc.auto 0` +
`maintenance.auto false` Apple 2.54 packed 0 / 80. Among the 1315 `ab-arms-*` scratch dirs left in `$TMPDIR` by all
sessions, seven repos carry such a pack (r5, r6, r7, r7b, ra ×2, rx), which is why it showed as one P6 failure in 11.
(Which auto task fires on so few objects was not pinned down; the evidence above does not depend on it.) The other two
candidates are ruled out: both sides do NOT have the same tree id (XOLD is the commit before K, HEAD is after it), and the
loose path `objects/${XT:0:2}/${XT:2}` is right for SHA-1 ids (P6a now also checks the file existed before the rm).

Repro on demand: MC6 below adds `git -C rx repack -q -a -d` before the rm in the PRE-closing self-test → exactly the
reviewer's line (`P6 … exit 2 (want 2), 0 stderr line ('…')`). With the closing self-test the same repack (MC4) makes P6a
say why (`was a loose file (no) … (1 packs)`) and P6 prints rx.out (the `differs` refusal).

Determinism runs (`against` section alone, W's files, scratch under one mktemp -d, nice -n 19):

| set | git | runs | failures | packed scratch repos (ra, rx) |
|---|---|---:|---:|---:|
| idle | Homebrew 2.51.1 | 12 | 0 | 0 |
| idle | Apple 2.54.0 (`env -i`, empty HOME, GIT_CONFIG_NOSYSTEM=1, LANG=C.UTF-8) | 12 | 0 | 0 |
| load: four `yes > /dev/null` started by me, killed by pid after | Homebrew 2.51.1 | 12 | 0 | 0 |
| load: same, run in parallel with the row above | Apple 2.54.0 | 12 | 0 | 0 |

48 runs, 24 under load, 0 failures. (Before the fix, the pristine section ran 42 times under Homebrew git, 32 of them under
six `yes` loads, with 0 failures: Homebrew 2.51 does not auto-pack these repos, so load alone never reproduced it.)

### SIGPIPE scan (cross/linux-ci S1 class)

Every pipeline in `ab-arms.sh` and `ab-arms.selftest.sh` whose reader can exit before its input ends (`head`, `grep -q`,
`grep -m`, `awk … exit`, `sed …q`) was listed; here-strings, file arguments and draining readers (`cut`, `tr`, `wc`, `sort`,
`sed` without q, `git apply`, `grep -c`/`-v`, a `while read` loop) were left as they are.

| site | before | after | could it break? |
|---|---|---|---|
| ab-arms.sh `git_failed` | `why="$(gitr … 2>&1 >/dev/null \| head -1)"` | `why="$(gitr … 2>&1 >/dev/null)"; why="${why%%$'\n'*}"` | not on any input reached (git's error is one or two lines); shape only (MC3 GREEN, expected) |
| ab-arms.sh --against MISSING read | `grep -E "^$p " <<<… \| grep -q "=MISSING"` | `grep -q "=MISSING" <<<"$(grep -E "^$p " <<<…)"` | YES, a wrong verdict: once the platform's lines outgrow the pipe buffer, `grep -q` quits at the first match, the writer dies of SIGPIPE (141) and pipefail made the `&&` false, so a MISSING install was not refused (measured: `NOT flagged (rc 141 0)`). AB5 pins it (MC2 RED) |
| ab-arms.sh read-out echo (step 8) | `grep -vE '^\s*$' … \| head -24 \| cut -c1-170` | `… \| awk 'NR <= 24' \| cut -c1-170` | YES, a stray stderr line: with SIGPIPE ignored by the caller (inherited across exec), a long read-out made grep print `grep: stdout: Broken pipe` (BSD; GNU says `write error`) once per arm. T6i pins it (MC1 RED, 2 stderr lines) |
| selftest D1 label | `$(refused … \| head -1)` | `$(refused … \| awk 'NR == 1')` | label text only |

The self-test's other early-exit readers read files or here-strings (`grep -q … file`, `awk … exit' "$1"`), which cannot
break a writer. Same output on every input the tests and goldens use: the read-out echo prints the same 24 lines.

### Changes (W, owned files only)

- `ab-arms.sh` (444 lines): the three SIGPIPE sites above, each with a comment. No behaviour change on any input that did
  not break before.
- `ab-arms.selftest.sh` (633 lines): `dump_last` + LAST_OUT / LAST_ERR (set by runner / runner_e, cleared before P6a, set
  after the T6i subshell); make_repo's three config lines; G6d; P6a; AB5; T6i (+ the read-out stub's `STUB_ABDIFF_LINES`);
  the D1 label; the against banner (`P1-P6, AB2-AB5`).
- `ab-arms.test.mjs` (88 lines): pinned check counts fail 10→11, against 12→14, guard 39→40 and their titles. The number of
  `test()` entries is unchanged (22 for the lane).
- Records: `ab-arms.selftest.out.txt` refreshed (134 as required, 0 NOT = 18+2+1+6+22+11+11+14+40+9; paths redacted);
  `mutations.closing.sh.txt` (new, the closing mutant driver); its output appended to `mutations.out.txt`.

### Mutants (driver `mutations.closing.sh.txt`, each a mirror copy of tools/titan's top-level files under mktemp -d)

The `NOT` figure printed by the driver includes the self-test's verdict line; the real failing checks are named here.

- C0 control (closing code; against + fail + guard) → 65 / 65 as required
- X10 `common_dir` reads `rev-parse --git-dir` (verify4 N1) → RED: G6d (exit 0), G13i
- MC1 read-out echo back to `| head -24` → RED: T6i (2 stderr lines `grep: stdout: Broken pipe`)
- MC2 MISSING read back to `grep | grep -q` → RED: AB5 (exit 0, `MATCH`)
- MC3 `git_failed` back to `| head -1` → GREEN, expected (no input reaches a long git error; listed for honesty)
- MC4 the self-test packs rx before the rm (the measured root cause) → RED: P6a (`was a loose file (no) … (1 packs)`), P6, with rx.out printed
- MC5 the loose path computed wrongly (`${XT:3}`) → RED: P6a (`was a loose file (no)`), P6
- MC6 the PRE-closing self-test + the same forced repack → RED: P6 with the reviewer's exact line (`exit 2 (want 2), 0 stderr line ('…')`)
- W digests before == after the driver: ab-arms.sh 49c6258e…, ab-arms.selftest.sh b5b44db3…, ab-arms.test.mjs 51a8a7d9….

### Tests (`node --test tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`)

- 1 local inputs (`TITAN_RUNS_ROOT=<CAMP>/tools/titan/runs TITAN_TREE_ROOT=<CAMP>`): `# tests 22` · pass 22 · fail 0 · skipped 0
- 2 CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 22` · pass 20 · fail 0 · skipped 2
  (the two local-run differentials: "no gate runs on this machine")
- 2b CI-python (`… TITAN_PYTHON=<scratchpad>/ci-py/bin/python3`): `# tests 22` · pass 20 · fail 0 · skipped 2 (same two; no
  Python in this lane, so nothing changes with the interpreter)
- 3 campaign-like (`camp-sim.sh <CAMP> "$(mktemp -u)" tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`): `# tests 22` · pass 22 · fail 0 · skipped 0

### Goldens (re-run 2026-12-20, after the changes)

Row 1 IDENTICAL (cmp with `wave55-gate/final/ab-drop-L6-U2.refused.txt`, rc 2, stdout 0 B); rows 3 / 4 IDENTICAL to the
vendored frozen outputs through `--runs-root <CAMP runs> --only-runs-root` with the env unset; rows 2 and 5 (the CI
differential and self-test `diff`, 9 / 9) green in all four environments; row 5b (the skeptic's `e2e.sh`, extracted from
`skeptic.md` into scratch): normal rc 0/0, noagainst rc 7/7, 5 / 5 records SAME in each, refs / status same — as in
`skeptic-e2e.out.txt`. ab-diff.mjs, ab-diff.test.mjs and fixtures/ab/ are unchanged.

### Digests (sha256, after the closing step)

ab-arms.sh 49c6258ea70d447c7a8dbe6d8e700f62663d7a5b7817b2ececab74f916aff0d4 · ab-arms.selftest.sh
b5b44db3595b48d38dd5409ead53f5364184b555c036fdce48a2cdf2d0629947 · ab-arms.test.mjs
51a8a7d9b56e57c2ebb4e36bc149d88186be5e2684c1673bba0f60ae7ffe92e5 · ab-diff.mjs ee553620… · ab-diff.test.mjs ab867b8e… ·
fixtures/ab/* unchanged · records: ab-arms.selftest.out.txt a73bdb4e…, mutations.out.txt 6e181317…,
mutations.closing.sh.txt 6137d867….

### Hygiene

`GIT_OPTIONAL_LOCKS=0 git status --short | grep -v '^?? tools/titan'` → empty; `git status --short --ignored -- tools/titan`
→ no `!!` line; `git status --short -- 'tools/titan/results/wave5*'` → empty; no symlink at W's top, no `tools/titan/runs` /
`tools/wpt` in W; no link into CAMP (the only CAMP reads: its runs via `--runs-root` and camp-sim's clones); every scratch
under one `mktemp -d`; the load processes were mine and killed by pid; forward-use grep (`wave[0-9]{2}` outside comment lines
of ab-arms.sh) empty; no `runs/wave<digits>-` code line in the test; `shellcheck -S warning ab-arms.sh` clean (the
self-test keeps its three earlier warnings).

### ORCHESTRATOR REQUESTS (closing step)

1. Docs test count: unchanged — the lane still adds 22 tests (`# tests` 22 in all four environments). No README, fixtures
   README or code-paths.txt change is requested by this step (requests 1-3 above still stand as written).
2. For the whole toolkit (observation, not this lane's file): git's post-commit auto maintenance on Apple Git 2.54 packs
   ~7 % of tiny scratch repos in the background. Any other self-test that deletes or inspects LOOSE objects, or compares
   `.git/objects` listings, in a scratch repo can flake the same way; `git config gc.auto 0; git config maintenance.auto
   false` in each scratch repo closes it. (land-units.selftest.sh was not inspected for this; it is not this lane's file.)

### FOLLOW-UPS (closing step)

- verify4's minor X2, X5, X6, X7, X8 stay as listed there (fail closed or equivalent; not in this step's items).
- DEVIATION 2 unchanged in kind: ab-arms.sh 444 lines, the self-test 633 (target 300).

STATUS: COMPLETE
