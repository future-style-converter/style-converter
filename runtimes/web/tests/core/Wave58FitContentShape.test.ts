// Wave 58 L19: a wire shape or untyped value the web runtime used to drop.
import { describe, it, expect } from 'vitest';
import { buildStyles } from '../../src/core/renderer/StyleBuilder';
import { extractLength } from '../../src/engine/core/types/LengthValue';

describe('Wave58FitContentShape', () => {
  it('reads the Max* spelling of fit-content (css-position/position-absolute-fit-content)', () => {
    expect(extractLength({ type: 'fit-content', maxSize: null })).toMatchObject({ kind: 'intrinsic', intrinsicKind: 'fit-content' });
    expect(buildStyles([{ type: 'MaxHeight', data: { type: 'fit-content', maxSize: null } }]).maxHeight).toBe('fit-content');
  });
});
