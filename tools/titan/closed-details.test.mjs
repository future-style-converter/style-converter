// wave-59 L6: a closed <details> shows its summary only (HTML 4.11.1), on the two corpus pages that have one.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { buildComponents, extractFixture } from './extract-fixture.mjs';
import { closeDetails, noteDetails } from './closed-details.mjs';

const WPT = process.env.WPT_DIR ?? join(import.meta.dirname, '..', 'wpt');
const skip = !existsSync(join(WPT, 'css')) || !existsSync(join(import.meta.dirname, 'wpt-buckets.json'));
const page = async (rel) => {
  const { fixture } = await extractFixture(rel);
  assert.equal(closeDetails(fixture.components), 1);
  return Object.values(fixture.components).find((c) => c._tag === 'details');
};
const MARKER = { display: 'list-item', 'list-style-type': 'disclosure-closed', 'list-style-position': 'inside' };

test('a summary under a display: contents box is no summary: the word Details stands in', { skip }, async () => {
  const d = await page('css/css-display/display-contents-details-001.html');
  assert.deepEqual(Object.values(d.children).map((c) => [c._tag, c._text, c.properties]), [['summary', 'Details', MARKER]]);
  assert.equal(d._text, undefined);
});

test('the own summary stays, the text behind it is hidden', { skip }, async () => {
  const d = await page('css/css-ui/appearance-auto-details-list-item.html');
  assert.deepEqual(Object.values(d.children).map((c) => [c._tag, c._text, c.properties]), [['summary', 'Summary', MARKER]]);
  assert.deepEqual([d._text, d._runs], [undefined, undefined]);
});

test('an open one keeps its content, with a triangle pointing down; an author marker stays', () => {
  const make = (props) => ({ _tag: 'details', _text: 'x', children: { d__0: { _tag: 'summary', properties: props, _text: 's' } } });
  const open = make({}); noteDetails(open, 'details', { open: '' });
  assert.equal(closeDetails({ d: open }), 0); assert.equal(open._text, 'x');
  assert.equal(open.children.d__0.properties['list-style-type'], 'disclosure-open'); // wave 60: the questions of a FAQ page
  const styled = make({ 'list-style': 'none' }); noteDetails(styled, 'details', {});
  closeDetails({ d: styled });
  assert.deepEqual(styled.children.d__0.properties, { 'list-style': 'none', display: 'list-item' });
});

test('a closed one inside other boxes is closed too', () => {
  const { components } = buildComponents(
    '<div><details><summary>A</summary>hidden</details></div><details open><summary>B</summary>shown<details><summary>C</summary>hidden</details></details>', [], 't');
  assert.equal(closeDetails(components), 2);
  const wire = JSON.stringify(components);
  assert.equal(wire.includes('hidden'), false);
  assert.equal(wire.includes('shown'), true);
  assert.equal(wire.match(/disclosure-closed/g).length, 2);
});

test('a summary the bidi bake took apart gets a stamp and no list item', () => {
  // `<details dir="rtl"><summary>Rtl</summary>`: its text is a box of its own.
  const baked = { _tag: 'details', properties: {}, _lossyReasons: ['baked-bidi-visual-order'], children: { d__0: {
    _tag: 'summary', properties: { position: 'absolute' }, children: { d__0__0: { properties: { position: 'absolute' }, _text: 'Rtl' } } } } };
  noteDetails(baked, 'details', {});
  assert.equal(closeDetails({ box: { children: { d: baked } } }), 1);
  assert.deepEqual(baked.children.d__0.properties, { position: 'absolute' });
  assert.deepEqual(baked.children.d__0._lossyReasons, ['marker-not-baked']);
});
