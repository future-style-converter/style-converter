// tools/titan/post-load-own-text.test.mjs — a script that changes only text is noticed, and the new text ships.
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { documentTexts, textMismatch } from './post-load-own-text.mjs';
import { extractFixture, extractInlineStyle, parseCss } from './extract-fixture.mjs';
import { closePostLoadBrowser, postLoadAugmentFixture } from './post-load-extract.mjs';

// Corpus pins skip on a checkout without the WPT corpus and its bucket index; the browser pin also needs POST_LOAD_E2E=1.
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const WPT_DIR = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');
const REL = 'css/css-pseudo/first-letter-insert-text-node-dynamic.html';
const ready = existsSync(join(WPT_DIR, REL)) && existsSync(join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json'));
const texts = (html) => documentTexts(html, parseCss(extractInlineStyle(html)));

test('equal text gives null, however the two documents are written', () => {
  // The finished page has no script and one collapsed space where the source had a comment and a newline.
  const source = '<body>lead<p>a <b>b</b>&nbsp;c\n d</p><script>x()</script>tail</body>';
  const live = '<body>lead<p>a <b>b</b>&nbsp;c d</p>tail</body>';
  assert.deepEqual(texts(source), [['the body start', 'lead'], ['the body behind 1', 'tail'], ['0', 'a b\u00A0c d']]);
  assert.equal(textMismatch(texts(source), texts(live)), null);
});

test('a quoted > in a <meta> value does not end the tag, as in extractFixture', () => {
  // Read naively, the tag ends at `<b>` and the rest of the sentence becomes page text the finished page does not have.
  assert.deepEqual(texts('<meta name="assert" content="a <b>bold</b> word"><body><p>one</p></body>'), [['0', 'one']]);
});

test('changed, added, removed and moved text are all differences', () => {
  const page = (inner) => texts(`<body>${inner}</body>`);
  const base = page('<p>one</p><p>two</p>');
  assert.match(textMismatch(base, page('<p>one</p><p>2</p>')), /static "two" at 1 vs browser "2" at 1/);
  assert.match(textMismatch(page('<p>one</p>'), page('<p>one</p><p>x</p>')), /static nothing vs browser "x" at 1/);
  // The body's own text, wave 59.
  assert.match(textMismatch(base, page('P<p>one</p><p>two</p>')), /browser "P" at the body start/);
  assert.match(textMismatch(base, page('<p>one</p><p>two</p>end')), /browser "end" at the body behind 2/);
  assert.match(textMismatch(base, page('<p>one</p><p></p>')), /static "two" at 1 vs browser nothing/);
  assert.match(textMismatch(base, page('<p></p><p>one two</p>')), /static "one" at 0/);
});

test(`corpus: the sentence ${REL} inserts is a text difference`, { skip: !ready }, () => {
  const source = readFileSync(join(WPT_DIR, REL), 'utf8');
  // What the test's script does to the page, applied to the source: a text node before the paragraph's first child.
  const live = source.replace('<p id="test">', '<p id="test">I am adding a new text. ');
  assert.match(textMismatch(texts(source), texts(live)), /browser "I am adding a new text\. /);
});

test('browser: the inserted sentence reaches the fixture', { skip: !(ready && process.env.POST_LOAD_E2E === '1') }, async () => {
  try {
    const { fixture } = await extractFixture(REL);
    const outcome = await postLoadAugmentFixture(fixture, REL);
    assert.equal(outcome.status, 'extracted');
    assert.equal(fixture._wpt.structureExtracted, true, 'took the structure route');
    assert.match(Object.values(fixture.components)[0]._text, /^I am adding a new text\. This is a test paragraph\./);
  } finally { await closePostLoadBrowser(); }
});

// SEEN FAILING without the body's text in documentTexts: the page was refused and showed "ASS".
const BODY_REL = 'css/css-display/display-contents-dynamic-pseudo-insertion-001.html';
test('browser: a word begun by a script in the body is whole', { skip: !(ready && process.env.POST_LOAD_E2E === '1') }, async () => {
  try {
    const { fixture } = await extractFixture(BODY_REL);
    assert.equal((await postLoadAugmentFixture(fixture, BODY_REL)).status, 'extracted');
    // The box still has its own text here; the join of the line comes after the pass (body-runs.mjs).
    assert.match(JSON.stringify(fixture.components), /"_text":"P"/);
  } finally { await closePostLoadBrowser(); }
});
