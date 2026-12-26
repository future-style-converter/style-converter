// tools/titan/used-inset-side.mjs — wave 58: which of two opposite insets does an over-constrained box obey?
//
// A positioned box with left, right AND width has one inset too many, and the browser ignores one of them (CSS 2.1
// §10.3.7, §10.6.4). Which one follows the direction and writing mode of the containing block: a horizontal rtl page and
// a vertical-rl page ignore `left`, a vertical rtl page ignores `top`. The post-load overlay always dropped right and
// bottom, so css-writing-modes/dynamic-offset-rtl-002 and its vertical twins drew their square at the ignored inset.
//
// Chromium reports both insets as declared, so the rule is not re-derived here: the walker reports where layout put the
// box (`offset*`, which no transform touches), and the inset that fits that place is the one that was obeyed.

/** `offset*` is rounded to whole px, and so is the client size it is taken from. */
const TOLERANCE = 1.01;

const px = (v) => (/^-?[\d.]+px$/.test(String(v ?? '')) ? parseFloat(v) : NaN);

/**
 * @param styles the walk record's computed snapshot
 * @param place  `{ left, top, width, height, cbWidth, cbHeight }` from the walker, or null when it could not measure
 * @returns {{x: 'left'|'right', y: 'top'|'bottom'}} the inset to KEEP per axis; the leading one unless the place proves
 *          that it was ignored and the trailing one obeyed
 */
export function obeyedInsets(styles, place) {
  const keep = { x: 'left', y: 'top' };
  if (!place) return keep;
  const fits = (inset, margin, painted) => Math.abs(px(styles[inset]) + px(styles[margin]) - painted) <= TOLERANCE;
  if (!fits('left', 'margin-left', place.left)
      && fits('right', 'margin-right', place.cbWidth - place.left - place.width)) keep.x = 'right';
  if (!fits('top', 'margin-top', place.top)
      && fits('bottom', 'margin-bottom', place.cbHeight - place.top - place.height)) keep.y = 'bottom';
  return keep;
}
