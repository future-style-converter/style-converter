// tools/titan/adjudicate.test.mjs — pins for the shared closing-gate adjudicator.
//
// Three kinds of test, all CI (adjudicate reads no run dir):
//   - committed-record goldens: the wave-55 and wave-54 final records are
//     reproduced byte for byte from tracked inputs (fixtures/adjudicate/goldens.json
//     pins each record's sha256, so an edit to history is loud, not silent);
//   - a differential: the frozen wave-55 copy, run from a scratch mirror, and
//     the shared tool give identical stdout / stderr / exit on synthetic
//     records that reach every branch the two goldens do not (FAILs, refusals,
//     R6 retirement);
//   - unit pins on synthetic records, one per rule, plus the CLI contract
//     (usage refusals, the symlinked-launch guard, a plan for a wave that does
//     not exist, no wave literal in the tool's code, a pure library).
// Every test was shown able to fail by a mutation (lane note, MUTATIONS).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, REPO_ROOT, sha256File } from './gate-common.mjs';
import { adjudicate, chooseBase, guardMessage, cellKey, MNM_TOLERANCE, runId } from './adjudicate-lib.mjs';

const CLI = path.join(TITAN_DIR, 'adjudicate.mjs');
const LIB = path.join(TITAN_DIR, 'adjudicate-lib.mjs');
const RESULTS = path.join(TITAN_DIR, 'results');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(TITAN_DIR, 'fixtures', 'adjudicate', 'goldens.json'), 'utf8'));
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'adjudicate-'));

// Run the CLI (or another script) with argv; cwd defaults to a temp dir so an
// as-typed relative path can never land in the tree.
// `env` replaces the inherited environment when given (the run-alias case needs its own runs root).
function runNode(script, argv, { cwd = tmp, env } = {}) {
  const r = spawnSync(process.execPath, [script, ...argv], { encoding: 'utf8', cwd, ...(env ? { env } : {}) });
  return { status: r.status, stdout: r.stdout, stderr: r.stderr };
}

// A synthetic scorer cell. `pass` is [prevPass, curPass].
const cell = (name, platform, prev, cur, [prevPass, curPass] = [cur >= 0.95, cur >= 0.95]) =>
  ({ sec: 'css-x', test: `css/css-x/${name}.html`, platform, prev, cur, prevPass, curPass });

// A synthetic --movers 0 score record: totals are derived from the lists so
// the completeness guard holds unless `totalsDelta` breaks it on purpose.
function makeScore({ prev = 'synth-open', cur = 'synth-final', gained = [], lost = [], movers = [], newlyMeasured = [], unmeasuredNow = [], missingSections = [], columnShorts = [], totalsDelta = 0, curDelta = 0, prevDelta = 0 } = {}) {
  const side = (lists, extra = 0) => {
    const t = { web: { passing: 0, measured: 0 }, ios: { passing: 0, measured: 0 }, android: { passing: 0, measured: 0 } };
    for (const c of lists.flat()) t[c.platform].measured++;
    t.web.measured += totalsDelta + extra;
    return t;
  };
  // curDelta / prevDelta break the completeness count on one side only.
  return { prev, cur, totals: { prev: side([gained, lost, movers, unmeasuredNow], prevDelta), cur: side([gained, lost, movers, newlyMeasured], curDelta) },
    gained, lost, movers, newlyMeasured, unmeasuredNow, missingSections, columnShorts };
}

// A synthetic plan; `lanes` defaults to one lane with no predictions.
const makeExp = (over = {}) => ({ expected: { lost: [], unmeasuredNow: [], newlyMeasured: [] }, lanes: { L1: { predictions: [], mustNotMove: [] } }, ...over });
const run = (score, exp, extra = {}) => adjudicate({ score, exp, base: score.prev, ...extra });
const text = (r) => r.stdout.join('\n');

// A geometry JSON for the synthetic pair, with one retirement row.
const RC = { lane: 'L1', script: 'probe.geometry.py', lineEndsWith: '→ GEOMETRY OK', units: { ios: ['U1'] }, keys: { 'css-x/d.html': 'd' } };
const geo = (verdict = 'PASS', line = 'd ios … → GEOMETRY OK') => ({ run: 'synth-final', base: 'synth-open', rows: [{ script: RC.script, key: 'd ios', verdict, line }] });

// Golden runner: the record must exist when its per-wave folder does, and
// must still hash to the digest goldens.json pinned.
function golden(t, rec) {
  const folder = path.join(REPO_ROOT, rec.record.split('/').slice(0, 4).join('/'));
  if (!fs.existsSync(folder)) { t.skip(`per-wave folder absent: ${folder}`); return; }
  const expected = path.join(REPO_ROOT, rec.record);
  assert.equal(sha256File(expected), rec.sha256, `${rec.record} changed since it was pinned`);
  const r = runNode(CLI, rec.args.map((a) => (a.startsWith('tools/') ? path.join(REPO_ROOT, a) : a)));
  assert.equal(r.stderr, '');
  assert.equal(r.status, rec.exit);
  assert.equal(r.stdout, fs.readFileSync(expected, 'utf8'));
}

test('golden: the wave-55 final record is reproduced byte for byte (--wave, base from the plan)', (t) => {
  golden(t, GOLDENS.records[0]);
});

test('golden: the wave-54 final record is reproduced byte for byte (--exp, --base: that plan has no base key)', (t) => {
  golden(t, GOLDENS.records[1]);
});

test('differential: the frozen wave-55 copy and the shared tool agree on every synthetic branch', (t) => {
  const frozenSrc = path.join(RESULTS, 'wave55-gate', 'adjudicate.mjs');
  if (!fs.existsSync(path.dirname(frozenSrc))) { t.skip('per-wave folder absent: results/wave55-gate'); return; }
  // Scratch mirror (CONTRACT §2): a COPY at the same relative path; it imports node builtins only.
  const mirror = fs.mkdtempSync(path.join(os.tmpdir(), 'adjudicate-mirror-'));
  const frozen = path.join(mirror, 'tools', 'titan', 'results', 'wave55-gate', 'adjudicate.mjs');
  fs.mkdirSync(path.dirname(frozen), { recursive: true });
  fs.copyFileSync(frozenSrc, frozen);
  assert.equal(sha256File(frozen), GOLDENS.frozen.sha256, 'the frozen copy is not the pinned blob');
  const deg = makeExp({ degenerateByConstruction: ['css/css-x/d.html'], degenerateRetirementCheck: RC });
  const cases = {
    allHold: [makeScore({ gained: [cell('a', 'web', 0.9, 0.99, [false, true])], movers: [cell('b', 'ios', 0.97, 0.971)] }),
      makeExp({ lanes: { L1: { predictions: [{ cell: 'css-x/a.html web', from: 'f', to: 'P', confidence: 'HIGH', gating: true, floor: 0.95 }], mustNotMove: ['css-x/b.html ios'] } } })],
    r1r2r3: [makeScore({ lost: [cell('a', 'web', 0.99, 0.9, [true, false])], unmeasuredNow: [cell('b', 'ios', 0.9, null)], newlyMeasured: [cell('c', 'android', null, 0.9)], missingSections: ['css-y'] }), makeExp()],
    r4r5: [makeScore({ movers: [cell('a', 'web', 0.9, 0.94, [false, false]), cell('b', 'ios', 0.97, 0.973)] }),
      makeExp({ lanes: { L1: { predictions: [{ cell: 'css-x/a.html web', from: 'f', to: 'P', confidence: 'MED', gating: true, floor: 0.95, demotedFrom: { run: 'p', unit: 'U9' } },
        { cell: 'css-x/z.html ios', from: 'f', to: 'P', confidence: 'LOW', gating: true, floor: 0.9 }, { cell: 'geometry row', from: 'x', to: 'y' },
        { cell: 'css-x/w.html web', from: 'f', to: 'P', confidence: 'HIGH', gating: true, floor: 0.95 }] } },
        mustNotMoveComplement: { cells: ['css-x/b.html ios'] },
        probeDecisions: { reverted: [{ run: 'synth-pre', unit: 'U2', lane: 'L1', withdrawnPredictions: ['css-x/w.html web'], mustNotMoveAfter: ['css-x/a.html web'] }] } })],
    r6retired: [makeScore({ gained: [cell('d', 'ios', 0.9, 0.99, [false, true])] }), deg, geo()],
    r6failRow: [makeScore({ gained: [cell('d', 'ios', 0.9, 0.99, [false, true])] }), deg, geo('FAIL', 'd ios … → GEOMETRY BAD')],
    r6noGeo: [makeScore({ gained: [cell('d', 'ios', 0.9, 0.99, [false, true])] }), deg],
    r6noRow: [makeScore({ gained: [cell('d', 'ios', 0.9, 0.99, [false, true])] }), deg, { run: 'synth-final', base: 'synth-open', rows: [] }],
    r6stay: [makeScore({ gained: [cell('d', 'ios', 0.9, 0.99, [false, true])] }), { ...deg, stayDegenerateEvenIfPass: ['css-x/d.html ios (honesty)'] }, geo()],
    r6reverted: [makeScore({ gained: [cell('d', 'ios', 0.9, 0.99, [false, true])] }), { ...deg, probeDecisions: { reverted: [{ run: 'p', unit: 'U1', lane: 'L1' }] } }, geo()],
    order: [makeScore({ prev: 'other-open' }), makeExp({ scoreOfRecord: 'score-gate.mjs synth-open synth-final --movers 0' })],
    thresholded: [makeScore({ totalsDelta: 5 }), makeExp()],
    geometryPair: [makeScore(), makeExp(), { run: 'elsewhere', base: 'synth-open', rows: [] }],
    // skeptic S3: rows whose cell is missing or not a string read as "not a corpus cell"
    oddCells: [makeScore(), makeExp({ lanes: { L1: { predictions: [{ from: 'f', to: 'P' }, { cell: 5, from: 'f', to: 'P' }] } } })],
    // verify N2: a plan with no expected.unmeasuredNow / newlyMeasured, a lane that is an array, an
    // empty retirement check and a rowless geometry JSON that R6 never reads all adjudicate (exit 0)
    // exactly as the frozen copy does — the shared tool refuses nothing the frozen copy read.
    frozenAccepts: [makeScore(), { expected: { lost: [] }, lanes: { L1: [], L2: { predictions: [{ cell: 'css-x/nf.html web', from: 'f', to: 'P', confidence: 'LOW', gating: true }] } },
      degenerateRetirementCheck: {} }, { run: 'synth-final', base: 'synth-open' }],
  };
  for (const [name, [score, exp, geometry]] of Object.entries(cases)) {
    const dir = path.join(tmp, `diff-${name}`);
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(path.join(dir, 'score.json'), JSON.stringify(score));
    fs.writeFileSync(path.join(dir, 'exp.json'), JSON.stringify(exp));
    const argv = ['score.json', '--exp', 'exp.json', '--base', 'synth-open'];
    if (geometry) { fs.writeFileSync(path.join(dir, 'geo.json'), JSON.stringify(geometry)); argv.push('--geometry', 'geo.json'); }
    const a = runNode(frozen, argv, { cwd: dir }), b = runNode(CLI, argv, { cwd: dir });
    assert.deepEqual(b, a, `case ${name}`);
  }
  // Round 4 documented differences (lane note): the frozen copy holds a record of a run against
  // itself (S2) and refuses a geometry record that names the same run by path (S4); the shared
  // tool refuses the first and accepts the second. Pinned here so neither side drifts unseen.
  const documented = {
    selfRecord: [makeScore({ cur: 'synth-open' }), makeExp(), null, [0, 2]],
    geometryByPath: [makeScore(), makeExp(), { run: '/abs/tools/titan/runs/synth-final', base: 'synth-open', rows: [] }, [2, 0]],
  };
  for (const [name, [score, exp, geometry, [frozenExit, sharedExit]]] of Object.entries(documented)) {
    const dir = path.join(tmp, `doc-${name}`);
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(path.join(dir, 'score.json'), JSON.stringify(score));
    fs.writeFileSync(path.join(dir, 'exp.json'), JSON.stringify(exp));
    const argv = ['score.json', '--exp', 'exp.json', '--base', 'synth-open'];
    if (geometry) { fs.writeFileSync(path.join(dir, 'geo.json'), JSON.stringify(geometry)); argv.push('--geometry', 'geo.json'); }
    assert.equal(runNode(frozen, argv, { cwd: dir }).status, frozenExit, `frozen ${name}`);
    assert.equal(runNode(CLI, argv, { cwd: dir }).status, sharedExit, `shared ${name}`);
  }
});

test('R1: a lost cell outside expected.lost fails and is named; a pre-registered one does not', () => {
  const lost = [cell('a', 'web', 0.99, 0.9, [true, false])];
  const r = run(makeScore({ lost }), makeExp());
  assert.equal(r.exit, 1);
  assert.match(text(r), /FAIL R1 {2}lost 1; pre-registered 0; outside the list 1\n {4}css-x\/a\.html web {2}0\.99 → 0\.9/);
  const ok = run(makeScore({ lost }), makeExp({ expected: { lost: ['css-x/a.html web'], unmeasuredNow: [], newlyMeasured: [] } }));
  assert.equal(ok.exit, 0);
  assert.match(text(ok), /ok {3}R1 {2}lost 1; pre-registered 1; outside the list 0/);
});

test('R2: a cell leaving or entering the denominator unannounced fails', () => {
  const r = run(makeScore({ unmeasuredNow: [cell('b', 'ios', 0.9, null)], newlyMeasured: [cell('c', 'android', null, 0.9)] }), makeExp());
  assert.equal(r.exit, 1);
  assert.match(text(r), /FAIL R2 {2}unmeasured-now 1 \(unexpected 1\), newly measured 1 \(unexpected 1\)\n {4}css-x\/b\.html ios {2}0\.9 → —\n {4}css-x\/c\.html android {2}— → 0\.9/);
  // Each allow-list is honoured on its own side (skeptic S5).
  const score = makeScore({ unmeasuredNow: [cell('b', 'ios', 0.9, null)], newlyMeasured: [cell('c', 'android', null, 0.9)] });
  const outOk = run(score, makeExp({ expected: { lost: [], unmeasuredNow: ['css-x/b.html ios'], newlyMeasured: [] } }));
  assert.match(text(outOk), /FAIL R2 {2}unmeasured-now 1 \(unexpected 0\), newly measured 1 \(unexpected 1\)/);
  const inOk = run(score, makeExp({ expected: { lost: [], unmeasuredNow: [], newlyMeasured: ['css-x/c.html android'] } }));
  assert.match(text(inOk), /FAIL R2 {2}unmeasured-now 1 \(unexpected 1\), newly measured 1 \(unexpected 0\)/);
  const both = run(score, makeExp({ expected: { lost: [], unmeasuredNow: ['css-x/b.html ios'], newlyMeasured: ['css-x/c.html android'] } }));
  assert.equal(both.exit, 0);
  assert.match(text(both), /ok {3}R2 {2}unmeasured-now 1 \(unexpected 0\), newly measured 1 \(unexpected 0\)/);
});

test('R3: a missing section or a short column fails', () => {
  assert.match(text(run(makeScore({ missingSections: ['css-y'] }), makeExp())), /FAIL R3 {2}missing sections 1, short columns 0/);
  const r = run(makeScore({ columnShorts: [{ sec: 'css-x' }] }), makeExp());
  assert.equal(r.exit, 1);
  assert.match(text(r), /FAIL R3 {2}missing sections 0, short columns 1/);
});

test('R4: an absent or short gating cell is a miss; withdrawn and non-corpus rows are not counted', () => {
  const p = (c, extra = {}) => ({ cell: c, from: 'f', to: 'P', confidence: 'HIGH', gating: true, floor: 0.95, ...extra });
  // nf: gating with no floor is read out, never enforced (verify N3) — it is in no list, so enforcing it would add a miss.
  const exp = makeExp({ lanes: { L1: { predictions: [p('css-x/a.html web'), p('css-x/gone.html ios'), p('css-x/w.html web'), p('geometry: d'), { ...p('css-x/b.html ios'), gating: false }, { ...p('css-x/nf.html web'), floor: null }] } },
    probeDecisions: { reverted: [{ run: 'synth-pre', unit: 'U2', lane: 'L1', withdrawnPredictions: ['css-x/w.html web'] }] } });
  // identity record: nothing moved → every gating corpus row is a miss
  const id = run(makeScore({ movers: [cell('a', 'web', 0.9, 0.9, [false, false])] }), exp);
  assert.equal(id.exit, 1);
  assert.match(text(id), /FAIL R4 {2}gating predictions 2, missed 2/);
  assert.match(text(id), /! L1 {2}css-x\/gone\.html ios: .* — measured not in any list \(scored on neither side\)/);
  assert.match(text(id), / {2}~ L1 {2}css-x\/w\.html web: WITHDRAWN at synth-pre \(unit U2\)/);
  assert.match(text(id), / {2}L1 {2}geometry: d: f → P \(not a corpus cell — read elsewhere\)/);
  // met: verdict P and score ≥ floor
  const met = run(makeScore({ gained: [cell('a', 'web', 0.9, 0.95, [false, true]), cell('gone', 'ios', 0.9, 0.96, [false, true])] }), exp);
  assert.match(text(met), /ok {3}R4 {2}gating predictions 2, missed 0/);
  // a pass below the floor is still a miss
  const low = run(makeScore({ gained: [cell('a', 'web', 0.9, 0.949, [false, true]), cell('gone', 'ios', 0.9, 0.96, [false, true])] }), exp);
  assert.match(text(low), /FAIL R4 {2}gating predictions 2, missed 1/);
  // the verdict half: above the floor but still failing its verdict is a miss (skeptic S5)
  const noPass = run(makeScore({ gained: [cell('gone', 'ios', 0.9, 0.96, [false, true])], movers: [cell('a', 'web', 0.9, 0.96, [false, false])] }), exp);
  assert.equal(noPass.exit, 1);
  assert.match(text(noPass), /! L1 {2}css-x\/a\.html web: predicted f → P .* — measured f 0\.96/);
  assert.match(text(noPass), /FAIL R4 {2}gating predictions 2, missed 1/);
  assert.match(text(met), / {4}L1 {2}css-x\/nf\.html web: predicted f → P \(HIGH, gating\) — measured not in any list/);
});

test('R5: a complement cell +0.003 fails labelled complement; +0.0019 holds; a probe-revert cell is labelled by unit', () => {
  assert.equal(MNM_TOLERANCE, 0.002);
  const exp = makeExp({ mustNotMoveComplement: { cells: ['css-x/b.html ios'] },
    probeDecisions: { reverted: [{ run: 'p', unit: 'U2', lane: 'L1', mustNotMoveAfter: ['css-x/h.html web'] }] },
    lanes: { L1: { predictions: [], mustNotMove: ['css-x/n.html android'] } } });
  const moved = run(makeScore({ movers: [cell('b', 'ios', 0.97, 0.973)], gained: [cell('h', 'web', 0.9, 0.99, [false, true])] }), exp);
  assert.equal(moved.exit, 1);
  assert.match(text(moved), / {4}must-not-move MOVED \(complement\): css-x\/b\.html ios {2}0\.97 → 0\.973 \[movers\]/);
  assert.match(text(moved), / {4}must-not-move MOVED \(probe-revert:U2\): css-x\/h\.html web {2}0\.9 → 0\.99 \[gained\]/);
  assert.match(text(moved), /FAIL R5 {2}must-not-move cells 3, moved 2/);
  const edge = run(makeScore({ movers: [cell('b', 'ios', 0.97, 0.9719)] }), exp);
  assert.equal(edge.exit, 0, 'a move inside the tolerance holds');
  assert.match(text(edge), /ok {3}R5 {2}must-not-move cells 3, moved 0/);
  // Pinned per-wave behaviour (lane note FOLLOW-UPS): a printed 0.002 move is 0.0020000000000000018 in
  // binary floating point, so it is MOVED — the comparison is strict on the raw difference.
  assert.equal(run(makeScore({ movers: [cell('b', 'ios', 0.97, 0.972)] }), exp).exit, 1);
  // list membership alone is a move: a lost cell inside the score tolerance still broke R5 (skeptic S5)
  const lostSmall = run(makeScore({ lost: [cell('b', 'ios', 0.951, 0.95, [true, false])] }),
    { ...exp, expected: { lost: ['css-x/b.html ios'], unmeasuredNow: [], newlyMeasured: [] } });
  assert.equal(lostSmall.exit, 1);
  assert.match(text(lostSmall), / {4}must-not-move MOVED \(complement\): css-x\/b\.html ios {2}0\.951 → 0\.95 \[lost\]/);
  assert.match(text(lostSmall), /FAIL R5 {2}must-not-move cells 3, moved 1/);
  // each other list alone is a move too, with a score change inside the tolerance (verify N3)
  const lists = run(makeScore({ gained: [cell('g', 'web', 0.9495, 0.9505, [false, true])], unmeasuredNow: [cell('u', 'ios', 0.001, null)], newlyMeasured: [cell('v', 'android', null, 0.001)] }),
    makeExp({ lanes: { L1: { predictions: [], mustNotMove: ['css-x/g.html web', 'css-x/u.html ios', 'css-x/v.html android'] } } }));
  assert.match(text(lists), / {4}must-not-move MOVED \(L1\): css-x\/g\.html web {2}0\.9495 → 0\.9505 \[gained\]/);
  assert.match(text(lists), / {4}must-not-move MOVED \(L1\): css-x\/u\.html ios {2}0\.001 → null \[unmeasuredNow\]/);
  assert.match(text(lists), / {4}must-not-move MOVED \(L1\): css-x\/v\.html android {2}null → 0\.001 \[newlyMeasured\]/);
  assert.match(text(lists), /FAIL R5 {2}must-not-move cells 3, moved 3/);
});

test('R6: retired only with a PASS row, units on the tree, not on the honesty list, and a --geometry JSON', () => {
  const exp = makeExp({ degenerateByConstruction: ['css/css-x/d.html'], degenerateRetirementCheck: RC });
  const score = makeScore({ gained: [cell('d', 'ios', 0.9, 0.99, [false, true])] });
  const retired = run(score, exp, { geometry: geo(), geometryPath: 'g.json' });
  assert.equal(retired.exit, 0);
  assert.match(text(retired), /RETIRED from degenerateByConstruction \(degenerateRetirement holds — gains\): 1\n {4}css-x\/d\.html ios {2}0\.9 → 0\.99 {2}— units U1 on the tree; probe\.geometry\.py "d ios" PASS \(→ GEOMETRY OK\)/);
  const stay = run(score, { ...exp, stayDegenerateEvenIfPass: ['css-x/d.html ios (Compose does not wrap)'] }, { geometry: geo(), geometryPath: 'g.json' });
  assert.match(text(stay), /— stays degenerate \(stayDegenerateEvenIfPass\)/);
  assert.match(text(stay), /\(of which DEGENERATE-BY-CONSTRUCTION, not fixes: 1\)/);
  const rev = run(score, { ...exp, probeDecisions: { reverted: [{ run: 'p', unit: 'U1', lane: 'L1' }] } }, { geometry: geo(), geometryPath: 'g.json' });
  assert.match(text(rev), /— unit U1 reverted \(probeDecisions\)/);
  assert.match(text(run(score, exp)), /— degenerateRetirement not read: no --geometry JSON/);
  assert.match(text(run(score, exp, { geometry: geo('FAIL', 'x → BAD'), geometryPath: 'g.json' })), /— probe\.geometry\.py "d ios" FAIL: …x → BAD/);
  // each row condition is needed on its own (skeptic S5): a FAIL verdict with the right line, a PASS with the wrong line
  assert.match(text(run(score, exp, { geometry: geo('FAIL', 'd ios … → GEOMETRY OK'), geometryPath: 'g.json' })), /— probe\.geometry\.py "d ios" FAIL: …d ios … → GEOMETRY OK/);
  const wrongLine = text(run(score, exp, { geometry: geo('PASS', 'd ios … → OTHER'), geometryPath: 'g.json' }));
  assert.match(wrongLine, /— probe\.geometry\.py "d ios" PASS: …d ios … → OTHER/);
  assert.doesNotMatch(wrongLine, /RETIRED/);
  assert.match(text(run(score, makeExp({ degenerateByConstruction: ['css-x/d.html'] }))), /— expectations\.json has no degenerateRetirementCheck/);
  assert.equal(run(score, exp).exit, 0, 'R6 never changes the exit code');
});

test('guards: ORDER, a thresholded record and a geometry JSON for another pair are refused (exit 2)', () => {
  const order = run(makeScore({ prev: 'x-open' }), makeExp(), { base: 'synth-open' });
  assert.equal(order.exit, 2); assert.deepEqual(order.stdout, []);
  assert.match(order.stderr, /^ORDER: this record is score-gate\.mjs x-open → synth-final; adjudication needs synth-open FIRST/);
  const thr = run(makeScore({ totalsDelta: 3, movers: [cell('a', 'web', 0.5, 0.5)] }), makeExp());
  assert.equal(thr.exit, 2);
  assert.match(thr.stderr, /^NOT A --movers 0 RECORD: 1 cells listed against 4 scored on synth-open/);
  const pair = run(makeScore(), makeExp(), { geometry: { run: 'elsewhere', base: 'synth-open', rows: [] }, geometryPath: 'as/typed.json' });
  assert.equal(pair.exit, 2);
  assert.equal(pair.stderr, 'GEOMETRY PAIR: as/typed.json is geometry-gate.py elsewhere --base synth-open; the score record is synth-open → synth-final. Refusing.');
  assert.equal(guardMessage({ score: makeScore(), exp: makeExp(), geometry: null, base: 'synth-open' }), null);
  // either side of the completeness count refuses alone; a geometry JSON for another base refuses (skeptic S5)
  const curOnly = run(makeScore({ curDelta: 2, movers: [cell('a', 'web', 0.5, 0.5)] }), makeExp());
  assert.equal(curOnly.exit, 2);
  assert.match(curOnly.stderr, /^NOT A --movers 0 RECORD: 1 cells listed against 1 scored on synth-open \(1 against 3 on synth-final\)/);
  const prevOnly = run(makeScore({ prevDelta: 2, movers: [cell('a', 'web', 0.5, 0.5)] }), makeExp());
  assert.equal(prevOnly.exit, 2);
  assert.match(prevOnly.stderr, /^NOT A --movers 0 RECORD: 1 cells listed against 3 scored on synth-open \(1 against 1 on synth-final\)/);
  const otherBase = run(makeScore(), makeExp(), { geometry: { run: 'synth-final', base: 'elsewhere-open', rows: [] }, geometryPath: 'g.json' });
  assert.equal(otherBase.exit, 2);
  assert.equal(otherBase.stderr, 'GEOMETRY PAIR: g.json is geometry-gate.py synth-final --base elsewhere-open; the score record is synth-open → synth-final. Refusing.');
  // Round 4, S2: a record of a run against itself judged nothing — refused, exit 2, one line, empty stdout,
  // also when one side is spelled as a path; a self record that also fails ORDER keeps the ORDER line.
  const selfLine = (a, b) => `SAME RUN: this record is score-gate.mjs ${a} → ${b}, a run scored against itself; every Δ is zero by construction, so it judged nothing. Adjudicate the closing run against the base. Refusing.`;
  const self = run(makeScore({ cur: 'synth-open', movers: [cell('a', 'web', 0.5, 0.5)] }), makeExp());
  assert.equal(self.exit, 2); assert.deepEqual(self.stdout, []);
  assert.equal(self.stderr, selfLine('synth-open', 'synth-open'));
  const selfPath = run(makeScore({ cur: 'tools/titan/runs/synth-open/' }), makeExp(), { base: 'synth-open' });
  assert.equal(selfPath.exit, 2); assert.equal(selfPath.stderr, selfLine('synth-open', 'tools/titan/runs/synth-open/'));
  // ORDER compares canonical ids too: a --base typed as a path (no plan base) is the record's prev run.
  const orderByPath = run(makeScore(), makeExp(), { base: 'tools/titan/runs/synth-open/' });
  assert.equal(orderByPath.exit, 0); assert.equal(orderByPath.stderr, null);
  const selfOrder = run(makeScore({ prev: 'x-open', cur: 'x-open' }), makeExp(), { base: 'synth-open' });
  assert.match(selfOrder.stderr, /^ORDER: this record is score-gate\.mjs x-open → x-open;/);
  // Round 4, S4: the geometry record may name either run by path; the canonical id is compared, so the same
  // run passes (and its row retires the R6 cell) while a different run, by path or by id, is still refused.
  const byPath = run(makeScore(), makeExp(), { geometry: { run: '/abs/tools/titan/runs/synth-final/', base: 'tools/titan/runs/./synth-open', rows: [] }, geometryPath: 'g.json' });
  assert.equal(byPath.exit, 0); assert.equal(byPath.stderr, null);
  const degExp = makeExp({ degenerateByConstruction: ['css/css-x/d.html'], degenerateRetirementCheck: RC });
  const retiredByPath = run(makeScore({ gained: [cell('d', 'ios', 0.9, 0.99, [false, true])] }), degExp, { geometry: { ...geo(), run: 'tools/titan/runs/synth-final' }, geometryPath: 'g.json' });
  assert.match(text(retiredByPath), /RETIRED from degenerateByConstruction/);
  for (const [r, b] of [['/abs/tools/titan/runs/synth-bad', 'synth-open'], ['/abs/synth-final/sections', 'synth-open'], ['synth-final', '/abs/runs/other-open'], ['', 'synth-open'], ['/', 'synth-open']]) {
    const g = run(makeScore(), makeExp(), { geometry: { run: r, base: b, rows: [] }, geometryPath: 'g.json' });
    assert.equal(g.exit, 2, `${r} --base ${b}`);
    assert.equal(g.stderr, `GEOMETRY PAIR: g.json is geometry-gate.py ${r} --base ${b}; the score record is synth-open → synth-final. Refusing.`);
  }
  // runId: the last segment after folding "", "." and ".."; nothing to take → the value itself (matches no id).
  for (const [v, id] of [['x', 'x'], ['runs/x', 'x'], ['/a/runs/x/', 'x'], ['./x//', 'x'], ['runs/x/.', 'x'], ['runs/x/y/..', 'x'],
    ['', ''], ['/', '/'], ['..', '..'], ['x/../..', 'x/../..'], [undefined, undefined], [5, 5]]) assert.equal(runId(v), id, String(v));
});

test('base: the plan key wins, the flag is required without it, and a contradiction is refused', () => {
  assert.deepEqual(chooseBase({ base: 'p-open' }, undefined), { base: 'p-open' });
  assert.deepEqual(chooseBase({ base: 'p-open' }, 'p-open'), { base: 'p-open' });
  assert.deepEqual(chooseBase({}, 'f-open'), { base: 'f-open' });
  assert.match(chooseBase({}, undefined).error, /--base <run> is required/);
  assert.match(chooseBase({ base: 'p-open' }, 'f-open').error, /contradicts the plan's base p-open/);
  // Round 4 (S4 sibling): a --base given by path agrees with the plan's id; a different run by path still contradicts.
  assert.deepEqual(chooseBase({ base: 'p-open' }, 'tools/titan/runs/p-open'), { base: 'p-open' });
  assert.match(chooseBase({ base: 'p-open' }, '/abs/runs/f-open/').error, /contradicts the plan's base p-open/);
  assert.equal(cellKey({ test: 'css/css-x/a.html', platform: 'web' }), 'css-x/a.html web');
});

test('CLI: usage refusals exit 2 (flag without value, wrong positionals, unknown flag, unreadable input)', () => {
  const dir = path.join(tmp, 'cli');
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(path.join(dir, 'exp.json'), JSON.stringify(makeExp()));
  fs.writeFileSync(path.join(dir, 'score.json'), JSON.stringify(makeScore()));
  fs.writeFileSync(path.join(dir, 'bad.json'), '{ not json');
  fs.writeFileSync(path.join(dir, 'null.json'), 'null');
  const cases = [
    [['score.json', '--exp'], /REFUSED — --exp given without a value/],
    [['score.json', '--exp', 'exp.json', '--geometry', '--base', 'synth-open'], /REFUSED — --geometry given without a value/],
    [['score.json', 'extra.json', '--exp', 'exp.json', '--base', 'synth-open'], /exactly one <score\.json> is required, got 2/],
    [['score.json', '--exp', 'exp.json', '--base', 'synth-open', '--movers', '0'], /unknown flag --movers/],
    [['bad.json', '--exp', 'exp.json', '--base', 'synth-open'], /cannot read score record bad\.json/],
    [['score.json', '--base', 'synth-open'], /no plan named/],
    [['score.json', '--exp', 'exp.json'], /no base run/],
    // a repeated value flag, with or without a second value, is refused, never dropped (skeptic S1)
    [['score.json', '--exp', 'exp.json', '--base', 'synth-open', '--base'], /REFUSED — --base given more than once/],
    [['score.json', '--exp', 'exp.json', '--base', 'synth-open', '--base', 'other-open'], /REFUSED — --base given more than once/],
    [['score.json', '--exp', 'exp.json', '--exp', 'exp.json', '--base', 'synth-open'], /REFUSED — --exp given more than once/],
    [['score.json', '--exp', 'exp.json', '--base', 'synth-open', '--geometry', 'geo.json', '--geometry'], /REFUSED — --geometry given more than once/],
    [['score.json', '--wave', '55', '--wave', '54'], /REFUSED — --wave given more than once/],
    // an empty value is refused, never read as "flag absent" (verify N5)
    [['score.json', '--exp', 'exp.json', '--base', ''], /REFUSED — --base given an empty value/],
    [['score.json', '--exp', 'exp.json', '--base', 'synth-open', '--geometry', ''], /REFUSED — --geometry given an empty value/],
  ];
  for (const [argv, re] of cases) {
    const r = runNode(CLI, argv, { cwd: dir });
    assert.equal(r.status, 2, argv.join(' '));
    assert.match(r.stderr, /^usage: adjudicate\.mjs <score\.json>/);
    assert.match(r.stderr, re);
    assert.equal(r.stdout, '');
  }
  assert.equal(runNode(CLI, ['score.json', '--exp', 'exp.json', '--base', 'synth-open'], { cwd: dir }).status, 0);
  // Round 4, S2 through the CLI: a self record (plan with no floor) is exit 2 with one stderr line and empty stdout;
  // and two DIFFERENT ids that are one run dir (a link alias) are refused the same way when both resolve. The runs
  // root is a temp dir passed as TITAN_RUNS_ROOT with the rest of the environment explicit, so the result does not
  // depend on which runs the machine has; ids are unique so no real runs root can hold them.
  fs.writeFileSync(path.join(dir, 'self.json'), JSON.stringify(makeScore({ cur: 'synth-open' })));
  const self = runNode(CLI, ['self.json', '--exp', 'exp.json', '--base', 'synth-open'], { cwd: dir });
  assert.equal(self.status, 2); assert.equal(self.stdout, '');
  assert.match(self.stderr, /^SAME RUN: this record is score-gate\.mjs synth-open → synth-open, a run scored against itself;[^\n]*Refusing\.\n$/);
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'adjudicate-runs-'));
  for (const id of ['adj-r4-open', 'adj-r4-final']) fs.mkdirSync(path.join(root, id, 'sections'), { recursive: true });
  fs.symlinkSync(path.join(root, 'adj-r4-open'), path.join(root, 'adj-r4-alias'));
  const env = { PATH: process.env.PATH, TITAN_RUNS_ROOT: root };
  fs.writeFileSync(path.join(dir, 'alias.json'), JSON.stringify(makeScore({ prev: 'adj-r4-open', cur: 'adj-r4-alias' })));
  fs.writeFileSync(path.join(dir, 'twodirs.json'), JSON.stringify(makeScore({ prev: 'adj-r4-open', cur: 'adj-r4-final' })));
  const alias = runNode(CLI, ['alias.json', '--exp', 'exp.json', '--base', 'adj-r4-open'], { cwd: dir, env });
  assert.equal(alias.status, 2); assert.equal(alias.stdout, '');
  assert.match(alias.stderr, /^SAME RUN: this record is score-gate\.mjs adj-r4-open → adj-r4-alias,[^\n]*\n$/);
  assert.equal(runNode(CLI, ['twodirs.json', '--exp', 'exp.json', '--base', 'adj-r4-open'], { cwd: dir, env }).status, 0, 'two run dirs adjudicate');
  assert.equal(runNode(CLI, ['alias.json', '--exp', 'exp.json', '--base', 'adj-r4-open'], { cwd: dir, env: { PATH: process.env.PATH } }).status, 0,
    'with neither id resolvable nothing is decided by the alias check (the ids differ)');
});

test('CLI: launched through a symlink in the temp dir with no arguments it refuses (exit 2), never exits 0 silently', () => {
  const link = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'adjudicate-link-')), 'adjudicate.mjs');
  fs.symlinkSync(CLI, link);
  const r = runNode(link, []);
  assert.equal(r.status, 2);
  assert.match(r.stderr, /^usage: adjudicate\.mjs <score\.json> \(--exp <expectations\.json> \| --wave <NN>\)/);
});

test('CLI: an input the rules cannot read (wrong shape) exits 2 with one stderr line and empty stdout, never exit 1', () => {
  // The class behind skeptic S4 and verify N1: no per-shape check, one catch-all (runMain). The frozen
  // copy crashed on each of these with exit 1 after printing part of the read-out.
  const dir = path.join(tmp, 'shape');
  fs.mkdirSync(dir, { recursive: true });
  const w = (f, o) => fs.writeFileSync(path.join(dir, f), JSON.stringify(o));
  const gain = makeScore({ gained: [cell('d', 'ios', 0.9, 0.99, [false, true])] });
  w('score.json', makeScore()); w('gain.json', gain); w('exp.json', makeExp()); w('null.json', null);
  w('geo.json', { ...geo(), rows: [{ script: RC.script, key: 'd ios', verdict: 'PASS', line: 7 }] }); w('geo2.json', geo());
  w('withdrawn.json', makeExp({ probeDecisions: { reverted: [{ run: 'p', unit: 'U', lane: 'L1', withdrawnPredictions: 'css-x/a.html web' }] } }));
  w('held.json', makeExp({ probeDecisions: { reverted: [{ run: 'p', unit: 'U', lane: 'L1', mustNotMoveAfter: 'css-x/a.html web' }] } }));
  w('units.json', makeExp({ degenerateByConstruction: ['css/css-x/d.html'], degenerateRetirementCheck: { ...RC, units: { android: ['U1'] } } }));
  const base = ['--base', 'synth-open'];
  const cases = [
    ['score.json', '--exp', 'score.json', ...base],                       // a score record passed as the plan
    ['score.json', '--exp', 'null.json', ...base],                        // a null plan
    ['score.json', '--exp', 'withdrawn.json', ...base],                   // N1: withdrawnPredictions not a list
    ['score.json', '--exp', 'held.json', ...base],                        // N1: mustNotMoveAfter not a list
    ['gain.json', '--exp', 'units.json', ...base, '--geometry', 'geo.json'],    // a geometry row with a numeric line
    ['gain.json', '--exp', 'units.json', ...base, '--geometry', 'geo2.json'],   // N1: units has no entry for the gain's platform
  ];
  for (const argv of cases) {
    const r = runNode(CLI, argv, { cwd: dir });
    assert.equal(r.status, 2, argv.join(' '));
    assert.equal(r.stdout, '', argv.join(' '));
    assert.match(r.stderr, /^REFUSED — could not finish: TypeError: [^\n]*\(exit 2; TITAN_DEBUG=1 prints the stack\)\n$/, argv.join(' '));
  }
});

test('CLI: a reader that closes the pipe early does not turn a holding verdict into exit 1 (EPIPE)', (t) => {
  if (spawnSync('bash', ['-c', 'command -v head'], { encoding: 'utf8' }).status !== 0) { t.skip('no bash / head on this host'); return; }
  const dir = path.join(tmp, 'epipe');
  fs.mkdirSync(dir, { recursive: true });
  // ~300 KB of read-out, well past any pipe buffer, so the write must meet a closed pipe.
  const preds = Array.from({ length: 3000 }, (_, i) => ({ cell: `css-x/p${i}.html web`, from: 'f', to: 'P', confidence: 'LOW' }));
  fs.writeFileSync(path.join(dir, 'exp.json'), JSON.stringify(makeExp({ base: 'synth-open', lanes: { L1: { predictions: preds } } })));
  fs.writeFileSync(path.join(dir, 'score.json'), JSON.stringify(makeScore()));
  // The script is a literal and holds no path: node and the CLI travel as environment values, which bash expands as
  // single words and never parses. bash runs the CLI | head -c 1 and reports the left side's exit.
  const r = spawnSync('bash', ['-c', '"$T_NODE" "$T_CLI" score.json --exp exp.json 2>err.txt | head -c 1 >/dev/null; echo "${PIPESTATUS[0]}"'],
    { encoding: 'utf8', cwd: dir, env: { ...process.env, T_NODE: process.execPath, T_CLI: CLI } });
  assert.equal(r.stdout.trim(), '0', 'piped exit');
  assert.equal(fs.readFileSync(path.join(dir, 'err.txt'), 'utf8'), '', 'no stack trace on stderr');
  const full = runNode(CLI, ['score.json', '--exp', 'exp.json'], { cwd: dir });
  assert.equal(full.status, 0);
  assert.ok(full.stdout.length > 200000 && full.stdout.endsWith('\nADJUDICATION: R1–R5 hold\n'));
});

test('forward use: a synthetic plan for a wave that does not exist adjudicates end to end via --exp; --wave for it is refused', () => {
  const dir = path.join(tmp, 'wave97');
  fs.mkdirSync(dir, { recursive: true });
  const exp = makeExp({ wave: 97, base: 'w97-open', expected: { lost: ['css-x/l.html android'], unmeasuredNow: [], newlyMeasured: [] },
    lanes: { 'L1-new': { predictions: [{ cell: 'css-x/a.html web', from: 'f', to: 'P', confidence: 'HIGH', gating: true, floor: 0.95 }], mustNotMove: ['css-x/m.html ios'] } } });
  const score = makeScore({ prev: 'w97-open', cur: 'w97-final', gained: [cell('a', 'web', 0.9, 0.98, [false, true])],
    lost: [cell('l', 'android', 0.99, 0.5, [true, false])], movers: [cell('m', 'ios', 0.97, 0.9705)] });
  fs.writeFileSync(path.join(dir, 'expectations.json'), JSON.stringify(exp));
  fs.writeFileSync(path.join(dir, 'score.json'), JSON.stringify(score));
  const r = runNode(CLI, ['score.json', '--exp', 'expectations.json'], { cwd: dir });
  assert.equal(r.stderr, '');
  assert.equal(r.status, 0);
  assert.match(r.stdout, /^record {2}w97-open → w97-final\n/);
  assert.match(r.stdout, /ok {3}R1 {2}lost 1; pre-registered 1; outside the list 0\n/);
  assert.match(r.stdout, / {4}L1-new {2}css-x\/a\.html web: predicted f → P \(HIGH, gating, floor 0\.95\) — measured P 0\.98\n/);
  assert.match(r.stdout, /ok {3}R5 {2}must-not-move cells 1, moved 0\n/);
  assert.ok(r.stdout.endsWith('\nADJUDICATION: R1–R5 hold\n'));
  const w = runNode(CLI, ['score.json', '--wave', '97'], { cwd: dir });
  assert.equal(w.status, 2);
  assert.match(w.stderr, /REFUSED — plan not found: .*wave97-plan.expectations\.json/);
});

test('no wave literal in the tool code: every wave-number hit is on a comment line', () => {
  for (const file of [CLI, LIB]) {
    const bad = fs.readFileSync(file, 'utf8').split('\n')
      .map((line, i) => [i + 1, line])
      .filter(([, line]) => /wave[0-9]{2}/.test(line) && !/^\s*(\/\/|#!)/.test(line));
    assert.deepEqual(bad, [], `${path.basename(file)} carries a wave literal in code`);
  }
});

test('the library is pure: no fs, no child process, no process access', () => {
  const code = fs.readFileSync(LIB, 'utf8').split('\n').filter((l) => !/^\s*\/\//.test(l)).join('\n');
  // The only import allowed is the shared helper module (CONTRACT §2: helpers are imported, not copied).
  const imports = code.split('\n').filter((l) => /\bimport\b/.test(l));
  assert.deepEqual(imports, ["import { PLATFORMS, revertedDecisions } from './gate-common.mjs';"], 'adjudicate-lib.mjs imports only gate-common.mjs');
  assert.doesNotMatch(code, /\bfs\.|node:/, 'no fs, no node builtins');
  assert.doesNotMatch(code, /\bprocess\./);
  assert.doesNotMatch(code, /\bconsole\./);
  assert.doesNotMatch(code, /\brequire\(/);
});
