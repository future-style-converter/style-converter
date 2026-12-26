// tools/titan/settled-constant.test.mjs — animations whose value does not
// depend on time, and `revert-layer` in a keyframe (wave 58 L17).
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss, parseKeyframes, sampleKeyframesAnimation } from './extract-fixture.mjs';
import { assignSampled } from './settled-constant.mjs';

const built = (html, css) => buildComponents(`<body>${html}</body>`, parseCss(css), 't', {}, parseKeyframes(css)).components;

test('important-prop: the keyframes win over normal declarations and lose to the important one', () => {
  const css = `@keyframes override { from, to { background: #f00; color: green; border-color: green; border-color: red !important } }
    .square { color: #00f; animation: override 1s infinite; width: 80px; border: 10px solid red }
    div { background-color: green !important; color: red }`;
  const p = built('<div class="square">FAIL</div>', css).t__0.properties;
  assert.equal(p.color, 'green');
  assert.equal(p.animation, undefined);
  // Order decides on the wire: the border colour after the border, the important colour last of all.
  const names = Object.keys(p);
  assert.ok(names.indexOf('border-color') > names.indexOf('border'));
  assert.equal(p['border-color'], 'green');
  assert.ok(names.indexOf('background-color') > names.indexOf('background'));
  assert.equal(p['background-color'], 'green');
});

test('revert-layer-010: a keyframe rolls back to the element\'s own width', () => {
  const css = `#target { width: 150px; height: 100px; animation: anim linear 2s -1s paused }
    @keyframes anim { from { width: 50px; } to { width: revert-layer; } }`;
  assert.equal(built('<div id="target"></div>', css).t__0.properties.width, '100px');
  // Without a width of its own there is nothing to roll back to.
  const bare = css.replace('width: 150px;', '');
  assert.match(built('<div id="target"></div>', bare).t__0.properties.animation, /anim/);
});

const FLAT = parseKeyframes('@keyframes k { from, to { color: green } } @keyframes half { from { color: green } } @keyframes two { from { color: green } to { color: red } }');
const sample = (animation) => sampleKeyframesAnimation({ animation }, FLAT)?.baked ?? null;

test('a constant animation counts at every moment it has an effect, and only then', () => {
  assert.deepEqual(sample('k 1s infinite'), { color: 'green' });
  assert.deepEqual(sample('k 1s infinite alternate-reverse'), { color: 'green' });
  assert.deepEqual(sample('k 100ms forwards'), { color: 'green' });
  assert.equal(sample('k 100ms'), null);            // over, the element shows its own colour
  assert.equal(sample('k 1s 5s infinite'), null);   // not begun
  assert.equal(sample('half 1s infinite'), null);   // the other end is the element's own value
  assert.equal(sample('two 1s infinite'), null);    // it moves
  assert.equal(sampleKeyframesAnimation({ animation: 'k 1s infinite', 'animation-timeline': 'scroll()' }, FLAT), null);
});

test('an important shorthand also stays above a sampled longhand', () => {
  const p = { background: 'green', top: '0' };
  assignSampled(p, { 'background-color': 'red' }, ['background']);
  assert.deepEqual(Object.keys(p), ['top', 'background-color', 'background']);
});
