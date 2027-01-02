// tools/titan/unclosed-tags.test.mjs — stray end tags are skipped, an unclosed phrase element keeps its text.
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { UNCLOSED_TEXT_TAGS, adoptsUnclosedText, elementOfEndTag, endTagIsTheChilds, skipStrayEndTag } from './unclosed-tags.mjs';
import {
  INLINE_MERGE_TAGS, extractBodyChildren, extractBodyTreeNested, extractFixture, extractLeadingBodyTextInfo,
} from './extract-fixture.mjs';

// Corpus pins skip on a checkout without the WPT corpus and its bucket index.
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const WPT_DIR = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');
const SHARING = 'css/css-values/attr-style-sharing-2.html';
const STRETCH = 'css/css-position/position-absolute-semi-replaced-stretch-other.html';
const PROPAGATION = 'css/css-text-decor/text-decoration-propagation-04.html';
const BORDERS = 'css/CSS2/borders/border-conflict-style-107.html';
const DISCARD = 'css/css-overflow/line-clamp/discard/discard-multicol-003.html';
const ready = (t) => existsSync(join(WPT_DIR, t)) && existsSync(join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json'));

const body = (inner) => `<html><body>${inner}</body></html>`;
const tags = (inner) => extractBodyChildren(body(inner)).map((c) => c.tag);

test('skipStrayEndTag: skips an unmatched end tag, stops at a cut-off tail', () => {
  assert.equal(skipStrayEndTag('</col><td>', 0), 6);
  assert.equal(skipStrayEndTag('x</DIV >y', 1), 8);
  assert.equal(skipStrayEndTag('</div', 0), -1);
});

test('elementOfEndTag: the parser makes an element of </p> and </br>, and of no other', () => {
  assert.equal(elementOfEndTag('</p>', 0), 'p');
  assert.equal(elementOfEndTag('x</BR >', 1), 'br');
  assert.equal(elementOfEndTag('</pre>', 0), null);  // a longer name that only starts like `p`
  assert.equal(elementOfEndTag('</div>', 0), null);
});

test('the walk reads on after a stray end tag', () => {
  assert.deepEqual(tags('<div></div></section><i id=a></i>'), ['div', 'i']);
  assert.deepEqual(tags('<div></div></p><i id=a></i>'), ['div', 'p', 'i']);          // wave 60: up to then the rest was lost
  assert.deepEqual(tags('<p>Intro: <ul><li>a</li></ul></p><p>after</p>'), ['p', 'ul', 'p', 'p']);
});

test('adoptsUnclosedText: phrase elements with text only', () => {
  assert.deepEqual(UNCLOSED_TEXT_TAGS, INLINE_MERGE_TAGS);             // the two lists must stay the same six names
  assert.equal(adoptsUnclosedText('span', '<span>green', 6), true);
  assert.equal(adoptsUnclosedText('span', '<span>green</i> x', 6), true);
  assert.equal(adoptsUnclosedText('span', '<span> \n', 6), false);     // nothing to adopt
  assert.equal(adoptsUnclosedText('span', '<span>a<b>c</b>', 6), false); // an element follows: the older gate decides
  assert.equal(adoptsUnclosedText('div', '<div>a', 5), true);               // wave 59: a block owns its text and plain phrases too
  assert.equal(adoptsUnclosedText('div', '<div>\u0627\u0644<span>\u0633\u0644</span>\u0627\u0645\n', 5), true); // css-text/boundary-shaping-010
  assert.equal(adoptsUnclosedText('div', '<div>a<p>b', 5), false);
  assert.equal(adoptsUnclosedText('div', '<div>a<span class=x>b</span>', 5), false);
  assert.equal(adoptsUnclosedText('label', '<label>a</output>', 7), true); // wave 57: a label keeps its text too
});

test('an unclosed plain phrase element merges like a closed one, and its text is never counted twice or lost', () => {
  const ctx = { styledTags: new Set() };
  // Inside an element: absorbed into the parent's text, no component of its own.
  const [div] = extractBodyTreeNested(body('<div>one <b>two</div>'), 5, ctx);
  assert.equal(div.ownText, 'one two');
  assert.equal(div.children.length, 0);
  // At body level the leading-text scanner absorbs it, because the tree filter skips it there.
  assert.equal(extractLeadingBodyTextInfo(body('one <b>two'), ctx).text, 'one two');
  assert.equal(extractBodyTreeNested(body('one <b>two'), 5, ctx).length, 0);
  // With an attribute it stays a component and OWNS the text; the parent does not repeat it.
  const [d2] = extractBodyTreeNested(body('<div>one <b id=x>two</div>'), 5, ctx);
  assert.equal(d2.ownText, 'one');
  assert.equal(d2.children[0].ownText, 'two');
});

test(`corpus: ${SHARING} has both lines and a coloured span with text`, { skip: !ready(SHARING) }, async () => {
  const { fixture } = await extractFixture(SHARING);
  const divs = Object.values(fixture.components);
  const spans = divs.map((d) => Object.values(d.children)[0]);
  assert.deepEqual(spans.map((s) => s._text), ['green', 'not green']);
  assert.equal(spans[0].properties['background-color'], 'green');
  assert.ok(divs.every((d) => d._text === undefined), 'the text belongs to the spans, not to their parents');
});

test(`corpus: ${BORDERS} keeps the cells after </col>`, { skip: !ready(BORDERS) }, async () => {
  const { fixture } = await extractFixture(BORDERS);
  // Every table in the page ends in a cell; before the fix five of them held only a column element.
  const flat = (c) => [c._tag, ...Object.values(c.children ?? {}).flatMap(flat)];
  const tables = Object.values(fixture.components).filter((c) => c.children);
  const bare = tables.filter((t) => !flat(t).includes('td'));
  assert.equal(bare.length, 0, `tables without a cell: ${bare.length} of ${tables.length}`);
});

// Wave 57. SEEN FAILING without the `label` entry: the containing block held the text and the label was empty.
test(`corpus: ${STRETCH} keeps the word in the unclosed label`, { skip: !ready(STRETCH) }, async () => {
  const { fixture } = await extractFixture(STRETCH);
  const all = (cs) => Object.values(cs ?? {}).flatMap((c) => [c, ...all(c.children)]); // wave 64: held by the box of <body>
  const holder = all(fixture.components).find((c) => Object.values(c.children ?? {})[0]?._tag === 'label');
  assert.equal(Object.values(holder.children)[0]._text, 'label');
  assert.equal(holder._text, undefined, 'the text belongs to the label, not to its parent');
});

test('too few end tags: the last one closes the child, the parent runs on', () => {
  assert.equal(endTagIsTheChilds(1, 7), true);
  assert.equal(endTagIsTheChilds(0, 7), false);      // balanced
  assert.equal(endTagIsTheChilds(1, -1), false);     // no end tag at all: the older gates decide
  const [outer, ...rest] = extractBodyTreeNested(body('<div id=o>one<div id=i>two</div>three'), 5, null);
  assert.equal(rest.length, 0);
  assert.equal(outer.ownText, 'onethree');
  assert.deepEqual(outer.children.map((c) => c.ownText), ['two']);
});

test('corpus: text-decoration-propagation-04 keeps its nesting without the last </div>', { skip: !ready(PROPAGATION) }, async () => {
  const { fixture } = await extractFixture(PROPAGATION);
  const top = Object.values(fixture.components);
  assert.equal(top.length, 1);                        // "adipiscing" stood beside it, without its line
  assert.equal(top[0]._text, 'lorem dolor adipiscing');
  const [ipsum, sit] = Object.values(top[0].children);
  assert.equal(ipsum._text, 'ipsum');
  assert.equal(sit._text, 'sit consectetur');
  assert.deepEqual(Object.values(sit.children).map((c) => c._text), ['amet']); // was empty
});

// Wave 60. SEEN FAILING with `elementOfEndTag` answering null: the paragraph was missing.
test('corpus: discard-multicol-003 has the empty paragraph of its stray </p>', { skip: !ready(DISCARD) }, async () => {
  const { fixture } = await extractFixture(DISCARD);
  const columns = Object.values(fixture.components).find((c) => Object.values(c.children ?? {}).some((k) => k._tag === 'aside'));
  const kids = Object.values(columns.children).map((c) => [c._tag, c._text ?? '']);
  const at = kids.findIndex(([tag]) => tag === 'aside');
  assert.deepEqual(kids[at + 1], ['p', '']);
});
