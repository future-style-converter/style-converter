// LineClampBlockBox.test.ts — wave 58.
// css-overflow-4 §5.1: `line-clamp` applies to block containers, so an explicit
// `display: block` beside it must not switch the clamp off.
import { describe, it, expect } from 'vitest';
import { buildStyles } from '../../src/core/renderer/StyleBuilder';
import type { IRProperty } from '../../src/core/ir/IRModels';

// The properties of css-overflow/line-clamp/block-ellipsis-007 that matter.
const wire = (display: string): IRProperty[] => [
  { type: 'LineClamp', data: { type: 'lines', count: 1 } },
  { type: 'Height', data: { type: 'length', px: 50 } },
  { type: 'Display', data: display },
  { type: 'OverflowX', data: 'VISIBLE' },
  { type: 'OverflowY', data: 'VISIBLE' },
] as unknown as IRProperty[];

const built = (display: string) => buildStyles(wire(display)) as Record<string, unknown>;

describe('line-clamp on an element with a display of its own', () => {
  it('clamps a block and hides the cut lines', () => {
    const s = built('BLOCK');
    expect(s.display).toBe('-webkit-box');
    expect(s.WebkitLineClamp).toBe(1);
    expect(s.overflowX).not.toBe('visible');
    expect(s.overflowY).not.toBe('visible');
  });

  it('leaves a flex container alone: it is no block container', () => {
    const s = built('FLEX');
    expect(s.display).toBe('flex');
    expect(s.overflowY).toBe('visible');
  });
});
