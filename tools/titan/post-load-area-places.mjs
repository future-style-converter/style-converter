// Post-load extraction, generated boxes: the used place of a `::before` /
// `::after` with `position-area` (css-anchor-position-1 §3.1).
//
// `position-area` moves the containing block of the box to one cell of a grid
// around its anchor, and getComputedStyle counts the insets from that cell. No
// runtime has the grid, so css-anchor-position/anchor-fieldset-001 drew the
// purple square inside the frame (web) or not at all (natives). The browser
// knows where the box is; a generated box is no element, so the DevTools
// protocol is the one way to ask it. The answer is written as the insets from
// the box's ordinary containing block, which every runtime can read.

/** In the page: the corner the insets of `el`'s generated box count from: the
 *  padding box of the nearest containing block, or the page's own corner. */
export function inPageOrigin(key, role) {
  const host = window.__areaHosts[key];
  const fixed = getComputedStyle(host, `::${role}`).position === 'fixed';
  for (let el = host; el && el !== document.documentElement; el = el.parentElement) {
    const s = getComputedStyle(el);
    // css-transforms-1 §3, filter-effects-1 §5, css-contain-2 §3.2/§3.4: these
    // hold fixed boxes too; `position` holds absolute ones only.
    const holdsAll = [s.transform, s.translate, s.rotate, s.scale, s.perspective, s.filter, s.backdropFilter]
      .some((v) => v && v !== 'none') || /strict|content|layout|paint/.test(s.contain ?? '')
      || s.contentVisibility === 'auto' || (s.containerType ?? 'normal') !== 'normal';
    if (!holdsAll && (fixed || s.position === 'static')) continue;
    const r = el.getBoundingClientRect();
    // A transformed corner is not measured in the box's own px.
    const plain = [s.transform, s.rotate, s.scale].every((v) => !v || v === 'none');
    return plain ? { x: r.left + el.clientLeft, y: r.top + el.clientTop } : null;
  }
  // The post-load pass refuses a scrolled page, so the page starts at 0,0.
  return { x: 0, y: 0 };
}

/** The box's margin edge (what the insets place) from its DevTools box model. */
export function placeFrom(model, origin) {
  if (!model || !origin) return null;
  const px = (v) => `${+v.toFixed(3)}px`;
  return { left: px(model.margin[0] - origin.x), top: px(model.margin[1] - origin.y) };
}

/** Replace the insets of every `area` record by the place the browser gave the
 *  box. A box it cannot give loses its record, and its bag stays as written. */
export async function readAreaPlaces(page, records) {
  const wanted = records.flatMap((rec) => Object.keys(rec.pseudoPlaces ?? {})
    .filter((role) => rec.pseudoPlaces[role].area).map((role) => ({ rec, role })));
  if (!wanted.length) return;
  const cdp = await page.createCDPSession();
  try {
    for (const { rec, role } of wanted) {
      const key = rec.path.join('.');
      const origin = await page.evaluate(inPageOrigin, key, role);
      const { result } = await cdp.send('Runtime.evaluate',
        { expression: `window.__areaHosts[${JSON.stringify(key)}]` });
      const { node } = await cdp.send('DOM.describeNode', { objectId: result.objectId, depth: 1 });
      const box = (node.pseudoElements ?? []).find((p) => p.pseudoType === role);
      const model = box && (await cdp.send('DOM.getBoxModel', { backendNodeId: box.backendNodeId })).model;
      const place = placeFrom(model, origin);
      if (place) Object.assign(rec.pseudoPlaces[role], place);
      else {
        console.warn(`post-load: ::${role} with position-area has no measurable box; its place stays unresolved`);
        delete rec.pseudoPlaces[role];
      }
    }
  } finally {
    await cdp.detach();
  }
}
