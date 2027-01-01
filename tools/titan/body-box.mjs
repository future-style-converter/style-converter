// tools/titan/body-box.mjs — a <body> with a background of its own on a coloured <html> (wave 60).
//
// WHY. `html { background: #dde } body { background: #fff; max-width: 60ch; margin: 0 auto }` is the usual sheet of
// paper on a table. The extractor folds the two elements into one `body-root`, which can paint one background, and the
// canvas is the root's by rule (css-backgrounds-3 §2.11.2: the body's goes there only when the root has none). So the
// white paper was gone. Such a page gets the shape root-table-body.mjs has: the body-root stands for <html>, the canvas,
// and <body> is a box of its own behind it, holding the content.

import { borderedBodyBox } from './body-border-slot.mjs';

const NOTHING = /^(?:none|transparent|initial|unset|inherit|rgba\([^)]*,\s*0\))$/i;

/** Does this bag paint a background? */
export const paints = (bag) => Object.entries(bag ?? {}).some(([name, value]) => /^background(?:-color|-image)?$/.test(name) && !NOTHING.test(String(value).trim()));

const image = (bag) => /\(/.test(`${bag['background-image'] ?? ''}${String(bag.background ?? '').replace(/(?:rgb|hsl|lab|lch|color)[^(]*\(/gi, '')}`);

/**
 * @param {{props: Object, bodyDisplay?: string, scopes?: {html: Object, body: Object, star: Object}}} root propsForBodyRoot's answer
 * @returns {{canvas: Object, box: Object} | null} the two bags, or null for every other page
 */
export function paperBody(root, viewportHeightPx) {
  const { html, body, star } = root.scopes ?? {};
  if (!html || !paints(html) || !paints(body)) return null;
  // The same colour on both (`html, body { background: white }`) shows no edge anywhere: one box says it all.
  const colour = (bag) => String(bag['background-color'] ?? bag.background ?? '').trim().toLowerCase();
  if (colour(html) === colour(body) && !image(html) && !image(body)) return null;
  // `*` styles both elements; the rest of the root's rules are about the root.
  return { canvas: { ...html }, box: borderedBodyBox({ ...star, ...body }, body.display, viewportHeightPx) };
}
