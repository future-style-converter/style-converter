// tools/titan/bare-button-bake.test.mjs — wave 58: an unstyled button stays one.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { delivered, skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { bareButtonSuppression } from './bare-button-bake.mjs';
import { BOX, FRAME } from './text-field-bake.mjs';

after(() => closePostLoadBrowser());
const bare = { styles: Object.fromEntries([...FRAME, ...BOX].map((n) => [n, `ua-${n}`])) };

test('button: a pristine frame is withheld with its size; an authored or changed one is not', () => {
  const live = { ...bare.styles, width: '108px', height: '21px' };
  const held = bareButtonSuppression('button', live, {}, bare);
  for (const n of [...FRAME, 'width', 'height', 'display']) assert.ok(held.has(n), n);
  assert.ok(!bareButtonSuppression('button', live, { width: '108px' }, bare).has('width'), 'an authored size is written');
  assert.equal(bareButtonSuppression('button', live, { border: 'none' }, bare).size, 0);
  assert.equal(bareButtonSuppression('button', { ...live, 'border-top-width': '9px' }, {}, bare).size, 0);
  assert.equal(bareButtonSuppression('div', live, {}, bare).size, 0);
});

const GAPS = 'css/css-gaps/flex/flex-gap-decorations-023.html';
test('corpus: the plain button of a gap test ships without a border of its own', skipLive(GAPS), async () => {
  const { all } = await delivered(GAPS);
  const names = Object.keys(all.find((c) => c._tag === 'button').properties);
  assert.deepEqual(names.filter((n) => /^(border|padding|background|width|height)/.test(n)), []);
});
