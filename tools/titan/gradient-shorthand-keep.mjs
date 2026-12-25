// tools/titan/gradient-shorthand-keep.mjs — keep a gradient written in the `background` shorthand (wave 57, lane L13 U1).
//
// WHY. The post-load overlay deletes the `background` shorthand of every element it writes, because it bakes the
// computed `background-color` and the stale shorthand could win over it. A shorthand that holds a gradient lost its
// picture that way: css-images/gradient/gradient-eval-predefined-color-spaces sets `swatch.style.background` to one
// gradient per colour space, and all six swatches arrived with a transparent colour and nothing else — a blank page.
//
// WHAT. When the shorthand is ONE gradient and nothing more, its only other effect is the initial value of the seven
// remaining background longhands, so `background-image` alone says all of it. The value is the browser's computed one,
// because the script may have changed the gradient after the source was read.

/** Is `value` exactly one gradient function: no second layer, colour, position or size beside it? */
export function isLoneGradient(value) {
  const v = String(value ?? '').trim();
  // The six gradient heads (css-images-4 §3); function names are case-insensitive.
  if (!/^(?:repeating-)?(?:linear|radial|conic)-gradient\(/i.test(v)) return false;
  // The bracket that opens the function must close at the very end, not earlier.
  let depth = 0;
  for (let i = 0; i < v.length; i += 1) {
    if (v[i] === '(') depth += 1;
    else if (v[i] === ')' && (depth -= 1) === 0) return i === v.length - 1;
  }
  return false;                                    // unbalanced: not a value to trust
}

/** The `background-image` to keep when the overlay deletes the shorthand of `props`, or null. `computedImage` is what
 *  the settled page says. Null when the shorthand is not a lone gradient, when the script has since removed or replaced
 *  the gradient, and when a `background-image` of its own already stands in the bag (the overlay leaves that one). */
export function gradientToKeep(props, computedImage) {
  if (props['background-image'] !== undefined || !isLoneGradient(props.background)) return null;
  return isLoneGradient(computedImage) ? computedImage : null;
}
