// tools/titan/post-load-decoration.test.mjs — the decoration a script leaves behind reaches the fixture (wave 58).
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { assignsClassList, overlayDecoration } from './post-load-decoration.mjs';
import { extractFixture } from './extract-fixture.mjs';
import { closePostLoadBrowser, postLoadAugmentFixture, shouldPostLoadExtractFor } from './post-load-extract.mjs';

const WPT_DIR = process.env.WPT_DIR ?? join(dirname(fileURLToPath(import.meta.url)), '..', 'wpt');
const SECTION = 'css/css-text-decor/text-decoration-';
const skip = existsSync(join(WPT_DIR, `${SECTION}line-recalc.html`)) ? false : 'no WPT corpus';
test.after(closePostLoadBrowser);

/** Overlay `styles` (computed values) on a component that statically declares `properties`. */
function overlay(properties, styles, tag = 'div', extra = {}) {
  const cmp = { properties: { ...properties }, ...extra };
  overlayDecoration(cmp, { color: 'rgb(0, 0, 0)', 'text-decoration-style': 'solid',
    'text-decoration-color': 'rgb(0, 0, 0)', 'text-decoration-thickness': 'auto', ...styles }, tag);
  return cmp.properties;
}

test('the settled line replaces the whole family, without initial values', () => {
  assert.deepEqual(overlay({ 'text-decoration': 'underline' }, { 'text-decoration-line': 'overline' }),
    { 'text-decoration-line': 'overline' });
  assert.deepEqual(
    overlay({ 'text-decoration-line': 'underline' }, { 'text-decoration-line': 'underline', 'text-decoration-style': 'wavy',
      'text-decoration-thickness': '3px', 'text-decoration-color': 'rgb(255, 0, 0)' }),
    { 'text-decoration-line': 'underline', 'text-decoration-style': 'wavy', 'text-decoration-color': 'rgb(255, 0, 0)',
      'text-decoration-thickness': '3px' });
});

test('a colour the page named stays although it equals the text colour; currentColor is left out', () => {
  const live = { 'text-decoration-line': 'underline' };
  assert.equal(overlay({ 'text-decoration': 'underline solid black 2px' }, live)['text-decoration-color'], 'rgb(0, 0, 0)');
  assert.equal(overlay({ 'text-decoration': 'underline dotted 2px' }, live)['text-decoration-color'], undefined);
  assert.equal(overlay({ 'text-decoration': 'underline currentColor' }, live)['text-decoration-color'], undefined);
});

test('no declaration and no line writes nothing; a removed line is written as none', () => {
  assert.deepEqual(overlay({}, { 'text-decoration-line': 'none' }), {});
  assert.deepEqual(overlay({ 'text-decoration-line': 'underline' }, { 'text-decoration-line': 'none' }, 'a'),
    { 'text-decoration-line': 'none' });
});

test('lines of the browser sheet and of folded elements are not taken for the element\'s own', () => {
  const live = { 'text-decoration-line': 'underline' };
  assert.deepEqual(overlay({}, live, 'U'), {});
  assert.deepEqual(overlay({}, live, 'div'), live);
  const folded = { 'text-decoration-line': 'line-through' };
  assert.deepEqual(overlay(folded, { 'text-decoration-line': 'none' }, 'p', { _decorations: [{ line: 'line-through' }] }), folded);
});

test('assignsClassList: an assignment, not a call or a comparison', () => {
  assert.equal(assignsClassList('<script>a.classList = "b"</script>'), true);
  assert.equal(assignsClassList('<script>a.classList.add("b")</script>'), false);
  assert.equal(assignsClassList('<script>if (a.classList == b) c()</script>'), false);
  assert.equal(assignsClassList('<p>a.classList = "b"</p>'), false);
});

// Real pages, through the browser: what the reference shows is what the fixture says.
const CASES = [
  ['line-recalc', 1, { 'text-decoration-line': 'overline', 'text-decoration-color': 'rgb(0, 128, 0)' }],
  ['color-recalc', 1, { 'text-decoration-line': 'underline', 'text-decoration-color': 'rgb(0, 128, 0)' }],
  ['style-recalc', 1, { 'text-decoration-line': 'underline', 'text-decoration-style': 'dashed',
    'text-decoration-color': 'rgb(0, 128, 0)' }],
  ['propagation-dynamic-001', 0, { 'text-decoration-line': 'underline' }],
];
for (const [name, index, wanted] of CASES) {
  test(`corpus: ${name} carries the decoration after its script`, { skip }, async () => {
    const rel = `${SECTION}${name}.html`;
    assert.equal(await shouldPostLoadExtractFor(rel), true);
    const { fixture } = await extractFixture(rel);
    assert.equal((await postLoadAugmentFixture(fixture, rel)).status, 'extracted');
    const { properties } = Object.values(fixture.components)[index];
    const got = Object.fromEntries(Object.entries(properties).filter(([k]) => k.startsWith('text-decoration')));
    assert.deepEqual(got, wanted);
  });
}
