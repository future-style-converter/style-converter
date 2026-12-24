// tools/titan/lanekit.test.mjs — tests of the lane kit (tools/titan/lanekit.mjs + the Python package tools/titan/lanekit/).
//
// What is proven here, and why each kind exists:
//   - unit: every reader of lanekit.mjs and its CLI on synthetic run dirs built in os.tmpdir() (CI);
//   - python: every unittest case of the package, listed as a literal (the "# tests" count must not depend on the
//     machine), plus a check of that list against unittest discovery (CI: the package is stdlib only);
//   - parity: the Python cells() port against score-gate's loadRun (through `lanekit.mjs cells --json`) (CI);
//   - DIFFERENTIAL: each frozen wave-55 census (tracked; run only from a scratch mirror) and its port on lanekit,
//     on one synthetic run that reaches every section of the three censuses — byte-equal stdout (+ --json) (CI);
//   - local golden: each port reproduces its committed record byte for byte on the run listed in
//     fixtures/lanekit/goldens.json (needs a gate run: skips on CI, FAILS when other runs exist but not this one);
//   - forward use: no wave literal on a code line, and a synthetic plan for a wave that does not exist (--exp)
//     drives a ported census end to end.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawn, spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import * as lk from './lanekit.mjs';
import { pythonOrSkip, localRunOrSkip } from './gate-testkit.mjs';

const TITAN = path.dirname(fileURLToPath(import.meta.url));
const REPO = path.resolve(TITAN, '..', '..');
const CLI = path.join(TITAN, 'lanekit.mjs');
const FIX = path.join(TITAN, 'fixtures', 'lanekit');
const FROZEN = path.join(TITAN, 'results', 'wave55-plan');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const tmpRoot = fs.mkdtempSync(path.join(os.tmpdir(), 'lanekit-test-'));
// Every synthetic run, mirror and port copy lives under tmpRoot; it is removed when the process exits (about 2 MB a
// run otherwise piles up in $TMPDIR). A test that chmods a directory restores it in a finally, so rmSync can walk it.
process.once('exit', () => { try { fs.rmSync(tmpRoot, { recursive: true, force: true }); } catch { /* best effort */ } });
export const TMP_ROOT = tmpRoot;
let seq = 0;
const freshDir = (tag) => { const d = path.join(tmpRoot, `${tag}-${seq++}`); fs.mkdirSync(d, { recursive: true }); return d; };
const PYENV = { ...process.env, PYTHONDONTWRITEBYTECODE: '1' };

// ── a synthetic run that reaches every section of the three censuses ─────────────────────────────────────────────
const P = (type, data) => ({ type, data });
const pct = (value) => ({ type: 'percentage', value });
const DOCS = { 'sec-a': {} };
DOCS['sec-a']['wpt__sec-a__t1'] = [
  { id: 'd__R', properties: [P('Display', 'FLEX'), P('Width', { px: 300 }), P('Height', { px: 200 }), P('PaddingLeft', { px: 10 }), P('BorderLeftWidth', { px: 2 }), P('BorderLeftStyle', 'SOLID')] },
  { id: 'd__A1', slot: { parent: 'd__R' }, properties: [P('Position', 'ABSOLUTE'), P('Width', pct(50)), P('PaddingLeft', { px: 3 })] },
  { id: 'd__A2', slot: { parent: 'd__R' }, properties: [P('PaddingTop', pct(10))] },
  { id: 'd__A3', slot: { parent: 'd__R' }, text: 'abc', properties: [P('WritingMode', 'VERTICAL_RL')] },
  { id: 'd__A4', slot: { parent: 'd__R' }, properties: [P('MarginLeft', { original: { v: 10, u: 'PERCENT' } })] },
  { id: 'd__B1', slot: { parent: 'd__R' }, properties: [P('Width', pct(50)), P('PaddingLeft', { px: 4 })] },
  { id: 'd__B2', slot: { parent: 'd__R' }, properties: [P('Height', pct(20)), P('PaddingTop', { px: 4 }), P('MinHeight', { px: 5 })] },
  { id: 'd__B3', slot: { parent: 'd__R' }, properties: [P('BoxSizing', 'BORDER_BOX'), P('Width', pct(30))] },
  { id: 'd__B4', slot: { parent: 'd__R' }, properties: [P('Width', pct(30))] },
  { id: 'd__B5', slot: { parent: 'd__A1' }, properties: [P('Position', 'ABSOLUTE'), P('Height', pct(30)), P('PaddingTop', { px: 2 })] },
  // a percentage-width root: its child's block reads the census's root canvas width (so that constant is pinned).
  { id: 'd__R2', properties: [P('Width', pct(50)), P('PaddingLeft', { px: 2 })] },
  { id: 'd__R2K', slot: { parent: 'd__R2' }, properties: [P('Position', 'ABSOLUTE'), P('Width', pct(10))] },
];
DOCS['sec-a']['wpt__sec-a__t2'] = [
  { id: 'p__P', properties: [P('Position', 'absolute'), P('Width', { px: 100 }), P('Height', { px: 50 }), P('Direction', 'rtl'), P('Display', { keyword: 'BLOCK' })] },
  { id: 'p__K1', slot: { parent: 'p__P' }, text: 'first', properties: [P('Position', 'absolute'), P('Top', { px: 0 }), P('Height', { px: 20 }), P('Width', { px: 150 })] },
  { id: 'p__K2', slot: { parent: 'p__P' }, properties: [P('Position', 'absolute'), P('Height', { px: 10 }), P('Left', 'auto')] },
  { id: 'p__K3', slot: { parent: 'p__P' }, properties: [] },
  { id: 'p__Q', properties: [P('Position', 'fixed'), P('Transform', { type: 'functions', list: [{}] })] },
  { id: 'p__QK', slot: { parent: 'p__Q' }, properties: [P('Position', 'absolute'), P('Top', { px: 1 })] },
];
DOCS['sec-a']['wpt__sec-a__t3'] = [
  { id: 's__S', properties: [P('Position', 'sticky'), P('Height', { original: { v: 2, u: 'EM' } })] },
  { id: 's__K1', slot: { parent: 's__S' }, properties: [P('Position', 'absolute'), P('Top', { px: 5 }), P('Height', { px: 10 })] },
  { id: 's__K2', slot: { parent: 's__S' }, properties: [P('Position', 'absolute'), P('Left', { px: 3 }), P('Width', '40')] },
];
DOCS['sec-b'] = {
  'wpt__sec-b__t4': [
    { id: 'l__OL', meta: { sourceTag: 'OL' }, properties: [P('Direction', 'RTL'), P('ListStyleType', 'cjk-decimal')] },
    { id: 'l__LI-1', slot: { parent: 'l__OL' }, meta: { sourceTag: 'li', markerText: '一、' }, properties: [P('ListStylePosition', 'INSIDE')] },
    { id: 'l__LI-2', slot: { parent: 'l__OL' }, meta: { sourceTag: 'li' }, properties: [] },
    { id: 'l__UL', meta: { sourceTag: 'ul' }, properties: [P('ListStyle', 'inside square')] },
    { id: 'l__LI-3', slot: { parent: 'l__UL' }, meta: { sourceTag: 'li', markerText: 'א.' }, properties: [] },
    { id: 'l__LI-4', slot: { parent: 'l__UL' }, meta: { sourceTag: 'li', markerText: '1. ' }, properties: [P('ListStyleType', 'decimal')] },
    { id: 'l__LI-5', slot: { parent: 'l__UL' }, meta: { sourceTag: 'li', markerText: 'x' }, properties: [P('ListStyleType', 'none')] },
    // two declarations of one type: the frozen csr census's prop() reads the FIRST (pinned by the csr differential).
    { id: 'l__SPAN', slot: { parent: 'l__LI-4' }, text: 'abc 12', properties: [P('FontVariantNumeric', ['TABULAR_NUMS']), P('FontVariantNumeric', ['SLASHED_ZERO'])] },
  ],
  'wpt__sec-b__t5': [
    { id: 'x__DIV', properties: [P('Direction', 'RTL')] },
    { id: 'x__LI', slot: { parent: 'x__DIV' }, meta: { sourceTag: 'li' }, properties: [] },
  ],
};
const MANIFESTS = {
  'sec-a': {
    'css/sec-a/t1.html': { 'web-ref': { ssim: 0.99, wptPass: true }, 'ios-ref': { ssim: 0.5, wptPass: false }, 'android-ref': { ssim: 0.7, scoreExcluded: true } },
    'css/sec-a/t2.html': { 'web-ref': { ssim: 1, wptPass: true }, 'android-ref': { ssim: '0.4' } },
    'css/sec-a/t3.html': { 'ios-ref': { ssim: 0.25, wptPass: 'true' } },
  },
  'sec-b': { 'css/sec-b/t4.html': { 'android-ref': { ssim: 0.875, wptPass: true }, 'web-ref': { ssim: 0.5, wptPass: false } } },
};

// Write the synthetic run under <runsRoot>/<name>, and the fixtures tree section C of the cbb census walks.
function writeRun(runsRoot, name = 'synth-open') {
  const rd = path.join(runsRoot, name);
  for (const [sec, docs] of Object.entries(DOCS)) {
    const d = path.join(rd, 'sections', sec, 'per-test-ir');
    fs.mkdirSync(d, { recursive: true });
    for (const [stem, comps] of Object.entries(docs)) fs.writeFileSync(path.join(d, `${stem}.json`), JSON.stringify({ components: comps }));
  }
  for (const [sec, res] of Object.entries(MANIFESTS)) {
    const results = Object.fromEntries(Object.entries(res).map(([k, diffs]) => [k, { browserRef: { diffs } }]));
    fs.writeFileSync(path.join(rd, 'sections', sec, 'manifest.json'), JSON.stringify({ wpt: { results } }));
  }
  return rd;
}
function writeFixturesTree(root) {
  const hit = { components: [{ properties: { 'box-sizing': 'content-box', width: '50%', 'padding-left': '4px' } }] };
  for (const [rel, body] of [['fixtures/a/x.json', JSON.stringify(hit)], ['fixtures/wpt/y.json', JSON.stringify(hit)], ['fixtures/a/bad.json', 'not json']]) {
    fs.mkdirSync(path.dirname(path.join(root, rel)), { recursive: true });
    fs.writeFileSync(path.join(root, rel), body);
  }
}
const planFor = (unit, android) => JSON.stringify({ probeDecisions: { reverted: [{ unit, carriersWithdrawn: { captures: { android } } }] } });

// Run a ported census: a .mjs port is copied to a temp dir (node refuses a .txt entry under "type": "module").
function runPort(name, args, { cwd = tmpRoot, env = {} } = {}) {
  const src = path.join(FIX, 'ported', name);
  if (name.endsWith('.py.txt')) {
    return { py: true, src, argv: [src, ...args], cwd, env: { ...PYENV, TITAN_DIR: TITAN, ...env } };
  }
  const copy = path.join(freshDir('port'), name.replace(/\.txt$/, ''));
  fs.copyFileSync(src, copy);
  return spawnSync(process.execPath, [copy, ...args], { cwd, encoding: 'utf8', env: { ...process.env, TITAN_LANEKIT: CLI, ...env } });
}
function runPy(t, name, args, opts = {}) {
  const exe = pythonOrSkip(t); if (!exe) return null;
  const r = runPort(name, args, opts);
  return spawnSync(exe, ['-B', ...r.argv], { cwd: r.cwd, encoding: 'utf8', env: r.env });
}
const cli = (args, opts = {}) => spawnSync(process.execPath, [CLI, ...args], { encoding: 'utf8', cwd: tmpRoot, ...opts });
// Spawn a command whose reader has already left: the parent closes its end of the stdout pipe before the child writes.
function closedPipe(cmd, args, opts = {}) {
  return new Promise((res) => {
    const child = spawn(cmd, args, { stdio: ['ignore', 'pipe', 'pipe'], ...opts });
    let err = '';
    child.stderr.on('data', (b) => { err += b; });
    child.stdout.destroy();
    child.on('close', (code) => res({ code, err }));
  });
}
// A .mjs port copied to a temp dir (node refuses a .txt entry under "type": "module"), for spawn() callers.
function portCopy(name) {
  const copy = path.join(freshDir('port'), name.replace(/\.txt$/, ''));
  fs.copyFileSync(path.join(FIX, 'ported', name), copy);
  return copy;
}
// git's blob id of a file (sha1 of "blob <len>\0<bytes>"), to pin which frozen copy a differential ran.
const blobSha = (f) => { const b = fs.readFileSync(f); return crypto.createHash('sha1').update(`blob ${b.length}\0`).update(b).digest('hex'); };

// ── unit: the readers ─────────────────────────────────────────────────────────────────────────────────────────
test('wire: first / last / has / prop read declarations in wire order; pxOf / pctOf take the first typed hit per type', () => {
  const props = [P('Width', { px: 1 }), P('Width', { px: 2 }), P('InlineSize', pct(40)), P('Height', 'auto')];
  assert.equal(lk.first(props, 'Width').data.px, 1);
  assert.equal(lk.last(props, 'Width').data.px, 2);
  assert.equal(lk.last(props, 'Color'), undefined);
  assert.equal(lk.has(props, 'Height'), true);
  assert.equal(lk.has(props, 'Color'), false);
  assert.equal(lk.prop({ properties: props }, 'Width').px, 2, 'prop is the LAST declaration (the value applied)');
  assert.equal(lk.prop({}, 'Width'), undefined);
  assert.equal(lk.pxOf(props, 'Height', 'Width'), 1, 'a non-px Height is skipped, then the first Width');
  assert.equal(lk.pxOf(props, 'InlineSize'), null);
  assert.equal(lk.pctOf(props, 'Width', 'InlineSize'), 40);
  assert.equal(lk.pctOf(props, 'Height'), null);
  assert.equal(lk.pctOf([P('Width', { value: 40 })], 'Width'), null, 'an untyped {value} is not the percentage wire');
});

test('wire: kw and dp accept every spelling the extractors accept, and nothing else', () => {
  assert.equal(lk.kw(null), null);
  assert.equal(lk.kw({ keyword: 'a', value: 'b' }), 'a');
  assert.equal(lk.kw({ value: 'b' }), 'b');
  assert.equal(lk.kw({}), null);
  assert.equal(lk.kw(3), '3');
  for (const [d, want] of [[5, 5], ['7', 7], [' ', null], ['x', null], [{ px: 2 }, 2], [{ original: { px: 3 } }, 3],
    [{ original: { original: { px: 4 } } }, 4], [{ original: { v: 2, u: 'em' } }, 32], [{ original: { v: 3, u: 'rem' } }, 48], [{ original: { v: 2, u: 'PERCENT' } }, null],
    [{ original: 5 }, null], [true, null], [null, null]]) assert.equal(lk.dp(d), want, JSON.stringify(d));
});

test('tree: roots and kids in document order, a missing parent makes a root, ancestors stop on a cycle', () => {
  const comps = [{ id: 'a' }, { id: 'b', slot: { parent: 'a' } }, { id: 'c', slot: { parent: 'zz' } }, { id: 'd', slot: { parent: 'a' } }];
  const { byId, kids, roots } = lk.tree(comps);
  assert.deepEqual(roots.map((c) => c.id), ['a', 'c']);
  assert.deepEqual(kids.get('a').map((c) => c.id), ['b', 'd']);
  assert.deepEqual([...lk.ancestors(comps[1], byId)].map((c) => c.id), ['b', 'a']);
  comps[0].slot = { parent: 'b' };
  assert.deepEqual([...lk.ancestors(comps[1], byId)].map((c) => c.id), ['b', 'a'], 'a cycle ends the walk');
  assert.deepEqual(lk.docComponents({ components: { x: { id: 'x' } } }).map((c) => c.id), ['x'], 'an object of components is accepted');
  assert.deepEqual(lk.docComponents({}), []);
  const dup = lk.tree([{ id: 'a', n: 1 }, { id: 'a', n: 2 }]);
  assert.equal(dup.byId.get('a').n, 2, 'the last component of a duplicated id is byId');
  // a wrong-shaped document is refused, never walked (a string's characters are not components).
  for (const doc of [7, 'x', null, [], { components: 'abc' }, { components: 3 }, { components: true }, { components: [1] }, { components: [null] }, { components: [[]] }]) {
    assert.throws(() => lk.docComponents(doc), TypeError, JSON.stringify(doc));
  }
});

test('names: stem <-> scorer key, with no pattern built from the section name', () => {
  assert.equal(lk.testOfStem('s', 'wpt__s__a__b-1'), 'a/b-1');
  assert.equal(lk.keyOfStem('s', 'wpt__s__a__b-1'), 'css/s/a/b-1.html');
  assert.equal(lk.stemOfKey('s', 'css/s/a/b-1.html'), 'wpt__s__a__b-1');
  assert.equal(lk.stemOfKey('s', 'css/s/x.XHT'), 'wpt__s__x');
  assert.equal(lk.stemOfKey('s', 'css/s/x.v2'), 'wpt__s__x.v2', 'an extension with a digit is kept');
  assert.equal(lk.stemOfKey('s', 'css/s/a.tentative.html'), 'wpt__s__a.tentative', 'only the LAST dot starts the extension');
  assert.equal(lk.stemOfKey('s', 'css/t/x.html'), 'wpt__s__t__x', 'another section stays in the path');
  assert.equal(lk.stemOfKey('a.b', 'css/aXb/x.html'), 'wpt__a.b__aXb__x', 'a section name is a literal prefix, not a pattern');
  assert.equal(lk.cellText({ ssim: 0.5, pass: true }), 'P 0.5');
  assert.equal(lk.cellText({ ssim: 1, pass: false }), 'f 1');
});

test('run readers: iterDocs walks sections and files sorted; loadCells keys the scorer\'s cells by stem', () => {
  const rd = writeRun(freshDir('readers'));
  fs.mkdirSync(path.join(rd, 'sections', 'sec-c'));                       // no per-test-ir: skipped
  fs.writeFileSync(path.join(rd, 'sections', 'sec-a', 'per-test-ir', 'notes.txt'), 'x');
  const docs = [...lk.iterDocs(rd)];
  assert.deepEqual(docs.map((d) => d.stem), ['wpt__sec-a__t1', 'wpt__sec-a__t2', 'wpt__sec-a__t3', 'wpt__sec-b__t4', 'wpt__sec-b__t5']);
  assert.equal(docs[0].key, 'css/sec-a/t1.html');
  assert.equal(docs[0].comps.length, 12);
  const { byStem } = lk.loadCells(rd);
  // excluded / string-ssim cells are not cells; wptPass "true" (a string) is not a pass.
  assert.deepEqual(byStem.get('wpt__sec-a__t1'), { web: { ssim: 0.99, pass: true }, ios: { ssim: 0.5, pass: false } });
  assert.deepEqual(byStem.get('wpt__sec-a__t2'), { web: { ssim: 1, pass: true } });
  assert.deepEqual(byStem.get('wpt__sec-a__t3'), { ios: { ssim: 0.25, pass: false } });
  assert.equal(byStem.has('wpt__sec-b__t5'), false);
});

test('run readers: when two keys of a section map to one stem, the first in manifest order is kept', () => {
  const rd = path.join(freshDir('dupkey'), 'synth-open');
  fs.mkdirSync(path.join(rd, 'sections', 's'), { recursive: true });
  const results = { 'css/s/a.html': { browserRef: { diffs: { 'web-ref': { ssim: 0.1, wptPass: false } } } }, 'css/s/a.htm': { browserRef: { diffs: { 'web-ref': { ssim: 0.9, wptPass: true } } } } };
  fs.writeFileSync(path.join(rd, 'sections', 's', 'manifest.json'), JSON.stringify({ wpt: { results } }));
  assert.deepEqual(lk.loadCells(rd).byStem.get('wpt__s__a'), { web: { ssim: 0.1, pass: false } });
});

// ── unit: the CLI ─────────────────────────────────────────────────────────────────────────────────────────────
test('cli: launched through a symlink in os.tmpdir() with no arguments it refuses with the usage line (exit 2)', () => {
  const link = path.join(freshDir('link'), 'lk.mjs');
  fs.symlinkSync(CLI, link);
  const r = spawnSync(process.execPath, [link], { encoding: 'utf8' });
  assert.equal(r.status, 2);
  assert.match(r.stderr, /usage: node tools\/titan\/lanekit\.mjs docs\|cells <run>/);
  assert.equal(r.stdout, '');
});

test('cli: docs and cells print the run as typed, and --json (a relative path) is echoed as typed', () => {
  const root = freshDir('cli');
  writeRun(root);
  const cwd = freshDir('cwd');
  const d = cli(['docs', 'synth-open', '--runs-root', root], { cwd });
  assert.equal(d.status, 0, d.stderr);
  assert.equal(d.stdout.split('\n')[0], 'lanekit docs over synth-open: 5 per-test IR documents');
  assert.match(d.stdout, /^sec-a wpt__sec-a__t1 css\/sec-a\/t1\.html components=12$/m);
  const byPath = cli(['docs', path.join(root, 'synth-open')], { cwd });
  assert.equal(byPath.status, 0, byPath.stderr);
  assert.equal(byPath.stdout.split('\n').slice(1).join('\n'), d.stdout.split('\n').slice(1).join('\n'), 'a run given as a path reads what its id reads');
  const c = cli(['cells', 'synth-open', '--runs-root', root, '--json', 'cells.json'], { cwd });
  assert.equal(c.status, 0, c.stderr);
  assert.deepEqual(c.stdout.trim().split('\n'), [
    'lanekit cells over synth-open: 6 scored cells in 4 documents',
    'wpt__sec-a__t1 web P 0.99', 'wpt__sec-a__t1 ios f 0.5', 'wpt__sec-a__t2 web P 1', 'wpt__sec-a__t3 ios f 0.25',
    'wpt__sec-b__t4 web f 0.5', 'wpt__sec-b__t4 android P 0.875', 'json → cells.json',
  ]);
  const j = JSON.parse(fs.readFileSync(path.join(cwd, 'cells.json'), 'utf8'));
  assert.equal(j.run, 'synth-open');
  assert.deepEqual(j.cells['wpt__sec-b__t4'], { android: { ssim: 0.875, pass: true }, web: { ssim: 0.5, pass: false } });
});

test('cli: a bad flag, a doubled or empty flag, --exp / --wave, a missing run or an unwritable --json is exit 2 with no output file', () => {
  const root = freshDir('refuse');
  const rd = writeRun(root);
  const cwd = freshDir('cwd');
  const side = freshDir('side');
  fs.symlinkSync(rd, path.join(side, 'run-link'));
  fs.linkSync(path.join(rd, 'sections', 'sec-a', 'manifest.json'), path.join(side, 'hard.json'));
  const upper = path.join(root, 'SYNTH-OPEN', 'sections', 'c.json');      // another letter case of the run dir
  const manifest = path.join(rd, 'sections', 'sec-a', 'manifest.json');
  const manifestBytes = fs.readFileSync(manifest);
  fs.symlinkSync(manifest, path.join(side, 'file-link.json'));                         // a link to a run's file
  fs.symlinkSync(path.join(rd, 'sections', 'sec-a', 'new.json'), path.join(side, 'dangling.json')); // creates into the run
  fs.symlinkSync(path.join(rd, 'sections', 'sec-a'), path.join(side, 'sub-link'));     // a link to a dir BELOW the run
  const ro = freshDir('ro');
  fs.chmodSync(ro, 0o555);
  const noSearch = freshDir('nosearch');                                               // writable, not searchable:
  fs.chmodSync(noSearch, 0o222);                                                       // lstat of a file in it is EACCES
  const other = writeRun(root, 'other-open');                                          // ANOTHER run under the root
  const otherManifest = path.join(other, 'sections', 'sec-a', 'manifest.json');
  const otherBytes = fs.readFileSync(otherManifest);
  fs.mkdirSync(path.join(root, '_notes'));                                             // a runs-root subfolder that is not a run
  const asRoot = typeof process.getuid === 'function' && process.getuid() === 0;      // root writes anywhere
  try {
  for (const [args, why] of [
    // an lstat error other than "no such file" is not swallowed: refused before the run is read (nothing printed).
    ...(asRoot ? [] : [[['docs', 'synth-open', '--runs-root', root, '--json', path.join(noSearch, 'c.json')], /could not finish: Error: EACCES/]]),
    [['docs', 'synth-open', '--runs-root', root, '--json', otherManifest], /is inside a run dir \(/],
    [['docs', 'synth-open', '--runs-root', root, '--json', path.join(other, 'new.json')], /is inside a run dir \(/],
    [['docs', 'synth-open', '--runs-root', root, '--json', path.join(root, 'x.json')], /is inside a runs root \(/],
    // a PARENT of the target's directory is the runs root (not the directory itself): the walk up must reach it.
    [['docs', 'synth-open', '--runs-root', root, '--json', path.join(root, '_notes', 'x.json')], /is inside a runs root \(/],
    [['docs', path.join(root, 'synth-open'), '--json', otherManifest], /is inside a run dir \(/],
    [['cells', 'synth-open', '--runs-root', root, '--json', path.join(side, 'file-link.json')], /is a symbolic link/],
    [['docs', 'synth-open', '--runs-root', root, '--json', path.join(side, 'dangling.json')], /is a symbolic link/],
    [['cells', 'synth-open', '--runs-root', root, '--json', path.join(side, 'sub-link', 'c.json')], /inside the run dir/],
    [['docs', 'synth-open', '--runs-root', root, '--json', path.join(rd, 'sections', 'c.json')], /inside the run dir/],
    ...(asRoot ? [] : [[['cells', 'synth-open', '--runs-root', root, '--json', path.join(ro, 'c.json')], /directory not writable/]]),
    [['cells', 'synth-open', '--runs-root', root, '--json', path.join(side, 'run-link', 'c.json')], /inside the run dir/],
    [['cells', 'synth-open', '--runs-root', root, '--json', upper], /inside the run dir|no such directory/],
    [['cells', 'synth-open', '--runs-root', root, '--json', path.join(side, 'hard.json')], /has other hard links/],
    [['cells', 'synth-open', '--runs-root', root, '--nope', 'x'], /unknown flag --nope/],
    [['cells', 'synth-open', '--runs-root', root, '--runs-root', root], /--runs-root given twice/],
    [['cells', 'synth-open', '--runs-root', ''], /--runs-root given an empty value/],
    [['cells', 'synth-open', '--runs-root'], /--runs-root given without a value/],
    [['cells', 'synth-open', '--runs-root', root, '--exp', 'x.json'], /--exp: lanekit reads no plan/],
    [['cells', 'synth-open', '--runs-root', root, '--wave', '97'], /--wave: lanekit reads no plan/],
    [['cells', 'absent-run', '--runs-root', root], /no run dir with sections\/ for "absent-run"/],
    [['tally', 'synth-open', '--runs-root', root], /want a sub-command/],
    [['cells', 'synth-open', 'extra', '--runs-root', root], /want a sub-command/],
    [['cells', 'synth-open', '--runs-root', root, '--json', path.join(cwd, 'no-such-dir', 'c.json')], /no such directory/],
    [['cells', 'synth-open', '--runs-root', root, '--json', cwd], /is a directory/],
    [['cells', 'synth-open', '--runs-root', root, '--json', path.join(rd, 'sections', 'c.json')], /inside the run dir/],
  ]) {
    const r = cli(args, { cwd });
    assert.equal(r.status, 2, `${args.join(' ')}\n${r.stderr}`);
    assert.match(r.stderr, why, args.join(' '));
    assert.equal(r.stdout, '', args.join(' '));
    assert.doesNotMatch(r.stderr, /\n\s+at /, 'no stack');
    assert.equal(r.stderr.trim().split('\n').length, r.stderr.startsWith('usage:') ? 2 : 1, 'one line');
  }
  } finally { fs.chmodSync(ro, 0o755); fs.chmodSync(noSearch, 0o755); }
  // Runs under NO known runs root (the run read is given as a path, no --runs-root, $TITAN_RUNS_ROOT unset): only
  // the physical walk of insideAnyRun sees that a directory LINK leads into another run, and only the env lookup
  // knows a root named by $TITAN_RUNS_ROOT alone (verify3.md S1: V12 / V13 / V14 survived every row above).
  const loneA = writeRun(freshDir('lone-a'), 'run-a');
  const loneB = writeRun(freshDir('lone-b'), 'run-b');
  const loneBReal = fs.realpathSync(loneB);
  const loneBSec = path.join(loneB, 'sections', 'sec-a');
  fs.mkdirSync(path.join(loneBSec, 'deeper'));                                         // an existing dir below the link
  const side2 = freshDir('side2');
  fs.symlinkSync(loneBSec, path.join(side2, 'dirlink'));                               // a dir link into the unrooted run
  const envRoot = freshDir('env-root');                                                // a root known only through the env
  fs.mkdirSync(path.join(envRoot, '_notes'));
  const noRootEnv = { ...process.env };
  delete noRootEnv.TITAN_RUNS_ROOT;
  const envRootEnv = { ...noRootEnv, TITAN_RUNS_ROOT: envRoot };
  // another letter case of the link: the same directory on a case-insensitive volume (the macOS default), absent
  // on a case-sensitive one (CI) — each volume gets its own exact expectation, never an either-or.
  const upperLink = path.join(side2, 'DIRLINK');
  const caseFolds = fs.existsSync(upperLink);
  const loneBBytes = fs.readFileSync(path.join(loneBSec, 'manifest.json'));
  for (const [target, env, want] of [
    [path.join(side2, 'dirlink', 'y.json'), noRootEnv, `is inside a run dir (${loneBReal})`],
    [path.join(side2, 'dirlink', 'deeper', 'y.json'), noRootEnv, `is inside a run dir (${loneBReal})`],
    [path.join(upperLink, 'y.json'), noRootEnv, caseFolds ? `is inside a run dir (${loneBReal})` : ': no such directory'],
    [path.join(envRoot, 'x.json'), envRootEnv, `is inside a runs root (`],
    [path.join(envRoot, '_notes', 'x.json'), envRootEnv, `is inside a runs root (`],
  ]) {
    const r = cli(['docs', loneA, '--json', target], { cwd, env });
    assert.equal(r.status, 2, `${target}\n${r.stderr}`);
    assert.ok(r.stderr.includes(want), `${target}: want "${want}"\n${r.stderr}`);
    assert.equal(r.stdout, '', target);
    assert.doesNotMatch(r.stderr, /\n\s+at /, 'no stack');
    // a refusal is runMain's usage line + one REFUSED line.
    assert.match(r.stderr, /^usage: /);
    assert.equal(r.stderr.trim().split('\n').length, 2, 'usage + one line');
  }
  // the control: the same run, the same env, a target outside every run and root is written (rc 0).
  for (const env of [noRootEnv, envRootEnv]) {
    const ok = path.join(freshDir('ok'), 'ok.json');
    const r = cli(['docs', loneA, '--json', ok], { cwd, env });
    assert.equal(r.status, 0, r.stderr);
    assert.ok(fs.existsSync(ok), 'a target outside every run is written');
  }
  assert.ok(fs.readFileSync(path.join(loneBSec, 'manifest.json')).equals(loneBBytes), 'the unrooted run\'s manifest is untouched');
  assert.deepEqual(fs.readdirSync(loneBSec).sort(), ['deeper', 'manifest.json', 'per-test-ir'], 'nothing created through the dir link');
  assert.deepEqual(fs.readdirSync(path.join(loneBSec, 'deeper')), [], 'nothing created below the link');
  assert.deepEqual(fs.readdirSync(loneB).sort(), ['sections']);
  assert.deepEqual(fs.readdirSync(envRoot).sort(), ['_notes'], 'nothing created in the env runs root');
  assert.deepEqual(fs.readdirSync(path.join(envRoot, '_notes')), [], 'nothing created below the env runs root');
  assert.ok(fs.readFileSync(otherManifest).equals(otherBytes), 'ANOTHER run\'s manifest is untouched');
  assert.deepEqual(fs.readdirSync(other).sort(), ['sections'], 'nothing created in another run');
  assert.deepEqual(fs.readdirSync(root).sort(), ['_notes', 'other-open', 'synth-open'], 'nothing created in the runs root');
  assert.deepEqual(fs.readdirSync(path.join(root, '_notes')), [], 'nothing created in a runs-root subfolder');
  assert.deepEqual(fs.readdirSync(noSearch), []);
  assert.equal(fs.existsSync(path.join(rd, 'sections', 'c.json')), false);
  assert.ok(fs.readFileSync(manifest).equals(manifestBytes), 'the run manifest behind the symlink is untouched');
  assert.deepEqual(fs.readdirSync(path.join(rd, 'sections', 'sec-a')).sort(), ['manifest.json', 'per-test-ir'], 'nothing created inside the run');
  assert.deepEqual(fs.readdirSync(ro), []);
  assert.equal(fs.readFileSync(path.join(side, 'hard.json'), 'utf8'), JSON.stringify({ wpt: { results: Object.fromEntries(Object.entries(MANIFESTS['sec-a']).map(([k, diffs]) => [k, { browserRef: { diffs } }])) } }), 'the run file behind the hard link is untouched');
  assert.deepEqual(fs.readdirSync(cwd), [], 'nothing written on a refusal');
  // THIS TREE'S OWN tools/titan/runs — the default layout (a run given by id from the tree that holds it), the one
  // runs root neither --runs-root nor $TITAN_RUNS_ROOT names (verify4.md S1: mutants U11 / U19 dropped it and stayed
  // green). The kit's runs root is fixed by where gate-common.mjs sits, so a MIRROR copy of the kit runs from
  // <tmp>/tools/titan/ with its run under <tmp>/tools/titan/runs/ — no test ever writes into a real runs root.
  const own = freshDir('own-tree');
  const ownTitan = path.join(own, 'tools', 'titan');
  fs.mkdirSync(ownTitan, { recursive: true });
  for (const f of ['lanekit.mjs', 'gate-common.mjs', 'score-gate.mjs']) fs.copyFileSync(path.join(TITAN, f), path.join(ownTitan, f));
  const ownRuns = path.join(ownTitan, 'runs');
  const ownRun = writeRun(ownRuns, 'own-run');
  const ownRunsReal = fs.realpathSync(ownRuns);                                        // node loads the kit by its real path
  fs.mkdirSync(path.join(ownRuns, '_notes'));                                          // a subfolder of it that is not a run
  const side3 = freshDir('side3');
  fs.symlinkSync(path.join(ownRuns, '_notes'), path.join(side3, 'notes-link'));       // a dir link into it
  const ownCli = (args) => spawnSync(process.execPath, [path.join(ownTitan, 'lanekit.mjs'), ...args], { encoding: 'utf8', cwd, env: noRootEnv });
  for (const [run, target] of [
    ['own-run', path.join(ownRuns, 'x.json')],                                         // the run by id (the default)
    [ownRun, path.join(ownRuns, 'x.json')],                                            // the run as a path
    ['own-run', path.join(ownRuns, '_notes', 'x.json')],                               // a PARENT is the root
    ['own-run', path.join(side3, 'notes-link', 'x.json')],                             // through a dir link
  ]) {
    const r = ownCli(['docs', run, '--json', target]);
    assert.equal(r.status, 2, `${run} → ${target}\n${r.stderr}`);
    assert.ok(r.stderr.includes(`is inside a runs root (${ownRunsReal})`), `${target}: want the tree's own runs root\n${r.stderr}`);
    assert.equal(r.stdout, '', target);
    assert.match(r.stderr, /^usage: /);
    assert.equal(r.stderr.trim().split('\n').length, 2, 'usage + one line');
  }
  // the control: the mirror kit, the run by id, a target outside every run and root is written (rc 0).
  const ownOk = path.join(freshDir('own-ok'), 'ok.json');
  const rOk = ownCli(['docs', 'own-run', '--json', ownOk]);
  assert.equal(rOk.status, 0, rOk.stderr);
  assert.ok(fs.existsSync(ownOk), 'a target outside every run is written by the mirror kit');
  assert.deepEqual(fs.readdirSync(ownRuns).sort(), ['_notes', 'own-run'], 'nothing created in the tree\'s own runs root');
  assert.deepEqual(fs.readdirSync(path.join(ownRuns, '_notes')), [], 'nothing created below the tree\'s own runs root');
});

test('cli: a reader that closes the pipe early ends the tool quietly (no unhandled EPIPE stack)', async () => {
  const root = freshDir('epipe');
  const rd = path.join(root, 'big');
  fs.mkdirSync(path.join(rd, 'sections', 's'), { recursive: true });
  const results = {};
  for (let i = 0; i < 4000; i++) results[`css/s/test-number-${i}.html`] = { browserRef: { diffs: { 'web-ref': { ssim: 0.5, wptPass: true }, 'ios-ref': { ssim: 0.25, wptPass: false } } } };
  fs.writeFileSync(path.join(rd, 'sections', 's', 'manifest.json'), JSON.stringify({ wpt: { results } }));
  const child = spawn(process.execPath, [CLI, 'cells', 'big', '--runs-root', root], { stdio: ['ignore', 'pipe', 'pipe'] });
  let err = '';
  child.stderr.on('data', (b) => { err += b; });
  child.stdout.once('data', () => child.stdout.destroy());
  const code = await new Promise((res) => child.on('close', (c) => res(c)));
  assert.equal(code, 0, err);
  assert.equal(err, '');
});

test('cli: a wrong-shaped per-test IR document is refused (exit 2, one line naming the file), never listed', () => {
  for (const [body, why] of [['{"components":"abc"}', /"components" must be an array/], ['7', /must be a JSON object/],
    ['{"components":[1,2]}', /not a component object/], ['{', /JSON/]]) {
    const root = freshDir('shape');
    const d = path.join(root, 'shape-open', 'sections', 's', 'per-test-ir');
    fs.mkdirSync(d, { recursive: true });
    fs.writeFileSync(path.join(d, 'wpt__s__a.json'), body);
    const r = cli(['docs', 'shape-open', '--runs-root', root]);
    assert.equal(r.status, 2, body);
    assert.match(r.stderr, why, body);
    assert.match(r.stderr, /wpt__s__a\.json/, 'the document is named');
    assert.equal(r.stderr.trim().split('\n').length, 1, 'one line');
    assert.equal(r.stdout, '', 'nothing listed');
  }
});

test('cli: guardStdout turns a stdout error other than EPIPE into one line and exit 2', () => {
  const code = 'const { guardStdout } = await import(process.argv[1]); const { EventEmitter } = await import("node:events"); ' +
    'const em = new EventEmitter(); guardStdout(em); em.emit("error", Object.assign(new Error("disk gone"), { code: "EIO" }));';
  const r = spawnSync(process.execPath, ['--input-type=module', '-e', code, new URL('./lanekit.mjs', import.meta.url).href], { encoding: 'utf8' });
  assert.equal(r.status, 2, r.stderr);
  assert.match(r.stderr, /disk gone/);
  assert.equal(r.stderr.trim().split('\n').length, 1, 'one line');
  // EPIPE (a reader that left) ends the tool quietly with ITS OWN code, not 0: a refusal stays 2, a verdict 1.
  for (const rc of [1, 2]) {
    const quiet = `const { guardStdout } = await import(process.argv[1]); const { EventEmitter } = await import("node:events"); ` +
      `const em = new EventEmitter(); guardStdout(em); process.exitCode = ${rc}; em.emit("error", Object.assign(new Error("pipe"), { code: "EPIPE" }));`;
    const q = spawnSync(process.execPath, ['--input-type=module', '-e', quiet, new URL('./lanekit.mjs', import.meta.url).href], { encoding: 'utf8' });
    assert.equal(q.status, rc, q.stderr);
    assert.equal(q.stderr, '');
  }
});

test('cli: the test temp root is removed when the process exits', (t) => {
  if (process.env.LANEKIT_TMPROOT_PROBE) { t.skip('inside the probe child'); return; }
  const tmp = freshDir('tmpdir');
  // Import this file in a child under --test-only (no test is marked only, so none runs): only the module's top level
  // executes — it makes its temp root under the child's TMPDIR and must remove it on exit.
  const code = 'const m = await import(process.argv[1]); console.log("ROOT=" + m.TMP_ROOT);';
  const env = { ...process.env, TMPDIR: tmp, LANEKIT_TMPROOT_PROBE: '1' };
  delete env.NODE_TEST_CONTEXT;
  const r = spawnSync(process.execPath, ['--test-only', '--input-type=module', '-e', code, import.meta.url], { encoding: 'utf8', env });
  assert.equal(r.status, 0, r.stderr);
  const m = /^ROOT=(.+)$/m.exec(r.stdout);
  assert.ok(m, r.stdout);
  assert.ok(fs.realpathSync(path.dirname(m[1])) === fs.realpathSync(tmp), `the child's root ${m[1]} is under its TMPDIR`);
  assert.equal(fs.existsSync(m[1]), false, 'removed on exit');
  assert.deepEqual(fs.readdirSync(tmp), [], 'nothing left in the child\'s TMPDIR');
});

// ── python: the package's own unittest cases (stdlib only, so they run on CI) ──────────────────────────────────
const PY_CASES = [
  'lanekit.tests.test_main.CatchAll.test_return_value_passes',
  'lanekit.tests.test_main.CatchAll.test_unplanned_error_is_exit_2_one_line',
  'lanekit.tests.test_main.ClosedPipe.test_closed_after_readout_keeps_the_code_quietly',
  'lanekit.tests.test_main.ClosedPipe.test_closed_mid_readout_is_exit_2_one_line',
  'lanekit.tests.test_main.ClosedPipe.test_closed_then_unplanned_error_is_exit_2_one_line',
  'lanekit.tests.test_main.ClosedPipe.test_planned_exit_keeps_its_code',
  'lanekit.tests.test_main.Parse.test_ok',
  'lanekit.tests.test_main.Parse.test_refusals',
  'lanekit.tests.test_main.StdoutFails.test_closed_file_is_exit_2_one_line',
  'lanekit.tests.test_main.StdoutFails.test_flush_error_after_readout_is_exit_2_one_line',
  'lanekit.tests.test_main.StdoutFails.test_no_stdout_keeps_the_code_quietly',
  'lanekit.tests.test_main.StdoutFails.test_no_stdout_then_unplanned_error_names_that_error',
  'lanekit.tests.test_main.StdoutFails.test_planned_exit_with_a_lost_readout_is_exit_2',
  'lanekit.tests.test_main.StdoutFails.test_stderr_gone_too_is_still_exit_2',
  'lanekit.tests.test_main.StdoutFails.test_write_error_mid_readout_is_exit_2_one_line',
  'lanekit.tests.test_probe.Lines.test_spelling',
  'lanekit.tests.test_probe.SelfCheck.test_empty_why_is_ok',
  'lanekit.tests.test_probe.SelfCheck.test_labels_and_override',
  'lanekit.tests.test_probe.SelfCheck.test_ref_row',
  'lanekit.tests.test_runs.Idiom.test_cell_text',
  'lanekit.tests.test_runs.Idiom.test_is_scored',
  'lanekit.tests.test_runs.Names.test_stem_of_key',
  'lanekit.tests.test_runs.Names.test_test_of_stem',
  'lanekit.tests.test_runs.RunDir.test_cells',
  'lanekit.tests.test_runs.RunDir.test_cells_keep_last',
  'lanekit.tests.test_runs.RunDir.test_iter_docs_names_a_document_that_is_not_json',
  'lanekit.tests.test_runs.RunDir.test_iter_docs_order',
  'lanekit.tests.test_runs.RunDir.test_run_dir',
  'lanekit.tests.test_wire.Chain.test_ancestors_and_cycle',
  'lanekit.tests.test_wire.Chain.test_inherited',
  'lanekit.tests.test_wire.Declarations.test_first_and_last',
  'lanekit.tests.test_wire.Declarations.test_has',
  'lanekit.tests.test_wire.Declarations.test_kw',
];
for (const id of PY_CASES) {
  test(`python (stdlib): ${id}`, (t) => {
    const exe = pythonOrSkip(t, { modules: [] }); if (!exe) return;
    const r = spawnSync(exe, ['-B', '-m', 'unittest', id], { cwd: TITAN, encoding: 'utf8', env: PYENV });
    assert.equal(r.status, 0, r.stderr);
    assert.match(r.stderr, /Ran 1 test/);
  });
}

test('python: the literal case list equals unittest discovery', (t) => {
  const exe = pythonOrSkip(t, { modules: [] }); if (!exe) return;
  const r = spawnSync(exe, ['-B', path.join(TITAN, 'lanekit', 'tests', 'list_cases.py')], { encoding: 'utf8', env: PYENV });
  assert.equal(r.status, 0, r.stderr);
  assert.deepEqual(r.stdout.trim().split('\n'), [...PY_CASES].sort());
});

test('python: lanekit.main.run with a reader that closed stdout mid read-out is exit 2 with ONE line (no traceback)', async (t) => {
  const exe = pythonOrSkip(t, { modules: [] }); if (!exe) return;
  const script = path.join(freshDir('pipe'), 'big.py');
  fs.writeFileSync(script, ['import sys', 'sys.path.insert(0, sys.argv[1])', 'from lanekit.main import run', 'def main():',
    '    for i in range(20000):', "        print('line %d of a read-out longer than one pipe buffer' % i)", '    return 0',
    'sys.exit(run(main))', ''].join('\n'));
  const r = await closedPipe(exe, ['-B', script, TITAN], { env: PYENV });
  assert.equal(r.code, 2, r.err);
  assert.equal(r.err.trim().split('\n').length, 1, r.err);
  assert.match(r.err, /closed stdout/);
});

test('python: a stdout that is closed, not writable or full is never a traceback or exit 1 (csr port + a long read-out)', (t) => {
  const exe = pythonOrSkip(t, { modules: [] }); if (!exe) return;
  const root = freshDir('stdout');
  const d = path.join(root, 'synth-open', 'sections', 's', 'per-test-ir');
  fs.mkdirSync(d, { recursive: true });
  fs.writeFileSync(path.join(d, 'wpt__s__a.json'), '{"components":[{"id":"a"}]}');
  const big = path.join(root, 'big.py');
  fs.writeFileSync(big, ['import sys', 'sys.path.insert(0, sys.argv[1])', 'from lanekit.main import run', 'def main():',
    '    for i in range(20000):', "        print('line %d of a read-out longer than one pipe buffer' % i)", '    return 0',
    'sys.exit(run(main))', ''].join('\n'));
  const env = { ...PYENV, TITAN_DIR: TITAN };
  // a healthy stdout (a pipe, block-buffered): what main printed before an unplanned error stays above the one line
  // (the catch-all flushes it; it is never discarded with the error).
  const partial = path.join(root, 'partial.py');
  fs.writeFileSync(partial, ['import sys', 'sys.path.insert(0, sys.argv[1])', 'from lanekit.main import run', 'def main():',
    "    print('partial read-out')", "    return {}['missing']", 'sys.exit(run(main))', ''].join('\n'));
  const p = spawnSync(exe, ['-B', partial, TITAN], { encoding: 'utf8', env });
  assert.equal(p.status, 2, p.stderr);
  assert.equal(p.stdout, 'partial read-out\n');
  assert.equal(p.stderr.trim().split('\n').length, 1, p.stderr);
  assert.match(p.stderr, /KeyError/);
  const scripts = [[path.join(FIX, 'ported', 'counter-suffix-rows.census.py.txt'), 'synth-open', '--runs-root', root], [big, TITAN]];
  for (const argv of scripts) {
    // fd 1 closed (`>&-`): Python drops every print (sys.stdout is None), as node writes to /dev/null — main's code, quiet.
    const closed = spawnSync('bash', ['-c', 'exec "$@" >&-', 'bash', exe, '-B', ...argv], { encoding: 'utf8', env });
    assert.equal(closed.status, 0, closed.stderr);
    assert.equal(closed.stderr, '', argv[0]);
    // fd 1 open read-only (EBADF on write, the OSError path a full disk takes too): the read-out was lost — one line, exit 2.
    const ro = fs.openSync(os.devNull, 'r');
    try {
      const r = spawnSync(exe, ['-B', ...argv], { encoding: 'utf8', env, stdio: ['ignore', ro, 'pipe'] });
      assert.equal(r.status, 2, r.stderr);
      assert.equal(r.stderr.trim().split('\n').length, 1, r.stderr);
      assert.match(r.stderr, /Bad file descriptor/);
    } finally { fs.closeSync(ro); }
    // a full disk, where the host has /dev/full (Linux; macOS has none — the unittest double covers ENOSPC there).
    if (fs.existsSync('/dev/full')) {
      const full = fs.openSync('/dev/full', 'w');
      try {
        const r = spawnSync(exe, ['-B', ...argv], { encoding: 'utf8', env, stdio: ['ignore', full, 'pipe'] });
        assert.equal(r.status, 2, r.stderr);
        assert.equal(r.stderr.trim().split('\n').length, 1, r.stderr);
      } finally { fs.closeSync(full); }
    }
  }
});

test('parity: Python cells() equals score-gate loadRun (lanekit.mjs cells --json) on the synthetic run', (t) => {
  const exe = pythonOrSkip(t, { modules: [] }); if (!exe) return;
  const root = freshDir('parity');
  writeRun(root);
  // edge cells only the port could get wrong: a boolean ssim, a non-dict diff, an int ssim, wptPass 1.
  const m = path.join(root, 'synth-open', 'sections', 'sec-b', 'manifest.json');
  const j = JSON.parse(fs.readFileSync(m, 'utf8'));
  j.wpt.results['css/sec-b/t9.html'] = { browserRef: { diffs: { 'web-ref': { ssim: true }, 'ios-ref': [0.5], 'android-ref': { ssim: 0, wptPass: 1 } } } };
  // scoreExcluded is JS truthiness in the scorer: [] / {} exclude, 0 / '' do not; a key with two dots keeps the first.
  j.wpt.results['css/sec-b/t10.html'] = { browserRef: { diffs: { 'web-ref': { ssim: 0.5, scoreExcluded: [] }, 'ios-ref': { ssim: 0.6, scoreExcluded: {} }, 'android-ref': { ssim: 0.7, scoreExcluded: 0 } } } };
  j.wpt.results['css/sec-b/t11.html'] = { browserRef: { diffs: { 'web-ref': { ssim: 0.3, scoreExcluded: '' } } } };
  j.wpt.results['css/sec-b/a.tentative.html'] = { browserRef: { diffs: { 'web-ref': { ssim: 0.4, wptPass: true } } } };
  fs.writeFileSync(m, JSON.stringify(j));
  const jsJson = path.join(freshDir('parity-out'), 'js.json');                   // never inside the runs root (refused)
  const js = cli(['cells', 'synth-open', '--runs-root', root, '--json', jsJson]);
  assert.equal(js.status, 0, js.stderr);
  const want = JSON.parse(fs.readFileSync(jsJson, 'utf8')).cells;
  const code = 'import json,sys; sys.path.insert(0, sys.argv[1]); from lanekit import runs; ' +
    'print(json.dumps({s: {p: {"ssim": c[0], "pass": c[1]} for p, c in r.items()} for s, r in runs.cells(runs.run_dir(sys.argv[2], runs_root=sys.argv[3])).items()}))';
  const py = spawnSync(exe, ['-B', '-c', code, TITAN, 'synth-open', root], { encoding: 'utf8', env: PYENV });
  assert.equal(py.status, 0, py.stderr);
  assert.deepEqual(JSON.parse(py.stdout), want);
  assert.deepEqual(want['wpt__sec-b__t9'], { android: { ssim: 0, pass: false } });
  assert.deepEqual(want['wpt__sec-b__t10'], { android: { ssim: 0.7, pass: false } });
  assert.deepEqual(want['wpt__sec-b__t11'], { web: { ssim: 0.3, pass: false } });
  assert.deepEqual(want['wpt__sec-b__a.tentative'], { web: { ssim: 0.4, pass: true } });
});

// ── DIFFERENTIAL (CI): frozen wave-55 censuses, run from a scratch mirror, against their ports ──────────────────
// The mirror holds copies of the frozen scripts + score-gate.mjs, a real synthetic run under tools/titan/runs, the
// synthetic fixtures tree, and the plan the frozen cbb census reads beside itself — the frozen code finds all of it
// from its own location. The ports read the same inputs through flags.
function mirror() {
  const m = freshDir('mirror');
  const res = path.join(m, 'tools', 'titan', 'results');
  fs.mkdirSync(path.join(res, 'wave55-plan'), { recursive: true });
  fs.mkdirSync(path.join(res, 'wave54-plan'), { recursive: true });
  fs.copyFileSync(path.join(TITAN, 'score-gate.mjs'), path.join(m, 'tools', 'titan', 'score-gate.mjs'));
  for (const f of ['cbb-android.census.mjs', 'positioned-parent-slot.census.mjs', 'counter-suffix-rows.census.py']) fs.copyFileSync(path.join(FROZEN, f), path.join(res, 'wave55-plan', f));
  // want lists one real carrier and one absent stem, so section A's DIFFER branch is reached too.
  fs.writeFileSync(path.join(res, 'wave54-plan', 'expectations.json'), planFor('CBB-android', ['wpt__sec-a__zz', 'wpt__sec-a__t1']));
  writeRun(path.join(m, 'tools', 'titan', 'runs'));
  writeFixturesTree(m);
  return { m, res, runs: path.join(m, 'tools', 'titan', 'runs') };
}

test('DIFFERENTIAL: frozen cbb-android census (blob 430c8f90) and its port are byte-equal on the synthetic run', () => {
  assert.equal(blobSha(path.join(FROZEN, 'cbb-android.census.mjs')), '430c8f9021754a90043f0c9af3d0ec393cdebcb3');
  const { m, res, runs } = mirror();
  const frozen = spawnSync(process.execPath, [path.join(res, 'wave55-plan', 'cbb-android.census.mjs'), 'synth-open'], { cwd: m, encoding: 'utf8' });
  assert.equal(frozen.status, 0, frozen.stderr);
  const port = runPort('cbb-android.census.mjs.txt', ['synth-open', '--runs-root', runs, '--exp', path.join(res, 'wave54-plan', 'expectations.json'), '--unit', 'CBB-android', '--tree-root', m]);
  assert.equal(port.status, 0, port.stderr);
  assert.equal(port.stdout, frozen.stdout);
  // the synthetic run reaches every section and class the census prints (so the equality is not vacuous).
  for (const s of ['[oof]', '[spc', 'vtext', 'dyn', 'IN-FLOW CARRIER', 'min/max', 'border-box (declared)', 'zero band', 'out-of-flow, base known', 'DIFFER — missing ["wpt__sec-a__zz"]', 'fixtures/a/x.json', 'R2K [oof] 177xnull->179xnull']) assert.ok(port.stdout.includes(s), s);
  assert.ok(!port.stdout.includes('fixtures/wpt/'), 'fixtures/wpt is skipped');
});

test('DIFFERENTIAL: frozen positioned-parent-slot census (blob 6a68dd90) and its port are byte-equal, stdout and --json', () => {
  assert.equal(blobSha(path.join(FROZEN, 'positioned-parent-slot.census.mjs')), '6a68dd90667f5426b298a89f4a24fabbb2569f25');
  const { m, res, runs } = mirror();
  const out = freshDir('pps');
  const frozen = spawnSync(process.execPath, [path.join(res, 'wave55-plan', 'positioned-parent-slot.census.mjs'), 'synth-open', '--json', path.join(out, 'frozen.json')], { cwd: m, encoding: 'utf8' });
  assert.equal(frozen.status, 0, frozen.stderr);
  const port = runPort('positioned-parent-slot.census.mjs.txt', ['synth-open', '--runs-root', runs, '--json', path.join(out, 'port.json')]);
  assert.equal(port.status, 0, port.stderr);
  assert.equal(port.stdout, frozen.stdout);
  assert.ok(fs.readFileSync(path.join(out, 'port.json')).equals(fs.readFileSync(path.join(out, 'frozen.json'))), '--json byte-equal');
  for (const s of ['STACK', 'CLAMP', 'AUTO-W', 'AUTO-H', 'INFLOW', 'RTL', 'host INACTIVE on 3', 'U1 carriers (STACK): 1  wpt__sec-a__t3', 'Box-branch parents (transform/OOF CB, unaffected): 1', 'P 0.99']) assert.ok(port.stdout.includes(s), s);
});

test('DIFFERENTIAL: frozen counter-suffix-rows census (blob 45d5f3ff) and its port are byte-equal on the synthetic run', (t) => {
  assert.equal(blobSha(path.join(FROZEN, 'counter-suffix-rows.census.py')), '45d5f3ff2ff6b3b973df9e360ff84ef37b50a464');
  const exe = pythonOrSkip(t, { modules: [] }); if (!exe) return;
  const { m, res, runs } = mirror();
  const frozen = spawnSync(exe, ['-B', path.join(res, 'wave55-plan', 'counter-suffix-rows.census.py'), 'synth-open'], { cwd: m, encoding: 'utf8', env: PYENV });
  assert.equal(frozen.status, 0, frozen.stderr);
  const port = runPy(t, 'counter-suffix-rows.census.py.txt', ['synth-open', '--runs-root', runs]);
  assert.equal(port.status, 0, port.stderr);
  assert.equal(port.stdout, frozen.stdout);
  for (const s of ["'一、'", "'א.'", 'inside 1', 'cjk-decimal outside', 'digit=True', '(Q, queued) baked markers holding an ASCII digit (UA ::marker tabular-nums reach on both natives): 1', 'android P 0.875', 'sec-b/wpt__sec-b__t5: 1 <li>', '["TABULAR_NUMS"]']) assert.ok(port.stdout.includes(s), s);
  assert.ok(!port.stdout.includes('SLASHED_ZERO'), 'the FIRST FontVariantNumeric declaration is read');
});

test('DIFFERENTIAL: frozen counter-suffix-rows census and its port agree when two manifest keys map to one stem (last wins)', (t) => {
  const exe = pythonOrSkip(t, { modules: [] }); if (!exe) return;
  const { m, res, runs } = mirror();
  const rd = path.join(runs, 'dup-open', 'sections', 's');
  fs.mkdirSync(path.join(rd, 'per-test-ir'), { recursive: true });
  fs.writeFileSync(path.join(rd, 'per-test-ir', 'wpt__s__dup.json'), JSON.stringify({ components: [
    { id: 'ul', meta: { sourceTag: 'ul' }, properties: [] },
    { id: 'li-1', slot: { parent: 'ul' }, meta: { sourceTag: 'li', markerText: 'a. ' }, properties: [P('Direction', 'RTL')] }] }));
  const results = { 'css/s/dup.html': { browserRef: { diffs: { 'web-ref': { ssim: 0.1, wptPass: false } } } }, 'css/s/dup.htm': { browserRef: { diffs: { 'web-ref': { ssim: 0.9, wptPass: true } } } } };
  fs.writeFileSync(path.join(rd, 'manifest.json'), JSON.stringify({ wpt: { results } }));
  const frozen = spawnSync(exe, ['-B', path.join(res, 'wave55-plan', 'counter-suffix-rows.census.py'), 'dup-open'], { cwd: m, encoding: 'utf8', env: PYENV });
  assert.equal(frozen.status, 0, frozen.stderr);
  const port = runPy(t, 'counter-suffix-rows.census.py.txt', ['dup-open', '--runs-root', runs]);
  assert.equal(port.status, 0, port.stderr);
  assert.equal(port.stdout, frozen.stdout);
  assert.ok(port.stdout.includes('cells: web P 0.9'), 'the LAST key of the stem is the cell printed');
});

// ── ports: refusals (exit 2, one line, no stack) ────────────────────────────────────────────────────────────────
test('ports (js): a missing or unknown argument, an absent run, an unknown unit or no TITAN_LANEKIT is exit 2 without a stack', () => {
  const { res, runs, m } = mirror();
  const exp = path.join(res, 'wave54-plan', 'expectations.json');
  const other = writeRun(runs, 'other-open');
  const otherBytes = fs.readFileSync(path.join(other, 'sections', 'sec-a', 'manifest.json'));
  // runs under no known root, read by path with no --runs-root: the port refuses a dir link into the other run and
  // a root named only by $TITAN_RUNS_ROOT, exactly as lanekit.mjs does (it calls the same checkJsonTarget).
  const loneA = writeRun(freshDir('port-lone-a'), 'run-a');
  const loneB = writeRun(freshDir('port-lone-b'), 'run-b');
  const side = freshDir('port-side');
  fs.symlinkSync(path.join(loneB, 'sections', 'sec-a'), path.join(side, 'dirlink'));
  const envRoot = freshDir('port-env-root');
  fs.mkdirSync(path.join(envRoot, '_notes'));
  for (const [name, args, why, env] of [
    ['positioned-parent-slot.census.mjs.txt', [loneA, '--json', path.join(side, 'dirlink', 'y.json')], /is inside a run dir \(/, { TITAN_RUNS_ROOT: undefined }],
    ['positioned-parent-slot.census.mjs.txt', [loneA, '--json', path.join(envRoot, '_notes', 'y.json')], /is inside a runs root \(/, { TITAN_RUNS_ROOT: envRoot }],
    ['cbb-android.census.mjs.txt', ['synth-open', '--runs-root', runs, '--exp', exp], /--exp and --unit are required/],
    ['cbb-android.census.mjs.txt', ['synth-open', '--runs-root', runs, '--exp', exp, '--unit', 'NOPE', '--tree-root', m], /no probeDecisions\.reverted entry for unit NOPE/],
    ['cbb-android.census.mjs.txt', ['synth-open', '--runs-root', runs, '--exp', exp, '--unit', 'CBB-android', '--tree-root', runs], /no fixtures\/ under/],
    ['cbb-android.census.mjs.txt', ['synth-open', '--runs-root', runs, '--exp', exp, '--unit', 'CBB-android', '--unit', 'X'], /--unit given twice/],
    ['cbb-android.census.mjs.txt', ['synth-open'], /TITAN_LANEKIT/, { TITAN_LANEKIT: '' }],
    ['positioned-parent-slot.census.mjs.txt', ['synth-open'], /could not load the lane kit/, { TITAN_LANEKIT: path.join(m, 'nonexistent', 'lanekit.mjs') }],
    ['cbb-android.census.mjs.txt', ['synth-open'], /could not load the lane kit/, { TITAN_LANEKIT: path.join(m, 'nonexistent', 'lanekit.mjs') }],
    // a module that loads but is not the kit: refused in the load step, never a TypeError stack later.
    ['cbb-android.census.mjs.txt', ['synth-open'], /is not the lane kit \(it lacks first, /, { TITAN_LANEKIT: path.join(TITAN, 'gate-common.mjs') }],
    ['positioned-parent-slot.census.mjs.txt', ['synth-open'], /is not the lane kit \(it lacks prop, /, { TITAN_LANEKIT: path.join(TITAN, 'gate-common.mjs') }],
    ['positioned-parent-slot.census.mjs.txt', ['synth-open'], /is not the lane kit \(it lacks .*guardStdout\)/, { TITAN_LANEKIT: path.join(TITAN, 'score-gate.mjs') }],
    ['positioned-parent-slot.census.mjs.txt', ['synth-open', '--runs-root', runs, '--json', path.join(other, 'sections', 'sec-a', 'manifest.json')], /is inside a run dir \(/],
    ['positioned-parent-slot.census.mjs.txt', ['synth-open', '--runs-root', runs, '--json', path.join(runs, 'x.json')], /is inside a runs root \(/],
    ['positioned-parent-slot.census.mjs.txt', ['synth-open', '--runs-root', runs, '--json', path.join(runs, 'synth-open', 'sections', 'sec-a', 'manifest.json')], /inside the run dir|other hard links/],
    ['positioned-parent-slot.census.mjs.txt', ['synth-open', '--runs-root', runs, '--json', path.join(runs, 'synth-open', 'sections', 'x.json')], /inside the run dir/],
    ['positioned-parent-slot.census.mjs.txt', ['absent-run', '--runs-root', runs], /no run dir with sections\/ for "absent-run"/],
    ['positioned-parent-slot.census.mjs.txt', ['synth-open', '--runs-root', runs, '--json', path.join(m, 'nope', 'x.json')], /no such directory/],
    ['positioned-parent-slot.census.mjs.txt', ['synth-open', '--runs-root', runs, '--jsn', 'x'], /unknown flag --jsn/],
  ]) {
    const r = runPort(name, args, { env });
    assert.equal(r.status, 2, `${name} ${args.join(' ')}\n${r.stderr}`);
    assert.match(r.stderr, why);
    assert.equal(r.stdout, '');
    assert.doesNotMatch(r.stderr, /\n\s+at /, 'no stack');
    // a usage refusal is runMain's usage line + one REFUSED line; any other stop is exactly one line.
    assert.equal(r.stderr.trim().split('\n').length, r.stderr.startsWith('usage:') ? 2 : 1, `${name} ${args.join(' ')}\n${r.stderr}`);
  }
  assert.equal(fs.existsSync(path.join(runs, 'synth-open', 'sections', 'x.json')), false, 'nothing written into the run');
  assert.ok(fs.readFileSync(path.join(other, 'sections', 'sec-a', 'manifest.json')).equals(otherBytes), 'ANOTHER run\'s manifest is untouched');
  assert.equal(fs.existsSync(path.join(runs, 'x.json')), false, 'nothing written into the runs root');
  assert.deepEqual(fs.readdirSync(path.join(loneB, 'sections', 'sec-a')).sort(), ['manifest.json', 'per-test-ir'], 'nothing created through the dir link');
  assert.deepEqual(fs.readdirSync(path.join(envRoot, '_notes')), [], 'nothing created below the env runs root');
});

test('ports: a reader that closed stdout early ends each census quietly with its code (no EPIPE stack, no traceback)', async (t) => {
  const { res, runs, m } = mirror();
  const exp = path.join(res, 'wave54-plan', 'expectations.json');
  const env = { ...process.env, TITAN_LANEKIT: CLI };
  for (const [name, args] of [['positioned-parent-slot.census.mjs.txt', ['synth-open', '--runs-root', runs]],
    ['cbb-android.census.mjs.txt', ['synth-open', '--runs-root', runs, '--exp', exp, '--unit', 'CBB-android', '--tree-root', m]]]) {
    const r = await closedPipe(process.execPath, [portCopy(name), ...args], { env });
    assert.equal(r.code, 0, `${name}\n${r.err}`);
    assert.equal(r.err, '', name);
  }
  const exe = pythonOrSkip(t, { modules: [] }); if (!exe) return;
  const py = await closedPipe(exe, ['-B', path.join(FIX, 'ported', 'counter-suffix-rows.census.py.txt'), 'synth-open', '--runs-root', runs], { env: { ...PYENV, TITAN_DIR: TITAN } });
  assert.equal(py.code, 0, py.err);
  assert.equal(py.err, '');
});

test('ports (python): no run, an empty flag or an absent run is exit 2 with ONE line on stderr', (t) => {
  const { runs } = mirror();
  for (const [args, why] of [[['absent-run', '--runs-root', runs], /UsageError: no run dir with sections\/ for "absent-run"/], [[], /want 1 positional/], [['synth-open', '--runs-root', ''], /without a value/]]) {
    const r = runPy(t, 'counter-suffix-rows.census.py.txt', args); if (!r) return;
    assert.equal(r.status, 2, r.stderr);
    assert.match(r.stderr, why);
    assert.equal(r.stderr.trim().split('\n').length, 1, 'one line on stderr');
    assert.equal(r.stdout, '');
  }
  // the package without geometry/geomlib beside it (a wrong TITAN_DIR): the load step refuses, one line, exit 2.
  const kit = freshDir('kit');
  fs.cpSync(path.join(TITAN, 'lanekit'), path.join(kit, 'lanekit'), { recursive: true });
  fs.copyFileSync(path.join(TITAN, 'gate_common.py'), path.join(kit, 'gate_common.py'));
  const r = runPy(t, 'counter-suffix-rows.census.py.txt', ['synth-open', '--runs-root', runs], { env: { TITAN_DIR: kit } }); if (!r) return;
  assert.equal(r.status, 2, r.stderr);
  assert.match(r.stderr, /could not load the lane kit/);
  assert.equal(r.stderr.trim().split('\n').length, 1, r.stderr);
});

// ── forward use ───────────────────────────────────────────────────────────────────────────────────────────────
test('forward use: no wave literal on a code line of lanekit.mjs, the lanekit package or the ports (comment lines only)', () => {
  const files = [CLI, ...fs.readdirSync(path.join(TITAN, 'lanekit')).filter((f) => f.endsWith('.py')).map((f) => path.join(TITAN, 'lanekit', f)),
    ...fs.readdirSync(path.join(TITAN, 'lanekit', 'tests')).filter((f) => f.endsWith('.py')).map((f) => path.join(TITAN, 'lanekit', 'tests', f)),
    ...fs.readdirSync(path.join(FIX, 'ported')).map((f) => path.join(FIX, 'ported', f))];
  const hits = [];
  for (const f of files) {
    fs.readFileSync(f, 'utf8').split('\n').forEach((line, i) => {
      const s = line.trim();
      if (s.startsWith('//') || s.startsWith('#')) return;
      if (/wave[0-9]{2}/.test(line)) hits.push(`${path.relative(REPO, f)}:${i + 1}: ${s}`);
    });
  }
  assert.ok(files.length >= 10, 'the scan saw the package');
  assert.deepEqual(hits, []);
});

test('forward use: a synthetic plan for a wave that does not exist (--exp) drives a ported census end to end', () => {
  const root = freshDir('fwd');
  const runs = path.join(root, 'runs-root');
  writeRun(runs);
  writeFixturesTree(root);
  const exp = path.join(root, 'tools', 'titan', 'results', 'wave97-plan', 'expectations.json');
  fs.mkdirSync(path.dirname(exp), { recursive: true });
  fs.writeFileSync(exp, planFor('SYN-unit', ['wpt__sec-a__t1']));
  const r = runPort('cbb-android.census.mjs.txt', ['synth-open', '--runs-root', runs, '--exp', exp, '--unit', 'SYN-unit', '--tree-root', root]);
  assert.equal(r.status, 0, r.stderr);
  assert.match(r.stdout, /^# cbb-android census over synth-open: 5 per-test IR documents$/m);
  assert.match(r.stdout, /^A vs wave-97 probeDecisions SYN-unit android captures \(1\): IDENTICAL$/m);
  assert.match(r.stdout, /^wpt__sec-a__t1  \[web P 0\.99 · ios f 0\.5 · android —\]$/m);
  // a plan that is not a per-wave path is labelled by the path as typed.
  const other = path.join(root, 'plan.json');
  fs.copyFileSync(exp, other);
  const r2 = runPort('cbb-android.census.mjs.txt', ['synth-open', '--runs-root', runs, '--exp', 'plan.json', '--unit', 'SYN-unit', '--tree-root', root], { cwd: root });
  assert.equal(r2.status, 0, r2.stderr);
  assert.match(r2.stdout, /^A vs plan\.json probeDecisions SYN-unit android captures \(1\): IDENTICAL$/m);
});

// ── local goldens: the committed records, byte for byte (needs the gate run named in goldens.json) ───────────────
const SOURCE = 'tools/titan/fixtures/lanekit/goldens.json';
function golden(t, rec) {
  const dir = localRunOrSkip(t, GOLDENS.runs[0], { source: SOURCE }); if (!dir) return null;
  const out = freshDir('golden');
  const argv = rec.argv.map((a) => a.split('<tmp>').join(out));
  // The runs root and (for the cbb census, which walks the tree's committed fixtures/) the tree root are passed
  // explicitly: the record was made from this repository's fixtures/, never from whatever tree a default prefers.
  const tree = rec.treeRoot ? REPO : null;
  if (tree && !fs.existsSync(path.join(tree, 'fixtures'))) { t.skip(`${tree} has no fixtures/ (a tooling-only copy of the tree): the cbb record walks it`); return null; }
  const args = [...argv, '--runs-root', path.dirname(dir), ...(tree ? ['--tree-root', tree] : [])];
  const r = rec.port.endsWith('.py.txt') ? runPy(t, rec.port.slice('ported/'.length), args, { cwd: REPO }) : runPort(rec.port.slice('ported/'.length), args, { cwd: REPO });
  if (!r) return null;
  assert.equal(r.status, 0, r.stderr);
  assert.ok(Buffer.from(r.stdout, 'utf8').equals(fs.readFileSync(path.join(REPO, rec.stdout))), `stdout differs from ${rec.stdout}`);
  return out;
}
test('local golden: ported cbb-android census = cbb-android.census.out.txt (IDENTICAL)', (t) => {
  golden(t, GOLDENS.records[0]);
});
test('local golden: ported positioned-parent-slot census = its .census.out.txt and .census.json (IDENTICAL)', (t) => {
  const rec = GOLDENS.records[1];
  const out = golden(t, rec); if (!out) return;
  assert.ok(fs.readFileSync(path.join(out, 'positioned-parent-slot.census.json')).equals(fs.readFileSync(path.join(REPO, rec.json))), `--json differs from ${rec.json}`);
});
test('local golden: ported counter-suffix-rows census = counter-suffix-rows.census.txt (IDENTICAL)', (t) => {
  golden(t, GOLDENS.records[2]);
});
