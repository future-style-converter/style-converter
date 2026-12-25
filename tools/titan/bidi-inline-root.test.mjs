// tools/titan/bidi-inline-root.test.mjs — wave 56 lane L5 unit U2: an isolated
// inline element directly under <body> hosts its own bake.
//
// The walks are Chromium's own, recorded by the bake's in-page walker on
// css-text/bidi/empty-span-001 (the target) and css-cascade/all-prop-001 (the
// control that must keep declining: it passes on all three platforms today),
// vendored whole: fixtures/bidi-walks/. No browser runs here.

import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { planBidiBake, groupCharRuns, RUN_ADJACENCY_EPS } from './bidi-bake.mjs';
import { isInlineBakeRoot } from './bidi-inline-root.mjs';

const read = (name) => JSON.parse(readFileSync(new URL(`./fixtures/bidi-walks/${name}.walk.json`, import.meta.url), 'utf8'));
const spans = read('bidi__empty-span-001');
const allProp = read('all-prop-001');
const isRoot = (el) => isInlineBakeRoot(el, RUN_ADJACENCY_EPS);

test('U2: empty-span-001 — the twelve <span dir=auto> rows become twelve roots', () => {
  const { bail, plan } = planBidiBake(spans);
  assert.equal(bail, null);
  assert.equal(plan.roots.length, 12);
  for (const { props } of plan.roots) {
    // The used size needs a box that takes one; `top` keeps the 20px line.
    assert.equal(props.display, 'inline-block');
    assert.equal(props['vertical-align'], 'top');
    assert.deepEqual([props.width, props.height, props.direction], ['80.97px', '20px', 'ltr']);
  }
});

test('U2: every row carries the pieces in Chromium\'s own right-to-left order', () => {
  const { plan } = planBidiBake(spans);
  for (const { path } of plan.roots) {
    const row = plan.runs.filter((r) => r.ownerPath.join('.') === path.join('.'))
      .sort((a, b) => parseFloat(a.props.left) - parseFloat(b.props.left));
    // Left to right on screen: `;א` `56` `;` `234` `;1` (the test's own
    // reference), however an empty nested span cut the source text.
    const digits = row.map((r) => r.text).join('').replace(/[^0-9]/g, '');
    assert.equal(digits, '562341', `row ${path}`);
    assert.equal(row[0].props.left, '0px');
    assert.ok(/א/.test(row[0].text) || /א/.test(row[1].text));
  }
});

test('U2: a piece without a strong letter never relies on the stated direction', () => {
  const { plan } = planBidiBake(spans);
  // `1;` painted `;1`: SwiftUI's Text would draw it `1;` whatever `direction`
  // says, so the digit and the semicolon are two runs, the digit on the right.
  assert.equal(plan.runs.some((r) => r.props.direction === 'rtl' && !/\p{L}/u.test(r.text)), false);
  for (const { path } of plan.roots) {
    const row = plan.runs.filter((r) => r.ownerPath.join('.') === path.join('.'));
    assert.deepEqual(row.slice(0, 2).map((r) => [r.text, r.props.left, r.props.direction]),
      [['1', '74.45px', 'ltr'], [';', '69.63px', 'ltr']], `row ${path}`);
  }
  // A letter orders its own neutrals: `א;` stays whole, direction and all.
  assert.ok(plan.runs.some((r) => r.text === 'א;' && r.props.direction === 'rtl'));
});

test('U2: a split bracket keeps its level (it is drawn mirrored), spaces leave no run', () => {
  const at = (c, x) => ({ c, rects: [{ x, y: 0, w: 5, h: 20 }] });
  const runs = groupCharRuns([at('1', 15), at(' ', 10), at('(', 5), at('!', 0)]);
  assert.deepEqual(runs.map((r) => [r.text, r.dir, r.x]), [['1', null, 15], ['(', 'rtl', 5], ['!', null, 0]]);
});

test('U2: a right-to-left run of Latin letters is not split — the override guard still declines', () => {
  // `direction: rtl; unicode-bidi: bidi-override` paints `abc` as `cba`.
  const at = (c, x) => ({ c, rects: [{ x, y: 0, w: 10, h: 20 }] });
  assert.deepEqual(groupCharRuns([at('a', 20), at('b', 10), at('c', 0)]).map((r) => [r.text, r.dir]), [['abc', 'rtl']]);
  // The same through the planner, on the recorded walk: a letter in place of
  // the first row's `1` makes its first piece `a;`, still painted leftward.
  const latin = structuredClone(spans);
  latin.elements.find((e) => e.path.join('.') === '1').texts[0].chars[0].c = 'a';
  assert.match(planBidiBake(latin).bail, /direction-ambiguous run "a;" at 1/);
});

test('U2: all-prop-001 (unicode-bidi: bidi-override) still declines', () => {
  const div = allProp.elements.find((e) => e.path.join('.') === '1');
  assert.equal(div.inlineRoot.unicodeBidi, 'bidi-override');
  assert.equal(isRoot(div), false);
  assert.match(planBidiBake(allProp).bail, /no block-level bake root for <div>/);
});

test('U2: what cannot stand as one atom is refused', () => {
  const span = spans.elements.find((e) => e.path.join('.') === '1');
  assert.equal(isRoot(span), true);
  const edge = structuredClone(span);
  edge.inlineRoot.edges[0] = 4;                                   // a top margin starts to count
  assert.equal(isRoot(edge), false);
  const wrapped = structuredClone(span);
  wrapped.lineRects[0].y += 20;                                   // two lines have no single box
  assert.equal(isRoot(wrapped), false);
  assert.equal(isRoot({ rectCount: 1, display: 'inline' }), false);   // nested / older record
});
