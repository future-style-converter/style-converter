// @vitest-environment jsdom
// wave-56 L7-U5 — css-color/border-color-currentcolor.
import { act, createElement } from 'react';
import { createRoot } from 'react-dom/client';
import { describe, it, expect } from 'vitest';
import { applyBordersPhase5 } from '../../src/engine/borders/_dispatch';
import type { ComposedNode } from '../../src/renderer/Composer';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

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

  it('keeps the keyword when the colour is only inherited', () => {
    expect(applyBordersPhase5(side('INSET', CC)).borderTopColor?.toLowerCase()).toBe('currentcolor');
  });

  it('and reads the inherited colour from the page, on a picture too (wave 58 L20)', () => {
    // Component 088 with its colour on the parent.
    const node = (id: string, properties: unknown[], sourceTag: string, children: ComposedNode[] = []) =>
      ({ component: { id, name: id, properties, meta: { sourceTag } }, children }) as unknown as ComposedNode;
    const tree = node('parent', [GREEN], 'div', [node('box', side('INSET', CC), 'div'), node('pic', side('RIDGE', CC), 'img')]);
    const host = document.createElement('div');
    document.body.appendChild(host);
    act(() => createRoot(host).render(createElement(NodeRenderer, { node: tree })));
    const colour = (id: string) => host.querySelector<HTMLElement>(`[data-component-id="${id}"]`)!.style.borderTopColor;
    expect([colour('box'), colour('pic')]).toEqual(['rgb(0, 128, 0)', 'rgb(0, 128, 0)']);
    host.remove();
  });
});
