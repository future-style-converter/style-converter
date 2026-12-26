// tools/titan/nested-rules.test.mjs — style rules inside style rules (wave 58 L17).
import test from 'node:test';
import assert from 'node:assert/strict';
import { parseCss } from './extract-fixture.mjs';
import { nestedSelector, splitNestedRules } from './nested-rules.mjs';

const rules = (css) => parseCss(css).map((r) => [r.selector, r.props]);

test('anchor-fixed-pos-descendant: the generated box is its own rule', () => {
  const css = `p > span {
    position: fixed; pointer-events: none; inset: anchor(--foo inside);
    &::before { content: ""; position: absolute; inset: 0; width: 10px; background-color: pink; }
  }`;
  assert.deepEqual(rules(css), [
    ['p > span', { position: 'fixed', 'pointer-events': 'none', inset: 'anchor(--foo inside)' }],
    ['p > span::before', { content: '""', position: 'absolute', inset: '0', width: '10px', 'background-color': 'pink' }],
  ]);
});

test('lists, depth, a parent without declarations, and declarations after the nested rule', () => {
  assert.deepEqual(rules('.a, .b { .c { color: red } }').map(([s]) => s), ['.a .c', '.b .c']);
  assert.deepEqual(rules('.a { > .b { & + .c { color: red } } }'), [['.a > .b + .c', { color: 'red' }]]);
  assert.deepEqual(rules('.a { .b { color: red } color: green }'), [['.a', { color: 'green' }], ['.a .b', { color: 'red' }]]);
});

test('braces that are not a nested rule', () => {
  assert.deepEqual(splitNestedRules('color: red; --x: { a: b }; top: 0').nested, []);
  assert.deepEqual(rules('.a { content: "{"; color: red }'), [['.a', { content: '"{"', color: 'red' }]]);
  // A nested at-rule is skipped as at the top level; what stands beside it stays.
  assert.deepEqual(rules('.a { color: red; @supports (x: y) { color: blue } top: 0 }'), [['.a', { color: 'red', top: '0' }]]);
});

test('a selector the parent text cannot stand for is refused', () => {
  assert.equal(nestedSelector('&div', '.a'), null);
  assert.equal(nestedSelector('.x &', '.a .b'), null);        // `.x :is(.a .b)` is wider than `.x .a .b`
  assert.equal(nestedSelector('.x &', '.a'), '.x .a');
  assert.equal(nestedSelector('span', '.a::before'), null);
});
