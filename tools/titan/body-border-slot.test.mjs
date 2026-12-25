// body-border-slot.test.mjs — wave-56 lane L6 (U3): a root or body element with
// a visible border holds the page's content. The stylesheets below are the
// corpus documents' own, quoted so the suite runs without the WPT checkout.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bodyDeclaresVisibleBorder, borderedBodyBox } from './body-border-slot.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

// css-values/calc-size/calc-size-no-body-height-quirk-001.html
const CALC_SIZE = {
  css: 'body { height: calc-size(auto, size); border: medium solid; }',
  html: '<body>The bottom border of this box should be close to the text, not at the bottom of the viewport.</body>',
};
// css-writing-modes/inline-box-border-vlr-001.html
const VLR = {
  css: 'html { margin: 0; font-size: 20px; } body { margin: 1em; border: 1px solid blue; }'
    + ' body > div { margin-bottom: 2em; border: 1px solid black; }',
  html: '<body><div style="writing-mode: vertical-lr; height: 1em"><div><span>a</span></div></div>'
    + '<div style="writing-mode: vertical-lr; height: 1em">'
    + '<div><span style="border-left: 20px solid transparent">a</span></div></div></body>',
};
// css-position/position-fixed-root-element-flex.html (…-grid and the two
// position-absolute twins differ in one keyword each).
const FIXED_ROOT = {
  css: 'html { display: flex; position: fixed; left: 10px; right: 20px; top: 30px; bottom: 40px;'
    + ' border: 5px dashed black; box-sizing: border-box; }',
  html: '<body>The black border should encompass the whole viewport, with a bit of space on each side.'
    + "<br><br>It shouldn't just shrinkwrap this text's height.</body>",
};

/** The component tree the extractor builds for one quoted document. */
const build = (doc) => buildComponents(doc.html, parseCss(doc.css), 't').components;

test('U3: a bordered body holds its text instead of preceding it', () => {
  const c = build(CALC_SIZE);
  // One root, the box; the text is inside it (it was a second root before).
  assert.deepEqual(Object.keys(c), ['t__body']);
  assert.match(Object.values(c.t__body.children)[0]._text, /^The bottom border of this box/);
  // The declared height decides the size, so no page-height floor is added.
  assert.equal(c.t__body.properties['min-height'], undefined);
  assert.equal(c.t__body.properties.height, 'calc-size(auto, size)');
});

test('U3: a bordered body with no height is at least the page high', () => {
  const c = build(VLR);
  assert.deepEqual(Object.keys(c), ['t__body']);
  assert.equal(Object.keys(c.t__body.children).length, 2);
  // The reference page's `:where(body)` floor, border included.
  assert.equal(c.t__body.properties['min-height'], '568px');
  assert.equal(c.t__body.properties['box-sizing'], 'border-box');
  // 1em of the 20px font size: the canvases read a px body margin only.
  assert.equal(c.t__body.properties.margin, '20px');
});

test('U3: a positioned flex <html> keeps its insets and loses its display', () => {
  const c = build(FIXED_ROOT);
  assert.deepEqual(Object.keys(c), ['t__body']);
  const { properties } = c.t__body;
  // <body> is the flex item; its text lines are ordinary blocks inside it.
  assert.equal(properties.display, undefined);
  assert.equal(properties.position, 'fixed');
  // `top` + `bottom` give the height, so no floor may push it past them.
  assert.equal(properties['min-height'], undefined);
  assert.equal(Object.keys(c.t__body.children).length, 4);
});

test('U3: without a border the body stays a sibling of its content', () => {
  // The wave-30 finding: nesting an unbordered body cost both natives 0.16.
  const c = build({ css: 'body { background: green; font-size: 50px; }', html: '<body><p>x</p></body>' });
  assert.equal(c.t__body.children, undefined);
  assert.equal(Object.keys(c).length, 2);
});

test('bodyDeclaresVisibleBorder: only a border that paints', () => {
  for (const props of [
    { border: 'medium solid' }, { border: '1px solid blue' }, { 'border-top': '2px dotted red' },
    { 'border-style': 'solid' }, { 'border-inline-start-style': 'double' },
    // The zeros of a colour function are not a width.
    { border: 'solid rgb(0 0 0)' },
  ]) assert.equal(bodyDeclaresVisibleBorder(props), true, JSON.stringify(props));
  for (const props of [
    null, {}, { border: 'none' }, { border: '0' }, { border: '0 solid red' }, { border: '1px red' },
    { border: 'solid', 'border-width': '0' }, { 'border-color': 'red' }, { 'border-width': '3px' },
    { 'border-radius': '4px' }, { 'border-image': 'solid' }, { outline: '1px solid red' },
  ]) assert.equal(bodyDeclaresVisibleBorder(props), false, JSON.stringify(props));
});

test('borderedBodyBox: copies, and leaves what it cannot resolve', () => {
  const props = { border: 'solid', display: 'flex', margin: '1em auto', 'font-size': '10px' };
  const box = borderedBodyBox(props, 'flex', 568);
  // The caller's bag is untouched; a display <body> declared itself stays.
  assert.equal(props.margin, '1em auto');
  assert.equal(box.display, 'flex');
  // Token by token: `auto` survives beside a resolved em.
  assert.equal(box.margin, '10px auto');
  // An unknown font size leaves the em as written rather than guessing.
  assert.equal(borderedBodyBox({ margin: '1em', 'font-size': '2em' }, undefined, 568).margin, '1em');
  assert.equal(borderedBodyBox({ margin: '1em', font: '20px serif' }, undefined, 568).margin, '1em');
  // An author min-height wins over the zero-specificity floor.
  assert.equal(borderedBodyBox({ 'min-height': '10px' }, undefined, 568)['min-height'], '10px');
});
