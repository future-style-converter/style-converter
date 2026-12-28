#!/usr/bin/env node
//
// Unit tests for the wave-50 lane B7 UA <hr> separator bake in
// tools/titan/extract-fixture.mjs (BACKLOG ranked-queue item 5(a)).
//
// Lives in its OWN file rather than in extract-fixture.test.mjs so the bake
// can land as a self-contained patch against a file another lane is editing
// in the same wave; `node --test tools/titan/*.test.mjs` picks it up with no
// runner change. Same discipline as that suite: pure helpers only, no file
// IO, <100 ms.
//
// Every payload below is VERBATIM from the gate corpus — the four tests that
// are the complete `<hr>` census over the 1435 wave49-final scored tests
// (css-images/gradient/gradient-hue-direction, css-pseudo/
// active-selection-057, css-writing-modes/direction-upright-001 and -002).

import { test } from 'node:test';
import assert from 'node:assert/strict';

import { uaHrProps, parseCss, buildComponents } from './extract-fixture.mjs';

// The twelve declarations the bake stands for. Kept as one literal so a
// change to UA_HR_PROPS has to be restated here deliberately, not absorbed.
const UA_HR_BAKE = {
  display: 'block',
  height: '0px',
  'box-sizing': 'content-box',
  'border-top-width': '1px',
  'border-right-width': '1px',
  'border-bottom-width': '1px',
  'border-left-width': '1px',
  'border-style': 'inset',
  'border-color': '#eeeeee',
  'margin-top': '8px',
  'margin-bottom': '8px',
  overflow: 'hidden',
};

test('uaHrProps: only <hr> carries the UA separator rule', () => {
  // HTML Rendering §15.3.11 scopes the rule to hr and nothing else — a div or
  // a br must come back null so the caller's bag is untouched.
  assert.equal(uaHrProps('div', {}), null);
  assert.equal(uaHrProps('br', {}), null);
  assert.equal(uaHrProps('p', {}), null);
});

test('uaHrProps: a rule-less <hr> takes the full UA box', () => {
  // gradient-hue-direction's three <hr>s match no author rule at all — the
  // exact case that used to fall through to the 100×100 empty-node
  // placeholder (capture 390×894 vs the 390×600 frozen ref).
  const out = uaHrProps('hr', {});
  assert.deepEqual(out.props, UA_HR_BAKE);
  assert.equal(out.declined, undefined);
});

test('uaHrProps: an author declaration beside the box leaves the whole box to the browser', () => {
  // direction-upright-001/-002 declare `hr { clear: both }`.
  const out = uaHrProps('hr', { clear: 'both' });
  assert.deepEqual(out.sheet, UA_HR_BAKE);
  assert.deepEqual(out.props, { clear: 'both', ...UA_HR_BAKE });
});

// wave 60: the browser's sheet is the weaker one LONGHAND BY LONGHAND. Any declaration used to switch the whole box off,
// and a page with `* { box-sizing: border-box }` had no line at all.
test('uaHrProps: what the author says replaces just that', () => {
  const over = (bag) => uaHrProps('hr', bag).props;
  // A border box 0 px high still has its border around it, which is a content box of the same height.
  assert.deepEqual(over({ 'box-sizing': 'border-box' }), UA_HR_BAKE);
  assert.equal(over({ 'box-sizing': 'border-box', height: '4px' })['box-sizing'], 'border-box');
  assert.equal(over({ margin: '24px 0' }).margin, '24px 0');
  assert.equal(over({ margin: '24px 0' })['margin-top'], undefined);
  assert.equal(over({ margin: '24px 0' }).height, '0px');
  const line = over({ 'border-top': '1px solid red' });
  assert.equal(line['border-top'], '1px solid red');
  assert.equal(line['border-top-width'], undefined);
  assert.equal(line['border-bottom-width'], '1px');
  assert.equal(line['border-bottom-style'], 'inset');
  assert.equal(over({ 'block-size': '4px' }).height, undefined);
});

test('uaHrProps: the attributes, and a margin of half the font size', () => {
  const out = uaHrProps('hr', { 'margin-top': '1px' }, null, 20).props;
  assert.equal(out['margin-top'], '1px');
  assert.equal(out['margin-bottom'], '10px');
  // `* { box-sizing: border-box }` and `<hr width=100 size=6 noshade>`: Chrome draws 100 x 4 px
  // (measured: width 100, height 6 - 2, both with the borders of 1 px in them), filled.
  const small = uaHrProps('hr', { 'box-sizing': 'border-box' }, { width: '100', size: '6', noshade: '' }).props;
  assert.deepEqual([small.width, small.height, small['border-left-width'], small['box-sizing'], small['background-color']], ['98px', '2px', '1px', 'content-box', 'gray']);
  const plain = uaHrProps('hr', {}, { size: '4', color: 'green' }).props;
  assert.deepEqual([plain.height, plain['border-top-width'], plain['background-color']], ['2px', '1px', 'green']);
});

test('buildComponents: a rule-less <hr> emits the UA box, not the 100×100 placeholder', () => {
  // End-to-end through the component builder, on the shape
  // gradient-hue-direction has: styled divs around bare <hr>s.
  const css = 'div { width: 200px; height: 50px; margin: 10px }';
  const html = '<body><div></div><hr><div></div></body>';
  const { components } = buildComponents(html, parseCss(css), 'hue');
  const hr = Object.values(components).find((c) => c._tag === 'hr');
  assert.ok(hr, 'the <hr> must survive as its own component');
  // The defect signature: a 100×100 white square where the ref paints 2px.
  assert.notEqual(hr.properties.width, '100px');
  assert.notEqual(hr.properties.height, '100px');
  // The repair: the UA box, plus the LOUD reason so the geometry is never
  // mistaken for an author declaration.
  assert.equal(hr.properties.height, '0px');
  assert.equal(hr.properties['border-style'], 'inset');
  assert.equal(hr.properties['border-color'], '#eeeeee');
  assert.equal(hr.properties['box-sizing'], 'content-box');
  assert.ok(hr._lossyReasons.includes('ua-hr-separator-baked'));
});

test('buildComponents: an author-sized <hr> keeps its own size and has no border', () => {
  // active-selection-057's shape.
  const css = 'hr#subtest2 { background-color: transparent; height: 100px }'
    + ' hr#subtest2 { border: none 0px }';
  const html = '<body><hr id="subtest2"></body>';
  const { components } = buildComponents(html, parseCss(css), 'sel-057');
  const hr = Object.values(components).find((c) => c._tag === 'hr');
  assert.equal(hr.properties.height, '100px');
  assert.equal(hr.properties.border, 'none 0px');
  assert.equal(hr.properties['border-style'], undefined);
  assert.equal(hr.properties['margin-top'], '8px');
});
