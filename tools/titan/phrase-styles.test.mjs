// tools/titan/phrase-styles.test.mjs — the bold and slanted words of a folded sentence (wave 58, item 58.37), on the
// markup of the named WPT tests.
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { phraseStyles, settleTextStyles } from './phrase-styles.mjs';

/** The first component of a page, with its ranges as they are written. */
const first = (body, css = '') => {
  const { components } = buildComponents(`<body>${body}</body>`, parseCss(css), 'p');
  settleTextStyles(components);
  return components.p__0;
};
/** The styled words themselves, which is what a reader sees. */
const words = (c) => (c._textStyles ?? []).map((s) => [c._text.slice(s.start, s.end), s.fontWeight, s.fontStyle]);

test('css-text-decor/text-decoration-subelements-003: "extra" is slanted', () => {
  const p = first(`<p>Test passes if all the text below has a continuous blue underline,
        and the raised word “underlined” has an <i>extra</i> green underline.</p>`, 'p { margin: 0; padding: 1em; }');
  assert.deepEqual(words(p), [['extra', undefined, 'italic']]);
});

test('the sentence of some 300 tests: "no red" is bold', () => {
  const p = first('<p>Test passes if there is a filled green square and <strong>no red</strong>.</p>');
  assert.deepEqual(p._textStyles, [{ start: 50, end: 56, fontWeight: 'bolder' }]);
  assert.deepEqual(words(p), [['no red', 'bolder', undefined]]);
});

test('css-values/calc-size/calc-size-flex-008: the unclosed <p> also holds a <style>', () => {
  const p = first('<p>Test passes if there is a filled green square and <strong>no red</strong>.\n<style>#flex { width: 100px }</style>\n<div></div>');
  assert.deepEqual(words(p), [['no red', 'bolder', undefined]]);
});

test('several elements, and one inside another', () => {
  assert.deepEqual(words(first('<p>a <b>bold</b> <em>slanted</em></p>')),
    [['bold', 'bolder', undefined], ['slanted', undefined, 'italic']]);
  // Nested ones are cut at every edge, so that the ranges stand side by side.
  const text = 'a bold both';
  const ranges = phraseStyles('a <b>bold <i>both</i></b>', text, false, (s) => s);
  assert.deepEqual(ranges.map((r) => [text.slice(r.start, r.end), r.fontWeight, r.fontStyle]),
    [['bold ', 'bolder', undefined], ['both', 'bolder', 'italic']]);
});

test('an element that keeps its own component is not listed on the parent', () => {
  // A rule of its own makes <strong> a child: its weight rides on that child.
  const p = first('<p>there is <strong>no red</strong></p>', 'strong { color: green }');
  assert.equal(p._textStyles, undefined);
});

test('a sentence without such words, and white space that folds away', () => {
  assert.equal(phraseStyles('no <span>red</span>', 'no red', false, (s) => s), null);
  assert.equal(first('<p>no <strong> </strong>red</p>')._textStyles, undefined);
});

test('ranges of a text that a later pass replaced are given up, not misplaced', () => {
  const components = { a: { _text: '1. no red', _textStyles: { of: 'no red', ranges: [{ start: 0, end: 2, fontWeight: 'bolder' }] } } };
  assert.equal(settleTextStyles(components), 1);
  assert.equal('_textStyles' in components.a, false);
});

// Wave 59 (phrase-runs.mjs). SEEN FAILING without the split: the words stayed upright, `_runs` had one text before the <br>.
test('css-text-decor/text-decoration-skip-spaces-001: slanted words before a <br> are an <em> in the line', () => {
  const p = first(`<p>
    Test passes if there is an blue underline below orange letters A through F below, <em>but no further</em>.<br>
    (Note: a small orange line to the left of A and the right of “F” is OK.)</p>`);
  const order = p._runs.map((r) => r.text ?? `<${p.children[r.child]._tag}>${p.children[r.child]._text ?? ''}`);
  assert.deepEqual(order, ['Test passes if there is an blue underline below orange letters A through F below, ',
    '<em>but no further', '.', '<br>', ' (Note: a small orange line to the left of A and the right of “F” is OK.)']);
  // The native runtimes join the line only when the children stand in the order of its pieces.
  assert.deepEqual(Object.keys(p.children), p._runs.flatMap((r) => r.child ?? []));
  assert.equal(p._textStyles, undefined);
});

test('bold words before a <br> are a <strong> of the line (wave 60: both phones join one since wave 59)', () => {
  // From the opening hours of one of wave 60's ordinary pages: the names of the days were not bold.
  const p = first('<p>there is <strong>no red</strong>.<br>None.</p>');
  const kids = Object.values(p.children);
  assert.deepEqual(p._runs.map((r) => r.text ?? p.children[r.child]._text ?? '|'), ['there is ', 'no red', '.', '|', 'None.']);
  assert.deepEqual([kids[0]._tag, kids[0].properties], ['strong', {}]);
  assert.equal(p._textStyles, undefined);
});
