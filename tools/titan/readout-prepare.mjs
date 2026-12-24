// tools/titan/readout-prepare.mjs — everything a read-out needs, found and checked before anything runs.
//
// What it is for: the read-out (readout.mjs) refuses every problem it can see
// BEFORE it writes or spawns anything — a bad data file, a stale plan, an
// unresolved run, an output that would land in a run or over an input — so a
// refusal (exit 2) leaves the gate folder as it was. prepare() returns the
// context the runners (readout-run.mjs) read: the rendered step list, the
// values, and the facts found on disk. Split out of readout.mjs (round 4) so
// no file passes ~300 lines; open / final behave as before, probe is new.
import fs from 'node:fs';
import path from 'node:path';
import { UsageError, resolveRun, requireRun, planPath, loadPlan, resolveTreeRoot, pythonPath, sha256File } from './gate-common.mjs';
import {
  STEP_IDS, DEFAULT_TOOLS, PROBE_STAGES, PROBE_AB_THRESHOLD, templateProblem, steps, predictionTerms, geoR6, isDecimal,
  GEOMETRY_NA_LINE, geometryApplicability,
} from './readout-lib.mjs';
import { sameDir, checkRunnable, checkOutputs } from './readout-paths.mjs';

// The data file schema (this tool's own format, checked once as a whole).
// 's' a non-empty string, 'd' a non-negative decimal string, 'a' step args;
// '!' required. The probe section is optional as a whole: a wave's data file
// written for the closing read-out serves the stage read-outs unchanged.
const DATA_KEYS = {
  final: { cur: 's!', band: 'd!', pre: 's', probeRun: 's', abThreshold: 'd', title: 's', expSha256: 's', watch: 's', args: 'a' },
  open: { prev: 's!', cur: 's!', band: 'd!', title: 's', watch: 's', args: 'a' },
  probe: { abThreshold: 'd', title: 's', watch: 's', args: 'a' },
};
export function checkData(d, kind, file) {
  const bad = (m) => { throw new UsageError(`${file}: ${m}`); };
  if (!d || typeof d !== 'object' || Array.isArray(d)) bad('not a JSON object');
  for (const k of Object.keys(d)) if (!k.startsWith('_') && !['gateDir', 'open', 'final', 'probe', 'tools'].includes(k)) bad(`unknown key "${k}"`);
  if (typeof d.gateDir !== 'string' || !d.gateDir) bad('"gateDir" must be a non-empty string');
  const sec = kind === 'probe' && d.probe === undefined ? {} : d[kind];
  if (!sec || typeof sec !== 'object' || Array.isArray(sec)) bad(`no "${kind}" object`);
  for (const [k, v] of Object.entries(sec)) {
    if (k.startsWith('_')) continue;
    const type = DATA_KEYS[kind][k];
    if (!type) bad(`${kind}: unknown key "${k}"`);
    if ((type.startsWith('s') || type.startsWith('d')) && (typeof v !== 'string' || !v)) bad(`${kind}.${k} must be a non-empty string`);
    if (type.startsWith('d') && !isDecimal(v)) bad(`${kind}.${k} "${v}" must be a non-negative decimal (e.g. "0.005")`);
    if (type === 'a') {
      if (!v || typeof v !== 'object' || Array.isArray(v)) bad(`${kind}.args must be an object`);
      for (const [step, list] of Object.entries(v)) {
        if (!STEP_IDS[kind].includes(step)) bad(`${kind}.args: unknown step "${step}"`);
        if (!Array.isArray(list) || !list.every(x => typeof x === 'string' && x)) bad(`${kind}.args.${step} must be an array of non-empty strings`);
      }
    }
  }
  for (const [k, type] of Object.entries(DATA_KEYS[kind])) if (type.endsWith('!') && !(k in sec)) bad(`${kind}.${k} is required`);
  const tools = { ...DEFAULT_TOOLS[kind] };
  if (d.tools !== undefined) {
    if (!d.tools || typeof d.tools !== 'object' || Array.isArray(d.tools)) bad('"tools" must be an object');
    for (const k of Object.keys(d.tools)) if (!STEP_IDS[k]) bad(`tools: unknown read-out kind "${k}"`);
    for (const [step, t] of Object.entries(d.tools[kind] || {})) {
      if (!STEP_IDS[kind].includes(step)) bad(`tools.${kind}: unknown step "${step}"`);
      const p = templateProblem(t);
      if (p) bad(`tools.${kind}.${step}: ${p}`);
      tools[step] = t;
    }
  }
  return { sec, tools };
}

// The run spellings the readers get (round 4, S1 / S4). Canonical id: the
// basename of the RESOLVED run dir, what score-gate records as prev / cur.
// For a reader that resolves the run itself AND records it (the geometry
// gate): the canonical id when that id finds the same dir by the same lookup
// (cwd, --runs-root, this tree, TITAN_RUNS_ROOT — the child's cwd is ours),
// else the resolved dir (a run outside every runs root).
const idOf = (dir, typed) => path.basename(dir || typed);
function argOf(dir, typed, runsRoot, env) {
  if (!dir) return typed;
  const back = resolveRun(path.basename(dir), { runsRoot, env });
  return back && sameDir(back, dir) ? path.basename(dir) : dir;
}
// The plan's interpreter (its "interpreter" string), else this machine's python -B.
const interpreterOf = (exp, env) => (exp && typeof exp.interpreter === 'string' && exp.interpreter.trim() ? exp.interpreter.trim().split(/\s+/) : [pythonPath({ env }), '-B']);
// A watchlist the scorer will read must be a readable regular file.
function checkWatch(watch) {
  if (!fs.existsSync(watch)) throw new UsageError(`watchlist ${watch} not found (relative to the cwd)`);
  let ok = fs.statSync(watch).isFile();
  try { fs.accessSync(watch, fs.constants.R_OK); } catch { ok = false; }
  if (!ok) throw new UsageError(`watchlist ${watch} is not a readable regular file`);
}

export function prepare(kind, flags, { env = process.env } = {}) {
  const dataFile = flags['--data'];
  let data;
  try { data = JSON.parse(fs.readFileSync(dataFile, 'utf8')); } catch (e) { throw new UsageError(`cannot read the read-out data ${dataFile}: ${e.message}`); }
  const { sec, tools } = checkData(data, kind, dataFile);
  const print = !!flags['--print'];
  // The plan: as typed for the children and the record, absolute for reading.
  let exp = null, planTyped = null, planToken = ['--no-plan'], planFile = null;
  if (!flags['--no-plan']) {
    planFile = planPath({ exp: flags['--exp'], wave: flags['--wave'] });
    planTyped = flags['--exp'] || `tools/titan/results/wave${flags['--wave']}-plan/expectations.json`;
    planToken = flags['--exp'] ? ['--exp', flags['--exp']] : ['--wave', flags['--wave']];
    exp = loadPlan(planFile);
    if (!exp || typeof exp !== 'object' || Array.isArray(exp)) throw new UsageError(`plan ${planTyped} is not a JSON object`);
    if (sec.expSha256 && sha256File(planFile) !== sec.expSha256) {
      throw new UsageError(`STALE: the read-out data pins expectations.json sha256 ${sec.expSha256.slice(0, 16)}…; ${planTyped} differs`);
    }
  }
  // A plan with no geometry key (readout-verdict geometryApplicability): decided from the plan before anything runs;
  // an inconsistent plan (the flag with keys, or no keys without the flag) is refused here, not judged.
  let geoNA = false;
  if (kind !== 'open' && exp) {
    const g = geometryApplicability(exp);
    if (g.problem) throw new UsageError(`plan ${planTyped} is inconsistent: ${g.problem} — an inconsistent plan is not judged (regenerate it with tools/titan/plan/plan-build.py)`);
    geoNA = g.na;
  }
  const base0 = { flags, env, data, dataFile, sec, tools, print, exp, planTyped, planToken, planFile, geoNA };
  return kind === 'probe' ? prepareProbe(base0) : prepareGate(kind, base0);
}

// open / final (unchanged from readout.mjs before the split).
function prepareGate(kind, { flags, env, data, dataFile, sec, tools, print, exp, planTyped, planToken, planFile, geoNA }) {
  const runsRoot = flags['--runs-root'];
  const base = kind === 'final' && exp && typeof exp.base === 'string' && exp.base ? exp.base : null;
  let pre = kind === 'open' ? sec.prev : (sec.pre || base);
  if (!pre) throw new UsageError('no base run: set final.pre in the read-out data (the plan has no "base")');
  const cur = sec.cur;
  const find = (id) => (print ? resolveRun(id, { runsRoot, env }) : requireRun(id, { runsRoot, env }));
  let preDir = find(pre);
  const curDir = find(cur);
  if (preDir && curDir && sameDir(preDir, curDir)) throw new UsageError(`${pre} and ${cur} are the same run dir: a read-out of a run against itself judges nothing`);
  // final.pre and the plan's base: the plan readers (adjudicate,
  // probe-readout) judge against the plan's base, so a pre naming another run
  // is refused here, and a pre naming the base's run (by path, by alias) is
  // passed on as the base's id, the spelling those readers compare.
  if (base && sec.pre && sec.pre !== base) {
    const baseDir = find(base);
    if (!(preDir && baseDir && sameDir(preDir, baseDir))) throw new UsageError(`final.pre ${sec.pre} is not the plan's base ${base}: the plan readers judge against the base (drop final.pre, or read with the plan of that base)`);
    pre = base;
    preDir = baseDir;               // score-gate prints the dir's basename: the base's, not the alias's
  }
  // --out moves EVERY record (CONTRACT §2: write only where --out says).
  const out = flags['--out'] || (kind === 'final' ? `${data.gateDir}/final` : data.gateDir);
  const recDir = flags['--out'] || data.gateDir;
  const watch = sec.watch || (planTyped ? `${path.dirname(planTyped)}/watchlist.txt` : null);
  const vals = {
    pre, cur, curName: path.basename(cur), preDir: preDir || pre, curDir: curDir || cur, out, band: sec.band,
    preId: idOf(preDir, pre), curId: idOf(curDir, cur), preRun: argOf(preDir, pre, runsRoot, env), curRun: argOf(curDir, cur, runsRoot, env),
  };
  const skip = {};
  const ctx = { kind, sec, exp, planTyped, out, print, preDir, curDir, treeRoot: resolveTreeRoot({ treeRoot: flags['--tree-root'], env }) };
  if (watch) vals.watch = watch;
  if (kind === 'final') {
    const G = recDir;
    Object.assign(vals, {
      score: flags['--score'] || `${G}/score-final.json`, score0Txt: `${G}/score-final.movers0.txt`,
      // With --score (scoring skipped) the band record that goes with it is
      // the one BESIDE it, not one under --out (which this run never wrote).
      score5: flags['--score'] ? `${path.dirname(flags['--score'])}/score-final.movers0005.json` : `${G}/score-final.movers0005.json`,
      score5Txt: `${G}/score-final.txt`,
      geo: flags['--geo'] || `${G}/geometry-final.json`, geoTxt: `${G}/geometry-final.out.txt`,
    });
    ctx.scoreGiven = !!flags['--score']; ctx.geoGiven = !!flags['--geo'];
    for (const [f, p] of [['--score', flags['--score']], ['--geo', flags['--geo']]]) {
      if (p && !(fs.existsSync(p) && fs.statSync(p).isFile())) throw new UsageError(`${f} ${p}: no such record`);
    }
    if (ctx.scoreGiven) skip.scoreOfRecord = skip.scoreReadout = `--score given (${vals.score})`;
    // No geometry key in the plan: the gate is not run, its place says so, and adjudicate gets no --geometry (no
    // geometry record exists for such a plan); a --geo record for it is a contradiction, refused.
    ctx.geoNA = geoNA;
    if (geoNA) {
      if (ctx.geoGiven) throw new UsageError(`--geo ${flags['--geo']}: the plan ${planTyped} declares no geometry key (geometryGate.notApplicable): there is no geometry record to give`);
      skip.geometry = GEOMETRY_NA_LINE;
      tools.adjudicate = withoutGeometry(tools.adjudicate);
    }
    if (ctx.geoGiven) {
      let geo;
      try { geo = JSON.parse(fs.readFileSync(flags['--geo'], 'utf8')); } catch (e) { throw new UsageError(`--geo ${flags['--geo']}: ${e.message}`); }
      if (!geo || typeof geo !== 'object' || Array.isArray(geo)) throw new UsageError(`--geo ${flags['--geo']}: not a JSON object`);
      ctx.givenR6 = geoR6(geo);
      skip.geometry = `--geo given (${vals.geo})`;
    }
    if (sec.probeRun) {
      vals.probe = sec.probeRun;
      const pd = resolveRun(sec.probeRun, { runsRoot, env });
      if (pd) { vals.probeDir = pd; if (!sec.abThreshold) throw new UsageError('final.abThreshold is required with final.probeRun'); vals.abThreshold = sec.abThreshold; }
      else skip.probeToFinal = `no ${sec.probeRun} run (a calibration run)`;
    } else skip.probeToFinal = 'no probe run named in the read-out data';
    let t;
    try { t = predictionTerms(exp); } catch (e) { throw new UsageError(`plan ${planTyped}: cannot read its prediction rows (${e.message})`); }
    ctx.termCount = t.count;
    if (t.count) vals.terms = t.terms; else skip.predictionCells = 'the plan has no corpus prediction rows';
    if (!curDir || !fs.existsSync(path.join(curDir, 'gate-driver'))) skip.sections = `no gate-driver/ in run ${cur} (a calibration run)`;
  } else if (!curDir || !fs.existsSync(path.join(curDir, 'gate-driver'))) {
    if (!print) throw new UsageError(`run ${cur} has no gate-driver/: not a gate run`);
  }
  if (!watch && (kind === 'open' || !ctx.scoreGiven)) throw new UsageError('no watchlist: set watch in the read-out data (with --no-plan there is no plan dir to take it from)');
  if (vals.watch && (kind === 'open' || !ctx.scoreGiven) && !print) checkWatch(vals.watch);
  const tokens = {
    plan: planToken, python: interpreterOf(exp, env),
    runsRoot: runsRoot ? ['--runs-root', runsRoot] : [],
    treeRoot: flags['--tree-root'] ? ['--tree-root', flags['--tree-root']] : [],
  };
  const list = steps(kind, { tools, vals, tokens, extra: sec.args || {}, skip });
  ctx.steps = list;
  ctx.vals = vals;
  // A --geometry that reaches adjudicate anyway (the data file's args) would make it read a record nobody writes.
  const adj = list.find(s => s.id === 'adjudicate');
  if (geoNA && adj && adj.cmd && adj.cmd.args.includes('--geometry')) throw new UsageError(`step adjudicate passes --geometry, but the plan ${planTyped} declares no geometry key: drop it (final.args.adjudicate)`);
  if (print) return ctx;
  // The opening gate reads a whole run: refuse a partial one (every section
  // of the previous run needs a driver status in this one).
  if (kind === 'open') {
    const want = fs.readdirSync(path.join(preDir, 'sections')).filter(s => fs.statSync(path.join(preDir, 'sections', s)).isDirectory());
    const missing = want.filter(s => !fs.existsSync(path.join(curDir, 'gate-driver', `${s}.status`)));
    if (missing.length) throw new UsageError(`run ${cur} is partial: ${want.length - missing.length} of ${want.length} sections have a gate-driver status (missing: ${missing.slice(0, 5).join(', ')}${missing.length > 5 ? ', …' : ''})`);
  }
  checkRunnable(list);
  // The closing readers draw and measure against the refs: a tree root
  // without tools/wpt/refs (this worktree, CI, a mistyped --tree-root) would
  // give a census of 0 / 0 and sheets with no ref, so it is refused.
  if (kind === 'final' && !(fs.existsSync(path.join(ctx.treeRoot, 'tools', 'wpt', 'refs')) && fs.statSync(path.join(ctx.treeRoot, 'tools', 'wpt', 'refs')).isDirectory())) {
    throw new UsageError(`tree root ${ctx.treeRoot} has no tools/wpt/refs: give --tree-root (or TITAN_TREE_ROOT) of a tree with the frozen refs`);
  }
  // A given --score brings its band record (read by the sheets): an input too.
  const given = [flags['--score'], flags['--geo'], vals.watch, ctx.scoreGiven ? vals.score5 : null];
  checkOutputs({ out, list, given, inputs: [dataFile, ...given, planFile], runDirs: [preDir, curDir, vals.probeDir] });
  if (kind === 'final') givenRecordsOfThisRun(flags, ctx, vals);
  return ctx;
}

// The stage-1 / stage-2 probe read-out (F5): the plan's stage (--stage 1 →
// stage1Probe, 2 → probeRun) names the run and the sections; --run /
// --sections override them (a re-probe has its own run id). The base is the
// plan's base: the plan readers judge against it, as the plan's own readOut
// commands do. Records go to <gateDir>/stage<N>/<run> — the directory the
// plan's readOut.records line creates — unless --out says otherwise.
function prepareProbe({ flags, env, data, dataFile, sec, tools, print, exp, planTyped, planToken, planFile, geoNA }) {
  const stage = flags['--stage'];
  const key = PROBE_STAGES[stage];
  const st = exp[key];
  const fromPlan = (field, flag) => {
    if (!st || typeof st !== 'object' || Array.isArray(st)) throw new UsageError(`plan ${planTyped} has no "${key}" object to take the ${field} from: give ${flag}`);
    return st[field];
  };
  const cur = flags['--run'] || fromPlan('runId', '--run <id>');
  if (typeof cur !== 'string' || !cur) throw new UsageError(`plan ${planTyped}: ${key}.runId must be a non-empty string (or give --run <id>)`);
  const sections = flags['--sections'] ? flags['--sections'].split(',') : fromPlan('sections', '--sections <a,b>');
  const where = flags['--sections'] ? '--sections' : `plan ${planTyped}: ${key}.sections`;
  if (!Array.isArray(sections) || !sections.length || !sections.every(s => typeof s === 'string' && s && !s.includes(','))) {
    throw new UsageError(`${where} must be a non-empty list of section names`);
  }
  const dup = sections.find((s, i) => sections.indexOf(s) !== i);
  if (dup) throw new UsageError(`${where} names ${dup} twice`);
  const pre = typeof exp.base === 'string' && exp.base ? exp.base : null;
  if (!pre) throw new UsageError(`plan ${planTyped} has no "base": the stage readers judge against the plan's base`);
  const runsRoot = flags['--runs-root'];
  const find = (id) => (print ? resolveRun(id, { runsRoot, env }) : requireRun(id, { runsRoot, env }));
  const preDir = find(pre), curDir = find(cur);
  if (preDir && curDir && sameDir(preDir, curDir)) throw new UsageError(`${pre} and ${cur} are the same run dir: a read-out of a run against itself judges nothing`);
  const out = flags['--out'] || `${data.gateDir}/stage${stage}/${path.basename(cur)}`;
  const watch = sec.watch || `${path.dirname(planTyped)}/watchlist.txt`;
  if (!print) checkWatch(watch);
  const vals = {
    pre, cur, curName: path.basename(cur), preDir: preDir || pre, curDir: curDir || cur, out, watch,
    preId: idOf(preDir, pre), curId: idOf(curDir, cur), preRun: argOf(preDir, pre, runsRoot, env), curRun: argOf(curDir, cur, runsRoot, env),
    abThreshold: sec.abThreshold || PROBE_AB_THRESHOLD, sections: sections.join(','),
  };
  const tokens = {
    plan: planToken, python: interpreterOf(exp, env),
    runsRoot: runsRoot ? ['--runs-root', runsRoot] : [],
    treeRoot: flags['--tree-root'] ? ['--tree-root', flags['--tree-root']] : [],
    stage1: stage === '1' ? ['--stage1'] : [],
  };
  // No geometry key in the plan: rule 4 has nothing to read, so the gate step is not run and its place says so.
  const list = steps('probe', { tools, vals, tokens, extra: sec.args || {}, skip: geoNA ? { geometry: GEOMETRY_NA_LINE } : {} });
  const ctx = { kind: 'probe', sec, exp, planTyped, out, print, preDir, curDir, stage, stageKey: key, steps: list, vals, geoNA };
  if (print) return ctx;
  checkRunnable(list);
  checkOutputs({ out, list, given: [watch], inputs: [dataFile, watch, planFile], runDirs: [preDir, curDir] });
  return ctx;
}

// The adjudicate template without its geometry record: the `--geometry` element and the value after it go (a fresh
// object: the DEFAULT table is never changed).
function withoutGeometry(t) {
  if (!t || !Array.isArray(t.args)) return t;
  const args = t.args.filter((a, i) => a !== '--geometry' && t.args[i - 1] !== '--geometry');
  return { ...t, args };
}

// A record handed in with --score / --geo (and the band record beside
// --score, which the sheets draw from) replaces a step of THIS read-out, so it
// must be a record of final.pre → final.cur (round 4, S1): two stale records of
// another run agree with each other and pass adjudicate's ORDER and GEOMETRY
// PAIR, so nothing downstream would notice. Compared by canonical id (the
// basename of the resolved run dir), the spelling score-gate records.
function givenRecordsOfThisRun(flags, ctx, vals) {
  const records = [];
  if (ctx.scoreGiven) {
    records.push(['--score', flags['--score'], 'prev', 'cur']);
    if (fs.existsSync(vals.score5)) records.push(['the band record beside --score,', vals.score5, 'prev', 'cur']);
  }
  if (ctx.geoGiven) records.push(['--geo', flags['--geo'], 'base', 'run']);
  const show = (v) => (typeof v === 'string' ? v : JSON.stringify(v));
  for (const [label, file, preKey, curKey] of records) {
    let d;
    try { d = JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { throw new UsageError(`${label} ${file}: ${e.message}`); }
    if (!d || typeof d !== 'object' || Array.isArray(d)) throw new UsageError(`${label} ${file}: not a JSON object`);
    if (d[preKey] !== vals.preId || d[curKey] !== vals.curId) {
      throw new UsageError(`${label} ${file} is a record of ${show(d[preKey])} → ${show(d[curKey])}, but this read-out is of ` +
        `${vals.preId} → ${vals.curId} (final.pre → final.cur, by run dir): a record of another run judges nothing about this one`);
    }
  }
}
