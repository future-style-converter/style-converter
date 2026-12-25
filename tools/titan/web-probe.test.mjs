// tools/titan/web-probe.test.mjs — the narrowed web-only run of a lane tree.
// A throwaway tree holds copies of web-probe.sh and build-queue.sh and a stub
// section-runner that records the bucket list it saw: no browser, no gradle.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync, spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const BUCKETS = { buckets: { A: ['css/sec-a/one.html', 'css/sec-a/two.html', 'css/sec-b/three.html'] } };
// The stub: saves what bucket A held, writes a manifest, fails for sec-b when told to.
const STUB = `#!/bin/bash
sec="$1"; run="$4"; d="tools/titan/runs/$run/sections/$sec"; mkdir -p "$d"
cp tools/titan/wpt-buckets.json "$d/seen.json"
echo '{"wpt":{"results":{"'$sec'/t.html":{"browserRef":{"diffs":{"web-ref":{"wptPass":true,"ssim":0.99}}}}}}}' > "$d/manifest.json"
[ "$sec" != "\${FAIL_SECTION:-}" ]
`;

function fixture(t, { marker = true } = {}) {
  const w = fs.realpathSync(fs.mkdtempSync(path.join(os.tmpdir(), 'probe-')));
  t.after(() => fs.rmSync(w, { recursive: true, force: true }));
  const titan = path.join(w, 'tools', 'titan');
  fs.mkdirSync(titan, { recursive: true });
  for (const f of ['web-probe.sh', 'build-queue.sh']) fs.copyFileSync(path.join(HERE, f), path.join(titan, f));
  fs.writeFileSync(path.join(titan, 'section-runner.sh'), STUB);
  fs.writeFileSync(path.join(titan, 'wpt-buckets.json'), JSON.stringify(BUCKETS));
  execFileSync('git', ['-C', w, 'init', '-q']);
  // lane-tree.sh writes this mark; web-probe refuses a tree without it.
  if (marker) fs.writeFileSync(path.join(w, '.git', 'titan-lane'), '');
  const list = path.join(w, 'list.txt');
  fs.writeFileSync(list, 'css/sec-a/two.html\ncss/sec-b/three.html\n');
  const run = (more = {}) => spawnSync('bash', [path.join(titan, 'web-probe.sh'), w, 'probe1', list], {
    encoding: 'utf8', timeout: 20000,
    env: { ...process.env, TITAN_QUEUE_DIR: path.join(w, 'q'), TITAN_MIN_FREE_GB: '0', TITAN_GATE_PATTERN: `no-such-gate-${path.basename(w)}`, ...more },
  });
  const buckets = () => JSON.parse(fs.readFileSync(path.join(titan, 'wpt-buckets.json'), 'utf8'));
  return { w, titan, list, run, buckets };
}

test('runs each listed section on a narrowed bucket list, prints scores, restores the list', (t) => {
  const { titan, run, buckets } = fixture(t);
  const r = run();
  assert.equal(r.status, 0, r.stderr);
  assert.match(r.stdout, /sec-a rc=0\nsec-b rc=0/);
  assert.match(r.stdout, /sec-a\/t\.html web-ref PASS 0\.99/);
  const seen = JSON.parse(fs.readFileSync(path.join(titan, 'runs/probe1/sections/sec-a/seen.json'), 'utf8'));
  assert.deepEqual(seen.buckets.A, ['css/sec-a/two.html', 'css/sec-b/three.html']);
  assert.deepEqual(buckets(), BUCKETS);
});

test('a failing section is exit 1; a test outside bucket A is exit 2; the list is restored', (t) => {
  const { list, run, buckets } = fixture(t);
  assert.equal(run({ FAIL_SECTION: 'sec-b' }).status, 1);
  assert.deepEqual(buckets(), BUCKETS);
  fs.writeFileSync(list, 'css/sec-a/nope.html\n');
  const r = run();
  assert.equal(r.status, 2);
  assert.match(r.stderr, /not bucket-A tests: css\/sec-a\/nope\.html/);
  assert.deepEqual(buckets(), BUCKETS);
});

test('a list an earlier, killed probe left narrowed is restored first', (t) => {
  const { titan, list, run, buckets } = fixture(t);
  const file = path.join(titan, 'wpt-buckets.json');
  // What SIGKILL leaves behind: the narrowed list in place, the full one beside it.
  fs.renameSync(file, `${file}.full`);
  fs.writeFileSync(file, JSON.stringify({ buckets: { A: ['css/sec-a/two.html'] } }));
  fs.writeFileSync(list, 'css/sec-b/three.html\n');       // not on the narrowed list
  const r = run();
  assert.equal(r.status, 0, r.stderr);
  assert.match(r.stderr, /restoring the full list/);
  assert.deepEqual(buckets(), BUCKETS);
  // Nothing is left that the next probe would take for a leftover.
  assert.deepEqual(fs.readdirSync(titan).filter((f) => f.startsWith('wpt-buckets')), ['wpt-buckets.json']);
});

test('refuses a tree lane-tree did not make', (t) => {
  const { titan, run } = fixture(t, { marker: false });
  const r = run();
  assert.equal(r.status, 2);
  assert.match(r.stderr, /not a lane tree/);
  assert.equal(fs.existsSync(path.join(titan, 'runs')), false);
});
