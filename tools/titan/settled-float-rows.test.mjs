// tools/titan/settled-float-rows.test.mjs — six floats in a block three wide
// (wave 58 L17). The numbers are css-anchor-position/anchor-center-overflow-001's,
// as the live pass delivers them.
import test from 'node:test';
import assert from 'node:assert/strict';
import { placeWrappedFloats } from './settled-float-rows.mjs';

const edges = (name, v) => Object.fromEntries(['top', 'right', 'bottom', 'left'].map((s) => [name.replaceAll('*', s), v]));
const float = (over = {}) => ({ properties: { float: 'left', position: 'relative', top: '0px', left: '0px', width: '80px', height: '80px',
  'box-sizing': 'content-box', ...edges('margin-*', '6px'), ...edges('padding-*', '0px'), ...edges('border-*-width', '3px'), ...over } });
const block = (floats, over = {}) => ({ properties: { clear: 'both', display: 'block', position: 'static', width: '358px', height: '0px', ...over },
  children: Object.fromEntries(floats.map((f, i) => [`f${i}`, f])) });
const six = (over) => Array.from({ length: 6 }, () => float(over));
const places = (b) => Object.values(b.children).map(({ properties: p }) => `${p.position} ${p.left} ${p.top}${p.float ? ' float' : ''}`);

test('anchor-center-overflow-001: two rows of three, and the next group below them', () => {
  const page = { a: block(six()), b: block(six()) };
  assert.equal(placeWrappedFloats(page), 2);
  assert.deepEqual(places(page.a), ['absolute 0px 0px', 'absolute 98px 0px', 'absolute 196px 0px',
    'absolute 0px 98px', 'absolute 98px 98px', 'absolute 196px 98px']);
  assert.deepEqual([page.a.properties.height, page.b.properties.height], ['196px', '0px']);
  assert.equal(page.a.properties.position, 'relative');
});

test('what is not this shape stays as it is', () => {
  const same = (page) => { const before = structuredClone(page); assert.equal(placeWrappedFloats(page), 0); assert.deepEqual(page, before); };
  same({ a: block(six().slice(0, 3)) });                                 // one row
  same({ a: block(six()), b: { properties: { display: 'block' } } });    // the follower stands beside the floats
  same({ a: block([...six(), float({ height: '50px' })]) });            // rows of unequal height
  same({ a: block([...six(), float({ width: 'auto' })]) });
  same({ a: block([...six(), { properties: { display: 'block' } }]) });
  same({ a: block(six(), { width: '100%' }) });                          // the page was not read live
});
