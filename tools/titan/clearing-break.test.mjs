// tools/titan/clearing-break.test.mjs — the four floats-clear-multicol pages
// with `<br clear="all">`, and the shapes that must stay (wave 58 L17).
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { hoistClearingBreaks } from './clearing-break.mjs';

const CSS = `.multicol { width: 300px; column-width: 100px; column-gap: 0; column-fill: auto; height: 100px }
  .float { float: right; width: 15px; background: aqua; height: 250px } .L { float: left }
  .container { width: 100%; background: red } .plain { width: 100% } .clear { border-bottom: solid orange }`;
const FLOATS = '<div class="float L"></div><div class="float R"></div>';
/** The `clear` of every box inside .multicol, in document order. */
function clears(inner, css = '') {
  const { components } = buildComponents(`<body><div class="multicol">${inner}</div></body>`, parseCss(CSS + css), 't');
  const moved = hoistClearingBreaks(components);
  const out = [];
  const walk = (map) => Object.values(map ?? {}).forEach((c) => {
    if (c.properties.clear) out.push(`${c._tag ?? 'div'} ${c.properties.clear}`);
    walk(c.children);
  });
  walk(components);
  return [moved, ...out];
}

test('floats-clear-multicol-000: the box that holds only the break clears itself', () => {
  assert.deepEqual(clears(`<div class="container">${FLOATS}</div><div class="clear"><br clear="all"></div>`), [1, 'div both']);
});

test('floats-clear-multicol-001: the break behind the floats makes the next box clear', () => {
  assert.deepEqual(clears(`<div class="plain">${FLOATS}<br clear="all"></div><div class="clear"></div>`), [1, 'div both']);
});

test('where the pushed part shows, or is not proven, the break keeps it', () => {
  const a = (over, css) => clears(`<div class="container">${FLOATS}</div><div class="clear" style="${over}"><br clear="all"></div>`, css);
  assert.deepEqual(a('background: red'), [0, 'br both']);         // the box would lose its painted height
  assert.deepEqual(a('border-top: solid'), [0, 'br both']);       // the top edge stays where it is
  assert.deepEqual(a('', '.float { height: 10px }'), [0, 'br both']);        // the line is taller than the floats
  assert.deepEqual(a('', '.multicol { line-height: 40px }'), [0, 'br both']);
  assert.deepEqual(a('', '.multicol { display: flex }'), [0, 'br both']);    // items do not clear
  const b = (cls, next) => clears(`<div class="${cls}">${FLOATS}<br clear="all"></div>${next}`);
  assert.deepEqual(b('container', '<div class="clear"></div>'), [0, 'br both']);      // its red would show
  assert.deepEqual(b('plain', '<div style="margin-top: 5px">x</div>'), [0, 'br both']);
  assert.deepEqual(b('plain', ''), [0, 'br both']);
});
