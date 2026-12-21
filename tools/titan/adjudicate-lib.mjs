// tools/titan/adjudicate-lib.mjs — the closing-gate adjudicator's rules, as a pure function.
//
// What it is for: after a wave's closing device gate, the score of record
// (score-gate.mjs <base> <run> --movers 0 --json …) is checked against rules
// the plan (expectations.json) wrote down BEFORE any lane landed:
//   R1  lost cells ⊆ expected.lost;
//   R2  unmeasured-now ⊆ expected.unmeasuredNow, newly measured ⊆
//       expected.newlyMeasured (the denominator does not move);
//   R3  no missing section, no short column;
//   R4  every GATING prediction with a floor meets it (verdict and score);
//       the others are read out, never enforced;
//   R5  every must-not-move cell (lane lists, mustNotMoveComplement.cells and
//       the cells a probe revert holds) is unchanged in verdict and within
//       MNM_TOLERANCE in score;
//   R6  a flip onto a degenerate-by-construction cell is reported, never
//       counted as a gain — unless degenerateRetirementCheck holds for it
//       (its units are still on the tree AND the geometry JSON's row PASSes).
//       Read-out only: R6 never changes the exit code.
// Exit 0 when R1–R5 hold, 1 when a rule broke, 2 when the input cannot be
// adjudicated (ORDER, SAME RUN, NOT A --movers 0 RECORD, GEOMETRY PAIR; a wrong-shape
// input throws, and the CLI's catch-all makes that exit 2 as well).
//
// Why it exists: waves 53, 54 and 55 each copied the adjudicator into their
// gate folder and edited the plan path and the --base default by hand (the
// wave-55 copy differs from wave 54's in those two defaults plus the R5
// complement walk). This module holds the rules once; the plan, the base run
// and the file paths are parameters (adjudicate.mjs is the CLI).
//
// Provenance: a mechanical port of tools/titan/results/wave55-gate/adjudicate.mjs
// (git blob 54e02a380a34e3c59017b77e8867e2e493595b30). Every output string is
// that file's byte for byte and every rule body keeps its logic — the wave-55 and wave-54 final
// records are reproduced IDENTICAL by adjudicate.test.mjs. The only changes:
// console.log / console.error / process.exit became a returned
// { exit, stdout, stderr }, nothing is read from disk here, the corpus-cell
// test is a suffix check (same answers, see isCorpusCell), and (round 4) a
// record of a run against itself is refused (SAME RUN) and runs are compared
// by canonical id (runId) — documented differences in the lane note.
//
// Pure: no fs, no process. The caller passes parsed JSON objects. The only
// import is the shared platform table and probe-revert reader from
// gate-common.mjs (CONTRACT §2: shared helpers are imported, not copied).
import { PLATFORMS, revertedDecisions } from './gate-common.mjs';

// R5's tolerance. The same in every wave since 53 (wave53-gate/adjudicate.mjs
// onwards), so it is a constant, not a per-wave parameter.
export const MNM_TOLERANCE = 0.002;

// The plan writes a cell as "css-lists/counter-reset-reversed-nested.html web";
// the scorer as test "css/css-lists/….html" + platform. key() maps the scorer's
// form onto the plan's.
export const cellKey = (c) => `${c.test.replace(/^css\//, '')} ${c.platform}`;

// A plan cell is a corpus cell when it ends in " <platform>" (other
// predictions — a geometry row, a doc claim — are read elsewhere). Checked by
// suffix, not by a pattern on external text. String() mirrors the frozen
// copy's / (web|ios|android)$/.test(p.cell), which coerces its argument: a row
// with no `cell` reads as "undefined", i.e. not a corpus cell, and is printed
// as such instead of crashing (skeptic S3).
const isCorpusCell = (name) => { const s = String(name); return PLATFORMS.some((p) => s.endsWith(` ${p}`)); };

// No per-shape input checks live here (verify round N1/N2). Valid JSON of the
// wrong shape makes a rule below throw, and the CLI's one catch-all
// (gate-common.mjs runMain) turns any throw into exit 2 with one stderr line —
// never exit 1, which reads as "a rule broke". Because adjudicate() builds its
// read-out in a list and returns it whole, a throw also leaves stdout empty.
// So on every input the frozen copy adjudicated, this module gives its bytes
// and exit; only where the frozen copy crashed (exit 1) does it differ.

// A run's canonical id, as the records name it (round 4, S4): score-gate.mjs
// writes the basename of the run dir it read, the geometry gate the basename of
// the resolved run dir — but an older geometry record, or a --base typed by
// the caller, may hold a path ("tools/titan/runs/x", "/abs/runs/x/"). The id is
// the last path segment after "." / ".." / repeated "/" are folded, so a run
// named by path and the same run named by id compare equal, while a different
// name still differs. Split, not a regex, so no pattern runs on external text.
// A non-string, or a path with no last segment ("", "/", ".."), is returned
// unchanged and so matches no id. Pure (no fs): a link alias under another name
// is not seen here; the CLI checks that one (sameRunDir in adjudicate.mjs).
export function runId(v) {
  if (typeof v !== 'string') return v;
  const segs = [];
  for (const s of v.split('/')) {
    if (s === '' || s === '.') continue;
    if (s === '..' && segs.length && segs[segs.length - 1] !== '..') segs.pop();
    else segs.push(s);
  }
  const last = segs[segs.length - 1];
  return last && last !== '..' ? last : v;
}

// The refusal for a record of a run scored against itself (round 4, S2): every
// Δ is zero by construction, so R1–R5 "hold" having compared nothing. The
// geometry gate and readout refuse the same mistake. Exported for the CLI's
// link-alias check, which prints the same line.
export const sameRunMessage = (score) =>
  `SAME RUN: this record is score-gate.mjs ${score.prev} → ${score.cur}, a run scored against itself; every Δ is zero by ` +
  'construction, so it judged nothing. Adjudicate the closing run against the base. Refusing.';

// The input guards (wave-54 fix r3, plan-skeptic R3-S1/S2). Returns the
// refusal text, or null when the record can be adjudicated. Runs are compared
// by canonical id (runId) and printed as recorded / typed.
export function guardMessage({ score, exp, geometry, geometryPath, base }) {
  // ORDER: Δ = cur − prev must mean <closing run> − <base>.
  if (runId(score.prev) !== runId(base)) {
    return `ORDER: this record is score-gate.mjs ${score.prev} → ${score.cur}; adjudication needs ${base} FIRST ` +
      `(${exp.scoreOfRecord || `score-gate.mjs ${base} <run> --movers 0 --json …`}). Refusing.`;
  }
  // SAME RUN: after ORDER, so every record the frozen copy refused with ORDER
  // still gets that line; only a self record that passes ORDER lands here.
  if (runId(score.prev) === runId(score.cur)) return sameRunMessage(score);
  // --movers 0: every cell scored on both sides must be in gained / lost / movers,
  // every one-sided cell in newlyMeasured / unmeasuredNow. A thresholded record
  // drops same-verdict cells below its threshold, so R4 would read a met P→P row
  // as a miss and R5 would not see a must-not-move move.
  const measuredOn = (t) => PLATFORMS.reduce((n, p) => n + t[p].measured, 0);
  const listedPrev = score.gained.length + score.lost.length + score.movers.length + score.unmeasuredNow.length;
  const listedCur = score.gained.length + score.lost.length + score.movers.length + score.newlyMeasured.length;
  if (listedPrev !== measuredOn(score.totals.prev) || listedCur !== measuredOn(score.totals.cur)) {
    return `NOT A --movers 0 RECORD: ${listedPrev} cells listed against ${measuredOn(score.totals.prev)} scored on ${score.prev} ` +
      `(${listedCur} against ${measuredOn(score.totals.cur)} on ${score.cur}); a same-verdict cell below the record's mover threshold is ` +
      `absent from every list, so R4 would read a met P→P row as a miss and R5 would not see a must-not-move move. ` +
      `Adjudicate the --movers 0 record (${exp.scoreOfRecord ? 'expectations.json scoreOfRecord' : 'score-gate.mjs … --movers 0'}); ` +
      `the --movers 0.005 JSON is the PR read-out and the corpus snapshot's source only (scoreReadout / corpusSnapshotSource). Refusing.`;
  }
  // The geometry JSON R6 reads must be for the same run pair. Its path is
  // printed as the caller typed it. A run named by path in the geometry record
  // and by id in the score record is the same run (runId); a different name is not.
  if (geometry && (runId(geometry.run) !== runId(score.cur) || runId(geometry.base) !== runId(score.prev))) {
    return `GEOMETRY PAIR: ${geometryPath} is geometry-gate.py ${geometry.run} --base ${geometry.base}; the score record is ` +
      `${score.prev} → ${score.cur}. Refusing.`;
  }
  return null;
}

// The adjudication. `stdout` is the list of lines the per-wave copy printed
// one console.log at a time (a line may hold an embedded "\n", as there);
// the CLI writes them joined by "\n" plus a final "\n".
export function adjudicate({ score, exp, geometry = null, geometryPath = null, base }) {
  const refusal = guardMessage({ score, exp, geometry, geometryPath, base });
  if (refusal) return { exit: 2, stdout: [], stderr: refusal };

  const out = [];
  const log = (s) => out.push(s);
  const fmt = (c) => `    ${cellKey(c)}  ${c.prev ?? '—'} → ${c.cur ?? '—'}`;
  // Every listed cell by plan key. Under a --movers 0 record (the guard above)
  // an absent key is a cell scored on neither side.
  const byKey = new Map();
  for (const list of ['gained', 'lost', 'movers', 'newlyMeasured', 'unmeasuredNow']) for (const c of score[list]) byKey.set(cellKey(c), { ...c, list });

  let bad = 0;
  const rule = (id, ok, text) => { log(`${ok ? 'ok  ' : 'FAIL'} ${id}  ${text}`); if (!ok) bad++; };
  const totals = (t) => PLATFORMS.map((p) => `${p} ${t[p].passing}/${t[p].measured}`).join('  ');
  log(`record  ${score.prev} → ${score.cur}\n  prev  ${totals(score.totals.prev)}\n  cur   ${totals(score.totals.cur)}`);
  log(`  gained ${score.gained.length}  lost ${score.lost.length}  newly-measured ${score.newlyMeasured.length}  unmeasured-now ${score.unmeasuredNow.length}  movers ${score.movers.length}\n`);

  // R1 — a lost cell stops the ship until its cause is found.
  const lostAllowed = new Set(exp.expected.lost);
  const realLost = score.lost.filter((c) => !lostAllowed.has(cellKey(c)));
  rule('R1', realLost.length === 0, `lost ${score.lost.length}; pre-registered ${exp.expected.lost.length}; outside the list ${realLost.length}`);
  realLost.forEach((c) => log(fmt(c)));

  // R2 — the denominator.
  const outAllowed = new Set(exp.expected.unmeasuredNow), inAllowed = new Set(exp.expected.newlyMeasured);
  const surpriseOut = score.unmeasuredNow.filter((c) => !outAllowed.has(cellKey(c))), surpriseIn = score.newlyMeasured.filter((c) => !inAllowed.has(cellKey(c)));
  rule('R2', surpriseOut.length === 0 && surpriseIn.length === 0, `unmeasured-now ${score.unmeasuredNow.length} (unexpected ${surpriseOut.length}), newly measured ${score.newlyMeasured.length} (unexpected ${surpriseIn.length})`);
  [...surpriseOut, ...surpriseIn].forEach((c) => log(fmt(c)));

  // R3 — a gate with a hole in it is not a gate.
  rule('R3', score.missingSections.length === 0 && score.columnShorts.length === 0, `missing sections ${score.missingSections.length}, short columns ${score.columnShorts.length}`);

  // Units the probe reverted (probeDecisions): their predictions are withdrawn
  // from R4 and their cells are must-not-move for R5 — the closing gate must
  // show them back at the base.
  const decisions = revertedDecisions(exp);
  const withdrawn = new Set(decisions.flatMap((d) => d.withdrawnPredictions || []));
  const withdrawnAt = new Map(decisions.flatMap((d) => (d.withdrawnPredictions || []).map((c) => [c, `${d.run} (unit ${d.unit})`])));
  const heldCells = decisions.flatMap((d) => (d.mustNotMoveAfter || []).map((c) => [`probe-revert:${d.unit}`, c]));

  // R4 — gating predictions with a floor. A gating cell absent from every
  // list did not move at all, so the prediction did not happen.
  let gatingFail = 0, gatingTotal = 0;
  log('\npredictions (gating ones enforced):');
  for (const [laneId, lane] of Object.entries(exp.lanes)) {
    for (const p of lane.predictions || []) {
      if (!isCorpusCell(p.cell)) { log(`  ${laneId}  ${p.cell}: ${p.from} → ${p.to} (not a corpus cell — read elsewhere)`); continue; }
      if (withdrawn.has(p.cell)) { log(`  ~ ${laneId}  ${p.cell}: WITHDRAWN at ${withdrawnAt.get(p.cell)} (its units were reverted — probeDecisions); held to must-not-move instead`); continue; }
      const cell = byKey.get(p.cell);
      const wantPass = /^P/.test(p.to);
      const measured = cell ? `${cell.curPass ? 'P' : 'f'} ${cell.cur}` : 'not in any list (scored on neither side)';
      let ok = true;
      if (p.gating && p.floor != null) {
        gatingTotal++;
        if (!cell) ok = false;
        else ok = (cell.curPass === wantPass) && (typeof cell.cur === 'number' && cell.cur >= p.floor);
        if (!ok) gatingFail++;
      }
      log(`  ${ok ? ' ' : '!'} ${laneId}  ${p.cell}: predicted ${p.from} → ${p.to} (${p.confidence}${p.gating ? ', gating' : ''}${p.floor != null ? `, floor ${p.floor}` : ''}${p.demotedFrom ? `, demoted at ${p.demotedFrom.run}: unit ${p.demotedFrom.unit} reverted` : ''}) — measured ${measured}`);
    }
  }
  rule('R4', gatingFail === 0, `gating predictions ${gatingTotal}, missed ${gatingFail}`);

  // R5 — must-not-move cells: not in lost / gained / one-sided, movers within
  // the tolerance. The total counts a cell once per list that names it (the
  // per-wave behaviour; see the lane note's FOLLOW-UPS).
  let mnmBroken = 0, mnmTotal = 0;
  const mnmPairs = [...Object.entries(exp.lanes).flatMap(([laneId, lane]) => (lane.mustNotMove || []).map((c) => [laneId, c])),
    ...((exp.mustNotMoveComplement && exp.mustNotMoveComplement.cells) || []).map((c) => ['complement', c]), ...heldCells];
  for (const [laneId, cellName] of mnmPairs) {
    mnmTotal++;
    const cell = byKey.get(cellName);
    if (!cell) continue;   // scored on neither side (the --movers 0 record lists every two-sided cell)
    const moved = cell.list === 'lost' || cell.list === 'gained' || cell.list === 'unmeasuredNow' || cell.list === 'newlyMeasured' || Math.abs((cell.cur ?? 0) - (cell.prev ?? 0)) > MNM_TOLERANCE;
    if (moved) { mnmBroken++; log(`    must-not-move MOVED (${laneId}): ${cellName}  ${cell.prev} → ${cell.cur} [${cell.list}]`); }
  }
  rule('R5', mnmBroken === 0, `must-not-move cells ${mnmTotal}, moved ${mnmBroken}`);

  // R6 — degenerate-by-construction flips are named, not celebrated.
  const degenerate = new Set((exp.degenerateByConstruction || []).map((t) => t.replace(/^css\//, '')));
  const degenerateGains = score.gained.filter((c) => degenerate.has(c.test.replace(/^css\//, '').replace(/ .*$/, '')) || [...degenerate].some((t) => c.test.endsWith(t)));
  const RC = exp.degenerateRetirementCheck;
  // The honesty list wins: a listed cell is never retired, whatever its row prints.
  const stayDegenerate = new Set((exp.stayDegenerateEvenIfPass || []).map((x) => x.split(' (')[0]));
  // Why a degenerate gain is NOT retired (null = retired): units first (a
  // reverted unit cannot be repaired by a picture), then the geometry row of
  // THIS run pair. Without --geometry nothing is retired.
  const notRetired = (c) => {
    if (!RC) return 'expectations.json has no degenerateRetirementCheck';
    const test = c.test.replace(/^css\//, '');
    if (stayDegenerate.has(`${test} ${c.platform}`)) return 'stays degenerate (stayDegenerateEvenIfPass): never written as a fix this wave';
    const gone = (RC.units[c.platform] || []).filter((u) => decisions.some((d) => d.lane === RC.lane && d.unit === u));
    if (gone.length) return `unit ${gone.join(', ')} reverted (probeDecisions)`;
    if (!geometry) return 'degenerateRetirement not read: no --geometry JSON (geometry-gate.py <run> --base <base> --json …)';
    const geoKey = `${RC.keys[test]} ${c.platform}`;
    const row = geometry.rows.find((r) => r.script === RC.script && r.key === geoKey);
    if (!row) return `no ${RC.script} "${geoKey}" row in ${geometryPath}`;
    if (row.verdict !== 'PASS' || !row.line.endsWith(RC.lineEndsWith)) return `${RC.script} "${geoKey}" ${row.verdict}: …${row.line.slice(-120)}`;
    return null;
  };
  const judged = degenerateGains.map((c) => ({ c, why: notRetired(c) }));
  const stillDegenerate = judged.filter((j) => j.why), retired = judged.filter((j) => !j.why);
  if (stillDegenerate.length) {
    log(`\nDEGENERATE-BY-CONSTRUCTION gains (not fixes): ${stillDegenerate.length} — degenerateRetirement does not hold for them`);
    stillDegenerate.forEach(({ c, why }) => log(`${fmt(c)}  — ${why}`));
  }
  if (retired.length) {
    log(`\nRETIRED from degenerateByConstruction (degenerateRetirement holds — gains): ${retired.length}`);
    retired.forEach(({ c }) => log(`${fmt(c)}  — units ${RC.units[c.platform].join(', ')} on the tree; ${RC.script} "${RC.keys[c.test.replace(/^css\//, '')]} ${c.platform}" PASS (${RC.lineEndsWith})`));
  }

  log(`\ngained ${score.gained.length}: ${PLATFORMS.map((p) => `${p} ${score.gained.filter((c) => c.platform === p).length}`).join('  ')}` +
    (stillDegenerate.length ? `  (of which DEGENERATE-BY-CONSTRUCTION, not fixes: ${stillDegenerate.length})` : ''));
  log(bad ? `\nADJUDICATION: ${bad} rule(s) broken — do not ship` : '\nADJUDICATION: R1–R5 hold');
  return { exit: bad ? 1 : 0, stdout: out, stderr: null };
}

// The run --base names: the plan's `base` when it has one, else the flag.
// With neither the tool refuses — there is no literal default (a default is
// what forced a fork per wave). Plan and flag disagreeing is also a refusal,
// so a typed --base is never silently overridden. Returns { base } or
// { error }; the CLI turns an error into a usage refusal (exit 2).
export function chooseBase(exp, flagValue) {
  const planBase = exp && typeof exp.base === 'string' && exp.base ? exp.base : undefined;
  // Compared by canonical id: --base tools/titan/runs/x agrees with a plan base x.
  if (planBase && flagValue && runId(planBase) !== runId(flagValue)) return { error: `--base ${flagValue} contradicts the plan's base ${planBase}` };
  const base = planBase || flagValue;
  if (!base) return { error: 'no base run: the plan has no `base` key, so --base <run> is required' };
  return { base };
}
