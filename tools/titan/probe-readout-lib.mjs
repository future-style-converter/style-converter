// tools/titan/probe-readout-lib.mjs — the pure engine of probe-readout.mjs: a plan's revert rules 1, 2, 3 and the score
// side of rule 5, read off ONE score-gate.mjs --movers 0 record (base run → probe run).
//
// Why it exists: each wave copied its probe reader into tools/titan/results/wave<NN>-plan/ and edited three things by
// hand — the plan path (beside the script), the base run id ('wave<NN>-open') and the lane / unit that owns the may-move
// class. Those are now inputs (see readProbe's options); the rules themselves did not change.
//
// Provenance: a split of tools/titan/results/wave55-plan/probe-readout.mjs (git blob
// d341ae46c85594e6faa4ed02bc3abfe782f131c7, the a589df68 = 0b29be14 copy, LOOKED included). Every printed line keeps that
// copy's bytes so the wave-55 records reproduce byte for byte; the CLI (probe-readout.mjs) does argv, files and exit.
// Changes against the source, none of which a record pins:
//   - the may-move owner (wave 55: lane L6-android-paint-order, unit U2) comes from the plan's optional `mayMoveOwner`
//     {lane, unit} or from the caller; the short lane label in the printed text ("L6") is derived from that lane id;
//   - the base run comes from the caller (CLI: --base, else exp.base) — no literal default;
//   - a malformed record (checkRecord, incl. a cell without a string sec), a plan without the run's sections list, an
//     owner lane absent from the plan, a plan shape that would be misread silently (checkPlan), an owner unit the owner
//     lane lacks, and an empty <run>.sections list with no --sections (a vacuous "hold") are named usage refusals
//     (exit 2). Any OTHER wrong shape still throws a TypeError here; the CLI's runMain makes that exit 2 too (one
//     "could not finish" line), never exit 1, which reads "a rule fired";
//   - a run scored against itself (prev = cur, case ignored) is refused, SELF exit 2 (the source held, exit 0);
//   - the LEAK tail "(scored on one side only)" only when a side has no score (the source: on two-sided movers too).
//
// No fs, no process: readProbe returns { out, err, exitCode, ... } and the caller prints. A usage problem throws
// gate-common's UsageError; a wrong-shaped input may throw anything else. A caller other than probe-readout.mjs must
// run readProbe under gate-common's runMain (or the same catch-all) so that every throw is exit 2.
import { UsageError, PLATFORMS, revertedDecisions } from './gate-common.mjs';

// Rule 2's bar below 0 and the may-move band. The printed text spells 0.002 itself (byte identity with the records).
export const BAND = 0.002;

// '<lane>:<unit>' → { lane, unit }. The LAST ':' splits (a unit id never contains one); both halves must be non-empty.
export function parseOwner(spec) {
  const i = typeof spec === 'string' ? spec.lastIndexOf(':') : -1;
  if (i <= 0 || i === spec.length - 1) throw new UsageError(`--may-move-owner wants <lane>:<unit>, got ${JSON.stringify(spec)}`);
  return { lane: spec.slice(0, i), unit: spec.slice(i + 1) };
}

// The plan's shape. Two kinds of malformed plan exist, and they are handled in two places:
//   - a shape that CRASHES the read (a string mustNotMove, a null in probeDecisions.reverted, a numeric
//     ringFenced.cells, …) needs no check here: the CLI's runMain (gate-common.mjs) turns any thrown error into one
//     "REFUSED — could not finish" line and exit 2, never exit 1 ("a rule fired"). A library caller wraps readProbe
//     the same way;
//   - a shape that would be read WITHOUT crashing and give a wrong verdict (a string revertUnits / captures list reads
//     as "no carriers", a string predictions list or a row without a string cell is skipped, a look with a non-string
//     cell never matches) is refused here, by name. Only those checks live in checkPlan.
// Only the TYPE of a key is checked when the key is present; no key wave 54 or 55 lacks becomes required.
const isObj = (v) => v !== null && typeof v === 'object' && !Array.isArray(v);
export function checkPlan(exp) {
  const bad = [];
  if (!isObj(exp)) throw new UsageError('the plan is not a JSON object');
  if (!isObj(exp.lanes)) throw new UsageError('the plan has no "lanes" object');   // `lanes: []` would read as "no lanes"
  for (const [l, lane] of Object.entries(exp.lanes)) {
    if (!isObj(lane)) { bad.push(`lanes.${l}`); continue; }
    if (lane.revertUnits != null && !isObj(lane.revertUnits)) bad.push(`lanes.${l}.revertUnits`);
    for (const [u, x] of Object.entries(isObj(lane.revertUnits) ? lane.revertUnits : {})) {
      if (!isObj(x)) { bad.push(`lanes.${l}.revertUnits.${u}`); continue; }
      if (x.captures != null && (!isObj(x.captures) || !Object.values(x.captures).every(Array.isArray))) bad.push(`lanes.${l}.revertUnits.${u}.captures`);
    }
    if (lane.predictions != null && (!Array.isArray(lane.predictions) || !lane.predictions.every((p) => typeof p?.cell === 'string'))) bad.push(`lanes.${l}.predictions`);
  }
  if (exp.unionMayMoveCaptures != null && (!isObj(exp.unionMayMoveCaptures) || !Object.values(exp.unionMayMoveCaptures).every((s) => s == null || Array.isArray(s)))) bad.push('unionMayMoveCaptures');
  const looks = exp.probeDecisions && exp.probeDecisions.looks;
  // A recorded look is printed with its run, picture and the head of its why — each must be a string.
  if (looks != null && (!Array.isArray(looks) || !looks.every((k) => ['cell', 'run', 'picture', 'why'].every((f) => typeof k?.[f] === 'string')))) bad.push('probeDecisions.looks (each needs string cell, run, picture, why)');
  if (bad.length) throw new UsageError(`malformed plan: ${bad.join(', ')}`);
}

// The may-move owner, by the contract's order: the plan's optional `mayMoveOwner` key, then the caller's flag. Needed
// only when the plan HAS a may-move class (any unionMayMoveCaptures stem); then neither → refuse, never guess a lane.
export function resolveOwner(exp, flagOwner) {
  checkPlan(exp);                       // the CLI resolves the owner first: validate here too, not only in readProbe
  const key = exp.mayMoveOwner;
  const fromPlan = key && typeof key === 'object' && key.lane && key.unit ? { lane: String(key.lane), unit: String(key.unit) } : null;
  if (key != null && !fromPlan) throw new UsageError('the plan\'s mayMoveOwner must be {"lane": …, "unit": …}');
  if (fromPlan && flagOwner && (fromPlan.lane !== flagOwner.lane || fromPlan.unit !== flagOwner.unit)) {
    throw new UsageError(`--may-move-owner ${flagOwner.lane}:${flagOwner.unit} disagrees with the plan's mayMoveOwner ${fromPlan.lane}:${fromPlan.unit}`);
  }
  const owner = fromPlan || flagOwner || null;
  const hasMayMove = Object.values(exp.unionMayMoveCaptures || {}).some((stems) => (stems || []).length > 0);
  if (hasMayMove && !owner) {
    throw new UsageError('the plan has a may-move class (unionMayMoveCaptures) but no owner: add mayMoveOwner {lane, unit} to the plan or pass --may-move-owner <lane>:<unit>');
  }
  // An owner lane the plan lacks would crash the units summary (EXP.lanes[lane].revertUnits) — refuse it up front.
  if (owner && !(exp.lanes && Object.prototype.hasOwnProperty.call(exp.lanes, owner.lane))) {
    throw new UsageError(`may-move owner lane ${owner.lane} is not a lane of the plan (${Object.keys(exp.lanes || {}).join(', ')})`);
  }
  // Likewise the unit: a unit the lane lacks would be printed in a revert instruction with an invented revertOrder.
  const units = owner ? Object.keys(exp.lanes[owner.lane].revertUnits || {}) : [];
  if (owner && !units.includes(owner.unit)) {
    throw new UsageError(`may-move owner unit ${owner.unit} is not a revert unit of lane ${owner.lane} (${units.join(', ') || 'it has none'})`);
  }
  return owner;
}

// The five cell lists score-gate.mjs --json writes, in the order the source indexed them (a later list wins a key).
const LISTS = ['gained', 'lost', 'movers', 'newlyMeasured', 'unmeasuredNow'];

// The record must be a score-gate --json record. A wrong file (the most likely operator slip) would otherwise crash
// (runMain: exit 2, but an anonymous TypeError) or, for a cell without a string `sec`, be read WITHOUT crashing: such
// a cell matches no read section, so a lost carrier in it would vanish and the read could print "hold". score-gate
// writes `test` and `sec` on every cell (all 31 tracked wave-5x score records do); the frozen copies skipped such a cell.
function checkRecord(score) {
  const s = score && typeof score === 'object' ? score : {};
  const bad = LISTS.filter((l) => !Array.isArray(s[l]));
  for (const k of ['prev', 'cur']) if (typeof s[k] !== 'string' || !s[k]) bad.push(k);   // ORDER / SELF compare them
  if (!PLATFORMS.every((p) => typeof s.totals?.prev?.[p]?.measured === 'number')) bad.push('totals.prev.<platform>.measured');
  if (!s.sections || typeof s.sections !== 'object') bad.push('sections');
  if (!Array.isArray(s.missingSections)) bad.push('missingSections');
  if (!LISTS.every((l) => !Array.isArray(s[l]) || s[l].every((c) => typeof c?.test === 'string' && typeof c?.sec === 'string'))) bad.push('a cell without string test and sec');
  if (bad.length) throw new UsageError(`not a score-gate.mjs --json record (missing or malformed: ${bad.join(', ')})`);
}

// Validate the plan-independent options: an empty --sections entry would widen the read (source: round 2, S5).
export function checkSectionsOpt(sections) {
  if (sections != null && sections.split(',').some((x) => !x.trim())) {
    throw new UsageError(`an empty --sections entry (${JSON.stringify(sections)}): it would silently read every section`);
  }
}

// readProbe(score, exp, { base, stage1, sections, lanes, owner }) → { out: [lines], err: [lines], exitCode, fired,
// named, missing, unmeasured }. `sections` / `lanes` are the raw comma strings (or null); `owner` is { lane, unit }
// already resolved (resolveOwner). Exit: 0 holds; 1 a rule fired; 2 refused (err says why); 3 incomplete read.
export function readProbe(score, exp, opts = {}) {
  const { base, stage1 = false, sections: sectionsOpt = null, lanes: lanesOpt = null, owner = null } = opts;
  if (!base) throw new UsageError('no base run: pass --base <run-id> (the plan has no "base" key)');
  checkSectionsOpt(sectionsOpt);
  checkPlan(exp);
  const runKey = stage1 ? 'stage1Probe' : 'probeRun';
  if (!exp[runKey] || !Array.isArray(exp[runKey].sections)) throw new UsageError(`the plan has no ${runKey}.sections list`);
  // An empty list (and no --sections) reads nothing and would print "hold" — a vacuous pass, like an unknown --lanes.
  if (!sectionsOpt && !exp[runKey].sections.length) throw new UsageError(`the plan's ${runKey}.sections is empty and no --sections was given: nothing would be read`);
  checkRecord(score);
  const out = [], err = [];
  const log = (s) => out.push(s);
  const refuse = (msg) => ({ out, err: [msg], exitCode: 2 });

  // A --lanes entry that is a prefix of NO lane would read every row as "recorded" and exit 0 — a vacuous pass.
  const badLanes = (lanesOpt === null ? [] : lanesOpt.split(',')).filter((x) => !x || !Object.keys(exp.lanes).some((l) => l.startsWith(x)));
  if (badLanes.length) {
    return refuse(`UNKNOWN --lanes ${badLanes.map((x) => JSON.stringify(x)).join(', ')}: a prefix of no lane in ${Object.keys(exp.lanes).join(', ')} — nothing would decide. Refusing.`);
  }
  // The self guard (cross S2): score-gate X X has no loss, fall or leak by construction — a "hold" that judged nothing.
  // Ids differing only by case are ONE folder on a case-insensitive volume (geometry / readout refuse it by samefile).
  if (score.prev.toLowerCase() === score.cur.toLowerCase()) {
    return refuse(`SELF: this record is score-gate.mjs ${score.prev} → ${score.cur}, a run scored against itself: every ` +
      `rule would hold having compared nothing. Score the probe run against ${base}. Refusing.`);
  }
  // The order guard: Δ = cur − prev must mean probe − base.
  if (score.prev !== base) {
    return refuse(`ORDER: this record is score-gate.mjs ${score.prev} → ${score.cur}; the probe read needs ${base} FIRST ` +
      `(score-gate.mjs ${base} <probe> --movers 0 --json …), so that Δ = probe − ${base}. Refusing.`);
  }
  // The --movers 0 guard: every cell scored on both sides must be listed, or an absent cell reads "unchanged".
  const sum = (t) => PLATFORMS.reduce((n, p) => n + t[p].measured, 0);
  const listed = score.gained.length + score.lost.length + score.movers.length + score.unmeasuredNow.length;
  if (listed !== sum(score.totals.prev)) {
    return refuse(`NOT A --movers 0 RECORD: ${listed} cells listed (gained + lost + movers + unmeasured-now) vs ${sum(score.totals.prev)} ` +
      `scored on ${score.prev}; a cell absent from every list would read as "unchanged". Re-run score-gate.mjs with --movers 0.`);
  }

  const key = (c) => `${c.test.replace(/^css\//, '')} ${c.platform}`;
  const byKey = new Map();
  for (const list of LISTS) for (const c of score[list]) byKey.set(key(c), { ...c, list });
  const sectionOf = (cell) => cell.split('/')[0];
  const runSections = exp[runKey].sections;
  const listedSections = sectionsOpt ? sectionsOpt.split(',') : runSections;
  const strays = listedSections.filter((s) => !runSections.includes(s));
  if (strays.length) log(`  NOTE --sections names ${strays.join(',')} outside this run's listed sections (${runKey}); read anyway`);
  const missing = listedSections.filter((s) => score.missingSections.includes(s) || !(s in score.sections));
  const read = new Set(listedSections.filter((s) => !missing.includes(s)));
  const laneOn = (laneId) => !lanesOpt || lanesOpt.split(',').some((x) => laneId.startsWith(x));
  const show = (c) => (c ? `${c.prevPass == null ? '—' : c.prevPass ? 'P' : 'f'} ${c.prev ?? '—'} → ${c.curPass == null ? '—' : c.curPass ? 'P' : 'f'} ${c.cur ?? '—'}` : 'not scored on either side');
  const delta = (c) => (typeof c.cur === 'number' && typeof c.prev === 'number' ? +(c.cur - c.prev).toFixed(4) : null);
  const stemOf = (cell) => 'wpt__' + cell.replace(/ (web|ios|android)$/, '').replace(/\.html$/, '').split('/').join('__');
  // The may-move label: the owner lane's short id ("L6" of "L6-android-paint-order") — the source's fixed text.
  const ownerTag = owner ? owner.lane.split('-')[0] : null;
  const mm = ownerTag ? `${ownerTag} may-move` : 'may-move';
  const bandOf = ownerTag ? `${ownerTag}'s 0.002 band` : 'the 0.002 band';

  log(`probe-readout  ${score.prev} → ${score.cur}   (Δ = ${score.cur} − ${score.prev}; a gain prints +, a fall −)`);
  log(`  sections read (${read.size}${stage1 ? ', stage 1' : ''}${sectionsOpt ? ', --sections' : ''}): ${[...read].join(',')}`);
  if (missing.length) log(`  MISSING listed sections (${missing.length}): ${missing.join(',')} — re-run them; nothing in them is decided`);
  log(`  lanes that decide: ${lanesOpt || 'all'}`);

  // Carrier cells → [lane, unit]. A unit reverted at a probe (probeDecisions) carries nothing any more.
  const decisions = revertedDecisions(exp);
  const revertedUnits = new Set(decisions.map((d) => `${d.lane} ${d.unit}`));
  const carriedBy = new Map();
  for (const [laneId, lane] of Object.entries(exp.lanes)) {
    for (const [unit, u] of Object.entries(lane.revertUnits || {})) {
      if (revertedUnits.has(`${laneId} ${unit}`)) continue;
      for (const [plat, stems] of Object.entries(u.captures || {})) {
        for (const st of stems) {
          const cell = `${st.split('__').slice(1).join('/')}.html ${plat}`;
          if (!carriedBy.has(cell)) carriedBy.set(cell, []);
          carriedBy.get(cell).push([laneId, unit]);
        }
      }
    }
  }
  const mayMove = new Map(Object.entries(exp.unionMayMoveCaptures || {}).map(([p, stems]) => [p, new Set(stems)]));
  // A may-move stem whose look is RECORDED (probeDecisions.looks) is printed LOOKED, not counted as a leak.
  const looked = new Map(((exp.probeDecisions && exp.probeDecisions.looks) || []).map((k) => [k.cell, k]));
  const ring = exp.ringFenced && typeof exp.ringFenced === 'object' ? new Set(exp.ringFenced.cells || []) : new Set();
  const withdrawn = new Set(decisions.flatMap((d) => d.withdrawnPredictions || []));
  const named = new Map();     // `${lane} ${unit}` -> [reasons]
  const name = (laneId, units, why) => { for (const u of units) { const k = `${laneId} ${u}`; if (!named.has(k)) named.set(k, []); named.get(k).push(why); } };
  const fired = { 1: 0, 2: 0, 3: 0, leak: 0 }; let unmeasured = 0, undirectedFalls = 0, recorded = 0;

  // Rule 1: a carrier lost at the probe (a lost NON-carrier is a leak signal, below).
  log('\nrule 1 — lost carriers (P on the base, f on the probe):');
  let lostCarriers = 0;
  for (const c of score.lost) {
    const cell = key(c);
    const by = carriedBy.get(cell) || [];
    if (!read.has(c.sec) || !by.length) continue;
    lostCarriers++;
    const deciding = by.filter(([l]) => laneOn(l));
    if (!deciding.length) { recorded++; log(`  recorded  ${cell}  ${show(c)}  [carrier of ${by.map((x) => x.join(' ')).join(', ')}: not a deciding lane]`); continue; }
    fired[1]++; for (const [l, u] of deciding) name(l, [u], `rule 1 ${cell}`);
    log(`  FIRES     ${cell}  ${show(c)}  [carrier of ${deciding.map((x) => x.join(' ')).join(', ')}]`);
  }
  if (!lostCarriers) log('  none');

  // Rules 2 and 3: every prediction row of the read sections.
  log('\nrules 2 / 3 — prediction rows:');
  for (const [laneId, lane] of Object.entries(exp.lanes)) {
    for (const p of lane.predictions || []) {
      if (!/ (web|ios|android)$/.test(p.cell) || !read.has(sectionOf(p.cell))) continue;
      if (withdrawn.has(p.cell)) continue;   // held to must-not-move below
      const c = byKey.get(p.cell);
      const d = c ? delta(c) : null;
      const tag = `${p.confidence}${p.gating ? `, gating floor ${p.floor}` : ''}${p.floorNA ? ', floor n/a (stays f)' : ''}` +
        `${p.direction === 'undirected' ? ', undirected' : ''}${p.direction === 'down-preregistered' ? `, pre-registered Δ${p.predictedDelta}` : ''}`;
      const line = `${laneId}  ${p.cell}  ${show(c)}${d == null ? '' : ` Δ${d >= 0 ? '+' : ''}${d}`}  (predicted ${p.to}; ${tag})`;
      if (!laneOn(laneId)) { recorded++; log(`  recorded  ${line}`); continue; }
      let why = null;
      if (!c || c.cur == null) { unmeasured++; log(`  UNMEASURED ${line}`); if (p.gating && p.floor != null) { fired[3]++; why = 'rule 3 (no probe score)'; } }
      else if (p.gating && p.floor != null && (c.curPass !== /^P/.test(p.to) || c.cur < p.floor)) { fired[3]++; why = `rule 3 below floor ${p.floor}`; }
      // Rule 2: the band below 0 — or below the pre-registered fall (direction down-preregistered).
      const bar = p.direction === 'down-preregistered' ? +(p.predictedDelta - BAND).toFixed(4) : -BAND;
      if (c && d != null && d <= bar) {
        if (p.direction === 'undirected') { undirectedFalls++; log(`  READ      ${line}  — undirected fall: look at it against the ref and name its cause (exempt from rule 2)`); }
        else { fired[2]++; why = (why ? `${why}; ` : '') + `rule 2 Δ${d} <= ${bar}`; }
      }
      // A firing row must say which units it names (every wave-54/55 row has `units`); without them nothing is named.
      if (why && !Array.isArray(p.units)) throw new UsageError(`malformed plan: prediction ${laneId} ${p.cell} fires but has no "units" list`);
      if (why) { name(laneId, p.units, `${why} ${p.cell}`); log(`  FIRES     ${line}  — ${why}`); }
      else if (c && c.cur != null && (p.gating || (d != null && Math.abs(d) >= BAND))) log(`  ok        ${line}`);
    }
  }

  // The non-carrier cells of the read sections (the score side of rule 5), in four classes.
  log(`\nnon-carrier cells — must-not-move (any move = leak signal), ${mm} (0.002 band), ring-fenced (report only):`);
  const mnmOf = new Map([...Object.entries(exp.lanes).flatMap(([l, lane]) => (lane.mustNotMove || []).map((c) => [c, l])),
    ...((exp.mustNotMoveComplement && exp.mustNotMoveComplement.cells) || []).map((c) => [c, 'complement']),
    ...decisions.flatMap((d) => (d.mustNotMoveAfter || []).map((c) => [c, `probe-revert:${d.unit}`]))]);
  let nonCarrierRead = 0, mnmRead = 0, mayRead = 0, mayWithin = 0;
  for (const [cell, c] of byKey) {
    if (!read.has(c.sec) || carriedBy.has(cell)) continue;
    nonCarrierRead++;
    const plat = cell.split(' ').pop();
    const moved = c.list !== 'movers' || (delta(c) ?? 0) !== 0;
    if (ring.has(cell)) { if (moved) log(`  RING-FENCED ${cell}  ${show(c)} [${c.list}] — report plainly in the PR; never a target, never a revert`); continue; }
    if ((mayMove.get(plat) || new Set()).has(stemOf(cell))) {
      mayRead++;
      if (!moved) continue;
      const d = delta(c);
      if (c.list === 'movers' && d != null && Math.abs(d) <= BAND) { mayWithin++; log(`  may-move  ${cell}  ${show(c)} Δ${d} — within ${bandOf}`); continue; }
      if (looked.has(cell)) { const k = looked.get(cell); log(`  LOOKED    ${cell}  ${show(c)} [${c.list}] — beyond ${bandOf}, looked at (${k.run}): "${k.picture}" — ${k.why.split(':')[0]}; kept, never claimed`); continue; }
      // resolveOwner guarantees an owner whenever a may-move stem exists.
      fired.leak++; name(owner.lane, [owner.unit], `may-move beyond 0.002 ${cell}`);
      log(`  MAY-MOVE  ${cell}  ${show(c)} [${c.list}] — beyond ${bandOf}: LOOK — a band now under its child → keep ${owner.unit} and record it; anything else → revert ${ownerTag} ${owner.unit}`);
      continue;
    }
    if (mnmOf.has(cell)) mnmRead++;
    if (moved) {
      fired.leak++;
      // The one-side tail only when true (a null side); the source put it on movers too (no record pins that).
      const tail = mnmOf.has(cell) ? ` must-not-move of ${mnmOf.get(cell)}` : c.prev == null || c.cur == null ? ' (scored on one side only)' : '';
      log(`  LEAK      ${cell}  ${show(c)} [${c.list}]${tail} — bisect by commit (rule 5)`);
    }
  }
  log(`  ${nonCarrierRead} non-carrier cells read (${mnmRead} must-not-move lines, ${mayRead} ${mm} of which ${mayWithin} moved within the band); ${fired.leak} leak signal(s)`);

  // The units, in each lane's revertOrder.
  log(`\nsummary: rule 1 fired ${fired[1]} · rule 2 fired ${fired[2]} · rule 3 fired ${fired[3]} · leak signals ${fired.leak} · ` +
    `undirected falls read ${undirectedFalls} · unmeasured ${unmeasured} · recorded for another lane ${recorded}`);
  if (named.size) {
    log('units named (revert rule 6: each unit with its revertOrder, latest first; re-probe between steps):');
    for (const [k, whys] of named) {
      const [laneId, unit] = k.split(' ');
      const order = exp.lanes[laneId].revertUnits?.[unit]?.revertOrder || [unit];
      log(`  ${laneId} ${unit}  (revertOrder ${order.join(' → ')}): ${whys.length} reason(s) — ${whys.slice(0, 4).join('; ')}${whys.length > 4 ? '; …' : ''}`);
    }
  }
  const anyFired = fired[1] + fired[2] + fired[3] + fired.leak;
  log(anyFired ? '\nPROBE: revert rules fired — revert the named units (leaks: bisect; may-move: look first)' : missing.length || unmeasured ? '\nPROBE: no rule fired, but the read is INCOMPLETE — re-run the missing sections' : '\nPROBE: rules 1, 2, 3 and the must-not-move read hold');
  return { out, err, exitCode: anyFired ? 1 : missing.length || unmeasured ? 3 : 0, fired, named, missing, unmeasured };
}
