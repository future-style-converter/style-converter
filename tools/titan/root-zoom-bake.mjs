// root-zoom-bake.mjs — `zoom` on <body> or <html>, handed to the page content.
//
// WHY: the extractor writes <body> as one component and its children as that
// component's SIBLINGS, so a root `zoom` lands on an empty box and scales
// nothing. filter-effects/backdrop-filter-clip-radius-zoom (`body { zoom: 5 }`)
// drew two pills of 104x24 px where the reference has 520x120 (web, iOS and
// Android all 0.907 in wave57-open).
//
// `zoom` does not inherit, so it is not one of ROOT_INHERITED_TRIGGER_PROPS:
// its effect MULTIPLIES down the tree (css-viewport-1, "effective zoom" is the
// product of the element's own zoom and every ancestor's). Hence a product with
// the child's own value here, not a copy that an own value would block. Every
// runtime already zooms an element's whole subtree, so the top level is enough.
//
// Not used when the children are nested inside the body-root component: there
// the runtimes multiply by themselves.

/** The marker a component wears when its `zoom` holds the page's factor too. */
export const ROOT_ZOOM_REASON = 'body-zoom-baked';

/** One <number> or <percentage>, nothing around it. */
const NUMBER = /^(\d+(?:\.\d+)?|\.\d+)(%?)$/;

/**
 * The factor of one authored `zoom` value, or null when it cannot be read here
 * (var(), calc(), `inherit`, …). `normal` is 1, and so is a zero, which
 * css-viewport-1 treats as 1 for compatibility.
 */
export function zoomFactor(value) {
  const v = String(value).trim().toLowerCase();
  if (v === 'normal' || v === 'initial' || v === 'unset') return 1;
  const m = NUMBER.exec(v);
  if (!m) return null;
  const n = Number(m[1]) / (m[2] ? 100 : 1);
  return n === 0 ? 1 : n;
}

/**
 * The `zoom` one top-level child needs so that it is drawn as a descendant of
 * the zoomed root, or null when nothing changes. `rootProps` is the body-root
 * bag, `childProps` the child's own; neither is written to.
 *
 * A value that cannot be read on either side refuses the bake: a guessed factor
 * would scale the whole page wrongly, an absent one leaves it as it was.
 */
export function rootZoomFor(rootProps, childProps) {
  if (rootProps?.zoom === undefined) return null;
  const root = zoomFactor(rootProps.zoom);
  // A factor of 1 is the no-op every unzoomed page has.
  if (root === null || root === 1) return null;
  const own = childProps?.zoom === undefined ? 1 : zoomFactor(childProps.zoom);
  if (own === null) return null;
  // Rounded so 1.2 x 1.5 prints 1.8, not 1.7999999999999998.
  return String(Number((root * own).toFixed(6)));
}
