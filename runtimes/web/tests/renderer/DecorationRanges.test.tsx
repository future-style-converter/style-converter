// DecorationRanges.test.tsx — wave 57 (lane L3): `meta.decorations` entries
// that cover part of the text. The wires are the converter's output for the
// named WPT tests, so the shapes are the ones a real page produces.
import { describe, it, expect } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';
import { decoratedText, hasDecorationRanges } from '../../src/renderer/DecorationRanges';
import type { IRComponent, IRDecoration } from '../../src/core/ir/IRModels';

const html = (text: string, decorations: IRDecoration[], properties: IRComponent['properties'] = []) =>
  renderToStaticMarkup(<NodeRenderer
    node={{ component: { id: 'd', name: 'D', text, properties, meta: { decorations } }, children: [] }} />);

describe('ranged decorations', () => {
  // css-text-decor/text-decoration-inset-001: <p>The quick <u>brown</u> fox…
  it('underlines the decorated word, not the sentence', () => {
    const out = html('The quick brown fox', [{ line: 'underline', start: 10, end: 15, inset: '10px -10px' }]);
    expect(out).toContain('The quick <span data-decoration="underline"');
    expect(out).toContain('>brown</span> fox');
    // The property has no React type yet; the declaration must still go out.
    expect(out).toContain('text-decoration-inset:10px -10px');
    // Exactly one box: the whole text is not wrapped as well.
    expect(out.match(/data-decoration/g)).toHaveLength(1);
  });

  // css-text-decor/text-decoration-inset-009: three nested boxes, and only
  // the innermost one declares `text-underline-offset`.
  it('nests boxes and gives each its own offset', () => {
    const out = html('Test green line', [
      { line: 'underline', color: 'red', offset: 'auto' },
      { line: 'underline', color: 'green', start: 5, end: 10, offset: '10px' },
    ]);
    expect(out).toMatch(/red[^>]*>Test <span[^>]*green[^>]*>green<\/span> line<\/span>/);
    expect(out).toContain('text-underline-offset:auto');
    expect(out).toContain('text-underline-offset:10px');
  });

  it('keeps two sibling boxes apart and an equal range nested', () => {
    // The wrapper is spelled as [line …] so the tree is readable.
    const tree = (d: IRDecoration[]) => (decoratedText('ab cd ef', d,
      (e, _k, c) => `[${e.line} ${(c as string[]).join('')}]`) as string[]).join('');
    expect(tree([{ line: 'underline', start: 0, end: 2 }, { line: 'overline', start: 3, end: 5 }]))
      .toBe('[underline ab] [overline cd] ef');
    expect(tree([{ line: 'underline', start: 3, end: 5 }, { line: 'overline', start: 3, end: 5 }]))
      .toBe('ab [underline [overline cd]] ef');
  });

  it('draws nothing for a box without text, and cuts an end past the text', () => {
    expect(html('ab', [{ line: 'underline', start: 1, end: 1 }])).not.toContain('data-decoration');
    expect(html('ab', [{ line: 'underline', start: 1, end: 9 }])).toContain('>b</span>');
  });

  // css-text-decor/text-decoration-style-multiple: one style per line.
  it('takes the style from the entry before the element', () => {
    const out = html('ab', [{ line: 'underline', style: 'dashed' }, { line: 'overline', style: 'wavy' }]);
    expect(out).toContain('text-decoration-style:dashed');
    expect(out).toContain('text-decoration-style:wavy');
    // No entry has a range, so the wave-22 whole-content path is kept.
    expect(hasDecorationRanges([{ line: 'underline', style: 'dashed' }])).toBe(false);
  });
});
