// extract-fixture-table-wire.test.mjs — wave-56 lane L14 (U1): what a <table>
// needs on the wire so the browser can lay it out again — the cell spans and
// the rows of a table the source never closes. Runs on the real corpus files.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { cellSpanAttrsFor } from './cell-span-attrs.mjs';
import {
  adoptsUnclosedBody, buildComponents, extractInlineStyle, parseCss,
} from './extract-fixture.mjs';

/** One corpus file, or null on a checkout without the WPT corpus. */
function corpus(rel) {
  const p = fileURLToPath(new URL(`../wpt/css/${rel}`, import.meta.url));
  return existsSync(p) ? readFileSync(p, 'utf8') : null;
}

/** The fixture tree of a real document, styles applied. */
const build = (html, prefix) => buildComponents(html, parseCss(extractInlineStyle(html)), prefix).components;

/** Every component of a (possibly nested) fixture tree, depth first. */
const flat = (cs) => Object.values(cs ?? {}).flatMap((c) => [c, ...flat(c.children)]);

test('cell spans ride `_attrs`, on td / th only and only when declared', () => {
  assert.deepEqual(cellSpanAttrsFor('td', { colspan: '4', id: 'x' }), { colspan: '4' });
  assert.deepEqual(cellSpanAttrsFor('th', { rowspan: '2' }), { rowspan: '2' });
  // No span: no key at all, so ordinary cells keep their bytes.
  assert.equal(cellSpanAttrsFor('td', { id: 'x' }), null);
  // <col span> and a stray colspan on a <div> mean nothing here.
  assert.equal(cellSpanAttrsFor('div', { colspan: '2' }), null);
});

test('css-tables/colspan-004: the three spans reach the fixture', (t) => {
  const src = corpus('css-tables/colspan-004.html');
  if (!src) return t.skip('no WPT corpus');
  const spans = flat(build(src, 'c4')).filter((c) => c._tag === 'td').map((c) => c._attrs ?? null);
  assert.deepEqual(spans, [{ colspan: '2' }, { colspan: '2' }, null, { colspan: '2' }, null]);
});

test('css-tables/baseline-vertical: the unclosed second table keeps its row', (t) => {
  const src = corpus('css-tables/baseline-vertical.html');
  if (!src) return t.skip('no WPT corpus');
  const roots = Object.values(build(src, 'bv'));
  // Before: [table, table (empty), tr] — the row was a root of its own.
  assert.deepEqual(roots.map((r) => r._tag), ['table', 'table']);
  // Both tables hold one row of two cells.
  for (const r of roots) assert.equal(flat(r.children).filter((c) => c._tag === 'td').length, 2);
});

test('an unclosed table adopts table parts only', () => {
  const adopts = (html) => adoptsUnclosedBody('<table>', html, 7, html.length);
  assert.equal(adopts('<table>\n <tr><td>a'), true);
  assert.equal(adopts('<table><tbody><tr><td>a'), true);
  // Anything else keeps the flat, nothing-lost reading (the N1 banner).
  assert.equal(adopts('<table><div>a</div>'), false);
  assert.equal(adopts('<table>text'), false);
});
