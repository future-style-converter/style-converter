// ScrollSnapTypeExtractor.ts — folds IR `ScrollSnapType` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { keywordPairCss } from '../core/types/WireObjectCss';
import type { ScrollSnapTypeConfig } from './ScrollSnapTypeConfig';
export function extractScrollSnapType(properties: IRPropertyLike[]): ScrollSnapTypeConfig {
  return { value: foldLast(properties, 'ScrollSnapType', firstOf(keywordPairCss('axis', 'strictness'))) };
}
