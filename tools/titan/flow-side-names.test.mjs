// tools/titan/flow-side-names.test.mjs — the margin in front of a right-to-left paragraph stays in front of it.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { applyBidiBakePlan } from './bidi-bake.mjs';
import { byStrength } from './cascade-order.mjs';
import { nameSides } from './flow-side-names.mjs';

const named = (props) => { nameSides(props); return Object.entries(props).map(([k, v]) => `${k}: ${v}`); };

test('the inline names of a right-to-left box become its sides, the block names stay', () => {
  assert.deepEqual(named({ margin: '0', 'margin-left': '20px', 'margin-inline-start': '40px', 'padding-block-start': '1px' }),
    ['margin: 0', 'margin-left: 20px', 'margin-right: 40px', 'padding-block-start: 1px']);
  assert.deepEqual(named({ 'border-inline-start': '4px solid red', 'inset-inline-end': '3px', 'border-start-start-radius': '9px', 'margin-inline': '4px calc(1px + 2px)' }),
    ['border-right: 4px solid red', 'left: 3px', 'border-top-right-radius: 9px', 'margin-right: 4px', 'margin-left: calc(1px + 2px)']);
  // Two names of one side: the later one won the cascade.
  assert.deepEqual(named({ 'margin-right': '1px', 'margin-inline-start': '2px' }), ['margin-right: 2px']);
});

test('the bake that takes the direction away names the sides first', () => {
  const fixture = { components: { t__0: { properties: { direction: 'rtl', 'margin-left': '20px', 'margin-inline-start': '40px' }, _text: 'x' } } };
  applyBidiBakePlan(fixture, 't', { roots: [{ path: [0], rtl: true, props: { direction: 'ltr' } }], boxes: [], hides: [], runs: [] });
  assert.deepEqual(fixture.components.t__0.properties, { direction: 'ltr', 'margin-left': '20px', 'margin-right': '40px' });
});

test('a corner by its flow name and by its own name stand in the order of their strength', () => {
  const strong = { 'border-start-start-radius': 2, 'border-top-left-radius': 1 };
  assert.deepEqual(byStrength(['border-start-start-radius', 'color', 'border-top-left-radius'], (a, b) => (strong[a] ?? 0) > (strong[b] ?? 0)),
    ['border-top-left-radius', 'color', 'border-start-start-radius']);
});
