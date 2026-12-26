// root-zoom-bake.test.mjs — wave-57 lane L14 (U3): `zoom` on <body>/<html>
// reaches the page content. The documents are the corpus's own, quoted so the
// suite runs without the WPT checkout.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { rootZoomFor, scrollsThePage, zoomFactor, ROOT_ZOOM_REASON } from './root-zoom-bake.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

// filter-effects/backdrop-filter-clip-radius-zoom.html
const RADIUS_ZOOM = {
  css: 'body { zoom: 5; } div { width: 100px; height: 20px; backdrop-filter: invert(1);'
    + ' border: 2px dashed green; } #rect1 { border-radius: 20px / 5px; }'
    + ' #rect2 { position: relative; top:5px; border-radius: 4px; }',
  html: "<body><div id='rect1'></div>\n<div id='rect2'></div></body>",
};
// css-masking/clip-path/clip-path-path-with-zoom.html: the zoom is the element's own.
const OWN_ZOOM = {
  css: '#rect { width: 50px; height: 50px; background-color: green; zoom: 2; }',
  html: '<body><div id="rect"></div></body>',
};

/** The component tree the extractor builds for one quoted document. */
const build = (doc) => buildComponents(doc.html, parseCss(doc.css), 't').components;

test('U3: the body zoom is on both boxes of clip-radius-zoom, and marked', () => {
  const c = build(RADIUS_ZOOM);
  assert.equal(c.t__0.properties.zoom, '5');
  assert.equal(c.t__1.properties.zoom, '5');
  assert.ok(c.t__0._lossyReasons.includes(ROOT_ZOOM_REASON));
  // The page box keeps its own declaration and the flat sibling shape.
  assert.equal(c.t__body.properties.zoom, '5');
  assert.equal(c.t__body.children, undefined);
});

test('U3: an element zoom multiplies with the root one', () => {
  const css = `${OWN_ZOOM.css} html { zoom: 150%; }`;
  assert.equal(build({ ...OWN_ZOOM, css }).t__0.properties.zoom, '3');
});

test('U3: bare body text is zoomed as well', () => {
  const c = build({ css: 'body { zoom: 2 }', html: '<body>some words<div>more</div></body>' });
  assert.equal(c.t__text.properties.zoom, '2');
});

test('U3: a page without a root zoom keeps its own numbers', () => {
  assert.equal(build(OWN_ZOOM).t__0.properties.zoom, '2');
  const plain = build({ ...OWN_ZOOM, css: 'body { zoom: 1; color: red } #rect { width: 5px }' });
  assert.equal(plain.t__0.properties.zoom, undefined);
});

test('U3: a nested page is left to the runtimes, which multiply by themselves', () => {
  // A sized body holds its children on the wire, so the factor is already above them.
  const c = build({ css: 'body { zoom: 2; height: 300px }', html: '<body><div id="rect"></div></body>' });
  assert.equal(Object.values(c.t__body.children)[0].properties.zoom, undefined);
});

test('zoom values: numbers, percentages, the words for 1, and refusals', () => {
  assert.deepEqual(['5', '121%', '.5', 'normal', '0'].map(zoomFactor), [5, 1.21, 0.5, 1, 1]);
  assert.deepEqual(['var(--z)', 'calc(1 + 1)', '-2', 'inherit'].map(zoomFactor), [null, null, null, null]);
  // An unreadable value on either side leaves the page as it was.
  assert.equal(rootZoomFor({ zoom: 'var(--z)' }, {}), null);
  assert.equal(rootZoomFor({ zoom: '2' }, { zoom: 'inherit' }), null);
  assert.equal(rootZoomFor({ zoom: '1.2' }, { zoom: '1.5' }), '1.8');
});

// filter-effects/backdrop-filter-clip-rect-zoom.html, whose reference is the page scrolled by 700.
test('probe repair: a zoomed page that scrolls itself keeps its unzoomed boxes', () => {
  const css = 'html { zoom:5; } body { overflow: hidden; } div { position: absolute; }'
    + ' .box { width: 200px; height: 200px; top: 100px; left: 100px; background: green; }';
  const html = '<body><div class="box"></div>';
  const still = build({ css, html });
  assert.equal(still.t__0.properties.zoom, '5');
  const scrolled = build({ css, html: `${html}<script>\n  window.scrollTo(0,700);\n</script>` });
  // Zoomed, the box would start at 500 px, and nothing on the wire scrolls it back.
  assert.equal(scrolled.t__0.properties.zoom, undefined);
  assert.equal(scrolled.t__0._lossyReasons, undefined);
});

test('probe repair: what counts as scrolling the page', () => {
  const script = (code) => scrollsThePage(`<p>scrollTo(1)</p><script>${code}</script>`);
  for (const yes of ['window.scrollTo(0,700)', 'scrollBy(0, 5)', 'window.scroll({top: 1})',
    'document.scrollingElement.scrollTop = 9', 'document.documentElement.scrollTo(0, 1)',
    'self.scrollTo(0, 9)', 'target.scrollIntoView()']) assert.ok(script(yes), yes);
  // An element's own scroller, a read, a comparison, an event name, a declaration.
  for (const no of ['target.scrollTo(0, 5)', 'el.scrollTop = 4', 'let y = document.body.scrollTop',
    'if (document.body.scrollTop == 3) x()', "addEventListener('scroll', f)", 'function scroll() { x(); }']) assert.ok(!script(no), no);
});
