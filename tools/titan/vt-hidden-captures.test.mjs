// tools/titan/vt-hidden-captures.test.mjs — a captured element with only invisible snapshots does not ship as a painted
// box (wave 57 L13 U2).
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { sortCaptures } from './vt-hidden-captures.mjs';
import { extractFixture } from './extract-fixture.mjs';
import { closePostLoadBrowser, postLoadAugmentFixture } from './post-load-extract.mjs';
import { closeViewTransitionBakeBrowser, viewTransitionBakeFixture } from './view-transition-bake.mjs';

// Corpus pins skip on a checkout without the WPT corpus and its bucket index; the browser pins also need POST_LOAD_E2E=1.
const HERE = dirname(fileURLToPath(import.meta.url));
const WPT_DIR = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const DIR = 'css/css-view-transitions';
const ready = existsSync(join(WPT_DIR, DIR)) && existsSync(join(HERE, 'wpt-buckets.json')) && process.env.POST_LOAD_E2E === '1';

test('sortCaptures: hidden, live and old pictures', () => {
  // Plain stand-ins for the bake's own two questions, so this pins only the sorting.
  const rules = { groupExists: (g) => !g.gone, leafPainted: (g, leaf) => leaf === 1 };
  const flat = (r) => ({ uniform: true, rect: [0, 0, 10, 10], rgba: [r, 0, 0, 1] });
  const walk = { groups: [
    { name: 'decoy', old: 0, new: 0 }, { name: 'live', old: 0, new: 1 }, { name: 'before', old: 1, new: 0 },
    { name: 'none', gone: true, old: 0, new: 0 },
    { name: 'fade-same', old: 1, new: 1 }, { name: 'fade-other', old: 1, new: 1 }, { name: 'fade-unsolved', old: 1, new: 1 },
  ] };
  const solved = {
    'fade-same|old': flat(9), 'fade-same|new': flat(9), 'fade-other|old': flat(9), 'fade-other|new': flat(8),
    'fade-unsolved|old': { error: 'x' }, 'fade-unsolved|new': { error: 'x' },
  };
  assert.deepEqual(sortCaptures(walk, solved, rules), { hidden: ['decoy'], old: ['before', 'fade-other', 'fade-unsolved'] });
});

/** The fixture as the corpus run builds it: static pass, settled page, then the bake. */
async function bake(name) {
  const rel = `${DIR}/${name}.html`;
  const { fixture } = await extractFixture(rel);
  await postLoadAugmentFixture(fixture, rel);
  const before = JSON.stringify(fixture);
  const outcome = await viewTransitionBakeFixture(fixture, rel);
  return { fixture, reason: outcome.reason, touched: JSON.stringify(fixture) !== before };
}

test('browser: the grey decoy goes, and the late colour change arrives', { skip: !ready }, async () => {
  try {
    const { fixture, reason } = await bake('animating-new-content');
    assert.match(reason, /1 hidden capture, settled page delivered/);
    const [target, decoy] = Object.values(fixture.components);
    assert.equal(target.properties['background-color'], 'rgb(128, 128, 128)');   // was blue: the script greys it once ready
    assert.equal(target.properties.visibility, undefined);
    assert.equal(decoy.properties.visibility, 'hidden');
    // The page the OLD snapshot shows is unchanged here, so the same delivery is right for it too.
    const old = await bake('content-with-transform-old-image');
    assert.equal(Object.values(old.fixture.components)[1].properties.visibility, 'hidden');
  } finally { await closePostLoadBrowser(); await closeViewTransitionBakeBrowser(); }
});

test('browser: a painted OLD snapshot of a changed page keeps the fixture as it was', { skip: !ready }, async () => {
  try {
    // One has a decoy and refuses; the other has no hidden capture at all, so the step says nothing.
    const overflow = await bake('element-with-overflow');
    assert.match(overflow.reason, /'target' paints its old picture of a page that has changed/);
    assert.equal(overflow.touched, false);
    const columns = await bake('break-inside-avoid-child');
    assert.doesNotMatch(columns.reason, /hidden capture/);
    assert.equal(columns.touched, false);
  } finally { await closePostLoadBrowser(); await closeViewTransitionBakeBrowser(); }
});
