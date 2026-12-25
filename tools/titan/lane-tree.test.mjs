// tools/titan/lane-tree.test.mjs — a lane's own work tree, built by copy.
// The script copies from the tree it sits in, so each case puts a copy of it
// in a throwaway git repository with the untracked things a real tree has.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync, spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const SH = path.join(path.dirname(fileURLToPath(import.meta.url)), 'lane-tree.sh');

function fixture(t) {
  const root = fs.realpathSync(fs.mkdtempSync(path.join(os.tmpdir(), 'lane-')));
  t.after(() => fs.rmSync(root, { recursive: true, force: true }));
  const repo = path.join(root, 'repo');
  const put = (rel, body) => { fs.mkdirSync(path.dirname(path.join(repo, rel)), { recursive: true }); fs.writeFileSync(path.join(repo, rel), body); };
  put('tools/titan/lane-tree.sh', fs.readFileSync(SH));
  put('.gitignore', 'node_modules/\nbuild/\ntools/wpt/\nlocal.properties\ntools/titan/wpt-buckets.json\n');
  const git = (...a) => execFileSync('git', ['-C', repo, '-c', 'user.name=t', '-c', 'user.email=t@t.test', ...a], { encoding: 'utf8' });
  git('init', '-q');
  git('add', '-A');
  git('commit', '-qm', 'base');
  // Untracked, as in a real tree: a module with a relative link, refs, buckets.
  put('node_modules/pkg/index.js', 'x\n');
  put('node_modules/.vite-cache/a', 'x\n');
  fs.symlinkSync('pkg', path.join(repo, 'node_modules', 'alias'));
  put('tools/wpt/refs/r.png', 'ref\n');
  put('tools/titan/wpt-buckets.json', '{}\n');
  const env = { ...process.env };
  delete env.TITAN_LANE_DIR; delete env.TITAN_LANE_PREFIX;
  const run = (args, more = {}) => spawnSync('bash', [path.join(repo, 'tools/titan/lane-tree.sh'), ...args], { env: { ...env, ...more }, encoding: 'utf8' });
  return { root, repo, git, run };
}

test('creates the tree on its own branch, copied not linked, and returns it again', (t) => {
  const { root, git, run } = fixture(t);
  const trees = path.join(root, 'trees');
  const first = run(['L1', 'HEAD', '--dir', trees, '--prefix', 'batch']);
  assert.equal(first.status, 0, first.stderr);
  const w = path.join(trees, 'L1');
  assert.equal(first.stdout.trim(), w);
  assert.match(git('branch', '--list', 'batch/L1'), /batch\/L1/);
  for (const rel of ['node_modules', 'tools/wpt']) assert.equal(fs.lstatSync(path.join(w, rel)).isSymbolicLink(), false, `${rel} is a link`);
  assert.equal(fs.readFileSync(path.join(w, 'tools/wpt/refs/r.png'), 'utf8'), 'ref\n');
  assert.equal(fs.existsSync(path.join(w, 'tools/titan/wpt-buckets.json')), true);
  // The relative link inside node_modules resolves inside the new tree.
  assert.equal(fs.realpathSync(path.join(w, 'node_modules/alias')), path.join(w, 'node_modules/pkg'));
  assert.equal(fs.existsSync(path.join(w, 'node_modules/.vite-cache')), false);
  assert.equal(execFileSync('git', ['-C', w, 'status', '--porcelain'], { encoding: 'utf8' }), '');
  // Second call, this time through the environment: same path, nothing redone.
  const again = run(['L1', 'HEAD'], { TITAN_LANE_DIR: trees, TITAN_LANE_PREFIX: 'batch' });
  assert.equal(again.stdout.trim(), w);
});

test('refuses without a folder or a prefix, and a lane name that is a path', (t) => {
  const { root, run } = fixture(t);
  const d = path.join(root, 'trees');
  for (const args of [['L1', 'HEAD'], ['L1', 'HEAD', '--dir', d], ['L1', 'HEAD', '--prefix', 'p'], ['../L1', 'HEAD', '--dir', d, '--prefix', 'p'], ['L1', '--dir', d, '--prefix', 'p']]) {
    assert.equal(run(args).status, 2, args.join(' '));
  }
  assert.equal(fs.existsSync(path.join(d, 'L1')), false);
});
