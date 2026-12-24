# Skeptic — lane `wave-workflow`

Reviewed 2026-12-18 on `tooling/shared-gate-toolkit` (HEAD 919db670), node v22.21.0.
Everything below was executed; nothing is taken from the lane note. No lane
file and no tracked file was edited: mutations ran on a copy under `mktemp -d`.
The owned files still carry the digests the note lists (prompts.mjs
dd55d4dd…, render.mjs 103ce308…, lanes.schema.json d61e9ed9…, test 28668e79…,
render pin 03aea5f9…).

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
R=$W/tools/titan/wave-workflow/render.mjs
L55=$W/tools/titan/fixtures/wave-workflow/wave55.lanes.json
```

## Verdict

The proof rows hold: G1–G4 reproduce byte for byte, and a second, independent
differential (my own stub, 10 argument sets × 7 reply policies) agrees on 64 of
70 combinations; the 6 that differ share one contrived cause (S7). Tests are
16 / 16 in both environments, the count is static, nothing is gitignored,
nothing outside `--out` is written. No blocking finding.

Two major findings: the prompts hard-wire the command shape of the frozen
wave-55 readers, so a wave that points the lanes file at the SHARED tools (as
the lane's own forward-use test does) renders two commands that exit 2 (S1);
and an empty flag value turns `--check` and the plan cross-check into a
silent exit 0 (S2). Five minor findings follow.

## What held (re-run, not trusted)

| check | command | result |
|---|---|---|
| tests, local inputs | `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/wave-workflow.test.mjs` | `# tests 16`, pass 16, fail 0, skipped 0 |
| tests, bare | `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/wave-workflow.test.mjs` | `# tests 16`, pass 16, fail 0, skipped 0 |
| tests, clean mirror | `git archive HEAD` of the per-wave plan folders + the lane files + `gate-common.mjs` under `mktemp -d`, no `node_modules`, no runs | `# tests 16`, pass 16 |
| G1–G3 | both scripts under the lane's stub for the three `goldens.json` arg sets, `JSON.stringify({meta,calls,result})` of each side written to two files, then `cmp` | `cmp` identical ×3; sha256 380fec56…2d4a / 52dd0302…6250 / 28f2abaf…4dfd, 30 / 10 / 19 calls, 28 / 8 / 17 agent calls — the note's numbers |
| G4 | `node $R --lanes $L55 --wave 55 --check <pin>`; and `node $R --lanes $L55 > g4.out; cmp g4.out <pin>` | exit 0; `cmp` identical, 19013 B, sha256 03aea5f9…dbe8 |
| frozen oracle | `git rev-parse HEAD:tools/titan/results/wave55-plan/build-workflow.js`, `shasum -a 256` | 93dc00e5…, 06adae91…4e5e as pinned |
| second differential | Appendix A | 64 of 70 equal (errors included: both sides throw the same TypeError when a skeptic reply lacks `defects`); 6 differ, see S7 |
| other waves' plans | `--wave 53`, `--wave 54` with the wave-55 lanes file; lanes files built from the wave-53 / 54 plan keys, compared with those waves' frozen scripts under the stub | mismatch refused (exit 2, both lane lists printed); with matching keys the agent label / phase / model sequence equals the frozen wave-53 (20 calls) and wave-54 (28 calls) scripts; prompts and return mapping differ (other profile — the note's "out of v1") |
| forward-use grep | `grep -nE 'wave[0-9]{2}' tools/titan/wave-workflow/*.mjs` | 2 hits, both comment lines (prompts.mjs:14, render.mjs:14) |
| CLI refusals | symlink in `$TMPDIR` with no args; each value flag without its value; `--wave 99`, `--wave 5`, `--exp <absent>`, `--exp` + `--wave`, `--help`, `-h`, `--lanes=x`, a stray positional, `--lanes <dir>`, `--exp <dir>` | exit 2 every time, usage line first, message names the path searched |
| write discipline | sha256 + file list of the whole mirror before and after stdout / `--out` / `--check` runs from two cwds | mirror unchanged; only the `--out` files appeared |
| per-wave folders | `GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'` | empty (before and after all my runs) |
| never-reaches-CI | `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan \| grep '^!!'`; `git check-ignore -v --no-index` per lane file; `find … -type l`; `git ls-files --error-unmatch` on the 13 tracked paths test 4 needs | no `!!`, nothing ignored, no symlink, all 13 tracked |
| run-literal guard | the wave-56 `literalRunReferences` regex (read with `git show c3d20ff9:tools/titan/corpus-run.mjs`) over the test, the stub and both tool files | 0 hits (self-check line hits) |
| mutations claimed by the note | M2, M3, M7, M9, M12, M14, M15 replayed on the mirror copy (Appendix B) | all killed, by the tests the note names |
| static list / portability by reading | 16 top-level `test(` literals; no `describe`, subtest, `node --test` child, `new RegExp`, git, shell or `stat` call in the lane's code; strict-mode evaluation of the render | clean |

## Findings

### S1 — major — a lanes file that names the SHARED readers renders two commands the shared readers refuse

`prompts.mjs` lifts the reader PATHS into the lanes file (`paths.geometryGate`,
`paths.cellsTool`) but keeps the command SHAPE of the frozen wave-55 copies in
the rule text: rule (4) renders `<python> -B <geometryGate> <evidenceRun> --base
<baseRun> --lanes <id> --self-test` (prompts.mjs:68) and skeptic step (c)
renders `node <cellsTool> '<terms>' <evidenceRun>` (prompts.mjs:98). The frozen
gate read its plan implicitly and the frozen cells reader had no subcommand;
the shared ones need `--exp` / `--wave` and `lookup`. The lane's own
forward-use fixture points both paths at the shared tools ("Paths sit under the
shared tools", test file line 67–78) and test 13 pins the refused command
(`python3 -B /T/tools/titan/geometry/gate.py wave96-final --base wave96-open
--lanes L2 --self-test`, line 269).

```
cd "$(mktemp -d)"
export TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP
/opt/homebrew/bin/python3.12 -B $W/tools/titan/geometry/gate.py wave55-final --base wave55-open --lanes L1 --self-test; echo "exit=$?"
node $W/tools/titan/cells.mjs 'hyphens' wave55-final; echo "exit=$?"
node $W/tools/titan/cells.mjs lookup 'hyphens' wave55-final | wc -l; grep -n 'gate.py wave96-final' $W/tools/titan/wave-workflow.test.mjs
```

- expected: the commands a forward wave's builder and skeptic are told to run work against the shared tools (rule (4) says "exit 0").
- actual: `gate.py` → `REFUSED — no plan named: give --exp <expectations.json> or --wave <NN> (there is no default plan)`, exit 2; `cells.mjs` → `REFUSED — unknown subcommand "hyphens" (lookup | dump)`, exit 2; the `lookup` form prints 87 lines, exit 0. The note's FOLLOW-UPS list the PLAN-section wording as profile text but not this.

### S2 — major — an empty flag value is taken as "flag absent": `--check ""` exits 0 without comparing, `--exp ""` / `--wave ""` skip the cross-check

`main` tests the flag values by truthiness (render.mjs:190, 192, 201). A shell
caller with an unset variable (`--check "$PIN"`, `--exp "$EXP"`) gets exit 0.

```
cd "$(mktemp -d)"
node $R --lanes $L55 --check "" >/dev/null; echo "--check '' exit=$?"
node $R --lanes $L55 --check /nonexistent/pin.js >/dev/null 2>&1; echo "--check /nonexistent/pin.js exit=$?"
node $R --lanes $L55 --wave 54 >/dev/null 2>&1; echo "--wave 54 exit=$?"
node $R --lanes $L55 --wave "" >/dev/null; echo "--wave '' exit=$?"
node $R --lanes $L55 --exp "" >/dev/null; echo "--exp '' exit=$?"
node $R --lanes $L55 --out "" | wc -c
```

- expected: exit 2 for each empty value (contract §2: a flag given without its value is a usage error, never silently eaten).
- actual: `--check ''` exit 0 (no compare; the script goes to stdout), `--wave ''` exit 0 and `--exp ''` exit 0 (no cross-check; `--wave 54` is refused with exit 2), `--out ''` writes nothing and prints 19013 bytes. Not rated blocking only because it needs an empty argument.

### S3 — minor — an unreadable `--check` file or an unwritable `--out` path is a stack trace with exit 1, the code that means "drift"

```
d=$(mktemp -d)
node $R --lanes $L55 --check "$d"; echo "exit=$?"
node $R --lanes $L55 --out "$d/nodir/x.js"; echo "exit=$?"
```

- expected: usage line + `REFUSED — …`, exit 2 (the note's CLI section: exit 2 for a missing input).
- actual: `Error: EISDIR … at main (render.mjs:194:12)` exit 1; `Error: ENOENT … at main (render.mjs:202:8)` exit 1. Also `--lanes A --lanes B` uses A and ignores B without a word (exit 0).

### S4 — minor — the forward-use tests do not notice four wave-55 values hard-coded back, nor three other pinned claims

Mutations on a copy (Appendix B; one in full here):

```
m=$(mktemp -d); mkdir -p $m/tools/titan/fixtures $m/tools/titan/results/wave52-gate
cp $W/tools/titan/gate-common.mjs $W/tools/titan/wave-workflow.test.mjs $m/tools/titan/
cp -R $W/tools/titan/wave-workflow $m/tools/titan/; cp -R $W/tools/titan/fixtures/wave-workflow $m/tools/titan/fixtures/
cp -R $W/tools/titan/results/wave55-plan $m/tools/titan/results/; cp $W/tools/titan/results/wave52-gate/cells.mjs $m/tools/titan/results/wave52-gate/
(cd $m && node --test tools/titan/wave-workflow.test.mjs | grep -E '^# (pass|fail)')
node -e 'const fs=require("fs"),f=process.argv[1];const s=fs.readFileSync(f,"utf8");const a="per PLAN §0 ${C.deliveryDecision})";if(s.split(a).length!==2)throw new Error("anchor");fs.writeFileSync(f,s.replace(a,()=>"per PLAN §0 D18)"))' $m/tools/titan/wave-workflow/prompts.mjs
(cd $m && node --test tools/titan/wave-workflow.test.mjs | grep -E '^# (pass|fail)')
```

- expected: a wave-55 value baked back into the templates turns a test red.
- actual: `# pass 16 # fail 0` before and after (`metaFor` hard-codes `D18`). The same for the branch (`campaign/applier-campaign`), the windows list and the seam-file list: they are killed ONLY by test 4's render self-pin, which fails on any edit of an emitted function and is regenerated on every reviewed prompt change — with the pin regenerated (pin file + its sha256 / bytes in `goldens.json`, in the copy) all three, alone and together, pass 16 / 16. Test 14 looks only for wave numbers, "seven" and two shas. Also surviving with 16 / 16: the plan cross-check made order-insensitive (the CLI text says "in order"), the schema's lane-id pattern changed to `^L[0-9]+$`, and the validator accepting a trailing `-` in a lane name. The schema and the validator already disagree: lane name `a--b` passes `validateLanes` and fails the schema pattern.

### S5 — minor — `validateLanes` accepts values that render nonsense, exit 0

```
cd "$(mktemp -d)" && cat > odd.mjs <<'EOF'
import fs from 'node:fs'; import path from 'node:path';
const W = process.argv[2];
const { renderScript } = await import(path.join(W, 'tools/titan/wave-workflow/render.mjs'));
const { runWorkflow } = await import(path.join(W, 'tools/titan/fixtures/wave-workflow/stub-harness.mjs'));
const l = JSON.parse(fs.readFileSync(path.join(W, 'tools/titan/fixtures/wave-workflow/wave55.lanes.json'), 'utf8'));
Object.assign(l, { wave: -1, evidenceRun: '/abs/runs/synth-final', python: '', seamFiles: [], windows: [], dependsOn: { L2: ['L1'] }, lanes: [{ id: 'L1', name: 'solo' }] });
const run = await runWorkflow(renderScript(l), { tree: '/T', head: 'H', sp: '/S' });
const p = run.calls.find((c) => c.kind === 'agent').prompt;
console.log(run.meta.name);
for (const re of [/— \w+ lanes/, /captures and per-test IR from [^ ]+/, /self-test \(`[^`]+`/, /never edited directly \([^)]*\)/, /this wave's windows: [^)]*\)/]) console.log(p.match(re)[0]);
EOF
node odd.mjs $W
```

- expected: a refusal (exit 2) or a sensible render.
- actual: rendered without complaint — `wave-1-build`; `— one lanes`; a run given as a path becomes `/T/tools/titan/runs//abs/runs/synth-final/sections/<section>/.`; an empty interpreter gives `` ` -B /T/…/geometry-gate.py …` ``; empty lists give `never edited directly ()` and `this wave's windows: )`; the unknown key `dependsOn` (a wave-52 v2 option) is dropped silently. `wave` 0, 5 and 1e21 are accepted too (`wave1e+21-build`), while `--wave` wants 2–4 digits.

### S6 — minor — the lanes file's basename is written raw into a `//` line of the generated script

`renderScript` interpolates `sourceName` into the header comment
(render.mjs:138). A line break in the file name puts the rest of the name on a
code line; the render still exits 0.

```
cd "$(mktemp -d)" && cat > inj.mjs <<'EOF'
import fs from 'node:fs'; import path from 'node:path'; import { spawnSync } from 'node:child_process';
const W = process.argv[2];
const { runWorkflow } = await import(path.join(W, 'tools/titan/fixtures/wave-workflow/stub-harness.mjs'));
const name = 'x\nlog("INJECTED-FROM-FILENAME")<!--.json';
fs.copyFileSync(path.join(W, 'tools/titan/fixtures/wave-workflow/wave55.lanes.json'), name);
const r = spawnSync(process.execPath, [path.join(W, 'tools/titan/wave-workflow/render.mjs'), '--lanes', name], { encoding: 'utf8' });
const run = await runWorkflow(r.stdout, { tree: '/T', head: 'H', sp: '/S', only: [] });
console.log('render exit', r.status, JSON.stringify(run.calls.filter((c) => c.kind === 'log').map((c) => c.msg)));
EOF
node inj.mjs $W
```

- expected: the name escaped (or refused); the header stays one comment line.
- actual: `render exit 0 ["INJECTED-FROM-FILENAME","lanes this run:  (done: none)"]` — the text after the newline ran as code under the stub. With a name ending `\n.json` the generated script is a SyntaxError, still exit 0. Contrived (needs a newline or U+2028 in a file name).

### S7 — minor — the dropped `.replace('You are builder lane', …)` is not a strict no-op

The note says the call "never matched". It matches when `args.tree`, `head` or
`sp` holds that phrase, because RULES interpolates them. Appendix A, argument
set `treeHasPhrase` (`tree: '/You are builder lane/x'`):

- expected (frozen, skeptic / fix / reverify prompts): `HARD RULES — shared tree /You are the fix lane of/x, …`
- actual (render): `HARD RULES — shared tree /You are builder lane/x, …` — 6 of 70 combinations differ, all from this. The render is the saner text; the frozen behaviour is the defect. No real tree path triggers it.

## Appendix A — second differential (own stub, not the lane's harness)

Saved as `proof2.mjs` in a `mktemp -d` dir and run as `node proof2.mjs $W <dir>`.
Agent replies resolve after label-dependent delays; calls are sorted by label
before comparing; thrown errors are part of the transcript.

```js
import fs from 'node:fs'; import crypto from 'node:crypto'; import path from 'node:path';
const W = process.argv[2];
const { renderScript } = await import(path.join(W, 'tools/titan/wave-workflow/render.mjs'));
const frozenSrc = fs.readFileSync(path.join(W, 'tools/titan/results/wave55-plan/build-workflow.js'), 'utf8');
const lanes = JSON.parse(fs.readFileSync(path.join(W, 'tools/titan/fixtures/wave-workflow/wave55.lanes.json'), 'utf8'));
const renderedSrc = renderScript(lanes, { sourceName: 'wave55.lanes.json' });
const sha = (s) => crypto.createHash('sha256').update(s).digest('hex');
const AsyncFunction = (async () => {}).constructor;
async function run(src, args, reply) {
  const body = src.replace(/^export const meta =/, 'const meta = __m.v =');
  const calls = []; const m = {};
  const agent = async (prompt, opts) => { calls.push(['agent', prompt, opts]); await new Promise((r) => setTimeout(r, (opts.label.length * 7) % 5)); return reply(opts.label, prompt); };
  const parallel = (fns) => Promise.all(fns.map((f) => f()));
  const pipeline = async (...s) => { calls.push(['pipeline']); let v; for (const f of s) v = await f(v); return v; };
  const phase = (...a) => calls.push(['phase', ...a]);
  const log = (...a) => calls.push(['log', ...a]);
  let result, error;
  try { result = await new AsyncFunction('args', 'agent', 'parallel', 'pipeline', 'phase', 'log', '__m', body)(args, agent, parallel, pipeline, phase, log, m); } catch (e) { error = `${e.name}: ${e.message}`; }
  const key = (c) => JSON.stringify([c[0], c[2]?.label ?? c[1]]);
  const t = JSON.stringify({ meta: m.v, calls: calls.slice().sort((a, b) => key(a).localeCompare(key(b))), result, error }, (k, v) => v === undefined ? '__undef__' : v);
  return { t, n: calls.filter((c) => c[0] === 'agent').length, error };
}
const lane = (id, extra = {}) => ({ lane: id, status: 'COMPLETE', summary: 's'.repeat(700), worktree: 'w', patches: [], revertStatesCompiled: [], windowRequests: [], pins: [], censusDelta: 'identical', predictedFlips: [], notVerified: [], ...extra });
const sk = (id, extra = {}) => ({ skeptic: id, verdict: 'MIXED', executedRepros: [], defects: [{ severity: 'must-fix', file: 'f`${x}`$&.*+?()[]{}|\\ é漢字 "q"', what: 'w\n\tline2', evidence: '</script>', fix: '\u2028' }], mustFixBeforeGate: true, ...extra });
const role = (l) => l.split(':')[0]; const idOf = (l) => l.split(':')[1].split('-')[0];
const bf = (l) => role(l) === 'build' || role(l) === 'fix';
const replies = {
  normal: (l) => bf(l) ? lane(idOf(l)) : sk(idOf(l)),
  nitsOnly: (l) => bf(l) ? lane(idOf(l)) : sk(idOf(l), { defects: [{ severity: 'nit', file: 'a', what: 'b', evidence: 'c', fix: 'd' }] }),
  emptyBuilt: (l) => role(l) === 'build' ? {} : (role(l) === 'fix' ? { status: 'PARTIAL' } : (role(l) === 'reverify' ? null : sk(idOf(l)))),
  skUndefined: (l) => role(l) === 'build' ? lane(idOf(l)) : undefined,
  skNoDefects: (l) => bf(l) ? lane(idOf(l)) : { mustFixBeforeGate: true },
  skCleanNoDefectsKey: (l) => bf(l) ? lane(idOf(l)) : { verdict: 'CLAIM-HOLDS', mustFixBeforeGate: false },
  builtZero: (l) => role(l) === 'build' ? 0 : sk(idOf(l)),
};
const argSets = {
  special: { tree: '/Users/x y/tr$&ee', head: 'dead beef$1', sp: '/tmp/sp "q" `b` ${z}', only: ['L7'], model: 'haiku' },
  onlyEmpty: { tree: '/T', head: 'H', sp: '/S', only: [] },
  doneAll: { tree: '/T', head: 'H', sp: '/S', done: ['L1', 'L2', 'L3', 'L4', 'L5', 'L6', 'L7'] },
  onlyUnknown: { tree: '/T', head: 'H', sp: '/S', only: ['L9', 'L10', 'l1', 'L1 '] },
  missingKeys: {},
  doneString: { tree: '/T', head: 'H', sp: '/S', done: 'L1' },
  modelEmpty: { tree: '/T', head: 'H', sp: '/S', model: '', only: ['L2', 'L6'] },
  all: { tree: '/a/b', head: '919db670', sp: '/private/tmp/x' },
  onlyL4L6: { tree: '/a/b', head: '919db670', sp: '/private/tmp/x', only: ['L6', 'L4'], done: ['L4'] },
  treeHasPhrase: { tree: '/You are builder lane/x', head: 'H', sp: '/S', only: ['L1'] },
};
let bad = 0;
for (const [an, a] of Object.entries(argSets)) for (const [rn, r] of Object.entries(replies)) {
  const f = await run(frozenSrc, JSON.parse(JSON.stringify(a)), r);
  const g = await run(renderedSrc, JSON.parse(JSON.stringify(a)), r);
  if (f.t !== g.t) bad++;
  console.log(`${f.t === g.t ? 'EQUAL ' : 'DIFFER'} args=${an} reply=${rn} agents=${f.n}/${g.n} sha=${sha(f.t).slice(0, 12)}/${sha(g.t).slice(0, 12)}${f.error ? ' frozenErr=' + f.error : ''}${g.error ? ' renderErr=' + g.error : ''}`);
}
console.log(`differing combos: ${bad}`);
```

Result: `differing combos: 6` — `treeHasPhrase` × every reply policy in which a
skeptic, fix or reverify prompt is rendered (all but `builtZero`).

## Appendix B — mutation replay on the mirror copy

Mirror: `m=$(mktemp -d)`; `GIT_OPTIONAL_LOCKS=0 git archive HEAD
tools/titan/results/wave55-plan tools/titan/results/wave52-gate/cells.mjs | tar
-x -C $m`; then `gate-common.mjs`, `wave-workflow.test.mjs`, `wave-workflow/`
and `fixtures/wave-workflow/` copied in. Each mutation is one exact,
unique-anchor replace in the MIRROR file, `node --test
tools/titan/wave-workflow.test.mjs` with cwd = the mirror, then the file is
copied back from `W` and its sha256 compared (true every time).

| mutation (file: anchor → replacement) | result |
|---|---|
| M2 render.mjs: `!DONE.has(id) && (!ONLY \|\| ONLY.has(id))` → `(!ONLY \|\| ONLY.has(id))` | killed: tests 2, 3, 4 |
| M3 render.mjs: `if (!sk \|\| !sk.mustFixBeforeGate) return` → `if (!sk) return` | killed: 3, 4 |
| M7 lanes.schema.json: `"baseRun", "openRun", "python"` → `"baseRun", "python"` | killed: 7 |
| M9 render.mjs: `(!ONLY \|\| ONLY.has(id))` → `(!ONLY \|\| [...ONLY].some((o) => id.startsWith(o)))` | killed: 4, 9 |
| M12 render.mjs: `if (isMain(import.meta.url)) {` → `if (process.argv[1] === new URL(import.meta.url).pathname) {` | killed: 12 |
| M14 prompts.mjs: `of wave ${X.wave} of the Style-Converter` → `of wave 55 of the Style-Converter` | killed: 4, 13, 14, 16 |
| M15 render.mjs: ``C.worktreePrefix = `wave${lanes.wave}`;`` → ``C.worktreePrefix = lanes.wave === 55 ? 'wave55' : `wave${lanes.wave}`;`` | killed: 15 |
| X1 prompts.mjs: `branch ${X.branch}, HEAD` → `branch campaign/applier-campaign, HEAD` | killed by 4 only; SURVIVES 16 / 16 after a re-pin |
| X2 prompts.mjs: `this wave's windows: ${X.windows.join(', ')})` → the wave-55 list | killed by 4 only; SURVIVES after a re-pin |
| X3 prompts.mjs: `(${X.seamFiles.join(', ')})` → the wave-55 list | killed by 4 only; SURVIVES after a re-pin |
| X4 prompts.mjs: `per PLAN §0 ${C.deliveryDecision})` → `per PLAN §0 D18)` | SURVIVES 16 / 16 |
| X5 prompts.mjs: `(= dev ${X.devBase} + ` → `(= dev 0d0d3a3d + ` | killed: 4, 14 |
| X7 render.mjs: `if (want.join('\n') !== have.join('\n')) {` → both sides sorted first | SURVIVES 16 / 16 |
| X18 lanes.schema.json: `"^L[0-9]+[a-z]?$"` → `"^L[0-9]+$"` | SURVIVES 16 / 16 |
| X19 render.mjs: ` && s[s.length - 1] !== '-'` removed | SURVIVES 16 / 16 |
| X20 render.mjs: cross-check returns early when the plan has no lanes | killed: 11 |

"Re-pin" = in the mirror, the pin file rewritten with `render.mjs --lanes
wave55.lanes.json` of the mutated tree and `renderPin.sha256` / `bytes` in
`goldens.json` updated to match, as the fixture README prescribes for a
reviewed prompt change.

## Not checked

- The generated script was never run by the real Workflow runner (no agent
  spawns here); "a pure-literal meta" and name clashes with runner globals are
  verified only under stubs, sloppy and strict.
- Linux: read, not run. The lane has no shell, git, Python or `stat` call.
