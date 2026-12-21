// tools/titan/cell-rows.mjs — the pure half of tools/titan/cells.mjs: cell
// rows of a loaded gate run, the plain-text term matcher, and the three text
// formats the per-wave cell read-outs printed.
//
// Why this file exists: three per-wave scripts read the cells of a run with
// the scorer's own loader (score-gate.mjs loadRun) and differed only in how
// they printed them — and each was re-forked per wave because it wrote its
// output beside itself. Their formatting is kept here byte for byte, with no
// fs and no process, so the formats are unit-tested on synthetic runs and the
// CLI (cells.mjs) is only argv → loadRun → these functions → files.
//
// Provenance (formats reproduced byte for byte):
//   lookup  tools/titan/results/wave52-gate/cells.mjs
//           (git blob 56f29fa15abd3c39290c36b4a100c039d8083a57)
//   json    tools/titan/results/wave55-plan/snapshot-cells.mjs
//           (git blob 7785407668a2d7de8eb232453e30fd1580e0116e; the wave-54
//           copy differs only in its header and default run)
//   tsv     the campaign tree's wave56-plan/cells.mjs, untracked there on
//           2026-12-18 (git hash-object 1addf14794406af38d85564a515956ca760561ce),
//           vendored as tools/titan/fixtures/cells/wave56/cells.mjs.txt
//
// Every function takes a run as score-gate.mjs loadRun returns it:
//   { sections: { [sec]: { cells: Map<"css/<sec>/<path>.html|<platform>", {ssim, pass}>, testsListed } } }
// loadRun already applies the scorer idiom (numeric ssim, not scoreExcluded),
// so a cell that reaches these functions IS scored; nothing here re-derives it.

// The platforms in the order every per-wave format prints them.
const ORDER = ['web', 'ios', 'android'];

// Split a cell key "<test>|<platform>" at its LAST "|": the platform never
// holds one, a test name may (the per-wave copies' split('|') then read a
// piece of the name as the platform and crashed). Same result as split('|')
// for every key without a "|" in the name, i.e. every key in the records.
export function splitKey(key) {
  const cut = key.lastIndexOf('|');
  return [key.slice(0, cut), key.slice(cut + 1)];
}

// The first cell key whose test name holds a tab or a newline, or null. The
// TSV is tab/newline-delimited and the summary re-splits its rows on tabs, so
// such a name would corrupt both silently; the CLI refuses instead.
export function tsvUnsafeKey(run) {
  for (const s of Object.values(run.sections)) {
    for (const k of s.cells.keys()) {
      const [test] = splitKey(k);
      if (test.includes('\t') || test.includes('\n') || test.includes('\r')) return k;
    }
  }
  return null;
}

// A fresh [passing, measured] counter per platform (the per-wave scripts'
// own `{ web: [0, 0], … }` shape, which the JSON dump publishes as-is).
function counters() {
  return { web: [0, 0], ios: [0, 0], android: [0, 0] };
}

// Count one cell into a counter table.
function count(tot, platform, pass) {
  tot[platform][1]++;
  if (pass) tot[platform][0]++;
}

// Parse lookup terms: `|` separates alternatives; within one, space-separated
// words must ALL occur. Lower-cased here so matching is case-insensitive.
// Plain substrings, never a RegExp built from the argument (CodeQL
// js/regex-injection, the wave-52 fix). The whitespace split is a fixed
// pattern on the argument, which cannot backtrack.
export function parseTerms(terms) {
  return String(terms ?? '').split('|')
    .map((alt) => alt.trim().toLowerCase().split(/\s+/).filter(Boolean))
    .filter((words) => words.length);
}

// True when a cell key matches any alternative (every word a substring).
export function matchesTerms(alternatives, key) {
  const k = key.toLowerCase();
  return alternatives.some((words) => words.every((w) => k.includes(w)));
}

// The lookup table (wave52-gate/cells.mjs): one line per key that matches in
// ANY run, keys in default sort order; one "P|f <ssim>" column per run in the
// order given, "—" where the run did not score the cell. `loaded` is a list
// of runs (loadRun results). The line is console.log(a, b) of the frozen
// copy, i.e. the two parts joined by ONE space.
export function lookupLines(loaded, terms) {
  const alternatives = parseTerms(terms);
  const keys = new Set();
  for (const run of loaded) {
    for (const s of Object.values(run.sections)) {
      for (const k of s.cells.keys()) if (matchesTerms(alternatives, k)) keys.add(k);
    }
  }
  return [...keys].sort().map((k) => {
    const row = loaded.map((run) => {
      // A key names its section, so at most one section holds it; the frozen
      // copy took the first hit in section order, and so does this.
      for (const s of Object.values(run.sections)) {
        const c = s.cells.get(k);
        if (c) return `${c.pass ? 'P' : 'f'} ${c.ssim}`;
      }
      return '—';
    });
    return `${k.replace('css/', '').padEnd(78)} ${row.map((x) => x.padEnd(9)).join(' → ')}`;
  });
}

// The watch-line form of one cell, "<sec>/<path>.html <platform>": the test
// name with only a LEADING "css/" dropped (startsWith, the frozen /^css\//
// regex). The JSON dump below keys its cells this way, and so do the
// hand-written cell reviews (wave54/55-gate/final/cell-review.json `gained`).
export function watchKey(test, platform) {
  return `${test.startsWith('css/') ? test.slice(4) : test} ${platform}`;
}

// The two spellings a score-gate.mjs record cell ({sec, test, platform}) is
// written in: the watch-line form above, and the record's own per-cell-list
// form "<sec>/<test> <platform>" (= "<sec>/css/<sec>/<path>.html <platform>",
// the prefix corpus-snapshot prints for every gained cell). Both are exact
// strings built from the cell itself: a review key is matched to a cell only
// when it equals one of them (no substring or case-folded match).
export function recordCellSpellings(c) {
  return [watchKey(c.test, c.platform), `${c.sec}/${c.test} ${c.platform}`];
}

// Normalise a review's keys against a record's cells. Returns, in review key
// order, { covered: Map<watchKey, reviewKey>, offRecord: [reviewKey…] (no
// cell of `cells` has that spelling), duplicate: [reviewKey…] (a second key
// for a cell already covered, e.g. both spellings) } plus `uncovered`, the
// watch keys of `cells` no review key names, in record order.
export function matchReviewKeys(cells, reviewKeys) {
  const bySpelling = new Map();
  for (const c of cells) for (const s of recordCellSpellings(c)) bySpelling.set(s, watchKey(c.test, c.platform));
  const covered = new Map();
  const offRecord = [];
  const duplicate = [];
  for (const k of reviewKeys) {
    const id = bySpelling.get(k);
    if (id === undefined) offRecord.push(k);
    else if (covered.has(id)) duplicate.push(k);
    else covered.set(id, k);
  }
  const uncovered = cells.map((c) => watchKey(c.test, c.platform)).filter((id) => !covered.has(id));
  return { covered, offRecord, duplicate, uncovered };
}

// The JSON dump (wave55-plan/snapshot-cells.mjs): every scored cell keyed in
// the watch-line form "<sec>/<path>.html <platform>" (leading "css/" dropped)
// → "P|f <ssim>" (the raw number, not rounded), plus per-platform
// [passing, scored] totals. Key order is section order, then the run's own
// cell order — JSON key order is part of the bytes.
export function jsonDump(runId, run) {
  const cells = {};
  const totals = counters();
  for (const s of Object.values(run.sections)) {
    for (const [key, c] of s.cells) {
      const [test, platform] = splitKey(key);
      cells[watchKey(test, platform)] = `${c.pass ? 'P' : 'f'} ${c.ssim}`;
      count(totals, platform, c.pass);
    }
  }
  const text = JSON.stringify({ run: runId, totals, cells }, null, 0) + '\n';
  const summary = `${runId}: ${Object.keys(cells).length} scored cells — ${ORDER.map((p) => `${p} ${totals[p][0]}/${totals[p][1]}`).join(' · ')}`;
  return { text, totals, count: Object.keys(cells).length, summary };
}

// The TSV + summary dump (wave56-plan/cells.mjs). TSV rows: section, test
// (with its "css/" prefix), platform, PASS|FAIL, ssim to 4 decimals; cells
// sorted per section by the frozen copy's own `[...entries()].sort()` (array
// pairs sort by their string form, which orders by key — kept verbatim so no
// tie-break can differ). The summary: per-section and total passing/measured
// per platform, then the failing cells grouped by test.
export function tsvDump(runId, run) {
  const rows = [];
  const tot = counters();
  const lines = [];
  for (const [sec, s] of Object.entries(run.sections)) {
    const per = counters();
    for (const [key, cell] of [...s.cells.entries()].sort()) {
      const [test, platform] = splitKey(key);
      rows.push([sec, test, platform, cell.pass ? 'PASS' : 'FAIL', cell.ssim.toFixed(4)].join('\t'));
      count(per, platform, cell.pass);
      count(tot, platform, cell.pass);
    }
    lines.push(`${sec.padEnd(24)} web ${per.web.join('/')}  ios ${per.ios.join('/')}  android ${per.android.join('/')}  (tests listed ${s.testsListed})`);
  }
  const total = `TOTAL                    web ${tot.web.join('/')}  ios ${tot.ios.join('/')}  android ${tot.android.join('/')}`;
  // Failing cells grouped by (section, test), platforms side by side, in row
  // order (a Map keeps first-seen order, as the frozen copy relied on).
  const failing = new Map();
  for (const r of rows) {
    const [sec, test, platform, verdict, ssim] = r.split('\t');
    if (verdict !== 'FAIL') continue;
    const k = `${sec}\t${test}`;
    if (!failing.has(k)) failing.set(k, []);
    failing.get(k).push(`${platform} ${ssim}`);
  }
  const failLines = [...failing.entries()].map(([k, v]) => {
    const [sec, test] = k.split('\t');
    return `${sec.padEnd(24)} ${test.startsWith('css/') ? test.slice(4) : test}  [${v.join(', ')}]`;
  });
  const failCount = rows.filter((r) => r.includes('\tFAIL\t')).length;
  const tsv = rows.join('\n') + '\n';
  // The header names the loader by its tracked path, as the frozen copy did.
  const summary = [`# ${runId} — passing / measured per platform (tools/titan/score-gate.mjs loadRun)`, ...lines, total, '',
    `# failing cells: ${failCount} over ${failing.size} tests`, ...failLines].join('\n') + '\n';
  return { tsv, summary, total, cellsLine: `cells ${rows.length}, failing ${failCount} over ${failing.size} tests` };
}
