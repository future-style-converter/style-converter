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

test('wave 64: font-variant of the body reaches its blocks, unless they say their own', () => {
  const css = 'body { font-variant: small-caps } .n { font-variant: normal } .c { font-variant-caps: normal } .f { font: 20px Arial }';
  const all = page('<p>One</p><p class="n">Two</p><p class="c">Three</p><p class="f">Four</p><button>Five</button>', css);
  const said = all.map((c) => c.properties['font-variant-caps']);
  assert.deepEqual(said, ['small-caps', undefined, 'normal', 'normal', undefined]);
  assert.equal(page('<p>One</p>', 'body { font: small-caps 16px/24px Arial }')[0].properties['font-variant-caps'], 'small-caps');
  // A box with one part of its own inherits the others.
  const own = page('<p>One</p>', 'body { font-variant: small-caps tabular-nums } p { font-variant-numeric: ordinal }')[0].properties;
  assert.deepEqual([own['font-variant-caps'], own['font-variant-numeric']], ['small-caps', 'ordinal']);
});

test('wave 64: a share or an em of the body is counted from the size of the body', () => {
  const lines = (css) => page('<h1>Title</h1>', css)[0].properties['line-height'];
  assert.equal(lines('body { font: 16px/150% Arial }'), '24px');
  assert.equal(lines('body { font-size: 20px; line-height: 1.5em }'), '30px');
  assert.equal(lines('body { line-height: 1.5 }'), '1.5');                  // a number is counted again by every box
  assert.equal(lines('body { font-size: 2vw; line-height: 150% }'), '150%'); // only the browser knows that size
  assert.equal(lines('html { line-height: 150% } body { font-size: 20px }'), '24px'); // counted from the size of <html>
  assert.equal(lines('html { font-size: 10px; line-height: 1.5em } body { font-size: 20px }'), '15px');
  // What `*` says is the body's own, and counted from its size; loose text in the body has it from there.
  assert.equal(page('Loose<p>One</p>', '* { line-height: 150% } body { font-size: 20px }')[0].properties['line-height'], '30px');
  // `html { font-size: 10px }`: an em of the body's own size counts from that (the reader knows it as rootPx).
  const small = buildComponents('<body>Loose<p>One</p></body>', parseCss('html { font-size: 10px } body { font-size: 1.6em; line-height: 1.5em }'), 'p', { rootPx: 10 });
  assert.deepEqual([...new Set(Object.values(small.components).map((c) => c.properties['line-height']))], ['24px']);
  assert.equal(page('<h1>Title</h1>', 'body { letter-spacing: .1em }')[0].properties['letter-spacing'], '1.6px');
});

test('wave 64: a body that is a box of its own hands on the counted line height too', () => {
  const { components } = buildComponents('<body><h1>Title</h1></body>', parseCss('body { display: flex; font: 16px/150% Arial }'), 'p');
  const cell = Object.entries(components).find(([id]) => id.endsWith('__body_cell'))[1];
  assert.equal(cell.properties['line-height'], '24px');
  assert.ok(Object.keys(cell.properties).indexOf('line-height') > Object.keys(cell.properties).indexOf('font'));
});
