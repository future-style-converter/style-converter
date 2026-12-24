// tools/titan/cells.test.mjs — pins for tools/titan/cells.mjs + cell-rows.mjs.
//
// What is pinned, and why:
//   - the three output formats byte for byte on a synthetic run whose answer
//     is known by construction (unscored and excluded cells absent, ssim raw
//     in JSON but 4 dp in the TSV, '—' for a cell a run did not score);
//   - the plain-text term matcher (AND within an alternative, OR across `|`,
//     case-insensitive, regex metacharacters literal — CodeQL js/regex-injection);
//   - refusals: exit 2 instead of the wave-52 copy's TypeError or a silent
//     empty table, and no output written;
//   - DIFFERENTIAL (CI): each frozen per-wave copy, run from a scratch mirror,
//     prints/writes exactly what the shared tool does on the same run;
//   - skeptic round: a big table piped to a slow reader arrives whole
//     (exitCode, not exit()); the key side of case-insensitive matching;
//     only the documented css/ stripping per format; unknown flags, '|' / tab
//     in a test name and unwritable outputs (exit 2, nothing written);
//   - round 4: the review-key normaliser corpus-snapshot uses (watchKey,
//     recordCellSpellings, matchReviewKeys): two exact spellings, nothing loose;
//   - local-run goldens (run ids in fixtures/cells/goldens.json): the
//     committed wave-55 prediction-cells.txt and cells-wave54-final.json, and
//     the campaign tree's wave-56 TSV + summary, reproduced byte for byte.
// Every test was shown able to fail (lane note, MUTATIONS).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { localRunOrSkip } from './gate-testkit.mjs';
import { parseTerms, matchesTerms, lookupLines, jsonDump, tsvDump, splitKey, watchKey, recordCellSpellings, matchReviewKeys } from './cell-rows.mjs';
import { USAGE } from './cells.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const REPO = path.resolve(HERE, '..', '..');
const CELLS = path.join(HERE, 'cells.mjs');
const FIX = path.join(HERE, 'fixtures', 'cells');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'cells-test-'));

const sha256 = (buf) => crypto.createHash('sha256').update(buf).digest('hex');
// Pad to a column width with spaces (the widths are the pinned values).
const pad = (s, n) => s + ' '.repeat(Math.max(0, n - s.length));

// Write one run dir under `root/<name>`: sections → { tests: n, results: { test: { web|ios|android: diff } } }.
function makeRun(root, name, sections) {
  for (const [sec, { tests, results }] of Object.entries(sections)) {
    const sdir = path.join(root, name, 'sections', sec);
    fs.mkdirSync(sdir, { recursive: true });
    fs.writeFileSync(path.join(sdir, 'tests.list'), Array.from({ length: tests }, (_, i) => `t${i}`).join('\n') + '\n');
    const res = {};
    for (const [t, per] of Object.entries(results)) {
      res[t] = { browserRef: { diffs: Object.fromEntries(Object.entries(per).map(([p, d]) => [`${p}-ref`, d])) } };
    }
    fs.writeFileSync(path.join(sdir, 'manifest.json'), JSON.stringify({ wpt: { results: res } }));
  }
  return path.join(root, name);
}

// The synthetic pair every format test reads. cur: css-a/x scored on web and
// ios (android EXCLUDED), css-a/y scored on web and ios (android a STRING
// ssim, so unscored), css-b/z scored on android only. prev: css-a only.
function makePair(root) {
  makeRun(root, 'prev', { 'css-a': { tests: 2, results: {
    'css/css-a/x.html': { web: { ssim: 0.99, wptPass: true } },
    'css/css-a/y.html': { web: { ssim: 0.4, wptPass: false } },
  } } });
  makeRun(root, 'cur', {
    'css-b': { tests: 1, results: { 'css/css-b/z.html': { android: { ssim: 0.97, wptPass: true } } } },
    'css-a': { tests: 2, results: {
      'css/css-a/x.html': { web: { ssim: 1, wptPass: true }, ios: { ssim: 0.98766, wptPass: false }, android: { ssim: 0.9, wptPass: true, scoreExcluded: true } },
      'css/css-a/y.html': { web: { ssim: 0.5, wptPass: false }, ios: { ssim: 0.75, wptPass: false }, android: { ssim: '0.9', wptPass: true } },
    } },
  });
}
const RUNS = path.join(tmp, 'runs');
makePair(RUNS);

// Spawn a script with node; never through `node --test` (a child inherits
// NODE_TEST_CONTEXT and runs nothing).
function run(script, args, { cwd = tmp, env = {} } = {}) {
  const r = spawnSync(process.execPath, [script, ...args], { cwd, encoding: 'utf8', env: { ...process.env, ...env } });
  return { code: r.status, out: r.stdout, err: r.stderr };
}

// A scratch mirror for a frozen per-wave script: its own tools/titan with a
// COPY of score-gate.mjs (node resolves symlinks, so imports must be real
// files), the script at results/<dir>/<name>, and the synthetic pair under
// the mirror's tools/titan/runs/ — real dirs, so the frozen resolveRunDir
// finds them by id and anything the script writes lands inside the mirror.
function mirror(frozenSource, dir, name) {
  const m = fs.mkdtempSync(path.join(os.tmpdir(), 'cells-mirror-'));
  const titan = path.join(m, 'tools', 'titan');
  fs.mkdirSync(path.join(titan, 'results', dir), { recursive: true });
  fs.copyFileSync(path.join(HERE, 'score-gate.mjs'), path.join(titan, 'score-gate.mjs'));
  fs.copyFileSync(frozenSource, path.join(titan, 'results', dir, name));
  makePair(path.join(titan, 'runs'));
  return { m, script: path.join(titan, 'results', dir, name), runsRoot: path.join(titan, 'runs') };
}

// A frozen copy in a tracked per-wave folder: skip only when the whole
// folder is absent; a missing file in a present folder fails the test.
function frozenOrSkip(t, rel) {
  const file = path.join(REPO, rel);
  if (!fs.existsSync(path.dirname(file))) { t.skip(`per-wave folder ${path.dirname(rel)} is absent from this tree`); return null; }
  assert.ok(fs.existsSync(file), `${rel} is missing from its per-wave folder`);
  return file;
}

test('usage: launched through a symlink in the temp dir with no arguments → exit 2 and the usage line', () => {
  const link = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'cells-link-')), 'cells.mjs');
  fs.symlinkSync(CELLS, link);
  const r = run(link, []);
  assert.equal(r.code, 2);
  assert.ok(r.err.includes(USAGE), r.err);
});

test('terms: `|` alternatives of AND-ed words, case-insensitive plain substrings', () => {
  assert.deepEqual(parseTerms(' Hyphens  Android | dir-style '), [['hyphens', 'android'], ['dir-style']]);
  assert.deepEqual(parseTerms('||  |'), []);
  const alts = parseTerms('X.HTML ios|z android');
  assert.equal(matchesTerms(alts, 'css/css-a/x.html|ios'), true);
  assert.equal(matchesTerms(alts, 'css/css-a/x.html|web'), false, 'every word of an alternative must occur');
  assert.equal(matchesTerms(alts, 'css/css-b/z.html|android'), true, 'any alternative may match');
  assert.equal(matchesTerms(parseTerms('a.c'), 'abc'), false, 'a regex metacharacter is literal');
  assert.equal(matchesTerms(parseTerms('a+'), 'a+b'), true);
});

test('lookup: one line per matching key across runs, padEnd 78 / 9, " → ", "—" where unscored', () => {
  const r = run(CELLS, ['lookup', 'X.HTML|z android', 'prev', 'cur', '--runs-root', RUNS]);
  assert.equal(r.code, 0, r.err);
  assert.equal(r.out, [
    `${pad('css-a/x.html|ios', 78)} ${pad('—', 9)} → f 0.98766`,
    `${pad('css-a/x.html|web', 78)} ${pad('P 0.99', 9)} → ${pad('P 1', 9)}`,
    `${pad('css-b/z.html|android', 78)} ${pad('—', 9)} → ${pad('P 0.97', 9)}`,
  ].join('\n') + '\n');
});

test('dump --json: watch-line keys, raw ssim, [passing, scored] totals; unscored and excluded cells absent', () => {
  const out = path.join(tmp, 'cur.json');
  const r = run(CELLS, ['dump', 'cur', '--json', out, '--runs-root', RUNS]);
  assert.equal(r.code, 0, r.err);
  assert.equal(fs.readFileSync(out, 'utf8'),
    '{"run":"cur","totals":{"web":[1,2],"ios":[0,2],"android":[1,1]},"cells":{"css-a/x.html web":"P 1","css-a/x.html ios":"f 0.98766","css-a/y.html web":"f 0.5","css-a/y.html ios":"f 0.75","css-b/z.html android":"P 0.97"}}\n');
  assert.equal(r.out, `cur: 5 scored cells — web 1/2 · ios 0/2 · android 1/1 → ${out}\n`);
});

test('dump --tsv/--summary: sorted rows with css/ kept and 4-dp ssim; per-section totals; failing cells by test', () => {
  const tsv = path.join(tmp, 'cur.tsv'), sum = path.join(tmp, 'cur.summary.txt');
  const r = run(CELLS, ['dump', 'cur', '--tsv', tsv, '--summary', sum, '--runs-root', RUNS]);
  assert.equal(r.code, 0, r.err);
  assert.equal(fs.readFileSync(tsv, 'utf8'), [
    'css-a\tcss/css-a/x.html\tios\tFAIL\t0.9877',
    'css-a\tcss/css-a/x.html\tweb\tPASS\t1.0000',
    'css-a\tcss/css-a/y.html\tios\tFAIL\t0.7500',
    'css-a\tcss/css-a/y.html\tweb\tFAIL\t0.5000',
    'css-b\tcss/css-b/z.html\tandroid\tPASS\t0.9700',
  ].join('\n') + '\n');
  const total = 'TOTAL                    web 1/2  ios 0/2  android 1/1';
  assert.equal(fs.readFileSync(sum, 'utf8'), [
    '# cur — passing / measured per platform (tools/titan/score-gate.mjs loadRun)',
    `${pad('css-a', 24)} web 1/2  ios 0/2  android 0/0  (tests listed 2)`,
    `${pad('css-b', 24)} web 0/0  ios 0/0  android 1/1  (tests listed 1)`,
    total, '',
    '# failing cells: 3 over 2 tests',
    `${pad('css-a', 24)} css-a/x.html  [ios 0.9877]`,
    `${pad('css-a', 24)} css-a/y.html  [ios 0.7500, web 0.5000]`,
  ].join('\n') + '\n');
  assert.equal(r.out, `${total}\ncells 5, failing 3 over 2 tests\n`);
});

test('refusals: unknown run, plan flags, valueless flags, empty terms, no output → exit 2, nothing written', () => {
  const out = path.join(tmp, 'never.json');
  const cases = [
    [['dump', 'no-such-run', '--json', out, '--runs-root', RUNS], 'no run dir with sections/ for "no-such-run"'],
    [['lookup', 'x', 'cur', '--runs-root', RUNS, '--exp', 'plan.json'], 'reads no plan'],
    [['dump', 'cur', '--runs-root', RUNS, '--wave', '57'], 'reads no plan'],
    [['dump', 'cur', '--runs-root', RUNS, '--json'], '--json given without a value'],
    [['lookup', '  ', 'cur', '--runs-root', RUNS], 'non-empty <terms>'],
    [['lookup', 'x', '--runs-root', RUNS], 'at least one <run>'],
    [['dump', 'cur', '--runs-root', RUNS], 'never writes beside itself'],
    [['dump', 'cur', 'prev', '--json', out, '--runs-root', RUNS], 'exactly one <run>'],
    [['tally', 'cur'], 'unknown subcommand'],
  ];
  for (const [args, msg] of cases) {
    const r = run(CELLS, args);
    assert.equal(r.code, 2, `${args.join(' ')} → ${r.code}`);
    assert.ok(r.err.includes(`REFUSED — `) && r.err.includes(msg), `${args.join(' ')}: ${r.err}`);
  }
  assert.ok(!fs.existsSync(out), 'no refusal wrote an output');
});

test('DIFFERENTIAL lookup: the frozen wave52-gate/cells.mjs in a scratch mirror prints the same bytes', (t) => {
  const frozen = frozenOrSkip(t, 'tools/titan/results/wave52-gate/cells.mjs');
  if (!frozen) return;
  const { m, script, runsRoot } = mirror(frozen, 'wave52-gate', 'cells.mjs');
  for (const terms of ['X.HTML|z android', 'css', 'y.html web|nothing-matches']) {
    const a = run(script, [terms, 'prev', 'cur'], { cwd: m });
    const b = run(CELLS, ['lookup', terms, 'prev', 'cur', '--runs-root', runsRoot], { cwd: m });
    assert.equal(a.code, 0, a.err);
    assert.equal(b.code, 0, b.err);
    assert.ok(a.out.length > 0 || terms.includes('nothing'), `oracle printed nothing for ${terms}`);
    assert.equal(b.out, a.out, `terms ${terms}`);
  }
});

test('DIFFERENTIAL dump --json: the frozen wave55-plan/snapshot-cells.mjs in a scratch mirror writes and prints the same bytes', (t) => {
  const frozen = frozenOrSkip(t, 'tools/titan/results/wave55-plan/snapshot-cells.mjs');
  if (!frozen) return;
  const { m, script, runsRoot } = mirror(frozen, 'wave55-plan', 'snapshot-cells.mjs');
  // The frozen copy writes beside itself (inside the mirror) and prints that
  // path relative to the cwd; the shared tool is then pointed at the same
  // relative path so the two stdout lines can be compared whole.
  const rel = path.join('tools', 'titan', 'results', 'wave55-plan', 'cells-cur.json');
  const a = run(script, ['cur'], { cwd: m });
  assert.equal(a.code, 0, a.err);
  const oracle = fs.readFileSync(path.join(m, rel));
  fs.rmSync(path.join(m, rel));
  const b = run(CELLS, ['dump', 'cur', '--json', rel, '--runs-root', runsRoot], { cwd: m });
  assert.equal(b.code, 0, b.err);
  assert.equal(b.out, a.out);
  assert.ok(fs.readFileSync(path.join(m, rel)).equals(oracle), 'JSON bytes differ from the frozen copy');
});

test('DIFFERENTIAL dump --tsv/--summary: the vendored wave-56 cells.mjs in a scratch mirror writes and prints the same bytes', () => {
  const frozen = path.join(FIX, 'wave56', 'cells.mjs.txt');
  assert.ok(fs.existsSync(frozen), 'vendored wave56/cells.mjs.txt is missing');
  const { m, script, runsRoot } = mirror(frozen, 'frozen-plan', 'cells.mjs');
  const a = run(script, ['cur'], { cwd: m });
  assert.equal(a.code, 0, a.err);
  const dir = path.dirname(script);
  const tsv = path.join(m, 'shared.tsv'), sum = path.join(m, 'shared.summary.txt');
  const b = run(CELLS, ['dump', 'cur', '--tsv', tsv, '--summary', sum, '--runs-root', runsRoot], { cwd: m });
  assert.equal(b.code, 0, b.err);
  assert.equal(b.out, a.out);
  assert.ok(fs.readFileSync(tsv).equals(fs.readFileSync(path.join(dir, 'cells.cur.tsv'))), 'TSV differs');
  assert.ok(fs.readFileSync(sum).equals(fs.readFileSync(path.join(dir, 'cells.cur.summary.txt'))), 'summary differs');
});

test('vendored wave-56 files match the sha256 recorded in goldens.json (they are the oracle and a golden)', () => {
  for (const [rel, v] of Object.entries(GOLDENS.vendored)) {
    assert.equal(sha256(fs.readFileSync(path.join(FIX, rel))), v.sha256, rel);
  }
});

test('forward use: no wave literal on a code line of cells.mjs or cell-rows.mjs (comments only)', () => {
  for (const f of ['cells.mjs', 'cell-rows.mjs']) {
    const bad = fs.readFileSync(path.join(HERE, f), 'utf8').split('\n')
      .map((l, i) => [i + 1, l]).filter(([, l]) => /wave[0-9]{2}/.test(l) && !l.trim().startsWith('//'));
    assert.deepEqual(bad, [], `${f}: wave literal on a code line`);
  }
});

test('local golden: lookup <wave-55 prediction terms> open final == wave55-gate/final/prediction-cells.txt', (t) => {
  const g = GOLDENS.lookup;
  // Stop at the first absent run so the skip names it (one skip per test).
  for (const id of g.runs) if (!localRunOrSkip(t, id, { source: 'tools/titan/fixtures/cells/goldens.json' })) return;
  const terms = fs.readFileSync(path.join(FIX, g.terms), 'utf8').replace(/\n$/, '');
  const r = run(CELLS, ['lookup', terms, ...g.runs], { cwd: REPO });
  assert.equal(r.code, 0, r.err);
  assert.ok(Buffer.from(r.out).equals(fs.readFileSync(path.join(REPO, g.expect))), `stdout differs from ${g.expect}`);
});

test('local golden: dump <run> --json == wave55-plan/cells-wave54-final.json', (t) => {
  const g = GOLDENS.json;
  if (!localRunOrSkip(t, g.run, { source: 'tools/titan/fixtures/cells/goldens.json' })) return;
  const out = path.join(tmp, 'golden.json');
  const r = run(CELLS, ['dump', g.run, '--json', out], { cwd: REPO });
  assert.equal(r.code, 0, r.err);
  assert.ok(fs.readFileSync(out).equals(fs.readFileSync(path.join(REPO, g.expect))), `JSON differs from ${g.expect}`);
});

test('local golden: dump <run> --tsv/--summary == the wave-56 TSV (sha256 + length) and summary (vendored)', (t) => {
  const g = GOLDENS.tsv;
  if (!localRunOrSkip(t, g.run, { source: 'tools/titan/fixtures/cells/goldens.json' })) return;
  const tsv = path.join(tmp, 'golden.tsv'), sum = path.join(tmp, 'golden.summary.txt');
  const r = run(CELLS, ['dump', g.run, '--tsv', tsv, '--summary', sum], { cwd: REPO });
  assert.equal(r.code, 0, r.err);
  const bytes = fs.readFileSync(tsv);
  assert.equal(bytes.length, g.tsvBytes);
  assert.equal(sha256(bytes), g.tsvSha256);
  assert.ok(fs.readFileSync(sum).equals(fs.readFileSync(path.join(FIX, g.summary))), 'summary differs from the vendored wave-56 record');
});

// A hand-built run as loadRun returns it (the pure formatters need no files).
function fakeRun(cells) {
  const map = new Map(Object.entries(cells));
  return { sections: { 'css-a': { cells: map, testsListed: map.size } } };
}

test('terms: the cell KEY is lower-cased as well as the terms (case-insensitive on both sides)', () => {
  assert.equal(matchesTerms(parseTerms('foo web'), 'css/css-a/FOO.html|WEB'), true);
  assert.equal(matchesTerms(parseTerms('FOO'), 'css/css-a/Foo.html|web'), true);
});

test('css/ stripping per format: lookup drops the FIRST "css/" anywhere, json and the failing list only a LEADING one', () => {
  const run1 = fakeRun({ 'css/css-a/a-css/b.html|web': { ssim: 0.5, pass: false }, 'x/css/y.html|ios': { ssim: 0.6, pass: false } });
  assert.deepEqual(lookupLines([run1], 'html').map((l) => l.slice(0, 78).trimEnd()), ['css-a/a-css/b.html|web', 'x/y.html|ios']);
  assert.deepEqual(Object.keys(JSON.parse(jsonDump('r', run1).text).cells), ['css-a/a-css/b.html web', 'x/css/y.html ios']);
  const fails = tsvDump('r', run1).summary.split('\n').filter((l) => l.startsWith('css-a  ') && l.endsWith(']'));
  assert.deepEqual(fails.map((l) => l.slice(25)), ['css-a/a-css/b.html  [web 0.5000]', 'x/css/y.html  [ios 0.6000]']);
});

test('splitKey: a "|" inside a test name stays in the name (split at the LAST "|")', () => {
  assert.deepEqual(splitKey('css/css-a/a|b.html|android'), ['css/css-a/a|b.html', 'android']);
  const j = jsonDump('r', fakeRun({ 'css/css-a/a|b.html|web': { ssim: 0.99, pass: true } }));
  assert.equal(j.text, '{"run":"r","totals":{"web":[1,1],"ios":[0,0],"android":[0,0]},"cells":{"css-a/a|b.html web":"P 0.99"}}\n');
});

test('refusals (skeptic, verify): unknown / unused / repeated flags, "--" lookup terms, a tab, newline or CR in a test name, an unwritable output → exit 2, nothing written', () => {
  const root = path.join(tmp, 'skeptic-runs');
  makeRun(root, 'tabbed', { 'css-a': { tests: 1, results: { 'css/css-a/a\tb.html': { web: { ssim: 0.5, wptPass: false } } } } });
  makeRun(root, 'newline', { 'css-a': { tests: 1, results: { 'css/css-a/a\nb.html': { web: { ssim: 0.5, wptPass: false } } } } });
  makeRun(root, 'cr', { 'css-a': { tests: 1, results: { 'css/css-a/a\rb.html': { web: { ssim: 0.5, wptPass: false } } } } });
  const j = path.join(tmp, 'sk.json'), tsv = path.join(tmp, 'sk.tsv'), j2 = path.join(tmp, 'sk2.json');
  // An output that is an existing directory, and one that is a read-only file:
  // the check must refuse them BEFORE the --json / --tsv before them is written.
  const adir = path.join(tmp, 'sk-adir');
  fs.mkdirSync(adir, { recursive: true });
  const ro = path.join(tmp, 'sk-readonly.txt');
  fs.writeFileSync(ro, 'keep\n');
  fs.chmodSync(ro, 0o444);
  const cases = [
    [['dump', 'cur', '--json', j, `--tsv=${tsv}`, '--runs-root', RUNS], 'unknown flag "--tsv='],
    [['dump', 'cur', '--json', j, '--sumary', tsv, '--runs-root', RUNS], 'unknown flag "--sumary"'],
    [['lookup', '--webkit', 'prev', 'cur', '--runs-root', RUNS], 'unknown flag "--webkit"'],
    [['lookup', 'x', 'cur', '--json', j, '--runs-root', RUNS], 'unknown flag "--json" (flags: --runs-root;'],
    [['dump', 'cur', '--json', j, '--json', j2, '--runs-root', RUNS], '--json given twice'],
    [['lookup', 'x', 'cur', '--runs-root', RUNS, '--runs-root', RUNS], '--runs-root given twice'],
    [['dump', 'tabbed', '--json', j, '--tsv', tsv, '--runs-root', root], 'holds a tab or newline'],
    [['dump', 'newline', '--json', j, '--summary', tsv, '--runs-root', root], 'holds a tab or newline'],
    [['dump', 'cr', '--json', j, '--tsv', tsv, '--runs-root', root], 'holds a tab or newline'],
    [['dump', 'cur', '--json', j, '--tsv', path.join(tmp, 'no-such-dir', 'x.tsv'), '--runs-root', RUNS], 'does not exist or is not writable'],
    [['dump', 'cur', '--json', j, '--tsv', adir, '--runs-root', RUNS], 'exists and is not a regular file'],
  ];
  // root can write a 0444 file; the read-only case is meaningful only for others.
  if (process.getuid?.() !== 0) cases.push([['dump', 'cur', '--json', j, '--tsv', tsv, '--summary', ro, '--runs-root', RUNS], 'exists and is not writable']);
  for (const [args, msg] of cases) {
    const r = run(CELLS, args);
    assert.equal(r.code, 2, `${args.join(' ')} → ${r.code}`);
    assert.ok(r.err.includes('REFUSED — ') && r.err.includes(msg) && !r.err.includes('    at '), `${args.join(' ')}: ${r.err}`);
    assert.equal(r.out, '', 'a refusal printed an output line');
    assert.ok(!fs.existsSync(j) && !fs.existsSync(tsv) && !fs.existsSync(j2), `${args.join(' ')}: a refusal wrote an output`);
  }
  assert.equal(fs.readFileSync(ro, 'utf8'), 'keep\n', 'the read-only output was changed');
});

test('slow pipe reader: a >64 KB lookup table arrives whole through `| (sleep 1; cat)` (exitCode, never process.exit)', () => {
  // process.exit() drops stdout still queued for a pipe; a reader that waits
  // a second sees only the first pipe buffer. spawnSync drains as it goes,
  // so only a real shell pipeline with a sleeping reader shows the loss.
  const root = path.join(tmp, 'big-runs');
  const results = {};
  for (let i = 0; i < 1200; i++) results[`css/css-a/test-${String(i).padStart(4, '0')}.html`] = { web: { ssim: 0.5, wptPass: false } };
  makeRun(root, 'big', { 'css-a': { tests: 1200, results } });
  const direct = run(CELLS, ['lookup', 'css', 'big', '--runs-root', root]);
  assert.equal(direct.code, 0, direct.err);
  assert.ok(direct.out.length > 100000, `table too small to test the pipe: ${direct.out.length}`);
  const got = path.join(tmp, 'piped.txt');
  // The script is a literal and holds no path: the four paths travel as environment values (expanded as single words).
  const r = spawnSync('bash', ['-c', '"$T_NODE" "$T_CELLS" lookup css big --runs-root "$T_ROOT" | (sleep 1; cat > "$T_GOT"); exit "${PIPESTATUS[0]}"'],
    { encoding: 'utf8', env: { ...process.env, T_NODE: process.execPath, T_CELLS: CELLS, T_ROOT: root, T_GOT: got } });
  assert.equal(r.status, 0, r.stderr);
  assert.equal(fs.readFileSync(got, 'utf8').length, direct.out.length, 'the piped table was truncated');
});

test('round 4: matchReviewKeys — a review key covers a gained cell only in one of its two exact spellings', () => {
  const cells = [
    { sec: 'css-a', test: 'css/css-a/x.html', platform: 'web' },
    { sec: 'css-a', test: 'css/css-a/sub/y.html', platform: 'ios' },
    { sec: 'CSS2', test: 'css/CSS2/z.html', platform: 'android' },
  ];
  assert.equal(watchKey('css/css-a/x.html', 'web'), 'css-a/x.html web');
  assert.equal(watchKey('xcss/css-a/x.html', 'web'), 'xcss/css-a/x.html web', 'only a LEADING css/ goes');
  assert.deepEqual(recordCellSpellings(cells[1]), ['css-a/sub/y.html ios', 'css-a/css/css-a/sub/y.html ios']);
  const m = matchReviewKeys(cells, ['css-a/css/css-a/sub/y.html ios', 'css-a/x.html web', 'css-a/x.html  web', 'Css-a/x.html web', 'css-a/x.html', 'css-a/sub/y.html ios', 'css/css-a/x.html|web']);
  assert.deepEqual([...m.covered], [['css-a/sub/y.html ios', 'css-a/css/css-a/sub/y.html ios'], ['css-a/x.html web', 'css-a/x.html web']]);
  assert.deepEqual(m.offRecord, ['css-a/x.html  web', 'Css-a/x.html web', 'css-a/x.html', 'css/css-a/x.html|web']);
  assert.deepEqual(m.duplicate, ['css-a/sub/y.html ios']);
  assert.deepEqual(m.uncovered, ['CSS2/z.html android'], 'uncovered cells in record order, watch spelling');
  assert.deepEqual(matchReviewKeys([], []), { covered: new Map(), offRecord: [], duplicate: [], uncovered: [] });
});
