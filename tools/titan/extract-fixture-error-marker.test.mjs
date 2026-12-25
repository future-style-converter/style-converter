// extract-fixture-error-marker.test.mjs — wave 57 L15 U6. A word with a browser
// spelling / grammar marker keeps its own box: folded into the line, the marker
// of ONE word was declared on the whole line, and handing that value to the
// browser would underline all of "The quikc brown fox.".
//
// The markup and rules are those of css-text-decor/
// text-decoration-line-grammar-error-color-001.html (and its spelling twin).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

/** The first block of the test, with `line` as the span's decoration line. */
const build = (line) => buildComponents(
  '<body><div>The <span class=test>quikc</span> brown fox.</div></body>',
  parseCss(`span { text-decoration-line: ${line}; } .test { text-decoration-color: rgba(200, 225, 50, 0.75); }`),
  'em').components;

for (const line of ['grammar-error', 'spelling-error']) {
  test(`${line}: the marker stays on its own word, between its two text runs`, () => {
    const c = build(line);
    const host = c['em__0'];
    // The line itself declares no decoration …
    assert.equal(host.properties?.['text-decoration-line'], undefined);
    assert.equal(host._decorations, undefined);
    // … and names the word's box in the middle of the text.
    assert.deepEqual(host._runs.map((r) => r.text ?? 'BOX'), ['The ', 'BOX', ' brown fox.']);
    // The word carries exactly its two declarations.
    const word = Object.values(host.children)[0];
    assert.equal(word._text, 'quikc');
    assert.equal(word.properties['text-decoration-line'], line);
    assert.equal(word.properties['text-decoration-color'], 'rgba(200, 225, 50, 0.75)');
  });
}

// start / end: the part of the text the word's own box covers (wave 57, lane L3).
test('an ordinary underline still folds into the line, with its _decorations entry', () => {
  const host = build('underline')['em__0'];
  assert.equal(host._text, 'The quikc brown fox.');
  assert.deepEqual(host._decorations, [{ line: 'underline', color: 'rgba(200, 225, 50, 0.75)', start: 4, end: 9 }]);
});
