// tools/titan/depth-flatten.mjs — wave 58: a box that is only moved in depth, written as the flat box it looks like.
//
// WHY. css-view-transitions/element-stops-grouping-after-animation ends on a plain page: a green square 500 px behind a
// blue one, seen through `perspective: 1000px`. The document said so, but no runtime draws a page in depth the same way:
// iOS and Android leave the square at full size in front, the web harness puts the vanishing point of a body elsewhere.
//
// HOW. Without rotation a perspective only scales and shifts (css-transforms-2 §4), and the depth only decides who is in
// front. Both have plain words: a 2-D matrix, and the order of the document. The live page is rewritten in them before a
// structure extraction reads it, and the picture must not change; otherwise the page is put back as it was.

/** In the page. Rewrites every such box and returns how many; 0 when there is none or one of them is anything more. The
 *  way back is left in `window.__depthBack`. */
export function inPageFlattenDepth() {
  const all = [...document.body.querySelectorAll('*')];
  const deep = all.map((el) => ({ el, cs: getComputedStyle(el) })).filter(({ cs }) => cs.transform.startsWith('matrix3d('));
  for (const d of deep) {
    const m = new DOMMatrix(d.cs.transform);
    d.z = m.m43;
    const turned = [m.m12, m.m13, m.m14, m.m21, m.m23, m.m24, m.m31, m.m32, m.m34].some((v) => Math.abs(v) > 1e-6);
    const parent = getComputedStyle(d.el.parentElement);
    if (turned || m.m44 !== 1 || d.cs.position !== 'absolute' || d.cs.zIndex !== 'auto' || parent.transform !== 'none') return 0;
    if (parent.transformStyle !== 'preserve-3d' && parent.perspective === 'none') return 0;
    // More depth inside it, or between it and the box it hides behind, is a scene and not one flat box.
    if ([...d.el.querySelectorAll('*')].some((el) => getComputedStyle(el).transform !== 'none')) return 0;
    if (parent.zIndex !== 'auto' || (d.z < 0 && d.el.parentElement === document.body)) return 0;
  }
  if (!deep.length) return 0;
  const undo = [];
  const set = (el, css) => {
    const old = el.getAttribute('style');
    undo.push(() => (old === null ? el.removeAttribute('style') : el.setAttribute('style', old)));
    for (const [k, v] of Object.entries(css)) el.style.setProperty(k, v, 'important');
  };
  const px = (v) => Number.parseFloat(v) || 0;
  // Where each box is seen, and where it would lie without its transform.
  for (const d of deep) d.seen = d.el.getBoundingClientRect();
  for (const d of deep) { set(d.el, { transform: 'none' }); d.flat = d.el.getBoundingClientRect(); }
  for (const { el, z, seen, flat } of deep.sort((a, b) => a.z - b.z)) {
    const [from, next] = [el.parentElement, el.nextSibling];
    undo.push(() => from.insertBefore(el, next));
    if (z < 0) from.before(el); else from.append(el);          // behind the box it stands in, or in front of all in it
    const now = el.getBoundingClientRect(), cs = getComputedStyle(el), scale = seen.width / flat.width;
    set(el, { top: `${px(cs.top) + flat.y - now.y}px`, left: `${px(cs.left) + flat.x - now.x}px`, bottom: 'auto', right: 'auto',
      width: cs.width, height: cs.height, 'transform-origin': '50% 50%',
      transform: `matrix(${scale}, 0, 0, ${scale}, ${seen.x + seen.width / 2 - flat.x - flat.width / 2}, ${seen.y + seen.height / 2 - flat.y - flat.height / 2})` });
    set(from, { 'transform-style': 'flat' });
  }
  window.__depthBack = () => { for (const back of undo.reverse()) back(); };
  return deep.length;
}

const picture = async (page) => Buffer.from(await page.screenshot({ type: 'png', fullPage: true }));

/** Flatten what can be flattened in `page`. Returns the number of boxes written flat. */
export async function flattenDepth(page) {
  // Two reads, not one: most pages have no depth at all and must not cost a picture.
  if (!await page.evaluate(() => [...document.body?.querySelectorAll('*') ?? []].some((el) => getComputedStyle(el).transform.startsWith('matrix3d(')))) return 0;
  const { differingPixels } = await import('./first-fragment-bake.mjs');   // that module reads this one's caller
  const before = await picture(page);
  const n = await page.evaluate(inPageFlattenDepth);
  // Not `exact`: the two ways of drawing smooth the edge of a scaled box differently, within that one pixel.
  if (!n || differingPixels(before, await picture(page)) === 0) return n;
  await page.evaluate(() => window.__depthBack());
  return 0;
}
