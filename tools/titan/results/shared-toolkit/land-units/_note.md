STATUS: COMPLETE (closing step 2026-12-21; see CLOSING STEP at the end)

# land-units lane note

Builder run 1, 2026-12-18. Shared engine `tools/titan/land-units.sh` = the wave-55 patch-delivery landing engine
(`tools/titan/results/wave55-plan/land-units.sh`, blob `b1966f33d4f6e434c5315a1f3c15d9fac44a2007`), with every per-wave
constant and table moved into a tables file passed by `--tables`.

## FILES

| file | sha256 | lines |
|---|---|---|
| tools/titan/land-units.sh | fc329e6bbedd98067fbfa23137c7deebc1ded1aa47a764cb8770f1342b4baadf | 765 |
| tools/titan/land-units.selftest.sh | a91ad3545aa68182204b4572f9f411b379b666777a402ea6e71fa9d155970f1c | 648 |
| tools/titan/land-units.test.mjs | 4e334c370630491e38b1fa0f9f71fd1f285769e848e70274506c3b3e95affb83 | 269 |
| tools/titan/fixtures/land-units/wave55.landing.tables | d67a7eddc27e8e714f65c0c68ddc99cec74b49b637f84ca6d247ebc477f37139 | verbatim from the frozen script |
| tools/titan/fixtures/land-units/goldens.json | d7bd10fbad065eaf142da46112766b85854280e42ca90b511e6121dbbe08e16c | synthetic (commits + replay recipe, `runs: []`) |
| tools/titan/fixtures/land-units/README.md | 34bb6a3b2766a8cbd896e64cec5397cc09795a47aaa49bddf889285119d0109d | file-by-file provenance |

Kept beside this note: `golden-proofs.txt` (the golden commands with their cmp/diff verdicts), `golden-check.replay.txt`,
`golden-land.replay.txt` (raw replay output), `selftest.txt` (a full self-test run, 246/0, refreshed in round 4), `mutations.txt`.

Ignored-files check: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!' | grep land-units` printed
nothing. `git ls-files --others --ignored --exclude-standard` on every owned path also printed nothing.
Forward-use grep `grep -nE 'wave[0-9]{2}' tools/titan/land-units.sh` matches only comment lines 8 and 10 (the provenance
lines). No code line of the test file spells `runs/wave<NN>-` or `'runs', 'wave<NN>-'`. No symlinks under fixtures/.

## CLI

```
land-units.sh --tables <file> --manifest <file> --exp <expectations.json> --root <dir> [--check] [opts]
land-units.sh --tables <file> --manifest <file> --exp <file> --root <dir> --contingency <L:U> [--check]
land-units.sh --tables <file> --manifest <file> --emit-manifest      (--manifest must not be a directory)
land-units.sh --tables <file> --print-order
(--check / --contingency, --emit-manifest and --print-order are alternatives: combining them is a usage error, exit 2)
opts: --hold L:U[,L:U]  --only L1[,L4]  --from L:U  --no-revert-dry-runs  --live
env:  TMPDIR (export dir; refused inside --root), LAND_FAULT_AT=<L:U>, LAND_FAULT_EXIT=<n> (rehearsal of an unplanned error)
exit: 0 ok · 1 a verdict: --check found defects, or an ORDER / CONSTRAINTS rule fired · 2 nothing judged, nothing touched:
      refused, usage, an unreadable / empty / CRLF / binary / ill-formed tables file, an unreadable --exp or manifest, node
      absent or failing, a failed --emit-manifest, --root with no commit, a failed git / find / pgrep / tar / cp child
      whose output is read, a stdout that cannot be written (closed, read-only, or breaking later: a reader gone with
      SIGPIPE ignored, a full disk — closing step), no lsof / /proc with a pid to judge, any unplanned error — one stderr line ·
      3 stopped mid-landing (restored; or stopped between units because the report could not be written) · 70 mutating call in --check
```

No inputs are resolved next to the script. Nothing has a default tree. The manifest and plan ok-lines print the file by
basename, as the wave-55 records do. The tables file has a header of `key: value` lines and the blocks
`[ORDER] [OPTIONAL] [CONSTRAINTS] [FORCE_ADD] [MANIFEST]`:

- Required header keys: wave, subjectPrefix, laneDirPrefix, laneIds, landedBy, planRef, commitTrailer, freshSecs,
  recordsSubject, recordsBody.
- Optional header keys: forceAddLane, forceAddNote, c12, seam.<tok>, sharedOk.
- The format is documented in fixtures/land-units/README.md.

The busy pattern is `gate-driver\.sh|section-runner\.sh|test-all\.sh|provision-devices\.sh|ab-arms([0-9]+)?\.sh`.
Without lsof, the engine falls back to reading `/proc/<pid>/cwd`. Freshness is checked with node (no `stat -f` / `stat -c`).

`land-units.selftest.sh <scratch-dir> [<engine>]`:

- `LU_SELFTEST_ONLY="A B …"` picks the sections. It refuses a scratch dir inside the repo that holds it.
- A pgrep shim comes first on PATH. It lists only the pids the self-test planted, filtered by the engine's own `-f` pattern.
- It also sets `GIT_CEILING_DIRECTORIES` and `TMPDIR` under the scratch dir.

## GOLDENS

| # | command | expected record | result | CI |
|---|---|---|---|---|
| G1 | `land-units.sh --tables fixtures/land-units/wave55.landing.tables --manifest <tmp> --emit-manifest` | tools/titan/results/wave55-plan/landing-manifest.json (blob b378d575) | IDENTICAL (cmp) | yes |
| G2 | the tables' ORDER/OPTIONAL/CONSTRAINTS/FORCE_ADD rows and constants vs frozen land-units.sh lines 82-178 (blob pinned by sha1 in JS) | tools/titan/results/wave55-plan/land-units.sh | IDENTICAL (row-for-row equality) | yes |
| G3 | the frozen land-units.sh (copied to a scratch mirror; blob pinned) vs the shared engine, `--check --only L6 --root <synthetic git-init repo>` (L6 lane dir with unit-U1/U2/U3 patches + note; synthetic L6-only expectations.json; shims for mktemp name, pgrep, BSD `stat -f %m`) | the frozen engine's own output | DIFFERENTIAL(frozen blob b1966f33, synthetic L6 repo): stdout, stderr and exit byte-equal | yes |
| G4 | the same pair, landing mode (fixed GIT_AUTHOR/COMMITTER dates, same repo path) | the frozen engine's commits | DIFFERENTIAL(frozen blob b1966f33, synthetic L6 repo): 4 commits with byte-equal ids, trees and messages; output byte-equal | yes |
| G5 | `--check` replay at b4f64963 in a `git clone --shared --no-checkout` throwaway. Lane dirs and force-add files come from fb94a502 via git archive, backdated 2026-10-11 | wave55-gate/landing/check-shared.txt and check-throwaway.txt | PROJECTION(root-and-export-dir: lines 2-3 dropped) | no (local-history; commits b4f64963, fb94a502, 5bbc2a41; green 2026-12-18) |
| G6 | landing replay, same throwaway | wave55-gate/landing/land-units.run.txt, plus `git log --format=%T%n%B b4f64963..5bbc2a41` | log of 28 commits IDENTICAL (cmp: trees + full messages). Output PROJECTION(root-and-export-dir + LANDING root + 8-hex new commit ids): identical. 32 lines differ before projection | no (local-history; same commits; green 2026-12-18) |

The commit SHAs of G6 cannot match: the original's committer/dates are not reproducible (a 4-second spread). Its trees
and messages do match. G1-G4 need only tracked files plus node, bash and git, so they run on CI. A simulated depth-1 CI
checkout (`git archive HEAD` + this branch's files, `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`)
ran 15 / pass 13 / skip 2: G5 and G6 skipped via gitCommitOrSkip.

## TESTS

15 top-level tests (static list), in `tools/titan/land-units.test.mjs`:

- unit: `cli` (symlink in os.tmpdir(), no args → exit 2 + usage line)
- unit, the ported self-test, one per section, with pinned PASS counts:
  - A 27: real path on wave 97. This is the end-to-end test on a synthetic plan for a wave that does not exist, passed by `--exp`.
  - B 59, C 19, D 15, E 24, G 10, R 92 (skeptic round: B +9, E +5, R +12; verify round: B +2, R +9; round 3: R +19; round 4: R +31)
- unit: `forward use` (no code line holds a wave literal)
- golden (CI): G1, G2
- differential (CI): G3 (plus the pinned --emit-manifest exit-code difference, round 3), G4
- local-history: G5, G6

Self-test total: 246 passed / 0 failed (round 4). The two shell files pass `bash -n` on macOS /bin/bash 3.2.57, and the runs above
used that bash. No GNU bash was available locally; the ubuntu path is covered by design (node in place of `stat`, a
/proc fallback in place of lsof), not by a run.

- With local inputs: `# tests 15  # pass 15  # fail 0  # skipped 0`
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: `# tests 15  # pass 15  # fail 0  # skipped 0`
  (the history commits are in this clone's object store; on a depth-1 CI clone G5/G6 skip, as in 13/2 above)

No Python.

## MUTATIONS

Every mutation edits a COPY under mktemp. The test reads it through `LAND_UNITS_ENGINE` / `LAND_UNITS_TABLES`. Only the
named test ran, and each FAILED. The owned-file sha256s were identical before and after (listed in mutations.txt; the
same as FILES).

- cli: no arguments exits 0 silently → FAILED
- selftest A: freshness refusal disabled → FAILED
- selftest B: busy pattern reverted to the per-wave `ab-arms5[0-9]` → FAILED. The first run was NOT CAUGHT because the pgrep
  shim ignored the pattern. The shim now filters planted pids by the engine's `-f` pattern; the re-run was caught.
- selftest C: the revert dry-run never reverse-applies → FAILED
- selftest D: a missing force-add file is not an error → FAILED
- selftest E: the STATUS: COMPLETE rule disabled → FAILED
- selftest G: any unit accepted as a contingency → FAILED
- selftest R: the shared-git-store refusal disabled → FAILED
- forward use: `${SUBJ_PREFIX:-wave55}` default in code → FAILED
- golden G1: one ORDER note changed in a tables copy → FAILED
- golden G2: a CONSTRAINTS row edited in a tables copy → FAILED
- differential G3: the idle-host line reworded → FAILED
- differential G4: the commit body drops the patch sha256 list → FAILED
- local-history G5: the C12 label dropped → FAILED
- local-history G6: planRef loses its section in a tables copy → FAILED
- Skeptic round: one mutation per new or changed check, each on a COPY (list with the failing ids in mutations.txt):
  S1 R22-R24, S2 A13, S3 R3b, S4 B48-B51, S5 B52/B53/B55, S7 R26 / R27-R28 / R29-R32, S8 G6, S9 E12-E13 / E14-E15 → all
  FAILED. G2's new header assertions: each of 8 header values changed alone in a tables copy → FAILED.
- Verify round (mutations.txt, last block): N1 $0 seed → R33 R34 R37 R38; fail-closed line deleted → R39; guard deleted →
  R11 R12 R22-R24 R33-R39; the pre-round guard → R33 lands (exit 0, commits 1 → 4); N2 --only check before the banner →
  R8b; N5 catch-all removed → B55 B56 B58; N4 `laneIds … L8` in a tables copy → G2. All FAILED. M1-M5 ran on the engine
  before the N5 edit (the N1 lines are the same in both).

## DEVIATIONS FROM CONTRACT

- The engine is one 724-line file (round 4), over the ~300-line split target. Splitting needs a second owned path (e.g. a sourced
  lib), and §3 does not list one for this lane. The frozen engine was 670 lines in one file. The self-test is 604 lines
  for the same reason.
- `--exp` is required for --check and landing. The frozen engine only WARNed when the plan was absent. §3 makes every
  input explicit, and a silent skip of the plan check would weaken the gate. There is no `--wave` flag.
- Wording and printing changes:
  - Every `REFUSED`/usage text names the new flags.
  - The force-add "MISSING" message says "(the tables' [FORCE_ADD])" instead of citing wave-55 prose.
  - `--print-order` prints a generic force-add line.
  - None of these lines appear in the wave-55 records (G1-G6 stay byte-equal).
- Skeptic round, behaviour added beyond the frozen copy (no wave-55 record holds these cases; G1-G6 unchanged):
  - The plan agreement refuses a plan that lacks a SELECTED lane ("the plan has no lane L1 (selected from the table)"),
    and reads --exp with JSON.parse whatever its name (the frozen copy used require()).
  - The modes are exclusive; `--manifest <dir>` is refused; a failed `--emit-manifest` removes its temp file.
  - The records-commit path filter reads `git diff-index -z` (raw bytes), so a non-ASCII lane file lands; the note's
    `patch:` line is matched as a literal prefix (awk), not a sed pattern built from the file name.
  - The engine finds its holder repo from its real path (symlinks resolved) for the same-git-store refusal, seeded from
    `${BASH_SOURCE[0]}` (verify round N1). Code that came from no file (`bash -s < land-units.sh`, `bash -c "$(cat …)"`)
    is refused, exit 2, "cannot locate this engine's own file", before --root is touched; the frozen copy had no such
    guard (no wave-55 record runs it that way).
  - A plan that parses but cannot be walked (`{"lanes":{"L1-alpha":null}}`, `null`) is ONE line
    `ERROR   plan: --exp <name> is not a JSON plan: <message>` (exit 1); the frozen copy printed a node stack, one
    `could not be read` line per stack line (verify N5). `[]` and a bare string now say "the plan has no lane L1" (the
    unpinned "is not a JSON object" line was folded into the catch-all). No differential test feeds such a plan.
- Refusal output vs the frozen copy (skeptic S8), after this round: `--only L9` prints banner, root, HEAD lines, then the
  refusal, as the frozen copy does (equal up to the random mktemp export-dir name); `--contingency L9:X` / `foo` print
  only the refusal, byte-equal on wave 55's tables ("(L1:NB-ios-b or L5:U1-ios-LRM)" is now generated from the table's
  contingency rows). Exit 2 in all cases.

- Round 3 (verify2 X1, m1-m5), differences from the frozen copy, each with the input that shows it (no wave-55 record
  holds any of these inputs; G1-G6 unchanged):
  - `--emit-manifest` that fails: frozen exits with the child's status and the child's own stderr line (127 and
    `node: command not found` with a failing node; 1 and bash's `…: Permission denied` into a read-only dir); shared exits 2
    with ONE line `--emit-manifest failed: <path> was not written (<child's first line>)` and leaves no temp file. Pinned
    in the G3 differential test (`emitDifference`: a node shim exiting 127, frozen 127 vs shared 2) and in R25 / R48.
  - An exit status the engine did not plan (anything but 0, 2, 3, 70, or 1 marked as a verdict): frozen leaves with it;
    shared exits 2 with one engine line. Input: `LAND_FAULT_EXIT=1` / `=127` (a new rehearsal knob; R50 / R51).
  - The landing ends with an explicit `exit 0`; frozen ended with the status of `git status --short | head -20`.
  - `--root` = a repo with no commit: frozen printed three raw `fatal:` lines and `SUMMARY  5 error(s)`, exit 1; shared
    exits 2, one line "has no commit (HEAD does not resolve)" (R56).
  - Unreadable --exp / manifest: frozen reported a plan error / a manifest DRIFT (exit 1); shared exits 2, one line (R53, R58).
  - A plan agreement that printed no OK/BAD line: frozen printed no plan line at all and judged on; shared exits 2,
    "ended without a verdict line" (R57).
  - `-h` on code read from stdin: frozen printed `sed: : No such file or directory`, exit 0; shared exit 2, one line (R54).
  - node absent from PATH: exit 2 before the tables are read (R49). The frozen copy had no check.
  - The tables file (no frozen counterpart; exit 1 in rounds 1-2): unreadable, empty, CRLF, NUL bytes, or ill-formed
    (missing / unknown keys, the plan passed as the tables) → exit 2, one line (R14, R16, R43-R47).
  - The same-git-store refusal (no frozen counterpart) now also fires under an exported CDPATH, a GIT_CEILING_DIRECTORIES
    above the engine, and an engine path typed in another letter case (R40-R42).
  - Kept as in the frozen copy: exit 1 for an ORDER / CONSTRAINTS rule that fired (also under --print-order), and for
    --check's SUMMARY with errors; the preflight refusal of a landing with errors stays exit 1.

- Round 4 (verify3 S1, verdict-integrity S3), differences from the frozen copy, each with the input that shows it (no
  wave-55 record holds any of these inputs; G1-G6 unchanged, the G3/G4 differentials green — none depends on these paths):
  - A lane file listed by find and gone by the stat (lane dir otherwise backdated): frozen counts it NOT fresh (its
    `stat` prints an error, `m` is empty, `(( NOW - m < secs ))` is false) and lands; shared counts it fresh — the landing
    refuses (exit 2), --check warns (R67-R70). Measured on the shared side; the frozen side read from its line 459 and a
    bash check of `m=""; (( NOW - m < 120 ))` (false).
  - A fresh file with a newline in its name: frozen splits it into two names, both fail `stat`, neither is fresh; shared
    stats ONE name and prints it with the newline as `\n` (R74).
  - A child scan that fails — find on an unlistable lane subdir (R75) or the patch listing (R76), pgrep status >= 2 or
    absent (R77), `git diff-index --quiet` (R78), `git ls-files` (R79), `git log` (R80), the plan-agreement node (R83),
    the export copy tar / cp (R84, R85), `git rev-parse --short HEAD` (R86): frozen read the empty output as a list or a
    verdict and went on (pgrep absent = not busy); shared exits 2 with one line. Mid-landing, a failed records filter
    (`git diff-index -z`) is exit 3 with one line and the unstage hint, nothing committed (R87-R88).
  - An unreadable lane note: frozen exit 1 with raw grep / awk lines; shared exit 2, one line (R81).
  - stdout closed or read-only, every mode: frozen exit 1 with six stderr lines (measured: a copy of the frozen script,
    `--print-order >&-`: two `echo: write error` lines, the banner, the inconsistent-tables line); shared exit 2, one line
    "cannot write to stdout", nothing written or landed (R59-R65); `-h` likewise (R66).

## ORCHESTRATOR REQUESTS

- tools/titan/README.md row: `land-units.sh | land a wave's delivered patches as its revert units (records commit + one commit per unit), --check read-only | --tables <wave>.landing.tables --manifest --exp --root; data: tools/titan/results/wave<NN>-plan/<wave>.landing.tables (example: fixtures/land-units/wave55.landing.tables); self-test: land-units.selftest.sh <scratch>`
- tools/titan/code-paths.txt (optional): the landing engine is not built into a device run. To keep editing it from
  marking the tree dirty in code, add
  `:(exclude)tools/titan/land-units.sh` and `:(exclude)tools/titan/land-units.selftest.sh`.
  If this is left out, the engine counts as code (more refusals, never fewer).
- CI: `land-units.test.mjs` takes ~80 s locally (the self-test sections build many tiny repos). It needs bash, git and node
  only. No git identity is needed: each throwaway repo sets its own.

## FOLLOW-UPS

- Some error texts still cite wave-55 plan prose: PLAN §8 step 3, briefs-audit §1, the TREES-line wording. They are not in
  the records and are harmless, but a later wave may want them generic or moved into the tables header. Left as-is to keep
  the port 1:1.
- The ubuntu/GNU path (the `/proc/<pid>/cwd` fallback, `sha256sum`) has not run on a GNU host. The first CI run is the proof.
- A malformed `[MANIFEST]` JSON block is reported by node's parse message ("[MANIFEST] is not JSON: ...") and exits 1
  with nothing left beside the manifest path (R25-R26); it is not checked earlier, at the tables-parse step.
- Paths with a newline in their name are still split by the records-commit filter (`-z` then `tr`); patch paths with
  non-ASCII names still come C-quoted from `git apply --numstat`. No tracked path in this repo has either.
- Round 3: an UNPLANNED bash error (an unbound variable, a builtin's error) still prints bash's own message, then the
  engine's one line `stopped by an unplanned error (status N)`, exit 2: two lines, not one. Folding bash's own line would
  mean capturing the engine's whole stderr and replaying it at exit, which reorders stderr against stdout in merged
  transcripts; no such error is known to be reachable (R50/R51 rehearse the path with LAND_FAULT_EXIT).
- Round 3: a plan that parses but is not this wave's shape (`null`, `[]`, `{"lanes":{"L1-alpha":null}}`) stays exit 1
  with one `ERROR   plan:` line and the SUMMARY verdict "NOT landable" — --check completes and judges; verify2 left it out.
- (Round 3 item "a node killed mid-run during the freshness scan prints its own stack": closed in round 4 — the scan's
  status is checked and its message folded into one line; see ROUND 4.)
- Round 4: the awk / sed passes over the engine's own temp files (the touched-path list, the cross-lane and in-unit scans,
  the created-paths list) still do not check their status. They read files the engine itself just wrote; no input makes
  them fail and a shim that fails only those calls would rehearse nothing real. Their `exit !f` lookups would read an awk
  crash as "not found" (fail-open for the second-seam and seam-in-unit-patch rules).
- Round 4, left from verify3 minors: m1 (LAND_FAULT_EXIT=0/2/3/70 passes as the engine's own code), m2 (TMPDIR missing /
  not writable: 2-3 stderr lines), m3 (no row pins the one-line cut of a multi-line child message), m4 (`--print-order |
  head -1`: three stderr lines), m6 (an ORDER row with too few columns is exit 1, kept from the frozen copy), m7 (an
  exported GIT_DIR is trusted; the same check is the contract's and is shared with other git lanes). m5 is closed for
  the lane NOTE (unreadable → exit 2, R81); an unreadable PATCH still fails closed as exit 1 with raw lines.
- 92 `lu-*` dirs (~2 GB) from runs before this round remain in `$TMPDIR` on this host; the test file now removes its own
  scratch (an `after` hook; `LAND_UNITS_KEEP=1` keeps it).

## SKEPTIC ROUND

2026-12-18, findings in skeptic.md. Each was reproduced first; mutations as listed in MUTATIONS / mutations.txt.

- S1 fixed: HERE comes from the engine's real path (readlink loop, bash 3.2-safe). Skeptic repro: direct and via symlink both exit 2, commits stay 1. New selftest R22-R24 (symlink outside the holder, a landing): mutation (no link resolution) fails all three.
- S2 fixed: snap() resolves `--git-path index` against the scratch repo and refuses a missing index (exit 2). From a plain cwd the index line is now a real hash; from an outer repo it differs from the outer index; with the outer index churning, A+C pass 46/0. The skeptic's index-version-4 mutation now fails A13.
- S3 fixed: R3b asserts the "--root <dir> is required (there is no default tree)" message; the refusal deleted → R3b FAILS (in any cwd).
- S4 fixed: the plan must hold every selected lane. {} / the manifest / an L3-only plan as --exp with --only L1 → exit 1 "the plan has no lane L1"; the real plan still agrees; G3-G6 byte-equal (tests green). B48-B51; mutation fails all four.
- S5 fixed: --exp read with JSON.parse; plan.bak agrees (exit 0), a zero-byte empty.txt gives one line "--exp empty.txt is not a JSON plan: Unexpected end of JSON input". B52-B56; reverting to require() fails B52/B53/B55.
- S6 fixed: the test file removes every scratch dir in an `after` hook; a full run left `lu-*` count 92 -> 92 (previously +13, ~308 MB). Older leftovers not removed (not this round's).
- S7 fixed: (a) failed --emit-manifest removes its temp and exits 1; (b) --manifest <dir> refused exit 2; (c)/(d) modes exclusive, exit 2 with usage, --check writes nothing. R25-R32; three mutations fail R26, R27-R28, R29-R32.
- S8 fixed: --only check moved after the tree lines (frozen order; equal up to the mktemp name) and the --contingency hint generated as "(A or B)" — byte-equal to the frozen copy on a b4f64963 clone; the remaining difference is listed under DEVIATIONS. G6 updated; mutation (old hint) fails G6.
- S9 fixed: (a) the records filter reads diff-index -z, so --check and the landing agree (both accept; the file is in the records commit); (b) the note line is matched literally, a correct note for unit U[1] is accepted. E11-E15; reverting each fix fails E12-E13 / E14-E15.
- S10 fixed: G2 now pins c12, forceAddLane, forceAddNote, recordsBody, planRef, landedBy, subjectPrefix and laneDirPrefix against frozen lines 589, 433, 636, 664, 665, 196, 200; each changed alone fails G2; the skeptic's exact 3-value command now gives '# tests 4 / # pass 3 / # fail 1' (G2 not ok).

Re-runs after the fixes: `node --test tools/titan/land-units.test.mjs` with local inputs `# tests 15 # pass 15 # fail 0 # skipped 0`; with `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent` `# tests 15 # pass 15 # fail 0 # skipped 0`. G1-G6 green in both (G1 cmp, G3/G4 byte-equal, G5/G6 projections as before). Ignored-files check: empty. Forward-use grep: comment lines only. bash -n on /bin/bash 3.2: ok. No digest mismatch at the start of this round (files matched FILES before editing).

## VERIFY ROUND

2026-12-18, findings in verify.md (N1-N5). Digests at the start equalled FILES (no unrestored mutation). Each item was
reproduced first. runMain() does not apply here (a bash tool; its node blocks are heredocs run by the engine).

- N1 fixed (major): HERE is seeded from `${BASH_SOURCE[0]}`, which names the file bash opened in every way of starting it;
  when it is empty (stdin, bash -c) the refusal fails closed (exit 2, "cannot locate this engine's own file"). `-h` reads
  the same file. Reproduced as written with the pre-round guard on a copy: R33 (bare name via PATH, landing) exit 0,
  commits 1 → 4. New R33-R39: bare name via PATH, symlink via PATH, bare name in the holder dir, relative path, sourced
  by path, sourced by bare name via PATH, stdin; each a landing that must exit 2 with the refusal and land nothing (R11
  `bash <path>` and R22 symlink already existed). Removing the guard fails R11 R12 R22-R24 R33-R39.
- N2 fixed: R8b asserts the `HEAD …export dir` line precedes the --only refusal and R8c that the refusal is the last line;
  the check moved back before the banner fails R8b.
- N3 fixed (records): golden-proofs.txt names the digest its blocks were recorded at and the verify-round re-run at
  4b3dca30…; mutations.txt's first digest block is labelled as builder run 1's; DEVIATIONS line counts now 653 / 483;
  selftest.txt refreshed (196/0).
- N4 fixed (nit): G2 pins laneIds as L1..Ln with n taken from the frozen copy's `^L[1-7]$` (line 348); appending L8 in a
  tables copy fails G2. No recorded output changes.
- N5 fixed (nit, inherited): the plan-agreement node block is one try/catch: any parse or walk error is ONE ERR line and
  BAD. The separate "not a JSON object" check (unpinned) was removed as redundant. B57-B58 (`{"lanes":{"L1-alpha":null}}`
  → exit 1, exactly one `ERROR   plan: --exp exp-nulllane.json is not a JSON plan: …` line); removing the catch fails
  B55 B56 B58. Listed under DEVIATIONS (the frozen copy printed a stack).

Re-runs after the fixes: local inputs `# tests 15  # pass 15  # fail 0  # skipped 0`; `env -u TITAN_RUNS_ROOT -u
TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent` `# tests 15  # pass 15  # fail 0  # skipped 0` (15 = 15). G1-G6 green in both
(G1 cmp IDENTICAL, G3/G4 byte-equal, G5/G6 projections and the 28-commit log as before). Full self-test 196 / 0. `lu-*`
dirs in $TMPDIR 92 → 92. Ignored-files check (`git status --short --ignored -- tools/titan | grep '^!!'`): empty.
Forward-use grep: comment lines 8 and 10 only. No path under results/wave5*-* changed; no wave56-* path in W. bash -n ok
on /bin/bash 3.2.57.

## ROUND 3

2026-12-18, items in verify2.md. Owned-file digests at the start equalled FILES of the verify round (no unrestored
mutation). Each item was reproduced first as written (X1: unreadable / empty / CRLF / NUL / plan-as-tables `--print-order`
→ exit 1, two lines for EACCES; `--emit-manifest` into a 555 dir and with node off PATH → exit 1, two lines). Mutants are
copies; the list with failing ids is in mutations.txt (block "Round 3").

- X1 fixed: one top-level EXIT trap applies the rule — 0/2/3/70 pass, 1 passes only when marked as a verdict (`die … 1`
  and the --check SUMMARY set VERDICT=1), anything else → exit 2 with one engine line. Tables-file defects (unreadable,
  empty, CRLF, NUL, ill-formed) and `--emit-manifest` failures are exit 2 with ONE line (the child's message folded in);
  node absence is refused up front; `--check`'s manifest generation folds node's stderr the same way, so a bad
  [MANIFEST] block is exit 2 in both modes. Header usage text and CLI updated; R14 R16 R25 now pin 2; new R43-R53
  (one-line checks). The G3 differential now also pins the --emit-manifest difference (frozen 127 vs shared 2), so no
  differential rests on the old code silently. Mutations M1 M2 M6-M10 M16-M19 each fail their rows; the pre-round engine
  fails 21 R rows and the pinned difference.
- m1 fixed: `unset CDPATH`; the holder's store looked up with GIT_DIR / GIT_WORK_TREE / GIT_COMMON_DIR /
  GIT_CEILING_DIRECTORIES cleared; stores compared with `-ef`. R40 (CDPATH), R41 (ceiling), R42 (case; on a
  case-sensitive volume it records "not applicable", same count). Each repro landed 3 commits on the pre-round engine;
  M3 M4 M5 fail R40 / R42 / R41.
- m2 fixed: `-h` without a file → exit 2, one line (R54; control R55). M13 fails R54.
- m3 fixed (as part of the X1 class): an unreadable --exp is refused, exit 2, "--exp: cannot read" (R53); sibling: an
  unreadable manifest under --check (R58). M14 / M15 fail them.
- m4 fixed: no OK/BAD line from the plan agreement → exit 2 "ended without a verdict line" (R57, a node shim that eats
  the plan block). M11 fails R57.
- m5 fixed: --root with no commit → exit 2, one line (R56). M12 fails R56.

Tests: `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/land-units.test.mjs` →
`# tests 15  # pass 15  # fail 0  # skipped 0`. `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent` →
`# tests 15  # pass 15  # fail 0  # skipped 0`. `camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/land-units.test.mjs` →
`# tests 15  # pass 13  # fail 0  # skipped 2` (G5/G6: the mirror has no .git, so commit b4f64963 is absent — the
stated gitCommitOrSkip reason; the mirror was removed afterwards). No Python in this lane. Full self-test 215 / 0
(A27 B59 C19 D15 E24 G10 R61). G1 re-run: cmp IDENTICAL (sha256 f7050c387f06728c…); G3/G4 byte-equal and G5/G6
projections green inside the test runs. Ignored-files check: no `!!` line. Forward-use grep: comment lines 8 and 10 only.
No code line of the test file spells a wave run path. No path under results/wave5*-* changed; no symlink at the top of
W. `lu-*` dirs in $TMPDIR 92 → 92. bash -n ok on /bin/bash 3.2.57. GNU bash not run locally (FOLLOW-UPS).

## ROUND 4

2026-12-20, items from verify3.md S1, cross/verdict-integrity.md S3, cross/forward-use-chain.md F2. Owned-file digests at
the start equalled FILES of round 3 (no unrestored mutation). Each item was reproduced first: S1 with the reviewer's find
shim (--check printed "0 warning(s) — landable" with the note touched seconds before); S3 with the wave-55 tables,
`--print-order >&-` and `1</dev/null` (exit 1, "the ORDER / CONSTRAINTS tables are inconsistent"). Mutants were copies
(mutations.txt, block "Round 4": 22 mutants, all caught).

- S1 — fixed. `fresh_in` reads find's names NUL-separated, stats each one in its own try (a file gone by the stat counts
  as fresh; any other error is one line and status 1) and its status is checked: a failed scan is exit 2, one line,
  in --check and in the landing. The class: every child whose output is read as a list or a verdict now has its status
  checked — the lane-dir and patch listings (find), the patch: lines (grep, status >= 2), the ignored-files scan, the
  index check, the history read, HEAD (git), the busy scan (pgrep >= 2 or absent), the plan agreement (node), the export
  copy (tar, cp); an unreadable lane note is refused up front. Rows R67-R88 (shims for find / node / pgrep / git / tar /
  cp, each failing only its call); the reviewer's mutant (status unchecked) fails R71-R73, M2 (no per-file catch) R67 R69,
  M3 (vanished = not fresh) R67-R70, M21 (the pre-round newline split) R67-R70 R74; R82 is the control landing.
- S3 — fixed. The banner is the first stdout write in every mode; it is written in a subshell and checked: a closed or
  read-only stdout is exit 2, one line "cannot write to stdout (closed or not writable)" (the subshell matters: a failed
  builtin write left its buffer to be flushed into the next stderr write — M5 shows two lines). `-h` likewise. R59-R66
  (--print-order closed and read-only, --emit-manifest + nothing written, --check, a landing + nothing landed, -h); M4
  fails R59-R61 R63 R64, M5 the same, M6 R66.
- F2 (land-units side) — documented, default unchanged. An omitted `deliveryContract` stays `null`, documented in the
  engine's manifest comment and fixtures/land-units/README.md as "this wave states no delivery contract", which is how
  plan-prose now reads null (its conform(): null = absent → `{}`). R89 pins the default (M22, `{}`, fails it). The
  committed wave-55 manifest regenerates byte-identical (G1: cmp IDENTICAL, 34140 bytes, sha256 f7050c387f06728c…).
  plan-prose.test.mjs (its F2 forward-use test feeds a land-units default manifest) with TITAN_PYTHON=/usr/bin/python3:
  `# tests 22  # pass 22  # fail 0`; plan-prose + wave-workflow in environment 2: `# tests 41  # pass 19  # fail 0
  # skipped 22` (python skips by design there).

Tests (land-units.test.mjs; R pin 61 → 92):
- local inputs: `# tests 15  # pass 15  # fail 0  # skipped 0`
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 15  # pass 15  # fail 0  # skipped 0`
- campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/land-units.test.mjs`): `# tests 15  # pass 13  # fail 0
  # skipped 2` (G5/G6: no .git in the mirror, commit b4f64963 absent — the stated gitCommitOrSkip reason; mirror removed).
No Python in this lane. Full self-test 246 / 0 (A27 B59 C19 D15 E24 G10 R92). bash -n ok on /bin/bash 3.2.57; GNU bash not
run locally. Ignored-files check: no `!!` line. Forward-use grep: comment lines 8 and 10 only; no code line of the test
file spells a wave run path. No path under results/wave5*-* changed; no symlink at the top of W; nothing under CAMP was
written or linked. `git status --short | grep -v '^?? tools/titan'`: empty. Digests: FILES table above.

## CLOSING STEP

2026-12-20. Three items: cross/linux-ci.md S1, verify4.md item 2 (the still-open sibling of verdict-integrity S3), and
cross/three-env-matrix.md environment 5. At the start the owned files matched the round-4 digests (fa3189bf…, 0c7cac77…,
b9191d84…), so no mutation was left over from a killed run. The new digests are in the FILES table above (engine 765
lines, self-test 648). The fixtures (tables, goldens.json, README.md) did not change. Each item was reproduced on the
round-4 engine before any edit.

### What changed and why

1. **S1, the `echo | awk …exit` race (land-units.sh:168).** `seamfile_of_tok` now reads `$SEAM_LINES` from a
   here-string, the form the engine already uses at its `landed()` lookup. Other pipes of the same shape (a writer
   feeding a reader that can leave early) are fixed the same way:
   - engine: `optfiles_of` (here-string); the `--emit-manifest` failure hint (`head -1 <<<`); the staged-names line
     (`head -5 <<<`); the ignored-files list (`head -20 <<<`); the lsof cwd read (`sed | head -1` became one awk that
     reads everything); the `git ls-files -s | awk '{…; exit}'` index-blob read (an awk flag replaces the exit).
   - self-test: the pgrep shim (`grep -q` became `grep >/dev/null`, so it reads all input); R19 (the busy pattern is
     cut with parameter expansion, not `grep | head | sed`); R20/R21 (here-strings); B58's failure text (`grep -m3`).
   The report's lines 204 and 558 call `seamfile_of_tok`, so the one fix covers them. Item 2's wrappers close the
   class a second time: a builtin `echo` that hits a closed pipe now prints no stderr line at all (see 2).
   New check R103 is static: no `echo` / `printf` piped into `head`, `grep -q` or an awk that exits early. A static
   check was chosen because the race fired once in five runs and never on demand.

2. **verify4 item 2: stdout breaks after the banner with no fatal signal. Fixed; a robust fix exists under bash 3.2.**
   - **The wrappers.** `echo` and `printf` are now shell functions around the builtins. `printf -v` assigns, writes
     nothing, and passes through. On the first failed write the wrapper sets a sticky `WFAIL`, points fd 1 at
     /dev/null and flushes bash's stale stdout buffer there. Before this, bash 3.2 kept the failed line in its stdout
     buffer and it leaked into the next command substitution: "root    …" was read as an arithmetic operand, which
     gave `root: unbound variable` and an exit status of 0. The wrapper also keeps bash's own `write error` line off
     stderr. No fork is added.
   - **Report lines that bypassed the builtins.** The awk that printed touched paths, the `sed` that printed
     constraint rows, and the final `git status | head` listing all wrote to stdout themselves. They now go through
     the checked printf. Their output is byte-identical (G3-G6 green).
   - **The exit trap.**
     - A 0 or 1 with `WFAIL` set is exit 2, with one line: "cannot write to stdout (closed, not writable, a reader
       gone with SIGPIPE ignored, or a full disk): the report was lost — no verdict".
     - `die … 1` with `WFAIL` set prints that same line and exits 2, so a lost verdict never prints two lines.
     - Exit 0 now passes only from a planned `DONE=1; exit 0`. This covers bash 3.2 leaving with status 0 after an
       unbound variable, and it closes verify3 m1 for 0: `LAND_FAULT_EXIT=0` is now exit 2 (R104).
   - **The landing.**
     - `WFAIL` is checked after the `LANDING on` line and before the first commit: exit 2, "nothing was touched".
     - After each commit's `ok` line, `wstop` checks it again: exit 3, "stopped at: <unit> landed (HEAD …); the units
       after it are not landed: resume with --from". The stop falls between units, so each landed unit is whole.
     - A report lost only on the final lines, after every unit landed, is exit 3 ("every selected unit landed"),
       because "nothing touched" would be false.
   - die / usage_die / on_exit / the banner check use the builtins directly. Without that, a failing write would
     recurse into the wrappers, and the banner's subshell check would be defeated: the first R run after the change
     showed exactly that, with R62 writing the manifest.
   - Bash 5 behaves the same way. Its builtins also return non-zero on a write error, and functions named
     echo / printf and `builtin` are plain bash (the engine never runs in POSIX mode). No bash 5 exists on this host,
     so this was read, not run. FOLLOW-UPS has the remaining reach.

   Reviewer's repro (verify4 §1 (2)): SIGPIPE ignored, stdout a pipe whose reader leaves after one line.

   | run | round 4 | now |
   |---|---|---|
   | `--check` on the agreeing plan | exit 0, 3 stderr lines | exit 2, one line |
   | `--check` with the `{}` plan | exit 0 | exit 2, one line |
   | a landing | exit 0, 3 stderr lines, nothing landed | exit 2, one line, nothing landed |
   | `--print-order` | exit 0, 11 lines | exit 2, one line |

   New pinned rows: R90-R98 and R104.
   - R90 is the control: the `{}` plan exits 1 when stdout is open.
   - R91/R92 cover `--check`, R93/R94 a landing (nothing landed), R95 `--print-order`, R96 `--emit-manifest`.
   - R97/R98: a git shim makes each commit take 1 s, so the reader is reliably gone before the next unit's line. The
     landing whose reader leaves after `ok 00` exits 3, "stopped at: L1:U1 landed". Commits go 1 → 3, the tree is
     clean, and L1:U2 is not landed.
   - Every pipe row runs the engine under `trap '' PIPE`.

   A full disk was not pinned separately. RLIMIT_FSIZE also caps the engine's own temp files, so it cannot break
   stdout alone (see FOLLOW-UPS). The write-failure path is the same one as EPIPE: the builtin returns non-zero.

3. **three-env-matrix env 5: lsof not on PATH.**
   - The busy scan takes lsof from PATH, else `/usr/sbin/lsof`, else `/proc/<pid>/cwd` (Linux, kept).
   - With neither and a pid to judge, it is exit 2 with one line: "the busy scan cannot read a process's cwd: no lsof
     (on PATH or /usr/sbin/lsof) and no /proc — nothing was judged".
   - With no pid there is nothing to judge, so it is not refused.
   - Two rehearsal knobs, `LAND_LSOF_FALLBACK` and `LAND_PROC_DIR`, replace the fixed paths for the self-test. They
     are documented in the header's ENV block.
   - New rows:
     - R99: a PATH made of every command on this PATH except lsof.
     - R100: on that PATH a planted gate-driver.sh in the tree still has its cwd read (`; cwd <repo>)`). On macOS
       this goes through /usr/sbin/lsof, on Linux through /proc.
     - R101: no lsof anywhere and no /proc, with a pid to judge: exit 2, one line.
     - R102: the same host with no pid: exit 0.

### Mutants (copies under my mktemp dir, each run as `LU_SELFTEST_ONLY=R land-units.selftest.sh <scratch> <copy>`; baseline 107 / 0)

| mutant | result |
|---|---|
| M1 line 168 back to `echo "$SEAM_LINES" \| awk …exit` | caught: R103 |
| M1b the emit hint back to `printf … \| head -1` | caught: R103 |
| M2 the round-4 engine (the reviewer's repro + the env-5 behaviour) | caught: R91 R92 R93 R95 R96 R97 R100 R101 R103 R104 |
| M3 the echo / printf wrappers removed | caught: R91 R92 R93 R95 R96 R97 |
| M4 the trap ignores WFAIL | caught: R91 R92 R95 R96 |
| M5 exit 0 passes without DONE | caught: R104 |
| M6 no WFAIL check before the landing's first commit | caught: R93 R94 |
| M7 wstop never stops | caught: R97 R98 |
| M8 no /usr/sbin/lsof fallback | caught: R100 |
| M9 no refusal when neither cwd source exists | caught: R101 |
| M10 the refusal fires even with no pid | caught: R102 |

11 of 11 caught. The real engine passes R: 107 / 0.

### Item 1 soak: land-units.test.mjs 20 times in environment 1

Runs 1-10 on an ordinary host; runs 11-20 with 10 `yes > /dev/null` burners at normal priority (hw.ncpu 10) while
the test ran under `nice -n 19`; burners started and killed by pid by my own loop. **Failures: 0 of 20.** Every run
`# tests 15  # pass 15  # fail 0  # skipped 0`, exit 0, and no `write error` text anywhere in the 20 outputs (each run
includes the G5 local-history golden that went red once in linux-ci.md, and the self-test sections that drive line 168).

### Goldens

- G1: `--emit-manifest` from the wave-55 tables is cmp IDENTICAL to `wave55-plan/landing-manifest.json` (34140 bytes,
  sha256 f7050c387f06728c…).
- G2-G6 are green inside every test run below. G5/G6 (local history) ran in environments 1, 2 and 2b, because the
  commits are in this object store. G3/G4 (the differentials against frozen blob b1966f33) stay byte-equal: none of
  the changed lines changes a byte of the output when stdout is healthy.

### Tests (land-units.test.mjs; 15 tests, R pin 92 → 107)

- 1 local inputs: `# tests 15  # pass 15  # fail 0  # skipped 0`
- 2 CI-like (`TITAN_PYTHON=/nonexistent`): `# tests 15  # pass 15  # fail 0  # skipped 0`
- 2b CI-python (the bare 3.12 venv): `# tests 15  # pass 15  # fail 0  # skipped 0` (no Python in this lane)
- 3 camp-sim: `# tests 15  # pass 13  # fail 0  # skipped 2`. G5/G6 skip because the mirror has no .git, so commit
  b4f64963 is absent: the stated gitCommitOrSkip reason. The mirror was built inside my own mktemp dir and removed.

`# tests` is 15 in all four. Full self-test: A27 B59 C19 D15 E24 G10 R107 = 261 / 0. `bash -n` passes on /bin/bash
3.2.57.

Hygiene:
- Ignored-files check: no `!!` line.
- Forward-use grep: comment lines 8 and 10 only.
- No path under results/wave5*-* changed. Nothing under CAMP was written or linked.
- `git status --short | grep -v '^?? tools/titan'`: empty.
- The CPU burners (10 × `yes`) were started by my loop and killed by pid.

### ORCHESTRATOR REQUESTS (closing step)

- No count change: land-units.test.mjs still has 15 top-level tests.
- README row (if it lists env knobs): add `LAND_LSOF_FALLBACK` / `LAND_PROC_DIR` (rehearsal only), and note that a
  report that cannot be written is exit 2 (exit 3 once the landing has committed).
- code-paths.txt: no change beyond the earlier optional exclude lines.

### FOLLOW-UPS (closing step)

- **What the fix still misses:**
  - A write that fails transiently (ENOSPC that clears before the next write) and an external command's own failed
    write are seen only if a later builtin write also fails. The landing's report always ends with builtin writes,
    so a stdout that stays broken is always caught. A brief, intermittent failure can leave a transcript missing
    lines with exit 0.
  - A failing STDERR write also sets WFAIL. In --check that gives exit 2 with the lost-report line (stderr is gone,
    so nothing is seen). In the landing, the STOP / restore lines to stderr keep their old order: the restore runs,
    then exit 3.
- **Full disk:** RLIMIT_FSIZE / ENOSPC also truncates the engine's own temp files. Measured: at a 4 KiB cap the
  manifest temp file is cut short, and --check reports a manifest DRIFT, exit 1 "NOT landable". That fails closed
  (a refusal, never a "landable") but it is a verdict on a broken host. At 1-3 KiB, bash's here-document temp file
  fails and the result is exit 2, one line. Not changed.
- verify4 minors m-a to m-d are unchanged (not in this step's items).
- `--print-order | head -1` with default SIGPIPE (verify3 m4) still dies of SIGPIPE (status 141): conventional,
  never 0 or 1.
- `ulimit`, bash 5 and GNU userland were not run here. The R97 git shim is `/bin/sh`, and the R99 PATH farm needs only
  `ln -s`; both are portable by reading.

STATUS: COMPLETE
