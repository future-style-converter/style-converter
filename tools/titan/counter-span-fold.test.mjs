// tools/titan/counter-span-fold.test.mjs — wave 56, lane L4 U2 pins.

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { foldCounterSpans } from './counter-span-fold.mjs';
import { extractFixture } from './extract-fixture.mjs';

const LISTS_DIR = fileURLToPath(new URL('../wpt/css/css-lists/', import.meta.url));

/** The extractor's own shape for `<span>` + `::before { content: counter(c) }`
 *  after the two content bakes (css-lists/counter-001). */
const span = (text, extra = {}) => ({
  properties: { 'counter-increment': 'c' },
  _pseudo: { before: { properties: { content: `"${text}"` }, _text: text } },
  _tag: 'span', _role: 'ws-after', ...extra,
});
const host = (children, extra = {}) => ({ h: { properties: { 'counter-reset': 'c' }, children, ...extra } });

test('a row of counter spans becomes one line of text on the parent', () => {
  const tree = host({ a: span('01'), b: span('02'), c: span('03') });
  assert.equal(foldCounterSpans(tree), 1);
  assert.deepEqual(tree.h, { properties: { 'counter-reset': 'c' }, _text: '01 02 03' });
});

test('spans written without whitespace between them join without a space', () => {
  const tree = host({ a: span('1', { _role: undefined }), b: span('2') });
  foldCounterSpans(tree);
  assert.equal(tree.h._text, '12');
});

test('anything that is not a plain counter row stays byte-identical', () => {
  const cases = {
    'a styled span': host({ a: span('1'), b: span('2', { properties: { 'counter-increment': 'c', color: 'red' } }) }),
    'a styled ::before': host({ a: span('1'), b: span('2', { _pseudo: { before: { properties: { content: '"2"', color: 'red' }, _text: '2' } } }) }),
    'a refused content value': host({ a: span('1'), b: span('2', { _pseudo: { before: { properties: { content: 'counter(c)' } } } }) }),
    'a span with attributes': host({ a: span('1'), b: span('2', { _attrs: { lang: 'ar' } }) }),
    'another element': host({ a: span('1'), b: span('2', { _tag: 'div' }) }),
    'a flex container': host({ a: span('1'), b: span('2') }, { properties: { display: 'flex' } }),
    'text beside the spans': host({ a: span('1'), b: span('2') }, { _text: 'x' }),
    'source line breaks that show': host({ a: span('1'), b: span('2') }, { properties: { 'white-space': 'pre' } }),
    'a lone span': host({ a: span('1') }),
  };
  for (const [name, tree] of Object.entries(cases)) {
    const before = JSON.stringify(tree);
    assert.equal(foldCounterSpans(tree), 0, name);
    assert.equal(JSON.stringify(tree), before, name);
  }
  // `white-space` inherits, so a declaration further up refuses as well.
  const nested = { r: { properties: { 'white-space': 'pre-wrap' }, children: host({ a: span('1'), b: span('2') }) } };
  assert.equal(foldCounterSpans(nested), 0);
});

test('corpus: counter-001 … -004 extract as two equal lines of text', async (t) => {
  if (!fs.existsSync(LISTS_DIR)) { t.skip('corpus not present'); return; }
  for (const n of ['001', '002', '003', '004']) {
    const { fixture } = await extractFixture(`css/css-lists/counter-${n}.html`);
    const lines = Object.values(fixture.components).filter((c) => c._tag !== 'p' && c._text?.length > 1);
    // The test's own claim: the generated line and the written line look the same.
    assert.equal(lines.length, 2, n);
    assert.equal(lines[0]._text, lines[1]._text, n);
    assert.ok(lines.every((c) => c.children === undefined), n);
  }
});
