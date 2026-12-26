// @vitest-environment jsdom
// Wave 58 lane L20 U1 — `overflow: hidden` on a table cuts at the table box, not
// at the wrapper with its caption. Tables are css21-errata/s-11-1-1b-001 and
// -002 as converted; the rects are what Chrome 155 reports for the pages.
import { act, createElement } from 'react';
import { createRoot } from 'react-dom/client';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { ComposedNode } from '../../src/renderer/Composer';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

/** Drawn [top, bottom] of each component; jsdom has no layout. */
let rects: Record<string, [number, number]> = {};
beforeEach(() => {
  const of = (el: Element) => rects[el.getAttribute('data-component-id') ?? ''] ?? [0, 0];
  vi.spyOn(Element.prototype, 'getBoundingClientRect').mockImplementation(function (this: Element) {
    const [top, bottom] = of(this);
    return { top, bottom, height: bottom - top } as DOMRect;
  });
  vi.spyOn(HTMLElement.prototype, 'offsetHeight', 'get').mockImplementation(function (this: HTMLElement) {
    return of(this)[1] - of(this)[0];
  });
});
afterEach(() => { vi.restoreAllMocks(); document.body.innerHTML = ''; });

const node = (id: string, sourceTag: string, properties: unknown[] = [], children: unknown[] = []) =>
  ({ component: { id, name: id, properties, meta: { sourceTag } }, children });
const hidden = [{ type: 'OverflowX', data: 'HIDDEN' }, { type: 'OverflowY', data: 'HIDDEN' }];

/** The clip-path of the row after the render. */
function rowClip(caption: unknown[], table: unknown[] = hidden): string {
  const row = node('row', 'tr', [], [node('cell', 'td', [], [node('box', 'div')])]);
  const tree = node('table', 'table', table, [node('caption', 'caption', caption), row]);
  const host = document.body.appendChild(document.createElement('div'));
  act(() => createRoot(host).render(createElement(NodeRenderer, { node: tree as unknown as ComposedNode })));
  return (host.querySelector('tr') as HTMLElement).style.clipPath;
}
const below = [{ type: 'CaptionSide', data: { type: 'bottom' } }, { type: 'MarginTop', data: { px: 10 } }];

describe('overflow: hidden on a table with a caption', () => {
  it('cuts what sticks out into the strip of a caption below (002)', () => {
    rects = { table: [50, 80], caption: [80, 80], row: [50, 70], cell: [50, 70], box: [50, 85] };
    expect(rowClip(below)).toBe('inset(-100vmax -100vmax 0px -100vmax)');
  });
  it('cuts what sticks out into the strip of a caption above (001)', () => {
    rects = { table: [50, 80], caption: [50, 50], row: [60, 80], cell: [60, 80], box: [45, 80] };
    expect(rowClip([{ type: 'MarginBottom', data: { px: 10 } }])).toBe('inset(0px -100vmax -100vmax -100vmax)');
  });
  it('counts the table edge without the shift of a relative caption', () => {
    rects = { table: [50, 90], caption: [100, 110], row: [50, 70], cell: [50, 70], box: [50, 85] };
    const moved = [...below, { type: 'Position', data: 'RELATIVE' }, { type: 'Top', data: { px: 20 } }];
    expect(rowClip(moved)).toBe('inset(-100vmax -100vmax 0px -100vmax)');
  });
  it('leaves a table alone when nothing sticks out, or when it does not clip', () => {
    rects = { table: [50, 80], caption: [80, 80], row: [50, 70], cell: [50, 70], box: [50, 70] };
    expect(rowClip(below)).toBe('');
    rects.box = [50, 85];
    expect(rowClip(below, [])).toBe('');
  });
});
