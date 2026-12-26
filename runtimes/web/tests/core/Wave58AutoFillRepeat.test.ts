// Wave 58 L19: a wire shape or untyped value the web runtime used to drop.
import { describe, it, expect } from 'vitest';
import { renderTrackList } from '../../src/engine/layout/grid/_grid_shared';

describe('Wave58AutoFillRepeat', () => {
  it('keeps repeat(auto-fill, 90px) (css-values/calc-size/calc-size-grid-repeat)', () => {
    expect(renderTrackList([{ repeat: 'auto-fill', tracks: [{ px: 90 }] }])).toBe('repeat(auto-fill, 90px)');
  });
});
