// tools/titan/target-picker-read-more.test.mjs — runs that look whole and are not: tests of target-picker-read.mjs.
//
// Why a third file: reviewers broke saved runs in ways the first version read without a word, and the other two files
// are near the 300-line limit. Each test here is one of those ways. The change that turns each red is in
// results/target-picker/notes/fix-read.md. Every run is made up in a temp folder, so nothing here skips.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { readRun } from './target-picker-read.mjs';
import { makeSynthRun } from './target-picker-testkit.mjs';
import { UsageError } from './gate-common.mjs';

const NEXT = '; repair the run, or pass --partial to rank what is there';
const key = (sec, i) => `css/${sec}/x-00${i}.html`;
const STARTED = '[gate-driver 09:00:00] ';

function scratch(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'target-picker-more-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  return dir;
}
// Four tests with a document, the first failing everywhere. `change` lays other fields over single tests (by number).
const section = (sec, change = {}) => ({ tests: Object.fromEntries([1, 2, 3, 4].map((i) => {
  const score = i === 1 ? 0.9 : 1;
  return [key(sec, i), { web: score, ios: score, android: score, doc: [{ id: 'a', properties: [] }], ...change[i] }];
})) });
function edit(dir, sec, change) {
  const file = path.join(dir, 'sections', sec, 'manifest.json'), m = JSON.parse(fs.readFileSync(file, 'utf8'));
  change(m.wpt);
  fs.writeFileSync(file, JSON.stringify(m));
}
// The one message a call is refused with; any other error class fails here.
function refusal(fn) {
  let caught;
  try { fn(); } catch (e) { caught = e; }
  assert.ok(caught instanceof UsageError, `want a refusal, got ${caught ? caught.stack : 'a result'}`);
  assert.ok(!caught.message.includes('\n'), 'a refusal is one line');
  return caught.message;
}
// Refused with exactly these reasons; read with --partial, and then marked partial.
function onlyWithPartial(dir, reasons, next = NEXT) {
  assert.equal(refusal(() => readRun(dir, { shownAs: 'cur' })), `cur: ${reasons.join('; ')}${next}`);
  const run = readRun(dir, { shownAs: 'cur', partial: true });
  assert.deepEqual([run.partial, run.reasons], [true, reasons]);
  return run;
}

test('a cell without a score is refused, unless it is stamped as excluded', (t) => {
  const root = scratch(t);
  // Every failing cell unreadable, each in another way: before, this run read as "all cells pass".
  const gone = makeSynthRun(path.join(root, 'cur'), { sections: { 'css-a': section('css-a', {
    1: { web: { ssim: undefined, wptPass: undefined, error: 'unreadable picture' }, ios: { ssim: null }, android: undefined } }) } });
  const each = ['web', 'ios', 'android'].map((p) => `css-a (${p} 1 of 4, first ${key('css-a', 1)})`);
  const run = onlyWithPartial(gone, [`cells without a score: ${each.join(', ')}`]);
  assert.deepEqual(run.problems[1], { section: 'css-a', why: `cells without a score: ios 1 of 4, first ${key('css-a', 1)}` });
  assert.equal(run.excludedCells, 0, 'a cell that was lost is not one that was left out on purpose');
  const text = makeSynthRun(path.join(root, 'prev'), { sections: { 'css-a': section('css-a', { 3: { ios: { ssim: '0.5' } } }) } });
  onlyWithPartial(text, [`cells without a score: css-a (ios 1 of 4, first ${key('css-a', 3)})`]);
  // The stamp is the scorer's own: allowed, and counted so that it can be printed.
  const out = { ssim: 0.5, scoreExcluded: true };
  const stamped = makeSynthRun(path.join(root, 'synth-open'), { sections: { 'css-a': section('css-a', { 1: { web: out, ios: out }, 2: { android: { ssim: undefined, scoreExcluded: 'absence-only' } } }) } });
  const whole = readRun(stamped, {});
  assert.deepEqual([whole.partial, whole.excludedCells], [false, 3]);
});

test('a scored cell without a verdict is refused, not read as a failure', (t) => {
  const dir = makeSynthRun(path.join(scratch(t), 'cur'), { sections: { 'css-a': section('css-a', { 2: { web: { ssim: 1, wptPass: undefined } }, 3: { web: { ssim: 1, wptPass: 'yes' } } }) } });
  onlyWithPartial(dir, [`scored cells without a verdict: css-a (web 2 of 4, first ${key('css-a', 2)})`]);
});

test('the driver log names its sections: one missing plus one stray is not a complete run', (t) => {
  const root = scratch(t), next = ': --partial ranks what is there';
  const make = (name, log, folders) => makeSynthRun(path.join(root, name), { log, sections: Object.fromEntries(folders.map((s) => [s, section(s)])) });
  const plan = `${STARTED}run-id=cur sections=2 resume=0\n`, start = (s, n = 1) => `${STARTED}${s}: attempt ${n} starting\n`;
  const both = plan + start('css-a') + start('css-b') + start('css-b', 2);
  assert.equal(readRun(make('ok', both, ['css-a', 'css-b']), {}).partial, false);
  const swapped = make('swapped', both, ['css-a', 'css-stray']);
  assert.equal(refusal(() => readRun(swapped, { shownAs: 'cur' })), `cur: 1 of 2 planned section folders exist${next}; unplanned sections: css-stray`);
  const run = readRun(swapped, { partial: true });
  assert.deepEqual(run.reasons, ['1 of 2 planned section folders exist', 'unplanned sections: css-stray']);
  assert.ok(run.problems.some((p) => p.section === 'css-b' && p.why === 'planned but absent'));
  // A resumed gate names the sections it skips in other words, and other lines name no section.
  const resumed = `${plan}${STARTED}css-a: OK already (resume) — skipping\n${start('css-b')}${STARTED}host: load1=2.06\n${STARTED}WATCHDOG: css-z attempt 1 exceeded\n`;
  assert.equal(readRun(make('resumed', resumed, ['css-a', 'css-b']), {}).partial, false);
  onlyWithPartial(make('resumed-short', resumed, ['css-b']), ['1 of 2 planned section folders exist'], next);
  // Stopped early: the number is larger than the list of names, and still counts.
  onlyWithPartial(make('stopped', plan + start('css-a'), ['css-a']), ['1 of 2 planned section folders exist'], next);
  // The log and --sections find the same thing: it is said once.
  const names = path.join(root, 'names.txt');
  fs.writeFileSync(names, 'css-a\ncss-b\n');
  assert.deepEqual(readRun(swapped, { sectionsFile: names, partial: true }).reasons, run.reasons);
});

test('sections of different runs are refused; the same id under another folder name is fine', (t) => {
  const dir = makeSynthRun(path.join(scratch(t), 'renamed'), { sections: Object.fromEntries(['css-a', 'css-b', 'css-c'].map((s) => [s, section(s)])) });
  const stamp = (sec, id) => edit(dir, sec, (wpt) => { wpt.runId = id; });
  for (const s of ['css-a', 'css-b', 'css-c']) stamp(s, 'this-run');
  assert.equal(readRun(dir, {}).partial, false);
  stamp('css-b', 'older-run');
  const run = onlyWithPartial(dir, ['sections of different runs: 2 of this-run, 1 of older-run (css-b)']);
  assert.deepEqual(run.problems, [{ section: 'css-b', why: 'of run older-run; the largest set is of this-run' }]);
  edit(dir, 'css-b', (wpt) => { delete wpt.runId; });
  onlyWithPartial(dir, ['sections of different runs: 2 of this-run, 1 of no run id (css-b)']);
});

test('a section the gate driver recorded as failed is refused', (t) => {
  const dir = makeSynthRun(path.join(scratch(t), 'cur'), { sections: { 'css-a': section('css-a'), 'css-b': section('css-b') } });
  const status = (sec, text) => fs.writeFileSync(path.join(dir, 'gate-driver', `${sec}.status`), text);
  status('css-a', 'OK attempt=2 web=4/4 android=4/4 ios=4/4 \n');
  assert.equal(readRun(dir, {}).partial, false, 'css-b has no status file: no verdict is not a bad one');
  for (const [text, shown] of [['FAILED rc=1 web=4/4\n', 'FAILED rc=1 web=4/4'], ['TIMEOUT\n', 'TIMEOUT'], ['', 'empty']]) {
    status('css-b', text);
    onlyWithPartial(dir, [`sections the gate driver did not pass: css-b (${shown})`]);
  }
});

test('documents missing for tests that do not fail are counted', (t) => {
  const out = { ssim: 0.5, scoreExcluded: true };
  const dir = makeSynthRun(path.join(scratch(t), 'cur'), { sections: { 'css-a': section('css-a', {
    2: { doc: undefined }, 3: { doc: undefined, web: out, ios: out, android: out } }), 'css-b': section('css-b', { 1: { doc: undefined } }) } });
  const run = readRun(dir, {});
  assert.deepEqual([run.partial, run.withoutDocument, run.otherWithoutDocument], [false, [key('css-b', 1)], 2]);
});

test('a null result or a null manifest is refused by name, also with --partial', (t) => {
  const dir = makeSynthRun(path.join(scratch(t), 'cur'), { sections: { 'css-a': section('css-a'), 'css-b': section('css-b') } });
  const both = (why) => {
    for (const partial of [false, true]) assert.equal(refusal(() => readRun(dir, { shownAs: 'cur', partial })), `cur: cannot read sections/css-b/manifest.json: ${why}`);
  };
  edit(dir, 'css-b', (wpt) => { wpt.results[key('css-b', 3)] = null; });
  both(`the result of ${key('css-b', 3)} is not an object`);
  fs.writeFileSync(path.join(dir, 'sections', 'css-b', 'manifest.json'), 'null');
  both('it holds null');
});
