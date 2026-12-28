// tools/titan/first-fragment-letter.test.mjs — pins for the wave-57 first-letter pass.
//
// The pure half runs everywhere. The live half opens real corpus tests in the headless browser the extraction uses, so it
// needs the (gitignored) WPT checkout and bucket index and is skipped where they are absent.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { PNG } from 'pngjs';
import { firstFragmentTrigger, parseFragments, differingPixels, firstFragmentFixture } from './first-fragment-bake.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { extractFixture } from './extract-fixture.mjs';

const HERE = fileURLToPath(new URL('.', import.meta.url));
const WPT = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const live = { skip: existsSync(join(WPT, 'css/css-pseudo')) && existsSync(join(HERE, 'wpt-buckets.json')) ? false : 'WPT corpus or bucket index not present' };
after(() => closePostLoadBrowser());               // one browser for the file

const GREEN = 'rgb(0, 128, 0)';
/** One corpus test → the outcome and the fixture's components after the pass. */
async function baked(rel) {
  const { fixture } = await extractFixture(rel);
  const outcome = await firstFragmentFixture(fixture, rel);
  return { outcome, roots: Object.values(fixture.components) };
}
/** A component as `[text of the piece, its colour]` for its first child, then its own text. */
const read = (c) => { const k = Object.values(c.children)[0]; return [k._text, k.properties.color, c._text]; };

test('trigger: only a page with the pseudo-element; pages of other passes are refused by name', () => {
  assert.equal(firstFragmentTrigger('<style>p { color: red }</style><p class="first-letter">x'), null);
  assert.equal(firstFragmentTrigger('<!-- p::first-letter {} --><p>x'), null);
  assert.deepEqual(firstFragmentTrigger('<style>p::first-letter { color: red }</style><p>x'), { decline: null });
  assert.deepEqual(firstFragmentTrigger('<style>p:first-letter { color: red }</style><p>x'), { decline: null });
  assert.deepEqual(firstFragmentTrigger('<link rel=stylesheet href=a.css><p>x', 'p::first-letter { color: red }'), { decline: null });
  assert.equal(firstFragmentTrigger('<style>p::first-letter {}</style><script>h.attachShadow({mode:"open"})</script>').decline, 'shadow-tree');
  assert.equal(firstFragmentTrigger('<style>p::first-letter {}</style><script>document.startViewTransition()</script>').decline, 'view-transition');
});

test('snapshot: a pseudo-element is named by the number on its host, and only when it draws', () => {
  // The columnar shape of DOMSnapshot.captureSnapshot: node 1 is <p data-ff="7">, 2 its first letter, 3 a box-less ::after.
  const strings = ['data-ff', '7', 'first-letter', 'after', 'T'];
  const snap = { strings, documents: [{
    nodes: { parentIndex: [-1, 0, 1, 1], attributes: [[], [0, 1], [], []], pseudoType: { index: [2, 3], value: [2, 3] } },
    layout: { nodeIndex: [1, 2], text: [-1, 4] },
  }] };
  assert.deepEqual(parseFragments(snap), [{ kind: 'first-letter', host: 7, text: 'T' }]);
});

test('picture check: ink that moved a pixel is the same picture, ink in another colour is not', () => {
  // One dark column on white, `at` pixels from the left, in the given colour.
  const pic = (at, [r, g, b]) => {
    const p = new PNG({ width: 9, height: 4 }); p.data.fill(255);
    for (let y = 0; y < 4; y++) for (const [c, v] of [[0, r], [1, g], [2, b]]) p.data[(y * 9 + at) * 4 + c] = v;
    return PNG.sync.write(p);
  };
  const black = pic(4, [0, 0, 0]);
  assert.equal(differingPixels(black, pic(5, [0, 0, 0])), 0);
  assert.equal(differingPixels(black, pic(5, [0, 0, 0]), true), 8, 'exact: both columns differ');
  assert.equal(differingPixels(black, pic(4, [0, 128, 0])), 4);
  assert.equal(differingPixels(black, pic(6, [0, 0, 0])), 8, 'two pixels off is a different place');
});

test('live: every first letter is an element of its own colour in front of its text', live, async () => {
  const { outcome, roots } = await baked('css/css-pseudo/first-letter-005.html');
  assert.equal(outcome.status, 'baked');
  assert.deepEqual(roots.slice(1).map(read), [['$', GREEN, '1,234.56'], ['(£)', GREEN, '78.90'], ['₹', GREEN, '10,000'], ['©', GREEN, '2021']]);
});

test('live: a rule that changes no pixel leaves the fixture as it was', live, async () => {
  const rel = 'css/css-pseudo/first-letter-003.html';
  const { fixture } = await extractFixture(rel);
  const before = JSON.stringify(fixture);
  assert.deepEqual(await firstFragmentFixture(fixture, rel), { status: 'skipped', reason: 'paints-nothing' });
  assert.equal(JSON.stringify(fixture), before);
});

test('live: a letter in generated text; the text is not drawn twice', live, async () => {
  const { roots } = await baked('css/css-pseudo/first-letter-with-before-after.html');
  for (const c of roots.slice(1)) {
    assert.deepEqual(read(c), ['F', GREEN, 'irst-letter']);
    assert.equal(c._pseudo, undefined, 'the ::before is real text by now');
  }
});

test('live: a letter that is a whole inline element styles that element, one level deep', live, async () => {
  const { roots } = await baked('css/css-pseudo/first-letter-with-span.html');
  assert.deepEqual(read(roots[0]), ['"', 'rgb(255, 0, 0)', 'abc"']);
  assert.equal(Object.values(roots[0].children)[0].children, undefined);
});

test('live: one word in one element when letter and the span behind it look the same', live, async () => {
  const { roots } = await baked('css/css-display/display-contents-first-letter-001.html');
  const inner = Object.values(Object.values(roots[1].children)[0].children);
  // wave 60: the page has no script, so the colour stays as it is written (live-pass-scope.mjs).
  assert.deepEqual(inner.map((k) => [k._text, k.properties.color]), [['PASS', 'green']]);
});

test('live: opacity becomes the alpha of the ink, and the line stays one block beside a block child', live, async () => {
  const { roots } = await baked('css/css-pseudo/first-letter-opacity-float-001.html');
  const [line, two] = Object.values(roots.at(-1).children);
  assert.deepEqual(read(line), ['P', 'rgba(0, 0, 0, 0.5)', 'ASS']);
  assert.equal(two._text, undefined);
});

test('live: capitals as css-text-3 makes them, not as Chromium does behind a first letter', live, async () => {
  const { roots } = await baked('css/css-pseudo/first-letter-capitalize-supplementary-char.html');
  assert.deepEqual(read(roots.at(-1)), ['\u{1D400}', GREEN, 'bc Def']);
});

test('live: what Chromium leaves out of the letter: the Dutch ij, and a letter behind punctuation and a space', live, async () => {
  const digraph = (await baked('css/css-pseudo/first-letter-digraph.html')).roots;
  const letters = digraph.flatMap((r) => Object.values(r.children ?? {})).map((p) => read(p)[0]);
  assert.deepEqual(letters, ['IJ', 'ij', '“IJ', 'IJ', 'IJ', 'I', 'i', '“I', 'I']);
  const spaced = (await baked('css/css-pseudo/first-letter-punctuation-and-space.html')).roots;
  assert.deepEqual(spaced.slice(1).map((r) => read(r)[0]), ['– T', '« T', '«\u00a0T']);
});

test('live: a floated letter eats the space behind it, also across comments', live, async () => {
  const { roots } = await baked('css/css-pseudo/first-letter-and-whitespace.html');
  const text = (c) => (c._runs ? c._runs.map((r) => r.text ?? c.children[r.child]._text).join('') : c._text);
  assert.deepEqual(roots.slice(1).map((c) => text(c).trim()), ['AA', 'AA', 'B B', 'B B', 'AAB B', 'AAB B']);
});

test('live: an image value arrives whole', live, async () => {
  const { roots } = await baked('css/css-pseudo/first-letter-background-image.html');
  const image = Object.values(roots[0].children)[0].properties['background-image'];
  assert.match(image, /^url\('data:image\/png;base64,[^&]*'\)$/);
});
