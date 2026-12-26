// tools/titan/all-inherit-display.test.mjs — wave 58 lane L30.
//
// The first tree is the fixture the extractor writes for css-cascade/
// all-prop-002 (the span and its two divs). SEEN FAILING with inheritDisplays
// returning early: the divs carry no display.

import test from 'node:test';
import assert from 'node:assert/strict';
import { inheritDisplays } from './all-inherit-display.mjs';

const div = (n) => ({ properties: { all: 'inherit' }, children: {
  [`${n}__0`]: { properties: { display: 'inline-block', width: '50px', height: '100px', 'background-color': 'red' } } } });

test('all-prop-002: the divs of a span become inline', () => {
  const fixture = { components: { s: { properties: {}, _tag: 'span', children: { a: div('a'), b: div('b') } } } };
  assert.equal(inheritDisplays(fixture), 2);
  const { a, b } = fixture.components.s.children;
  assert.deepEqual(Object.entries(a.properties), [['all', 'inherit'], ['display', 'inline']]);
  assert.deepEqual(b.properties, a.properties);
  assert.equal(a.children.a__0.properties.display, 'inline-block');   // the grandchild keeps its own
});

test('the author\'s own display wins when it comes after the all', () => {
  const tree = (properties) => ({ components: { f: { properties: { display: 'flex' }, children: { x: { properties } } } } });
  const after = tree({ all: 'inherit', display: 'block' });
  assert.equal(inheritDisplays(after), 0);
  const before = tree({ display: 'block', all: 'inherit' });
  assert.equal(inheritDisplays(before), 1);
  assert.deepEqual(Object.entries(before.components.f.children.x.properties), [['all', 'inherit'], ['display', 'flex']]);
});

test('a block parent and other all keywords change nothing', () => {
  // css-cascade/all-prop-inherit-color: a span in a paragraph.
  const p = { components: { p: { properties: { color: 'red' }, _tag: 'p',
    children: { s: { properties: { all: 'inherit', color: 'green' }, _tag: 'span' } } } } };
  const same = structuredClone(p);
  assert.equal(inheritDisplays(p), 0);
  assert.deepEqual(p, same);
  assert.equal(inheritDisplays({ components: { s: { _tag: 'span', children: { x: { properties: { all: 'initial' } } } } } }), 0);
});
