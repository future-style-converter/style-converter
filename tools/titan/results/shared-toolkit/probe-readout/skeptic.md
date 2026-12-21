# probe-readout — skeptic review

Reviewed 2026-12-18 in W (HEAD 919db670), node v22.21.0, macOS. Everything below was run; nothing is taken
from the lane's note. No lane file and no tracked file was edited. Scratch lived under `mktemp -d`.

Owned files at review time (sha256, first 12): `probe-readout.mjs` 91c417cd271b, `probe-readout-lib.mjs`
84e4b0b64cbc, `probe-readout.test.mjs` 5b637c8cdac5, `fixtures/probe-readout/goldens.json` 09f8315c9073,
`fixtures/probe-readout/README.md` 5e9c5e4e62bc. They equal the note's FILES table, before and after my runs.

Shell note: the commands are bash. Under zsh `$OWN` is not word-split and `$c:tools/...` is read as a
modifier, so run them with `bash`.

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
T=tools/titan/probe-readout.mjs; G=tools/titan/results; OWN="--may-move-owner L6-android-paint-order:U2"
```

## Verdict

One major finding (S1) and five minor ones. No blocking finding: every GOLDENS row is byte-true, the two
`# tests` counts are equal, nothing is ignored by git, nothing under `wave5*` changed, and the tool writes
nothing.

| id | severity | what |
|---|---|---|
| S1 | major | a repeated value flag is dropped silently; the read narrows and can exit 0 where the frozen copy exits 2 |
| S2 | minor | four behaviours no test pins (mutants survive with every local input present) |
| S3 | minor | `(scored on one side only)` is printed for cells scored on both sides; the note's wave-54 claim holds for the two pinned records only |
| S4 | minor | a malformed plan still ends in a stack trace and exit 1, which reads "a rule fired" |
| S5 | minor | `--may-move-owner` checks the lane but not the unit |
| S6 | minor | an empty sections list reads nothing and exits 0 "hold" |

## Findings

### S1 (major) — a repeated value flag is silently dropped

`run()` takes the first occurrence of a value flag (`takeFlag`) and `positionals()` skips every occurrence, so
a second `--sections`, `--lanes`, `--base` or `--may-move-owner` vanishes. The frozen wave-55 copy spliced the
first one out and then refused the leftover (exit 2). The note's differential does not cover it and the note
does not mention it.

```
cd "$W"
node $T $G/wave54-gate/stage2/score-probe.json --wave 54 --base wave54-open --sections css-backgrounds,css-flexbox | tail -1; echo "exit ${PIPESTATUS[0]}"
node $T $G/wave54-gate/stage2/score-probe.json --wave 54 --base wave54-open --sections css-backgrounds --sections css-flexbox | sed -n '2p;$p'; echo "exit ${PIPESTATUS[0]}"
```

- Comma form: `PROBE: revert rules fired …`, exit 1 (css-flexbox holds 4 of the record's 11 leak signals).
- Repeated flag: `sections read (1, --sections): css-backgrounds`, `PROBE: rules 1, 2, 3 and the must-not-move read hold`, exit 0.
- Frozen copy from a Scratch mirror, same arguments with `--exp … --base wave54-open`: the usage line, exit 2.

Also reproduced: `--base wave55-open --base wave99-open` exits 0 on the wave-55 final record, and
`--lanes L2 --lanes L1` decides L2 only (synthetic plan: exit 0 against the frozen copy's exit 2).

Expected: exit 2 naming the repeated flag, as the frozen copy refused it.

### S2 (minor) — four behaviours that no test pins

All ten note mutations I re-ran are killed (below). These four of mine survive, on the CI-like copy and
again in a clone with history and both run dirs present (23 pass, 0 skipped):

| mutation in `probe-readout-lib.mjs` | result |
|---|---|
| `exitCode: … missing.length \|\| unmeasured ? 3 : 0` → `missing.length ? 3 : 0` | 19 pass, 0 fail |
| rule 2 `d <= bar` → `d < bar` (the bar itself, Δ = −0.002) | 19 pass, 0 fail |
| rule 1 `!read.has(c.sec) \|\|` removed (a lost carrier outside `--sections` fires) | 19 pass, 0 fail |
| the `ok` line `Math.abs(d) >= BAND` → `>` | 19 pass, 0 fail |

The first matters most: exit 3 for "nothing fired but a prediction row went unmeasured" can regress to exit 0
with the suite green. The test titled "a fall at the bar fires (-0.0021)" tests one step past the bar.

```
m=$(mktemp -d); cd "$W" && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan | tar -x -C "$m" \
 && cp tools/titan/gate-common.mjs tools/titan/gate-testkit.mjs tools/titan/probe-readout.mjs tools/titan/probe-readout-lib.mjs tools/titan/probe-readout.test.mjs "$m/tools/titan/" \
 && mkdir -p "$m/tools/titan/fixtures" && cp -R tools/titan/fixtures/probe-readout "$m/tools/titan/fixtures/"
L="$m/tools/titan/probe-readout-lib.mjs"; cp "$L" "$m/lib.orig"
mut() { cp "$m/lib.orig" "$L"; FROM="$2" TO="$3" node -e 'const fs=require("fs");const f=process.argv[1];const s=fs.readFileSync(f,"utf8");if(!s.includes(process.env.FROM))throw new Error("pattern not found");fs.writeFileSync(f,s.replace(process.env.FROM,process.env.TO))' "$L" && echo "$1: $(cd "$m" && node --test tools/titan/probe-readout.test.mjs 2>&1 | grep -E '^# (pass|fail|skipped)' | tr '\n' ' ')"; }
mut "exit 3 on an unmeasured row dropped" 'exitCode: anyFired ? 1 : missing.length || unmeasured ? 3 : 0,' 'exitCode: anyFired ? 1 : missing.length ? 3 : 0,'
mut "rule 2 bar made exclusive (d < bar)" 'if (c && d != null && d <= bar) {' 'if (c && d != null && d < bar) {'
mut "rule 1 ignores --sections" 'if (!read.has(c.sec) || !by.length) continue;' 'if (!by.length) continue;'
mut "control: rule-2 bar -0.0025 (must fail)" ': -BAND;' ': -0.0025;'
rm -rf "$m"
```

Output: the three mutants print `# pass 19 # fail 0 # skipped 4`; the control prints `# pass 17 # fail 2`.

### S3 (minor) — `(scored on one side only)` on cells scored on both sides

A moved cell that is in no must-not-move list gets the tail ` (scored on one side only)` whatever list it came
from. Under wave 55's plan every scored cell is a carrier, a must-not-move line or in the complement, so only
one-sided cells reach that branch. With a plan that has no full complement (wave 54's, or a later plan without
`mustNotMoveComplement`) the tail is false. Inherited from the frozen wave-55 copy; not under FOLLOW-UPS.

```
cd "$W"; node $T $G/wave55-gate/score-final.json --wave 54 --base wave55-open | grep -c '\[movers\] (scored on one side only)'
```

Prints 16, e.g. `LEAK css-counter-styles/cjk-decimal/css3-counter-styles-005.html android  P 0.9759 → P 0.9741 [movers] (scored on one side only)`.

The same input shows the limit of the note's wave-54 claim ("verdicts, exit codes and every per-cell line are
equal", four label lines). Against the frozen wave-54 copy under `proj54`, 8 of 25 cases differ:

- the LEAK tail above (wave 54 printed nothing there), 5 cases;
- `MISSING probed sections` (wave 54) against `MISSING listed sections` (shared), a fifth label line the
  projection does not map, 3 cases on wave 54's own `stage1/score-pre.json`.

The two pinned records are unaffected. Section "Differential" below has the driver.

### S4 (minor) — a malformed plan ends in a stack trace and exit 1

The lib header says a malformed input is a usage refusal "instead of a TypeError (exit 1, which reads 'a rule
fired')". That holds for the score record and for the three plan shapes it names, not for these:

```
cd "$W"; d=$(mktemp -d); printf 'null' > $d/null.json
node $T $G/wave55-gate/score-final.json --exp $d/null.json --base wave55-open; echo "exit $?"
node -e "const fs=require('fs');const e=JSON.parse(fs.readFileSync('$G/wave55-plan/expectations.json','utf8'));for(const k of e.probeDecisions.looks)delete k.why;fs.writeFileSync('$d/nowhy.json',JSON.stringify(e))"
node $T $G/wave55-gate/score-final.json --exp $d/nowhy.json $OWN; echo "exit $?"; rm -rf $d
```

- `null` plan: `TypeError: Cannot read properties of null (reading 'mayMoveOwner')`, exit 1. This path is the
  lane's own: `resolveOwner` runs before `readProbe` checks the plan.
- A recorded look without `why` (looks are written by hand at stage 2): `TypeError … (reading 'split')`,
  exit 1, and stdout is empty because the engine now buffers its lines. The frozen copy crashed there too.
- Also reproduced on a synthetic plan: a lane whose value is `null`, and a prediction row without `units`
  that fires (`TypeError: units is not iterable`), both exit 1.

Expected: exit 2 with a message.

### S5 (minor) — the owner unit is not checked

`resolveOwner` refuses a lane the plan lacks, but accepts any unit. The read-out then tells the operator to
revert a unit that does not exist and prints an invented revertOrder.

```
cd "$W"; d=$(mktemp -d); GIT_OPTIONAL_LOCKS=0 git show 821eb727:tools/titan/results/wave55-plan/expectations.json > $d/p.json
node $T $G/wave55-gate/score-final.json --exp $d/p.json --may-move-owner L6-android-paint-order:NOPE | grep NOPE | cut -c1-220; rm -rf $d
```

Prints three `MAY-MOVE … keep NOPE and record it; anything else → revert L6 NOPE` lines and
`L6-android-paint-order NOPE  (revertOrder NOPE): 3 reason(s)`. The lane's units are U1, U2, U3.

### S6 (minor) — an empty sections list is a vacuous pass

The new guard checks that `<run>.sections` is a list, not that it has an entry. With `[]` the tool reads no
section and reports that every rule holds. The frozen copy does the same; the lane already refuses the
sibling case (a `--lanes` entry that matches no lane) for this reason.

```
cd "$W"; d=$(mktemp -d)
node -e "const fs=require('fs');const e=JSON.parse(fs.readFileSync('$G/wave55-plan/expectations.json','utf8'));e.probeRun.sections=[];fs.writeFileSync('$d/empty.json',JSON.stringify(e))"
node $T $G/wave55-gate/score-stage1.json --exp $d/empty.json $OWN | sed -n '2p;$p'; echo "exit ${PIPESTATUS[0]}"; rm -rf $d
```

Prints `sections read (0): `, `PROBE: rules 1, 2, 3 and the must-not-move read hold`, exit 0. The same record
with the intact plan exits 1.

## Checks run

### 1. Tests, with and without local inputs

```
cd "$W"
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/probe-readout.test.mjs
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/probe-readout.test.mjs
```

- With: `# tests 23`, pass 23, fail 0, skipped 0.
- Without: `# tests 23`, pass 22, fail 0, skipped 1 (the local-run golden).
- CI-like copy (`git archive HEAD tools/titan` plus the untracked lane and shared files, no `.git`, no runs):
  `# tests 23`, pass 19, fail 0, skipped 4. The note inferred this line; it is now measured.

### 2. GOLDENS rows, byte for byte

Plans at other commits came from `GIT_OPTIONAL_LOCKS=0 git show <sha>:tools/titan/results/wave55-plan/expectations.json > $S/plan.<sha>.json`.

| row | exit | compare |
|---|---|---|
| w55 final: `node $T $G/wave55-gate/score-final.json --wave 55 $OWN` | 0 | `cmp` with `wave55-gate/final/probe-readout.txt`: identical, 10381 B, stderr 0 B |
| w55 final from runs: `score-gate.mjs wave55-open wave55-final --movers 0 --json` in a Scratch mirror | 0 | JSON `cmp` with `wave55-gate/score-final.json`: identical, 887501 B |
| w55 stage 1, plan@55dd4cd9, the 9 `--sections` | 1 | identical, 14005 B |
| w55 stage-1 regen, plan@00201165 (and plan@821eb727) | 1 | identical, 10693 B (both plans) |
| w55 stage 2, plan@00201165, the 26 `--sections` | 1 | identical, 10154 B |
| w54 final: `--wave 54 --base wave54-open` | 0 | `diff` with the record: lines 94, 95, 97 only (the label lines) |
| w54 stage-2 restated | 1 | `diff`: lines 94, 106, 108, 110 only; 11 leak signals |

No row reported IDENTICAL is false. The plans at 55dd4cd9 and 00201165 are 530 KB and 555 KB, so listing the
shas instead of vendoring them follows the contract.

### 3. Differential on inputs the builder did not use

Scratch mirror, four more run pairs scored from the local runs, three more wave-55 plans, the wave-54 and
wave-53 plans, the frozen wave-54 copy. The usage line is normalised (it names the new flags); everything
else is compared byte for byte (stdout, stderr, exit).

| block | cases | differing |
|---|---|---|
| A. frozen wave-55 vs shared: 4 wave-55 plans × 9 score records × 16 argument sets | 576 | 0 |
| B1. wave-54 plan, owner `L6-web-tail:RS` | 40 | 0 |
| B2. wave-54 plan, no owner, frozen `L6 may-move` / `L6's 0.002 band` mapped to the owner-less wording | 40 | 0 |
| B3. wave-53 plan (no `stage1Probe`) | 16 | 4 |
| C. frozen wave-54 vs shared under `proj54` | 25 | 8 |

- B3: all four are `--stage1` on a plan without `stage1Probe`. Shared refuses with `the plan has no
  stage1Probe.sections list` (exit 2). The frozen copy crashes (exit 1) or, on a thresholded record, prints the
  `NOT A --movers 0 RECORD` refusal first. The note explains the refusal; the changed precedence is harmless.
- C: finding S3.

Driver (`differential.sh`, then `differential.mjs` beside it):

```
set -eu
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
S=$(mktemp -d); M=$S/m; mkdir -p "$M"; cd "$W"
# Scratch mirror (CONTRACT.md §2): tracked tree copied, runs/refs linked inside the mirror only.
GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan package.json | nice -n 19 tar -x -C "$M"
ln -s "$CAMP/tools/titan/runs" "$M/tools/titan/runs"; mkdir -p "$M/tools/wpt"; ln -s "$CAMP/tools/wpt/refs" "$M/tools/wpt/refs"
# Score records for run pairs the note did not use (score-gate.mjs writes only --json).
for pair in "wave54-final wave55-open" "wave54-final wave55-final" "wave55-final wave55-open" "wave55-open wave55-final"; do a=${pair% *}; b=${pair#* }
  (cd "$M" && nice -n 19 node tools/titan/score-gate.mjs "$a" "$b" --movers 0 --json "$S/sc.$a.$b.json" > /dev/null); done
cmp "$S/sc.wave55-open.wave55-final.json" tools/titan/results/wave55-gate/score-final.json && echo "score-final.json regenerated IDENTICAL"
for c in 55dd4cd9 00201165 821eb727; do GIT_OPTIONAL_LOCKS=0 git show "$c:tools/titan/results/wave55-plan/expectations.json" > "$S/plan55.$c.json"; done
S=$S W=$W M=$M nice -n 19 node "${DRIVER:-differential.mjs}"
echo "scratch: $S"
```

```
// Frozen per-wave readers (run from the Scratch mirror $M) against the shared CLI in $W, on inputs the lane's note did not use.
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
const { S, W, M } = process.env; const R = `${W}/tools/titan/results`;
const frozen55 = `${M}/tools/titan/results/wave55-plan/probe-readout.mjs`, frozen54 = `${M}/tools/titan/results/wave54-plan/probe-readout.mjs`, shared = `${W}/tools/titan/probe-readout.mjs`;
// The usage line names the new flags, so it is normalised; everything else is compared byte for byte.
const run = (script, args) => { const r = spawnSync(process.execPath, [script, ...args], { encoding: 'utf8', cwd: S, maxBuffer: 1 << 28 }); return [r.stdout, r.stderr.replace(/^usage: probe-readout\.mjs [^\n]*\n/, 'USAGE\n'), r.status]; };
const prevOf = (f) => JSON.parse(fs.readFileSync(f, 'utf8')).prev;
const OWN = ['--may-move-owner', 'L6-android-paint-order:U2'];
let n = 0, bad = 0; const exits = {};
const cmp = (tag, a, b) => { n++; exits[a[2]] = (exits[a[2]] || 0) + 1; if (a[0] === b[0] && a[1] === b[1] && a[2] === b[2]) return; bad++;
  const al = a[0].split('\n'), bl = b[0].split('\n'); const i = al.findIndex((l, k) => l !== bl[k]);
  console.log(`DIFF ${tag}: frozen exit ${a[2]}, shared exit ${b[2]}${i >= 0 ? `\n   frozen L${i + 1}: ${al[i].slice(0, 170)}\n   shared L${i + 1}: ${(bl[i] ?? '<none>').slice(0, 170)}` : ''}${a[1] !== b[1] ? `\n   frozen stderr: ${a[1].split('\n').slice(0, 2).join(' | ').slice(0, 200)}\n   shared stderr: ${b[1].split('\n').slice(0, 2).join(' | ').slice(0, 200)}` : ''}`); };
const done = (title) => { console.log(`${title}: cases ${n}, differing ${bad}, frozen exit codes ${JSON.stringify(exits)}`); n = 0; bad = 0; for (const k of Object.keys(exits)) delete exits[k]; };

// A. frozen wave-55 copy vs shared: 4 wave-55 plans × 9 score records × 16 argument sets
const plans55 = [`${R}/wave55-plan/expectations.json`, `${S}/plan55.55dd4cd9.json`, `${S}/plan55.00201165.json`, `${S}/plan55.821eb727.json`];
const scores = [`${R}/wave55-gate/score-final.json`, `${R}/wave55-gate/score-stage1.json`, `${R}/wave55-gate/score-stage2.json`, `${S}/sc.wave54-final.wave55-open.json`, `${S}/sc.wave54-final.wave55-final.json`,
  `${S}/sc.wave55-final.wave55-open.json`, `${R}/wave54-gate/score-final.json`, `${R}/wave54-gate/stage1/score-pre.json`, `${R}/wave54-gate/stage2/score-probe.json`];
const argsA = [[], ['--stage1'], ['--sections', 'css-flexbox,css-grid'], ['--sections', 'CSS2'], ['--sections', 'css-text,nope-section'], ['--stage1', '--sections', 'css-masking,selectors,css-position'], ['--lanes', 'L1'], ['--lanes', 'L6'],
  ['--lanes', 'L2,L4,L7'], ['--lanes', 'L'], ['--stage1', '--lanes', 'L3', '--sections', 'css-text-decor,css-writing-modes,filter-effects'], ['--lanes', 'L1,'], ['--sections', 'css-grid,'], ['--lanes'], ['--base'], ['--sections', '--stage1']];
for (const plan of plans55) for (const sc of scores) for (const x of argsA) { const base = x.includes('--base') ? [] : ['--base', prevOf(sc)];
  cmp(`A ${plan.split('/').pop()} ${sc.split('/').pop()} ${x.join(' ')}`, run(frozen55, [sc, '--exp', plan, ...base, ...x]), run(shared, [sc, '--exp', plan, ...base, ...OWN, ...x])); }
done('A frozen wave-55 vs shared, wave-55 plans');

// B. frozen wave-55 copy vs shared on OTHER waves' plans
const p54 = `${R}/wave54-plan/expectations.json`, p53 = `${R}/wave53-plan/expectations.json`;
const sc54 = [`${R}/wave54-gate/score-final.json`, `${R}/wave54-gate/stage1/score-pre.json`, `${R}/wave54-gate/stage2/score-probe.json`, `${S}/sc.wave54-final.wave55-open.json`, `${S}/sc.wave55-open.wave55-final.json`];
const sc53 = fs.readdirSync(`${R}/wave53-gate`).filter((f) => f.startsWith('score') && f.endsWith('.json')).map((f) => `${R}/wave53-gate/${f}`).concat(sc54.slice(0, 1));
const argsB = [[], ['--stage1'], ['--sections', 'CSS2,css-tables'], ['--lanes', 'L1,L2'], ['--lanes', 'L6'], ['--stage1', '--lanes', 'L3'], ['--sections', 'css-text,zzz'], ['--lanes', 'L9']];
const unL6 = (r) => [r[0].replaceAll('L6 may-move', 'may-move').replaceAll("L6's 0.002 band", 'the 0.002 band'), r[1], r[2]];
for (const sc of sc54) for (const x of argsB) { const b = ['--base', prevOf(sc)]; cmp(`B1 ${sc.split('/').pop()} ${x.join(' ')}`, run(frozen55, [sc, '--exp', p54, ...b, ...x]), run(shared, [sc, '--exp', p54, ...b, '--may-move-owner', 'L6-web-tail:RS', ...x])); }
done('B1 wave-54 plan, owner L6-web-tail:RS (so the label is "L6")');
for (const sc of sc54) for (const x of argsB) { const b = ['--base', prevOf(sc)]; cmp(`B2 ${sc.split('/').pop()} ${x.join(' ')}`, unL6(run(frozen55, [sc, '--exp', p54, ...b, ...x])), run(shared, [sc, '--exp', p54, ...b, ...x])); }
done('B2 wave-54 plan, no owner (frozen "L6 may-move" / "L6\'s 0.002 band" mapped to the owner-less wording)');
for (const sc of sc53) for (const x of argsB) { const b = ['--base', prevOf(sc)]; cmp(`B3 ${sc.split('/').pop()} ${x.join(' ')}`, unL6(run(frozen55, [sc, '--exp', p53, ...b, ...x])), run(shared, [sc, '--exp', p53, ...b, ...x])); }
done('B3 wave-53 plan (no stage1Probe, no base, no may-move), no owner');

// C. frozen wave-54 copy vs shared under the note's projection wave54-labels (proj54 copied from probe-readout.test.mjs)
function proj54(s) { return s.split('\n').flatMap((l) => { if (l.startsWith('non-carrier cells —') || l.startsWith('leak signals (score side of rule 5)')) return []; const m = /^ {2}(\d+) non-carrier cells read \((\d+) (?:of them )?must-not-move lines[^)]*\); (\d+) leak signal\(s\)$/.exec(l); if (m) return [`  ${m[1]} non-carrier cells read (${m[2]} must-not-move lines); ${m[3]} leak signal(s)`]; if (l.startsWith('PROBE: revert rules fired')) return ['PROBE: revert rules fired — revert the named units']; return [l.replace('recorded for another stage', 'recorded for another lane')]; }).join('\n'); }
const pj = (r) => [proj54(r[0]), r[1], r[2]];
for (const sc of sc54) for (const x of [[], ['--lanes', 'L1,L2'], ['--lanes', 'L6'], ['--stage1'], ['--stage1', '--lanes', 'L3']]) { const b = ['--base', prevOf(sc)];
  const sx = x.includes('--stage1') && !x.includes('--lanes') ? [...x, '--lanes', 'L1,L2'] : x;      // wave 54's --stage1 implied --lanes L1,L2 (note)
  cmp(`C ${sc.split('/').pop()} ${x.join(' ')}`, pj(run(frozen54, [sc, '--exp', p54, ...b, ...x])), pj(run(shared, [sc, '--exp', p54, ...b, ...sx]))); }
done('C frozen wave-54 vs shared under proj54, wave-54 plan');
```

### 4. Forward use

- `grep -nE 'wave[0-9]{2}' tools/titan/probe-readout.mjs tools/titan/probe-readout-lib.mjs`: two hits, both
  on provenance comment lines.
- No `L6`, `U2`, lane id or run id on a code line; no path from the script's own location (the CLI's only
  `import.meta.url` is the `isMain` guard). `--wave` resolves through `planPathFromArgs`.
- No silent default: without a plan, without a base, or with a may-move class and no owner, the tool exits 2.
- `0.002` is the module constant `BAND`, and is spelled in three printed strings (the note lists it).

### 5. CLI refusals (42 argument sets)

- Through a symlink under `$TMPDIR` and under `/tmp`, no arguments: exit 2, usage line, `REFUSED — exactly
  one <score.json> is required (got 0)`. Through the symlink with real arguments: exit 0, 718 B.
- `--exp`, `--wave`, `--base`, `--sections`, `--lanes`, `--may-move-owner` without a value, and
  `--lanes --stage1`: exit 2, `<flag> given without a value`.
- Both `--exp` and `--wave`: exit 2, `not both`. `--wave 99`: exit 2, `plan not found: <absolute path>`.
  `--wave 5`, `--wave ../55`: exit 2. A missing or directory plan or score file: exit 2 with the path.
- `--help`, `--json`, `--out`, `--runs-root`, `--wave=55`: exit 2, `unknown option`.
- `--base wave99-open`: exit 2, the ORDER line. `--base <path to the run dir>`: exit 2, the ORDER line with
  the path in it (the record holds the basename; `--base` is compared as text, not resolved as a run).
- Repeated flags: finding S1.

### 6. Write discipline

- `grep -nE "writeFile|appendFile|mkdir|createWriteStream|rmSync|unlink|rename|copyFile|symlink|spawn" ` on the
  two tool files: no hit.
- The copy in the CI-like tree, run twice from an empty cwd: 0 files newer than a stamp under the copy tree,
  0 entries in the cwd; its output is `cmp`-identical to the wave-55 final record.
- `GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'`: empty, after all runs.

### 7. Files that would never reach CI

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty.
- `git check-ignore -v --no-index` on the five owned files and the three note files: none ignored.
- `find tools/titan/fixtures/probe-readout -type l`: empty.
- `grep -nE "runs/wave[0-9]+-|'runs', *'wave[0-9]+-" tools/titan/probe-readout.test.mjs`: empty. Wave 56's own
  `literalRunReferences` (from `c3d20ff9:tools/titan/corpus-run.mjs`, extracted to scratch) returns `[]` for
  the test file and hits its self-check line.
- `gate-testkit.test.mjs` with local inputs: 8 pass (the goldens guard accepts this `goldens.json`).

### 8. Mutation spot-check (on a copy, digests of W unchanged)

Ten of the note's mutations, applied to the CI-like copy: all killed.

| note mutation | failing tests |
|---|---|
| 1 main guard → bare argv test | 1 |
| 13 rule-2 bar −0.0025 | 9, 13 |
| 15 rule-3 floor relaxed | 15 |
| 17 may-move class removed | 2, 9, 13, 14, 16–19, 21, 22 |
| 19 reverted unit still carries | 2, 3, 4, 19 |
| 21 plan base wins over `--base` | 21 |
| 22 plan `mayMoveOwner` ignored | 20, 22 |
| 11 unknown-option refusal off | 11 |
| 10 ORDER guard off | 9, 10, 21 |
| 16 missing never detected | 9, 16 |

Eighteen of my own: fourteen killed, four survive (finding S2).

### 9. Inputs unlike wave 55 (synthetic plan and record, shared against the frozen copy)

| input | shared | frozen |
|---|---|---|
| plan with no `probeDecisions` | exit 1 (may-move leak, as it should) | same bytes |
| plan with none of the wave-55 keys, no owner | exit 1 | label lines differ, as the note says |
| section in `missingSections` and still in `sections` | exit 3 | same bytes |
| empty carrier lists | exit 1 | same bytes |
| cells on one side only (newly measured, unmeasured now) | exit 1, two LEAK lines | same bytes |
| non-ASCII and regex-special test name as carrier and prediction | exit 0, row read | same bytes |
| plan file `[]`, `{}`, not JSON | exit 2 | — |
| plan file `null`; a `null` lane; a look without `why`; a firing row without `units` | stack trace, exit 1 | S4 |
| empty sections list | exit 0 | S6 |

Three more behaviours are the frozen copy's, byte for byte, and are recorded here rather than as findings:

- A carrier with no prediction row that is unscored on the probe, or falls 0.9 → 0.4 while staying `f`, is
  not read by any rule (exit 0). In the wave-55 plan the 5 carriers without a prediction row are the 5 that
  no run scores.
- The stem ↔ cell mapping loses a file name that contains `__` or does not end in `.html`: such a lost
  carrier prints as a LEAK, not as rule 1, and names no unit. Both tracked score records hold 4096 `.html`
  cells and none with `__`, so nothing real is affected today. The note's FOLLOW-UPS has the may-move half.
- A unit id with a space is cut at the space in the units summary.

### 10. Portability, by reading

- Tool and test are node only: no bash, no BSD flags, no `stat`, no global git identity. The test's two git
  calls are `cat-file -e` and `show`, both with `--no-optional-locks`.
- No child `node --test`. No `RegExp` built from input: every pattern is a literal.
- `fs.symlinkSync` into `os.tmpdir()` works on Linux. The test leaves its `probe-readout-*` temp dir behind.

## Other observations

- `wave54-gate/stage1/probe-readout.txt` and `wave54-gate/stage2/probe-readout.txt`, which the note leaves as
  "not built", do reproduce under the same projection: shared with `--exp <plan@075059e8> --base wave54-open`
  (plus `--stage1 --lanes L1,L2` for stage 1) gives 0 differing lines after `proj54` for both. That plan is
  194 KB, under the contract's 200 KB vendoring line, so two more CI goldens are available.
- `probe-readout.test.mjs` is 335 lines against the 300-line target.
