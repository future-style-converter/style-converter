// tools/titan/anchor-painted-places.test.mjs — an anchor-aligned box is
// delivered where it was painted (wave 58 L17). The numbers are Chromium's for
// css-anchor-position/anchor-center-overflow-001: `inset: 6px`, painted 24 px in.
import test from 'node:test';
import assert from 'node:assert/strict';
import { mergePostLoadIntoFixture } from './post-load-extract.mjs';
import { placeAnchoredBoxes } from './anchor-painted-places.mjs';

const record = (path, delta, over = {}) => ({ path, tag: 'div', anchorInsetDelta: delta,
  styles: { position: 'absolute', top: '6px', left: '6px', right: '6px', bottom: '6px', width: '40px', height: '40px',
    'align-self': 'anchor-center', ...over } });
const fixture = () => ({ _wpt: {}, components: { t__0: { properties: {
  position: 'absolute', inset: '6px', 'place-self': 'anchor-center', 'position-anchor': '--tl', width: '40px', height: '40px' } } } });

test('the painted place replaces the resolved one, and nothing aligns the box again', () => {
  const records = [record([0], [-18, 0])];
  assert.equal(placeAnchoredBoxes(records), true);
  const f = fixture();
  mergePostLoadIntoFixture(f, 't', records);
  assert.deepEqual(f.components.t__0.properties, { position: 'absolute', width: '40px', height: '40px', top: '24px', left: '6px' });
});

test('a page whose insets were right keeps its declarations', () => {
  const f = fixture();
  mergePostLoadIntoFixture(f, 't', [record([0], [0, 0])]);
  assert.equal(f.components.t__0.properties['align-self'], 'anchor-center');
  assert.equal(f.components.t__0.properties['position-anchor'], '--tl');
});

test('one box without a px place, and nothing is changed', () => {
  const records = [record([0], [-18, 0]), record([1], [-18, 0], { width: 'auto' })];
  const before = structuredClone(records);
  assert.equal(placeAnchoredBoxes(records), false);
  assert.deepEqual(records, before);
  // Boxes without an anchor alignment are not looked at.
  assert.equal(placeAnchoredBoxes([record([0], null, { width: 'auto' })]), true);
});

test('anchor-center-overflow-005: the anchor itself stands at the end of its box', () => {
  const anchor = { path: [1], tag: 'div', selfInsetDelta: [0, -70], styles: { position: 'absolute', top: '0px', left: '0px',
    right: '0px', bottom: '0px', width: '20px', height: '20px', 'justify-self': 'end' } };
  const unknown = { ...anchor, path: [2], styles: { ...anchor.styles, width: 'auto' } };
  const records = [record([0], [-18, 0]), anchor, unknown];
  assert.equal(placeAnchoredBoxes(records), true);           // a plain box never keeps the page back
  assert.deepEqual([anchor.styles.left, anchor.styles.right, anchor.anchorPlaced], ['70px', 'auto', true]);
  assert.equal(unknown.anchorPlaced, undefined);
});
