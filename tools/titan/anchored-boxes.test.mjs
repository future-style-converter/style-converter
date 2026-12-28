// tools/titan/anchored-boxes.test.mjs — a box on an anchor goes out with the place Chrome gave it.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { placeAnchoredBox, placesByAnchor } from './anchored-boxes.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

test('the px replace everything that placed the box', () => {
  const css = '.tip { position: absolute; position-area: bottom; position-anchor: --b; margin: 2px; width: 44px; height: 20px; background: red }';
  const anchored = new Map([['0/1', { top: '84px', left: '94px', width: '44px', height: '20px', hidden: false }]]);
  const c = buildComponents('<body><div><i class="a">A</i><div class="tip">Tip</div></div></body>', parseCss(css), 't', { css, anchored }).components;
  const tip = Object.values(c.t__0.children).at(-1);
  assert.deepEqual(tip.properties, { position: 'absolute', background: 'red', top: '84px', left: '94px', width: '44px', height: '20px' });
});

test('a box that must not reach out of its area is not drawn, and a page without anchors asks nothing', () => {
  const props = { 'position-visibility': 'no-overflow' };
  placeAnchoredBox(props, { top: '1px', left: '1px', width: '1px', height: '1px', hidden: true });
  assert.equal(props.visibility, 'hidden');
  assert.equal(placesByAnchor('a { anchor-name: --x; top: 1px }'), false);
  assert.equal(placesByAnchor('a { top: anchor(bottom) }'), true);
});

test('a box as large as its text goes out without a size, unless the author wrote one', () => {
  const answer = { top: '4px', left: '150px', width: '64px', height: '16px', fits: true, hidden: false };
  const placed = (props, a = answer) => { placeAnchoredBox(props, a); return props; };
  assert.deepEqual(placed({ left: 'anchor(right, 150px)', top: 'anchor(top, 4px)', width: 'auto' }), { top: '4px', left: '150px' });
  assert.equal(placed({ width: '64px' }).width, '64px');
  assert.equal(placed({ left: 'anchor(left)' }, { ...answer, fits: false }).width, '64px');
});
