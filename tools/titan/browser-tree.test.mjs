// tools/titan/browser-tree.test.mjs — broken HTML read from the browser's tree (wave 60).
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { fileURLToPath } from 'node:url';
import { compareWithBrowser, readerTree, settleSource } from './browser-tree.mjs';
import { extractFixture } from './extract-fixture.mjs';
import { skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { readSource } from './read-source.mjs';

const LIVE = 'css/selectors/invalidation/nth-child-of-in-ancestor.html';   // `<span>ignored<span></p>`
const file = (rel) => fileURLToPath(new URL(`../wpt/${rel}`, import.meta.url));
const page = (body, style = '') => `<!DOCTYPE html><html><head><title>t</title><style>${style}</style></head><body>${body}</body></html>`;
const both = async (body) => {
  const { at, html } = await compareWithBrowser(page(body));
  return at === null ? null : html.replace(/[\s\S]*<body>|<\/body>[\s\S]*/g, '');
};

test('the reader\'s tree: texts and elements, nothing of the head', () => {
  assert.deepEqual(readerTree(page('a &amp; b<p id="x">c</p><script>d</script><select><option>e</select>')),
    ['a & b', ['p', [['id', 'x']], ['c']], ['select', [], null]]);
});

test('live: sound pages keep their source', skipLive(LIVE), async () => {
  for (const body of ['<p>one<p>two <b>bold</b><ul><li>a<li>b</ul>', '<table><tr><td>1<td>2<tr><td>3</table>', '<p>x<ul><li>a</ul></p><p>y</p>',
    '<!-- c --><pre>\n\nx</pre><textarea>\n<b></textarea>', '<a href="?a=1&copy=2">x</a><svg><path d="M0 0"/></svg><noscript><p>n</noscript>',
    '<p>a</br>b</p>']) {
    assert.equal(await both(body), null, body);
  }
});

test('live: broken pages are written out as the browser read them', skipLive(LIVE), async () => {
  assert.equal(await both('<p><b>a <i>b</b> c</i> d</p>'), '<p><b>a <i>b</i></b><i> c</i> d</p>');
  assert.equal(await both('<p>a<!-- <i>x</i> --!>b</p>'), '<p>ab</p>');
  assert.equal(await both('<p>a<!-->b<!-- c -->d</p>'), '<p>abd</p>');
  assert.equal(await both('<table>loose<tr><td>c</td></tr></table>'), 'loose<table><tbody><tr><td>c</td></tr></tbody></table>');
  assert.equal(await both('<p>a</body><p>b'), '<p>a</p><p>b</p>');
  // The newline behind <pre> is written twice, for one is dropped when it is read again.
  assert.equal(await both('<b>w<i>x</b>z</i><pre>\n\ny</pre>'), '<b>w<i>x</i></b><i>z</i><pre>\n\ny</pre>');
});

test('live: a scored page with a <span> for its end tag keeps its word', skipLive(LIVE), async () => {
  // The word belongs to the <span>, not to the paragraph around it.
  const loose = async () => (JSON.stringify((await extractFixture(LIVE)).fixture).match(/"Selectively ignored"/g) ?? []).length;
  assert.equal(await loose(), 1);
  assert.match(await settleSource(file(LIVE)), /reader nothing, browser "ignored"/);
  assert.equal(await loose(), 0);
  assert.match(await readSource(file(LIVE)), /^<!DOCTYPE html>/);
  assert.equal(await settleSource(file(LIVE)), null);                       // read again it is sound
});
after(() => closePostLoadBrowser());
