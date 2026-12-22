// target-picker-forward-files.mjs — reads the files of the forward check and refuses one that cannot be trusted.
//
// Why it is separate: a class or a count that was changed between two steps gives a smooth table and a wrong verdict. The
// chain is: class file -> names the ranking beside it by digest; won file -> names the class file beside it by digest;
// both carry a seal over their own content. This catches slips and quiet edits. It cannot stop somebody who writes a new
// seal too: only the commits show what a file was at planning time, so the commands print the digests to compare.
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { UsageError, PLATFORMS } from './gate-common.mjs';
import { isObj } from './target-picker-sections.mjs';
import { CLASS_SCHEMA, WON_SCHEMA, cellOf, waveOf, outcomeOf, classOf, failingOf } from './target-picker-forward-rule.mjs';

export const sha256 = (data) => crypto.createHash('sha256').update(data).digest('hex');
const digestOf = ({ seal, ...rest }) => sha256(JSON.stringify(rest));   // the content, whatever the line breaks
export const sealed = (value) => ({ ...value, seal: digestOf(value) });

const keysIn = (v) => (Array.isArray(v) ? v.reduce((n, x) => n + keysIn(x), 0) : isObj(v) ? Object.values(v).reduce((n, x) => n + 1 + keysIn(x), 0) : 0);
// The digest is of the very bytes that were parsed: a second read could see another file.
function readJson(file) {
  let bytes, json;
  try { bytes = fs.readFileSync(file); } catch (err) { throw new UsageError(`${file}: cannot read (${err.code ?? err.message})`); }
  const text = bytes.toString('utf8');
  try { json = JSON.parse(text); } catch { throw new UsageError(`${file}: not a JSON file`); }
  // JSON.parse keeps the last of two equal names without a word: a lane written twice would lose its first half.
  const written = [...text.matchAll(/"(?:[^"\\]|\\.)*"(\s*:)?/g)].filter((m) => m[1]).length;
  if (written !== keysIn(json)) throw new UsageError(`${file}: a name stands twice in one place (for example a lane): one of the two would be lost`);
  return { json, sha256: sha256(bytes) };
}

const isRank = (n) => Number.isInteger(n) && n >= 1;

// The JSON of `rank` -> { file, run, generatedAt, history, sha256, tests: Map test -> { rank, cells: { platform: passes } } }.
export function readRanking(file) {
  const { json: r, sha256: digest } = readJson(file), refuse = (why) => { throw new UsageError(`${file}: ${why}`); };
  if (r?.schema !== 'target-picker/1') refuse('not a target-picker/1 ranking; make one with: target-picker.mjs rank <run> --json <file>');
  if (r.partial !== false) refuse('a PARTIAL ranking: part of its run was not read, so a lane cannot be classed from it');
  const tests = new Map();
  let failing = 0;
  if (typeof r.run !== 'string' || r.run === '' || !Array.isArray(r.groups)) refuse('a damaged ranking: no run or no groups');
  if (Number.isNaN(Date.parse(r.generatedAt))) refuse('its run has no date, so nobody could show later that the closing run is newer');
  for (const g of r.groups) {
    if (!isRank(g?.rank) || !Array.isArray(g.tests)) refuse('a damaged ranking: a group without a rank or tests');
    for (const t of g.tests) {
      const cells = Object.entries(isObj(t?.cells) ? t.cells : {});
      if (!cells.length || !cells.every(([p, c]) => PLATFORMS.includes(p) && typeof c?.pass === 'boolean')) refuse(`a damaged ranking: the cells of ${t?.test} cannot be read`);
      if (tests.has(t.test)) refuse(`a damaged ranking: ${t.test} is in two groups`);
      tests.set(t.test, { rank: g.rank, cells: Object.fromEntries(cells.map(([p, c]) => [p, c.pass])) });
      failing += cells.filter(([, c]) => !c.pass).length;
    }
  }
  if (failing !== r.read?.failing) refuse(`a damaged ranking: its groups hold ${failing} failing cells, its own count is ${r.read?.failing}`);
  if (failing === 0) refuse('no failing cell in this ranking, so no lane can be classed');
  return { file: path.basename(file), run: r.run, generatedAt: r.generatedAt, history: r.history !== null, sha256: digest, tests };
}

const shorten = (value) => { const s = String(value); return s.length > 70 ? `${s.slice(0, 67)}...` : s; };

// The plan -> { wave, sha256, lanes: [{ lane, rows: [{ test, platform, from, to }], notCells }] }. Every row that cannot
// be read is named, and one is enough to refuse: a skipped row could turn a lane into the other class.
export function readPlan(file) {
  const { json: plan, sha256: digest } = readJson(file), wave = waveOf(plan?.wave), faults = [], lanes = [];
  if (wave === null) throw new UsageError(`${file}: no wave number: is this a plan (expectations.json)?`);
  if (!isObj(plan.lanes) || Object.keys(plan.lanes).length === 0) throw new UsageError(`${file}: no lanes in this plan`);
  for (const [lane, l] of Object.entries(plan.lanes)) {
    if (!Array.isArray(l?.predictions)) throw new UsageError(`${file}: lane ${lane} has no list of predictions`);
    const rows = [], seen = new Set();
    let notCells = 0;
    l.predictions.forEach((p, i) => {
      // The plan's own mark for a row about something else than a scored cell (plan_engine.py: kind "non-corpus").
      if (p?.kind === 'non-corpus' && p.from === '-' && p.to === '-') { notCells++; return; }
      const cell = cellOf(p?.cell), from = outcomeOf(p?.from), to = outcomeOf(p?.to);
      const id = cell && `${cell.test} ${cell.platform}`;
      const fault = !cell ? 'is not "<test>.html <platform>"' : !from ? `from "${shorten(p.from)}" is not one of "P ..." and "f ..."`
        : !to ? `to "${shorten(p.to)}" is not one of "P ..." and "f ..."` : seen.has(id) ? 'stands twice in this lane' : null;
      if (fault) { faults.push(`${lane} row ${i + 1} "${shorten(p?.cell)}": ${fault}`); return; }
      seen.add(id);
      rows.push({ ...cell, from, to });
    });
    lanes.push({ lane, rows, notCells });
  }
  if (faults.length) throw new UsageError(`${file}: cannot read ${faults.length} prediction row${faults.length === 1 ? '' : 's'}, and none is guessed: ${faults.join('; ')}. Correct the plan's data file (lanes.txt) and build the plan again: a change made in expectations.json is lost at the next build`);
  return { wave, sha256: digest, lanes, probed: (plan.probeDecisions?.reverted?.length ?? 0) > 0 };
}

// ── the run of record ───────────────────────────────────────────────────────────────────────────────────
// Which finished run of a wave could close it, by its name alone: no leading zeros, and never the opening run.
export const couldClose = (name, wave) => name.startsWith(`wave${waveOf(wave)}-`) && name !== `wave${waveOf(wave)}-open`;
// "tools/titan/runs/wave52-ship (gitignored)" -> "wave52-ship", the form corpus-snapshot.mjs writes.
const runNamed = (artifact) => (typeof artifact === 'string' ? path.posix.basename(artifact.split(' (')[0].trim()) : '');

// The wave's corpus snapshot -> { file, sha256, artifact, run }: the run it names is the one the wave shipped from.
export function readRecord(file) {
  const { json, sha256: digest } = readJson(file), run = runNamed(json?.artifact);
  if (run === '') throw new UsageError(`${file}: has no "artifact" text that names a run, so it is not a corpus snapshot (tools/titan/results/corpus-v6-<n>.json)`);
  return { file, sha256: digest, artifact: json.artifact, run };
}

// ── our own two files ───────────────────────────────────────────────────────────────────────────────────
function checkOwn(file, json, schema, step) {
  if (json?.schema !== schema || waveOf(json.wave) === null || typeof json.ranking?.run !== 'string') throw new UsageError(`${file}: not a ${schema} file; make one with: target-picker.mjs forward ${step}`);
  if (json.seal !== digestOf(json)) throw new UsageError(`${file}: its content is not what the tool wrote (the seal does not match): take the committed file again`);
}

function checkLanes(file, lanes, wellFormed) {
  const refuse = (why) => { throw new UsageError(`${file}: ${why}`); };
  if (!Array.isArray(lanes) || lanes.length === 0) refuse('no lanes');
  if (new Set(lanes.map((l) => l?.lane)).size !== lanes.length) refuse('a lane stands twice in it');
  for (const l of lanes) {
    if (typeof l?.lane !== 'string' || !Array.isArray(l.targets) || !l.targets.every((t) => cellOf(t?.cell) && isRank(t.rank) && wellFormed(t))
      || new Set(l.targets.map((t) => t.cell)).size !== l.targets.length) refuse(`lane ${l?.lane}: its target cells cannot be read`);
    if (l.class !== classOf(l.targets)) refuse(`lane ${l.lane}: class "${l.class}" does not follow from its target cells; was the file edited?`);
  }
}

// The file that `file` was made from: it stands beside it, under the recorded name, with the recorded digest.
function beside(file, made, read) {
  if (typeof made?.file !== 'string' || path.basename(made.file) !== made.file) throw new UsageError(`${file}: does not name the file it was made from`);
  const from = read(path.join(path.dirname(file), made.file));
  if (from.sha256 !== made.sha256) throw new UsageError(`${file}: was made from another ${made.file} than the one beside it now (sha256 ${from.sha256}, recorded ${made.sha256})`);
  return from;
}

export function readClass(file) {
  const { json: c, sha256: digest } = readJson(file);
  checkOwn(file, c, CLASS_SCHEMA, 'class');
  checkLanes(file, c.lanes, () => true);
  const ranking = beside(file, c.ranking, readRanking);
  // Ranks and failing cells are held against the ranking itself. The classes are not worked out again from a plan.
  if (JSON.stringify(c.failingThen) !== JSON.stringify(failingOf(ranking))) throw new UsageError(`${file}: its list of failing cells is not the ranking's`);
  for (const l of c.lanes) for (const t of l.targets) {
    const { test, platform } = cellOf(t.cell), known = ranking.tests.get(test);
    if (known?.cells[platform] !== false || known.rank !== t.rank) throw new UsageError(`${file}: lane ${l.lane}: ${t.cell} does not fail at rank ${t.rank} in ${c.ranking.file}`);
  }
  return { ...c, file: path.basename(file), sha256: digest };
}

const aims = (lanes) => JSON.stringify(lanes.map((l) => [l.lane, l.class, l.targets.map((t) => [t.cell, t.rank])]));
export function readWon(file) {
  const { json: w } = readJson(file);
  checkOwn(file, w, WON_SCHEMA, 'close');
  checkLanes(file, w.lanes, (t) => ['pass', 'fail', 'not scored'].includes(t.now));
  for (const l of w.lanes) if (l.won !== l.targets.filter((t) => t.now === 'pass').length) throw new UsageError(`${file}: lane ${l.lane}: won ${l.won} does not follow from its target cells; was the file edited?`);
  const { name, generatedAt, record } = w.closing ?? {};
  if (![name, generatedAt, record?.file, record?.sha256].every((x) => typeof x === 'string') || runNamed(record.artifact) !== name || !couldClose(name, w.wave)) throw new UsageError(`${file}: does not name a closing run of wave ${w.wave} and the corpus snapshot that says so; count the wave again with: target-picker.mjs forward close`);
  const classed = beside(file, w.classFile, readClass);
  if (waveOf(classed.wave) !== waveOf(w.wave) || aims(classed.lanes) !== aims(w.lanes)) throw new UsageError(`${file}: its wave, lanes, classes or target cells are not those of ${w.classFile.file}`);
  return w;
}

// The file that --replace would write over: null when there is none, else its content if it is of the same kind and wave.
export function replaceable(file, { schema, wave }) {
  let old = null;
  try { old = JSON.parse(fs.readFileSync(file, 'utf8')); } catch { /* not ours, so it is not replaced */ }
  return old?.schema === schema && waveOf(old.wave) === waveOf(wave) ? old : null;
}
