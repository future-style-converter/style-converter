// capture-canvas-place.test.mjs — a composed page's canvas stands on a whole pixel, in its reference's window (wave 60).

import assert from 'node:assert/strict';
import { after, test } from 'node:test';

import { captureWindow, inPageCanvasesOnWholePixels } from '../../apps/web-harness/capture-canvas-place.mjs';
import { REF_RENDER_MIN_HEIGHT, REF_RENDER_WIDTH } from './capture-browser-ref.mjs';
import { closePostLoadBrowser, getBrowser } from './post-load-extract.mjs';

after(() => closePostLoadBrowser());

test('a composed page is laid out in the window of its reference, a single component in the phones\'', () => {
  assert.deepEqual(captureWindow(390, true), { width: REF_RENDER_WIDTH, height: REF_RENDER_MIN_HEIGHT, deviceScaleFactor: 1 });
  assert.deepEqual(captureWindow(390, false), { width: 390, height: 844, deviceScaleFactor: 1 });
  // CAPTURE_WIDTH still sets the canvas, the window follows it.
  assert.equal(captureWindow(600, true).width, 568);
});

test('a canvas of a broken height does not put the next ones between two pixels', async () => {
  const page = await (await getBrowser()).newPage();
  try {
    await page.setViewport(captureWindow(390, true));
    // 1831.75 and 600.40625: the heights of a form of forty rows of 1.2 line height, and of a page of 13px text.
    await page.setContent('<body style="margin:0"><div style="display:flex;flex-direction:column;gap:8px">' + [1831.75, 600.40625, 600, 700.5]
      .map((h) => `<div data-capture-canvas style="height:${h}px;flex:none"></div>`).join('') + '</div></body>');
    const tops = () => page.$$eval('[data-capture-canvas]', (all) => all.map((c) => c.getBoundingClientRect().top + window.scrollY));
    assert.ok((await tops()).slice(1).every((y) => y % 1 !== 0), 'the page as it was stacks them between pixels');
    assert.equal(await page.evaluate(inPageCanvasesOnWholePixels), 2, 'the second and the third are 0.25 and 0.59 off');
    const placed = await tops();
    assert.ok(placed.every((y) => Math.abs(y - Math.round(y)) < 0.001), String(placed));
    assert.equal(await page.evaluate(inPageCanvasesOnWholePixels), 0, 'and a second look moves nothing');
  } finally {
    await page.close();
  }
});
