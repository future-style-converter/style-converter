// Wave 56 (lane L16, U6) — the UA heading margin follows the block axis.
// Run: node --test tools/titan/ua-heading-axis.test.mjs

import test from 'node:test';
import assert from 'node:assert/strict';

import { buildComponents, parseCss } from './extract-fixture.mjs';
import { uaHeadingPropsForMode, usedWritingMode } from './ua-heading-axis.mjs';

// The style sheet and body of css-text-decor/text-decoration-inset-012,
// verbatim apart from the prose paragraph (-013 adds `direction: rtl`).
const CSS_012 = `
body { background: white; color: black; }
div { position: relative; width: 10em; height: 20em; writing-mode: vertical-rl; }
h1 { position: absolute; }
u { text-decoration-color: black; text-decoration-inset: 10px -10px; }`;
const HTML_012 = '<body><div>\n  <h1>\n    the quick <u>brown</u> fox\n  </h1>\n</div></body>';

// Build the document and hand back the <h1>'s declarations.
function heading(css, html = HTML_012) {
  const { components } = buildComponents(html, parseCss(css), 'h');
  return components['h__0'].children['h__0__0'].properties;
}

test('inset-012: the h1 in a vertical-rl block carries its margins left and right', () => {
  const p = heading(CSS_012);
  // css-writing-modes-4 §2.1: the block axis of vertical-rl is horizontal.
  assert.equal(p['margin-left'], '21.44px');
  assert.equal(p['margin-right'], '21.44px');
  // Nothing may be left on the inline axis: that is the 21-px drop.
  assert.equal('margin-top' in p, false);
  assert.equal('margin-bottom' in p, false);
  // The rest of the UA heading is not an axis question.
  assert.equal(p['font-size'], '32px');
  assert.equal(p['font-weight'], 'bold');
});

test('the same document in a horizontal mode keeps top and bottom', () => {
  for (const mode of ['horizontal-tb', 'initial']) {
    const p = heading(CSS_012.replace('vertical-rl', mode));
    assert.equal(p['margin-top'], '21.44px');
    assert.equal(p['margin-bottom'], '21.44px');
    assert.equal('margin-left' in p, false);
  }
});

test('the h1\'s own mode beats the inherited one; inherit defers', () => {
  // Own horizontal inside a vertical block: ordinary block margins.
  assert.equal(heading(`${CSS_012} h1 { writing-mode: horizontal-tb }`)['margin-top'], '21.44px');
  // `inherit` decides nothing itself: the vertical ancestor answers.
  assert.equal(heading(`${CSS_012} h1 { writing-mode: inherit }`)['margin-left'], '21.44px');
  // A mode on the body reaches the heading through the root bag.
  const body = heading('body { writing-mode: sideways-lr } u { text-decoration-color: black }');
  assert.equal(body['margin-left'], '21.44px');
});

test('an author margin on a block side of a vertical heading beats the UA one', () => {
  // One side declared: that side is the author's, the other stays the UA's.
  const one = heading(`${CSS_012} h1 { margin-left: 5px }`);
  assert.equal(one['margin-left'], '5px');
  assert.equal(one['margin-right'], '21.44px');
  // Both sides declared: nothing of the UA margin is left.
  const both = heading(`${CSS_012} h1 { margin-left: 5px; margin-right: 0 }`);
  assert.equal(both['margin-left'], '5px');
  assert.equal(both['margin-right'], '0');
  // margin-inline is top / bottom here, so both UA block margins stay.
  const inline = heading(`${CSS_012} h1 { margin-inline-start: 5px }`);
  assert.equal(inline['margin-inline-start'], '5px');
  assert.equal(inline['margin-left'], '21.44px');
  assert.equal(inline['margin-right'], '21.44px');
});

test('usedWritingMode: nearest ancestor wins, initial at the end of the walk', () => {
  // Each fake ancestor carries its own bag in attrs.
  const resolve = (_tag, attrs) => ({ props: attrs });
  const chain = [
    { tag: 'div', attrs: { 'writing-mode': 'vertical-lr' } },
    { tag: 'div', attrs: { 'writing-mode': 'Vertical-RL !important' } },
    { tag: 'div', attrs: {} },
  ];
  assert.equal(usedWritingMode({}, chain, resolve, {}), 'vertical-rl');
  assert.equal(usedWritingMode({}, [], resolve, {}), 'horizontal-tb');
  // A horizontal mode hands the very same bag back.
  const bag = { 'margin-top': '1px' };
  assert.equal(uaHeadingPropsForMode(bag, 'horizontal-tb', {}), bag);
});
