#!/usr/bin/env node
// tools/titan/ab-diff.mjs — one device A/B, read out per cell (the shared copy).
//
// What it is for: an A/B arm is a short gate run of the integrated tree with
// ONE unit taken out (the EXCLUDE run, `<wave>-ab-<arm>`); the INCLUDE run is
// the run it is read against (normally the closing gate). Every scored cell
// of the exclude run's sections is compared with the same cell of the include
// run. A verdict flip, or a move of at least <threshold> SSIM, is what the
// unit did on device; everything else in those sections is what it did NOT
// do (the control, and the reason whole sections are run). Δ = include −
// exclude, i.e. what the dropped unit contributed.
//
// Why a shared copy: the read-out had one version since wave 52 and every
// later runner and plan called it by its per-wave path
// (tools/titan/results/wave52-gate/ab-diff.mjs), with a relative import of
// the scorer that ties it to that folder depth and a run lookup that only
// sees the runs/ dir of the tree holding the script. Here the run lookup is
// gate-common's resolveRun (a path, --runs-root, this tree's runs/, then
// $TITAN_RUNS_ROOT) and the report is a pure function a test can pin.
//
// Provenance: started from tools/titan/results/wave52-gate/ab-diff.mjs, git
// blob 13121a320698d4861a884e2d663b3ab3dba327b0 (unchanged since wave 52).
// The output bytes are that copy's, line for line, including the refusal
// `no run dir for <id>` (exit 2) that wave55-gate/final/ab-drop-L6-U2
// .refused.txt pins. Changes on purpose: a flag without its value, an unknown
// flag, a non-numeric threshold, a positional count other than two, and
// --wave / --exp (this tool reads no plan) are usage errors (exit 2) where
// the frozen copy ate or ignored them; and three inherited wrong answers are
// fixed (no record pins them): a test name holding '|' is compared (cells are
// split at the last '|'), a corrupt manifest and a run with no section are
// refused with exit 2 instead of a stack trace / an empty "0 cells" read-out.
// New: --only-runs-root, the frozen reader's reach (only its own tree's runs/)
// made explicit for a reader that no longer sits in that tree.
//
// Usage: node tools/titan/ab-diff.mjs <excludeRun> <includeRun>
//          [--threshold 0.002] [--platforms web,ios,android] [--runs-root DIR [--only-runs-root]]
//   --only-runs-root  each run is a bare id (one path segment) read as <runs-root>/<id>
//                     and nowhere else: not as a path, not under this tree's runs/
//                     or $TITAN_RUNS_ROOT (what ab-arms.sh passes).
// Exit: 0 read-out printed · 2 usage error, a run dir not found, unreadable,
//       or holding no section.
import path from 'node:path';
import { loadRun } from './score-gate.mjs';
import { resolveRun, takeFlag, hasFlag, positionals, runMain, isMain, UsageError } from './gate-common.mjs';

export const USAGE = 'usage: ab-diff.mjs <excludeRun> <includeRun> [--threshold N] [--platforms a,b] [--runs-root DIR [--only-runs-root]]';
const VALUE_FLAGS = ['--threshold', '--platforms', '--runs-root'];
const BARE_FLAGS = ['--only-runs-root'];
const BARE_ID = /^[A-Za-z0-9][A-Za-z0-9._-]*$/;      // the arm-name rule of ab-arms.sh (no '/', not '.' or '..')

// The comparison, on two runs already loaded by score-gate's loadRun (so
// "scored" and "pass" mean what the gate means). Pure: no fs, no process.
// Returns every fact the report prints, in the frozen copy's order.
export function abDiff(exclude, include, { threshold = 0.002, platforms = ['web', 'ios', 'android'] } = {}) {
  const rows = [];
  const absent = [];                                  // exclude sections the include run lacks
  let compared = 0, identical = 0;
  for (const [sec, section] of Object.entries(exclude.sections)) {
    const other = include.sections[sec];
    if (!other) { absent.push(sec); continue; }
    // The union of both arms' scored cells: a cell only one arm scored is a finding too.
    for (const k of new Set([...section.cells.keys(), ...other.cells.keys()])) {
      // score-gate keys a cell `${test}|${platform}`: split at the LAST '|', so a
      // test name that holds a '|' keeps it (the frozen split('|') dropped such
      // a cell — its platform read as part of the name — and never reported it).
      const cut = k.lastIndexOf('|');
      const test = k.slice(0, cut), platform = k.slice(cut + 1);
      if (!platforms.includes(platform)) continue;
      const a = section.cells.get(k), b = other.cells.get(k);
      compared++;
      if (!a || !b) { rows.push({ sec, test, platform, kind: a ? 'only-exclude' : 'only-include', a, b, delta: 0 }); continue; }
      // Rounded to 4 places BEFORE the threshold test, as the frozen copy does:
      // a raw 0.00199999 that rounds to 0.002 is a mover.
      const delta = +(b.ssim - a.ssim).toFixed(4);
      if (a.pass !== b.pass) rows.push({ sec, test, platform, kind: b.pass ? 'flip f→P' : 'flip P→f', a, b, delta });
      else if (Math.abs(delta) >= threshold) rows.push({ sec, test, platform, kind: 'mover', a, b, delta });
      else identical++;
    }
  }
  // Flips first, then movers by size: the read-out order of an A/B. Array
  // sort is stable, so equal keys keep the cell walk order (part of the bytes).
  const isFlip = r => (r.kind.startsWith('flip') ? 0 : 1);
  rows.sort((p, q) => isFlip(p) - isFlip(q) || Math.abs(q.delta) - Math.abs(p.delta));
  return { absent, sections: Object.keys(exclude.sections), rows, compared, identical };
}

// The report lines, byte for byte the frozen copy's console.log calls: the
// "absent from" lines (printed during its walk, so before the header), the
// header, the count line, then one line per row. Ids are echoed as typed.
export function formatAbDiff(result, { excludeId, includeId, threshold, platforms }) {
  const show = x => (x ? `${x.pass ? 'P' : 'f'} ${x.ssim}` : '—');
  const lines = result.absent.map(sec => `section ${sec}: absent from ${includeId} — not compared`);
  lines.push(`A/B  exclude=${excludeId}  include=${includeId}  sections=${result.sections.join(',')}  platforms=${platforms.join(',')}`);
  lines.push(`compared ${result.compared} cells: ${result.rows.length} differ (flip, or |Δ| ≥ ${threshold}), ${result.identical} within threshold`);
  for (const r of result.rows) {
    lines.push(`  ${r.kind.padEnd(12)} ${r.platform.padEnd(8)} ${show(r.a).padEnd(9)} → ${show(r.b).padEnd(9)} Δ${r.delta >= 0 ? '+' : ''}${r.delta}  ${r.test}`);
  }
  return lines;
}

// Parse argv (without node and the script). Throws UsageError; returns the
// options otherwise. Kept apart from main() so a test can pin the parsing.
export function parseArgs(argv) {
  for (const a of argv) {
    if (a === '--wave' || a === '--exp') throw new UsageError(`${a}: ab-diff reads no plan (name the two runs)`);
    if (a.startsWith('--') && !VALUE_FLAGS.includes(a) && !BARE_FLAGS.includes(a)) throw new UsageError(`unknown flag ${a}`);
  }
  const thresholdRaw = takeFlag(argv, '--threshold') ?? '0.002';
  const threshold = Number(thresholdRaw);
  if (thresholdRaw.trim() === '' || !Number.isFinite(threshold)) throw new UsageError(`--threshold wants a number, got "${thresholdRaw}"`);
  const platforms = (takeFlag(argv, '--platforms') ?? 'web,ios,android').split(',');
  const pos = positionals(argv, VALUE_FLAGS);
  if (pos.length !== 2) throw new UsageError(`want exactly two runs (exclude, include), got ${pos.length}`);
  const runsRoot = takeFlag(argv, '--runs-root');
  const onlyRunsRoot = hasFlag(argv, '--only-runs-root');
  if (onlyRunsRoot && !runsRoot) throw new UsageError('--only-runs-root needs --runs-root DIR');
  // Under --only-runs-root a run is a name inside --runs-root, never a path: a '/', '.' or
  // '..' would reach a run outside it (verify N2: a path-valued include run of another tree).
  for (const id of pos) {
    if (onlyRunsRoot && !BARE_ID.test(id)) throw new UsageError(`--only-runs-root: "${id}" is not a run id (one name under --runs-root)`);
  }
  return { excludeId: pos[0], includeId: pos[1], threshold, platforms, runsRoot, onlyRunsRoot };
}

// The CLI. `io` is injectable so a test can drive main() without a process.
export function main(argv, { env = process.env, out = s => process.stdout.write(s), err = s => process.stderr.write(s) } = {}) {
  const o = parseArgs(argv);
  // The exclude run loads first, and each missing run is refused with the
  // frozen copy's own line (a committed record pins it byte for byte).
  const runs = [];
  for (const id of [o.excludeId, o.includeId]) {
    // --only-runs-root: <runs-root>/<id> is the ONE candidate — the frozen reader's
    // reach when it sat in the tree whose runs it read. ab-arms.sh passes it so a
    // same-named run of ANOTHER tree (the reader's own runs/, $TITAN_RUNS_ROOT, or a
    // dir of that name in the cwd) is never read as the arm's include run (skeptic
    // S1, verify N1). The joined path is the value; ownRoot '' and env {} leave
    // runsRoots() no root to add, so nothing else is tried.
    const dir = o.onlyRunsRoot
      ? resolveRun(path.resolve(o.runsRoot, id), { ownRoot: '', env: {} })
      : resolveRun(id, { runsRoot: o.runsRoot, env });
    if (!dir) { err(`no run dir for ${id}\n`); return 2; }
    // Two refusals the frozen copy lacked (skeptic S4; no record pins either
    // case): a corrupt manifest was a stack trace with exit 1, and a run with
    // no section read out as "compared 0 cells" with exit 0 — which a runner
    // that accepts any exit-0 read-out recorded as evidence.
    let run;
    try { run = loadRun(dir); } catch (e) { err(`cannot read run ${id}: ${e.message}\n`); return 2; }
    if (Object.keys(run.sections).length === 0) { err(`no section in the run dir for ${id}\n`); return 2; }
    runs.push(run);
  }
  const lines = formatAbDiff(abDiff(runs[0], runs[1], o), o);
  out(lines.join('\n') + '\n');
  return 0;
}

if (isMain(import.meta.url)) {
  // runMain prints a UsageError as "<usage>\n  REFUSED — <message>" and returns 2.
  process.exitCode = runMain(argv => main(argv), process.argv.slice(2), USAGE);
}
