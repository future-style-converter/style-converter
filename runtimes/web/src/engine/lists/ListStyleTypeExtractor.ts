// ListStyleTypeExtractor.ts — folds IR `ListStyleType` values via shared keywordOrRaw.
import { foldLast, keywordOrRaw, type IRPropertyLike } from '../_phase10_shared';
import type { ListStyleTypeConfig } from './ListStyleTypeConfig';

/** One value: a quoted `<string>` marker (css-lists-3 §3.3, wave 56 L4) is the marker's
 *  text and passes verbatim; keywordOrRaw lower-cases, which painted `"M"` as "m"
 *  (css-cascade/scope-pseudo-element). Every other value is a case-insensitive keyword. */
const typeOrString = (data: unknown): string | undefined =>
  typeof data === 'string' && data.startsWith('"') ? data : keywordOrRaw(data);

export function extractListStyleType(properties: IRPropertyLike[]): ListStyleTypeConfig {
  return { value: foldLast(properties, 'ListStyleType', typeOrString) };
}
