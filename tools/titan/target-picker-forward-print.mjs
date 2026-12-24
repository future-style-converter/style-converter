// target-picker-forward-print.mjs — the words of the forward check. Pure: objects in, text out.
//
// Why it is separate: whoever reads these tables wants to know whether to trust the picker's order. The words must not
// promise more than was counted, and must say each time that aiming at the first groups is not the same as winning there.
// The rule and its numbers are in target-picker-forward-rule.mjs.
import { clean } from './target-picker-print.mjs';

export const NOTICE = 'This is a count after the fact, not a forecast. Lanes from the first 20 groups were aimed there on purpose, so "wins inside the first 20" alone proves nothing: only the per-lane comparison does.';
const WORDS = 'A wave is one round of fixes, a lane is one fix stream inside it, a cell is one test on one platform.';
const PAST_NOTE = '3.5 is the past figure: 45 cells from 13 lanes that predicted a gain, waves 53 to 55. It counted every net gain of a wave; here only target cells count, which makes the bar harder to pass, not easier.';
export const VERDICTS = {
  keep: 'Verdict: keep the order.',
  drop: 'Verdict: drop the order; keep groups, pages and history.',
  'not tested': 'Verdict: not tested.',
};

const plural = (n, word) => `${n} ${word}${n === 1 ? '' : 's'}`;
// The items stand two spaces further in than their title.
const listOf = (title, items) => (items.length ? [`${title}: ${items.length}`, ...items.map((x) => `${title.startsWith(' ') ? '    ' : '  '}${clean(x)}`)] : [`${title}: none`]);
const laneCell = (x) => `${x.lane}: ${x.cell}`;
// Columns: words to the left, numbers to the right, as wide as their longest entry.
function table(head, rows) {
  const all = [head, ...rows.map((r) => r.map((x) => clean(x)))], wide = head.map((_, i) => Math.max(...all.map((r) => r[i].length)));
  return all.map((r, n) => r.map((x, i) => (typeof (rows[n - 1] ?? rows[0])[i] === 'number' ? x.padStart(wide[i]) : x.padEnd(wide[i]))).join('  ').trimEnd());
}
const done = (lines) => `${lines.join('\n')}\n`;
// Two things about the planning that a reader of the wins or of the verdict must still see. of: a class or a won file.
const planning = (of) => [
  ...(of.ranking.history ? [] : [`Wave ${of.wave}: the ranking was made with --no-history: lanes that failed before may stand at its top.`]),
  ...(of.plan.probed ? [`Wave ${of.wave}: the plan already held reverts from a device run when it was classed, so it was not the plan as first written.`] : []),
];

export function renderClass(c) {
  const total = (k) => c.lanes.reduce((n, l) => n + l.left[k], 0), none = c.lanes.filter((l) => l.class === 'none').map((l) => l.lane);
  return done([
    `FORWARD CHECK, step 1: the lanes of wave ${c.wave}, classed from the ranking of run ${clean(c.ranking.run)}`, WORDS, NOTICE, '',
    ...table(['lane', 'target cells', 'in the first 20 groups', 'class'], c.lanes.map((l) => [l.lane, l.targets.length, l.inFirstGroups, l.class])), '',
    'target cells = cells that fail in the ranking\'s run and that the plan predicts to pass.',
    'picker = more than half of them are in groups ranked 20 or less ("20=" counts as 20). other = half or fewer. none = no target cell.', '',
    'Left out:',
    `  lanes without a target cell: ${none.length ? none.map(clean).join(', ') : 'none'}`,
    `  rows that predict no pass: ${total('staysFailing')}`,
    `  rows for cells that pass already by the plan's own words, and do not fail in the ranking: ${total('alreadyPassing')}`,
    `  rows the plan marks as not about a scored cell: ${total('notCells')}`,
    ...listOf('  rows said to fail now, but the test is in no group of the ranking (it passed, was not scored, or the name is wrong)', c.leftOut.noGroup.map(laneCell)),
    ...listOf('  rows said to fail now, but that cell does not fail in the ranking (another platform of the test does)', c.leftOut.notFailing.map(laneCell)),
    ...(c.planSaysPass.length ? listOf('Counted as target cells although the plan says they pass now; the ranking decides', c.planSaysPass.map(laneCell)) : []),
    ...planning(c),
  ]);
}

// What --replace changed, so that a class or a count never changes without a word. Two target lists of the same length
// can hold different cells, and two equal counts different wins, so each cell is compared: its rank and, in a won file, its result.
export function renderReplaced(old, now) {
  const of = (file) => new Map((Array.isArray(file.lanes) ? file.lanes : []).map((l) => [l?.lane, {
    words: [l?.class, plural(l?.targets?.length ?? 0, 'target cell'), ...(l?.won === undefined ? [] : [`won ${l.won}`])].join(', '),
    cells: new Map((Array.isArray(l?.targets) ? l.targets : []).map((t) => [t?.cell, [`rank ${t?.rank}`, ...(t?.now === undefined ? [] : [t.now])].join(', ')])),
  }]));
  const before = of(old), after = of(now), none = { words: 'not there', cells: new Map() }, lanes = [];
  for (const lane of new Set([...before.keys(), ...after.keys()])) {
    const a = before.get(lane) ?? none, b = after.get(lane) ?? none;
    const cells = [...new Set([...a.cells.keys(), ...b.cells.keys()])].filter((c) => a.cells.get(c) !== b.cells.get(c));
    if (a.words === b.words && cells.length === 0) continue;
    lanes.push([`${lane}: ${a.words} -> ${b.words}`, ...cells.map((c) => `${c} (${a.cells.get(c) ?? 'no target'} -> ${b.cells.get(c) ?? 'no target'})`)].join('; '));
  }
  return done(['It replaced a file with other content.', ...listOf('Lanes that differ', lanes),
    ...(now.classFile ? [] : ['If the closing run exists already, this file is no longer what was written at planning time.'])]);
}

export function renderClose(w) {
  const lanes = w.lanes.filter((l) => l.class !== 'none'), missing = lanes.flatMap((l) => l.targets.filter((t) => t.now === 'not scored').map((t) => `${l.lane}: ${t.cell}`));
  const side = (cls) => { const of = lanes.filter((l) => l.class === cls); return `${cls} lanes: ${of.length}, won ${plural(of.reduce((n, l) => n + l.won, 0), 'cell')}`; };
  const info = w.information;
  return done([
    `FORWARD CHECK, step 2: wave ${w.wave}, closing run ${clean(w.closing.run)}, against the ranking of run ${clean(w.ranking.run)}`,
    `Closing run of record: ${clean(w.closing.name)} (from ${clean(w.closing.record.file)})`, WORDS, NOTICE, '',
    ...table(['lane', 'class', 'target cells', 'won'], w.lanes.map((l) => [l.lane, l.class, l.targets.length, l.won])), '',
    'won = target cells, as written down at planning time, that pass in the closing run. A lane that was reverted wins what passes.',
    `${side('picker')}. ${side('other')}. Lanes of class none are left out.`,
    `Classes from ${clean(w.classFile.file)}, sha256 ${w.classFile.sha256}: compare it with the committed file.`, ...planning(w), '',
    'For information only; none of this enters the verdict:',
    ...listOf('Target cells without a score in the closing run, so not won', missing),
    ...listOf('Cells that are a target of more than one lane, counted in each', info.sharedTargets),
    ...listOf('Cells that failed then and pass now, but were nobody\'s target', info.gainedOutside),
    ...listOf('Cells that fail now and did not fail then: lost, or without a score then (the ranking does not say which)', info.failingNew),
  ]);
}

const average = ({ lanes, won }) => (lanes === 0 ? 'no lane' : `${plural(won, 'cell')} / ${plural(lanes, 'lane')} = ${(won / lanes).toFixed(2)}`);
const day = (at) => clean(at).slice(0, 10);
const missingIn = (w) => w.lanes.reduce((n, l) => n + l.targets.filter((t) => t.now === 'not scored').length, 0);
export function renderVerdict(r, waves) {
  const given = r.waves.length, between = Array.from({ length: r.waves.at(-1) - r.waves[0] }, (_, i) => r.waves[0] + i).filter((n) => !r.waves.includes(n));
  return done([
    `FORWARD CHECK, step 3: the verdict over ${given === 1 ? 'wave' : 'waves'} ${r.waves.join(', ')}`, WORDS, NOTICE, '',
    ...table(['wave', 'lane', 'class', 'target cells', 'won'], waves.flatMap((w) => w.lanes.filter((l) => l.class !== 'none').map((l) => [String(w.wave), l.lane, l.class, l.targets.length, l.won]))), '',
    'What was compared; hold the class files against their commits from planning time:',
    ...waves.map((w) => `  wave ${w.wave}: ranking of ${clean(w.ranking.run)} (${day(w.ranking.generatedAt)}), closing run ${clean(w.closing.name)} (${day(w.closing.generatedAt)}, from ${clean(w.closing.record.file)}), target cells without a score ${missingIn(w)}, ${clean(w.classFile.file)} sha256 ${w.classFile.sha256}`),
    ...waves.flatMap(planning),
    ...(between.length ? [`NOT GIVEN: ${between.length === 1 ? 'wave' : 'waves'} ${between.join(', ')}. The check is on the next planned waves in a row; say why ${between.length === 1 ? 'it was' : 'they were'} left out.`] : []), '',
    `picker lanes: ${r.picker.lanes} (at least 6 are needed). won per lane: ${average(r.picker)}`,
    `other lanes: ${r.other.lanes} (at least 3 are needed). won per lane: ${average(r.other)}`,
    `lanes without a target cell, left out: ${r.none}`, '',
    'To keep the order, picker lanes must win more than 3.5 cells each on average AND more per lane than the other lanes.', PAST_NOTE,
    'Lanes are chosen by people: weak "other" lanes would flatter the picker, and so do large groups, which offer more cells to win. Two or three waves are a small sample.',
    ...(given === 1 ? ['ONE WAVE ONLY: the check needs two waves. This is a count so far, not a result.'] : []),
    ...(r.enoughLanes || given === 1 ? [] : [given < 3 ? 'Too few lanes. One more wave may be added, up to three in all.' : 'Too few lanes after three waves. This is final: the order stays unproven.']), '',
    VERDICTS[r.verdict],
  ]);
}
// The one line on stderr that goes with exit code 2. It does not say REFUSED: the files were read, and the table is printed.
export const notTestedLine = (r) => `NOT TESTED — ${plural(r.waves.length, 'wave')} (2 needed), ${plural(r.picker.lanes, 'picker lane')} (6 needed) and ${plural(r.other.lanes, 'other lane')} (3 needed): too few to judge (exit 2)`;
