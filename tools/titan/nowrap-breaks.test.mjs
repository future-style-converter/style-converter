// Tests for nowrap-breaks.mjs and for a closed dialog the author shows. Run: node --test tools/titan/nowrap-breaks.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { breakInNowrap } from './nowrap-breaks.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const of = (html, css) => buildComponents(html, parseCss(css), 't').components;

test('a <wbr> breaks a text that does not wrap, its spaces do not', () => {
  // The <wbr> is a zero-width space by then (word-breaks.mjs).
  const p = of('<body><p>long name\u200Bsecond part</p></body>', 'p { white-space: nowrap }').t__0;
  assert.equal(p._text, 'long\u00A0name\u200Bsecond\u00A0part');
  assert.equal(p.properties['white-space'], 'normal');
});

test('a text with another place to break, or one that wraps anyway, is left alone', () => {
  for (const [text, mode] of [['a-b\u200Bc', 'nowrap'], ['\u6F22\u200B\u5B57', 'nowrap'], ['a b\u200Bc', 'normal'], ['a b', 'nowrap']]) {
    const page = { x: { _text: text, properties: { 'white-space': mode } } };
    breakInNowrap(page);
    assert.deepEqual(page, { x: { _text: text, properties: { 'white-space': mode } } });
  }
});

test('a closed dialog that the author shows is as wide as its content', () => {
  const shown = of('<body><dialog>a</dialog></body>', 'dialog { display: block; position: static }').t__0.properties;
  assert.deepEqual([shown.display, shown.position, shown.width], ['block', 'static', 'fit-content']);
  assert.equal(of('<body><dialog>a</dialog></body>', '').t__0?.properties.display ?? 'none', 'none');
});
