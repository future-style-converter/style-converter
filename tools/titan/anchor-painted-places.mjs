// tools/titan/anchor-painted-places.mjs — the place of an anchor-aligned box
// that its resolved insets do not tell (post-load-extract.mjs). Wave 58 L17.
//
// THE DEFECT, seen in css-anchor-position/anchor-center-overflow-001…005 and
// anchor-center-safe-rtl: Chromium moves an `anchor-center` box during layout
// and does not write the shift back into the resolved `top` and `left`. The
// walker measures the difference, and one such box used to drop the live state
// of the whole page, so all three runtimes drew the page without its anchors.
//
// THE RULE: where the two differ, the painted place is the used one. It is
// written as px insets, and the declarations that would move the box once more
// go: a runtime that knows anchors (the web one is a browser) would centre it
// again. A box of such a page that is aligned without an anchor (`inset: 0;
// justify-self: end`, the anchors of anchor-center-overflow-005) has the same
// difference, so it is placed as well, but it does not decide about the page.

/** Declarations that place an anchored box beside its insets. */
const ALIGNING = ['align-self', 'justify-self', 'place-self', 'position-area', 'position-anchor',
  'position-try', 'position-try-fallbacks', 'position-try-order'];

const deltaOf = (r) => r.anchorInsetDelta ?? r.selfInsetDelta;
const px = (v) => (/^-?\d+(?:\.\d+)?px$/.test(v ?? '') ? parseFloat(v) : null);

/**
 * Rewrite, in place, the snapshots of every anchor-aligned box of a page (the
 * records with an `anchorInsetDelta`, `[resolved − painted top, … left]`).
 * All of them, also the ones whose insets are right: with only the leading inset
 * left (the overlay drops the other), a runtime's own alignment has less room.
 * @returns {boolean} false, with nothing changed, when one box has no px place
 */
export function placeAnchoredBoxes(records) {
  const boxes = records.filter((r) => Array.isArray(r.anchorInsetDelta));
  const known = (r) => [...deltaOf(r), px(r.styles.top), px(r.styles.left), px(r.styles.width), px(r.styles.height)]
    .every(Number.isFinite);
  if (!boxes.every(known)) return false;
  const plain = records.filter((r) => r.selfInsetDelta?.some((d) => Math.abs(d) > 0.5) && known(r));
  for (const r of [...boxes, ...plain]) {
    const [dy, dx] = deltaOf(r);
    const at = (resolved, delta) => `${Number((px(resolved) - delta).toFixed(2))}px`;
    r.styles = { ...r.styles, top: at(r.styles.top, dy), left: at(r.styles.left, dx),
      right: 'auto', bottom: 'auto' };
    r.anchorPlaced = true;
  }
  return true;
}

/** After the overlay: take the aligning declarations off a box that was placed. */
export function dropAnchorAlignment(cmp, record) {
  if (!record.anchorPlaced) return;
  for (const name of ALIGNING) delete cmp.properties[name];
  // wave 59: `block-size: 100%` of an anchor's area is another size in the ordinary containing block; the px is written.
  if (record.stripPlaced) for (const name of ['inline-size', 'block-size']) delete cmp.properties[name];
}
