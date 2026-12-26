// Post-load extraction, generated boxes: the USED place of a positioned
// `::before` / `::after` whose insets only a live anchor layout can resolve.
//
// The walker reads getComputedStyle(el) for elements. A generated box is no
// element, so `left: calc(anchor(--box right) + 10px)` stayed in its bag as
// written: the browser harness resolves it, a runtime without anchors cannot
// (css-anchor-position/anchor-function-chain-pseudo-elements drew an empty
// frame). CSSOM §9 gives the used px for a positioned box, pseudo or not; the
// walker (inPageWalker in post-load-extract.mjs) records it as `pseudoPlaces`.

/** The lengths a positioned box can take from an anchor (css-anchor-position-1 §3, §4). */
const ANCHOR_LENGTH = /\banchor(-size)?\(/i;
const SIZES = ['width', 'height'];
const PLACES = ['top', 'right', 'bottom', 'left', ...SIZES];
/** The two sides that stretch a box in each size (CSS 2.1 §10.3.7, §10.6.4). */
const SIDES = { width: ['left', 'right'], height: ['top', 'bottom'] };
/** Did the author place this side? */
const isPlaced = (declarations, side) => !/^(auto)?$/i.test(String(declarations[side] ?? '').trim());

/** The declarations with their used place, or null when nothing needs one. */
export function withUsedPlace(declarations, used) {
  if (!used) return null;
  // Only an anchor length needs the browser; px and percentages stay as written.
  // So does position-area, which moves the containing block itself
  // (css-anchor-position-1 §3.1): `area` says that `used` was measured from the
  // ordinary one (post-load-area-places.mjs), else it is no place.
  const area = 'position-area' in declarations;
  if (area !== !!used.area) return null;
  if (!area && !PLACES.some((p) => ANCHOR_LENGTH.test(String(declarations[p] ?? '')))) return null;
  // An unresolved value (`auto`, a percentage) is no place.
  if (![used.top, used.left, used.width, used.height].every((v) => /^-?[\d.]+px$/.test(v))) return null;
  const out = { ...declarations, top: used.top, left: used.left };
  // Its result is in the insets now, and the browser would apply it again.
  delete out['position-area'];
  // top + left fix the box; the opposite sides would only over-constrain it.
  delete out.right;
  delete out.bottom;
  // A size the author set is written as used. So is one that came from the box
  // being stretched between its two sides: one of them was just deleted, and
  // the box would shrink to its content. Any other size stays unset, because
  // the content decides it and each runtime measures that itself.
  for (const p of SIZES) {
    if (p in declarations || SIDES[p].every((side) => isPlaced(declarations, side))) out[p] = used[p];
  }
  return out;
}

/** Write the used places into one component's bags. Returns how many changed. */
export function bakePseudoPlaces(component, places) {
  let changed = 0;
  for (const [role, used] of Object.entries(places ?? {})) {
    const bag = component?._pseudo?.[role];
    const next = bag?.properties ? withUsedPlace(bag.properties, used) : null;
    if (!next) continue;
    bag.properties = next;
    changed += 1;
  }
  return changed;
}
