# adjudicate: verify round 4 (independent reviewer)

Date: 2026-12-20, about 21:47 CET. The owned-file digests match the round-4 FILES block (adjudicate.mjs d9c425e6…, adjudicate-lib.mjs 1fd2fe3e…, adjudicate.test.mjs 649c55c4…, fixtures README c615e494…, goldens.json 34d72df1…). All scratch lived under one mktemp -d (`/var/folders/…/T/tmp.vY2SKOURIj`). Nothing was linked into CAMP. The aliases in the scratch runs root point at dirs inside the scratch dir.

## Verdicts

- **S2 (adjudicate side): fixed.** I built a synthetic `prev → prev` --movers 0 record (a floorless plan, `--base prev`; also run with no movers and with a plan that has a `base` key). Each run gives exit 2 with one stderr line, `SAME RUN: … Refusing.`, and empty stdout. Before the fix the result was exit 0, "R1–R5 hold".
  - Siblings I tried: `prev → tools/titan/runs/prev/`, `/abs/runs/prev → ./prev`, `prev → prev/.`, `prev → prev/x/..`. Each gives exit 2 SAME RUN.
  - Link alias: `real-a → alias-b`, where alias-b is a symlink in a scratch runs root given as TITAN_RUNS_ROOT. Also `real-a → REAL-A` on the case-insensitive volume, and the two absolute paths with no env. Each gives exit 2 SAME RUN.
  - Real ids: `wave55-final → wave55-final` with CAMP runs gives exit 2.
  - Control: two different dirs (`real-a → real-c`) give exit 0 and adjudicate normally.
  - Not detected, as the note's FOLLOW-UPS says: a link alias whose ids resolve nowhere (no env). This is deferred acceptably, because records carry ids only.
- **S4 (adjudicate side): fixed.** A geometry record naming the run by absolute path or by `tools/titan/runs/synth-final` (and the base as `tools/titan/runs/synth-open/`) now adjudicates: exit 0, 16 lines.
  - A truly different run is still refused, each with exit 2 and the unchanged GEOMETRY PAIR line: `/…/runs/synth-bad`, base `other-open`, `/abs/synth-final/sections`, `synth-final/..`, `""`, `/`, base `/abs/runs/synth-open/x`, `SYNTH-FINAL`, `"synth-final "`, `null`, and a record with no `run` key.
  - geometry/gate.py now writes `RUN_ID` / `BASE_ID` (the canonical id) in its JSON (gate.py:293).
  - Remaining limit, deferred in the note: two different run dirs with the same basename cannot be told apart, because records hold ids only.

## Tests (adjudicate.test.mjs)

- env 1, run 1: `# tests 18 # pass 18 # fail 0 # skipped 0`
- env 1, run 2: `# tests 18 # pass 18 # fail 0 # skipped 0` (no change between the two runs)
- env 2: `# tests 18 # pass 18 # fail 0 # skipped 0`
- env 3 (camp-sim.sh): `# tests 18 # pass 18 # fail 0 # skipped 0`

The `# tests` count is 18 in all three environments.

## Goldens

- G1 (wave 55) was run in env 1 and env 2 with cwd = mktemp and absolute paths. It was also run as the note writes it (cwd = W, `--wave 55`). Every run: exit 0, empty stderr, cmp IDENTICAL against `final/adjudicate-final.txt`, sha256 44c6a944dcf622e7….
- G2 (wave 54) was run the same ways: exit 0, empty stderr, cmp IDENTICAL against `wave54-gate/adjudicate-final.txt`, sha256 f1ffbdfdf426a0f0….
- G3 (differential, 14 cases plus the `documented` block) runs inside test 3, which is green in all three environments.

## Hygiene

- `git status --short --ignored -- tools/titan`: no `!!` lines.
- `git status --short | grep -v '^?? tools/titan'`: empty.
- No changes under `tools/titan/results/wave5*`.
- `git diff --stat HEAD`: empty.
- `find CAMP/tools/titan/runs CAMP/tools/wpt/refs -newermt <1h ago>`: empty.
- Forward-use grep: 8 hits, all on comment lines.

## Mutants (on a cp -cR mirror, env 2; restore digests 1fd2fe3e… / d9c425e6… checked)

15 mutants, 14 killed:

| mutant | result | failing tests |
|---|---|---|
| SAME RUN guard removed | killed | 3, 10, 12 |
| runId returns the raw value | killed | 3, 10, 11 |
| GEOMETRY PAIR base check dropped | killed | 10 |
| GEOMETRY PAIR run compared raw | killed | 3, 10 |
| sameRunDir disabled | killed | 12 |
| sameRunDir `dev && ino` becomes `dev \|\| ino` | killed | 12 |
| chooseBase compared raw | killed | 11 |
| ORDER compared raw | killed | 10 |
| runId takes the first segment | killed | 3, 10, 11 |
| runId does no `..` folding | killed | 10 |
| runId accepts `..` | killed | 10 |
| runId keeps `.` | killed | 10 |
| CLI alias check skipped | killed | 12 |
| runId stringifies a non-string | killed | 10 |
| sameRunDir compares ino only (dev dropped) | **survived** | none |

The survivor is minor: it is the best-effort CLI alias check, not the core verdict. Putting two dirs with the same inode on different devices is not practical to test.

## Callers (env 2)

- corpus-snapshot.test.mjs: 22 tests, 22 pass.
- geometry.test.mjs: 106 tests, 2 pass, 104 skipped (Python).
- plan.test.mjs: 12 tests, 1 pass, 11 skipped.
- readout.test.mjs: 46 tests, 42 pass, 4 skipped.

All have 0 failures. I also ran readout.test.mjs in env 1: 46 tests, 46 pass.

## MINOR (4)

1. **The CLI's link-alias check runs before ORDER, so the refusal line depends on the environment.** The note says the SAME RUN check "sits AFTER ORDER, so every record the frozen copy refused with ORDER keeps its ORDER line". That is true for the library, but `sameRunDir` in adjudicate.mjs:91 runs first. Example: the record `wave55-final → wave55-final` with `--base wave55-open`.
   - With CAMP runs reachable (TITAN_RUNS_ROOT set), it prints SAME RUN.
   - Without them, it prints ORDER.
   Both exit 2, so the verdict is the same; only the wording and the note claim are affected.
2. **The survivor above:** the `sa.dev === sb.dev` half of sameRunDir is not pinned by any test.
3. **Note drift on the forward-use line number.** The FILES block cites `adjudicate-lib.mjs:29,42`; the actual line is 44, which the ROUND 4 paragraph already cites correctly.
4. **Note drift on the test-file length.** TESTS says "The test file is 406 lines"; it is 475 lines, which the FILES block already says.
