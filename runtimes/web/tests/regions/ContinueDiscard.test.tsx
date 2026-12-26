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

  // discard-multicol-001 and -002: seven bare lines, two to a column of 9ch
  // with a gap of one; the last one is in a fourth column.
  const lines = (marker?: string) => {
    const box = document.createElement('div');
    box.textContent = 'Line 1\nLine 2\nLine 3\nLine 4\nLine 5\nLine 6\nLine 7';
    box.style.cssText = 'column-count: 3; column-gap: 10px';
    document.body.appendChild(box);
    Object.defineProperties(box, { scrollWidth: { value: 290 }, clientWidth: { value: 290 } });
    vi.spyOn(Element.prototype, 'getBoundingClientRect').mockImplementation(function (this: Element) {
      const width = this === box ? 290 : (this.textContent ?? '').length * 10;
      return { left: 0, right: width, width, height: 40 } as DOMRect;
    });
    const at = (i: number) => {
      const [n, column] = [Math.floor(i / 7), i % 7];                // seven characters a line, line feed included
      const [left, top] = [Math.floor(n / 2) * 100 + column * 10, (n % 2) * 20];
      return { left, right: left + 10, top, bottom: top + 20, width: 10 };
    };
    Range.prototype.getClientRects = function (this: Range) { return [at(this.startOffset)] as unknown as DOMRectList; };
    discardOverflowColumns(box, marker);
    return box;
  };
  afterEach(() => { delete (Range.prototype as Partial<Range>).getClientRects; });

  it('ends the text at the last line of the last column', () => {
    const box = lines();
    expect(box.textContent).toBe('Line 1\nLine 2\nLine 3\nLine 4\nLine 5\nLine 6\n');
    expect(box.style.getPropertyValue('column-fill')).toBe('auto');
  });

  it('puts the block-ellipsis marker behind it', () => {
    expect(lines('\u2026').textContent).toBe('Line 1\nLine 2\nLine 3\nLine 4\nLine 5\nLine 6\u2026');
  });

  it('says so when the box is still wider than itself', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {});
    const box = document.createElement('div');
    // jsdom has no layout: the 344px box whose fourth column ends at 460.
    Object.defineProperties(box, { scrollWidth: { value: 460 }, clientWidth: { value: 344 } });
    discardOverflowColumns(box);
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('still overflows sideways'));
  });
});
