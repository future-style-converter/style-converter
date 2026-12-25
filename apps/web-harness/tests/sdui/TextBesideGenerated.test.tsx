// Wave 57, lane L9 (U9) — an element's text beside its generated ::before.
// Wire: css-counter-styles/counter-style-at-rule/disclosure-styles, its first
// `<p dir="ltr">`, as extracted.
import { describe, it, expect, vi, afterEach } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import type { IRComponent } from '@style-converter/web/core/ir/IRModels';
import { textBesideGenerated } from '../../src/sdui/TextBesideGenerated';

const wire = (before: Record<string, string> = { content: '"▸" " "' }): IRComponent => ({
  id: 'p', name: 'disclosure-styles__0__2', properties: [{ type: 'Direction', data: 'LTR' }], text: 'closed ltr',
  pseudos: { before: { properties: before, _text: '▸ ' } }, meta: { sourceTag: 'p' },
} as unknown as IRComponent);

describe('text beside a generated box', () => {
  afterEach(() => { vi.unstubAllGlobals(); });

  const render = async (search: string, component: IRComponent) => {
    vi.stubGlobal('window', { location: { search } });
    vi.resetModules();
    const { ComponentRenderer } = await import('../../src/sdui/ComponentRenderer');
    return renderToStaticMarkup(<ComponentRenderer node={{ component, children: [] }} />);
  };

  it('is a bare text node in a WPT capture, so both stand on one line', async () => {
    const html = await render('?wpt=1&wptComposed=1', wire());
    expect(html).toMatch(/closed ltr<\/p>$/);
    expect(html).not.toMatch(/display:\s*block/);
  }, 30000);

  it('keeps the block wrapper when nothing stands beside the text', async () => {
    const alone = { ...wire(), pseudos: undefined } as IRComponent;
    expect(await render('?wpt=1&wptComposed=1', alone)).toMatch(/display:\s*block/);
    // Outside WPT capture the committed baselines keep their markup.
    expect(await render('', wire())).toMatch(/display:\s*block/);
  }, 30000);

  it('does not count a positioned, floated or textless ::before', () => {
    expect(textBesideGenerated(wire())).toBe(true);
    expect(textBesideGenerated(wire({ position: 'absolute' }))).toBe(false);
    expect(textBesideGenerated(wire({ float: 'left' }))).toBe(false);
    expect(textBesideGenerated({ ...wire(), pseudos: { before: { properties: { content: '""' } } } } as unknown as IRComponent)).toBe(false);
  });
});
