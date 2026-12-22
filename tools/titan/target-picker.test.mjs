// target-picker.test.mjs — the target picker's command line and table (tests C1-C4, C7-C9 and C13 of
// results/target-picker/DESIGN.md section 8 as amended). The page, the JSON arithmetic and the goldens are in
// target-picker-page.test.mjs. Every run here is made up, in a temp folder; the end-to-end wave is number 97.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, REPO_ROOT, UsageError } from './gate-common.mjs';
import { TRIED_HEADER } from './target-picker-read.mjs';
import { makeSynthRun } from './target-picker-testkit.mjs';
import { main, USAGE } from './target-picker.mjs';
import { renderTable, parseNote, NOTE_ENDINGS } from './target-picker-print.mjs';

const TOOL = path.join(TITAN_DIR, 'target-picker.mjs');
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'picker-cli-'));
after(() => fs.rmSync(tmp, { recursive: true, force: true }));
// A fixed environment: neither this machine's runs nor its reference pictures may reach a made-up run.
const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !k.startsWith('TITAN_')));
function run(args, script = TOOL) {
  const r = spawnSync(process.execPath, [script, ...args], { encoding: 'utf8', cwd: tmp, env, maxBuffer: 1 << 26 });
  return { code: r.status, out: r.stdout, err: r.stderr };
}
const at = (...parts) => path.join(tmp, ...parts);
const put = (file, text) => { fs.writeFileSync(at(file), text); return at(file); };
const doc = (...props) => [{ id: 'c', name: 'c', meta: { sourceTag: 'div' }, properties: props.map(([type, data]) => ({ type, data })) }];

const WAVE = 97, NAME = `wave${WAVE}-final`;                   // a wave that does not exist
const ROOT = at('all-runs');
const veto = (ssim, ...fields) => ({ ssim, wptPass: false, ...Object.fromEntries(fields.map((f) => [f, true])) });
const SECTIONS = {
  'sec-a': { tests: {
    'css/sec-a/box-001.html': { web: 0.9, ios: 0.9004, android: 0.8, doc: doc(['Contain', 'STRICT']) },
    'css/sec-a/box-002.html': { web: 0.99, ios: 0.91, android: veto(0.93, 'colorFailed'), doc: doc(['Contain', 'STRICT']) },
    'css/sec-a/lone.html': { web: 0.99, ios: 0.99, android: { ...veto(0.99, 'presenceFailed', 'coverageRatioFailed'), blankCaptureVsInkedRef: true }, notApplicableTags: ['requires-x'], doc: doc(['Color', 'RED']) },
  } },
  'sec-b': { tests: { 'css/sec-b/fine.html': { web: 0.99, ios: 0.99, android: 0.99, doc: doc(['Color', 'RED']) } } },
};
makeSynthRun(path.join(ROOT, NAME), { sections: SECTIONS });
const TRIED = put('tried.tsv', [TRIED_HEADER.join('\t'),
  `css/sec-a/box-002.html\tios\t2001-01-01\tmissed\twave ${WAVE - 1} lane L1\tdocs/plan.md:3\twrong cause`,
  `css/sec-a/box-002.html\tandroid\t2001-01-01\tmissed\twave ${WAVE - 1} lane L1\tdocs/plan.md:3\twrong cause`,
  `css/sec-a/box-002.html\tweb\t2000-12-01\theld\twave ${WAVE - 2} lane L7\tdocs/plan.md\tpasses now, so no line in the table`,
  `css/sec-b/fine.html\tweb\t2000-12-01\theld\twave ${WAVE - 2} lane L7\tdocs/plan.md\tnot built`,
  `css/sec-b/gone.html\tweb\t2000-12-01\theld\twave ${WAVE - 2} lane L7\tdocs/plan.md\tnot built`, ''].join('\n'));
const RANK = ['rank', NAME, '--runs-root', ROOT];

const HEADER = 'rank counted failing tried blank tests  web/iOS/And  score/veto/both  at risk  linked  group';
// The legend, word for word: DESIGN.md section 4 with the changes listed in notes/fix-cli-print-html.md.
const LEGEND = [
  ['rank', 'position. 8= means several groups tie for 8th'],
  ['counted', 'only for sorting, not a prediction. For each test: the most platforms that fail with scores within 0.005 of each other, not counting tried or blank ones (at least 1; 0 if every failing platform was tried). Added over the tests of the group'],
  ['failing', 'all failing cells in the group: the most a fix could win here'],
  ['tried', 'failing cells that an earlier wave aimed at and missed, held back or reverted, or that are recorded as not winnable. They add 0 to counted'],
  ['blank', 'failing cells where nothing was drawn. They get no same-score credit'],
  ['tests', 'failing tests in the group'],
  ['web/iOS/And', 'failing cells per platform'],
  ['score/veto/both', 'why cells fail: score too low / score fine but a rule fails it (a veto) / both, so two things must be fixed'],
  ['at risk', "passing cells in the group's own tests, in tests of the same name family, or in tests with similar documents (average similarity 0.60 or more; 0 = nothing rare in common). A fix might break them. Not the full risk"],
  ['linked', 'name = names that differ only by a number or letter; mixed = different names joined because their documents are alike, check these first; single = one test'],
  ['group', 'the first name family in the group (test names without their numbers); +2 means that two more families are in it'],
  ['share', 'rare features that all tests of the group have, with the number of documents that have them'],
];
const legendOf = (out) => out.split('What the columns mean:\n')[1].split('\n\n')[0].split('\n').map((l) => {
  const cut = l.indexOf('  ', 2);
  return [l.slice(2, cut), l.slice(cut).trim()];
});

test('C1 made-up wave end to end: table, JSON, page', () => {
  const r = run([...RANK, '--tried', TRIED, '--json', at('c1.json'), '--html', at('c1.html')]);
  assert.equal(r.code, 0, r.err);
  assert.equal(r.err, '');
  const note = fs.readFileSync(path.join(TITAN_DIR, 'target-picker-note.txt'), 'utf8').split('\n');
  const lines = r.out.split('\n');
  assert.deepEqual(lines.slice(0, 17), [
    `TARGET PICKER  run ${NAME}  2 of 2 planned sections, manifest of 2001-02-03, 12 cells scored, 6 failing in 3 tests, 2 groups`,
    "History: 5 tried rows read, newest 2001-01-01; this run's manifest is of 2001-02-03. If a wave closed after 2001-01-01, check that its rows were added to the tried file; this tool cannot tell.",
    '2 failing cells marked tried.',
    "A score says how close our picture is to the browser's picture (the reference); 1 = identical. A cell is one test on one platform: it passes with 0.95 or more and no rule against it.",
    'Groups are a guess from test names and similar converted documents. Open the pictures before staffing.',
    '"counted" only sorts this list. It is not a prediction. "failing" is the most a fix could win in the group.',
    note[0], note[1] || 'Groups have not been checked by eye.', '', HEADER,
    '   1       2       5     2     0     2        1/2/2            4/0/1        1  name    sec-a/box',
    '        share: nothing rare',
    `        tried: 2 cells, missed in wave ${WAVE - 1} lane L1 (docs/plan.md:3)`,
    '   2       1       1     0     1     1        0/0/1            0/1/0        2  single  sec-a/lone',
    '        share: nothing rare', '', 'What the columns mean:']);
  // The six items after the legend, in the design's order.
  assert.equal(r.out.split('\n\n').slice(3).join('\n\n'), [
    'The order means little: no group counts more than 3.',
    'Largest groups not shown above: none, every group is shown.',
    'Nothing drawn (1 test):\n  These are not claimed to share a cause.\n  css/sec-a/lone.html: Android; tags: requires-x',
    'Failed only by a rule (1 test):\n  Check first whether the rule or the picture is wrong.\n  presence = the reference shows something and our picture is nearly empty; colour = the colours differ too much; coverage = far more or far less is drawn than in the reference.\n  coverage + presence (1):\n    css/sec-a/lone.html',
    'Tried cells that pass now: 2.\nTried cells not scored in this run (perhaps a renamed test): 1: css/sec-b/gone.html web',
    'Not known to this tool: the cause, the files to change, the effort. A cell that is not marked tried means only that no record was found.\n3 of 12 pictures not found\n'
      + `Reference pictures not found: 3, looked for under ${REPO_ROOT}. Set TITAN_TREE_ROOT or --tree-root to the checkout that holds tools/wpt/refs\n`,
  ].join('\n\n'));

  const text = fs.readFileSync(at('c1.json'), 'utf8'), json = JSON.parse(text);
  assert.deepEqual(Object.keys(json), ['schema', 'run', 'partial', 'generatedAt', 'note', 'rule', 'read', 'history', 'groups', 'nothingDrawn', 'failedOnlyByRule']);
  assert.deepEqual([json.schema, json.run, json.partial, json.generatedAt], ['target-picker/1', NAME, false, '2001-02-03T04:05:06.000Z']);
  assert.deepEqual(json.rule, { alike: 0.005, damping: 40, joinAt: 0.6, rareShare: 0.1 });
  assert.deepEqual(json.read, { sectionsPlanned: 2, sectionsRead: 2, plannedFrom: 'driver.log', problems: [], scored: { web: 4, ios: 4, android: 4 },
    failing: 6, failingTests: 3, excludedCells: 0, documents: 4, withoutDocument: [], otherWithoutDocument: 0, blankUnknown: 0, vetoUnknown: 0 });
  assert.deepEqual(json.history, { file: TRIED, rows: 5, newest: '2001-01-01', failingTried: 2, passingNow: 2, notScored: [{ test: 'css/sec-b/gone.html', platform: 'web' }] });
  assert.equal(run([...RANK, '--tried', TRIED, '--json', at('c1-again.json')]).code, 0);
  assert.equal(fs.readFileSync(at('c1-again.json'), 'utf8'), text, 'the same input gave other bytes');
  assert.ok(fs.readFileSync(at('c1.html'), 'utf8').includes('<h2>rank 1: sec-a/box</h2>'));

  // --top cuts the table, never the JSON; what was cut is named.
  const one = run([...RANK, '--tried', TRIED, '--top', '1', '--json', at('c1-top.json')]);
  assert.ok(one.out.includes('Largest groups not shown above:\n  rank 2, counted 1, failing 1, tried 0, tests 1: sec-a/lone\n'), one.out);
  assert.equal(fs.readFileSync(at('c1-top.json'), 'utf8'), text);
});

test('C2 every column has a legend row', () => {
  const { out } = run([...RANK, '--no-history']);
  assert.ok(out.split('\n').includes(HEADER), 'the header line changed');
  assert.deepEqual(legendOf(out), LEGEND);
});

test('C3 every refusal: exit 2, one line, no file written', () => {
  const [good, better] = [{ web: 0.9, ios: 0.9, android: 0.9, doc: doc(['Color', 'RED']) }, { web: 0.99, ios: 0.99, android: 0.99 }];
  const one = (tests, more) => ({ 'sec-a': { tests, ...more } }), T = 'css/sec-a/x-001.html', U = 'css/sec-a/x-002.html', V = 'css/sec-a/x-003.html';
  const make = (name, spec) => makeSynthRun(at('bad-runs', name), spec);
  make('few', { log: 'sections=3\n', sections: one({ [T]: good }) });
  make('no-log', { log: null, sections: one({ [T]: good }) });
  make('hollow', { sections: { ...one({ [T]: good }), 'sec-b': { manifest: false }, 'sec-c': { manifest: {} } } });
  make('listed', { sections: one({ [T]: good }, { listed: [T, U] }) });
  make('short', { sections: one({ [T]: good, [U]: good }, { captures: { ios: 1 } }) });
  make('no-ios', { sections: one({ [T]: { ...good, ios: undefined } }) });
  make('uneven', { sections: one({ [T]: good, [U]: { ...good, ios: undefined }, [V]: { ...good, ios: undefined } }) });
  make('no-diffs', { sections: one({ [T]: { ...good, browserRef: {} } }) });
  make('no-docs', { sections: one({ [T]: { ...good, doc: undefined } }) });
  make('empty', { sections: {} });
  make('unscored', { sections: one({ [T]: { web: { scoreExcluded: true }, ios: { scoreExcluded: true }, android: { scoreExcluded: true } } }) });
  make('twice', { sections: { ...one({ [T]: good }), 'sec-b': { tests: { [T]: better } } } });
  const head = TRIED_HEADER.join('\t'), rowOf = (...f) => put(`tried-${f.length}-${f[3]}.tsv`, `${head}\n${f.join('\t')}\n`);
  const [headless, short, kind] = [put('headless.tsv', 'x\n'), rowOf(T, 'ios', '2001-01-01', 'missed'), rowOf(T, 'ios', '2001-01-01', 'lost', 'a', 'b', 'c')];
  const names = put('names.txt', '\n'), alien = put('alien.json', '{"schema":"other/1"}'), notJson = put('not.json', 'x');
  fs.symlinkSync(TRIED, at('link.json'));
  fs.linkSync(put('hard-a.json', 'x'), at('hard-b.json'));
  const inRun = path.join(ROOT, NAME, 'o.json');
  const locked = put('locked.json', 'x');
  fs.chmodSync(locked, 0o444);
  const J = ['--json', at('refused.json')], H = ['--html', at('refused.html')], no = '--no-history', roots = ['--runs-root', at('bad-runs')];
  const okRun = (...more) => [...RANK, ...more], bad = (id, ...more) => ['rank', id, ...roots, no, ...more];
  const history = 'say --tried <file> or --no-history (exactly one): without history, lanes that already failed return to the top';
  const top = (x) => `--top must be a whole number from 1 up, got "${x}"`, plan = 'target-picker reads no plan: --exp / --wave are not accepted';
  const REPAIR = '; repair the run, or pass --partial to rank what is there';
  const incomplete = [                                         // each is allowed by --partial, so refused only without it
    ['few', '1 of 3 planned section folders exist: --partial ranks what is there'],
    ['no-log', 'no gate-driver/driver.log, so the planned sections are unknown: pass --sections <file> or --partial'],
    ['hollow', 'incomplete sections: sec-b (no manifest), sec-c (no wpt.results)' + REPAIR],
    ['listed', `results do not match tests.list: sec-a (1 of 2 listed tests have no result, first ${U}); short captures: sec-a web 1/2, sec-a ios 1/2, sec-a android 1/2${REPAIR}`],
    ['short', `short captures: sec-a ios 1/2${REPAIR}`], ['no-ios', `no scored cells on ios${REPAIR}`],
    ['uneven', `cells without a score: sec-a (ios 2 of 3, first ${U}); uneven sections: sec-a web 3 / ios 1 / android 3${REPAIR}`],
  ];
  const cases = [
    [J, 'no subcommand (rank | backtest | forward)'], [['pick', NAME, ...J], 'unknown subcommand "pick" (rank | backtest | forward)'],
    [['rank', no, ...J], 'rank takes exactly one <run>, got 0'], [['rank', NAME, NAME, no, ...J], 'rank takes exactly one <run>, got 2'],
    [okRun(no, '--topp', '3', ...J), /unknown flag "--topp"/], [okRun(no, no, ...J), '--no-history given twice'],
    [okRun(no, '--partial', '--partial'), '--partial given twice'], [okRun(...J, no, '--top'), '--top given without a value'],
    [okRun(no, '--exp', 'p.json', ...J), plan], [['rank', NAME, no, '--wave', '97', ...J], plan],
    [okRun(...J), history], [okRun(no, '--tried', TRIED, ...J), history],
    ...['0', '-3', '2.5', 'ten', ''].map((x) => [okRun(no, '--top', x, ...J), top(x)]),
    [['rank', TRIED, no, ...J], `${TRIED} is a file: rank reads a run folder; a cell table cannot show that its run was complete`],
    [['rank', 'no-such-run', ...roots, no, ...J], /no run dir with sections\/ for "no-such-run" .*; set TITAN_RUNS_ROOT or --runs-root to the folder that holds it$/],
    ...incomplete.map(([id, why]) => [bad(id, ...J, ...H), `${id}: ${why}`]),
    ...[[], ['--partial']].flatMap((p) => [
      [bad('empty', ...p, ...J), 'empty: 0 scored cells in 0 sections: nothing was read, so nothing can be ranked'],
      [bad('unscored', ...p, ...J), 'unscored: 0 scored cells in 1 sections: nothing was read, so nothing can be ranked'],
      [bad('no-diffs', ...p, ...J), 'no-diffs: another layout: no result has browserRef.diffs'],
      [bad('no-docs', ...p, ...J), 'no-docs: another layout: no failing test has a document in per-test-ir'],
      [bad('twice', ...p, ...J), `twice: test ${T} is in two section folders (sec-a, sec-b)`],
      [okRun('--tried', at('none.tsv'), ...p, ...J), `--tried ${at('none.tsv')}: cannot read; the list is tools/titan/target-picker-tried.tsv`],
      [okRun('--tried', headless, ...p, ...J), `--tried ${headless}: first line is not the header; it must be ${TRIED_HEADER.join(', ')}, tab-separated`],
      [okRun('--tried', short, ...p, ...J), `--tried ${short}: line 2: 4 fields, want 7`],
      [okRun('--tried', kind, ...p, ...J), `--tried ${kind}: line 2: kind "lost" is not one of missed, reverted, held, wall`],
      ...[names, at('none.txt')].map((f) => [okRun(no, '--sections', f, ...p, ...J), `--sections ${f}: no section names`]),
      // Each output is checked under its own flag, and before the other one is written.
      ...[['--json', H], ['--html', J]].flatMap(([flag, other]) => [
        [at('no-dir', 'o'), 'no such directory'], [at('link.json'), 'is a symbolic link (it may point into a run)'], [tmp, 'is a directory'],
        [at('hard-b.json'), 'has other hard links (it may be a file of a run)'], [inRun, 'is inside the run dir'], [TRIED, `is an input of this command (${TRIED})`],
      ].map(([file, why]) => [okRun('--tried', TRIED, ...p, ...other, flag, file), `${flag} ${file}: ${why}`])),
    ]),
    // The superuser may write anywhere, so this one case says nothing when run as root.
    ...(process.getuid?.() === 0 ? [] : [[okRun(no, ...H, '--json', locked), `--json ${locked}: not writable`]]),
    [okRun(no, ...J, '--html', J[1]), `--html ${J[1]}: is the --json file too (letter case does not tell files apart)`],
    [['backtest', ...J], 'backtest takes exactly one <history.json>, got 0'], [['backtest', alien, '--top', '3', ...J], /unknown flag "--top"/],
    [['backtest', alien, ...J], `${alien}: not a target-picker-history/1 file: schema is "other/1"; the saved one is tools/titan/fixtures/target-picker/history.json`],
    [['backtest', notJson, ...J], /not\.json: not a target-picker-history\/1 file: /], [['backtest', at('none.json'), ...J], /none\.json: not a target-picker-history\/1 file: /],
    [['backtest', alien, '--json', alien], `--json ${alien}: is an input of this command (${alien})`],
  ];
  const files = () => fs.readdirSync(tmp, { recursive: true }).sort(), before = files(), tried = fs.readFileSync(TRIED, 'utf8');
  for (const [args, message] of cases) {
    const r = run(args), shown = args.join(' ');
    assert.deepEqual([r.code, r.out], [2, ''], `${shown}: ${r.err}`);
    const [usage, line, ...rest] = r.err.split('\n');
    assert.deepEqual([usage, line.slice(0, 12), rest], [USAGE, '  REFUSED — ', ['']], `${shown}: ${r.err}`);
    if (typeof message === 'string') assert.equal(line.slice(12), message, shown); else assert.match(line, message, shown);
  }
  assert.deepEqual(files(), before, 'a refusal wrote a file');
  assert.equal(fs.readFileSync(TRIED, 'utf8'), tried, 'a refusal changed an input');
  assert.equal(fs.readFileSync(alien, 'utf8'), '{"schema":"other/1"}');
  for (const [id] of incomplete) assert.equal(run(bad(id, '--partial')).code, 0, `${id} with --partial`);
});

test('C4 nothing to pick only on a complete run; PARTIAL wording otherwise', () => {
  makeSynthRun(path.join(ROOT, 'prev'), { sections: { 'sec-b': SECTIONS['sec-b'] } });
  makeSynthRun(path.join(ROOT, 'cur'), { log: 'sections=2\n', generatedAt: null, sections: { 'sec-b': SECTIONS['sec-b'] } });
  const whole = run(['rank', 'prev', '--runs-root', ROOT, '--no-history', '--partial']);
  assert.equal(whole.code, 0, whole.err);
  assert.ok(whole.out.includes('\nNothing to pick: all 3 scored cells pass, in 1 of 1 planned sections on three platforms.\n'), whole.out);
  assert.ok(!whole.out.includes('PARTIAL') && !whole.out.includes(HEADER));
  const part = run(['rank', 'cur', '--runs-root', ROOT, '--no-history', '--partial', '--html', at('c4.html')]);
  assert.equal(part.code, 0, part.err);
  assert.deepEqual(part.out.split('\n').slice(0, 2), ['PARTIAL: 1 of 2 planned section folders exist',
    'TARGET PICKER  run cur  1 of 2 planned sections with results (unplanned ones are not in this number), manifest date unknown, 3 cells scored, 0 failing in 0 tests, 0 groups']);
  const words = 'No failing cell among the 3 that were read, but the run is PARTIAL: this says nothing about the rest.';
  assert.ok(part.out.includes(`\n${words}\n`) && !part.out.includes('Nothing to pick'), part.out);
  const page = fs.readFileSync(at('c4.html'), 'utf8');
  assert.ok(page.includes(words) && page.indexOf('<p>PARTIAL: ') < page.indexOf('<p>TARGET PICKER') && page.includes('<p>PARTIAL: '));
  // Several reasons are joined in one line, and a run without a log has no planned number to show.
  makeSynthRun(path.join(ROOT, 'synth-open'), { log: null, sections: { ...SECTIONS, 'sec-c': { manifest: false } } });
  const open = run(['rank', 'synth-open', '--runs-root', ROOT, '--no-history', '--partial']).out.split('\n');
  assert.equal(open[0], 'PARTIAL: no gate-driver/driver.log, so the planned sections are unknown; incomplete sections: sec-c (no manifest)');
  assert.ok(open[1].startsWith('TARGET PICKER  run synth-open  2 sections, planned number unknown, '), open[1]);
});

test('C7 history is required; --no-history says so in every output', () => {
  const none = run([...RANK, '--json', at('c7-none.json')]);
  assert.equal(none.code, 2);
  assert.ok(!fs.existsSync(at('c7-none.json')));
  const r = run([...RANK, '--no-history', '--json', at('c7.json'), '--html', at('c7.html')]);
  assert.equal(r.code, 0, r.err);
  assert.ok(r.out.split('\n')[1].startsWith('HISTORY NOT READ'), r.out);
  assert.ok(!r.out.includes('tried rows read'));
  assert.equal(JSON.parse(fs.readFileSync(at('c7.json'), 'utf8')).history, null);
  const said = [...fs.readFileSync(at('c7.html'), 'utf8').matchAll(/<p>([^<]*)<\/p>/g)].map((m) => m[1]);
  assert.ok(said[1].startsWith('HISTORY NOT READ'), said[1]);
});

test('C8 started through a symlink without arguments: exit 2 and usage', () => {
  fs.symlinkSync(TOOL, at('picker-link.mjs'));
  const r = run([], at('picker-link.mjs'));
  assert.deepEqual([r.code, r.out, r.err], [2, '', `${USAGE}\n  REFUSED — no subcommand (rank | backtest | forward)\n`]);
});

test('C9 more than 64 KB to a slow reader arrives whole', () => {
  // process.exit() would drop what is still queued for the pipe; only a real pipeline with a sleeping reader shows it.
  const tests = Object.fromEntries(Array.from({ length: 700 }, (_, i) => [`css/sec-a/${'long-name-'.repeat(12)}${i}.html`,
    { web: veto(0.99, 'colorFailed'), ios: 0.99, android: 0.99, doc: i ? undefined : doc(['Color', 'RED']) }]));
  makeSynthRun(path.join(ROOT, 'big'), { sections: { 'sec-a': { tests } } });
  const direct = run(['rank', 'big', '--runs-root', ROOT, '--no-history']);
  assert.equal(direct.code, 0, direct.err);
  assert.ok(direct.out.length > 80000, `table too small to test the pipe: ${direct.out.length}`);
  const r = spawnSync('bash', ['-c', '"$T_NODE" "$T_TOOL" rank big --runs-root "$T_ROOT" --no-history | (sleep 1; cat > "$T_GOT"); exit "${PIPESTATUS[0]}"'],
    { encoding: 'utf8', cwd: tmp, env: { ...env, T_NODE: process.execPath, T_TOOL: TOOL, T_ROOT: ROOT, T_GOT: at('piped.txt') } });
  assert.equal(r.status, 0, r.stderr);
  assert.equal(fs.readFileSync(at('piped.txt'), 'utf8'), direct.out);
});

test('C14 the note file: only the two texts, and a well-formed second line, are accepted', () => {
  const line = (ending) => `Backtest on waves 1-22: ${ending}`;
  for (const [name, ending] of Object.entries(NOTE_ENDINGS)) {
    assert.deepEqual(parseNote(`${line(ending)}\n`), { note: line(ending), eyeLine: null, from: 1, to: 22, better: name === 'better' });
  }
  const eye = 'Groups were checked from their pictures by reviewer agents: 8 of 15 held.', file = put('note-eye.txt', `${line(NOTE_ENDINGS.better)}\n${eye}\n`);
  assert.equal(parseNote(fs.readFileSync(file, 'utf8')).eyeLine, eye);
  const args = [...RANK, '--no-history', '--json', at('c14.json')];
  const first = 'target-picker-note.txt: not one of the two allowed notes';
  const second = 'target-picker-note.txt: line 2 is not "Groups were checked from their pictures by reviewer agents: <n> of 15 held."';
  const bad = [[null, first], ['', first], [`${line('the order is good.')}\n`, first], [`${line(NOTE_ENDINGS.better)} Trust it.\n`, first],
    [`Backtest on waves x-3: ${NOTE_ENDINGS.better}\n`, first], [`${line(NOTE_ENDINGS.better)}\n${eye}\nmore\n`, first],
    ...['16', '08', '-1', 'all'].map((n) => [`${line(NOTE_ENDINGS.better)}\nGroups were checked from their pictures by reviewer agents: ${n} of 15 held.\n`, second])];
  bad.forEach(([text, message], i) => {
    const noteFile = text === null ? at('no-such-note.txt') : put(`note-${i}.txt`, text);
    // In this process, because no flag can name another note file. main() throws before it prints or writes.
    assert.throws(() => main(args, { noteFile }), (err) => err instanceof UsageError && err.message === message, String(text));
    assert.ok(!fs.existsSync(at('c14.json')), `written with note ${JSON.stringify(text)}`);
  });
});

test('C15 the eye-check line of the note file replaces the "not checked" line', () => {
  const read = { sectionsPlanned: 1, sectionsRead: 1, plannedFrom: 'driver.log', problems: [], scored: { web: 1, ios: 1, android: 1 }, failing: 0, failingTests: 0, documents: 1, withoutDocument: [], blankUnknown: 0, vetoUnknown: 0 };
  const result = { run: 'x', partial: false, generatedAt: null, read, history: null, groups: [], nothingDrawn: [], failedOnlyByRule: [], reasons: [] };
  const eyeLine = 'Groups were checked from their pictures by reviewer agents: 8 of 15 held.', not = 'Groups have not been checked by eye.';
  const checked = renderTable(result, { top: 20, note: 'N', eyeLine }), unchecked = renderTable(result, { top: 20, note: 'N', eyeLine: null });
  assert.ok(checked.includes(`\nN\n${eyeLine}\n`) && !checked.includes(not), checked);
  assert.ok(unchecked.includes(`\nN\n${not}\n`), unchecked);
});
