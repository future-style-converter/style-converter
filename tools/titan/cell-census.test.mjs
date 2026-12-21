// tools/titan/cell-census.test.mjs — pins for the shared per-cell censuses.
//
// What is pinned, and why each kind exists:
//   - unit (1-6): the frame-ink rules as pure functions (frozen constants,
//     stem, frame counts at the tolerance boundary, class precedence, report
//     and JSON text, verdict) and the red-square summary line.
//   - CLI (7-13): the realpath main guard through a symlink, every argv and
//     input refusal (exit 2, one stderr line, nothing written), and both
//     modes end to end on synthetic run trees built in os.tmpdir().
//   - differential (14, 15, CI): the frozen copies — tools/titan/red-square-
//     census.mjs's CLI and the wave-52 frame-ink census — run from a scratch
//     mirror and the shared CLI on the same synthetic tree: stdout, --json
//     bytes and exit code identical.
//   - local-run golden (16, 17): the committed red-square records of the
//     wave-54 and wave-55 finals reproduced byte for byte; the frozen
//     frame-ink census vs the shared one on the real wave-55 final. Run ids
//     come from fixtures/census/goldens.json.
//   - forward use and hygiene (18, 19).
//   - skeptic round (20-24): nothing judged is refused (no cell compared, a
//     ref not readable, no scored cell), a wrong-shaped manifest is refused,
//     --json never lands in the run dir or a refs tree, a stdout that cannot
//     be written is exit 2, and red-square without pngjs is exit 2.
//   - round 3 (25): every run score-gate.mjs loadRun reads is read by the
//     three modes too, with the same cells (the shapes real writers produce:
//     `diffs: null`, a stray .DS_Store under sections/); what is refused
//     beyond loadRun is a named list.
// The test list is static: every test() below is registered at import time.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawn, spawnSync } from 'node:child_process';
import { PNG } from 'pngjs';
import { REPO_ROOT, TITAN_DIR } from './gate-common.mjs';
import { localRunOrSkip, localTreeOrSkip } from './gate-testkit.mjs';
import { RED_SQUARE_PREDICATE } from './red-square-census.mjs';
import { writeOutput, checkRun, main as docAudit } from './doc-audit.mjs';
import { loadRun } from './score-gate.mjs';
import {
  USAGE, FRAME_INK, frameStem, frameCounts, frameClass, frameReport, frameJson, frameVerdict, redSquareLine, prepare,
} from './cell-census.mjs';

const CLI = path.join(TITAN_DIR, 'cell-census.mjs');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(TITAN_DIR, 'fixtures', 'census', 'goldens.json'), 'utf8'));
const SOURCE = 'tools/titan/fixtures/census/goldens.json';
const DIRS = { web: 'screenshots', ios: 'ios-screenshots', android: 'android-screenshots' };
// Real path: os.tmpdir() is a symlink on macOS and node prints real paths.
const tmpRoot = fs.realpathSync(fs.mkdtempSync(path.join(os.tmpdir(), 'cell-census-')));
let tmpN = 0;
const tmp = (label) => { const d = path.join(tmpRoot, `${label}-${tmpN++}`); fs.mkdirSync(d, { recursive: true }); return d; };
after(() => fs.rmSync(tmpRoot, { recursive: true, force: true }));
const write = (file, buf) => { fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, buf); };
const NOENV = { ...process.env, TITAN_RUNS_ROOT: '', TITAN_TREE_ROOT: '' };
const run = (args, cwd, env = NOENV) => spawnSync(process.execPath, [CLI, ...args], { cwd, env, encoding: 'utf8' });
const gitBlob = (buf) => crypto.createHash('sha1').update(Buffer.concat([Buffer.from(`blob ${buf.length}\0`), buf])).digest('hex');

// An RGBA PNG: white opaque, with `ink` pixels [x, y, [r, g, b, a]] painted.
function png(w, h, ink = []) {
  const p = new PNG({ width: w, height: h });
  p.data.fill(255);
  for (const [x, y, c] of ink) { const i = (y * w + x) * 4; for (let k = 0; k < 4; k++) p.data[i + k] = c[k]; }
  return PNG.sync.write(p);
}
const raw = (w, h, ink = []) => { const p = PNG.sync.read(png(w, h, ink)); return { data: p.data, info: { width: w, height: h } }; };
const RED = [255, 0, 0, 255];

// A run tree: cells [{ sec, name, platform, ssim, pass, excluded, cap, ref }]
// where cap / ref are PNG buffers (or null = absent). Writes manifests (with
// browserRef.path = <refsRel>/<sec>/<stem>.png when refsRel is given), the
// captures under <runsRoot>/<run>, and the refs under <treeRoot>/<refsRel>.
function buildRun(runsRoot, runId, treeRoot, refsRel, cells) {
  const manifests = {};
  for (const c of cells) {
    const test = `css/${c.sec}/${c.name}`;
    const stem = frameStem(test);
    const m = (manifests[c.sec] ??= { wpt: { results: {} } });
    const r = (m.wpt.results[test] ??= { browserRef: { diffs: {} } });
    if (refsRel) r.browserRef.path = `${refsRel}/${c.sec}/${stem}.png`;
    r.browserRef.diffs[`${c.platform}-ref`] = { ssim: c.ssim, wptPass: c.pass, ...(c.excluded ? { scoreExcluded: true } : {}) };
    if (c.cap) write(path.join(runsRoot, runId, 'sections', c.sec, DIRS[c.platform], `wpt__${c.sec}__${stem}.png`), c.cap);
    if (c.ref && refsRel) write(path.join(treeRoot, refsRel, c.sec, `${stem}.png`), c.ref);
  }
  for (const [sec, m] of Object.entries(manifests)) write(path.join(runsRoot, runId, 'sections', sec, 'manifest.json'), JSON.stringify(m));
  return path.join(runsRoot, runId);
}

// ---------------------------------------------------------------- unit

test('frozen constants: frame-ink PAD/TOL/classes/tripwire/cap, and red-square uses the shared predicate', () => {
  assert.ok(Object.isFrozen(FRAME_INK));
  assert.equal(FRAME_INK.pad, 16);
  assert.equal(FRAME_INK.tol, 8);
  assert.deepEqual([...FRAME_INK.classes], ['clean-frame', 'overrun-right', 'overrun-left', 'overrun-top', 'mixed', 'frame-colour(all-sides)']);
  assert.deepEqual([...FRAME_INK.tripwire], ['overrun-right', 'overrun-left']);
  assert.equal(FRAME_INK.listMax, 40);
  assert.equal(RED_SQUARE_PREDICATE.capMinPct, 0.5);
  assert.match(redSquareLine('x', { scoredCells: 0, passing: { total: 0, web: 0, ios: 0, android: 0, tests: 0 }, failing: { total: 0, web: 0, ios: 0, android: 0, tests: 0 } }, RED_SQUARE_PREDICATE), /cap>0\.5%, ref<=0%\n$/);
});

test('frameStem: the frozen derivation (section dropped, path joined by __, .html/.htm dropped)', () => {
  assert.equal(frameStem('css/css-a/x/y/one.html'), 'x__y__one');
  assert.equal(frameStem('css/css-a/two.htm'), 'two');
  assert.equal(frameStem('css/css-a/three.xht'), 'three.xht');
  assert.equal(frameStem('css/css-a/four.html.html'), 'four.html');
});

test('frameCounts: tolerance boundary, alpha counts, width mismatch skipped, height mismatch over shared rows', () => {
  const ref = raw(40, 40);
  assert.deepEqual(frameCounts(raw(40, 40), ref), { left: 0, right: 0, top: 0 });
  assert.deepEqual(frameCounts(raw(40, 40, [[2, 20, [247, 255, 255, 255]]]), ref), { left: 0, right: 0, top: 0 }, 'a delta of 8 is within tolerance');
  assert.deepEqual(frameCounts(raw(40, 40, [[2, 20, [246, 255, 255, 255]]]), ref), { left: 1, right: 0, top: 0 }, 'a delta of 9 differs');
  assert.deepEqual(frameCounts(raw(40, 40, [[39, 20, [255, 255, 255, 200]]]), ref), { left: 0, right: 1, top: 0 }, 'alpha is a channel');
  assert.deepEqual(frameCounts(raw(40, 40, [[20, 15, RED], [20, 16, RED]]), ref), { left: 0, right: 0, top: 1 }, 'top is rows 0..15');
  assert.deepEqual(frameCounts(raw(40, 40, [[16, 20, RED], [23, 20, RED]]), ref), { left: 0, right: 0, top: 0 }, 'columns 16..23 are body');
  assert.deepEqual(frameCounts(raw(40, 40, [[24, 20, RED], [15, 20, RED]]), ref), { left: 1, right: 1, top: 0 }, 'x=24 is W-16, x=15 is the last left column');
  assert.equal(frameCounts(raw(41, 40), ref), null, 'width mismatch is skipped');
  assert.deepEqual(frameCounts(raw(40, 50, [[2, 45, RED]]), ref), { left: 0, right: 0, top: 0 }, 'rows past the shorter image are not compared');
  assert.deepEqual(frameCounts(raw(40, 10, [[2, 5, RED]]), raw(40, 40)), { left: 1, right: 0, top: 1 }, 'a 10-row capture still has a top frame');
});

test('frameClass: every class and the frozen precedence', () => {
  assert.equal(frameClass({ left: 0, right: 0, top: 0 }), 'clean-frame');
  assert.equal(frameClass({ left: 0, right: 3, top: 0 }), 'overrun-right');
  assert.equal(frameClass({ left: 3, right: 0, top: 0 }), 'overrun-left');
  assert.equal(frameClass({ left: 0, right: 0, top: 3 }), 'overrun-top');
  assert.equal(frameClass({ left: 1, right: 1, top: 1 }), 'frame-colour(all-sides)');
  assert.equal(frameClass({ left: 1, right: 1, top: 0 }), 'mixed');
  assert.equal(frameClass({ left: 1, right: 0, top: 1 }), 'mixed');
  assert.equal(frameClass({ left: 0, right: 1, top: 1 }), 'mixed');
});

test('frameReport / frameJson / frameVerdict: text pinned, 40-row cap per tripwire class, top rows not listed', () => {
  const rows = [];
  for (let i = 0; i < 41; i++) rows.push({ sec: 's', test: `css/s/r${i}.html`, platform: 'web', class: 'overrun-right', left: 0, right: 2, top: 0, ssim: 0.5, pass: false });
  rows.push({ sec: 's', test: 'css/s/l.html', platform: 'android', class: 'overrun-left', left: 1, right: 0, top: 0, ssim: 0.9981, pass: true });
  rows.push({ sec: 's', test: 'css/s/t.html', platform: 'ios', class: 'overrun-top', left: 0, right: 0, top: 9, ssim: 1, pass: true });
  const counts = { 'overrun-right': 41, 'overrun-left': 1, 'overrun-top': 1 };
  const text = frameReport({ run: 'synth', refs: 'rev', compared: 43, skipped: 2, counts, rows });
  const lines = text.split('\n');
  assert.equal(lines[0], 'frame-ink census — run synth vs refs rev');
  assert.equal(lines[1], '  scored cells compared 43 (skipped: no file / width mismatch 2)');
  assert.equal(lines[2], `  ${'clean-frame'.padEnd(26)} 0`);
  assert.equal(lines.filter((l) => l.startsWith('    overrun-right')).length, 40);
  assert.ok(text.includes('    overrun-left  android  L1 R0 T0  P 0.9981  css/s/l.html\n'));
  assert.ok(!text.includes('css/s/t.html'));
  assert.ok(text.endsWith('\n') && !text.endsWith('\n\n'));
  assert.equal(frameJson({ run: 'a', refs: 'b', compared: 1, skipped: 0, counts: { x: 1 }, rows: [] }), '{\n "run": "a",\n "refs": "b",\n "pad": 16,\n "tolerance": 8,\n "compared": 1,\n "skipped": 0,\n "counts": {\n  "x": 1\n },\n "cells": []\n}');
  assert.equal(frameVerdict({ 'overrun-top': 5, mixed: 2 }), 0);
  assert.equal(frameVerdict({ 'overrun-left': 1 }), 1);
  assert.equal(frameVerdict({ 'overrun-right': 1 }), 1);
});

test('redSquareLine: the shared CLI summary line, field for field', () => {
  const s = { scoredCells: 12, passing: { total: 3, web: 1, ios: 1, android: 1, tests: 2 }, failing: { total: 4, web: 2, ios: 1, android: 1, tests: 3 } };
  assert.equal(redSquareLine('/r', s, RED_SQUARE_PREDICATE), 'red-square census /r: scored cells 12 | PASSING red 3 (web 1 / ios 1 / android 1) over 2 tests | FAILING red 4 (web 2 / ios 1 / android 1) over 3 tests | predicate strict-red r>200&g<80&b<80, cap>0.5%, ref<=0%\n');
});

// ---------------------------------------------------------------- CLI

test('CLI through a symlink with no arguments: exit 2 and the usage line (realpath main guard)', () => {
  const link = path.join(tmp('link'), 'cc.mjs');
  fs.symlinkSync(CLI, link);
  const r = spawnSync(process.execPath, [link], { encoding: 'utf8', env: NOENV });
  assert.equal(r.status, 2);
  assert.ok(r.stderr.startsWith(USAGE), r.stderr);
  assert.equal(r.stdout, '');
});

test('argv refusals: plan flags, unknown / doubled / empty / valueless flags, wrong mode flag, mode, arity, empty or unknown run', () => {
  const root = tmp('argv');
  buildRun(path.join(root, 'runs'), 'cur', root, null, [{ sec: 'css-a', name: 'a.html', platform: 'web', ssim: 1, pass: true }]);
  fs.mkdirSync(path.join(root, 'tools', 'wpt', 'refs'), { recursive: true });
  const base = ['--runs-root', path.join(root, 'runs'), '--tree-root', root];
  const cases = [
    [['red-square', 'cur', '--wave', '97', ...base], /--wave: cell-census reads no plan/],
    [['red-square', 'cur', '--exp', 'x.json', ...base], /--exp: cell-census reads no plan/],
    [['red-square', 'cur', '--frob', ...base], /unknown flag --frob/],
    [['red-square', 'cur', '--section', 'css-a', '--section', 'css-a', ...base], /--section given twice/],
    [['red-square', 'cur', '--section', '', ...base], /--section given an empty value/],
    [['red-square', 'cur', ...base, '--json'], /--json given without a value/],
    [['red-square', 'cur', '--refs', root, ...base], /--refs is not a red-square flag/],
    [['frame-ink', 'cur', '--refs', root, '--section', 'css-a', ...base], /--section is not a frame-ink flag/],
    [['blue-circle', 'cur', ...base], /unknown mode "blue-circle"/],
    [['red-square', ...base], /expected a mode and a run, got 1/],
    [['red-square', 'cur', 'extra', ...base], /got 3/],
    [['red-square', '', ...base], /empty run argument/],
  ];
  for (const [args, re] of cases) {
    const r = run(args, root);
    assert.equal(r.status, 2, `${args.join(' ')}: ${r.stderr}`);
    assert.match(r.stderr, re, args.join(' '));
    assert.equal(r.stdout, '', args.join(' '));
  }
  // An unknown run, in-process with this tree's runs replaced by a scratch
  // dir: a run of that name in the real tree could not make it pass.
  assert.throws(() => prepare(['red-square', 'nope', ...base], { env: {}, cwd: root, ownRoot: root }), /no run dir with sections\/ for "nope" \(tried it as a path, then under: .*runs, .*tools\/titan\/runs\)/);
});

test('input refusals: red-square tree root without refs, bad --section; frame-ink missing / non-dir / ambiguous --refs', () => {
  const root = tmp('inputs');
  buildRun(path.join(root, 'runs'), 'cur', root, null, [{ sec: 'css-a', name: 'a.html', platform: 'web', ssim: 1, pass: true, cap: png(40, 40) }]);
  const rr = ['--runs-root', path.join(root, 'runs')];
  let r = run(['red-square', 'cur', ...rr, '--tree-root', root], root);
  assert.equal(r.status, 2); assert.match(r.stderr, /no refs tree: .*tools\/wpt\/refs is not a directory/);
  write(path.join(root, 'tools', 'wpt', 'refs', 'rev', 'css-a', 'a.png'), png(40, 40));   // frame-ink below compares one cell
  for (const sec of ['css-zz', '..', 'css-a/../css-a']) {
    r = run(['red-square', 'cur', ...rr, '--tree-root', root, '--section', sec], root);
    assert.equal(r.status, 2, sec); assert.match(r.stderr, /no such section/, sec);
  }
  r = run(['frame-ink', 'cur', ...rr, '--tree-root', root], root);
  assert.equal(r.status, 2); assert.match(r.stderr, /frame-ink needs --refs/);
  r = run(['frame-ink', 'cur', ...rr, '--tree-root', root, '--refs', 'tools/wpt/refs/none'], root);
  assert.equal(r.status, 2); assert.match(r.stderr, /refs\/none is not a directory/);
  const cwd = tmp('cwd');
  fs.mkdirSync(path.join(cwd, 'tools', 'wpt', 'refs', 'rev'), { recursive: true });
  r = run(['frame-ink', 'cur', ...rr, '--tree-root', root, '--refs', 'tools/wpt/refs/rev'], cwd);
  assert.equal(r.status, 2); assert.match(r.stderr, /exists too; pass an absolute path/);
  r = run(['frame-ink', 'cur', ...rr, '--tree-root', root, '--refs', 'tools/wpt/refs/rev'], root);
  assert.equal(r.status, 0, r.stderr);   // the same relative path from the tree root itself is not ambiguous
  // The same dir reached through a symlink, or through another letter case
  // (when this volume is case-insensitive), is not ambiguous either.
  const viaLink = tmp('vialink');
  fs.mkdirSync(path.join(viaLink, 'tools', 'wpt'), { recursive: true });
  fs.symlinkSync(path.join(root, 'tools', 'wpt', 'refs'), path.join(viaLink, 'tools', 'wpt', 'refs'));
  r = run(['frame-ink', 'cur', ...rr, '--tree-root', root, '--refs', 'tools/wpt/refs/rev'], viaLink);
  assert.equal(r.status, 0, r.stderr);
  const upper = path.join(path.dirname(root), path.basename(root).toUpperCase());
  if (fs.existsSync(upper)) {
    // In-process: a child's process.cwd() comes back in canonical case, so
    // only prepare() with an explicit cwd sees the other spelling.
    const job = prepare(['frame-ink', 'cur', ...rr, '--tree-root', root, '--refs', 'tools/wpt/refs/rev'], { cwd: upper, env: {}, ownRoot: root });
    assert.equal(job.refs, path.join(root, 'tools', 'wpt', 'refs', 'rev'));
  }
});

test('--json is checked before any work: a directory, a missing parent, a parent that is a file — exit 2, nothing written', () => {
  const root = tmp('json');
  buildRun(path.join(root, 'runs'), 'cur', root, 'tools/wpt/refs/rev', [{ sec: 'css-a', name: 'a.html', platform: 'web', ssim: 1, pass: true, cap: png(40, 40), ref: png(40, 40) }]);
  fs.writeFileSync(path.join(root, 'afile'), 'x');
  const base = ['--runs-root', path.join(root, 'runs'), '--tree-root', root];
  for (const [json, re] of [[root, /is a directory/], [path.join(root, 'no', 'x.json'), /not a writable directory/], [path.join(root, 'afile', 'x.json'), /is not a (writable )?directory/]]) {
    for (const mode of [['red-square'], ['frame-ink', '--refs', 'tools/wpt/refs/rev']]) {
      const r = run([mode[0], 'cur', ...mode.slice(1), ...base, '--json', json], root);
      assert.equal(r.status, 2, `${mode[0]} ${json}`); assert.match(r.stderr, re); assert.equal(r.stdout, '');
    }
  }
  assert.ok(!fs.existsSync(path.join(root, 'no')));
});

test('an undecodable picture or manifest is exit 2 with one line, no stdout, no --json', () => {
  const root = tmp('broken');
  buildRun(path.join(root, 'runs'), 'cur', root, 'tools/wpt/refs/rev', [{ sec: 'css-a', name: 'a.html', platform: 'web', ssim: 1, pass: true, cap: Buffer.from('not a png'), ref: png(40, 40) }]);
  const base = ['--runs-root', path.join(root, 'runs'), '--tree-root', root];
  for (const mode of [['red-square'], ['frame-ink', '--refs', 'tools/wpt/refs/rev']]) {
    const json = path.join(root, `${mode[0]}.json`);
    const r = run([mode[0], 'cur', ...mode.slice(1), ...base, '--json', json], root);
    assert.equal(r.status, 2, mode[0]); assert.equal(r.stdout, '');
    assert.equal(r.stderr.trim().split('\n').length, 1, r.stderr); assert.match(r.stderr, /REFUSED — could not finish/);
    assert.ok(!fs.existsSync(json));
  }
  fs.writeFileSync(path.join(root, 'runs', 'cur', 'sections', 'css-a', 'manifest.json'), '{nope');
  const r = run(['red-square', 'cur', ...base], root);
  assert.equal(r.status, 2); assert.match(r.stderr, /css-a\/manifest\.json: unreadable \(.*JSON/); assert.equal(r.stdout, '');
});

// The red-square fixture: counts known by construction. 40x40 = 1600 px, so
// 0.5 % is 8 px: 9 red px is flagged, 8 is not.
const block = (n) => Array.from({ length: n }, (_, i) => [i, 0, RED]);
function redCells() {
  return [
    { sec: 'css-a', name: 'flag.html', platform: 'web', ssim: 1, pass: true, cap: png(40, 40, block(9)), ref: png(40, 40) },
    { sec: 'css-a', name: 'flag.html', platform: 'ios', ssim: 0.5, pass: false, cap: png(40, 40, block(9)), ref: png(40, 40) },
    { sec: 'css-a', name: 'under.html', platform: 'web', ssim: 1, pass: true, cap: png(40, 40, block(8)), ref: png(40, 40) },
    { sec: 'css-a', name: 'redref.html', platform: 'android', ssim: 1, pass: true, cap: png(40, 40, block(40)), ref: png(40, 40, block(1)) },
    { sec: 'css-b', name: 'x/deep.html', platform: 'android', ssim: 0.9, pass: false, cap: png(40, 40, block(20)), ref: png(40, 40) },
    { sec: 'css-b', name: 'excl.html', platform: 'web', ssim: 1, pass: true, excluded: true, cap: png(40, 40, block(20)), ref: png(40, 40) },
    { sec: 'css-b', name: 'nocap.html', platform: 'ios', ssim: 1, pass: true, cap: null, ref: png(40, 40) },
  ];
}

test('red-square end to end: counts by construction, label (resolved dir for an id, as typed for a path), --section, --json, unread note', () => {
  const root = tmp('red');
  const dir = buildRun(path.join(root, 'runs'), 'cur', root, 'tools/wpt/refs/rev', redCells());
  const base = ['--runs-root', path.join(root, 'runs'), '--tree-root', root];
  let r = run(['red-square', 'cur', ...base, '--json', 'out.json'], root);
  assert.equal(r.status, 0, r.stderr);
  assert.equal(r.stdout, redSquareLine(dir, { scoredCells: 6, passing: { total: 1, web: 1, ios: 0, android: 0, tests: 1 }, failing: { total: 2, web: 0, ios: 1, android: 1, tests: 2 } }, RED_SQUARE_PREDICATE));
  assert.equal(r.stderr, 'red-square: 1 scored cell(s) had no readable capture (never flagged)\n');
  const j = JSON.parse(fs.readFileSync(path.join(root, 'out.json'), 'utf8'));
  assert.equal(j.runDir, dir); assert.equal(j.cells.length, 6); assert.equal(j.summary.failing.total, 2);
  r = run(['red-square', 'runs/cur', '--tree-root', root, '--section', 'css-b'], root);
  assert.equal(r.status, 0, r.stderr);
  assert.ok(r.stdout.startsWith('red-square census runs/cur: scored cells 2 | PASSING red 0'), r.stdout);
});

// The frame-ink fixture: one cell per class plus every skip reason.
function frameCells() {
  const W = 40, ref = png(W, W);
  const c = (name, platform, cap, extra = {}) => ({ sec: 'css-f', name, platform, ssim: 0.97, pass: true, cap, ref, ...extra });
  const cells = [
    c('clean.html', 'web', png(W, W)),
    c('right.html', 'ios', png(W, W, [[35, 20, RED]])),
    c('left.html', 'android', png(W, W, [[2, 20, RED]]), { pass: false, ssim: 0.5 }),
    c('top.html', 'web', png(W, W, [[20, 2, RED]])),
    c('mixed.html', 'web', png(W, W, [[2, 20, RED], [35, 20, RED]])),
    c('all.html', 'ios', png(W, W, [[2, 2, RED], [35, 20, RED]])),
    c('wide.html', 'web', png(W + 1, W, [[2, 20, RED]])),
    c('tall.html', 'android', png(W, W + 10, [[2, 45, RED]])),
    c('nocap.html', 'web', null),
    c('noref.html', 'ios', png(W, W, [[2, 20, RED]]), { ref: null }),
    c('x/deep.htm', 'android', png(W, W, [[38, 30, RED]])),
  ];
  for (let i = 0; i < 41; i++) cells.push({ sec: 'css-g', name: `r${i}.html`, platform: 'web', ssim: 0.9, pass: i % 2 === 0, cap: png(W, W, [[39, 39, RED]]), ref });
  return cells;
}

test('frame-ink end to end: counts, skips, exit 1 on a side overrun and 0 without, relative --refs from the tree root', () => {
  const root = tmp('frame');
  buildRun(path.join(root, 'runs'), 'cur', root, 'tools/wpt/refs/rev', frameCells());
  buildRun(path.join(root, 'runs'), 'calm', root, 'tools/wpt/refs/rev', frameCells().filter((x) => ['clean.html', 'top.html', 'mixed.html'].includes(x.name)));
  const base = ['--runs-root', path.join(root, 'runs'), '--tree-root', root, '--refs', 'tools/wpt/refs/rev'];
  let r = run(['frame-ink', 'cur', ...base, '--json', path.join(root, 'f.json')], tmp('elsewhere'));
  assert.equal(r.status, 1, r.stderr);
  assert.equal(r.stderr, 'frame-ink: 3 of 52 scored cell(s) not compared (no capture 1 / no ref 1 / width mismatch 1); the counts cover the rest only\n');
  const lines = r.stdout.split('\n');
  assert.equal(lines[0], 'frame-ink census — run cur vs refs rev');
  assert.equal(lines[1], '  scored cells compared 49 (skipped: no file / width mismatch 3)');
  assert.deepEqual(lines.slice(2, 8).map((l) => l.trim().split(/\s+/).pop()), ['2', '43', '1', '1', '1', '1']);
  assert.equal(lines.filter((l) => l.startsWith('    overrun-right ')).length, 40, 'the 40-row cap');
  const j = JSON.parse(fs.readFileSync(path.join(root, 'f.json'), 'utf8'));
  assert.deepEqual(j.counts, { 'clean-frame': 2, 'overrun-right': 43, 'overrun-left': 1, 'overrun-top': 1, mixed: 1, 'frame-colour(all-sides)': 1 });
  assert.equal(j.cells.length, 47);
  r = run(['frame-ink', 'calm', ...base], root);
  assert.equal(r.status, 0, r.stderr); assert.equal(r.stderr, '', 'every cell compared: no note');
  assert.match(r.stdout, /overrun-top {16}1\n {2}mixed {22}1\n/);
  // RGB pictures (colour type 2, as real captures are): read as RGBA by
  // ensureAlpha, so the ink at (2, 20) is one left-frame pixel, nothing else.
  const rgb = (ink) => { const p = PNG.sync.read(png(40, 40, ink)); return PNG.sync.write(p, { colorType: 2 }); };
  buildRun(path.join(root, 'runs'), 'rgb', root, 'tools/wpt/refs/rgb', [{ sec: 'css-f', name: 'rgb.html', platform: 'web', ssim: 1, pass: true, cap: rgb([[2, 20, RED]]), ref: rgb([]) }]);
  r = run(['frame-ink', 'rgb', '--runs-root', path.join(root, 'runs'), '--tree-root', root, '--refs', 'tools/wpt/refs/rgb', '--json', path.join(root, 'rgb.json')], root);
  assert.equal(r.status, 1, r.stderr);
  assert.deepEqual(JSON.parse(fs.readFileSync(path.join(root, 'rgb.json'), 'utf8')).cells.map((c) => [c.class, c.left, c.right, c.top]), [['overrun-left', 1, 0, 0]]);
});

// ---------------------------------------------------------------- differential (CI)

// A scratch mirror holding COPIES of a frozen script and what it imports
// beside itself, plus the workspace node_modules (CONTRACT §2 Scratch mirror).
function makeMirror(frozen) {
  const m = tmp('mirror');
  const buf = fs.readFileSync(path.join(REPO_ROOT, frozen.path));   // a missing frozen copy FAILS: it is tracked
  assert.equal(gitBlob(buf), frozen.gitBlob, `${frozen.path} is not the recorded blob`);
  write(path.join(m, frozen.path), buf);
  for (const p of frozen.copiedBeside) write(path.join(m, p), fs.readFileSync(path.join(REPO_ROOT, p)));
  fs.writeFileSync(path.join(m, 'package.json'), '{}\n');
  fs.symlinkSync(path.join(REPO_ROOT, 'node_modules'), path.join(m, 'node_modules'));
  return { m, script: path.join(m, frozen.path) };
}

test('differential: tools/titan/red-square-census.mjs CLI (mirror copy) vs shared red-square — stdout and --json bytes', () => {
  const { m, script } = makeMirror(GOLDENS.redSquare.frozen);
  const runs = path.join(m, 'tools', 'titan', 'runs');
  buildRun(runs, 'cur', m, 'tools/wpt/refs/rev', redCells());
  for (const extra of [[], ['--section', 'css-a']]) {
    const fr = spawnSync(process.execPath, [script, 'cur', ...extra, '--json', path.join(m, 'f.json')], { cwd: tmp('fcwd'), encoding: 'utf8', env: NOENV });
    const sh = run(['red-square', 'cur', ...extra, '--json', path.join(m, 's.json'), '--runs-root', runs, '--tree-root', m], tmp('scwd'));
    assert.equal(fr.status, 0, fr.stderr); assert.equal(sh.status, 0, sh.stderr);
    assert.equal(sh.stdout, fr.stdout, `stdout ${extra.join(' ')}`);
    assert.ok(fs.readFileSync(path.join(m, 's.json')).equals(fs.readFileSync(path.join(m, 'f.json'))), `json ${extra.join(' ')}`);
  }
  assert.match(fs.readFileSync(path.join(m, 'f.json'), 'utf8'), /"flagged": true/, 'the differential covers a flagged cell');
});

test('differential: frozen wave-52 frame-ink census (mirror copy) vs shared frame-ink — stdout, --json bytes and exit code', () => {
  const fz = GOLDENS.frameInk.frozen;
  const { m, script } = makeMirror(fz);
  const runs = path.join(m, 'tools', 'titan', 'runs');
  const rev = 'synth-rev';
  for (const [id, cells] of [['cur', frameCells()], ['calm', frameCells().slice(0, 1)]]) {
    buildRun(runs, id, m, `${fz.refsBase}/${rev}`, cells);
    const fr = spawnSync(process.execPath, [script, id, rev, '--json', path.join(m, `${id}.f.json`)], { cwd: tmp('fcwd'), encoding: 'utf8', env: NOENV });
    const sh = run(['frame-ink', id, '--refs', path.join(m, fz.refsBase, rev), '--runs-root', runs, '--tree-root', m, '--json', path.join(m, `${id}.s.json`)], tmp('scwd'));
    assert.equal(sh.status, fr.status, `${id}: exit ${sh.stderr} / ${fr.stderr}`);
    assert.equal(sh.stdout, fr.stdout, `${id}: stdout`);
    assert.ok(fs.readFileSync(path.join(m, `${id}.s.json`)).equals(fs.readFileSync(path.join(m, `${id}.f.json`))), `${id}: json`);
  }
  assert.equal(spawnSync(process.execPath, [script, 'cur', rev], { cwd: m, encoding: 'utf8' }).status, 1, 'the frozen copy trips on the fixture');
});

// ---------------------------------------------------------------- local-run goldens

test('local-run golden: red-square records of the wave-54 and wave-55 finals reproduced byte for byte', (t) => {
  // Runs first: a pruned run must FAIL even on a machine without the refs.
  const dirs = [];
  for (const rec of GOLDENS.redSquare.records) { const d = localRunOrSkip(t, rec.run, { source: SOURCE }); if (!d) return; dirs.push(d); }
  const tree = localTreeOrSkip(t); if (!tree) return;
  for (const [i, rec] of GOLDENS.redSquare.records.entries()) {
    const dir = dirs[i];
    const want = fs.readFileSync(path.join(REPO_ROOT, rec.record));
    assert.equal(crypto.createHash('sha256').update(want).digest('hex'), rec.sha256, `${rec.record} changed`);
    const r = run(['red-square', rec.run, '--runs-root', path.dirname(dir), '--tree-root', tree], tmp('lcwd'));
    assert.equal(r.status, 0, r.stderr);
    assert.equal(r.stderr, '', 'every scored cell had a readable capture and ref');
    // The record carries the campaign tree's absolute run dir; on another
    // tree the label differs by that one path, which is substituted back.
    const recDir = want.toString('utf8').split(': ')[0].slice('red-square census '.length);
    assert.equal(r.stdout.replace(dir, recDir), want.toString('utf8'), rec.record);
  }
});

test('local-run differential: frozen frame-ink census vs shared on the real wave-55 final and frozen refs', (t) => {
  const fz = GOLDENS.frameInk.frozen;
  const dir = localRunOrSkip(t, GOLDENS.frameInk.localRun, { source: SOURCE }); if (!dir) return;
  const tree = localTreeOrSkip(t); if (!tree) return;
  const { m, script } = makeMirror(fz);
  fs.symlinkSync(path.dirname(dir), path.join(m, 'tools', 'titan', 'runs'));
  fs.mkdirSync(path.join(m, 'tools', 'wpt'), { recursive: true });
  fs.symlinkSync(path.join(tree, 'tools', 'wpt', 'refs'), path.join(m, 'tools', 'wpt', 'refs'));
  const id = GOLDENS.frameInk.localRun, rev = GOLDENS.frameInk.localRefsRev;
  const fr = spawnSync('nice', ['-n', '19', process.execPath, script, id, rev, '--json', path.join(m, 'f.json')], { cwd: m, encoding: 'utf8' });
  const sh = spawnSync('nice', ['-n', '19', process.execPath, CLI, 'frame-ink', id, '--refs', `${fz.refsBase}/${rev}`, '--runs-root', path.dirname(dir), '--tree-root', tree, '--json', path.join(m, 's.json')], { cwd: tmp('lcwd'), encoding: 'utf8' });
  assert.equal(sh.status, fr.status, sh.stderr);
  assert.equal(sh.stdout, fr.stdout);
  assert.ok(fs.readFileSync(path.join(m, 's.json')).equals(fs.readFileSync(path.join(m, 'f.json'))));
  assert.match(sh.stdout, /scored cells compared [1-9]/);
});

// ---------------------------------------------------------------- forward use and hygiene

// A copy of the tool and its imports in a scratch tree with no tools/wpt and
// no tools/titan/runs (node_modules linked for pngjs / sharp).
const TOOL_FILES = ['cell-census.mjs', 'doc-audit.mjs', 'gate-common.mjs', 'score-gate.mjs', 'red-square-census.mjs', 'cell-rows.mjs', 'safe-name.mjs'];
function toolCopy() {
  const m = tmp('toolcopy');
  for (const f of TOOL_FILES) write(path.join(m, 'tools', 'titan', f), fs.readFileSync(path.join(TITAN_DIR, f)));
  fs.writeFileSync(path.join(m, 'package.json'), '{}\n');
  fs.symlinkSync(path.join(REPO_ROOT, 'node_modules'), path.join(m, 'node_modules'));
  return path.join(m, 'tools', 'titan', 'cell-census.mjs');
}

test('forward use: a tree and runs for a wave that does not exist, nothing wave-specific passed — both modes run; --wave is refused', () => {
  const root = tmp('wave97');
  const tree = path.join(root, 'tree'), runs = path.join(root, 'runs');
  buildRun(runs, 'synth-final', tree, 'tools/wpt/refs/rev97', [...redCells(), ...frameCells().filter((c) => c.ref)]);
  const r1 = run(['red-square', 'synth-final', '--runs-root', runs, '--tree-root', tree], root);
  assert.equal(r1.status, 0, r1.stderr); assert.match(r1.stdout, /^red-square census .*synth-final: scored cells 57 \|/);
  const r2 = run(['frame-ink', 'synth-final', '--runs-root', runs, '--tree-root', tree, '--refs', 'tools/wpt/refs/rev97'], root);
  assert.equal(r2.status, 1, r2.stderr); assert.match(r2.stdout, /^frame-ink census — run synth-final vs refs rev97\n/);
  const r3 = run(['red-square', 'synth-final', '--wave', '97', '--runs-root', runs, '--tree-root', tree], root);
  assert.equal(r3.status, 2); assert.match(r3.stderr, /reads no plan/);
  // prepare() resolves runs through $TITAN_RUNS_ROOT too (no flag).
  const job = prepare(['frame-ink', 'synth-final', '--tree-root', tree, '--refs', 'tools/wpt/refs/rev97'], { env: { TITAN_RUNS_ROOT: runs }, cwd: root, ownRoot: root });
  assert.equal(job.dir, path.join(runs, 'synth-final'));
  // ... and the tree root through $TITAN_TREE_ROOT when no --tree-root is
  // given and this tree has no refs (the golden commands rely on it).
  const viaEnv = prepare(['red-square', 'synth-final', '--runs-root', runs], { env: { TITAN_TREE_ROOT: tree }, cwd: root, ownRoot: root });
  assert.equal(viaEnv.treeRoot, tree);
  // The CLI the same way, run as a COPY in a scratch tree without refs: the
  // real tree may hold tools/wpt/refs (the campaign tree does), and a tree's
  // own refs come before $TITAN_TREE_ROOT.
  const r4 = spawnSync(process.execPath, [toolCopy(), 'red-square', 'synth-final', '--runs-root', runs], { cwd: root, env: { ...NOENV, TITAN_TREE_ROOT: tree }, encoding: 'utf8' });
  assert.equal(r4.status, 0, r4.stderr); assert.equal(r4.stdout, r1.stdout);
});

test('hygiene: no wave literal in the tool code, no gate-run literal in this test code, every file under 300 lines', () => {
  const code = (f) => fs.readFileSync(path.join(TITAN_DIR, f), 'utf8').split('\n').map((l, i) => [i + 1, l]).filter(([, l]) => !l.trim().startsWith('//'));
  for (const f of ['cell-census.mjs', 'doc-audit.mjs']) {
    const hits = code(f).filter(([, l]) => /wave[0-9]{2}/.test(l));
    assert.deepEqual(hits, [], `${f}: wave literal on a code line`);
  }
  for (const f of ['cell-census.test.mjs', 'doc-audit.test.mjs']) {
    const hits = code(f).filter(([, l]) => /runs\/wave\d+-|'runs', *'wave\d+-/.test(l));
    assert.deepEqual(hits, [], `${f}: gate-run literal on a code line`);
  }
  for (const f of ['cell-census.mjs', 'doc-audit.mjs']) assert.ok(fs.readFileSync(path.join(TITAN_DIR, f), 'utf8').split('\n').length <= 300, f);
});

// ---------------------------------------------------------------- skeptic round

// One stderr line that starts with REFUSED (runMain prints the usage above a
// UsageError's line), nothing on stdout.
const refused = (r, re, label) => {
  assert.equal(r.status, 2, `${label}: ${r.stderr}`); assert.equal(r.stdout, '', label);
  const lines = r.stderr.trim().split('\n').filter((l) => !l.startsWith('usage:') && !l.startsWith('       cell-census.mjs'));
  assert.equal(lines.length, 1, `${label}: ${r.stderr}`); assert.match(lines[0], /REFUSED — /, label); assert.match(lines[0], re, label);
};

test('nothing judged is refused: frame-ink with no cell compared, red-square with a ref missing or no scored cell, an empty sections/', () => {
  const root = tmp('unjudged');
  const runs = path.join(root, 'runs');
  buildRun(runs, 'cur', root, 'tools/wpt/refs/sha/rev', redCells());
  const rr = ['--runs-root', runs, '--tree-root', root];
  // --refs one level too high: every ref is "absent", 0 compared.
  let r = run(['frame-ink', 'cur', ...rr, '--refs', 'tools/wpt/refs/sha', '--json', path.join(root, 'f.json')], root);
  refused(r, /frame-ink compared 0 of 6 scored cell\(s\) \(no capture 1 \/ no ref 5 \/ width mismatch 0\); is --refs sha/, 'refs too high');
  assert.ok(!fs.existsSync(path.join(root, 'f.json')));
  // The same run through the right rev dir is judged.
  assert.equal(run(['frame-ink', 'cur', ...rr, '--refs', 'tools/wpt/refs/sha/rev'], root).status, 0);
  // red-square: a refs tree that lacks the run's refs (all, then just one).
  const thin = tmp('thin'); fs.mkdirSync(path.join(thin, 'tools', 'wpt', 'refs'), { recursive: true });
  r = run(['red-square', 'cur', '--runs-root', runs, '--tree-root', thin, '--json', path.join(root, 'r.json')], root);
  refused(r, /cur: 6 of 6 scored cell\(s\) have no readable ref under .*first: css\/css-a\/flag\.html/, 'no refs');
  assert.ok(!fs.existsSync(path.join(root, 'r.json')));
  fs.rmSync(path.join(root, 'tools', 'wpt', 'refs', 'sha', 'rev', 'css-b', 'x__deep.png'));
  refused(run(['red-square', 'cur', ...rr], root), /cur: 1 of 6 scored cell\(s\) have no readable ref .*first: css\/css-b\/x\/deep\.html/, 'one ref gone');
  assert.equal(run(['red-square', 'cur', ...rr, '--section', 'css-a'], root).status, 0, 'css-a still has every ref');
  // No scored cell (all excluded) — both modes.
  buildRun(runs, 'none', root, 'tools/wpt/refs/sha/rev', [{ sec: 'css-a', name: 'flag.html', platform: 'web', ssim: 1, pass: true, excluded: true, cap: png(40, 40), ref: png(40, 40) }]);
  refused(run(['red-square', 'none', ...rr], root), /none: no scored cell, nothing to census/, 'red-square none');
  refused(run(['red-square', 'cur', ...rr, '--section', 'css-b'], root), /1 of 2 scored/, 'section with the gone ref');
  refused(run(['frame-ink', 'none', ...rr, '--refs', 'tools/wpt/refs/sha/rev'], root), /frame-ink compared 0 of 0 scored/, 'frame-ink none');
  // sections/ with nothing in it.
  fs.mkdirSync(path.join(runs, 'empty', 'sections'), { recursive: true });
  for (const mode of [['red-square'], ['frame-ink', '--refs', 'tools/wpt/refs/sha/rev']]) refused(run([mode[0], 'empty', ...mode.slice(1), ...rr], root), /no section to read under sections\//, `${mode[0]} empty`);
  // red-square: not one capture readable (a run copied without its pictures)
  // judged nothing and is refused; with one capture left the run is judged
  // and the missing ones are the stderr note, as before.
  buildRun(runs, 'nocaps', root, 'tools/wpt/refs/sha/rev', redCells().map((c) => ({ ...c, cap: null })));
  refused(run(['red-square', 'nocaps', ...rr, '--json', path.join(root, 'n.json')], root), /nocaps: none of 6 scored cell\(s\) has a readable capture under .*nothing was judged/, 'no capture');
  assert.ok(!fs.existsSync(path.join(root, 'n.json')));
  refused(run(['red-square', 'nocaps', ...rr, '--section', 'css-b'], root), /nocaps --section css-b: none of 2 scored/, 'no capture in the section');
  buildRun(runs, 'onecap', root, 'tools/wpt/refs/sha/rev', redCells().map((c, i) => ({ ...c, cap: i === 0 ? c.cap : null })));
  r = run(['red-square', 'onecap', ...rr], root);
  assert.equal(r.status, 0, r.stderr); assert.equal(r.stderr, 'red-square: 5 scored cell(s) had no readable capture (never flagged)\n');
  assert.match(r.stdout, /scored cells 6 \| PASSING red 1 /);
});

test('a wrong-shaped or missing manifest is refused in both modes (never read as "no cells")', () => {
  const root = tmp('shape');
  const runs = path.join(root, 'runs');
  const good = (id) => buildRun(runs, id, root, 'tools/wpt/refs/rev', [
    { sec: 'css-a', name: 'a.html', platform: 'web', ssim: 1, pass: true, cap: png(40, 40, block(9)), ref: png(40, 40) },
    { sec: 'css-b', name: 'b.html', platform: 'ios', ssim: 1, pass: true, cap: png(40, 40), ref: png(40, 40) },
  ]);
  const rr = ['--runs-root', runs, '--tree-root', root];
  const mf = (id) => path.join(runs, id, 'sections', 'css-b', 'manifest.json');
  const res = (r) => JSON.stringify({ wpt: { results: { 'css/css-b/b.html': r } } });
  const shapes = [
    ['[]', /not a manifest/], ['7', /not a manifest/], ['"s"', /not a manifest/], ['{}', /not a manifest/],
    ['{"wpt":null}', /not a manifest/], ['{"wpt":{"results":[]}}', /not a manifest/],
    [res(null), /b\.html: a result that is not an object/], [res(5), /a result that is not an object/],
    [res({ browserRef: 'x' }), /a browserRef that is not an object/],
    [res({ browserRef: { diffs: [] } }), /a browserRef\.diffs that is not an object/],
    [res({ browserRef: { diffs: false } }), /a browserRef\.diffs that is not an object/],
    [res({ browserRef: { path: 'x', diffs: { 'ios-ref': 5 } } }), /a platform diff that is not an object/],
    [null, /css-b\/manifest\.json: missing/],
  ];
  shapes.forEach(([text, re], i) => {
    const id = `s${i}`; good(id);
    if (text === null) fs.rmSync(mf(id)); else fs.writeFileSync(mf(id), text);
    for (const mode of [['red-square'], ['frame-ink', '--refs', 'tools/wpt/refs/rev']]) refused(run([mode[0], id, ...mode.slice(1), ...rr], root), re, `${mode[0]} ${text}`);
  });
  // A section entry that is a file, not a dir (a Finder .DS_Store), is
  // skipped as loadRun skips it: the run is judged (test 25 pins the parity).
  good('file'); fs.writeFileSync(path.join(runs, 'file', 'sections', '.DS_Store'), 'x');
  for (const mode of [['red-square'], ['frame-ink', '--refs', 'tools/wpt/refs/rev']]) assert.equal(run([mode[0], 'file', ...mode.slice(1), ...rr], root).status, 0, `${mode[0]} stray file`);
  // red-square only: a scored result without browserRef.path (censusRun
  // would drop it); frame-ink does not read that path and judges the run.
  good('nopath');
  const m = JSON.parse(fs.readFileSync(mf('nopath'), 'utf8')); delete m.wpt.results['css/css-b/b.html'].browserRef.path; fs.writeFileSync(mf('nopath'), JSON.stringify(m));
  refused(run(['red-square', 'nopath', ...rr], root), /b\.html: scored but no browserRef\.path/, 'nopath');
  assert.equal(run(['red-square', 'nopath', ...rr, '--section', 'css-a'], root).status, 0, 'only the sections read are checked');
  assert.equal(run(['frame-ink', 'nopath', ...rr, '--refs', 'tools/wpt/refs/rev'], root).status, 0);
  // The untouched run is judged in both modes.
  good('ok');
  assert.equal(run(['red-square', 'ok', ...rr], root).status, 0);
  assert.equal(run(['frame-ink', 'ok', ...rr, '--refs', 'tools/wpt/refs/rev'], root).status, 0);
});

test('--json never lands inside the run dir or a refs tree (any spelling); a hard link to an input leaves the input intact', () => {
  const root = tmp('jsonin');
  const runs = path.join(root, 'runs');
  const dir = buildRun(runs, 'cur', root, 'tools/wpt/refs/rev', [{ sec: 'css-a', name: 'a.html', platform: 'web', ssim: 1, pass: true, cap: png(40, 40), ref: png(40, 40) }]);
  const rr = ['--runs-root', runs, '--tree-root', root];
  const manifest = path.join(dir, 'sections', 'css-a', 'manifest.json');
  const cap = path.join(dir, 'sections', 'css-a', 'screenshots', 'wpt__css-a__a.png');
  const ref = path.join(root, 'tools', 'wpt', 'refs', 'rev', 'css-a', 'a.png');
  const before = [manifest, cap, ref].map((f) => fs.readFileSync(f));
  const link = path.join(tmp('links'), 'rev'); fs.symlinkSync(path.join(root, 'tools', 'wpt', 'refs', 'rev'), link);
  const targets = [manifest, cap, path.join(dir, 'new.json'), path.join(dir, 'sections', 'new.json'), ref, path.join(link, 'css-a', 'a.png'), path.join(root, 'tools', 'wpt', 'refs', 'x.json')];
  const upper = manifest.replace(`${path.sep}runs${path.sep}`, `${path.sep}RUNS${path.sep}`);
  if (fs.existsSync(upper)) targets.push(upper);                 // a case-insensitive volume
  for (const json of targets) {
    for (const mode of [['red-square'], ['frame-ink', '--refs', 'tools/wpt/refs/rev']]) {
      refused(run([mode[0], 'cur', ...mode.slice(1), ...rr, '--json', json], root), /inside the run dir or a refs tree/, `${mode[0]} ${json}`);
    }
  }
  // A ref a manifest places outside tools/wpt/refs (tree-relative), and a
  // section or capture dir that a symlink places outside the run: --json
  // onto any file read there is refused, in any spelling, and nothing moves.
  const away = tmp('away');
  const odir = buildRun(path.join(away, 'runs'), 'odd', away, 'elsewhere', [
    { sec: 'css-a', name: 't1.html', platform: 'web', ssim: 1, pass: true, cap: png(40, 40), ref: png(40, 40) },
    { sec: 'css-b', name: 't2.html', platform: 'ios', ssim: 1, pass: true, cap: png(40, 40), ref: png(40, 40) },
  ]);
  fs.mkdirSync(path.join(away, 'tools', 'wpt', 'refs'), { recursive: true });
  const outside = tmp('outside');
  fs.renameSync(path.join(odir, 'sections', 'css-b'), path.join(outside, 'css-b'));
  fs.symlinkSync(path.join(outside, 'css-b'), path.join(odir, 'sections', 'css-b'));
  fs.renameSync(path.join(odir, 'sections', 'css-a', 'screenshots'), path.join(outside, 'shots'));
  fs.symlinkSync(path.join(outside, 'shots'), path.join(odir, 'sections', 'css-a', 'screenshots'));
  const oref = path.join(away, 'elsewhere', 'css-a', 't1.png');
  const ofiles = [oref, path.join(outside, 'css-b', 'manifest.json'), path.join(outside, 'shots', 'wpt__css-a__t1.png')];
  const obefore = ofiles.map((f) => fs.readFileSync(f));
  const orr = ['--runs-root', path.join(away, 'runs'), '--tree-root', away];
  assert.equal(run(['red-square', 'odd', ...orr], root).status, 0, 'the odd run is judged');
  refused(run(['red-square', 'odd', ...orr, '--json', oref], root), /a ref this run reads/, 'ref outside refs');
  refused(run(['red-square', 'odd', ...orr, '--json', path.join(away, 'elsewhere', 'css-a', '..', 'css-a', 't1.png')], root), /a ref this run reads/, 'ref, dotted');
  const oupper = path.join(path.dirname(oref), 'T1.PNG');
  if (fs.existsSync(oupper)) refused(run(['red-square', 'odd', ...orr, '--json', oupper], root), /a ref this run reads/, 'ref, re-cased');
  for (const json of ofiles.slice(1).concat(path.join(outside, 'css-b', 'new.json'))) {
    for (const mode of [['red-square'], ['frame-ink', '--refs', 'elsewhere']]) refused(run([mode[0], 'odd', ...mode.slice(1), ...orr, '--json', json], root), /inside the run dir or a refs tree/, `${mode[0]} ${json}`);
  }
  assert.deepEqual(ofiles.map((f) => fs.readFileSync(f)), obefore, 'no file read by the odd run changed');
  assert.ok(!fs.existsSync(path.join(outside, 'css-b', 'new.json')));
  // A sibling of the outside ref is not read by the run: allowed.
  assert.equal(run(['red-square', 'odd', ...orr, '--json', path.join(away, 'elsewhere', 'css-a', 'x.json')], root).status, 0);
  // An absolute --refs outside the tree is guarded as well.
  const far = tmp('far'); write(path.join(far, 'css-a', 'a.png'), png(40, 40));
  refused(run(['frame-ink', 'cur', ...rr, '--refs', far, '--json', path.join(far, 'x.json')], root), /inside the run dir or a refs tree/, 'far refs');
  assert.ok(!fs.existsSync(path.join(dir, 'new.json')) && !fs.existsSync(path.join(far, 'x.json')));
  // A hard link to the manifest, outside the run dir: the output replaces the
  // link's entry, the manifest keeps its bytes.
  const hard = path.join(tmp('hard'), 'm.json'); fs.linkSync(manifest, hard);
  const r = run(['red-square', 'cur', ...rr, '--json', hard], root);
  assert.equal(r.status, 0, r.stderr);
  assert.equal(JSON.parse(fs.readFileSync(hard, 'utf8')).runDir, dir);
  assert.deepEqual([manifest, cap, ref].map((f) => fs.readFileSync(f)), before, 'no input changed');
  assert.deepEqual(fs.readdirSync(path.dirname(hard)), ['m.json'], 'no temp file left');
  // writeOutput itself: a failed rename leaves no temp file; a temp name
  // already taken (a planted symlink) is never written through.
  const w = tmp('wo'); fs.mkdirSync(path.join(w, 'x.json'));
  assert.throws(() => writeOutput(path.join(w, 'x.json'), 'data'));
  assert.deepEqual(fs.readdirSync(w), ['x.json']);
  const victim = path.join(w, 'victim'); fs.writeFileSync(victim, 'keep');
  fs.symlinkSync(victim, path.join(w, `.y.json.${process.pid}.tmp`));
  assert.throws(() => writeOutput(path.join(w, 'y.json'), 'data'), /EEXIST/);
  assert.equal(fs.readFileSync(victim, 'utf8'), 'keep');
  writeOutput(path.join(w, 'y.json'), 'data');
  assert.equal(fs.readFileSync(path.join(w, 'y.json'), 'utf8'), 'data');
});

// Spawn the CLI with its stdout pipe closed before it writes; resolves with
// { status, stderr }.
function runClosedPipe(cli, args, cwd) {
  return new Promise((resolve) => {
    const c = spawn(process.execPath, [cli, ...args], { cwd, env: NOENV, stdio: ['ignore', 'pipe', 'pipe'] });
    c.stdout.destroy();
    let stderr = ''; c.stderr.on('data', (d) => { stderr += d; });
    c.on('close', (status) => resolve({ status, stderr }));
  });
}

test('a stdout that cannot be written (reader gone, read-only fd) is exit 2 with one line, in both modes', async () => {
  const root = tmp('pipe');
  buildRun(path.join(root, 'runs'), 'cur', root, 'tools/wpt/refs/rev', frameCells().filter((c) => c.ref && c.cap && !['wide.html', 'x/deep.htm'].includes(c.name)));
  const rr = ['--runs-root', path.join(root, 'runs'), '--tree-root', root];
  for (const mode of [['red-square'], ['frame-ink', '--refs', 'tools/wpt/refs/rev']]) {
    const args = [mode[0], 'cur', ...mode.slice(1), ...rr];
    assert.equal(run(args, root).status, mode[0] === 'red-square' ? 0 : 1, 'the run judges when stdout is open');
    const r = await runClosedPipe(CLI, args, root);
    assert.equal(r.status, 2, `${mode[0]}: ${r.stderr}`);
    assert.equal(r.stderr, 'REFUSED — cell-census: could not write stdout: EPIPE (exit 2)\n');
    const ro = path.join(root, 'ro.txt'); fs.writeFileSync(ro, '');
    const fd = fs.openSync(ro, 'r');
    const s = spawnSync(process.execPath, [CLI, ...args], { cwd: root, env: NOENV, stdio: ['ignore', fd, 'pipe'], encoding: 'utf8' });
    fs.closeSync(fd);
    assert.equal(s.status, 2, `${mode[0]} read-only: ${s.stderr}`);
    assert.equal(s.stderr.trim().split('\n').length, 1, s.stderr); assert.match(s.stderr, /^REFUSED — .*(EBADF|could not)/);
  }
});

test('red-square without pngjs (a tree without npm ci) is exit 2 with one line naming it; the arguments are still checked first', () => {
  // A copy of the tools with no node_modules anywhere above it.
  const m = tmp('nomods');
  for (const f of ['cell-census.mjs', 'doc-audit.mjs', 'gate-common.mjs', 'score-gate.mjs', 'red-square-census.mjs', 'cell-rows.mjs', 'safe-name.mjs']) write(path.join(m, 'tools', 'titan', f), fs.readFileSync(path.join(TITAN_DIR, f)));
  const cli = path.join(m, 'tools', 'titan', 'cell-census.mjs');
  const root = tmp('nomods-run');
  buildRun(path.join(root, 'runs'), 'cur', root, 'tools/wpt/refs/rev', redCells().slice(0, 1));
  const rr = ['--runs-root', path.join(root, 'runs'), '--tree-root', root];
  const go = (args) => spawnSync(process.execPath, [cli, ...args], { cwd: root, env: NOENV, encoding: 'utf8' });
  let r = go([]);
  assert.equal(r.status, 2); assert.ok(r.stderr.startsWith(USAGE), r.stderr);
  r = go(['red-square', 'cur', ...rr]);
  assert.equal(r.status, 2, r.stderr); assert.equal(r.stdout, '');
  assert.equal(r.stderr.trim().split('\n').length, 1, r.stderr); assert.match(r.stderr, /^REFUSED — could not finish: .*pngjs/);
  r = go(['frame-ink', 'cur', ...rr, '--refs', 'tools/wpt/refs/rev']);
  assert.equal(r.status, 2, r.stderr); assert.equal(r.stderr.trim().split('\n').length, 1, r.stderr); assert.match(r.stderr, /^REFUSED — could not finish: .*sharp/);
});

// ---------------------------------------------------------------- round 3

test('loadRun parity: every result shape score-gate.mjs loadRun reads is read by red-square, frame-ink and doc-audit with the same cells', () => {
  const root = tmp('parity');
  const runs = path.join(root, 'runs');
  const cells = [
    { sec: 'css-a', name: 'a.html', platform: 'web', ssim: 1, pass: true, cap: png(40, 40), ref: png(40, 40) },
    { sec: 'css-a', name: 'b.html', platform: 'ios', ssim: 0.5, pass: false, cap: png(40, 40), ref: png(40, 40) },
    { sec: 'css-b', name: 'c.html', platform: 'android', ssim: 0.9, pass: true, cap: png(40, 40), ref: png(40, 40) },
  ];
  const dir = buildRun(runs, 'shapes', root, 'tools/wpt/refs/rev', cells);
  // Results loadRun reads as "no cell" (null or absent at each level); the
  // first is what inject-wpt-block.mjs writes for a test no platform diffed.
  const extra = {
    'css/css-a/noref.html': { browserRef: { available: false, path: null, diffs: null } },
    'css/css-a/nodiffs.html': { browserRef: { path: 'tools/wpt/refs/rev/css-a/a.png' } },
    'css/css-a/brnull.html': { browserRef: null },
    'css/css-a/nobr.html': {},
    'css/css-a/pnull.html': { browserRef: { path: 'tools/wpt/refs/rev/css-a/a.png', diffs: { 'web-ref': null, 'ios-ref': { ssim: null }, other: 3 } } },
  };
  const mp = path.join(dir, 'sections', 'css-a', 'manifest.json');
  const m = JSON.parse(fs.readFileSync(mp, 'utf8')); Object.assign(m.wpt.results, extra); fs.writeFileSync(mp, JSON.stringify(m));
  fs.writeFileSync(path.join(dir, 'sections', '.DS_Store'), 'Bud1');                 // a Finder file, as in a real run dir
  fs.symlinkSync(path.join(root, 'nowhere'), path.join(dir, 'sections', 'dangling'));   // a broken link: no manifest, as loadRun sees it
  const lr = loadRun(dir);
  const keys = Object.values(lr.sections).flatMap((sec) => [...sec.cells.keys()]).sort();
  assert.deepEqual(keys, ['css/css-a/a.html|web', 'css/css-a/b.html|ios', 'css/css-b/c.html|android']);
  const rr = ['--runs-root', runs, '--tree-root', root];
  // red-square: the same scored cells, judged.
  const json = path.join(root, 'r.json');
  let r = run(['red-square', 'shapes', ...rr, '--json', json], root);
  assert.equal(r.status, 0, r.stderr); assert.equal(r.stderr, '');
  assert.deepEqual(JSON.parse(fs.readFileSync(json, 'utf8')).cells.map((c) => `${c.test}|${c.platform}`).sort(), keys);
  // frame-ink: the same cells compared.
  r = run(['frame-ink', 'shapes', ...rr, '--refs', 'tools/wpt/refs/rev', '--json', path.join(root, 'f.json')], root);
  assert.equal(r.status, 0, r.stderr); assert.equal(r.stderr, '');
  assert.match(r.stdout, /scored cells compared 3 \(skipped: no file \/ width mismatch 0\)/);
  // doc-audit: judges each cell, and an extra shape as unscored.
  write(path.join(root, 't.json'), JSON.stringify({ rows: [['b', 1, 'shapes', 'css-a/a', 'web', 'P 1'], ['b', 2, 'shapes', 'css-b/c', 'android', 'P 0.9'], ['b', 3, 'shapes', 'css-a/noref', 'web', 'unscored'], ['b', 4, 'shapes', 'css-a/pnull', 'ios', 'unscored']] }));
  const out = [];
  assert.equal(docAudit(['cells', '--cells', path.join(root, 't.json'), ...rr.slice(0, 2)], { env: {}, ownRoot: root, out: { write: (x) => out.push(x) } }), 0, out.join(''));
  // What the census refuses beyond loadRun, by name: wrong types no writer
  // produces (loadRun drops them in silence) and a section dir without a
  // manifest (loadRun counts it as a section with no cells). A null result
  // is refused by both (loadRun throws).
  const base = JSON.stringify(m);
  const beyond = [
    [{ 'css/css-a/z.html': 5 }, /a result that is not an object/],
    [{ 'css/css-a/z.html': { browserRef: 'x' } }, /a browserRef that is not an object/],
    [{ 'css/css-a/z.html': { browserRef: { diffs: [] } } }, /a browserRef\.diffs that is not an object/],
    [{ 'css/css-a/z.html': { browserRef: { diffs: { 'android-ref': 'x' } } } }, /a platform diff that is not an object/],
  ];
  for (const [res, re] of beyond) {
    const mm = JSON.parse(base); Object.assign(mm.wpt.results, res); fs.writeFileSync(mp, JSON.stringify(mm));
    assert.doesNotThrow(() => loadRun(dir), 'loadRun reads it');
    assert.throws(() => checkRun(dir), re);
  }
  const mm = JSON.parse(base); mm.wpt.results['css/css-a/z.html'] = null; fs.writeFileSync(mp, JSON.stringify(mm));
  assert.throws(() => loadRun(dir)); assert.throws(() => checkRun(dir), /a result that is not an object/);
  fs.writeFileSync(mp, base);
  fs.mkdirSync(path.join(dir, 'sections', 'css-c'));
  assert.equal(loadRun(dir).sections['css-c'].hasManifest, false);
  assert.throws(() => checkRun(dir), /css-c\/manifest\.json: missing/);
});
