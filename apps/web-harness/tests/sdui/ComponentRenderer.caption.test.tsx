// wave-57 lane L11 (U2) — a `<caption>` must reach the browser as a caption.
//
// As a <div> it was wrapped in an anonymous cell INSIDE the table's grid box
// (CSS 2.1 §17.2.1), so the table's border spacing stood round it. The table
// below is CSS2/css21-errata/s-11-1-1b-001 as wave57-open has it.

import { describe, it, expect } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { ComponentRenderer } from '../../src/sdui/ComponentRenderer';
import type { ComposedNode } from '../../src/sdui/Composer';
import type { IRComponent } from '@style-converter/web/core/ir/IRModels';

// One component with its source tag, no scaffolding.
function node(id: string, sourceTag: string, properties: unknown[], children: ComposedNode[] = []): ComposedNode {
  return { component: { id, name: id, properties, meta: { sourceTag } } as unknown as IRComponent, children };
}

describe('a table caption', () => {
  it('is a real <caption>, first child of the real <table>', () => {
    const caption = node('c', 'caption', [{ type: 'MarginBottom', data: { px: 10 } }]);
    const row = node('r', 'tr', [], [node('d', 'td', [])]);
    const table = node('t', 'table', [
      { type: 'OverflowX', data: 'HIDDEN' }, { type: 'OverflowY', data: 'HIDDEN' },
      { type: 'BorderSpacing', data: { type: 'single', px: 0 } },
    ], [caption, row]);
    const html = renderToStaticMarkup(<ComponentRenderer node={table} />);
    // Opening tags in document order, attributes left out.
    const tags = [...html.matchAll(/<([a-z]+)[\s>]/g)].map((m) => m[1]);
    expect(tags.slice(0, 2)).toEqual(['table', 'caption']);
    expect(html).toMatch(/<caption[^>]*margin-bottom:10px/);
    expect(html).toContain('</caption>');
  });
});
