// tools/titan/math-picture.mjs — a <math> written into the page becomes the picture it draws (wave 60).
//
// WHY. No runtime lays out a fraction or an exponent: the parts of a formula went out as a stack of blocks. As with an
// inline <svg> (inline-svg-picture.mjs) the browser that reads the page draws it, with the font, the colour and the
// `math-*` properties the page gives it, and the component goes on as an <img> in place and size. A formula in a line
// hangs below the baseline by its denominator; the picture says so with a `vertical-align` in px.

import { join, dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const WPT_DIR = resolve(dirname(fileURLToPath(import.meta.url)), '..', 'wpt');
/** What the picture has already used up. */
const DRAWN = /^(?:math-|font|color$|line-height$|letter-spacing$|text-|width$|height$|display$|vertical-align$)/;

/** In the page: the outermost <math> elements in document order, as { width, height, x, y, drop, block }; null for one without a box. */
function inPageFormulas() {
  const all = [...document.querySelectorAll('math')].filter((m) => !m.parentElement?.closest('math'));
  const found = all.map((math) => {
    const block = getComputedStyle(math).display.startsWith('block');
    const probe = document.createElement('span');
    probe.style.cssText = 'display:inline-block;width:0;height:0;margin:0;padding:0;border:0;vertical-align:baseline';
    math.before(probe);
    const base = probe.getBoundingClientRect().bottom;
    const r = math.getBoundingClientRect();
    const drop = r.bottom - base;
    probe.remove();
    const cs = getComputedStyle(math), at = math.getBoundingClientRect();
    const [t, right, b, left] = ['top', 'right', 'bottom', 'left'].map((s) => parseFloat(cs[`padding-${s}`]) + parseFloat(cs[`border-${s}-width`]));
    const width = at.width - left - right, height = at.height - t - b;
    return width > 0 && height > 0 ? { width, height, x: at.left + left + scrollX, y: at.top + t + scrollY, drop, block } : null;
  });
  // From here on only the formulas are painted.
  const quiet = document.createElement('style');
  quiet.textContent = 'html, body { background: none !important } *:not(math):not(math *) { visibility: hidden !important } math, math * { visibility: visible !important } math { background: none !important; border-color: transparent !important }';
  document.head.append(quiet);
  return found;
}

/** The <math> components of a fixture in document order, outermost only. */
export function mathComponents(components) {
  return Object.values(components ?? {}).flatMap((c) => (c._tag === 'math' ? [c] : mathComponents(c.children)));
}

/** Put the pictures on their components, in place. Returns how many; 0 when the two lists do not match. */
export function placeFormulas(components, formulas) {
  const nodes = mathComponents(components);
  if (nodes.length !== formulas.length) return 0;
  let placed = 0;
  const px = (n) => `${Number(n.toFixed(2))}px`;
  nodes.forEach((c, i) => {
    const f = formulas[i];
    if (!f) return;
    delete c.children; delete c._text; delete c._runs; delete c._textStyles;
    const kept = Object.fromEntries(Object.entries(c.properties ?? {}).filter(([k]) => !DRAWN.test(k)));
    c.properties = { ...kept, width: px(f.width), height: px(f.height), 'box-sizing': 'content-box',
      ...(f.block ? { display: 'block' } : { 'vertical-align': px(-f.drop) }) };
    c._tag = 'img';
    c._attrs = { ...c._attrs, src: f.png };
    placed += 1;
  });
  return placed;
}

/** Draw every <math> of a test page and put it into the fixture. Returns a note for the extraction log. */
export async function drawMath(fixture, testRel, html) {
  if (!/<math\b/i.test(html) || mathComponents(fixture.components).length === 0) return '';
  const { getBrowser, runWithBrowserRecovery } = await import('./post-load-extract.mjs');
  const { REF_RENDER_WIDTH, REF_RENDER_MIN_HEIGHT } = await import('./capture-browser-ref.mjs');
  const formulas = await runWithBrowserRecovery(async () => {
    const page = await (await getBrowser()).newPage();
    try {
      // Three pixels for each CSS pixel, as for a drawing.
      await page.setViewport({ width: REF_RENDER_WIDTH, height: REF_RENDER_MIN_HEIGHT, deviceScaleFactor: 3 });
      await page.goto(`file://${encodeURI(join(WPT_DIR, testRel))}`, { waitUntil: 'load', timeout: 30_000 });
      const found = await page.evaluate(inPageFormulas);
      for (const f of found) {
        if (!f) continue;
        const shot = await page.screenshot({ clip: { x: f.x, y: f.y, width: f.width, height: f.height }, omitBackground: true, captureBeyondViewport: true, encoding: 'base64' });
        f.png = `data:image/png;base64,${shot}`;
      }
      return found;
    } finally {
      await page.close().catch(() => {});                              // a dead browser cannot close
    }
  });
  if (!Array.isArray(formulas)) return ` [math: not drawn — ${formulas?.reason ?? 'no answer'}]`;
  return ` [math: ${placeFormulas(fixture.components, formulas)} of ${formulas.length} drawn]`;
}
