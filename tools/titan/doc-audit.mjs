#!/usr/bin/env node
// tools/titan/doc-audit.mjs — check the cell scores a planning document quotes
// against the runs it names.
//
// What it is for: a wave's lane briefs quote "from" values ("hyphenate-
// character-001 ios was f 0.9287 on the open run") that the plan is then
// built on. A transcription slip there sends a lane after a cell that never
// failed. `cells` mode takes those quotes as a table (brief, line, run, test,
// platform, expected) and checks each against the run with the scorer's own
// loader: scored iff typeof ssim === 'number' && !scoreExcluded, P iff
// wptPass === true; a written score is compared at the precision it is
// written in; "unscored" means the run must NOT score the cell.
//
// Why a shared copy: the wave-55 auditor transcribed its 187 rows INTO the
// script, so the next wave would have forked it to change the data. Here the
// rows are a per-wave data file (--cells) and the runs come from the shared
// run resolution (--runs-root, tools/titan/runs/, $TITAN_RUNS_ROOT).
//
// Provenance: tools/titan/results/wave55-plan/briefs-audit.cells.mjs, git
// blob 026f2954b5aeb182a09fe50c0fb60dbcd410e3f5. Its checker (the last 20
// lines) is reproduced statement for statement and its output byte for byte;
// its ROWS literal is fixtures/census/wave55.brief-cells.json. The pointers
// and anchors modes of the same audit are not built in this branch (their
// records need a tree state that cannot be rebuilt); the frozen scripts stay
// the record for those.
//
// Usage: see USAGE. Exit: 0 every row OK; 1 a row FAILed (the verdict);
// 2 usage error, unreadable or malformed table or manifest, stdout not
// writable, or a row names a run that is not on this machine (the report is
// still printed in full, then one line on stderr says which runs were
// missing — those rows were not judged).
//
// This file also holds the input discipline cell-census.mjs shares (argv,
// manifest shape, output and stdout guards): it imports nothing but node and
// gate-common statically, so neither tool needs a picture library to start.
import fs from 'node:fs';
import path from 'node:path';
import { UsageError, takeFlag, positionals, resolveRun, runMain, isMain, PLATFORMS } from './gate-common.mjs';

export const USAGE = 'usage: doc-audit.mjs cells --cells <brief-cells.json> [--runs-root <dir>]';

// ── shared input discipline (cell-census.mjs imports these) ──────────────────
// Imports beyond node and gate-common are dynamic and caught: a static import
// that fails (pngjs absent in a tree without `npm ci`, a sibling file missing)
// kills node before any catch-all runs — exit 1 and a stack, which reads as a
// verdict. need() rethrows the load error inside the caller's catch-all.
export async function load(spec) { try { return await import(spec); } catch (e) { return { loadError: e }; } }
export function need(mod) { if (mod.loadError) throw mod.loadError; return mod; }
const scoreGate = await load('./score-gate.mjs');

// Every flag is checked before anything is read: a plan flag (these tools
// read no plan), an unknown flag, one given twice, or a value flag with a
// missing or empty value is a usage error — never silently dropped.
const PLAN_FLAGS = ['--exp', '--wave', '--no-plan'];
export function checkArgv(argv, valueFlags, tool) {
  const seen = new Set();
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (!a.startsWith('--')) continue;
    if (PLAN_FLAGS.includes(a)) throw new UsageError(`${a}: ${tool} reads no plan`);
    if (!valueFlags.includes(a)) throw new UsageError(`unknown flag ${a}`);
    if (seen.has(a)) throw new UsageError(`${a} given twice`);
    seen.add(a);
    if (takeFlag(argv, a) === '') throw new UsageError(`${a} given an empty value`);
    i++;                                              // skip the value (takeFlag checked it exists)
  }
  return positionals(argv, valueFlags);
}

// A run's manifests, checked before anything is counted. loadRun() and
// censusRun() read a missing or wrong-shaped manifest as "no cells", so a
// broken run would be judged as one that scored nothing (a FAIL turned OK,
// red cells dropped). Rule: the check accepts every result shape loadRun
// (score-gate.mjs) reads without error — browserRef, browserRef.diffs or a
// platform diff that is null or absent is "no cell" there (`|| {}`,
// isScored(null) false), and inject-wpt-block.mjs writes `diffs: null` for a
// test no platform diffed — and refuses what no writer produces: a section
// dir without a manifest, a manifest without a wpt.results object, a result
// that is not an object (loadRun throws on null), or a value of the wrong
// type where an object belongs (an array, number, string, boolean). Entries
// of sections/ that are not directories (a Finder .DS_Store) are skipped,
// as loadRun and censusRun skip them (no manifest can sit under a file).
// `sections` limits the check to what the caller reads; `refPath`
// (red-square) also requires browserRef.path on a scored result, which
// censusRun skips in silence. Returns the browserRef.path values seen, so a
// caller can keep its output off every ref the run reads.
const isObj = (v) => !!v && typeof v === 'object' && !Array.isArray(v);
const wrongType = (v) => v !== null && v !== undefined && !isObj(v);
const isDirAt = (p) => { try { return fs.statSync(p).isDirectory(); } catch { return false; } };
export function checkRun(dir, { sections = null, refPath = false } = {}) {
  const { isScored, PLATFORM_KEYS } = need(scoreGate);
  const base = path.join(dir, 'sections');
  const secs = fs.readdirSync(base).sort().filter((s) => (!sections || sections.includes(s)) && isDirAt(path.join(base, s)));
  if (!secs.length) throw new UsageError(`${dir}: no section to read under sections/`);
  const refs = [];
  for (const sec of secs) {
    const where = path.join(base, sec, 'manifest.json');
    let m;
    try { m = JSON.parse(fs.readFileSync(where, 'utf8')); } catch (e) { throw new UsageError(`${where}: ${e.code === 'ENOENT' ? 'missing' : `unreadable (${e.message})`}`); }
    if (!isObj(m) || !isObj(m.wpt) || !isObj(m.wpt.results)) throw new UsageError(`${where}: not a manifest (no wpt.results object)`);
    for (const [test, r] of Object.entries(m.wpt.results)) {
      const br = isObj(r) ? r.browserRef : undefined, diffs = isObj(br) && isObj(br.diffs) ? br.diffs : {};
      const why = !isObj(r) ? 'a result that is not an object'
        : wrongType(br) ? 'a browserRef that is not an object'
        : isObj(br) && wrongType(br.diffs) ? 'a browserRef.diffs that is not an object'
        : Object.keys(PLATFORM_KEYS).some((k) => wrongType(diffs[k])) ? 'a platform diff that is not an object'
        : refPath && !(isObj(br) && br.path) && Object.values(diffs).some(isScored) ? 'scored but no browserRef.path'
        : null;
      if (why) throw new UsageError(`${where}: ${test}: ${why}`);
      if (isObj(br) && typeof br.path === 'string' && br.path) refs.push(br.path);
    }
  }
  return refs;
}

// Same directory by device + inode: survives a symlink, a different letter
// case on a case-insensitive volume, and a hard-linked path.
export const sameDir = (a, b) => { try { const x = fs.statSync(a), y = fs.statSync(b); return x.dev === y.dev && x.ino === y.ino; } catch { return false; } };

// Same directory entry: the same parent dir (by identity) and the same
// inode, so a dotted or re-cased spelling is caught too. A rename onto such a
// path would replace the file a run reads. (A path that does not exist yet
// is never a file the run reads.)
export function sameEntry(a, b) {
  if (!sameDir(path.dirname(a), path.dirname(b))) return false;
  try { const x = fs.lstatSync(a), y = fs.lstatSync(b); return x.dev === y.dev && x.ino === y.ino; } catch { return false; }
}

// True when `file` would land inside one of `dirs`: every REAL ancestor of
// its parent is compared by identity, so a symlinked or re-cased path to a
// run dir or refs tree is caught too.
export function insideAny(file, dirs) {
  for (let p = fs.realpathSync(path.dirname(file)); ; p = path.dirname(p)) {
    if (dirs.some((d) => sameDir(p, d))) return true;
    if (path.dirname(p) === p) return false;
  }
}

// Write an output through a temp file + rename in the target's dir: a rename
// replaces the directory entry, never an existing file's bytes, so a target
// that is a hard link to an input leaves that input intact.
export function writeOutput(file, text) {
  const tmp = path.join(path.dirname(file), `.${path.basename(file)}.${process.pid}.tmp`);
  try { fs.writeFileSync(tmp, text, { flag: 'wx' }); fs.renameSync(tmp, file); } catch (e) { fs.rmSync(tmp, { force: true }); throw e; }
}

// A reader that closes the pipe early (`| head`) or a stdout that cannot be
// written makes node emit 'error' on stdout after main returned; with no
// listener that is exit 1 and a stack. The output never reached its reader,
// so it is exit 2 with one line (onBroken sets the code).
export function guardStdout(stream, tool, onBroken, log = console.error) {
  let told = false;
  stream.on('error', (e) => { if (!told) { told = true; log(`REFUSED — ${tool}: could not write stdout: ${e.code || e.message} (exit 2)`); } onBroken(); });
}

// An expected value: "unscored", or a verdict letter and a score as the
// document wrote it ("P 0.9611", "f 1"). A fixed pattern on tracked data.
const WANT = /^(?:unscored|[Pf] \d+(?:\.\d+)?)$/;

// Check the table's shape; the first bad row is named. A row the frozen
// checker would have crashed on or silently misjudged is refused here.
export function checkRows(doc) {
  if (!doc || typeof doc !== 'object' || !Array.isArray(doc.rows)) throw new UsageError('the cells table must be a JSON object with a "rows" array');
  doc.rows.forEach((r, i) => {
    const why = !Array.isArray(r) || r.length !== 6 ? 'not a 6-element array'
      : typeof r[0] !== 'string' || !r[0] ? 'brief is not a non-empty string'
      : !Number.isInteger(r[1]) || r[1] < 0 ? 'line is not a whole number'
      : typeof r[2] !== 'string' || !r[2] ? 'run is not a non-empty string'
      : typeof r[3] !== 'string' || !r[3] ? 'test is not a non-empty string'
      : !PLATFORMS.includes(r[4]) ? `platform is not one of ${PLATFORMS.join(', ')}`
      : typeof r[5] !== 'string' || !WANT.test(r[5]) ? 'expected is not "unscored" or "P|f <score>"'
      : null;
    if (why) throw new UsageError(`rows[${i}]: ${why}`);
  });
  return doc.rows;
}

// The run ids the table names, in first-seen order (the summary's order).
export function runIds(rows) {
  return [...new Set(rows.map((r) => r[2]))];
}

// One cell of a loaded run by section-relative test path: undefined when the
// run is absent, null when no section scores it, else { ssim, pass }.
export function findCell(run, test, platform) {
  if (!run) return undefined;
  const key = `css/${test}.html|${platform}`;
  for (const s of Object.values(run.sections)) { const c = s.cells.get(key); if (c) return c; }
  return null;
}

// Whether a found cell matches what the document wrote. The tolerance is half
// a unit in the last written decimal (+1e-12 for float noise), as frozen.
export function judge(c, want) {
  if (want === 'unscored') return c === null;
  const [v, s] = want.split(' ');
  const dec = (s.split('.')[1] || '').length;
  return !!c && (c.pass ? 'P' : 'f') === v && Math.abs(c.ssim - +s) <= 0.5 * 10 ** -dec + 1e-12;
}

// The audit over loaded runs (id → loadRun result or null). Returns the
// report text (byte for byte the frozen stdout) and the counts.
export function auditCells(rows, runs) {
  let ok = 0, bad = 0; const lines = []; const missing = new Set();
  for (const [b, ln, run, test, plat, want] of rows) {
    const c = findCell(runs.get(run), test, plat);
    if (c === undefined) { lines.push(`RUN-MISSING ${b}:${ln} ${run}`); bad++; missing.add(run); continue; }
    const pass = judge(c, want);
    const got = c === null ? 'unscored' : `${c.pass ? 'P' : 'f'} ${c.ssim}`;
    if (pass) ok++; else bad++;
    lines.push(`${pass ? 'OK  ' : 'FAIL'} ${b}:${ln} ${run} ${test} ${plat}: brief "${want}" · run "${got}"`);
  }
  const text = `${lines.join('\n')}\n\ncells ${rows.length} · OK ${ok} · FAIL ${bad} (runs: ${runIds(rows).join(', ')})\n`;
  return { text, ok, bad, missing: [...missing] };
}

// The CLI. Everything is read before anything is printed; ONE catch-all
// turns any failure into exit 2 with one line (runMain's format).
// `ownRoot` stands in for "this tree" in the run lookup (tests pass a
// scratch dir, so a run in the real tree's tools/titan/runs cannot leak in).
export function main(argv, { env = process.env, cwd = process.cwd(), out = process.stdout, ownRoot } = {}) {
  const pos = checkArgv(argv, ['--cells', '--runs-root'], 'doc-audit');
  if (pos.length !== 1) throw new UsageError(`expected one mode, got ${pos.length} positional argument(s)`);
  if (pos[0] === 'pointers' || pos[0] === 'anchors') throw new UsageError(`mode ${pos[0]} is not built in the shared tool (its frozen per-wave script is the record)`);
  if (pos[0] !== 'cells') throw new UsageError(`unknown mode "${pos[0]}" (cells)`);
  const file = takeFlag(argv, '--cells');
  if (file === undefined) throw new UsageError('cells needs --cells <brief-cells.json>');
  let doc;
  try { doc = JSON.parse(fs.readFileSync(path.resolve(cwd, file), 'utf8')); } catch (e) { throw new UsageError(`cannot read cells table ${file}: ${e.message}`); }
  const rows = checkRows(doc);
  const rr = takeFlag(argv, '--runs-root');
  const runsRoot = rr === undefined ? undefined : path.resolve(cwd, rr);
  const { loadRun } = need(scoreGate);
  const runs = new Map();
  for (const id of runIds(rows)) {
    const d = resolveRun(id, { runsRoot, env, ownRoot: ownRoot && path.join(ownRoot, 'tools', 'titan', 'runs') });
    if (d) checkRun(d);                               // a broken manifest is refused, not read as "unscored"
    runs.set(id, d ? loadRun(d) : null);
  }
  const res = auditCells(rows, runs);
  out.write(res.text);
  if (res.missing.length) {
    console.error(`doc-audit: ${res.missing.length} run(s) not on this machine, their rows were not judged: ${res.missing.join(', ')}`);
    return 2;
  }
  return res.bad ? 1 : 0;
}

// The verdict is set first; a stdout 'error' (EPIPE, EBADF) is emitted
// asynchronously after the write, so the guard's 2 lands on top of it.
if (isMain(import.meta.url)) {
  guardStdout(process.stdout, 'doc-audit', () => { process.exitCode = 2; });
  process.exitCode = runMain(main, process.argv.slice(2), USAGE);
}
