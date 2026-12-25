// Pins for marker-string-bake.mjs (wave 56, lane L4 U4): a `::marker` whose content is
// one string becomes the item's own `list-style-type` string, and nothing else moves.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { bakeMarkerStrings, isListItem, leaksInto } from './marker-string-bake.mjs';
import { bakeCounterStyles } from './counter-style-bake.mjs';

// One `<li>` (or any box) with a `::marker` bag, as extract-fixture writes it.
const item = (marker, extra = {}) => ({
  _tag: 'li', properties: {}, _text: 'item', _pseudo: { marker: { properties: marker } }, ...extra,
});
// The smallest fixture: one list holding the given items.
const list = (...items) => ({ components: { l: { _tag: 'ol', properties: {}, children: { ...items } } } });

test('a lone string moves to the item and the emptied bag goes away', () => {
  const li = item({ content: "'::marker '" });
  assert.equal(bakeMarkerStrings(list(li)), 1);
  assert.equal(li.properties['list-style-type'], "'::marker '");
  assert.equal(li._pseudo, undefined);
});

test('other ::marker declarations and other pseudos survive', () => {
  const li = item({ content: '"M"', color: 'red' });
  li._pseudo.before = { properties: { content: '"x"' } };
  bakeMarkerStrings(list(li));
  assert.deepEqual(li._pseudo, { marker: { properties: { color: 'red' } }, before: { properties: { content: '"x"' } } });
});

test('non-strings, image markers and non-list-items are untouched', () => {
  const cases = [
    item({ content: 'none' }), item({ content: 'normal' }), item({ color: 'red' }),
    item({ content: 'counter(x) ". "' }), item({ content: '"a" "b"' }), item({ content: '"a' }),
    item({ content: '"M"' }, { properties: { 'list-style-image': 'url(a.png)' } }),
    item({ content: '"M"' }, { properties: { 'list-style': 'url(a.png) inside' } }),
    item({ content: '"M"' }, { properties: { display: 'flex' } }),
    item({ content: '"M"' }, { _tag: 'div' }),
  ];
  for (const li of cases) {
    const before = structuredClone(li);
    assert.equal(bakeMarkerStrings(list(li)), 0, JSON.stringify(before));
    assert.deepEqual(li, before);
  }
});

test('an item whose nested list item would inherit the string is left alone', () => {
  // `::marker` is not inherited, `list-style-type` is: the inner box would repaint.
  const inner = { _tag: 'div', properties: { display: 'list-item' }, children: {} };
  const li = item({ content: '"M"' }, { children: { w: { _tag: 'div', properties: {}, children: { inner } } } });
  assert.equal(leaksInto(li), true);
  assert.equal(bakeMarkerStrings(list(li)), 0);
  // A nested list resets the type in the UA sheet; an own declaration resets it too.
  assert.equal(leaksInto({ children: { u: { _tag: 'ul', properties: {}, children: { a: { _tag: 'li', properties: {} } } } } }), false);
  inner.properties['list-style-type'] = 'disc';
  assert.equal(leaksInto(li), false);
  assert.equal(isListItem({ _tag: 'span', properties: { display: 'inline list-item' } }), true);
});

test('the counter bake counts a string type as out of scope, not as declined', () => {
  const fx = list({ _tag: 'li', properties: { 'list-style-type': '"2. "' }, _text: 'x' });
  fx._wpt = { lossy: false };
  assert.deepEqual(bakeCounterStyles(fx, ''), { status: 'baked', stamped: 0, declined: 0 });
  assert.equal(fx._wpt.lossy, false);
});

// The corpus is not checked into every environment.
const STEM = 'css/css-pseudo/first-letter-skip-marker.html';
const SRC = new URL(`../wpt/${STEM}`, import.meta.url);
test('corpus: first-letter-skip-marker names its marker string on all four items', { skip: !fs.existsSync(SRC) }, async (t) => {
  const { extractFixture } = await import('./extract-fixture.mjs');
  let fixture;
  // The bucket file is machine-local too; without it the extractor refuses the test.
  try { ({ fixture } = await extractFixture(STEM)); } catch (e) { if (/bucket/.test(e.message)) return t.skip(e.message); throw e; }
  assert.equal(bakeMarkerStrings(fixture), 2);
  const items = Object.values(fixture.components).flatMap((c) => Object.values(c.children ?? {}));
  assert.deepEqual(items.map((c) => c.properties['list-style-type']), Array(4).fill("'::marker '"));
  assert.ok(items.every((c) => c._pseudo === undefined));
});

test('the extractor runs this pass before the bidi and counter-style bakes', () => {
  const src = fs.readFileSync(new URL('./extract-fixture.mjs', import.meta.url), 'utf8');
  const at = (s) => { const i = src.indexOf(s); assert.ok(i > 0, s); return i; };
  assert.ok(at('bakeMarkerStrings(result.fixture)') < at('bidiBake.bidiBakeFixture(result.fixture'));
  assert.ok(at('bakeMarkerStrings(result.fixture)') < at('counterBake.bakeCounterStyles('));
});
