#!/usr/bin/env node
// tools/titan/probe-readout.mjs — a plan's revert rules 1, 2 and 3 (and the score side of rule 5) at a device probe, as
// code, for ANY wave: read one `score-gate.mjs <base> <probe> --movers 0 --json` record against the wave's plan.
//
// Why it exists: waves 54 and 55 each forked this reader into their plan folder, with the plan path, the base run and the
// may-move owner baked in (the next wave would have forked a third). The plan is now named (--exp / --wave), the base is
// --base or the plan's "base", and the may-move owner is the plan's optional mayMoveOwner or --may-move-owner.
//
// Provenance: tools/titan/results/wave55-plan/probe-readout.mjs (git blob d341ae46c85594e6faa4ed02bc3abfe782f131c7);
// the engine is in probe-readout-lib.mjs. Output bytes are that copy's (wave-55 records reproduce byte for byte).
//
// Exit: 0 no rule fired; 1 a rule fired (units named with their revertOrder); 2 usage, wrong order, a record of a run
//       against itself (SELF), not a --movers 0 record, an unknown --lanes prefix, a may-move class with no owner, a
//       malformed plan or record — and ANY other error that stops the read (runMain's catch-all: one "REFUSED — could not finish" line, never exit 1, which
//       would read "a rule fired"); 3 nothing fired but a listed section is missing or a prediction row went
//       unmeasured (re-run it).
// Writes nothing: stdout carries the read-out, stderr the refusals (records capture both with `> file 2>&1`).
import { readFileSync } from 'node:fs';
import { UsageError, takeFlag, hasFlag, positionals, planPathFromArgs, loadPlan, runMain, isMain } from './gate-common.mjs';
import { readProbe, resolveOwner, parseOwner, checkSectionsOpt } from './probe-readout-lib.mjs';

export const USAGE = 'usage: probe-readout.mjs <score.json> (--exp <expectations.json> | --wave <NN>) [--base <run-id>] [--stage1] ' +
  '[--sections a,b] [--lanes L1,L2] [--may-move-owner <lane>:<unit>]';
const VALUE_FLAGS = ['--exp', '--wave', '--base', '--sections', '--lanes', '--may-move-owner'];
const BARE_FLAGS = ['--stage1'];

// Parse argv into the engine's inputs, read the two files, return { out, err, exitCode }. Throws UsageError (exit 2).
export function run(argv) {
  // An unknown flag would otherwise be dropped silently by positionals() and change nothing — refuse it.
  const unknown = argv.filter((a, i) => a.startsWith('--') && !VALUE_FLAGS.includes(a) && !BARE_FLAGS.includes(a) && !VALUE_FLAGS.includes(argv[i - 1]));
  if (unknown.length) throw new UsageError(`unknown option ${unknown.join(', ')}`);
  // A repeated flag: takeFlag reads the first and positionals() skips both, so the second would vanish and the read
  // would narrow silently (the source spliced the first and refused the leftover as a second positional) — refuse it.
  const repeated = [...VALUE_FLAGS, ...BARE_FLAGS].filter((f) => argv.filter((a) => a === f).length > 1);
  if (repeated.length) throw new UsageError(`${repeated.join(', ')} given more than once: only the first would be read`);
  for (const f of VALUE_FLAGS) takeFlag(argv, f);                // a flag without its value is a usage error (exit 2)
  const pos = positionals(argv, VALUE_FLAGS);
  if (pos.length !== 1) throw new UsageError(`exactly one <score.json> is required (got ${pos.length})`);
  const sections = takeFlag(argv, '--sections') ?? null;
  checkSectionsOpt(sections);                                     // before any file is read, as the source did
  const expFile = planPathFromArgs(argv);                         // --exp or --wave; no default plan
  const exp = loadPlan(expFile);
  let score;
  try { score = JSON.parse(readFileSync(pos[0], 'utf8')); } catch (e) { throw new UsageError(`cannot read score record ${pos[0]}: ${e.message}`); }
  const flagOwner = takeFlag(argv, '--may-move-owner');
  const owner = resolveOwner(exp, flagOwner === undefined ? null : parseOwner(flagOwner));
  // --base wins; else the plan's "base" (wave 55 has one); else readProbe refuses — never a literal run id.
  const base = takeFlag(argv, '--base') ?? (typeof exp.base === 'string' ? exp.base : undefined);
  return readProbe(score, exp, { base, stage1: hasFlag(argv, '--stage1'), sections, lanes: takeFlag(argv, '--lanes') ?? null, owner });
}

// The CLI: print, return the exit code. stdout first, then stderr, as the source wrote them (only one is ever non-empty
// except the NOTE line, which goes to stdout like the rest of the read-out).
export function main(argv) {
  const r = run(argv);
  for (const line of r.out) console.log(line);
  for (const line of r.err) console.error(line);
  return r.exitCode;
}

if (isMain(import.meta.url)) process.exitCode = runMain(main, process.argv.slice(2), USAGE);
