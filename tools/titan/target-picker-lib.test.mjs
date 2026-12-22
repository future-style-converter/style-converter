// Tests for target-picker-lib.mjs (results/target-picker/DESIGN.md section 8, L1 to L13, plus L14 to L16 for
// the parts of the output that section names without a test: why a cell fails, history counts, labels).
// Everything is made up in memory, so the file runs whole in every environment and skips nothing.
import test from 'node:test';
import assert from 'node:assert/strict';
import { familyOf, traitsOf, traitStats, groupTests, countedOf, rankGroups, RULE } from './target-picker-lib.mjs';

// ── builders ────────────────────────────────────────────────────────────────────────────────────────────
const key = (name) => `css/${name}.html`;
// A corpus of `size` documents around the given ones: { name: [traits] }. `common` traits are in half of it.
function corpus(docs, { size = 1000, common = [] } = {}) {
  const traits = new Map(Object.entries(docs).map(([name, list]) => [key(name), new Set(list)]));
  for (let i = traits.size; i < size; i++) traits.set(key(`filler/f${i}`), new Set(i % 2 ? common : []));
  return { traits, stats: traitStats(traits) };
}
const some = (prefix, n) => Array.from({ length: n }, (_, i) => `${prefix}${i}`);
const names = (groups) => groups.map((g) => g.map((k) => k.slice('css/'.length, -'.html'.length)));
// A cell; it passes only when asked to, whatever its score, because `pass` is the scorer's verdict.
const cell = (ssim, more = {}) => ({ ssim, pass: false, vetoes: [], blank: false, ...more });
const pass = (ssim = 0.99) => cell(ssim, { pass: true });
const three = (web, ios, android) => ({ web, ios, android });
const scored = (rows, notes = {}) => new Map(Object.entries(rows).map(([n, cells]) => [key(n), { cells, tags: [], lossyReasons: [], ...notes[n] }]));
const triedRow = (name, platform, more = {}) => ({
  test: key(name), platform, date: '2026-01-02', kind: 'missed', attempt: 'lane A', source: 'notes.md', reason: 'missed', ...more,
});
const rank = (rows, triedRows = [], docs = {}, options) => rankGroups({ tests: scored(rows), triedRows, ...corpus(docs, options) });
const never = () => false;
// Two documents sharing one trait, in a corpus of this size, are 0.59998 alike (just under the 0.60 limit, though
// it rounds to 0.6000) and 0.60001 alike. Typed as numbers, not derived from RULE, so that they pin the limit.
const JUST_UNDER = 4623, JUST_OVER = 4625;

// ── L1-L2: names and traits ─────────────────────────────────────────────────────────────────────────────
test('family: -001, -02a, 1, -a, .tentative; -003-nested and .optional kept', () => {
  const want = {
    'css/a/borders-001.html': 'a/borders',
    'css/a/b/borders-02a.html': 'a/b/borders',
    'css/a/borders1.html': 'a/borders',
    'css/a/borders_7.xht': 'a/borders',
    'css/a/borders-a.html': 'a/borders',
    'css/a/borders-032.tentative.html': 'a/borders',
    'css/a/borders-003-nested.html': 'a/borders-003-nested',
    'css/a/x-vertical.optional.html': 'a/x-vertical.optional',
    'css/a/borders-1-2.html': 'a/borders-1-2',      // what is left would end in a digit
    'css/a/borders--1.html': 'a/borders--1',        // ... or in a dash
    'css/a/001.html': 'a/001',                      // ... or be empty
    'css/a-001/plain.html': 'a-001/plain',          // folders are never shortened
    'css/a/borders-B.html': 'a/borders-B',          // only a lowercase letter is a variant
    'css/a/borders-01ab.html': 'a/borders-01ab',    // one letter after the digits, not two
    'css/a/borders-01A.html': 'a/borders-01A',      // ... and a lowercase one
    'css/a/borders-ab.html': 'a/borders-ab',        // a variant is one letter, not two
    'css/a/borders_a.html': 'a/borders_a',          // ... after a dash; only a number may follow "_"
  };
  assert.deepEqual(Object.fromEntries(Object.keys(want).map((k) => [k, familyOf(k)])), want);
});

test('traits: nested keywords, no ids, names, text or numbers', () => {
  const traits = traitsOf([
    { id: 'idword', name: 'nameword', text: 'textword', meta: { sourceTag: 'p', role: 'ws-after' },
      properties: [
        { type: 'Color', data: { srgb: { r: 0, g: 1 }, original: 'hot-pink' } },
        { type: 'Grid', data: { rows: [{ value: { keyword: 'min_content 2' } }], dense: true } },
        { type: 'Position', data: 'RELATIVE' },
        { type: 'Content', data: ['x'.repeat(32), 'y'.repeat(33), '2fr', 'a(b)', '', 'é'] },
      ] },
    { id: 'second', properties: [{ type: 'Position', data: 'relative' }] },
    { id: 'bare' },
  ]);
  assert.deepEqual([...traits].sort(), [
    `Content=${'X'.repeat(32)}`, 'Color=HOT-PINK', 'Grid=MIN_CONTENT 2', 'Position=RELATIVE',
    'has Color', 'has Content', 'has Grid', 'has Position', 'role ws-after', 'tag p',
  ].sort());
});

// ── L3-L6: grouping ─────────────────────────────────────────────────────────────────────────────────────
test('a rare shared trait joins two families across sections; a common one does not', () => {
  const rare = some('rare', 3), common = some('common', 3);
  const { traits, stats } = corpus({ 'a/one': rare, 'b/two': rare, 'c/three': common, 'd/four': common }, { common });
  const keys = ['a/one', 'b/two', 'c/three', 'd/four'].map(key);
  assert.deepEqual(names(groupTests(keys, traits, stats)), [['a/one', 'b/two'], ['c/three'], ['d/four']]);
  // A trait on one document only weighs 0: however many of its own a document has, the shared ones still join it.
  const own = corpus({ 'a/one': [...rare, ...some('mine', 5)], 'b/two': [...rare, ...some('yours', 5)] });
  assert.deepEqual(names(groupTests(keys.slice(0, 2), own.traits, own.stats)), [['a/one', 'b/two']]);
  // The families interleave: the joined group is listed by test name, not family after family.
  const mixed = corpus({ 'a/p-1': rare, 'a/p-2-long': rare, 'a/p-3': rare });
  assert.deepEqual(names(groupTests(['a/p-1', 'a/p-2-long', 'a/p-3'].map(key), mixed.traits, mixed.stats)), [['a/p-1', 'a/p-2-long', 'a/p-3']]);
  // The limit is 0.60, on the unrounded number.
  const groupsAt = (size) => {
    const c = corpus({ 'a/one': ['rare'], 'b/two': ['rare'] }, { size });
    return groupTests(keys.slice(0, 2), c.traits, c.stats).length;
  };
  assert.deepEqual([groupsAt(JUST_UNDER), groupsAt(JUST_OVER)], [2, 1]);
});

test('near-empty documents stay apart', () => {
  // Identical, and the one trait is as rare as a shared trait can be: only the damping keeps them apart.
  const { traits, stats } = corpus({ 'a/one': ['rare'], 'b/two': ['rare'] });
  const keys = ['a/one', 'b/two', 'c/no-document', 'd/no-document-either'].map(key);
  assert.deepEqual(names(groupTests(keys, traits, stats)), [['a/one'], ['b/two'], ['c/no-document'], ['d/no-document-either']]);
});

test('average linkage, not best pair', () => {
  // one~two and two~three are equally alike (0.66), one and three share nothing. The tie goes to the pair that
  // sorts lowest; then three is 0.66 from two but 0.33 from the group, so it stays out.
  const left = some('left', 8), right = some('right', 8);
  const { traits, stats } = corpus({ 'a/one': left, 'b/two': [...left, ...right], 'c/three': right });
  assert.deepEqual(names(groupTests(['a/one', 'b/two', 'c/three'].map(key), traits, stats)), [['a/one', 'b/two'], ['c/three']]);
  // The same tie with uneven weights: added in another order they differ in the last bit, in favour of two~three.
  const uneven = corpus({ 'a/one': left, 'b/two': [...left, ...right], 'c/three': right, 'z/l': left.slice(0, 5), 'z/r': right.slice(3) });
  assert.deepEqual(names(groupTests(['a/one', 'b/two', 'c/three'].map(key), uneven.traits, uneven.stats)), [['a/one', 'b/two'], ['c/three']]);
});

test('every failing test is in exactly one group; input order does not matter', () => {
  const rare = some('rare', 6);
  const docs = { 'a/x-001': rare, 'a/x-002': rare, 'a/m': rare, 'b/y-001': ['p'], 'b/y-002': [], 'c/z': some('left', 8), 'd/w': ['p'] };
  const bad = three(cell(0.9), cell(0.8), pass());
  const rows = { ...Object.fromEntries(Object.keys(docs).map((n) => [n, bad])), 'e/fine': three(pass(), pass(), pass()) };
  const history = [triedRow('a/m', 'ios'), triedRow('a/m', 'ios', { attempt: 'lane B' }), triedRow('d/w', 'web')];
  const { traits, stats } = corpus(docs);
  const first = JSON.stringify(rankGroups({ tests: scored(rows), traits, stats, triedRows: history }));
  const keys = Object.keys(docs).map(key);
  const grouped = names(groupTests(keys, traits, stats));
  assert.deepEqual(grouped, [['a/m', 'a/x-001', 'a/x-002'], ['b/y-001', 'b/y-002'], ['c/z'], ['d/w']]);
  for (let turn = 1; turn < keys.length; turn++) {
    const turned = (list) => [...list.slice(turn), ...list.slice(0, turn)].reverse();
    assert.deepEqual(names(groupTests(turned(keys), traits, stats)), grouped, `turn ${turn}`);
    const otherTraits = new Map(turned([...traits]).map(([k, set]) => [k, new Set([...set].reverse())]));
    const again = rankGroups({ tests: new Map(turned([...scored(rows)])), traits: otherTraits,
      stats: traitStats(otherTraits), triedRows: turned(history) });
    assert.equal(JSON.stringify(again), first, `turn ${turn}`);
  }
  const listed = JSON.parse(first).groups.flatMap((g) => g.tests.map((t) => t.test));
  assert.deepEqual(listed.sort(), keys.sort());
});

// ── L7-L11: the sorting number and the order ────────────────────────────────────────────────────────────
test('counted: 0.0050 counts, 0.0051 does not; a middle score does not bridge', () => {
  const counted = (...scores) => countedOf(three(...scores.map((s) => (s === null ? undefined : cell(s)))), never);
  assert.equal(counted(null, 0.9, 0.905), 2);
  assert.equal(counted(null, 0.8717, 0.8767), 2);             // as floats this difference is above 0.005
  assert.equal(counted(null, 0.9, 0.9051), 1);
  assert.equal(counted(0.9, 0.904, 0.908), 2);                // both steps fit, the whole does not
  assert.equal(counted(0.9, 0.9025, 0.905), 3);
  assert.equal(countedOf(three(pass(0.9), cell(0.9), pass(0.9)), never), 1);    // passing cells are not in it
});

test('tried cells add 0 and stay in failing', () => {
  const rows = { 'a/x-1': three(pass(), cell(0.9), cell(0.9)), 'a/x-2': three(cell(0.9), cell(0.9), cell(0.9)) };
  const [g] = rank(rows, [triedRow('a/x-1', 'ios'), triedRow('a/x-1', 'android'), triedRow('a/x-2', 'web'),
    triedRow('a/x-2', 'web', { attempt: 'lane B' })]).groups;
  assert.deepEqual(g.tests.map((t) => t.counted), [0, 2]);
  assert.deepEqual([g.counted, g.failing, g.tried], [2, 5, 3]);                 // a cell tried twice is one cell
});

test('blank cells get no same-score credit, but an untried test counts 1', () => {
  const blank = (s) => cell(s, { blank: true });
  assert.equal(countedOf(three(blank(0.9925), blank(0.9925), blank(0.9925)), never), 1);
  assert.equal(countedOf(three(blank(0.99), cell(0.99), cell(0.99)), never), 2);
  assert.equal(countedOf(three(blank(0.99), blank(0.99), cell(0.99)), (p) => p === 'android'), 1);
  assert.equal(countedOf(three(blank(0.99), blank(0.99), blank(0.99)), () => true), 0);
  // Unknown is not "blank": the cell keeps its credit (the past cell tables carry no such field).
  assert.equal(countedOf(three(pass(), cell(0.9, { blank: null }), cell(0.9, { blank: null })), never), 2);
});

test('worked examples A and B give 6/16/4 and 5/21/8 from their literal scores', () => {
  const rowsOf = (family, table) => Object.fromEntries(table.map(([n, web, ios, android]) => [`${family}-${n}`,
    three(web === null ? pass() : cell(web), cell(ios), android === 0 ? cell(0, { blank: true }) : cell(android))]));
  const bothPhones = (family, ns) => ns.flatMap((n) => ['ios', 'android'].map((p) => triedRow(`${family}-${n}`, p)));
  const A = 'css-writing-modes/ch-units-vrl', B = 'css-text-decor/text-decoration-inset';
  const rows = {
    ...rowsOf(A, [['001', 0.9254, 0.8771, 0.8744], ['002', 0.9254, 0.8771, 0.8744], ['005', null, 0.9420, 0.9347],
      ['006', null, 0.9420, 0.9347], ['007', 0.9170, 0.9110, 0.9034], ['008', 0.9170, 0.9110, 0.9034]]),
    ...rowsOf(B, [['005', null, 0.8995, 0.9000], ['006', null, 0.8987, 0.8993], ['007', null, 0.8732, 0.8579],
      ['008', null, 0.8762, 0.8637], ['011', null, 0.6999, 0.6852], ['012', 0.9405, 0.8932, 0.8810],
      ['013', 0.9417, 0.8968, 0.9162], ['014', null, 0.9238, 0.9230], ['025', 0.4413, 0.4315, 0]]),
  };
  const row = (g) => [g.name, g.counted, g.failing, g.tried, g.blank, g.tests.map((t) => t.counted).join('')];
  const history = [...bothPhones(A, ['005', '006']), ...bothPhones(B, ['005', '006', '011', '014'])];
  assert.deepEqual(rank(rows, history).groups.map(row), [[A, 6, 16, 4, 0, '220011'], [B, 5, 21, 8, 1, '001101101']]);
  assert.equal(rank(rows, null).groups.find((g) => g.name === B).counted, 12);  // without history
});

test('order and ties: counted, failing, name', () => {
  const same = three(cell(0.9), cell(0.9), cell(0.9)), apart = three(cell(0.9), cell(0.8), cell(0.7));
  const phones = three(pass(), cell(0.9), cell(0.9)), one = three(cell(0.9), pass(), pass());
  const { groups } = rank({
    'a/one': one, 'b/phones': phones, 'c/apart-1': apart, 'c/apart-2': apart, 'd/same': same, 'Z/phones': phones,
  });
  assert.deepEqual(groups.map((g) => [g.rank, g.tied, g.name, g.counted, g.failing]), [
    [1, false, 'd/same', 3, 3],
    [2, false, 'c/apart', 2, 6],
    [3, true, 'Z/phones', 2, 2],                              // code units: capitals first, on every machine
    [3, true, 'b/phones', 2, 2],
    [5, false, 'a/one', 1, 1],
  ]);
});

// ── L12-L16: what is kept apart, and what is shown beside a group ───────────────────────────────────────
test('a wrong-text test and a blank test with near-equal scores are not joined', () => {
  const setter = 'css-counter-styles/cssom/cssom-prefix-suffix-setter';
  const shadow = 'css-counter-styles/counter-style-at-rule/access-from-shadow-dom';
  const veto = (s, more) => cell(s, { vetoes: ['colorFailed'], ...more });
  const blank = veto(0.9925, { blank: true }), wrong = veto(0.9925);
  const { groups } = rank({ [setter]: three(wrong, wrong, wrong), [shadow]: three(blank, blank, blank) }, [],
    { [setter]: some('text', 6), [shadow]: some('shadow', 6) });
  assert.deepEqual(groups.map((g) => [g.name, g.linkedBy, g.counted]), [[setter, 'single', 3], [shadow, 'single', 1]]);
});

test('at risk: own tests, family, similar documents; passing cells only', () => {
  const rare = some('rare', 6);
  const rows = {
    'a/x-1': three(pass(0.97), cell(0.9), cell(0.9)),         // the group's own test: one passing cell
    'a/x-2': three(pass(0.98), pass(0.98), pass(0.98)),       // same family, no document
    'b/twin': three(pass(0.96), pass(0.96), cell(0.5)),       // similar document, and failing itself on Android
    'c/other': three(pass(), pass(), pass()),                 // unrelated
  };
  const { groups } = rank(rows, [], { 'a/x-1': rare, 'b/twin': some('twin', 4), 'c/other': some('else', 3), 'd/n': some('twin', 4) });
  assert.deepEqual(groups.find((g) => g.name === 'a/x').atRisk, { cells: 4, tests: [
    { test: key('a/x-1'), similarity: null, cells: { web: 0.97 } },
    { test: key('a/x-2'), similarity: null, cells: { web: 0.98, ios: 0.98, android: 0.98 } },
  ] });
  // A passing test with a similar document is at risk too, with its similarity and only its passing cells.
  const near = rank({ 'a/x-1': rows['a/x-1'], 'b/twin': three(pass(0.96), pass(0.95), undefined), 'c/other': rows['c/other'] },
    [], { 'a/x-1': rare, 'b/twin': rare, 'c/other': some('else', 3) }).groups[0].atRisk;
  const weight = Math.log(1000 / 2) ** 2 * rare.length;
  assert.equal(near.cells, 3);
  assert.deepEqual(near.tests[1], { test: key('b/twin'), cells: { web: 0.96, ios: 0.95 },
    similarity: Math.round((weight / (weight + RULE.damping)) * 10000) / 10000 });
  // The same 0.60 limit as for joining, on the unrounded number.
  const riskAt = (size) => rank({ 'a/x-1': rows['a/x-1'], 'b/twin': three(pass(), pass(), pass()) }, [],
    { 'a/x-1': ['rare'], 'b/twin': ['rare'] }, { size }).groups[0].atRisk.tests.map((t) => t.test);
  assert.deepEqual(riskAt(JUST_UNDER), [key('a/x-1')]);
  assert.deepEqual(riskAt(JUST_OVER), [key('a/x-1'), key('b/twin')]);
});

test('why a cell fails: score, veto, both; an unread or unnamed rule is unknown', () => {
  const v = (s, vetoes, more) => cell(s, { vetoes, ...more });
  const notes = { 'a/x-3': { tags: ['requires-shadow-dom'], lossyReasons: ['slot'] } };
  const result = rankGroups({ triedRows: [], ...corpus({}), tests: scored({
    'a/x-1': three(v(0.9499, []), v(0.95, ['colorFailed']), v(0.9, ['presenceFailed'])),
    'a/x-2': three(v(0.95, []), v(0.9, null), v(0.99, null)),
    // Web is flagged blank but passes: only a FAILING cell belongs in the nothing-drawn list and the blank count.
    'a/x-3': three(cell(0.99, { pass: true, blank: true }), v(0.99, ['presenceFailed']), v(0.98, ['coverageRatioFailed', 'colorFailed'], { blank: true })),
    'b/bar': three(v(0.95, ['colorFailed']), pass(), pass()),             // exactly on the bar: the score is fine
    'b/under': three(v(0.9499, ['colorFailed']), v(0.99, ['colorFailed']), pass()),     // one cell is too low as well
  }, notes) });
  assert.deepEqual(result.groups[0].why, { score: 1, veto: 3, both: 1, unknown: 3 });
  assert.deepEqual(result.failedOnlyByRule, [
    { test: key('a/x-3'), vetoes: ['colorFailed', 'coverageRatioFailed', 'presenceFailed'] },
    { test: key('b/bar'), vetoes: ['colorFailed'] }]);
  assert.deepEqual(result.nothingDrawn, [{ test: key('a/x-3'), platforms: ['android'], tags: ['requires-shadow-dom'] }]);
  const { tags, lossyReasons, cells } = result.groups[0].tests[2];
  assert.deepEqual({ tags, lossyReasons }, notes['a/x-3']);
  assert.deepEqual(cells.android, { ssim: 0.98, pass: false, vetoes: ['coverageRatioFailed', 'colorFailed'], blank: true, tried: [] });
  assert.equal(result.groups[0].blank, 1);
  // Failing cells per platform: a blank one is a failing one, a passing one is not.
  assert.deepEqual(result.groups.map((g) => [g.name, g.platforms]), [
    ['a/x', { web: 2, ios: 3, android: 3 }], ['b/under', { web: 1, ios: 1, android: 0 }], ['b/bar', { web: 1, ios: 0, android: 0 }]]);
  assert.equal(rank({ 'b/y': three(v(0.96, null), v(0.96, ['colorFailed']), pass()) }).failedOnlyByRule[0].vetoes, null);
});

test('history: distinct cells failing, passing now and not scored; none without a history', () => {
  const rows = { 'a/x': three(pass(), cell(0.9), undefined) };
  const old = triedRow('a/x', 'ios'), later = triedRow('a/x', 'ios', { date: '2026-02-01', attempt: 'an earlier letter', kind: 'held' });
  const history = [triedRow('z/gone', 'web'), later, triedRow('a/x', 'web'), triedRow('a/x', 'android'), old,
    ...['android', 'web', 'ios'].map((p) => triedRow('a/renamed', p))];
  const result = rank(rows, history);                         // listed by test, then web, iOS, Android
  assert.deepEqual(result.history, { failingTried: 1, passingNow: 1,
    notScored: [...['web', 'ios', 'android'].map((platform) => ({ test: key('a/renamed'), platform })),
      { test: key('a/x'), platform: 'android' }, { test: key('z/gone'), platform: 'web' }] });
  assert.deepEqual(result.groups[0].tests[0].cells.ios.tried.map((r) => [r.date, r.kind]), [['2026-01-02', 'missed'], ['2026-02-01', 'held']]);
  assert.equal(rank(rows, null).history, null);
  assert.deepEqual(rank(rows, []).history, { failingTried: 0, passingNow: 0, notScored: [] });
});

test('labels: name, linked by, families, and the rare traits that every member has', () => {
  const rare = some('rare', 6), bad = three(cell(0.9), pass(), pass());
  const docs = { 'b/m-1': [...rare, 'half0', 'own'], 'b/m-2': [...rare, 'half0'], 'a/k': [...rare, 'half0', 'partly'], 'c/s': ['alone', 'half0'],
    'd/n-1': ['pair', 'tenth', 'over'], 'd/n-2': ['pair', 'tenth', 'over'],
    ...Object.fromEntries(some('e/q', 100).map((n) => [n, ['tenth', 'over']])), 'f/r': ['over', 'partly'] };
  // 'partly' is the rarest trait of the group's first test, but the others lack it.
  // Of 1020 documents 'tenth' is in 102, just rare enough; 'over' is in 103, one too many.
  const { groups } = rank({ 'b/m-1': bad, 'b/m-2': bad, 'a/k': bad, 'c/s': bad, 'd/n-1': bad, 'd/n-2': bad }, [], docs,
    { size: 1020, common: ['half0'] });
  const by = Object.fromEntries(groups.map((g) => [g.name, g]));
  assert.deepEqual(Object.keys(by).sort(), ['a/k +1', 'c/s', 'd/n']);
  assert.deepEqual([by['a/k +1'].linkedBy, by['a/k +1'].families], ['mixed', ['a/k', 'b/m']]);
  assert.deepEqual([by['c/s'].linkedBy, by['d/n'].linkedBy], ['single', 'name']);
  assert.deepEqual(by['a/k +1'].share, ['rare0', 'rare1', 'rare2'].map((trait) => ({ trait, documents: 3 })));
  assert.deepEqual(by['d/n'].share, [{ trait: 'pair', documents: 2 }, { trait: 'tenth', documents: 102 }]);
  assert.deepEqual(by['c/s'].share, []);                      // one trait is its own, the other in half the corpus
  assert.equal(by['c/s'].tests[0].similarityToGroup, null);
  assert.match(String(by['a/k +1'].tests[0].similarityToGroup), /^0\.[6-9]\d{0,3}$/);     // 4 decimals at most
  // A test is compared with the OTHERS only. These two share nothing, so any likeness could only be to themselves;
  // each document has a twin elsewhere, because a trait on one document weighs 0.
  const left = some('left', 8), right = some('right', 8);
  const [apart] = rank({ 'a/p-1': bad, 'a/p-2': bad, 'a/p-3': bad }, [],
    { 'a/p-1': left, 'a/p-2': right, 'z/left': left, 'z/right': right }).groups;
  assert.deepEqual(apart.tests.map((t) => t.similarityToGroup), [0, 0, null]);        // the third has no document
  assert.deepEqual(apart.atRisk.tests.map((t) => t.similarity), [0, 0, null]);
});
