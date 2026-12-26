// tools/titan/vt-leading-overflow.test.mjs — wave 58: ink above or left of a captured box.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { PNG } from 'pngjs';
import { delivered, everyComponent, skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { closeViewTransitionBakeBrowser, viewTransitionBakeFixture, VT_PAINT_EPSILON } from './view-transition-bake.mjs';
import { cornerOffset, leadingInk } from './vt-leading-overflow.mjs';

after(async () => { await closePostLoadBrowser(); await closeViewTransitionBakeBrowser(); });
const GREEN = 'rgb(0, 128, 0)', BLUE = 'rgb(0, 0, 255)';

/** The composites over black and white of a 20x20 picture with one opaque blue box. */
const shots = (x0, y0, w, h) => [0, 255].map((bg) => {
  const p = new PNG({ width: 20, height: 20 });
  for (let i = 0; i < 400; i++) {
    const [x, y] = [i % 20, Math.floor(i / 20)];
    const inside = x >= x0 && x < x0 + w && y >= y0 && y < y0 + h;
    p.data.set(inside ? [0, 0, 255, 255] : [bg, bg, bg, 255], i * 4);
  }
  return PNG.sync.write(p);
});

test('leading ink: counted above and left of the window, not inside it', () => {
  const win = { width: 5, height: 5, offset: { x: 1, y: 0 } };
  assert.deepEqual(cornerOffset(win, { width: 20, height: 20 }), { x: 16, y: 15 });
  assert.equal(cornerOffset({ ...win, width: 20, height: 20 }, { width: 20, height: 20 }), null);
  assert.equal(leadingInk(...shots(15, 15, 5, 5), win, VT_PAINT_EPSILON), 0);
  assert.equal(leadingInk(...shots(15, 13, 5, 7), win, VT_PAINT_EPSILON), 10);
});

const REL = 'css/css-view-transitions/capture-with-offscreen-child-translated.html';
test('corpus: a child above its captured box is not lost', skipLive(REL), async () => {
  const { fixture } = await delivered(REL);
  await viewTransitionBakeFixture(fixture, REL);
  const [, baked] = Object.entries(fixture.components).find(([name]) => name.endsWith('__vt'));   // the page's own child is not the proof
  const boxes = everyComponent({ baked }).map(({ properties: p }) => [p['background-color'], p.top]);
  assert.ok(boxes.some(([c, top]) => c === GREEN && top === '-100px'), JSON.stringify(boxes));
  assert.ok(boxes.some(([c]) => c === BLUE), JSON.stringify(boxes));
});
