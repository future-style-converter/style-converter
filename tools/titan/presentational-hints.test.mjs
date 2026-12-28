// tools/titan/presentational-hints.test.mjs — layout attributes as declarations below every author rule.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { dimension, legacyColour, presentationalHints, ruleHints } from './presentational-hints.mjs';

const root = (css, html) => buildComponents(`<body>${html}</body>`, parseCss(css), 't').components.t__0;

test('dimensions and colours are read as HTML reads them', () => {
  assert.deepEqual(['60', ' 60px', '50%', '12.5', 'auto', '-3'].map((v) => dimension(v)), ['60px', '60px', '50%', '12.5px', null, null]);
  assert.equal(dimension('0', { zero: false }), null);
  assert.deepEqual(['#1F3D26', '1f3d26', 'red', '#abc', '#12345', '', 'transparent'].map(legacyColour),
    ['#1f3d26', '#1f3d26', 'red', '#abc', '#123450', null, null]);
});

test('a picture takes its attributes, and any author rule beats them', () => {
  assert.deepEqual(root('', '<img src="a.png" width="60" height="40" align="left" hspace="4">').properties,
    { width: '60px', height: '40px', float: 'left', 'margin-left': '4px', 'margin-right': '4px' });
  const p = root('* { height: auto } @layer x { img { width: 9px } }', '<img src="a.png" width="60" height="40">').properties;
  assert.deepEqual(p, { width: '9px', height: 'auto' });
});

test('a mail table: cell, row and centred inner table', () => {
  const table = root('', '<table width="100%"><tr valign="top"><td align="center" bgcolor="#f4f1e4" width="50%">'
    + '<table width="640"><tr><td>x</td></tr></table></td></tr></table>');
  const find = (c, tag) => Object.values(c.children ?? {}).flatMap((k) => [...(k._tag === tag ? [k] : []), ...find(k, tag)]);
  assert.equal(table.properties.width, '100%');
  const cell = find(table, 'td')[0].properties;
  for (const [k, v] of Object.entries({ 'text-align': 'center', 'background-color': '#f4f1e4', width: '50%', 'vertical-align': 'top' })) assert.equal(cell[k], v, k);
  const inner = find(table, 'table')[0].properties;
  assert.deepEqual([inner.width, inner['margin-left'], inner['margin-right']], ['640px', 'auto', 'auto']);
});

test('center, font, lists, rules', () => {
  assert.deepEqual(presentationalHints('center', {}), { display: 'block', 'text-align': 'center' });
  assert.deepEqual(presentationalHints('font', { color: 'red', size: '+1', face: 'Arial' }), { color: 'red', 'font-family': 'Arial', 'font-size': 'large' });
  assert.deepEqual(presentationalHints('ol', { type: 'A' }), { 'list-style-type': 'upper-alpha' });
  assert.deepEqual(ruleHints({ size: '4', width: '50%', align: 'left' }), { height: '2px', width: '50%', 'margin-left': '0', 'margin-right': 'auto' });
  assert.equal(presentationalHints('div', { width: '5' }), null);
});

test('align on a cell centres a table and a block picture in it, not the text of the table', () => {
  // The frame of one of wave 60's ordinary pages: an e-mail built from tables.
  const cell = [{ tag: 'td', attrs: { align: 'center' } }];
  assert.deepEqual(presentationalHints('table', {}, cell), { 'margin-left': 'auto', 'margin-right': 'auto', 'text-align': 'start' });
  assert.deepEqual(presentationalHints('img', { width: '160' }, cell), { width: '160px', 'margin-left': 'auto', 'margin-right': 'auto' });
  assert.equal(presentationalHints('table', {}, [...cell, { tag: 'table', attrs: {} }, { tag: 'td', attrs: {} }]), null);
});

test('wave 60: hidden, a caption below its table, a line in one colour, a width with a plus sign', () => {
  assert.deepEqual(presentationalHints('p', { hidden: '' }), { display: 'none' });
  assert.deepEqual(presentationalHints('caption', { align: 'bottom' }), { 'caption-side': 'bottom' });
  assert.equal(ruleHints({ noshade: '' })['border-top-color'], 'gray');
  assert.equal(presentationalHints('img', { width: '+50' })?.width, undefined);
});
