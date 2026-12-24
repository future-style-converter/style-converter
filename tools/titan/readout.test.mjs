// tools/titan/readout.test.mjs — pins for the gate read-out (readout.mjs / readout-lib.mjs).
//
// Kinds (CONTRACT §2 Tests): unit tests on the pure library and the CLI's
// refusals; two committed-record goldens that run on CI (the wave-55
// prediction terms, and the wave-55 per-wave tools table against the tracked
// final55-analysis.sh); two end-to-end runs of a synthetic wave 97 that drive
// every shared reader through the DEFAULT tools table (CI); and three
// local-run goldens that replay the wave-55 opening and closing read-outs
// into a mirrored cwd and compare the records byte for byte.
//
// The test list is STATIC: every test is a top-level test() registered here.
// No code line spells a gate run's path; wave-55 run ids are read from the
// fixture data file (fixtures/readout/wave55.readout.json).
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { TITAN_DIR, REPO_ROOT, UsageError, requireSharp, resolveRun } from './gate-common.mjs';
import { localRunOrSkip, localTreeOrSkip, pythonOrSkip } from './gate-testkit.mjs';
import {
  DEFAULT_TOOLS, STEP_IDS, steps, fill, render, predictionTerms, geoR6, pyTruthy, sectionStatusText, cutBytes,
  grepHeadCut, tailCut, wcL, finalVerdict, worstExit, runRefusal, templateProblem,
  spawnExit, isDecimal, censusBlindCells, formatPrint, SUMMARY, countedExit, openVerdictLine, runnerProblem,
  probeVerdict, PROBE_STAGES, PROBE_AB_THRESHOLD, VALUE_KEYS, TOKEN_KEYS,
  GEOMETRY_NA_LINE, planGeometryKeys, geometryApplicability,
} from './readout-lib.mjs';
import { parseArgs, checkData, prepare, USAGE } from './readout.mjs';

const CLI = fileURLToPath(new URL('./readout.mjs', import.meta.url));
const FIX = path.join(TITAN_DIR, 'fixtures', 'readout');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const W55 = path.join(FIX, 'wave55.readout.json');
const W55_FROZEN = path.join(FIX, 'wave55.frozen.readout.json');
const D55 = JSON.parse(fs.readFileSync(W55, 'utf8'));
const G55 = D55.gateDir;                               // tools/titan/results/wave55-gate (from the fixture)
const tmpRoot = fs.mkdtempSync(path.join(os.tmpdir(), 'readout-test-'));
let seq = 0;
// The scratch tree goes when the file is done (not a test: the test list is unchanged).
after(() => fs.rmSync(tmpRoot, { recursive: true, force: true }));
const fresh = (label) => { const d = path.join(tmpRoot, `${label}-${seq++}`); fs.mkdirSync(d, { recursive: true }); return d; };
const cli = (args, { cwd = REPO_ROOT, env = process.env } = {}) => spawnSync(process.execPath, [CLI, ...args], { cwd, env, encoding: 'utf8' });
// An environment with no runs or tree fallback, so a synthetic test reads only what it built.
const bareEnv = () => { const e = { ...process.env }; delete e.TITAN_RUNS_ROOT; delete e.TITAN_TREE_ROOT; return e; };
const throwsUsage = (fn, re) => assert.throws(fn, (e) => e instanceof UsageError && re.test(e.message));

// ---------------------------------------------------------------------------
// The synthetic world: runs, refs, a wave-97 plan, a wave-97 data file.
// Two tests (t0, t1) in one section; t1 ios goes f → P between open and final
// with a changed capture that the plan names as a carrier, so every reader
// has something to read and the read-out HOLDS.
const sharp = requireSharp();
async function png(file, rgb) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  await sharp({ create: { width: 8, height: 8, channels: 3, background: { r: rgb[0], g: rgb[1], b: rgb[2] } } }).png().toFile(file);
}
const SEC = 'css-sx';
const TESTS = ['t0', 't1'];
const DIRS = { web: 'screenshots', ios: 'ios-screenshots', android: 'android-screenshots' };
async function makeRun(runsRoot, name, cells, { status = 'OK attempt=1 web=2/2 android=2/2 ios=2/2 ', driver = true } = {}) {
  const sdir = path.join(runsRoot, name, 'sections', SEC);
  fs.mkdirSync(sdir, { recursive: true });
  fs.writeFileSync(path.join(sdir, 'tests.list'), TESTS.map(t => `css/${SEC}/${t}.html`).join('\n') + '\n');
  const results = {};
  for (const t of TESTS) {
    const diffs = {};
    for (const pf of Object.keys(DIRS)) {
      const [ssim, pass, rgb] = cells[`${t} ${pf}`] || [0.99, true, [40, 90, 200]];
      diffs[`${pf}-ref`] = { ssim, wptPass: pass };
      await png(path.join(sdir, DIRS[pf], `wpt__${SEC}__${t}.png`), rgb);
    }
    results[`css/${SEC}/${t}.html`] = { browserRef: { path: `tools/wpt/refs/r/${SEC}/${t}.png`, diffs } };
  }
  fs.writeFileSync(path.join(sdir, 'manifest.json'), JSON.stringify({ wpt: { results } }));
  if (driver) {
    fs.mkdirSync(path.join(runsRoot, name, 'gate-driver'), { recursive: true });
    fs.writeFileSync(path.join(runsRoot, name, 'gate-driver', `${SEC}.status`), `${status}\n`);
  }
  return path.join(runsRoot, name);
}
const WORLD = fresh('world');
const RUNS = path.join(WORLD, 'runs');
const TREE = path.join(WORLD, 'tree');
for (const t of TESTS) await png(path.join(TREE, 'tools', 'wpt', 'refs', 'r', SEC, `${t}.png`), [40, 90, 200]);
const GAIN = { 't1 ios': [0.97, true, [60, 120, 230]] };
await makeRun(RUNS, 'synth-prev', { 't1 ios': [0.9, false, [40, 90, 200]] });
await makeRun(RUNS, 'synth-open', { 't1 ios': [0.9, false, [40, 90, 200]] });
await makeRun(RUNS, 'synth-final', GAIN);
await makeRun(RUNS, 'synth-probe', GAIN);
await makeRun(RUNS, 'synth-partial', {}, { driver: false });
const PLAN97 = {
  wave: 97, base: 'synth-open',
  expected: { lost: [], unmeasuredNow: [], newlyMeasured: [] },
  // One geometry key (closing step): a plan with no key and no geometryGate.notApplicable is inconsistent (refused).
  lanes: { 'L1-synth': { predictions: [{ cell: `${SEC}/t1.html ios`, to: 'P', confidence: 'MED', units: ['U1'] }], mustNotMove: [`${SEC}/t0.html web`], revertUnits: { U1: { captures: { ios: [`wpt__${SEC}__t1`] } } },
    geometryProbes: [{ cmd: 'python3 -B probe.py <run>', expect: { 'K t1 ios': 'GEOMETRY OK' }, keyCells: { 'K t1 ios': `${SEC}/t1.html ios` } }] } },
  unionCaptureCarriers: { web: [], ios: [`wpt__${SEC}__t1`], android: [] },
  unionWireCarriers: [],
  probeRun: { sections: [SEC] },
  probeDecisions: { reverted: [], looks: [] },
};
const PLAN_DIR = path.join(WORLD, 'plan97');
fs.mkdirSync(PLAN_DIR, { recursive: true });
const PLAN_FILE = path.join(PLAN_DIR, 'expectations.json');
fs.writeFileSync(PLAN_FILE, JSON.stringify(PLAN97, null, 1));
fs.writeFileSync(path.join(PLAN_DIR, 'watchlist.txt'), `${SEC}/t1.html ios\n`);
const DATA97 = {
  gateDir: 'g97',
  open: { prev: 'synth-prev', cur: 'synth-open', band: '0.005' },
  final: { cur: 'synth-final', band: '0.005', probeRun: 'synth-probe', abThreshold: '0.002' },
};
const writeJson = (dir, name, obj) => { const f = path.join(dir, name); fs.writeFileSync(f, JSON.stringify(obj, null, 1)); return f; };
const DATA_FILE = writeJson(WORLD, 'readout97.json', DATA97);
const GEO97 = writeJson(WORLD, 'geo97.json', { run: 'synth-final', base: 'synth-open', rows: [], gatingFail: [], gatingUnmeasured: [] });
const common97 = ['--runs-root', RUNS, '--tree-root', TREE];

// ---------------------------------------------------------------------------
// Unit tests: the CLI's argument and data rules.

test('parseArgs: a flag twice, an empty or missing value, the other kind\'s flag, an unknown flag are refused', () => {
  const base = ['final', '--data', 'd.json', '--wave', '55'];
  throwsUsage(() => parseArgs([...base, '--out', 'a', '--out', 'b']), /--out given more than once/);
  throwsUsage(() => parseArgs([...base, '--out', '']), /--out given an empty value/);
  throwsUsage(() => parseArgs([...base, '--out']), /--out given without a value/);
  throwsUsage(() => parseArgs([...base, '--out', '--print']), /--out given without a value/);
  throwsUsage(() => parseArgs([...base, '--no-plan']), /--no-plan is not a flag of "readout final"/);
  throwsUsage(() => parseArgs(['open', '--data', 'd.json', '--wave', '54', '--score', 's.json']), /--score is not a flag of "readout open"/);
  throwsUsage(() => parseArgs([...base, '--frobnicate']), /unknown flag --frobnicate/);
  throwsUsage(() => parseArgs([...base, 'extra']), /unexpected argument/);
  assert.deepEqual(parseArgs([...base, '--print']).flags, { '--data': 'd.json', '--wave': '55', '--print': true });
});

test('parseArgs: one kind, one plan, and --data are required', () => {
  throwsUsage(() => parseArgs(['--data', 'd.json', '--wave', '55']), /no read-out kind/);
  throwsUsage(() => parseArgs(['middle', '--data', 'd.json']), /unknown read-out kind "middle"/);
  throwsUsage(() => parseArgs(['final', 'open', '--data', 'd.json', '--wave', '55']), /one read-out kind/);
  throwsUsage(() => parseArgs(['final', '--wave', '55']), /--data <readout.json> is required/);
  throwsUsage(() => parseArgs(['final', '--data', 'd.json']), /no plan named/);
  throwsUsage(() => parseArgs(['final', '--data', 'd.json', '--wave', '55', '--exp', 'e.json']), /give one of --exp \/ --wave/);
  throwsUsage(() => parseArgs(['open', '--data', 'd.json', '--wave', '54', '--no-plan']), /give one of --exp \/ --wave \/ --no-plan/);
  assert.equal(parseArgs(['open', '--data', 'd.json', '--no-plan']).kind, 'open');
});

test('checkData: the data file is checked as a whole (keys, types, args steps, tools templates)', () => {
  const ok = { gateDir: 'g', final: { cur: 'c', band: '0.005' } };
  assert.equal(checkData(ok, 'final', 'f').tools.adjudicate, DEFAULT_TOOLS.final.adjudicate);
  const bad = (d, kind, re) => throwsUsage(() => checkData(d, kind, 'f'), re);
  bad([], 'final', /not a JSON object/);
  bad({ ...ok, extra: 1 }, 'final', /unknown key "extra"/);
  bad({ final: ok.final }, 'final', /"gateDir" must be/);
  bad({ gateDir: 'g' }, 'final', /no "final" object/);
  bad({ gateDir: 'g', final: { cur: 'c' } }, 'final', /final.band is required/);
  bad({ gateDir: 'g', final: { cur: 'c', band: 5 } }, 'final', /final.band must be a non-empty string/);
  bad({ gateDir: 'g', final: { ...ok.final, typo: 'x' } }, 'final', /final: unknown key "typo"/);
  bad({ gateDir: 'g', final: { ...ok.final, args: { nope: [] } } }, 'final', /unknown step "nope"/);
  bad({ gateDir: 'g', final: { ...ok.final, args: { adjudicate: [''] } } }, 'final', /array of non-empty strings/);
  bad({ ...ok, tools: { final: { adjudicate: { run: 'perl', tool: 'x', args: [] } } } }, 'final', /run must be "node" or "python"/);
  bad({ ...ok, tools: { final: { nope: { lib: 'censusRun' } } } }, 'final', /unknown step "nope"/);
  bad({ ...ok, tools: { middle: {} } }, 'final', /unknown read-out kind "middle"/);
  assert.equal(checkData({ ...ok, _comment: 'x', final: { ...ok.final, _why: 'y' } }, 'final', 'f').sec.cur, 'c');
  assert.match(templateProblem({ lib: 'nope' }), /unknown lib/);
  assert.match(templateProblem({ run: 'node', tool: 't', args: [1] }), /args must be an array of strings/);
  assert.match(templateProblem({ run: 'node', tool: 't', args: [], merge: 'yes' }), /merge must be a boolean/);
  assert.match(templateProblem({ run: 'node', tool: 't', args: [], stray: 1 }), /unknown key/);
  assert.equal(templateProblem(DEFAULT_TOOLS.final.sheets), null);
});

test('predictionTerms: final55-analysis.gen.py\'s rule (non-corpus out, unique full paths, sorted, .html dropped)', () => {
  const exp = { lanes: {
    A: { predictions: [{ cell: 'css-b/x/zz.html web' }, { cell: 'css-a/q.html.html ios' }, { cell: 'css-b/x/zz.html ios' }] },
    B: { predictions: [{ cell: 'geometry row', kind: 'non-corpus' }, { cell: 'css-c/y/aa.html android' }, { cell: 'nospace' }] },
  } };
  assert.deepEqual(predictionTerms(exp), { count: 4, terms: 'q|zz|aa|nospace' });
  assert.deepEqual(predictionTerms({ lanes: {} }), { count: 0, terms: '' });
  assert.throws(() => predictionTerms({ lanes: { A: {} } }), TypeError);
});

test('golden (CI): predictionTerms on the wave-55 plan equals fixtures/cells/wave55.prediction-terms.txt (73 tests)', () => {
  const exp = JSON.parse(fs.readFileSync(path.join(TITAN_DIR, 'results', 'wave55-plan', 'expectations.json'), 'utf8'));
  const want = fs.readFileSync(path.join(TITAN_DIR, 'fixtures', 'cells', 'wave55.prediction-terms.txt'), 'utf8').trim();
  const got = predictionTerms(exp);
  assert.equal(got.terms, want);
  assert.equal(got.count, GOLDENS.predictionTermCount);
});

test('geoR6 reads a given geometry record with Python truthiness', () => {
  assert.equal(geoR6({ gatingFail: [], selfCheckFail: 0, gatingUnmeasured: '' }), 0);
  assert.equal(geoR6({ gatingFail: ['k'] }), 1);
  assert.equal(geoR6({ selfCheckFail: 1, gatingUnmeasured: ['k'] }), 1);
  assert.equal(geoR6({ gatingUnmeasured: { k: 1 } }), 3);
  assert.equal(geoR6({}), 0);
  assert.equal(pyTruthy({}), false);
  assert.equal(pyTruthy('0'), true);
});

test('sectionStatusText: file names in byte order (suffix included), trailing newlines dropped', () => {
  const text = sectionStatusText([
    { file: 'css-text.status', content: 'OK a=1 \n\n' },
    { file: 'css-text-decor.status', content: 'OK b=2\n' },
    { file: 'CSS2.status', content: 'FAILED' },
  ]);
  assert.equal(text, 'CSS2: FAILED\ncss-text-decor: OK b=2\ncss-text: OK a=1 \n');
});

test('grepHeadCut / tailCut / cutBytes / wcL emulate grep -E | head | cut -c (bytes), tail -1 and wc -l', () => {
  const text = 'ok R1 a\nnoise\nFAIL R2 bb\nok R3 ccc\nlast';
  assert.deepEqual(grepHeadCut(text, /^(ok|FAIL) R/, 2, 6), ['ok R1 ', 'FAIL R']);
  assert.deepEqual(tailCut(text, 3), ['las']);
  assert.deepEqual(tailCut('', 3), []);
  assert.deepEqual(tailCut('a\nb\n', 9), ['b']);
  assert.equal(cutBytes('a·b', 2), 'a\ufffd');           // BSD cut -c cut through the 2-byte "·"
  assert.equal(cutBytes('a·b', 3), 'a·');
  assert.equal(wcL('a\nb\n'), 2);
  assert.equal(wcL('a\nb'), 1);
});

test('finalVerdict and worstExit: HOLDS only on 0/0/0; a refusal is UNFINISHED (exit 2), not a verdict', () => {
  assert.deepEqual(finalVerdict(0, 0, 0), { word: 'HOLDS', exit: 0 });
  assert.deepEqual(finalVerdict(0, 1, 0), { word: 'FAILS', exit: 1 });
  assert.deepEqual(finalVerdict(3, 0, 0), { word: 'FAILS', exit: 1 });
  assert.deepEqual(finalVerdict(0, 0, 2), { word: 'UNFINISHED', exit: 2 });
  assert.deepEqual(finalVerdict(0, 1, 2), { word: 'UNFINISHED', exit: 2 });
  assert.equal(worstExit([0, 1, 0]), 1);
  assert.equal(worstExit([0, 2, 1]), 2);
  assert.equal(worstExit([]), 0);
  // Round 3: a non-gating step that did not judge leaves the read-out UNFINISHED, never HOLDS / FAILS.
  assert.deepEqual(finalVerdict(0, 0, 0, ['census']), { word: 'UNFINISHED', exit: 2 });
  assert.deepEqual(finalVerdict(0, 1, 0, ['sheets-lost exit 2']), { word: 'UNFINISHED', exit: 2 });
  assert.deepEqual(finalVerdict(0, 1, 0, []), { word: 'FAILS', exit: 1 });
  // countedExit: score-gate's only verdict is 0, the geometry gate's 0 / 1 / 3, every other reader's 0 / 1.
  for (const s of ['scoreOfRecord', 'scoreReadout', 'scoreOpen', 'scoreOpenMovers0']) {
    assert.equal(countedExit(s, 0), 0, s); assert.equal(countedExit(s, 1), 2, s); assert.equal(countedExit(s, 2), 2, s);
  }
  assert.deepEqual([0, 1, 2, 3, 4].map(rc => countedExit('geometry', rc)), [0, 1, 2, 3, 2]);
  assert.deepEqual([0, 1, 2, 3, 137].map(rc => countedExit('control', rc)), [0, 1, 2, 2, 2]);
  assert.equal(countedExit('watchlist', null), 2);
  assert.equal(openVerdictLine([0, 1], []), 'OPENING READ-OUT worst step exit 1');
  assert.equal(openVerdictLine([0, 2, 1], ['score (movers 0)']), 'OPENING READ-OUT UNFINISHED — worst step exit 2 (did not judge: score (movers 0))');
  assert.equal(runnerProblem('node', 'tools/titan/cells.mjs'), null);
  assert.equal(runnerProblem('python', 'tools/titan/geometry/gate.py'), null);
  assert.match(runnerProblem('node', 'tools/titan/README.md'), /not a node script/);
  assert.match(runnerProblem('python', 'tools/titan/cells.mjs'), /not a python script/);
});

test('fill / render / steps: an unknown placeholder or a missing value is an error; tokens expand to lists', () => {
  assert.equal(fill('{out}/x-{list}', { out: 'o', list: 'gained' }, 's'), 'o/x-gained');
  assert.throws(() => fill('{nope}', {}, 'step s'), /step s: unknown placeholder \{nope\}/);
  assert.throws(() => fill('{probe}', {}, 'step s'), /no value for \{probe\}/);
  const cfg = { extra: { adjudicate: ['--x', 'y'] }, tokens: { plan: ['--exp', 'p.json'], python: ['py', '-B'], runsRoot: [], treeRoot: ['--tree-root', 't'] } };
  const r = render(DEFAULT_TOOLS.final.adjudicate, cfg, 'adjudicate', { score: 's.json', preId: 'a', geo: 'g.json', out: 'o' });
  assert.deepEqual(r.argv, ['node', 'tools/titan/adjudicate.mjs', 's.json', '--exp', 'p.json', '--base', 'a', '--geometry', 'g.json', '--x', 'y']);
  assert.equal(r.stdout, 'o/adjudicate-final.txt');
  assert.equal(r.merge, true);
  const g = render(DEFAULT_TOOLS.final.geometry, cfg, 'geometry', { curRun: 'c', preRun: 'a', geo: 'g', geoTxt: 'gt' });
  assert.deepEqual(g.argv.slice(0, 3), ['py', '-B', 'tools/titan/geometry/gate.py']);
  assert.ok(g.argv.includes('--tree-root'));
  const list = steps('final', { tools: DEFAULT_TOOLS.final, vals: {}, tokens: cfg.tokens, extra: {}, skip: Object.fromEntries(STEP_IDS.final.map(s => [s, 'x'])) });
  assert.deepEqual(list.map(s => s.id), ['sections', 'scoreOfRecord', 'scoreReadout', 'geometry', 'adjudicate', 'probeReadout', 'control', 'probeToFinal', 'sheets-gained', 'sheets-lost', 'sheets-movers', 'census', 'predictionCells']);
  assert.throws(() => steps('middle', {}), /unknown read-out kind/);
  assert.throws(() => steps('open', { tools: {}, skip: {} }), /no step "sections"/);
});

// ---------------------------------------------------------------------------
// The wave-55 per-wave tools table against the tracked final55-analysis.sh.

// A small shell-word reader for ONE command of final55-analysis.sh: single and
// double quotes, $VAR / ${VAR} expansion from `vars`, stopping at ; | or &&.
function shellCommand(line, vars) {
  const words = []; let cur = null; let i = 0;
  const push = () => { if (cur !== null) { words.push(cur); cur = null; } };
  const expand = (s, j) => {
    let name = '';
    if (s[j] === '{') { const e = s.indexOf('}', j); name = s.slice(j + 1, e); j = e + 1; } else { while (j < s.length && /[A-Za-z0-9_]/.test(s[j])) name += s[j++]; }
    if (!(name in vars)) throw new Error(`unknown shell variable ${name} in: ${line}`);
    return [vars[name], j];
  };
  while (i < line.length) {
    const ch = line[i];
    if (ch === ' ') { push(); i++; continue; }
    if (ch === ';' || ch === '|' || (ch === '&' && line[i + 1] === '&')) break;
    if (ch === "'") { const e = line.indexOf("'", i + 1); cur = (cur ?? '') + line.slice(i + 1, e); i = e + 1; continue; }
    if (ch === '"') {
      let j = i + 1; cur = cur ?? '';
      while (line[j] !== '"') { if (line[j] === '$') { const [v, k] = expand(line, j + 1); cur += v; j = k; } else cur += line[j++]; }
      i = j + 1; continue;
    }
    if (ch === '$') { const [v, k] = expand(line, i + 1); cur = (cur ?? '') + v; i = k; continue; }
    cur = (cur ?? '') + ch; i++;
  }
  push();
  const out = { argv: [], stdout: null, merge: false };
  for (let k = 0; k < words.length; k++) {
    if (words[k] === '>') out.stdout = words[++k];
    else if (words[k] === '2>&1') out.merge = true;
    else out.argv.push(words[k]);
  }
  return out;
}

test('golden (CI): the wave-55 per-wave tools table renders every command of final55-analysis.sh (variables expanded)', () => {
  const sh = fs.readFileSync(path.join(REPO_ROOT, GOLDENS.frozenTable.script), 'utf8').split('\n');
  // The script's own defaults: X="${X:-default}" (several per line).
  const vars = {};
  for (const l of sh) for (const m of l.matchAll(/([A-Z0-9_]+)="\$\{\1:-([^}]*)\}"/g)) vars[m[1]] = m[2];
  for (const k of ['CUR', 'PRE', 'OUT', 'SCORE', 'SCORE0_TXT', 'SCORE5', 'SCORE5_TXT', 'GEO', 'GEO_TXT']) assert.ok(k in vars, `default of ${k} read from the script`);
  // Run dirs only need to EXIST for --print; ids come from the data fixture.
  const runs = fresh('frozen-runs');
  for (const id of [D55.final.cur, D55.open.cur, D55.final.probeRun]) fs.mkdirSync(path.join(runs, id, 'sections'), { recursive: true });
  const ctx = prepare('final', { '--data': W55_FROZEN, '--wave': GOLDENS.frozenTable.wave, '--print': true, '--runs-root': runs }, { env: bareEnv() });
  let compared = 0;
  for (const [stepId, marker] of Object.entries(GOLDENS.frozenTable.markers)) {
    const lists = stepId === 'sheets' ? ['gained', 'lost', 'movers'] : [null];
    const line = sh.find(l => l.includes(marker));
    assert.ok(line, `final55-analysis.sh has a line with ${marker}`);
    const start = Math.min(...['node ', '/opt/homebrew/'].map(p => line.indexOf(p)).filter(x => x >= 0));
    for (const list of lists) {
      const want = shellCommand(line.slice(start), { ...vars, list });
      const s = ctx.steps.find(x => x.id === (list ? `sheets-${list}` : stepId));
      assert.ok(s && s.cmd, `step ${stepId} rendered`);
      assert.deepEqual(s.cmd.argv, want.argv, `argv of ${s.id}`);
      assert.equal(s.cmd.stdout, want.stdout, `stdout of ${s.id}`);
      if (want.stdout) assert.equal(s.cmd.merge, want.merge, `2>&1 of ${s.id}`);
      compared++;
    }
  }
  assert.equal(compared, 12);
});

// ---------------------------------------------------------------------------
// Forward use: a wave that does not exist, the DEFAULT table, plan by --exp.

// The shared tools that read a plan: their commands must carry --exp or --wave.
const PLAN_READERS = ['tools/titan/adjudicate.mjs', 'tools/titan/probe-readout.mjs', 'tools/titan/control-check.mjs', 'tools/titan/geometry/gate.py'];

test('forward (CI): wave 97 --print with the DEFAULT table names only shared tools outside results/, plan readers carry --exp', () => {
  for (const kind of ['final', 'open']) {
    const r = cli([kind, '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--print'], { cwd: fresh('print'), env: bareEnv() });
    assert.equal(r.status, 0, r.stderr);
    const ctx = prepare(kind, { '--data': DATA_FILE, '--exp': PLAN_FILE, '--runs-root': RUNS, '--print': true }, { env: bareEnv() });
    const run = ctx.steps.filter(s => s.cmd && !s.cmd.lib);
    assert.ok(run.length >= 4, `${kind} spawns tools`);
    for (const s of run) {
      assert.ok(s.cmd.tool.startsWith('tools/titan/') && !s.cmd.tool.startsWith('tools/titan/results/'), `${s.id}: ${s.cmd.tool}`);
      assert.ok(fs.existsSync(path.join(REPO_ROOT, s.cmd.tool)), `${s.id}: ${s.cmd.tool} exists`);
      assert.ok(r.stdout.includes(`${s.id}  `), `${s.id} printed`);
      if (PLAN_READERS.includes(s.cmd.tool)) assert.deepEqual(s.cmd.args.slice(s.cmd.args.indexOf('--exp'), s.cmd.args.indexOf('--exp') + 2), ['--exp', PLAN_FILE], `${s.id} carries --exp`);
    }
    assert.ok(!/wave[0-9]{2}/.test(r.stdout.replace(/wave97/g, '')), 'no other wave named in the step list');
  }
});

test('a per-wave tool or the census CLI in the tools table prints, but is refused at run time (exit 2, nothing written)', () => {
  const d = { ...DATA97, tools: { final: { adjudicate: { run: 'node', tool: 'tools/titan/results/wave00-gate/adjudicate.mjs', args: ['{score}'] } } } };
  const f = writeJson(fresh('frozen'), 'd.json', d);
  const cwd = fresh('cwd');
  const p = cli(['final', '--data', f, '--exp', PLAN_FILE, ...common97, '--geo', GEO97, '--print'], { cwd, env: bareEnv() });
  assert.equal(p.status, 0, p.stderr);
  assert.match(p.stdout, /\[run refused: tools\/titan\/results\/wave00-gate\/adjudicate.mjs is a frozen per-wave copy/);
  const r = cli(['final', '--data', f, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], { cwd, env: bareEnv() });
  assert.equal(r.status, 2);
  assert.match(r.stderr, /REFUSED — step adjudicate: tools\/titan\/results\/wave00-gate\/adjudicate.mjs is a frozen per-wave copy/);
  assert.deepEqual(fs.readdirSync(cwd), [], 'nothing written');
  assert.match(runRefusal('tools/titan/red-square-census.mjs'), /library/);
  assert.equal(runRefusal('tools/titan/cells.mjs'), null);
});

test('launched through a symlink in the temp dir with no arguments: exit 2 and the usage line', () => {
  const link = path.join(fresh('link'), 'readout-link.mjs');
  fs.symlinkSync(CLI, link);
  const r = spawnSync(process.execPath, [link], { encoding: 'utf8' });
  assert.equal(r.status, 2);
  assert.ok(r.stderr.startsWith(USAGE), r.stderr);
  assert.match(r.stderr, /REFUSED — no read-out kind given/);
});

test('a reader that closes stdout early (| true) is one REFUSED line and exit 2, never a stack', () => {
  // Deterministic (round 4, verify3 B): `node … | true` raced node's first
  // write against the reader exiting (rc=0 in 3 of 430 niced runs under load).
  // Here the CLI's stdout is the write end of a FIFO whose only reader was
  // opened (non-blocking, so no rendezvous and no signal can interrupt it) and
  // CLOSED before the CLI is spawned: its first write always meets a pipe
  // with no reader (EPIPE). No shell is involved.
  const fifo = path.join(fresh('epipe'), 'fifo');
  assert.equal(spawnSync('mkfifo', [fifo]).status, 0, 'mkfifo');
  const rd = fs.openSync(fifo, fs.constants.O_RDONLY | fs.constants.O_NONBLOCK);
  const wr = fs.openSync(fifo, fs.constants.O_WRONLY);           // a reader exists: returns at once
  fs.closeSync(rd);                                                // now no reader is left
  let r;
  try {
    r = spawnSync(process.execPath, [CLI, 'final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--print'],
      { cwd: path.dirname(fifo), env: bareEnv(), stdio: ['ignore', wr, 'pipe'], encoding: 'utf8', timeout: 60000 });
  } finally { fs.closeSync(wr); }
  assert.equal(r.status, 2, r.stderr);
  assert.equal(r.stderr.trim().split('\n').length, 1, r.stderr);
  assert.match(r.stderr, /^REFUSED — could not finish: Error: write EPIPE/);
});

test('end to end (CI): wave 97 final with --exp runs every shared reader through the DEFAULT table and HOLDS', () => {
  const cwd = fresh('e2e-final');
  const r = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], { cwd, env: bareEnv() });
  assert.equal(r.status, 0, `${r.stdout}\n${r.stderr}`);
  const out = r.stdout.split('\n');
  assert.equal(out[0], `readout final: synth-open → synth-final · records g97/score-final.json / ${GEO97} · out g97/final`);
  for (const want of ['sections OK: 1 / 1', 'R6 exit 0', 'adjudicate exit 0', 'ADJUDICATION: R1–R5 hold', 'control exit 0',
    '1 cells → 1 sheet(s) in g97/final/sheets-gained', '0 cells → 0 sheet(s) in g97/final/sheets-lost', 'rows: 3']) {
    assert.ok(out.includes(want), `stdout has "${want}"\n${r.stdout}`);
  }
  assert.ok(out.includes('rc=0'), 'score / probe-readout / ab-diff steps ran');
  assert.match(r.stdout, /^red-square census .*synth-final: scored cells 6 \|/m);
  assert.equal(out.at(-2), 'FINAL READ-OUT HOLDS — R6 (geometry gate) exit 0 · adjudicate exit 0 · union control exit 0 (outputs: g97/final/)');
  for (const f of ['score-final.json', 'score-final.movers0.txt', 'score-final.movers0005.json', 'score-final.txt', 'final/sections.status.txt',
    'final/adjudicate-final.txt', 'final/probe-readout.txt', 'final/control-final-union.txt', 'final/control-final-union.json', 'final/probe-to-final.txt',
    'final/sheets-gained/gained-index.txt', 'final/red-square-census.txt', 'final/prediction-cells.txt']) {
    assert.ok(fs.existsSync(path.join(cwd, 'g97', f)), `record ${f}`);
  }
  assert.match(fs.readFileSync(path.join(cwd, 'g97', 'score-final.movers0.txt'), 'utf8'), /json → g97\/score-final.json/, 'relative --json echoed as typed');
});

test('end to end (CI): wave 97 open runs its five steps (band from the data, no --watch at movers 0), worst exit 0', () => {
  const cwd = fresh('e2e-open');
  const r = cli(['open', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97], { cwd, env: bareEnv() });
  assert.equal(r.status, 0, `${r.stdout}\n${r.stderr}`);
  assert.match(r.stdout, /^score \(movers 0\.005\) +exit 0$/m);
  assert.match(r.stdout, /^control \(.*expectations\.json\) exit 0$/m);
  assert.match(r.stdout, /^OPENING READ-OUT worst step exit 0$/m);
  const s5 = fs.readFileSync(path.join(cwd, 'g97', 'score-open.txt'), 'utf8');
  const s0 = fs.readFileSync(path.join(cwd, 'g97', 'score-open.movers0.txt'), 'utf8');
  assert.match(s5, /movers\(\|Δ\|>=0\.005\)/, 'the band reached score-gate (open56 used the 0.01 default)');
  assert.match(s5, /WATCHLIST \(/);
  assert.doesNotMatch(s0, /WATCHLIST/, 'the movers-0 score carries no --watch');
  for (const f of ['sections-open.status.txt', 'score-open.json', 'score-open.movers0.json', 'control-open.txt', 'control-open.json', 'watchlist-check.synth-open.txt']) {
    assert.ok(fs.existsSync(path.join(cwd, 'g97', f)), `record ${f}`);
  }
});

test('refusals happen before any write: STALE sha, the same run twice (link, letter case), a partial open run, a missing --score, an unwritable out', () => {
  const tryIt = (args, re, label) => {
    const cwd = fresh('refuse');
    const r = cli(args, { cwd, env: bareEnv() });
    assert.equal(r.status, 2, `${label}: ${r.stdout}${r.stderr}`);
    assert.match(r.stderr, re, label);
    assert.equal(r.stderr.trim().split('\n').length, 2, `${label}: usage + one REFUSED line`);
    assert.deepEqual(fs.readdirSync(cwd), [], `${label}: nothing written`);
  };
  const dir = fresh('refuse-data');
  tryIt(['final', '--data', writeJson(dir, 'stale.json', { ...DATA97, final: { ...DATA97.final, expSha256: '0'.repeat(64) } }), '--exp', PLAN_FILE, ...common97], /STALE: the read-out data pins expectations.json sha256 0000000000000000…/, 'stale');
  // The same run under another name: a symlink, and (on a case-insensitive volume) another letter case.
  fs.symlinkSync(path.join(RUNS, 'synth-final'), path.join(RUNS, 'synth-alias'));
  tryIt(['final', '--data', writeJson(dir, 'same.json', { ...DATA97, final: { ...DATA97.final, pre: 'synth-alias' } }), '--exp', PLAN_FILE, ...common97], /synth-alias and synth-final are the same run dir/, 'symlink');
  if (fs.existsSync(path.join(RUNS, 'SYNTH-FINAL'))) {
    tryIt(['final', '--data', writeJson(dir, 'case.json', { ...DATA97, final: { ...DATA97.final, pre: 'SYNTH-FINAL' } }), '--exp', PLAN_FILE, ...common97], /are the same run dir/, 'case');
  }
  tryIt(['open', '--data', writeJson(dir, 'partial.json', { ...DATA97, open: { ...DATA97.open, cur: 'synth-partial' } }), '--exp', PLAN_FILE, ...common97], /run synth-partial has no gate-driver/, 'no driver');
  const half = path.join(RUNS, 'synth-half');
  fs.cpSync(path.join(RUNS, 'synth-open'), half, { recursive: true });
  fs.mkdirSync(path.join(RUNS, 'synth-prev', 'sections', 'css-zz'), { recursive: true });
  tryIt(['open', '--data', writeJson(dir, 'half.json', { ...DATA97, open: { ...DATA97.open, cur: 'synth-half' } }), '--exp', PLAN_FILE, ...common97], /run synth-half is partial: 1 of 2 sections have a gate-driver status \(missing: css-zz\)/, 'partial');
  fs.rmSync(path.join(RUNS, 'synth-prev', 'sections', 'css-zz'), { recursive: true });
  tryIt(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--score', 'nope.json'], /--score nope.json: no such record/, 'score');
  tryIt(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--out', '/dev/null/x'], /output: \/dev\/null\/x cannot be created/, 'out');
  tryIt(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', RUNS, '--geo', path.join(dir, 'missing.json')], /--geo .*missing.json: no such record/, 'geo');
  tryIt(['final', '--data', path.join(dir, 'absent.json'), '--exp', PLAN_FILE, ...common97], /cannot read the read-out data .*absent.json/, 'no data');
  tryIt(['final', '--data', DATA_FILE, '--exp', writeJson(PLAN_DIR, 'array-plan.json', []), ...common97], /plan .*array-plan.json is not a JSON object/, 'plan shape');
  tryIt(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', writeJson(dir, 'geo-list.json', [])], /--geo .*geo-list.json: not a JSON object/, 'geo shape');
  fs.writeFileSync(path.join(dir, 'geo-bad.json'), '{');
  tryIt(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', path.join(dir, 'geo-bad.json')], /--geo .*geo-bad.json: /, 'geo json');
  tryIt(['final', '--data', writeJson(dir, 'nothr.json', { ...DATA97, final: { ...DATA97.final, abThreshold: undefined } }), '--exp', PLAN_FILE, ...common97], /final.abThreshold is required with final.probeRun/, 'threshold');
  tryIt(['final', '--data', writeJson(dir, 'nowatch.json', { ...DATA97, final: { ...DATA97.final, watch: 'missing-watch.txt' } }), '--exp', PLAN_FILE, ...common97], /watchlist missing-watch.txt not found/, 'watch');
  tryIt(['open', '--data', DATA_FILE, '--no-plan', ...common97], /no watchlist: set watch/, 'no-plan watch');
  tryIt(['final', '--data', writeJson(dir, 'notool.json', { ...DATA97, tools: { final: { adjudicate: { run: 'node', tool: 'tools/titan/no-such-tool.mjs', args: [] } } } }), '--exp', PLAN_FILE, ...common97], /step adjudicate: no tool tools\/titan\/no-such-tool.mjs/, 'tool');
  const fileOut = path.join(dir, 'out-is-a-file');
  fs.writeFileSync(fileOut, '');
  tryIt(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--out', fileOut], /output: .*out-is-a-file exists and is not a directory/, 'out file');
  tryIt(['final', '--data', writeJson(dir, 'nobase.json', DATA97), '--exp', writeJson(dir, 'nobase-plan.json', { ...PLAN97, base: undefined }), ...common97], /no base run/, 'no base');
});

test('a failing reader turns the verdict to FAILS (exit 1); a reader that refuses makes it UNFINISHED (exit 2)', () => {
  // FAILS: a gating prediction whose floor the final run misses (adjudicate R4 → exit 1).
  const dir = fresh('verdict');
  fs.copyFileSync(path.join(PLAN_DIR, 'watchlist.txt'), path.join(dir, 'watchlist.txt'));
  const failPlan = { ...PLAN97, lanes: { 'L1-synth': { ...PLAN97.lanes['L1-synth'], predictions: [{ cell: `${SEC}/t0.html android`, to: 'P', confidence: 'HIGH', gating: true, floor: 0.999, units: ['U1'] }] } } };
  const r = cli(['final', '--data', DATA_FILE, '--exp', writeJson(dir, 'fail.json', failPlan), ...common97, '--geo', GEO97], { cwd: fresh('fails'), env: bareEnv() });
  assert.equal(r.status, 1, `${r.stdout}${r.stderr}`);
  assert.match(r.stdout, /^adjudicate exit 1$/m);
  assert.match(r.stdout, /^FINAL READ-OUT FAILS — R6 \(geometry gate\) exit 0 · adjudicate exit 1 · union control exit 0 \(outputs/m);
  assert.match(r.stdout, /^rc=0$/m, 'probe-readout judged the valid plan');
  // R6 from a given geometry record that names a gating failure.
  const geoFail = writeJson(dir, 'geo-fail.json', { run: 'synth-final', base: 'synth-open', rows: [], gatingFail: ['k'] });
  const g = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', geoFail], { cwd: fresh('geo'), env: bareEnv() });
  assert.equal(g.status, 1);
  assert.match(g.stdout, /^R6 exit 1$/m);
  // UNFINISHED: the union control refuses (a lane id the plan lacks, passed through the data's args).
  const d = writeJson(dir, 'refuse.json', { ...DATA97, final: { ...DATA97.final, args: { control: ['--lane', 'L9-none'] } } });
  const u = cli(['final', '--data', d, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], { cwd: fresh('unfinished'), env: bareEnv() });
  assert.equal(u.status, 2, `${u.stdout}${u.stderr}`);
  assert.match(u.stdout, /^control exit 2$/m);
  assert.match(u.stdout, /^FINAL READ-OUT UNFINISHED — R6 \(geometry gate\) exit 0 · adjudicate exit 0 · union control exit 2/m);
});

test('non-gating steps: a census that cannot finish records one REFUSED line and the read-out is UNFINISHED (exit 2); a tool that cannot start is exit 2', () => {
  // A tree root whose ref for t0 is not a PNG: censusRun throws on it; the
  // review sheets read only t1's ref (the one gained cell), so they draw.
  const tree = fresh('bad-tree');
  fs.cpSync(TREE, tree, { recursive: true });
  fs.writeFileSync(path.join(tree, 'tools', 'wpt', 'refs', 'r', SEC, 't0.png'), 'not a png');
  const cwd = fresh('census');
  const r = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', RUNS, '--tree-root', tree, '--geo', GEO97], { cwd, env: bareEnv() });
  assert.equal(r.status, 2, `${r.stdout}${r.stderr}`);
  assert.match(r.stdout, /^FINAL READ-OUT UNFINISHED — R6 \(geometry gate\) exit 0 · adjudicate exit 0 · union control exit 0 · did not judge: census \(outputs: g97\/final\/\)$/m);
  const rec = fs.readFileSync(path.join(cwd, 'g97', 'final', 'red-square-census.txt'), 'utf8');
  assert.match(rec, /^REFUSED — could not finish: Error: /);
  assert.ok(r.stdout.includes(rec.trim().slice(0, 200)), 'the census line is printed');
  // The geometry gate is spawned with the plan's interpreter: one that does not exist is exit 2 (UNFINISHED).
  const dir = fresh('nopython');
  fs.copyFileSync(path.join(PLAN_DIR, 'watchlist.txt'), path.join(dir, 'watchlist.txt'));
  const plan = writeJson(dir, 'plan.json', { ...PLAN97, interpreter: '/nonexistent/python3 -B' });
  const g = cli(['final', '--data', DATA_FILE, '--exp', plan, ...common97], { cwd: fresh('nopython-cwd'), env: bareEnv() });
  assert.equal(g.status, 2, `${g.stdout}${g.stderr}`);
  assert.match(g.stderr, /^readout: could not start tools\/titan\/geometry\/gate.py: ENOENT$/m);
  assert.match(g.stdout, /^R6 exit 2$/m);
  assert.match(g.stdout, /^FINAL READ-OUT UNFINISHED/m);
});

// ---------------------------------------------------------------------------
// Skeptic round (results/shared-toolkit/readout/skeptic.md S1–S14): each test
// below pins one class the review found open.

// Pure pieces added in the skeptic round.
test('skeptic (unit): runRefusal normalises the path, spawnExit counts no-start / signal as 2, isDecimal, lanes shape, REFUSED in the summaries, blind census cells', () => {
  for (const t of ['./tools/titan/results/wave00-gate/a.mjs', 'tools/titan/../titan/results/x.mjs', 'tools//titan/results/x.mjs', 'tools/titan/Results/x.mjs']) {
    assert.match(runRefusal(t) || '', /frozen per-wave copy/, t);
  }
  assert.match(runRefusal('tools/titan/./red-square-census.mjs') || '', /library/);
  assert.match(runRefusal('tools/titan/RED-square-census.mjs') || '', /library/);
  for (const t of ['../../bin/echo', '/bin/echo', 'tools/other/x.mjs', 'tools/titan/../x.mjs']) assert.match(runRefusal(t) || '', /not a tool under tools\/titan\//, t);
  assert.equal(runRefusal('tools/titan/./cells.mjs'), null);
  assert.equal(spawnExit({ status: null, signal: 'SIGKILL' }), 2);
  assert.equal(spawnExit({ error: new Error('ENOENT'), status: null }), 2);
  assert.equal(spawnExit({ status: 1 }), 1);
  assert.equal(spawnExit({ status: 0 }), 0);
  for (const v of ['0.005', '0', '1', '.5', '10.25']) assert.equal(isDecimal(v), true, v);
  for (const v of ['', '0.005x', '-1', '1e3', '0x10', '1.2.3', '.', ' 1', 5]) assert.equal(isDecimal(v), false, String(v));
  for (const lanes of [5, true, '', null, [], ['a']]) assert.throws(() => predictionTerms({ lanes }), /"lanes" must be an object/, JSON.stringify(lanes));
  assert.deepEqual(grepHeadCut('noise\nREFUSED — --base x contradicts the plan\n', SUMMARY.adjudicate.re, 24, 180), ['REFUSED — --base x contradicts the plan']);
  assert.deepEqual(grepHeadCut('REFUSED — no run\n', SUMMARY.probeReadout.re, 4, 200), ['REFUSED — no run']);
  assert.deepEqual(grepHeadCut('noise\nREFUSED — lane L9 is not in the plan\n', SUMMARY.control.re, 12, 170), ['REFUSED — lane L9 is not in the plan']);
  assert.equal(censusBlindCells([{ refRedPct: null }, { refRedPct: 0 }, { refRedPct: null }]), 2);
  assert.equal(censusBlindCells([{ refRedPct: 0 }]), 0);
});

// The DEFAULT table, rendered with symbolic values: every command pinned (CI),
// so a swapped run, a dropped flag or a changed threshold fails here even when
// no run dir is on the machine.
test('skeptic (CI): every DEFAULT command renders its pinned argv, record and 2>&1', () => {
  const vals = { pre: 'PRE', cur: 'CUR', curName: 'CURNAME', preId: 'PREID', curId: 'CURID', preRun: 'PRERUN', curRun: 'CURRUN', probe: 'PROBE', preDir: 'PREDIR', curDir: 'CURDIR', watch: 'WATCH', score: 'SCORE',
    score0Txt: 'S0TXT', score5: 'S5', score5Txt: 'S5TXT', geo: 'GEO', geoTxt: 'GEOTXT', out: 'OUT', band: 'BAND', abThreshold: 'THR', terms: 'TERMS' };
  const tokens = { plan: ['--exp', 'PLAN'], python: ['PY', '-B'], runsRoot: ['--runs-root', 'RR'], treeRoot: ['--tree-root', 'TR'] };
  const extra = Object.fromEntries([...STEP_IDS.final, ...STEP_IDS.open].map(s => [s, [`--x-${s}`]]));
  const want = {
    final: {
      sections: '[lib sectionStatus] > OUT/sections.status.txt',
      scoreOfRecord: 'node tools/titan/score-gate.mjs PREDIR CURDIR --watch WATCH --movers 0 --json SCORE > S0TXT',
      scoreReadout: 'node tools/titan/score-gate.mjs PREDIR CURDIR --watch WATCH --movers BAND --json S5 > S5TXT',
      geometry: 'PY -B tools/titan/geometry/gate.py CURRUN --exp PLAN --base PRERUN --json GEO --runs-root RR --tree-root TR --x-geometry > GEOTXT',
      adjudicate: 'node tools/titan/adjudicate.mjs SCORE --exp PLAN --base PREID --geometry GEO --x-adjudicate > OUT/adjudicate-final.txt 2>&1',
      probeReadout: 'node tools/titan/probe-readout.mjs SCORE --exp PLAN --base PREID --x-probeReadout > OUT/probe-readout.txt 2>&1',
      control: 'node tools/titan/control-check.mjs PRE CUR --exp PLAN --json OUT/control-final-union.json --runs-root RR --x-control > OUT/control-final-union.txt 2>&1',
      probeToFinal: 'node tools/titan/ab-diff.mjs PROBE CUR --threshold THR --runs-root RR --x-probeToFinal > OUT/probe-to-final.txt 2>&1',
      'sheets-gained': 'node tools/titan/review-sheets.mjs S5 gained PRE CUR OUT/sheets-gained --runs-root RR --tree-root TR --x-sheets',
      'sheets-lost': 'node tools/titan/review-sheets.mjs S5 lost PRE CUR OUT/sheets-lost --runs-root RR --tree-root TR --x-sheets',
      'sheets-movers': 'node tools/titan/review-sheets.mjs S5 movers PRE CUR OUT/sheets-movers --runs-root RR --tree-root TR --x-sheets',
      census: '[lib censusRun] > OUT/red-square-census.txt',
      predictionCells: 'node tools/titan/cells.mjs lookup TERMS PRE CUR --runs-root RR > OUT/prediction-cells.txt 2>&1',
    },
    open: {
      sections: '[lib sectionStatus] > OUT/sections-open.status.txt',
      scoreOpen: 'node tools/titan/score-gate.mjs PREDIR CURDIR --json OUT/score-open.json --watch WATCH --movers BAND > OUT/score-open.txt 2>&1',
      scoreOpenMovers0: 'node tools/titan/score-gate.mjs PREDIR CURDIR --json OUT/score-open.movers0.json --movers 0 > OUT/score-open.movers0.txt 2>&1',
      controlOpen: 'node tools/titan/control-check.mjs PRE CUR --exp PLAN --json OUT/control-open.json --runs-root RR --x-controlOpen > OUT/control-open.txt 2>&1',
      watchlist: 'node tools/titan/watchlist-check.mjs --run CUR --watch WATCH --runs-root RR > OUT/watchlist-check.CURNAME.txt 2>&1',
    },
  };
  for (const kind of ['final', 'open']) {
    const list = steps(kind, { tools: DEFAULT_TOOLS[kind], vals, tokens, extra, skip: {} });
    const got = Object.fromEntries(formatPrint(list).trim().split('\n').map(l => { const i = l.indexOf('  '); return [l.slice(0, i), l.slice(i + 2)]; }));
    assert.deepEqual(got, want[kind], kind);
  }
});

// A run root of its own (the shared RUNS is changed by the refusal test).
async function freshRuns(label, { finalCells = GAIN, finalStatuses = {} } = {}) {
  const root = fresh(label);
  await makeRun(root, 'synth-prev', { 't1 ios': [0.9, false, [40, 90, 200]] });
  await makeRun(root, 'synth-open', { 't1 ios': [0.9, false, [40, 90, 200]] });
  await makeRun(root, 'synth-final', finalCells);
  await makeRun(root, 'synth-probe', GAIN);
  for (const [sec, text] of Object.entries(finalStatuses)) fs.writeFileSync(path.join(root, 'synth-final', 'gate-driver', `${sec}.status`), `${text}\n`);
  return root;
}

test('skeptic S1: a scoring or geometry step that does not finish stops the closing read-out — UNFINISHED, exit 2, no reader runs, the older record untouched', async () => {
  const runs = await freshRuns('s1-runs');
  fs.writeFileSync(path.join(runs, 'synth-final', 'sections', SEC, 'manifest.json'), '{"wpt": {"results": {');
  const cwd = fresh('s1');
  fs.mkdirSync(path.join(cwd, 'g97'), { recursive: true });
  fs.writeFileSync(path.join(cwd, 'g97', 'score-final.json'), '{"old": true}\n');
  const r = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE, '--geo', GEO97], { cwd, env: bareEnv() });
  assert.equal(r.status, 2, `${r.stdout}${r.stderr}`);
  assert.match(r.stdout, /^rc=1$/m);
  assert.match(r.stdout, /^FINAL READ-OUT UNFINISHED — scoreOfRecord exit 1: no reader runs on a record this read-out did not produce/m);
  assert.doesNotMatch(r.stdout, /^adjudicate exit/m);
  assert.equal(fs.readFileSync(path.join(cwd, 'g97', 'score-final.json'), 'utf8'), '{"old": true}\n', 'the older record is untouched');
  assert.ok(!fs.existsSync(path.join(cwd, 'g97', 'final', 'adjudicate-final.txt')), 'no reader ran');
  // The read-out score alone fails (one extra positional makes score-gate refuse).
  const d = writeJson(fresh('s1-data'), 'd.json', { ...DATA97, tools: { final: { scoreReadout: { ...DEFAULT_TOOLS.final.scoreReadout, args: ['{preDir}', '{curDir}', 'extra', '--json', '{score5}'] } } } });
  const r5 = cli(['final', '--data', d, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], { cwd: fresh('s1b'), env: bareEnv() });
  assert.equal(r5.status, 2, `${r5.stdout}${r5.stderr}`);
  assert.match(r5.stdout, /^FINAL READ-OUT UNFINISHED — scoreReadout exit 2:/m);
  assert.doesNotMatch(r5.stdout, /^adjudicate exit/m);
  // The geometry gate cannot start: R6 exit 2 stops the read-out before adjudicate.
  const dir = fresh('s1-geo');
  fs.copyFileSync(path.join(PLAN_DIR, 'watchlist.txt'), path.join(dir, 'watchlist.txt'));
  const plan = writeJson(dir, 'plan.json', { ...PLAN97, interpreter: '/nonexistent/python3 -B' });
  const g = cli(['final', '--data', DATA_FILE, '--exp', plan, ...common97], { cwd: fresh('s1-geo-cwd'), env: bareEnv() });
  assert.equal(g.status, 2, `${g.stdout}${g.stderr}`);
  assert.match(g.stdout, /^FINAL READ-OUT UNFINISHED — the geometry gate exit 2:/m);
  assert.doesNotMatch(g.stdout, /^adjudicate exit/m);
});

test('skeptic S3: open — a leaking control or an unmatched watchlist line is worst exit 1, a refusing control is 2; the summaries come from the records', async () => {
  const runs = await freshRuns('s3-runs', { finalStatuses: { 'css-zz': 'FAILED attempt=2' } });
  const dir = fresh('s3-data');
  const watch = path.join(dir, 'watch.txt');
  fs.writeFileSync(watch, `${SEC}/t1.html ios\n`);
  // A: --no-plan, so the changed t1 ios capture is a leak (control exit 1).
  const a = cli(['open', '--data', writeJson(dir, 'a.json', { ...DATA97, open: { prev: 'synth-open', cur: 'synth-final', band: '0.005', watch } }), '--no-plan', '--runs-root', runs, '--tree-root', TREE], { cwd: fresh('s3a'), env: bareEnv() });
  assert.equal(a.status, 1, `${a.stdout}${a.stderr}`);
  assert.match(a.stdout, /^control \(--no-plan\) +exit 1$/m);
  assert.match(a.stdout, /^watchlist-check +exit 0$/m);
  assert.match(a.stdout, /^sections: 2 status files, 1 OK$/m);
  assert.match(a.stdout, /^--- control\n(.*\n)*total ios: 2 compared · 1 identical · 0 re-encoded · 1 changed/m);
  assert.match(a.stdout, /^OPENING READ-OUT worst step exit 1$/m);
  // B: the plan's carriers, but a watch line the run lacks (watchlist-check exit 1 only).
  fs.writeFileSync(path.join(dir, 'watch2.txt'), `${SEC}/t1.html ios\n${SEC}/t9.html ios\n`);
  const b = cli(['open', '--data', writeJson(dir, 'b.json', { ...DATA97, open: { ...DATA97.open, watch: path.join(dir, 'watch2.txt') } }), '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE], { cwd: fresh('s3b'), env: bareEnv() });
  assert.equal(b.status, 1, `${b.stdout}${b.stderr}`);
  assert.match(b.stdout, /^control \(.*\) exit 0$/m);
  assert.match(b.stdout, /^watchlist-check +exit 1$/m);
  assert.match(b.stdout, /^OPENING READ-OUT worst step exit 1$/m);
  // C: the control refuses (a lane id the plan lacks): worst exit 2.
  const c = cli(['open', '--data', writeJson(dir, 'c.json', { ...DATA97, open: { ...DATA97.open, args: { controlOpen: ['--lane', 'L9-none'] } } }), '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE], { cwd: fresh('s3c'), env: bareEnv() });
  assert.equal(c.status, 2, `${c.stdout}${c.stderr}`);
  assert.match(c.stdout, /^control \(.*\) exit 2$/m);
  assert.match(c.stdout, /^OPENING READ-OUT UNFINISHED — worst step exit 2 \(did not judge: control \(.*expectations\.json\)\)$/m);
});

test('skeptic S4: end to end the probe→final record reads probe → final at the threshold, the census counts the CURRENT run, the cells and sheets read open → final, sections count OK lines only', async () => {
  // t1 ios turns red-on-blue-ref in the final run: one PASSING red cell there, none in the base.
  const runs = await freshRuns('s4-runs', { finalCells: { 't1 ios': [0.97, true, [230, 20, 20]] }, finalStatuses: { 'css-zz': 'FAILED attempt=2' } });
  const cwd = fresh('s4');
  const r = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE, '--geo', GEO97], { cwd, env: bareEnv() });
  assert.equal(r.status, 0, `${r.stdout}${r.stderr}`);
  assert.match(r.stdout, /^sections OK: 1 \/ 2$/m);
  const rec = (f) => fs.readFileSync(path.join(cwd, 'g97', 'final', f), 'utf8');
  const ab = rec('probe-to-final.txt').split('\n');
  assert.match(ab[0], /^A\/B {2}exclude=synth-probe {2}include=synth-final /);
  assert.match(ab[1], /\|Δ\| ≥ 0\.002\)/);
  assert.match(rec('red-square-census.txt'), /synth-final: scored cells 6 \| PASSING red 1 \(web 0 \/ ios 1 \/ android 0\) over 1 tests \| FAILING red 0 /);
  assert.match(rec('prediction-cells.txt'), /t1\.html\|ios +f 0\.9 +→ P 0\.97/);
  assert.equal(rec('sheets-gained/gained-index.txt').split('\n')[0], 'columns: re-frozen ref | synth-open | synth-final');
});

// A refusal made before any write, in a cwd that may hold prepared files:
// exit 2, usage + one REFUSED line, and the cwd unchanged (names and bytes).
function refusesUnchanged(args, re, label, cwd = fresh('refuse2')) {
  const snap = () => { const o = {}; const walk = (d) => { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const p = path.join(d, e.name); if (e.isSymbolicLink()) o[p] = `link → ${fs.readlinkSync(p)}`; else if (e.isDirectory()) { o[p] = 'dir'; walk(p); } else o[p] = fs.readFileSync(p).toString('base64'); } }; walk(cwd); return o; };
  const before = snap();
  const r = cli(args, { cwd, env: bareEnv() });
  assert.equal(r.status, 2, `${label}: ${r.stdout}${r.stderr}`);
  assert.match(r.stderr, re, label);
  assert.equal(r.stderr.trim().split('\n').length, 2, `${label}: usage + one REFUSED line\n${r.stderr}`);
  assert.deepEqual(snap(), before, `${label}: nothing written`);
}

test('skeptic S2 S5 S7 S8 S9 S10 S11: refused before any write — band / threshold, lanes, pre ≠ base, an output that is an input, --out in a run dir, a --json path or watchlist of the wrong kind, no refs tree, a frozen tool spelled another way', () => {
  const dir = fresh('s5-data');
  const with_ = (name, final) => writeJson(dir, name, { ...DATA97, final: { ...DATA97.final, ...final } });
  refusesUnchanged(['final', '--data', with_('band.json', { band: '0.005x' }), '--exp', PLAN_FILE, ...common97], /final\.band "0\.005x" must be a non-negative decimal/, 'band');
  refusesUnchanged(['final', '--data', with_('thr.json', { abThreshold: '-1' }), '--exp', PLAN_FILE, ...common97], /final\.abThreshold "-1" must be a non-negative decimal/, 'threshold');
  refusesUnchanged(['open', '--data', writeJson(dir, 'oband.json', { ...DATA97, open: { ...DATA97.open, band: 'x' } }), '--exp', PLAN_FILE, ...common97], /open\.band "x" must be a non-negative decimal/, 'open band');
  const lanes5 = writeJson(PLAN_DIR, 'lanes5.json', { ...PLAN97, lanes: 5 });
  refusesUnchanged(['final', '--data', DATA_FILE, '--exp', lanes5, ...common97, '--geo', GEO97], /cannot read its prediction rows \("lanes" must be an object/, 'lanes');
  refusesUnchanged(['final', '--data', with_('pre.json', { pre: 'synth-prev' }), '--exp', PLAN_FILE, ...common97, '--geo', GEO97], /final\.pre synth-prev is not the plan's base synth-open/, 'pre');
  // An output that is an input: a hard link of --score, the watchlist, another letter case of --geo.
  const a = fresh('s7a');
  fs.mkdirSync(path.join(a, 'in')); fs.mkdirSync(path.join(a, 'g97', 'final'), { recursive: true });
  fs.writeFileSync(path.join(a, 'in', 'score.json'), '{}\n');
  fs.linkSync(path.join(a, 'in', 'score.json'), path.join(a, 'g97', 'final', 'probe-readout.txt'));
  refusesUnchanged(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97, '--score', 'in/score.json'], /output: g97\/final\/probe-readout\.txt is the input in\/score\.json/, 'hard link', a);
  const c = fresh('s7c');
  fs.mkdirSync(path.join(c, 'g97'));
  fs.copyFileSync(path.join(PLAN_DIR, 'watchlist.txt'), path.join(c, 'g97', 'score-final.movers0.txt'));
  refusesUnchanged(['final', '--data', with_('w.json', { watch: 'g97/score-final.movers0.txt' }), '--exp', PLAN_FILE, ...common97, '--geo', GEO97], /output: g97\/score-final\.movers0\.txt is the input/, 'watchlist', c);
  const b = fresh('s7b');
  fs.mkdirSync(path.join(b, 'g97', 'final'), { recursive: true });
  fs.copyFileSync(GEO97, path.join(b, 'g97', 'final', 'CONTROL-FINAL-UNION.JSON'));
  if (fs.existsSync(path.join(b, 'g97', 'final', 'control-final-union.json'))) {
    refusesUnchanged(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', 'g97/final/CONTROL-FINAL-UNION.JSON'], /output: g97\/final\/control-final-union\.json is the input/, 'letter case', b);
  }
  const runs = fresh('s7d');
  fs.cpSync(path.join(RUNS, 'synth-open'), path.join(runs, 'synth-open'), { recursive: true });
  fs.cpSync(path.join(RUNS, 'synth-final'), path.join(runs, 'synth-final'), { recursive: true });
  refusesUnchanged(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE, '--geo', GEO97, '--out', path.join(runs, 'synth-final', 'sections', SEC)], /is inside the run dir .*synth-final/, 'out in a run');
  // The wrong kind: a --json output that is a directory, a watchlist that is a directory.
  const j = fresh('s11a');
  fs.mkdirSync(path.join(j, 'g97', 'score-final.json'), { recursive: true });
  refusesUnchanged(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], /output: g97\/score-final\.json exists and is not a regular file/, 'json dir', j);
  const wdir = fresh('s11b');
  fs.mkdirSync(path.join(wdir, 'watch.txt'));
  refusesUnchanged(['final', '--data', with_('wd.json', { watch: path.join(wdir, 'watch.txt') }), '--exp', PLAN_FILE, ...common97, '--geo', GEO97], /watchlist .*watch\.txt is not a readable regular file/, 'watch dir');
  // An output a tool creates under --out (a sheets dir) that cannot be written.
  const sd = fresh('s11c');
  fs.mkdirSync(path.join(sd, 'g97', 'final', 'sheets-gained'), { recursive: true });
  fs.chmodSync(path.join(sd, 'g97', 'final', 'sheets-gained'), 0o555);
  refusesUnchanged(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], /output: g97\/final\/sheets-gained is not writable/, 'sheets dir', sd);
  fs.chmodSync(path.join(sd, 'g97', 'final', 'sheets-gained'), 0o755);
  // A tree root without the refs (a mistyped --tree-root).
  refusesUnchanged(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', RUNS, '--tree-root', path.join(WORLD, 'no-such-tree'), '--geo', GEO97], /tree root .*no-such-tree has no tools\/wpt\/refs/, 'no refs');
  // A frozen per-wave copy or a path outside tools/titan/, spelled to slip past a prefix test.
  for (const [tool, re] of [['./tools/titan/results/wave00-gate/adjudicate.mjs', /frozen per-wave copy/], ['tools/titan/../titan/results/wave00-gate/adjudicate.mjs', /frozen per-wave copy/], ['../../bin/echo', /not a tool under tools\/titan\//]]) {
    const f = writeJson(dir, 'tool.json', { ...DATA97, tools: { final: { adjudicate: { run: 'node', tool, args: ['{score}'] } } } });
    refusesUnchanged(['final', '--data', f, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], re, tool);
    const p = cli(['final', '--data', f, '--exp', PLAN_FILE, ...common97, '--geo', GEO97, '--print'], { cwd: fresh('s8p'), env: bareEnv() });
    assert.match(p.stdout, /^adjudicate .*\[run refused: /m, `${tool} marked in --print`);
  }
});

test('skeptic S6 S12 S13: --out takes every record; a refusing prediction lookup counts no rows; runs given as paths', () => {
  const cwd = fresh('s6');
  const o = path.join(fresh('s6-out'), 'records');
  const r = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97, '--out', o], { cwd, env: bareEnv() });
  assert.equal(r.status, 0, `${r.stdout}${r.stderr}`);
  assert.deepEqual(fs.readdirSync(cwd), [], 'nothing written under the cwd');
  for (const f of ['score-final.json', 'score-final.movers0.txt', 'score-final.movers0005.json', 'score-final.txt', 'adjudicate-final.txt']) assert.ok(fs.existsSync(path.join(o, f)), f);
  // A --score record kept under the out dir is an input the readers take, not an output.
  const k = fresh('s6-keep');
  fs.mkdirSync(path.join(k, 'g97', 'final'), { recursive: true });
  fs.copyFileSync(path.join(o, 'score-final.json'), path.join(k, 'g97', 'final', 'given-score.json'));
  const kept = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97, '--score', 'g97/final/given-score.json'], { cwd: k, env: bareEnv() });
  assert.equal(kept.status, 0, `${kept.stdout}${kept.stderr}`);
  // S12: the lookup refuses; its lines are not rows, its exit is printed.
  const d = writeJson(fresh('s12'), 'd.json', { ...DATA97, tools: { final: { predictionCells: { ...DEFAULT_TOOLS.final.predictionCells, args: ['lookup', '{terms}', '{pre}', '{cur}', '--no-such-flag'] } } } });
  const c = cli(['final', '--data', d, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], { cwd: fresh('s12-cwd'), env: bareEnv() });
  assert.equal(c.status, 2, `${c.stdout}${c.stderr}`);
  assert.match(c.stdout, /^prediction cells rc=2 \(no rows counted: the lookup did not finish\)$/m);
  assert.match(c.stdout, /^FINAL READ-OUT UNFINISHED — .* · did not judge: prediction cells exit 2 \(outputs/m);
  assert.doesNotMatch(c.stdout, /^rows:/m);
  // S13: runs as paths — the open record is named after the run's basename; a pre that is the base's run by path is the base.
  const dirs = fresh('s13');
  const op = cli(['open', '--data', writeJson(dirs, 'o.json', { ...DATA97, open: { ...DATA97.open, prev: path.join(RUNS, 'synth-prev'), cur: path.join(RUNS, 'synth-open') } }), '--exp', PLAN_FILE, '--tree-root', TREE], { cwd: dirs, env: bareEnv() });
  assert.equal(op.status, 0, `${op.stdout}${op.stderr}`);
  assert.ok(fs.statSync(path.join(dirs, 'g97', 'watchlist-check.synth-open.txt')).isFile(), 'record named after the basename');
  const fp = cli(['final', '--data', writeJson(dirs, 'f.json', { ...DATA97, final: { ...DATA97.final, pre: path.join(RUNS, 'synth-open') } }), '--exp', PLAN_FILE, ...common97, '--geo', GEO97], { cwd: fresh('s13-cwd'), env: bareEnv() });
  assert.equal(fp.status, 0, `${fp.stdout}${fp.stderr}`);
  assert.match(fp.stdout, /^adjudicate exit 0$/m);
});

test('skeptic S2: a census that cannot read every scored cell\'s ref records one REFUSED line (the read-out is UNFINISHED, exit 2; TITAN_DEBUG prints the stack)', () => {
  const tree = fresh('s2-tree');
  fs.cpSync(TREE, tree, { recursive: true });
  fs.rmSync(path.join(tree, 'tools', 'wpt', 'refs', 'r', SEC, 't0.png'));
  const cwd = fresh('s2');
  const r = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', RUNS, '--tree-root', tree, '--geo', GEO97], { cwd, env: { ...bareEnv(), TITAN_DEBUG: '1' } });
  assert.equal(r.status, 2, `${r.stdout}${r.stderr}`);
  assert.match(fs.readFileSync(path.join(cwd, 'g97', 'final', 'red-square-census.txt'), 'utf8'), /^REFUSED — could not finish: Error: 3 of 6 scored cells have no readable ref under .*: the census cannot count them \(exit 2; TITAN_DEBUG=1 prints the stack\)/);
  assert.match(r.stdout, /· did not judge: census \(outputs/);
  assert.match(r.stderr, /^Error: 3 of 6 scored cells have no readable ref[^\n]*\n\s+at /m, 'the stack the line promises');
});

// ---------------------------------------------------------------------------
// Round 3 (results/shared-toolkit/readout/verify.md N1–N7).

test('round 3 N1 N7: a step that did not judge leaves either read-out UNFINISHED (exit 2) — a crashed open score, a refusing probe-readout, probe→final or sheet', async () => {
  // N1: the previous run's manifest is cut short; score-gate crashes (exit 1), which scores nothing.
  const runs = await freshRuns('r3-n1-runs');
  fs.writeFileSync(path.join(runs, 'synth-prev', 'sections', SEC, 'manifest.json'), '{"wpt": {"results": {');
  const o = cli(['open', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE], { cwd: fresh('r3-n1'), env: bareEnv() });
  assert.equal(o.status, 2, `${o.stdout}${o.stderr}`);
  assert.match(o.stdout, /^score \(movers 0\.005\) +exit 1 \(did not finish: counted as 2\)$/m);
  assert.match(o.stdout, /^score \(movers 0\) +exit 1 \(did not finish: counted as 2\)$/m);
  assert.match(o.stdout, /^watchlist-check +exit 0$/m);
  assert.match(o.stdout, /^OPENING READ-OUT UNFINISHED — worst step exit 2 \(did not judge: score \(movers 0\.005\), score \(movers 0\)\)$/m);
  // Final, non-gating readers that refuse: each is named on the verdict line, exit 2.
  const dir = fresh('r3-n7');
  fs.copyFileSync(path.join(PLAN_DIR, 'watchlist.txt'), path.join(dir, 'watchlist.txt'));
  const pr = writeJson(dir, 'pr.json', { ...DATA97, final: { ...DATA97.final, args: { probeReadout: ['--no-such-flag'] } } });
  const p = cli(['final', '--data', pr, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], { cwd: fresh('r3-pr'), env: bareEnv() });
  assert.equal(p.status, 2, `${p.stdout}${p.stderr}`);
  assert.match(p.stdout, /^FINAL READ-OUT UNFINISHED — R6 \(geometry gate\) exit 0 · adjudicate exit 0 · union control exit 0 · did not judge: probe-readout exit 2 \(outputs/m);
  const ab = writeJson(dir, 'ab.json', { ...DATA97, final: { ...DATA97.final, args: { probeToFinal: ['--no-such-flag'] } } });
  const a = cli(['final', '--data', ab, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], { cwd: fresh('r3-ab'), env: bareEnv() });
  assert.equal(a.status, 2, `${a.stdout}${a.stderr}`);
  assert.match(a.stdout, /^FINAL READ-OUT UNFINISHED — R6 \(geometry gate\) exit 0 · adjudicate exit 0 · union control exit 0 · did not judge: probe → final exit 2 \(outputs/m);
  const sc = fresh('r3-sheet');
  fs.mkdirSync(path.join(sc, 'g97', 'final'), { recursive: true });
  fs.writeFileSync(path.join(sc, 'g97', 'final', 'sheets-lost'), 'a file where the sheets dir goes\n');
  const sh = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], { cwd: sc, env: bareEnv() });
  assert.equal(sh.status, 2, `${sh.stdout}${sh.stderr}`);
  assert.match(sh.stdout, /^FINAL READ-OUT UNFINISHED — R6 \(geometry gate\) exit 0 · adjudicate exit 0 · union control exit 0 · did not judge: sheets-lost exit 2 \(outputs/m);
});

test('round 3 N2 N5 N6: refused before any write — --out through a symlink or a dangling link into a run, out in the probe or previous run, the data file or plan as an output, an unreadable watchlist, a tool its runner cannot load', async () => {
  // N2: the out dir is a symlink to a dir inside the final run (the run is under the cwd, so the snapshot covers it).
  const w = await freshRuns('r3-n2');
  fs.mkdirSync(path.join(w, 'synth-final', 'rec'));
  fs.symlinkSync(path.join(w, 'synth-final', 'rec'), path.join(w, 'outlink'));
  fs.symlinkSync(path.join(w, 'synth-final', 'not-yet'), path.join(w, 'dangling'));
  const fin = (extra) => ['final', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', w, '--tree-root', TREE, '--geo', GEO97, ...extra];
  refusesUnchanged(fin(['--out', 'outlink']), /output: outlink is inside the run dir .*synth-final/, 'out symlink', w);
  refusesUnchanged(fin(['--out', 'dangling/records']), /output: dangling\/records goes through the dangling symlink .*dangling/, 'dangling out', w);
  // N6: the probe run and (open) the previous run are run dirs too.
  refusesUnchanged(fin(['--out', path.join(w, 'synth-probe', 'rec')]), /is inside the run dir .*synth-probe/, 'out in probe run', w);
  refusesUnchanged(['open', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', w, '--tree-root', TREE, '--out', path.join(w, 'synth-prev', 'rec')], /is inside the run dir .*synth-prev/, 'open out in prev run', w);
  // N6: the data file and the plan are inputs an output may not overwrite.
  const d = fresh('r3-data-out');
  fs.mkdirSync(path.join(d, 'g97', 'final'), { recursive: true });
  fs.writeFileSync(path.join(d, 'g97', 'final', 'adjudicate-final.txt'), JSON.stringify(DATA97));
  refusesUnchanged(['final', '--data', 'g97/final/adjudicate-final.txt', '--exp', PLAN_FILE, ...common97, '--geo', GEO97], /output: g97\/final\/adjudicate-final\.txt is the input g97\/final\/adjudicate-final\.txt/, 'data as output', d);
  const pl = fresh('r3-plan-out');
  fs.mkdirSync(path.join(pl, 'g97', 'final'), { recursive: true });
  fs.writeFileSync(path.join(pl, 'g97', 'final', 'probe-readout.txt'), JSON.stringify(PLAN97));
  fs.copyFileSync(path.join(PLAN_DIR, 'watchlist.txt'), path.join(pl, 'g97', 'final', 'watchlist.txt'));
  refusesUnchanged(['final', '--data', DATA_FILE, '--exp', 'g97/final/probe-readout.txt', ...common97, '--geo', GEO97], /output: g97\/final\/probe-readout\.txt is the input .*probe-readout\.txt/, 'plan as output', pl);
  // N6: a watchlist that exists but cannot be read (root reads anything: checked only as a user).
  if (!(process.getuid && process.getuid() === 0)) {
    const u = fresh('r3-unreadable');
    fs.writeFileSync(path.join(u, 'watch.txt'), `${SEC}/t1.html ios\n`);
    fs.chmodSync(path.join(u, 'watch.txt'), 0o000);
    const f = writeJson(fresh('r3-unreadable-data'), 'd.json', { ...DATA97, final: { ...DATA97.final, watch: path.join(u, 'watch.txt') } });
    refusesUnchanged(['final', '--data', f, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], /watchlist .*watch\.txt is not a readable regular file/, 'unreadable watchlist');
    fs.chmodSync(path.join(u, 'watch.txt'), 0o644);
  }
  // N5: a tools entry its runner cannot load (a folder, a README, a shell script, a node file run by python).
  for (const [run, tool, re] of [['node', 'tools/titan/fixtures', /tools\/titan\/fixtures is not a file/], ['node', 'tools/titan/README.md', /is not a node script/],
    ['node', 'tools/titan/build-hash.sh', /is not a node script/], ['python', 'tools/titan/cells.mjs', /is not a python script/]]) {
    const f = writeJson(fresh('r3-n5'), 'd.json', { ...DATA97, tools: { final: { adjudicate: { run, tool, args: ['{score}'], stdout: '{out}/adjudicate-final.txt', merge: true } } } });
    refusesUnchanged(['final', '--data', f, '--exp', PLAN_FILE, ...common97, '--geo', GEO97], re, tool);
  }
});

test('round 3 N3 N4: a re-read with --score and --out draws the sheets from the band record beside --score (an input); final.pre as another name of the base is the base', async () => {
  const cwd = fresh('r3-n3');
  const first = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97, '--out', 'o1'], { cwd, env: bareEnv() });
  assert.equal(first.status, 0, `${first.stdout}${first.stderr}`);
  const re = cli(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97, '--score', 'o1/score-final.json', '--out', 'o2'], { cwd, env: bareEnv() });
  assert.equal(re.status, 0, `${re.stdout}${re.stderr}`);
  assert.match(re.stdout, /^1 cells → 1 sheet\(s\) in o2\/sheets-gained$/m);
  assert.ok(fs.existsSync(path.join(cwd, 'o2', 'sheets-gained', 'gained-index.txt')), 'the sheets are drawn under --out');
  // The band record beside --score is read by the sheets: an output that is it (a hard link) is refused.
  fs.mkdirSync(path.join(cwd, 'o3'));
  fs.linkSync(path.join(cwd, 'o1', 'score-final.movers0005.json'), path.join(cwd, 'o3', 'probe-readout.txt'));
  refusesUnchanged(['final', '--data', DATA_FILE, '--exp', PLAN_FILE, ...common97, '--geo', GEO97, '--score', 'o1/score-final.json', '--out', 'o3'], /output: o3\/probe-readout\.txt is the input o1\/score-final\.movers0005\.json/, 'band record as output', cwd);
  // N4: final.pre names the base's run through a symlink with another name; score-gate gets the base's dir.
  const runs = await freshRuns('r3-n4-runs');
  const dir = fresh('r3-n4');
  fs.symlinkSync(path.join(runs, 'synth-open'), path.join(dir, 'alias-run'));
  const f = writeJson(dir, 'd.json', { ...DATA97, final: { ...DATA97.final, pre: path.join(dir, 'alias-run') } });
  const r = cli(['final', '--data', f, '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE, '--geo', GEO97], { cwd: dir, env: bareEnv() });
  assert.equal(r.status, 0, `${r.stdout}${r.stderr}`);
  assert.match(r.stdout, /^adjudicate exit 0$/m);
  assert.match(fs.readFileSync(path.join(dir, 'g97', 'score-final.movers0.txt'), 'utf8'), /synth-open/);
  assert.doesNotMatch(fs.readFileSync(path.join(dir, 'g97', 'score-final.movers0.txt'), 'utf8'), /alias-run/);
});

// ---------------------------------------------------------------------------
// Round 4 (results/shared-toolkit/readout/verify3.md A–D, cross/verdict-integrity.md S1, S4).

// Each reader's documented exits: the step, its DEFAULT tool, a phrase of that
// tool's header that documents the exits, and the verdict exits read from it.
const DOCUMENTED_EXITS = [
  ['scoreOfRecord', 'tools/titan/score-gate.mjs', 'Exit codes: 0 diff computed', [0]],
  ['scoreReadout', 'tools/titan/score-gate.mjs', 'Exit codes: 0 diff computed', [0]],
  ['scoreOpen', 'tools/titan/score-gate.mjs', 'Exit codes: 0 diff computed', [0]],
  ['scoreOpenMovers0', 'tools/titan/score-gate.mjs', 'Exit codes: 0 diff computed', [0]],
  ['geometry', 'tools/titan/geometry/gate.py', '3 no gating FAIL but a gating key is UNMEASURED', [0, 1, 3]],
  ['adjudicate', 'tools/titan/adjudicate.mjs', '1 = a rule broke', [0, 1]],
  ['probeReadout', 'tools/titan/probe-readout.mjs', '3 nothing fired but a listed section is missing', [0, 1, 3]],
  ['control', 'tools/titan/control-check.mjs', '1 a capture or wire document changed outside the plan', [0, 1]],
  ['controlOpen', 'tools/titan/control-check.mjs', '1 a capture or wire document changed outside the plan', [0, 1]],
  ['probeToFinal', 'tools/titan/ab-diff.mjs', 'Exit: 0 read-out printed · 2 usage error', [0]],
  ['sheets', 'tools/titan/review-sheets.mjs', 'Exit 1 is never produced', [0]],
  ['predictionCells', 'tools/titan/cells.mjs', 'Exit codes: 0 done; 2 usage error', [0]],
  ['watchlist', 'tools/titan/watchlist-check.mjs', '1 some line unmatched', [0, 1]],
];

test('round 4 A (unit): countedExit is each reader\'s DOCUMENTED exits — every (step, exit) pair pinned, no default', () => {
  const spawned = [...STEP_IDS.final, ...STEP_IDS.open].filter(id => !DEFAULT_TOOLS.final[id]?.lib && !DEFAULT_TOOLS.open[id]?.lib);
  assert.deepEqual(DOCUMENTED_EXITS.map(r => r[0]).sort(), [...new Set(spawned)].sort(), 'one row per spawned step');
  for (const [step, tool, phrase, verdicts] of DOCUMENTED_EXITS) {
    const t = DEFAULT_TOOLS.final[step] || DEFAULT_TOOLS.open[step];
    assert.equal(t.tool, tool, `${step} runs ${tool}`);
    assert.ok(fs.readFileSync(path.join(REPO_ROOT, tool), 'utf8').includes(phrase), `${tool} still documents "${phrase}"`);
    for (const rc of [0, 1, 2, 3, 4, 7, 137, null, undefined, '0']) {
      assert.equal(countedExit(step, rc), verdicts.includes(rc) ? rc : 2, `${step} exit ${rc}`);
    }
  }
  assert.throws(() => countedExit('noSuchStep', 0), /no documented verdict exits for step "noSuchStep"/);
});

// A run whose final manifest lost t1's ios score: the predicted cell is
// unmeasured, so probe-readout exits 3 (nothing fired, a prediction row unmeasured).
async function unmeasuredWorld(label) {
  const runs = await freshRuns(label);
  const m = path.join(runs, 'synth-final', 'sections', SEC, 'manifest.json');
  const man = JSON.parse(fs.readFileSync(m, 'utf8'));
  delete man.wpt.results[`css/${SEC}/t1.html`].browserRef.diffs['ios-ref'];
  fs.writeFileSync(m, JSON.stringify(man));
  const dir = fresh(`${label}-plans`);
  fs.copyFileSync(path.join(PLAN_DIR, 'watchlist.txt'), path.join(dir, 'watchlist.txt'));
  const fails = writeJson(dir, 'fails.json', PLAN97);                                                    // adjudicate R2: unexpected unmeasured
  const holds = writeJson(dir, 'holds.json', { ...PLAN97, expected: { ...PLAN97.expected, unmeasuredNow: [`${SEC}/t1.html ios`] } });
  return { runs, fails, holds };
}

test('round 4 A C: probe-readout exit 3 is its verdict (FAILS / HOLDS by the gating legs); exit 3 from adjudicate, the control or the cells lookup did not judge', async () => {
  const { runs, fails, holds } = await unmeasuredWorld('r4-a');
  const fin = (plan, data = DATA_FILE) => cli(['final', '--data', data, '--exp', plan, '--runs-root', runs, '--tree-root', TREE, '--geo', GEO97], { cwd: fresh('r4-a-cwd'), env: bareEnv() });
  // B1: adjudicate fails R2; probe-readout judged (exit 3) → FAILS, exit 1.
  const b1 = fin(fails);
  assert.equal(b1.status, 1, `${b1.stdout}${b1.stderr}`);
  assert.match(b1.stdout, /^adjudicate exit 1$/m);
  assert.match(b1.stdout, /^rc=3$/m, 'probe-readout exit 3');
  assert.match(b1.stdout, /^FINAL READ-OUT FAILS — R6 \(geometry gate\) exit 0 · adjudicate exit 1 · union control exit 0 \(outputs/m);
  // B2: the unmeasured cell is expected; every gating leg holds, probe-readout's 3 is non-gating → HOLDS, exit 0.
  const b2 = fin(holds);
  assert.equal(b2.status, 0, `${b2.stdout}${b2.stderr}`);
  assert.match(b2.stdout, /^rc=3$/m);
  assert.match(b2.stdout, /^FINAL READ-OUT HOLDS — R6 \(geometry gate\) exit 0 · adjudicate exit 0 · union control exit 0 \(outputs/m);
  // C: the same exit 3 from a step whose reader documents no 3 is "did not judge" (counted 2) — a gating leg or not.
  const probeAs = (step, stdout) => writeJson(fresh('r4-c'), 'd.json', { ...DATA97, tools: { final: { [step]: { run: 'node', tool: 'tools/titan/probe-readout.mjs', args: ['{score}', '{plan}', '--base', '{preId}'], stdout, merge: true } } } });
  const adj = fin(holds, probeAs('adjudicate', '{out}/adjudicate-final.txt'));
  assert.equal(adj.status, 2, `${adj.stdout}${adj.stderr}`);
  assert.match(adj.stdout, /^FINAL READ-OUT UNFINISHED — R6 \(geometry gate\) exit 0 · adjudicate exit 3 · union control exit 0 \(outputs/m);
  const ctl = fin(holds, probeAs('control', '{out}/control-final-union.txt'));
  assert.equal(ctl.status, 2, `${ctl.stdout}${ctl.stderr}`);
  assert.match(ctl.stdout, /^FINAL READ-OUT UNFINISHED — R6 \(geometry gate\) exit 0 · adjudicate exit 0 · union control exit 3 \(outputs/m);
  const pc = fin(holds, probeAs('predictionCells', '{out}/prediction-cells.txt'));
  assert.equal(pc.status, 2, `${pc.stdout}${pc.stderr}`);
  assert.match(pc.stdout, /^prediction cells rc=3 \(no rows counted: the lookup did not finish\)$/m);
  assert.match(pc.stdout, /^FINAL READ-OUT UNFINISHED — R6 \(geometry gate\) exit 0 · adjudicate exit 0 · union control exit 0 · did not judge: prediction cells exit 3 \(outputs/m);
});

test('round 4 S1: a --score / --geo record (or the band record beside --score) of ANOTHER run is refused before any write', async () => {
  const runs = await freshRuns('r4-s1-runs');
  await makeRun(runs, 'synth-bad', { 't1 ios': [0.5, false, [60, 120, 230]], 't0 web': [0.4, false, [40, 90, 200]], 't0 android': [0.4, false, [40, 90, 200]] });
  const cwd = fresh('r4-s1');
  const dir = fresh('r4-s1-data');
  const bad = writeJson(dir, 'bad.json', { ...DATA97, final: { ...DATA97.final, cur: 'synth-bad' } });
  const geoBad = writeJson(dir, 'geo-bad.json', { run: 'synth-bad', base: 'synth-open', rows: [], gatingFail: [], gatingUnmeasured: [] });
  const fin = (data, extra) => ['final', '--data', data, '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE, ...extra];
  // The good run's own records, and the bad run read with its own records: a verdict each.
  const good = cli(fin(DATA_FILE, ['--geo', GEO97, '--out', 'good']), { cwd, env: bareEnv() });
  assert.equal(good.status, 0, `${good.stdout}${good.stderr}`);
  const own = cli(fin(bad, ['--geo', geoBad, '--out', 'bad']), { cwd, env: bareEnv() });
  assert.equal(own.status, 1, `${own.stdout}${own.stderr}`);
  assert.match(own.stdout, /^FINAL READ-OUT FAILS /m);
  // The repro: the bad run handed the GOOD run's records — refused (it read HOLDS, exit 0).
  refusesUnchanged(fin(bad, ['--score', 'good/score-final.json', '--geo', GEO97]), /REFUSED — --score good\/score-final\.json is a record of synth-open → synth-final, but this read-out is of synth-open → synth-bad \(final\.pre → final\.cur, by run dir\)/, 'both stale', cwd);
  refusesUnchanged(fin(bad, ['--geo', GEO97]), /--geo .*geo97\.json is a record of synth-open → synth-final, but this read-out is of synth-open → synth-bad/, 'stale geo', cwd);
  refusesUnchanged(fin(bad, ['--score', 'good/score-final.json', '--geo', geoBad]), /--score good\/score-final\.json is a record of synth-open → synth-final/, 'stale score', cwd);
  // The band record beside --score is read by the sheets: it must be this run's too.
  fs.mkdirSync(path.join(cwd, 'mix'));
  fs.copyFileSync(path.join(cwd, 'bad', 'score-final.json'), path.join(cwd, 'mix', 'score-final.json'));
  fs.copyFileSync(path.join(cwd, 'good', 'score-final.movers0005.json'), path.join(cwd, 'mix', 'score-final.movers0005.json'));
  refusesUnchanged(fin(bad, ['--score', 'mix/score-final.json', '--geo', geoBad]), /the band record beside --score, mix\/score-final\.movers0005\.json is a record of synth-open → synth-final, but this read-out is of synth-open → synth-bad/, 'stale band record', cwd);
  // A record naming the right run by another spelling (a path, as gate.py wrote it when handed one) is not the canonical id.
  const geoPath = writeJson(dir, 'geo-path.json', { run: path.join(runs, 'synth-bad'), base: 'synth-open', rows: [], gatingFail: [] });
  refusesUnchanged(fin(bad, ['--geo', geoPath]), /--geo .*geo-path\.json is a record of synth-open → .*synth-bad, but this read-out is of synth-open → synth-bad/, 'geo by path', cwd);
  refusesUnchanged(fin(bad, ['--geo', writeJson(dir, 'geo-base.json', { run: 'synth-bad', base: 'synth-prev', rows: [] })]), /is a record of synth-prev → synth-bad/, 'geo of another base', cwd);
  refusesUnchanged(fin(bad, ['--score', writeJson(dir, 'noprev.json', { cur: 'synth-bad' }), '--geo', geoBad]), /noprev\.json is a record of undefined → synth-bad/, 'score without prev', cwd);
  // The bad run's own records, re-read: judged, FAILS (exit 1) as when scored fresh.
  const reread = cli(fin(bad, ['--score', 'bad/score-final.json', '--geo', geoBad, '--out', 'reread']), { cwd, env: bareEnv() });
  assert.equal(reread.status, 1, `${reread.stdout}${reread.stderr}`);
});

test('round 4 S4: a current or previous run named by PATH is judged exactly like the same run named by id (canonical ids reach the paired readers)', async () => {
  const runs = await freshRuns('r4-s4-runs');
  await makeRun(runs, 'synth-bad', { 't1 ios': [0.5, false, [60, 120, 230]], 't0 web': [0.4, false, [40, 90, 200]] });
  const dir = fresh('r4-s4-data');
  const geoBad = writeJson(dir, 'geo-bad.json', { run: 'synth-bad', base: 'synth-open', rows: [], gatingFail: [], gatingUnmeasured: [] });
  const last = (r) => r.stdout.split('\n').filter(l => l.startsWith('FINAL READ-OUT')).join('\n');
  const read = (cur, geo, extra = {}) => {
    const cwd = fresh('r4-s4');
    fs.symlinkSync(runs, path.join(cwd, 'runs'));        // a link in the scratch cwd to the scratch runs (never into CAMP)
    const f = writeJson(cwd, 'd.json', { ...DATA97, final: { ...DATA97.final, cur, ...extra } });
    return cli(['final', '--data', f, '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE, '--geo', geo], { cwd, env: bareEnv() });
  };
  for (const [name, geo, exit] of [['synth-final', GEO97, 0], ['synth-bad', geoBad, 1]]) {
    const byId = read(name, geo);
    assert.equal(byId.status, exit, `${name} by id: ${byId.stdout}${byId.stderr}`);
    for (const spelled of [path.join(runs, name), `runs/${name}`, `${path.join(runs, name)}/`, `runs/./${name}/.`]) {
      const byPath = read(spelled, geo);
      assert.equal(byPath.status, exit, `${spelled}: ${byPath.stdout}${byPath.stderr}`);
      assert.equal(last(byPath), last(byId), `${spelled}: the same verdict line`);
    }
  }
  // The commands: the geometry gate gets the canonical id (it finds the same dir), adjudicate / probe-readout --base the base's id.
  const p = cli(['final', '--data', writeJson(dir, 'p.json', { ...DATA97, final: { ...DATA97.final, cur: path.join(runs, 'synth-final') } }), '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE, '--print'], { cwd: fresh('r4-s4-print'), env: bareEnv() });
  assert.equal(p.status, 0, p.stderr);
  assert.match(p.stdout, /^geometry +\S+ -B tools\/titan\/geometry\/gate\.py synth-final --exp \S+ --base synth-open --json /m);
  // A run outside every runs root (named by path only): the gate gets its dir, which is all it can resolve.
  const outside = fresh('r4-s4-outside');
  fs.cpSync(path.join(runs, 'synth-final'), path.join(outside, 'synth-elsewhere'), { recursive: true });
  const q = cli(['final', '--data', writeJson(dir, 'q.json', { ...DATA97, final: { ...DATA97.final, cur: path.join(outside, 'synth-elsewhere') } }), '--exp', PLAN_FILE, '--runs-root', runs, '--tree-root', TREE, '--print'], { cwd: fresh('r4-s4-print2'), env: bareEnv() });
  assert.equal(q.status, 0, q.stderr);
  assert.ok(q.stdout.includes(` tools/titan/geometry/gate.py ${path.join(outside, 'synth-elsewhere')} --exp `), q.stdout);
  // The previous run by path, with a plan that has no base: adjudicate and probe-readout get its id (they compare the string with the score record's prev).
  const nobase = writeJson(dir, 'nobase.json', { ...PLAN97, base: undefined });
  fs.copyFileSync(path.join(PLAN_DIR, 'watchlist.txt'), path.join(dir, 'watchlist.txt'));
  const cwd = fresh('r4-s4-nobase');
  const nb = cli(['final', '--data', writeJson(cwd, 'd.json', { ...DATA97, final: { ...DATA97.final, pre: path.join(runs, 'synth-open') } }), '--exp', nobase, '--runs-root', runs, '--tree-root', TREE, '--geo', GEO97], { cwd, env: bareEnv() });
  assert.equal(nb.status, 0, `${nb.stdout}${nb.stderr}`);
  assert.match(nb.stdout, /^adjudicate exit 0$/m);
  assert.match(nb.stdout, /^FINAL READ-OUT HOLDS /m);
  const nbp = cli(['final', '--data', path.join(cwd, 'd.json'), '--exp', nobase, '--runs-root', runs, '--tree-root', TREE, '--print'], { cwd: fresh('r4-s4-nobase-print'), env: bareEnv() });
  assert.match(nbp.stdout, /^adjudicate +node tools\/titan\/adjudicate\.mjs \S+ --exp \S+ --base synth-open --geometry /m);
  assert.match(nbp.stdout, /^probeReadout +node tools\/titan\/probe-readout\.mjs \S+ --exp \S+ --base synth-open > /m);
  assert.match(nbp.stdout, / tools\/titan\/geometry\/gate\.py synth-final --exp \S+ --base synth-open --json /);
});

test('round 4 D: an out dir that exists BELOW a link into a run is refused before any write', async () => {
  const w = await freshRuns('r4-d');
  fs.mkdirSync(path.join(w, 'synth-final', 'rec', 'deep'), { recursive: true });
  fs.symlinkSync(path.join(w, 'synth-final', 'rec'), path.join(w, 'outlink'));
  const fin = (extra) => ['final', '--data', DATA_FILE, '--exp', PLAN_FILE, '--runs-root', w, '--tree-root', TREE, '--geo', GEO97, ...extra];
  refusesUnchanged(fin(['--out', 'outlink/deep']), /output: outlink\/deep is inside the run dir .*synth-final/, 'existing dir below a link', w);
  refusesUnchanged(fin(['--out', 'outlink/deep/new']), /output: outlink\/deep\/new is inside the run dir .*synth-final/, 'new dir below a link', w);
  assert.deepEqual(fs.readdirSync(path.join(w, 'synth-final', 'rec', 'deep')), [], 'nothing written in the run');
});

// ---------------------------------------------------------------------------
// Local-run goldens: the wave-55 read-outs, replayed into a mirrored cwd.

// A cwd that mirrors the relative record paths, so as-typed paths in the
// records ("json → tools/titan/results/…") come out as they did, and nothing
// is written into the tracked per-wave folder.
function mirror(files) {
  const m = fresh('mirror');
  for (const [rel, src] of files) {
    fs.mkdirSync(path.dirname(path.join(m, rel)), { recursive: true });
    fs.copyFileSync(path.join(REPO_ROOT, src), path.join(m, rel));
  }
  return m;
}
const same = (m, rel, label) => assert.ok(fs.readFileSync(path.join(m, rel)).equals(fs.readFileSync(path.join(REPO_ROOT, rel))), `${label || rel} IDENTICAL`);
const localInputs = (t, ids) => {
  for (const id of ids) if (!localRunOrSkip(t, id, { source: 'tools/titan/fixtures/readout/goldens.json' })) return false;
  return !!localTreeOrSkip(t);
};

test('local golden: wave-55 final with the records given — 10 text records IDENTICAL, stdout PROJECTION(drop-probe-to-final-line)', (t) => {
  const g = GOLDENS.final;
  if (!localInputs(t, [D55.final.cur, D55.open.cur])) return;
  const m = mirror(g.copy.map(rel => [rel, rel]));
  const r = cli(['final', '--data', W55, '--wave', g.wave, '--score', g.score, '--geo', g.geo], { cwd: m });
  assert.equal(r.status, 0, r.stderr);
  // The census line embeds the run dir it read (the record: this machine's
  // campaign path). Where the run sits at that path the record is IDENTICAL;
  // elsewhere it is compared after its run-dir prefix (PROJECTION), so the
  // golden holds on any machine that has the run.
  const runDir = resolveRun(D55.final.cur);
  const head = (dir) => `red-square census ${dir}: `;
  let censusTail = null, recDir = null;
  for (const rel of g.identical) {
    if (!rel.endsWith('/red-square-census.txt')) { same(m, rel); continue; }
    const want = fs.readFileSync(path.join(REPO_ROOT, rel), 'utf8');
    const got = fs.readFileSync(path.join(m, rel), 'utf8');
    recDir = want.slice('red-square census '.length, want.indexOf(': scored cells '));
    assert.ok(got.startsWith(head(runDir)), `the census line names the run dir it read: ${got.slice(0, 160)}`);
    censusTail = want.slice(head(recDir).length);
    if (recDir === runDir) same(m, rel); else assert.equal(got.slice(head(runDir).length), censusTail, 'census PROJECTION(run-dir-prefix)');
  }
  assert.ok(censusTail !== null, 'the census record is compared');
  const want = fs.readFileSync(path.join(REPO_ROOT, g.stdoutRecord), 'utf8').split('\n');
  const got = r.stdout.split('\n');
  assert.equal(got.length, want.length);
  for (let i = 0; i < want.length; i++) {
    if (i + 1 === g.dropLine) continue;
    if (recDir !== runDir && want[i].startsWith(head(recDir))) assert.equal(got[i], cutBytes(head(runDir) + censusTail.replace(/\n$/, ''), 200), `stdout line ${i + 1} (census, run-dir prefix)`);
    else assert.equal(got[i], want[i], `stdout line ${i + 1}`);
  }
  assert.equal(got[g.dropLine - 1], g.dropLineNow, 'the probe run is absent here');
});

test('local golden: wave-55 final scoring mode — score-final.{json,movers0.txt,movers0005.json,txt} IDENTICAL (746-line watchlist)', (t) => {
  const g = GOLDENS.scoring;
  if (!localInputs(t, [D55.final.cur, D55.open.cur])) return;
  const m = mirror([[g.geo, g.geo], [g.watchAs, g.watchFrom]]);
  const r = cli(['final', '--data', W55, '--wave', g.wave, '--geo', g.geo], { cwd: m });
  assert.equal(r.status, 0, r.stderr);
  for (const rel of g.identical) same(m, rel);
});

// control-open was written by the wave-54 copy; the shared control-check
// prints the newer v1 keys. PROJECTION(v1-keys), as control-check's own golden
// (results/shared-toolkit/control-check/_note.md row O): txt — on "total "
// lines the suffix ", N may-move, N ring-fenced" is dropped; json — the keys
// missingCarriers, mayMove, ringFenced, totals.<pf>.{mayMove,ringFenced} and
// sections.<sec>.<pf>.{mayMove,ringFenced}; then bytes.
function v1Txt(s) { return s.split('\n').map(l => (l.startsWith('total ') ? l.replace(/, \d+ may-move, \d+ ring-fenced\)$/, ')') : l)).join('\n'); }
function v1Json(o) {
  const c = JSON.parse(JSON.stringify(o));
  for (const k of ['missingCarriers', 'mayMove', 'ringFenced']) delete c[k];
  for (const tot of Object.values(c.totals)) { delete tot.mayMove; delete tot.ringFenced; }
  for (const row of Object.values(c.sections)) for (const pf of Object.values(row)) { delete pf.mayMove; delete pf.ringFenced; }
  return c;
}

test('local golden: wave-55 open — 6 records IDENTICAL, control-open PROJECTION(v1-keys)', (t) => {
  const g = GOLDENS.open;
  if (!localInputs(t, [D55.open.prev, D55.open.cur])) return;
  const m = mirror([[g.watch, g.watch]]);
  fs.mkdirSync(path.join(m, G55), { recursive: true });
  const r = cli(['open', '--data', W55, '--wave', g.wave], { cwd: m });
  assert.equal(r.status, 0, r.stderr);
  for (const rel of g.identical) same(m, rel);
  const txt = (base) => fs.readFileSync(path.join(base, g.controlTxt), 'utf8');
  assert.equal(v1Txt(txt(m)), txt(REPO_ROOT), 'control-open.txt after v1-keys');
  assert.notEqual(txt(m), txt(REPO_ROOT), 'the projection is needed (the shared reader prints the v1 suffix)');
  const shared = JSON.parse(fs.readFileSync(path.join(m, g.controlJson), 'utf8'));
  assert.equal(JSON.stringify(v1Json(shared), null, 1), fs.readFileSync(path.join(REPO_ROOT, g.controlJson), 'utf8'), 'control-open.json after v1-keys, then bytes');
});

test('forward use: no wave literal in a code line of readout.mjs or readout-lib.mjs (and the files split out of them)', () => {
  for (const f of ['readout.mjs', 'readout-lib.mjs', 'readout-verdict.mjs', 'readout-prepare.mjs', 'readout-run.mjs', 'readout-paths.mjs']) {
    const hits = fs.readFileSync(path.join(TITAN_DIR, f), 'utf8').split('\n')
      .map((l, i) => [i + 1, l]).filter(([, l]) => /wave[0-9]{2}/.test(l) && !l.trim().startsWith('//'));
    assert.deepEqual(hits, [], `${f}: wave literals in code`);
  }
});

// ---------------------------------------------------------------------------
// The stage-1 / stage-2 probe read-out (`readout.mjs probe`, round 4 F5).
// Wave 55's stage runner (stage-readout55.sh) is lost, so there is no byte
// golden. The mode is pinned instead by a DIFFERENTIAL against the plan's own
// command strings: fixtures/readout/probe97/expectations.json is the plan the
// shared plan-build.py writes for fixtures/plan/synthetic (a wave 97 that does
// not exist); its stage1Probe.readOut / probeRun.readOut strings are run one by
// one, as written, from a mirror tree, and `readout.mjs probe` must render the
// same commands and write the same records, byte for byte.
const P97 = path.join(FIX, 'probe97');
const P97_PLAN = JSON.parse(fs.readFileSync(path.join(P97, 'expectations.json'), 'utf8'));
const P97_REL = 'tools/titan/results/wave97-plan/expectations.json';      // where the plan says it lives (its planDir)
const P97_GATE = 'tools/titan/results/wave97-gate';                       // the plan's gateDir
const P97_SPEC = JSON.parse(fs.readFileSync(path.join(TITAN_DIR, 'fixtures', 'plan', 'synthetic', 'run.json'), 'utf8'));
const P97_CAP = { web: 'screenshots', ios: 'ios-screenshots', android: 'android-screenshots' };
// One run of the synthetic plan: run.json's scores (with `scores` overrides),
// EMPTY captures (identical bytes everywhere) except the PNGs in `pngs`.
async function probeRun(runs, name, { scores = {}, pngs = {} } = {}) {
  for (const [sec, tests] of Object.entries(P97_SPEC.sections)) {
    const sd = path.join(runs, name, 'sections', sec);
    const results = {};
    for (const [t, plats] of Object.entries(tests)) {
      const diffs = {};
      for (const [pf, v0] of Object.entries(plats)) {
        const v = scores[`${sec}/${t} ${pf}`] || v0;
        if (v) diffs[`${pf}-ref`] = { ssim: v[0], wptPass: v[1] };
        const f = path.join(sd, P97_CAP[pf], `wpt__${sec}__${t}.png`);
        fs.mkdirSync(path.dirname(f), { recursive: true });
        if (pngs[`${sec}/${t} ${pf}`]) await png(f, pngs[`${sec}/${t} ${pf}`]); else fs.writeFileSync(f, '');
      }
      results[`css/${sec}/${t}.html`] = { browserRef: { diffs } };
    }
    fs.writeFileSync(path.join(sd, 'manifest.json'), JSON.stringify({ wpt: { results } }));
    fs.writeFileSync(path.join(sd, 'tests.list'), Object.keys(tests).map(t => `css/${sec}/${t}.html`).join('\n') + '\n');
  }
}
// The mirror: the plan at its planDir, the runs in the mirror's OWN runs dir
// (the copied tools read only that), COPIES of the top-level tools (the plan's
// strings name tools/titan/<tool> relative to the cwd) and the workspace
// node_modules. Built once; every test that writes uses its own --out or
// removes what it wrote.
//   synth-open   the base
//   synth-pre    a1 ios f 0.93 → P 0.96 with its carrier capture changed: HOLDS
//   synth-probe  a1 ios unchanged (rule 3 fires: below the 0.95 floor) and a2 web
//                — must-not-move, no carrier — changed (a leak): FAILS
let probeMirror = null;
async function probeWorld() {
  if (probeMirror) return probeMirror;
  const m = fresh('probe97');
  const t = path.join(m, 'tools', 'titan');
  fs.mkdirSync(path.join(t, 'results', 'wave97-plan'), { recursive: true });
  for (const f of ['expectations.json', 'watchlist.txt']) fs.copyFileSync(path.join(P97, f), path.join(t, 'results', 'wave97-plan', f));
  for (const e of fs.readdirSync(TITAN_DIR)) if (fs.statSync(path.join(TITAN_DIR, e)).isFile()) fs.copyFileSync(path.join(TITAN_DIR, e), path.join(t, e));
  if (fs.existsSync(path.join(REPO_ROOT, 'node_modules'))) fs.symlinkSync(path.join(REPO_ROOT, 'node_modules'), path.join(m, 'node_modules'));
  const runs = path.join(t, 'runs');
  const A = [40, 90, 200], B = [60, 120, 230];
  await probeRun(runs, 'synth-open', { pngs: { 'sec-a/a1 ios': A, 'sec-a/a2 web': A } });
  await probeRun(runs, 'synth-pre', { scores: { 'sec-a/a1 ios': [0.96, true] }, pngs: { 'sec-a/a1 ios': B, 'sec-a/a2 web': A } });
  await probeRun(runs, 'synth-probe', { pngs: { 'sec-a/a1 ios': A, 'sec-a/a2 web': B } });
  probeMirror = { m, runs, env: { ...bareEnv(), TITAN_RUNS_ROOT: runs } };
  return probeMirror;
}
// The geometry gate needs PIL and real geometry keys (no CI test executes
// gate.py, see FOLLOW-UPS), so a RUN of the probe read-out on the synthetic
// plan stands probe-readout in for it through the tools table; its rendered
// DEFAULT command is still compared with the plan's string (--print).
const GEO_STANDIN = { run: 'node', tool: 'tools/titan/probe-readout.mjs', args: ['{out}/score.json', '{plan}', '--sections', '{sections}'], stdout: '{out}/geometry.txt' };
const probeData = (dir, extra = {}) => writeJson(dir, 'probe.json', { gateDir: P97_GATE, tools: { probe: { geometry: GEO_STANDIN } }, ...extra });
const planCmd = (s) => s.split('   (')[0];        // the plan's prose follows three spaces and "("

test('probe (unit): steps(\'probe\') renders the plan\'s five readOut commands in the plan\'s order; {stage1} only on stage 1; the verdict never HOLDS over a refused step', () => {
  // the step order is the plan's readOut key order (minus its two prose keys)
  for (const k of Object.values(PROBE_STAGES)) assert.deepEqual(STEP_IDS.probe, Object.keys(P97_PLAN[k].readOut).filter(x => x !== 'order' && x !== 'records'));
  assert.deepEqual(PROBE_STAGES, { 1: 'stage1Probe', 2: 'probeRun' });
  assert.equal(PROBE_AB_THRESHOLD, '0.002');
  assert.ok(VALUE_KEYS.includes('sections') && TOKEN_KEYS.includes('{stage1}'));
  const vals = { pre: 'PRE', cur: 'CUR', preDir: 'PREDIR', curDir: 'CURDIR', preRun: 'PRERUN', curRun: 'CURRUN', out: 'OUT', watch: 'W', abThreshold: 'T', sections: 'S1,S2' };
  const show = (stage1) => {
    const list = steps('probe', { tools: DEFAULT_TOOLS.probe, vals, tokens: { plan: ['--exp', 'PLAN'], python: ['PY', '-B'], runsRoot: [], treeRoot: [], stage1 }, extra: { controls: ['--x'] } });
    return Object.fromEntries(list.map(s => [s.id, `${s.cmd.argv.join(' ')}${s.cmd.stdout ? ` > ${s.cmd.stdout}` : ''}${s.cmd.merge ? ' 2>&1' : ''}`]));
  };
  assert.deepEqual(show(['--stage1']), {
    abDiff: 'node tools/titan/ab-diff.mjs PRE CUR --threshold T > OUT/abdiff.txt',
    score: 'node tools/titan/score-gate.mjs PREDIR CURDIR --watch W --movers 0 --json OUT/score.json > OUT/score.movers0.txt',
    floors: 'node tools/titan/probe-readout.mjs OUT/score.json --exp PLAN --sections S1,S2 --stage1 > OUT/floors.txt',
    controls: 'node tools/titan/control-check.mjs PRE CUR --exp PLAN --sections S1,S2 --json OUT/controls.json --x > OUT/controls.txt',
    geometry: 'PY -B tools/titan/geometry/gate.py CURRUN --exp PLAN --base PRERUN --sections S1,S2 --json OUT/geometry.json > OUT/geometry.txt',
  });
  assert.equal(show([]).floors, 'node tools/titan/probe-readout.mjs OUT/score.json --exp PLAN --sections S1,S2 > OUT/floors.txt');
  // the readers' documented verdict exits; anything else did not judge
  assert.deepEqual([0, 1, 2, 3, 7, null].map(rc => countedExit('abDiff', rc)), [0, 2, 2, 2, 2, 2]);
  assert.deepEqual([0, 1, 2, 3, 7, null].map(rc => countedExit('score', rc)), [0, 2, 2, 2, 2, 2]);
  assert.deepEqual([0, 1, 2, 3, 7, null].map(rc => countedExit('floors', rc)), [0, 1, 2, 3, 2, 2]);
  assert.deepEqual([0, 1, 2, 3, 7, null].map(rc => countedExit('controls', rc)), [0, 1, 2, 2, 2, 2]);
  const v = (...a) => { const r = probeVerdict(...a); return `${r.word} ${r.exit}`; };
  assert.equal(v(0, 0, 0), 'HOLDS 0');
  assert.equal(v(1, 0, 0), 'FAILS 1');
  assert.equal(v(0, 1, 0), 'FAILS 1');
  assert.equal(v(0, 0, 1), 'FAILS 1');
  assert.equal(v(3, 0, 0), 'FAILS 1');          // a listed section / gating cell unmeasured: the stage did not show the unit holds
  assert.equal(v(0, 0, 3), 'FAILS 1');
  assert.equal(v(0, 2, 0), 'UNFINISHED 2');
  assert.equal(v(1, 2, 1), 'UNFINISHED 2');     // a refusal beside a failing verdict is still UNFINISHED
  assert.equal(v(0, 0, 0, ['abDiff exit 2']), 'UNFINISHED 2');
  assert.equal(v(1, 0, 0, ['abDiff exit 2']), 'UNFINISHED 2');
  assert.equal(v(0, undefined, 0), 'UNFINISHED 2');
});

test('probe differential (CI): each stage\'s rendered commands equal the plan\'s readOut strings, and the plan\'s strings run one by one write byte-identical records with the same exits (stage 1 HOLDS, stage 2 FAILS)', async () => {
  const { m, env } = await probeWorld();
  const d0 = writeJson(fresh('p-diff'), 'probe.json', { gateDir: P97_GATE });
  for (const [stage, key, want] of [['1', 'stage1Probe', 0], ['2', 'probeRun', 1]]) {
    const ro = P97_PLAN[key].readOut;
    const run = P97_PLAN[key].runId;
    // (1) the commands: --print with the DEFAULT table, line for line
    const pr = cli(['probe', '--data', d0, '--exp', P97_REL, '--stage', stage, '--print'], { cwd: m, env });
    assert.equal(pr.status, 0, pr.stderr);
    const lines = pr.stdout.trimEnd().split('\n');
    assert.deepEqual(lines.map(l => l.split('  ')[0]), STEP_IDS.probe);
    for (const l of lines) {
      const id = l.split('  ')[0];
      const toks = l.slice(id.length + 2).split(' ');
      // score-gate gets the resolved run dirs (it reads no runs root; its records print basenames)
      if (id === 'score') { assert.equal(toks[2], path.join(m, 'tools', 'titan', 'runs', P97_PLAN.base)); assert.equal(toks[3], path.join(m, 'tools', 'titan', 'runs', run)); toks[2] = path.basename(toks[2]); toks[3] = path.basename(toks[3]); }
      assert.equal(toks.join(' '), planCmd(ro[id]), `stage ${stage} ${id}`);
    }
    // (2) the plan's strings, as written, from the mirror (its own tools, its own runs)
    const recs = path.join(m, P97_GATE, `stage${stage}`, run);
    const planExit = {};
    const sh = (cmd) => spawnSync('bash', ['-c', cmd], { cwd: m, encoding: 'utf8', env: { ...bareEnv(), TITAN_RUNS_ROOT: '/nonexistent', PATH: `${path.dirname(process.execPath)}${path.delimiter}${process.env.PATH || ''}` } });
    assert.equal(sh(ro.records.split('; ')[0]).status, 0);
    for (const k of ['abDiff', 'score', 'floors', 'controls']) planExit[k] = sh(planCmd(ro[k])).status;
    assert.deepEqual(planExit, want === 0 ? { abDiff: 0, score: 0, floors: 0, controls: 0 } : { abDiff: 0, score: 0, floors: 1, controls: 1 });
    fs.renameSync(recs, `${recs}.plan`);
    // (3) the probe read-out over the same runs, into the same record dir
    const r = cli(['probe', '--data', probeData(fresh('p-diff')), '--exp', P97_REL, '--stage', stage], { cwd: m, env });
    assert.equal(r.status, want, r.stdout + r.stderr);
    for (const k of Object.keys(planExit)) assert.match(r.stdout, new RegExp(`^${k} exit ${planExit[k]}$`, 'm'));
    const planFiles = fs.readdirSync(`${recs}.plan`).sort();
    assert.deepEqual(planFiles, ['abdiff.txt', 'controls.json', 'controls.txt', 'floors.txt', 'score.json', 'score.movers0.txt']);
    assert.deepEqual(fs.readdirSync(recs).sort(), [...planFiles, 'geometry.txt'].sort());
    for (const f of planFiles) assert.ok(fs.readFileSync(path.join(recs, f)).equals(fs.readFileSync(path.join(`${recs}.plan`, f))), `stage ${stage} ${f}: not byte-identical`);
    const last = r.stdout.trimEnd().split('\n').pop();
    assert.equal(last, want === 0
      ? `PROBE READ-OUT HOLDS — stage 1 ${run} · floors exit 0 · controls exit 0 · geometry exit 0 (outputs: ${P97_GATE}/stage1/${run}/)`
      : `PROBE READ-OUT FAILS — stage 2 ${run} · floors exit 1 · controls exit 1 · geometry exit 1 (outputs: ${P97_GATE}/stage2/${run}/)`);
    assert.match(r.stdout, want === 0 ? /^compared 20 cells: 1 differ/m : /^CONTROL FAILED/m);
    fs.rmSync(recs, { recursive: true }); fs.rmSync(`${recs}.plan`, { recursive: true });
  }
});

test('probe forward use (CI): a wave that does not exist — only shared tools outside results/, plan readers carry the plan, records under <gateDir>/stage<N>/<run>, --run / --sections override, no wave literal', async () => {
  const { m, env } = await probeWorld();
  const d0 = writeJson(fresh('p-fwd'), 'probe.json', { gateDir: 'g97' });
  for (const stage of ['1', '2']) {
    const r = cli(['probe', '--data', d0, '--exp', P97_REL, '--stage', stage, '--print'], { cwd: m, env });
    assert.equal(r.status, 0, r.stderr);
    const run = P97_PLAN[PROBE_STAGES[stage]].runId;
    for (const l of r.stdout.trimEnd().split('\n')) {
      const tool = l.split(' ').find(x => x.startsWith('tools/titan/'));
      assert.ok(tool && !tool.startsWith('tools/titan/results/') && fs.existsSync(path.join(TITAN_DIR, tool.slice('tools/titan/'.length))), l);
      if (PLAN_READERS.includes(tool)) assert.match(l, new RegExp(` --exp ${P97_REL} `), l);
      assert.match(l, new RegExp(` > g97/stage${stage}/${run}/[a-z0-9.]+$`), l);
      assert.doesNotMatch(l, /wave5[0-9]|\[run refused/, l);
    }
  }
  // a re-probe: its own run id and fewer sections; the plan's stage object is not needed for either
  const noStage = writeJson(fresh('p-fwd'), 'exp.json', { ...P97_PLAN, stage1Probe: undefined });
  const r = cli(['probe', '--data', d0, '--exp', noStage, '--stage', '1', '--run', 'synth-probe', '--sections', 'sec-b', '--print'], { cwd: m, env });
  assert.equal(r.status, 0, r.stderr);
  assert.match(r.stdout, /^floors {2}node tools\/titan\/probe-readout\.mjs g97\/stage1\/synth-probe\/score\.json --exp \S+ --sections sec-b --stage1 > g97\/stage1\/synth-probe\/floors\.txt$/m);
  assert.match(r.stdout, /^controls {2}node tools\/titan\/control-check\.mjs synth-open synth-probe /m);
  // --out moves the records; probe.abThreshold / probe.args reach their readers
  const o = cli(['probe', '--data', writeJson(fresh('p-fwd'), 'p.json', { gateDir: 'g97', probe: { abThreshold: '0.01', args: { geometry: ['--residual-specs', 'r.py'] } } }), '--exp', P97_REL, '--stage', '2', '--out', 'elsewhere', '--print'], { cwd: m, env });
  assert.equal(o.status, 0, o.stderr);
  assert.match(o.stdout, /^abDiff {2}node tools\/titan\/ab-diff\.mjs synth-open synth-probe --threshold 0\.01 > elsewhere\/abdiff\.txt$/m);
  assert.match(o.stdout, /^geometry {2}python3 -B tools\/titan\/geometry\/gate\.py synth-probe .* --json elsewhere\/geometry\.json --residual-specs r\.py > elsewhere\/geometry\.txt$/m);
  // the plan's interpreter runs the geometry gate; --runs-root / --tree-root reach the readers that take them
  const rr = cli(['probe', '--data', d0, '--exp', P97_REL, '--stage', '2', '--runs-root', path.relative(m, path.join(m, 'tools', 'titan', 'runs')), '--tree-root', 'TREE', '--print'], { cwd: m, env: bareEnv() });
  assert.equal(rr.status, 0, rr.stderr);
  assert.match(rr.stdout, /^abDiff .* --threshold 0\.002 --runs-root tools\/titan\/runs > /m);
  assert.match(rr.stdout, /^controls .* --json g97\/stage2\/synth-probe\/controls\.json --runs-root tools\/titan\/runs > /m);
  assert.match(rr.stdout, /^geometry .* --runs-root tools\/titan\/runs --tree-root TREE > /m);
  // a wave whose plan is not in this tree is a refusal, not a guess
  const w = cli(['probe', '--data', d0, '--wave', '97', '--stage', '1'], { cwd: m, env });
  assert.equal(w.status, 2);
  assert.match(w.stderr, /REFUSED/);
});

test('probe refusals (CI): before any write — the stage flag, flags of another kind, the plan\'s stage / base / sections, the same run twice, an unknown run, a bad threshold, a frozen tool, out in a run, no watchlist', async () => {
  const { m, env } = await probeWorld();
  const dir = fresh('p-ref');
  const d0 = probeData(dir);
  const plan = (patch, name) => writeJson(dir, name, { ...P97_PLAN, ...patch });
  const snap = () => { const out = []; const walk = (d) => { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const f = path.join(d, e.name); if (e.isDirectory()) walk(f); else out.push(`${path.relative(m, f)} ${fs.lstatSync(f).size}`); } }; walk(path.join(m, 'tools', 'titan', 'results')); walk(path.join(m, 'tools', 'titan', 'runs')); return out.sort().join('\n'); };
  const before = snap();
  const cases = [
    ['no --stage', ['probe', '--data', d0, '--exp', P97_REL], /--stage <1\|2> is required/],
    ['--stage 3', ['probe', '--data', d0, '--exp', P97_REL, '--stage', '3'], /--stage 3: give 1 \(stage1Probe\) or 2 \(probeRun\)/],
    ['--stage on final', ['final', '--data', d0, '--exp', P97_REL, '--stage', '1'], /--stage is not a flag of "readout final"/],
    ['--sections on open', ['open', '--data', d0, '--no-plan', '--sections', 'a'], /--sections is not a flag of "readout open"/],
    ['--no-plan on probe', ['probe', '--data', d0, '--no-plan', '--stage', '1'], /--no-plan is not a flag of "readout probe"/],
    ['--score on probe', ['probe', '--data', d0, '--exp', P97_REL, '--stage', '1', '--score', 'x'], /--score is not a flag of "readout probe"/],
    ['two kinds', ['probe', 'final', '--data', d0, '--exp', P97_REL, '--stage', '1'], /give one read-out kind/],
    ['no stage object', ['probe', '--data', d0, '--exp', plan({ probeRun: undefined }, 'a.json'), '--stage', '2'], /has no "probeRun" object to take the runId from: give --run <id>/],
    ['no stage object, --run only', ['probe', '--data', d0, '--exp', plan({ probeRun: undefined }, 'b.json'), '--stage', '2', '--run', 'synth-probe'], /has no "probeRun" object to take the sections from: give --sections <a,b>/],
    ['runId not a string', ['probe', '--data', d0, '--exp', plan({ probeRun: { ...P97_PLAN.probeRun, runId: 5 } }, 'c.json'), '--stage', '2'], /probeRun\.runId must be a non-empty string/],
    ['sections not a list', ['probe', '--data', d0, '--exp', plan({ stage1Probe: { ...P97_PLAN.stage1Probe, sections: 'sec-a' } }, 'd.json'), '--stage', '1'], /stage1Probe\.sections must be a non-empty list of section names/],
    ['sections empty', ['probe', '--data', d0, '--exp', plan({ stage1Probe: { ...P97_PLAN.stage1Probe, sections: [] } }, 'e.json'), '--stage', '1'], /stage1Probe\.sections must be a non-empty list/],
    ['--sections with an empty name', ['probe', '--data', d0, '--exp', P97_REL, '--stage', '1', '--sections', 'sec-a,,sec-b'], /--sections must be a non-empty list of section names/],
    ['--sections twice the same', ['probe', '--data', d0, '--exp', P97_REL, '--stage', '1', '--sections', 'sec-a,sec-a'], /--sections names sec-a twice/],
    ['no base', ['probe', '--data', d0, '--exp', plan({ base: undefined }, 'f.json'), '--stage', '1'], /has no "base": the stage readers judge against the plan's base/],
    ['the base as the run', ['probe', '--data', d0, '--exp', P97_REL, '--stage', '1', '--run', 'synth-open'], /synth-open and synth-open are the same run dir/],
    ['the base by path as the run', ['probe', '--data', d0, '--exp', P97_REL, '--stage', '1', '--run', 'tools/titan/runs/synth-open/'], /are the same run dir/],
    ['an unknown run', ['probe', '--data', d0, '--exp', P97_REL, '--stage', '1', '--run', 'synth-nope'], /no run dir with sections\/ for "synth-nope"/],
    ['a bad threshold', ['probe', '--data', writeJson(dir, 'g.json', { gateDir: P97_GATE, probe: { abThreshold: '0.002x' } }), '--exp', P97_REL, '--stage', '1'], /probe\.abThreshold "0\.002x" must be a non-negative decimal/],
    ['an unknown probe key', ['probe', '--data', writeJson(dir, 'h.json', { gateDir: P97_GATE, probe: { band: '0.005' } }), '--exp', P97_REL, '--stage', '1'], /probe: unknown key "band"/],
    ['args of an unknown step', ['probe', '--data', writeJson(dir, 'i.json', { gateDir: P97_GATE, probe: { args: { census: ['x'] } } }), '--exp', P97_REL, '--stage', '1'], /probe\.args: unknown step "census"/],
    ['a frozen per-wave tool', ['probe', '--data', writeJson(dir, 'j.json', { gateDir: P97_GATE, tools: { probe: { floors: { run: 'node', tool: 'tools/titan/results/wave97-plan/probe-readout.mjs', args: [] } } } }), '--exp', P97_REL, '--stage', '1'], /step floors: .* is a frozen per-wave copy/],
    ['out inside the run', ['probe', '--data', d0, '--exp', P97_REL, '--stage', '1', '--out', 'tools/titan/runs/synth-pre/rec'], /is inside the run dir/],
    ['out inside the base run', ['probe', '--data', d0, '--exp', P97_REL, '--stage', '1', '--out', 'tools/titan/runs/synth-open/rec'], /is inside the run dir/],
    ['the plan as an output', ['probe', '--data', writeJson(dir, 'k.json', { gateDir: P97_GATE, tools: { probe: { geometry: { ...GEO_STANDIN, stdout: P97_REL } } } }), '--exp', P97_REL, '--stage', '1'], /is the input/],
    ['no watchlist', ['probe', '--data', writeJson(dir, 'l.json', { gateDir: P97_GATE, probe: { watch: 'nope.txt' } }), '--exp', P97_REL, '--stage', '1'], /watchlist nope\.txt not found/],
  ];
  for (const [name, args, re] of cases) {
    const r = cli(args, { cwd: m, env });
    assert.equal(r.status, 2, `${name}: exit ${r.status}\n${r.stdout}${r.stderr}`);
    assert.equal(r.stdout, '', `${name}: wrote to stdout`);
    assert.match(r.stderr, re, name);
    assert.doesNotMatch(r.stderr, /\n\s+at /, `${name}: a stack`);
  }
  assert.equal(snap(), before, 'a refusal wrote or removed something');
});

test('probe (CI): a step that does not judge leaves the stage read-out UNFINISHED (exit 2) — a refusing control or ab-diff, a scoring step that does not finish (no reader runs after it), a gating reader\'s unmeasured verdict is FAILS', async () => {
  const { m, env } = await probeWorld();
  const run1 = (data, extra = []) => {
    const out = path.join(fresh('p-unf'), 'rec');
    return { out, r: cli(['probe', '--data', data, '--exp', P97_REL, '--stage', '1', '--out', out, ...extra], { cwd: m, env }) };
  };
  const last = (r) => r.stdout.trimEnd().split('\n').pop();
  // a section the run does not have: control-check refuses (2), probe-readout reads it unmeasured (3)
  const a = run1(probeData(fresh('p-unf')), ['--sections', 'sec-a,sec-zz']).r;
  assert.equal(a.status, 2, a.stdout + a.stderr);
  assert.match(last(a), /^PROBE READ-OUT UNFINISHED — stage 1 synth-pre · floors exit 3 · controls exit 2 · geometry exit 3 \(outputs: /);
  // ab-diff refusing is non-gating, but the read-out judged less than it says: UNFINISHED over three holding readers
  const b = run1(probeData(fresh('p-unf'), { tools: { probe: { geometry: GEO_STANDIN, abDiff: { run: 'node', tool: 'tools/titan/ab-diff.mjs', args: ['{pre}'], stdout: '{out}/abdiff.txt' } } } })).r;
  assert.equal(b.status, 2, b.stdout + b.stderr);
  assert.match(last(b), /^PROBE READ-OUT UNFINISHED — stage 1 synth-pre · floors exit 0 · controls exit 0 · geometry exit 0 · did not judge: abDiff exit 2 \(outputs: /);
  // the scorer does not finish: nothing reads a score record this read-out did not write
  const c = run1(probeData(fresh('p-unf'), { tools: { probe: { geometry: GEO_STANDIN, score: { run: 'node', tool: 'tools/titan/score-gate.mjs', args: ['{preDir}'], stdout: '{out}/score.movers0.txt' } } } }));
  assert.equal(c.r.status, 2, c.r.stdout + c.r.stderr);
  assert.match(last(c.r), /^PROBE READ-OUT UNFINISHED — score exit 2: no reader runs on a record this read-out did not produce/);
  for (const f of ['floors.txt', 'controls.txt', 'geometry.txt']) assert.ok(!fs.existsSync(path.join(c.out, f)), `${f} written after the score stop`);
  // the geometry stand-in reading a missing section: its 3 is a verdict, so FAILS (exit 1), not UNFINISHED
  const geo3 = { ...GEO_STANDIN, args: ['{out}/score.json', '{plan}', '--sections', 'sec-a,sec-zz'] };
  const d = run1(probeData(fresh('p-unf'), { tools: { probe: { geometry: geo3 } } })).r;
  assert.equal(d.status, 1, d.stdout + d.stderr);
  assert.match(last(d), /^PROBE READ-OUT FAILS — stage 1 synth-pre · floors exit 0 · controls exit 0 · geometry exit 3 \(outputs: /);
  // ...but control-check documents no exit 3: a controls step that exits 3 judged nothing (UNFINISHED, not FAILS)
  const e = run1(probeData(fresh('p-unf'), { tools: { probe: { geometry: GEO_STANDIN, controls: { ...geo3, stdout: '{out}/controls.txt' } } } })).r;
  assert.equal(e.status, 2, e.stdout + e.stderr);
  assert.match(last(e), /^PROBE READ-OUT UNFINISHED — stage 1 synth-pre · floors exit 0 · controls exit 3 · geometry exit 0 \(outputs: /);
  // Closing step (verify4 P1): score-gate and ab-diff document exit 0 only, so an exit 1 from either judged
  // nothing. watchlist-check over a list whose one line matches no cell exits 1 (its own "unmatched" verdict)
  // and stands in for a scorer / ab-diff that dies with 1.
  const zz = path.join(fresh('p-unf'), 'unmatched.watch.txt');
  fs.writeFileSync(zz, 'no-such-cell-zz\n');
  const exit1 = (stdout) => ({ run: 'node', tool: 'tools/titan/watchlist-check.mjs', args: ['--run', '{cur}', '--watch', zz], stdout });
  // a re-probe re-uses its record dir: run 1 HOLDS and leaves score.json; run 2's scorer exits 1. Nothing may read
  // run 1's score.json as if run 2 had written it (a mutant stopping only on exit 2 printed HOLDS, exit 0, here).
  const reOut = path.join(fresh('p-unf'), 'rec');
  const f1 = cli(['probe', '--data', probeData(fresh('p-unf')), '--exp', P97_REL, '--stage', '1', '--out', reOut], { cwd: m, env });
  assert.equal(f1.status, 0, f1.stdout + f1.stderr);
  const floorsBefore = fs.readFileSync(path.join(reOut, 'floors.txt'));
  const f2 = cli(['probe', '--data', probeData(fresh('p-unf'), { tools: { probe: { geometry: GEO_STANDIN, score: exit1('{out}/score.movers0.txt') } } }), '--exp', P97_REL, '--stage', '1', '--out', reOut], { cwd: m, env });
  assert.equal(f2.status, 2, f2.stdout + f2.stderr);
  assert.match(last(f2), /^PROBE READ-OUT UNFINISHED — score exit 1: no reader runs on a record this read-out did not produce/);
  assert.ok(fs.readFileSync(path.join(reOut, 'floors.txt')).equals(floorsBefore), 'floors.txt rewritten after a score exit 1');
  // ab-diff exiting 1 is non-gating but did not judge: UNFINISHED over three holding readers, named on the line
  const g = run1(probeData(fresh('p-unf'), { tools: { probe: { geometry: GEO_STANDIN, abDiff: exit1('{out}/abdiff.txt') } } })).r;
  assert.equal(g.status, 2, g.stdout + g.stderr);
  assert.match(last(g), /^PROBE READ-OUT UNFINISHED — stage 1 synth-pre · floors exit 0 · controls exit 0 · geometry exit 0 · did not judge: abDiff exit 1 \(outputs: /);
  // the geometry gate refusing (exit 2) judged nothing: UNFINISHED, never FAILS
  const geo2 = { ...GEO_STANDIN, args: ['{out}/no-such-score.json', '{plan}', '--sections', '{sections}'] };
  const h = run1(probeData(fresh('p-unf'), { tools: { probe: { geometry: geo2 } } })).r;
  assert.equal(h.status, 2, h.stdout + h.stderr);
  assert.match(last(h), /^PROBE READ-OUT UNFINISHED — stage 1 synth-pre · floors exit 0 · controls exit 0 · geometry exit 2 \(outputs: /);
});

test('probe fixture (local python): fixtures/readout/probe97/expectations.json is what plan-build.py writes for fixtures/plan/synthetic (generatedWith aside)', (t) => {
  const py = pythonOrSkip(t);
  if (!py) return;
  const root = fresh('p-plan');
  const SYN = path.join(TITAN_DIR, 'fixtures', 'plan', 'synthetic');
  // plan.test.mjs synthSetup(): the run of record, the cells snapshot, the decision files, the data dir
  const runs = path.join(root, 'runs');
  for (const [sec, tests] of Object.entries(P97_SPEC.sections)) {
    const sd = path.join(runs, 'synth-final', 'sections', sec);
    const results = {};
    for (const d of Object.values(P97_CAP)) fs.mkdirSync(path.join(sd, d), { recursive: true });
    for (const [tt, plats] of Object.entries(tests)) {
      const diffs = {};
      for (const [p, v] of Object.entries(plats)) if (v) diffs[`${p}-ref`] = { ssim: v[0], wptPass: v[1] };
      results[`css/${sec}/${tt}.html`] = { browserRef: { diffs } };
      for (const d of Object.values(P97_CAP)) fs.writeFileSync(path.join(sd, d, `wpt__${sec}__${tt}.png`), '');
    }
    fs.writeFileSync(path.join(sd, 'manifest.json'), JSON.stringify({ wpt: { results } }));
    fs.writeFileSync(path.join(sd, 'tests.list'), Object.keys(tests).map(x => `css/${sec}/${x}.html`).join('\n') + '\n');
  }
  const planDir = path.join(root, 'wave97-plan');
  fs.mkdirSync(planDir);
  fs.cpSync(path.join(SYN, 'probe-decisions'), path.join(planDir, 'probe-decisions'), { recursive: true });
  const dump = spawnSync(process.execPath, [path.join(TITAN_DIR, 'cells.mjs'), 'dump', 'synth-final', '--json', path.join(planDir, 'cells-synth-final.json'), '--runs-root', runs], { encoding: 'utf8' });
  assert.equal(dump.status, 0, dump.stderr);
  fs.cpSync(SYN, path.join(root, 'data'), { recursive: true });
  const out = path.join(root, 'plan-out');
  // --code-paths: the fixture's own list. plan-build.py's default is the LIVE tools/titan/code-paths.txt, which
  // beforeEveryDeviceRun embeds: a line added there must not turn this fixture red (CONTRACT.md addendum).
  const b = spawnSync(py, ['-B', path.join(TITAN_DIR, 'plan', 'plan-build.py'), '--exp', path.join(planDir, 'expectations.json'), '--data', path.join(root, 'data', 'plan.json'), '--runs-root', runs, '--code-paths', path.join(P97, 'code-paths.txt'), '--out', out], { encoding: 'utf8' });
  assert.equal(b.status, 0, b.stderr);
  const gen = JSON.parse(fs.readFileSync(path.join(out, 'expectations.json'), 'utf8'));
  const drop = (e) => { const c = { ...e }; delete c.generatedWith; return c; };
  assert.deepEqual(drop(P97_PLAN), drop(gen));
  assert.ok(fs.readFileSync(path.join(out, 'watchlist.txt')).equals(fs.readFileSync(path.join(P97, 'watchlist.txt'))), 'watchlist.txt');
});

// ---------------------------------------------------------------------------
// CLOSING STEP — a wave with NO geometry key (cross/forward-use-chain-2.md N1).
// plan-build marks such a plan with geometryGate.notApplicable (and writes no
// closingCmd, no adjudicate --geometry); the read-outs check the flag against
// their own count of the plan's keys and record "R6 not applicable" instead of
// running a gate that refuses "0 keys in scope".
const NA_EXP = (patch = {}) => ({ lanes: { L1: { geometryProbes: [] }, L2: {} }, geometryGate: { notApplicable: 'the plan declares no geometry key' }, ...patch });

test('no-geometry (unit): the key count and the two-way check — flag and 0 keys is not applicable, every other mix is refused or judged as before', () => {
  assert.equal(GEOMETRY_NA_LINE, 'geometry gate — NOT APPLICABLE: the plan declares no geometry key; R6 is not judged');
  // the count: every probe key (expect ∪ gating ∪ report ∪ withdrawn), a key-less probe counts 1, tally keys, residual specs
  assert.equal(planGeometryKeys(NA_EXP()), 0);
  assert.equal(planGeometryKeys(PLAN97), 1);
  assert.equal(planGeometryKeys(P97_PLAN), 3);            // [A] a1 ios, [A] a2 ios + the residual specs
  assert.equal(planGeometryKeys({ lanes: { L1: { geometryProbes: [{ cmd: 'x', expect: { a: 1 }, gating: { a: 'U', b: 'U' }, report: ['c'], withdrawn: { d: 'w' } }] } } }), 4);
  assert.equal(planGeometryKeys({ lanes: { L1: { geometryProbes: [{ cmd: 'x' }] } } }), 1);
  assert.equal(planGeometryKeys({ lanes: {}, geometryGate: { residualSpecs: 'r.py' } }), 1);
  assert.equal(planGeometryKeys({ lanes: {}, pictureCorrectTally: { full: [{ keys: ['a', 'b'] }], part: [{}] } }), 3);
  assert.equal(planGeometryKeys({ lanes: 'x' }), null);
  assert.equal(planGeometryKeys({ lanes: { L1: { geometryProbes: 'x' } } }), null);
  assert.equal(planGeometryKeys({ lanes: { L1: { geometryProbes: [5] } } }), null);
  // the decision
  const d = (e) => { const g = geometryApplicability(e); return g.problem ? `refuse: ${g.problem}` : (g.na ? 'NA' : 'judge'); };
  assert.equal(d(NA_EXP()), 'NA');
  assert.equal(d(PLAN97), 'judge');
  assert.equal(d(P97_PLAN), 'judge');
  assert.match(d({ ...PLAN97, geometryGate: { notApplicable: 'no key' } }), /^refuse: geometryGate\.notApplicable is set, but the plan declares 1 geometry key/);
  assert.match(d(NA_EXP({ geometryGate: { notApplicable: 'x', residualSpecs: 'r.py' } })), /^refuse: .*declares 1 geometry key/);
  assert.match(d(NA_EXP({ geometryGate: {} })), /^refuse: the plan declares no geometry key, but geometryGate\.notApplicable is not set/);
  assert.match(d(NA_EXP({ geometryGate: undefined })), /^refuse: the plan declares no geometry key, but/);
  assert.match(d(NA_EXP({ geometryGate: { notApplicable: '' } })), /^refuse: geometryGate\.notApplicable must be a sentence/);
  assert.match(d(NA_EXP({ geometryGate: { notApplicable: true } })), /^refuse: geometryGate\.notApplicable must be a sentence/);
  assert.match(d(NA_EXP({ lanes: 'x' })), /^refuse: .*cannot be counted/);
  assert.equal(d({ lanes: 'x' }), 'judge');           // an uncountable plan without the flag: the readers judge it as before
  // the step list: the geometry step's place carries the sentence (formatPrint prints SKIP — <sentence>)
  const vals = { pre: 'PRE', cur: 'CUR', preDir: 'PREDIR', curDir: 'CURDIR', preRun: 'PRERUN', curRun: 'CURRUN', out: 'OUT', watch: 'W', abThreshold: 'T', sections: 'S' };
  const list = steps('probe', { tools: DEFAULT_TOOLS.probe, vals, tokens: { plan: ['--exp', 'P'], python: ['PY', '-B'], runsRoot: [], treeRoot: [], stage1: [] }, extra: {}, skip: { geometry: GEOMETRY_NA_LINE } });
  const g = list.find(x => x.id === 'geometry');
  assert.equal(g.cmd, null);
  assert.equal(g.skip, GEOMETRY_NA_LINE);
  assert.match(formatPrint(list), /^geometry {2}SKIP — geometry gate — NOT APPLICABLE: the plan declares no geometry key; R6 is not judged$/m);
});

// The chain: plan-build's OWN output for the synthetic plan made key-less (L1's probe and the residual specs
// removed) goes to readout probe (stage 1 and 2) and readout final over synthetic runs with real PNGs.
//   synth-open   the base (a1 ios f 0.93, b1 android f 0.92)
//   synth-pre / synth-probe / synth-close   a1 ios P 0.96 and b1 android f 0.94, their carrier captures changed
//   bad-floor    a1 ios unchanged (floors rule 3 fires) · bad-leak  as synth-close plus a2 web (must-not-move) changed
const NA_A = [40, 90, 200], NA_B = [60, 120, 230];
async function naRun(runs, tree, name, { scores = {}, pngs = {} } = {}) {
  for (const [sec, tests] of Object.entries(P97_SPEC.sections)) {
    const sd = path.join(runs, name, 'sections', sec);
    const results = {};
    for (const [tt, plats] of Object.entries(tests)) {
      const diffs = {};
      for (const [pf, v0] of Object.entries(plats)) {
        const v = scores[`${sec}/${tt} ${pf}`] || v0;
        if (v) diffs[`${pf}-ref`] = { ssim: v[0], wptPass: v[1] };
        await png(path.join(sd, P97_CAP[pf], `wpt__${sec}__${tt}.png`), pngs[`${sec}/${tt} ${pf}`] || NA_A);
      }
      results[`css/${sec}/${tt}.html`] = { browserRef: { path: `tools/wpt/refs/r/${sec}/${tt}.png`, diffs } };
      const ref = path.join(tree, 'tools', 'wpt', 'refs', 'r', sec, `${tt}.png`);
      if (!fs.existsSync(ref)) await png(ref, NA_A);
    }
    fs.writeFileSync(path.join(sd, 'manifest.json'), JSON.stringify({ wpt: { results } }));
    fs.writeFileSync(path.join(sd, 'tests.list'), Object.keys(tests).map(x => `css/${sec}/${x}.html`).join('\n') + '\n');
    fs.mkdirSync(path.join(runs, name, 'gate-driver'), { recursive: true });
    fs.writeFileSync(path.join(runs, name, 'gate-driver', `${sec}.status`), `OK attempt=1 web=${Object.keys(tests).length}/${Object.keys(tests).length} \n`);
  }
}
// plan-build.py on fixtures/plan/synthetic with `edits` applied to its data copy ([file, old, new], each old once).
function naPlanBuild(py, root, edits) {
  const SYN = path.join(TITAN_DIR, 'fixtures', 'plan', 'synthetic');
  const runs = path.join(root, 'plan-runs');
  for (const [sec, tests] of Object.entries(P97_SPEC.sections)) {
    const sd = path.join(runs, 'synth-final', 'sections', sec);
    const results = {};
    for (const d of Object.values(P97_CAP)) fs.mkdirSync(path.join(sd, d), { recursive: true });
    for (const [tt, plats] of Object.entries(tests)) {
      const diffs = {};
      for (const [p, v] of Object.entries(plats)) if (v) diffs[`${p}-ref`] = { ssim: v[0], wptPass: v[1] };
      results[`css/${sec}/${tt}.html`] = { browserRef: { diffs } };
      for (const d of Object.values(P97_CAP)) fs.writeFileSync(path.join(sd, d, `wpt__${sec}__${tt}.png`), '');
    }
    fs.writeFileSync(path.join(sd, 'manifest.json'), JSON.stringify({ wpt: { results } }));
    fs.writeFileSync(path.join(sd, 'tests.list'), Object.keys(tests).map(x => `css/${sec}/${x}.html`).join('\n') + '\n');
  }
  const planDir = path.join(root, 'wave97-plan');
  fs.mkdirSync(planDir, { recursive: true });
  fs.cpSync(path.join(SYN, 'probe-decisions'), path.join(planDir, 'probe-decisions'), { recursive: true });
  const dump = spawnSync(process.execPath, [path.join(TITAN_DIR, 'cells.mjs'), 'dump', 'synth-final', '--json', path.join(planDir, 'cells-synth-final.json'), '--runs-root', runs], { encoding: 'utf8' });
  assert.equal(dump.status, 0, dump.stderr);
  const data = path.join(root, 'data');
  fs.cpSync(SYN, data, { recursive: true });
  for (const [file, old, neu] of edits) {
    const f = path.join(data, file);
    const txt = fs.readFileSync(f, 'utf8');
    assert.equal(txt.split(old).length, 2, `${file}: "${old.slice(0, 50)}" must occur once`);
    fs.writeFileSync(f, txt.replace(old, neu));
  }
  const out = path.join(root, 'plan-out');
  const b = spawnSync(py, ['-B', path.join(TITAN_DIR, 'plan', 'plan-build.py'), '--exp', path.join(planDir, 'expectations.json'), '--data', path.join(data, 'plan.json'), '--runs-root', runs, '--code-paths', path.join(P97, 'code-paths.txt'), '--out', out], { encoding: 'utf8' });
  return { b, out, plan: path.join(out, 'expectations.json') };
}
// The two edits that make the synthetic plan key-less: L1's one probe goes, and so do the residual specs.
const L1_PROBE = `  'geometryProbes': [probe(f'{PY} tools/titan/results/wave97-plan/alpha.geometry.py <run>',
                           {f'[A] a1 ios': GEO_OK, f'[A] a2 ios': GEO_OK},
                           {f'[A] a1 ios': f'{A1} ios', f'[A] a2 ios': f'{A2} ios'},
                           gating={f'[A] a1 ios': 'U1-ios'})],
`;
const NO_GEOMETRY_EDITS = [
  ['lanes.txt', L1_PROBE, "  'geometryProbes': [],\n"],
  ['expectations.txt', ",\n                   'residualSpecs': 'tools/titan/results/wave97-plan/residual_specs.py'}", '}'],
];

test('no-geometry chain (local python): plan-build\'s key-less plan reaches a verdict in readout probe (stage 1 and 2) and readout final — HOLDS on good runs, exit 1 on a broken floor or control, exit 2 for an inconsistent plan', async (t) => {
  const py = pythonOrSkip(t, { modules: [] });
  if (!py) return;
  const root = fresh('na-chain');
  const { b, plan } = naPlanBuild(py, root, NO_GEOMETRY_EDITS);
  assert.equal(b.status, 0, b.stdout + b.stderr);
  assert.match(b.stdout, /^geometry gate: NOT APPLICABLE — 0 geometry keys in this plan \(the read-outs record this and do not judge R6\)$/m);
  const exp = JSON.parse(fs.readFileSync(plan, 'utf8'));
  assert.deepEqual(Object.keys(exp.geometryGate), ['notApplicable']);
  assert.doesNotMatch(exp.adjudicate, /--geometry/);
  // the world: runs + a refs tree under the test's own temp dir
  const runs = path.join(root, 'runs');
  const tree = path.join(root, 'tree');
  const good = { scores: { 'sec-a/a1 ios': [0.96, true], 'sec-b/b1 android': [0.94, false] }, pngs: { 'sec-a/a1 ios': NA_B, 'sec-b/b1 android': NA_B } };
  await naRun(runs, tree, 'synth-open');
  for (const n of ['synth-pre', 'synth-probe', 'synth-close']) await naRun(runs, tree, n, good);
  await naRun(runs, tree, 'bad-floor', { scores: { 'sec-b/b1 android': [0.94, false] }, pngs: { 'sec-b/b1 android': NA_B } });
  await naRun(runs, tree, 'bad-leak', { scores: good.scores, pngs: { ...good.pngs, 'sec-a/a2 web': NA_B } });
  const common = ['--runs-root', runs, '--tree-root', tree];
  const env = bareEnv();
  const last = (r) => r.stdout.trimEnd().split('\n').pop();
  const probe = (stage, extra = [], p = plan) => { const cwd = fresh('na-probe'); return { cwd, r: cli(['probe', '--data', writeJson(cwd, 'p.json', { gateDir: 'g97' }), '--exp', p, '--stage', stage, ...common, ...extra], { cwd, env }) }; };
  const NA_HEAD = `## ${GEOMETRY_NA_LINE}`;
  for (const [stage, run] of [['1', 'synth-pre'], ['2', 'synth-probe']]) {
    const { cwd, r } = probe(stage);
    assert.equal(r.status, 0, `stage ${stage}\n${r.stdout}${r.stderr}`);
    assert.ok(r.stdout.split('\n').includes(NA_HEAD), `stage ${stage}: the NOT APPLICABLE line\n${r.stdout}`);
    assert.doesNotMatch(r.stdout, /geometry exit|^## geometry — rule 4/m);
    assert.equal(last(r), `PROBE READ-OUT HOLDS — stage ${stage} ${run} · floors exit 0 · controls exit 0 · geometry not applicable (no geometry key in the plan) (outputs: g97/stage${stage}/${run}/)`);
    assert.ok(!fs.existsSync(path.join(cwd, 'g97', `stage${stage}`, run, 'geometry.txt')), 'no geometry record');
    // --print lists the step and its sentence where the command would stand
    const pr = cli(['probe', '--data', writeJson(cwd, 'q.json', { gateDir: 'g97' }), '--exp', plan, '--stage', stage, ...common, '--print'], { cwd, env });
    assert.equal(pr.status, 0, pr.stderr);
    assert.match(pr.stdout, new RegExp(`^geometry {2}SKIP — ${GEOMETRY_NA_LINE}$`, 'm'));
  }
  // stage 2 on a broken run: a floor (a1 ios stays f) and a leaking control are verdicts, exit 1
  const f1 = probe('2', ['--run', 'bad-floor']).r;
  assert.equal(f1.status, 1, f1.stdout + f1.stderr);
  assert.match(last(f1), /^PROBE READ-OUT FAILS — stage 2 bad-floor · floors exit 1 · controls exit 0 · geometry not applicable \(no geometry key in the plan\)/);
  const f2 = probe('1', ['--run', 'bad-leak']).r;
  assert.equal(f2.status, 1, f2.stdout + f2.stderr);
  assert.match(last(f2), /^PROBE READ-OUT FAILS — stage 1 bad-leak · floors exit 0 · controls exit 1 · geometry not applicable/);
  // final: the plan's closing run, the stage-2 run as the probe run
  const final = (cur, extra = [], p = plan) => { const cwd = fresh('na-final'); return { cwd, r: cli(['final', '--data', writeJson(cwd, 'f.json', { gateDir: 'g97', final: { cur, band: '0.005', probeRun: 'synth-probe', abThreshold: '0.002' } }), '--exp', p, ...common, ...extra], { cwd, env }) }; };
  const { cwd, r } = final('synth-close');
  assert.equal(r.status, 0, r.stdout + r.stderr);
  const out = r.stdout.split('\n');
  assert.match(out[0], /records g97\/score-final\.json \/ no geometry record \(R6 not applicable\) · out g97\/final$/);
  assert.ok(out.includes(NA_HEAD), r.stdout);
  assert.ok(!out.some(l => /^R6 exit|geometryGate\.closingCmd/.test(l)), 'no line may read as a geometry gate that ran');
  assert.ok(out.includes('adjudicate exit 0') && out.includes('control exit 0'), r.stdout);
  assert.equal(out.at(-2), 'FINAL READ-OUT HOLDS — R6 not applicable (no geometry key in the plan) · adjudicate exit 0 · union control exit 0 (outputs: g97/final/)');
  assert.doesNotMatch(fs.readFileSync(path.join(cwd, 'g97', 'final', 'adjudicate-final.txt'), 'utf8'), /--geometry|GEOMETRY PAIR/);
  assert.ok(!fs.existsSync(path.join(cwd, 'g97', 'geometry-final.json')), 'no geometry record');
  const fp = cli(['final', '--data', writeJson(cwd, 'g.json', { gateDir: 'g97', final: { cur: 'synth-close', band: '0.005', probeRun: 'synth-probe', abThreshold: '0.002' } }), '--exp', plan, ...common, '--print'], { cwd, env });
  assert.equal(fp.status, 0, fp.stderr);
  assert.match(fp.stdout, new RegExp(`^geometry {2}SKIP — ${GEOMETRY_NA_LINE}$`, 'm'));
  assert.doesNotMatch(fp.stdout, /--geometry/);
  // final on broken closing runs: exit 1 (adjudicate's floor / the union control), never UNFINISHED
  for (const [cur, re] of [['bad-floor', /^FINAL READ-OUT FAILS — R6 not applicable \(no geometry key in the plan\) · adjudicate exit 1 · /], ['bad-leak', /^FINAL READ-OUT FAILS — R6 not applicable \(no geometry key in the plan\) · adjudicate exit \d · union control exit 1 /]]) {
    const x = final(cur).r;
    assert.equal(x.status, 1, `${cur}\n${x.stdout}${x.stderr}`);
    assert.match(x.stdout.split('\n').at(-2), re, cur);
  }
  // inconsistent plans: refused (exit 2, one line) by every read-out, nothing judged
  const withProbe = writeJson(root, 'flag-and-keys.json', { ...exp, lanes: { ...exp.lanes, 'L1-alpha': { ...exp.lanes['L1-alpha'], geometryProbes: [{ cmd: 'python3 -B p.py <run>', expect: { 'K a1 ios': 'GEOMETRY OK' }, keyCells: { 'K a1 ios': 'sec-a/a1.html ios' } }] } } });
  const noFlag = writeJson(root, 'no-flag.json', { ...exp, geometryGate: {} });
  const geoRec = writeJson(root, 'geo.json', { run: 'synth-close', base: 'synth-open', rows: [], gatingFail: [], gatingUnmeasured: [] });
  for (const [name, p, re] of [['flag and keys', withProbe, /geometryGate\.notApplicable is set, but the plan declares 1 geometry key/], ['no keys, no flag', noFlag, /the plan declares no geometry key, but geometryGate\.notApplicable is not set/]]) {
    for (const [kind, x] of [['probe 1', probe('1', [], p)], ['probe 2', probe('2', [], p)], ['final', final('synth-close', [], p)]]) {
      assert.equal(x.r.status, 2, `${name} / ${kind}\n${x.r.stdout}${x.r.stderr}`);
      assert.equal(x.r.stdout, '', `${name} / ${kind}: judged something`);
      // the CLI's refusal shape (gate-common runMain): the usage line, then ONE REFUSED line, never a stack
      assert.deepEqual(x.r.stderr.trim().split('\n').map(l => l.trim().split(' ')[0]), ['usage:', 'REFUSED'], x.r.stderr);
      assert.match(x.r.stderr, re, `${name} / ${kind}`);
      assert.ok(!fs.existsSync(path.join(x.cwd, 'g97')), `${name} / ${kind}: wrote records`);
    }
  }
  // a --geo record for a plan with no geometry key is a contradiction
  const g = final('synth-close', ['--geo', geoRec]).r;
  assert.equal(g.status, 2, g.stdout + g.stderr);
  assert.match(g.stderr, /declares no geometry key \(geometryGate\.notApplicable\): there is no geometry record to give/);
  // a data file that hands adjudicate a --geometry anyway (final.args) is refused before anything runs
  const acwd = fresh('na-final');
  const a = cli(['final', '--data', writeJson(acwd, 'f.json', { gateDir: 'g97', final: { cur: 'synth-close', band: '0.005', probeRun: 'synth-probe', abThreshold: '0.002', args: { adjudicate: ['--geometry', 'g.json'] } } }), '--exp', plan, ...common], { cwd: acwd, env });
  assert.equal(a.status, 2, a.stdout + a.stderr);
  assert.equal(a.stdout, '');
  assert.match(a.stderr, /step adjudicate passes --geometry, but the plan .* declares no geometry key/);
  assert.ok(!fs.existsSync(path.join(acwd, 'g97')), 'wrote records');
});
