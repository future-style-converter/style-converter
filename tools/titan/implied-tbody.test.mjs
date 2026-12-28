// tools/titan/implied-tbody.test.mjs — the <tbody> of a table that was written without one (wave 60).
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { placeOf } from './container-rules.mjs';
import { noteKeptPhrases } from './kept-phrases.mjs';
import { skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser, getBrowser } from './post-load-extract.mjs';

/** The own declarations of every row, in document order. */
const rows = (css, html, ctx = { parsedAsHtml: true }) => {
  const out = [];
  const walk = (c) => { if (c._tag === 'tr') out.push(c.properties); Object.values(c.children ?? {}).forEach(walk); };
  Object.values(buildComponents(`<body>${html}</body>`, parseCss(css), 't', ctx).components).forEach(walk);
  return out;
};
const colours = (...args) => rows(...args).map((p) => p.color ?? '-');
const TABLE = '<table><thead><tr><th>h</th></tr></thead><tr><td>1</td></tr><tr><td>2</td></tr><tr><td>3</td></tr></table>';

test('the stripes of a table count the rows of its body', () => {
  assert.deepEqual(colours('tbody tr:nth-child(even) { color: red }', TABLE), ['-', '-', 'red', '-']);
  assert.deepEqual(colours('tr:last-child { color: red }', TABLE), ['red', '-', '-', 'red']);
  assert.deepEqual(colours('tbody:nth-child(2) > tr { color: red }', TABLE), ['-', 'red', 'red', 'red']);
});

test('a rule for a row directly in the table finds none, as in the browser', () => {
  assert.deepEqual(colours('table > tr { color: red }', '<table><tr><td>1</td></tr></table>'), ['-']);
  // An XHTML page is parsed as it is written.
  assert.deepEqual(colours('table > tr { color: red }', '<table><tr><td>1</td></tr></table>', {}), ['red']);
});

test('a written <tbody> stays the only one, and rows before it have their own', () => {
  const two = '<table><tr><td>1</td></tr><tr><td>2</td></tr><tbody><tr><td>3</td></tr></tbody></table>';
  assert.deepEqual(colours('tr:first-child { color: red }', two), ['red', '-', 'red']);
  assert.deepEqual(colours('tbody + tbody > tr { color: red }', two), ['-', '-', 'red']);
});

test('the place of a cell counts the <tbody>, for the answers that come from the live page', () => {
  const siblings = [{ tag: 'thead', attrs: {} }, { tag: 'tr', attrs: {} }, { tag: 'tr', attrs: {} }];
  const table = { tag: 'table', attrs: {}, pos: { domSibIndex: 4, sibIndex: 4 } };
  const row = { tag: 'tr', attrs: {}, pos: { siblings, sibIndex: 2, domSibIndex: 2 } };
  assert.equal(placeOf([table, row], { domSibIndex: 0, sibIndex: 0, siblings: [{ tag: 'td', attrs: {} }] }), '4/1/1/0');
  assert.equal(placeOf([table], row.pos), '4/1/1');
});

test('live: the walkers of the page see the children the source has', skipLive('css/css-pseudo/first-letter-005.html'), async () => {
  const page = await (await getBrowser()).newPage();
  await page.setContent('<table><tr><td>a</td></tr></table><table><tbody><tr><td>b</td></tr></tbody></table>');
  const paths = [['0', 'table'], ['0.0', 'tr'], ['0.0.0', 'td'], ['1', 'table'], ['1.0', 'tbody'], ['1.0.0', 'tr'], ['1.0.0.0', 'td']]
    .map(([path, tag]) => ({ path: path.split('.').map(Number), tag }));
  await noteKeptPhrases(page, paths, { headOnly: ['style'], inlineMerge: ['b'], styledTags: [], maxDepth: 8 });
  assert.deepEqual(await page.evaluate(() => [...document.querySelectorAll('table')].map((t) => window.__kidsOf(t)[0].tagName)), ['TR', 'TBODY']);
});
after(() => closePostLoadBrowser());
