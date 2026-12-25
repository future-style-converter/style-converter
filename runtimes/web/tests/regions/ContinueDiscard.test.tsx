// @vitest-environment jsdom
// wave-56 L7-U6 — css-overflow/line-clamp/discard/discard-multicol-003: three
// columns hold "Column 1..3"; "Overflow column" begins a fourth one and the
// spanner follows it. jsdom has no layout, so the column x positions are
// stubbed at what that 47ch box lays out (box border edge 30..374).
import { describe, it, expect, vi, afterEach } from 'vitest';
import { createElement, act } from 'react';
import { createRoot } from 'react-dom/client';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';
import { discardOverflowColumns } from '../../src/engine/regions/ContinueDiscard';
import type { ComposedNode } from '../../src/renderer/Composer';
import type { IRComponent, IRProperty } from '../../src/core/ir/IRModels';

// React 19 requires the act-environment opt-in for client-side act().
(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

// Left edge of each child, by its text.
const LEFT: Record<string, number> = {
  'Column 1': 30, 'Column 2': 146, 'Column 3': 262, 'Overflow column': 378, 'Spanner 1': 30,
};

const node = (id: string, text: string | undefined, properties: IRProperty[], children: ComposedNode[] = []) => ({
  component: { id, name: id, text, properties } as unknown as IRComponent,
  children,
});

// The wire of component 134 and its five children, trimmed to what matters.
const multicol = (continues: boolean) => node('mc', undefined, [
  { type: 'ColumnCount', data: 3 },
  ...(continues ? [{ type: 'Continue', data: 'DISCARD' }] : []),
], Object.keys(LEFT).map((t) => node(t, t, [])));

function hiddenTexts(continues: boolean): string[] {
  vi.spyOn(Element.prototype, 'getBoundingClientRect')
    .mockReturnValue({ right: 374 } as DOMRect);
  vi.spyOn(Element.prototype, 'getClientRects').mockImplementation(function (this: Element) {
    return [{ left: LEFT[this.textContent ?? ''] ?? 0 }] as unknown as DOMRectList;
  });
  const host = document.createElement('div');
  document.body.appendChild(host);
  const root = createRoot(host);
  act(() => root.render(createElement(NodeRenderer, { node: multicol(continues) })));
  const out = Array.from(host.querySelectorAll<HTMLElement>('[data-component-id]'))
    .filter((e) => e.style.display === 'none').map((e) => e.textContent ?? '');
  act(() => root.unmount());
  host.remove();
  return out;
}

afterEach(() => vi.restoreAllMocks());

describe('continue: discard on multicol', () => {
  it('hides the overflow column and everything after it', () => {
    expect(hiddenTexts(true)).toEqual(['Overflow column', 'Spanner 1']);
  });

  it('touches nothing without the property', () => {
    expect(hiddenTexts(false)).toEqual([]);
  });

  // discard-multicol-001: seven bare lines, no element child — the last line
  // overflows and nothing can be hidden, which must not pass in silence.
  it('reports text left in an overflow column', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {});
    const box = document.createElement('div');
    box.textContent = 'Line 1\nLine 2\nLine 3\nLine 4\nLine 5\nLine 6\nLine 7';
    // jsdom has no layout: the 344px box whose fourth column ends at 460.
    Object.defineProperties(box, { scrollWidth: { value: 460 }, clientWidth: { value: 344 } });
    discardOverflowColumns(box);
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('still overflows sideways'));
  });
});
