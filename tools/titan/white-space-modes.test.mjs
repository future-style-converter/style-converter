// tools/titan/white-space-modes.test.mjs — `pre-line` between `normal` and `pre` (wave 58 L17).
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { dropFinalBreaks } from './white-space-modes.mjs';

const built = (html) => buildComponents(`<body>${html}</body>`, parseCss(''), 't').components;

test('display-contents-text-inherit-002: pre-line keeps the break and nothing around it', () => {
  const text = (ws) => built(`<div><span style="display:contents;white-space:${ws}">Two  \n    lines\n  </span></div>`).t__0.children.t__0__0._text;
  assert.equal(text('pre-line'), 'Two\nlines\n');
  assert.equal(text('normal'), 'Two lines');
  assert.equal(text('pre'), 'Two  \n    lines\n  ');
});

test('the break that ends the block goes, one before more text stays', () => {
  const span = '<span style="display:contents;white-space:pre-line">Two\nlines\n</span>';
  const after = (html) => { const c = built(html); dropFinalBreaks(c); return Object.values(c.t__0.children)[0]._text; };
  assert.equal(after(`<div>${span}</div>`), 'Two\nlines');
  assert.equal(after(`<div>${span}<b class="x" style="color: red">more</b></div>`), 'Two\nlines\n');
  // Two breaks end in an empty line that a browser draws: left alone.
  assert.equal(after(`<div>${span.replace('lines\n', 'lines\n\n')}</div>`), 'Two\nlines\n\n');
});
