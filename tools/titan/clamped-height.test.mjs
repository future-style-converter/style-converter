// Heights measured by a browser that does not know `line-clamp` (clamped-height.mjs). The components are those of
// css-overflow/line-clamp/block-ellipsis-009 (and -008 for the box around the clamp) as extracted from the source and as
// baked from the live page, cut down to the declarations the rule reads.
import test from 'node:test';
import assert from 'node:assert/strict';
import { dropClampedHeights } from './clamped-height.mjs';

const br = { _tag: 'br', _role: 'line-break', properties: { width: '0px', height: '0px' } };
const authored = () => ({
  a: { properties: { 'line-clamp': '3', color: 'teal' }, _text: 'Line 1 Line 2', children: {
    'a__0': br, 'a__1': { properties: {}, _text: 'Line 3 Line 4', children: { 'a__1__0': br } } } },
});
const baked = () => ({
  a: { properties: { 'line-clamp': '3', color: 'teal', width: '358px', height: '90px', display: 'block' }, children: {
    'a__0': { _tag: 'br', _role: 'line-break', properties: { display: 'inline' } },
    'a__1': { properties: { width: '358px', height: '50px', display: 'block' }, _text: 'Line 4', children: {
      'a__1__0': { _tag: 'span', _text: 'Line 3', properties: { display: 'inline' } } } } } },
});

test('the clamped box and the box inside it lose the height that counts the hidden line', () => {
  const page = baked();
  assert.deepEqual(dropClampedHeights(page, authored()), ['a', 'a__1']);
  assert.equal(page.a.properties.height, undefined);
  assert.equal(page.a.properties.width, '358px');
});

test('a box around the clamp loses it too', () => {
  const page = { o: { properties: { height: '50px', display: 'block' }, children: baked() } };
  assert.deepEqual(dropClampedHeights(page, { o: { properties: {}, children: authored() } }), ['o', 'a', 'a__1']);
});

test('a height the author wrote stays, and so does every height of a page without a clamp', () => {
  const src = authored();
  src.a.properties.height = '90px';
  assert.deepEqual(dropClampedHeights(baked(), src), ['a__1']);
  const free = baked(), plain = authored();
  delete free.a.properties['line-clamp'];
  assert.deepEqual(dropClampedHeights(free, plain), []);
  free.a.properties['line-clamp'] = 'none';
  assert.deepEqual(dropClampedHeights(free, plain), []);
});
