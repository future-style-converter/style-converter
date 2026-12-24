# probe-readout — close-out verification

Run 2026-12-18 in W (HEAD 919db670), node v22.21.0, macOS. Everything below was run; nothing is taken from
the note. No lane file was edited: the owned files' sha256 are the note's FILES values before and after
(`probe-readout.mjs` 19f7f0c40d50, `probe-readout-lib.mjs` a32f97f398a0, `probe-readout.test.mjs`
8916cd3478b8, `goldens.json` 09f8315c9073, fixtures `README.md` 5e9c5e4e62bc). Scratch lived under
`mktemp -d` and the session scratchpad; mutations were made on copies only.

## Verdicts

| id | verdict | what I ran and saw |
|---|---|---|
| S1 | fixed | The reviewer's repro: comma form exit 1; `--sections css-backgrounds --sections css-flexbox` → `REFUSED — --sections given more than once: only the first would be read`, exit 2. Same for `--base` ×2, `--lanes` ×2, `--wave` ×2, `--exp` ×2, `--stage1` ×2. The frozen wave-55 copy, run from a Scratch mirror on the same three shapes, prints its usage line and exits 2. |
| S2 | fixed | The four mutants on the CI-like copy (baseline 23 tests, 19 pass, 4 skipped) now fail: exit 3 on an unmeasured row → test 16; `d < bar` → test 13; rule 1 ignoring the read sections → test 12; `ok` threshold `>` → test 13. Control (bar −0.0025) fails tests 9 and 13. |
| S3 | fixed | The repro prints 0 (was 16); the 16 mover leaks under the wave-54 plan now end `[movers] — bisect by commit (rule 5)`. No `.txt` record under `results/wave5*` contains the tail at all, so no byte identity is touched. The fifth wave-54 label (`MISSING probed sections`) is under FOLLOW-UPS and the equality claim in GOLDENS is narrowed to the two pinned records. |
| S4 | fixed | Both repros: `null` plan → `REFUSED — the plan is not a JSON object`, exit 2; looks without `why` → `REFUSED — malformed plan: probeDecisions.looks (…)`, exit 2. Synthetic: a null lane and a firing row without `units` are exit 2. The fix is validation, not a catch-all. Other malformed shapes still crash: new finding N1. |
| S5 | fixed | `--may-move-owner L6-android-paint-order:NOPE` → `REFUSED — may-move owner unit NOPE is not a revert unit of lane L6-android-paint-order (U1, U2, U3)`, exit 2, empty stdout. `:U2` on the same plan still reads (exit 1). |
| S6 | fixed | `probeRun.sections: []` → `REFUSED — the plan's probeRun.sections is empty and no --sections was given: nothing would be read`, exit 2. The intact plan exits 1. |

## Tests

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/probe-readout.test.mjs
  # tests 23   # pass 23   # fail 0   # skipped 0
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/probe-readout.test.mjs
  # tests 23   # pass 22   # fail 0   # skipped 1     (the local-run golden)
```

`# tests` is equal (23). On a CI-like copy (`git archive HEAD tools/titan` plus the lane and shared files,
no `.git`): 23 tests, 19 pass, 4 skipped.

## GOLDENS rows

| row | exit | compare |
|---|---|---|
| w55 final, `--wave 55` + owner | 0 | `cmp` identical, 10381 B, stderr 0 B |
| w55 final from runs (in-test, runs wave55-open / wave55-final) | 0 | test 8 green; `score-gate.mjs wave55-open wave55-final --movers 0 --json` in a Scratch mirror is `cmp`-identical to the tracked `score-final.json` |
| w55 stage 1, plan@55dd4cd9, 9 sections | 1 | identical, 14005 B |
| w55 stage-1 regen, plan@00201165 (and plan@821eb727) | 1 | identical, 10693 B (both) |
| w55 stage 2, plan@00201165, 26 sections | 1 | identical, 10154 B |
| w54 final, `--wave 54 --base wave54-open` | 0 | differs at lines 94, 95, 97 only (label lines); projection test green |
| w54 stage-2 restated | 1 | differs at lines 94, 106, 108, 110 only; 11 leak signals; projection test green |
| synthetic differential, 10 argument sets | — | test 9 green |

## Tree checks

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty.
- `GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'`: empty. No `wave56-*` folder in W.
- `git check-ignore -v --no-index` on the five owned files and three note files: none ignored. No symlink
  under `fixtures/probe-readout`.
- No `runs/wave<digits>` on a code line of the test; the two `wave[0-9]{2}` hits in the tool are provenance
  comment lines. The lib has no fs, process or spawn call.

## Did a fix break something that worked?

Frozen copies run from a Scratch mirror against the shared CLI, on the first reviewer's input grid
(usage line normalised, everything else byte for byte):

| block | cases | differing |
|---|---|---|
| A. frozen wave-55 vs shared: 4 wave-55 plans × 9 score records × 16 argument sets | 576 | 0 |
| B1 / B2. wave-54 plan, with and without an owner | 40 + 40 | 0 beyond the documented tail (5 + 5 cases, each a cell scored on both sides) |
| B3. wave-53 plan | 16 | 4, all `--stage1` on a plan with no `stage1Probe` (shared refuses, frozen crashes or refuses for another reason); 4 more tail-only |
| B4. wave-54 plan@075059e8 | 4 | 0 beyond the tail (1) |
| C. frozen wave-54 vs shared under `proj54` | 25 | 3, all `MISSING probed` / `MISSING listed sections` (FOLLOW-UPS); the 5 tail cases are gone |

`checkPlan` over every committed version of the wave 52–55 plans reachable in the object store (43
versions from 21 commits) plus the four HEAD / history plans the goldens use: 0 refused. So the new
validation rejects no real plan.

## New findings

### N1 (minor) — the malformed-plan class S4 named is not closed

`checkPlan` covers lanes, units, captures containers, predictions, mustNotMove, unionMayMoveCaptures and
looks. These shapes still end in a TypeError, exit 1 ("a rule fired"), empty stdout:

| shape | error |
|---|---|
| `probeDecisions.reverted[i].mustNotMoveAfter` a string | `(d.mustNotMoveAfter \|\| []).map is not a function` |
| `probeDecisions.reverted` holding `null`, or an object instead of a list | `Cannot read properties of null (reading 'lane')` / `decisions.map is not a function` |
| `mustNotMoveComplement.cells` not a list | `….map is not a function` |
| `ringFenced.cells` a number | `number 5 is not iterable` |
| a capture stem that is not a string | `st.split is not a function` |
| a score cell without `test`, or a `null` cell | `Cannot read properties of undefined (reading 'replace')` |

`probeDecisions.reverted` is in the same hand-written block as `looks`. All of them crash in the frozen copy
too (inherited). The lib header says a malformed plan is a usage refusal; that is true only for the shapes
`checkPlan` lists.

```
cd "$W" && bash -c 'd=$(mktemp -d); node -e "const fs=require(\"fs\");const e=JSON.parse(fs.readFileSync(\"tools/titan/results/wave55-plan/expectations.json\",\"utf8\"));e.probeDecisions.reverted[0].mustNotMoveAfter=\"css-x/y.html web\";fs.writeFileSync(\"$d/p.json\",JSON.stringify(e))"; node tools/titan/probe-readout.mjs tools/titan/results/wave55-gate/score-final.json --exp $d/p.json --may-move-owner L6-android-paint-order:U2 2>&1 | grep -m1 TypeError; echo "exit ${PIPESTATUS[0]}"'
```

Prints `TypeError: (d.mustNotMoveAfter || []).map is not a function`, `exit 1`.

### N2 (minor) — parts of the new fix code are pinned by no test

Mutants of code added in the skeptic round that survive with every local input present (clone with
history, both run dirs: 23 pass, 0 skipped) and on the CI-like copy (19 pass, 4 skipped):

- S3's condition with the `c.cur == null` half removed. The test pins a newly measured cell only; a cell
  unmeasured on the probe can lose its tail unseen.
- Eight of `checkPlan`'s checks removed one at a time: `revertUnits` type, unit object, `captures`,
  `revertOrder`, `predictions`, `mustNotMove`, `unionMayMoveCaptures`, the no-`lanes` refusal; and `cell`
  dropped from the looks check.
- S6's guard made unconditional (`!sectionsOpt &&` removed): "an empty plan list is still readable with
  `--sections`" is unpinned.
- The repeated-flag refusal with `--lanes`, or `--exp` / `--wave`, exempted.

Killed, for contrast: the tail's `prev == null` half and the old always-on tail (test 17), `checkPlan`
removed from `readProbe` (10), the looks `why` check (10), the units guard widened to non-firing rows (10),
the owner unit check limited to the flag path (20), value-only or bare-only repeated check (11), S6's guard
off (11).

```
bash -c 'W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; m=$(mktemp -d); cd "$W" && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan | tar -x -C "$m" && cp tools/titan/gate-common.mjs tools/titan/gate-testkit.mjs tools/titan/probe-readout.mjs tools/titan/probe-readout-lib.mjs tools/titan/probe-readout.test.mjs "$m/tools/titan/" && mkdir -p "$m/tools/titan/fixtures" && cp -R tools/titan/fixtures/probe-readout "$m/tools/titan/fixtures/"; L="$m/tools/titan/probe-readout-lib.mjs"; FROM="c.prev == null || c.cur == null ?" TO="c.prev == null ?" node -e "const fs=require(\"fs\");const f=process.argv[1];const s=fs.readFileSync(f,\"utf8\");if(!s.includes(process.env.FROM))throw new Error(\"pattern not found\");fs.writeFileSync(f,s.replace(process.env.FROM,process.env.TO))" "$L"; (cd "$m" && node --test tools/titan/probe-readout.test.mjs 2>&1 | grep -E "^# (pass|fail|skipped)")'
```

Prints `# pass 19`, `# fail 0`, `# skipped 4`.

## Notes that are not findings

- `probe-readout.test.mjs` is 368 lines (335 at the first review) against the 300-line target.
- A score cell without `sec` is not read by any rule and the read exits 0. Inherited; `score-gate.mjs`
  always writes `sec`.
- S6's refusal now comes before the ORDER and `--movers 0` guards. Both are exit 2.
- A cleanup `rm -rf` of one scratch dir was refused by the harness; the dirs under `$TMPDIR` and
  `/private/tmp/claude-501/s/101664060237/scratchpad/pr` are left for the OS to purge.
