// A number or an angle written with a math function (css-values-4 §10) reaches the browser as the author wrote it.
// The payloads are the converter's output for the CSS in the first column.
import { describe, expect, it } from 'vitest';
import { buildStyles } from '../../src/core/renderer/StyleBuilder';

const FLEX = 'app.irmodels.properties.layout.flexbox.';
const generic = (propertyName: string, rawValue: string) => ({ propertyName, rawValue, _unmapped: true });
const expression = (expr: string) => ({ original: { type: 'expression', expr } });

const table: Array<[type: string, data: unknown, key: string, want: string]> = [
  ['Opacity', expression('calc(0.25 + 0.25)'), 'opacity', 'calc(0.25 + 0.25)'],
  ['Opacity', expression('var(--o)'), 'opacity', 'var(--o)'],
  ['FlexGrow', { type: `${FLEX}FlexGrowProperty.FlexGrowValue.Expression`, expr: 'calc(1 + 1)' }, 'flexGrow', 'calc(1 + 1)'],
  ['FlexShrink', { type: `${FLEX}FlexShrinkProperty.FlexShrinkValue.Expression`, expr: 'max(1, 3)' }, 'flexShrink', 'max(1, 3)'],
  ['ZIndex', expression('max(1, 2)'), 'zIndex', 'max(1, 2)'],
  ['Scale', { type: 'raw', value: 'calc(1 + 0.5) 2' }, 'scale', 'calc(1 + 0.5) 2'],
  ['AspectRatio', { expr: 'calc(1 + 1) / 1' }, 'aspectRatio', 'calc(1 + 1) / 1'],
  ['Generic', generic('order', 'max(1, 2)'), 'order', 'max(1, 2)'],
  ['Generic', generic('rotate', 'CLAMP(1deg, 5deg, 3deg)'), 'rotate', 'CLAMP(1deg, 5deg, 3deg)'],
];

describe('a number or an angle with a math function', () => {
  it.each(table)('%s %j', (type, data, key, want) => {
    expect(buildStyles([{ type, data }] as never)).toMatchObject({ [key]: want });
  });

  it('a clamp of calc(1 + 1) lines keeps its box', () => {
    const clamp = [{ type: 'Display', data: 'BLOCK' }, { type: 'Generic', data: generic('-webkit-line-clamp', 'calc(1 + 1)') }];
    expect(buildStyles(clamp as never)).toMatchObject({ display: '-webkit-box', WebkitLineClamp: 'calc(1 + 1)' });
  });

  it('text without one stays out', () => {
    expect(buildStyles([{ type: 'Scale', data: { type: 'raw', value: 'big' } }] as never)).toEqual({});
    expect(buildStyles([{ type: 'Generic', data: generic('order', 'first') }] as never)).toEqual({});
  });
});
