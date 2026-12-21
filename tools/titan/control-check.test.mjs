// tools/titan/control-check.test.mjs — pins for the shared byte-identity control (control-check.mjs + -lib).
//
// What is pinned, and how each kind runs:
//   - unit (CI): the plan view, the pixel compare, tests.list order, the id-counter split;
//   - end to end on synthetic runs built in os.tmpdir() (CI): every capture class (identical, re-encoded,
//     carrier, ring-fenced before may-move, may-move, leak, absent before/after, MISSING carrier), the wire
//     (renumbered, unexplained shift, (LEAK) tag, vanished doc), the scope and usage refusals, withdrawn carriers,
//     and a plan for a wave that does not exist (forward use);
//   - differential (CI): the frozen wave-55 copy (tracked) and the vendored wave-56 copy, each run from a
//     mktemp mirror, against the shared tool on the same synthetic runs — stdout, stderr, exit code, --json equal;
//   - committed-record (CI): the wave-56 calibration's §3 --no-plan/--lane refusal line, byte for byte;
//   - local-run goldens (run ids in fixtures/control-check/goldens.json): wave-55 control-final-union.{txt,json}
//     IDENTICAL; the wave-56 calibration pairs by PROJECTION(calibration-quoted-lines); the wave-55 opening
//     control (written by the wave-54 copy) by PROJECTION(v1-keys).
// Every test was shown able to fail by a mutation (lane note, MUTATIONS).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawn, spawnSync } from 'node:child_process';
import { REPO_ROOT, TITAN_DIR, requireSharp, sha256File } from './gate-common.mjs';
import { localRunOrSkip } from './gate-testkit.mjs';
import { planView, comparePixels, testsListOrder, splitIdCounter, controlCheck, USAGE, NO_PLAN_LANE_REFUSAL, NO_PLAN_BANNER } from './control-check-lib.mjs';

const CLI = path.join(TITAN_DIR, 'control-check.mjs');
const FIX = path.join(TITAN_DIR, 'fixtures', 'control-check');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const GOLDENS_SRC = 'tools/titan/fixtures/control-check/goldens.json';
const sharp = requireSharp();
const tmpRoot = fs.mkdtempSync(path.join(os.tmpdir(), 'control-check-'));
let seq = 0;
const freshDir = (label) => { const d = path.join(tmpRoot, `${label}-${seq++}`); fs.mkdirSync(d, { recursive: true }); return d; };

// Spawn a CLI (the shared one by default) and collect everything a reader sees.
function run(args, { script = CLI, cwd = REPO_ROOT, env } = {}) {
  const r = spawnSync(process.execPath, [script, ...args], { encoding: 'utf8', cwd, env: env ? { ...process.env, ...env } : process.env });
  return { code: r.status, stdout: r.stdout, stderr: r.stderr };
}

// A tiny solid PNG; `nudge` moves one channel of pixel 0, `level` changes only the encoding.
async function png(file, { w = 4, h = 4, rgba = [200, 30, 30, 255], nudge = 0, level = 6 } = {}) {
  const buf = Buffer.alloc(w * h * 4);
  for (let i = 0; i < w * h; i++) buf.set(rgba, i * 4);
  if (nudge) buf[0] = (buf[0] + nudge) % 256;
  fs.mkdirSync(path.dirname(file), { recursive: true });
  await sharp(buf, { raw: { width: w, height: h, channels: 4 } }).png({ compressionLevel: level }).toFile(file);
}

// A synthetic run: spec = { [sec]: { tests: [t…], caps: { web|ios|android: { t: pngOpts | null } }, ir: { t: doc | null } } }.
// Stems are wpt__<sec>__<t>; a null entry means "this side has no such file". Run names carry no wave id.
async function makeRun(root, name, spec) {
  for (const [sec, s] of Object.entries(spec)) {
    const sdir = path.join(root, name, 'sections', sec);
    fs.mkdirSync(sdir, { recursive: true });
    fs.writeFileSync(path.join(sdir, 'tests.list'), (s.tests || []).map((t) => `css/${sec}/${t}.html`).join('\n') + '\n');
    const dirs = { web: 'screenshots', ios: 'ios-screenshots', android: 'android-screenshots' };
    for (const [pf, caps] of Object.entries(s.caps || {})) {
      for (const [t, opts] of Object.entries(caps)) if (opts) await png(path.join(sdir, dirs[pf], `wpt__${sec}__${t}.png`), opts);
    }
    for (const [t, doc] of Object.entries(s.ir || {})) {
      if (!doc) continue;
      fs.mkdirSync(path.join(sdir, 'per-test-ir'), { recursive: true });
      fs.writeFileSync(path.join(sdir, 'per-test-ir', `wpt__${sec}__${t}.json`), JSON.stringify(doc));
    }
  }
  return path.join(root, name);
}

// An IR document whose components are numbered from `start` by the section counter.
const doc = (start, n, extra = {}) => ({ components: Array.from({ length: n }, (_, i) => ({ id: `div-${start + i}`, ...(i ? { parent: `div-${start}` } : {}) })), ...extra });
const all3 = (o) => ({ web: { ...o }, ios: { ...o }, android: { ...o } });

// The rich pair: every class at once, in section css-a, plus an all-identical css-b.
async function richPair(root) {
  const base = {}; for (const t of ['t0', 't1', 't2', 't3', 't4', 't5', 't8', 't9']) base[t] = {};
  const preCaps = all3(base); preCaps.web.t6 = {};
  const postCaps = all3(base); postCaps.web.t7 = {};
  postCaps.web.t1 = { level: 0 };                    // same pixels, other bytes: re-encoded
  postCaps.android.t2 = { nudge: 3 };                // carrier
  postCaps.android.t3 = { nudge: 4 };                // ring-fenced AND may-move: ring-fenced wins
  postCaps.android.t4 = { nudge: 5 };                // may-move
  postCaps.ios.t5 = { nudge: 6 };                    // leak
  postCaps.ios.t8 = { nudge: 7 };                    // a withdrawn carrier: leak again
  postCaps.android.t9 = { w: 5 };                    // may-move with a size mismatch (px Infinity → null)
  const tests = ['t0', 't1', 't2', 't3', 't4', 't5'];
  const preIr = { t0: doc(1, 2), t1: doc(3, 2), t2: doc(5, 1), t3: doc(6, 1), t4: doc(7, 2), t5: doc(9, 1), 'zz-extra': doc(1, 1) };
  // t0 (a wire carrier) gains one component; t1 and t2 shift +1 (renumbered); t3 changes content AND gains one
  // (a leak that shifts the counter); t4 then shifts +2 (renumbered, explained partly by a LEAK); t5 vanishes.
  const postIr = { t0: doc(1, 3), t1: doc(4, 2), t2: doc(6, 1), t3: doc(7, 2, { changed: true }), t4: doc(9, 2), t5: null, 'zz-extra': doc(1, 1) };
  const ident = { tests: ['u0'], caps: all3({ u0: {} }), ir: { u0: doc(1, 1) } };
  const pre = await makeRun(root, 'prev', { 'css-a': { tests, caps: preCaps, ir: preIr }, 'css-b': ident });
  const post = await makeRun(root, 'cur', { 'css-a': { tests, caps: postCaps, ir: postIr }, 'css-b': ident });
  // A component PNG (…__1.png) that differs is not a composed capture and must be ignored.
  await png(path.join(pre, 'sections', 'css-a', 'screenshots', 'wpt__css-a__t0__1.png'));
  await png(path.join(post, 'sections', 'css-a', 'screenshots', 'wpt__css-a__t0__1.png'), { nudge: 9 });
  const s = (t) => `wpt__css-a__${t}`;
  const plan = {
    lanes: { 'LX-demo': { captureCarriers: { android: [s('t2')] }, wireCarriers: [s('t0')], mayMove: { android: [s('t4')] } } },
    unionCaptureCarriers: { web: [], ios: [s('t8')], android: [s('t2')] },
    unionWireCarriers: [s('t0')],
    unionMayMoveCaptures: { android: [s('t3'), s('t4'), s('t9')] },
    ringFenced: { captures: { android: [s('t3')] } },
    probeDecisions: { reverted: [{ carriersWithdrawn: { captures: { ios: [s('t8')] }, wire: [] } }] },
  };
  return { pre, post, plan };
}

const writePlan = (file, plan) => { fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, JSON.stringify(plan)); return file; };

// git's blob id of a file's bytes — pins which frozen copy the differential ran, without calling git.
const gitBlob = (file) => { const b = fs.readFileSync(file); return crypto.createHash('sha1').update(`blob ${b.length}\0`).update(b).digest('hex'); };

// A scratch mirror for a frozen per-wave copy (CONTRACT §2): it finds score-gate.mjs two levels up, its plan
// at <m>/tools/titan/results/<planDir>/expectations.json and sharp through <m>/node_modules (a link inside the
// mirror). Returns the mirrored script path; `plan` (or null) is written where the copy reads it.
function mirror(frozen, plan) {
  const m = freshDir('mirror');
  const src = path.join(REPO_ROOT, frozen.path);
  assert.equal(gitBlob(src), frozen.blob, `${frozen.path} is not the frozen oracle the goldens name`);
  const gateDir = path.join(m, 'tools', 'titan', 'results', `${frozen.planDir.replace('-plan', '')}-gate`);
  fs.mkdirSync(gateDir, { recursive: true });
  fs.copyFileSync(path.join(TITAN_DIR, 'score-gate.mjs'), path.join(m, 'tools', 'titan', 'score-gate.mjs'));
  const script = path.join(gateDir, 'control-check.mjs');
  fs.copyFileSync(src, script);
  fs.symlinkSync(path.join(REPO_ROOT, 'node_modules'), path.join(m, 'node_modules'));
  const planFile = path.join(m, 'tools', 'titan', 'results', frozen.planDir, 'expectations.json');
  if (plan) writePlan(planFile, plan);
  return { script, planFile };
}

// Run the oracle and the shared tool on the same arguments and assert every observable is byte-equal.
function assertSameAsFrozen(frozenScript, args, sharedPlanArgs, label) {
  const ja = path.join(freshDir('ja'), 'a.json'), jb = path.join(freshDir('jb'), 'b.json');
  const a = run([...args, '--json', ja], { script: frozenScript });
  const b = run([...args, ...sharedPlanArgs, '--json', jb]);
  assert.equal(b.stdout, a.stdout, `${label}: stdout`);
  assert.equal(b.stderr, a.stderr, `${label}: stderr`);
  assert.equal(b.code, a.code, `${label}: exit code`);
  assert.equal(fs.existsSync(jb), fs.existsSync(ja), `${label}: --json written or not`);
  if (fs.existsSync(ja)) assert.equal(fs.readFileSync(jb, 'utf8'), fs.readFileSync(ja, 'utf8'), `${label}: --json bytes`);
  return a;
}

test('the CLI runs through a symlink in os.tmpdir(): no arguments → exit 2 with the usage line', () => {
  const link = path.join(freshDir('link'), 'cc.mjs');
  fs.symlinkSync(CLI, link);
  const r = run([], { script: link });
  assert.equal(r.code, 2);
  assert.ok(r.stderr.startsWith(USAGE + '\n  REFUSED — '), r.stderr);
});

test('planView: union vs lane, withdrawn carriers subtracted (count with duplicates), missing keys read empty, unknown lane', () => {
  const exp = {
    lanes: { A: { captureCarriers: { ios: ['x', 'w'] }, wireCarriers: ['wx'], mayMove: { ios: ['m'] } } },
    unionCaptureCarriers: { ios: ['x', 'w', 'y'] }, unionWireCarriers: ['wx', 'wy'],
    unionMayMoveCaptures: { ios: ['um'] }, ringFenced: { captures: { android: ['r'] } },
    probeDecisions: { reverted: [{ carriersWithdrawn: { captures: { ios: ['w'] }, wire: ['wy'] } }, { carriersWithdrawn: { captures: { ios: ['w'] } } }] },
  };
  const u = planView(exp, undefined);
  assert.deepEqual(u.carriers, { ios: ['x', 'y'] });
  assert.deepEqual([...u.wireCarriers], ['wx']);
  assert.equal(u.withdrawnLine, "carriers withdrawn by the probe's reverts: 2 capture stem(s), 1 wire stem(s)");
  assert.deepEqual([...u.mayMove('ios')], ['um']);
  assert.deepEqual([...u.ringCaps('android')], ['r']);
  const l = planView(exp, 'A');
  assert.deepEqual(l.carriers, { ios: ['x'] });
  assert.deepEqual([...l.mayMove('ios')], ['m'], 'a lane reads its own mayMove, not the union');
  // A wave-53/54-shaped plan: no may-move, no ring-fence, no reverts — nothing extra is allowed, no line.
  const old = planView({ lanes: {}, unionCaptureCarriers: { web: ['a'] }, unionWireCarriers: [] });
  assert.equal(old.withdrawnLine, null);
  assert.equal(old.mayMove('web').size + old.ringCaps('web').size, 0);
  assert.equal(planView(null).carriers.web.length, 0, '--no-plan: the empty plan');
  assert.equal(planView(exp, 'B').error, 'no lane B in expectations.json (have A)');
  // Inherited object members are not lanes (skeptic round S6): each refuses like any lane the plan lacks.
  for (const k of ['constructor', 'toString', '__proto__', 'hasOwnProperty']) assert.equal(planView(exp, k).error, `no lane ${k} in expectations.json (have A)`, k);
});

test('comparePixels: equal → null; any channel (alpha too) counts; a size mismatch is px Infinity', () => {
  const img = (w, h, px) => ({ info: { width: w, height: h }, data: Uint8Array.from(px) });
  assert.equal(comparePixels(img(1, 2, [1, 2, 3, 4, 5, 6, 7, 8]), img(1, 2, [1, 2, 3, 4, 5, 6, 7, 8])), null);
  assert.deepEqual(comparePixels(img(1, 2, [1, 2, 3, 4, 5, 6, 7, 8]), img(1, 2, [1, 2, 3, 9, 5, 6, 7, 1])), { px: 2, maxDelta: 7 });
  assert.deepEqual(comparePixels(img(1, 1, [0, 0, 0, 0]), img(2, 1, [0, 0, 0, 0, 0, 0, 0, 0])), { px: Infinity, maxDelta: 255, note: 'size 1x1 vs 2x1' });
});

test('testsListOrder and splitIdCounter: the stems and counters the renumbering rule reads', () => {
  const o = testsListOrder('css/css-a/x.html\ncss/css-a/sub/y.htm\n\ncss/css-a/z.xht\n');
  assert.deepEqual([...o], [['wpt__css-a__x', 0], ['wpt__css-a__sub__y', 1], ['wpt__css-a__z.xht', 2]]);
  assert.deepEqual(splitIdCounter('div-12'), { base: 'div', num: 12 });
  assert.deepEqual(splitIdCounter('a-b-7'), { base: 'a-b', num: 7 });
  assert.ok(Number.isNaN(splitIdCounter('div-').num) && splitIdCounter('div-').base === 'div-');
  assert.ok(Number.isNaN(splitIdCounter('div-1x').num));
  assert.ok(Number.isNaN(splitIdCounter('plain').num));
});

test('identity holds (exit 0) and a re-encoded capture is not a change', async () => {
  const root = freshDir('ident');
  const caps = all3({ a: {}, b: {} });
  const pre = await makeRun(root, 'prev', { 'css-q': { tests: ['a', 'b'], caps, ir: { a: doc(1, 1) } } });
  const post = await makeRun(root, 'cur', { 'css-q': { tests: ['a', 'b'], caps: { ...caps, ios: { a: {}, b: { level: 0 } } }, ir: { a: doc(1, 1) } } });
  const fa = path.join(pre, 'sections/css-q/ios-screenshots/wpt__css-q__b.png'), fb = path.join(post, 'sections/css-q/ios-screenshots/wpt__css-q__b.png');
  assert.notEqual(sha256File(fa), sha256File(fb), 'precondition: the re-encoded PNG differs in bytes');
  const r = run([pre, post, '--no-plan']);
  assert.equal(r.code, 0, r.stdout + r.stderr);
  assert.match(r.stdout, /^total ios: 2 compared · 1 identical · 1 re-encoded · 0 changed \(0 carriers, 0 may-move, 0 ring-fenced\)$/m);
  assert.match(r.stdout, /\nCONTROL HOLDS: every changed capture and wire document is a carrier the plan named\n$/);
});

test('the same run on both sides refuses (exit 2, one line, no row): path, alias, trailing slash, letter case, a linked section', async () => {
  const root = freshDir('self');
  const caps = all3({ a: {} });
  const pre = await makeRun(root, 'prev', { 'css-q': { tests: ['a'], caps, ir: { a: doc(1, 1) } }, 'css-p': { tests: ['a'], caps } });
  const alias = path.join(root, 'alias'); fs.symlinkSync(pre, alias);
  const self = (x, y) => `REFUSED — ${x} and ${y} are the same run dir: a control of a run against itself compares every capture with itself and holds; compare two different runs (exit 2)\n`;
  const spellings = [[pre, pre], [alias, pre], [pre, pre + '/'], ['prev', pre]];
  // Another letter case names the same directory only on a case-insensitive volume (macOS default; not CI's ext4).
  const upper = path.join(root, 'PREV');
  if (fs.existsSync(upper)) spellings.push([upper, pre]);
  for (const [x, y] of spellings) {
    const jf = path.join(root, `j-${seq++}.json`);
    for (const plan of [['--no-plan'], ['--exp', writePlan(path.join(root, `p-${seq++}.json`), { lanes: {} })]]) {
      const r = run([x, y, ...plan, '--json', jf, '--runs-root', root]);
      assert.equal(r.code, 2, `${x} vs ${y}: ${r.stdout}${r.stderr}`);
      assert.equal(r.stdout, '', 'refused before the --no-plan banner or any row');
      assert.equal(r.stderr, self(x, y));
      assert.equal(fs.existsSync(jf), false, 'no --json record');
    }
  }
  // One level down: a post run whose sections/css-q/screenshots IS the pre run's (a link) — those captures would
  // be compared with themselves; refused before any row although css-p differs genuinely.
  const post = await makeRun(root, 'cur', { 'css-q': { tests: ['a'], caps: { ios: { a: {} }, android: { a: {} } }, ir: { a: doc(1, 1) } }, 'css-p': { tests: ['a'], caps: all3({ a: { nudge: 3 } }) } });
  fs.symlinkSync(path.join(pre, 'sections/css-q/screenshots'), path.join(post, 'sections/css-q/screenshots'));
  const linked = run([pre, post, '--no-plan']);
  assert.equal(linked.code, 2, linked.stdout + linked.stderr);
  assert.equal(linked.stdout, NO_PLAN_BANNER + '\n', 'the banner only (it precedes the scope read, as in every copy), no row');
  assert.equal(linked.stderr, `REFUSED — css-q/screenshots of ${pre} and ${post} are the same directory: a control of captures against themselves compares nothing and holds; compare two different runs (exit 2)\n`);
  // The IR side of the same check (closing step, verify4 M5): a byte copy of the pre run is a different run and
  // holds; once its css-q/per-test-ir is a link to the pre run's, the IR documents would be compared with
  // themselves, so the control refuses before any row.
  const irl = path.join(root, 'irl'); fs.cpSync(pre, irl, { recursive: true });
  const copyRun = run([pre, irl, '--no-plan']);
  assert.equal(copyRun.code, 0, `a byte copy is two runs and holds: ${copyRun.stdout}${copyRun.stderr}`);
  assert.match(copyRun.stdout, /\nCONTROL HOLDS/);
  fs.rmSync(path.join(irl, 'sections/css-q/per-test-ir'), { recursive: true });
  fs.symlinkSync(path.join(pre, 'sections/css-q/per-test-ir'), path.join(irl, 'sections/css-q/per-test-ir'));
  const irLinked = run([pre, irl, '--no-plan']);
  assert.equal(irLinked.code, 2, irLinked.stdout + irLinked.stderr);
  assert.equal(irLinked.stdout, NO_PLAN_BANNER + '\n', 'the banner only, no row');
  assert.equal(irLinked.stderr, `REFUSED — css-q/per-test-ir of ${pre} and ${irl} are the same directory: a control of captures against themselves compares nothing and holds; compare two different runs (exit 2)\n`);
  // Library callers: without io.samePath the resolved paths are compared; with it, the io decides.
  const io = { listDir: () => null, exists: () => false, sha1: () => '', readText: () => '', decode: async () => null };
  const lib = (pre2, post2, extra = {}) => controlCheck({ preId: 'p', postId: 'q', pre: pre2, post: post2, noPlan: true }, { ...io, ...extra });
  for (const r of [await lib('/r/x', '/r/x/'), await lib('/r/x', '/r/y', { samePath: () => true })]) {
    assert.equal(r.code, 2);
    assert.deepEqual(r.events, [{ fd: 2, text: 'REFUSED — p and q are the same run dir: a control of a run against itself compares every capture with itself and holds; compare two different runs (exit 2)' }]);
  }
  const apart = await lib('/r/x', '/r/y');
  assert.equal(apart.code, 2);
  assert.match(apart.events.at(-1).text, /no section to compare/, 'different runs go on to the scope checks');
  // The frozen wave-56 copy holds on the same run (exit 0): the difference the note documents.
  const { script } = mirror(GOLDENS.frozen.wave56, null);
  const frozen = run([pre, pre, '--no-plan'], { script });
  assert.equal(frozen.code, 0, frozen.stderr);
  assert.match(frozen.stdout, /CONTROL HOLDS/);
});

test('every class on one pair: carrier, ring-fenced before may-move, may-move, leaks, absent before/after, withdrawn, wire rules', async () => {
  const root = freshDir('rich');
  const { pre, post, plan } = await richPair(root);
  const json = path.join(root, 'out.json');
  const r = run([pre, post, '--exp', writePlan(path.join(root, 'plan.json'), plan), '--json', json]);
  assert.equal(r.code, 1, r.stdout + r.stderr);
  const out = JSON.parse(fs.readFileSync(json, 'utf8'));
  const stems = (xs) => xs.map((x) => `${x.platform ?? ''}:${x.stem}${x.note ? ' ' + x.note : ''}`).sort();
  assert.deepEqual(stems(out.leaks), ['ios:wpt__css-a__t5', 'ios:wpt__css-a__t8', 'web:wpt__css-a__t6 absent after', 'web:wpt__css-a__t7 absent before']);
  assert.deepEqual(stems(out.ringFenced), ['android:wpt__css-a__t3'], 'ring-fenced is read before may-move');
  assert.deepEqual(stems(out.mayMove), ['android:wpt__css-a__t4', 'android:wpt__css-a__t9 size 4x4 vs 5x4']);
  assert.equal(out.mayMove.find((m) => m.stem.endsWith('t9')).px, null, 'size mismatch: px Infinity serialises as null');
  // Inherited quirk, pinned (lane note FOLLOW-UPS): a size mismatch carries a note, and the printer reads any
  // note as "one side only", so this may-move capture is PRINTED as LEAK although it is not counted as one.
  assert.match(r.stdout, /^ {6}LEAK {2}wpt__css-a__t9 {2}size 4x4 vs 5x4$/m);
  assert.deepEqual(out.sections['css-a'].android.carriers, ['wpt__css-a__t2']);
  assert.deepEqual(out.totals.web, { compared: 9, identical: 8, reencoded: 1, changed: 2, carriers: 0, mayMove: 0, ringFenced: 0 });
  assert.deepEqual(stems(out.wireLeaks), [':wpt__css-a__t3', ':wpt__css-a__t5 absent after']);
  assert.deepEqual(out.wireRenumbered.map((x) => [x.stem, x.shift, x.explainedBy.join(', ')]), [
    ['wpt__css-a__t1', 1, 'wpt__css-a__t0 +1'], ['wpt__css-a__t2', 1, 'wpt__css-a__t0 +1'],
    ['wpt__css-a__t4', 2, 'wpt__css-a__t0 +1, wpt__css-a__t3 +1 (LEAK)'],
  ]);
  assert.deepEqual(out.wire, { compared: 8, changed: 3, renumbered: 3 });
  assert.match(r.stdout, /^carriers withdrawn by the probe's reverts: 1 capture stem\(s\), 0 wire stem\(s\)$/m);
  assert.match(r.stdout, /^ {6}RING-FENCED {2}wpt__css-a__t3 {2}1 px, max channel delta 4 {2}— report plainly in the PR$/m);
  assert.match(r.stdout, /^ {6}may-move {2}wpt__css-a__t4 {2}1 px, max channel delta 5 {2}\(L6 band: its score is bound by R5\)$/m);
  assert.match(r.stdout, /\nCONTROL FAILED: 4 capture\(s\) and 2 wire document\(s\) changed outside the carriers\n$/);
});

test('a vanished CARRIER refuses (exit 2) after --json is written; a vanished non-carrier is a counted leak', async () => {
  const root = freshDir('missing');
  const pre = await makeRun(root, 'prev', { 'css-m': { tests: ['a', 'b'], caps: { android: { a: {}, b: {} } } } });
  const post = await makeRun(root, 'cur', { 'css-m': { tests: ['a', 'b'], caps: { android: { a: {} } } } });
  const json = path.join(root, 'out.json');
  const plan = writePlan(path.join(root, 'plan.json'), { lanes: {}, unionCaptureCarriers: { android: ['wpt__css-m__b'] }, unionWireCarriers: [] });
  const r = run([pre, post, '--exp', plan, '--json', json]);
  assert.equal(r.code, 2);
  assert.match(r.stdout, /^ {6}MISSING {2}wpt__css-m__b {2}absent after \(a carrier: it may change, never vanish\)$/m);
  assert.equal(r.stderr, 'REFUSED — 1 carrier capture(s) present on one side only (android wpt__css-m__b absent after): a carrier that was not captured was not compared (exit 2)\n');
  assert.ok(fs.existsSync(json), 'the JSON record is written before the refusal (as every copy did)');
  const bare = run([pre, post, '--no-plan']);
  assert.equal(bare.code, 1);
  assert.match(bare.stdout, /^ {6}LEAK {2}wpt__css-m__b {2}absent after$/m);
  // A carrier present on BOTH sides whose size changed is a counted carrier change, not MISSING (skeptic round S8).
  const kpre = await makeRun(root, 'kprev', { 'css-k': { tests: ['t'], caps: { android: { t: {} } } } });
  const kpost = await makeRun(root, 'kcur', { 'css-k': { tests: ['t'], caps: { android: { t: { w: 5 } } } } });
  const kjson = path.join(root, 'k.json');
  const k = run([kpre, kpost, '--exp', writePlan(path.join(root, 'k.plan.json'), { unionCaptureCarriers: { android: ['wpt__css-k__t'] } }), '--json', kjson]);
  assert.equal(k.code, 0, k.stdout + k.stderr);
  assert.ok(!k.stdout.includes('MISSING'), k.stdout);
  const kout = JSON.parse(fs.readFileSync(kjson, 'utf8'));
  assert.deepEqual([kout.totals.android.carriers, kout.missingCarriers.length, kout.sections['css-k'].android.carriers], [1, 0, ['wpt__css-k__t']]);
});

test('scope refusals: a section in one run only, a mistyped --sections, a listed section that compared 0 captures', async () => {
  const root = freshDir('scope');
  // css-t: a second comparable section; css-o: every capture on one side only (compared 0, but leaks were read).
  const pre = await makeRun(root, 'prev', { 'css-s': { tests: ['a'], caps: all3({ a: {} }) }, 'css-only': { tests: ['a'], caps: all3({ a: {} }) }, 'css-e': { tests: [], ir: { a: doc(1, 1) } }, 'css-t': { tests: ['a'], caps: all3({ a: {} }) }, 'css-o': { tests: ['a', 'b'], caps: { web: { a: {} } } } });
  const post = await makeRun(root, 'cur', { 'css-s': { tests: ['a'], caps: all3({ a: {} }) }, 'css-e': { tests: [], ir: { a: doc(1, 1) } }, 'css-t': { tests: ['a'], caps: all3({ a: {} }) }, 'css-o': { tests: ['a', 'b'], caps: { web: { b: {} } } } });
  const one = run([pre, post, '--no-plan', '--sections', 'css-s,css-only']);
  assert.equal(one.code, 2);
  assert.match(one.stderr, /^REFUSED — section\(s\) css-only absent from .*cur: a section that cannot be compared is not "unchanged"/);
  const unl = run([pre, post, '--no-plan']);
  assert.equal(unl.code, 2, 'unlisted: the union of both runs is the scope');
  assert.equal(run([pre, post, '--no-plan', '--sections', 'css-typo']).code, 2);
  const json = path.join(root, 'out.json');
  const empty = run([pre, post, '--no-plan', '--sections', 'css-e', '--json', json]);
  assert.equal(empty.code, 2);
  assert.equal(empty.stderr, 'REFUSED — section(s) css-e compared 0 captures: nothing was read there (exit 2)\n');
  assert.ok(!fs.existsSync(json), 'refused before the JSON is written');
  assert.equal(run([pre, post, '--no-plan', '--sections', 'css-s']).code, 0);
  // --sections is read in the order typed (skeptic round S2: the one place the wave-53/54 and wave-55 copies differ).
  const typed = run([pre, post, '--no-plan', '--sections', 'css-t,css-s']);
  assert.equal(typed.code, 0, typed.stderr);
  assert.deepEqual(typed.stdout.split('\n').filter((l) => l.startsWith('css-')).map((l) => l.split(' ')[0]), ['css-t', 'css-t', 'css-t', 'css-s', 'css-s', 'css-s']);
  // Zero compared but leaks read is a leak (exit 1), not the zero-compared refusal (skeptic round S2).
  const oneSided = run([pre, post, '--no-plan', '--sections', 'css-o']);
  assert.equal(oneSided.code, 1, oneSided.stderr);
  assert.match(oneSided.stdout, /^ {6}LEAK {2}wpt__css-o__a {2}absent after\n {6}LEAK {2}wpt__css-o__b {2}absent before$/m);
  // Two runs whose sections/ is empty compared nothing: a refusal, not CONTROL HOLDS (skeptic round S4).
  const ea = path.join(root, 'empty-a'), eb = path.join(root, 'empty-b');
  for (const d of [ea, eb]) fs.mkdirSync(path.join(d, 'sections'), { recursive: true });
  const none = run([ea, eb, '--no-plan']);
  assert.equal(none.code, 2, none.stdout);
  assert.equal(none.stderr, `REFUSED — no section to compare: ${ea} and ${eb} have no sections/<sec> directory (exit 2)\n`);
  assert.ok(!none.stdout.includes('CONTROL HOLDS'));
});

test('usage refusals (exit 2): no plan flag, two plan flags, a flag without its value, unknown flag/lane, missing run or plan', async () => {
  const root = freshDir('usage');
  const pre = await makeRun(root, 'prev', { 'css-u': { tests: ['a'], caps: { web: { a: {} } } } });
  // A byte copy, not `pre` twice: the same run on both sides is itself a refusal (round 4) and would mask these.
  const twin = path.join(root, 'twin'); fs.cpSync(pre, twin, { recursive: true });
  const plan = writePlan(path.join(root, 'plan.json'), { lanes: { A: {} } });
  const cases = [
    [[pre, twin], 'no plan named'],
    [[pre, twin, '--no-plan', '--exp', plan], 'exactly one of'],
    [[pre, twin, '--wave', '55', '--exp', plan], 'exactly one of'],
    [[pre, twin, '--no-plan', '--json'], '--json given without a value'],
    [[pre, twin, '--exp', plan, '--sections', '--json', 'x'], '--sections given without a value'],
    [[pre, twin, '--no-plan', '--bogus'], 'unknown flag(s): --bogus'],
    [[pre, path.join(root, 'nope'), '--no-plan'], 'no run dir with sections/'],
    [[pre, twin, '--exp', path.join(root, 'nope.json')], 'plan not found'],
    [[pre, twin, '--wave', '9x'], '--wave wants a wave number'],
    [[pre, '--no-plan'], 'want two runs'],
    // skeptic round S5: a flag given twice refuses instead of the first occurrence silently winning.
    [[pre, twin, '--exp', plan, '--exp', plan], 'given more than once: --exp'],
    [[pre, twin, '--no-plan', '--sections', 'css-u', '--sections', 'typo'], 'given more than once: --sections'],
    [[pre, twin, '--no-plan', '--no-plan'], 'given more than once: --no-plan'],
    // skeptic round S6: an empty value, and a plan file that is not a JSON object.
    [[pre, twin, '--no-plan', '--json', ''], 'given an empty value: --json'],
    [[pre, twin, '--exp', writePlan(path.join(root, 'null.json'), null)], 'is not a JSON object (got null)'],
    [[pre, twin, '--exp', writePlan(path.join(root, 'arr.json'), [])], 'is not a JSON object (got an array)'],
    [[pre, twin, '--exp', writePlan(path.join(root, 'str.json'), 'x')], 'is not a JSON object (got string)'],
    [[pre, twin, '--exp', writePlan(path.join(root, 'zero.json'), 0)], 'is not a JSON object (got number)'],
  ];
  for (const [args, want] of cases) {
    const r = run(args);
    assert.equal(r.code, 2, `${args.join(' ')}: ${r.stderr}`);
    assert.ok(r.stderr.startsWith(USAGE + '\n  REFUSED — ') && r.stderr.includes(want), `${args.join(' ')} → ${r.stderr}`);
    assert.equal(r.stdout, '', 'a usage refusal prints nothing on stdout');
  }
  const lane = run([pre, twin, '--exp', plan, '--lane', 'Z']);
  assert.equal(lane.code, 2);
  assert.equal(lane.stderr, 'no lane Z in expectations.json (have A)\n');
  const proto = run([pre, twin, '--exp', plan, '--lane', 'constructor']);
  assert.equal(proto.code, 2, 'an inherited member is not a lane (skeptic round S6)');
  assert.equal(proto.stderr, 'no lane constructor in expectations.json (have A)\n');
});

test('committed record: the wave-56 calibration §3 --no-plan/--lane refusal line, byte for byte (synthetic runs)', async () => {
  const cal = fs.readFileSync(path.join(REPO_ROOT, GOLDENS.calibration.file), 'utf8');
  const line = cal.split('\n').find((l) => l.startsWith('--no-plan with --lane: exit 2 — '));
  assert.ok(line, 'the vendored calibration record has its §3 line 2');
  const root = freshDir('cal3');
  const pre = await makeRun(root, 'prev', { 'css-c': { tests: ['a'], caps: { web: { a: {} } } } });
  const twin = path.join(root, 'twin'); fs.cpSync(pre, twin, { recursive: true });
  const r = run([pre, twin, '--no-plan', '--lane', 'L1']);
  assert.equal(r.code, 2);
  assert.equal(r.stderr, line.slice('--no-plan with --lane: exit 2 — '.length) + '\n');
  assert.equal(NO_PLAN_LANE_REFUSAL + '\n', r.stderr);
});

test('differential: the frozen wave-55 copy (tracked) and the shared tool agree on synthetic runs (union, lane, refusals)', async () => {
  const root = freshDir('diff55');
  const { pre, post, plan } = await richPair(root);
  const { script, planFile } = mirror(GOLDENS.frozen.wave55, plan);
  const exp = ['--exp', planFile];
  assert.equal(assertSameAsFrozen(script, [pre, post], exp, 'union').code, 1);
  assertSameAsFrozen(script, [pre, post, '--lane', 'LX-demo'], exp, 'lane');
  assertSameAsFrozen(script, [pre, post, '--sections', 'css-b'], exp, 'sections');
  assertSameAsFrozen(script, [pre, post, '--lane', 'nope'], exp, 'unknown lane');
  const half = await makeRun(root, 'half', { 'css-a': { tests: [], caps: { web: { t0: {} } } } });
  assertSameAsFrozen(script, [pre, half], exp, 'scope refusal');
  // A carrier that vanished: the JSON is written, then the refusal (both copies).
  const gone = await makeRun(root, 'gone', { 'css-a': { tests: [], caps: { android: { t0: {} } } }, 'css-b': { tests: [], caps: { android: { u0: {} } } } });
  assert.equal(assertSameAsFrozen(script, [pre, gone], exp, 'missing carrier').code, 2);
});

test('differential: the vendored wave-56 copy and the shared tool agree with --no-plan, with a plan, and on --no-plan --lane', async () => {
  const root = freshDir('diff56');
  const { pre, post, plan } = await richPair(root);
  const { script, planFile } = mirror(GOLDENS.frozen.wave56, plan);
  assert.equal(assertSameAsFrozen(script, [pre, post, '--no-plan'], [], 'no-plan').code, 1);
  // Identity on two DIFFERENT directories (a byte copy): the same dir twice is refused by the shared tool only
  // (a documented difference, round 4 / verdict-integrity S2), so no differential may feed it.
  const twin = path.join(root, 'prev-copy'); fs.cpSync(pre, twin, { recursive: true });
  assertSameAsFrozen(script, [pre, twin, '--no-plan'], [], 'no-plan identity');
  assertSameAsFrozen(script, [pre, post, '--no-plan', '--lane', 'LX-demo'], [], 'no-plan + lane');
  assertSameAsFrozen(script, [pre, post], ['--exp', planFile], 'plan');
});

test('forward use: a plan for a wave that does not exist, passed by --exp, drives the control end to end', async () => {
  const wave = GOLDENS.forwardWave;
  const root = freshDir('forward');
  // The made-up wave's plan lives where a real one would, under a mirrored results/ tree in the temp dir.
  const planFile = writePlan(path.join(root, 'tools', 'titan', 'results', `wave${wave}-plan`, 'expectations.json'), {
    wave: Number(wave),
    lanes: { 'L1-made-up': { captureCarriers: { web: ['wpt__css-f__a'] }, wireCarriers: ['wpt__css-f__a'], mayMove: {} } },
    unionCaptureCarriers: { web: ['wpt__css-f__a'], ios: [], android: [] },
    unionWireCarriers: ['wpt__css-f__a'],
    unionMayMoveCaptures: { ios: ['wpt__css-f__b'] },
  });
  assert.ok(!fs.existsSync(path.join(REPO_ROOT, 'tools', 'titan', 'results', `wave${wave}-plan`)), `wave ${wave} must not exist in this tree`);
  const pre = await makeRun(root, 'synth-open', { 'css-f': { tests: ['a', 'b'], caps: all3({ a: {}, b: {} }), ir: { a: doc(1, 1), b: doc(2, 1) } } });
  const post = await makeRun(root, 'synth-final', { 'css-f': { tests: ['a', 'b'], caps: { web: { a: { nudge: 1 }, b: {} }, ios: { a: {}, b: { nudge: 2 } }, android: { a: {}, b: {} } }, ir: { a: doc(1, 2), b: doc(3, 1) } } });
  const json = path.join(root, 'out.json');
  const r = run(['synth-open', 'synth-final', '--runs-root', root, '--exp', planFile, '--json', json]);
  assert.equal(r.code, 0, r.stdout + r.stderr);
  const out = JSON.parse(fs.readFileSync(json, 'utf8'));
  assert.equal(out.pre, 'synth-open', 'the record echoes the run id as typed');
  assert.equal(out.totals.web.carriers, 1);
  assert.equal(out.totals.ios.mayMove, 1);
  assert.deepEqual(out.wire, { compared: 2, changed: 1, renumbered: 1 });
  const lane = run(['synth-open', 'synth-final', '--runs-root', root, '--exp', planFile, '--lane', 'L1-made-up']);
  assert.equal(lane.code, 1, 'with the lane, the ios may-move is not allowed (the lane has no mayMove)');
  // --wave for a wave this tree does not have refuses; nothing falls back to another wave's plan.
  const w = run(['synth-open', 'synth-final', '--runs-root', root, '--wave', wave]);
  assert.equal(w.code, 2);
  assert.ok(w.stderr.includes('plan not found'), w.stderr);
});

test('no wave literal in the tool code (comment lines exempt) and the vendored files match goldens.json', () => {
  for (const f of ['control-check.mjs', 'control-check-lib.mjs']) {
    const hits = fs.readFileSync(path.join(TITAN_DIR, f), 'utf8').split('\n')
      .map((l, i) => [i + 1, l]).filter(([, l]) => /wave[0-9]{2}/.test(l) && !l.trim().startsWith('//'));
    assert.deepEqual(hits, [], `${f}: a wave literal outside a comment`);
  }
  for (const [rel, v] of Object.entries(GOLDENS.vendored)) {
    assert.equal(sha256File(path.join(FIX, rel)), v.sha256, `${rel} changed since it was vendored`);
    if (v.gitHashObject) assert.equal(gitBlob(path.join(FIX, rel)), v.gitHashObject);
  }
});

// ---- local-run goldens (need the gate runs; skip on CI, FAIL when the runs were pruned) ----

// Run the shared tool on two run ids from goldens.json, ids as typed (the record echoes them).
function runPair(t, pre, post, planArgs) {
  const dirs = [pre, post].map((id) => localRunOrSkip(t, id, { source: GOLDENS_SRC }));
  if (dirs.includes(null)) return null;
  const json = path.join(freshDir('local'), 'out.json');
  const r = run([pre, post, ...planArgs, '--runs-root', path.dirname(dirs[0]), '--json', json]);
  return { ...r, json: fs.existsSync(json) ? fs.readFileSync(json, 'utf8') : null };
}

test('local golden: wave-55 control-final-union.{txt,json} reproduced byte for byte (IDENTICAL)', (t) => {
  const g = GOLDENS.finalUnion;
  const r = runPair(t, g.pre, g.post, ['--wave', g.wave]);
  if (!r) return;
  assert.equal(r.code, g.exit);
  assert.equal(r.stdout + r.stderr, fs.readFileSync(path.join(REPO_ROOT, g.txt), 'utf8'));
  assert.equal(r.json, fs.readFileSync(path.join(REPO_ROOT, g.json), 'utf8'));
});

test('local golden: the wave-56 calibration pairs by PROJECTION(calibration-quoted-lines)', (t) => {
  const cal = fs.readFileSync(path.join(REPO_ROOT, GOLDENS.calibration.file), 'utf8').split('\n');
  for (const p of GOLDENS.calibration.pairs) {
    const at = cal.findIndex((l) => l.startsWith(`## ${p.section}. `));
    assert.ok(at >= 0, `calibration section ${p.section}`);
    const want = []; for (let i = at + 1; i < cal.length && cal[i] !== ''; i++) want.push(cal[i]);
    const r = runPair(t, p.pre, p.post, ['--no-plan']);
    if (!r) return;
    assert.equal(r.code, Number(cal[at].slice(cal[at].lastIndexOf('exit ') + 5)), `pair ${p.section} exit code`);
    const out = JSON.parse(r.json);
    const got = r.stdout.split('\n').filter((l) => l.startsWith('--no-plan:') || l.startsWith('total ') || l.startsWith('wire:'));
    if (want.some((l) => l.startsWith('leaks listed: '))) got.push(`leaks listed: ${out.leaks.length} captures; ${out.wireLeaks.length} wire`);
    assert.deepEqual(got, want, `pair ${p.section}`);
  }
});

test('local golden: the wave-55 opening control (written by the wave-54 copy) by PROJECTION(v1-keys)', (t) => {
  const g = GOLDENS.controlOpen;
  const r = runPair(t, g.pre, g.post, ['--wave', g.wave]);
  if (!r) return;
  assert.equal(r.code, g.exit);
  // v1-keys: the wave-53/54 record has no may-move / ring-fence columns and no missingCarriers / mayMove /
  // ringFenced keys; drop exactly those from the shared output, then compare bytes.
  const txt = (r.stdout + r.stderr).split('\n').map((l) => (l.startsWith('total ') ? l.replace(/, \d+ may-move, \d+ ring-fenced\)$/, ')') : l)).join('\n');
  assert.equal(txt, fs.readFileSync(path.join(REPO_ROOT, g.txt), 'utf8'));
  const j = JSON.parse(r.json);
  for (const k of ['missingCarriers', 'mayMove', 'ringFenced']) delete j[k];
  for (const tot of Object.values(j.totals)) { delete tot.mayMove; delete tot.ringFenced; }
  for (const row of Object.values(j.sections)) for (const pf of Object.values(row)) { delete pf.mayMove; delete pf.ringFenced; }
  assert.equal(JSON.stringify(j, null, 1), fs.readFileSync(path.join(REPO_ROOT, g.json), 'utf8'));
});

// ---- skeptic round: the wire rule, the locale, failures part-way (synthetic, CI) ----

test('wire rule: unexplained shift, content change under an explained shift, zero shift, a new document, tests.list order, unnamed last (+ both frozen copies agree)', async () => {
  const root = freshDir('wire');
  // tests.list order z0, b, a, … is NOT alphabetical; q-extra is not in tests.list (it sorts last).
  const tests = ['z0', 'b', 'a', 'c', 'd', 'f'];
  const caps = all3({ z0: {} });
  const preIr = { z0: doc(1, 1), b: doc(2, 1), a: doc(3, 1), c: doc(4, 1), d: doc(5, 1), 'q-extra': doc(9, 1) };
  // b (the wire carrier) gains one component, so a shifts +1 (renumbered); c shifts +2 with equal content (an
  // unexplained shift: a leak); d shifts +1 but its content changed (a leak); f is new (a leak, +1); q-extra then
  // shifts +2 = b +1 and f +1 (renumbered). z0 is byte-different, content-equal, shift 0 (a leak: shift 0 is no rename).
  const postIr = { z0: doc(1, 1), b: doc(2, 2), a: doc(4, 1), c: doc(6, 1), d: doc(6, 1, { changed: true }), f: doc(7, 1), 'q-extra': doc(11, 1) };
  // css-x (verify round N2): the carrier p LOSES a component, so q shifts -1 (renumbered, printed `shift -1`);
  // r's two ids shift by -1 and 0 (content equal once stripped, but no single shift: a leak); s keeps
  // `components` as a map (keyed by a name, not a counter) and shifts -1 (renumbered).
  const xPre = { p: doc(1, 2), q: doc(3, 1), r: doc(4, 2), s: { components: { k: { id: 'div-6' } } } };
  const xPost = { p: doc(1, 1), q: doc(2, 1), r: { components: [{ id: 'div-3' }, { id: 'div-5', parent: 'div-3' }] }, s: { components: { k: { id: 'div-5' } } } };
  const xs = { tests: ['p', 'q', 'r', 's'], caps: all3({ p: {} }) };
  const pre = await makeRun(root, 'prev', { 'css-w': { tests, caps, ir: preIr }, 'css-x': { ...xs, ir: xPre } });
  const post = await makeRun(root, 'cur', { 'css-w': { tests, caps, ir: postIr }, 'css-x': { ...xs, ir: xPost } });
  fs.writeFileSync(path.join(post, 'sections/css-w/per-test-ir/wpt__css-w__z0.json'), JSON.stringify(doc(1, 1), null, 1));
  const s = (t) => `wpt__css-w__${t}`, x = (t) => `wpt__css-x__${t}`;
  const plan = { lanes: {}, unionCaptureCarriers: { web: [], ios: [], android: [] }, unionWireCarriers: [s('b'), x('p')] };
  const planFile = writePlan(path.join(root, 'plan.json'), plan);
  const json = path.join(root, 'out.json');
  const r = run([pre, post, '--exp', planFile, '--json', json]);
  assert.equal(r.code, 1, r.stdout + r.stderr);
  const out = JSON.parse(fs.readFileSync(json, 'utf8'));
  assert.deepEqual(out.wireLeaks.map((l) => l.stem), [s('z0'), s('c'), s('d'), s('f'), x('r')]);
  assert.deepEqual(out.wireRenumbered.map((w) => [w.stem, w.shift, w.explainedBy.join(', ')]), [
    [s('a'), 1, `${s('z0')} +0 (LEAK), ${s('b')} +1`],
    [s('q-extra'), 2, `${s('z0')} +0 (LEAK), ${s('b')} +1, ${s('c')} +0 (LEAK), ${s('d')} +0 (LEAK), ${s('f')} +1 (LEAK)`],
    [x('q'), -1, `${x('p')} -1`],
    [x('s'), -1, `${x('p')} -1, ${x('r')} +0 (LEAK)`],
  ]);
  assert.deepEqual(out.wire, { compared: 11, changed: 7, renumbered: 4 });
  assert.match(r.stdout, /^ {6}renumbered css-x\/wpt__css-x__q {2}shift -1 {2}by wpt__css-x__p -1$/m);
  assert.match(r.stdout, /\nCONTROL FAILED: 0 capture\(s\) and 5 wire document\(s\) changed outside the carriers\n$/);
  // The same pair through both frozen copies: every observable byte-equal (this guards the rule after the runs go).
  const f55 = mirror(GOLDENS.frozen.wave55, plan);
  assertSameAsFrozen(f55.script, [pre, post], ['--exp', f55.planFile], 'wire / wave-55 copy');
  const f56 = mirror(GOLDENS.frozen.wave56, plan);
  assertSameAsFrozen(f56.script, [pre, post], ['--exp', f56.planFile], 'wire / wave-56 copy');
  assertSameAsFrozen(f56.script, [pre, post, '--no-plan'], [], 'wire / wave-56 copy --no-plan');
});

test('the verdict does not depend on the process locale (documents tests.list does not name tie-break by code units)', async () => {
  const root = freshDir('locale');
  // Neither document is in tests.list. By code units 'z' (U+007A) sorts before 'ä' (U+00E4): the carrier z's +1
  // comes first and explains ä's +1 shift. Under en_US localeCompare 'ä' came first and read as a wire leak.
  const pre = await makeRun(root, 'prev', { 'css-l': { tests: [], caps: all3({ k: {} }), ir: { 'ä': doc(1, 1), z: doc(2, 1) } } });
  const post = await makeRun(root, 'cur', { 'css-l': { tests: [], caps: all3({ k: {} }), ir: { 'ä': doc(2, 1), z: doc(2, 2) } } });
  const planFile = writePlan(path.join(root, 'plan.json'), { unionWireCarriers: ['wpt__css-l__z'] });
  for (const loc of ['en_US.UTF-8', 'sv_SE.UTF-8', 'C']) {
    const json = path.join(root, `${loc}.json`);
    const r = run([pre, post, '--exp', planFile, '--json', json], { env: { LC_ALL: loc, LANG: loc } });
    assert.equal(r.code, 0, `${loc}: ${r.stdout}${r.stderr}`);
    assert.deepEqual(JSON.parse(fs.readFileSync(json, 'utf8')).wireRenumbered.map((x) => [x.stem, x.shift]), [['wpt__css-l__ä', 1]], loc);
  }
});

test('a failure part-way refuses with exit 2 and one line naming the input, after the rows already read (capture, IR document, plan, --json, closed stdout)', async () => {
  const root = freshDir('crash');
  const pre = await makeRun(root, 'prev', { 'css-r1': { tests: ['a'], caps: { web: { a: {} } } } });
  const post = await makeRun(root, 'cur', { 'css-r1': { tests: ['a'], caps: { web: { a: {} } } } });
  // css-r2 sorts after css-r1: its web capture differs in bytes and does not decode.
  for (const [r, b] of [[pre, 'x'], [post, 'y']]) { const d = path.join(r, 'sections/css-r2/screenshots'); fs.mkdirSync(d, { recursive: true }); fs.writeFileSync(path.join(d, 'wpt__css-r2__a.png'), b); }
  // css-r3: an IR document that does not parse after; css-r4: one that parses to null after.
  for (const [sec, after] of [['css-r3', '{ not json'], ['css-r4', 'null']]) {
    for (const [r, body] of [[pre, '{"components":[]}'], [post, after]]) { const d = path.join(r, 'sections', sec, 'per-test-ir'); fs.mkdirSync(d, { recursive: true }); fs.writeFileSync(path.join(d, `wpt__${sec}__q.json`), body); }
  }
  // The one line every failure is reported with: gate-common's unfinishedLine (class, then the named input).
  const line = (cls, rest) => new RegExp(`^REFUSED — could not finish: ${cls}: ${rest} \\(exit 2; TITAN_DEBUG=1 prints the stack\\)\\n$`);
  const bad = run([pre, post, '--no-plan', '--sections', 'css-r1,css-r2']);
  assert.equal(bad.code, 2, bad.stderr);
  assert.match(bad.stdout, /^--no-plan: .*\ncss-r1 +web +compared {2}1 /, 'the banner and the css-r1 row are printed before the failure');
  assert.match(bad.stderr, line('Error', 'capture \\S+wpt__css-r2__a\\.png vs \\S+wpt__css-r2__a\\.png: [^\\n]*'));
  // TITAN_DEBUG=1 adds the stack after the same first line (the line promises it).
  const dbg = run([pre, post, '--no-plan', '--sections', 'css-r2'], { env: { TITAN_DEBUG: '1' } });
  assert.equal(dbg.code, 2);
  assert.ok(dbg.stderr.split('\n')[0].startsWith('REFUSED — could not finish: Error: capture ') && /\n {4}at /.test(dbg.stderr), dbg.stderr);
  for (const [sec, cls] of [['css-r3', 'SyntaxError'], ['css-r4', 'TypeError']]) {
    const ir = run([pre, post, '--no-plan', '--sections', sec]);
    assert.equal(ir.code, 2, `${sec}: ${ir.stderr}`);
    assert.match(ir.stderr, line(cls, `IR document \\S+wpt__${sec}__q\\.json vs \\S+wpt__${sec}__q\\.json: [^\\n]*`), sec);
  }
  const nojson = run([pre, post, '--no-plan', '--sections', 'css-r1', '--json', path.join(root, 'no', 'such', 'out.json')]);
  assert.equal(nojson.code, 2, nojson.stderr);
  assert.match(nojson.stdout, /^total web: 1 compared/m);
  assert.match(nojson.stderr, line('Error', 'ENOENT[^\\n]*out\\.json[^\\n]*'));
  // A wrong-shaped plan key names the plan and stops before any row — also a key read per platform (may-move).
  for (const shape of [{ unionCaptureCarriers: ['x'] }, { unionMayMoveCaptures: { web: 5 } }, { ringFenced: { captures: { ios: {} } } }]) {
    const planFile = writePlan(path.join(root, `bad-${seq++}.json`), shape);
    const r = run([pre, post, '--sections', 'css-r1', '--exp', planFile]);
    assert.equal(r.code, 2, r.stderr);
    assert.equal(r.stdout, '', `${JSON.stringify(shape)}: no row before the plan is read`);
    const [first, ...rest] = r.stderr.split('\n');
    assert.ok(first.startsWith(`REFUSED — could not finish: TypeError: plan ${planFile}: `) && first.endsWith(' (exit 2; TITAN_DEBUG=1 prints the stack)'), r.stderr);
    assert.deepEqual(rest, [''], 'one line');
  }
  // Library callers: a thrown non-Error is wrapped (class Error, the input named), and a plan given without its
  // file is labelled `plan`.
  const io = {
    listDir: (p) => (p.endsWith('sections') ? ['s'] : p.endsWith('screenshots') ? ['wpt__s__a.png'] : null),
    exists: () => true, sha1: () => { throw 'boom'; }, readText: () => '', decode: async () => null,
  };
  const lib = { preId: 'a', postId: 'b', pre: '/a', post: '/b' };
  await assert.rejects(controlCheck({ ...lib, noPlan: true }, io), (e) => e instanceof Error && e.message === 'capture /a/sections/s/screenshots/wpt__s__a.png vs /b/sections/s/screenshots/wpt__s__a.png: boom');
  await assert.rejects(controlCheck({ ...lib, exp: { unionMayMoveCaptures: { web: 5 } } }, io), (e) => e instanceof TypeError && e.message.startsWith('plan: '));
  // A reader that closes stdout before the first line: EPIPE on every write, ONE refusal line, exit 2 (not the
  // leak code 1 with a raw stack; verify round N1). css-r5's capture is re-encoded, so the control decodes: the
  // banner's EPIPE arrives during the decode, the later rows raise more, and the control then still finishes.
  await makeRun(root, 'prev', { 'css-r5': { tests: ['a'], caps: { web: { a: {} } } } });
  await makeRun(root, 'cur', { 'css-r5': { tests: ['a'], caps: { web: { a: { level: 0 } } } } });
  const child = spawn(process.execPath, [CLI, pre, post, '--no-plan', '--sections', 'css-r5'], { stdio: ['ignore', 'pipe', 'pipe'] });
  child.stdout.destroy();
  let errText = '';
  child.stderr.on('data', (d) => { errText += d; });
  const code = await new Promise((resolve) => child.on('close', resolve));
  assert.equal(code, 2, errText);
  assert.match(errText, line('Error', 'write EPIPE'));
});
