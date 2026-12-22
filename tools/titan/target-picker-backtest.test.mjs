// Tests for target-picker-backtest.mjs (results/target-picker/DESIGN.md sections 8 and 9.1, B1 to B7, as amended by
// DESIGN-AMENDMENTS.md E). B1, B2, B3, B5 and B7 use made-up waves, written before the real history file existed.
// B4 and B6 read tracked files only, so nothing here skips anywhere.
import test from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { backtest, checkHistory } from './target-picker-backtest.mjs';

// ── made-up waves ───────────────────────────────────────────────────────────────────────────────────────
// A group is one name family of `tests` tests failing on all three platforms.
//   twin:  equal scores, so each test counts 3 (all its cells);  far: distant scores, so each test counts 1.
// `won` = how many of its cells were won, `tried` = how many of its TESTS were tried on all platforms.
const TWIN = [9000, 9000, 9000], FAR = [9000, 8000, 7000], PLATFORMS = ['web', 'ios', 'android'];
const group = (name, tests, scores, won = 0, tried = 0) => ({ name, tests, scores, won, tried });
function made(waves) {
  const names = [];
  const rows = waves.map(({ groups, judged = true }, n) => {
    const cells = [], won = [], tried = [];
    for (const g of groups) {
      const flat = [];
      for (let k = 0; k < g.tests; k++) {
        const key = `css/made/${g.name}-${String(k + 1).padStart(3, '0')}.html`;
        if (!names.includes(key)) names.push(key);
        const at = names.indexOf(key);
        cells.push([at, ...g.scores]);
        PLATFORMS.forEach((p) => flat.push([at, p]));
      }
      won.push(...flat.slice(0, g.won));
      tried.push(...flat.slice(0, g.tried * 3));
    }
    return { wave: n + 1, judged, cells, won, tried };
  });
  return { schema: 'target-picker-history/1', sources: [], documentsFrom: 'synth-open', documents: 1000, traits: [],
    tests: names.map((k) => [k, []]), waves: rows };
}
const letters = (n) => Array.from({ length: n }, (_, i) => String.fromCharCode(97 + i));
const near = (got, want, what) => assert.ok(Math.abs(got - want) < 1e-9, `${what}: got ${got}, want ${want}`);

// ── B1, B2: the budget arithmetic ───────────────────────────────────────────────────────────────────────
test('a perfect order and a reversed order give known results', () => {
  // 150 cells count high (50 tests x 3), then 180 cells count low (60 tests x 1). The large groups come last here,
  // but first by failing cells, so the two orders are each other's reverse.
  const wave = (winsIn) => ({ groups: [
    ...letters(5).map((l) => group(`${l}-twin`, 10, TWIN, winsIn === 'twin' ? 4 : 0)),
    ...letters(4).map((l) => group(`${l}-wide`, 15, FAR, winsIn === 'far' ? 4 : 0)),
  ] });
  const good = backtest(made([wave('twin'), wave('twin')]), { shuffles: 50 });
  near(good.all.picker, 40, 'all 20 wins of each wave lie in the first 150 cells');
  near(good.all.size, 0, 'by failing cells the wide groups fill the budget');
  const bad = backtest(made([wave('far'), wave('far')]), { shuffles: 50 });
  near(bad.all.picker, 0, 'no win lies in the first 150 cells');
  near(bad.all.size, 2 * 16 * (150 / 180), 'the wide groups tie on 45 cells: one block of 180');
  assert.deepEqual([bad.all.wins, bad.all.failing, bad.later.wins, bad.later.failing], [32, 660, 16, 330]);
  assert.deepEqual([bad.holds, bad.exitCode], [false, 1]);
  // Tried cells reach the order: with every test of the winning groups tried they count 0 and go last.
  const tried = made([wave('twin'), wave('twin')]);
  for (const w of tried.waves) w.tried = w.won.map(([i]) => i).filter((i, n, all) => all.indexOf(i) === n).flatMap((i) => PLATFORMS.map((p) => [i, p]));
  const after = backtest(tried, { shuffles: 50 });
  assert.equal(after.waves[0].winningGroups[0].counted, 24, 'two of ten tests are tried, eight still count 3');
  // Information columns: the first 20 groups are all nine, and here the name families are the groups.
  assert.deepEqual([good.waves[0].firstGroups, good.waves[0].families, good.waves[0].groups], [20, 0, 9]);
});

test('a tied or cut block gives its proportional share', () => {
  const big = group('a-big', 40, TWIN, 6);                                   // 120 cells first, 6 wins
  const pair = [group('b-tie', 10, TWIN, 5), group('c-tie', 10, TWIN, 0)];   // tied: 60 cells, 5 wins, 30 free
  const single = [group('b-cut', 20, TWIN, 5)];                              // cut: one group, the same numbers
  const more = [group('b-tie', 10, TWIN, 1), group('c-tie', 10, TWIN, 4)];   // the split inside the tie is moot
  const last = group('d-last', 5, TWIN, 3);                                  // outside the budget
  for (const middle of [pair, single, more]) {
    const r = backtest(made([{ groups: [big, ...middle, last] }, { groups: [big, ...middle, last] }]), { shuffles: 10 });
    near(r.waves[0].picker, 6 + 5 * (30 / 60), 'picker');
    near(r.waves[0].size, 6 + 5 * (30 / 60), 'size');
  }
  // A block that ends exactly on the budget counts whole, and a wave smaller than the budget gives every win.
  const exact = backtest(made([{ groups: [big, group('b-fit', 10, TWIN, 5), last] }, { groups: [last] }]), { shuffles: 10 });
  assert.deepEqual([exact.waves[0].picker, exact.waves[1].picker], [11, 3]);
  // The same share for the first 20 groups: 19 alone, then a tie of three for one place.
  const many = [...letters(19).map((l, i) => group(`${l}-one`, 30 - i, TWIN, 1)), ...['x', 'y', 'z'].map((l) => group(l, 2, TWIN, 1))];
  near(backtest(made([{ groups: many }, { groups: many }]), { shuffles: 1 }).waves[0].firstGroups, 20, '19 + 3 x 1/3');
});

test('documents join name families, with the counts of the whole run', () => {
  // Three shared traits on 2 of 1000 documents make two families one group; the same traits on 500 do not.
  const groupsWith = (documents) => {
    const h = made([{ groups: [group('a-doc', 1, TWIN, 1), group('b-doc', 1, TWIN, 2)] }, { groups: [group('a-doc', 1, TWIN)] }]);
    h.traits = ['has A', 'has B', 'has C'].map((t) => [t, documents]);
    h.tests = h.tests.map(([k]) => [k, [0, 1, 2]]);
    return backtest(h, { shuffles: 1 }).waves[0].winningGroups;
  };
  assert.deepEqual(groupsWith(2), [{ rank: 1, tied: false, name: 'made/a-doc +1', counted: 6, failing: 6, wins: 3 }]);
  assert.deepEqual(groupsWith(500), [{ rank: 1, tied: true, name: 'made/a-doc', counted: 3, failing: 3, wins: 1 },
    { rank: 1, tied: true, name: 'made/b-doc', counted: 3, failing: 3, wins: 2 }]);
});

// ── B3: the random arm ──────────────────────────────────────────────────────────────────────────────────
// Written a second time from the words of amendment E, on [cells, wins] pairs listed in the picker's order.
function byHand(waves, shuffles) {
  let state = 1;
  const random = () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let t = Math.imul(state ^ (state >>> 15), state | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 2 ** 32;
  };
  const oneWave = (pairs) => {
    const left = [...pairs], order = [];
    for (let i = pairs.length - 1; i > 0; i--) {              // the last place is drawn first; a swap fills the gap
      const j = Math.floor(random() * (i + 1));
      order.unshift(left[j]);
      left[j] = left[i];
    }
    order.unshift(left[0]);
    let free = 150, wins = 0;
    for (const [cells, won] of order) { const n = Math.min(free, cells); wins += (won * n) / cells; free -= n; }
    return wins;
  };
  const rounds = Array.from({ length: shuffles }, () => waves.map(oneWave));
  return (from, to) => {
    const sums = rounds.map((r) => r.slice(from, to).reduce((a, b) => a + b, 0));
    const mean = sums.reduce((a, b) => a + b, 0) / shuffles;
    return { mean, sorted: sums.sort((a, b) => a - b) };
  };
}

test('shuffles are seeded and repeatable', () => {
  // Every group has its own size and share of wins, so that the sums take many different values.
  const shape = (step, wins) => wins.map((w, i) => [3 * (40 - step * i), w]);
  const waves = [shape(3, [4, 0, 7, 1, 9, 2, 5, 3]), shape(2, [0, 3, 1, 8, 0, 2, 6, 1, 11]), shape(4, [2, 5, 0, 3, 7])];
  const extra = shape(5, [1, 2, 3, 4, 5]);
  const wave = (pairs, judged) => ({ judged, groups: pairs.map(([cells, won], i) => group(`${letters(9)[i]}-size`, cells / 3, TWIN, won)) });
  const history = made([...waves.map((w) => wave(w, true)), wave(extra, false)]);
  const got = backtest(history), again = backtest(history, { shuffles: 10000, seed: 1 });
  assert.deepEqual(got, again, 'the defaults are 10,000 shuffles with seed 1, and a second run gives the same numbers');
  assert.notEqual(backtest(history, { seed: 2 }).all.randomMean, got.all.randomMean, 'another seed, other shuffles');

  const hand = byHand(waves, 10000), sorted = hand(0, 3).sorted;
  assert.ok(sorted[9499] < sorted[9500] - 1e-6 && sorted[9498] < sorted[9499] - 1e-6, 'the data tells index 9499 from its neighbours');
  near(got.all.randomHigh, sorted[9499], 'the value at index 9499');
  near(got.all.randomMean, hand(0, 3).mean, 'the mean');
  near(got.later.randomMean, hand(1, 3).mean, 'the mean without the first wave, from the same rounds');
  got.waves.slice(0, 3).forEach((w, i) => near(w.randomMean, hand(i, i + 1).mean, `wave ${i + 1} alone, from the same rounds`));
  near(got.waves[3].randomMean, byHand([extra], 10000)(0, 1).mean, 'the information wave has its own stream');
  // ... so leaving it out changes no judged number, and it is in no total.
  const without = backtest({ ...history, waves: history.waves.slice(0, 3) });
  assert.deepEqual([without.all, without.later, without.rules], [got.all, got.later, got.rules]);
  assert.deepEqual([got.all.waves, got.later.waves], [[1, 2, 3], [2, 3]]);
});

// ── B4: the committed history against the tracked tables ────────────────────────────────────────────────
const bytes = (rel) => fs.readFileSync(new URL(rel, import.meta.url));      // rel to tools/titan
const parsed = (rel) => JSON.parse(bytes(rel));
const digest = (rel) => crypto.createHash('sha256').update(bytes(rel)).digest('hex');

test('history counts equal the tracked cell tables of waves 52, 53 and 54', () => {
  const history = parsed('fixtures/target-picker/history.json');
  checkHistory(history);
  assert.ok(history.sources.length === 7 && bytes('fixtures/target-picker/history.json').length <= 130000);
  for (const { file, sha256 } of history.sources) assert.equal(digest(file), sha256, `${file} changed since the history was made`);
  // Read again here, without make-history.mjs. The first table is of an older shape, with cells the scorer leaves out.
  const table = (file, wantPass) => {
    assert.ok(history.sources.some((s) => s.file === file), `${file} has a recorded digest`);
    const j = parsed(file);
    if (j.gained) return j.gained.map((g) => `${g.test} ${g.platform}`);
    if (j.cells) return Object.entries(j.cells).filter(([, v]) => v.startsWith(wantPass ? 'P ' : 'f ')).map(([k, v]) => `css/${k}${wantPass ? '' : ` ${v.slice(2)}`}`);
    return Object.entries(j).filter(([, r]) => r.scoreEligible).flatMap(([t, r]) => PLATFORMS
      .filter((p) => r[p] && !r[p].scoreExcluded && r[p].wptPass === false).map((p) => `${t} ${p} ${r[p].ssim}`));
  };
  const judged = history.waves.filter((w) => w.judged), nameOf = (i) => history.tests[i][0];
  const counts = judged.map((w) => {
    const cells = w.cells.flatMap(([i, ...s]) => PLATFORMS.flatMap((p, j) => (s[j] === null ? [] : [`${nameOf(i)} ${p} ${s[j] / 10000}`])));
    assert.deepEqual(cells.sort(), table(w.before, false).sort(), `wave ${w.wave}: failing cells and their scores`);
    const failing = new Set(cells.map((c) => c.slice(0, c.lastIndexOf(' ')))), won = w.won.map(([i, p]) => `${nameOf(i)} ${p}`);
    assert.deepEqual(won.sort(), table(w.after, true).filter((c) => failing.has(c)).sort(), `wave ${w.wave}: won cells`);
    const known = bytes('fixtures/target-picker/tried-v1.tsv').toString().split('\n').slice(1).map((l) => l.split('\t'))
      .filter(([, , date]) => date && date < w.date).map(([t, p]) => `${t} ${p}`).filter((c) => failing.has(c));
    assert.deepEqual(w.tried.map(([i, p]) => `${nameOf(i)} ${p}`).sort(), [...new Set(known)].sort(), `wave ${w.wave}: tried before it`);
    return [w.wave, cells.length, w.cells.length, won.length];
  });
  assert.deepEqual(counts, [[52, 733, 332, 89], [53, 637, 291, 13], [54, 624, 285, 30]]);
});

test('make-history.mjs refuses an existing file and any place inside a run, before it reads anything', (t) => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'picker-history-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  const at = (...parts) => path.join(dir, ...parts);
  fs.mkdirSync(at('one-run', 'sections'), { recursive: true });
  fs.mkdirSync(at('root'));
  fs.writeFileSync(at('kept.tsv'), 'kept\n');
  fs.symlinkSync(at('nowhere'), at('link.json'));             // a dangling link: writing it would create its target
  const script = fileURLToPath(new URL('fixtures/target-picker/make-history.mjs', import.meta.url));
  for (const [file, why] of [[at('kept.tsv'), /kept\.tsv: already exists/], [at('link.json'), /link\.json: already exists/],
    [at('one-run', 'new.json'), /REFUSED — \S*new\.json is inside a run dir/], [at('root', 'new.json'), /REFUSED — \S*new\.json is inside a runs root/]]) {
    const r = spawnSync(process.execPath, [script, file], { encoding: 'utf8', cwd: dir, env: { ...process.env, TITAN_RUNS_ROOT: at('root') } });
    assert.match(r.stderr, why);
    assert.deepEqual([r.status, r.stdout], [2, ''], file);
  }
  assert.equal(fs.readFileSync(at('kept.tsv'), 'utf8'), 'kept\n');
  assert.deepEqual(fs.readdirSync(dir, { recursive: true }).sort(), ['kept.tsv', 'link.json', 'one-run', path.join('one-run', 'sections'), 'root']);
});

// ── B5: the verdict ─────────────────────────────────────────────────────────────────────────────────────
test('the three rules decide the exit code: each alone can fail it', () => {
  // `twins` groups that count high and `wides` groups that are larger but count low; wins go to the first of each.
  const wave = (twins, wides, winTwin, winWide) => ({ groups: [
    ...letters(twins).map((l) => group(`${l}-twin`, 10, TWIN, winTwin)),
    ...letters(wides).map((l, i) => group(`${l}-wide`, 12, FAR, i ? 0 : winWide)),
  ] });
  const one = (twins, wides, win) => {                          // one win in one group of the whole wave
    const w = wave(twins, wides, 0, 0);
    w.groups[0].won = win;
    return w;
  };
  const verdict = (waves) => { const r = backtest(made(waves)); return [r.rules.map((x) => x.holds), r.holds, r.exitCode]; };
  assert.deepEqual(verdict([wave(6, 10, 3, 0), wave(6, 10, 3, 0), wave(6, 10, 3, 0)]), [[true, true, true], true, 0]);
  // 1 only: one win per wave at the front of a long tie is more than the mean, but chance does as well too often.
  assert.deepEqual(verdict([one(12, 10, 1), one(12, 10, 1), one(12, 10, 1)]), [[false, true, true], false, 1]);
  // 2 only: the first wave carries everything, and the later wins lie at the back.
  assert.deepEqual(verdict([wave(6, 10, 9, 0), wave(6, 10, 0, 1), wave(6, 10, 0, 1)]), [[true, false, true], false, 1]);
  // 3 only: every group counts what it fails, so ordering by size alone finds exactly as much. Equal is not more.
  const sizes = { groups: letters(12).map((l, i) => group(`${l}-twin`, 20 - i, TWIN, i < 3 ? 5 : 0)) };
  assert.deepEqual(verdict([sizes, sizes, sizes]), [[true, true, false], false, 1]);
  // Rule 1 is strict too: a single group gives picker = chance.
  const alone = { groups: [group('a-only', 10, TWIN, 5)] };
  assert.deepEqual(verdict([alone, alone]), [[false, false, false], false, 1]);
});

// ── B6: the recorded result ─────────────────────────────────────────────────────────────────────────────
test('committed history reproduces the recorded numbers and verdict', () => {
  const golden = parsed('fixtures/target-picker/goldens.json');
  assert.equal(digest('fixtures/target-picker/history.json'), golden.historySha256, 'the numbers belong to this history file');
  const got = backtest(parsed('fixtures/target-picker/history.json')), want = golden.backtest;
  // First what a reader looks for: groups per wave, and every winning group with its rank and wins.
  const brief = (r) => r.waves.map((w) => [w.wave, w.groups, w.winningGroups.map((g) => `${g.rank}${g.tied ? '=' : ''} ${g.name} ${g.wins}`)]);
  assert.deepEqual(brief(got), brief(want));
  // Then everything else. Nine decimals: the means are sums of 10,000 fractions.
  const rounded = (x) => JSON.parse(JSON.stringify(x, (_, v) => (typeof v === 'number' ? Number(v.toFixed(9)) : v)));
  assert.deepEqual(rounded(got), rounded(want));
});

// ── B7: the shape of the file ───────────────────────────────────────────────────────────────────────────
test('a file of another shape is refused', () => {
  const good = () => {
    const h = made([{ groups: [group('a-one', 2, FAR, 1, 1)] }, { groups: [group('a-one', 2, FAR)] }, { judged: false, groups: [group('b-one', 1, FAR)] }]);
    return { ...h, sources: [{ file: 'some/table.json', sha256: 'a'.repeat(64) }], traits: [['has A', 5], ['has B', 1000]],
      tests: h.tests.map(([k]) => [k, [0, 1]]) };
  };
  assert.doesNotThrow(() => checkHistory(good()));
  const wrong = [
    [() => null, /^not an object$/], [() => [], /^not an object$/],
    [(h) => { h.schema = 'target-picker/1'; }, /^schema is "target-picker\/1"$/],
    ...['sources', 'traits', 'tests', 'waves'].map((k) => [(h) => { delete h[k]; }, new RegExp(`^${k} is not a list$`)]),
    [(h) => { h.sources[0].sha256 = 'abc'; }, /^sources\[0\] is not/],
    [(h) => { h.documentsFrom = ''; }, /^documentsFrom is missing$/],
    [(h) => { h.documents = 0; }, /^documents is not/],
    [(h) => { h.traits[1][1] = 1001; }, /^traits\[1\] is not/],           // more documents than there are
    [(h) => { h.traits[1][0] = 'has A'; }, /^traits: a name is repeated$/],
    [(h) => { h.tests[2][1] = [2]; }, /^tests\[2\] is not/],
    [(h) => { h.tests[0][1] = [1, 1]; }, /^tests\[0\]: a trait is repeated$/],
    [(h) => { h.tests[1][0] = h.tests[0][0]; }, /^tests: a name is repeated$/],
    [(h) => { h.waves[1].wave = 1; }, /^waves are not in rising order$/],
    [(h) => { h.waves[0].wave = '1'; }, /^waves\[0\]: wave is not/],
    [(h) => { delete h.waves[0].judged; }, /^waves\[0\]: judged is not/],
    [(h) => { h.waves[1].judged = false; }, /^fewer than two judged waves$/],
    [(h) => { delete h.waves[0].tried; }, /^waves\[0\]: tried is not a list$/],
    [(h) => { h.waves[1].cells = []; }, /^waves\[1\]: no failing cells$/],
    [(h) => { h.waves[0].cells[1][0] = 9; }, /^waves\[0\]: cells\[1\] is not/],
    [(h) => { h.waves[0].cells[1][2] = 0.9; }, /^waves\[0\]: cells\[1\] is not/],   // a score, not score x 10000
    [(h) => { h.waves[0].cells[1] = [1, null, null, null]; }, /^waves\[0\]: cells\[1\] is not/],
    [(h) => { h.waves[0].cells[1][0] = 0; }, /^waves\[0\]: a test in cells is repeated$/],
    [(h) => { h.waves[1].won = [[2, 'ios']]; }, /^waves\[1\]: won\[0\] is not a failing cell of this wave$/],
    [(h) => { h.waves[0].tried = [[0, 'iOS']]; }, /^waves\[0\]: tried\[0\] is not a failing cell of this wave$/],
    [(h) => { h.waves[0].won.push(h.waves[0].won[0]); }, /^waves\[0\]: a cell in won is repeated$/],
  ];
  for (const [change, message] of wrong) {
    const h = good(), bad = change(h);
    assert.throws(() => checkHistory(bad === undefined ? h : bad), { message }, String(change));
    assert.throws(() => backtest(bad === undefined ? h : bad), { message }, `backtest: ${change}`);
  }
  assert.throws(() => backtest(good(), { shuffles: 0 }), /shuffles/);
});
