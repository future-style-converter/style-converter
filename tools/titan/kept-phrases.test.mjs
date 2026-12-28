// tools/titan/kept-phrases.test.mjs — one Arabic word in the footer does not cost the other sentences their italics.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { isKeptPhrase } from './kept-phrases.mjs';
import { buildComponents, collectStyledTags, extractBodyTreeNested, parseCss } from './extract-fixture.mjs';
import { flattenStaticPaths } from './post-load-extract.mjs';

const SENTENCE = '<p>The <b>brown fox</b> sat <span class="r">on it</span>.</p>';
const tags = (html, css = '.r { color: red }') => Object.values(buildComponents(`<body>${html}</body>`, parseCss(css), 't').components.t__0.children ?? {}).map((c) => c._tag);

test('the phrases beside a box are kept on a page that says something in Arabic elsewhere', () => {
  assert.deepEqual(tags(SENTENCE), ['b', 'span']);
  assert.deepEqual(tags(`${SENTENCE}<footer>العربية</footer>`), ['b', 'span']);
});

test('not where the text itself is turned round', () => {
  assert.deepEqual(tags(SENTENCE.replace('it', 'العربية')), ['span']);
  assert.deepEqual(tags(SENTENCE.replace('<p>', '<p dir="rtl">')), ['span']);
  assert.deepEqual(tags(`<style>.x { direction: rtl }</style>${SENTENCE}`), ['span']);
});

test('the walkers in the browser get the kept ones by their place', () => {
  const rules = parseCss('.r { color: red }');
  const styled = collectStyledTags(rules);
  const paths = flattenStaticPaths(extractBodyTreeNested(`<body>${SENTENCE}</body>`, 8, { styledTags: styled }), styled);
  assert.deepEqual(paths.filter((p) => p.phrase), [{ path: [0, 0], tag: 'b', phrase: true }]);
  assert.equal(isKeptPhrase({ tag: 'b', attrs: { class: 'x' } }, styled), false);
});
