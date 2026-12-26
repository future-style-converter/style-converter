// tools/titan/used-inset-side.test.mjs — wave 58: the inset an over-constrained box obeys.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { delivered, skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { obeyedInsets } from './used-inset-side.mjs';

after(() => closePostLoadBrowser());
const M = { 'margin-left': '0px', 'margin-right': '0px', 'margin-top': '0px', 'margin-bottom': '0px' };

test('insets: the leading one unless the place proves the trailing one', () => {
  const styles = { ...M, left: '10px', right: '20px', top: '10px', bottom: '80px' };
  const at = (left, top) => ({ left, top, width: 10, height: 10, cbWidth: 100, cbHeight: 100 });
  assert.deepEqual(obeyedInsets(styles, at(10, 10)), { x: 'left', y: 'top' });
  assert.deepEqual(obeyedInsets(styles, at(70, 10)), { x: 'right', y: 'top' });
  assert.deepEqual(obeyedInsets(styles, at(50, 50)), { x: 'left', y: 'top' }, 'neither fits: nothing is claimed');
  assert.deepEqual(obeyedInsets(styles, null), { x: 'left', y: 'top' });
  assert.deepEqual(obeyedInsets({ ...styles, right: 'auto' }, at(70, 10)), { x: 'left', y: 'top' });
});

const DIR = 'css/css-writing-modes/dynamic-offset';
for (const [name, kept, dropped] of [
  ['rtl-002', { right: '20px' }, 'left'], ['vrl-002', { right: '20px' }, 'left'], ['vrl-rtl-002', { bottom: '80px' }, 'top'],
]) {
  test(`corpus: ${name} drops ${dropped}`, skipLive(`${DIR}-${name}.html`), async () => {
    const { all } = await delivered(`${DIR}-${name}.html`);
    const square = all.find((c) => c.properties['background-color'] === 'rgb(255, 0, 255)');
    for (const [k, v] of Object.entries(kept)) assert.equal(square.properties[k], v);
    assert.equal(square.properties[dropped], undefined);
  });
}

const GRID = 'css/css-anchor-position/anchor-position-grid-002.html';
test('corpus: a box in a grid area keeps its leading insets', skipLive(GRID), async () => {
  const { all } = await delivered(GRID);
  for (const c of all.filter((x) => x.properties.position === 'absolute')) assert.ok(c.properties.left && c.properties.top);
});
