// tools/titan/ink-colours.mjs — two text colours a static read of the page cannot know, taken from the live page
// (wave 58, item 58.29).
//
// 1. A link to the page itself is a VISITED link: the browser has just opened that address, so it paints `:visited`
//    colours, and the WPT visited tests are built on it (`<a href="">`). Script is always told the unvisited colour
//    (selectors-4 §3.6.2, history privacy); the DevTools protocol reports the drawn one. Links to other addresses keep
//    the colour script reads: whether some earlier test of the batch opened that file must not change a fixture.
// 2. `color: color-mix(in srgb, currentcolor 50%, white)`: on `color` itself, currentcolor is the PARENT's colour
//    (css-color-4 §6.4). The wire has no edge from <body> to its children and the two natives cannot work such a
//    function out, so the page is sent to the browser, which does.

// The properties :visited may change (selectors-4 §3.6.2: colours only). No import here: the static pass loads this file.
export const VISITED_PROPS = [
  'color', 'background-color', 'border-top-color', 'border-right-color', 'border-bottom-color', 'border-left-color',
  'outline-color', 'column-rule-color', 'text-decoration-color',
];

/** Does any component state its own `color` as a function of currentcolor? Counted as a gap of the static pass, which
 *  opens the live pass (post-load-extract.mjs shouldPostLoadExtract, route 2). `components` is a fixture's map. */
export function inkNeedsBrowser(components) {
  return Object.values(components ?? {}).some((c) => /\([^;]*\bcurrentcolor\b/i.test(String(c.properties?.color ?? ''))
    || inkNeedsBrowser(c.children));
}

/** The colours of one element of a visited link. `read` is what script saw, `drawn` what the protocol reports, `mixed`
 *  what script sees once the drawn colour is the element's real `color`. The protocol resolves declared colours only;
 *  one that is currentcolor, or mixed from it, still carries the unvisited ink there and is taken from `mixed`. */
export function visitedStyles(read, drawn, mixed) {
  const out = {};
  for (const p of VISITED_PROPS) {
    if (read[p] === undefined) continue;                 // not a property this walk reads
    out[p] = drawn[p] !== undefined && drawn[p] !== read[p] ? drawn[p] : (mixed[p] ?? read[p]);
  }
  return out;
}

/** Runs INSIDE the page: hold the drawn colours on the marked elements, read what follows from them, put every style
 *  attribute back as it was (a later serialisation of the page must not see this). `inks` is path -> colour. */
function inPageMixed({ inks, props }) {
  const els = Object.entries(inks).map(([path, ink]) => ({ path, ink, el: window.__linkEls[path] }));
  const before = els.map(({ el }) => el.getAttribute('style'));
  for (const { el, ink } of els) {
    el.style.setProperty('transition', 'none', 'important');
    el.style.setProperty('color', ink, 'important');
  }
  const out = {};
  for (const { el, path } of els) {
    const cs = getComputedStyle(el);
    out[path] = Object.fromEntries(props.map((p) => [p, cs.getPropertyValue(p)]));
  }
  els.forEach(({ el }, i) => (before[i] === null ? el.removeAttribute('style') : el.setAttribute('style', before[i])));
  return out;
}

/** Give the records of a walk the colours the page PAINTS for links to itself. Writes into the records' own styles. */
export async function readLinkInk(page, records) {
  const own = records.filter((r) => r.link === 'self');
  if (!own.length) return;                               // almost every page: no protocol session at all
  const drawn = {};
  const cdp = await page.createCDPSession();
  try {
    await cdp.send('DOM.enable');
    await cdp.send('CSS.enable');
    await cdp.send('DOM.getDocument', { depth: 0 });     // requestNode needs one
    for (const r of own) {
      const { result } = await cdp.send('Runtime.evaluate', { expression: `window.__linkEls[${JSON.stringify(r.path.join('.'))}]` });
      const { nodeId } = await cdp.send('DOM.requestNode', { objectId: result.objectId });
      const { computedStyle } = await cdp.send('CSS.getComputedStyleForNode', { nodeId });
      drawn[r.path.join('.')] = Object.fromEntries(computedStyle.map(({ name, value }) => [name, value]));
    }
  } finally {
    await cdp.detach().catch(() => {});                  // dies with the page anyway
  }
  const inks = Object.fromEntries(Object.entries(drawn).map(([path, s]) => [path, s.color]));
  const mixed = await page.evaluate(inPageMixed, { inks, props: VISITED_PROPS });
  for (const r of own) {
    const path = r.path.join('.');
    Object.assign(r.styles, visitedStyles(r.styles, drawn[path], mixed[path]));
  }
}
