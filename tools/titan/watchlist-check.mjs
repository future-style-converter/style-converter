#!/usr/bin/env node
// tools/titan/watchlist-check.mjs — does every line of a watchlist match at
// least one SCORED cell of a run?
//
// Why: a watch line that matches zero cells attributes nothing at the gate
// (plan-skeptic-1 C7 found 11 of 176 such lines in the wave-52 list, the L7
// headline flip among them). Every gate read-out therefore runs this check
// before it trusts a watchlist ("must print `unmatched 0`").
//
// It replays score-gate.mjs's OWN matching by importing `loadRun` and
// `watchCells` (no re-implementation, so it cannot drift): a pattern is a
// substring of `${sectionDir}/${manifestKey}`, and an optional second token
// restricts the platform.
//
// Provenance: promoted from tools/titan/results/wave52-plan/watchlist-check.mjs
// (git blob 7ff1bb56d7116853e0e66140b5391da65a162929), the only version, never
// forked. What changed: the run and the watchlist are explicit (--run /
// --watch; the RUN / WATCH env names are kept as a fallback) — the per-wave
// copy defaulted to a wave-51 run and the watchlist beside itself, and that
// default is what forces a copy per wave. Runs resolve through gate-common's
// requireRun (path, --runs-root, tools/titan/runs/, $TITAN_RUNS_ROOT). The
// printed report is byte-identical to the per-wave copy's.
//
// Usage: node tools/titan/watchlist-check.mjs --run <id|path> --watch <file> [--runs-root <dir>]
//   (--watch - , /dev/stdin or /dev/fd/0 reads the list from stdin)
// Exit: 0 every line matched; 1 some line unmatched; 2 usage / missing or
// unreadable input (no run, a list that cannot be read or has no watch line,
// a run whose sections/manifests cannot be read). Exit 1 means ONLY
// "a watch line is unmatched", so a read-out can trust it.
import fs from 'node:fs';
import path from 'node:path';
import { loadRun, watchCells } from './score-gate.mjs';
import { UsageError, takeFlag, hasFlag, positionals, requireRun, runsRootFromArgs, runMain, isMain } from './gate-common.mjs';

export const USAGE = 'usage: watchlist-check.mjs --run <id|path> --watch <file> [--runs-root <dir>]   (env RUN / WATCH accepted as fallbacks)';

// The report over one loaded run. Pure: `run` is score-gate's loadRun()
// shape, `lines` the watchlist file split on '\n', `runName` the label the
// header prints (the run dir's basename, as the per-wave copy printed it).
// Returns { lines: string[], unmatched: string[] }.
export function watchlistReport(run, lines, runName) {
  // The same filter watchCells applies: trimmed, non-empty, not a comment.
  const watches = lines.map(l => l.trim()).filter(l => l && !l.startsWith('#'));
  // One run on both sides: watchCells matches over the union of the two
  // runs' scored cell keys, so prev == cur replays it against the run alone.
  const rows = watchCells(run, run, lines);

  // Matched cells per watch line (watchCells tags each row with its line).
  const hits = new Map(watches.map(w => [w, 0]));
  for (const r of rows) hits.set(r.watch, (hits.get(r.watch) || 0) + 1);

  let scored = 0;
  for (const s of Object.values(run.sections)) scored += s.cells.size;
  // Distinct cells, because two watch lines may match the same cell.
  const distinct = new Set(rows.map(r => `${r.sec}/${r.test}|${r.platform}`)).size;
  const unmatched = watches.filter(w => !hits.get(w));

  const out = [`watchlist-check  run=${runName}  scored-cells=${scored}  watch-lines=${watches.length}  matched-cells(distinct)=${distinct}`];
  for (const w of watches) if (hits.get(w)) out.push(`  ok   ${String(hits.get(w)).padStart(4)}  ${w}`);
  if (unmatched.length) {
    out.push(`  UNMATCHED (${unmatched.length}) — these attribute nothing at the gate:`);
    for (const w of unmatched) out.push(`    ${w}`);
  } else {
    out.push('  unmatched 0');
  }
  return { lines: out, unmatched };
}

// Parse argv into { run, watch, runsRoot }. A flag wins over its env name;
// neither is a usage error (there is no default run and no default list).
export function parseArgs(argv, env = process.env) {
  // A plan-reading flag here means the caller confused this tool with a
  // plan reader; refuse rather than ignore it (CONTRACT §2 Parameters).
  for (const f of ['--exp', '--wave']) if (hasFlag(argv, f)) throw new UsageError(`${f} is not accepted: watchlist-check reads no plan (pass --watch <file>)`);
  const known = ['--run', '--watch', '--runs-root'];
  for (const a of argv) if (a.startsWith('--') && !known.includes(a)) throw new UsageError(`unknown flag ${a}`);
  const extra = positionals(argv, known);
  if (extra.length) throw new UsageError(`unexpected argument ${extra[0]}`);
  // A value flag is taken once, and an empty value is refused, not replaced
  // by the env fallback: `--run "$UNSET"` with an exported RUN would check a
  // run the caller did not type (verify2 M5), and a repeated flag would have
  // one of its values dropped without a word (verify2 M4).
  for (const f of known) if (argv.filter(a => a === f).length > 1) throw new UsageError(`${f} given more than once`);
  const flag = (name, fallback) => {
    const v = takeFlag(argv, name);
    if (v === '') throw new UsageError(`${name} given an empty value`);
    return v === undefined ? fallback : v;
  };
  const run = flag('--run', env.RUN);
  const watch = flag('--watch', env.WATCH);
  if (!run) throw new UsageError('no run named: give --run <id|path>');
  if (!watch) throw new UsageError('no watchlist named: give --watch <file>');
  return { run, watch, runsRoot: runsRootFromArgs(argv) };
}

// What to read for a --watch value. The names of this process's own stdin
// ('-', /dev/stdin, /dev/fd/0) read file descriptor 0 itself (verify2 X1):
// on Linux, opening /dev/stdin re-opens /proc/self/fd/0, which the kernel
// refuses (ENXIO) when fd 0 is a socket — what node's spawn({ input }) and
// many process managers hand a child — while macOS duplicates fd 0 and
// succeeds. Reading fd 0 behaves the same on both, for a pipe, a socket or a
// redirected file. Every other value is a path, read as the caller typed it.
export const STDIN_NAMES = Object.freeze(['-', '/dev/stdin', '/dev/fd/0']);
export function watchSource(watch) {
  return STDIN_NAMES.includes(watch) ? 0 : watch;
}

export function main(argv, env = process.env) {
  const opts = parseArgs(argv, env);
  // No per-shape guard on the inputs: a list or run that cannot be read (a
  // missing, unreadable or directory list; a corrupt or null manifest; a
  // `sections` that is a file) throws here, and runMain turns ANY throw into
  // one REFUSED line + exit 2 (skeptic S7, verify N1). So exit 1 stays
  // "a watch line is unmatched" only. A pipe (<(…), a FIFO) is read like a
  // file, as the per-wave copy read it (verify N4).
  const lines = fs.readFileSync(watchSource(opts.watch), 'utf8').split('\n');
  // A list with no watch line would print "unmatched 0" and exit 0 — the
  // line read-outs trust — while checking nothing (S8).
  if (!lines.some(l => l.trim() && !l.trim().startsWith('#'))) throw new UsageError(`watchlist has no watch line (only blanks / comments): ${opts.watch}`);
  // requireRun names every root it tried. No committed record pins the
  // per-wave copy's bare "run dir not found" line (S6), so the shared
  // wording applies (CONTRACT §2).
  const runDir = requireRun(opts.run, { runsRoot: opts.runsRoot, env });
  // A corrupt manifest's error names no file; prefix the run dir so the
  // one REFUSED line says which run of many it was (verify2 M6). The error
  // keeps its class, so runMain still prints e.g. "SyntaxError: run <dir>: …".
  let loaded;
  try { loaded = loadRun(runDir); } catch (e) { if (e instanceof Error) e.message = `run ${runDir}: ${e.message}`; throw e; }
  const rep = watchlistReport(loaded, lines, path.basename(runDir));
  for (const l of rep.lines) console.log(l);
  return rep.unmatched.length ? 1 : 0;
}

if (isMain(import.meta.url)) process.exitCode = runMain(argv => main(argv), process.argv.slice(2), USAGE);
