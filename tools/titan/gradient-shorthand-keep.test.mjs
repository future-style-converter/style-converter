// tools/titan/gradient-shorthand-keep.test.mjs — a gradient set through `background` survives the post-load overlay (wave 57 L13 U1).
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { gradientToKeep, isLoneGradient } from './gradient-shorthand-keep.mjs';
import { extractFixture } from './extract-fixture.mjs';
import { closePostLoadBrowser, overlayComputedOnComponent, postLoadAugmentFixture } from './post-load-extract.mjs';

const HERE = dirname(fileURLToPath(import.meta.url));
const WPT_DIR = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const REL = 'css/css-images/gradient/gradient-eval-predefined-color-spaces.html';
const ready = existsSync(join(WPT_DIR, REL)) && existsSync(join(HERE, 'wpt-buckets.json'));
// Verbatim from the page: the script's inline style, and what the settled browser answers for it.
const WRITTEN = 'linear-gradient(in display-p3, color(srgb 1 0 0) calc(-1e+08px), color(srgb 0 1 0) calc(1e+08px))';
const COMPUTED = 'linear-gradient(in display-p3, color(srgb 1 0 0) -3.35544e+07px, color(srgb 0 1 0) 3.35544e+07px)';

test('only one whole gradient counts', () => {
  assert.equal(isLoneGradient(WRITTEN), true);
  assert.equal(isLoneGradient('Repeating-Conic-Gradient(red, blue)'), true);
  for (const other of [undefined, 'red', 'none', 'url(a.png)', `${WRITTEN} no-repeat`, `${WRITTEN}, ${WRITTEN}`, 'red linear-gradient(red, blue)', 'linear-gradient(red, blue']) {
    assert.equal(isLoneGradient(other), false, String(other));
  }
});

test('the overlay turns the shorthand into its longhand, at the computed value', () => {
  const cmp = { properties: { background: WRITTEN, width: '100px' } };
  overlayComputedOnComponent(cmp, { 'background-color': 'rgba(0, 0, 0, 0)', 'background-image': COMPUTED });
  assert.deepEqual(cmp.properties, { width: '100px', 'background-image': COMPUTED, 'background-color': 'rgba(0, 0, 0, 0)' });
});

test('nothing is kept for a plain colour, a removed gradient or an own background-image', () => {
  assert.equal(gradientToKeep({ background: 'green' }, 'none'), null);
  assert.equal(gradientToKeep({ background: WRITTEN }, 'none'), null);       // the script took it away
  assert.equal(gradientToKeep({ background: WRITTEN, 'background-image': 'none' }, COMPUTED), null);
  // An element without the shorthand gains nothing, whatever the browser computed.
  const cmp = { properties: {} };
  overlayComputedOnComponent(cmp, { 'background-image': COMPUTED });
  assert.deepEqual(cmp.properties, {});
});

test(`browser: ${REL} arrives with six gradients`, { skip: !(ready && process.env.POST_LOAD_E2E === '1') }, async () => {
  try {
    const { fixture } = await extractFixture(REL);
    assert.equal((await postLoadAugmentFixture(fixture, REL)).status, 'extracted');
    const images = Object.values(fixture.components).map((c) => c.properties['background-image']).filter(Boolean);
    assert.deepEqual(images.map((v) => /\(in ([\w-]+),/.exec(v)?.[1]),
      ['srgb', 'srgb-linear', 'display-p3', 'a98-rgb', 'prophoto-rgb', 'rec2020']);
  } finally { await closePostLoadBrowser(); }
});
