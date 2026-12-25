// tools/titan/bidi-spent-margin.test.mjs — wave 56 lane L5 unit U3: a baked
// nested box does not add its margin to a `left` that already contains it.
//
// The walk is Chromium's own, recorded by the bake's in-page walker on
// css-text/boundary-shaping/boundary-shaping-009 and vendored whole:
// fixtures/bidi-walks/. No browser runs here.

import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { planBidiBake, applyBidiBakePlan } from './bidi-bake.mjs';
import { marginIsSpent, spentMarginProperties, dropMarginSides } from './bidi-spent-margin.mjs';

const walk = JSON.parse(readFileSync(
  new URL('./fixtures/bidi-walks/boundary-shaping__boundary-shaping-009.walk.json', import.meta.url), 'utf8'));
const box = (plan, key) => plan.boxes.find((b) => b.path.join('.') === key);

test('U3: boundary-shaping-009 — exactly the four spans with a margin get `margin: 0`', () => {
  const { bail, plan } = planBidiBake(walk);
  assert.equal(bail, null);
  // `.b` (margin-left) is rows 1 and 3, `.d` (margin-right) rows 5 and 7; the
  // `.a` / `.c` spans carry padding only and keep their exact old props.
  assert.deepEqual(plan.boxes.filter((b) => 'margin' in b.props).map((b) => b.path.join('.')),
    ['1.0', '3.0', '5.0', '7.0']);
  assert.ok(plan.boxes.some((b) => b.path.join('.') === '0.0'));
  // A root stays in flow, where its margins still place it.
  assert.equal(plan.roots.some((r) => 'margin' in r.props), false);
});

test('U3: the 10px stays in `left` once — Arabic pieces 10px apart, as Chromium laid them', () => {
  const { plan } = planBidiBake(walk);
  // Row 1 (dir=ltr): `.b` is the first word in logical order, so it paints on
  // the right; `عليكم` follows it on the left.
  const span = box(plan, '1.0');
  const word = plan.runs.find((r) => r.ownerPath.join('.') === '1');
  const gap = parseFloat(span.props.left) - (parseFloat(word.props.left) + parseFloat(word.props.width));
  // Ink-box gap: the 10px margin, give or take the rounding of two boxes. The
  // component used to add its own 10px on top of this.
  assert.ok(Math.abs(gap - 10) < 0.1, `gap ${gap}`);
});

test('U3: the authored longhand leaves the component with the shorthand\'s arrival', () => {
  const { plan } = planBidiBake(walk);
  // The static component of row 1, as the extractor builds it.
  const id = 'boundary-shaping__boundary-shaping-009__1';
  const fixture = { _wpt: {}, components: { [id]: { id, properties: { 'text-align': 'center' }, children: {
    [`${id}__0`]: { id: `${id}__0`, properties: { 'margin-left': '10px' }, _text: 'x' } } } } };
  applyBidiBakePlan(fixture, 'boundary-shaping__boundary-shaping-009',
    { roots: [], boxes: [box(plan, '1.0')], hides: [], runs: [] });
  const props = fixture.components[id].children[`${id}__0`].properties;
  assert.deepEqual(Object.keys(props).filter((k) => k.startsWith('margin')), ['margin']);
  assert.equal(props.margin, '0');
});

test('U3: zero, unrecorded and unrelated margins change nothing', () => {
  assert.equal(marginIsSpent({ margin: [0, 0, 0, 0] }), false);
  assert.equal(marginIsSpent({}), false);                        // an older walk record
  assert.deepEqual(spentMarginProperties({ margin: [0, 0, 0, 0] }), {});
  // Without a planned shorthand no key is dropped (every zero-margin box).
  const kept = { 'margin-left': '0px' };
  dropMarginSides(kept, { left: '0px' });
  assert.deepEqual(kept, { 'margin-left': '0px' });
  // `margin-trim` is not a side of `margin`.
  const trim = { 'margin-trim': 'block', 'margin-inline-start': '3px' };
  dropMarginSides(trim, { margin: '0' });
  assert.deepEqual(trim, { 'margin-trim': 'block' });
});
