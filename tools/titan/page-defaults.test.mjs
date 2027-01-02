// What the browser's own sheet and the page's root do to an element: browser-sheet-fonts.mjs, root-class-rules.mjs, links,
// controls (wave 60). Expected values asked of headless Chrome. Run: node --test tools/titan/page-defaults.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { browserSheetSays } from './browser-sheet-fonts.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const of = (html, css) => buildComponents(html, parseCss(css), 't').components;

test('a heading under a body with a font keeps its own size, a control its own face', () => {
  // A paragraph between the button and the marked word: side by side they would need the box of <body> (wave 64).
  const c = of('<body><h1>a</h1><h3>b</h3><pre>c</pre><button>d</button><p>f</p><mark>e</mark></body>', 'body { font: 300 14px/20px Georgia; color: #333 }');
  assert.deepEqual([c.t__0.properties['font-size'], c.t__0.properties['font-weight']], ['28px', 'bold']);
  assert.equal(c.t__1.properties['font-size'], '16.38px');
  assert.deepEqual([c.t__2.properties['font-size'], c.t__2.properties['font-family']], ['14px', 'monospace']);
  assert.deepEqual(c.t__3.properties, {});
  assert.equal(c.t__5.properties.color, 'black');
  assert.deepEqual([c.t__4.properties['font-size'], c.t__4.properties['font-weight']], ['14px', '300']);
  assert.equal(browserSheetSays('b', 'font-weight', '300'), '400');
  assert.equal(browserSheetSays('pre', 'font-size', 'small'), '10.563px');
});

test('rules that reach <html> and <body> by class, id or attribute count', () => {
  const html = '<html data-theme="dark"><body class="home text-slate" id="top"><p>x</p></body></html>';
  assert.equal(of(html, '.text-slate { color: #0f172a }').t__0.properties.color, '#0f172a');
  assert.equal(of(html, 'html[data-theme=dark] body { color: white } body { color: black }').t__0.properties.color, 'white');
  assert.equal(of(html, '.other { color: red } body.home > p { margin: 0 }').t__0.properties.color, undefined);
  assert.equal(of(html, 'html { line-height: 1.5 } body { line-height: inherit }').t__0.properties['line-height'], '1.5');
});

test('a link nobody has visited takes the rules of :link and keeps its blue under :hover and :visited', () => {
  const link = (css, href = 'x') => of(`<body><a href="${href}">a</a></body>`, css).t__0.properties.color;
  assert.equal(link('a:link { color: green }'), 'green');
  assert.equal(link('a:hover { color: red } a:visited { color: purple }'), '#0000EE');
  assert.equal(link('a:link { color: green }', ''), undefined);                    // to this page: visited, and not known here
  assert.equal(of('<body link=#003399><a href=x>a</a></body>', '').t__0.properties.color, '#003399');
});

test('`background: none` takes the grey of a button away', () => {
  const p = of('<body><button>a</button><p>b</p></body>', 'button, p { background: none }');
  assert.equal(p.t__0.properties['background-color'], 'transparent');
  assert.equal(p.t__1.properties['background-color'], undefined);
});

test('bordercolor makes the borders of a table solid', () => {
  const c = of('<body><table border=1 bordercolor=#336633><tr><td>a</td></tr></table></body>', '').t__0.properties;
  assert.deepEqual([c['border-top-style'], c['border-top-color']], ['solid', '#336633']);
});

test('an inner list has its own bullets and an address is slanted', () => {
  const c = JSON.stringify(of('<body><ul><li>a<ul id="in"><li>b<ul><li>c</li></ul></li></ul></li></ul><address>d</address></body>', ''));
  assert.match(c, /"list-style-type":"circle".*"list-style-type":"square".*"font-style":"italic"/);
  const said = JSON.stringify(of('<body><ul><li>a<ul><li>b</li></ul></li></ul></body>', 'ul { list-style: none }'));
  assert.doesNotMatch(said, /circle.*list-style":"none"$/);
});
