# cells-snapshot — verify round 4 (final), independent reviewer, 2026-12-20

Scratch: one private `mktemp -d` (`/var/folders/34/.../T/tmp.McOXo8Jy9B`); W never written except this file;
CAMP only read. Owned-file digests match the ROUND 4 digest block of `_note.md` exactly (cells.mjs a04a357a…,
cell-rows.mjs 1c20184b…, cells.test.mjs 114ac62a…, corpus-snapshot.mjs e0c150ca…, corpus-snapshot.test.mjs
d3f3e932…, fixtures/corpus-snapshot/{README.md 8aa1000e…, goldens.json 5d97bdbd…, wave54.args.json 2afe125a…,
wave55.args.json 52a4d414…}).

## 1. Items

### F3 (forward-use-chain.md) — FIXED
Reviewer repro re-run verbatim (tracked wave-55 score / note / args, `--args-root $T`):

| review in `$T/.../wave55-gate/final/cell-review.json` | result |
|---|---|
| `{"gained":{}}` (the repro) | `CELL REVIEW NOT FOR THIS RUN … reviews undefined → undefined`, exit 2, nothing written |
| `{"run":"wave55-final","against":"wave55-open","gained":{}}` | `UNREVIEWED GAINS … no \`gained\` entry for 2 of the 2 gained cells … "filter-effects/backdrop-filter-nested-border-radius-clip-3.html android", "selectors/dir-style-02a.html android"`, exit 2, nothing written |
| right pair, one unrelated key | `UNREVIEWED GAINS` 2 of 2, exit 2 |
| the real wave-55 review (copy) | written, exit 0, gained 2 degenerateGains 0 |
| real review minus one entry | `UNREVIEWED GAINS` 1 of 2 (the missing cell listed), exit 2 |
| both cells in the RECORD spelling `<sec>/css/<sec>/… android` | written, exit 0 (both spellings accepted) |
| `against` = `wave54-final` | `CELL REVIEW NOT FOR THIS RUN`, exit 2 |
| sibling: keys with `Android` (case) | `UNREVIEWED GAINS` 2 of 2, exit 2 (no case folding) |
| sibling: keys with a trailing space | `UNREVIEWED GAINS` 2 of 2, exit 2 (no loose match) |

Real reviews: wave 54 `run/against` = wave54-final / wave54-open, 30 entries; wave 55 = wave55-final /
wave55-open, 2 entries; both goldens reproduce with the new guard on, so no waiver key was needed (none added —
correct per the item). The review-file format is documented in ROUND 4 and FOLLOW-UPS names the missing writer.

### F4 (forward-use-chain.md) — FIXED
Args without `reproduceAdjudicate` (wave-55 args, keys removed): reproduce ends
`adjudicate with node tools/titan/adjudicate.mjs <score.json> --exp tools/titan/results/wave55-plan/expectations.json --geometry tools/titan/results/wave55-gate/geometry-final.json`.
That shape is accepted by the shared adjudicate's usage (`<score.json> (--exp …) [--geometry …]`). The two golden
args files carry `reproduceAdjudicate` with the old per-wave string plus a `_reproduceAdjudicate` reason; both
goldens IDENTICAL.

### S2 (verdict-integrity.md) — FIXED
Args run = base with a matching self record (score prev = cur, empty gains, matching review): `REFUSED — … "run"
and "base" name the same run`, exit 2, nothing written. Siblings: `WAVE55-final` vs `wave55-final` → refused
(case folded). `wave55-final/` vs `wave55-final` and `./wave55-final` vs `wave55-final` → exit 2, but only
incidentally (`NO INSTALLED BUILD`: no build-hashes block carries that label) — see minor m3. Control:
wave55-final vs wave55-open → written, exit 0.

## 2. Tests (lane files: cells.test.mjs + corpus-snapshot.test.mjs)

- env 1 (local inputs), run 1: `# tests 42 # pass 42 # fail 0 # skipped 0`; run 2: identical.
- env 2 (CI-like): `# tests 42 # pass 39 # fail 0 # skipped 3` (cells tests 12–14, local-run goldens: no gate runs).
- env 3 (camp-sim.sh, both files): `# tests 42 # pass 42 # fail 0 # skipped 0`.
`# tests` equal (42 = 20 + 22) in all three.

## 3. Goldens
`bash goldens.sh.txt` re-run (cwd = W) → output differs from the committed `goldens.txt` only in the timestamp
line. cmp IDENTICAL: corpus-v6-21, corpus-v6-20, prediction-cells.txt (222 lines), cells-wave54-final.json,
wave-56 TSV (sha256 6d364e19…73af, 333943 bytes) and summary (CAMP original and vendored copy). D3a / D3b
refusals unchanged, 0 written; slow-pipe block unchanged.

## 4. Hygiene
`git status --short --ignored -- tools/titan`: no `!!`. `git status --short | grep -v '^?? tools/titan'`: empty.
`tools/titan/results/wave5*`: no change; `git diff --stat HEAD`: empty. No symlink under tools/titan in W.
`find $CAMP/tools/titan/runs $CAMP/tools/wpt/refs -newermt <now-1h>`: empty. Forward-use grep and the
`runs/wave<N>-` spelling guard: clean.

## 5. Mutations (cp -cR mirror of tools/titan, env 2, both test files; my own set, distinct from the builder's M1–M15)

| # | mutant | result |
|---|---|---|
| V1 | review pair check compares `against` only | FAILED (test 40) |
| V2 | uncovered check tolerates one missing cell (`> 1`) | FAILED (39) |
| V3 | run == base never fires (`toLowerCase` vs `toUpperCase`) | FAILED (41) |
| V4 | matchReviewKeys ids by spelling (dup undetected, record spelling uncovered) | FAILED (8 tests) |
| V5 | uncovered filter inverted to always empty | FAILED (20, 38, 39) |
| V6 | default reproduce drops `--geometry` | FAILED (30, 42) |
| V7 | optional key: type check dropped | FAILED (42) |
| V8 | duplicate branch never taken | FAILED (20, 39) |
| V9 | uncovered refused only when the review map is empty | FAILED (39) |
| V10 | review `run` compared case-folded | SURVIVED — loosening only, consistent with the tool's own case-folded run==base; not the core verdict (minor m1) |

Mirror digests after the run equal W's (restored).

## 6. Callers (env 2)
cell-census 25 (23 pass, 2 skip), plan-prose 22 (1 / 21 skip), plan 12 (1 / 11 skip), readout 46 (42 / 4 skip),
wave-workflow 19 (18 / 1 skip): 0 fail. (plan / readout counts are higher than the lane note quotes — those
lanes grew; not this lane's concern.)

## 7. Findings

SERIOUS: none.

MINOR (4):
- m1. Mutant V10 survives: nothing pins that the review's `run` / `against` compare is case-exact.
- m2. Note drift: the FILES digests, the CLI exit-code list (no `CELL REVIEW NOT FOR THIS RUN`, `UNREVIEWED GAINS`
  or run == base) and the TESTS header (36 tests; now 42) predate ROUND 4. The ROUND 4 section itself is accurate.
- m3. The run == base guard compares spellings only: an alias id (`x/`, `./x`, a symlinked run name) is not refused
  at the args; today only the build-hashes label check stops it. No real wave writes such ids.
- m4. corpus-snapshot.test.mjs is 455 lines and cells.test.mjs 381; DEVIATIONS 6 still says ~360.
