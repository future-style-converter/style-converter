// tools/titan/inline-svg-picture.test.mjs — an <svg> of the page goes on as the picture it draws.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { PNG } from 'pngjs';
import { inPageDrawings, placeDrawings, svgComponents } from './inline-svg-picture.mjs';
import { closePostLoadBrowser, getBrowser } from './post-load-extract.mjs';

const live = { skip: existsSync(join(fileURLToPath(new URL('.', import.meta.url)), '..', 'wpt', 'css/css-pseudo')) ? false : 'no WPT checkout' };
after(() => closePostLoadBrowser());

const page = (css, html) => buildComponents(`<body>${html}</body>`, parseCss(css), 't').components;
const drawing = (width, height) => ({ width, height, png: 'data:image/png;base64,AAAA' });

test('check mark and arrow become images with a size, without shapes inside', () => {
  // The feature list of one of wave 60's ordinary pages.
  const c = page('.tick { width: 16px; stroke: green; margin-right: 8px }',
    '<p><svg class="tick" viewBox="0 0 20 20"><title>yes</title><path d="M4 10l4 4 8-8"/></svg>Export</p><svg width="0" height="0"><symbol id="s"></symbol></svg>');
  assert.equal(svgComponents(c).length, 2);
  assert.equal(placeDrawings(c, [drawing(16, 16), null]), 1);
  const [tick] = Object.values(c.t__0.children);
  assert.deepEqual([tick._tag, tick.children, tick._text, tick._attrs.src], ['img', undefined, undefined, 'data:image/png;base64,AAAA']);
  assert.deepEqual(tick.properties, { width: '16px', 'margin-right': '8px', height: '16px' });
  assert.equal(c.t__1.children, undefined);                    // the sheet of symbols draws nothing
});

test('a width in percent keeps its own ratio, and a page the browser reads differently is left alone', () => {
  const c = page('svg { width: 50% }', '<svg viewBox="0 0 2 1"></svg>');
  assert.equal(placeDrawings(c, []), 0);
  assert.equal(c.t__0._tag, 'svg');
  placeDrawings(c, [drawing(100, 50)]);
  assert.deepEqual(c.t__0.properties, { width: '50%' });
});

test('live: a gradient of another <svg>, an id used twice, and a transform from a rule (wave 60)', live, async () => {
  const page = await (await getBrowser()).newPage();
  try {
    await page.setContent('<style>.turn { transform: translate(10px, 0) }</style>'
      + '<svg width="20" height="20"><linearGradient id="g"><stop stop-color="#00f"/></linearGradient><rect width="20" height="20" fill="#00f"/></svg>'
      + '<svg width="20" height="20"><rect width="20" height="20" fill="url(#g)"/></svg>'
      + '<svg width="20" height="20"><linearGradient id="g"><stop stop-color="#f00"/></linearGradient><rect width="20" height="20" fill="url(#g)"/></svg>'
      + '<svg width="20" height="20"><rect class="turn" width="10" height="20" fill="#0f0"/></svg>');
    const drawn = await page.evaluate(inPageDrawings, 1);
    const at = (n, x) => { const p = PNG.sync.read(Buffer.from(drawn[n].png.split(',')[1], 'base64')); return [...p.data.subarray((10 * p.width + x) * 4, (10 * p.width + x) * 4 + 4)]; };
    assert.deepEqual(at(1, 10), [0, 0, 255, 255]);
    assert.deepEqual(at(2, 10), [0, 0, 255, 255]);               // the first element of the page with that id
    assert.deepEqual([at(3, 5)[3], at(3, 15)], [0, [0, 255, 0, 255]]);
  } finally { await page.close(); }
});

test('live: a line that does not scale is as wide in the larger drawing (wave 60)', live, async () => {
  const page = await (await getBrowser()).newPage();
  try {
    await page.setContent('<svg width="20" height="20" viewBox="0 0 10 10"><path d="M5 0V10" stroke="#000" stroke-width="4" vector-effect="non-scaling-stroke"/></svg>');
    const [{ png }] = await page.evaluate(inPageDrawings, 3);
    const p = PNG.sync.read(Buffer.from(png.split(',')[1], 'base64'));
    const row = Array.from({ length: p.width }, (_, x) => p.data[(30 * p.width + x) * 4 + 3]);
    assert.equal(row.filter((alpha) => alpha > 200).length, 12);   // 4 px, three drawn for each
  } finally { await page.close(); }
});

test('live: a gradient in a tree that is not laid out paints nothing, a symbol there is drawn (wave 60)', live, async () => {
  const page = await (await getBrowser()).newPage();
  try {
    await page.setContent('<svg style="display:none"><defs><linearGradient id="g"><stop stop-color="#00f"/></linearGradient><symbol id="s"><rect width="20" height="20" fill="#0f0"/></symbol></defs></svg>'
      + '<svg width="20" height="20"><rect width="20" height="20" fill="url(#g)"/></svg><svg width="20" height="20"><use href="#s"/></svg>');
    const drawn = await page.evaluate(inPageDrawings, 1);
    const alpha = (n) => PNG.sync.read(Buffer.from(drawn[n].png.split(',')[1], 'base64')).data[(10 * 20 + 10) * 4 + 3];
    assert.deepEqual([drawn[0], alpha(1), alpha(2)], [null, 0, 255]);
  } finally { await page.close(); }
});
