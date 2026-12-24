STATUS: COMPLETE (closing step 2026-12-20: verify4 V1 / V2 closed by three tests; 25 tests)

# Lane plan-prose — note

Owned (CONTRACT.md §3): `tools/titan/plan/plan-prose.py`, `tools/titan/plan/json-intended-diff.py`,
`tools/titan/plan-prose.test.mjs`, `tools/titan/fixtures/plan-prose/`. Started from
`wave55-plan/plan-prose.py` (blob 999b19fe…) and `wave55-plan/regen.expectations-diff.py` (blob 03137f7f…), plus its
two siblings `fix-r4.expectations-diff.py` (2c7efb0e…) and `fix-r6.expectations-diff.py` (23703dac…), whose formats
the shared diff also reproduces. Last run green: 2026-12-18 (after round 3, see ROUND 3).

## FILES

sha256 of every owned file (2026-12-18, after round 3; every mutation ran on a mirror copy, see MUTATIONS):

```
25520186cfee10fb672082016146d242683c87285356f98756f44955720d626e  tools/titan/plan/plan-prose.py
1f9f402bcc4e293e6596be8bce2ecaaeedb1f119d7c19101cb1eebcbbfb85572  tools/titan/plan/json-intended-diff.py
d6e44001433e85c7aeefb4912a9ef22232c7049b5a128bd83b279fe8a5c945aa  tools/titan/plan-prose.test.mjs
d93ad33f4f0e68fcf1f446c1530ca531fd593a0c985898e5c4e39e22b205a477  tools/titan/fixtures/plan-prose/README.md
feb4b7ffe6b06ab6694460023968b277cf44855b38d1f9ee9ed8d5e3a1018f27  tools/titan/fixtures/plan-prose/goldens.json
bdb508fa23fc1dda96e4cb0035800b61fd807c54fb9189112ab4d5c5d0f61798  tools/titan/fixtures/plan-prose/wave55.prose.json
0535e42084dd92fc5953520e0a0d2e48638bbd1f3d4cfc9c4ddbec49e40ad2b3  tools/titan/fixtures/plan-prose/wave55.regen.intended.json
15cd6ad6b5161f33304fe1646820d838b5d42dccaa5b82ac15390a1def06a8ea  tools/titan/fixtures/plan-prose/wave55.check.expected.txt
dc98a0e4e070dad30f2e4eaa054360d69d9a0c4b9aa9ef8660a595e59512a38c  tools/titan/fixtures/plan-prose/synthetic/PLAN.md
eb83499a36931e49ebb04f54239d233a16ccebb938d63ae185d0f3a4c3ff6e53  tools/titan/fixtures/plan-prose/synthetic/cells-wave96-final.json
caa6b78cda67f00db08d912092aca9d5a6c1447b797d35a5f2e3c6607c5edd1b  tools/titan/fixtures/plan-prose/synthetic/expectations.json
b4733da2abf15f7ad97069b8654e5689c96b565e24f61637bfccfbc040bf28c4  tools/titan/fixtures/plan-prose/synthetic/landing-manifest.json
e4480a3e68fd5da1f1968d7d7733709e686b7c27a11994b288dc531c89cc9cbf  tools/titan/fixtures/plan-prose/synthetic/plan-build.out.txt
```

Beside this note: `goldens.txt` (the golden commands and their results, run by hand on 2026-12-18).

Ignored-files check, `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan/plan tools/titan/fixtures/plan-prose tools/titan/plan-prose.test.mjs | grep '^!!'`:
empty (no `!!` line; re-run after round 3 with `-- tools/titan`: no `!!` line at all). No `__pycache__` under
`tools/titan/plan/` (every spawn uses `-B`; plan-prose.py also sets `sys.dont_write_bytecode` before importing gate_common).
`git status --short tools/titan/results/wave55-plan` is empty: no frozen file was touched. Fixtures total 48 KB.

Forward-use grep, `grep -nE 'wave[0-9]{2}' tools/titan/plan/plan-prose.py tools/titan/plan/json-intended-diff.py`: three
hits, all on `#` comment lines (provenance lines 14 / 11 / 14).

## CLI

```
plan-prose.py (--fill [--out FILE] | --check | --render NAME) (--exp FILE | --wave NN)
              [--prose FILE] [--cells FILE] [--report FILE] [--landing FILE] [PLAN.md]
```
- The plan is required (`gate_common.plan_path`: no default plan). `--cells` / `--report` / `--landing` / `PLAN.md`
  default to files BESIDE THE PLAN (`cells-<runOfRecord>.json`, `plan-build.out.txt`, `landing-manifest.json`,
  `PLAN.md`), never beside the script.
- Per-wave values come from the plan's optional `planProse` key OR `--prose FILE` (both = exit 2). Keys and their
  plan-derived defaults are in `fixtures/plan-prose/README.md`; wave 55 has no `planProse`, so its goldens pass
  `--prose fixtures/plan-prose/wave55.prose.json`.
- `--fill` rewrites PLAN.md in place, or writes `--out`. `--check` and `--render` write nothing.
- Exit 0 holds / written; 1 violations; 2 usage, a missing / duplicated / unknown block under `--fill` (wave 55's message;
  wave 55 exited 1 there — round 3, M8), a cells snapshot whose `run` is not the run of record (M5), missing / unreadable / malformed input (bad JSON, a wrong root type, a plan key a renderer needs is absent),
  unknown `--render` name, an unknown prose key or a prose value of the wrong JSON type, a landing rule outside the
  grammar or naming an absent lane or unit, a lane id that is not `L<n>-<name>` or shares its `L<n>`, a fill target
  (`--out` or the positional PLAN.md) that IS one of the run's inputs (by file identity: hard link, symlink, case
  variant), or an unwritable path. Anything else that stops the tool (an error nobody planned for) is exit 2 through ONE
  top-level `except Exception` with ONE line in runMain()'s wording, `REFUSED — could not finish: <type>: <first line> (exit 2;
  TITAN_DEBUG=1 prints the stack)` (round 3, M10); a copy run without `gate_common.py` one folder up is the same kind of
  one-line refusal. Both tools force stdout AND stderr to UTF-8 (a stream the caller closed is skipped, M6). `--fill`
  encodes the text before opening the target, so a refusal never leaves PLAN.md empty (M7).
- Paths print as typed (`--wave 55` prints `tools/titan/results/wave55-plan/PLAN.md`).

```
json-intended-diff.py <before.json> <after.json> <before label> <generator file>
                      [--record NAME] [--to TEXT] [--intended FILE.json | --appends-only]
```
- No mode: wave 55 fix-r4 format, exit 0. `--appends-only`: fix-r6 format + verdict, exit 1 on a non-append.
  `--intended {"paths": {...}}`: regen format + intended-set verdict, exit 1 on a stray or missing path.
- `--record` (default `expectations-diff.txt`) and `--to` (default `the regeneration`) fill the first header line,
  which wave 55 hard-coded per copy. Exit 2 on usage / unreadable input / input that is not a JSON object / a
  non-list `planDecisions` / a malformed intended file / an id-keyed list that repeats an id (round 3, M9); anything else
  through ONE top-level `except Exception` (one `REFUSED — could not finish: …` line, as plan-prose). Stdout only.

## GOLDENS

| # | command (cwd = worktree root unless noted) | expected record | result | CI | local inputs / last green |
|---|---|---|---|---|---|
| G1 | `plan-prose.py --fill --out $TMP/PLAN.md --exp tools/titan/results/wave55-plan/expectations.json --prose fixtures/plan-prose/wave55.prose.json`; `cmp` | tracked `wave55-plan/PLAN.md` (all 36 gen blocks) | IDENTICAL (sha256 97a81175…) | yes | tracked files only; 2026-12-18 |
| G2 | `plan-prose.py --check --wave 55 --prose …/wave55.prose.json` | HOLDS; stdout = `fixtures/plan-prose/wave55.check.expected.txt` (36 blocks · 43 ids · 46 citations · 28 units, the frozen copy's own counts) | IDENTICAL | yes | 2026-12-18 |
| G3 | frozen `wave55-plan/plan-prose.py` (blob 999b19fe…) copied to a mirror under os.tmpdir() vs shared, `--render` of each of the 36 blocks and `--check PLAN.md` | the frozen copy's stdout | DIFFERENTIAL(999b19fe…, tracked wave-55 inputs): 36/36 blocks byte-equal, `--check` byte-equal | yes | 2026-12-18 |
| G4 | same, `--check` on 14 broken variants (stale block, bad / unscored citations, landing order swapped, stray counts, §9 row + lane heading, manifest drift; round 3: a block deleted, a block duplicated, an unknown block, a unit missing from the landing order, a unit listed twice, no landing-order block, the landing order reversed, one line per STRAY pattern ×14) | the frozen copy's stdout and exit 1 | DIFFERENTIAL(999b19fe…, mutated wave-55 inputs built in the test): byte-equal, each variant reaches its named RED lines (1, 2, 3, 4 incl. revertOrder / landingOrder, 5, 6, 7 ×14) | yes | 2026-12-18 |
| G5 | same, `--fill` on a stale PLAN.md; round 3: `--fill` on a PLAN.md with a block deleted / doubled / unknown | the frozen copy's rewritten file + stdout; for the refusals its stderr line | DIFFERENTIAL(999b19fe…): byte-equal, and equal to the tracked PLAN.md; refusals: same message (frozen exit 1, shared exit 2 — documented difference; the unknown-block line names PLAN.md resolved in the frozen copy, as typed in the shared one), nothing written | yes | 2026-12-18 |
| G6 | frozen `regen` / `fix-r4` / `fix-r6.expectations-diff.py` copies vs `json-intended-diff.py` (`--intended wave55.regen.intended.json` / plain / `--appends-only`) on the tracked expectations.json → a mutated copy (10 differences of every kind; the test accepts 10–19) | the frozen copies' stdout + exit (1 / 0 / 1) | DIFFERENTIAL(03137f7f… / 2c7efb0e… / 23703dac…, synthetic mutation of a tracked input): byte-equal, same exit | yes | 2026-12-18 |
| G7 | `json-intended-diff.py exp@611c9f93 exp@4e789976 'round-3 bytes (fix-r3, HEAD 611c9f93)' plan-build.py@4e789976 --record fix-r4.expectations-diff.txt --to 'the round-4 regeneration'` | `wave55-plan/fix-r4.expectations-diff.txt` | IDENTICAL (exit 0) | no (local-history) | commits 611c9f93, 4e789976; 2026-12-18 |
| G8 | `… exp@55dd4cd9 exp@821eb727 'b773904f (pre-stage-1)' plan-build.py@821eb727 --record fix-r6.expectations-diff.txt --to 'the round-6 regeneration' --appends-only` | `wave55-plan/stage1-regen.expectations-diff.txt` | IDENTICAL (exit 1, "appends only: NO", as recorded) | no (local-history) | commits 55dd4cd9, 821eb727; 2026-12-18 |
| G9 | `… exp@821eb727 exp@HEAD 'e65366b6 (stage 2)' plan-build.py@HEAD …same flags` | `wave55-plan/stage2-regen.expectations-diff.txt` | IDENTICAL (exit 1) | no (local-history) | commit 821eb727; 2026-12-18 |
| G10 | — | `wave55-plan/regen.expectations-diff.txt` | NOT REPRODUCIBLE: its "before" (sha256 8fbfc83a…) is none of the 7 expectations.json versions `git log --all` reaches (hashed 2026-12-18); the format is covered by G6 | — | — |
| G11 | — | `wave55-plan/fix-r6.expectations-diff.txt` | NOT REPRODUCIBLE: its "after" is the same uncommitted 8fbfc83a…; format covered by G6 / G8 / G9 | — | — |
| G12 | — | `wave55-plan/plan-prose.out.txt` (M1–M17 self-check) | NOT REPRODUCIBLE at HEAD by contract (§3: stale, M11 is refused by plan-build) — not a golden | — | — |

The history inputs (two expectations.json of ~560 KB) exceed the 200 KB vendoring aim, so G7–G9 are the Local-history
tier: shas in `goldens.json` `commits`, guarded by `gitCommitOrSkip`, read with `git show <sha>:<path>`. `runs` is `[]`:
neither tool reads a run dir. Records fix-r1/r2/r3.expectations-diff.txt were written by other, untracked one-off
walks with different formats; they are not this tool's records (the frozen records stand).

## TESTS

20 top-level tests in `tools/titan/plan-prose.test.mjs`, static list, no subtests (18 before the skeptic round; added:
"lane ids" and "locale and bytecode"):

- Unit (CI): plan-prose symlink usage; plan-prose usage refusals (now also malformed JSON, wrong root, no run of
  record, a missing plan key, PLAN.md a directory, unwritable `--out`, `--out` = an input); prose defaults from the
  plan; json-intended-diff symlink usage; json-intended-diff verdicts on tiny inputs (now also intended-but-unchanged
  only → NO); json-intended-diff usage refusals (now also malformed JSON, list root, `planDecisions: null`, an
  unhashable id); locale and bytecode (LC_ALL=C + PYTHONUTF8=0 + PYTHONCOERCECLOCALE=0, and a plain no-`-B` run of a
  copy); no wave literal on a code line (pure JS, runs with no Python).
- Committed-record golden (CI): G1, G2.
- Differential (CI): G3, G4, G5, G6.
- Forward use (CI): synthetic wave-97 plan via `--exp` with `planProse` (fill, then `--check` HOLDS, no `wave5x`
  in the render, the em-dash arm, `--out` printed as typed, a run id with a regex metacharacter); the plan's own
  landingRules enforced (`L<n>:*` and specific-unit rules) and malformed rules refused in `--check` and `--render`;
  lane ids (a consistent L2 → L10 rename HOLDS; dashless, metacharacter and shared short ids refused).
- The G4 differential's "§9 row and heading" variant now edits the heading where it is (before §9) and asserts both
  RED 2 and RED 5; "manifest drift" also mislabels a contingency unit and asserts all three RED 6 classes.
- Local-history golden (skips on CI): G7, G8, G9.
- Verify round: no new test (count stays 20); new assertions inside existing tests — fill-target refusals (cells,
  report, prose file, hard link, symlink, positional PLAN.md), deep.json in both refusal tests, prose type refusals,
  a numeric readAgainst, an extra rule key, a contingency-unit rule that HOLDS, and a hand-typed `L9 U1` landing line.

- Round 3: no new test (count stays 20); new assertions inside existing tests — eight G4 variants (X2, M2), three `--fill`
  refusals in G5 (M1, M8), the stray-only intended verdict and two appends-only non-appends (X1), the planProse /
  lanes / cellsFile refusals (M3), four runOfRecord shapes (M4), three cells-run refusals (M5), the surrogate in-place
  fill (M7), duplicate ids (M9), one-line catch-all wording and no `Traceback` in any refusal (M10), a lone copy and
  closed stdout / stderr (M6; the locale test is renamed "locale, bytecode and stdio"). The forward-use r.1 case now
  writes a cells copy whose `run` is `r.1` (the M5 refusal would otherwise fire; the escape it pins is unchanged).

`# tests` lines:
- with local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/plan-prose.test.mjs`):
  `# tests 20 · # pass 20 · # fail 0 · # skipped 0`
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/plan-prose.test.mjs`:
  `# tests 20 · # pass 1 · # fail 0 · # skipped 19` (on real CI, with python3 and a depth-1 clone: 17 run, the 3
  local-history rows skip; a git-less mirror shows exactly that: pass 17, skipped 3).

Python: interpreter `/opt/homebrew/bin/python3.12` (3.12.12; PIL 12.2.0, numpy 2.4.4 — neither imported: both tools
are stdlib-only, `pythonOrSkip(t, { modules: [] })`). 19 Python-driven tests RAN, 0 skipped. Also green (20/20) under
`TITAN_PYTHON=/usr/bin/python3` (3.9.6), under `LC_ALL=C`, and under `LC_ALL=en_US.ISO8859-1` (was 12/18, S5). The
test file removes its os.tmpdir() scratch at exit (S7): `plan-prose-*` dirs before / after a run: 0 / 0.

## MUTATIONS

Protocol: `cp` → sha256 → edit one line of the tool → `node --test --test-name-pattern <that test>` → `cp` back →
sha256 verify (runner kept outside the repo). Every mutation turned exactly its test red (pass 0, fail 1); every file
restored: plan-prose.py e57f717c3438… → e57f717c3438…, json-intended-diff.py 878f47fcc4ea… → 878f47fcc4ea… (digests of the
pre-skeptic files, the state this first protocol ran on; later rounds mutated mirrors only).

1. plan-prose symlink usage — `__main__` usage exit 2 → 0: FAILED.
2. G1 fill golden — revert-rule bullet `**…**` → `*…*`: FAILED.
3. G2 check record — summary `decision ids` → `decision id`: FAILED.
4. G3 render differential — opening block `- also:` → `- also :`: FAILED.
5. G4 broken-variant differential — check-3 text `disagrees with` → `disagrees vs`: FAILED.
6. G5 fill differential — fill line `blocks rendered` → `block rendered`: FAILED.
7. prose defaults — default readerChanges label shortened: FAILED.
8. plan-prose usage refusals — a value flag may eat a following `--flag`: FAILED.
9. forward use fill/check — default probeNoteKeys `'on'` → `'in'`: FAILED.
10. forward use landingRules — rules loop sliced to `[:0]`: FAILED.
11. no wave literal — a code line `_W = 'wave55-plan'` added to json-intended-diff.py: FAILED.
12. json-intended-diff symlink usage — usage exit 2 → 0: FAILED.
13. G6 diff differential — plain prefix window 60 → 50: FAILED.
14. tiny verdicts — a removal counted as an append: FAILED.
15. json usage refusals — both verdicts accepted: FAILED.
16. G7 — `common prefix:` → `common prefix` in the plain format: FAILED.
17. G8 — `# appends only:` → `# append only:`: FAILED.
18. G9 — same mutation, run against G9 alone: FAILED.

Skeptic round (2026-12-18). Protocol: a fresh mirror under `mktemp -d` per mutation (gate-common.mjs, gate-testkit.mjs,
gate_common.py, plan-prose.test.mjs, `plan/`, `fixtures/plan-prose/`, `results/wave55-plan/`), one edit to the COPY,
`node --test` on the copy; W was never edited for a mutation. Unmutated mirror: pass 17 · fail 0 · skipped 3 (no git →
G7–G9 skip). Every mutation below: pass 16 · fail 1, the named test red.

19. side grammar refusal off → landingRules test. 20. unknown prose key refusal off → landingRules. 21. unknown unit
refusal off → landingRules. 22. landingRules list check off → landingRules. 23. rule key-set check off → landingRules.
24. `check_landing_rules(pr)` call dropped → landingRules (the `--render` mode). 25. landing-order regex back to `L\d`
→ lane ids. 26. lane-id format refusal off → lane ids. 27. shared short-id refusal off → lane ids. 28. check 5 → `pass`
(S3) → G4 differential. 29. specific-unit side `else []` (S3) → landingRules. 30. check-6 contingency-kind branch off
(S3) → G4. 31. `re.escape(pr.RUN)` → `pr.RUN` (S3) → forward fill. 32. landingRules validation loop removed (S3) →
landingRules. 33. no-run-of-record refusal off (S3) → plan-prose usage refusals. 34. `--out` printed resolved (S3) →
forward fill. 35. em-dash arm default → `none` (S3) → forward fill. 36. json `rc = 1 if stray` (S3) → json tiny
verdicts. 37. plan JSON decode refusal off → plan-prose usage refusals. 38. plan root-type refusal off → usage
refusals. 39. generic malformed catch removed (plan-prose) → usage refusals. 40. read OSError refusal off → usage
refusals. 41. `--out` write refusal off → usage refusals. 42. json decode refusal off → json usage refusals. 43. json
root-object refusal off → json usage refusals. 44. json planDecisions list refusal off → json usage refusals. 45. json
generic malformed catch removed → json usage refusals. 46. plan-prose stderr reconfigure removed → locale and bytecode.
47. json stderr reconfigure removed → locale and bytecode. 48. `sys.dont_write_bytecode` removed → locale and bytecode.
49. `--out`-is-an-input refusal off → usage refusals. 50. test helper: `PYTHONUTF8: '1'` removed from `py()`, run under
`LC_ALL=en_US.ISO8859-1` → the four differentials (G3, G4, G5, G6) red; with it, 17/17 + 3 skipped.
Verify round (2026-12-18), same mirror protocol (script outside the repo; a fresh mirror per mutant; unmutated mirror:
pass 17 · fail 0 · skipped 3). 51. plan-prose catch-all `except Exception` → the old six-type tuple → usage refusals
(deep.json). 52. json-intended-diff catch-all → its old five-type tuple → json usage refusals (deep.json). 53. `samefile`
→ realpath string compare → usage refusals (hard link). 54. `samefile` → abspath string compare → usage refusals (hard
link, symlink). 55. `os.path.exists(target) and` dropped → G1, usage refusals, forward fill (3 red: a new target is not
an input). 56. message `target_shown` → `opts['--out']` → usage refusals (the positional case). 57. cells dropped from
`inputs` → usage refusals. 58. report dropped → usage refusals. 59. `--prose` file not appended → usage refusals.
60. probeNoteKeys elements unchecked → landingRules (`[1]`). 61. `_STR` accepts anything → usage refusals + landingRules.
62. prose type loop off → usage refusals + landingRules. 63. `SHORT.get(x, x)` → `SHORT[x]` → lane ids (the L9 line).
64. contingency allowance off in check_landing_rules → landingRules. 65. exact rule key set → subset → landingRules.
Every mutant: at least one named test red; W never edited for a mutation.
Round 3 (2026-12-18), same mirror protocol (`mktemp -d` mirror per mutant, one perl edit to the COPY — the runner
refuses a no-op edit — `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test` on the copy; unmutated mirror pass 17 ·
fail 0 · skipped 3). Every mutant below: pass 16 · fail 1 (two: pass 15 · fail 2), the named test red.
66. X1 reviewer's pair (stray ignored in YES/NO and rc) → json tiny verdicts. 67. rc only → tiny verdicts. 68. YES/NO
text only → tiny verdicts. 69. appends-only `y.startswith(x)` → True → tiny verdicts + G6. 70. appends-only `op == '-'`
dropped → tiny verdicts + G6. 71. X2 reviewer's triple → G4. 72. `names.count(n) != 1` → False → G4 (block deleted).
73. `order.count(x) != 1` → `> 1` → G4 (unit missing). 74. revertOrder loop → `[]` → G4 (reversed). 75. "unknown block"
line off → G4. 76. "no landing-order block" line off → G4. 77. `names.count(n) < 1` (doubles pass) → G4 (block
duplicated). 78. `order.count(x) < 1` → G4 (unit listed twice; survived until that variant was added). 79–81. STRAY
`\d+ in full`, `\d+ withdrawn`, `may-move \d+` dropped → G4 (every stray pattern). 82. fill `if missing or dup` → False → G5.
83. unknown block left as is in fill → G5. 84. fill refusal back to `sys.exit` (exit 1) → G5. 85. planProse-object refusal
off → usage refusals. 86. no-lanes refusal off → usage refusals. 87. cellsFile untyped → usage refusals. 88. runOfRecord
fallback on falsy (`not d.get(...)`) → usage refusals. 89. cells-run check off → usage refusals. 90. cells-run check only
when `run` present → usage refusals (runless snapshot). 91. `except ImportError` → another type → stdio test. 92. plan-prose
stream guard → `if True` → stdio test. 93. json stream guard → `if True` → stdio test (survived on the usage-only run;
killed by the `2>&-` diff run that must exit 0). 94. encode moved back after `open` (text mode) → usage refusals
(surrogate). 95. duplicate-id refusal off → json refusals. 96. duplicate check before-side only → json refusals.
97. plan-prose catch-all back to usage + two lines → usage refusals. 98. json catch-all same → json refusals.
Neighbours (verdict code mutated by me, not listed by the reviewer): check-2 line off, check-3 "not scored" line off,
check-1 "differs" off, `before()` off, "not a revert unit" off, `--check` always 0 → G4 / lane ids; json `stray` forced
empty, appends-only rc forced 0 → G6. All red.
Not observable, by construction: `re.escape(s)` in the check-5 heading regex → `s` (check_lanes guarantees `s` is
`L[0-9]+`; kept as defence in depth).

## DEVIATIONS FROM CONTRACT

- **File length**: `plan/plan-prose.py` is 760 lines (target ≤300; 640 before the skeptic round's validation, 726 before the verify round, 740 before round 3). The renderers are wave 55's, kept line for line
  so G1/G3 stay byte-identical, and the lane may not add a second module under `plan/` (§1 own-files-only; §3 lists
  exactly two files there). A split into `plan/prose_render.py` would need a §3 ownership change — see
  ORCHESTRATOR REQUESTS. `json-intended-diff.py` is 211 lines.
- **Plan key vs flag precedence** (§2 "Wave-specific values": key, then flag): when the plan has `planProse` AND
  `--prose` is given the tool refuses (exit 2) instead of silently preferring one, so two sources can never disagree
  unseen. With one source the contract's behaviour holds.
- **Documented differences from the frozen copies** (refusal paths only; no differential compares them — G3–G6 feed
  valid inputs, where both exit 0/1 with equal bytes): a JSON nested past the recursion limit
  (`'['*100000 + ']'*100000` as the plan or a diff input), a missing plan key, a list root, a probe `cmd` without a
  `.py` token — the frozen copies print a traceback and exit 1, the shared tools exit 2 with one REFUSED line. The
  frozen plan-prose has no prose data, so the prose-type and landingRules refusals have no frozen counterpart; its
  fill writes PLAN.md beside itself and has no `--out`, so the fill-target refusal has none either.
  Round 3 adds, each pinned by a test and none on a valid input the differentials feed: `--fill` on a missing /
  duplicated / unknown block — same message, frozen exit 1, shared exit 2 (G5 asserts both); a plan string with a lone
  surrogate under in-place `--fill` — frozen leaves PLAN.md 0 bytes, shared exit 2 and the file untouched; a cells
  snapshot whose `run` differs from the run of record (frozen has no such input: its run is a literal); json-intended-diff
  on an id-keyed list with a repeated id — frozen walks it through a dict (a change to the first entry is unreported),
  shared exit 2; stdout / stderr closed by the caller — frozen traceback + exit 1, shared the verdict's own code; the
  unplanned-error line is runMain()'s one line instead of the usage line + `malformed input:` (verify-round wording).
- **No Python `unittest` suite / case-name array**: both tools are CLIs with hyphenated names (not importable), so
  every test drives the CLI from the `.test.mjs` itself; there is no Python discovery to pin.

## ORCHESTRATOR REQUESTS

- `tools/titan/code-paths.txt`, append (readers of a finished plan, never built into a device run):
  ```
  :(exclude)tools/titan/plan/plan-prose.py
  :(exclude)tools/titan/plan/json-intended-diff.py
  ```
- `tools/titan/README.md`, tools table rows:
  - `plan/plan-prose.py` — renders / checks the `<!-- gen:NAME -->` blocks of a wave's PLAN.md from its expectations.json,
    plan-build report, cells snapshot and landing manifest. `--fill [--out F] | --check | --render NAME`, `--exp F | --wave NN`,
    per-wave values from the plan's `planProse` or `--prose F`. Proof: wave-55 PLAN.md IDENTICAL (CI) + differential vs the frozen copy.
  - `plan/json-intended-diff.py` — structural diff of two expectations.json, plain / `--appends-only` / `--intended F`.
    Proof: three wave-55 diff records IDENTICAL (local-history) + differential vs the three frozen copies (CI).
- `tools/titan/fixtures/README.md`, row: `plan-prose/` — wave-55 prose data, the regen allowlist, the wave-55 --check
  record, and a synthetic wave-97 plan (see its README).
- Docs that quote the tooling `# tests` count: this file adds 20 (on every machine; was 18 before the skeptic round).
- Optional (§3 ownership): allow `plan/prose_render.py` in the plan-prose row so plan-prose.py can drop under 300 lines.
- BACKLOG.md:362-379 (post-decision regeneration recipe) can name the shared CLI:
  `python3 -B tools/titan/plan/plan-prose.py --fill|--check --wave <NN> [--prose …]`.

## FOLLOW-UPS

- `gen:plan-build-report` renders `plan-build.out.txt` verbatim, and at wave-55 HEAD that file is the PLANNING-stage
  report while expectations.json is post-stage-2 (map/plan-build.json risk); `--check` cannot see a stale report. Fix
  belongs with plan-build (write the report itself and `--check` it); not changed here (byte identity).
- STRAY patterns (check 7) and the block marker text `(plan-prose.py; do not edit by hand)` stay in code; the STRAY
  list carries wave-55 probe class letters (`[M]`, `[X]`, …). Moving it to the prose data needs a regex-from-data
  review (CodeQL) — left as is.
- (Closed in round 4: every key the renderers read is declared in PLAN_KEYS / `fixtures/plan-prose/plan-keys.json`; prose-only
  keys are optional and render neutrally, required keys are refused once, all listed.) Still open: a per-wave `blocks`
  selection would let a plan opt out of whole blocks (e.g. no A/B arms at all) instead of rendering them empty.
- Check 2 keys on the literal headings `## 9.` / `## 10.` (wave 55's numbering, kept for byte identity): a PLAN.md that
  numbers its decisions section differently gets one RED 2 per decision id (verify3 M7; pinned by the "§9 heading renamed"
  variant).
- Required keys of type `any` (e.g. `planDecisions[].conflict`) accept `null` and render it as `None`, as wave 55 did.
- Fixed label texts that are wave-55 history but carry no `waveNN` token stay verbatim: `(D13)` on re-probe lines,
  `C2` on sharedStems, the `wave-54 lesson 11` header comment.
- json-intended-diff's header keeps the literal `(plan-build.py, never hand-edited)` / `(plan-build.py <sha>…)` labels.
- The M1–M17 self-check (`plan-prose.selfcheck.sh`) was not ported; the 20 mutation-proven tests above cover its
  intent for the shared copy.
- Refusals about a DEFAULTED input (cells, manifest, report beside the plan) print the resolved path (`landing manifest
  not found: /…/landing-manifest.json`): there is no typed spelling to echo; left as is (verify2 M10, second half).
- A reader that closes the pipe early (`| head -1`) still gets Python's own exit 120 at interpreter shutdown, whatever the
  verdict; catching it needs a flush-and-dup2 dance at exit that no other toolkit tool does (verify2 M6, residue).

## SKEPTIC ROUND

Findings in `skeptic.md` (2026-12-18). Each was reproduced first with the reviewer's command (all eight reproduced).
After the fixes: G1 IDENTICAL (sha256 97a81175…), G2 IDENTICAL to `wave55.check.expected.txt`, G3–G6 byte-equal (in
the suite), G7–G9 IDENTICAL by hand and in the suite; `# tests 20` in both environments; ignored-files check empty;
`git status --short tools/titan/results/wave55-plan` empty. No wave-55 byte changed.

- S1 fixed — prose data validated: unknown keys (PROSE_KEYS, `about` allowed), landingRules a list of exactly
  `{before, after, why}` strings, each side `fullmatch` of `L[0-9]+:(\*|unit)`, lane present, unit a revert or
  contingency unit of that lane; run in every mode (exit 2). Repro now: `'L2','L1'` → exit 2 "is not L<n>:<unit>",
  `landingRule` → exit 2 "unknown prose data key(s)", `L2:U9` → exit 2 "names unit U9"; control still RED 4 ×2.
  Mutations 19–24.
- S2 fixed — landing-order read-back regex `L[0-9]+` (no wave-55 byte changes: its lanes are L1–L7); an unknown short
  id is kept as typed and reported by the "not a revert unit" line; `check_lanes` refuses (exit 2) a lane id that is not
  `L<n>-<name>` or that shares its `L<n>`; the heading regex escapes `s`. Repro now: the L10 rename → HOLDS exit 0;
  `L2beta` and `L1(a-alpha-lane` → exit 2. Mutations 25–27.
- S3 fixed — reproduced (check 5 → `pass` left 15 pass). The G4 heading edit now lands before §9 and asserts RED 2 and
  RED 5; manifest drift adds a contingency mislabel (RED 6 contingency); new assertions for the specific-unit rule,
  `re.escape(pr.RUN)`, the shape validation, the no-run-of-record refusal, `--out` as typed, the em-dash arm and the
  intended-but-unchanged verdict. All nine of the reviewer's mutations now turn a test red (28–36).
- S4 fixed — `load_json` / `read_text` / `parse` refuse unreadable, non-UTF-8, non-JSON and wrong-root inputs; an
  unwritable `--out` is refused; json-intended-diff refuses a non-list `planDecisions`; both CLIs turn any remaining
  KeyError / IndexError / TypeError / AttributeError / ValueError (plan-prose also OSError) into exit 2 "malformed
  input: <type> <msg>" with the usage line. Repro now: exit 2 ×3 with REFUSED lines; missing `stage1Probe` / `abArms`
  → exit 2. (The frozen copies still crash: those are not byte-identity paths.) Mutations 37–45.
- S5 fixed — both tools reconfigure stderr to UTF-8; the driver sets `PYTHONUTF8=1` for every spawn (the frozen oracles
  need it); new test runs the shared tools under LC_ALL=C + PYTHONUTF8=0 + PYTHONCOERCECLOCALE=0. Under
  `LC_ALL=en_US.ISO8859-1`: 20/20 (was 12/18). Mutations 46, 47, 50.
- S6 fixed — `sys.dont_write_bytecode = True` before `import gate_common`; repro in a copy now finds no `.pyc`; the
  locale-and-bytecode test runs a copy without `-B` and asserts no `.pyc`. Mutation 48.
- S7 fixed — `process.on('exit', () => fs.rmSync(tmp, { recursive: true, force: true }))`; a run leaves 0
  `plan-prose-*` dirs. The 26 leftover `plan-prose-*` dirs from the builder's earlier runs (and one of this round's
  baseline run) were removed from $TMPDIR.
- S8 fixed — `--fill --out` refuses (exit 2) when `--out` resolves to the plan, the cells file, the manifest, the report
  or the `--prose` file; `--out` = PLAN.md (an in-place fill) stays allowed. Repro now: exit 2 "is one of this run's
  inputs", the plan unchanged. Mutation 49.

## VERIFY ROUND

Findings in `verify.md` (2026-12-18; N1–N4 — its "New findings" are the only items; S1–S8 were confirmed closed). Start:
owned-file digests equal to FILES, 20/20 green. Each item reproduced first with the reviewer's command (all four
reproduced; plus the class behind them: a JSON nested past the recursion limit gave a traceback + exit 1 in BOTH tools,
because the old catch was a list of exception types). After the fixes: G1 IDENTICAL (97a81175…), G2 IDENTICAL, G7–G9
IDENTICAL by hand, G3–G6 green in the suite; `# tests 20` in both environments (with local inputs: pass 20 · fail 0 ·
skipped 0; `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: pass 1 · fail 0 · skipped 19), also 20/20
under `/usr/bin/python3` 3.9.6 and under `LC_ALL=en_US.ISO8859-1`; 0 `plan-prose-*` dirs left in $TMPDIR; ignored-files
check empty; forward-use grep: 3 hits, all `#` comment lines; `git status tools/titan/results/wave5*` empty; no wave56
path. No wave-55 byte changed.

- Exit-code rule (class) — fixed: both tools now end in ONE `except Exception` (after the UsageError handler); fill()'s
  exit-1 SystemExit is a BaseException and still passes through. New pins: deep.json in both refusal tests (mutants 51, 52).
- N1 fixed — the fill-target guard uses `os.path.samefile` on an existing target. Repro now: `--out $T/EXPECTATIONS.json`
  and a hard link → exit 2 "the fill target … is one of this run's inputs", plan byte-equal. Test: hard link + symlink
  (mutants 53, 54, 55); the case-variant spelling is host-dependent (CI is case-sensitive) and is covered by the same
  samefile call, verified by hand only.
- N2 fixed — the message names `target_shown` (the positional PLAN.md or `--out`, as typed). Repro now: exit 2 "the fill
  target …/expectations.json is one of this run's inputs" (was `malformed input: KeyError '--out'`). Mutant 56.
- N3 fixed — one type table `PROSE_TYPES` (replaces PROSE_KEYS; also the unknown-key list) checks every given value and
  the derived runOfRecord, before the defaults; the separate landingRules list check it subsumes was deleted. Repro now:
  `probeNoteKeys: "teeth"` → exit 2 "prose data probeNoteKeys must be a JSON list of strings"; `openRunLabel: null`,
  `armAgainst: 7`, a list `readerChangesLabel`, `readAgainst: 7` → exit 2. Mutants 60–62.
- N4 fixed — tests added for every listed survivor: `--out` = cells / report / `--prose` file (57–59), `SHORT[x]` (a
  hand-typed `L9 U1` landing-order line is RED 4, exit 1 — 63), a landing rule naming a contingency unit is accepted and
  HOLDS (64), a rule with an extra key is refused (65), and the realpath → abspath symlink case (now samefile; 53/54).
  The reviewer's four "equivalent in exit code" survivors were not named in verify.md and are not re-hunted here
  (each still exits 2 under the catch-all).
- Note drift corrected: line counts (plan-prose.py 740, json-intended-diff.py 200), digests, CLI exit list.

## ROUND 3

Findings in `verify2.md` (2026-12-18): serious X1, X2; minor M1–M11. Start: owned-file digests equal to FILES (6715a2fb…,
3e32e50f…, 38923345…), suite 20/20, no unrestored mutation. Every item reproduced first with the reviewer's command (X1 and
X2: pass 17 · fail 0 · skipped 3 on the mutated mirror, as reported). Mutations: MUTATIONS 66–98 plus the neighbour list.

- X1 fixed — json tiny verdicts: a stray `/k` with every intended path changed → `NOT intended 1 ['/k'] · intended but
  unchanged 0 []` + `NO`, exit 1; plus appends-only edits (`/s` non-prefix, `/k` number) → NO. Reviewer's mutant and each
  half alone now red (66–68); own neighbours 69, 70.
- X2 fixed — G4 differential gains the reviewer's four rows (block deleted, block duplicated, a unit line removed, the
  landing order reversed, asserting a revertOrder RED and a landingOrder RED) and three neighbours (unknown block, no
  landing-order block, a unit listed twice — the last one found by my `< 1` mutant). All byte-equal frozen vs shared.
  Reviewer's triple and each edit alone now red (71–78).
- M1 fixed — G5 pins `--fill`'s refusals (deleted / doubled / unknown block): message, nothing written (82, 83).
- M2 fixed — one G4 variant hand-types all 14 STRAY patterns and asserts 14 RED 7 lines byte-equal with the frozen copy
  (79–81).
- M3 fixed — the planProse-object, no-lanes and cellsFile-type refusals each pinned by their own message (85–87).
- M4 fixed — runOfRecord falls back to readAgainst only when absent; `[]`, `0`, `null` → "must be a JSON string", `""` →
  "no run of record", exit 2 (88). No wave-55 byte changed (wave 55 gives a string).
- M5 fixed — `cells.run` must equal the run of record (exit 2, by prose data or by `--cells`, runless snapshot too) (89, 90).
  Same `wave54-final` on both sides for wave 55.
- M6 fixed — `import gate_common` failure → one `REFUSED — could not finish: ModuleNotFoundError …` line, exit 2; both tools
  skip a closed stream in the UTF-8 setup, which now sits inside the try. `--check >&-` and `2>&-` → 0, usage → 2, the
  json diff with `2>&-` → 0 (91–93). Residue (exit 120 on a pipe closed early) → FOLLOW-UPS.
- M7 fixed — `--fill` encodes before `open(…, 'wb')` (same bytes on POSIX: G1 / G5 IDENTICAL); the surrogate plan →
  exit 2, PLAN.md unchanged (94).
- M8 fixed — fill's three refusals are exit 2 (UsageError, wave 55's message after `REFUSED — `); frozen 1 vs shared 2 is
  a documented difference asserted in G5 (84).
- M9 fixed — an id-keyed list repeating an id is refused (exit 2) on either side; wave-55 inputs have unique ids (G6–G9
  unchanged) (95, 96).
- M10 fixed (first half) — the catch-all prints ONE line in runMain()'s wording, TITAN_DEBUG=1 adds the stack (97, 98).
  Second half (resolved paths for defaulted inputs) → FOLLOW-UPS.
- M11 fixed — FOLLOW-UPS "18" → 20; the first MUTATIONS digests are labelled as pre-skeptic; G6 says 10 differences.

Tests (`tools/titan/plan-prose.test.mjs`, 20 tests in every environment):
- local inputs: `# tests 20 · # pass 20 · # fail 0 · # skipped 0`
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 20 · # pass 1 · # fail 0 · # skipped 19`
  (no interpreter; with python3 and no git, the unmutated mirror and camp-sim both give pass 17 · skipped 3)
- campaign-like (`camp-sim.sh $CAMP <scratch> tools/titan/plan-prose.test.mjs`): `# tests 20 · # pass 17 · # fail 0 · # skipped 3`
  (the three local-history goldens skip: the mirror has no .git; no test depends on a tree's refs or runs)
- also 20/20 under `TITAN_PYTHON=/usr/bin/python3` (3.9.6) and under `LC_ALL=en_US.ISO8859-1`.
Goldens re-run by hand, `cmp`: G1 IDENTICAL (97a81175cdfe95cb…), G2 IDENTICAL, G7 exit 0 IDENTICAL, G8 exit 1 IDENTICAL,
G9 exit 1 IDENTICAL; G3–G6 byte-equal in the suite. Ignored-files check (`-- tools/titan`): no `!!` line. Forward-use grep:
3 hits, all `#` comment lines. `git status tools/titan/results/wave5*`: empty; no `wave56-*` path; no `__pycache__` /
`.pyc` / symlink under `plan/` or `fixtures/plan-prose/` (48 KB); no `runs` link at the top of W; 0 `plan-prose-*` dirs
in $TMPDIR. Line counts: plan-prose.py 760, json-intended-diff.py 211, test 614. Digests: FILES above.
Note: my one camp-sim scratch dir sits in $TMPDIR among other lanes' concurrent ones (same `tmp.*` shape, same copied
tree); I could not tell which is mine and removed none.

## ROUND 4

Findings: `cross/forward-use-chain.md` F1 (prose side) and F2; `verify3.md` X1 / X2 (as classes), S1, S2 (and the cheap
minors M1, M5, M7). Start: owned-file digests equal to FILES (25520186…, 1f9f402b…, d6e44001…), suite 20/20, no unrestored
mutation. F1 and F2 reproduced first with the reviewer's commands (`KeyError: 'recorded'`, exit 2; `AttributeError:
'NoneType' object has no attribute 'items'`, exit 2); S1 / S2 reproduced by their 13 mutants (all survived before, see below).

| id | disposition | evidence |
|---|---|---|
| F1 | fixed | `plan-prose.py` declares every key it reads in `PLAN_KEYS` / `LANDING_KEYS` / `CELLS_KEYS` (144 / 21 / 5 rows; 84 / 11 / 5 required). `conform()` runs once per input after `prose_data`: absent or `null` OPTIONAL keys get a neutral value (`not recorded`, `[]`, `{}`), REQUIRED keys missing or any key of the wrong JSON type → ONE refusal listing all, e.g. `REFUSED — the plan cannot be rendered: 5 required key(s) missing: lanes.L2-beta-lane.revertUnits.U2.revertOrder, stage1Probe.unitCoverage, beforeEveryDeviceRun, abArms, planDecisions[1].id; 1 key(s) of the wrong JSON type: probeRun.notProbed (want dict\|list, got str) (…plan-keys.json lists every key plan-prose reads)` (exit 2). Required = what plan-build already emits AND a check / structure needs; every one of the ~35 keys F1 lists is optional. The reviewer's repro now: `plan-prose --fill` exit 0, 21 blocks. Class siblings fixed in the same files: `probeRun.notProbed` as a list (plan-build's shape) renders as bullets; `seamFiles` lacking a key (`.get`, land-units writes only the seams the tables name); a geometry-probe `cmd` without a `.py` token (was StopIteration); a `revertRule` entry without a space (was IndexError); `lanes.*.contingencyUnits: null`. Table published as `fixtures/plan-prose/plan-keys.json` (generated by `plan_keys_doc()`, bytes pinned by a test). New tests "plan keys" and "forward use (round 4)" — the latter runs `cells.mjs dump → plan/plan-build.py` on the plan lane's own `fixtures/plan/synthetic` and feeds the result to plan-prose: every one of its 21 blocks renders, a skeleton fills, `--check` HOLDS. |
| F2 | fixed | `deliveryContract` (and every optional manifest key: `about`, `counts.*`, `seamFiles`, `orderConstraints`, `sharedPaths`, `units[].seams`) reads `null` / absent as none. Reviewer's repro: both fills exit 0. Vendored `synthetic/landing.tables` + `synthetic/landing-manifest.land-units.json` (land-units.sh `--emit-manifest` output, `"deliveryContract": null`, `seamFiles` = kt only): fills and HOLDS in the "forward use (round 4)" test. |
| X1 (class) / S1 | fixed | tiny-input cases: an id-keyed entry REMOVED (`- /planDecisions[id=C2]` + its `before:`, plain format, exit 0; appends-only `NO — /floor, /planDecisions[id=C2]`; `--intended {}` stray `NO`; intended → `YES`), `{"k":1}→{"k":12}` NO, `{"s":7}→{"s":"7 and more"}` NO, `"ab"→7` NO, unchanged YES, object→list one `~ /k`. All five verify3 S1 mutants red (pass 18 · fail 1, "json-intended-diff verdicts on tiny inputs"). |
| X2 (class) / S2 | fixed | seven G4 differential variants, each byte-equal frozen vs shared and each reaching its RED line: C1 row moved after §10; `## 9.` renamed (RED 2 for every one of the 43 ids, counted); `\| C1 \|` not at the line start; `### L2 · some-other-name`; `### L2 · cbb-androidish`; the heading indented; the heading only inside a gen block. All eight verify3 S2 mutants red (G4). |
| M1 | fixed | the duplicate-id refusal on the BEFORE side only is a refusal case; the after-side-only mutant is red (json usage refusals). |
| M5 | fixed | `cells` must be an object (CELLS_KEYS): a list is exit 2 `the cells snapshot cannot be rendered: … cells (want dict, got list)`, was RED lines + exit 1. |
| M7 | fixed | FOLLOW-UPS now names the literal `## 9.` / `## 10.` headings (and the variant that pins it). |
| M2, M3, M4, M6 | deferred | outside the verdict and not a few-line, byte-safe change with a test of its own value; unchanged since verify3 (FOLLOW-UPS / verify3 text). |

Line-level mutation sweep of the verdict functions (mirror under `mktemp -d`: base = the lane files + `fixtures/plan`,
`cells.mjs` & co. + `results/wave55-plan`; one `cp -cR` clone per mutant, one edited line, the full suite with
`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT`; runner kept outside the repo). Functions: plan-prose `check()`, `conform()`,
`_expand()`; json-intended-diff `walk()`, `render()`. Operators on every non-blank line: the statement → `pass`; `if` /
`elif` → `False` / `True`; `for … in` → `in []`; `!=`/`==`, `<`/`<=`, `>`/`>=`, `in`/`not in`, `and`/`or`, `not` dropped;
`[1:]`, `[:-1]`, `+ 1`, `- 1`, `re.M`, `re.S`, `\b`, `^`; the `'-'`/`'+'`/`'~'` ops, `1 if`→`0 if`, `"YES"`→`"NO"`, `[0]`/`[1]`,
`.append(`→`.count(`, `sorted(`→`list(`, each `isinstance(…, str) and` dropped, `return x`→`return None and x`
(syntax-invalid mutants discarded). First sweep: 327 mutants, 310 red, 17 survivors; second sweep after the fixes below:
325 mutants, 317 red, 8 survivors — all eight edit a docstring or a trailing comment only (equivalent). Code survivors of the
first sweep and what killed them: `_expand` `t == '[]' or isinstance(node, list)` and `conform` null rule `typ == 'any'` →
two "plan keys" cases (a list where the units object belongs, exact refusal line; `beforeEveryDeviceRun: null` listed as
missing); `return doc` → removed (conform returns nothing); `check()` first-differing-line `first <= len(old)` and
`first is not None or …` → G4 "block truncated" / "block extended"; `before()` `not pos[a] <= pos[b]` → a self-ordering
landing rule is RED; the stray line slice without `+ 1` → G4 "stray on the first line"; `walk` `isinstance(x, dict) or
isinstance(y, dict)` → object→list tiny case. verify3's 14 named mutants (S1 ×5, S2 ×8, M1), each alone on its own clone:
14/14 red. Per-mutant results are summarised here; the raw sweep transcripts were scratch.

Documented differences from the frozen wave-55 copy added this round (no differential feeds them: G3–G6 use wave-55
inputs, which carry every key with no optional `null`; G1–G9 unchanged):
- an optional plan key absent → frozen KeyError traceback, exit 1; shared renders `not recorded` / empty;
- an optional key `null` → frozen renders `None` (wave-55 plan with `expected.fixtureNet: null`: frozen `Fixture net: None.`,
  shared `Fixture net: not recorded.`) or crashes; shared = absent;
- manifest `"deliveryContract": null` → frozen `AttributeError` (exit 1); shared renders the heading with no entries;
- `probeRun.notProbed` a list, `seamFiles` without the `kt` key, a probe `cmd` without `.py`, a `revertRule` entry without a
  space → frozen traceback; shared renders;
- several required keys missing → frozen stops at the first (traceback); shared one refusal listing all (exit 2);
- a cells snapshot whose `cells` is a list → frozen judges it (RED, exit 1); shared refuses (exit 2);
- with `lanes.*.dir` absent the lane-facts line reads `**Lane dir** not recorded` (no code span).

For the next step (plan-build): `fixtures/plan-prose/plan-keys.json` is the contract. plan-prose needs plan-build to keep
emitting every `"required": true` row of `plan` (it does today: the chain test proves it on `fixtures/plan/synthetic`). To get
full prose instead of `not recorded`, plan-build should emit (or let the per-wave data supply) the optional rows, chiefly:
`lanes.<id>.dir` (also needed by `land-units.sh --check`), `scoreOfRecord`, `scoreReadout`, `geometryGate.closingCmd`
(other tools consume these — validate them there), `openingGate.{recorded,cmd,expect,onDivergence}`,
`stage1Probe.{cmd,readWith,decides}`, `probeRun.cmd`, `abRead`, `lanes.<id>.{briefs,ownership,carrierRule,stage1Decision}`,
`contingencyUnits.<u>.{trigger,onLand}`, `pictureCorrectTally` (with `paintOrderOnlyRule`), `expected`, `wireRenumbering`,
`degenerateRetirementCheck`, `ringFenced.rule`, `mustNotMoveComplement.rule`. `probeRun.notProbed` may stay a list. My
wave-97 fixture (`synthetic/expectations.json`) is hand-written in plan-build's shapes (`notProbed` a list,
`pictureCorrectTally.paintOrderOnlyRule` present); it carries `planProse`, which plan-build's data module may emit as an
extra key.

Tests (`tools/titan/plan-prose.test.mjs`, 22 top-level tests in every environment; was 20 — new: "plan keys (round 4, F1)"
and "forward use (round 4, F1 / F2)"; the `without('abArms')` case now expects the named refusal instead of the bare KeyError):
- local inputs: `# tests 22 · # pass 22 · # fail 0 · # skipped 0`
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 22 · # pass 1 · # fail 0 · # skipped 21`
- campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/plan-prose.test.mjs`): `# tests 22 · # pass 19 · # fail 0 · # skipped 3`
  (the three local-history goldens: the copy has no .git)
- also 22/22 under `TITAN_PYTHON=/usr/bin/python3` (3.9.6). Interpreter otherwise `/opt/homebrew/bin/python3.12`; stdlib only.
- Other callers: `grep -l 'plan-prose\|json-intended-diff' tools/titan/*.test.mjs` → this file only; nothing else to run.
Goldens re-run by hand, `cmp`: G1 IDENTICAL (sha256 97a81175cdfe95cb…), G2 IDENTICAL, G7 exit 0 / G8 exit 1 / G9 exit 1
IDENTICAL; G3–G6 byte-equal in the suite. Ignored check (`git status --short --ignored -- tools/titan`): no `!!` line.
`git status --short | grep -v '^?? tools/titan'`: empty; `tools/titan/results/wave5*`: untouched. Forward-use grep: 3 hits,
all `#` comment lines. No `__pycache__` / `.pyc` / symlink under `plan/` or `fixtures/plan-prose/` (84 KB). Line counts:
plan-prose.py 912 (the key table is ~150 of them; DEVIATIONS file-length entry still applies), json-intended-diff.py 211
(unchanged), test 829.

Digests after round 4 (supersede FILES):
```
2880c74a33fca83b9e931586cd8ac2b797c421e4205291985d430147fc616fe6  tools/titan/plan/plan-prose.py
1f9f402bcc4e293e6596be8bce2ecaaeedb1f119d7c19101cb1eebcbbfb85572  tools/titan/plan/json-intended-diff.py
41b264c9ee823e6483300b4eab29b0fc00937ae66be891c70881b33230ec3564  tools/titan/plan-prose.test.mjs
dfb871c2e192d5f8c3ec93aa4ab023ca4e2bfc9bd25865aca540fa3ea5cf2ae1  tools/titan/fixtures/plan-prose/README.md
feb4b7ffe6b06ab6694460023968b277cf44855b38d1f9ee9ed8d5e3a1018f27  tools/titan/fixtures/plan-prose/goldens.json
4a4c412cad06f3d04ddb950e1fd885f2baf3d1b77597f986492f52e7fab89259  tools/titan/fixtures/plan-prose/plan-keys.json
15cd6ad6b5161f33304fe1646820d838b5d42dccaa5b82ac15390a1def06a8ea  tools/titan/fixtures/plan-prose/wave55.check.expected.txt
bdb508fa23fc1dda96e4cb0035800b61fd807c54fb9189112ab4d5c5d0f61798  tools/titan/fixtures/plan-prose/wave55.prose.json
0535e42084dd92fc5953520e0a0d2e48638bbd1f3d4cfc9c4ddbec49e40ad2b3  tools/titan/fixtures/plan-prose/wave55.regen.intended.json
dc98a0e4e070dad30f2e4eaa054360d69d9a0c4b9aa9ef8660a595e59512a38c  tools/titan/fixtures/plan-prose/synthetic/PLAN.md
eb83499a36931e49ebb04f54239d233a16ccebb938d63ae185d0f3a4c3ff6e53  tools/titan/fixtures/plan-prose/synthetic/cells-wave96-final.json
a35417b74334d098df7bb8bf25e2d2b299771cb96081b85cf5358ff304f8ef9a  tools/titan/fixtures/plan-prose/synthetic/expectations.json
b4733da2abf15f7ad97069b8654e5689c96b565e24f61637bfccfbc040bf28c4  tools/titan/fixtures/plan-prose/synthetic/landing-manifest.json
572f1a56b7b5334d61d24f0e3cecea19f043f0b0b7a462ffc0200bd6456b812d  tools/titan/fixtures/plan-prose/synthetic/landing-manifest.land-units.json
9979a04ae8801e57737871c26b5f9346eb1c17b41d1baba9a94efcde9a657924  tools/titan/fixtures/plan-prose/synthetic/landing.tables
e4480a3e68fd5da1f1968d7d7733709e686b7c27a11994b288dc531c89cc9cbf  tools/titan/fixtures/plan-prose/synthetic/plan-build.out.txt
```
Keys plan-prose reads (a copy of `fixtures/plan-prose/plan-keys.json`; R required, O optional with its neutral value; `key type → blocks`):

- **plan (expectations.json)**:
  - R `readAgainst` str → header
  - R `base` str → header
  - R `interpreter` str → header
  - R `openingGate` dict → header opening
  - O `openingGate.recorded` str = "not recorded" → header
  - O `openingGate.cmd` str = "not recorded" → opening
  - O `openingGate.expect` str = "not recorded" → opening
  - R `openingGate.alsoRun` list → opening
  - O `openingGate.onDivergence` str = "not recorded" → opening
  - R `lanes.*.predictions` list → movement union L<n>-predictions tally-by-lane
  - R `lanes.*.predictions[].cell` str → movement union L<n>-predictions
  - R `lanes.*.predictions[].from` str → movement union L<n>-predictions
  - R `lanes.*.predictions[].to` str → movement union L<n>-predictions
  - R `lanes.*.predictions[].kind` str → movement union L<n>-predictions
  - R `lanes.*.predictions[].confidence` str → movement union L<n>-predictions
  - R `lanes.*.predictions[].gating` bool → union L<n>-predictions
  - R `lanes.*.geometryProbes` list → tally tally-by-lane stage1-required L<n>-geometry
  - R `lanes.*.geometryProbes[].cmd` str → tally-by-lane L<n>-geometry
  - R `lanes.*.geometryProbes[].expect` dict → tally-by-lane L<n>-geometry
  - R `lanes.*.geometryProbes[].keyCells` dict → stage1-required
  - R `lanes.*.captureCarriers` dict → union L<n>-facts
  - R `lanes.*.captureCarriers.web` list → union L<n>-facts
  - R `lanes.*.captureCarriers.ios` list → union L<n>-facts
  - R `lanes.*.captureCarriers.android` list → union L<n>-facts
  - R `lanes.*.wireCarriers` list → union L<n>-facts
  - R `lanes.*.mustNotMove` list → union L<n>-facts
  - R `lanes.*.revertUnits` dict → union landing-order L<n>-facts --check:4,6
  - R `lanes.*.revertUnits.*.revertOrder` list → L<n>-facts --check:4,6
  - R `lanes.*.revertUnits.*.commit` any → L<n>-facts
  - R `lanes.*.revertUnits.*.captures` dict → L<n>-facts
  - R `lanes.*.revertUnits.*.captures.web` list → L<n>-facts
  - R `lanes.*.revertUnits.*.captures.ios` list → L<n>-facts
  - R `lanes.*.revertUnits.*.captures.android` list → L<n>-facts
  - R `lanes.*.stage1Sections` list → stage1-required L<n>-facts
  - R `lanes.*.probeSections` list → L<n>-facts
  - O `lanes.*.stage1Decision` str = "not recorded" → stage1-required L<n>-facts
  - O `lanes.*.dir` str = "not recorded" → L<n>-facts
  - O `lanes.*.briefs` list = [] → L<n>-facts
  - O `lanes.*.ownership` dict = {} → L<n>-facts
  - O `lanes.*.ownership.owned` list = [] → L<n>-facts
  - O `lanes.*.ownership.seams` list = [] → L<n>-facts
  - O `lanes.*.ownership.readOnly` list = [] → L<n>-facts
  - O `lanes.*.carrierRule` str|dict = "not recorded" → L<n>-facts
  - O `lanes.*.contingencyUnits` dict = {} → union L<n>-facts
  - R `lanes.*.contingencyUnits.*.commit` any → L<n>-facts
  - O `lanes.*.contingencyUnits.*.trigger` str = "not recorded" → L<n>-facts
  - O `lanes.*.contingencyUnits.*.onLand` str = "not recorded" → L<n>-facts
  - R `stage1Probe` dict → stage1-required probes
  - R `stage1Probe.runId` any → probes
  - R `stage1Probe.sections` list → stage1-required probes
  - R `stage1Probe.unitCoverage` dict → probes
  - R `stage1Probe.unitCoverage.*.stage1` any → probes
  - R `stage1Probe.unitCoverage.*.stage2Only` list → probes
  - R `stage1Probe.readOut` dict → probes
  - O `stage1Probe.cmd` str = "not recorded" → probes
  - O `stage1Probe.readWith` str = "not recorded" → probes
  - O `stage1Probe.decides` list = [] → probes
  - R `probeRun` dict → probes
  - R `probeRun.runId` any → probes
  - R `probeRun.sections` list → probes
  - R `probeRun.readOut` dict → probes
  - R `probeRun.notProbed` dict|list → probes
  - R `probeRun.keysFirstReadAtTheGate` list → probes
  - O `probeRun.cmd` str = "not recorded" → probes
  - R `beforeEveryDeviceRun` str → probes
  - R `stayDegenerateEvenIfPass` list → movement degenerate
  - O `degenerateByConstruction` list = [] → movement degenerate
  - O `expected` dict = {} → movement
  - O `expected.lost` list = [] → movement
  - O `expected.unmeasuredNow` list = [] → movement
  - O `expected.newlyMeasured` list = [] → movement
  - O `expected.fixtureNet` any = "not recorded" → movement
  - O `pictureCorrectTally` dict = {} → tally tally-by-lane
  - O `pictureCorrectTally.rule` str = "not recorded" → tally
  - O `pictureCorrectTally.full` list = [] → tally tally-by-lane
  - O `pictureCorrectTally.part` list = [] → tally
  - O `pictureCorrectTally.paintOrderOnly` list = [] → tally tally-by-lane
  - O `pictureCorrectTally.withdrawn` list = [] → tally tally-by-lane
  - O `pictureCorrectTally.paintOrderOnlyRule` str = "" → tally
  - R `pictureCorrectTally.full[].cell` str → tally tally-by-lane
  - R `pictureCorrectTally.full[].keys` list → tally tally-by-lane
  - R `pictureCorrectTally.part[].cell` str → tally tally-by-lane
  - R `pictureCorrectTally.part[].keys` list → tally tally-by-lane
  - R `pictureCorrectTally.paintOrderOnly[].cell` str → tally tally-by-lane
  - R `pictureCorrectTally.paintOrderOnly[].keys` list → tally tally-by-lane
  - O `degenerateRetirement` any = "not recorded" → degenerate
  - O `degenerateRetirementCheck` dict = {} → degenerate
  - O `degenerateRetirementCheck.script` str = "not recorded" → degenerate
  - O `degenerateRetirementCheck.lineEndsWith` str = "not recorded" → degenerate
  - O `degenerateRetirementCheck.units` dict = {} → degenerate
  - O `degenerateRetirementCheck.keys` dict = {} → degenerate
  - R `ringFenced` dict → degenerate
  - R `ringFenced.test` str → degenerate
  - O `ringFenced.rule` str = "not recorded" → degenerate
  - O `recordedWall` list = [] → degenerate
  - R `unionCaptureCarriers` dict → union
  - R `unionMayMoveCaptures` dict → union
  - R `unionCaptureCarriers.web` list → union
  - R `unionCaptureCarriers.ios` list → union
  - R `unionCaptureCarriers.android` list → union
  - R `unionMayMoveCaptures.web` list → union
  - R `unionMayMoveCaptures.ios` list → union
  - R `unionMayMoveCaptures.android` list → union
  - R `unionWireCarriers` list → union
  - R `mustNotMoveComplement` dict → union
  - R `mustNotMoveComplement.count` any → union
  - O `mustNotMoveComplement.rule` str = "not recorded" → union
  - O `wireRenumbering` dict = {} → union
  - O `wireRenumbering.rule` str = "not recorded" → union
  - O `wireRenumbering.expectedShadow` any = "not recorded" → union
  - O `wireRenumbering.noShadowFrom` str = "not recorded" → union
  - O `scoreOfRecord` str = "not recorded" → record
  - R `geometryGate` dict → record
  - O `geometryGate.closingCmd` str = "not recorded" → record
  - O `geometryGate.what` str = "not recorded" → record
  - R `adjudicate` str → record
  - O `scoreReadout` str = "not recorded" → record
  - O `corpusSnapshotSource` str = "not recorded" → record
  - O `closingGateFiles` dict = {} → record
  - O `readerChanges` dict = {} → record
  - O `controlCalibrations` list = [] → record
  - O `adjudicateCalibrations` list = [] → record
  - R `controlCalibrations[].pair` any → record
  - R `controlCalibrations[].expect` any → record
  - R `controlCalibrations[].record` any → record
  - R `adjudicateCalibrations[].input` any → record
  - R `adjudicateCalibrations[].expect` any → record
  - R `adjudicateCalibrations[].record` any → record
  - O `revertRule` list = [] → revert-rule
  - R `abArms` list → ab-arms
  - R `abArms[].arm` any → ab-arms
  - R `abArms[].lane` any → ab-arms
  - R `abArms[].when` any → ab-arms
  - R `abArms[].platforms` list → ab-arms
  - R `abArms[].expect` any → ab-arms
  - O `abRead` dict = {} → ab-arms
  - O `abRead.runId` any = "not recorded" → ab-arms
  - O `abRead.runner` any = "not recorded" → ab-arms
  - O `abRead.cmd` any = "not recorded" → ab-arms
  - O `abRead.order` any = "not recorded" → ab-arms
  - R `planDecisions` list → plan-decisions --check:2
  - R `planDecisions[].id` str → plan-decisions --check:2
  - R `planDecisions[].conflict` any → plan-decisions
  - R `planDecisions[].resolution` any → plan-decisions
- **landing manifest**:
  - R `units` list → landing-order --check:6
  - R `units[].seq` number → landing-order
  - R `units[].lane` str → landing-order --check:6
  - R `units[].unit` str → landing-order --check:6
  - R `units[].kind` str → landing-order --check:6
  - R `units[].revertOrder` list → --check:6
  - O `units[].seams` list = [] → landing-order
  - R `units[].seams[].patch` str → landing-order
  - R `units[].seams[].seamFile` str → landing-order
  - O `about` str = "not recorded" → landing-order
  - O `counts` dict = {} → landing-order
  - O `counts.revertUnits` any = "not recorded" → landing-order
  - O `counts.optional` list = [] → landing-order
  - O `counts.contingency` list = [] → landing-order
  - O `seamFiles` dict = {} → landing-order
  - O `orderConstraints` list = [] → landing-order
  - R `orderConstraints[].before` any → landing-order
  - R `orderConstraints[].after` any → landing-order
  - R `orderConstraints[].why` any → landing-order
  - O `deliveryContract` dict = {} → landing-order
  - O `sharedPaths` list = [] → landing-order
- **cells snapshot**:
  - R `totals` dict → header movement
  - R `totals.web` list → header movement
  - R `totals.ios` list → header movement
  - R `totals.android` list → header movement
  - R `cells` dict → header --check:3

Orchestrator: docs that quote the tooling `# tests` count — this file now adds 22 (was 20).

STATUS: COMPLETE

## CLOSING STEP

Items: `verify4.md` V1 and V2 — three verdict-line mutants of `plan-prose --check` survived with both suites green and gave
a silent HOLDS on real wave-55 input. Start: owned-file digests equal to the ROUND-4 list (plan-prose.py 2880c74a…,
json-intended-diff.py 1f9f402b…, test 41b264c9…), no unrestored mutation.

What changed and why: the CODE was right (each mutant is a weakening of a correct line); only the tests were missing. No
change to `plan/plan-prose.py`, `plan/json-intended-diff.py` or `fixtures/plan-prose/` (digests unchanged; the wave-55
goldens G1–G9 therefore still reproduce byte for byte, and G1 / G2 / G3–G6 ran green in the suite in env 1 and 2b).
`plan-prose.test.mjs` gains a helper `oneRedLine()` and three top-level tests built from the reviewer's repros. Each edits
ONE place of the tracked wave-55 inputs in a Scratch mirror (a manifest edit is followed by a shared `--fill`, because the
landing-order block renders from the manifest, so no other check fires), then runs the shared tool and the frozen wave-55
copy (the oracle) and asserts: shared exit 1, the `RED` lines EXACTLY equal to the expected list, frozen exit 1, stdout
byte-equal. The old "citations" and "manifest drift" G4 variants could not catch these mutants because they changed the
verdict letter AND the number, replaced the whole revertOrder (`['nope']`, which differs on `[:1]` too) and added a ghost of
kind `unit`.

- "check 3 compares the SSIM of a citation, not only its verdict" (V1 / P12): `wave54-final filter-effects/backdrop-filter-basic-blur ios P 0.9526` typed as `… 0.9527` →
  `RED 3. cited cell disagrees with cells-wave54-final.json: '… P 0.9527' vs 'P 0.9526'`.
- "check 6 compares the WHOLE revertOrder" (V2a / P11): manifest L6 U1 `['U2', 'U1']` cut to `['U2']`, PLAN.md re-filled →
  `RED 6. L6 U1: revertOrder ['U2'] in landing-manifest.json vs ['U2', 'U1'] in expectations.json`.
- "check 6 refuses a manifest unit of kind contingency that the plan does not have" (V2b / C3): a copy of the L1
  contingency unit renamed `ghost-c` (seq 31) appended to the manifest, PLAN.md re-filled →
  `RED 6. landing-manifest unit L1 ghost-c is neither a revert unit nor a contingency unit of expectations.json`.

Mutants (mirror: `cp -cR` of W's `tools/titan` (no `runs`) + `tools/package.json` + a `node_modules` link inside the mirror,
under my own `mktemp -d`; one clone per mutant, one line edited by an exact-match replace that asserts the line occurs once;
full suite with `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT`, real python 3.12):

| mutant | edited line (plan-prose.py) | suite on the mutant | failing test |
|---|---|---|---|
| none (real code) | — | 25 · 22 · 0 · 3 | — |
| P12 | `elif CELLS['cells'][key] != f'{verdict} {ssim}':` → `elif CELLS['cells'][key].split()[0] != verdict:` | 25 · 21 · 1 · 3 | check 3 SSIM (shared printed `plan-prose --check: HOLDS`, exit 0) |
| P11 | `ru['revertOrder'] != u['revertOrder']` → `ru['revertOrder'][:1] != u['revertOrder'][:1]` | 25 · 21 · 1 · 3 | check 6 whole revertOrder (HOLDS, exit 0) |
| C3 | `if ru is None and cu is None:` → `… and u['kind'] != 'contingency':` | 25 · 21 · 1 · 3 | check 6 ghost contingency (HOLDS, exit 0) |

(the 3 skips in the mirror are the local-history goldens: the mirror has no `.git`.) Each mutant fails exactly its own new
test and nothing else.

Tests (`tools/titan/plan-prose.test.mjs`, 25 top-level tests in every environment; was 22):
- 1 local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`): `# tests 25 · # pass 25 · # fail 0 · # skipped 0`
- 2 CI-like (`TITAN_PYTHON=/nonexistent`): `# tests 25 · # pass 1 · # fail 0 · # skipped 24` (every Python-backed test skips: no interpreter)
- 2b CI-python (bare 3.12 venv, no PIL / numpy): `# tests 25 · # pass 25 · # fail 0 · # skipped 0`
- 3 campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/plan-prose.test.mjs`): `# tests 25 · # pass 22 · # fail 0 · # skipped 3` (the three local-history goldens: the copy has no `.git`)

Tree: `git status --short | grep -v '^?? tools/titan'` empty; `git status --short --ignored -- tools/titan | grep '^!!'`
empty; no `__pycache__` / `.pyc` / symlink under `plan/` or `fixtures/plan-prose/`; nothing written under CAMP or
`results/wave5*`. Test file 876 lines.

Digests after the closing step (only the test file changed):
```
2880c74a33fca83b9e931586cd8ac2b797c421e4205291985d430147fc616fe6  tools/titan/plan/plan-prose.py
1f9f402bcc4e293e6596be8bce2ecaaeedb1f119d7c19101cb1eebcbbfb85572  tools/titan/plan/json-intended-diff.py
c916732600e5b5e7596713c04da238baf9c44a86046b88720efbe7a52430c883  tools/titan/plan-prose.test.mjs
```

Not closed here (out of the named items, unchanged): verify4 minors m1 (`conform` accepts a JSON bool as a number), m2 (a
non-object list element ends in the catch-all one-line refusal, exit 2), m3 (note drift — partly addressed by the mutant
table above).

ORCHESTRATOR REQUESTS
- Docs / CI stamps that quote the tooling `# tests` count: `plan-prose.test.mjs` now adds 25 (was 22), +3.
- No `code-paths.txt` or fixture README change (no new fixture file).

## CLOSING STEP — no-geometry wave

Cross-lane closing step (2026-12-21): a wave whose plan declares no geometry key can now finish (`cross/forward-use-chain-2.md` N1 / N2). Full record — the design, files changed with sha256, 58 mutants (all killed), the four environment lines — in `cross/no-geometry-wave.md` (runner `cross/no-geometry-wave.mutate.py.txt`, transcripts `cross/no-geometry-wave.mutants.txt`). This lane's part:
- `plan/plan-prose.py`: `geometryGate.closingCmd` is required unless `geometryGate.notApplicable` is a non-empty string (new `unless` column; `fixtures/plan-prose/plan-keys.json` regenerated from `plan_keys_doc()`); the record block renders a plan without a closing command as "none — the geometry gate does not apply to this wave (…)". `plan-prose.test.mjs` unchanged (25 tests): the rendering is exercised by plan.test.mjs test 13; the plan-keys pin (test "plan keys (round 4, F1)") kills the "closingCmd optional again" mutant.

STATUS: COMPLETE
