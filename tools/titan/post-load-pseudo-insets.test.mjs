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

test('a box stretched between two sides keeps the size the deleted side gave it', () => {
  // CSS 2.1 §10.3.7: left and right set, width auto: the box is as wide as the space between them.
  const wide = { position: 'absolute', top: '10px', height: '20px', left: 'anchor(--a left)', right: 'anchor(--a right)' };
  const at = { top: '10px', left: '30px', width: '120px', height: '20px' };
  assert.deepEqual(withUsedPlace(wide, at), { position: 'absolute', ...at });
  // §10.6.4, the same for the height; the width is the content's own and stays unset.
  assert.deepEqual(withUsedPlace({ position: 'absolute', top: 'anchor(top)', bottom: '0px', left: '30px' }, at),
    { position: 'absolute', top: '10px', left: '30px', height: '20px' });
  // `auto` is no side: nothing was stretched.
  assert.equal('width' in withUsedPlace({ ...wide, right: 'auto' }, at), false);
});

test('everything the runtimes can read stays as written', () => {
  // anchor-name-multicol-003: percentages; the browser harness resolves them.
  assert.equal(withUsedPlace({ position: 'absolute', width: '100%', height: '50%', top: '50%' }, used), null);
  // position-area moves the containing block: insets from its grid cell are no place.
  assert.equal(withUsedPlace({ ...chain, 'position-area': 'bottom right' }, used), null);
  // No positioned box, or an unresolved value.
  assert.equal(withUsedPlace(chain, undefined), null);
  assert.equal(withUsedPlace(chain, { ...used, left: 'auto' }), null);
});

test('position-area: a place measured from the ordinary containing block replaces it', () => {
  // The purple square of anchor-fieldset-001.
  const square = { position: 'absolute', 'position-anchor': 'auto', 'position-area': 'bottom right',
    width: '10px', height: '10px', content: '""', background: 'purple' };
  const at = { top: '45.594px', left: '246px', width: '10px', height: '10px', area: true };
  assert.deepEqual(withUsedPlace(square, at), { position: 'absolute', 'position-anchor': 'auto',
    width: '10px', height: '10px', content: '""', background: 'purple', top: '45.594px', left: '246px' });
  // The mark without the declaration: the two disagree, so nothing is touched.
  assert.equal(withUsedPlace(chain, at), null);
});

test('the bag is rewritten in place, per role', () => {
  const cmp = { _pseudo: { after: { properties: { ...chain } }, before: { properties: { color: 'red' } } } };
  assert.equal(bakePseudoPlaces(cmp, { after: used }), 1);
  assert.equal(cmp._pseudo.after.properties.left, '60px');
  assert.deepEqual(cmp._pseudo.before.properties, { color: 'red' });
  assert.equal(bakePseudoPlaces(cmp, null), 0);
});
