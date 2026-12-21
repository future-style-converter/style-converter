// tools/titan/watchlist-check.test.mjs — pins for the shared watchlist check.
//
// What is pinned, and why:
//   - the CLI shape (exit 2 + usage through a temp symlink, refusals for a
//     missing run / list, plan flags, a flag without its value);
//   - the report itself on a synthetic run where the answer is known by
//     construction (per-line hit counts, platform filter, distinct cells,
//     the UNMATCHED block and exit 1);
//   - DIFFERENTIAL (CI): the frozen wave-52 copy, run from a scratch mirror,
//     and this tool print the same bytes and exit the same on one synthetic
//     run — the guard that outlives the local run dirs;
//   - three local-run goldens: the committed wave-54 / wave-55 records,
//     byte for byte (run ids in fixtures/watchlist-check/goldens.json);
//   - forward use: a made-up wave's list and run, end to end, and no wave
//     literal in the tool's code.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { loadRun } from './score-gate.mjs';
import { TITAN_DIR, REPO_ROOT } from './gate-common.mjs';
import { localRunOrSkip } from './gate-testkit.mjs';
import { watchlistReport, watchSource, STDIN_NAMES, USAGE } from './watchlist-check.mjs';

const TOOL = path.join(TITAN_DIR, 'watchlist-check.mjs');
const FIX = path.join(TITAN_DIR, 'fixtures', 'watchlist-check');
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'watchlist-check-'));

// A run dir with one section per entry of `secs`: { [sec]: { [test]: { web|ios|android: [ssim, pass] } } }.
// Same manifest shape score-gate's loadRun reads (see score-gate.test.mjs).
function makeRun(root, name, secs) {
  for (const [sec, cells] of Object.entries(secs)) {
    const sdir = path.join(root, name, 'sections', sec);
    fs.mkdirSync(sdir, { recursive: true });
    fs.writeFileSync(path.join(sdir, 'tests.list'), Object.keys(cells).map(t => `css/${sec}/${t}.html`).join('\n') + '\n');
    const results = {};
    for (const [t, per] of Object.entries(cells)) {
      const diffs = {};
      for (const [plat, [ssim, pass]] of Object.entries(per)) diffs[`${plat}-ref`] = { ssim, wptPass: pass };
      results[`css/${sec}/${t}.html`] = { browserRef: { diffs } };
    }
    fs.writeFileSync(path.join(sdir, 'manifest.json'), JSON.stringify({ wpt: { results } }));
  }
  return path.join(root, name);
}

// Run the CLI (or another script) with an explicit env: the caller's
// TITAN_RUNS_ROOT never leaks into a synthetic test.
// A path made into a literal regexp piece (test-side only, fixed tmp paths).
const esc = p => p.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

function run(script, args, env = {}) {
  const r = spawnSync(process.execPath, [script, ...args], { encoding: 'utf8', env: { PATH: process.env.PATH, ...env } });
  return { code: r.status, out: r.stdout, err: r.stderr };
}

// One synthetic run shared by the unit tests: 2 sections, 3 tests, 3 platforms.
const RUN = makeRun(tmp, 'synth-run', {
  'css-a': {
    one: { web: [0.99, true], ios: [0.90, false], android: [0.97, true] },
    two: { web: [0.95, true], ios: [0.96, true] },
  },
  'css-b': { 'one-more': { android: [0.5, false] } },
});
const LIST = [
  '# a comment line is not a watch',
  'css-a/css/css-a/one.html ios',      // exactly one cell (platform filter)
  'css/css-a/one.html',                // three cells, no platform token
  '  css-a/css/css-a/two.html web  ',  // trimmed
  '',
  'one',                               // substring: one.html x3 and one-more.html x1
  'css-z/nothing.html android',        // unmatched
].join('\n');
const LISTFILE = path.join(tmp, 'list.txt');
fs.writeFileSync(LISTFILE, LIST + '\n');

test('CLI with no arguments, launched through a temp symlink: exit 2 and the usage line', () => {
  const link = path.join(tmp, 'link-watchlist-check.mjs');
  fs.symlinkSync(TOOL, link);
  const r = run(link, []);
  assert.equal(r.code, 2);
  assert.ok(r.err.startsWith(USAGE + '\n'), r.err);
  assert.match(r.err, /REFUSED — no run named/);
});

test('refusals exit 2 with one REFUSED line: plan flags, unknown flag, flag without value, bad list, missing or unreadable run', () => {
  // Unreadable inputs (S7/S8/N1): a corrupt manifest, a JSON-null manifest, a
  // `sections` that is a file, a list that is a directory, missing or
  // unreadable, an empty and a comment-only list. None may exit 1 (the
  // "unmatched" code) or print a stack: the tool has no per-shape guard, the
  // runMain catch-all reports each as ONE line naming the error.
  const bad = name => path.join(tmp, 'bad', name);
  fs.mkdirSync(path.join(bad('corrupt'), 'sections', 'css-a'), { recursive: true });
  fs.writeFileSync(path.join(bad('corrupt'), 'sections', 'css-a', 'manifest.json'), '{not json');
  fs.mkdirSync(path.join(bad('null'), 'sections', 'css-a'), { recursive: true });
  fs.writeFileSync(path.join(bad('null'), 'sections', 'css-a', 'manifest.json'), 'null');
  fs.mkdirSync(bad('secfile'), { recursive: true });
  fs.writeFileSync(path.join(bad('secfile'), 'sections'), 'not a dir\n');
  const emptyList = path.join(tmp, 'empty-list.txt'), commentList = path.join(tmp, 'comment-list.txt');
  fs.writeFileSync(emptyList, '');
  fs.writeFileSync(commentList, '# only a comment\n   \n  # indented comment\n');
  const noRead = path.join(tmp, 'noread-list.txt');
  fs.writeFileSync(noRead, 'css/css-a/one.html\n');
  fs.chmodSync(noRead, 0o000);
  const unreadable = [
    // The run dir is named in the line (verify2 M6): in a 30-section run the
    // reader must be able to tell which run's manifest was corrupt.
    [['--run', bad('corrupt'), '--watch', LISTFILE], new RegExp(`^REFUSED — could not finish: SyntaxError: run ${esc(bad('corrupt'))}: `)],
    [['--run', bad('null'), '--watch', LISTFILE], new RegExp(`^REFUSED — could not finish: TypeError: run ${esc(bad('null'))}: `)],
    // ONE message for `sections` that is a file (verify2 M8): requireRun
    // accepts the dir, the scandir fails, runMain reports it.
    [['--run', bad('secfile'), '--watch', LISTFILE], new RegExp(`^REFUSED — could not finish: Error: run ${esc(bad('secfile'))}: ENOTDIR`)],
    [['--run', RUN, '--watch', tmp], /^REFUSED — could not finish: Error: EISDIR/],
    [['--run', RUN, '--watch', path.join(tmp, 'absent.txt')], /^REFUSED — could not finish: Error: ENOENT[^\n]*absent\.txt/],
    [['--run', RUN, '--watch', emptyList], /REFUSED — watchlist has no watch line/],
    [['--run', RUN, '--watch', commentList], /REFUSED — watchlist has no watch line/],
  ];
  // root reads a mode-000 file, so that case only means something otherwise.
  if (process.getuid?.() !== 0) unreadable.push([['--run', RUN, '--watch', noRead], /^REFUSED — could not finish: Error: EACCES/]);
  for (const [args, re] of unreadable) {
    const r = run(TOOL, args);
    assert.equal(r.code, 2, `${args.join(' ')}: ${r.err}`);
    assert.equal(r.out, '', args.join(' '));
    assert.match(r.err, re, args.join(' '));
    assert.doesNotMatch(r.err, /\n {4}at /, `${args.join(' ')}: a stack trace`);
    if (!/no watch line/.test(r.err)) assert.equal(r.err.split('\n').filter(Boolean).length, 1, `${args.join(' ')}: one line`);
  }
  for (const args of [['--exp', 'x.json', '--run', RUN, '--watch', LISTFILE], ['--wave', '55', '--run', RUN, '--watch', LISTFILE],
    ['--movers', '0', '--run', RUN, '--watch', LISTFILE], ['--verbose', '--run', RUN, '--watch', LISTFILE], ['--run', '--watch', LISTFILE], ['--run', RUN, '--watch'],
    ['--run', RUN], ['--run', RUN, '--watch', LISTFILE, 'extra']]) {
    const r = run(TOOL, args);
    assert.equal(r.code, 2, `${args.join(' ')}: ${r.err}`);
    assert.equal(r.out, '', `${args.join(' ')} printed a report`);
    assert.match(r.err, /REFUSED — /, args.join(' '));
  }
  // An empty flag value is refused, never replaced by the env fallback
  // (verify2 M5); a repeated value flag is refused, never half-read (M4).
  const ok1 = path.join(tmp, 'ok-m5.txt');
  fs.writeFileSync(ok1, 'two.html\n');
  for (const [args, msg] of [
    [['--run', '', '--watch', ok1], '--run given an empty value'],
    [['--run', RUN, '--watch', ''], '--watch given an empty value'],
    [['--run', RUN, '--run', RUN, '--watch', ok1], '--run given more than once'],
    [['--run', RUN, '--watch', ok1, '--watch', ok1], '--watch given more than once'],
    [['--run', 'synth-run', '--watch', ok1, '--runs-root', tmp, '--runs-root', tmp], '--runs-root given more than once'],
  ]) {
    const r = run(TOOL, args, { RUN: RUN, WATCH: ok1 });
    assert.equal(r.code, 2, `${JSON.stringify(args)}: ${r.err}`);
    assert.equal(r.out, '', JSON.stringify(args));
    assert.equal(r.err, `${USAGE}\n  REFUSED — ${msg}\n`, JSON.stringify(args));
  }
  // A missing run names every root searched (requireRun wording; no record
  // pins the per-wave copy's bare line — S6).
  const r = run(TOOL, ['--run', 'no-such-run', '--watch', LISTFILE, '--runs-root', path.join(tmp, 'roots-here')]);
  assert.equal(r.code, 2);
  assert.ok(r.err.startsWith(USAGE + '\n'), r.err);
  assert.match(r.err, /REFUSED — no run dir with sections\/ for "no-such-run" \(tried it as a path, then under: [^)]*roots-here/);
});

test('report: hit counts per line, platform filter, distinct cells, UNMATCHED block', () => {
  const rep = watchlistReport(loadRun(RUN), LIST.split('\n'), 'synth-run');
  assert.deepEqual(rep.lines, [
    // scored: css-a one x3 + two x2, css-b one-more x1 = 6; 5 watch lines; distinct one(3)+two web(1)+one-more(1) = 5
    'watchlist-check  run=synth-run  scored-cells=6  watch-lines=5  matched-cells(distinct)=5',
    '  ok      1  css-a/css/css-a/one.html ios',
    '  ok      3  css/css-a/one.html',
    '  ok      1  css-a/css/css-a/two.html web',
    '  ok      4  one',
    '  UNMATCHED (1) — these attribute nothing at the gate:',
    '    css-z/nothing.html android',
  ]);
  assert.deepEqual(rep.unmatched, ['css-z/nothing.html android']);
});

test('CLI: exit 1 when a line is unmatched, 0 with "unmatched 0" when all match; header names the run dir basename', () => {
  let r = run(TOOL, ['--run', RUN, '--watch', LISTFILE]);
  assert.equal(r.code, 1);
  assert.match(r.out, /^watchlist-check {2}run=synth-run /);
  const ok = path.join(tmp, 'ok.txt');
  fs.writeFileSync(ok, 'css-a/css/css-a/two.html\n');
  r = run(TOOL, ['--run', RUN, '--watch', ok]);
  assert.equal(r.code, 0);
  assert.equal(r.out, 'watchlist-check  run=synth-run  scored-cells=6  watch-lines=1  matched-cells(distinct)=2\n  ok      2  css-a/css/css-a/two.html\n  unmatched 0\n');
  // A list on stdin gives the same bytes, whatever fd 0 is (verify N4,
  // verify2 X1). node's spawn({ input }) hands the child a SOCKET, which
  // Linux refuses to re-open through /dev/stdin (ENXIO) and macOS does not:
  // the stdin names read fd 0 itself, so all three spellings work on both.
  for (const name of ['/dev/stdin', '-', '/dev/fd/0']) {
    const p = spawnSync(process.execPath, [TOOL, '--run', RUN, '--watch', name],
      { encoding: 'utf8', input: 'css-a/css/css-a/two.html\n', env: { PATH: process.env.PATH } });
    assert.equal(p.status, 0, `${name} (socket): ${p.stderr}`);
    assert.equal(p.stdout, r.out, `${name} (socket)`);
  }
  // A real shell pipe (a FIFO) on /dev/stdin, and a process substitution
  // (a /dev/fd/<n> path, opened like a file): what a wave's shell does.
  // The script is a literal and holds no path; every value travels as an environment value (expanded as one word).
  for (const script of ['printf "%s\\n" "$T_LINE" | "$T_NODE" "$T_TOOL" --run "$T_RUN" --watch /dev/stdin',
    '"$T_NODE" "$T_TOOL" --run "$T_RUN" --watch <(printf "%s\\n" "$T_LINE")']) {
    const p = spawnSync('bash', ['-c', script],
      { encoding: 'utf8', env: { PATH: process.env.PATH, T_NODE: process.execPath, T_TOOL: TOOL, T_RUN: RUN, T_LINE: 'css-a/css/css-a/two.html' } });
    assert.equal(p.status, 0, `${script}: ${p.stderr}`);
    assert.equal(p.stdout, r.out, script);
  }
  // What the VERDICT depends on, over stdin too (verify3 G1): a several-line
  // list with one unmatched line, a list whose last line has no newline, and
  // a list longer than one read (> 64 KiB, the unmatched line LAST). Each is
  // pinned by file first (exit 1, the UNMATCHED line listed), then over
  // node's socket under the three stdin names and through a shell pipe under
  // two: same exit, same bytes. A stdin list never judged unmatched, a last
  // line dropped, or a stdin read cut at one buffer would each print a pass.
  const nonl = path.join(tmp, 'nonl-list.txt'), big = path.join(tmp, 'big-list.txt');
  fs.writeFileSync(nonl, 'css-a/css/css-a/two.html\ncss-z/nothing.html android');
  fs.writeFileSync(big, 'css/css-a/one.html\n'.repeat(4000) + 'css-z/nothing.html android\n');
  assert.ok(fs.statSync(big).size > 65536, 'the big list must be longer than one 64 KiB read');
  const UNM = '  UNMATCHED (1) — these attribute nothing at the gate:\n    css-z/nothing.html android\n';
  const byFile = new Map();
  for (const [f, want] of [
    [LISTFILE, out => out.endsWith(UNM) && /watch-lines=5 /.test(out)],
    [nonl, out => out === 'watchlist-check  run=synth-run  scored-cells=6  watch-lines=2  matched-cells(distinct)=2\n  ok      2  css-a/css/css-a/two.html\n' + UNM],
    [big, out => out.endsWith(UNM) && /watch-lines=4001 /.test(out)],
  ]) {
    const f1 = run(TOOL, ['--run', RUN, '--watch', f]);
    assert.equal(f1.code, 1, `${f} (file): ${f1.err}`);
    assert.ok(want(f1.out), `${f} (file): ${f1.out.slice(-300)}`);
    byFile.set(f, f1.out);
  }
  for (const [f, want] of byFile) {
    const text = fs.readFileSync(f, 'utf8');
    for (const name of STDIN_NAMES) {
      const p = spawnSync(process.execPath, [TOOL, '--run', RUN, '--watch', name],
        { encoding: 'utf8', input: text, env: { PATH: process.env.PATH } });
      assert.equal(p.status, 1, `${f} on ${name} (socket): ${p.stderr}`);
      assert.equal(p.stdout, want, `${f} on ${name} (socket)`);
    }
    for (const name of ['/dev/stdin', '-']) {
      const p = spawnSync('bash', ['-c', 'cat "$T_FILE" | "$T_NODE" "$T_TOOL" --run "$T_RUN" --watch "$T_NAME"'],
        { encoding: 'utf8', env: { PATH: process.env.PATH, T_NODE: process.execPath, T_TOOL: TOOL, T_RUN: RUN, T_FILE: f, T_NAME: name } });
      assert.equal(p.status, 1, `${f} on ${name} (pipe): ${p.stderr}`);
      assert.equal(p.stdout, want, `${f} on ${name} (pipe)`);
    }
  }
  // The verdict for MORE than one unmatched line, and for an unmatched line
  // with NO platform token (verify4 S-A): real wave lists have had many
  // unmatched lines, most of them bare paths. A verdict that fires only for
  // exactly one unmatched line, or that ignores token-less lines, would print
  // a pass on both lists below.
  const two = path.join(tmp, 'two-unmatched.txt'), bare = path.join(tmp, 'bare-unmatched.txt');
  fs.writeFileSync(two, 'css-a/css/css-a/two.html web\nzz-none/missing.html\ncss-z/nothing.html android\n');
  fs.writeFileSync(bare, 'css-a/css/css-a/two.html web\nzz-none/missing.html\n');
  const HEAD2 = 'watchlist-check  run=synth-run  scored-cells=6  watch-lines=';
  const OK2 = '  matched-cells(distinct)=1\n  ok      1  css-a/css/css-a/two.html web\n';
  for (const [f, want] of [
    [two, HEAD2 + '3' + OK2 + '  UNMATCHED (2) — these attribute nothing at the gate:\n    zz-none/missing.html\n    css-z/nothing.html android\n'],
    [bare, HEAD2 + '2' + OK2 + '  UNMATCHED (1) — these attribute nothing at the gate:\n    zz-none/missing.html\n'],
  ]) {
    const u = run(TOOL, ['--run', RUN, '--watch', f]);
    assert.equal(u.code, 1, `${f}: ${u.err}`);
    assert.equal(u.out, want, f);
  }
  // Which --watch values mean "stdin" (fd 0) and which stay paths.
  assert.deepEqual([...STDIN_NAMES], ['-', '/dev/stdin', '/dev/fd/0']);
  for (const n of STDIN_NAMES) assert.equal(watchSource(n), 0, n);
  for (const n of ['./-', '/dev/stdin/', '/dev/fd/3', 'list.txt', LISTFILE]) assert.equal(watchSource(n), n, n);
});

test('run lookup: an id under --runs-root, then $TITAN_RUNS_ROOT; RUN / WATCH env are fallbacks a flag overrides', () => {
  const ok = path.join(tmp, 'ok2.txt');
  fs.writeFileSync(ok, 'two.html\n');
  assert.equal(run(TOOL, ['--run', 'synth-run', '--watch', ok, '--runs-root', tmp]).code, 0);
  assert.equal(run(TOOL, ['--run', 'synth-run', '--watch', ok], { TITAN_RUNS_ROOT: tmp }).code, 0);
  assert.equal(run(TOOL, ['--run', 'synth-run', '--watch', ok]).code, 2, 'an id with no root must not resolve');
  assert.equal(run(TOOL, [], { RUN: RUN, WATCH: ok }).code, 0, 'env fallbacks');
  // The flag wins over the env: the env list would be unmatched (exit 1).
  assert.equal(run(TOOL, ['--watch', ok], { RUN: RUN, WATCH: LISTFILE }).code, 0);
  assert.equal(run(TOOL, ['--run', 'no-such-run'], { RUN: RUN, WATCH: ok }).code, 2);
});

test('DIFFERENTIAL (CI): the frozen wave-52 copy in a scratch mirror and this tool print the same bytes and exit the same', () => {
  // Scratch mirror (CONTRACT §2): the frozen copy imports ../../score-gate.mjs
  // from its own location, so both are COPIED (node resolves symlinks).
  const m = fs.mkdtempSync(path.join(os.tmpdir(), 'watchlist-mirror-'));
  const plan = path.join(m, 'tools', 'titan', 'results', 'wave52-plan');
  fs.mkdirSync(plan, { recursive: true });
  fs.copyFileSync(path.join(TITAN_DIR, 'results', 'wave52-plan', 'watchlist-check.mjs'), path.join(plan, 'watchlist-check.mjs'));
  fs.copyFileSync(path.join(TITAN_DIR, 'score-gate.mjs'), path.join(m, 'tools', 'titan', 'score-gate.mjs'));
  const ok = path.join(tmp, 'ok3.txt');
  fs.writeFileSync(ok, '# c\none\ncss-b\n');
  for (const list of [LISTFILE, ok]) {
    const frozen = run(path.join(plan, 'watchlist-check.mjs'), [], { RUN: RUN, WATCH: list });
    const shared = run(TOOL, ['--run', RUN, '--watch', list]);
    assert.ok(frozen.out.length > 0, 'the oracle printed nothing');
    assert.equal(shared.out, frozen.out, `stdout differs for ${path.basename(list)}`);
    assert.equal(shared.code, frozen.code, `exit differs for ${path.basename(list)}`);
  }
});

// The three committed records (local-run goldens). Run id, list and record
// path per row live in goldens.json "records"; expected bytes are the
// tracked record files, inputs are tracked lists or the pinned 746-line one.
function golden(t, i) {
  const g = GOLDENS.records[i];
  const dir = localRunOrSkip(t, g.run, { source: 'tools/titan/fixtures/watchlist-check/goldens.json' });
  if (!dir) return;
  const r = run(TOOL, ['--run', g.run, '--watch', path.join(REPO_ROOT, g.watch)], { TITAN_RUNS_ROOT: process.env.TITAN_RUNS_ROOT || '' });
  assert.equal(r.code, 0, r.err);
  assert.equal(r.out, fs.readFileSync(path.join(REPO_ROOT, g.record), 'utf8'), `${g.record} not reproduced byte for byte`);
}
test('IDENTICAL (local run): wave55-gate/watchlist-check.wave55-open.txt', t => golden(t, 0));
test('IDENTICAL (local run): wave54-gate/watchlist-check.wave54-final.txt', t => golden(t, 1));
test('IDENTICAL (local run): wave55-plan/watchlist-check.wave54-final.out.txt from the pinned 746-line list', t => golden(t, 2));

test('the pinned 746-line list is the wave-55 list minus exactly its three post-gate L6 lines', () => {
  const pinned = fs.readFileSync(path.join(FIX, 'wave55.watchlist-746.txt'), 'utf8').split('\n');
  const current = fs.readFileSync(path.join(TITAN_DIR, 'results', 'wave55-plan', 'watchlist.txt'), 'utf8').split('\n');
  const dropped = current.filter(l => !pinned.includes(l));
  assert.deepEqual(dropped, GOLDENS.pinnedListDerivation.droppedLines);
  assert.equal(pinned.filter(l => l.trim() && !l.startsWith('#')).length, 746);
  assert.equal(pinned.length + dropped.length, current.length, 'only those three lines may differ');
  // ORDER too (S4): the pinned file is the tracked list, in its order, with
  // the three lines removed — a swap would change the record's ok rows order.
  assert.deepEqual(pinned, current.filter(l => !dropped.includes(l)));
});

test('forward use: a made-up wave\'s list and run end to end; no wave literal in the tool\'s code', () => {
  const plan = path.join(tmp, 'tools', 'titan', 'results', 'wave97-plan');
  fs.mkdirSync(plan, { recursive: true });
  fs.writeFileSync(path.join(plan, 'watchlist.txt'), '# synthetic wave-97 list\ncss-b/css/css-b/one-more.html android\n');
  const dir = makeRun(tmp, 'synth-open', { 'css-b': { 'one-more': { android: [0.4, false] } } });
  const r = run(TOOL, ['--run', 'synth-open', '--runs-root', tmp, '--watch', path.join(plan, 'watchlist.txt')]);
  assert.equal(r.code, 0, r.err);
  assert.equal(r.out, `watchlist-check  run=${path.basename(dir)}  scored-cells=1  watch-lines=1  matched-cells(distinct)=1\n  ok      1  css-b/css/css-b/one-more.html android\n  unmatched 0\n`);
  // CONTRACT §0 item 5: a wave literal may appear on comment lines only.
  const code = fs.readFileSync(TOOL, 'utf8').split('\n').filter(l => !l.trim().startsWith('//') && !l.startsWith('#!'));
  assert.deepEqual(code.filter(l => /wave[0-9]{2}/.test(l)), []);
});
