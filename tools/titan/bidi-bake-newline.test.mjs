// tools/titan/bidi-bake-newline.test.mjs — wave 56 lane L5 unit U1: a source
// newline Chromium COLLAPSED into a space is baked as that space.
//
// The walk is Chromium's own, recorded by the bake's in-page walker on
// css-text/hyphens/hyphenate-character-005 (wave 56, refs contract) and
// vendored whole: fixtures/bidi-walks/. No browser runs here.

import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { groupCharRuns, planBidiBake } from './bidi-bake.mjs';

const walk = JSON.parse(readFileSync(
  new URL('./fixtures/bidi-walks/hyphens__hyphenate-character-005.walk.json', import.meta.url), 'utf8'));

test('U1: the recorded walk really carries a newline that owns a 4.5px box', () => {
  // The precondition of the defect — if a re-recorded walk loses it, the pins
  // below would pass without proving anything.
  const chars = walk.elements[0].texts.flatMap((t) => t.chars);
  const boxed = chars.filter((c) => c.c === '\n' && c.rects.some((r) => r.w > 0));
  assert.equal(boxed.length, 1);
  assert.ok(boxed[0].rects[0].w > 4);
});

test('U1: hyphenate-character-005 — `", and shaping is` is one line with a space, never a newline', () => {
  const { bail, plan } = planBidiBake(walk);
  assert.equal(bail, null);
  const texts = plan.runs.map((r) => r.text);
  // `white-space: pre` turns any newline left in a run into a forced break.
  assert.deepEqual(texts.filter((t) => /[\n\r\f]/.test(t)), []);
  const run = plan.runs.find((r) => r.text.endsWith('and shaping is'));
  assert.equal(run.text, '", and shaping is');
  // One 20px line: the box the text must fit is unchanged by the fix.
  assert.equal(run.props.height, '20px');
  assert.equal(run.props['white-space'], 'pre');
});

test('U1: a PRESERVED newline (no positive-width box) still ends the run', () => {
  // `white-space: pre` text: Chromium gives the newline a zero-width rect.
  const at = (c, x, y, w) => ({ c, rects: [{ x, y, w, h: 20 }] });
  const runs = groupCharRuns([at('a', 0, 0, 5), at('\n', 5, 0, 0), at('b', 0, 20, 5)]);
  assert.deepEqual(runs.map((r) => r.text), ['a', 'b']);
});
