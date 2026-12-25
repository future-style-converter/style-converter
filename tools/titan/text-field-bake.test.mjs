// tools/titan/text-field-bake.test.mjs — wave 57 lane L2 unit U5.
//
// PRISTINE is what Chromium answers for an input in a closed shadow root; the
// field snapshots are the walk records of css-cascade/revert-layer-015 and
// css-pseudo/first-line-and-placeholder (their inputs have no author style).

import test from 'node:test';
import assert from 'node:assert/strict';
import { applyPlaceholderInk, bareFieldSuppression } from './text-field-bake.mjs';
import { overlayComputedOnComponent } from './post-load-extract.mjs';
import { widgetAttrsFor } from './extract-fixture.mjs';

const SIDES = ['top', 'right', 'bottom', 'left'];
const FRAME = Object.fromEntries(SIDES.flatMap((s) => [
  [`border-${s}-width`, '2px'], [`border-${s}-style`, 'inset'],
  [`border-${s}-color`, s === 'top' || s === 'left' ? 'rgb(118, 118, 118)' : 'rgb(133, 133, 133)'],
  [`padding-${s}`, s === 'top' || s === 'bottom' ? '1px' : '2px'],
]));
const STYLES = { ...FRAME, 'background-color': 'rgb(255, 255, 255)', width: '145px', height: '15px',
  'box-sizing': 'content-box', display: 'inline-block', 'overflow-x': 'clip', 'overflow-y': 'clip' };
const PRISTINE = { styles: STYLES, field: { color: 'rgb(117, 117, 117)', background: 'rgba(0, 0, 0, 0)' } };
const GREEN = { color: 'rgb(117, 117, 117)', background: 'rgb(0, 128, 0)' };

/** The overlay on an input with this static bag; returns the written bag. */
function overlaid(props, styles = {}) {
  const cmp = { _tag: 'input', properties: { ...props } };
  overlayComputedOnComponent(cmp, { ...STYLES, 'margin-top': '0px', ...styles },
    { tag: 'input', field: GREEN, bareField: PRISTINE });
  return cmp.properties;
}

test('U5: an unstyled text input writes no frame and no size', () => {
  const props = overlaid({});
  const box = Object.keys(props).filter((k) => /^(border|padding|background|width|height|box-sizing|overflow|display)/.test(k));
  assert.deepEqual(box, []);
  // Anything else on the snapshot is still written.
  assert.equal(props['margin-top'], '0px');
});

test('U5: a frame the author or a script styled keeps the whole bake', () => {
  // Authored border: Chromium drops the native look, the wire must say so.
  assert.equal(overlaid({ 'border-top-width': '2px' })['border-top-style'], 'inset');
  // Changed by a script: nothing static, but the computed value differs.
  assert.equal(overlaid({}, { 'border-top-color': 'rgb(255, 0, 0)' })['border-left-width'], '2px');
});

test('U5: an authored width survives next to a pristine frame', () => {
  const props = overlaid({ width: '145px' });
  assert.equal(props.width, '145px');
  assert.equal(props['border-top-width'], undefined);
});

test('U5: only a text input is asked', () => {
  // A checkbox, a div: the walk writes no `field`, so nothing is held back.
  assert.equal(bareFieldSuppression(undefined, STYLES, {}, PRISTINE).size, 0);
});

test('U5: the placeholder text and the colours the page changed reach _attrs', () => {
  assert.deepEqual(widgetAttrsFor('input', { placeholder: 'placeholder' }), { placeholder: 'placeholder' });
  const cmp = { _attrs: { placeholder: 'placeholder' } };
  applyPlaceholderInk(cmp, GREEN, PRISTINE);
  assert.deepEqual(cmp._attrs, { placeholder: 'placeholder', placeholderBackground: 'rgb(0, 128, 0)' });
  // No hint, no pseudo-element, no colours.
  const bare = { _attrs: { type: 'text' } };
  applyPlaceholderInk(bare, GREEN, PRISTINE);
  assert.deepEqual(bare._attrs, { type: 'text' });
});
