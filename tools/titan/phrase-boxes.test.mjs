// phrase-boxes.mjs — bold and slanted words beside a box of their sentence (wave 59).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, extractBodyTreeNested } from './extract-fixture.mjs';

const walk = (body, styled = []) =>
  extractBodyTreeNested(`<!DOCTYPE html><body>${body}</body>`, undefined, { styledTags: new Set(styled) })[0];

// css-text-decor/text-decoration-subelements-002.html, second line
test('the slanted n beside the slanted formula of subelements-002 is a box in its place', () => {
  const node = walk('<div class=test>Is <i>a<sup>n</sup> + b</i> ever true for <i>n</i> &gt; 2.</div>');
  assert.deepEqual(node.children.map((c) => [c.tag, c.ownText]), [['i', 'a + b'], ['i', 'n']]);
  assert.deepEqual(node.runs.map((r) => r.text ?? r.childIndex), ['Is ', 0, ' ever true for ', 1, ' > 2.']);
  assert.equal(node.inlineMerged, undefined);
});

test('a <b> beside a styled <span>: both boxes, and a plain <span> or <code> still folds', () => {
  const node = walk('<p>The <b>brown fox</b> sat <span>right</span> <span class=red>on it</span>.</p>');
  assert.deepEqual(node.children.map((c) => c.tag), ['b', 'span']);
  assert.deepEqual(node.runs.map((r) => r.text ?? r.childIndex), ['The ', 0, ' sat right ', 1, '.']);
});

test('a sentence without a box keeps one text and its ranges', () => {
  const node = walk('<p>there is <strong>no red</strong>.</p>');
  assert.equal(node.children.length, 0);
  assert.equal(node.ownText, 'there is no red.');
  assert.deepEqual(node.textStyles, [{ start: 9, end: 15, fontWeight: 'bolder' }]);
});

// css-text/hyphens/hyphenate-character-005.html: the bake pairs this tree with the one it walks in the browser.
test('a page with right-to-left text keeps the folding its bake counts on', () => {
  const node = walk('<p>a right-to-left <i>space+kashida</i> sequence "<span dir=rtl>&nbsp;&#x0640;</span>", <i>not</i></p>', ['span']);
  assert.deepEqual(node.children.map((c) => c.tag), ['span']);
});

test('a <code> in a sentence is a box of its own, for its font (wave 60)', () => {
  // "for example <code>HF-20931</code>" of one of wave 60's ordinary pages.
  const at = (html) => Object.values(buildComponents(`<body>${html}</body>`, [], 't').components.t__0.children ?? {}).map((c) => [c._tag, c._text]);
  assert.deepEqual(at('<p>within <strong>one day</strong>, number (for example <code>HF-20931</code>) ready.</p>'), [['strong', 'one day'], ['code', 'HF-20931']]);
  assert.deepEqual(at('<pre>a <code>b</code></pre>'), []);
  assert.deepEqual(at('<p>within <strong>one day</strong>.</p>'), []);
});
