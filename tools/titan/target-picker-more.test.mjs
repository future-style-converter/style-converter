// target-picker-more.test.mjs — what the reviews of the target picker found on the command line: outputs that could
// destroy a file, counts that read as "none" when nothing was known, and texts from a run that reach the terminal
// (tests C17-C23; the findings are in results/target-picker/review/). Every run here is made up, in a temp folder.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR } from './gate-common.mjs';
import { TRIED_HEADER } from './target-picker-read.mjs';
import { makeSynthRun } from './target-picker-testkit.mjs';
import { backtest } from './target-picker-backtest.mjs';
import { renderBacktest } from './target-picker-print.mjs';

const TOOL = path.join(TITAN_DIR, 'target-picker.mjs');
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'picker-more-'));
after(() => fs.rmSync(tmp, { recursive: true, force: true }));
const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !k.startsWith('TITAN_')));
const start = (command, args) => { const r = spawnSync(command, args, { encoding: 'utf8', cwd: tmp, env, maxBuffer: 1 << 26 }); return { code: r.status, out: r.stdout, err: r.stderr }; };
const run = (...args) => start(process.execPath, [TOOL, ...args]);
const at = (...parts) => path.join(tmp, ...parts);
const folder = (name) => { fs.mkdirSync(at(name), { recursive: true }); return at(name); };
const read = (file) => fs.readFileSync(file, 'utf8');
const doc = [{ id: 'c', name: 'c', meta: { sourceTag: 'div' }, properties: [{ type: 'Color', data: 'RED' }] }];
const low = { web: 0.9, ios: 0.8, android: 0.7, doc };
const one = (tests) => ({ sections: { 'sec-a': { tests } } });
makeSynthRun(at('synth'), one({ 'css/sec-a/x-001.html': low }));
const RANK = ['rank', at('synth'), '--no-history'];
const refusal = (r) => { assert.deepEqual([r.code, r.out], [2, ''], r.err); return r.err.split('\n').slice(1).join('\n'); };

test('C17 outputs that would replace each other, a reference picture or a file of the tool are refused', () => {
  const dir = folder('out'), tree = folder('tree'), refs = folder('tree/tools/wpt/refs'), picture = path.join(refs, 'wpt__sec-a__x-001.png');
  fs.writeFileSync(picture, 'PICTURE');
  // One name in another letter case, or with another spelling of an accent, is one file on a Mac disk.
  for (const [a, b] of [['Same.out', 'same.out'], ['\u00e9.out', 'e\u0301.out']]) {
    const html = path.join(dir, b);
    assert.equal(refusal(run(...RANK, '--json', path.join(dir, a), '--html', html)), `  REFUSED — --html ${html}: is the --json file too (letter case does not tell files apart)\n`);
  }
  const slash = `${path.join(dir, 'new')}/`;
  assert.equal(refusal(run(...RANK, '--json', path.join(dir, 'a.json'), '--html', slash)), `  REFUSED — --html ${slash}: names a folder, not a file\n`);
  for (const [flag, file] of [['--html', picture], ['--json', picture], ['--json', path.join(refs, 'new.json')]]) {
    assert.equal(refusal(run(...RANK, '--tree-root', tree, flag, file)), `  REFUSED — ${flag} ${file}: is inside the reference pictures\n`);
  }
  assert.deepEqual([fs.readdirSync(dir), fs.readdirSync(refs), read(picture)], [[], [path.basename(picture)], 'PICTURE']);

  // The tool's own files: tried on a copy of the tool, so that a broken check cannot destroy the real ones.
  const copy = folder('copy'), fixtures = folder('copy/fixtures/target-picker');
  for (const f of fs.readdirSync(TITAN_DIR).filter((n) => (n.endsWith('.mjs') && !n.endsWith('.test.mjs')) || n.startsWith('target-picker'))) fs.copyFileSync(path.join(TITAN_DIR, f), path.join(copy, f));
  for (const f of ['history.json', 'goldens.json']) fs.copyFileSync(path.join(TITAN_DIR, 'fixtures', 'target-picker', f), path.join(fixtures, f));
  const tool = path.join(copy, 'target-picker.mjs'), history = path.join(fixtures, 'history.json');
  for (const file of [path.join(copy, 'target-picker-tried.tsv'), path.join(copy, 'target-picker-note.txt'), tool, path.join(fixtures, 'goldens.json')]) {
    const before = read(file), commands = [['backtest', history]];
    if (!file.endsWith('note.txt')) commands.push(RANK);        // for rank the note is an input, with a message of its own
    for (const args of commands) {
      assert.equal(refusal(start(process.execPath, [tool, ...args, '--json', file])), `  REFUSED — --json ${file}: would replace a file of the tool itself\n`);
    }
    assert.equal(read(file), before);
  }
});

test('C18 a write that fails leaves the old files whole and nothing else behind', () => {
  const dir = folder('full'), json = path.join(dir, 'a.json'), html = path.join(dir, 'b.html'), both = ['--json', json, '--html', html];
  assert.equal(run(...RANK, ...both).code, 0);
  const [small, large] = [json, html].map((f) => fs.statSync(f).size), blocks = Math.ceil(small / 1024) + 1;
  assert.ok(blocks * 1024 < large, `the page (${large}) must not fit where the JSON (${small}) does`);
  fs.writeFileSync(json, 'old json'); fs.writeFileSync(html, 'old page');
  fs.chmodSync(json, 0o600);
  // The limit on file size stands in for a full disk: the JSON fits, the page does not.
  // The script is a literal and holds no path: the limit and the five paths travel as environment values (expanded as single words).
  const limited = spawnSync('bash', ['-c', 'ulimit -f "$T_BLOCKS"; exec "$T_NODE" "$T_TOOL" rank "$T_RUN" --no-history --json "$T_JSON" --html "$T_HTML"'],
    { encoding: 'utf8', cwd: tmp, maxBuffer: 1 << 26, env: { ...env, T_BLOCKS: String(blocks), T_NODE: process.execPath, T_TOOL: TOOL, T_RUN: at('synth'), T_JSON: json, T_HTML: html } });
  const r = { code: limited.status, out: limited.stdout, err: limited.stderr };
  assert.deepEqual([r.code, r.out], [2, ''], r.err);
  assert.match(r.err, /^REFUSED — could not finish: Error: EFBIG/);
  assert.deepEqual([fs.readdirSync(dir).sort(), read(json), read(html)], [['a.json', 'b.html'], 'old json', 'old page']);
  // And a write that works replaces both, keeps the permissions, and leaves no temporary file.
  assert.equal(run(...RANK, ...both).code, 0);
  assert.deepEqual([fs.readdirSync(dir).sort(), JSON.parse(read(json)).schema, fs.statSync(json).mode & 0o777], [['a.json', 'b.html'], 'target-picker/1', 0o600]);
  assert.ok(read(html).startsWith('<!DOCTYPE html>'));
});

test('C19 a count that was not read is marked "?", never a bare 0 or "no test"', () => {
  const FLAGS = ['blankCaptureVsInkedRef', 'presenceFailed', 'colorFailed', 'coverageRatioFailed'];
  const without = (flags) => Object.fromEntries(['web', 'ios', 'android'].map((p) => [p, { ssim: low[p], wptPass: false, ...Object.fromEntries(flags.map((f) => [f, undefined])) }]));
  const table = (name, tests) => { makeSynthRun(at(name), one(tests)); return run('rank', at(name), '--no-history').out; };
  const none = table('no-flags', { 'css/sec-a/x-001.html': { ...without(FLAGS), doc } });
  assert.match(none, /^ +1 +1 +3 +0 +0\? +1 +1\/1\/1 +0\/0\/0\? /m);
  assert.ok(none.includes('\nNothing drawn: unknown for 3 failing cells.\n') && !none.includes('Nothing drawn: no test'), none);
  // Known and unknown together: the known part is shown, and marked.
  const some = table('some-flags', { 'css/sec-a/x-001.html': { ...without(FLAGS), web: { ssim: 0.5, wptPass: false, blankCaptureVsInkedRef: true }, doc } });
  assert.match(some, /^ +1 +1 +3 +0 +1\? +1 +1\/1\/1 +1\/0\/0\? /m);
  assert.ok(some.includes('\nNothing drawn (1 test; unknown for 2 failing cells):\n'), some);
  const known = run(...RANK).out;
  assert.ok(known.includes('\nNothing drawn: no test.\n') && !known.includes('?'), known);
});

test('C20 a partial run does not blame a renamed test for a section that was not read', () => {
  fs.writeFileSync(at('tried.tsv'), `${TRIED_HEADER.join('\t')}\ncss/sec-z/gone.html\tweb\t2001-01-01\tmissed\ta\tb\tc\n`);
  makeSynthRun(at('part'), { log: 'sections=2\n', ...one({ 'css/sec-a/x-001.html': low }) });
  const line = (name) => run('rank', at(name), '--partial', '--tried', at('tried.tsv')).out.split('\n').find((l) => l.startsWith('Tried cells not scored'));
  assert.equal(line('part'), 'Tried cells not scored in this run (the run is PARTIAL: their section may not have been read): 1: css/sec-z/gone.html web');
  assert.equal(line('synth'), 'Tried cells not scored in this run (perhaps a renamed test): 1: css/sec-z/gone.html web');
});

test('C21 names from a run stay one line in a refusal, and a reference path cannot leave the tree', () => {
  makeSynthRun(at('broken-name'), one({ 'css/sec-a/x-001.html': low, 'css/sec-a/a\nb\u202e.html': { ...low, browserRef: {} } }));
  const [line, ...rest] = refusal(run('rank', at('broken-name'), '--no-history')).split('\n');
  assert.ok(line.includes('css/sec-a/a?b?.html') && rest.join('') === '', line);
  const tree = folder('small-tree');
  fs.writeFileSync(at('secret.txt'), 'x'); fs.writeFileSync(path.join(tree, 'inside.png'), 'x');
  const page = (refPath) => {
    const id = `ref-${refPath.length}`, raw = Object.fromEntries(['web', 'ios', 'android'].map((p) => [`${p}-ref`, { ssim: low[p], wptPass: false }]));
    makeSynthRun(at(id), one({ 'css/sec-a/x-001.html': { ...low, browserRef: { path: refPath, diffs: raw } } }));
    const r = run('rank', at(id), '--no-history', '--tree-root', tree, '--html', at('p.html'));
    assert.equal(r.code, 0, r.err);
    return [read(at('p.html')), r.out];
  };
  const [bad, badOut] = page('../secret.txt'), [good, goodOut] = page('inside.png');
  assert.ok(!bad.includes('secret.txt') && badOut.includes('\n1 of 4 pictures not found\nReference pictures not found: 1, '), badOut);
  assert.ok(good.includes('small-tree/inside.png') && goodOut.endsWith('\n0 of 4 pictures not found\n'), goodOut);
});

test('C22 the backtest text explains its columns and shows the later waves against the random high', () => {
  const result = backtest(JSON.parse(read(path.join(TITAN_DIR, 'fixtures', 'target-picker', 'history.json')))), text = renderBacktest(result, 'h.json');
  const n = (x) => x.toFixed(2), { waves, picker, randomMean, randomHigh } = result.later;
  assert.ok(text.includes(`\nFor information, waves ${waves.join(', ')} without the first: picker ${n(picker)}, random mean ${n(randomMean)}, random high ${n(randomHigh)}.\n`), text);
  assert.ok(text.includes('The grouping and the order were chosen on these same waves'));
  for (const word of ['failing = ', 'won = ', 'picker and the other orders = ', 'random high = ', 'by size = ', 'first 20 = ', 'by name = ']) assert.ok(text.includes(word), word);
});

test('C23 a stray section folder does not stand in for a planned one in the header', () => {
  const tests = (sec) => ({ tests: { [`css/${sec}/x-001.html`]: low } });
  const head = (name, log, sections) => {
    makeSynthRun(at(name), { log, sections });
    return run('rank', at(name), '--no-history', '--partial', '--json', at(`${name}.json`)).out.split('\n').slice(0, 2);
  };
  const plan = 'sections=2\n[gate-driver 09:00:00] sec-a: attempt 1 starting\n[gate-driver 09:00:00] sec-b: attempt 1 starting\n';
  const text = '1 of 2 planned sections with results (unplanned ones are not in this number), ';
  // sec-b was planned and is absent; the stray folder has results, and its cells are read.
  const [reasons, header] = head('stray', plan, { 'sec-a': tests('sec-a'), 'sec-stray': tests('sec-stray') });
  assert.equal(reasons, 'PARTIAL: 1 of 2 planned section folders exist; unplanned sections: sec-stray');
  assert.ok(header.startsWith(`TARGET PICKER  run ${at('stray')}  ${text}`) && header.includes(' 6 cells scored, '), header);
  const { read } = JSON.parse(fs.readFileSync(at('stray.json'), 'utf8'));
  assert.deepEqual([read.sectionsPlanned, read.sectionsRead], [2, 1]);
  // A section whose list of results is empty has none.
  assert.ok(head('bare', plan, { 'sec-a': tests('sec-a'), 'sec-b': {} })[1].includes(`  ${text}`));
  // A log with a number and no names: which folder is the stray one is unknown, and that is said.
  assert.ok(head('many', 'sections=1\n', { 'sec-a': tests('sec-a'), 'sec-b': tests('sec-b') })[1].includes('  2 sections with results, 1 planned (which ones is unknown), '));
});
