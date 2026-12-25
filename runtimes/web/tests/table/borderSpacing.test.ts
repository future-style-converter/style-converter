// borderSpacing.test.ts — wave-56 L14: the two wire shapes of `border-spacing`.
//
// Payloads are verbatim from the wave56-open per-test IR. Before the fix both
// shapes were dropped and the browser's own 2px table spacing painted.
import { describe, it, expect } from 'vitest';
import { applyTablePhase10 } from '../../src/engine/table/_dispatch';

/** One BorderSpacing declaration through the category dispatcher. */
const spacing = (data: unknown) => applyTablePhase10([{ type: 'BorderSpacing', data }]);

describe('BorderSpacing', () => {
  it('single length: css-tables/colspan-004 declares 0', () => {
    expect(spacing({ type: 'single', px: 0 })).toEqual({ borderSpacing: '0px' });
  });
  it('single length: CSS2/css21-errata/s-11-1-1b-007 declares 10px', () => {
    expect(spacing({ type: 'single', px: 10 })).toEqual({ borderSpacing: '10px' });
  });
  it('two lengths keep their axes, horizontal first', () => {
    expect(spacing({ type: 'two-values', horizontal: { px: 3 }, vertical: { px: 5 } }))
      .toEqual({ borderSpacing: '3px 5px' });
  });
  it('a relative length keeps its unit', () => {
    expect(spacing({ type: 'single', original: { v: 1, u: 'EM' } })).toEqual({ borderSpacing: '1em' });
  });
  it('half a pair is dropped, never guessed', () => {
    expect(spacing({ type: 'two-values', horizontal: { px: 3 } })).toEqual({});
  });
});
