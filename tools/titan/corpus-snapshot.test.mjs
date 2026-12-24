// tools/titan/corpus-snapshot.test.mjs — pins for tools/titan/corpus-snapshot.mjs.
//
// What is pinned, and why:
//   - committed-record goldens (CI, every input tracked): corpus-v6-21.json
//     and corpus-v6-20.json come out byte for byte from their score records,
//     notes and back-filled args (fixtures/corpus-snapshot/);
//   - the four recorded refusals (wave55-gate/toolkit-proofs.sh section D,
//     ported): exit 2, the frozen copy's exact line, nothing written;
//   - the build-hash label filter: an A/B arm block that merely names the run
//     is not a launch (D4: wave 54's includes() published it);
//   - every provenance value is required — no today-date, no wave-55 sha;
//   - forward use: a synthetic wave that does not exist (97), end to end;
//   - DIFFERENTIAL (CI): the frozen wave55-gate/make-snapshot55.mjs, copied to
//     a scratch dir, writes the same bytes on that synthetic wave.
//   - skeptic round: the base half of ORDER, the 0.005 boundary, "any label
//     but FAITHFUL", empty values / extra positionals / unknown flags, malformed
//     inputs as one-line refusals in the frozen read order, and --args-root
//     defaulting to the cwd (one cwd = one tree).
//   - round 4: every gained cell covered by the cell review (either key
//     spelling, exact), no entry for a non-gained cell, the review's run pair
//     = the args'; run == base refused; the reproduce line names the shared
//     adjudicate unless the args file says otherwise (the two goldens do).
// Every test was shown able to fail (lane note, MUTATIONS).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { USAGE, parseBuildHashes, buildSnapshot, checkArgs, SnapshotRefusal, reproduceAdjudicate } from './corpus-snapshot.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const REPO = path.resolve(HERE, '..', '..');
const TOOL = path.join(HERE, 'corpus-snapshot.mjs');
const FIX = path.join(HERE, 'fixtures', 'corpus-snapshot');
const FIXREL = path.join('tools', 'titan', 'fixtures', 'corpus-snapshot');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const W54 = 'tools/titan/results/wave54-gate';
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'corpus-snapshot-test-'));

// Spawn a script with node (never `node --test`: the child would run nothing).
function run(script, args, { cwd = REPO, env = {} } = {}) {
  const r = spawnSync(process.execPath, [script, ...args], { cwd, encoding: 'utf8', env: { ...process.env, ...env } });
  return { code: r.status, out: r.stdout, err: r.stderr };
}

// A tracked input in a per-wave folder: skip only when the whole folder is
// absent; a missing file in a present folder fails.
function trackedOrSkip(t, rel) {
  if (!fs.existsSync(path.join(REPO, path.dirname(rel)))) { t.skip(`per-wave folder ${path.dirname(rel)} is absent from this tree`); return false; }
  assert.ok(fs.existsSync(path.join(REPO, rel)), `${rel} is missing`);
  return true;
}

// Write an args file into tmp: the wave-54 back-fill with some keys replaced.
let nArgs = 0;
function argsFile(patch, base = 'wave54.args.json') {
  const a = { ...JSON.parse(fs.readFileSync(path.join(FIX, base), 'utf8')), ...patch };
  for (const [k, v] of Object.entries(patch)) if (v === undefined) delete a[k];
  const f = path.join(tmp, `args-${++nArgs}.json`);
  fs.writeFileSync(f, JSON.stringify(a));
  return f;
}

// Run a refusal case on the wave-54 inputs and assert exit 2, the line, no output.
function refuses(t, { score = `${W54}/score-final.movers0005.json`, args, line }) {
  if (!trackedOrSkip(t, score)) return;
  const out = path.join(tmp, `refused-${++nArgs}.json`);
  const r = run(TOOL, [score, path.join(FIXREL, 'wave54.note.txt'), out, '--args', args]);
  assert.equal(r.code, 2, r.out + r.err);
  assert.ok(r.err.includes(line), r.err);
  assert.ok(!fs.existsSync(out), 'a refusal wrote its output');
}

// A gate dir in tmp with the chosen inputs copied in.
function gateDir(name, { review = null, hashes = null } = {}) {
  const g = path.join(tmp, name);
  fs.mkdirSync(path.join(g, 'final'), { recursive: true });
  if (review !== null) fs.writeFileSync(path.join(g, 'final', 'cell-review.json'), review);
  if (hashes !== null) fs.writeFileSync(path.join(g, 'build-hashes.txt'), hashes);
  return g;
}

// A synthetic tree for wave 97 (which does not exist): plan, gate dir,
// previous snapshot, score record and note, all relative to `root`.
function wave97(root) {
  const R = path.join(root, 'tools', 'titan', 'results');
  const w = (rel, body) => { fs.mkdirSync(path.dirname(path.join(R, rel)), { recursive: true }); fs.writeFileSync(path.join(R, rel), typeof body === 'string' ? body : JSON.stringify(body)); };
  w('corpus-prev.json', { wptRef: 'wpt@abc', bucket: 'b', passThreshold: 0.95, criterion: 'crit', sampling: 'all', canvasBoundary: 'cb', notCarried: 1 });
  w('wave97-plan/expectations.json', { probeDecisions: { reverted: [{ lane: 'L1', unit: 'U2', commit: 'aaaa111', revertCommit: 'bbbb222', run: 'synth-probe', rule: 'R3', withdrawnPredictions: [1, 2], mustNotMoveAfter: ['c'] }] } });
  // One key in each spelling (the record's "<sec>/<test>" and the watch-line
  // "<sec>/<path>"): both cover their gained cell.
  w('wave97-gate/final/cell-review.json', { run: 'synth-final', against: 'synth-open', gained: { 'css-a/css/css-a/x.html web': { label: 'FAITHFUL', what: 'ink matches' }, 'css-a/y.html ios': { label: 'DEGENERATE', what: 'both blank' } } });
  w('wave97-gate/build-hashes.txt', [
    '== synth-final — 2031-01-02T00:00:00Z — HEAD 1234567',
    'android  serial=emulator-5554  built sha1=aa  installed sha1=aa', 'android  MATCH',
    'ios      udid=X  built digest=bb  installed digest=bb', 'ios      MATCH', '',
    '== synth-ab-drop-L1 (A/B arm; read against synth-final) — 2031-01-02T01:00:00Z — HEAD 7654321',
    'android  serial=emulator-5554  built sha1=cc  installed sha1=cc', 'android  MATCH', ''].join('\n'));
  const tot = (a, b) => ({ web: { passing: a, measured: b }, ios: { passing: a, measured: b }, android: { passing: a, measured: b } });
  const cell = (test, platform, prev, cur, extra = {}) => ({ sec: 'css-a', test: `css/css-a/${test}`, platform, prev, cur, ...extra });
  w('score.json', {
    prev: 'synth-open', cur: 'synth-final', totals: { prev: tot(1, 3), cur: tot(2, 3) },
    sections: { 'css-a': { prev: tot(1, 3), cur: tot(2, 3) } },
    gained: [cell('x.html', 'web', 0.9, 0.99), cell('y.html', 'ios', 0.5, 0.97)], lost: [], newlyMeasured: [],
    unmeasuredNow: [cell('z.html', 'android', 0.8, null)],
    movers: [cell('x.html', 'ios', 0.95, 0.97, { delta: 0.02 }), cell('y.html', 'web', 0.9, 0.894, { delta: -0.006 })],
  });
  w('note.txt', '  Wave 97 note.\n\n');
  return {
    prev: 'tools/titan/results/corpus-prev.json', snapshot: 'corpus-v6.97', run: 'synth-final', base: 'synth-open',
    exp: 'tools/titan/results/wave97-plan/expectations.json', gate: 'tools/titan/results/wave97-gate/',
    date: '2031-01-02', devSha: 'feedf00d+wave97 (gate tree 0badc0de)', against: 'synth-open (same content as the previous final)',
  };
}

test('usage: launched through a symlink in the temp dir with no arguments → exit 2 and the usage line', () => {
  const link = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'corpus-snapshot-link-')), 'corpus-snapshot.mjs');
  fs.symlinkSync(TOOL, link);
  const r = run(link, [], { cwd: tmp });
  assert.equal(r.code, 2);
  assert.ok(r.err.includes(USAGE), r.err);
});

test('golden (CI): corpus-v6-21.json reproduces byte for byte from tracked inputs', (t) => {
  const g = GOLDENS.snapshots[0];
  if (!trackedOrSkip(t, g.score)) return;
  const out = path.join(tmp, 'v6-21.json');
  const r = run(TOOL, [g.score, path.join(FIXREL, g.note), out, '--args', path.join(FIXREL, g.args)]);
  assert.equal(r.code, 0, r.err);
  assert.ok(fs.readFileSync(out).equals(fs.readFileSync(path.join(REPO, g.record))), `differs from ${g.record}`);
});

test('golden (CI): corpus-v6-20.json reproduces byte for byte from tracked inputs', (t) => {
  const g = GOLDENS.snapshots[1];
  if (!trackedOrSkip(t, g.score)) return;
  const out = path.join(tmp, 'v6-20.json');
  const r = run(TOOL, [g.score, path.join(FIXREL, g.note), out, '--args', path.join(FIXREL, g.args)]);
  assert.equal(r.code, 0, r.err);
  assert.ok(fs.readFileSync(out).equals(fs.readFileSync(path.join(REPO, g.record))), `differs from ${g.record}`);
});

test('refusal NOT THE 0.005 RECORD: the --movers 0 record (wave54-gate/score-final.json)', (t) => {
  refuses(t, { score: `${W54}/score-final.json`, args: path.join(FIXREL, 'wave54.args.json'),
    line: 'NOT THE 0.005 RECORD: 4015 of its 4066 movers have |Δ| < 0.005' });
});

test('refusal ORDER: the wave-54 record under the wave-55 args — the full line (toolkit-proofs.txt D3b holds its prefix)', (t) => {
  refuses(t, { args: path.join(FIXREL, 'wave55.args.json'),
    line: 'ORDER: tools/titan/results/wave54-gate/score-final.movers0005.json is score-gate.mjs wave54-open → wave54-final, the snapshot needs wave55-open → wave55-final. Refusing (nothing written).\n' });
});

test('refusal NO CELL REVIEW: no final/cell-review.json, or one without a `gained` map', (t) => {
  const hashes = fs.readFileSync(path.join(REPO, W54, 'build-hashes.txt'), 'utf8');
  const g1 = gateDir('gate-noreview', { hashes });
  refuses(t, { args: argsFile({ gate: g1 }), line: `NO CELL REVIEW: ${g1}/final/cell-review.json does not exist (degenerateGains would be empty). Refusing (nothing written).` });
  const g2 = gateDir('gate-nogained', { hashes, review: '{"cells":[]}' });
  refuses(t, { args: argsFile({ gate: g2 }), line: `NO CELL REVIEW: ${g2}/final/cell-review.json has no \`gained\` map` });
});

test('refusal NO INSTALLED BUILD: a build-hashes.txt with no block labelled "<run> …"', (t) => {
  const g = gateDir('gate-nohash', {
    review: fs.readFileSync(path.join(REPO, W54, 'final', 'cell-review.json'), 'utf8'),
    hashes: fs.readFileSync(path.join(REPO, 'tools/titan/results/wave55-gate/build-hashes.txt'), 'utf8'),
  });
  refuses(t, { args: argsFile({ gate: g }), line: `NO INSTALLED BUILD: ${g}/build-hashes.txt has no block labelled "wave54-final …"` });
});

test('parseBuildHashes: label prefix only (an arm block naming the run is not a launch), first block, MISMATCH, missing fields', () => {
  const text = [
    '== synth-final — t0 — HEAD a', 'android  serial=e1  built x', 'android  MATCH', 'ios      udid=U  built y', 'ios      MISMATCH  (built y, installed z)', '',
    '== synth-ab-drop-X (A/B arm; read against synth-final) — t1', 'android  serial=e1', 'android  MATCH', '',
    '== synth-final-2 — t2', 'android  serial=e2', '',
    '== synth-final (relaunch) — t3', 'android  serial=e3', ''].join('\n');
  const b = parseBuildHashes(text, 'synth-final');
  assert.deepEqual(b.map((x) => x.launch), ['synth-final — t0 — HEAD a', 'synth-final (relaunch) — t3']);
  assert.equal(b[0].androidMatch, 'android  MATCH');
  assert.equal(b[0].iosMatch, 'ios      MISMATCH  (built y, installed z)');
  assert.equal(b[0].ios, 'ios      udid=U  built y');
  assert.equal(b[1].android, 'android  serial=e3');
  assert.equal(b[1].androidMatch, undefined, 'a missing field stays undefined (JSON drops it)');
});

test('args: every provenance key required, no unknown key, YYYY-MM-DD date, no --exp/--wave → exit 2', () => {
  const g = GOLDENS.snapshots[1];
  const out = path.join(tmp, 'never.json');
  const cases = [
    [argsFile({ date: undefined }), [], '"date" is required'],
    [argsFile({ devSha: undefined }), [], '"devSha" is required'],
    [argsFile({ devsha: 'typo' }), [], 'unknown key "devsha"'],
    [argsFile({ date: '2026-1-03' }), [], '"date" must be YYYY-MM-DD'],
    [path.join(FIXREL, g.args), ['--exp', 'tools/titan/results/wave54-plan/expectations.json'], 'not --exp / --wave'],
    [path.join(FIXREL, g.args), ['--wave', '54'], 'not --exp / --wave'],
    [null, [], '--args <snapshot.args.json> is required'],
  ];
  for (const [args, extra, msg] of cases) {
    const argv = [g.score, path.join(FIXREL, g.note), out, ...(args ? ['--args', args] : []), ...extra];
    const r = run(TOOL, argv);
    assert.equal(r.code, 2, `${msg}: exit ${r.code}`);
    assert.ok(r.err.includes('REFUSED — ') && r.err.includes(msg), r.err);
  }
  const r = run(TOOL, [g.score, out, '--args', path.join(FIXREL, g.args)]);
  assert.equal(r.code, 2, 'two positionals');
  assert.ok(!fs.existsSync(out), 'no refusal wrote its output');
});

test('forward use: a synthetic wave 97 end to end — plan, gate and paths come only from the args file', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'corpus-snapshot-w97-'));
  const args = wave97(root);
  fs.writeFileSync(path.join(root, 'args.json'), JSON.stringify(args));
  const r = run(TOOL, ['tools/titan/results/score.json', 'tools/titan/results/note.txt', 'out.json', '--args', 'args.json', '--args-root', root], { cwd: root });
  assert.equal(r.code, 0, r.err);
  const s = JSON.parse(fs.readFileSync(path.join(root, 'out.json'), 'utf8'));
  assert.deepEqual(Object.keys(s), ['_snapshot', '_note', 'artifact', 'wptRef', 'devSha', 'date', 'bucket', 'passThreshold', 'criterion', 'sampling', 'canvasBoundary', 'totals', 'sections', 'perCellDiff', 'installedBuilds', 'reproduce']);
  assert.equal(s._snapshot, 'corpus-v6.97');
  assert.equal(s._note, 'Wave 97 note.');
  assert.equal(s.devSha, args.devSha);
  assert.equal(s.date, '2031-01-02');
  assert.equal(s.wptRef, 'wpt@abc');
  assert.equal(s.perCellDiff.scorer, 'node tools/titan/score-gate.mjs synth-open synth-final --watch tools/titan/results/wave97-plan/watchlist.txt --movers 0.005');
  assert.deepEqual(s.perCellDiff.moverCells, ['css-a/css/css-a/x.html ios 0.95 -> 0.97 (+0.02)', 'css-a/css/css-a/y.html web 0.9 -> 0.894 (-0.006)']);
  assert.deepEqual(s.perCellDiff.unmeasuredNowCells, ['css-a/css/css-a/z.html android 0.8 -> null']);
  assert.deepEqual(s.perCellDiff.degenerateGains, ['css-a/y.html ios: DEGENERATE — both blank']);
  assert.deepEqual(s.perCellDiff.probeReverts, ['L1 U2 (aaaa111 → bbbb222, synth-probe): rule R3 — 2 predictions withdrawn, 1 cells held to must-not-move']);
  assert.deepEqual(s.installedBuilds.map((b) => b.launch), ['synth-final — 2031-01-02T00:00:00Z — HEAD 1234567']);
  // Round 4 (F4): the shared adjudicate, never a per-wave copy the wave lacks.
  assert.ok(s.reproduce.endsWith('; adjudicate with node tools/titan/adjudicate.mjs <score.json> --exp tools/titan/results/wave97-plan/expectations.json --geometry tools/titan/results/wave97-gate/geometry-final.json'), s.reproduce);
  assert.equal(r.out, 'wrote out.json totals {"web":{"passing":2,"measured":3},"ios":{"passing":2,"measured":3},"android":{"passing":2,"measured":3}} gained 2 lost 0 movers 2 builds 1 probeReverts 1 degenerateGains 1\n');
});

test('DIFFERENTIAL: the frozen wave55-gate/make-snapshot55.mjs (scratch copy) writes and prints the same bytes on wave 97', (t) => {
  if (!trackedOrSkip(t, 'tools/titan/results/wave55-gate/make-snapshot55.mjs')) return;
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'corpus-snapshot-diff-'));
  const a = wave97(root);
  // The frozen copy imports only node built-ins; it runs from a copy, with
  // cwd = the synthetic tree, every option explicit and DEV_SHA in the env.
  fs.mkdirSync(path.join(root, 'frozen'));
  const frozen = path.join(root, 'frozen', 'make-snapshot55.mjs');
  fs.copyFileSync(path.join(REPO, 'tools/titan/results/wave55-gate/make-snapshot55.mjs'), frozen);
  const pos = ['tools/titan/results/score.json', 'tools/titan/results/note.txt', 'out.json'];
  const o = run(frozen, [...pos, '--prev', a.prev, '--snapshot', a.snapshot, '--run', a.run, '--base', a.base, '--exp', a.exp, '--gate', a.gate, '--date', a.date, '--against', a.against], { cwd: root, env: { DEV_SHA: a.devSha } });
  assert.equal(o.code, 0, o.err);
  const oracle = fs.readFileSync(path.join(root, 'out.json'));
  fs.rmSync(path.join(root, 'out.json'));
  // The one documented output difference (round 4, F4): the frozen copy ends
  // `reproduce` with its per-wave adjudicate copy; the shared default names
  // tools/titan/adjudicate.mjs. The args key that keeps the old string is set
  // HERE, explicitly, so the rest of the bytes are still compared.
  fs.writeFileSync(path.join(root, 'args.json'), JSON.stringify({ ...a, reproduceAdjudicate: 'node tools/titan/results/wave97-gate/adjudicate.mjs <score.json>' }));
  const s = run(TOOL, [...pos, '--args', 'args.json', '--args-root', root], { cwd: root });
  assert.equal(s.code, 0, s.err);
  assert.equal(s.out, o.out);
  assert.ok(fs.readFileSync(path.join(root, 'out.json')).equals(oracle), 'snapshot bytes differ from the frozen copy');
});

test('forward use: no wave literal on a code line of corpus-snapshot.mjs (comments only)', () => {
  const bad = fs.readFileSync(TOOL, 'utf8').split('\n')
    .map((l, i) => [i + 1, l]).filter(([, l]) => /wave[0-9]{2}/.test(l) && !l.trim().startsWith('//'));
  assert.deepEqual(bad, [], 'wave literal on a code line');
});

// A minimal valid snapshot input set for buildSnapshot (pure; no files).
function pureInputs(over = {}) {
  const tot = { web: { passing: 1, measured: 1 } };
  const cell = (test, platform, extra = {}) => ({ sec: 'css-a', test, platform, prev: 0.9, cur: 0.95, ...extra });
  return {
    a: checkArgs({ prev: 'p.json', snapshot: 'corpus-v6.98', run: 'synth-final', base: 'synth-open', exp: 'plan/expectations.json', gate: 'g', date: '2031-02-03', devSha: 'd', against: 'x' }),
    scorePath: 'score.json',
    score: { prev: 'synth-open', cur: 'synth-final', totals: { cur: tot }, sections: {},
      gained: [cell('css/css-a/k1.html', 'web'), cell('css/css-a/k2.html', 'ios'), cell('css/css-a/k3.html', 'android')], lost: [], newlyMeasured: [], unmeasuredNow: [],
      movers: [cell('a.html', 'web', { delta: 0.005 }), cell('b.html', 'ios', { delta: -0.005 })] },
    prev: {}, exp: {},
    review: { run: 'synth-final', against: 'synth-open', gained: { 'css-a/k1.html web': { label: 'FAITHFUL', what: 'w1' }, 'css-a/k2.html ios': { label: 'DEGENERATE', what: 'w2' }, 'css-a/css/css-a/k3.html android': { label: 'UNCLEAR', what: 'w3' } } },
    hashesText: '== synth-final — t0\nandroid  serial=e\n',
    note: 'n',
    ...over,
  };
}

test('buildSnapshot: |Δ| exactly 0.005 is a 0.005-record mover; every label but FAITHFUL is a degenerate gain', () => {
  const s = buildSnapshot(pureInputs());
  assert.equal(s.perCellDiff.movers, 2);
  assert.deepEqual(s.perCellDiff.degenerateGains, ['css-a/k2.html ios: DEGENERATE — w2', 'css-a/css/css-a/k3.html android: UNCLEAR — w3']);
});

test('refusal ORDER: the BASE half — a record with the right run but another base is refused', (t) => {
  refuses(t, { args: argsFile({ base: 'synth-other-open' }),
    line: 'ORDER: tools/titan/results/wave54-gate/score-final.movers0005.json is score-gate.mjs wave54-open → wave54-final, the snapshot needs synth-other-open → wave54-final. Refusing (nothing written).\n' });
});

test('args (skeptic, verify): an empty value, a fourth positional, an unknown or a repeated flag → exit 2, nothing written', () => {
  const g = GOLDENS.snapshots[1];
  const out = path.join(tmp, 'never-sk.json');
  const good = path.join(FIXREL, g.args);
  const cases = [
    [[g.score, path.join(FIXREL, g.note), out, '--args', argsFile({ snapshot: '' })], '"snapshot" is required'],
    [[g.score, path.join(FIXREL, g.note), out, 'extra', '--args', good], 'got 4 positional'],
    [[g.score, path.join(FIXREL, g.note), out, '--args', good, '--dry-run'], 'unknown flag "--dry-run"'],
    [[g.score, path.join(FIXREL, g.note), out, '--args', good, '--args', argsFile({ snapshot: 'other' })], '--args given twice'],
    [[g.score, path.join(FIXREL, g.note), out, '--args', good, '--args-root', '.', '--args-root', '.'], '--args-root given twice'],
  ];
  for (const [argv, msg] of cases) {
    const r = run(TOOL, argv);
    assert.equal(r.code, 2, `${msg}: exit ${r.code}`);
    assert.ok(r.err.includes('REFUSED — ') && r.err.includes(msg), r.err);
  }
  assert.ok(!fs.existsSync(out), 'a refusal wrote its output');
});

test('malformed inputs (skeptic): one-line refusal, exit 2, no stack trace, nothing written — in the frozen read order', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'corpus-snapshot-bad-'));
  const a = wave97(root);
  const R = path.join(root, 'tools', 'titan', 'results');
  const variant = (name, patch, files = {}) => {
    for (const [rel, body] of Object.entries(files)) { fs.mkdirSync(path.dirname(path.join(R, rel)), { recursive: true }); fs.writeFileSync(path.join(R, rel), body); }
    fs.writeFileSync(path.join(root, `${name}.json`), JSON.stringify({ ...a, ...patch }));
    return `${name}.json`;
  };
  const score = 'tools/titan/results/score.json', note = 'tools/titan/results/note.txt';
  const review = fs.readFileSync(path.join(R, 'wave97-gate/final/cell-review.json'), 'utf8');
  // A gate whose review is not JSON and whose build-hashes.txt is a directory:
  // read either one eagerly and the wrong ORDER is no longer the first refusal.
  fs.mkdirSync(path.join(R, 'g-broken/final'), { recursive: true });
  fs.mkdirSync(path.join(R, 'g-broken/build-hashes.txt'), { recursive: true });
  const nullMover = JSON.parse(fs.readFileSync(path.join(R, 'score.json'), 'utf8'));
  nullMover.movers = [null];
  // Wrong-shaped plan / score: no per-shape guard, the frozen copy's TypeError,
  // reported by runMain as one line.
  const TYPE = 'REFUSED — could not finish: TypeError: ';
  const cases = [
    ['missing note', [score, 'no-such-note.txt', 'o.json', '--args', variant('a1', {})], 'cannot read no-such-note.txt'],
    ['ORDER is met before the missing note, the malformed review and the unreadable hashes', [score, 'no-such-note.txt', 'o.json', '--args', variant('a2', { base: 'synth-x', gate: 'tools/titan/results/g-broken' }, { 'g-broken/final/cell-review.json': '{' })], 'ORDER: tools/titan/results/score.json is score-gate.mjs synth-open → synth-final'],
    ['missing build-hashes.txt', [score, note, 'o.json', '--args', variant('a9', { gate: 'tools/titan/results/g-nohash' }, { 'g-nohash/final/cell-review.json': review })], 'NO INSTALLED BUILD: tools/titan/results/g-nohash/build-hashes.txt has no block labelled "synth-final …"'],
    ['revert without withdrawnPredictions', [score, note, 'o.json', '--args', variant('a3', { exp: 'tools/titan/results/bad-plan/expectations.json' }, { 'bad-plan/expectations.json': '{"probeDecisions":{"reverted":[{"lane":"L1","unit":"U"}]}}' })], TYPE],
    ['plan that is JSON null', [score, note, 'o.json', '--args', variant('a4', { exp: 'tools/titan/results/null-plan/expectations.json' }, { 'null-plan/expectations.json': 'null' })], TYPE],
    ['review that is JSON null', [score, note, 'o.json', '--args', variant('a5', { gate: 'tools/titan/results/g-null' }, { 'g-null/final/cell-review.json': 'null' })], 'NO CELL REVIEW: tools/titan/results/g-null/final/cell-review.json is not a JSON object'],
    ['review with a null entry', [score, note, 'o.json', '--args', variant('a6', { gate: 'tools/titan/results/g-entry' }, { 'g-entry/final/cell-review.json': '{"gained":{"k":null}}' })], 'gained["k"] has no label'],
    ['review entry without a label (the frozen copy published "k1: undefined — w")', [score, note, 'o.json', '--args', variant('a11', { gate: 'tools/titan/results/g-nolabel' }, { 'g-nolabel/final/cell-review.json': '{"gained":{"k1":{"what":"w"}}}' })], 'gained["k1"] has no label'],
    ['score without movers', ['tools/titan/results/nomov.json', note, 'o.json', '--args', variant('a7', {}, { 'nomov.json': '{"prev":"synth-open","cur":"synth-final"}' })], TYPE],
    ['a null mover in the score', ['tools/titan/results/nullmov.json', note, 'o.json', '--args', variant('a10', {}, { 'nullmov.json': JSON.stringify(nullMover) })], TYPE],
    ['unwritable output', [score, note, 'no-such-dir/o.json', '--args', variant('a8', {})], 'no-such-dir/o.json'],
  ];
  for (const [what, argv, msg] of cases) {
    const r = run(TOOL, argv, { cwd: root });
    assert.equal(r.code, 2, `${what}: exit ${r.code} ${r.err}`);
    assert.ok(r.err.includes(msg) && !r.err.includes('    at '), `${what}: ${r.err}`);
    // One line of message (runMain puts the usage line above a usage refusal).
    assert.equal(r.err.trimEnd().split('\n').filter((l) => !l.startsWith('usage: ')).length, 1, `${what}: more than one stderr line`);
    assert.equal(r.out, '', `${what}: printed a "wrote" line`);
    assert.ok(!fs.existsSync(path.join(root, 'o.json')), `${what}: wrote its output`);
  }
});

test('--args-root: defaults to the cwd (one cwd = one tree); given, it is where args-file paths are read', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'corpus-snapshot-root-'));
  const elsewhere = fs.mkdtempSync(path.join(os.tmpdir(), 'corpus-snapshot-cwd-'));
  fs.writeFileSync(path.join(root, 'args.json'), JSON.stringify(wave97(root)));
  const abs = (rel) => path.join(root, rel);
  const pos = (out) => [abs('tools/titan/results/score.json'), abs('tools/titan/results/note.txt'), out, '--args', abs('args.json')];
  const d = run(TOOL, pos(abs('default.json')), { cwd: root });
  assert.equal(d.code, 0, d.err);
  const g = run(TOOL, [...pos(abs('given.json')), '--args-root', root], { cwd: elsewhere });
  assert.equal(g.code, 0, g.err);
  assert.ok(fs.readFileSync(abs('given.json')).equals(fs.readFileSync(abs('default.json'))), '--args-root from another cwd differs from the default in the tree');
  const n = run(TOOL, pos(abs('none.json')), { cwd: elsewhere });
  assert.equal(n.code, 2, 'without --args-root, args-file paths must be read from the cwd, which lacks them');
  assert.ok(n.err.includes('cannot read tools/titan/results/corpus-prev.json'), n.err);
});

// ---- Round 4 (cross-review forward-use-chain F3 / F4, verdict-integrity S2) ----

// buildSnapshot on pureInputs with the review replaced; returns the refusal
// message, or null when it built.
function refusalOf(over) {
  try { buildSnapshot(pureInputs(over)); return null; } catch (e) { assert.ok(e instanceof SnapshotRefusal, String(e)); return e.message; }
}
const REVIEW = pureInputs().review;

test('round 4 F3 (tracked inputs, the reviewer repro): an empty `gained` map no longer passes — UNREVIEWED GAINS lists both wave-55 gains, exit 2, nothing written', (t) => {
  const g = GOLDENS.snapshots[0];
  if (!trackedOrSkip(t, g.score)) return;
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'corpus-snapshot-f3-'));
  const R = 'tools/titan/results';
  for (const rel of ['corpus-v6-20.json', 'wave55-plan/expectations.json', 'wave55-gate/build-hashes.txt']) {
    fs.mkdirSync(path.dirname(path.join(root, R, rel)), { recursive: true });
    fs.copyFileSync(path.join(REPO, R, rel), path.join(root, R, rel));
  }
  fs.mkdirSync(path.join(root, R, 'wave55-gate/final'), { recursive: true });
  fs.writeFileSync(path.join(root, R, 'wave55-gate/final/cell-review.json'), '{"run":"wave55-final","against":"wave55-open","gained":{}}');
  const out = path.join(root, 'out.json');
  const r = run(TOOL, [g.score, path.join(FIXREL, g.note), out, '--args', path.join(FIXREL, g.args), '--args-root', root]);
  assert.equal(r.code, 2, r.out + r.err);
  assert.equal(r.err, `UNREVIEWED GAINS: ${R}/wave55-gate/final/cell-review.json has no \`gained\` entry for 2 of the 2 gained cells of ${g.score}: "filter-effects/backdrop-filter-nested-border-radius-clip-3.html android", "selectors/dir-style-02a.html android". Refusing (nothing written).\n`);
  assert.equal(r.out, '');
  assert.ok(!fs.existsSync(out), 'a refusal wrote its output');
});

test('round 4 F3: every gained cell must be covered, every entry must be a gained cell, one entry per cell — both spellings, exact match only', () => {
  const g = REVIEW.gained;
  const pick = (...ks) => ({ ...REVIEW, gained: Object.fromEntries(ks.map((k) => [k, g[k] ?? { label: 'FAITHFUL', what: 'x' }])) });
  // One cell missing: only that one is listed.
  assert.match(refusalOf({ review: pick('css-a/k1.html web', 'css-a/css/css-a/k3.html android') }), /^UNREVIEWED GAINS: g\/final\/cell-review\.json has no `gained` entry for 1 of the 3 gained cells of score\.json: "css-a\/k2\.html ios"\. /);
  // An entry for a cell that did not gain (plus full coverage): refused, named.
  assert.match(refusalOf({ review: pick('css-a/k1.html web', 'css-a/k2.html ios', 'css-a/k3.html android', 'css-a/a.html web') }), /has 1 entry for no gained cell of score\.json: "css-a\/a\.html web"/);
  // Loose spellings are NOT matches: letter case, a missing platform, a "|" key.
  for (const loose of ['CSS-A/k1.html web', 'css-a/k1.html', 'css/css-a/k1.html|web', 'css-a/k1.html  web']) {
    const msg = refusalOf({ review: pick(loose, 'css-a/k2.html ios', 'css-a/k3.html android') });
    assert.ok(msg && msg.startsWith('UNREVIEWED GAINS') && msg.includes('"css-a/k1.html web"'), `${loose}: ${msg}`);
  }
  // Both spellings of one cell: a duplicate, refused.
  assert.match(refusalOf({ review: pick('css-a/k1.html web', 'css-a/css/css-a/k1.html web', 'css-a/k2.html ios', 'css-a/k3.html android') }), /names a cell twice \(both key spellings\?\): "css-a\/css\/css-a\/k1\.html web"/);
  // No gains and an empty map: nothing to review, builds.
  assert.equal(refusalOf({ score: { ...pureInputs().score, gained: [] }, review: { ...REVIEW, gained: {} } }), null);
});

test('round 4 F3: the review must be of the args run pair — `run` and `against` compared, missing ones refused', () => {
  const head = 'CELL REVIEW NOT FOR THIS RUN: g/final/cell-review.json reviews ';
  assert.equal(refusalOf({ review: { ...REVIEW, run: 'synth-other' } }), `${head}"synth-open" → "synth-other", the snapshot is synth-open → synth-final. Refusing (nothing written).`);
  assert.equal(refusalOf({ review: { ...REVIEW, against: 'synth-final' } }), `${head}"synth-final" → "synth-final", the snapshot is synth-open → synth-final. Refusing (nothing written).`);
  const { run: _r, against: _a, ...bare } = REVIEW;
  assert.equal(refusalOf({ review: bare }), `${head}undefined → undefined, the snapshot is synth-open → synth-final. Refusing (nothing written).`);
});

test('round 4 S2: run == base (also by letter case) is refused at the args, exit 2, nothing written', () => {
  assert.throws(() => checkArgs({ ...pureInputs().a, base: 'synth-final' }), /"run" and "base" name the same run/);
  assert.throws(() => checkArgs({ ...pureInputs().a, base: 'SYNTH-final' }), /"run" and "base" name the same run/);
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'corpus-snapshot-same-'));
  const a = wave97(root);
  const R = path.join(root, 'tools', 'titan', 'results');
  // A self record that ORDER would accept: prev = cur = the run.
  const sc = JSON.parse(fs.readFileSync(path.join(R, 'score.json'), 'utf8'));
  fs.writeFileSync(path.join(R, 'self.json'), JSON.stringify({ ...sc, prev: 'synth-final' }));
  fs.writeFileSync(path.join(root, 'args.json'), JSON.stringify({ ...a, base: 'synth-final' }));
  const r = run(TOOL, ['tools/titan/results/self.json', 'tools/titan/results/note.txt', 'o.json', '--args', 'args.json'], { cwd: root });
  assert.equal(r.code, 2, r.out + r.err);
  assert.ok(r.err.includes('REFUSED — args.json: "run" and "base" name the same run ("synth-final" / "synth-final")'), r.err);
  assert.equal(r.out, '');
  assert.ok(!fs.existsSync(path.join(root, 'o.json')), 'wrote its output');
});

test('round 4 F4: reproduceAdjudicate — default is the shared tool; an args value replaces it; an empty one is refused', () => {
  const s = buildSnapshot(pureInputs());
  assert.ok(s.reproduce.endsWith('; adjudicate with node tools/titan/adjudicate.mjs <score.json> --exp plan/expectations.json --geometry g/geometry-final.json'), s.reproduce);
  assert.equal(reproduceAdjudicate({ ...pureInputs().a, reproduceAdjudicate: 'node x/adjudicate.mjs <score.json>' }), 'node x/adjudicate.mjs <score.json>');
  const given = buildSnapshot(pureInputs({ a: checkArgs({ ...pureInputs().a, reproduceAdjudicate: 'node x/adjudicate.mjs <score.json>' }) }));
  assert.ok(given.reproduce.endsWith('; adjudicate with node x/adjudicate.mjs <score.json>'), given.reproduce);
  assert.throws(() => checkArgs({ ...pureInputs().a, reproduceAdjudicate: '' }), /"reproduceAdjudicate" must be a non-empty string/);
  assert.throws(() => checkArgs({ ...pureInputs().a, reproduceAdjudicate: 7 }), /"reproduceAdjudicate" must be a non-empty string/);
  // The two goldens carry the key explicitly (their records name the per-wave copy).
  for (const gs of GOLDENS.snapshots) {
    const ga = JSON.parse(fs.readFileSync(path.join(FIX, gs.args), 'utf8'));
    assert.equal(JSON.parse(fs.readFileSync(path.join(REPO, gs.record), 'utf8')).reproduce.endsWith(`adjudicate with ${ga.reproduceAdjudicate}`), true, gs.args);
  }
});
