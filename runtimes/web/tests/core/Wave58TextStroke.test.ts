// Wave 58 L19: a wire shape or untyped value the web runtime used to drop.
import { describe, it, expect } from 'vitest';
import { buildStyles } from '../../src/core/renderer/StyleBuilder';

describe('Wave58TextStroke', () => {
  it('hands the glyph stroke to the browser (css-text-decor/text-decoration-color)', () => {
    const styles = buildStyles([
      { type: 'Generic', data: { propertyName: '-webkit-text-fill-color', rawValue: 'transparent', _unmapped: true } },
    ]);
    expect(styles.WebkitTextFillColor).toBe('transparent');
  });
});
