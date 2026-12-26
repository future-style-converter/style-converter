// tools/titan/vt-over-page.test.mjs — wave 58: transitions that leave the page in place, and pages that move the mouse.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { PNG } from 'pngjs';
import { delivered, everyComponent, skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { closeViewTransitionBakeBrowser, viewTransitionBakeFixture, VT_PAINT_EPSILON } from './view-transition-bake.mjs';
import { boxesOverPage } from './vt-over-page.mjs';
import { performPointerStep, usesPointerActions } from './pointer-actions-shim.mjs';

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

test('pointer: known steps reach the mouse, an unknown one fails the page', async () => {
  const seen = [];
  const mouse = { move: (x, y) => seen.push(['move', x, y]), down: () => seen.push(['down']), up: () => seen.push(['up']) };
  await performPointerStep(mouse, 'pointerMove', 10, 20);
  await performPointerStep(mouse, 'pointerDown', 0, 0);
  assert.deepEqual(seen, [['move', 10, 20], ['down']]);
  await assert.rejects(performPointerStep(mouse, 'unsupported keyDown', 0, 0), /keyDown/);
  assert.equal(usesPointerActions('new test_driver.Actions()'), true);
  assert.equal(usesPointerActions('<script src=/resources/testdriver-actions.js>'), false);
});

test('over the page: refusals are named', async () => {
  const g = (o) => ({ name: 'a', documentIndex: 1, old: {}, new: { on: true }, ...o });
  const run = (groups) => boxesOverPage({
    walk: { groups, viewTransitionBackground: null, scb: { width: 20, height: 20 } }, shoot: async () => shots(2, 3, 4, 5),
    tolerances: { paintEpsilon: VT_PAINT_EPSILON, colourTolerance: 2 },
    rules: { groupExists: () => true, leafPainted: (_, leaf) => !!leaf.on, leafOpacity: () => 0.5 },
  });
  assert.deepEqual((await run([g()])).boxes, [{ x: 2, y: 3, w: 4, h: 5, color: 'rgba(0, 0, 255, 0.5)' }]);
  assert.match((await run([g({ old: { on: true } })])).refusal, /both leaves/);
  assert.match((await run([g(), g({ name: 'b', documentIndex: -1 })])).refusal, /document position/);
});

const VT = 'css/css-view-transitions';
/** The visible boxes of a test after both passes, as `[colour, left, top]`. */
async function seen(name) {
  const rel = `${VT}/${name}.html`;
  const { fixture } = await delivered(rel);
  await viewTransitionBakeFixture(fixture, rel);
  return everyComponent(fixture.components).filter((c) => c.properties.visibility !== 'hidden' && /^rgb\(/.test(c.properties['background-color'] ?? ''))
    .map(({ properties: p }) => [p['background-color'], p.left, p.top]);
}

test('corpus: a snapshot stands over the page and hovering the empty place changes nothing', skipLive(`${VT}/hit-test-unpainted-element.html`), async () => {
  assert.deepEqual(await seen('hit-test-unpainted-element'), [[GREEN, '200px', '0px']]);
});

test('corpus: the unrelated element is hovered, so it is green', skipLive(`${VT}/hit-test-unrelated-element.html`), async () => {
  assert.deepEqual(await seen('hit-test-unrelated-element'), [[GREEN, '200px', '200px'], [BLUE, '200px', '0px']]);
});
