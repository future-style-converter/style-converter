// tools/titan/generated-space.test.mjs — wave 57 probe repair: the word space
// that stood between two parts of one line and was trimmed off with the text.
//
// The documents are the corpus's own, quoted so the suite runs without the WPT
// checkout, and go through the extractor's real component builder.

import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { bakeGeneratedContentText } from './generated-content-bake.mjs';
import { joinContentsTexts } from './contents-texts.mjs';
import { keepGeneratedSpaces } from './generated-space.mjs';

/** The components of one document after the text bake and both line passes, in the batch's order. */
function built(html, css = '') {
  const { components } = buildComponents(`<body>${html}</body>`, parseCss(css), 't');
  bakeGeneratedContentText(components);                                        // `content: "two"` → `_text`
  joinContentsTexts({ components });
  keepGeneratedSpaces(components);
  return components;
}

test('display-contents-whitespace-inside-inline: the space of a box-less element is the word space', () => {
  const c = built('<span>Foo<div style="display: contents"> </div>bar</span>');
  assert.deepEqual(c.t__0, { properties: {}, _tag: 'span', _text: 'Foo bar' });
});

test('an empty box-less element adds no space, and one at the end of the line changes nothing', () => {
  // Nothing in it: the two texts touch in the browser, and today's shape draws that.
  const empty = built('<span>Foo<div style="display: contents"></div>bar</span>').t__0;
  assert.deepEqual([empty._text, empty._runs.length], ['Foobar', 3]);
  // The space hangs at the end of the line and is removed there (css-text-3 §4.1.2).
  const last = built('<span>Foo<div style="display: contents"> </div></span>').t__0;
  assert.equal(last._text, 'Foo');
  assert.equal(Object.keys(last.children).length, 1);
});

// The tree css-pseudo/before-preceding-whitespace-dynamic has once its script ran.
const TWO = 'div::before { content: "two" }';

test('before-preceding-whitespace-dynamic: one space between ::before and the text', () => {
  assert.equal(built('<div> <span>words</span></div>', TWO).t__0._text, ' words');
  // However much white space the source has, it collapses to one.
  assert.equal(built('<div>\n   words\n</div>', TWO).t__0._text, ' words');
  // Without white space in the source the words touch.
  assert.equal(built('<div>words</div>', TWO).t__0._text, 'words');
});

test('the same before ::after, at any depth', () => {
  const c = built('<section><div>two </div></section>', 'div::after { content: "words" }');
  assert.equal(c.t__0.children.t__0__0._text, 'two ');
});

test('no space where it would show twice or open a line', () => {
  const text = (css) => built('<div> words </div>', css).t__0._text;
  assert.equal(text(''), 'words');                                             // the text is the whole line
  assert.equal(text('div::before { content: "" }'), 'words');                  // no glyph before it
  assert.equal(text('div::before { content: "1. " }'), 'words');               // css-lists counters bake their own
  assert.equal(text('div::after { content: " 1" }'), 'words');
  // Two items of a flex or grid container are never on one line.
  for (const d of ['flex', 'inline-flex', 'grid', 'inline-grid', 'block flex']) {
    assert.equal(text(`${TWO} div { display: ${d} }`), 'words', d);
  }
  assert.equal(text(`${TWO} div { display: inline-block }`), ' words');
  // wave 60: out of the line, or on one of its own, there is no space to give back.
  for (const d of ['position: absolute', 'float: left', 'display: block']) {
    assert.equal(text(`div::before { content: "B"; ${d} }`), 'words', d);
  }
});

test('scope-pseudo-element: a sized inline-block box is a member of the line too', () => {
  const box = 'display: inline-block; width: 20px; height: 20px; background-color: tomato';
  const text = (html, css) => built(html, css).t__0._text;
  assert.equal(text('<main>\n  Foo\n</main>', `main::before { content: "B"; ${box} }`), ' Foo');
  assert.equal(text('<main>\n  Foo\n</main>', `main::after { content: "A"; ${box} }`), 'Foo ');
  // wave 60: an empty box, more words and a margin too. A list with a drawn bullet before every item is made that way.
  assert.equal(text('<main> Foo </main>', `main::before { content: ""; ${box} }`), ' Foo');
  assert.equal(text('<main> Foo bar </main>', `main::before { content: "B"; ${box} }`), ' Foo bar');
  assert.equal(text('<main> Foo </main>', `main::before { content: "B"; margin: 1px; ${box} }`), ' Foo');
  assert.equal(text('<main> Foo </main>', 'main::before { content: "\\2713"; color: green; font-weight: bold }'), ' Foo');
});
