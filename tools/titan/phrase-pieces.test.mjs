// tools/titan/phrase-pieces.test.mjs — bold and slanted words beside a box, on a page that is turned round.
// The markup is that of two of wave 60's ordinary pages: the contact box of a Hebrew library, and a line of a manual.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { settleTextStyles } from './phrase-styles.mjs';

const read = (html, css = '.k { color: red }') => {
  const { components } = buildComponents(`<body>${html}</body>`, parseCss(css), 't');
  settleTextStyles(components);
  return components.t__0;
};
const line = (c) => (c._runs ?? Object.keys(c.children).map((child) => ({ child })))
  .map((r) => r.text ?? `<${c.children[r.child]._tag}>${c.children[r.child]._text}`);

test('the label in front of a number is bold, with the space behind it', () => {
  const p = read('<p dir="rtl"><strong>טלפון:</strong> <span dir="ltr" class="k">00-555-0177</span></p>');
  assert.deepEqual(line(p), ['<strong>טלפון:', '<span>00-555-0177']);
  assert.equal(Object.values(p.children)[0]._role, 'ws-after');
  assert.equal(p._text, undefined);
});

test('phrases in the pieces between two boxes, one of them set in another family', () => {
  const p = read('<style>.x { direction: rtl }</style><p>Read <a class="k">the</a>, run <b>with admin rights</b> <code>x</code> <i>now</i> ok</p>',
    '.x { direction: rtl } .k { color: red }');
  assert.deepEqual(line(p), ['Read ', '<a>the', ', run ', '<b>with admin rights', ' ', '<code>x', ' ', '<i>now', ' ok']);
  assert.deepEqual(Object.keys(p.children), p._runs.flatMap((r) => r.child ?? []), 'the phones ask for reading order');
  assert.equal(p._text, 'Read , run    ok');
});

test('a sentence with an Arabic word keeps its <code>, and its ranges when it has none', () => {
  assert.deepEqual(line(read('<p>مرحبا <b>Q:</b> <code>c</code> b</p>')), ['مرحبا ', '<b>Q:', ' ', '<code>c', ' b']);
  assert.deepEqual(read('<p>مرحبا <b>Q:</b> b</p>')._textStyles, [{ start: 6, end: 8, fontWeight: 'bolder' }]);
});

test('a text another pass wrote keeps no phrase, and nothing is said twice', () => {
  const { components } = buildComponents('<body><p>مرحبا <code>c</code></p></body>', [], 't');
  components.t__0._text = `1. ${components.t__0._text}`;
  settleTextStyles(components);
  assert.equal(components.t__0._runs, undefined);
  assert.equal(components.t__0.children, undefined);
});
