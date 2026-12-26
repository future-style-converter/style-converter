// tools/titan/build-queue.test.mjs — the one-heavy-build-at-a-time queue.
// Every case uses its own lock folder and a gate pattern that matches nothing
// real, so a test never waits on (or blocks) the host's own queue or gate.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawn, spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const SH = path.join(path.dirname(fileURLToPath(import.meta.url)), 'build-queue.sh');

function setup(t, extra = {}) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'queue-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  const env = { ...process.env, TITAN_QUEUE_DIR: path.join(dir, 'q'), TITAN_MIN_FREE_GB: '0',
    TITAN_QUEUE_POLL: '0.05', TITAN_GATE_PATTERN: `no-such-gate-${path.basename(dir)}`, ...extra };
  return { dir, env, run: (...args) => spawnSync('bash', [SH, ...args], { env, encoding: 'utf8', timeout: 20000 }) };
}

// Start a queued job without waiting for it; resolves with its exit code.
const start = (env, ...args) => new Promise((done) => spawn('bash', [SH, ...args], { env, stdio: 'ignore' }).on('exit', done));

test('two jobs of one kind never overlap; the exit code is the command’s', async (t) => {
  const { dir, env, run } = setup(t);
  const log = path.join(dir, 'log');
  // Each job notes its start, waits, and notes its end.
  const job = `echo start >> "${log}"; sleep 0.4; echo end >> "${log}"`;
  assert.deepEqual(await Promise.all([start(env, 'gradle', 'bash', '-c', job), start(env, 'gradle', 'bash', '-c', job)]), [0, 0]);
  assert.equal(fs.readFileSync(log, 'utf8'), 'start\nend\nstart\nend\n');
  assert.equal(run('gradle', 'bash', '-c', 'exit 7').status, 7);
  assert.equal(fs.existsSync(path.join(env.TITAN_QUEUE_DIR, 'lock-gradle')), false, 'the lock is released after a failing job');
});

test('a lock whose owner is dead is taken over', (t) => {
  const { env, run } = setup(t);
  const dead = spawnSync('bash', ['-c', 'echo $$'], { encoding: 'utf8' }).stdout.trim();
  fs.mkdirSync(path.join(env.TITAN_QUEUE_DIR, 'lock-xcode'), { recursive: true });
  fs.writeFileSync(path.join(env.TITAN_QUEUE_DIR, 'lock-xcode', 'pid'), `${dead}\n`);
  const r = run('xcode', 'echo', 'built');
  assert.equal(r.status, 0, r.stderr);
  assert.equal(r.stdout, 'built\n');
});

test('it waits while a process matching the gate pattern runs', async (t) => {
  const marker = `queue-gate-${process.pid}-${Date.now()}`;
  const { dir, env } = setup(t, { TITAN_GATE_PATTERN: marker });
  // A stand-in for the gate driver: its command line carries the marker.
  const gate = spawn(process.execPath, ['-e', 'setTimeout(() => {}, 30000)', marker], { stdio: 'ignore' });
  t.after(() => gate.kill());
  const out = path.join(dir, 'ran');
  const job = start(env, 'gradle', 'touch', out);
  await new Promise((r) => setTimeout(r, 500));
  assert.equal(fs.existsSync(out), false, 'started during the gate');
  gate.kill();
  assert.equal(await job, 0);
  assert.equal(fs.existsSync(out), true);
});

test('refuses on too little disk (3) and on a bad call (2)', (t) => {
  const { run } = setup(t, { TITAN_MIN_FREE_GB: '99999999' });
  const low = run('gradle', 'echo', 'never');
  assert.equal(low.status, 3);
  assert.equal(low.stdout, '');
  assert.match(low.stderr, /refusing to build/);
  for (const bad of [[], ['gradle'], ['../x', 'echo']]) assert.equal(run(...bad).status, 2, JSON.stringify(bad));
});

test('waiters go in the order they came, past a ticket whose owner is dead', { timeout: 30000 }, async (t) => {
  const { dir, env } = setup(t);
  const log = path.join(dir, 'log');
  const wait = path.join(env.TITAN_QUEUE_DIR, 'wait-gradle');
  const dead = spawnSync('bash', ['-c', 'echo $$'], { encoding: 'utf8' }).stdout.trim();
  fs.mkdirSync(wait, { recursive: true });
  fs.writeFileSync(path.join(wait, `000000000000001-${dead.padStart(7, '0')}`), '');
  const jobs = [start(env, 'gradle', 'bash', '-c', 'sleep 1.5')];
  // Each next job starts once the one before it has its ticket, or the lock.
  const settled = (n) => new Promise((done) => {
    const look = () => (fs.existsSync(path.join(env.TITAN_QUEUE_DIR, 'lock-gradle', 'pid')) && fs.readdirSync(wait).length === n ? done() : setTimeout(look, 10));
    look();
  });
  await settled(0);
  for (let i = 1; i <= 5; i++) {
    jobs.push(start(env, 'gradle', 'bash', '-c', `echo ${i} >> "${log}"`));
    await settled(i);
  }
  await Promise.all(jobs);
  assert.equal(fs.readFileSync(log, 'utf8'), '1\n2\n3\n4\n5\n');
  assert.deepEqual(fs.readdirSync(wait), []);
});
