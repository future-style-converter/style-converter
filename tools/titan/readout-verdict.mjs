// tools/titan/readout-verdict.mjs — the pure text and verdict half of the gate read-out (no fs, no process).
//
// What it is for: the read-outs print a few summary lines per step and end on
// ONE verdict line. The summaries emulate the frozen closing script's shell
// pipelines byte for byte (grep -E | head | cut -c, tail -1, wc -l); the
// verdict rules turn the steps' exits into HOLDS / FAILS / UNFINISHED. Split
// out of readout-lib.mjs (round 4) so neither file passes ~300 lines;
// readout-lib.mjs re-exports everything here.
//
// Provenance: the summaries and the closing verdict are
// tools/titan/results/wave55-gate/final55-analysis.sh's (see readout-lib.mjs);
// the opening worst-exit rule is open56-readout.sh's; the stage (probe)
// verdict has no surviving frozen copy (the stage runner was lost) and follows
// the closing rule over the stage's three gating readers.
import { Buffer } from 'node:buffer';

// Python truthiness, for the R6 value of a GIVEN geometry record: the frozen
// script read it with `python3 -c "… d.get('gatingFail') or …"`, so an empty
// list or 0 is false there and must be false here.
export function pyTruthy(v) {
  if (v === null || v === undefined || v === false) return false;
  if (typeof v === 'number') return v !== 0;
  if (typeof v === 'string' || Array.isArray(v)) return v.length > 0;
  if (typeof v === 'object') return Object.keys(v).length > 0;
  return true;
}

// R6 from a geometry record: 1 gating FAIL / self-check, 3 UNMEASURED, else 0.
export function geoR6(d) {
  if (pyTruthy(d.gatingFail) || pyTruthy(d.selfCheckFail)) return 1;
  return pyTruthy(d.gatingUnmeasured) ? 3 : 0;
}

// The section-status record: "<section>: <status file content>" per
// `<section>.status` file, the content with its trailing newlines dropped —
// what `for s in …/*.status; do printf '%s: %s\n' "$(basename "$s" .status)"
// "$(cat "$s")"; done` wrote. The glob sorts the FILE names, suffix included,
// so css-text-decor.status ('-' 0x2D) comes before css-text.status ('.' 0x2E).
export function sectionStatusText(files) {
  const byte = (a, b) => Buffer.compare(Buffer.from(a.file), Buffer.from(b.file));
  return [...files].sort(byte)
    .map(f => `${f.file.slice(0, -'.status'.length)}: ${f.content.replace(/\n+$/, '')}\n`).join('');
}

// `cut -c1-N` as the wave-55 host ran it (BSD cut, bytes): the first N bytes
// of a line. Cutting through a multi-byte character keeps its first bytes,
// as cut did.
export function cutBytes(line, n) {
  const b = Buffer.from(line, 'utf8');
  return b.length <= n ? line : b.subarray(0, n).toString('utf8');
}

// The lines of a text as grep sees them (a last line without "\n" counts).
export function textLines(text) {
  if (text === '') return [];
  const lines = text.split('\n');
  if (lines[lines.length - 1] === '') lines.pop();
  return lines;
}

// `grep -E <re> file | head -<n> | cut -c1-<w>`.
export function grepHeadCut(text, re, n, w) {
  return textLines(text).filter(l => re.test(l)).slice(0, n).map(l => cutBytes(l, w));
}

// `tail -1 | cut -c1-<w>`: [] for an empty text.
export function tailCut(text, w) {
  const lines = textLines(text);
  return lines.length ? [cutBytes(lines[lines.length - 1], w)] : [];
}

// `wc -l`: the number of newline characters.
export function wcL(text) {
  let n = 0;
  for (const ch of text) if (ch === '\n') n++;
  return n;
}

// The summary greps of the closing read-out (final55-analysis.sh), verbatim
// but for one added alternative: REFUSED in the adjudicate and probe-readout
// greps (the control grep had it), so a refusing reader shows its reason
// under its exit line. No wave-55 record of the two holds that word, so the
// recorded stdout is unchanged.
export const SUMMARY = {
  adjudicate: { re: /^(ok|FAIL) R|ADJUDICATION|ORDER|NOT A|GEOMETRY PAIR|REFUSED/, head: 24, cut: 180 },
  probeReadout: { re: /^summary|^PROBE|ORDER|UNKNOWN|REFUSED/, head: 4, cut: 200 },
  control: { re: /withdrawn|LEAK|^total|^wire|CONTROL|REFUSED/, head: 12, cut: 170 },
  sheetsCut: 140,
  censusCut: 200,
  // The probe read-out's own summaries (no frozen copy): ab-diff's count line,
  // and the last line of the geometry record.
  abDiff: { re: /compared|REFUSED/, head: 4, cut: 200 },
  geometryCut: 200,
};

// The census line, in the shape red-square-census.mjs prints it (its CLI is
// not called — CONTRACT §2 — so the one line is formatted from censusRun()'s
// summary here; the predicate constants come from its exported object).
export function censusLine(runDir, summary, predicate) {
  const p = summary.passing, f = summary.failing;
  return `red-square census ${runDir}: scored cells ${summary.scoredCells} | PASSING red ${p.total} ` +
    `(web ${p.web} / ios ${p.ios} / android ${p.android}) over ${p.tests} tests | FAILING red ${f.total} ` +
    `(web ${f.web} / ios ${f.ios} / android ${f.android}) over ${f.tests} tests | predicate strict-red ` +
    `r>200&g<80&b<80, cap>${predicate.capMinPct}%, ref<=${predicate.refMaxPct}%`;
}

// The census cells whose ref PNG could not be read (refRedPct null): the
// census never flags such a cell, so a count over them is no count.
export function censusBlindCells(cells) {
  return cells.filter(c => c.refRedPct === null).length;
}

// The exits that are a step's own verdict (the ONE rule both read-outs count
// steps by), copied from each reader's DOCUMENTED exit codes (its header
// comment; readout.test.mjs pins every (step, exit) pair and the header
// phrase it was read from). Anything else — a crash, a signal, a tool that
// could not start, a code the reader never documents — judged nothing and
// counts as 2. There is NO default: a step missing here is a programming
// error, not "0 / 1" (round 4: probe-readout's exit 3 fell to such a default).
//   score-gate          0 computed · 2 refused (any other exit: a crash, no record)
//   geometry/gate.py    0 pass · 1 gating FAIL / self-check · 3 a gating key UNMEASURED · 2 refused
//   adjudicate          0 R1–R5 hold · 1 a rule broke · 2 refused
//   probe-readout       0 no rule fired · 1 a rule fired · 3 nothing fired, a listed section or prediction row unmeasured · 2 refused
//   control-check       0 holds · 1 a leak · 2 refused
//   ab-diff             0 read-out printed · 2 refused (no exit-1 verdict)
//   review-sheets       0 written · 2 refused ("Exit 1 is never produced")
//   cells lookup        0 done · 2 refused
//   watchlist-check     0 every line matched · 1 a line unmatched · 2 refused
// The probe read-out's steps are the same readers under the plan's key names:
// abDiff = ab-diff, score = score-gate, floors = probe-readout, controls =
// control-check, geometry = the geometry gate.
// (A node crash exits 1: for the readers whose 1 is a verdict that is why a
// tool node cannot load is refused before the read-out starts.)
export const VERDICT_EXITS = {
  scoreOfRecord: [0], scoreReadout: [0], scoreOpen: [0], scoreOpenMovers0: [0],
  geometry: [0, 1, 3],
  adjudicate: [0, 1],
  probeReadout: [0, 1, 3],
  control: [0, 1], controlOpen: [0, 1],
  probeToFinal: [0],
  sheets: [0],
  predictionCells: [0],
  watchlist: [0, 1],
  abDiff: [0], score: [0], floors: [0, 1, 3], controls: [0, 1],
};
export function countedExit(step, rc) {
  const verdicts = VERDICT_EXITS[step];
  if (!verdicts) throw new Error(`countedExit: no documented verdict exits for step "${step}"`);
  return typeof rc === 'number' && verdicts.includes(rc) ? rc : 2;
}

// The verdict of a gating read-out. Exit 0 only when every gating reader
// holds (closing: R6, adjudicate and the union control — the frozen rule)
// AND no other step refused; a step that REFUSED
// (counted exit 2: a gating reader, or a non-gating one listed in
// `unjudged`) means the read-out judged nothing, so it is exit 2, not a
// verdict (the exit-code rule). A non-gating reader's exit 1 stays non-gating.
export function gateVerdict(gating, unjudged = []) {
  const holds = gating.every(x => x === 0) && unjudged.length === 0;
  const refused = gating.some(x => x === 2 || typeof x !== 'number') || unjudged.length > 0;
  return { word: holds ? 'HOLDS' : refused ? 'UNFINISHED' : 'FAILS', exit: holds ? 0 : refused ? 2 : 1 };
}
// The closing read-out gates on R6, adjudicate and the union control.
export function finalVerdict(r6, adj, ctl, unjudged = []) {
  return gateVerdict([r6, adj, ctl], unjudged);
}
// The stage (probe) read-out gates on the stage's revert rules: floors
// (probe-readout, rules 1-3), controls (control-check, rule 5) and geometry
// (rule 4). Their exit 3 (a listed section or gating key unmeasured) is a
// verdict that the stage could not show the unit holds: FAILS, as R6's 3 is at
// the closing gate. ab-diff is non-gating; a refusal of it is in `unjudged`.
export function probeVerdict(floors, controls, geometry, unjudged = []) {
  return gateVerdict([floors, controls, geometry], unjudged);
}

// ---------------------------------------------------------------------------
// A plan with NO geometry key (closing step, cross/forward-use-chain-2.md N1).
// The geometry gate refuses "0 keys in scope" (exit 2: a gate asked to judge
// nothing must not pass), so a wave whose lanes declare no geometry probe
// could never close. plan-build marks such a plan with
// geometryGate.notApplicable (a sentence); the closing and stage read-outs
// then do not run the gate and record "R6 not applicable". They decide from
// the plan, checked TWICE: the flag AND their own count of the plan's keys.
// Flag and count 0: not applicable. Flag with keys, or no keys without the
// flag: an inconsistent plan, not judged (exit 2). Keys and no flag: the gate
// runs as before (a gate that RAN and exited 2 is "did not judge", never a skip).
export const GEOMETRY_NA_LINE = 'geometry gate — NOT APPLICABLE: the plan declares no geometry key; R6 is not judged';

const plainObject = (v) => (v && typeof v === 'object' && !Array.isArray(v) ? v : null);

// The plan's geometry keys as the gate would see them: every probe's expect /
// gating / report / withdrawn key (a probe with none still counts 1: it is
// something to run), every picture-correct tally key, and 1 for residual
// specs (plan-build's zero = no probe AND no residual specs). null when the
// shape cannot be counted (lanes not an object, geometryProbes not a list, a
// probe not an object): such a plan never reads as "zero keys".
export function planGeometryKeys(exp) {
  const lanes = plainObject(exp && exp.lanes);
  if (!lanes) return null;
  let n = 0;
  for (const lane of Object.values(lanes)) {
    const probes = plainObject(lane) ? lane.geometryProbes : undefined;
    if (probes === undefined || probes === null) continue;
    if (!Array.isArray(probes)) return null;
    for (const pr of probes) {
      if (!plainObject(pr)) return null;
      const keys = new Set([...Object.keys(plainObject(pr.expect) || {}), ...Object.keys(plainObject(pr.gating) || {}),
        ...(Array.isArray(pr.report) ? pr.report : []), ...Object.keys(plainObject(pr.withdrawn) || {})]);
      n += Math.max(1, keys.size);
    }
  }
  const tally = plainObject(exp.pictureCorrectTally) || {};
  for (const part of ['full', 'part', 'paintOrderOnly']) {
    for (const e of Array.isArray(tally[part]) ? tally[part] : []) n += plainObject(e) && Array.isArray(e.keys) ? e.keys.length : 1;
  }
  const gg = plainObject(exp.geometryGate);
  if (gg && typeof gg.residualSpecs === 'string' && gg.residualSpecs) n += 1;
  return n;
}

// { na, problem }: na true only for the flag AND a count of 0; problem (a
// refusal, exit 2) for the two inconsistent plans and a malformed flag.
export function geometryApplicability(exp) {
  const gg = plainObject(exp && exp.geometryGate);
  const flag = gg ? gg.notApplicable : undefined;
  const flagSet = flag !== undefined && flag !== null;
  if (flagSet && (typeof flag !== 'string' || !flag.trim())) return { na: false, problem: 'geometryGate.notApplicable must be a sentence (a non-empty string)' };
  const n = planGeometryKeys(exp);
  if (flagSet && n === null) return { na: false, problem: 'geometryGate.notApplicable is set, but the plan\'s geometry keys cannot be counted (lanes / geometryProbes of the wrong shape)' };
  if (flagSet && n > 0) return { na: false, problem: `geometryGate.notApplicable is set, but the plan declares ${n} geometry key(s)` };
  if (flagSet) return { na: true, problem: null };
  if (n === 0) return { na: false, problem: 'the plan declares no geometry key, but geometryGate.notApplicable is not set (the geometry gate would refuse "0 keys in scope")' };
  return { na: false, problem: null };
}

// The opening read-out's exit: the worst counted step exit (open56-readout.sh).
export function worstExit(rcs) {
  return rcs.reduce((w, rc) => Math.max(w, typeof rc === 'number' ? rc : 2), 0);
}

// The opening read-out's last line: the worst exit; a 2 says UNFINISHED and
// names the steps that did not judge.
export function openVerdictLine(rcs, unjudged) {
  const w = worstExit(rcs);
  return w === 2 ? `OPENING READ-OUT UNFINISHED — worst step exit 2 (did not judge: ${unjudged.join(', ')})` : `OPENING READ-OUT worst step exit ${w}`;
}
