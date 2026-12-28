// tools/titan/root-text-flow.test.mjs — wave 59: loose body text and the body's own line rules (item 59.23b).
// No page of the corpus declares one of these properties on its root, so the markup here is that of an ordinary page.
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { settleTextStyles } from './phrase-styles.mjs';
import { wrapBodyRuns } from './body-runs.mjs';

/** The top-level components of a page without its body root, as they are written. */
function page(body, css) {
  const { components } = buildComponents(`<body>${body}</body>`, parseCss(css), 'p');
  const fixture = { components };
  wrapBodyRuns(fixture);
  settleTextStyles(fixture.components);
  return Object.entries(fixture.components).filter(([, c]) => c._role !== 'body-root').map(([, c]) => c);
}

test('white-space: pre-line on the body keeps the line breaks of its loose text', () => {
  const [text, div, after] = page('First line\nSecond   line\n<div>In a div\nand on</div>\nBehind\n it', 'body { white-space: pre-line }');
  assert.equal(text._text, 'First line\nSecond line\n');
  assert.equal(text.properties['white-space'], 'pre-line');
  assert.equal(div.properties['white-space'], 'pre-line');
  assert.equal(after._text, '\nBehind\nit');
});

test('the declarations reach every paragraph, an own one wins, and <pre> keeps its white space', () => {
  const [p, own, pre] = page('<p>one</p><p class="own">two</p><pre>a  b</pre>',
    'body { text-transform: uppercase; white-space: nowrap; overflow-wrap: anywhere } .own { text-transform: none; word-wrap: normal }');
  assert.equal(p.properties['text-transform'], 'uppercase');
  assert.equal(p.properties['overflow-wrap'], 'anywhere');
  assert.equal(own.properties['text-transform'], 'none');
  assert.equal(own.properties['overflow-wrap'], undefined);   // `word-wrap` is its older name
  assert.equal(pre.properties['white-space'], 'pre');         // the browser's own rule, written out since wave 60
});

test('the bold words of loose text are bold, alone and on a line with an element', () => {
  const [alone] = page('Water is <b>wet</b> and cold.<div>x</div>', '');
  assert.deepEqual(alone._textStyles, [{ start: 9, end: 12, fontWeight: 'bolder' }]);
  const [line] = page('Water is <b>wet</b> and <a class="k">cold</a>.', 'body { text-transform: uppercase } .k { margin: 0 3px }');
  assert.equal(line.properties['text-transform'], 'uppercase'); // still one line, not three blocks
  const bold = Object.values(line.children).find((c) => c._text === 'wet');
  assert.equal(bold.properties['font-weight'], 'bolder');
});

// A known limit, not the browser's picture: Chrome indents three of the first four, all but 'Second loose text.'.
test('text-indent of the body is not copied: none of its texts is indented', () => {
  const all = page('First loose text.<div>A div.</div>Second loose text.<p>A paragraph.</p><p class="own">Own.</p>',
    'body { text-indent: 30px; text-transform: uppercase } .own { text-indent: 10px }');
  assert.deepEqual(all.map((c) => c.properties['text-indent']), [undefined, undefined, undefined, undefined, '10px']);
  assert.equal(all[2].properties['text-transform'], 'uppercase');
});
