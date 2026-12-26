// Wave 58 lane L20 — text on the marker's line. Wire: css-ui/
// appearance-auto-details-list-item, as extracted.
import { describe, it, expect, vi, afterEach } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import type { IRComponent } from '@style-converter/web/core/ir/IRModels';

const auto = [{ type: 'Appearance', data: { type: 'auto' } }];
const summary = { id: 's', name: 'n', properties: [], text: 'Summary', meta: { sourceTag: 'summary' } } as unknown as IRComponent;
const item = { id: 'l', name: 'n', properties: auto, text: 'List Item', meta: { sourceTag: 'li' } } as unknown as IRComponent;

describe('list items of a WPT capture', () => {
  afterEach(() => { vi.unstubAllGlobals(); });
  const render = async (search: string, component: IRComponent) => {
    vi.stubGlobal('window', { location: { search } });
    vi.resetModules();
    const { ComponentRenderer } = await import('../../src/sdui/ComponentRenderer');
    return renderToStaticMarkup(<ComponentRenderer node={{ component, children: [] }} />);
  };

  it('a summary keeps its text beside the triangle', async () => {
    expect(await render('?wpt=1&wptComposed=1', summary)).toMatch(/^<summary[^>]*>Summary<\/summary>$/);
  }, 30000);
  it('appearance: auto is left off an li (Chrome drops its marker), and kept on a control', async () => {
    expect(await render('?wpt=1&wptComposed=1', item)).not.toContain('appearance');
    const button = { ...item, meta: { sourceTag: 'button' } } as IRComponent;
    expect(await render('?wpt=1&wptComposed=1', button)).toContain('appearance:auto');
  }, 30000);
});
