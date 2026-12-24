// target-picker-forward-rule.mjs — the rule of the forward check, and nothing else. Pure: objects in, objects out.
//
// Why it is separate: the rule was fixed before any wave was classed by it (results/target-picker/DESIGN-AMENDMENTS.md F9
// and I). Whoever wants to know whether it was changed later has this one short file to compare. Reading the files is in
// target-picker-forward-files.mjs, the commands are in target-picker-forward.mjs.
import { PLATFORMS } from './gate-common.mjs';
import { byText } from './target-picker-sections.mjs';

// Changing a number here after a wave was classed makes the check worthless.
export const FIRST_GROUPS = 20;                                // a "picker" lane aims at groups of this rank number or less
export const MIN_LANES = Object.freeze({ picker: 6, other: 3 });
export const MIN_WAVES = 2;                                    // the check is on the next two planned waves,
export const MAX_WAVES = 3;                                    // and a third only when those have too few lanes
export const LAST_KNOWN_WAVE = 55;                             // the rule was written after this wave: it is no test of it
export const PAST = Object.freeze({ cells: 7, lanes: 2 });     // 3.5 cells per lane, as whole numbers so that 3.5 is exact

export const CLASS_SCHEMA = 'target-picker-forward-class/1';
export const WON_SCHEMA = 'target-picker-forward-won/1';

// A wave as a number, however it was written ("57" and 57 are one wave), or null.
export function waveOf(value) {
  if (typeof value === 'string' && /^\d{1,4}$/.test(value)) return Number(value);
  return Number.isInteger(value) && value > 0 ? value : null;
}

// "css/<sec>/<path>.html <platform>" from the plan's spelling, which leaves out "css/". Null when it is not one cell.
export function cellOf(text) {
  const parts = typeof text === 'string' ? text.split(' ') : [];
  if (parts.length !== 2 || !PLATFORMS.includes(parts[1])) return null;
  const test = parts[0].startsWith('css/') ? parts[0] : `css/${parts[0]}`, names = test.split('/');
  return test.endsWith('.html') && names.length >= 3 && !names.includes('') ? { test, platform: parts[1] } : null;
}
export const sectionOf = (cell) => cell.split('/')[1];

// "P" or "f", the letter a plan starts a "from" or "to" text with. Null for everything else, and for a text that starts
// with a letter but then says two things ("f 0.93 -> P 0.97", "P 0.95 or f") or takes it back ("P unlikely"). What
// stands in brackets is explanation ("P 0.97 (f 0.93 before)"); an arrow is refused there too ("(f->P possible)").
const TAKEN_BACK = /^[Pf][ ,;]+(?:unlikely|possible|possibly|maybe|perhaps|not|or|if|unless)\b/i;
export function outcomeOf(text) {
  const m = typeof text === 'string' ? /^([Pf])(?=$|[ ,;])/.exec(text) : null;
  if (!m || /->|→/.test(text) || TAKEN_BACK.test(text)) return null;
  const other = m[1] === 'P' ? 'f' : 'P', said = text.replace(/\([^()]*\)/g, ' ');
  return new RegExp(`(?:^|[^A-Za-z0-9])${other}(?![A-Za-z0-9])`).test(said) ? null : m[1];
}

// ── class (rule b) ──────────────────────────────────────────────────────────────────────────────────────
const inFirst = (targets) => targets.filter((t) => t.rank <= FIRST_GROUPS).length;
// More than half, not half: 2 of 4 is an "other" lane. A tied rank such as "20=" is stored as the number 20.
export function classOf(targets) {
  if (targets.length === 0) return 'none';
  return inFirst(targets) * 2 > targets.length ? 'picker' : 'other';
}

export const failingOf = (ranking) => [...ranking.tests].flatMap(([test, t]) => PLATFORMS.filter((p) => t.cells[p] === false).map((p) => `${test} ${p}`)).sort(byText);

export function classLanes(ranking, plan) {
  const noGroup = [], notFailing = [], planSaysPass = [];
  const lanes = plan.lanes.map(({ lane, rows, notCells }) => {
    const targets = [], left = { staysFailing: 0, alreadyPassing: 0, notCells };
    for (const { test, platform, from, to } of rows) {
      const cell = `${test} ${platform}`, known = ranking.tests.get(test);
      if (to === 'f') { left.staysFailing++; continue; }
      if (known?.cells[platform] === false) {                  // the ranking decides what fails, not the plan's "from"
        targets.push({ cell, rank: known.rank });
        if (from === 'P') planSaysPass.push({ lane, cell });
      } else if (from === 'P') left.alreadyPassing++;          // the ordinary "it passes and still will" row
      else (known ? notFailing : noGroup).push({ lane, cell });
    }
    return { lane, class: classOf(targets), inFirstGroups: inFirst(targets), targets, left };
  });
  return {
    schema: CLASS_SCHEMA, wave: plan.wave, ranking: { file: ranking.file, run: ranking.run, generatedAt: ranking.generatedAt, history: ranking.history, sha256: ranking.sha256 },
    plan: { sha256: plan.sha256, probed: plan.probed }, rule: { firstGroups: FIRST_GROUPS, moreThan: 'half' },
    lanes, leftOut: { noGroup, notFailing }, planSaysPass, failingThen: failingOf(ranking),
  };
}

// ── close (rule c) ──────────────────────────────────────────────────────────────────────────────────────
// tests: the Map readRun returns. Why a lane won little (reverted, held back, wrong) is not asked: it wins what passes.
export function closeLanes(classed, tests, closing) {
  const state = (cell) => { const { test, platform } = cellOf(cell), c = tests.get(test)?.cells[platform]; return c ? (c.pass ? 'pass' : 'fail') : 'not scored'; };
  const lanes = classed.lanes.map(({ lane, class: cls, targets }) => {
    const now = targets.map((t) => ({ ...t, now: state(t.cell) }));
    return { lane, class: cls, won: now.filter((t) => t.now === 'pass').length, targets: now };
  });
  const aimed = new Set(lanes.flatMap((l) => l.targets.map((t) => t.cell))), before = new Set(classed.failingThen);
  const failingNow = [...tests].flatMap(([test, t]) => PLATFORMS.filter((p) => t.cells[p]?.pass === false).map((p) => `${test} ${p}`));
  return {
    schema: WON_SCHEMA, wave: classed.wave, classFile: { file: classed.file, sha256: classed.sha256 }, ranking: classed.ranking, plan: classed.plan, closing, lanes,
    information: {
      gainedOutside: classed.failingThen.filter((c) => !aimed.has(c) && state(c) === 'pass'),
      // The ranking lists failing cells only, so a cell that passed then and one that had no score look alike.
      failingNew: failingNow.filter((c) => !before.has(c)).sort(byText),
      sharedTargets: [...aimed].filter((c) => lanes.filter((l) => l.targets.some((t) => t.cell === c)).length > 1).sort(byText),
    },
  };
}

// ── verdict (rule d) ────────────────────────────────────────────────────────────────────────────────────
// waves: the objects readWon returns, in wave order. Compared by multiplying, so that no rounding can decide.
export function judge(waves) {
  const count = (cls) => { const lanes = waves.flatMap((w) => w.lanes.filter((l) => l.class === cls)); return { lanes: lanes.length, won: lanes.reduce((n, l) => n + l.won, 0) }; };
  const picker = count('picker'), other = count('other'), none = count('none').lanes;
  const enoughLanes = picker.lanes >= MIN_LANES.picker && other.lanes >= MIN_LANES.other, enough = enoughLanes && waves.length >= MIN_WAVES;
  const keep = enough && picker.won * PAST.lanes > PAST.cells * picker.lanes && picker.won * other.lanes > other.won * picker.lanes;
  return { waves: waves.map((w) => waveOf(w.wave)), picker, other, none, enoughLanes, verdict: !enough ? 'not tested' : keep ? 'keep' : 'drop' };
}
