#!/usr/bin/env node
// tools/titan/control-check.mjs — the byte-identity control between two gate runs (CLI; the engine is
// control-check-lib.mjs, which says what the control reads and why).
//
// Usage:
//   node tools/titan/control-check.mjs <preRun> <postRun> (--exp <expectations.json> | --wave <NN> | --no-plan)
//        [--lane <id>] [--sections a,b] [--json out.json] [--runs-root <dir>]
//
//   <preRun>/<postRun>  a run id or a run-dir path (resolveRun: the path, then --runs-root, then this tree's
//                       tools/titan/runs/, then $TITAN_RUNS_ROOT). The record echoes them as typed.
//   --exp <file>        the plan whose carriers / may-move / ring-fence / withdrawn carriers are allowed.
//   --wave <NN>         shorthand for --exp tools/titan/results/wave<NN>-plan/expectations.json.
//   --no-plan           read no plan: every change is a leak (the opening gate's and a re-baseline's reading).
//                       Exactly one of the three is required — there is no default plan, because the default
//                       baked into each per-wave copy is what forced a fork per wave.
//   --lane <id>         that lane's carriers and mayMove instead of the plan's union (refused with --no-plan).
//   --sections a,b      restrict the scope; every listed section must exist in both runs.
//   --json out.json     write the full result object (the only file this tool writes).
//
// Exit codes: 0 the control holds; 1 a capture or wire document changed outside the plan; 2 usage, a missing
// run or plan, the same run (or a section directory) on both sides, an unknown lane, a scope that compares
// nothing, a carrier present on one side only, or anything
// that stopped the control part-way (one stderr line naming the input; a closed stdout included).
//
// Provenance: tools/titan/results/wave56-gate/control-check.mjs (untracked in the campaign tree on 2026-12-18,
// git hash-object e9b4512265486ff0e3f45e4e70ea8adcdc288dc8, vendored as
// fixtures/control-check/wave56/control-check.mjs.txt) and its parent, the tracked
// tools/titan/results/wave55-gate/control-check.mjs (blob dc18c393e2c251b2b3011199c6ccd889004d9caa).
// Changed from them on purpose: the plan is a flag (--exp / --wave / --no-plan, exactly one); runs resolve
// through gate-common's resolveRun (so a tree without run dirs can read another's via --runs-root or
// $TITAN_RUNS_ROOT); refusals no record pins use runMain's "usage + REFUSED" wording; a failure part-way is
// exit 2 with gate-common's unfinishedLine (the frozen copies: exit 1 and a stack); the exit code is set with
// process.exitCode instead of process.exit(), so a large report piped to a reader is never truncated.
import { createHash } from 'node:crypto';
import fs from 'node:fs';
import {
  UsageError, hasFlag, isMain, loadPlan, planPath, positionals, requireRun, requireSharp, runMain, takeFlag,
  unfinishedLine,
} from './gate-common.mjs';
import { USAGE, controlCheck } from './control-check-lib.mjs';

// The value flags (positionals() must skip their values) and the bare ones this tool knows.
const VALUE_FLAGS = ['--exp', '--wave', '--lane', '--sections', '--json', '--runs-root'];
const BARE_FLAGS = ['--no-plan'];

// Parse argv into the engine's cfg, or throw UsageError. Pure apart from reading the plan file.
export function parseArgs(argv) {
  // Every value flag is read first, so "a flag without its value" refuses before anything else (wave-55 S5).
  const v = Object.fromEntries(VALUE_FLAGS.map((f) => [f, takeFlag(argv, f)]));
  const unknown = argv.filter((a) => a.startsWith('--') && !VALUE_FLAGS.includes(a) && !BARE_FLAGS.includes(a));
  if (unknown.length) throw new UsageError(`unknown flag(s): ${unknown.join(', ')}`);
  // A flag given twice refuses: takeFlag reads the first occurrence only, so a second --exp would be silently
  // dropped (the verdict then follows the argument order) and a second --sections never read (skeptic round S5).
  const twice = [...VALUE_FLAGS, ...BARE_FLAGS].filter((f) => argv.filter((a) => a === f).length > 1);
  if (twice.length) throw new UsageError(`flag(s) given more than once: ${twice.join(', ')}`);
  // An empty value is a missing value: `--json ""` wrote no file and exited 0 (skeptic round S6).
  const blank = VALUE_FLAGS.filter((f) => v[f] === '');
  if (blank.length) throw new UsageError(`flag(s) given an empty value: ${blank.join(', ')}`);
  const noPlan = hasFlag(argv, '--no-plan');
  const planFlags = [v['--exp'] && '--exp', v['--wave'] && '--wave', noPlan && '--no-plan'].filter(Boolean);
  if (planFlags.length !== 1) {
    throw new UsageError(planFlags.length
      ? `give exactly one of --exp, --wave, --no-plan (got ${planFlags.join(' and ')})`
      : 'no plan named: give --exp <expectations.json>, --wave <NN> or --no-plan (there is no default plan)');
  }
  const pos = positionals(argv, VALUE_FLAGS);
  if (pos.length !== 2) throw new UsageError(`want two runs (<preRun> <postRun>), got ${pos.length}`);
  const [preId, postId] = pos;
  const runsRoot = v['--runs-root'];
  const pre = requireRun(preId, { runsRoot }), post = requireRun(postId, { runsRoot });
  const planFile = noPlan ? null : planPath({ exp: v['--exp'], wave: v['--wave'] });
  const exp = noPlan ? null : loadPlan(planFile);
  // A plan file holding null, [], a string or a number is not a plan: it read as an empty plan and could print
  // CONTROL HOLDS with nothing allowed checked against it (skeptic round S6).
  if (!noPlan && (exp === null || typeof exp !== 'object' || Array.isArray(exp))) {
    throw new UsageError(`plan ${v['--exp'] ?? `for wave ${v['--wave']}`} is not a JSON object (got ${Array.isArray(exp) ? 'an array' : exp === null ? 'null' : typeof exp})`);
  }
  return { preId, postId, pre, post, exp, planFile, noPlan, laneId: v['--lane'], sections: v['--sections'], jsonOut: v['--json'] };
}

// The engine's io, backed by the file system and sharp. sharp is loaded on the first decode only, so a
// control whose captures are all byte-identical never needs it.
export function fsIo() {
  let sharp = null;
  return {
    listDir: (p) => (fs.existsSync(p) ? fs.readdirSync(p) : null),
    exists: (p) => fs.existsSync(p),
    sha1: (p) => createHash('sha1').update(fs.readFileSync(p)).digest('hex'),
    readText: (p) => fs.readFileSync(p, 'utf8'),
    // Device + inode, not the path text: a symlink alias, a trailing slash or another letter case on a
    // case-insensitive volume is one directory (readout's sameDir, the geometry gate's os.path.samefile).
    samePath: (a, b) => { const x = fs.statSync(a), y = fs.statSync(b); return x.dev === y.dev && x.ino === y.ino; },
    decode: (p) => {
      sharp = sharp || requireSharp();                 // concurrency(1): it runs beside gates
      return sharp(p).ensureAlpha().raw().toBuffer({ resolveWithObject: true });
    },
  };
}

// Run the control: print the engine's lines AS THEY HAPPEN, write --json where the engine marks it, return the
// code. Lines stream (onEvent) so a failure part-way leaves the rows already read on stdout, as the frozen copies
// did. A failure after parsing is not caught here: it rejects, and the one catch-all below reports it.
export async function main(argv, io = fsIo()) {
  let cfg;
  const code = runMain((a) => { cfg = parseArgs(a); return 0; }, argv, USAGE);
  if (code) return code;
  cfg.onEvent = (e) => {
    if (e.json) { if (cfg.jsonOut) fs.writeFileSync(cfg.jsonOut, JSON.stringify(e.json, null, 1)); return; }
    (e.fd === 2 ? process.stderr : process.stdout).write(e.text + '\n');
  };
  return (await controlCheck(cfg, io)).code;
}

// The ONE catch-all for everything that runs after runMain returns (exit-code rule: exit 1 means "a leak", so
// anything that stops the control from judging is exit 2 with one line, the shared unfinishedLine). It takes
// both a rejection of main(), which node raises as an uncaught exception (a capture that does not decode, an IR
// document that does not parse, an unwritable --json, a plan whose keys have the wrong shape — the engine names
// the file or the plan in the message), and an error no promise carries, such as EPIPE when the reader closes stdout early (every later write raises its own
// EPIPE: the line is printed once, and main()'s own code, if it still finishes, does not overwrite the 2). The
// exit code is set, not forced with process.exit(), so the rows already written to stdout drain.
let failed = false;
export function fail(e) {
  if (failed) return;
  failed = true;
  process.stderr.write(unfinishedLine(e) + '\n');
  if (process.env.TITAN_DEBUG) process.stderr.write(`${(e && e.stack) || e}\n`);
  process.exitCode = 2;
}

if (isMain(import.meta.url)) {
  process.on('uncaughtException', fail);
  // No rejection handler here on purpose: under node's default --unhandled-rejections=throw a rejected main()
  // reaches the uncaughtException handler above, so there is ONE catch-all, not two.
  main(process.argv.slice(2)).then((c) => { if (!failed) process.exitCode = c; });
}
