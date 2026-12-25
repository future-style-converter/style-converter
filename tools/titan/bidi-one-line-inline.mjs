// tools/titan/bidi-one-line-inline.mjs — wave 56 lane L5 unit U4: "several
// client rects" does not mean "split across lines".
//
// THE DEFECT, measured (selectors/dir-style-01a, android 0.8173): a row is
// `<span>Every <span>word <span>in …</span></span></span>` — eight nested
// spans on ONE line. An inline element with no border, padding or background
// owns no box of its own in Chromium (a "culled" inline box), and its
// getClientRects() lists its descendants' fragments instead: 8 rects. The bake
// read "more than one rect" as "split across line boxes" and gave up on the
// whole test, which kept its unresolved bidi and lost the words nested deeper
// than the static walker goes.
//
// THE RULE: rects that share one line and abut are the pieces of one box, and
// getBoundingClientRect() — their union, the rect the walker already records —
// is exactly that box. Everything else is still a fragmented inline and still
// bails:
//   - a different top or height: another line (two lines of a tight
//     line-height overlap, so an overlap test would not do), or a member of
//     another font size / vertical-align whose union is not a line;
//   - a gap between the pieces: a line split across columns, or a bidi split
//     whose union would cover text that is not the element's.
//
// Pure and dependency-free. `eps` is the caller's RUN_ADJACENCY_EPS, so "same
// line" means the same thing here as in groupCharRuns.

/**
 * Do `rects` (`[{ x, y, w, h }]`, the walker's `lineRects`) tile one line?
 * No rects recorded → false: an unknown shape is never assumed whole.
 */
export function isOneLineInline(rects, eps) {
  if (!Array.isArray(rects) || rects.length === 0) return false;
  // Line identity: top edge and height, the pair groupCharRuns uses.
  const [first] = rects;
  if (rects.some((r) => Math.abs(r.y - first.y) > eps || Math.abs(r.h - first.h) > eps)) return false;
  // Coverage: walking left to right, each piece starts inside (or at) what is
  // already covered. Nested pieces overlap, which is fine — only a gap is not.
  const byX = [...rects].sort((a, b) => a.x - b.x);
  let right = byX[0].x + byX[0].w;
  for (const r of byX) {
    if (r.x - right > eps) return false;
    right = Math.max(right, r.x + r.w);
  }
  return true;
}
