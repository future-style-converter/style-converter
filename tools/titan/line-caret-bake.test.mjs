// tools/titan/line-caret-bake.test.mjs — wave 58: a bar caret as the thin box it looks like.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { delivered, skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { PNG } from 'pngjs';
import { solidDifference } from './line-caret-bake.mjs';

after(() => closePostLoadBrowser());

test('difference: one filled rectangle of one colour, or nothing is claimed', () => {
  const pic = (spots) => {
    const p = new PNG({ width: 6, height: 6 }); p.data.fill(255);
    for (const [x, y, r] of spots) { p.data[(y * 6 + x) * 4] = r; p.data[(y * 6 + x) * 4 + 1] = 0; p.data[(y * 6 + x) * 4 + 2] = 0; }
    return PNG.sync.write(p);
  };
  const blank = pic([]);
  assert.equal(solidDifference(blank, blank), null);
  assert.deepEqual(solidDifference(pic([[2, 1, 9], [2, 2, 9]]), blank), { x: 2, y: 1, w: 1, h: 2, color: 'rgb(9, 0, 0)' });
  assert.equal(solidDifference(pic([[2, 1, 9], [2, 3, 9]]), blank), false, 'a hole');
  assert.equal(solidDifference(pic([[2, 1, 9], [2, 2, 8]]), blank), false, 'two colours');
});

const LINK = 'css/selectors/caret-color-visited-inheritance.html';
test('corpus: the caret of a focused link is an orange line before the word', skipLive(LINK), async () => {
  const { all } = await delivered(LINK);
  const line = all.find((c) => c.properties['background-color'] === 'rgb(255, 165, 0)');
  assert.deepEqual([line.properties.left, line.properties.width], ['0px', '1px']);
});

const TWO = 'css/css-ui/caret-color-bar-shape-text-color.html';
test('corpus: a caret whose two colours Chromium drops is left out', skipLive(TWO), async () => {
  const { outcome, all } = await delivered(TWO);
  assert.equal(outcome.rewritten, undefined);
  assert.equal(all.length, 1);
});
