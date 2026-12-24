#!/usr/bin/env node
// tools/titan/review-sheets.mjs — contact sheets for the cells a gate flipped.
//
// What it is for: a score is not a look. For every cell in one list of a
// score-gate JSON (gained / lost / movers / newlyMeasured) this writes
// contact sheets with one row per cell —
//     ref | the cell's capture in <prevRun> | its capture in <curRun>
// — so each flip is LOOKED AT against the reference before a sentence about
// it is written. A degenerate pass (blank vs blank, a red FAIL the scorer
// tolerates) only shows up in the picture.
//
// Why a shared copy: waves 53–55 called the wave-52 script in place, and it
// could only ever read the runs and refs of the tree it sat in (repo root =
// four levels above itself) and one hard-coded refs revision. This copy
// takes the run roots, the tree root and the refs as parameters, so any wave
// (and any worktree without run dirs of its own) can use it unchanged.
//
// Provenance: tools/titan/results/wave52-gate/review-sheets.mjs, git blob
// 7f34e4a7a5dfb8a26cf4b5b64f905b19018d9cb5 (the frozen copy stays the record
// for its own outputs). The rendering below is that file's, statement for
// statement; a CI differential test runs both on the same synthetic tree
// and requires identical stdout, index and PNG bytes.
//
// Usage:
//   node tools/titan/review-sheets.mjs <score.json> <list> <prevRun> <curRun> <outDir>
//        [rowsPerSheet] [--runs-root <dir>] [--tree-root <dir>] [--refs <dir>]
//
//   <prevRun>/<curRun>  run id or run-dir path (resolveRun: the path, then
//                       --runs-root, then tools/titan/runs/, then
//                       $TITAN_RUNS_ROOT). An id that resolves nowhere is
//                       refused — the frozen copy drew a sheet of grey tiles.
//   --refs <dir>        the refs tree to read <sec>/<stem>.png from. Without
//                       it, each cell's ref is the browserRef.path its
//                       manifest records (curRun's, else prevRun's): the ref
//                       the cell was actually scored against. A relative
//                       --refs or manifest path resolves against the tree
//                       root (--tree-root / $TITAN_TREE_ROOT, see
//                       resolveTreeRoot in gate-common.mjs).
//
//                       A relative --refs is NOT relative to the cwd: a
//                       gate runs from a mirror dir and the refs live in the
//                       tree. A --refs or tree root that is not a directory
//                       (or, for manifest refs, a tree root without
//                       tools/wpt/refs) is refused: it would grey out the
//                       whole ref column with exit 0.
//
// Writes <outDir>/<list>-NN.png and <outDir>/<list>-index.txt, and prints
// "N cells → K sheet(s) in <outDir>" with <outDir> as typed. Paths in the
// index's MISSING suffixes are printed as typed too (see the lib).
// Exit: 0 written; 2 usage error, unreadable or non-object score, no such
// list, a list name that is not a plain file name, an entry that is not a
// {test, platform} cell, an empty or unresolved run, a missing tree root /
// refs dir, an ambiguous relative --refs, an outDir that is a file, or
// (found while reading) an unparseable manifest or an undecodable picture —
// nothing is written for any of these. Any other failure (an unwritable out
// dir, a parent that is a file, a full disk) is exit 2 with one line too,
// from the single catch-all in cli(); it may leave a partial out dir.
import fs from 'node:fs';
import path from 'node:path';
import {
  UsageError, TITAN_DIR, takeFlag, positionals, resolveRun, runsRoots, runsRootFromArgs, treeRootFromArgs,
  resolveTreeRoot, runMain, isMain, requireSharp, CAPTURE_DIRS, PLATFORMS,
} from './gate-common.mjs';
import {
  USAGE, GEOMETRY, splitTest, captureFileName, refFileName, sheetPlan, tilePosition, sheetSize,
  cropBox, indexLine, indexText, summaryLine, parseRows, cellProblem, runDisplayBase, captureDisplayPath,
  refDisplayPath, unknownRefText,
} from './review-sheets-lib.mjs';

export { USAGE };

// Flags that take a value, and every flag this tool knows. A plan flag is
// refused by name: this tool reads no plan, and accepting --wave silently
// would suggest it had used one.
const VALUE_FLAGS = ['--runs-root', '--tree-root', '--refs'];
const PLAN_FLAGS = ['--exp', '--wave', '--no-plan'];

// The column order of a row: ref, then the two runs (:53 of the frozen copy).
const PLATFORM_DIR = CAPTURE_DIRS;

const isDir = (p) => { try { return fs.statSync(p).isDirectory(); } catch { return false; } };
const realOrNull = (p) => { try { return fs.realpathSync(p); } catch { return null; } };

// The list key becomes the file name of every sheet and of the index, so it
// must be one plain name: a key like "../x" would write beside the out dir,
// "a/b" into a subdir that does not exist. (The score-gate keys are gained,
// lost, movers, newlyMeasured.) A fixed pattern, never built from input.
const PLAIN_NAME = /^[A-Za-z0-9_-]+$/;

// Parse and check everything that can be checked before a single file is
// written. Synchronous, so runMain turns its UsageErrors into exit 2.
// `ownRoot` / `ownRunsRoot`: "this tree" and its tools/titan/runs (tests pass
// scratch dirs, so no answer depends on the refs or runs a checkout holds).
export function prepare(argv, { env = process.env, cwd = process.cwd(), ownRoot, ownRunsRoot = path.join(TITAN_DIR, 'runs') } = {}) {
  for (const f of PLAN_FLAGS) if (argv.includes(f)) throw new UsageError(`${f}: review-sheets reads no plan`);
  for (const a of argv) {
    if (a.startsWith('--') && !VALUE_FLAGS.includes(a)) throw new UsageError(`unknown flag ${a}`);
  }
  // Relative roots are relative to the caller's cwd (resolved here because
  // gate-common resolves against the process cwd, and tests pass another).
  const runsRootArg = runsRootFromArgs(argv);
  const runsRoot = runsRootArg === undefined ? undefined : path.resolve(cwd, runsRootArg);
  const treeRootArg = treeRootFromArgs(argv);
  const refsArg = takeFlag(argv, '--refs');
  const pos = positionals(argv, VALUE_FLAGS);
  if (pos.length < 5 || pos.length > 6) throw new UsageError(`expected 5 or 6 positional arguments, got ${pos.length}`);
  const [scorePath, list, prevRun, curRun, outDir, rowsArg] = pos;
  const rows = parseRows(rowsArg);
  if (rows === null) throw new UsageError(`rowsPerSheet must be a positive whole number, got "${rowsArg}"`);

  // The score record. Unreadable or non-JSON is the operator naming the
  // wrong file: a usage error, not a stack trace. So is valid JSON that is
  // not an object (`null`, a bare array).
  let score;
  try { score = JSON.parse(fs.readFileSync(path.resolve(cwd, scorePath), 'utf8')); } catch (e) {
    throw new UsageError(`cannot read score record ${scorePath}: ${e.message}`);
  }
  if (score === null || typeof score !== 'object' || Array.isArray(score)) throw new UsageError(`score record ${scorePath} is not a JSON object`);
  const cells = score[list];
  // Wording kept from the frozen copy (:29).
  if (!Array.isArray(cells)) throw new UsageError(`no list "${list}" in ${scorePath}`);
  if (!PLAIN_NAME.test(list)) throw new UsageError(`list name "${list}" is not a plain file name (letters, digits, _ and -): it names the files written in ${outDir}`);
  // Every entry must be a drawable cell; the first one that is not is named.
  for (const [i, c] of cells.entries()) {
    const why = cellProblem(c, PLATFORMS);
    if (why) throw new UsageError(`${list}[${i}] in ${scorePath} is not a {test, platform} cell: ${why}`);
  }

  // Each run: the dir it resolves to, whether the caller typed a path, and
  // the base its MISSING suffixes print (the typed path, or the runs root
  // the id was found under, as typed).
  const opts = { runsRoot, env, ownRoot: ownRunsRoot };
  const shownRoots = [
    [runsRoot, runsRootArg], [ownRunsRoot, 'tools/titan/runs'], [env.TITAN_RUNS_ROOT, env.TITAN_RUNS_ROOT],
  ].filter(([d]) => d);
  const run = (arg) => {
    // An empty value (an unset shell variable) names no run; without this
    // check path.resolve(cwd, '') is the cwd itself, accepted when the cwd
    // happens to be a run dir. resolveRun refuses '' for the same reason.
    if (arg === '') throw new UsageError('empty run argument (an unset shell variable?)');
    const asPath = isDir(path.join(path.resolve(cwd, arg), 'sections'));
    const dir = asPath ? path.resolve(cwd, arg) : resolveRun(arg, opts);
    if (!dir) throw new UsageError(`no run dir with sections/ for "${arg}" (tried it as a path, then under: ${runsRoots(opts).join(', ')})`);
    // resolveRun answered: say which root it was. A match no root explains
    // (the id is a path under the PROCESS cwd, possible only for library
    // callers passing another cwd) prints as the absolute dir.
    const hit = asPath ? null : shownRoots.find(([d]) => path.resolve(d, arg) === dir);
    return { arg, dir, asPath, base: asPath ? runDisplayBase(arg, true) : hit ? runDisplayBase(arg, false, hit[1]) : dir };
  };
  const prev = run(prevRun), cur = run(curRun);

  // The tree root refs and manifest paths resolve against. A root that does
  // not exist, or (for manifest refs) one without tools/wpt/refs, would draw
  // the whole ref column grey with exit 0: refuse it, naming the root.
  const treeRoot = resolveTreeRoot({ treeRoot: treeRootArg === undefined ? undefined : path.resolve(cwd, treeRootArg), env, ownRoot });
  const envTree = env.TITAN_TREE_ROOT ? path.resolve(env.TITAN_TREE_ROOT) : null;
  const treeFrom = treeRootArg !== undefined ? `--tree-root ${treeRootArg}` : treeRoot === envTree ? '$TITAN_TREE_ROOT' : 'this tree';
  if (!isDir(treeRoot) && !(refsArg !== undefined && path.isAbsolute(refsArg))) throw new UsageError(`tree root ${treeRoot} (from ${treeFrom}) is not a directory`);
  let refs = null;
  if (refsArg !== undefined) {
    // A relative --refs resolves against the tree root (a gate's cwd is a
    // mirror dir; the refs live in the tree), never the cwd. When the same
    // relative path ALSO names a different dir under the cwd, which one the
    // caller meant is unknowable: refuse, instead of drawing one and printing
    // MISSING for the other's files.
    const dir = path.resolve(treeRoot, refsArg);
    const here = path.resolve(cwd, refsArg);
    const inTree = isDir(dir);
    const inCwd = !path.isAbsolute(refsArg) && isDir(here) && realOrNull(here) !== realOrNull(dir);
    if (!inTree || inCwd) {
      const hint = inCwd ? `; ${here} exists too — a relative --refs resolves against the tree root, pass it as an absolute path` : '';
      throw new UsageError(`--refs ${refsArg}: ${inTree ? `resolves to ${dir}` : `${dir} is not a directory`} (tree root ${treeRoot}, from ${treeFrom})${hint}`);
    }
    refs = { arg: refsArg, dir };
  } else if (!isDir(path.join(treeRoot, 'tools', 'wpt', 'refs'))) {
    throw new UsageError(`no refs tree: ${path.join(treeRoot, 'tools', 'wpt', 'refs')} is not a directory (tree root from ${treeFrom}); pass --tree-root <a tree with tools/wpt/refs> or --refs <dir>`);
  }

  // The out dir is created at the end of render; a file in its place would
  // fail there with EEXIST after all the work.
  const outAbs = path.resolve(cwd, outDir);
  if (fs.existsSync(outAbs) && !isDir(outAbs)) throw new UsageError(`outDir ${outDir} exists and is not a directory`);
  return { scorePath, list, cells, rows, outDir, treeRoot, prev, cur, refs, outAbs };
}

// The manifest browserRef.path of one test, from curRun's manifest, else
// prevRun's; memoised per run+section because manifests are megabytes. An
// absent manifest is normal (the test falls back); one that exists but does
// not parse is a broken input and is refused, not read as "no ref".
function manifestRefLookup(job) {
  const cache = new Map();
  const results = (runDir, sec) => {
    const key = `${runDir}\0${sec}`;
    if (!cache.has(key)) {
      const file = path.join(runDir, 'sections', sec, 'manifest.json');
      let r = null;
      if (fs.existsSync(file)) {
        // Unreadable (EACCES, EISDIR) and unparseable: both refused, each named.
        let text;
        try { text = fs.readFileSync(file, 'utf8'); } catch (e) {
          throw new UsageError(`cannot read manifest ${file}: ${e.message}`);
        }
        try { r = JSON.parse(text)?.wpt?.results ?? null; } catch (e) {
          throw new UsageError(`cannot parse manifest ${file}: ${e.message}`);
        }
      }
      cache.set(key, r);
    }
    return cache.get(key);
  };
  return (sec, test) => {
    for (const r of [job.cur, job.prev]) {
      const p = results(r.dir, sec)?.[test]?.browserRef?.path;
      if (typeof p === 'string' && p) return p;
    }
    return null;
  };
}

// The three tile sources of one cell: { file (absolute or null), display }.
// prepare() has checked the cell, so its platform has a capture dir.
function sources(job, cell, refOf) {
  const { sec, stem } = splitTest(cell.test);
  let ref;
  if (job.refs) {
    ref = { file: path.join(job.refs.dir, sec, refFileName(stem)), display: refDisplayPath(job.refs.arg, sec, stem) };
  } else {
    const p = refOf(sec, cell.test);
    ref = p ? { file: path.resolve(job.treeRoot, p), display: p } : { file: null, display: unknownRefText(job.prev.arg, job.cur.arg) };
  }
  const dir = PLATFORM_DIR[cell.platform];
  const cap = (r) => ({
    file: path.join(r.dir, 'sections', sec, dir, captureFileName(sec, stem)),
    display: captureDisplayPath(r.base, dir, sec, stem),
  });
  return [ref, cap(job.prev), cap(job.cur)];
}

// Render every sheet and the index. Returns the stdout summary line. Every
// input is read and decoded BEFORE the out dir is created, so a broken
// manifest or an undecodable picture (a UsageError naming the file) leaves
// nothing behind.
export async function render(job, { sharp = requireSharp() } = {}) {
  const g = GEOMETRY;
  // One tile (:39-45): the top-left crop of the picture scaled into the box;
  // a missing file is a grey tile so the row still lines up (and the index
  // says so).
  const tile = async (file) => {
    if (!file || !fs.existsSync(file)) {
      return sharp({ create: { width: g.tileW, height: g.tileH, channels: 4, background: '#888888' } }).png().toBuffer();
    }
    try {
      const meta = await sharp(file).metadata();
      return await sharp(file).extract(cropBox(meta.width, meta.height, g))
        .resize(g.tileW, g.tileH, { fit: 'contain', position: 'left top', background: '#ffffff' }).png().toBuffer();
    } catch (e) {
      throw new UsageError(`cannot decode picture ${file}: ${e.message}`);
    }
  };
  const refOf = manifestRefLookup(job);
  const index = [];
  const pages = [];
  for (const [s, sheet] of sheetPlan(job.cells, job.rows, job.list).entries()) {
    const composites = [];
    for (const [r, cell] of sheet.cells.entries()) {
      const srcs = sources(job, cell, refOf);
      for (const [i, src] of srcs.entries()) composites.push({ input: await tile(src.file), ...tilePosition(i, r, g) });
      const missing = srcs.filter((src) => !src.file || !fs.existsSync(src.file)).map((src) => src.display);
      index.push(indexLine(job.list, s, r, cell, missing));
    }
    pages.push({ sheet, composites });
  }
  fs.mkdirSync(job.outAbs, { recursive: true });
  for (const { sheet, composites } of pages) {
    // Magenta gutters so a white tile edge is never mistaken for the page edge.
    const { width, height } = sheetSize(sheet.cells.length, g);
    await sharp({ create: { width, height, channels: 4, background: '#ff00ff' } })
      .composite(composites).png().toFile(path.join(job.outAbs, sheet.file));
  }
  fs.writeFileSync(path.join(job.outAbs, `${job.list}-index.txt`), indexText(job.prev.arg, job.cur.arg, index));
  return summaryLine(job.cells.length, job.rows, job.outDir);
}

// The CLI: prepare (synchronous checks), then render. ONE catch-all covers
// both, so every failure — a planned refusal (UsageError: usage + REFUSED) or
// one nobody planned (a write error after render started: one "could not
// finish" line) — is exit 2 with no stack. Exit 1 is never produced: this
// tool has no verdict. runMain formats the error exactly as for every other
// shared tool; it is handed the caught error because render is async and
// runMain only catches synchronous throws.
export async function cli(argv, opts = {}) {
  try {
    console.log(await render(prepare(argv, opts)));
    return 0;
  } catch (e) {
    return runMain(() => { throw e; }, argv, USAGE);
  }
}

if (isMain(import.meta.url)) process.exitCode = await cli(process.argv.slice(2));
