// tools/titan/settled-animation.test.mjs — wave 56 L3 U3: the UA fade-out
// keyframes, and the end value of an animation that is over before any picture.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

import { framesFor, settledAnimationBake, SETTLED_BEFORE_CAPTURE_MS } from './settled-animation.mjs';
import { sampleKeyframesAnimation, parseKeyframes, extractFixture } from './extract-fixture.mjs';

const __dirname = dirname(fileURLToPath(import.meta.url));
const TEST = 'css/css-view-transitions/animation-name-ua-prefix.html';
// tools/wpt and the bucket index are gitignored; skip the corpus pin without them.
const ready = existsSync(join(process.env.WPT_DIR ?? join(__dirname, '..', 'wpt'), TEST))
  && existsSync(join(__dirname, 'wpt-buckets.json'));

const UA_FADE = '-ua-view-transition-fade-out';
const sample = (animation, css = '') => sampleKeyframesAnimation({ animation }, parseKeyframes(css));

test('settled: the corpus declaration ends invisible', () => {
  // The exact shorthand of animation-name-ua-prefix.html.
  assert.deepEqual(sample(`${UA_FADE} .001s forwards`), { baked: { opacity: '0' }, dropped: ['animation'] });
});

test('settled: corpus — animation-name-ua-prefix extracts an invisible red box', { skip: !ready }, async () => {
  const { fixture } = await extractFixture(TEST);
  const box = Object.values(fixture.components).find((c) => c.properties?.['background-color'] === 'red');
  assert.equal(box.properties.opacity, '0');
  assert.equal(box.properties.animation, undefined, 'the finished animation is dropped');
});

test('settled: an author block of the same name wins over the UA one', () => {
  const css = `@keyframes ${UA_FADE} { to { opacity: .5 } }`;
  assert.equal(sample(`${UA_FADE} 1ms forwards`, css).baked.opacity, '.5');
  assert.equal(framesFor('constructor', Object.create(null)), undefined);   // no prototype names
});

test('settled: without a forwards fill, or while it may still run, nothing is baked', () => {
  assert.equal(sample(`${UA_FADE} 1ms`), null);                        // own value returns
  assert.equal(sample(`${UA_FADE} 1ms backwards`), null);
  assert.equal(sample(`${UA_FADE} 250ms forwards`), null);             // the UA's own duration
  assert.equal(sample(`${UA_FADE} 1ms 60ms forwards`), null);          // the delay counts too
  assert.equal(sample(`${UA_FADE} ${SETTLED_BEFORE_CAPTURE_MS}ms forwards`).baked.opacity, '0');
  assert.equal(sample(`${UA_FADE} 1ms infinite forwards`), null);
  assert.equal(sample(`${UA_FADE} 1ms 1.5 forwards`), null);           // ends half way
  assert.equal(sample(`${UA_FADE} 1ms forwards paused`), null);        // never leaves its start
});

test('settled: a property without a 100% value ends on the unknown own value, so refuse', () => {
  // The shape of the UA's fade-IN: `from` only.
  assert.equal(sample('in 1ms forwards', '@keyframes in { from { opacity: 0 } }'), null);
  assert.equal(sample('mix 1ms forwards', '@keyframes mix { from { opacity: 0; color: red } to { opacity: 1 } }'), null);
});

test('settled: an animation on a scroll, view or named timeline does not end with time', () => {
  const frames = parseKeyframes('@keyframes k { from { opacity: 1 } to { opacity: 0 } }');
  const on = (timeline) => sampleKeyframesAnimation({ animation: 'k 1ms forwards', 'animation-timeline': timeline }, frames);
  for (const t of ['scroll()', 'view()', '--named', 'none', 'auto, scroll()', 'var(--t)']) assert.equal(on(t), null, t);
  assert.deepEqual(on('auto').baked, { opacity: '0' });        // the document's own clock
});

test('settled: a non-animatable keyframe declaration is ignored, as everywhere in the sampler', () => {
  const css = '@keyframes k { to { contain: none; opacity: 1 } }';
  assert.deepEqual(sample('k 1ms forwards', css).baked, { opacity: '1' });
  assert.equal(settledAnimationBake(
    { fill: 'forwards', iterations: 1, delayMs: 0, durationMs: 1 },
    [{ offset: 1, props: { contain: 'none' } }], new Set(['contain'])), null);
});
