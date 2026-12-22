// target-picker-forward-guard.test.mjs — the forward check must not look fine while it counts the wrong thing: files
// changed between two steps, probe runs, waves that do not belong. Found by the reviewers (results/target-picker/
// review/forward-*.md). Everything is made up; the rule itself is tested in target-picker-forward.test.mjs.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, PLATFORMS, sha256File } from './gate-common.mjs';
import { makeSynthRun, makeWonFolder, makeRecord } from './target-picker-testkit.mjs';
import { sealed } from './target-picker-forward-files.mjs';
import { classOf } from './target-picker-forward-rule.mjs';

const TOOL = path.join(TITAN_DIR, 'target-picker.mjs'), FIX = path.join(TITAN_DIR, 'fixtures', 'target-picker', 'forward');
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'picker-guard-'));
after(() => fs.rmSync(tmp, { recursive: true, force: true }));
const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !k.startsWith('TITAN_')));
function forward(...args) {
  const r = spawnSync(process.execPath, [TOOL, 'forward', ...args], { encoding: 'utf8', cwd: tmp, env });
  return { code: r.status, out: r.stdout, err: r.stderr };
}
const refused = (r, part) => { assert.deepEqual([r.code, r.out], [2, ''], r.err); assert.ok(r.err.includes('  REFUSED — ') && r.err.includes(part), `${r.err}\nwanted: ${part}`); };
const load = (file) => JSON.parse(fs.readFileSync(file, 'utf8'));
const save = (file, value) => { fs.writeFileSync(file, typeof value === 'string' ? value : JSON.stringify(value)); return file; };
// A plan folder with copies of the fixture's ranking, plan and class file.
function planFolder(name) {
  const dir = path.join(tmp, name);
  fs.mkdirSync(dir);
  for (const f of ['rank.json', 'plan.json', 'class.json']) fs.copyFileSync(path.join(FIX, f), path.join(dir, f));
  return { dir, rank: path.join(dir, 'rank.json'), plan: path.join(dir, 'plan.json'), cls: path.join(dir, 'class.json'), won: path.join(dir, 'won.json') };
}
const doc = [{ id: 'c', name: 'c', meta: { sourceTag: 'div' }, properties: [{ type: 'Color', data: 'RED' }] }];
const cells = (score) => ({ doc, web: score, ios: score, android: score });
// The closing run of wave 97 in which nothing changed. sections: replaces what it holds.
const ROOT = path.join(tmp, 'runs');
function closing(name, sections) {
  const tests = Object.fromEntries(load(path.join(FIX, 'rank.json')).groups.flatMap((g) => g.tests).map((t) => [t.test, { doc, ...Object.fromEntries(PLATFORMS.map((p) => [p, t.cells[p].ssim])) }]));
  makeSynthRun(path.join(ROOT, name, 'wave97-final'), { generatedAt: '2001-06-01T00:00:00.000Z', sections: sections ?? { 'sec-a': { tests } } });
  return path.join(ROOT, name, 'wave97-final');
}
// `forward close` with the snapshot that names the run above.
const RECORD = makeRecord(path.join(tmp, 'record.json'), 'wave97-final');
const close = (file, run, ...more) => forward('close', file, run, '--record', RECORD, ...more);

test('G1 class file: a quiet edit is refused at close, also one that is consistent in itself', () => {
  const f = planFolder('g1'), run = closing('g1');
  assert.equal(close(f.cls, run).code, 0);
  const edit = (change, seal) => { const v = load(path.join(FIX, 'class.json')); change(v); return save(f.cls, seal ? sealed(v) : v); };
  // The reviewer's edit: a lane taken out of the count, every class still following from its target cells.
  const empty = (k) => { k.lanes[2].targets = []; k.lanes[2].class = 'none'; };
  refused(close(edit(empty), run), 'the seal does not match');
  refused(close(edit((k) => { k.ranking.sha256 = '0'.repeat(64); }), run), 'the seal does not match');
  refused(close(edit((k) => { delete k.seal; }), run), 'the seal does not match');
  // Sealed again, it still has to agree with the ranking beside it.
  const rankOne = (k) => { const l = k.lanes[2]; l.targets.forEach((t) => { t.rank = 1; }); l.class = classOf(l.targets); };
  refused(close(edit(rankOne, true), run), 'does not fail at rank 1 in rank.json');
  refused(close(edit((k) => { k.failingThen.pop(); }, true), run), "is not the ranking's");
  refused(close(edit((k) => { k.ranking.sha256 = '0'.repeat(64); }, true), run), 'was made from another rank.json');
  // The seal is of the content: other line breaks are no edit.
  assert.equal(close(edit(() => {}), run).code, 0);
});

test('G2 class file: the ranking it was made from must stand beside it, unchanged', () => {
  const f = planFolder('g2'), run = closing('g2');
  save(f.rank, `${fs.readFileSync(f.rank, 'utf8')}\n`);
  refused(close(f.cls, run), 'was made from another rank.json');
  fs.rmSync(f.rank);
  refused(close(f.cls, run), 'rank.json: cannot read (ENOENT)');
  const g = planFolder('g2b');
  refused(forward('class', g.rank, g.plan, '--json', path.join(tmp, 'elsewhere.json')), 'stay together in its plan folder');
  refused(close(g.cls, run, '--json', path.join(tmp, 'elsewhere.json')), 'stay together in its plan folder');
  assert.ok(!fs.existsSync(path.join(tmp, 'elsewhere.json')));
});

test('G3 won file: a quiet edit is refused, and so is a class file replaced after the count', () => {
  const second = makeWonFolder(path.join(tmp, 'g3-98'), 98, [5, 5, 5], [1, 1]), dir = path.join(tmp, 'g3-97'), won = makeWonFolder(dir, 97, [0, 0, 0], [1, 1]);
  assert.equal(forward('verdict', won, second).code, 1);
  const edited = load(won);
  edited.lanes[0].targets.forEach((t) => { t.now = 'pass'; });
  edited.lanes[0].won = 9;
  refused(forward('verdict', save(won, edited), second), 'the seal does not match');
  // Sealed again: a lane left out, and another class file, still do not agree with the class file beside it.
  makeWonFolder(dir, 97, [0, 0, 0], [1, 1], { change: (w) => { w.lanes.shift(); } });
  refused(forward('verdict', won, second), 'are not those of class.json');
  makeWonFolder(dir, 97, [0, 0, 0], [1, 1], { change: (w) => { w.classFile = { ...w.classFile, sha256: 'junk' }; } });
  refused(forward('verdict', won, second), 'was made from another class.json');
  makeWonFolder(dir, 97, [0, 0, 0], [1, 1]);
  fs.rmSync(path.join(dir, 'class.json'));
  refused(forward('verdict', won, second), 'class.json: cannot read (ENOENT)');
});

test('G4 close: a run without some of the sections is not the closing run', () => {
  const f = planFolder('g4'), rank = load(f.rank);
  rank.groups.at(-1).tests.push({ test: 'css/sec-b/other.html', cells: { web: { ssim: 0.9, pass: false } } });
  rank.read.failing += 1;
  save(f.rank, rank);
  assert.equal(forward('class', f.rank, f.plan, '--json', f.cls, '--replace').code, 0);
  // Complete by its own driver log, as a probe run is: every planned section is there.
  refused(close(f.cls, closing('g4'), '--json', f.won), 'has no scored test in 1 section where cells failed in the ranking (sec-b)');
  assert.ok(!fs.existsSync(f.won));
  const whole = closing('g4-whole', { 'sec-a': { tests: { 'css/sec-a/one-a.html': cells(0.99) } }, 'sec-b': { tests: { 'css/sec-b/other.html': cells(0.9) } } });
  const r = close(f.cls, whole, '--json', f.won);
  assert.ok(r.code === 0 && r.out.includes('Target cells without a score in the closing run, so not won: 8\n'), r.out + r.err);
});

test('G5 class: a plan in which no lane has a target cell writes nothing', () => {
  const f = planFolder('g5'), out = path.join(f.dir, 'out.json');
  const none = (predictions) => refused(forward('class', f.rank, save(f.plan, { wave: 97, lanes: { L1: { predictions } } }), '--json', out), 'no lane has a target cell');
  none([]);
  none([{ cell: 'sec-z/unrelated.html web', from: 'f 0.9', to: 'P 0.97' }]);
  assert.ok(!fs.existsSync(out));
});

test('G6 class: a name written twice, a ranking without a date', () => {
  const f = planFolder('g6'), out = path.join(f.dir, 'out.json'), row = '{"cell":"sec-a/last.html web","from":"f, a \\"quoted\\": text","to":"P 0.97"}';
  const twice = `{"wave":97,"lanes":{"L1":{"predictions":[${row}]},"L1":{"predictions":[]}}}`;
  refused(forward('class', f.rank, save(f.plan, twice), '--json', out), 'a name stands twice in one place');
  assert.equal(forward('class', f.rank, save(f.plan, twice.replace('"L1":{"predictions":[]}', '"L2":{"predictions":[]}')), '--json', out).code, 0, 'the same text with two names is read');
  refused(forward('class', save(f.rank, { ...load(f.rank), generatedAt: null }), f.plan, '--json', out), 'its run has no date');
});

test('G7 verdict: waves that do not belong are refused or named', () => {
  const make = (name, wave, options) => makeWonFolder(path.join(tmp, name), wave, [5, 5, 5], [1, 1], options), a = make('g7-97', 97), b = make('g7-98', 98);
  // The same results under another wave number: the closing run is the same one.
  const copy = make('g7-copy', 98, { change: (w) => { w.closing.generatedAt = load(a).closing.generatedAt; } });
  refused(forward('verdict', a, copy), 'counted on the same closing run');
  refused(forward('verdict', make('g7-55', 55), a), 'wave 55 was over when the rule was written');
  const gap = forward('verdict', a, make('g7-100', 100));
  assert.ok(gap.code === 0 && gap.out.includes('\nNOT GIVEN: waves 98, 99. The check is on the next planned waves in a row; say why they were left out.\n'), gap.out);
  const both = forward('verdict', b, a);
  assert.ok(!both.out.includes('NOT GIVEN'), both.out);
  for (const [wave, file] of [[97, a], [98, b]]) {
    assert.ok(both.out.includes(`  wave ${wave}: ranking of synth-${wave}-open (2001-01-01), closing run wave${wave}-final (2001-06-01, from snapshot.json), target cells without a score 0, class.json sha256 ${sha256File(path.join(path.dirname(file), 'class.json'))}\n`), both.out);
  }
});

test('G8 the digest printed by class is the one that close and verdict print', () => {
  const f = planFolder('g8'), out = path.join(f.dir, 'c.json'), run = closing('g8');
  const one = forward('class', f.rank, f.plan, '--json', out), digest = sha256File(out);
  assert.ok(one.out.endsWith(`\nWritten: ${out}, sha256 ${digest}\n`), one.out);
  assert.ok(forward('class', f.rank, f.plan, '--json', out).out.includes('Already there, unchanged'));
  const two = close(out, run, '--json', f.won), three = forward('verdict', f.won);
  assert.ok(two.out.includes(`Classes from c.json, sha256 ${digest}: compare`) && three.out.includes(`c.json sha256 ${digest}\n`), two.err + three.out + three.err);
  assert.ok(close(out, run).out.endsWith('No file written: --json was not given.\n'));
});

test('G9 close: the closing run is the one the corpus snapshot names, whatever its name ends in', () => {
  const f = planFolder('g9'), run = closing('g9'), named = (name) => path.join(path.dirname(run), name);
  const says = (name) => makeRecord(path.join(f.dir, 'snapshot.json'), name), count = (name, record) => forward('close', f.cls, named(name), '--record', record, '--json', f.won);
  // Whole copies of one good run, so that only the name can be the reason.
  for (const name of ['wave97-ship', 'wave97-open', 'wave97-probe', 'wave96-final', 'wave097-ship']) fs.cpSync(run, named(name), { recursive: true });
  // wave97-final stopped the ship and was thrown away; the wave shipped from wave97-ship.
  refused(count('wave97-final', says('wave97-ship')), `the run folder is wave97-final, but ${path.join(f.dir, 'snapshot.json')} says that the wave shipped from wave97-ship`);
  refused(count('wave97-probe', says('wave97-ship')), 'the run folder is wave97-probe, but');
  refused(count('wave97-ship', says('wave96-final')), 'says that the wave shipped from wave96-final');
  // A snapshot of this kind can be wrong too: the opening run and another wave's run are refused though it names them.
  for (const name of ['wave97-open', 'wave96-final', 'wave097-ship']) refused(count(name, says(name)), `the run folder ${name} cannot be the closing run of wave 97`);
  fs.mkdirSync(named('link'));
  fs.symlinkSync(named('wave97-probe'), named('link/wave97-ship'));
  refused(count('link/wave97-ship', says('wave97-ship')), 'the run folder is wave97-probe, but');
  assert.ok(!fs.existsSync(f.won));
  const record = says('wave97-ship'), r = count('wave97-ship', record);
  assert.ok(r.code === 0 && r.out.includes(`\nClosing run of record: wave97-ship (from ${record})\n`), r.out + r.err);
  const { name, record: kept } = load(f.won).closing;
  assert.deepEqual([name, kept], ['wave97-ship', { file: record, sha256: sha256File(record), artifact: 'tools/titan/runs/wave97-ship (gitignored)' }]);
  const v = forward('verdict', f.won);
  assert.ok(v.out.includes(`closing run wave97-ship (2001-06-01, from ${record})`), v.out + v.err);
});

test('G10 close: --record is needed and must be a corpus snapshot', () => {
  const f = planFolder('g10'), run = closing('g10'), file = path.join(f.dir, 'snapshot.json');
  refused(forward('close', f.cls, run, '--json', f.won), 'needs --record <corpus snapshot json>');
  refused(forward('close', f.cls, run, '--record'), '--record given without a value');
  refused(forward('close', f.cls, run, '--record', file), 'cannot read (ENOENT)');
  const odd = (value, part) => refused(forward('close', f.cls, run, '--record', save(file, value), '--json', f.won), part);
  odd('{', 'not a JSON file');
  for (const value of ['null', {}, { artifact: 97 }, { artifact: '' }, { artifact: ' (gitignored)' }]) odd(value, 'has no "artifact" text that names a run');
  assert.ok(!fs.existsSync(f.won));
  // Other spellings of the same text: with a second remark after it, as corpus-v6-0.json has, and with nothing after it.
  for (const artifact of ['tools/titan/runs/wave97-final (gitignored); webmap: tools/titan/runs/other (gitignored)', 'wave97-final']) {
    assert.equal(forward('close', f.cls, run, '--record', save(file, { artifact })).code, 0, artifact);
  }
});

test('G11 verdict: a won file without a run of record, or with another one, is refused', () => {
  const bad = (change) => refused(forward('verdict', makeWonFolder(path.join(tmp, 'g11'), 97, [1], [1], { change: (w) => change(w.closing) })), 'does not name a closing run of wave 97');
  bad((c) => { delete c.record; });
  bad((c) => { delete c.name; });
  bad((c) => { c.name = 'wave97-ship'; });
  bad((c) => { c.name = 'wave96-final'; c.record.artifact = 'tools/titan/runs/wave96-final (gitignored)'; });
});

test('G12 --replace names every lane that differs, also when the numbers are the same', () => {
  const f = planFolder('g12'), plan = load(f.plan), rows = plan.lanes['L2-half'].predictions, was = load(f.cls).lanes;
  // The same number of target cells and the same class, but another cell.
  rows[0].cell = 'sec-a/two-a.html android';
  const again = forward('class', f.rank, save(f.plan, plan), '--json', f.cls, '--replace');
  assert.deepEqual(load(f.cls).lanes.map((l) => [l.class, l.targets.length]), was.map((l) => [l.class, l.targets.length]));
  assert.ok(again.out.includes('Lanes that differ: 1\n  L2-half: other, 2 target cells -> other, 2 target cells; css/sec-a/two-a.html ios (rank 2 -> no target); css/sec-a/two-a.html android (no target -> rank 2)\n'), again.out + again.err);
  // The same number of wins in the same lane, but another cell won.
  const run = (name, won) => closing(name, { 'sec-a': { tests: { ...Object.fromEntries(['one-a', 'late-a'].map((t) => [`css/sec-a/${t}.html`, cells(0.9)])), [`css/sec-a/${won}.html`]: { ...cells(0.9), web: 0.99 } } } });
  assert.equal(close(f.cls, run('g12-a', 'one-a'), '--json', f.won).code, 0);
  const l1 = load(f.won).lanes[0], other = l1.targets.find((t) => t.cell.endsWith(' web') && t.now !== 'pass').cell;
  const r = close(f.cls, run('g12-b', other.split('/').at(-1).split('.')[0]), '--json', f.won, '--replace');
  assert.equal(load(f.won).lanes[0].won, l1.won);
  assert.ok(r.out.includes('\n  L1-first: ') && r.out.includes('css/sec-a/one-a.html web (rank 1, pass -> rank 1, fail)') && r.out.includes(`${other} (rank `), r.out + r.err);
});
