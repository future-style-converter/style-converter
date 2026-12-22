// target-picker-lib.mjs — the pure half of the target picker: put every failing test in exactly one group,
// order the groups, and look up what each group shares and what a fix might break.
//
// Why it exists: a lane planner used to find "tests that look related" by hand, from names alone. This uses
// names AND converted documents. It never says that a group shares a cause or that a fix will land.
// Provenance: results/target-picker/DESIGN.md sections 2 (grouping), 3 (order), 6 (output shape) and
// DESIGN-AMENDMENTS.md F. The constants below were fixed there BEFORE any backtest was run: do not tune them.
//
// No file, process, clock or random access: the same input in any order gives the same output. That is why
// everything is sorted first, by plain code units and never by locale.

// ── constants (fixed; see above) ────────────────────────────────────────────────────────────────────────
export const RULE = Object.freeze({
  alike: 0.005,     // two scores this close count as "the same score"
  damping: 40,      // keeps nearly empty documents from looking identical
  joinAt: 0.6,      // average similarity at which two groups are joined
  rareShare: 0.1,   // a shared trait is worth printing when at most this share of the documents has it
});
export const PASS_BAR = 0.95;
const TIE = 1e-12;          // similarities closer than this are equal: only rounding separates them
const MAX_SHARED = 3, MAX_KEYWORD = 32;   // traits printed per group; a longer string is prose, not a CSS keyword
// Repeated here instead of imported: gate-common.mjs has the same list but also opens files and processes.
const PLATFORMS = ['web', 'ios', 'android'];

// Scores are stored to 4 decimals. As integers, 0.0050 is exactly 50; as floats 0.9050 - 0.9000 is not 0.005.
const units = (score) => Math.round(score * 10000);
const ALIKE_UNITS = units(RULE.alike);
const BAR_UNITS = units(PASS_BAR);

const byText = (a, b) => (a < b ? -1 : a > b ? 1 : 0);
// Similarities are printed to 4 decimals, so that the last bits of a sum never show up as a file difference.
const round4 = (x) => Math.round(x * 10000) / 10000;

// ── step 1: name family ─────────────────────────────────────────────────────────────────────────────────
const isDigit = (ch) => ch >= '0' && ch <= '9';
const isLower = (ch) => ch >= 'a' && ch <= 'z';
const isLetter = (ch) => isLower(ch) || (ch >= 'A' && ch <= 'Z');
const isDash = (ch) => ch === '-' || ch === '_';

// "borders-003a" -> "borders". A character walk, because names come from outside and a pattern can backtrack.
function dropCounter(name) {
  let end = name.length;
  if (end > 0 && isLower(name[end - 1])) end--;               // at most one letter after the digits
  let start = end;
  while (start > 0 && isDigit(name[start - 1])) start--;
  if (start < end) {                                          // there were digits
    if (start > 0 && isDash(name[start - 1])) start--;
    const rest = name.slice(0, start), last = rest[rest.length - 1];
    // "a-1-2" would leave "a-1": that number is part of the name, so nothing is removed.
    if (rest !== '' && !isDash(last) && !isDigit(last)) return rest;
  }
  // No number block removed: a single-letter variant ("inset-a").
  const n = name.length;
  if (n > 2 && isLower(name[n - 1]) && name[n - 2] === '-') return name.slice(0, n - 2);
  return name;
}

export function familyOf(key) {
  const whole = key.startsWith('css/') ? key.slice('css/'.length) : key;
  const cut = whole.lastIndexOf('/') + 1;
  let name = whole.slice(cut);
  const dot = name.lastIndexOf('.');
  if (dot > 0 && dot < name.length - 1 && [...name.slice(dot + 1)].every(isLower)) name = name.slice(0, dot);
  const tentative = '.tentative';                             // a status mark, not part of the subject
  if (name.length > tentative.length && name.endsWith(tentative)) name = name.slice(0, -tentative.length);
  return whole.slice(0, cut) + dropCounter(name);
}

// ── step 2: traits of a document ────────────────────────────────────────────────────────────────────────
function isKeyword(text) {
  return text.length <= MAX_KEYWORD && text !== '' && isLetter(text[0])
    && [...text].every((ch) => isLetter(ch) || isDigit(ch) || ch === ' ' || isDash(ch));
}
function* stringsIn(value) {                                  // object keys, numbers and booleans are not used
  if (typeof value === 'string') yield value;
  else if (value && typeof value === 'object') for (const v of Object.values(value)) yield* stringsIn(v);
}
// Never the id, name or text of a component: those repeat the test's name and wording, not its styling.
export function traitsOf(components) {
  const traits = new Set();
  for (const c of components) {
    if (c.meta?.sourceTag) traits.add(`tag ${c.meta.sourceTag}`);
    if (c.meta?.role) traits.add(`role ${c.meta.role}`);
    for (const p of c.properties ?? []) {
      traits.add(`has ${p.type}`);
      for (const s of stringsIn(p.data)) if (isKeyword(s)) traits.add(`${p.type}=${s.toUpperCase()}`);
    }
  }
  return traits;
}

// ── step 3: weights and similarity ──────────────────────────────────────────────────────────────────────
// Over EVERY document of the run, passing tests too: "rare" means rare in the corpus, not among failures.
export function traitStats(traits) {
  const n = new Map();
  for (const set of traits.values()) for (const t of set) n.set(t, (n.get(t) ?? 0) + 1);
  return { N: traits.size, n };
}
function weightOf(trait, stats) {
  const n = stats.n.get(trait);
  // A trait without a count means the statistics belong to other documents: a wrong answer, so stop.
  if (n === undefined) throw new Error(`no document count for trait "${trait}"`);
  return n === 1 ? 0 : Math.log(stats.N / n);                 // one document only: it can link nothing
}
// Returns alike(a, b), 0..1. Each document is prepared once; its traits are summed in sorted order, so that
// alike(a, b) and alike(b, a) are the same number to the last bit.
function similarityFn(traits, stats) {
  const ready = new Map();
  const prepare = (key) => {
    if (!ready.has(key)) {
      const set = traits.get(key), squares = set ? [...set].sort(byText).map((t) => [t, weightOf(t, stats) ** 2]) : [];
      ready.set(key, { set, squares, length: Math.sqrt(squares.reduce((sum, [, w2]) => sum + w2, 0)) });
    }
    return ready.get(key);
  };
  return (a, b) => {
    const x = prepare(a), y = prepare(b);
    if (!x.set || !y.set) return 0;                           // no document: nothing to compare
    let shared = 0;
    for (const [t, w2] of x.squares) if (y.set.has(t)) shared += w2;
    return shared / (x.length * y.length + RULE.damping);
  };
}
const averageTo = (alike, key, others) => others.reduce((sum, o) => sum + alike(key, o), 0) / others.length;

// ── step 4: joining ─────────────────────────────────────────────────────────────────────────────────────
// Families first, then the two groups with the highest AVERAGE similarity, again and again. The average
// (not the best pair) stops a chain a~b~c from pulling together tests that have nothing in common.
export function groupTests(keys, traits, stats) {
  const alike = similarityFn(traits, stats);
  const families = new Map();
  for (const key of [...new Set(keys)].sort(byText)) {
    const family = familyOf(key);
    if (!families.has(family)) families.set(family, []);
    families.get(family).push(key);
  }
  // Groups stay ordered by their first test: sorted keys start them so, and a join keeps the lower place.
  const groups = [...families.values()];
  // sums[i][j] (i < j) = total similarity over the cross pairs of groups i and j. Totals simply add up on a join.
  const sums = groups.map((a, i) => groups.map((b, j) => {
    let total = 0;
    if (i < j) for (const x of a) for (const y of b) total += alike(x, y);
    return total;
  }));
  const average = (i, j) => sums[i][j] / (groups[i].length * groups[j].length);
  for (;;) {
    const pairs = groups.flatMap((_, i) => groups.slice(i + 1).map((__, d) => [i, i + 1 + d]));
    const best = pairs.reduce((max, [i, j]) => Math.max(max, average(i, j)), -1);
    if (best < RULE.joinAt) break;
    // The first pair within a rounding error of the best is the one whose first tests sort lowest.
    const [i, j] = pairs.find(([x, y]) => average(x, y) >= best - TIE);
    for (let k = 0; k < groups.length; k++) {
      if (k !== i && k !== j) sums[Math.min(i, k)][Math.max(i, k)] += sums[Math.min(j, k)][Math.max(j, k)];
    }
    groups[i] = [...groups[i], ...groups[j]];
    for (const list of [groups, sums, ...sums]) list.splice(j, 1);   // group j is gone: its row and its column too
  }
  return groups.map((g) => g.sort(byText));                   // families interleave after a join
}

// ── section 3: the sorting number ───────────────────────────────────────────────────────────────────────
// cells: { [platform]: { ssim, pass, blank } }; isTried(platform) -> boolean.
export function countedOf(cells, isTried) {
  const untried = PLATFORMS.filter((p) => cells[p] && !cells[p].pass && !isTried(p));
  if (untried.length === 0) return 0;                         // every failing cell was tried: not first again
  // Two empty pictures always score alike, whatever went wrong, so blank cells earn nothing here.
  const scores = untried.filter((p) => cells[p].blank !== true).map((p) => units(cells[p].ssim)).sort((a, b) => a - b);
  // Highest minus lowest of the whole set, so that a middle score cannot bridge two distant ones.
  const sizes = scores.map((low) => scores.filter((s) => s >= low && s - low <= ALIKE_UNITS).length);
  return Math.max(1, ...sizes);
}

// Why a cell fails (amendment F4). Unreadable vetoes, or a rule this tool does not know, are "unknown".
function whyOf(cell) {
  if (cell.vetoes === null || cell.vetoes === undefined) return 'unknown';
  const low = units(cell.ssim) < BAR_UNITS, vetoed = cell.vetoes.length > 0;
  if (low) return vetoed ? 'both' : 'score';
  return vetoed ? 'veto' : 'unknown';
}

// ── step 5 and section 6: labelled, ordered groups ──────────────────────────────────────────────────────
const failingOf = (test) => PLATFORMS.filter((p) => test.cells[p] && !test.cells[p].pass);
const passingOf = (test) => PLATFORMS.filter((p) => test.cells[p]?.pass);
const count = (list, test) => list.reduce((n, x) => n + (test(x) ? 1 : 0), 0);

// Traits every member has and few documents have, heaviest first. Rarer is heavier, so sort by the count.
function sharedTraits(keys, traits, stats) {
  const sets = keys.map((k) => traits.get(k) ?? new Set());
  return [...sets[0]]
    .filter((t) => sets.every((s) => s.has(t)))
    .map((trait) => ({ trait, documents: stats.n.get(trait) }))
    .filter(({ documents }) => documents >= 2 && documents <= stats.N * RULE.rareShare)
    .sort((a, b) => a.documents - b.documents || byText(a.trait, b.trait))
    .slice(0, MAX_SHARED);
}

// test -> platform -> its history rows, oldest first. Rows are sorted on every field, so file order is moot.
function indexTried(rows) {
  const fields = ['date', 'attempt', 'kind', 'source', 'reason'];
  const index = new Map();
  for (const r of [...rows].sort((a, b) => fields.reduce((d, f) => d || byText(a[f], b[f]), 0))) {
    const key = `${r.test}|${r.platform}`;
    if (!index.has(key)) index.set(key, []);
    index.get(key).push({ date: r.date, kind: r.kind, attempt: r.attempt, source: r.source, reason: r.reason });
  }
  return index;
}

// tests: Map key -> { cells, tags, lossyReasons } (scored cells only); triedRows: null = history not read.
export function rankGroups({ tests, traits, stats, triedRows }) {
  const alike = similarityFn(traits, stats);
  const tried = indexTried(triedRows ?? []);
  const rowsOf = (key, p) => tried.get(`${key}|${p}`) ?? [];
  const isTried = (key) => (p) => rowsOf(key, p).length > 0;
  const allKeys = [...tests.keys()].sort(byText);
  const failingKeys = allKeys.filter((k) => failingOf(tests.get(k)).length > 0);

  const describe = (keys) => {
    const families = [...new Set(keys.map(familyOf))];        // first test's family first: it names the group
    const inGroup = new Set(keys), inFamily = new Set(families);
    // Every failing cell of the group, flat: each number in the row is a count over this one list.
    const failing = keys.flatMap((k) => failingOf(tests.get(k)).map((p) => ({ k, p, cell: tests.get(k).cells[p] })));
    const testRows = keys.map((k) => {
      const t = tests.get(k), others = keys.filter((o) => o !== k);
      return {
        test: k, counted: countedOf(t.cells, isTried(k)),
        similarityToGroup: others.length && traits.has(k) ? round4(averageTo(alike, k, others)) : null,
        tags: [...(t.tags ?? [])], lossyReasons: [...(t.lossyReasons ?? [])],
        // A passing cell keeps its history rows too; the group's `tried` counts failing cells only.
        cells: Object.fromEntries(PLATFORMS.filter((p) => t.cells[p]).map((p) => {
          const { ssim, pass, vetoes = null, blank = null } = t.cells[p];
          return [p, { ssim, pass, vetoes: vetoes && [...vetoes], blank, tried: rowsOf(k, p) }];
        })),
      };
    });
    const riskRows = [];
    for (const k of allKeys) {
      const passing = passingOf(tests.get(k));
      if (passing.length === 0) continue;                     // a failing cell cannot be broken by a fix
      const others = keys.filter((o) => o !== k);
      const similarity = traits.has(k) && others.length ? averageTo(alike, k, others) : null;
      if (!inGroup.has(k) && !inFamily.has(familyOf(k)) && !(similarity >= RULE.joinAt)) continue;
      const cells = Object.fromEntries(passing.map((p) => [p, tests.get(k).cells[p].ssim]));
      riskRows.push({ test: k, similarity: similarity === null ? null : round4(similarity), cells });
    }
    const why = { score: 0, veto: 0, both: 0, unknown: 0 };
    for (const f of failing) why[whyOf(f.cell)]++;
    return {
      rank: 0, tied: false,                                   // set once all groups are ordered
      name: families.length > 1 ? `${families[0]} +${families.length - 1}` : families[0],
      linkedBy: keys.length === 1 ? 'single' : families.length === 1 ? 'name' : 'mixed',
      families, counted: testRows.reduce((sum, t) => sum + t.counted, 0),
      failing: failing.length,
      tried: count(failing, (f) => rowsOf(f.k, f.p).length > 0),
      blank: count(failing, (f) => f.cell.blank === true),
      platforms: Object.fromEntries(PLATFORMS.map((p) => [p, count(failing, (f) => f.p === p)])),
      why, share: sharedTraits(keys, traits, stats),
      atRisk: { cells: riskRows.reduce((sum, r) => sum + Object.keys(r.cells).length, 0), tests: riskRows },
      tests: testRows,
    };
  };

  const groups = groupTests(failingKeys, traits, stats).map(describe)
    .sort((a, b) => b.counted - a.counted || b.failing - a.failing || byText(a.tests[0].test, b.tests[0].test));
  const level = (a, b) => a && b && a.counted === b.counted && a.failing === b.failing;
  groups.forEach((g, i) => {
    g.tied = Boolean(level(g, groups[i - 1]) || level(g, groups[i + 1]));
    g.rank = level(g, groups[i - 1]) ? groups[i - 1].rank : i + 1;
  });

  return { groups, ...sideLists(tests, failingKeys), history: triedRows ? historyOf(tests, triedRows) : null };
}

// Two lists that cut across the groups: pictures with nothing drawn, and tests that only a rule fails.
function sideLists(tests, failingKeys) {
  const nothingDrawn = [], failedOnlyByRule = [];
  for (const k of failingKeys) {
    const { cells, tags } = tests.get(k), failing = failingOf(tests.get(k));
    const blank = failing.filter((p) => cells[p].blank === true);
    if (blank.length) nothingDrawn.push({ test: k, platforms: blank, tags: [...(tags ?? [])] });
    if (failing.every((p) => units(cells[p].ssim) >= BAR_UNITS)) {
      const lists = failing.map((p) => cells[p].vetoes ?? null);
      // One unreadable list makes the combination unknown, which is null and never "no veto".
      failedOnlyByRule.push({ test: k, vetoes: lists.includes(null) ? null : [...new Set(lists.flat())].sort(byText) });
    }
  }
  return { nothingDrawn, failedOnlyByRule };
}

// What became of the cells in the history file. Distinct cells: one listed under two attempts counts once.
function historyOf(tests, rows) {
  const cells = new Map(rows.map((r) => [`${r.test}|${r.platform}`, { test: r.test, platform: r.platform }]));
  const all = [...cells.values()].sort((a, b) => byText(a.test, b.test) || PLATFORMS.indexOf(a.platform) - PLATFORMS.indexOf(b.platform));
  const now = ({ test, platform }) => tests.get(test)?.cells[platform];
  return {
    failingTried: count(all, (c) => now(c) && !now(c).pass),
    passingNow: count(all, (c) => now(c)?.pass),
    notScored: all.filter((c) => !now(c)),
  };
}
