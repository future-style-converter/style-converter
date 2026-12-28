// tools/titan/root-rem.test.mjs — `rem` counts from the font size of the root (wave 60).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { extractFixture } from './extract-fixture.mjs';
import { skipLive } from './live-corpus.testlib.mjs';
import { remInAttributes, remInSheet, rootFontPx, settleTopFont } from './root-rem.mjs';

test('the size of the root from its declarations', () => {
  assert.equal(rootFontPx({}), 16);
  assert.equal(rootFontPx({ 'font-size': '62.5%' }), 10);
  assert.equal(rootFontPx({ 'font-size': '10px' }), 10);
  assert.equal(rootFontPx({ 'font-size': '1.25em' }), 20);
  assert.equal(rootFontPx({ 'font-size': 'large' }), 18);
  assert.equal(rootFontPx({ font: 'bold 20px/1.4 Arial' }), 20);
  assert.equal(rootFontPx({ font: '20px Arial', 'font-size': '10px' }), 10);     // the later one
  assert.equal(rootFontPx({ 'font-size': '10px', font: '20px Arial' }), 20);
  assert.equal(rootFontPx({ 'font-size': 'calc(1vw + 8px)' }), null);            // the browser is asked
  assert.equal(rootFontPx({ 'font-size': 'var(--base)' }), null);
});

test('a sheet: declarations only', () => {
  assert.equal(remInSheet('p{margin:-.5rem 0 1.5rem;padding:calc(1rem + 2px)}', 10), 'p{margin:-5px 0 15px;padding:calc(10px + 2px)}');
  assert.equal(remInSheet(':root{--gap:.25REM}', 20), ':root{--gap:5px}');
  // The condition of a media rule counts in the initial 16px, and a selector is a name.
  assert.equal(remInSheet('@media (min-width:40rem){.w-\\[1rem\\]{width:1rem}}', 10), '@media (min-width:40rem){.w-\\[1rem\\]{width:10px}}');
  assert.equal(remInSheet('@import "a.css" (width > 2rem);p{content:"1rem";background:url(1rem.png)}', 10), '@import "a.css" (width > 2rem);p{content:"1rem";background:url(1rem.png)}');
  assert.equal(remInSheet('p{width:10px}', 10), 'p{width:10px}');
});

test('style attributes, and nothing else of a page', () => {
  assert.equal(remInAttributes('<p style="width:2rem" title="2rem">2rem</p><p style=height:1rem>', 10), '<p style="width:20px" title="2rem">2rem</p><p style=height:10px>');
});

test('an em size directly in the body counts from the body', () => {
  const top = (bag, body) => { settleTopFont(bag, body); return bag; };
  assert.deepEqual(top({ padding: '.5em', 'font-size': '1.2em' }, { 'font-size': '14px' }), { padding: '.5em', 'font-size': '16.8px' });
  assert.deepEqual(top({ font: 'bold 150%/1.2 Arial' }, { font: '14px Arial' }), { font: 'bold 21px/1.2 Arial' });
  // Absolute sizes, a body of 16px, a body only the browser can measure: as they were.
  assert.deepEqual(top({ 'font-size': '2rem' }, { 'font-size': '14px' }), { 'font-size': '2rem' });
  assert.deepEqual(top({ 'font-size': '1.2em' }, {}), { 'font-size': '1.2em' });
  assert.deepEqual(top({ 'font-size': '1.2em' }, { 'font-size': 'calc(1vw + 8px)' }), { 'font-size': '1.2em' });
});

// SEEN FAILING without the call in extractFixture: 1.4rem and 10rem were left for the runtimes, which take 16px.
const PAGE = 'css/selectors/invalidation/nth-child-of-in-ancestor.html';
test('a page with a root of ten pixels, read whole', skipLive(PAGE), async () => {
  const html = '<!DOCTYPE html><link rel="match" href="nth-child-of-in-ancestor-ref.html"><style>html{font-size:62.5%} body{font-size:1.4em} .a{width:10rem} .b{font-size:1.5em}</style>'
    + '<body><div class="a" style="margin-top:2rem">a</div><div class="b">b</div></body>';
  const { fixture } = await extractFixture(PAGE, { htmlOverride: html });
  const [body, a, b] = Object.values(fixture.components).map((c) => c.properties);
  assert.equal(body['font-size'], '14px');
  assert.deepEqual([a.width, a['margin-top'], a['font-size']], ['100px', '20px', '14px']);
  assert.equal(b['font-size'], '21px');
});
