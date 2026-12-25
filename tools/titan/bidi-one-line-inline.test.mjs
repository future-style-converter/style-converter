// tools/titan/bidi-one-line-inline.test.mjs — wave 56 lane L5 unit U4: an
// inline box reported as several client rects on ONE line is not fragmented.
//
// The walk is Chromium's own, recorded by the bake's in-page walker on
// selectors/dir-style-01a and vendored whole: fixtures/bidi-walks/. No
// browser runs here.

import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { planBidiBake, RUN_ADJACENCY_EPS } from './bidi-bake.mjs';
import { isOneLineInline } from './bidi-one-line-inline.mjs';

const walk = JSON.parse(readFileSync(
  new URL('./fixtures/bidi-walks/dir-style-01a.walk.json', import.meta.url), 'utf8'));
const one = (rects) => isOneLineInline(rects, RUN_ADJACENCY_EPS);

test('U4: dir-style-01a bakes — its eight nested spans are one line', () => {
  // The defect's shape: the outer span reports 8 client rects.
  const span = walk.elements.find((e) => e.path.join('.') === '3.3.0');
  assert.equal(span.rectCount, 8);
  const { bail, plan } = planBidiBake(walk);
  assert.equal(bail, null);
  // The five children of <body> that have a `dir` (or hold one), as in 02a.
  assert.deepEqual(plan.roots.map((r) => r.path.join('.')), ['1', '2', '3', '4', '5']);
  // The union rect is the span's one box: the whole sentence but its stop.
  assert.equal(plan.boxes.find((b) => b.path.join('.') === '3.3.0').props.width, `${span.rect.width}px`);
});

test('U4: the words deeper than the static walker goes are back', () => {
  const { plan } = planBidiBake(walk);
  // Row `3.3` (ltr) and row `4.3` (rtl): every word of the sentence, once.
  for (const [row, last] of [['3.3', 'ltr'], ['4.3', 'rtl']]) {
    const words = plan.runs.filter((r) => r.ownerPath.join('.').startsWith(`${row}.`)).map((r) => r.text);
    assert.deepEqual([...words].sort(),
      ['Every', 'element', 'in', 'inherit', last, 'should', 'this', 'word'].sort());
  }
});

test('U4: a real split still reads as fragmented', () => {
  const q = (x, y, w, h = 20) => ({ x, y, w, h });
  assert.equal(one([q(0, 0, 50), q(50, 0, 30), q(50, 0, 10)]), true);  // abutting + nested
  assert.equal(one([q(80, 0, 20), q(0, 20, 50)]), false);              // two lines
  // Two lines of a tight line-height OVERLAP vertically — still two lines.
  assert.equal(one([q(0, 0, 50, 44), q(50, 20, 50, 44)]), false);
  assert.equal(one([q(0, 0, 50), q(200, 0, 50)]), false);              // a gap: another column
  assert.equal(one([q(0, 0, 50), q(50, 4, 20, 12)]), false);           // another size on the line
  // Unknown shapes are never assumed whole (older walks have no lineRects).
  assert.equal(one(undefined), false);
  assert.equal(one([]), false);
});

test('U4: planBidiBake still bails when the recorded rects are two lines', () => {
  const split = structuredClone(walk);
  const span = split.elements.find((e) => e.path.join('.') === '3.3.0');
  span.lineRects.at(-1).y += 20;       // the last word wrapped
  assert.match(planBidiBake(split).bail, /fragmented inline <span> at 3\.3\.0 \(8 client rects\)/);
});
