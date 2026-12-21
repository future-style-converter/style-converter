# verify4 — control-check, final round (independent reviewer, 2026-12-20)

Files checked (sha256 equal to the FILES table of `_note.md`): CLI `55889e25…`, engine `e0d3bb22…`,
test `7a003638…`, fixtures unchanged. All scratch under one `mktemp -d`. Every run dir used outside
environment 1 was a `cp -cR` clone of CAMP's runs into that scratch dir. No symlink points into CAMP. Both proof
scripts beside the note were run from copies with `TITAN_RUNS_ROOT=<scratch clones>`, so the
`runs` link inside their mirror pointed at scratch, not CAMP.

## Item: verdict-integrity S2 (a run compared with itself passes): FIXED

Repro re-run on CAMP's runs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs`). Each of these exits 2 with one stderr
line, nothing on stdout and no `--json` file:
`wave55-final wave55-final --wave 55`, the same with `--sections CSS2` and with `--lane L1`, `… --no-plan`,
`wave55-final $R/wave55-final/`, `wave55-final WAVE55-FINAL`, `Wave55-Final wave55-final`, `$R/wave55-final $R/./wave55-final`,
`$R/wave55-final $R/../runs/wave55-final`. The line reads:
`REFUSED — <pre> and <post> are the same run dir: a control of a run against itself compares every capture with itself and holds; compare two different runs (exit 2)`.

My own siblings, on scratch clones:
- A symlink alias in the scratch runs root (`fin` and `finalias`, with `--no-plan` and with `--wave 55`): refused. Upper-case `FIN` and `fin`: refused.
- A post run whose whole `sections/` is a symlink to the pre run's: refused before any row. The line names all 120 `<sec>/<dir>` pairs.
- A post run (a copy of `wave55-final`) whose `css-color/` section is linked to the pre run's: refused. With `--sections CSS2` it holds correctly, because css-color is not compared.
- Only `css-color/per-test-ir` linked: refused (`css-color/per-test-ir of open and irl are the same directory …`).
- A different directory with identical bytes (a `cp -cR` clone) is two runs, and the tool judges it normally (correct).
- A single capture or IR file hard-linked or symlinked from the other run: still read as `identical`. This is the documented FOLLOW-UP and is deferred acceptably. No run of record has such a link.

The frozen copies' behaviour (they hold on this input) is listed in DEVIATIONS "Round 4". The only test that feeds
`pre pre` to a frozen copy is test 6 line 250, and it does so deliberately, as the record of that difference.
No differential test feeds the same directory twice (`grep -n 'pre, pre' control-check.test.mjs` finds lines 216 and 250 only).

## Tests (lane file `tools/titan/control-check.test.mjs`)

- env 1 run 1: `# tests 21 # pass 21 # fail 0 # skipped 0`
- env 1 run 2: `# tests 21 # pass 21 # fail 0 # skipped 0` (the two runs agree)
- env 2 (CI-like): `# tests 21 # pass 18 # fail 0 # skipped 3`. Tests 16–18 skip because there are no gate runs (stated reason).
- env 3 (camp-sim): `# tests 21 # pass 21 # fail 0 # skipped 0`

`# tests` is 21 in all three environments.

## Goldens

`proof-goldens.sh.txt` and `proof-differential-wave56.sh.txt` were re-run on scratch clones of wave54-final,
wave55-open and wave55-final. G1 txt (14067 B) and json (32657 B) are IDENTICAL by `cmp` to
`wave55-gate/final/control-final-union.*`. C1 and C2 are EQUAL. O is IDENTICAL for txt and json (after the v1-keys
projection). R3 is IDENTICAL. D56r is IDENTICAL for both pairs (9306 / 12088 B and 18112 / 37717 B). Once the
`#` header lines are dropped, both transcripts are byte-equal to `goldens.out.txt` and `differential-wave56.out.txt` (diff empty).

## Hygiene

- `git status --short --ignored -- tools/titan`: no `!!` lines at all.
- `git status --short | grep -v '^?? tools/titan'`: empty.
- Nothing has changed under `results/wave5*`.
- `find $CAMP/tools/titan/runs $CAMP/tools/wpt/refs -newermt <now-1h>`: empty.
- No wave literal on a tool code line.

## Mutations (11, on a mirror of tools/titan under mktemp -d, env 2; every file restored and checked with cmp)

| # | mutant | result |
|---|---|---|
| M1 | run-level check removed | caught (test 6) |
| M2 | CLI samePath compares path text | caught (6) |
| M3 | CLI samePath compares `fs.realpathSync` | caught (6) |
| M4 | section-directory check removed | caught (6) |
| M5 | section-directory check skips `per-test-ir` | **SURVIVED** |
| M6 | `--no-plan` banner printed before the same-run refusal | caught (6) |
| M7 | library fallback compares raw strings | caught (6) |
| M8 | same-run refusal exits 1 | caught (6) |
| M9 | section check looks at the first section only | caught (6) |
| M10 | CLI samePath drops `dev` (inode only) | survived (minor: on one volume this is equivalent; a cross-volume inode collision cannot be built here) |
| M11 | section check needs the pre side only to exist | caught (12) |

M5 is SERIOUS by the round's rule (a surviving mutant of a safety refusal). The round added a refusal for a linked
`sections/<sec>/per-test-ir` and claims it in the note ("a `sections/<sec>/<capture dir | per-test-ir>` … refuses"),
but test 6 links only `css-q/screenshots`. Demonstration on scratch clones: with `irl2` a copy of the open run
whose `css-color/per-test-ir` is linked to the open run's,
`node tools/titan/control-check.mjs open irl2 --no-plan --sections css-color --runs-root <scratch>/runs`
gives exit 2 with the refusal on the real tool. The M5 mutant prints `CONTROL HOLDS`: the IR documents are
compared with themselves and the result is a silent pass. Realism is low (no wave links per-test-ir), but nothing
pins the branch.

## Callers (env 2)

`plan.test.mjs` and `readout.test.mjs`: `# tests 58 # pass 43 # fail 0 # skipped 15`. Nothing is broken. The count
differs from the note's 45 because those lanes' own files changed since; this is not a control-check matter.

## Minor (4)

1. M10 survives: `dev` is not pinned. It is equivalent on a single volume.
2. Wording: the section-level refusal says "a control of captures against themselves" when the linked
   directory is `per-test-ir` (IR documents). With a whole `sections/` linked, the one line lists all 120 pairs.
3. Note drift: the TESTS section still lists 20 tests with the pre-round-4 numbering and `# tests 20` lines.
   FILES and ROUND 4 say 21, and the new same-run test is test 6. DEVIATIONS cites "test 13 'no-plan identity'",
   and ROUND 4 says that C1/C2/O/R3/D56r are checked "by tests 16–19". Under the current numbering the local
   goldens are tests 16–18.
4. The finest grain (a single linked capture or IR file) is still read as `identical`. This is documented as a
   FOLLOW-UP, and there is no instance in the runs of record.
