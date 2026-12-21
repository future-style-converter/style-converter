# Whole-toolkit contract audit — "does each lane really meet the five done items?"

Reviewer: final-round contract auditor, 2026-12-20 (22:00–23:10 CET). Every claim below was produced by running
something; scratch lived under one `mktemp -d` ($TMPDIR/tmp.zSIE4tBQ2P). Nothing was written under W except this
file. Nothing was written, linked or renamed under CAMP (runs and refs needed by a mirror were COPIED with `cp -cR`).
Read-only git only, always with `GIT_OPTIONAL_LOCKS=0`.

Verdict: **one serious item (an intermittent red self-test), ten minors.** The five done items hold for all fifteen
lanes: every proof row I re-ran is byte-identical to its record, every lane has a CI proof row that runs (not skips)
in the CI-like environment, the test count is the same in every environment, and the hygiene checks are clean.

## What I ran

| check | how | result |
|---|---|---|
| tests, 3 contract envs | the 21 toolkit test files one by one, TAP reporter: (1) local inputs, (2) CI-like (`env -u TITAN_* TITAN_PYTHON=/nonexistent`), (3) `camp-sim.sh` (one mirror, then each file in it with no TITAN_*) | all 21 green in all three; `# tests` equal in every env (table below) |
| CI-like WITH a CI-shaped python | a wrapper interpreter = python3.12 with stub `PIL` / `numpy` packages that raise ImportError appended to PYTHONPATH (CI has python3 3.12 without PIL / numpy, whereas `TITAN_PYTHON=/nonexistent` skips the stdlib suites too) | geometry 87 pass / 19 skip (PIL), plan-prose 22/22, plan 11 + 1 local skip, lanekit 59 + 3, readout 43 + 3 — the stdlib CI proof rows run |
| depth-1, no git identity | a fresh `git init` repo in scratch holding a copy of `tools/` (one commit, made with env identity only), `env -i` with an empty HOME, `GIT_CONFIG_NOSYSTEM=1`, `LANG=C.UTF-8`, the CI-shaped python | 20 of 21 files green; ab-arms 11/12 once (see S1); counts equal |
| proof rows, two per lane | re-ran the command of each row myself in a scratch cwd and `cmp`'d (list below) | all IDENTICAL / projection holds |
| CI rows | read the CI-like TAP output for the lane's CI row; confirmed `ok` without `# SKIP` | 15 / 15 lanes |
| wave literals | `grep -nE 'wave[0-9]{2}\|\bL[1-7]-'` on code lines of every new tool file; hard-coded shas / run ids / lane ids | none on a tool code line (hits are self-tests' synthetic wave97 data and one usage-message example, plan_engine.py:211) |
| static tests | grep for test() in loops / conditions; count compare across 5 environments | loops iterate literal arrays; counts equal |
| gitignored / fixtures | `git status --short --ignored -- tools/titan`; `find … __pycache__ *.pyc`; `find fixtures geometry plan lanekit wave-workflow -type l`; README coverage; sizes | no `!!` at all (W has no runs/), no pycache, no symlink, every fixture dir covered, no file > 200 KB |
| node --test / runs literals | grep test code lines | none in the new tests (three old tests, not this branch's, spell `runs/wave49-final`) |
| file length | `wc -l` of every new code file | list in M9 |
| notes | last line, FILES digests vs files (python script hashing every `<sha256> <path>` row of each FILES section) | 15 × `STATUS: COMPLETE`; digests: see M10 |
| per-wave / tracked | `git status --short -- 'tools/titan/results/wave5*'`; `git status --short \| grep -v '^?? tools/titan'` | both empty, before and after |
| flag / refusal matrix | every CLI driven with: no args, unknown run, missing plan, `--exp` + `--wave`, flag without value, flag twice, same run twice, plan flag on a plan-less tool, unknown flag | table in §Consistency |
| code-paths.txt | `git ls-files -- <its pathspecs>` in the scratch repo | M1 |

### Test counts (tests / pass / fail / skipped)

| file | CI-like | local | camp-sim | CI-python | depth-1 |
|---|---|---|---|---|---|
| ab-arms | 12/12/0/0 | 12/12/0/0 | 12/12/0/0 | — | 12/11/**1**/0 (S1) |
| ab-diff | 10/8/0/2 | 10/10/0/0 | 10/10/0/0 | — | 10/8/0/2 |
| adjudicate | 18/18/0/0 | 18/18/0/0 | 18/18/0/0 | — | 18/18/0/0 |
| build-hash | 10/10/0/0 | 10/10/0/0 | 10/10/0/0 | — | 10/10/0/0 |
| cell-census | 25/23/0/2 | 25/25/0/0 | 25/25/0/0 | — | 25/23/0/2 |
| cells | 20/17/0/3 | 20/20/0/0 | 20/20/0/0 | — | 20/17/0/3 |
| control-check | 21/18/0/3 | 21/21/0/0 | 21/21/0/0 | — | 21/18/0/3 |
| corpus-snapshot | 22/22/0/0 | 22/22/0/0 | 22/22/0/0 | — | 22/22/0/0 |
| doc-audit | 14/13/0/1 | 14/14/0/0 | 14/14/0/0 | — | 14/13/0/1 |
| gate-common | 18/17/0/1 | 18/18/0/0 | 18/18/0/0 | 18/18/0/0 | 18/18/0/0 |
| gate-testkit | 8/7/0/1 | 8/8/0/0 | 8/7/0/1 | 8/7/0/1 | 8/7/0/1 |
| geometry | 106/2/0/104 | 106/106/0/0 | 106/106/0/0 | 106/87/0/19 | 106/87/0/19 |
| land-units | 15/15/0/0 | 15/15/0/0 | 15/13/0/2 | — | 15/13/0/2 |
| lanekit | 62/18/0/44 | 62/62/0/0 | 62/61/0/1 | 62/59/0/3 | 62/59/0/3 |
| plan-prose | 22/1/0/21 | 22/22/0/0 | 22/19/0/3 | 22/22/0/0 | 22/19/0/3 |
| plan | 12/1/0/11 | 12/12/0/0 | 12/12/0/0 | 12/11/0/1 | 12/11/0/1 |
| probe-readout | 25/24/0/1 | 25/25/0/0 | 25/22/0/3 | — | 25/21/0/4 |
| readout | 46/42/0/4 | 46/46/0/0 | 46/46/0/0 | 46/43/0/3 | 46/43/0/3 |
| review-sheets | 18/16/0/2 | 18/18/0/0 | 18/18/0/0 | — | 18/16/0/2 |
| watchlist-check | 11/8/0/3 | 11/11/0/0 | 11/11/0/0 | — | 11/8/0/3 |
| wave-workflow | 19/18/0/1 | 19/19/0/0 | 19/19/0/0 | — | 19/19/0/0 |

Totals: 514 tests per environment. camp-sim / depth-1 skips are the local-history goldens (no history in the mirror)
and, in depth-1, the local-run goldens. The geometry CI-like 104-skip collapses to 19 (PIL only) once a stdlib python
is present, as on CI.

### Proof rows re-run (all from a scratch cwd; inputs from W's tracked records and CAMP's runs via `--runs-root`)

| lane | row | result |
|---|---|---|
| control-check | G1 `control-check wave55-open wave55-final --wave 55 --json <mirrored rel path>` | txt 14067 B and json 32657 B IDENTICAL |
| control-check | C3b / D55 / D56s (CI) | `ok 11`, `ok 12`, `ok 13` in CI-like, no skip |
| adjudicate | G1 (CI) and G2 | 19177 B and 24583 B IDENTICAL |
| probe-readout | row 1 (CI) `… score-final.json --wave 55 --may-move-owner L6-android-paint-order:U2` | 10381 B IDENTICAL |
| ab | row 1 (CI) refusal stderr; row 3 open→final vs vendored frozen output | 36 B and 3110 B IDENTICAL |
| cells-snapshot | row 1 (CI) corpus-v6-21.json; row 5 prediction-cells lookup; row 7 TSV + summary vs CAMP's untracked wave56 originals (read only) | 23332 B, 22870 B IDENTICAL; TSV and summary IDENTICAL |
| build-hash | watchlist rows 1 and 2; row 5 differential (CI) `ok 9` | 49886 B, 49887 B IDENTICAL |
| land-units | G1 (CI) `--emit-manifest` | 34140 B IDENTICAL |
| geometry | G4: the frozen `residual-read.py` (git archive HEAD into a scratch mirror, runs and refs CLONED there) vs `residual_cli.py` | 35 lines IDENTICAL, both exit 1; G5 differential (CI) `ok 6–14` under CI-python |
| wave-workflow | G4 (CI) `render --check` | matches |
| plan-prose | G1 (CI) `--fill` vs tracked PLAN.md; G2 (CI) `--check` vs `wave55.check.expected.txt` | 410112 B and 242 B IDENTICAL |
| review-sheets | G1–G3 three index files + stdout = final55-analysis.out.txt:37-39 | IDENTICAL (243 / 53 / 1537 / 233 B) |
| readout | G1/G2 (CI) — `ok` in CI-like; G3–G6 ran inside the local suite (46/46) | green |
| plan-build | row 1 watchlist; row 2 PROJECTION(generatedWith) recomputed in python | 44148 B IDENTICAL; rest of expectations.json equal, only `script` and 5 new `fixtures/plan/…` input rows differ, as the note says |
| lanekit | row 4 ported counter-suffix-rows census on wave54-final | 15703 B IDENTICAL |
| census | G2 `cell-census red-square wave55-final` | IDENTICAL (needs `--tree-root`; see below) |

No row marked IDENTICAL was found not to be.

## SERIOUS

### S1 (major, intermittent) — `ab-arms.test.mjs` "self-test against" went red once: P6 exit 2 with an EMPTY stderr

Observed in the depth-1 / no-identity environment, first run of the file:

```
not ok 8 - self-test against: P1-P6, AB2-AB4 the --against corpus-launch check …
  !! NOT as required  P6 the against tree cannot be read: exit 2 (want 2), 0 stderr line ('…'), no 'differs' refusal
```

(`$TMPDIR/tmp.zSIE4tBQ2P/res-d1b/ab-arms.txt`, duration 3956 ms.) P6 deletes the loose root-tree object of the
`--against` commit (`ab-arms.selftest.sh:406-416`) and expects `ab-arms.sh` to die in `git_test diff --quiet` →
`git_failed` → one stderr line (`ab-arms.sh:167-174, 260`). An exit 2 with nothing on stderr means `git_failed` never
ran: `git diff` answered 0/1, i.e. the tree was still readable when the runner read it, and the exit 2 came from a
stdout refusal (the "differs" refusal, which `rx.out` would hold). Re-runs: the same section passed 2 / 2 through the
test file in the same environment and 7 / 7 as the bare self-test (6 of them in parallel); it passed in CI-like,
local and camp-sim. So: reproduced once in 11 runs on a host other agents were loading; root cause not found (the
object is deleted with `rm -f` on the loose path, so anything that leaves a second copy — e.g. a pack written by
background maintenance — would produce exactly this). Why it matters: a test that is red one run in ten on a loaded
runner is a red CI job nobody can explain. Suggested pin: have P6 assert the object is really gone
(`git cat-file -e "$XT"` must fail) before running the runner, and print `rx.out` in the failure line.

## MINOR (10)

- **M1 — code-paths.txt does not exclude the four readout helpers.** `git ls-files -- <code-paths.txt pathspecs>`
  lists, among the new files, `ab-arms.sh`, `build-hash.sh` (deliberate) and `readout-paths.mjs`,
  `readout-prepare.mjs`, `readout-run.mjs`, `readout-verdict.mjs` (neither excluded nor named as code). The readout
  note asks for the four lines (ORCHESTRATOR REQUEST 1, `readout/_note.md:522-529`); not applied yet. Effect is
  fail-safe: a readout-only edit makes `build-hash.sh` print the tree dirty and `ab-arms.sh --against` refuse "HEAD
  differs from it in code". No gate-common test checks that every reader file is excluded (only that no exclude line
  names a missing file).
- **M2 — "flag given twice" is refused by 13 CLIs and silently accepted by five.** Measured: `ab-diff --threshold 1
  --threshold 0.5` → exit 0, the LAST value used; `review-sheets --runs-root A --runs-root B` → exit 0;
  `plan-prose --exp X --exp X` → runs (exit = verdict); `land-units --tables T --tables T` and `--root A --root B` →
  exit 0; `ab-arms --wave 55 --wave 56` → reads as wave56, `--root A --root B` → the last root is used (the
  same-repository guard still applies to it). Everyone else refuses with exit 2.
- **M3 — refusal wording for the same condition differs across tools** (exit codes agree: all 2). Both plan flags:
  "give exactly one of --exp, --wave, --no-plan (got --exp and --wave)" (control-check), "give --exp
  <expectations.json> OR --wave <NN>, not both" (adjudicate, probe-readout, gate.py, plan-prose, plan-build,
  render), "give one of --exp / --wave, not --exp and --wave" (readout). Flag twice: "flag(s) given more than once:
  --json" / "--exp given more than once" / "--sections given more than once: only the first would be read" /
  "--json given twice"; `residual_cli.py --base a --base b` says "unknown flag --base"; `gate.py` prints only its
  usage line, with no REFUSED reason, for a doubled or unknown flag. Unknown flag: "unknown flag(s): X" / "unknown
  flag X" / "unknown option X" (probe-readout) / `unknown flag "X" (flags: …)` (corpus-snapshot) / "unknown argument:
  X" (land-units).
- **M4 — gate.py's "unknown run" refusal is on STDOUT** (`gate.py nosuch --exp … --runs-root R` → exit 2, stdout
  "REFUSED — run nosuch has no sections/ directory (looked under: …)", stderr empty). verdict-integrity minor 8 lists
  `--base … is the run itself`, `unknown scope`, `0 keys`; the unknown-run refusal is the same family and is also
  worded unlike the other tools' "no run dir with sections/ for "X" (tried it as a path, then under: …)".
- **M5 — plan-build never says "plan not found".** `plan-build --exp /nonexistent/expectations.json --data <ok>` →
  "plan directory not found: /nonexistent"; without `--data` → "no per-wave data: /plan.json does not exist". Every
  other plan reader says "plan not found: <path>".
- **M6 — `watchlist-check --watch /nonexistent`** reaches the catch-all ("REFUSED — could not finish: Error: ENOENT…
  (exit 2; TITAN_DEBUG=1 prints the stack)") instead of a planned "cannot read watch list" refusal; exit 2, one line,
  so only the wording is off. Same shape in the ported lanekit census: an unknown run prints "REFUSED — could not
  finish: UsageError: no run dir …" (a planned refusal routed through the unplanned-error wording).
- **M7 — `cell-census red-square` refuses without `--tree-root` in W** ("no refs tree: …/shared-gate-toolkit/tools/
  wpt/refs is not a directory"), even though the red-square census needs refs only for the ref check; with
  `TITAN_TREE_ROOT` or `--tree-root` it reproduces G2. Documented behaviour, but a census G2 re-run by its note's
  command line alone (`--runs-root` only) fails; the note's header line does say the env vars are set.
- **M8 — line counts in DEVIATIONS are stale.** Recorded vs now: `plan/plan-prose.py` 760 vs **912**;
  `plan/plan-build.py` 457 vs 562 (the supersede rows say 562); `ab-arms.sh` 407 vs 439; `ab-arms.selftest.sh` 548 vs
  593; `geometry/gate.py` 303 vs 308. Every over-300 file IS recorded as a deviation somewhere in its note
  (land-units.sh 724, plan_engine.py 649, render.mjs 308, control-check-lib.mjs 308, readout-lib.mjs 307 "~300").
- **M9 — over-300 code files** (for the record): readout.test 1439, plan.test 1073, plan-prose.py 912,
  plan-prose.test 829, lanekit.test 826, cell-census.test 756, land-units.sh 724, plan_engine.py 649, geometry.test
  647, control-check.test 642, review-sheets.test 608, land-units.selftest 604, ab-arms.selftest 593, plan-build.py
  562, wave-workflow.test 537, build-hash.test 513, adjudicate.test 475, corpus-snapshot.test 455, probe-readout.test
  450, ab-arms.sh 439, doc-audit.test 397, cells.test 381, gate-common.test 356, watchlist-check.test 320, render.mjs
  308, gate.py 308, control-check-lib 308, readout-lib 307.
- **M10 — the FILES section is not the source of truth in six notes.** 24 `<sha256> <path>` rows in FILES no longer
  match the file (probe-readout 3, ab 3, cells-snapshot 7, build-hash 2, plan-prose 4, plan-build 5); in every case
  the current digest is recorded in a later "supersede FILES" / round section of the same note (checked by grepping
  each current digest). control-check, adjudicate, land-units, geometry, wave-workflow, review-sheets, readout,
  lanekit, census: every FILES digest matches. A resumed lane that follows CONTRACT §5 ("compares its owned files
  with the digests in the note") against FILES alone would see a false mismatch.

## Consistency across lanes (check 10)

| CLI | plan flags | --runs-root | --tree-root | output flag | unknown run | missing plan | --exp + --wave | flag w/o value | flag twice | same run twice |
|---|---|---|---|---|---|---|---|---|---|---|
| control-check | --exp/--wave/--no-plan (one required) | yes | — | --json | 2 "no run dir with sections/" | 2 "plan not found" | 2 (own wording) | 2 | 2 | **2** refuses |
| adjudicate | --exp/--wave required | refused as unknown | — | stdout | n/a (score file) | 2 | 2 | 2 | 2 | ORDER guard |
| probe-readout | --exp/--wave required | refused as unknown | — | stdout | n/a | 2 | 2 | 2 | 2 ("only the first…") | ORDER guard |
| ab-diff | refused | yes (+--only-runs-root) | — | none (--json unknown) | 2 "no run dir for X" (record pinned) | n/a | 2 | 2 | **0, last wins** | **0** (known, verdict-integrity S2) |
| ab-arms.sh | --wave only; --exp unknown | — | (--root required) | --hashes/--gate-dir | arm-time | n/a | n/a | 2 | **last wins** | n/a |
| cells | refused | yes | — | --json/--tsv/--summary | 2 | n/a | n/a | 2 | 2 | lookup reads both (reader) |
| corpus-snapshot | refused (plan from args) | refused | — | positional out | n/a | n/a | 2 | 2 | 2 | 2 (run == base) |
| build-hash.sh | refused | — | (--root) | --out (append) | n/a | n/a | 2 | 2 | 2 | n/a |
| watchlist-check | refused | yes | — | stdout | 2 | n/a | 2 | 2 | 2 | n/a |
| land-units.sh | --exp; --wave unknown | — | (--root) | --manifest | n/a | 2 | n/a | 2 | **0** | n/a |
| geometry/gate.py | --exp/--wave required | yes | yes | --json | 2 **on stdout** | 2 | 2 | 2 | 2, usage only | **2** (base == run) |
| residual_cli.py | refused as unknown | yes | — | stdout | 2 | n/a | n/a | 2 | 2 "unknown flag" | — |
| wave-workflow/render | --exp/--wave optional | refused | — | --out/--check | n/a | 2 | 2 | 2 | 2 | n/a |
| plan-prose.py | --exp/--wave required | refused | — | --out (with --fill) | n/a | 2 | 2 | 2 | **accepted** | n/a |
| json-intended-diff.py | refused | — | — | --record | n/a | 2 (before unreadable) | n/a | 2 | — | — |
| review-sheets | refused | yes | yes | positional outDir | 2 | n/a | 2 | 2 | **0** (--runs-root) | **0** (known, minor 3) |
| readout | --exp/--wave/--no-plan | yes | yes | --out | 2 | 2 | 2 (own wording) | 2 | 2 | **2** refuses |
| plan-build.py | --exp/--wave required | yes | — | --out (required) | n/a | 2 (other wording, M5) | 2 | 2 | 2 | n/a |
| lanekit.mjs | refused | yes | — | --json | 2 | n/a | n/a | 2 | 2 | n/a |
| cell-census | refused | yes | yes | --json | 2 | n/a | n/a | 2 | 2 | n/a |
| doc-audit | refused | yes | — | stdout | 2 (cells table) | n/a | n/a | 2 | — | n/a |

No CLI exits 0 or 1 for a refusal in this matrix except the "flag twice" and "same run twice" cells in bold; all
no-argument launches exit 2 with a usage line (`lanekit/main.py` is a library module, exit 0 with no output, not a
CLI).

## Not re-reported (already in the cross reports or verify notes)

ab-diff / review-sheets accepting the same run twice (verdict-integrity S2 and minor 3); gate.py planned refusals on
stdout (verdict-integrity minor 8 — M4 only adds the unknown-run case); ab-arms leaking raw `fatal:` lines on stderr
next to its stdout REFUSED list when `--root` is not a repository (ab verify3 m2); closed-stdout behaviour
(verdict-integrity minor 7).

## Informational

- CAMP's `tools/titan/runs/wave55-final/` directory mtime is 2026-12-20 20:38:46, before this audit started; its
  entries are the three expected ones (`gate-driver/`, `manifest.json`, `sections/`), with no link inside. Consistent
  with the earlier incident's stray link having been removed.
- Fixture sizes: everything new under tools/titan except results/shared-toolkit = 182 files, 2,453,730 B; fixtures
  675,932 B; largest per tool: plan 266,205 B (wave55 module 184 KB on disk, inside the 250 KB budget), plan-prose
  50,448, census 50,066; largest single file `fixtures/plan/wave55/lanes.txt` 119,746 B. No file over 200 KB.

## Could not check here

- Node 24 (this host has node 22.21.0); real ubuntu-latest GNU userland and bash 5 (emulated only by `LANG=C.UTF-8`,
  empty HOME, no git identity; macOS BSD tools remained on PATH).
- A real `--depth 1` clone (the contract's allowed git list has no `--depth`); emulated by a one-commit scratch repo.
- The cause of S1.
