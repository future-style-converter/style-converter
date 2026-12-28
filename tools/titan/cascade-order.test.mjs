// tools/titan/cascade-order.test.mjs — a shorthand that lost must not stand behind the longhand that won.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { byStrength, overlap } from './cascade-order.mjs';
import { parseCss, propsForElement } from './extract-fixture.mjs';

const bag = (css, attrs = {}) => Object.entries(propsForElement(parseCss(css), 'a', attrs, []).props);

test('a weaker shorthand that comes later goes in front of the longhand it lost to', () => {
  assert.deepEqual(bag('.on { padding-bottom: 4px; color: red } a { padding: 0 12px }', { class: 'on' }),
    [['padding', '0 12px'], ['color', 'red'], ['padding-bottom', '4px']]);
});

test('an important longhand beats a later shorthand, also one in the style attribute', () => {
  assert.deepEqual(bag('a { padding-left: 20px !important }', { style: 'padding: 32px' }),
    [['padding', '32px'], ['padding-left', '20px']]);
});

test('a shorthand declared twice in one block resets what stood between', () => {
  assert.deepEqual(bag('a { padding: 0; padding-left: 1px; padding: 2px }'), [['padding-left', '1px'], ['padding', '2px']]);
});

test('nothing moves when nothing overlaps wrongly', () => {
  assert.deepEqual(bag('a { padding: 0; margin: 1px; padding-left: 2px } a { margin: 3px }'),
    [['padding', '0'], ['margin', '3px'], ['padding-left', '2px']]);
  assert.ok(overlap('border-top', 'border-color') && overlap('font', 'line-height') && !overlap('flex', 'flex-wrap'));
  const keys = ['margin', 'margin-top'];
  assert.equal(byStrength(keys, () => false), keys);
});

test('a side by its flow name against the same side by its own name (wave 60)', () => {
  // `.on { margin-left: 40px }` is the stronger rule, `div { margin-inline-start: 5px }` the later one.
  assert.deepEqual(bag('.on { margin-left: 40px } a { margin-inline-start: 5px }', { class: 'on' }),
    [['margin-inline-start', '5px'], ['margin-left', '40px']]);
  assert.ok(overlap('inline-size', 'width') && overlap('margin-inline', 'margin-left') && !overlap('margin-top', 'margin-left'));
});
