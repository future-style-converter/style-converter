// pixelmatch-recalibration.mjs — compare two pixelmatch versions on the things
// this repo uses the pixel count for. Read-only over committed PNGs. Produced
// the numbers in pixelmatch-8-recalibration.md; rerun it at the NEXT
// pixelmatch major before touching a threshold.
//
//   mkdir old && (cd old && npm pack pixelmatch@7.2.0 && tar xzf *.tgz)
//   node tools/visual/pixelmatch-recalibration.mjs --old old/package/index.js \
//        [--strict 0.02,0.019] [--loose 0.25,0.23] [--json out.json]
//
// "Old" is the --old file at the pre-bump settings (0.02 + AA detector, and
// 0.25 without it); "new" is the installed pixelmatch at each listed threshold.
//
// Three measurements:
//   1. colour boundaries — the smallest shift that is counted, from EVERY grey
//      and from a 16³ colour grid. Version 8's distance is not linear in the
//      byte value, so one starting colour cannot stand for the others.
//   2. every committed baseline pair, on the gate's own canvas and with the
//      gate's own metrics: percentage, pairRegressed verdict, triage label.
//   3. the study's recomputable calibration bugs (pre-fix bytes from history).

import { readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { dirname, join, resolve } from 'node:path';
import { PNG } from 'pngjs';
import installed from 'pixelmatch';
import { ssim as computeSsim } from 'ssim.js';
import {
  computeDssim, computeHistogramKL, computePerChannelSsim, computePHash,
  computeEdgeSsim, computeLabDeltaE, computeSemanticPresence,
} from './compare-screenshots-metrics.mjs';
import { padToCanvas } from './pad-canvas.mjs';
import { classifyDivergence } from './classify-divergence.mjs';
import { pairRegressed, componentKey } from './cross-platform-gate.mjs';
import { CALIBRATION } from './threshold-derivation.mjs';

const HERE = dirname(fileURLToPath(import.meta.url));
const ROOT = join(HERE, '..', '..');
const GATE = { ssimThreshold: 0.95, pixelThreshold: 2 };        // compare-screenshots.mjs defaults
const arg = (n, d) => { const i = process.argv.indexOf(n); return i < 0 ? d : process.argv[i + 1]; };
const list = (n, d) => arg(n, d).split(',').map(Number);
const oldPath = arg('--old');
if (!oldPath) { console.error('need --old <path to the old pixelmatch index.js>'); process.exit(2); }
const old = (await import(pathToFileURL(resolve(oldPath)).href)).default;
const STRICT = list('--strict', '0.02'), LOOSE = list('--loose', '0.25');

// Every configuration measured. `use` = which caller's option set it stands for.
const CONFIGS = [
  { id: 'old strict 0.02', use: 'strict', pm: old, threshold: 0.02, includeAA: false },
  ...STRICT.map((t) => ({ id: `new strict ${t}`, use: 'strict', pm: installed, threshold: t, includeAA: false })),
  { id: 'old loose 0.25', use: 'loose', pm: old, threshold: 0.25, includeAA: true },
  ...LOOSE.map((t) => ({ id: `new loose ${t}`, use: 'loose', pm: installed, threshold: t, includeAA: true })),
];
const baselineOf = (c) => CONFIGS.find((o) => o.use === c.use);  // the old row of the same use

// ── 1. Colour boundaries ────────────────────────────────────────────────────
// Smallest d for which base → base ± d on `ch` is counted (Infinity = never,
// null = no room to move). One 255-pixel row per base; AA detection is off
// because a single-colour field has no antialiasing to detect.
function boundary({ pm, threshold }, base, ch, dir) {
  const room = Math.min(...ch.map((c) => (dir > 0 ? 255 - base[c] : base[c])));
  if (!room) return null;
  const a = new Uint8Array(room * 4).fill(255), b = new Uint8Array(room * 4).fill(255), out = new Uint8Array(room * 4);
  for (let d = 1; d <= room; d++) {
    for (let c = 0; c < 3; c++) {
      a[(d - 1) * 4 + c] = base[c];
      b[(d - 1) * 4 + c] = base[c] + (ch.includes(c) ? dir * d : 0);
    }
  }
  pm(a, b, out, room, 1, { threshold, includeAA: true, diffMask: true });
  for (let d = 1; d <= room; d++) if (out[(d - 1) * 4 + 3]) return d;
  return Infinity;
}
const greys = Array.from({ length: 256 }, (_, v) => [v, v, v]);
const grid = Array.from({ length: 4096 }, (_, i) => [(i >> 8) * 17, ((i >> 4) & 15) * 17, (i & 15) * 17]);
// The colours this repo really draws: every fill of ≥ 50 px in a baseline.
const DIR = join(HERE, 'baseline');
const files = new Set(readdirSync(DIR).filter((f) => f.endsWith('.png')));
const load = (f) => PNG.sync.read(readFileSync(join(DIR, f)));
const fills = new Set();
for (const f of files) {
  const { data } = load(f), seen = new Map();
  for (let i = 0; i < data.length; i += 4) { const k = (data[i] << 16) | (data[i + 1] << 8) | data[i + 2]; seen.set(k, (seen.get(k) ?? 0) + 1); }
  for (const [k, n] of seen) if (n >= 50) fills.add(k);
}
const drawn = [...fills].map((k) => [k >> 16, (k >> 8) & 255, k & 255]);
const CHANNELS = [['red', [0]], ['green', [1]], ['blue', [2]]];
const SHIFTS = [['grey', greys, [0, 1, 2]], ...CHANNELS.map(([n, ch]) => [n, grid, ch]), ...CHANNELS.map(([n, ch]) => [`${n} (drawn)`, drawn, ch])];
const boundaries = [];
for (const cfg of CONFIGS) {
  for (const [name, bases, ch] of SHIFTS) {
    const seen = { looser: 0, same: 0, stricter: 0 }; let min = Infinity, max = 0;
    for (const dir of [1, -1]) {
      for (const base of bases) {
        const now = boundary(cfg, base, ch, dir), was = boundary(baselineOf(cfg), base, ch, dir);
        if (now === null) continue;
        if (now < Infinity) { min = Math.min(min, now); max = Math.max(max, now); }
        if (now < Infinity || was < Infinity) seen[now > was ? 'looser' : now < was ? 'stricter' : 'same']++;
      }
    }
    boundaries.push({ config: cfg.id, shift: name, fromBlack: boundary(cfg, [0, 0, 0], ch, 1), min, max, ...seen });
  }
}
console.table(boundaries);

// ── 2 + 3. Real pairs ───────────────────────────────────────────────────────
// diffPair's metric block (compare-screenshots.mjs), with one pixel count per
// configuration instead of one. Everything except the pixel count is shared,
// so any verdict or label change below is the pixel count's doing alone.
async function score(aRaw, bRaw) {
  const W = Math.max(aRaw.width, bRaw.width), H = Math.max(aRaw.height, bRaw.height);
  const a = await padToCanvas(aRaw, W, H), b = await padToCanvas(bRaw, W, H);
  const img = (p) => ({ data: new Uint8ClampedArray(p.data), width: W, height: H });
  const ssim = +computeSsim(img(a), img(b), { ssim: 'fast' }).mssim.toFixed(4);
  const shared = {
    ssim, dssim: computeDssim(ssim), histogramKL: computeHistogramKL(a, b),
    perChannelSsim: await computePerChannelSsim(a, b), pHash: await computePHash(a, b),
    edgeSsim: await computeEdgeSsim(a, b), labDeltaE: computeLabDeltaE(a, b, 4),
    semanticPresence: computeSemanticPresence(a, b),
  };
  const by = {}, masks = {};
  for (const c of CONFIGS) {
    const mask = new PNG({ width: W, height: H });
    const n = c.pm(a.data, b.data, mask.data, W, H, { threshold: c.threshold, includeAA: c.includeAA, diffMask: true });
    const m = { ...shared, pixelMismatchedCount: n, pixelMismatchedPct: +((n / (W * H)) * 100).toFixed(3) };
    masks[c.id] = mask.data;
    // Pixels the old configuration counted and this one does not: the honest
    // "did we go blind anywhere" number, which a net percentage would hide.
    const ref = masks[baselineOf(c).id]; let lost = 0;
    for (let i = 3; i < ref.length; i += 4) if (ref[i] && !mask.data[i]) lost++;
    by[c.id] = { count: n, pct: m.pixelMismatchedPct, lost, fail: pairRegressed(m, GATE), label: classifyDivergence(m) };
  }
  return { ssim, dE95: shared.labDeltaE?.p95 ?? null, by };
}

const ledger = new Set(JSON.parse(readFileSync(join(HERE, 'cross-platform-expectations.json'), 'utf8'))
  .expectations.map((e) => `${componentKey(e.component)} ${e.pair}`));
const rows = [];
for (const name of [...new Set([...files].map((f) => f.replace(/^[^_]*__/, '')))].sort()) {
  for (const [p, q] of [['iOS', 'Android'], ['iOS', 'web'], ['Android', 'web']]) {
    if (!files.has(`${p}__${name}`) || !files.has(`${q}__${name}`)) continue;
    rows.push({ name, pair: `${p}-${q}`, ledgered: ledger.has(`${componentKey(name)} ${p}-${q}`), ...(await score(load(`${p}__${name}`), load(`${q}__${name}`))) });
  }
}
const show = (r, c) => `${r.name} ${r.pair}${r.ledgered ? ' [ledgered]' : ''} ${r.by[baselineOf(c).id].pct}% → ${r.by[c.id].pct}%`;
console.log(`\n${rows.length} committed baseline pairs`);
for (const c of CONFIGS) {
  const was = baselineOf(c).id, v = (r) => r.by[c.id], o = (r) => r.by[was];
  const pcts = rows.map((r) => v(r).pct).sort((x, y) => x - y);
  const healthy = rows.filter((r) => !r.ledgered).map((r) => v(r).pct);
  console.log(`\n${c.id}: median ${pcts[pcts.length >> 1]}% · max ${pcts.at(-1)}% · max unledgered ${Math.max(...healthy)}%`
    + ` · pairs up ${rows.filter((r) => v(r).pct > o(r).pct).length} / down ${rows.filter((r) => v(r).pct < o(r).pct).length}`
    + ` · pixels counted ${rows.reduce((s, r) => s + v(r).count, 0)}, lost ${rows.reduce((s, r) => s + v(r).lost, 0)}`
    + ` · fail ${rows.filter((r) => v(r).fail).length}, over 2% ${rows.filter((r) => v(r).pct > 2).length}`);
  for (const r of rows) {
    if (v(r).fail !== o(r).fail) console.log(`  VERDICT ${o(r).fail ? 'fail→pass' : 'pass→fail'} ${show(r, c)} ssim ${r.ssim} dE95 ${r.dE95}`);
    if (v(r).label !== o(r).label) console.log(`  LABEL ${o(r).label} → ${v(r).label} ${show(r, c)}`);
  }
}
const cal = [];
for (const e of CALIBRATION.filter((x) => !x.pinnedOnly)) {
  for (const pair of e.pairs) {
    const [a, b] = pair.split('-').map((p) => {
      const rel = `tools/visual/baseline/${p}__${e.component}.png`;
      return PNG.sync.read(e.rev ? execFileSync('git', ['show', `${e.rev}:${rel}`], { cwd: ROOT, maxBuffer: 1 << 26 }) : readFileSync(join(ROOT, rel)));
    });
    cal.push({ bug: e.bug, pair, ...(await score(a, b)) });
  }
}
console.log('\ncalibration bugs (percent counted per configuration)');
console.table(cal.map((r) => ({ bug: r.bug, pair: r.pair, ...Object.fromEntries(CONFIGS.map((c) => [c.id, r.by[c.id].pct])) })));
if (arg('--json')) writeFileSync(arg('--json'), JSON.stringify({ boundaries, rows, cal }, null, 1));
