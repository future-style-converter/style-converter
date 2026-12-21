#!/usr/bin/env node
// tools/titan/cells.mjs — read the scored cells of gate runs: look cells up
// across runs, or freeze every scored cell of one run into a file.
//
// Why this file exists: the per-wave cell read-outs (wave52-gate/cells.mjs,
// wave54/55-plan/snapshot-cells.mjs, the campaign tree's wave56-plan/cells.mjs)
// were re-forked each wave for two reasons only — a hard-coded default run,
// and output written BESIDE the script, so a new wave needed a new folder to
// write into. This tool takes the run and every output path as arguments,
// and keeps each frozen copy's output byte for byte (formats live in
// cell-rows.mjs, with their provenance). "Scored" and "P" mean what the gate
// means: cells come from score-gate.mjs loadRun, the scorer of record.
//
// Usage:
//   node tools/titan/cells.mjs lookup '<terms>' <run> [<run> …] [--runs-root <dir>]
//       stdout: one line per matching cell, one "P|f ssim" column per run
//       ("—" = not scored there). <terms>: `|`-separated alternatives of
//       space-separated words that must all occur (case-insensitive plain
//       substrings, never a regex) in "css/<sec>/<test>.html|<platform>".
//   node tools/titan/cells.mjs dump <run> [--json <out.json>] [--tsv <out.tsv>]
//       [--summary <out.txt>] [--runs-root <dir>]
//       --json     {run, totals:{web:[pass,scored],…}, cells:{"<sec>/<path>.html <platform>": "P 0.9818"}}
//       --tsv      section \t test \t platform \t PASS|FAIL \t ssim(4 dp)
//       --summary  per-section passing/measured + the failing cells by test
//       At least one of the three is required; nothing else is written.
//
// A run is an id or a path (gate-common resolveRun: the path, then
// --runs-root, then tools/titan/runs/, then $TITAN_RUNS_ROOT). The id as
// typed is what the JSON / summary record, as the frozen copies did.
// This tool reads no plan: --exp / --wave are a usage error.
//
// Exit codes: 0 done; 2 usage error (an unknown, unused or repeated flag, too;
// a lookup term cannot start with "--"), a run that resolves to no run dir
// (the wave-52 copy crashed with a TypeError there instead), an output path
// that cannot be written (checked for every output BEFORE any is written), a
// test name the TSV cannot carry (a tab or newline in it), or any error nobody
// planned for (runMain prints one REFUSED line, never a stack).
// The exit code is set with process.exitCode, never process.exit(): exit()
// drops queued stdout writes, so a lookup table piped to a slow reader was cut
// at the pipe buffer (64 KB) with exit 0.
//
// Provenance: wave52-gate/cells.mjs (blob 56f29fa15abd3c39290c36b4a100c039d8083a57),
// wave55-plan/snapshot-cells.mjs (blob 7785407668a2d7de8eb232453e30fd1580e0116e),
// and the campaign tree's wave56-plan/cells.mjs (untracked there on 2026-12-18;
// git hash-object 1addf14794406af38d85564a515956ca760561ce; vendored copy:
// tools/titan/fixtures/cells/wave56/cells.mjs.txt).
import fs from 'node:fs';
import path from 'node:path';
import { loadRun } from './score-gate.mjs';
import { UsageError, requireRun, takeFlag, positionals, runsRootFromArgs, runMain, isMain } from './gate-common.mjs';
import { lookupLines, jsonDump, tsvDump, tsvUnsafeKey } from './cell-rows.mjs';

export const USAGE = "usage: cells.mjs lookup '<terms>' <run> [<run> …] | cells.mjs dump <run> [--json <out>] [--tsv <out>] [--summary <out>]  [--runs-root <dir>]";

// Flags that carry a value, per subcommand; positionals() skips them and
// their values. --exp / --wave are refused by name in main().
const FLAGS = { lookup: ['--runs-root'], dump: ['--json', '--tsv', '--summary', '--runs-root'] };
const VALUE_FLAGS = FLAGS.dump;

// Every "--" argument must be a flag the subcommand takes, given once.
// positionals() skips every "--" word silently and takeFlag() reads only the
// first occurrence, so a misspelled flag ("--tsv=x"), a flag the subcommand
// ignores (lookup --json) or a repeated one (--json a --json b) would be
// dropped with exit 0 and its output never written; and a lookup term
// starting with "--" would vanish and shift the first run into the terms.
// Local until gate-common has it (lane note, ORCHESTRATOR REQUESTS).
export function rejectUnknownFlags(argv, allowed) {
  const seen = new Set();
  for (let i = 0; i < argv.length; i++) {
    if (!argv[i].startsWith('--')) continue;
    if (!allowed.includes(argv[i])) throw new UsageError(`unknown flag "${argv[i]}" (flags: ${allowed.join(', ')}; a lookup term cannot start with "--")`);
    if (seen.has(argv[i])) throw new UsageError(`${argv[i]} given twice`);
    seen.add(argv[i]); // a flag's value never starts with "--" (takeFlag refuses one)
  }
}

// Refuse before writing anything when an output cannot be written: an
// existing path must be a writable regular file, a new one needs a writable
// directory. So a bad --tsv / --summary never leaves the --json written. A
// failure the check cannot foresee (a full disk) still ends as one REFUSED
// line through runMain, exit 2.
function checkWritable(file, flag) {
  const shown = `${flag} ${file}`;
  if (fs.existsSync(file)) {
    if (!fs.statSync(file).isFile()) throw new UsageError(`${shown}: exists and is not a regular file`);
    try { fs.accessSync(file, fs.constants.W_OK); } catch { throw new UsageError(`${shown}: exists and is not writable`); }
    return;
  }
  try { fs.accessSync(path.dirname(path.resolve(file)), fs.constants.W_OK); } catch { throw new UsageError(`${shown}: directory ${path.dirname(file)} does not exist or is not writable`); }
}

// Resolve one run id/path to a loaded run, refusing (exit 2) with every root
// that was searched when it is not found.
function load(id, runsRoot) {
  return loadRun(requireRun(id, { runsRoot }));
}

// `lookup '<terms>' <run>…` — print the lookup table on stdout.
function lookup(pos, runsRoot) {
  const [terms, ...runs] = pos;
  // Empty terms matched nothing and printed nothing in the frozen copy — a
  // silent empty table. Refuse instead: nobody asks for zero cells on purpose.
  if (terms === undefined || !terms.trim()) throw new UsageError('lookup needs non-empty <terms>');
  if (!runs.length) throw new UsageError('lookup needs at least one <run>');
  for (const line of lookupLines(runs.map((r) => load(r, runsRoot)), terms)) console.log(line);
  return 0;
}

// `dump <run> --json|--tsv|--summary <out>` — write the requested formats to
// exactly the paths given, then print one line per file on stdout.
function dump(pos, argv, runsRoot) {
  if (pos.length !== 1) throw new UsageError(`dump takes exactly one <run>, got ${pos.length}`);
  const outs = { json: takeFlag(argv, '--json'), tsv: takeFlag(argv, '--tsv'), summary: takeFlag(argv, '--summary') };
  if (!outs.json && !outs.tsv && !outs.summary) throw new UsageError('dump needs --json <out>, --tsv <out> and/or --summary <out> (it never writes beside itself)');
  const runId = pos[0];
  const run = load(runId, runsRoot);
  for (const [k, f] of Object.entries(outs)) if (f) checkWritable(f, `--${k}`);
  // Everything is computed and every refusal raised before the first write.
  const j = outs.json ? jsonDump(runId, run) : null;
  let t = null;
  if (outs.tsv || outs.summary) {
    const bad = tsvUnsafeKey(run);
    if (bad !== null) throw new UsageError(`test name in ${JSON.stringify(bad)} holds a tab or newline; the TSV / summary cannot carry it`);
    t = tsvDump(runId, run);
  }
  const lines = [];
  if (j) {
    fs.writeFileSync(outs.json, j.text);
    // Same line as snapshot-cells.mjs, with the output path as typed.
    lines.push(`${j.summary} → ${outs.json}`);
  }
  if (t) {
    if (outs.tsv) fs.writeFileSync(outs.tsv, t.tsv);
    if (outs.summary) fs.writeFileSync(outs.summary, t.summary);
    // The wave-56 copy's two stdout lines.
    lines.push(t.total, t.cellsLine);
  }
  for (const l of lines) console.log(l);
  return 0;
}

// The CLI: argv is process.argv minus node and the script.
export function main(argv) {
  // No plan is read here; a plan flag means the caller has the wrong tool.
  if (argv.includes('--exp') || argv.includes('--wave')) throw new UsageError('cells.mjs reads no plan: --exp / --wave are not accepted');
  const [cmd, ...pos] = positionals(argv, VALUE_FLAGS);
  if (cmd !== 'lookup' && cmd !== 'dump') throw new UsageError(cmd === undefined ? 'no subcommand (lookup | dump)' : `unknown subcommand "${cmd}" (lookup | dump)`);
  rejectUnknownFlags(argv, FLAGS[cmd]);
  const runsRoot = runsRootFromArgs(argv);
  return cmd === 'lookup' ? lookup(pos, runsRoot) : dump(pos, argv, runsRoot);
}

// exitCode, not exit(): let node flush stdout to a slow pipe reader first.
if (isMain(import.meta.url)) process.exitCode = runMain(main, process.argv.slice(2), USAGE);
