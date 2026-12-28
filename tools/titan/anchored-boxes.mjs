// tools/titan/anchored-boxes.mjs — where Chrome puts the boxes that hang on an anchor, in a page without scripts (wave 60).
//
// WHY. `position-area: bottom; position-anchor: --b` names a place that only a layout knows: which anchor of that name
// is in scope (`anchor-scope`), how large it is, whether the box still fits there or takes a fallback (`position-try`),
// and whether it is drawn at all (`position-visibility`). The runtimes have no anchors, and the browser that draws the
// web runtime's elements does not find them behind the runtime's own wrappers. A static page has one answer, and Chrome
// is asked for it: the box goes out with its place in px, as post-load-extract.mjs already does for scripted pages.

/** Does the page place anything by an anchor? */
export const placesByAnchor = (source) => /position-area\s*:|\banchor(?:-size)?\(|\banchor-center\b|position-try/i.test(source);

/** Everything that decides the place of the box, which the px now do. */
const PLACING = ['top', 'left', 'right', 'bottom', 'inset', 'inset-block', 'inset-inline', 'inset-block-start', 'inset-block-end',
  'inset-inline-start', 'inset-inline-end', 'margin', 'margin-top', 'margin-right', 'margin-bottom', 'margin-left', 'margin-block',
  'margin-inline', 'margin-block-start', 'margin-block-end', 'margin-inline-start', 'margin-inline-end', 'align-self',
  'justify-self', 'place-self', 'width', 'height', 'inline-size', 'block-size', 'position-area', 'position-anchor', 'position-try',
  'position-try-fallbacks', 'position-try-order', 'position-visibility'];

/** In the page: `[path, {top, left, width, height, fits, hidden}]` of every box an anchor places; paths as in container-rules.mjs. */
export function inPageAnchoredBoxes() {
  const uses = /\banchor(?:-size)?\(/i;
  const selectors = [];
  const read = (rules) => { for (const r of rules ?? []) {
    if (r.selectorText && r.style && uses.test(r.style.cssText)) selectors.push(r.selectorText);
    if (r.cssRules) read(r.cssRules);
  } };
  for (const sheet of document.styleSheets) read(sheet.cssRules);
  const names = (el) => uses.test(el.getAttribute('style') ?? '') || selectors.some((s) => el.matches(s.replace(/&/g, ':scope')));
  const px = (n) => `${Number(n.toFixed(2))}px`;
  /** The box whose padding edge the insets count from; null for the page itself. */
  const holderOf = (el) => {
    let at = el.offsetParent;
    while (at && getComputedStyle(at).position === 'static' && getComputedStyle(at).transform === 'none') at = at.offsetParent;
    return at;
  };
  /** `position-visibility: no-overflow`: does the box reach out of the area it was given? */
  const overflows = (el, box) => {
    const kept = el.getAttribute('style');
    for (const [name, value] of Object.entries({ inset: '0', margin: '0', width: 'auto', height: 'auto', 'place-self': 'stretch', 'min-width': '0', 'min-height': '0' })) el.style.setProperty(name, value, 'important');
    const area = el.getBoundingClientRect();
    if (kept === null) el.removeAttribute('style'); else el.setAttribute('style', kept);
    return box.left < area.left - 0.5 || box.top < area.top - 0.5 || box.right > area.right + 0.5 || box.bottom > area.bottom + 0.5;
  };
  /** Is the box as large as its content, at the place it goes out with? Another font needs another size then, and a
   *  runtime finds it by itself (css-position-3, shrink-to-fit). */
  const sizedByContent = (el, place, box) => {
    const kept = el.getAttribute('style');
    const bare = { 'position-area': 'none', 'position-try-fallbacks': 'none', inset: 'auto', margin: '0', 'place-self': 'auto', ...place, width: 'auto', height: 'auto' };
    for (const [name, value] of Object.entries(bare)) el.style.setProperty(name, value, 'important');
    const free = el.getBoundingClientRect();
    if (kept === null) el.removeAttribute('style'); else el.setAttribute('style', kept);
    return Math.abs(free.width - box.width) < 0.1 && Math.abs(free.height - box.height) < 0.1;
  };
  const skip = new Set(['TITLE', 'META', 'LINK', 'STYLE', 'SCRIPT', 'BASE', 'HEAD']);
  const found = [];
  const visit = (el, path) => {
    const cs = getComputedStyle(el);
    const placed = /^(?:absolute|fixed)$/.test(cs.position) && cs.display !== 'none' && (cs.positionArea !== 'none'
      || cs.positionTryFallbacks !== 'none' || /anchor-center/.test(`${cs.alignSelf} ${cs.justifySelf}`) || names(el));
    if (placed) {
      const box = el.getBoundingClientRect(), holder = cs.position === 'fixed' ? null : holderOf(el);
      const from = holder?.getBoundingClientRect() ?? { top: -scrollY, left: -scrollX };
      const place = { top: px(box.top - from.top - (holder?.clientTop ?? 0) + (holder?.scrollTop ?? 0)),
        left: px(box.left - from.left - (holder?.clientLeft ?? 0) + (holder?.scrollLeft ?? 0)) };
      const [width, height] = [cs.width, cs.height];
      found.push([path, { ...place, width, height, fits: sizedByContent(el, place, box),
        hidden: cs.positionVisibility.includes('no-overflow') && overflows(el, box) }]);
    }
    let i = 0;
    for (const kid of el.children) { if (!skip.has(kid.tagName)) { visit(kid, path ? `${path}/${i}` : String(i)); i += 1; } }
  };
  visit(document.body, '');
  return found;
}

/** Writes Chrome's answer into the element's own declarations. */
export function placeAnchoredBox(props, answer) {
  if (!answer) return;
  const written = ['width', 'height', 'inline-size', 'block-size'].some((name) => !/^(?:auto|unset|initial)$/i.test(props[name] ?? 'auto'));
  for (const name of PLACING) delete props[name];
  const { hidden, fits, ...place } = answer;
  if (fits && !written) { delete place.width; delete place.height; }   // wave 60: no size the author did not write
  Object.assign(props, place, hidden ? { visibility: 'hidden' } : {});
}
