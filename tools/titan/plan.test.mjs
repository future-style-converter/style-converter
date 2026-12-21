// tools/titan/plan.test.mjs — tests of the shared plan engine (tools/titan/plan/plan-build.py + plan_engine.py).
//
// Why: the plan engine writes the file every closing-gate reader trusts (expectations.json) and the watchlist the
// scorer reads. Its proof is (1) the wave-55 record reproduced from tracked inputs plus a vendored listing of the run
// of record (CI), (2) a differential against the frozen wave55-plan/plan-build.py on the same inputs (CI, run from a
// scratch mirror), (3) the same on the real run of record (local), (4) a synthetic plan for a wave that does not exist
// (wave 97) driven end to end through --exp, broken once per plan check, (5) the CLI's refusals, and (6) the hand-off:
// the files plan-build writes are accepted by plan-prose, land-units --check and adjudicate (tests 3, 11, 12).
//
// The test list is STATIC (top-level test() only); a test that cannot run calls t.skip. No code line spells a
// run path with a wave id: the run of record's id comes from fixtures/plan/goldens.json.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { pythonOrSkip, localRunOrSkip } from './gate-testkit.mjs';

const TITAN = path.dirname(fileURLToPath(import.meta.url));
const W = path.resolve(TITAN, '..', '..');
const CLI = path.join(TITAN, 'plan', 'plan-build.py');
const ENGINE = path.join(TITAN, 'plan', 'plan_engine.py');
const FIX = path.join(TITAN, 'fixtures', 'plan');
const SYN = path.join(FIX, 'synthetic');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const P55 = path.join(TITAN, 'results', 'wave55-plan');          // the frozen copy's folder (tracked history)
const TMP = fs.mkdtempSync(path.join(os.tmpdir(), 'plan-test-'));
process.on('exit', () => fs.rmSync(TMP, { recursive: true, force: true }));
let seq = 0;
const tmpdir = (tag) => { const d = path.join(TMP, `${tag}-${++seq}`); fs.mkdirSync(d, { recursive: true }); return d; };

// Spawn the CLI (or any python file) with -B; PYTHONUTF8 so the frozen copy's report prints on any locale.
function py(interp, args, { cwd = W, env = {} } = {}) {
  const r = spawnSync(interp, ['-B', ...args], { cwd, encoding: 'utf8', env: { ...process.env, PYTHONUTF8: '1', PYTHONDONTWRITEBYTECODE: '1', ...env } });
  if (r.error) throw r.error;
  return r;
}
const listFiles = (d) => (fs.existsSync(d) ? fs.readdirSync(d).sort() : []);

// ── the synthetic run of record and plan dir ─────────────────────────────────────────────────────────────────────
// runs/synth-final: a score-gate manifest per section, tests.list, and an EMPTY composed PNG per test and platform
// (the engine lists names and tests existence; it decodes nothing). The cells snapshot is written by the shared
// cells.mjs dump, as a wave would write it.
function buildSynthRun(root) {
  const spec = JSON.parse(fs.readFileSync(path.join(SYN, 'run.json'), 'utf8'));
  for (const [sec, tests] of Object.entries(spec.sections)) {
    const sd = path.join(root, 'runs', 'synth-final', 'sections', sec);
    const results = {};
    for (const d of ['screenshots', 'ios-screenshots', 'android-screenshots']) fs.mkdirSync(path.join(sd, d), { recursive: true });
    for (const [t, plats] of Object.entries(tests)) {
      const diffs = {};
      for (const [p, v] of Object.entries(plats)) if (v) diffs[`${p}-ref`] = { ssim: v[0], wptPass: v[1] };   // null: captured, not scored
      results[`css/${sec}/${t}.html`] = { browserRef: { diffs } };
      for (const d of ['screenshots', 'ios-screenshots', 'android-screenshots']) fs.writeFileSync(path.join(sd, d, `wpt__${sec}__${t}.png`), '');
    }
    fs.writeFileSync(path.join(sd, 'manifest.json'), JSON.stringify({ wpt: { results } }));
    fs.writeFileSync(path.join(sd, 'tests.list'), Object.keys(tests).map(t => `css/${sec}/${t}.html`).join('\n') + '\n');
  }
  return path.join(root, 'runs');
}

// A fresh synthetic setup: the run, a plan dir holding the decision files and the cells snapshot, and a copy of the
// synthetic data dir (cases edit the copy, never the fixture).
function synthSetup(tag) {
  const root = tmpdir(tag);
  const runs = buildSynthRun(root);
  const plan = path.join(root, 'wave97-plan');
  fs.mkdirSync(plan);
  fs.cpSync(path.join(SYN, 'probe-decisions'), path.join(plan, 'probe-decisions'), { recursive: true });
  const r = spawnSync(process.execPath, [path.join(TITAN, 'cells.mjs'), 'dump', 'synth-final', '--json', path.join(plan, 'cells-synth-final.json'), '--runs-root', runs], { encoding: 'utf8' });
  assert.equal(r.status, 0, `cells.mjs dump: ${r.stderr}`);
  const data = path.join(root, 'data');
  fs.cpSync(SYN, data, { recursive: true });
  const out = path.join(root, 'out');
  return { root, runs, plan, data, out, args: ['--exp', path.join(plan, 'expectations.json'), '--data', path.join(data, 'plan.json'), '--runs-root', runs, '--out', out] };
}
// Replace exactly one occurrence (a fixture edit that no longer matches fails loudly, never silently passes).
function edit(file, oldText, newText) {
  const s = fs.readFileSync(file, 'utf8');
  assert.equal(s.split(oldText).length, 2, `edit target not found exactly once in ${path.basename(file)}: ${oldText}`);
  fs.writeFileSync(file, s.replace(oldText, newText));
}

// ── the wave-55 run of record, rebuilt from the vendored listing (EMPTY files; see the listing's header) ──────────
let listingRuns = null;
function listingRunsRoot() {
  if (listingRuns) return listingRuns;
  const plan = JSON.parse(fs.readFileSync(path.join(FIX, 'wave55', 'plan.json'), 'utf8'));
  const lines = fs.readFileSync(path.join(FIX, 'wave55.run-listing.txt'), 'utf8').split('\n');
  const secs = lines.find(l => l.startsWith('# sections: ')).slice('# sections: '.length).split(' ');
  const root = path.join(tmpdir('listing'), 'runs');
  const sd = path.join(root, plan.runOfRecord, 'sections');
  for (const s of secs) for (const d of ['screenshots', 'ios-screenshots', 'android-screenshots']) fs.mkdirSync(path.join(sd, s, d), { recursive: true });
  for (const st of lines.filter(l => l.startsWith('wpt__'))) {
    const s = st.split('__')[1];
    for (const d of ['screenshots', 'ios-screenshots', 'android-screenshots']) fs.writeFileSync(path.join(sd, s, d, `${st}.png`), '');
  }
  for (const f of fs.readdirSync(path.join(FIX, 'wave55.run-ir'))) {
    const s = f.split('__')[1];
    fs.mkdirSync(path.join(sd, s, 'per-test-ir'), { recursive: true });
    fs.copyFileSync(path.join(FIX, 'wave55.run-ir', f), path.join(sd, s, 'per-test-ir', f));
  }
  listingRuns = root;
  return root;
}

// The wave-55 golden command: the tracked plan, the wave-55 data, wave 55's seven code paths.
function wave55Args(runsRoot, out) {
  return ['--exp', 'tools/titan/results/wave55-plan/expectations.json', '--data', 'tools/titan/fixtures/plan/wave55/plan.json',
          '--code-paths', 'tools/titan/fixtures/plan/wave55.code-paths.txt', '--runs-root', runsRoot, '--out', out];
}
// PROJECTION(generatedWith): drop generatedWith.script and the generatedWith.inputs rows of the new data files
// (under tools/titan/fixtures/plan/); everything else must be byte-equal. The record round-trips through
// json.dumps(indent=1, ensure_ascii=False) byte for byte (asserted), so comparing the re-serialised projections is a
// byte comparison of everything the projection keeps.
function projectGeneratedWith(text) {
  const j = JSON.parse(text);
  delete j.generatedWith.script;
  const dropped = Object.keys(j.generatedWith.inputs).filter(k => k.startsWith('tools/titan/fixtures/plan/'));
  for (const k of dropped) delete j.generatedWith.inputs[k];
  return { j, dropped };
}
function assertWave55Outputs(out, stdout) {
  const recW = fs.readFileSync(path.join(P55, 'watchlist.txt'));
  assert.ok(fs.readFileSync(path.join(out, 'watchlist.txt')).equals(recW), 'watchlist.txt is not byte-identical to the wave-55 record');
  const recText = fs.readFileSync(path.join(P55, 'expectations.json'), 'utf8');
  const newText = fs.readFileSync(path.join(out, 'expectations.json'), 'utf8');
  const rec = JSON.parse(recText);
  assert.equal(rec.generatedWith.script, GOLDENS.projection.recordScript);
  assert.equal(JSON.parse(newText).generatedWith.script, 'tools/titan/plan/plan-build.py');
  const a = projectGeneratedWith(recText), b = projectGeneratedWith(newText);
  assert.deepEqual(a.dropped, []);
  assert.deepEqual(b.dropped.sort(), GOLDENS.projection.droppedInputs);
  // The projection compares every other byte: both sides are dumped with the record's own parameters.
  assert.equal(pyDump(a.j), pyDump(b.j), 'expectations.json differs from the record outside the generatedWith projection');
  assert.equal(pyDump(rec), recText, 'the record does not round-trip (the projection would not be a byte comparison)');
  assert.equal(pyDump(JSON.parse(newText)), newText, 'the new expectations.json is not written as json.dumps(indent=1, ensure_ascii=False)');
  assert.ok(stdout.startsWith(`generatedWith: argv [] · ${20 + GOLDENS.projection.droppedInputs.length} input files`), stdout.split('\n')[0]);
}
// json.dumps(x, indent=1, ensure_ascii=False) in JS: Python's separators (', ' and ': ') at indent 1.
function pyDump(x, ind = '') {
  if (Array.isArray(x)) return x.length ? '[\n' + x.map(v => ind + ' ' + pyDump(v, ind + ' ')).join(',\n') + '\n' + ind + ']' : '[]';
  if (x && typeof x === 'object') {
    const k = Object.keys(x);
    return k.length ? '{\n' + k.map(n => `${ind} ${pyStr(n)}: ${pyDump(x[n], ind + ' ')}`).join(',\n') + '\n' + ind + '}' : '{}';
  }
  if (typeof x === 'string') return pyStr(x);
  if (typeof x === 'number' && Number.isInteger(x) && !Object.is(x, -0)) return String(x);
  if (typeof x === 'number') return pyFloat(x);
  return x === null ? 'null' : String(x);
}
function pyStr(s) {
  return '"' + [...s].map(ch => {
    const c = ch.codePointAt(0);
    if (ch === '"') return '\\"';
    if (ch === '\\') return '\\\\';
    if (ch === '\n') return '\\n';
    if (ch === '\r') return '\\r';
    if (ch === '\t') return '\\t';
    if (ch === '\b') return '\\b';
    if (ch === '\f') return '\\f';
    if (c < 0x20) return '\\u' + c.toString(16).padStart(4, '0');
    return ch;
  }).join('') + '"';
}
function pyFloat(x) {
  // Python's float repr: shortest round-trip digits, always with a '.' or an exponent.
  let s = String(x);
  if (s.includes('e')) {
    const [m, e] = s.split('e');
    const exp = Number(e);
    s = `${m.includes('.') ? m : m}e${exp < 0 ? '-' : '+'}${String(Math.abs(exp)).padStart(2, '0')}`;
    return s;
  }
  return s.includes('.') ? s : s + '.0';
}

// The frozen copy as the oracle, run ONLY from a scratch mirror (CONTRACT §2): the wave-55 plan dir and the two lane
// dirs it reads, copied; tools/titan/runs -> the runs root. It writes only to --out inside the mirror.
function runFrozen(interp, runsRoot) {
  const m = tmpdir('mirror');
  for (const d of ['wave55-plan', 'wave55-hyphen-ios-linebox', 'wave55-android-paint-order']) {
    fs.cpSync(path.join(TITAN, 'results', d), path.join(m, 'tools', 'titan', 'results', d), { recursive: true });
  }
  fs.symlinkSync(runsRoot, path.join(m, 'tools', 'titan', 'runs'));
  const out = path.join(m, 'o');
  const r = py(interp, [path.join(m, 'tools', 'titan', 'results', 'wave55-plan', 'plan-build.py'), '--out', out], { cwd: m });
  assert.equal(r.status, 0, `frozen copy failed: ${r.stderr}`);
  return { out, stdout: r.stdout };
}
// The two stdouts differ only in the "N input files" count of line 1 (the shared run also reads its data files).
function assertStdoutProjection(frozen, shared) {
  const fl = frozen.split('\n'), sl = shared.split('\n');
  assert.equal(sl.length, fl.length);
  const n = GOLDENS.projection.droppedInputs.length;
  assert.equal(sl[0], fl[0].replace(/argv \[\] · (\d+) input files/, (_, k) => `argv [] · ${Number(k) + n} input files`));
  assert.deepEqual(sl.slice(1), fl.slice(1));
}

// ─────────────────────────────────────────────────────────────────────────────────────────────────────────────────

test('plan-build: started through a symlink with no arguments prints the usage and exits 2; through the link a plan builds', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const link = path.join(tmpdir('link'), 'plan-build');
  fs.symlinkSync(CLI, link);
  const r = py(interp, [link]);
  assert.equal(r.status, 2, r.stderr);
  assert.match(r.stderr, /^usage: plan-build\.py \(--exp <expectations\.json> \| --wave <NN>\) --out <dir>/);
  assert.match(r.stderr, /REFUSED — no plan named/);
  assert.equal(r.stdout, '');
  const s = synthSetup('link-run');
  const ok = py(interp, [link, ...s.args]);
  assert.equal(ok.status, 0, ok.stderr);
  assert.ok(fs.existsSync(path.join(s.out, 'watchlist.txt')));
  const h = py(interp, [link, '--help']);
  assert.equal(h.status, 0);
  assert.match(h.stdout, /^usage: plan-build\.py/);
});

test('plan-build: usage and input refusals exit 2 with one REFUSED line and write nothing', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const s = synthSetup('usage');
  const ro = path.join(s.root, 'ro'); fs.mkdirSync(ro); fs.chmodSync(ro, 0o555);
  const notJson = path.join(s.root, 'bad.json'); fs.writeFileSync(notJson, '{oops');
  const commentsOnly = path.join(s.root, 'cp-empty.txt'); fs.writeFileSync(commentsOnly, '# nothing\n\n');
  const quoted = path.join(s.root, 'cp-quote.txt'); fs.writeFileSync(quoted, "tools/titan\n:(exclude)it's\n");
  const asFile = path.join(s.root, 'a-file'); fs.writeFileSync(asFile, '');
  const dirTarget = path.join(s.root, 'dir-target'); fs.mkdirSync(path.join(dirTarget, 'expectations.json'), { recursive: true });
  const base = s.args.filter((_, i) => i < s.args.length - 2);          // everything but --out
  const synth = JSON.parse(fs.readFileSync(path.join(SYN, 'plan.json'), 'utf8'));
  // data files must sit beside the data modules: write the variants into the data copy
  const variant = (obj) => { const f = path.join(s.data, `v-${++seq}.json`); fs.writeFileSync(f, JSON.stringify(obj)); return f; };
  const swapData = (f) => [...base.map((a, i) => (base[i - 1] === '--data' ? f : a)), '--out', s.out];
  const variantText = (text) => { const f = path.join(s.data, `v-${++seq}.json`); fs.writeFileSync(f, text); return f; };
  const jfile = (text) => { const f = path.join(s.root, `d-${++seq}.json`); fs.writeFileSync(f, text); return f; };
  // a file placed in a would-be --out dir under an output's name
  const hardLinked = (dir, name) => { const f = place(dir, name, 'tools/titan\n'); const l = path.join(s.root, 'cp-link.txt'); fs.linkSync(f, l); return l; };
  const place = (dir, name, text) => { fs.mkdirSync(path.join(s.root, dir), { recursive: true }); const f = path.join(s.root, dir, name); fs.writeFileSync(f, text); return f; };
  const cases = [
    ['no plan', ['--out', s.out], /no plan named/],
    ['both plans', ['--exp', 'x.json', '--wave', '55', '--out', s.out], /not both/],
    ['bad wave', ['--wave', 'abc', '--out', s.out], /--wave wants a wave number/],
    ['plan dir missing', ['--exp', path.join(s.root, 'nope', 'expectations.json'), '--out', s.out], /plan directory not found/],
    ['flag twice', [...s.args, '--out', s.out], /--out given twice/],
    ['unknown flag', [...s.args, '--go-small', 'x'], /unknown argument: --go-small/],
    ['empty value', [...base, '--out', ''], /--out given without a value/],
    ['flag as value', [...base, '--out', '--data'], /--out given without a value/],
    ['value missing at the end', [...base, '--out'], /--out given without a value/],
    ['positional', [...s.args, 'extra'], /unexpected positional argument: extra/],
    ['no --out', base, /--out <dir> is required/],
    ['--out is a file', [...base, '--out', asFile], /--out is not a directory/],
    ['--out target is a directory', [...base, '--out', dirTarget], /not a writable regular file/],
    ['--out not writable', [...base, '--out', path.join(ro, 'o')], /--out cannot be written/],
    ['no per-wave data', ['--exp', path.join(s.plan, 'expectations.json'), '--runs-root', s.runs, '--out', s.out], /no per-wave data/],
    ['data not JSON', swapData(notJson), /cannot read the per-wave data/],
    ['data not an object', swapData(variant([1])), /must be a JSON object/],
    ['unknown data key', swapData(variant({ ...synth, extra: 1 })), /unknown key\(s\) \['extra'\]/],
    ['missing data key', swapData(variant({ ...synth, runOfRecord: undefined })), /missing key runOfRecord/],
    ['wrong data type', swapData(variant({ ...synth, passThreshold: 'x' })), /passThreshold must be a non-empty JSON float/],
    ['empty string', swapData(variant({ ...synth, base: '' })), /base must be a non-empty JSON str/],
    ['bool threshold', swapData(variant({ ...synth, passThreshold: true })), /passThreshold must be/],
    ['unsafe sharedRoot', swapData(variant({ ...synth, sharedRoot: '/a b' })), /sharedRoot must be an absolute path/],
    ['relative sharedRoot', swapData(variant({ ...synth, sharedRoot: 'a/b' })), /sharedRoot must be an absolute path/],
    ['unsafe prefix', swapData(variant({ ...synth, laneTreePrefix: 'w/' })), /laneTreePrefix must be/],
    ['modules incomplete', swapData(variant({ ...synth, modules: { lanes: 'lanes.txt', expectations: 'expectations.txt' } })), /modules must name exactly/],
    ['module missing', swapData(variant({ ...synth, modules: { ...synth.modules, lanes: 'nope.txt' } })), /modules\.lanes not found/],
    ['empty section order', swapData(variant({ ...synth, sectionOrder: [] })), /sectionOrder must be a non-empty list/],
    ['unknown tool', swapData(variant({ ...synth, tools: { adjudicat: 'x' } })), /unknown tool 'adjudicat'/],
    ['tool not a string', swapData(variant({ ...synth, tools: { adjudicate: 3 } })), /tool adjudicate must be a non-empty string/],
    ['unknown placeholder', swapData(variant({ ...synth, tools: { adjudicate: 'node tools/titan/adjudicate.mjs {exp}' } })), /unknown placeholder \{exp\}/],
    ['run not found', swapData(variant({ ...synth, runOfRecord: 'synth-gone' })), /no run dir with sections\/ for "synth-gone"/],
    ['code paths empty', [...s.args, '--code-paths', commentsOnly], /has no pathspec/],
    ['code paths quote', [...s.args, '--code-paths', quoted], /holds a single quote/],
    ['code paths missing', [...s.args, '--code-paths', path.join(s.root, 'nope.txt')], /code-paths file not found/],
    ['decision file missing', [...s.args, '--reverted', path.join(s.root, 'nope.json')], /decision file not found/],
    // numbers and ids the plan embeds (skeptic S1 / S10): a threshold in (0, 1], run ids not paths, plain plan / gate dirs
    ['NaN threshold', swapData(variantText(JSON.stringify(synth).replace('"base"', '"passThreshold": NaN, "base"'))), /passThreshold must be a number in \(0, 1\], got nan/],
    ['negative threshold', swapData(variant({ ...synth, passThreshold: -3 })), /passThreshold must be a number in \(0, 1\]/],
    ['threshold above 1', swapData(variant({ ...synth, passThreshold: 1.5 })), /passThreshold must be a number in \(0, 1\]/],
    ['run of record given as a path', swapData(variant({ ...synth, runOfRecord: path.join(s.runs, 'synth-final') })), /runOfRecord must be a run id/],
    ['base given as a path', swapData(variant({ ...synth, base: 'runs/synth-open' })), /base must be a run id/],
    ['planDir unsafe', swapData(variant({ ...synth, planDir: 'a b; rm "x"' })), /planDir must be a relative path/],
    ['planDir absolute', swapData(variant({ ...synth, planDir: '/tmp/wave97-plan' })), /planDir must be a relative path/],
    ['gateDir unsafe', swapData(variant({ ...synth, gateDir: 'g$(x)' })), /gateDir must be a relative path/],
    ['planDir of another wave', swapData(variant({ ...synth, planDir: 'tools/titan/results/wave96-plan' })), /planDir tools\/titan\/results\/wave96-plan does not name the plan directory/],
    ['unclosed placeholder', swapData(variant({ ...synth, tools: { adjudicate: 'node tools/titan/adjudicate.mjs {plan --geometry x' } })), /tool adjudicate has an unclosed placeholder '\{plan'/],
    // decision files the engine could not judge (skeptic S2 / S3): exit 2, never a plan verdict and never ignored
    ['reverted is a map', [...s.args, '--reverted', jfile('{"rows": []}')], /reverted\.json must be a JSON list of rows, not dict/],
    ['reverted holds a string', [...s.args, '--reverted', jfile('["L1-alpha"]')], /every reverted\.json row is an object with the string keys/],
    ['reverted holds a list', [...s.args, '--reverted', jfile('[[]]')], /every reverted\.json row is an object/],
    ['reverted row keys', [...s.args, '--reverted', jfile('[{"lane": "L2-beta"}]')], /every reverted\.json row is an object with the string keys \['lane', 'unit', 'run', 'rule'\]/],
    ['reverted run a number', [...s.args, '--reverted', jfile('[{"lane": "L1-alpha", "unit": "U1-ios", "run": 3, "rule": "1"}]')], /every reverted\.json row/],
    ['contingency row keys', [...s.args, '--contingency', jfile('[{"lane": "L2-beta"}]')], /every contingency\.json row is an object with the string keys \['lane', 'unit', 'run', 'why'\]/],
    ['looks row keys', [...s.args, '--looks', jfile('[{"lane": "L2-beta", "cell": "x"}]')], /every looks\.json row is an object/],
    ['restate is a list', [...s.args, '--restate', jfile('[{"cell": "sec-b/b1.html android", "to": "f ≈0.99", "why": "x"}]')], /restate\.json must be a JSON object of objects/],
    ['restate unknown key', [...s.args, '--restate', jfile('{"sec-b/b1.html android": {"to": "f ≈0.99", "units": ["U1"]}}')], /restate row 'sec-b\/b1\.html android' has an unknown key or a wrong type \/ value in \['units'\]/],
    ['restate gating not a bool', [...s.args, '--restate', jfile('{"sec-b/b1.html android": {"gating": "yes", "why": "x"}}')], /in \['gating'\]/],
    ['restate floor a bool', [...s.args, '--restate', jfile('{"sec-b/b1.html android": {"floor": true, "why": "x"}}')], /in \['floor'\]/],
    ['restate direction unknown', [...s.args, '--restate', jfile('{"sec-b/b1.html android": {"direction": "sideways", "why": "x"}}')], /in \['direction'\]/],
    ['holds not an object of objects', [...s.args, '--holds', jfile('{"goSmall": true}')], /holds\.json must be a JSON object of objects/],
    ['decision file not JSON', [...s.args, '--reverted', jfile('[{')], /cannot read the decision file/],
    // an input that is also an output name would be overwritten (skeptic S6)
    ['code paths at an output name', [...base, '--out', s.root + '/o1', '--code-paths', place('o1', 'watchlist.txt', 'tools/titan\n')], /an input is also an output of this run: .*o1\/watchlist\.txt/],
    ['a decision file at an output name', [...base, '--out', s.root + '/o2', '--reverted', place('o2', 'expectations.json', '[]')], /an input is also an output of this run/],
    ['code paths hard-linked to an output name', [...base, '--out', s.root + '/o4', '--code-paths', hardLinked('o4', 'watchlist.txt')], /an input is also an output of this run: .*cp-link\.txt is .*o4\/watchlist\.txt/],
    // round 3 (verify N2 / N4 / N6): conditions no case pinned, placeholders per tool, ids that rendered badly
    ['threshold 0', swapData(variant({ ...synth, passThreshold: 0 })), /passThreshold must be a number in \(0, 1\], got 0/],
    ['unclosed placeholder at the end', swapData(variant({ ...synth, tools: { adjudicate: 'node tools/titan/adjudicate.mjs --geometry x {plan' } })), /tool adjudicate has an unclosed placeholder '\{plan'/],
    ['an awk body without a blank after its brace', swapData(variant({ ...synth, tools: { adjudicate: 'awk "{print $1}" {gateDir}/f; node tools/titan/adjudicate.mjs {plan}' } })), /tool adjudicate has an unclosed placeholder '\{print'/],
    ['a placeholder another tool fills', swapData(variant({ ...synth, tools: { adjudicate: 'node tools/titan/adjudicate.mjs {d}/score.json {plan} --run {run}' } })), /tool adjudicate names an unknown placeholder \{d\} \(this tool fills \['base', 'gateDir', 'plan', 'planDir', 'py'\]\)/],
    ['a reverted row with an empty key', [...s.args, '--reverted', jfile('[{"lane": "L1-alpha", "unit": "U1-ios", "run": "synth-pre", "rule": ""}]')], /every reverted\.json row is an object with the string keys/],
    ['base shaped as a flag', swapData(variant({ ...synth, base: '--no-plan' })), /base must be a run id of letters, digits and \._-, starting with a letter or digit/],
    ['base ..', swapData(variant({ ...synth, base: '..' })), /base must be a run id/],
    ['planDir with a trailing slash', swapData(variant({ ...synth, planDir: synth.planDir + '/' })), /planDir must be a relative path of plain segments/],
    ['gateDir with a .. segment', swapData(variant({ ...synth, gateDir: 'tools/titan/../x' })), /gateDir must be a relative path of plain segments/],
    ['a data module at an output name', [...swapData(variant({ ...synth, modules: { ...synth.modules, lanes: place('o5', 'watchlist.txt', fs.readFileSync(path.join(SYN, 'lanes.txt'), 'utf8')) } })).slice(0, -2), '--out', s.root + '/o5'], /an input is also an output of this run: .*o5\/watchlist\.txt/],
    ['the data at an output name', [...swapData(place('o3', 'expectations.json', JSON.stringify({ ...synth, modules: { lanes: '../data/lanes.txt', expectations: '../data/expectations.txt', decisions: '../data/decisions.txt' } }))).slice(0, -2), '--out', s.root + '/o3'], /an input is also an output of this run/],
  ];
  for (const [name, args, re] of cases) {
    const r = py(interp, [CLI, ...args]);
    assert.equal(r.status, 2, `${name}: exit ${r.status} ${r.stderr}`);
    assert.match(r.stderr, re, name);
    assert.match(r.stderr, /^usage: plan-build\.py[^\n]*\n {2}REFUSED — [^\n]*\n$/, `${name}: not usage + one REFUSED line: ${r.stderr}`);
    assert.deepEqual(listFiles(s.out), [], `${name}: wrote into --out`);
  }
  // the inputs placed at an output name kept their bytes
  assert.equal(fs.readFileSync(path.join(s.root, 'o1', 'watchlist.txt'), 'utf8'), 'tools/titan\n');
  assert.equal(fs.readFileSync(path.join(s.root, 'o2', 'expectations.json'), 'utf8'), '[]');
  assert.equal(fs.readFileSync(path.join(s.root, 'o5', 'watchlist.txt'), 'utf8'), fs.readFileSync(path.join(SYN, 'lanes.txt'), 'utf8'));
  // The run never deletes, renames or truncates a file it did not create (round 3, verify N5). A staging name that is
  // taken when the run starts is refused up front: a directory, or an INPUT sitting there (it keeps its bytes).
  const half = synthSetup('half');
  fs.mkdirSync(path.join(half.out, '.watchlist.txt.plan-build-tmp'), { recursive: true });
  let hr = py(interp, [CLI, ...half.args]);
  assert.equal(hr.status, 2, hr.stderr);
  assert.match(hr.stderr, /^usage: plan-build\.py[^\n]*\n {2}REFUSED — --out staging name is taken: .*\/\.watchlist\.txt\.plan-build-tmp \(remove it; this run only removes what it created\)\n$/);
  assert.deepEqual(listFiles(half.out), ['.watchlist.txt.plan-build-tmp']);
  const stg = synthSetup('staging-input');
  const stgIn = path.join(stg.out, '.expectations.json.plan-build-tmp');
  fs.mkdirSync(stg.out, { recursive: true }); fs.copyFileSync(path.join(TITAN, 'code-paths.txt'), stgIn);
  hr = py(interp, [CLI, ...stg.args, '--code-paths', stgIn]);
  assert.equal(hr.status, 2, hr.stderr);
  assert.match(hr.stderr, /REFUSED — --out staging name is taken: .*\.expectations\.json\.plan-build-tmp/);
  assert.deepEqual(listFiles(stg.out), ['.expectations.json.plan-build-tmp']);
  assert.ok(fs.readFileSync(stgIn).equals(fs.readFileSync(path.join(TITAN, 'code-paths.txt'))));
  // A staging name taken AFTER the checks (a data module plants it while the engine runs, as a race would): the write
  // fails half way, exit 2 with one line; the temporary this run created is removed, what it did not create stays —
  // a directory, and a file with its bytes.
  for (const [what, plant] of [['a directory', (f) => `__import__('os').makedirs(${JSON.stringify(f)})`],
    ['a file', (f) => `open(${JSON.stringify(f)}, 'w').write('planted')`]]) {
    const race = synthSetup('race');
    const taken = path.join(race.out, '.watchlist.txt.plan-build-tmp');
    fs.mkdirSync(race.out, { recursive: true });
    fs.appendFileSync(path.join(race.data, 'decisions.txt'), `\n${plant(taken)}\n`);
    hr = py(interp, [CLI, ...race.args]);
    assert.equal(hr.status, 2, `${what}: ${hr.stderr}`);
    assert.match(hr.stderr, /^REFUSED — could not finish: [A-Za-z]+Error: [^\n]*\n$/, what);
    assert.deepEqual(listFiles(race.out), ['.watchlist.txt.plan-build-tmp'], what);
    if (what === 'a file') assert.equal(fs.readFileSync(taken, 'utf8'), 'planted');
  }
  // A template placeholder that the data module's own TOOL() call does not fill is refused, never left literal.
  const unfilled = synthSetup('unfilled');
  edit(path.join(unfilled.data, 'expectations.txt'), "TOOL('cellsDump', run=RUN)", "TOOL('cellsDump')");
  hr = py(interp, [CLI, ...unfilled.args]);
  assert.equal(hr.status, 2, hr.stderr);
  assert.match(hr.stderr, /^usage: plan-build\.py[^\n]*\n {2}REFUSED — a tools template names \['run'\], which this call does not fill: node tools\/titan\/cells\.mjs dump \{run\}/);
  assert.deepEqual(listFiles(unfilled.out), []);
  // Closed standard streams (round 3, verify N1): never exit 1, never a traceback. stdout closed: refused BEFORE the
  // engine runs (exit 2, nothing written) — also --help; a refusal keeps its own line. stderr closed: nothing leaks to
  // stdout, the exit code holds. stderr a closed pipe: exit 2, not 120.
  const closed = (args, redirect) => spawnSync('bash', ['-c', `exec "$@" ${redirect}`, 'closed', interp, '-B', CLI, ...args], { encoding: 'utf8', env: { ...process.env, PYTHONUTF8: '1' } });
  const sc = synthSetup('stdout-closed');
  const STDOUT_REFUSAL = /^usage: plan-build\.py[^\n]*\n {2}REFUSED — stdout is closed: the report would be lost \(nothing written; run with stdout open\)\n$/;
  for (const [what, args, want, re] of [['a refusal', ['--nope'], 2, /^usage: plan-build\.py[^\n]*\n {2}REFUSED — unknown argument: --nope\n$/],
    ['--help', ['--help'], 2, STDOUT_REFUSAL], ['a plan that builds', sc.args, 2, STDOUT_REFUSAL]]) {
    const x = closed(args, '>&-');
    assert.equal(x.status, want, `stdout closed, ${what}: ${x.stderr}`);
    assert.match(x.stderr, re, `stdout closed, ${what}`);
    assert.deepEqual(listFiles(sc.out), [], `stdout closed, ${what}`);
  }
  let x = closed(['--nope'], '2>&-');
  assert.equal(x.status, 2); assert.equal(x.stdout, '');
  x = closed(sc.args, '>&- 2>&-');
  assert.equal(x.status, 2); assert.deepEqual(listFiles(sc.out), []);
  x = closed(sc.args, '2>&-');
  assert.equal(x.status, 0, x.stdout); assert.match(x.stdout, /^generatedWith: argv \[\] · /); assert.deepEqual(listFiles(sc.out), ['expectations.json', 'watchlist.txt']);
  x = py(interp, ['-c', 'import os, subprocess, sys; r, w = os.pipe(); os.close(r); p = subprocess.run([sys.executable, "-B", *sys.argv[1:]], stdout=subprocess.PIPE, stderr=w); sys.stdout.write(f"{p.returncode}|{p.stdout.decode()}")', CLI, '--nope']);
  assert.equal(x.status, 0, x.stderr);
  assert.equal(x.stdout, '2|');
  // python -O / PYTHONOPTIMIZE compiles every plan check out: refused before anything runs (skeptic S1)
  for (const [how, pre, env] of [['-O', ['-O'], {}], ['PYTHONOPTIMIZE', [], { PYTHONOPTIMIZE: '1' }]]) {
    const r = py(interp, [...pre, CLI, ...s.args], { env });
    assert.equal(r.status, 2, `${how}: ${r.stderr}`);
    assert.match(r.stderr, /^usage: plan-build\.py[^\n]*\n {2}REFUSED — the plan checks are asserts, which python -O \/ PYTHONOPTIMIZE compiles out: run without them\n$/, how);
    assert.deepEqual(listFiles(s.out), [], how);
  }
  // lane ids must split as '<short>-<name>' (the watchlist titles do): refused before the watchlist, naming the rule
  const dash = synthSetup('dash');
  edit(path.join(dash.data, 'lanes.txt'), "lanes = {'L1-alpha': L1, 'L2-beta': L2}", "lanes = {'alpha': L1, 'L2-beta': L2}");
  let r = py(interp, [CLI, ...dash.args]);
  assert.equal(r.status, 2, r.stderr);
  assert.match(r.stderr, /REFUSED — lane ids are '<short>-<name>' \(e\.g\. 'L1-alpha'\): \['alpha'\]\n$/);
  for (const id of ['-alpha', 'L1-']) {                   // both halves non-empty (round 3, verify N2)
    const d2 = synthSetup('dash2');
    edit(path.join(d2.data, 'lanes.txt'), "lanes = {'L1-alpha': L1, 'L2-beta': L2}", `lanes = {'${id}': L1, 'L2-beta': L2}`);
    r = py(interp, [CLI, ...d2.args]);
    assert.equal(r.status, 2, `${id}: ${r.stderr}`);
    assert.match(r.stderr, new RegExp(`REFUSED — lane ids are '<short>-<name>' \\(e\\.g\\. 'L1-alpha'\\): \\['${id}'\\]\n$`), id);
  }
  // The one catch-all also takes what is not an Exception: an exit or an interrupt raised inside a data module is exit
  // 2 with one line, never exit 0 with nothing written, never a traceback (skeptic S2 / S4).
  for (const [raise, line] of [['SystemExit("stop here")', 'SystemExit: stop here'], ['SystemExit(0)', 'SystemExit: 0'], ['KeyboardInterrupt()', 'KeyboardInterrupt: ']]) {
    const x = synthSetup('exit');
    fs.appendFileSync(path.join(x.data, 'decisions.txt'), `\nraise ${raise}\n`);
    r = py(interp, [CLI, ...x.args]);
    assert.equal(r.status, 2, `${raise}: ${r.stderr}`);
    assert.equal(r.stderr, `REFUSED — could not finish: ${line} (exit 2; TITAN_DEBUG=1 prints the stack)\n`);
    assert.deepEqual(listFiles(x.out), [], raise);
  }
  // A reader that closed stdout: one line and exit 2, no interpreter noise at shutdown (no exit 120). The read end is
  // closed before the CLI starts, so the write fails every time.
  const pipe = synthSetup('pipe');
  r = py(interp, ['-c', 'import os, subprocess, sys; r, w = os.pipe(); os.close(r); p = subprocess.run([sys.executable, "-B", *sys.argv[1:]], stdout=w, stderr=subprocess.PIPE); sys.stdout.write(f"{p.returncode}\\n{p.stderr.decode()}")', CLI, ...pipe.args]);
  assert.equal(r.status, 0, r.stderr);
  assert.equal(r.stdout, '2\nREFUSED — could not finish: BrokenPipeError: [Errno 32] Broken pipe (exit 2; TITAN_DEBUG=1 prints the stack)\n');
  // Refusals inside the engine (before any check): the snapshot is missing; a data module defines no lanes / expectations.
  const noSnap = synthSetup('nosnap');
  fs.rmSync(path.join(noSnap.plan, 'cells-synth-final.json'));
  r = py(interp, [CLI, ...noSnap.args]);
  assert.equal(r.status, 2); assert.match(r.stderr, /no cells snapshot .* node tools\/titan\/cells\.mjs dump synth-final --json/);
  const noLanes = synthSetup('nolanes');
  edit(path.join(noLanes.data, 'lanes.txt'), "lanes = {'L1-alpha': L1, 'L2-beta': L2}", "lanez = {'L1-alpha': L1, 'L2-beta': L2}");
  r = py(interp, [CLI, ...noLanes.args]);
  assert.equal(r.status, 2); assert.match(r.stderr, /defines no `lanes` dict/);
  const noExp = synthSetup('noexp');
  edit(path.join(noExp.data, 'expectations.txt'), 'expectations = {', 'expectationz = {');
  r = py(interp, [CLI, ...noExp.args]);
  assert.equal(r.status, 2); assert.match(r.stderr, /defines no `expectations` dict/);
  // The exit-code rule: an error nobody planned for is exit 2 with ONE line (never 1, never a bare stack);
  // TITAN_DEBUG=1 adds the stack.
  const bug = synthSetup('bug');
  edit(path.join(bug.data, 'decisions.txt'), "'resolution': f'", "'resolution': undefined_name + f'");
  r = py(interp, [CLI, ...bug.args]);
  assert.equal(r.status, 2, r.stderr);
  assert.equal(r.stderr, "REFUSED — could not finish: NameError: name 'undefined_name' is not defined (exit 2; TITAN_DEBUG=1 prints the stack)\n");
  assert.deepEqual(listFiles(bug.out), []);
  r = py(interp, [CLI, ...bug.args], { env: { TITAN_DEBUG: '1' } });
  assert.equal(r.status, 2); assert.match(r.stderr, /Traceback/);
  const badJson = synthSetup('badjson');
  fs.writeFileSync(path.join(badJson.plan, 'probe-decisions', 'reverted.json'), '[{');
  r = py(interp, [CLI, ...badJson.args]);
  assert.equal(r.status, 2); assert.match(r.stderr, /REFUSED — cannot read the decision file .*reverted\.json: /);
  fs.chmodSync(ro, 0o755);
  // The engine is executed by the CLI, never imported: a plain import refuses.
  const imp = py(interp, ['-c', 'import sys; sys.path[:0] = [sys.argv[1], sys.argv[2]]; import plan_engine', path.join(TITAN, 'plan'), TITAN]);
  assert.notEqual(imp.status, 0);
  assert.match(imp.stderr, /ImportError: plan_engine\.py is executed by tools\/titan\/plan\/plan-build\.py \(runpy\), not imported/);
  // Without plan.json sectionOrder the order is gate-driver.sh DEFAULT_SECTIONS; a gate-driver.sh without that line
  // refuses (a mirror of the CLI, the engine and gate_common, so the real gate-driver.sh is never touched).
  const m = tmpdir('no-order');
  fs.mkdirSync(path.join(m, 'tools', 'titan', 'plan'), { recursive: true });
  for (const f of ['plan-build.py', 'plan_engine.py']) fs.copyFileSync(path.join(TITAN, 'plan', f), path.join(m, 'tools', 'titan', 'plan', f));
  for (const f of ['gate_common.py', 'code-paths.txt']) fs.copyFileSync(path.join(TITAN, f), path.join(m, 'tools', 'titan', f));
  fs.writeFileSync(path.join(m, 'tools', 'titan', 'gate-driver.sh'), '#!/usr/bin/env bash\n# no section list here\n');
  const noOrder = variant({ ...synth, sectionOrder: undefined });
  r = py(interp, [path.join(m, 'tools', 'titan', 'plan', 'plan-build.py'), ...swapData(noOrder)]);
  assert.equal(r.status, 2, r.stderr);
  assert.match(r.stderr, /REFUSED — no DEFAULT_SECTIONS line in .*gate-driver\.sh: give plan\.json sectionOrder\n$/);
  assert.deepEqual(listFiles(s.out), []);
});

test('plan-build: forward use — a synthetic wave-97 plan end to end through --exp (cells.mjs dump → plan-build → watchlist-check)', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const s = synthSetup('e2e');
  const r = py(interp, [CLI, ...s.args]);
  assert.equal(r.status, 0, r.stderr);
  assert.equal(r.stderr, '');
  assert.deepEqual(listFiles(s.out), ['expectations.json', 'watchlist.txt']);
  const exp = JSON.parse(fs.readFileSync(path.join(s.out, 'expectations.json'), 'utf8'));
  const watch = fs.readFileSync(path.join(s.out, 'watchlist.txt'), 'utf8');
  // the plan: generatedWith (CLI path, empty argv, the inputs), carriers, the complement, the ring-fence, the arm
  assert.equal(exp.generatedWith.script, 'tools/titan/plan/plan-build.py');
  assert.deepEqual(exp.generatedWith.argv, []);
  assert.ok(Object.keys(exp.generatedWith.inputs).some(k => k.endsWith('cells-synth-final.json')));
  assert.ok(Object.keys(exp.generatedWith.inputs).includes('tools/titan/code-paths.txt'));
  assert.deepEqual(exp.unionCaptureCarriers, { web: [], ios: ['wpt__sec-a__a1'], android: ['wpt__sec-b__b1'] });
  assert.equal(exp.mustNotMoveComplement.count, exp.mustNotMoveComplement.cells.length);
  assert.ok(!exp.mustNotMoveComplement.cells.includes('sec-b/ring.html web'));
  assert.deepEqual(exp.ringFenced.cells, ['sec-b/ring.html web', 'sec-b/ring.html ios', 'sec-b/ring.html android']);
  assert.deepEqual(exp.lanes['L1-alpha'].mustNotMove, ['sec-a/a2.html android', 'sec-a/a2.html ios', 'sec-a/a2.html web']);
  assert.deepEqual(exp.abArms.map(a => a.drops), [['U1-ios-S1*', 'U1-ios']]);
  assert.deepEqual(exp.planDecisions, [{ id: 'S1', conflict: 'synthetic', resolution: '2 probe sections, gating flips 1' }]);
  assert.match(r.stdout, /scored cells 20 = carrier cells 2 \+ named must-not-move 4 \+ complement 11 \+ ring-fenced 3\n/);
  assert.match(r.stdout, /L1-alpha: sec-b\/b1\.html android {2}-> carrier of L2-beta\n.*L1-alpha: sec-b\/ring\.html web {2}-> RING-FENCED/s);
  // the device-run guard: --code-paths default (tools/titan/code-paths.txt), the plan's shared root and lane-tree prefix
  assert.match(exp.beforeEveryDeviceRun, /^export PROJECT_ROOT=\/nonexistent\/synthetic-shared-root; /);
  assert.ok(exp.beforeEveryDeviceRun.includes(" -- runtimes apps converter tools/titan Package.swift ':(exclude)tools/titan/results'"));
  assert.ok(exp.beforeEveryDeviceRun.includes("results/wave97-*/_note.md") && exp.beforeEveryDeviceRun.includes("grep -E '/wave97-'"));
  // no wave-55 literal leaks into a plan for another wave
  assert.doesNotMatch(JSON.stringify(exp) + watch, /wave5\d/);
  // every rendered reader command names an existing shared tool outside results/, with --exp where it reads a plan
  const cmds = [exp.adjudicate, exp.scoreOfRecord, exp.scoreReadout, exp.geometryGate.closingCmd, ...exp.openingGate.alsoRun, exp.snapshot, exp.stage1Probe.hashRead, exp.probeRun.hashRead,
    ...Object.values(exp.stage1Probe.readOut), ...Object.values(exp.probeRun.readOut)];
  const readsPlan = ['tools/titan/probe-readout.mjs', 'tools/titan/control-check.mjs', 'tools/titan/geometry/gate.py', 'tools/titan/adjudicate.mjs'];
  let named = 0;
  for (const c of cmds) {
    const tools = (c.match(/tools\/titan\/[A-Za-z0-9_./-]+\.(?:mjs|py|sh)\b/g) || []);
    for (const tool of tools) {
      named++;
      assert.ok(!tool.startsWith('tools/titan/results/'), `${tool} is a per-wave copy: ${c}`);
      assert.ok(fs.existsSync(path.join(W, tool)), `${tool} does not exist: ${c}`);
      if (readsPlan.includes(tool)) assert.ok(c.includes(`${tool} `) && c.includes(' --exp tools/titan/results/wave97-plan/expectations.json'), `no --exp: ${c}`);
    }
  }
  assert.ok(named >= 15, `only ${named} tool paths rendered`);
  // the shared watchlist reader accepts the generated list on the synthetic run
  const wc = spawnSync(process.execPath, [path.join(TITAN, 'watchlist-check.mjs'), '--run', 'synth-final', '--watch', path.join(s.out, 'watchlist.txt'), '--runs-root', s.runs], { encoding: 'utf8' });
  assert.equal(wc.status, 0, wc.stderr);
  assert.match(wc.stdout, /unmatched 0/);
  // in-place regeneration (--out = the plan dir, reading the installed plan for the append-only check) is deterministic
  fs.copyFileSync(path.join(s.out, 'expectations.json'), path.join(s.plan, 'expectations.json'));
  const again = py(interp, [CLI, ...s.args.slice(0, -1), s.plan]);
  assert.equal(again.status, 0, again.stderr);
  assert.ok(fs.readFileSync(path.join(s.plan, 'expectations.json')).equals(fs.readFileSync(path.join(s.out, 'expectations.json'))));
  assert.equal(again.stdout, r.stdout);
  // a C locale with UTF-8 mode off still prints the report (stdout is reconfigured to UTF-8)
  const c = py(interp, [CLI, ...s.args], { env: { LC_ALL: 'C', LANG: 'C', PYTHONUTF8: '0', PYTHONCOERCECLOCALE: '0' } });
  assert.equal(c.status, 0, c.stderr);
  assert.equal(c.stdout, r.stdout);
  // no bytecode: a copy of the CLI, engine and gate_common run WITHOUT -B leaves no .pyc
  const m = tmpdir('nopyc');
  fs.mkdirSync(path.join(m, 'tools', 'titan', 'plan'), { recursive: true });
  for (const f of ['plan-build.py', 'plan_engine.py']) fs.copyFileSync(path.join(TITAN, 'plan', f), path.join(m, 'tools', 'titan', 'plan', f));
  fs.copyFileSync(path.join(TITAN, 'gate_common.py'), path.join(m, 'tools', 'titan', 'gate_common.py'));
  fs.copyFileSync(path.join(TITAN, 'code-paths.txt'), path.join(m, 'tools', 'titan', 'code-paths.txt'));
  const np = spawnSync(interp, [path.join(m, 'tools', 'titan', 'plan', 'plan-build.py'), ...s.args.slice(0, -1), path.join(m, 'o')],
    { encoding: 'utf8', env: { ...process.env, PYTHONDONTWRITEBYTECODE: '' } });
  assert.equal(np.status, 0, np.stderr);
  const pyc = fs.readdirSync(m, { recursive: true }).filter(f => String(f).endsWith('.pyc'));
  assert.deepEqual(pyc, []);
  // a stray Finder file in the run's sections/ is no section: same plan, exit 0 (skeptic S2)
  const ds = synthSetup('ds');
  fs.writeFileSync(path.join(ds.runs, 'synth-final', 'sections', '.DS_Store'), '');
  const dsr = py(interp, [CLI, ...ds.args]);
  assert.equal(dsr.status, 0, dsr.stderr);
  assert.ok(fs.readFileSync(path.join(ds.out, 'watchlist.txt')).equals(fs.readFileSync(path.join(s.out, 'watchlist.txt'))));
  // the validator and the renderer scan braces the same way: a placeholder after a bash group is filled, ${var} stays
  const bg = synthSetup('group');
  const bgData = JSON.parse(fs.readFileSync(path.join(bg.data, 'plan.json'), 'utf8'));
  bgData.tools = { adjudicate: '{ node tools/titan/adjudicate.mjs {gateDir}/score-final.json {plan}; } 2>&1 | tee {gateDir}/a.txt; echo ${n:-0} ${HOME}' };
  fs.writeFileSync(path.join(bg.data, 'plan.json'), JSON.stringify(bgData));
  const bgr = py(interp, [CLI, ...bg.args]);
  assert.equal(bgr.status, 0, bgr.stderr);
  assert.equal(JSON.parse(fs.readFileSync(path.join(bg.out, 'expectations.json'), 'utf8')).adjudicate,
    '{ node tools/titan/adjudicate.mjs tools/titan/results/wave97-gate/score-final.json --exp tools/titan/results/wave97-plan/expectations.json; } 2>&1 | tee tools/titan/results/wave97-gate/a.txt; echo ${n:-0} ${HOME}');
  // the residual check exempts a geometry command that passes --residual-specs itself: no plan declaration needed
  const rs = synthSetup('residual-flag');
  edit(path.join(rs.data, 'expectations.txt'), "'residualSpecs': 'tools/titan/results/wave97-plan/residual_specs.py'", '');
  const rsData = JSON.parse(fs.readFileSync(path.join(rs.data, 'plan.json'), 'utf8'));
  rsData.tools = { geometry: '{py} tools/titan/geometry/gate.py {run} {plan} --base {base} --residual-specs x.py --sections {sections} --json {d}/geometry.json' };
  fs.writeFileSync(path.join(rs.data, 'plan.json'), JSON.stringify(rsData));
  const rsr = py(interp, [CLI, ...rs.args]);
  assert.equal(rsr.status, 0, rsr.stderr);
  assert.deepEqual(Object.keys(JSON.parse(fs.readFileSync(path.join(rs.out, 'expectations.json'), 'utf8')).geometryGate), ['closingCmd']);
  // The rendered node reader commands RUN as written (skeptic S9): cwd = a mirror tree holding COPIES of the top-level
  // tools (copies: score-gate.mjs's main guard does nothing when started through a symlink) and the workspace
  // node_modules, the plan installed at its planDir (every output lands in the mirror), runs synth-open / synth-pre =
  // copies of the synthetic run. Prose after '   (' is the plan's comment.
  const rm = tmpdir('readers');
  const planAt = path.join(rm, 'tools', 'titan', 'results', 'wave97-plan');
  fs.mkdirSync(planAt, { recursive: true });
  for (const e of fs.readdirSync(TITAN)) if (fs.statSync(path.join(TITAN, e)).isFile()) fs.copyFileSync(path.join(TITAN, e), path.join(rm, 'tools', 'titan', e));
  if (fs.existsSync(path.join(W, 'node_modules'))) fs.symlinkSync(path.join(W, 'node_modules'), path.join(rm, 'node_modules'));
  for (const f of ['expectations.json', 'watchlist.txt']) fs.copyFileSync(path.join(s.out, f), path.join(planAt, f));
  for (const id of ['synth-open', 'synth-pre']) fs.cpSync(path.join(s.runs, 'synth-final'), path.join(s.runs, id), { recursive: true });
  fs.symlinkSync(s.runs, path.join(rm, 'tools', 'titan', 'runs'));     // the mirror's own runs dir (score-gate reads only that)
  const ro1 = exp.stage1Probe.readOut;
  const runs = [['records', ro1.records.split('; ')[0], 0], ['openingGate', exp.openingGate.alsoRun[0], 0], ['snapshot', exp.snapshot, 0],
    ['abDiff', ro1.abDiff, 0], ['score', ro1.score, 0], ['floors', ro1.floors, 1], ['controls', ro1.controls, 0]];
  for (const [name, cmd, want] of runs) {
    // the rendered commands start with the bare word node: run them under the node running this test (round 3, verify N3)
    const x = spawnSync('bash', ['-c', cmd.split('   (')[0]], { cwd: rm, encoding: 'utf8', env: { ...process.env, TITAN_RUNS_ROOT: '/nonexistent', PATH: `${path.dirname(process.execPath)}${path.delimiter}${process.env.PATH || ''}` } });
    assert.equal(x.status, want, `${name}: exit ${x.status}: ${cmd}\n${x.stderr}`);
    assert.doesNotMatch(x.stderr, /REFUSED|usage/i, `${name}: ${x.stderr}`);
  }
  // each reader read the plan it was handed: probe-readout fires the plan's gating row, control-check compared the
  // plan's sections, ab-diff compared the scored cells, the scorer read the generated watchlist
  const rd = (f) => fs.readFileSync(path.join(rm, 'tools', 'titan', 'results', 'wave97-gate', 'stage1', 'synth-pre', f), 'utf8');
  assert.match(rd('floors.txt'), /FIRES {5}L1-alpha {2}sec-a\/a1\.html ios {2}f 0\.93 → f 0\.93 .*rule 3 below floor 0\.95\n/);
  assert.match(rd('abdiff.txt'), /compared 20 cells: 0 differ/);
  assert.match(rd('controls.txt'), /^sec-b {16}android {2}compared {2}3 /m);
  assert.match(rd('score.movers0.txt'), /WATCHLIST \(tools\/titan\/results\/wave97-plan\/watchlist\.txt\):\n {4}sec-a\/css\/sec-a\/a1\.html ios/);
  assert.ok(fs.existsSync(path.join(planAt, 'cells-synth-final.json')));
  // The closing gate as the plan renders it (round 4, forward-use F1): scoreOfRecord and scoreReadout on the closing
  // run, then adjudicate on the record scoreOfRecord wrote — it reads the plan's `expected` and lanes with no key added
  // by hand. The geometry gate needs the wave's probe scripts, so geometry-final.json is a row-less record of the pair.
  fs.cpSync(path.join(s.runs, 'synth-final'), path.join(s.runs, 'synth-close'), { recursive: true });
  const gate = path.join(rm, 'tools', 'titan', 'results', 'wave97-gate');
  fs.writeFileSync(path.join(gate, 'geometry-final.json'), JSON.stringify({ run: 'synth-close', base: 'synth-open', sections: null, rows: [], gatingFail: 0 }));
  for (const [name, cmd, want] of [['scoreOfRecord', exp.scoreOfRecord, 0], ['scoreReadout', exp.scoreReadout, 0], ['adjudicate', exp.adjudicate, 1]]) {
    const x = spawnSync('bash', ['-c', cmd], { cwd: rm, encoding: 'utf8', env: { ...process.env, TITAN_RUNS_ROOT: '/nonexistent', PATH: `${path.dirname(process.execPath)}${path.delimiter}${process.env.PATH || ''}` } });
    assert.equal(x.status, want, `${name}: exit ${x.status}: ${cmd}\n${x.stdout}${x.stderr}`);
    assert.doesNotMatch(x.stderr, /REFUSED|usage|Error/i, `${name}: ${x.stderr}`);
    if (name !== 'adjudicate') continue;
    // adjudicate judged THIS plan: its pre-registered lists (empty), its gating row (a1 ios, unmet on an unchanged run:
    // R4 is the verdict, exit 1), its must-not-move cells
    assert.match(x.stdout, /^record {2}synth-open → synth-close\n/);
    assert.match(x.stdout, /\nok {3}R1 {2}lost 0; pre-registered 0; outside the list 0\n/);
    assert.match(x.stdout, /\nFAIL R4 {2}gating predictions 1, missed 1\n/);
    assert.match(x.stdout, /\nok {3}R5 {2}must-not-move cells 15, moved 0\n/);
    assert.match(x.stdout, /\nADJUDICATION: 1 rule\(s\) broken — do not ship\n$/);
  }
  assert.ok(fs.existsSync(path.join(gate, 'score-final.movers0005.json')) && fs.existsSync(path.join(gate, 'score-final.txt')));
  // --wave and the default --data (plan.json beside the plan) in a mirror tree; no sectionOrder, so the order is the
  // mirror's gate-driver.sh DEFAULT_SECTIONS (reversed here: the probe order follows it, never a sort) and that file
  // is an input of record.
  const wm = tmpdir('wave');
  const wt = path.join(wm, 'tools', 'titan');
  const wp = path.join(wt, 'results', 'wave97-plan');
  fs.mkdirSync(path.join(wt, 'plan'), { recursive: true });
  for (const f of ['plan-build.py', 'plan_engine.py']) fs.copyFileSync(path.join(TITAN, 'plan', f), path.join(wt, 'plan', f));
  for (const f of ['gate_common.py', 'code-paths.txt']) fs.copyFileSync(path.join(TITAN, f), path.join(wt, f));
  fs.writeFileSync(path.join(wt, 'gate-driver.sh'), '#!/usr/bin/env bash\nDEFAULT_SECTIONS="sec-b sec-a"\n');
  fs.cpSync(s.plan, wp, { recursive: true });
  fs.rmSync(path.join(wp, 'expectations.json'));
  for (const f of ['lanes.txt', 'expectations.txt', 'decisions.txt']) fs.copyFileSync(path.join(SYN, f), path.join(wp, f));
  const wData = JSON.parse(fs.readFileSync(path.join(SYN, 'plan.json'), 'utf8'));
  delete wData.sectionOrder;
  fs.writeFileSync(path.join(wp, 'plan.json'), JSON.stringify(wData));
  const wr = py(interp, [path.join(wt, 'plan', 'plan-build.py'), '--wave', '97', '--runs-root', s.runs, '--out', wp], { cwd: wm });
  assert.equal(wr.status, 0, wr.stderr);
  const we = JSON.parse(fs.readFileSync(path.join(wp, 'expectations.json'), 'utf8'));
  assert.ok('tools/titan/gate-driver.sh' in we.generatedWith.inputs && 'tools/titan/results/wave97-plan/plan.json' in we.generatedWith.inputs, Object.keys(we.generatedWith.inputs).join(' '));
  assert.deepEqual(we.probeRun.sections, ['sec-b', 'sec-a']);
  assert.match(wr.stdout, /probe sections \(2\): sec-b,sec-a · not probed: \n/);
});

test('plan-build: each plan check refuses its broken variant of the synthetic plan (exit 1, one line, nothing written)', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const L = 'lanes.txt', E = 'expectations.txt';
  const U2 = "'revertUnits': {'U1-ios': {'commit': 'synthetic U1-ios', 'captures': caps(ios=[stem(A1)]), 'wire': [], 'revertOrder': ['U1-ios']}},";
  const P1 = "units=('U1-ios',))],";
  const GATE = "gating={f'[A] a1 ios': 'U1-ios'})],";
  // [name, data edits [file, old, new], decision / run edits (fn of setup), expected message]
  const cases = [
    ['disjoint captures', [[L, "'captureCarriers': caps(android=[stem(B1)]),", "'captureCarriers': caps(android=[stem(B1)], ios=[stem(A1)]),"]], null, /is a carrier of both L1-alpha and L2-beta/],
    ['disjoint wire', [[L, "'wireCarriers': [],\n  'predictions': [pred(f'{A1}", "'wireCarriers': [stem(B2)],\n  'predictions': [pred(f'{A1}"], [L, "'wireCarriers': [],\n  'predictions': [pred(f'{B1}", "'wireCarriers': [stem(B2)],\n  'predictions': [pred(f'{B1}"]], null, /wire wpt__sec-b__b2 is a carrier of both/],
    ['revert units cover the carriers', [[L, U2, U2.replace("caps(ios=[stem(A1)])", 'caps()')]], null, /L1-alpha \[ios\] revert units \[\] != carriers/],
    ['wire units cover the wire carriers', [[L, "'wireCarriers': [],\n  'predictions': [pred(f'{B1}", "'wireCarriers': [stem(B1)],\n  'predictions': [pred(f'{B1}"]],
      (s) => { const d = path.join(s.runs, 'synth-final', 'sections', 'sec-b', 'per-test-ir'); fs.mkdirSync(d); fs.writeFileSync(path.join(d, 'wpt__sec-b__b1.json'), '{}'); }, /L2-beta wire units/],
    ['wire carrier IR missing', [[L, "'wireCarriers': [],\n  'predictions': [pred(f'{B1}", "'wireCarriers': [stem(B1)],\n  'predictions': [pred(f'{B1}"]], null, /wire carrier IR missing: wpt__sec-b__b1/],
    ['from verified against the snapshot', [[L, "'f 0.93', 'P ≈0.96'", "'f 0.91', 'P ≈0.96'"]], null, /sec-a\/a1\.html ios: brief says "f 0\.91", synth-final says "f 0\.93"/],
    ['prediction on an unscored cell', [[L, "pred(f'{B1} android'", "pred(f'{B1} web') if False else pred(f'sec-a/u1.html android'"]], null, /prediction on an unscored cell: sec-a\/u1\.html android/],
    ['must-not-move on an unscored cell', [[L, "[f'{B2} android', f'{A1} ios']", "[f'{B2} android', f'{A1} ios', 'sec-b/b9.html web']"]], null, /not a scored cell of synth-final: sec-b\/b9\.html web/],
    ['carrier capture missing', [], (s) => fs.rmSync(path.join(s.runs, 'synth-final', 'sections', 'sec-b', 'android-screenshots', 'wpt__sec-b__b1.png')), /carrier capture missing in synth-final: android wpt__sec-b__b1/],
    ['section order drifted', [['plan.json', '"sectionOrder": ["sec-a", "sec-b"]', '"sectionOrder": ["sec-a"]']], null, /gate section list drifted/],
    ['default section order is gate-driver.sh', [['plan.json', ',\n "sectionOrder": ["sec-a", "sec-b"]', '']], null, /gate section list drifted/],
    ['carrier in an unprobed section', [[L, "'probeSections': ['sec-b'],", "'probeSections': [],"]], null, /carrier android wpt__sec-b__b1 sits in an unprobed section/],
    ['native unit read at stage 1', [[L, "'stage1Sections': ['sec-b'],", "'stage1Sections': [],"]], null, /L2-beta U1: no native carrier in a stage-1 section/],
    ['prediction on another cell than its carrier', [[L, "pred(f'{B1} android', 'f 0.92'", "pred(f'{A3} android', 'f 0.9'"]], null, /L2-beta predicts sec-a\/a3\.html android but it is not its carrier/],
    ['scored carrier unpredicted', [[L, "'predictions': [pred(f'{B1} android',", "'predictions': [] and [pred(f'{B1} android',"]], null, /scored carrier cells without a prediction row: \['sec-b\/b1\.html android'\]/],
    ['prediction names an unknown unit', [[L, P1, "units=('U8',), requires=())],"]], null, /L1-alpha sec-a\/a1\.html ios names an unknown unit \['U8'\]/],
    ['a unit that does not carry its row', [[L, U2, U2.replace("'revertOrder': ['U1-ios']}},", "'revertOrder': ['U1-ios']}, 'U2-ios': {'commit': 'x', 'captures': caps(), 'wire': [], 'revertOrder': ['U2-ios']}},")], [L, P1, "units=('U1-ios', 'U2-ios'))],"]], null, /sec-a\/a1\.html ios: unit U2-ios does not carry it/],
    ['revertOrder names an unknown unit', [[L, "'revertOrder': ['U1-ios']}},", "'revertOrder': ['U1-ios', 'U7']}},"]], null, /revertOrder names an unknown unit/],
    ['probe cmd off the interpreter', [[L, "probe(f'{PY} tools", "probe(f'python3.9 tools"]], null, /probe cmd not on the pinned interpreter/],
    ['gating floor is the pass threshold', [[L, 'floor=PASS, gating=True', 'floor=0.9, gating=True']], null, /a gating floor is the pass threshold 0\.95/],
    ['HIGH to P must gate', [[L, 'floor=PASS, gating=True', 'floor=None, gating=False'], [L, GATE, "gating={})],"]], null, /a HIGH\/MED-HIGH prediction to P is not gating/],
    ['f→f carries floorNA', [[L, ', floorNA=FLOOR_NA)', ')']], null, /an f→f row carries floorNA/],
    ['requires within units', [[L, P1, "units=('U1-ios',), requires=('U9',))],"]], null, /requires names a unit the row does not carry/],
    ['undirected needs its why', [[L, P1, "units=('U1-ios',), direction='undirected')],"]], null, /needs its own directionWhy/],
    ['probe keyCells match expect', [[L, "{f'[A] a1 ios': f'{A1} ios', f'[A] a2 ios': f'{A2} ios'}", "{f'[A] a1 ios': f'{A1} ios'}"]], null, /alpha\.geometry\.py: keyCells/],
    ['probe key needs a capture', [[L, "f'[A] a2 ios': f'{A2} ios'}", "f'[A] a2 ios': 'sec-a/zz.html ios'}"]], null, /\[A\] a2 ios: no ios capture of sec-a\/zz\.html/],
    ['ring-fenced test is no carrier', [[L, "RING = T('sec-b', 'ring')", 'RING = A1']], null, /the ring-fenced test is a carrier/],
    ['gating key reads its own lane', [[L, "{f'[A] a1 ios': f'{A1} ios', f'[A] a2 ios'", "{f'[A] a1 ios': f'{B1} android', f'[A] a2 ios'"]], null, /gating key \[A\] a1 ios reads sec-b\/b1\.html android, a carrier of L2-beta/],
    ['gating key names a known unit', [[L, GATE, "gating={f'[A] a1 ios': 'U9'})],"]], null, /gating key \[A\] a1 ios names an unknown unit U9/],
    ['report key in expect', [[L, GATE, "gating={f'[A] a1 ios': 'U1-ios'}, report=['[A] zz ios'])],"]], null, /report key not in expect/],
    ['key both gating and report', [[L, GATE, "gating={f'[A] a1 ios': 'U1-ios'}, report=['[A] a1 ios'])],"]], null, /a key is both gating and report/],
    ['gating key in expect', [[L, GATE, "gating={f'[A] a1 ios': 'U1-ios', '[A] zz ios': 'U1-ios'})],"]], null, /gating key not in expect/],
    ['contains key in expect', [[L, GATE, "gating={f'[A] a1 ios': 'U1-ios'}, contains={'[A] zz ios': 'x'})],"]], null, /contains key not in expect/],
    ['dropped key not expected', [[L, GATE, "gating={f'[A] a1 ios': 'U1-ios'}, dropped={'[A] a2 ios': 'x'})],"]], null, /a dropped key is still expected/],
    ['requires names a gating key', [[L, GATE, "gating={f'[A] a1 ios': 'U1-ios'}, requires={'[A] a2 ios': ['U1-ios']})],"]], null, /requires names a non-gating key/],
    ['requires names a known unit', [[L, GATE, "gating={f'[A] a1 ios': 'U1-ios'}, requires={'[A] a1 ios': ['U9']})],"]], null, /requires names an unknown unit/],
    ['tally key exists', [[E, 'WATCH_EXTRA', "TALLY = {'full': [{'cell': f'{A1} ios', 'keys': ['alpha.geometry.py [A] zz ios']}], 'part': [], 'paintOrderOnly': []}\nWATCH_EXTRA"]], null, /tally key missing from every geometryProbes/],
    ['tally key platform', [[E, 'WATCH_EXTRA', "TALLY = {'full': [{'cell': f'{B1} android', 'keys': ['alpha.geometry.py [A] a2 ios']}], 'part': [], 'paintOrderOnly': []}\nWATCH_EXTRA"]], null, /tally key platform differs/],
    ['tally cell is a P→P row', [[E, 'WATCH_EXTRA', "TALLY = {'full': [{'cell': f'{A1} ios', 'keys': ['alpha.geometry.py [A] a1 ios']}], 'part': [], 'paintOrderOnly': []}\nWATCH_EXTRA"]], null, /tally cell is not a P→P prediction row: sec-a\/a1\.html ios/],
    ['arm names are unique', [[E, "  'abArms': ARMS,", "  'abArms': ARMS + ARMS,"]], null, /two A\/B arms share a name/],
    ['stayDegenerate names a row', [[E, "'stayDegenerateEvenIfPass': [],", "'stayDegenerateEvenIfPass': ['sec-a/a2.html ios (x)'],"]], null, /stayDegenerateEvenIfPass names a cell with no prediction row/],
    ['a DEGENERATE row is listed', [[L, "'flip (synthetic)'", "'flip, DEGENERATE even if P (synthetic)'"]], null, /stayDegenerateEvenIfPass omits it/],
    ['watch line matches one test', [[E, "[f'{A3} android']", "['sec-a/zz.html android']"]], null, /watch line 'sec-a\/zz\.html android' matches 0 tests/],
    ['watch line is a scored cell', [[E, "[f'{A3} android']", "['sec-a/u1.html android']"]], null, /watch line 'sec-a\/u1\.html android' is not a scored cell/],
    ['a watch line without a platform names a test path', [[E, "[f'{A3} android']", "['a3.html']"]], null, /watch line 'a3\.html' has no scored cell/],
    ['contingency row pre-registered', [], (s) => wjson(s, 'contingency', [{ lane: 'L2-beta', unit: 'U9', run: 'synth-pre', why: 'x' }]), /contingency row L2-beta U9: not a pre-registered contingencyUnits entry/],
    ['reverted row lane', [], (s) => wjson(s, 'reverted', [{ lane: 'L9-x', unit: 'U1', run: 'synth-pre', rule: '1' }]), /reverted row names no lane: L9-x/],
    ['reverted row unit', [], (s) => wjson(s, 'reverted', [{ lane: 'L2-beta', unit: 'U9', run: 'synth-pre', rule: '1' }]), /reverted row L2-beta U9: not a revert unit/],
    ['looks one row per cell', [], (s) => wjson(s, 'looks', [LOOK, LOOK]), /looks\.json: one row per cell/],
    ['looks need a hook', [], (s) => wjson(s, 'looks', [LOOK]), /defines no apply_looks\(\) hook/],
    ['append-only: reverted', [], (s) => installed(s, { probeDecisions: { reverted: [{ lane: 'L1-alpha', unit: 'U1-ios', run: 'synth-pre' }] } }), /decision row dropped: L1-alpha U1-ios at synth-pre .* \(append-only\)/],
    ['append-only: contingency', [], (s) => installed(s, { contingencyLanded: [{ lane: 'L2-beta', unit: 'U1b' }] }), /contingency row dropped: L2-beta U1b/],
    ['append-only: restate', [], (s) => installed(s, { lanes: { 'L1-alpha': { predictions: [{ cell: 'sec-a/a1.html ios', restated: 'x' }] } } }), /RESTATE row dropped: sec-a\/a1\.html ios/],
    ['append-only: looks', [], (s) => installed(s, { probeDecisions: { looks: [{ cell: 'sec-a/a2.html ios', run: 'synth-probe' }] } }), /looks row dropped: sec-a\/a2\.html ios at synth-probe/],
    ['append-only: a reverted row at another run', [], (s) => { wjson(s, 'reverted', [{ lane: 'L1-alpha', unit: 'U1-ios', run: 'synth-pre', rule: '1' }]); installed(s, { probeDecisions: { reverted: [{ lane: 'L1-alpha', unit: 'U1-ios', run: 'synth-x' }] } }); }, /decision row dropped: L1-alpha U1-ios at synth-x/],
    ['append-only: a looks row at another run', [[L, RING_LINE, RING_LINE + "\ndef apply_looks(): pass"]], (s) => { wjson(s, 'looks', [{ ...LOOK, cell: 'sec-a/a3.html web' }]); installed(s, { probeDecisions: { looks: [{ cell: 'sec-a/a3.html web', run: 'synth-x' }] } }); }, /looks row dropped: sec-a\/a3\.html web at synth-x/],
    ['reverted: one row per unit', [], (s) => wjson(s, 'reverted', [{ lane: 'L1-alpha', unit: 'U1-ios', run: 'synth-pre', rule: '1' }, { lane: 'L1-alpha', unit: 'U1-ios', run: 'synth-probe', rule: '2' }]), /reverted\.json: one row per UNIT/],
    ['a RESTATE names a prediction row', [], (s) => wjson(s, 'restate', { 'sec-b/B1.html android': { to: 'f ≈0.99', why: 'x' } }), /RESTATE names a cell with no prediction row: \['sec-b\/B1\.html android'\]/],
    ['tally keys need a residual declaration', [[E, "'residualSpecs': 'tools/titan/results/wave97-plan/residual_specs.py'", ''], [L, "'f 0.93', 'P ≈0.96'", "'P 0.96', 'P ≈0.97'"], [L, GATE, 'gating={})],'],
      [E, 'WATCH_EXTRA', "TALLY = {'full': [{'cell': f'{A1} ios', 'keys': ['alpha.geometry.py [A] a1 ios']}], 'part': [], 'paintOrderOnly': []}\nWATCH_EXTRA"]],
      (s) => { const f = path.join(s.plan, 'cells-synth-final.json'); const j = JSON.parse(fs.readFileSync(f, 'utf8')); j.cells['sec-a/a1.html ios'] = 'P 0.96'; fs.writeFileSync(f, JSON.stringify(j)); },
      /gating \/ tally keys \['alpha\.geometry\.py \[A\] a1 ios'\] but no expectations\['geometryGate'\]\['residualSpecs'\]/],
    ['gating keys need a residual declaration', [[E, "'residualSpecs': 'tools/titan/results/wave97-plan/residual_specs.py'", '']], null, /gating \/ tally keys \['alpha\.geometry\.py \[A\] a1 ios'\] but no expectations\['geometryGate'\]\['residualSpecs'\]/],
    ['restate re-gates with a why', [[L, U2, U2.replace("'revertOrder': ['U1-ios']}},", "'revertOrder': ['U1-ios']}, 'U2-ios': {'commit': 'x', 'captures': caps(ios=[stem(A1)]), 'wire': [], 'revertOrder': ['U2-ios']}},")], [L, P1, "units=('U1-ios', 'U2-ios'), requires=('U1-ios',))],"]],
      (s) => { wjson(s, 'reverted', [{ lane: 'L1-alpha', unit: 'U1-ios', run: 'synth-pre', rule: '1' }]); wjson(s, 'restate', { 'sec-a/a1.html ios': { gating: true, floor: 0.95 } }); }, /gating, but its required unit\(s\) \['U1-ios'\] are reverted/],
    ['stem of a non-test path', [[L, RING_LINE, RING_LINE + "\nstem('sec-b/ring')"]], null, /plan check failed: sec-b\/ring \(exit 1/],
    ['a component PNG is not a capture', [[L, "f'[A] a2 ios': f'{A2} ios'}", "f'[A] a2 ios': 'sec-a/a2/1.html ios'}"]], (s) => fs.writeFileSync(path.join(s.runs, 'synth-final', 'sections', 'sec-a', 'ios-screenshots', 'wpt__sec-a__a2__1.png'), ''), /\[A\] a2 ios: no ios capture of sec-a\/a2\/1\.html in synth-final/],
    ['resolve needs exactly one stem', [[L, RING_LINE, RING_LINE + "\nresolve('a9')"]], null, /resolve\('a9'\): \[\]/],
    ['a gating row has a direction', [[L, P1, "units=('U1-ios',), direction='undirected', directionWhy='x')],"]], null, /a gating row must have a direction/],
    ['down-preregistered needs predictedDelta', [[L, P1, "units=('U1-ios',), direction='down-preregistered', directionWhy='x')],"]], null, /sec-a\/a1\.html ios: predictedDelta/],
    ['the complement partitions the scored cells', [[L, RING_LINE, RING_LINE + "\ndef apply_looks(): pass"]], (s) => wjson(s, 'looks', [LOOK]), /the complement does not partition the scored cells/],
    ['the looks picture rule hook runs', [[L, RING_LINE, RING_LINE + "\ndef check_look(row): assert row['picture'] != 'bad', 'synthetic picture rule'\ndef apply_looks(): pass"]], (s) => wjson(s, 'looks', [{ ...LOOK, cell: 'sec-a/a3.html web', picture: 'bad' }]), /synthetic picture rule/],
    ['no must-not-move line is a carrier after the hooks', [[L, RING_LINE, RING_LINE + "\ndef apply_looks(): lanes['L1-alpha']['mustNotMove'].append('sec-b/b1.html android')"]], null, /L1-alpha must-not-move sec-b\/b1\.html android is a carrier of L2-beta/],
    ['beforeEveryDeviceRun parses as bash', [[E, "'beforeEveryDeviceRun': BEFORE_EVERY_DEVICE_RUN(),", "'beforeEveryDeviceRun': 'if then',"]], null, /beforeEveryDeviceRun does not parse as bash \(bash -n exit 2\)/],
    ['beforeEveryDeviceRun carries no prose', [[E, "'beforeEveryDeviceRun': BEFORE_EVERY_DEVICE_RUN(),", "'beforeEveryDeviceRun': BEFORE_EVERY_DEVICE_RUN() + ' # (never run twice)',"]], null, /beforeEveryDeviceRun carries prose/],
    ['a RESTATE gate floors at the pass threshold', [], (s) => wjson(s, 'restate', { 'sec-b/b1.html android': { gating: true, floor: 0.9, why: 'x' } }), /every gating prediction floors at the pass threshold/],
    ['a probe cmd changed after probe() is still checked', [[L, RING_LINE, RING_LINE + "\nL1['geometryProbes'][0]['cmd'] = 'python3.9 x.py'"]], null, /C14: a probe cmd off the pinned interpreter/],
    ['a multi-line check message prints its first line only', [['decisions.txt', 'expectations[', "assert False, 'synthetic first line\\nsecond line'\nexpectations["]], null, /: synthetic first line \(exit 1/],
    ['restate keeps the pass floor', [[L, U2, U2.replace("'revertOrder': ['U1-ios']}},", "'revertOrder': ['U1-ios']}, 'U2-ios': {'commit': 'x', 'captures': caps(ios=[stem(A1)]), 'wire': [], 'revertOrder': ['U2-ios']}},")], [L, P1, "units=('U1-ios', 'U2-ios'), requires=('U1-ios',))],"]],
      (s) => { wjson(s, 'reverted', [{ lane: 'L1-alpha', unit: 'U1-ios', run: 'synth-pre', rule: '1' }]); wjson(s, 'restate', { 'sec-a/a1.html ios': { gating: true, floor: 0.9, why: 'x' } }); }, /RESTATE re-gates it without the 0\.95 floor/],
  ];
  for (const [name, edits, act, re] of cases) {
    const s = synthSetup('check');
    for (const [f, o, n] of edits) edit(path.join(s.data, f), o, n);
    if (act) act(s);
    const r = py(interp, [CLI, ...s.args]);
    assert.equal(r.status, 1, `${name}: exit ${r.status}: ${r.stderr}`);
    assert.match(r.stderr, /^PLAN REFUSED — a plan check failed: [^\n]*\(exit 1; nothing written\)\n$/, `${name}: ${r.stderr}`);
    assert.match(r.stderr, re, name);
    assert.equal(r.stdout, '', name);
    assert.deepEqual(listFiles(s.out), [], `${name}: wrote into --out`);
  }
});
const RING_LINE = "RING = T('sec-b', 'ring')";
const LOOK = { lane: 'L2-beta', cell: 'sec-a/a2.html ios', run: 'synth-probe', open: 'P 0.96', probe: 'P 0.97', picture: 'x', why: 'x' };
function wjson(s, name, obj) { fs.writeFileSync(path.join(s.plan, 'probe-decisions', `${name}.json`), JSON.stringify(obj)); }
function installed(s, obj) { fs.writeFileSync(path.join(s.plan, 'expectations.json'), JSON.stringify(obj)); }

test('plan-build: probe decisions on the synthetic plan — a revert withdraws, a contingency lands, a restate re-gates, overrides are recorded', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  // a revert of L1 U1-ios and a landed L2 contingency, given as dry-run overrides (recorded in generatedWith.argv)
  const s = synthSetup('decide');
  const rev = path.join(s.root, 'rev.json'); fs.writeFileSync(rev, JSON.stringify([{ lane: 'L1-alpha', unit: 'U1-ios', run: 'synth-pre', rule: '3: synthetic' }]));
  const con = path.join(s.root, 'con.json'); fs.writeFileSync(con, JSON.stringify([{ lane: 'L2-beta', unit: 'U1b', run: 'synth-pre', why: 'synthetic' }]));
  const hold = path.join(s.root, 'hold.json'); fs.writeFileSync(hold, JSON.stringify({ goSmall: { held: true } }));
  const r = py(interp, [CLI, ...s.args, '--reverted', rev, '--contingency', con, '--holds', hold]);
  assert.equal(r.status, 0, r.stderr);
  const exp = JSON.parse(fs.readFileSync(path.join(s.out, 'expectations.json'), 'utf8'));
  assert.deepEqual(exp.generatedWith.argv, ['--reverted', rev, '--contingency', con, '--holds', hold]);
  const d = exp.probeDecisions.reverted[0];
  assert.deepEqual(d.withdrawnPredictions, ['sec-a/a1.html ios']);
  assert.deepEqual(d.withdrawnGeometryKeys, ['alpha.geometry.py [A] a1 ios']);
  assert.deepEqual(d.carriersWithdrawn.captures, { web: [], ios: ['wpt__sec-a__a1'], android: [] });
  assert.equal(exp.lanes['L1-alpha'].predictions[0].demotedFrom.withdrawn, true);
  assert.equal(exp.lanes['L1-alpha'].predictions[0].gating, false);
  assert.deepEqual(exp.abArms, []);
  assert.equal(exp.abArmsWithdrawn[0].withdrawnBy, 'U1-ios reverted at synth-pre (rule 3: synthetic)');
  assert.deepEqual(exp.lanes['L2-beta'].revertUnits.U1.revertOrder, ['U1b', 'U1']);
  assert.equal(exp.lanes['L2-beta'].revertUnits.U1b.landedAt, 'synth-pre');
  assert.deepEqual(exp.contingencyLanded, [{ lane: 'L2-beta', unit: 'U1b', run: 'synth-pre', why: 'synthetic' }]);
  assert.match(r.stdout, /decisions: reverted 1 · restate 0 · contingency 1 · goSmall True\n/);
  assert.match(r.stdout, /probe decision L1-alpha U1-ios: withdrawn predictions 1, demoted \[\]/);
  assert.match(r.stdout, /A\/B arms:  · withdrawn: drop-L1-U1\n/);
  // a revert of one of two units demotes the row that requires it; a RESTATE with the floor and a why re-gates it
  const s2 = synthSetup('restate');
  const U2 = "'revertUnits': {'U1-ios': {'commit': 'synthetic U1-ios', 'captures': caps(ios=[stem(A1)]), 'wire': [], 'revertOrder': ['U1-ios']}},";
  edit(path.join(s2.data, 'lanes.txt'), U2, U2.replace("'revertOrder': ['U1-ios']}},", "'revertOrder': ['U1-ios']}, 'U2-ios': {'commit': 'x', 'captures': caps(ios=[stem(A1)]), 'wire': [], 'revertOrder': ['U2-ios']}},"));
  edit(path.join(s2.data, 'lanes.txt'), "units=('U1-ios',))],", "units=('U1-ios', 'U2-ios'), requires=('U1-ios',))],");
  wjson(s2, 'reverted', [{ lane: 'L1-alpha', unit: 'U1-ios', run: 'synth-pre', rule: '1' }]);
  let r2 = py(interp, [CLI, ...s2.args]);
  assert.equal(r2.status, 0, r2.stderr);
  let e2 = JSON.parse(fs.readFileSync(path.join(s2.out, 'expectations.json'), 'utf8'));
  assert.deepEqual(e2.probeDecisions.reverted[0].demotedPredictions, ['sec-a/a1.html ios']);
  assert.equal(e2.lanes['L1-alpha'].predictions[0].direction, 'undirected');
  assert.deepEqual(e2.abArms, [], 'the arm keeps no unit: U1-ios was its only unit');
  assert.equal(e2.abArmsWithdrawn[0].arm, 'drop-L1-U1');
  wjson(s2, 'restate', { 'sec-a/a1.html ios': { gating: true, floor: 0.95, to: 'P ≈0.97', why: 'PLAN §10 synthetic' } });
  r2 = py(interp, [CLI, ...s2.args]);
  assert.equal(r2.status, 0, r2.stderr);
  e2 = JSON.parse(fs.readFileSync(path.join(s2.out, 'expectations.json'), 'utf8'));
  assert.equal(e2.lanes['L1-alpha'].predictions[0].restated, 'PLAN §10 synthetic');
  assert.equal(e2.lanes['L1-alpha'].predictions[0].gating, true);
  assert.equal(e2.lanes['L1-alpha'].predictions[0].to, 'P ≈0.97');
  assert.ok(!('why' in e2.lanes['L1-alpha'].predictions[0]), 'a RESTATE why lands in `restated`, never on the row');
  // the counts the prose quotes come from the rows: a gating P→P row is no f→P flip
  const s3 = synthSetup('pp');
  edit(path.join(s3.data, 'lanes.txt'), "'f 0.93', 'P ≈0.96'", "'P 0.96', 'P ≈0.97'");
  const snap = path.join(s3.plan, 'cells-synth-final.json');
  const sj = JSON.parse(fs.readFileSync(snap, 'utf8')); sj.cells['sec-a/a1.html ios'] = 'P 0.96'; fs.writeFileSync(snap, JSON.stringify(sj));
  const r3 = py(interp, [CLI, ...s3.args]);
  assert.equal(r3.status, 0, r3.stderr);
  const e3 = JSON.parse(fs.readFileSync(path.join(s3.out, 'expectations.json'), 'utf8'));
  assert.equal(e3.planDecisions[0].resolution, '2 probe sections, gating flips 0');
});

test('plan-build: the default tools table names shared tools only, each existing, with --exp exactly where the tool reads a plan', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const r = py(interp, ['-c', 'import json, runpy, sys; g = runpy.run_path(sys.argv[1], run_name="plan_build_table"); print(json.dumps([g["DEFAULT_TOOLS"], {k: sorted(v) for k, v in g["TOOL_PLACEHOLDERS"].items()}]))', CLI]);
  assert.equal(r.status, 0, r.stderr);
  const [table, placeholders] = JSON.parse(r.stdout);
  const readsPlan = new Set(['tools/titan/probe-readout.mjs', 'tools/titan/control-check.mjs', 'tools/titan/geometry/gate.py', 'tools/titan/adjudicate.mjs']);
  const refusesPlan = new Set(['tools/titan/ab-diff.mjs', 'tools/titan/score-gate.mjs', 'tools/titan/build-hash.sh', 'tools/titan/watchlist-check.mjs', 'tools/titan/cells.mjs', 'tools/titan/ab-arms.sh']);
  assert.deepEqual(Object.keys(placeholders).sort(), Object.keys(table).sort());
  assert.deepEqual(Object.keys(table).sort(), ['abDiff', 'adjudicate', 'adjudicateNoGeometry', 'cellsDump', 'controls', 'floors', 'geometry', 'geometryClosing', 'hashRead', 'hashReadNote', 'score', 'scoreOfRecord', 'scoreReadout', 'watchlistCheck']);
  for (const [name, tpl] of Object.entries(table)) {
    assert.doesNotMatch(tpl, /wave\d/, name);
    const tools = tpl.match(/tools\/titan\/[A-Za-z0-9_./-]+\.(?:mjs|py|sh)\b/g) || [];
    assert.ok(tools.length >= 1, `${name} names no tool`);
    for (const tool of tools) {
      assert.ok(fs.existsSync(path.join(W, tool)), `${name}: ${tool} does not exist`);
      assert.ok(!tool.startsWith('tools/titan/results/'));
      if (name !== 'hashReadNote') {
        assert.ok(readsPlan.has(tool) || refusesPlan.has(tool), `${name}: ${tool} not classified`);
        assert.equal(tpl.includes('{plan}'), readsPlan.has(tool), `${name}: {plan} must appear exactly when ${tool} reads a plan`);
      }
    }
    // each default template uses only the placeholders ITS call fills (round 3, verify N4)
    for (const m of tpl.matchAll(/\{([A-Za-z0-9_]+)\}/g)) assert.ok(placeholders[name].includes(m[1]), `${name}: {${m[1]}}`);
  }
});

test('plan-build: no wave literal on a code line of the engine or the CLI', () => {
  for (const f of [ENGINE, CLI]) {
    const bad = fs.readFileSync(f, 'utf8').split('\n').map((l, i) => [i + 1, l]).filter(([, l]) => /wave[0-9]{2}/.test(l) && !l.trim().startsWith('#'));
    assert.deepEqual(bad, [], `${path.basename(f)}: a wave literal outside a comment`);
  }
});

test('plan-build: wave-55 golden from tracked inputs + the vendored run listing — watchlist IDENTICAL, expectations PROJECTION(generatedWith)', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const out = path.join(tmpdir('golden'), 'o');
  const r = py(interp, [CLI, ...wave55Args(listingRunsRoot(), out)]);
  assert.equal(r.status, 0, r.stderr);
  assertWave55Outputs(out, r.stdout);
});

test('plan-build: differential vs the frozen wave55-plan/plan-build.py (scratch mirror) on the vendored run listing', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const runs = listingRunsRoot();
  const frozen = runFrozen(interp, runs);
  // the oracle itself reproduces the record on the rebuilt run (the listing is faithful)
  assert.ok(fs.readFileSync(path.join(frozen.out, 'expectations.json')).equals(fs.readFileSync(path.join(P55, 'expectations.json'))));
  assert.ok(fs.readFileSync(path.join(frozen.out, 'watchlist.txt')).equals(fs.readFileSync(path.join(P55, 'watchlist.txt'))));
  const out = path.join(tmpdir('diff'), 'o');
  const r = py(interp, [CLI, ...wave55Args(runs, out)]);
  assert.equal(r.status, 0, r.stderr);
  assert.ok(fs.readFileSync(path.join(out, 'watchlist.txt')).equals(fs.readFileSync(path.join(frozen.out, 'watchlist.txt'))));
  assertStdoutProjection(frozen.stdout, r.stdout);
  // The probe-decision logic on wave 55's own lanes (skeptic S7): two landed contingencies and four reverts — a
  // narrowed arm (drop-L4-U2 keeps U2-android), a withdrawn arm and the may-move withdrawal (L6 U2), a reverted
  // contingency child (L1 NB-ios-b), a demotion through `requires` (L5 U2o-ios) — fed to both copies in ONE mirror
  // tree with no installed plan (a first generation: the recorded reverts are not append-only constraints here).
  const both = runBothWithDecisions(interp, runs);
  assert.equal(both.shared.status, 0, both.shared.stderr);
  assert.ok(both.frozen.watch.equals(both.shared.watch), 'watchlist differs from the frozen copy on the decision set');
  const fj = projectGeneratedWith(both.frozen.exp), sj = projectGeneratedWith(both.shared.exp);
  assert.deepEqual(sj.dropped.sort(), GOLDENS.projection.droppedInputs);
  assert.equal(pyDump(sj.j), pyDump(fj.j), 'expectations.json differs from the frozen copy outside generatedWith on the decision set');
  assert.equal(pyDump(JSON.parse(both.shared.exp)), both.shared.exp);
  // the set did reach every branch it is there for (a vacuous differential would pin nothing)
  const e = JSON.parse(both.shared.exp);
  assert.deepEqual(e.abArms.find(a => a.arm === 'drop-L4-U2').units, ['U2-android']);
  assert.ok(e.abArmsWithdrawn.some(a => a.arm === 'drop-L6-U2'));
  assert.ok(e.probeDecisions.reverted.some(d => d.mayMoveWithdrawn && d.mayMoveWithdrawn.android.length));
  assert.ok(e.probeDecisions.reverted.some(d => d.demotedPredictions.length));
  assert.deepEqual(e.contingencyLanded.map(c => c.unit), ['NB-ios-b', 'U1-ios-LRM']);
  const fl = both.frozen.stdout.split('\n'), sl = both.shared.stdout.split('\n');
  assert.deepEqual(sl.slice(1), fl.slice(1));
  assert.equal(sl[0], fl[0].replace(/ · (\d+) input files/, (_, k) => ` · ${Number(k) + GOLDENS.projection.droppedInputs.length} input files`));
});

// One scratch mirror holding the frozen copy AND the shared tool (with its wave-55 data), the installed plan removed;
// both run with cwd = the mirror on the same decision overrides (relative paths, so both record the same argv).
function runBothWithDecisions(interp, runsRoot) {
  const m = fs.realpathSync(tmpdir('both'));     // real path: both copies then record the decision files alike
  for (const d of ['wave55-plan', 'wave55-hyphen-ios-linebox', 'wave55-android-paint-order']) {
    fs.cpSync(path.join(TITAN, 'results', d), path.join(m, 'tools', 'titan', 'results', d), { recursive: true });
  }
  fs.rmSync(path.join(m, 'tools', 'titan', 'results', 'wave55-plan', 'expectations.json'));
  fs.cpSync(path.join(TITAN, 'plan'), path.join(m, 'tools', 'titan', 'plan'), { recursive: true });
  fs.cpSync(FIX, path.join(m, 'tools', 'titan', 'fixtures', 'plan'), { recursive: true });
  for (const f of ['gate_common.py', 'code-paths.txt']) fs.copyFileSync(path.join(TITAN, f), path.join(m, 'tools', 'titan', f));
  fs.symlinkSync(runsRoot, path.join(m, 'tools', 'titan', 'runs'));
  fs.mkdirSync(path.join(m, 'dec'));
  const row = (lane, unit, extra) => ({ lane, unit, run: 'wave55-pre', ...extra });
  fs.writeFileSync(path.join(m, 'dec', 'contingency.json'), JSON.stringify([
    row('L1-hyphen-ios-linebox', 'NB-ios-b', { why: 'synthetic: R1 signature' }), row('L5-counter-suffix-rows', 'U1-ios-LRM', { why: 'synthetic: H WRONG' })]));
  fs.writeFileSync(path.join(m, 'dec', 'reverted.json'), JSON.stringify([
    row('L4-ua-heading-margin', 'U2-ios', { rule: '3: synthetic' }), row('L6-android-paint-order', 'U2', { rule: '1: synthetic' }),
    row('L1-hyphen-ios-linebox', 'NB-ios-b', { rule: '4: synthetic' }), row('L5-counter-suffix-rows', 'U2o-ios', { rule: '4: synthetic' })]));
  const dec = ['--reverted', 'dec/reverted.json', '--contingency', 'dec/contingency.json'];
  const read = (r, o) => ({ ...r, watch: fs.readFileSync(path.join(o, 'watchlist.txt')), exp: fs.readFileSync(path.join(o, 'expectations.json'), 'utf8') });
  const fr = py(interp, [path.join(m, 'tools', 'titan', 'results', 'wave55-plan', 'plan-build.py'), ...dec, '--out', path.join(m, 'of')], { cwd: m });
  assert.equal(fr.status, 0, `frozen copy failed on the decision set: ${fr.stderr}`);
  const sr = py(interp, [path.join(m, 'tools', 'titan', 'plan', 'plan-build.py'), '--exp', 'tools/titan/results/wave55-plan/expectations.json',
    '--data', 'tools/titan/fixtures/plan/wave55/plan.json', '--code-paths', 'tools/titan/fixtures/plan/wave55.code-paths.txt', ...dec, '--out', path.join(m, 'os')], { cwd: m });
  return { frozen: read(fr, path.join(m, 'of')), shared: sr.status === 0 ? read(sr, path.join(m, 'os')) : { ...sr } };
}

test('plan-build: wave-55 golden and differential on the local run of record (local run)', (t) => {
  const id = GOLDENS.runs[0];
  const dir = localRunOrSkip(t, id, { source: 'tools/titan/fixtures/plan/goldens.json' });
  if (!dir) return;
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const runsRoot = path.dirname(dir);
  const out = path.join(tmpdir('local'), 'o');
  const r = py(interp, [CLI, ...wave55Args(runsRoot, out)]);
  assert.equal(r.status, 0, r.stderr);
  assertWave55Outputs(out, r.stdout);
  const frozen = runFrozen(interp, runsRoot);
  assert.ok(fs.readFileSync(path.join(frozen.out, 'expectations.json')).equals(fs.readFileSync(path.join(P55, 'expectations.json'))));
  assertStdoutProjection(frozen.stdout, r.stdout);
});

// ── the hand-off contract (round 4, cross-review forward-use F1) ──────────────────────────────────────────────────────
// plan-build checks the plan it is about to write against HANDOFF_KEYS (the keys the downstream tools read without a
// default). Test 11 pins that table against plan-prose's published key table both ways and drives each branch of the
// check; test 12 hands the files plan-build WROTE to plan-prose --fill / --check and to land-units.sh --check. Together
// they are the contract between the lanes: a key either side adds, drops or retypes fails here.
const PROSE_KEYS = path.join(TITAN, 'fixtures', 'plan-prose', 'plan-keys.json');
const COMPAT = { cmd: 'str', dir: 'str' };          // plan-build's two refinements of plan-prose's `str`

test('plan-build: hand-off keys — the table matches plan-prose\'s plan-keys.json both ways; a plan missing or mistyping one is refused once, every offender listed (exit 2, nothing written)', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const r = py(interp, ['-c', 'import json, runpy, sys; g = runpy.run_path(sys.argv[1], run_name="plan_build_table"); print(json.dumps(g["HANDOFF_KEYS"]))', CLI]);
  assert.equal(r.status, 0, r.stderr);
  const mine = new Map(JSON.parse(r.stdout).map(([key, type, readers]) => [key, { type, readers: readers.split(',') }]));
  // plan-prose's table twice: as published (plan-keys.json) and as plan-prose.py builds it now (plan_keys_doc())
  const live = py(interp, ['-c', 'import json, runpy, sys; g = runpy.run_path(sys.argv[1], run_name="plan_prose_table"); print(json.dumps(g["plan_keys_doc"]()["plan"]))', path.join(TITAN, 'plan', 'plan-prose.py')]);
  assert.equal(live.status, 0, live.stderr);
  for (const theirs of [JSON.parse(fs.readFileSync(PROSE_KEYS, 'utf8')).plan, JSON.parse(live.stdout)]) {
    // every key plan-prose REQUIRES is checked here, with its type and P among the readers ...
    for (const row of theirs.filter(x => x.required)) {
      const m = mine.get(row.key);
      assert.ok(m, `plan-prose requires ${row.key}; plan-build does not check it`);
      assert.equal(COMPAT[m.type] || m.type, row.type, `${row.key}: plan-build ${m.type} vs plan-prose ${row.type}`);
      assert.ok(m.readers.includes('P'), `${row.key}: reader P missing`);
    }
    // ... and every row that names plan-prose as a reader is a key plan-prose reads, with a compatible type
    for (const [key, m] of mine) {
      if (!m.readers.includes('P')) continue;
      const row = theirs.find(x => x.key === key);
      assert.ok(row, `plan-build names plan-prose as a reader of ${key}, which plan-keys.json does not list`);
      assert.equal(COMPAT[m.type] || m.type, row.type, key);
    }
  }
  // the conditional row (closing step, no-geometry wave): plan-build waives closingCmd exactly where plan-prose does
  const un = py(interp, ['-c', 'import json, runpy, sys; g = runpy.run_path(sys.argv[1], run_name="plan_build_table"); print(json.dumps(g["HANDOFF_UNLESS"]))', CLI]);
  assert.equal(un.status, 0, un.stderr);
  const unless = JSON.parse(un.stdout);
  for (const theirs of [JSON.parse(fs.readFileSync(PROSE_KEYS, 'utf8')).plan, JSON.parse(live.stdout)])
    assert.deepEqual(Object.fromEntries(theirs.filter(x => x.unless).map(x => [x.key, x.unless])), unless);
  assert.deepEqual(unless, { 'geometryGate.closingCmd': 'geometryGate.notApplicable' });
  // ... and waives it only for a non-empty sentence, as plan-prose's conform() does (the engine never writes another
  // value, so the function is asked directly): absent, null, blank, a bool or a dict do not waive
  const wv = py(interp, ['-c', 'import json, runpy, sys; g = runpy.run_path(sys.argv[1], run_name="plan_build_table"); P = "geometryGate.notApplicable"; '
    + 'print(json.dumps([g["waived"](d, P) for d in [{"geometryGate": {"notApplicable": "no key"}}, {}, {"geometryGate": {}}, {"geometryGate": {"notApplicable": None}}, '
    + '{"geometryGate": {"notApplicable": "  "}}, {"geometryGate": {"notApplicable": True}}, {"geometryGate": {"notApplicable": {"a": 1}}}, {"geometryGate": "x"}]]))', CLI]);
  assert.equal(wv.status, 0, wv.stderr);
  assert.deepEqual(JSON.parse(wv.stdout), [true, false, false, false, false, false, false, false]);
  for (const k of ['lanes.*.dir', 'scoreOfRecord', 'scoreReadout', 'geometryGate.closingCmd', 'expected.lost', 'expected.unmeasuredNow', 'expected.newlyMeasured'])
    assert.ok(mine.has(k), `${k} is consumed downstream and must be checked`);
  assert.equal(mine.get('lanes.*.dir').type, 'dir');
  for (const k of ['scoreOfRecord', 'scoreReadout', 'geometryGate.closingCmd']) assert.equal(mine.get(k).type, 'cmd', k);
  assert.ok(mine.get('lanes.*.dir').readers.includes('L'));
  // each branch of the check, on the synthetic plan: one REFUSED line naming EVERY offender with its readers, no file
  const E = 'expectations.txt', L = 'lanes.txt', D = 'decisions.txt';
  const DIR1 = "  'dir': 'tools/titan/results/wave97-alpha',", DIR2 = "'dir': 'tools/titan/results/wave97-beta',";
  const cases = [
    ['two keys missing (an object walk and a top-level key)', [[L, DIR1, ''], [E, "  'scoreOfRecord': TOOL('scoreOfRecord', run=CLOSE),\n", '']],
      '2 key(s) missing: lanes.L1-alpha.dir [land-units --check/plan-prose], scoreOfRecord [readout/adjudicate/plan-prose]'],
    ['null is absent', [[E, "{'lost': [],", "{'lost': None,"]], '1 key(s) missing: expected.lost [adjudicate]'],
    ['a list element walk', [[D, "{'id': 'S1', ", '{']], '1 key(s) missing: planDecisions[0].id [plan-prose]'],
    ['an empty command, an unsafe dir, a union type', [[E, "TOOL('scoreReadout', run=CLOSE)", "''"], [L, DIR2, "'dir': '../x',"], [E, "'notProbed': NOT_PROBED", "'notProbed': 'none'"]],
      "3 key(s) of the wrong type: lanes.L2-beta.dir [land-units --check/plan-prose] (want dir: a relative path of plain segments, got '../x'), " +
      'probeRun.notProbed [plan-prose] (want dict|list, got str), scoreReadout [readout/plan-prose] (want cmd, got an empty string)'],
    ['an absolute dir', [[L, DIR2, "'dir': '/abs/wave97-beta',"]], "lanes.L2-beta.dir [land-units --check/plan-prose] (want dir: a relative path of plain segments, got '/abs/wave97-beta')"],
    ['a wrong parent hides its children', [[E, "'expected': {'lost': [], 'unmeasuredNow': [], 'newlyMeasured': []}", "'expected': []"]],
      '1 key(s) of the wrong type: expected [adjudicate] (want dict, got list) —'],
    ['a bool is no list', [[E, "{'lost': [],", "{'lost': True,"]], '1 key(s) of the wrong type: expected.lost [adjudicate] (want list, got bool) —'],
  ];
  for (const [name, edits, want] of cases) {
    const s = synthSetup('handoff');
    for (const [f, a, b] of edits) edit(path.join(s.data, f), a, b);
    const x = py(interp, [CLI, ...s.args]);
    assert.equal(x.status, 2, `${name}: ${x.stderr}`);
    assert.match(x.stderr, /^usage: plan-build\.py[^\n]*\n {2}REFUSED — the plan lacks what the downstream tools read \(nothing written\): [^\n]*\n$/, name);
    assert.ok(x.stderr.includes(want), `${name}: ${x.stderr}`);
    assert.equal(x.stdout, '', name);
    assert.deepEqual(listFiles(s.out), [], name);
  }
  // `any` accepts null (plan-prose renders it as text): a null stage-1 run id still builds
  const a = synthSetup('handoff-any');
  edit(path.join(a.data, E), "{'runId': 'synth-pre',", "{'runId': None,");
  const ar = py(interp, [CLI, ...a.args]);
  assert.equal(ar.status, 0, ar.stderr);
  assert.equal(JSON.parse(fs.readFileSync(path.join(a.out, 'expectations.json'), 'utf8')).stage1Probe.runId, null);
});

// land-units on the files plan-build WROTE into s.out (test 12; the closing step's key-less plan reuses it): the
// manifest from the synthetic tables, then --check of that plan in a throwaway git repo: exit 0, landable, no ERROR.
function landingCheck(s, exp) {
  // the manifest from the synthetic tables, then --check of that plan in a git repo made here (git init,
  // a local identity, never a worktree of this repo), each lane dir delivering its patches with a COMPLETE note.
  const LU = path.join(TITAN, 'land-units.sh');
  const tables = path.join(SYN, 'landing.tables');
  const manifest = path.join(s.out, 'landing-manifest.json');
  const shim = tmpdir('lu-shim');
  fs.writeFileSync(path.join(shim, 'pgrep'), '#!/bin/sh\nexit 1\n', { mode: 0o755 });   // no busy process: other tests' stubs are not ours
  const luTmp = tmpdir('lu-tmp');
  const luEnv = { ...process.env, PATH: `${shim}${path.delimiter}${path.dirname(process.execPath)}${path.delimiter}${process.env.PATH || ''}`, TMPDIR: luTmp, GIT_OPTIONAL_LOCKS: '0', LC_ALL: 'C' };
  const em = spawnSync('bash', [LU, '--tables', tables, '--manifest', manifest, '--emit-manifest'], { encoding: 'utf8', env: luEnv });
  assert.equal(em.status, 0, em.stdout + em.stderr);
  const repo = tmpdir('lu-repo');
  assert.ok(!repo.startsWith(W + path.sep));
  const git = (...a) => { const g = spawnSync('git', ['-C', repo, ...a], { encoding: 'utf8', env: luEnv }); assert.equal(g.status, 0, `git ${a.join(' ')}: ${g.stderr}`); return g.stdout; };
  git('init', '-q', '-b', 'main');
  assert.equal(fs.realpathSync(git('rev-parse', '--show-toplevel').trim()), fs.realpathSync(repo));
  git('config', 'user.name', 'Plan test'); git('config', 'user.email', 'plan-test@example.invalid'); git('config', 'commit.gpgsign', 'false');
  fs.writeFileSync(path.join(repo, 'README'), 'synthetic base\n');
  git('add', '-A'); git('commit', '-q', '-m', 'synthetic base');
  const newFile = (rel, line) => `diff --git a/${rel} b/${rel}\nnew file mode 100644\n--- /dev/null\n+++ b/${rel}\n@@ -0,0 +1 @@\n+${line}\n`;
  const sha = (f) => spawnSync(process.execPath, ['-e', 'process.stdout.write(require("crypto").createHash("sha256").update(require("fs").readFileSync(process.argv[1])).digest("hex"))', f], { encoding: 'utf8' }).stdout;
  for (const [lane, patches] of [['L1-alpha', { 'unit-U1-ios.patch': newFile('src/alpha.txt', 'alpha one') }],
    ['L2-beta', { 'unit-U1.patch': newFile('src/beta.txt', 'beta one'), 'unit-U1b.patch': newFile('src/beta-b.txt', 'beta re-cut') }]]) {
    const d = path.join(repo, exp.lanes[lane].dir);       // the lane dir AS THE PLAN NAMES IT
    fs.mkdirSync(d, { recursive: true });
    const lines = [];
    for (const [name, text] of Object.entries(patches)) { fs.writeFileSync(path.join(d, name), text); lines.push(`patch: ${name} sha256 ${sha(path.join(d, name))}`); }
    fs.writeFileSync(path.join(d, '_note.md'), `# synthetic lane note\n\nTREES: ${d} (synthetic)\n\n${lines.join('\n')}\n\nSTATUS: COMPLETE\n`);
    const old = new Date('2026-10-11T00:00:00Z');           // older than freshSecs: the freshness guard reads mtimes
    for (const f of fs.readdirSync(d)) fs.utimesSync(path.join(d, f), old, old);
  }
  const ck = spawnSync('bash', [LU, '--tables', tables, '--manifest', manifest, '--exp', path.join(s.out, 'expectations.json'), '--root', repo, '--check'], { encoding: 'utf8', env: luEnv });
  assert.equal(ck.status, 0, ck.stdout + ck.stderr);
  assert.match(ck.stdout, /\n {2}plan {4}2 plan revert units \(\+ 1 contingency\) agree with the table: lane dirs, unit names, revertOrders \(expectations\.json\)\n/);
  assert.match(ck.stdout, /0 error\(s\)[^\n]*landable/);
  assert.doesNotMatch(ck.stdout, /ERROR/);
}

test('plan-build: hand-off — the files plan-build WROTE are accepted by plan-prose --fill / --check and by land-units.sh --check (throwaway git repo)', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  const s = synthSetup('chain');
  const pb = py(interp, [CLI, ...s.args]);
  assert.equal(pb.status, 0, pb.stderr);
  const exp = JSON.parse(fs.readFileSync(path.join(s.out, 'expectations.json'), 'utf8'));
  landingCheck(s, exp);
  // plan-prose: the same files (plan, cells snapshot, plan-build's report, land-units' manifest) beside a skeleton
  // PLAN.md holding every block plan-prose renders for this plan; --fill, then --check.
  const PROSE = path.join(TITAN, 'plan', 'plan-prose.py');
  fs.copyFileSync(path.join(s.plan, 'cells-synth-final.json'), path.join(s.out, 'cells-synth-final.json'));
  fs.writeFileSync(path.join(s.out, 'plan-build.out.txt'), pb.stdout);
  const args = ['--exp', path.join(s.out, 'expectations.json')];
  const probe = py(interp, [PROSE, '--render', '?', ...args]);
  const have = probe.stderr.match(/\(have: ([^)]*)\)/);
  assert.ok(have, `plan-prose --render ? did not list its blocks: ${probe.stderr}`);
  const names = have[1].split(', ');
  assert.equal(names.length, 15 + 3 * Object.keys(exp.lanes).length, names.join(' '));
  const skel = ['# W97 plan', '', ...names.map(n => `<!-- gen:${n} (plan-prose.py; do not edit by hand) -->\nTO BE RENDERED\n<!-- /gen:${n} -->\n`),
    ...Object.keys(exp.lanes).map(l => `### ${l.replace('-', ' · ')}\n`), '## 9. Decisions', '', ...exp.planDecisions.map(d => `| ${d.id} | hand |`), '', '## 10. Later', ''].join('\n');
  fs.writeFileSync(path.join(s.out, 'PLAN.md'), skel);
  const pf = py(interp, [PROSE, '--fill', ...args]);
  assert.equal(pf.status, 0, pf.stderr);
  assert.match(pf.stdout, new RegExp(`^plan-prose --fill: ${names.length} blocks rendered`));
  const pc = py(interp, [PROSE, '--check', ...args]);
  assert.equal(pc.status, 0, pc.stdout + pc.stderr);
  assert.match(pc.stdout, /plan-prose --check: HOLDS\n$/);
  // the keys other tools consume reach the prose as written, never as "not recorded"
  const filled = fs.readFileSync(path.join(s.out, 'PLAN.md'), 'utf8');
  assert.ok(!filled.includes('TO BE RENDERED'));
  for (const v of [exp.lanes['L1-alpha'].dir, exp.lanes['L2-beta'].dir, exp.scoreOfRecord, exp.scoreReadout, exp.geometryGate.closingCmd])
    assert.ok(filled.includes(v), `not rendered: ${v}`);
  assert.doesNotMatch(filled, /`(scoreOfRecord|scoreReadout|geometryGate\.closingCmd)`: not recorded|\*\*Lane dir\*\* not recorded/);
});

// ── closing step: a plan with NO geometry key (cross/forward-use-chain-2.md N1) ──────────────────────────────────
// The synthetic plan made key-less: L1's one probe goes, and so do the residual specs (L2 declares none already).
const L1_PROBE = `  'geometryProbes': [probe(f'{PY} tools/titan/results/wave97-plan/alpha.geometry.py <run>',
                           {f'[A] a1 ios': GEO_OK, f'[A] a2 ios': GEO_OK},
                           {f'[A] a1 ios': f'{A1} ios', f'[A] a2 ios': f'{A2} ios'},
                           gating={f'[A] a1 ios': 'U1-ios'})],
`;
const RESIDUAL = ",\n                   'residualSpecs': 'tools/titan/results/wave97-plan/residual_specs.py'}";
const NA_SENTENCE = 'the plan declares no geometry key: no lane has a geometry probe and the plan names no residual specs';
const NA_REPORT = 'geometry gate: NOT APPLICABLE — 0 geometry keys in this plan (the read-outs record this and do not judge R6)';
const ADJ = 'node tools/titan/adjudicate.mjs tools/titan/results/wave97-gate/score-final.json --exp tools/titan/results/wave97-plan/expectations.json';

test('plan-build: a plan with no geometry key is written with geometryGate.notApplicable, no closingCmd, adjudicate without --geometry, one report line — and plan-prose / land-units accept it; a plan with keys is unchanged', (t) => {
  const interp = pythonOrSkip(t, { modules: [] });
  if (!interp) return;
  // (1) the key-less plan
  const s = synthSetup('nogeo');
  edit(path.join(s.data, 'lanes.txt'), L1_PROBE, "  'geometryProbes': [],\n");
  edit(path.join(s.data, 'expectations.txt'), RESIDUAL, '}');
  const r = py(interp, [CLI, ...s.args]);
  assert.equal(r.status, 0, r.stderr);
  const lines = r.stdout.split('\n');
  assert.equal(lines.filter(l => l === NA_REPORT).length, 1, r.stdout);
  assert.equal(lines[lines.indexOf(NA_REPORT) - 1], 'geometry keys: 0 = gating 0 + report 0 + control 0 + withdrawn 0; dropped (C4 / C6) 0; probes 0');
  const exp = JSON.parse(fs.readFileSync(path.join(s.out, 'expectations.json'), 'utf8'));
  assert.deepEqual(exp.geometryGate, { notApplicable: NA_SENTENCE });
  assert.equal(exp.adjudicate, ADJ);
  for (const k of ['stage1Probe', 'probeRun']) {
    assert.deepEqual(Object.keys(exp[k].readOut), ['order', 'records', 'abDiff', 'score', 'floors', 'controls'], k);
    assert.doesNotMatch(JSON.stringify(exp[k]), /geometry\/gate\.py/, k);
  }
  assert.doesNotMatch(fs.readFileSync(path.join(s.out, 'expectations.json'), 'utf8'), /geometry-final|--geometry/);
  // plan-prose renders it (a neutral closing-command line) and --fill / --check hold; land-units --check accepts it
  const PROSE = path.join(TITAN, 'plan', 'plan-prose.py');
  landingCheck(s, exp);          // land-units reads no geometry key: the key-less plan lands like the keyed one
  fs.copyFileSync(path.join(s.plan, 'cells-synth-final.json'), path.join(s.out, 'cells-synth-final.json'));
  fs.writeFileSync(path.join(s.out, 'plan-build.out.txt'), r.stdout);
  const args = ['--exp', path.join(s.out, 'expectations.json')];
  const rec = py(interp, [PROSE, '--render', 'record', ...args]);
  assert.equal(rec.status, 0, rec.stderr);
  assert.ok(rec.stdout.includes(`- \`geometryGate.closingCmd\`: none — the geometry gate does not apply to this wave (${NA_SENTENCE}; the read-outs record R6 as not applicable)\n`), rec.stdout);
  assert.ok(rec.stdout.includes(`- \`adjudicate\`: \`${ADJ}\`\n`), rec.stdout);
  assert.doesNotMatch(rec.stdout, /closingCmd`: not recorded/);
  const probe = py(interp, [PROSE, '--render', '?', ...args]);
  const names = probe.stderr.match(/\(have: ([^)]*)\)/)[1].split(', ');
  const skel = ['# W97 plan', '', ...names.map(n => `<!-- gen:${n} (plan-prose.py; do not edit by hand) -->\nTO BE RENDERED\n<!-- /gen:${n} -->\n`),
    ...Object.keys(exp.lanes).map(l => `### ${l.replace('-', ' · ')}\n`), '## 9. Decisions', '', ...exp.planDecisions.map(d => `| ${d.id} | hand |`), '', '## 10. Later', ''].join('\n');
  fs.writeFileSync(path.join(s.out, 'PLAN.md'), skel);
  const pf = py(interp, [PROSE, '--fill', ...args]);
  assert.equal(pf.status, 0, pf.stderr);
  const pc = py(interp, [PROSE, '--check', ...args]);
  assert.equal(pc.status, 0, pc.stdout + pc.stderr);
  // plan-prose waives the closing command ONLY for a non-empty notApplicable: a blank sentence does not waive it
  // (refused, exit 2, naming the key), and neither does a plan with keys whose closingCmd went missing (below)
  const blank = path.join(s.out, 'blank-na.json');
  fs.writeFileSync(blank, JSON.stringify({ ...exp, geometryGate: { notApplicable: '  ' } }));
  const bl = py(interp, [PROSE, '--render', 'record', '--exp', blank]);
  assert.equal(bl.status, 2, bl.stdout + bl.stderr);
  assert.match(bl.stderr, /geometryGate\.closingCmd/);
  // (2) the same plan with keys (the fixture as committed): nothing of the above appears
  const k = synthSetup('withgeo');
  const kr = py(interp, [CLI, ...k.args]);
  assert.equal(kr.status, 0, kr.stderr);
  assert.doesNotMatch(kr.stdout, /NOT APPLICABLE/);
  const kexp = JSON.parse(fs.readFileSync(path.join(k.out, 'expectations.json'), 'utf8'));
  assert.deepEqual(Object.keys(kexp.geometryGate), ['closingCmd', 'residualSpecs']);
  assert.match(kexp.adjudicate, / --geometry tools\/titan\/results\/wave97-gate\/geometry-final\.json$/);
  for (const x of ['stage1Probe', 'probeRun']) assert.ok('geometry' in kexp[x].readOut, x);
  // plan-prose on that plan with its closingCmd taken out: required again (no notApplicable waives it), exit 2
  fs.copyFileSync(path.join(s.plan, 'cells-synth-final.json'), path.join(k.out, 'cells-synth-final.json'));
  const nocmd = path.join(k.out, 'no-closing.json');
  fs.writeFileSync(nocmd, JSON.stringify({ ...kexp, geometryGate: { residualSpecs: kexp.geometryGate.residualSpecs } }));
  const nc = py(interp, [PROSE, '--render', 'record', '--exp', nocmd]);
  assert.equal(nc.status, 2, nc.stdout + nc.stderr);
  assert.match(nc.stderr, /geometryGate\.closingCmd/);
  // residual specs alone are a geometry key (the gate reads them): no probe but residual specs is NOT a key-less plan
  const rs = synthSetup('residual-only');
  edit(path.join(rs.data, 'lanes.txt'), L1_PROBE, "  'geometryProbes': [],\n");
  const rr = py(interp, [CLI, ...rs.args]);
  assert.equal(rr.status, 0, rr.stderr);
  assert.doesNotMatch(rr.stdout, /NOT APPLICABLE/);
  const rexp = JSON.parse(fs.readFileSync(path.join(rs.out, 'expectations.json'), 'utf8'));
  assert.deepEqual(Object.keys(rexp.geometryGate), ['closingCmd', 'residualSpecs']);
  assert.match(rexp.adjudicate, / --geometry /);
  // (3) refusals (exit 2, nothing written): the flag written by hand on a plan with keys; a hand-written adjudicate
  // that still passes --geometry on a key-less plan
  const cases = [
    ['notApplicable on a plan with keys', [['expectations.txt', "  'geometryGate': {'closingCmd'", "  'geometryGate': {'notApplicable': 'none', 'closingCmd'"]],
      /the data module sets geometryGate\.notApplicable, but the plan declares 1 geometry probe\(s\) \/ 2 key\(s\) or residual specs/],
    ['a key-less plan whose adjudicate passes --geometry', [['lanes.txt', L1_PROBE, "  'geometryProbes': [],\n"], ['expectations.txt', RESIDUAL, '}'],
      ['expectations.txt', "'adjudicate': TOOL('adjudicate'),", "'adjudicate': 'node tools/titan/adjudicate.mjs x.json --geometry g.json',"]],
      /the plan declares no geometry key, but its adjudicate command passes --geometry: node tools\/titan\/adjudicate\.mjs x\.json --geometry g\.json/],
    // the waiver is the flag, never the mere absence of a closing command: a KEYED plan without one is still refused
    ['a plan with keys and no closingCmd', [['expectations.txt', "'geometryGate': {'closingCmd': TOOL('geometryClosing', run=CLOSE),\n                   'residualSpecs'", "'geometryGate': {'residualSpecs'"]],
      /lacks what the downstream tools read \(nothing written\): 1 key\(s\) missing: geometryGate\.closingCmd /],
  ];
  for (const [name, edits, re] of cases) {
    const c = synthSetup('nogeo-refuse');
    for (const [f, a, b] of edits) edit(path.join(c.data, f), a, b);
    const x = py(interp, [CLI, ...c.args]);
    assert.equal(x.status, 2, `${name}: ${x.stdout}${x.stderr}`);
    assert.match(x.stderr, re, name);
    assert.equal(x.stdout, '', name);
    assert.deepEqual(listFiles(c.out), [], name);
  }
});
