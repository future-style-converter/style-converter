// tools/titan/readout-lib.mjs — the pure half of the gate read-out (no fs, no process).
//
// What it is for: a gate read-out runs the other gate readers in a fixed
// order (closing: scores → geometry → adjudicate → probe read-out → union
// control → probe→final differential → review sheets → red-square census →
// prediction cells; opening and stage-probe read-outs: see STEP_IDS) and
// turns their exit codes into ONE verdict line. This module holds
// everything about that which can be decided without touching the disk: the
// step list, the tools table each command is rendered from, the prediction
// terms, and the few lines the read-out prints per step.
//
// Why it exists: waves 54–56 each re-wrote the read-out by hand
// (final54-analysis.sh, final55-analysis.gen.py → final55-analysis.sh,
// open56-readout.sh), each time with the wave's run ids, plan dir and reader
// paths baked in — so every wave forked it again, and open56 shipped with the
// wrong mover band. Here no command is spelled in code: each is rendered from
// a TOOLS TABLE (DEFAULT_TOOLS below, overridable per wave by the data file's
// "tools" key) and the per-wave values come from the data file and the plan.
// `steps(kind, cfg)` returns the ordered list; `readout.mjs --print` shows it.
//
// Provenance:
//   final: tools/titan/results/wave55-gate/final55-analysis.gen.py
//          (git blob a754296f9990973f7121b106770c15436e62424e) and its output
//          final55-analysis.sh (blob fd4d42539009c544889eafa22080c368f82c0737):
//          step order, headings, the grep / head / cut summaries, the verdict
//          line and the prediction-term rule are that script's.
//   open:  tools/titan/results/wave56-gate/open56-readout.sh, untracked in the
//          campaign tree on 2026-12-18 (git hash-object e967be41…), vendored at
//          tools/titan/fixtures/readout/wave56/open56-readout.sh.txt: the step
//          runner (worst exit) and its summary lines. Its movers-band bug
//          (no --movers, so score-gate's 0.01 applied) is fixed: the band is a
//          required data value, and the movers-0 score carries no --watch, as
//          in the wave-55 records.
//   probe: the shared plan's stage readOut commands (plan/plan-build.py
//          DEFAULT_TOOLS, rendered by plan_engine PROBE_READOUT). The wave's
//          own stage runner is lost, so there is no byte golden: the mode is
//          pinned by a differential against the plan's command strings.
//
// No line of this file names a wave: wave-55 paths live in
// tools/titan/fixtures/readout/wave55.*.json.

import path from 'node:path';

// The review-sheet lists, in the order the closing read-out draws them.
export const SHEET_LISTS = ['gained', 'lost', 'movers'];

// The steps of each read-out kind, in run order. `lib` steps run in-process
// (the section status, the red-square census through censusRun(), and the R6
// value of a given geometry record); every other step spawns a tool.
export const STEP_IDS = {
  final: ['sections', 'scoreOfRecord', 'scoreReadout', 'geometry', 'adjudicate', 'probeReadout',
    'control', 'probeToFinal', 'sheets', 'census', 'predictionCells'],
  open: ['sections', 'scoreOpen', 'scoreOpenMovers0', 'controlOpen', 'watchlist'],
  // The stage-1 / stage-2 probe read-out: the plan's own readOut commands,
  // under the plan's own key names and in the plan's order (plan_engine
  // PROBE_READOUT: abDiff, score, floors, controls, geometry).
  probe: ['abDiff', 'score', 'floors', 'controls', 'geometry'],
};

// The plan key of each probe stage (plan_engine: stage1Probe for stage 1,
// probeRun for stage 2); its runId and sections are the defaults of --run /
// --sections.
export const PROBE_STAGES = { 1: 'stage1Probe', 2: 'probeRun' };
// The ab-diff threshold of a probe read-out when the data file names none:
// the 0.002 the shared plan writes into every stage's abDiff command
// (plan/plan-build.py DEFAULT_TOOLS 'abDiff'); probe.abThreshold overrides.
export const PROBE_AB_THRESHOLD = '0.002';

// The DEFAULT tools table: the shared tools under tools/titan/, never a
// per-wave copy. Template elements are strings; `{name}` inside an element is
// replaced by a value (see VALUE_KEYS), and an element that is EXACTLY one of
// TOKEN_KEYS expands to zero or more elements (`{plan}` → --wave NN or
// --exp <file>, `{extra}` → the data file's args for that step, …).
// `stdout` is the record the step's stdout goes to; `merge` adds 2>&1.
export const DEFAULT_TOOLS = {
  final: {
    sections: { lib: 'sectionStatus', stdout: '{out}/sections.status.txt' },
    // score-gate's CLI reads no runs root, so it gets the resolved run DIRS
    // (it prints only their basenames, so the records do not change).
    // The readers whose records are PAIRED with score-gate's (adjudicate's
    // ORDER and GEOMETRY PAIR) get the runs by their canonical id — the
    // basename of the resolved run dir, what score-gate records — so a run
    // named by path is judged as the same run named by id (round 4, S4):
    // {preId} where only the string is compared, {curRun} / {preRun} (the id
    // when that id finds the same dir, else the dir) where the reader resolves it.
    scoreOfRecord: { run: 'node', tool: 'tools/titan/score-gate.mjs', args: ['{preDir}', '{curDir}', '--watch', '{watch}', '--movers', '0', '--json', '{score}'], stdout: '{score0Txt}' },
    scoreReadout: { run: 'node', tool: 'tools/titan/score-gate.mjs', args: ['{preDir}', '{curDir}', '--watch', '{watch}', '--movers', '{band}', '--json', '{score5}'], stdout: '{score5Txt}' },
    geometry: { run: 'python', tool: 'tools/titan/geometry/gate.py', args: ['{curRun}', '{plan}', '--base', '{preRun}', '--json', '{geo}', '{runsRoot}', '{treeRoot}', '{extra}'], stdout: '{geoTxt}' },
    adjudicate: { run: 'node', tool: 'tools/titan/adjudicate.mjs', args: ['{score}', '{plan}', '--base', '{preId}', '--geometry', '{geo}', '{extra}'], stdout: '{out}/adjudicate-final.txt', merge: true },
    probeReadout: { run: 'node', tool: 'tools/titan/probe-readout.mjs', args: ['{score}', '{plan}', '--base', '{preId}', '{extra}'], stdout: '{out}/probe-readout.txt', merge: true },
    control: { run: 'node', tool: 'tools/titan/control-check.mjs', args: ['{pre}', '{cur}', '{plan}', '--json', '{out}/control-final-union.json', '{runsRoot}', '{extra}'], stdout: '{out}/control-final-union.txt', merge: true },
    probeToFinal: { run: 'node', tool: 'tools/titan/ab-diff.mjs', args: ['{probe}', '{cur}', '--threshold', '{abThreshold}', '{runsRoot}', '{extra}'], stdout: '{out}/probe-to-final.txt', merge: true },
    sheets: { run: 'node', tool: 'tools/titan/review-sheets.mjs', args: ['{score5}', '{list}', '{pre}', '{cur}', '{out}/sheets-{list}', '{runsRoot}', '{treeRoot}', '{extra}'] },
    census: { lib: 'censusRun', stdout: '{out}/red-square-census.txt' },
    predictionCells: { run: 'node', tool: 'tools/titan/cells.mjs', args: ['lookup', '{terms}', '{pre}', '{cur}', '{runsRoot}'], stdout: '{out}/prediction-cells.txt', merge: true },
  },
  open: {
    sections: { lib: 'sectionStatus', stdout: '{out}/sections-open.status.txt' },
    scoreOpen: { run: 'node', tool: 'tools/titan/score-gate.mjs', args: ['{preDir}', '{curDir}', '--json', '{out}/score-open.json', '--watch', '{watch}', '--movers', '{band}'], stdout: '{out}/score-open.txt', merge: true },
    scoreOpenMovers0: { run: 'node', tool: 'tools/titan/score-gate.mjs', args: ['{preDir}', '{curDir}', '--json', '{out}/score-open.movers0.json', '--movers', '0'], stdout: '{out}/score-open.movers0.txt', merge: true },
    controlOpen: { run: 'node', tool: 'tools/titan/control-check.mjs', args: ['{pre}', '{cur}', '{plan}', '--json', '{out}/control-open.json', '{runsRoot}', '{extra}'], stdout: '{out}/control-open.txt', merge: true },
    // The record is named after the run's BASENAME: a run given as a path
    // must not turn the file name into a directory tree.
    watchlist: { run: 'node', tool: 'tools/titan/watchlist-check.mjs', args: ['--run', '{cur}', '--watch', '{watch}', '{runsRoot}'], stdout: '{out}/watchlist-check.{curName}.txt', merge: true },
  },
  // The probe read-out renders, argument for argument, the commands the shared
  // plan writes into stage1Probe.readOut / probeRun.readOut (plan/plan-build.py
  // DEFAULT_TOOLS abDiff / score / floors / controls / geometry; record names,
  // order and redirections are the plan's: no 2>&1). Two differences, both
  // invisible in the records: score-gate gets the resolved run DIRS (its CLI
  // reads no runs root; it prints basenames), and {runsRoot} / {treeRoot}
  // add their flag only when given (the plan's strings run from the tree root).
  probe: {
    abDiff: { run: 'node', tool: 'tools/titan/ab-diff.mjs', args: ['{pre}', '{cur}', '--threshold', '{abThreshold}', '{runsRoot}', '{extra}'], stdout: '{out}/abdiff.txt' },
    score: { run: 'node', tool: 'tools/titan/score-gate.mjs', args: ['{preDir}', '{curDir}', '--watch', '{watch}', '--movers', '0', '--json', '{out}/score.json'], stdout: '{out}/score.movers0.txt' },
    floors: { run: 'node', tool: 'tools/titan/probe-readout.mjs', args: ['{out}/score.json', '{plan}', '--sections', '{sections}', '{stage1}', '{extra}'], stdout: '{out}/floors.txt' },
    controls: { run: 'node', tool: 'tools/titan/control-check.mjs', args: ['{pre}', '{cur}', '{plan}', '--sections', '{sections}', '--json', '{out}/controls.json', '{runsRoot}', '{extra}'], stdout: '{out}/controls.txt' },
    geometry: { run: 'python', tool: 'tools/titan/geometry/gate.py', args: ['{curRun}', '{plan}', '--base', '{preRun}', '--sections', '{sections}', '--json', '{out}/geometry.json', '{runsRoot}', '{treeRoot}', '{extra}'], stdout: '{out}/geometry.txt' },
  },
};

// The `{name}` values a template may use (all strings, printed as typed),
// and the whole-element tokens that expand to a list.
export const VALUE_KEYS = ['pre', 'cur', 'curName', 'preId', 'curId', 'preRun', 'curRun', 'probe', 'preDir', 'curDir', 'probeDir', 'watch', 'score', 'score0Txt',
  'score5', 'score5Txt', 'geo', 'geoTxt', 'out', 'band', 'abThreshold', 'terms', 'list', 'sections'];
// {stage1} → ["--stage1"] on a stage-1 probe read-out, [] otherwise (the
// plan's floors command carries the flag on stage 1 only).
export const TOKEN_KEYS = ['{plan}', '{python}', '{extra}', '{runsRoot}', '{treeRoot}', '{stage1}'];
export const LIBS = ['sectionStatus', 'censusRun'];

// A step's command is refused at RUN time (still printable) when its tool is
// a frozen per-wave copy (CONTRACT §1: those are records, run only from a
// scratch mirror), the red-square census CLI (it resolves refs against its
// own tree and takes no tree root: CONTRACT §2 says call censusRun()), or
// anything outside tools/titan/. The test is made on the NORMALISED path,
// compared without letter case where a case-insensitive volume would open
// the same file, so './tools/…', 'tools//titan/…', 'tools/titan/../titan/…'
// or 'tools/titan/Results/…' cannot spell their way past it.
export function runRefusal(tool) {
  const n = path.posix.normalize(tool);
  const low = n.toLowerCase();
  if (!n.startsWith('tools/titan/')) return `${tool} is not a tool under tools/titan/ of this tree`;
  if (low.startsWith('tools/titan/results/')) return `${tool} is a frozen per-wave copy (a record, not an instrument): print-only`;
  if (low === 'tools/titan/red-square-census.mjs') return `${tool} is called as a library (censusRun), never as a CLI`;
  return null;
}

// A spawned tool must be a script its runner loads: node runs .mjs / .js /
// .cjs, python runs .py. A README, a shell script or a folder dies in node
// with exit 1, which a reader's exit 1 cannot be told from, so such a tools
// entry is refused at run time (it still prints).
export const RUNNER_EXT = { node: ['.mjs', '.js', '.cjs'], python: ['.py'] };
export function runnerProblem(run, tool) {
  const ext = path.posix.extname(tool).toLowerCase();
  return (RUNNER_EXT[run] || []).includes(ext) ? null : `${tool} is not a ${run} script (${(RUNNER_EXT[run] || []).join(' / ')})`;
}

// The exit a spawned step counts as: a tool that could not be started or
// that died by a signal judged nothing, so it is 2 (never 0, never 1).
export function spawnExit(r) {
  if (r.error) return 2;
  return r.status === null ? 2 : r.status;
}

// A mover band / ab threshold: a plain non-negative decimal ("0.005"). The
// readers turn anything else into NaN silently (score-gate prints
// "movers(|Δ|>=NaN) 0"), so a typo would read as "no movers". Checked by
// characters, not by a pattern (CodeQL: no backtracking on external text).
export function isDecimal(s) {
  if (typeof s !== 'string' || !s) return false;
  let dots = 0, digits = 0;
  for (const ch of s) {
    if (ch === '.') dots++;
    else if (ch >= '0' && ch <= '9') digits++;
    else return false;
  }
  return dots <= 1 && digits > 0;
}

// Check one tools-table entry; returns a problem string or null. The data
// file is this tool's own format, so it is checked here once, as a whole.
export function templateProblem(t) {
  if (!t || typeof t !== 'object' || Array.isArray(t)) return 'not an object';
  if ('lib' in t) {
    if (!LIBS.includes(t.lib)) return `unknown lib "${t.lib}"`;
    const extra = Object.keys(t).filter(k => k !== 'lib' && k !== 'stdout');
    if (extra.length) return `unknown key(s) ${extra.join(', ')}`;
  } else {
    if (t.run !== 'node' && t.run !== 'python') return 'run must be "node" or "python"';
    if (typeof t.tool !== 'string' || !t.tool) return 'tool must be a non-empty string';
    if (!Array.isArray(t.args) || !t.args.every(a => typeof a === 'string')) return 'args must be an array of strings';
    if ('merge' in t && typeof t.merge !== 'boolean') return 'merge must be a boolean';
    const extra = Object.keys(t).filter(k => !['run', 'tool', 'args', 'stdout', 'merge'].includes(k));
    if (extra.length) return `unknown key(s) ${extra.join(', ')}`;
  }
  if ('stdout' in t && (typeof t.stdout !== 'string' || !t.stdout)) return 'stdout must be a non-empty string';
  return null;
}

// Replace every `{name}` in one string. An unknown name, or a value the
// read-out does not have here, is an error naming the step: a silent "{x}"
// in a command would be run as a literal argument.
export function fill(s, vals, where) {
  let out = '';
  let i = 0;
  while (i < s.length) {
    const a = s.indexOf('{', i);
    if (a < 0) { out += s.slice(i); break; }
    const b = s.indexOf('}', a);
    if (b < 0) { out += s.slice(i); break; }
    const name = s.slice(a + 1, b);
    if (!VALUE_KEYS.includes(name)) throw new Error(`${where}: unknown placeholder {${name}}`);
    if (typeof vals[name] !== 'string') throw new Error(`${where}: no value for {${name}} in this read-out`);
    out += s.slice(i, a) + vals[name];
    i = b + 1;
  }
  return out;
}

// Render one template into { argv (display form: run prefix, tool, args),
// tool, runPrefix, stdout, merge } or { lib, stdout }.
export function render(t, cfg, stepId, vals) {
  const where = `step ${stepId}`;
  const stdout = t.stdout ? fill(t.stdout, vals, where) : null;
  if (t.lib) return { lib: t.lib, stdout };
  const args = [];
  for (const a of t.args) {
    if (TOKEN_KEYS.includes(a)) {
      const key = a.slice(1, -1);
      const list = key === 'extra' ? (cfg.extra[stepId] || []) : cfg.tokens[key];
      if (!Array.isArray(list)) throw new Error(`${where}: no value for ${a} in this read-out`);
      args.push(...list);
    } else {
      args.push(fill(a, vals, where));
    }
  }
  const runPrefix = t.run === 'node' ? ['node'] : cfg.tokens.python;
  if (!Array.isArray(runPrefix) || !runPrefix.length) throw new Error(`${where}: no interpreter for run "${t.run}"`);
  return { run: t.run, runPrefix, tool: t.tool, args, argv: [...runPrefix, t.tool, ...args], stdout, merge: !!t.merge };
}

// The ordered step list. cfg = { tools (merged table for this kind), vals,
// tokens, extra, skip: { [stepId]: reason } }. Pure: every fs fact the
// caller found (a given record, an absent probe run, …) arrives in cfg.skip.
// The sheets step expands to one step per list.
export function steps(kind, cfg) {
  if (!STEP_IDS[kind]) throw new Error(`unknown read-out kind "${kind}"`);
  const out = [];
  for (const id of STEP_IDS[kind]) {
    const t = cfg.tools[id];
    if (!t) throw new Error(`the tools table has no step "${id}"`);
    const skip = (cfg.skip && cfg.skip[id]) || null;
    const lists = id === 'sheets' ? SHEET_LISTS : [null];
    for (const list of lists) {
      const vals = list ? { ...cfg.vals, list } : cfg.vals;
      const stepId = list ? `sheets-${list}` : id;
      out.push({ id: stepId, step: id, skip, cmd: skip ? null : render(t, cfg, id, vals) });
    }
  }
  return out;
}

// Shell-style display of one argv element: bare when it is plainly safe,
// else single-quoted (for --print only; nothing is ever run through a shell).
export function shQuote(s) {
  if (s !== '' && [...s].every(ch => /[A-Za-z0-9_\-./=:,+@%]/.test(ch))) return s;
  return `'${s.split("'").join(`'\\''`)}'`;
}

// The --print text: one line per step.
export function formatPrint(list) {
  return list.map(s => {
    if (s.skip) return `${s.id}  SKIP — ${s.skip}`;
    const c = s.cmd;
    if (c.lib) return `${s.id}  [lib ${c.lib}]${c.stdout ? ` > ${shQuote(c.stdout)}` : ''}`;
    const redir = c.stdout ? ` > ${shQuote(c.stdout)}${c.merge ? ' 2>&1' : ''}` : '';
    const refused = runRefusal(c.tool);
    return `${s.id}  ${c.argv.map(shQuote).join(' ')}${redir}${refused ? `   [run refused: ${refused}]` : ''}`;
  }).join('\n') + '\n';
}

// The prediction terms the closing read-out hands cells.mjs: every corpus
// prediction row's test path (kind != non-corpus), unique, sorted, ".html"
// dropped, then joined by "|" as the last path segment. Statement for
// statement final55-analysis.gen.py (its `terms` / `TERMS` lines); a plan
// without lanes or predictions throws (gen.py's KeyError), which the CLI
// turns into a refusal (exit 2). `lanes` must be an OBJECT: Object.values()
// of 5, true or "" is [] and would read as "no prediction rows".
export function predictionTerms(exp) {
  const set = new Set();
  if (!exp || !exp.lanes || typeof exp.lanes !== 'object' || Array.isArray(exp.lanes)) throw new TypeError('"lanes" must be an object of lanes');
  for (const lane of Object.values(exp.lanes)) {
    for (const p of lane.predictions) {
      if (p.kind === 'non-corpus') continue;
      const cell = p.cell;
      const cut = cell.lastIndexOf(' ');
      set.add((cut < 0 ? cell : cell.slice(0, cut)).split('.html').join(''));
    }
  }
  const terms = [...set].sort();
  return { count: terms.length, terms: terms.map(t => t.split('/').pop()).join('|') };
}

// The text emulation (grep / head / cut / tail / wc of the frozen script),
// the census line and the verdict rules live in readout-verdict.mjs (split
// out to keep both files short); re-exported so callers import one module.
export * from './readout-verdict.mjs';
