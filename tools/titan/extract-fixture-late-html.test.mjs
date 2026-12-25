// tools/titan/extract-fixture-late-html.test.mjs — an `<html>` start tag that follows head tags is not an element.
//
// HTML §13.2.6.4.7: a second `html` start tag only merges its attributes into the open html element. The extractor kept it
// as an element, and css-view-transitions/content-with-transform-old-image got a 100x100 box above the whole page.
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { extractBodyChildren, extractFixture, locateBodyContent } from './extract-fixture.mjs';

// Corpus pins skip on a checkout without the WPT corpus and its bucket index.
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const WPT_DIR = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');
const REL = 'css/css-view-transitions/content-with-transform-old-image.html';
const ready = existsSync(join(WPT_DIR, REL)) && existsSync(join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json'));

const tags = (html) => extractBodyChildren(html).map((c) => c.tag);

test('head tags before <html>: the start tag is dropped and the content stays', () => {
  assert.deepEqual(tags('<!DOCTYPE html>\n<meta name="timeout">\n<html class=x>\n<title>t</title>\n<p>a</p><div></div>'), ['p', 'div']);
  // A closed <head> after the late tag is still scaffolding.
  assert.deepEqual(tags('<!DOCTYPE html><meta><html><head><style>p{}</style></head><p>a</p></html>'), ['p']);
});

test('the ordinary shapes keep their exact buffer', () => {
  // `<html>` first (with or without a doctype): step 2 peels it, as before.
  assert.equal(locateBodyContent('<!DOCTYPE html><html class=x><p>a</p></html>').inner, '<p>a</p>');
  // No `<html>` at all: the buffer is the document itself.
  const bare = '<!DOCTYPE html><meta><p>a</p>';
  assert.equal(locateBodyContent(bare).inner, bare);
  // Body content BEFORE the tag: the body is already open, this step declines (a different parse error, not modelled).
  const late = '<p>a</p><html><div></div>';
  assert.equal(locateBodyContent(late).inner, late);
  // An `<html>` that is only script text is not markup.
  const script = '<meta><script>w("<html>")</script><p>a</p>';
  assert.equal(locateBodyContent(script).inner, script);
});

test(`corpus: ${REL} has no html component`, { skip: !ready }, async () => {
  const { fixture } = await extractFixture(REL);
  const all = Object.values(fixture.components);
  assert.ok(!all.some((c) => c._tag === 'html'), 'no component for the late <html> tag');
  // The page's two real boxes: the transformed target and the small hidden square.
  assert.equal(all.length, 2);
  assert.equal(all[0].properties.transform, 'scale(2.0, 3.0)');
});
