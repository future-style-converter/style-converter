// columnRows.test.ts — css-multicol-2 `column-height` / `column-wrap` on web.
//
// Chrome lays the rows of columns out itself, so the runtime's whole job is to hand both declarations back unchanged.
// The payloads are the converter's own output for css-multicol/column-height-005 and -012.
import { describe, it, expect } from 'vitest';
import { applyColumnsPhase10 } from '../../src/engine/columns/_dispatch';
import { cssPropertyName } from '../../src/core/renderer/CssText';
import { migratedProperties } from '../../src/engine/PropertyRegistry';

describe('column-height and column-wrap', () => {
  it('are claimed by the registry and spelled as the browser knows them', () => {
    // An unclaimed type would be reported as unhandled at run time.
    expect(migratedProperties.has('ColumnHeight') && migratedProperties.has('ColumnWrap')).toBe(true);
    expect([cssPropertyName('columnHeight'), cssPropertyName('columnWrap')]).toEqual(['column-height', 'column-wrap']);
  });

  it('column-height-005: one row of 100px columns', () => {
    expect(applyColumnsPhase10([
      { type: 'ColumnCount', data: 2 },
      { type: 'ColumnFill', data: 'AUTO' },
      { type: 'ColumnHeight', data: { px: 100 } },
      { type: 'ColumnWrap', data: 'NOWRAP' },
    ])).toEqual({ columnCount: '2', columnFill: 'auto', columnHeight: '100px', columnWrap: 'nowrap' });
  });

  it('every keyword, a relative length, and the last declaration winning', () => {
    expect(applyColumnsPhase10([{ type: 'ColumnHeight', data: 'auto' }])).toEqual({ columnHeight: 'auto' });
    expect(applyColumnsPhase10([{ type: 'ColumnWrap', data: 'AUTO' }])).toEqual({ columnWrap: 'auto' });
    // `2em` ships without a px value; the browser resolves it.
    expect(applyColumnsPhase10([{ type: 'ColumnHeight', data: { original: { v: 2, u: 'EM' } } }])).toEqual({ columnHeight: '2em' });
    expect(applyColumnsPhase10([{ type: 'ColumnWrap', data: 'WRAP' }, { type: 'ColumnWrap', data: 'NOWRAP' }]))
      .toEqual({ columnWrap: 'nowrap' });
  });

  it('nothing is emitted when neither is declared', () => {
    expect(applyColumnsPhase10([{ type: 'ColumnFill', data: 'AUTO' }])).toEqual({ columnFill: 'auto' });
  });
});
