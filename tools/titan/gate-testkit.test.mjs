// tools/titan/gate-testkit.test.mjs — pins for the shared-tool TEST helpers.
//
// gate-testkit.mjs decides, for every golden test of a shared gate tool,
// whether it runs, skips or fails on this machine. A wrong decision there is
// invisible: a test that skips when it should fail looks green forever (that
// is how eleven corpus tests went quiet after the 2026-11-17 run prune). So
// each decision is pinned here on synthetic trees with the environment
// INJECTED, and each pin was proven able to fail by mutating gate-testkit.mjs
// (the mutation is noted beside it).
//
// The last test is the guard: it reads every tools/titan/fixtures/<tool>/
// goldens.json and fails when a run it names has been pruned from a machine
// that still carries other gate runs.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { REPO_ROOT } from './gate-common.mjs';
import {
  localGateRuns, localRunVerdict, localRunOrSkip, localTreeOrSkip,
  pythonOrSkip, gitCommitOrSkip, listGoldens,
} from './gate-testkit.mjs';

// A fresh temp tree per test file run; removed on exit so nothing leaks.
const TMP = fs.mkdtempSync(path.join(os.tmpdir(), 'gate-testkit-'));
process.on('exit', () => fs.rmSync(TMP, { recursive: true, force: true }));

// Make <root>/<id>/sections so that <root>/<id> counts as a gate run.
function makeRun(root, id) {
  const dir = path.join(root, id);
  fs.mkdirSync(path.join(dir, 'sections'), { recursive: true });
  return dir;
}

// A stand-in for node:test's context that records the skip reason.
function fakeT() {
  const t = { reason: null, skip(r) { t.reason = r; } };
  return t;
}

// A root that does not exist: stands in for "this tree has no runs/".
const NONE = path.join(TMP, 'no-such-root');

test('localGateRuns: only directories that hold sections/, sorted', () => {
  const root = path.join(TMP, 'runsA');
  makeRun(root, 'b-run'); makeRun(root, 'a-run');
  fs.mkdirSync(path.join(root, 'not-a-run'), { recursive: true });
  fs.writeFileSync(path.join(root, '.DS_Store'), '');
  // mutation: listing every entry (no sections/ test) adds the two strays.
  assert.deepEqual(localGateRuns(root), ['a-run', 'b-run']);
  assert.deepEqual(localGateRuns(NONE), []);
  assert.deepEqual(localGateRuns(undefined), []);
});

test('localRunVerdict: present / no-runs / pruned, and this tree before the environment', () => {
  const own = path.join(TMP, 'vOwn');
  const envRoot = path.join(TMP, 'vEnv');
  const inOwn = makeRun(own, 'both');
  makeRun(envRoot, 'both');
  const inEnv = makeRun(envRoot, 'env-only');
  const env = { TITAN_RUNS_ROOT: envRoot };
  assert.deepEqual(localRunVerdict('both', { env, ownRoot: own }), { state: 'present', dir: path.resolve(inOwn) });
  assert.deepEqual(localRunVerdict('env-only', { env, ownRoot: own }), { state: 'present', dir: path.resolve(inEnv) });
  // mutation: answering 'no-runs' whenever the id is absent turns a pruned
  // run back into a silent skip — the failure class this module exists for.
  assert.deepEqual(localRunVerdict('gone', { env, ownRoot: own }), { state: 'pruned', have: ['both', 'env-only'] });
  assert.deepEqual(localRunVerdict('gone', { env: {}, ownRoot: NONE }), { state: 'no-runs' });
});

test('localRunOrSkip: returns the dir, skips on a machine with no runs, FAILS on a pruned run', () => {
  const root = path.join(TMP, 'rootE');
  const dir = makeRun(root, 'here');
  const t1 = fakeT();
  assert.equal(localRunOrSkip(t1, 'here', { env: {}, ownRoot: NONE }), null);
  assert.match(t1.reason, /no gate runs on this machine/);
  const t2 = fakeT();
  // mutation: skipping here instead of throwing makes the loss silent.
  assert.throws(() => localRunOrSkip(t2, 'absent', { env: { TITAN_RUNS_ROOT: root }, ownRoot: NONE, source: 'fixtures/x/goldens.json' }),
    /absent is not on this machine.*here.*fixtures\/x\/goldens\.json/s);
  assert.equal(t2.reason, null);
  const t3 = fakeT();
  assert.equal(localRunOrSkip(t3, 'here', { env: { TITAN_RUNS_ROOT: root }, ownRoot: NONE }), path.resolve(dir));
  assert.equal(t3.reason, null);
});

test('localTreeOrSkip: the tree that has tools/wpt/refs, else a skip that says what to set', () => {
  const withRefs = path.join(TMP, 'treeA');
  fs.mkdirSync(path.join(withRefs, 'tools', 'wpt', 'refs'), { recursive: true });
  const bare = path.join(TMP, 'treeB');
  fs.mkdirSync(bare, { recursive: true });
  const t1 = fakeT();
  assert.equal(localTreeOrSkip(t1, { env: {}, ownRoot: withRefs }), withRefs);
  const t2 = fakeT();
  assert.equal(localTreeOrSkip(t2, { env: { TITAN_TREE_ROOT: withRefs }, ownRoot: bare }), path.resolve(withRefs));
  assert.equal(t2.reason, null);
  const t3 = fakeT();
  // mutation: returning the root without checking for the refs hands a test
  // a tree it cannot read, and the tool under test prints MISSING and exits 0.
  assert.equal(localTreeOrSkip(t3, { env: {}, ownRoot: bare }), null);
  assert.match(t3.reason, /TITAN_TREE_ROOT/);
});

test('pythonOrSkip: the interpreter, or a skip naming the missing interpreter or module', () => {
  const t1 = fakeT();
  // mutation: returning the path without probing it makes a missing
  // interpreter a crash in the test body instead of a skip.
  assert.equal(pythonOrSkip(t1, { env: { TITAN_PYTHON: path.join(TMP, 'no-python') } }), null);
  assert.match(t1.reason, /not runnable/);
  // The remaining cases need SOME python3; where there is none they have
  // nothing to check (the first case above already covered that machine).
  const t2 = fakeT();
  const py = pythonOrSkip(t2, { modules: [] });
  if (!py) return;
  const t3 = fakeT();
  assert.equal(pythonOrSkip(t3, { modules: ['json', 'no_such_module_for_gate_testkit'] }), null);
  // mutation: dropping the module probe makes this return the interpreter.
  assert.match(t3.reason, /no_such_module_for_gate_testkit/);
});

test('gitCommitOrSkip: true for a commit in this clone, skip for one that is not, throw on a non-sha', (t) => {
  const head = spawnSync('git', ['--no-optional-locks', '-C', REPO_ROOT, 'rev-parse', 'HEAD'], { encoding: 'utf8' });
  if (head.status !== 0) { t.skip('not a git checkout (an exported tree): nothing to look up'); return; }
  const t1 = fakeT();
  assert.equal(gitCommitOrSkip(t1, head.stdout.trim()), true);
  assert.equal(t1.reason, null);
  const t2 = fakeT();
  // mutation: answering true without asking git makes a history golden crash on CI.
  assert.equal(gitCommitOrSkip(t2, '0123456789abcdef0123456789abcdef01234567'), false);
  assert.match(t2.reason, /not in this clone/);
  // mutation: passing an unchecked string through would hand git an option or a path.
  assert.throws(() => gitCommitOrSkip(fakeT(), '--help'), /not a commit sha/);
  assert.throws(() => gitCommitOrSkip(fakeT(), 'HEAD'), /not a commit sha/);
});

test('listGoldens: reads runs and commits from each goldens.json, refuses a file without them', () => {
  const fx = path.join(TMP, 'fixtures');
  fs.mkdirSync(path.join(fx, 'tool-a'), { recursive: true });
  fs.mkdirSync(path.join(fx, 'tool-b'), { recursive: true });           // no goldens.json: ignored
  fs.writeFileSync(path.join(fx, 'tool-a', 'goldens.json'), JSON.stringify({ runs: ['r1'], commits: [], note: 'x' }));
  assert.deepEqual(listGoldens(fx), [{ file: path.join(fx, 'tool-a', 'goldens.json'), runs: ['r1'], commits: [] }]);
  fs.mkdirSync(path.join(fx, 'tool-c'), { recursive: true });
  fs.writeFileSync(path.join(fx, 'tool-c', 'goldens.json'), JSON.stringify({ runs: ['r1'] }));
  // mutation: accepting a file with no "commits" key lets a lane hide its
  // history dependencies from the guard below.
  assert.throws(() => listGoldens(fx), /"commits" must be an array/);
  assert.deepEqual(listGoldens(path.join(TMP, 'no-fixtures')), []);
});

test('guard: no goldens.json names a gate run that was pruned from this machine', (t) => {
  // On CI and on a fresh clone there are no gate runs: nothing to compare.
  // On a campaign machine every named run must be present — a pruned one
  // means a byte-identity proof stopped running, and this is where it shows.
  const pruned = [];
  let sawRuns = false;
  for (const g of listGoldens()) {
    for (const id of g.runs) {
      const v = localRunVerdict(id);
      if (v.state !== 'no-runs') sawRuns = true;
      if (v.state === 'pruned') pruned.push(`${path.relative(REPO_ROOT, g.file)} names ${id} (this machine has: ${v.have.join(', ')})`);
    }
  }
  assert.deepEqual(pruned, [], 'pruned runs — re-key the goldens.json to a run that exists, or vendor the slice the golden reads');
  if (!sawRuns) t.skip('no gate runs on this machine (or no goldens.json names one): nothing to check');
});
