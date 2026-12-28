// wave 60 — LineBreaks.ts: a `br` is a real <br>, but for one that ends a line which a block or a float has ended already.
import { describe, it, expect } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import type { IRComponent } from '../../src/core/ir/IRModels';
import type { ComposedNode } from '../../src/renderer/Composer';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';

type Props = IRComponent['properties'];
let id = 0;
const node = (over: Partial<IRComponent>, children: ComposedNode[] = []): ComposedNode =>
  ({ component: { id: `n${id += 1}`, name: 'n', properties: [], ...over } as IRComponent, children });
const px = (type: string, v: number) => ({ type, data: { type: 'length', px: v } });
/** The two breaks of css-position/position-fixed-root-element-flex, as the wire has them. */
const br = (height: number | null, more: unknown[] = []) => node({
  properties: [...(height === null ? [] : [px('Width', 0), px('Height', height)]), ...more] as Props,
  meta: { sourceTag: 'br', role: 'line-break' } as IRComponent['meta'],
});
const span = (text: string, properties: unknown[] = []) =>
  node({ text, properties: properties as Props, meta: { sourceTag: 'span' } as IRComponent['meta'] });
const html = (children: ComposedNode[], over: Partial<IRComponent> = {}) =>
  renderToStaticMarkup(<NodeRenderer node={node(over, children)} />);
const breaks = (markup: string) => (markup.match(/<br/g) ?? []).length;

describe('line breaks', () => {
  it('draws one empty line between two blocks of text, not two', () => {
    const page = html([node({ text: 'one' }), br(0), br(20), node({ text: 'two' })]);
    expect(page).toMatch(/<span[^>]*style="display:block;width:0;height:0"><\/span><br/);
    expect(breaks(page)).toBe(1);
  });

  it('draws nothing but the clear behind a row of floats', () => {
    // css-grid/abspos/grid-abspos-staticpos-justify-self-img-001: floated grids, then `br { clear: both }`.
    const float = () => node({ properties: [{ type: 'Display', data: 'GRID' }, { type: 'Float', data: 'LEFT' }] as unknown as Props });
    const page = html([float(), float(), br(0, [{ type: 'Clear', data: 'BOTH' }, px('MarginTop', 24)]), float()]);
    expect(breaks(page)).toBe(0);
    expect(page).toContain('style="display:block;width:0;height:0;clear:both"');
  });

  it('leaves the height of an empty line to the browser', () => {
    // `<p><br></p>`, and `<p>a</p><br><p>b</p>` on a page with a line height the reader could not work out.
    expect(breaks(html([br(20)], { meta: { sourceTag: 'p' } as IRComponent['meta'] }))).toBe(1);
    expect(breaks(html([node({ text: 'a', meta: { sourceTag: 'p' } as IRComponent['meta'] }), br(20)]))).toBe(1);
  });

  it('is a real <br> behind inline content, and so is the next one', () => {
    expect(breaks(html([span('one'), br(0), br(20), span('two')]))).toBe(2);
    expect(breaks(html([node({ text: 'x', properties: [{ type: 'Display', data: 'INLINE_BLOCK' }] as unknown as Props }), br(0)]))).toBe(1);
    // The parent's own words stand before its children.
    expect(breaks(html([br(0)], { text: 'one' }))).toBe(1);
    // A float, an absolute box or a hidden one between the words and the break is not in the line.
    const box = (type: string, data: string) => node({ text: 'x', properties: [{ type, data }] as unknown as Props });
    for (const b of [box('Float', 'LEFT'), box('Position', 'ABSOLUTE'), box('Display', 'NONE')]) {
      expect(breaks(html([span('one'), b, br(0)]))).toBe(1);
    }
    expect(breaks(html([node({ properties: [{ type: 'Display', data: 'CONTENTS' }] as unknown as Props }), br(0)]))).toBe(1);
  });

  it('is a real <br> in the inline content of meta.runs, whatever stands before it', () => {
    const b = br(0);
    const block = node({ text: 'box' });
    const runs = [{ text: 'onetwo' }, { child: block.component.id }, { child: b.component.id }];
    const page = html([block, b], { text: 'onetwo', meta: { runs } as unknown as IRComponent['meta'] });
    expect(breaks(page)).toBe(1);
  });

  it('is a real <br> without a measured height, and with a display of its own', () => {
    expect(breaks(html([node({ text: 'one' }), br(null)]))).toBe(1);
    expect(breaks(html([node({ text: 'one' }), br(0, [{ type: 'Display', data: 'INLINE' }])]))).toBe(1);
  });
});
