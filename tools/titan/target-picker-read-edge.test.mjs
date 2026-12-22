// tools/titan/target-picker-read-edge.test.mjs — edge cases of the target picker's reader (target-picker-read.mjs).
//
// Why a second file: an independent check found six wrong versions of the reader that target-picker-read.test.mjs
// still accepted. Each test here pins one of them; a single file would pass the 300-line limit. The changes that
// turn each test red are in results/target-picker/notes/A-read.md. Every run is made up, so nothing here skips.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { readRun, readTried, TRIED_HEADER } from './target-picker-read.mjs';
import { makeSynthRun } from './target-picker-testkit.mjs';
import { UsageError } from './gate-common.mjs';

const HEAD = TRIED_HEADER.join('\t');
const triedRow = (name, date = '2001-02-03') => [name, 'ios', date, 'missed', 'wave 97 lane L1', 'docs/plan.md:4', 'still failed'].join('\t');

function scratch(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'target-picker-edge-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  return dir;
}
// Four tests, the first failing everywhere. `platforms` limits which platforms have cells at all.
const section = (sec, more = {}, platforms = ['web', 'ios', 'android']) => ({
  tests: Object.fromEntries([1, 2, 3, 4].map((i) => [`css/${sec}/x-00${i}.html`,
    { ...Object.fromEntries(platforms.map((p) => [p, i === 1 ? 0.9 : 1])), doc: [{ id: `${sec}-${i}`, properties: [] }] }])), ...more,
});
// The one message a call is refused with; any other error class fails here.
function refusal(fn) {
  let caught;
  try { fn(); } catch (e) { caught = e; }
  assert.ok(caught instanceof UsageError, `want a refusal, got ${caught ? caught.stack : 'a result'}`);
  assert.ok(!caught.message.includes('\n'), 'a refusal is one line');
  return caught.message;
}

// An editor or a script may leave out the last newline. The lost row would be the newest one, and its cell would
// go back to the top of the list.
test('tried file without a final newline: the last row is read and checked like any other', (t) => {
  const file = path.join(scratch(t), 'tried.tsv');
  const save = (...lines) => fs.writeFileSync(file, lines.join('\n'));
  save(HEAD, triedRow('css/css-a/x-001.html'), triedRow('css/css-a/x-002.html', '2001-02-04'));
  const bare = readTried(file);
  assert.deepEqual(bare.rows.map((r) => r.test), ['css/css-a/x-001.html', 'css/css-a/x-002.html']);
  assert.equal(bare.rows[1].reason, 'still failed', 'the last field is whole');
  assert.equal(bare.newest, '2001-02-04');
  fs.appendFileSync(file, '\n');
  assert.deepEqual(readTried(file), bare, 'the newline makes no difference');
  save(HEAD);
  assert.deepEqual(readTried(file), { rows: [], newest: null });
  save(HEAD, triedRow('css/css-a/x-001.html'), triedRow('css/css-a/x-002.html', '2001-02-30'));
  assert.equal(refusal(() => readTried(file)), `--tried ${file}: line 3: date "2001-02-30" is not a YYYY-MM-DD date`);
  save(HEAD, triedRow('css/css-a/x-001.html'), triedRow('css/css-a/x-001.html'));
  assert.equal(refusal(() => readTried(file)), `--tried ${file}: line 3: same test, platform and attempt as line 2`);
});

// x.xhtml and x.html share one stem, so one document (and one capture) stands for both. The first key in manifest
// order keeps it, as loadCells in lanekit.mjs does; the other is reported as having none. The first key is the
// later one in text order and is not ".html", so neither sorting nor guessing the name gives the right answer.
test('two tests with one document stem: the first in the manifest keeps the document', (t) => {
  const fails = { web: 0.9, ios: 0.9, android: 0.9 };
  const dir = makeSynthRun(path.join(scratch(t), 'cur'), { sections: { 'css-a': { tests: {
    'css/css-a/x.xhtml': { ...fails, doc: [{ id: 'shared' }] },
    'css/css-a/x.html': fails,
    'css/css-a/y.html': { ...fails, doc: [{ id: 'own' }] },
  } } } });
  // Two tests write one picture, so the captures are one short: that is why this needs partial.
  const run = readRun(dir, { shownAs: 'cur', partial: true });
  assert.deepEqual(run.reasons, ['short captures: css-a web 2/3, css-a ios 2/3, css-a android 2/3']);
  assert.deepEqual([...run.components].map(([k, c]) => [k, c[0].id]), [['css/css-a/x.xhtml', 'shared'], ['css/css-a/y.html', 'own']]);
  assert.deepEqual(run.withoutDocument, ['css/css-a/x.html']);
  assert.equal(run.tests.size, 3, 'both tests are still ranked');
});

test('--sections: a name written twice is one planned section', (t) => {
  const root = scratch(t), names = path.join(root, 'names.txt');
  const sections = { 'css-a': section('css-a'), 'css-b': section('css-b') };
  const dir = makeSynthRun(path.join(root, 'cur'), { log: null, sections });
  // Not adjacent, and once with a space after it: the names are compared after trimming.
  fs.writeFileSync(names, 'css-a\ncss-b\ncss-a \n');
  const run = readRun(dir, { shownAs: 'cur', sectionsFile: names });
  assert.equal(run.partial, false);
  assert.deepEqual(run.planned, { n: 2, from: '--sections' });
  // With a log of 2 the plans are equal; a count of 3 names would claim the larger plan.
  const logged = makeSynthRun(path.join(root, 'prev'), { log: 'sections=2\n', sections });
  assert.deepEqual(readRun(logged, { sectionsFile: names }).planned, { n: 2, from: 'driver.log' });
  // An absent name written twice is missing once, in the counts and in the list.
  fs.writeFileSync(names, 'css-z\ncss-a\ncss-b\ncss-z\n');
  assert.equal(refusal(() => readRun(dir, { shownAs: 'cur', sectionsFile: names })), 'cur: 2 of 3 planned section folders exist: --partial ranks what is there');
  assert.deepEqual(readRun(dir, { sectionsFile: names, partial: true }).problems,
    [{ section: null, why: '2 of 3 planned section folders exist' }, { section: 'css-z', why: 'planned but absent' }]);
});

// A platform that never ran has no captures anywhere. One reason says so; thirty "android 0/48" would bury the rest.
test('a platform absent from the whole run gives one reason, not one per section as well', (t) => {
  const phones = ['web', 'ios'];
  const dir = makeSynthRun(path.join(scratch(t), 'cur'), { sections: {
    'css-a': section('css-a', { captures: { android: 0 } }, phones),
    'css-b': section('css-b', { captures: { android: 2, ios: 3 } }, phones),       // iOS did run, so its gap is still named
  } });
  const reasons = ['short captures: css-b ios 3/4', 'no scored cells on android'];
  assert.equal(refusal(() => readRun(dir, { shownAs: 'cur' })), `cur: ${reasons.join('; ')}; repair the run, or pass --partial to rank what is there`);
  const run = readRun(dir, { partial: true });
  assert.deepEqual(run.reasons, reasons);
  assert.deepEqual(run.problems, [{ section: 'css-b', why: 'short captures: ios 3/4' }, { section: null, why: 'no scored cells on android' }]);
  // Present in one section is not absent: then the other section's missing captures are its own problem.
  const once = makeSynthRun(path.join(scratch(t), 'prev'), { sections: {
    'css-a': section('css-a'), 'css-b': section('css-b', { captures: { android: 0 } }, phones) } });
  assert.deepEqual(readRun(once, { partial: true }).reasons, ['short captures: css-b android 0/4',
    'cells without a score: css-b (android 4 of 4, first css/css-b/x-001.html)', 'uneven sections: css-b web 4 / ios 4 / android 0']);
});

test('tried file: a test named just ".html" is refused, in any folder', (t) => {
  const file = path.join(scratch(t), 'tried.tsv');
  const save = (name) => fs.writeFileSync(file, `${HEAD}\n${triedRow(name)}\n`);
  for (const bad of ['css/css-a/.html', 'css/css-a/sub/.html']) {
    save(bad);
    assert.equal(refusal(() => readTried(file)), `--tried ${file}: line 2: test "${bad}" is not css/<sec>/<path>.html`);
  }
  // The rule is about an empty name, not about short names, dots or folders.
  for (const good of ['css/css-a/x.html', 'css/css-a/sub/x.tentative.html', 'css/css-a/.x.html']) {
    save(good);
    assert.equal(readTried(file).rows[0].test, good);
  }
});

// The trait weights are shares of ALL documents, so one skipped document quietly changes the groups. The broken one
// belongs to a passing test: no other check can notice it.
test('an unreadable document is refused by name, also with --partial', (t) => {
  const root = scratch(t);
  const broken = (name, text) => {
    const dir = makeSynthRun(path.join(root, name), { sections: { 'css-a': section('css-a'), 'css-b': section('css-b') } });
    assert.equal(readRun(dir, {}).components.size, 8, 'complete before the change');
    fs.writeFileSync(path.join(dir, 'sections', 'css-b', 'per-test-ir', 'wpt__css-b__x-002.json'), text);
    for (const partial of [false, true]) {
      const said = refusal(() => readRun(dir, { shownAs: 'cur', partial }));
      assert.ok(said.startsWith('cur: cannot read: css-b/per-test-ir/wpt__css-b__x-002.json: '), said);
    }
  };
  broken('d1', '{"components": [\n');                       // cut off in the middle of writing
  broken('d2', '');
  broken('d3', 'null');                                     // JSON, but not a document
});
