#!/usr/bin/env node
// tools/titan/lanekit.mjs — the shared readers a wave lane's census scripts are written on.
//
// Why this file exists: every lane of a wave plan ships a read-only "census" that walks the per-test IR of
// a gate run (the exact wire the runtimes rendered), finds the components a proposed runtime change can
// reach, and prints the scored cells of each reached document. Each census re-implemented the same
// boilerplate — the run-dir lookup from its own file location (ROOT = four levels up), the IR walk, the
// stem <-> scorer-key mapping, the wire readers (first / last declaration, keyword, dp, px, percent), the
// slot.parent tree, and a cell lookup (one even hand-ported the scorer to Python). Measured over the
// wave-55 lanes that is about a third of each census's code, copied per lane and per wave. This module
// holds ONE copy, with every path passed in, so a census keeps only its lane logic.
//
// Provenance (CONTRACT.md §3 lanekit): the readers are lifted from
//   tools/titan/results/wave55-plan/cbb-android.census.mjs            blob 430c8f9021754a90043f0c9af3d0ec393cdebcb3
//   tools/titan/results/wave55-plan/positioned-parent-slot.census.mjs blob 6a68dd90667f5426b298a89f4a24fabbb2569f25
// (the Python half, tools/titan/lanekit/, ports counter-suffix-rows.census.py blob 45d5f3ff…). The three
// censuses are re-written on this module under tools/titan/fixtures/lanekit/ported/ and reproduce their
// committed records byte for byte; that is the proof this module reads what they read.
//
// Cells come from score-gate.mjs loadRun (the scorer of record: scored = numeric ssim && !scoreExcluded,
// pass = wptPass === true), never from a re-derivation.
//
// CLI (thin; the library is the point):
//   node tools/titan/lanekit.mjs docs  <run> [--runs-root <dir>] [--json <file>]
//   node tools/titan/lanekit.mjs cells <run> [--runs-root <dir>] [--json <file>]
// Exit 0 printed; 2 usage error / refusal / anything that stopped it (one line on stderr).
import fs from 'node:fs';
import path from 'node:path';
import { loadRun } from './score-gate.mjs';
import {
  UsageError, requireRun, runMain, isMain, takeFlag, positionals, PLATFORMS, unfinishedLine, runsRoots,
} from './gate-common.mjs';

// The helpers a ported census needs besides the readers, re-exported so a census imports ONE module.
export { UsageError, requireRun, runMain, isMain, takeFlag, positionals, PLATFORMS };
export { REPO_ROOT, TITAN_DIR } from './gate-common.mjs';

// ── wire readers (pure) ─────────────────────────────────────────────────────────────────────────────────
// A component's declarations, in wire order (the extractors fold them in this order: last one wins).
export const propsOf = (c) => (c && Array.isArray(c.properties) ? c.properties : []);
// The first / last declaration OBJECT of a type in a declarations array (undefined when absent).
export const first = (props, type) => props.find((p) => p.type === type);
export function last(props, type) {
  for (let i = props.length - 1; i >= 0; i--) if (props[i].type === type) return props[i];
  return undefined;
}
export const has = (props, type) => props.some((p) => p.type === type);
// The DATA of a component's last declaration of a type — the value the runtime applies.
export const prop = (c, type) => last(propsOf(c), type)?.data;
// ValueExtractors.extractKeyword: a primitive as a string, or an object's {keyword} / {value}.
export const kw = (d) => (d == null ? null : typeof d === 'object' ? (d.keyword ?? d.value ?? null) : String(d));
// ValueExtractors.extractDp: a number, a numeric string, {px}, {original:{px}}, {original:{original:{px}}},
// or an EM / REM original at the 16-px root font size. Anything else is runtime-dependent: null.
export function dp(d) {
  if (d == null) return null;
  if (typeof d === 'number') return d;
  if (typeof d === 'string') return Number.isFinite(Number(d)) && d.trim() !== '' ? Number(d) : null;
  if (typeof d !== 'object') return null;
  if (typeof d.px === 'number') return d.px;
  const o = d.original;
  if (!o || typeof o !== 'object') return null;
  if (typeof o.px === 'number') return o.px;
  if (o.original && typeof o.original.px === 'number') return o.original.px;
  if (typeof o.v === 'number' && ['EM', 'REM'].includes(String(o.u).toUpperCase())) return o.v * 16;
  return null;
}
// DynamicValueResolver.pxOf: the FIRST declaration of each type, in the order given, whose data is {px:number}.
export function pxOf(props, ...types) {
  for (const t of types) {
    const d = first(props, t)?.data;
    if (d && typeof d === 'object' && typeof d.px === 'number') return d.px;
  }
  return null;
}
// The typed percentage wire {"type":"percentage","value":N}, first declaration of each type in order.
export function pctOf(props, ...types) {
  for (const t of types) {
    const d = first(props, t)?.data;
    if (d && typeof d === 'object' && d.type === 'percentage' && typeof d.value === 'number') return d.value;
  }
  return null;
}

// ── the document tree (pure) ────────────────────────────────────────────────────────────────────────────
// A document's components as an array (the wire carries an array; an object keyed by id is accepted too; an
// object document with no components has none). Any other shape — a document that is not an object, components
// that are a string / number / boolean, or an entry that is not a component object — is NOT a document a census
// can judge: throw, so the caller's one catch-all (runMain) refuses it (exit 2, one line) instead of walking the
// characters of a string as "components".
const isObj = (x) => x !== null && typeof x === 'object' && !Array.isArray(x);
export function docComponents(doc) {
  if (!isObj(doc)) throw new TypeError(`a per-test IR document must be a JSON object, got ${Array.isArray(doc) ? 'array' : typeof doc}`);
  const c = doc.components;
  const list = Array.isArray(c) ? c : c == null ? [] : isObj(c) ? Object.values(c) : null;
  if (list === null) throw new TypeError(`"components" must be an array or an object keyed by id, got ${typeof c}`);
  if (!list.every(isObj)) throw new TypeError('"components" holds an entry that is not a component object');
  return list;
}
// The slot.parent tree: byId (last component of an id wins), kids per parent id in document order, and the
// roots (no parent, or a parent id that is not in the document) in document order.
export function tree(comps) {
  const byId = new Map(comps.map((c) => [c.id, c]));
  const kids = new Map();
  const roots = [];
  for (const c of comps) {
    const p = c.slot?.parent;
    if (p && byId.has(p)) {
      if (!kids.has(p)) kids.set(p, []);
      kids.get(p).push(c);
    } else roots.push(c);
  }
  return { byId, kids, roots };
}
// The component itself, then each slot.parent up to a root. A cycle ends the walk instead of hanging it.
export function* ancestors(c, byId) {
  const seen = new Set();
  for (let n = c; n && !seen.has(n); n = byId.get(n.slot?.parent)) { seen.add(n); yield n; }
}

// ── names: capture stem <-> scorer key (pure) ───────────────────────────────────────────────────────────
// A per-test IR / capture stem is wpt__<sec>__<test path with / -> __>; the scorer keys a cell by the
// test's path, css/<sec>/<test>.html. The census readers mapped one to the other inline in three spellings.
export const testOfStem = (sec, stem) => stem.slice(`wpt__${sec}__`.length).split('__').join('/');
export const keyOfStem = (sec, stem) => `css/${sec}/${testOfStem(sec, stem)}.html`;
// The stem of a scorer key read under section `sec`: drop a leading css/ and <sec>/, then a trailing
// alphabetic extension. Prefix tests by startsWith and a character walk — no pattern built from `sec`.
export function stemOfKey(sec, key) {
  let rest = key.startsWith('css/') ? key.slice(4) : key;
  if (rest.startsWith(`${sec}/`)) rest = rest.slice(sec.length + 1);
  const dot = rest.lastIndexOf('.');
  const ext = dot >= 0 ? rest.slice(dot + 1) : '';
  if (ext && [...ext].every((ch) => (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z'))) rest = rest.slice(0, dot);
  return `wpt__${sec}__${rest.split('/').join('__')}`;
}
// A cell as the censuses print it: "P 0.9873" / "f 0.41".
export const cellText = (cell) => `${cell.pass ? 'P' : 'f'} ${cell.ssim}`;

// ── run readers (fs; every path passed in) ──────────────────────────────────────────────────────────────
// Every per-test IR document of a run dir, sections and files in sorted order (the order every census
// printed in): { sec, stem, key, file, doc, comps }.
export function* iterDocs(runDir) {
  const sectionsDir = path.join(runDir, 'sections');
  for (const sec of fs.readdirSync(sectionsDir).sort()) {
    const dir = path.join(sectionsDir, sec, 'per-test-ir');
    if (!fs.existsSync(dir)) continue;
    for (const f of fs.readdirSync(dir).filter((x) => x.endsWith('.json')).sort()) {
      const file = path.join(dir, f);
      const stem = f.slice(0, -'.json'.length);
      // A document that is not JSON, or not of a shape a census can judge, is refused with its name (one line).
      let doc, comps;
      try { doc = JSON.parse(fs.readFileSync(file, 'utf8')); comps = docComponents(doc); } catch (e) {
        throw new TypeError(`${path.join(sec, 'per-test-ir', f)}: ${e.message}`);
      }
      yield { sec, stem, key: keyOfStem(sec, stem), file, doc, comps };
    }
  }
}
// The scored cells of a run through the scorer's loader, keyed by capture stem: Map stem -> { web, ios,
// android } (each { ssim, pass } or absent). Built once, so a lookup is O(1) instead of a scan per call.
// When two keys of one section map to one stem, the first in manifest order is kept (what a scan finds).
export function loadCells(runDir) {
  const run = loadRun(runDir);
  const byStem = new Map();
  for (const [sec, s] of Object.entries(run.sections)) {
    for (const [k, v] of s.cells) {
      const cut = k.lastIndexOf('|');
      const stem = stemOfKey(sec, k.slice(0, cut));
      const platform = k.slice(cut + 1);
      if (!byStem.has(stem)) byStem.set(stem, {});
      const row = byStem.get(stem);
      if (!(platform in row)) row[platform] = v;
    }
  }
  return { run, byStem };
}

// ── CLI ─────────────────────────────────────────────────────────────────────────────────────────────────
const USAGE = 'usage: node tools/titan/lanekit.mjs docs|cells <run> [--runs-root <dir>] [--json <file>]';
const VALUE_FLAGS = ['--runs-root', '--json'];

// Every flag is checked before any work: a flag lanekit does not know, one given twice or with an empty
// value is a usage error, never silently dropped. lanekit reads no plan, so --exp / --wave are refused.
function parseArgs(args) {
  const seen = new Set();
  for (let i = 0; i < args.length; i++) {
    const a = args[i];
    if (!a.startsWith('--')) continue;
    if (a === '--exp' || a === '--wave') throw new UsageError(`${a}: lanekit reads no plan`);
    if (!VALUE_FLAGS.includes(a)) throw new UsageError(`unknown flag ${a}`);
    if (seen.has(a)) throw new UsageError(`${a} given twice`);
    seen.add(a);
    if (takeFlag(args, a) === '') throw new UsageError(`${a} given an empty value`);
    i++;
  }
  const pos = positionals(args, VALUE_FLAGS);
  if (pos.length !== 2 || !['docs', 'cells'].includes(pos[0])) throw new UsageError('want a sub-command (docs or cells) and one run');
  return { cmd: pos[0], run: pos[1], runsRoot: takeFlag(args, '--runs-root'), json: takeFlag(args, '--json') };
}

// True when directory `dir` is `runDir` or below it. Identity is device + inode, walked up the PHYSICAL
// parents of dir's real path — so a symlinked spelling, another letter case on a case-insensitive volume,
// or a second mount of the same tree is still recognised (a string prefix test misses all three).
export function isInsideDir(dir, runDir) {
  return insideWhich(dir, [runDir]) !== null;
}
// The first of `dirs` (that exists) which `dir` is or sits below, by the same physical walk; else null.
function insideWhich(dir, dirs) {
  const ids = dirs.filter((d) => fs.existsSync(d)).map((d) => [d, fs.statSync(d)]);
  for (let d = fs.realpathSync(dir); ; d = path.dirname(d)) {
    const s = fs.statSync(d);
    const hit = ids.find(([, r]) => s.dev === r.dev && s.ino === r.ino);
    if (hit) return hit[0];
    if (path.dirname(d) === d) return null;
  }
}
// The first directory on dir's physical parent chain (dir included) that is a run dir — one holding sections/,
// the test gate-common resolveRun and score-gate apply — else null.
function insideAnyRun(dir) {
  for (let d = fs.realpathSync(dir); ; d = path.dirname(d)) {
    if (fs.existsSync(path.join(d, 'sections'))) return d;
    if (path.dirname(d) === d) return null;
  }
}

// The --json target is checked BEFORE the run is read: its directory must exist and be writable, it must
// not be a directory, and it must not sit inside ANY run — the run being read, any other run dir (a
// directory holding sections/) on its physical parent chain, or a runs root (--runs-root, this tree's
// tools/titan/runs, $TITAN_RUNS_ROOT): a tool never writes into a run, not only the one it reads. The file
// itself must not be another name for some other file — a symbolic link (existing or dangling: writeFileSync
// follows it, so a link in a harmless directory could rewrite a run's manifest or create a file inside the
// run) or a file with other hard links (writing it rewrites every link). Exported so a census written on the
// kit refuses the same targets (the ported positioned-parent-slot census calls it).
export function checkJsonTarget(json, runDir, { runsRoot, env = process.env } = {}) {
  const dir = path.dirname(path.resolve(json));
  if (!fs.existsSync(dir) || !fs.statSync(dir).isDirectory()) throw new UsageError(`--json ${json}: no such directory`);
  try { fs.accessSync(dir, fs.constants.W_OK); } catch { throw new UsageError(`--json ${json}: directory not writable`); }
  let l = null;
  try { l = fs.lstatSync(json); } catch (e) { if (e.code !== 'ENOENT') throw e; }
  if (l && l.isSymbolicLink()) throw new UsageError(`--json ${json} is a symbolic link (it may point into a run)`);
  if (l && l.isDirectory()) throw new UsageError(`--json ${json} is a directory`);
  if (l && l.nlink > 1) throw new UsageError(`--json ${json} has other hard links (it may be a file of a run)`);
  if (isInsideDir(dir, runDir)) throw new UsageError(`--json ${json} is inside the run dir`);
  const run = insideAnyRun(dir);
  if (run) throw new UsageError(`--json ${json} is inside a run dir (${run})`);
  const root = insideWhich(dir, runsRoots({ runsRoot, env }));
  if (root) throw new UsageError(`--json ${json} is inside a runs root (${root})`);
}

function main(argv) {
  const o = parseArgs(argv.slice(2));
  const runDir = requireRun(o.run, { runsRoot: o.runsRoot });
  if (o.json) checkJsonTarget(o.json, runDir, { runsRoot: o.runsRoot });
  let lines, data;
  if (o.cmd === 'docs') {
    const docs = [...iterDocs(runDir)].map((d) => ({ sec: d.sec, stem: d.stem, key: d.key, components: d.comps.length }));
    lines = [`lanekit docs over ${o.run}: ${docs.length} per-test IR documents`, ...docs.map((d) => `${d.sec} ${d.stem} ${d.key} components=${d.components}`)];
    data = { run: o.run, docs };
  } else {
    const { byStem } = loadCells(runDir);
    const stems = [...byStem.keys()].sort();
    const rows = stems.flatMap((s) => PLATFORMS.filter((p) => byStem.get(s)[p]).map((p) => `${s} ${p} ${cellText(byStem.get(s)[p])}`));
    lines = [`lanekit cells over ${o.run}: ${rows.length} scored cells in ${stems.length} documents`, ...rows];
    data = { run: o.run, cells: Object.fromEntries(stems.map((s) => [s, byStem.get(s)])) };
  }
  // Output is written only after everything was read: a refusal above leaves no partial file.
  process.stdout.write(lines.join('\n') + '\n');
  if (o.json) {
    fs.writeFileSync(o.json, JSON.stringify(data, null, 1) + '\n');
    console.log(`json → ${o.json}`);
  }
  return 0;
}

// stdout errors arrive AFTER runMain returned (an async 'error' event), so runMain cannot catch them. A reader
// that closed the pipe early (`| head`) has taken what it wanted: end quietly with the code already set. Any
// other write error stopped the read-out: one line on stderr, exit 2 — never an unhandled-event stack.
export function guardStdout(stream = process.stdout) {
  stream.on('error', (e) => {
    if (e && e.code === 'EPIPE') process.exit(process.exitCode ?? 0);
    console.error(unfinishedLine(e));
    process.exit(2);
  });
}

if (isMain(import.meta.url)) {
  guardStdout();
  process.exitCode = runMain(main, process.argv, USAGE);
}
