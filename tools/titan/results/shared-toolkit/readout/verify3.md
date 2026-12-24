# Lane readout — closing verification after round 3 (2026-12-18)

Independent re-run of `verify.md` (N1–N7) against the files whose digests
`_note.md` FILES lists (readout.mjs 25f5527d…, readout-lib.mjs 4ebd1c1b…,
readout.test.mjs 135b3695…, the five fixture files — equal on disk before and
after my work). I edited no lane file and no tracked file; I wrote this file
and scratch under `mktemp -d` only. Mutants and stub tools were applied to
mirror copies (the "Mutation runner" block of skeptic.md) and each mirror was
compared equal to the worktree afterwards. Host: macOS, node v22.21.0.

"SETUP" below = the setup block of skeptic.md (W, CAMP, RO, WD, A; the
synthetic wave-97 world). Run every block with `bash` (the repros rely on
word splitting of `$RO` / `$A`).

## Result in one paragraph

All seven round-3 items are fixed as written: each repro now gives the
expected result, and the sibling cases I added hold. The three environments
are green with the same count (35). Every GOLDENS row reproduces. Write
discipline is clean. But the ONE rule round 3 introduced (`countedExit`:
"every reader but score-gate and the geometry gate has verdicts 0 / 1, any
other exit did not judge") is wrong for one shipped reader on a plausible
input: **probe-readout's documented exit 3** ("nothing fired, a prediction
row is unmeasured") is now counted as "did not judge", so a closing read-out
that FAILS (or HOLDS) is reported UNFINISHED, exit 2 (finding A). Three more
serious-by-rule items: one load-dependent test (B) and two surviving mutants,
one of the core verdict (C) and one of the N2 safety refusal (D).

## Verdicts on the round-3 items

| id | verdict | what I ran and saw |
|---|---|---|
| N1 (item 1, MAJOR) | fixed | The repro, with an older `g97/score-open.json` in place: both score lines `exit 1 (did not finish: counted as 2)`, last line `OPENING READ-OUT UNFINISHED — worst step exit 2 (did not judge: score (movers 0.005), score (movers 0))`, exit 2; the older record keeps its sha (4e344673… = 4e344673…). Siblings: the CURRENT run's manifest cut short (open) → exit 2, watchlist-check named too; `--no-plan` with the previous manifest a directory → exit 2. Class, with a stub tool in a mirror (`zz-stub.mjs`, 13 steps × exits 1 / 2 / 3 / 7 / SIGKILL / throw / rejected promise, 91 runs): every score step of both kinds and the geometry step end UNFINISHED, exit 2, for every non-verdict exit; no step ever leaves exit 0 on exit 2 / 3 / 7 / a signal. What the class still lets through is exit 1 from a reader that has no exit-1 verdict (minor 1) and the opposite error for probe-readout's exit 3 (finding A). |
| N2 (item 2) | fixed | The repro: exit 2, `output: outlink is inside the run dir …/synth-final`, 0 files in the run, cwd byte-identical. Thirteen siblings, all exit 2 with the tree unchanged: `--out link/sub/deeper`, a link to a link, `gateDir` a link to the run, `gateDir` a link into the probe run, a link into the base run, open with a link into the previous run, a dangling link, `dangling/sub`, a symlink loop, a record path that is a link to the run's manifest (manifest sha unchanged), a record path that is a dangling link, a runs root reached through a link (real path and link path). A link to a plain directory outside any run still works (exit 0, 15 records). Unpinned branch: finding D. Hard link: minor 5. |
| N3 (item 3) | fixed | The repro: `1 cells → 1 sheet(s) in reread/sheets-gained`, exit 0; 12 new files, all under `reread/`; the band record and the score record keep their sha. Siblings: `--score` absolute and elsewhere → sheets drawn, nothing written beside it; `--out` = the directory holding `--score` → band record unchanged (it stays an input); no band record beside `--score` → `no o2/score-final.movers0005.json (a calibration run)` (the frozen line, visible); the band record hard-linked to an output path → exit 2 `is the input k/score-final.movers0005.json`. |
| N4 | fixed | The repro: `adjudicate exit 0`, HOLDS, exit 0; `score-final.movers0.txt` reads `prev=synth-open`. Sibling: an alias of ANOTHER run as `final.pre` is still refused (exit 2, 0 files). |
| N5 | fixed | The four tools of the repro: exit 2 `is not a file` / `is not a node script`, 0 files each. Also `geometry/gate.py` run by node and `adjudicate.mjs` run by python: exit 2. Two spellings remain (minors 3, 4). |
| N6 (the unpinned branches) | fixed | The six mutants of verify.md N6 on the mirror, whole test file, CI shape: each `# tests 35 / fail 1` (five in `round 3 N2 N5 N6`, the control grep in `skeptic (unit)`). |
| N7 (item 4) | fixed | The repro: record and stdout carry the REFUSED line, verdict `FINAL READ-OUT UNFINISHED — … · did not judge: census`, exit 2; with `TITAN_DEBUG=1` 9 stderr lines, 8 of them stack lines (the line's promise now holds). Sibling: a failing union control (exit 1) together with a refusing census → UNFINISHED, exit 2, `union control exit 1` still on the line (minor 9). |

## Tests (three environments)

- local inputs: `# tests 35` / `# pass 35` / `# fail 0` / `# skipped 0`
- CI-like: `# tests 35` / `# pass 32` / `# fail 0` / `# skipped 3` (the three local goldens, "no gate runs on this machine")
- campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/readout.test.mjs`): `# tests 35` / `# pass 35` / `# fail 0` / `# skipped 0`
- `# tests` equal: yes (35 = 35 = 35). My runs left no `readout-test-*` directory.

## GOLDENS re-run (cwd = a mirror, `cmp` per file, with a negative control that makes `cmp` say DIFFERENT)

- G1, G2: the two CI tests pass in all three environments.
- G3: all 10 records IDENTICAL (1842, 19177, 10381, 14067, 32657, 243, 53, 1537, 338, 22870 bytes); the three copied inputs unchanged; 4 PNGs, as committed; exit 0, 0 stderr bytes.
- G4: stdout 45 lines, differs from the record in line 34 only.
- G5: all 4 IDENTICAL (887501, 514789, 17092, 122906 bytes).
- G6: all 6 IDENTICAL. G7: `control-open.txt` / `.json` differ and are byte-equal after the v1-keys projection, redone independently (sed on the three `total` lines; the JSON re-projected in Python, key order included, `indent=1`).
- No false IDENTICAL row.

## Write discipline

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'` → empty.
- `GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'` → empty; no tracked file modified (`git status --short | grep -v '^??'` → empty).
- `GIT_OPTIONAL_LOCKS=0 git status --short | grep -v '^?? tools/titan'` → empty; no `runs`, `tools/titan/runs`, `tools/wpt` or `wave56-*` path, no symlink at the top of W or under `tools/titan` (depth 2), none under `fixtures/readout`.
- No file under the three campaign runs is newer than my start.
- Forward-use grep: 4 hits, comment lines of readout-lib.mjs. No code line of the test spells `runs/wave<digits>-`.

## SERIOUS

### A — a wrong closing verdict on a plausible input: probe-readout's exit 3 is counted as "did not judge" (introduced by round 3)

`probe-readout.mjs` has four exits (its header): 0, 1 (a rule fired), 2 (refused), and **3 = "nothing fired but a listed section is missing or a prediction row went unmeasured"**. Exit 3 is that reader's own outcome: it read the record and printed its summary. `VERDICT_EXITS` has no entry for `probeReadout`, so the default `[0, 1]` applies and exit 3 becomes "did not judge" → UNFINISHED, exit 2. The note's "every other reader: 0 / 1" and deviation 9d's "no reader has one" are both wrong for this reader. The frozen read-out (final55-analysis.sh line 61) takes the verdict from R6, adjudicate and control only.

```bash
# SETUP first
X=$(mktemp -d); cd $X; cp -R $WD/runs runs
jq 'del(.wpt.results["css/css-sx/t1.html"].browserRef.diffs["ios-ref"])' runs/synth-final/sections/css-sx/manifest.json > m.json && mv m.json runs/synth-final/sections/css-sx/manifest.json   # the predicted cell is unmeasured in the final run
$RO final --data $WD/readout97.json --exp $WD/plan97/expectations.json --runs-root $X/runs --tree-root $WD/tree --geo $WD/geo97.json | grep -E '^adjudicate exit|^FAIL|^rc=3|^PROBE|^FINAL'; echo "exit ${PIPESTATUS[0]}"
```

Observed (B1): `adjudicate exit 1`, `FAIL R2  unmeasured-now 1 (unexpected 1)`, `rc=3`, `PROBE: no rule fired, but the read is INCOMPLETE`, `FINAL READ-OUT UNFINISHED — … adjudicate exit 1 · union control exit 0 · did not judge: probe-readout exit 3`, exit 2. Expected: FAILS, exit 1 (the gate failed on R2; probe-readout judged). With the same cell listed in the plan's `expected.unmeasuredNow` (B2): `ADJUDICATION: R1–R5 hold`, adjudicate 0, control 0, `rc=3` → UNFINISHED, exit 2; expected HOLDS, exit 0. When the unmeasured cell is NOT a prediction row (t0 web) the same read-out says FAILS, exit 1 — so the exit depends on which cell went unmeasured. Unmeasured cells are routine (adjudicate R2 and the plan's `expected.unmeasuredNow` exist for them).

No test pins either behaviour: on a mirror with `probeReadout: [0, 1, 3]` added to the table the suite is `# tests 35 / pass 32 / fail 0 / skipped 3` (CI shape), B1 gives FAILS exit 1 and B2 HOLDS exit 0.

### B — a load-dependent test: "a reader that closes stdout early (| true) …" (a round-1 test, found now)

The test runs `node readout.mjs final … --print | true` and asserts `rc=2` + one EPIPE line. Whether node meets a closed pipe is a race with bash closing the read end; when node writes first, the write succeeds and the exit is 0 (correct behaviour, failing test). It failed once in a whole-file run during my mutation session (the mutant was unrelated; three re-runs of the same mutant did not fail it). The test's own pipeline, measured:

```bash
# SETUP first; 12 spinners of normal priority that stop by themselves, the pipeline at nice 19, 70 s
cd $(mktemp -d); for i in $(seq 1 12); do perl -e 'alarm 75; 1 while 1' 2>/dev/null & done
n=0; z=0; end=$(( $(date +%s) + 70 ))
while [ $(date +%s) -lt $end ]; do
  nice -n 19 bash -c 'node "$@" 2> e.txt | true; echo "${PIPESTATUS[0]}" > rc.txt' _ $W/tools/titan/readout.mjs final $A --print
  n=$((n+1)); [ "$(cat rc.txt)" = 0 ] && z=$((z+1))
done; echo "rc=0 in $z of $n"; wait
```

niced under load: rc=2 427, **rc=0 3** of 430. Normal priority under 20 spinners: 0 of 1130. Idle: 0 of 180. CONTRACT §1 asks for heavy steps under `nice -n 19`, which is the losing case. A deterministic form: spawn the CLI from node and destroy the child's stdout stream in the same tick.

### C — a surviving mutant of the core verdict: the "any other exit counts as 2" arm is not pinned where it is applied

Mirror, whole file, `# tests 35 / fail 0` in the CI shape AND with local inputs:

- readout.mjs `finalVerdict(r6, countedExit('adjudicate', adj), countedExit('control', ctl), unjudged)` → `finalVerdict(r6, adj, ctl, unjudged)` (deviation 9d undone). With it, an adjudicate or control exit 3 reads `FINAL READ-OUT FAILS`, exit 1 (stub in the mirror); the real code says UNFINISHED, exit 2.
- readout.mjs `if (countedExit(step, rc) === 2) unjudged.push(` → `if (rc === 2) unjudged.push(`. With it a prediction lookup exit 7 reads HOLDS, exit 0.

The unit test pins `countedExit` itself; no test drives a step that exits anything but 0 / 1 / 2 / no-start, which is also why finding A went unseen. Today's behaviour for adjudicate and control is right.

### D — a surviving mutant of the N2 safety refusal: an existing directory BELOW a link into a run

Mirror, `# tests 35 / fail 0` in both shapes: readout.mjs `if (fs.existsSync(up)) return fs.realpathSync(up);` → `return link ? fs.realpathSync(up) : up;`. The tests pin an out dir that IS the link and one below a dangling link; not `--out outlink/deep` where `deep` exists inside the run. On the real files that case is refused (exit 2, 0 files); on the mutant it exits 0 with 15 files inside the run.

```bash
X=$(mktemp -d); cd $X; cp -R $WD/runs runs; mkdir -p runs/synth-final/rec/deep; ln -s runs/synth-final/rec outlink
$RO final --data $WD/readout97.json --exp $WD/plan97/expectations.json --runs-root $X/runs --tree-root $WD/tree --geo $WD/geo97.json --out outlink/deep; echo "exit $?"; ls runs/synth-final/rec/deep | wc -l
```

## MINOR (9)

1. **Exit 1 from a reader that has no exit-1 verdict is counted as a verdict.** ab-diff, review-sheets and the cells lookup exit 0 or 2 only (their headers say so), as score-gate does; the table gives them `[0, 1]`. With a reader that dies before its own catch-all (a syntax error appended to the mirror's copy): cells → `prediction cells rc=1 (no rows counted: the lookup did not finish)` and HOLDS, exit 0; review-sheets → three `Node.js v22.21.0` lines and HOLDS; ab-diff → `rc=1` and HOLDS. Thirty-eight broken DATA inputs (cut, empty or missing manifests, corrupt / missing / unreadable captures and refs, malformed score and band records) all reach those readers' own exit 2, so this needs a broken reader file, not a wave input. Adding `probeToFinal: [0], sheets: [0], predictionCells: [0]` closes it; the suite stays green with it.
2. A gating reader that dies at load reads as its verdict: adjudicate / control → FAILS, exit 1; open control / watchlist-check → worst exit 1. Stated in FOLLOW-UPS; these readers do have an exit-1 verdict.
3. N5 residue: `runnerProblem` lower-cases the extension, node does not: `tools/titan/READOUT.MJS` as the adjudicate tool passes the check, node dies with ERR_UNKNOWN_FILE_EXTENSION, `adjudicate exit 1`, FAILS, 16 files written. Needs a tools override and a case-insensitive volume.
4. N5 residue: a loadable module that is no reader (`tools/titan/gate-common.mjs` as the adjudicate tool) exits 0 → `adjudicate exit 0`, HOLDS. Needs a tools override.
5. A record path that is a HARD link to a file inside a run (`hl/prediction-cells.txt` linked to the run's manifest) is not refused; the manifest is overwritten (sha e4a71367… → 67618e5f…). The inside-a-run test walks directories; the input test knows the listed inputs only.
6. In a tree without `node_modules` the CLI exits 1 with node's stack (`Cannot find package 'pngjs'`, the static import of red-square-census.mjs) for both kinds — exit 1 is this tool's FAILS.
7. A re-read (`--score`) of a run whose section lost its manifest: census `scored cells 0 | PASSING red 0`, sheets drawn, HOLDS, exit 0 (in scoring mode the same run is caught).
8. Note drift: CLI "every other reader: 0 / 1", deviation 9d "No reader has one", FOLLOW-UPS "cannot be told apart" — see A and minor 1.
9. A gating FAILS is reported UNFINISHED, exit 2, whenever any non-gating step did not judge (the line still shows `union control exit 1`); the CLI text does not state which wins.

## Mutants I ran (mirror, whole file, CI shape; survivors re-run with local inputs)

28 in all. Killed (24): default verdict exits gain 3; geometry 3 no longer a verdict; open unjudged steps not named; unjudged → FAILS; scoreOpenMovers0 / scoreReadout exit 1 a verdict; run dirs without the current run; the verdict line without "did not judge"; a non-verdict exit counted as 1; the runner check always against node; open exit capped at 1; the band record not an input when `--out` is given; the alias pre id not normalised; a census refusal with ok = true; stop() returning 1; a directory accepted as a tool; `.sh` accepted for node; `--geo` dropped from the given list; the six of N6. Survivors (4): C (two), D, and `sheets: [0]` added to the table (the direction of minor 1 — nothing pins what a sheet's exit 1 counts as).
