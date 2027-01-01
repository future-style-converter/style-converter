// tools/titan/mac-replay.test.mjs — the parts of the Mac replay that need no Mac:
// argument handling, staging, and the steps copied from the harness app.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { indexRun, parseArgs, readStems } from './mac-replay-stage.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const TREE = path.join(HERE, '..', '..');
const SH = path.join(HERE, 'mac-replay.sh');
// The campaign-like test environment copies the tooling folders without apps/ (GATE-TOOLKIT section (f)).
const skip = fs.existsSync(path.join(TREE, 'apps/ios-harness')) ? false : 'this copy of the tools has no apps/ios-harness';

// A run with two documents, a newer copy of one of them, and one font in a tiny test-source folder.
function setup(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'mac-replay-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  const write = (p, text) => { const f = path.join(dir, p); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, text); return f; };
  const doc = (name, more = {}) => JSON.stringify({ components: [{ id: name, name, properties: [] }], ...more });
  write('run/sections/css-a/per-test-ir/wpt__css-a__one.json', doc('old'));
  write('run/sections/css-a/per-test-ir/wpt__css-a__two.json', doc('two', { fontFaces: [{ family: 'F', src: 'fonts/no-such.ttf' }] }));
  write('run/sections/css-a/out/wpt__css-a__stray.json', doc('stray'));
  write('probe/css-a/per-test-ir/wpt__css-a__one.json', doc('new'));
  fs.mkdirSync(path.join(dir, 'wpt'));
  // The queue stand-in prints what it was asked to run and fails, so nothing is ever built or drawn here.
  const stub = write('queue.sh', 'echo QUEUED "$@"; exit 9\n');
  const env = { ...process.env, MAC_REPLAY_QUEUE: `bash ${stub}` };
  return { dir, write, run: (...a) => spawnSync('bash', [SH, ...a], { env, encoding: 'utf8', timeout: 30000 }) };
}

test('a wrong call is refused with exit 2 before anything is built', { skip }, (t) => {
  const { dir, run } = setup(t);
  const out = path.join(dir, 'out'); const good = path.join(dir, 'run');
  for (const args of [[], [TREE, out, 'ALL'], [TREE, out, 'ALL', '--run'], [TREE, out, 'ALL', '--nope', 'x'],
    [dir, out, 'ALL', '--run', good], [TREE, out, 'ALL', '--run', dir], [TREE, out, path.join(dir, 'none.txt'), '--run', good],
    [TREE, out, 'ALL', '--run', good, '--ir', path.join(dir, 'none')]]) {
    const r = run(...args);
    assert.equal(r.status, 2, `${args.join(' ')}\n${r.stderr}`);
    assert.doesNotMatch(r.stdout, /QUEUED/);
  }
});

test('ALL stages every document, the newer copy wins, a missing asset is named, the build goes through the queue and its failure is exit 3', { skip }, (t) => {
  const { dir, run } = setup(t);
  const out = path.join(dir, 'out');
  const r = run(TREE, out, 'ALL', '--run', path.join(dir, 'run'), '--ir', path.join(dir, 'probe'),
    '--wpt-dir', path.join(dir, 'wpt'), '--build', path.join(dir, 'build'));
  assert.equal(r.status, 3, r.stderr);
  assert.equal(fs.readFileSync(path.join(out, 'stage/stems.txt'), 'utf8'), 'wpt__css-a__one\nwpt__css-a__two\n');
  assert.match(fs.readFileSync(path.join(out, 'stage/docs/wpt__css-a__one.json'), 'utf8'), /"new"/);
  assert.match(r.stderr, /wpt__css-a__two: ASSET MISSING \(fonts\): fonts\/no-such\.ttf/);
  assert.match(r.stdout, /QUEUED xcode bash .*mac-replay\.sh --locked/);
});

test('a stem without a document is named and the others are staged', { skip }, (t) => {
  const { dir, write, run } = setup(t);
  const stems = write('stems.txt', '# mine\nwpt__css-a__one\nwpt__css-a__gone\n');
  const r = run(TREE, path.join(dir, 'out'), stems, '--run', path.join(dir, 'run'), '--wpt-dir', path.join(dir, 'wpt'), '--build', path.join(dir, 'build'));
  assert.match(r.stderr, /wpt__css-a__gone: NO DOCUMENT/);
  assert.match(r.stdout, /1 document\(s\) staged/);
});

// Review wave 58: `cp -cR new old.part` copies INTO a folder an interrupted run left, and that was kept as built.
test('a half made copy of the products is not kept', { skip: skip || (process.platform === 'darwin' ? false : 'cp -c is a Mac option') }, (t) => {
  const { dir, write } = setup(t);
  // Stands for xcodebuild: it "builds" one file.
  const bin = path.dirname(write('bin/xcodebuild', `#!/bin/bash
while [ $# -gt 0 ]; do [ "$1" = -derivedDataPath ] && D="$2"; shift; done
mkdir -p "$D/Build/Products/Debug-maccatalyst" && echo new > "$D/Build/Products/Debug-maccatalyst/bundle"
`));
  fs.chmodSync(path.join(bin, 'xcodebuild'), 0o755);
  const kept = path.join(dir, 'build/kept');
  const build = () => {
    fs.mkdirSync(path.join(dir, 'out/stage'), { recursive: true });
    const r = spawnSync('bash', [SH, '--locked', TREE, path.join(dir, 'out'), 'ALL', '--run', path.join(dir, 'run'), '--build', path.join(dir, 'build')],
      { env: { ...process.env, PATH: `${bin}:${process.env.PATH}` }, encoding: 'utf8', timeout: 60000 });
    assert.equal(r.status, 0, r.stderr);
    return fs.readdirSync(kept);
  };
  const [name, ...more] = build();
  assert.deepEqual(more, []);
  // The run that was stopped inside the first copy.
  fs.rmSync(path.join(kept, name), { recursive: true });
  write(`build/kept/${name}.part/half`, 'old');
  assert.deepEqual(build(), [name]);
  assert.deepEqual(fs.readdirSync(path.join(kept, name)), ['bundle']);
});

// Wave 63: the pictures of scrolled pages are drawn by the compositor; the test canvas is built without that file.
test('--view brings the page view, its photograph and the tree\'s screen into the package, a run without it takes them out', { skip: skip || (process.platform === 'darwin' ? false : 'cp -c is a Mac option') }, (t) => {
  const { dir, write } = setup(t);
  const bin = path.dirname(write('bin/xcodebuild', `#!/bin/bash
while [ $# -gt 0 ]; do [ "$1" = -derivedDataPath ] && D="$2"; shift; done
mkdir -p "$D/Build/Products/Debug-maccatalyst"
`));
  fs.chmodSync(path.join(bin, 'xcodebuild'), 0o755);
  const tests = path.join(dir, 'build/pkg/runtimes/swiftui/Tests/StyleConverterRuntimeTests');
  const packed = (...view) => {
    fs.mkdirSync(path.join(dir, 'out/stage'), { recursive: true });
    const r = spawnSync('bash', [SH, '--locked', TREE, path.join(dir, 'out'), 'ALL', '--run', path.join(dir, 'run'), '--build', path.join(dir, 'build'), ...view],
      { env: { ...process.env, PATH: `${bin}:${process.env.PATH}` }, encoding: 'utf8', timeout: 60000 });
    assert.equal(r.status, 0, r.stderr);
    return fs.readdirSync(tests).filter((f) => f.endsWith('.swift')).sort();
  };
  assert.deepEqual(packed('--view', 'page,offset=name'), ['CompositorPhoto.swift', 'MacReplayTests.swift', 'PageViewReplayTests.swift', 'StylePageScreen.swift']);
  assert.deepEqual(packed(), ['MacReplayTests.swift']);
});

test('parsing: options, stems and the run index', (t) => {
  const { dir } = setup(t);
  assert.throws(() => parseArgs(['--tree', 'a']), /--stage is required/);
  assert.throws(() => parseArgs(['--tree']), /needs a value/);
  assert.deepEqual(readStems('a\n\n# c\nb # why\na\n'), ['a', 'b']);
  assert.deepEqual([...indexRun(path.join(dir, 'run')).keys()], ['wpt__css-a__one', 'wpt__css-a__two']);
});

// The replay repeats the body of captureComposedDocument (calling it would empty Documents/test_screenshots
// on the user's Mac). If the harness changes how it draws, this fails and the replay must follow.
test('the replay draws with the same view and the same call as the harness', { skip }, () => {
  const squeeze = (s) => s.replace(/\s+/g, ' ');
  const harness = fs.readFileSync(path.join(TREE, 'apps/ios-harness/StyleConverterTest/Screenshot/ScreenshotCaptureView.swift'), 'utf8');
  const replay = squeeze(fs.readFileSync(path.join(HERE, 'mac-replay/MacReplayTests.swift'), 'utf8'));
  const body = squeeze(harness.split('func captureComposedDocument')[1].split('\n}')[0].replace(/^\s*\/\/.*$/gm, ''));
  const drawing = body.slice(body.indexOf('let canvas ='), body.indexOf('ScreenshotManager.saveComposed'));
  const [view, call] = drawing.split(' if let image = ');
  assert.ok(view.includes('ComposedCaptureCanvas(document: document)'));
  assert.ok(replay.includes(view.trim()), `not in the replay: ${view}`);
  assert.ok(replay.includes(call.replace(/\{\s*$/, '').trim()), `not in the replay: ${call}`);
});
