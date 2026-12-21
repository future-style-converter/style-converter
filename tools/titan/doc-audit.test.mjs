// tools/titan/doc-audit.test.mjs — pins for the shared document auditor
// (`cells` mode).
//
// What is pinned, and why each kind exists:
//   - unit (1-4): table validation, the precision rule at its boundary, cell
//     lookup, and the report text on a synthetic table.
//   - CLI (5-7): the realpath main guard, every argv / input refusal, and the
//     exit codes (0 OK, 1 a FAIL, 2 a run not on this machine — the report is
//     still printed in full).
//   - committed-record golden (8, CI): the wave-54 final rows of the wave-55
//     audit record, from a vendored slice of that run's manifests
//     (PROJECTION wave54-final-rows, see goldens.json).
//   - differential (9, CI): the frozen wave-55 auditor (mirror copy, ROWS in
//     its own source) vs the shared CLI with the vendored table, every run
//     present and then one absent: stdout byte-identical. This also proves
//     the vendored table equals the frozen ROWS: every row prints all six
//     fields.
//   - local-run golden (10): the same projection on the real run, and the
//     vendored slice re-derived from it.
//   - forward use (11).
//   - skeptic round (12-14): a wrong-shaped or missing manifest is refused,
//     a stdout that cannot be written is exit 2, and the tool starts without
//     pngjs (and refuses in one line when score-gate.mjs is missing).
// The test list is static: every test() below is registered at import time.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawn, spawnSync } from 'node:child_process';
import { EventEmitter } from 'node:events';
import { REPO_ROOT, TITAN_DIR, UsageError } from './gate-common.mjs';
import { localRunOrSkip } from './gate-testkit.mjs';
import { USAGE, checkRows, runIds, findCell, judge, auditCells, main, checkRun, guardStdout } from './doc-audit.mjs';

const CLI = path.join(TITAN_DIR, 'doc-audit.mjs');
const G = JSON.parse(fs.readFileSync(path.join(TITAN_DIR, 'fixtures', 'census', 'goldens.json'), 'utf8')).docAudit;
const TABLE = path.join(REPO_ROOT, G.table);
const ROWS = JSON.parse(fs.readFileSync(TABLE, 'utf8')).rows;
const SLICE = JSON.parse(fs.readFileSync(path.join(REPO_ROOT, G.slice), 'utf8'));
const tmpRoot = fs.realpathSync(fs.mkdtempSync(path.join(os.tmpdir(), 'doc-audit-')));
let tmpN = 0;
const tmp = (label) => { const d = path.join(tmpRoot, `${label}-${tmpN++}`); fs.mkdirSync(d, { recursive: true }); return d; };
after(() => fs.rmSync(tmpRoot, { recursive: true, force: true }));
const write = (file, text) => { fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, text); };
const NOENV = { ...process.env, TITAN_RUNS_ROOT: '', TITAN_TREE_ROOT: '' };
const run = (args, cwd, env = NOENV) => spawnSync(process.execPath, [CLI, ...args], { cwd, env, encoding: 'utf8' });
// The CLI as a COPY in a scratch tree with no tools/titan/runs of its own:
// a test that needs a run to be ABSENT cannot be turned by a run of that
// name in the real tree's runs (the campaign tree has some).
function cliCopy() {
  const m = tmp('clicopy');
  for (const f of ['doc-audit.mjs', 'gate-common.mjs', 'score-gate.mjs']) write(path.join(m, 'tools', 'titan', f), fs.readFileSync(path.join(TITAN_DIR, f)));
  return path.join(m, 'tools', 'titan', 'doc-audit.mjs');
}
const gitBlob = (buf) => crypto.createHash('sha1').update(Buffer.concat([Buffer.from(`blob ${buf.length}\0`), buf])).digest('hex');
const sha256 = (buf) => crypto.createHash('sha256').update(buf).digest('hex');

// A run dir from { sec: { test: { 'web-ref': {ssim, wptPass, ...}, ... } } }.
function writeRun(runsRoot, id, sections) {
  fs.mkdirSync(path.join(runsRoot, id, 'sections'), { recursive: true });
  for (const [sec, tests] of Object.entries(sections)) {
    const results = Object.fromEntries(Object.entries(tests).map(([t, diffs]) => [t, { browserRef: { diffs } }]));
    write(path.join(runsRoot, id, 'sections', sec, 'manifest.json'), JSON.stringify({ wpt: { results } }));
  }
}
// The sections of a synthetic run that scores every row of `rows` as the row
// expects, except rows whose index satisfies `perturb` (flipped verdict,
// shifted score, or scored where "unscored" was expected).
function sectionsFor(rows, perturb = () => false) {
  const out = {};
  rows.forEach((r, i) => {
    const [, , , test, plat, want] = r;
    const sec = test.split('/')[0], key = `css/${test}.html`;
    const diffs = ((out[sec] ??= {})[key] ??= {});
    const bad = perturb(i);
    if (want === 'unscored') { if (bad) diffs[`${plat}-ref`] = { ssim: 0.5, wptPass: false }; return; }
    const [v, s] = want.split(' ');
    diffs[`${plat}-ref`] = { ssim: bad && i % 2 ? +s + 0.01 : +s, wptPass: bad && !(i % 2) ? v !== 'P' : v === 'P' };
  });
  return out;
}

// ---------------------------------------------------------------- unit

test('checkRows: accepts the vendored table; names the first malformed row', () => {
  assert.equal(checkRows({ rows: ROWS }).length, 187);
  const ok = ['b', 1, 'r', 'css-a/t', 'web', 'P 0.9'];
  const bad = [
    [null, /a JSON object with a "rows" array/], [{ rows: 'x' }, /"rows" array/],
    [{ rows: [ok, ok.slice(0, 5)] }, /rows\[1\]: not a 6-element array/],
    [{ rows: [['', 1, 'r', 't', 'web', 'P 1']] }, /brief is not/],
    [{ rows: [['b', 1.5, 'r', 't', 'web', 'P 1']] }, /line is not a whole number/],
    [{ rows: [['b', -1, 'r', 't', 'web', 'P 1']] }, /line is not a whole number/],
    [{ rows: [['b', 1, '', 't', 'web', 'P 1']] }, /run is not/],
    [{ rows: [['b', 1, 'r', 7, 'web', 'P 1']] }, /test is not/],
    [{ rows: [['b', 1, 'r', 't', 'mac', 'P 1']] }, /platform is not one of web, ios, android/],
    [{ rows: [['b', 1, 'r', 't', 'web', 'p 1']] }, /expected is not/],
    [{ rows: [['b', 1, 'r', 't', 'web', 'P .9']] }, /expected is not/],
    [{ rows: [['b', 1, 'r', 't', 'web', 'unscored ']] }, /expected is not/],
  ];
  for (const [doc, re] of bad) assert.throws(() => checkRows(doc), (e) => e instanceof UsageError && re.test(e.message), JSON.stringify(doc));
  assert.deepEqual(runIds([['b', 1, 'y', 't', 'web', 'P 1'], ['b', 1, 'x', 't', 'web', 'P 1'], ['b', 2, 'y', 't', 'ios', 'P 1']]), ['y', 'x']);
});

test('judge: half a unit in the last written decimal (+1e-12), verdict letter, unscored', () => {
  assert.equal(judge({ ssim: 0.96115, pass: true }, 'P 0.9611'), true, 'exactly half a unit');
  assert.equal(judge({ ssim: 0.961151, pass: true }, 'P 0.9611'), false, 'just past half a unit');
  assert.equal(judge({ ssim: 0.96105, pass: true }, 'P 0.9611'), true);
  assert.equal(judge({ ssim: 0.5, pass: true }, 'P 1'), true, '"P 1" is written to 0 decimals');
  assert.equal(judge({ ssim: 0.4999, pass: true }, 'P 1'), false);
  assert.equal(judge({ ssim: 0.9611, pass: false }, 'P 0.9611'), false, 'verdict letter must match');
  assert.equal(judge({ ssim: 0.9611, pass: false }, 'f 0.9611'), true);
  assert.equal(judge(null, 'P 0.9611'), false, 'an unscored cell fails a scored expectation');
  assert.equal(judge(null, 'unscored'), true);
  assert.equal(judge({ ssim: 1, pass: true }, 'unscored'), false);
});

test('findCell: undefined for an absent run, null when no section scores it, the first section that does otherwise', () => {
  assert.equal(findCell(null, 'css-a/t', 'web'), undefined);
  const lr = { sections: { 'css-a': { cells: new Map([['css/css-a/t.html|web', { ssim: 0.7, pass: true }]]) }, 'css-b': { cells: new Map([['css/css-a/t.html|web', { ssim: 0.1, pass: false }]]) } } };
  assert.deepEqual(findCell(lr, 'css-a/t', 'web'), { ssim: 0.7, pass: true });
  assert.equal(findCell(lr, 'css-a/t', 'ios'), null);
  assert.equal(findCell(lr, 'css-a/u', 'web'), null);
});

test('auditCells: report text pinned (OK, FAIL, unscored, RUN-MISSING, summary counts and run order)', () => {
  const lr = { sections: { s: { cells: new Map([['css/s/a.html|web', { ssim: 0.9611, pass: true }], ['css/s/b.html|ios', { ssim: 0.5, pass: false }]]) } } };
  const rows = [['br', 3, 'r1', 's/a', 'web', 'P 0.9611'], ['br', 4, 'r1', 's/b', 'ios', 'P 0.5'], ['br', 5, 'r1', 's/c', 'android', 'unscored'], ['br', 6, 'gone', 's/a', 'web', 'P 1'], ['br', 7, 'r1', 's/a', 'web', 'unscored']];
  const res = auditCells(rows, new Map([['r1', lr], ['gone', null]]));
  assert.equal(res.text, [
    'OK   br:3 r1 s/a web: brief "P 0.9611" · run "P 0.9611"',
    'FAIL br:4 r1 s/b ios: brief "P 0.5" · run "f 0.5"',
    'OK   br:5 r1 s/c android: brief "unscored" · run "unscored"',
    'RUN-MISSING br:6 gone',
    'FAIL br:7 r1 s/a web: brief "unscored" · run "P 0.9611"',
    '', 'cells 5 · OK 2 · FAIL 3 (runs: r1, gone)', ''].join('\n'));
  assert.deepEqual([res.ok, res.bad, res.missing], [2, 3, ['gone']]);
  assert.equal(auditCells([], new Map()).text, '\n\ncells 0 · OK 0 · FAIL 0 (runs: )\n', 'an empty table prints like the frozen copy');
});

// ---------------------------------------------------------------- CLI

test('CLI through a symlink with no arguments: exit 2 and the usage line (realpath main guard)', () => {
  const link = path.join(tmp('link'), 'da.mjs');
  fs.symlinkSync(CLI, link);
  const r = spawnSync(process.execPath, [link], { encoding: 'utf8', env: NOENV });
  assert.equal(r.status, 2);
  assert.ok(r.stderr.startsWith(USAGE), r.stderr);
  assert.equal(r.stdout, '');
});

test('refusals: modes, plan flags, unknown / doubled / empty / valueless flags, missing or unreadable or malformed table', () => {
  const d = tmp('refuse');
  write(path.join(d, 'bad.json'), '{nope');
  write(path.join(d, 'shape.json'), JSON.stringify({ rows: [['b', 1, 'r', 't', 'web', 'X']] }));
  const cases = [
    [[], /expected one mode, got 0/], [['cells', 'x', '--cells', TABLE], /got 2/],
    [['pointers', '--cells', TABLE], /mode pointers is not built/], [['anchors'], /mode anchors is not built/],
    [['grep', '--cells', TABLE], /unknown mode "grep"/],
    [['cells', '--cells', TABLE, '--wave', '97'], /--wave: doc-audit reads no plan/],
    [['cells', '--cells', TABLE, '--exp', 'e.json'], /--exp: doc-audit reads no plan/],
    [['cells', '--cells', TABLE, '--json', 'o'], /unknown flag --json/],
    [['cells', '--cells', TABLE, '--cells', TABLE], /--cells given twice/],
    [['cells', '--cells', ''], /--cells given an empty value/],
    [['cells', '--cells'], /--cells given without a value/],
    [['cells'], /cells needs --cells/],
    [['cells', '--cells', 'missing.json'], /cannot read cells table missing\.json/],
    [['cells', '--cells', 'bad.json'], /cannot read cells table bad\.json/],
    [['cells', '--cells', 'shape.json'], /rows\[0\]: expected is not/],
  ];
  for (const [args, re] of cases) {
    const r = run(args, d);
    assert.equal(r.status, 2, `${args.join(' ')}: ${r.stderr}`);
    assert.match(r.stderr, re, args.join(' '));
    assert.equal(r.stdout, '', args.join(' '));
  }
});

test('exit codes: 0 all OK, 1 on a FAIL, 2 when a run is absent (full report on stdout, one stderr line)', () => {
  const d = tmp('exit');
  const cli = cliCopy();
  const run = (args, cwd, env = NOENV) => spawnSync(process.execPath, [cli, ...args], { cwd, env, encoding: 'utf8' });
  const rows = [['br', 1, 'one', 'css-a/t', 'web', 'P 0.9'], ['br', 2, 'two', 'css-a/t', 'ios', 'f 0.4']];
  write(path.join(d, 't.json'), JSON.stringify({ rows }));
  const runs = path.join(d, 'runs');
  writeRun(runs, 'one', sectionsFor(rows.slice(0, 1)));
  writeRun(runs, 'two', sectionsFor(rows.slice(1)));
  let r = run(['cells', '--cells', 't.json', '--runs-root', 'runs'], d);
  assert.equal(r.status, 0, r.stderr); assert.match(r.stdout, /OK 2 · FAIL 0/); assert.equal(r.stderr, '');
  writeRun(runs, 'two', sectionsFor(rows.slice(1), () => true));
  r = run(['cells', '--cells', 't.json'], d, { ...NOENV, TITAN_RUNS_ROOT: runs });
  assert.equal(r.status, 1, r.stderr); assert.match(r.stdout, /^FAIL br:2 two/m);
  fs.rmSync(path.join(runs, 'two'), { recursive: true });
  r = run(['cells', '--cells', 't.json', '--runs-root', runs], d);
  assert.equal(r.status, 2); assert.match(r.stdout, /^RUN-MISSING br:2 two\n\ncells 2 · OK 1 · FAIL 1 \(runs: one, two\)\n$/m);
  assert.equal(r.stderr, 'doc-audit: 1 run(s) not on this machine, their rows were not judged: two\n');
});

// ---------------------------------------------------------------- committed-record golden (CI)

const project = (text, id) => text.split('\n').filter((l) => l.split(/ +/)[2] === id).join('\n');

test('committed-record golden (PROJECTION wave54-final-rows): vendored slice → the record\'s rows for that run, byte for byte', () => {
  const rec = fs.readFileSync(path.join(REPO_ROOT, G.record.path));
  assert.equal(sha256(rec), G.record.sha256, `${G.record.path} changed`);
  const runs = path.join(tmp('slice'), 'runs');
  writeRun(runs, SLICE.run, SLICE.sections);
  const out = [];
  // ownRoot: this tree's runs replaced by a scratch dir, so "absent" holds in
  // a tree whose own tools/titan/runs holds one of those runs.
  const code = main(['cells', '--cells', TABLE, '--runs-root', runs], { env: {}, ownRoot: tmp('own'), out: { write: (s) => out.push(s) } });
  assert.equal(code, 2, 'the other three runs are absent');
  const want = project(rec.toString('utf8'), SLICE.run);
  assert.equal(want.split('\n').length, G.record.projectedRows);
  assert.equal(project(out.join(''), SLICE.run), want);
});

// ---------------------------------------------------------------- differential (CI)

test('differential: frozen wave-55 cells auditor (mirror copy) vs shared CLI + vendored table — stdout bytes, all runs and one absent', () => {
  const fz = G.frozen;
  const m = tmp('mirror');
  const buf = fs.readFileSync(path.join(REPO_ROOT, fz.path));   // tracked: a missing copy FAILS
  assert.equal(gitBlob(buf), fz.gitBlob, `${fz.path} is not the recorded blob`);
  write(path.join(m, fz.path), buf);
  for (const p of fz.copiedBeside) write(path.join(m, p), fs.readFileSync(path.join(REPO_ROOT, p)));
  // The shared tool runs as a copy in the same mirror, so "this tree's
  // tools/titan/runs" is the mirror's for both: a run present in the real
  // tree's runs cannot leak into the "one run absent" half.
  for (const f of ['doc-audit.mjs', 'gate-common.mjs']) write(path.join(m, 'tools', 'titan', f), fs.readFileSync(path.join(TITAN_DIR, f)));
  const shared = path.join(m, 'tools', 'titan', 'doc-audit.mjs');
  const runs = path.join(m, 'tools', 'titan', 'runs');
  // The slice's run is real data; every other run the table names is
  // synthesised from its rows, with every fifth row made to FAIL.
  for (const id of runIds(ROWS)) {
    if (id === SLICE.run) writeRun(runs, id, SLICE.sections);
    else writeRun(runs, id, sectionsFor(ROWS.filter((r) => r[2] === id), (i) => i % 5 === 0));
  }
  const compare = (label, wantShared) => {
    const fr = spawnSync(process.execPath, [path.join(m, fz.path)], { cwd: tmp('fcwd'), encoding: 'utf8', env: NOENV });
    const sh = spawnSync(process.execPath, [shared, 'cells', '--cells', TABLE, '--runs-root', runs], { cwd: tmp('scwd'), encoding: 'utf8', env: NOENV });
    assert.equal(fr.status, 0, fr.stderr);
    assert.equal(sh.status, wantShared, `${label}: ${sh.stderr}`);
    assert.equal(sh.stdout, fr.stdout, `${label}: stdout`);
    return sh.stdout;
  };
  const all = compare('all runs', 1);
  assert.match(all, /^FAIL /m, 'the differential covers FAIL rows');
  assert.ok(!all.includes('RUN-MISSING'), 'every row printed all six fields');
  assert.equal(all.split('\n').filter((l) => l.startsWith('OK ') || l.startsWith('FAIL')).length, 187);
  fs.rmSync(path.join(runs, runIds(ROWS).find((id) => id !== SLICE.run)), { recursive: true });
  assert.match(compare('one run absent', 2), /^RUN-MISSING /m);
});

// ---------------------------------------------------------------- local-run golden

test('local-run golden: the projection on the real run, and the vendored slice re-derived from it', (t) => {
  const dir = localRunOrSkip(t, SLICE.run, { source: 'tools/titan/fixtures/census/goldens.json' }); if (!dir) return;
  const r = run(['cells', '--cells', TABLE, '--runs-root', path.dirname(dir)], tmp('lcwd'));
  assert.ok(r.status === 2 || r.status === 0 || r.status === 1, r.stderr);
  assert.equal(project(r.stdout, SLICE.run), project(fs.readFileSync(path.join(REPO_ROOT, G.record.path), 'utf8'), SLICE.run));
  // Re-derive the slice: the named tests' diffs, three fields each.
  const want = new Set(ROWS.filter((x) => x[2] === SLICE.run).map((x) => `css/${x[3]}.html`));
  const sections = {};
  for (const sec of fs.readdirSync(path.join(dir, 'sections')).sort()) {
    const mp = path.join(dir, 'sections', sec, 'manifest.json');
    if (!fs.existsSync(mp)) continue;
    for (const [test, res] of Object.entries(JSON.parse(fs.readFileSync(mp, 'utf8')).wpt?.results ?? {})) {
      if (!want.has(test)) continue;
      const keep = {};
      for (const k of ['web-ref', 'ios-ref', 'android-ref']) {
        const d = res.browserRef?.diffs?.[k];
        if (d) keep[k] = Object.fromEntries(['ssim', 'wptPass', 'scoreExcluded'].filter((f) => f in d).map((f) => [f, d[f]]));
      }
      (sections[sec] ??= {})[test] = keep;
    }
  }
  assert.deepEqual(sections, SLICE.sections);
});

// ---------------------------------------------------------------- forward use

test('forward use: a cells table for a wave that does not exist, with its own runs, end to end', () => {
  const d = tmp('wave97');
  const rows = [['lane-a', 10, 'synth-open', 'css-new/one', 'web', 'f 0.42'], ['lane-a', 11, 'synth-final', 'css-new/one', 'web', 'P 0.99'], ['lane-b', 3, 'synth-final', 'css-new/sub/two', 'android', 'unscored']];
  write(path.join(d, 'wave97.brief-cells.json'), JSON.stringify({ rows }));
  writeRun(path.join(d, 'runs'), 'synth-open', sectionsFor(rows.slice(0, 1)));
  writeRun(path.join(d, 'runs'), 'synth-final', sectionsFor(rows.slice(1)));
  const r = run(['cells', '--cells', 'wave97.brief-cells.json', '--runs-root', 'runs'], d);
  assert.equal(r.status, 0, r.stderr);
  assert.match(r.stdout, /^OK {3}lane-b:3 synth-final css-new\/sub\/two android: brief "unscored" · run "unscored"$/m);
  assert.match(r.stdout, /\ncells 3 · OK 3 · FAIL 0 \(runs: synth-open, synth-final\)\n$/);
});

// ---------------------------------------------------------------- skeptic round

test('a wrong-shaped or missing manifest is refused (exit 2, one line), never read as "unscored"', () => {
  const d = tmp('shape');
  const runs = path.join(d, 'runs');
  const mf = path.join(runs, 'r', 'sections', 'css-a', 'manifest.json');
  write(path.join(d, 't.json'), JSON.stringify({ rows: [['b', 1, 'r', 'css-a/t', 'web', 'unscored']] }));
  const good = JSON.stringify({ wpt: { results: { 'css/css-a/t.html': { browserRef: { diffs: { 'web-ref': { ssim: 1, wptPass: true } } } } } } });
  const res = (r) => JSON.stringify({ wpt: { results: { 'css/css-a/t.html': r } } });
  write(mf, good);
  let r = run(['cells', '--cells', 't.json', '--runs-root', 'runs'], d);
  assert.equal(r.status, 1, r.stderr); assert.match(r.stdout, /^FAIL b:1 r css-a\/t web: brief "unscored" · run "P 1"$/m);
  const shapes = [
    ['[]', /not a manifest/], ['7', /not a manifest/], ['"s"', /not a manifest/], ['{}', /not a manifest/], ['null', /not a manifest/],
    ['{"wpt":null}', /not a manifest/], ['{"wpt":{"results":[]}}', /not a manifest/], ['{nope', /unreadable \(/],
    [res(null), /t\.html: a result that is not an object/], [res('x'), /a result that is not an object/], [res({ browserRef: 7 }), /a browserRef that is not an object/],
    [res({ browserRef: { diffs: [] } }), /a browserRef\.diffs that is not an object/], [res({ browserRef: { diffs: { 'web-ref': true } } }), /a platform diff that is not an object/],
    [null, /css-a\/manifest\.json: missing/],
  ];
  for (const [text, re] of shapes) {
    if (text === null) fs.rmSync(mf); else write(mf, text);
    r = run(['cells', '--cells', 't.json', '--runs-root', 'runs'], d);
    assert.equal(r.status, 2, `${text}: ${r.stderr}`); assert.equal(r.stdout, '', String(text));
    const lines = r.stderr.trim().split('\n');
    assert.equal(lines.length, 2, r.stderr); assert.equal(lines[0], USAGE); assert.match(lines[1], /^ {2}REFUSED — .*manifest\.json/); assert.match(lines[1], re, String(text));
  }
  // Shapes loadRun reads as "no cell" (null or absent at each level; the
  // injector writes `diffs: null`) are judged: the row expects "unscored".
  for (const r0 of [{}, { browserRef: null }, { browserRef: { available: false, path: null, diffs: null } }, { browserRef: { diffs: { 'web-ref': null } } }]) {
    write(mf, res(r0));
    r = run(['cells', '--cells', 't.json', '--runs-root', 'runs'], d);
    assert.equal(r.status, 0, `${JSON.stringify(r0)}: ${r.stderr}`); assert.match(r.stdout, /^OK {3}b:1 r css-a\/t web: brief "unscored" · run "unscored"$/m);
  }
  // checkRun itself: an empty sections/ is refused, a stray file skipped; a
  // valid run with an unscored result and an extra non-platform diff passes;
  // refPath needs browserRef.path only on a scored result.
  fs.rmSync(path.join(runs, 'r', 'sections'), { recursive: true }); fs.mkdirSync(path.join(runs, 'r', 'sections'));
  assert.throws(() => checkRun(path.join(runs, 'r')), (e) => e instanceof UsageError && /no section to read/.test(e.message));
  write(path.join(runs, 'r', 'sections', 'stray'), 'x');
  assert.throws(() => checkRun(path.join(runs, 'r')), (e) => e instanceof UsageError && /no section to read/.test(e.message), 'a stray file is not a section');
  write(mf, good);
  assert.deepEqual(checkRun(path.join(runs, 'r')), [], 'the stray file is skipped, as loadRun skips it');
  fs.rmSync(path.join(runs, 'r', 'sections', 'stray'));
  write(mf, res({ browserRef: { diffs: { 'web-ref': { ssim: null }, 'other': 3 } } }));
  checkRun(path.join(runs, 'r'), { refPath: true });
  write(mf, res({ browserRef: { diffs: { 'web-ref': { ssim: 0.5 } } } }));
  checkRun(path.join(runs, 'r'));
  assert.throws(() => checkRun(path.join(runs, 'r'), { refPath: true }), /scored but no browserRef\.path/);
  // It returns every browserRef.path it saw (red-square keeps --json off them).
  write(mf, JSON.stringify({ wpt: { results: { 'css/css-a/t.html': { browserRef: { path: 'p/t.png', diffs: { 'web-ref': { ssim: 0.5 } } } }, 'css/css-a/u.html': { browserRef: { path: null, diffs: null } } } } }));
  assert.deepEqual(checkRun(path.join(runs, 'r'), { refPath: true }), ['p/t.png']);
  write(path.join(runs, 'r', 'sections', 'css-b', 'manifest.json'), '[]');
  checkRun(path.join(runs, 'r'), { sections: ['css-a'] });
  assert.throws(() => checkRun(path.join(runs, 'r')), /css-b\/manifest\.json: not a manifest/);
});

test('a stdout that cannot be written (reader gone, read-only fd) is exit 2, never 1 and never a stack', async () => {
  // The guard itself: one line however many errors, onBroken every time.
  const em = new EventEmitter(); const logged = []; let broken = 0;
  guardStdout(em, 'tool', () => { broken++; }, (l) => logged.push(l));
  em.emit('error', Object.assign(new Error('x'), { code: 'EPIPE' })); em.emit('error', new Error('again'));
  assert.deepEqual(logged, ['REFUSED — tool: could not write stdout: EPIPE (exit 2)']); assert.equal(broken, 2);
  // The CLI, on a table whose rows are all OK (exit 0 when stdout is open).
  const d = tmp('pipe');
  const rows = [['br', 1, 'one', 'css-a/t', 'web', 'P 0.9']];
  write(path.join(d, 't.json'), JSON.stringify({ rows }));
  writeRun(path.join(d, 'runs'), 'one', sectionsFor(rows));
  const args = ['cells', '--cells', 't.json', '--runs-root', 'runs'];
  assert.equal(run(args, d).status, 0);
  const r = await new Promise((resolve) => {
    const c = spawn(process.execPath, [CLI, ...args], { cwd: d, env: NOENV, stdio: ['ignore', 'pipe', 'pipe'] });
    c.stdout.destroy();
    let stderr = ''; c.stderr.on('data', (x) => { stderr += x; });
    c.on('close', (status) => resolve({ status, stderr }));
  });
  assert.equal(r.status, 2, r.stderr); assert.equal(r.stderr, 'REFUSED — doc-audit: could not write stdout: EPIPE (exit 2)\n');
  const fd = fs.openSync(path.join(d, 't.json'), 'r');
  const s = spawnSync(process.execPath, [CLI, ...args], { cwd: d, env: NOENV, stdio: ['ignore', fd, 'pipe'], encoding: 'utf8' });
  fs.closeSync(fd);
  assert.equal(s.status, 2, s.stderr); assert.equal(s.stderr.trim().split('\n').length, 1, s.stderr); assert.match(s.stderr, /^REFUSED — .*EBADF/);
});

test('starts without pngjs (a tree without npm ci); a missing score-gate.mjs is exit 2 with one line, not a stack', () => {
  // Copies with no node_modules anywhere above them; no picture module copied.
  const m = tmp('nomods');
  for (const f of ['doc-audit.mjs', 'gate-common.mjs', 'score-gate.mjs']) write(path.join(m, 'tools', 'titan', f), fs.readFileSync(path.join(TITAN_DIR, f)));
  const cli = path.join(m, 'tools', 'titan', 'doc-audit.mjs');
  const d = tmp('nomods-run');
  const rows = [['br', 1, 'one', 'css-a/t', 'web', 'P 0.9']];
  write(path.join(d, 't.json'), JSON.stringify({ rows }));
  writeRun(path.join(d, 'runs'), 'one', sectionsFor(rows));
  const go = (args) => spawnSync(process.execPath, [cli, ...args], { cwd: d, env: NOENV, encoding: 'utf8' });
  let r = go([]);
  assert.equal(r.status, 2); assert.ok(r.stderr.startsWith(USAGE), r.stderr);
  r = go(['cells', '--cells', 't.json', '--runs-root', 'runs']);
  assert.equal(r.status, 0, r.stderr); assert.match(r.stdout, /^OK {3}br:1 one css-a\/t web/);
  fs.rmSync(path.join(m, 'tools', 'titan', 'score-gate.mjs'));
  r = go(['cells', '--cells', 't.json', '--runs-root', 'runs']);
  assert.equal(r.status, 2, r.stderr); assert.equal(r.stdout, '');
  assert.equal(r.stderr.trim().split('\n').length, 1, r.stderr); assert.match(r.stderr, /^REFUSED — could not finish: .*score-gate\.mjs/);
});
