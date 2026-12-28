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

  // wave 60: `display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2`, the usual way to write a clamp.
  // The wire has FLEX for that display; the orient beside it says which one was meant.
  it('takes flex beside a box-orient for the -webkit-box it was', () => {
    const s = buildStyles([...wire('FLEX'), { type: 'BoxOrient', data: 'VERTICAL' }] as unknown as IRProperty[]) as Record<string, unknown>;
    expect(s.display).toBe('-webkit-box');
    expect(s.WebkitLineClamp).toBe(1);
  });

  it('leaves a flex container alone: it is no block container', () => {
    const s = built('FLEX');
    expect(s.display).toBe('flex');
    expect(s.overflowY).toBe('visible');
  });
});

describe('continue: collapse', () => {
  // The clamped element of css-overflow/line-clamp/continue-001: the converter adds the
  // clip when the max-height is a whole number of lines (ContinueCollapseClip.kt).
  const collapsing = (value: unknown, clip: IRProperty[]): IRProperty[] => [
    { type: 'WhiteSpace', data: 'PRE' },
    { type: 'Continue', data: 'COLLAPSE' },
    { type: 'MaxHeight', data: { type: 'length', original: value } },
    ...clip,
  ] as unknown as IRProperty[];

  it('hides the lines behind a max-height of whole lines', () => {
    const s = buildStyles(collapsing({ v: 3, u: 'LH' }, [{ type: 'OverflowY', data: 'CLIP' } as unknown as IRProperty])) as Record<string, unknown>;
    expect(s.maxHeight).toBe('3lh');
    expect(s.overflowY).toBe('clip');
  });

  it('cuts no line in half', () => {
    const s = buildStyles(collapsing({ v: 2.5, u: 'LH' }, [])) as Record<string, unknown>;
    expect(s.overflowY).toBeUndefined();
  });
});
