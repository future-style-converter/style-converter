// tools/titan/target-picker-read.mjs — reads one saved gate run and the history file for the target picker.
//
// Why this file exists: the picker ranks failing cells, and a run that is missing half its sections ranks just
// as smoothly as a whole one. loadRun (score-gate.mjs, the scorer of record) does not complain about absent
// sections, so every completeness check (target-picker-sections.mjs) runs here, before anything is ranked.
//
// Rules it keeps (results/target-picker/DESIGN.md sections 5, 7 and 8, DESIGN-AMENDMENTS.md B and F):
//   - loadRun alone decides what is scored and what passes. The manifests are read a second time only for what
//     loadRun does not return: vetoes, blank flag, tags, reasons, reference path.
//   - A field that is absent is null ("unknown") and counted, never false.
//   - Every refusal is a UsageError (one line, exit 2 through runMain). Nothing here writes.
import fs from 'node:fs';
import path from 'node:path';
import { loadRun, PLATFORM_KEYS } from './score-gate.mjs';
import { iterDocs, stemOfKey } from './lanekit.mjs';
import { UsageError, PLATFORMS } from './gate-common.mjs';
import { byText, isObj, firstLine, linesOf, checkPlanned, readResults, checkRunIds, refuseRepeatedTests, checkSections } from './target-picker-sections.mjs';

// The three recorded flags that fail a cell whatever its score (map/run-data.md section 2: these plus the
// score reproduce every verdict; novelInkFailed and degenerateFailed are recorded but never decide one).
export const VETO_FIELDS = ['presenceFailed', 'colorFailed', 'coverageRatioFailed'];
export const TRIED_HEADER = ['test', 'platform', 'date', 'kind', 'attempt', 'source', 'reason'];
export const TRIED_KINDS = ['missed', 'reverted', 'held', 'wall'];

// ── the run ─────────────────────────────────────────────────────────────────────────────────────────────
// The scored cells of one test, with the details loadRun leaves out.
function detailCell(cell, diff) {
  const known = VETO_FIELDS.every((f) => typeof diff[f] === 'boolean');   // one absent flag makes the list unknown
  const vetoes = known ? VETO_FIELDS.filter((f) => diff[f]) : null, flat = diff.blankCaptureVsInkedRef;
  return { ssim: cell.ssim, pass: cell.pass, vetoes, blank: typeof flat === 'boolean' ? flat : null };
}

// Null when there is no readable top-level manifest: the date is then printed as unknown, not refused.
function runDate(runDir) {
  try {
    const at = JSON.parse(fs.readFileSync(path.join(runDir, 'manifest.json'), 'utf8')).generatedAt;
    return typeof at === 'string' && at !== '' ? at : null;
  } catch { return null; }
}

// Read one run. Returns the shape of DESIGN.md section 8 plus `reasons` (the texts to print after "PARTIAL: ", one per
// kind of problem), `withoutDocument` (failing tests with no document), `otherWithoutDocument` (how many tests without a
// failing cell have none: `at risk` cannot see them), `excludedCells` (left out on purpose by the scorer's stamp), and
// `vetoUnknown` / `blankUnknown` (FAILING cells whose fields are absent; on passing cells nothing uses them).
export function readRun(runDir, { shownAs = runDir, sectionsFile, partial = false } = {}) {
  const names = sectionsFile === undefined ? null : [...new Set(linesOf(sectionsFile))];
  if (names?.length === 0) throw new UsageError(`--sections ${sectionsFile}: no section names`);
  const sectionsDir = path.join(runDir, 'sections');
  // Folders only: a stray file (.DS_Store in one saved run) is not a section.
  const folders = fs.existsSync(sectionsDir)
    ? fs.readdirSync(sectionsDir).filter((f) => fs.statSync(path.join(sectionsDir, f)).isDirectory()).sort(byText) : [];
  const { results, runIds } = readResults(sectionsDir, folders, shownAs);
  refuseRepeatedTests(results, shownAs);
  const all = [...results.values()].flatMap((r) => Object.values(r ?? {}));
  if (all.length && !all.some((r) => isObj(r?.browserRef?.diffs))) {
    throw new UsageError(`${shownAs}: another layout: no result has browserRef.diffs`);
  }
  let scored = { sections: {} };
  try { if (folders.length) scored = loadRun(runDir); } catch (e) { throw new UsageError(`${shownAs}: cannot read: ${firstLine(e)}`); }
  const cellCount = folders.reduce((n, sec) => n + scored.sections[sec].cells.size, 0);
  // Also under --partial: a list made from nothing says "nothing fails".
  if (cellCount === 0) throw new UsageError(`${shownAs}: 0 scored cells in ${folders.length} sections: nothing was read, so nothing can be ranked`);

  const { found: planFound, planned, listed } = checkPlanned(runDir, folders, names);
  const found = [...planFound, ...checkRunIds(runIds), ...checkSections(scored, results, runDir)];
  if (found.length && !partial) {
    const what = found.map((f) => (f.hint ? `${f.text}: ${f.hint}` : f.text)).join('; ');
    throw new UsageError(`${shownAs}: ${what}${found.some((f) => f.hint) ? '' : '; repair the run, or pass --partial to rank what is there'}`);
  }

  const rows = [], keyOfDoc = new Map();
  let excludedCells = 0;
  for (const [section, r] of results) {
    for (const [key, x] of Object.entries(r ?? {})) {
      // Matched by stem, never by assuming ".html". If two keys share a stem the first keeps the one document.
      const stem = stemOfKey(section, key);
      if (!keyOfDoc.has(stem)) keyOfDoc.set(stem, key);
      const cells = {};
      for (const [diffKey, p] of Object.entries(PLATFORM_KEYS)) {
        const cell = scored.sections[section].cells.get(`${key}|${p}`);
        if (cell) cells[p] = detailCell(cell, x.browserRef.diffs[diffKey]);
        else if (x.browserRef?.diffs?.[diffKey]?.scoreExcluded) excludedCells++;
      }
      if (Object.keys(cells).length === 0) continue;            // nothing scored: not part of the ranking
      const list = (v) => (Array.isArray(v) ? v : []);
      rows.push([key, { section, cells, tags: list(x.notApplicableTags), lossyReasons: list(x.lossyReasons),
        refPath: typeof x.browserRef.path === 'string' ? x.browserRef.path : null }]);
    }
  }
  const tests = new Map(rows.sort((a, b) => byText(a[0], b[0])));

  // Every document counts, passing and unscored tests included: the trait weights are shares of the whole run.
  const components = new Map();
  try {
    for (const d of iterDocs(runDir)) components.set(keyOfDoc.get(d.stem) ?? d.key, d.comps);
  } catch (e) { throw new UsageError(`${shownAs}: cannot read: ${firstLine(e)}`); }

  const failing = [...tests.values()].flatMap((t) => Object.values(t.cells).filter((c) => !c.pass));
  const failingTests = [...tests].filter(([, t]) => Object.values(t.cells).some((c) => !c.pass)).map(([key]) => key);
  const withoutDocument = failingTests.filter((k) => !components.has(k));
  if (failingTests.length && withoutDocument.length === failingTests.length) {
    throw new UsageError(`${shownAs}: another layout: no failing test has a document in per-test-ir`);
  }
  return {
    run: shownAs, generatedAt: runDate(runDir), partial: found.length > 0,
    problems: found.flatMap((f) => f.items), reasons: found.map((f) => f.text),
    // Planned sections that have results. Without a list of names nobody can tell a stray one, and all are counted.
    planned, sectionsRead: [...results].filter(([sec, r]) => Object.keys(r ?? {}).length > 0 && (!listed || listed.includes(sec))).length,
    tests, components, withoutDocument, excludedCells,
    otherWithoutDocument: [...results.values()].flatMap((r) => Object.keys(r ?? {})).filter((k) => !components.has(k)).length - withoutDocument.length,
    vetoUnknown: failing.filter((c) => c.vetoes === null).length,
    blankUnknown: failing.filter((c) => c.blank === null).length,
  };
}

// ── the tried file ──────────────────────────────────────────────────────────────────────────────────────
// A date that exists: "2026-02-30" has the right shape and would still sort as the newest row.
function isDate(s) {
  const d = new Date(`${s}T00:00:00Z`);
  return /^\d{4}-\d{2}-\d{2}$/.test(s) && !Number.isNaN(d.getTime()) && d.toISOString().slice(0, 10) === s;
}

function rowFault(f) {
  if (f.length !== TRIED_HEADER.length) return `${f.length} fields, want ${TRIED_HEADER.length}`;
  const empty = f.findIndex((v) => v.trim() === '');
  if (empty >= 0) return `${TRIED_HEADER[empty]} is empty`;
  const [test, platform, date, kind] = f, parts = test.split('/');
  if (parts[0] !== 'css' || parts.length < 3 || parts.includes('') || !test.endsWith('.html') || parts.at(-1) === '.html') return `test "${test}" is not css/<sec>/<path>.html`;
  if (!PLATFORMS.includes(platform)) return `platform "${platform}" is not one of ${PLATFORMS.join(', ')}`;
  if (!isDate(date)) return `date "${date}" is not a YYYY-MM-DD date`;
  if (!TRIED_KINDS.includes(kind)) return `kind "${kind}" is not one of ${TRIED_KINDS.join(', ')}`;
  return null;
}

// Read a tried file. Any bad row refuses the whole file: a skipped row would silently put a cell that already
// failed once back at the top of the list. `newest` is null when the file holds the header only.
export function readTried(file) {
  const refuse = (what) => { throw new UsageError(`--tried ${file}: ${what}`); };
  let text;
  try { text = fs.readFileSync(file, 'utf8'); } catch { refuse('cannot read; the list is tools/titan/target-picker-tried.tsv'); }
  const lines = text.split('\n');
  if (lines.at(-1) === '') lines.pop();                        // the newline that ends the last line
  if (lines[0] !== TRIED_HEADER.join('\t')) refuse(`first line is not the header; it must be ${TRIED_HEADER.join(', ')}, tab-separated`);
  const rows = [], seen = new Map();
  lines.slice(1).forEach((line, i) => {
    const n = i + 2, f = line.split('\t'), fault = rowFault(f);
    if (fault) refuse(`line ${n}: ${fault}`);
    const row = Object.fromEntries(TRIED_HEADER.map((h, j) => [h, f[j]]));
    const id = [row.test, row.platform, row.attempt].join('\t');
    if (seen.has(id)) refuse(`line ${n}: same test, platform and attempt as line ${seen.get(id)}`);
    seen.set(id, n);
    rows.push(row);
  });
  return { rows, newest: rows.reduce((m, r) => (m === null || r.date > m ? r.date : m), null) };
}
