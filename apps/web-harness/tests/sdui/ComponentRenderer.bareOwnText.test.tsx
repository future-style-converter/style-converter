// wave 57 lane L1 (U4) — a childless component's own text stays a bare text node when
// something else shares its line: src/sdui/bareOwnText.ts. The components are the ones of the
// wave57-open run (css-pseudo/first-letter-with-before-after, css-display/display-contents-*),
// with the zero-valued computed longhands left out.
//
// WPT_MODE is read once from the URL, so each describe stubs it and imports the module anew.

import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import type { IRComponent } from '@style-converter/web/core/ir/IRModels';

type Renderer = typeof import('../../src/sdui/ComponentRenderer').ComponentRenderer;

/** A component as the wire carries it, without the scaffolding. */
const comp = (over: Partial<IRComponent>): IRComponent => ({ id: 'x', name: 'X', properties: [], ...over });

/** `#t1` of first-letter-with-before-after: `::before { content: "F" }`, text "irst-letter". */
const T1 = comp({
  properties: [{ type: 'Display', data: 'BLOCK' }] as IRComponent['properties'],
  text: 'irst-letter',
  pseudos: { before: { properties: { content: '"F"' }, _text: 'F' } } as IRComponent['pseudos'],
});

/** Import the renderer as the page would with this query string. */
async function load(search: string): Promise<Renderer> {
  vi.stubGlobal('window', { location: { search } });
  vi.resetModules();
  return (await import('../../src/sdui/ComponentRenderer')).ComponentRenderer;
}

describe('composed WPT capture', () => {
  let ComponentRenderer: Renderer;
  beforeEach(async () => { ComponentRenderer = await load('?wpt=1&wptComposed=1'); }, 30000);
  afterEach(() => { vi.unstubAllGlobals(); });
  const html = (c: IRComponent) => renderToStaticMarkup(<ComponentRenderer node={{ component: c, children: [] }} />);

  it('keeps ::before text and own text on one line', () => {
    // The text follows the generated box directly: no block span opens a second line.
    expect(html(T1)).toMatch(/F<\/span>irst-letter<\/div>$/);
  });

  it('adds nothing beside generated text when there is no own text', () => {
    // `#t2` of the same test: before text only. The empty block used to follow it.
    const t2 = comp({ pseudos: { before: { properties: { content: '"First-letter"' }, _text: 'First-letter' } } as IRComponent['pseudos'] });
    expect(html(t2)).toMatch(/First-letter<\/span><\/div>$/);
  });

  it('leaves the text of a display:contents element in its parent\'s line', () => {
    // display-contents-inline-001: `<span>P<div style="display:contents">AS</div>S</span>`.
    const contents = comp({ properties: [{ type: 'Display', data: 'CONTENTS' }] as IRComponent['properties'], text: 'AS' });
    expect(html(contents)).toMatch(/>AS<\/div>$/);
    expect(html(contents)).not.toMatch(/display:\s*block/);
  });

  it('breaks the line between two bare texts with a real <br>', () => {
    // css-pseudo/first-line-inherited-no-transition: `<span>Should be bold<br>Should not be bold</span>`, read from the
    // live page, so the br says `display: inline`.
    const inline = [{ type: 'Display', data: 'INLINE' }] as IRComponent['properties'];
    const text = (id: string, t: string) => ({ component: comp({ id, name: id, properties: inline, text: t, meta: { sourceTag: 'span' } }), children: [] });
    const br = (properties: IRComponent['properties']) =>
      ({ component: comp({ id: 'b', name: 'b', properties, meta: { sourceTag: 'br', role: 'line-break' } }), children: [] });
    const p = comp({ meta: { sourceTag: 'p' } });
    const page = (b: ReturnType<typeof br>) =>
      renderToStaticMarkup(<ComponentRenderer node={{ component: p, children: [text('a', 'one'), b, text('c', 'two')] }} />);
    expect(page(br(inline))).toMatch(/>one<\/span><br[^>]*\/><span[^>]*>two</);
    // Without a declared display too (wave 60): the lines of `<p>one<br>two</p>` are lines of the paragraph, or `widows` and
    // a column of a stated height count none.
    expect(page(br([]))).toMatch(/>one<\/span><br[^>]*\/><span[^>]*>two</);
  });

  it('keeps the marker and the text of a display:list-item div in one line (U5)', () => {
    // css-lists/change-list-style-position-002, the innermost div: `inside` marker, then "text".
    const item = comp({
      properties: [{ type: 'Display', data: 'LIST_ITEM' }, { type: 'ListStylePosition', data: 'INSIDE' }] as IRComponent['properties'],
      text: 'text',
    });
    expect(html(item)).toMatch(/display:list-item[^>]*>text<\/div>$/);
  });

  // wave 60: the property samples of text-overflow and empty-cells.
  it('leaves the text bare that text-overflow cuts, and a cell without text empty', () => {
    const cut = [{ type: 'TextOverflow', data: { type: 'ellipsis' } }] as unknown as IRComponent['properties'];
    expect(html(comp({ properties: cut, text: 'A long line' }))).toMatch(/text-overflow:ellipsis[^>]*>A long line<\/div>$/);
    expect(html(comp({ meta: { sourceTag: 'td' } }))).not.toMatch(/<span/);
  });

  it('still wraps the text of a plain block that holds nothing else', () => {
    // The common case is untouched, so every other capture keeps its markup.
    expect(html(comp({ text: 'plain' }))).toMatch(/<span style="display:block[^"]*">plain<\/span><\/div>$/);
  });
});

describe('outside the WPT capture', () => {
  afterEach(() => { vi.unstubAllGlobals(); });
  it('keeps the placeholder, so the committed baselines keep their markup', async () => {
    const ComponentRenderer = await load('');
    const html = renderToStaticMarkup(<ComponentRenderer node={{ component: T1, children: [] }} />);
    expect(html).toMatch(/<span style="display:block[^"]*">irst-letter<\/span>/);
  }, 30000);
});
