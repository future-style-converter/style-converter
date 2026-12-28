// tools/titan/container-units.test.mjs — half a card is half of the card's width in px.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { settleContainerUnits, usesContainerUnits } from './container-units.mjs';

test('each element takes the units Chrome measured at its own place', () => {
  const css = '.k { width: 50cqw; padding: calc(1cqi + 2px) } .k::before { content: "5cqw"; font-size: 10cqmin }';
  const units = new Map([['0/0', { cqw: 2, cqi: 2, cqmin: 1 }], ['0/0::before', { cqw: 9, cqi: 9, cqmin: 9 }], ['1', { cqw: 3.58, cqi: 3.58 }]]);
  const c = buildComponents('<body><div class="w"><div class="k"></div></div><div class="k"></div></body>', parseCss(css), 't', { css, units }).components;
  const card = Object.values(c.t__0.children)[0];
  assert.deepEqual([card.properties.width, card.properties.padding], ['100px', 'calc(2px + 2px)']);
  assert.deepEqual([card._pseudo.before.properties['font-size'], card._pseudo.before.properties.content], ['90px', '"5cqw"']);
  assert.equal(c.t__1.properties.width, '179px');
});

test('without an answer the unit stays, and a name is no unit', () => {
  const props = { width: '50cqw' };
  settleContainerUnits(props, null, new Map(), '0');
  assert.equal(props.width, '50cqw');
  assert.deepEqual(['a { width: 5cqh }', '.x5cqw { top: 0 }', 'a { width: -.5CQI }'].map(usesContainerUnits), [true, false, true]);
});
