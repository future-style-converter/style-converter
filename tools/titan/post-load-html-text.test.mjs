// tools/titan/post-load-html-text.test.mjs — text placed directly under <html> becomes a root component of its own.
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { insertHtmlText } from './post-load-html-text.mjs';
import { extractFixture } from './extract-fixture.mjs';
import { closePostLoadBrowser, postLoadAugmentFixture } from './post-load-extract.mjs';

// Corpus pins skip on a checkout without the WPT corpus and its bucket index; the browser pin also needs POST_LOAD_E2E=1.
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const WPT_DIR = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');
const REL = 'css/css-writing-modes/direction-propagation-body-contain-root.html';
const STEM = 'direction-propagation-body-contain-root';
const ready = existsSync(join(WPT_DIR, REL)) && existsSync(join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json'));
const run = (side, text, styles = {}) => ({ side, text, styles });

test('order: body-root entry, text before, body children, text after', () => {
  const fixture = { components: { s__body: { properties: { color: 'red', direction: 'rtl' } }, s__0: { properties: {} } } };
  const n = insertHtmlText(fixture, 's', [run('before', '\n a  b ', { direction: 'ltr' }), run('before', ' \n'), run('after', 'c')]);
  assert.equal(n, 2);
  assert.deepEqual(Object.keys(fixture.components), ['s__body', 's__htmltext0', 's__0', 's__htmltext1']);
  // The value that differs from the body's wins; what <html> and body share is copied like for every root component.
  assert.deepEqual(fixture.components.s__htmltext0, { properties: { direction: 'ltr', color: 'red' }, _text: 'a b' });
});

test('a sized body that holds its own children comes after the text before it', () => {
  const fixture = { components: { s__body: { properties: { height: '50px' }, children: { s__0: {} } } } };
  insertHtmlText(fixture, 's', [run('before', 'a')]);
  assert.deepEqual(Object.keys(fixture.components), ['s__htmltext0', 's__body']);
});

test('no text: the fixture object is not touched', () => {
  const components = { s__0: { properties: {} } };
  const fixture = { components };
  assert.equal(insertHtmlText(fixture, 's', [run('before', '\n  ')]), 0);
  assert.equal(fixture.components, components);
});

test(`browser: ${REL} ships its line, left to right`, { skip: !(ready && process.env.POST_LOAD_E2E === '1') }, async () => {
  try {
    const { fixture } = await extractFixture(REL);
    const outcome = await postLoadAugmentFixture(fixture, REL);
    assert.equal(outcome.status, 'extracted');
    const c = fixture.components[`${STEM}__htmltext0`];
    assert.equal(c._text, 'This text should be left aligned.');
    assert.equal(c.properties.direction, 'ltr');                                    // from <html>, not the rtl body
    assert.equal(fixture.components[`${STEM}__body`].properties.direction, 'rtl');  // the body keeps its own
  } finally { await closePostLoadBrowser(); }
});
