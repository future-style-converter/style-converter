// tools/titan/post-load-live-bags.test.mjs — wave 58: declarations a script changed.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { delivered, skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { adoptLiveBags } from './post-load-live-bags.mjs';

after(() => closePostLoadBrowser());
const one = (cmp) => new Map([['a', cmp]]);

test('bags: changed, added and removed declarations; an unchanged key keeps its place', () => {
  const cmp = { properties: { color: 'red', float: 'left', 'font-size': '50px' } };
  assert.equal(adoptLiveBags(one(cmp), one({ properties: { 'font-size': '50px', color: 'red', direction: 'rtl' } })), 1);
  assert.deepEqual(Object.entries(cmp.properties), [['color', 'red'], ['font-size', '50px'], ['direction', 'rtl']]);
  assert.equal(adoptLiveBags(one(cmp), one({ properties: { ...cmp.properties } })), 0);
});

test('bags: an animation a script started is not added on top of the value it reached; a stopped one goes', () => {
  const started = { properties: { width: '1px' } };
  assert.equal(adoptLiveBags(one(started), one({ properties: { width: '1px', animation: 'x 1s', 'transition-delay': '1s' } })), 0);
  assert.deepEqual(started.properties, { width: '1px' });
  const stopped = { properties: { animation: 'x 1s' } };
  adoptLiveBags(one(stopped), one({ properties: {} }));
  assert.deepEqual(stopped.properties, {});
});

const DECOR = 'css/css-text-decor/text-decoration';
for (const [name, key, value] of [
  // `green`, in the computed form: the decoration overlay writes the colour last.
  ['color-recalc', 'text-decoration-color', 'rgb(0, 128, 0)'],
  ['line-recalc', 'text-decoration-line', 'overline'],
  ['style-recalc', 'text-decoration-style', 'dashed'],
]) {
  test(`corpus: ${name} ships the value its script set`, skipLive(`${DECOR}-${name}.html`), async () => {
    const { outcome, all } = await delivered(`${DECOR}-${name}.html`);
    assert.equal(outcome.status, 'extracted');
    assert.equal(all.find((c) => c._text === 'Filler text').properties[key], value);
  });
}

test('corpus: the colour inside a folded <s> follows the script', skipLive(`${DECOR}-color-recalc-002.html`), async () => {
  const { all } = await delivered(`${DECOR}-color-recalc-002.html`);
  assert.deepEqual(all[0]._decorations, [{ line: 'line-through', color: 'green' }]);
});

const GAPS = 'css/css-gaps/flex/flex-gap-decorations-023.html';
test('corpus: gap rules set by a click reach the container', skipLive(GAPS), async () => {
  const { all } = await delivered(GAPS);
  const box = all.find((c) => c.properties.display === 'flex');
  assert.equal(box.properties['column-rule'], '10px solid pink');
  assert.equal(box.properties['row-rule'], '10px solid green');
});
