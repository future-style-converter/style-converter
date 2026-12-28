// tools/titan/live-pass-scope.test.mjs — a page without scripts asks the browser only for what its lost rules declare.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { asked, hasTextlessPart, isScripted, livePassNames, outlivesNarrowPass, partHasText } from './live-pass-scope.mjs';
import { countUnsupportedRules, parseCss, propsForElement } from './extract-fixture.mjs';
import { buildSyntheticHtml, overlayComputedOnComponent } from './post-load-extract.mjs';

test('a script or a handler makes a page scripted, a link does not', () => {
  assert.ok(isScripted('<script>x()</script>') && isScripted('<body onload="x()">'));
  assert.ok(!isScripted('<p title="on = off">turn on = now</p><a href="?on=1">x</a>'));
});

test('::first-letter asks for nothing, a visited link for its colour, `all` for everything', () => {
  const props = { color: 'red', margin: '0' };
  assert.equal(livePassNames([{ props, onElement: false }]).size, 0);
  assert.ok(livePassNames([{ props, onElement: true }]).has('margin-left'));
  assert.ok(!livePassNames([{ props, onElement: true }]).has('width'));
  assert.equal(livePassNames([{ props: { all: 'initial' }, onElement: true }]), null);
});

test('attribute selectors and :checked count only where a script can change them', () => {
  const rules = parseCss('details[open] summary { color: red } input:checked + span::before { transform: translateX(20px) }');
  assert.equal(countUnsupportedRules(rules), 2);
  assert.equal(countUnsupportedRules(rules, false), 0);
});

test('the knob of a switched-on toggle moves', () => {
  const rules = parseCss('.t::before { content: "" } input:checked + .t::before { transform: translateX(20px) }');
  const knob = (attrs) => propsForElement(rules, 'span', { class: 't' }, [], { sibIndex: 1, sibCount: 2, prevSiblings: [{ tag: 'input', attrs }], siblings: [{ tag: 'input', attrs }, { tag: 'span', attrs: { class: 't' } }] }).pseudo.before;
  assert.equal(knob({ type: 'checkbox', checked: '' }).transform, 'translateX(20px)');
  assert.equal(knob({ type: 'checkbox' }).transform, undefined);
});

test('the overlay leaves a declared size and its shorthands alone', () => {
  const cmp = { properties: { margin: '0 auto', width: '50%', color: 'blue' } };
  overlayComputedOnComponent(cmp, { color: 'rgb(1, 2, 3)', width: '161px', height: '184.4px', 'margin-left': '20px' }, { only: new Set(['color']) });
  assert.deepEqual(cmp.properties, { margin: '0 auto', width: '50%', color: 'rgb(1, 2, 3)' });
});

test('the page read again keeps the attributes of <html>', () => {
  assert.match(buildSyntheticHtml('', '<body></body>', '<html lang="de" class="dark">'), /<html lang="de" class="dark">/);
});

test('a part without text takes every used value, one with text only what was asked for', () => {
  assert.equal(partHasText({ children: { a: { _tag: 'span', properties: { width: '1em' } } } }), false);  // selectors/has-style-sharing-003
  assert.equal(partHasText({ children: { a: { children: { b: { _text: 'x' } } } } }), true);
});

test('a visited link: the background mixed from currentcolor is asked for with the colour', () => {
  const only = new Set(['color']);                                       // css-color/color-mix-currentcolor-visited
  assert.ok(asked(only, 'background-color', 'color-mix(in srgb, currentcolor, white 75%)'));
  assert.ok(!asked(only, 'background-color', 'red') && !asked(only, 'width', undefined));
});

test('a page with a row of range inputs is worth the pass', () => {
  const inputs = { _tag: 'div', children: { a: { _tag: 'input' } } };     // css-writing-modes/forms/input-range-zero-inline-size
  assert.ok(hasTextlessPart({ t__0: { _tag: 'p', _text: 'x' }, t__1: inputs }) && hasTextlessPart({ t__body: { children: { t__0: inputs } } }));
  assert.ok(!hasTextlessPart({ t__body: { children: { t__0: { _text: 'x' } } } }));
});

test('a <script> that holds data runs nothing (wave 60)', () => {
  assert.equal(isScripted('<script type="application/ld+json">{"@type":"Recipe"}</script>'), false);
  assert.equal(isScripted("<script id=x type='text/template'><p></p></script>"), false);
  for (const run of ['<script>a()</script>', '<script type="module">a()</script>', '<script src="a.js" type="text/javascript"></script>', '<p onclick="a()">']) assert.equal(isScripted(run), true);
});

test('the picture of a weaker rule goes with the background shorthand that had reset it (wave 60)', () => {
  const cmp = { properties: { 'background-image': 'linear-gradient(red, red)', background: '#9c9' } };
  overlayComputedOnComponent(cmp, { 'background-image': 'none', 'background-color': 'rgb(153, 204, 153)' });
  assert.deepEqual(cmp.properties, { 'background-color': 'rgb(153, 204, 153)' });
});

test('one unmatched rule for one side leaves the other sides of a shorthand (wave 60)', () => {
  const live = { 'margin-top': '10px', 'margin-right': '10px', 'margin-bottom': '10px', 'margin-left': '10px' };
  const run = (properties, styles, only) => { const cmp = { properties }; overlayComputedOnComponent(cmp, styles, { only: new Set(only) }); return cmp.properties; };
  assert.deepEqual(Object.entries(run({ margin: '10px' }, live, ['margin-top'])), [['margin', '10px'], ['margin-top', '10px']]);
  // A longhand written before the shorthand moves behind it, or the shorthand would win.
  assert.deepEqual(Object.keys(run({ 'margin-top': '1px', margin: '10px' }, live, ['margin-top'])), ['margin', 'margin-top']);
  // A default is written too: left out, the corner would stay round.
  assert.deepEqual(run({ 'border-radius': '8px' }, { 'border-top-left-radius': '0px' }, ['border-top-left-radius']), { 'border-radius': '8px', 'border-top-left-radius': '0px' });
  // Without a scope the shorthand goes, as before.
  const all = { properties: { margin: '10px' } }; overlayComputedOnComponent(all, live); assert.equal(all.properties.margin, undefined);
});

test('a background stays when the page still agrees on its picture (wave 60)', () => {
  assert.ok(outlivesNarrowPass('background', 'red', { 'background-image': 'none' }));
  assert.ok(!outlivesNarrowPass('background', 'red', { 'background-image': 'url("a.png")' }));
  assert.ok(!outlivesNarrowPass('background', 'url(a.png) red', { 'background-image': 'none' }));
  assert.ok(!outlivesNarrowPass('background', 'linear-gradient(red, blue)', { 'background-image': 'linear-gradient(red, blue)' }));
  assert.ok(outlivesNarrowPass('padding', '4px', {}));
});
