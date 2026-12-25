// FieldsetBorderColor.test.tsx — wave-57 L12-U1. The two components are
// VERBATIM from the per-test IR of the wave57-open run: the only two fieldsets
// of the corpus whose wire has a border style and no border colour.
import { describe, it, expect } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';
import { fieldsetBorderColor } from '../../src/engine/borders/FieldsetBorderColor';
import type { IRComponent } from '../../src/core/ir/IRModels';

/** css-contain/contain-inline-size-fieldset: `border: 20px solid`. */
const colourless = {
  id: 'wpt__css-contain__contain-inline-size-fieldset__1-116', name: 'fieldset',
  properties: [
    { type: 'Contain', data: ['INLINE_SIZE'] },
    { type: 'BorderTopWidth', data: { px: 20 } }, { type: 'BorderRightWidth', data: { px: 20 } },
    { type: 'BorderBottomWidth', data: { px: 20 } }, { type: 'BorderLeftWidth', data: { px: 20 } },
    { type: 'BorderTopStyle', data: 'SOLID' }, { type: 'BorderRightStyle', data: 'SOLID' },
    { type: 'BorderBottomStyle', data: 'SOLID' }, { type: 'BorderLeftStyle', data: 'SOLID' },
    { type: 'Width', data: 'fit-content' },
  ],
  meta: { sourceTag: 'fieldset' },
};
/** css-position/position-absolute-fieldset: `border: none`. */
const borderless = {
  id: 'position-absolute-fieldset__1__0-101', name: 'fieldset',
  properties: [
    { type: 'BorderTopStyle', data: 'NONE' }, { type: 'BorderRightStyle', data: 'NONE' },
    { type: 'BorderBottomStyle', data: 'NONE' }, { type: 'BorderLeftStyle', data: 'NONE' },
  ],
  meta: { sourceTag: 'fieldset' },
};
const html = (c: unknown) =>
  renderToStaticMarkup(<NodeRenderer node={{ component: c as IRComponent, children: [] }} />);

describe('a <fieldset> border shorthand without a colour', () => {
  it('paints in the text colour, not in the browser grey', () => {
    const out = html(colourless);
    for (const side of ['top', 'right', 'bottom', 'left']) {
      expect(out).toContain(`border-${side}-color:currentcolor`);
    }
  });
  it('border: none writes no colour', () => {
    expect(html(borderless)).not.toContain('color');
  });
});

describe('fieldsetBorderColor', () => {
  const edge = { borderTopStyle: 'groove', borderTopWidth: '2px' };
  it('an author colour wins, side by side', () => {
    expect(fieldsetBorderColor('fieldset', { ...edge, borderTopColor: 'red' })).toBeNull();
  });
  it('a lone border-style longhand resets nothing', () => {
    expect(fieldsetBorderColor('fieldset', { borderTopStyle: 'solid' })).toBeNull();
  });
  it('no other element needs it', () => {
    expect(fieldsetBorderColor('div', edge)).toBeNull();
    expect(fieldsetBorderColor(undefined, edge)).toBeNull();
  });
});
