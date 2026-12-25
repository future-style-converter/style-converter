// Wave 57 L15 U8 — the used place of a generated box that hangs on an anchor.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bakePseudoPlaces, withUsedPlace } from './post-load-pseudo-insets.mjs';

// One of the five boxes of css-anchor-position/anchor-function-chain-pseudo-elements.
const chain = {
  position: 'absolute', left: 'calc(anchor(--box right) + 10px)', 'anchor-name': '--box',
  width: '50px', height: '50px', content: '""', 'background-color': '#99cf99',
};
const used = { top: '0px', left: '60px', width: '50px', height: '50px' };

test('the five boxes of the chain get their used left', () => {
  const lefts = [0, 60, 120, 180, 240].map((x) => withUsedPlace(chain, { ...used, left: `${x}px` }).left);
  assert.deepEqual(lefts, ['0px', '60px', '120px', '180px', '240px']);
  assert.equal(withUsedPlace(chain, used).top, '0px');
});

test('opposite sides go, an unset size stays unset', () => {
  const out = withUsedPlace({ position: 'absolute', right: 'anchor(left)', height: 'anchor-size(height)' },
    { top: '4px', left: '7px', width: '9px', height: '20px' });
  assert.deepEqual(out, { position: 'absolute', height: '20px', top: '4px', left: '7px' });
});

test('everything the runtimes can read stays as written', () => {
  // anchor-name-multicol-003: percentages; the browser harness resolves them.
  assert.equal(withUsedPlace({ position: 'absolute', width: '100%', height: '50%', top: '50%' }, used), null);
  // anchor-fieldset-001: position-area moves the containing block.
  assert.equal(withUsedPlace({ ...chain, 'position-area': 'bottom right' }, used), null);
  // No positioned box, or an unresolved value.
  assert.equal(withUsedPlace(chain, undefined), null);
  assert.equal(withUsedPlace(chain, { ...used, left: 'auto' }), null);
});

test('the bag is rewritten in place, per role', () => {
  const cmp = { _pseudo: { after: { properties: { ...chain } }, before: { properties: { color: 'red' } } } };
  assert.equal(bakePseudoPlaces(cmp, { after: used }), 1);
  assert.equal(cmp._pseudo.after.properties.left, '60px');
  assert.deepEqual(cmp._pseudo.before.properties, { color: 'red' });
  assert.equal(bakePseudoPlaces(cmp, null), 0);
});
