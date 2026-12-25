// Wave 56 (lane L16, U6) — the physical side of the UA heading margin.
//
// The browser's own style sheet says `h1 { margin-block: 0.67em }`: a LOGICAL
// margin, before and after the block axis (HTML Rendering §15.3.7). The
// extractor bakes it as pixels on margin-top / margin-bottom, which is only
// the block axis of a HORIZONTAL writing mode. In a vertical or sideways mode
// the block axis runs left-right (css-writing-modes-4 §2.1), so the same two
// margins belong on margin-left / margin-right. text-decoration-inset-012 and
// -013 (an <h1> inside `div { writing-mode: vertical-rl }`) sat 21 px too low
// and 21 px too far to the right in every capture because of it.

// Every keyword whose block axis is horizontal (css-writing-modes-4 §3.2).
const VERTICAL_MODES = new Set([
  'vertical-rl', 'vertical-lr', 'sideways-rl', 'sideways-lr',
]);

// Keywords that hand the question to the parent: writing-mode is inherited,
// so `unset` means `inherit` here (css-cascade-4 §7.3). `revert` has no UA
// rule to go back to for these elements, so it inherits too.
const DEFER_TO_PARENT = new Set(['inherit', 'unset', 'revert', 'revert-layer']);

// One declared value → lower-case keyword, or null when it does not decide.
function decidingMode(value) {
  // An absent declaration decides nothing.
  if (value === undefined || value === null) return null;
  // The bag may still carry the priority flag and the author's casing.
  const mode = String(value).replace(/!\s*important\s*$/i, '').trim().toLowerCase();
  // The parent-deferring keywords keep the walk going.
  return mode === '' || DEFER_TO_PARENT.has(mode) ? null : mode;
}

/**
 * The writing mode an element inherits or declares.
 *
 * @param ownProps     the element's own resolved declarations
 * @param ancestors    the document-order ancestor chain (root first)
 * @param resolveProps `(tag, attrs, ancestors, pos) → { props }`, the same
 *                     cascade lookup the component builder uses
 * @param rootProps    the body-root bag (body / html / :root rules)
 */
export function usedWritingMode(ownProps, ancestors, resolveProps, rootProps) {
  // The element's own declaration wins over anything inherited.
  const own = decidingMode(ownProps?.['writing-mode']);
  if (own) return own;
  // Then the nearest ancestor that declares one.
  for (let i = (ancestors?.length ?? 0) - 1; i >= 0; i--) {
    const a = ancestors[i];
    // Each ancestor's own chain is the part of the array before it.
    const { props } = resolveProps(a.tag, a.attrs, ancestors.slice(0, i), a.pos ?? null);
    const mode = decidingMode(props['writing-mode']);
    if (mode) return mode;
  }
  // Then the body-root rules, then the initial value (§3.2).
  return decidingMode(rootProps?.['writing-mode']) ?? 'horizontal-tb';
}

/**
 * Move a baked UA heading bag onto the block axis of `mode`. Returns the
 * input bag itself for horizontal modes, so ordinary documents are untouched.
 *
 * @param uaProps  the baked UA heading declarations (top / bottom margins)
 * @param mode     the heading's used writing mode
 * @param ownProps the heading's author declarations, which always win
 */
export function uaHeadingPropsForMode(uaProps, mode, ownProps) {
  // Horizontal block axis: top / bottom are already right.
  if (!VERTICAL_MODES.has(mode)) return uaProps;
  // Lift the two block margins out of the bag…
  const { 'margin-top': before, 'margin-bottom': after, ...rest } = uaProps;
  // …and put them on the horizontal sides. The UA value is the same on both,
  // so which side is "before" (-rl right, -lr left) cannot change the result.
  const sides = { 'margin-left': before, 'margin-right': after };
  // An author margin beats the UA one, each side on its own (css-cascade-5
  // §6.1). The caller's guard list cannot see these two: it names the sides of
  // a horizontal block axis. `margin-inline-*` needs no check, because in a
  // vertical mode it means top / bottom (css-logical-1 §4.2).
  for (const side of Object.keys(sides)) if (side in ownProps) delete sides[side];
  return { ...rest, ...sides };
}
