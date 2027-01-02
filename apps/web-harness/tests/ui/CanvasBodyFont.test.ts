// Wave 64: a line between the blocks of a page has the font and the line height of <body>.
import { describe, expect, it } from 'vitest';
import { bodyFontStyle } from '../../src/ui/CanvasBodyFont';
import type { IRDocument } from '@style-converter/web/core/ir/IRModels';

const doc = (properties: unknown[], role = 'body-root') => ({ components: [{ id: 'b', name: 'b', properties, meta: { role } }] }) as unknown as IRDocument;

describe('bodyFontStyle', () => {
  it('takes what the body says about its lines, and nothing else', () => {
    const style = bodyFontStyle(doc([{ type: 'LineHeight', data: { original: { type: 'length', px: 30 } } }, { type: 'PaddingTop', data: { px: 8 } }]));
    expect(Object.keys(style)).toEqual(['lineHeight']);
    expect(String(style.lineHeight)).toBe('30px');
  });
  it('leaves out what counts from the box around it: each block has a copy of its own', () => {
    for (const original of [{ type: 'length', original: { v: 1.5, u: 'EM' } }, { type: 'percentage', value: 120 }]) {
      const style = bodyFontStyle(doc([{ type: 'FontSize', data: { original } }, { type: 'FontFamily', data: ['Arial'] }]));
      expect(style.fontSize).toBeUndefined();
    }
    for (const word of ['larger', 'bolder']) {
      const style = bodyFontStyle(doc([{ type: word === 'larger' ? 'FontSize' : 'FontWeight', data: { original: word } }]));
      expect(Object.values(style)).toEqual([]);
    }
    // A sum without such a part is the same everywhere: `font-size: calc(10px + 2vw)`.
    const sum = (expr: string) => bodyFontStyle(doc([{ type: 'FontSize', data: { original: { type: 'calc', expr } } }])).fontSize;
    expect(sum('calc(10px + 2vw)')).toBe('calc(10px + 2vw)');
    expect(sum('calc(10px + 1em)')).toBeUndefined();
    expect(bodyFontStyle(doc([{ type: 'FontSize', data: { px: 24, original: { type: 'length', px: 24 } } }])).fontSize).toBe('24px');
  });
  it('writes nothing for a body that says nothing, or without one', () => {
    expect(bodyFontStyle(doc([]))).toEqual({});
    expect(bodyFontStyle(doc([{ type: 'LineHeight', data: { original: { type: 'length', px: 30 } } }], 'other'))).toEqual({});
  });
});
