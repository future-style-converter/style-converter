// tools/titan/word-breaks.test.mjs — a <wbr> does not cut its paragraph.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { staticPathsForHtml } from './post-load-extract.mjs';
import { foldWordBreaks, stylesWbr } from './word-breaks.mjs';

const read = (html, css = '') => buildComponents(foldWordBreaks(`<body>${html}</body>`, css), parseCss(css), 't').components.t__0;

test('the words before and behind it are one text with a break opportunity', () => {
  assert.equal(read('<div>a<wbr>b</div>')._text, 'a\u200Bb');
  const p = read('<p>one<wbr>two long<wbr/>word <b>bold</b></p>');
  assert.equal(p._text, 'one\u200Btwo long\u200Bword bold');
  assert.equal(p.children, undefined);
});

test('one in a script or in an attribute is text, and a sheet that names the element keeps it', () => {
  const page = '<script>"<wbr>"</script><p title="a<wbr>">a</p>';
  assert.equal(foldWordBreaks(page, ''), page);
  assert.equal(foldWordBreaks('a<wbr>b', 'p, wbr::before { content: "-" }'), 'a<wbr>b');
  assert.deepEqual(['.wbr', 'a-wbr', '#wbr', 'p > wbr'].map((s) => stylesWbr(`${s} { }`)), [false, false, false, true]);
});

test('the list the browser is compared with has none either', async () => {
  const { paths } = await staticPathsForHtml('<body><p>a<wbr>b <i class="x">c</i></p></body>', '/nowhere/page.html');
  assert.deepEqual(paths.map((p) => p.tag), ['p', 'i']);
});
