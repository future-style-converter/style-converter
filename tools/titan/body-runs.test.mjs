// tools/titan/body-runs.test.mjs — wave 57 lane L2 unit U3, on the real pages:
// each one is extracted from the corpus and then joined, as the batch does.

import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { extractFixture } from './extract-fixture.mjs';
import { wrapBodyRuns } from './body-runs.mjs';
import { noteTextEdges } from './text-edges.mjs';

const CSS = join(fileURLToPath(new URL('.', import.meta.url)), '../wpt/css');

/** The joined top-level components of a corpus page, without the body root;
 *  null (and a skip) in a checkout without the corpus. */
async function page(t, rel) {
  if (!existsSync(join(CSS, rel))) { t.skip(`corpus absent: ${rel}`); return null; }
  const { fixture } = await extractFixture(`css/${rel}`);
  const wrapped = wrapBodyRuns(fixture);
  return { wrapped, list: Object.entries(fixture.components).filter(([, c]) => c._role !== 'body-root') };
}

test('U3 boundary-shaping-001: of + f + ice is the word "office" in the body font', async (t) => {
  const p = await page(t, 'css-text/boundary-shaping/boundary-shaping-001.html');
  if (!p) return;
  assert.equal(p.list.length, 1);
  const [[, host]] = p.list;
  // The span only restates initial values, so it is three more letters.
  assert.equal(host._text, 'office');
  assert.equal(host.children, undefined);
  assert.equal(host.properties['font-family'], 'test');
  assert.equal(host.properties['font-size'], '36px');
});

test('U3 boundary-shaping-004: a member with a margin stays an element, on the same line', async (t) => {
  const p = await page(t, 'css-text/boundary-shaping/boundary-shaping-004.html');
  if (!p) return;
  const [[, host]] = p.list;
  const f = 'boundary-shaping__boundary-shaping-004__0';
  assert.equal(p.list.length, 1);
  assert.deepEqual(host._runs, [{ text: 'of' }, { child: f }, { text: 'ice' }]);
  assert.equal(host._text, 'ofice');
  // The font sits once, on the block: the native runtimes join only members
  // that say nothing different.
  assert.deepEqual(host.children[f].properties, { 'margin-right': '10px' });
});

test('U3 before-after-001, details and fieldset: box-less elements join the body text', async (t) => {
  for (const [name, text] of [['before-after-001', 'PASS'], ['details', 'PASS'], ['fieldset', 'PASS']]) {
    const p = await page(t, `css-display/display-contents-${name}.html`);
    if (!p) return;
    const [, last] = p.list.at(-1);
    // `<details>` holds a real `<span>`, folded into the text by the extractor.
    assert.equal(last._text, text, name);
    assert.ok(!last.children, name);
  }
});

test('U3 attr-style-sharing-1: the space between two elements is kept', async (t) => {
  const p = await page(t, 'css-values/attr-style-sharing-1.html');
  if (!p) return;
  const [[, host]] = p.list;
  assert.equal(p.list.length, 1);
  // `attr()` keeps the first one an element; `not green` follows after a space.
  assert.deepEqual(host._runs.map((r) => r.text ?? '#'), ['#', ' not green']);
});

test('U3: a run that touches something else on its line stays as it was', () => {
  const text = (s) => noteTextEdges({ properties: {}, _text: s }, s);
  const span = { properties: {}, _text: 'f', _tag: 'span' };
  const wraps = (rest, body = {}) => wrapBodyRuns({ components: {
    x__body: { properties: body, _role: 'body-root' }, x__text: text('of'), x__0: span, ...rest } });
  assert.equal(wraps({}), 1);
  assert.equal(wraps({ x__1: { properties: {}, _text: 'block' } }), 1);
  // An inline-block is a member since wave 59, unless it is positioned.
  assert.equal(wraps({ x__1: { properties: { display: 'inline-block' } } }), 1);
  assert.equal(wraps({ x__1: { properties: { display: 'inline-block', position: 'fixed' } } }), 0);
  // An image, a line break, a float: the line goes on.
  assert.equal(wraps({ x__1: { properties: {}, _tag: 'img' } }), 0);
  assert.equal(wraps({ x__1: { properties: {}, _tag: 'br', _role: 'line-break' } }), 0);
  assert.equal(wraps({ x__1: { properties: { float: 'left' } } }), 0);
  // A body whose children are items, or whose lines are vertical.
  assert.equal(wraps({}, { display: 'flex' }), 0);
  assert.equal(wraps({}, { 'writing-mode': 'vertical-rl' }), 0);
  // A text whose cut white space is unknown is never glued to its neighbour.
  assert.equal(wrapBodyRuns({ components: { x__text: { properties: {}, _text: 'of' }, x__0: span } }), 0);
});

test('wave 59 display-contents-before-after-003: P, an inline-flex box and S are one line', async (t) => {
  const p = await page(t, 'css-display/display-contents-before-after-003.html');
  if (!p) return;
  const [, line] = p.list.at(-1);
  const box = 'display-contents-before-after-003__1';
  assert.equal(p.list.length, 2);
  assert.deepEqual(line._runs, [{ text: 'P' }, { child: box }, { text: 'S' }]);
  // The two texts without a box are the box's one item, spelled out for the natives.
  assert.equal(line.children[box]._text, 'AS');
  assert.equal(line.children[box]._pseudo, undefined);
});

test('wave 59: boxes without a text beside them stay separate components', () => {
  const box = () => ({ properties: { display: 'inline-block' }, _text: 'a' });
  assert.equal(wrapBodyRuns({ components: { x__0: box(), x__1: box() } }), 0);
});

test('wave 59 direction-upright-002: the <span> of a flex container is an item, not its text', async (t) => {
  if (!existsSync(join(CSS, 'css-writing-modes/direction-upright-002.html'))) return t.skip('corpus absent');
  const { fixture } = await extractFixture('css/css-writing-modes/direction-upright-002.html');
  const flex = [];
  const visit = (map) => Object.values(map ?? {}).forEach((c) => { if (c.properties?.display === 'flex') flex.push(c); visit(c.children); });
  visit(fixture.components);
  assert.equal(flex.length, 10);
  for (const c of flex) assert.deepEqual([c._text, Object.values(c.children).map((k) => [k._tag, k._text])], ['A', [['span', 'B']]]);
});
