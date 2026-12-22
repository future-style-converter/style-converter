// More tests for target-picker-lib.mjs, beside target-picker-lib.test.mjs (split to keep both files short).
// They pin the average used AFTER two groups were joined: with a wrong one every other unit test stayed green while
// a real run fell into 100 or 185 groups instead of 177 (results/target-picker/notes/check-core.md, round 3).
// The last test pins that a test with nothing passing is never listed "at risk".
import test from 'node:test';
import assert from 'node:assert/strict';
import { groupTests, rankGroups, traitStats } from './target-picker-lib.mjs';

const key = (name) => `css/${name}.html`;

// Statistics made up so that the arithmetic can be done by hand: every trait weighs w with w^2 = 40, and every
// document below has 99 traits. Two documents that share s traits are then alike by
//   40 s / (sqrt(99 x 40) x sqrt(99 x 40) + 40)  =  40 s / (40 x 100)  =  s / 100.
const evenStats = (docs) => ({
  N: 2 * Math.exp(Math.sqrt(40)), n: new Map(docs.flatMap((set) => [...set]).map((trait) => [trait, 2])),
});

// Three starting groups: P (two tests), Q (one test) and R (two tests); tests of one group have the same document.
// `blocks` says how many traits lie in which documents: { PQ: 29 } = 29 traits that P and Q have and R has not.
// `folders` decides who sorts first, so that the joined group is left of R, right of R, or on both sides of it.
function join(blocks, folders) {
  const doc = (letter) => new Set(Object.entries(blocks).filter(([who]) => who.includes(letter))
    .flatMap(([who, n]) => Array.from({ length: n }, (_, i) => `${who}${i}`)));
  const [P, Q, R] = [doc('P'), doc('Q'), doc('R')];
  assert.deepEqual([P.size, Q.size, R.size], [99, 99, 99]);   // the arithmetic above needs it
  const [p, q, r] = folders;
  const traits = new Map([[`${p}/P-1`, P], [`${p}/P-2`, P], [`${q}/Q`, Q], [`${r}/R-1`, R], [`${r}/R-2`, R]].map(([k, d]) => [key(k), d]));
  return groupTests([...traits.keys()], traits, evenStats([P, Q, R]))
    .map((g) => g.map((k) => k.slice('css/a/'.length, -'.html'.length)).sort().join(' ')).sort();
}
const PLACES = [['a', 'b', 'c'], ['b', 'c', 'a'], ['a', 'c', 'b'], ['c', 'a', 'b']];   // folders of P, Q, R

test('after a join the average is over all cross pairs: high enough, so the third group joins', () => {
  // P~Q 43+29 = 72 shared -> 0.72;  P~R 43+27 = 70 -> 0.70;  Q~R 43 -> 0.43.
  // First join: P+Q, the highest (0.72 against 0.70 and 0.43). Then (P+Q) against R, 3 x 2 = 6 cross pairs:
  //   4 pairs P~R at 0.70 + 2 pairs Q~R at 0.43 = 2.80 + 0.86 = 3.66;  3.66 / 6 = 0.61  -> at least 0.60, join.
  // Wrong ways that would stay apart: only Q's total kept, 0.86 / 6 = 0.14; only P's, 2.80 / 6 = 0.47;
  // the mean of the two old averages, (0.70 + 0.43) / 2 = 0.565.
  const blocks = { PQR: 43, PQ: 29, PR: 27, Q: 27, R: 29 };
  for (const places of PLACES) assert.deepEqual(join(blocks, places), ['P-1 P-2 Q R-1 R-2'], places.join());
});

test('after a join the average is over all cross pairs: too low, so the third group stays out', () => {
  // P~Q 39+33 = 72 shared -> 0.72;  P~R 39+16 = 55 -> 0.55;  Q~R 39+27 = 66 -> 0.66.
  // First join: P+Q (0.72). Then (P+Q) against R, 6 cross pairs:
  //   4 pairs P~R at 0.55 + 2 pairs Q~R at 0.66 = 2.20 + 1.32 = 3.52;  3.52 / 6 = 0.587  -> under 0.60, apart.
  // Wrong ways that would join: divided by one group's size only, 3.52 / 3 = 1.17 or 3.52 / 2 = 1.76; by the pairs
  // there were before the join, 3.52 / 4 = 0.88; the mean of the old averages, (0.55 + 0.66) / 2 = 0.605;
  // the best pair, 0.66.
  const blocks = { PQR: 39, PQ: 33, PR: 16, QR: 27, P: 11, R: 17 };
  for (const places of PLACES) assert.deepEqual(join(blocks, places), ['P-1 P-2 Q', 'R-1 R-2'], places.join());
});

test('a test with no passing cell is never at risk, in the group or beside it', () => {
  const cell = (ssim, pass) => ({ ssim, pass, vetoes: [], blank: false });
  const failing = { web: cell(0.9, false), ios: cell(0.8, false), android: cell(0.7, false) };
  const rare = new Set(['r0', 'r1', 'r2', 'r3', 'r4', 'r5']);
  // m/one and n/two-1 have the same document, but n/two-2 shares nothing with it: on average the two families are
  // under 0.60, so they stay apart, and n/two-1 is a similar document OUTSIDE the group of m/one.
  const traits = new Map([[key('m/one'), rare], [key('n/two-1'), rare], [key('n/two-2'), new Set()]]);
  for (let i = traits.size; i < 1000; i++) traits.set(key(`filler/f${i}`), new Set());
  const atRisk = (twin) => {
    const tests = new Map([['m/one', failing], ['n/two-1', twin], ['n/two-2', failing]]
      .map(([name, cells]) => [key(name), { cells, tags: [], lossyReasons: [] }]));
    const { groups } = rankGroups({ tests, traits, stats: traitStats(traits), triedRows: [] });
    return Object.fromEntries(groups.map((g) => [g.name, [g.atRisk.cells, g.atRisk.tests.map((t) => t.test)]]));
  };
  assert.deepEqual(atRisk(failing), { 'm/one': [0, []], 'n/two': [0, []] });
  // The same test with one passing cell is listed in both places, so the lists above are not empty by accident.
  const onePass = { ...failing, web: cell(0.97, true) };
  assert.deepEqual(atRisk(onePass), { 'm/one': [1, [key('n/two-1')]], 'n/two': [1, [key('n/two-1')]] });
});
