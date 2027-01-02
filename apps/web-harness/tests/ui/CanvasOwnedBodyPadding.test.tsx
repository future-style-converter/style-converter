// CanvasOwnedBodyPadding.test.tsx — the empty body box gives its padding and minimum height to the canvas (wave 60).
import { describe, expect, it } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { ComposedCaptureGallery, resolveCanvasPadding } from '../../src/ui/ComposedCaptureGallery';
import { withCanvasOwnedBodyPadding } from '../../src/ui/CanvasOwnedBodyPadding';

const body = (types: Array<[string, unknown]>, more = {}) => ({
  component: { id: 'b', name: 'b', meta: { role: 'body-root' }, properties: types.map(([type, data]) => ({ type, data })), ...more } as never,
  children: [] as unknown[],
});
const types = (n: { component: { properties: Array<{ type: string }> } }) => n.component.properties.map((p) => p.type);

describe('withCanvasOwnedBodyPadding', () => {
  it('takes px sides and minima, keeps em sides and the rest', () => {
    const roots = [body([['PaddingTop', { px: 12 }], ['PaddingLeft', { original: { v: 1, u: 'EM' } }], ['MinHeight', { px: 700 }], ['Color', {}]])];
    expect(types(withCanvasOwnedBodyPadding(roots)[0] as never)).toEqual(['PaddingLeft', 'Color']);
  });
  it('the page is drawn with the padding once, in px and in rem', () => {
    const { component } = body([['PaddingTop', { px: 12 }], ['PaddingBottom', { original: { v: 1.5, u: 'REM' } }]]);
    const doc = { irVersion: '2.0', components: [component] } as never;
    expect(resolveCanvasPadding(doc)).toMatchObject({ top: 28, bottom: 40 });
    const html = renderToStaticMarkup(<ComposedCaptureGallery document={doc} />);
    expect(html.match(/padding-top:12px/g)).toHaveLength(1);
    expect(html).not.toContain('1.5rem');
  });
  it('leaves a body alone that has a height, content or nothing to take', () => {
    const sized = [body([['PaddingTop', { px: 12 }], ['Height', { px: 200 }]])];
    const full = [{ ...body([['PaddingTop', { px: 12 }]]), children: [{}] }];
    const plain = [body([['Color', {}]])];
    for (const roots of [sized, full, plain]) expect(withCanvasOwnedBodyPadding(roots)).toBe(roots);
  });
  it('a body that holds its blocks pads them itself, and the canvas does not (wave 64)', () => {
    const { component } = body([['PaddingTop', { px: 12 }], ['Height', { px: 200 }]]);
    const block = { id: 'p', name: 'p', text: 'words', properties: [], slot: { parent: 'b' } };
    const doc = { irVersion: '2.0', components: [component, block] } as never;
    expect(resolveCanvasPadding(doc)).toMatchObject({ top: 16, bottom: 16 });
    expect(renderToStaticMarkup(<ComposedCaptureGallery document={doc} />).match(/padding-top:12px/g)).toHaveLength(1);
    // With its blocks beside it, the canvas pads the page, as before.
    const beside = { irVersion: '2.0', components: [component, { ...block, slot: undefined }] } as never;
    expect(resolveCanvasPadding(beside)).toMatchObject({ top: 28 });
  });
});
