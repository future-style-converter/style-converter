// make-history.mjs — rebuilds history.json, the reduced record of past waves that the backtest reads.
//
//   TITAN_RUNS_ROOT=<folder with the saved runs> node tools/titan/fixtures/target-picker/make-history.mjs <new file>
//
// The file must not exist yet: compare the new one with history.json, then move it over by hand.
// Run by hand, never by CI: it needs two saved device runs, which are too large to commit. Everything else it reads
// is tracked, and history.json records the digest of each such file, so that test B4 can tell when one changes.
//
// The table below is DESIGN.md section 8, "The committed fixture". The documents come from ONE run, made AFTER the
// fixes of the three judged waves, because no older run was saved: that may flatter the grouping.
import fs from 'node:fs';
import path from 'node:path';
import { TITAN_DIR, UsageError, isMain, requireRun, runMain, sha256File, PLATFORMS } from '../../gate-common.mjs';
import { checkJsonTarget } from '../../lanekit.mjs';
import { isPass, isScored } from '../../score-gate.mjs';
import { readRun, readTried } from '../../target-picker-read.mjs';
import { traitsOf, traitStats } from '../../target-picker-lib.mjs';
import { checkHistory, HISTORY_SCHEMA } from '../../target-picker-backtest.mjs';

const USAGE = 'usage: make-history.mjs <new file>';
const LIMIT = 130 * 1024;                                     // bytes; fixed by the design
const TRIED = 'fixtures/target-picker/tried-v1.tsv';          // the frozen copy, never the live file
const plan = (n) => `results/wave${n}-plan`;
const finalRun = (n) => `wave${n}-final`;
const DOCUMENTS_FROM = finalRun(54);
// `date` = the day the wave's results were committed: only rows tried BEFORE it were known to its planners.
// `gained` = the scorer's own list of won cells. The first wave needs it: 13 more cells turned to passing there only
// because a reference picture was corrected, and those are neither won nor removed from the failing cells.
const WAVES = [
  { wave: 52, judged: true, date: '2026-10-07', before: `${plan(52)}/gate-cells-wave${51}-fix.json`, gained: `results/wave${52}-gate/score-ship-vs-calib.json` },
  { wave: 53, judged: true, date: '2026-10-08', before: `${plan(54)}/cells-wave${53}-open.json`, after: `${plan(54)}/cells-wave${53}-final.json` },
  { wave: 54, judged: true, date: '2026-10-10', before: `${plan(54)}/cells-wave${54}-open.json`, after: `${plan(55)}/cells-wave${54}-final.json` },
  { wave: 55, judged: false, date: '2026-10-21', before: `${plan(55)}/cells-wave${54}-final.json`, afterRun: finalRun(55) },
];

const byText = (a, b) => (a < b ? -1 : a > b ? 1 : 0);
const readJson = (file) => JSON.parse(fs.readFileSync(path.join(TITAN_DIR, file), 'utf8'));

// Any of the three shapes -> Map "<test>|<platform>" -> { ssim, pass }, scored cells only.
function cellsOfTable(json) {
  const out = new Map();
  if (json.cells) {                                           // newer: { cells: { "<sec>/<path>.html ios": "f 0.9220" } }
    for (const [key, text] of Object.entries(json.cells)) {
      const [test, platform] = key.split(' '), [mark, ssim] = text.split(' ');
      if (!['P', 'f'].includes(mark) || !PLATFORMS.includes(platform)) throw new UsageError(`cell not understood: ${key} = ${text}`);
      out.set(`css/${test}|${platform}`, { ssim: Number(ssim), pass: mark === 'P' });
    }
  } else {                                                    // older: { "css/<test>": { scoreEligible, web: { ssim, wptPass }, ... } }
    for (const [test, row] of Object.entries(json)) {
      if (row.scoreEligible !== true) continue;               // a whole test left out; isScored knows single cells
      for (const p of PLATFORMS) if (isScored(row[p])) out.set(`${test}|${p}`, { ssim: row[p].ssim, pass: isPass(row[p]) });
    }
  }
  return out;
}
const openRun = (id) => readRun(requireRun(id), { shownAs: id });   // no --partial: a short run is refused
const cellsOfRun = (id) => new Map([...openRun(id).tests]
  .flatMap(([test, t]) => Object.entries(t.cells).map(([p, c]) => [`${test}|${p}`, c])));

function build() {
  const triedRows = readTried(path.join(TITAN_DIR, TRIED)).rows;
  const waves = WAVES.map((w) => {
    const before = cellsOfTable(readJson(w.before));
    const failing = new Map([...before].filter(([, c]) => !c.pass));
    let won;
    if (w.gained) won = readJson(w.gained).gained.map((g) => `${g.test}|${g.platform}`);
    else {
      const after = w.after ? cellsOfTable(readJson(w.after)) : cellsOfRun(w.afterRun);
      won = [...failing.keys()].filter((k) => after.get(k)?.pass);
    }
    const odd = won.filter((k) => !failing.has(k));
    if (odd.length) throw new UsageError(`wave ${w.wave}: ${odd.length} won cells were not failing before, first ${odd[0]}`);
    // A tried cell that this wave's opening table shows as passing cannot change the order, so it is left out.
    const tried = [...new Set(triedRows.filter((r) => r.date < w.date).map((r) => `${r.test}|${r.platform}`))].filter((k) => failing.has(k));
    return { ...w, failing, won, tried };
  });

  const keys = [...new Set(waves.flatMap((w) => [...w.failing.keys()].map((k) => k.split('|')[0])))].sort(byText);
  const run = openRun(DOCUMENTS_FROM);
  const traits = new Map([...run.components].map(([k, comps]) => [k, traitsOf(comps)]));
  const stats = traitStats(traits);                           // over the whole run, passing tests included
  const kept = [...new Set(keys.flatMap((k) => [...(traits.get(k) ?? [])]))].sort(byText);
  const traitAt = new Map(kept.map((t, i) => [t, i])), testAt = new Map(keys.map((k, i) => [k, i]));
  const pairs = (cells) => cells.map((k) => k.split('|')).map(([k, p]) => [testAt.get(k), p])
    .sort((a, b) => a[0] - b[0] || PLATFORMS.indexOf(a[1]) - PLATFORMS.indexOf(b[1]));

  const files = [...new Set([TRIED, ...WAVES.flatMap((w) => [w.before, w.gained, w.after])])].filter(Boolean).sort(byText);
  const history = {
    schema: HISTORY_SCHEMA,
    sources: files.map((file) => ({ file, sha256: sha256File(path.join(TITAN_DIR, file)) })),
    documentsFrom: DOCUMENTS_FROM, documents: stats.N,
    traits: kept.map((t) => [t, stats.n.get(t)]),
    tests: keys.map((k) => [k, [...(traits.get(k) ?? [])].map((t) => traitAt.get(t)).sort((a, b) => a - b)]),
    waves: waves.map((w) => ({
      wave: w.wave, judged: w.judged, date: w.date, before: w.before, after: w.gained ?? w.after ?? `run ${w.afterRun}`,
      cells: keys.filter((k) => PLATFORMS.some((p) => w.failing.has(`${k}|${p}`))).map((k) => [testAt.get(k), ...PLATFORMS.map((p) => {
        const c = w.failing.get(`${k}|${p}`);
        return c ? Math.round(c.ssim * 10000) : null;
      })]),
      won: pairs(w.won), tried: pairs(w.tried),
    })),
  };
  checkHistory(history);
  return { history, withoutDocument: keys.filter((k) => !traits.has(k)) };
}

// One row per line for the long lists: small, and a changed row shows up as one line in a diff.
function toText(history) {
  const lines = (list) => `[\n${list.map((x) => JSON.stringify(x)).join(',\n')}\n]`;
  return `{\n${Object.entries(history).map(([k, v]) => `${JSON.stringify(k)}: ${Array.isArray(v) ? lines(v) : JSON.stringify(v)}`).join(',\n')}\n}\n`;
}

// Before any work: never over an existing file, a link included, and never inside a run or a runs root (lanekit's
// check, which looks at every root it knows; its messages start with "--json <file>", a flag this script lacks).
function checkOutput(file) {
  if (fs.lstatSync(file, { throwIfNoEntry: false })) throw new UsageError(`${file}: already exists; name a new file`);
  try { checkJsonTarget(file, path.join(TITAN_DIR, 'runs')); } catch (err) {
    if (err instanceof UsageError) err.message = err.message.replace('--json ', '');
    throw err;
  }
}

// Prints counts of the inputs only. It never runs the backtest: that is a separate, deliberate step.
function main(argv) {
  if (argv.length !== 1 || argv[0] === '' || argv[0].startsWith('-')) throw new UsageError('exactly one output path');
  checkOutput(argv[0]);
  const { history, withoutDocument } = build(), text = toText(history), size = Buffer.byteLength(text);
  if (size > LIMIT) throw new UsageError(`${size} bytes: over the limit of ${LIMIT}`);
  fs.writeFileSync(argv[0], text, { flag: 'wx' });              // wx: fails if the file appeared meanwhile
  process.stdout.write(`${argv[0]}: ${size} bytes, ${history.documents} documents, ${history.traits.length} traits, ${history.tests.length} tests (${withoutDocument.length} without a document)\n`);
  for (const w of history.waves) {
    const cells = w.cells.flatMap((row) => row.slice(1)).filter((s) => s !== null).length;
    process.stdout.write(`wave ${w.wave}: ${cells} failing cells in ${w.cells.length} tests, ${w.won.length} won, ${w.tried.length} tried\n`);
  }
  return 0;
}
if (isMain(import.meta.url)) process.exitCode = runMain(main, process.argv.slice(2), USAGE);
