// tools/titan/gate-common.test.mjs — pins for the shared gate-tool helpers.
//
// Every shared gate tool resolves its runs and its plan through
// gate-common.mjs, so a wrong answer here is a wrong answer in all of them.
// Each rule is pinned on a synthetic tree built under os.tmpdir(), with the
// environment INJECTED (never read from the caller), so the result cannot
// depend on which machine or which worktree runs the test:
//   - a run resolves as a path first, then under --runs-root, then under this
//     tree's own runs/, then under $TITAN_RUNS_ROOT (a fallback, never an
//     override: score-gate.mjs does not read it);
//   - an empty id never resolves to a root dir itself;
//   - a plan must be named by exactly one of --exp / --wave, and must exist;
//   - a value flag with no value is a usage error, not a silent skip.
// Each pin was proven able to fail by mutating gate-common.mjs (the mutation
// is noted beside the test) before it was kept.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { pathToFileURL } from 'node:url';
import {
  resolveRun, requireRun, runsRoots, takeFlag, hasFlag, positionals, runsRootFromArgs,
  planPath, planPathFromArgs, runMain, unfinishedLine, isMain, UsageError, REPO_ROOT, TITAN_DIR,
  PLATFORMS, CAPTURE_DIRS, isComposedCapture, resolveTreeRoot, treeRootFromArgs,
  loadPlan, revertedDecisions, sha256File, requireSharp, pythonPath, readCodePaths,
} from './gate-common.mjs';
import { pythonOrSkip } from './gate-testkit.mjs';
import { loadRun } from './score-gate.mjs';

// A fresh temp tree per test file run; removed on exit so nothing leaks.
const TMP = fs.mkdtempSync(path.join(os.tmpdir(), 'gate-common-'));
process.on('exit', () => fs.rmSync(TMP, { recursive: true, force: true }));

// Make <root>/<id>/sections so that <root>/<id> counts as a run dir.
function makeRun(root, id) {
  const dir = path.join(root, id);
  fs.mkdirSync(path.join(dir, 'sections'), { recursive: true });
  return dir;
}

test('anchors point at tools/titan and the repo root', () => {
  // The module derives both from its own location; score-gate.mjs sits beside it.
  assert.ok(fs.existsSync(path.join(TITAN_DIR, 'score-gate.mjs')));
  assert.ok(fs.existsSync(path.join(REPO_ROOT, 'tools', 'titan', 'gate-common.mjs')));
});

test('resolveRun: a path that is a run dir resolves to itself', () => {
  const dir = makeRun(path.join(TMP, 'a'), 'r1');
  assert.equal(resolveRun(dir, { env: {} }), path.resolve(dir));
});

test('resolveRun: an id resolves under --runs-root, then this tree, then TITAN_RUNS_ROOT', () => {
  const rootA = path.join(TMP, 'rootA');   // the explicit --runs-root
  const rootB = path.join(TMP, 'rootB');   // the environment's
  const own = path.join(TMP, 'rootOwn');   // stands in for tools/titan/runs/
  const inA = makeRun(rootA, 'shared-id');
  const inB = makeRun(rootB, 'shared-id');
  const inOwn = makeRun(own, 'shared-id');
  const onlyB = makeRun(rootB, 'only-b');
  const env = { TITAN_RUNS_ROOT: rootB };
  // mutation: dropping `runsRoot` from the roots list makes the first assert fail.
  assert.equal(resolveRun('shared-id', { runsRoot: rootA, env, ownRoot: own }), path.resolve(inA));
  // mutation: putting the environment's root before this tree's makes this
  // one fail — the env var must never override a run the tree itself has.
  assert.equal(resolveRun('shared-id', { env, ownRoot: own }), path.resolve(inOwn));
  // mutation: dropping env.TITAN_RUNS_ROOT from the roots list makes these two fail.
  assert.equal(resolveRun('shared-id', { env, ownRoot: path.join(TMP, 'none') }), path.resolve(inB));
  assert.equal(resolveRun('only-b', { runsRoot: rootA, env, ownRoot: own }), path.resolve(onlyB));
  assert.deepEqual(runsRoots({ runsRoot: rootA, env, ownRoot: own }), [rootA, own, rootB]);
});

test('resolveRun: unknown id, a dir without sections/, and an empty id are null', () => {
  const root = path.join(TMP, 'rootC');
  fs.mkdirSync(path.join(root, 'no-sections'), { recursive: true });
  // The ROOT itself is given sections/ so that an empty id WOULD match it if
  // the guard were missing (path.join(root, '') === root).
  fs.mkdirSync(path.join(root, 'sections'), { recursive: true });
  assert.equal(resolveRun('nope', { runsRoot: root, env: {} }), null);
  assert.equal(resolveRun('no-sections', { runsRoot: root, env: {} }), null);
  // mutation: removing the empty-string guard makes this return the root.
  assert.equal(resolveRun('', { runsRoot: root, env: {} }), null);
  assert.equal(resolveRun(undefined, { runsRoot: root, env: {} }), null);
});

test('requireRun: throws a UsageError that names every root it searched', () => {
  const root = path.join(TMP, 'rootD');
  fs.mkdirSync(root, { recursive: true });
  assert.throws(
    () => requireRun('missing-run', { runsRoot: root, env: { TITAN_RUNS_ROOT: '/nonexistent-env-root' } }),
    e => e instanceof UsageError && e.exitCode === 2
      && e.message.includes('missing-run') && e.message.includes(root) && e.message.includes('/nonexistent-env-root'),
  );
  const dir = makeRun(root, 'present');
  assert.equal(requireRun('present', { runsRoot: root, env: {} }), path.resolve(dir));
});

test('takeFlag: absent is undefined; a missing or flag-shaped value is a usage error', () => {
  const argv = ['a', '--json', 'out.json', '--lane'];
  const before = [...argv];
  assert.equal(takeFlag(argv, '--json'), 'out.json');
  assert.equal(takeFlag(argv, '--sections'), undefined);
  // mutation: returning undefined instead of throwing makes both throws fail.
  assert.throws(() => takeFlag(argv, '--lane'), UsageError);
  assert.throws(() => takeFlag(['--lane', '--json', 'x'], '--lane'), UsageError);
  // The helper must not consume argv: tools read several flags from one array.
  assert.deepEqual(argv, before);
});

test('hasFlag / positionals / runsRootFromArgs read one argv consistently', () => {
  const argv = ['pre', '--no-plan', 'post', '--json', 'o.json', '--runs-root', '/r'];
  assert.equal(hasFlag(argv, '--no-plan'), true);
  assert.equal(hasFlag(argv, '--stage1'), false);
  // mutation: not skipping a value flag's value adds 'o.json' and '/r' here.
  assert.deepEqual(positionals(argv, ['--json', '--runs-root']), ['pre', 'post']);
  assert.equal(runsRootFromArgs(argv), '/r');
  assert.equal(runsRootFromArgs(['pre', 'post']), undefined);
});

test('planPath: exactly one of exp / wave, and the file must exist', () => {
  const repo = path.join(TMP, 'repo');
  const planDir = path.join(repo, 'tools', 'titan', 'results', 'wave55-plan');
  fs.mkdirSync(planDir, { recursive: true });
  const file = path.join(planDir, 'expectations.json');
  fs.writeFileSync(file, '{}');
  assert.equal(planPath({ wave: '55', repoRoot: repo }), file);
  assert.equal(planPath({ exp: file }), file);
  // mutation: defaulting to the newest plan instead of throwing fails this.
  assert.throws(() => planPath({ repoRoot: repo }), e => e instanceof UsageError && e.message.includes('no default plan'));
  assert.throws(() => planPath({ exp: file, wave: '55', repoRoot: repo }), UsageError);
  // A wave value is digits only: a path fragment must not reach path.join.
  // The message is checked, not just the class: without the validation both
  // values would still throw, but as "plan not found" AFTER reaching path.join
  // (mutation: removing the isWaveNumber check fails on the message).
  const wantsNumber = e => e instanceof UsageError && e.message.includes('wave number');
  assert.throws(() => planPath({ wave: '../55', repoRoot: repo }), wantsNumber);
  assert.throws(() => planPath({ wave: 'wave55', repoRoot: repo }), wantsNumber);
  // mutation: dropping the existsSync check makes these two return a path.
  assert.throws(() => planPath({ wave: '54', repoRoot: repo }), e => e instanceof UsageError && e.message.includes('plan not found'));
  assert.throws(() => planPath({ exp: path.join(planDir, 'absent.json') }), UsageError);
});

test('planPathFromArgs reads --exp and --wave from argv', () => {
  const repo = path.join(TMP, 'repo2');
  const planDir = path.join(repo, 'tools', 'titan', 'results', 'wave53-plan');
  fs.mkdirSync(planDir, { recursive: true });
  const file = path.join(planDir, 'expectations.json');
  fs.writeFileSync(file, '{}');
  assert.equal(planPathFromArgs(['s.json', '--wave', '53'], { repoRoot: repo }), file);
  assert.equal(planPathFromArgs(['s.json', '--exp', file], { repoRoot: repo }), file);
  assert.throws(() => planPathFromArgs(['s.json', '--exp'], { repoRoot: repo }), UsageError);
});

test('runMain: a UsageError becomes exit 2 with the usage line', () => {
  const lines = [];
  const realError = console.error;
  console.error = (...a) => lines.push(a.join(' '));
  try {
    // mutation: returning 1 (or rethrowing) for a UsageError fails this.
    assert.equal(runMain(() => { throw new UsageError('bad flag'); }, [], 'usage: tool <a>'), 2);
    assert.equal(runMain(() => 0, [], 'usage: tool <a>'), 0);
    assert.equal(runMain(() => 1, [], 'usage: tool <a>'), 1);
  } finally {
    console.error = realError;
  }
  assert.ok(lines[0].includes('usage: tool <a>') && lines[0].includes('bad flag'));
});

test('runMain: an unplanned error is one line and exit 2, never the verdict code 1', () => {
  const lines = [];
  const realError = console.error;
  const realDebug = process.env.TITAN_DEBUG;
  console.error = (...a) => lines.push(a.join(' '));
  try {
    delete process.env.TITAN_DEBUG;
    // mutation: rethrowing (node then exits 1 with a stack) or returning 1 fails this.
    assert.equal(runMain(() => { throw new TypeError('x.filter is not a function\nsecond line'); }, [], 'usage: tool <a>'), 2);
    // One line: the error class and the FIRST line of the message; no usage
    // line (the command was typed correctly) and no stack.
    assert.equal(lines.length, 1);
    assert.equal(lines[0], 'REFUSED — could not finish: TypeError: x.filter is not a function (exit 2; TITAN_DEBUG=1 prints the stack)');
    // mutation: printing the stack always (or never) fails one of these two.
    process.env.TITAN_DEBUG = '1';
    assert.equal(runMain(() => { throw new RangeError('deep'); }, [], 'u'), 2);
    assert.equal(lines.length, 3);
    assert.match(lines[2], /RangeError: deep\n\s+at /);
    // A thrown non-Error value is reported, not a second crash.
    assert.equal(runMain(() => { throw 'plain string'; }, [], 'u'), 2);
    assert.equal(unfinishedLine(null), 'REFUSED — could not finish: Error: null (exit 2; TITAN_DEBUG=1 prints the stack)');
  } finally {
    console.error = realError;
    if (realDebug === undefined) delete process.env.TITAN_DEBUG; else process.env.TITAN_DEBUG = realDebug;
  }
});

test('isMain: true through a symlinked path, false for another script or no script', () => {
  const real = path.join(TMP, 'tool.mjs');
  fs.writeFileSync(real, '// stand-in tool\n');
  const link = path.join(TMP, 'tool-link.mjs');
  fs.symlinkSync(real, link);
  const url = pathToFileURL(real).href;
  // mutation: comparing argv[1] with the module path WITHOUT realpath makes
  // this false — the bug that turns a tool run from $TMPDIR into a silent exit 0.
  assert.equal(isMain(url, link), true);
  assert.equal(isMain(url, real), true);
  assert.equal(isMain(url, path.join(TMP, 'r1')), false);         // another path
  assert.equal(isMain(url, path.join(TMP, 'not-there.mjs')), false);
  assert.equal(isMain(url, undefined), false);                    // node -e / REPL
});

test('CAPTURE_DIRS / isComposedCapture count the same columns as score-gate loadRun', () => {
  // score-gate.mjs keeps its capture-dir table private and is not edited, so
  // the two are pinned by behaviour on one synthetic section.
  const run = path.join(TMP, 'cols-run');
  const sec = path.join(run, 'sections', 'sec-a');
  const names = ['wpt__sec-a__t1.png', 'wpt__sec-a__t2.png', 'wpt__sec-a__t1__0.png', 'wpt__sec-a__t1__12.png', 'notes.txt', 'wpt__sec-a__x__y.png'];
  for (const p of PLATFORMS) {
    fs.mkdirSync(path.join(sec, CAPTURE_DIRS[p]), { recursive: true });
    for (const n of names) fs.writeFileSync(path.join(sec, CAPTURE_DIRS[p], n), '');
  }
  const columns = loadRun(run).sections['sec-a'].columns;
  // mutation: a wrong dir name, or counting component PNGs (…__<n>.png), breaks this.
  for (const p of PLATFORMS) {
    assert.equal(columns[p], names.filter(isComposedCapture).length, p);
  }
  assert.equal(names.filter(isComposedCapture).length, 3);
  assert.deepEqual(Object.keys(columns).sort(), [...PLATFORMS].sort());
});

test('resolveTreeRoot: explicit, then this tree when it has the refs, then the environment', () => {
  const withRefs = path.join(TMP, 'treeA');
  fs.mkdirSync(path.join(withRefs, 'tools', 'wpt', 'refs'), { recursive: true });
  const bare = path.join(TMP, 'treeB');
  fs.mkdirSync(bare, { recursive: true });
  const envTree = path.join(TMP, 'treeC');
  const env = { TITAN_TREE_ROOT: envTree };
  assert.equal(resolveTreeRoot({ treeRoot: bare, env, ownRoot: withRefs }), path.resolve(bare));
  // mutation: reading the environment before this tree makes this return treeC.
  assert.equal(resolveTreeRoot({ env, ownRoot: withRefs }), withRefs);
  // mutation: ignoring the environment makes this return the bare tree.
  assert.equal(resolveTreeRoot({ env, ownRoot: bare }), path.resolve(envTree));
  assert.equal(resolveTreeRoot({ env: {}, ownRoot: bare }), bare);
  assert.equal(treeRootFromArgs(['a', '--tree-root', '/x']), '/x');
});

test('loadPlan / revertedDecisions / sha256File', () => {
  const good = path.join(TMP, 'plan-good.json');
  fs.writeFileSync(good, JSON.stringify({ probeDecisions: { reverted: [{ lane: 'L1' }] } }));
  const bad = path.join(TMP, 'plan-bad.json');
  fs.writeFileSync(bad, '{ not json');
  assert.deepEqual(revertedDecisions(loadPlan(good)), [{ lane: 'L1' }]);
  // mutation: letting the SyntaxError through makes a wrong file a stack trace, not exit 2.
  assert.throws(() => loadPlan(bad), UsageError);
  assert.throws(() => loadPlan(path.join(TMP, 'plan-none.json')), UsageError);
  // A plan with no probe decisions (wave 54 and earlier) has no reverts.
  assert.deepEqual(revertedDecisions({}), []);
  assert.deepEqual(revertedDecisions(undefined), []);
  // sha256 of the three bytes "abc" — the FIPS 180-2 test vector.
  const abc = path.join(TMP, 'abc.bin');
  fs.writeFileSync(abc, 'abc');
  assert.equal(sha256File(abc), 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad');
});

test('requireSharp resolves the workspace sharp; pythonPath prefers TITAN_PYTHON', () => {
  assert.equal(typeof requireSharp(), 'function');
  // mutation: ignoring env.TITAN_PYTHON makes a test run unable to pick its interpreter.
  assert.equal(pythonPath({ env: { TITAN_PYTHON: '/some/python' } }), '/some/python');
  assert.ok(pythonPath({ env: {} }).includes('python3'));
});

test('readCodePaths: wave 55\'s seven pathspecs first, comments dropped, no stale exclude', () => {
  const specs = readCodePaths();
  // The literal wave 55's hasher and A/B runner embedded (ab-arms55.sh:98).
  assert.deepEqual(specs.slice(0, 7), ['runtimes', 'apps', 'converter', 'tools/titan', 'Package.swift', ':(exclude)tools/titan/results', ':(exclude)*.md']);
  // Every exclude that names ONE file or folder must name something that
  // exists: a stale line would silently stop excluding anything after a rename.
  let named = 0;
  for (const spec of specs) {
    // mutation: a magic word other than the one git knows here ("exlude")
    // makes `git status` die; a tool that reads its empty output as "clean"
    // then starts a device run on a dirty tree. Only this spelling is allowed.
    assert.match(spec, /^(:\(exclude\))?[A-Za-z0-9_.*\/-]+$/, `code-paths.txt holds a line git may not read as intended: ${spec}`);
    if (!spec.startsWith(':(exclude)')) continue;
    const target = spec.slice(':(exclude)'.length);
    if (target.includes('*')) continue;                             // a glob
    named += 1;
    assert.ok(fs.existsSync(path.join(REPO_ROOT, target)), `code-paths.txt excludes a path that is gone: ${target}`);
  }
  // mutation: skipping every line (the old rule skipped folders) fails this.
  assert.ok(named >= 20, `only ${named} exclude lines were checked for existence`);
  // The two tools that decide whether a device run may start stay code.
  for (const guard of ['build-hash.sh', 'ab-arms.sh']) {
    assert.ok(!specs.includes(`:(exclude)tools/titan/${guard}`), `${guard} must count as code`);
  }
  const f = path.join(TMP, 'paths.txt');
  fs.writeFileSync(f, '# a comment\n\n  src  \n:(exclude)x\n');
  // mutation: keeping comment lines would hand git a pathspec starting with '#'.
  assert.deepEqual(readCodePaths(f), ['src', ':(exclude)x']);
  assert.throws(() => readCodePaths(path.join(TMP, 'no-paths.txt')), UsageError);
});

test('gate_common.py gives the same answers as gate-common.mjs on one synthetic tree', (t) => {
  // Stdlib only, so this runs wherever a python3 exists (CI included).
  const py = pythonOrSkip(t, { modules: [] });
  if (!py) return;
  const explicit = path.join(TMP, 'py-explicit');
  const own = path.join(TMP, 'py-own');
  const envRoot = path.join(TMP, 'py-env');
  makeRun(explicit, 'r-all'); makeRun(own, 'r-all'); makeRun(envRoot, 'r-all');
  makeRun(own, 'r-own-env'); makeRun(envRoot, 'r-own-env');
  makeRun(envRoot, 'r-env');
  const repo = path.join(TMP, 'py-repo');
  const planDir = path.join(repo, 'tools', 'titan', 'results', 'wave77-plan');
  fs.mkdirSync(planDir, { recursive: true });
  fs.writeFileSync(path.join(planDir, 'expectations.json'), '{}');
  const treeWithRefs = path.join(TMP, 'py-tree');
  fs.mkdirSync(path.join(treeWithRefs, 'tools', 'wpt', 'refs'), { recursive: true });
  const env = { TITAN_RUNS_ROOT: envRoot, TITAN_TREE_ROOT: path.join(TMP, 'py-envtree') };
  // The same questions, asked of both implementations.
  const js = {
    runs: ['r-all', 'r-own-env', 'r-env', 'nope', ''].map(id => resolveRun(id, { runsRoot: explicit, env, ownRoot: own })),
    runsNoExplicit: ['r-all', 'r-own-env'].map(id => resolveRun(id, { env, ownRoot: own })),
    roots: runsRoots({ runsRoot: explicit, env, ownRoot: own }),
    trees: [resolveTreeRoot({ env, ownRoot: treeWithRefs }), resolveTreeRoot({ env, ownRoot: repo }), resolveTreeRoot({ env: {}, ownRoot: repo })],
    plan: planPath({ wave: '77', repoRoot: repo }),
    planErrors: [() => planPath({}), () => planPath({ exp: 'a', wave: '77' }), () => planPath({ wave: '7x', repoRoot: repo }), () => planPath({ wave: '78', repoRoot: repo })]
      .map(f => { try { f(); return 'no error'; } catch (e) { return e.message; } }),
    codePaths: readCodePaths(),
  };
  const script = `
import json, os, sys
sys.path.insert(0, ${JSON.stringify(TITAN_DIR)})
import gate_common as g
a = json.loads(sys.argv[1])
env = a["env"]
def err(f):
    try:
        f(); return "no error"
    except g.UsageError as e:
        return str(e)
print(json.dumps({
  "runs": [g.resolve_run(i, a["explicit"], env, a["own"]) for i in ["r-all", "r-own-env", "r-env", "nope", ""]],
  "runsNoExplicit": [g.resolve_run(i, None, env, a["own"]) for i in ["r-all", "r-own-env"]],
  "roots": g.runs_roots(a["explicit"], env, a["own"]),
  "trees": [g.resolve_tree_root(None, env, a["tree"]), g.resolve_tree_root(None, env, a["repo"]), g.resolve_tree_root(None, {}, a["repo"])],
  "plan": g.plan_path(wave="77", repo_root=a["repo"]),
  "planErrors": [err(lambda: g.plan_path()), err(lambda: g.plan_path(exp="a", wave="77")), err(lambda: g.plan_path(wave="7x", repo_root=a["repo"])), err(lambda: g.plan_path(wave="78", repo_root=a["repo"]))],
  "codePaths": g.read_code_paths(),
}))`;
  const r = spawnSync(py, ['-B', '-c', script, JSON.stringify({ env, explicit, own, tree: treeWithRefs, repo })], { encoding: 'utf8' });
  assert.equal(r.status, 0, r.stderr);
  // mutation: swapping own/env order in gate_common.py's runs_roots, or
  // changing any refusal wording on one side only, breaks this.
  assert.deepEqual(JSON.parse(r.stdout), js);
});
