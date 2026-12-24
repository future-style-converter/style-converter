#!/usr/bin/env node
// tools/titan/cell-census.mjs — per-cell pixel censuses the scorer cannot see.
//
// What it is for: a gate's SSIM numbers say how alike a capture and its
// reference are, not WHERE they differ. Two pixel patterns have mattered
// enough to be counted over every scored cell of a run:
//   red-square  capture carries strict-red ink where the ref has none (the
//               WPT "red means fail" square a coverage-weighted veto misses);
//   frame-ink   capture ink in the 16 px padding frame of the ref (ink the
//               ref cannot have; the wave-52 L2 tripwire).
//
// Why a shared copy: red-square-census.mjs is shared but its CLI can only
// read the refs of the tree it sits in (manifest browserRef.path resolved
// against its own repo root), so a worktree without tools/wpt prints
// "PASSING red 0 ... FAILING red 0" with exit 0. The frame-ink census was a
// per-wave script that hard-coded its refs SHA and found runs and sharp from
// four levels above itself. This tool takes runs, tree root and refs as
// parameters and refuses where the old copies printed zeros.
//
// Provenance:
//   red-square  calls censusRun() of tools/titan/red-square-census.mjs as a
//               library (git blob 1aa6646ea051737e2bb3d6298e334830781e800d);
//               only its CLI's summary line and --json shape are re-stated
//               here, and a CI differential pins them against that CLI.
//   frame-ink   tools/titan/results/wave52-gate/frame-ink-census.mjs, git blob
//               3385ad1ad801618cbadb3086ff5f2236d945fa2d; the census below is
//               that file's, statement for statement (same stem derivation,
//               same 4-channel tolerance, same class order, same 40-row cap).
//
// Usage: see USAGE. Exit: 0 computed (red-square; frame-ink when no side
// overrun is left); 1 frame-ink found overrun-right or overrun-left cells
// (the frozen tripwire); 2 usage error, refusal, unreadable or wrong-shaped
// input, nothing to judge (red-square: no scored cell, a ref not readable,
// or not one capture readable; frame-ink: no cell compared), stdout not
// writable — nothing written. Cells left out while others were judged
// (red-square: no capture; frame-ink: skipped) get ONE stderr line.
import fs from 'node:fs';
import path from 'node:path';
import {
  UsageError, takeFlag, resolveRun, runsRoots, resolveTreeRoot, runMain, isMain, requireSharp, CAPTURE_DIRS,
} from './gate-common.mjs';
// The shared input discipline; the other modules load inside the catch-all
// (see load() there): red-square-census.mjs needs pngjs, so it loads only
// for red-square and frame-ink starts without it.
import { load, need, checkArgv, checkRun, sameDir, sameEntry, insideAny, writeOutput, guardStdout } from './doc-audit.mjs';
const scoreGate = await load('./score-gate.mjs');
const cellRows = await load('./cell-rows.mjs');

export const USAGE = [
  'usage: cell-census.mjs red-square <runId|runDir> [--section <sec>] [--json <out.json>] [--runs-root <dir>] [--tree-root <dir>]',
  '       cell-census.mjs frame-ink <runId|runDir> --refs <refs-rev-dir> [--json <out.json>] [--runs-root <dir>] [--tree-root <dir>]',
].join('\n');

// ── frame-ink: the frozen census as pure functions ───────────────────────────
// PAD/TOL and the class order are the wave-52 method's (frame-ink-census.json
// "method"); frozen so a test pins them.
export const FRAME_INK = Object.freeze({
  pad: 16,                                            // frame width, px, on the left, right and top
  tol: 8,                                             // a channel differs when |cap - ref| > tol
  classes: Object.freeze(['clean-frame', 'overrun-right', 'overrun-left', 'overrun-top', 'mixed', 'frame-colour(all-sides)']),
  tripwire: Object.freeze(['overrun-right', 'overrun-left']), // the classes that make exit 1
  listMax: 40,                                        // rows printed per tripwire class
});

// The frozen copy's stem: drop "css/<sec>/", join the rest with "__", drop
// .html/.htm. Kept as is (not safe-name.mjs) so the differential holds; a
// name safe() rewrites is a follow-up, see the lane note.
export function frameStem(test) {
  return test.split('/').slice(2).join('__').replace(/\.html?$/, '');
}

// Frame pixel counts of one decoded pair ({ data: RGBA, info: { width,
// height } }), or null for a width mismatch (skipped, as frozen). A height
// mismatch is compared over the shared rows. All four channels count.
export function frameCounts(cap, ref, { pad = FRAME_INK.pad, tol = FRAME_INK.tol } = {}) {
  if (cap.info.width !== ref.info.width) return null;
  const W = cap.info.width, H = Math.min(cap.info.height, ref.info.height);
  const differs = (x, y) => {
    const i = (y * W + x) * 4;
    for (let c = 0; c < 4; c++) if (Math.abs(cap.data[i + c] - ref.data[i + c]) > tol) return true;
    return false;
  };
  let left = 0, right = 0, top = 0;
  for (let y = 0; y < H; y++) {
    for (let x = 0; x < pad; x++) if (differs(x, y)) left++;
    for (let x = W - pad; x < W; x++) if (differs(x, y)) right++;
  }
  for (let y = 0; y < Math.min(pad, H); y++) for (let x = 0; x < W; x++) if (differs(x, y)) top++;
  return { left, right, top };
}

// The class of one compared cell (frozen precedence: all three sides first).
export function frameClass({ left, right, top }) {
  if (!left && !right && !top) return 'clean-frame';
  if (left && right && top) return 'frame-colour(all-sides)';
  if (right && !left && !top) return 'overrun-right';
  if (left && !right && !top) return 'overrun-left';
  if (top && !left && !right) return 'overrun-top';
  return 'mixed';
}

// The stdout report, byte for byte the frozen console.log lines.
export function frameReport({ run, refs, compared, skipped, counts, rows }) {
  const out = [`frame-ink census — run ${run} vs refs ${refs}`,
    `  scored cells compared ${compared} (skipped: no file / width mismatch ${skipped})`];
  for (const c of FRAME_INK.classes) out.push(`  ${c.padEnd(26)} ${counts[c] || 0}`);
  for (const c of FRAME_INK.tripwire) {
    for (const r of rows.filter((x) => x.class === c).slice(0, FRAME_INK.listMax)) {
      out.push(`    ${c}  ${r.platform.padEnd(8)} L${r.left} R${r.right} T${r.top}  ${r.pass ? 'P' : 'f'} ${r.ssim}  ${r.test}`);
    }
  }
  return out.join('\n') + '\n';
}

// The --json text (no trailing newline, as frozen). `counts` keeps first-seen
// key order, which is part of the bytes.
export function frameJson({ run, refs, compared, skipped, counts, rows }) {
  return JSON.stringify({ run, refs, pad: FRAME_INK.pad, tolerance: FRAME_INK.tol, compared, skipped, counts, cells: rows }, null, 1);
}

// 1 when a tripwire class is non-empty, else 0.
export function frameVerdict(counts) {
  return FRAME_INK.tripwire.reduce((n, c) => n + (counts[c] || 0), 0) ? 1 : 0;
}

// ── red-square: the shared CLI's line and --json, over censusRun ─────────────
// P is red-square-census.mjs's RED_SQUARE_PREDICATE (passed in: that module
// loads on use).
export function redSquareLine(runLabel, summary, P) {
  const p = summary.passing, f = summary.failing;
  return `red-square census ${runLabel}: scored cells ${summary.scoredCells} | PASSING red ${p.total} ` +
    `(web ${p.web} / ios ${p.ios} / android ${p.android}) over ${p.tests} tests | FAILING red ${f.total} ` +
    `(web ${f.web} / ios ${f.ios} / android ${f.android}) over ${f.tests} tests | predicate strict-red ` +
    `r>200&g<80&b<80, cap>${P.capMinPct}%, ref<=${P.refMaxPct}%\n`;
}
export function redSquareJson(runLabel, { cells, summary }) {
  return JSON.stringify({ runDir: runLabel, predicate: 'r>200&&g<80&&b<80; cap>0.5%; ref<=0%', summary, cells }, null, 1);
}

// ── CLI ──────────────────────────────────────────────────────────────────────
const VALUE_FLAGS = ['--section', '--json', '--runs-root', '--tree-root', '--refs'];
const MODE_FLAGS = { 'red-square': ['--section'], 'frame-ink': ['--refs'] };
const isDir = (p) => { try { return fs.statSync(p).isDirectory(); } catch { return false; } };

// Check everything that can be checked before any picture is read.
// Synchronous, so its UsageErrors are refusals. `ownRoot` stands in for "this
// tree" in resolveTreeRoot and the run lookup (tests pass a scratch dir).
export function prepare(argv, { env = process.env, cwd = process.cwd(), ownRoot } = {}) {
  const pos = checkArgv(argv, VALUE_FLAGS, 'cell-census');
  if (pos.length !== 2) throw new UsageError(`expected a mode and a run, got ${pos.length} positional argument(s)`);
  const [mode, runArg] = pos;
  if (!MODE_FLAGS[mode]) throw new UsageError(`unknown mode "${mode}" (red-square | frame-ink)`);
  for (const [m, flags] of Object.entries(MODE_FLAGS)) {
    if (m !== mode) for (const f of flags) if (argv.includes(f)) throw new UsageError(`${f} is not a ${mode} flag`);
  }
  const at = (v) => (v === undefined ? undefined : path.resolve(cwd, v));
  const runsRoot = at(takeFlag(argv, '--runs-root'));
  // The run: a path (as typed) or an id. An id prints as the dir it resolved
  // to, which is what the committed red-square records carry.
  if (runArg === '') throw new UsageError('empty run argument (an unset shell variable?)');
  const asPath = isDir(path.join(path.resolve(cwd, runArg), 'sections'));
  const ownRuns = ownRoot && path.join(ownRoot, 'tools', 'titan', 'runs');
  const dir = asPath ? path.resolve(cwd, runArg) : resolveRun(runArg, { runsRoot, env, ownRoot: ownRuns });
  if (!dir) throw new UsageError(`no run dir with sections/ for "${runArg}" (tried it as a path, then under: ${runsRoots({ runsRoot, env, ownRoot: ownRuns }).join(', ')})`);
  const treeRoot = resolveTreeRoot({ treeRoot: at(takeFlag(argv, '--tree-root')), env, ownRoot });
  const job = { mode, runArg, dir, treeRoot, label: mode === 'red-square' && !asPath ? dir : runArg };
  if (mode === 'red-square') {
    // Manifest ref paths are tree-relative; without the refs every ref reads
    // as absent and the census prints zeros with exit 0. Refuse instead.
    if (!isDir(path.join(treeRoot, 'tools', 'wpt', 'refs'))) throw new UsageError(`no refs tree: ${path.join(treeRoot, 'tools', 'wpt', 'refs')} is not a directory; pass --tree-root <a tree with tools/wpt/refs>`);
    const sec = takeFlag(argv, '--section');
    if (sec !== undefined && (sec.includes('/') || sec.includes('\\') || sec === '.' || sec === '..' || !isDir(path.join(dir, 'sections', sec)))) {
      throw new UsageError(`--section ${sec}: no such section in ${runArg}`);
    }
    job.sections = sec === undefined ? null : [sec];
    job.refFiles = checkRun(dir, { sections: job.sections, refPath: true }).map((p) => path.resolve(treeRoot, p));
  } else {
    const refsArg = takeFlag(argv, '--refs');
    if (refsArg === undefined) throw new UsageError('frame-ink needs --refs <refs-rev-dir>');
    // A relative --refs resolves against the tree root (where tools/wpt
    // lives), never the cwd; when the cwd ALSO holds a different dir by that
    // name, which one was meant is unknowable — refuse.
    const refs = path.resolve(treeRoot, refsArg);
    const here = path.resolve(cwd, refsArg);
    if (!isDir(refs)) throw new UsageError(`--refs ${refsArg}: ${refs} is not a directory (tree root ${treeRoot})`);
    if (!path.isAbsolute(refsArg) && isDir(here) && !sameDir(here, refs)) throw new UsageError(`--refs ${refsArg}: resolves to ${refs} (tree root) but ${here} exists too; pass an absolute path`);
    job.refs = refs;
    job.refsLabel = path.basename(refs);              // the frozen copy printed the rev dir NAME
    checkRun(dir);
  }
  // The --json target is checked writable now, written only at the end.
  const json = takeFlag(argv, '--json');
  if (json !== undefined) {
    const abs = path.resolve(cwd, json);
    if (isDir(abs)) throw new UsageError(`--json ${json} is a directory`);
    try { fs.accessSync(path.dirname(abs), fs.constants.W_OK); } catch { throw new UsageError(`--json ${json}: ${path.dirname(abs)} is not a writable directory`); }
    if (!isDir(path.dirname(abs))) throw new UsageError(`--json ${json}: ${path.dirname(abs)} is not a directory`);
    // Never a file the run reads (CONTRACT §2): nothing inside the run dir,
    // a section or capture dir (a symlink may place one outside the run), a
    // refs tree, nor a ref a manifest places outside tools/wpt/refs.
    if (insideAny(abs, [dir, ...readDirs(dir), path.join(treeRoot, 'tools', 'wpt', 'refs'), job.refs].filter(Boolean))) {
      throw new UsageError(`--json ${json}: inside the run dir or a refs tree; an input is never written`);
    }
    if ((job.refFiles || []).some((f) => sameEntry(abs, f))) throw new UsageError(`--json ${json}: a ref this run reads; an input is never written`);
    job.json = abs;
  }
  return job;
}

// The dirs whose files a census reads, beside the run dir itself: every
// section dir and its capture dirs (identity is compared, so a symlinked one
// counts where it really is).
function readDirs(dir) {
  const secs = fs.readdirSync(path.join(dir, 'sections')).map((s) => path.join(dir, 'sections', s)).filter(isDir);
  return [...secs, ...secs.flatMap((s) => Object.values(CAPTURE_DIRS).map((c) => path.join(s, c)).filter(isDir))];
}

// The frame-ink census over one run (async: sharp decodes). Loop order and
// row shape are the frozen copy's: loadRun section order, the run's cell
// order, rows {sec, test, platform, class, left, right, top, ssim, pass}.
// `why` splits the skips by reason (no capture, no ref, width) for the note.
export async function frameInkRun(dir, refs, { sharp = requireSharp() } = {}) {
  const { loadRun } = need(scoreGate), { splitKey } = need(cellRows);
  const raw = (file) => sharp(file).ensureAlpha().raw().toBuffer({ resolveWithObject: true });
  const counts = {}; const rows = []; const why = { cap: 0, ref: 0, width: 0 }; let compared = 0, skipped = 0;
  for (const [sec, section] of Object.entries(loadRun(dir).sections)) {
    for (const key of section.cells.keys()) {
      const [test, platform] = splitKey(key);
      const stem = frameStem(test);
      const capFile = path.join(dir, 'sections', sec, CAPTURE_DIRS[platform], `wpt__${sec}__${stem}.png`);
      const refFile = path.join(refs, sec, `${stem}.png`);
      if (!fs.existsSync(capFile)) { skipped++; why.cap++; continue; }
      if (!fs.existsSync(refFile)) { skipped++; why.ref++; continue; }
      const [cap, ref] = await Promise.all([raw(capFile), raw(refFile)]);
      const n = frameCounts(cap, ref);
      if (!n) { skipped++; why.width++; continue; }
      compared++;
      const cls = frameClass(n);
      counts[cls] = (counts[cls] || 0) + 1;
      if (cls !== 'clean-frame') rows.push({ sec, test, platform, class: cls, ...n, ...section.cells.get(key) });
    }
  }
  return { compared, skipped, counts, rows, why };
}

// Run a prepared job: { stdout, json (text or null), code }. Nothing is
// written here; cli() writes after every input was read.
export async function execute(job, opts = {}) {
  if (job.mode === 'red-square') {
    const { censusRun, RED_SQUARE_PREDICATE } = need(await load('./red-square-census.mjs'));
    const res = censusRun(job.dir, { sections: job.sections, repoRoot: job.treeRoot });
    // A record of zeros must mean "no red", never "nothing read": no scored
    // cell, or a ref the tree cannot give (a thin or wrong tree, which
    // censusRun reads as "never flagged"), is refused.
    const what = `${job.runArg}${job.sections ? ` --section ${job.sections[0]}` : ''}`;
    if (!res.cells.length) throw new UsageError(`${what}: no scored cell, nothing to census`);
    const noRef = res.cells.filter((c) => c.refRedPct === null);
    if (noRef.length) throw new UsageError(`${what}: ${noRef.length} of ${res.cells.length} scored cell(s) have no readable ref under ${job.treeRoot} (first: ${noRef[0].test}); pass --tree-root <the tree holding this run's refs>`);
    // A missing capture is the run's own fact (never flagged, as the old CLI
    // counted it); say how many on stderr, stdout stays the record's.
    const noCap = res.cells.filter((c) => c.capRedPct === null).length;
    if (noCap === res.cells.length) throw new UsageError(`${what}: none of ${noCap} scored cell(s) has a readable capture under ${job.dir}; nothing was judged`);
    return { stdout: redSquareLine(job.label, res.summary, RED_SQUARE_PREDICATE), json: job.json ? redSquareJson(job.label, res) : null, code: 0, note: noCap ? `red-square: ${noCap} scored cell(s) had no readable capture (never flagged)` : null };
  }
  const r = await frameInkRun(job.dir, job.refs, opts);
  const w = r.why, skips = `no capture ${w.cap} / no ref ${w.ref} / width mismatch ${w.width}`;
  // Exit 0 must mean "no side overrun", never "nothing compared" (a --refs
  // one level off skips every cell); a partial compare is said on stderr.
  if (!r.compared) throw new UsageError(`frame-ink compared 0 of ${r.skipped} scored cell(s) (${skips}); is --refs ${job.refsLabel} this run's refs revision dir?`);
  const doc = { run: job.label, refs: job.refsLabel, ...r };
  return { stdout: frameReport(doc), json: job.json ? frameJson(doc) : null, code: frameVerdict(r.counts), note: r.skipped ? `frame-ink: ${r.skipped} of ${r.compared + r.skipped} scored cell(s) not compared (${skips}); the counts cover the rest only` : null };
}

// ONE catch-all for the whole run (the async part included): any failure is
// exit 2 with one line, formatted by runMain like every shared tool.
export async function cli(argv, opts = {}) {
  try {
    const job = prepare(argv, opts);
    const out = await execute(job, opts);
    if (out.json !== null) writeOutput(job.json, out.json);
    process.stdout.write(out.stdout);
    if (out.note) console.error(out.note);
    return out.code;
  } catch (e) {
    return runMain(() => { throw e; }, argv, USAGE);
  }
}

// The verdict is set first; a stdout 'error' (EPIPE, EBADF) is emitted
// asynchronously after the write, so the guard's 2 lands on top of it.
if (isMain(import.meta.url)) {
  guardStdout(process.stdout, 'cell-census', () => { process.exitCode = 2; });
  process.exitCode = await cli(process.argv.slice(2));
}
