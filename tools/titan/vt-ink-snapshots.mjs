// tools/titan/vt-ink-snapshots.mjs — measure a view-transition snapshot WHERE IT
// IS PAINTED, as exact flat rectangles (wave 56 L3 U2).
//
// THE MEASURED DEFECT. The bake's first pass moves one group to the canvas
// origin and measures only the window of the group's and leaf's own boxes. A
// snapshot whose ink leaves that window (an overflowing child, a border the test
// puts on `::view-transition-old()`), or a group wider than the viewport, bails.
// Four corpus tests then lose their whole pseudo tree, the author's pink
// `::view-transition` ground included, because their border is not one colour and
// so gets no frame stamp either: class-specificity (0.8773), clip-path-larger-
// than-border-box-on-child-of-named-element (0.9067), capture-with-visibility-
// mixed-descendants (0.9215), column-span-during-transition-doesnt-skip (0.9453).
//
// THE SECOND PASS. Leave the group at its own used position and read the whole
// viewport. Nothing needs a window then: every pixel the viewer sees is in the
// picture, on all four sides, and ink beyond the viewport is invisible in the
// real page too (the emitted tree is clipped to the snapshot containing block).
// Wave 39 went from cropped boxes to bailing because a crop DELETES ink; this
// pass has no crop to delete any.
//
// WHAT IT STILL REFUSES. The picture must be rebuilt EXACTLY by at most
// VT_INK_MAX_RECTS flat rectangles. Text, blur, gradients, rounded corners and
// antialiased edges need more, so the raster refusal of the bake stands.
//
// Pure except `shoot`, which the caller supplies. The tolerances arrive as
// arguments from view-transition-bake.mjs, so this file imports nothing from it.

import { PNG } from 'pngjs';

/** Most rectangles one snapshot may need. The corpus shapes need 1 to 5 (a
 *  bordered box is 5); one line of text needs hundreds. */
export const VT_INK_MAX_RECTS = 12;

/** Where the group's own box sits in the viewport, when that is a pure shift:
 *  `{ x, y }`, else null. A scaled, turned or 3-D group is refused because the
 *  emitted group carries the matrix again and the measured pixels already have it
 *  applied; only a shift can be undone exactly by subtraction. */
export function placedOrigin(group, parseUsedMatrix) {
  if (/^matrix3d/.test(String(group.transform ?? ''))) return null;   // 3-D: never a plain shift
  const m = parseUsedMatrix(group.transform);
  if (!m || m.a !== 1 || m.b !== 0 || m.c !== 0 || m.d !== 1) return null;
  const x = (Number.parseFloat(group.left) || 0) + m.e;               // used left + shift
  const y = (Number.parseFloat(group.top) || 0) + m.f;                // used top + shift
  return { x, y };
}

/**
 * Rebuild the snapshot in the two composites (over black, over white) as flat,
 * non-overlapping rectangles in viewport coordinates.
 *
 * Returns `{ rects, colours, coversAll }` — `rects` in reading order, each
 * `{ rect, rgba }` — or `{ error }`. Every painted pixel must match its
 * rectangle's colour within the bake's own tolerances; there is no "99.5 % is
 * enough" here, because the point of the pass is that no ink is lost.
 */
export function flatRects(blackPng, whitePng, { paintEpsilon, colourTolerance }) {
  const b = PNG.sync.read(blackPng), w = PNG.sync.read(whitePng);
  if (b.width !== w.width || b.height !== w.height) {
    return { error: `ink size drift ${b.width}x${b.height} vs ${w.width}x${w.height}` };
  }
  const colours = [];                                   // the flat colours met so far
  // The class of one pixel: -1 unpainted, else an index into `colours`. Same
  // alpha solve as the bake's solveSnapshot (green channel, two backdrops).
  const classOf = (o) => {
    const a = 1 - (w.data[o + 1] - b.data[o + 1]) / 255;
    if (!(a > paintEpsilon)) return -1;
    const c = [0, 1, 2].map((ch) => Math.max(0, Math.min(255, Math.round(b.data[o + ch] / a))));
    const hit = colours.findIndex((k) => Math.abs(k.a - a) <= colourTolerance / 255
      && c.every((v, ch) => Math.abs(v - k.c[ch]) <= colourTolerance));
    return hit >= 0 ? hit : colours.push({ c, a }) - 1;
  };
  const done = [];                                      // finished rectangles
  let open = [];                                        // rectangles still growing down
  let painted = 0;
  for (let y = 0; y < b.height; y++) {
    // This row as runs of one class. A gap (class -1) is simply not a run.
    const runs = [];
    for (let x = 0; x < b.width; x++) {
      const k = classOf((y * b.width + x) * 4);
      if (k < 0) continue;
      painted++;
      const last = runs[runs.length - 1];
      if (last && last.k === k && last.x1 === x) last.x1 = x + 1;
      else runs.push({ k, x0: x, x1: x + 1 });
    }
    // A run continues the rectangle above it only with identical ends + colour.
    const next = runs.map((r) => {
      const up = open.find((o) => o.k === r.k && o.x0 === r.x0 && o.x1 === r.x1);
      return up ?? { ...r, y0: y };
    });
    done.push(...open.filter((o) => !next.includes(o)).map((o) => ({ ...o, y1: y })));
    open = next;
    // Stop as soon as it is not a handful of rectangles: this is the raster
    // refusal, and it also keeps a photo from growing `colours` without end.
    if (done.length + open.length > VT_INK_MAX_RECTS || colours.length > VT_INK_MAX_RECTS) {
      return { error: `more than ${VT_INK_MAX_RECTS} flat rectangles` };
    }
  }
  done.push(...open.map((o) => ({ ...o, y1: b.height })));
  done.sort((p, q) => p.y0 - q.y0 || p.x0 - q.x0);      // one fixed order for the fixture bytes
  return {
    rects: done.map((d) => ({
      rect: { x: d.x0, y: d.y0, w: d.x1 - d.x0, h: d.y1 - d.y0 },
      rgba: { r: colours[d.k].c[0], g: colours[d.k].c[1], b: colours[d.k].c[2],
              a: Math.round(colours[d.k].a * 100) / 100 },   // 2 dp, like solveSnapshot
    })),
    colours: colours.length,
    coversAll: painted === b.width * b.height,
  };
}

/** One leaf's rectangles as the solve shape planViewTransitionBake reads.
 *  `flat` is the key snapshotBoxes ships; coordinates become the group's own. */
export function inkSolve(measured, origin) {
  if (!measured.rects.length) return { rect: null, rgba: null, uniform: true, distinct: 0, coverage: 0 };
  const flat = measured.rects.map(({ rect, rgba }) => (
    { rect: { ...rect, x: rect.x - origin.x, y: rect.y - origin.y }, rgba }));
  const x = Math.min(...flat.map((f) => f.rect.x)), y = Math.min(...flat.map((f) => f.rect.y));
  const x1 = Math.max(...flat.map((f) => f.rect.x + f.rect.w));
  const y1 = Math.max(...flat.map((f) => f.rect.y + f.rect.h));
  return { rect: { x, y, w: x1 - x, h: y1 - y }, rgba: flat[0].rgba,
           uniform: true, distinct: measured.colours, coverage: 100, flat };
}

/**
 * Measure again every leaf the first pass could not use.
 *
 * `wanted` is the drive's leaf list, `solved` its first-pass answers, `shoot`
 * (name, leaf) the two placed composites. Returns `{ solved }` — a new map with
 * the failed groups replaced — or `{ bail }`; a bail leaves the caller exactly
 * where it was, and `dirty: true` beside it says the picture was at fault, not
 * the page, so the caller may drive again. A group is measured as a whole, so an
 * invariant cross-fade compares two answers from the same instrument.
 */
export async function solveInk({ walk, wanted, solved, crossFade, viewport, shoot, parseUsedMatrix, tolerances }) {
  const usable = (s) => s && !s.error && (s.uniform || s.two);
  const failed = new Set(wanted.filter((i) => !usable(solved[`${i.name}|${i.which}`])).map((i) => i.name));
  const out = { ...solved };
  // A group whose element is gone has no known stacking position. The plan only
  // tests its BOX for overlap, and here ink may leave the box, so refuse.
  const groupOf = (name) => walk.groups.find((g) => g.name === name);
  const names = [...new Set(wanted.map((i) => i.name))];
  if (names.length > 1 && names.some((n) => groupOf(n).documentIndex < 0)) {
    return { bail: 'a group without a document position beside others' };
  }
  for (const name of failed) {
    const group = groupOf(name);
    const leaves = wanted.filter((i) => i.name === name);
    // Two leaves that are not one cross-fade: the group's own border or ground
    // would be in both pictures and so be painted twice.
    if (leaves.length > 1 && !crossFade.includes(name)) return { bail: `'${name}' paints both leaves` };
    const origin = placedOrigin(group, parseUsedMatrix);
    if (!origin) return { bail: `'${name}' is not a plain shift (${group.transform})` };
    for (const { which } of leaves) {
      const measured = flatRects(...await shoot(name, which), tolerances);
      if (measured.error) return { bail: `${name}/${which}: ${measured.error}` };
      // Every pixel painted means either a group that really covers the
      // viewport or a picture taken before the isolation style applied (the
      // wave-41 dirty read). Only the group's own box can tell them apart.
      const covers = origin.x <= 0 && origin.y <= 0
        && origin.x + Number.parseFloat(group.width) >= viewport.width
        && origin.y + Number.parseFloat(group.height) >= viewport.height;
      if (measured.coversAll && !covers) {
        return { bail: `${name}/${which}: picture was not isolated`, dirty: true };
      }
      out[`${name}|${which}`] = inkSolve(measured, origin);
    }
  }
  return { solved: out };
}
