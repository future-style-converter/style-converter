// tools/titan/mq-calc.test.mjs — calc() in a media feature, and the matching @media block it unlocks.
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { calcLengthPx } from './mq-calc.mjs';
import { extractFixture, mediaQueryListMatches, mqLengthPx, parseCss } from './extract-fixture.mjs';

// Corpus pins skip on a checkout without the WPT corpus and its bucket index.
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const WPT_DIR = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');
const TESTS = ['css/css-values/calc-in-media-queries-001.html', 'css/css-values/calc-in-media-queries-002.html'];
const ready = existsSync(join(WPT_DIR, TESTS[0])) && existsSync(join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json'));

test('calcLengthPx: the four operators, nesting and units', () => {
  for (const [text, px] of [
    ['calc(100px)', 100], ['calc(1in - 6px)', 90], ['calc(2 * (3px + 1px))', 8], ['calc(10px / 4)', 2.5],
    ['calc(-100px)', -100], ['calc(1em + calc(2px * 2))', 20], ['CALC( 1px + 2px )', 3],
  ]) assert.equal(calcLengthPx(text, mqLengthPx), px, text);
});

test('calcLengthPx: anything not provably a length is null, never a guess', () => {
  for (const text of [
    'calc(5)', 'calc(1px * 1px)', 'calc(1px / 0)', 'calc(1px / 1px)', 'calc(1px + 1)',   // wrong type
    'calc(1px+1px)', 'calc(1px +1px)', 'calc(1px+ 1px)',                                 // `+` needs both spaces
    'calc(1vw)', 'calc(10%)', 'calc(min(1px, 2px))', 'calc(var(--x))',                   // unknown here
    'calc()', 'calc(1px', 'calc((1px)', 'calc(1px))', 'calc(1px 2px)', '1px',            // broken syntax
  ]) assert.equal(calcLengthPx(text, mqLengthPx), null, text);
});

test('mqLengthPx clamps a negative calc() to the range of width and height', () => {
  assert.equal(mqLengthPx('calc(-100px)'), 0);
  // calc-in-media-queries-002's query: true at any viewport.
  assert.equal(mediaQueryListMatches('(min-width: calc(-100px))'), true);
});

test('parseCss: a proven @media block joins the sheet in place, inside its layer', () => {
  const rules = parseCss('.a{top:0}@media (min-width:calc(100px)){.b{top:0}@media print{.x{top:0}}}.c{top:0}');
  assert.deepEqual(rules.map((r) => r.selector), ['.a', '.b', '.c']);           // source order; nested print stays out
  const [r] = parseCss('@layer l{@media screen{.b{top:0}}}');
  assert.equal(r.layerName, 'l');                                               // the grouping context is kept
});

for (const rel of TESTS) {
  test(`corpus: ${rel} ships the green page`, { skip: !ready }, async () => {
    const { fixture } = await extractFixture(rel);
    const body = Object.values(fixture.components).find((c) => c._role === 'body-root');
    // `html { background: red }` comes first; the rule in the matching block overrides it.
    assert.equal(body.properties.background ?? body.properties['background-color'], 'green');
  });
}
