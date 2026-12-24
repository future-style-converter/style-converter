// tools/titan/review-sheets.test.mjs — pins for the shared contact-sheet tool.
//
// What is pinned, and why each kind exists:
//   - unit (1-10): the lib's pure rules (stem split, pagination, index and
//     summary text, geometry, cell validation) and the CLI end to end on
//     synthetic run trees built in os.tmpdir(): MISSING suffixes printed as
//     typed, --refs vs the manifest's browserRef.path (curRun's first), every
//     usage refusal (malformed score / cells, empty run, missing tree root or
//     refs, outDir a file), refusals found while reading (undecodable
//     picture, unparseable manifest), the symlinked launch.
//   - committed-record golden (11, 12, CI): the index text is a pure function
//     of the score JSON and of which input files exist. No committed index
//     has a MISSING suffix, so all eighteen records (waves 53-55) are
//     reproduced byte for byte from their tracked score JSONs with a
//     synthetic PNG at every input path; the wave-55 final stdout lines are
//     compared with final55-analysis.out.txt; PNG count and dimensions are
//     compared with the committed sheets.
//   - differential (13, CI): the frozen wave-52 copy, run from a scratch
//     mirror, and the shared CLI on one synthetic tree: stdout, index and PNG
//     bytes identical.
//   - local-run golden (14, 15): the real wave-55 runs and frozen refs; run
//     ids come from fixtures/review-sheets/goldens.json.
//   - forward use (16) and code hygiene (17, 18).
// The tmp root is removed when the file finishes (the sheets are megabytes).
// The test list is static: every test() below is registered at import time.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { REPO_ROOT, TITAN_DIR, requireSharp } from './gate-common.mjs';
import { localRunOrSkip, localTreeOrSkip } from './gate-testkit.mjs';
import {
  USAGE, GEOMETRY, splitTest, captureFileName, sheetPlan, tilePosition, sheetSize, cropBox,
  indexLine, indexText, summaryLine, parseRows, cellProblem, runDisplayBase, captureDisplayPath, refDisplayPath,
} from './review-sheets-lib.mjs';
import { prepare, render } from './review-sheets.mjs';

const CLI = path.join(TITAN_DIR, 'review-sheets.mjs');
const LIB = path.join(TITAN_DIR, 'review-sheets-lib.mjs');
const GOLDENS_FILE = path.join(TITAN_DIR, 'fixtures', 'review-sheets', 'goldens.json');
const GOLDENS = JSON.parse(fs.readFileSync(GOLDENS_FILE, 'utf8'));
const DIRS = { web: 'screenshots', ios: 'ios-screenshots', android: 'android-screenshots' };
const sharp = requireSharp();
const tmpRoot = fs.mkdtempSync(path.join(os.tmpdir(), 'review-sheets-'));
let tmpN = 0;
const tmp = (label) => { const d = path.join(tmpRoot, `${label}-${tmpN++}`); fs.mkdirSync(d, { recursive: true }); return d; };
// The sheets are megabytes; a run of this file must not leave them behind.
after(() => fs.rmSync(tmpRoot, { recursive: true, force: true }));

// A small PNG of one colour (sizes vary so crop and scale paths are used).
const pngCache = new Map();
async function png(w, h, color) {
  const key = `${w}x${h}${color}`;
  if (!pngCache.has(key)) pngCache.set(key, await sharp({ create: { width: w, height: h, channels: 4, background: color } }).png().toBuffer());
  return pngCache.get(key);
}
const write = (file, buf) => { fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, buf); };

// Build runs + refs for `cells` under `root`. `skip` holds the keys
// "<i>:ref|prev|cur" of inputs to leave absent; `manifestRef(sec, stem)` (when
// given) writes manifests whose browserRef.path is that string, and `noManifest`
// holds cell indexes left out of the manifests.
async function buildTree(root, cells, { prev, cur, refsDir, skip = new Set(), manifestRef = null, noManifest = new Set() }) {
  const manifests = {};
  for (const run of [prev, cur]) fs.mkdirSync(path.join(root, run, 'sections'), { recursive: true });   // an empty list still has runs
  fs.mkdirSync(refsDir, { recursive: true });   // ... and a refs dir (a missing one is refused)
  for (const [i, c] of cells.entries()) {
    const { sec, stem } = splitTest(c.test);
    const big = i % 3 === 0;   // every third picture is larger than the crop box
    if (!skip.has(`${i}:ref`)) write(path.join(refsDir, sec, `${stem}.png`), await png(big ? 500 : 60, big ? 700 : 90, '#2040c0'));
    for (const [k, run, color] of [['prev', prev, '#c02040'], ['cur', cur, '#20a040']]) {
      fs.mkdirSync(path.join(root, run, 'sections', sec), { recursive: true });
      if (!skip.has(`${i}:${k}`)) write(path.join(root, run, 'sections', sec, DIRS[c.platform], captureFileName(sec, stem)), await png(big ? 420 : 50, big ? 650 : 70, color));
      if (manifestRef && !noManifest.has(i)) {
        const m = (manifests[`${run}/${sec}`] ??= { wpt: { results: {} } });
        m.wpt.results[c.test] = { browserRef: { path: manifestRef(sec, stem) } };
      }
    }
  }
  for (const [key, m] of Object.entries(manifests)) {
    const [run, sec] = key.split('/');
    write(path.join(root, run, 'sections', sec, 'manifest.json'), JSON.stringify(m));
  }
}

// Name, width and height of every PNG in a dir, sorted by name.
async function pngInfo(dir) {
  if (!fs.existsSync(dir)) return [];
  const out = [];
  for (const f of fs.readdirSync(dir).filter((n) => n.endsWith('.png')).sort()) {
    const m = await sharp(path.join(dir, f)).metadata();
    out.push(`${f} ${m.width}x${m.height}`);
  }
  return out;
}
const runCli = (args, cwd, env = process.env) => spawnSync(process.execPath, [CLI, ...args], { cwd, env, encoding: 'utf8' });
const gitBlobSha = (buf) => crypto.createHash('sha1').update(Buffer.concat([Buffer.from(`blob ${buf.length}\0`), buf])).digest('hex');

// A scratch mirror holding a COPY of the frozen wave-52 script, so it reads
// runs and refs from the mirror and writes only where it is told (CONTRACT §2).
function makeMirror(m, { runsTarget = null, refsTarget = null } = {}) {
  const src = path.join(REPO_ROOT, GOLDENS.frozen.path);
  const buf = fs.readFileSync(src);   // a missing frozen copy FAILS: its folder is tracked
  assert.equal(gitBlobSha(buf), GOLDENS.frozen.gitBlob, 'the frozen oracle is not the recorded blob');
  write(path.join(m, GOLDENS.frozen.path), buf);
  fs.writeFileSync(path.join(m, 'package.json'), '{}\n');
  fs.symlinkSync(path.join(REPO_ROOT, 'node_modules'), path.join(m, 'node_modules'));   // sharp
  fs.mkdirSync(path.join(m, 'tools', 'titan'), { recursive: true });
  if (runsTarget) fs.symlinkSync(runsTarget, path.join(m, 'tools', 'titan', 'runs'));
  if (refsTarget) { fs.mkdirSync(path.join(m, 'tools', 'wpt'), { recursive: true }); fs.symlinkSync(refsTarget, path.join(m, 'tools', 'wpt', 'refs')); }
  return path.join(m, GOLDENS.frozen.path);
}

// Every file under a dir, relative path → bytes.
function filesUnder(dir) {
  const out = {};
  const walk = (d) => { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const p = path.join(d, e.name); if (e.isDirectory()) walk(p); else out[path.relative(dir, p)] = fs.readFileSync(p); } };
  if (fs.existsSync(dir)) walk(dir);
  return out;
}
function assertSameFiles(a, b, label) {
  assert.deepEqual(Object.keys(a).sort(), Object.keys(b).sort(), `${label}: file sets differ`);
  for (const k of Object.keys(a)) assert.ok(a[k].equals(b[k]), `${label}: ${k} differs`);
}

// Reproduce one committed index record from its tracked score JSON with a
// synthetic tree; returns { summary, outAbs }.
async function replayRecord(rec) {
  const root = tmp('rec');
  const cells = JSON.parse(fs.readFileSync(path.join(REPO_ROOT, rec.score), 'utf8'))[rec.list];
  await buildTree(path.join(root, 'runs'), cells, { prev: rec.prev, cur: rec.cur, refsDir: path.join(root, 'refs') });
  const cwd = tmp('cwd');   // the record's outDir is relative: write under a mirror cwd, never W
  const job = prepare([path.join(REPO_ROOT, rec.score), rec.list, rec.prev, rec.cur, rec.outDir, '--runs-root', path.join(root, 'runs'), '--refs', path.join(root, 'refs')], { cwd, env: {} });
  const summary = await render(job, { sharp });
  return { summary, outAbs: job.outAbs };
}

// ---------------------------------------------------------------- unit

test('lib: test names split into section and the hand-rolled capture stem', () => {
  assert.deepEqual(splitTest('css/css-flexbox/abspos/flex-001.html'), { sec: 'css-flexbox', stem: 'abspos__flex-001' });
  assert.deepEqual(splitTest('css/selectors/dir-style-02a.html'), { sec: 'selectors', stem: 'dir-style-02a' });
  assert.deepEqual(splitTest('css/a/b/c/d.htm'), { sec: 'a', stem: 'b__c__d' });
  assert.deepEqual(splitTest('css/a/x.html.html'), { sec: 'a', stem: 'x.html' }, 'only one suffix is dropped');
  assert.deepEqual(splitTest('css/a/x.xht'), { sec: 'a', stem: 'x.xht' }, 'other suffixes stay');
  assert.equal(captureFileName('css-a', 'b__c'), 'wpt__css-a__b__c.png');
});

test('lib: cells are cut into sheets of rowsPerSheet, numbered from 01', () => {
  const cells = Array.from({ length: 13 }, (_, i) => ({ i }));
  const plan = sheetPlan(cells, 6, 'movers');
  assert.deepEqual(plan.map((s) => [s.name, s.file, s.cells.length]), [['movers-01', 'movers-01.png', 6], ['movers-02', 'movers-02.png', 6], ['movers-03', 'movers-03.png', 1]]);
  assert.equal(plan[2].cells[0].i, 12);
  assert.deepEqual(sheetPlan([], 6, 'lost'), []);
  assert.equal(sheetPlan(cells, 1, 'g').length, 13);
  assert.equal(sheetPlan(cells, 13, 'g').length, 1);
  assert.equal(parseRows(undefined), 6);
  assert.equal(parseRows('4'), 4);
  for (const bad of ['0', '', 'abc', '-1', '1.5', '99999']) assert.equal(parseRows(bad), null, `rows "${bad}"`);
});

test('lib: index line, index text and summary wording', () => {
  const c = { test: 'css/a/t.html', platform: 'ios', prev: 0.9573, cur: 0.9688 };
  assert.equal(indexLine('movers', 1, 2, c), 'movers-02 row 3: css/a/t.html [ios] 0.9573 → 0.9688');
  assert.equal(indexLine('gained', 0, 0, { ...c, prev: null, cur: undefined }), 'gained-01 row 1: css/a/t.html [ios] — → —');
  assert.equal(indexLine('gained', 0, 0, { ...c, prev: 0, cur: 1 }), 'gained-01 row 1: css/a/t.html [ios] 0 → 1', 'a zero score is printed, not replaced');
  assert.equal(indexLine('lost', 0, 0, c, ['a/x.png', 'b/y.png']), 'lost-01 row 1: css/a/t.html [ios] 0.9573 → 0.9688 MISSING a/x.png MISSING b/y.png');
  assert.equal(indexText('p', 'c', []), 'columns: re-frozen ref | p | c\n\n');
  assert.equal(indexText('p', 'c', ['x', 'y']), 'columns: re-frozen ref | p | c\nx\ny\n');
  assert.equal(summaryLine(14, 6, 'out/dir'), '14 cells → 3 sheet(s) in out/dir');
  assert.equal(summaryLine(0, 6, 'd'), '0 cells → 0 sheet(s) in d');
  assert.equal(runDisplayBase('cur', false, 'tools/titan/runs'), 'tools/titan/runs/cur');
  assert.equal(runDisplayBase('cur', false, '../rr/'), '../rr/cur', 'an id prints under the root it was found in, as typed');
  assert.equal(runDisplayBase('cur/', false, 'rr'), 'rr/cur', 'an id typed with a trailing slash: no "//" (N5)');
  assert.equal(runDisplayBase('../r/cur/', true), '../r/cur', 'a path prints as typed');
  assert.equal(captureDisplayPath('tools/titan/runs/cur', 'screenshots', 's', 't'), 'tools/titan/runs/cur/sections/s/screenshots/wpt__s__t.png');
  assert.equal(captureDisplayPath('../r/cur', 'ios-screenshots', 's', 't'), '../r/cur/sections/s/ios-screenshots/wpt__s__t.png');
  const P = ['web', 'ios', 'android'];
  assert.equal(cellProblem({ test: 'css/a/t.html', platform: 'ios' }, P), null);
  assert.equal(cellProblem({ test: 'css/a/b/t.html', platform: 'web' }, P), null);
  for (const [bad, re] of [[null, /not an object/], ['css-a', /not an object/], [[], /not an object/], [{ platform: 'web' }, /no string "test"/],
    [{ test: 'solo.html', platform: 'web' }, /not <dir>\/<section>\/<name>/], [{ test: 'css//t.html', platform: 'web' }, /not <dir>/], [{ test: 'css/a/', platform: 'web' }, /not <dir>/],
    [{ test: 'css/a/t.html', platform: 'desktop' }, /platform "desktop" is not one of web, ios, android/], [{ test: 'css/a/t.html' }, /platform undefined/]]) {
    assert.match(cellProblem(bad, P) ?? 'null', re, JSON.stringify(bad));
  }
  assert.equal(refDisplayPath('refs/', 's', 't'), 'refs/s/t.png');
});

test('lib: sheet geometry is the frozen 300x460 tile, 6 px gutter, 390x600 crop', () => {
  assert.deepEqual({ ...GEOMETRY }, { tileW: 300, tileH: 460, gutter: 6, cropW: 390, cropH: 600, columns: 3 });
  assert.deepEqual(sheetSize(6), { width: 924, height: 2802 });
  assert.deepEqual(sheetSize(1), { width: 924, height: 472 });
  assert.deepEqual(tilePosition(0, 0), { left: 6, top: 6 });
  assert.deepEqual(tilePosition(2, 1), { left: 618, top: 472 });
  assert.deepEqual(cropBox(500, 700), { left: 0, top: 0, width: 390, height: 600 });
  assert.deepEqual(cropBox(50, 70), { left: 0, top: 0, width: 50, height: 70 });
});

test('CLI: manifest refs, MISSING suffixes as typed, sheets and their pixels', async () => {
  const root = tmp('unit');
  const cells = [
    { test: 'css/css-a/x/one.html', platform: 'web', prev: 0.9, cur: 0.95 },
    { test: 'css/css-a/two.htm', platform: 'ios', prev: null, cur: 0.5 },
    { test: 'css/css-b/deep/er/three.html', platform: 'android', prev: 0, cur: 1 },
    { test: 'css/css-b/four.html', platform: 'web', prev: 0.1, cur: 0.2 },
    { test: 'css/css-a/five.html', platform: 'android', prev: 0.3, cur: 0.4 },
    { test: 'css/css-b/six.html', platform: 'ios', prev: 0.5, cur: 0.6 },
    { test: 'css/css-a/seven.html', platform: 'web', prev: 0.7, cur: 0.8 },
  ];
  fs.writeFileSync(path.join(root, 'score.json'), JSON.stringify({ movers: cells, totals: {} }));
  await buildTree(path.join(root, 'runs'), cells, {
    prev: 'prev', cur: 'cur', refsDir: path.join(root, 'tree', 'tools', 'wpt', 'refs', 'r1'),
    skip: new Set(['1:ref', '2:prev', '6:cur']), noManifest: new Set([3]),
    manifestRef: (sec, stem) => `tools/wpt/refs/r1/${sec}/${stem}.png`,
  });
  // Cell 4 is known only to prevRun's manifest: its ref must still be found.
  const curManifest = path.join(root, 'runs', 'cur', 'sections', 'css-a', 'manifest.json');
  const cm = JSON.parse(fs.readFileSync(curManifest, 'utf8'));
  delete cm.wpt.results['css/css-a/five.html'];
  fs.writeFileSync(curManifest, JSON.stringify(cm));
  const r = runCli([path.join(root, 'score.json'), 'movers', 'prev', 'cur', 'sheets', '3', '--runs-root', 'runs/', '--tree-root', path.join(root, 'tree')], root, { ...process.env, TITAN_RUNS_ROOT: '', TITAN_TREE_ROOT: '' });
  assert.equal(r.status, 0, r.stderr);
  assert.equal(r.stdout, '7 cells → 3 sheet(s) in sheets\n');
  assert.equal(fs.readFileSync(path.join(root, 'sheets', 'movers-index.txt'), 'utf8'), [
    'columns: re-frozen ref | prev | cur',
    'movers-01 row 1: css/css-a/x/one.html [web] 0.9 → 0.95',
    'movers-01 row 2: css/css-a/two.htm [ios] — → 0.5 MISSING tools/wpt/refs/r1/css-a/two.png',
    'movers-01 row 3: css/css-b/deep/er/three.html [android] 0 → 1 MISSING runs/prev/sections/css-b/android-screenshots/wpt__css-b__deep__er__three.png',
    'movers-02 row 1: css/css-b/four.html [web] 0.1 → 0.2 MISSING ref (no browserRef.path for this test in the cur or prev manifest)',
    'movers-02 row 2: css/css-a/five.html [android] 0.3 → 0.4',
    'movers-02 row 3: css/css-b/six.html [ios] 0.5 → 0.6',
    'movers-03 row 1: css/css-a/seven.html [web] 0.7 → 0.8 MISSING runs/cur/sections/css-a/screenshots/wpt__css-a__seven.png',
    '',
  ].join('\n'));
  assert.deepEqual(await pngInfo(path.join(root, 'sheets')), ['movers-01.png 924x1404', 'movers-02.png 924x1404', 'movers-03.png 924x472']);
  // Pixels: the gutter is magenta; a missing input is a grey tile; a present
  // ref is its own colour in the top-left of its tile.
  const px = async (file, x, y) => [...(await sharp(file).extract({ left: x, top: y, width: 1, height: 1 }).raw().toBuffer())].slice(0, 3);
  const s1 = path.join(root, 'sheets', 'movers-01.png');
  assert.deepEqual(await px(s1, 0, 0), [255, 0, 255]);
  assert.deepEqual(await px(s1, 10, 10), [0x20, 0x40, 0xc0], 'row 1 ref tile');
  assert.deepEqual(await px(s1, 10, 6 + 466 + 4), [0x88, 0x88, 0x88], 'row 2 ref is missing → grey');
  assert.deepEqual(await px(s1, 6 + 306 + 4, 6 + 2 * 466 + 4), [0x88, 0x88, 0x88], 'row 3 prev is missing → grey');
});

test('CLI: --refs overrides the manifest and resolves against the tree root; a run typed as a path is echoed', async () => {
  const root = tmp('refs');
  const cells = [{ test: 'css/css-a/one.html', platform: 'web', prev: 0.1, cur: 0.2 }, { test: 'css/css-a/two.html', platform: 'web', prev: 0.3, cur: 0.4 }];
  fs.writeFileSync(path.join(root, 'score.json'), JSON.stringify({ gained: cells }));
  await buildTree(path.join(root, 'work', 'rr'), cells, {
    prev: 'p', cur: 'c', refsDir: path.join(root, 'tree', 'myrefs'), skip: new Set(['1:ref', '1:prev']),
    manifestRef: () => 'nowhere/never.png',   // must be ignored under --refs
  });
  const r = runCli(['../score.json', 'gained', 'rr/p', 'c', 'out-dir', '--runs-root', 'rr', '--tree-root', path.join(root, 'tree'), '--refs', 'myrefs/'], path.join(root, 'work'), { ...process.env, TITAN_RUNS_ROOT: '', TITAN_TREE_ROOT: '' });
  assert.equal(r.status, 0, r.stderr);
  assert.equal(fs.readFileSync(path.join(root, 'work', 'out-dir', 'gained-index.txt'), 'utf8'), [
    'columns: re-frozen ref | rr/p | c',
    'gained-01 row 1: css/css-a/one.html [web] 0.1 → 0.2',
    'gained-01 row 2: css/css-a/two.html [web] 0.3 → 0.4 MISSING myrefs/css-a/two.png MISSING rr/p/sections/css-a/screenshots/wpt__css-a__two.png',
    '',
  ].join('\n'));
});

test('CLI: usage refusals exit 2 and write nothing', async () => {
  const root = tmp('usage');
  const cells = [{ test: 'css/css-a/one.html', platform: 'web', prev: 0.1, cur: 0.2 }];
  fs.writeFileSync(path.join(root, 'score.json'), JSON.stringify({
    gained: cells, totals: {}, strs: ['css-a', 'css-b'], odd: [{ test: 'css/css-a/one.html', platform: 'desktop' }],
    nul: [cells[0], null], notest: [{ platform: 'web' }], oneseg: [{ test: 'solo.html', platform: 'web' }],
    'a/b': cells, '../esc': cells,
  }));
  fs.writeFileSync(path.join(root, 'bad.json'), '{not json');
  fs.writeFileSync(path.join(root, 'null.json'), 'null\n');
  fs.writeFileSync(path.join(root, 'arr.json'), '[]\n');
  fs.writeFileSync(path.join(root, 'afile'), 'hi\n');
  fs.mkdirSync(path.join(root, 'emptytree'));
  fs.mkdirSync(path.join(root, 'bothtree', 'refs'), { recursive: true });   // "refs" exists under this tree AND under the cwd
  await buildTree(path.join(root, 'runs'), cells, { prev: 'p', cur: 'c', refsDir: path.join(root, 'refs') });
  const base = ['score.json', 'gained', 'p', 'c', 'o'];
  const rr = ['--runs-root', 'runs'];
  const absRefs = ['--refs', path.join(root, 'refs')];
  // The same argv with every input in place is accepted: each refusal below
  // is caused by the one thing its case changes.
  assert.equal(prepare([...base, ...rr, ...absRefs], { cwd: root, env: {} }).cells.length, 1);
  assert.equal(prepare([...base, ...rr, '--tree-root', '.', '--refs', 'refs'], { cwd: root, env: {} }).refs.dir, path.join(root, 'refs'));
  // An absolute --refs never reads the tree root, so a missing one is no reason to refuse (N4).
  assert.equal(prepare([...base, ...rr, '--tree-root', 'nope-tree', ...absRefs], { cwd: root, env: {} }).refs.dir, path.join(root, 'refs'));
  // The cwd reached as the tree root through a symlink is the SAME dir, not an
  // ambiguous relative --refs: the realpath half of N2's exemption (verify2 minor 3).
  fs.symlinkSync(root, path.join(root, 'self'));
  assert.equal(prepare([...base, ...rr, '--tree-root', 'self', '--refs', 'refs'], { cwd: root, env: {} }).refs.dir, path.join(root, 'self', 'refs'));
  const cases = [
    [[], /expected 5 or 6 positional arguments, got 0/],
    [['score.json', 'gained', 'p', 'c'], /got 4/],
    [[...base, '6', 'extra', ...rr], /got 7/],
    [[...base, '0', ...rr], /rowsPerSheet must be a positive whole number, got "0"/],
    [[...base, 'x', ...rr], /got "x"/],
    [[...base, '--refs'], /--refs given without a value/],
    [[...base, '--runs-root', '--refs', 'r'], /--runs-root given without a value/],
    [[...base, '--bogus', ...rr], /unknown flag --bogus/],
    [[...base, '--wave', '55', ...rr], /--wave: review-sheets reads no plan/],
    [[...base, '--exp', 'e.json', ...rr], /--exp: review-sheets reads no plan/],
    [['bad.json', 'gained', 'p', 'c', 'o', ...rr], /cannot read score record bad.json/],
    [['nope.json', 'gained', 'p', 'c', 'o', ...rr], /cannot read score record nope.json/],
    [['score.json', 'totals', 'p', 'c', 'o', ...rr], /^no list "totals" in score\.json$/],
    [['score.json', 'gained', 'p', 'nope', 'o', ...rr], /no run dir with sections\/ for "nope"/],
    // malformed score records and entries (S3, S4): named, never drawn
    [['null.json', 'gained', 'p', 'c', 'o', ...rr], /^score record null\.json is not a JSON object$/],
    [['arr.json', 'gained', 'p', 'c', 'o', ...rr], /^score record arr\.json is not a JSON object$/],
    [['score.json', 'strs', 'p', 'c', 'o', ...rr, ...absRefs], /^strs\[0\] in score\.json is not a \{test, platform\} cell: not an object$/],
    [['score.json', 'odd', 'p', 'c', 'o', ...rr, ...absRefs], /^odd\[0\] .* platform "desktop" is not one of web, ios, android$/],
    [['score.json', 'nul', 'p', 'c', 'o', ...rr, ...absRefs], /^nul\[1\] .* not an object$/],
    [['score.json', 'notest', 'p', 'c', 'o', ...rr, ...absRefs], /^notest\[0\] .* no string "test"$/],
    [['score.json', 'oneseg', 'p', 'c', 'o', ...rr, ...absRefs], /^oneseg\[0\] .* test "solo\.html" is not/],
    // an empty run argument, even from a cwd that is a run dir (S6)
    [['score.json', 'gained', '', 'c', 'o', ...rr, ...absRefs], /^empty run argument/, path.join(root, 'runs', 'p')],
    [['score.json', 'gained', 'p', '', 'o', ...rr, ...absRefs], /^empty run argument/],
    // a tree root or refs dir that does not exist (S1, S2)
    [[...base, ...rr, '--tree-root', 'nope-tree'], /^tree root .*nope-tree \(from --tree-root nope-tree\) is not a directory$/],
    [[...base, ...rr, '--tree-root', '.'], /^no refs tree: .*tools\/wpt\/refs is not a directory \(tree root from --tree-root \.\)/],
    [[...base, ...rr, '--refs', path.join(root, 'nope-abs')], /^--refs .*nope-abs: .*nope-abs is not a directory/],
    [[...base, ...rr, '--tree-root', 'emptytree', '--refs', 'refs'], /^--refs refs: .*emptytree\/refs is not a directory .*; .*\/refs exists too — a relative --refs resolves against the tree root/],
    // ... and when it exists under BOTH roots, as two different dirs (N2)
    [[...base, ...rr, '--tree-root', 'bothtree', '--refs', 'refs'], /^--refs refs: resolves to .*bothtree\/refs \(tree root .*bothtree, from --tree-root bothtree\); .*\/refs exists too — /],
    // where the tree root came from, when no --tree-root was typed (N4)
    [[...base, ...rr], /^tree root .*nope-env \(from \$TITAN_TREE_ROOT\) is not a directory$/, root, { env: { TITAN_TREE_ROOT: path.join(root, 'nope-env') }, ownRoot: path.join(root, 'emptytree') }],
    [[...base, ...rr], /^no refs tree: .*emptytree\/tools\/wpt\/refs is not a directory \(tree root from this tree\)/, root, { ownRoot: path.join(root, 'emptytree') }],
    // a list name that is not one plain file name: it would write outside the out dir (N1)
    [['score.json', 'a/b', 'p', 'c', 'o', ...rr, ...absRefs], /^list name "a\/b" is not a plain file name/],
    [['score.json', '../esc', 'p', 'c', 'o', ...rr, ...absRefs], /^list name "\.\.\/esc" is not a plain file name/],
    // an outDir that is a file (S4)
    [['score.json', 'gained', 'p', 'c', 'afile', ...rr, ...absRefs], /^outDir afile exists and is not a directory$/],
  ];
  // No case may depend on which runs the checkout holds (the campaign tree
  // holds many): this tree's own runs root is an empty scratch dir.
  const noOwnRuns = path.join(root, 'no-own-runs');
  for (const [argv, re, cwd = root, opts = {}] of cases) {
    const rel = path.relative(cwd, root);   // the argv's relative paths are written from root
    const fixed = cwd === root ? argv : argv.map((a) => (['score.json', 'runs'].includes(a) ? path.join(rel, a) : a));
    assert.throws(() => prepare(fixed, { cwd, env: {}, ownRunsRoot: noOwnRuns, ...opts }), (e) => e.name === 'UsageError' && re.test(e.message), `argv ${JSON.stringify(argv)}`);
  }
  // Through the real CLI: exit 2, usage + REFUSED on stderr, no out dir.
  const r = runCli(['score.json', 'gained', 'missing-run', 'c', 'o', ...rr], root, { ...process.env, TITAN_RUNS_ROOT: '' });
  assert.equal(r.status, 2);
  assert.equal(r.stdout, '');
  assert.ok(r.stderr.startsWith(`${USAGE}\n  REFUSED — no run dir with sections/ for "missing-run"`), r.stderr);
  assert.equal(fs.existsSync(path.join(root, 'o')), false, 'nothing written on a refusal');
  // A failure no check foresaw (here: the out dir's parent is a file, found
  // only when render writes) is exit 2 with ONE line, never a stack or exit 1.
  const w = runCli(['score.json', 'gained', 'p', 'c', 'afile/sub', ...rr, ...absRefs], root, { ...process.env, TITAN_RUNS_ROOT: '', TITAN_DEBUG: '' });
  assert.equal(w.status, 2, w.stderr);
  assert.match(w.stderr, /^REFUSED — could not finish: Error: ENOTDIR[^\n]*\n$/, 'one line on stderr');
});

test('CLI: a broken input found while reading (undecodable picture, unparseable manifest) → exit 2, file named, nothing written', async () => {
  const root = tmp('broken');
  const cells = [{ test: 'css/css-a/one.html', platform: 'web', prev: 0.1, cur: 0.2 }];
  fs.writeFileSync(path.join(root, 'score.json'), JSON.stringify({ gained: cells }));
  await buildTree(path.join(root, 'runs'), cells, { prev: 'p', cur: 'c', refsDir: path.join(root, 'tools', 'wpt', 'refs', 'r'), manifestRef: (sec, stem) => `tools/wpt/refs/r/${sec}/${stem}.png` });
  const env = { ...process.env, TITAN_RUNS_ROOT: '', TITAN_TREE_ROOT: '' };
  const args = (out) => ['score.json', 'gained', 'p', 'c', out, '--runs-root', 'runs', '--tree-root', '.'];
  assert.equal(runCli(args('ok'), root, env).status, 0, 'the intact tree renders');
  // A zero-byte capture: refused naming the file, before the out dir exists.
  const cap = path.join(root, 'runs', 'c', 'sections', 'css-a', 'screenshots', 'wpt__css-a__one.png');
  const good = fs.readFileSync(cap);
  fs.writeFileSync(cap, '');
  const r1 = runCli(args('o1'), root, env);
  assert.equal(r1.status, 2, r1.stderr);
  // (the child's cwd is the realpath, so the tmp prefix may read /private/var)
  const tail = path.join(path.basename(tmpRoot), path.basename(root));
  assert.ok(r1.stderr.startsWith(`${USAGE}\n  REFUSED — cannot decode picture `), r1.stderr);
  assert.ok(r1.stderr.includes(`${path.join(tail, 'runs', 'c', 'sections', 'css-a', 'screenshots', 'wpt__css-a__one.png')}: `), r1.stderr);
  assert.equal(fs.existsSync(path.join(root, 'o1')), false, 'nothing written');
  fs.writeFileSync(cap, good);
  // An unparseable manifest is reported as such, never as "no browserRef.path".
  const man = path.join(root, 'runs', 'c', 'sections', 'css-a', 'manifest.json');
  fs.writeFileSync(man, '{broken');
  const r2 = runCli(args('o2'), root, env);
  assert.equal(r2.status, 2, r2.stderr);
  assert.ok(r2.stderr.startsWith(`${USAGE}\n  REFUSED — cannot parse manifest `), r2.stderr);
  assert.ok(r2.stderr.includes(`${path.join(tail, 'runs', 'c', 'sections', 'css-a', 'manifest.json')}: `), r2.stderr);
  assert.equal(fs.existsSync(path.join(root, 'o2')), false, 'nothing written');
  // A manifest that cannot be READ (here a directory in its place) is named
  // as a read failure, not a parse failure (verify2 minor 5).
  fs.rmSync(man);
  fs.mkdirSync(man);
  const r3 = runCli(args('o3'), root, env);
  assert.equal(r3.status, 2, r3.stderr);
  assert.ok(r3.stderr.startsWith(`${USAGE}\n  REFUSED — cannot read manifest `), r3.stderr);
  assert.ok(r3.stderr.includes(`${path.join(tail, 'runs', 'c', 'sections', 'css-a', 'manifest.json')}: `), r3.stderr);
  assert.equal(fs.existsSync(path.join(root, 'o3')), false, 'nothing written');
});

test('CLI: curRun\'s manifest ref wins over prevRun\'s; relative runs and --tree-root resolve against the given cwd', async () => {
  const root = tmp('curfirst');
  const work = path.join(root, 'work');
  const cells = [{ test: 'css/css-a/one.html', platform: 'web', prev: 0.1, cur: 0.2 }];
  fs.writeFileSync(path.join(root, 'score.json'), JSON.stringify({ gained: cells }));
  await buildTree(path.join(work, 'rr'), cells, { prev: 'p', cur: 'c', refsDir: path.join(work, 'tree', 'tools', 'wpt', 'refs', 'old') });
  // The two runs were scored against different refs revisions: prev's
  // manifest names the old picture (blue, from buildTree), cur's a new one.
  write(path.join(work, 'tree', 'tools', 'wpt', 'refs', 'new', 'css-a', 'one.png'), await png(60, 90, '#e0c020'));
  const man = (run, rev) => write(path.join(work, 'rr', run, 'sections', 'css-a', 'manifest.json'),
    JSON.stringify({ wpt: { results: { 'css/css-a/one.html': { browserRef: { path: `tools/wpt/refs/${rev}/css-a/one.png` } } } } }));
  man('p', 'old'); man('c', 'new');
  assert.notEqual(path.resolve(process.cwd()), work, 'the cwd option must differ from the process cwd');
  const argv = (out) => ['../score.json', 'gained', 'rr/p', 'c', out, '--runs-root', 'rr', '--tree-root', 'tree'];
  const job = prepare(argv('o'), { cwd: work, env: {} });
  assert.equal(job.treeRoot, path.join(work, 'tree'), '--tree-root is relative to the given cwd');
  assert.deepEqual([job.prev.dir, job.prev.asPath, job.prev.base], [path.join(work, 'rr', 'p'), true, 'rr/p'], 'a run path is relative to the given cwd');
  assert.deepEqual([job.cur.dir, job.cur.asPath, job.cur.base], [path.join(work, 'rr', 'c'), false, 'rr/c'], 'an id prints under the runs root as typed');
  const viaEnv = prepare(['../score.json', 'gained', 'p', 'c', 'o', '--tree-root', 'tree'], { cwd: work, env: { TITAN_RUNS_ROOT: path.join(work, 'rr') }, ownRunsRoot: path.join(work, 'no-own-runs') });
  assert.equal(viaEnv.cur.base, path.join(work, 'rr', 'c'), 'an id found through $TITAN_RUNS_ROOT prints under that root');
  // An id found under this tree's own runs root prints as tools/titan/runs/<id> (verify2 minor 2).
  const viaOwn = prepare(['../score.json', 'gained', 'p', 'c', 'o', '--tree-root', 'tree'], { cwd: work, env: {}, ownRunsRoot: path.join(work, 'rr') });
  assert.equal(viaOwn.cur.base, 'tools/titan/runs/c', 'an id found under the own runs root prints as tools/titan/runs');
  // An id no root explains — a run dir relative to the PROCESS cwd, which only
  // a library caller passing another cwd can hit — prints as the absolute dir
  // (verify2 minor 4). prepare is synchronous, so the chdir cannot leak.
  const before = process.cwd();
  process.chdir(path.join(work, 'rr'));
  let stray;
  try {
    stray = prepare([path.join(root, 'score.json'), 'gained', 'p', 'c', 'o', '--tree-root', path.join(work, 'tree')], { cwd: root, env: {}, ownRunsRoot: path.join(work, 'no-own-runs') });
  } finally { process.chdir(before); }
  assert.equal(stray.cur.asPath, false, 'not a path under the cwd option');
  assert.equal(stray.cur.base, fs.realpathSync(path.join(work, 'rr', 'c')), 'no root explains the match: the absolute dir');
  assert.equal(await render(job, { sharp }), '1 cells → 1 sheet(s) in o');
  assert.equal(fs.readFileSync(path.join(work, 'o', 'gained-index.txt'), 'utf8'), 'columns: re-frozen ref | rr/p | c\ngained-01 row 1: css/css-a/one.html [web] 0.1 → 0.2\n');
  const [r, g, b] = [...(await sharp(path.join(work, 'o', 'gained-01.png')).extract({ left: 10, top: 10, width: 1, height: 1 }).raw().toBuffer())];
  assert.deepEqual([r, g, b], [0xe0, 0xc0, 0x20], 'the ref tile is the picture cur was scored against');
  // cur's ref is gone from disk: still cur's path, reported MISSING — never
  // prev's older picture standing in for it.
  fs.rmSync(path.join(work, 'tree', 'tools', 'wpt', 'refs', 'new'), { recursive: true });
  await render(prepare(argv('o2'), { cwd: work, env: {} }), { sharp });
  assert.equal(fs.readFileSync(path.join(work, 'o2', 'gained-index.txt'), 'utf8'), 'columns: re-frozen ref | rr/p | c\ngained-01 row 1: css/css-a/one.html [web] 0.1 → 0.2 MISSING tools/wpt/refs/new/css-a/one.png\n');
  // cur has no manifest file at all: that is normal (not a broken input), and
  // prev's ref is used — blue, no MISSING (N4).
  fs.rmSync(path.join(work, 'rr', 'c', 'sections', 'css-a', 'manifest.json'));
  await render(prepare(argv('o3'), { cwd: work, env: {} }), { sharp });
  assert.equal(fs.readFileSync(path.join(work, 'o3', 'gained-index.txt'), 'utf8'), 'columns: re-frozen ref | rr/p | c\ngained-01 row 1: css/css-a/one.html [web] 0.1 → 0.2\n');
  const old = [...(await sharp(path.join(work, 'o3', 'gained-01.png')).extract({ left: 10, top: 10, width: 1, height: 1 }).raw().toBuffer())].slice(0, 3);
  assert.deepEqual(old, [0x20, 0x40, 0xc0], 'prev\'s ref when cur has no manifest');
});

test('CLI: launched through a symlink with no arguments → exit 2 and the usage line', () => {
  const link = path.join(tmp('link'), 'rs-link.mjs');
  fs.symlinkSync(CLI, link);
  const r = spawnSync(process.execPath, [link], { encoding: 'utf8' });
  assert.equal(r.status, 2, 'the main guard must fire under a symlinked temp path');
  assert.ok(r.stderr.startsWith(`${USAGE}\n`), r.stderr);
});

// ---------------------------------------------------------------- committed-record goldens (CI)

test('committed-record golden: wave-55 final index files + stdout lines + PNG count/size', async () => {
  const sr = GOLDENS.stdoutRecord;
  const recordFile = path.join(REPO_ROOT, sr.file);
  const recordText = fs.readFileSync(recordFile, 'utf8');
  assert.equal(crypto.createHash('sha256').update(recordText).digest('hex'), sr.sha256, `${sr.file} changed`);
  const wantStdout = recordText.split('\n').slice(sr.lines[0] - 1, sr.lines[1]);
  const got = [];
  for (const i of sr.recordsIndexes) {
    const rec = GOLDENS.records[i];
    const { summary, outAbs } = await replayRecord(rec);
    got.push(summary);
    assert.equal(fs.readFileSync(path.join(outAbs, `${rec.list}-index.txt`), 'utf8'), fs.readFileSync(path.join(REPO_ROOT, rec.index), 'utf8'), rec.index);
    assert.deepEqual(await pngInfo(outAbs), await pngInfo(path.join(REPO_ROOT, rec.outDir)), `${rec.outDir}: PNG count/size`);
  }
  assert.deepEqual(got, wantStdout);
});

test('committed-record golden: the other fifteen index records (waves 53-55) + PNG count/size', async () => {
  const skip = new Set(GOLDENS.stdoutRecord.recordsIndexes);
  let n = 0;
  for (const [i, rec] of GOLDENS.records.entries()) {
    if (skip.has(i)) continue;
    const want = fs.readFileSync(path.join(REPO_ROOT, rec.index));   // missing → FAIL (folders are tracked)
    assert.equal(crypto.createHash('sha256').update(want).digest('hex'), rec.sha256, `${rec.index} changed`);
    const { outAbs } = await replayRecord(rec);
    assert.ok(fs.readFileSync(path.join(outAbs, `${rec.list}-index.txt`)).equals(want), `${rec.index} differs`);
    assert.deepEqual(await pngInfo(outAbs), await pngInfo(path.join(REPO_ROOT, rec.outDir)), `${rec.outDir}: PNG count/size`);
    n++;
  }
  assert.equal(n, 15);
});

// ---------------------------------------------------------------- differential (CI)

test('differential: frozen wave-52 copy vs shared CLI on one synthetic tree — stdout, index, PNG bytes', async () => {
  const m = tmp('mirror');
  const frozen = makeMirror(m);
  const cells = [
    { test: 'css/css-a/x/one.html', platform: 'web', prev: 0.9, cur: 0.95 },
    { test: 'css/css-a/two.htm', platform: 'ios', prev: null, cur: 0.5 },
    { test: 'css/css-b/deep/er/three.html', platform: 'android', prev: 0, cur: 1 },
    { test: 'css/css-b/four.html', platform: 'web', prev: 0.1, cur: 0.2 },
    { test: 'css/css-a/five.html', platform: 'android', prev: 0.3, cur: 0.4 },
    { test: 'css/css-b/six.html', platform: 'ios', prev: 0.5, cur: 0.6 },
    { test: 'css/css-a/seven.html', platform: 'web', prev: 0.7, cur: 0.8 },
  ];
  const score = path.join(m, 'score.json');
  fs.writeFileSync(score, JSON.stringify({ movers: cells, gained: cells.slice(0, 1), lost: [] }));
  await buildTree(path.join(m, 'tools', 'titan', 'runs'), cells, {
    prev: 'prev', cur: 'cur', refsDir: path.join(m, GOLDENS.frozen.refsDir),
    skip: new Set(['1:ref', '2:prev', '6:cur']), manifestRef: (sec, stem) => `${GOLDENS.frozen.refsDir}/${sec}/${stem}.png`,
  });
  // The shared CLI runs from the mirror root with the runs root typed as
  // tools/titan/runs, so a MISSING capture prints under the root it was
  // looked for in — the same text the frozen copy prints relative to its repo.
  for (const list of ['movers', 'gained', 'lost']) {
    const outDir = `sheets/${list}`;
    const a = tmp('frozen-cwd'), b = m;
    const fr = spawnSync(process.execPath, [frozen, score, list, 'prev', 'cur', outDir, '4'], { cwd: a, encoding: 'utf8' });
    const sh = runCli([score, list, 'prev', 'cur', outDir, '4', '--runs-root', 'tools/titan/runs', '--tree-root', m], b, { ...process.env, TITAN_RUNS_ROOT: '', TITAN_TREE_ROOT: '' });
    assert.equal(fr.status, 0, fr.stderr);
    assert.equal(sh.status, 0, sh.stderr);
    assert.equal(sh.stdout, fr.stdout, `${list}: stdout`);
    assertSameFiles(filesUnder(path.join(b, 'sheets', list)), filesUnder(path.join(a, 'sheets', list)), list);
  }
  assert.match(fs.readFileSync(path.join(m, 'sheets', 'movers', 'movers-index.txt'), 'utf8'), / MISSING tools\/titan\/runs\/prev\/sections\/css-b\/android-screenshots\//, 'the differential covers a MISSING capture');
});

// ---------------------------------------------------------------- local-run goldens

test('local-run golden: wave-55 final on the real runs and refs — index + stdout identical, PNG count/size', async (t) => {
  const [openId, finalId] = GOLDENS.runs;
  const source = 'tools/titan/fixtures/review-sheets/goldens.json';
  const openDir = localRunOrSkip(t, openId, { source }); if (!openDir) return;
  const finalDir = localRunOrSkip(t, finalId, { source }); if (!finalDir) return;
  const tree = localTreeOrSkip(t); if (!tree) return;
  const sr = GOLDENS.stdoutRecord;
  const want = fs.readFileSync(path.join(REPO_ROOT, sr.file), 'utf8').split('\n').slice(sr.lines[0] - 1, sr.lines[1]);
  const cwd = tmp('local');
  const got = [];
  for (const i of GOLDENS.localGolden.recordsIndexes) {
    const rec = GOLDENS.records[i];
    assert.equal(rec.prev, openId); assert.equal(rec.cur, finalId);
    const job = prepare([path.join(REPO_ROOT, rec.score), rec.list, rec.prev, rec.cur, rec.outDir, '--runs-root', path.dirname(finalDir), '--tree-root', tree], { cwd, env: {} });
    assert.equal(job.prev.dir, openDir);
    got.push(await render(job, { sharp }));
    assert.equal(fs.readFileSync(path.join(job.outAbs, `${rec.list}-index.txt`), 'utf8'), fs.readFileSync(path.join(REPO_ROOT, rec.index), 'utf8'), rec.index);
    assert.deepEqual(await pngInfo(job.outAbs), await pngInfo(path.join(REPO_ROOT, rec.outDir)), `${rec.outDir}: PNG count/size`);
  }
  assert.deepEqual(got, want);
});

test('local differential: frozen copy vs shared CLI on the real wave-55 runs — every output byte', async (t) => {
  const [openId, finalId] = GOLDENS.runs;
  const source = 'tools/titan/fixtures/review-sheets/goldens.json';
  if (!localRunOrSkip(t, openId, { source })) return;
  const finalDir = localRunOrSkip(t, finalId, { source }); if (!finalDir) return;
  const tree = localTreeOrSkip(t); if (!tree) return;
  const frozen = makeMirror(tmp('lmirror'), { runsTarget: path.dirname(finalDir), refsTarget: path.join(tree, 'tools', 'wpt', 'refs') });
  for (const i of GOLDENS.localGolden.recordsIndexes) {
    const rec = GOLDENS.records[i];
    const score = path.join(REPO_ROOT, rec.score);
    const a = tmp('lf'), b = tmp('ls');
    const fr = spawnSync(process.execPath, [frozen, score, rec.list, rec.prev, rec.cur, rec.outDir], { cwd: a, encoding: 'utf8' });
    const sh = runCli([score, rec.list, rec.prev, rec.cur, rec.outDir, '--runs-root', path.dirname(finalDir), '--tree-root', tree], b);
    assert.equal(fr.status, 0, fr.stderr); assert.equal(sh.status, 0, sh.stderr);
    assert.equal(sh.stdout, fr.stdout);
    assertSameFiles(filesUnder(path.join(b, rec.outDir)), filesUnder(path.join(a, rec.outDir)), rec.outDir);
  }
});

// ---------------------------------------------------------------- forward use + hygiene

test('forward use: a wave that does not exist (97), end to end, no per-wave path needed', async () => {
  const root = tmp('fwd');
  const open = 'wave97-open', fin = 'wave97-final';
  const cells = [{ test: 'css/css-z/a.html', platform: 'android', prev: 0.94, cur: 0.99 }];
  const scoreFile = path.join(root, 'wave97-gate', 'score-final.json');
  write(scoreFile, JSON.stringify({ prev: open, cur: fin, gained: cells }));
  await buildTree(path.join(root, 'r'), cells, { prev: open, cur: fin, refsDir: path.join(root, 't', 'tools', 'wpt', 'refs', 'r97'), manifestRef: (s, st) => `tools/wpt/refs/r97/${s}/${st}.png` });
  // The synthetic runs and tree are passed EXPLICITLY: the env vars are only
  // a fallback, so in a checkout that holds its own tools/wpt/refs (the
  // campaign tree) $TITAN_TREE_ROOT would lose to that tree (verify2 X1).
  // The env vars are blanked so nothing ambient can stand in for the flags.
  const env = { ...process.env, TITAN_RUNS_ROOT: '', TITAN_TREE_ROOT: '' };
  const roots = ['--runs-root', path.join(root, 'r'), '--tree-root', path.join(root, 't')];
  const r = runCli([scoreFile, 'gained', open, fin, 'wave97-gate/sheets-gained', ...roots], root, env);
  assert.equal(r.status, 0, r.stderr);
  assert.equal(r.stdout, '1 cells → 1 sheet(s) in wave97-gate/sheets-gained\n');
  assert.equal(fs.readFileSync(path.join(root, 'wave97-gate', 'sheets-gained', 'gained-index.txt'), 'utf8'),
    `columns: re-frozen ref | ${open} | ${fin}\ngained-01 row 1: css/css-z/a.html [android] 0.94 → 0.99\n`);
  assert.deepEqual(await pngInfo(path.join(root, 'wave97-gate', 'sheets-gained')), ['gained-01.png 924x472']);
  const w = runCli([scoreFile, 'gained', open, fin, 'x', '--wave', '97', ...roots], root, env);
  assert.equal(w.status, 2, 'a plan flag is refused, never silently used');
});

// Code lines only: a comment line is "//…" or " *…" after trimming.
const codeLines = (file) => fs.readFileSync(file, 'utf8').split('\n').map((l, i) => [i + 1, l]).filter(([, l]) => { const s = l.trim(); return s && !s.startsWith('//') && !s.startsWith('*') && !s.startsWith('/*'); });

test('no wave literal on a code line of either tool file', () => {
  for (const file of [CLI, LIB]) {
    const hits = codeLines(file).filter(([, l]) => /wave[0-9]{2}/.test(l));
    assert.deepEqual(hits, [], `${path.basename(file)}: wave literal on a code line`);
  }
});

test('pure library: no import, no process, no console', () => {
  const bad = codeLines(LIB).filter(([, l]) => /\bimport\b|\bprocess\.|\bconsole\.|\brequire\(/.test(l));
  assert.deepEqual(bad, []);
});
