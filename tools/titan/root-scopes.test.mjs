// tools/titan/root-scopes.test.mjs — <html> and <body> say the same thing by different names (wave 63).
// Every expectation is what Chrome computes for the page. SEEN FAILING without settleRootScopes, except where noted.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, extractFixture, parseCss } from './extract-fixture.mjs';
import { skipLive } from './live-corpus.testlib.mjs';

/** [the root's bag, the bag of a paragraph right under it] */
const page = (css, open = '<body>') => {
  const { components } = buildComponents(`${open}<p>text</p></body>`, parseCss(css), 't');
  return [components.t__body.properties, components.t__0?.properties];
};
const child = (css, open) => page(css, open)[1];

test('the `font` of <body> beats the longhands of <html>, wherever they stand', () => {
  const want = { 'font-size': '.875rem', 'line-height': '1.25rem', 'font-family': 'Arial' };
  assert.deepEqual(child('html{font-size:16px} body{font:.875rem/1.25rem Arial}'), want);
  assert.deepEqual(child('body{font:.875rem/1.25rem Arial} html{font-size:16px}'), want);
  assert.deepEqual(child(':root{font-size:16px} body{font:.875rem/1.25rem Arial}'), want);
  assert.deepEqual(child('body{font:.875rem/1.25rem Arial}', '<html style="font-size:16px"><body>'), want);
  // What the shorthand does not name is reset too: line height, weight, slant.
  assert.deepEqual(child('html{line-height:2;font-weight:bold;font-style:italic;font-family:Georgia} body{font:14px Arial}'),
    { 'font-size': '14px', 'line-height': 'normal', 'font-family': 'Arial' });
  // The body's own box does not keep them either.
  assert.deepEqual(page('html{font-weight:bold} body{font:14px Arial}')[0], { font: '14px Arial' });
});

test('longhands of <body> behind its own `font`, or over the `font` of <html>, count', () => {
  assert.equal(child('html{font-size:16px} body{font:14px Arial;font-size:18px}')['font-size'], '18px');          // was right
  assert.equal(child('body{font-size:18px} html{font:20px/2 Georgia}')['font-size'], '18px');
  assert.equal(child('body{font-size:16px;font:14px Arial}')['font-size'], '14px');
  assert.deepEqual(child('html{font:20px/2 Georgia} body{font:inherit}'), { 'font-size': '20px', 'line-height': '2', 'font-family': 'Georgia' });
  assert.equal(child('html{font:20px Georgia} body{font-size:inherit}')['font-size'], '20px');
  // No `font` at all is no `font`: the size of <html> stays.
  assert.equal(child('html{font-size:18px} body{font:14px}')['font-size'], '18px');                              // was right
});

test('importance and specificity decide within one element, never between the two', () => {
  assert.equal(child(':root{color:red} html{color:blue}').color, 'red');
  assert.equal(child('body{color:red!important} body{color:blue}').color, 'red');
  assert.equal(child('html{font-size:20px!important} body{font:14px Arial}')['font-size'], '14px');
  assert.equal(child('body{font:14px Arial!important} body{font-size:20px}')['font-size'], '14px');
});

test('the canvas has the background of <html> if there is one, else that of <body>', () => {
  const last = (css) => Object.entries(page(css)[0]).pop();
  assert.deepEqual(last('html{background-color:#fcb} body{background:none}'), ['background-color', '#fcb']);
  assert.deepEqual(last('html{background:none} body{background:#bcf}'), ['background', '#bcf']);
  assert.deepEqual(last('body{background-color:#bcf} html{background:none}'), ['background-color', '#bcf']);
});

test('margin and padding of <html> stand around those of <body>', () => {
  const box = (css) => page(css)[0];
  assert.deepEqual(box('body{margin-left:40px} html{margin:0}'), { margin: '0', 'margin-left': '40px' });
  assert.deepEqual(box('body{padding:10px} html{padding-left:30px}'), { margin: '0px 0px 0px 0px', padding: '10px 10px 10px 40px' });
  // As padding: the margin of <html> never collapses with one inside.
  assert.deepEqual(box('html{margin:20px 5px;padding:1rem} body{margin:0 2px}'), { margin: '0px 2px 0px 2px', padding: '36px 21px 36px 21px' });
  // A body with a border holds its content: what is outside of it stays outside.
  assert.deepEqual(box('html{padding:20px} body{padding:10px;border:3px solid red;min-height:9px}'),
    { border: '3px solid red', 'min-height': '9px', margin: '20px 20px 20px 20px', padding: '10px 10px 10px 10px' });
  // `auto` and flow-relative names cannot be added here: the body's stand last.
  assert.deepEqual(box('body{margin:10px} html{margin:0 auto}'), { margin: '10px' });
  assert.deepEqual(box('body{padding-inline:4px} html{padding:10px}'), { padding: '10px', 'padding-inline': '4px' });
  // One of the two alone, and `*`: as they were.
  assert.deepEqual(box('html{padding:10px} body{color:red}'), { padding: '10px', color: 'red' });
  assert.deepEqual(box('*{margin:10px} body{margin-top:0}'), { margin: '10px', 'margin-top': '0' });
});

test('a rule for what is inside of <body> does not reach <body> or <html>', () => {
  const root = (css, open) => page(css, open)[0];
  assert.equal(root('body{background:#fafafa} body *{background:transparent}').background, '#fafafa');
  assert.equal(root('html{color:#333} body *{color:red}').color, '#333');
  assert.equal(root('html{height:100%} body > *{height:auto}').height, '100%');
  assert.equal(root('html,body{width:100%} html *{max-width:100%;width:auto}').width, 'auto');                   // <body> is inside of <html>
  assert.equal(root('body{color:#222} .dark *{color:red}', '<body class="dark">').color, '#222');
  assert.equal(child('body{font-family:Georgia} body *{font-family:inherit}')['font-family'], 'Georgia');
  // <body> is a child of <html>, and <html> is nobody's.
  assert.equal(root('html > *{margin:7px}').margin, '7px');
  assert.equal(root('html{color:#333} :root > body{color:#444}').color, '#444');
});

test('a negative margin of <html> does not become a negative padding', () => {
  assert.deepEqual(page('html{margin-top:-30px} body{padding:20px}')[0], { 'margin-top': '-30px', padding: '20px' });
});

test('`font: revert` on <body> asks <html> for its size', async () => {
  const { rootFontPx } = await import('./root-rem.mjs');
  assert.equal(rootFontPx({ font: 'revert' }, 10), 10);
  assert.equal(rootFontPx({ font: 'revert-layer' }, 10), 10);
});

test('`word-wrap` is `overflow-wrap`, and reaches the paragraphs', () => {
  assert.equal(child('body{word-wrap:break-word}')['overflow-wrap'], 'break-word');
  assert.equal(child('html{overflow-wrap:normal} body{word-wrap:break-word}')['overflow-wrap'], 'break-word');
});

test('a page in which nothing stands wrongly keeps its bag (green before, too)', () => {
  assert.deepEqual(Object.entries(page('html{color:red;margin:0} body{font:14px Arial;padding:4px} html{height:9%}')[0]),
    [['color', 'red'], ['margin', '0'], ['font', '14px Arial'], ['padding', '4px'], ['height', '9%']]);
});

const PAGE = 'css/selectors/invalidation/nth-child-of-in-ancestor.html';
test('a root of ten pixels and a body of its own font, read whole', skipLive(PAGE), async () => {
  const read = async (css) => Object.values((await extractFixture(PAGE, { htmlOverride:
    `<!DOCTYPE html><link rel="match" href="nth-child-of-in-ancestor-ref.html"><style>${css}</style><body><p>a</p></body>` })).fixture.components);
  const [, p] = await read('html{font-size:62.5%} body{font:1.4rem/1.5 Arial}');
  assert.equal(p.properties['font-size'], '14px');
  const [, inherited] = await read('html{font-size:20px} body{font:inherit}');
  assert.equal(inherited.properties['font-size'], '20px');
  // <body> as a box of its own on a coloured page: its em counts from the root as well.
  const [, paper] = await read('html{font-size:62.5%;background:#eee} body{font-size:1.4em;background:#fff}');
  assert.equal(paper.properties['font-size'], '14px');
});
