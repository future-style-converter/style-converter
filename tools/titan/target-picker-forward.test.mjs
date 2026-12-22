// target-picker-forward.test.mjs — the forward check (results/target-picker/DESIGN-AMENDMENTS.md F9 and I): one test per
// rule and per refusal. Everything is made up: wave 97 does not exist, and the runs are written into a temp folder, so
// the same tests run on every machine.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, PLATFORMS, sha256File } from './gate-common.mjs';
import { makeSynthRun, makeWonFolder, makeRecord } from './target-picker-testkit.mjs';
import { USAGE } from './target-picker.mjs';
import { classOf, outcomeOf, judge } from './target-picker-forward-rule.mjs';
import { sealed } from './target-picker-forward-files.mjs';
import { NOTICE, VERDICTS, renderVerdict } from './target-picker-forward-print.mjs';

const TOOL = path.join(TITAN_DIR, 'target-picker.mjs'), FIX = path.join(TITAN_DIR, 'fixtures', 'target-picker', 'forward');
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'picker-forward-'));
// The files of one wave stay together in one folder, so the tests work on copies in the temp folder.
const [RANK, PLAN, CLASS] = ['rank.json', 'plan.json', 'class.json'].map((name) => { fs.copyFileSync(path.join(FIX, name), path.join(tmp, name)); return path.join(tmp, name); });
after(() => fs.rmSync(tmp, { recursive: true, force: true }));
const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !k.startsWith('TITAN_')));
function forward(...args) {
  const r = spawnSync(process.execPath, [TOOL, 'forward', ...args], { encoding: 'utf8', cwd: tmp, env });
  return { code: r.status, out: r.stdout, err: r.stderr };
}
const at = (...parts) => path.join(tmp, ...parts);
const load = (file) => JSON.parse(fs.readFileSync(file, 'utf8'));
const put = (name, value) => { fs.writeFileSync(at(name), typeof value === 'string' ? value : JSON.stringify(value)); return at(name); };
const changed = (file, change) => { const v = load(file); change(v); return v; };
// The same for a file of the tool: sealed again, so that the checks behind the seal are reached.
const resealed = (file, change) => sealed(changed(file, change));
// Exit 2, nothing on stdout, the usage line and one REFUSED line that holds `part`.
function refused(r, part) {
  assert.deepEqual([r.code, r.out], [2, ''], r.err);
  const [usage, line, rest, ...more] = r.err.split('\n');
  assert.deepEqual([usage, rest, more], [USAGE, '', []], r.err);
  assert.ok(line.startsWith('  REFUSED — ') && line.includes(part), `${line}\nwanted: ${part}`);
}

// The closing run for the fixture. now: { '<test> <platform>': score } over "everything still fails as it did";
// a test in `gone` is not in the run at all.
const ROOT = at('all-runs');
const doc = [{ id: 'c', name: 'c', meta: { sourceTag: 'div' }, properties: [{ type: 'Color', data: 'RED' }] }];
function closingRun(name, now = {}, { gone = [], generatedAt = '2001-06-01T00:00:00.000Z', log, called = 'wave97-final' } = {}) {
  const tests = {};
  for (const g of load(RANK).groups) {
    for (const t of g.tests.filter((x) => !gone.includes(x.test))) {
      tests[t.test] = { doc, ...Object.fromEntries(PLATFORMS.map((p) => [p, now[`${t.test} ${p}`] ?? t.cells[p].ssim])) };
    }
  }
  tests['css/sec-a/steady.html'] = { doc, web: now.steady ?? 0.99, ios: 0.99, android: 0.99 };
  return makeSynthRun(path.join(ROOT, name, called), { generatedAt, log, sections: { 'sec-a': { tests } } });
}
const c = (name, platform) => `css/sec-a/${name}.html ${platform}`;
// name: the folder that closingRun made; the run in it is the closing run of wave 97, and RECORD says so.
const RECORD = makeRecord(at('record.json'), 'wave97-final');
const close = (file, name, ...more) => forward('close', file, 'wave97-final', '--record', RECORD, '--runs-root', path.join(ROOT, name), ...more);

// A plan folder with the given wins per lane; returns its won file.
let folders = 0;
const wonFile = (wave, picker, other, none = 0) => makeWonFolder(at(`won-${++folders}`), wave, picker, other, { none });

test('F1 class: the fixture gives the committed file, byte for byte, and every lane its class', () => {
  const r = forward('class', RANK, PLAN, '--json', at('f1.json'));
  assert.deepEqual([r.code, r.err], [0, '']);
  assert.equal(fs.readFileSync(at('f1.json'), 'utf8'), fs.readFileSync(path.join(FIX, 'class.json'), 'utf8'));
  const got = load(at('f1.json'));
  assert.deepEqual(got.lanes.map((l) => [l.lane, l.targets.length, l.inFirstGroups, l.class]),
    [['L1-first', 5, 4, 'picker'], ['L2-half', 2, 1, 'other'], ['L3-late', 3, 0, 'other'], ['L4-pictures', 0, 0, 'none'], ['L5-odd-rows', 1, 1, 'picker']]);
  assert.equal(got.ranking.sha256, sha256File(RANK));
  assert.equal(got.ranking.run, 'synth-open');
  assert.ok(r.out.includes(`\n${NOTICE}\n`) && !NOTICE.includes('\n'));
  for (const l of got.lanes) assert.equal(r.out.split('\n').filter((x) => x.startsWith(l.lane)).length, 1, l.lane);
});

test('F2 class: more than half, not half; rank 20 is in, rank 21 is out', () => {
  const ranks = (...list) => classOf(list.map((rank) => ({ rank })));
  assert.equal(ranks(), 'none');
  assert.deepEqual([ranks(20), ranks(21)], ['picker', 'other']);
  assert.deepEqual([ranks(1, 21), ranks(1, 2, 21), ranks(1, 21, 22), ranks(1, 2, 21, 22)], ['other', 'picker', 'other', 'other']);
  // A tied rank "20=" is the number 20: the lane whose one target is in a tied group 20 is a picker lane.
  assert.equal(load(RANK).groups.find((g) => g.tests[0].test === 'css/sec-a/twenty-b.html').tied, true);
  assert.deepEqual(load(CLASS).lanes[4].targets, [{ cell: c('twenty-b', 'android'), rank: 20 }]);
});

test('F3 class: a cell that does not fail in the ranking is no target, and is named', () => {
  const { out } = forward('class', RANK, PLAN, '--json', at('f3.json'));
  const got = load(at('f3.json'));
  assert.deepEqual(got.leftOut, { noGroup: [{ lane: 'L5-odd-rows', cell: c('unknown', 'web') }], notFailing: [{ lane: 'L5-odd-rows', cell: c('twenty-b', 'web') }] });
  assert.ok(out.includes('the test is in no group of the ranking (it passed, was not scored, or the name is wrong): 1\n    L5-odd-rows: css/sec-a/unknown.html web\n'), out);
  assert.ok(out.includes('lanes without a target cell: L4-pictures\n') && out.includes('not about a scored cell: 1\n') && out.includes('predict no pass: 1\n'), out);
  // The ranking decides what fails, not the plan's own "from".
  const plan = put('f3-from.json', { wave: 97, lanes: { L1: { predictions: [{ cell: 'sec-a/last.html web', from: 'P 0.96', to: 'P 0.99' }] } } });
  const r = forward('class', RANK, plan, '--json', at('f3-from-out.json'));
  assert.deepEqual(load(at('f3-from-out.json')).lanes[0].targets, [{ cell: c('last', 'web'), rank: 24 }]);
  assert.ok(r.out.includes('although the plan says they pass now; the ranking decides: 1\n  L1: css/sec-a/last.html web\n'), r.out);
});

test('F4 class: only texts that say P or f, and only one of them, are read', () => {
  for (const [text, want] of [['P 0.97', 'P'], ['P ≈1 (replay 1)', 'P'], ['P, the same', 'P'], ['P', 'P'], ['f 0.93', 'f'], ['f, undirected', 'f'], ['f ≈0.96, stays f', 'f'],
    ['up', null], ['~0.95-0.96 (f->P possible)', null], ['f->P possible', null], ['f → P', null], ['P or f', null], ['f 0.93 -> P 0.97', null], ['f 0.93, P expected', null], ['P unlikely', null], ['P 0.5 or f', null], ['P 0.97 (f->P possible)', null], ['P ≈0.97 (f 0.93 before)', 'P'], ['P ≈0.96 with P alone (replay)', 'P'], ['P 0.96 faithful', 'P'], ['P/f', null], ['+0.0002, stays f', null], ['Pass', null], ['p 0.97', null], ['', null], ['-', null], [undefined, null], [1, null]]) {
    assert.equal(outcomeOf(text), want, String(text));
  }
  const odd = (change) => forward('class', RANK, put('f4.json', changed(PLAN, (p) => change(p.lanes['L2-half'].predictions))), '--json', at('f4-out.json'));
  refused(odd((rows) => { rows[0].to = 'up'; rows[1].from = '~0.9'; }), 'cannot read 2 prediction rows, and none is guessed: L2-half row 1 "sec-a/two-a.html ios": to "up" is not one of "P ..." and "f ..."; L2-half row 2 "sec-a/late-a.html web": from "~0.9"');
  for (const cell of ['sec-a/two-a.html', 'sec-a/two-a.html ios / android', 'sec-a/two-a.html ipad', 'two-a.html ios', 'sec-a/two-a ios', undefined]) {
    refused(odd((rows) => { rows[0].cell = cell; }), 'is not "<test>.html <platform>"');
  }
  refused(odd((rows) => { rows[1] = { ...rows[0], to: 'f 0.9' }; }), 'stands twice in this lane');
  refused(odd((rows) => { rows[0].from = '-'; rows[0].to = '-'; }), 'from "-" is not');   // "-" without the plan's own mark
  refused(odd((rows) => { rows[0] = null; }), 'row 1 "undefined"');
  assert.ok(!fs.existsSync(at('f4-out.json')));
});

test('F5 class: a ranking or a plan that cannot carry the rule is refused', () => {
  const rank = (change, part) => refused(forward('class', put('f5.json', changed(RANK, change)), PLAN, '--json', at('f5-out.json')), part);
  rank((r) => { r.schema = 'target-picker/2'; }, 'not a target-picker/1 ranking');
  rank((r) => { r.partial = true; }, 'a PARTIAL ranking');
  rank((r) => { delete r.partial; }, 'a PARTIAL ranking');
  rank((r) => { r.groups.pop(); }, 'its groups hold 14 failing cells, its own count is 15');
  rank((r) => { r.groups = []; r.read.failing = 0; }, 'no failing cell');
  rank((r) => { r.groups[0].rank = '1='; }, 'a group without a rank');
  rank((r) => { r.groups[1].tests.push(r.groups[0].tests[0]); }, 'css/sec-a/one-a.html is in two groups');
  rank((r) => { delete r.groups[0].tests[0].cells.web.pass; }, 'the cells of css/sec-a/one-a.html cannot be read');
  const plan = (value, part) => refused(forward('class', RANK, put('f5p.json', value), '--json', at('f5-out.json')), part);
  plan({ wave: 97, lanes: {} }, 'no lanes in this plan');
  plan({ wave: 97 }, 'no lanes in this plan');
  plan({ lanes: { L1: { predictions: [] } } }, 'no wave number');
  plan({ wave: 97, lanes: { L1: {} } }, 'lane L1 has no list of predictions');
  plan('{', 'not a JSON file');
  refused(forward('class', RANK, at('nowhere.json'), '--json', at('f5-out.json')), 'cannot read (ENOENT)');
  assert.ok(!fs.existsSync(at('f5-out.json')));
});

test('F6 the output is written once: other content needs --replace, an input is never written over', () => {
  const mine = put('f6-mine.md', 'mine');
  refused(forward('class', RANK, PLAN, '--json', mine), 'is never replaced');
  refused(forward('class', RANK, PLAN, '--json', mine, '--replace'), 'is never replaced');
  assert.equal(fs.readFileSync(mine, 'utf8'), 'mine');
  const file = put('f6.json', resealed(CLASS, (k) => { k.lanes[1].targets = []; k.lanes[1].class = 'none'; })), args = ['class', RANK, PLAN, '--json', file];
  refused(forward(...args), 'exists with other content');
  const again = forward(...args, '--replace');
  assert.ok(again.code === 0 && again.out.includes('Lanes that differ: 1\n  L2-half: none, 0 target cells -> other, 2 target cells; css/sec-a/two-a.html ios (no target -> rank 2); '), again.out);
  assert.equal(fs.readFileSync(file, 'utf8'), fs.readFileSync(CLASS, 'utf8'));
  assert.equal(forward(...args).code, 0, 'the same content again is no conflict');
  const plan = put('f6-plan.json', load(PLAN)), before = fs.readFileSync(plan, 'utf8');
  refused(forward('class', RANK, plan, '--json', plan, '--replace'), 'is an input of this command');
  assert.equal(fs.readFileSync(plan, 'utf8'), before);
  refused(forward('class', RANK, PLAN), 'forward class needs --json');
  closingRun('f6-run');
  // --replace is for a mistake in this very file: not for the ranking, a file of another kind, or another wave's.
  for (const other of [RANK, RECORD, file, put('f6-98.json', resealed(CLASS, (k) => { k.wave = 98; }))]) {
    const was = fs.readFileSync(other, 'utf8');
    refused(close(CLASS, 'f6-run', '--json', other, '--replace'), other === RANK || other === RECORD ? 'is an input of this command' : 'is never replaced');
    assert.equal(fs.readFileSync(other, 'utf8'), was);
  }
  refused(forward('class', RANK, PLAN, '--json', at('f6-98.json'), '--replace'), 'is never replaced');
  refused(close(CLASS, 'f6-run', '--json', path.join(ROOT, 'f6-run', 'wave97-final', 'won.json')), 'inside the run');
});

test('F7 close: a lane wins its target cells that pass, and nothing else', () => {
  // L1 wins 2 of 5; one of L3's tests is gone; two-a android is a gain nobody aimed at; steady web is lost.
  closingRun('f7-run', { [c('one-a', 'web')]: 0.97, [c('late-b', 'ios')]: 0.96, [c('two-a', 'android')]: 0.98, [c('late-a', 'web')]: 0.951, steady: 0.5 }, { gone: ['css/sec-a/last.html'] });
  const r = close(CLASS, 'f7-run', '--json', at('f7.json'));
  assert.deepEqual([r.code, r.err], [0, '']);
  const got = load(at('f7.json'));
  assert.deepEqual(got.lanes.map((l) => [l.lane, l.class, l.won]), [['L1-first', 'picker', 2], ['L2-half', 'other', 1], ['L3-late', 'other', 0], ['L4-pictures', 'none', 0], ['L5-odd-rows', 'picker', 0]]);
  assert.deepEqual(got.lanes[2].targets.map((t) => t.now), ['fail', 'fail', 'not scored']);
  assert.deepEqual(got.information, { gainedOutside: [c('two-a', 'android')], failingNew: [c('steady', 'web')], sharedTargets: [] });
  assert.equal(got.classFile.sha256, sha256File(CLASS));
  assert.ok(r.out.includes(`\n${NOTICE}\n`), r.out);
  assert.ok(r.out.includes('picker lanes: 2, won 2 cells. other lanes: 2, won 1 cell. Lanes of class none are left out.'), r.out);
  assert.ok(r.out.includes(`not won: 1\n  L3-late: ${c('last', 'web')}\n`) && r.out.includes('none of this enters the verdict'), r.out);
});

test('F8 close: a reverted lane stays in the count and wins what passes', () => {
  closingRun('f8-run', { [c('two-a', 'ios')]: 0.99 });         // nothing of L1 and L3 landed
  const r = close(CLASS, 'f8-run', '--json', at('f8.json'));
  assert.equal(r.code, 0, r.err);
  assert.deepEqual(load(at('f8.json')).lanes.map((l) => l.won), [0, 1, 0, 0, 0]);
  const v = forward('verdict', at('f8.json'));
  assert.ok(v.out.includes('picker lanes: 2 ') && v.out.includes('other lanes: 2 '), 'lanes with 0 wins are still lanes');
});

test("F9 close: only a run named as the wave's closing run, newer than the ranking's, and whole", () => {
  const newer = 'is not newer than the run of the ranking';
  for (const called of ['synth-open', 'wave97-open', 'wave96-final', 'wave970-final']) {   // even if a snapshot names them
    closingRun('f9-names', {}, { called });
    refused(forward('close', CLASS, called, '--record', makeRecord(at('f9-record.json'), called), '--runs-root', path.join(ROOT, 'f9-names')), `${called} cannot be the closing run of wave 97`);
  }
  closingRun('f9-copy', {}, { generatedAt: load(RANK).generatedAt });
  refused(close(CLASS, 'f9-copy'), newer);                     // a copy: its manifest is of the same moment
  closingRun('f9-old', {}, { generatedAt: '2000-01-01T00:00:00.000Z' });
  refused(close(CLASS, 'f9-old', '--json', at('f9.json')), newer);
  closingRun('f9-undated', {}, { generatedAt: null });
  refused(close(CLASS, 'f9-undated'), 'no date');
  closingRun('f9-half', {}, { log: '[gate-driver] run-id=x sections=2\n' });
  refused(close(CLASS, 'f9-half', '--json', at('f9.json')), '1 of 2 planned section folders exist');
  refused(close(CLASS, 'f9-nowhere'), 'no run dir with sections/');
  // The ranking's own run under its own name, though its manifest was written again later.
  const own = put('f9-rank.json', changed(RANK, (r) => { r.run = 'wave97-final'; }));
  assert.equal(forward('class', own, PLAN, '--json', at('f9-class.json')).code, 0);
  closingRun('f9-own');
  refused(close(at('f9-class.json'), 'f9-own'), 'nothing was changed between them');
  assert.ok(!fs.existsSync(at('f9.json')));
});

test('F10 a class or a count changed by hand is refused', () => {
  closingRun('f10-run');
  const bad = (change, part) => refused(close(put('f10.json', resealed(CLASS, change)), 'f10-run'), part);
  bad((k) => { k.lanes[1].class = 'picker'; }, 'lane L2-half: class "picker" does not follow');
  bad((k) => { k.lanes[0].targets[0].rank = 0; }, 'lane L1-first: its target cells cannot be read');
  bad((k) => { k.lanes[1].lane = 'L1-first'; }, 'a lane stands twice');
  bad((k) => { k.schema = 'x'; }, 'not a target-picker-forward-class/1 file');
  bad((k) => { delete k.failingThen; }, 'its list of failing cells');
  refused(forward('verdict', makeWonFolder(at('f10-won'), 97, [1], [], { change: (w) => { w.lanes[0].won = 9; } })), 'won 9 does not follow');
  refused(forward('verdict', CLASS), 'not a target-picker-forward-won/1 file');
});

test('F11 verdict: 6 picker lanes and 3 other lanes are needed', () => {
  const count = (picker, other) => judge([{ wave: 1, lanes: load(wonFile(1, picker, other)).lanes }, { wave: 2, lanes: [] }]).verdict;
  const nines = (n) => Array(n).fill(9), ones = (n) => Array(n).fill(1);
  assert.deepEqual([count(nines(6), ones(3)), count(nines(5), ones(3)), count(nines(6), ones(2)), count([], [])], ['keep', 'not tested', 'not tested', 'not tested']);
  const r = forward('verdict', wonFile(97, nines(5), ones(4), 2), wonFile(98, [], [], 1));
  assert.equal(r.code, 2);
  assert.ok(r.out.endsWith('\nVerdict: not tested.\n') && r.out.includes('One more wave may be added'), r.out);
  assert.equal(r.err, 'NOT TESTED — 2 waves (2 needed), 5 picker lanes (6 needed) and 4 other lanes (3 needed): too few to judge (exit 2)\n');
});

test('F12 verdict: more than 3.5 per picker lane, and more than the other lanes', () => {
  const count = (picker, other) => judge([{ wave: 1, lanes: load(wonFile(1, picker, other)).lanes }, { wave: 2, lanes: [] }]).verdict;
  assert.equal(count([3, 4, 3, 4, 3, 4], [0, 0, 0]), 'drop', '3.5 exactly is not more than 3.5');
  assert.equal(count([4, 4, 3, 4, 3, 4], [0, 0, 0]), 'keep', '22 cells / 6 lanes');
  assert.equal(count([4, 4, 4, 4, 4, 4], [4, 4, 4]), 'drop', 'equal averages');
  assert.equal(count([4, 4, 4, 4, 4, 4], [4, 4, 5]), 'drop');
  assert.equal(count([4, 4, 4, 4, 4, 4], [4, 4, 3]), 'keep', 'more lanes do not help: the averages count');
  assert.equal(count([4, 4, 4, 4, 4, 4], [3, 3, 3, 3, 3, 3, 3, 3, 3]), 'keep', '27 cells of other lanes against 24, but fewer per lane');
  assert.equal(count([1, 1, 1, 1, 1, 1], [0, 0, 0]), 'drop', 'better than the others is not enough');
});

test('F13 verdict: lanes add up over waves; exit 0 keep, 1 drop; one sentence each', () => {
  const a = wonFile(97, [5, 5, 5], [1, 1]), b = wonFile(98, [5, 5, 5], [1]), low = wonFile(99, [0, 0, 0], [1]);
  const keep = forward('verdict', b, a), drop = forward('verdict', a, low);
  assert.deepEqual([keep.code, keep.err, drop.code, drop.err], [0, '', 1, '']);
  assert.ok(keep.out.startsWith('FORWARD CHECK, step 3: the verdict over waves 97, 98\n'), keep.out);
  assert.ok(keep.out.includes('won per lane: 30 cells / 6 lanes = 5.00\n') && keep.out.includes('won per lane: 3 cells / 3 lanes = 1.00\n'), keep.out);
  for (const [r, name] of [[keep, 'keep'], [drop, 'drop']]) {
    assert.deepEqual(r.out.split('\n').filter((l) => l.startsWith('Verdict:')), [VERDICTS[name]]);
    assert.ok(r.out.includes(`\n${NOTICE}\n`) && r.out.includes('harder to pass, not easier') && !r.out.includes('ONE WAVE ONLY'), r.out);
  }
  const one = forward('verdict', wonFile(96, [5, 5, 5, 5, 5, 5], [1, 1, 1]));
  assert.ok(one.code === 2 && one.out.includes('ONE WAVE ONLY') && one.out.endsWith('\nVerdict: not tested.\n') && !one.out.includes('Too few lanes'), 'lanes enough for a verdict, but one wave is no check');
  assert.ok(one.err.startsWith('NOT TESTED — 1 wave (2 needed), 6 picker lanes'), one.err);
});

test('F14 verdict: the same wave twice, more than three waves, a third wave that is not needed', () => {
  const a = wonFile(97, [5, 5, 5], [1, 1]), b = wonFile(98, [5, 5, 5], [1]), few = wonFile(98, [5], [1]), third = wonFile(99, [5, 5, 5], [1]), last = wonFile(99, [5], []);
  refused(forward('verdict', a, a), 'wave 97 is given twice');
  refused(forward('verdict', a, makeWonFolder(at('as-text'), '97', [5], [1])), 'wave 97 is given twice');
  refused(forward('verdict', a, b, third, wonFile(100, [5], [1])), 'at most 3 waves, got 4');
  refused(forward('verdict', a, third, b), 'waves 97 and 98 already have enough lanes');
  refused(forward('verdict'), 'got none');
  assert.equal(forward('verdict', a, few, third).code, 0, 'a third wave after a shortfall');
  const still = forward('verdict', a, few, last);
  assert.ok(still.code === 2 && still.out.includes('This is final: the order stays unproven.'), still.out);
});

test('F15 steps and flags: unknown ones are refused', () => {
  refused(forward(), 'forward needs a step (class | close | verdict)');
  refused(forward('open'), 'unknown step "open"');
  refused(forward('class', RANK, '--json', at('x.json')), 'takes <rank.json> <expectations.json>, got 1 names');
  refused(forward('close', CLASS), 'takes <class.json> <closing run>, got 1 names');
  refused(forward('close', CLASS, 'x', '--partial'), 'unknown flag "--partial"');
  refused(forward('close', CLASS, 'x', '--replace'), 'none is named');
  refused(forward('verdict', wonFile(97, [1], []), '--json', at('x.json')), 'unknown flag "--json"');
});

test('F16 end to end with the real `rank`; no table forecasts', () => {
  const tests = { 'css/sec-a/box-001.html': { doc, web: 0.9, ios: 0.9, android: 0.9 }, 'css/sec-a/fine.html': { doc, web: 0.99, ios: 0.99, android: 0.99 } };
  makeSynthRun(path.join(ROOT, 'e2e-open'), { sections: { 'sec-a': { tests } } });
  makeSynthRun(path.join(ROOT, 'wave97-final'), { generatedAt: '2001-06-01T00:00:00.000Z', sections: { 'sec-a': { tests: { ...tests, 'css/sec-a/box-001.html': { doc, web: 0.99, ios: 0.99, android: 0.9 } } } } });
  const ranked = spawnSync(process.execPath, [TOOL, 'rank', 'e2e-open', '--no-history', '--json', at('e2e-rank.json'), '--runs-root', ROOT], { encoding: 'utf8', cwd: tmp, env });
  assert.equal(ranked.status, 0, ranked.stderr);
  const plan = put('e2e-plan.json', { wave: '97', lanes: { L1: { predictions: PLATFORMS.map((p) => ({ cell: `sec-a/box-001.html ${p}`, from: 'f 0.9', to: 'P 0.98' })) } } });
  const one = forward('class', at('e2e-rank.json'), plan, '--json', at('e2e-class.json'));
  assert.ok(one.code === 0 && one.out.includes('made with --no-history'), one.out + one.err);
  const two = forward('close', at('e2e-class.json'), 'wave97-final', '--record', RECORD, '--runs-root', ROOT, '--json', at('e2e-won.json'));
  assert.deepEqual(load(at('e2e-won.json')).lanes.map((l) => [l.class, l.won]), [['picker', 2]], two.err);
  const three = forward('verdict', at('e2e-won.json'));
  assert.ok(two.out.includes('made with --no-history') && three.out.includes('made with --no-history'), 'said again at each step');
  const waves = [2, 4].map((n) => load(wonFile(90 + n, [n, 5, 5, 5], [1, 1])));
  for (const out of [one.out, two.out, three.out, renderVerdict(judge(waves), waves)]) {
    for (const word of ['expected', 'probability', 'likely', 'ceiling', '%']) assert.ok(!out.toLowerCase().includes(word), `${word}\n${out}`);
  }
});
