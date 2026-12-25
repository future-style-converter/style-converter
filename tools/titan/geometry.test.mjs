// tools/titan/geometry.test.mjs — the driver for the shared geometry gate (tools/titan/geometry/).
//
// Why a JS driver for a Python package: CI and the wave sweep run only the unquoted glob tools/titan/*.test.mjs, so the
// Python cases are listed HERE as literals (the "# tests" count must not depend on whether Python, PIL or a run dir is
// present) and each is spawned as one `python -B -m unittest <id>`; a discovery test checks the literal list against the
// interpreter's own when PIL + numpy are present.
//
// Kinds (see tools/titan/results/shared-toolkit/geometry/_note.md for the full table):
//   - unit (CI): usage through a symlink, forward use (no wave literal; a synthetic plan for a wave that does not exist),
//     refusals, the data module verbatim pin, the stdlib Python cases;
//   - differential (CI): the frozen per-wave gate (copied into a scratch mirror, numpy / PIL stubbed because its residual
//     engine imports them at load and never reaches a pixel here) vs gate.py on one synthetic tree, stdout + JSON + exit;
//   - pixel Python cases (PIL + numpy; skip on CI);
//   - local-run goldens: the frozen gate / residual read vs the shared ones on real runs from a scratch mirror, and the
//     committed wave record by a named projection. Run ids and every frozen path live in fixtures/geometry/goldens.json.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { TITAN_DIR, REPO_ROOT } from './gate-common.mjs';
import { pythonOrSkip, localRunOrSkip, localTreeOrSkip } from './gate-testkit.mjs';

const GEOM = path.join(TITAN_DIR, 'geometry');
const GATE = path.join(GEOM, 'gate.py');
const RCLI = path.join(GEOM, 'residual_cli.py');
const FIX = path.join(TITAN_DIR, 'fixtures', 'geometry');
const GOLDENS_FILE = path.join(FIX, 'goldens.json');
const G = JSON.parse(fs.readFileSync(GOLDENS_FILE, 'utf8'));
const rel = p => path.join(REPO_ROOT, p);
const SPECS = rel(G.specs);
const FROZEN_GATE = rel(G.frozen.gate);
const FROZEN_RESIDUAL = rel(G.frozen.residual);
// Synthetic runs never inherit the campaign roots: every root is passed explicitly.
const BASE_ENV = Object.fromEntries(Object.entries(process.env).filter(([k]) => !['TITAN_RUNS_ROOT', 'TITAN_TREE_ROOT'].includes(k)));
const PYENV = { ...BASE_ENV, PYTHONDONTWRITEBYTECODE: '1', PYTHONIOENCODING: 'utf-8' };

const STDLIB_CASES = [
  'tests.test_captures.Layout.test_capture_path',
  'tests.test_captures.Layout.test_cell_strips_html_only_when_present',
  'tests.test_captures.Layout.test_paths_order',
  'tests.test_captures.Layout.test_refs_dir',
  'tests.test_captures.RunId.test_run_id_names_the_dir_by_its_own_name',
  'tests.test_plancheck.Shapes.test_every_problem_is_named',
  'tests.test_plancheck.Shapes.test_load_plan_names_why_a_file_is_not_a_plan',
  'tests.test_protocol.FindLine.test_contiguous_tokens_only',
  'tests.test_protocol.FindLine.test_offsets',
  'tests.test_protocol.FindLine.test_short_line',
  'tests.test_protocol.Helpers.test_norm_and_script_of',
  'tests.test_protocol.Verdict.test_contains_and_padding',
  'tests.test_protocol.Verdict.test_last_hit_wins',
  'tests.test_protocol.Verdict.test_missing_is_unmeasured',
  'tests.test_residual_stdlib.Read.test_also_sources',
  'tests.test_residual_stdlib.Read.test_missing_run_then_base',
  'tests.test_residual_stdlib.Read.test_no_spec',
  'tests.test_residual_stdlib.Specs.test_check_names_every_shape_it_refuses',
  'tests.test_residual_stdlib.Specs.test_check_refuses_what_the_engine_would_crash_on',
  'tests.test_residual_stdlib.Specs.test_extend_refuses_a_redefined_class',
  'tests.test_residual_stdlib.Specs.test_extended_classes_do_not_outlive_the_read',
  'tests.test_residual_stdlib.Specs.test_load_requires_specs',
  'tests.test_residual_stdlib.Specs.test_load_turns_every_failure_into_a_specs_error',
  'tests.test_residual_stdlib.Specs.test_specs_module_equals_frozen_declarations',
  'tests.test_residual_stdlib.Specs.test_specs_module_loads',
];
const PIXEL_CASES = [
  'tests.test_engine.ReadCell.test_decided_picture_source_wired_through_windows_also',
  'tests.test_engine.ReadCell.test_png_pair_ok_and_fail_lines',
  'tests.test_engine.ReadCell.test_specs_module_classes_are_registered',
  'tests.test_engine.Reads.test_decided_picture_accepted_inside_a_window',
  'tests.test_engine.Reads.test_hole_in_a_shape_that_did_not_move',
  'tests.test_engine.Reads.test_identity_reads_zero',
  'tests.test_engine.Reads.test_moved_shape_vacates_to_background_only',
  'tests.test_engine.Reads.test_non_class_colour_inside_a_rect_zone',
  'tests.test_engine.Reads.test_paint_outside_the_zone',
  'tests.test_engine.Reads.test_second_component_in_a_window',
  'tests.test_engine.Reads.test_size_mismatch_counts_every_pixel',
  'tests.test_frozen_parity.Parity.test_bands_and_paths_equal_geometry_common',
  'tests.test_frozen_parity.Parity.test_read_arrays_equals_frozen_on_every_declared_cell',
];

const py = (exe, args, opts = {}) => spawnSync(exe, ['-B', ...args], { encoding: 'utf8', env: PYENV, maxBuffer: 64 << 20, ...opts });
const write = (f, s) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, s); };
// Every temp tree this file makes is removed when the test process exits (a local-golden run makes three 2 MB mirrors).
const TMP = [];
process.on('exit', () => { for (const d of TMP) fs.rmSync(d, { recursive: true, force: true }); });
const tmpdir = tag => { const d = fs.mkdtempSync(path.join(os.tmpdir(), `geometry-${tag}-`)); TMP.push(d); return d; };

// ── the synthetic tree ───────────────────────────────────────────────────────────────────────────────────────────────
// One generic stdlib probe: it prints the lines its <name>.lines.json lists for the run (argv[1]) and exits as told; `{base}`
// in a line is the base it was handed (argv[2]), so a read-out shows which base spelling reached the probe.
const PROBE = `import json, os, sys
here = os.path.dirname(os.path.abspath(__file__))
with open(os.path.join(here, os.path.basename(__file__).split('.')[0] + '.lines.json')) as fh:
    table = json.load(fh)
row = table.get(sys.argv[1], table['*'])
print('\\n'.join(row['lines']).replace('{base}', sys.argv[2] if len(sys.argv) > 2 else '-'))
sys.stderr.write(row.get('err', ''))
sys.exit(row.get('exit', 0))
`;
const ALPHA = {
  'synth-open': { lines: ['A1 web → GEOMETRY OK', 'A1 ios → GEOMETRY OK', 'A2 android → GEOMETRY WRONG (pre)', 'A3 web → GEOMETRY WRONG (x)',
    'A4 web → GEOMETRY WRONG (old)', 'A5 web vs {base} → GEOMETRY OK'] },
  'synth-empty': { lines: ['A1 web MISSING', 'A1 ios MISSING', 'A2 android MISSING', 'A3 web MISSING', 'A4 web MISSING', 'A5 web MISSING'] },
  '*': { lines: ['A1 web → GEOMETRY OK', 'A1   ios  → GEOMETRY WRONG (moved)', 'run-x A2 android | m 3 → GEOMETRY OK',
    'A3 web → GEOMETRY OK', 'A4 web → GEOMETRY OK', 'A5 web vs {base} → GEOMETRY OK'] },
};
const BETA = {
  'synth-open': { lines: ['B1 android → GEOMETRY WRONG (pre)', 'B2 android → GEOMETRY OK'] },
  'synth-broken': { lines: ['B1 android MISSING', 'B2 android → GEOMETRY OK'], exit: 1, err: 'ref row not OK\n' },
  '*': { lines: ['B1 android → GEOMETRY WRONG (still)', 'B2 android → GEOMETRY OK'] },
};
// cells: gating / tally keys name cells the residual specs declare (the frozen engine's own for the differential).
function makePlan(interp, cells, extra = {}) {
  return {
    wave: 97, base: 'synth-open', interpreter: `${interp} -B`,
    lanes: {
      'L1-alpha': { geometryProbes: [{
        cmd: `${interp} -B probes/alpha.geometry.py <run> <base>`,
        expect: { 'A1 web': '→ GEOMETRY OK', 'A1 ios': '→ GEOMETRY OK', 'A2 android': '→ GEOMETRY OK', 'A3 web': '→ GEOMETRY OK',
          'A4 web': '→ GEOMETRY OK', 'A5 web': '→ GEOMETRY OK' },
        keyCells: { 'A1 web': 'css-a/a1.html web', 'A1 ios': 'css-a/a1.html ios', 'A2 android': cells.gatingA, 'A3 web': 'css-a/a3.html web',
          'A4 web': 'css-a/a4.html web', 'A5 web': 'css-a/a5.html web' },
        gating: { 'A2 android': 'U1' }, withdrawn: { 'A4 web': 'U9 reverted' }, report: ['A3 web'], contains: { 'A5 web': 'vs <base>' },
      }] },
      'L2-beta': { geometryProbes: [{
        cmd: `${interp} -B probes/beta.geometry.py <run>`,
        expect: { 'B1 android': '→ GEOMETRY OK', 'B2 android': '→ GEOMETRY OK' },
        keyCells: { 'B1 android': cells.gatingB, 'B2 android': cells.tally },
        gating: { 'B1 android': 'U2' },
      }] },
      'L3-empty': {},
    },
    pictureCorrectTally: { full: [{ cell: cells.tally, keys: ['beta.geometry.py B2 android'] }] },
    ...extra,
  };
}
// The frozen engine's own cells (so the frozen gate does not refuse) — read from its SPECS by name in the specs module.
const FROZEN_CELLS = { gatingA: 'selectors/dir-style-02a.html android', gatingB: 'css-text/bidi/bidi-tab-001.html android',
  tally: 'filter-effects/backdrop-filter-clip-rect.html android' };
const SYNTH_CELLS = { gatingA: 'css-b/a2.html android', gatingB: 'css-b/b1.html android', tally: 'css-b/b2.html android' };

function makeTree(interp) {
  const root = tmpdir('synth');
  const runs = path.join(root, 'runs');
  for (const r of ['synth-open', 'synth-final', 'synth-broken']) for (const s of ['css-a', 'selectors']) fs.mkdirSync(path.join(runs, r, 'sections', s), { recursive: true });
  fs.mkdirSync(path.join(runs, 'synth-empty', 'sections'), { recursive: true });   // a run that captured nothing
  const tree = path.join(root, 'mirror');
  write(path.join(tree, 'probes', 'alpha.geometry.py'), PROBE); write(path.join(tree, 'probes', 'alpha.lines.json'), JSON.stringify(ALPHA));
  write(path.join(tree, 'probes', 'beta.geometry.py'), PROBE); write(path.join(tree, 'probes', 'beta.lines.json'), JSON.stringify(BETA));
  // Scratch mirror for the frozen gate: a COPY of it and its residual engine, runs linked in (CONTRACT §2).
  write(path.join(tree, G.frozen.gate), fs.readFileSync(FROZEN_GATE)); write(path.join(tree, G.frozen.residual), fs.readFileSync(FROZEN_RESIDUAL));
  fs.symlinkSync(runs, path.join(tree, 'tools', 'titan', 'runs'));
  // Stubs that let the frozen residual engine LOAD without numpy / PIL (it only builds lambdas at import).
  write(path.join(root, 'stubs', 'numpy', '__init__.py'), ''); write(path.join(root, 'stubs', 'PIL', '__init__.py'), '');
  write(path.join(root, 'stubs', 'PIL', 'Image.py'), '');
  // A numpy that refuses to load: proves a gate path never imported the engine.
  write(path.join(root, 'blocked', 'numpy', '__init__.py'), 'raise ImportError("numpy blocked by geometry.test.mjs")\n');
  const plan = (name, p) => { const f = path.join(root, name); write(f, JSON.stringify(p, null, 1)); return f; };
  return { root, runs, tree, plan };
}
const snapshot = dir => {
  const out = [];
  const walk = d => { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const p = path.join(d, e.name); if (e.isDirectory()) walk(p); else out.push(p); } };
  walk(dir); return out.sort();
};

// ── usage, forward use, the data pin ──────────────────────────────────────────────────────────────────────────────────
for (const [name, script, usage] of [['gate.py', GATE, 'usage: gate.py'], ['residual_cli.py', RCLI, 'usage: residual_cli.py']]) {
  test(`usage: ${name} launched through a symlink in os.tmpdir() with no arguments exits 2 with its usage line`, t => {
    const exe = pythonOrSkip(t); if (!exe) return;
    const link = path.join(tmpdir('link'), name);
    fs.symlinkSync(script, link);                       // a symlinked launch must still find geomlib and gate_common
    const r = py(exe, [link], { cwd: os.tmpdir() });
    assert.equal(r.status, 2, r.stderr);
    assert.ok(r.stderr.startsWith(usage), r.stderr);
  });
}

test('forward use: no wave literal on a code line of the geometry package (comment lines only)', () => {
  const files = snapshot(GEOM).filter(f => f.endsWith('.py'));
  assert.ok(files.length >= 10, `found ${files.length} python files`);
  const hits = [];
  for (const f of files) {
    fs.readFileSync(f, 'utf8').split('\n').forEach((l, i) => {
      if (/wave[0-9]{2}/.test(l) && !l.trim().startsWith('#')) hits.push(`${path.relative(TITAN_DIR, f)}:${i + 1}: ${l.trim()}`);
    });
  }
  assert.deepEqual(hits, []);
});

test('data: the specs module is the frozen engine file\'s declaration block, verbatim', () => {
  const [a, b] = G.frozen.residualDataLines;
  const frozen = fs.readFileSync(FROZEN_RESIDUAL, 'utf8').split('\n').slice(a - 1, b);
  const mine = fs.readFileSync(SPECS, 'utf8').split('\n');
  const marker = mine.findIndex(l => l.startsWith('# ---- verbatim from'));
  assert.ok(marker > 0, 'marker line present');
  assert.deepEqual(mine.slice(marker + 1, mine.length - 1), frozen);
  assert.equal(mine[mine.length - 1], '', 'ends in one newline');
});

test('forward use: a synthetic plan for a wave that does not exist (--exp) runs end to end, base and specs from the plan', t => {
  const exe = pythonOrSkip(t); if (!exe) return;
  const T = makeTree(exe);
  write(path.join(T.tree, 'specs', 'synth_specs.py'), `SPECS = {c: {'zone': [('mask', ['green'], 0)], 'ink': ['green']} for c in ${JSON.stringify(Object.values(SYNTH_CELLS))}}\n`);
  const plan = T.plan('plan.json', makePlan(exe, SYNTH_CELLS, { geometryGate: { residualSpecs: 'specs/synth_specs.py' } }));
  const before = snapshot(T.tree);
  const jf = path.join(T.root, 'out.json');
  const r = py(exe, [GATE, 'synth-final', '--exp', plan, '--tree-root', T.tree, '--runs-root', T.runs, '--json', jf],
    { cwd: T.root, env: { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') } });
  assert.equal(r.status, 1, r.stdout + r.stderr);       // B1 is a gating FAIL
  assert.match(r.stdout, /^geometry-gate synth-final \(base synth-open\): 8 keys — PASS 4 · FAIL 2 \(gating 1\) · UNMEASURED 2 \(gating 1\)/m);
  assert.match(r.stdout, /^!! L2-beta +beta\.geometry\.py +B1 android +FAIL +\[GATING -> revert U2\]$/m);
  assert.match(r.stdout, /^!c L1-alpha .*A1 ios +FAIL/m);
  assert.match(r.stdout, /^ \? L1-alpha .*A2 android +UNMEASURED/m);
  assert.match(r.stdout, /residual: capture MISSING \(run css-b\/a2\.html android\)/);
  assert.match(r.stdout, /^revert rule 4 names: L2-beta U2$/m);
  const j = JSON.parse(fs.readFileSync(jf, 'utf8'));
  assert.deepEqual([j.run, j.base, j.rows.length, j.gatingFail, j.gatingUnmeasured, j.selfCheckFail], ['synth-final', 'synth-open', 8, 1, 1, 0]);
  assert.deepEqual(snapshot(T.tree), before, 'the gate wrote nothing into the tree');
});

// ── differential (CI): the frozen gate vs gate.py on one synthetic tree ───────────────────────────────────────────────
const DIFF = [
  ['mixed verdicts, a gating FAIL (exit 1)', ['synth-final', '--base', 'synth-open'], null, 1],
  ['--sections: other sections NOT PROBED, an unscoped probe not run', ['synth-final', '--base', 'synth-open', '--sections', 'css-a'], null, 0],
  ['--self-test on the identity pair holds (exit 0)', ['synth-open', '--base', 'synth-open', '--self-test', '--lanes', 'L1'], null, 0],
  ['--self-test violations (a tally control UNMEASURED) fail it (exit 1)', ['synth-open', '--base', 'synth-open', '--self-test'], null, 1],
  ['a probe exiting non-zero is a SELF-CHECK failure (exit 1)', ['synth-broken', '--base', 'synth-open', '--lanes', 'L2'], null, 1],
  ['a gating key UNMEASURED and no gating FAIL exits 3', ['synth-final', '--base', 'synth-open', '--lanes', 'L1'], null, 3],
  ['an unknown --sections entry is refused (exit 2)', ['synth-final', '--base', 'synth-open', '--sections', 'nope,css-a'], null, 2],
  ['a STALE plan (gating key of a reverted unit) is refused (exit 2)', ['synth-final', '--base', 'synth-open'], { probeDecisions: { reverted: [{ lane: 'L2-beta', unit: 'U2' }] } }, 2],
  ['a lane with no probes in scope: 0 keys is refused (exit 2)', ['synth-final', '--base', 'synth-open', '--lanes', 'L3'], null, 2],
];
for (const [name, args, extra, exit] of DIFF) {
  test(`differential (CI): ${name} — frozen gate and gate.py byte-equal`, t => {
    const exe = pythonOrSkip(t); if (!exe) return;
    const T = makeTree(exe);
    const plan = T.plan('plan.json', makePlan(exe, FROZEN_CELLS, extra || {}));
    const env = { ...PYENV, PYTHONPATH: path.join(T.root, 'stubs') };
    const fj = path.join(T.root, 'frozen.json'), sj = path.join(T.root, 'shared.json');
    const fr = py(exe, [path.join(T.tree, G.frozen.gate), ...args, '--exp', plan, '--json', fj], { cwd: T.root, env });
    const sh = py(exe, [GATE, ...args, '--exp', plan, '--json', sj, '--tree-root', T.tree, '--runs-root', T.runs, '--residual-specs', SPECS], { cwd: T.root, env });
    assert.equal(fr.status, exit, `frozen: ${fr.stdout}${fr.stderr}`);
    assert.equal(sh.status, fr.status, sh.stdout + sh.stderr);
    assert.equal(sh.stdout, fr.stdout);
    assert.equal(sh.stderr, fr.stderr);
    assert.equal(fs.existsSync(sj), fs.existsSync(fj));
    if (fs.existsSync(fj)) assert.equal(fs.readFileSync(sj, 'utf8'), fs.readFileSync(fj, 'utf8'));
  });
}

// ── refusals that no record pins (shared gate only) ───────────────────────────────────────────────────────────────────
const REFUSALS = [
  ['no plan named', T => ['synth-final', '--base', 'synth-open'], 'stderr', 'no plan named'],
  ['--exp and --wave together', T => ['synth-final', '--exp', T.planFile, '--wave', '97'], 'stderr', 'not both'],
  ['a flag given without its value', T => ['synth-final', '--exp', T.planFile, '--base'], 'stderr', '--base given without a value'],
  ['no --base and no "base" in the plan', T => ['synth-final', '--exp', T.plan('nobase.json', { ...makePlan(T.exe, SYNTH_CELLS), base: undefined })], 'stderr', 'has no "base" key'],
  ['--base equal to the run without --self-test', T => ['synth-open', '--exp', T.planFile], 'stdout', 'is the run itself'],
  ['a --base with no sections/ directory', T => ['synth-final', '--exp', T.planFile, '--base', 'synth-gone'], 'stdout', '--base synth-gone has no sections/ directory'],
  ['gating / tally keys with no residual declaration', T => ['synth-final', '--exp', T.planFile, '--residual-specs', null], 'stdout', 'without a residual declaration (no --residual-specs SPECS)'],
  ['an empty --lanes entry', T => ['synth-final', '--exp', T.planFile, '--lanes', 'L1,'], 'stdout', 'REFUSED — unknown scope'],
  ['keys without keyCells', T => { const p = makePlan(T.exe, SYNTH_CELLS); delete p.lanes['L1-alpha'].geometryProbes[0].keyCells['A3 web']; return ['synth-final', '--exp', T.plan('nocell.json', p)]; }, 'stdout', "keys without keyCells ['A3 web']"],
  ['a probe cmd off the pinned interpreter', T => { const p = makePlan(T.exe, SYNTH_CELLS); p.lanes['L2-beta'].geometryProbes[0].cmd = 'python9 -B probes/beta.geometry.py <run>'; return ['synth-final', '--exp', T.plan('offinterp.json', p)]; }, 'stdout', 'off the pinned interpreter'],
  ['a second positional argument', T => ['synth-final', 'extra', '--exp', T.planFile], 'stderr', 'usage: gate.py'],
];
for (const [name, build, stream, text] of REFUSALS) {
  test(`refusal (exit 2): ${name}`, t => {
    const exe = pythonOrSkip(t); if (!exe) return;
    const T = makeTree(exe);
    T.exe = exe;
    write(path.join(T.tree, 'specs', 'synth_specs.py'), `SPECS = {c: {'zone': [], 'ink': []} for c in ${JSON.stringify(Object.values(SYNTH_CELLS))}}\n`);
    T.planFile = T.plan('plan.json', makePlan(exe, SYNTH_CELLS));
    let args = build(T);
    // Every refusal runs with explicit roots and the synthetic specs, unless the case removes them (null).
    const defaults = { '--tree-root': T.tree, '--runs-root': T.runs, '--residual-specs': path.join(T.tree, 'specs', 'synth_specs.py') };
    for (const [k, v] of Object.entries(defaults)) {
      const i = args.indexOf(k);
      if (i >= 0 && args[i + 1] === null) args = [...args.slice(0, i), ...args.slice(i + 2)];
      else if (i < 0) args = [...args, k, v];
    }
    const r = py(exe, [GATE, ...args], { cwd: T.root, env: { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') } });
    assert.equal(r.status, 2, r.stdout + r.stderr);
    assert.ok(r[stream].includes(text), `${stream}: ${r[stream]}`);
  });
}

// Closing step (no-geometry wave, cross/forward-use-chain-2.md N1): a plan plan-build marked geometryGate.notApplicable
// is still refused at 0 keys (exit 2, no record: a gate asked to judge nothing must not pass); only the one line gains a
// hint saying where that wave's R6 went. Without the flag (or with an empty one) the line is the frozen line, unchanged.
test('refusal (exit 2): 0 keys in scope of a plan that declares no geometry key — the line carries the not-applicable hint, no record', t => {
  const exe = pythonOrSkip(t); if (!exe) return;
  const T = makeTree(exe);
  const base = { wave: 97, base: 'synth-open', interpreter: `${exe} -B`, lanes: { 'L1-alpha': { geometryProbes: [] }, 'L2-beta': {} } };
  const LINE = 'REFUSED — 0 keys in scope (lanes all, sections all): nothing was gated, and that is not a pass';
  const HINT = '; this plan declares no geometry key: the read-outs skip the gate (R6 not applicable)';
  for (const [name, gg, want] of [['flag set', { notApplicable: 'the plan declares no geometry key' }, LINE + HINT],
    ['no flag', undefined, LINE], ['an empty flag', { notApplicable: '' }, LINE], ['a flag that is not a string', { notApplicable: true }, LINE]]) {
    const plan = T.plan(`na-${name.replace(/\W+/g, '-')}.json`, gg === undefined ? base : { ...base, geometryGate: gg });
    const jf = path.join(T.root, 'na.json');
    const r = py(exe, [GATE, 'synth-final', '--exp', plan, '--tree-root', T.tree, '--runs-root', T.runs, '--json', jf],
      { cwd: T.root, env: { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') } });
    assert.equal(r.status, 2, `${name}: ${r.stdout}${r.stderr}`);
    assert.equal(r.stdout, `${want}\n`, name);
    assert.equal(r.stderr, '', name);
    assert.equal(fs.existsSync(jf), false, `${name}: no record is written`);
  }
});

// ── unusable inputs (exit 2 before any probe runs, never a traceback with exit 1) and run spellings ───────────────────
const BAD_SPECS = {
  syntax: 'SPECS = {\n',
  noplatform: `SPECS = {'css-b/a2.html': {'zone': [], 'ink': []}}\n`,
  undeclaredClass: `SPECS = {c: {'zone': [('mask', ['nosuch'], 0)], 'ink': []} for c in CELLS}\n`,
  noInk: `SPECS = {c: {'zone': []} for c in CELLS}\n`,
  redefine: `PRED = {'white': len}\nSPECS = {c: {'zone': [], 'ink': []} for c in CELLS}\n`,
  inkList: `SPECS = {c: {'zone': [], 'ink': [['green']]} for c in CELLS}\n`,
  alsoInt: `WINDOWS_ALSO = 5\nSPECS = {c: {'zone': [], 'ink': []} for c in CELLS}\n`,
  sysExit: `import sys\nsys.exit(0)\n`,
};
const UNUSABLE = [
  ['an absent run', T => ['synth-gone', '--exp', T.planFile], 'stdout', 'REFUSED — run synth-gone has no sections/ directory (looked under: '],
  ['a run given as a path the probes cannot read', T => { const d = path.join(T.root, 'elsewhere', 'synth-final'); fs.mkdirSync(path.join(d, 'sections'), { recursive: true }); return [d, '--exp', T.planFile]; }, 'stdout', 'is not a run the probes can read'],
  // A --runs-root holding a run of the same NAME as a different dir under the tree's runs: the gate would read
  // runs2/synth-final while the probes read <tree>/tools/titan/runs/synth-final — refused, never read by half.
  ['a --runs-root whose run is a same-named but different dir from the tree\'s', T => { const r2 = path.join(T.root, 'runs2'); for (const r of ['synth-final', 'synth-open']) fs.mkdirSync(path.join(r2, r, 'sections', 'css-a'), { recursive: true }); return ['synth-final', '--exp', T.planFile, '--runs-root', r2]; }, 'stdout', 'REFUSED — run synth-final is not a run the probes can read'],
  ['the identity pair spelled another way',T => ['synth-open', '--exp', T.planFile, '--base', 'synth-open/'], 'stdout', 'resolves to the same run dir'],
  ['an empty --base value', T => ['synth-final', '--exp', T.planFile, '--base', ''], 'stderr', '--base given an empty value'],
  ['a blank --base value', T => ['synth-final', '--exp', T.planFile, '--base', '  '], 'stderr', '--base given an empty value'],
  ['--wave of an absent plan prints the plan as typed', T => ['synth-final', '--wave', '99'], 'stderr', 'REFUSED — plan not found: tools/titan/results/wave99-plan/expectations.json\n'],
  ['a plan that is not JSON', T => { const f = path.join(T.root, 'bad.json'); write(f, '{"lanes": '); return ['synth-final', '--exp', f]; }, 'stderr', 'is not JSON'],
  ['a plan path that is a directory', T => ['synth-final', '--exp', T.tree], 'stderr', 'cannot be read'],
  ['a plan without "interpreter"', T => ['synth-final', '--exp', T.plan('p.json', { ...makePlan(T.exe, SYNTH_CELLS), interpreter: undefined })], 'stderr', 'no "interpreter" string'],
  ['a plan without "lanes"', T => ['synth-final', '--exp', T.plan('p.json', { ...makePlan(T.exe, SYNTH_CELLS), lanes: undefined })], 'stderr', 'no "lanes" object'],
  ['a tally entry without "keys"', T => ['synth-final', '--exp', T.plan('p.json', makePlan(T.exe, SYNTH_CELLS, { pictureCorrectTally: { full: [{ cell: 'x' }] } }))], 'stderr', 'pictureCorrectTally.full: every entry needs a "keys" list'],
  ['a reverted decision without "lane"', T => ['synth-final', '--exp', T.plan('p.json', makePlan(T.exe, SYNTH_CELLS, { probeDecisions: { reverted: [{ unit: 'U2' }] } }))], 'stderr', '"lane" and "unit" strings'],
  ['a --tree-root that does not exist', T => ['synth-final', '--exp', T.planFile, '--tree-root', path.join(T.root, 'gone')], 'stderr', 'is not a directory'],
  ['--json into a missing directory', T => ['synth-final', '--exp', T.planFile, '--json', path.join(T.root, 'gone', 'x.json')], 'stderr', 'cannot be written (FileNotFoundError)'],
  ['--json onto a directory', T => ['synth-final', '--exp', T.planFile, '--json', T.tree], 'stderr', 'cannot be written (IsADirectoryError)'],
  ['--json into a read-only directory', T => { const d = path.join(T.root, 'ro'); fs.mkdirSync(d); fs.chmodSync(d, 0o555); return ['synth-final', '--exp', T.planFile, '--json', path.join(d, 'x.json')]; }, 'stderr', 'cannot be written (PermissionError)'],
  ['--json onto a read-only file', T => { const f = path.join(T.root, 'ro.json'); write(f, 'kept'); fs.chmodSync(f, 0o444); return ['synth-final', '--exp', T.planFile, '--json', f]; }, 'stderr', 'cannot be written (PermissionError)'],
  ['a --residual-specs file that does not exist', T => ['synth-final', '--exp', T.planFile, '--residual-specs', path.join(T.root, 'gone.py')], 'stdout', 'cannot be read (FileNotFoundError)'],
  ['a specs module with a syntax error', T => ['synth-final', '--exp', T.planFile, '--residual-specs', T.specs('syntax')], 'stdout', 'failed to load (SyntaxError'],
  ['a specs cell with no platform token', T => ['synth-final', '--exp', T.plan('p.json', makePlan(T.exe, { ...SYNTH_CELLS, gatingA: 'css-b/a2.html' })), '--residual-specs', T.specs('noplatform')], 'stdout', 'a cell is "<section>/<test> <web|ios|android>"'],
  ['a spec naming an undeclared class', T => ['synth-final', '--exp', T.planFile, '--residual-specs', T.specs('undeclaredClass')], 'stdout', "class 'nosuch' is not defined"],
  ['a spec without "ink"', T => ['synth-final', '--exp', T.planFile, '--residual-specs', T.specs('noInk')], 'stdout', "no 'ink'"],
  ['a specs module redefining a class', T => ['synth-final', '--exp', T.planFile, '--residual-specs', T.specs('redefine')], 'stdout', "redefine existing colour classes ['white']"],
  ['a spec whose ink holds a list (a type the check never foresaw)', T => ['synth-final', '--exp', T.planFile, '--residual-specs', T.specs('inkList')], 'stdout', 'cannot be checked (TypeError'],
  ['a specs module whose WINDOWS_ALSO is an int', T => ['synth-final', '--exp', T.planFile, '--residual-specs', T.specs('alsoInt')], 'stdout', 'cannot be checked (TypeError'],
  ['a specs module that calls sys.exit(0)', T => ['synth-final', '--exp', T.planFile, '--residual-specs', T.specs('sysExit')], 'stdout', 'failed to load (SystemExit: 0)'],
];
for (const [name, build, stream, text] of UNUSABLE) {
  test(`unusable input (exit 2, no traceback, nothing probed): ${name}`, t => {
    const exe = pythonOrSkip(t); if (!exe) return;
    if (name.includes('read-only') && process.getuid && process.getuid() === 0) { t.skip('root writes through a read-only mode'); return; }
    const T = makeTree(exe);
    T.exe = exe;
    T.specs = kind => { const f = path.join(T.root, `${kind}_specs.py`); write(f, `CELLS = ${JSON.stringify(Object.values(SYNTH_CELLS))}\n${BAD_SPECS[kind]}`); return f; };
    const good = path.join(T.tree, 'specs', 'synth_specs.py');
    write(good, `SPECS = {c: {'zone': [], 'ink': []} for c in ${JSON.stringify(Object.values(SYNTH_CELLS))}}\n`);
    T.planFile = T.plan('plan.json', makePlan(exe, SYNTH_CELLS));
    // A probe that runs leaves a mark: an unusable input must be refused before any probe is spawned.
    const mark = path.join(T.root, 'probed');
    for (const p of ['alpha', 'beta']) { const f = path.join(T.tree, 'probes', `${p}.geometry.py`); write(f, `open(${JSON.stringify(mark)}, 'a').close()\n${fs.readFileSync(f, 'utf8')}`); }
    let args = build(T);
    // A --json the case does not name is a fresh path: the gate's write test must not leave it behind on a refusal.
    const fresh = path.join(T.root, 'fresh.json');
    for (const [k, v] of Object.entries({ '--tree-root': T.tree, '--runs-root': T.runs, '--residual-specs': good, '--json': fresh })) if (!args.includes(k)) args = [...args, k, v];
    const r = py(exe, [GATE, ...args], { cwd: T.root, env: { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') } });
    assert.equal(r.status, 2, r.stdout + r.stderr);
    assert.ok(r[stream].includes(text), `${stream}: ${r[stream]}`);
    assert.doesNotMatch(r.stderr, /Traceback/);
    assert.equal(fs.existsSync(mark), false, 'no probe ran');
    assert.equal(fs.existsSync(fresh), false, 'no --json file left behind');
    if (fs.existsSync(path.join(T.root, 'ro.json'))) assert.equal(fs.readFileSync(path.join(T.root, 'ro.json'), 'utf8'), 'kept');
  });
}

const RCLI_UNUSABLE = [
  ['an absent run', T => ['synth-gone', '--base', 'synth-open', '--residual-specs', T.good], 'no run dir with sections/ for "synth-gone" (tried it as a path, then under: '],
  ['an absent base', T => ['synth-final', '--base', 'synth-gone', '--residual-specs', T.good], 'no run dir with sections/ for "synth-gone"'],
  ['a specs module with a syntax error', T => ['synth-final', '--base', 'synth-open', '--residual-specs', T.bad], 'failed to load (SyntaxError'],
  ['an empty --base value', T => ['synth-final', '--base', '', '--residual-specs', T.good], '--base given an empty value'],
];
for (const [name, build, text] of RCLI_UNUSABLE) {
  test(`residual_cli.py unusable input (exit 2 on stderr, no traceback): ${name}`, t => {
    const exe = pythonOrSkip(t); if (!exe) return;
    const T = makeTree(exe);
    T.good = path.join(T.root, 'good.py'); write(T.good, `SPECS = {'css-a/a1.html web': {'zone': [], 'ink': []}}\n`);
    T.bad = path.join(T.root, 'bad.py'); write(T.bad, 'SPECS = {\n');
    const r = py(exe, [RCLI, ...build(T), '--runs-root', T.runs], { cwd: T.root, env: { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') } });
    assert.equal(r.status, 2, r.stdout + r.stderr);
    assert.equal(r.stdout, '', 'no cell line printed');
    assert.ok(r.stderr.startsWith('usage: residual_cli.py') && r.stderr.includes(text), r.stderr);
    assert.doesNotMatch(r.stderr, /Traceback/);
  });
}

test('run spellings: a run and a base given as paths under the tree read exactly what their ids read', t => {
  const exe = pythonOrSkip(t); if (!exe) return;
  const T = makeTree(exe);
  write(path.join(T.tree, 'specs', 's.py'), `SPECS = {c: {'zone': [], 'ink': []} for c in ${JSON.stringify(Object.values(SYNTH_CELLS))}}\n`);
  const plan = T.plan('plan.json', makePlan(exe, SYNTH_CELLS));
  const go = (run, base, jf) => py(exe, [GATE, run, '--base', base, '--exp', plan, '--tree-root', T.tree, '--runs-root', T.runs,
    '--residual-specs', path.join(T.tree, 'specs', 's.py'), '--json', jf], { cwd: T.root, env: { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') } });
  const byId = go('synth-final', 'synth-open', path.join(T.root, 'id.json'));
  const byPath = go(path.join(T.runs, 'synth-final'), path.join(T.runs, 'synth-open') + '/', path.join(T.root, 'path.json'));
  assert.equal(byId.status, 1, byId.stdout + byId.stderr);
  assert.equal(byPath.status, byId.status, byPath.stdout + byPath.stderr);
  const rows = f => JSON.parse(fs.readFileSync(f, 'utf8')).rows.map(r => [r.key, r.verdict, r.line]);
  // The probes echo the base they were handed (A5's `contains: vs <base>`): by path they must still get the id.
  assert.deepEqual(rows(path.join(T.root, 'path.json')), rows(path.join(T.root, 'id.json')));
  assert.match(byPath.stdout, /PASS 4 · FAIL 2 \(gating 1\) · UNMEASURED 2/);
  // A link outside the tree, under another name, to the tree's run: the probes get the link TARGET's name.
  fs.mkdirSync(path.join(T.root, 'other'));
  fs.symlinkSync(path.join(T.runs, 'synth-final'), path.join(T.root, 'other', 'xx'));
  const byLink = go(path.join(T.root, 'other', 'xx'), 'synth-open', path.join(T.root, 'link.json'));
  assert.equal(byLink.status, byId.status, byLink.stdout + byLink.stderr);
  assert.deepEqual(rows(path.join(T.root, 'link.json')), rows(path.join(T.root, 'id.json')));
});

// The record names the run by its CANONICAL id (verdict-integrity S4): score-gate records ids and adjudicate's GEOMETRY
// PAIR guard compares geometry.run / .base with them as strings, so a run typed as a path must write the id's record.
const SPELLINGS = [
  ['an absolute path', T => [path.join(T.runs, 'synth-final'), path.join(T.runs, 'synth-open')]],
  ['a relative path', T => [path.join('runs', 'synth-final'), path.join('runs', 'synth-open')]],
  ['a trailing slash', T => ['synth-final/', path.join(T.runs, 'synth-open') + '/']],
  ['a symlink alias outside the runs root', T => [path.join(T.root, 'alias', 'af'), path.join(T.root, 'alias', 'ao')]],
  ['a symlink alias inside the runs root', T => ['alias-final', 'alias-open']],
];
function spellingTree(exe) {
  const T = makeTree(exe);
  T.specsFile = path.join(T.tree, 'specs', 's.py');
  write(T.specsFile, `SPECS = {c: {'zone': [], 'ink': []} for c in ${JSON.stringify(Object.values(SYNTH_CELLS))}}\n`);
  T.planFile = T.plan('plan.json', makePlan(exe, SYNTH_CELLS));
  fs.mkdirSync(path.join(T.root, 'alias'));
  for (const [a, r] of [['af', 'synth-final'], ['ao', 'synth-open']]) fs.symlinkSync(path.join(T.runs, r), path.join(T.root, 'alias', a));
  for (const [a, r] of [['alias-final', 'synth-final'], ['alias-open', 'synth-open']]) fs.symlinkSync(path.join(T.runs, r), path.join(T.runs, a));
  T.gate = (run, base, jf, env = { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') }) => py(exe, [GATE, run, '--base', base, '--exp', T.planFile,
    '--tree-root', T.tree, '--runs-root', T.runs, '--residual-specs', T.specsFile, '--json', jf], { cwd: T.root, env });
  return T;
}
test('canonical run id: a run and a base typed as a path, relative, with a trailing slash or through an alias write the id\'s record', t => {
  const exe = pythonOrSkip(t); if (!exe) return;
  const T = spellingTree(exe);
  const idJson = path.join(T.root, 'id.json');
  const byId = T.gate('synth-final', 'synth-open', idJson);
  assert.equal(byId.status, 1, byId.stdout + byId.stderr);
  const rec = fs.readFileSync(idJson, 'utf8');
  assert.deepEqual([JSON.parse(rec).run, JSON.parse(rec).base], ['synth-final', 'synth-open']);
  for (const [name, spell] of SPELLINGS) {
    const [run, base] = spell(T);
    const jf = path.join(T.root, `${name.replace(/\W+/g, '-')}.json`);
    const r = T.gate(run, base, jf);
    assert.equal(r.status, byId.status, `${name}: ${r.stdout}${r.stderr}`);
    assert.equal(fs.readFileSync(jf, 'utf8'), rec, `${name}: the JSON record equals the id's, byte for byte`);
    assert.equal(r.stdout, byId.stdout, `${name}: the read-out (summary line included) equals the id's`);
  }
  // A runs-root entry that is itself a link to a dir outside every root keeps its own id (the name score-gate records).
  fs.mkdirSync(path.join(T.root, 'archive', 'zzz', 'sections'), { recursive: true });
  fs.symlinkSync(path.join(T.root, 'archive', 'zzz'), path.join(T.runs, 'synth-link'));
  fs.symlinkSync(path.join(T.root, 'archive', 'zzz'), path.join(T.runs, 'aaa-link'));   // a second entry for that dir: the typed one wins
  const lf = path.join(T.root, 'link.json');
  const r = T.gate('synth-link', path.join(T.root, 'alias', 'ao'), lf);
  assert.equal(r.status, 1, r.stdout + r.stderr);
  assert.deepEqual([JSON.parse(fs.readFileSync(lf, 'utf8')).run, JSON.parse(fs.readFileSync(lf, 'utf8')).base], ['synth-link', 'synth-open']);
  assert.match(r.stdout, /^geometry-gate synth-link \(base synth-open\): /m);
});

test('canonical run id: the residual read labels a base typed as a path or alias by its id (gate.py and residual_cli.py)', t => {
  const exe = pythonOrSkip(t, { modules: ['PIL', 'numpy'] }); if (!exe) return;
  const T = spellingTree(exe);
  // Both captures of every gating / tally cell present and identical: each residual read is OK, its line names the base.
  const pngs = ['synth-final', 'synth-open'].flatMap(r => ['a2', 'b1', 'b2'].map(c => path.join(T.runs, r, 'sections', 'css-b', 'android-screenshots', `wpt__css-b__${c}.png`)));
  const mk = py(exe, ['-c', 'import sys, os\nfrom PIL import Image\nfor p in sys.argv[1:]:\n    os.makedirs(os.path.dirname(p), exist_ok=True); Image.new("RGB", (8, 8), "white").save(p)', ...pngs]);
  assert.equal(mk.status, 0, mk.stderr);
  const lines = f => JSON.parse(fs.readFileSync(f, 'utf8')).rows.filter(x => x.residual).map(x => x.residual.line);
  const idJson = path.join(T.root, 'id.json');
  const byId = T.gate('synth-final', 'synth-open', idJson, PYENV);
  assert.ok(lines(idJson).length >= 3 && lines(idJson).every(l => l === 'residual 0 / 0 / 0 vs synth-open'), JSON.stringify(lines(idJson)) + byId.stderr);
  const rcli = base => py(exe, [RCLI, 'synth-final', '--base', base, '--residual-specs', T.specsFile, '--runs-root', T.runs], { cwd: T.root, env: PYENV });
  const rId = rcli('synth-open');
  assert.equal(rId.status, 0, rId.stdout + rId.stderr);
  assert.match(rId.stdout, /OK +residual 0 \/ 0 \/ 0 vs synth-open$/m);
  for (const [name, spell] of SPELLINGS) {
    const [run, base] = spell(T);
    const jf = path.join(T.root, `${name.replace(/\W+/g, '-')}.json`);
    T.gate(run, base, jf, PYENV);
    assert.equal(fs.readFileSync(jf, 'utf8'), fs.readFileSync(idJson, 'utf8'), `${name}: gate.py record`);
    const r = rcli(base);
    assert.equal(r.status, 0, `${name}: ${r.stdout}${r.stderr}`);
    assert.equal(r.stdout, rId.stdout, `${name}: residual_cli.py lines`);
  }
  // A base outside every runs root (residual_cli.py reads it; the gate refuses it) is labelled by its own dir name.
  const away = path.join(T.root, 'elsewhere', 'open-copy');
  fs.cpSync(path.join(T.runs, 'synth-open'), away, { recursive: true });
  const r = rcli(away + '/');
  assert.equal(r.status, 0, r.stdout + r.stderr);
  assert.equal(r.stdout, rId.stdout.replaceAll('vs synth-open', 'vs open-copy'));
});

test('identity: the base spelled in another letter case is the run itself where the volume folds case, absent where it does not', t => {
  const exe = pythonOrSkip(t); if (!exe) return;
  const T = makeTree(exe);
  write(path.join(T.tree, 'specs', 's.py'), `SPECS = {c: {'zone': [], 'ink': []} for c in ${JSON.stringify(Object.values(SYNTH_CELLS))}}\n`);
  const folds = fs.existsSync(path.join(T.runs, 'SYNTH-OPEN'));
  const r = py(exe, [GATE, 'synth-open', '--base', 'SYNTH-OPEN', '--exp', T.plan('plan.json', makePlan(exe, SYNTH_CELLS)), '--tree-root', T.tree,
    '--runs-root', T.runs, '--residual-specs', path.join(T.tree, 'specs', 's.py')], { cwd: T.root, env: { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') } });
  assert.equal(r.status, 2, r.stdout + r.stderr);
  assert.ok(r.stdout.includes(folds ? 'REFUSED — --base SYNTH-OPEN is the run itself (synth-open resolves to the same run dir)'
    : 'REFUSED — --base SYNTH-OPEN has no sections/ directory'), r.stdout);
});

test('nothing measured: an existing run that captured nothing is refused, not a pass (exit 2)', t => {
  const exe = pythonOrSkip(t); if (!exe) return;
  const T = makeTree(exe);
  const plan = makePlan(exe, SYNTH_CELLS, { pictureCorrectTally: {} });
  delete plan.lanes['L2-beta'];
  delete plan.lanes['L1-alpha'].geometryProbes[0].gating;            // controls only: the frozen runner exited 0 here
  const jf = path.join(T.root, 'x.json');
  const r = py(exe, [GATE, 'synth-empty', '--exp', T.plan('plan.json', plan), '--tree-root', T.tree, '--runs-root', T.runs, '--json', jf],
    { cwd: T.root, env: { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') } });
  assert.equal(r.status, 2, r.stdout + r.stderr);
  assert.match(r.stdout, /^REFUSED — none of the 6 keys in scope was measured \(all UNMEASURED\)/m);
  assert.equal(fs.existsSync(jf), false, 'no record of a read that measured nothing');
});

// The one catch-all (geomlib.cli): an error nobody planned for — here numpy missing when both captures of a gating cell
// exist, so the residual engine is imported mid read-out — is exit 2 with ONE line on stderr, never a traceback + exit 1.
for (const [name, cliArgs] of [
  ['gate.py', T => [GATE, 'synth-final', '--exp', T.planFile, '--tree-root', T.tree, '--runs-root', T.runs, '--residual-specs', T.specsFile]],
  ['residual_cli.py', T => [RCLI, 'synth-final', '--base', 'synth-open', '--residual-specs', T.specsFile, '--runs-root', T.runs]],
]) {
  test(`unplanned error: ${name} reports it in one line, exit 2 (TITAN_DEBUG=1 adds the stack)`, t => {
    const exe = pythonOrSkip(t); if (!exe) return;
    const T = makeTree(exe);
    T.specsFile = path.join(T.tree, 'specs', 's.py');
    write(T.specsFile, `SPECS = {c: {'zone': [], 'ink': []} for c in ${JSON.stringify(Object.values(SYNTH_CELLS))}}\n`);
    T.planFile = T.plan('plan.json', makePlan(exe, SYNTH_CELLS));
    for (const r of ['synth-final', 'synth-open']) write(path.join(T.runs, r, 'sections', 'css-b', 'android-screenshots', 'wpt__css-b__a2.png'), '');
    const env = { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') };
    const r = py(exe, cliArgs(T), { cwd: T.root, env });
    assert.equal(r.status, 2, r.stdout + r.stderr);
    assert.equal(r.stderr, 'REFUSED — could not finish: ImportError: numpy blocked by geometry.test.mjs (exit 2; TITAN_DEBUG=1 prints the stack)\n');
    const d = py(exe, cliArgs(T), { cwd: T.root, env: { ...env, TITAN_DEBUG: '1' } });
    assert.equal(d.status, 2, d.stderr);
    assert.match(d.stderr, /^REFUSED — could not finish: ImportError[^\n]*\nTraceback \(most recent call last\)/);
  });
}

test('plan coverage: tally keys of every part carry the residual read, and `requires` / `a|b` units feed the STALE guard', t => {
  const exe = pythonOrSkip(t); if (!exe) return;
  const T = makeTree(exe);
  const specs = path.join(T.tree, 'specs', 's.py');
  write(specs, `SPECS = {c: {'zone': [], 'ink': []} for c in ${JSON.stringify(Object.values(SYNTH_CELLS))}}\n`);
  const run = (p) => py(exe, [GATE, 'synth-final', '--exp', T.plan('p.json', p), '--tree-root', T.tree, '--runs-root', T.runs, '--residual-specs', specs],
    { cwd: T.root, env: { ...PYENV, PYTHONPATH: path.join(T.root, 'blocked') } });
  // part / paintOrderOnly tally keys on undeclared cells are refused like full ones.
  const tally = { full: [], part: [{ keys: ['alpha.geometry.py A3 web'] }], paintOrderOnly: [{ keys: ['alpha.geometry.py A1 web'] }] };
  let r = run(makePlan(exe, SYNTH_CELLS, { pictureCorrectTally: tally }));
  assert.equal(r.status, 2, r.stdout + r.stderr);
  assert.ok(r.stdout.includes('L1-alpha alpha.geometry.py A3 web (css-a/a3.html web)'), r.stdout);
  assert.ok(r.stdout.includes('L1-alpha alpha.geometry.py A1 web (css-a/a1.html web)'), r.stdout);
  // `requires` names the units a gating key needs (over its gating spec); a spec `U1|U3` needs both.
  const p = makePlan(exe, SYNTH_CELLS, { probeDecisions: { reverted: [{ lane: 'L1-alpha', unit: 'U7' }, { lane: 'L2-beta', unit: 'U3' }] } });
  p.lanes['L1-alpha'].geometryProbes[0].requires = { 'A2 android': ['U7'] };
  p.lanes['L2-beta'].geometryProbes[0].gating = { 'B1 android': 'U2|U3' };
  r = run(p);
  assert.equal(r.status, 2, r.stdout + r.stderr);
  assert.match(r.stdout, /^STALE expectations\.json/);
  assert.ok(r.stdout.includes('L1-alpha A2 android needs U7') && r.stdout.includes('L2-beta B1 android needs U3'), r.stdout);
});

// ── the Python cases ─────────────────────────────────────────────────────────────────────────────────────────────────
function runCase(t, id, modules) {
  const exe = pythonOrSkip(t, { modules }); if (!exe) return;
  const r = py(exe, ['-m', 'unittest', id], { cwd: GEOM });
  assert.equal(r.status, 0, r.stderr);
  assert.match(r.stderr, /Ran 1 test/);
  assert.doesNotMatch(r.stderr, /skipped/, 'a skipped Python case is a failure where the interpreter is present');
}
for (const id of STDLIB_CASES) test(`python (stdlib): ${id}`, t => runCase(t, id, []));
for (const id of PIXEL_CASES) test(`python (PIL + numpy): ${id}`, t => runCase(t, id, ['PIL', 'numpy']));

test('python: the literal case list equals unittest discovery', t => {
  const exe = pythonOrSkip(t, { modules: ['PIL', 'numpy'] }); if (!exe) return;
  const r = py(exe, [path.join(GEOM, 'tests', 'list_cases.py')], { cwd: GEOM });
  assert.equal(r.status, 0, r.stderr);
  assert.deepEqual(r.stdout.trim().split('\n'), [...STDLIB_CASES, ...PIXEL_CASES].sort());
});

// ── local-run goldens (a scratch mirror of the probes; runs and refs linked in) ──────────────────────────────────────
function localMirror(t) {
  const exe = pythonOrSkip(t, { modules: ['PIL', 'numpy'] }); if (!exe) return null;
  const dirs = {};
  for (const id of G.runs) { const d = localRunOrSkip(t, id, { source: GOLDENS_FILE }); if (!d) return null; dirs[id] = d; }
  const tree = localTreeOrSkip(t); if (!tree) return null;
  const plan = JSON.parse(fs.readFileSync(rel(G.plan), 'utf8'));
  const pinned = plan.interpreter.split(' ')[0];
  if (!fs.existsSync(pinned)) { t.skip(`the plan's pinned interpreter ${pinned} is not on this machine`); return null; }
  const roots = new Set(Object.values(dirs).map(d => path.dirname(d)));
  assert.equal(roots.size, 1, `the golden runs live under one root: ${[...roots]}`);
  const m = path.join(tmpdir('mirror'), 'tree');
  for (const d of G.frozen.probeDirs) {
    for (const f of fs.readdirSync(rel(d))) if (f.endsWith('.py') || f === 'expectations.json') write(path.join(m, d, f), fs.readFileSync(path.join(rel(d), f)));
  }
  fs.symlinkSync([...roots][0], path.join(m, 'tools', 'titan', 'runs'));
  fs.mkdirSync(path.join(m, 'tools', 'wpt'), { recursive: true });
  fs.symlinkSync(path.join(tree, 'tools', 'wpt', 'refs'), path.join(m, 'tools', 'wpt', 'refs'));
  return { exe, m, runsRoot: [...roots][0], cwd: tmpdir('cwd') };
}
const memo = {};
function gatePair(t, key) {
  if (memo[key]) return memo[key];
  const L = localMirror(t); if (!L) return null;
  const g = G.goldens[key];
  const fj = path.join(L.cwd, 'frozen.json'), sj = path.join(L.cwd, 'shared.json');
  const fr = py(L.exe, [path.join(L.m, G.frozen.gate), ...g.args, '--json', fj], { cwd: L.cwd });
  const sh = py(L.exe, [GATE, ...g.args, '--exp', rel(G.plan), '--json', sj, '--tree-root', L.m, '--runs-root', L.runsRoot, '--residual-specs', SPECS], { cwd: L.cwd });
  memo[key] = { fr, sh, fj: fs.readFileSync(fj, 'utf8'), sj: fs.readFileSync(sj, 'utf8'), g };
  return memo[key];
}

for (const key of ['selftest', 'final']) {
  test(`local golden: ${key} — DIFFERENTIAL, the frozen gate (scratch mirror) and gate.py byte-equal on real runs`, t => {
    const P = gatePair(t, key); if (!P) return;
    assert.equal(P.fr.status, P.g.exit, P.fr.stderr);
    assert.equal(P.sh.status, P.fr.status, P.sh.stderr);
    assert.equal(P.sh.stdout, P.fr.stdout);
    assert.equal(P.sj, P.fj);
  });
}

test('local golden: final — PROJECTION(drop-wave55-pre-reads) of gate.py equals the committed record', t => {
  const P = gatePair(t, 'final'); if (!P) return;
  const pr = P.g.projection;
  const dropped = { rows: 0, rowLines: 0 };
  const projJson = text => {
    const j = JSON.parse(text);
    const keep = j.rows.filter(r => !pr.dropRows.some(([l, k]) => r.lane === l && r.key === k));
    dropped.rows += j.rows.length - keep.length;
    for (const k of pr.dropTopKeys) delete j[k];
    return JSON.stringify({ ...j, rows: keep }, null, 1);
  };
  const projOut = text => {
    const out = []; let skipping = false;
    for (const l of text.split('\n')) {
      if (skipping && l.startsWith('     ')) continue;           // the dropped row's own `line:` / `residual:` lines
      skipping = pr.dropRows.some(([lane, key]) => l.slice(3).startsWith(lane + ' ') && l.includes(` ${key} `));
      if (skipping) { dropped.rowLines++; continue; }
      if (pr.dropOutPrefixes.some(p => l.startsWith(p))) continue;
      out.push(l);
    }
    return out.join('\n');
  };
  const recJson = fs.readFileSync(rel(P.g.recordJson), 'utf8'), recOut = fs.readFileSync(rel(P.g.recordOut), 'utf8');
  // The record measured the reference pictures of its day. They are drawn again after a browser upgrade (wave 56: Chrome
  // 155), and then even the FROZEN gate, the tool that wrote the record, no longer reproduces it. That says nothing about
  // gate.py, which the DIFFERENTIAL test above still holds byte-equal to the frozen gate on the same pictures.
  if (projJson(P.fj) !== projJson(recJson)) { t.skip('the reference pictures were drawn again since the record: the frozen gate does not reproduce it either'); return; }
  dropped.rows = 0;                                             // that comparison counted the dropped rows too
  assert.equal(projJson(P.sj), projJson(recJson));
  assert.equal(dropped.rows, 2 * pr.dropRows.length, 'each named row was found on both sides');
  assert.equal(projOut(P.sh.stdout), projOut(recOut));
  assert.equal(dropped.rowLines, 2 * pr.dropRows.length, 'each named row line was found on both sides');
});

test('local golden: residual — DIFFERENTIAL, the frozen residual read (scratch mirror) and residual_cli.py byte-equal', t => {
  const L = localMirror(t); if (!L) return;
  const g = G.goldens.residual;
  const fr = py(L.exe, [path.join(L.m, G.frozen.residual), ...g.args], { cwd: L.cwd });
  const sh = py(L.exe, [RCLI, ...g.args, '--residual-specs', SPECS, '--runs-root', L.runsRoot], { cwd: L.cwd });
  assert.equal(fr.status, g.exit, fr.stderr);
  assert.equal(sh.status, fr.status, sh.stderr);
  assert.equal(sh.stdout, fr.stdout);
  assert.equal(sh.stdout.trim().split('\n').length, G.specsCount);
});
