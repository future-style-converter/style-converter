// tools/titan/selector-attributes.test.mjs — attribute selectors in the static
// matcher (wave 58 L17). The rules are the corpus's own, quoted.
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, countUnsupportedRules, parseCss, selectorMatches, splitSelectorChain } from './extract-fixture.mjs';
import { attributeSelectorMatches, readAttributeSelector } from './selector-attributes.mjs';

const hit = (sel, attrs) => attributeSelectorMatches(readAttributeSelector(sel, 0), attrs);

test('input-range-zero-inline-size: the rule reaches the wire', () => {
  const css = 'input[type=range] { visibility: hidden; inline-size: 0; margin: 0; }';
  const { components } = buildComponents('<body><div><input type="range"><input type="text"></div></body>', parseCss(css), 't');
  const [range, text] = Object.values(components.t__0.children);
  assert.deepEqual(range.properties, { visibility: 'hidden', 'inline-size': '0', margin: '0' });
  assert.deepEqual(text.properties, {});
});

test('the operators of Selectors-4 §6', () => {
  assert.equal(hit('[hidden]', { hidden: '' }), true);
  assert.equal(hit('[hidden]', {}), false);
  assert.equal(hit('[class="foo"]', { class: 'foo' }), true);
  assert.equal(hit('[class="foo"]', { class: 'foo bar' }), false);
  assert.equal(hit('[class~=foo]', { class: 'bar foo' }), true);
  assert.equal(hit("[lang|='en']", { lang: 'en-GB' }), true);
  assert.equal(hit('[lang|=en]', { lang: 'eng' }), false);
  assert.equal(hit('[class^=t]', { class: 'target' }), true);
  assert.equal(hit('[id$=t]', { id: 'target' }), true);
  assert.equal(hit('[id*=rge]', { id: 'target' }), true);
  // An empty value matches nothing with these three.
  for (const op of ['^=', '$=', '*=']) assert.equal(hit(`[id${op}""]`, { id: 'x' }), false, op);
});

test('case: the type attribute folds, others only with the i flag', () => {
  assert.equal(hit('[type=RANGE]', { type: 'range' }), true);
  assert.equal(hit('[type=RANGE s]', { type: 'range' }), false);
  assert.equal(hit('[data-x="A"]', { 'data-x': 'a' }), false);
  assert.equal(hit('[data-x="A" i]', { 'data-x': 'a' }), true);
  assert.equal(hit('[DATA-X]', { 'data-x': '' }), true);
});

test('what cannot be decided still drops the rule', () => {
  for (const sel of ['[a', '[a="b', '[a=1]', '[ns|a]', '[a="\\41 "]', '[]']) assert.equal(readAttributeSelector(sel, 0), null, sel);
  assert.equal(selectorMatches('p[a=1]', 'p', { a: '1' }), false);
});

test('nth-child-of-attr: inside :nth-child(… of S), and spaces in a value do not split the chain', () => {
  const pos = (k) => ({ isRoot: false, sibIndex: k, sibCount: 3, sibTypeIndex: k, sibTypeCount: 3,
    siblings: [{ tag: 'p', attrs: { attr: 'yes' } }, { tag: 'p', attrs: {} }, { tag: 'p', attrs: { attr: 'yes' } }] });
  const sel = 'p:nth-child(even of [attr="yes"])';
  assert.equal(selectorMatches(sel, 'p', { attr: 'yes' }, null, pos(2)), true);
  assert.equal(selectorMatches(sel, 'p', { attr: 'yes' }, null, pos(0)), false);
  assert.deepEqual(splitSelectorChain('a[title="x > y"] b').compounds, ['a[title="x > y"]', 'b']);
});

test('a sheet that selects on attributes still asks the live page', () => {
  assert.equal(countUnsupportedRules(parseCss('[class="foo"] { color: green } p { color: red }')), 1);
});
