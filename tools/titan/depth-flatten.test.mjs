// tools/titan/depth-flatten.test.mjs — wave 58: a page seen in perspective after its view transition.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { delivered, skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { closeViewTransitionBakeBrowser, viewTransitionBakeFixture } from './view-transition-bake.mjs';

after(async () => { await closePostLoadBrowser(); await closeViewTransitionBakeBrowser(); });

const REL = 'css/css-view-transitions/element-stops-grouping-after-animation.html';
test('corpus: the square behind the other one is a smaller flat box before it', skipLive(REL), async () => {
  const { fixture } = await delivered(REL);
  await viewTransitionBakeFixture(fixture, REL);
  const [back, front] = Object.values(Object.values(fixture.components)[0].children);
  assert.equal(back.properties['background-color'], 'rgb(0, 128, 0)');
  // Seen from 1000 px, 500 px behind: two thirds of the size, and shifted to the vanishing point.
  const m = back.properties.transform.match(/matrix\((.*)\)/)[1].split(',').map(Number);
  assert.deepEqual(m.map((v) => +v.toFixed(2)), [0.67, 0, 0, 0.67, 43, 78]);
  assert.equal(front.properties['background-color'], 'rgb(0, 0, 255)');
  assert.equal(front.children, undefined);
});
