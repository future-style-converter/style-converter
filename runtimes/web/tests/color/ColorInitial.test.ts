// Wave 57 — a declared `color: initial` is a colour of its own (css-cascade-4 §7.1).
import { describe, it, expect } from 'vitest';
import { extractTextColor } from '../../src/engine/color/ColorExtractor';
import { applyTextColor } from '../../src/engine/color/ColorApplier';

const css = (...data: unknown[]) => applyTextColor(extractTextColor(data.map((d) => ({ type: 'Color', data: d }))));

describe('color: initial', () => {
  it('is emitted, so the parent colour does not show through', () => {
    // The wire of css-cascade/initial-color-background-001.
    expect(css({ original: 'initial' })).toEqual({ color: 'initial' });
  });
  it('follows last-wins in both directions', () => {
    const red = { srgb: { r: 1, g: 0, b: 0 }, original: 'red' };
    expect(css(red, { original: 'initial' })).toEqual({ color: 'initial' });
    expect(css({ original: 'initial' }, red).color).toMatch(/^rgba\(255/);
  });
  it('emits `inherit`: a link or a control has a browser colour of its own to beat', () => {
    expect(css({ original: 'inherit' })).toEqual({ color: 'inherit' });
  });
});
