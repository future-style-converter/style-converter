// Wave 58 L19: a wire shape or untyped value the web runtime used to drop.
import { describe, it, expect } from 'vitest';
import { buildStyles } from '../../src/core/renderer/StyleBuilder';

describe('Wave58RuleInsetEnds', () => {
  it('emits the per-end rule insets after the shorthand (css-gaps flex-gap-decorations-029)', () => {
    const styles = buildStyles([{ type: 'ColumnRuleInsetCapEnd', data: { px: -10 } }]);
    expect(styles.columnRuleInsetCapEnd).toBe('-10px');
  });
});
