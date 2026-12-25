// tools/titan/vt-in-place-ring.mjs — which NON-solve view-transition bails still
// owe the composed canvas its frame colour (wave 56 L3 U1).
//
// THE MEASURED DEFECT. The wave-52 stamp (view-transition-bake.mjs,
// applyBailFrameRingStamp) delivers the settled page's border colour only when
// the bail was about the SNAPSHOTS. Two other bail classes also leave a page
// whose colour the static extraction cannot know, and both shipped white:
//   - css-view-transitions/inline-child-with-overflow-shadow (0.5653 web):
//     `:root { view-transition-name: none }`, so the page paints in place UNDER
//     nothing and OVER nothing but the active `::view-transition` backdrop,
//     which the author paints rebeccapurple;
//   - css-view-transitions/html-becomes-fixed (0.9969 web, colour rules
//     against it): the transitions have FINISHED and script left
//     `<html class=f>`, whose `.f { background: #eee }` paints the canvas.
//
// WHY MEASURING IS SAFE HERE. Both classes describe one definite, settled
// picture: the drive reached them only after `takeScreenshot()` cleared
// `reftest-wait` and two reads of the pseudo tree 100 ms apart agreed. The
// colour is the reference's own 8-point border rule run on that picture
// (frameRingColor), so a white or non-uniform border still writes nothing.
//
// This file imports nothing, so the big bake module can use it without a cycle.

/** The reason planViewTransitionBake gives when the root holds no name. */
const ROOT_NOT_CAPTURED_RX = /^root-not-captured\b/;

/** The reason for a drive whose page settled with no transition running. */
const NO_ACTIVE_RX = /^no-active-transition\b/;

/**
 * Does this bail describe a settled page that paints IN PLACE, so its measured
 * border colour is the canvas colour the fixture must carry?
 *
 * Each class is tied to the walk state that makes it true, so a reason string
 * that disagrees with the walk is refused rather than believed:
 *   - `root-not-captured` needs an ACTIVE transition — the backdrop is on
 *     screen (css-view-transitions-1: `::view-transition` is fixed, inset 0);
 *   - `no-active-transition` needs an explicitly INACTIVE one — the canvas is
 *     simply the document's own (css-backgrounds-3 §2.11.2).
 * A missing walk, and every other bail (`transition-not-frozen`,
 * `generated-names`, `reftest-wait never cleared`, …), answers false: there the
 * page has no settled picture to measure.
 */
export function isInPlaceBail(walk, reason) {
  const r = String(reason ?? '');                    // null/undefined never match
  if (ROOT_NOT_CAPTURED_RX.test(r)) return walk?.active === true;
  if (NO_ACTIVE_RX.test(r)) return walk?.active === false;
  return false;                                      // not one of the two classes
}
