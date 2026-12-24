# probe-readout — final-round verification (verify4)

Reviewer, 2026-12-20. Files at the ROUND 4 digests: CLI `9bc6eb5f…`, lib `1afeb9c7…`, test `530c4b23…`,
goldens.json `09f8315c…`, fixtures README `5e9c5e4e…` (all match the note). W never edited; scratch under one `mktemp -d`.

## Items

### cross/verdict-integrity.md S2 — a record of a run against itself — FIXED

- Relabelled record (`score-final.json` with `cur = prev`), `--wave 55 --may-move-owner L6-android-paint-order:U2`:
  exit 2, empty stdout, one stderr line `SELF: this record is score-gate.mjs wave55-open → wave55-open, a run scored against itself: …`.
- Real self record: `score-gate.mjs $CAMP/…/runs/wave55-open <same> --movers 0 --json $S/self.json` (output in scratch),
  then probe-readout → same SELF line, exit 2. Also with every `floor` in the wave-55 plan nulled (112 keys): exit 2.
- Sibling 1, letter case (`cur` upper-cased): exit 2.
- Sibling 2, a symlink alias made INSIDE scratch to a cp -cR clone of wave55-open (nothing linked into CAMP):
  score-gate writes `prev=wave55-open cur=alias55` (basenames), 0 gained / 0 lost / 4096 movers all Δ 0. With the real
  wave-55 plan the floors fire (exit 1); with the floorless plan → `PROBE: rules 1, 2, 3 and the must-not-move read hold`,
  exit 0. The record carries only basenames, so the tool cannot see this; see minor 1.
- Documented exits: the CLI header `// Exit:` block lists exactly 0 / 1 / 2 (incl. SELF) / 3 with the meanings the task
  names; test 24 parses that block and drives the CLI to each code. readout.test.mjs `DOCUMENTED_EXITS` reads the phrase
  `3 nothing fired but a listed section is missing` from the same header and is green. The USAGE string itself has no
  exit text (minor 5).

## Tests (`tools/titan/probe-readout.test.mjs`, node v22.21.0)

- env 1 (local inputs), run 1: `# tests 25 # pass 25 # fail 0 # skipped 0`; run 2: identical.
- env 2 (CI-like): `# tests 25 # pass 24 # fail 0 # skipped 1` (local-run golden: no gate runs).
- env 3 (camp-sim.sh): `# tests 25 # pass 22 # fail 0 # skipped 3` (3 local-history goldens: commits not in the copy).
- `# tests` equal in all three.

## Goldens (re-run by hand, cmp)

w55-final IDENTICAL 10381 B exit 0; w55-stage1 @55dd4cd9 IDENTICAL 14005 B exit 1; w55-regen @00201165 and @821eb727
IDENTICAL 10693 B exit 1; w55-stage2 @00201165 IDENTICAL 10154 B exit 1; w54-final differs only at lines 94, 95, 97 and
w54-stage2-restated only at 94, 106, 108, 110 (the projection's label lines, as in the note). Local-run golden and the
10-case differential run inside the test file (green in env 1).

## Hygiene

`git status --short --ignored -- tools/titan`: no `!!` line at all. `results/wave5*`: clean. Nothing outside
`?? tools/titan`. `find $CAMP/tools/titan/runs $CAMP/tools/wpt/refs -newermt <one hour ago>`: empty.

## Mutants (mirror copy, sha256-restored; mirror baseline 22 pass / 3 skipped)

KILLED [24]: SELF guard off; case-sensitive compare; prefix compare; SELF exit 1; SELF exit 0; SELF message on stdout;
SELF two stderr lines; prev/cur checkRecord off; empty prev/cur allowed; SELF only when prev ≠ base; header drops
SELF; header `3` → `4`. SURVIVED: `score.prev === score.cur.toLowerCase()` (only the cur side folded) — minor 2.

## Callers (env 2)

`plan.test.mjs readout.test.mjs`: `# tests 58 # pass 43 # fail 0 # skipped 15` (note said 50/38/12 — those lanes added
tests this round; nothing red).

## Minor (5)

1. A self record through an alias (different basename, same dir) is read; with a floorless plan it holds, exit 0. The
   record holds only basenames; readout's samefile guard covers the pipeline path. A content check (every listed cell
   Δ 0 and pass unchanged) would catch it.
2. Surviving mutant: case folding of `prev` is unpinned (no test with an upper-case prev and lower-case cur). In
   default use ORDER refuses such a record anyway unless `--base` repeats the upper-case id.
3. Two different runs with the same basename (e.g. two trees' `wave55-final`) are refused as SELF — fail-closed, exit 2,
   but the message claims "a run scored against itself".
4. Pre-existing (cross list item 7): stdout closed (`>&-`) → exit 0, nothing printed; the exit-code rule says 2.
5. The USAGE line carries no exit text; the documented exits live in the header block (which is what readout reads).
