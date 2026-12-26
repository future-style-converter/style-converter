// tools/titan/post-load-body-gone.test.mjs — a page whose script removed the
// body is read from what it has left (wave 58 L17). Needs the WPT checkout and
// Chromium, so it is skipped without the corpus.
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { closePostLoadBrowser, postLoadAugmentFixture } from './post-load-extract.mjs';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const TEST = 'css/css-pseudo/first-letter-of-html-root-refcrash.html';
const skip = !existsSync(join(process.env.WPT_DIR ?? join(ROOT, 'tools', 'wpt'), TEST));

test('first-letter-of-html-root-refcrash: the text under the root is delivered, the removed one is not', { skip }, async () => {
  const fixture = { _wpt: { test: TEST }, components: { 'first-letter-of-html-root-refcrash__0': { properties: {}, _text: 'FAIL' } } };
  try {
    const r = await postLoadAugmentFixture(fixture, TEST);
    assert.equal(r.status, 'extracted', r.reason);
    assert.deepEqual(Object.values(fixture.components).map((c) => c._text).filter(Boolean), ['PASS']);
  } finally {
    await closePostLoadBrowser();
  }
});
