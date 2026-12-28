// tools/titan/body-box.test.mjs — a sheet of paper on a coloured page keeps both colours.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const read = (css) => buildComponents('<body><p>text</p></body>', parseCss(css), 't').components;

test('html paints the canvas, body is a box that holds the content', () => {
  const c = read('html { background: #dde } body { background: #fff; max-width: 300px; margin: 0 auto; color: #222 }');
  assert.deepEqual(Object.keys(c), ['t__body', 't__body_cell']);
  assert.equal(c.t__body.properties.background, '#dde');
  assert.equal(c.t__body_cell.properties.background, '#fff');
  assert.equal(c.t__body_cell.properties['max-width'], '300px');
  assert.deepEqual(Object.keys(c.t__body_cell.children), ['t__0']);
});

test('one colour, or the same one twice, needs one box', () => {
  assert.equal(read('body { background: #fff; margin: 0 }').t__body_cell, undefined);
  assert.equal(read('html, body { background-color: white; margin: 0 }').t__body_cell, undefined);
  assert.equal(read('html { background: none } body { background: #fff }').t__body_cell, undefined);
});
