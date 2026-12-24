// target-picker-page.test.mjs — the target picker's JSON arithmetic, its page, the forbidden words, the note file
// against the committed history, and the golden of a real run (tests C5, C6, C10-C13, C16 and C24 of results/target-picker/
// DESIGN.md section 8 as amended). The command line and the table are in target-picker.test.mjs.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR } from './gate-common.mjs';
import { localRunOrSkip } from './gate-testkit.mjs';
import { TRIED_HEADER } from './target-picker-read.mjs';
import { makeSynthRun } from './target-picker-testkit.mjs';
import { backtest } from './target-picker-backtest.mjs';
import { parseNote, unknownLines, clean } from './target-picker-print.mjs';
import { captionOf, escapeHtml, TODO_LINES } from './target-picker-html.mjs';

const FIXTURES = path.join(TITAN_DIR, 'fixtures', 'target-picker');
const goldens = JSON.parse(fs.readFileSync(path.join(FIXTURES, 'goldens.json'), 'utf8'));
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'picker-page-'));
after(() => fs.rmSync(tmp, { recursive: true, force: true }));
const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !k.startsWith('TITAN_')));
const at = (...parts) => path.join(tmp, ...parts);
function run(...args) {
  const r = spawnSync(process.execPath, [path.join(TITAN_DIR, 'target-picker.mjs'), ...args], { encoding: 'utf8', cwd: tmp, env, maxBuffer: 1 << 26 });
  return { code: r.status, out: r.stdout, err: r.stderr };
}
const PLATFORMS = ['web', 'ios', 'android'];
const doc = (tag, ...props) => [{ id: 'c', name: 'c', meta: { sourceTag: tag }, properties: props.map(([type, data]) => ({ type, data })) }];
const veto = (ssim, ...fields) => ({ ssim, wptPass: false, ...Object.fromEntries(fields.map((f) => [f, true])) });

// Names that would break a page that does not escape them, or a link that does not encode them; and names, tags
// and history texts that hold forbidden words, which only the tool's own words may not use.
const ODD = 'css/sec-a/<b>&"\'#50% likely-001.html', ODD2 = 'css/sec-a/<b>&"\'#50% likely-002.html', LONE = 'css/sec-a/expected-red.html';
const FREE = ['wave 96 lane <i>L1</i>', 'docs/a&b.md', 'the <u>expected</u> probability'];
const shared = doc('<script>', ['Color', 'CEILING']);
makeSynthRun(at('synth-open'), { sections: { 'sec-a': { tests: {
  [ODD]: { web: 0.9912, ios: 0.8771, android: veto(0.9918, 'colorFailed'), doc: shared, lossyReasons: ['lost <a>'], notApplicableTags: ['requires-<x>'] },
  [ODD2]: { web: 0.9495, ios: 0.87, android: veto(0.93, 'colorFailed', 'presenceFailed'), doc: shared },
  [LONE]: { web: 0.99, ios: { ...veto(0, 'presenceFailed'), blankCaptureVsInkedRef: true }, android: veto(0.97, 'coverageRatioFailed') },
  // Enough other documents for a trait of two tests to be rare.
  ...Object.fromEntries(Array.from({ length: 20 }, (_, n) => [`css/sec-a/fill-${n}.html`, { web: 0.99, ios: 0.99, android: 0.99, doc: doc('p') }])),
} } } });
fs.writeFileSync(at('tried.tsv'), `${TRIED_HEADER.join('\t')}\n${[ODD, 'ios', '2001-01-01', 'missed', ...FREE].join('\t')}\n`);
// One missing capture (so the run is short and needs --partial) and one missing reference; the other references are
// in a small tree of their own.
const capture = (dir, stem) => at('synth-open', 'sections', 'sec-a', dir, `${stem}.png`);
fs.rmSync(capture('ios-screenshots', 'wpt__sec-a__expected-red'));
fs.mkdirSync(at('tree/tools/wpt/refs'), { recursive: true });
for (const t of [ODD, ODD2]) fs.writeFileSync(at('tree/tools/wpt/refs', `wpt__sec-a__${t.slice('css/sec-a/'.length, -5)}.png`), '');
fs.mkdirSync(at('pages'));
const PAGE = at('pages', 'p.html'), JSON_OUT = at('p.json');
const ranked = run('rank', 'synth-open', '--partial', '--tried', at('tried.tsv'), '--json', JSON_OUT, '--html', PAGE, '--tree-root', at('tree'));

// Every number of every group again, from the cells alone and by brute force: no function of the tool is used.
function recompute(json) {
  const near = (list) => Math.max(...list.map((low) => list.filter((s) => s >= low && s - low <= 50).length), 1);
  for (const g of json.groups) {
    const failing = g.tests.flatMap((t) => Object.entries(t.cells).filter(([, c]) => !c.pass).map(([p, c]) => ({ p, ...c, low: c.ssim < 0.95 })));
    const n = (f) => failing.filter(f).length, unknown = (c) => c.vetoes === null || (!c.low && !c.vetoes.length);
    const counted = g.tests.map((t) => {
      const open = Object.values(t.cells).filter((c) => !c.pass && !c.tried.length);
      return open.length ? near(open.filter((c) => c.blank !== true).map((c) => Math.round(c.ssim * 10000))) : 0;
    });
    assert.deepEqual(g.tests.map((t) => t.counted), counted, g.name);
    assert.deepEqual({ counted: g.counted, failing: g.failing, tried: g.tried, blank: g.blank, platforms: g.platforms, why: g.why }, {
      counted: counted.reduce((a, b) => a + b, 0), failing: failing.length, tried: n((c) => c.tried.length), blank: n((c) => c.blank === true),
      platforms: Object.fromEntries(PLATFORMS.map((p) => [p, n((c) => c.p === p)])),
      why: { score: n((c) => !unknown(c) && c.low && !c.vetoes.length), veto: n((c) => !unknown(c) && !c.low), both: n((c) => !unknown(c) && c.low && c.vetoes.length), unknown: n(unknown) },
    }, g.name);
    assert.equal(g.atRisk.cells, g.atRisk.tests.reduce((s, t) => s + Object.keys(t.cells).length, 0), g.name);
  }
  assert.equal(json.groups.reduce((s, g) => s + g.failing, 0), json.read.failing);
  assert.equal(json.groups.reduce((s, g) => s + g.tests.length, 0), json.read.failingTests);
}

test('C5 group numbers recompute from the JSON cells; failing sums to the total', () => {
  assert.equal(ranked.code, 0, ranked.err);
  const json = JSON.parse(fs.readFileSync(JSON_OUT, 'utf8'));
  assert.deepEqual([json.read.failing, json.read.failingTests, json.groups.length, json.history.failingTried], [7, 3, 2, 1]);
  recompute(json);
  // The JSON always holds every group, with every scored cell of its tests, passing ones too.
  assert.deepEqual(json.groups.flatMap((g) => g.tests.map((t) => Object.keys(t.cells).length)), [3, 3, 3]);
});

test('C6 forbidden words are absent from table, JSON and page', () => {
  const forbidden = ['expected', 'probability', 'likely', 'ceiling', '%'];
  const own = [fs.realpathSync(tmp), tmp, ODD,                    // the temp folder is this machine's word, not the tool's
     ODD2, LONE, ...FREE, 'sec-a/<b>&"\'#50% likely', 'sec-a/expected-red', 'Color=CEILING'];
  const page = fs.readFileSync(PAGE, 'utf8').replace(/<style>[^<]*<\/style>/, '').replace(/<[^>]*>/g, ' ');   // visible text only
  // A run without a failure, complete and not: these two have sentences of their own.
  for (const [name, log] of [['prev', undefined], ['cur', null]]) makeSynthRun(at(name), { log, sections: { 'sec-a': { tests: { 'css/sec-a/x.html': { web: 0.99, ios: 0.99, android: 0.99 } } } } });
  const [quiet, partial] = ['prev', 'cur'].map((id) => run('rank', id, '--no-history', '--partial'));
  const history = run('backtest', path.join(FIXTURES, 'history.json'));
  const texts = { table: ranked.out, json: fs.readFileSync(JSON_OUT, 'utf8'), page, backtest: history.out, quiet: quiet.out, partial: partial.out };
  for (const [name, text] of Object.entries(texts)) {
    assert.ok(text.length > 500, `${name}: nothing to check`);
    // Names, traits and the free history texts are not the tool's words: take them out in each spelling, then look.
    let rest = text;
    for (const s of own) for (const form of [s, escapeHtml(s), JSON.stringify(s).slice(1, -1)]) rest = rest.split(form).join('');
    for (const word of forbidden) assert.ok(!rest.toLowerCase().includes(word), `${name} says "${word}"`);
  }
});

test('C10 the page: four pictures per test, missing ones named, names escaped, TO DO lines kept', () => {
  const page = fs.readFileSync(PAGE, 'utf8');
  const sections = page.split('<section>').slice(1), rows = page.split('<div class="row">').slice(1).map((r) => r.split('</div>\n<')[0]);
  const captions = (r) => [...r.matchAll(/<figcaption>([^<]*)<\/figcaption>/g)].map((m) => m[1]);
  assert.deepEqual(rows.map(captions), [
    ['reference', 'web: pass 0.9912', 'iOS: FAIL 0.8771, tried', 'Android: FAIL 0.9918 (colour)'],
    ['reference', 'web: FAIL 0.9495, within 0.001 of the pass mark 0.95', 'iOS: FAIL 0.8700', 'Android: FAIL 0.9300 (colour + presence)'],
    ['reference', 'web: pass 0.9900', 'iOS: blank', 'Android: FAIL 0.9700 (coverage)'],
  ]);
  assert.equal(captionOf(undefined), 'not scored');
  assert.equal(captionOf({ ssim: 0.99, pass: false, vetoes: null, blank: null, tried: [] }), 'FAIL 0.9900 (rule unknown)');
  // The two pictures that are gone are said so, in the right place and on stdout; every link leads to a file.
  assert.deepEqual(rows.map((r) => r.split('picture not found').length - 1), [0, 0, 2]);
  assert.ok(ranked.out.includes('\n2 of 12 pictures not found\nReference pictures not found: 1, looked for under '), ranked.out.slice(-200));
  const links = [...page.matchAll(/<img [^>]*src="([^"]*)"/g)].map((m) => m[1]);
  assert.equal(links.length, 10);
  for (const link of links) {
    assert.ok(link.startsWith('../'), `not a relative link: ${link}`);
    assert.ok(fs.existsSync(path.resolve(path.dirname(fs.realpathSync(PAGE)), decodeURIComponent(link.replaceAll('&#39;', "'")))), link);
  }
  assert.deepEqual(links.slice(0, 4).map((l) => l.split('/').slice(1, -1).join('/')), ['tree/tools/wpt/refs',
    ...['screenshots', 'ios-screenshots', 'android-screenshots'].map((d) => `synth-open/sections/sec-a/${d}`)]);
  // Nothing from outside becomes markup, nothing runs, and nothing is fetched.
  assert.ok(!/<(b|i|u|a>|x>|script)\b/i.test(page.replaceAll('<body>', '')) && !page.includes('requires-<x>') && !page.includes('lost <a>'), 'an outside text became markup');
  for (const s of [ODD, ...FREE, 'tag <script>', 'requires-<x>', 'lost <a>']) assert.ok(page.includes(escapeHtml(s)), `missing: ${s}`);
  assert.ok(!page.includes('http') && !/ on\w+=/.test(page) && !page.includes('javascript:'));
  assert.equal(escapeHtml('<&>"\''), '&lt;&amp;&gt;&quot;&#39;');
  assert.equal(sections.length, 2);
  for (const s of sections) assert.equal(s.split(TODO_LINES.map((l) => `<li>${escapeHtml(l)}</li>`).join('\n')).length, 2, 'TO DO lines');
  assert.deepEqual(TODO_LINES, ['TO DO: open the pictures and say what is wrong.', 'TO DO: is this one cause? Strike the tests that do not belong.',
    'TO DO: mechanism with file:line, files owned, and a picture check that can fail.', 'TO DO: which cells should flip, and how sure. "failing" is not a prediction.']);
  assert.ok(page.includes('this page breaks if the run is deleted'));
});

test('C24 the page says what similarity is, wherever it prints one', () => {
  const page = fs.readFileSync(PAGE, 'utf8');
  assert.ok(page.includes('; average similarity to the rest of the group '), 'no similarity on this page: the test checks nothing');
  assert.ok(page.includes('<p>Similarity compares the converted documents of two tests: 0 = nothing rare in common, higher = more alike.</p>'));
});

test('C11 the note file matches the verdict of the committed history', () => {
  const note = parseNote(fs.readFileSync(path.join(TITAN_DIR, 'target-picker-note.txt'), 'utf8'));
  const result = backtest(JSON.parse(fs.readFileSync(path.join(FIXTURES, 'history.json'), 'utf8')), { shuffles: 10000, seed: 1 });
  const judged = result.waves.filter((w) => w.judged).map((w) => w.wave);
  assert.deepEqual({ better: note.better, from: note.from, to: note.to }, { better: result.holds, from: judged[0], to: judged.at(-1) });
  // "most of it from one wave": one judged wave holds more than half of the won cells the picker found.
  assert.ok(!note.better || Math.max(...result.waves.filter((w) => w.judged).map((w) => w.picker)) > result.all.picker / 2);
});

test('C13 backtest: exit 0 when the three rules hold, 1 when not, the JSON is the result', () => {
  const file = path.join(FIXTURES, 'history.json'), r = run('backtest', file, '--json', at('b.json')), g = goldens.backtest;
  assert.equal(r.code, g.exitCode, r.err);
  const json = JSON.parse(fs.readFileSync(at('b.json'), 'utf8'));
  assert.deepEqual([json.schema, json.holds, json.rules], ['target-picker-backtest/1', g.holds, g.rules]);
  assert.ok(r.out.includes(`\nVerdict: ${g.holds ? 'the order ranks usefully' : 'it does not.'}`), r.out);
  // Two small waves fit whole into the budget: every order wins the same, so nothing beats chance.
  const wave = (n) => ({ wave: n, judged: true, cells: [[0, 9000, null, null], [1, null, 8000, null]], won: [[0, 'web']], tried: [] });
  fs.writeFileSync(at('flat.json'), JSON.stringify({ schema: 'target-picker-history/1', sources: [], documentsFrom: 'prev', documents: 9,
    traits: [['has Color', 2]], tests: [['css/sec-a/x.html', [0]], ['css/sec-a/y.html', []]], waves: [wave(1), wave(2)] }));
  const flat = run('backtest', at('flat.json'));
  assert.equal(flat.code, 1, flat.err);
  assert.ok(flat.out.includes('rule 1, beats chance: FAILS (picker 2.00, must be more than 2.00)') && flat.out.includes('\nVerdict: it does not.'), flat.out);
});

test('C12 the golden run: 177 groups, 592 failing, ranks 10 and 13 as in DESIGN.md section 3', (t) => {
  const dir = localRunOrSkip(t, goldens.runs[0], { source: 'fixtures/target-picker/goldens.json' });
  if (dir === null) return;
  const r = run('rank', dir, '--tried', path.join(FIXTURES, 'tried-v1.tsv'), '--json', at('real.json'));
  assert.equal(r.code, 0, r.err);
  const json = JSON.parse(fs.readFileSync(at('real.json'), 'utf8')), lines = r.out.split('\n');
  assert.deepEqual([json.groups.length, json.read.failing, json.read.failingTests, json.history.rows, json.history.failingTried], [177, 592, 269, 33, 21]);
  assert.ok(lines.includes('  10       6      16     4     0     6        4/6/6           14/0/2        8  name    css-writing-modes/ch-units-vrl'), r.out);
  assert.ok(lines.includes('  13       5      21     8     1     9        3/9/9           19/0/2       30  name    css-text-decor/text-decoration-inset'), r.out);
  assert.ok(lines.includes('After rank 22 the order means little: 154 groups count 3 or fewer.'));
  // The five largest groups outside the 20 printed rows: by failing cells, then by rank.
  const largest = lines.slice(lines.indexOf('Largest groups not shown above:') + 1).slice(0, 6).map((l) => l.slice(0, l.lastIndexOf(':')));
  assert.deepEqual(largest, ['  rank 24=, counted 3, failing 6, tried 3, tests 3', '  rank 24=, counted 3, failing 6, tried 0, tests 3',
    ...Array(3).fill('  rank 56=, counted 2, failing 6, tried 0, tests 2'), '']);
  recompute(json);
});

test('C16 unknown and unmatched counts are printed when not zero, and only then', () => {
  const lines = (read, unknown, history) => unknownLines({ read: { withoutDocument: [], vetoUnknown: 0, blankUnknown: 0, ...read }, groups: [{ why: { unknown } }], history });
  assert.deepEqual(lines({}, 0, null), []);
  assert.deepEqual(lines({}, 0, { passingNow: 0, notScored: [] }), []);
  assert.deepEqual(lines({ withoutDocument: ['css/a/x\ny.html'], otherWithoutDocument: 7, excludedCells: 8, vetoUnknown: 2, blankUnknown: 3 }, 4, { passingNow: 5, notScored: [{ test: 'css/a/z.html', platform: 'ios' }] }), [
    'Failing tests without a converted document, grouped by name only: 1: css/a/x?y.html',
    'Tests without a failing cell that have no converted document: 7; "at risk" may be too low.',
    'Cells that the scorer leaves out on purpose, neither passing nor failing here: 8.',
    'Failing cells without readable rule results: 2.',
    'Failing cells for which it is unknown whether anything was drawn ("?" in the blank column): 3.',
    'Failing cells whose reason is unknown ("?" in the score/veto/both column): 4.',
    'Tried cells that pass now: 5.',
    'Tried cells not scored in this run (perhaps a renamed test): 1: css/a/z.html ios',
  ]);
  // A name cannot colour the table, break a line or turn the text round; ordinary letters stay.
  assert.equal(clean('a\u001b[31m\tb\u009bc\u202ed\u2066e\u2028f \u00e9\u65e5'), 'a?[31m?b?c?d?e?f \u00e9\u65e5');
});
