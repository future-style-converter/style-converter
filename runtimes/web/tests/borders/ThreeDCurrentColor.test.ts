// wave-56 L7-U5 — css-color/border-color-currentcolor.
import { describe, it, expect, vi } from 'vitest';
import { applyBordersPhase5 } from '../../src/engine/borders/_dispatch';

// The wire of that test's component 088 (top side and its text colour).
const GREEN = { type: 'Color', data: { srgb: { r: 0, g: 0.5019607843137255, b: 0 }, original: 'green' } };
const CC = { original: 'currentColor' };
const side = (style: string, color: unknown) => [
  { type: 'BorderTopWidth', data: { px: 5 } },
  { type: 'BorderTopStyle', data: style },
  { type: 'BorderTopColor', data: color },
];

describe('currentColor on 3D border styles', () => {
  for (const style of ['INSET', 'OUTSET', 'RIDGE', 'GROOVE']) {
    it(`${style} paints the element's colour, not Chromium's grey`, () => {
      expect(applyBordersPhase5([...side(style, CC), GREEN]).borderTopColor)
        .toBe('rgba(0, 128, 0, 1)');
    });
  }

  it('leaves a flat style, a concrete colour and an undeclared colour alone', () => {
    const red = { srgb: { r: 1, g: 0, b: 0 }, original: 'red' };
    expect(applyBordersPhase5([...side('SOLID', CC), GREEN]).borderTopColor?.toLowerCase()).toBe('currentcolor');
    expect(applyBordersPhase5([...side('INSET', red), GREEN]).borderTopColor).toBe('rgba(255, 0, 0, 1)');
    expect(applyBordersPhase5([...side('INSET', CC).slice(0, 2), GREEN]).borderTopColor).toBeUndefined();
  });

  it('reports, and keeps the keyword, when the colour is only inherited', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {});
    expect(applyBordersPhase5(side('INSET', CC)).borderTopColor?.toLowerCase()).toBe('currentcolor');
    expect(warn).toHaveBeenCalledOnce();
    warn.mockRestore();
  });
});
