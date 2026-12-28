// tools/titan/inline-svg-picture.mjs — an <svg> written into the page becomes the picture it draws (wave 60).
//
// WHY. The wire has no shapes: `<svg><path d=…></svg>` went out as two empty boxes, so the arrows, check marks and
// weather signs of ordinary pages were missing on every runtime. A picture is something all three draw. The browser
// paints the drawing with the colours the page gives it (`stroke: currentColor`, a class on a <path>, a symbol from
// another <svg>), and the component goes on as an <img> with that picture as its source, in place and size.
//
// Three pixels for each CSS pixel, so that it stays sharp on a phone; the size stands on the component, because the
// phones take an image without one at its pixel size.

import { join, dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const WPT_DIR = resolve(dirname(fileURLToPath(import.meta.url)), '..', 'wpt');
const SCALE = 3;
/** What an <svg> paints with, once painted: no meaning for a picture. */
const PAINT = /^(?:fill|stroke|stop|paint-order|text-anchor|vector-effect)/;

/** In the page: every outermost <svg> as { width, height, png }, or null for one without a size. */
export async function inPageDrawings(scale) {
  const read = ['fill', 'fill-opacity', 'fill-rule', 'stroke', 'stroke-width', 'stroke-opacity', 'stroke-linecap', 'stroke-linejoin',
    'stroke-dasharray', 'stroke-dashoffset', 'stroke-miterlimit', 'opacity', 'color', 'stop-color', 'stop-opacity', 'font-family',
    'font-size', 'font-weight', 'font-style', 'text-anchor', 'dominant-baseline', 'visibility', 'display'];
  // Said only where it is not the initial value: a transform or a clip from a rule (an attribute comes with the copy).
  const extra = { transform: 'none', 'clip-path': 'none', 'clip-rule': 'nonzero', mask: 'none', filter: 'none', 'marker-start': 'none', 'marker-mid': 'none',
    'marker-end': 'none', 'paint-order': 'normal', 'vector-effect': 'none', 'mix-blend-mode': 'normal', 'letter-spacing': 'normal' };
  const own = new Set(['opacity', 'visibility', 'display']);           // of the <svg> itself: its component says these
  const laidOut = (el) => { for (let e = el; e; e = e.parentElement) if (getComputedStyle(e).display === 'none') return false; return true; };
  const out = [];
  for (const svg of document.querySelectorAll('svg')) {
    if (svg.parentElement?.closest('svg')) continue;
    const cs = getComputedStyle(svg);
    const px = (...names) => names.reduce((sum, n) => sum + (parseFloat(cs.getPropertyValue(n)) || 0), 0);
    const inner = cs.boxSizing === 'border-box';
    const width = px('width') - (inner ? px('padding-left', 'padding-right', 'border-left-width', 'border-right-width') : 0);
    const height = px('height') - (inner ? px('padding-top', 'padding-bottom', 'border-top-width', 'border-bottom-width') : 0);
    if (!(width > 0 && height > 0)) { out.push(null); continue; }
    const copy = svg.cloneNode(true);
    const [from, to] = [[svg, ...svg.querySelectorAll('*')], [copy, ...copy.querySelectorAll('*')]];
    from.forEach((el, i) => {
      if (el.closest('defs, symbol')) return;                          // takes its colours from the <use>
      const style = getComputedStyle(el);
      for (const name of read) if (i > 0 || !own.has(name)) to[i].style.setProperty(name, style.getPropertyValue(name));
      if (i === 0) return;
      for (const [name, initial] of Object.entries(extra)) {
        const value = style.getPropertyValue(name);
        if (!value || value === initial) continue;
        to[i].style.setProperty(name, value);
        // A line that is not to scale (SVG 2 §8.13) would keep its px in a drawing three times the size: a third as wide.
        if (name === 'vector-effect' && /non-scaling-stroke/.test(value)) {
          for (const n of ['stroke-width', 'stroke-dasharray', 'stroke-dashoffset']) {
            to[i].style.setProperty(n, style.getPropertyValue(n).replace(/[\d.]+/g, (v) => String(v * scale)));
          }
        }
        if (name === 'transform') for (const n of ['transform-origin', 'transform-box']) to[i].style.setProperty(n, style.getPropertyValue(n));
      }
    });
    // What a <use>, a gradient's href or a `url(#…)` names may stand in another <svg> of the page.
    const brought = new Set();
    const wanted = [copy];
    for (const root of wanted) {
      const ids = new Set(), painted = new Set();
      for (const el of [root, ...root.querySelectorAll('*')]) {
        for (const { name, value } of el.attributes) {
          if (/^(?:xlink:)?href$/.test(name) && value.startsWith('#')) ids.add(value.slice(1));
          for (const m of value.matchAll(/url\(\s*["']?[^"')#]*#([^"')]+)["']?\s*\)/g)) { ids.add(m[1]); painted.add(m[1]); }
        }
      }
      for (const id of ids) {
        const target = document.getElementById(id);
        if (!target || svg.contains(target) || brought.has(id)) continue;
        // An id used twice names the first one of the page, wherever that stands.
        for (const other of copy.querySelectorAll(`[id="${CSS.escape(id)}"]`)) other.removeAttribute('id');
        brought.add(id);
        // A gradient, clip or mask in a tree that is not laid out paints nothing (`<svg style="display:none">` around the
        // <defs>); a symbol there is still drawn by its <use>.
        if (painted.has(id) && !laidOut(target)) continue;
        const defs = document.createElementNS('http://www.w3.org/2000/svg', 'defs');
        const taken = target.cloneNode(true);
        // The stops of a gradient take their colours where they stand.
        const stops = [...target.querySelectorAll('stop')];
        taken.querySelectorAll('stop').forEach((stop, i) => {
          for (const name of ['stop-color', 'stop-opacity']) stop.style.setProperty(name, getComputedStyle(stops[i]).getPropertyValue(name));
        });
        defs.append(taken);
        copy.append(defs);
        wanted.push(defs);
      }
    }
    copy.setAttribute('width', width);
    copy.setAttribute('height', height);
    const url = `data:image/svg+xml,${encodeURIComponent(new XMLSerializer().serializeToString(copy))}`;
    const image = await new Promise((done) => { const i = new Image(); i.onload = () => done(i); i.onerror = () => done(null); i.src = url; });
    if (!image) { out.push(null); continue; }
    const canvas = document.createElement('canvas');
    [canvas.width, canvas.height] = [Math.ceil(width * scale), Math.ceil(height * scale)];
    canvas.getContext('2d').drawImage(image, 0, 0, canvas.width, canvas.height);
    out.push({ width, height, png: canvas.toDataURL('image/png') });
  }
  return out;
}

/** The <svg> components of a fixture in document order, outermost only. */
export function svgComponents(components) {
  return Object.values(components ?? {}).flatMap((c) => (c._tag === 'svg' ? [c] : svgComponents(c.children)));
}

/** Put the drawings on their components, in place. Returns how many; 0 when the two lists do not match. */
export function placeDrawings(components, drawings) {
  const svgs = svgComponents(components);
  if (svgs.length !== drawings.length) return 0;
  let placed = 0;
  svgs.forEach((c, i) => {
    delete c.children; delete c._text; delete c._runs; delete c._textStyles;   // a <title>, a <text>: in the picture
    const drawing = drawings[i];
    if (!drawing) return;
    const props = Object.fromEntries(Object.entries(c.properties ?? {}).filter(([k]) => !PAINT.test(k)));
    const free = (name) => props[name] === undefined || /^auto$/i.test(props[name]);
    const fixed = (name) => free(name) || /px$/i.test(props[name]);
    if (free('width') && fixed('height')) props.width = `${drawing.width}px`;
    if (free('height') && fixed('width')) props.height = `${drawing.height}px`;
    c.properties = props;
    c._tag = 'img';
    c._attrs = { ...c._attrs, src: drawing.png };
    placed += 1;
  });
  return placed;
}

/** Draw every inline <svg> of a test page and put it into the fixture. Returns a note for the extraction log. */
export async function drawInlineSvgs(fixture, testRel, html) {
  if (!/<svg\b/i.test(html) || svgComponents(fixture.components).length === 0) return '';
  const { getBrowser, runWithBrowserRecovery } = await import('./post-load-extract.mjs');
  const { REF_RENDER_WIDTH, REF_RENDER_MIN_HEIGHT } = await import('./capture-browser-ref.mjs');
  const drawings = await runWithBrowserRecovery(async () => {
    const page = await (await getBrowser()).newPage();
    try {
      await page.setViewport({ width: REF_RENDER_WIDTH, height: REF_RENDER_MIN_HEIGHT, deviceScaleFactor: 1 });
      await page.goto(`file://${encodeURI(join(WPT_DIR, testRel))}`, { waitUntil: 'load', timeout: 30_000 });
      return await page.evaluate(inPageDrawings, SCALE);
    } finally {
      await page.close().catch(() => {});                              // a dead browser cannot close
    }
  });
  if (!Array.isArray(drawings)) return ` [inline svg: not drawn — ${drawings?.reason ?? 'no answer'}]`;
  const placed = placeDrawings(fixture.components, drawings);
  return ` [inline svg: ${placed} of ${drawings.length} drawn]`;
}
