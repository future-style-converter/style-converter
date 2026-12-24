STATUS: COMPLETE (closing step 2026-12-20: verify4 M5 closed — see CLOSING STEP)
# Lane note — control-check

Builder run 2026-12-18 (W HEAD 919db670); skeptic round the same day (section SKEPTIC ROUND); verify round
(second reviewer's `verify.md`, N1–N5) the same day (section VERIFY ROUND). Started from the vendored wave-56 copy
(a strict superset of the tracked wave-55 copy: `--no-plan` plus the plan path).

## FILES

Owned files written (sha256):

| file | sha256 |
|---|---|
| `tools/titan/control-check.mjs` (CLI, 135 lines) | `55889e256609405f2b2446c781a5469c33d5235198334ef50b83b5232991aadb` |
| `tools/titan/control-check-lib.mjs` (engine, 308 lines, no fs / process: io injected) | `e0d3bb224106facf23487a65419b1ddd9e59c11fb9fa4ce820d68b87416497f2` |
| `tools/titan/control-check.test.mjs` (21 tests, 655 lines; closing step) | `dda3bd8da45fa2af27fccf42a3b9130e02a7355a2c7713561bfc341cf2c03913` |
| `tools/titan/fixtures/control-check/README.md` | `9bf9d43712ca85a70d2555ff28478a75d5a65e3fff4b55127a267706e88a0c56` |
| `tools/titan/fixtures/control-check/goldens.json` | `66e7a0b371f8fba3976e24d1cc85eedfe8890478403181cc17635df24926dbad` |
| `tools/titan/fixtures/control-check/wave56/control-check.mjs.txt` (verbatim, vendored 2026-12-18 12:38 CET; `git hash-object` e9b4512265486ff0e3f45e4e70ea8adcdc288dc8) | `bc2a9d7b5d7b3af4e92df0b78399bac245fbe1ddc530bfb63f570c417e9b2a8a` |
| `tools/titan/fixtures/control-check/wave56/control-check.calibration.txt` (verbatim, vendored 2026-12-18 12:38 CET) | `ec61dfa3c4ab54117d522cfe12ba08fa4ed24f6d341d8c4d5eae20a9f75c2572` |

Beside this note (records and the proof harnesses, kept as `.txt`/`.json` so they
survive the scratchpad purge): `goldens.out.txt`, `differential-wave56.out.txt`,
`mutations.out.txt`, `proof-goldens.sh.txt`, `proof-differential-wave56.sh.txt`,
`proof-mutate.mjs.txt`, `proof-mutations.json`.

Fixtures total 36 KB. Ignored-files check
`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan` → no `!!` line at
all (none of mine). No tracked file changed (`git status --short | grep -v '^??'`
empty); nothing written in CAMP; no path under `tools/titan/results/wave56-*/` in W.

## CLI

```
node tools/titan/control-check.mjs <preRun> <postRun> (--exp <expectations.json> | --wave <NN> | --no-plan)
     [--lane <id>] [--sections a,b] [--json out.json] [--runs-root <dir>]
```

- Runs: id or path via `resolveRun` (path, `--runs-root`, `tools/titan/runs/`,
  `$TITAN_RUNS_ROOT`); the record echoes them as typed.
- Exactly one of `--exp` / `--wave` / `--no-plan` (no default plan). `--wave NN` =
  `tools/titan/results/wave<NN>-plan/expectations.json` via `planPath`.
- No new per-wave data file: the per-wave data is the plan's existing keys
  (`lanes.<id>.{captureCarriers,wireCarriers,mayMove}`, `unionCaptureCarriers`,
  `unionWireCarriers`, `unionMayMoveCaptures`, `ringFenced.captures`,
  `probeDecisions.reverted[].carriersWithdrawn`). Missing keys read as empty, so
  wave-53/54 plans work (proved by the control-open row with `--wave 54`).
- Exit: 0 holds, 1 leak, 2 usage / missing run or plan / unknown lane / scope
  refusal / missing carrier (the JSON is still written before that last refusal,
  as in every copy). Since the skeptic round also 2 for: a flag given twice, a
  flag with an empty value, a plan file that is not a JSON object, a lane id
  that is only an inherited member (`constructor`, `__proto__`), two runs with no
  section at all, and any failure part-way (undecodable capture, unwritable
  `--json`, wrong-shaped plan keys) — the last as one stderr line after the rows
  already printed (lines stream as the engine produces them). Since the verify round
  that line is gate-common's `unfinishedLine`:
  `REFUSED — could not finish: <ErrorClass>: <input>: <first line> (exit 2; TITAN_DEBUG=1 prints the stack)`
  where `<input>` is `capture <pre file> vs <post file>`, `IR document <pre file> vs
  <post file>` or `plan <file>` (an fs error such as an unwritable `--json` already
  names its path), and it comes from ONE `uncaughtException` handler in the CLI —
  which also takes a reader closing stdout early (EPIPE: one line, exit 2).
  `TITAN_DEBUG=1` adds the stack.
- Usage line (runMain prefix for refusals no record pins):
  `usage: control-check.mjs <preRun> <postRun> (--exp <expectations.json> | --wave <NN> | --no-plan) [--lane <id>] [--sections a,b] [--json out] [--runs-root <dir>]`
- Library: `planView(exp, laneId)`, `comparePixels(x, y)`, `testsListOrder(text)`,
  `splitIdCounter(id)`, `controlCheck(cfg, io)` → `{ events, code }` (optional `cfg.onEvent(e)` receives each event as it happens;
  optional `cfg.planFile` labels a plan failure, else `plan`; a failure rejects with the input named); CLI exports
  `parseArgs`, `fsIo`, `main`, `fail`.

## GOLDENS

| # | command | expected record | result | CI | local inputs / last green |
|---|---|---|---|---|---|
| G1 | `control-check.mjs wave55-open wave55-final --wave 55 --json <tmp>` | `wave55-gate/final/control-final-union.txt` (14067 B, stdout+stderr) and `.json` (32657 B) | IDENTICAL (cmp, both) | no | runs wave55-open, wave55-final; 2026-12-18 |
| C1 | `control-check.mjs wave54-final wave55-open --no-plan` | vendored `wave56/control-check.calibration.txt` §1 (5 quoted lines, exit 0) | PROJECTION(calibration-quoted-lines): lines of stdout starting `--no-plan:`, `total `, `wire:`; the record is a hand-assembled excerpt, every other output line (the per-section rows) is dropped | no | runs wave54-final, wave55-open; 2026-12-18 |
| C2 | `control-check.mjs wave55-open wave55-final --no-plan` | calibration §2 (6 quoted lines, exit 1) | PROJECTION(calibration-quoted-lines) as C1, plus `leaks listed: <leaks.length> captures; <wireLeaks.length> wire` computed from `--json` (86 / 0) | no | runs wave55-open, wave55-final; 2026-12-18 |
| C3a | calibration §3 line 1 (no `--no-plan`, no wave-56 plan file) | — | NOT REPRODUCIBLE (by design: the refusal exists only because of the implicit wave-56 plan path the contract removes; the shared tool refuses with `no plan named: …` instead) | — | — |
| C3b | `control-check.mjs <synthetic> <synthetic> --no-plan --lane L1` (test 10) and on the campaign runs (`goldens.out.txt` R3) | calibration §3 line 2 refusal text | IDENTICAL (stderr byte for byte, exit 2) | **yes** (synthetic runs, vendored record) | — |
| O | `control-check.mjs wave54-final wave55-open --wave 54 --json <tmp>` | `wave55-gate/control-open.{txt,json}` (written by the wave-54 copy) | PROJECTION(v1-keys): txt — on `total ` lines the suffix `, N may-move, N ring-fenced` is dropped (3 lines); json — keys `missingCarriers`, `mayMove`, `ringFenced` and `totals.<pf>.{mayMove,ringFenced}` (and per-row ones, none here) are dropped, then bytes equal | no | runs wave54-final, wave55-open; 2026-12-18 |
| D55 | test 11: frozen `wave55-gate/control-check.mjs` vs shared, synthetic rich pair (union, `--lane`, `--sections`, unknown lane, scope refusal, missing carrier) | — | DIFFERENTIAL(dc18c393e2c251b2b3011199c6ccd889004d9caa, synthetic runs built in os.tmpdir()): stdout, stderr, exit, `--json` bytes equal | **yes** | oracle run from a mktemp scratch mirror |
| D56s | test 12: vendored wave-56 copy vs shared, synthetic (`--no-plan`, identity, `--no-plan --lane`, plan) | — | DIFFERENTIAL(e9b4512265486ff0e3f45e4e70ea8adcdc288dc8, synthetic runs) | **yes** | scratch mirror |
| D56r | `proof-differential-wave56.sh.txt` on the campaign pairs, `--no-plan` | — | DIFFERENTIAL(e9b4512265486ff0e3f45e4e70ea8adcdc288dc8, wave54-final→wave55-open and wave55-open→wave55-final): full stdout+stderr (9306 / 18112 B) and json (12088 / 37717 B) IDENTICAL, exits 0 / 1 | no | 2026-12-18 (`differential-wave56.out.txt`) |

Not attempted (out of scope per scope note / map): the wave-52 algorithm; every
wave-53/54 and wave-55 stage1/stage2 record (runs not local); readers-calibration
K1–K15 as a byte golden (its cases are the spec of tests 5–9).

## TESTS

`tools/titan/control-check.test.mjs`, 20 top-level tests, static list:

1. CLI through a symlink in os.tmpdir(), no args → exit 2 + usage — unit (CI)
2. planView — unit (CI)
3. comparePixels — unit (CI)
4. testsListOrder / splitIdCounter — unit (CI)
5. identity holds, re-encoded is not a change — e2e synthetic (CI)
6. every class on the rich pair (carrier, ring-fenced before may-move, may-move, leaks, absent before/after, withdrawn, wire renumber / unexplained shift / (LEAK) tag / vanished doc) — e2e synthetic (CI)
7. vanished carrier → MISSING, exit 2 after JSON — e2e synthetic (CI)
8. scope refusals — e2e synthetic (CI)
9. usage refusals (10 cases + unknown lane) — e2e synthetic (CI)
10. calibration §3 line-2 refusal — committed-record (vendored) on synthetic runs (CI)
11. differential vs frozen wave-55 copy — differential (CI)
12. differential vs vendored wave-56 copy — differential (CI)
13. forward use: wave-97 plan by `--exp`, plus `--wave 97` refusal — e2e synthetic (CI)
14. no wave literal on code lines + vendored sha256 / git-blob match — unit (CI)
15. G1 IDENTICAL — local-run golden
16. C1/C2 projection — local-run golden
17. O projection — local-run golden
18. wire rule: unexplained shift, content change under an explained shift, zero
    shift, new document, non-alphabetical tests.list order, unnamed document last;
    since the verify round also section `css-x`: a carrier that LOSES a component
    (later ids shift -1, printed `shift -1`), ids shifting by different amounts, and
    `components` as a map; plus DIFFERENTIAL on the same pair vs the frozen wave-55
    copy (`--exp`) and the vendored wave-56 copy (`--exp`, `--no-plan`) — e2e
    synthetic + differential (CI)
19. locale independence (en_US.UTF-8, sv_SE.UTF-8, C give the same verdict) — e2e synthetic (CI)
20. failure part-way: corrupt capture (and its `TITAN_DEBUG=1` stack), IR document
    that does not parse / parses to null, unwritable `--json`, three wrong-shaped
    plans (no row printed), stdout closed by the reader (EPIPE during a decode) →
    exit 2, ONE `unfinishedLine` naming the input, rows already read on stdout; plus
    two library calls (a thrown non-Error is wrapped; a plan without a file is
    labelled `plan`) — e2e synthetic + unit (CI)

Extended in the skeptic round (count unchanged by these): test 2 (inherited
lane ids), test 7 (size-changed carrier is not MISSING), test 8 (as-typed
`--sections` order, zero-compared-with-leaks → exit 1, empty runs → exit 2),
test 9 (repeated flags, empty value, non-object plan files, `--lane constructor`).

`# tests` lines:
- with `TITAN_RUNS_ROOT` / `TITAN_TREE_ROOT` set: `# tests 20 # pass 20 # fail 0 # skipped 0`
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/control-check.test.mjs`: `# tests 20 # pass 17 # fail 0 # skipped 3` (15–17 skip: no gate runs)
- (both re-run after the verify round, on the files in FILES; count unchanged at 20)

No Python in this lane (0 Python tests). Node v22.21.0 locally, sharp 0.35.6
(in the root lockfile; CI's `npm ci` installs it — tests build PNGs with it).

## MUTATIONS

Protocol: each mutation applied to a COPY of the file in a mktemp mirror of the
needed tree slice (`proof-mutate.mjs.txt` + `proof-mutations.json`), the whole test
file run there with the campaign runs, the copy restored and its sha256 re-checked.
W's files were never edited; their digests after the run equal the FILES table.
Full transcript: `mutations.out.txt` (baseline 0 failing; "ALL MUTATIONS CAUGHT";
0 failing after restores).

1. CLI main guard → bare `argv[1] === pathname` test: test 1 failed
2. withdrawn carriers not subtracted: test 2 failed (also 6, 11, 12)
3. alpha channel ignored in comparePixels: test 3 failed
4. tests.list stem keeps `.html`: test 4 failed
5. pixel-identical re-encode counted as change: test 5 failed (also 6, 11, 12)
6. may-move read before ring-fenced: test 6 failed (also 11, 12, 15)
7. vanished carrier filed as leak, not MISSING: test 7 failed (also 11)
8. scope refusal removed: test 8 failed (also 11)
9. two plan flags accepted: test 9 failed
10. `--no-plan --lane` refusal reworded: test 10 failed (also 12)
11. JSON key order (mayMove/ringFenced before missingCarriers): test 11 failed (also 12, 15)
12. `--no-plan` banner not printed: test 12 failed (also 16)
13. record echoes the resolved pre dir, not the id: test 13 failed (also 15, 17)
14. a `'wave55'` literal on a code line: test 14 failed
15. may-move label text generalised: test 15 failed (also 6, 11, 12)
16. `--no-plan` banner em dash → hyphen: test 16 failed (also 12)
17. section scope iterated in reverse: test 17 failed (also 11, 12, 15, 20)

Skeptic round (same harness, same run — 35 mutations, baseline 20 tests 0 failing,
"ALL MUTATIONS CAUGHT", 0 failing after restores; the 17 above re-ran on the new
files and all still fail their test):

18. test 2: lane looked up without the own-key check → failed (also 9)
19. test 7: size-changed carrier printed as MISSING again → failed
20. test 8: zero compared refuses even when leaks were read → failed
21. test 8: `--sections` sorted instead of as typed → failed
22. test 8: empty-scope refusal removed → failed
23. test 9: repeated flag accepted → failed
24. test 9: empty flag value accepted → failed
25. test 9: non-object plan accepted → failed
26–31. test 18: the six S1 mutants (drop `shift === runShift`; drop `shift !== 0`;
    drop the `norm` check; skip absent-before documents; alphabetical order;
    unnamed documents first `?? -1`) → each failed test 18
32. test 19: tie-break by `localeCompare` again → failed
33. test 20: events buffered until the engine returns → failed
34. test 20: failure rethrown (exit 1, raw stack) → failed
35. test 20: decode failure no longer names the file → failed

Verify round (same harness, re-run whole on the files in FILES — 51 mutations,
baseline 20 tests 0 failing, "ALL MUTATIONS CAUGHT", 0 failing after restores;
transcript `mutations.out.txt`). Mutations 1, 5 and S1's "new document skipped"
were re-pointed at the moved lines (`if (isMain(import.meta.url)) {`, `return`
instead of `continue`); 34 and 35 were replaced because the code they mutated is
gone (34: main's rejection swallowed by a `() => {}` handler — exit 0, nothing on
stderr; 35: the capture wrapper `naming('capture …')` bypassed). New:

36. test 20: no `uncaughtException` catch-all (EPIPE → exit 1, raw stack) → failed
37. test 20: print-once guard removed (one line per failed write) → failed
38. test 20: main's own code overwrites the catch-all's exit 2 → failed
39. test 20: the catch-all exits 1 → failed
40. test 20: `TITAN_DEBUG` no longer adds the stack → failed
41. test 20: IR-document wrapper bypassed → failed
42. test 20: plan wrapper bypassed → failed
43. test 20: may-move sets built on first use again (eager build removed) → failed
44. test 20: ring-fenced sets built on first use again → failed
45. test 20: the wrapper loses the error class → failed
46. test 20: a thrown non-Error not wrapped → failed
47. test 20: plan label without a file not trimmed → failed
48–51. test 18: the reviewer's four N2 mutants (`Math.abs` running shift;
    `shifts.size >= 1`; `components` read only as an array; `shift +${…}`) → each failed

A first run of this round showed five survivors; each was resolved by changing code
or tests, never by dropping the mutant: the CLI's `.then(…, fail)` was redundant
(node raises the rejection into the `uncaughtException` handler) and was deleted;
the EPIPE case had no async gap, so it was moved onto a pair that decodes (which
exercises the print-once and no-overwrite guards); the two "lazy" mutants were
equivalent (the eager sets were still built) and were rewritten to remove the build.

## DEVIATIONS FROM CONTRACT

- `control-check.test.mjs` is 642 lines (target ≤300 per file). The overrun is
  the synthetic-run builders and 21 tests in the one top-level file the contract
  requires; the tool files are 135 and 308 lines (the engine passed 300 by the
  round-4 same-run guard; splitting it now would move recorded-byte code for 8 lines).
- Run ids in `goldens.json` include `wave54-final` (three runs, not two) because
  calibration §1 and the control-open projection read the wave54-final →
  wave55-open pair. At the next prune (current + previous gate) test 16 and 17 will
  FAIL rather than skip, by the three-state rule: re-key or drop those rows then.

- Deliberate divergences from the frozen copies (skeptic round; no committed record
  contains any of these inputs — G1, O, C1, C2, D56r re-ran byte-identical): two
  runs with no section refuse (frozen: CONTROL HOLDS); a size-changed carrier
  prints no MISSING row (frozen: MISSING while holding); wire documents tests.list
  does not name tie-break by UTF-16 code units (frozen: `localeCompare`). That is
  wider than "locale-dependent" (verify round N5): code units also differ from
  `localeCompare` for plain ASCII under every locale — upper case before lower case,
  `-` / `_`, digits. Input that shows it: unnamed documents `Zeta` (a wire carrier,
  +1 component) and `alpha` (ids +1): shared HOLDS (Zeta first explains alpha), both
  frozen copies FAIL under en_US (alpha first, an unexplained shift). Dormant: every
  document of the recorded runs is named in tests.list. Repeated flags, empty
  values, non-object plans and failures part-way exit 2 (frozen: first occurrence
  wins / accepted / exit 1 with a stack). A reader that closes stdout early gets
  exit 2 and one line (verify round N1; frozen: a raw EPIPE stack with exit 1 when
  the pair decodes, exit 0 when it does not — input: `… --no-plan | true`). An IR
  document or plan that crashes the read names itself in the line (N3; frozen: a
  stack). The differential tests (11, 12, 18) use inputs outside these cases; none
  closes stdout or feeds a broken file, so none depends on the old behaviour.
- Round 4 (cross review verdict-integrity S2): the same run on both sides refuses,
  exit 2, one stderr line, nothing on stdout, no `--json` — compared by device +
  inode, so a symlink alias, a trailing slash, a run id vs its path and another
  letter case on a case-insensitive volume are all caught; one level down, a
  `sections/<sec>/<capture dir | per-test-ir>` that is one directory in both runs
  refuses before any row (after the `--no-plan` banner, which precedes the scope read
  in every copy). Frozen copies: CONTROL HOLDS, exit 0. Input that shows it:
  `control-check.mjs wave55-final wave55-final --wave 55 --sections CSS2` (shared:
  `REFUSED — wave55-final and wave55-final are the same run dir: …`, exit 2). The
  differential that fed `pre pre` (test 13 'no-plan identity') now feeds `pre` and
  a byte copy of it; the usage / calibration tests that used `pre pre` use a copy
  too; no differential feeds the same directory twice (test 6 pins the frozen
  wave-56 copy holding on it, as the record of the difference).

## ORCHESTRATOR REQUESTS

1. `tools/titan/code-paths.txt` — append (the readers are not built into a device run):
   ```
   :(exclude)tools/titan/control-check.mjs
   :(exclude)tools/titan/control-check-lib.mjs
   ```
2. `tools/titan/README.md` — tool row:
   `| control-check.mjs (+ control-check-lib.mjs) | Byte-identity control between two gate runs: every composed capture and per-test IR document must be identical unless the plan names it (carrier / may-move / ring-fenced; withdrawn carriers subtracted). \`node tools/titan/control-check.mjs <pre> <post> (--exp <plan> \| --wave <NN> \| --no-plan) [--lane <id>] [--sections a,b] [--json out]\`; exit 0 holds / 1 leak / 2 refused. Replaces results/wave5{3,4,5,6}-gate/control-check.mjs (frozen as history). |`
3. `tools/titan/fixtures/README.md` — row:
   `| control-check/ | goldens.json (run ids, records, frozen oracles), wave56/ verbatim copies of the untracked wave-56 control-check.mjs (.txt) and its calibration record (sha256 + copy date in goldens.json) |`
4. Doc test count: this file adds 21 tests to the `tools/titan/*.test.mjs` sweep (20 before round 4, 17 before the skeptic round).
5. Callers to switch when the campaign lands wave 56 (not editable here):
   `wave56-gate/open56-readout.sh:45` (untracked in CAMP) should call
   `node tools/titan/control-check.mjs $PREV $CUR --no-plan --json …`; plan-build's
   `controls` command strings should emit `tools/titan/control-check.mjs … --wave <NN>`
   (readout / plan-build lanes).

## FOLLOW-UPS

- The may-move row label `(L6 band: its score is bound by R5)` names a wave-55
  lane; kept verbatim because G1 (32 may-move rows) is byte-identical with it.
  Generalising it (e.g. a plan key for the band owner) breaks G1 — needs a new
  record or a format switch.
- Inherited printer quirk (pinned in test 6): a size-mismatched capture carries a
  `note`, and the row printer treats any note as "present on one side only", so a
  size-mismatched may-move / ring-fenced capture is PRINTED as `LEAK` while it is
  counted (JSON, totals, verdict) in its real class. (The same quirk on a CARRIER —
  printed as MISSING — was fixed in the skeptic round, S8: no oracle input has it.) Fixing it changes output bytes
  for that case (no current record has it; the frozen copies all do it — tests 11/12
  would need the oracle comparison relaxed for it).
- Refusal asymmetry kept: a missing carrier exits 2 AFTER `--json` is written, an
  empty section exits 2 BEFORE (every v2 copy). A reader that reads the JSON after
  exit 2 should check the exit code.
- Ring-fenced / may-move stems that appear or vanish on one side are LEAKs (only
  carriers get MISSING); inherited, undocumented in the originals.
- The withdrawn-carriers count line counts capture stems with duplicates across
  reverts (wave-55 record says 28); kept for byte identity.
- `--format v1` was not added: the wave-55 opening record is compared by
  PROJECTION(v1-keys) instead (a v1 switch would print wave-54 text over wave-55
  semantics — pre-side iteration, scope refusals — and could mislead).
- Round 4 leaves the finest grain open: a single capture or IR FILE linked from the
  other run (not its directory) still reads `identical`. A per-file inode check would
  add two stats per capture and a mid-stream refusal; no run of record has a link
  (find -type l / -links +1 empty under CAMP's runs on 2026-12-20).
- Local proof rows need runs with a one-wave shelf life; the CI rows (tests 10–12)
  are what guard byte behaviour afterwards.


## SKEPTIC ROUND

Findings in `skeptic.md`; each reproduced first (the repro commands in `skeptic.md`, and a
mutation run of the S1/S2 mutants on the pre-fix files: all 8 survived, 17/17 pass).
After the fixes: both test runs (20/20 and 17 pass + 3 skipped, `# tests 20` both),
goldens re-run (`goldens.out.txt`, `differential-wave56.out.txt`: every row
IDENTICAL / EQUAL as before, only the header date and digests changed), mutation
proof re-run (`mutations.out.txt`, 35/35 caught), ignored-files check empty, no
tracked file changed.

- S1 (major) — fixed: new test 18 pins the wire rule on a synthetic pair (unexplained
  shift, content change under explained shift, zero shift, new document,
  non-alphabetical tests.list order, unnamed document sorting last) and runs both
  frozen copies on it (byte-equal); the six skeptic mutants each fail test 18
  (MUTATIONS 26–31).
- S2 (minor) — fixed: test 8 now pins zero-compared-with-leaks → exit 1 and the
  as-typed `--sections` order; both mutants fail test 8 (MUTATIONS 20, 21).
- S3 (minor) — fixed: tie-break by UTF-16 code units instead of `localeCompare`;
  test 19 runs en_US / sv_SE / C and gets one verdict; repro now HOLDS under both
  locales; `localeCompare` mutant fails test 19. No record changes (every recorded
  document is named in tests.list).
- S4 (minor) — fixed: no section in either run → `REFUSED — no section to compare:
  … (exit 2)`; pinned in test 8 (MUTATION 22).
- S5 (minor) — fixed: any flag given twice → usage refusal `flag(s) given more than
  once: …`; repro gives 2 / 2 / 2; pinned in test 9 (MUTATION 23).
- S6 (minor) — fixed: own-key lane lookup (`--lane constructor` → `no lane
  constructor in expectations.json (have A)`, exit 2); a plan file that is null /
  [] / string / number → `is not a JSON object`; an empty flag value → `given an
  empty value`; pinned in tests 2 and 9 (MUTATIONS 18, 24, 25).
- S7 (minor) — fixed: the engine streams each line through `cfg.onEvent`, the CLI
  catches any failure after parsing and prints one `REFUSED — the control could
  not finish: … (exit 2)` line; decode failures name the file. Repro: corrupt PNG
  exit 2 with the banner and the first section's row on stdout; unwritable
  `--json` exit 2 after the totals; wrong-shaped plan exit 2. Pinned in test 20
  (MUTATIONS 33–35).
- S8 (minor) — fixed: MISSING only for a carrier present on one side (`!('px' in
  c)`); a size-changed carrier prints nothing and counts as a carrier; repro now
  prints no MISSING row, exit 0. Pinned in test 7 (MUTATION 19). No record has a
  MISSING row (`grep MISSING` over every wave5x control record: none).


## VERIFY ROUND

Items from `verify.md` (second reviewer, 2026-12-18). Each repro was run first, as
written, on the pre-round files (digests 18da5650… / aa9a48ad…): N1 gave exit 1 and
`Error: write EPIPE` with a stack; N3 gave the line with no file. The runMain change
in gate-common did not close either (N1's EPIPE is emitted asynchronously, after
runMain has returned; N3's line came from this tool's own catch in main()). After
the fixes: both test runs `# tests 20` (20 pass / 17 pass + 3 skipped, 0 fail),
every golden re-run byte-equal (`goldens.out.txt`, `differential-wave56.out.txt`:
G1 txt 14067 B + json 32657 B IDENTICAL, C1/C2 EQUAL, O IDENTICAL after v1-keys,
R3 IDENTICAL, D56r IDENTICAL both pairs), mutations 51/51 caught, ignored-files
check empty, no tracked file changed, no wave literal on a tool code line, no
`runs/wave<NN>-` on a test code line.

- N1 — fixed. ONE `process.on('uncaughtException', fail)` in the CLI is the
  catch-all for everything after runMain (a rejected main() reaches it too, so the
  per-call try/catch in main() was deleted); `fail` prints gate-common's
  `unfinishedLine` once, adds the stack under `TITAN_DEBUG=1`, sets exit 2, and
  main()'s own code cannot overwrite it. Repro now: `2` / one line
  `REFUSED — could not finish: Error: write EPIPE (exit 2; …)`. Pinned in test 20
  (EPIPE during a decode; mutations 36–40). Documented difference from the frozen
  copies (DEVIATIONS).
- N2 — fixed (tests only; the tool was already right). Section `css-x` in test 18
  (carrier losing a component, mixed shifts, `components` map, `shift -1` printed);
  the four mutants each fail test 18 (48–51); test 18's differential shows both
  frozen copies byte-equal on the extended pair.
- N3 — fixed, as a class: the engine wraps each input once — every capture pair,
  every IR document pair, the plan view (`naming(label, step)`: prefix the label,
  keep the error class) — instead of a check per bad shape; planView now builds the
  may-move / ring-fenced sets for every platform up front, so a wrong-shaped plan
  key fails inside the plan wrapper before any row. The decode-only naming in
  `fsIo` became redundant and was deleted. Repro now: `REFUSED — could not finish:
  SyntaxError: IR document <a>/…/q.json vs <b>/…/q.json: Expected property name …`.
  Pinned in test 20 (SyntaxError, TypeError on `null`, three plan shapes, the
  library calls; mutations 35, 41–47).
- N4 — fixed: DEVIATIONS now says 591 lines / 20 tests / 131 and 296 lines (the
  figures of the files in FILES).
- N5 — fixed (wording): DEVIATIONS states that code-unit order differs from
  `localeCompare` for ASCII too, with the input that shows it (`Zeta` carrier +1,
  `alpha` +1: shared HOLDS, frozen wave-56 copy FAILS under en_US — re-run here from
  a scratch mirror). No code change: the code-unit order is the fix S3 chose, and no
  record has an unnamed document.

## ROUND 4

Final fix round (2026-12-20). Item reproduced first on the round-3 files (digests
b3ac29b1… / f10fff8e…): `control-check.mjs wave55-final wave55-final --wave 55
--sections CSS2` → `CONTROL HOLDS …`, exit 0.

- verdict-integrity S2 — fixed, as a class. The engine refuses `pre` = `post` before
  anything is printed: `REFUSED — <pre> and <post> are the same run dir: a control of
  a run against itself compares every capture with itself and holds; compare two
  different runs (exit 2)` (readout's "same run dir" / the geometry gate's "is the run
  itself … compare the picture with itself and pass" family). The CLI's io gives
  `samePath` = device + inode (readout's sameDir); an io without it compares resolved
  paths. Sibling closed: a `sections/<sec>/<capture dir | per-test-ir>` that is one
  directory in both runs (a linked section) refuses before any row. Repro now: exit 2,
  one line, also with `--no-plan`, `<run>/` and `WAVE55-FINAL` (the symlink-alias
  spelling is exercised on synthetic runs only: a link into CAMP is forbidden).
  Pinned in new test 6; tests 10, 11, 13 no longer feed the same directory twice.
  Documented difference added (DEVIATIONS, "Round 4").
- Mutations (applied to a `cp -cR` mirror of W under mktemp -d, restored, cmp-verified):
  M1 run-level check removed (reviewer's mutant) → test 6 fails; M2 samePath by path
  text → 6; M3 section-dir check removed → 6; M4 io fallback `() => false` → 6 (first
  survived: the lib case reached the scope refusal, also exit 2 — the test now pins
  the exact refusal event); M5 inode compare that never matches → 6. 5/5 caught.
- Tests: env 1 (local inputs) `# tests 21`, 21 pass, 0 fail; env 2 (CI-like) `# tests
  21`, 18 pass, 3 skipped (local-run goldens: no runs root), 0 fail; env 3 (camp-sim)
  `# tests 21`, 21 pass, 0 fail. No python in this lane.
- Callers (env 2): plan.test.mjs + readout.test.mjs `# tests 45`, 33 pass, 12 skipped,
  0 fail (a first run during the readout lane's concurrent edit showed 2 transient
  failures in readout.test.mjs; re-run alone twice and combined: 0 fail).
- Goldens: G1 re-run, `cmp` IDENTICAL (txt 14067 B, json 32657 B); C1/C2, O, R3, D56r
  byte-checked by tests 16–19 in envs 1 and 3, all pass. Forward-use grep clean (no
  wave literal on a tool code line, no `runs/wave<NN>-` on a test code line); no `!!`
  under this lane's paths; `git status --short | grep -v '^?? tools/titan'` empty.
- Digests: FILES table refreshed (CLI 55889e25…, engine e0d3bb22…, test 7a003638…;
  fixtures unchanged).

## CLOSING STEP

Item closed (2026-12-20): `verify4.md` SERIOUS — the linked `per-test-ir` refusal was unpinned (mutant M5,
"section-directory check skips `per-test-ir`", left all 21 tests green).

- What changed: tests only (`control-check.test.mjs`, test 6). The tool was already right (CLI `55889e25…` and
  engine `e0d3bb22…` are unchanged). Test 6 now builds `irl`, a byte copy (`fs.cpSync`, recursive) of its
  synthetic pre run under the test's own os.tmpdir() root; first asserts that the copy, compared with the pre
  run, HOLDS (exit 0 — a different directory with identical bytes is two runs), then replaces the copy's
  `sections/css-q/per-test-ir` with a symlink to the pre run's (the link points at the test's own synthetic run)
  and asserts exit 2, stdout = the `--no-plan` banner only, and the exact stderr line
  `REFUSED — css-q/per-test-ir of <pre> and <irl> are the same directory: … (exit 2)`. Test count unchanged (21).
- Mutant (on a `cp -cR` mirror of `tools/titan` under `mktemp -d`, `node_modules` linked to W's; W never edited):
  M5 — `[...Object.values(CAPTURE_DIRS), 'per-test-ir']` → `[...Object.values(CAPTURE_DIRS)]` in the section
  check of `control-check-lib.mjs`: **test 6 FAILS** (`expected: 2, actual: 0`, stdout `CONTROL HOLDS …`);
  suite `# tests 21 # pass 17 # fail 1 # skipped 3` (env 2). Mirror restored by `cp` from W, `cmp` equal,
  sha256 `e0d3bb22…`; suite on the restored mirror `# tests 21 # pass 18 # fail 0 # skipped 3`.
- Reviewer's repro, on scratch clones: `cp -cR` of CAMP's `wave55-open` to `<mktemp>/runs/open`, `cp -cR` of
  that to `<mktemp>/runs/irl2`, its `css-color/per-test-ir` replaced by a link to `<mktemp>/runs/open/…` (my copy,
  never CAMP). `control-check.mjs open irl2 --no-plan --sections css-color --runs-root <mktemp>/runs`: real tool
  exit 2 with the `css-color/per-test-ir … same directory` line; M5 mutant `CONTROL HOLDS`, exit 0. Scratch removed.
- Goldens: the tool files are byte-unchanged, so every record reproduces as before; tests 15–17 (G1 IDENTICAL,
  C1/C2 PROJECTION, O PROJECTION) ran and passed in envs 1 and 3.
- Four environments (`tools/titan/control-check.test.mjs`):
  - env 1 (local inputs): `# tests 21 # pass 21 # fail 0 # skipped 0`
  - env 2 (CI-like): `# tests 21 # pass 18 # fail 0 # skipped 3` (15–17: no gate runs)
  - env 2b (CI-python): `# tests 21 # pass 18 # fail 0 # skipped 3` (same reason; no Python in this lane)
  - env 3 (camp-sim): `# tests 21 # pass 21 # fail 0 # skipped 0`
- Hygiene: `git status --short | grep -v '^?? tools/titan'` empty; no `!!` under `tools/titan`; no symlink
  created into CAMP; nothing written under CAMP; no `runs/wave<NN>-` on a test code line.
- Not touched (outside the item): verify4 minors 1–4 (M10 `dev` unpinned; the section refusal says "captures"
  for `per-test-ir`; TESTS-section numbering drift; single linked file still `identical` — FOLLOW-UP above).

ORCHESTRATOR REQUESTS (closing step): none new. Test count for the docs stays 21; no code-paths change.

STATUS: COMPLETE
