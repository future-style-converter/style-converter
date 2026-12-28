// Tests for quirks-mode.mjs. The numbers were asked of headless Chrome. Run: node --test tools/titan/quirks-mode.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { doctypeOf, isQuirks } from './quirks-mode.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

test('the doctype decides', () => {
  assert.equal(isQuirks('<HTML><BODY>'), true);
  assert.equal(isQuirks('<!-- a comment --><!DOCTYPE html><p>'), false);
  const head = '<?xml version="1.0"?>\n<!-- a --!> <!--> <!DOCTYPE html>';
  assert.deepEqual(doctypeOf(`${head}<p>`), { said: ' html', end: head.length });
  // Many comment marks in a row: read once from left to right, not in every possible way.
  const start = performance.now();
  assert.equal(isQuirks(`<!--${'--><!--'.repeat(20000)}`), true);
  assert.ok(performance.now() - start < 2000);
  assert.equal(isQuirks('<!DOCTYPE HTML PUBLIC "-//W3C//DTD HTML 4.01 Transitional//EN"><p>'), true);
  assert.equal(isQuirks('<!DOCTYPE HTML PUBLIC "-//W3C//DTD HTML 4.01 Transitional//EN" "http://www.w3.org/TR/html4/loose.dtd"><p>'), false);
  assert.equal(isQuirks('<!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Strict//EN" "http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd"><p>'), false);
});

const PAGE = '<body><table><tr><td><h2>Head</h2><p>One</p><p>Two</p></td></tr></table></body>';
const boxes = (quirks, css = '') => {
  const out = {};
  const walk = (map) => { for (const c of Object.values(map ?? {})) { (out[c._tag] ??= []).push(c.properties); walk(c.children); } };
  walk(buildComponents(PAGE, parseCss(css), 't', quirks ? { quirks: true } : null).components);
  return out;
};

test('a table takes no font from the page, and a cell swallows the margins at its edges', () => {
  const old = boxes(true, 'body { font-size: 11px }');
  assert.equal(old.table[0]['font-size'], 'medium');
  assert.equal(old.h2[0]['margin-top'], '0px');
  assert.deepEqual(old.p.map((p) => p['margin-bottom']), [undefined, '0px']);
  assert.equal(boxes(false, 'body { font-size: 11px }').table[0]['font-size'], '11px');
  assert.equal(boxes(false).h2[0]['margin-top'], undefined);
});

test('an author rule beats the old rules', () => {
  const said = boxes(true, 'table { font-size: 12px } h2 { margin: 8px }');
  assert.equal(said.table[0]['font-size'], '12px');
  assert.deepEqual(Object.entries(said.h2[0]), [['margin-top', '0px'], ['margin', '8px']]);   // the later one stands
});

test('a header cell is centred although the table starts its own alignment', () => {
  const page = '<body><center><table><tr><th>Day</th></tr></table></center></body>';
  const c = JSON.stringify(buildComponents(page, [], 't', { quirks: true }).components);
  assert.match(c, /"font-weight":"bold","text-align":"center"/);
});
