// tools/titan/target-picker-sections.mjs — is a saved gate run whole? The completeness checks of the target picker's reader.
//
// Why this file exists: a run that is missing half its sections ranks just as smoothly as a whole one, and loadRun
// (score-gate.mjs) does not complain. Each check here finds one way a run can be incomplete and names it. The reader
// (target-picker-read.mjs) refuses the run for them, or lets it pass as PARTIAL. Two finds are refused here on the spot,
// because --partial cannot settle them: a manifest that cannot be read, and a test in two section folders.
// Rules: results/target-picker/DESIGN.md sections 5 and 7, DESIGN-AMENDMENTS.md F, G and H. Nothing here writes.
import fs from 'node:fs';
import path from 'node:path';
import { isScored, PLATFORM_KEYS } from './score-gate.mjs';
import { splitKey } from './cell-rows.mjs';
import { UsageError, PLATFORMS } from './gate-common.mjs';

const DIFF_KEYS = Object.fromEntries(Object.entries(PLATFORM_KEYS).map(([key, p]) => [p, key]));   // ios -> ios-ref

export const byText = (a, b) => (a < b ? -1 : a > b ? 1 : 0);        // plain code-unit order, the same on every machine
export const isObj = (x) => x !== null && typeof x === 'object' && !Array.isArray(x);
export const firstLine = (e) => String((e && e.message) || e).split('\n')[0];

// ── planned sections ────────────────────────────────────────────────────────────────────────────────────
// The largest N of all "sections=N" words in a driver log, or null. The log has several such lines and a re-run
// of a few sections logs a smaller number, so neither the first nor the last line can be trusted.
export function plannedFromLog(text) {
  return Math.max(0, ...[...text.matchAll(/(?:^|\s)sections=(\d+)/g)].map((m) => Number(m[1]))) || null;
}

// The non-empty lines of a file. An unreadable file gives [], as an empty one does: every caller reports that.
export function linesOf(file) {
  try { return fs.readFileSync(file, 'utf8').split('\n').map((l) => l.trim()).filter(Boolean); } catch { return []; }
}

// Compare the section folders with what was planned: by count and by name (driver log), and by name (--sections).
// When both exist both must hold, so each one adds its own reason; the same reason is given once.
export function checkPlanned(runDir, folders, names) {
  const logFile = path.join(runDir, 'gate-driver', 'driver.log');
  const hasLog = fs.existsSync(logFile), log = hasLog ? fs.readFileSync(logFile, 'utf8') : '', logged = plannedFromLog(log);
  // The log also names each section it works on: "<name>: attempt 1 starting", or "<name>: OK already (resume)".
  const started = [...new Set([...log.matchAll(/^\[gate-driver[^\]]*\] ([^\s:]+): (?:attempt \d+ starting|OK already \(resume\))/gm)].map((m) => m[1]))];
  const found = [];
  const reason = (text, items = [], hint = '') => {
    if (!found.some((f) => f.text === text)) found.push({ text, hint, items: [{ section: null, why: text }, ...items] });
  };
  // `plan` may be longer than the list of names: a gate that stopped early logged its number but not every name.
  const byName = (list, plan) => {
    const absent = list.filter((n) => !folders.includes(n)), extra = folders.filter((f) => !list.includes(f));
    const n = folders.length - extra.length, m = Math.max(plan, n + absent.length);
    if (n < m) reason(`${n} of ${m} planned section folders exist`, absent.map((section) => ({ section, why: 'planned but absent' })), '--partial ranks what is there');
    if (extra.length) reason(`unplanned sections: ${extra.join(', ')}`);
  };
  if (names) byName(names, names.length);
  // A log without names (none of the saved ones) leaves the count alone to go by.
  if (started.length || logged !== null) byName(started.length ? started : folders, logged ?? 0);
  if (logged !== null && folders.length > logged) reason(`unplanned sections: ${folders.length} folders for ${logged} planned`);
  if (!names && logged === null) {
    reason(`${hasLog ? 'no sections= line in' : 'no'} gate-driver/driver.log, so the planned sections are unknown`, [], 'pass --sections <file> or --partial');
  }
  // Report the larger plan: the smaller of the two would make a short run look whole.
  const useNames = names && names.length > (logged ?? 0);
  // The names behind that number, or null when only a number is known: a stray folder must not count as a planned one.
  const listed = useNames ? names : started.length ? started : null;
  return { found, listed, planned: { n: useNames ? names.length : logged, from: useNames ? '--sections' : logged !== null ? 'driver.log' : null } };
}

// ── sections ────────────────────────────────────────────────────────────────────────────────────────────
// Every section's wpt.results (null when absent) and wpt.runId. A manifest that is not JSON, or holds a null result, is
// refused by name: loadRun would stop on it too, without saying which file it was.
export function readResults(sectionsDir, folders, shownAs) {
  const results = new Map(), runIds = new Map();
  for (const sec of folders) {
    const file = path.join(sectionsDir, sec, 'manifest.json');
    let m = {};
    try {
      if (fs.existsSync(file)) m = JSON.parse(fs.readFileSync(file, 'utf8'));
      if (m === null) throw new Error('it holds null');
      const bad = isObj(m.wpt?.results) ? Object.keys(m.wpt.results).find((k) => !isObj(m.wpt.results[k])) : undefined;
      if (bad !== undefined) throw new Error(`the result of ${bad} is not an object`);
    } catch (e) {
      throw new UsageError(`${shownAs}: cannot read sections/${sec}/manifest.json: ${firstLine(e)}`);
    }
    results.set(sec, isObj(m.wpt?.results) ? m.wpt.results : null);
    if (results.get(sec)) runIds.set(sec, String(m.wpt.runId ?? 'no run id'));
  }
  return { results, runIds };
}

// Sections copied from an older run look whole. They are compared with each other, not with the folder's name, so
// that a renamed copy of a run still reads. The largest set is only counted, the others are named.
export function checkRunIds(runIds) {
  const sets = new Map();
  for (const [sec, id] of runIds) sets.set(id, [...(sets.get(id) ?? []), sec]);
  if (sets.size < 2) return [];
  const [[id, most], ...rest] = [...sets].sort((a, b) => b[1].length - a[1].length || byText(a[0], b[0]));
  return [{ text: `sections of different runs: ${most.length} of ${id}, ${rest.map(([i, s]) => `${s.length} of ${i} (${s.join(', ')})`).join(', ')}`,
    hint: '', items: rest.flatMap(([i, s]) => s.map((section) => ({ section, why: `of run ${i}; the largest set is of ${id}` }))) }];
}

// One section has one place for a test, so a key in two folders means the run is a mix: either copy could be
// the stale one, and --partial cannot settle that.
export function refuseRepeatedTests(results, shownAs) {
  const home = new Map();
  for (const [key, sec] of [...results].flatMap(([s, r]) => Object.keys(r ?? {}).map((k) => [k, s]))) {
    if (home.has(key)) throw new UsageError(`${shownAs}: test ${key} is in two section folders (${home.get(key)}, ${sec})`);
    home.set(key, sec);
  }
}

// The per-section checks: each returns at most one reason that names every section it found.
export function checkSections(scored, results, runDir) {
  const found = [];
  const add = (label, rows) => {                              // rows: [section, text shown after its name, why]
    if (rows.length) found.push({ text: `${label}: ${rows.map(([s, shown]) => `${s} ${shown}`).join(', ')}`, hint: '', items: rows.map(([section, , why]) => ({ section, why })) });
  };
  const perSection = [...results.keys()].map((sec) => {
    const s = scored.sections[sec], on = [...s.cells.keys()].map((k) => splitKey(k)[1]);
    return { sec, s, n: Object.fromEntries(PLATFORMS.map((p) => [p, on.filter((x) => x === p).length])) };
  });
  // A platform absent from the whole run gets one reason, not one per section in the two lists below as well.
  const absent = PLATFORMS.filter((p) => perSection.every((x) => x.n[p] === 0));
  const there = PLATFORMS.filter((p) => !absent.includes(p));

  const incomplete = [], failed = [], noDiffs = [], unlisted = [], short = [], unscored = [], unjudged = [], uneven = [];
  for (const { sec, s, n } of perSection) {
    const r = results.get(sec), keys = Object.keys(r ?? {});
    const why = !s.hasManifest ? 'no manifest' : r === null ? 'no wpt.results' : s.cells.size === 0 ? 'no scored cells' : null;
    if (why) incomplete.push([sec, `(${why})`, why]);
    // The driver's own verdict. No file is no verdict: a section run by hand has none.
    const status = path.join(runDir, 'gate-driver', `${sec}.status`), verdict = linesOf(status)[0] ?? 'empty';
    if (fs.existsSync(status) && !verdict.startsWith('OK')) failed.push([sec, `(${verdict})`, `the gate driver recorded: ${verdict}`]);
    const bare = keys.filter((k) => !isObj(r[k]?.browserRef?.diffs));
    const bareText = `${bare.length} of ${keys.length}, first ${bare[0]}`;
    if (bare.length) noDiffs.push([sec, `(${bareText})`, `results without browserRef.diffs: ${bareText}`]);
    // By name, both ways: a manifest that lost results, or a missing tests.list, passes every other check here.
    const listed = keys.length ? linesOf(path.join(runDir, 'sections', sec, 'tests.list')) : [];
    const lost = listed.filter((k) => !Object.hasOwn(r, k)), extra = keys.filter((k) => !listed.includes(k));
    const gaps = [lost.length && `${lost.length} of ${listed.length} listed tests have no result, first ${lost[0]}`,
      extra.length && `${extra.length} of ${keys.length} results are not listed, first ${extra[0]}`].filter(Boolean).join(' and ');
    if (gaps) unlisted.push([sec, `(${gaps})`, `results do not match tests.list: ${gaps}`]);
    for (const p of there) {
      const text = `${p} ${s.columns[p]}/${s.testsListed}`;
      if (s.columns[p] < s.testsListed) short.push([sec, text, `short captures: ${text}`]);
      // The scorer writes { error } when a comparison throws, and loadRun skips such a cell. Unsaid, a failing cell
      // would be gone from the list. Only the stamp scoreExcluded says that a cell is left out on purpose.
      const cells = keys.filter((k) => !bare.includes(k)).map((k) => [k, r[k].browserRef.diffs[DIFF_KEYS[p]]]);
      const say = (rows, label, hit) => {
        const shown = `${p} ${hit.length} of ${keys.length}, first ${hit[0]?.[0]}`;
        if (hit.length) rows.push([sec, `(${shown})`, `${label}: ${shown}`]);
      };
      say(unscored, 'cells without a score', cells.filter(([, x]) => !isScored(x) && !x?.scoreExcluded));
      say(unjudged, 'scored cells without a verdict', cells.filter(([, x]) => isScored(x) && typeof x.wptPass !== 'boolean'));
    }
    // Under half of the fullest platform. The lowest share in a complete run is 37 of 48 (css-counter-styles).
    const most = Math.max(...PLATFORMS.map((p) => n[p]));
    if (there.some((p) => n[p] * 2 < most)) {
      const text = `web ${n.web} / ios ${n.ios} / android ${n.android}`;
      uneven.push([sec, text, `uneven: ${text}`]);
    }
  }
  add('incomplete sections', incomplete);
  add('sections the gate driver did not pass', failed);
  add('results without browserRef.diffs', noDiffs);
  add('results do not match tests.list', unlisted);
  add('short captures', short);
  add('cells without a score', unscored);
  add('scored cells without a verdict', unjudged);
  for (const p of absent) found.push({ text: `no scored cells on ${p}`, hint: '', items: [{ section: null, why: `no scored cells on ${p}` }] });
  add('uneven sections', uneven);
  return found;
}
