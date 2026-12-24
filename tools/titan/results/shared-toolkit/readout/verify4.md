# Lane readout — closing verification after round 4 (2026-12-20)

Independent reviewer, final round. Every result below was re-run here: scratch under one `mktemp -d`, mutations
applied to a mirror copy (rsync of tools/titan without results/ and runs/, plus `git archive` of the wave-5x
records), nothing written, linked or renamed under CAMP. File digests on disk equal the note's FILES block
(all 13 match).

## Result in one paragraph

Every round-4 item is fixed. I re-ran each repro and two siblings of my own, and the fix holds in each case.
The three wave-55 goldens replay byte for byte as recorded. The tests are green in all three environments
(46 tests in each; environment 1 run twice). One new SERIOUS gap: in the new `probe` mode, the rule "a 0-only
reader that exits 1 did not judge" is not pinned at its two call sites. Two mirror mutants survive: V10 (the score
stop fires only on exit 2) and V16 (the ab-diff unjudged note fires only on exit 2). On V10, a crashed scorer
(exit 1) lets floors read the previous probe's score.json, and the read-out prints HOLDS, exit 0, for a failing
run. The shipped code behaves correctly (UNFINISHED, exit 2). There are three MINOR findings.

## Verdicts

| item | verdict | evidence |
|---|---|---|
| (1) verify3 A, the documented-exit table | fixed | `VERDICT_EXITS` (readout-verdict.mjs:134) matches every reader's header. score-gate "0 … 2", ab-diff 0 / 2 (main returns only 0 / 2), review-sheets "Exit 1 is never produced", cells "0 done; 2 …", gate.py `sys.exit(1 if … else 3 if … else 0)`, probe-readout "Exit: 0 … 1 … 2 … 3", adjudicate "0 … 1 … 2", control-check "0 … 1 … 2", watchlist-check "Exit 1 means ONLY". `round 4 A C`: B1 FAILS, exit 1; B2 HOLDS, exit 0. Mutants V5 (probe-readout without 3), V6 (adjudicate with 3) and V7 (sheets with 1) KILLED. Siblings: the probe rows (abDiff / score 0, floors 0 1 3, controls 0 1) are pinned in `probe (unit)`. |
| (2) verdict-integrity S1 | fixed | The world.mjs repro from cross/verdict-integrity.md: case 1 gives HOLDS 0, case 2 FAILS 1, case 3 `REFUSED — --score … is a record of synth-open → synth-final, but this read-out is of synth-open → synth-bad …`, exit 2, and `--out stale` is never created. Sibling: `--geo` given alone, stale, with fresh scoring → exit 2 REFUSED. Sibling: another base (V1) and the band record beside --score (V2), both mutants KILLED. V13 (geo checked only with --score) KILLED. |
| (3) verdict-integrity S4, readout's side | fixed | Good run named as an absolute path, with a trailing slash, and as `w/runs/./synth-final/.`: each HOLDS, exit 0, same verdict line as by id. Bad run by absolute path and by `w/runs/synth-bad/`: FAILS, exit 1. Mutants V3 (id from the typed spelling), V4 (gate.py always given the dir), V14 (final geometry given the typed cur) and V15 (adjudicate given the typed pre) all KILLED. Sibling: a symlink alias inside the runs root still diverges, failing closed (MINOR 1). |
| (4) verify3 B, the EPIPE race | fixed | The test now uses a FIFO whose reader is closed before the spawn, with no shell. I ran it 40 times at nice 19 while a mutation run loaded the host (load average 16.8): 40 / 40 green, `# pass 1` each time. Environment 1 was green twice. |
| (5) verify3 C and D | fixed | The reviewer's D mutant (`return link ? realpath : up`, my V8) and C mutant 2 (final note on a raw 2, my V17) are both KILLED, as is V6 (adjudicate exit 3 counted as a verdict). |
| readout-probe F5, the `probe` mode | fixed (with a new SERIOUS test gap, below) | The mode exists, built like open / final: pure `steps('probe')`, the same tools table, `countedExit`, and `probeVerdict` = `gateVerdict`. Ran it by hand on the S1 world with `--run` / `--sections`. A good run reaches geometry, which cannot start without python: UNFINISHED, exit 2, never HOLDS. With the geometry stand-in: HOLDS, exit 0. A path spelling gives the same verdict. The differential, forward-use, refusals, unjudged and unit tests are green in all three environments. Mutant V11 (geometry without --sections) KILLED. Surviving: V10 and V16 (SERIOUS), V9 and V12 (MINOR 3). |

## Tests

| environment | result |
|---|---|
| 1, local inputs, run 1 | `# tests 46 / # pass 46 / # fail 0 / # skipped 0` |
| 1, local inputs, run 2 | `# tests 46 / # pass 46 / # fail 0 / # skipped 0` |
| 2, CI-like | `# tests 46 / # pass 42 / # fail 0 / # skipped 4`: the three local goldens ("no gate runs on this machine") and the probe fixture ("python interpreter not runnable: /nonexistent") |
| 3, camp-sim | `# tests 46 / # pass 46 / # fail 0 / # skipped 0` |

`# tests` is equal in all three: a static list of 46 top-level `test(` calls, none nested.

Callers, environment 2: probe-readout.test.mjs and plan.test.mjs are the only other test files that name readout-lib
or readout. Result `# tests 37 / # pass 25 / # fail 0 / # skipped 12` (python and local goldens). No other test file
runs readout*.mjs.

## Goldens

I replayed `goldens-replay.r4.sh.txt` (copied into scratch; it makes its own mktemp mirrors). The output equals
`goldens.r4probe.out.txt` line for line, apart from the date line. G3 10 / 10 IDENTICAL with inputs unchanged. G4
differs at line 34 only (as recorded). G5 4 / 4, G6 6 / 6. G7 control-open.* DIFFERENT as expected
(PROJECTION(v1-keys), pinned by the test). Every replay exits 0 with 0 stderr bytes. G1 and G2 are CI tests, green
in all three environments.

## Write discipline

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'` prints nothing.
- `git status --short | grep -v '^?? tools/titan'` prints nothing.
- `git status --short -- 'tools/titan/results/wave5*'` prints nothing.
- No `runs` entry at the top of W.
- `find $CAMP/tools/titan/runs $CAMP/tools/wpt/refs -newermt '<now − 1 h>'` prints nothing (checked at the start
  and again at the end).

## Mutants (mirror, whole test file, CI shape; each restored and sha-verified)

V1 KILLED · V2 KILLED · V3 KILLED · V4 KILLED · V5 KILLED · V6 KILLED · V7 KILLED · V8 KILLED · **V9 SURVIVED** ·
**V10 SURVIVED** · V11 KILLED · **V12 SURVIVED** · V13 KILLED · V14 KILLED · V15 KILLED · **V16 SURVIVED** · V17 KILLED.

- V9: readout-run.mjs runProbe passes `ge === 2 ? 1 : countedExit('geometry', ge)` to the verdict, so a refusing
  geometry gate reads FAILS.
- V10: `if (countedExit('score', sc) !== 0)` → `if (sc === 2)`.
- V12: floors' raw exit is passed to probeVerdict.
- V16: probe's `note` fires on `rc === 2` instead of `countedExit(step, rc) === 2`.

## SERIOUS

### P1: probe mode, the "exit 1 from a 0-only reader did not judge" arm is unpinned at both call sites (V10, V16 survive)

No probe test drives the scorer or ab-diff exiting 1. The "does not finish" case uses score-gate's own refusal
(exit 2), and the ab-diff case uses exit 2. Consequence on V10, shown here on the mirror with the S1 world. Run 1:
`probe --stage 2 --run synth-final --sections css-sx --out rec` with the geometry stand-in → HOLDS 0. Run 2: the
same `--out`, `--run synth-bad`, and a score tool that exits 1. The real code prints
`PROBE READ-OUT UNFINISHED — score exit 1: …`, exit 2. The mutant prints
`PROBE READ-OUT HOLDS — stage 2 synth-bad · floors exit 0 …`, exit 0, read from run 1's score.json. V16 is the
probe-mode twin of verify3 C's second mutant, which round 4 pinned for `final` only. A re-probe re-uses its record
dir, so a stale score.json is the normal state there.

Fix: add the two cases to `probe (CI): a step that does not judge` — a score tool that exits 1, and an ab-diff
tool that exits 1, each expecting UNFINISHED / exit 2. In the same place, add a geometry tool that exits 2, which
kills V9.

## MINOR (3)

1. **Alias run.** A run named through a symlink alias inside the runs root (`runs/alias -> synth-final`) gets
   readout's canonical id `alias` (the basename of path.resolve, as score-gate records). The geometry gate's
   `run_id` takes the realpath name first and records `synth-final`. So by id the run HOLDS, while by alias it is
   refused with `--geo` (seen here: exit 2 REFUSED). Fresh, it would be UNFINISHED by GEOMETRY PAIR (inferred; gate.py
   needs PIL). This fails closed, never a false pass. The disagreement is between gate.py and score-gate.
2. **Typed basename in record names.** The probe record dir (`<gateDir>/stage<N>/<path.basename(cur)>`) and the
   opening watchlist record (`{curName}`) use the typed basename, not the canonical id. `--run runs/./synth-bad/.`
   writes into `g97/stage2/.` (seen with --print). The per-run directory the plan promises is lost, and two
   re-probes spelled this way share one dir. Unusual spelling only.
3. **Survivors V9 and V12.** V12 (floors raw) is equivalent for every exit probe-readout produces, since a signal
   still counts as refused. V9 needs deliberately special-cased code. The P1 fix kills V9.
