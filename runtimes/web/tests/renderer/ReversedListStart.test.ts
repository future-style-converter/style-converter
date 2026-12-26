// Wave 58 lane L20 — css-lists-3 §4.4.2 start of an `<ol reversed>`.
// The lists are those of css-lists/counter-list-item.
import { describe, expect, it } from 'vitest';
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import type { ComposedNode } from '../../src/renderer/Composer';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';
import { reversedListStart } from '../../src/renderer/ReversedListStart';

const li = (value?: string, display?: string): ComposedNode => ({
  component: {
    id: 'i', name: 'i', properties: display ? [{ type: 'Display', data: display }] : [],
    meta: { sourceTag: 'li', ...(value ? { attrs: { value } } : {}) },
  }, children: [],
} as unknown as ComposedNode);
const ol = (attrs: Record<string, unknown>, children: ComposedNode[]): ComposedNode =>
  ({ component: { id: 'o', name: 'o', properties: [], meta: { sourceTag: 'ol', attrs } }, children } as unknown as ComposedNode);
const third = [li(), li(), li('30'), li(), li('35'), li()];

describe('reversedListStart', () => {
  it('reaches the element the renderer writes', () => {
    const html = renderToStaticMarkup(createElement(NodeRenderer, { node: ol({ reversed: true }, third) }));
    expect(html).toMatch(/^<ol[^>]* start="32"/);
  });
  it('counts back from the first item with a value: 32 31 30 29 35 34', () => {
    expect(reversedListStart('ol', ol({ reversed: true }, third))).toEqual({ start: 32 });
  });
  it('an item without a box takes no number', () => {
    expect(reversedListStart('ol', ol({ reversed: true }, [li(undefined, 'NONE'), li(), li('30')]))).toEqual({ start: 31 });
  });
  it('leaves the browser alone: no value, an author start, a forward list, another element', () => {
    expect(reversedListStart('ol', ol({ reversed: true }, [li(), li()]))).toEqual({});
    expect(reversedListStart('ol', ol({ reversed: true, start: '30' }, third))).toEqual({});
    expect(reversedListStart('ol', ol({}, third))).toEqual({});
    expect(reversedListStart('div', ol({ reversed: true }, third))).toEqual({});
  });
});
