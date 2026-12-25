// tools/titan/bidi-spent-margin.mjs — wave 56 lane L5 unit U3: the margin of a
// box the bidi bake has positioned is a SPENT input.
//
// THE DEFECT, measured (css-text/boundary-shaping/boundary-shaping-009, web
// 0.9482): `.b { margin-left: 10px }` on a baked `<span>`. The bake emits the
// span `position: absolute; left: <border-box left>`, and Chromium's
// border-box left already INCLUDES the 10px the margin pushed it by. But the
// authored `margin-left` stayed on the component, and an absolutely positioned
// box's margin edge — not its border edge — is what `left` places (CSS 2.1
// §10.3.7: `left + margin-left + border + … = containing block width`), so
// every runtime added the 10px a second time: a 20px gap where the reference
// has 10px. The UA sheet's margins count too: css-anchor-position/anchor-
// center-safe-rtl's `<p>` text sat 16px too low on web.
//
// THE RULE: a nested BOX of the bake loses its margins, all four, exactly when
// one of them is non-zero in the browser. Zero-margin boxes keep their keys
// untouched, so their per-test IR stays byte-identical. A bake ROOT is never
// touched: it stays in normal flow, where its margins still place it.
//
// Pure and dependency-free: bidi-bake.mjs calls the two functions below.

/** The walker field this module reads: `[top, right, bottom, left]`, in px,
 *  used values (getComputedStyle resolves `auto` and percentages).
 *  An element recorded without the field (an older walk) is left alone. */
export function marginIsSpent(el) {
  return Array.isArray(el?.margin) && el.margin.some((v) => v !== 0);
}

/** The declarations a baked nested box needs on top of its rect: one
 *  shorthand, or nothing. Merged by planBidiBake into the box's props. */
export function spentMarginProperties(el) {
  return marginIsSpent(el) ? { margin: '0' } : {};
}

/** Before a `margin: 0` lands on a component, every longhand and logical side
 *  leaves — a surviving `margin-left` declared later than the shorthand would
 *  win the cascade back. `margin-trim` is a different property and stays.
 *  Mutates `properties`; a plan without the shorthand changes nothing. */
export function dropMarginSides(properties, planned) {
  if (!('margin' in planned)) return;
  for (const k of Object.keys(properties ?? {})) {
    if (k.startsWith('margin-') && k !== 'margin-trim') delete properties[k];
  }
}
