// tools/titan/box-sizing-inherit.test.mjs — the reset `html { border-box } * { inherit }`, resolved.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const page = (css, html) => buildComponents(`<body>${html}</body>`, parseCss(css), 't').components;
const size = (c) => c.properties['box-sizing'];

test('the value comes down from <html>, for the body and for generated boxes too', () => {
  const c = page('html { box-sizing: border-box } *, *::before { box-sizing: inherit } b::before { content: "x" }',
    '<div><p>a<b>c</b></p></div>');
  assert.equal(size(c.t__body), 'border-box');
  const b = c.t__0.children.t__0__0.children.t__0__0__0;
  assert.deepEqual([size(c.t__0), size(b), b._pseudo.before.properties['box-sizing']], ['border-box', 'border-box', 'border-box']);
});

test('a nearer value wins; a parent without one has the initial value', () => {
  const c = page('html, div { box-sizing: border-box } p, b { box-sizing: inherit } section b { box-sizing: inherit }',
    '<div><p>a</p></div><section><b>x</b></section>');
  assert.equal(size(c.t__0.children.t__0__0), 'border-box');
  assert.equal(size(c.t__1.children.t__1__0), 'content-box');
});

test('<pre> keeps its lines, without the newline behind the tag', () => {
  const c = page('', '<pre>\na {\n  b: 1;\n}</pre>').t__0;
  assert.equal(c._text, 'a {\n  b: 1;\n}');
  assert.equal(c.properties['white-space'], 'pre');
  assert.equal(page('pre { white-space: normal }', '<pre>a\n  b</pre>').t__0._text, 'a b');
});
