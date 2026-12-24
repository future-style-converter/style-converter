#!/usr/bin/env node
// tools/titan/readout.mjs — the gate read-out: run the gate readers in order, keep their records, print one verdict.
//
// What it is for: after a gate run, the wave reads it with a fixed sequence of
// shared readers and writes each reader's record into the gate folder.
//   open   the opening gate: section status, the score at the plan's mover
//          band (+ watchlist) and at --movers 0, the control, the watchlist
//          check. Exit = the worst step exit.
//   final  the closing gate: section status, the score of record (--movers 0)
//          and the read-out score (band), the geometry gate (R6 = its exit),
//          adjudicate, probe-readout, the union control, the probe→final
//          differential, review sheets, the red-square census, every
//          prediction row. Exit 0 only when R6, adjudicate and the union
//          control hold; 1 when one of them fails; 2 when one REFUSED.
//   probe  a stage-1 / stage-2 device probe: the plan's own readOut commands
//          (stage1Probe / probeRun) — ab-diff, the score at --movers 0,
//          probe-readout (rules 1-3), control-check (rule 5), the geometry
//          gate (rule 4) — over the stage's run and sections. Exit 0 only when
//          the three rule readers hold; 1 when one fails; 2 when any step
//          could not judge.
//   A plan with NO geometry key (plan-build writes geometryGate.notApplicable)
//   is read as such by final and probe only when their own count of the
//   plan's keys is 0 too: the geometry gate is then not run, its place says
//   "NOT APPLICABLE", adjudicate gets no --geometry, and the verdict line says
//   "R6 not applicable". The flag with keys, or 0 keys without the flag, is an
//   inconsistent plan: refused (exit 2) before anything runs.
//
// Why: waves 54–56 forked this script per wave (final54-analysis.sh,
// final55-analysis.gen.py, open56-readout.sh) because run ids, the plan and
// the reader paths were baked in. Here every command is rendered from a tools
// table (readout-lib.mjs DEFAULT_TOOLS — the shared tools — or the data
// file's "tools" key) and every per-wave value comes from the data file, the
// plan (--exp / --wave) and the flags. Provenance: see readout-lib.mjs.
//
// Usage:
//   node tools/titan/readout.mjs final --data <readout.json> (--exp <expectations.json> | --wave <NN>)
//        [--score <movers0.json>] [--geo <geometry.json>] [--out <dir>] [--runs-root <dir>] [--tree-root <dir>] [--print]
//   node tools/titan/readout.mjs open  --data <readout.json> (--exp <expectations.json> | --wave <NN> | --no-plan)
//        [--out <dir>] [--runs-root <dir>] [--tree-root <dir>] [--print]
//   node tools/titan/readout.mjs probe --data <readout.json> (--exp <expectations.json> | --wave <NN>) --stage <1|2>
//        [--run <id>] [--sections <a,b>] [--out <dir>] [--runs-root <dir>] [--tree-root <dir>] [--print]
//
//   --stage           1 reads the plan's stage1Probe, 2 its probeRun: their
//                     runId and sections, unless --run / --sections override
//                     them (a re-probe has its own run id). Records go to
//                     <gateDir>/stage<N>/<run>, as the plan's readOut says.
//   --score / --geo   an existing record: the scoring / geometry step is then
//                     skipped (the frozen SCORE= / GEO= overrides). It must be
//                     a record of final.pre → final.cur (its prev / cur, or
//                     base / run, equal the runs' canonical ids — the basename
//                     of the resolved run dir), else exit 2.
//   --out             where EVERY record goes: with it, the score and geometry
//                     records are written under it too, not under gateDir.
//   --print           print the step list (rendered commands) and exit 0.
// Paths are read relative to the cwd and printed as typed; tools are spawned
// from this tree with cwd = the caller's cwd, so records that embed a relative
// path (score-gate's "json →" line) come out as typed.
import { runMain, isMain, unfinishedLine, UsageError } from './gate-common.mjs';
import { formatPrint } from './readout-lib.mjs';
import { prepare, checkData } from './readout-prepare.mjs';
import { runFinal, runOpen, runProbe } from './readout-run.mjs';

// The work lives in three files (split round 4, to keep each short):
// readout-prepare.mjs (every refusal, before anything runs), readout-run.mjs
// (the runners), readout-paths.mjs (the write-safety checks). Re-exported so
// a caller imports the CLI module only.
export { prepare, checkData };

export const USAGE = 'usage: readout.mjs <open|final|probe> --data <readout.json> (--exp <expectations.json> | --wave <NN> | --no-plan [open]) [--score <json>] [--geo <json>] [final] [--stage <1|2>] [--run <id>] [--sections <a,b>] [probe] [--out <dir>] [--runs-root <dir>] [--tree-root <dir>] [--print]';

// Flags per kind. A flag of the OTHER kind is refused by name (it would be
// silently ignored otherwise); an unknown flag, a repeat or an empty value too.
const VALUE_FLAGS = {
  final: ['--data', '--exp', '--wave', '--score', '--geo', '--out', '--runs-root', '--tree-root'],
  open: ['--data', '--exp', '--wave', '--out', '--runs-root', '--tree-root'],
  probe: ['--data', '--exp', '--wave', '--stage', '--run', '--sections', '--out', '--runs-root', '--tree-root'],
};
const BARE_FLAGS = { final: ['--print'], open: ['--print', '--no-plan'], probe: ['--print'] };
const KINDS = Object.keys(VALUE_FLAGS);
const ALL_VALUE = [...new Set(Object.values(VALUE_FLAGS).flat())];
const ALL_FLAGS = [...new Set([...ALL_VALUE, ...Object.values(BARE_FLAGS).flat()])];

export function parseArgs(argv) {
  // The kind is the first argument that is neither a flag nor a flag's value.
  const first = [];
  for (let i = 0; i < argv.length; i++) {
    if (ALL_VALUE.includes(argv[i])) { i++; continue; }
    if (!argv[i].startsWith('--')) first.push(argv[i]);
  }
  const kind = first[0];
  if (!KINDS.includes(kind)) throw new UsageError(kind ? `unknown read-out kind "${kind}" (open | final | probe)` : 'no read-out kind given (open | final | probe)');
  if (first.slice(1).some(a => KINDS.includes(a))) throw new UsageError('give one read-out kind');
  const flags = {};
  const pos = [];
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (!a.startsWith('--')) { pos.push(a); continue; }
    if (a in flags) throw new UsageError(`${a} given more than once`);
    if (VALUE_FLAGS[kind].includes(a)) {
      const v = argv[i + 1];
      if (v === undefined || v.startsWith('--')) throw new UsageError(`${a} given without a value`);
      if (v === '') throw new UsageError(`${a} given an empty value`);
      flags[a] = v; i++;
    } else if (BARE_FLAGS[kind].includes(a)) {
      flags[a] = true;
    } else if (ALL_FLAGS.includes(a)) {
      throw new UsageError(`${a} is not a flag of "readout ${kind}"`);
    } else {
      throw new UsageError(`unknown flag ${a}`);
    }
  }
  if (pos.length !== 1) throw new UsageError(`unexpected argument(s): ${pos.slice(1).join(' ')}`);
  if (!flags['--data']) throw new UsageError('--data <readout.json> is required (the per-wave read-out data)');
  const planFlags = ['--exp', '--wave', '--no-plan'].filter(f => flags[f]);
  if (planFlags.length > 1) throw new UsageError(`give one of --exp / --wave${kind === 'open' ? ' / --no-plan' : ''}, not ${planFlags.join(' and ')}`);
  if (!planFlags.length) throw new UsageError(`no plan named: give --exp <expectations.json> or --wave <NN>${kind === 'open' ? ' or --no-plan' : ''} (there is no default plan)`);
  // The probe read-out reads one stage of the plan: --stage says which.
  if (kind === 'probe' && flags['--stage'] !== '1' && flags['--stage'] !== '2') {
    throw new UsageError(flags['--stage'] ? `--stage ${flags['--stage']}: give 1 (stage1Probe) or 2 (probeRun)` : '--stage <1|2> is required (1 = the plan\'s stage1Probe, 2 = its probeRun)');
  }
  return { kind, flags };
}

export function main(argv, io = {}) {
  const say = io.say || ((l) => process.stdout.write(`${l}\n`));
  const err = io.err || ((l) => process.stderr.write(`${l}\n`));
  const { kind, flags } = parseArgs(argv);
  const ctx = prepare(kind, flags, io);
  ctx.stepsVals = ctx.vals;
  if (ctx.print) { process.stdout.write(formatPrint(ctx.steps)); return 0; }
  return { final: runFinal, open: runOpen, probe: runProbe }[kind](ctx, say, err);
}

if (isMain(import.meta.url)) {
  // A reader that closes stdout early (| head) is one line and exit 2, never a stack.
  process.stdout.on('error', (e) => { process.stderr.write(`${unfinishedLine(e)}\n`); process.exit(2); });
  process.exitCode = runMain(main, process.argv.slice(2), USAGE);
}
