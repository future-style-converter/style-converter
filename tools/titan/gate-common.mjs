// tools/titan/gate-common.mjs — the helpers every shared gate tool starts from.
//
// Why this file exists: until wave 56 each wave copied its gate tools
// (control-check, adjudicate, probe-readout, …) into
// tools/titan/results/wave<NN>-gate|plan/ and edited two things by hand: the
// path of that wave's plan (expectations.json) and how deep the script sat
// below the repo root. Those two edits were the whole reason for the forks
// (wave54-gate/control-check.mjs differs from wave 53's by ONE line, the
// plan path). The shared tools take both as parameters instead, and resolve
// them here so that no tool re-derives a path from its own location.
//
// Three rules it encodes:
//   1. A run is named by id OR by path. An id is looked up in --runs-root,
//      then this tree's tools/titan/runs/, then $TITAN_RUNS_ROOT — so a
//      worktree with no run dirs of its own can read another tree's runs
//      without a symlink. The environment is a FALLBACK, never an override:
//      score-gate.mjs (the scorer of record) does not read it, and two tools
//      scoring different dirs under one run id would disagree silently.
//   2. A plan is named explicitly (--exp <file> or --wave <NN>). There is no
//      "newest plan" default: an implicit plan is what forced a fork per wave.
//   3. A flag given without its value is a usage error, never silently eaten
//      (wave53-gate/control-check.mjs:43 ate it; the wave-55 skeptic round S5
//      made it exit 2 — that behaviour is the shared one).
//
// score-gate.mjs is the scorer of record and is deliberately NOT edited: its
// resolveRunDir keeps its two candidates, and this module's resolveRun is a
// superset that shared tools call before handing a run DIR to loadRun().
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';

// Absolute anchors, derived once from this file's own location (it sits at
// tools/titan/, so the repo root is two levels up).
export const TITAN_DIR = path.dirname(fileURLToPath(import.meta.url));
export const REPO_ROOT = path.resolve(TITAN_DIR, '..', '..');

// A usage error carries exit code 2. CLIs catch it at the top of main(),
// print the message to stderr and return 2; libraries never call process.exit.
export class UsageError extends Error {
  constructor(message) {
    super(message);
    this.name = 'UsageError';
    this.exitCode = 2;
  }
}

// A run dir is a directory that has sections/ (the same test score-gate's
// resolveRunDir applies).
function isRunDir(dir) {
  return !!dir && fs.existsSync(path.join(dir, 'sections'));
}

// The runs roots an id is looked up under, in order: the explicit one, this
// tree's own, then the environment's (rule 1). `ownRoot` is injectable so a
// test can stand in for tools/titan/runs/.
export function runsRoots({ runsRoot, env = process.env, ownRoot = path.join(TITAN_DIR, 'runs') } = {}) {
  return [runsRoot, ownRoot, env.TITAN_RUNS_ROOT].filter(Boolean);
}

// Resolve a run id or path to an absolute run dir, or null when nothing
// matches. Order: the value as a path; then the id under each runs root.
// `env` is injectable so a test never depends on the caller's environment.
export function resolveRun(idOrPath, opts = {}) {
  // An empty value can match a root itself (path.join(root, '') === root);
  // refuse it rather than return a directory the caller did not name.
  if (typeof idOrPath !== 'string' || idOrPath === '') return null;
  const candidates = [idOrPath, ...runsRoots(opts).map(r => path.join(r, idOrPath))];
  for (const c of candidates) if (isRunDir(c)) return path.resolve(c);
  return null;
}

// resolveRun that refuses instead of returning null — the message names every
// place that was searched, so "which tree was it reading?" is never a guess.
export function requireRun(idOrPath, opts = {}) {
  const dir = resolveRun(idOrPath, opts);
  if (dir) return dir;
  throw new UsageError(`no run dir with sections/ for "${idOrPath}" (tried it as a path, then under: ${runsRoots(opts).join(', ')})`);
}

// Read a value flag out of an argv array WITHOUT mutating it. Returns
// undefined when the flag is absent; throws when it is present but its value
// is missing or is another flag (rule 3 above).
export function takeFlag(argv, name) {
  const i = argv.indexOf(name);
  if (i < 0) return undefined;
  const v = argv[i + 1];
  if (v === undefined || v.startsWith('--')) throw new UsageError(`${name} given without a value`);
  return v;
}

// A bare flag (no value): present or not.
export function hasFlag(argv, name) {
  return argv.includes(name);
}

// The positional arguments: everything that is neither a flag nor the value
// of a value flag. The caller lists its value flags, because argv alone
// cannot tell "--json out.json" from "--no-plan run-id".
export function positionals(argv, valueFlags = []) {
  const out = [];
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (valueFlags.includes(a)) { i++; continue; }   // skip the flag and its value
    if (a.startsWith('--')) continue;                 // a bare flag
    out.push(a);
  }
  return out;
}

// The --runs-root value, if any (undefined otherwise) — pass it to resolveRun.
export function runsRootFromArgs(argv) {
  return takeFlag(argv, '--runs-root');
}

// A wave number as the per-wave folders spell it: two or more digits, no
// prefix. Checked by character class, not by a pattern built from input.
function isWaveNumber(s) {
  return typeof s === 'string' && s.length >= 2 && s.length <= 4 && [...s].every(ch => ch >= '0' && ch <= '9');
}

// Resolve the plan (expectations.json) a tool reads. Exactly one of exp /
// wave must be given; both or neither is a usage error (rule 2 above).
// `repoRoot` is injectable for tests. The file must exist.
export function planPath({ exp, wave, repoRoot = REPO_ROOT } = {}) {
  if (exp && wave) throw new UsageError('give --exp <expectations.json> OR --wave <NN>, not both');
  if (!exp && !wave) throw new UsageError('no plan named: give --exp <expectations.json> or --wave <NN> (there is no default plan)');
  let file;
  if (exp) {
    file = path.resolve(exp);
  } else {
    if (!isWaveNumber(String(wave))) throw new UsageError(`--wave wants a wave number such as 55, got "${wave}"`);
    file = path.join(repoRoot, 'tools', 'titan', 'results', `wave${wave}-plan`, 'expectations.json');
  }
  if (!fs.existsSync(file)) throw new UsageError(`plan not found: ${file}`);
  return file;
}

// planPath over an argv array: reads --exp and --wave.
export function planPathFromArgs(argv, opts = {}) {
  return planPath({ exp: takeFlag(argv, '--exp'), wave: takeFlag(argv, '--wave'), ...opts });
}

// Run a CLI main() so that every failure becomes "one line on stderr, exit 2"
// in one place. `usage` is the tool's one-line usage string.
//
// Exit 1 is reserved for a tool's own verdict ("a rule fired", "a leak").
// An error nobody planned for (a TypeError on a wrong-shaped plan, an
// unreadable file) used to propagate, and node then exits 1 with a stack:
// the same code as a real verdict, for a run that judged nothing. So any
// error is exit 2; TITAN_DEBUG=1 adds the stack for whoever debugs it.
export function runMain(main, argv, usage) {
  try {
    return main(argv);
  } catch (e) {
    if (e instanceof UsageError) {
      console.error(usage ? `${usage}\n  REFUSED — ${e.message}` : `REFUSED — ${e.message}`);
      return 2;
    }
    console.error(unfinishedLine(e));
    if (process.env.TITAN_DEBUG) console.error((e && e.stack) || e);
    return 2;
  }
}

// The one line an unplanned error is reported with: its class and the first
// line of its message, so the reader can tell a bug from a refusal.
export function unfinishedLine(e) {
  const name = (e && e.name) || 'Error';
  const first = String((e && e.message) || e).split('\n')[0];
  return `REFUSED — could not finish: ${name}: ${first} (exit 2; TITAN_DEBUG=1 prints the stack)`;
}

// True when the module at `metaUrl` is the script node was launched with.
// Both sides are REAL paths: os.tmpdir() and /tmp are symlinks on macOS
// (/var -> /private/var), so the plain `argv[1] === fileURLToPath(url)` test
// is false for a tool run from a temp copy — main() never runs and the tool
// exits 0 having printed nothing, which a gate reader takes for "holds".
export function isMain(metaUrl, argv1 = process.argv[1]) {
  if (!argv1) return false;
  try {
    return fs.realpathSync(argv1) === fs.realpathSync(fileURLToPath(metaUrl));
  } catch {
    return false;                                     // argv[1] is not a file (node -e, a REPL)
  }
}

// The three platforms a cell is scored on, and the directory under a
// section that holds each platform's COMPOSED captures (one PNG per test;
// component PNGs end in __<n>.png and are not columns). score-gate.mjs keeps
// its own private copy of this table and is not edited; a test pins the two
// against each other.
export const PLATFORMS = ['web', 'ios', 'android'];
export const CAPTURE_DIRS = { web: 'screenshots', ios: 'ios-screenshots', android: 'android-screenshots' };

// True for a composed capture file name (see CAPTURE_DIRS). A character
// walk, not a regex on external text: names come from a run dir listing.
export function isComposedCapture(fileName) {
  if (!fileName.endsWith('.png')) return false;
  const stem = fileName.slice(0, -4);
  const cut = stem.lastIndexOf('__');
  if (cut < 0) return true;
  const tail = stem.slice(cut + 2);
  return !(tail.length > 0 && [...tail].every(ch => ch >= '0' && ch <= '9'));
}

// The tree root a tool reads NON-run inputs from: the frozen browser refs
// (tools/wpt/refs/, gitignored) and the cwd for commands a plan embeds.
// Explicit value first; else this tree when it has the refs; else
// $TITAN_TREE_ROOT (a fallback, same rule as runs); else this tree.
export function resolveTreeRoot({ treeRoot, env = process.env, ownRoot = REPO_ROOT } = {}) {
  if (treeRoot) return path.resolve(treeRoot);
  if (fs.existsSync(path.join(ownRoot, 'tools', 'wpt', 'refs'))) return ownRoot;
  if (env.TITAN_TREE_ROOT) return path.resolve(env.TITAN_TREE_ROOT);
  return ownRoot;
}

// The --tree-root value, if any — pass it to resolveTreeRoot.
export function treeRootFromArgs(argv) {
  return takeFlag(argv, '--tree-root');
}

// Parse a plan file. A plan that is not JSON is a usage error (exit 2), not
// a stack trace: the operator named the wrong file.
export function loadPlan(file) {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch (e) {
    throw new UsageError(`cannot read plan ${file}: ${e.message}`);
  }
}

// The reverts a probe decided (expectations.probeDecisions.reverted), or [].
// Three readers subtract these from the plan's carriers and predictions.
export function revertedDecisions(exp) {
  return (exp && exp.probeDecisions && exp.probeDecisions.reverted) || [];
}

// sha256 of a file, hex — provenance lines and "too large to vendor" goldens.
export function sha256File(file) {
  return crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');
}

// The sharp module, resolved from the repo root's node_modules (tools/ is a
// workspace; a tool copied to a temp dir still finds it). concurrency(1)
// matches the per-wave readers: decoded-pixel compares stay deterministic
// and do not starve a host that may be running a gate.
export function requireSharp() {
  const sharp = createRequire(path.join(REPO_ROOT, 'package.json'))('sharp');
  sharp.concurrency(1);
  return sharp;
}

// The Python interpreter shared tools and their test drivers spawn:
// $TITAN_PYTHON, else Homebrew's 3.12 when present (the interpreter the
// wave-55 plan pins its probes to), else python3 on PATH. Always run it with
// -B so no __pycache__ lands in the tree.
export function pythonPath({ env = process.env } = {}) {
  if (env.TITAN_PYTHON) return env.TITAN_PYTHON;
  const brew = '/opt/homebrew/bin/python3.12';
  return fs.existsSync(brew) ? brew : 'python3';
}

// The pathspecs that count as "code a device run builds from", one per line
// of tools/titan/code-paths.txt (# comments and blank lines ignored). ONE
// file, so that the build hasher, the A/B runner and the plan's pre-run
// check cannot drift apart; no tool embeds the list.
export function readCodePaths(file = path.join(TITAN_DIR, 'code-paths.txt')) {
  if (!fs.existsSync(file)) throw new UsageError(`code-paths file not found: ${file}`);
  return fs.readFileSync(file, 'utf8').split('\n').map(l => l.trim()).filter(l => l && !l.startsWith('#'));
}
