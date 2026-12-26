// @vitest-environment jsdom
// Wave 58 lane L20 (audit A9.6, A9.7) — the end of a clamped box's last line.
// Texts and widths are those of css-overflow/line-clamp/block-ellipsis-0NN.
import { act, createElement } from 'react';
import { createRoot } from 'react-dom/client';
import { renderToStaticMarkup } from 'react-dom/server';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { IRProperty } from '../../src/core/ir/IRModels';
import type { ComposedNode } from '../../src/renderer/Composer';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';
import { applyLineClamp } from '../../src/engine/typography/LineClampApplier';
import { lineClampRef, placeClamp } from '../../src/engine/typography/LineClampPlacement';
import { installMonospaceLayout } from './_monospaceLayout';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

const MARK = 'This time, Mark, who had always been the center of attention in\n'
  + 'any social gathering, walked into the room uncharacteristically\n'
  + 'quietly, barely speaking as he settled into a chair.';
const request = (lines: number) => ({ lines, marker: '\u2026', authorClips: false });

function box(html: string, cols: number, ws = 'normal'): HTMLElement {
  const el = document.createElement('div');
  Object.assign(el.dataset, { cols: String(cols), ws });
  el.style.cssText = `display: -webkit-box; overflow: hidden; text-align: start; white-space: ${ws}`;
  el.innerHTML = html;
  document.body.appendChild(el);
  return el;
}
const shown = (el: HTMLElement) => Array.from(el.childNodes)
  .filter((n) => (n as HTMLElement).style?.display !== 'none').map((n) => n.nodeName === 'BR' ? '\n' : n.textContent).join('');

beforeEach(installMonospaceLayout);
afterEach(() => { vi.restoreAllMocks(); document.body.innerHTML = ''; });

describe('placeClamp', () => {
  it('hides back to a word end, not to any letter (001)', () => {
    const el = box(MARK, 63);
    placeClamp(el, request(2));
    expect(shown(el)).toMatch(/walked into the room\u2026$/);
    expect(el.style.overflow).toBe('visible');
  });
  it('leaves the marker alone on a line without an opportunity (013, white-space: pre)', () => {
    const el = box(MARK, 63, 'pre');
    placeClamp(el, request(2));
    expect(shown(el)).toBe('This time, Mark, who had always been the center of attention in\n\u2026');
  });
  it('drops the space that hangs before the marker (029)', () => {
    const el = box('123 456', 5);
    placeClamp(el, request(1));
    expect(shown(el)).toBe('123\u2026');
  });
  it('sets the marker before a <br>, not on the line after it', () => {
    const el = box('Line 1<br>Line 2<br>Line 3', 20);
    placeClamp(el, { ...request(2), marker: '--' });
    expect(shown(el)).toBe('Line 1\nLine 2--');
  });
  it('does not cut inside a nowrap span (027)', () => {
    const el = box('attention in any social gathering, walked <span style="white-space:nowrap">into the room uncharacteristically</span> quietly', 63);
    placeClamp(el, request(1));
    expect(shown(el)).toBe('attention in any social gathering, walked\u2026');
  });
  it('keeps the browser\u2019s own clamp where it is right, and the undo restores everything', () => {
    const short = box('Line 1\nLine 2\nLine 3', 20, 'pre');
    const [css, html] = [short.style.cssText, short.innerHTML];
    expect(placeClamp(short, request(2))).toBeNull();
    expect([short.style.cssText, short.innerHTML]).toEqual([css, html]);
    const cut = box(MARK, 63);
    const before = [cut.style.cssText, cut.innerHTML];
    placeClamp(cut, request(2))!();
    expect([cut.style.cssText, cut.innerHTML]).toEqual(before);
  });
  // Review wave 58: rects are drawn sizes. Under `scale(0.5)` the 40 px box was
  // pinned to 20 px, under a quarter turn every letter counted as a line.
  it.each([
    ['transform', 'scale(0.5)'], ['transform', 'matrix(0, 1, -1, 0, 0, 0)'], ['transform', 'matrix(-1, 0, 0, 1, 0, 0)'],
    ['transform', 'rotate3d(1, 0, 0, 45deg)'], ['rotate', '180deg'], ['scale', '2'],
  ])('leaves the box to the browser under %s: %s', (property, value) => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {});
    const el = box(MARK, 63);
    const real = window.getComputedStyle.bind(window);
    // jsdom does not resolve transforms; the body is an ancestor of the box.
    vi.spyOn(window, 'getComputedStyle').mockImplementation((e) => e === document.body
      ? { [property]: value } as unknown as CSSStyleDeclaration : real(e));
    const before = [el.style.cssText, el.innerHTML];
    expect(placeClamp(el, request(2))).toBeNull();
    expect([el.style.cssText, el.innerHTML]).toEqual(before);
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('scaled or turned'));
  });
  it('runs under a pure move, and pins the height of the styles, not of the rect', () => {
    const el = box(MARK, 63);
    el.style.height = '41.5px';                                       // the stub's rect says 20
    const real = window.getComputedStyle.bind(window);
    vi.spyOn(window, 'getComputedStyle').mockImplementation((e) => e === document.body
      ? { transform: 'matrix(1, 0, 0, 1, 30, -7.5)', rotate: 'none', scale: '1' } as unknown as CSSStyleDeclaration : real(e));
    expect(placeClamp(el, request(2))).not.toBeNull();
    expect(el.style.height).toBe('41.5px');
  });
  it('the ref hands the box back to React as it was', () => {
    const el = box(MARK, 63);
    const before = el.innerHTML;
    const cleanup = lineClampRef(request(2))(el) as () => void;
    expect(el.querySelector('[data-clamp-marker]')).not.toBeNull();
    cleanup();
    expect(el.innerHTML).toBe(before);
  });
});

describe('NodeRenderer', () => {
  const render = (properties: IRProperty[]) => {
    const node = { component: { id: 'c', name: 'c', text: MARK, properties }, children: [] } as unknown as ComposedNode;
    const host = document.createElement('div');
    host.dataset.cols = '63';
    document.body.appendChild(host);
    act(() => createRoot(host).render(createElement(NodeRenderer, { node })));
    return host.querySelector('[data-clamp-marker]');
  };
  const lines = (extra = {}) => [{ type: 'LineClamp', data: { type: 'lines', count: 1, ...extra } }] as IRProperty[];
  it('runs the pass for a line count, and for nothing else', () => {
    expect(render(lines())?.textContent).toBe('\u2026');
    expect(render(lines({ ellipsis: { type: 'string', value: '--' } }))?.textContent).toBe('--');
    expect(render(lines({ ellipsis: { type: 'no-ellipsis' } }))).toBeNull();
    expect(render([])).toBeNull();
  });
});

describe('the clamp without a marker (023)', () => {
  it('cuts lines, not the end of a wide word, and keeps its formatting context', () => {
    expect(applyLineClamp({ value: 4, auto: true, autoLines: 4 }))
      .toMatchObject({ maxHeight: '4lh', overflowX: 'visible', overflowY: 'clip', display: 'flow-root' });
  });
  it.each([
    ['div', [], 'flow-root', 'clip'],
    ['li', [], 'flow-root list-item', 'clip'],
    ['td', [], '', 'hidden'],
    ['caption', [], '', 'hidden'],
    ['summary', [], '', 'hidden'],
    ['span', [], '', 'hidden'],
    ['li', [{ type: 'Display', data: 'BLOCK' }], 'flow-root', 'clip'],
    ['div', [{ type: 'Display', data: 'FLEX' }], 'flex', 'hidden'],
  ])('leaves <%s> %j its box type', (sourceTag, extra, display, overflowY) => {
    const properties = [{ type: 'LineClamp', data: { type: 'lines', count: 2, ellipsis: { type: 'no-ellipsis' } } }, ...extra];
    const node = { component: { id: 'c', name: 'c', text: MARK, properties, meta: { sourceTag } }, children: [] };
    const html = renderToStaticMarkup(createElement(NodeRenderer, { node: node as unknown as ComposedNode }));
    const style = /style="([^"]*)"/.exec(html)![1];
    expect(/(?:^|;)display:([^;]*)/.exec(style)?.[1] ?? '').toBe(display);
    expect(style).toContain('max-height:2lh');
    expect(style).toContain(`overflow-y:${overflowY}`);
  });
});
