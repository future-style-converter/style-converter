// ScrollSnapAlignExtractor.ts — folds IR `ScrollSnapAlign` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { keywordPairCss } from '../core/types/WireObjectCss';
import type { ScrollSnapAlignConfig } from './ScrollSnapAlignConfig';
export function extractScrollSnapAlign(properties: IRPropertyLike[]): ScrollSnapAlignConfig {
  return { value: foldLast(properties, 'ScrollSnapAlign', firstOf(keywordPairCss('block', 'inline'))) };
}
