// tools/titan/review-sheets-lib.mjs — the pure half of review-sheets.mjs.
//
// What it is: everything about a contact sheet that is a FACT about the
// score record and can be pinned without touching a disk — how a WPT test
// name splits into a section and the capture stem, how the cells of one list
// are cut into sheets, where each tile sits, and the exact text of the index
// file and of the one-line stdout summary. The CLI (review-sheets.mjs) does
// the reading, the decoding and the writing.
//
// Why it is split out: the index text is the committed record of every
// closing gate since wave 53 (eighteen *-index.txt files), and it is a pure
// function of the score JSON plus "which input files exist". Keeping that
// function free of fs and process lets the tests reproduce all eighteen
// records on CI, where no run dir exists.
//
// Provenance: every rule below is lifted, line for line, from the frozen
// per-wave copy tools/titan/results/wave52-gate/review-sheets.mjs (git blob
// 7f34e4a7a5dfb8a26cf4b5b64f905b19018d9cb5), which waves 53, 54 and 55 all
// called in place. Line cites (":NN") point into that file.
//
// This module imports nothing (a test enforces it).

// The fixed usage line. `rowsPerSheet` stays positional because every
// recorded command line (final54/55-analysis.sh) was written that way.
export const USAGE = 'usage: review-sheets.mjs <score.json> <list> <prevRun> <curRun> <outDir> [rowsPerSheet] [--runs-root <dir>] [--tree-root <dir>] [--refs <dir>]';

// Sheet geometry, verbatim from :36 and :42. A tile is a 300×460 box, tiles
// and rows are separated by a 6 px gutter, and a tile shows the top-left
// 390×600 of its picture (the WPT reference viewport) scaled into the box.
export const GEOMETRY = Object.freeze({ tileW: 300, tileH: 460, gutter: 6, cropW: 390, cropH: 600, columns: 3 });

// Rows per sheet when the caller gives none (:27).
export const DEFAULT_ROWS = 6;

// The fixed header label of the first column. "re-frozen" is wave-52 wording
// (CANVAS_REV re-frozen by its L12); it stays because the records carry it.
export const REF_COLUMN_LABEL = 're-frozen ref';

// css/<section>/<sub>/<name>.html → { sec, stem } where stem is `sub__name`
// with the .htm/.html suffix dropped (:33). This is the hand-rolled stem the
// frozen copy used, NOT safe-name.mjs's safe(fixtureStem()): unifying the two
// could rename a capture and break byte identity with the records, so that
// change is a follow-up, not v1.
export function splitTest(test) {
  const [, sec, ...rest] = String(test).split('/');
  let stem = rest.join('__');
  // Drop a trailing ".html" or ".htm" — a suffix check, not a regex.
  if (stem.endsWith('.html')) stem = stem.slice(0, -5);
  else if (stem.endsWith('.htm')) stem = stem.slice(0, -4);
  return { sec, stem };
}

// The composed capture file name of one cell in any platform dir (:34).
export function captureFileName(sec, stem) {
  return `wpt__${sec}__${stem}.png`;
}

// The ref file name inside one section of a refs tree (:53).
export function refFileName(stem) {
  return `${stem}.png`;
}

// Two-digit sheet number, as in "movers-03" (:55, :58).
export function sheetNumber(s) {
  return String(s + 1).padStart(2, '0');
}

// Cut one list into sheets of `rows` cells (:48-49). Returns
// [{ name: '<list>-NN', file: '<list>-NN.png', cells: [...] }]; an empty list
// gives no sheet at all (the frozen copy then wrote only the index).
export function sheetPlan(cells, rows, list) {
  const sheets = [];
  for (let s = 0; s * rows < cells.length; s++) {
    const name = `${list}-${sheetNumber(s)}`;
    sheets.push({ name, file: `${name}.png`, cells: cells.slice(s * rows, (s + 1) * rows) });
  }
  return sheets;
}

// Where tile (column i, row r) is composited on its sheet (:54).
export function tilePosition(i, r, g = GEOMETRY) {
  return { left: g.gutter + i * (g.tileW + g.gutter), top: g.gutter + r * (g.tileH + g.gutter) };
}

// The canvas of a sheet that holds `nRows` rows (:59).
export function sheetSize(nRows, g = GEOMETRY) {
  return { width: g.gutter + g.columns * (g.tileW + g.gutter), height: g.gutter + nRows * (g.tileH + g.gutter) };
}

// How a tile's source picture is cropped: never larger than the picture
// itself (:42).
export function cropBox(width, height, g = GEOMETRY) {
  return { left: 0, top: 0, width: Math.min(g.cropW, width), height: Math.min(g.cropH, height) };
}

// One index line (:55). `missing` lists the display paths of the tile
// sources that do not exist, in column order (ref, prev, cur). A score of 0
// prints as 0: the frozen copy used `??`, which only replaces null/undefined.
export function indexLine(list, s, r, cell, missing = []) {
  const scores = `${cell.prev ?? '—'} → ${cell.cur ?? '—'}`;
  return `${list}-${sheetNumber(s)} row ${r + 1}: ${cell.test} [${cell.platform}] ${scores}${missing.map((m) => ` MISSING ${m}`).join('')}`;
}

// The whole index file (:61): a header naming the three columns as the
// caller typed the run ids, then one line per cell, then a newline — so an
// empty list is the header plus a blank line.
export function indexText(prevRun, curRun, lines) {
  return `columns: ${REF_COLUMN_LABEL} | ${prevRun} | ${curRun}\n${lines.join('\n')}\n`;
}

// The stdout summary (:62). `outDir` is printed as the caller typed it.
export function summaryLine(nCells, rows, outDir) {
  return `${nCells} cells → ${Math.ceil(nCells / rows)} sheet(s) in ${outDir}`;
}

// rowsPerSheet must be a positive whole number. The frozen copy took
// Number(arg || 6), so "0" or "abc" looped forever or wrote nothing; the
// shared tool refuses instead. Returns the number, or null when invalid.
export function parseRows(arg) {
  if (arg === undefined) return DEFAULT_ROWS;
  const s = String(arg);
  if (s.length === 0 || s.length > 4 || ![...s].every((ch) => ch >= '0' && ch <= '9')) return null;
  const n = Number(s);
  return n >= 1 ? n : null;
}

// Why a cell entry cannot be drawn, or null when it can. A list of the
// score JSON that is not a list of cells (missingSections holds strings) or
// a cell with no usable test name or an unknown platform would otherwise
// draw rows of "undefined" and grey tiles with exit 0. `platforms` is the
// list of known platform keys (passed in: this module imports nothing).
export function cellProblem(cell, platforms) {
  if (cell === null || typeof cell !== 'object' || Array.isArray(cell)) return 'not an object';
  if (typeof cell.test !== 'string') return 'no string "test"';
  // splitTest needs css/<section>/<name>: a section and a non-empty rest.
  const parts = cell.test.split('/');
  if (parts.length < 3 || !parts[1] || !parts.slice(2).join('')) return `test "${cell.test}" is not <dir>/<section>/<name>`;
  if (!platforms.includes(cell.platform)) return `platform ${JSON.stringify(cell.platform)} is not one of ${platforms.join(', ')}`;
  return null;
}

// Where a run's captures are said to live in a MISSING suffix. A run typed
// as a path keeps the path as typed. A run named by id reads as
// <runs root as typed>/<id>: "tools/titan/runs/<id>" for this tree's own
// root (what the frozen copy printed, path.relative(REPO, file), :55), the
// --runs-root or $TITAN_RUNS_ROOT value otherwise — so the line names the
// place the tool actually looked, not a root it never read.
export function runDisplayBase(runArg, runIsPath, shownRoot) {
  // An id typed with a trailing slash ("p/") still names run p: strip it, so
  // the suffix reads <root>/p/sections/… as the frozen copy's path.relative did.
  return runIsPath ? stripTrailingSlash(runArg) : `${stripTrailingSlash(shownRoot)}/${stripTrailingSlash(runArg)}`;
}

// Display path of one capture under a run's display base.
export function captureDisplayPath(runBase, platformDir, sec, stem) {
  return `${runBase}/sections/${sec}/${platformDir}/${captureFileName(sec, stem)}`;
}

// Display path of a ref under an explicit --refs dir, as typed.
export function refDisplayPath(refsArg, sec, stem) {
  return `${stripTrailingSlash(refsArg)}/${sec}/${refFileName(stem)}`;
}

// The MISSING text for a cell whose ref path is unknown: neither --refs was
// given nor does either run's manifest carry browserRef.path for the test.
export function unknownRefText(prevRun, curRun) {
  return `ref (no browserRef.path for this test in the ${curRun} or ${prevRun} manifest)`;
}

// "a/b/" → "a/b"; a lone "/" stays.
function stripTrailingSlash(p) {
  let s = String(p);
  while (s.length > 1 && s.endsWith('/')) s = s.slice(0, -1);
  return s;
}
