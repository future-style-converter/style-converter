// tools/titan/probe-readout.test.mjs — pins for the shared probe reader (probe-readout.mjs + probe-readout-lib.mjs).
//
// Kinds (CONTRACT.md §2 "Tests"): unit tests on a synthetic plan + score record built here; committed-record goldens
// (wave-55 final IDENTICAL, wave-54 final / stage-2-restated by the named projection wave54-labels — all inputs tracked,
// CI); a DIFFERENTIAL against the frozen wave55-plan/probe-readout.mjs run from a temp copy on the synthetic inputs (CI);
// local-history goldens (wave-55 stage records against plans at commits listed in fixtures/probe-readout/goldens.json);
// one local-run golden (the score record regenerated from the two run dirs, then read). Every test is a top-level
// test() from literals, so "# tests" is the same on every machine.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { REPO_ROOT, TITAN_DIR, UsageError } from './gate-common.mjs';
import { localRunOrSkip, gitCommitOrSkip } from './gate-testkit.mjs';
import { readProbe, resolveOwner, parseOwner } from './probe-readout-lib.mjs';
import { USAGE } from './probe-readout.mjs';
import { loadRun, diffRuns } from './score-gate.mjs';

const CLI = path.join(TITAN_DIR, 'probe-readout.mjs');
const FIX = path.join(TITAN_DIR, 'fixtures', 'probe-readout');
const GOLD = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const OWNER = GOLD.mayMoveOwner;
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'probe-readout-'));
const rel = (p) => path.join(REPO_ROOT, p);
const cli = (args, opts = {}) => spawnSync(process.execPath, [CLI, ...args], { encoding: 'utf8', ...opts });

// ── synthetic inputs ── one row per cell: [list, '<sec>/<name>', platform, prev, cur, prevPass, curPass]
const P = true, F = false;
const HOLD = [
  ['movers', 'sec-a/car1', 'web', 0.96, 0.97, P, P],   // carrier of L1 U1 and its gating row (floor 0.95)
  ['movers', 'sec-a/car2', 'web', 0.9, 0.9, F, F],     // carrier of L2 U2
  ['movers', 'sec-a/fall', 'web', 0.98, 0.981, P, P],  // rule-2 row
  ['movers', 'sec-a/und', 'web', 0.98, 0.98, P, P],    // undirected row
  ['movers', 'sec-a/pre', 'web', 0.98, 0.98, P, P],    // down-preregistered row (Δ-0.0018 predicted)
  ['movers', 'sec-b/gate', 'web', 0.97, 0.97, P, P],   // gating row in the second section
  ['movers', 'sec-a/mnm', 'web', 0.9, 0.9, F, F],      // a lane's must-not-move line
  ['movers', 'sec-a/comp', 'web', 0.9, 0.9, F, F],     // mustNotMoveComplement
  ['movers', 'sec-a/may1', 'android', 0.9, 0.901, F, F], // may-move, within the band
  ['movers', 'sec-a/may2', 'android', 0.9, 0.9, F, F],   // may-move, still
  ['movers', 'sec-a/may3', 'android', 0.9, 0.95, F, F],  // may-move beyond the band, look recorded → LOOKED
  ['movers', 'sec-a/ring', 'web', 0.9, 0.9, F, F],     // ring-fenced
];
function mkScore(rows, { prev = 'synth-open', cur = 'synth-probe', missing = [], extraMeasured = 0, sections = ['sec-a', 'sec-b', 'sec-c'] } = {}) {
  const s = { prev, cur, totals: { prev: { web: { measured: extraMeasured }, ios: { measured: 0 }, android: { measured: 0 } } },
    gained: [], lost: [], movers: [], newlyMeasured: [], unmeasuredNow: [], sections: {}, missingSections: missing };
  for (const sec of sections) if (!missing.includes(sec)) s.sections[sec] = {};
  for (const [list, id, platform, p, c, pp, cp] of rows) {
    s[list].push({ sec: id.split('/')[0], test: `css/${id}.html`, platform, prev: p, cur: c, prevPass: pp, curPass: cp });
    if (list !== 'newlyMeasured') s.totals.prev[platform].measured++;
  }
  return s;
}
const set = (rows, id, plat, patch) => rows.map((r) => (r[1] === id && r[2] === plat ? patch(r.slice()) : r));
function mkPlan(over = {}) {
  return {
    base: 'synth-open',
    lanes: {
      'L1-alpha': {
        revertUnits: { U1: { captures: { web: ['wpt__sec-a__car1', 'wpt__sec-a__fall', 'wpt__sec-a__und', 'wpt__sec-a__pre', 'wpt__sec-b__gate'] }, revertOrder: ['U1b', 'U1'] } },
        predictions: [
          { cell: 'sec-a/car1.html web', to: 'P ≈0.97', confidence: 'HIGH', gating: true, floor: 0.95, units: ['U1'] },
          { cell: 'sec-a/fall.html web', to: 'P', confidence: 'MED', units: ['U1'] },
          { cell: 'sec-a/und.html web', to: 'P', confidence: 'MED', direction: 'undirected', units: ['U1'] },
          { cell: 'sec-a/pre.html web', to: 'P', confidence: 'MED', direction: 'down-preregistered', predictedDelta: -0.0018, units: ['U1'] },
          { cell: 'sec-b/gate.html web', to: 'P', confidence: 'HIGH', gating: true, floor: 0.95, units: ['U1'] },
        ],
        mustNotMove: ['sec-a/mnm.html web'],
      },
      'L2-beta': { revertUnits: { U2: { captures: { web: ['wpt__sec-a__car2'] } } }, predictions: [] },
      'L6-android-paint-order': { revertUnits: { U2: { captures: { android: ['wpt__sec-b__own'] }, revertOrder: ['U2'] } }, predictions: [] },
    },
    stage1Probe: { sections: ['sec-a'] },
    probeRun: { sections: ['sec-a', 'sec-b'] },
    mustNotMoveComplement: { cells: ['sec-a/comp.html web'] },
    unionMayMoveCaptures: { web: [], android: ['wpt__sec-a__may1', 'wpt__sec-a__may2', 'wpt__sec-a__may3'] },
    ringFenced: { test: 'sec-a/ring.html', cells: ['sec-a/ring.html web'] },
    probeDecisions: { reverted: [], looks: [{ cell: 'sec-a/may3.html android', run: 'synth-probe', picture: 'a band now under its child', why: 'PLAN item 9: kept' }] },
    ...over,
  };
}
const OWN = { lane: 'L6-android-paint-order', unit: 'U2' };
const read = (rows, opts = {}, plan = mkPlan(), scoreOpts = {}) => readProbe(mkScore(rows, scoreOpts), plan, { base: 'synth-open', owner: OWN, ...opts });
const text = (r) => r.out.join('\n');
let nfile = 0;
const writeJson = (obj) => { const f = path.join(tmp, `in-${nfile++}.json`); fs.writeFileSync(f, JSON.stringify(obj)); return f; };

// The projection wave54-labels: wave 54's reader printed four label lines differently (non-carrier header, count line,
// "recorded for another stage", the PROBE tail). Header dropped; count line reduced to its three numbers; the rest mapped.
function proj54(s) {
  return s.split('\n').flatMap((l) => {
    if (l.startsWith('non-carrier cells —') || l.startsWith('leak signals (score side of rule 5)')) return [];
    const m = /^ {2}(\d+) non-carrier cells read \((\d+) (?:of them )?must-not-move lines[^)]*\); (\d+) leak signal\(s\)$/.exec(l);
    if (m) return [`  ${m[1]} non-carrier cells read (${m[2]} must-not-move lines); ${m[3]} leak signal(s)`];
    if (l.startsWith('PROBE: revert rules fired')) return ['PROBE: revert rules fired — revert the named units'];
    return [l.replace('recorded for another stage', 'recorded for another lane')];
  }).join('\n');
}
function golden(name, planArgs) {
  const g = GOLD.records[name];
  for (const f of [g.score, g.record]) assert.ok(fs.existsSync(rel(f)), `tracked golden input missing: ${f}`);
  const owner = fs.readFileSync(rel(g.record), 'utf8').includes('may-move') ? ['--may-move-owner', OWNER] : [];
  const r = cli([rel(g.score), ...(planArgs || g.plan.split(' ')), ...g.args, ...owner]);
  return { g, r, want: fs.readFileSync(rel(g.record), 'utf8') };
}
function historyGolden(t, name) {
  const g = GOLD.records[name];
  if (!gitCommitOrSkip(t, g.planCommit)) return;
  const show = spawnSync('git', ['--no-optional-locks', '-C', REPO_ROOT, 'show', `${g.planCommit}:${GOLD.planPath}`], { encoding: 'utf8', maxBuffer: 1 << 26 });
  assert.equal(show.status, 0, show.stderr);
  const plan = path.join(tmp, `${name}.plan.json`); fs.writeFileSync(plan, show.stdout);
  const { r, want } = golden(name, ['--exp', plan]);
  assert.equal(r.stderr, ''); assert.equal(r.stdout, want); assert.equal(r.status, g.exit);
}

test('cli: launched through a symlink in os.tmpdir() with no arguments → exit 2 and the usage line', () => {
  const link = path.join(tmp, 'probe-readout-link.mjs');
  fs.symlinkSync(CLI, link);
  const r = spawnSync(process.execPath, [link], { encoding: 'utf8' });
  assert.equal(r.status, 2);
  assert.equal(r.stderr.split('\n')[0], USAGE);
  assert.match(r.stderr, /REFUSED — exactly one <score\.json> is required/);
});

test('golden IDENTICAL (CI): wave-55 final read-out from the tracked score record and plan', () => {
  const { g, r, want } = golden('w55-final');
  assert.equal(r.stderr, ''); assert.equal(r.stdout, want); assert.equal(r.status, g.exit);
});

test('golden PROJECTION(wave54-labels) (CI): wave-54 final read-out', () => {
  const { g, r, want } = golden('w54-final');
  assert.equal(r.stderr, ''); assert.equal(r.status, g.exit);
  assert.notEqual(r.stdout, want, 'the wording differs; the projection is what is compared');
  assert.equal(proj54(r.stdout), proj54(want));
});

test('golden PROJECTION(wave54-labels) (CI): wave-54 stage-2 restated read-out (11 leak signals, exit 1)', () => {
  const { g, r, want } = golden('w54-stage2-restated');
  assert.equal(r.status, g.exit);
  assert.equal(proj54(r.stdout), proj54(want));
  assert.match(r.stdout, /leak signals 11 /);
});

test('golden IDENTICAL (local-history): wave-55 stage-1 read-out against the pre-landing plan', (t) => historyGolden(t, 'w55-stage1'));
test('golden IDENTICAL (local-history): wave-55 stage-1 regen read-out against the regenerated plan', (t) => historyGolden(t, 'w55-stage1-regen'));
test('golden IDENTICAL (local-history): wave-55 stage-2 read-out (26 sections, may-move owner named)', (t) => historyGolden(t, 'w55-stage2'));

test('golden IDENTICAL (local-run): score record regenerated from the two run dirs, then read', (t) => {
  const [openId, finalId] = GOLD.runs;
  const src = 'tools/titan/fixtures/probe-readout/goldens.json';
  const openDir = localRunOrSkip(t, openId, { source: src }); if (!openDir) return;
  const finalDir = localRunOrSkip(t, finalId, { source: src }); if (!finalDir) return;
  const d = diffRuns(loadRun(openDir), loadRun(finalDir), { moverThreshold: 0 });
  const json = JSON.stringify({ prev: path.basename(openDir), cur: path.basename(finalDir), ...d }, null, 1);
  assert.equal(json, fs.readFileSync(rel(GOLD.records['w55-final'].score), 'utf8'), 'score-gate regenerates the tracked record');
  const { r, want } = golden('w55-final', ['--wave', '55']);
  const r2 = cli([writeJson(JSON.parse(json)), '--wave', '55', '--may-move-owner', OWNER]);
  assert.equal(r2.stdout, want); assert.equal(r2.stdout, r.stdout); assert.equal(r2.status, 0);
});

test('differential (CI): the frozen wave-55 reader and the shared CLI agree byte for byte on synthetic inputs', () => {
  const frozenSrc = rel('tools/titan/results/wave55-plan/probe-readout.mjs');
  assert.ok(fs.existsSync(frozenSrc), 'the frozen per-wave copy is tracked and must exist');
  const mirror = path.join(tmp, 'mirror', 'tools', 'titan', 'results', 'wave55-plan');
  fs.mkdirSync(mirror, { recursive: true });
  const frozen = path.join(mirror, 'probe-readout.mjs');
  fs.copyFileSync(frozenSrc, frozen);                               // run a COPY, never the tracked file
  const plan = writeJson(mkPlan());
  const lost = set(HOLD, 'sec-a/car1', 'web', (r) => { r[0] = 'lost'; r[4] = 0.94; r[6] = F; return r; });
  const cases = [
    [mkScore(HOLD), []],
    [mkScore(lost), []],
    [mkScore(lost), ['--lanes', 'L2']],
    [mkScore(set(HOLD, 'sec-a/may2', 'android', (r) => { r[4] = 0.903; return r; })), []],
    [mkScore(set(HOLD, 'sec-a/comp', 'web', (r) => { r[4] = 0.9001; return r; })), ['--stage1']],
    [mkScore(HOLD, { missing: ['sec-b'] }), []],
    [mkScore(HOLD), ['--sections', 'sec-a,sec-c']],
    [mkScore(HOLD, { prev: 'other-open' }), []],                     // ORDER refusal
    [mkScore(HOLD, { extraMeasured: 1 }), []],                       // NOT A --movers 0 RECORD
    [mkScore(HOLD), ['--lanes', 'L9']],                              // UNKNOWN --lanes
  ];
  for (const [score, extra] of cases) {
    const f = writeJson(score);
    const a = spawnSync(process.execPath, [frozen, f, '--exp', plan, '--base', 'synth-open', ...extra], { encoding: 'utf8', cwd: tmp });
    const b = cli([f, '--exp', plan, '--may-move-owner', OWNER, ...extra], { cwd: tmp });
    assert.deepEqual([b.stdout, b.stderr, b.status], [a.stdout, a.stderr, a.status], `case ${extra.join(' ') || '(none)'}`);
  }
});

test('guards: wrong order and a thresholded record are refused (exit 2) before anything is read', () => {
  const o = read(HOLD, { base: 'other-open' });
  assert.equal(o.exitCode, 2); assert.deepEqual(o.out, []); assert.match(o.err[0], /^ORDER: this record is score-gate\.mjs synth-open → synth-probe/);
  const m = read(HOLD, {}, mkPlan(), { extraMeasured: 3 });
  assert.equal(m.exitCode, 2); assert.match(m.err[0], /^NOT A --movers 0 RECORD: 12 cells listed .* vs 15 scored on synth-open/);
  // checkRecord: one malformed part at a time, each named (a whole-record case alone would pin none of the parts)
  const badRec = (patch, re) => { const s = mkScore(HOLD); patch(s); assert.throws(() => readProbe(s, mkPlan(), { base: 'synth-open', owner: OWN }), (e) => e instanceof UsageError && /^not a score-gate\.mjs --json record/.test(e.message) && re.test(e.message)); };
  badRec((s) => delete s.movers, /: movers\)$/); badRec((s) => delete s.totals.prev.ios, /totals\.prev/); badRec((s) => delete s.totals, /totals\.prev/);
  badRec((s) => delete s.sections, /: sections\)$/); badRec((s) => delete s.missingSections, /: missingSections\)$/);
  badRec((s) => delete s.movers[0].sec, /without string test and sec/); badRec((s) => { s.lost.push(null); }, /without string test and sec/);
  badRec((s) => delete s.movers[1].test, /without string test and sec/);
  // checkPlan (verify N2): each shape that would be read WITHOUT crashing and give a wrong verdict is refused by name
  const bad = (plan, re, rows = HOLD) => assert.throws(() => read(rows, {}, plan), (e) => e instanceof UsageError && re.test(e.message));
  const lanes = (patch) => { const p = mkPlan(); patch(p.lanes['L1-alpha'], p); return p; };
  bad(mkPlan({ lanes: { ...mkPlan().lanes, 'L3-null': null } }), /malformed plan: lanes\.L3-null$/);
  bad(mkPlan({ lanes: [] }), /the plan has no "lanes" object/);
  bad(lanes((l) => { l.revertUnits = 'U1'; }), /malformed plan: lanes\.L1-alpha\.revertUnits$/);
  bad(lanes((l) => { l.revertUnits.U1 = 'x'; }), /malformed plan: lanes\.L1-alpha\.revertUnits\.U1$/);
  bad(lanes((l) => { l.revertUnits.U1.captures = 5; }), /malformed plan: lanes\.L1-alpha\.revertUnits\.U1\.captures$/);
  bad(lanes((l) => { l.revertUnits.U1.captures = { web: 'wpt__sec-a__car1' }; }), /lanes\.L1-alpha\.revertUnits\.U1\.captures$/);
  bad(lanes((l) => { l.predictions = 'x'; }), /malformed plan: lanes\.L1-alpha\.predictions$/);
  bad(lanes((l) => { delete l.predictions[4].cell; }), /malformed plan: lanes\.L1-alpha\.predictions$/);
  bad(lanes((l) => { l.predictions.push(null); }), /malformed plan: lanes\.L1-alpha\.predictions$/);
  bad(mkPlan({ unionMayMoveCaptures: 5 }), /malformed plan: unionMayMoveCaptures$/);
  bad(mkPlan({ unionMayMoveCaptures: { android: 'wpt__sec-a__may1' } }), /malformed plan: unionMayMoveCaptures$/);
  bad(mkPlan({ probeDecisions: { reverted: [], looks: {} } }), /probeDecisions\.looks/);
  bad(mkPlan({ probeDecisions: { reverted: [], looks: [null] } }), /probeDecisions\.looks/);
  bad(mkPlan({ probeDecisions: { reverted: [], looks: [{ cell: 'sec-a/may3.html android', run: 'r', picture: 'p' }] } }), /probeDecisions\.looks/);
  bad(mkPlan({ probeDecisions: { reverted: [], looks: [{ cell: 5, run: 'r', picture: 'p', why: 'w' }] } }), /probeDecisions\.looks/);
  // ...and the optional keys stay optional: a null may-move list, a lane with no revertUnits or predictions, no looks
  const lax = mkPlan({ unionMayMoveCaptures: { web: null, android: mkPlan().unionMayMoveCaptures.android }, probeDecisions: { reverted: [] } });
  lax.lanes['L3-bare'] = {};
  assert.equal(read(set(HOLD, 'sec-a/may3', 'android', (r) => { r[4] = 0.9; return r; }), {}, lax).exitCode, 0);
  const noUnits = mkPlan(); delete noUnits.lanes['L1-alpha'].predictions[1].units;
  assert.equal(read(HOLD, {}, noUnits).exitCode, 0, 'a row without units is fine while it does not fire');
  bad(noUnits, /prediction L1-alpha sec-a\/fall\.html web fires but has no "units" list/, set(HOLD, 'sec-a/fall', 'web', (r) => { r[4] = 0.97; return r; }));
  assert.throws(() => resolveOwner(null, OWN), /the plan is not a JSON object/);
});

test('usage: missing values, empty --sections entries, unknown options and plans are exit 2, never a vacuous read', () => {
  const s = writeJson(mkScore(HOLD)); const p = writeJson(mkPlan());
  const own = ['--may-move-owner', OWNER];
  const refusals = [
    [[s, '--exp', p, ...own, '--sections'], /--sections given without a value/],
    [[s, '--exp', p, ...own, '--sections', 'sec-a,'], /an empty --sections entry/],
    [[s, '--exp', p, ...own, '--lanes', 'L9'], /^UNKNOWN --lanes "L9"/],
    [[s, s, '--exp', p, ...own], /exactly one <score\.json> is required \(got 2\)/],
    [[s, '--exp', p, ...own, '--bogus'], /unknown option --bogus/],
    [[s, ...own], /no plan named/],
    [[s, '--exp', p, '--wave', '97', ...own], /not both/],
    [[s, '--exp', p, '--may-move-owner', 'L6-android-paint-order'], /wants <lane>:<unit>/],
    [[path.join(tmp, 'absent.json'), '--exp', p, ...own], /cannot read score record/],
    // skeptic S1 / verify N2: EVERY flag, repeated, is refused — never narrowed to its first value
    ...[['--exp', p], ['--wave', '55'], ['--base', 'synth-open'], ['--sections', 'sec-a'], ['--lanes', 'L1'], ['--may-move-owner', OWNER], ['--stage1']]
      .map((fv) => [[s, '--exp', p, ...own, ...fv, ...fv], `REFUSED — ${fv[0]} given more than once`]),
    // skeptic S4 / S5 / S6: a null plan, an owner unit the lane lacks, an empty sections list
    [[s, '--exp', writeJson(null), ...own], /the plan is not a JSON object/],
    [[s, '--exp', p, '--may-move-owner', 'L6-android-paint-order:NOPE'], /owner unit NOPE is not a revert unit of lane L6-android-paint-order \(U2\)/],
    [[s, '--exp', writeJson(mkPlan({ probeRun: { sections: [] } })), ...own], /probeRun\.sections is empty and no --sections was given/],
  ];
  for (const [args, re] of refusals) {
    const r = cli(args); assert.equal(r.status, 2, args.join(' ')); assert.equal(r.stdout, '');
    if (typeof re === 'string') assert.ok(r.stderr.includes(re), `${re}\n${r.stderr}`); else assert.match(r.stderr, re);
  }
  // S6 refuses an empty plan list only when nothing else names the sections: --sections still reads (verify N2)
  const named = read(HOLD, { sections: 'sec-a' }, mkPlan({ probeRun: { sections: [] } }));
  assert.equal(named.exitCode, 0); assert.match(named.out[0], /NOTE --sections names sec-a outside/); assert.match(named.out[2], /sections read \(1, --sections\): sec-a$/);
});

test('catch-all (verify N1): a plan shape no check names still ends in ONE stderr line and exit 2, never a stack or exit 1', () => {
  const s = writeJson(mkScore(HOLD));
  const shapes = [
    mkPlan({ probeDecisions: { reverted: [null], looks: [] } }),
    mkPlan({ probeDecisions: { reverted: [{ lane: 'L2-beta', unit: 'U2', mustNotMoveAfter: 'sec-a/x.html web' }], looks: [] } }),
    mkPlan({ mustNotMoveComplement: { cells: 'sec-a/comp.html web' } }),
    mkPlan({ ringFenced: { cells: 5 } }),
    (() => { const p = mkPlan(); p.lanes['L1-alpha'].mustNotMove = 'sec-a/mnm.html web'; return p; })(),
    (() => { const p = mkPlan(); p.lanes['L2-beta'].revertUnits.U2.captures.web = [5]; return p; })(),
  ];
  for (const plan of shapes) {
    const r = cli([s, '--exp', writeJson(plan), '--may-move-owner', OWNER], { env: { ...process.env, TITAN_DEBUG: '' } });
    assert.equal(r.status, 2, r.stderr); assert.equal(r.stdout, '');
    assert.match(r.stderr, /^REFUSED — could not finish: TypeError: .* \(exit 2; TITAN_DEBUG=1 prints the stack\)\n$/);
  }
});

test('rule 1: a lost carrier fires and names its unit with the revertOrder; a non-deciding lane only records it', () => {
  const lost = set(HOLD, 'sec-a/car1', 'web', (r) => { r[0] = 'lost'; r[4] = 0.94; r[6] = F; return r; });
  const r = read(lost);
  assert.equal(r.exitCode, 1); assert.equal(r.fired[1], 1); assert.equal(r.fired[3], 1, 'the gating row of the same cell is below floor');
  assert.match(text(r), /\n {2}FIRES {5}sec-a\/car1\.html web {2}P 0\.96 → f 0\.94 {2}\[carrier of L1-alpha U1\]/);
  assert.match(text(r), /L1-alpha U1 {2}\(revertOrder U1b → U1\): 2 reason\(s\)/);
  const rec = read(lost, { lanes: 'L2' });
  assert.equal(rec.fired[1], 0); assert.match(text(rec), /recorded {2}sec-a\/car1\.html web .*not a deciding lane\]/);
  // skeptic S2: a lost carrier in a section the read does not cover is not decided
  const other = read(lost, { sections: 'sec-b' });
  assert.equal(other.fired[1], 0); assert.equal(other.exitCode, 0); assert.doesNotMatch(text(other), /car1/);
});

test('rule 2: a fall at the bar fires (-0.002) and past it (-0.0021), inside it does not (-0.0019); undirected falls are read and exempt', () => {
  const at = (d) => read(set(HOLD, 'sec-a/fall', 'web', (r) => { r[4] = +(0.98 + d).toFixed(4); return r; }));
  assert.equal(at(-0.002).fired[2], 1, 'the bar itself is inclusive (d <= bar)'); assert.match(text(at(-0.002)), /FIRES .*rule 2 Δ-0\.002 <= -0\.002/);
  assert.equal(at(-0.0021).fired[2], 1); assert.match(text(at(-0.0021)), /FIRES .*rule 2 Δ-0\.0021 <= -0\.002/);
  // the "ok" line of a non-gating row: printed from |Δ| = 0.002 up, not below
  assert.match(text(at(0.002)), /\n {2}ok {8}L1-alpha {2}sec-a\/fall\.html web .* Δ\+0\.002 /);
  assert.doesNotMatch(text(at(0.0019)), /sec-a\/fall\.html/);
  assert.equal(at(-0.0019).fired[2], 0); assert.equal(at(-0.0019).exitCode, 0);
  const und = read(set(HOLD, 'sec-a/und', 'web', (r) => { r[4] = 0.97; return r; }));
  assert.equal(und.exitCode, 0); assert.match(text(und), /READ {6}L1-alpha {2}sec-a\/und\.html web .*undirected fall/);
});

test('rule 2, down-preregistered: the bar moves to predictedDelta − 0.002 (Δ-0.003 holds, Δ-0.0039 fires)', () => {
  const at = (cur) => read(set(HOLD, 'sec-a/pre', 'web', (r) => { r[4] = cur; return r; }));
  assert.equal(at(0.977).fired[2], 0); assert.equal(at(0.977).exitCode, 0);
  assert.equal(at(0.9761).fired[2], 1); assert.match(text(at(0.9761)), /rule 2 Δ-0\.0039 <= -0\.0038/);
});

test('rule 3: a gating row below its floor, a flipped verdict, or no probe score fires', () => {
  assert.equal(read(set(HOLD, 'sec-b/gate', 'web', (r) => { r[4] = 0.949; return r; })).fired[3], 1);
  assert.equal(read(set(HOLD, 'sec-b/gate', 'web', (r) => { r[6] = F; return r; })).fired[3], 1);
  const gone = read(HOLD.filter((r) => r[1] !== 'sec-b/gate'));
  assert.equal(gone.fired[3], 1); assert.equal(gone.unmeasured, 1); assert.match(text(gone), /UNMEASURED L1-alpha {2}sec-b\/gate\.html web {2}not scored on either side/);
});

test('sections: a narrowed read never reports another section UNMEASURED; a missing section is exit 3; strays print a NOTE', () => {
  const narrowed = read(HOLD.filter((r) => r[1] !== 'sec-b/gate'), { sections: 'sec-a' });
  assert.equal(narrowed.exitCode, 0); assert.doesNotMatch(text(narrowed), /UNMEASURED/);
  assert.match(narrowed.out[1], /sections read \(1, --sections\): sec-a$/);
  const miss = read(HOLD.filter((r) => r[1] !== 'sec-b/gate'), {}, mkPlan(), { missing: ['sec-b'] });
  assert.equal(miss.exitCode, 3); assert.deepEqual(miss.missing, ['sec-b']); assert.match(text(miss), /PROBE: no rule fired, but the read is INCOMPLETE/);
  // skeptic S2: nothing fired and no section is missing, but a (non-gating) prediction row went unmeasured → exit 3
  const unm = read(HOLD.filter((r) => r[1] !== 'sec-a/fall'));
  assert.deepEqual([unm.exitCode, unm.unmeasured, unm.missing], [3, 1, []]); assert.equal(unm.fired[3], 0);
  assert.match(text(unm), /UNMEASURED L1-alpha {2}sec-a\/fall\.html web/); assert.match(text(unm), /read is INCOMPLETE/);
  const stray = read(HOLD, { sections: 'sec-a,sec-c' });
  assert.equal(stray.out[0], "  NOTE --sections names sec-c outside this run's listed sections (probeRun); read anyway");
  assert.match(read(HOLD, { stage1: true }).out[1], /sections read \(1, stage 1\): sec-a$/);
});

test('non-carrier: complement and one-sided cells leak; may-move within the band is printed; LOOKED and RING-FENCED never fire', () => {
  const hold = read(HOLD);
  assert.equal(hold.exitCode, 0, text(hold));
  assert.match(text(hold), /may-move {2}sec-a\/may1\.html android {2}f 0\.9 → f 0\.901 Δ0\.001 — within L6's 0\.002 band/);
  assert.match(text(hold), /LOOKED {4}sec-a\/may3\.html android .*looked at \(synth-probe\): "a band now under its child" — PLAN item 9; kept/);
  assert.match(text(hold), / {2}6 non-carrier cells read \(2 must-not-move lines, 3 L6 may-move of which 1 moved within the band\); 0 leak signal\(s\)/);
  const comp = read(set(HOLD, 'sec-a/comp', 'web', (r) => { r[4] = 0.9001; return r; }));
  assert.equal(comp.fired.leak, 1); assert.match(text(comp), /LEAK {6}sec-a\/comp\.html web .* must-not-move of complement — bisect/);
  const one = read([...HOLD, ['newlyMeasured', 'sec-a/new', 'ios', null, 0.9, null, F]]);
  assert.equal(one.fired.leak, 1); assert.match(text(one), /LEAK {6}sec-a\/new\.html ios {2}— — → f 0\.9 \[newlyMeasured\] \(scored on one side only\)/);
  // verify N2: the other side — scored on the base, unmeasured on the probe — carries the same tail
  const gone = read([...HOLD, ['unmeasuredNow', 'sec-a/gone', 'ios', 0.9, null, F, null]]);
  assert.equal(gone.fired.leak, 1); assert.match(text(gone), /LEAK {6}sec-a\/gone\.html ios {2}f 0\.9 → — — \[unmeasuredNow\] \(scored on one side only\) — bisect/);
  // skeptic S3: a moved non-carrier scored on BOTH sides leaks with no one-side tail (wave 54's wording)
  const both = read([...HOLD, ['movers', 'sec-a/plain', 'web', 0.9, 0.91, F, F]]);
  assert.equal(both.fired.leak, 1); assert.match(text(both), /\n {2}LEAK {6}sec-a\/plain\.html web {2}f 0\.9 → f 0\.91 \[movers\] — bisect by commit \(rule 5\)/);
  const ring = read(set(HOLD, 'sec-a/ring', 'web', (r) => { r[4] = 0.99; r[6] = P; r[0] = 'gained'; return r; }));
  assert.equal(ring.exitCode, 0); assert.match(text(ring), /RING-FENCED sec-a\/ring\.html web .*\[gained\] — report plainly/);
});

test('may-move beyond the band with no recorded look is a leak signal that names the owner unit', () => {
  const r = read(set(HOLD, 'sec-a/may2', 'android', (x) => { x[4] = 0.9021; return x; }));
  assert.equal(r.exitCode, 1); assert.equal(r.fired.leak, 1);
  assert.match(text(r), /MAY-MOVE {2}sec-a\/may2\.html android .*beyond L6's 0\.002 band: LOOK — a band now under its child → keep U2 and record it; anything else → revert L6 U2/);
  assert.deepEqual([...r.named.keys()], ['L6-android-paint-order U2']);
  assert.equal(read(set(HOLD, 'sec-a/may2', 'android', (x) => { x[4] = 0.902; return x; })).exitCode, 0, 'Δ = 0.002 is within');
});

test('probe decisions: a reverted unit carries nothing, its withdrawn rows are skipped, its cells become must-not-move', () => {
  const plan = mkPlan({ probeDecisions: { reverted: [{ lane: 'L1-alpha', unit: 'U1', withdrawnPredictions: ['sec-a/car1.html web'], mustNotMoveAfter: ['sec-a/car1.html web'] }], looks: mkPlan().probeDecisions.looks } });
  const still = set(HOLD, 'sec-a/fall', 'web', (x) => { x[4] = 0.98; return x; });   // U1's other cells stop being carriers too
  const r = read(set(still, 'sec-a/car1', 'web', (x) => { x[0] = 'lost'; x[4] = 0.94; x[6] = F; return x; }), {}, plan);
  assert.equal(r.fired[1], 0); assert.equal(r.fired[3], 0); assert.equal(r.fired.leak, 1);
  assert.match(text(r), /LEAK {6}sec-a\/car1\.html web .*\[lost\] must-not-move of probe-revert:U1/);
  assert.doesNotMatch(text(r), /L1-alpha {2}sec-a\/car1/);
});

test('may-move owner: plan key, then flag; a disagreement, a missing owner or an unknown lane is refused', () => {
  const owned = mkPlan({ mayMoveOwner: { lane: 'L2-beta', unit: 'U2' } });
  assert.deepEqual(resolveOwner(owned, null), { lane: 'L2-beta', unit: 'U2' });
  assert.deepEqual(resolveOwner(owned, { lane: 'L2-beta', unit: 'U2' }), { lane: 'L2-beta', unit: 'U2' });
  assert.throws(() => resolveOwner(owned, OWN), /disagrees with the plan's mayMoveOwner/);
  assert.deepEqual(resolveOwner(mkPlan(), parseOwner(OWNER)), OWN);
  assert.throws(() => resolveOwner(mkPlan(), null), /a may-move class .* but no owner/);
  assert.equal(resolveOwner(mkPlan({ unionMayMoveCaptures: { android: [] } }), null), null, 'no may-move class: no owner needed');
  assert.throws(() => resolveOwner(mkPlan(), { lane: 'L9-none', unit: 'U1' }), /not a lane of the plan/);
  assert.throws(() => resolveOwner(mkPlan(), { lane: 'L6-android-paint-order', unit: 'U9' }), /owner unit U9 is not a revert unit of lane L6-android-paint-order \(U2\)/);
  assert.throws(() => resolveOwner(mkPlan({ mayMoveOwner: { lane: 'L2-beta', unit: 'U7' } }), null), /owner unit U7 is not a revert unit/);
  assert.throws(() => parseOwner(':U2'), UsageError); assert.throws(() => parseOwner('L6:'), UsageError);
  const noClass = read(HOLD.filter((r) => !r[1].startsWith('sec-a/may')), { owner: null }, mkPlan({ unionMayMoveCaptures: {} }));
  assert.match(text(noClass), /must-not-move \(any move = leak signal\), may-move \(0\.002 band\), ring-fenced/);
});

test('base: --base wins, else the plan\'s "base", else a refusal — never a literal run id', () => {
  const s = writeJson(mkScore(HOLD));
  assert.equal(cli([s, '--exp', writeJson(mkPlan()), '--may-move-owner', OWNER]).status, 0);
  const r = cli([s, '--exp', writeJson(mkPlan()), '--may-move-owner', OWNER, '--base', 'other-open']);
  assert.equal(r.status, 2); assert.match(r.stderr, /needs other-open FIRST/);
  const nb = cli([s, '--exp', writeJson(mkPlan({ base: undefined })), '--may-move-owner', OWNER]);
  assert.equal(nb.status, 2); assert.match(nb.stderr, /no base run: pass --base <run-id>/);
});

test('forward use: a synthetic plan for a wave that does not exist, passed by --exp, runs end to end and writes nothing', () => {
  const dir = path.join(tmp, 'tools', 'titan', 'results', 'wave97-plan'); fs.mkdirSync(dir, { recursive: true });
  const plan = mkPlan({ base: 'synth97-open', mayMoveOwner: { lane: 'L4-delta', unit: 'U7' }, lanes: { ...mkPlan().lanes, 'L4-delta': { revertUnits: { U7: { revertOrder: ['U8', 'U7'] } } } } });
  delete plan.lanes['L6-android-paint-order'];
  fs.writeFileSync(path.join(dir, 'expectations.json'), JSON.stringify(plan));
  const score = path.join(tmp, 'w97-score.json');
  fs.writeFileSync(score, JSON.stringify(mkScore(set(HOLD, 'sec-a/may2', 'android', (x) => { x[4] = 0.95; return x; }), { prev: 'synth97-open' })));
  const cwd = fs.mkdtempSync(path.join(tmp, 'cwd-'));
  const before = fs.readdirSync(tmp).sort();
  const r = cli([score, '--exp', path.join(dir, 'expectations.json')], { cwd });
  assert.equal(r.status, 1, r.stderr);
  assert.match(r.stdout, /beyond L4's 0\.002 band: LOOK — .* keep U7 and record it; anything else → revert L4 U7/);
  assert.match(r.stdout, /L4-delta U7 {2}\(revertOrder U8 → U7\): 1 reason/);
  assert.doesNotMatch(r.stdout, /L6/);
  assert.deepEqual(fs.readdirSync(cwd), [], 'nothing written in the cwd'); assert.deepEqual(fs.readdirSync(tmp).sort(), before);
  assert.equal(cli([score, '--wave', '97']).status, 2, 'no wave-97 plan in the repo: refused, no fallback');
});

test('round 4 (cross S2): a run scored against itself is refused (exit 2); the documented exits are exactly 0 1 2 3, each produced', () => {
  // SELF: prev = cur — exact, and by letter case only (one folder on the campaign's case-insensitive volume)
  for (const [prev, cur] of [['synth-open', 'synth-open'], ['synth-open', 'SYNTH-OPEN']]) {
    const s = read(HOLD, {}, mkPlan(), { prev, cur });
    assert.deepEqual([s.exitCode, s.out, s.err.length], [2, [], 1], `${prev} → ${cur}`);
    assert.match(s.err[0], new RegExp(`^SELF: this record is score-gate\\.mjs ${prev} → ${cur}, a run scored against itself`));
  }
  // ...also when the self record carries a lost carrier (a relabelled record): refused before any rule is read
  const lost = set(HOLD, 'sec-a/car1', 'web', (r) => { r[0] = 'lost'; r[4] = 0.94; r[6] = F; return r; });
  assert.equal(read(lost, {}, mkPlan(), { cur: 'synth-open' }).exitCode, 2);
  // a near name is a different run and is read (the guard is equality, not a prefix / substring)
  assert.equal(read(HOLD, {}, mkPlan(), { cur: 'synth-open2' }).exitCode, 0);
  // prev / cur must be non-empty strings (checkRecord): a record that names no runs cannot be ordered
  for (const patch of [(s) => delete s.cur, (s) => { s.prev = 5; }, (s) => { s.cur = ''; }]) {
    const s = mkScore(HOLD); patch(s);
    assert.throws(() => readProbe(s, mkPlan(), { base: 'synth-open', owner: OWN }), (e) => e instanceof UsageError && /^not a score-gate\.mjs --json record \(missing or malformed: (prev|cur)\)$/.test(e.message));
  }
  // The documented exits (CLI header "Exit:" block, which readout-lib's VERDICT_EXITS is read from): exactly 0 1 2 3.
  const src = fs.readFileSync(CLI, 'utf8').split('\n');
  const i = src.findIndex((l) => l.startsWith('// Exit: '));
  const block = []; for (let j = i; j < src.length && /^\/\/ ( |Exit: )/.test(src[j]); j++) block.push(src[j].replace(/^\/\/\s*(Exit: )?/, ''));
  const codes = [...block.join(' ').matchAll(/(?:^|; )(\d) /g)].map((m) => +m[1]);
  assert.deepEqual(codes, [0, 1, 2, 3], block.join(' '));
  assert.match(block.join(' '), /0 no rule fired; 1 a rule fired .*; 2 usage, wrong order, a record of a run against itself \(SELF\).*; 3 nothing fired but a listed section is missing or a prediction row went unmeasured/);
  // ...and the CLI produces each one, and only through its documented cause
  const plan = writeJson(mkPlan());
  const run = (score) => cli([writeJson(score), '--exp', plan, '--may-move-owner', OWNER], { cwd: tmp });
  const got = [mkScore(HOLD), mkScore(lost), mkScore(HOLD, { cur: 'synth-open' }), mkScore(HOLD.filter((r) => r[1] !== 'sec-a/fall'))].map(run);
  assert.deepEqual(got.map((r) => r.status), [0, 1, 2, 3], got.map((r) => r.stdout + r.stderr).join('\n----\n'));
  assert.match(got[0].stdout, /PROBE: rules 1, 2, 3 and the must-not-move read hold/);
  assert.match(got[1].stdout, /PROBE: revert rules fired/);
  assert.deepEqual([got[2].stdout, got[2].stderr.trimEnd().split('\n').length], ['', 1]); assert.match(got[2].stderr, /^SELF: /);
  assert.match(got[3].stdout, /PROBE: no rule fired, but the read is INCOMPLETE/);
});

test('forward use: the tool code holds no wave literal outside comment lines', () => {
  for (const f of ['probe-readout.mjs', 'probe-readout-lib.mjs']) {
    const hits = fs.readFileSync(path.join(TITAN_DIR, f), 'utf8').split('\n').filter((l) => /wave[0-9]{2}/.test(l) && !l.trim().startsWith('//'));
    assert.deepEqual(hits, [], f);
  }
});
