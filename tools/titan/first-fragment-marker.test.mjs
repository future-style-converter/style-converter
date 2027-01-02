// tools/titan/first-fragment-marker.test.mjs — pins for inline list items on a rewritten page (wave 57). Live only: they
// need the WPT checkout and the bucket index, like the live half of first-fragment-letter.test.mjs.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { firstFragmentFixture } from './first-fragment-bake.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { extractFixture } from './extract-fixture.mjs';

const HERE = fileURLToPath(new URL('.', import.meta.url));
const WPT = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const live = { skip: existsSync(join(WPT, 'css/css-pseudo')) && existsSync(join(HERE, 'wpt-buckets.json')) ? false : 'WPT corpus or bucket index not present' };
after(() => closePostLoadBrowser());               // one browser for the file

/** One corpus test → the lists of its fixture as lists of items. */
async function lists(rel) {
  const { fixture } = await extractFixture(rel);
  const outcome = await firstFragmentFixture(fixture, rel);
  assert.equal(outcome.status, 'baked', `${rel}: ${outcome.reason}`);
  // Wave 64: lists that stand side by side are held by the box of <body>.
  return Object.values(fixture.components).flatMap((c) => (/^[ou]l$/.test(c._tag) ? [c] : Object.values(c.children ?? {}))).filter((c) => /^[ou]l$/.test(c._tag)).map((l) => Object.values(l.children));
}
/** All text of a component in page order. */
const text = (c) => (c._runs ? c._runs.map((r) => r.text ?? text(c.children[r.child])).join('')
  : (c._text ?? '') + Object.values(c.children ?? {}).map(text).join(''));
const flat = (c) => [c, ...Object.values(c.children ?? {}).flatMap(flat)];

test('live: an inside marker is text at the start of the item, in the ink of the item', live, async () => {
  const [ol, ul] = await lists('css/css-pseudo/first-letter-exclude-inline-marker.html');
  for (const li of [...ol, ...ul]) {
    assert.equal(text(li), 'marker itemafter');
    assert.deepEqual(flat(li).filter((c) => c.properties.color === 'rgb(0, 128, 0)').map((c) => c._text), ['i']);
    assert.ok(flat(li).slice(1).every((c) => !/list-item/.test(c.properties.display ?? '')), 'no inline list item is left');
  }
});

test('live: a list item that holds a list item counts twice', live, async () => {
  for (const t of ['inline-marker', 'inline-child-marker', 'block-child-marker']) {
    const [ol, ul] = await lists(`css/css-pseudo/first-letter-exclude-${t}.html`);
    assert.deepEqual(ol.map((li) => li._attrs?.value), [undefined, '3'], t);
    assert.deepEqual(ul.map((li) => li._attrs?.value), [undefined, undefined], `${t}: bullets have no number to correct`);
  }
});

test('live: an outside marker hangs in front of the item by its own width', live, async () => {
  const marker = (li) => flat(li).find((c) => c._text === 'marker');
  const outside = (await lists('css/css-pseudo/first-letter-exclude-inline-marker.html')).slice(2).flat();
  const inside = (await lists('css/css-pseudo/first-letter-exclude-inline-child-marker.html')).slice(4).flat();
  for (const li of [...outside, ...inside]) {
    assert.equal(marker(li).properties.position, 'absolute');
    assert.ok(Math.abs(parseFloat(marker(li).properties['margin-left']) + 57.5) < 1);
  }
  // The rest of the line is a block beside the marker, in the box the marker's place is counted from.
  const origin = (li) => Object.values(li.children)[0];
  assert.deepEqual(outside.map((li) => [li.properties.position, Object.values(li.children)[1]._text]), Array(4).fill(['relative', 'temafter']));
  assert.deepEqual(inside.map(origin).map((o) => [o.properties.position, o.properties.display, Object.values(o.children)[1]._text]),
    Array(4).fill(['relative', 'inline-block', 'itemafter']));
});

test('live: the inside marker of a block item that is no <li> is text on the line of its first letter', live, async () => {
  const rows = (await lists('css/css-pseudo/first-letter-exclude-block-child-marker.html')).flat();
  assert.equal(rows.length, 8);
  for (const li of rows) {
    const [item] = Object.values(li.children);
    assert.deepEqual([text(item), item.properties.display], ['marker item', 'block']);
    assert.equal(text(li), 'marker itemafter');
  }
});
