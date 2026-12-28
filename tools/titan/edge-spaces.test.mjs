// edge-spaces.test.mjs — the space just inside the tag of an inline element (wave 60).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { keepEdgeSpaces } from './edge-spaces.mjs';
import { existsSync } from 'node:fs';
import { buildComponents, extractFixture, parseCss } from './extract-fixture.mjs';

/** The first component of a body, with the spaces given back. */
const first = (body, css = 'b,a{color:red}') => {
  const { components } = buildComponents(`<body>${body}</body>`, parseCss(css), 't');
  const added = keepEdgeSpaces(components);
  return { added, c: components.t__0 };
};
const line = ({ c }) => c._runs.map((r) => r.text ?? c.children[r.child]._text).join('|');

test('between an element and a text', () => {
  assert.equal(line(first('<p><b>Note: </b>text</p>')), 'Note:| text');
  assert.equal(line(first('<p>see<a href="#"> link </a>here</p>')), 'see |link| here');
  assert.equal(first('<p><b>Note: </b>text</p>').c._text, ' text');                 // the texts of the line, joined
});

test('between two elements of a line', () => {
  assert.equal(line(first('<p>a <b>one </b><b>two</b></p>')), 'a |one| |two');
  const { c, added } = first('<p><b>one </b><b>two</b><b> three</b></p>');
  assert.equal(added, 2);
  assert.deepEqual(Object.values(c.children).map((k) => k._role), ['ws-after', 'ws-after', undefined]);
});

test('a second space collapses, the ends of the line hold none', () => {
  assert.equal(line(first('<p>a <b> one </b> b</p>')), 'a |one| b');
  assert.equal(first('<p><b> one </b> <b> two </b></p>').added, 0);                 // marked already
  assert.equal(first('<p><b> one </b></p>').added, 0);
});

test('where no line is, nothing is added', () => {
  assert.equal(first('<p><b>one </b><b>two</b></p>', 'p{display:flex} b{color:red}').added, 0);
  assert.equal(first('<p><b>one </b><b>two</b></p>', 'b{display:block}').added, 0);
  assert.equal(first('<p><b>one </b><b>two</b></p>', 'b{float:left}').added, 0);
  assert.equal(first('<p><b>one </b>two</p>', 'p{white-space:pre} b{color:red}').added, 0);
});

/** What the reader of the page sees: the texts of a line in order, `|` where a new element begins. */
const words = (c) => (c._runs ? c._runs.map((r) => r.text ?? words(c.children[r.child]))
  : [c._text ?? '', ...Object.values(c.children ?? {}).map((k) => words(k) + (k._role === 'ws-after' ? ' ' : ''))]).join('');
const read = (body, css = 'b,a,i,em,span{color:red}') => words(first(body, css).c);

test('a line with more than one element', () => {
  // The mark `ws-after` on the first element says that white space follows somewhere before the next one; it is no space.
  assert.equal(read('<p><b>Note: </b>text and <i>more</i> text</p>'), 'Note: text and more text');
  assert.equal(read('<p><a href="#">More </a>about it, <a href="#">here</a> too</p>'), 'More about it, here too');
  assert.equal(read('<li><b>Label:\n</b>value and <b>Tab:</b> x</li>'), 'Label: value and Tab: x');
  assert.equal(read('<p>text <a href="#">link </a><b> bold</b> , text</p>'), 'text link bold , text');
  assert.equal(read('<p>a<span> </span>b and <i>c</i></p>'), 'a b and c');
});

test('an element with elements in it: the space at its end belongs to the line outside', () => {
  assert.equal(read('<p><b>bold <i>both </i></b>plain</p>'), 'bold both plain');
  assert.equal(read('<p>a<b><i> x</i> y</b></p>'), 'a x y');
  assert.equal(read('<p><b><i>x</i> </b>z</p>'), 'x z');
  assert.equal(read('<p><b>bold <i>both </i></b> plain</p>'), 'bold both plain');
  assert.equal(read('<p><a href="#"><b>One </b></a><a href="#">two</a></p>'), 'One two');
});

test('one space where three stand, none at a line break, a block or generated text', () => {
  assert.equal(read('<p>a <span> </span> <b> x</b></p>'), 'a x');
  assert.equal(read('<p>x <i class="icon"></i> y</p>'), 'x y');
  assert.equal(read('<p><i>x</i><span> </span><b>y</b></p>'), 'x y');
  assert.equal(read('<p>text <b>x </b><br> y</p>'), 'text x y');
  assert.equal(read('<p>one<b>x </b><br><i> y</i></p>'), 'onexy');
  assert.equal(read('<p>a<b>x </b>y</p>', 'b{color:red} b::after{content:"!"}'), 'axy');
  assert.equal(read('<p>a<q>x </q>y</p>', 'q{color:red}'), 'axy');
});

test('beside a picture or a button', () => {
  assert.equal(first('<p><b>x </b><img src="a.png"></p>').c.children.t__0__0._role, 'ws-after');
  assert.equal(first('<a href="#"><img src="a.png"><span> Home</span></a>', 'span{color:red}').c.children.t__0__0._role, 'ws-after');
});

test('loose words of the body and the elements beside them', () => {
  const { components } = buildComponents('<body><i>a</i>one<b> two </b>three<div>x</div></body>', parseCss('b,i{color:red}'), 't');
  assert.equal(keepEdgeSpaces(components), 2);
  assert.equal(components.t__1._role, 'ws-after');
});

test('loose words: no space before a full stop', () => {
  const { components } = buildComponents('<body>some <i>words</i>.\n<p>x</p></body>', parseCss('i{color:red}'), 't');
  keepEdgeSpaces(components);
  assert.equal(components.t__0._role, undefined);
});

test('inherit-computed-001: of the two spaces around an empty <em> one stays', async (t) => {
  if (!existsSync(new URL('../wpt/css/CSS2/cascade/inherit-computed-001.html', import.meta.url))) { t.skip('corpus absent'); return; }
  const { fixture } = await extractFixture('css/CSS2/cascade/inherit-computed-001.html');
  assert.equal(keepEdgeSpaces(fixture.components), 1);
  const line = Object.values(fixture.components).find((c) => c._runs);
  assert.deepEqual(line._runs.slice(-3).map((r) => r.text ?? 'em'), [' size ', 'em', 'and there is no red.']);
});
