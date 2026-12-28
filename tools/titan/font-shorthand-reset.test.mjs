// tools/titan/font-shorthand-reset.test.mjs — the font shorthand undoes the slant and weight it does not name.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const page = (css, html) => buildComponents(`<body>${html}</body>`, parseCss(css), 't').components;

test('a small sans-serif label in an italic paragraph is upright', () => {
  // The V / VG marks behind the dishes of one of wave 60's ordinary pages.
  const c = page('.d { font-style: italic } .v { font: .7rem/1.4 Verdana, sans-serif; color: green }', '<p class="d">Risotto <span class="v">V</span> x</p>');
  assert.deepEqual(Object.values(c.t__0.children)[0].properties, { font: '.7rem/1.4 Verdana, sans-serif', 'font-style': 'normal', color: 'green' });
});

test('the weight of a heading goes, a weight the shorthand names stays, and plain text gets nothing', () => {
  const props = (font) => page(`h2, p { font: ${font} }`, '<h2>a</h2><p>b</p>');
  assert.equal(props('14px Arial').t__0.properties['font-weight'], 'normal');
  assert.equal(props('bold 14px Arial').t__0.properties['font-weight'], undefined);
  assert.deepEqual(props('14px Arial').t__1.properties, { font: '14px Arial' });
});

test('a weaker weight goes when the shorthand comes after it, and one after the shorthand stays', () => {
  const p = (css, html = '<h3 class="t">x</h3>') => page(css, html).t__0.properties;
  assert.equal(p('h3 { font-weight: bold } h3.t { font: 14px/16px Arial }')['font-weight'], 'normal');
  assert.equal(p('p { font-weight: bold; font: 12px serif }', '<p>x</p>')['font-weight'], 'normal');
  assert.equal(p('h3.t { font: 14px Arial; font-weight: 300 }')['font-weight'], '300');
});

test('font: inherit gives a button the weight and slant around it', () => {
  const button = (css) => Object.values(page(css, '<div class="w">ctx <button>b</button></div>').t__0.children)[0].properties;
  const p = button('.w { font-weight: bold; font-style: italic } button { font: inherit }');
  assert.deepEqual([p['font-weight'], p['font-style']], ['bold', 'italic']);
  assert.equal(button('button { font: inherit }')['font-weight'], 'normal');
  assert.equal(button('.w { font-weight: bold } button { color: red }')['font-weight'], undefined);
});

test('small capitals of a weaker rule go with a stronger font shorthand', () => {
  const p = (css) => page(css, '<p class="a b">Not Small Caps</p>').t__0.properties;
  assert.deepEqual(p('p { font-variant: small-caps } p.a.b { font: 13px/16px Arial }'), { font: '13px/16px Arial', 'font-variant-caps': 'normal' });
  assert.equal(p('p { font: 13px Arial } p.a.b { font-variant: small-caps }')['font-variant'], 'small-caps');
});

test('unset is inherit, and initial is the value it stands for (wave 60)', () => {
  const child = (css, html) => Object.values(page(css, `<div class="w">x ${html}</div>`).t__0.children)[0].properties;
  assert.deepEqual(child('i { font-style: unset }', '<i>a</i>'), { 'font-style': 'normal' });
  assert.deepEqual(child('.w { font-weight: bold } b { font-weight: unset }', '<b>a</b>'), { 'font-weight': 'bold' });
  assert.deepEqual(child('i { font-style: initial; font-size: initial; text-align: initial }', '<i>a</i>'),
    { 'font-style': 'normal', 'font-size': 'medium', 'text-align': 'start' });
});

test('an element right under the body gets the value of the body when it asks for it (wave 60)', () => {
  const p = (css, html) => Object.values(page(`body { color: #222; font: 16px Georgia } ${css}`, html)).at(-1).properties;
  assert.equal(p('a { color: unset }', '<a href="#">x</a>').color, '#222');
  assert.equal(p('a { color: inherit }', '<a href="#">x</a>').color, '#222');
  assert.equal(p('button { font: inherit }', '<button>x</button>')['font-family'], 'Georgia');
  assert.equal(p('a { color: green }', '<a href="#">x</a>').color, 'green');
});

test('a rule for everything reaches a <b> and an <i> in a line too (wave 60)', () => {
  const tags = (css) => Object.values(page(css, '<p>x <b>a</b> y</p>').t__0.children ?? {}).map((c) => [c._tag, c.properties['font-weight']]);
  assert.deepEqual(tags('* { font: inherit }'), [['b', 'normal']]);
  assert.deepEqual(tags('* { font-weight: initial }'), [['b', 'normal']]);
  assert.deepEqual(tags('* { font: 16px Arial }'), []);
});
