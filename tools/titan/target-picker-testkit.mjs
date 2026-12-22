// tools/titan/target-picker-testkit.mjs — made-up gate runs for the target picker's tests. No tool imports this file.
//
// Why it is a file of its own: importing it from a test file would run that file's tests, and the reader itself writes
// nothing. Scores, rule flags and file names have the shape that loadRun (score-gate.mjs) reads.
import fs from 'node:fs';
import path from 'node:path';
import { stemOfKey } from './lanekit.mjs';
import { PLATFORMS, CAPTURE_DIRS } from './gate-common.mjs';
import { VETO_FIELDS } from './target-picker-read.mjs';
import { CLASS_SCHEMA, WON_SCHEMA } from './target-picker-forward-rule.mjs';
import { sealed, sha256 } from './target-picker-forward-files.mjs';

// Write a made-up run into the temp folder `dir`, return `dir`. spec: { log: 'text' | null, generatedAt, sections:
// { <sec>: { tests: { <key>: { web, ios, android, doc, ...raw result fields } }, listed: [], captures: { ios: 1 },
// manifest: false | object } } }. A platform is a score, or an object laid over the default diff (an undefined value
// removes that field). Each test is listed and captured.
export function makeSynthRun(dir, { log, generatedAt = '2001-02-03T04:05:06.000Z', sections }) {
  const put = (rel, text) => {
    fs.mkdirSync(path.dirname(path.join(dir, rel)), { recursive: true });
    fs.writeFileSync(path.join(dir, rel), text);
  };
  if (log !== null) put('gate-driver/driver.log', log ?? `[gate-driver] run-id=synth sections=${Object.keys(sections).length}\n`);
  if (generatedAt !== null) put('manifest.json', JSON.stringify({ generatedAt }));
  fs.mkdirSync(path.join(dir, 'sections'), { recursive: true });
  for (const [sec, { tests = {}, listed, captures = {}, manifest }] of Object.entries(sections)) {
    const at = `sections/${sec}`, keys = Object.keys(tests), results = {}, stemOf = (k) => stemOfKey(sec, k);
    for (const [key, { doc, web, ios, android, ...raw }] of Object.entries(tests)) {
      const diffs = {};
      for (const [p, v] of Object.entries({ web, ios, android })) {
        if (v === undefined) continue;
        const over = typeof v === 'number' ? { ssim: v } : v, wptPass = over.ssim >= 0.95 && !VETO_FIELDS.some((f) => over[f]);
        const clean = Object.fromEntries([...VETO_FIELDS, 'blankCaptureVsInkedRef'].map((f) => [f, false]));
        diffs[`${p}-ref`] = { ...clean, wptPass, ...over };
      }
      results[key] = { notApplicableTags: [], lossyReasons: [], browserRef: { path: `tools/wpt/refs/${stemOf(key)}.png`, diffs }, ...raw };
      if (doc) put(`${at}/per-test-ir/${stemOf(key)}.json`, JSON.stringify({ components: doc }));
    }
    put(`${at}/tests.list`, (listed ?? keys).map((k) => `${k}\n`).join(''));
    for (const p of PLATFORMS) keys.slice(0, captures[p] ?? keys.length).forEach((k) => put(`${at}/${CAPTURE_DIRS[p]}/${stemOf(k)}.png`, ''));
    if (manifest !== false) put(`${at}/manifest.json`, JSON.stringify(manifest ?? { wpt: { results } }));
  }
  return dir;
}

// Write a made-up corpus snapshot that names `run` as the run its wave shipped from, in the words corpus-snapshot.mjs uses.
export function makeRecord(file, run) {
  fs.writeFileSync(file, JSON.stringify({ _snapshot: 'made-up', artifact: `tools/titan/runs/${run} (gitignored)` }));
  return file;
}

// Write a made-up plan folder of the forward check into `dir` (ranking, class file, won file) and return the won file's
// path. picker, other: the wins of each lane. Picker lanes have 9 target cells in group 1, other lanes 9 in group 30,
// `none` lanes no target. change: edits the won file before it is sealed.
export function makeWonFolder(dir, wave, picker, other, { none = 0, change = () => {}, day = '2001-06-01', history = { rows: 0 } } = {}) {
  const save = (name, value) => { const text = JSON.stringify(value); fs.writeFileSync(path.join(dir, name), text); return { file: name, sha256: sha256(text) }; };
  fs.mkdirSync(dir, { recursive: true });
  const group = (rank) => Array.from({ length: 9 }, (_, n) => ({ test: `css/sec-a/r${rank}-${n}.html`, cells: { web: { pass: false } } }));
  const lane = (kind, rank) => (won, i) => ({ lane: `${kind}${i}`, class: kind, won, targets: group(rank).map((t, n) => ({ cell: `${t.test} web`, rank, now: n < won ? 'pass' : 'fail' })) });
  const lanes = [...picker.map(lane('picker', 1)), ...other.map(lane('other', 30)), ...Array.from({ length: none }, (_, i) => ({ lane: `none${i}`, class: 'none', won: 0, targets: [] }))];
  const run = `synth-${wave}-open`, generatedAt = '2001-01-01T00:00:00.000Z';
  const rank = save('rank.json', { schema: 'target-picker/1', run, partial: false, generatedAt, read: { failing: 18 }, history, groups: [1, 30].map((r) => ({ rank: r, tests: group(r) })) });
  const shared = { wave, ranking: { ...rank, run, generatedAt, history: history !== null }, plan: { sha256: '0', probed: false } };
  const failingThen = [1, 30].flatMap((r) => group(r).map((t) => `${t.test} web`));
  const classFile = save('class.json', sealed({ schema: CLASS_SCHEMA, ...shared, lanes: lanes.map(({ won, targets, ...l }) => ({ ...l, targets: targets.map(({ now, ...t }) => t) })), failingThen }));
  const name = `wave${wave}-final`, record = { file: 'snapshot.json', sha256: '0', artifact: `tools/titan/runs/${name} (gitignored)` };
  const closing = { run: name, name, generatedAt: `${day}T00:00:00.${String(wave).padStart(3, '0')}Z`, record };
  const file = { schema: WON_SCHEMA, ...shared, classFile, closing, lanes };
  change(file);
  save('won.json', sealed(file));
  return path.join(dir, 'won.json');
}
