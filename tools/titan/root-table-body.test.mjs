// root-table-body.test.mjs — wave-58 lane L1 (U3): a table <html> with a cell <body>.
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

// CSS2/css21-errata/s-11-1-1b-005, verbatim but for the metadata.
const page = (css) => buildComponents(
  '<html><body><p>Test passes if there is a black square below.</p></body></html>', parseCss(css), 't');
const CELL_BODY = `
 html { overflow:hidden; display:table; border-spacing:0; background:white; margin:40px 8px 8px }
 body { display:table-cell; width:20px; height:20px; margin-top:-15px; background:black }
 p { position:absolute; top:0 }`;

test('the table and its cell are two components, the children nest in the cell', () => {
  const { components } = page(CELL_BODY);
  assert.deepEqual(Object.keys(components), ['t__body', 't__body_cell']);
  const [table, cell] = Object.values(components);
  assert.equal(table._role, 'body-root');
  assert.deepEqual([table.properties.display, table.properties.background, table.properties.margin],
    ['table', 'white', '40px 8px 8px']);
  // The cell keeps its own background, which the merge had to drop.
  assert.equal(cell._role, undefined);
  assert.deepEqual([cell.properties.display, cell.properties.background, cell.properties.width],
    ['table-cell', 'black', '20px']);
  assert.deepEqual(Object.keys(cell.children), ['t__0']);
});

test('every other pair stays one component', () => {
  for (const css of ['html { display: table } body { height: 20px }',
    'body { display: table-cell; height: 20px }', 'html { display: grid } body { display: table-cell; height: 20px }']) {
    const { components } = page(css);
    assert.equal(components.t__body_cell, undefined, css);
    assert.equal(components.t__body._role, 'body-root', css);
  }
});
