// tools/titan/plan-prose.test.mjs — pins for the shared PLAN.md prose renderer (plan/plan-prose.py) and the structural
// expectations diff (plan/json-intended-diff.py).
//
// Why these tests: both tools replace per-wave copies that lived beside wave 55's plan. The proof that the shared copies
// behave like them is (a) wave 55's tracked PLAN.md re-rendering byte for byte from its tracked inputs (CI), (b) the frozen
// wave-55 scripts and the shared tools printing the same bytes on the same inputs, broken ones included (CI: the frozen
// copies are tracked and run from a mirror under os.tmpdir(), never in place), (c) three committed diff records reproduced
// from history (local-history tier: CI skips), and (d) a synthetic wave-97 plan that drives the renderer end to end
// without any wave-55 value. Every test is top-level and static: the "# tests" count is the same on every machine.
// Each test was shown able to fail (lane note, MUTATIONS).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, REPO_ROOT } from './gate-common.mjs';
import { pythonOrSkip, gitCommitOrSkip } from './gate-testkit.mjs';

const PROSE = path.join(TITAN_DIR, 'plan', 'plan-prose.py');
const JDIFF = path.join(TITAN_DIR, 'plan', 'json-intended-diff.py');
// A JSON nested 100000 deep: the catch-all's one line where the interpreter raises RecursionError, or the tool's own
// type refusal where the interpreter parses it (see the two cases that use these). The whole stderr must be one of them.
const CATCH_ALL_DEEP = String.raw`REFUSED — could not finish: RecursionError: [^\n]*\(exit 2; TITAN_DEBUG=1 prints the stack\)\n`;
const DEEP_PROSE = new RegExp(`^(?:${CATCH_ALL_DEEP}|usage: plan-prose\\.py [^\\n]*\\n {2}REFUSED — plan must be a JSON dict: [^\\n]*deep\\.json\\n)$`);
const DEEP_JDIFF = new RegExp(`^(?:${CATCH_ALL_DEEP}|usage: json-intended-diff\\.py [^\\n]*\\n {2}REFUSED — before must be a JSON object: [^\\n]*deep\\.json\\n)$`);
const FIX = path.join(TITAN_DIR, 'fixtures', 'plan-prose');
const W55_REL = path.join('tools', 'titan', 'results', 'wave55-plan');          // the tracked wave-55 plan dir (history)
const W55 = path.join(REPO_ROOT, W55_REL);
const W55_PROSE = path.join(FIX, 'wave55.prose.json');
const INPUTS = ['expectations.json', 'plan-build.out.txt', 'landing-manifest.json', 'cells-wave54-final.json', 'PLAN.md'];
const GOLDENS = JSON.parse(fs.readFileSync(path.join(FIX, 'goldens.json'), 'utf8'));
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'plan-prose-'));
process.on('exit', () => fs.rmSync(tmp, { recursive: true, force: true }));   // ~14 MB of mirrors per run: never left behind

// Spawn a Python script by interpreter (never by exec bit), -B and no bytecode, so nothing lands in the tree. PYTHONUTF8=1
// because the frozen oracles read and print in the locale encoding; the shared tools force UTF-8 themselves (the locale
// test below runs them without it).
function py(interp, script, args, { cwd = REPO_ROOT, env = {} } = {}) {
  const r = spawnSync(interp, ['-B', script, ...args], { cwd, encoding: 'utf8', env: { ...process.env, PYTHONDONTWRITEBYTECODE: '1', PYTHONUTF8: '1', ...env }, maxBuffer: 64 << 20 });
  if (r.error) throw r.error;
  return { status: r.status, stdout: r.stdout, stderr: r.stderr };
}

// A Scratch mirror (CONTRACT §2): the frozen script and what it reads beside itself, copied under os.tmpdir() with the
// same relative layout, so running it can never touch the tracked copy.
function mirror(name, files, from = W55) {
  const dir = path.join(tmp, name, W55_REL);
  fs.mkdirSync(dir, { recursive: true });
  for (const f of files) fs.copyFileSync(path.join(from, f), path.join(dir, f));
  return dir;
}

// Every gen block name in a PLAN.md, in document order (data inside one test, never a test registration).
const blockNames = text => [...text.matchAll(/<!-- gen:([\w-]+) \(plan-prose\.py; do not edit by hand\) -->/g)].map(m => m[1]);

// ── plan-prose.py ────────────────────────────────────────────────────────────────────────────────────────────────────
test('plan-prose: launched through a symlink in os.tmpdir() with no arguments, exit 2 and the usage line', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const link = path.join(tmp, 'plan-prose-link.py');
  fs.symlinkSync(PROSE, link);
  const r = py(interp, link, [], { cwd: tmp });
  assert.equal(r.status, 2, r.stderr);
  assert.match(r.stderr, /^usage: plan-prose\.py \(--fill/);
  assert.match(r.stderr, /REFUSED — give exactly one of --fill, --check, --render NAME/);
});

test('golden (committed record): every gen block of wave 55 PLAN.md re-renders byte-identically (--fill --out == tracked PLAN.md)', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  for (const f of INPUTS) assert.ok(fs.existsSync(path.join(W55, f)), `tracked input missing: ${f}`);
  const out = path.join(tmp, 'w55-filled.md');
  const r = py(interp, PROSE, ['--fill', '--out', out, '--exp', path.join(W55_REL, 'expectations.json'), '--prose', W55_PROSE]);
  assert.equal(r.status, 0, r.stderr);
  assert.match(r.stdout, /^plan-prose --fill: 36 blocks rendered from expectations\.json sha256 77a06f6797d26ccc… into /);
  assert.ok(fs.readFileSync(out).equals(fs.readFileSync(path.join(W55, 'PLAN.md'))), 'filled PLAN.md differs from the tracked one');
});

test('golden (committed record): wave 55 --check (by --wave) HOLDS, stdout equal to the kept record', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const r = py(interp, PROSE, ['--check', '--wave', '55', '--prose', W55_PROSE]);
  assert.equal(r.status, 0, r.stdout + r.stderr);
  assert.equal(r.stdout, fs.readFileSync(path.join(FIX, 'wave55.check.expected.txt'), 'utf8'));
});

test('differential: frozen wave-55 plan-prose.py and the shared tool print the same bytes for --render of every block and for --check', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const dir = mirror('diff-render', ['plan-prose.py', ...INPUTS]);
  const shared = (args) => py(interp, PROSE, [...args, '--exp', 'expectations.json', '--prose', W55_PROSE], { cwd: dir });
  const frozen = (args) => py(interp, path.join(dir, 'plan-prose.py'), args, { cwd: dir });
  const names = blockNames(fs.readFileSync(path.join(dir, 'PLAN.md'), 'utf8'));
  assert.equal(names.length, 36);
  for (const n of names) {
    const a = frozen(['--render', n]), b = shared(['--render', n]);
    assert.equal(a.status, 0, a.stderr); assert.equal(b.status, 0, b.stderr);
    assert.equal(b.stdout, a.stdout, `block ${n} renders differently`);
  }
  const a = frozen(['--check', 'PLAN.md']), b = shared(['--check', 'PLAN.md']);
  assert.equal(a.status, 0); assert.equal(b.status, a.status);
  assert.equal(b.stdout, a.stdout);
});

test('differential: on broken PLAN.md / manifest variants the frozen and shared --check print the same RED lines and both exit 1', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const plan = fs.readFileSync(path.join(W55, 'PLAN.md'), 'utf8');
  const cells = JSON.parse(fs.readFileSync(path.join(W55, 'cells-wave54-final.json'), 'utf8')).cells;
  const [key, val] = Object.entries(cells)[0];                   // "<sec>/<test>.html <plat>" → "P 0.999"
  const [test_, plat] = [key.slice(0, key.lastIndexOf('.html')), key.slice(key.lastIndexOf(' ') + 1)];
  const wrong = val.startsWith('P') ? 'f 0.5' : 'P 0.99';
  const lo = plan.indexOf('```landing-order\n') + '```landing-order\n'.length;
  const lines = plan.slice(lo).split('\n');
  const swapped = plan.slice(0, lo) + [lines[1], lines[0], ...lines.slice(2)].join('\n');
  const sec9 = plan.indexOf('\n## 9.');
  const nDecisions = JSON.parse(fs.readFileSync(path.join(W55, 'expectations.json'), 'utf8')).planDecisions.length;
  // round 3 (verify2 X2): the structural halves of checks 1 and 4 — a block gone / doubled / unknown, a unit missing from
  // the landing order, no landing-order block, and the order reversed (which trips the revertOrder rule, not only a
  // lane's landingOrder).
  const blk = n => { const s = plan.indexOf(`<!-- gen:${n} (`), e = plan.indexOf(`<!-- /gen:${n} -->`) + `<!-- /gen:${n} -->`.length; return [s, e]; };
  const [p3s, p3e] = blk('L3-predictions'), [tas, tae] = blk('tally');
  const loEnd = plan.indexOf('```', lo);
  const loLines = plan.slice(lo, loEnd).split('\n').slice(0, -1);   // the unit lines, each with its newline dropped
  const reversed = plan.slice(0, lo) + [...loLines].reverse().join('\n') + '\n' + plan.slice(loEnd);
  // check 7: one hand-typed line per STRAY pattern (14), each matching exactly one pattern.
  const strays = ['5 revert units', '3 of the 9', 'all 4 keys', 'proves that all 8', '6 registered patches', '12 list entries',
    '- L3: 4 —', '[PO] ×3', 'the 5 gating rows', 'the 7 controls', '9 in full', '2 withdrawn', 'may-move 11', '13 may-move stems'];
  const variants = {
    'block deleted': [plan.slice(0, p3s) + plan.slice(p3e), null, '  RED  1. block gen:L3-predictions present 0 times (want exactly 1)'],
    'block duplicated': [plan + '\n' + plan.slice(tas, tae) + '\n', null, '  RED  1. block gen:tally present 2 times (want exactly 1)'],
    'unknown block': [plan + '\n<!-- gen:bogus (plan-prose.py; do not edit by hand) -->\nx\n<!-- /gen:bogus -->\n', null, '  RED  1. unknown block gen:bogus\n'],
    'unit missing from the landing order': [plan.replace('\n20  L3 U2\n', '\n'), null, ' U2 0 times (want exactly 1)'],
    'unit listed twice': [plan.replace('\n20  L3 U2\n', '\n20  L3 U2\n20  L3 U2\n'), null, ' U2 2 times (want exactly 1)'],
    'no landing-order block': [plan.replace('```landing-order\n', '```landing-orders\n'), null, '  RED  4. no ```landing-order``` block in §4\n'],
    'landing order reversed': [reversed, null, ['  RED  4. L2 U1 must land before L2 U2 (revertOrder of U1 is', '  RED  4. L7 U1 must land before L7 U2 (L7-instruments landingOrder)\n']],
    'every stray pattern': [plan + '\n' + strays.map(s => `${s} (typed by hand; at the line start for the "- L<n>:" pattern)\n`).join(''), null,
      strays.map(s => `  RED  7. a regenerable count typed by hand outside the gen blocks: '${s}' in `)],
    'stale block': [plan.replace(' in part · ', ' in part  · '), null, '  RED  1. block gen:tally differs'],
    'citations': [plan + `\nwave54-final css-nope/none web P 0.5 and wave54-final ${test_} ${plat} ${wrong}\n`, null, '  RED  3. cited cell disagrees'],
    'landing order': [swapped, null, '  RED  4. '],
    'stray count': [plan + '\nthe 7 controls and 5 revert units\n', null, '  RED  7. '],
    // The lane heading sits before §9 and the C1 row inside it: each edit is applied where its text is.
    '§9 row and heading': [plan.slice(0, sec9).replace('\n### L2 · ', '\n### L2 - ') + plan.slice(sec9).replace('\n| C1 |', '\n| C1x |'), null,
      ['  RED  2. §9 has no hand-written row for planDecisions C1', '  RED  5. no "### L2 · ']],
    // round 4 (verify3 S2): check 2 reads ONLY the hand-written rows of §9 (a row typed after "## 10." or not at the line
    // start is no row, and with no "## 9." heading every decision is RED), and check 5 needs the lane's own name after
    // "### L<n> · ", at the line start, whole-word, outside the gen blocks.
    'C1 row moved after §10': [(() => { const row = plan.slice(sec9).match(/\n\| C1 \|[^\n]*/)[0]; return plan.slice(0, sec9) + plan.slice(sec9).replace(row, '') + row + '\n'; })(), null,
      '  RED  2. §9 has no hand-written row for planDecisions C1\n'],
    '§9 heading renamed': [plan.replace('\n## 9. ', '\n## Nine. '), null, ['  RED  2. §9 has no hand-written row for planDecisions C1\n', '  RED  2. §9 has no hand-written row for planDecisions C10\n']],
    'C1 row not at the line start': [plan.slice(0, sec9) + plan.slice(sec9).replace('\n| C1 |', '\n | C1 |'), null, '  RED  2. §9 has no hand-written row for planDecisions C1\n'],
    'L2 heading names another lane': [plan.replace('\n### L2 · cbb-android\n', '\n### L2 · some-other-name\n'), null, '  RED  5. no "### L2 · cbb-android" heading\n'],
    'L2 heading name extended': [plan.replace('\n### L2 · cbb-android\n', '\n### L2 · cbb-androidish\n'), null, '  RED  5. no "### L2 · cbb-android" heading\n'],
    'L2 heading indented': [plan.replace('\n### L2 · cbb-android\n', '\n  ### L2 · cbb-android\n'), null, '  RED  5. no "### L2 · cbb-android" heading\n'],
    'L2 heading only inside a gen block': [plan.replace('\n### L2 · cbb-android\n', '\n### L2 - cbb-android\n').replace('\n<!-- /gen:tally -->', '\n### L2 · cbb-android\n<!-- /gen:tally -->'), null,
      ['  RED  1. block gen:tally differs', '  RED  5. no "### L2 · cbb-android" heading\n']],
    // round 4 sweep: the first-differing-line report when one side is a prefix of the other (old shorter → PLAN '<none>',
    // old longer → fresh '<none>'), and a stray count on the very first line of the plan (its line is quoted whole).
    'block truncated': [plan.replace(/\n[^\n]*\n<!-- \/gen:tally -->/, '\n<!-- /gen:tally -->'), null, /  RED  1\. block gen:tally differs from its rendering \(first differing line \d+: PLAN '<none>' vs fresh /],
    'block extended': [plan.replace('\n<!-- /gen:tally -->', '\nan extra line\n<!-- /gen:tally -->'), null, /  RED  1\. block gen:tally differs from its rendering \(first differing line \d+: PLAN 'an extra line' vs fresh '<none>'\)/],
    'stray on the first line': ['5 revert units, typed first\n' + plan, null, "  RED  7. a regenerable count typed by hand outside the gen blocks: '5 revert units' in '5 revert units, typed first' —"],
    'manifest drift': [plan, m => {
      m.units[0].revertOrder = ['nope']; m.units.push({ ...m.units[1], unit: 'ghost' });
      m.units.find(u => u.kind === 'contingency').kind = 'unit';             // a contingency unit mislabelled
      return m;
    }, ['  RED  6. L7 U1: revertOrder', '  RED  6. landing-manifest unit L7 ghost', '  RED  6. L1 NB-ios-b is a contingency']],
  };
  for (const [name, [text, manifest, expectLines]] of Object.entries(variants)) {
    const dir = mirror(`diff-broken-${name.replace(/\W+/g, '-')}`, ['plan-prose.py', ...INPUTS]);
    fs.writeFileSync(path.join(dir, 'PLAN.md'), text);
    if (manifest) {
      const f = path.join(dir, 'landing-manifest.json');
      fs.writeFileSync(f, JSON.stringify(manifest(JSON.parse(fs.readFileSync(f, 'utf8'))), null, 1));
    }
    const a = py(interp, path.join(dir, 'plan-prose.py'), ['--check', 'PLAN.md'], { cwd: dir });
    const b = py(interp, PROSE, ['--check', '--exp', 'expectations.json', '--prose', W55_PROSE, 'PLAN.md'], { cwd: dir });
    assert.equal(a.status, 1, `${name}: frozen ${a.stdout}${a.stderr}`);
    assert.equal(b.status, 1, `${name}: shared ${b.stderr}`);
    for (const expectLine of [expectLines].flat()) assert.ok(expectLine instanceof RegExp ? expectLine.test(a.stdout) : a.stdout.includes(expectLine), `${name}: the variant did not reach "${expectLine}"\n${a.stdout}`);
    if (name === 'every stray pattern') assert.equal(a.stdout.split('\n').filter(l => l.startsWith('  RED  7. ')).length, strays.length, a.stdout);
    if (name === '§9 heading renamed') assert.equal(a.stdout.split('\n').filter(l => l.startsWith('  RED  2. ')).length, nDecisions, a.stdout);   // every id, one line each
    assert.equal(b.stdout, a.stdout, `${name}: --check output differs`);
  }
});

// Closing step (verify4 V1 / V2): one wave-55 input edited in ONE place, so that only the half of check 3 or check 6 under
// test can catch it. A manifest edit is followed by a shared --fill (the landing-order block is rendered from the manifest),
// so no other check fires. The frozen copy is the oracle: both must exit 1 with the same bytes, and the RED lines must be
// EXACTLY the expected ones (a mutant that drops the line leaves HOLDS, exit 0).
function oneRedLine(interp, name, { plan = null, manifest = null }, red) {
  const dir = mirror(`one-red-${name}`, ['plan-prose.py', ...INPUTS]);
  const pf = path.join(dir, 'PLAN.md'), before = fs.readFileSync(pf, 'utf8');
  if (plan) { fs.writeFileSync(pf, plan(before)); assert.notEqual(fs.readFileSync(pf, 'utf8'), before, `${name}: the PLAN.md edit did not apply`); }
  if (manifest) {
    const mf = path.join(dir, 'landing-manifest.json');
    fs.writeFileSync(mf, JSON.stringify(manifest(JSON.parse(fs.readFileSync(mf, 'utf8'))), null, 1));
    const f = py(interp, PROSE, ['--fill', '--exp', 'expectations.json', '--prose', W55_PROSE, 'PLAN.md'], { cwd: dir });
    assert.equal(f.status, 0, `${name}: re-fill ${f.stderr}`);
  }
  const a = py(interp, path.join(dir, 'plan-prose.py'), ['--check', 'PLAN.md'], { cwd: dir });
  const b = py(interp, PROSE, ['--check', '--exp', 'expectations.json', '--prose', W55_PROSE, 'PLAN.md'], { cwd: dir });
  assert.equal(b.status, 1, `${name}: shared ${b.stdout}${b.stderr}`);
  assert.deepEqual(b.stdout.split('\n').filter(l => l.startsWith('  RED  ')), red, `${name}: shared RED lines\n${b.stdout}`);
  assert.equal(a.status, 1, `${name}: frozen ${a.stdout}${a.stderr}`);
  assert.equal(b.stdout, a.stdout, `${name}: --check output differs from the frozen copy`);
}

test('check 3 compares the SSIM of a citation, not only its verdict: wave-55 0.9526 typed as 0.9527 is RED (verify4 V1)', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const cited = 'wave54-final filter-effects/backdrop-filter-basic-blur ios P 0.9526';
  oneRedLine(interp, 'ssim-only', { plan: s => s.replace(cited, cited.replace(/6$/, '7')) },
    [`  RED  3. cited cell disagrees with cells-wave54-final.json: '${cited.replace(/6$/, '7')}' vs 'P 0.9526'`]);
});

test('check 6 compares the WHOLE revertOrder: L6 U1 [U2, U1] cut to [U2] in the manifest is RED (verify4 V2a)', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  oneRedLine(interp, 'revert-order-tail', {
    manifest: m => { const u = m.units.find(x => x.lane === 'L6' && x.unit === 'U1'); assert.deepEqual(u.revertOrder, ['U2', 'U1']); u.revertOrder = ['U2']; return m; },
  }, ["  RED  6. L6 U1: revertOrder ['U2'] in landing-manifest.json vs ['U2', 'U1'] in expectations.json"]);
});

test('check 6 refuses a manifest unit of kind contingency that the plan does not have (verify4 V2b)', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  oneRedLine(interp, 'ghost-contingency', {
    manifest: m => {
      const c = m.units.find(x => x.kind === 'contingency');
      m.units.push({ ...c, seq: m.units.length + 1, unit: 'ghost-c', revertOrder: ['ghost-c'] });
      return m;
    },
  }, [`  RED  6. landing-manifest unit L1 ghost-c is neither a revert unit nor a contingency unit of expectations.json`]);
});

test('differential: frozen and shared --fill restore a stale PLAN.md to the same bytes and print the same line', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const stale = fs.readFileSync(path.join(W55, 'PLAN.md'), 'utf8').replace(' in part · ', ' in part  · ');
  const da = mirror('fill-frozen', ['plan-prose.py', ...INPUTS]), db = mirror('fill-shared', INPUTS);
  fs.writeFileSync(path.join(da, 'PLAN.md'), stale); fs.writeFileSync(path.join(db, 'PLAN.md'), stale);
  const a = py(interp, path.join(da, 'plan-prose.py'), ['--fill', 'PLAN.md'], { cwd: da });
  const b = py(interp, PROSE, ['--fill', '--exp', 'expectations.json', '--prose', W55_PROSE, 'PLAN.md'], { cwd: db });
  assert.equal(a.status, 0, a.stderr); assert.equal(b.status, 0, b.stderr);
  assert.equal(b.stdout, a.stdout);
  const fa = fs.readFileSync(path.join(da, 'PLAN.md')), fb = fs.readFileSync(path.join(db, 'PLAN.md'));
  assert.ok(fb.equals(fa), 'filled files differ');
  assert.ok(fb.equals(fs.readFileSync(path.join(W55, 'PLAN.md'))), 'the fill did not restore the tracked bytes');
  // round 3 (verify2 M1, M8): --fill's own refusals. A block missing, doubled or unknown: both tools print wave 55's
  // message and write nothing; the frozen copy exits 1, the shared tool 2 (a refusal: nothing was judged) — a documented
  // difference, lane note DEVIATIONS.
  const plan = fs.readFileSync(path.join(W55, 'PLAN.md'), 'utf8');
  const s = plan.indexOf('<!-- gen:tally ('), e = plan.indexOf('<!-- /gen:tally -->') + '<!-- /gen:tally -->'.length;
  const refusals = {
    deleted: [plan.slice(0, s) + plan.slice(e), "plan-prose: blocks missing ['tally'], duplicated []"],
    doubled: [plan + '\n' + plan.slice(s, e) + '\n', "plan-prose: blocks missing [], duplicated ['tally']"],
    unknown: [plan + '\n<!-- gen:bogus (plan-prose.py; do not edit by hand) -->\nx\n<!-- /gen:bogus -->\n', 'plan-prose: unknown block gen:bogus in PLAN.md', /^plan-prose: unknown block gen:bogus in \/.*\/PLAN\.md\n$/],
  };
  for (const [name, [text, msg, frozenMsg]] of Object.entries(refusals)) {
    const ra = mirror(`fill-refuse-frozen-${name}`, ['plan-prose.py', ...INPUTS]), rb = mirror(`fill-refuse-shared-${name}`, INPUTS);
    fs.writeFileSync(path.join(ra, 'PLAN.md'), text); fs.writeFileSync(path.join(rb, 'PLAN.md'), text);
    const x = py(interp, path.join(ra, 'plan-prose.py'), ['--fill', 'PLAN.md'], { cwd: ra });
    const y = py(interp, PROSE, ['--fill', '--exp', 'expectations.json', '--prose', W55_PROSE, 'PLAN.md'], { cwd: rb });
    assert.equal(x.status, 1, `${name}: frozen ${x.stderr}`); if (frozenMsg) assert.match(x.stderr, frozenMsg, name); else assert.equal(x.stderr, msg + '\n', name);   // frozen: PLAN.md resolved; shared: as typed
    assert.equal(y.status, 2, `${name}: shared ${y.stderr}`); assert.ok(y.stderr.endsWith(`\n  REFUSED — ${msg}\n`), `${name}: shared ${y.stderr}`);
    assert.equal(y.stdout, '', name);
    assert.equal(fs.readFileSync(path.join(rb, 'PLAN.md'), 'utf8'), text, `${name}: the refused fill wrote PLAN.md`);
  }
});

test('prose defaults come from the plan itself: wave 55 without --prose differs only in the readerChanges label (and drops the landing rules)', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const r = py(interp, PROSE, ['--check', '--exp', path.join(W55_REL, 'expectations.json')]);
  assert.equal(r.status, 1, r.stderr);
  const red = r.stdout.split('\n').filter(l => l.startsWith('  RED  '));
  assert.equal(red.length, 1, r.stdout);
  assert.match(red[0], /^ {2}RED {2}1\. block gen:record differs from its rendering/);
  const rec = py(interp, PROSE, ['--render', 'record', '--exp', path.join(W55_REL, 'expectations.json')]);
  assert.match(rec.stdout, /\*\*`readerChanges`\*\* \(the gate readers this wave changed\):/);
});

test('plan-prose usage refusals exit 2: --exp with --wave, a flag without its value, an unknown flag, planProse plus --prose, an unknown block, a missing input', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const exp = path.join(W55_REL, 'expectations.json');
  const synth = path.join(FIX, 'synthetic', 'expectations.json');
  const cases = [
    [['--check', '--exp', exp, '--wave', '55'], /not both/],
    [['--check', '--exp'], /--exp given without a value/],
    [['--check', '--exp', exp, '--prose', '--fill'], /--prose given without a value/],
    [['--check', '--exp', exp, '--bogus'], /unknown flag --bogus/],
    [['--check', '--exp', synth, '--prose', W55_PROSE], /planProse and --prose/],
    [['--render', 'nope', '--exp', exp], /no block named nope/],
    [['--check', '--exp', exp, '--cells', path.join(tmp, 'absent.json')], /cells snapshot not found/],
    [['--check', '--out', path.join(tmp, 'x.md'), '--exp', exp], /--out is a --fill option/],
    [['--check', '--fill', '--exp', exp], /exactly one of/],
  ];
  // Malformed inputs are refusals too (exit 2), never a traceback with exit 1, the code of a RED.
  const S = path.join(FIX, 'synthetic');
  const d = path.join(tmp, 'refusals'); fs.mkdirSync(d, { recursive: true });
  for (const f of fs.readdirSync(S)) fs.copyFileSync(path.join(S, f), path.join(d, f));
  let n = 0;
  const plan = obj => { const f = path.join(d, `plan-${n++}.json`); fs.writeFileSync(f, JSON.stringify(obj)); return f; };
  const e = JSON.parse(fs.readFileSync(path.join(S, 'expectations.json'), 'utf8'));
  const without = k => { const c = structuredClone(e); delete c[k]; return c; };
  fs.writeFileSync(path.join(d, 'broken.json'), '{');
  fs.mkdirSync(path.join(d, 'PLAN-dir.md'));
  fs.linkSync(path.join(d, 'expectations.json'), path.join(d, 'hard.md'));
  fs.symlinkSync(path.join(d, 'expectations.json'), path.join(d, 'soft.md'));
  fs.copyFileSync(W55_PROSE, path.join(d, 'w55.prose.json'));
  fs.writeFileSync(path.join(d, 'deep.json'), '['.repeat(100000) + ']'.repeat(100000));
  cases.push(
    [['--check', '--exp', path.join(d, 'broken.json')], /plan is not valid UTF-8 JSON/],
    [['--check', '--exp', plan([1, 2])], /plan must be a JSON dict/],
    [['--check', '--exp', plan({ ...without('readAgainst'), planProse: {} })], /no run of record/],
    // round 4 (F1): a required key is refused by name, never a bare KeyError (the one-refusal list is pinned below).
    [['--check', '--exp', plan(without('abArms'))], /\n {2}REFUSED — the plan cannot be rendered: 1 required key\(s\) missing: abArms \(fixtures\/plan-prose\/plan-keys\.json lists every key plan-prose reads\)\n$/],
    [['--check', '--exp', path.join(d, 'expectations.json'), path.join(d, 'PLAN-dir.md')], /PLAN\.md not readable: .*PLAN-dir\.md/],
    [['--fill', '--out', path.join(d, 'no-such-dir', 'x.md'), '--exp', path.join(d, 'expectations.json')], /cannot write .*no-such-dir/],
    [['--fill', '--out', path.join(d, 'landing-manifest.json'), '--exp', path.join(d, 'expectations.json')], /the fill target .*landing-manifest\.json is one of this run's inputs/],
    [['--fill', '--out', path.join(d, 'expectations.json'), '--exp', path.join(d, 'expectations.json')], /the fill target .*expectations\.json is one of this run's inputs/],
    // verify round: every input is guarded (cells, report, prose data), and by file identity, not by path string — a hard
    // link and a symlink to the plan are the plan (N1); the positional PLAN.md naming an input is refused by name (N2).
    [['--fill', '--out', path.join(d, 'cells-wave96-final.json'), '--exp', path.join(d, 'expectations.json')], /the fill target .*cells-wave96-final\.json is one of/],
    [['--fill', '--out', path.join(d, 'plan-build.out.txt'), '--exp', path.join(d, 'expectations.json')], /the fill target .*plan-build\.out\.txt is one of/],
    [['--fill', '--out', path.join(d, 'hard.md'), '--exp', path.join(d, 'expectations.json')], /the fill target .*hard\.md is one of/],
    [['--fill', '--out', path.join(d, 'soft.md'), '--exp', path.join(d, 'expectations.json')], /the fill target .*soft\.md is one of/],
    [['--fill', '--exp', path.join(d, 'expectations.json'), path.join(d, 'expectations.json')], /the fill target .*expectations\.json is one of/],
    [['--fill', '--out', path.join(d, 'w55.prose.json'), '--exp', path.join(W55_REL, 'expectations.json'), '--prose', path.join(d, 'w55.prose.json')], /the fill target .*w55\.prose\.json is one of/],
    // The one top-level catch-all: an error no guard planned for (here a JSON nested past the recursion limit) is exit 2.
    // How deep CPython's JSON parser goes is up to the build: Homebrew 3.12.12 raises RecursionError at this depth,
    // Ubuntu's 3.12.3 (CI) parses all 100000 levels and the plan is then refused by its type guard. Either line is
    // right; a bare Traceback, or any other text, is not (the loop below also refuses "Traceback").
    [['--check', '--exp', path.join(d, 'deep.json')], DEEP_PROSE],
    // A derived prose value is type-checked like a given one: runOfRecord falls back to a numeric readAgainst (N3).
    [['--check', '--exp', plan({ ...without('readAgainst'), readAgainst: 7 })], /prose data runOfRecord must be a JSON string: 7/],
    // round 3 (verify2 M3): the three refusals the catch-all used to mask, each by its own message.
    [['--check', '--exp', plan({ ...e, planProse: [] })], /the plan key planProse must be a JSON object/],
    [['--check', '--exp', plan(without('lanes'))], /the plan has no lanes object/],
    [['--check', '--exp', plan({ ...e, planProse: { ...e.planProse, cellsFile: 3 } })], /prose data cellsFile must be a JSON string: 3/],
    // M4: a given runOfRecord of the wrong type is refused, never replaced by readAgainst because it is falsy.
    [['--check', '--exp', plan({ ...e, planProse: { ...e.planProse, runOfRecord: [] } })], /prose data runOfRecord must be a JSON string: \[\]/],
    [['--check', '--exp', plan({ ...e, planProse: { ...e.planProse, runOfRecord: 0 } })], /prose data runOfRecord must be a JSON string: 0/],
    [['--check', '--exp', plan({ ...e, planProse: { ...e.planProse, runOfRecord: null } })], /prose data runOfRecord must be a JSON string: null/],
    [['--check', '--exp', plan({ ...e, planProse: { ...e.planProse, runOfRecord: '' } })], /no run of record/],
    // M5: the cells snapshot must be of the run of record (cells.mjs writes "run"), by the prose data or by --cells.
    [['--check', '--exp', plan({ ...e, planProse: { ...e.planProse, runOfRecord: 'r95-final', cellsFile: 'cells-wave96-final.json' } })],
      /the cells snapshot .*cells-wave96-final\.json is of run "wave96-final", not the run of record r95-final/],
    [['--check', '--exp', path.join(d, 'expectations.json'), '--cells', path.join(d, 'other-cells.json')], /the cells snapshot .*other-cells\.json is of run "other", not the run of record/],
    [['--check', '--exp', path.join(d, 'expectations.json'), '--cells', path.join(d, 'runless-cells.json')], /the cells snapshot .*runless-cells\.json is of run null, not the run of record/],
  );
  { const c = JSON.parse(fs.readFileSync(path.join(S, 'cells-wave96-final.json'), 'utf8'));
    fs.writeFileSync(path.join(d, 'other-cells.json'), JSON.stringify({ ...c, run: 'other' }));
    delete c.run; fs.writeFileSync(path.join(d, 'runless-cells.json'), JSON.stringify(c)); }
  for (const [args, re] of cases) {
    const r = py(interp, PROSE, args);
    assert.equal(r.status, 2, `${args.join(' ')}: ${r.stdout}${r.stderr}`);
    assert.match(r.stderr, re, args.join(' '));
    assert.ok(!/Traceback/.test(r.stderr), args.join(' '));
  }
  // M7: an in-place --fill whose rendering cannot be encoded (a lone surrogate from a JSON "\ud800" escape) is refused
  // and leaves PLAN.md as it was — the text is encoded before the file is opened for writing.
  const sd = path.join(d, 'surrogate'); fs.mkdirSync(sd);
  for (const f of fs.readdirSync(S)) fs.copyFileSync(path.join(S, f), path.join(sd, f));
  const se = structuredClone(e); se.planDecisions[0].resolution += ' \ud800';
  fs.writeFileSync(path.join(sd, 'expectations.json'), JSON.stringify(se));
  assert.match(fs.readFileSync(path.join(sd, 'expectations.json'), 'utf8'), /\\ud800/);   // the escape, not a raw byte
  const sr = py(interp, PROSE, ['--fill', '--exp', path.join(sd, 'expectations.json')]);
  assert.equal(sr.status, 2, sr.stdout + sr.stderr);
  assert.match(sr.stderr, /^REFUSED — could not finish: UnicodeEncodeError: /);
  assert.ok(fs.readFileSync(path.join(sd, 'PLAN.md')).equals(fs.readFileSync(path.join(S, 'PLAN.md'))), 'a refused fill changed PLAN.md');
  for (const f of ['expectations.json', 'cells-wave96-final.json', 'plan-build.out.txt']) {
    assert.ok(fs.readFileSync(path.join(d, f)).equals(fs.readFileSync(path.join(S, f))), `--out overwrote ${f}`);
  }
  assert.ok(fs.readFileSync(path.join(d, 'w55.prose.json')).equals(fs.readFileSync(W55_PROSE)), '--out overwrote the prose data');
});

test('forward use: a synthetic wave-97 plan (passed by --exp, prose data in its planProse key) fills end to end and then --check HOLDS', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const S = path.join(FIX, 'synthetic');
  const out = path.join(tmp, 'w97-filled.md');
  const f = py(interp, PROSE, ['--fill', '--out', out, '--exp', path.join(S, 'expectations.json'), path.join(S, 'PLAN.md')]);
  assert.equal(f.status, 0, f.stderr);
  assert.match(f.stdout, /^plan-prose --fill: 21 blocks rendered/);
  const filled = fs.readFileSync(out, 'utf8');
  assert.ok(!filled.includes('TO BE RENDERED'), 'a skeleton block was left');
  assert.ok(!/wave5[0-9]/.test(filled), 'a wave-5x value leaked into a wave-97 render');
  assert.match(filled, /Run of record \*\*`wave96-final`\*\*/);
  assert.match(filled, /\| platform \| wave97-open \(= wave96-final\) \|/);
  assert.match(filled, / {2}- `onWave96Final`: OK on the run of record/);
  assert.match(filled, /\| `drop-L1-U1` \| L1-alpha-lane \| U1 \| — \| after the gate \|/);   // no `against`, no armAgainst: an em dash
  const c = py(interp, PROSE, ['--check', '--exp', path.join(S, 'expectations.json'), out]);
  assert.equal(c.status, 0, c.stdout + c.stderr);
  assert.match(c.stdout, /21 gen blocks · 2 decision ids · 1 wave96-final cell citations · 3 landing-order units \(want 3\)\nplan-prose --check: HOLDS\n$/);
  // --out is printed as typed (relative, against the caller's cwd), never resolved.
  const rel = py(interp, PROSE, ['--fill', '--out', 'w97-rel.md', '--exp', path.join(S, 'expectations.json'), path.join(S, 'PLAN.md')], { cwd: tmp });
  assert.equal(rel.status, 0, rel.stderr);
  assert.match(rel.stdout, / into w97-rel\.md\n$/);
  // The run of record is data inside the citation regex, escaped: with "r.1" a citation "rX1 …" is not one of its citations.
  const d = path.join(tmp, 'w97-dotted'); fs.mkdirSync(d, { recursive: true });
  for (const f of fs.readdirSync(S)) fs.copyFileSync(path.join(S, f), path.join(d, f));
  const e = JSON.parse(fs.readFileSync(path.join(d, 'expectations.json'), 'utf8'));
  e.planProse.runOfRecord = 'r.1'; e.planProse.cellsFile = 'cells-wave96-final.json';
  fs.writeFileSync(path.join(d, 'expectations.json'), JSON.stringify(e));
  const dcells = JSON.parse(fs.readFileSync(path.join(d, 'cells-wave96-final.json'), 'utf8'));
  fs.writeFileSync(path.join(d, 'cells-wave96-final.json'), JSON.stringify({ ...dcells, run: 'r.1' }));   // a snapshot of r.1 (M5)
  fs.appendFileSync(path.join(d, 'PLAN.md'), '\nCited: r.1 css-a/t1 web P 0.99 · not cited: rX1 css-a/t1 web f 0.5\n');
  assert.equal(py(interp, PROSE, ['--fill', '--exp', path.join(d, 'expectations.json')]).status, 0);
  const dc = py(interp, PROSE, ['--check', '--exp', path.join(d, 'expectations.json')]);
  assert.equal(dc.status, 0, dc.stdout + dc.stderr);
  assert.match(dc.stdout, / · 1 r\.1 cell citations · /);
});

test('forward use: the plan\'s own landingRules are enforced (L1:* before L2:*) and a rule naming an absent lane is refused', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const S = path.join(FIX, 'synthetic');
  const d = path.join(tmp, 'w97-rules'); fs.mkdirSync(d, { recursive: true });
  for (const f of ['expectations.json', 'cells-wave96-final.json', 'plan-build.out.txt', 'landing-manifest.json', 'PLAN.md']) fs.copyFileSync(path.join(S, f), path.join(d, f));
  const m = JSON.parse(fs.readFileSync(path.join(d, 'landing-manifest.json'), 'utf8'));
  m.units[0].seq = 9;                                             // L1 U1 now lands after both L2 units
  fs.writeFileSync(path.join(d, 'landing-manifest.json'), JSON.stringify(m));
  assert.equal(py(interp, PROSE, ['--fill', '--exp', path.join(d, 'expectations.json')]).status, 0);
  const r = py(interp, PROSE, ['--check', '--exp', path.join(d, 'expectations.json')]);
  assert.equal(r.status, 1, r.stdout);
  assert.match(r.stdout, / {2}RED {2}4\. L1 U1 must land before L2 U1 \(S1: the alpha seam lands first\)\n {2}RED {2}4\. L1 U1 must land before L2 U2 \(S1: the alpha seam lands first\)\n/);
  const e = JSON.parse(fs.readFileSync(path.join(d, 'expectations.json'), 'utf8'));
  e.planProse.landingRules.push({ before: 'L9:*', after: 'L1:U1', why: 'no such lane' });
  fs.writeFileSync(path.join(d, 'expectations.json'), JSON.stringify(e));
  const r2 = py(interp, PROSE, ['--check', '--exp', path.join(d, 'expectations.json')]);
  assert.equal(r2.status, 2); assert.match(r2.stderr, /landingRules names lane L9/);
  // A specific-unit rule (wave 55's NB-ios < U3-ios shape) is enforced too: L2 U2 before L2 U1 fails in seq order 2, 3.
  e.planProse.landingRules = [{ before: 'L2:U2', after: 'L2:U1', why: 'S2: unit rule' }];
  fs.writeFileSync(path.join(d, 'expectations.json'), JSON.stringify(e));
  assert.equal(py(interp, PROSE, ['--fill', '--exp', path.join(d, 'expectations.json')]).status, 0);   // the header carries the plan sha
  const r3 = py(interp, PROSE, ['--check', '--exp', path.join(d, 'expectations.json')]);
  assert.equal(r3.status, 1, r3.stdout + r3.stderr);
  assert.deepEqual(r3.stdout.split('\n').filter(l => l.startsWith('  RED  ')), ['  RED  4. L2 U2 must land before L2 U1 (S2: unit rule)']);
  // round 4 sweep: a rule that orders a unit before ITSELF can never hold: RED, never a silent pass.
  e.planProse.landingRules = [{ before: 'L2:U1', after: 'L2:U1', why: 'S4: self' }];
  fs.writeFileSync(path.join(d, 'expectations.json'), JSON.stringify(e));
  assert.equal(py(interp, PROSE, ['--fill', '--exp', path.join(d, 'expectations.json')]).status, 0);
  const r4 = py(interp, PROSE, ['--check', '--exp', path.join(d, 'expectations.json')]);
  assert.equal(r4.status, 1, r4.stdout + r4.stderr);
  assert.deepEqual(r4.stdout.split('\n').filter(l => l.startsWith('  RED  ')), ['  RED  4. L2 U1 must land before L2 U1 (S4: self)']);
  // A rule that could never fire is refused (exit 2) in every mode, never a silent HOLDS.
  const refused = [
    [{ landingRules: [{ before: 'L2', after: 'L1', why: 'no colon' }] }, /landingRules before 'L2' is not L<n>:<unit> or L<n>:\*/],
    [{ landingRule: [{ before: 'L2:*', after: 'L1:*', why: 'misspelled key' }] }, /unknown prose data key\(s\) landingRule/],
    [{ landingRules: [{ before: 'L2:U9', after: 'L1:*', why: 'no such unit' }] }, /names unit U9 of L2, which is neither/],
    [{ landingRules: { before: 'L2:*' } }, /prose data landingRules must be a JSON list of \{before, after, why\}/],
    [{ landingRules: [{ before: 'L2:*', after: 'L1:*' }] }, /needs exactly string before \/ after \/ why/],
    [{ landingRules: [{ before: 'L2:*', after: 'L1:*', why: 'x', note: 'an extra key' }] }, /needs exactly string before \/ after \/ why/],
    // verify round N3: every prose value has its type; a wrong one changed the render and --check still HELD.
    [{ probeNoteKeys: 'teeth' }, /prose data probeNoteKeys must be a JSON list of strings: "teeth"/],
    [{ probeNoteKeys: [1] }, /prose data probeNoteKeys must be a JSON list of strings: \[1\]/],
    [{ openRunLabel: null }, /prose data openRunLabel must be a JSON string: null/],
    [{ armAgainst: 7 }, /prose data armAgainst must be a JSON string: 7/],
    [{ readerChangesLabel: ['a'] }, /prose data readerChangesLabel must be a JSON string/],
  ];
  for (const [pp, re] of refused) {
    e.planProse = pp;
    fs.writeFileSync(path.join(d, 'expectations.json'), JSON.stringify(e));
    for (const mode of [['--check'], ['--render', 'header']]) {
      const r = py(interp, PROSE, [...mode, '--exp', path.join(d, 'expectations.json')]);
      assert.equal(r.status, 2, `${JSON.stringify(pp)} ${mode}: ${r.stdout}${r.stderr}`); assert.match(r.stderr, re);
    }
  }
  // A rule may name a CONTINGENCY unit (it is ordered once it lands): accepted, and with the unit not yet in the landing
  // order the rule has nothing to compare, so the filled plan HOLDS.
  e.lanes['L2-beta-lane'].contingencyUnits = { C1: { trigger: 'if U2 fails', commit: 'c1', onLand: 'becomes a unit' } };
  e.planProse = { landingRules: [{ before: 'L2:C1', after: 'L1:U1', why: 'S3: contingency rule' }] };
  fs.writeFileSync(path.join(d, 'expectations.json'), JSON.stringify(e));
  fs.writeFileSync(path.join(d, 'landing-manifest.json'), fs.readFileSync(path.join(S, 'landing-manifest.json')));
  const fc = py(interp, PROSE, ['--fill', '--exp', path.join(d, 'expectations.json')]);
  assert.equal(fc.status, 0, fc.stderr);
  const rc = py(interp, PROSE, ['--check', '--exp', path.join(d, 'expectations.json')]);
  assert.equal(rc.status, 0, rc.stdout + rc.stderr);
});

test('forward use: lane ids — L10 reads back what --fill wrote (HOLDS); an id that is not L<n>-<name>, or a shared short id, is refused', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const S = path.join(FIX, 'synthetic');
  const copy = name => { const d = path.join(tmp, name); fs.mkdirSync(d, { recursive: true }); for (const f of fs.readdirSync(S)) fs.copyFileSync(path.join(S, f), path.join(d, f)); return d; };
  const edit = (f, pairs) => { let x = fs.readFileSync(f, 'utf8'); for (const [a, b] of pairs) x = x.split(a).join(b); fs.writeFileSync(f, x); };
  const d = copy('w97-l10');                                      // the whole plan renamed L2 → L10, consistently
  edit(path.join(d, 'expectations.json'), [['L2-beta-lane', 'L10-beta-lane'], ['"L2:*"', '"L10:*"']]);
  edit(path.join(d, 'landing-manifest.json'), [['"lane": "L2"', '"lane": "L10"'], ['L2:U1', 'L10:U1']]);
  edit(path.join(d, 'PLAN.md'), [['gen:L2-', 'gen:L10-'], ['\n### L2 ', '\n### L10 ']]);
  assert.equal(py(interp, PROSE, ['--fill', '--exp', path.join(d, 'expectations.json')]).status, 0);
  const r = py(interp, PROSE, ['--check', '--exp', path.join(d, 'expectations.json')]);
  assert.equal(r.status, 0, r.stdout + r.stderr);
  assert.match(r.stdout, / · 3 landing-order units \(want 3\)\nplan-prose --check: HOLDS\n$/);
  // A short id typed by hand into the landing-order block that the plan lacks is a RED 4 line (exit 1), not a crash.
  const pf = path.join(d, 'PLAN.md'); const p0 = fs.readFileSync(pf, 'utf8');
  fs.writeFileSync(pf, p0.replace('```landing-order\n', '```landing-order\n 9  L9 U1\n'));
  const u = py(interp, PROSE, ['--check', '--exp', path.join(d, 'expectations.json')]);
  assert.equal(u.status, 1, u.stdout + u.stderr);
  assert.ok(u.stdout.includes('  RED  4. landing-order lists L9 U1, which is not a revert unit of expectations.json\n'), u.stdout);
  fs.writeFileSync(pf, p0);
  for (const [id, re] of [['L2beta', /lane id 'L2beta' is not L<n>-<name>/], ['L1(a-alpha-lane', /lane id 'L1\(a-alpha-lane' is not/], ['L1-other', /share the short id L1/]]) {
    const b = copy(`w97-lane-${id.replace(/\W+/g, '_')}`);
    edit(path.join(b, 'expectations.json'), [['L2-beta-lane', id]]);
    const x = py(interp, PROSE, ['--check', '--exp', path.join(b, 'expectations.json')]);
    assert.equal(x.status, 2, `${id}: ${x.stdout}${x.stderr}`); assert.match(x.stderr, re);
  }
});

// Every (parent, key) a plan-keys.json path names in a parsed JSON document ('.' a key, '*' every key, '[]' every element):
// the test's own reading of the published grammar, so plan-keys.json is exercised as plan-build will read it.
function keySlots(doc, keyPath) {
  const toks = keyPath.replace(/\[\]/g, '.[]').split('.');
  let nodes = [doc];
  for (const t of toks.slice(0, -1)) {
    nodes = nodes.flatMap(n => t === '*' && n && typeof n === 'object' && !Array.isArray(n) ? Object.values(n)
      : t === '[]' && Array.isArray(n) ? n
        : n && typeof n === 'object' && !Array.isArray(n) && t in n ? [n[t]] : []);
  }
  return nodes.filter(n => n && typeof n === 'object' && !Array.isArray(n)).map(n => [n, toks.at(-1)]);
}

test('plan keys (round 4, F1): plan-keys.json is the tool\'s own table; every optional key absent or null renders neutrally and HOLDS; missing required keys are refused ONCE, all listed', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  // (a) the published table is the tool's table, byte for byte (plan-build's step reads the file, plan-prose the code).
  const dump = spawnSync(interp, ['-B', '-c', 'import runpy, json, sys; g = runpy.run_path(sys.argv[1]); sys.stdout.write(json.dumps(g["plan_keys_doc"](), indent=1, ensure_ascii=False) + "\\n")', PROSE], { encoding: 'utf8', env: { ...process.env, PYTHONDONTWRITEBYTECODE: '1', PYTHONUTF8: '1' } });
  assert.equal(dump.status, 0, dump.stderr);
  const keysFile = path.join(FIX, 'plan-keys.json');
  assert.equal(fs.readFileSync(keysFile, 'utf8'), dump.stdout, 'fixtures/plan-prose/plan-keys.json differs from plan_keys_doc(): regenerate it');
  const doc = JSON.parse(dump.stdout);
  assert.ok(doc.plan.length > 100 && doc.plan.every(r => typeof r.required === 'boolean' && r.blocks.length), 'every row says required / blocks');
  const S = path.join(FIX, 'synthetic');
  const copy = name => { const d = path.join(tmp, name); fs.mkdirSync(d, { recursive: true }); for (const f of fs.readdirSync(S)) fs.copyFileSync(path.join(S, f), path.join(d, f)); return d; };
  const e = JSON.parse(fs.readFileSync(path.join(S, 'expectations.json'), 'utf8'));
  const m = JSON.parse(fs.readFileSync(path.join(S, 'landing-manifest.json'), 'utf8'));
  // (b) every OPTIONAL key deleted (then, separately, set to null) in the plan and in the manifest: --fill renders, the
  // record block says "not recorded", and --check HOLDS on what was filled. Deepest paths first, so a parent goes last.
  const strip = (obj, rows, how) => { const o = structuredClone(obj); let n = 0;
    for (const r of [...rows].reverse()) if (!r.required) for (const [p, k] of keySlots(o, r.key)) if (k in p) { if (how === 'delete') delete p[k]; else p[k] = null; n++; }
    return [o, n]; };
  const outs = {};
  for (const how of ['delete', 'null']) {
    const d = copy(`keys-optional-${how}`);
    const [pe, ne] = strip(e, doc.plan, how), [pm, nm] = strip(m, doc.landingManifest, how);
    assert.ok(ne > 40 && nm > 5, `${how}: only ${ne} / ${nm} optional slots touched`);
    fs.writeFileSync(path.join(d, 'expectations.json'), JSON.stringify(pe)); fs.writeFileSync(path.join(d, 'landing-manifest.json'), JSON.stringify(pm));
    const f = py(interp, PROSE, ['--fill', '--exp', path.join(d, 'expectations.json')]);
    assert.equal(f.status, 0, `${how}: ${f.stderr}`);
    const c = py(interp, PROSE, ['--check', '--exp', path.join(d, 'expectations.json')]);
    assert.equal(c.status, 0, `${how}: ${c.stdout}${c.stderr}`);
    const filled = fs.readFileSync(path.join(d, 'PLAN.md'), 'utf8');
    assert.match(filled, /\n- `scoreOfRecord`: `not recorded`\n/);
    assert.match(filled, /\n- \*\*Lane dir\*\* not recorded \(note `_note\.md`\)/);
    assert.match(filled, /\n- Opening gate \(`expectations\.json` `openingGate\.recorded`\): not recorded\n/);
    outs[how] = filled.replace(/sha256 `?[0-9a-f]{64}`?/g, 'sha256 X');
  }
  assert.equal(outs.null, outs.delete, 'a null optional key renders differently from an absent one');
  // (c) required keys missing — top-level, per lane and per entry at once: ONE refusal naming every one, in table order.
  const r1 = structuredClone(e);
  delete r1.abArms; delete r1.planDecisions[1].id; delete r1.lanes['L2-beta-lane'].revertUnits.U2.revertOrder; delete r1.stage1Probe.unitCoverage;
  r1.probeRun.notProbed = 'css-c';                               // a wrong type is listed in the same refusal
  r1.beforeEveryDeviceRun = null;                                 // null in a required text key is a missing key
  const d1 = copy('keys-required');
  fs.writeFileSync(path.join(d1, 'expectations.json'), JSON.stringify(r1));
  for (const mode of [['--check'], ['--render', 'header'], ['--fill']]) {
    const x = py(interp, PROSE, [...mode, '--exp', path.join(d1, 'expectations.json')]);
    assert.equal(x.status, 2, `${mode}: ${x.stdout}${x.stderr}`);
    assert.equal(x.stderr.split('\n').filter(l => l.includes('REFUSED')).length, 1, x.stderr);
    assert.match(x.stderr, /\n {2}REFUSED — the plan cannot be rendered: 5 required key\(s\) missing: lanes\.L2-beta-lane\.revertUnits\.U2\.revertOrder, stage1Probe\.unitCoverage, beforeEveryDeviceRun, abArms, planDecisions\[1\]\.id; 1 key\(s\) of the wrong JSON type: probeRun\.notProbed \(want dict\|list, got str\) \(fixtures\/plan-prose\/plan-keys\.json lists every key plan-prose reads\)\n$/);
  }
  assert.ok(fs.readFileSync(path.join(d1, 'PLAN.md')).equals(fs.readFileSync(path.join(S, 'PLAN.md'))), 'a refused fill wrote PLAN.md');
  // a parent of the wrong type is the one reported: its children are not visited (a list where an object of units belongs).
  const r3 = structuredClone(e); r3.lanes['L1-alpha-lane'].revertUnits = [{}];
  const d4 = copy('keys-parent-type'); fs.writeFileSync(path.join(d4, 'expectations.json'), JSON.stringify(r3));
  const x4 = py(interp, PROSE, ['--check', '--exp', path.join(d4, 'expectations.json')]);
  assert.equal(x4.status, 2, x4.stdout + x4.stderr);
  assert.ok(x4.stderr.endsWith('\n  REFUSED — the plan cannot be rendered: 1 key(s) of the wrong JSON type: lanes.L1-alpha-lane.revertUnits (want dict, got list) (fixtures/plan-prose/plan-keys.json lists every key plan-prose reads)\n'), x4.stderr);
  // every required top-level key at once: each is named, the count is right.
  const top = doc.plan.filter(r => r.required && !/[.*[]/.test(r.key) && r.key !== 'readAgainst').map(r => r.key);
  const r2 = structuredClone(e); for (const k of top) delete r2[k];
  const d2 = copy('keys-required-all'); fs.writeFileSync(path.join(d2, 'expectations.json'), JSON.stringify(r2));
  const x2 = py(interp, PROSE, ['--check', '--exp', path.join(d2, 'expectations.json')]);
  assert.equal(x2.status, 2, x2.stdout + x2.stderr);
  assert.ok(x2.stderr.includes(`REFUSED — the plan cannot be rendered: ${top.length} required key(s) missing: ${top.join(', ')} (`), x2.stderr);
  // (d) the other two inputs: a cells snapshot whose cells is a list (verify3 M5) and a manifest unit without a lane are
  // refusals, not RED lines; a manifest whose seamFiles lacks the kt key renders a swift seam by its path.
  const d3 = copy('keys-inputs');
  const cells = JSON.parse(fs.readFileSync(path.join(S, 'cells-wave96-final.json'), 'utf8'));
  fs.writeFileSync(path.join(d3, 'list-cells.json'), JSON.stringify({ ...cells, cells: [] }));
  let x = py(interp, PROSE, ['--check', '--exp', path.join(d3, 'expectations.json'), '--cells', path.join(d3, 'list-cells.json')]);
  assert.equal(x.status, 2, x.stdout); assert.match(x.stderr, /REFUSED — the cells snapshot cannot be rendered: 1 key\(s\) of the wrong JSON type: cells \(want dict, got list\)/);
  const m2 = structuredClone(m); delete m2.units[2].lane;
  fs.writeFileSync(path.join(d3, 'm2.json'), JSON.stringify(m2));
  x = py(interp, PROSE, ['--check', '--exp', path.join(d3, 'expectations.json'), '--landing', path.join(d3, 'm2.json')]);
  assert.equal(x.status, 2, x.stdout); assert.match(x.stderr, /REFUSED — the landing manifest cannot be rendered: 1 required key\(s\) missing: units\[2\]\.lane /);
  const m3 = structuredClone(m); m3.seamFiles = { swift: 'runtimes/swiftui/ComponentRenderer.swift' };
  m3.units[1].seams = [{ patch: 'p/seam-2.patch', seamFile: 'runtimes/swiftui/ComponentRenderer.swift' }];
  fs.writeFileSync(path.join(d3, 'm3.json'), JSON.stringify(m3));
  x = py(interp, PROSE, ['--render', 'landing-order', '--exp', path.join(d3, 'expectations.json'), '--landing', path.join(d3, 'm3.json')]);
  assert.equal(x.status, 0, x.stderr); assert.match(x.stdout, /\n 2 {2}L2 U1 +\+ seam-2\.patch \(\.swift\)\n/);
});

test('forward use (round 4, F1 / F2): plan-build\'s own synthetic plan renders every block, fills and HOLDS; land-units\' default manifest ("deliveryContract": null) fills and HOLDS', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  // (a) F2: the manifest land-units.sh --emit-manifest wrote from synthetic/landing.tables (vendored; its deliveryContract
  // is null and its seamFiles carry kt only) against the hand-written wave-97 plan.
  const S = path.join(FIX, 'synthetic');
  const lu = JSON.parse(fs.readFileSync(path.join(S, 'landing-manifest.land-units.json'), 'utf8'));
  assert.equal(lu.deliveryContract, null); assert.deepEqual(Object.keys(lu.seamFiles), ['kt']);
  const out = path.join(tmp, 'w97-lu.md');
  const f = py(interp, PROSE, ['--fill', '--out', out, '--exp', path.join(S, 'expectations.json'), '--landing', path.join(S, 'landing-manifest.land-units.json'), path.join(S, 'PLAN.md')]);
  assert.equal(f.status, 0, f.stderr);
  const lfilled = fs.readFileSync(out, 'utf8');
  assert.match(lfilled, /\n\*\*`deliveryContract`\*\* \(what each lane delivers[^\n]*\n\n\*\*`sharedPaths`\*\*/);   // no entries, no crash
  assert.match(lfilled, /\n 2 {2}L2 U1 +\+ seam-1\.patch \(\.kt\)\n/);
  const c = py(interp, PROSE, ['--check', '--exp', path.join(S, 'expectations.json'), '--landing', path.join(S, 'landing-manifest.land-units.json'), out]);
  assert.equal(c.status, 0, c.stdout + c.stderr);
  // (b) F1: the plan lane's own forward-use data through plan-build (cells.mjs dump → plan-build.py --out), then
  // plan-prose on what it wrote — the hand-off a wave makes. The run tree is built here (tests may not ship run dirs).
  const PSYN = path.join(TITAN_DIR, 'fixtures', 'plan', 'synthetic');
  const root = fs.mkdtempSync(path.join(tmp, 'chain-'));
  const spec = JSON.parse(fs.readFileSync(path.join(PSYN, 'run.json'), 'utf8'));
  for (const [sec, tests] of Object.entries(spec.sections)) {
    const sd = path.join(root, 'runs', 'synth-final', 'sections', sec); const results = {};
    for (const d of ['screenshots', 'ios-screenshots', 'android-screenshots']) fs.mkdirSync(path.join(sd, d), { recursive: true });
    for (const [tn, plats] of Object.entries(tests)) {
      const diffs = {}; for (const [p, v] of Object.entries(plats)) if (v) diffs[`${p}-ref`] = { ssim: v[0], wptPass: v[1] };
      results[`css/${sec}/${tn}.html`] = { browserRef: { diffs } };
      for (const d of ['screenshots', 'ios-screenshots', 'android-screenshots']) fs.writeFileSync(path.join(sd, d, `wpt__${sec}__${tn}.png`), '');
    }
    fs.writeFileSync(path.join(sd, 'manifest.json'), JSON.stringify({ wpt: { results } }));
    fs.writeFileSync(path.join(sd, 'tests.list'), Object.keys(tests).map(tn => `css/${sec}/${tn}.html`).join('\n') + '\n');
  }
  const plan = path.join(root, 'wave97-plan'), gen = path.join(root, 'gen');
  fs.mkdirSync(plan); fs.cpSync(path.join(PSYN, 'probe-decisions'), path.join(plan, 'probe-decisions'), { recursive: true });
  const dump = spawnSync(process.execPath, [path.join(TITAN_DIR, 'cells.mjs'), 'dump', 'synth-final', '--json', path.join(plan, 'cells-synth-final.json'), '--runs-root', path.join(root, 'runs')], { encoding: 'utf8' });
  assert.equal(dump.status, 0, dump.stderr);
  const pb = py(interp, path.join(TITAN_DIR, 'plan', 'plan-build.py'), ['--exp', path.join(plan, 'expectations.json'), '--data', path.join(PSYN, 'plan.json'), '--runs-root', path.join(root, 'runs'), '--out', gen]);
  assert.equal(pb.status, 0, `plan-build: ${pb.stderr}`);
  fs.writeFileSync(path.join(gen, 'plan-build.out.txt'), pb.stdout);
  fs.copyFileSync(path.join(plan, 'cells-synth-final.json'), path.join(gen, 'cells-synth-final.json'));
  const exp = JSON.parse(fs.readFileSync(path.join(gen, 'expectations.json'), 'utf8'));
  // A landing manifest as land-units writes it by default: the plan's units in lane order, no deliveryContract / about /
  // counts / sharedPaths (all optional), contingency units as "--" rows.
  let seq = 0; const units = [];
  for (const [lid, l] of Object.entries(exp.lanes)) {
    const s = lid.split('-')[0];
    for (const [u, v] of Object.entries(l.revertUnits)) units.push({ seq: ++seq, lane: s, unit: u, kind: 'unit', seams: [], revertOrder: v.revertOrder });
    for (const [u, v] of Object.entries(l.contingencyUnits || {})) units.push({ seq: ++seq, lane: s, unit: u, kind: 'contingency', seams: [], revertOrder: v.revertOrder });
  }
  fs.writeFileSync(path.join(gen, 'landing-manifest.json'), JSON.stringify({ units, deliveryContract: null }));
  const args = ['--exp', path.join(gen, 'expectations.json')];
  const names = py(interp, PROSE, ['--render', '?', ...args]).stderr.match(/\(have: ([^)]*)\)/)[1].split(', ');
  assert.equal(names.length, 15 + 3 * Object.keys(exp.lanes).length, names.join(' '));
  for (const n of names) { const r = py(interp, PROSE, ['--render', n, ...args]); assert.equal(r.status, 0, `${n}: ${r.stderr}`); }
  // A skeleton PLAN.md: every block, a "### L<n> · <name>" heading per lane, a §9 row per decision; fill, then --check.
  const skel = ['# W97 plan', '', ...names.map(n => `<!-- gen:${n} (plan-prose.py; do not edit by hand) -->\nTO BE RENDERED\n<!-- /gen:${n} -->\n`),
    ...Object.keys(exp.lanes).map(l => `### ${l.replace('-', ' · ')}\n`), '## 9. Decisions', '', ...exp.planDecisions.map(d => `| ${d.id} | hand |`), '', '## 10. Later', ''].join('\n');
  fs.writeFileSync(path.join(gen, 'PLAN.md'), skel);
  const pf = py(interp, PROSE, ['--fill', ...args]);
  assert.equal(pf.status, 0, pf.stderr); assert.match(pf.stdout, new RegExp(`^plan-prose --fill: ${names.length} blocks rendered`));
  const pc = py(interp, PROSE, ['--check', ...args]);
  assert.equal(pc.status, 0, pc.stdout + pc.stderr);
  assert.match(pc.stdout, /plan-prose --check: HOLDS\n$/);
  const filled = fs.readFileSync(path.join(gen, 'PLAN.md'), 'utf8');
  assert.ok(!filled.includes('TO BE RENDERED') && !/wave5[0-9]/.test(filled), 'a skeleton block or a wave-5x value was left');
  assert.ok(Array.isArray(exp.probeRun.notProbed), 'plan-build writes notProbed as a list (the list branch is what this test drives)');
});

test('locale, bytecode and stdio: under LC_ALL=C without UTF-8 mode both tools still print UTF-8, a run without -B writes no __pycache__, and a closed stream or a lone copy is never a traceback', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  // PYTHONCOERCECLOCALE=0 and PYTHONUTF8=0 keep Python from rescuing the C locale, so stdio would be ASCII by default.
  const env = { LC_ALL: 'C', LANG: 'C', PYTHONUTF8: '0', PYTHONCOERCECLOCALE: '0' };
  const a = py(interp, PROSE, [], { env });
  assert.equal(a.status, 2); assert.match(a.stderr, /\n {2}REFUSED — give exactly one of/);
  const b = py(interp, JDIFF, [], { env });
  assert.equal(b.status, 2); assert.match(b.stderr, /\n {2}REFUSED — want 4 positionals/);
  const c = py(interp, PROSE, ['--render', 'revert-rule', '--exp', path.join(FIX, 'synthetic', 'expectations.json')], { env });
  assert.equal(c.status, 0, c.stderr);
  assert.equal(c.stdout, py(interp, PROSE, ['--render', 'revert-rule', '--exp', path.join(FIX, 'synthetic', 'expectations.json')]).stdout);
  // A copy of the package (never the tree's own) run the plain way: no -B, no PYTHONDONTWRITEBYTECODE.
  const m = path.join(tmp, 'bytecode', 'tools', 'titan');
  fs.mkdirSync(path.join(m, 'plan'), { recursive: true });
  fs.copyFileSync(path.join(TITAN_DIR, 'gate_common.py'), path.join(m, 'gate_common.py'));
  fs.copyFileSync(PROSE, path.join(m, 'plan', 'plan-prose.py'));
  const envNoB = { ...process.env }; delete envNoB.PYTHONDONTWRITEBYTECODE;
  const r = spawnSync(interp, [path.join(m, 'plan', 'plan-prose.py'), '--check', '--exp', path.join(FIX, 'synthetic', 'expectations.json'), path.join(FIX, 'synthetic', 'PLAN.md')], { encoding: 'utf8', env: envNoB });
  assert.equal(r.status, 1, r.stderr);                            // the skeleton PLAN.md is stale: a RED, which is fine here
  const pyc = []; const walk = dir => { for (const f of fs.readdirSync(dir, { withFileTypes: true })) { const p = path.join(dir, f.name); if (f.isDirectory()) walk(p); else if (f.name.endsWith('.pyc')) pyc.push(p); } };
  walk(path.join(tmp, 'bytecode'));
  assert.deepEqual(pyc, [], 'bytecode written beside the copied tools');
  // round 3 (verify2 M6): what ran outside the catch-all. plan-prose.py copied alone (no gate_common.py one folder up, the
  // old fork habit) is a one-line refusal, exit 2.
  const lone = path.join(tmp, 'lone'); fs.mkdirSync(lone, { recursive: true });
  fs.copyFileSync(PROSE, path.join(lone, 'plan-prose.py'));
  const l = py(interp, path.join(lone, 'plan-prose.py'), ['--check', '--wave', '55'], { cwd: lone });
  assert.equal(l.status, 2, l.stderr);
  assert.match(l.stderr, /^REFUSED — could not finish: ModuleNotFoundError: [^\n]*gate_common[^\n]*\n$/);
  // A stream the caller closed (>&- / 2>&-) leaves the exit code of the verdict or refusal standing (was exit 1 with an
  // AttributeError at the stream setup). bash runs the redirections; argv goes as "$@", never as a built string.
  const closed = (redir, script, args) => spawnSync('bash', ['-c', `"$@" ${redir}`, 'bash', interp, '-B', script, ...args], { cwd: REPO_ROOT, encoding: 'utf8', env: { ...process.env, PYTHONDONTWRITEBYTECODE: '1' } });
  const held = closed('>&-', PROSE, ['--check', '--wave', '55', '--prose', W55_PROSE]);
  assert.equal(held.status, 0, held.stderr); assert.equal(held.stderr, '');
  const held2 = closed('2>&-', PROSE, ['--check', '--wave', '55', '--prose', W55_PROSE]);
  assert.equal(held2.status, 0); assert.match(held2.stdout, /plan-prose --check: HOLDS\n$/);
  const u = path.join(tmp, 'closed-u.json'); fs.writeFileSync(u, '{}');
  const same = closed('2>&-', JDIFF, [u, u, 'L', u, '--appends-only']);
  assert.equal(same.status, 0); assert.match(same.stdout, /# 0 difference\(s\);[^]*# appends only: YES\n$/);
  for (const [redir, script] of [['>&-', PROSE], ['2>&-', PROSE], ['>&-', JDIFF], ['2>&-', JDIFF]]) {
    const x = closed(redir, script, []);
    assert.equal(x.status, 2, `${path.basename(script)} ${redir}: ${x.stdout}${x.stderr}`);
    assert.ok(!/Traceback/.test(x.stderr), `${path.basename(script)} ${redir}: ${x.stderr}`);
  }
});

test('no wave literal in the code of either tool (comment lines exempt)', () => {
  for (const f of [PROSE, JDIFF]) {
    const hits = fs.readFileSync(f, 'utf8').split('\n').map((l, i) => [i + 1, l])
      .filter(([, l]) => /wave[0-9]{2}/.test(l) && !l.trimStart().startsWith('#'));
    assert.deepEqual(hits, [], `${path.basename(f)} carries a wave literal on a code line`);
  }
});

// ── json-intended-diff.py ────────────────────────────────────────────────────────────────────────────────────────────
test('json-intended-diff: launched through a symlink in os.tmpdir() with no arguments, exit 2 and the usage line', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const link = path.join(tmp, 'jdiff-link.py');
  fs.symlinkSync(JDIFF, link);
  const r = py(interp, link, [], { cwd: tmp });
  assert.equal(r.status, 2, r.stderr);
  assert.match(r.stderr, /^usage: json-intended-diff\.py <before\.json>/);
  assert.match(r.stderr, /REFUSED — want 4 positionals/);
});

// A mutated copy of the tracked wave-55 expectations.json: one change of every kind the walk tells apart (appended and
// edited strings, a string list on an INTENDED path, a planDecisions id added and one edited, a key removed and one added,
// a number, a null that gains a value, a list that changes length).
function mutatedExpectations() {
  const e = JSON.parse(fs.readFileSync(path.join(W55, 'expectations.json'), 'utf8'));
  const lanes = Object.keys(e.lanes);
  const l6 = lanes.find(l => l.startsWith('L6-')), l1 = lanes.find(l => l.startsWith('L1-'));
  e.lanes[l6].mayMove.android = [...e.lanes[l6].mayMove.android.slice(2), 'wpt__zz__added'];   // length changes: the set-difference branch
  e.lanes[l6].mayMoveRule += ' (appended)';
  e.lanes[l1].stage1Decision = 'X' + e.lanes[l1].stage1Decision.slice(1);
  e.planDecisions.push({ id: 'Z1', conflict: 'synthetic', resolution: 'added' });
  e.planDecisions[0].resolution += ' — appended';
  delete e.recordedWall;
  e.addedKey = { a: 1 };
  e.wave = 56;
  e.lanes[l1].predictions[0].floor = 0.95;                       // null → number
  e.revertRule = e.revertRule.slice(1);
  return e;
}

test('differential: frozen regen / fix-r4 / fix-r6 diff scripts and the shared tool print the same bytes and exit codes on a mutated expectations.json', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const dir = mirror('jdiff', ['regen.expectations-diff.py', 'fix-r4.expectations-diff.py', 'fix-r6.expectations-diff.py', 'expectations.json', 'plan-build.py']);
  fs.writeFileSync(path.join(dir, 'after.json'), JSON.stringify(mutatedExpectations(), null, 1));
  const pos = ['expectations.json', 'after.json', 'synthetic (label)', 'plan-build.py'];
  const pairs = [
    ['regen.expectations-diff.py', ['--record', 'regen.expectations-diff.txt', '--to', 'the pre-landing regeneration', '--intended', path.join(FIX, 'wave55.regen.intended.json')], 1],
    ['fix-r4.expectations-diff.py', ['--record', 'fix-r4.expectations-diff.txt', '--to', 'the round-4 regeneration'], 0],
    ['fix-r6.expectations-diff.py', ['--record', 'fix-r6.expectations-diff.txt', '--to', 'the round-6 regeneration', '--appends-only'], 1],
  ];
  for (const [frozen, flags, rc] of pairs) {
    const a = py(interp, path.join(dir, frozen), pos, { cwd: dir });
    const b = py(interp, JDIFF, [...pos, ...flags], { cwd: dir });
    assert.equal(a.status, rc, `${frozen}: ${a.stderr}`);
    assert.equal(b.status, a.status, `${frozen}: exit ${b.status} vs ${a.status} ${b.stderr}`);
    assert.equal(b.stdout, a.stdout, `${frozen}: output differs`);
    assert.match(a.stdout, /\n# 1[0-9] difference\(s\);/, `${frozen}: the mutation did not produce its ten-odd differences`);
  }
});

test('json-intended-diff verdicts on tiny inputs: appends-only YES / NO, intended YES / NO, plain exit 0', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const w = (n, o) => { const f = path.join(tmp, n); fs.writeFileSync(f, JSON.stringify(o)); return f; };
  const a = w('a.json', { s: 'one', k: 1, planDecisions: [{ id: 'C1', r: 'x' }] });
  const app = w('app.json', { s: 'one two', k: 1, planDecisions: [{ id: 'C1', r: 'x' }, { id: 'C2', r: 'y' }] });
  const del = w('del.json', { s: 'one', planDecisions: [{ id: 'C1', r: 'x' }] });
  const intended = w('int.json', { paths: { '/s': 'why', '/planDecisions[id=C2]': 'why' } });
  const run = (b, flags) => py(interp, JDIFF, [a, b, 'L', a, ...flags]);
  let r = run(app, ['--appends-only']);
  assert.equal(r.status, 0); assert.match(r.stdout, /# appends only: YES\n$/);
  r = run(del, ['--appends-only']);
  assert.equal(r.status, 1); assert.match(r.stdout, /# appends only: NO — \/k\n$/);
  r = run(app, ['--intended', intended]);
  assert.equal(r.status, 0, r.stdout); assert.match(r.stdout, /exactly the intended set: YES\n$/);
  r = run(del, ['--intended', intended]);
  assert.equal(r.status, 1); assert.match(r.stdout, /NOT intended 1 \['\/k'\] · intended but unchanged 2/);
  const extra = w('int-extra.json', { paths: { '/s': 'why', '/planDecisions[id=C2]': 'why', '/z': 'never changed' } });
  r = run(app, ['--intended', extra]);                            // nothing stray, one intended path unchanged: still NO
  assert.equal(r.status, 1, r.stdout); assert.match(r.stdout, /NOT intended 0 \[\] · intended but unchanged 1 \['\/z'\]\n# the structural diff is exactly the intended set: NO\n$/);
  // round 3 (verify2 X1): a stray path with EVERY intended path changed — the verdict rests on the stray alone.
  const stray = w('stray.json', { s: 'one two', k: 2, planDecisions: [{ id: 'C1', r: 'x' }, { id: 'C2', r: 'y' }] });
  r = run(stray, ['--intended', intended]);
  assert.equal(r.status, 1, r.stdout);
  assert.match(r.stdout, /\n~ \/k {4}\[NOT INTENDED\]\n/);
  assert.match(r.stdout, /NOT intended 1 \['\/k'\] · intended but unchanged 0 \[\]\n# the structural diff is exactly the intended set: NO\n$/);
  // appends-only: an edited (not appended) string and a changed number are each a non-append, on their own.
  r = run(w('edit.json', { s: 'One', k: 1, planDecisions: [{ id: 'C1', r: 'x' }] }), ['--appends-only']);
  assert.equal(r.status, 1, r.stdout); assert.match(r.stdout, /# appends only: NO — \/s\n$/);
  r = run(w('num.json', { s: 'one', k: 2, planDecisions: [{ id: 'C1', r: 'x' }] }), ['--appends-only']);
  assert.equal(r.status, 1, r.stdout); assert.match(r.stdout, /# appends only: NO — \/k\n$/);
  r = run(del, []);
  assert.equal(r.status, 0); assert.match(r.stdout, /^# expectations-diff\.txt — the structural diff of expectations\.json, L → the regeneration /);
  assert.match(r.stdout, /\n- \/k\n {2}before: 1\n/);
  // round 4 (verify3 S1): an id-keyed entry REMOVED is reported as '-' with its old value, is a non-append, and is a stray
  // under --intended; a number that grows a digit and a number that becomes a string starting with it are not appends.
  const pairRun = (x, y, flags) => py(interp, JDIFF, [w('s1-a.json', x), w('s1-b.json', y), 'L', a, ...flags]);
  const two = { floor: 0.9, planDecisions: [{ id: 'C1', r: 'x' }, { id: 'C2', r: 'y' }] }, one = { floor: 0.9, planDecisions: [{ id: 'C1', r: 'x' }] };
  r = pairRun(two, one, []);
  assert.equal(r.status, 0, r.stdout); assert.match(r.stdout, /\n# 1 difference\(s\);[^\n]*\n\n- \/planDecisions\[id=C2\]\n {2}before: \{"id": "C2", "r": "y"\}\n\n# top-level keys: before 2 · after 2; planDecisions ids: before 2 · after 1\n$/);
  r = pairRun(two, { ...one, floor: 0.95 }, ['--appends-only']);
  assert.equal(r.status, 1, r.stdout); assert.match(r.stdout, /# appends only: NO — \/floor, \/planDecisions\[id=C2\]\n$/);
  r = pairRun(two, one, ['--appends-only']);
  assert.equal(r.status, 1, r.stdout); assert.match(r.stdout, /# appends only: NO — \/planDecisions\[id=C2\]\n$/);
  r = pairRun(two, one, ['--intended', w('s1-int.json', { paths: {} })]);
  assert.equal(r.status, 1, r.stdout);
  assert.match(r.stdout, /\n- \/planDecisions\[id=C2\] {4}\[NOT INTENDED\]\n {2}before: \{"id": "C2", "r": "y"\}\n {2}after: {2}null\n/);
  assert.match(r.stdout, /NOT intended 1 \['\/planDecisions\[id=C2\]'\] · intended but unchanged 0 \[\]\n# the structural diff is exactly the intended set: NO\n$/);
  r = pairRun(two, one, ['--intended', w('s1-int2.json', { paths: { '/planDecisions[id=C2]': 'dropped on purpose' } })]);
  assert.equal(r.status, 0, r.stdout); assert.match(r.stdout, /\[INTENDED: dropped on purpose\][^]*exactly the intended set: YES\n$/);
  r = pairRun({ k: 1 }, { k: 12 }, ['--appends-only']);
  assert.equal(r.status, 1, r.stdout); assert.match(r.stdout, /# appends only: NO — \/k\n$/);
  r = pairRun({ s: 7 }, { s: '7 and more' }, ['--appends-only']);
  assert.equal(r.status, 1, r.stdout); assert.match(r.stdout, /# appends only: NO — \/s\n$/);
  r = pairRun({ s: 'ab' }, { s: 7 }, ['--appends-only']);              // a string that becomes a number: not an append either
  assert.equal(r.status, 1, r.stdout); assert.match(r.stdout, /# appends only: NO — \/s\n$/);
  r = pairRun({ k: { a: 1 } }, { k: [1] }, ['--appends-only']);       // an object that becomes a list: ONE whole-value change
  assert.equal(r.status, 1, r.stdout); assert.match(r.stdout, /\n# 1 difference\(s\);[^\n]*\n\n~ \/k\n[^]*# appends only: NO — \/k\n$/);
  r = pairRun({ s: 'ab' }, { s: 'ab' }, ['--appends-only']);            // unchanged: no line, YES
  assert.equal(r.status, 0, r.stdout); assert.match(r.stdout, /\n# 0 difference\(s\);[^]*# appends only: YES\n$/);
});

test('json-intended-diff usage refusals exit 2: both verdicts, 3 positionals, a flag without its value, an unreadable input, a malformed intended file', t => {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  const f = path.join(tmp, 'u.json'); fs.writeFileSync(f, '{}');
  const bad = path.join(tmp, 'bad-int.json'); fs.writeFileSync(bad, '{"nope": 1}');
  const cases = [
    [[f, f, 'L', f, '--intended', f, '--appends-only'], /two verdicts/],
    [[f, f, 'L'], /want 4 positionals/],
    [[f, f, 'L', f, '--record'], /--record given without a value/],
    [[f, path.join(tmp, 'absent.json'), 'L', f], /after not readable/],
    [[f, f, 'L', f, '--intended', bad], /want \{"paths"/],
    [[f, f, 'L', f, '--wat'], /unknown flag --wat/],
  ];
  const w = (n, body) => { const p = path.join(tmp, n); fs.writeFileSync(p, body); return p; };
  cases.push(
    [[w('trunc.json', '{'), f, 'L', f, '--appends-only'], /before is not valid UTF-8 JSON/],
    [[f, w('list.json', '[]'), 'L', f], /after must be a JSON object/],
    [[w('pdnull.json', '{"planDecisions": null}'), f, 'L', f], /before: planDecisions must be a JSON list/],
    [[f, f, 'L', f, '--intended', w('int-trunc.json', '{"paths"')], /intended file is not valid UTF-8 JSON/],
    [[w('id-list.json', '{"planDecisions": [{"id": [1]}]}'), path.join(tmp, 'id-list.json'), 'L', f], /^REFUSED — could not finish: TypeError: [^\n]*\(exit 2; TITAN_DEBUG=1 prints the stack\)\n$/],   // an unhashable id
    // round 3 (verify2 M9): a repeated id would hide a change to its first entry ("appends only: YES"): refused.
    [[w('dup-a.json', '{"planDecisions": [{"id": "C1", "r": "x"}, {"id": "C1", "r": "y"}]}'), w('dup-b.json', '{"planDecisions": [{"id": "C1", "r": "CHANGED"}, {"id": "C1", "r": "y"}]}'), 'L', f, '--appends-only'], /\/planDecisions: a list keyed by id repeats an id/],
    [[w('dup-c0.json', '{"x": {"l": [{"id": 1}]}}'), w('dup-c.json', '{"x": {"l": [{"id": 1}, {"id": 1}]}}'), 'L', f], /\/x\/l: a list keyed by id repeats an id/],
    // round 4 (verify3 M1): the repeat on the BEFORE side only (the after side is clean) is refused too.
    [[w('dup-d0.json', '{"planDecisions": [{"id": "C1", "r": "x"}, {"id": "C1", "r": "y"}]}'), w('dup-d.json', '{"planDecisions": [{"id": "C1", "r": "y"}]}'), 'L', f, '--appends-only'], /\/planDecisions: a list keyed by id repeats an id/],
    // the one top-level catch-all: an error no guard planned for (JSON nested past the recursion limit) is exit 2 too
    // (as in the plan-prose test above: a build that parses all 100000 levels refuses the list by its type guard instead)
    [[w('deep.json', '['.repeat(100000) + ']'.repeat(100000)), f, 'L', f], DEEP_JDIFF],
  );
  for (const [args, re] of cases) {
    const r = py(interp, JDIFF, args);
    assert.equal(r.status, 2, `${args.join(' ')}: ${r.stdout}${r.stderr}`);
    assert.match(r.stderr, re);
    assert.equal(r.stdout, '', args.join(' '));
  }
});

// Local-history goldens: the "before" expectations.json of each record is reachable only through the wave-55 PR ref
// (CI clones at depth 1 and skips). The rows, shas and flags live in goldens.json; each one is reproduced byte for byte.
function historyGolden(t, row) {
  const interp = pythonOrSkip(t, { modules: [] }); if (!interp) return;
  for (const sha of row.commits) if (!gitCommitOrSkip(t, sha)) return;
  const d = fs.mkdtempSync(path.join(tmp, 'hist-'));
  const materialize = spec => {                                   // "HEAD" → the tracked file; "<sha>" → git show into tmp
    const [rev, rel] = spec.split(':');
    if (rev === 'HEAD') return path.join(REPO_ROOT, rel);
    const out = path.join(d, `${rev}-${path.basename(rel)}`);
    const r = spawnSync('git', ['--no-optional-locks', '-C', REPO_ROOT, 'show', `${rev}:${rel}`], { maxBuffer: 64 << 20 });
    assert.equal(r.status, 0, String(r.stderr));
    fs.writeFileSync(out, r.stdout);
    return out;
  };
  const args = [materialize(row.before), materialize(row.after), row.label, materialize(row.generator), ...row.flags];
  const r = py(interp, JDIFF, args);
  assert.equal(r.status, row.exit, r.stderr);
  assert.ok(Buffer.from(r.stdout).equals(fs.readFileSync(path.join(REPO_ROOT, row.record))), `${row.record} not reproduced`);
}

test('local-history golden: wave55-plan/fix-r4.expectations-diff.txt IDENTICAL (plain format)', t => historyGolden(t, GOLDENS.diffRecords[0]));
test('local-history golden: wave55-plan/stage1-regen.expectations-diff.txt IDENTICAL (appends-only format)', t => historyGolden(t, GOLDENS.diffRecords[1]));
test('local-history golden: wave55-plan/stage2-regen.expectations-diff.txt IDENTICAL (appends-only format)', t => historyGolden(t, GOLDENS.diffRecords[2]));
