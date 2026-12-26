// RuleInsetEnds.ts — css-gaps-1 per-end rule inset longhands (eight IR types, one shape).
// Chromium paints them natively, so they are re-emitted like the `*-rule-inset` shorthand.
import { foldLast, lengthOrKeyword, type IRPropertyLike } from '../_phase10_shared';

/** IR type → React style key, both axes times junction/cap times start/end. */
export const RULE_INSET_END_TYPES: readonly string[] = ['Column', 'Row'].flatMap((axis) =>
  ['JunctionStart', 'JunctionEnd', 'CapStart', 'CapEnd'].map((end) => `${axis}RuleInset${end}`));

export function applyRuleInsetEnds(properties: IRPropertyLike[]): Record<string, string> {
  const out: Record<string, string> = {};
  for (const type of RULE_INSET_END_TYPES) {
    const value = foldLast(properties, type, lengthOrKeyword);
    // ColumnRuleInsetCapEnd → columnRuleInsetCapEnd, the CSSOM spelling.
    if (value !== undefined) out[type[0].toLowerCase() + type.slice(1)] = value;
  }
  return out;
}
