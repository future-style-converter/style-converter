// tools/titan/bidi-used-hyphen.test.mjs — wave 57 lane L2 unit U2.
//
// The boxes are the ones Chromium reported for the word of css-text/hyphens/
// hyphenate-character-005 (32px sans-serif, broken at its soft hyphen); the
// advances are its canvas measurements of the rewritten strings.

import test from 'node:test';
import assert from 'node:assert/strict';
import { groupCharRuns, planBidiBake } from './bidi-bake.mjs';
import { restoreUsedHyphens, measureHyphens, hyphenMark } from './bidi-used-hyphen.mjs';

/** One character with its painted box, or without one. */
const ch = (c, x, w, y) => ({ c, rects: w ? [{ x, y, w, h: 37 }] : [{ x, y, w: 0, h: 37 }] });
const WORD = [
  ch('\n', 239.34, 0, 72),
  ch('\u0642', 227.8, 11.56, 72), ch('\u0649', 218.31, 9.5, 72), ch('\u0644', 203.11, 15.22, 72),
  ch('\u00ad', 203.11, 0, 72),
  ch('\u0645', 225.3, 14.06, 116), ch('\u0649', 215.81, 9.5, 116), ch('\u063a', 202.25, 13.58, 116),
  ch('\n', 202.25, 0, 116),
];
const KASHIDA = '\u00a0\u0640';

test('U2: a line broken at a soft hyphen gets the hyphenation string and keeps its joined letters', () => {
  const [first, second] = restoreUsedHyphens(groupCharRuns(WORD), { mark: KASHIDA, widths: [43.87, 37.1] });
  // The mark is back, and the letter before it is told that the word goes on.
  assert.equal(first.text, `\u0642\u0649\u0644\u200d${KASHIDA}`);
  // The right edge — where a right-to-left line starts — did not move.
  assert.equal(first.width, 43.87);
  assert.ok(Math.abs(first.x + first.width - 239.36) < 0.02, `right edge ${first.x + first.width}`);
  // The other half is exactly the run the page painted: a joiner in front of it
  // tears its last letter off on Android (wave57-probe).
  assert.deepEqual(second, groupCharRuns(WORD)[1]);
  assert.equal(second.text, '\u0645\u0649\u063a');
  assert.ok(!('hyphenated' in first) && !('hyphenated' in second));
});

test('U2: `auto` in a left-to-right word grows to the right, without a joiner', () => {
  const latin = [ch('a', 10, 5, 0), ch('b', 15, 5, 0), ch('\u00ad', 20, 0, 0), ch('c', 10, 5, 37)];
  const [first, second] = restoreUsedHyphens(groupCharRuns(latin), { mark: hyphenMark('auto'), widths: [14, null] });
  assert.deepEqual([first.text, first.x, first.width], ['ab\u2010', 10, 14]);
  assert.equal(second.text, 'c');
});

test('U2: an unused soft hyphen, a soft hyphen at the very end and an unmeasured mark change nothing', () => {
  // Inside one line the hyphen is invisible: the run keeps its characters.
  const inLine = [ch('a', 10, 5, 0), ch('\u00ad', 15, 0, 0), ch('b', 15, 5, 0)];
  assert.equal(restoreUsedHyphens(groupCharRuns(inLine), { mark: '-', widths: [99] })[0].text, 'a\u00adb');
  // The text node ends: nothing says a line break used the hyphen.
  const atEnd = [ch('a', 10, 5, 0), ch('b', 15, 5, 0), ch('\u00ad', 20, 0, 0)];
  assert.equal(restoreUsedHyphens(groupCharRuns(atEnd), { mark: '-', widths: [99] })[0].text, 'ab\u00ad');
  // A box that jumps sideways on the same line is not a line break either.
  const jump = [ch('a', 10, 5, 0), ch('b', 15, 5, 0), ch('\u00ad', 20, 0, 0), ch('c', 90, 5, 0)];
  assert.equal(restoreUsedHyphens(groupCharRuns(jump), { mark: '-', widths: [99, 99] })[0].text, 'ab\u00ad');
  // No measurement: the baked box is never guessed, and the flag is dropped.
  const [first] = restoreUsedHyphens(groupCharRuns(WORD), null);
  assert.deepEqual([first.text, first.width], ['\u0642\u0649\u0644\u00ad', 36.25]);
  assert.ok(!('hyphenated' in first));
});

test('U2: the computed value is read from its CSSOM spelling', () => {
  assert.equal(hyphenMark(`"${KASHIDA}"`), KASHIDA);
  assert.equal(hyphenMark('"a\\"b\\\\"'), 'a"b\\');
  assert.equal(hyphenMark('"\\2014 "'), '\u2014');
  assert.equal(hyphenMark(undefined), '\u2010');
});

test('U2: measured in the page and planned — the baked run of the real word', async () => {
  const text = { style: { color: 'rgb(0, 0, 0)', letterSpacing: 'normal', wordSpacing: '0px' }, chars: WORD,
    hyphen: { character: `"${KASHIDA}"`, font: '32px sans-serif' } };
  const walk = { elements: [{ path: [1], tag: 'div', rect: { x: 185.97, y: 71, width: 53.39, height: 88 }, rectCount: 1,
    borderLeft: 0, borderTop: 0, display: 'block', position: 'static', decoration: 'none', bidiAffected: true, texts: [text] }] };
  const asked = [];
  // The page answers with the advances Chromium gave for the one rewritten string.
  await measureHyphens({ evaluate: async (_, strings, style) => { asked.push(strings, style.font); return [43.87, null]; } }, walk, groupCharRuns);
  assert.deepEqual(asked, [[`\u0642\u0649\u0644\u200d${KASHIDA}`, null], '32px sans-serif']);
  const { plan } = planBidiBake(walk);
  assert.equal(plan.runs[0].text, `\u0642\u0649\u0644\u200d${KASHIDA}`);
  assert.equal(plan.runs[1].text, '\u0645\u0649\u063a');
  assert.equal(plan.runs[0].props.left, '9.52px');
  assert.equal(plan.runs[0].props.width, '43.87px');
  // The mark is not a right-to-left letter: the run states its direction.
  assert.equal(plan.runs[0].props.direction, 'rtl');
});
