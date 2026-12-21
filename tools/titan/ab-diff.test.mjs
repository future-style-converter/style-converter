// tools/titan/ab-diff.test.mjs — pins for the shared A/B read-out (ab-diff.mjs).
//
// What is pinned, and why:
//   - the comparison rules on synthetic run dirs whose answer is known by
//     construction: flip vs mover vs within-threshold (Δ rounded to 4 places
//     BEFORE the threshold test), cells only one arm scored, a section the
//     include run lacks, the platform filter, and the order (flips first,
//     then |Δ| descending, ties in walk order);
//   - the CLI contract: usage errors exit 2, and the main guard works through
//     a symlink (a bare argv[1] test would exit 0 having printed nothing);
//   - the committed refusal record (wave55-gate/final/ab-drop-L6-U2.refused
//     .txt) byte for byte — CI;
//   - DIFFERENTIAL against the frozen wave-52 copy (run from a scratch mirror,
//     never in place) on synthetic runs — CI — and on two local gate runs,
//     whose frozen output is also vendored under fixtures/ab/ — local;
//   - forward use: no wave literal in the tool, and an end-to-end read-out
//     for runs of a wave that does not exist.
// Run ids and arguments of the goldens come from fixtures/ab/goldens.json.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { abDiff, formatAbDiff, parseArgs, main, USAGE } from './ab-diff.mjs';
import { loadRun } from './score-gate.mjs';
import { TITAN_DIR, REPO_ROOT, UsageError, sha256File } from './gate-common.mjs';
import { localRunOrSkip } from './gate-testkit.mjs';

const TOOL = path.join(TITAN_DIR, 'ab-diff.mjs');
const GOLDENS_FILE = path.join(TITAN_DIR, 'fixtures', 'ab', 'goldens.json');
const G = JSON.parse(fs.readFileSync(GOLDENS_FILE, 'utf8'));
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'ab-diff-'));

// A run dir from a compact table: { [section]: { [test]: { web: [ssim, pass], … } } }.
// Only what loadRun reads is written (manifest.json per section).
function makeRun(root, name, table) {
  for (const [sec, tests] of Object.entries(table)) {
    const sdir = path.join(root, name, 'sections', sec);
    fs.mkdirSync(sdir, { recursive: true });
    const results = {};
    for (const [t, per] of Object.entries(tests)) {
      const diffs = {};
      for (const [platform, [ssim, pass, excluded]] of Object.entries(per)) {
        diffs[`${platform}-ref`] = excluded ? { ssim, wptPass: pass, scoreExcluded: true } : { ssim, wptPass: pass };
      }
      results[`css/${sec}/${t}.html`] = { browserRef: { diffs } };
    }
    fs.writeFileSync(path.join(sdir, 'manifest.json'), JSON.stringify({ wpt: { results } }));
  }
  return path.join(root, name);
}

// The synthetic pair every rule below reads (exclude = arm, include = gate).
const EXCL = makeRun(tmp, 'arm', {
  'sec-a': {
    t1: { web: [0.90, false], ios: [0.97, true], android: [0.95, true] },   // web flips f→P, ios flips P→f
    t2: { web: [0.950, true], ios: [0.950, true], android: [0.950, true] }, // movers of different sizes
    t3: { web: [0.80, false] },                                              // only in exclude (web); include adds ios
    t4: { web: [0.9, true], ios: [0.9, true, true] },                        // ios excluded here: unscored
  },
  'sec-b': { u1: { android: [0.5, false] } },                                // the include run lacks sec-b
});
const INCL = makeRun(tmp, 'gate', {
  'sec-a': {
    t1: { web: [0.97, true], ios: [0.96, false], android: [0.9519, true] },  // android +0.0019: within 0.002
    t2: { web: [0.952, true], ios: [0.900, true], android: [0.95199999, true] }, // web +0.002 (mover), ios −0.05 (larger than a flip), android rounds to +0.002
    t3: { ios: [0.99, true] },
    t4: { web: [0.9, true], ios: [0.95, true] },
  },
  'sec-c': { v1: { web: [0.5, false] } },                                    // only include has sec-c: never walked
});

function readout(argv) {
  const o = parseArgs(argv);
  return formatAbDiff(abDiff(loadRun(EXCL), loadRun(INCL), o), o);
}

test('rules: flips first, then |Δ| descending; the threshold reads the 4-place Δ; one-sided cells are rows', () => {
  const r = abDiff(loadRun(EXCL), loadRun(INCL), { threshold: 0.002, platforms: ['web', 'ios', 'android'] });
  const got = r.rows.map(x => `${x.kind}|${x.platform}|${x.test.split('/').pop()}|${x.delta}`);
  assert.deepEqual(got, [
    'flip f→P|web|t1.html|0.07',      // flips first, larger |Δ| first (0.07 > 0.01)
    'flip P→f|ios|t1.html|-0.01',     // a flip of 0.01 still precedes the 0.05 mover
    'mover|ios|t2.html|-0.05',
    'mover|web|t2.html|0.002',        // exactly the threshold is a mover
    'mover|android|t2.html|0.002',    // 0.00199999 rounds to 0.002 first; tie keeps walk order (web before android)
    'only-exclude|web|t3.html|0',
    'only-include|ios|t3.html|0',
    'only-include|ios|t4.html|0',     // scoreExcluded in the arm = unscored there
  ]);
  assert.equal(r.compared, 10, 'every union cell on a requested platform is compared');
  assert.equal(r.identical, 2, 't1 android (+0.0019) and t4 web (0) are within the threshold');
  assert.deepEqual(r.absent, ['sec-b']);
  assert.deepEqual(r.sections, ['sec-a', 'sec-b'], 'sections are the exclude run\'s, in order');
});

test('report: absent-section lines before the header, then header, count line and padded rows', () => {
  const lines = readout(['arm', 'gate', '--platforms', 'web,android']);
  assert.equal(lines[0], 'section sec-b: absent from gate — not compared');
  assert.equal(lines[1], 'A/B  exclude=arm  include=gate  sections=sec-a,sec-b  platforms=web,android');
  assert.equal(lines[2], 'compared 6 cells: 4 differ (flip, or |Δ| ≥ 0.002), 2 within threshold');
  assert.equal(lines[3], '  flip f→P     web      f 0.9     → P 0.97    Δ+0.07  css/sec-a/t1.html');
  assert.equal(lines[6], '  only-exclude web      f 0.8     → —         Δ+0  css/sec-a/t3.html');
  assert.equal(lines.length, 7, 'the platform filter drops every ios cell');
});

test('parseArgs: no plan flags, no value-less or unknown flags, a numeric threshold, exactly two runs', () => {
  const bad = [
    ['a', 'b', '--wave', '55'], ['a', 'b', '--exp', 'x.json'], ['a', 'b', '--threshold'],
    ['a', 'b', '--platforms', '--threshold', '1'], ['a', 'b', '--bogus'], ['a', 'b', '--threshold', 'x'],
    ['a', 'b', '--threshold', ''], ['a'], ['a', 'b', 'c'], ['a', 'b', '--only-runs-root'],
  ];
  for (const argv of bad) assert.throws(() => parseArgs(argv), UsageError, argv.join(' '));
  for (const f of ['--wave', '--exp']) assert.throws(() => parseArgs(['a', 'b', f, 'x']), /reads no plan/, `${f} is refused as a plan flag, not as an unknown one`);
  // Under --only-runs-root a run is one name inside --runs-root (verify N2), on either side; without the flag a path is fine.
  for (const [x, y] of [['a/b', 'c'], ['a', '/abs/run'], ['..', 'c'], ['a', '.']]) {
    assert.throws(() => parseArgs([x, y, '--runs-root', 'r', '--only-runs-root']), /is not a run id/, `${x} ${y}`);
    assert.doesNotThrow(() => parseArgs([x, y, '--runs-root', 'r']), `${x} ${y} without --only-runs-root`);
  }
  assert.doesNotThrow(() => parseArgs(['wave97-ab-x.1', 'wave97-final', '--runs-root', 'r', '--only-runs-root']));
  const o = parseArgs(['x', 'y']);
  assert.deepEqual([o.threshold, o.platforms], [0.002, ['web', 'ios', 'android']], 'the frozen defaults');
});

test('CLI through a symlink with no arguments: exit 2 and the usage line (the realpath main guard)', () => {
  const link = path.join(tmp, 'ab-diff-link.mjs');
  fs.symlinkSync(TOOL, link);
  const r = spawnSync(process.execPath, [link], { encoding: 'utf8', cwd: tmp });
  assert.equal(r.status, 2);
  assert.ok(r.stderr.startsWith(`${USAGE}\n  REFUSED — `), r.stderr);
  assert.equal(r.stdout, '');
});

test('committed record: the refusal for a missing arm run is byte-identical (wave55-gate/final/ab-drop-L6-U2.refused.txt)', () => {
  const record = path.join(REPO_ROOT, G.refusal.record);
  assert.ok(fs.existsSync(record), `committed record missing: ${G.refusal.record}`);
  // cwd = an empty temp dir so the id cannot resolve as a relative path; the
  // env runs root, when set, lacks arm runs by construction (they are pruned).
  const r = spawnSync(process.execPath, [TOOL, ...G.refusal.args], { encoding: 'utf8', cwd: tmp });
  assert.equal(r.status, G.refusal.exit);
  assert.equal(r.stderr, fs.readFileSync(record, 'utf8'));
  assert.equal(r.stdout, '');
});

// The frozen wave-52 copy, run as a COPY from a scratch mirror with the same
// relative layout (it imports ../../score-gate.mjs and writes only stdout).
function frozenMirror() {
  const m = fs.mkdtempSync(path.join(os.tmpdir(), 'ab-diff-mirror-'));
  const dst = path.join(m, G.frozen['ab-diff'].path);
  fs.mkdirSync(path.dirname(dst), { recursive: true });
  fs.copyFileSync(path.join(REPO_ROOT, G.frozen['ab-diff'].path), dst);
  fs.copyFileSync(path.join(TITAN_DIR, 'score-gate.mjs'), path.join(m, 'tools', 'titan', 'score-gate.mjs'));
  return { m, script: dst };
}

test('DIFFERENTIAL (CI): frozen wave52-gate/ab-diff.mjs and the shared tool agree byte for byte on synthetic runs', () => {
  const { script } = frozenMirror();
  const cases = [
    [EXCL, INCL],
    [EXCL, INCL, '--threshold', '0.01', '--platforms', 'ios,android'],
    [INCL, EXCL, '--threshold', '0'],
    [EXCL, path.join(tmp, 'no-such-run')],          // the include-side refusal
  ];
  for (const args of cases) {
    const f = spawnSync(process.execPath, [script, ...args], { encoding: 'utf8', cwd: tmp });
    const s = spawnSync(process.execPath, [TOOL, ...args], { encoding: 'utf8', cwd: tmp });
    assert.deepEqual([s.status, s.stdout, s.stderr], [f.status, f.stdout, f.stderr], args.join(' '));
  }
});

for (const d of G.differentials) {
  test(`DIFFERENTIAL (local runs): ${d.name} — frozen copy, shared tool and the vendored frozen output agree`, (t) => {
    const source = 'tools/titan/fixtures/ab/goldens.json';
    for (const id of G.runs) if (!localRunOrSkip(t, id, { source })) return;
    const vendored = path.join(REPO_ROOT, d.frozenOutput);
    assert.equal(sha256File(vendored), d.sha256, 'the vendored frozen output is the one recorded');
    const { m, script } = frozenMirror();
    // The frozen copy sees runs only under <mirror>/tools/titan/runs: link the
    // root that holds them (a link inside the mirror; never in this tree).
    const runsRoot = path.dirname(localRunOrSkip(t, G.runs[0], { source }));
    fs.symlinkSync(runsRoot, path.join(m, 'tools', 'titan', 'runs'));
    const f = spawnSync(process.execPath, [script, ...d.args], { encoding: 'utf8', cwd: tmp });
    const s = spawnSync(process.execPath, [TOOL, ...d.args, '--runs-root', runsRoot], { encoding: 'utf8', cwd: tmp });
    assert.equal(f.status, 0, f.stderr);
    assert.equal(s.status, 0, s.stderr);
    assert.equal(s.stdout, f.stdout, 'shared == frozen');
    assert.equal(s.stdout, fs.readFileSync(vendored, 'utf8'), 'shared == vendored frozen output');
  });
}

// Skeptic S4: three wrong answers the frozen copy gives (no record pins them,
// so they are fixed here rather than kept for byte identity).
test('inherited defects fixed: a test name with "|" is compared; a corrupt manifest and a run with no section exit 2', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'ab-diff-s4-'));
  const raw = (name, body) => {
    const d = path.join(root, name, 'sections', 's');
    fs.mkdirSync(d, { recursive: true });
    fs.writeFileSync(path.join(d, 'manifest.json'), body);
  };
  const cell = (ssim, pass) => JSON.stringify({ wpt: { results: { 'x|y.html': { browserRef: { diffs: { 'web-ref': { ssim, wptPass: pass } } } } } } });
  raw('pa', cell(0.9, true));
  raw('pb', cell(0.1, false));
  raw('bad', '{not json');
  fs.mkdirSync(path.join(root, 'empty', 'sections'), { recursive: true });
  const run = argv => { let out = '', err = ''; const rc = main([...argv, '--runs-root', root], { env: {}, out: s => { out += s; }, err: s => { err += s; } }); return { rc, out, err }; };
  const a = run(['pa', 'pb']);
  assert.equal(a.rc, 0, a.err);
  assert.match(a.out, /^compared 1 cells: 1 differ/m, 'the "|" cell is compared');
  assert.ok(a.out.includes('  flip P→f     web      P 0.9     → f 0.1     Δ-0.8  x|y.html\n'), a.out);
  for (const [argv, want] of [[['empty', 'pb'], 'no section in the run dir for empty\n'], [['pa', 'empty'], 'no section in the run dir for empty\n']]) {
    const r = run(argv);
    assert.deepEqual([r.rc, r.out, r.err], [2, '', want], argv.join(' '));
  }
  const b = run(['bad', 'pb']);
  assert.equal(b.rc, 2);
  assert.equal(b.out, '');
  assert.match(b.err, /^cannot read run bad: .*JSON/, b.err);
});

test('forward use: no wave literal in the tool; a wave that does not exist reads out end to end via --runs-root and the env', () => {
  const code = fs.readFileSync(TOOL, 'utf8').split('\n').filter(l => !l.trim().startsWith('//'));
  assert.deepEqual(code.filter(l => /wave[0-9]{2}/.test(l)), [], 'wave literal outside comments');
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'ab-diff-fwd-'));
  const w = `wave${G.abArms.forwardWave}`;
  const arm = `${w}-ab-drop-X`, gate = `${w}-final`;
  fs.cpSync(EXCL, path.join(root, arm), { recursive: true });
  fs.cpSync(INCL, path.join(root, gate), { recursive: true });
  const want = readout([arm, gate]).join('\n') + '\n';
  let out = '';
  assert.equal(main([arm, gate, '--runs-root', root], { env: {}, out: s => { out += s; } }), 0);
  assert.equal(out, want);
  assert.ok(out.includes(`A/B  exclude=${arm}  include=${gate}  `), 'ids echoed as typed');
  out = '';
  assert.equal(main([arm, gate], { env: { TITAN_RUNS_ROOT: root }, out: s => { out += s; } }), 0, 'the env root is a fallback');
  assert.equal(out, want);
  let err = '';
  assert.equal(main([arm, gate], { env: {}, err: s => { err += s; } }), 2);
  assert.equal(err, `no run dir for ${arm}\n`);
  // --only-runs-root (what ab-arms.sh passes; skeptic S1): the env root is NOT a fallback — a run of another tree is never read.
  const empty = fs.mkdtempSync(path.join(os.tmpdir(), 'ab-diff-only-'));
  err = ''; out = '';
  assert.equal(main([arm, gate, '--runs-root', empty, '--only-runs-root'], { env: { TITAN_RUNS_ROOT: root }, out: s => { out += s; }, err: s => { err += s; } }), 2);
  assert.deepEqual([out, err], ['', `no run dir for ${arm}\n`], 'the env runs root is ignored under --only-runs-root');
  fs.cpSync(path.join(root, arm), path.join(empty, arm), { recursive: true });
  err = '';
  assert.equal(main([arm, gate, '--runs-root', empty, '--only-runs-root'], { env: { TITAN_RUNS_ROOT: root }, err: s => { err += s; } }), 2);
  assert.equal(err, `no run dir for ${gate}\n`, 'the include run is looked up under --runs-root only, too');
  out = '';
  assert.equal(main([arm, gate, '--runs-root', root, '--only-runs-root'], { env: {}, out: s => { out += s; } }), 0);
  assert.equal(out, want, 'both runs under --runs-root: the same read-out');
  // Verify N1: nor the runs/ of the tree holding the reader, nor a same-named dir in the cwd. A COPY of the tool (with the
  // gate-common and score-gate it imports, so its own-tree runs root is <copy>/tools/titan/runs) holds both runs there,
  // and the cwd holds both too; the positive control shows the copy WOULD find them without the flag.
  const x = fs.mkdtempSync(path.join(os.tmpdir(), 'ab-diff-own-'));
  const xt = path.join(x, 'tools', 'titan');
  fs.mkdirSync(path.join(xt, 'runs'), { recursive: true });
  for (const f of ['ab-diff.mjs', 'gate-common.mjs', 'score-gate.mjs']) fs.copyFileSync(path.join(TITAN_DIR, f), path.join(xt, f));
  // The one candidate is the absolute <runs-root>/<id>; a root joined in front of it (path.join(root, abs) = root + abs) is
  // planted too, under the own-tree root and under $TITAN_RUNS_ROOT, so a lookup that still consults either root is caught.
  const none = path.join(x, 'none'), envRoot = path.join(x, 'env-root');
  for (const id of [arm, gate]) {
    for (const d of [path.join(xt, 'runs'), x, path.join(xt, 'runs', none), path.join(envRoot, none)]) {
      fs.cpSync(path.join(root, id), path.join(d, id), { recursive: true });
    }
  }
  const env = { ...process.env, TITAN_RUNS_ROOT: envRoot };
  const own = spawnSync(process.execPath, [path.join(xt, 'ab-diff.mjs'), arm, gate, '--runs-root', none, '--only-runs-root'], { encoding: 'utf8', cwd: x, env });
  assert.deepEqual([own.status, own.stdout, own.stderr], [2, '', `no run dir for ${arm}\n`], 'own-tree runs/, $TITAN_RUNS_ROOT and cwd are not fallbacks');
  delete env.TITAN_RUNS_ROOT;
  const ctl = spawnSync(process.execPath, [path.join(xt, 'ab-diff.mjs'), arm, gate], { encoding: 'utf8', cwd: tmp, env });
  assert.deepEqual([ctl.status, ctl.stdout], [0, want], 'control: without --only-runs-root the copy reads its own runs/');
});
