#!/usr/bin/env node
// target-picker.mjs — read one saved, complete gate run and put every failing test in exactly one group, ordered,
// with the history, risk and pictures a lane planner otherwise looks up by hand.
//
// It says "these tests look related, for this printed reason, and this many cells fail". It does not say that a
// group has one cause, that a fix will land, or how many cells will be won. Design, with every message and rule:
// results/target-picker/DESIGN.md and DESIGN-AMENDMENTS.md.
//
//   rank      the table on stdout; --json and --html are the only files written, to exactly the paths given
//   backtest  judge the ORDER on past waves (section 9.1): exit 0 the rule holds, 1 it does not, 2 not judged
//   forward   judge the ORDER on waves planned after it (section 9.3): target-picker-forward.mjs
//
// `rank` has no verdict of its own: exit 0 computed, 2 refused. Every refusal is one "REFUSED" line on stderr with
// nothing written: all input is read, and every output path checked, before the first write. An output appears whole
// or not at all (writeAll).
// The exit code is set with process.exitCode, never process.exit(), which would cut a long table short in a pipe.
// Known limit: with stdout closed before the start (`>&-`) node reports no error, and the exit is 0.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { UsageError, TITAN_DIR, CAPTURE_DIRS, requireRun, takeFlag, hasFlag, positionals, runsRootFromArgs, treeRootFromArgs, resolveTreeRoot, runMain, isMain } from './gate-common.mjs';
import { rejectUnknownFlags } from './cells.mjs';
import { checkJsonTarget, guardStdout, isInsideDir, stemOfKey } from './lanekit.mjs';
import { readRun, readTried } from './target-picker-read.mjs';
import { traitsOf, traitStats, rankGroups } from './target-picker-lib.mjs';
import { checkHistory, backtest } from './target-picker-backtest.mjs';
import { clean, parseNote, resultOf, renderTable, renderBacktest, toJson } from './target-picker-print.mjs';
import { renderHtml } from './target-picker-html.mjs';
import { forward } from './target-picker-forward.mjs';

export const USAGE = 'usage: target-picker.mjs rank <run> (--tried <tried.tsv> | --no-history) [--sections <file>] [--partial] [--top <n>] [--json <out.json>] [--html <out.html>] [--runs-root <dir>] [--tree-root <dir>] | target-picker.mjs backtest <history.json> [--json <out.json>] | target-picker.mjs forward class <rank.json> <expectations.json> --json <out.json> [--replace] | target-picker.mjs forward close <class.json> <closing run> --record <corpus snapshot.json> [--json <out.json>] [--replace] [--runs-root <dir>] [--tree-root <dir>] | target-picker.mjs forward verdict <won.json> [<won.json> ...]';
const FLAGS = {
  rank: ['--tried', '--no-history', '--sections', '--partial', '--top', '--json', '--html', '--runs-root', '--tree-root'],
  backtest: ['--json'],
};
const VALUE_FLAGS = [...FLAGS.rank.filter((f) => f !== '--no-history' && f !== '--partial'), '--record'];   // --record: "forward close" only
const DEFAULT_TOP = 20;
export const NOTE_FILE = path.join(path.dirname(fileURLToPath(import.meta.url)), 'target-picker-note.txt');

const firstLine = (err) => String((err && err.message) || err).split('\n')[0];

// ── inputs ──────────────────────────────────────────────────────────────────────────────────────────────
function readNote(file) {
  let text = '';                                               // a missing file is refused like any other wrong text
  try { text = fs.readFileSync(file, 'utf8'); } catch { /* parseNote refuses the empty text */ }
  try { return parseNote(text); } catch (err) { throw new UsageError(`target-picker-note.txt: ${err.message}`); }
}

function topFrom(argv) {
  const text = takeFlag(argv, '--top');
  if (text === undefined) return DEFAULT_TOP;
  const digits = text !== '' && [...text].every((ch) => ch >= '0' && ch <= '9');
  if (!digits || Number(text) < 1) throw new UsageError(`--top must be a whole number from 1 up, got "${text}"`);
  return Number(text);
}

// ── outputs ─────────────────────────────────────────────────────────────────────────────────────────────
const statOrNull = (file) => { try { return fs.statSync(file); } catch { return null; } };
const sameFile = (a, b) => a !== null && b !== null && a.dev === b.dev && a.ino === b.ino;

// checkJsonTarget (lanekit) refuses a missing directory, a link, a directory and anything inside a run. Its messages
// say --json, so the flag is put right here. Added: an existing file that cannot be written, and one of our inputs.
// Also refused: the frozen reference pictures, and any file that is already in one of the picker's own folders (the
// tried list, the note, the saved history, the code). Every check looks at the resolved path, the one written to.
const OWN_FOLDERS = [TITAN_DIR, path.join(TITAN_DIR, 'fixtures', 'target-picker')];
const refsOf = (treeRoot) => path.join(treeRoot, 'tools', 'wpt', 'refs');
function checkOutput(flag, file, { runDir, runsRoot, treeRoot, inputs }) {
  if (file === undefined) return;
  if (file === '') throw new UsageError(`${flag} : empty path`);
  const full = path.resolve(file), folder = path.dirname(full);
  try { checkJsonTarget(full, runDir, { runsRoot }); } catch (err) {
    if (!(err instanceof UsageError)) throw err;
    const why = err.message.slice(`--json ${full}`.length);     // the message always starts with these words
    throw new UsageError(`${flag} ${file}: ${why.startsWith(': ') ? why.slice(2) : why.trim()}`);
  }
  if (file.endsWith('/') || file.endsWith(path.sep)) throw new UsageError(`${flag} ${file}: names a folder, not a file`);
  if (isInsideDir(folder, refsOf(treeRoot))) throw new UsageError(`${flag} ${file}: is inside the reference pictures`);
  const now = statOrNull(full);
  if (now === null) return;                                     // a new file: it cannot be an input
  if (!now.isFile()) throw new UsageError(`${flag} ${file}: is not a regular file`);
  // By identity, not by name: another spelling of an input's path is still that input.
  const over = inputs.find((i) => i !== undefined && sameFile(now, statOrNull(i)));
  if (over !== undefined) throw new UsageError(`${flag} ${file}: is an input of this command (${over})`);
  if (OWN_FOLDERS.some((d) => sameFile(statOrNull(folder), statOrNull(d)))) throw new UsageError(`${flag} ${file}: would replace a file of the tool itself`);
  try { fs.accessSync(full, fs.constants.W_OK); } catch { throw new UsageError(`${flag} ${file}: not writable`); }
}

// Two outputs on one path would leave only the second. The files may not exist yet, so compare the folder by identity
// and the name without letter case or accent spelling: a Mac disk takes "Out" and "out" for one file. Refusing that
// pair on Linux too costs nothing.
function samePlace(a, b) {
  const [x, y] = [a, b].map((file) => path.resolve(file)), name = (file) => path.basename(file).normalize('NFC').toLowerCase();
  return name(x) === name(y) && sameFile(statOrNull(path.dirname(x)), statOrNull(path.dirname(y)));
}

// Write every output under a temporary name in its own folder, and rename only when all are written: a full disk then
// leaves the old files as they were. files: [[path, text]].
function writeAll(files) {
  const plan = files.map(([file, text], i) => ({ to: path.resolve(file), text, temp: path.join(path.dirname(path.resolve(file)), `.target-picker-${process.pid}-${i}.tmp`) }));
  const begun = [];
  try {
    for (const { to, text, temp } of plan) {
      const mode = statOrNull(to)?.mode;                       // a replaced file keeps its permissions
      const fd = fs.openSync(temp, 'wx');                      // never over something that is already there
      begun.push(temp);
      try { fs.writeFileSync(fd, text); } finally { fs.closeSync(fd); }
      if (mode !== undefined) fs.chmodSync(temp, mode);
    }
    for (const { to, temp } of plan) fs.renameSync(temp, to);
  } finally {
    for (const temp of begun) fs.rmSync(temp, { force: true });   // after a rename there is nothing left to remove
  }
}

// A picture as a link relative to the page, or null when the file is not there. Names can hold '#', '?' or '%',
// which mean something in a link, so each part is encoded. Real paths on both sides: with /tmp -> /private/tmp the
// real one is the longer, and a browser ignores a "../" too many but not one too few.
function linkFrom(htmlFile, picture) {
  if (!statOrNull(picture)?.isFile()) return null;
  return path.relative(fs.realpathSync(path.dirname(path.resolve(htmlFile))), fs.realpathSync(picture)).split(path.sep).map(encodeURIComponent).join('/');
}

// ── rank ────────────────────────────────────────────────────────────────────────────────────────────────
function rank(pos, argv, noteFile) {
  if (pos.length !== 1) throw new UsageError(`rank takes exactly one <run>, got ${pos.length}`);
  const [run] = pos, triedFile = takeFlag(argv, '--tried'), sectionsFile = takeFlag(argv, '--sections');
  if ((triedFile !== undefined) === hasFlag(argv, '--no-history')) {
    throw new UsageError('say --tried <file> or --no-history (exactly one): without history, lanes that already failed return to the top');
  }
  const top = topFrom(argv), json = takeFlag(argv, '--json'), html = takeFlag(argv, '--html');
  const runsRoot = runsRootFromArgs(argv), treeRoot = resolveTreeRoot({ treeRoot: treeRootFromArgs(argv) });
  const { note, eyeLine } = readNote(noteFile);

  if (statOrNull(run)?.isFile()) throw new UsageError(`${run} is a file: rank reads a run folder; a cell table cannot show that its run was complete`);
  let runDir;
  try { runDir = requireRun(run, { runsRoot }); } catch (err) { throw new UsageError(`${err.message}; set TITAN_RUNS_ROOT or --runs-root to the folder that holds it`); }
  const where = { runDir, runsRoot, treeRoot, inputs: [triedFile, sectionsFile, noteFile] };
  checkOutput('--json', json, where);
  checkOutput('--html', html, where);
  if (json !== undefined && html !== undefined && samePlace(json, html)) throw new UsageError(`--html ${html}: is the --json file too (letter case does not tell files apart)`);

  const tried = triedFile === undefined ? null : { file: triedFile, ...readTried(triedFile) };
  const read = readRun(runDir, { shownAs: run, sectionsFile, partial: hasFlag(argv, '--partial') });
  const traits = new Map([...read.components].map(([key, components]) => [key, traitsOf(components)]));
  const ranked = rankGroups({ tests: read.tests, traits, stats: traitStats(traits), triedRows: tried && tried.rows });
  const result = resultOf(read, ranked, tried);

  // Everything is computed before the first write, so a failure above leaves no half answer behind.
  let table = renderTable(result, { top, note, eyeLine });
  const files = json === undefined ? [] : [[json, toJson(result)]];
  if (html !== undefined) {
    const pictureOf = (test, which) => {
      const { section, refPath } = read.tests.get(test);
      if (which === 'ref') {
        // The path comes from the run's manifest: one that climbs out of the tree is not a reference picture.
        const inTree = refPath !== null && path.relative(treeRoot, path.join(treeRoot, refPath)).split(path.sep)[0] !== '..';
        return inTree ? linkFrom(html, path.join(treeRoot, refPath)) : null;
      }
      return linkFrom(html, path.join(runDir, 'sections', section, CAPTURE_DIRS[which], `${stemOfKey(section, test)}.png`));
    };
    const page = renderHtml(result, { top, pictureOf, note, eyeLine });
    files.push([html, page.html]);
    table += `${page.missing} of ${page.pictures} pictures not found\n`;
    if (page.missingRefs) table += `Reference pictures not found: ${page.missingRefs}, looked for under ${clean(treeRoot)}. Set TITAN_TREE_ROOT or --tree-root to the checkout that holds tools/wpt/refs\n`;
  }
  writeAll(files);
  process.stdout.write(table);
  return 0;
}

// ── backtest ────────────────────────────────────────────────────────────────────────────────────────────
function backtestCommand(pos, argv) {
  if (pos.length !== 1) throw new UsageError(`backtest takes exactly one <history.json>, got ${pos.length}`);
  const [file] = pos, json = takeFlag(argv, '--json');
  checkOutput('--json', json, { runDir: '', treeRoot: resolveTreeRoot(), inputs: [file] });   // no run is read here: '' matches no folder
  let history;
  try {
    history = JSON.parse(fs.readFileSync(file, 'utf8'));
    checkHistory(history);
  } catch (err) { throw new UsageError(`${file}: not a target-picker-history/1 file: ${firstLine(err)}; the saved one is tools/titan/fixtures/target-picker/history.json`); }
  const result = backtest(history, { shuffles: 10000, seed: 1 });   // fixed before it was run; not options
  if (json !== undefined) writeAll([[json, toJson(result)]]);
  process.stdout.write(renderBacktest(result, file));
  return result.exitCode;
}

function dispatch(argv, noteFile) {
  if (hasFlag(argv, '--exp') || hasFlag(argv, '--wave')) throw new UsageError('target-picker reads no plan: --exp / --wave are not accepted');
  const [command, ...pos] = positionals(argv, VALUE_FLAGS);
  if (command === undefined) throw new UsageError('no subcommand (rank | backtest | forward)');
  if (command === 'forward') return forward(pos, argv, { rejectUnknownFlags, checkOutput, writeAll });
  if (!Object.hasOwn(FLAGS, command)) throw new UsageError(`unknown subcommand "${command}" (rank | backtest | forward)`);
  rejectUnknownFlags(argv, FLAGS[command]);
  return command === 'rank' ? rank(pos, argv, noteFile) : backtestCommand(pos, argv);
}

// `noteFile` can be replaced by a test only; there is no flag for it. A refusal can quote a name from a file, and must
// stay one line whatever that name holds.
export function main(argv, { noteFile = NOTE_FILE } = {}) {
  try { return dispatch(argv, noteFile); } catch (err) { throw err instanceof UsageError ? new UsageError(clean(err.message)) : err; }
}

if (isMain(import.meta.url)) {
  guardStdout();                                                // a write error that arrives later still gives exit 2
  process.exitCode = runMain(main, process.argv.slice(2), USAGE);
}
