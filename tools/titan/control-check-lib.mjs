// tools/titan/control-check-lib.mjs — the engine of the byte-identity control (control-check.mjs is its CLI).
//
// What it is for: two gate runs ("pre" and "post") are compared capture by capture (every COMPOSED PNG on
// web / iOS / Android) and wire document by wire document (every per-test IR JSON). Nothing may change unless
// the plan (expectations.json) named it: a CARRIER (lanes' captureCarriers / wireCarriers), a MAY-MOVE capture
// (unionMayMoveCaptures, or a lane's mayMove) or a RING-FENCED capture (ringFenced.captures). Any other change,
// appearance or disappearance is a LEAK and fails the control (exit 1). This is the R4 / R4b control the
// opening gate, the probes and the closing gate run.
//
// Why a shared copy: waves 53, 54, 55 and 56 each forked this script into results/wave<NN>-gate/ and edited
// the plan path baked in it (wave 54's copy differs from wave 53's by that ONE line). Here the plan is a
// parameter (--exp / --wave / --no-plan, chosen by the CLI) and the engine never touches the file system: the
// CLI hands it an `io` object (list a dir, test a path, hash a file, read text, decode a PNG). That keeps the
// engine testable on in-memory runs and makes the CLI the only place with side effects.
//
// Provenance: a line-for-line port of the wave-56 copy (tools/titan/results/wave56-gate/control-check.mjs,
// untracked in the campaign tree on 2026-12-18, git hash-object e9b4512265486ff0e3f45e4e70ea8adcdc288dc8;
// vendored verbatim as fixtures/control-check/wave56/control-check.mjs.txt), which is the wave-55 copy
// (tools/titan/results/wave55-gate/control-check.mjs, blob dc18c393e2c251b2b3011199c6ccd889004d9caa) plus
// --no-plan. Every printed line is kept byte for byte, because the wave-55 closing record
// (wave55-gate/final/control-final-union.{txt,json}) is reproduced from it — including the label text
// "(L6 band: its score is bound by R5)", which names a wave-55 lane (a FOLLOW-UP in the lane note).
import path from 'node:path';
import { CAPTURE_DIRS, isComposedCapture, revertedDecisions } from './gate-common.mjs';

// The usage line every refusal that no record pins is printed under (runMain prefixes it).
export const USAGE = 'usage: control-check.mjs <preRun> <postRun> (--exp <expectations.json> | --wave <NN> | --no-plan) [--lane <id>] [--sections a,b] [--json out] [--runs-root <dir>]';

// The --no-plan banner, verbatim from the wave-56 copy (its calibration record quotes it as the first line).
export const NO_PLAN_BANNER = '--no-plan: no expectations read — every changed capture or wire document is listed as a leak';

// The refusal for --no-plan with --lane, verbatim: the wave-56 calibration record pins it (§3 line 2).
export const NO_PLAN_LANE_REFUSAL = 'REFUSED — --no-plan reads no plan, so --lane has nothing to select (exit 2)';

// An empty plan: every key the reads touch, each empty — nothing is a carrier, everything changed is a leak.
export const EMPTY_PLAN = { lanes: {}, unionCaptureCarriers: { web: [], ios: [], android: [] }, unionWireCarriers: [], unionMayMoveCaptures: {}, ringFenced: { captures: {} }, probeDecisions: { reverted: [] } };

// The allowed classes a plan grants, as the engine reads them. Missing keys read as empty, so a wave-53/54
// plan (no unionMayMoveCaptures, no ringFenced) and --no-plan go down one path. Returns { error } for an
// unknown lane, with the wave-53..56 message verbatim (no REFUSED prefix: that is how every copy printed it).
export function planView(exp, laneId) {
  const plan = exp || EMPTY_PLAN;
  const lanes = plan.lanes || {};
  // An OWN key only: `--lane constructor` (or toString, __proto__) must not resolve to an inherited member and
  // run as a lane with no carriers (skeptic round S6) — it is a lane the plan does not have.
  const lane = laneId && Object.prototype.hasOwnProperty.call(lanes, laneId) ? lanes[laneId] : null;
  if (laneId && !lane) return { error: `no lane ${laneId} in expectations.json (have ${Object.keys(lanes).join(', ')})` };
  // Units the probe reverted give their carriers back: a change on one of those stems is a leak again,
  // because the code that moved them is no longer in the tree.
  const withdrawn = revertedDecisions(plan).map((d) => d.carriersWithdrawn || {});
  const withdrawnCap = (pf) => new Set(withdrawn.flatMap((w) => (w.captures || {})[pf] || []));
  const withdrawnWire = new Set(withdrawn.flatMap((w) => w.wire || []));
  const rawCarriers = (lane ? lane.captureCarriers : plan.unionCaptureCarriers) || {};
  const carriers = Object.fromEntries(Object.entries(rawCarriers).map(([pf, stems]) => [pf, (stems || []).filter((s) => !withdrawnCap(pf).has(s))]));
  const wireCarriers = new Set(((lane ? lane.wireCarriers : plan.unionWireCarriers) || []).filter((s) => !withdrawnWire.has(s)));
  // The withdrawn line counts capture stems WITH duplicates across reverts (as every copy did): the
  // wave-55 record says 28, the number of entries, not of distinct stems.
  const withdrawnLine = withdrawn.length
    ? `carriers withdrawn by the probe's reverts: ${withdrawn.flatMap((w) => Object.values(w.captures || {}).flat()).length} capture stem(s), ${withdrawnWire.size} wire stem(s)`
    : null;
  const mayMoveSrc = lane ? (lane.mayMove || {}) : (plan.unionMayMoveCaptures || {});
  const ringSrc = (plan.ringFenced && plan.ringFenced.captures) || {};
  // Built here, for every platform, not on first use: a wrong-shaped key then fails inside this call, which the
  // engine wraps to name the plan, never half-way through the rows (verify round N3).
  const perPlatform = (src) => Object.fromEntries(Object.keys(CAPTURE_DIRS).map((pf) => [pf, new Set(src[pf] || [])]));
  const may = perPlatform(mayMoveSrc), ring = perPlatform(ringSrc);
  return {
    carriers, wireCarriers, withdrawnLine,
    mayMove: (pf) => may[pf],
    ringCaps: (pf) => ring[pf],
  };
}

// Compare two decoded RGBA images ({ data, info: { width, height } }, as sharp's raw() gives them): null when
// every pixel is equal, else { px, maxDelta }. A size mismatch is { px: Infinity, maxDelta: 255, note }
// (Infinity serialises as null in the JSON record, as it always did).
export function comparePixels(x, y) {
  if (x.info.width !== y.info.width || x.info.height !== y.info.height) return { px: Infinity, maxDelta: 255, note: `size ${x.info.width}x${x.info.height} vs ${y.info.width}x${y.info.height}` };
  let px = 0, maxDelta = 0;
  for (let i = 0; i < x.data.length; i += 4) {
    let d = 0;
    for (let c = 0; c < 4; c++) d = Math.max(d, Math.abs(x.data[i + c] - y.data[i + c]));
    if (d) { px++; if (d > maxDelta) maxDelta = d; }
  }
  return px ? { px, maxDelta } : null;
}

// tests.list order: `css/<sec>/<path>.html` → stem `wpt__<sec>__<path with / as __>` → its line index. The
// extractor numbers components with one counter per section in this order, so the renumbering rule needs it.
// Anchored literal patterns only (no pattern is built from input, none can backtrack).
export function testsListOrder(text) {
  return new Map(String(text || '').split('\n').filter(Boolean)
    .map((l, i) => ['wpt__' + l.replace(/^css\//, '').replace(/\.html?$/, '').split('/').join('__'), i]));
}

// The trailing `-<digits>` counter of a component id, split off by a character walk (ids are external text):
// { base, num } where num is NaN when there is no such suffix. Same answer as the copies' /-(\d+)$/.
export function splitIdCounter(id) {
  const s = String(id);
  const cut = s.lastIndexOf('-');
  const tail = cut < 0 ? '' : s.slice(cut + 1);
  if (tail.length && [...tail].every((ch) => ch >= '0' && ch <= '9')) return { base: s.slice(0, cut), num: Number(tail) };
  return { base: s, num: NaN };
}

// Components of an IR document (an array, or an id-keyed map), the counter of one, and the document with
// every id / parent counter stripped — "identical once the id counter is stripped" compares these strings.
const comps = (d) => (Array.isArray(d.components) ? d.components : Object.values(d.components ?? {}));
const idNum = (c) => splitIdCounter(c.id ?? '').num;
const norm = (d) => JSON.stringify(d, (k, v) => ((k === 'id' || k === 'parent') && typeof v === 'string' ? splitIdCounter(v).base : v));

// Run one input's step; any failure in it (unreadable, undecodable, unparseable, wrong-shaped) is rethrown with
// the input named in front, keeping the error's class. One wrapper per input instead of one check per bad shape
// (verify round N3): the CLI's catch-all prints the message, and a reader sees WHICH file or plan stopped it.
async function naming(what, step) {
  try {
    return await step();
  } catch (e) {
    const err = e instanceof Error ? e : new Error(String(e));
    err.message = `${what}: ${err.message}`;
    throw err;
  }
}

// The control itself. `cfg`: { preId, postId (as typed: the record echoes them), pre, post (resolved dirs),
// exp (parsed plan, or null with noPlan), noPlan, laneId, sections (the --sections string or undefined) }.
// `io`: { listDir(p) → names | null, exists(p), sha1(p), readText(p), decode(p) → Promise<{data, info}>,
//         samePath(a, b) → the same file or directory (optional: resolved-path equality without it) }.
// Returns { events, code }: events are, in order, { fd: 1|2, text } lines and one { json: out } marking
// where the CLI writes --json (after the totals, before the missing-carrier refusal — as every copy did).
export async function controlCheck(cfg, io) {
  const events = [];
  // Each event also goes to cfg.onEvent as it happens (the CLI prints there), so a crash part-way leaves the
  // rows already read on stdout, as the frozen copies' console.log did (skeptic round S7).
  const push = (e) => { events.push(e); if (cfg.onEvent) cfg.onEvent(e); };
  const log = (text) => push({ fd: 1, text });
  const err = (text) => push({ fd: 2, text });
  const refuse = (text) => { err(text); return { events, code: 2 }; };
  const { preId, postId, pre, post, noPlan, laneId } = cfg;
  // The same directory on both sides compares every capture with itself and holds, whatever the plan says
  // (cross review verdict-integrity S2): refused before anything is printed, like the geometry gate's `--base …
  // is the run itself` and readout's `same run dir`. io.samePath compares device + inode (a symlink alias, a
  // trailing slash, another letter case on a case-insensitive volume); an io without it compares resolved paths.
  const same = io.samePath || ((a, b) => path.resolve(a) === path.resolve(b));
  if (same(pre, post)) return refuse(`REFUSED — ${preId} and ${postId} are the same run dir: a control of a run against itself compares every capture with itself and holds; compare two different runs (exit 2)`);
  if (noPlan) log(NO_PLAN_BANNER);
  if (noPlan && laneId) return refuse(NO_PLAN_LANE_REFUSAL);
  const view = await naming(`plan ${cfg.planFile || ''}`.trim(), () => planView(noPlan ? null : cfg.exp, laneId));
  if (view.error) return refuse(view.error);
  const { carriers, wireCarriers, mayMove, ringCaps } = view;
  if (view.withdrawnLine) log(view.withdrawnLine);
  // Scope (wave-55 skeptic round 1, S1): the union of both runs' sections (or the listed ones); a section in
  // one run only, or a listed one absent from either, refuses — a missing section must never read "unchanged".
  const only = cfg.sections ? new Set(cfg.sections.split(',')) : null;
  const secsOf = (r) => new Set(io.listDir(path.join(r, 'sections')) || []);
  const preSecs = secsOf(pre), postSecs = secsOf(post);
  const scope = only ? [...only] : [...new Set([...preSecs, ...postSecs])].sort();
  // Two runs with no section at all compare nothing: a refusal, not a hold (skeptic round S4; the frozen copies
  // printed CONTROL HOLDS here — no record has this case).
  if (!scope.length) return refuse(`REFUSED — no section to compare: ${preId} and ${postId} have no sections/<sec> directory (exit 2)`);
  const scopeBad = scope.filter((sec) => !preSecs.has(sec) || !postSecs.has(sec));
  if (scopeBad.length) {
    return refuse(`REFUSED — section(s) ${scopeBad.join(', ')} absent from ${scopeBad.map((sec) => [!preSecs.has(sec) ? preId : null, !postSecs.has(sec) ? postId : null].filter(Boolean).join(' and ')).join(' / ')}: a section that cannot be compared is not "unchanged" (pass --sections for a partial run; exit 2)`);
  }
  // The same class one level down: two runs whose sections/<sec>/<dir> is one directory (a section linked from
  // the other run) would hold there with nothing compared. Every compared directory pair is checked before any row.
  const shared = scope.flatMap((sec) => [...Object.values(CAPTURE_DIRS), 'per-test-ir'].map((dir) => `${sec}/${dir}`)
    .filter((sd) => { const a = path.join(pre, 'sections', sd), b = path.join(post, 'sections', sd); return io.exists(a) && io.exists(b) && same(a, b); }));
  if (shared.length) return refuse(`REFUSED — ${shared.join(', ')} of ${preId} and ${postId} are the same directory: a control of captures against themselves compares nothing and holds; compare two different runs (exit 2)`);
  const out = { pre: preId, post: postId, lane: laneId ?? 'union', sections: {}, totals: {}, leaks: [], wireLeaks: [], wireRenumbered: [], missingCarriers: [] };
  out.mayMove = []; out.ringFenced = [];
  for (const p of Object.keys(CAPTURE_DIRS)) out.totals[p] = { compared: 0, identical: 0, reencoded: 0, changed: 0, carriers: 0, mayMove: 0, ringFenced: 0 };
  const wire = { compared: 0, changed: 0, renumbered: 0 };
  const comparedPerSec = {};
  for (const sec of scope) {
    const row = {};
    comparedPerSec[sec] = 0;
    for (const [platform, dir] of Object.entries(CAPTURE_DIRS)) {
      const a = path.join(pre, 'sections', sec, dir), b = path.join(post, 'sections', sec, dir);
      if (!io.exists(a) && !io.exists(b)) continue;
      const r = await compareCaptures({ sec, platform, a, b, allowed: new Set(carriers[platform] || []), ring: ringCaps(platform), may: mayMove(platform), out }, io);
      row[platform] = r;
      comparedPerSec[sec] += r.compared;
      const t = out.totals[platform];
      t.compared += r.compared; t.identical += r.identical; t.reencoded += r.reencoded; t.changed += r.changed.length; t.carriers += r.carriers.length;
      t.mayMove += r.mayMove || 0; t.ringFenced += r.ringFenced || 0;
      log(`${sec.padEnd(20)} ${platform.padEnd(8)} compared ${String(r.compared).padStart(2)}  identical ${String(r.identical).padStart(2)}  re-encoded ${String(r.reencoded).padStart(2)}  changed ${String(r.changed.length).padStart(2)} (carriers ${r.carriers.length})`);
      const allowed = new Set(carriers[platform] || []);
      for (const c of r.changed) {
        // MISSING is a carrier on ONE side only (no `px`); a carrier whose size changed (px Infinity, with a note)
        // is a counted carrier change and prints nothing, like any carrier (skeptic round S8; the frozen copies
        // printed it as MISSING while the control held — no record has this case).
        if (allowed.has(c.stem) && !('px' in c)) { log(`      MISSING  ${c.stem}  ${c.note} (a carrier: it may change, never vanish)`); continue; }
        if (allowed.has(c.stem)) continue;
        const what = c.note ?? `${c.px} px, max channel delta ${c.maxDelta}`;
        if (c.note) log(`      LEAK  ${c.stem}  ${what}`);                                   // a capture on one side only
        else if (ringCaps(platform).has(c.stem)) log(`      RING-FENCED  ${c.stem}  ${what}  — report plainly in the PR`);
        else if (mayMove(platform).has(c.stem)) log(`      may-move  ${c.stem}  ${what}  (L6 band: its score is bound by R5)`);
        else log(`      LEAK  ${c.stem}  ${what}`);
      }
    }
    await compareWire({ sec, pre, post, wireCarriers, out, wire, log }, io);
    out.sections[sec] = row;
  }
  // A section that compared NO capture read nothing — a refusal, not a hold (refused before --json is written).
  const empty = scope.filter((sec) => comparedPerSec[sec] === 0 && !(out.leaks.some((l) => l.sec === sec)));
  if (empty.length) return refuse(`REFUSED — section(s) ${empty.join(', ')} compared 0 captures: nothing was read there (exit 2)`);
  for (const [p, t] of Object.entries(out.totals)) log(`total ${p}: ${t.compared} compared · ${t.identical} identical · ${t.reencoded} re-encoded · ${t.changed} changed (${t.carriers} carriers, ${t.mayMove} may-move, ${t.ringFenced} ring-fenced)`);
  log(`wire: ${wire.compared} documents compared · ${wire.changed} content-changed · ${wire.renumbered} renumbered (ids only, explained by earlier carriers) · ${out.wireLeaks.length} outside the plan's wire carriers`);
  for (const r of out.wireRenumbered) log(`      renumbered ${r.sec}/${r.stem}  shift ${r.shift >= 0 ? '+' : ''}${r.shift}  by ${r.explainedBy.join(', ') || '(none!)'}`);
  out.wire = { ...wire };
  push({ json: out });
  // Wave-55 round 2 (S3): a carrier may change, never vanish; one present on one side only refuses the read.
  if (out.missingCarriers.length) {
    return refuse(`REFUSED — ${out.missingCarriers.length} carrier capture(s) present on one side only (${out.missingCarriers.map((m) => `${m.platform} ${m.stem} ${m.note}`).join('; ')}): a carrier that was not captured was not compared (exit 2)`);
  }
  const bad = out.leaks.length + out.wireLeaks.length;
  log(bad ? `\nCONTROL FAILED: ${out.leaks.length} capture(s) and ${out.wireLeaks.length} wire document(s) changed outside the carriers` : '\nCONTROL HOLDS: every changed capture and wire document is a carrier the plan named');
  return { events, out, code: bad ? 1 : 0 };
}

// One section × platform: the union of both sides' composed PNGs. Equal sha1 → identical; else decode, equal
// pixels → re-encoded (the host's encoder), else changed and classified carrier → ring-fenced → may-move → leak
// (ring-fenced first: a stem in both sets is reported as ring-fenced). Keys `ringFenced` / `mayMove` are added
// to the row lazily, in first-seen order, because the JSON record's key order depends on it.
async function compareCaptures({ sec, platform, a, b, allowed, ring, may, out }, io) {
  const r = { compared: 0, identical: 0, reencoded: 0, changed: [], carriers: [] };
  const pngs = (d) => (io.listDir(d) || []).filter(isComposedCapture);
  for (const f of [...new Set([...pngs(a), ...pngs(b)])].sort()) {
    // Either side can be the bad file (sha1 reads both, Promise.all decodes both): the label names the pair.
    await naming(`capture ${path.join(a, f)} vs ${path.join(b, f)}`, () => compareCapture({ f, sec, platform, a, b, allowed, ring, may, out, r }, io));
  }
  return r;
}

// One capture of compareCaptures (a function so that `naming` can wrap it whole).
async function compareCapture({ f, sec, platform, a, b, allowed, ring, may, out, r }, io) {
  const stem = f.slice(0, -'.png'.length);
  const fa = path.join(a, f), fb = path.join(b, f);
  // A capture on one side only is a change whichever side lacks it; a CARRIER that vanished is MISSING.
  for (const [file, note] of [[fa, 'absent before'], [fb, 'absent after']]) {
    if (io.exists(file)) continue;
    r.changed.push({ stem, note });
    (allowed.has(stem) ? out.missingCarriers : out.leaks).push({ sec, platform, stem, note });
    break;
  }
  if (!io.exists(fa) || !io.exists(fb)) return;
  r.compared++;
  if (io.sha1(fa) === io.sha1(fb)) { r.identical++; return; }
  const [x, y] = await Promise.all([io.decode(fa), io.decode(fb)]);
  const d = comparePixels(x, y);
  if (!d) { r.reencoded++; return; }
  r.changed.push({ stem, ...d });
  if (allowed.has(stem)) r.carriers.push(stem);
  else if (ring.has(stem)) { r.ringFenced = (r.ringFenced || 0) + 1; out.ringFenced.push({ sec, platform, stem, ...d }); }
  else if (may.has(stem)) { r.mayMove = (r.mayMove || 0) + 1; out.mayMove.push({ sec, platform, stem, ...d }); }
  else out.leaks.push({ sec, platform, stem, ...d });
}

// The wire: every per-test IR document byte for byte, except the plan's wire carriers — with one measured class
// set apart. The extractor numbers components with ONE counter per section (`<name>-NNN`, tests.list order), so
// a carrier that gains components renumbers every later document's ids without touching its content (wave 53
// hh-probe: +6 on the 15 docs after counter-suffix). Such a document is "renumbered": byte-different, identical
// once the counter is stripped, AND its shift equals the running component-count delta of the content-changed
// documents before it. Anything else byte-different is a content change: a wire carrier or a WIRE LEAK.
async function compareWire({ sec, pre, post, wireCarriers, out, wire, log }, io) {
  const wa = path.join(pre, 'sections', sec, 'per-test-ir'), wb = path.join(post, 'sections', sec, 'per-test-ir');
  if (!io.exists(wa) && !io.exists(wb)) return;
  // A document present before and absent after is a WIRE LEAK; one absent before is read below as a content change.
  for (const f of (io.listDir(wa) || []).filter((x) => x.endsWith('.json'))) {
    if (io.exists(path.join(wb, f))) continue;
    const stem = f.slice(0, -'.json'.length); wire.compared++; wire.changed++;
    if (!wireCarriers.has(stem)) { out.wireLeaks.push({ sec, stem, note: 'absent after' }); log(`      WIRE LEAK  ${sec}/${stem}  absent after`); }
  }
  const files = (io.listDir(wb) || []).filter((x) => x.endsWith('.json'));
  const listFile = path.join(post, 'sections', sec, 'tests.list');
  const order = io.exists(listFile) ? testsListOrder(io.readText(listFile)) : new Map();
  const rank = (f) => order.get(f.slice(0, -'.json'.length)) ?? 1e9;   // files tests.list does not name sort last
  // Ties (files tests.list does not name) break by UTF-16 code units, not localeCompare: the verdict must not
  // depend on the process locale (skeptic round S3; under en_US 'ä' sorts before 'z', under sv_SE after). Every
  // document of the recorded runs is named in tests.list, so no record changes.
  files.sort((x, y) => rank(x) - rank(y) || (x < y ? -1 : x > y ? 1 : 0));
  let runShift = 0; const explainedBy = [];
  for (const f of files) {
    const fa = path.join(wa, f), fb = path.join(wb, f), stem = f.slice(0, -'.json'.length);
    wire.compared++;
    // A document that does not parse or has the wrong shape (null, a null component) names the pair it was read
    // from (verify round N3); either side can be the bad one.
    await naming(`IR document ${fa} vs ${fb}`, () => {
      if (io.exists(fa) && io.sha1(fa) === io.sha1(fb)) return;
      const a = io.exists(fa) ? JSON.parse(io.readText(fa)) : null, b = JSON.parse(io.readText(fb));
      const ca = a ? comps(a) : [], cb = comps(b);
      const shifts = new Set(cb.map((c, i) => (ca[i] ? idNum(c) - idNum(ca[i]) : NaN)));
      const shift = shifts.size === 1 ? [...shifts][0] : NaN;
      if (a && norm(a) === norm(b) && Number.isFinite(shift) && shift === runShift && shift !== 0) {
        wire.renumbered++; out.wireRenumbered.push({ sec, stem, shift, explainedBy: [...explainedBy] });
        return;                                        // ids only, accounted for by the content changes before it
      }
      wire.changed++;
      runShift += cb.length - ca.length;               // this document's component-count delta shifts the later ids
      // A leak that shifts the counter is named in the later rows too, tagged (LEAK): the renumbering it causes
      // is "explained" only arithmetically; the leak itself fails the control.
      const delta = `${cb.length - ca.length >= 0 ? '+' : ''}${cb.length - ca.length}`;
      if (!wireCarriers.has(stem)) { out.wireLeaks.push({ sec, stem }); log(`      WIRE LEAK  ${sec}/${stem}`); explainedBy.push(`${stem} ${delta} (LEAK)`); }
      else explainedBy.push(`${stem} ${delta}`);
    });
  }
}
