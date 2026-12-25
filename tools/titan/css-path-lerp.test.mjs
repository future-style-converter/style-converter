// css-path-lerp.test.mjs — pins for the path() family of the static animation
// sampler. The main case is read from the real corpus test, not retyped.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { lerpPathFunction, parsePathCommands } from './css-path-lerp.mjs';
import { lerpCssValue } from './extract-fixture.mjs';

/** The WPT source this module was written for (local corpus checkout). */
const WPT = fileURLToPath(new URL(
  '../wpt/css/css-masking/clip-path/animations/clip-path-path-interpolation-with-zoom.html',
  import.meta.url));

test('corpus: clip-path-path-interpolation-with-zoom at 50% equals its reference path', {
  skip: existsSync(WPT) ? false : 'WPT corpus not checked out',
}, () => {
  // The two keyframe values exactly as the page declares them.
  const [from, to] = [...readFileSync(WPT, 'utf8').matchAll(/clip-path:\s*(path\([^;]*\));/g)].map((m) => m[1]);
  // Through the sampler's own entry point, so a missing call site fails too.
  const mid = lerpCssValue(from, to, 0.5);
  assert.equal(mid, "path(nonzero, 'M35 35 h55 v55 h-55 z M25 25 h45 v45 h-45 z')");
  // The page zooms by 3; its reference paints 'M105,105 H270 V270 H105Z
  // M75,75 H210 V210 H75Z', i.e. corners 105..270 and 75..210.
  const n = parsePathCommands(/'(.*)'/.exec(mid)[1]).map((c) => c.nums);
  assert.deepEqual([n[0][0] * 3, (n[0][0] + n[1][0]) * 3], [105, 270]);
  assert.deepEqual([n[5][0] * 3, (n[5][0] + n[6][0]) * 3], [75, 210]);
});

test('pairs that css-shapes-2 does not interpolate are refused', () => {
  const p = (d, rule = '') => `path(${rule}'${d}')`;
  assert.equal(lerpPathFunction(p('M0 0 h5'), p('M0 0 H5'), 0.5), null);         // relative vs absolute
  assert.equal(lerpPathFunction(p('M0 0 h5'), p('M0 0 h5 v5'), 0.5), null);      // different length
  assert.equal(lerpPathFunction(p('M0 0 h5', 'evenodd, '), p('M1 1 h5'), 0.5), null); // different fill rule
  assert.equal(lerpPathFunction(p('M0 0 a5 5 0 01 5 5'), p('M0 0 a5 5 0 01 9 9'), 0.5), null); // arcs
  assert.equal(lerpPathFunction(p('L0 0'), p('L1 1'), 0.5), null);               // no opening moveto
  assert.equal(lerpPathFunction('inset(1px)', 'inset(2px)', 0.5), null);         // not a path
});

test('SVG number grammar: touching numbers, exponents, repeated groups', () => {
  assert.deepEqual(parsePathCommands('M10-5l.5.5 1e1,2'),
    [{ cmd: 'M', nums: [10, -5] }, { cmd: 'l', nums: [0.5, 0.5, 10, 2] }]);
  assert.equal(parsePathCommands('M0 0 L5'), null);                               // half a coordinate pair
  assert.equal(parsePathCommands('M0 0 L5 px'), null);                            // stray text
  // An omitted rule equals nonzero and the output keeps the explicit spelling.
  assert.equal(lerpPathFunction('path("M0 0 h2")', 'path(nonzero, "M2 2 h4")', 0.5), 'path(nonzero, "M1 1 h3")');
});
