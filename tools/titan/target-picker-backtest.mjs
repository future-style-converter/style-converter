// target-picker-backtest.mjs — would the target picker's order have found past waves' wins better than chance?
//
// Pure arithmetic: no file, process, clock or true randomness. The caller (target-picker.mjs) reads the committed
// history file and prints the result. Grouping and ordering come from target-picker-lib.mjs, so what is judged
// here is the rule that is shipped, never a copy of it.
//
// The rule was fixed BEFORE it was run (results/target-picker/DESIGN.md section 9.1, DESIGN-AMENDMENTS.md E). After
// a result has been seen nothing here may change, except to repair a defect that a unit test exposes. A pass means
// "fits the past", not "proven": the constants of the grouping rule were chosen on these same waves.
import { rankGroups, familyOf } from './target-picker-lib.mjs';

export const HISTORY_SCHEMA = 'target-picker-history/1';
export const BACKTEST_SCHEMA = 'target-picker-backtest/1';
export const BUDGET = 150;            // failing cells per wave that the order may "work on"
export const FIRST_GROUPS = 20;       // information only: wins in the first 20 groups
const PLATFORMS = ['web', 'ios', 'android'];   // the column order of a `cells` row
// Two sums of the same fractions can differ in their last bits. Closer than this is EQUAL, and equal never passes.
const EQUAL = 1e-9;
const above = (a, b) => a - b > EQUAL;
const total = (list) => list.reduce((sum, x) => sum + x, 0);

// ── the history file ────────────────────────────────────────────────────────────────────────────────────
const isObj = (x) => x !== null && typeof x === 'object' && !Array.isArray(x);
const isWhole = (x, low, high) => Number.isInteger(x) && x >= low && x <= high;
const isText = (x) => typeof x === 'string' && x !== '';

// Throws Error(<what>) on the first thing that is wrong. A bad row is never skipped: a dropped win or a won cell
// that was not failing would move the verdict without a trace.
export function checkHistory(json) {
  const need = (ok, what) => { if (!ok) throw new Error(what); };
  const unique = (list, what) => need(new Set(list).size === list.length, `${what} repeated`);
  need(isObj(json), 'not an object');
  need(json.schema === HISTORY_SCHEMA, `schema is ${JSON.stringify(json.schema)}`);
  for (const k of ['sources', 'traits', 'tests', 'waves']) need(Array.isArray(json[k]), `${k} is not a list`);
  json.sources.forEach((s, i) => need(isObj(s) && isText(s.file) && /^[0-9a-f]{64}$/.test(s.sha256), `sources[${i}] is not {file, sha256}`));
  need(isText(json.documentsFrom), 'documentsFrom is missing');
  need(isWhole(json.documents, 1, Infinity), 'documents is not a whole number from 1 up');
  json.traits.forEach((t, i) => need(Array.isArray(t) && t.length === 2 && isText(t[0]) && isWhole(t[1], 1, json.documents), `traits[${i}] is not [name, documents]`));
  unique(json.traits.map((t) => t[0]), 'traits: a name is');
  json.tests.forEach((t, i) => {
    need(Array.isArray(t) && t.length === 2 && isText(t[0]) && Array.isArray(t[1])
      && t[1].every((n) => isWhole(n, 0, json.traits.length - 1)), `tests[${i}] is not [test, [trait index, ...]]`);
    unique(t[1], `tests[${i}]: a trait is`);
  });
  unique(json.tests.map((t) => t[0]), 'tests: a name is');
  json.waves.forEach((w, i) => checkWave(w, `waves[${i}]`, json, need, unique));
  need(json.waves.every((w, i, all) => i === 0 || all[i - 1].wave < w.wave), 'waves are not in rising order');
  // Rule 2 compares the judged waves after the first, so there must be at least one.
  need(json.waves.filter((w) => w.judged).length >= 2, 'fewer than two judged waves');
}

function checkWave(w, at, json, need, unique) {
  need(isObj(w) && isWhole(w.wave, 1, Infinity), `${at}: wave is not a whole number`);
  need(typeof w.judged === 'boolean', `${at}: judged is not true or false`);
  for (const k of ['cells', 'won', 'tried']) need(Array.isArray(w[k]), `${at}: ${k} is not a list`);
  need(w.cells.length > 0, `${at}: no failing cells`);
  const failing = new Set();
  w.cells.forEach((row, i) => {
    const scores = Array.isArray(row) ? row.slice(1) : [];
    need(scores.length === PLATFORMS.length && isWhole(row[0], 0, json.tests.length - 1)
      && scores.every((s) => s === null || isWhole(s, -10000, 10000)) && scores.some((s) => s !== null),
    `${at}: cells[${i}] is not [test index, web, ios, android]`);
    PLATFORMS.forEach((p, j) => { if (scores[j] !== null) failing.add(`${row[0]}|${p}`); });
  });
  unique(w.cells.map((row) => row[0]), `${at}: a test in cells is`);
  for (const k of ['won', 'tried']) {
    w[k].forEach((c, i) => need(Array.isArray(c) && c.length === 2 && failing.has(`${c[0]}|${c[1]}`), `${at}: ${k}[${i}] is not a failing cell of this wave`));
    unique(w[k].map((c) => c.join('|')), `${at}: a cell in ${k} is`);
  }
}

// ── one wave: groups in the picker's order, each with its failing cells and wins ────────────────────────
function groupsOf(history, wave) {
  const nameOf = (i) => history.tests[i][0];
  const traits = new Map(history.tests.map(([key, list]) => [key, new Set(list.map((n) => history.traits[n][0]))]));
  // The counts are those of the whole run the documents came from, not of the few tests kept in the file.
  const stats = { N: history.documents, n: new Map(history.traits) };
  // Only failing cells are in the file. The old tables have no blank flag: null is "unknown", which keeps the credit.
  const tests = new Map(wave.cells.map(([i, ...scores]) => [nameOf(i), {
    cells: Object.fromEntries(PLATFORMS.flatMap((p, j) => (scores[j] === null ? []
      : [[p, { ssim: scores[j] / 10000, pass: false, vetoes: null, blank: null }]]))),
  }]));
  const triedRows = wave.tried.map(([i, platform]) => ({ test: nameOf(i), platform, date: '', kind: '', attempt: '', source: '', reason: '' }));
  const won = new Set(wave.won.map(([i, platform]) => `${nameOf(i)}|${platform}`));
  const cells = [...tests].flatMap(([test, t]) => Object.keys(t.cells).map((p) => ({ test, won: won.has(`${test}|${p}`) })));
  const groups = rankGroups({ tests, traits, stats, triedRows }).groups.map((g) => {
    const members = new Set(g.tests.map((t) => t.test));
    return { rank: g.rank, tied: g.tied, name: g.name, counted: g.counted, cells: g.failing,
      wins: cells.filter((c) => c.won && members.has(c.test)).length };
  });
  return { groups, cells };
}

// Neighbours with the same number become one block: the order inside a tie means nothing, so it earns nothing.
function blocksOf(groups, level) {
  const blocks = [];
  let last;
  for (const g of groups) {
    if (blocks.length === 0 || level(g) !== last) blocks.push({ cells: 0, wins: 0, groups: 0 });
    const b = blocks.at(-1);
    b.cells += g.cells; b.wins += g.wins; b.groups += 1;
    last = level(g);
  }
  return blocks;
}
const bySize = (groups) => blocksOf([...groups].sort((a, b) => b.cells - a.cells), (g) => g.cells);

// Wins among the first `limit` units (failing cells, or groups). The block that crosses the limit gives its share.
// One division at the end, so that the same exact fraction always gives the same number.
function winsWithin(blocks, limit, unit = 'cells') {
  let used = 0, wins = 0;
  for (const b of blocks) {
    if (used + b[unit] > limit) return (wins * b[unit] + b.wins * (limit - used)) / b[unit];
    used += b[unit]; wins += b.wins;
  }
  return wins;
}

// ── the random arm ──────────────────────────────────────────────────────────────────────────────────────
// mulberry32: a small generator with a fixed seed, so that every machine gets the same shuffles.
function mulberry32(seed) {
  let a = seed | 0;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
// Fisher-Yates from the last index down, on a copy: every round starts again from the picker's order.
function shuffled(groups, next) {
  const a = [...groups];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(next() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}
// rounds[r][w] = wins of wave w in round r. One stream for everything; the waves take turns inside each round.
function randomRounds(waves, shuffles, seed) {
  const next = mulberry32(seed);
  return Array.from({ length: shuffles }, () => waves.map((w) => winsWithin(shuffled(w.groups, next), BUDGET)));
}
// `high` = the 95th percentile: position 9,500 of 10,000 sorted sums, which is index 9499.
function spreadOf(sums) {
  const sorted = [...sums].sort((a, b) => a - b);
  return { randomMean: total(sums) / sums.length, randomHigh: sorted[Math.ceil((sums.length * 95) / 100) - 1] };
}

// ── the whole test ──────────────────────────────────────────────────────────────────────────────────────
export function backtest(history, { shuffles = 10000, seed = 1 } = {}) {
  checkHistory(history);
  if (!isWhole(shuffles, 1, Infinity)) throw new Error('shuffles is not a whole number from 1 up');
  const waves = history.waves.map((w) => {
    const { groups, cells } = groupsOf(history, w);
    const families = new Map();
    for (const c of cells) {
      const f = families.get(familyOf(c.test)) ?? { cells: 0, wins: 0 };
      families.set(familyOf(c.test), { cells: f.cells + 1, wins: f.wins + (c.won ? 1 : 0) });
    }
    const order = blocksOf(groups, (g) => g.rank);
    return { wave: w.wave, judged: w.judged, tests: w.cells.length, failing: cells.length, wins: w.won.length, groups,
      picker: winsWithin(order, BUDGET), size: winsWithin(bySize(groups), BUDGET),
      firstGroups: winsWithin(order, FIRST_GROUPS, 'groups'), families: winsWithin(bySize([...families.values()]), BUDGET) };
  });
  const judged = waves.filter((w) => w.judged), info = waves.filter((w) => !w.judged);
  // Waves shown for information get a stream of their own, so that adding one cannot move a judged number.
  const rounds = randomRounds(judged, shuffles, seed), infoRounds = randomRounds(info, shuffles, seed);
  const sumUp = (from) => ({
    waves: judged.slice(from).map((w) => w.wave), wins: total(judged.slice(from).map((w) => w.wins)),
    failing: total(judged.slice(from).map((w) => w.failing)),
    picker: total(judged.slice(from).map((w) => w.picker)), size: total(judged.slice(from).map((w) => w.size)),
    ...spreadOf(rounds.map((r) => total(r.slice(from)))),
  });
  const all = sumUp(0), later = sumUp(1);
  const rule = (name, picker, mustExceed) => ({ name, picker, mustExceed, holds: above(picker, mustExceed) });
  const rules = [
    rule('beats chance', all.picker, all.randomHigh),
    rule('not one wave only', later.picker, later.randomMean),
    rule('earns its extra rule', all.picker, all.size),
  ];
  const holds = rules.every((r) => r.holds);                  // no middle verdict
  return {
    schema: BACKTEST_SCHEMA, documentsFrom: history.documentsFrom, budget: BUDGET, shuffles, seed,
    holds, exitCode: holds ? 0 : 1, rules, all, later,
    waves: waves.map(({ groups, ...w }) => ({
      ...w, groups: groups.length,
      ...spreadOf((w.judged ? rounds : infoRounds).map((r) => r[(w.judged ? judged : info).findIndex((x) => x.wave === w.wave)])),
      winningGroups: groups.filter((g) => g.wins > 0)
        .map(({ rank, tied, name, counted, cells, wins }) => ({ rank, tied, name, counted, failing: cells, wins })),
    })),
  };
}
