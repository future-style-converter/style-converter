// tools/titan/gate-testkit.mjs — helpers for the TESTS of the shared gate tools.
//
// Why this file exists: a shared tool is proven by reproducing a past wave's
// committed record byte for byte, and most of those proofs need something a
// CI machine does not have — a gate run dir (gitignored, ~1 GB each), the
// frozen browser refs, a Python with PIL, or commits that only a PR ref
// reaches. Each test must then do the SAME three things: stay registered (so
// the suite's "# tests" count is equal on every machine — CI compares it with
// the count stamped in the docs), skip with a reason that names what is
// missing, and FAIL rather than skip when the input was here and has been
// pruned. Those rules live here once, instead of in fourteen test files.
//
// Tools never import this file; only *.test.mjs files do.
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, REPO_ROOT, runsRoots, resolveTreeRoot, pythonPath } from './gate-common.mjs';

// For a test that drives Python: return the interpreter, or skip THIS test
// with the reason and return null. `modules` are imported as a probe; the
// reason names the missing one. The test stays registered either way, so
// the suite's "# tests" count is the same on every machine (the doc count
// is checked against it on CI, which has no PIL).
export function pythonOrSkip(t, { modules = [], env = process.env } = {}) {
  const py = pythonPath({ env });
  const probe = ['-B', '-c', modules.map(m => `import ${m}`).join('; ') || 'pass'];
  const r = spawnSync(py, probe, { encoding: 'utf8' });
  if (r.error) { t.skip(`python interpreter not runnable: ${py} (${r.error.code || r.error.message})`); return null; }
  if (r.status !== 0) {
    const last = (r.stderr || '').trim().split('\n').pop();
    t.skip(`python at ${py} cannot import ${modules.join(', ')}: ${last}`);
    return null;
  }
  return py;
}

// The gate runs under one runs root: every directory that holds sections/.
// Empty on CI and on a fresh clone. Same test as corpus-run.mjs's
// localGateRuns (campaign/wave56-corpus-run), kept here so this file does
// not depend on a branch that has not landed.
export function localGateRuns(root) {
  if (!root || !fs.existsSync(root)) return [];
  return fs.readdirSync(root)
    .filter(name => { try { return fs.statSync(path.join(root, name, 'sections')).isDirectory(); } catch { return false; } })
    .sort();
}

// Whether this machine can serve a local-run golden for `id`. Three states,
// because "skip when the run is absent" is how eleven tests went quiet after
// the 2026-11-17 run prune:
//   { state: 'present', dir }   the run is here: the test runs
//   { state: 'no-runs' }        no gate run at all (CI, fresh clone): skip
//   { state: 'pruned', have }   other gate runs are here but not this one:
//                               a FAILURE — re-key the golden or vendor a slice
export function localRunVerdict(id, opts = {}) {
  const have = new Set();
  for (const root of runsRoots(opts)) {
    const runs = localGateRuns(root);
    if (runs.includes(id)) return { state: 'present', dir: path.join(path.resolve(root), id) };
    for (const r of runs) have.add(r);
  }
  return have.size ? { state: 'pruned', have: [...have].sort() } : { state: 'no-runs' };
}

// For a test that needs a real run dir: the dir, or skip THIS test (no-runs)
// and return null, or throw (pruned) so the loss is loud. `source` names the
// goldens.json that lists the id, for the failure message.
export function localRunOrSkip(t, id, { source = 'the goldens.json that names it', ...opts } = {}) {
  const v = localRunVerdict(id, opts);
  if (v.state === 'present') return v.dir;
  if (v.state === 'no-runs') {
    t.skip(`no gate runs on this machine (looked under: ${runsRoots(opts).join(', ') || 'no roots'}) — local-run golden for ${id}`);
    return null;
  }
  throw new Error(`run ${id} is not on this machine although other gate runs are (${v.have.join(', ')}): its golden no longer runs anywhere. Re-key ${source} to a run that exists, or vendor the slice it reads.`);
}

// For a test that needs the frozen browser refs (tools/wpt/refs, gitignored):
// the tree root that has them, or skip THIS test and return null.
export function localTreeOrSkip(t, opts = {}) {
  const root = resolveTreeRoot(opts);
  if (fs.existsSync(path.join(root, 'tools', 'wpt', 'refs'))) return root;
  t.skip(`no tools/wpt/refs under ${root} (set TITAN_TREE_ROOT to a tree that has the frozen refs)`);
  return null;
}

// For a test that replays git history that is not on dev (per-wave commits
// are reachable only through PR refs; CI clones at depth 1): true when the
// commit is in this clone, else skip THIS test and return false. Read-only,
// and --no-optional-locks so it never takes the index lock.
export function gitCommitOrSkip(t, sha, { repoRoot = REPO_ROOT } = {}) {
  const hex = typeof sha === 'string' && sha.length >= 7 && sha.length <= 40 && [...sha].every(ch => (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f'));
  if (!hex) throw new Error(`not a commit sha: ${sha}`);
  const r = spawnSync('git', ['--no-optional-locks', '-C', repoRoot, 'cat-file', '-e', `${sha}^{commit}`], { encoding: 'utf8' });
  if (r.status === 0) return true;
  t.skip(`commit ${sha} is not in this clone (CI clones at depth 1; fetch the wave's PR ref to replay it)`);
  return false;
}

// Every tools/titan/fixtures/<tool>/goldens.json, as { file, runs, commits }.
// `runs` (gate run ids) and `commits` (shas) are the two fixed keys a guard
// can enumerate; a lane may add any other keys beside them.
export function listGoldens(fixturesDir = path.join(TITAN_DIR, 'fixtures')) {
  if (!fs.existsSync(fixturesDir)) return [];
  const out = [];
  for (const tool of fs.readdirSync(fixturesDir).sort()) {
    const file = path.join(fixturesDir, tool, 'goldens.json');
    if (!fs.existsSync(file)) continue;
    const j = JSON.parse(fs.readFileSync(file, 'utf8'));
    for (const key of ['runs', 'commits']) {
      if (!Array.isArray(j[key]) || !j[key].every(x => typeof x === 'string' && x)) {
        throw new Error(`${file}: "${key}" must be an array of non-empty strings (use [] for none)`);
      }
    }
    out.push({ file, runs: j.runs, commits: j.commits });
  }
  return out;
}
