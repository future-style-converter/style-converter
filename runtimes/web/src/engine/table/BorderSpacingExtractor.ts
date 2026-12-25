// BorderSpacingExtractor.ts — folds IR `BorderSpacing` values into one CSS string.
//
// The converter emits lengths, not keywords (converter/.../table/
// BorderSpacingProperty.kt), in two shapes:
//   { type:'single', px:4 }                       → "4px"
//   { type:'two-values', horizontal:{…}, vertical:{…} } → "3px 5px"
// Until wave 56 both went through `keywordOrRaw`, which knows neither, so the
// declaration was dropped and the browser's own 2px table spacing won
// (css-tables/colspan-004: a 2px red frame round the green cell).
import { foldLast, lengthOrKeyword, type IRPropertyLike } from '../_phase10_shared';
import type { BorderSpacingConfig } from './BorderSpacingConfig';

/** One IR payload → the CSS value, or undefined when a part does not parse. */
function borderSpacing(data: unknown): string | undefined {
  const o = data !== null && typeof data === 'object' ? data as Record<string, unknown> : undefined;
  // Two independent axes, horizontal first (CSS 2.1 §17.6.1). Half a pair is
  // not a value: drop it whole rather than invent the other axis.
  if (o?.type === 'two-values') {
    const h = lengthOrKeyword(o.horizontal);
    const v = lengthOrKeyword(o.vertical);
    return h !== undefined && v !== undefined ? `${h} ${v}` : undefined;
  }
  // One length for both axes — or a global keyword / whole-value var().
  return lengthOrKeyword(data);
}

export function extractBorderSpacing(properties: IRPropertyLike[]): BorderSpacingConfig {
  return { value: foldLast(properties, 'BorderSpacing', borderSpacing) };
}
