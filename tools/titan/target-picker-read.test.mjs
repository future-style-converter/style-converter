// tools/titan/target-picker-read.test.mjs — tests of the target picker's reader (target-picker-read.mjs).
//
// Every run here is made up in a temp folder by makeSynthRun, so the file runs the same with and without saved
// device runs. The change that turns each test red is in results/target-picker/notes/A-read.md.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { readRun, readTried, TRIED_HEADER } from './target-picker-read.mjs';
import { plannedFromLog } from './target-picker-sections.mjs';
import { makeSynthRun } from './target-picker-testkit.mjs';
import { UsageError } from './gate-common.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const DOC = [{ id: 'a', properties: [] }];

function scratch(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'target-picker-read-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  return dir;
}
// A section of `n` tests, all with a document, the first failing everywhere.
const section = (sec, n = 4, more = {}) => ({
  tests: Object.fromEntries(Array.from({ length: n }, (_, i) => [`css/${sec}/x-00${i + 1}.html`,
    { web: i ? 1 : 0.9, ios: i ? 1 : 0.9, android: i ? 1 : 0.9, doc: DOC }])), ...more,
});
const two = (a = {}, b = {}) => ({ 'css-a': section('css-a', 4, a), 'css-b': section('css-b', 4, b) });
// The one message a call is refused with; a wrong error class fails here.
function refusal(fn) {
  let caught;
  try { fn(); } catch (e) { caught = e; }
  assert.ok(caught instanceof UsageError, `want a refusal, got ${caught ? caught.stack : 'a result'}`);
  assert.ok(!caught.message.includes('\n'), 'a refusal is one line');
  return caught.message;
}
// Refused with exactly this text, and told what to do next; allowed by partial, with exactly these reasons.
const NEXT = '; repair the run, or pass --partial to rank what is there';
function onlyWithPartial(dir, message, reasons, opts = {}) {
  assert.equal(refusal(() => readRun(dir, { shownAs: 'cur', ...opts })), `cur: ${message}${message.includes('--partial') ? '' : NEXT}`);
  const run = readRun(dir, { shownAs: 'cur', partial: true, ...opts });
  assert.equal(run.partial, true);
  assert.deepEqual(run.reasons, reasons ?? [message]);
  return run;
}

test('planned sections: the largest sections= line wins', (t) => {
  const log = '[x] run-id=cur sections=2 max-tests=48\n[x] run-id=cur sections=3 resume=0\n[x] run-id=cur sections=1 resume=1\n';
  assert.equal(plannedFromLog(log), 3);
  assert.equal(plannedFromLog('[x] max-sections=9 no plan here\n'), null);
  const dir = makeSynthRun(path.join(scratch(t), 'cur'), { log, sections: { ...two(), 'css-c': section('css-c') } });
  const run = readRun(dir, { shownAs: 'cur' });
  assert.deepEqual(run.planned, { n: 3, from: 'driver.log' });
  assert.equal(run.sectionsRead, 3);
});

test('a planned section that was never created is refused', (t) => {
  const root = scratch(t), names = path.join(root, 'names.txt');
  const dir = makeSynthRun(path.join(root, 'cur'), { log: 'sections=5\n', sections: two() });
  const run = onlyWithPartial(dir, '2 of 5 planned section folders exist: --partial ranks what is there', ['2 of 5 planned section folders exist']);
  assert.deepEqual(run.planned, { n: 5, from: 'driver.log' });
  assert.deepEqual(run.problems, [{ section: null, why: '2 of 5 planned section folders exist' }]);
  // By name: the count alone would be satisfied here (two folders, two names).
  const named = makeSynthRun(path.join(root, 'prev'), { log: null, sections: two() });
  fs.writeFileSync(names, 'css-a\ncss-z\n\n');
  const byName = onlyWithPartial(named, '1 of 2 planned section folders exist: --partial ranks what is there; unplanned sections: css-b',
    ['1 of 2 planned section folders exist', 'unplanned sections: css-b'], { sectionsFile: names });
  assert.ok(byName.problems.some((p) => p.section === 'css-z' && p.why === 'planned but absent'));
  // Both sources must hold: two names that are present do not excuse a log that planned five.
  fs.writeFileSync(names, 'css-a\ncss-b\n');
  assert.match(refusal(() => readRun(dir, { sectionsFile: names })), /2 of 5 planned section folders exist/);
  // The printed plan is the larger of the two, so "2 of 2" cannot stand over a log that planned five.
  const plan = (log) => readRun(makeSynthRun(path.join(root, `plan${log}`), { log: `sections=${log}\n`, sections: two() }),
    { sectionsFile: names, partial: true }).planned;
  assert.deepEqual([5, 2, 1].map(plan), [{ n: 5, from: 'driver.log' }, { n: 2, from: 'driver.log' }, { n: 2, from: '--sections' }]);
  // More folders than planned is a problem too (amendment F5c).
  const extra = makeSynthRun(path.join(root, 'more'), { log: 'sections=1\n', sections: two() });
  onlyWithPartial(extra, 'unplanned sections: 2 folders for 1 planned');
});

test('no driver log: refused without --sections or --partial', (t) => {
  const root = scratch(t), names = path.join(root, 'names.txt');
  const dir = makeSynthRun(path.join(root, 'cur'), { log: null, sections: two() });
  const unknown = 'no gate-driver/driver.log, so the planned sections are unknown';
  const run = onlyWithPartial(dir, `${unknown}: pass --sections <file> or --partial`, [unknown]);
  assert.deepEqual(run.planned, { n: null, from: null });
  fs.writeFileSync(names, 'css-a\r\n css-b \n');
  const named = readRun(dir, { sectionsFile: names });
  assert.equal(named.partial, false);
  assert.deepEqual(named.planned, { n: 2, from: '--sections' });
  // A log that names no number leaves the plan just as unknown.
  const silent = makeSynthRun(path.join(root, 'prev'), { log: 'started\n', sections: two() });
  assert.match(refusal(() => readRun(silent, {})), /no sections= line in gate-driver\/driver\.log, so the planned sections are unknown/);
  fs.writeFileSync(names, '\n \n');
  for (const file of [names, path.join(root, 'absent.txt')]) {
    assert.equal(refusal(() => readRun(dir, { sectionsFile: file, partial: true })), `--sections ${file}: no section names`);
  }
});

test('no manifest, no results, listed tests without cells, short captures: each named', (t) => {
  const root = scratch(t);
  const run = (name, b) => makeSynthRun(path.join(root, name), { sections: two({}, b) });
  onlyWithPartial(run('m1', { manifest: false }), 'incomplete sections: css-b (no manifest)');
  onlyWithPartial(run('m2', { manifest: {} }), 'incomplete sections: css-b (no wpt.results)');
  onlyWithPartial(run('m3', { manifest: { wpt: { results: {} } } }), 'incomplete sections: css-b (no scored cells)');
  const short = onlyWithPartial(run('m4', { captures: { ios: 3 } }), 'short captures: css-b ios 3/4');
  assert.deepEqual(short.problems, [{ section: 'css-b', why: 'short captures: ios 3/4' }]);
  // One result without diffs is a problem to list; none with diffs in the whole run is another layout.
  const b = section('css-b');
  b.tests['css/css-b/x-002.html'].browserRef = { available: false };
  const text = 'results without browserRef.diffs: css-b (1 of 4, first css/css-b/x-002.html)';
  onlyWithPartial(makeSynthRun(path.join(root, 'm5'), { sections: { 'css-a': section('css-a'), 'css-b': b } }), text);
  // Several problems share one line, so the reader sees all of them at once.
  const both = makeSynthRun(path.join(root, 'm6'), { log: 'sections=3\n', sections: two({ captures: { web: 1 } }, { manifest: false }) });
  assert.equal(refusal(() => readRun(both, { shownAs: 'cur' })),
    'cur: 2 of 3 planned section folders exist: --partial ranks what is there; incomplete sections: css-b (no manifest); short captures: css-a web 1/4');
  // A manifest that is not JSON is named, and --partial cannot read it either.
  const broken = run('m7', {});
  fs.writeFileSync(path.join(broken, 'sections', 'css-b', 'manifest.json'), '{"wpt": ');
  assert.match(refusal(() => readRun(broken, { shownAs: 'cur', partial: true })), /^cur: cannot read sections\/css-b\/manifest\.json: /);
});

// The captures and platforms stay complete and even in the first three cases, so no other check can see the loss.
test('results that are not the tests listed for the section are refused', (t) => {
  const root = scratch(t), key = (i) => `css/css-b/x-00${i}.html`;
  const run = (name, change) => {
    const dir = makeSynthRun(path.join(root, name), { sections: two() }), at = path.join(dir, 'sections', 'css-b');
    const file = path.join(at, 'manifest.json'), m = JSON.parse(fs.readFileSync(file, 'utf8'));
    change(m.wpt.results, at);
    fs.writeFileSync(file, JSON.stringify(m));
    return dir;
  };
  const cut = onlyWithPartial(run('t1', (r) => { for (const i of [2, 3, 4]) delete r[key(i)]; }),
    `results do not match tests.list: css-b (3 of 4 listed tests have no result, first ${key(2)})`);
  assert.deepEqual(cut.problems, [{ section: 'css-b', why: `results do not match tests.list: 3 of 4 listed tests have no result, first ${key(2)}` }]);
  assert.equal(cut.components.size, 8, 'a document counts even when its result is gone');
  // Only the failing test lost: without the check the run just looks better than it is.
  onlyWithPartial(run('t2', (r) => { delete r[key(1)]; }), `results do not match tests.list: css-b (1 of 4 listed tests have no result, first ${key(1)})`);
  // Equal counts, another test: a count alone would accept this one.
  onlyWithPartial(run('t3', (r) => { r['css/css-b/old.html'] = r[key(4)]; delete r[key(4)]; }),
    `results do not match tests.list: css-b (1 of 4 listed tests have no result, first ${key(4)} and 1 of 4 results are not listed, first css/css-b/old.html)`);
  // No list and no captures: "0 of 0 captures" would read as complete.
  onlyWithPartial(run('t4', (_, at) => { for (const f of fs.readdirSync(at)) if (!['manifest.json', 'per-test-ir'].includes(f)) fs.rmSync(path.join(at, f), { recursive: true }); }),
    `results do not match tests.list: css-b (4 of 4 results are not listed, first ${key(1)})`);
});

test('a missing or uneven platform is refused', (t) => {
  const root = scratch(t);
  // `n` of the tests keep their Android cell. The others are stamped as left out on purpose, and the captures stay
  // complete, so no other check sees the difference.
  const withAndroid = (sec, n, of = 4) => {
    const s = section(sec, of);
    Object.values(s.tests).slice(n).forEach((x) => { x.android = { ssim: 0.5, scoreExcluded: true }; });
    return s;
  };
  const run = (name, a, b) => makeSynthRun(path.join(root, name), { sections: { 'css-a': withAndroid('css-a', a), 'css-b': withAndroid('css-b', b) } });
  onlyWithPartial(run('p1', 0, 0), 'no scored cells on android');
  onlyWithPartial(run('p2', 4, 1), 'uneven sections: css-b web 4 / ios 4 / android 1');
  onlyWithPartial(run('p3', 4, 0), 'uneven sections: css-b web 4 / ios 4 / android 0');
  assert.equal(readRun(run('p4', 4, 2), {}).partial, false, 'exactly half is allowed');
  // Just under half, so a looser limit (a third, say) is caught as well.
  onlyWithPartial(makeSynthRun(path.join(root, 'p5'), { sections: { 'css-a': withAndroid('css-a', 4, 9) } }), 'uneven sections: css-a web 9 / ios 9 / android 4');
});

test('zero scored cells is refused even with --partial', (t) => {
  const root = scratch(t);
  const nothing = (name, sections) => {
    const dir = makeSynthRun(path.join(root, name), { log: 'sections=2\n', sections });
    for (const partial of [false, true]) {
      assert.equal(refusal(() => readRun(dir, { shownAs: 'cur', partial })),
        `cur: 0 scored cells in ${Object.keys(sections).length} sections: nothing was read, so nothing can be ranked`);
    }
  };
  nothing('z1', two({ manifest: false }, { manifest: {} }));
  nothing('z2', {});
  const out = { ssim: 0.5, scoreExcluded: true };
  nothing('z3', { 'css-a': { tests: { 'css/css-a/x-001.html': { web: out, ios: out, android: out, doc: DOC } } } });
  // The other refusals --partial does not lift: another layout (two forms), and one test in two folders.
  const always = (name, sections, want) => {
    const dir = makeSynthRun(path.join(root, name), { sections });
    for (const partial of [false, true]) assert.equal(refusal(() => readRun(dir, { shownAs: 'cur', partial })), `cur: ${want}`);
  };
  always('l1', { 'css-a': { tests: { 'css/css-a/x-001.html': { browserRef: { available: false } } } } }, 'another layout: no result has browserRef.diffs');
  always('l2', { 'css-a': { tests: { 'css/css-a/x-001.html': { web: 0.5, ios: 0.5, android: 0.5 }, 'css/css-a/x-002.html': { web: 1, ios: 1, android: 1, doc: DOC } } } },
    'another layout: no failing test has a document in per-test-ir');
  always('l3', { 'css-a': section('css-a'), 'css-b': section('css-a') }, 'test css/css-a/x-001.html is in two section folders (css-a, css-b)');
});

test('absent veto and blank fields are null and counted', (t) => {
  const bare = { presenceFailed: undefined, colorFailed: undefined, coverageRatioFailed: undefined, blankCaptureVsInkedRef: undefined };
  const dir = makeSynthRun(path.join(scratch(t), 'cur'), { sections: { 'css-a': { tests: {
    'css/css-a/x-001.html': {
      web: { ssim: 0.9, ...bare },
      ios: { ssim: 0.97, colorFailed: true, coverageRatioFailed: undefined },    // one absent flag: list unknown
      android: { ssim: 0.97, presenceFailed: true, coverageRatioFailed: true, blankCaptureVsInkedRef: true },
      doc: DOC },
    'css/css-a/x-002.html': {
      web: { ssim: 1, ...bare },                                                  // passes: null, but not counted
      ios: { ssim: 0.97, wptPass: false },                                        // fails by a rule not known here
      android: { ssim: 0.9, blankCaptureVsInkedRef: true }, doc: DOC },           // blank without a veto
  } } } });
  const run = readRun(dir, {});
  const [one, other] = [...run.tests.values()].map((x) => x.cells);
  assert.deepEqual(one.web, { ssim: 0.9, pass: false, vetoes: null, blank: null });
  assert.deepEqual(one.ios, { ssim: 0.97, pass: false, vetoes: null, blank: false });
  assert.deepEqual(one.android, { ssim: 0.97, pass: false, vetoes: ['presenceFailed', 'coverageRatioFailed'], blank: true });
  assert.deepEqual(other.web, { ssim: 1, pass: true, vetoes: null, blank: null });
  // Failing with a passing score and a readable, empty veto list: what amendment F4 calls "unknown".
  assert.deepEqual(other.ios, { ssim: 0.97, pass: false, vetoes: [], blank: false });
  assert.deepEqual(other.android, { ssim: 0.9, pass: false, vetoes: [], blank: true }, 'blank is its own field, not presenceFailed');
  assert.equal(run.vetoUnknown, 2);
  assert.equal(run.blankUnknown, 1);
});

test('tried file: header, bad row, repeated row, unknown kind are refused', (t) => {
  const file = path.join(scratch(t), 'tried.tsv'), head = TRIED_HEADER.join('\t');
  const good = ['css/css-a/x-001.html', 'ios', '2001-02-03', 'missed', 'wave 97 lane L1', 'docs/plan.md:4', 'still failed'];
  const row = (i, v) => good.map((x, j) => (j === i ? v : x)).join('\t');
  const save = (...lines) => fs.writeFileSync(file, `${lines.join('\n')}\n`);
  const refused = (what, ...lines) => { save(...lines); assert.equal(refusal(() => readTried(file)), `--tried ${file}: ${what}`); };
  save(head, good.join('\t'), row(2, '2001-02-04').replace('L1', 'L2'), row(1, 'web'));
  const read = readTried(file);
  assert.equal(read.rows.length, 3, 'the same cell under two attempts is fine');
  assert.deepEqual(read.rows[0], Object.fromEntries(TRIED_HEADER.map((h, i) => [h, good[i]])));
  assert.equal(read.newest, '2001-02-04');
  save(head);
  assert.deepEqual(readTried(file), { rows: [], newest: null });
  const header = `first line is not the header; it must be ${TRIED_HEADER.join(', ')}, tab-separated`;
  refused(header, good.join('\t'));
  refused(header, `${head}\r`, good.join('\t'));
  refused('line 3: same test, platform and attempt as line 2', head, good.join('\t'), row(3, 'held'));
  refused('line 2: 6 fields, want 7', head, good.slice(0, 6).join('\t'));
  refused('line 3: 1 fields, want 7', head, good.join('\t'), '', row(1, 'web'));
  refused('line 2: kind "lost" is not one of missed, reverted, held, wall', head, row(3, 'lost'));
  refused('line 2: platform "iOS" is not one of web, ios, android', head, row(1, 'iOS'));
  refused('line 2: date "2001-02-30" is not a YYYY-MM-DD date', head, row(2, '2001-02-30'));
  refused('line 2: date "2001-13-01" is not a YYYY-MM-DD date', head, row(2, '2001-13-01'));
  refused('line 2: date "3 Feb 2001" is not a YYYY-MM-DD date', head, row(2, '3 Feb 2001'));
  for (const bad of ['css-a/x-001.html', 'css/x-001.html', 'css/css-a/x-001', 'css/css-a//x-001.html']) {
    refused(`line 2: test "${bad}" is not css/<sec>/<path>.html`, head, row(0, bad));
  }
  for (const i of [4, 5, 6]) refused(`line 2: ${TRIED_HEADER[i]} is empty`, head, row(i, ' '));
  fs.rmSync(file);
  assert.equal(refusal(() => readTried(file)), `--tried ${file}: cannot read; the list is tools/titan/target-picker-tried.tsv`);
});

// The frozen copy only: the live file grows with every wave (amendment B).
test('the committed tried file parses: 33 rows, 26 cells', () => {
  const { rows, newest } = readTried(path.join(HERE, 'fixtures', 'target-picker', 'tried-v1.tsv'));
  assert.equal(rows.length, 33);
  assert.equal(new Set(rows.map((r) => `${r.test}|${r.platform}`)).size, 26);
  assert.equal(newest, '2026-10-21');
  const perDate = new Map();
  for (const r of rows) perDate.set(r.date, (perDate.get(r.date) ?? 0) + 1);
  assert.deepEqual([...perDate.values()], [8, 1, 13, 11]);
});

// Format only, no count: the closing step of each wave adds rows here.
test('the live tried file parses', () => {
  const { rows, newest } = readTried(path.join(HERE, 'target-picker-tried.tsv'));
  assert.equal(newest, rows.map((r) => r.date).sort().at(-1) ?? null);
});

test('a complete run: tests in plain order, documents matched by stem, unscored tests left out', (t) => {
  const pass = { web: 1, ios: 1, android: 1 }, out = { ssim: 0.5, scoreExcluded: 'absence-only' };
  const dir = makeSynthRun(path.join(scratch(t), 'cur'), { sections: { 'css-a': { tests: {
    'css/css-a/b.html': { ...pass, doc: [{ id: 'b' }] },
    'css/css-a/sub/a.xhtml': { ...pass, ios: 0.9, doc: [{ id: 'a' }], notApplicableTags: ['tag'], lossyReasons: ['why'] },
    'css/css-a/Z.html': { ...pass, web: 0.9 },
    'css/css-a/c.html': { web: out, ios: out, android: out, doc: [{ id: 'c' }] },
  } } } });
  fs.writeFileSync(path.join(dir, 'sections', '.DS_Store'), '');                 // a stray file is not a section
  const run = readRun(dir, { shownAs: 'as-typed', partial: true });
  assert.deepEqual([...run.tests.keys()], ['css/css-a/Z.html', 'css/css-a/b.html', 'css/css-a/sub/a.xhtml']);
  assert.deepEqual([...run.components].map(([k, c]) => [k, c[0].id]),
    [['css/css-a/b.html', 'b'], ['css/css-a/c.html', 'c'], ['css/css-a/sub/a.xhtml', 'a']]);
  assert.deepEqual(run.tests.get('css/css-a/sub/a.xhtml'), { section: 'css-a', tags: ['tag'], lossyReasons: ['why'],
    refPath: 'tools/wpt/refs/wpt__css-a__sub__a.png', cells: {
      web: { ssim: 1, pass: true, vetoes: [], blank: false }, ios: { ssim: 0.9, pass: false, vetoes: [], blank: false },
      android: { ssim: 1, pass: true, vetoes: [], blank: false } } });
  assert.deepEqual(run.withoutDocument, ['css/css-a/Z.html']);
  // --partial on a complete run changes nothing; no top-level manifest is an unknown date, not a refusal.
  assert.deepEqual([run.run, run.partial, run.problems, run.reasons, run.sectionsRead], ['as-typed', false, [], [], 1]);
  assert.equal(run.generatedAt, '2001-02-03T04:05:06.000Z');
  fs.rmSync(path.join(dir, 'manifest.json'));
  assert.equal(readRun(dir, {}).generatedAt, null);
});
