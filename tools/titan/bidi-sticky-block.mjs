// tools/titan/bidi-sticky-block.mjs — a right-to-left block that holds a sticky box is left as it was written (wave 63).
//
// WHY. bidi-bake.mjs takes the outermost block with turned text (a "root") and turns every box inside it into
// `position: absolute` at the px Chrome measured on the page at rest. A sticky box in it lost its `sticky` that way and
// scrolled away on web, iPhone and Android alike; one that `bottom` or a side inset had already moved was frozen there.
// A sticky box is laid out like a relative one and then moves inside its containing block, against its scroller
// (css-position-3 §3.4). So it needs its real parent, its real neighbours in the flow and the real direction of that
// parent, which says which side `inset-inline-start` is and which side wins. No fixed place can stand for that.
//
// THE RULE. A root with a sticky box anywhere INSIDE it is no root: its whole block keeps its flow and its text.
// - A root that is itself the sticky box stays one. Its box keeps `position: sticky`; only its inside is fixed, and the
//   inside moves with it.
// - The other roots of the page are baked as before.
// Tried and dropped: baking the parts beside the sticky box one by one. The fixed heights and widths then stood in a
// flow that a phone lays out with letters of its own, and a paragraph beside a float lost its place.
//
// Pure; reads only `path` and `position` of the walk.

/** Is `path` strictly inside `root`? */
const inside = (root, path) => path.length > root.length && root.every((n, i) => n === path[i]);

/** `{ roots, left }`: the roots without a sticky box inside, and how many were left as written. */
export function leaveStickyBlocks(roots, elements) {
  const sticky = elements.filter((e) => e.position === 'sticky');
  // Nearly every page: the same list, so nothing after this line can differ.
  if (!sticky.length) return { roots, left: 0 };
  const kept = roots.filter((r) => !sticky.some((s) => inside(r.path, s.path)));
  return { roots: kept, left: roots.length - kept.length };
}
