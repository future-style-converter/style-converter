// tools/titan/first-fragment-line.test.mjs — pins for the wave-57 first-line pass (same two halves as
// first-fragment-letter.test.mjs: the live ones need the WPT checkout and the bucket index).
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { firstFragmentTrigger, firstFragmentFixture } from './first-fragment-bake.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { extractFixture } from './extract-fixture.mjs';

const HERE = fileURLToPath(new URL('.', import.meta.url));
const WPT = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const live = { skip: existsSync(join(WPT, 'css/css-pseudo')) && existsSync(join(HERE, 'wpt-buckets.json')) ? false : 'WPT corpus or bucket index not present' };
after(() => closePostLoadBrowser());               // one browser for the file

/** One corpus test → its fixture's components after the pass, which must have written them. */
async function baked(rel) {
  const { fixture } = await extractFixture(rel);
  const outcome = await firstFragmentFixture(fixture, rel);
  assert.equal(outcome.status, 'baked', `${rel}: ${outcome.reason}`);
  return Object.values(fixture.components);
}
const kids = (c) => Object.values(c.children ?? {});

test('trigger: a first-line rule asks for the pass, a word that only looks like it does not', () => {
  assert.deepEqual(firstFragmentTrigger('<style>p::first-line { color: red }</style><p>x'), { decline: null });
  assert.equal(firstFragmentTrigger('<style>.first-line { color: red }</style><p>x'), null);
});

test('live: a soft line end is written where the styled line ends (first-line-line-height-001)', live, async () => {
  const [div] = await baked('css/css-pseudo/first-line-line-height-001.html');
  const [line, br] = kids(div);
  assert.equal(line._text, 'Lorem ipsum dolor');
  assert.deepEqual([line.properties['font-size'], line.properties['line-height'], line.properties['background-color']], ['40px', '80px', 'rgb(255, 255, 0)']);
  assert.equal(br._tag, 'br');
  assert.match(div._text, /^sit amet, /, 'the space at the line end is gone');
});

test('live: an inside marker stands in the line, an outside marker does not (first-line-and-marker)', live, async () => {
  const [inside, outside] = (await baked('css/css-pseudo/first-line-and-marker.html')).slice(0, 2);
  const line = (li) => kids(li).map((k) => [k._text, k.properties['background-color']]);
  assert.deepEqual(kids(inside).flatMap(line), ['1. inside decimal', '2. inside string', '3. inside content'].map((t) => [t, 'rgb(0, 255, 255)']));
  assert.deepEqual(kids(outside).flatMap(line), ['outside decimal', 'outside string', 'outside content'].map((t) => [t, 'rgb(0, 255, 255)']));
  // The text says the number, so the list must not: neither by its type nor by a ::marker of its own.
  for (const li of kids(inside)) assert.deepEqual([li.properties['list-style-type'], li._pseudo?.marker], ['none', undefined]);
});

test('live: a child of the line takes its currentcolor from the line, line two does not (currentcolor-003)', live, async () => {
  const [, two, one] = await baked('css/css-color/currentcolor-003.html');
  const colour = (k) => k.properties.color ?? 'inherited';
  assert.deepEqual(kids(two).filter((k) => k._tag !== 'br').map((k) => [k._text, colour(k)]), [['Lorem ipsum', 'rgb(0, 128, 0)'], ['dolor amet.', 'inherited']]);
  assert.deepEqual(kids(one).map(colour), ['rgb(0, 128, 0)'], 'a block of one line has no line element: its text says it');
});

test('live: a one-line block keeps its text in one piece (display-inline-dynamic-001)', live, async () => {
  const div = (await baked('css/css-display/display-inline-dynamic-001.html')).at(-1);
  assert.equal(div.properties.color, 'rgb(0, 128, 0)');
  assert.ok(!('float' in div.properties) && !JSON.stringify(div).includes('"br"'));
});

test('live: a transition half way is written with the value it is drawn with (first-line-inherited-no-transition)', live, async () => {
  const [p] = await baked('css/css-pseudo/first-line-inherited-no-transition.html');
  const [first, , second] = kids(p);
  assert.deepEqual([first._text, first.properties['font-weight']], ['Should be bold', '700']);
  assert.deepEqual([second._text, second.properties['font-weight']], ['Should not be bold', undefined]);
});

test('live: a background half way through its change stays there on both lines (first-line-inherited-with-transition)', live, async () => {
  const [p] = await baked('css/css-pseudo/first-line-inherited-with-transition.html');
  const lines = kids(p).filter((k) => k._tag !== 'br');
  assert.deepEqual(lines.map((k) => [k._text, k.properties['background-color']]), [['Orange on green', 'rgb(0, 128, 0)'], ['Black on green', 'rgb(0, 128, 0)']]);
});

test('live: a one-line block gives the values to the element its text stands in (display-contents-first-line-001)', live, async () => {
  const div = (await baked('css/css-display/display-contents-first-line-001.html')).at(-1);
  const [contents] = kids(div);
  assert.deepEqual([contents._text, contents.properties.display, contents.properties.color, div.properties.color], ['PASS', 'contents', 'rgb(0, 128, 0)', undefined]);
});
