#!/usr/bin/env node
// tools/titan/corpus-snapshot.mjs — write a wave's published corpus snapshot
// (tools/titan/results/corpus-v6-<n>.json) from the scorer's --movers 0.005
// record, the wave's prose note and its per-wave args file.
//
// Why this file exists: each wave copied the previous snapshot generator and
// re-typed its constants (make-snapshot54 hard-coded every wave-54 path;
// make-snapshot55 turned them into options whose DEFAULTS were wave 55's,
// including a --date that defaulted to today and a DEV_SHA that defaulted to
// a wave-55 sha — so a re-run on a later day, or for a later wave with one
// option forgotten, silently stamped wrong provenance). Here every
// provenance value is REQUIRED and comes from one per-wave data file, and no
// number in the snapshot is typed by hand: totals, sections and the per-cell
// lists are the score record's.
//
// Usage:
//   node tools/titan/corpus-snapshot.mjs <score.movers0005.json> <note.txt> <out.json> --args <snapshot.args.json>
//        [--args-root <dir>]
//
//   The args file (keys starting with "_" are comments; all others required
//   except reproduceAdjudicate):
//     prev      previous corpus snapshot (wptRef, bucket, passThreshold,
//               criterion, sampling, canvasBoundary carry over)
//     snapshot  the new _snapshot id, e.g. "corpus-v6.22"
//     run/base  the run of record and its base (the record must be base → run)
//     exp       the wave's expectations.json (probeReverts; the scorer line
//               names the watchlist.txt beside it)
//     gate      the wave's gate dir (build-hashes.txt, final/cell-review.json,
//               and the geometry-final.json the reproduce line names)
//     date      YYYY-MM-DD;  devSha  the dev sha line;  against  the prose
//     reproduceAdjudicate  OPTIONAL: the adjudicate command the `reproduce`
//               line ends with. Default: the shared tool, "node
//               tools/titan/adjudicate.mjs <score.json> --exp <exp> --geometry
//               <gate>/geometry-final.json". The wave-54/55 goldens set it to
//               the per-wave copy their records name (the frozen copy printed
//               "node <gate>/adjudicate.mjs <score.json>", a file a wave using
//               the shared toolkit does not have).
//   Paths INSIDE the args file are embedded in the snapshot exactly as written
//   and are read relative to --args-root (default: the cwd, like the three
//   command-line paths and like the frozen copy — so one cwd means one tree;
//   the default used to be the tree holding this tool, which mixed two trees
//   when the tool was run from another checkout). This tool takes no --exp /
//   --wave: the plan it reads is the args file's `exp`, so one file carries a
//   wave's provenance.
//
// Exit codes: 0 wrote <out.json>; 2 usage (an unknown or repeated flag, too),
// a bad args file, a missing / unreadable / malformed input, an unwritable
// output or any error nobody planned for (one REFUSED line through runMain,
// never a stack trace), run == base in the args (a run compared with itself
// earns nothing; the geometry gate and readout refuse the same), or one of the
// recorded refusals (nothing written):
//   ORDER                 the record is not score-gate.mjs <base> → <run>;
//   NOT THE 0.005 RECORD  a mover with |Δ| < 0.005 (the --movers 0 record);
//   NO CELL REVIEW        <gate>/final/cell-review.json missing or without `gained`;
//   CELL REVIEW NOT FOR THIS RUN  its `run` / `against` are not the args' run / base;
//   UNREVIEWED GAINS      a gained cell of the record has no `gained` entry, or an
//                         entry names no gained cell (or one cell twice) — keys
//                         in either spelling, see cell-rows.mjs matchReviewKeys;
//   NO INSTALLED BUILD    no build-hashes.txt block LABELLED "<run> …" (an A/B
//                         arm's block that only mentions the run is not a launch).
// The two review checks and the run == base refusal are new here (the frozen
// copy published an unreviewed gain as earned); the lane note lists them as
// documented differences.
//
// The exit code is set with process.exitCode, never process.exit() (which
// drops stdout still queued for a slow pipe reader).
//
// Provenance: tools/titan/results/wave55-gate/make-snapshot55.mjs (git blob
// f25b6fdb08777841f054eb1af6379feba59c41b6); its snapshot assembly and the
// four refusal lines are kept byte for byte (toolkit-proofs.txt section D
// holds a prefix of each — the record cut the lines; corpus-v6-20.json and
// corpus-v6-21.json reproduce). Inputs are
// read in its order (prev, score, plan; then review, build hashes and note
// only once the checks before them passed), so the same broken input meets
// the same refusal first.
import fs from 'node:fs';
import path from 'node:path';
import { UsageError, takeFlag, positionals, runMain, isMain } from './gate-common.mjs';
import { matchReviewKeys } from './cell-rows.mjs';

export const USAGE = 'usage: corpus-snapshot.mjs <score.movers0005.json> <note.txt> <out.json> --args <snapshot.args.json> [--args-root <dir>]';

// The args-file keys, all required, in the order the usage documents them.
export const ARG_KEYS = ['prev', 'snapshot', 'run', 'base', 'exp', 'gate', 'date', 'devSha', 'against'];

// Optional args-file keys (a non-empty string when present).
export const OPTIONAL_ARG_KEYS = ['reproduceAdjudicate'];

// The value flags; anything else starting with "--" is refused.
const VALUE_FLAGS = ['--args', '--args-root'];

// Every "--" argument must be one of our flags, given once: positionals()
// skips "--" words silently and takeFlag() reads only the first occurrence, so
// "--dry-run", a misspelled flag or a second --args was dropped and the
// snapshot written anyway. Local until gate-common has it.
function rejectUnknownFlags(argv) {
  const seen = new Set();
  for (let i = 0; i < argv.length; i++) {
    if (!argv[i].startsWith('--')) continue;
    if (!VALUE_FLAGS.includes(argv[i])) throw new UsageError(`unknown flag "${argv[i]}" (flags: --args, --args-root)`);
    if (seen.has(argv[i])) throw new UsageError(`${argv[i]} given twice`);
    seen.add(argv[i]); // a flag's value never starts with "--" (takeFlag refuses one)
  }
}

// A plain JSON object (not null, not an array).
const isObj = (x) => !!x && typeof x === 'object' && !Array.isArray(x);

// A lazily supplied input: a function is called when the value is needed.
const get = (x) => (typeof x === 'function' ? x() : x);

// A recorded refusal: printed as "<what>: <why>. Refusing (nothing written)."
// and exit 2 — the frozen copy's exact line (toolkit-proofs.txt holds its prefix).
export class SnapshotRefusal extends Error {
  constructor(what, why) {
    super(`${what}: ${why}. Refusing (nothing written).`);
    this.what = what;
  }
}

// YYYY-MM-DD by character class (no pattern built from input, no Date parse
// that would accept "2026-1-3").
function isIsoDate(s) {
  return s.length === 10 && [...s].every((ch, i) => (i === 4 || i === 7 ? ch === '-' : ch >= '0' && ch <= '9'));
}

// Validate a parsed args object: every key present as a non-empty string, no
// unknown key (a typo such as "devsha" must not fall back to anything).
export function checkArgs(a, file = 'args') {
  if (!a || typeof a !== 'object' || Array.isArray(a)) throw new UsageError(`${file}: not a JSON object`);
  for (const k of Object.keys(a)) {
    if (!k.startsWith('_') && !ARG_KEYS.includes(k) && !OPTIONAL_ARG_KEYS.includes(k)) throw new UsageError(`${file}: unknown key "${k}" (keys: ${[...ARG_KEYS, ...OPTIONAL_ARG_KEYS].join(', ')})`);
  }
  for (const k of ARG_KEYS) {
    if (typeof a[k] !== 'string' || !a[k]) throw new UsageError(`${file}: "${k}" is required (a non-empty string; there are no per-wave defaults)`);
  }
  for (const k of OPTIONAL_ARG_KEYS) {
    if (k in a && (typeof a[k] !== 'string' || !a[k])) throw new UsageError(`${file}: "${k}" must be a non-empty string when given`);
  }
  if (!isIsoDate(a.date)) throw new UsageError(`${file}: "date" must be YYYY-MM-DD, got "${a.date}"`);
  // A run against itself: every cell is "unchanged", so the snapshot would
  // publish 0 gained / 0 lost as a measured result. Run ids name directories,
  // and the runs dir is case-insensitive on macOS, so letter case is folded.
  if (a.run.toLowerCase() === a.base.toLowerCase()) throw new UsageError(`${file}: "run" and "base" name the same run ("${a.run}" / "${a.base}"); a run compared with itself earns nothing`);
  // The frozen copy dropped one trailing slash from the gate dir; so do we,
  // so "<gate>/final/…" in messages and the reproduce line read the same.
  return { ...a, gate: a.gate.endsWith('/') ? a.gate.slice(0, -1) : a.gate };
}

// The run's own installed-build blocks out of build-hashes.txt. Blocks start
// with "== "; only those whose LABEL starts with "<run> " count (an A/B arm's
// label merely mentions the run). Field lines are matched at the fixed column
// spacing installed-build-hash.sh prints; a missing one stays undefined and
// JSON.stringify drops it, as in the frozen copy.
export function parseBuildHashes(text, run) {
  return text.split('\n== ').map((b, i) => (i === 0 && b.startsWith('== ') ? b.slice(3) : b))
    .filter((b) => b.startsWith(`${run} `)).map((b) => {
      const lines = ('== ' + b).split('\n');
      return {
        launch: lines[0].slice(3),
        android: lines.find((l) => l.startsWith('android  serial')),
        androidMatch: lines.find((l) => l.startsWith('android  MATCH') || l.startsWith('android  MISMATCH')),
        ios: lines.find((l) => l.startsWith('ios      udid')),
        iosMatch: lines.find((l) => l.startsWith('ios      MATCH') || l.startsWith('ios      MISMATCH')),
      };
    });
}

// One per-cell list entry, as every v6.20+ snapshot prints it.
const fmt = (c) => `${c.sec}/${c.test} ${c.platform} ${c.prev} -> ${c.cur}`;

// Assemble the snapshot. PURE: every input is passed in (texts and parsed
// JSON); `review`, `hashesText` and `note` may be functions, called only once
// the checks before them passed (the frozen copy's read order). `review` is
// undefined when the file does not exist. Throws SnapshotRefusal for the four
// recorded refusals. A wrong-shaped score, plan or previous snapshot is NOT
// checked shape by shape: it fails where the frozen copy failed (a TypeError),
// and the CLI's runMain turns that into one REFUSED line, exit 2.
// `a` is a checkArgs() result; `scorePath` is only echoed in messages.
export function buildSnapshot({ a, scorePath, score: sc, prev, exp, review: reviewIn, hashesText, note: noteIn }) {
  if (sc.prev !== a.base || sc.cur !== a.run) throw new SnapshotRefusal('ORDER', `${scorePath} is score-gate.mjs ${sc.prev} → ${sc.cur}, the snapshot needs ${a.base} → ${a.run}`);
  const small = sc.movers.filter((c) => Math.abs(c.delta) < 0.005);
  if (small.length) throw new SnapshotRefusal('NOT THE 0.005 RECORD', `${small.length} of its ${sc.movers.length} movers have |Δ| < 0.005 (e.g. ${small[0].sec}/${small[0].test} ${small[0].platform} Δ ${small[0].delta}); the snapshot's source is the --movers 0.005 record (expectations.json corpusSnapshotSource)`);
  const reviewPath = `${a.gate}/final/cell-review.json`;
  const review = get(reviewIn);
  if (review === undefined) throw new SnapshotRefusal('NO CELL REVIEW', `${reviewPath} does not exist (degenerateGains would be empty)`);
  if (!isObj(review)) throw new SnapshotRefusal('NO CELL REVIEW', `${reviewPath} is not a JSON object`);
  if (!review.gained || typeof review.gained !== 'object') throw new SnapshotRefusal('NO CELL REVIEW', `${reviewPath} has no \`gained\` map`);
  for (const [k, v] of Object.entries(review.gained)) {
    if (!isObj(v) || typeof v.label !== 'string') throw new SnapshotRefusal('NO CELL REVIEW', `${reviewPath} gained[${JSON.stringify(k)}] has no label`);
  }
  // The review must be of THIS run pair: a review of another wave's gains,
  // copied forward, would otherwise cover nothing and publish everything.
  if (review.run !== a.run || review.against !== a.base) throw new SnapshotRefusal('CELL REVIEW NOT FOR THIS RUN', `${reviewPath} reviews ${JSON.stringify(review.against)} → ${JSON.stringify(review.run)}, the snapshot is ${a.base} → ${a.run}`);
  // Every gained cell needs a verdict, and every verdict a gained cell: a gain
  // with no entry would be published as earned (an empty `gained` map passed
  // the frozen copy), an entry for another cell would be published under
  // degenerateGains. Keys are matched exactly, in either spelling.
  const m = matchReviewKeys(sc.gained, Object.keys(review.gained));
  const show = (xs) => xs.map((x) => JSON.stringify(x)).join(', ');
  if (m.uncovered.length) throw new SnapshotRefusal('UNREVIEWED GAINS', `${reviewPath} has no \`gained\` entry for ${m.uncovered.length} of the ${sc.gained.length} gained cells of ${scorePath}: ${show(m.uncovered)}`);
  if (m.offRecord.length) throw new SnapshotRefusal('UNREVIEWED GAINS', `${reviewPath} \`gained\` has ${m.offRecord.length} entr${m.offRecord.length === 1 ? 'y' : 'ies'} for no gained cell of ${scorePath}: ${show(m.offRecord)}`);
  if (m.duplicate.length) throw new SnapshotRefusal('UNREVIEWED GAINS', `${reviewPath} \`gained\` names a cell twice (both key spellings?): ${show(m.duplicate)}`);
  const builds = parseBuildHashes(get(hashesText), a.run);
  if (!builds.length) throw new SnapshotRefusal('NO INSTALLED BUILD', `${a.gate}/build-hashes.txt has no block labelled "${a.run} …"`);
  // The frozen copy's expression and order: probeReverts, then the note.
  const probeReverts = (exp.probeDecisions?.reverted ?? []).map((r) => `${r.lane} ${r.unit} (${r.commit} → ${r.revertCommit}, ${r.run}): rule ${r.rule} — ${r.withdrawnPredictions.length} predictions withdrawn, ${(r.mustNotMoveAfter ?? []).length} cells held to must-not-move`);
  // path.join, as the frozen copy: it normalizes the spelling of `exp`.
  const watchlist = path.join(path.dirname(a.exp), 'watchlist.txt');
  const note = get(noteIn);
  // Key order is part of the published bytes: keep the frozen copy's.
  return {
    _snapshot: a.snapshot,
    _note: note.trim(),
    artifact: `tools/titan/runs/${a.run} (gitignored)`,
    wptRef: prev.wptRef,
    devSha: a.devSha,
    date: a.date,
    bucket: prev.bucket, passThreshold: prev.passThreshold, criterion: prev.criterion, sampling: prev.sampling, canvasBoundary: prev.canvasBoundary,
    totals: sc.totals.cur,
    sections: Object.fromEntries(Object.entries(sc.sections).map(([k, v]) => [k, v.cur])),
    perCellDiff: {
      against: a.against,
      scorer: `node tools/titan/score-gate.mjs ${a.base} ${a.run} --watch ${watchlist} --movers 0.005`,
      gained: sc.gained.length, lost: sc.lost.length, newlyMeasured: sc.newlyMeasured.length, unmeasuredNow: sc.unmeasuredNow.length, movers: sc.movers.length,
      gainedCells: sc.gained.map(fmt), lostCells: sc.lost.map(fmt), newlyMeasuredCells: sc.newlyMeasured.map(fmt), unmeasuredNowCells: sc.unmeasuredNow.map(fmt),
      moverCells: sc.movers.map((c) => `${fmt(c)} (${c.delta >= 0 ? '+' : ''}${c.delta})`),
      // A gained cell the review labels anything but FAITHFUL is published
      // here, never counted as earned.
      degenerateGains: Object.entries(review.gained).filter(([, v]) => v.label !== 'FAITHFUL').map(([k, v]) => `${k}: ${v.label} — ${v.what}`),
      // No calibration run in the v6.20+ shape: no instrument change between base and run.
      instrumentOnly: [],
      probeReverts,
    },
    installedBuilds: builds,
    reproduce: `tools/titan/gate-driver.sh ${a.run} --skip-fixture-net, then rm -f /tmp/titan-device-pool/provisioned-* and tools/titan/gate-driver.sh ${a.run} --skip-corpus; score with the perCellDiff.scorer line; adjudicate with ${reproduceAdjudicate(a)}`,
  };
}

// The adjudicate command the reproduce line ends with: the args file's own
// string when given (the two goldens: their per-wave copy), else the shared
// tool on the same score record, plan and geometry record.
export function reproduceAdjudicate(a) {
  return a.reproduceAdjudicate ?? `node tools/titan/adjudicate.mjs <score.json> --exp ${a.exp} --geometry ${a.gate}/geometry-final.json`;
}

// Read a JSON input; an unreadable or non-JSON file is a usage error.
function readJson(file, shown) {
  try { return JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { throw new UsageError(`cannot read ${shown}: ${e.message}`); }
}

// Read a text input; a missing or unreadable file is a usage error.
function readText(file, shown) {
  try { return fs.readFileSync(file, 'utf8'); } catch (e) { throw new UsageError(`cannot read ${shown}: ${e.code || e.message}`); }
}

// The CLI: argv is process.argv minus node and the script.
export function main(argv) {
  if (argv.includes('--exp') || argv.includes('--wave')) throw new UsageError('corpus-snapshot.mjs takes the plan from the args file ("exp"), not --exp / --wave');
  rejectUnknownFlags(argv);
  const argsFile = takeFlag(argv, '--args');
  // Where args-file paths are read from: another tree's results, or a
  // synthetic tree in a test. Default: the cwd (path.resolve of a relative
  // path), the same base as the positionals.
  const root = takeFlag(argv, '--args-root') || '.';
  const pos = positionals(argv, VALUE_FLAGS);
  if (pos.length !== 3) throw new UsageError(`want <score.json> <note.txt> <out.json>, got ${pos.length} positional argument(s)`);
  if (!argsFile) throw new UsageError('--args <snapshot.args.json> is required (every provenance value comes from it; there are no defaults)');
  const [scorePath, notePath, outPath] = pos;
  const a = checkArgs(readJson(argsFile, argsFile), argsFile);
  const inRoot = (p) => path.resolve(root, p);
  const reviewFile = inRoot(`${a.gate}/final/cell-review.json`);
  let snap;
  try {
    // Inputs are read in the frozen copy's order, so the same broken input
    // fails the same way; the review, hashes and note are read (through the
    // functions below) only when buildSnapshot reaches them.
    const prev = readJson(inRoot(a.prev), a.prev);
    const score = readJson(scorePath, scorePath);
    const exp = readJson(inRoot(a.exp), a.exp);
    const hashesFile = inRoot(`${a.gate}/build-hashes.txt`);
    snap = buildSnapshot({
      a, scorePath, score, prev, exp,
      review: () => (fs.existsSync(reviewFile) ? readJson(reviewFile, `${a.gate}/final/cell-review.json`) : undefined),
      hashesText: () => (fs.existsSync(hashesFile) ? readText(hashesFile, `${a.gate}/build-hashes.txt`) : ''),
      note: () => readText(notePath, notePath),
    });
  } catch (e) {
    if (e instanceof SnapshotRefusal) { console.error(e.message); return 2; }
    throw e;
  }
  // An unwritable output throws here and runMain reports it in one line, exit 2.
  fs.writeFileSync(outPath, JSON.stringify(snap, null, 2) + '\n');
  console.log('wrote', outPath, 'totals', JSON.stringify(snap.totals), 'gained', snap.perCellDiff.gained, 'lost', snap.perCellDiff.lost, 'movers', snap.perCellDiff.movers, 'builds', snap.installedBuilds.length, 'probeReverts', snap.perCellDiff.probeReverts.length, 'degenerateGains', snap.perCellDiff.degenerateGains.length);
  return 0;
}

// exitCode, not exit(): let node flush stdout to a slow pipe reader first.
if (isMain(import.meta.url)) process.exitCode = runMain(main, process.argv.slice(2), USAGE);
