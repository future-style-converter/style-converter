// target-picker-print.mjs — the words of the target picker: the table on stdout, its legend, the JSON file and
// the note file's two allowed texts. Pure: strings in, strings out; no file, process or clock.
//
// Why it is separate: the reader of this table is a lane planner, not a specialist. Every word below was fixed in
// results/target-picker/DESIGN.md sections 4, 6 and 7 (DESIGN-AMENDMENTS.md C, F and G win) so that the table
// cannot promise more than was measured. Words changed after the reviews, and why: results/target-picker/notes/
// fix-cli-print-html.md. The HTML page reuses these pieces, so that
// the table and the page cannot say different things.
import { PASS_BAR, RULE } from './target-picker-lib.mjs';
import { PLATFORMS } from './gate-common.mjs';

export const PLATFORM_NAMES = { web: 'web', ios: 'iOS', android: 'Android' };
// Below this sorting number most groups are single tests, so their order says little (DESIGN.md section 4).
const ORDER_FLOOR = 4;
const LARGEST = 5;                                             // "largest groups not shown above": at most this many

// Names come from outside the tool. A line break or an escape code in one would break the table in two, and a
// text-direction mark would show it in another order. Ranges of code points that are printed as "?":
const HIDDEN = [[0, 31], [127, 159], [0x61c, 0x61c], [0x200e, 0x200f], [0x2028, 0x202e], [0x2066, 0x2069]];
const printable = (ch) => { const c = ch.codePointAt(0); return !HIDDEN.some(([from, to]) => c >= from && c <= to); };
export const clean = (text) => [...String(text)].map((ch) => (printable(ch) ? ch : '?')).join('');
const dateOf = (generatedAt) => (generatedAt === null ? null : clean(generatedAt).slice(0, 10));
const sum = (list, f) => list.reduce((n, x) => n + f(x), 0);
const cellsText = (n) => `${n} cell${n === 1 ? '' : 's'}`;
const testsText = (n) => `${n} test${n === 1 ? '' : 's'}`;

// ── the note file ───────────────────────────────────────────────────────────────────────────────────────
// It is a data file because code lines may not name a wave. Only these texts are allowed, so that nobody can
// soften the verdict of the backtest by editing the note.
export const NOTE_ENDINGS = Object.freeze({
  better: 'the order did better than chance (a fit to known data, not proof; most of it from one wave).',
  notShown: 'the order was NOT shown to beat chance. Use the groups, not the ranks.',
});
export const NOT_CHECKED = 'Groups have not been checked by eye.';

// -> { note, eyeLine: string|null, from, to, better }; throws Error(<what is wrong>).
export function parseNote(text) {
  const lines = text.split('\n');
  if (lines.at(-1) === '') lines.pop();                        // the newline that ends the last line
  const m = /^Backtest on waves (\d+)-(\d+): (.+)$/.exec(lines[0] ?? '');
  if (!m || !Object.values(NOTE_ENDINGS).includes(m[3]) || lines.length > 2) throw new Error('not one of the two allowed notes');
  if (lines.length === 2) {
    const eye = /^Groups were checked from their pictures by reviewer agents: (\d{1,2}) of 15 held\.$/.exec(lines[1]);
    if (!eye || Number(eye[1]) > 15 || String(Number(eye[1])) !== eye[1]) throw new Error('line 2 is not "Groups were checked from their pictures by reviewer agents: <n> of 15 held."');
  }
  return { note: lines[0], eyeLine: lines[1] ?? null, from: Number(m[1]), to: Number(m[2]), better: m[3] === NOTE_ENDINGS.better };
}

// ── one result object, the source of table, JSON and page ───────────────────────────────────────────────
// read: readRun's object; ranked: rankGroups' object; tried: { file, rows, newest } or null (history not read).
export function resultOf(read, ranked, tried) {
  const cells = [...read.tests.values()].flatMap((t) => PLATFORMS.filter((p) => t.cells[p]).map((p) => ({ p, pass: t.cells[p].pass })));
  const { groups, nothingDrawn, failedOnlyByRule, history } = ranked;
  return {
    schema: 'target-picker/1',
    run: read.run, partial: read.partial, generatedAt: read.generatedAt,
    note: 'counted is a sorting number, not a prediction',
    rule: { ...RULE },
    read: {
      sectionsPlanned: read.planned.n, sectionsRead: read.sectionsRead, plannedFrom: read.planned.from, problems: read.problems,
      scored: Object.fromEntries(PLATFORMS.map((p) => [p, cells.filter((c) => c.p === p).length])),
      failing: cells.filter((c) => !c.pass).length,
      failingTests: [...read.tests.values()].filter((t) => Object.values(t.cells).some((c) => !c.pass)).length,
      excludedCells: read.excludedCells,
      documents: read.components.size, withoutDocument: read.withoutDocument, otherWithoutDocument: read.otherWithoutDocument,
      blankUnknown: read.blankUnknown, vetoUnknown: read.vetoUnknown,
    },
    history: tried === null ? null : { file: tried.file, rows: tried.rows.length, newest: tried.newest, ...history },
    groups, nothingDrawn, failedOnlyByRule,
    reasons: read.reasons,                                     // for the PARTIAL line only; toJson leaves it out
  };
}

// `reasons` is the same information as read.problems, already joined into sentences: not part of the schema.
export function toJson({ reasons, ...json }) {
  return `${JSON.stringify(json, null, 1)}\n`;
}

// ── columns: one entry holds the header, the width, the value and the legend, so none can lack one ──────
const slash = (list) => list.join('/');
// "3?" = 3 known, and at least one cell of the group for which it is unknown: a bare 0 would read as "none".
const mark = (n) => (n ? '?' : '');
const blankUnknownOf = (g) => sum(g.tests, (t) => Object.values(t.cells).filter((c) => !c.pass && c.blank === null).length);
export const COLUMNS = [
  { name: 'rank', width: 4, of: (g) => `${g.rank}${g.tied ? '=' : ''}`,
    legend: 'position. 8= means several groups tie for 8th' },
  { name: 'counted', width: 8, of: (g) => g.counted,
    legend: 'only for sorting, not a prediction. For each test: the most platforms that fail with scores within 0.005 of each other, not counting tried or blank ones (at least 1; 0 if every failing platform was tried). Added over the tests of the group' },
  { name: 'failing', width: 8, of: (g) => g.failing,
    legend: 'all failing cells in the group: the most a fix could win here' },
  { name: 'tried', width: 6, of: (g) => g.tried,
    legend: 'failing cells that an earlier wave aimed at and missed, held back or reverted, or that are recorded as not winnable. They add 0 to counted' },
  { name: 'blank', width: 6, of: (g) => `${g.blank}${mark(blankUnknownOf(g))}`,
    legend: 'failing cells where nothing was drawn. They get no same-score credit' },
  { name: 'tests', width: 6, of: (g) => g.tests.length,
    legend: 'failing tests in the group' },
  { name: 'web/iOS/And', width: 13, of: (g) => slash(PLATFORMS.map((p) => g.platforms[p])),
    legend: 'failing cells per platform' },
  { name: 'score/veto/both', width: 17, of: (g) => `${slash([g.why.score, g.why.veto, g.why.both])}${mark(g.why.unknown)}`,
    legend: 'why cells fail: score too low / score fine but a rule fails it (a veto) / both, so two things must be fixed' },
  { name: 'at risk', width: 9, of: (g) => g.atRisk.cells,
    legend: "passing cells in the group's own tests, in tests of the same name family, or in tests with similar documents (average similarity 0.60 or more; 0 = nothing rare in common). A fix might break them. Not the full risk" },
  { name: 'linked', of: (g) => g.linkedBy,
    legend: 'name = names that differ only by a number or letter; mixed = different names joined because their documents are alike, check these first; single = one test' },
];
const GROUP_LEGEND = 'the first name family in the group (test names without their numbers); +2 means that two more families are in it';
const SHARE_LEGEND = 'rare features that all tests of the group have, with the number of documents that have them';
export const LEGEND = [...COLUMNS.map((c) => [c.name, c.legend]), ['group', GROUP_LEGEND], ['share', SHARE_LEGEND]];

// Numbers are right-aligned; the last two columns (linked, group) are words and start in line.
const row = (cell, group) => `${COLUMNS.map((c) => (c.width ? String(cell(c)).padStart(c.width) : `  ${String(cell(c)).padEnd(6)}`)).join('')}  ${group}`;

export function shareText(g) {
  return g.share.length ? g.share.map((s) => `${clean(s.trait)} (${s.documents})`).join(', ') : 'nothing rare';
}

// One line per attempt and kind, oldest first. Failing cells only: a cell that passes now keeps its history in the
// JSON, but it is not in the `tried` column either, and the two must agree.
export function triedLines(g) {
  const seen = new Map();
  for (const t of g.tests) {
    for (const cell of Object.values(t.cells).filter((c) => !c.pass)) {
      for (const h of cell.tried) {
        const id = JSON.stringify([h.date, h.attempt, h.kind]);
        if (!seen.has(id)) seen.set(id, { ...h, cells: 0, sources: new Set() });
        seen.get(id).cells++;
        seen.get(id).sources.add(h.source);
      }
    }
  }
  return [...seen].sort(([a], [b]) => (a < b ? -1 : 1))         // the id starts with the date
    .map(([, h]) => clean(`tried: ${cellsText(h.cells)}, ${h.kind} in ${h.attempt} (${[...h.sources].join(', ')})`));
}

// ── the lines above the table ───────────────────────────────────────────────────────────────────────────
function historyLines(result) {
  const { history: h, generatedAt } = result;
  if (h === null) return ['HISTORY NOT READ: lanes that already failed are not marked and may stand at the top.'];
  const manifest = `this run's manifest is of ${dateOf(generatedAt) ?? 'an unknown date'}.`;
  const first = h.newest === null
    ? `History: ${h.rows} tried rows read; ${manifest} Check that every closed wave has added its rows; this tool cannot tell.`
    : `History: ${h.rows} tried rows read, newest ${h.newest}; ${manifest} If a wave closed after ${h.newest}, check that its rows were added to the tried file; this tool cannot tell.`;
  return [first, `${h.failingTried} failing cells marked tried.`];
}
const scoredOf = (result) => sum(PLATFORMS, (p) => result.read.scored[p]);

// The number counts planned sections only. More than were planned: the log gave a number and no names, so nobody can
// say which ones are the strays, and "2 of 1" would only confuse.
function sectionsText({ read: r, partial }) {
  if (r.sectionsPlanned === null) return `${r.sectionsRead} sections, planned number unknown`;
  if (r.sectionsRead > r.sectionsPlanned) return `${r.sectionsRead} sections with results, ${r.sectionsPlanned} planned (which ones is unknown)`;
  return `${r.sectionsRead} of ${r.sectionsPlanned} planned sections${partial ? ' with results (unplanned ones are not in this number)' : ''}`;
}

export function headerLines(result, { note, eyeLine = null }) {
  const r = result.read, date = dateOf(result.generatedAt), sections = sectionsText(result);
  return [
    ...(result.partial ? [`PARTIAL: ${clean(result.reasons.join('; '))}`] : []),
    `TARGET PICKER  run ${clean(result.run)}  ${sections}, ${date === null ? 'manifest date unknown' : `manifest of ${date}`}, ${scoredOf(result)} cells scored, ${r.failing} failing in ${r.failingTests} tests, ${result.groups.length} groups`,
    ...historyLines(result),
    `A score says how close our picture is to the browser's picture (the reference); 1 = identical. A cell is one test on one platform: it passes with ${PASS_BAR} or more and no rule against it.`,
    'Groups are a guess from test names and similar converted documents. Open the pictures before staffing.',
    '"counted" only sorts this list. It is not a prediction. "failing" is the most a fix could win in the group.',
    note,
    eyeLine ?? NOT_CHECKED,
  ];
}

// "All pass" is only true of a run that passed every completeness check; a partial run says nothing about the rest.
export function nothingToPick(result) {
  if (result.read.failing > 0) return null;
  const n = scoredOf(result), m = result.read.sectionsPlanned;
  return result.partial
    ? `No failing cell among the ${n} that were read, but the run is PARTIAL: this says nothing about the rest.`
    : `Nothing to pick: all ${n} scored cells pass, in ${m} of ${m} planned sections on three platforms.`;
}

// ── the lists after the legend ──────────────────────────────────────────────────────────────────────────
const VETO_WORDS = { presenceFailed: 'presence', colorFailed: 'colour', coverageRatioFailed: 'coverage' };
// Sorted, so that one combination is always spelled one way, in the list and under a picture.
export const vetoText = (vetoes) => (vetoes === null ? 'rule unknown' : vetoes.map((v) => VETO_WORDS[v] ?? clean(v)).sort().join(' + ') || 'rule unknown');

function orderLine(groups) {
  const firm = groups.filter((g) => g.counted >= ORDER_FLOOR);
  if (firm.length === 0) return `The order means little: no group counts more than ${ORDER_FLOOR - 1}.`;
  return `After rank ${firm.at(-1).rank} the order means little: ${groups.length - firm.length} groups count ${ORDER_FLOOR - 1} or fewer.`;
}

function largestLines(rest) {                                  // rest is in rank order, and sort() keeps ties so
  const top = [...rest].sort((a, b) => b.failing - a.failing).slice(0, LARGEST);
  if (top.length === 0) return ['Largest groups not shown above: none, every group is shown.'];
  return ['Largest groups not shown above:',
    ...top.map((g) => `  rank ${COLUMNS[0].of(g)}, counted ${g.counted}, failing ${g.failing}, tried ${g.tried}, tests ${g.tests.length}: ${clean(g.name)}`)];
}

function drawnLines(list, unknown) {
  if (list.length === 0) return [unknown ? `Nothing drawn: unknown for ${unknown} failing cells.` : 'Nothing drawn: no test.'];
  return [`Nothing drawn (${testsText(list.length)}${unknown ? `; unknown for ${unknown} failing cells` : ''}):`, '  These are not claimed to share a cause.', ...list.map((t) => {
    const tags = t.tags.length ? `; tags: ${t.tags.map(clean).join(', ')}` : '';
    return `  ${clean(t.test)}: ${t.platforms.map((p) => PLATFORM_NAMES[p]).join(', ')}${tags}`;
  })];
}

// The three rules in plain words (inject-wpt-block.mjs computeWptPass has the full story).
export const RULE_WORDS = 'presence = the reference shows something and our picture is nearly empty; colour = the colours differ too much; coverage = far more or far less is drawn than in the reference.';
function ruleLines(list) {
  if (list.length === 0) return ['Failed only by a rule: no test.'];
  const byRule = new Map();
  for (const t of list) {
    const text = vetoText(t.vetoes);
    byRule.set(text, [...(byRule.get(text) ?? []), t.test]);
  }
  const sorted = [...byRule].sort(([a, x], [b, y]) => y.length - x.length || (a < b ? -1 : 1));
  return [`Failed only by a rule (${testsText(list.length)}):`, '  Check first whether the rule or the picture is wrong.', `  ${RULE_WORDS}`,
    ...sorted.flatMap(([rule, tests]) => [`  ${rule} (${tests.length}):`, ...tests.map((t) => `    ${clean(t)}`)])];
}

// Each line only when its number is not zero: an unknown is said, never shown as 0 or as "no".
export function unknownLines(result) {
  const r = result.read, h = result.history, why = sum(result.groups, (g) => g.why.unknown), lines = [];
  if (r.withoutDocument.length) lines.push(`Failing tests without a converted document, grouped by name only: ${r.withoutDocument.length}: ${r.withoutDocument.map(clean).join(', ')}`);
  if (r.otherWithoutDocument) lines.push(`Tests without a failing cell that have no converted document: ${r.otherWithoutDocument}; "at risk" may be too low.`);
  if (r.excludedCells) lines.push(`Cells that the scorer leaves out on purpose, neither passing nor failing here: ${r.excludedCells}.`);
  if (r.vetoUnknown) lines.push(`Failing cells without readable rule results: ${r.vetoUnknown}.`);
  if (r.blankUnknown) lines.push(`Failing cells for which it is unknown whether anything was drawn ("?" in the blank column): ${r.blankUnknown}.`);
  if (why) lines.push(`Failing cells whose reason is unknown ("?" in the score/veto/both column): ${why}.`);
  if (h?.passingNow) lines.push(`Tried cells that pass now: ${h.passingNow}.`);
  if (h?.notScored.length) lines.push(`Tried cells not scored in this run (${result.partial ? 'the run is PARTIAL: their section may not have been read' : 'perhaps a renamed test'}): ${h.notScored.length}: ${h.notScored.map((c) => `${clean(c.test)} ${c.platform}`).join(', ')}`);
  return lines;
}
export const NOT_KNOWN = 'Not known to this tool: the cause, the files to change, the effort. A cell that is not marked tried means only that no record was found.';

// ── the table ───────────────────────────────────────────────────────────────────────────────────────────
export function renderTable(result, { top, note, eyeLine = null }) {
  const lines = [...headerLines(result, { note, eyeLine }), ''];
  const block = (list) => { if (list.length) lines.push(...list, ''); };
  const nothing = nothingToPick(result);
  if (nothing) {                                               // no rows: a legend for an empty table would only confuse
    block([nothing]);
    block(unknownLines(result));
  } else {
    const shown = result.groups.slice(0, top), indent = ' '.repeat(8);
    lines.push(row((c) => c.name, 'group'));
    for (const g of shown) {
      lines.push(row((c) => c.of(g), clean(g.name)), `${indent}share: ${shareText(g)}`, ...triedLines(g).map((l) => indent + l));
    }
    lines.push('');
    const wide = Math.max(...LEGEND.map(([name]) => name.length));
    block(['What the columns mean:', ...LEGEND.map(([name, text]) => `  ${name.padEnd(wide)}  ${text}`)]);
    block([orderLine(result.groups)]);
    block(largestLines(result.groups.slice(top)));
    block(drawnLines(result.nothingDrawn, result.read.blankUnknown));
    block(ruleLines(result.failedOnlyByRule));
    block(unknownLines(result));
  }
  lines.push(NOT_KNOWN);
  return `${lines.join('\n')}\n`;
}

// ── the backtest, in words ──────────────────────────────────────────────────────────────────────────────
// r: the object backtest() returns. It judges the ORDER on past waves; it never says that a new wave will win.
export function renderBacktest(r, file) {
  const n = (x) => x.toFixed(2), judged = r.waves.filter((w) => w.judged).map((w) => w.wave);
  const head = ['wave', 'failing', 'won', 'picker', 'random mean', 'random high', 'by size', 'first 20', 'by name', 'judged'];
  const line = (list) => list.map((x, i) => String(x).padStart(i === 0 ? 5 : head[i].length + 2)).join('');
  const rows = r.waves.map((w) => line([w.wave, w.failing, w.wins, n(w.picker), n(w.randomMean), n(w.randomHigh), n(w.size), n(w.firstGroups), n(w.families), w.judged ? 'yes' : 'no']));
  return `${[
    `BACKTEST  ${clean(file)}  waves ${judged.join(', ')} judged, first ${r.budget} failing cells of each wave, ${r.shuffles} random orders, seed ${r.seed}`,
    'Cells won inside those first cells, by the order of the picker and by other orders of the same groups.',
    'The grouping and the order were chosen on these same waves: a pass means they fit the past, not that they are proven.',
    '', line(head), ...rows, '',
    'failing = failing cells before the wave. won = those that the wave made pass. picker and the other orders = won cells',
    `among the first ${r.budget} failing cells of that order. A group, or groups of equal rank, cut at ${r.budget} count in part, hence the decimals.`,
    'random high = 95 of 100 random orders win no more than this. by size = groups ordered by failing cells only.',
    'first 20 = won in the first 20 groups. by name = test name families ordered by failing cells. Both are information only.',
    '', ...r.rules.map((x, i) => `rule ${i + 1}, ${x.name}: ${x.holds ? 'holds' : 'FAILS'} (picker ${n(x.picker)}, must be more than ${n(x.mustExceed)})`),
    `For information, waves ${r.later.waves.join(', ')} without the first: picker ${n(r.later.picker)}, random mean ${n(r.later.randomMean)}, random high ${n(r.later.randomHigh)}.`,
    '', r.holds ? 'Verdict: the order ranks usefully on past data.' : 'Verdict: it does not. The order was not shown to rank usefully on past data.',
  ].join('\n')}\n`;
}
