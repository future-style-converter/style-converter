// tools/titan/readout-run.mjs — the read-out runners: spawn each rendered step, keep its record, print the summaries and ONE verdict line.
//
// What it is for: readout.mjs prepares (readout-prepare.mjs: every refusal
// made before anything runs) and hands the context here. runFinal / runOpen
// are the closing and opening read-outs (unchanged by the split out of
// readout.mjs, round 4); runProbe is the stage-1 / stage-2 probe read-out
// (F5). Every step's exit is counted by ONE rule (readout-verdict countedExit:
// a reader's documented verdict exits, anything else 2), so a read-out ends
// HOLDS only when every gating reader held and no step failed to judge.
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { REPO_ROOT, unfinishedLine } from './gate-common.mjs';
import { censusRun, RED_SQUARE_PREDICATE } from './red-square-census.mjs';
import {
  sectionStatusText, grepHeadCut, tailCut, wcL, textLines, SUMMARY, censusLine, finalVerdict, probeVerdict, worstExit,
  spawnExit, censusBlindCells, countedExit, openVerdictLine, gateVerdict, GEOMETRY_NA_LINE,
} from './readout-lib.mjs';

// Run one spawned step. stdout to its record (2>&1 when merge) or, with no
// record, into a temp file the caller reads. A tool that cannot be started
// or dies by a signal counts as exit 2 (it judged nothing).
function runTool(cmd, err) {
  const exe = cmd.run === 'node' ? process.execPath : cmd.runPrefix[0];
  const pre = cmd.run === 'node' ? [] : cmd.runPrefix.slice(1);
  let file = cmd.stdout, tmp = null;
  if (!file) { tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'readout-')); file = path.join(tmp, 'out.txt'); }
  fs.mkdirSync(path.dirname(path.resolve(file)), { recursive: true });
  const fd = fs.openSync(file, 'w');
  let r;
  try {
    r = spawnSync(exe, [...pre, path.join(REPO_ROOT, cmd.tool), ...cmd.args], { stdio: ['ignore', fd, (cmd.merge || tmp) ? fd : 'inherit'] });
  } finally { fs.closeSync(fd); }
  let text = null;
  if (tmp) { text = fs.readFileSync(file, 'utf8'); fs.rmSync(tmp, { recursive: true, force: true }); }
  if (r.error) err(`readout: could not start ${cmd.tool}: ${r.error.code || r.error.message}`);
  return { rc: spawnExit(r), text };
}

// The in-process steps. sectionStatus returns its text; censusRun returns
// { text, ok } (ok false: the census refused).
function runLib(cmd, ctx, err) {
  if (cmd.lib === 'sectionStatus') {
    const dir = path.join(ctx.curDir, 'gate-driver');
    const files = fs.readdirSync(dir).filter(f => f.endsWith('.status')).map(f => ({ file: f, content: fs.readFileSync(path.join(dir, f), 'utf8') }));
    const text = sectionStatusText(files);
    fs.mkdirSync(path.dirname(path.resolve(cmd.stdout)), { recursive: true });
    fs.writeFileSync(cmd.stdout, text);
    return text;
  }
  // censusRun: the record is its one summary line. A census that cannot
  // finish leaves its one REFUSED line in the record (and on stdout) instead
  // of the summary, and the read-out ends UNFINISHED (exit 2, as the line
  // says): a step that refused cannot leave it at HOLDS. A census that cannot
  // read a scored cell's ref never flags that cell, so its count would be
  // silently low: that is a refusal too, not a count.
  let line, ok = true;
  try {
    const { cells, summary } = censusRun(ctx.curDir, { repoRoot: ctx.treeRoot });
    const blind = censusBlindCells(cells);
    if (blind) throw new Error(`${blind} of ${cells.length} scored cells have no readable ref under ${ctx.treeRoot}: the census cannot count them`);
    line = censusLine(ctx.curDir, summary, RED_SQUARE_PREDICATE);
  } catch (e) {
    line = unfinishedLine(e); ok = false;
    if (process.env.TITAN_DEBUG) err((e && e.stack) || String(e));   // what the line promises
  }
  fs.writeFileSync(cmd.stdout, `${line}\n`);
  return { text: `${line}\n`, ok };
}

const read = (f) => (fs.existsSync(f) ? fs.readFileSync(f, 'utf8') : '');
const byId = (ctx, id) => ctx.steps.find(s => s.id === id);

export function runFinal(ctx, say, err) {
  const vals = Object.fromEntries(ctx.steps.filter(s => s.cmd && s.cmd.stdout).map(s => [s.id, s.cmd.stdout]));
  const P = ctx.sec;
  const T = (id) => byId(ctx, id);
  const score = ctx.scoreGiven ? null : T('scoreOfRecord').cmd;
  const titleScore = ctx.stepsVals.score, titleGeo = ctx.stepsVals.geo;
  // A plan with no geometry key names no geometry record: the title must not suggest one was read.
  say(`${P.title || 'readout final'}: ${ctx.stepsVals.pre} → ${ctx.stepsVals.cur} · records ${titleScore} / ${ctx.geoNA ? 'no geometry record (R6 not applicable)' : titleGeo} · out ${ctx.out}`);
  fs.mkdirSync(path.resolve(ctx.out), { recursive: true });
  say('## driver');
  const sec = T('sections');
  if (sec.skip) say(sec.skip);
  else { const text = runLib(sec.cmd, ctx, err); say(`sections OK: ${textLines(text).filter(l => l.includes(': OK')).length} / ${wcL(text)}`); }
  // A record producer (score, geometry) that did not finish may have left an
  // OLDER record in place: no reader runs on a record this read-out did not
  // produce, so the read-out stops there, UNFINISHED (exit 2).
  const stop = (what) => {
    say(''); say(`FINAL READ-OUT UNFINISHED — ${what}: no reader runs on a record this read-out did not produce (outputs: ${ctx.out}/)`);
    return 2;
  };
  const preReg = ctx.exp.scoreOfRecord || (score ? `${score.argv.join(' ')} > ${score.stdout}` : '(the --score record)');
  say(''); say(`## scoreOfRecord (--movers 0, watchlist) — pre-registered: ${preReg}`);
  if (ctx.scoreGiven) say(`skipped: SCORE given (${titleScore})`);
  else { const rc = runTool(score, err).rc; say(`rc=${rc}`); if (countedExit('scoreOfRecord', rc) !== 0) return stop(`scoreOfRecord exit ${rc}`); }
  say(''); say(`## scoreReadout (--movers ${P.band}; the snapshot's source, adjudicates nothing)`);
  if (ctx.scoreGiven) say('skipped: SCORE given');
  else { const rc = runTool(T('scoreReadout').cmd, err).rc; say(`rc=${rc}`); if (countedExit('scoreReadout', rc) !== 0) return stop(`scoreReadout exit ${rc}`); }
  let r6 = null;
  if (ctx.geoNA) {
    // Not run, and said so where its exit would stand: no "R6 exit" line, no geometry record read or written.
    say(''); say(`## ${GEOMETRY_NA_LINE}`);
  } else {
    say(''); say('## geometryGate.closingCmd — R6 is its exit (0 pass · 1 gating FAIL / self-check · 2 STALE / usage / empty scope · 3 UNMEASURED gating key)');
    if (ctx.geoGiven) { say(`skipped: GEO given (${titleGeo})`); r6 = ctx.givenR6; } else r6 = runTool(T('geometry').cmd, err).rc;
    say(`R6 exit ${r6}`);
    // Exit 1 / 3 are verdicts written to the record; 2 (or no start) wrote none.
    if (!ctx.geoGiven && countedExit('geometry', r6) === 2) return stop(`the geometry gate exit ${r6}`);
  }
  // Non-gating steps do not change HOLDS / FAILS by their verdicts, but one
  // that did not judge (counted exit 2) leaves the read-out UNFINISHED.
  const unjudged = [];
  const note = (label, step, rc) => { if (countedExit(step, rc) === 2) unjudged.push(`${label} exit ${rc}`); return rc; };
  say(''); say('## adjudicate (R1-R5 + the floors + the R6 retirement read-out; exit 2 on any record that is not the base-first --movers 0 one)');
  const adj = runTool(T('adjudicate').cmd, err).rc;
  say(`adjudicate exit ${adj}`);
  for (const l of grepHeadCut(read(vals.adjudicate), SUMMARY.adjudicate.re, SUMMARY.adjudicate.head, SUMMARY.adjudicate.cut)) say(l);
  say(''); say("## probe-readout over the closing record (rules 1-3 + leak signals over probeRun's sections; 0 expected)");
  say(`rc=${note('probe-readout', 'probeReadout', runTool(T('probeReadout').cmd, err).rc)}`);
  for (const l of grepHeadCut(read(vals.probeReadout), SUMMARY.probeReadout.re, SUMMARY.probeReadout.head, SUMMARY.probeReadout.cut)) say(l);
  say(''); say('## union control (R4 / R4b with the may-move and ring-fence classes; a vanished capture or document is a leak)');
  const ctl = runTool(T('control').cmd, err).rc;
  say(`control exit ${ctl}`);
  for (const l of grepHeadCut(read(vals.control), SUMMARY.control.re, SUMMARY.control.head, SUMMARY.control.cut)) say(l);
  say(''); say(`## probe → final differential (only the carriers of units reverted after ${P.probeRun || 'the probe run'} may differ)`);
  const ab = T('probeToFinal');
  if (ab.skip) say(ab.skip); else say(`rc=${note('probe → final', 'probeToFinal', runTool(ab.cmd, err).rc)}`);
  say(''); say(`## review sheets (gained / lost / movers of the ${P.band} record) + red-square census`);
  if (fs.existsSync(ctx.stepsVals.score5)) {
    for (const s of ctx.steps.filter(x => x.step === 'sheets')) {
      const r = runTool(s.cmd, err);
      note(s.id, 'sheets', r.rc);
      for (const l of tailCut(r.text, SUMMARY.sheetsCut)) say(l);
    }
  } else say(`no ${ctx.stepsVals.score5} (a calibration run)`);
  const census = runLib(T('census').cmd, ctx, err);
  if (!census.ok) unjudged.push('census');
  for (const l of tailCut(census.text, SUMMARY.censusCut)) say(l);
  say(''); say(`## every prediction row, open → final (terms emitted from the ${ctx.termCount} prediction rows' tests by the generator)`);
  const pc = T('predictionCells');
  // Rows are counted only when the lookup finished: a refusal's lines are no rows.
  if (pc.skip) say(pc.skip);
  else {
    const rc = note('prediction cells', 'predictionCells', runTool(pc.cmd, err).rc);
    say(rc === 0 ? `rows: ${wcL(read(pc.cmd.stdout))}` : `prediction cells rc=${rc} (no rows counted: the lookup did not finish)`);
  }
  say('');
  // Not applicable: the verdict gates on adjudicate and the union control only, and the line says R6 was not judged.
  const v2 = ctx.geoNA ? gateVerdict([countedExit('adjudicate', adj), countedExit('control', ctl)], unjudged)
    : finalVerdict(r6, countedExit('adjudicate', adj), countedExit('control', ctl), unjudged);
  const why = unjudged.length ? ` · did not judge: ${unjudged.join(', ')}` : '';
  const r6Text = ctx.geoNA ? 'R6 not applicable (no geometry key in the plan)' : `R6 (geometry gate) exit ${r6}`;
  say(`FINAL READ-OUT ${v2.word} — ${r6Text} · adjudicate exit ${adj} · union control exit ${ctl}${why} (outputs: ${ctx.out}/)`);
  return v2.exit;
}

// The opening read-out: open56-readout.sh's step runner and summary lines.
export function runOpen(ctx, say, err) {
  const T = (id) => byId(ctx, id);
  // Each step counts by its counted exit (countedExit): a score step that
  // exits 1 crashed and scored nothing, so it counts as 2, like a refusal.
  const rcs = [], unjudged = [];
  const step = (label, id, rc) => {
    const c = countedExit(id, rc);
    say(`${label.padEnd(28)} exit ${rc}${c !== rc ? ' (did not finish: counted as 2)' : ''}`);
    rcs.push(c);
    if (c === 2) unjudged.push(label);
  };
  say(`${ctx.sec.title || 'readout open'}: ${ctx.stepsVals.pre} → ${ctx.stepsVals.cur} · out ${ctx.out}`);
  fs.mkdirSync(path.resolve(ctx.out), { recursive: true });
  const st = runLib(T('sections').cmd, ctx, err);
  say(`sections: ${wcL(st)} status files, ${textLines(st).filter(l => l.includes(': OK ')).length} OK`);
  step(`score (movers ${ctx.sec.band})`, 'scoreOpen', runTool(T('scoreOpen').cmd, err).rc);
  step('score (movers 0)', 'scoreOpenMovers0', runTool(T('scoreOpenMovers0').cmd, err).rc);
  step(`control (${ctx.planTyped || '--no-plan'})`, 'controlOpen', runTool(T('controlOpen').cmd, err).rc);
  step('watchlist-check', 'watchlist', runTool(T('watchlist').cmd, err).rc);
  say('--- score');
  for (const l of textLines(read(T('scoreOpen').cmd.stdout)).slice(0, 4)) say(l);
  for (const l of textLines(read(T('scoreOpenMovers0').cmd.stdout)).filter(l => l.includes('per-cell'))) say(`  at any delta: ${l}`);
  say('--- control');
  for (const l of textLines(read(T('controlOpen').cmd.stdout)).filter(l => /^total|^wire/.test(l))) say(l);
  say('--- watchlist');
  const wl = textLines(read(T('watchlist').cmd.stdout));
  if (wl.length) say(wl[0]);
  say(`  ok lines: ${wl.filter(l => l.startsWith('  ok')).length}`);
  say(openVerdictLine(rcs, unjudged));
  return worstExit(rcs);
}

// The stage-1 / stage-2 probe read-out (F5): the plan's readOut commands in
// the plan's order — abDiff (non-gating), score (the record floors reads),
// floors (rules 1-3), controls (rule 5), geometry (rule 4). Exit 0 only when
// the three gating readers hold and no step failed to judge; 1 when one of
// them gave a failing verdict; 2 when any step could not judge (a refusal,
// a crash, a tool that could not start) — never HOLDS over a refused step.
export function runProbe(ctx, say, err) {
  const T = (id) => byId(ctx, id).cmd;
  const v = ctx.vals;
  say(`${ctx.sec.title || 'readout probe'}: stage ${ctx.stage} (${ctx.stageKey}) ${v.pre} → ${v.cur} · sections ${v.sections} · out ${ctx.out}`);
  fs.mkdirSync(path.resolve(ctx.out), { recursive: true });
  const unjudged = [];
  const note = (step, rc) => { if (countedExit(step, rc) === 2) unjudged.push(`${step} exit ${rc}`); return rc; };
  const summary = (id, s) => { for (const l of grepHeadCut(read(T(id).stdout), s.re, s.head, s.cut)) say(l); };
  say(''); say(`## abDiff (per-cell flips and |Δ| >= ${v.abThreshold}; non-gating)`);
  say(`abDiff exit ${note('abDiff', runTool(T('abDiff'), err).rc)}`);
  summary('abDiff', SUMMARY.abDiff);
  say(''); say('## score (--movers 0, watchlist; the record floors reads)');
  const sc = runTool(T('score'), err).rc;
  say(`score exit ${sc}`);
  // floors would read an older score.json in the record dir: no reader runs on
  // a record this read-out did not produce.
  if (countedExit('score', sc) !== 0) {
    say(''); say(`PROBE READ-OUT UNFINISHED — score exit ${sc}: no reader runs on a record this read-out did not produce (outputs: ${ctx.out}/)`);
    return 2;
  }
  say(''); say(`## floors — revert rules 1-3 over ${v.sections} (probe-readout)`);
  const fl = runTool(T('floors'), err).rc;
  say(`floors exit ${fl}`);
  summary('floors', SUMMARY.probeReadout);
  say(''); say('## controls — rule 5 (control-check with the may-move and ring-fence classes)');
  const ct = runTool(T('controls'), err).rc;
  say(`controls exit ${ct}`);
  summary('controls', SUMMARY.control);
  let ge = null;
  if (ctx.geoNA) {
    // A plan with no geometry key: rule 4 is not read, and the record says so where its exit would stand.
    say(''); say(`## ${GEOMETRY_NA_LINE}`);
  } else {
    say(''); say('## geometry — rule 4 (the geometry gate; keys of other sections print NOT PROBED)');
    ge = runTool(T('geometry'), err).rc;
    say(`geometry exit ${ge}`);
    for (const l of tailCut(read(T('geometry').stdout), SUMMARY.geometryCut)) say(l);
  }
  say('');
  const vd = ctx.geoNA ? gateVerdict([countedExit('floors', fl), countedExit('controls', ct)], unjudged)
    : probeVerdict(countedExit('floors', fl), countedExit('controls', ct), countedExit('geometry', ge), unjudged);
  const why = unjudged.length ? ` · did not judge: ${unjudged.join(', ')}` : '';
  const geoText = ctx.geoNA ? 'geometry not applicable (no geometry key in the plan)' : `geometry exit ${ge}`;
  say(`PROBE READ-OUT ${vd.word} — stage ${ctx.stage} ${v.cur} · floors exit ${fl} · controls exit ${ct} · ${geoText}${why} (outputs: ${ctx.out}/)`);
  return vd.exit;
}
