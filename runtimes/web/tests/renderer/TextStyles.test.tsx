// TextStyles.test.tsx — wave 58: `meta.textStyles`, the bold and slanted
// words of a sentence. The texts are those of the named WPT tests.
import { describe, it, expect } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';
import type { IRMeta } from '../../src/core/ir/IRModels';

const html = (text: string, meta: IRMeta, children = false) => renderToStaticMarkup(<NodeRenderer
  node={{
    component: { id: 'd', name: 'D', text, properties: [], meta },
    children: children ? [{ component: { id: 'k', name: 'K', text: 'kid', properties: [] }, children: [] }] : [],
  }} />);

describe('bold and slanted words', () => {
  const sentence = 'Test passes if there is a filled green square and no red.';
  const bold: IRMeta = { textStyles: [{ start: 50, end: 56, fontWeight: 'bolder' }] };

  it('puts the words, and nothing else, in a bolder span', () => {
    expect(html(sentence, bold)).toContain('and <span data-text-style="" style="font-weight:bolder">no red</span>.</');
  });

  it('keeps them in the text before a child', () => {
    const out = html(sentence, bold, true);
    expect(out).toContain('<span data-text-style="" style="font-weight:bolder">no red</span>.');
    expect(out).toContain('kid');
  });

  it('cuts a word at the edge of an underline', () => {
    const out = html('a bold word', {
      textStyles: [{ start: 2, end: 11, fontWeight: 'bolder', fontStyle: 'italic' }],
      decorations: [{ line: 'underline', start: 7, end: 11 }],
    });
    expect(out).toMatch(/a <span[^>]*bolder;font-style:italic">bold <\/span><span data-decoration="underline"[^>]*><span[^>]*bolder[^>]*>word<\/span><\/span>/);
  });

  it('leaves a component without the key as it was', () => {
    expect(html(sentence, {})).not.toContain('<span');
  });
});
