// tools/titan/wave-workflow/render.mjs — generate a wave's BUILD Workflow
// script (builder → skeptic → fix → re-verify per lane) from its lanes.json.
//
// Why a generator: a Claude Code Workflow script cannot import modules or
// read files, and its `meta` must be a pure literal. So the lanes data cannot
// be read at run time; instead this tool writes ONE self-contained script per
// wave: the meta literal, the lanes config as JSON, the prompt functions of
// prompts.mjs (emitted with Function.prototype.toString) and the
// orchestration core below. Before this tool each wave hand-copied the
// previous build-workflow.js and swapped literals; see prompts.mjs for the
// drift that caused.
//
// Provenance: the orchestration core (ids filter, per-lane chain, return
// summary) is wave 55's tools/titan/results/wave55-plan/build-workflow.js
// lines 89-103 (git blob 93dc00e585ed8fcdb733c790e7d8a04510ac0d54), verbatim
// apart from passing the context X to the prompt functions.
//
// Usage:
//   node tools/titan/wave-workflow/render.mjs --lanes <lanes.json>
//        [--exp <expectations.json> | --wave <NN>] [--out <file> | --check <file>]
//   no --out / --check: the script on stdout. --out: written there.
//   --check: re-render and byte-compare with <file> (exit 1 on drift).
//   --exp / --wave: refuse unless the plan's lanes keys are exactly
//   "<id>-<name>" of the lanes file, in order (and its `wave` matches); the
//   plan also tells which lanes declare no geometry probe (rule 4 then owes
//   no self-test). Without a plan every lane gets the self-test clause.
// Then: Workflow({ scriptPath: <out>, args: { tree, head, sp, done?, only?, model? } }).
//
// Exit codes: 0 rendered / --check matches; 1 --check drift; 2 usage error
// (incl. an empty or repeated flag value), unreadable or invalid lanes file,
// plan mismatch, unreadable --check file, unwritable --out path.
import fs from 'node:fs';
import path from 'node:path';
import {
  UsageError, takeFlag, positionals, planPath, loadPlan, runMain, isMain,
} from '../gate-common.mjs';
import { EMITTED, LANE, SKEPTIC, metaFor, countWord } from './prompts.mjs';

export const USAGE = 'usage: render.mjs --lanes <lanes.json> [--exp <expectations.json> | --wave <NN>] [--out <file> | --check <file>]';
export const PROFILES = ['own-worktree-v1'];

// Required keys of a lanes file, with their JSON type. lanes.schema.json
// lists the same keys; a test pins the two together.
export const REQUIRED = {
  wave: 'integer', profile: 'string', branch: 'string', devBase: 'string',
  evidenceRun: 'string', baseRun: 'string', openRun: 'string', python: 'string',
  deliveryDecision: 'string', buildTagline: 'string',
  windows: 'array', seamFiles: 'array', paths: 'object', lanes: 'array',
};
export const PATH_KEYS = ['plan', 'expectations', 'manifest', 'briefDir', 'cellsTool', 'refsDir', 'geometryGate'];
// Optional path keys (wave 55 has none). residualSpecs: the residual
// declarations module the SHARED geometry gate reads by --residual-specs
// (verify round N2); without it the gate needs the plan's
// geometryGate.residualSpecs, or it refuses every gating key.
export const OPTIONAL_PATH_KEYS = ['residualSpecs'];
// Run-id keys: they are joined into tools/titan/runs/<id>/ and passed to the
// readers as ids, so a path or an empty string renders a broken command.
export const RUN_KEYS = ['evidenceRun', 'baseRun', 'openRun'];
// `--wave` takes two to four digits (gate-common planPath); the lanes file
// keeps the same range so the meta name and dirs stay wave<NN>-shaped.
export const WAVE_MIN = 10;
export const WAVE_MAX = 9999;
// A per-wave frozen copy of a reader lives under this prefix; anything else
// is a shared tool with the shared command shape (see prompts.mjs rules()).
export const FROZEN_PREFIX = 'tools/titan/results/';

function typeOf(v) {
  if (Array.isArray(v)) return 'array';
  if (Number.isInteger(v)) return 'integer';
  return v === null ? 'null' : typeof v;
}

// Character-class checks (no pattern built from input): a lane id is "L"
// then digits, optionally one lower-case letter (L7a); a lane name is
// lower-case words joined by "-". Both end up in paths and labels.
function isLaneId(s) {
  if (typeof s !== 'string' || s.length < 2 || s[0] !== 'L') return false;
  const body = s.slice(1);
  const last = body[body.length - 1];
  const digits = last >= 'a' && last <= 'z' ? body.slice(0, -1) : body;
  return digits.length > 0 && [...digits].every((c) => c >= '0' && c <= '9');
}
function isLaneName(s) {
  // Same language as the schema's ^[a-z0-9]+(-[a-z0-9]+)*$: no leading,
  // trailing or doubled "-" (a test runs both on the same samples).
  return typeof s === 'string' && s.length > 0 && s[0] !== '-' && s[s.length - 1] !== '-' && !s.includes('--')
    && [...s].every((c) => (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c === '-');
}
// A run id: [A-Za-z0-9_] then [A-Za-z0-9._-]* (no "/", so never a path).
function isRunId(s) {
  const ok = (c) => (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c === '_';
  return typeof s === 'string' && s.length > 0 && ok(s[0]) && [...s].every((c) => ok(c) || c === '.' || c === '-');
}
// Every string value lands inside prompt text on one line: no control
// character and no U+2028 / U+2029 line separator.
function hasLineBreak(s) {
  return [...s].some((c) => c < ' ' || c === '\u2028' || c === '\u2029' || c === '\u007f');
}
// Blank counts as empty (verify round N4): `python: "   "` rendered
// "` -B <gate>`", the same broken command as an empty string.
function checkText(where, v) {
  if (v.trim().length === 0) throw new UsageError(`lanes file ${where} is empty or blank`);
  if (hasLineBreak(v)) throw new UsageError(`lanes file ${where} holds a control character or line break`);
}
// A path is joined as <tree>/<path> and its spelling decides the reader's
// command shape (FROZEN_PREFIX), so only the one normal spelling is accepted:
// relative, no empty, "." or ".." segment (verify round N3: "./tools/…",
// "a//b" and "tools/titan/results/../cells.mjs" were misclassified).
function isCleanPath(p) {
  return p.split('/').every((seg) => seg !== '' && seg !== '.' && seg !== '..');
}
function checkKeys(where, obj, allowed) {
  for (const k of Object.keys(obj)) {
    if (!allowed.includes(k)) throw new UsageError(`lanes file${where ? ` ${where}` : ''} has unknown key "${k}" (known: ${allowed.join(', ')})`);
  }
}

// Validate a parsed lanes file; throws UsageError naming the first problem.
export function validateLanes(lanes) {
  if (typeOf(lanes) !== 'object') throw new UsageError('lanes file is not a JSON object');
  for (const [k, ty] of Object.entries(REQUIRED)) {
    if (!(k in lanes)) throw new UsageError(`lanes file lacks "${k}"`);
    if (typeOf(lanes[k]) !== ty) throw new UsageError(`lanes file "${k}" must be ${ty}, got ${typeOf(lanes[k])}`);
  }
  // Unknown keys are refused, not dropped: a key from another profile (the
  // wave-52 v2 dependsOn) would otherwise vanish without a trace.
  checkKeys('', lanes, Object.keys(REQUIRED));
  if (lanes.wave < WAVE_MIN || lanes.wave > WAVE_MAX) throw new UsageError(`lanes file "wave" must be ${WAVE_MIN}..${WAVE_MAX} (two to four digits, as --wave), got ${lanes.wave}`);
  if (!PROFILES.includes(lanes.profile)) throw new UsageError(`unknown profile "${lanes.profile}" (known: ${PROFILES.join(', ')})`);
  for (const k of Object.keys(REQUIRED)) if (REQUIRED[k] === 'string') checkText(`"${k}"`, lanes[k]);
  for (const k of RUN_KEYS) {
    if (!isRunId(lanes[k])) throw new UsageError(`lanes file "${k}" must be a run id ([A-Za-z0-9_][A-Za-z0-9._-]*), got ${JSON.stringify(lanes[k])}`);
  }
  checkKeys('paths', lanes.paths, [...PATH_KEYS, ...OPTIONAL_PATH_KEYS]);
  for (const k of [...PATH_KEYS, ...OPTIONAL_PATH_KEYS.filter((o) => o in lanes.paths)]) {
    if (typeof lanes.paths[k] !== 'string') throw new UsageError(`lanes file paths.${k} must be a non-empty string`);
    checkText(`paths.${k}`, lanes.paths[k]);
    if (!isCleanPath(lanes.paths[k])) throw new UsageError(`lanes file paths.${k} must be a normal path relative to the tree root (no leading "/", no "", "." or ".." segment), got ${lanes.paths[k]}`);
  }
  // A frozen per-wave gate takes no --residual-specs (its specs sit beside it):
  // refused rather than silently dropped from the command.
  if ('residualSpecs' in lanes.paths && lanes.paths.geometryGate.startsWith(FROZEN_PREFIX)) {
    throw new UsageError(`lanes file paths.residualSpecs needs a shared geometryGate (outside ${FROZEN_PREFIX}); ${lanes.paths.geometryGate} is a frozen per-wave copy`);
  }
  for (const k of ['windows', 'seamFiles']) {
    if (!lanes[k].every((s) => typeof s === 'string')) throw new UsageError(`lanes file "${k}" must hold strings`);
    if (lanes[k].length === 0) throw new UsageError(`lanes file "${k}" is empty (the rules quote it)`);
    lanes[k].forEach((s, i) => checkText(`${k}[${i}]`, s));
  }
  if (lanes.lanes.length === 0) throw new UsageError('lanes file has no lanes');
  const seen = new Set();
  for (const l of lanes.lanes) {
    if (!l || !isLaneId(l.id)) throw new UsageError(`bad lane id ${JSON.stringify(l && l.id)} (want L<digits>[a-z])`);
    checkKeys(`lane ${l.id}`, l, ['id', 'name']);
    if (!isLaneName(l.name)) throw new UsageError(`bad lane name ${JSON.stringify(l.name)} for ${l.id} (lower-case words joined by "-")`);
    if (seen.has(l.id)) throw new UsageError(`duplicate lane id ${l.id}`);
    seen.add(l.id);
  }
  return lanes;
}

// The config object C the generated script carries. Derived values (the lane
// map, the count word, the per-wave dir and worktree prefixes) are computed
// here so the emitted script holds data only.
export function configFromLanes(lanes) {
  validateLanes(lanes);
  const C = {};
  for (const k of Object.keys(REQUIRED)) C[k] = lanes[k];
  C.L = Object.fromEntries(lanes.lanes.map((l) => [l.id, l.name]));
  C.laneCountWord = countWord(lanes.lanes.length);
  C.lanesNoun = lanes.lanes.length === 1 ? 'lane' : 'lanes';
  // The command shape of the two readers the prompts tell lanes to run
  // (skeptic round S1): a frozen per-wave copy keeps the wave-55 shape; a
  // shared tool needs the plan flag (gate.py) or the subcommand (cells.mjs).
  C.geometryPlanFlag = !lanes.paths.geometryGate.startsWith(FROZEN_PREFIX);
  C.cellsVerb = lanes.paths.cellsTool.startsWith(FROZEN_PREFIX) ? '' : 'lookup ';
  C.laneDirPrefix = `tools/titan/results/wave${lanes.wave}-`;
  C.worktreePrefix = `wave${lanes.wave}`;
  return C;
}

// The orchestration core, identical in waves 53-55 apart from the return
// mapping (this is wave 55's). `ids` filters by EXACT id (the wave-52 v1
// startsWith bug routed L10-L12 to L1). Reverify runs even when the fix
// agent died (wave-55 behaviour, kept).
const CORE = `const ids = Object.keys(L).filter((id) => !DONE.has(id) && (!ONLY || ONLY.has(id)))
log(\`lanes this run: \${ids.join(' ')} (done: \${[...DONE].join(' ') || 'none'})\`)

phase('Build')
const results = await parallel(ids.map((id) => async () => {
  const built = await agent(buildPrompt(X, id), { label: \`build:\${id}-\${L[id]}\`, phase: 'Build', model: M, schema: LANE })
  if (!built) return { id, built: null }
  const sk = await agent(skepticPrompt(X, id), { label: \`skeptic:\${id}\`, phase: 'Skeptics', model: M, schema: SKEPTIC })
  if (!sk || !sk.mustFixBeforeGate) return { id, built, skeptic: sk }
  const must = sk.defects.filter((d) => d.severity !== 'nit')
  const fixed = await agent(fixPrompt(X, id, must), { label: \`fix:\${id}\`, phase: 'Fix', model: M, schema: LANE })
  const re = await agent(reverifyPrompt(X, id), { label: \`reverify:\${id}\`, phase: 'Fix', model: M, schema: SKEPTIC })
  return { id, built, skeptic: sk, fixed, reverified: re }
}))
return { lanes: results.filter(Boolean).map((r) => ({ id: r.id, status: r.fixed?.status || r.built?.status, summary: (r.fixed || r.built)?.summary?.slice(0, 500), patches: (r.fixed || r.built)?.patches, windowRequests: (r.fixed || r.built)?.windowRequests, censusDelta: (r.fixed || r.built)?.censusDelta, skeptic: r.skeptic && { verdict: r.skeptic.verdict, mustFix: r.skeptic.mustFixBeforeGate, defects: r.skeptic.defects.length }, reverified: r.reverified && { verdict: r.reverified.verdict, mustFix: r.reverified.mustFixBeforeGate }, notVerified: (r.fixed || r.built)?.notVerified })) }
`;

// Render the whole script. Pure and deterministic (no clock, no random): a
// committed render can be re-checked byte for byte, and Workflow resume,
// which keys on prompt prefixes, sees the same prompts on every run.
// `sourceName` is the lanes file's basename, for the header only. `plan`:
// the plan given by --exp / --wave (already cross-checked), or none.
export function renderScript(lanes, { sourceName = 'lanes.json', plan = null } = {}) {
  const C = configFromLanes(lanes);
  // Lanes whose plan entry declares no geometry probe (closing step,
  // forward-use-chain-2 N2): the geometry gate refuses "0 keys in scope" for
  // them, so rule (4) must not tell them to get exit 0 from a self-test. The
  // key is added only when non-empty, so a wave whose lanes all have probes
  // (wave 55) carries the same config as before. Without a plan the render
  // cannot know and keeps the self-test clause for every lane.
  const none = noProbeLanes(lanes, plan);
  if (none.length) C.noGeometryProbe = none;
  // The name goes into a // comment line of the script: printable ASCII only,
  // so a line break (or U+2028) in a file name cannot put text on a code line.
  if (![...sourceName].every((c) => c >= ' ' && c <= '~')) {
    throw new UsageError(`lanes file name ${JSON.stringify(sourceName)} must be printable ASCII (it is quoted in the script header)`);
  }
  const out = [];
  out.push(`export const meta = ${JSON.stringify(metaFor(lanes), null, 2)}`);
  out.push(`// GENERATED by tools/titan/wave-workflow/render.mjs (profile ${C.profile}) from ${sourceName}, wave ${C.wave}.`);
  out.push('// Do not edit by hand: change the lanes file or prompts.mjs and re-render; `render.mjs --check <this file>` detects drift.');
  out.push("// args: { tree, head, sp, done?: ['L1', …], only?: ['L2'], model? }");
  out.push(`const C = ${JSON.stringify(C)}`);
  out.push('const L = C.L');
  out.push('const X = Object.assign({}, C, { T: args.tree, HEAD: args.head, SPD: args.sp })');
  out.push('const DONE = new Set(args.done || [])');
  out.push('const ONLY = args.only ? new Set(args.only) : null');
  out.push("const M = args.model || 'opus'");
  out.push(`const LANE = ${JSON.stringify(LANE)}`);
  out.push(`const SKEPTIC = ${JSON.stringify(SKEPTIC)}`);
  for (const fn of EMITTED) out.push(fn.toString());
  out.push(CORE);
  return out.join('\n');
}

// The lane ids whose plan entry ("<id>-<name>") has no geometry probe: the
// key absent, null, or an empty list. A non-list is left to the plan's own
// checks (plan-build refuses it): it is not read as "no probe".
export function noProbeLanes(lanes, plan) {
  if (!plan || !plan.lanes || typeof plan.lanes !== 'object') return [];
  return lanes.lanes.filter((l) => {
    const entry = plan.lanes[`${l.id}-${l.name}`];
    const probes = entry && typeof entry === 'object' ? entry.geometryProbes : undefined;
    return probes === undefined || probes === null || (Array.isArray(probes) && probes.length === 0);
  }).map((l) => l.id);
}

// --exp / --wave cross-check: the plan's lanes keys must be exactly the
// lanes file's "<id>-<name>", in order, and a plan `wave` must match.
export function crossCheckPlan(lanes, plan) {
  const want = lanes.lanes.map((l) => `${l.id}-${l.name}`);
  const have = Object.keys((plan && plan.lanes) || {});
  if (want.join('\n') !== have.join('\n')) {
    throw new UsageError(`plan lanes [${have.join(', ')}] differ from the lanes file [${want.join(', ')}]`);
  }
  if (plan.wave !== undefined && plan.wave !== lanes.wave) {
    throw new UsageError(`plan is wave ${plan.wave}, lanes file is wave ${lanes.wave}`);
  }
}

const VALUE_FLAGS = ['--lanes', '--exp', '--wave', '--out', '--check'];

// The CLI. Returns the exit code; output goes to the given streams.
export function main(argv, { stdout = process.stdout, stderr = process.stderr } = {}) {
  for (const a of argv) {
    if (a.startsWith('--') && !VALUE_FLAGS.includes(a)) throw new UsageError(`unknown flag ${a}`);
  }
  // A repeated flag is refused (takeFlag would read the first, silently).
  const count = {};
  for (let i = 0; i < argv.length; i++) {
    if (VALUE_FLAGS.includes(argv[i])) { count[argv[i]] = (count[argv[i]] || 0) + 1; i++; }
  }
  for (const f of VALUE_FLAGS) if (count[f] > 1) throw new UsageError(`${f} given more than once`);
  const extra = positionals(argv, VALUE_FLAGS);
  if (extra.length) throw new UsageError(`unexpected argument ${extra[0]}`);
  // Presence is `!== undefined`, never truthiness, and an empty value is a
  // usage error: `--check "$PIN"` with PIN unset must not pass (skeptic S2).
  const opt = {};
  for (const f of VALUE_FLAGS) {
    opt[f] = takeFlag(argv, f);
    if (opt[f] === '') throw new UsageError(`${f} given an empty value`);
  }
  const { '--lanes': lanesFile, '--exp': exp, '--wave': wave, '--out': outFile, '--check': checkFile } = opt;
  if (lanesFile === undefined) throw new UsageError('--lanes <lanes.json> is required');
  if (outFile !== undefined && checkFile !== undefined) throw new UsageError('give --out OR --check, not both');
  let lanes;
  try {
    lanes = JSON.parse(fs.readFileSync(lanesFile, 'utf8'));
  } catch (e) {
    throw new UsageError(`cannot read lanes file ${lanesFile}: ${e.message}`);
  }
  validateLanes(lanes);
  const plan = exp !== undefined || wave !== undefined ? loadPlan(planPath({ exp, wave })) : null;
  if (plan) crossCheckPlan(lanes, plan);
  const text = renderScript(lanes, { sourceName: path.basename(lanesFile), plan });
  if (checkFile !== undefined) {
    // An absent or unreadable pin (ENOENT, a directory, no permission) is a
    // missing input (exit 2), never exit 1, which means drift.
    let pinned;
    try {
      pinned = fs.readFileSync(checkFile, 'utf8');
    } catch (e) {
      throw new UsageError(`cannot read --check file ${checkFile}: ${e.message}`);
    }
    if (pinned === text) {
      stdout.write(`render --check: ${checkFile} matches ${lanesFile}\n`);
      return 0;
    }
    stderr.write(`render --check: DRIFT — ${checkFile} differs from a fresh render of ${lanesFile}\n`);
    return 1;
  }
  if (outFile !== undefined) {
    try {
      fs.writeFileSync(outFile, text);
    } catch (e) {
      throw new UsageError(`cannot write --out file ${outFile}: ${e.message}`);
    }
    stdout.write(`render: wrote ${outFile} (wave ${lanes.wave}, ${lanes.lanes.length} lanes)\n`);
    return 0;
  }
  stdout.write(text);
  return 0;
}

if (isMain(import.meta.url)) {
  process.exitCode = runMain((argv) => main(argv), process.argv.slice(2), USAGE);
}
