// tools/titan/settled-page-extract.test.mjs — a view-transition test that ends without a transition ships its last page.
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { sameComponents, settledRefusal } from './settled-page-extract.mjs';
import { extractFixture } from './extract-fixture.mjs';
import { closePostLoadBrowser, postLoadAugmentFixture } from './post-load-extract.mjs';
import { closeViewTransitionBakeBrowser, viewTransitionBakeFixture } from './view-transition-bake.mjs';

// Corpus pins skip on a checkout without the WPT corpus and its bucket index; the browser pin also needs POST_LOAD_E2E=1.
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const WPT_DIR = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');
const REL = 'css/css-view-transitions/fragmented-during-transition-skips.html';
const ready = existsSync(join(WPT_DIR, REL)) && existsSync(join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json'));

test('settledRefusal: only a delivered fixture, and never over the work of another bake', () => {
  const fx = (o) => ({ _wpt: { lossyReasons: [], ...o } });
  assert.equal(settledRefusal(fx({ postLoadExtracted: true }), fx({})), null);
  assert.match(settledRefusal(fx({}), fx({})), /not delivered/);
  // The bidi bake's reason is in the old tree and cannot come out of a plain extraction: replacing would drop its boxes.
  assert.match(settledRefusal(fx({ postLoadExtracted: true, lossyReasons: ['baked-bidi-visual-order'] }), fx({})),
    /would drop baked-bidi-visual-order/);
  assert.equal(settledRefusal(fx({ postLoadExtracted: true, lossyReasons: ['percentage'] }), fx({ lossyReasons: ['percentage'] })), null);
});

test('sameComponents: property order is not a change, component order and values are', () => {
  const a = { s__0: { properties: { width: '1px', height: '2px' } }, s__1: { properties: {} } };
  assert.equal(sameComponents(a, { s__0: { properties: { height: '2px', width: '1px' } }, s__1: { properties: {} } }), true);
  assert.equal(sameComponents(a, { s__0: { properties: { height: '3px', width: '1px' } }, s__1: { properties: {} } }), false);
  assert.equal(sameComponents(a, { s__1: { properties: {} }, s__0: a.s__0 }), false);
});

test(`browser: ${REL} ships the two-column container`, { skip: !(ready && process.env.POST_LOAD_E2E === '1') }, async () => {
  try {
    const { fixture } = await extractFixture(REL);
    await postLoadAugmentFixture(fixture, REL);
    // Premise: the post-load pass alone delivers the page before the script's class change.
    const container = () => fixture.components['fragmented-during-transition-skips__0'].properties;
    assert.equal(container().columns, undefined);
    const outcome = await viewTransitionBakeFixture(fixture, REL);
    assert.equal(outcome.reason, 'no-active-transition (settled page delivered) (frame-ring null not stamped)');
    assert.equal(container().columns, '2');
    assert.equal(fixture._wpt.structureExtracted, true);
  } finally { await closePostLoadBrowser(); await closeViewTransitionBakeBrowser(); }
});
