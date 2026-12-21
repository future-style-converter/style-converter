#!/usr/bin/env node
// tools/titan/adjudicate.mjs — the closing-gate adjudicator (CLI over adjudicate-lib.mjs).
//
// What it is for: read the score of record of a wave's closing gate against
// the rules the plan pre-registered (R1–R5 enforced, R6 read out; see
// adjudicate-lib.mjs) and print one ok/FAIL line per rule, naming every cell.
// Exit 0 = R1–R5 hold, 1 = a rule broke (do not ship), 2 = refused (usage
// error, unreadable input, a repeated or empty flag, ORDER, SAME RUN,
// NOT A --movers 0 RECORD, GEOMETRY PAIR) or could not finish (a wrong-shape
// input makes a rule throw; runMain's catch-all prints one line, exit 2).
//
// Why it exists: the per-wave copies (wave53/54/55-gate/adjudicate.mjs)
// resolved the plan from their own depth below the repo root and defaulted
// --base to their wave's opening run; moving one meant editing both. Here the
// plan is named (--exp <file> or --wave <NN>) and the base comes from the
// plan's `base` key or --base — never from a literal.
//
// Provenance: tools/titan/results/wave55-gate/adjudicate.mjs (git blob
// 54e02a380a34e3c59017b77e8867e2e493595b30); the rules moved verbatim into
// adjudicate-lib.mjs. The wave-55 record reproduces with
//   node tools/titan/adjudicate.mjs tools/titan/results/wave55-gate/score-final.json \
//     --geometry tools/titan/results/wave55-gate/geometry-final.json --wave 55
// and the wave-54 record with --exp tools/titan/results/wave54-plan/expectations.json
// --base wave54-open (that plan has no `base` key).
//
// Inputs:
//   <score.json>    score-gate.mjs <base> <run> --movers 0 --json … (the plan's
//                   `scoreOfRecord`; never a thresholded --movers 0.005 record)
//   --geometry      geometry-gate JSON {run, base, rows[]} for the same pair
//                   (read for R6's retirement only; without it nothing retires)
// It reads only the files named and writes nothing but stdout / stderr.
import fs from 'node:fs';
import { UsageError, takeFlag, positionals, planPathFromArgs, loadPlan, runMain, isMain, resolveRun } from './gate-common.mjs';
import { adjudicate, chooseBase, sameRunMessage } from './adjudicate-lib.mjs';

export const USAGE = 'usage: adjudicate.mjs <score.json> (--exp <expectations.json> | --wave <NN>) [--base <run>] [--geometry <geometry.json>]';
const VALUE_FLAGS = ['--exp', '--wave', '--base', '--geometry'];

// A JSON input that is missing or not JSON is a refusal (exit 2), not a stack
// trace (which exits 1 and reads as "a rule broke").
function readJson(file, what) {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch (e) {
    throw new UsageError(`cannot read ${what} ${file}: ${e.message}`);
  }
}

// Two different ids that are ONE run dir — a link alias, or a letter-case
// spelling on a case-insensitive volume (round 4, S2) — pass the library's
// pure SAME RUN guard. Best effort: when both ids resolve (gate-common
// resolveRun: the id as a path, this tree's runs/, then TITAN_RUNS_ROOT) to
// the same device + inode, the record is refused like any self record. When
// either id resolves nowhere (CI, a record read away from its runs) nothing
// is decided here and the library's id comparison stands.
function sameRunDir(score) {
  const a = resolveRun(score.prev), b = resolveRun(score.cur);
  if (!a || !b) return false;
  const sa = fs.statSync(a), sb = fs.statSync(b);
  return sa.dev === sb.dev && sa.ino === sb.ino;
}

// Returns { exit, stdout, stderr } so a caller (the readout lane) can import
// it; main() below prints and exits.
export function run(argv) {
  // Every value flag is checked first, so "--exp" with no value is a usage
  // error whatever else is wrong (the wave-55 copy's behaviour).
  for (const f of VALUE_FLAGS) takeFlag(argv, f);
  // takeFlag reads the first occurrence only, so a second one (with or
  // without a value) would be dropped without a word — two plans typed would
  // be adjudicated against the first. A repeated value flag is refused.
  const repeated = VALUE_FLAGS.find((f) => argv.filter((a) => a === f).length > 1);
  if (repeated) throw new UsageError(`${repeated} given more than once`);
  const unknown = argv.filter((a) => a.startsWith('--') && !VALUE_FLAGS.includes(a));
  if (unknown.length) throw new UsageError(`unknown flag ${unknown[0]}`);
  // An empty value (--base "") would read as "flag absent" below and be
  // dropped without a word (verify N5); refused for every value flag at once.
  const empty = VALUE_FLAGS.find((f) => takeFlag(argv, f) === '');
  if (empty) throw new UsageError(`${empty} given an empty value`);
  const pos = positionals(argv, VALUE_FLAGS);
  if (pos.length !== 1) throw new UsageError(`exactly one <score.json> is required, got ${pos.length}`);
  const planFile = planPathFromArgs(argv);
  const exp = loadPlan(planFile);
  const chosen = chooseBase(exp, takeFlag(argv, '--base'));
  if (chosen.error) throw new UsageError(chosen.error);
  const score = readJson(pos[0], 'score record');
  // The geometry path is kept as typed: it appears in output (GEOMETRY PAIR,
  // a missing row) and must not depend on the caller's cwd.
  const geometryPath = takeFlag(argv, '--geometry') ?? null;
  const geometry = geometryPath ? readJson(geometryPath, 'geometry JSON') : null;
  if (sameRunDir(score)) return { exit: 2, stdout: [], stderr: sameRunMessage(score) };
  return adjudicate({ score, exp, geometry, geometryPath, base: chosen.base });
}

// console.log / console.error, as the frozen copy used, not a bare
// process.stdout.write: the console swallows a write error, so a reader that
// closes the pipe early (| head -1, grep -m1) cannot turn a holding verdict
// into an unhandled EPIPE and exit 1 (skeptic S2). The bytes are the same:
// the lines joined by "\n" plus the "\n" console.log appends.
function main(argv) {
  const r = run(argv);
  if (r.stdout.length) console.log(r.stdout.join('\n'));
  if (r.stderr) console.error(r.stderr);
  return r.exit;
}

if (isMain(import.meta.url)) {
  process.exitCode = runMain(main, process.argv.slice(2), USAGE);
}
