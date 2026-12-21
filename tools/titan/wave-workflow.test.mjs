// tools/titan/wave-workflow.test.mjs — pins for the wave BUILD Workflow
// generator (tools/titan/wave-workflow/render.mjs + prompts.mjs).
//
// The proof of record is DIFFERENTIAL: the frozen, tracked wave-55
// build-workflow.js and the script render.mjs generates from
// fixtures/wave-workflow/wave55.lanes.json are evaluated under ONE stub of the
// Workflow globals (fixtures/wave-workflow/stub-harness.mjs) for three
// argument sets, and their meta, every log / phase / agent call (prompt,
// label, phase, model, schema) and the return value must be byte-equal as
// JSON. Everything is tracked, so every test here runs on CI; no run dir, no
// Python, no device. The rest pins the generator's contract: validation, the
// emitted script's shape, exact lane-id routing, the delivery rules
// land-units.sh --check relies on, the CLI, and forward use (no wave-55
// literal leaks into another wave's render).
//
// Each test was proven able to fail by a mutation (lane note, MUTATIONS).
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, REPO_ROOT } from './gate-common.mjs';
import { pythonOrSkip } from './gate-testkit.mjs';
import {
  renderScript, validateLanes, configFromLanes, crossCheckPlan, REQUIRED, PATH_KEYS, OPTIONAL_PATH_KEYS, USAGE, noProbeLanes,
} from './wave-workflow/render.mjs';
import { EMITTED, rules } from './wave-workflow/prompts.mjs';
import { runWorkflow } from './fixtures/wave-workflow/stub-harness.mjs';

const FIX = path.join(TITAN_DIR, 'fixtures', 'wave-workflow');
const RENDER = path.join(TITAN_DIR, 'wave-workflow', 'render.mjs');
const PROMPTS = path.join(TITAN_DIR, 'wave-workflow', 'prompts.mjs');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const LANES55_FILE = path.join(REPO_ROOT, GOLDENS.lanes);
const LANES55 = JSON.parse(fs.readFileSync(LANES55_FILE, 'utf8'));
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'wave-workflow-'));
// Removed after the run (verify round N4: the dirs piled up, one holding a
// file name with a line break).
after(() => fs.rmSync(tmp, { recursive: true, force: true }));

const sha256 = (buf) => crypto.createHash('sha256').update(buf).digest('hex');
const cli = (args, opts = {}) => spawnSync(process.execPath, [RENDER, ...args], { encoding: 'utf8', ...opts });
const copy = (o) => JSON.parse(JSON.stringify(o));

// The frozen oracle, read as text (it is evaluated in memory under the stub,
// never executed from its tracked path). A changed oracle fails loudly.
function frozenSource() {
  const file = path.join(REPO_ROOT, GOLDENS.frozen.path);
  const buf = fs.readFileSync(file);
  assert.equal(sha256(buf), GOLDENS.frozen.sha256, `${GOLDENS.frozen.path} changed: the oracle is not the wave-55 record any more`);
  return buf.toString('utf8');
}

// Evaluate both scripts for one argument set and compare the transcripts.
async function differential(i) {
  const set = GOLDENS.argSets[i];
  const frozen = await runWorkflow(frozenSource(), copy(set.args), set.policy);
  const rendered = await runWorkflow(renderScript(copy(LANES55), { sourceName: 'wave55.lanes.json' }), copy(set.args), set.policy);
  assert.equal(frozen.calls.filter((c) => c.kind === 'agent').length, set.agentCalls, `${set.name}: agent call count of the oracle`);
  assert.equal(JSON.stringify(rendered.meta), JSON.stringify(frozen.meta), `${set.name}: meta`);
  assert.equal(rendered.calls.length, frozen.calls.length, `${set.name}: number of calls`);
  for (let k = 0; k < frozen.calls.length; k++) {
    assert.equal(JSON.stringify(rendered.calls[k]), JSON.stringify(frozen.calls[k]), `${set.name}: call #${k} (${frozen.calls[k].opts?.label || frozen.calls[k].kind})`);
  }
  assert.equal(JSON.stringify(rendered.result), JSON.stringify(frozen.result), `${set.name}: return value`);
  return { frozen, rendered };
}

// A made-up lanes file for a wave that does not exist. Paths sit under the
// shared tools (no per-wave copy) and the runs are named from `wave` only.
// No value equals a wave-55 value, so test 14 can look for every one of
// wave 55's values in the render (a hard-coded wave-55 literal shows up).
function synthLanes(wave, ids = ['L1', 'L2', 'L10']) {
  const plan = `tools/titan/results/wave${wave}-plan`;
  return {
    wave, profile: 'own-worktree-v1', branch: 'campaign/synthetic', devBase: 'feedf00d',
    evidenceRun: `wave${wave - 1}-final`, baseRun: `wave${wave - 1}-open`, openRun: `wave${wave}-open`,
    python: 'python3', deliveryDecision: 'D1', buildTagline: 'each a synthetic target',
    windows: ['the synthetic arm', 'W-S2'], seamFiles: ['tools/titan/synthetic-seam.mjs', 'apps/synthetic/Seam.kt'],
    paths: {
      plan: `${plan}/PLAN.md`, expectations: `${plan}/expectations.json`, manifest: `${plan}/landing-manifest.json`,
      briefDir: plan, cellsTool: 'tools/titan/cells.mjs', refsDir: 'tools/wpt/refs/synthetic', geometryGate: 'tools/titan/geometry/gate.py',
    },
    lanes: ids.map((id, n) => ({ id, name: `synthetic-lane-${n + 1}` })),
  };
}

// Every "wave N" / "waveN" / "wave-N" number in a text.
function waveNumbers(text) {
  return new Set([...text.matchAll(/wave[ -]?([0-9]+)/gi)].map((m) => m[1]));
}

test('differential A: all seven lanes, every skeptic must-fix — frozen wave-55 script and render agree call for call', async () => {
  const { frozen } = await differential(0);
  // All four roles rendered for every lane, so every template was compared.
  assert.deepEqual([...new Set(frozen.calls.filter((c) => c.kind === 'agent').map((c) => c.opts.label.split(':')[0]))], ['build', 'skeptic', 'fix', 'reverify']);
});

test('differential B: done + only filtering and a model override — frozen and render agree', async () => {
  const { rendered } = await differential(1);
  assert.deepEqual(rendered.calls.filter((c) => c.kind === 'agent').map((c) => c.opts.label), ['build:L3-positioned-parent-slot', 'build:L5-counter-suffix-rows', 'skeptic:L3', 'skeptic:L5', 'fix:L3', 'fix:L5', 'reverify:L3', 'reverify:L5']);
  assert.ok(rendered.calls.filter((c) => c.kind === 'agent').every((c) => c.opts.model === 'sonnet'));
});

test('differential C: a dead builder, a dead skeptic, a clean skeptic, a dead fixer — frozen and render agree', async () => {
  const { rendered } = await differential(2);
  const lanes = Object.fromEntries(rendered.result.lanes.map((l) => [l.id, l]));
  assert.equal(lanes.L1.status, undefined, 'dead builder: no status');
  assert.equal(lanes.L3.skeptic.mustFix, false, 'clean skeptic: no fix');
  assert.equal(lanes.L4.status, 'PARTIAL', 'dead fixer: the builder status stands');
  assert.ok(lanes.L4.reverified, 'wave-55 behaviour kept: reverify runs after a dead fixer');
});

test('committed record: the wave-55 lanes file matches the tracked plan, its files exist, and the render pin holds', () => {
  // The plan's lanes keys and wave, through the CLI's own --wave cross-check.
  const r = cli(['--lanes', LANES55_FILE, '--wave', '55', '--check', path.join(REPO_ROOT, GOLDENS.renderPin.file)]);
  assert.equal(r.status, 0, r.stderr);
  const pin = fs.readFileSync(path.join(REPO_ROOT, GOLDENS.renderPin.file));
  assert.equal(sha256(pin), GOLDENS.renderPin.sha256);
  assert.equal(pin.length, GOLDENS.renderPin.bytes);
  // Every tracked path the prompts name (refs are gitignored and skipped).
  for (const k of PATH_KEYS.filter((k) => k !== 'refsDir')) {
    assert.ok(fs.existsSync(path.join(REPO_ROOT, LANES55.paths[k])), `paths.${k} = ${LANES55.paths[k]} is missing`);
  }
  for (const l of LANES55.lanes) assert.ok(fs.existsSync(path.join(REPO_ROOT, LANES55.paths.briefDir, `${l.name}.md`)), `brief for ${l.id}`);
});

test('CLI: --out writes exactly what stdout prints; --check passes a fresh render and catches a hand edit', () => {
  const out = path.join(tmp, 'w55.gen.js');
  const printed = cli(['--lanes', LANES55_FILE]);
  assert.equal(printed.status, 0, printed.stderr);
  assert.equal(cli(['--lanes', LANES55_FILE, '--out', out]).status, 0);
  assert.equal(fs.readFileSync(out, 'utf8'), printed.stdout);
  assert.equal(printed.stdout, renderScript(copy(LANES55), { sourceName: 'wave55.lanes.json' }), 'deterministic');
  assert.equal(cli(['--lanes', LANES55_FILE, '--check', out]).status, 0);
  fs.writeFileSync(out, printed.stdout.replace('Never commit, checkout', 'Never commit'));
  const drift = cli(['--lanes', LANES55_FILE, '--check', out]);
  assert.equal(drift.status, 1);
  assert.match(drift.stderr, /DRIFT/);
});

test('validateLanes: refuses missing keys, wrong types, unknown profile, bad or duplicate lane ids and names', () => {
  assert.doesNotThrow(() => validateLanes(copy(LANES55)));
  const bad = [
    [(l) => { delete l.evidenceRun; }, /lacks "evidenceRun"/],
    [(l) => { l.wave = '55'; }, /"wave" must be integer/],
    [(l) => { l.windows = 'x'; }, /"windows" must be array/],
    [(l) => { l.profile = 'shared-tree-v1'; }, /unknown profile/],
    [(l) => { delete l.paths.cellsTool; }, /paths\.cellsTool/],
    [(l) => { l.seamFiles = [1]; }, /"seamFiles" must hold strings/],
    [(l) => { l.lanes = []; }, /no lanes/],
    [(l) => { l.lanes[1].id = 'X2'; }, /bad lane id/],
    [(l) => { l.lanes[1].id = 'L'; }, /bad lane id/],
    [(l) => { l.lanes[1].name = 'Bad_Name'; }, /bad lane name/],
    [(l) => { l.lanes[1].name = '-x'; }, /bad lane name/],
    [(l) => { l.lanes[1].id = 'L1'; }, /duplicate lane id L1/],
    // Skeptic round S5: values that used to render nonsense with exit 0.
    [(l) => { l.wave = -1; }, /"wave" must be 10\.\.9999/],
    [(l) => { l.wave = 5; }, /"wave" must be 10\.\.9999/],
    [(l) => { l.wave = 1e21; }, /"wave" must be 10\.\.9999/],
    [(l) => { l.evidenceRun = '/abs/runs/synth-final'; }, /"evidenceRun" must be a run id/],
    [(l) => { l.baseRun = ''; }, /"baseRun" is empty/],
    [(l) => { l.python = ''; }, /"python" is empty/],
    [(l) => { l.branch = 'a\nb'; }, /"branch" holds a control character/],
    [(l) => { l.buildTagline = 'a\u2028b'; }, /"buildTagline" holds a control character/],
    [(l) => { l.seamFiles = []; }, /"seamFiles" is empty/],
    [(l) => { l.windows = []; }, /"windows" is empty/],
    [(l) => { l.windows = ['']; }, /windows\[0\] is empty/],
    [(l) => { l.dependsOn = { L2: ['L1'] }; }, /unknown key "dependsOn"/],
    [(l) => { l.paths.extra = 'x'; }, /paths has unknown key "extra"/],
    [(l) => { l.lanes[0].after = 'L2'; }, /lane L1 has unknown key "after"/],
    [(l) => { l.paths.plan = '/abs/PLAN.md'; }, /paths\.plan must be a normal path relative to the tree root/],
    [(l) => { l.lanes[1].name = 'a--b'; }, /bad lane name/],
    [(l) => { l.lanes[1].name = 'a-'; }, /bad lane name/],
    // Verify round N4: each line-break character and the path check on its
    // own, and blank strings (they rendered "` -B <gate>`").
    [(l) => { l.buildTagline = 'a\u2029b'; }, /"buildTagline" holds a control character/],
    [(l) => { l.branch = 'a\u007fb'; }, /"branch" holds a control character/],
    [(l) => { l.paths.plan = 'a\nb'; }, /paths\.plan holds a control character/],
    [(l) => { l.python = '   '; }, /"python" is empty or blank/],
    [(l) => { l.windows = [' ']; }, /windows\[0\] is empty or blank/],
    [(l) => { l.paths.cellsTool = ' '; }, /paths\.cellsTool is empty or blank/],
    // Verify round N3: a path has one spelling (it decides the command shape).
    [(l) => { l.paths.cellsTool = './tools/titan/cells.mjs'; }, /paths\.cellsTool must be a normal path/],
    [(l) => { l.paths.cellsTool = 'tools/titan/results/../cells.mjs'; }, /paths\.cellsTool must be a normal path/],
    [(l) => { l.paths.geometryGate = 'tools//titan/geometry/gate.py'; }, /paths\.geometryGate must be a normal path/],
    [(l) => { l.paths.briefDir = 'tools/titan/'; }, /paths\.briefDir must be a normal path/],
    // Verify round N2: --residual-specs exists only on the shared gate.
    [(l) => { l.paths.residualSpecs = 'tools/titan/fixtures/x.py'; }, /residualSpecs needs a shared geometryGate/],
  ];
  for (const [edit, re] of bad) {
    const l = copy(LANES55);
    edit(l);
    assert.throws(() => validateLanes(l), re);
  }
  assert.doesNotThrow(() => validateLanes({ ...synthLanes(93), paths: { ...synthLanes(93).paths, residualSpecs: 'tools/titan/fixtures/x.py' } }), 'residualSpecs with the shared gate');
  assert.throws(() => validateLanes({ ...synthLanes(93), paths: { ...synthLanes(93).paths, residualSpecs: '../x.py' } }), /paths\.residualSpecs must be a normal path/);
  assert.doesNotThrow(() => validateLanes({ ...copy(LANES55), lanes: [{ id: 'L7a', name: 'x1' }] }), 'L7a is a lane id');
  // One lane is allowed and reads as one lane, not "one lanes".
  const solo = renderScript({ ...synthLanes(93), lanes: [{ id: 'L1', name: 'solo' }] });
  assert.ok(solo.includes('"laneCountWord":"one","lanesNoun":"lane"') && solo.includes('(one lane, each'), 'singular lane count');
});

test('lanes.schema.json: parses and lists the same required keys, types and path keys as the validator', () => {
  const schema = JSON.parse(fs.readFileSync(path.join(TITAN_DIR, 'wave-workflow', 'lanes.schema.json'), 'utf8'));
  assert.deepEqual(schema.required, Object.keys(REQUIRED));
  for (const [k, ty] of Object.entries(REQUIRED)) assert.equal(schema.properties[k].type, ty, k);
  assert.deepEqual(schema.properties.paths.required, PATH_KEYS);
  assert.deepEqual(Object.keys(schema.properties.paths.properties), [...PATH_KEYS, ...OPTIONAL_PATH_KEYS]);
  assert.deepEqual(schema.properties.profile.enum, ['own-worktree-v1']);
  // Same verdict on the same samples (skeptic round S4: the schema refused
  // "a--b" while the validator took it). A small evaluator for the subset of
  // JSON Schema the file uses; its patterns come from the tracked schema file.
  const typeOk = { integer: Number.isInteger, string: (v) => typeof v === 'string', array: Array.isArray, object: (v) => v !== null && typeof v === 'object' && !Array.isArray(v) };
  function schemaOk(sc, v) {
    if (sc.type && !typeOk[sc.type](v)) return false;
    if (sc.enum && !sc.enum.includes(v)) return false;
    if (sc.minimum !== undefined && v < sc.minimum) return false;
    if (sc.maximum !== undefined && v > sc.maximum) return false;
    if (sc.minLength !== undefined && v.length < sc.minLength) return false;
    if (sc.pattern && !new RegExp(sc.pattern, 'u').test(v)) return false;
    if (sc.minItems !== undefined && v.length < sc.minItems) return false;
    if (sc.items && !v.every((x) => schemaOk(sc.items, x))) return false;
    if (sc.required && !sc.required.every((k) => k in v)) return false;
    if (sc.additionalProperties === false && !Object.keys(v).every((k) => k in sc.properties)) return false;
    if (sc.properties) for (const [k, sub] of Object.entries(sc.properties)) if (k in v && !schemaOk(sub, v[k])) return false;
    return true;
  }
  const samples = [
    [(l) => l], [(l) => { l.lanes[0].id = 'L7a'; }], [(l) => { l.lanes[0].id = 'L7ab'; }], [(l) => { l.lanes[0].id = 'l7'; }],
    [(l) => { l.lanes[0].name = 'a--b'; }], [(l) => { l.lanes[0].name = 'a-'; }], [(l) => { l.lanes[0].name = '-a'; }],
    [(l) => { l.lanes[0].name = 'a-b-c9'; }], [(l) => { l.lanes[0].name = 'A'; }], [(l) => { l.wave = 9; }], [(l) => { l.wave = 10; }],
    [(l) => { l.wave = 10000; }], [(l) => { l.evidenceRun = 'a/b'; }], [(l) => { l.evidenceRun = '.hidden'; }], [(l) => { l.openRun = 'w-1.x_y'; }],
    [(l) => { l.python = ''; }], [(l) => { l.branch = 'a\tb'; }], [(l) => { l.windows = []; }], [(l) => { l.seamFiles = ['']; }],
    [(l) => { l.extra = 1; }], [(l) => { l.paths.extra = 'x'; }], [(l) => { l.lanes[0].x = 1; }], [(l) => { l.paths.plan = '/a'; }],
    [(l) => { l.lanes = []; }], [(l) => { l.lanes = [l.lanes[0]]; }], [(l) => { l.profile = 'x'; }], [(l) => { l.deliveryDecision = 'D\u2028'; }],
    // Verify round N3 / N4: blank strings, one spelling per path.
    [(l) => { l.python = '  '; }], [(l) => { l.windows = ['\t'.slice(1) + ' ']; }], [(l) => { l.branch = 'a\u007f'; }], [(l) => { l.buildTagline = '\u2029'; }],
    [(l) => { l.paths.plan = './a'; }], [(l) => { l.paths.plan = 'a//b'; }], [(l) => { l.paths.plan = 'a/../b'; }], [(l) => { l.paths.plan = 'a/..'; }],
    [(l) => { l.paths.plan = '..'; }], [(l) => { l.paths.plan = 'a/'; }], [(l) => { l.paths.plan = 'a/.b/c..'; }], [(l) => { l.paths.plan = ' '; }],
    [(l) => { l.paths.plan = 'a\nb'; }],
    // On the shared gate (synthetic base): an optional residualSpecs path.
    [(l) => Object.assign(l, synthLanes(93))], [(l) => { Object.assign(l, synthLanes(93)); l.paths.residualSpecs = 'tools/x.py'; }],
    [(l) => { Object.assign(l, synthLanes(93)); l.paths.residualSpecs = './x.py'; }], [(l) => { Object.assign(l, synthLanes(93)); l.paths.residualSpecs = ''; }],
  ];
  // Not comparable here, by design: a duplicate lane id and residualSpecs next
  // to a frozen gate (validator-only rules; JSON Schema cannot say them).
  for (const [edit] of samples) {
    const l = copy(LANES55);
    edit(l);
    let valid = true;
    try { validateLanes(l); } catch { valid = false; }
    assert.equal(schemaOk(schema, l), valid, `schema and validator disagree on ${edit.toString()}`);
  }
});

test('emitted script: a pure-literal meta, the phases it uses, no clock or randomness, no import, each prompt function once', () => {
  const text = renderScript(copy(LANES55));
  const metaEnd = text.indexOf('\n}\n') + 2;
  const meta = JSON.parse(text.slice('export const meta = '.length, metaEnd));  // JSON => a pure literal
  assert.deepEqual(meta.phases.map((p) => p.title), ['Build', 'Skeptics', 'Fix']);
  const used = new Set([...text.matchAll(/phase(?:\(|: )'([A-Za-z]+)'/g)].map((m) => m[1]));
  assert.deepEqual([...used].sort(), ['Build', 'Fix', 'Skeptics']);
  for (const banned of ['Date.now', 'new Date', 'Math.random', 'import ', 'require(', 'process.']) {
    assert.ok(!text.slice(metaEnd).includes(banned), `emitted script contains ${banned}`);
  }
  for (const fn of EMITTED) assert.equal(text.split(`function ${fn.name}(`).length - 1, 1, fn.name);
});

test('lane routing is by EXACT id: L1 never picks up L10 / L11 (the wave-52 v1 startsWith bug)', async () => {
  const lanes = synthLanes(91, ['L1', 'L10', 'L11']);
  const run = await runWorkflow(renderScript(lanes), { tree: '/T', head: 'H', sp: '/S', only: ['L1'] });
  const agents = run.calls.filter((c) => c.kind === 'agent');
  assert.deepEqual([...new Set(agents.map((c) => c.opts.label.split(':')[1].split('-')[0]))], ['L1']);
  const all = await runWorkflow(renderScript(lanes), { tree: '/T', head: 'H', sp: '/S' });
  for (const c of all.calls.filter((x) => x.kind === 'agent')) {
    const id = c.opts.label.split(':')[1].split('-')[0];
    const name = lanes.lanes.find((l) => l.id === id).name;
    assert.ok(c.prompt.includes(`lane ${id} (${name})`), `${c.opts.label} names its own lane`);
    for (const other of lanes.lanes.filter((l) => l.id !== id)) assert.ok(!c.prompt.includes(`(${other.name})`), `${c.opts.label} leaks ${other.id}`);
  }
});

test('rules: RESUME first, TREES: first line, patch: sha256 lines, STATUS last — per role, in its own worktree', () => {
  const C = configFromLanes(copy(LANES55));
  const X = { ...C, T: '/T', HEAD: 'H', SPD: '/S' };
  for (const role of ['build', 'skeptic', 'fix', 'reverify']) {
    const r = rules(X, role, 'L3');
    const numbered = [...r.matchAll(/^\(([0-9])\) /gm)].map((m) => m[1]);
    assert.deepEqual(numbered, ['0', '1', '2', '3', '4', '5', '6', '7', '8'], role);
    assert.match(r, /^\(0\) RESUME FIRST/m);
    assert.ok(r.includes(`write \`TREES: /S/wave55-${role}-L3\` as the FIRST line of /T/tools/titan/results/wave55-positioned-parent-slot/_note.md`), role);
    assert.ok(r.includes('one `patch: <name> sha256 <64 hex>` line per delivered patch'), role);
    assert.ok(r.includes('LAST the line `STATUS: COMPLETE` or `STATUS: PARTIAL — <what is left>`'), role);
    assert.ok(r.includes('lanes["L3-positioned-parent-slot"]'), role);
  }
});

test('CLI: usage refusals exit 2 (no --lanes, missing value, unknown flag, stray argument, --out with --check, bad file, plan mismatch)', () => {
  const synth = path.join(tmp, 'refuse.lanes.json');
  fs.writeFileSync(synth, JSON.stringify(synthLanes(93)));
  const badPlan = path.join(tmp, 'refuse.expectations.json');
  fs.writeFileSync(badPlan, JSON.stringify({ wave: 93, lanes: { 'L1-synthetic-lane-1': {} } }));
  const wrongWave = path.join(tmp, 'wrong-wave.expectations.json');
  fs.writeFileSync(wrongWave, JSON.stringify({ wave: 92, lanes: Object.fromEntries(synthLanes(93).lanes.map((l) => [`${l.id}-${l.name}`, {}])) }));
  const notJson = path.join(tmp, 'not.json');
  fs.writeFileSync(notJson, '{');
  const reversed = path.join(tmp, 'reversed.expectations.json');
  fs.writeFileSync(reversed, JSON.stringify({ wave: 93, lanes: Object.fromEntries(synthLanes(93).lanes.reverse().map((l) => [`${l.id}-${l.name}`, {}])) }));
  const newlineName = path.join(tmp, 'x\nlog("INJECTED")<!--.json');
  fs.writeFileSync(newlineName, JSON.stringify(synthLanes(93)));
  const cases = [
    [[], /--lanes <lanes.json> is required/],
    [['--lanes'], /--lanes given without a value/],
    [['--lanes', synth, '--bogus'], /unknown flag --bogus/],
    [['--lanes', synth, 'extra'], /unexpected argument extra/],
    [['--lanes', synth, '--out', path.join(tmp, 'a'), '--check', path.join(tmp, 'b')], /--out OR --check/],
    [['--lanes', notJson], /cannot read lanes file/],
    [['--lanes', synth, '--exp', badPlan], /differ from the lanes file/],
    [['--lanes', synth, '--exp', wrongWave], /plan is wave 92, lanes file is wave 93/],
    [['--lanes', synth, '--exp', badPlan, '--wave', '93'], /not both/],
    [['--lanes', synth, '--check', path.join(tmp, 'absent.js')], /cannot read --check file .*ENOENT/],
    // Skeptic round S2: an empty value is a usage error, never "flag absent".
    [['--lanes', ''], /--lanes given an empty value/],
    [['--lanes', synth, '--check', ''], /--check given an empty value/],
    [['--lanes', synth, '--exp', ''], /--exp given an empty value/],
    [['--lanes', synth, '--wave', ''], /--wave given an empty value/],
    [['--lanes', synth, '--out', ''], /--out given an empty value/],
    // Skeptic round S3: unreadable pin, unwritable --out, repeated flag.
    [['--lanes', synth, '--check', tmp], /cannot read --check file/],
    [['--lanes', synth, '--out', path.join(tmp, 'no-such-dir', 'x.js')], /cannot write --out file/],
    [['--lanes', synth, '--lanes', synth], /--lanes given more than once/],
    // Verify round N4: the repeat refusal holds for every value flag.
    [['--lanes', synth, '--out', path.join(tmp, 'r1'), '--out', path.join(tmp, 'r2')], /--out given more than once/],
    [['--lanes', synth, '--check', path.join(tmp, 'r1'), '--check', path.join(tmp, 'r2')], /--check given more than once/],
    [['--lanes', synth, '--wave', '93', '--wave', '93'], /--wave given more than once/],
    [['--lanes', synth, '--exp', badPlan, '--exp', badPlan], /--exp given more than once/],
    // Skeptic round S4: the cross-check is order-sensitive, as documented.
    [['--lanes', synth, '--exp', reversed], /differ from the lanes file/],
    // Skeptic round S6: a line break in the lanes file name is refused.
    [['--lanes', newlineName], /must be printable ASCII/],
  ];
  for (const [args, re] of cases) {
    const r = cli(args);
    assert.equal(r.status, 2, `${args.join(' ')} → ${r.status}: ${r.stderr}`);
    assert.match(r.stderr, re, args.join(' '));
    assert.ok(r.stderr.startsWith(USAGE), 'usage line first');
  }
  assert.throws(() => crossCheckPlan(synthLanes(93), { lanes: {} }), /differ/);
  assert.equal(fs.existsSync(path.join(tmp, 'no-such-dir')), false);
  assert.throws(() => renderScript(synthLanes(93), { sourceName: 'a\u2028b.json' }), /printable ASCII/);
});

test('CLI: launched through a symlink in os.tmpdir() with no arguments, exits 2 with the usage line', () => {
  const link = path.join(tmp, 'render-link.mjs');
  fs.symlinkSync(RENDER, link);
  const r = spawnSync(process.execPath, [link], { encoding: 'utf8' });
  assert.equal(r.status, 2);
  assert.ok(r.stderr.startsWith(USAGE), r.stderr);
});

test('forward use: a synthetic wave-97 lanes file and plan (--exp), rendered by the CLI and run under the stub, end to end', async () => {
  const lanes = synthLanes(97);
  const lf = path.join(tmp, 'w97.lanes.json');
  const ef = path.join(tmp, 'w97.expectations.json');
  const out = path.join(tmp, 'w97.gen.js');
  fs.writeFileSync(lf, JSON.stringify(lanes));
  // Every lane declares a probe (closing step: a lane without one owes no self-test and gets no command, see below).
  fs.writeFileSync(ef, JSON.stringify({ wave: 97, lanes: Object.fromEntries(lanes.lanes.map((l) => [`${l.id}-${l.name}`, { geometryProbes: [{ cmd: 'p' }] }])) }));
  const r = cli(['--lanes', lf, '--exp', ef, '--out', out]);
  assert.equal(r.status, 0, r.stderr);
  const run = await runWorkflow(fs.readFileSync(out, 'utf8'), { tree: '/T', head: 'H', sp: '/S' });
  assert.equal(run.meta.name, 'wave97-build');
  assert.match(run.meta.description, /^Wave 97 builders \(three lanes/);
  const agents = run.calls.filter((c) => c.kind === 'agent');
  assert.equal(agents.length, 12);
  const build = agents.find((c) => c.opts.label === 'build:L2-synthetic-lane-2').prompt;
  assert.ok(build.includes('of wave 97 of the Style-Converter applier campaign — three lanes, each a synthetic target.'));
  assert.ok(build.includes(`/T/tools/titan/results/wave97-synthetic-lane-2/_note.md`));
  assert.ok(build.includes(`/S/wave97-build-L2`));
  assert.ok(build.includes(['', 'T', 'tools', 'titan', 'runs', lanes.evidenceRun, 'sections'].join('/')));
  // The SHARED tools' command shape (skeptic round S1): gate.py gets the plan
  // by --exp, cells.mjs gets the lookup subcommand. Tests 17 / 18 run them.
  assert.ok(build.includes('python3 -B /T/tools/titan/geometry/gate.py wave96-final --exp /T/tools/titan/results/wave97-plan/expectations.json --base wave96-open --lanes L2 --self-test'));
  const skeptic = agents.find((c) => c.opts.label === 'skeptic:L2').prompt;
  assert.ok(skeptic.includes("`node /T/tools/titan/cells.mjs lookup '<terms>' wave96-final`"));
  assert.deepEqual(run.result.lanes.map((l) => l.id), ['L1', 'L2', 'L10']);
  // Verify round N3: each reader's shape follows ITS OWN path — one frozen and
  // one shared reader in the same lanes file. Verify round N2: an optional
  // paths.residualSpecs adds --residual-specs to the shared gate command.
  const frozenCells = 'tools/titan/results/wave96-gate/cells.mjs';
  const frozenGate = 'tools/titan/results/wave97-plan/geometry-gate.py';
  const mixes = [
    [{ cellsTool: frozenCells, residualSpecs: 'tools/titan/fixtures/s.py' },
      'python3 -B /T/tools/titan/geometry/gate.py wave96-final --exp /T/tools/titan/results/wave97-plan/expectations.json --residual-specs /T/tools/titan/fixtures/s.py --base wave96-open --lanes L1 --self-test',
      `\`node /T/${frozenCells} '<terms>' wave96-final\``],
    [{ geometryGate: frozenGate },
      `python3 -B /T/${frozenGate} wave96-final --base wave96-open --lanes L1 --self-test`,
      "`node /T/tools/titan/cells.mjs lookup '<terms>' wave96-final`"],
  ];
  for (const [paths, gateCmd, cellsCmd] of mixes) {
    const mixed = await runWorkflow(renderScript({ ...lanes, paths: { ...lanes.paths, ...paths } }), { tree: '/T', head: 'H', sp: '/S', only: ['L1'] });
    const p = Object.fromEntries(mixed.calls.filter((c) => c.kind === 'agent').map((c) => [c.opts.label.split(':')[0], c.prompt]));
    assert.ok(p.build.includes(gateCmd), `gate command for ${JSON.stringify(paths)}`);
    assert.ok(p.skeptic.includes(cellsCmd), `cells command for ${JSON.stringify(paths)}`);
  }
});

test('no stale wave literal: a made-up wave-61 render names no wave but 61 and its declared runs (60), and no "seven"', async () => {
  const lanes = synthLanes(61, ['L1', 'L2', 'L3', 'L4']);
  const text = renderScript(lanes);
  const run = await runWorkflow(text, { tree: '/T', head: 'H', sp: '/S' });
  const prompts = run.calls.filter((c) => c.kind === 'agent').map((c) => c.prompt).join('\n');
  const allowed = new Set(['61', '60']);
  for (const [where, body] of [['script', text], ['prompts', prompts], ['meta', JSON.stringify(run.meta)]]) {
    const stray = [...waveNumbers(body)].filter((n) => !allowed.has(n));
    assert.deepEqual(stray, [], `${where} names wave(s) ${stray.join(', ')}`);
  }
  assert.ok(!/\bseven\b/.test(prompts + text), 'the lane count word follows the lanes file');
  assert.ok(prompts.includes('four lanes'));
  assert.ok(!prompts.includes('0d0d3a3d') && !prompts.includes('9b5435e5'), 'no wave-55 sha');
  // Every wave-55 value (branch, dev sha, runs, interpreter, decision id,
  // tagline, each window, each seam file, each path, each lane name) is absent,
  // and every synthetic value is present (skeptic round S4: D18, the branch,
  // the windows and the seam files could be hard-coded back unnoticed).
  const all = `${text}\n${prompts}\n${JSON.stringify(run.meta)}`;
  // Lane names in their "(name)" form: "instruments" is also a rule-text word.
  const values = (l) => [l.branch, l.devBase, l.evidenceRun, l.baseRun, l.openRun, l.python, l.deliveryDecision, l.buildTagline,
    ...l.windows, ...l.seamFiles, ...Object.values(l.paths), ...l.lanes.map((x) => `(${x.name})`)];
  for (const v of values(LANES55)) assert.ok(!all.includes(v), `wave-55 value leaks into a wave-61 render: ${v}`);
  for (const v of values(lanes)) assert.ok(prompts.includes(v) || JSON.stringify(run.meta).includes(v), `wave-61 value missing from the prompts / meta: ${v}`);
  assert.ok(prompts.includes("this wave's windows: the synthetic arm, W-S2)"));
  assert.ok(prompts.includes('never edited directly (tools/titan/synthetic-seam.mjs, apps/synthetic/Seam.kt)'));
  assert.ok(run.meta.description.includes('per PLAN §0 D1)'));
});

test('no wave literal on a code line of render.mjs or prompts.mjs (comments only)', () => {
  for (const file of [RENDER, PROMPTS]) {
    const hits = fs.readFileSync(file, 'utf8').split('\n')
      .map((line, i) => [i + 1, line])
      .filter(([, line]) => /wave[0-9]{2}/.test(line) && !line.trim().startsWith('//'));
    assert.deepEqual(hits, [], `${path.basename(file)}: ${hits.map(([n, l]) => `${n}: ${l.trim()}`).join(' | ')}`);
  }
});

test('prompts.mjs is pure and self-contained: no import, no process, no console; emitted functions run with no module scope', () => {
  const src = fs.readFileSync(PROMPTS, 'utf8');
  const code = src.split('\n').filter((l) => !l.trim().startsWith('//')).join('\n');
  for (const banned of ['import ', 'require(', 'process.', 'console.']) assert.ok(!code.includes(banned), `prompts.mjs uses ${banned}`);
  // Re-create the emitted functions from their source alone (as the generated
  // script does) and call one: a reference to module scope would throw here.
  const make = new Function(`${EMITTED.map((f) => f.toString()).join('\n')}\nreturn { buildPrompt };`);
  const C = configFromLanes(synthLanes(71));
  const p = make().buildPrompt({ ...C, T: '/T', HEAD: 'H', SPD: '/S' }, 'L1');
  assert.ok(p.startsWith('You are builder lane L1 (synthetic-lane-1) of wave 71'));
});

// Tests 17 / 18 (skeptic round S1): the commands a future wave's lanes are
// told to run, rendered for the SHARED readers, are accepted by those readers.
// Each runs the command verbatim with no runs root, so the reader gets past
// its usage check and refuses only on the missing run — never on its command
// shape. args.tree is a throwaway tree in os.tmpdir() whose
// tools/titan/geometry and tools/titan/cells.mjs are links to THIS tree's
// shared readers (both resolve their imports through the link) and which
// holds the synthetic plan at the lanes file's own relative path (paths are
// one normal spelling, verify round N3, so the plan cannot be reached by "..").
function renderedCommand(prompt, start, end) {
  const i = prompt.indexOf(start);
  assert.ok(i >= 0, `no ${start} in the prompt`);
  return prompt.slice(i, prompt.indexOf(end, i)).split(' ').map((w) => w.replace(/^'|'$/g, ''));
}
// The synthetic plan is one the shared gate ACCEPTS (verify round N1: its
// plan check runs before the run lookup and wants a pinned "interpreter"):
// the lanes the lanes file names, no probes, the interpreter the lanes use.
const SHARED98 = synthLanes(98);
const TREE98 = path.join(tmp, 'tree98');
async function sharedToolPrompts() {
  const lanes = copy(SHARED98);
  lanes.paths.residualSpecs = 'tools/titan/fixtures/synthetic-residual-specs.py';
  if (!fs.existsSync(TREE98)) {
    const planFile = path.join(TREE98, lanes.paths.expectations);
    fs.mkdirSync(path.dirname(planFile), { recursive: true });
    fs.writeFileSync(planFile, JSON.stringify({ wave: 98, interpreter: lanes.python, lanes: Object.fromEntries(lanes.lanes.map((l) => [`${l.id}-${l.name}`, {}])) }));
    fs.symlinkSync(path.join(TITAN_DIR, 'geometry'), path.join(TREE98, lanes.paths.geometryGate, '..'));
    fs.symlinkSync(path.join(TITAN_DIR, 'cells.mjs'), path.join(TREE98, lanes.paths.cellsTool));
  }
  const run = await runWorkflow(renderScript(lanes), { tree: TREE98, head: 'H', sp: '/S', only: ['L1'] });
  return Object.fromEntries(run.calls.filter((c) => c.kind === 'agent').map((c) => [c.opts.label.split(':')[0], c.prompt]));
}
const noRunsEnv = () => { const e = { ...process.env }; delete e.TITAN_RUNS_ROOT; delete e.TITAN_TREE_ROOT; return e; };

test('forward use: the rendered skeptic cells command is accepted by the shared cells.mjs (refuses only the missing run)', async () => {
  const argv = renderedCommand((await sharedToolPrompts()).skeptic, `node ${path.join(TREE98, 'tools/titan/cells.mjs')} `, '`');
  assert.deepEqual([argv[0], argv[1], argv[2], argv[3]], ['node', path.join(TREE98, 'tools/titan/cells.mjs'), 'lookup', '<terms>']);
  const r = spawnSync(process.execPath, argv.slice(1), { encoding: 'utf8', env: noRunsEnv(), cwd: tmp });
  assert.equal(r.status, 2, r.stderr);
  assert.doesNotMatch(r.stderr, /unknown subcommand/);
  assert.match(r.stderr, new RegExp(`no run dir with sections/ for "${argv[4]}"`));
});

test('forward use: the rendered geometry self-test command is accepted by the shared gate.py (refuses only the missing run)', async (t) => {
  const py = pythonOrSkip(t, { modules: [] });
  if (!py) return;
  const argv = renderedCommand((await sharedToolPrompts()).build, 'python3 -B ', '`');
  assert.deepEqual(argv.slice(0, 6), ['python3', '-B', path.join(TREE98, 'tools/titan/geometry/gate.py'), SHARED98.evidenceRun, '--exp', path.join(TREE98, SHARED98.paths.expectations)]);
  assert.ok(argv.includes('--self-test') && argv.includes('--lanes') && argv.includes('--residual-specs'));
  const r = spawnSync(py, argv.slice(1), { encoding: 'utf8', env: noRunsEnv(), cwd: tmp });
  // gate.py prints its recorded refusals on stdout, usage refusals on stderr.
  // Getting to the base lookup means the gate parsed every flag (an unknown
  // one is a bare usage line) and accepted the plan; the base is the first
  // run it resolves, and no runs root is set, so that is the one refusal.
  assert.equal(r.status, 2, `${r.stdout}${r.stderr}`);
  assert.equal(r.stderr, '', 'no usage or plan refusal');
  assert.ok(r.stdout.startsWith(`REFUSED — --base ${SHARED98.baseRun} has no sections/ directory`), r.stdout);
});

test('documented difference (skeptic round S7): a tree path holding "You are builder lane" is kept by the render, rewritten by the frozen copy', async () => {
  const args = { tree: '/You are builder lane/x', head: 'H', sp: '/S', only: ['L1'] };
  const frozen = await runWorkflow(frozenSource(), copy(args));
  const rendered = await runWorkflow(renderScript(copy(LANES55)), copy(args));
  const phrase = 'You are builder lane';
  const swap = { skeptic: 'You are the skeptic of', fix: 'You are the fix lane of', reverify: 'You are the re-verifier of' };
  assert.equal(rendered.calls.length, frozen.calls.length);
  for (let k = 0; k < frozen.calls.length; k++) {
    const f = frozen.calls[k];
    const g = rendered.calls[k];
    const role = f.kind === 'agent' ? f.opts.label.split(':')[0] : null;
    if (!swap[role]) { assert.equal(JSON.stringify(g), JSON.stringify(f), `call #${k}`); continue; }
    // The ONLY difference: the frozen .replace() hit the first phrase inside
    // the rules text (which starts "HARD RULES — shared tree <tree>").
    const j = g.prompt.indexOf(phrase, g.prompt.indexOf('HARD RULES — shared tree '));
    assert.notEqual(g.prompt, f.prompt, `${f.opts.label} differs`);
    assert.equal(g.prompt.slice(0, j) + swap[role] + g.prompt.slice(j + phrase.length), f.prompt, f.opts.label);
    assert.ok(g.prompt.includes(`HARD RULES — shared tree ${args.tree}, `), `${f.opts.label}: render keeps the tree path`);
  }
});

// ── closing step: a lane with NO geometry probe (cross/forward-use-chain-2.md N2) ─────────────────────────────────
// The gate refuses "0 keys in scope" (exit 2) for a lane without a probe, so rule (4) must not order that lane to get
// exit 0 from a self-test. With a plan (--exp / --wave) the render names those lanes; their clause becomes one sentence.
const NO_PROBE = (exp, key) => `this lane declares no geometry probe (${exp} lanes["${key}"].geometryProbes is empty), so it owes no geometry self-test.`;

test('no-geometry lanes: a lane without probes gets the one sentence and no self-test command in every role; a lane with probes keeps its text byte for byte', async () => {
  const lanes = synthLanes(93);
  const lf = path.join(tmp, 'w93.lanes.json');
  const ef = path.join(tmp, 'w93.expectations.json');
  fs.writeFileSync(lf, JSON.stringify(lanes));
  // L1 has a probe; L2's key is absent; L10's list is empty
  const planLanes = { 'L1-synthetic-lane-1': { geometryProbes: [{ cmd: 'p' }] }, 'L2-synthetic-lane-2': {}, 'L10-synthetic-lane-3': { geometryProbes: [] } };
  fs.writeFileSync(ef, JSON.stringify({ wave: 93, lanes: planLanes }));
  assert.deepEqual(noProbeLanes(lanes, { lanes: planLanes }), ['L2', 'L10']);
  assert.deepEqual(noProbeLanes(lanes, null), []);
  assert.deepEqual(noProbeLanes(lanes, { lanes: { ...planLanes, 'L2-synthetic-lane-2': { geometryProbes: null } } }), ['L2', 'L10']);
  assert.deepEqual(noProbeLanes(lanes, { lanes: { ...planLanes, 'L10-synthetic-lane-3': { geometryProbes: 'x' } } }), ['L2']);
  const out = path.join(tmp, 'w93.gen.js');
  const r = cli(['--lanes', lf, '--exp', ef, '--out', out]);
  assert.equal(r.status, 0, r.stderr);
  const text = fs.readFileSync(out, 'utf8');
  assert.match(text, /^const C = .*"noGeometryProbe":\["L2","L10"\]\}$/m);
  const policy = { skeptic: () => ({ mustFixBeforeGate: true, defects: [{ severity: 'major' }] }) };
  const withPlan = await runWorkflow(text, { tree: '/T', head: 'H', sp: '/S' }, policy);
  const noPlan = await runWorkflow(renderScript(lanes), { tree: '/T', head: 'H', sp: '/S' }, policy);
  assert.doesNotMatch(renderScript(lanes).split('\n').find((l) => l.startsWith('const C = ')), /noGeometryProbe/, 'no plan: the config is as before');
  const byLabel = (run) => Object.fromEntries(run.calls.filter((c) => c.kind === 'agent').map((c) => [c.opts.label, c.prompt]));
  const P = byLabel(withPlan), Q = byLabel(noPlan);
  assert.deepEqual(Object.keys(P), Object.keys(Q));
  const exp = '/T/tools/titan/results/wave93-plan/expectations.json';
  let seen = 0;
  for (const [label, prompt] of Object.entries(P)) {
    const id = label.split(':')[1].split('-')[0];
    if (!prompt.includes('HARD RULES')) continue;
    seen += 1;
    if (id === 'L1') {
      // a lane with probes: the prompt is the no-plan render's, byte for byte, self-test command included
      assert.equal(prompt, Q[label], label);
      assert.ok(prompt.includes(`python3 -B /T/tools/titan/geometry/gate.py wave92-final --exp ${exp} --base wave92-open --lanes L1 --self-test`), label);
    } else {
      const key = `${id}-${lanes.lanes.find((l) => l.id === id).name}`;
      assert.ok(prompt.includes(`hidden; ${NO_PROBE(exp, key)} LOOK AT THE PNGS`), `${label}: the sentence in rule (4)`);
      assert.doesNotMatch(prompt, /gate\.py|--self-test|every GATING key FAILS today/, label);
      // nothing else moved: the no-plan prompt with its clause swapped for the sentence is this prompt
      const clause = Q[label].slice(Q[label].indexOf("re-run your lane's geometry probe(s)"), Q[label].indexOf(' LOOK AT THE PNGS'));
      assert.equal(Q[label].replace(clause, NO_PROBE(exp, key)), prompt, label);
    }
  }
  assert.equal(seen, 12, 'build / skeptic / fix / reverify of three lanes carry the rules');
});

// Every self-test command the render DOES write for this plan runs and exits 0: a temp tree holding COPIES of the
// shared gate (so its own root is that tree, never one with refs), the plan with one lane's CONTROL-only probe and one
// lane without probes, and the two runs it names.
test('no-geometry lanes: every geometry self-test command rendered for a plan with a probe-less lane exits 0 when run', async (t) => {
  const py = pythonOrSkip(t, { modules: [] });
  if (!py) return;
  const lanes = { ...synthLanes(94, ['L1', 'L2']), python: py };
  const tree = fs.mkdtempSync(path.join(tmp, 'tree94-'));
  const skip = (src) => !src.split(path.sep).includes('__pycache__');
  fs.cpSync(path.join(TITAN_DIR, 'geometry'), path.join(tree, 'tools', 'titan', 'geometry'), { recursive: true, filter: skip });
  fs.copyFileSync(path.join(TITAN_DIR, 'gate_common.py'), path.join(tree, 'tools', 'titan', 'gate_common.py'));
  for (const r of [lanes.evidenceRun, lanes.baseRun]) fs.mkdirSync(path.join(tree, 'tools', 'titan', 'runs', r, 'sections', 'css-a'), { recursive: true });
  fs.mkdirSync(path.join(tree, 'probes'), { recursive: true });
  fs.writeFileSync(path.join(tree, 'probes', 'l1.geometry.py'), "print('CTRL web → GEOMETRY OK')\n");
  const plan = { wave: 94, base: lanes.baseRun, interpreter: `${py} -B`, lanes: {
    'L1-synthetic-lane-1': { geometryProbes: [{ cmd: `${py} -B probes/l1.geometry.py <run>`, expect: { 'CTRL web': '→ GEOMETRY OK' }, keyCells: { 'CTRL web': 'css-a/a1.html web' } }] },
    'L2-synthetic-lane-2': { geometryProbes: [] } } };
  const planFile = path.join(tree, lanes.paths.expectations);
  fs.mkdirSync(path.dirname(planFile), { recursive: true });
  fs.writeFileSync(planFile, JSON.stringify(plan));
  const run = await runWorkflow(renderScript(lanes, { plan }), { tree, head: 'H', sp: '/S' });
  const builds = Object.fromEntries(run.calls.filter((c) => c.kind === 'agent' && c.opts.label.startsWith('build:')).map((c) => [c.opts.label.split(':')[1].split('-')[0], c.prompt]));
  assert.deepEqual(Object.keys(builds), ['L1', 'L2']);
  assert.ok(!builds.L2.includes('gate.py') && builds.L2.includes('so it owes no geometry self-test.'));
  let ran = 0;
  for (const prompt of Object.values(builds)) {
    if (!prompt.includes('--self-test')) continue;
    const argv = renderedCommand(prompt, `${py} -B `, '`');
    assert.equal(argv[2], path.join(tree, 'tools', 'titan', 'geometry', 'gate.py'));
    const env = { ...noRunsEnv(), TITAN_TREE_ROOT: tree, TITAN_RUNS_ROOT: path.join(tree, 'tools', 'titan', 'runs'), PYTHONDONTWRITEBYTECODE: '1' };
    const r = spawnSync(py, argv.slice(1), { encoding: 'utf8', env, cwd: tmp });
    assert.equal(r.status, 0, `${argv.join(' ')}\n${r.stdout}${r.stderr}`);
    assert.match(r.stdout, /CTRL web +PASS/);
    ran += 1;
  }
  assert.equal(ran, 1, 'one lane has a probe: one command rendered and run');
  // the lane WITHOUT a probe, if it were still told to self-test, would get exit 2 (the defect this step removes)
  const env = { ...noRunsEnv(), TITAN_TREE_ROOT: tree, TITAN_RUNS_ROOT: path.join(tree, 'tools', 'titan', 'runs'), PYTHONDONTWRITEBYTECODE: '1' };
  const old = spawnSync(py, ['-B', path.join(tree, 'tools', 'titan', 'geometry', 'gate.py'), lanes.evidenceRun, '--exp', planFile, '--base', lanes.baseRun, '--lanes', 'L2', '--self-test'], { encoding: 'utf8', env, cwd: tmp });
  assert.equal(old.status, 2, old.stdout + old.stderr);
  assert.match(old.stdout, /REFUSED — 0 keys in scope \(lanes L2/);
});
