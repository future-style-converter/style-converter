// tools/titan/vt-in-place-ring.test.mjs — wave 56 L3 U1: the frame colour is
// also owed by the two IN-PLACE view-transition bails.
//
// Two layers: the pure class/state table (runs everywhere), and real drives of
// the corpus tests that ended in these bails, in the headless browser the bake
// itself uses. tools/wpt and wpt-buckets.json are gitignored, so the drives skip
// on a checkout that has not fetched the corpus.

import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

import { isInPlaceBail } from './vt-in-place-ring.mjs';
import {
  applyBailFrameRingStamp, viewTransitionBakeFixture, closeViewTransitionBakeBrowser,
} from './view-transition-bake.mjs';
import { extractFixture } from './extract-fixture.mjs';

const __dirname = dirname(fileURLToPath(import.meta.url));
// Same override the bake module honours, so test and module read one corpus.
const WPT = process.env.WPT_DIR ?? join(__dirname, '..', 'wpt');
const DIR = 'css/css-view-transitions';
// extractFixture also needs the bucket index, so both files must be present.
const have = (name) => existsSync(join(__dirname, 'wpt-buckets.json'))
  && existsSync(join(WPT, DIR, `${name}.html`));

// The reasons exactly as wave56-open's extract.log spells them.
const ROOT_BAIL = 'root-not-captured (page content paints in place)';
const IDLE_BAIL = 'no-active-transition';

// The drives share one browser; close it once, or the test process never ends.
after(async () => { await closeViewTransitionBakeBrowser(); });

test('in-place bail: each class is owed only in the walk state that makes it true', () => {
  assert.equal(isInPlaceBail({ active: true }, ROOT_BAIL), true);
  assert.equal(isInPlaceBail({ active: false }, IDLE_BAIL), true);
  // The mirrored states contradict their reason, so they are refused.
  assert.equal(isInPlaceBail({ active: false }, ROOT_BAIL), false);
  assert.equal(isInPlaceBail({ active: true }, IDLE_BAIL), false);
  // No walk at all proves nothing about the page.
  assert.equal(isInPlaceBail(undefined, ROOT_BAIL), false);
  assert.equal(isInPlaceBail(undefined, IDLE_BAIL), false);
});

test('in-place bail: every other bail says there is no settled in-place picture', () => {
  for (const r of ['transition-not-frozen (active: true → false)', 'reftest-wait never cleared',
                   'generated-names (view-transition-name: auto mints unaddressable groups)',
                   "no group for the root capture name 'root'", 'no-view-transition-groups', '', null, undefined]) {
    assert.equal(isInPlaceBail({ active: true }, r), false, String(r));
    assert.equal(isInPlaceBail({ active: false }, r), false, String(r));
  }
});

test('in-place stamp: a white or mixed border (null) still writes nothing', () => {
  const fx = { components: { t__0: { properties: { color: 'red' } } }, _wpt: {} };
  const before = JSON.stringify(fx);
  assert.equal(applyBailFrameRingStamp(fx, 't', { active: true }, ROOT_BAIL, null), 0);
  assert.equal(applyBailFrameRingStamp(fx, 't', { active: false }, IDLE_BAIL, null), 0);
  assert.equal(JSON.stringify(fx), before);
});

/** Static extraction + the real bake drive for one corpus test. */
async function drive(name) {
  const rel = `${DIR}/${name}.html`;
  const { fixture } = await extractFixture(rel);
  const before = JSON.stringify(fixture);              // for the "untouched" pins
  const outcome = await viewTransitionBakeFixture(fixture, rel);
  const roots = Object.values(fixture.components).filter((c) => c?._role === 'body-root');
  return { fixture, before, outcome, roots };
}

// name → [bail class, the colour the frozen reference shows at its border].
const STAMPED = {
  'inline-child-with-overflow-shadow': [ROOT_BAIL, 'rgb(102, 51, 153)'],   // rebeccapurple
  'html-becomes-fixed': [IDLE_BAIL, 'rgb(238, 238, 238)'],                 // .f { #eee }
};
for (const [name, [bail, colour]] of Object.entries(STAMPED)) {
  test(`in-place drive: ${name} carries its settled border colour and keeps painting`, { skip: !have(name) }, async () => {
    const { fixture, outcome, roots } = await drive(name);
    assert.equal(outcome.status, 'bailed');            // still a bail, not a bake
    // This drive skips the post-load pass, so the settled page is offered and declined (settled-page-extract.mjs says why).
    const offered = bail === IDLE_BAIL ? ' (settled page not taken: not delivered by the post-load pass)' : '';
    // wave 58: a transition over the page is measured too, and offered in the same way (vt-over-page.mjs).
    const over = name === 'inline-child-with-overflow-shadow' ? ' (4 boxes over the page, settled page not taken: not delivered by the post-load pass)' : '';
    assert.equal(outcome.reason, `${bail}${over}${offered} (frame-ring ${colour} stamped)`);
    assert.equal(roots.length, 1, 'exactly one body-root');
    assert.equal(roots[0].properties['background-color'], colour);
    // Nothing else is retired: no live box was given `display: none`.
    const hidden = Object.values(fixture.components)
      .filter((c) => c?._role !== 'body-root' && c?.properties?.display === 'none');
    assert.equal(hidden.length, 0);
  });
}

// The other corpus tests in the two classes settle on a white border: the
// measurement runs, answers null, and the document must stay byte-identical.
for (const name of ['empty-render-target-capture', 'escaped-name',
                    'element-stops-grouping-after-animation', 'fragmented-during-transition-skips']) {
  test(`in-place drive: ${name} settles white and stays byte-identical`, { skip: !have(name) }, async () => {
    const { fixture, before, outcome } = await drive(name);
    assert.equal(outcome.status, 'bailed');
    assert.match(outcome.reason, /\(frame-ring null not stamped\)$/);
    assert.equal(JSON.stringify(fixture), before);
  });
}
