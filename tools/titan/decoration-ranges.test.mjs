// Wave 57 (lane L3, U3) — pins for decoration-ranges.mjs, on the markup and
// styles of css-text-decor/text-decoration-inset-*, copied from the tests.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import {
  countElements, decorationModifiers, elementRanges, insetOf, ownInsetEntries, wireEntries,
} from './decoration-ranges.mjs';

import { dropFinalBreaks } from './white-space-modes.mjs';

const plain = (s) => s; // no character references in these fragments

// The heading of a `<div><h1>…</h1></div>` page.
const heading = (html, css) =>
  buildComponents(`<body><div><h1>\n    ${html}\n  </h1></div></body>`, parseCss(css), 'p')
    .components['p__0'].children['p__0__0'];

test('inset-001: the line covers "brown" and nothing else', () => {
  const h1 = heading('the quick <u>brown</u> fox',
    'u { text-decoration-color: black; text-decoration-inset: 10px -10px; }');
  assert.deepEqual(h1._decorations,
    [{ line: 'underline', color: 'black', start: 10, end: 15, inset: '10px -10px' }]);
  assert.equal(h1._text.slice(10, 15), 'brown');
});

test('inset-009: two nested underlines, only the inner one has an offset', () => {
  const h1 = heading('the <u class="a">ultra-<u class="b">quick</u> brown</u> fox',
    '.a { text-decoration-color: black; text-decoration-inset: 0.25em }' +
    '.b { text-decoration-color: green; text-decoration-inset: -0.5em; text-underline-offset: 10px }');
  assert.deepEqual(h1._decorations, [
    { line: 'underline', color: 'black', start: 4, end: 21, inset: '0.25em', offset: 'auto' },
    { line: 'underline', color: 'green', start: 10, end: 15, inset: '-0.5em', offset: '10px' },
  ]);
  assert.equal(h1._text.slice(4, 21), 'ultra-quick brown');
  assert.equal(h1._text.slice(10, 15), 'quick');
});

test('inset-005: a <u> that keeps its sup and sub carries its inset itself', () => {
  const h1 = heading('the <u>ultra-<sup>quick</sup> b<sub>row</sub>n</u> fox',
    'u { text-decoration-color: black; text-decoration-inset: -0.25em; }');
  const u = h1.children[Object.keys(h1.children)[0]];
  assert.equal(u._tag, 'u');
  // No range: the line covers the whole element.
  assert.deepEqual(u._decorations, [{ line: 'underline', color: 'black', inset: '-0.25em' }]);
  // Without an inset the element keeps the form it always had.
  const bare = heading('the <u>ultra-<sup>quick</sup></u> fox', 'u { text-decoration-color: black; }');
  assert.equal(bare.children[Object.keys(bare.children)[0]]._decorations, undefined);
});

test('an element without text draws no line and leaves no trace', () => {
  // The markup of the wave-57 review: the entry was { start: 0, end: 0 }, which the schema refuses.
  const div = (html, css = '') => buildComponents(`<body><div>${html}</div></body>`, parseCss(css), 'e').components['e__0'];
  assert.deepEqual(div('<u></u>abc <u>d</u>')._decorations, [{ line: 'underline', start: 4, end: 5 }]);
  // At the end, or around white space that collapses away, it is just as empty.
  assert.deepEqual(div('<u>d</u> abc<u></u>')._decorations, [{ line: 'underline', start: 0, end: 1 }]);
  assert.deepEqual(div('<u>d</u> <u> </u>abc')._decorations, [{ line: 'underline', start: 0, end: 1 }]);
  // Alone it leaves no list. Its line must then not be on the flat bag either, or the runtimes draw it under "abc".
  const alone = div('<u class="a"></u>abc', '.a { text-decoration: underline red }');
  assert.equal(alone._text, 'abc');
  assert.equal(alone._decorations, undefined);
  assert.deepEqual(Object.keys(alone.properties).filter((k) => /decoration/.test(k)), []);
});

test('three levels: ranges of an already collapsed chain move with its place', () => {
  // The inner <span> collapses first, inside the <p>, then into the <div>.
  const css = '#a { text-decoration: underline } #b { text-decoration: overline } #c { text-decoration: line-through }';
  const c = buildComponents(
    '<body><div>one <span id="a">two <span id="b">three <span id="c">four</span></span> five</span> six</div></body>',
    parseCss(css), 'n').components['n__0'];
  assert.equal(c._text, 'one two three four five six');
  assert.deepEqual(c._decorations.map((d) => [d.line, c._text.slice(d.start, d.end)]), [
    ['underline', 'two three four five'], ['overline', 'three four'], ['line-through', 'four'],
  ]);
});

test('elementRanges: white space stays with the element that wrote it', () => {
  const r = (html, text) => elementRanges(html, text, false, plain)?.map(({ start, end }) => text.slice(start, end));
  assert.deepEqual(r('\n a <u>b</u> c \n', 'a b c'), ['b']);
  assert.deepEqual(r('a<u> b </u> c', 'a b c'), [' b ']);
  // A leading space of the run belongs to nobody; so does a trailing one.
  assert.deepEqual(r('<u> a</u> b <u>c </u>', 'a b c'), ['a', 'c']);
  assert.deepEqual(r('a <!-- <u> --><s>b</s>', 'a b'), ['b']);
  // Markup that does not nest, or a text it does not explain: no answer.
  assert.equal(elementRanges('a <u>b', 'a b', false, plain), null);
  assert.equal(elementRanges('a</u> b', 'a b', false, plain), null);
  assert.equal(elementRanges('a <u>b</u>', 'something else', false, plain), null);
  // Preserved white space is counted as written.
  assert.deepEqual(elementRanges(' a  <u>b</u>', ' a  b', true, plain), [{ start: 4, end: 5 }]);
});

test('pre-line: breaks stay, spaces around them go, across tags too (review, wave 58)', () => {
  const r = (html, text) => elementRanges(html, text, 'pre-line', plain)?.map(({ start, end }) => text.slice(start, end));
  assert.deepEqual(r('\n    foo   <strong>bar</strong>\n  baz', '\nfoo bar\nbaz'), ['bar']);
  assert.deepEqual(r('a <b>b </b>\r\n c ', 'a b\nc'), ['b']);
  assert.deepEqual(r('a<b> </b>\n<i>\t c</i>', 'a\nc'), ['', 'c']);
  // The decorated run and the bold word, as the page reader writes them.
  const page = (html) => buildComponents(`<body>${html}</body>`, parseCss(''), 'w').components['w__0'];
  const run = page('<div style="white-space:pre-line; text-decoration:underline">\n    foo <span style="text-decoration:overline">bar</span>\n  </div>');
  assert.equal(run._text, '\nfoo bar\n');
  assert.deepEqual(run._decorations, [{ line: 'underline' }, { line: 'overline', start: 5, end: 8 }]);
  // The break that ends the block goes later; a range must not stand past the text then.
  const last = page('<div style="white-space:pre-line">a <b>c\n</b></div>');
  assert.equal(dropFinalBreaks({ last }), 1);
  assert.deepEqual([last._text, last._textStyles], ['a c', { of: 'a c', ranges: [{ start: 2, end: 3, fontWeight: 'bolder' }] }]);
  const bold = page('<div style="white-space:pre-line">\n    foo   <strong>bar</strong>\n  baz</div>');
  assert.equal(bold._text, '\nfoo bar\nbaz');
  assert.ok(JSON.stringify(bold._textStyles).includes('"start":5,"end":8,"fontWeight":"bolder"'));
});

test('offsets count UTF-16 units and decoded references', () => {
  const c = buildComponents('<body><div>&amp;\u{1F600} <u>x</u></div></body>', parseCss('u { text-decoration-color: red }'), 'u')
    .components['u__0'];
  assert.deepEqual(c._decorations, [{ line: 'underline', color: 'red', start: 4, end: 5 }]);
});

test('insetOf keeps the author spelling and drops what trims nothing', () => {
  assert.equal(insetOf('10px  -10PX'), '10px -10px');
  assert.equal(insetOf('auto'), 'auto');
  assert.equal(insetOf('calc(1px + 2px) 0'), 'calc(1px + 2px) 0');
  for (const v of [undefined, '', '0', '0px 0', '0.0em', '1px 2px 3px']) assert.equal(insetOf(v), null, v);
});

test('decorationModifiers: a shorthand resets style and thickness, not the offset', () => {
  assert.deepEqual(decorationModifiers({ 'text-decoration': '3px blue overline' }),
    { style: 'solid', thickness: '3px', offset: null, inset: null });
  assert.deepEqual(decorationModifiers({ 'text-decoration': 'underline WAVY', 'text-decoration-thickness': 'from-font' }),
    { style: 'wavy', thickness: 'from-font', offset: null, inset: null });
  assert.deepEqual(decorationModifiers({ 'text-underline-offset': '20px' }),
    { style: null, thickness: null, offset: '20px', inset: null });
});

test('wireEntries writes a modifier for every line, or for none', () => {
  const box = (line, more) => ({ line, color: null, start: 0, end: 4, inset: null, offset: null, thickness: null, style: null, ...more });
  // Equal to the flat bag: nothing to add.
  assert.deepEqual(wireEntries([box('underline', { offset: '5px', style: 'solid' })], 4, { offset: '5px' }), [{ line: 'underline' }]);
  // Two underlines share the flat offset: both are told.
  assert.deepEqual(wireEntries([box('underline', { offset: '5px' }), box('underline', { offset: '5px' }), box('overline')], 4, { offset: '5px' }),
    [{ line: 'underline', offset: '5px' }, { line: 'underline', offset: '5px' }, { line: 'overline' }]);
});

test('countElements and ownInsetEntries', () => {
  assert.equal(countElements('a<u>b<s>c</s></u><!-- <u> -->'), 2);
  assert.equal(ownInsetEntries({ 'text-decoration-inset': '1em' }, { lines: [], color: null }), null);
  assert.deepEqual(ownInsetEntries({ 'text-decoration-inset': '1em', color: 'red' }, { lines: ['underline'], color: null }),
    [{ line: 'underline', color: 'red', inset: '1em' }]);
});
