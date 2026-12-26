// BorderMisc — coverage for BoxDecorationBreak, BorderBoundary.
// Fixture: fixtures/properties/borders/box-decoration-break.json.
import { describe, it, expect } from 'vitest';
import { extractBoxDecorationBreak } from '../../src/engine/borders/BoxDecorationBreakExtractor';
import { applyBoxDecorationBreak }   from '../../src/engine/borders/BoxDecorationBreakApplier';
import { extractBorderBoundary }     from '../../src/engine/borders/BorderBoundaryExtractor';
import { applyBorderBoundary }       from '../../src/engine/borders/BorderBoundaryApplier';

const p = (type: string, data: unknown) => ({ type, data });

describe('BoxDecorationBreak', () => {
  it('slice', () => {
    expect(applyBoxDecorationBreak(extractBoxDecorationBreak([p('BoxDecorationBreak', 'SLICE')])))
      .toEqual({ boxDecorationBreak: 'slice', WebkitBoxDecorationBreak: 'slice' });
  });
  it('clone', () => {
    expect(applyBoxDecorationBreak(extractBoxDecorationBreak([p('BoxDecorationBreak', 'CLONE')])))
      .toEqual({ boxDecorationBreak: 'clone', WebkitBoxDecorationBreak: 'clone' });
  });
  it('rejects unknown keywords', () => {
    expect(applyBoxDecorationBreak(extractBoxDecorationBreak([p('BoxDecorationBreak', 'WAVY')])))
      .toEqual({});
  });
});

describe('BorderBoundary', () => {
  it.each(['none', 'parent', 'display'])('accepts %s', (kw) => {
    expect(applyBorderBoundary(extractBorderBoundary([p('BorderBoundary', kw.toUpperCase())])))
      .toEqual({ borderBoundary: kw });
  });
  it('rejects unknown', () => {
    expect(applyBorderBoundary(extractBorderBoundary([p('BorderBoundary', 'WINDOW')]))).toEqual({});
  });
});
