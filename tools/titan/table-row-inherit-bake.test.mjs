// Wave 56 (lane L16, U2) — a table row's inherited declarations reach the cell.
// Run: node --test tools/titan/table-row-inherit-bake.test.mjs

import test from 'node:test';
import assert from 'node:assert/strict';

import { buildComponents, parseCss } from './extract-fixture.mjs';
import { rowInheritedProps, ROW_LINE_HEIGHT_DROPPED_REASON } from './table-row-inherit-bake.mjs';

// css-writing-modes/ch-units-vrl-001 (row) and -002 (row group): the table
// part of the style sheet and the table itself, verbatim.
const css = (selector, orientation) => `
table { font-size: 20px; border-collapse: collapse; border: none; }
td { padding: 0; background: green; height: 5ch; }
${selector} { writing-mode: vertical-rl; text-orientation: ${orientation}; line-height: 5ch; }`;
const HTML = '<body><table><tbody><tr><td>&nbsp;</td></tr></tbody></table></body>';

// Find the only component carrying the cell's background.
function cellOf(components) {
  for (const c of Object.values(components)) {
    if ((c.properties?.['background'] ?? c.properties?.['background-color']) === 'green') return c.properties;
    const inner = cellOf(c.children ?? {});
    if (inner) return inner;
  }
  return null;
}
const build = (cssText) => buildComponents(HTML, parseCss(cssText), 't');
const cell = (cssText) => cellOf(build(cssText).components);

test('ch-units-vrl-001/002/005/006: the cell carries what its row or row group declares', () => {
  for (const [selector, orientation] of [
    ['tr', 'upright'], ['tbody', 'upright'], ['tr', 'sideways'], ['tbody', 'sideways'],
  ]) {
    const p = cell(css(selector, orientation));
    assert.equal(p['writing-mode'], 'vertical-rl', selector);
    assert.equal(p['text-orientation'], orientation, selector);
    assert.equal(p['line-height'], '5ch', selector);
  }
});

test('ch-units-vrl-003: a mode declared on the cell itself is left alone', () => {
  // The -003 style sheet: the row declares nothing.
  const p = cell(`td { background: green; writing-mode: vertical-lr; text-orientation: upright }`);
  assert.equal(p['writing-mode'], 'vertical-lr');
  assert.equal('line-height' in p, false);
  // And a declaring row does not overwrite the cell.
  const both = cell(`${css('tr', 'upright')} td { writing-mode: horizontal-tb }`);
  assert.equal(both['writing-mode'], 'horizontal-tb');
});

test('a font-relative line-height is not moved across a font change', () => {
  // On the cell itself…
  assert.equal('line-height' in cell(`${css('tr', 'upright')} td { font-size: 10px }`), false);
  // …or on the row between the declaring group and the cell.
  assert.equal('line-height' in cell(`${css('tbody', 'upright')} tr { font-size: 10px }`), false);
  // A plain number is a factor and survives (css-inline-3 §5.2).
  const number = cell(`tr { line-height: 2 } td { background: green; font-size: 10px }`);
  assert.equal(number['line-height'], '2');
  // The cell's own `font` shorthand resets it altogether.
  assert.equal('line-height' in cell(`tr { line-height: 2 } td { background: green; font: 10px serif }`), false);
});

test('inherit and its kin on the cell or the row mean the value further out', () => {
  for (const kw of ['inherit', 'UNSET', 'revert']) {
    // On the cell: all three properties are the row's.
    const p = cell(`${css('tr', 'upright')} td { writing-mode: ${kw}; text-orientation: ${kw}; line-height: ${kw} }`);
    assert.equal(p['writing-mode'], 'vertical-rl', kw);
    assert.equal(p['text-orientation'], 'upright', kw);
    assert.equal(p['line-height'], '5ch', kw);
    // On the row: the row group beyond it answers.
    const q = cell(`${css('tbody', 'upright')} tr { writing-mode: ${kw} }`);
    assert.equal(q['writing-mode'], 'vertical-rl', kw);
  }
  // `initial` is a value of its own, not a question to the parent.
  assert.equal(cell(`${css('tr', 'upright')} td { writing-mode: initial }`)['writing-mode'], 'initial');
});

test('a row line-height that cannot be written on the cell is marked lossy', () => {
  const marked = (cssText) => build(cssText).lossyReasons.includes(ROW_LINE_HEIGHT_DROPPED_REASON);
  // 5ch of the row's font, on a cell with another font.
  assert.equal(marked(`${css('tr', 'upright')} td { font-size: 10px }`), true);
  // The row's value is still the inherited one: the group's does not step in.
  const both = `tbody { line-height: 2 } ${css('tr', 'upright')} td { font-size: 10px }`;
  assert.equal(marked(both), true);
  assert.equal('line-height' in cell(both), false);
  // `font` beside `line-height: inherit`: the order is not known, so say so.
  assert.equal(marked(`${css('tr', 'upright')} td { font: 10px serif; line-height: inherit }`), true);
  // Nothing is lost when the value is written, or when `font` resets it.
  assert.equal(marked(css('tr', 'upright')), false);
  assert.equal(marked(`${css('tr', 'upright')} td { font: 10px serif }`), false);
});

test('nothing outside a cell, and nothing from beyond the row boxes', () => {
  // Fake ancestors carry their bag in attrs.
  const resolve = (_t, attrs) => ({ props: attrs });
  const table = { tag: 'table', attrs: { 'writing-mode': 'vertical-rl' } };
  const row = { tag: 'tr', attrs: { 'writing-mode': 'vertical-rl' } };
  assert.deepEqual(rowInheritedProps('div', {}, [table, row], resolve).props, {});
  assert.deepEqual(rowInheritedProps('td', {}, [table], resolve).props, {});
  assert.deepEqual(rowInheritedProps('td', {}, [table, row], resolve).props, { 'writing-mode': 'vertical-rl' });
});
